# 文明时代2（AoC2）安卓模组 · 钢铁雄心4 / 凯撒帝国风格

简体中文。基于 Age of Civilizations II 安卓版，向钢铁雄心4看齐，剧本参照凯撒帝国（KR 1.7.1）。

当前开发版本为 **v399s3 · 八项规则与触控修复**，以用户提供的“陆军行军与燃油效率调整”版为底包。本次修复旧档 AI 设置、战争支持顾问、燃油征购、舰队岸轰、双段行军、战线失联、旧备战队列和 Android 双指取消。仓库的 `release/classes.dex` 同时包含 P0-01 剧本索引和 Earth 6,596 省开局归属修复。原作者边界下，云南在 1936 年选国页应为 28 省。4 倍地图的高程资源路径为 `assets/map/backgrounds/AoC2_3D/elevation.bin`，预期大小为 1,032,833 字节，CRC32 为 `8044214b`。

[当前 DEX 补丁、源码与手机验收](release/v399s3-lowrisk/修改清单与手机验收.md) · [开局归属修复](release/v399s3-kr-owners/安装与手机验收.md) · [P0-01 剧本索引修复](release/v399s3-p0-01/修改清单与手机验收.md) · [v399s3 原始 ZIP](release/v399s3/AoC2_v399s3_陆军行军与燃油效率调整.zip)

《世界大战的遗产》的完整剧本数据和各地对照见[上一版资源补丁记录](release/kaissreich-6596/安装与验收.md)。本版游戏在读取剧本时即可补齐旧归属。

## 目录

- `release/classes.dex`：当前版本的游戏代码，按原路径覆盖到安装包。
- `assets/frontline/` 提供 v392 的国策、政治、科研、将领、资源等 12 份历史配置。`focus392/` 包含国策显示索引及 30 张图集，安装 v392 时一并覆盖。
- `src/java/`：Claude 写或改的类源码（`Res322` 六种资源、`Kr322` KR 坐标资源、`Trade323` 新贸易界面、`EndTurn325` 按钮样式、`Navy320` 开局海军）。
- `scripts/`：对原版 DEX 的补丁脚本与构建脚本（`patch322.py`、`patch323.py`、`build322.sh` 等）。
- `tools/`：反汇编分析、调用解析检查（`resolve.py`）等工具。
- `data/` 提供 KR 州经纬度与地图坐标换算参数。`data/kr392/` 存放中文译名、图标源文件和美术署名。
- `notes/AoC2_对话记忆.md`：完整交接笔记（版本历史、设计决定、注意事项）。

## 历史版本

v392 沿用原有的 4 倍底图加载逻辑。每回合推进三个游戏日。只有事件、国策和实际宣战可以提高世界紧张度。八国、日本附庸及通用国策共 1,865 项均有中文标题和图标。游戏使用一套国策系统，兼容旧档。燃油明细和未编入集团军的师可以从顶栏查看。

[v392 安装补丁、完整源码和图标预览](release/v392/) · [v392 修改清单与紧张度计算规则](release/修改说明_v392.txt) · [v391 三天制换算与燃油规则](release/修改说明_v391.txt)

旧版安装沿用 v321 底包，仓库提供 Claude 改过或新增的文件，其余文件沿用 v321 安装包原样。

### 历史构建

v392 完整源码包内有 v391 的 DEX、国策配置和全部图标输入。在解压目录运行 `python3 -B scripts/build392.py --tools /你的工具链目录` 构建 DEX，然后运行 `python3 -B scripts/localize392.py base/frontline/focuses.json assets/frontline` 生成中文国策和图集。工具版本见本版修改清单。

早期版本的构建方式如下。
需要 smali/baksmali 3.0.4、r8lib.jar、JDK，以及 v321 源码包里的 `gen_stubs.py`。以上一版 `classes.dex` 反汇编为基线，依次运行补丁脚本，编译 `src/java` 下的新类并合并，回编为新的 DEX；构建后用 `tools/resolve.py` 检查所有新调用能解析。
