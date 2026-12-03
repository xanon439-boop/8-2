# 项目角色调度

主代理按任务选择角色。`read_only_analyst_sol` 分析施工单和现有入口，`dex_review_sol` 审查 DEX、smali 和存档兼容，`gameplay_review_sol` 审查规则与数值，`ui_map_review_sol` 审查界面和地图，`release_check_sol` 独立核验发布产物。`code_executor_sol` 按用户需求和 Claude 施工单修改指定文件。

项目启动器为五个审查角色分配只读沙箱，为写入角色分配工作区写入沙箱。内置子代理沿用父会话的沙箱，角色 TOML 在内置会话中只约束角色分工。启动器依赖 Python 3.11 或更新版本及 Codex CLI，从项目根目录运行 `python3 .codex/run_agent.py 角色 '任务'`。

```bash
python3 .codex/run_agent.py dex_review_sol '核对 DEX 改动的方法签名、寄存器和旧存档兼容。'
python3 .codex/run_agent.py code_executor_sol '按施工单修改指定文件并验证。'
```

按原有命名、指定步骤和代码风格执行施工单，遇到语法冲突或致命错误时先暂停并指出问题。交付完整函数或文件，并用不超过三行确认修改项。
