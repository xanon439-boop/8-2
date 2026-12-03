# 核验记录与复跑方法

[返回审计报告](../audit.md) · [复跑脚本与测试夹具](reproduce.zip) · [JVM 实际输出](jvm-results.txt) · [DEX 扫描摘要](dex-link-summary.txt) · [逐项边界记录](dex-link-detail.tsv)

## 输入与工具

- 用户原始 ZIP 的 SHA-256 为 `8dd6b48d1ca7420f2fc1e0ef3b6cf7daf124f84c320f912bb32b0d98604b05be`。其中唯一文件 `classes.dex` 的 SHA-256 为 `60f819aeda36504ac6b12dc71d0cdbe16a5bc068ab9f2955ca0faa96def3e591`。仓库基线提交为 `10e8ce9312c833fb9a3dc4f744780b8236cbb548`。
- 使用 baksmali 3.0.4 对原始 DEX 直接反汇编。命令参数为 `disassemble --debug-info false --accessor-comments false --sequential-labels -j 2`。下文行号按这一输出定位，同名 smali 对应同名类。
- 行为实验使用 dex2jar 2.4.28 将同一 DEX 转译到 JVM，再由 Temurin JDK 21 运行。各试验只提供列明的环境替身和输入。涉及 Android 事件派发、窗口和启动失败页的外层路径另由 smali 核对。

## 四组行为实验

| 复核项 | 使用的原方法与替身 | 本轮真实输出 |
| --- | --- | --- |
| 首个自建剧本 | 原 `ScenarioEvents399s.updateIndex`、`Game_Scenarios.loadGame_Scenarios` 及 libGDX 文件/JSON 读取。两个临时文件根模拟 internal/local，采用最小 CFG、Game、AoCMap 和 EventsManager。一个内置和一个自建剧本都具有合法元数据 | 无本地索引时启动读取通过。原更新方法写出 `builtin;custom;` 后，参数 false 和 true 各抛一次相同越界。只将本地索引改为 `custom;` 后，原读取方法再次通过。启动界面置 −1 和显示失败页属于外层静态证据 |
| 战役存档恢复 | 原 `SaveDisk399s.put / prepare / replace / recover` 与 `DeleteDisk399s.prepare / detach / publishIndex / recover`。使用真实临时目录及两个普通分片，文件内容用于区分代次 | 未 ready 时清暂存、旧盘完整；ready 后首片已发布时恢复成功。将另一待发片改为错误内容后校验失败，磁盘已混代且 ready 留存。删除在索引替换前中断会恢复原槽，在索引替换后中断会前滚清理。同地图健康槽的 UI 影响由 `SaveStore399s` 调用链推导 |
| 三日回合事件 | 真实 `EventsManager.checkEvents → Calendar398k.scan`、普通 `Event_GameData` 和日期比较。替换随机标签来源，在“进入事件条件判断”处记次数；按实际三日节奏设置采样日期 | 1、4、7 日扫描时，2 日单日事件进入 0 次，4 日单日事件进入 1 次。将采样日设为 2 日后前者进入 1 次。另用原 `EventClock399s.day / date` 验证该游戏固定 365 日历从 1900 到 2000 年的全部 36,865 天可往返 |
| 地图触控取消 | 真实 `MapPinch385.down / mapDown / route / clear` 与 Android 输入后端收到取消后实际调用的 `Gesture379a.systemCancel`。CFG 模拟当前为游戏视图，用 Touch 观察进入哪一个重载 | 先按指针 0、1，取消后再次只按 0 并移动，进入四参数双指 MOVE，仍带旧的第二指 (590, 240)。对照组显式清理后进入三参数单指 MOVE。Android 的 MotionEvent、真实触摸屏及 GPU 未参与此实验 |

复跑包中的 `run.sh` 使用新的临时目录，分别编译三组互相隔离的平台替身和四个实验入口。执行以下命令需要安装 JDK 21 与 dex2jar 2.4.28，并在临时目录提供上述 SHA-256 对应的原 DEX。

