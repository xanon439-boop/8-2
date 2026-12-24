# v399s22 · 看海模式的单国图表

[手机覆盖补丁](release/v399s22/AoC2_v399s22.zip) · [仅主 DEX](release/v399s22/classes.dex) · [完整长图](release/v399s22/preview.png) · [小屏首屏](release/v399s22/preview-720.png) · [验证记录](release/v399s22/验证记录.txt) · [SHA-256](release/v399s22/SHA256SUMS.txt)

## 在游戏中查看

在看海模式下点选一个省份，再点左上国旗。原来左侧显示各国简表的位置现在只显示所选国家。看国名可以核对当前观察对象。手指在左栏上下滑动即可看完全部内容。页面没有翻页按钮、可点击的分类菜单或全屏遮罩。

切换国家时收起菜单，点另一国省份，再开国旗菜单。数值在每次打开时读取，想看最新数字时重新打开即可。没有有效选择时会提示先在地图上选择国家。滑动图表不会切国、发出指令或扣除装备。

顶部仍有控制台输入框、存档与统计图标。右侧「选项」里可以存档和退出到主菜单。普通玩家保留决议。看海时继续隐藏事件交互和完成提醒。

![单国完整图，数据为示例](release/v399s22/preview.png)

预览使用虚构国家和测试数据，以转译后的游戏类绘制左栏。图中使用桌面字体和替代国旗，长图把滚动内容展开，手机上每次只看到其中一段。

## 看局势

示例里的海岬共和国有两件事值得留意。执政党领先最大在野党 6.4 个百分点，但赤松岭的叛乱风险达到 68.7%。往下看，这个国家在建的军厂是民厂的两倍，消费品短缺却让军工减产 12%。这些信息都从选中国家的现有记录汇总。政局、科研和地方情况放在前面，长篇的装备明细放在最后。部分存档没有某组资料时会省略该组或标为无记录。

| 区域 | 在游戏中怎么看 |
| --- | --- |
| 朝野支持 | 同一条上对比执政党、最大合法在野党和其余份额。标题显示前两者相差多少个百分点。没有合法对手时只画执政党支持率。图表不预测选举结果。 |
| 地方民情 | 标出幸福度最低和叛乱风险最高的地区。幸福度低于 50% 的地区按当前实际控制权计数，居民占比按这些地区的居民数除以全国实控地区居民总数。50% 用于划分统计范围，叛乱风险是当前指标值。 |
| 科研进展 | 看在研课题数、完成至少一半的课题数，以及进度最高的课题。总进度是全部在研项目已做工作量除以所需工作量，每项最多计满。课题进度高不保证最先完成。 |
| 工厂建设 | 双色条对比新建民厂和军厂。另列民转军、军转民与因缺少槽位而等待的项目。统计本国实际控制地区中由本国下达的建设任务，包含等待中的新建项目。 |
| 消费与生产 | 连续缺少消费品的结算次数、当前由此产生的军工减产比例、配给和加班剩余回合。恢复供应后，之前的减产影响可能还在。 |
| 工业受损 | 民厂和军厂分开显示完好比例与受损数量。按当前实际控制的省份统计，厂房健康值低于 0.999999999 时计受损。完整度不代表产能。 |
| 战争代价 | 按最近一次有效战报汇总本国军队伤亡与平民死亡，展示两者在合计中的占比。累计俘敌与被俘人数的差额单列。全面和平且仍有战后负担时，按每回合消退 0.25 个百分点估计还需多少回合，若再度开战则条件改变。 |
| 对外行动 | 显示该国对外实施禁运和派驻武官各涉及多少个国家。只计本国记录中有效且非自身的国家编号。 |
| 贸易与海运 | 有记录时显示最近一次成功的贸易结算回合、进口占用和出口获得的民厂数，以及航行、返航、等油、预备舰艇、船坞扩建和暂停情况。返航与等油可能重合。 |
| 陆军战备 | 兵员到位率按各师实际人数合计除以满编人数合计，每师最多计入满编人数。装备达标率是各项所需主战装备均达到 85% 的现役师占比。补给正常率是没有缺补记录的现役师占比。 |
| 兵员与补给 | 统计实员大于零的师。待补兵员是各师缺编人数之和。平均组织度是按师平均的记录点数。不足半编按实员严格低于编制一半计算。连续缺补指缺补计数达到 3 次或以上。演训中排除暂停演训的部队。 |
| 行动与计划 | 显示移动中的师、招募批次、现存命令及其中战斗暂停的命令、启用计划及其中等待开战的计划。移动和命令数都包含非进攻活动。 |
| 装备调配 | 步兵装备、火炮、运输车辆、装甲车辆和支援器材分别列出库存覆盖率、缺额、库存、目标、近期产量、达标师和未达标师。橙色部分对应未达标师，青色部分对应达标师。只对需要该类主战装备的师分组。 |

## 区分眼下短缺和后续储备

**装备告急**表示用完现有库存仍补不齐某类主战装备。多类同时不足时，优先提示库存能填补当前缺额的比例最低的一类，并给出补齐还差多少件。示例中装甲车辆缺额 192 件，库存 81 件，补齐仍差 111 件。

**储备覆盖**是全军同时整补的估算。每类按现役各师当前实员和编制核算所需主战装备，剔除支援连附加需求和燃油。每师缺少的部分相加得到缺额，目标为缺额加该类总需求的 28%。各类库存除以对应目标，取最低比例，最高显示 100%。例如某类需补 20 件，实员对应的需求是 100 件，目标为 48 件。库存 24 件可以补齐当前缺额，此时储备覆盖为 50%。

