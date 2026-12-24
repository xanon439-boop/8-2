# AoC2 v399s9 Phase 8 Spec: Whole-Game Master Palette Unification, Remaining Button Families & HOI4 Top-Bar Operation Logic

## 1. Objective
Following GPT-6.2 Sol's architectural review, Phase 8 closes the remaining visual and interaction gaps across the entire DEX:
1. **Master Palette Unification (Pillar 1)**: Upgrade `ShellSkin327` (which controls 16 core mod subsystems + load-time LUT grading of 40+ vanilla shell PNGs), `Hud390.PANEL`, `Army378`, `Army378Detail`, `AssignBar400`, and `GameUiPolish399s9` from legacy muddy olive-green / brown-khaki to one 100% consistent **HOI4 Slate-Steel & Brushed Brass** palette.
2. **Remaining Vanilla In-Game Button Families & Panel Chrome (Pillar 2)**: Unify the remaining 600+ in-game references across 8 vanilla button families (`Button_Statistics` + its 4 inheriting subclasses, `Button_Statistics_Title`, `Button_Build` + `Button_Build_Building`, `Button_Build_Building_Destroy`, `Button_Diplomacy_MessageAlliance`, `Button_Diplomacy_Demand`, `Button_Diplomacy_Demands`, `Button_NS_Opinion`, `Button_Game_Checkbox`) plus `Menu_InGame_FlagAction_Bot_Right_Right` (all strictly gated on `isInGameChromeActive()`).
3. **HOI4 Top-Bar Operation Logic (Pillar 3)**: Eliminate dead/duplicate clicks on the top HUD bar:
   - **Manpower (`ManpowerSupport$ManpowerTop`)**: tapping shows a live Manpower/Conscription breakdown + 3 distinct 1-tap HOI4 shortcuts (`调整征兵法案`, `管理集团军与兵池`, `打开政治总览`).
   - **Stability & War Support (`Top397w.click`)**: replace the dead-end empty `OrderMenu` with the exact full breakdown + 3 distinct 1-tap HOI4 shortcuts (`打开政治总览`, `打开国家决议`, and Stability → `查看执政党与政局` / War Support → `法案与动员`).
   - **Diplomacy Points (slot `3`, unconditionally `Menu_InGame$10`)**: open the Diplomacy Desk (`Dept314.open(0xc)`) instead of duplicating Case 8 (`外交图` diplomatic map mode), cleanly consuming blocked/spectator taps without accidentally toggling map mode. Keep Case 7 (Flag/Options/Save) and Case 8 (`外交图`) intact.

---

## 2. Exact Master Palette Specification (Pillar 1)

### 2.1 `ShellSkin327.smali`
- `RAMPS[0]` (dark slate-steel shell LUT):
  - `0x101413` → `0x0e1318`
  - `0x2c3532` → `0x1b242e`
  - `0x555e57` → `0x3a4856`
  - `0xa6aa99` → `0x8e9ba8`
  - `0xe2dfcf` → `0xe6eaf0`
- `RAMPS[1]` (brushed brass highlight LUT):
  - `0x211f18` → `0x1a212a`
  - `0x534d35` → `0x3b3526`
  - `0x746746` → `0x7d673e`
  - `0xa99660` → `0xb89a62`
  - `0xd3bf88` → `0xe6c578`
- Named `tone` methods (leave `ink` = `0x292a24` and `sheet` = `0xdfd8c4` UNCHANGED for `EventPaper282` newspaper):
  - `panel`: `0x1e2523` → `0x141b22`
  - `row`: `0x2c3532` → `0x1e2833`
  - `alt`: `0x343e39` → `0x24303c`
  - `active`: `0x534d35` → `0x2b3b4b`
  - `edge`: `0x646958` → `0x4a5b6c`
  - `gold`: `0xc7b37b` → `0xd9b86c`
  - `text`: `0xede9da` → `0xf1eee6`
  - `muted`: `0xb4b7a9` → `0xb0bcc8`

### 2.2 `Hud390.smali`, `Army378.smali`, `Army378Detail.smali` (exact IEEE-754 hex via `const` — NEVER `const/high16` for low-bit floats!)
- `Hud390.PANEL` (`#141B22`, alpha `1.0f`):
  - `r = 0.078431375f` (`0x3da0a0a1`), `g = 0.105882354f` (`0x3dd8d8d9`), `b = 0.13333334f` (`0x3e088889`), `a = 1.0f` (`0x3f800000`).
