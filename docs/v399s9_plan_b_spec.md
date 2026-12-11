# v399s9 Plan B — 全游戏看板与弹窗重构规格书 (SPEC)

> 状态：**FROZEN**（用户已选定方案 B，执行端 `gpt-6.2-sol` 严格按本规格书与 `allowed_paths` 落地，严禁越权改动或擅自增删现有类 `.field`）

## 0. 全局硬性约束

1. **零现有类 `.field` 漂移**：严禁在任何游戏既有 Smali 类中增删或改写 `.field`（确保与 `v399s8` 存档 100% 兼容）。
2. **零 Synthetic Lambda**：所有新增/修改的 `src/v399s9-panel/*.java` 类严禁使用 Java Lambda 或方法引用，回调必须使用命名静态内部类（`static final class ...`），避免额外生成 `$$ExternalSyntheticLambda*` 类。
3. **不回退 Plan C 已解决的老代码冲突**：
   - `AdaptiveUi.drawTop` 仅偏移 `Menu_InGame_CivInfo` 与 `Menu_InGame_CivInfo_Stats`；
   - `CountrySpirits.anchor` 锚定 `INGAME_CIV_INFO_DIPLO_ACTIONS` 顶边；
   - `SliderMenu.setMenuPosYNow399s9` 保持原样用于保滚动定位；
   - `MenuManager.setVisible_InGame_CivInfo_Stats_Opinions` 钩子保持在 `rebuildInGame_Civ_Info_Opinions()` 之前。
4. **所有渲染方法必须保护 `SpriteBatch` 颜色状态**（`packedColor` 或 `r/g/b/a` try-finally 还原）并做空指针/尺寸防越界保护（`w <= 0 || h <= 0` 或 `!batch.isDrawing()` 直接返回）。
5. **字体/符号安全**：禁止在新增可见文本中使用缺失字形 `›` (`\u203a`)、`‹` (`\u2039`)、`±` (`\u00b1`)，统一使用 `>`、`<`、`误差` / `+-`。

---

## 1. 文件边界 (`allowed_paths`)

- **修改**：
  - `src/v399s9-panel/CountryPanelChrome399s9.java`
  - `src/v399s9-panel/CountryPanelLive399s9.java`
  - `src/v399s9-panel/CountryPanelTabs399s9.java`
  - `src/v399s9-panel/GameUiPolish399s9.java`
  - `scripts/v399s9_panel.py`
- **新增**：
  - `src/v399s9-panel/PartyPanel399s9.java`
  - `src/v399s9-panel/IntelPanel399s9.java`
- **禁止触碰**：
  - 除 `scripts/v399s9_panel.py` 外的其他历史补丁脚本（`scripts/v399s7_*.py`、`scripts/v399s8_*.py` 等）
  - 任何发布包与本地构建工具脚本（由主代理在验收后打包）

---

## 2. 模块一：彻底消除民族精神压缩 + 顶部/空精神/外交按钮细节修复

### 2.1 政党政治卡高度恒定（消除有民族精神时被压缩）

- **问题根因**：`Menu_InGame_CivInfo_Stats` 在游戏启动（0 民族精神）时确定总高度为 `politicsHeight + emptyStripHeight`。当选中拥有 1+ 民族精神的国家时，`CountrySpirits.stripHeight()` 增加约 63px，而 `stats.getHeight()` 未同步更新，导致 `drawPoliticsCard` 计算 `polH = menu.getHeight() - CountrySpirits.stripHeight()` 骤缩。
- **接口与行为 (`CountryPanelLive399s9.java`)**：
  - 新增静态字段 `private static int basePoliticsHeight = -1;`
  - 在 `politicsHeight(int originalHeight)` 中缓存返回值到 `basePoliticsHeight` 后返回。
  - 新增方法 `public static int fixedPoliticsHeight()`：
    - 若 `basePoliticsHeight > 0` 返回 `basePoliticsHeight`；
    - 否则返回 `politicsHeight(Math.max(CFG.TEXT_HEIGHT * 5 + CFG.PADDING * 8, Touch399s6b.dp(140)))`。
