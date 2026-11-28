# 文明时代2（AoC2）安卓模组 · 钢铁雄心4 / 凯撒帝国风格

简体中文。基于 Age of Civilizations II 安卓版，向钢铁雄心4看齐，剧本参照凯撒帝国（KR 1.7.1）。

当前版本：**v391**，每回合推进三个游戏日。此次加入八国 KR 国策、日本附庸国策、燃油收支和未编组师的一键选择。

[v391 安装补丁与完整源码](release/v391/) · [v391 修改清单与紧张度计算规则](release/修改说明_v391.txt)

## 目录
- `release/classes.dex`：当前版本的游戏代码，按原路径覆盖到安装包。
本仓库只放 Claude 改过或新增的文件；其余文件沿用 v321 安装包原样。
- `assets/frontline/`：按原路径覆盖到安装包。v391 提供国策、政治、科研、将领、资源等 12 份配置。
- `src/java/`：Claude 写或改的类源码（`Res322` 六种资源、`Kr322` KR 坐标资源、`Trade323` 新贸易界面、`EndTurn325` 按钮样式、`Navy320` 开局海军）。
- `scripts/`：对原版 DEX 的补丁脚本与构建脚本（`patch322.py`、`patch323.py`、`build322.sh` 等）。
- `tools/`：反汇编分析、调用解析检查（`resolve.py`）等工具。
- `data/`：KR 州经纬度与地图坐标换算参数。
- `notes/AoC2_对话记忆.md`：完整交接笔记（版本历史、设计决定、注意事项）。

## 构建
v391 的完整源码压缩包附带 v390 基线和数据输入。解压后运行 `python3 -B scripts/build391.py --tools /你的工具链目录`。国策生成命令见本版修改清单。

早期版本的构建方式如下。
需要 smali/baksmali 3.0.4、r8lib.jar、JDK，以及 v321 源码包里的 `gen_stubs.py`。以上一版 `classes.dex` 反汇编为基线，依次运行补丁脚本，编译 `src/java` 下的新类并合并，回编为新的 DEX；构建后用 `tools/resolve.py` 检查所有新调用能解析。
