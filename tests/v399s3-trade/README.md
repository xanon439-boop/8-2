# v399s3 原料贸易复现

完整安装补丁只含 APK 根目录的 `classes.dex`。完整源码包按项目原路径保存 Java、DEX 补丁、回归以及上一版的构建输入。构建需要 Python 3、Temurin 21、项目使用的 smali / baksmali 3.0.4 和 R8 8.5.35。工具目录的 `jars/` 放 jar 及其依赖，子目录 `temurin-21.0.11+10/` 放 JDK，也可用构建命令的 `--jdk` 单独指定。

```bash
python3 -B scripts/build399s3_trade.py --tools /path/to/aoc2-toolchain --output out/classes.dex
JAVA_HOME=/path/to/jdk21 bash tests/v399s3-trade/run.sh out/classes.dex /path/to/dex2jar/lib
```

总脚本只在临时目录转译两个 DEX，调用真实游戏方法和菜单回调。旧版由同包附带的省份资源修复 ZIP 解出。各测试目录的脚本也可单独运行。 `pressure/` 校验 130 买家的配额、贸易民工、运力、共享航线缓存和港口占用。夹具提供世界、路线和图形界面的宿主，不含手机 Android 运行时。

可在完整仓库运行 `bash tests/v399s3-resources/run.sh out/classes.dex /path/to/dex2jar/lib` 复查原有的 406 省资源数据。源码包的 `verification/results/` 收录本次的输出，`verification/check.sh` 可从构建输入重新执行全 DEX 的改动清单、类型/成员解析与存档结构检查。
