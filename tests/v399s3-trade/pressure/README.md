# 贸易结算压力复跑

保留 `run.sh`、`CFG.java` 和 `MarketPressure.java` 在同一目录。使用 JDK 21。传入 DEX 时设置 `DEX2JAR_CP` 指向 dex2jar 及其依赖，传入已转译的 JAR 时可以省略这个变量。

```bash
JAVA_HOME=/path/to/jdk21 DEX2JAR_CP='/path/to/dex2jar/lib/*' ./run.sh /path/to/classes.dex
JAVA_HOME=/path/to/jdk21 ./run.sh /path/to/older-release.jar reference
```

夹具运行实际 `CampaignTrade.Market.allocate()`。它构造 130 个买家、最多 18 个卖家，以及六种资源的订单和供给。路径、损耗和起始泊位由夹具提供，结算、竞争、扣费和缓存管理由传入的 DEX 实现。海运场景检验无关缓存存活和四个缓存的对象身份。泊位测试逐个核对 130 个收货港和共同出发港只扣实际发货量。陆运竞争验证两组各 65 个国家分别收到 780 和 130。程序遇到断言失败或超时会退出并报告失败。

耗时仅包括该进程内 `Market.allocate()`，包含 JVM 首次执行开销。这里测的是桌面 JVM 人工回合，没有加载地图拓扑、图形界面或完整游戏回合。
