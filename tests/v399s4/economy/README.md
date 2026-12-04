# 经济与贸易回归

在已准备好的 Android 9 ART 环境中运行。把待测 DEX、用于编译夹具的游戏 JAR 和本机 ART 启动脚本作为参数传入。测试启动器在宿主机创建临时目录，由 Android 侧挂载为 `/data`。

```bash
ANDROID_DATA_HOST=/path/to/android-data D8_JAR=/path/to/r8.jar \
  bash tests/v399s4/economy/run-art.sh game.dex game.jar /path/to/enter-art.sh
```

夹具执行游戏 DEX 的市场分配、账页、布局、法案与征购入口。独立 ART 使用最小的 `CFG` 宿主以跳过图形资源初始化。横屏用例核对标准布局完整容纳概况、低矮布局各行可达，以及两种布局使用的显示数据。燃油用例核对库存、政治点、当期明细、失败分支及序列化后的记录。
