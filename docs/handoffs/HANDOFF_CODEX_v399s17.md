# 《钢铁雄心4 × 凯撒世界》全代际修改记录与 Codex 交接文档（v399s10 ～ v399s17）

- **GitHub 仓库**：`xanon439-boop/8-2`
- **开发分支**：`codex/v399s15-hoi4-complete`
- **锁定基座 DEX**：`release/v399s9/classes.dex`（SHA-256: `5e3cb43927256433e0586deccf889b3dc397d1b4a8de78044a888e516ab9729d`）
- **最新编译产物 DEX**：`release/v399s15/classes.dex`（SHA-256: `d0255a3587d3264be94e2d5957752a9d9d731f1657b2495db63a02a11ca93aba`）
- **最新整合 ZIP**：`release/v399s15/AoC2_v399s15_钢铁雄心4全套终极整合补丁.zip`（5,811,795 bytes，SHA-256: `f44df3b0e969c27924ddda213ae5f9d60b368fa7d0a96f2f963987d5a4703c54`）

---

## 一、全代际修改总览（v399s10 ～ v399s17）

| 代际 | 核心目录 / 脚本 | 主要变更内容 |
| :--- | :--- | :--- |
| **v399s10** | `src/v399s10-startup/`<br>`scripts/v399s10_startup.py`<br>`assets/UI/v399s10_startup/` | 1. HOI4 风格主菜单、剧本档案、选国大厅、原生冷启动进度条与 `Bundle.properties` 名言轮换。<br>2. 修复 `Bundle__zh.properties` 双下划线路径、修复多行名言字号重叠与糊脏底条。<br>3. 开局事件窗重做为 HOI4 经典历史电报风（纯净无红火漆羊皮纸 `hoi4_dispatch_paper.png` + `opening_dispatch.json` 总开关 `enabled`）。 |
| **v399s11** | `src/v399s11-ai/`<br>`scripts/v399s11_ai.py`<br>`assets/UI/v399s11_ai/` | 智能海陆 AI：空海登陆解封、护航协同、攒拳合击、封口包饺子、提前急退。 |
| **v399s12** | `src/v399s12-combat/`<br>`scripts/v399s12_combat_night.py`<br>`assets/UI/v399s12_combat/` | 战线破局机制（补给过载惩罚、修复攻方超宽、每日增援限速、AI 质控募兵）+ 午夜靛蓝月光夜幕（`combat_night_config.json`，RGBA `(0.025, 0.036, 0.095, 0.27)`）。 |
| **v399s13** | `src/v399s13-supply-ai/`<br>`scripts/v399s13_supply_ai.py`<br>`assets/UI/v399s13_supply_ai/` | AI 补给节点感知与防堆叠疏散（低补给前线严格保底 1～2 师不放空门，超载智能疏散）。 |
| **v399s14** | `src/v399s14-warfare/`<br>`scripts/v399s14_*.py`<br>`assets/UI/v399s14_warfare/` | 地形战宽 ×3（150/180/240）、攻方组织度压制 ×1.65、AI 30 宽编制与年份/产能装甲占比、真实海战沉损与战报、铁路仅补给层显示、5 回合补给刷新（已根治第 1 回合补给递归 `StackOverflowError` 闪退）。 |
| **v399s15** | `src/v399s15-complete/`<br>`scripts/v399s15_*.py`<br>`assets/UI/v399s15_complete/` | 1. 海军界面重做（枪钢黄铜海战徽章 + 制海权色条）+ 岸轰支援 + 潜艇破交↔护航反潜闭环。<br>2. AI 30 宽步炮/装甲模板自动升级与军工产线联动。<br>3. 中后期回合防卡顿优化。<br>4. 指挥官 5 大实战特质成长 + HOI4 陆海战损总账面板（4 页签、双国旗拉锯战损条、`ui_theme_config.json`）。<br>5. 全 DEX 9,627 类冲突审计修复（恢复 `CountryPanelChrome399s9` 兼容方法、修复 Android 返回键优先级、`Menu_InGame_WarDetails` 构造修复）。 |
| **v399s16** | `src/v399s16-visual/`<br>`scripts/v399s16_visual.py`<br>`assets/UI/v399s16_visual/` | **局内主 HUD 全套 HOI4 拉丝钢金换皮（14/14 挂钩全部命中，零逻辑改动）**：<br>- `Decide358.fuel`：彻底替换突兀浅米色燃油块为深枪钢三态油量槽。<br>- `IndustryUi.topBackground`：顶栏拉丝深钢 + 黄铜底边。<br>- `CommandDrawer$Button.drawButtonBG`：顶部 9 枚导航按钮换皮（支持选中/悬停态）。<br>- `Alert397x.draw`：顶部告警条胶囊换皮。<br>- `FormationDockUi.paint/drawEmpty`：底部集团军指挥卡与空槽换皮（已移除压字肖像框）。<br>- `FieldTouch.selectionBar` / `ArmyDesk`：左下操作条换皮。<br>- `EndTurn325.draw` / `Outline340.draw`：军绿黄铜回合按钮与右侧大纲把手。<br>- `AoCGame.render`：`MapVisual399s16` 屏幕四边柔和指挥室暗角与微暖纸调。<br>- 全项由 `visual_overhaul_config.json` 热控，关闭时自动回退经典暗底。 |
| **v399s17** | `src/v399s17-mapstyle/`<br>`scripts/v399s17_mapstyle.py`<br>`assets/UI/v399s17_mapstyle/` | **HOI4 地图 GLSL Shader 与光影质感升级（零逻辑改动）**：<br>- `Map382` 政治地图 GLSL Shader：低饱和军用调色（`0.62`）+ 微暖灰调 + 随缩放动态透明度（远景 `0.84` / 近景 `0.64` 透出底层山脉河流）。<br>- `Map382.drawGlow` / `borders`：国境双层外炭黑柔和轮廓 + 内浓郁国色带，内部省界柔和 `0.65×`。<br>- `Relief394.draw`：山体浮雕平视透明度由 `0.55` 提升至 `0.78～1.00`。<br>- `Map394` 海洋 GLSL Shader：四级深海普鲁士海军蓝（`#102638` → `#19394D` → `#305568` → `#527780`）+ 动态反光降 40%（带首次预编译检查与失败自动回退）。<br>- `CityLights399a.draw`：收敛满屏黄色麻点为精致大城微光（直径 `0.48×`、外晕 `0.35×` + 确定性缩放过滤，不动铁路灯与战争闪光；已彻底修复 Android 17 ART `cmpl-float` + `if-gtz` 校验问题）。<br>- 全项由 `map_style_config.json` 18 字段 100% 真实控制。 |

