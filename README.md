# 文明时代2（AoC2）安卓模组 · 钢铁雄心4 / 凯撒帝国风格

简体中文。基于 Age of Civilizations II 安卓版，向钢铁雄心4看齐，剧本参照凯撒帝国（KR 1.7.1）。

当前发布为 **v399s6h · 剧本制作台 1.19（外置剧本编辑器）**。游戏补丁适用于已装 v399s6 Game 或 Runtime 包的 APK，只替换根目录 `classes.dex`；制作台 1.19 新增地图工作台、图层画笔、统一选省、内置 Earth 6596 地图和民族精神表达式可视化编辑，可直接覆盖安装 1.18（[KR-Studio-1.19.apk](release/v399s6h/KR-Studio-1.19.apk)）。[v399s6h 修改清单与手机验收](release/v399s6h/修改清单与手机验收.md)

上一版 **v399s6f · 贸易“待下次结算”修复** 已包含在本版中。[v399s6f 修改清单与手机验收](release/v399s6f/修改清单与手机验收.md)

上一版 **v399s6d · 军队调拨面板** 已包含在本版中。[v399s6d 修改清单与手机验收](release/v399s6d/修改清单与手机验收.md)

上一版 **v399s6c · 小地图修复、弹窗页签、外交页签直达** 已包含在本版中。[v399s6c 修改清单与手机验收](release/v399s6c/修改清单与手机验收.md)

上一版 **v399s6b · 全局触控、外交整屏面板与法律与政党整屏面板** 已包含在本版中，v399s6a 的修复也一并包含。[v399s6b 修改清单与手机验收](release/v399s6b/修改清单与手机验收.md) · [v399s6a 修改清单与手机验收](release/v399s6a/修改清单与手机验收.md)

其下为 **v399s6 · 剧本制作台 1.17** 的完整包。已有 Earth 6596 游戏基底可使用完整游戏包和官方 KR，保留自定义剧本时请选择 Runtime 包。作者离线编辑可打开带共享目录和国策图集的制作台剧本 ZIP。[安装与验收](release/v399s6/安装与验收.md) · [剧本与依赖说明](release/v399s6/剧本与依赖说明.md)

旧版 v399s5 政党资料说明中「从原游戏 APK 一次更新」的累计 ZIP 属于增量包，仍需已有的完整 KR 和共享资料。首次更新 Earth 6596 游戏基底请按 [v399s6 安装说明](release/v399s6/安装与验收.md) 操作。

此前的 **v399s3 · 剧本编辑器与制作台互通** 提供游戏 APK 的 `classes.dex` 增量供已装完整文件版的玩家使用。[旧版安装与双向编辑](release/v399s3-editor-interop/安装与双向编辑.md)

上一套 **v399s3 · 剧本与配置文件优先（安卓启动修复）** 中，已装 `3750828`、启动时看到 `Game_Scenarios` 校验失败的玩家，可用对应的小补丁更新 APK 的 `classes.dex`。[安卓启动修复与升级步骤](release/v399s3-file-authority/安卓启动修复.md) · [完整补丁、分卷与剧本修改清单](release/v399s3-file-authority/安装与修改清单.md)

此前的 **v399s3 · 新版贸易面板修复** 已包含在本版中。顶栏「贸易」和生产页进入同一个新版主页。普通横屏可直接比较卖家，窄窗口使用紧凑布局。「更多」保留炼油厂、按国家浏览和高级订单。本次修复覆盖禁运后的订单、批数上限、预算误写、触控和省电重绘。

本版沿用的资源基线为 **v399s3 · 省份资源恢复**，以用户提供的“陆军行军与燃油效率调整”版为底包，包含此前的 P0/P1、地图归属与触控修复。本次修复 Earth 4,397 省与 6,596 省两版之间的剧本与存档资源读取，并让同图中已确认的资源省在其余记录待审核时正常显示。原作者边界下，云南在 1936 年选国页应为 28 省，1984 号省应显示每回合铝 150、钨 95。4 倍地图的高程资源路径为 `assets/map/backgrounds/AoC2_3D/elevation.bin`，预期大小为 1,032,833 字节，CRC32 为 `8044214b`。

[上一版贸易到货补丁](release/v399s3-trade-arrival/修改清单与手机验收.md) · [本次分级审计与手机验收](release/v399s3-trade-desk-fixes/修改清单与手机验收.md) · [Claude 原贸易面板](release/v399s3-trade-desk/修改清单与手机验收.md) · [钢4原料贸易](release/v399s3-trade/修改清单与手机验收.md) · [省份资源恢复](release/v399s3-resources/修改清单与手机验收.md) · [七项 P0/P1 修复](release/v399s3-critical/修改清单与手机验收.md) · [八项规则与触控修复](release/v399s3-lowrisk/修改清单与手机验收.md) · [开局归属修复](release/v399s3-kr-owners/安装与手机验收.md) · [P0-01 剧本索引修复](release/v399s3-p0-01/修改清单与手机验收.md) · [v399s3 原始 ZIP](release/v399s3/AoC2_v399s3_陆军行军与燃油效率调整.zip)

《世界大战的遗产》在新开局时直接读取所选剧本的完整归属表，玩家设置的中立省也会保留。旧版 4,397 项归属表需要在对应的 Earth 6,596 剧本副本中通过 `scripts/install_kaissreich_owners.py --extend-short` 离线补齐。[本版安装与验收](release/v399s3-file-authority/安装与修改清单.md) · [作者原始归属对照](release/kaissreich-6596/安装与验收.md)

## 目录

- `release/classes.dex` 是当前版本游戏 DEX（v399s6h）。
- `assets/map/Earth/scenarios/kaissreich/` 存放当前 KR 剧本，含开局、国家归属、国策、事件和铁路。改好该目录后即可重新打包。
- `assets/frontline/` 提供通用国策、政治、科研、将领、资源等共享配置。`focus392/` 包含国策显示索引及 30 张图集。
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
