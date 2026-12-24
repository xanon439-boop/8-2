# v399s34  地图扩展与陆战地形

[完整手机补丁](release/v399s34/AoC2_v399s34_PATCH.zip) · [地图对照图](release/v399s34/地图对照.png) · [各地块的来源和地形](release/v399s34/地块对应.csv) · [三天陆战实测](release/v399s34/实测三天陆战.csv) · [验证记录](release/v399s34/验证记录.txt)

## 手机上怎么换

适用于用户提供的 The Moe Reich 1.0.1 地图和 1936 年「世界大战的遗产」。下载上方完整补丁即可。该 ZIP 供替换 APK 内的文件，不可直接安装。

1. 把原 APK、旧存档和自制地图备份到游戏目录外，在 APK 副本上操作。旧存档留在原版，新版请新开 1936 剧本。
2. 解压完整补丁。替换 APK 根目录的 `classes.dex`、`assets/frontline/research.json`、`assets/map/Earth/config.json`。保留 `classes2.dex`。
3. 将以下三个目录整体换成包内的同名目录，避免遗留旧地图、国策或事件。注意路径只出现一层 `data` 或 `terrain_types`。
   - `assets/map/Earth/data/`
   - `assets/game/terrain_types/`
   - `assets/map/Earth/scenarios/kaissreich/`
4. 保留 Earth 的城市、背景、河流、地名、update 等其他原有内容。不要用补丁的 `assets` 整体替换原 APK 的 `assets`。按之前的方式重新签名。覆盖原安装时签名需相同。
5. 开始新游戏。建议先看中欧和巴西的地块密度，再查平原、山地、沼泽的单方向战宽是否分别为 70、50、50。若曾在游戏内编辑地图或导入过本地同名剧本，先把这些自定义覆盖文件另存，避免它们遮住新版。

[地图 data.zip](release/v399s34/data.zip) · [地形 terrain_types.zip](release/v399s34/terrain_types.zip) · [1936 剧本 kaissreich.zip](release/v399s34/kaissreich.zip) · [classes.dex](release/v399s34/classes.dex) · [config.json](release/v399s34/assets/map/Earth/config.json)

分包供查阅或修复。地图数据、索引、地形、配置、剧本和 DEX 配套使用。不要把单独的地形包或 DEX 混到 6,596 格版。

## 地图

亚洲增加 1,300 格、欧洲 1,000 格、北美 700 格、南美 1,000 格。原有地块保留编号。仅切分指定地区的陆地，海岸和地区外边界沿用原轮廓。兵牌锚点、陆海邻接和边界线随切分重算。新格继承原地块归属、核心、地区和荒地预设，不增发资源和驻军。重连原有铁路线，避免铁路跨越新增地块。地块数量从 6,596 增至 10,596，增加的行军段数会影响到达时间。没有用旧存档推测新占领线。

原有五档缩放共用一套地块编号。若继续把所有缩放文件散放到 APK，按用户原文件清单估算会超过 65,535 项。新版将每一档的陆地贴图合为 `data/scales/provinces/masks_10596_*.bin`。按地块偏移读取，内存仅保留最近一档的压缩数据，最大约 6.3 MiB。水面仍走原加载路径。地形图标复用用户原有的图标，丛林用森林图标，沼泽用河流图标。地名文件保持原样，有城市的新地块可沿用游戏的城市名回退机制，无城市的新地块可能没有独立地名。

## 地形规则

