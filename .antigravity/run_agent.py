#!/usr/bin/env python3
"""按项目角色启动一次性的 Antigravity CLI（agy）会话（无界面模式），角色说明复用 .codex/roles/*.toml。

用法（在项目根目录）：
    python3 .antigravity/run_agent.py 角色 '任务'
    python3 .antigravity/run_agent.py code_executor_sol '按施工单修改指定文件并验证。'

五个审查角色用 agy 的 plan（只读）模式，code_executor_sol 用 accept-edits 模式（自动批准编辑，命令按允许规则放行）。
模型默认取环境变量 AGY_MODEL，没有时用 DEFAULT_MODEL；可用 `agy models` 查看可选模型。
鉴权用 agy 自己的 Google 登录（订阅额度），每个新的云会话都要先运行一次 `agy` 登录。
"""

import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import tomllib

DEFAULT_MODEL = "gemini-4-neon-medium"
WRITER = "code_executor_sol"

# 无界面模式不能弹窗请求权限，没有允许规则的命令会被直接拒绝。
# 审查角色只放行只读命令；写入角色另外放行构建和回归测试用到的命令。
READ_ONLY = ("ls", "cat", "head", "tail", "wc", "grep", "rg", "find", "sort", "uniq", "diff", "file",
             "sha256sum", "sha1sum", "sha512sum", "md5sum", "cksum", "cmp", "du",
             "unzip -l", "unzip -p", "unzip -t", "zipinfo", "javap",
             "git cat-file", "git status", "git diff", "git log", "git show", "git ls-files",
             "git ls-tree", "git grep", "git rev-parse", "git branch", "git merge-base", "git describe",
             "cd", "echo", "pwd", "xargs", "awk", "basename", "dirname", "realpath", "readlink",
             "stat", "tree", "jq", "cut", "tr", "nl", "comm", "strings", "od", "hexdump")
WRITE_EXTRA = ("python3", "bash", "sh", "javac", "java", "mkdir", "cp", "mv", "rm", "sed", "tee")


def find_agy():
    found = shutil.which("agy")
    if found:
        return found
    local = Path.home() / ".local/bin/agy"
    return str(local) if local.exists() else None


def main():
    root = Path(__file__).resolve().parent.parent
    codex = root / ".codex"
    with (codex / "config.toml").open("rb") as config_file:
        agents = tomllib.load(config_file)["agents"]

    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("role", choices=agents, help="项目角色")
    parser.add_argument("task", help="交给该角色的任务文本")
    parser.add_argument("--model", default=os.environ.get("AGY_MODEL", DEFAULT_MODEL), help="agy 模型名")
    parser.add_argument("--timeout", default="30m", help="单次任务时限（agy --print-timeout，0 为不限）")
    parser.add_argument("--log-file", help="把 agy 的运行日志写到这个文件（排查被拒的命令）")
    args = parser.parse_args()

    agy = find_agy()
    if not agy:
        parser.error("找不到 agy（先运行 curl -fsSL https://antigravity.google/cli/install.sh | bash 安装并登录）")
    with (codex / agents[args.role]["config_file"]).open("rb") as role_file:
        role = tomllib.load(role_file)

    readonly = args.role != WRITER
    allowed = READ_ONLY if readonly else READ_ONLY + WRITE_EXTRA
    prompt = (
        "你的角色：" + agents[args.role]["description"] + "\n"
        + role["developer_instructions"] + "\n"
        + ("你只能阅读和运行只读命令，不要修改任何文件。\n" if readonly else
           "只修改任务指定的文件；不要提交、不要推送、不要改 release/。\n")
        + "无界面运行，不能请求权限：每次只运行一条简单命令（允许：" + "、".join(allowed)
        + "），不要用管道、&&、分号、循环、重定向或 sed -i；需要多个结果就分多次运行。\n"
        + "用中文回报结果。\n\n任务：\n" + args.task
    )
    settings = json.dumps({"permissions": {"allow": [f"command({name})" for name in allowed]}})
    command = [agy, "--model", args.model, "--mode", "plan" if readonly else "accept-edits",
               "--settings", settings, "--print-timeout", args.timeout]
    if args.log_file:
        command += ["--log-file", args.log_file]
    command += ["-p", prompt]
    return subprocess.run(command, cwd=root, stdin=subprocess.DEVNULL).returncode


if __name__ == "__main__":
    raise SystemExit(main())