AI 作战还会检查实际参战部队、排队中的命令和分配优先级。图表不会下达或停止进攻。某一类显示「无主装需求」时，支援连仍有可能用到它。库存与最近产量取整数部分，缺额、目标和仍缺件数向上取整，比例用未取整数值计算。短横线表示没有可靠记录或比例没有分母。窄屏会简写标签与数字，名称过长时会省略。

## 手机安装与回退

1. 先备份 APK、存档和个人配置。补丁需要兼容的原游戏 APK、地图和字体。
2. 已有完整 v399s18 至 v399s21 资源的安装包，只需替换副本根目录的 `classes.dex`。保留其他 DEX。
3. 其他兼容版本可用覆盖补丁 ZIP，将 `classes.dex` 和 `assets/UI/` 按原路径合入副本。需要分卷时下载[第一卷](release/v399s22/分卷/AoC2_v399s22.zip.001)与[第二卷](release/v399s22/分卷/AoC2_v399s22.zip.002)，放在同一目录从 `.001` 打开，或按顺序二进制拼接后解压。
4. 用原安装匹配的签名重新签名后安装。签名不匹配时保留原安装与数据，避免卸载丢档。需要回退时恢复备份。

## 构建与复验

分支 `codex/v399s15-hoi4-complete`，以 `58ba8b6b1b0f7fb0c2f20db34c1a94eed5cebab2` 为起点。复用 v399s21 既有菜单和消息钩子，维持 `Spectator399s21` 入口签名。构建仅取 `src/v399s22-visual/` 中的同名实现。原 v399s21 的构建和成品均单独保留。快照只读已选国家现有记录，避免通过运行期接口触发装备迁移、工厂重建或舰队初始化。图表原生行高度分离，滚动沿用原来的菜单分发。

以下命令在仓库根目录运行。调整 JDK 和工具目录以适配本地位置。离屏预览使用 Noto Sans CJK SC。模拟依赖由脚本校验 SHA-256，已有本地依赖时可指定缓存目录并省去 `--download`。

```sh
set -eu
export JAVA_HOME=/workspace/aoc2_tools/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"
TOOLS=/workspace/aoc2-toolchain
WORK=$(mktemp -d)
for v in 19 21
do
  python -B "scripts/build_v399s${v}.py" --jdk "$JAVA_HOME" --tools "$TOOLS" \
    --output "$WORK/s$v.dex" --keep-smali "$WORK/s$v"
  cmp "$WORK/s$v.dex" "release/v399s$v/classes.dex"
done
python -B scripts/gpt378a/gen_stubs.py "$WORK/s19" "$WORK/api.jar" --declared-exceptions
python -B scripts/build_v399s22.py --jdk "$JAVA_HOME" --tools "$TOOLS" --keep-smali "$WORK/s22"
DEX=release/v399s22/classes.dex
python -B tests/run_v399s20_sim.py --deps "$WORK/lib" --download --output "$WORK/sim" --dex "$DEX"
JAR="$WORK/sim/whole20.jar"
GDX="$WORK/lib/gdx.jar"
python -B tests/test_v399s22_build.py --baseline "$WORK/s21" --smali "$WORK/s22" --dex "$DEX"
python -B tests/test_v399s21_build.py --smali "$WORK/s22" --dex "$DEX"
python -B tests/test_v399s21_spectator.py --baseline "$WORK/s19" --smali "$WORK/s22"
python -B tests/test_v399s21_menu.py --smali "$WORK/s22" --jar "$JAR" --gdx "$GDX"
javac --release 8 -encoding UTF-8 -cp "$JAR:$GDX" -d "$WORK" tests/v399s22/SnapshotProbe.java
java -Xverify:all -ea -cp "$WORK:$JAR:$GDX" age.of.civilizations2.jakowski.lukasz.SnapshotProbe
python -B tests/test_v399s22_scroll.py --jar "$JAR" --gdx "$GDX"
python -B tests/test_v399s22_charts.py --jar "$JAR" --gdx "$GDX" --api "$WORK/api.jar" --output "$WORK/render"
for area in advance balance pace
do
  python -B "tests/test_v399s20_${area}.py" --smali "$WORK/s22"
done
for area in ai stock
do
  python -B "tests/test_v399s20_${area}.py" --smali "$WORK/s22" --jar "$JAR" --gdx "$GDX"
done
python -B tests/test_v399s20_wear.py --smali "$WORK/s22" --api "$WORK/api.jar" \
  --whole-jar "$WORK/sim/whole19.jar" --lib "$WORK/lib"
javac --release 8 -encoding UTF-8 -cp "$TOOLS/jars/*" -d "$WORK" tests/v399s19/DexRegisterAudit.java
java -Xmx2G -cp "$TOOLS/jars/*:$WORK" DexRegisterAudit "$DEX"
python -B scripts/audit_v399s19.py "$DEX" --output "$WORK/audit.json"
cmp "$WORK/audit.json" release/v399s22/dex-audit.json
python -B scripts/package_v399s22.py
python -B scripts/package_v399s22.py --verify
```

模拟脚本沿用旧文件名。传入本次 DEX 后，`whole20.jar` 和以 20 结尾的四组结果对应 v399s22。手机实测仍需核对键盘、签名安装、存档落盘重载、实际字体和长局帧率。
