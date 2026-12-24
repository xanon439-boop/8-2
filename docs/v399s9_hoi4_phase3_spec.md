# v399s9 Phase 3 — Full-Game HOI4 Visual Unification Spec (150+ Titles, 6 Button Families, 125+ In-Game Panels)

Status: **FROZEN (Autonomous Production Run — HOI4 Mobile-First)**

## 0. Hard Invariants

1. **Zero `.field` drift** on all existing `Serializable` / vanilla classes vs `v399s8`.
2. **Zero synthetic lambdas / method references** in all `*399s9*` classes.
3. **Zero Dalvik `VerifyError`**: ALL newly patched methods must pass `verify_dalvik_regs.py` (`undefined_reg_uses == 0`, `live_after_mismatches == 0`).
4. **In-game scope gate**: Shared title & button hooks (`SliderMenuTitle`, `Button_Game`, `Button_FlagActionSliderStyle`, `Button_Build_Destroy`, `Button_Options_NS`, `Button_View`, `Button_RTO2`) MUST check `isInGameChromeActive()` (`CFG.menuManager != null && CFG.menuManager.getInGameView()`) and fall back to original vanilla rendering outside in-game (Main Menu, Scenario Editor, Map Editor).
5. **Packed-color restoration**: every helper saves `float saved = batch.getPackedColor();` and restores `batch.setPackedColor(saved);` in `finally`.

---

## 1. `src/v399s9-panel/GameUiPolish399s9.java` Additions

Add package-private helper `private static boolean isInGameChromeActive()` returning `CFG.menuManager != null && CFG.menuManager.getInGameView()`, plus these 8 public static methods (zero lambdas):

1. `public static boolean drawInGameTitleChrome(SliderMenuTitle title, SpriteBatch batch, int tx, int posX, int posY, int width, boolean active)`:
   - If `!isInGameChromeActive()` or `title == null || batch == null || !batch.isDrawing()` return `false`.
   - `int h = title.getHeight(); if (width <= 0 || h <= 0) return false;`
   - `int x = posX + tx; int y = posY - h;`
   - Draw HOI4 dark-steel header plate over `(x, y, width, h)`: outer `DARK_BRASS` border, inner `HEADER_BG` (dark gunmetal `#1A2229` / `0.10f, 0.14f, 0.17f, 0.96f`), top 2px `active ? GOLD : BRASS` accent rule, bottom 1px `BRASS` divider.
   - Restore `batch.setPackedColor(saved)` in `finally`.
   - Return `true` (caller then invokes `title.drawText2(...)` and returns).

2. `public static boolean drawGameButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`:
   - If `!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()` return `false`.
   - Compute `(x, y, w, h)` = `(btn.getPosX() + tx, btn.getPosY() + ty, btn.getWidth(), btn.getHeight())`; if `w <= 0 || h <= 0` return `true`.
   - Detect semantic role via `instanceof`:
     - `Button_Game_Accept`: HOI4 olive-green fill (`0.14f, 0.25f, 0.17f, 0.96f`, brighter on `active || hovered`), `GOLD`/`BRASS` border + top 2px gold accent.
     - `Button_Game_Decline`: HOI4 muted crimson fill (`0.29f, 0.12f, 0.12f, 0.96f`, brighter on `active || hovered`), bronze-crimson border + top 1px highlight.
     - Otherwise (generic `Button_Game`): HOI4 dark-steel fill (`STEEL` / brighter slate on `active || hovered`, dimmed when `!btn.getClickable()`), `BRASS`/`DARK_BRASS` border + 1px top highlight.
   - Restore `batch.setPackedColor(saved)` in `finally`, return `true`.

3. `public static boolean drawFlagActionButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`:
   - In-game gated (`!isInGameChromeActive()` -> `false`).
   - Draws HOI4 dark-steel command row plate (`x, y, w, h`), `DARK_BRASS` outer border, `STEEL` (or warm slate hover/active, dim slate disabled) interior, left 2px `active || hovered ? GOLD : BRASS` bar, subtle bottom hairline. Returns `true`.

4. `public static boolean drawBuildRowBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`:
   - In-game gated (`!isInGameChromeActive()` -> `false`).
   - Draws HOI4 industrial blueprint card (`x, y, w, h`): dark gunmetal interior, `BRASS` border when active/hovered else `DARK_BRASS`, 2px left amber-gold indicator bar when clickable/active. Returns `true`.

5. `public static boolean drawOptionsButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`:
   - In-game gated (`!isInGameChromeActive()` -> `false`).
   - Draws HOI4 command menu plate matching `drawOptionsCardChrome`: `DARK_BRASS` frame, slate-steel fill (warm brass highlight on active/hover), 1px top bevel. Returns `true`.

6. `public static boolean drawViewTabBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`:
   - In-game gated (`!isInGameChromeActive()` -> `false`).
   - Draws HOI4 map-ledger tab pill over `(btn.getPosX() + tx, btn.getPosY() + ty, btn.getWidth(), btn.getHeight())`: `STEEL` / elevated slate on `active || hovered`, `BRASS` border, 2px `GOLD` top accent when active. Returns `true`.

7. `public static boolean drawNextTurnButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`:
   - In-game gated (`!isInGameChromeActive()` -> `false`).
   - Draws HOI4 olive-brass command Next-Turn plate (`0.16f, 0.24f, 0.17f, 0.96f` / brighter on active/hover), `BRASS` border, 2px `GOLD` top accent rule. Returns `true`.