- **动态调整 `stats` 高度 (`CountryPanelTabs399s9.java`)**：
  - 在 `syncLowerPanel(MenuManager mm)` 中、计算 `tabY` 之前执行：
    1. 计算 `int stripH = Math.max(0, CountrySpirits.stripHeight());`
    2. 计算 `int wantPolH = CountryPanelLive399s9.fixedPoliticsHeight();`
    3. 计算小地图上方给下方标签栏 + 内容区的最小保底高度：
       `int minTabH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 2, Touch399s6b.dp(24));`
       `int minBodyH = Math.max(CFG.TEXT_HEIGHT * 3 + CFG.PADDING * 5, Touch399s6b.dp(68));`
       `int minLowerReserve = minTabH + minBodyH + 8;`
    4. 计算安全上限：
       `int maxStatsH = Math.max(stripH + Touch399s6b.dp(92), limit - stats.getPosY() - minLowerReserve);`
       `int wantStatsH = Math.min(maxStatsH, wantPolH + stripH);`
       `if (wantStatsH > 0 && stats.getHeight() != wantStatsH) { stats.setHeight(wantStatsH); stats.updateMenuElements_IsInView(); }`
    5. 确保 `stats` 紧贴 `civInfo` 下缘（不产生错位或重叠）：若 `stats.getPosY() != civInfo.getPosY() + civInfo.getHeight()`，不覆写 `AdaptiveUi` 缓存，仅让二者同偏移即可（见 2.3）。
  - **效果验收**：0 精神国家（厄瓜多尔）与 2~5 精神国家（委内瑞拉/俄/德/哥斯达黎加）的政治卡高度完全一致，头像、政党名、饼图、稳定度/战争支持条、国策槽均不发生任何垂直挤压。

### 2.2 0 民族精神紧凑单行显示

- **`CountryPanelChrome399s9.java`**：
  - `spiritHeaderText(int count, boolean scrollable)`：
    - `count <= 0` 时返回 `"民族精神 · 暂无"`；
    - `scrollable` 为 true 时返回 `"民族精神 " + count + " · 点击展开 >"`；
    - 否则返回 `"民族精神 " + count`。
- **`scripts/v399s9_panel.py` (post-overlay)**：
  - `SpiritLayout400s7.box(II)I`：当 `p1 <= 0`（0 民族精神）时，返回 `header() + gap()`（不再额外叠加 `CFG.TEXT_HEIGHT` 形成难看的双行空白框）。
  - `CountrySpirits$View.draw(...)`：在 `modern == true` 分支内，当 `bonuses.isEmpty()` 时跳过绘制第二行 `"暂无"`（避免与标题 `"民族精神 · 暂无"` 重复）。

### 2.3 顶部警告栏与国家面板 3–4px 呼吸留白

- **`CountryPanelTabs399s9.java`**：
  - 新增 `public static int civInfoTopGap()` 返回 `Math.max(3, Touch399s6b.dp(3))`。
  - 新增 `public static int adaptiveTargetY(int baseY, int shift, String simpleName)`：
    - 若 `shouldAdaptiveShift(simpleName)` 为 true，返回 `baseY + shift + civInfoTopGap()`；
    - 否则返回 `baseY + shift`。
- **`scripts/v399s9_panel.py` (`AdaptiveUi.drawTop`)**：
  - 在 `AdaptiveUi.drawTop` 计算 `add-int/2addr v2, v10` 处改为调用 `CountryPanelTabs399s9.adaptiveTargetY(baseY, shift, simpleName)`，使 `Menu_InGame_CivInfo` 与 `Menu_InGame_CivInfo_Stats` 同步下移 3–4px，与上方警告栏留出清晰呼吸间距，且二者依然严丝合缝贴合。

### 2.4 顶部 HUD「外交」「地图模式」字号修复 + 「外交面板」按钮紧凑化

