# v399s9 方案 C（真·HOI4 顶部页签式国家面板）冻结技术规格书（SPEC）

> **状态**：已冻结，供核心执行子代理 `gpt-6.2-sol` 严格按边界落地与独立审查。  
> **适用仓库**：`xanon439-boop/8-2`（分支 `codex/v399s9-panel-redesign`）

---

## 1. 架构目标与总览

将左栏国家面板下半区从“多层堆叠互相挤压”重构为 **HOI4 风格顶部页签式（Tabbed）单一内容槽**：

- **上半区固定可见**：
  1. `Menu_InGame_CivInfo`（国旗/国名/领袖/地区，`列强` 徽章内嵌至标题卡右下角安全区，不再上突撞击顶部预警栏）
  2. `Menu_InGame_CivInfo_Stats`（两层 HOI4 政党与国策卡 + 单行民族精神条，超出 1 行时标题提示 `民族精神 N · 点击展开 >`）
- **中部统一页签栏（复用 `INGAME_CIV_INFO_DIPLO_ACTIONS` / `Menu_InGame_CivInfo_Stats_DiploActions`）**：
  - 紧贴 `INGAME_CIV_INFO2` 下方（`tabY = stats.getPosY() + stats.getHeight() + 2`），**本国与他国均常驻显示**：
  - **本国（2 页签）**：`[ 国情与外交 ]`（索引 0） | `[ 国家管理 ]`（索引 1）
  - **他国（3 页签）**：`[ 国情与盟友 ]`（索引 0） | `[ 外交行动 ]`（索引 1） | `[ 关系评价 ]`（索引 2）
- **下半区单一内容槽（同一时刻仅显示 1 个主体菜单，彻底消除上下挤压、反向遮盖与小地图重叠）**：
  - `bodyY = tabY + tabH + 2`
  - `bodyH = Math.max(CFG.BUTTON_HEIGHT + CFG.PADDING, CountryPanelLive399s9.minimapLimit() - bodyY)`
  - 本国 Tab 0 → `INGAME_CIV_INFO_DIPLOMACY`；本国 Tab 1 → `INGAME_CIV_INFO_DECISIONS`
  - 他国 Tab 0 → `INGAME_CIV_INFO_DIPLOMACY`；他国 Tab 1 → `INGAME_CIV_INFO_ACTIONS`；他国 Tab 2 → `INGAME_CIV_INFO_OPINIONS`
  - 其余 3 个非激活下半区菜单必须通过 `actionClose()` 立即隐藏；`DIPLOMACY` 与 `DECISIONS` 原有冗余 `SliderMenuTitle` 高度清零且 `draw()` 置空（避免双重标题栏并释放 ~30px 净高度，同时保留非空 `getTitle()` 杜绝 NPE）。

---

## 2. 硬性边界与禁区（`allowed_paths`）

### 允许修改 / 新增的精确文件清单
1. **新增**：`src/v399s9-panel/CountryPanelTabs399s9.java`
2. **修改**：`src/v399s9-panel/GameUiPolish399s9.java`
3. **修改**：`src/v399s9-panel/CountryPanelLive399s9.java`
4. **修改**：`src/v399s9-panel/CountryPanelChrome399s9.java`
5. **修改**：`scripts/v399s9_panel.py`

### 严格禁区
- **禁止修改上述 5 个文件之外的任何业务源码或构建脚本**（尤其严禁改动 `build_v399s9.py`、`v399s6*`、`v399s7*`、`v399s8*`）。
- **零字段漂移**：禁止对任何现有游戏类的 `.field` 进行增、删或修饰符修改（保障与 `v399s7`/`v399s8` 存档 100% 兼容）。
- **零合成 Lambda**：所有 `src/v399s9-panel/*.java` 严禁引入 Java Lambda 或方法引用（避免生成 `$$ExternalSyntheticLambda*`）。
- **禁止执行 `git push` 或修改远程状态**；严禁读取/回显任何 Token 或 `~/.codex/auth.json`。

---

## 3. 分模块接口契约与实现细节

