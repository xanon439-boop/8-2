# v399s3 贸易 JVM 回归

输入可以是 Android DEX 或由对应 DEX 转出的 JVM JAR。第二个参数是 dex2jar JAR 所在目录。脚本仅在临时目录编译，工作区不产生文件。

```sh
export PATH="/workspace/aoc2-toolchain/temurin-21.0.11+10/bin:$PATH"
./run.sh /path/to/661dec3a.dex /path/to/dex2jar-jars baseline
./run.sh /path/to/market-only.dex /path/to/dex2jar-jars market
./run.sh /path/to/combined-candidate.dex /path/to/dex2jar-jars fixed
```

`CampaignTrade.productionEstimate` 通过实际生产输入读取一个健康、由本国连通的原始钢量 40 的省，得到原料国产 100。回归测试旧版的未售全归国内，再检查候选出口预留、真实军工输入、旧库存、进口、原油、精确油零头和库存结算幂等。报价与成交回归复用 DEX 的 `quoteCargo0` 和 `commit`，包括单批 8、两批 16、25% 海损到货 12、预算、出口池透支和拒绝后余额。夹具供应路线端点与航运容量，不运行世界地图航路搜索或图形界面。

`fixed` 额外验证手动换法扣费、资格门槛、无换法冷却，同回合预览刷新以及已记录账单原样保留。PP 用实际游戏储存单位，其中 150.0 界面点为 1500 储存单位。

可单独用 `laws` 或 `bonuses` 定位换法及倍率回归。

运输船扩展单独用 `transport-baseline` / `transport`。夹具使用两个真实省份对象构造可达的港与邻海，走 `CampaignTrade.readNavalWork` 和 `Shipyards398z.settle`，同一回合重复提交。自由贸易、一个造船坞、备料足够、待造队列充足时，20 回合基线入库 80 艘，修订版应入库 92 艘，原料仍记一条工作线。

含运输船补丁的完整候选用 `complete`，一次跑完贸易、法律、军工与船坞倍率以及运输船入库。
