# 文明时代2（AoC2）安卓模组 · 钢铁雄心4 / 凯撒帝国风格

简体中文。基于 Age of Civilizations II 安卓版，向钢铁雄心4看齐，剧本参照凯撒帝国（KR 1.7.1）。

当前版本：**v326d**

## 目录
- `release/classes.dex`：当前版本的游戏代码，按原路径覆盖到安装包。
- `assets/frontline/`：模组配置（国策、科研、开局海军、KR 资源坐标表 `kr_resources.json`、资源图标等），覆盖到安装包的 `assets/frontline/`。
- `src/java/`：模组新增的辅助类源码（如 `Res322` 六种资源、`Kr322` KR 坐标资源、`Trade323` 新贸易界面）。
- `scripts/`：对原版 DEX 的补丁脚本与构建脚本（`patch322.py`、`patch323.py`、`build322.sh` 等）。
- `tools/`：反汇编分析、调用解析检查（`resolve.py`）等工具。
- `data/`：KR 州经纬度与地图坐标换算参数。
- `notes/AoC2_对话记忆.md`：完整交接笔记（版本历史、设计决定、注意事项）。

## 构建
需要 smali/baksmali 3.0.4、r8lib.jar、JDK。以上一版 `classes.dex` 反汇编为基线，依次运行补丁脚本，编译 `src/java` 下的新类并合并，回编为新的 DEX；构建后用 `tools/resolve.py` 检查所有新调用能解析。
