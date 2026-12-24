# 多阶段前线计划回归

需要 JDK 21（设置 `JAVA_HOME`）以及 dex2jar 和它的 ASM JAR。先把基线与候选 DEX 译为 JVM JAR，再运行同一夹具的两个模式。

```bash
d2j-dex2jar.sh -f -o baseline.jar /path/to/baseline/classes.dex
d2j-dex2jar.sh -f -o candidate.jar /path/to/candidate/classes.dex
tests/v399s3-lowrisk/front/run.sh baseline baseline.jar /path/to/dex2jar/lib
tests/v399s3-lowrisk/front/run.sh candidate candidate.jar /path/to/dex2jar/lib
```

夹具调用实际的回合处理、前线重算、边线搜索、计划推进和元帅投影方法，并用原版 `BattlePlans.Plan` 类通过 Java 序列化往返。它用可控地图模拟边界移动，记录命令入口调用。测试保留五跳搜索限制，覆盖六跳失联、回到原锚或五跳范围、活动和暂停计划、正常推进与新阶段失联、后撤及登陆分支。失联期间的零发令和复返后暂停计划无进攻分别断言。
