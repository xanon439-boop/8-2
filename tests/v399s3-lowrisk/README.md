# v399s3 八项修复的构建与回归

在项目或源码 ZIP 的根目录运行以下命令。源码 ZIP 自带上一版 DEX、核对领土所用的剧本，以及本次修改到的所有完整 smali 类，位于 `smali/`。手机补丁的安装步骤与每项复测场景见[交付清单](https://github.com/xanon439-boop/8-2/tree/codex/v391-three-day-kr/release/v399s3-lowrisk)。

## 构建

需要 Python 3.11、JDK 21、smali/baksmali 3.0.4 的运行时依赖和 D8 8.5.35。将 smali 套件及 `r8-8.5.35.jar` 放在工具根目录的 `jars/` 中。

```bash
export JAVA_HOME=/path/to/jdk21
export AOC2_TOOLCHAIN=/path/to/aoc2-toolchain
python3 -B scripts/build399s3_lowrisk.py --jdk "$JAVA_HOME" --output build/classes.dex
sha256sum build/classes.dex
```

发布文件为 13,056,388 字节，SHA-256 为 `c2e5d7e67282a1ed4a8b098439e8acb4e3171debb9be071616de73e94a868f07`。构建脚本会先核对基线 SHA，依次应用六个模块，再从同一份代码生成编译用的游戏类签名，编译新增 Java 类并合入 DEX。

## 原版与修复版对照

运行回归需要 dex2jar 2.4.28 的库目录。脚本自行提取、反汇编并转换两个待测 DEX。每个版本独立启动 JVM。测试输出的 `baseline` 表示原版复现，`candidate` 表示修复版断言。

```bash
bash tests/v399s3-lowrisk/run.sh build/classes.dex /path/to/dex2jar/lib
```

如需一并执行 Android 后端队列，让 `ANDROID_JAR` 指向 Android 运行时类库再运行同一命令。此次使用 Android 8.1（API 27，构建 4611349）的 Robolectric `android-all` JAR，SHA-256 为 `01b3364bc0b4ca099929aa4d818529c7ec05e18b9e4c1e667f99955b16ae19b4`。队列、游戏取消和新触摸分发来自实际 DEX，系统触摸事件与绘制端使用测试夹具。设备是否以及何时发出取消事件仍需真机核验。

回归包括存档 AI 读取、经济、行军、舰队、前线、旧宣战队列和触控，最后检查 Earth 6,596 省归属、选国缓存和 P0-01 剧本索引。各子目录可以单独运行，对应参数见其中的 `run.sh`。
