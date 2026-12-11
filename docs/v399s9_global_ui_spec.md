# v399s9 全游戏 HOI4 视觉与排布统一重构规格书 (Global UI SPEC)

> 状态：**FROZEN**（用户已选定全游戏方案 B；执行端 `gpt-6.2-sol` 严格按本规格书与 `allowed_paths` 落地，严禁越权改动或增删既有类 `.field`）

## 0. 全局硬性约束

1. **零既有类 `.field` 漂移**：严禁在任何既有游戏 Smali 类中增删或改写 `.field`（确保相对 `v399s8` 100% 存档兼容）。
2. **零 Synthetic Lambda**：所有新增/修改的 `src/v399s9-panel/*.java` 类严禁使用 Java Lambda 或方法引用，回调仅使用命名静态内部类（`static final class ...`）。
3. **扁平 `$` 存根类名**：访问游戏既有内部类时必须使用 `$` 扁平名（如 `AdaptiveUi$Theme`、`AdaptiveUi$SpiritPanel`、`ProvinceResources279$ResourceButton`）。
4. **LibGDX / AoC2 坐标契约**：
   - `AdaptiveUi$Theme.rect` 与 `UiLayout.label` 使用屏幕 Y 向下坐标；
   - `Image.draw(batch, x, y, w, h)` 传 `y = screenY - img.getHeight()`；
   - 原始 `batch.draw(Texture, x, y, w, h)` 传 `y = -(screenY + h)`；
   - `SliderMenuTitle.draw(batch, ox, x, y, w, active)` 传内容顶边 `y`，内部绘制顶边 `top = y - getHeight()`；
   - `ScissorStack.pushGame(new Rectangle(x, CFG.GAME_HEIGHT - y - h, w, h))`；
   - `MenuElement.getIsInView()` 为 `final`，不可覆写；需通过 `updateMenuElements_IsInView()` 调用 `e.setIsInView(...)`。
5. **所有绘制方法必须保护 `SpriteBatch` 颜色状态**（`packedColor` try/finally 还原），并做 null/尺寸保护。
6. **严禁回退 Plan C 与前期 Plan B 的全部 83 处已验证挂钩与修复**。

---

## 1. 文件边界 (`allowed_paths`)

- **新增**：
  - `src/v399s9-panel/SpiritPanel399s9.java`
- **修改**：
  - `src/v399s9-panel/GameUiPolish399s9.java`
  - `scripts/v399s9_panel.py`
- **禁止触碰**：
  - 其余历史补丁脚本与前序已验证模块（`CountryPanelTabs399s9`、`PartyPanel399s9`、`IntelPanel399s9` 等保持不动）。

---

## 2. 模块一：全游戏 31 个缺失字形补全 (`GameUiPolish399s9.java`)

- 在 `GameUiPolish399s9.java` 中定义静态常量字符串：
  `public static final String EXTRA_FONT_GLYPHS = "审夜灯毫迟阅昼霜雪气射藩畅锚寻扫乘析汇璀璨唯软父赔瓶颈嵌↓▸";`
  由于构建期 `v399s9_panel.py` 已调用 `font(root, sources)`，其扫描所有 `SOURCES` 的字符串字面量并将 `0x2000..0x2BFF`、`0x3000..0x9FFF` 补进 `LanguageManager.smali`，因此上述 28 个缺失汉字与 `↓` (`U+2193`)、`▸` (`U+25B8`) 将自动完整注入字库。
- `GameUiPolish399s9.normalizeGlyphs(String text)` 保持零分配快路径，保留对 `›` / `‹` / `±` 的规范化。

---

## 3. 模块二：右下角「资源／回合」2×3 HOI4 金属网格 (`GameUiPolish399s9.java` + `ProvinceResources279`)

### 3.1 `GameUiPolish399s9.provinceResourcesBoxHeight(int menuHeight, int pad)`
- 返回 `Math.min(Math.max(1, menuHeight - pad * 2), Math.max(Touch399s6b.dp(46), CFG.TEXT_HEIGHT * 3 + pad * 3))`，为标题 + 2 行资源预留充足垂直空间且不溢出省份栏。

