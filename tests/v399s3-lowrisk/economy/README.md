# 战争支持顾问与紧急燃油征购回归

需要 JDK 21（设置 `JAVA_HOME`）和通过 dex2jar 转换的基线、候选 DEX。

```bash
d2j-dex2jar.sh -f -o baseline.jar /path/to/baseline/classes.dex
d2j-dex2jar.sh -f -o candidate.jar /path/to/candidate/classes.dex
tests/v399s3-lowrisk/economy/run.sh baseline baseline.jar
tests/v399s3-lowrisk/economy/run.sh candidate candidate.jar
```

夹具调用 JAR 中的真实顾问任免、战时支持和政治点数公式、决议状态、实际征购、库存限额、冷却与 AI 执行。它验证 0、10、249、250 及 450 的可用空间，以及陈旧界面、政治点数不足、连续点击、并发下单和入库异常。夹具还注入已写入持久冷却后抛错，检查两份冷却和旧库存镜像回滚、玩家失败提示、AI 原异常上抛，以及常规拒绝保留已发生的其他状态变化。AI 限额拒绝用注入的较低容量检查。其余支撑设施使用受控的内存替身，测试用 `-Xverify:all` 验证所加载的 JVM 类。
