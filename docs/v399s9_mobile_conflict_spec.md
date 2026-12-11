# v399s9 Phase 1 — Full-DEX Mobile Touch & Zero-Conflict Hardening Spec

Status: **FROZEN (Autonomous Production Run — HOI4 Mobile-First)**

## 0. Hard Invariants (Mandatory Across All Files)

1. **Zero `.field` drift** on ALL existing game classes compared to `v399s8` (100% save compatibility).
2. **Zero synthetic lambdas / method references** in all `*399s9*` classes and patched files.
3. **Flat `$` nested-class names** (`AdaptiveUi$Theme`, `AdaptiveUi$SpiritPanel`, `PartyPolitics$State`, etc.) matching `api.jar`.
4. **Never override `final MenuElement.getIsInView()`**; update via `setIsInView(...)` in `updateMenuElements_IsInView()`.
5. **`SpriteBatch` packed-color restoration**: save `float saved = batch.getPackedColor();` and restore via `batch.setPackedColor(saved);` inside `finally` on every custom draw path.
6. **Whole-DEX bytecode resolution**: `tools/resolve.py` across ALL 8,235 classes in `age.of.civilizations2.jakowski.lukasz` must report `missing 0`.
7. **Zero missing font glyphs** across all 8,235 classes in `LanguageManager.smali`.
8. **Touch target floor**: interactive modal & desk controls must be `>= Touch399s6b.dp(36)` where geometry permits (never clipped off-screen).

---

## 1. Allowed File Scope (Mutually Exclusive Batches)

- **Batch A (New Overlay Coordinator + v399s9 Panels)**:
  - `src/v399s9-panel/ModalGuard399s9.java` (NEW)
  - `src/v399s9-panel/PartyPanel399s9.java`
  - `src/v399s9-panel/IntelPanel399s9.java`
  - `src/v399s9-panel/SpiritPanel399s9.java`
- **Batch B (Country Panel Tabs / Live Layout)**:
  - `src/v399s9-panel/CountryPanelTabs399s9.java`
  - `src/v399s9-panel/CountryPanelLive399s9.java`
- **Batch C (400-Series Desks, Touch Layer & Editor Bar)**:
  - `src/v399s6b/touch/Touch399s6b.java`
  - `src/v399s6b-dip/Dip400.java`
  - `src/v399s6j-perf/DipDesk400.java`
  - `src/v399s6j-perf/DipView400.java`
  - `src/v399s6j-perf/LawDesk400.java`
  - `src/v399s6j-perf/LawView400.java`
  - `src/v399s6j-perf/ArmyDesk400.java`
  - `src/v399s6c-army/ArmyView400.java`
  - `src/v399s6j-perf/Board400.java`
  - `src/v399s3-trade/TradeDeskLayout400.java`
  - `src/v399s6j-perf/AssignBar400.java`
- **Batch D (National Spirits Strip Lifecycle + Smali Wiring)**:
  - `src/v399s7-spirit/CountrySpirits.java`
  - `src/v399s7-spirit/SpiritIcons400s7.java`
  - `src/v399s7-spirit/SpiritTile400s7.java`
  - `scripts/v399s9_panel.py`

Forbidden: Modifying any `.field` declarations of existing classes; touching `scripts/build388.py`, `release/v399s6a/classes.dex`, or any unrelated game logic.

---

## 2. Detailed Functional Specifications

### 2.1 `ModalGuard399s9.java` — Unified Overlay Lifecycle, Back Key & Outside-Tap Guard
Package `age.of.civilizations2.jakowski.lukasz`, `public final class ModalGuard399s9` (no lambdas):

- **State**:
  - `private static MenuManager activeOwner;`
  - `private static int activeViewId = -1;`
  - `private static SliderMenu activePanel;`
  - `private static int activeHeaderHeight;`
  - `private static int outsidePointer = -1;`
  - `private static int downX, downY;`
  - `private static boolean outsideMoved;`
