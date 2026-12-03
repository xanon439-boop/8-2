#!/usr/bin/env python3
"""从 Android 系统收集启动退出原因，设备上的日志和数据保持原样。"""

import argparse
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
import re
import subprocess
import sys


PACKAGE = re.compile(r"[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z][A-Za-z0-9_]*)+")
PID_FIELD = re.compile(r"\bpid\s*[:=]?\s*(\d+)\b", re.IGNORECASE)
EXIT_RECORD = re.compile(r"^[ \t]*ApplicationExitInfo\b", re.IGNORECASE | re.MULTILINE)
EXIT_PID = re.compile(r"\bpid\s*[:=]\s*(\d+)\b", re.IGNORECASE)
PROCESS_EVENT = re.compile(r"\b(?:Start proc|Killing|Kill)\s+(\d+):", re.IGNORECASE)
THREADTIME = re.compile(r"^\d\d-\d\d\s+\d\d:\d\d:\d\d\.\d+\s+(\d+)\s+(\d+)\s+[VDIWEFAS]\s+([^:]+):")
EXIT_UNAVAILABLE = re.compile(
    r"unknown command|unsupported|permission denial|permission denied|not allowed|"
    r"can't find service|could not find|unknown option",
    re.IGNORECASE,
)
CRASH_TAGS = {"AndroidRuntime", "DEBUG", "libc", "crash_dump32", "crash_dump64", "AndroidLauncher", "AoC2 Load"}
LOG_SCAN_LINES = 6000
LOG_REPORT_LINES = 600
ADB_TIMEOUT = 25


class AdbError(Exception):
    pass


@dataclass(frozen=True)
class LogLine:
    text: str
    pid: str
    tid: str
    tag: str


def adb(command, *args):
    try:
        result = subprocess.run(
            [*command, *args], capture_output=True, encoding="utf-8", errors="replace", timeout=ADB_TIMEOUT,
        )
    except FileNotFoundError as error:
        raise AdbError("找不到 ADB。请安装 Android Platform-Tools，或用 --adb 指定 adb 的位置。") from error
    except OSError as error:
        raise AdbError(f"无法运行 ADB · {error}") from error
    except subprocess.TimeoutExpired as error:
        raise AdbError(f"ADB 查询超时（{ADB_TIMEOUT} 秒）") from error
    if result.returncode:
        detail = result.stderr.strip() or result.stdout.strip()
        raise AdbError(detail.splitlines()[-1] if detail else f"ADB 退出码 {result.returncode}")
    return result.stdout


def query(command, *args):
    try:
        return adb(command, *args).strip(), None
    except AdbError as error:
        return "", str(error)


def select_device(command, requested):
    raw = adb(command, "devices", "-l")
    devices = {}
    for line in raw.splitlines():
        parts = line.split()
        if not line.startswith(("*", "List of devices")) and len(parts) >= 2:
            devices[parts[0]] = parts[1]

    if not devices:
        raise AdbError("没有检测到 Android 设备。连接电脑后开启 USB 调试，并在手机上授权。")
    if requested:
        if requested not in devices:
            raise AdbError(f"ADB 未列出设备 {requested}。可运行 adb devices -l 核对。")
        if devices[requested] != "device":
            raise AdbError(f"设备 {requested} 当前不可用（{devices[requested]}）。请检查调试授权和连接。")
        return requested

    online = [serial for serial, state in devices.items() if state == "device"]
    if not online:
        states = "、".join(f"{serial}（{state}）" for serial, state in devices.items())
        raise AdbError(f"没有已授权且在线的设备 · {states}")
    if len(online) > 1:
        raise AdbError("有多台在线设备。请用 --serial 选择 · " + "、".join(online))
    return online[0]


def package_pattern(package):
    return re.compile(r"(?<![A-Za-z0-9_.])" + re.escape(package)
                      + r"(?![A-Za-z0-9_.])(?:\:[A-Za-z0-9_.-]+)?")


def line_record(text):
    match = THREADTIME.match(text)
    if match is None:
        return LogLine(text, "", "", "")
    pid, tid, tag = match.groups()
    return LogLine(text, pid, tid, tag.strip())


def related_logs(raw, package, pids):
    pattern = package_pattern(package)
    records = [line_record(line) for line in raw.splitlines()]
    named = {i for i, line in enumerate(records) if pattern.search(line.text)}
    pids = set(pids)
    for index in named:
        text = records[index].text
        pids.update(PID_FIELD.findall(text))
        event = PROCESS_EVENT.search(text)
        if event:
            pids.add(event.group(1))

    selected = set(named)
    for index, line in enumerate(records):
        if line.pid in pids:
            selected.add(index)

    # A debugger or AndroidRuntime may write a traceback under a different PID.
    # Expand only the matching writer's neighboring stack records around a named crash.
    for index in named:
        anchor = records[index]
        if anchor.tag not in CRASH_TAGS or not anchor.pid:
            continue
        for step in (-1, 1):
            position = index + step
            while 0 <= position < len(records) and abs(position - index) <= 80:
                row = records[position]
                if (row.pid, row.tid, row.tag) != (anchor.pid, anchor.tid, anchor.tag):
                    break
                if position in named or ">>> " in row.text:
                    break
                selected.add(position)
                if "FATAL EXCEPTION:" in row.text:
                    break
                position += step

    ordered = sorted(selected)
    return [records[index].text for index in ordered[-LOG_REPORT_LINES:]], max(0, len(ordered) - LOG_REPORT_LINES)


