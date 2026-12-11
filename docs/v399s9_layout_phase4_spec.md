# v399s9 Phase 4 — Full-DEX Multi-Resolution UI Layout, Coordinate & Remaining-Panel Polish Spec

Status: **FROZEN (Autonomous Production Run — HOI4 Mobile-First)**

## 0. Hard Invariants

1. Zero `.field` drift on all `Serializable` / vanilla classes vs `v399s8`.
2. Zero synthetic lambdas / method references in all `*399s9*` classes.
3. Zero Dalvik `VerifyError`: ALL modified/new methods must pass `verify_dalvik_regs.py` (`undefined_reg_uses=0, live_after_mismatches=0`).
4. Whole-package `tools/resolve.py` (all 8,237 classes) reports `missing 0`; whole-package font glyph audit reports `0` missing non-ASCII glyphs.
5. Every custom draw method saves `float saved = batch.getPackedColor();` and restores `batch.setPackedColor(saved);` in `finally`.

---

## 1. Mutually Exclusive Implementation Batches

### Batch 4A — `GameUiPolish399s9.java` & `scripts/v399s9_panel.py`
1. **`GameUiPolish399s9.drawViewTabBG`**:
   - Match `Button_View.drawText`'s exact vertical coordinate contract: `int topOff = ImageManager.getImage(Images.top_left2).getHeight();` (clamped `>= 0` and `< btn.getHeight()` when `btn.getHeight() > topOff`, else `0`).
   - Draw the HOI4 steel-brass tab pill at `y = btn.getPosY() + ty + topOff`, `h = Math.max(1, btn.getHeight() - topOff)`, NEVER painting over the top HUD bar above `topOff`!