### 3.1 新增 `src/v399s9-panel/CountryPanelTabs399s9.java`（包名 `age.of.civilizations2.jakowski.lukasz`）

静态状态字段：
- `private static int ownTab = 0;`（`0` = 国情与外交，`1` = 国家管理）
- `private static int foreignTab = 0;`（`0` = 国情与盟友，`1` = 外交行动，`2` = 关系评价）
- `private static boolean syncing = false;`（重入保护）
- `private static int lastOpinionsCiv = -1;`（防止他国切换时 `关系评价` 显示上一个国家的旧列表）

公共静态方法契约（所有公共入口均需 `try/catch (Throwable ignored)` 防菜单过渡期空指针，渲染方法必须保存并恢复 `batch.getPackedColor()`）：

1. `public static void initTabElements(ArrayList elements, int width, int height)`
   - 若 `elements == null` 返回。
   - 若 `elements.size() < 3`，追加一个可点击的 `new Button_Transparent(0, 0, Math.max(1, width / 3), Math.max(1, height), true)` 作为第 3 个页签点击槽（索引 2）。

2. `public static void onTabClick(int index)`
   - 判断 `boolean own = CountryPanelChrome399s9.isPlayerCiv(CFG.getActiveCivInfo());`
   - 若 `own`：仅接受 `index == 0 || index == 1`，更新 `ownTab = index`。
     - 若切到 `ownTab == 1` 且 `DECISIONS` 菜单元素为空，先调用 `mm.rebuildInGame_Civ_Info_Decisions()`。
   - 若 `!own`：仅接受 `index >= 0 && index <= 2`，更新 `foreignTab = index`。
     - 更新 `mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = (foreignTab != 2)`。
     - 若切到 `foreignTab == 2` 且 `lastOpinionsCiv != CFG.getActiveCivInfo()`，刷新 `mm.rebuildInGame_Civ_Info_Opinions()` 并记录 `lastOpinionsCiv`。
   - 调用 `syncLowerPanel(mm)`，再调用 `mm.setOrderOfMenu_InGame_CivInfo()`。

3. `public static void onLegacyOpinionsToggle(MenuManager mm, boolean showOpinions)`
   - 兼容外部直接调用 `MenuManager.setVisible_InGame_CivInfo_Stats_Opinions(Z)`：
   - 设置 `foreignTab = showOpinions ? 2 : 1;`
   - 调用 `syncLowerPanel(mm);`