- **问题根因**：`Menu_InGame$5`（「外交」）和 `Menu_InGame$6`（「地图模式」）的 `getWidth()` 仅按 `textWidth * 0.6 + 2*PADDING + top_left2.width` 分配宽度，随后 `Fix359.topScale(Text)` 扣除 `top_left2.width + 3*PADDING` 导致可用宽被挤爆、缩放到 `0.45f` 极小字号且向右偏斜。
- **`GameUiPolish399s9.java`**：
  - 新增 `public static int topHudButtonWidth(Text btn, int extraPaddingCount)`：
    - 读取 `btn.getText()` 与 `Images.top_left2` 宽度，计算 `Math.max(Touch399s6b.dp(46), Math.round(CFG.frontTextWidth(text) * 0.78f) + CFG.PADDING * (2 + extraPaddingCount)) + topLeftW`，保证两字「外交」也有宽裕点击面与清晰字号。
  - 新增 `public static void drawTopHudButton(Text btn, SpriteBatch batch, int ox, int oy, boolean active)`：
    - 在按钮有效文本区 `[posX + topLeftW + ox .. posX + width + ox]` 内水平垂直居中绘制，字号稳定在 `0.74f..0.80f`（必要时自适应防溢出），颜色沿用 `btn.getColor(active)` 并带阴影（`UiLayout.label`），且自动还原 `SpriteBatch` 颜色。
- **`scripts/v399s9_panel.py`**：
  - Hook `Menu_InGame$5.getWidth()` & `draw(...)`、`Menu_InGame$6.getWidth()` & `draw(...)` 调用 `GameUiPolish399s9.topHudButtonWidth` / `drawTopHudButton`。
- **`CountryPanelLive399s9.fitDiplomacyHeight(...)`**：
  - 将 `diploBtn`（「外交面板」`CampaignWindow$PageButton`）高度收紧至 `Math.min(diploBtn.getHeight(), Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(32)))`，保持与上方情报卡协调紧凑。

---

## 3. 模块二：全游戏缺失字形统一规范化 (`›`/`‹`/`±`)

### 3.1 `GameUiPolish399s9.normalizeGlyphs(String text)`

- 零分配快路径：若 `text == null || text.isEmpty()`，或扫描未发现 `'\u203a'`、`'\u2039'`、`'\u00b1'`，直接返回原引用 `text`。
- 替换规则（仅在命中时构建新字符串）：
  1. `"估算 \u00b1"` -> `"误差"`
  2. `"估算\u00b1"` -> `"误差"`
  3. `"\u00b1"` -> `"+-"`
  4. `"\u203a"` -> `">"`
  5. `"\u2039"` -> `"<"`
- `GameUiPolish399s9.drawBoundedText(...)` 入口同步调用 `text = normalizeGlyphs(text)`。

### 3.2 全局入口挂钩 (`scripts/v399s9_panel.py`)

确保宽度测量、截断、绘制与行文本四处 100% 同步：
1. `CFG.frontTextWidth(Ljava/lang/String;)I` 入口插入 `p0 = GameUiPolish399s9.normalizeGlyphs(p0)`；
2. `UiLayout.fit(Ljava/lang/String;IF)Ljava/lang/String;` 入口插入 `p0 = GameUiPolish399s9.normalizeGlyphs(p0)`；
3. `UiLayout.label(SpriteBatch, String, int, int, Color, float)V` 入口插入 `p1 = GameUiPolish399s9.normalizeGlyphs(p1)`；
4. `ResourceUi.display(Ljava/lang/String;)Ljava/lang/String;` 返回前经过 `GameUiPolish399s9.normalizeGlyphs(p0)`。

---

## 4. 模块三：HOI4 双栏政党与内阁看板 (`PartyPanel399s9.java`)

替换 `PartyChart.details(Game, int)` 原先弹出的菜单式 `OrderMenu`。

### 4.1 入口与窗口生命周期

