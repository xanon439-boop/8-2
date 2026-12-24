# v399s31 · 陆战进占、画线推进与 AI 跟进

[完整手机补丁](release/v399s31/AoC2_v399s31_PATCH.zip) · [单独下载 classes.dex](release/v399s31/classes.dex) · [1936 剧本单包](release/v399s31/kaissreich.zip) · [校验值](release/v399s31/SHA256SUMS.txt)

**打赢普通陆战，当回合进占。** 还是三天一回合。守军失去战斗力且没有可接战的预备队时，败军撤到合法相邻格。若同回合在新位置又被另一支部队击败，第二处同样立即结算，有路再退一格，无路按原规则被俘。一场战斗只结算一次撤退。双方都耗尽组织度时，攻方不能凭空拿地。

## 手机上怎么换

适用于 The Moe Reich 1.0.1。先备份 APK 和存档，在副本上操作。

- 已装 v399s28、v399s29 或 v399s30 完整补丁，直接替换 APK 根目录的 `classes.dex`。新版保留科研、剧本和其他资源。
- 更早版本或不确定装过哪些文件，下载完整补丁，按路径替换 `classes.dex` 与 `assets/frontline/research.json`。备份并移走原有 `assets/map/Earth/scenarios/kaissreich/`，再放入包内同名目录，避免旧事件和国策残留。若本地另有优先加载的同名剧本，也要先备份移开。
- 保留 `classes2.dex` 和其余资源，用自己的密钥重新签名。覆盖安装须沿用原签名。无需同时安装完整包和单独 DEX。

存档字段不变。载入时已经在倒计时的撤退按旧命令完成。主动撤退和海运撤离保留原规则。战时抵抗仍会消耗人力和装备，沿用[上版的地块归属修复](HANDOFF_CODEX_v399s30.md)。

## 推进时能看到什么

- **玩家画线**。沿通向目标的安全空地可以连走。孤师旁边还有敌军时要先等接防。抵达目标后，侧翼仍有敌军相邻时，自动归队会留下一个已到位的计划师。其余师可继续补线。敌军离开后重新判断，手动命令和暂停优先。
- **AI 进攻**。有岔路时会看后续出路，条件相当时让组织度余量大的师先走。多列推进时，同等紧急的地段优先让邻近后备队跟上。单出口地段会判断一个师能否站住，必要时两个师一起接防。
- **继续作战**。低于或等于有效组织度上限的 20% 不能发起新移动。已交战的部队可以继续打到胜负或耗尽，打赢依然能进占。行军基础消耗 4 点组织度，地形和连进附加消耗照常计算。连续推进不会免除消耗，也不能跳过未击败的守军。

## 固定地图对照

以下用主 DEX 导出的逻辑在 JVM 里逐回合重放，时间从各自场景开始计算。

| 场景 | v399s30 | v399s31 |
|---|---|---|
| 单师沿空线走三格 | 第 5 回合到达 | 第 3 回合到达 |
| 三列空线，后备队跟进 | 第 4 回合驻满 | 第 3 回合驻满 |
| 三列开局缺两名先头师 | 第 6 回合驻满 | 第 4 回合驻满 |
| 中路有一营阻击 | 第 7 回合占全，第 9 回合驻满 | 第 5 回合占全且驻满 |
| AI 单师遇岔路，观察 6 回合 | 拿下 5 格 | 拿下 6 格 |
| AI 两师遇同一岔路，观察 6 回合 | 拿下 6 格 | 拿下 7 格 |

84 组单线对照中，旧版在 20 回合内拿下目标的 72 组，新版全部提前两回合拿下。另有 1 组在新版第 20 回合拿下，11 组两版都没拿下。每组首次下令时间和首次交战后的装备覆盖率相同。具体见[单线对照](release/v399s31/84组攻防.csv)、[玩家画线](release/v399s31/画线对照.csv)、[AI 路线](release/v399s31/AI推进对照.csv)和[验证记录](release/v399s31/验证记录.txt)。

## 开发与重放

从 v399s9 主 DEX 基座逐层构建。Java 层复用旧版输入，替换 `AiVacancy399s28`、`AiGap399s28`，新增 `PlayerMomentum399s31`。脚本在 s30 之后校验和修改六个 smali 类。补丁脚本只接受匹配的完整输入或完整输出。存档类、渲染和触摸分发没有改动。

在仓库根目录执行。指定 JDK 17 的 `JDK`、工具链 `TOOLS` 和仓库外空目录 `WORK`。将测试依赖放在 `$WORK/lib`，或在模拟命令末尾加 `--download`。

~~~bash
export PATH="$JDK/bin:$PATH"
python -B scripts/build_v399s30.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s30" --output "$WORK/old.dex"
python -B scripts/build_v399s31.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s31" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s30/classes.dex
cmp "$WORK/classes.dex" release/v399s31/classes.dex
python -B tests/run_v399s31_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s30" --smali "$WORK/s31" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
cmp "$WORK/results/player.csv" release/v399s31/画线对照.csv
cmp "$WORK/results/ai.csv" release/v399s31/AI推进对照.csv
cmp "$WORK/results/retreat.csv" release/v399s31/进占对照.csv
python -B scripts/package_v399s31.py --output "$WORK"
python -B scripts/package_v399s31.py --output "$WORK" --verify
python -B scripts/package_v399s31.py --verify
(cd release/v399s31 && sha256sum -c SHA256SUMS.txt)
~~~

本次验证覆盖 DEX 静态审计和 JVM 模拟，未在 Android 真机上安装、运行或加载玩家完整战局。不同地图的推进速度仍取决于地形、兵力、组织度和敌军部署。
