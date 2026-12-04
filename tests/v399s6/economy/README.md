# 开局经济与矿产存档回归

在仓库根目录运行。将 `D8_JAR` 指向 D8/R8 JAR，将 `ANDROID_DATA_HOST` 指向 ART 脚本挂载为 `/data` 的目录，并使用与发行 v399s5 DEX 对应的转译 ABI JAR。

```bash
tests/v399s6/economy/run-art.sh \
  /path/to/v399s6/classes.dex \
  release/v399s5/classes.dex \
  /path/to/v399s5-abi.jar \
  /path/to/enter-art.sh
```

首个 ART 进程使用已发行 v399s5 写入真实旧全量和拆分存档头。第二个进程在受控的相同及改版地图上检查矿产覆盖、显式零、作者原值、原生编辑和撤销、剧本重存及两类存档往返。工业检查覆盖作者设置与自然发展基线各自的变化，以及读取旧战役后的累计增长。

可再提供两个参数来复验真实的制作台改件。第五个参数为带有 `Earth/data/provinces` 的 Earth 6596 ZIP，第六个参数为制作台导出的 KR 游戏改件 ZIP。该改件应将德国开局政治点设为 150、首都 #2142 工业槽设为 2、原有矿省 #46 的铬覆盖为 9。`tools/jser.py` 提取原生 ZIP 的坐标和海域标记，ART 使用这些数据计算实际地图签名。原始归属及铬 3 从发行 KR ZIP 读取。