- **Lifecycle API**:
  - `public static void activate(MenuManager mm, SliderMenu panel, int headerHeight)`:
    - If `activePanel != null && activePanel != panel`, hide `activePanel` (`activePanel.setVisible(false)`).
    - Also close `OrderMenu.active` if open (`OrderMenu.close()` if visible, guarded safely in `try/catch`).
    - Set `activeOwner = mm`, `activeViewId = (mm != null ? mm.getViewID() : -1)`, `activePanel = panel`, `activeHeaderHeight = Math.max(0, headerHeight)`.
    - Reset `outsidePointer = -1; outsideMoved = false;`.
  - `public static void deactivate(SliderMenu panel)`:
    - If `panel != null && panel == activePanel`, clear `activePanel = null; activeOwner = null; activeViewId = -1; outsidePointer = -1; outsideMoved = false;`.
  - `public static void closeAll()`:
    - If `activePanel != null`: `SliderMenu p = activePanel; activePanel = null; activeOwner = null; activeViewId = -1; outsidePointer = -1; outsideMoved = false; p.setVisible(false);`.
    - Also defensively hide `PartyPanel399s9.hideIfOpen()`, `IntelPanel399s9.hideIfOpen()`, `SpiritPanel399s9.hideIfOpen()`.
  - `public static boolean isAnyOpen(MenuManager mm)`:
    - If `mm == null || activePanel == null` return `false`.
    - If `activeOwner != mm || mm.getViewID() != activeViewId || !activePanel.getVisible()`: auto-clear state and return `false`.
    - Verify `mm.getActiveMenu()` is non-null and contains `activePanel`; if not, auto-clear state and return `false`.
    - Return `true`.
  - `public static boolean handleBack(MenuManager mm)`:
    - If `!isAnyOpen(mm)` return `false`.
    - Call `closeAll()`, `CFG.setRender_3(true)`, `Touch.resetAllModes()`, return `true`.
- **Outside-Tap & Map Bleed-Through Guard**:
  - `public static int routeTouch(int action, int x, int y, int pointer)`:
    - Returns `0` (let `MenuManager` handle inside modal) or `1` (consume completely, blocking map & behind-menus).
    - Check `MenuManager mm = CFG.menuManager; if (!isAnyOpen(mm)) { outsidePointer = -1; return 0; }`.
    - If `mm.getDialogMenu() != null && mm.getDialogMenu().getVisible()` or `mm.getKeyboard() != null && mm.getKeyboard().getVisible()` -> return `0` (dialog/keyboard sits above modal).
    - Compute modal interactive rect:
      - `int px = activePanel.getPosX();`
      - `int py = activePanel.getPosY() - activeHeaderHeight;`
      - `int pw = activePanel.getWidth();`
      - `int ph = activePanel.getHeight() + activeHeaderHeight;`
      - `boolean inside = (x >= px && x < px + pw && y >= py && y < py + ph);`
    - If `outsidePointer >= 0`:
      - If `pointer != outsidePointer`: return `1` (consume stray multi-touch while outside gesture active).
      - If `action == 1`: check `slop = Touch399s6b.slop(FieldTouch.slop())`; if `Math.abs(x - downX) > slop || Math.abs(y - downY) > slop` set `outsideMoved = true`; return `1`.
      - If `action == 2`:
        - `boolean moved = outsideMoved || Math.abs(x - downX) > Touch399s6b.slop(FieldTouch.slop()) || Math.abs(y - downY) > Touch399s6b.slop(FieldTouch.slop());`
        - `outsidePointer = -1; outsideMoved = false;`
        - If `!moved && !inside`: `closeAll(); CFG.setRender_3(true);`
        - Return `1` (ALWAYS consume release so map NEVER receives click!).
      - If `action == 0`: reset `outsidePointer = -1; outsideMoved = false;`.
    - Now if `!inside`:
      - If `action == 0`: `outsidePointer = pointer; downX = x; downY = y; outsideMoved = false; Touch399s6b.cancelPointer(pointer); return 1;`
      - Return `1` (consume any outside move/up).
    - Else (`inside`):
      - Return `0` (let `MenuManager` process clicks & scrolling inside the panel!).

