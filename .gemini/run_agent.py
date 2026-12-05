#!/usr/bin/env python3
"""按项目角色启动一次性的 Gemini CLI 会话（无界面模式），角色说明复用 .codex/roles/*.toml。

用法（在项目根目录）：
    python3 .gemini/run_agent.py 角色 '任务'
    python3 .gemini/run_agent.py code_executor_sol '按施工单修改指定文件并验证。'

五个审查角色用 Gemini CLI 的 plan（只读）模式，code_executor_sol 用 yolo 模式（自动执行编辑和命令）。
模型默认取环境变量 GEMINI_MODEL，没有时用 DEFAULT_MODEL；鉴权读环境变量 GEMINI_API_KEY（由 Gemini CLI 自己读取）。
"""

import argparse
import os
from pathlib import Path
import subprocess
import tomllib

DEFAULT_MODEL = "gemini-2.5-pro"
WRITER = "code_executor_sol"


def main():
    root = Path(__file__).resolve().parent.parent
    codex = root / ".codex"
    with (codex / "config.toml").open("rb") as config_file:
        agents = tomllib.load(config_file)["agents"]

    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("role", choices=agents, help="项目角色")
    parser.add_argument("task", help="交给该角色的任务文本")
    parser.add_argument("--model", default=os.environ.get("GEMINI_MODEL", DEFAULT_MODEL), help="Gemini 模型名")
    args = parser.parse_args()

    if not os.environ.get("GEMINI_API_KEY"):
        parser.error("没有设置环境变量 GEMINI_API_KEY（在云环境设置里添加后开新会话）")
    with (codex / agents[args.role]["config_file"]).open("rb") as role_file:
        role = tomllib.load(role_file)

    readonly = args.role != WRITER
    prompt = (
        "你的角色：" + agents[args.role]["description"] + "\n"
        + role["developer_instructions"] + "\n"
        + ("你只能阅读和运行只读命令，不要修改任何文件。\n" if readonly else
           "只修改任务指定的文件；不要提交、不要推送、不要改 release/。\n")
        + "用中文回报结果。\n\n任务：\n" + args.task
    )
    command = ["gemini", "-m", args.model, "--approval-mode", "plan" if readonly else "yolo", "-p", prompt]
    return subprocess.run(command, cwd=root).returncode


if __name__ == "__main__":
    raise SystemExit(main())
