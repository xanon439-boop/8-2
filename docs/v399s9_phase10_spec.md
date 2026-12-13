# v399s9 Phase 10 Spec — Remaining In-Game Chrome, CampaignWindow Trim & FlagAction Bot Panels

## Scope & Design Goal
Unify the remaining verified in-game vanilla UI chrome surfaces to the HOI4 Slate-Steel & Brushed Brass palette (`#161E26` / `#1E2933` / `#C4A564` / `#5A6D7E`), keeping gameplay logic, 225ms animations, scissors, flushes, and live Dalvik registers 100% intact.

## Batch 10A — Java Helpers (`src/v399s9-panel/GameUiPolish399s9.java`)
Add 5 static helper methods (zero lambdas, zero per-frame allocations, restore `SpriteBatch` packed color via `try { ... } finally { oSB.setColor(prevPacked); }`):

1. `public static void drawCampaignWindowChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - Guard: `if (menu == null || oSB == null) return;`
   - Compute `x = menu.getPosX() + ox`, `y = menu.getPosY() + oy`, `w = menu.getWidth()`, `h = menu.getHeight()`; return if `w <= 0 || h <= 0`.
   - Never touch clipping/scissors or `oSB.flush()`.
   - Distinguish `CampaignWindow$Chrome` (via `menu.getClass().getName().endsWith("CampaignWindow$Chrome")`) vs main `BODY` window:
     - On main `BODY` window: draw crisp 2px muted-gold top trim (`#C4A564` alpha ~0.65) inset 1px from left/right, plus short 10px inset brass corner accents at top-left/top-right/bottom-left/bottom-right inside bounds.
     - On `CampaignWindow$Chrome`: draw subtle 1px inner brass hairline along the bottom/top seam without creating a double gold seam.

2. `public static void drawFlagBotLeftChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - Draws HOI4 dark-slate panel backdrop (`#161E26` alpha 0.94) + subtle top header tint (`#1E2933` alpha 0.92) + 1px steel-brass outer border (`#5A6D7E` / `#8C784A`) + 2px top muted-gold accent bar (`#C4A564`) over `(menu.getPosX() + ox, menu.getPosY() + oy, menu.getWidth(), menu.getHeight())`.

3. `public static void drawFlagBotRightLeftChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - Same HOI4 dark-slate + brass-trim chrome matching `drawFlagBotLeftChrome` (and visually cohesive with `Menu_InGame_FlagAction_Bot_Right_Right` hooked in Phase 8).

4. `public static void drawActionInfoBarChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - For `Menu_InGame_ActionInfo` & `Menu_InGame_ActionInfo_RegroupArmy`:
   - Replicates exact original animated vertical slide-up geometry:
     - Read animation progress via `Menu_InGame_ActionInfo.lTime` if available, or safe fallback: actually compute `dy` cleanly from `oy`? Note: in the smali callers, `p3` (`iTranslateY`) is already passed cleanly, and original code computed `v1` (animation `0..100` percent) into `dy = (int)(h * (100f - pct) / 100f)`. To avoid private field access issues, inspect `Menu_InGame_ActionInfo` / `Menu_InGame_ActionInfo_RegroupArmy` or pass `oy` directly — wait: `Menu_InGame_ActionInfo.lTime` / `Menu_InGame_ProvinceAction.lTime` are `protected static long` or `public static long` in the same package `age.of.civilizations2.jakowski.lukasz`! Verify exact field visibility in smali/Java; if accessible in same package, compute exact `dy = (int)(h * (100f - pct) / 100f)`, else draw at `y = menu.getPosY() + oy` (if caller adjusts or if `v1` is not passed).
     - Width: first menu element's `getPosX() + getWidth() + CFG.PADDING + 1` (if `menu.getMenuElementsSize() > 0`), clamped to `[1, menu.getWidth()]`; Height: `menu.getHeight() + 1`.
     - Paint HOI4 dark-slate bar (`#161E26` alpha 0.94), 2px muted-gold top trim (`#C4A564`), 1px brass-steel border.

5. `public static void drawProvinceSubActionBarChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - For `Menu_InGame_ProvinceAction_Colonize`, `Menu_InGame_ProvinceAction_NuclearAttack`, `Menu_InGame_ProvinceAction_Uncivilized`:
   - Same animated `dy` calculation (using `Menu_InGame_ProvinceAction.lTime` / exact 225ms timing matching original smali) and `height = menu.getHeight() + 1`.
   - Width: last menu element's `getPosX() + getWidth() + CFG.PADDING + 1` (if `menu.getMenuElementsSize() > 0`), clamped to `[1, menu.getWidth()]`.
   - Paint HOI4 dark-slate bar (`#161E26` alpha 0.94), 2px muted-gold top trim (`#C4A564`), 1px brass-steel border.

## Batch 10B — Smali Patcher (`scripts/v399s9_panel.py`)
Add `patch_phase10_chrome_and_polish(root)` invoked right after `patch_phase9_submenu_palettes(root)` in `main()`:

1. `CampaignWindow.smali`:
   - In `draw(SpriteBatch, int, int, boolean)`: immediately after `CampaignWindow;->border(...)` and before `beginClip`, insert:
     `invoke-static/range {p0 .. p3}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawCampaignWindowChrome(Lage/of/civilizations2/jakowski/lukasz/SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V`
   - Zero extra registers.

2. `Menu_InGame_FlagAction_Bot_Left.smali` (2 hook sites: animated & static):
   - Replace the legacy animated decoration block and static decoration block (keeping 225ms animation math, scissors, flushes, `setRender_3`, WHITE resets, and `invoke-super/range {p0 .. p4}` untouched) with:
     `invoke-static/range {p0 .. p3}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawFlagBotLeftChrome(Lage/of/civilizations2/jakowski/lukasz/SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V`

3. `Menu_InGame_FlagAction_Bot_Right_Left.smali` (2 hook sites: animated & static):
   - Replace both legacy animated & static decoration blocks (keeping animation math, scissors, flushes, WHITE resets, and `invoke-super/range {p0 .. p4}` untouched) with:
     `invoke-static/range {p0 .. p3}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawFlagBotRightLeftChrome(Lage/of/civilizations2/jakowski/lukasz/SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V`

4. `Menu_InGame_CreateAVassal_Info.smali`:
   - Replace legacy `Images.new_game_top_edge` block (ending after `draw(...)`, preserving WHITE reset into `v0`, `p3 + 1`, `invoke-super`, and conditional left border) with:
     `invoke-static/range {p0 .. p3}, Lage/of/civilizations2/jakowski/lukasz/GameUiPolish399s9;->drawLegacyPanelChromeTight(Lage/of/civilizations2/jakowski/lukasz/SliderMenu;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;II)V`

5. 5 Animated Action Bars:
   - `Menu_InGame_ActionInfo.smali` & `Menu_InGame_ActionInfo_RegroupArmy.smali`: replace `Images.bg_game_action` .. `draw2(...)` block with `invoke-static/range {p0 .. p3}, ...->drawActionInfoBarChrome(...)`, preserving `flush`/`beginGame`, `v1`, and animated `invoke-super`.
   - `Menu_InGame_ProvinceAction_Colonize.smali`, `Menu_InGame_ProvinceAction_NuclearAttack.smali`, `Menu_InGame_ProvinceAction_Uncivilized.smali`: replace `Images.bg_game_action` .. `draw2(...)` block with `invoke-static/range {p0 .. p3}, ...->drawProvinceSubActionBarChrome(...)`, preserving `flush`/`beginGame`, `v1`, and animated `invoke-super`.

6. Explicitly Untouched (Deferred):
   - `Menu_InGame_War`, `Menu_InGame_AllianceInfo`, `Menu_InGame_CapitalMoved`, `Menu_InGame_CityFounded`, `Menu_InGame_GameSaved`, `Menu_InGame_VassalReleased`, `Menu_InGame_Uncolonized_BorderOrArmy`, `Menu_InGame_UncolonizedJust`, `Menu_InGame_RTO_Bot2`.
   - `Menu_InGame_ProvinceAction` dispatch/visibility logic remains untouched.

## Verification Criteria
- All 9 new Phase 10 smali classes contain the exact expected hook calls and pass `build_and_verify_v399s9.py`.
- `verify_dalvik_regs.py` passes with `0/0` errors across all patched & newly compiled classes.
- `full_dex_audit.py` passes with `missing=0`, `0` missing font glyphs, `0` lambdas, `0` `Serializable` drift.
- Independent `gpt-6.3-astra` `codex_verify` (`mode="review"`) returns **PASS** (0 Blocker, 0 Major).
