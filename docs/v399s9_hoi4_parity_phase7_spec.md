# AoC2 v399s9 Phase 7 Spec: HOI4 Button Parity, Entry Cleanup & Custom HOI4 UI Plates

## 1. Objective
1. Align the main top HOI4 command bar and in-desk department tab strip to **authentic HOI4 muscle-memory order** (10 tabs), exposing **决议 (Decisions)** and **陆军 (Army/Recruit)** directly at the top bar instead of burying them inside submenus.
2. Eliminate top-bar button ambiguity by renaming `Menu_InGame` element 8 (Diplomatic Map Mode toggle) from `"外交"` to `"外交图"` so it no longer collides visually with the Diplomacy Desk `"外交"` button right below it.
3. Align `BoardLayout400` footer quick-jump order to follow the same HOI4 left-to-right order (`国策 | 科研 | 外交 | 贸易 | 生产 | 陆军`), keeping label and action arrays paired.
4. Wire 4 newly authored custom HOI4 dark slate-steel & brushed brass UI plate textures (bundled under `assets/UI/v399s9_panel/`) via 9-patch rendering with automatic solid-color fallback and strict `SpriteBatch` color preservation across all 5 full-screen desks (`Board400`, `TradeDeskView400`, `DipView400`, `LawView400`, `ArmyView400`).

---

## 2. Custom HOI4 UI Plate Assets & 9-Patch Contract

All 4 new PNGs already exist in `assets/UI/v399s9_panel/` (making 9 PNGs total in that folder):

| Enum (`CountryPanelAssets399s9.Asset`) | Filename | Dimensions | `srcEdge` (px) | `dstEdge` (px) | Purpose |
|---|---|---:|---:|---:|---|
| `DESK_HEADER_PLATE` | `desk_header_plate.png` | `512×64` | `16` | `12` | Full-screen desk top header strip background |
| `DESK_CARD_HEADER` | `desk_card_header.png` | `512×48` | `8` | `6` | Unclipped desk card header strip (`Board400` cards, `TradeDeskView400` table/card headers) |
| `HOI4_BTN_STEEL` | `hoi4_btn_steel.png` | `256×64` | `16` | `12` | Beveled dark slate-steel & brass command/action/tab buttons (when unclipped & `w > 24 && h > 24`) |
| `HOI4_BTN_CLOSE` | `hoi4_btn_close.png` | `128×64` | `16` | `12` | Military crimson-burgundy close button (`关闭`) across all 5 desks |

### Rendering Invariants (in `GameUiPolish399s9`)
- Add 4 public static helpers in `GameUiPolish399s9`:
  1. `public static boolean drawDeskHeaderPlate(SpriteBatch batch, int x, int y, int w, int h)`
     - Draws `DESK_HEADER_PLATE` with `srcEdge=16, dstEdge=12`, tint `(1f, 1f, 1f, 1f)`.
  2. `public static boolean drawDeskCardHeaderPlate(SpriteBatch batch, int x, int y, int w, int h)`
     - Draws `DESK_CARD_HEADER` with `srcEdge=8, dstEdge=6`, tint `(1f, 1f, 1f, 1f)`.
  3. `public static boolean drawHoi4SteelButton(SpriteBatch batch, int x, int y, int w, int h, boolean pressed, boolean active, boolean enabled)`
     - Draws `HOI4_BTN_STEEL` with `srcEdge=16, dstEdge=12` and state tint:
       - `!enabled`: `(0.62f, 0.64f, 0.68f, 0.90f)` (muted steel)
       - `pressed`: `(0.78f, 0.80f, 0.84f, 1.0f)` (depressed steel)
       - `active`: `(1.12f, 1.04f, 0.88f, 1.0f)` (warm illuminated brass/steel — clamp RGB to `<= 1.0f`, i.e., `(1.0f, 0.94f, 0.80f, 1.0f)` or `(1.0f, 0.96f, 0.86f, 1.0f)` since LibGDX `SpriteBatch.setColor` clamps to `[0, 1]`!)
         - Use exact `[0,1]` tints so no channel clips unexpectedly:
           - `active` (unpressed): `(1.0f, 0.96f, 0.86f, 1.0f)`
           - `normal` (enabled, idle): `(0.92f, 0.94f, 0.98f, 1.0f)`
           - `pressed`: `(0.74f, 0.78f, 0.84f, 1.0f)`
           - `!enabled`: `(0.56f, 0.58f, 0.62f, 0.88f)`
  4. `public static boolean drawHoi4CloseButton(SpriteBatch batch, int x, int y, int w, int h, boolean pressed)`
     - Draws `HOI4_BTN_CLOSE` with `srcEdge=16, dstEdge=12` and state tint:
       - `pressed`: `(0.76f, 0.72f, 0.74f, 1.0f)`
       - `idle`: `(1.0f, 1.0f, 1.0f, 1.0f)`