```sh
unzip reproduce.zip -d review
d2j-dex2jar.sh -f -o v399s3.jar classes.dex
bash review/run.sh v399s3.jar
```

对原 DEX 的链接检查不经过 JVM 转译。使用 Python 3 和 baksmali 3.0.4 及各依赖 JAR 的目录，可这样运行。

```sh
bash review/links/run_link_audit.sh classes.dex /path/to/baksmali-jars
```

## 静态范围与复核锚点

独立执行两次全库扫描，摘要与逐项 TSV 均逐字节相同。原 DEX 有 55,257 个字符串、10,021 个类型 ID、10,169 个原型、30,063 个字段 ID 和 57,525 个方法 ID。扫描检查签名解析、内部继承/接口、调用和字段指令种类、参数字宽及寄存器边界。541,916 处可执行调用中，369,002 处直接解析、1,699 处经继承解析、171,120 处拥有者在 DEX 外、95 处依赖外部祖先。352,298 处可执行字段访问中，351,035 处直接解析、825 处经继承解析、438 处为外部拥有者。还存在 3,536 处方法及 4 处字段的非指令引用。

23 项缺少内部具体实现按“接收类 × 方法签名”计数，分布在七个 libGDX Android 后端类；另有 9 项的实现可能在外部父类。例子可查 `Graphics.getGL32`、`GLProfiler.<init>` 与 `AndroidGraphics`。欲验证 ART 寄存器类型流、反射、JNI、AndroidX 依赖、Manifest 启动路径与真实资源装载，需要配套 APK。

| 报告项 | smali 定位（行号为方法声明或关键调用） |
| --- | --- |
| P0-01 | `ScenarioEvents399s.updateIndex` 479；`Game_Scenarios.loadGame_Scenarios` 12710；`Menu_InitGame.loadAssets` 2464、`reportStartupFailure` 9005 |
| P0-02 / 03 | `ScenarioEvents399s.write` 649；`Game.saveScenarioResult399s` 125859；`PBManager.saveScenarioBuffs` 5195；`SaveDisk399s.recover` 1501；`SaveStore399s.recoverAndRead / rows` 663、733 |
| P1-01 / 02 / 03 | `Turn_NewTurn.doAction` 2904、4808；`Calendar398k.scan` 489；`Game` 恢复标签 116887、118418；`GuardResearch398n.extend` 15；`PartyElections.openingDate` 2276；`Game` 写侵略性 117994 |
| P1-04 / 05 | `Advisors.warSupportBonus` 2780；`WarSupportRules.valueAtBase` 786；`PoliticalPower.baseGain390` 262；`DecisionDesk.purchaseEquipment` 941；`FuelStorage.limited / post` 2139、2203 |
| P1-06 / 07 / 08 | `ShoreSupport399s.bombardment` 196–312；`DivisionCombat.turnlogBody_strength` 6435–6467；`NavalSettlement.deliverTransports / step` 885、2191；`LandingCombat.retreatCountry / stranded` 791、2748；`MobileReserve.allowed / settlementAllowed / via` 75、1478、1689 |
| P1-09 / 10 / 11 / 12 | `ArmySlots.followFront / nearestFront` 1408、1641；`WarRepair195.pendingTreaty`、`DiplomacyManager.acceptPeaceTreaty`、`WarDiplomacyRules.checkAllWarsCapitulation`；`Turn_NewTurn.doAction` 3991–4091；`Projects398k.tick` 384–397、`Kr398g.base399g` 1162–1232 |
| P2-01 / 02 / 03 / 04 | `Gesture379a.systemCancel` 860；`MapPinch385.clear / down` 406、437；`MenuSurface.begin / resize` 150、504；`Margin358.measure / resize` 171、487；`FieldTouch.selectionBar` 9632；`Command376.draw` 605–682 |
