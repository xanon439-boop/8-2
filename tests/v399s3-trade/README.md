# v399s3 原料贸易复现

完整安装补丁只含 APK 根目录的 `classes.dex`。完整源码包按项目原路径保存 Java、DEX 补丁、回归以及上一版的构建输入。构建需要 Python 3、Temurin 21、项目使用的 smali / baksmali 3.0.4 和 R8 8.5.35。工具目录的 `jars/` 放 jar 及其依赖，子目录 `temurin-21.0.11+10/` 放 JDK，也可用构建命令的 `--jdk` 单独指定。

```bash
python3 -B scripts/build399s3_trade.py --tools /path/to/aoc2-toolchain --output out/classes.dex
JAVA_HOME=/path/to/jdk21 bash tests/v399s3-trade/run.sh out/classes.dex /path/to/dex2jar/lib
```

总脚本只在临时目录转译两个 DEX，调用真实游戏方法和菜单回调。旧版由同包附带的省份资源修复 ZIP 解出。各测试目录的脚本也可单独运行。 `pressure/` 校验 130 买家的配额、贸易民工、运力、共享航线缓存和港口占用。夹具提供世界、路线和图形界面的宿主，不含手机 Android 运行时。

`desk/run.sh GAME_JAR_OR_DEX` 运行界面与动作夹具。再传 `CANDIDATE_DEX_FOR_HOOK_CHECK` 同时检查输入、渲染及生命周期的原生挂钩，需要 `AOC2_TOOLCHAIN/jars` 下的 baksmali；工具缺失时明确失败。

可在完整仓库运行 `bash tests/v399s3-resources/run.sh out/classes.dex /path/to/dex2jar/lib` 复查原有的 406 省资源数据。源码包的 `verification/results/` 收录本次的输出，`verification/check.sh` 可从构建输入重新执行全 DEX 的改动清单、类型/成员解析与存档结构检查。

`desk/` 是钢4式整屏贸易面板的离线回归：在 1280×720、1920×1080、2400×1080 及带刘海的 2340×1080 下核对全部可点区域不小于 48 dp、互不重叠、间距不小于 8 dp、不出屏；用真实触控坐标点“+/−”、法案卡片、预算步进与滑条、自动贸易开关，并与旧 `Trade339`/`Law341`/`TradeBudget399s` 菜单回调写入的订单、预算、法案、政治点和提示逐项对照；面板打开时触控、滚轮与返回键全部被拦截；绘制异常回落到原菜单。第二个参数传 DEX 时，`check_hooks.py` 用 baksmali 核对 `AoCGame` 各输入入口的第一条调用是面板、面板紧随 `PartyHold.draw` 绘制、入口改调 `TradeDesk400.enter`。第二轮增加：472–512 dp 窄屏下最多两行的通知区完整显示拒绝原因和额度提示；屏幕尺寸或安全区变化时重新核对并延迟回落；`usable()` 探测法案页；法案卡二次点按确认（点别处或 3 秒取消）；只有 0 号指针的取消重置手势；滚动条拖动与“第 n–m / 共 k”；底部“更多”菜单；`check_hooks.py` 另核对字库覆盖全部 `src/v399s3-trade/*.java` 字面量和 Law341、CampaignTrade、Dip345 的常量字符串。没有 GL，面板的像素效果和国旗位置需要真机确认。
