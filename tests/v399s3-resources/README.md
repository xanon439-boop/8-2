# v399s3 省份资源修复的构建与回归

源码包包含编译所需的 P0/P1 七项修复版 DEX、两份原作者的 KR 主文件，以及资源与上一版回归所用的地图、旧补丁和夹具。`smali/` 给出这次涉及的完整类，`release/v399s3-resources/` 含完整方法、逐省原值、验收记录和手机复测步骤。

## 构建

使用 Python 3.11 或更新版本、JDK 21、smali/baksmali 3.0.4 及其依赖，以及 D8 8.5.35。将 smali 套件和 `r8-8.5.35.jar` 放入工具目录的 `jars/`。从源码包根目录执行以下命令。

```bash
export JAVA_HOME=/path/to/jdk21
export AOC2_TOOLCHAIN=/path/to/aoc2-toolchain
python3 -B scripts/build399s3_resources.py --jdk "$JAVA_HOME" --output build/classes.dex
sha256sum build/classes.dex
```

构建器会检查基线和两个剧本主体的 SHA-256，再对照六维资源表，生成需要迁移的省份轮廓证据。输入基线的 SHA-256 为 `131c1f80b8dedd011d3eaa405567603329ef5ccf82dfceb1835148cbd0356d1c`。

## 验证

资源用例需要 dex2jar 2.4.28 的库目录，包含 ASM 和 ASM Tree。执行专项回归后，可以继续检查此前的七项 P0/P1 修复、八项规则与触控修复、6,596 省归属和剧本索引。后一组另需 Enjarify 的源码根目录。完整 Android 输入后端的附加测试使用可选的 Android 8.1（API 27）Robolectric `android-all`。

```bash
export ANDROID_JAR=/path/to/android-all-api27.jar
bash tests/v399s3-resources/run.sh build/classes.dex /path/to/dex2jar/lib
bash tests/v399s3-critical/run.sh build/classes.dex /path/to/dex2jar/lib /path/to/enjarify
python3 -B tests/v399s3-resources/author.py --output build/原剧本406省资源.tsv
```

资源脚本分别从基线和本版 DEX 生成 JAR。普通存档和分卷存档由旧版游戏方法写入，再交给本版读取。源码 ZIP 中的 `verification/` 附有独立结构扫描工具、白名单和本次的扫描结果。

```bash
bash verification/check.sh build/classes.dex build/structure
```

另可复核地图加载中途和手工配对时的缓存更新。运行后，刚在审核界面重新配对的省会即时退出预览，待确认的目标省在点击确认后才获得产量。

```bash
PATH="$JAVA_HOME/bin:$PATH" JAVA_TOOL_OPTIONS='-Dresource.verifyHotPair=true -Dresource.verifyMapReadiness=true' \
  bash verification/行为复查/run.sh build/classes.dex /path/to/dex2jar/lib \
    release/kaissreich/kaissreich release/kaissreich-6596/kaissreich_6596_完整剧本.zip fixed
```

测试覆盖实际游戏的填色、筛选、详情六项数值、编辑和存读档调用。4,397 省方向使用实际地图多边形，6,596 省方向使用作者记录的地图和矿区指纹。手机 ART、GL 渲染和具体安装的数据目录仍需要真机验收。
