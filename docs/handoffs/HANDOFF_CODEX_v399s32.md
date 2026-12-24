# v399s32 · 败退、接应与追击

[完整手机补丁](release/v399s32/AoC2_v399s32_PATCH.zip) · [单独的 classes.dex](release/v399s32/classes.dex) · [1936 剧本](release/v399s32/kaissreich.zip) · [模拟对照](release/v399s32/撤退追击对照.csv) · [验证记录](release/v399s32/验证记录.txt)

## 手机上怎么换

适用于 The Moe Reich 1.0.1。先备份 APK 和存档，在副本上操作。

- 已装 v399s28 至 v399s31 的完整补丁，可以只替换 APK 根目录的 `classes.dex`。保留 `classes2.dex`。
- 更早的版本或资源不齐时，解压完整补丁，按相同路径替换 `classes.dex` 和 `assets/frontline/research.json`。备份并移出原来的 `assets/map/Earth/scenarios/kaissreich/`，放入压缩包里的整个同名目录，避免旧事件和国策残留。
- 保留 APK 的其他文件，用自己的密钥重新签名。覆盖安装需要和原来相同的签名。完整包中已经有 DEX。

## 一场突破会怎样结算

每回合仍为三天。玩家、玩家画线和 AI 共用同一套陆战结算。胜方当回合进占，主动移动须严格高于有效组织度上限的 20%。原有的主动撤退、海运撤离和已进入倒计时的旧命令继续走原流程。

- **撤往哪一格**。只从合法相邻格中挑选。优先避开已受进攻的方向，再考虑驻军、补给、连接和后续退路。相同风险下每多一个败退师，拥挤扣分继续增加。只有一条退路也能撤。
- **接应地能否守住**。有可战斗守军掩护时，近期败退且组织度未超过移动线的师先整队，保留在最终控制权检查中。掩护被击败时，整队部队也要撤离。没有守军掩护时，仍有组织度的师可以被动防守。
- **追兵能否截住败军**。同一回合另一支敌军实际攻击接应地时，比较双方预计到达时间。原地已经失守、接应地守不住，且追兵能在本回合内先到并完成部署，未撤出的师才会被踩溃。沿用原有俘虏与缴获结算。正好同时到达则败军可继续撤退。没有合法退路时仍按原规则被俘。追击不会自动替胜方多占一格。
- **多久能恢复**。同回合所有目标结算完后，按最后一段撤退抵达时剩余的时间恢复。连续撤退累计耗时，不能重复结算。退后整队时低于上限 25% 的部分加快，超过分界线的部分恢复原速。没有补给也没有携行储备时不能恢复。一般休整、进攻方冷却与现有存档字段不变。

## 移动时间如何估算

这是为粗网格与 72 小时回合设计的近似值。每格按 192 公里折算，步兵、徒步特种营、火炮每小时 4 公里，骑兵 6.4，装甲 8，摩托化 12。混编取最慢的作战营，缺装削弱机动优势，地形取原移动修正。撤退速度增加 25%。以最后一个交战日的中点估计战斗结束时间，未发生实际交火按 0 小时算。进攻方另留 6 小时部署。行程只用于判断拦截和可休整时间，保持原有移动组织度消耗。

同回合的行程只在结算过程中临时记录。先于败退结算就已经丢失的地块无法再被选作退路。截击需要实际发生第二场进攻，追兵速度高本身不会自动触发俘虏。回合间不保存未完成行程，仍以已结算地块为准。

## 开发与重放

三个新 Java 文件位于 `src/v399s32-gameplay/`。`scripts/v399s32_pursuit.py` 在 s31 之后修改 `DivisionCombat`、`DivisionManeuver` 和 `PhaseClock380h`，复用现有寄存器。构建时从 s9 基座逐层生成。使用 JDK 17，给 `JDK`、`TOOLS` 和仓库外的空目录 `WORK` 设定路径。测试依赖放入 `$WORK/lib`，也可在模拟命令末尾添加 `--download`。

~~~bash
export PATH="$JDK/bin:$PATH"
python -B scripts/build_v399s31.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s31" --output "$WORK/old.dex"
python -B scripts/build_v399s32.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s32" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s31/classes.dex
cmp "$WORK/classes.dex" release/v399s32/classes.dex
python -B tests/run_v399s32_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s31" --smali "$WORK/s32" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
cmp "$WORK/results/pursuit.csv" release/v399s32/撤退追击对照.csv
python -B scripts/package_v399s32.py --output "$WORK"
python -B scripts/package_v399s32.py --output "$WORK" --verify
python -B scripts/package_v399s32.py --verify
(cd release/v399s32 && sha256sum -c SHA256SUMS.txt)
~~~

本版用完整 DEX 导出和可控小地图验证。没有加载截图中的 1941 年德国存档，也没有在 Android 真机上安装运行。