4. `public static void syncLowerPanel(MenuManager mm)`
   - 若 `mm == null || syncing` 返回。
   - `syncing = true; try { ... } finally { syncing = false; }`
   - 从 `mm.menus`（`List` of `List<SliderMenu>`，索引 `mm.INGAME`）安全取出 7 个菜单：
     - `civInfo` (`mm.INGAME_CIV_INFO`)
     - `stats` (`mm.INGAME_CIV_INFO2`)
     - `tabBar` (`mm.INGAME_CIV_INFO_DIPLO_ACTIONS`)
     - `diplomacy` (`mm.INGAME_CIV_INFO_DIPLOMACY`)
     - `decisions` (`mm.INGAME_CIV_INFO_DECISIONS`)
     - `actions` (`mm.INGAME_CIV_INFO_ACTIONS`)
     - `opinions` (`mm.INGAME_CIV_INFO_OPINIONS`)
   - **关闭动画保护**：若 `civInfo == null || stats == null || tabBar == null || !civInfo.getVisible() || Menu_InGame_CivInfo.hideAnimation`，直接返回（严禁在关闭退场动画期间重新打开任何菜单！）。
   - **页签栏定位与尺寸**：
     - `int tabX = stats.getPosX();`
     - `int tabW = stats.getWidth();`
     - `int tabY = stats.getPosY() + stats.getHeight() + 2;`
     - `int tabH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(30));`
     - `tabBar.setPosX(tabX); tabBar.setPosY(tabY); tabBar.setWidth(tabW); tabBar.setHeight(tabH); tabBar.setVisible(true);`
   - **按本国/他国配置页签槽位**：
     - `int activeCiv = CFG.getActiveCivInfo();`
     - `boolean own = CountryPanelChrome399s9.isPlayerCiv(activeCiv);`
     - `int count = own ? 2 : 3;`
     - 将 `tabBar` 内前 `count` 个元素均分宽度覆盖 `[0, tabW)`（最后一项吸收余数防 1px 缝隙），`posY = 0`，`height = tabH`，`setVisible(true)`，`setClickable(true)`；多余元素（如本国时的索引 2）`setVisible(false)`。
     - 调用 `tabBar.updateMenuElements_IsInView()`。
   - **统一计算下半区内容槽**：
     - `int bodyY = tabY + tabH + 2;`
     - `int limit = CountryPanelLive399s9.minimapLimit();`
     - `int bodyH = Math.max(CFG.BUTTON_HEIGHT + CFG.PADDING, limit - bodyY);`
   - **如果处于他国且 `foreignTab == 2` 且 `lastOpinionsCiv != activeCiv`**：
     - 记录 `lastOpinionsCiv = activeCiv;`
     - 临时安全重建 `opinions`：调用 `mm.rebuildInGame_Civ_Info_Opinions()`（因 `syncing == true` 不会无限递归），并重新读取 `opinions` 引用。
   - **严格互斥显示**：
     - 选出唯一激活菜单 `activeBody`：
       - `own`：`ownTab == 1 ? decisions : diplomacy`
       - `!own`：`foreignTab == 0 ? diplomacy : (foreignTab == 1 ? actions : opinions)`
     - 对其余 3 个非激活菜单调用 `actionClose()`。
     - 若 `activeBody == decisions`：先把 `decisions` 内所有非空 `MenuElement` 调用 `e.setVisible(true)`（抵消 `Decisions.actionClose()` 清空子元素可见性的副作用！）。
     - 调用内部辅助 `placeBody(activeBody, tabX, bodyY, tabW, bodyH)`：
       - 先 `menu.setPosX(x)`、`menu.setPosY(bodyY)`（注意 `Decisions`/`Actions`/`Opinions` 的 `setPosY` 会改高度，所以**必须**先 `setPosY` 后 `setHeight`！）。
       - 计算内容自然高度 `contentH`：
         - 若 `menu.iMaxSliderPositionY > 0`，取 `menu.iMaxSliderPositionY`（对于 `Diplomacy` 也可取所有可见元素的最大底边 + padding 与 `iMaxSliderPositionY` 的较大值，确保 `IntelCard` + `外交面板 >` + 盟友/战争列表完整显示！）。
         - 否则取 `menu.getHeight()`。
       - 目标高度 `int targetH = Math.min(bodyH, Math.max(menu.getMinHeight(), contentH));`
       - 若 `bodyH < menu.getMinHeight()` 则 `targetH = Math.max(1, bodyH)`。
       - 再次校验 `menu.getPosY() == bodyY`，若被 `setPosY` 钳位（极矮屏）则保持安全位置；随后 `menu.setHeight(targetH)`，`menu.setVisible(true)`，`menu.updateMenuElements_IsInView()`。
     - 同步 `mm.INGAME_CIV_INFO_ACTIONS_VISIBLE = (!own && foreignTab != 2);`

5. `public static void drawTabBar(SliderMenu menu, SpriteBatch batch, int ox, int oy, boolean active)`
   - 在 `Menu_InGame_CivInfo_Stats_DiploActions.draw(...)` 的 `beginClip..endClip` 内替代 `drawMenu(...)`：
   - 读取 `boolean own = CountryPanelChrome399s9.isPlayerCiv(CFG.getActiveCivInfo());`
   - 页签标题：
     - 本国：`{"国情与外交", "国家管理"}`，选中项 `ownTab`
     - 他国：`{"国情与盟友", "外交行动", "关系评价"}`，选中项 `foreignTab`
   - 渲染风格（HOI4 金属黄铜页签）：
     - 未选中：暗钢底 `(0.10, 0.12, 0.14)`、暗黄铜边 `(0.42, 0.34, 0.22)`、底边 1px 黄铜分割线、浅米白/柔灰字。
     - 选中：亮钢蓝灰底 `(0.19, 0.23, 0.27)`、黄铜边 `(0.72, 0.60, 0.36)`、**顶部 2px 亮金高亮条 `(0.93, 0.77, 0.42)`**、底部与下方正文无缝衔接（不画底线）、亮金文字。
     - 悬停态微提亮。
     - 文字水平与垂直**真正居中**（带 `UiLayout.fit` 与 `scale <= 0.78f` 保护，绝不溢格或裁切底部笔画）。