### 2.2 `PartyPanel399s9.java`, `IntelPanel399s9.java`, `SpiritPanel399s9.java`
1. **Register with `ModalGuard399s9`**:
   - Every `open(...)` calls `ModalGuard399s9.activate(mm, panel, headerH)` after setting visible and ordering to front.
   - Every `close()` / `actionClose()` / `onBackPressed()` calls `setVisible(false); ModalGuard399s9.deactivate(this);`.
   - Expose package-private `static void hideIfOpen()` on all three classes.
   - Expose `SpiritPanel399s9.openDetail(int idx)` using tracked `lastCivId` (defaulting to `CFG.getActiveCivInfo()` when `lastCivId <= 0`), and keep `AdaptiveUi$SpiritPanel.iCivID = civId` updated in `SpiritPanel399s9.open(civId, idx)` for any legacy reader!
2. **Touch Targets >= 36dp**:
   - `PartyPanel399s9`: footer buttons (`打开该党决议 >`, `关闭`) height `>= Touch399s6b.dp(36)`.
   - `IntelPanel399s9`: Close button height `>= Touch399s6b.dp(36)`.
   - `SpiritPanel399s9`: Close button height `>= Touch399s6b.dp(36)`.
3. **Short-Screen Safe Layout & Resize Re-layout**:
   - `SpiritPanel399s9`: compute `int safeTop = Math.max(pad, AdaptiveUi.bottom + pad); int maxBodyH = Math.max(Touch399s6b.dp(120), CFG.GAME_HEIGHT - safeTop - headerH - pad * 2); int bodyH = Math.min(desiredBodyH, maxBodyH);` and place `posY = safeTop + headerH + Math.max(0, (maxBodyH - bodyH) / 2);`. Guarantees Close button is NEVER pushed off the bottom edge!
   - `SpiritPanel399s9`: fix `SpiritRow` constructor to call `this.setPosX(pad)` matching `getPosX()` and `draw(...)`.
   - `IntelPanel399s9`: store `lastW`, `lastH`, `lastTextH`; if viewport or font metrics changed on `open(...)`, rebuild panel elements & geometry cleanly (same pattern as `PartyPanel399s9` / `SpiritPanel399s9`).
4. **Render-Loop Allocation Caching**:
   - `PartyPanel399s9` & `SpiritPanel399s9`: cache wrapped detail lines keyed by `(civId, selectedIndex, detailW, CFG.TEXT_HEIGHT)` so `draw(...)` performs zero repeated text-wrapping allocations while idle or scrolling.

### 2.3 `CountryPanelTabs399s9.java` & `CountryPanelLive399s9.java`
1. **Reserve Selected Tab Body Minimum Height**:
   - In `CountryPanelTabs399s9.syncLowerPanel(...)`: compute the active lower body's actual minimum usable height (`minBodyH`, e.g., `Touch399s6b.dp(64)` when a body tab is active) BEFORE sizing `statsH`. If space above minimap is tight, shrink `statsH` (never below politics card + header floor) or allow compact body layout rather than hiding the body while keeping the tab selected!
   - Raise compact tab bar height floor to `Math.max(Touch399s6b.dp(32), CFG.TEXT_HEIGHT + CFG.PADDING * 2)` where height allows.
   - Cache tab hover `MenuElement_Hover_v2` instances per `(civId, isPlayer, tabIndex)` instead of recreating lists on every sync.
2. **Deputy Button Touch Target**:
   - In `CountryPanelLive399s9`: enforce minimum `Touch399s6b.dp(32)` width/height on deputy button bounds (capped to portrait rect so it never overflows).

### 2.4 400-Series Desks, `Touch399s6b`, & `AssignBar400`
1. **Desk Exclusivity Against Trade Return Callback (`Board400`, `ArmyDesk400`, `LawDesk400`, `DipDesk400`)**:
   - In each desk's `open(...)`: close `TradeDesk400.close()` FIRST, THEN close all sibling desks (`DipDesk400`, `LawDesk400`, `ArmyDesk400`, `Board400`, `ModalGuard399s9.closeAll()`), THEN commit this desk's `open = true`! That way even if `TradeDesk400.close()` triggers an origin callback reopening `DipDesk400` or `LawDesk400`, it is immediately cleared before committing the incoming desk.
2. **`Board400` Swipe Cancellation**:
   - Cancel tap eligibility when pointer displacement exceeds `Touch399s6b.slop(FieldTouch.slop())` regardless of whether gesture started in header or body; re-check displacement on `up`; initiate scrolling ONLY for gestures originating in the body.
