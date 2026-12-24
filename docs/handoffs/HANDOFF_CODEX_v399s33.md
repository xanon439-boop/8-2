# v399s33 行军、战宽和战斗气泡

[完整手机补丁](release/v399s33/AoC2_v399s33_PATCH.zip) · [单独的 classes.dex](release/v399s33/classes.dex) · [地形消耗表](release/v399s33/地形与组织度.csv) · [追击对照](release/v399s33/地形追击.csv) · [验证记录](release/v399s33/验证记录.txt)

## 手机替换

适用于 The Moe Reich 1.0.1。先备份 APK 和存档，在副本上操作。

- 已装 v399s28 至 v399s32 完整补丁时，只替换 APK 根目录的 `classes.dex`。保留 `classes2.dex`、`assets/game/terrain_types/` 和原来的战宽配置。游戏在读取旧倍率后自动减半，再手改一次会重复缩小。
- 资源不齐时，解压完整补丁，按原路径替换 `classes.dex` 和 `assets/frontline/research.json`。把旧的 `assets/map/Earth/scenarios/kaissreich/` 备份到 APK 之外，换成包内的完整同名目录，避免旧事件和国策残留。包内已有剧本科研表。
- 保留其他文件。替换后自行重新签名。覆盖安装需要与原安装包签名相同。

## 一格要扣多少组织度

按目的地查七种作战营的消耗，取全师最高的一项，乘地图自带的移动修正。支援连不参与比较。山地营和海军陆战营按原有特种营标记识别。没有营记录的旧式部队按步兵计。旧的摩托化和装甲占比加价已移除，避免同一个营重复计费。

下表是用户提供的地图上，普通调动和首次进占一格的组织度消耗。已经包含地图修正。可用组织度不足时最多扣到零。

| 地形 | 战宽变化 | 步兵 | 骑兵 | 炮兵 | 摩托化 | 装甲 | 山地兵 | 海军陆战队 |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| 平原 | 210 → 105 | 3.6 | 3.15 | 4.5 | 2.7 | 4.05 | 3.6 | 3.6 |
| 山地 | 150 → 75 | 6.075 | 6.75 | 8.1 | 8.1 | 9.45 | 4.05 | 6.075 |
| 森林 | 180 → 90 | 4.72 | 4.72 | 5.9 | 5.9 | 6.49 | 4.72 | 4.72 |
| 河流 | 210 → 105 | 5.04 | 5.04 | 6.16 | 5.6 | 6.72 | 5.04 | 3.36 |

平原的步兵基础值为 4，地图减耗 10%，实际扣 3.6。八个步兵营带一个炮兵营进入山地按 8.1 结算。八个步兵营带一个装甲营进入山地按 9.45 结算。十种地形的完整数值见消耗表。原地图的城市标签是 `citi`，旧版战宽为 210，沿用原标签减半至 105。旧版识别为 `City` 或“城市”的其他地图，默认战宽从 240 降至 120。

单方向战宽先按目标省份计算。有效的额外进攻方向仍各增加 50% 战宽，最后四舍五入。符合方向条件所需的有效宽度仍为地形战宽的 10%，下限为 2。方向数改变时，总战宽不一定刚好是旧版的一半。营、师自身占用的宽度保持不变。

玩家手动命令、画线和 AI 使用同一个结算入口。连续进占保留原有的逐次 25% 增幅，最高两倍。再按用户选择加收固定点数。额外消耗只在成功进占敌格时计算。

| 连续进占 | 第 1 格 | 第 2 格 | 第 3 格 | 第 4 格 | 第 5 格起 |
|---|---:|---:|---:|---:|---:|
| 原有倍率 | 1 | 1.25 | 1.5 | 1.75 | 2 |
| 本次加收 | 0 | 2 | 4 | 6 | 8 |
| 本图平原步兵合计 | 3.6 | 6.5 | 9.4 | 12.3 | 15.2 |

中间空过一整个回合未进占，下次从第一格算。普通调动、铁路和被迫撤退按实际走过的每段扣费。铁路预览和两段行军的中途检查使用相同价格。部队面板“再次进占基准消耗”按无地形修正的基准显示，实际进入的地形决定最终价格。

## 败退和气泡

仍为三天一回合。胜方当回合进占。主动移动必须严格高于有效组织度上限的 20%。已经开打的部队可战至胜负或耗尽，打赢仍能进占，被迫撤退不受移动门槛限制。

撤退整队只在本回合所有战斗结算后执行一次，以最终安全落脚点为准。满补给保底为有效组织度上限的 8%。有补给但断联时为 4.8%，仅有足量携行物资时为 2.8%，完全断供时为 0。按剩余时间恢复更多时取较高值。保底会消耗剩余整队预算，预算耗尽后只保留最低保障，不会把预算重置为 50。保留接应掩护、快速截击、同回合再退与无路被俘。

地图的黑底“战报”是战后短暂保留的回看入口。已移除这个标签和点击区域，战斗记录仍在。战中气泡在地形和兵牌绘制完毕后画到屏幕上。中心跟随交战地点，图形和数字不受地形拉伸。玩家和看海继续使用原来的详情窗口。原有计划标志、兵牌和菜单操作保持不变。

## 开发与重放

以 JDK 17 运行。JDK、TOOLS、WORK 分别指向 JDK、工具链和仓库外的工作目录。测试依赖放入 WORK 下的 lib，首次可给模拟命令加 `--download`。TERRAIN 指向用户原始 terrain_types.zip。主回归读取 `tests/v399s33/terrain.csv`，不依赖原始压缩包。

~~~bash
export PATH="$JDK/bin:$PATH"
python -B scripts/build_v399s32.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s32" --output "$WORK/old.dex"
python -B scripts/build_v399s33.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s33" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s32/classes.dex
cmp "$WORK/classes.dex" release/v399s33/classes.dex
python -B tests/run_v399s33_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s32" --smali "$WORK/s33" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
jars=(--baseline-jar "$WORK/results/whole32.jar" --jar "$WORK/results/whole33.jar" --gdx "$WORK/lib/gdx.jar")
python -B tests/test_v399s33_ai.py "${jars[@]}"
python -B tests/test_v399s33_terrain.py "${jars[@]}" --terrain "$TERRAIN" --output "$WORK"
python -B tests/test_v399s33_lanes.py "${jars[@]}" --terrain "$TERRAIN" --output "$WORK/lanes.csv"
cmp "$WORK/terrain.csv" release/v399s33/地形与组织度.csv
cmp "$WORK/lanes.csv" release/v399s33/地形追击.csv
python -B scripts/package_v399s33.py --output "$WORK"
python -B scripts/package_v399s33.py --output "$WORK" --verify
python -B scripts/package_v399s33.py --verify
(cd release/v399s33 && sha256sum -c SHA256SUMS.txt)
~~~