---

### 3.2 更新 `src/v399s9-panel/GameUiPolish399s9.java`

新增方法：
- `public static void drawOpinionRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy, boolean active)`
  - 与 `drawActionRowBG` 视觉统一，用于 `Button_Diplomacy_Opinion` / `Button_Diplomacy_Opinion2`（`关系评价` 列表行）：
  - 内缩边距：`x = btn.getPosX() + ox + 3`, `y = btn.getPosY() + oy + 2`, `w = btn.getWidth() - 6`, `h = btn.getHeight() - 4`。
  - 边框：悬停/激活时 `GOLD`，常态 `DARK_BRASS`；底色：悬停/激活 `STEEL_LIT`，常态 `STEEL`；**左侧不画粗竖条**（避免紧贴国旗左缘产生拥挤感），右侧保留清晰对比度供绿色/红色好感度数值阅读。
  - 保护 `batch.getPackedColor()` 与 `batch.isDrawing()`。

---

### 3.3 更新 `src/v399s9-panel/CountryPanelLive399s9.java`

1. **`minimapLimit()` 提升为 `public static int minimapLimit()`**，供 `CountryPanelTabs399s9` 统一复用。
2. **`politicsHeight(int originalHeight)`**：
   - `want = Math.max(CFG.TEXT_HEIGHT * 5 + CFG.PADDING * 8, Touch399s6b.dp(150));`
   - `cap = Math.max(originalHeight, CFG.GAME_HEIGHT * 29 / 100);`
   - `return Math.max(originalHeight, Math.min(want, cap));`
3. **`drawPoliticsCard(...)` 比例与间距精修**：
   - 肖像宽：`int pw = Math.min(mw * 22 / 100, Math.max(24, upperH * 72 / 100));`
   - 右栏宽：`int rightW = Math.min(mw * 43 / 100, Math.max(114, mw - pw - 3 * pad - 88));`
   - 中栏（执政内阁 4 行）增加上下呼吸留白：`int rowPad = Math.max(1, rowH / 10);`，每行传入 `y + rowPad` 与 `Math.max(1, rowH - 2 * rowPad)`，防止 4 行文字在窄屏/高 DPI 下上下贴字！
   - `drawMeter(...)` 窄屏缩写：当 `w - valueW - 2 < CFG.frontTextWidth(label) * 0.56f` 时，将 `"稳定度"` 自动缩短为 `"稳定"`、`"战争支持"` 自动缩短为 `"战支"`，保证标签与百分比绝不挤撞。
4. **`fitDiplomacyHeight(ArrayList<?> elements, int originalHeight)`**：
   - 保留 `IntelCard` 3 行紧凑排布、`Button_Diplomacy_Wiki_Civ` 隐藏、其余元素（`外交面板 >` + 关系/盟友/战争）紧密续排逻辑。
   - **取消 `Math.min(originalHeight, contentH)` 截断**！直接返回 `contentH`（实际可视高度由 `CountryPanelTabs399s9.placeBody` 统一按 `bodyH` 上限管控并自动开启滚动）。

---

### 3.4 更新 `src/v399s9-panel/CountryPanelChrome399s9.java`