3. **`Touch399s6b` Back-Key Ownership, Modal Routing & Pixmap Cleanup**:
   - At the start of `Touch399s6b.gate(action, x, y, pointer)` (right after `if (replaying) return 2;`): call `int modalGate = ModalGuard399s9.routeTouch(action, x, y, pointer); if (modalGate != 0) return modalGate;`.
   - Track Back (`KEY_BACK`) and Escape (`KEY_ESCAPE`) capture flags independently (`backCaptured`, `escCaptured`, `backDown`, `escDown`), ignoring repeated `keyDown` while already held; reset all key flags in `reset()`.
   - In `Touch399s6b.minimap(...)`: dispose source framebuffer `Pixmap` in `finally`, and dispose destination `Pixmap` in `catch` before returning/rethrowing.
4. **`TradeDeskLayout400` Touch Target Floor (>= 36dp)**:
   - Raise compact Trade header, footer, and seller +/- action targets to `>= Touch399s6b.dp(36)` when viewport height allows (adjusting compact row padding/count accordingly), and expand scrollbar hit width to `>= Touch399s6b.dp(24)` independently of its narrow visual track.
5. **`Dip400`, `DipView400`, `LawView400`, `ArmyView400`, `Board400`**:
   - `Dip400.java`: validate `index >= 0 && st.parties != null && index < st.parties.length && parties != null && index < parties.length` before indexing either array.
   - `DipView400`, `LawView400`, `ArmyView400`, `Board400`: save incoming `SpriteBatch.getPackedColor()` and restore via `batch.setPackedColor(saved)` in `finally`.
6. **`AssignBar400`**:
   - Validate both width and height against safe bounds; if 6 buttons cannot fit vertically/horizontally, clamp button size gracefully inside safe bounds so no button renders off-screen.
   - Reject secondary pointers (`pointer != 0`) and unsupported buttons before returning `true` on `down`.

### 2.5 National Spirits Strip Lifecycle (`SpiritIcons400s7`, `CountrySpirits`, `SpiritTile400s7`)
1. **`SpiritIcons400s7`**:
   - Deduplicate owned `Texture` instances by resolved canonical asset path (`Map<String, Image>` or `Map<String, Texture>`) so multiple spirit keys sharing one icon file never allocate duplicate GPU textures.
   - Dispose all owned `Texture`s safely (only textures created by `SpiritIcons400s7`, never `Hoi4Hud`-owned images!) inside `clear()`.
2. **`CountrySpirits`**:
   - Include `sTag` alongside object identity & icon name in the strip cache signature so in-place tag edits trigger a rebuild.
   - Invalidate cached hover when bonus description/modifiers/tag/active state changes (or compare key fields).
3. **`SpiritTile400s7`**:
   - Fit remaining-turn badge text to tile inner width (`tileW - 4`) so long turn counters never spill outside the tile.

### 2.6 Smali Hooks in `scripts/v399s9_panel.py`
1. Add `ModalGuard399s9.java` to `SOURCES`.
2. **`MenuManager.onBackPressed()`**: right after `DivisionStackPopup;->back()Z` check (`:cond_33`), invoke `ModalGuard399s9.handleBack(p0)` -> if non-zero, `return-void`!
3. **`MenuManager.setViewID(Menu)` & `setViewIDWithoutAnimation(Menu)`**: at entry, invoke `ModalGuard399s9.closeAll()`.
4. **`MenuManager.setVisible_InGame_CivInfo(Z)`**: when `p1 == 0` (`if-nez p1`), invoke `ModalGuard399s9.closeAll()`.
5. **`MenuManager.showNationalSpiritDetail(I)`**: route directly to `SpiritPanel399s9.openDetail(p1)` (instead of reading stale `AdaptiveUi$SpiritPanel.iCivID`).
6. **`Hoi4Hud.panelBlocking()`**: right after null check of `CFG.menuManager` (`:cond_6`), invoke `ModalGuard399s9.isAnyOpen(v0)` -> if non-zero, return `v1` (`1`).
7. **`HudInput399s.captureResult(Z, MenuManager)`**: right at entry (before `Touch399s6b.passing()`), if `ModalGuard399s9.isAnyOpen(p1)` -> return `1` (`true`, blocking any map bleed-through!).
8. **`OrderMenu.show(...)` / `CampaignWindow.install(...)`**: not required to touch if `ModalGuard399s9.closeAll()` is also safe when any desk opens, AND let's hook `OrderMenu.show` at entry to call `ModalGuard399s9.closeAll()` so opening an OrderMenu never collides behind/over a v399s9 panel!

