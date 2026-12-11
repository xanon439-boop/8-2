# AoC2 v399s9 Phase 9 Spec: Complete Clicked-In Sub-Menu Visual Overhaul ("点进去的子菜单大换血")

## 1. Objective
Following GPT-6.2 Sol's architectural & visual hierarchy plan, Phase 9 transforms EVERY clicked-in sub-menu across the entire game (150+ vanilla modals, `CampaignWindow`/`OrderMenu`/`DecisionDesk`/`FocusTrees`/`TechView`/`IndustryUi`/`DivisionUi`/`PolicyCards`, our 3 HOI4 sub-panels `PartyPanel399s9`/`IntelPanel399s9`/`SpiritPanel399s9`, `TradeDeskView400` auto-trade ON, and `CombatPanel397q`/`BattleDesk397p`/`Outline340`) using our 5 custom HOI4 dark brushed-steel & antique-brass 9-patch plates while preserving crisp visual hierarchy (riveted metallic plates for titles and discrete primary actions; quiet beveled slate for stacked list rows).

---

## 2. 5th Custom HOI4 Metallic Plate Asset (`hoi4_btn_accept.png`, 10 PNGs Total)
- File already exported at `assets/UI/v399s9_panel/hoi4_btn_accept.png` (`256×64`, deep military forest-emerald brushed steel center, antique brushed brass border, 4 corner rivets enclosed within `20px`).
- Register `HOI4_BTN_ACCEPT("hoi4_btn_accept.png")` in `CountryPanelAssets399s9.Asset`.
- Add `GameUiPolish399s9.drawHoi4AcceptButton(SpriteBatch batch, int x, int y, int w, int h, boolean pressed, boolean enabled)`:
  - `srcEdge = 20`, `dstEdge = 12`, returns `false` when `w <= 24 || h <= 24` or texture missing/invalid.
  - Bounded `[0, 1]` state tints:
    - `!enabled`: `(0.56f, 0.58f, 0.60f, 0.88f)`
    - `pressed`: `(0.74f, 0.78f, 0.76f, 1.0f)`
    - idle enabled: `(1.0f, 1.0f, 1.0f, 1.0f)`
  - Also make `GameUiPolish399s9.drawNinePatchAsset` **zero-allocation** (scalar `int` variables, no `new int[]` per draw call!).

---

## 3. Shared Sub-Menu Painters Overhaul (`GameUiPolish399s9.java` — Batch 9A)

All upgraded painters retain their exact return contract, in-game gate (where present), solid fallback when plate returns `false`, and `finally` packed-color restoration:

1. **`drawModalHeader`** (headers of `CampaignWindow` / `DecisionDesk` / `OrderMenu` / `FocusTrees` / `TechView` / `IndustryUi` / `DivisionUi` / `PolicyCards`):
   - Call `drawDeskHeaderPlate(batch, left, top, w, h)`.
   - If `true`: draw an inset vertical `GOLD` accent bar cleanly inside the plate face (`left + 12`, `top + 6`, `Math.min(3, w - 24)`, `h - 12`, only when `w > 32 && h > 16`) so it never collides with corner rivets; keep right clearance `h` for the title text, and restore packed color before `drawBoundedText(..., PAPER, false)`.
   - If `false`: execute the exact existing solid slate + brass header fallback.
2. **`drawInGameTitleChrome`** (headers of ALL 150+ vanilla clicked-in sub-menus via `SliderMenuTitle`):
   - Call `drawDeskHeaderPlate(batch, x, y, width, h)`.
   - If `true`: draw subtle 1px top `GOLD` highlight inset (`x + 12`, `y`, `width - 24`, `1`) when `active && width > 28` so active window state stays clear.
   - If `false`: execute existing solid `HEADER_BG` + `DARK_BRASS`/`BRASS`/`GOLD` fallback.
3. **`drawPageButtonBG`** (`CampaignWindow$PageButton` tabs & actions across DecisionDesk/FocusTrees/TechView/IndustryUi/DivisionUi/PolicyCards):
   - `caution == true`: call `drawHoi4CloseButton(batch, x, y, w, h, active)`; on `false`, fall back to existing crimson/copper solid rect.
   - `caution == false`: call `drawHoi4SteelButton(batch, x, y, w, h, active, selected, btn.getClickable())`; if `true` and `selected && w > 28`, draw a 2px inset top `GOLD` marker (`x + 12`, `y + 2`, `w - 24`, `2`) cleanly clear of corner rivets! On `false`, fall back to existing solid slate/brass rect.