1. **`drawIntelFooter(...)` 修复缺失字形 `±`**：
   - 在计算宽度前做安全替换：
     ```java
     text = text.replace("估算 \u00b1", "误差")
                .replace("估算\u00b1", "误差")
                .replace('\u00b1', '约')
                .replace('\u203a', '>');
     ```
   - 保证原 `"估算 ±20% · 国力详情 ›"` 完整渲染为 `"误差20% · 国力详情 >"`，不再出现 `±` 空白缺口。
2. **新增 `public static void drawGreatPowerBadge(SliderMenu menu, SpriteBatch batch, int ox, int oy, String label)`**：
   - 将原突出在 `Menu_InGame_CivInfo` 顶边之上（撞击顶部预警栏）的 `"列强"` 徽章，改为内嵌于标题卡 **右下角安全区**（避开右上角 `X` 关闭按钮，底边与标题卡底内边距对齐）：
   - 若 `menu == null || batch == null || !batch.isDrawing()` 返回；若 `label == null || label.trim().isEmpty()` 回退 `"列强"`。
   - 徽章尺寸：`int pad = Math.max(4, CFG.PADDING);`；高度 `int bh = Math.max(CFG.TEXT_HEIGHT + 2, Touch399s6b.dp(17));`（不超过 `menu.getHeight() * 36 / 100`）；宽度按 `rank` 图标 + `label` 宽度自适应（上限 `menu.getWidth() * 32 / 100`）。
   - 位置：`int bx = menu.getPosX() + ox + menu.getWidth() - pad - bw;`、`int by = menu.getPosY() + oy + menu.getHeight() - pad - bh;`。
   - 绘制暗铜金边框 (`BRASS`) + 深黑铜底 (`COPPER`) + `Images.rank` 小图标（若有效）+ 金色 (`GOLD`) 居中文字；严禁超出 `[menu.getPosY()+oy, menu.getPosY()+oy+menu.getHeight()]`。
3. **新增 `public static String spiritHeaderText(int count, boolean scrollable)`**：
   - 若 `scrollable` 返回 `"民族精神 " + count + " · 点击展开 >"`，否则返回 `"民族精神 " + count`。

---

### 3.5 更新 `scripts/v399s9_panel.py`（所有 Smali 钩子契约）

1. **`SOURCES`** 新增 `"CountryPanelTabs399s9.java"`。
2. **`Menu_InGame_CivInfo`（`great_power_badge` 钩子）**：
   - 锚点：`Menu_InGame_CivInfo.draw(SpriteBatch, int, int, boolean)` 中 Great Power 分支（`:cond_7d` 起 `sget v1, Images;->dialog_title:I` 至 `:cond_181` 前 `setScale(v10)` 结束）。
   - 替换为调用 `CountryPanelChrome399s9.drawGreatPowerBadge(p0, p1, v12, p3, v1)`（其中 `v1` 读取 `iget-object v1, v0, Menu_InGame_CivInfo;->sGreatPower:Ljava/lang/String;`，注意保留寄存器类型与活跃寄存器 `v0`/`v10`/`v11`/`v12`/`p0`/`p1`/`p3` 不被破坏；用 `move/from16` 传参或整理连续寄存器后 `invoke-static/range`）。
3. **`Menu_InGame_CivInfo_Stats_DiploActions`（`tab_bar_hooks`）**：
   - `<init>()V`：在添加第 2 个元素（`$2`）到 `v6` 后，调用 `CountryPanelTabs399s9.initTabElements(v6, v1, v2)`（用 `FocusBadge;->panelWidth()I` 和 `CFG.TEXT_HEIGHT + CFG.PADDING * 3` 计算宽高，确保不破坏后续寄存器）。
   - `actionElement(I)V`：主体替换为调用 `CountryPanelTabs399s9.onTabClick(p1)` 后 `return-void`。
   - `draw(SpriteBatch, int, int, boolean)V`：将 `invoke-virtual {p0, p1, p2, p3, p4}, SliderMenu;->drawMenu(...)` 替换为 `invoke-static {p0, p1, p2, p3, p4}, CountryPanelTabs399s9;->drawTabBar(...)`。