- `Army378.<clinit>`:
  - `BTN` (`#1B242E`, alpha `0.94f`): `r = 0.105882354f (0x3dd8d8d9)`, `g = 0.14117648f (0x3e109091)`, `b = 0.18039216f (0x3e38b8b9)`, `a = 0.94f (0x3f70a3d7)`.
  - `BTN_ON` (`#2B3B4B`, alpha `0.97f`): `r = 0.16862746f (0x3e2cadad)`, `g = 0.23137255f (0x3e6ceced)`, `b = 0.29411766f (0x3e969697)`, `a = 0.97f (0x3f7851ec)`.
  - `EDGE` (`#B89A62`, alpha `0.95f`): `r = 0.72156864f (0x3f38b8b9)`, `g = 0.6039216f (0x3f1a9a9b)`, `b = 0.38431373f (0x3ec4c4c5)`, `a = 0.95f (0x3f733333)`.
- `Army378Detail.<clinit>` (keep `GOLD`, `DIM`, `GOOD`, `LOW` unchanged; patch `BG`, `HEAD`, `ROW`, `TRACK`):
  - `BG` (`#101419`, alpha `0.94f`): `r = 0.0627451f (0x3d808081)`, `g = 0.078431375f (0x3da0a0a1)`, `b = 0.09803922f (0x3dc8c8c9)`, `a = 0.94f (0x3f70a3d7)`.
  - `HEAD` (`#24313D`, alpha `0.97f`): `r = 0.14117648f (0x3e109091)`, `g = 0.19215687f (0x3e44c4c5)`, `b = 0.23921569f (0x3e74f4f5)`, `a = 0.97f (0x3f7851ec)`.
  - `ROW` (`#1B242E`, alpha `0.95f`): `r = 0.105882354f (0x3dd8d8d9)`, `g = 0.14117648f (0x3e109091)`, `b = 0.18039216f (0x3e38b8b9)`, `a = 0.95f (0x3f733333)`.
  - `TRACK` (`#293440`, alpha `1.0f`): `r = 0.16078432f (0x3e24a4a5)`, `g = 0.20392157f (0x3e50d0d1)`, `b = 0.2509804f (0x3e808081)`, `a = 1.0f (0x3f800000)`.
  - Note: in `Army378.<clinit>` and `Army378Detail.<clinit>`, prefer replacing each targeted `Color.<init>(FFFF)` with exact `Color.set(FFFF)` or cleanly rewriting only those field initializations with full-width `const` (zero register reuse corruption on untouched fields like `GOLD`/`DIM`/`GOOD`/`LOW`!).

### 2.3 `AssignBar400.java` (`ensureColors()`)
- Keep `EDGE`, `TEXT`, `GOLD`, and original alpha values (`0.94f`, `0.96f`, `0.96f`) + state precedence:
  - `BTN = new Color(0.106f, 0.141f, 0.180f, 0.94f);` (`#1B242E`)
  - `BTN_DOWN = new Color(0.161f, 0.204f, 0.251f, 0.96f);` (`#293440`)
  - `TAB_ON = new Color(0.169f, 0.231f, 0.294f, 0.96f);` (`#2B3B4B`)

### 2.4 `GameUiPolish399s9.java` Palette Harmonization
- `TAB_IDLE = new Color(0.063f, 0.078f, 0.098f, 1f);` (`#101419`)
- `STEEL = new Color(0.086f, 0.118f, 0.149f, 1f);` (`#161E26`)
- `STEEL_ALT = new Color(0.114f, 0.153f, 0.196f, 1f);` (`#1D2732` — alternating statistics table row)
- `STEEL_LIT = new Color(0.125f, 0.169f, 0.212f, 1f);` (`#202B36`)
- `STEEL_HOVER = new Color(0.165f, 0.220f, 0.275f, 1f);` (`#2A3846`)
- `HEADER_BG = new Color(0.078f, 0.106f, 0.133f, 0.96f);` (`#141B22`, preserving `0.96f` alpha)
- Preserve `ACCEPT_FILL`, `ACCEPT_FILL_LIT`, `DECLINE_FILL`, `NEXT_TURN_FILL`, `NEXT_TURN_FILL_LIT`, `COPPER_*`, `LOCKED_*`, `BRASS`, `DARK_BRASS`, `GOLD`, `PAPER`.

---

## 3. Remaining Vanilla In-Game Button Families & Panel Chrome (Pillar 2)

All 5 new boolean-returning methods in `GameUiPolish399s9` MUST gate on `if (!isInGameChromeActive() || btn == null || batch == null || !batch.isDrawing()) return false;` and restore `batch.getPackedColor()` in `finally`:

1. `public static boolean drawStatisticsRowBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active, boolean altRow)`
   - Hooked in `Button_Statistics.drawButtonBG` (passes `iget-boolean v0, p0, Button_Statistics;->row:Z`). Covers `Button_Statistics` + inheriting subclasses `Button_Statistics_Flag`, `Flag_Clip`, `Flag_Clip_ProvinceID`, `Total`.
   - Draws HOI4 alternating dark slate row (`altRow ? STEEL_ALT : STEEL`, or `STEEL_LIT` when `active || hovered`, `LOCKED_FILL` when `!clickable`), subtle `DARK_BRASS` bottom divider, and 2px left `GOLD` accent when `active || hovered`.
2. `public static boolean drawStatisticsTitleBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`
   - Hooked in `Button_Statistics_Title.drawButtonBG`.
   - Draws `HEADER_BG` fill, `DARK_BRASS` outer edge, 1px top `active || hovered ? GOLD : BRASS`, and 1px bottom `BRASS`.
3. `public static boolean drawBuildCardBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active, boolean destroy)`
   - Hooked in `Button_Build.drawButtonBG` (`destroy=false`, also covers `Button_Build_Building`) and `Button_Build_Building_Destroy.drawButtonBG` (`destroy=true`).
   - When `destroy`: dark crimson-tinted card (`lit ? COPPER_HOVER : COPPER_FILL`, edge `COPPER_EDGE`, 3px left `COPPER_EDGE`). When build: `STEEL`/`STEEL_LIT` card, `DARK_BRASS`/`BRASS` edge, 3px left `GOLD`/`BRASS` accent (`LOCKED_*` when `!clickable`).
4. `public static boolean drawInGameDiplomacyRowBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`
   - Hooked in `Button_Diplomacy_MessageAlliance.drawButtonBG`, `Button_Diplomacy_Demand.drawButtonBG`, `Button_Diplomacy_Demands.drawButtonBG`, `Button_NS_Opinion.drawButtonBG`.
   - Draws HOI4 slate-steel row with `DARK_BRASS` border, `lit ? STEEL_LIT : STEEL` fill (`LOCKED_FILL` when `!clickable`), and 2px left `GOLD` (`LOCKED_STRIPE` when `!clickable`) bar.
5. `public static boolean drawCheckboxButtonBG(MenuElement btn, SpriteBatch batch, int tx, int ty, boolean active)`
   - Hooked in `Button_Game_Checkbox.drawButtonBG`.
   - Reads `boolean checked = (btn instanceof Button) && ((Button) btn).getCheckboxState();`
   - Draws HOI4 slate-steel button (`lit ? STEEL_LIT : STEEL`, `lit ? GOLD : DARK_BRASS` edge, 2px top `checked ? GOLD : BRASS`), PLUS a crisp square checkbox badge on the right side (`boxSize = Math.min(h - 8, Math.max(10, h / 2))`, inset `6px` from right): brass border, dark recessed interior, and when `checked` fills inner square with `GOLD` (so ON/OFF state is crystal clear!).
6. `Menu_InGame_FlagAction_Bot_Right_Right.smali`:
   - Replace legacy `Images.new_game_top_edge` `draw2` call in `draw(SpriteBatch, int, int, boolean)` with `GameUiPolish399s9.drawLegacyPanelChromeTight(p0, p1, p2, p3)` (zero local register clobber, exact same pattern as `Menu_InGame_FlagAction_Bot`).

---

## 4. Authentic HOI4 Top-Bar Operation Logic (Pillar 3)

1. **`GameUiPolish399s9.openMetricShortcutMenu(String summary, boolean isStability)`**:
   - Replaces the dead-end `OrderMenu.show(summary, Collections.emptyList(), null, null)` in `Top397w.click(SliderMenu, int)`.
   - Displays `summary` as the header (preserving 100% of existing Stability/War Support breakdown text!) and passes a 3-item `List<String>` with a **Java 7 anonymous `OrderMenu$Pick`** (NO lambdas!):
     - `isStability == true`:
       - `0`: `"打开政治总览"` → `Board400.openPolitics()` (fallback `DomesticDesk.open()` if false)
       - `1`: `"打开国家决议"` → `DecisionDesk.open()`
       - `2`: `"查看执政党与政局"` → `PartyPanel399s9.open(FrontRoster.country())`
     - `isStability == false` (War Support):
       - `0`: `"打开政治总览"` → `Board400.openPolitics()` (fallback `DomesticDesk.open()` if false)
       - `1`: `"打开国家决议"` → `DecisionDesk.open()`
       - `2`: `"法案与动员"` → `LawDesk400.openLaws()`
   - Verified: `OrderMenu.lambda$show$0` calls `OrderMenu.close()` BEFORE invoking `Pick.choose(int)`, so newly opened desks are never closed by `OrderMenu` cleanup.