- **挂钩**：`PartyChart.details(Game, int)` 整个方法体替换为 `PartyPanel399s9.open(p0, p1); return-void;`。
- **窗口注册**：`public final class PartyPanel399s9 extends SliderMenu`
  - 静态 `WeakHashMap<MenuManager, PartyPanel399s9> PANELS` 缓存每个 `MenuManager` 实例（与 `FocusTrees$Panel` 一致）。
  - `public static void open(Game game, int civId)`：
    - 校验 `game != null`, `CFG.menuManager != null`, `PartyPolitics.state(civId) != null`, `game.getCiv(civId) != null`；
    - 获取或新建 `PartyPanel399s9` 并 `manager.pbufAddPanel(manager.getViewID(), panel)`；
    - 调用 `panel.bind(game, civId)`，将 `selectedIndex` 初始化为当前执政党 `PartyPolitics.incumbent(state)`；
    - 设为可见并调用 `manager.setOrderOfMenu(index)` 置顶。
- **关闭与返回键**：
  - 覆写 `protected void actionClose()` 与 `public void onBackPressed()`：均设置 `setVisible(false)`。

### 4.2 视觉布局与交互规格

- **弹窗尺寸（居中自适应，兼容窄/矮手机屏）**：
  - `pad = Math.max(6, CFG.PADDING + 2)`
  - `modalW = Math.min(CFG.GAME_WIDTH - pad * 4, Math.max(Touch399s6b.dp(460), CFG.GAME_WIDTH * 68 / 100))`
  - `headerH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(34))`
  - `modalH = Math.min(CFG.GAME_HEIGHT - headerH - pad * 4, Math.max(Touch399s6b.dp(240), CFG.GAME_HEIGHT * 72 / 100))`
  - `modalX = Math.max(pad, (CFG.GAME_WIDTH - modalW) / 2)`
  - `modalY = Math.max(headerH + pad, (CFG.GAME_HEIGHT - modalH + headerH) / 2)`
  - 使用 `HeaderTitle extends SliderMenuTitle` 作为顶栏（高度 `headerH`），`initMenu(title, modalX, modalY, modalW, modalH, elements, true, true)`（注意 `bCloseable=true` 仅在标题栏自带关闭逻辑；为了给玩家清晰可见的关闭按钮，额外放置一个**固定不随滚动位移的右上角铜红色 `× 关闭` 按钮**或放在标题/顶区，确保一键可点且不被滚动带偏！）。
- **顶栏内容 (`HeaderTitle.draw`)**：
  - HOI4 深钢蓝底 + 黄铜上下边线 + 左侧金饰竖条；
  - 绘制国家国旗（`civ.getFlag()`）+ `"{国名} · 政党与内阁"` + 徽章（本国：`本国内政`；他国：`情报估计`）；
  - 右侧留出铜红色关闭提示区域（与固定 `CloseBtn` 对齐，或 `HeaderTitle` 自绘关闭徽标而由 `SliderMenu` 原生关闭区处理；**推荐采用固定 `FixedButton` 放在内容区右上角或标题下方固定栏，命中 100% 精准**；同时覆写 `actionClose()` 兼容标题栏原生关闭按钮！）。
- **左栏（固定摘要区，占 `leftW = Math.max(Touch399s6b.dp(150), modalW * 38 / 100)`，不随右栏滚动）**：
  1. **大号政党饼图**：`pieD = Math.min(leftW - pad * 2, Math.max(Touch399s6b.dp(72), modalH * 34 / 100))`，使用 `PartyChart.displayShares(civId, state)` + `PartyChart.texture(batch, state, displayShares)` 渲染，外加细黄铜环/底座衬托。
  2. **执政党卡片**：执政党色块（`PartyModels399s6.colors(state, incumbent)`，安全兜底）+ 执政党名 + 派系名（`PartyChart.familyName`）。
  3. **选举与稳定摘要**：
     - 选举进度/状态：`PartyElections.standing(state)`（本国）+ `PartyElections.schedule(game, civId, state)`；
     - 稳定摘要（本国）：`PartyGovernment.stabilitySummary(civ, state)` 自动分行截断不溢出。
  4. **当前选中政党详情卡 + 操作按钮**：
     - 显示当前选中政党的领袖名（`state.leader(selectedIndex)`）与近期变动/趋势摘要（本国调用 `PartyDrift.details` 与 `PartyHistory.detail`，自动 2~3 行换行显示；他国显示 `"他国政党支持度为估计值"`）。
     - 若为**本国**（`civId == FrontRoster.country()`），左栏底部放置固定亮铜金色按钮 **`"打开该党决议 >"`**（使用 `FixedActionButton`，`getPosY()` 实时补偿 `owner.getPosY() - owner.getMenuPosY()`，不随右栏滚动！），点击后关闭本看板并直接调用 `PartyDecisions.openParty(partyId)`！
     - 左栏底部右侧（或顶部右上角）放置固定铜红色 **`"关闭"`** 按钮（同样使用 `FixedActionButton`），确保任意机型均可清晰点击关闭。
