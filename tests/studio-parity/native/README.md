# 工作台与游戏数据回归

先构建待测的 `classes.dex`，再用 dex2jar 生成 `game.jar`。安装 Node.js、Python Playwright、Chromium 和 JDK 17 或更新版本后，从仓库根目录运行：

```sh
bash tests/studio-parity/native/run.sh /path/to/game.jar
```

通过 `JAVA_HOME` 选择 JDK，通过 `CHROMIUM` 选择浏览器。默认从 `PATH` 读取 JDK，并使用 `/usr/bin/chromium`。测试工作目录由命令创建和清理。

在带 `/system/bin/dalvikvm64` 的 Android 9 ART 环境中，可以直接运行全局安装探针。`enter-art.sh` 接收要在 Android 中执行的命令与参数。`ANDROID_DATA_HOST` 是映射到该环境 `/data` 的宿主目录。

```sh
ANDROID_DATA_HOST=/path/to/android-data D8_JAR=/path/to/d8.jar \
  bash tests/studio-parity/native/run-art.sh /path/to/classes.dex /path/to/game.jar /path/to/enter-art.sh
```

- Chromium 执行实际的全局 APK 重建器。游戏安装探针读入它生成的清单，验证已知历史版本、删除、相同标签冲突、设备自定义文明索引合并、重复安装、中断恢复以及旧 APK 启动。
- 工作台用官方 Earth 剧本的原生分片创建显式零值。游戏的 ZIP 导入、八项编辑回调、分片写入和事务发布运行后，工作台重新打开游戏输出，核对显式零与未编辑省份。测试以宿主文件系统模拟 Android 本地和内置目录，省份测试实例化所需的原生模型。渲染、地图初始化和 Android SAF 需在设备上验证。
