# v399s20 · 陆战推进、整补和看海详情

[手机覆盖补丁](release/v399s20/AoC2_v399s20.zip) · [模拟对照](release/v399s20/模拟对照.md) · [验证记录](release/v399s20/验证记录.txt) · [全 DEX 审计数据](release/v399s20/dex-audit.json) · [SHA-256](release/v399s20/SHA256SUMS.txt)

接续 `codex/v399s15-hoi4-complete` 上的 [v399s19](HANDOFF_CODEX_v399s19.md)（`87121f45ff60`）。画线手势、阶段切换、顶栏跳转、阵营援军及条约履约沿用上一版。普通陆战和自动下令规则会作用于旧档中的战争。**升级前先备份原 APK、配置和存档。**

## 手机安装

1. 需要含 v399s9 或后续兼容地图、字体及游戏资源的 APK。上方 ZIP 是覆盖补丁，需要自行合入兼容宿主。
2. 下载完整 ZIP 即可。也可下载[第一卷](release/v399s20/分卷/AoC2_v399s20.zip.001)和[第二卷](release/v399s20/分卷/AoC2_v399s20.zip.002)，同目录从 `.001` 打开，或按顺序二进制拼接。解压后第一层应为 `classes.dex` 和 `assets/`。
3. 将 `classes.dex` 放在 APK 副本根目录替换原文件。已装完整 v399s18 或 v399s19 资源时只需这一步。其他兼容版本按原路径合并 `assets/UI/`。保留其余 DEX、原资源和自定义配置，避免套两层 `assets`。
4. 使用与原安装匹配的签名保存并安装。签名不匹配时保留原安装及数据，避免丢档。完全退出再启动，先用存档副本验证。
5. 回退时恢复原 APK、配置和旧档。已经结算并保存的损失、调动和领土变化不会随替换 DEX 自动撤销。

## 看海模式

![以测试国家展示生产页的离屏示意](release/v399s20/preview.png)

进入看海模式后，点左上国旗或省份信息里的旗帜。「全部国家」可以直接选择无领土国家。点「上一国」「下一国」在同一分类比较各国。「上页」「下页」逐页查看，长名单支持跳十页。「刷新」重新取数，标题显示快照回合。关闭键、返回键或点面板外可退出。

| 分类 | 可以查到的内容 |
| --- | --- |
| 内政 | 领袖、党派、顾问、精神、法案、决议冷却、政治点、稳定度、基础战争支持度 |
| 外交 | 同盟、附属关系、条约、交战国、战争记录与双边关系 |
| 国策科研 | 进行中、暂停、已掌握项目，进度、分支、前置与互斥关系 |
| 经济 | 工厂、省份、建设队列、资源、贸易和旧版账面记录 |
| 生产 | 装备分类、型号、产量、库存、优先级、生产线、补给与燃油 |
| 陆军 | 编制、集团军、将领、各师状态、行军、补给、招募、前线与计划 |
| 海军 | 各国舰队、舰种、任务、位置、航程、预备舰艇、船坞与建造队列 |

- 面板内切国仅改变浏览对象。地图点省仍按原看海逻辑改变当前观察国。详情保留快照，自动过回合时可继续翻页。正常玩家沿用原情报权限。
- 看海时隐藏事件交互、消息按钮和完成提醒，后台国家仍处理事件。国策和科研中的已完成状态可查。查阅不会给被观察国下达命令。
- 中立舰队从「全部国家」的「海军」页查看，海图图标沿用原分组。人力采用最近一次记录，战争支持度展示基础值。缺记录时显示未记录或原编号，避免浏览时触发结算或创建新数据。
- 图中使用测试国家、模拟字宽与桌面字库，布局和生产行由本版代码生成。手机上的字体与缩放可能不同。

## 为什么战线能动，也可能停下

- 单路评估同时参考实战的前排、守方组织度压力和预备队。AI 可以组合进攻来源，受燃油、战宽、补给、库存与守备限制。旧的首轮单路逻辑沿用筛选后的名单。三至四路整组超出库存时，最多再评估六组双路组合，最终只提交一次合攻。
- 地块较粗，保留三倍基础战宽。以基础宽度 80 的平原为例，单方向有效宽度为 240，可容纳 12 个宽 20 的师或 8 个宽 30 的师。过宽的预备队不会一起吃首轮前排磨损。既有编制可以继续用。
- 势均力敌、补给连通且组织度足够时，计划准备和有效多方向进攻可降低攻方组织度压力，合计最多 9%。不保证强攻一定取胜。大量预备队和高堑壕仍有效。
- 玩家普通进攻计划只有在同计划的后备师能实际接防等条件都满足时，才放行受侧翼威胁的最后一师。组合命令遭拒时撤回本批临时命令。原版仍可能继续执行独立补线。状态栏有时仍会保留先前的单路胜算提示。
- 孤师攻占省份后，若没有后援且下一省空虚，当回合暂停自动追击，下一回合重判。手动命令保留。铁路到站单独识别，标记仅存在本局内存中。恰在到站和自动发令之间重载，可能保守地多等一次。

## 装备与库存