- **右栏（可滚动政党卡片列表，占剩余宽 `rightW = modalW - leftW - pad * 3`）**：
  - 使用 `SliderMenu` 原生垂直滚动与 `MenuElement` 列表，绘制时使用 `ScissorStack.pushGame(rightClipRect)` 严格裁剪右栏列表，避免滚动内容溢出到左栏或面板外。
  - 每个政党一行 `PartyRow extends MenuElement`（高度约 `Math.max(CFG.TEXT_HEIGHT * 2 + CFG.PADDING * 4, Touch399s6b.dp(46))`）：
    - 卡片背景：HOI4 深钢灰底 + 选中态金色高亮边框 + 左侧 4px **政党代表色条**（来自 `PartyModels399s6.colors(state, partyIdx)`）；
    - 第一行左：政党名 + 派系名（如 `民主行动党 · 社会民主主义`）；
    - 第一行右：大号粗体支持率百分比（如 `32%`）+ 状态徽标（`执政` 金徽 / `领先` 绿徽 / `取缔` 红徽，取自 `PartyPolitics.incumbent/winner/banned`）；
    - 中间：**可视化进度条**（暗底槽 + 政党色填充条，长度按 `share / 100f` 绘制）；
    - 第二行左：领袖名（若有）+ 近期变化标签（本国：`PartyHistory.badge` / `PartyHistory.lastReason`）；
    - 点击某行：切换 `selectedIndex = partyIdx`（即时刷新左栏选中政党详情与决议目标）；若为本国且**再次点击已选中行**，也可直接触发 `PartyDecisions.openParty(partyId)`（或者通过左栏大按钮触发，单击选中 + 左栏大按钮最直觉、防误触！）。
- **防误触边界检查**：
  - `PartyRow.getIsInView()` 严格检查该行在屏幕中的 Y 范围是否与右栏可视区域相交，确保滚动到可视区外的行既不绘制也不拦截点击。
  - 仅在 `PartyRow` 上响应滚动列表点击，`FixedActionButton` 始终保持在固定屏幕坐标并在裁剪框外绘制于最顶层。

---

## 5. 模块四：HOI4 国力情报评估看板 (`IntelPanel399s9.java`) + 全游戏通用弹窗统一风格

### 5.1 替换 `DiplomaticIntel.details(SliderMenu)` 为 `IntelPanel399s9`

- **挂钩**：`DiplomaticIntel.details(SliderMenu)` 整个方法体替换为 `IntelPanel399s9.open(p0); return-void;`。
- **访问权限暴露 (`scripts/v399s9_panel.py`)**：
  - 对 `DiplomaticIntel` 执行 `public_in_package` 暴露：`sourceVisible`、`viewer`、`snapshot`、`exact`、`observedTurn`、`metric`。
  - 注：若 `LABELS` / `domesticStale` / `dirtyGame` / `changed` 为 private 字段，则在 `IntelPanel399s9` 中直接使用常量标签 `{"可用人力", "民工和军工", "现役陆军人数", "可用船坞"}`（与 `DiplomaticIntel.LABELS` 完全一致），并仅通过包可见静态方法读取情报数据，**严禁改写 `DiplomaticIntel` 的 `.field` 修饰符**（保持 0 `.field` 漂移！）。