4. **`Menu_InGame_CivInfo_Stats_Diplomacy`（`diplomacy_action_close`）**：
   - 新增方法 `.method protected actionClose()V`（调用 `const/4 v0, 0x0` + `invoke-super {p0, v0}, SliderMenu;->setVisible(Z)V` + `return-void`），确保页签切换可立即隐藏 `Diplomacy`。
5. **`Menu_InGame_CivInfo_Stats_Diplomacy$9` 与 `Menu_InGame_CivInfo_Stats_Decisions$13`（`hide_redundant_title`）**：
   - `<init>` 中在 `invoke-direct {p0, p2, p3, p4, p5}, SliderMenuTitle;-><init>(...)` 前插入 `const/4 p3, 0x0`（标题高度归零）。
   - `draw(SpriteBatch, int, int, int, int, boolean)V` 主体替换为 `return-void`（不再绘制冗余标题条）。
6. **`Menu_InGame_CivInfo_Stats_Opinions`**：
   - 在 `apply` 中增加 `actions_chrome` 钩子（与 `Actions`/`Decisions`/`Diplomacy` 一致）。
7. **`Button_Diplomacy_Opinion`（`opinion_row_style`）**：
   - 将 `drawButtonBG(SpriteBatch, int, int, boolean)V` 主体替换为 `invoke-static {p0, p1, p2, p3, p4}, GameUiPolish399s9;->drawOpinionRowBG(...)` + `return-void`。
8. **`MenuManager`（`civ_info_tabs_sync`）**：
   - 在以下 6 个方法的 `return-void` 之前插入 `invoke-static {p0}, CountryPanelTabs399s9;->syncLowerPanel(MenuManager;)V`：
     - `setVisible_InGame_CivInfo(Z)V`
     - `setVisible_InGame_CivInfo_Decisions(Z)V`
     - `rebuildInGame_Civ_Info_Diplomacy()V`
     - `rebuildInGame_Civ_Info_Decisions()V`
     - `rebuildInGame_Civ_Info_Actions()V`
     - `rebuildInGame_Civ_Info_Opinions()V`
   - 在 `setVisible_InGame_CivInfo_Stats_Opinions(Z)V` 的 `return-void` 之前插入 `invoke-static {p0, p1}, CountryPanelTabs399s9;->onLegacyOpinionsToggle(MenuManager;Z)V`（注意确认 `p1` 在该方法体内是否被覆写！检查 `MenuManager.smali:112019`：`const/4 p1, 0x0` 会覆写 `p1`！！因此**必须在方法开头或根据分支先保存原始布尔值，或直接替换 `setVisible_InGame_CivInfo_Stats_Opinions(Z)V` 末尾使用 `iget-boolean v0, p0, MenuManager;->INGAME_CIV_INFO_ACTIONS_VISIBLE:Z` 取反传入 `onLegacyOpinionsToggle`**！非常关键：方法体已把 `INGAME_CIV_INFO_ACTIONS_VISIBLE` 置为 `!showOpinions`，因此取反即原 `showOpinions`，100% 准确无寄存器覆盖隐患！）。
9. **`Dept314`（`dept314_alert_labels`）**：
   - 将 `alerts` 中的 `"\u53ef\u4efb\u547d\u987e\u95ee"`（`可任命顾问`）替换为 `"\u4efb\u547d\u987e\u95ee"`（`任命顾问`）；将 `"\u53ef\u6267\u884c\u51b3\u8bae"`（`可执行决议`）替换为 `"\u53ef\u9009\u51b3\u8bae"`（`可选决议`）。
10. **`apply_post_overlay` → `CountrySpirits$View`（`spirit_header_hint`）**：
    - 在 `drawHeader(SpriteBatch, int, int, int, SpiritLayout400s7$Layout)V` 中，将构造 `"民族精神  " + bonuses.size()` 到 `v3` 的代码段替换为：
      ```smali
      iget-object v0, p0, Lage/of/civilizations2/jakowski/lukasz/CountrySpirits$View;->bonuses:Ljava/util/List;
      invoke-interface {v0}, Ljava/util/List;->size()I
      move-result v0
      invoke-virtual {p5}, Lage/of/civilizations2/jakowski/lukasz/SpiritLayout400s7$Layout;->scrollable()Z
      move-result v1
      invoke-static {v0, v1}, Lage/of/civilizations2/jakowski/lukasz/CountryPanelChrome399s9;->spiritHeaderText(IZ)Ljava/lang/String;
      move-result-object v3
      ```