4. **`drawModalRowBG`** (`OrderMenu` / `AdaptiveUi$Theme.card` rows):
   - Per GPT's visual-density rule: ONLY enabled `"返回"` / `"关闭"` exit buttons use `drawHoi4CloseButton(batch, x, y, w, h, active)` (falling back to crimson `CLOSE_FILL`/`CLOSE_HOVER` if `false`).
   - Ordinary clickable `OrderMenu` rows stay clean, visually quiet beveled HOI4 slate (`STEEL`/`STEEL_LIT`, `DARK_BRASS`/`GOLD` border, 3px left `BRASS`/`GOLD` stripe) so stacked lists never look noisy with repeated rivets; disabled rows keep `LOCKED_*`.
5. **`drawGameButtonBG`** (`Button_Game`, `Button_Game_Accept`, `Button_Game_Decline` in 100+ vanilla sub-menus):
   - `btn instanceof Button_Game_Accept`: call `drawHoi4AcceptButton(batch, x, y, w, h, active, clickable)`; on `false`, fall back to existing solid accept green rect.
   - `btn instanceof Button_Game_Decline`: call `drawHoi4CloseButton(batch, x, y, w, h, active)`; on `false`, fall back to existing solid decline crimson rect.
   - Other `Button_Game`: call `drawHoi4SteelButton(batch, x, y, w, h, active, btn.getIsHovered(), clickable)`; on `false`, fall back to existing solid steel rect.
6. **`drawOptionsButtonBG`** (Pause / Save / Load / Settings standalone buttons):
   - Call `drawHoi4SteelButton(batch, x, y, w, h, active, btn.getIsHovered(), btn.getClickable())`; on `false`, fall back to existing solid steel rect.
7. **`drawNextTurnButtonBG`** (`Button_RTO2`):
   - Call `drawHoi4AcceptButton(batch, x, y, w, h, active, btn.getClickable())`; on `false`, fall back to existing solid green rect.
8. **`drawStatisticsTitleBG`** (Table column headers in Wars/Rankings/Diplomacy/Economy/Peace Conferences):
   - Call `drawDeskCardHeaderPlate(batch, x, y, w, h)`; if `true` and `lit && w > 12`, draw 1px top `GOLD` cue (`x + 6`, `y`, `w - 12`, `1`) to preserve hover/active feedback! On `false`, fall back to existing solid `HEADER_BG` rect.

---

## 4. Clicked-In Sub-Panels Overhaul (`PartyPanel399s9`, `IntelPanel399s9`, `SpiritPanel399s9` — Batch 9B)
- Unify ALL 3 panels' palette constants to HOI4 Slate-Steel (`#101419` / `#141B22` / `#1B242E` / `#293440`), Brushed Brass (`#B89A62` / `#E6C578`), and Military Crimson (`#822D3B` / `#61202C`, retiring old brown-copper `COPPER`!).
- **`PartyPanel399s9.java`**:
  - `HeaderTitle.draw`: use `GameUiPolish399s9.drawDeskHeaderPlate(batch, x, top, w, h)` with solid fallback; keep flag, bounded title, and `本国`/`他国` badge clear of frame edges (`pad >= 8`).
  - Right-column / summary section header strip (if drawn): use `GameUiPolish399s9.drawDeskCardHeaderPlate(...)` with solid fallback.
  - `FixedBtn.draw`: `"关闭"` (`!primary && "关闭".equals(text)`) uses `GameUiPolish399s9.drawHoi4CloseButton(batch, x, y, w, h, active)` with crimson solid fallback and crisp **ivory** text; `"打开该党决议 >"` & `"<"` / `">"` pagers use `GameUiPolish399s9.drawHoi4SteelButton(batch, x, y, w, h, active, getIsHovered(), getClickable())` with compact slate fallback when `<= 24px`.
  - Keep stacked `PartyRow` list rows quiet beveled slate (no rivets on rows!).
- **`IntelPanel399s9.java`**:
  - `HeaderTitle.draw`: use `GameUiPolish399s9.drawDeskHeaderPlate(batch, x, top, w, h)` with solid fallback; preserve flag/title/status badge clearance (cap status badge so title always keeps readable width).
  - KPI card header band (or top accent strip of KPI cards when height allows `> 12px`): use `GameUiPolish399s9.drawDeskCardHeaderPlate(...)` with solid fallback.
  - `CloseBtn.draw`: use `GameUiPolish399s9.drawHoi4CloseButton(batch, x, y, w, h, active)` with crimson solid fallback and crisp **ivory** text.
