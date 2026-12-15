# v399s19 · 地图导航、画线与同盟协防

[下载手机覆盖补丁](release/v399s19/AoC2_v399s19.zip) · [地图与顶栏](release/v399s19/preview.png) · [画线指引](release/v399s19/画线指引.png) · [全 DEX 审计](release/v399s19/DEX审计.md) · [验证记录](release/v399s19/验证记录.txt) · [SHA-256](release/v399s19/SHA256SUMS.txt)

本版接续 `codex/v399s15-hoi4-complete` 上的 [v399s18](HANDOFF_CODEX_v399s18.md)（`b0a7978edb5d`）。新规则会影响正在进行的战争。**用存档副本试跑第一回合**，确认外交和调兵结果后再继续长局。

## 手机安装

1. 准备包含 v399s9 或后续兼容资源的游戏 APK。先备份原 APK、存档和自定义配置。补丁需使用宿主地图、字库及原有资源，无法直接安装。
2. 下载上方整包即可。若下载受限，可单独下载[第一卷](release/v399s19/分卷/AoC2_v399s19.zip.001)和[第二卷](release/v399s19/分卷/AoC2_v399s19.zip.002)，放在一起从 `.001` 打开，或按序二进制拼接后再解压。解压第一层应有 `classes.dex` 和 `assets/`。
3. 在 APK 副本根目录替换 `classes.dex`。若 v399s18 的 8 张贴图和 14 份配置已经齐全，至此即可。其余兼容版本按原路径合并 `assets/UI/`，保留同名自定义配置、`classes2.dex` 和其他资源。不要删除原目录，也不要套两层 `assets`。
4. 用与现有安装匹配的签名保存并覆盖安装。签名不匹配时保留原安装与数据。彻底退出再启动。
5. 回退时恢复原 APK、配置和升级前的存档。换回旧 DEX 不能撤销已经写入存档的参战、领土和调动结果。

## 画一条能执行的陆上战线

![普通陆军的分阶段操作示意](release/v399s19/画线指引.png)

1. 选中集团军，点「画前线」，沿边境拖动。新建成功后可直接接画目标，只想防守就点「只留前线」。已有多条战线时先选中要改的那一条。
2. 在目标区域拖画进攻线。首次保存会打开「本线计划」，可核对师数、状态、准备加成和后续阶段数。缺兵时先「配兵」。保存目标后要主动启动。
3. 要分段推进，点「追加阶段」，拖出下一段再点「完成」。点「执行本线」只启动当前计划。等待开战时保留集结和守备，执行计划本身不会宣战。
4. 开战后按回合检查接敌和目标归属。当前阶段目标全部由己方或友方控制时转入下一阶段。最后一段完成后保留目标并守线，同一战争中目标再失守时可重新推进。停战后结束该次进攻，复战需重新启动。
5. 「暂停本线」停止后续进攻，原有布防仍可继续。分段暂停的师和已有手动行军或铁路路线的师不会被补员流程重新派走。修改执行中的进攻线，松手先看预览，再选继续执行或暂停。切换、编辑端点、调整进攻倾向或删除本线从「调整」进入。删除仍需确认。

手机指挥栏随选中状态切换，窄屏会换行。图中线条、箭头和按钮比例为说明用途。实际行军仍受通行、地形、补给、组织度和已有命令影响。正常补线查找两圈，完全失联时最多找五圈，单次搜索上限 256 个节点。长期显示「前线失联」时可重新画线。元帅组、后撤线和登陆沿用原流程。

## 地图与顶栏

[查看模拟地图和入口对照图](release/v399s19/preview.png)。菜单用金色边签标记已选模式，列表滚动后标题仍可显示当前模式。宽度不足时回退原题头。海军压力图有效时暂停覆盖其色层的海面特效，退出该模式后恢复。开关沿用 `assets/UI/v399s16_visual/visual_overhaul_config.json` 的 `enabled` 和 `hud_steel_skin`。

| 轻触顶栏数据 | 打开 | 轻触顶栏数据 | 打开 | 轻触顶栏数据 | 打开 |
| --- | --- | --- | --- | --- | --- |
| 政治点 | 决议 | 外交 | 外交面板 | 稳定度 | 政治总览 |
| 战争支持 | 经济法 | 人力 | 征兵法 | 燃油 | 石油贸易 |
| 民用工厂 | 建设 | 军用工厂 | 生产 | 船坞 | 造船 |

工厂数据共用一格，按下与松手须在同一分区。长按约 450 毫秒看说明，拖走、取消或弹窗遮挡时不跳页。