- **`IntelPanel399s9 extends SliderMenu` 布局**：
  - 居中 HOI4 金属看板，宽度约 `Math.min(CFG.GAME_WIDTH - pad*4, Math.max(Touch399s6b.dp(360), CFG.GAME_WIDTH * 52 / 100))`，高度自适应内容。
  - **顶栏**：国旗 + `"{国名} · 国力情报评估"` + 状态标签（本国：`实际数据` 绿色；他国：`估算误差 +-20% · 第 X 回合` 琥珀色；无情报：`暂无可靠情报` 灰色）。
  - **2x2 KPI 情报卡片网格**：
    - 4 张高对比度深钢+黄铜边框卡片，每张卡上方为小号黄铜标签，下方为大号亮白/金色数值（调用 `DiplomaticIntel.metric(val, exact, viewer, target, turn, i, false)`，他国且 `val >= 0` 时前缀 `"约 "`）。
  - **底部情报说明条**：简洁说明（如 `"工厂按控制地原有厂数统计，含闲置与受损工厂"`，若旧情报提示 `"· 旧情报"`）。
  - **底部关闭按钮**：清晰的 HOI4 铜红/黄铜 `"关闭"` 按钮（同时支持 `onBackPressed()` 与 `actionClose()`）。

### 5.2 全游戏通用弹窗统一 HOI4 视觉风格 (`GameUiPolish399s9.java` + `scripts/v399s9_panel.py`)

覆盖全游戏 50+ 个复用 `CampaignWindow$Header`、`CampaignWindow$PageButton`、`AdaptiveUi$Theme.card`（`EventEditorUi$Row`）的弹窗（包括 `OrderMenu`、`Advisors$Panel`、`NavalUi$Panel`、`WorldTension$Panel`、`IndustryUi$Panel`、内阁决议、陆海军编制等）：

1. **`GameUiPolish399s9.drawModalHeader(SliderMenuTitle header, SpriteBatch batch, int ox, int x, int y, int w, boolean active)`**（Hook `CampaignWindow$Header.draw`）：
   - 绘制 HOI4 深钢底板 + 上下黄铜细边 + 左侧 4px 亮金饰条；
   - 使用 `normalizeGlyphs(header.getText())` 清晰绘制标题文字，预留右侧留白不与标题栏关闭按钮重叠。
2. **`GameUiPolish399s9.drawModalRowBG(MenuElement btn, SpriteBatch batch, int ox, int oy, boolean active)`**（Hook `AdaptiveUi$Theme.card`）：
   - 若 `btn` 不可点击（`!btn.getClickable()`）：暗灰红边框 + 低饱和度禁用底 + 左侧暗红提示条；
   - 若 `btn` 文本为 `"返回"` 或 `"关闭"`（去空格后匹配）：铜红/暗铜底 + 黄铜边 + 左侧铜红竖条，在列表中一眼区分返回/关闭按钮；
   - 普通行：深钢蓝卡片底 + 暗黄铜边（hover/active 时亮金边 + 亮钢底）+ 左侧 3px 黄铜/金色竖条；
   - 保留 `EventEditorUi$Row.drawButtonBG` 后续所有图标叠加（`Hi341`、`AdmiralCatalog`、`ArmySlotPortraits`、`ResourceUi`、`UnitBadges`、`BattleDesk397p`），零破坏！
3. **`GameUiPolish399s9.drawPageButtonBG(MenuElement btn, SpriteBatch batch, int ox, int oy, boolean active, boolean selected, boolean caution)`**（Hook `CampaignWindow$PageButton.drawButtonBG`）：
   - 统一「外交面板」与所有 `CampaignWindow` 页签/操作按钮为 HOI4 金属质感：
     - `caution == true`：深铜红底 + 警示红边；
     - `selected == true`：亮钢蓝底 + 亮金边 + 顶部 2px 金色高光线；
     - 默认态：深钢灰底 + 黄铜边 + 左侧 3px 黄铜饰条（hover 时高亮金边）；
   - 使 `国情与盟友` 标签下的「外交面板」按钮与整套 HOI4 国家面板融为一体！

---

## 6. Smali 挂钩清单 (`scripts/v399s9_panel.py`)

