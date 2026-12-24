#!/usr/bin/env python3
"""按项目角色配置启动独立的 Codex 会话。"""

import argparse
import json
from pathlib import Path
import subprocess
import tomllib


def main():
    config_dir = Path(__file__).resolve().parent
    with (config_dir / "config.toml").open("rb") as config_file:
        agents = tomllib.load(config_file)["agents"]

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("role", choices=agents, help="项目角色")
    parser.add_argument("task", help="交给该角色的任务文本")
    args = parser.parse_args()

    role_path = config_dir / agents[args.role]["config_file"]
    with role_path.open("rb") as role_file:
        role = tomllib.load(role_file)

    effort = json.dumps(role["model_reasoning_effort"])
    instructions = json.dumps(role["developer_instructions"], ensure_ascii=False)
    command = [
        "codex", "-a", role["approval_policy"], "exec",
        "-s", role["sandbox_mode"], "-m", role["model"],
        "-c", f"model_reasoning_effort={effort}",
        "-c", f"developer_instructions={instructions}",
        "--skip-git-repo-check", "--", args.task,
    ]
    return subprocess.run(command, cwd=config_dir.parent).returncode


if __name__ == "__main__":
    raise SystemExit(main())
