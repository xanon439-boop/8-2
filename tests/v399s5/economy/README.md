# v399s5 经济回归

使用 Android 9 或以上的 ART。设置 `D8_JAR` 指向 D8/R8 JAR，`ANDROID_DATA_HOST` 指向 ART 启动脚本挂载为 `/data` 的本地目录，`JAVA_HOME` 指向 JDK。提供 `v399s4-screen-2` 的实际 DEX 及与它对应的 dex2jar 编译用 JAR。

```bash
tests/v399s5/economy/run-art.sh \
  /path/to/v399s5/classes.dex \
  release/v399s4-screen-2/classes.dex \
  /path/to/screen-2.jar \
  /path/to/enter-art.sh
```

首个 ART 进程使用 screen-2 发行 DEX 写出旧全量、拆分存档头与省份存档。第二个进程在新版 DEX 中读取并检查核心、保证独立、征募期限和存档重读，同时核对矿产尾数守恒、石油账单、AI 贸易法案与作者顾问费用范围。