## AI 如何协防

- **参战**　每回合检查现有战争。独立 AI 可为与自己同阵营的原防守方加入防守，进攻方的盟友不会因此自动加入。玩家仍通过原外交或参战入口自行决定。先前签订的防御条约、独立保障照常自动履约。
- **例外**　不强行加入有外交冲突、停战、和谈、待处理参战请求或原生入口会跳错战争的局面。若与第二及后续进攻方仍有任一方向的军事通行权，待通行权结束再检查。每轮最多检查 128 场战争、8,192 对关系，最多发起 16 次加入，轮换起点。
- **派兵**　实际援军要求双方已经共同对敌，并且存在可通行、有补给的陆路。优先受威胁的首都和空缺防线。优先续派已在友境的部队，本国边境、首都、港口、堡垒和重要厂矿保留守备。补给或撤退条件恶化时允许原撤离流程接手。
- **限额**　符合条件的本国陆军不足 4 个师时不新增外派。按四分之一计算外派余量，扣除已在外及已下达的跨境调动。每国每回合最多下达 3 条援助移动命令。每条路径最多 12 步，按回合逐步移动，每轮搜索最多 1,024 个省份。无路、超载或本土兵力不足时可能只参战，暂时没有援军到达。
- **配置**　沿用 `assets/UI/v399s11_ai/ai_warfare_config.json` 的 `land.enabled`，默认开启。设为 `false` 后重启会同时关闭原 s11 陆战增强与本次新增 AI 规则。若使用本地配置，优先检查本地同名文件。旧版条约义务不受这个开关控制。

## 构建与复验

使用 Python 3.12、Temurin 17、D8 8.5.35、smali 与 baksmali 3.0.4。路径按本地环境替换。下列命令在仓库根目录执行，导出目录选全新的空路径。无缓存构建会先核对 `release/v399s9/classes.dex`，依次应用 s10 至 s19。

```sh
set -eu
JDK=/workspace/aoc2_tools/jdk-17.0.21.1+2
TOOLS=/workspace/aoc2-toolchain
export PATH="$JDK/bin:$PATH"
WORK=$(mktemp -d)
DEX=release/v399s19/classes.dex
python -B scripts/build_v399s19.py --tools "$TOOLS" --jdk "$JDK" --keep-smali "$WORK/s19"
python -B scripts/build_v399s15.py --tools "$TOOLS" --jdk "$JDK" --output "$WORK/s18.dex" --keep-smali "$WORK/s18"
cmp "$WORK/s18.dex" release/v399s18/classes.dex
python -B tests/test_v399s19_scope.py --baseline "$WORK/s18" --smali "$WORK/s19"
python -B tests/test_v399s19_build.py --smali "$WORK/s19" --dex "$DEX"
python -B tests/test_v399s19_audit.py
for area in hud modes orders line_input advance ai defense
do
  python -B "tests/test_v399s19_${area}.py" --smali "$WORK/s19"
done
javac --release 8 -encoding UTF-8 -cp "$TOOLS/jars/*" -d "$WORK" tests/v399s19/DexRegisterAudit.java
java -Xmx2G -cp "$TOOLS/jars/*:$WORK" DexRegisterAudit "$DEX"
python -B scripts/audit_v399s19.py "$DEX" --output "$WORK/audit.json"
cmp "$WORK/audit.json" release/v399s19/dex-audit.json
python -B scripts/package_v399s19.py
python -B scripts/package_v399s19.py --verify
```

`scripts/build_v399s15.py` 直接运行仍输出 s18。s19 的入口为 `scripts/build_v399s19.py`，会按顺序调用 8 个 `scripts/v399s19_*.py` 补丁。先应用 `orders` 再应用 `line_input`，二者分别处理 `LineDesk397u` 的不同方法。源码见 `src/v399s19-gameplay/`。发布清单中资源相对仓库根目录，DEX、ZIP 和分卷相对发布目录，使用打包脚本的 `--verify` 统一校验。

## 手机验收重点

使用同一存档副本对比 s18 和 s19，记录 Android 版本、横屏分辨率和 UI 缩放。先试地图菜单滚动、海军压力图退出、三种工厂之间滑动取消和顶栏弹窗遮挡。再试空编制配兵返回、两条战线各自启动暂停、改线、撤销、追加阶段和抵达终点后的驻守。最后核对一次玩家无条约、一次玩家已有防约、一次多国参战及断供撤离，读回同一回合存档。完整安装、实际字体和触控、Android 17 ART、长局耗时及发热仍需手机确认。
