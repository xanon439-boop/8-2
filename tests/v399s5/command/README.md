# v399s5 指挥与海运回归

`scripts/v399s5_command.py` 对 screen-2 解码目录就地应用三项补丁。`apply` 接受 baksmali 根目录或其中的游戏包目录。二进制可以用 `scripts/build_v399s5.py` 构建。

准备能供 `javac` 读取的游戏类库 JAR、screen-2 发布 DEX、新 DEX、包含 `Earth/data/provinces/` 的 6,596 省地图 ZIP，以及有 `enter-art.sh` 的 Android 28 运行时目录。从仓库根目录执行下方命令。

```bash
tests/v399s5/command/run-art.sh GAME_COMPILE_JAR \
    release/v399s4-screen-2/classes.dex CANDIDATE_DEX EARTH_ZIP ART_RUNTIME_DIRECTORY
```

- 补线分别测试待命候选与军团预备队。移交指挥的志愿师仍可补线，外方自行指挥或仍在途的志愿师由原生地图指挥资格拦截。
- 序列化并重载受影响的旧档，核对原生指挥计数、计划归属和多师命令。检查合法移交、本地指挥、原发送方手工订单及志愿师的调动进度。
- 海军测试攻击方拥有唯一活动舰队时的真实登陆门槛，覆盖待返港、恢复少量组织度、无油以及缺少战斗状态的旧舰队。
- 铁路测试真实 Earth 省份上的独立航路。两端港口开放时封锁中继，随后接入绕行海区、撤销绕行并解除封锁。同步核对标准化枢纽产量和独立陆上铁路。