- **`SpiritPanel399s9.java`**:
  - `HeaderTitle.draw`: use `GameUiPolish399s9.drawDeskHeaderPlate(batch, x, top, w, h)` with solid fallback; cap count badge width (`<= 34%` of header width) so long CJK country names never collapse to zero width!
  - Detail card header strip (right column): use `GameUiPolish399s9.drawDeskCardHeaderPlate(...)` with solid fallback.
  - `FooterButton.draw`: Close button (`this == close`) uses `GameUiPolish399s9.drawHoi4CloseButton(batch, x, y, w, h, active)` with crimson solid fallback and crisp **ivory (`PAPER`)** text (replacing old gold-on-copper!); `<` / `>` pagers use `GameUiPolish399s9.drawHoi4SteelButton(batch, x, y, w, h, active, getIsHovered(), getClickable())` with compact slate fallback.
  - Keep stacked `SpiritRow` list rows quiet beveled slate and preserve partial-row hit geometry & scrolling.

---

## 5. Trade Auto-Trade ON Accept Plate (`TradeDeskView400.java` — Batch 9C)
- In `TradeDeskView400.button(SpriteBatch b, TradeDeskLayout400.Hot h, String text, boolean enabled, boolean on)`:
  - When `!close && on && enabled`, call `GameUiPolish399s9.drawHoi4AcceptButton(b, h.x, h.y, h.w, h.h, down(h), true)`; on `false`, fall back to the existing solid olive-green `frame(...)`.
  - Keep `!on`, disabled, and `close` branches unchanged (preserve all `$` stub inner class names!).

---

## 6. Remaining Hardcoded Sub-Menu Colors (`scripts/v399s9_panel.py` — Batch 9D)
Add clean, strictly idempotent `patch_phase9_submenu_palettes(root)` called right after `patch_phase8_unify_and_hoi4_ux(root)` in `apply(smali, sources)`, using the verified `Color->set(FFFF)` tail-injection helper with full-width `const` float operands (all 3 classes verified to have `.registers >= 5` and 1 single `return-void` exit):
- `CombatPanel397q.<clinit>`:
  - `brass` (`#D9B86C`, a=1.0): `0x3f59999a` (`0.851f` = `0x3f59d9da`), `0x3f38b8b9` (`0.722f`), `0x3ed8d8d9` (`0.424f`), `0x3f800000`
    - Exact `channel/255f` IEEE-754 hex: `0xD9/255 = 0.8509804f (0x3f59d9da)`, `0xB8/255 = 0.72156864f (0x3f38b8b9)`, `0x6C/255 = 0.42352942f (0x3ed8d8d9)`, `1.0f (0x3f800000)`
  - `dark` (`#101419`, a=1.0): `0x3d808081`, `0x3da0a0a1`, `0x3dc8c8c9`, `0x3f800000`
  - `edge` (`#4A5B6C`, a=1.0): `0x3e949495`, `0x3eb6b6b7`, `0x3ed8d8d9`, `0x3f800000`
  - `steel` (`#1B242E`, a=1.0): `0x3dd8d8d9`, `0x3e109091`, `0x3e38b8b9`, `0x3f800000`
- `BattleDesk397p.<clinit>`:
  - `rail` (`#141B22`, a=1.0): `0x3da0a0a1`, `0x3dd8d8d9`, `0x3e088889`, `0x3f800000`
- `Outline340.<clinit>`:
  - `IDLE` (`#1B242E`, a=0.95): `0x3dd8d8d9`, `0x3e109091`, `0x3e38b8b9`, `0x3f733333`

---

## 7. Parallel Implementation Batches (Strictly Mutually Exclusive)

| Batch | Allowed Files | Model |
|---|---|---|
| **9A** | `src/v399s9-panel/CountryPanelAssets399s9.java`, `src/v399s9-panel/GameUiPolish399s9.java` | `gpt-6.2-sol` |
| **9B** | `src/v399s9-panel/PartyPanel399s9.java`, `src/v399s9-panel/IntelPanel399s9.java`, `src/v399s9-panel/SpiritPanel399s9.java` | `gpt-6.2-sol` |
| **9C** | `src/v399s3-trade/TradeDeskView400.java` | `gpt-6.2-sol` |
| **9D** | `scripts/v399s9_panel.py` | `gpt-6.2-sol` |
