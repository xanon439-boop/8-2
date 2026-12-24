# v399s9 Phase 5 — Real-Device Screenshot Polish & Full 400-Series HOI4 Visual Unification Spec

Status: **FROZEN (Co-designed with GPT-6.2-Sol — HOI4 Slate-Steel & Brushed Brass Unified System)**

## 0. Hard Invariants

1. Zero `.field` drift on all `Serializable` / vanilla classes vs `v399s8`.
2. Zero synthetic lambdas / method references in all modified/new classes.
3. Zero Dalvik `VerifyError`: ALL modified/new methods must pass `verify_dalvik_regs.py` (`undefined_reg_uses=0, live_after_mismatches=0`).
4. Whole-package `tools/resolve.py` (all 8,237 classes) reports `missing 0`; whole-package font glyph audit reports `0` missing non-ASCII glyphs.
5. Every custom draw method preserves `SpriteBatch` color cleanly.
6. Preserve `v399s6b_ui` / `v399s6f_trade` Trade behavior 100%: `TradeDeskView400.fitOrderLine` must invoke `Touch399s6b.fitLimit(...)`, `TradeDeskView400.drawCompactSellers` must invoke `Touch399s6b.compactLine(s, orders, l)`, and `TradeDeskView400.compactSellerLine(Seller, boolean)` must remain intact for `Touch399s6b.compactLine` to call.

---

## 1. Unified HOI4 Slate-Steel & Brushed Brass Palette (All 5 400-Series Desks)

Shared design tokens (replacing muddy olive-brown `#201811` / `#222015` / dim khaki `#626054` across `Board400`, `TradeDeskView400`, `DipView400`, `LawView400`, `ArmyView400`):

| Role | RGBA Hex | Float RGBA |
|---|---|---|
| Backdrop (`SHADE`) | `#101419FC` | `(0.063f, 0.078f, 0.098f, 0.985f)` |
| Header (`HEAD`) | `#293440FF` | `(0.161f, 0.204f, 0.251f, 0.98f)` |
| Card (`CARD`) | `#1B242EFF` | `(0.106f, 0.141f, 0.180f, 0.98f)` |
| Recessed surface (`RECESS` / `TRACK`) | `#111820FF` | `(0.067f, 0.094f, 0.125f, 1.0f)` |
| Row / Line (`ROW` / `LINE`) | `#232E39FF` | `(0.137f, 0.180f, 0.224f, 0.98f)` |
| Muted Row (`ROW_OFF`) | `#1A222BFF` | `(0.102f, 0.133f, 0.169f, 0.98f)` |
| Active Tab / Selected (`TAB_ON` / `ROW_SEL`) | `#354352FF` | `(0.208f, 0.263f, 0.322f, 1.0f)` |
| Button (`BTN`) | `#34414EFF` | `(0.204f, 0.255f, 0.306f, 1.0f)` |
| Button Pressed (`BTN_DOWN`) | `#465665FF` | `(0.275f, 0.337f, 0.396f, 1.0f)` |
| Button Disabled (`BTN_OFF`) | `#202932FF` | `(0.125f, 0.161f, 0.196f, 1.0f)` |
| Active Toggle / Military Olive (`BTN_ON`) | `#2E5238FF` | `(0.180f, 0.322f, 0.220f, 1.0f)` |
| Confirm Amber (`BTN_SURE`) | `#6B5120FF` | `(0.420f, 0.318f, 0.125f, 1.0f)` |
| Structural Edge (`EDGE`) | `#566574FF` | `(0.337f, 0.396f, 0.455f, 1.0f)` |
| Brushed Brass (`BRASS`) | `#B89A62FF` | `(0.722f, 0.604f, 0.384f, 1.0f)` |
| Active Gold (`GOLD`) | `#E6C578FF` | `(0.902f, 0.773f, 0.471f, 1.0f)` |
| Primary Text (`TEXT`) | `#F1EEE6FF` | `(0.945f, 0.933f, 0.902f, 1.0f)` |
| Secondary Text (`DIM`) | `#BCC6D0FF` | `(0.737f, 0.776f, 0.816f, 1.0f)` |
| Positive (`GOOD`) | `#A3CF88FF` | `(0.639f, 0.812f, 0.533f, 1.0f)` |
| Warning (`BAD` / `LOW`) | `#F58A81FF` | `(0.961f, 0.541f, 0.506f, 1.0f)` |
| Shortage Tint (`LOW_TINT`) | `#3C1B22FA` | `(0.235f, 0.106f, 0.133f, 0.98f)` |
| Close Fill (`CLOSE`) | `#822D3BFF` | `(0.510f, 0.176f, 0.231f, 1.0f)` |
| Close Pressed (`CLOSE_DOWN`) | `#61202CFF` | `(0.380f, 0.125f, 0.173f, 1.0f)` |
| Close Edge (`CLOSE_EDGE`) | `#CA7880FF` | `(0.792f, 0.471f, 0.502f, 1.0f)` |

