# 剧本编辑器整代保存回归

需要 JDK 21（设置 `JAVA_HOME`）、dex2jar 和随其安装的 ASM JAR。把基线、候选 DEX 各译为 JVM JAR，然后运行同一脚本。

```bash
d2j-dex2jar.sh -f -o baseline.jar /path/to/baseline/classes.dex
d2j-dex2jar.sh -f -o candidate.jar /path/to/patched/classes.dex
tests/v399s3-critical/scenario/run.sh baseline baseline.jar /path/to/dex2jar/lib
tests/v399s3-critical/scenario/run.sh candidate candidate.jar /path/to/dex2jar/lib
```

测试复用 P0-01 的最小地图夹具，从实际 `Game.saveScenarioResult399s` 执行完整保存，并查验事件、Buff、归属、元数据、索引和来源标志。基线复现先换事件文件、再在核心分片写入失败留下混合版本。候选检查核心、Buff、索引失败时的诊断、旧代、重试以及内置覆盖。以独立 JVM 在事件写完、旧目录移走、新目录切换或索引写完后中断，再启动真实剧本目录读取，检查完整代选择。最后验证同图损坏剧本的回滚不会盖掉随后成功保存的健康剧本。

故障钩子只模拟磁盘写失败、目录重命名失败和进程中断；生产保存路径和 JSON/Java 序列化使用输入 JAR 的实际方法。测试在临时目录运行结束后清理，Android 设备的目录同步仍需在设备上核对。
