# v399s3 七项修复的构建与回归

在仓库或源码包根目录运行下列命令。源码包包括本轮 7 项补丁与完整 Java 源、基线 DEX、回归使用的旧 DEX 与 6,596 省剧本。包内 `smali/` 给出本次实际涉及的每个完整类，`release/v399s3-critical/` 提供按类导出的完整方法、验收记录和手机步骤。[GitHub 发布目录](https://github.com/xanon439-boop/8-2/tree/codex/v391-three-day-kr/release/v399s3-critical)

## 构建

需要 Python 3.11、JDK 21、smali/baksmali 3.0.4 的运行时依赖和 D8 8.5.35。将 smali 套件和 `r8-8.5.35.jar` 放入工具目录的 `jars/`，并指定 JDK。基线 SHA-256 为 `c2e5d7e67282a1ed4a8b098439e8acb4e3171debb9be071616de73e94a868f07`。

```bash
export JAVA_HOME=/path/to/jdk21
export AOC2_TOOLCHAIN=/path/to/aoc2-toolchain
python3 -B scripts/build399s3_critical.py --jdk "$JAVA_HOME" --output build/classes.dex
sha256sum build/classes.dex
```

全部 7 项的产物 SHA-256 为 `131c1f80b8dedd011d3eaa405567603329ef5ccf82dfceb1835148cbd0356d1c`。用 `--modules` 可以只构建指定项，例如 `--modules campaign`。每个模块从同一份校验过的基线打补丁，最终版按脚本中固定的顺序合并。

## 行为回归

额外需要 dex2jar 2.4.28 的库目录，以及包含 `enjarify/` Python 包的 Enjarify 源码根目录。Android 输入后端的附加回归可通过 `ANDROID_JAR` 启用。本次完整验证使用 Android 8.1（API 27，4611349）的 Robolectric `android-all`，与上一版一致。

```bash
export ANDROID_JAR=/path/to/android-all-api27.jar
bash tests/v399s3-critical/run.sh build/classes.dex /path/to/dex2jar/lib /path/to/enjarify
```

脚本从两个版本的实际 DEX 构建测试用 JAR，执行剧本和战役的真实磁盘恢复、两种格式的存档兼容、事件、海军交付与撤退、和约及紧张度。最后运行上一批八项、地块和选国、P0-01 剧本索引的回归。原版模式用来复现已有问题，修复版模式才断言修复行为。各子目录可以单独运行。

## DEX 结构复核

源码 ZIP 的 `verification/` 另附全库引用、序列化和变更范围的独立扫描程序及本次结果。使用新的输出目录运行。

```bash
mkdir -p build
unzip -p release/v399s3-lowrisk/AoC2_v399s3_规则与触控八项修复.zip classes.dex > build/baseline.dex
bash verification/run.sh build/baseline.dex build/classes.dex \
  131c1f80b8dedd011d3eaa405567603329ef5ccf82dfceb1835148cbd0356d1c \
  build/dex-audit verification/expected-scope.tsv
```

运行时仍需在 Android 设备核验 ART、实际文件系统和完整战役。尤其是进程强停测试能验证下次启动选择哪一代，设备突然断电时的行为还取决于手机存储和文件系统。
