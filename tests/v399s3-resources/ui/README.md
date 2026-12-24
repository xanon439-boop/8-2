# 凯撒帝国地图资源界面回归

用 dex2jar 转译测量目标的 `classes.dex`，然后运行：

```bash
JAVA_HOME=/path/to/jdk bash run.sh \
  /path/to/game.jar \
  /path/to/kaissreich.zip \
  /path/to/release/provinces_terrain.zip \
  /path/to/assets \
  baseline \
  /path/to/release/kaissreich/kaissreich
```

`baseline` 验证发布前行为，`candidate` 验证修复。剧本 ZIP 可用作者原包或 Earth 6596 完整剧本包。脚本在临时目录解压旧版真实 4397 省多边形，使用剧本所有权，无荒地输入，旁观者模式。校对结果中旧地图指纹为 `334f2fdc239896c8`，406 条资源记录中 196 条在原作者 6596 表中的多边形指纹与旧图不同。

用真实资源装载和 UI 方法执行以下对照。

| 资源来源 | 目标几何 | 原版全部／钢铁／铝 | 修复版全部／钢铁／铝 |
| --- | --- | --- | --- |
| 作者 Earth 6596 | 实际 Earth 4397 | 0／0／0 | 406／182／82 |
| 原生 Earth 4397 | 实际 Earth 4397 | 406／182／82 | 406／182／82 |
| 作者 Earth 6596 | 真实 4397 几何改动一个顶点 | 0／0／0 | 0／0／0 |
| 原生 Earth 4397 | 真实 4397 几何改动一个顶点 | 0／0／0 | 405／182／81 |
| 原生 Earth 4397 | 旧图加模拟尾部形成未认证 6596 几何 | 0／0／0 | 0／0／0 |

统计真实 `ResourceMap.renderLand` 填色、地图标记候选、`editorLand` 经 `EditorMapPicker.resourcePreview` 填色，并验证 HUD 筛选命令、地图详情和普通省份资源卡里的六项数值。成功场景下，云南省 ID 1984 的每回合铝为 150、钨为 95。普通省份资源卡调用真实 `ResourceUi.draw`，对实际资源目录有图的槽位检查对应 PNG，其余槽位检查色块。测试替换 GL、纹理、视窗和单位宿主，统计游戏逻辑提交的操作。地图标记候选未经过当前像素缩放与网格密度的筛选。本夹具未用真实 6596 多边形正向验证 4397 到 6596。