---

## 二、二进制贴图资产清单（本地 / 整合 ZIP 随附）

以下 PNG 贴图位于本地 `assets/UI/` 及整合 ZIP 中（Git 仅追踪源码/脚本/JSON/校验码，迁移工作区时请一并拷贝）：
- `assets/UI/v399s9_panel/hoi4_dispatch_paper.png`（纯净无红火漆羊皮纸，`c51a3332...`）
- `assets/UI/v399s16_visual/hoi4_hud_steel_bar.png`（拉丝深钢顶栏 9-patch，`1a385fdb...`）
- `assets/UI/v399s16_visual/hoi4_hud_nav_btn.png`（深钢黄铜导航按钮 9-patch，`ee51f319...`）
- `assets/UI/v399s16_visual/hoi4_hud_army_card.png`（集团军指挥卡 9-patch，`2af52c0e...`）
- `assets/UI/v399s16_visual/hoi4_hud_turn_btn.png`（军绿黄铜回合按钮 9-patch，`dfa952e4...`）

---

## 三、标准构建命令

```powershell
python -B scripts/build_v399s15.py `
  --cached-smali C:\Users\29246\.gemini\antigravity\scratch\aoc2-v399s9-smali `
  --tools C:\Users\29246\.gemini\antigravity\scratch\aoc2-toolchain `
  --jdk "C:\Users\29246\.gemini\antigravity\scratch\aoc2_tools\jdk-17.0.21.1+2"
```

---

## 四、铁律约束（后续 Codex 修改必守）

1. **只改观感、零碰底层逻辑**：严禁修改经济、AI、战斗、回合、坐标布局、点击判定及原版 `Serializable` 存档类结构。
2. **Java 8 与零分配**：严禁使用 Lambda (`->`)、方法引用 (`::`)、逐帧 `new Color()` / `new String()` 渲染分配；绘制结束必须精确保存并恢复 `SpriteBatch` 原颜色。
3. **Android 17 ART 严格校验**：smali 注入严禁对 Float 寄存器使用 `if-eqz` / `if-nez`（必须 `cmpl-float` 转 Int 再分支）；严禁覆盖活跃寄存器；新增局部寄存器必须同步扩容 `.registers` / `.locals` 并验证参数寄存器映射；所有补丁脚本必须严格幂等。
4. **UTF-8 编码**：Windows PowerShell 写中文 JSON / Java 时必须显式 UTF-8，提交前检查零 `??` / `\ufffd` 乱码。