### 3.2 `GameUiPolish399s9.drawProvinceResourcesBar(SliderMenu menu, SpriteBatch batch, int ox, int oy, int provId)`
- 校验 `menu != null && batch != null && batch.isDrawing() && ProvinceResources279.known(provId)`；
- 调用 `ProvinceResources279.update(provId)`；
- 从 `menu` 尾部查找 `ProvinceResources279$ResourceButton` 按钮 `btn`，若为 null 直接返回；
- 计算屏幕区域 `x = menu.getPosX() + btn.getPosX() + ox`，`y = menu.getPosY() + btn.getPosY() + oy`，`w = btn.getWidth()`，`h = btn.getHeight()`；若 `w <= 8 || h <= 8` 返回；
- 保护 `batch.getPackedColor()`：
  1. 绘制 HOI4 深钢底板 + 暗黄铜边框 + 顶部 1px 亮黄铜高光线；
  2. 顶行标题区（高 `titleH = Math.max(CFG.TEXT_HEIGHT + 2, h * 30 / 100)`）：左对齐绘制 `"资源／回合"`（黄铜/米白色）；下方绘 1px 暗黄铜分隔线；
  3. 内容区（剩余高 `gridH = h - titleH - 2`）：排布 **2 行 × 3 列**（6 项资源 `i = 0..5`，行 `r = i / 3`，列 `c = i % 3`）：
     - 单元格宽 `cellW = (w - pad * 2) / 3`，高 `cellH = gridH / 2`；
     - 图标尺寸 `iconS = Math.max(8, Math.min(cellH - 4, cellW * 30 / 100))`，调用 `ResourceUi.draw(batch, i, cellX + 2, cellY + (cellH - iconS) / 2, iconS)`；
     - 数值文本 `Res322.provText(provId, i)`，通过 `drawBoundedText` 在图标右侧 `[cellX + iconS + 4 .. cellX + cellW - 2]` 居中/左对齐清晰绘制（有产量非 `"0"` 时使用亮金 `GOLD`，为 `"0"` 时使用柔和米白/浅灰，视觉层次清晰！）。

---

## 4. 模块三：顶部预警条避让世界紧张度圆表 (`GameUiPolish399s9.java` + `Alert352` + `Alert397x`)

- 新增 `public static int alertStripUsableWidth(SliderMenu menu)`：
  - 若 `menu == null` 返回 `0`；
  - `int tensionReserve = CFG.SPECTATOR_MODE ? 0 : (Math.max(0, Hoi4Hud.tensionWidth()) + Math.max(8, CFG.PADDING * 3));`
  - `int maxW = CFG.GAME_WIDTH - menu.getPosX() - tensionReserve;`
  - 返回 `Math.max(0, Math.min(menu.getWidth(), maxW))`。
- 挂钩点：
  - `Alert352.smali`（`sync` / `layout` 计算可用槽数处）：将 `invoke-virtual {p0}, SliderMenu;->getWidth()I` 替换为 `invoke-static {p0}, GameUiPolish399s9;->alertStripUsableWidth(SliderMenu)I`；
  - `Alert397x.place(SliderMenu, int, int, int)I`：同样将 `invoke-virtual {p0}, SliderMenu;->getWidth()I` 替换为 `alertStripUsableWidth(p0)`，确保预警排列与 `"更多 +N"` 折叠判定 100% 一致，永不撞击右上角 `0% 紧张度` 圆表。

---

## 5. 模块四：115 个 `OrderMenu` / `IndustryUi` 弹窗顶部安全避让 + `PolicyCards$Page` 精简返回行

### 5.1 `GameUiPolish399s9.clampModalBodyTop(int bodyTop, int headerHeight, int tabHeight, int bodyHeight, int footerHeight, int pad)`
- 若 `BattleDesk397p.building` 为 true，直接返回 `bodyTop`（不干扰底部战斗桌面）；
- `int safeTop = Math.max(pad, AdaptiveUi.bottom + Math.max(4, pad));`
- `int minBodyTop = safeTop + Math.max(0, headerHeight) + Math.max(0, tabHeight);`
- `int maxBodyTop = Math.max(minBodyTop, CFG.GAME_HEIGHT - Math.max(2, pad) - Math.max(0, bodyHeight) - Math.max(0, footerHeight));`
- 返回 `Math.max(minBodyTop, Math.min(bodyTop, maxBodyTop))`。
- 挂钩 `CampaignWindow$Bounds.<init>(IIIIIIII)V` 写入 `bodyTop` 前调用该方法。

### 5.2 `GameUiPolish399s9.compactBackRowHeight()`
- 返回 `Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 2, Touch399s6b.dp(28))`。
- 挂钩 `PolicyCards$Page.<init>(SliderMenu, Runnable)` 创建首个 `"返回"` `EventEditorUi$Row` 及其 `y` 步进处，使用紧凑高度（不改动 `EventEditorUi$Row` 实例与 `rows.get(0)` 结构，100% 兼容 `CampaignWindow.stripFirst`）。

---

