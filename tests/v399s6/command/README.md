# v399s6 海军、原生触摸和历史日期回归

在仓库根目录运行 `tests/v399s6/command/run-art.sh`，依次传入用于编译探针的 v399s5 游戏 JAR、SDK `android.jar`、v399s5 正式 DEX、待验 DEX、包含原生 Earth 海区/港口目录的 ZIP、含 `enter-art.sh` 和 `android-data/` 的 API 28 ART 环境。可通过 `AOC2_TOOLCHAIN` 和 `AOC2_JDK` 指定工具目录。脚本逐个在基线及待验 DEX 执行，并打印 DEX 的 SHA-256。

- `RaidReadinessProbe` 使用真实海区和港口，检查返港舰队与航途中舰队的突袭压力、港口补给、铁路生产及护航；另检查正组织度、无油和缺省战斗状态。
- `HudCancelProbe` 调用 Android 使用的 `Gesture379a.systemCancel()` 和 HUD 的真实 DOWN/UP 路由，检查取消后的同指针菜单内点击、多指针重用及正常菜单外点击。探针提供 HUD 状态，无设备坐标输入。
- `LegacyHistoryProbe` 沿旧版日历正推同一终点的两段真实历史，载入时验证两条时间线各自的历史日期、同一时代及分数速度，并检查二次载入与缺少开局日期时的旧估算。探针没有启动完整游戏画面。
