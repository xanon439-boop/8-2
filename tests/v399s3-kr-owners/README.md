# 凯撒帝国开局归属回归

在仓库根目录运行。需要 JDK 21（设置 `JAVA_HOME`）、dex2jar，以及随 dex2jar 安装的 ASM 和 ASM Tree 库。第三个参数是这些 JAR 所在的 `lib` 目录。

```bash
d2j-dex2jar.sh -f -o baseline.jar /path/to/p0-01/classes.dex
d2j-dex2jar.sh -f -o candidate.jar /path/to/patched/classes.dex
tests/v399s3-kr-owners/run.sh baseline baseline.jar /path/to/dex2jar/lib
tests/v399s3-kr-owners/run.sh candidate candidate.jar /path/to/dex2jar/lib
```

两个模式都从仓库的 `release/kaissreich-6596/kaissreich_6596_完整剧本.zip` 派生数据。脚本在各自的临时目录运行，结束时清理。

- 归属阶段调用翻译后的游戏和编辑器读取入口及重新填图入口。44 组比较逐一核对 6,596 省的控制方、法理归属、云南领土列表和读取来源。基线复现旧表和重新填图原行为，候选验证补齐、保留手涂边界与编辑器中立，以及对其他剧本或地图形状的隔离。
- 选国阶段从输入 JAR 取实际国家领土计数、选国缓存和概览文本方法。两种模式都保留同国同剧本的阴性对照，实时云南 28 省时旧缓存仍显示 17 省。候选额外验证调用实际修复方法后，同国同剧本的下一次刷新显示 28 省。

两阶段均使用 `-Xverify:all` 验证测试运行期间加载的 JVM 类。测试以替身提供地图几何标识、文件系统和渲染上下文，真机几何、Android DEX 验证和画面仍需在设备上核验。