按[公开地形参数表](https://hoi4.paradoxwikis.com/Terrain)对照八类陆地地形。下表为基础值。每多一个进攻方向增加一半基础战宽。新 DEX 直接使用 JSON 的 `frontlineCombatWidth`，忽略旧的地图放大倍率。

| 地形 | 基础战宽 | 每多一向 | 行军成本加成 | 进攻修正 | 战斗额外装备损耗系数 |
|---|---:|---:|---:|---:|---:|
| 平原 | 70 | 35 | 0 | 0 | 0 |
| 丘陵 | 70 | 35 | +50% | −25% | 0 |
| 沙漠 | 70 | 35 | +5% | 0 | +15% |
| 森林 | 60 | 30 | +50% | −15% | 0 |
| 丛林 | 60 | 30 | +50% | −30% | +20% |
| 山地 | 50 | 25 | +100% | −50% | +30% |
| 沼泽 | 50 | 25 | +100% | −40% | +35% |
| 城市 | 80 | 40 | +20% | −30% | 0 |

每回合仍为三天。保留混编师按最吃力作战营计费、连续进占额外耗组织度和主动移动的 20% 门槛。过山时普通步兵基础值 4.5 乘 2，山地营基础值 3 乘 2。损耗系数乘在每日额外战斗磨损上，例如 +30% 代表原有这部分损耗乘 1.3。基础伤亡另行计算。地形压制进攻一侧，原生地形防御加成归零，避免叠加。

地形 JSON 也保存要塞、疾病、空优、补给流量、卡车损耗及温度参考值。当前版本只将战宽、移动、攻击和战斗装备损耗接入结算。游戏独有的建造成本、人口与经济增长、驻军维持、基础发展修正归零。河流、小镇、港口、荒芜之地保留定义兼容旧标签，渡河、港口设施和城市位置各自独立。湖泊沿用原地图的水面规则。

地形分配是以原地图为基础的近似重建。公开地理数据来自 [Natural Earth](https://www.naturalearthdata.com/)、[Mapzen Terrain Tiles](https://registry.opendata.aws/terrain-tiles/) 和[数据来源说明](https://github.com/tilezen/joerd/blob/master/docs/attribution.md)。地形分类参考城市锚点、地势高差、山脉、湿地、河口和原地图邻接。都市使用原标记及 1930 年代主要城市名单。未导入其他游戏的地图、美术或代码。

## 重建和复验

在仓库根目录使用 JDK 17，工具链同 v399s33。下列变量分别对应工作目录、JDK、包含 smali 与 R8 的工具目录、包含 dex2jar 依赖的目录。Python 3.12 环境使用 NumPy 2.3.5、SciPy 1.17.0、Shapely 2.1.2、pyshp 2.3.1、Pillow 和 Noto Sans CJK 字体。

在工作目录的 `input` 下放原始 `data.z01` 至 `data.z03`、`data.zip`、`terrain_types.zip`、`config.json` 及五份 `cities*.json`。脚本会补齐公开地理数据，按 `scripts/v399s34/input.sha256` 检查全部输入。工作目录放 Gson 2.11.0 的 `gson.jar`、libGDX 1.12.1 的 `gdx.jar`、`gdx-platform-1.12.1-natives-desktop.jar` 和 `gdx-jnigen-loader-2.3.1.jar`。

```bash
export JAVA_HOME="$JDK"
export PATH="$JAVA_HOME/bin:$PATH"
python -B scripts/build_v399s34.py --jdk "$JDK" --tools "$TOOLS" --output "$WORK/classes.dex" --keep-smali "$WORK/smali"
python -B scripts/audit_v399s19.py "$WORK/classes.dex" --output "$WORK/audit.json"
javac --release 8 -cp "$TOOLS/jars/*" -d "$WORK/regs" tests/v399s19/DexRegisterAudit.java
java -cp "$TOOLS/jars/*:$WORK/regs" DexRegisterAudit "$WORK/classes.dex"
javac --release 8 -cp "$LIB/*" -d "$WORK/export" tests/v399s20/Convert.java
java -Xmx2g -cp "$WORK/export:$LIB/*" Convert "$WORK/classes.dex" "$WORK/whole34.jar"
bash scripts/v399s34/rebuild.sh "$WORK" "$WORK/whole34.jar" "$WORK/classes.dex"
cmp "$WORK/output/release/AoC2_v399s34_PATCH.zip" release/v399s34/AoC2_v399s34_PATCH.zip
(cd release/v399s34 && sha256sum -c SHA256SUMS.txt)
```

脚本重新打开四份 ZIP，验证几何并集、邻接、归属、核心、资源签名和铁路。测试环境用桌面文件和地图接口替代安卓宿主，从成品 DEX 载入省份、地图索引和战斗类。渲染、输入、手机内存和安装仍需实机确认。