---

## 4. 验收标准与自动校检要求

1. **编译与符号链接**：`build_v399s9.py` 一次性构建成功；`tools/resolve.py` 对所有新增/挂钩类（含 `CountryPanelTabs399s9`、`MenuManager`、`Menu_InGame_CivInfo_Stats_DiploActions`、`Menu_InGame_CivInfo_Stats_Diplomacy$9`、`Menu_InGame_CivInfo_Stats_Decisions$13`、`Button_Diplomacy_Opinion`、`Dept314`）返回 `missing 0`。
2. **钩子精确命中**：所有新旧钩子在反编译的 `v399s9` smali 中精确命中（无遗漏、无重复注入）。
3. **零字段漂移 & 零合成 Lambda**：相对 `v399s8` 基线 0 字段变更；`CountryPanel*399s9` 与 `GameUiPolish399s9` 产生 0 个 `$$ExternalSyntheticLambda*`。
4. **独立审查（`codex_verify`）**：覆盖本国/他国切换、2/3 页签切换、关闭动画不复活、`Decisions` 隐藏后重显按钮可见性、`Opinions` 切国防脏数据、寄存器安全与空指针防护，无任何 `Blocker`/`Major` 缺陷。


---

## 5. 老代码冲突根治补丁规格（v399s9-plan-c-compat）

经全量字节码交叉审计确认以下 6 处老代码冲突，按下列契约根治（继续保持 0 已有类 `.field` 漂移、0 合成 Lambda）：

### 5.1 `src/v399s9-panel/CountryPanelTabs399s9.java` 新增与升级契约

1. **`public static boolean shouldAdaptiveShift(String simpleName)`**
   - 仅当 `"Menu_InGame_CivInfo".equals(simpleName) || "Menu_InGame_CivInfo_Stats".equals(simpleName)` 时返回 `true`，其余 5 个下半区菜单（`DiploActions`/`Diplomacy`/`Decisions`/`Actions`/`Opinions`）一律返回 `false`，禁止老代码 `AdaptiveUi.drawTop` 抢夺或二次下移。

2. **`public static void buildTabHover(MenuElement element, int slot)`**
   - 根据当前 `CFG.getActiveCivInfo()` 是否为本国，动态构造正确中文悬停提示并赋值给 `element.menuElementHover`（若 `slot` 超出当前页签数则置 `null`）：
     - 本国：`slot 0` → `"国情与外交"`，`slot 1` → `"国家管理"`
     - 他国：`slot 0` → `"国情与盟友"`，`slot 1` → `"外交行动"`，`slot 2` → `"关系评价"`
   - 使用与 `$1/$2` 相同的 `MenuElement_Hover_v2` / `MenuElement_Hover_v2_Element2` / `MenuElement_Hover_v2_Element_Type_Text` 构造，无 Lambda，带 `try/catch (Throwable ignored)`。