- **Shared internal 9-patch renderer** (`drawNinePatchAsset`):
  - Exact same LibGDX Y-down `-dyEnd` formula as `CountryPanelChrome399s9.drawNinePatch`:
    `batch.draw(tex, dx, (float) -dyEnd, dw, dh, sx, sy, sxEnd - sx, syEnd - sy, false, false);`
  - Guard conditions (return `false` so caller runs solid-color fallback cleanly):
    - `batch == null || !batch.isDrawing()`
    - `w <= dstEdge * 2 || h <= dstEdge * 2` (prevents squashing or corner overlap on tiny widgets!)
    - `tex == null || tex.getWidth() <= srcEdge * 2 || tex.getHeight() <= srcEdge * 2`
  - Save `float saved = batch.getPackedColor();` before `setColor(...)` and ALWAYS restore `batch.setPackedColor(saved);` in `finally`.
  - Wrap texture lookup/draw in `catch (Throwable ignored) { return false; }` so missing assets or test stubs NEVER crash.
- **No corner jumping on clipped scrolling (`Board400`)**:
  - In `Board400.drawCards`, card header (`desk_card_header`) and card action button (`hoi4_btn_steel`) ONLY call the 9-patch texture helper when unclipped (`cy == fullY && ch == fullH`). When partially scrolled past `l.bodyY` or `bodyBottom`, fall back directly to the existing clipped `rect`/`frame` path!
  - When a 9-patch call returns `true`, skip drawing the old `frame(...)` solid fill + border underneath it (keep active 2dp gold top accent bar on active tabs if helpful for crisp active-tab affordance).
- **Top bar (`CommandHud326.tab`) stays flat dark steel + brass trim**:
  - Per GPT recommendation, do NOT put riveted 9-patch textures onto the 10 narrow top-bar tabs (`CommandHud326.tab`). Keep crisp flat dark steel + brass active bar so 2-character labels stay ultra-legible.

---

## 3. Authentic HOI4 Top Command Bar (10 Tabs)

### Exact Tab Order & Action Codes (`Ops330`)
| Index | Label | Action Code | Icon (`Ops330.icon`) | Target (`MapRail.apply` / `Dept314.open` / `Dept397y.switchTo`) |
|---:|---|---:|---|---|
| `0` | `政治` | `0xa` (10) | `Images.hre_crown` | `DomesticDesk.open()` |
| `1` | `决议` | `0x12` (18) | `Images.diplo_message` | `DecisionDesk.open()` |
| `2` | `国策` | `0x10` (16) | `Images.rank` | `FocusTrees.open()` |
| `3` | `科研` | `0xb` (11) | `Images.research` | `TechView.open()` |
| `4` | `外交` | `0xc` (12) | `Images.diplo_alliance` | `Dept314.diplomacy(civ)` |
| `5` | `贸易` | `0x11` (17) | `Images.diplo_trade` | `CommandHud326.trade()` |
| `6` | `建设` | `0xd` (13) | `Images.b_workshop` | `Top397w.buildTab()` |
| `7` | `生产` | `0x1` (1) | `Images.b_supply` | `Top397w.productionTab()` (or `Dept397y` production branch) |
| `8` | `陆军` | `0x13` (19) | `Images.diplo_army` | `if (!ArmyDesk400.openPool())` fallback to `:pswitch_1d` (`DivisionUi.open`) |
| `9` | `海军` | `0x2` (2) | `Images.port_ico` | `FleetDesk.ready()` -> `Naval338.open()` |

### Complete Smali & Java Migration Matrix (ALL Verified Callers)
1. **`Ops330.smali`** (via `scripts/v399s9_panel.py`):
   - `labels()`: 10-element `String[]`: `{"政治", "决议", "国策", "科研", "外交", "贸易", "建设", "生产", "陆军", "海军"}` (`.registers 10`, `filled-new-array/range {v0 .. v9}`).
   - `actions()`: 10-element `int[]`: `{0xa, 0x12, 0x10, 0xb, 0xc, 0x11, 0xd, 0x1, 0x13, 0x2}`.
   - `icon(String)`: add `"决议"` -> `Images.diplo_message` and `"陆军"` -> `Images.diplo_army` (keep `"征兵"` -> `Images.diplo_army` for compatibility).
2. **`Dept314.smali`** (via `scripts/v399s9_panel.py`):
   - `open(I)`:
     - Keep `0x10` -> `FocusTrees.open()`, `0x11` -> `CommandHud326.trade()`.
     - Add `0x12` -> `DecisionDesk.open()`, jump to `:goto_43`.
     - Add `0x13` -> `invoke-static {}, ArmyDesk400;->openPool()Z`, `move-result v1`; if `v1 != 0` jump to `:goto_43`, else set `v1 = 0` and jump to `:pswitch_1d` (`DivisionUi.open` fallback!). Note: verify `v1` is `0` before `:pswitch_1d` because `:pswitch_1d` passes `v1` as arg 0 (`mode=0`) to `DivisionUi.open(III)`!