---

## 3. Acceptance Criteria

1. Full DEX builds cleanly (`scripts/build_v399s9.py`), exit 0.
2. Whole-package `tools/resolve.py` across ALL 8,235 classes reports `missing 0`.
3. All existing + new Smali hook assertions pass 100%.
4. Whole-package font glyph check reports `0` missing non-ASCII glyphs.
5. `v399s9` synthetic lambdas = `0`; existing class `.field` drift vs `v399s8` = `0`.
6. Independent `gpt-6.2-sol` dual-channel review on all modified batches returns **PASS (0 Blocker / 0 Major)**.

---

## 4. Phase 2 — High-Frequency Legacy `Menu_InGame_*` HOI4 Visual Unification

### 4.1 `GameUiPolish399s9.java` Additions
1. `public static void drawLegacyPanelChromeTight(SliderMenu menu, SpriteBatch batch, int ox, int oy)`:
   - Draws HOI4 dark-steel + brass border + 2px top gold rule over `[menu.getPosX() + ox, menu.getPosY() + oy, menu.getWidth(), menu.getHeight()]` (exact height without bottom `CFG.PADDING` overhang, safe for docked drawers & `MapModes` above minimap).
   - Saves & restores `batch.getPackedColor()` in `finally`.
2. `public static void drawOptionsCardChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy)`:
   - For `Menu_InGame_Options` (pause/save/settings overlay): computes the bounding card of `menu.getMenuElement(0)` .. `menu.getMenuElement(size - 1)` (`left = min(e.getPosX()) + ox`, `top = min(e.getPosY()) + oy`, `right = max(e.getPosX() + e.getWidth()) + ox`, `bottom = max(e.getPosY() + e.getHeight()) + oy`, padded cleanly by `Math.max(2, CFG.PADDING)`), and draws HOI4 brass outer border + dark-steel card + 2px top gold accent bar.
   - Guards `menu == null || batch == null || !batch.isDrawing() || menu.getMenuElementsSize() <= 0`.
   - Saves & restores `batch.getPackedColor()` in `finally`.

### 4.2 `scripts/v399s9_panel.py` Phase 2 Smali Replacements
Replace legacy blue `Images.new_game_top_edge` / `Images.new_game_top_edge_line` `draw2` blocks using `invoke-static/range` (preserving existing `Color.WHITE` registers intact):
1. `Menu_InGame_Wars.draw`: replace lines between `setColor(v0)` and `new-instance v1, Color` with `drawLegacyPanelChrome(v1..v4)`.
2. `Menu_InGame_MapModes.draw`: replace BOTH animating (inside `ScissorStack`) and steady-state `new_game_top_edge` pairs with `drawLegacyPanelChromeTight(v1..v4)`.
3. `Menu_InGame_FlagAction_Bot.draw`: replace portrait `new_game_top_edge` pair AND landscape `new_game_top_edge_line` draw with `drawLegacyPanelChromeTight(v1..v4)` (preserving `v0 = Color.WHITE`!).
4. `Menu_InGame_FlagAction_Stats.draw`: replace `new_game_top_edge_line` pair (between `setColor(v9)` and `new-instance v0, Color`) with `drawLegacyPanelChromeTight(v0..v3)` (preserving `v9 = Color.WHITE`!).
5. `Menu_InGame_FlagAction_Budget.draw`: replace BOTH animating and steady-state `new_game_top_edge` pairs (between `setColor(v12)` and `new-instance v0, Color`) with `drawLegacyPanelChromeTight(v0..v3)` (preserving `v12 = Color.WHITE`, `v8`, `v10`, `v11`!).
6. `Menu_InGame_Options.draw`: replace the `new_game_top_edge` pair (from `:goto_175` `sget v1, Images;->new_game_top_edge` through the second `draw2`, right before `move/from16 v1, p4`) with `move-object v1, v0; move-object v2, v9; move v3, v10; move v4, v11; invoke-static/range {v1 .. v4}, GameUiPolish399s9;->drawOptionsCardChrome(...)`.
