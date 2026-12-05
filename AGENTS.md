# 项目角色调度

主代理按任务选择角色。`read_only_analyst_sol` 分析施工单和现有入口，`dex_review_sol` 审查 DEX、smali 和存档兼容，`gameplay_review_sol` 审查规则与数值，`ui_map_review_sol` 审查界面和地图，`release_check_sol` 独立核验发布产物。`code_executor_sol` 按用户需求和 Claude 施工单修改指定文件。

项目启动器为五个审查角色分配只读沙箱，为写入角色分配工作区写入沙箱。内置子代理沿用父会话的沙箱，角色 TOML 在内置会话中只约束角色分工。启动器依赖 Python 3.11 或更新版本及 Codex CLI，从项目根目录运行 `python3 .codex/run_agent.py 角色 '任务'`。

```bash
python3 .codex/run_agent.py dex_review_sol '核对 DEX 改动的方法签名、寄存器和旧存档兼容。'
python3 .codex/run_agent.py code_executor_sol '按施工单修改指定文件并验证。'
```

按原有命名、指定步骤和代码风格执行施工单，遇到语法冲突或致命错误时先暂停并指出问题。交付完整函数或文件，并用不超过三行确认修改项。

## Claude 子代理

Claude Code 的主代理从 `.claude/agents/` 调度与上述相同的六个角色，全部使用 Sonnet 模型。所有文件修改都通过 `code-executor` 子代理完成，其余五个为只读审查或核验角色；提交和推送由主代理负责。

- `read-only-analyst`：只读分析施工单、现有入口、依赖与冲突。
- `dex-review`：审查 DEX、smali、方法签名、寄存器与旧存档序列化兼容。
- `gameplay-review`：审查游戏规则、数值和结算。
- `ui-map-review`：审查触控、布局、地图、图标和中文文案。
- `release-check`：独立核验回归、安装路径和发布产物（SHA-256、ZIP 分卷、DEX）。
- `code-executor`：按用户需求和 Claude 施工单修改指定文件并验证，唯一的写入角色。

## Gemini 子代理

用户要求子代理改用 Gemini。Claude Code 自带子代理（`.claude/agents/`）的 `model` 只能填 Claude 模型，所以 Gemini 子代理用启动器运行：主代理在 Bash 中执行 `python3 .gemini/run_agent.py 角色 '任务'`。

- 六个角色及其说明与 `.codex/roles/*.toml` 相同。
- 五个审查角色用 Gemini CLI 的 `plan`（只读）模式；`code_executor_sol` 用 `yolo` 模式，只改任务指定的文件，不提交。
- 模型默认 `gemini-2.5-pro`，可用环境变量 `GEMINI_MODEL` 或 `--model` 改。
- 鉴权读环境变量 `GEMINI_API_KEY`，在云环境设置里添加。云环境已放行 `generativelanguage.googleapis.com`，并由环境的预装脚本安装 Gemini CLI。
- 主代理负责独立重建、跑回归、提交和推送。

```bash
python3 .gemini/run_agent.py read_only_analyst_sol '分析施工单与现有入口的冲突。'
python3 .gemini/run_agent.py code_executor_sol '按施工单修改指定文件并验证。'
```

## Antigravity 子代理（当前使用）

用户的 Gemini 和 Antigravity 都是订阅制，没有 API key，所以子代理改用 Antigravity CLI（`agy`），走订阅额度。主代理在 Bash 中执行 `python3 .antigravity/run_agent.py 角色 '任务'`。

- 六个角色及其说明与 `.codex/roles/*.toml` 相同。
- 五个审查角色用 `agy` 的 `plan` 模式（只读，不改文件）；`code_executor_sol` 用 `accept-edits` 模式，只改任务指定的文件，不提交。
- 无界面模式不能弹窗请求权限：启动器用 `--settings` 放行一组命令（审查角色只放行只读命令），并要求子代理每次只运行一条简单命令。被拒时加 `--log-file 路径` 排查。
- 模型默认 `gemini-4-neon-medium`（Gemini 4 Neon 中档），可用环境变量 `AGY_MODEL` 或 `--model` 改；`agy models` 列出可选模型。
- 安装：`curl -fsSL https://antigravity.google/cli/install.sh | bash`。云环境需放行 `antigravity.google` 和 `antigravity-cli-auto-updater-974169037036.us-central1.run.app`。
- 登录：每个新的云会话都要运行一次 `agy`，选 Google OAuth，用户打开登录链接后把授权码交给主代理输入；数据共享选项保持不勾选。
- 主代理负责独立重建、跑回归、提交和推送。

```bash
python3 .antigravity/run_agent.py dex_review_sol '核对 DEX 改动的方法签名、寄存器和旧存档兼容。'
python3 .antigravity/run_agent.py code_executor_sol '按施工单修改指定文件并验证。'
```
