# v399s27 · 陆战 AI 和看海战斗窗口

## 安装与实机核对

适用 The Moe Reich 1.0.1，沿用 v399s26 的三日回合、战宽、编制和装备规则。先备份原 APK 和存档。解压 [手机补丁](release/v399s27/AoC2_v399s27_DEX.zip)，替换 APK 根目录的 `classes.dex`，保留 `classes2.dex` 和其余资源，用自己的签名打包。覆盖安装需要与已装版本的签名一致。也可以直接取 [独立 DEX](release/v399s27/classes.dex)，两个文件选一个即可。

- 看海模式下放大地图，点正在交战的气泡，检查双方部队和参战名单。关闭后再点已结束的气泡，应显示原版战报。拖动地图时不应弹窗。打开国旗菜单仍可用指令、存档和退出。
- 观察两个相邻战区。优势部队应优先参加主攻，有合适余力的邻军才会牵制。被击退后若敌人仍在原地防守，AI 会先重整。玩家可以照常使用自己的进攻命令。

## 进攻判断

这是按本作地块、三日回合和指令系统设计的决策规则。沿用 v399s26 陆战结算。本次不调整玩家画线、外交、海军、事件或存档格式。

1. 先扣除已经接令、需要留防或无法出动的师，用当前实际攻击力、突破、组织度和战宽比较部队。把单路进攻和多路合击的候选目标放在一起比较，已有命令和盟援占用的兵力不能再次分配。
2. 以实际可出动部队的预估组织度压制能力决定是否值得打，优先找突破口，仍可抢占合法空地。普通主攻沿用默认门槛 1.0，孤立目标为 0.70。该值是预估比值，不代表师数比或胜率。首攻及重新发起进攻的装备门槛为 80%，持续进攻为 70%，同时检查库存、补给、燃料、战宽等条件。
3. 主攻成功下令后，才允许相邻方向以较小兵力牵制。预估比值低于主攻门槛时，牵制至少要求 0.60，最多投入两个师。远方战线独立判断。实际下令前再次核算余量，协同失败时回退这组命令。
4. 普通 AI 陆战确实被击退且无可继续进攻的部队时，记住进攻国、目标地块和守方。若第 46 回合战败，同回合和第 47 回合不立即重攻，最早第 48 回合再评估。目标易手或守军撤空可提前解除。该记录只在当局内存生效，读档或新开局清空。不中断正在执行的命令，不限制玩家主动下令。

## 看海复用原窗口

`ObserverBattle399s26.tap` 通过 `BattleViewer399s27` 调用原有 `Markers397r$Target.valid/open`。交战中继续走 `BattleDesk397p` 和 `CombatPanel397q`，已结束走原战报。删除旧的看海文字详情入口。看海沿用气泡的缩放和时效限制，只能查看和关闭。

窗口优先使用原参战名单，按原师身份选定参战单位后，复制显示所需的师、模板和装备。这样查看旧档时，即使原窗口会换算旧装备，也不会改写实际部队。缺少参战名单的旧战斗按原有战宽预览估算守方先后，显示次序可能与当时不同。

## 代码和对照数据

- `src/v399s27-gameplay/AiBreakthrough399s20.java` 由构建脚本替换历史同名实现，成品只保留一份。受挫记录在 `OffensiveGuard399s27.java`。窗口桥接在 `BattleViewer399s27.java`。
- `scripts/build_v399s27.py` 组合前代构建、`v399s27_ai.py` 与 `v399s27_bubble.py`。测试入口为 `tests/run_v399s27_sim.py`，模拟代码在 `tests/v399s27/`。
- [战局对照](release/v399s27/战局对照.csv) 每两行是同一设置的 v399s26 与 v399s27。first、stop、delivery、restart、reinforced 和 occupied 分别表示首次进攻、停攻、到货、重启、增援和占领的回合号，0 表示观察期间未发生。attacks 是进攻批次，orders 是部队命令数，combatDays 是实际交战日数，kitLostA 和 kitLostD 是攻守双方累计装备损耗。小地图固定条件的模拟只用于比较这两版行为。
- [验证记录](release/v399s27/验证记录.txt) 包含场景结果、限制和 DEX 检查。完整 APK 的签名、安卓运行、屏幕适配和设备耗时仍需实机确认。

## 从基座复验

在 JDK 17 下把其 `bin` 加入 PATH。令 `WORK` 指向仓库外新的空目录，`JDK` 和 `TOOLS` 指向已配置的 JDK 和安卓工具链。游戏代码按 Java 8 编译。第一次准备模拟工具时可在模拟命令后加 `--download`，已缓存依赖时会复核文件摘要。

```bash
python -B scripts/build_v399s26.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s26" --output "$WORK/old.dex"
python -B scripts/build_v399s27.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s27" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s26/classes.dex
cmp "$WORK/classes.dex" release/v399s27/classes.dex
python -B tests/run_v399s27_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s26" --smali "$WORK/s27" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
python -B scripts/audit_v399s19.py "$WORK/classes.dex" --output "$WORK/dex-audit.json"
python -B scripts/package_v399s27.py --output "$WORK"
python -B scripts/package_v399s27.py --output "$WORK" --verify
python -B scripts/package_v399s27.py --verify
```

统一入口用 JDK 17 分别从两份 DEX 导出 JAR，在独立 JVM 中做新旧版比较。五组测试覆盖构建、进攻选兵与分兵、命令和战后重整、看海气泡及连续战局。结果目录包含两份 JAR 和 campaigns.csv。