## 6. 模块五：HOI4 双栏「民族精神图鉴」看板 (`SpiritPanel399s9.java`)

替换原版蓝边 `AdaptiveUi$SpiritPanel` 与二级跳转 `AdaptiveUi$SpiritDetail`。

### 6.1 入口与窗口生命周期
- `public final class SpiritPanel399s9 extends SliderMenu`
- 静态 `WeakHashMap<MenuManager, SpiritPanel399s9> PANELS` 缓存并复用每 `MenuManager` 实例（零重复注册泄漏，判空 `manager.getActiveMenu()`）。
- `public static void open(int civId, int initialIndex)`：
  - 校验 `CFG.game != null && CFG.menuManager != null`；通过 `SpiritMenu382.country(civId)` 获取 `Civilization civ`，若为空直接返回；
  - 收集该国全部有效民族精神（`bonus != null && bonus.BONUS_TYPE == CivBonus_Type.BONUS`）到列表；
  - 获取或创建缓存 `SpiritPanel399s9`，未在 `active` 中时调用 `manager.pbufAddPanel(manager.getViewID(), panel)`；
  - 调用 `panel.bind(civ, spirits, initialIndex)`，`selected` 钳位至 `[0, spirits.size() - 1]`（无精神时 `-1`）；
  - 置顶 `manager.setOrderOfMenu(index)` 并 `panel.setVisible(true)`；同时确保旧 `AdaptiveUi$SpiritPanel` / `SpiritDetail` 不遮挡。
- 覆写 `actionClose()` 与 `onBackPressed()` -> `setVisible(false)`。

### 6.2 布局与渲染规格
- **尺寸**：居中 HOI4 深钢蓝+黄铜边框双栏看板：
  - `modalW = Math.min(CFG.GAME_WIDTH - pad * 4, Math.max(Touch399s6b.dp(460), CFG.GAME_WIDTH * 68 / 100))`
  - `headerH = Math.max(CFG.TEXT_HEIGHT + CFG.PADDING * 3, Touch399s6b.dp(34))`
  - `modalH = Math.min(CFG.GAME_HEIGHT - headerH - pad * 4, Math.max(Touch399s6b.dp(240), CFG.GAME_HEIGHT * 72 / 100))`
  - `modalX = Math.max(pad, (CFG.GAME_WIDTH - modalW) / 2)`
  - `modalY = GameUiPolish399s9.clampModalBodyTop((CFG.GAME_HEIGHT - modalH + headerH) / 2, headerH, 0, modalH, 0, pad)`
- **顶栏 (`HeaderTitle extends SliderMenuTitle`)**：
  - 严格遵循 `top = y - getHeight()` 契约；
  - 绘制国旗（`civ.getFlag().draw(batch, fx, top + (h - fh)/2 - flag.getHeight(), fw, fh)`）+ `"{国名} · 民族精神图鉴"` + 右侧计数徽章 `"{N} 项生效"` / `"暂无"`。
- **左栏（可滚动民族精神卡片列表，占 `leftW = Math.max(Touch399s6b.dp(168), modalW * 42 / 100)`）**：
  - 若无精神：左栏显示居中柔和提示 `"当前国家暂无民族精神"`；
  - 每条精神为一个 `SpiritRow extends MenuElement`（高约 `Math.max(CFG.TEXT_HEIGHT * 2 + CFG.PADDING * 3, Touch399s6b.dp(44))`）：
    - 卡片背景：HOI4 深钢底 + 选中态亮金边 / 未选暗黄铜边；
    - 左侧方形徽章槽：优先绘 `SpiritMenu382.icon(bonus)`（遵循 `y - img.getHeight()`），无图则调用 `CountryPanelChrome399s9.drawSpiritSlotBg` + `CountryPanelChrome399s9.drawSpiritLetterTile`；
    - 右侧第一行：精神名称 `SpiritMenu382.caption(bonus)`（亮金/米白）；
    - 右侧第二行：剩余时长（`bonus.iTurnsLeft <= 0 || bonus.iTurnsLeft >= 9999` 显示 `"永久生效"`，否则显示 `"剩余 " + bonus.iTurnsLeft + " 回合"`）；
  - 使用 `ScissorStack.pushGame` 严格裁剪左栏滚动列表 + 右缘细滚动条；在 `updateMenuElements_IsInView()` 中更新每一行 `SpiritRow.setIsInView(row.isRowInClip())`，确保滚出裁切区的行既不绘制也不误触。
