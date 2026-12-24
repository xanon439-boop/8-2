# v399s9 Phase 17 Spec — Full-Screen 400-Desks HOI4 Visual Hierarchy + Outliner Tab Polish

## Base
Built directly atop our unified `v399s9d + Phase 10–16` baseline (zero overlap with `v399s9d` `DEX类变更.txt`, zero `Serializable` drift, zero layout hitbox changes).

## Shared HOI4 Visual Tokens (Zero New Per-Frame Allocations, Zero Lambdas)
- Recessed interior: `#111820`
- Header slate: `#293440`
- Brushed brass accent: `#B89A62` (2px top accent bars on active tabs & cards, 1px footer upper rule, progress track borders)
- Highlighted brass/ivory text: `#E6C578`

## Batch 17A — `src/v399s6j-perf/Board400.java`
- `drawHeader`: crisp 2px brass top accent on active tab + full-width steel fallback header.
- `drawCards`: recessed `#111820` inner card body with subtle steel inset border + crisp 2px antique brass top cap on card headers (works in both textured and fallback modes without obscuring buttons).
- `drawLine`: upgrade progress bar tracks from plain gray borders to recessed `#111820` tracks with 1px `#B89A62` brass border (preserving empty, partial, full, and segmented progress fills).
- `drawFooter`: add crisp 1px brass upper separator rule + vertically center wrapped footer text.

## Batch 17B — `src/v399s6j-perf/DipView400.java`
- Standardize `activeAccent` to crisp 2px **top** antique brass bar (matching `Board400`!).
- `drawHeader`: upgrade fallback header to full-width `#293440` steel plate with 1px brass bottom hairline.
- `drawCountries` & `drawTable`: recessed `#111820` stat strips & stronger section header contrast (preserving all touch hitboxes & clipping).
- `drawFooter`: 1px brass upper rule + vertically centered wrapped text distinguishing confirmations/notices/hints with existing colors.

## Batch 17C — `src/v399s6j-perf/LawView400.java`
- Standardize `drawHeader` fallback to full-width `#293440` steel plate + 2px **top** brass active category accent (matching `Board400` & `DipView400`!).
- `drawTable`: give expanded law detail drawers a distinct recessed `#111820` interior with a subtle 1px steel top separator so expanded details stand out clearly from main law rows (preserving variable row heights & hitboxes).
- `drawFooter`: 1px brass upper rule + vertically centered wrapped text.

## Batch 17D — `src/v399s9-panel/GameUiPolish399s9.java`
- Add `public static void drawOutlinerTabTrim(SpriteBatch oSB, int x, int y, int w, int h)` (zero allocations, `solidRect` pixel-height compensated, packed color restored in `finally`): draws 1px brushed-brass outer accent on top/left/bottom edges, steel inner bevel, and subtle 2px gold top cap inside `(x, y, w, h)` so `> 大纲` looks like a crisp HOI4 metallic side tab.
- Add `public static int clampOutlinerY(int rawY, int tabH)` -> clamps `Outline340` Y cleanly between top HUD/tension globe bottom (`CFG.BUTTON_HEIGHT * 2 + CFG.PADDING * 2`) and bottom-right date/turn bar top (`CFG.GAME_HEIGHT - CFG.BUTTON_HEIGHT * 3 - CFG.PADDING * 2 - tabH`), safely handling small screens!

## Batch 17E — `scripts/v399s9_panel.py`
- Add `patch_phase17_outliner_and_hud_polish(root)` invoked right after `patch_phase16_final_legacy_banners(root)`:
  - `Outline340.smali`: clamp `v4` via `GameUiPolish399s9.clampOutlinerY(v4, v6)` before storing Y (`~152–154`), and insert `invoke-static/range {v2 .. v6}, GameUiPolish399s9;->drawOutlinerTabTrim(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIII)V` immediately after `CommandHud326.tab(...)` (`~168`, before `170`), preserving `Vol343.draw()` and hit-testing sync!