3. **`Dept397y.smali`** (via `scripts/v399s9_panel.py`):
   - `at(II)`: `mul-int/lit8 p1, p1, 0x8` -> `0xa`, `div-int/lit8 v0, v0, 0x8` -> `0xa`. (Verified 0 pixel mismatches against `title` across all widths `10..1500` and pads `1..3`.)
   - `title(...)`: `const/16 v13, 0x8` -> `0xa`, `mul-int/lit8 v2, v2, 0x8` -> `0xa`, `mul-int/lit8 v3, v15, 0x7` -> `0x9`.
   - `tab(SliderMenu)`:
     - `FocusTrees$Panel` -> `0x2` (unchanged)
     - `TechView$Panel` -> `0x3` (unchanged)
     - `IndustryUi$Panel` stock/production (`0x5`) -> `0x7` (all 3 occurrences in `tab`: `const/4 v2, 0x5` -> `0x7`, `const/4 v1, 0x5` -> `0x7`, `const/4 v1, 0x5` -> `0x7`)
     - `IndustryUi$Panel` build (`0x4`) -> `0x6` (`const/4 v1, 0x4` -> `0x6`)
   - `switchTo(SliderMenu, int)`:
     - Production branch: `const/4 p0, 0x5` -> `0x7`
     - Navy branch: `const/4 p0, 0x7` -> `0x9`
4. **`Dept397y.mark(I)` callers** (via `scripts/v399s9_panel.py`):
   - `DomesticDesk.smali`: stays `0x0` (政治).
   - `Vol340.smali`: `const/4 v0, 0x1` before `Dept397y;->mark(I)V` -> `const/4 v0, 0x4` (外交).
   - `FleetDesk.smali`: `const/4 v0, 0x7` before `Dept397y;->mark(I)V` -> `const/4 v0, 0x9` (海军).
   - `Naval338.smali`: `const/4 v0, 0x7` before `Dept397y;->mark(I)V` -> `const/4 v0, 0x9` (海军).
5. **`Touch399s6b.java`** (`src/v399s6b/touch/Touch399s6b.java`):
   - `strip(int total, int original, int pad)`:
     ```java
     int need = 10 * touch() + 9 * pad;
     int cap = total * 9 / 10;
     return Math.min(cap, Math.max(original, need));
     ```
     Ensures `cap` is strictly enforced on the outside so the panel title always retains at least 10% width!
6. **`Menu_InGame.smali`** (via `scripts/v399s9_panel.py`):
   - Element 8 top-bar button (Diplomatic Map Mode toggle): replace `CFG.langManager.get("Diplomacy")` text assignment with `"外交图"` (exact match on the `getMenuElement(0x8)` -> `const-string v2, "Diplomacy"` -> `LanguageManager;->get` -> `setText` sequence). Verified all 3 characters (`外`, `交`, `图`) exist in base font.
7. **`BoardLayout400.java`** (`src/v399s6d-board/BoardLayout400.java`):
   - Reorder `QUICK_LABELS` and `QUICK_ACTIONS` together in HOI4 order:
     - `QUICK_LABELS = {"国策", "科研", "外交", "贸易", "生产", "陆军"}`
     - `QUICK_ACTIONS = {BoardData400.ACT_FOCUS, BoardData400.ACT_TECH, BoardData400.ACT_DIP, BoardData400.ACT_TRADE, BoardData400.ACT_PRODUCTION, BoardData400.ACT_ARMY}`

---

## 4. Parallel Implementation Batches (Strictly Mutually Exclusive)

| Batch | Allowed Files | Model |
|---|---|---|
| **7A** | `src/v399s9-panel/CountryPanelAssets399s9.java`, `src/v399s9-panel/GameUiPolish399s9.java` | `gpt-6.2-sol` |
| **7B** | `src/v399s6d-board/BoardLayout400.java`, `src/v399s6j-perf/Board400.java`, `src/v399s3-trade/TradeDeskView400.java` | `gpt-6.2-sol` |
| **7C** | `src/v399s6j-perf/DipView400.java`, `src/v399s6j-perf/LawView400.java`, `src/v399s6c-army/ArmyView400.java` | `gpt-6.2-sol` |
| **7D** | `scripts/v399s9_panel.py`, `src/v399s6b/touch/Touch399s6b.java` | `gpt-6.2-sol` |

---

## 5. Verification & Acceptance Criteria
- `build_and_verify_v399s9.py`: javac + dx + smali patch + dex merge + Phase 7 hook assertions PASS, 0 lambdas, 0 `Serializable` field drift vs v399s8.
- `verify_dalvik_regs.py`: 0 undefined-register / live-out errors across all patched & generated classes.
- `full_dex_audit.py`: `resolve.py` `missing=0` across all 8,238+ DEX classes; 0 missing font glyphs across all patched strings (`决议`, `陆军`, `外交图`, etc.).
- Independent `gpt-6.2-sol` `codex_verify` (`mode="review"`) across ALL modified Java & Python files returns **PASS** with zero unresolved Blocker/Major findings.
- `package_v399s9.py`: bundles all 9 PNGs under `assets/UI/v399s9_panel/` into `release/v399s9/AoC2_v399s9_DEX补丁.zip`, pushed to `xanon439-boop/8-2` (`codex/v399s9-panel-redesign`) with verified remote `SHA256SUMS.txt`.
