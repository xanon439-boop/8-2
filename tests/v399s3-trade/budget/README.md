# 自动进口预算回归

运行使用真实 DEX 转译的 Game、Market 及 Country。夹具与影响力测试共用 `influence/TradeFixture.java` 的地图及报价条件。脚本只在临时目录编译。

```sh
export PATH="/workspace/aoc2-toolchain/temurin-21.0.11+10/bin:$PATH"
./run.sh /path/to/budget.dex /path/to/dex2jar-jars check
./run.sh /path/to/pre-budget.dex /path/to/dex2jar-jars legacy-write /tmp/prior-country.bin
./run.sh /path/to/budget.dex /path/to/dex2jar-jars legacy-read /tmp/prior-country.bin
```

`check` 调真实 Market.allocate，覆盖三种回合轮转、同轮再次运行、显式零预算、一座民工、默认不限、手工订单占满及超过预算、手工订单后余量、供货不足时两国竞争、多种原料共用同一预算。装运量、实际到货、双方民工和剩余民工均按真实结算账检查。新存档使用 Country 的真实自定义反序列化方法做往返，旧存档从无预算字段的 DEX 生成。
