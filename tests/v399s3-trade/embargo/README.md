# 禁运费用回归

此夹具复用仓库影响力回归里的真实 Game 与 Market，直接执行玩家禁运、解除禁运、派遣武官的实际 Runnable，以及游戏的 AI 禁运方法。只替换消息与菜单刷新所需的少量界面宿主，不运行 Android 界面。可以用 `INFLUENCE_FIXTURE` 指定上游夹具文件。构建和转译在临时目录进行，不改仓库。

```sh
export PATH="/workspace/aoc2-toolchain/temurin-21.0.11+10/bin:$PATH"
./run.sh /path/to/old.dex /path/to/dex2jar-jars baseline
./run.sh /path/to/candidate.dex /path/to/dex2jar-jars check
```

新候选验证 49.9 PP 拒绝和 50.0 PP 扣费；AI 149.9 PP 拒绝和 150.0 PP 成功后保留 100.0 PP。候选和基线均要求解除免费，任一贸易方施禁都让实际成交为零，解禁后恢复成交，玩家和 AI 派遣武官的费用仍为 25.0 PP，且 AI 仍保留 100.0 PP。PP 底层以十分之一点计数。另对转译后的真实方法静态核对菜单的三个标价文案和可支付门槛。
