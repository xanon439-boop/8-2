# v399s30 · 占领区抵抗与地块控制权

[完整手机补丁](release/v399s30/AoC2_v399s30_PATCH.zip) · [单独下载 classes.dex](release/v399s30/classes.dex) · [1936 剧本单包](release/v399s30/kaissreich.zip) · [校验值](release/v399s30/SHA256SUMS.txt)

**战时可以把野战师调往前线了。** 即使后方抵抗度高、驻军不足，也不会因为连续几个回合没人驻守，直接把地块判回原主。空地仍然可以被敌军收复。抵抗仍会消耗人力和装备，破坏会压低工厂和资源产出。警报与占领地图的两处说明也已更新。

## 手机升级

适用于 The Moe Reich 1.0.1。先备份 APK 和存档，在副本上操作。

- 已装 v399s28 或 v399s29 完整补丁时，只需替换 APK 根目录的 `classes.dex`。两份科研表和 1936 剧本与上版逐字节相同。
- 更早的版本或不确定装过哪些文件时，下载完整补丁。按路径替换根目录 `classes.dex` 和 `assets/frontline/research.json`。将副本中旧的 `assets/map/Earth/scenarios/kaissreich/` 目录整体移走，再放入补丁里的同名目录，避免旧事件和国策残留。若另有优先加载的同名本地剧本，请先备份再移开旧版。
- 保留 `classes2.dex` 和其余资源。用自己的密钥重新签名，覆盖安装须沿用原签名。补丁只提供替换文件。

**现有存档可以继续玩。** 旧版累计的连续高抵抗回合数会在该省下一次占领结算时清零。此前已经失去的地块不会追溯改回。正常的军事收复、和约处置与叛军规则仍然生效。全局回合号为 10 的倍数时，游戏也会检查不再与原主交战的占领地，符合条件的省份会归还并通知。这个检查不会归还仍在交战的敌国领土。

## 对照结果

三天一回合。以下结果使用固定测试地图，完整数据见[逐回合对照](release/v399s30/占领对照.csv)和[验证记录](release/v399s30/验证记录.txt)。

| 战时条件 | v399s29 | v399s30 |
|---|---|---|
| 标准占领，无兵力补入 | 第 10 回合归还 | 120 回合保持控制 |
| 宽松占领，无兵力补入 | 第 6 回合归还 | 120 回合保持控制 |
| 抵抗度 80，初始驻军 124/500 | 第 3 回合归还 | 120 回合保持控制 |
| 抵抗度 80，初始驻军 125/500 | 驻军损耗后低于 25%，第 4 回合归还 | 120 回合保持控制 |
| 读取旧版第 9 回合的省份存档 | 下一回合归还 | 计数归零，抵抗度保留，继续 120 回合未归还 |

另在两个相邻的敌占格上验证了收复与停战。原主派军进入无人守卫的第一格后收复该格，第二格仍由敌方控制。停止交战后执行和约清理，第二格才交还。

## 开发与重放

从 v399s9 主 DEX 基座逐层构建。v399s30 复用 v399s29 的 Java 输入和替换清单，最后由 `scripts/v399s30_occupation.py` 处理三个 smali 类。旧版 `src/java/` 快照不参与这三个类的增量构建。保留 `Save_Provinces_GameData.occHigh341`，不再读取或累加。占领结算与地块归属处理分离，未全局拦截 `Province.setCivID`。

以仓库根目录为工作目录，指定 JDK 17 的 `JDK`、工具链 `TOOLS` 和仓库外空目录 `WORK`。将已校验的测试依赖放在 `$WORK/lib`，或在首次执行模拟时加 `--download`。

~~~bash
export PATH="$JDK/bin:$PATH"
python -B scripts/build_v399s29.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s29" --output "$WORK/old.dex"
python -B scripts/build_v399s30.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s30" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s29/classes.dex
cmp "$WORK/classes.dex" release/v399s30/classes.dex
python -B tests/run_v399s30_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s29" --smali "$WORK/s30" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
cmp "$WORK/results/occupation.csv" release/v399s30/占领对照.csv
python -B scripts/package_v399s30.py --output "$WORK"
python -B scripts/package_v399s30.py --output "$WORK" --verify
python -B scripts/package_v399s30.py --verify
(cd release/v399s30 && sha256sum -c SHA256SUMS.txt)
~~~

本次采用 DEX 审计和 JVM 重放。未在 Android 手机上安装测试。前一版的补线、休整和交战气泡说明见[上版交接](HANDOFF_CODEX_v399s29.md)。