8. `public static void drawSliderBarChrome(SliderMenu menu, SpriteBatch batch, int ox, int oy)`:
   - For the 5 bottom action sliders (`Menu_InGame_Slider*`): computes exact slide-up animation offset `int h = menu.getHeight(); float pct = Math.max(0f, Math.min(100f, CFG.fMOVE_MENU_PERCENTAGE)); int dy = (int)(h * (100f - pct) / 100f);`.
   - Draws HOI4 dark-steel + brass border + 2px top `GOLD` accent over `(menu.getPosX() + ox, menu.getPosY() + dy + oy, menu.getWidth(), h)`.
   - Restores `batch.setPackedColor(saved)` in `finally`.

---

## 2. `scripts/v399s9_panel.py` Phase 3 Smali Hooks

1. **Title Bar Hook (`SliderMenuTitle.smali`)**:
   - At entry of `draw(SpriteBatch;IIIIZ)V` (`.registers 16`, `p0..p6` are `v9..v15`):
     ```smali
     invoke-static/range {p0 .. p6}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawInGameTitleChrome(Lage/of/civilizations2/jakowski/lukasz/SliderMenuTitle;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIIZ)Z
     move-result v0
     if-eqz v0, :cond_399s9_title
     invoke-virtual/range {p0 .. p6}, Lage/of/civilizations2/jakowski/lukasz/SliderMenuTitle;->drawText2(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIIZ)V
     return-void
     :cond_399s9_title
     ```
2. **6 Button Family Hooks (`drawButtonBG(SpriteBatch;IIZ)V`)**:
   - At entry of each class's `drawButtonBG` (`Button_Game`, `Button_FlagActionSliderStyle`, `Button_Build_Destroy`, `Button_Options_NS`, `Button_View`, `Button_RTO2`):
     ```smali
     invoke-static/range {p0 .. p4}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->draw...BG(Lage/of/civilizations2/jakowski/lukasz/MenuElement;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)Z
     move-result v0
     if-eqz v0, :cond_399s9_btn
     return-void
     :cond_399s9_btn
     ```
     (Check `v0` is free at method entry in all 6 classes — guaranteed because `.registers >= 6` and `p0..p4` are the top 5 registers, so `v0` is always a local scratch register at entry!)
3. **Register-Free Panel Body Overlay Hook Across Remaining `Menu_InGame_*` Dialogs (`legacy_chrome_phase_three(root)`)**:
   - Strictly excludes already-patched panels (`CivInfo*`, `FlagAction`, `FlagAction_Bot`, `FlagAction_Stats`, `FlagAction_Budget`, `MapModes`, `Options`, `ProvinceInfo`, `WarDetails`, `Wars`).
   - **Rule A (5 Bottom Action Sliders: `Menu_InGame_Slider`, `Slider_Recruit`, `Slider_RecruitInstantly`, `Slider_Regroup`, `Slider_Disband`)**:
     - Immediately after `invoke-virtual/range {v3 .. v8}, Image;->draw2(SpriteBatch;IIII)V` (the `bg_game_menu` draw), append:
       `invoke-static/range {p0 .. p3}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawSliderBarChrome(Lage/of/civilizations2/jakowski/lukasz/SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V`
   - **Rule B (All remaining `Menu_InGame_*` panels with legacy `new_game_top_edge` / `new_game_top_edge_line` background pairs inside `draw(SpriteBatch;IIZ)V`)**:
     - Scan `Menu_InGame_*.smali` (excluding `$` inner classes, already-patched panels, `RTO2`, and `FlagAction_Bot_Left` which has mixed sub-rects):
     - For every class whose `draw(SpriteBatch;IIZ)V` draws `new_game_top_edge` (2 consecutive `draw2(..., IIIIZZ)V` calls per branch) or `new_game_top_edge_line` (1 or 2 `draw2(..., IIIIZZ)V` calls):
       - Verify `p0..p3` are NOT overwritten with incompatible types before the insertion point (specifically: check no `const`/`new-instance`/`sget-object`/`move-object` writes `p0` or `p1` before insertion; `add-int/2addr p2` / `sub-int/2addr p2` is valid int offset!).
       - Immediately AFTER the final `Image;->draw2(SpriteBatch;IIIIZZ)V` of each background plate block (without deleting ANY original instruction or touching ANY local register `v0..vN`!), append:
         `invoke-static/range {p0 .. p3}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawLegacyPanelChrome(Lage/of/civilizations2/jakowski/lukasz/SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V`
     - Log/assert at least 105 Rule B panels patched (total Phase 3 panels `>= 110` including the 5 bottom action sliders in Rule A)!

---

## 3. Acceptance Criteria

1. Full DEX builds cleanly (`scripts/build_v399s9.py`).
2. `verify_dalvik_regs.py` across ALL modified/new methods reports **`undefined_reg_uses=0`** and **`live_after_mismatches=0`**.
3. Whole-package `tools/resolve.py` across ALL 8,237 classes reports **`missing 0`**.
4. Whole-package font glyph audit reports **`0` missing non-ASCII glyphs**.
5. `v399s9` synthetic lambdas = `0`; `Serializable` field drift vs `v399s8` = `0`.
6. Independent `gpt-6.2-sol` review returns **PASS (0 Blocker / 0 Major)**.