2. **`scripts/v399s9_panel.py` (`hoi4_phase_three`)**:
   - Upgrade Rule B's `p0`/`p1` write check from naive whole-method scan to **CFG-predecessor reachability check**: only reject a candidate insertion `ins_idx` if an instruction that writes `p0` or `p1` can actually reach `ins_idx` along the method's CFG (ignoring dead-end early-return branches like `if (hideAnimation) { p1 = 0; setVisible(false); return; }` in `Menu_InGame_Build` & all 16 `Menu_InGame_View_*`!).
   - Add `Menu_InGame_ProvinceAction.smali` to Rule A (append `invoke-static/range {p0 .. p3}, GameUiPolish399s9;->drawSliderBarChrome(...)` right after `bg_game_action`'s `Image;->draw2(SpriteBatch;IIIIZZ)V` so the bottom Province Action bar matches the 5 action sliders in HOI4 dark-steel & brass!).
   - Raise Rule B assertion to `>= 120` panels (covering the 107 previous panels + 17 `Build`/`View_*` + `FlagAction_Bot_Right_Right` + `CreateAVassal_Info` + `Menu_InGameWonders`).

### Batch 4B — `CountryPanelTabs399s9.java` & `CountryPanelLive399s9.java`
3. **`CountryPanelTabs399s9.java`**:
   - Fix disappearing tabs on 720p/480p phones when a 2-row spirit strip + politics card exceed the height above the minimap:
   - Reserve `tabH` (`compactTabFloor = max(dp(24), textH + pad)`) + 1 usable body row (`minBodyH = max(dp(48), textH * 2 + pad * 2)`) FIRST whenever `totalAvail >= compactTabFloor + minBodyH + minStatsFloor` (where `minStatsFloor` allows compressing the stats section smoothly down to `Math.max(dp(112), polH_min + spiritH_min)` instead of refusing to show tabs at all!).
   - Keep preferred `32dp` tab height and full `fixedPoliticsHeight()` whenever space fits comfortably.
4. **`CountryPanelLive399s9.java`**:
   - Fix focus badge crossing into the spirit strip when `polH` is compressed:
   - Compute `upperH` and `badgeH` from ONE shared budget `polH` (`int avail = Math.max(0, polH - pad * 2);`): when `avail < upperMin + gap + badgeMin`, split `avail` proportionally (`badgeH = Math.max(0, Math.min(badgeWanted, avail * 38 / 100)); upperH = Math.max(0, avail - badgeH - (badgeH > 0 ? gap : 0));`) and clamp `badgeY + badgeH <= my + polH` strictly!

### Batch 4C — `PartyPanel399s9.java`, `IntelPanel399s9.java`, `SpiritPanel399s9.java`
5. **`PartyPanel399s9.java`**:
   - Size the pie chart more compactly (`Math.min(leftW * 38 / 100, bodyH * 26 / 100)`) and tighten left-column vertical spacing so 5–7 detail lines fit cleanly above the footer buttons.
   - Add left-column detail page/scroll support (`detailOffset` + compact `▲`/`▼` pager buttons or clickable detail area that cycles/scrolls smoothly when wrapped detail lines exceed the visible left detail height, clipped strictly above the footer buttons) so NO drift/history line is ever permanently cut off!
   - Target `dp(40)` footer button height when vertical budget permits (floor `dp(36)`).
6. **`SpiritPanel399s9.java`**:
   - Add right-pane detail scroll support: track `detailScrollLine`, clip the effects/description area between the spirit header block and Close button, and show compact `▲`/`▼` scroll buttons (or tap-to-scroll footer strip next to Close) whenever `wrappedLines.size() > visibleLines`, plus render a subtle right-edge scroll indicator!
   - Target `dp(40)` Close button height when vertical budget permits (floor `dp(36)`).
7. **`IntelPanel399s9.java`**:
   - Fix KPI card label/value overlap at large UI text (32dp): compute `int labelH = Math.round(CFG.TEXT_HEIGHT * labelScale) + Touch399s6b.dp(4);`, start the value band strictly at `valTop = cardY + pad + labelH`, compute `valH = Math.max(1, cardY + cardH - pad - valTop)`, and clamp value font scale so rendered value height never exceeds `valH`!
   - Target `dp(40)` Close button height when vertical budget permits (floor `dp(36)`).

### Batch 4D — `LawLayout400.java`, `ArmyLayout400.java`, `BoardLayout400.java`, `SpiritLayout400s7.java`
8. **`LawLayout400.java`**:
   - In `stack(...)`: clamp the first row's height strictly to `Math.min(rowH, Math.max(1, tableBottom - y))` so an oversized expanded first law row NEVER extends past the table bottom into the footer!
9. **`ArmyLayout400.java`**:
   - Use the actual `rowsFor(...)` row count for BOTH right-column space reservation AND operation button placement (capping displayed operation rows if total height would exceed space above notice bar, never emitting a 4th row over the footer/notice bar!).
10. **`BoardLayout400.java`**:
    - In `addIfVisible(...)`: instead of dropping any row taller than `bodyH` (`y >= top && y + h <= bottom`), intersect `[y, y + h]` with `[top, bottom]` and register the clipped visible hit rectangle `[visTop, visBot]` whenever `visBot - visTop >= Math.min(h, Touch399s6b.dp(24))`!
11. **`SpiritLayout400s7.java`**:
    - In the legacy strip 1-column fallback (around line 245): clamp the icon side strictly to `Math.max(1, Math.min(tile, availableRightWidth))` so the first icon NEVER extends past the strip's right edge!

---

## 2. Revision 4.1 — GPT Review Remediation & Mobile UX Upgrades (All Mandatory)

Every finding and concrete mobile-UX recommendation from the 3 independent `gpt-6.2-sol` review passes must be resolved cleanly:

### Revision 4A — `GameUiPolish399s9.java` & `scripts/v399s9_panel.py`
1. **`GameUiPolish399s9.drawViewTabBG`**:
   - Null-safe HUD height lookup: `Image topImg = ImageManager.getImage(Images.top_left2); int topOff = topImg != null ? Math.max(0, topImg.getHeight()) : 0;` (guarded against null/missing image BEFORE dereferencing!).
   - **No HUD overlap on short tabs**: if `topOff > 0 && h <= topOff`, return immediately (skip custom fill instead of falling back to `topOff = 0` and overdrawing the top HUD bar!).
2. **`GameUiPolish399s9.drawProvinceActionBarChrome(SliderMenu, SpriteBatch, int, int)`**:
   - Dedicated helper matching `Menu_InGame_ProvinceAction.draw`'s exact geometry: width is `Math.min(menu.getWidth(), Math.max(0, ProvinceBox389.right(menu) + CFG.PADDING + 1))` (NEVER stretching across empty map space to the right of the province action buttons!), with identical `CFG.fMOVE_MENU_PERCENTAGE` slide-up animation (`slideY = (int)((float)h * (100f - pct) / 100f)`).
3. **`scripts/v399s9_panel.py` (`hoi4_phase_three`)**:
   - **Rule B full loop-safe CFG reachability**: compute `reach_from_entry` WITHOUT stopping at `ins_idx`, and `can_reach_ins` backward from `ins_idx` (stepping through predecessors of `ins_idx`, so any loop that passes through `ins_idx`, clobbers an argument register, and returns to `ins_idx` is caught!). Reject if ANY instruction in `reach_from_entry ∩ can_reach_ins` writes a forbidden parameter slot.
   - **Rule B register-alias & wide-register safety**: parse `.registers N`, resolve all `p0..p3` and their `v(N-5)..v(N-2)` aliases (since `draw(SpriteBatch, int, int, boolean)` is non-static with 5 parameter slots `p0..p4`, so `p0 = N-5, p1 = N-4, p2 = N-3, p3 = N-2, p4 = N-1`), track BOTH words `(r, r+1)` for every `-wide` / `long` / `double` destination (including `const-wide*`, `move-wide*`, `move-result-wide`, `iget-wide`, `sget-wide`, `aget-wide`, `add-long`/`sub-long`/`mul-long`/`div-long`/`rem-long`/`and-long`/`or-long`/`xor-long`/`shl-long`/`shr-long`/`ushr-long`, `add-double`/`sub-double`/`mul-double`/`div-double`/`rem-double`, `*-to-long`, `*-to-double`, `neg-long`, `not-long`, `neg-double`), reject ANY write to `p0` or `p1`, and reject ANY non-int-preserving write to `p2` or `p3` (only allow `add-int`/`sub-int`/`rsub-int`/`mul-int`/`div-int`/`rem-int`/`and-int`/`or-int`/`xor-int`/`shl-int`/`shr-int`/`ushr-int`/`neg-int`/`not-int`/`const/4`/`const/16`/`const` on `p2`/`p3`, rejecting float/ref/wide writes such as `iget` of `F`/object, `int-to-float`, etc.).
   - **Rule A `Menu_InGame_ProvinceAction`**: hook `drawProvinceActionBarChrome` instead of `drawSliderBarChrome`; explicitly verify receiver provenance (the matched window loads `Images;->bg_game_action` via `ImageManager;->getImage(I)L...Image;` into the receiver register of `Image;->draw2`) AND run the exact same loop-safe CFG parameter-integrity check on `Menu_InGame_ProvinceAction.draw`!
   - **Named Rule B Coverage Assertion**: alongside `len(patched_b) >= 120`, explicitly assert that `Menu_InGame_Build` and ALL 16 `Menu_InGame_View_*` panels (`Army`, `Buildings`, `Development`, `Diseases`, `Economy`, `Goverments`, `GrowthRate`, `Happiness`, `Income`, `Musics`, `Population`, `ProvinceStability`, `ProvinceValue`, `Recruitable`, `Terrain`, `Unrest`) are present in `patched_b`!

### Revision 4B — `CountryPanelTabs399s9.java` & `CountryPanelLive399s9.java`
4. **`CountryPanelTabs399s9.java`**:
   - Compute `minStatsFloor` strictly from BOTH layout minima: `int polMin = CountryPanelLive399s9.minPoliticsHeight();` (at least `dp(56)` so politics card + compact focus badge always stay well above `polH <= 24` draw threshold!) + `spiritMin` (actual spirit strip height for the current civ), floored by `Math.max(Touch399s6b.dp(112), polMin + spiritMin)`.
   - Never compress `statsH` below `minStatsFloor`; ensure `statsH`, tabs, and active body remain strictly synchronized and above the minimap!
5. **`CountryPanelLive399s9.java`**:
   - Export package-private `static int minPoliticsHeight()` (e.g. `Math.max(Touch399s6b.dp(56), CFG.TEXT_HEIGHT + Touch399s6b.dp(30))`) used by `CountryPanelTabs399s9`.
   - On early return (`polH <= 24` or collapsed card), explicitly hide/zero/disable `focus`, `details`, and `deputy` controls (clear bounds/visibility safely without NPE) so NO stale hitboxes or ghost buttons ever survive from a previous frame!
   - Enforce a compact text-fit floor for the focus badge: if `badgeH < Math.max(Touch399s6b.dp(20), Math.round(CFG.TEXT_HEIGHT * 0.65f) + 4)`, hide the badge cleanly instead of drawing clipped/unreadable text, and give remaining `polH` to the upper politics summary!

### Revision 4C — `PartyPanel399s9.java` & `SpiritPanel399s9.java`
6. **`PartyPanel399s9.java`**:
   - **Expand modal vertical utilization** on tall screens (allow modal height up to `Math.min(CFG.GAME_HEIGHT - topSafe - botSafe, Math.max(Touch399s6b.dp(460), (CFG.GAME_HEIGHT * 86) / 100))` instead of cramped fixed cap) so 1080p/720p phones get spacious detail viewing!
   - **Short-screen (`800×480` / tight height) compact header row**: when left-column height is tight, place the support pie chart and ruling-party summary **side-by-side** on ONE compact horizontal row, reserving `>= 5` visible drift/history detail lines cleanly above the footer!
   - **Pager hit target `>= 36dp`** (40dp target / 36dp floor — NO more 22dp tiny buttons!) explicitly budgeted above the footer (or cleanly integrated into the footer row on ultra-short screens) so repeated mobile taps are effortless.
   - **Clipped right-list hitboxes**: intersect right-column `PartyRow` hitboxes strictly with the visible list clip viewport (and ignore/reject taps outside `[listTop, listBot]` so partially clipped rows cannot be tapped outside the viewport!).
7. **`SpiritPanel399s9.java`**:
   - **Clipped left-list hitboxes**: intersect left-column `SpiritRow` hitboxes strictly with `[listTop, listBot]` (reject taps outside the visible list viewport; disable/clip partial rows whose visible slice is `< dp(16)` or clamp their reported clickable range to the visible clip!).
   - **Larger touch targets**: raise detail pager buttons to `dp(40)` target / `dp(36)` floor (matching footer) with a clear visible scroll/page position indicator.

### Revision 4D — `LawLayout400.java` & `SpiritLayout400s7.java`
8. **`LawLayout400.java`**:
   - When `tableH <= 0`, return `0` visible rows in `stack(...)` (never emit a 1px phantom first row!) and keep scroll & hit-registration consistent.
   - In `placeButtons(...)`, bound every button hitbox strictly to the placed row's clamped height AND `tableY + tableH` (`visH = Math.min(rowH, tableBottom - rowY)`), and omit registration when `visH < Math.min(rowH, Touch399s6b.dp(24))` so no button hitbox can EVER bleed past the table bottom into the notice band!
9. **`SpiritLayout400s7.java`**:
   - In legacy 1-column fallback (`w <= 0` or `availableRightWidth <= 0`), skip icon placement completely instead of forcing a `1px` icon past the strip right edge!