3. **`syncLowerPanel(MenuManager mm)` 增量优化**
   - **页签栏无变更短路**：若 `tabBar` 的 `posX/posY/width/height/visible` 已与目标一致，跳过重复 `setPosY/setHeight`；且在布局页签槽位时顺带刷新可见槽位的悬停提示或交由 `buildTabHover` 动态响应。
   - **防止隐藏态 `Diplomacy` 影响 `CountrySpirits.anchor()`**：若 `diplomacy != null && diplomacy != activeBody && diplomacy.getPosY() < bodyY`，同步设置 `diplomacy.setPosY(bodyY)`（不改变其隐藏态，保持 `actionClose()` 关闭），作为与 `CountrySpirits` 改读页签栏顶边的双保险。
   - **`placeBody(...)` 零回弹滚动保护**：
     - 计算目标 `targetH` 前，先检查当前是否已满足：`menu.getVisible() && menu.getPosX() == x && menu.getPosY() == bodyY && menu.getWidth() == width && menu.getHeight() == targetH`。若全部相等，直接返回（不触发 `setPosY`/`setHeight`，100% 保留玩家当前滚动进度！）。
     - 若确实需要移动或缩放：先记录 `int scrollOffset = menu.getMenuPosY() - menu.getPosY();`（通常 `<= 0`）；应用 `setPosX/setWidth/setPosY/setHeight/setVisible(true)` 后，计算最大可滚距离 `int maxScroll = Math.max(0, contentH - targetH);`，将 `scrollOffset` 钳位至 `[-maxScroll, 0]` 并调用 `menu.setMenuPosY(menu.getPosY() + clampedOffset)`，再调用 `menu.updateMenuElements_IsInView()`。

### 5.2 `scripts/v399s9_panel.py` 新增老代码隔离钩子

1. **`AdaptiveUi`（`apply` 阶段，`adaptive_ui_civinfo_isolation`）**：
   - 在 `AdaptiveUi.drawTop(...)` 中：
     - 将 `const-string v3, "Menu_InGame_CivInfo"` + `invoke-virtual {v2, v3}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z` 替换为 `invoke-static {v2}, CountryPanelTabs399s9;->shouldAdaptiveShift(Ljava/lang/String;)Z`（结果仍落入 `v3`，不改变后续分支与寄存器）。
     - 在循环结束处（`:cond_107` 内 `if-nez v1, :cond_10e` 之后的 `return-void` 之前）插入：
       ```smali
       sget-object v1, Lage/of/civilizations2/jakowski/lukasz/CFG;->menuManager:Lage/of/civilizations2/jakowski/lukasz/MenuManager;
       invoke-static {v1}, Lage/of/civilizations2/jakowski/lukasz/CountryPanelTabs399s9;->syncLowerPanel(Lage/of/civilizations2/jakowski/lukasz/MenuManager;)V
       ```
2. **`CountrySpirits`（`apply_post_overlay` 阶段，`spirits_anchor_tabbar`）**：
   - 在 `CountrySpirits.anchor(...)` 中将 `iget v6, v5, MenuManager;->INGAME_CIV_INFO_DIPLOMACY:I` 替换为 `iget v6, v5, MenuManager;->INGAME_CIV_INFO_DIPLO_ACTIONS:I`，使民族精神条底边始终贴合常驻页签栏顶边。
3. **`Menu_InGame_CivInfo_Stats_DiploActions$1` 与 `$2`（`apply` 阶段，`tab_hover_hook`）**：
   - 将两者的 `buildElementHover()V` 主体分别替换为调用 `CountryPanelTabs399s9.buildTabHover(p0, 0)`（`$1`）与 `CountryPanelTabs399s9.buildTabHover(p0, 1)`（`$2`）后 `return-void`。
4. **`Menu_InGame_CivInfo_Stats_DiploActions.draw`（`apply` 阶段，扩充 `tab_bar_hooks`）**：
   - 清理 `beginClip` 前旧的 `new_game_top_edge_line` + `CFG.drawRect_InfoBox_Left_Title` 绘制以及 `endClip` 后 `AoCGame.LEFT` 旧左边线绘制，仅保留滑出退场动画、`beginClip`、`drawTabBar`、`endClip`。
5. **`Menu_InGame_CivInfo_Stats_Decisions.draw`（`apply` 阶段，扩充 `decisions_layout`）**：
   - 清理 `endClip` 之后至 `AoCGame.LEFT` 之前的 3 段旧底边白/彩/黑阴影绘制（`COLOR_CREATE_NEW_GAME_BOX_PLAYERS` / `line_32_off1` / `0.5f` 黑线），保留 `setColor(WHITE)` 与 `AoCGame.LEFT` 边界，杜绝底边 2px 渗入小地图安全缝。