### 6.1 `SOURCES` 列表新增
- `"PartyPanel399s9.java"`
- `"IntelPanel399s9.java"`

### 6.2 `apply(tree, sources)` 新增/更新挂钩
1. `AdaptiveUi.drawTop`: 使用 `CountryPanelTabs399s9.adaptiveTargetY` 保持 `Menu_InGame_CivInfo` & `Menu_InGame_CivInfo_Stats` 3–4px 顶部留白。
2. `CFG.frontTextWidth(String)I`: 入口规范化 `p0 = GameUiPolish399s9.normalizeGlyphs(p0)`。
3. `UiLayout.fit(String, int, float)String`: 入口规范化 `p0 = GameUiPolish399s9.normalizeGlyphs(p0)`。
4. `UiLayout.label(SpriteBatch, String, int, int, Color, float)V`: 入口规范化 `p1 = GameUiPolish399s9.normalizeGlyphs(p1)`。
5. `ResourceUi.display(String)String`: 返回前规范化 `GameUiPolish399s9.normalizeGlyphs`。
6. `Menu_InGame$5` & `Menu_InGame$6`: `getWidth()` 与 `draw(...)` 接入 `GameUiPolish399s9.topHudButtonWidth` / `drawTopHudButton`。
7. `PartyChart`:
   - `details(Game, int)V` -> `PartyPanel399s9.open(p0, p1); return-void;`
   - 确保 `PartyChart.displayShares`, `texture`, `familyName` 均为 package-visible。
8. `PartyPolitics`, `PartyElections`, `PartyGovernment`, `PartyHistory`, `PartyDrift`, `PartyDecisions`, `PartyModels399s6`：所有需调用的方法本身已是 package-private (`static`)，验证无需改 `.field`；若有 `private` 方法则仅做 `public_in_package`（实测均已是 package-private）。
9. `DiplomaticIntel`:
   - `public_in_package` 暴露 `sourceVisible`, `viewer`, `snapshot`, `exact`, `observedTurn`, `metric`。
   - `details(SliderMenu)V` -> `IntelPanel399s9.open(p0); return-void;`
10. `CampaignWindow$Header.draw(...)V` -> `GameUiPolish399s9.drawModalHeader(...)`
11. `CampaignWindow$PageButton.drawButtonBG(...)V` -> `GameUiPolish399s9.drawPageButtonBG(...)`
12. `AdaptiveUi$Theme.card(...)V` -> `GameUiPolish399s9.drawModalRowBG(...)`

### 6.3 `apply_post_overlay(smali)` 新增挂钩
1. `SpiritLayout400s7.box(II)I`：`count <= 0` 分支改为紧凑单行 `header() + gap()`。
2. `CountrySpirits$View.draw(...)V`：`modern == true` 且 `bonuses.isEmpty()` 时跳过重复绘制第二行 `"暂无"`。

---

## 7. 验收标准

1. **静态/字节码全检 (`build_and_verify_v399s9.py`)**：
   - `tools/resolve.py` 全量解析 `missing 0`；
   - 所有 Plan C + Plan B 挂钩全部精确命中；
   - 新增/修改类零 `$$ExternalSyntheticLambda`；
   - 与 `v399s8` 相比，**所有既有类 `.field` 零漂移**。
2. **独立代码审查 (`gpt-6.2-sol` `codex_verify`)**：
   - 核验无老代码冲突（`AdaptiveUi`、`CampaignWindow`、`OrderMenu`、`PartyChart`/`PartyDecisions`、`DiplomaticIntel`、`MenuManager` 返回键与层级）；
   - 核验窄/矮屏幕几何安全、空指针防护、滚动与触控命中一致性、Dalvik 寄存器与 `SpriteBatch` 状态安全；
   - 零 Blocker / Major 问题。
3. **自动打包与推送**：
   - 生成新版 `release/v399s9/AoC2_v399s9_DEX补丁.zip`、分卷、校验和与清单，推送至 `xanon439-boop/8-2` 的 `codex/v399s9-panel-redesign` 分支并核验远端校验码一致。