2. **`GameUiPolish399s9.handleTopBarClick(SliderMenu menu, int elementId)`**:
   - Hooked in `Menu_InGame.actionElement(I)V` right after `IndustryUi.click(p0, p1)` (before `packed-switch`).
   - Guard: `if (menu == null || elementId < 0 || elementId >= menu.getMenuElementsSize()) return false;`
   - `MenuElement el = menu.getMenuElement(elementId);`
   - **Branch 1 — Manpower (`el instanceof ManpowerSupport$ManpowerTop`)**:
     - Always return `true` (consumes the tap even when blocked/spectator/not visible so it never leaks to switch).
     - Only open menu if `el.getVisible() && !CFG.SPECTATOR_MODE && DivisionTouch.inputReady() && CFG.game != null`.
     - Get `Civilization civ = CFG.game.getCurrentCiv();` (and `civId = FrontRoster.country()`). If `civ == null || civId <= 0`, return `true`.
     - Build concise HOI4 Manpower summary string:
       - `int avail = ManpowerSupport.available(civ);`
       - `int lawIdx = ManpowerSupport.law(civ);`
       - `String lawName = (ManpowerSupport.LAWS != null && lawIdx >= 0 && lawIdx < ManpowerSupport.LAWS.length) ? ManpowerSupport.LAWS[lawIdx] : "";`
       - `long dep = ManpowerSupport.deployed(civ);`
       - `String title = "人力概览 · 可用 " + ManpowerSupport.fmt(avail) + " · 已部署 " + ManpowerSupport.fmt(dep) + (lawName.isEmpty() ? "" : " · " + lawName);`
     - Show `OrderMenu.show(title, items, pick, null)` with 3 distinct 1-tap HOI4 shortcuts (Java 7 anonymous `OrderMenu$Pick`, NO lambdas!):
       - `0`: `"调整征兵法案"` → `LawDesk400.openLaws()`
       - `1`: `"管理集团军与兵池"` → `if (!ArmyDesk400.openPool()) Dept314.open(0xf);`
       - `2`: `"打开政治总览"` → `if (!Board400.openPolitics()) DomesticDesk.open();`
   - **Branch 2 — Diplomacy Points (`elementId == 3 && menu instanceof Menu_InGame`)**:
     - Always return `true` (never falls through to duplicate Case 8 Diplomatic Map Mode toggle!).
     - Only open Diplomacy Desk if `el != null && el.getVisible() && !CFG.SPECTATOR_MODE && DivisionTouch.inputReady() && FrontRoster.country() > 0`:
       - Call `Dept314.open(0xc);` (opens Diplomacy Desk for current player).
   - Otherwise return `false`.

---

## 5. Parallel Implementation Batches (Strictly Mutually Exclusive)

| Batch | Allowed Files | Model |
|---|---|---|
| **8A** | `src/v399s6g-editor/AssignBar400.java`, `src/v399s9-panel/GameUiPolish399s9.java` | `gpt-6.2-sol` |
| **8B** | `scripts/v399s9_panel.py` | `gpt-6.2-sol` |

---

## 6. Verification & Acceptance Criteria
- `build_and_verify_v399s9.py`: javac + dx + smali patch + dex merge + Phase 8 hook assertions PASS, 0 lambdas, 0 `Serializable` field drift vs v399s8.
- `verify_dalvik_regs.py`: 0 undefined-register / live-out errors across all modified/new methods.
- `full_dex_audit.py`: `resolve.py` `missing=0` across all 8,238+ classes; 0 missing font glyphs across all new Chinese strings (`打开政治总览`, `打开国家决议`, `查看执政党与政局`, `法案与动员`, `人力概览`, `调整征兵法案`, `管理集团军与兵池`, etc.).
- Independent `gpt-6.2-sol` `codex_verify` (`mode="review"`) across ALL modified Java & Python files returns **PASS**.
- Package updated ZIP (with all 9 PNGs), push to `xanon439-boop/8-2` (`codex/v399s9-panel-redesign`), and verify remote `release/v399s9/SHA256SUMS.txt`.