def exit_records(command, package, api):
    if api is not None and api < 30:
        return f"Android API {api} 不提供 exit-info（需要 API 30 或更新版本）。", set()
    if api is None:
        return "无法读取 Android API 级别，未查询 exit-info。", set()

    output, error = query(command, "shell", "dumpsys", "activity", "exit-info", package)
    # A legitimate exit description may itself mention denied permissions.
    pids = set()
    for record in EXIT_RECORD.split(output)[1:]:
        pid = EXIT_PID.search(record)
        if pid:
            pids.add(pid.group(1))
    if pids:
        # dumpsys activity exit-info <package> scopes the result to the requested application.
        return output, pids

    if error or EXIT_UNAVAILABLE.search(output):
        detail = error or next(line for line in output.splitlines() if EXIT_UNAVAILABLE.search(line))
        return f"exit-info 无法读取 · {detail}", set()
    return "系统没有保留该应用的合适退出记录。", set()


def collect(command, package, path):
    api_text, api_error = query(command, "shell", "getprop", "ro.build.version.sdk")
    api = int(api_text) if api_text.isdecimal() else None
    package_paths, package_error = query(command, "shell", "pm", "path", package)
    installed = any(line.startswith("package:") for line in package_paths.splitlines())
    if not installed:
        detail = f" · {package_error}" if package_error else ""
        raise AdbError(f"无法确认设备当前用户安装了 {package}。请核对 MT 管理器显示的包名{detail}。")

    exits, pids = exit_records(command, package, api)
    has_exit_records = bool(pids)
    active_pids, _ = query(command, "shell", "pidof", package)
    pids.update(pid for pid in active_pids.split() if pid.isdecimal())
    log_sources = "main / system / crash"
    scan = ("-v", "threadtime", "-t", str(LOG_SCAN_LINES))
    raw_logs, log_error = query(command, "logcat", "-d", "-b", "main", "-b", "system", "-b", "crash", *scan)
    missing_crash = ""
    if log_error and api is not None and api < 30:
        missing_crash = log_error
        log_sources = "main / system"
        raw_logs, log_error = query(command, "logcat", "-d", "-b", "main", "-b", "system", *scan)
    if log_error:
        logs = f"无法读取系统日志 · {log_error}"
    else:
        lines, omitted = related_logs(raw_logs, package, pids)
        logs = "\n".join(lines) if lines else "现有缓冲区没有可关联到该包或进程的日志。"
        if omitted:
            logs = f"已省略 {omitted} 条较早的关联日志。\n" + logs
        if missing_crash:
            logs = f"未能同时读取 crash 缓冲区 · {missing_crash}\n" + logs

    timestamp = datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds")
    api_label = str(api) if api is not None else "未知" + (f" · {api_error}" if api_error else "")
    report = (
        "AoC2 安卓启动退出采集\n"
        f"采集时间 {timestamp}\n"
        f"已安装包名 {package}\n"
        f"Android API {api_label}\n"
        "\n[系统退出记录]\n" + exits
        + f"\n\n[可关联的系统日志 · {log_sources}]\n" + logs + "\n"
    )
    try:
        with path.open("x", encoding="utf-8", newline="\n") as output:
            output.write(report)
    except FileExistsError as error:
        raise AdbError(f"输出文件已存在，请更换 --output 路径 · {path}") from error
    except OSError as error:
        raise AdbError(f"无法保存输出文件 · {error}") from error
    return log_error, has_exit_records


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="从 ADB 读取指定游戏的系统退出记录和相关日志，保存到电脑。",
        epilog="先在手机上手动复现退出，再尽快采集。电脑采集是可选的，也可用 MT 管理器提取实际安装的 APK。",
    )
    parser.add_argument("package", nargs="?", help="MT 管理器显示的游戏实际包名")
    parser.add_argument("--serial", help="多台设备时选择 adb devices -l 显示的序列号")
    parser.add_argument("--adb", default="adb", help="ADB 路径，默认从 PATH 查找")
    parser.add_argument("--output", type=Path, help="新建 UTF-8 文本报告的路径")
    args = parser.parse_args(argv)
    package = args.package
    if not package and sys.stdin.isatty():
        try:
            package = input("请输入 MT 管理器显示的游戏包名 ").strip()
        except (EOFError, KeyboardInterrupt):
            return 1
    if not package or not PACKAGE.fullmatch(package):
        parser.error("请输入有效的游戏包名，例如 com.example.game")

    timestamp = datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S-%f")
    output = args.output or Path(f"aoc2-android-startup-{timestamp}.txt")
    try:
        serial = select_device([args.adb], args.serial)
        log_error, has_exit_records = collect([args.adb, "-s", serial], package, output)
    except AdbError as error:
        print(str(error), file=sys.stderr)
        return 1
    print(f"已保存采集报告 · {output.resolve()}")
    if log_error and has_exit_records:
        print("已获得该应用的系统退出记录，logcat 读取受限。")
        return 0
    return 1 if log_error else 0


if __name__ == "__main__":
    raise SystemExit(main())