Visual rules across all 5 desks:
- Active navigation tabs get a **2 dp inset gold accent bar** (`GOLD`) along the top or bottom edge.
- Every `关闭` button uses the crimson `CLOSE` / `CLOSE_DOWN` / `CLOSE_EDGE` styling with bright `TEXT`.
- General frames use `EDGE` (steel), while titles, key dividers, and action outlines use `BRASS` / `GOLD`.

---

## 2. Mutually Exclusive Implementation Batches

### Batch 5A — Trade Desk (`src/v399s3-trade/TradeDeskLayout400.java` + `src/v399s3-trade/TradeDeskView400.java`)
1. **`TradeDeskLayout400.java`**:
   - Keep full-layout controls (`+`, `−`, sort headers, tabs, close, auto, budget) at **48 dp** (`dp48`)!
   - Tighten full seller list vertical gap to **`rowGap = dp(p.density, 2)`** (instead of `dp8`) and row height to `Math.max(touch, th * 2 + pad + dp(p.density, 6))`, computing `rowStep = rowH + rowGap` and `visibleRows = Math.max(0, (listH + rowGap) / rowStep)` so **4–5 complete seller rows** fit cleanly whenever height permits!
   - Keep `tableHeadH = Math.max(touch, th * 2 + pad * 2)` so the sort header is compact yet fits the 2-line title cleanly.
   - Use the exact same consistent minimums in stacked layout and `usable()` (`visibleRows >= 2`, `lawFits`, `noticeW`/`noticeH`, `sliderW > sliderKnobW()`, `statsH` minimum). Keep compact fallback (`compact(p)`) 100% reachable and intact.
2. **`TradeDeskView400.java`**:
   - **Preserve `v399s6b_ui` behavior natively in Java**:
     - Keep `static String fitOrderLine(TradeDeskData400.Seller s, int width)` calling `return Touch399s6b.fitLimit(s, width, fitOrderLineBase(s, width));` (private `fitOrderLineBase` has the exact original logic).
     - Keep `static String compactSellerLine(TradeDeskData400.Seller s, boolean orders)` intact.
     - In `drawCompactSellers`, call `String second = Touch399s6b.compactLine(s, orders, l);`.
   - Apply the unified HOI4 Slate-Steel & Brushed Brass palette + crimson Close button + 2 dp inset gold bar on active resource/law tab!
   - **Vertically center top tabs**: compute `int blockH = th * 2 + pad; int y1 = h.y + Math.max(pad, (h.h - blockH) / 2); int y2 = y1 + th + pad;`. Center the `[icon + name]` pair horizontally on line 1, center the colored balance on line 2, and render the current Trade Law name on the inactive `贸易法` tab in bright `TEXT` (readable, never dim gray!).
   - **Exact column alignment**: center BOTH headers (`影响力`, `可出口`, `现订`) AND row numeric values (`s.influence`, `s.offered`, `s.mine`) using `text(..., true)` on the exact same column rects (`influenceX/W`, `volumeX/W`, `lotsX/W`)! Vertically center the 2-line seller name + route/order text inside `l.rowH`, and frame each seller row with subtle `EDGE` border + `GOLD` left accent bar when `s.mine > 0`.
   - **Eliminate dead void in right stats card (`drawCard`)**:
     - Draw a clean `HEAD` title banner at the top of the card (`本国概况 · <资源> · <账期>`) with a `BRASS` bottom line.
     - Render the 8 figures as a **2 columns × 4 rows grid of recessed HOI4 stat cells (`RECESS` fill + `EDGE` border)** plus the full-width worker summary strip below them, distributing available height (`l.statsH`) smoothly across the 4 rows (capped reasonably, e.g. up to `dp(p.density, 44)` per row, or filling neatly down toward the brass divider) with **zero overlap** at minimum admitted height! Highlight `净额` in `GOOD` / `LOW` depending on sign!
     - Draw a clean 1–2px `BRASS` horizontal divider separating the stats zone from the budget + auto-trade control zone.
   - Keep `draw(SpriteBatch)` restoring `b.setPackedColor(saved)` in `finally`. Zero lambdas/method refs.

