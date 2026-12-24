# v399s35  扩大补给范围，补全省份选中黄边

[已装 v399s34 的小补丁](release/v399s35/AoC2_v399s35_DEX.zip) · [单独的 classes.dex](release/v399s35/classes.dex) · [完整补丁](release/v399s35/AoC2_v399s35_PATCH.zip) · [验证记录](release/v399s35/验证记录.txt)

## 手机安装

- 已经装了 v399s34 的 10,596 格地球时，用小补丁。备份 APK 和存档，把解压出的 `classes.dex` 替换到 APK 根目录，保留 `classes2.dex` 和所有资源。沿用原签名方式。安装后可先在存档副本上核对补给视图。
- 仍是旧地图时，下载完整补丁。按 [v399s34 的安装说明](HANDOFF_CODEX_v399s34.md) 操作，所有替换文件都取自本次完整包。旧地图存档留在旧版，新图新开 1936 剧本。
- 两个 ZIP 选一个即可。补丁不含签名和完整 APK。

## 规则与实现

扩展地球上的补给中心按原来的低、中、高三档分别覆盖 4、5、6 步。沿可达地块计算。更远的地块可以纳入配送，同一中心要分配的物资也可能更多。没有调整产量、铁路运力、部队需求、封锁和外交权限。存档内仍然只记录档位。

地图切分后，7,526 对陆地边线保存在编号较高的一侧，原生高亮按较低编号寻找。加载完成时，`EarthBorders399s35.normalize` 一次性归位这些边线，不写回磁盘。选中陆地时，取原始多边形顶点生成闭合路径，用原生边线画法、选中色和动画透明度绘制。仅缓存当前选中地块的路径。海面、外交视图和编辑器沿用原处理。通行关系、地块编号、边界坐标和归属均未改动。

## 复验

沿用 s34 的 JDK 17、工具链和基座。

```sh
python -B scripts/build_v399s35.py --jdk "$J" --tools "$T" --output "$d/classes.dex"
python -B scripts/package_v399s35.py "$d/classes.dex" "$d/release"
unzip -oq "$d/release/AoC2_v399s35_PATCH.zip" -d "$d/sim"
bash tests/v399s35/run.sh "$d/sim" "$jar35:$deps/*" "$d/probe" "$jar34"
```

jar35 和 jar34 分别由对应成品 DEX 经 `tests/v399s20/Convert.java` 导出。deps 目录含 libGDX、桌面 natives、jnigen loader 和 Gson。测试用原生地图加载器、边线绘制方法、补给预览及配送范围计算，在桌面替代屏幕输出，固定运力和外交条件。未进行安卓实机测试。