- **右栏（固定选中精神详情面板，不随左栏滚动）**：
  - 顶部详情头：大号图标 + 粗体金色精神名 + 持续时长标签；
  - 效果详情区：调用 `SpiritRules.detail(bonus)` 按 `\n` 拆分并自动换行绘制；语义配色：含 `+` 的增益行或首行标题高亮（正向绿/金，含 `-` 且为负面修正用暖珊瑚红，普通说明用米白/浅灰），并在剩余高度不足时优雅截断不溢出底部按钮区；
  - 右下角固定铜红色 **`"关闭"`** 按钮（`CloseBtn extends MenuElement`，`getPosY()` 实时补偿 `owner.getPosY() - owner.getMenuPosY()`，在 `updateMenuElements_IsInView()` 中恒 `setIsInView(true)`，在裁剪区外最顶层绘制！）。
- **挂钩 (`scripts/v399s9_panel.py`)**：
  - `MenuManager.showNationalSpirits(I)V` -> `SpiritPanel399s9.open(p1, 0); return-void;`
  - `MenuManager.showNationalSpiritDetail(I)V` -> `SpiritPanel399s9.open(AdaptiveUi$SpiritPanel.iCivID, p1); return-void;`
  - Post-overlay `CountrySpirits$View.actionElement(I)V`：将点中槽位索引 `p1` 直接传入 `SpiritPanel399s9.open(CFG.getActiveCivInfo(), p1)`，实现点哪条精神即直达该条详情！

---

## 7. 模块六：原版三大核心界面 HOI4 统一换装与防重叠 (`GameUiPolish399s9.java` + `scripts/v399s9_panel.py`)

### 7.1 `Menu_InGame_ProvinceInfo`（左下角省份信息条）
- 新增 `GameUiPolish399s9.drawProvinceBarChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy, int maxWidth)`：
  - 在 `maxWidth > 0` 时绘制 HOI4 深钢面板底板 + 顶部 2px 黄铜装饰边线 + 右/底暗黄铜细框（替代老 `bg_game_menu` 与浑浊蓝渐变），同时保留所有原有省份数值、旗帜与按钮元素 100% 不变。
- 挂钩 `Menu_InGame_ProvinceInfo.draw(...)` 中 `bg_game_menu.draw2(...)` 位置（在 `iMaxWidth > 0` 分支内）追加绘制 HOI4 底板。

### 7.2 `Menu_InGame_FlagAction`（玩家左上角国旗主抽屉）
- 新增 `GameUiPolish399s9.drawLegacyHeaderChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy, int headerHeight)`：
  - 替换 `Menu_InGame_FlagAction.draw(...)` 顶部的原版蓝色 `new_game_top_edge_title` 双半圆拼接条为 HOI4 深钢蓝 + 上下黄铜双线 + 左侧金饰条顶板（保留玩家国旗与所有滑块/按钮元素）。
- 在 `Menu_InGame_FlagAction.setPosY(I)V`（或新增/挂钩 `setPosY`）：若 `Menu_InGame_FlagAction` 伸入小地图区域，调用 `CountryPanelLive399s9.clampAboveMinimap(menu)` 确保不遮挡左下角小地图。

### 7.3 `Menu_InGame_WarDetails`（战争详情面板）
- 新增 `GameUiPolish399s9.drawLegacyPanelChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy)`：
  - 替换 `Menu_InGame_WarDetails.draw(...)` 原版蓝色 `new_game_top_edge` 外框为 HOI4 深钢蓝 + 黄铜边框 + 顶部金线底板。

---

## 8. 验收标准

1. **静态/字节码全检 (`build_and_verify_v399s9.py`)**：
   - `tools/resolve.py` 全量解析 `missing 0`；
   - `LanguageManager.smali` 覆盖全部 28 个历史缺失汉字 + `↓` + `▸`；
   - 所有既有 83 处 + 本次新增 Smali 挂钩全部精确命中；
   - `v399s9` 合成 Lambda 为 `0`；
   - 相对 `v399s8` 既有类 `.field` 漂移为 `0`。
2. **独立代码审查 (`gpt-6.2-sol` `codex_verify`)**：
   - Pass A：`SpiritPanel399s9.java` 坐标/裁切/缓存复用/空指针/色态还原；
   - Pass B：`GameUiPolish399s9.java` 新增方法与 `scripts/v399s9_panel.py` 全部新挂钩及寄存器安全；
   - 两轮均须达到 **PASS**（零 Blocker / 零 Major）。
3. **自动打包与推送**：
   - 更新打包与推送脚本，推送至 `xanon439-boop/8-2` 的 `codex/v399s9-panel-redesign` 分支，并核验远端 `SHA256SUMS.txt` 完全一致。