普通陆战每天对实际参战师按人员损失结算后再计磨损。令 `r` 为当日损员占当日损失前人数的比例。按各类剩余装备计算，攻方磨损率为 `min(5%, 2.2% + 1.15 × r)`，守方为 `min(2.4%, 0.75% + 0.60 × r)`。进攻通常更费装备，双方实际总损失仍受人数、编制、作战天数和伤亡影响。独立补给槽按原规则结算。重装备战报按当日增量计入，避免把前一天损失再记一遍。

| 普通 AI 陆战 | 每个出击师、每种必需装备的最低配发率 | 可供现役补装的分类库存 |
| --- | ---: | --- |
| 开始或恢复进攻 | 85% | 补齐缺口后另留该类需求量的 28% |
| 继续交战 | 70% | 补齐缺口后另留 14% |

配发率按现有人员和编制的需求量计算。库存要扣除优先征兵等预占，并考虑已下达的进攻命令。检查本身不扣库，补装走原结算。28% 是按高消耗样本选取的缓冲，实际能支撑的天数随战况变化。低于续战条件时，在本轮交战结算后停止自动续攻。补齐后仍要通过原胜算、通行和补给检查。防守、友地调动、玩家手动进攻和独立登陆流程不套用上述 AI 开战门槛。

## 构建与复验

在仓库根目录执行，替换本地工具目录。使用 Python 3.12、JDK 17、D8 8.5.35、smali 和 baksmali 3.0.4。模拟所需 dex2jar、ASM 及 libGDX 核心库通过 `--download` 从 Maven Central 获取，按固定 SHA-256 校验。已有依赖缓存时可去掉该选项。测试输出放在仓库外。

```sh
set -eu
export JAVA_HOME=/workspace/aoc2_tools/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"
TOOLS=/workspace/aoc2-toolchain
WORK=$(mktemp -d)
DEX=release/v399s20/classes.dex
python -B scripts/build_v399s19.py --tools "$TOOLS" --jdk "$JAVA_HOME" --output "$WORK/s19.dex" --keep-smali "$WORK/s19"
cmp "$WORK/s19.dex" release/v399s19/classes.dex
python -B scripts/gpt378a/gen_stubs.py "$WORK/s19" "$WORK/api.jar" --declared-exceptions
python -B scripts/build_v399s20.py --tools "$TOOLS" --jdk "$JAVA_HOME" --keep-smali "$WORK/s20"
python -B tests/run_v399s20_sim.py --deps "$WORK/lib" --download --output "$WORK/sim"
GDX="$WORK/lib/gdx.jar"
WHOLE="$WORK/sim/whole20.jar"
python -B tests/test_v399s20_build.py --smali "$WORK/s20" --dex "$DEX"
python -B tests/test_v399s20_scope.py --baseline "$WORK/s19" --smali "$WORK/s20"
for area in advance balance pace
do
  python -B "tests/test_v399s20_${area}.py" --smali "$WORK/s20"
done
for area in ai stock
do
  python -B "tests/test_v399s20_${area}.py" --smali "$WORK/s20" --jar "$WHOLE" --gdx "$GDX"
done
python -B tests/test_v399s20_wear.py --smali "$WORK/s20" --api "$WORK/api.jar" --whole-jar "$WORK/sim/whole19.jar" --lib "$WORK/lib"
python -B tests/test_v399s20_spectator.py --smali "$WORK/s20" --api "$WORK/api.jar" --whole-jar "$WHOLE" --gdx "$GDX"
python -B tests/test_v399s20_country.py --api "$WORK/api.jar" --whole-jar "$WHOLE" --gdx "$GDX"
python -B tests/test_v399s20_economy.py --api "$WORK/api.jar" --whole-jar "$WHOLE"
python -B tests/test_v399s20_forces.py --api "$WORK/api.jar" --whole-jar "$WHOLE" --lib "$WORK/lib"
javac --release 8 -encoding UTF-8 -cp "$TOOLS/jars/*" -d "$WORK" tests/v399s19/DexRegisterAudit.java
java -Xmx2G -cp "$TOOLS/jars/*:$WORK" DexRegisterAudit "$DEX"
python -B scripts/audit_v399s19.py "$DEX" --output "$WORK/audit.json"
cmp "$WORK/audit.json" release/v399s20/dex-audit.json
python -B scripts/package_v399s20.py
python -B scripts/package_v399s20.py --verify
```

本版由固定 v399s9 基座叠加至 s20。直接运行 `scripts/build_v399s15.py` 或 `scripts/build_v399s19.py` 分别构建历史版 s18 和 s19。专用模拟脚本读取 s19 与 s20 的主 DEX，输出每版两份 CSV 和两份下单探针记录。发布的 CSV 按先旧后新拼接，表头只保留一次。寄存器检查脚本沿用 s19，输出中 `s19` 为附加的旧类调用计数，全 DEX 范围见 `total` 和 `analyzed`。

实机验收优先看长局前线推进、工厂持续生产后的补装周期、自动过回合期间切换国家和大国名册的翻页速度。保留同一个开战前存档副本，便于复查。
