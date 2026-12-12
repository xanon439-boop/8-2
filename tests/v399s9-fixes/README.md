# v399s9a 自动回归

从项目根目录执行，使用 JDK 21、Python 3.11 以上、Android SDK 的 android.jar、dex-tools 2.4 和带 enter-art.sh 入口的 Android 9 x86_64 ART 环境。ART 运行器将本机 android-data 挂载到 /data。AOC2_TOOLCHAIN 指向原工程工具链，内含 jars 和 temurin-21.0.11+10。ANDROID_JAR、DEX2JAR_LIB、ART 分别指向上述 SDK 文件、dex-tools 的 lib 目录和 ART 目录。

```bash
set -eu
export JAVA_HOME="$AOC2_TOOLCHAIN/temurin-21.0.11+10"
export PATH="$JAVA_HOME/bin:$PATH"
testdir=tests/v399s9-fixes
work=$(mktemp -d)
dex="$work/classes.dex"
r8="$AOC2_TOOLCHAIN/jars/r8-8.5.35.jar"
python3 -B scripts/build_v399s9.py --android-jar "$ANDROID_JAR" --output "$dex"
cmp "$dex" release/v399s9a/classes.dex
java -Xmx2g -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$dex"
java -cp "$AOC2_TOOLCHAIN/jars/*" com.android.tools.smali.baksmali.Main disassemble -j 4 "$dex" -o "$work/smali"
python3 -B "$testdir/first/scan_links.py" "$work/smali" --dex "$dex" --detail "$work/links.tsv"
bash "$testdir/verify.sh" "$dex" "$work/smali" "$ART" "$r8"
bash "$testdir/run-final.sh" "$dex" "$work/game.jar" "$ANDROID_JAR" "$ART" "$r8" "$PWD/assets" "$work/logs"
```

使用同版仓库 assets 跑最后一步。离线源码包只包含编译需要的文件和面板贴图，不含 KR 剧本。编辑器测试使用临时样本，分别走内置和本地读取。其他探针使用 ART 或 DEX 转译后的 JAR，隔离图形、世界初始化和部分菜单。两个引擎的夹具分开编译，禁止打入游戏。run-final.sh 先检查每组进程退出码，再用 check_results.py 核对 33 项关键结果。

oldtouch 保留旧版测试的断言范围，按当前 10 个页签、Esc 111、F1 131、抬手前新弹窗不能穿透的规则更新，补齐离线 SpriteBatch。面板贴图测试单独运行。

```bash
mkdir -p "$work/panel"
javac --release 8 -encoding UTF-8 -d "$work/panel" $(find tests/v399s9 -name '*.java') src/v399s9-panel/CountryPanel{Assets,Input,Layout,Renderer,Text}399s9.java
java -cp "$work/panel" age.of.civilizations2.jakowski.lukasz.CountryPanelSuite399s9
```