### Batch 5B — Board Desk (`src/v399s6d-board/BoardLayout400.java` + `src/v399s6j-perf/Board400.java`)
3. **`BoardLayout400.java`**:
   - **Equalize 2-column row card heights**: in two-column mode, place cards in source-order pairs `(2k, 2k+1)` at the same `y`, measure both cards' natural heights, then set both cards' outer `PlacedCard.h = Math.max(hLeft, hRight)` before advancing `rowY`! Leave an odd final card at its natural measured height.
   - Derive `contentH`, clamped `scroll`, and clipped `hots` from the finalized paired heights (keeping every card/line index `arg` / `arg2` identical so tap dispatch stays 100% accurate!).
   - Allocate **`8 dp`** (`dp(p.density, 8)`) for the progress bar height (`barH`) so bars are crisp and readable on mobile!
4. **`Board400.java`**:
   - Apply the unified HOI4 Slate-Steel & Brushed Brass palette + crimson Close button.
   - **Continuous HOI4 top header bar**: frame the top bar across `[l.x0, l.x1]` (`HEAD` fill + `BRASS` bottom accent), render active tab with `TAB_ON` + **2 dp inset `GOLD` top bar**, and place a recessed (`RECESS` + `EDGE`) high-contrast status summary strip between tabs and the crimson `关闭` button!
   - **Brass-accented card action pills**: draw card header jump buttons (`建造 >`, `生产 >`, `贸易 >`) as inset HOI4 brass-outlined pills inside the existing `pc.buttonX / pc.buttonW / pc.headH` rect (keeping exact hit rect!), and align clipped button painting with live clipped `HOT_CARD` hots (using `clipFrame` whenever the clipped hot is active, while keeping text gated by full-glyph visibility).
   - **Framed recessed progress tracks**: draw a 1px `EDGE` frame around `RECESS` bar track and clamp single & multi-segment fills cleanly inside the 1px inset interior!
   - Zero lambdas/method refs; preserve `SpriteBatch` color restore in `finally`.

### Batch 5C — Diplomacy, Law & Army Desks (`src/v399s6j-perf/DipView400.java`, `src/v399s6j-perf/LawView400.java`, `src/v399s6c-army/ArmyView400.java`)
5. **`DipView400.java`**, **`LawView400.java`**, **`ArmyView400.java`**:
   - Apply the exact unified HOI4 Slate-Steel & Brushed Brass palette to ALL THREE views!
   - Style every `关闭` button with crimson `CLOSE` / `CLOSE_DOWN` / `CLOSE_EDGE`.
   - Add the **2 dp inset `GOLD` accent bar** on active navigation tabs / selected category buttons.
   - Keep `BTN_SURE` confirmation amber distinct from selection, preserve all existing layout/caching/hit-testing/cooldown/statsFit logic and `SpriteBatch` color restore in `finally`.
   - Zero lambdas/method refs.

### Batch 5D — Country Panel Idle Focus + Build Wiring + Main Map Army Bar Palette (`src/v399s9-panel/CountryPanelChrome399s9.java` + `scripts/v399s9_panel.py`)
6. **`CountryPanelChrome399s9.java`** (`drawIdleFocus` ONLY):
   - Reuse the framed gold diamond emblem pattern (`frame(..., DARK_BRASS, DARK)` + `drawFocusDiamond(...)`) on the left when space permits (`size > 2`).
   - Render `"未选择国策"` in bright `GOLD` between the icon and a measured right-aligned `"选择 >"` cue in `BRASS` (falling back to the existing compact arrow if narrow width cannot fit both without truncation).
   - Keep the exact focus hit rect untouched.
7. **`scripts/v399s9_panel.py`**:
   - Add `"src/v399s3-trade/TradeDeskView400.java"` to `SOURCES` so our HOI4-upgraded `TradeDeskView400` compiles into `v399s9` (and its strings are included in `LanguageManager` font glyph collection).
   - In `apply_post_overlay` (or `hoi4_phase_three`): surgically update the muddy brown `<clinit>` colors of `Army379` (`BAND`: `(0.10, 0.09, 0.05, 0.82)` -> HOI4 slate-navy `(0.086, 0.118, 0.149, 0.90)`) and `Command376` (`TAB`: `(0.10, 0.10, 0.09, 0.92)` -> HOI4 slate-steel `(0.106, 0.141, 0.180, 0.94)`, `SUB`: `(0.72, 0.70, 0.64, 1.0)` -> crisp silver `(0.737, 0.776, 0.816, 1.0)`) via exact-anchor `once(...)` replacements in `<clinit>` ONLY (zero register/CFG changes!), so Screenshot 4's bottom army theater bar harmonizes with the HOI4 slate-steel HUD!
