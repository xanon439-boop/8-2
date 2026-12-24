# Phase 24 & 25 Spec: Province Action Priority & Focus/Research Double-Tap Direct Start

## Constraints
- Built directly atop `v399s9d` + Phases 10–23 & 26.
- Zero `actionElement(I)` index changes, zero new fields on any game/`Serializable` class, zero Java lambdas, zero missing Chinese glyphs.
- Every smali patch in `scripts/v399s9_panel.py` MUST be label-independent and idempotent.

## Batch 25A: `src/v399s9-panel/GameUiPolish399s9.java`
Add 3 public static helpers (using private static timestamp/id fields inside `GameUiPolish399s9` only):
1. `public static boolean checkFocusDoubleTap(String prevSelectedId, String tappedId)`
   - If `tappedId == null`, clear `lastFocusTapId = null` and return `false`.
   - `long now = System.currentTimeMillis();`
   - If `prevSelectedId != null && prevSelectedId.equals(tappedId) && tappedId.equals(lastFocusTapId) && (now - lastFocusTapMs) >= 0L && (now - lastFocusTapMs) <= 450L`:
     - Clear `lastFocusTapId = null; lastFocusTapMs = 0L;` and return `true`.
   - Otherwise set `lastFocusTapId = tappedId; lastFocusTapMs = now;` and return `false`.
2. `public static boolean checkTechDoubleTap(String prevSelectedId, String tappedId)`
   - Same 450ms double-tap logic with separate `lastTechTapId` / `lastTechTapMs`.
3. `public static boolean canDoubleTapStartTech(int civId, String projectId)`
   - Guard `!CFG.SPECTATOR_MODE` (or exact spectator check used in `TechView$Panel$9.smali`), `projectId != null`.
   - Check `Research.State` (or exact `Research$State` class/method used in `TechView$Panel$9.smali`) for `civId`, verify `Research.eligible(civId, projectId)` (matching exact signature in `TechView$Panel$9.smali`), and verify at least one `null` slot exists in `state.running`.
   - Wrap safely in `try/catch (Throwable t) { return false; }`.

## Batch 24_25B: `scripts/v399s9_panel.py`
Add `patch_phase24_25_province_focus_tech(root: Path)` (invoked right after `patch_phase21_22_news_war_diplo(root)`):
1. **Phase 24 — Province Action Priority (`ProvinceBox389.smali` + `Menu_InGame_ProvinceAction$4/5/6/7.smali`)**:
   - In `ProvinceBox389.smali`: update `:array_a` `.array-data 4` payload from `[0x0, 0x1, 0x2, 0x7, 0x3, 0x4, 0x5, 0x6]` to `[0x1, 0x2, 0x7, 0x0, 0x5, 0x6, 0x3, 0x4]` (Recruit -> Build -> ProvinceBox -> BattlePlans -> Migrate -> Plunder -> Disband -> MoveTo).
   - In `Menu_InGame_ProvinceAction$4.smali`, `$5.smali`, `$6.smali`, `$7.smali`: inspect the exact `.super` class of each anonymous button and replace `getPosX()I` body with a clean 2-instruction `invoke-super {p0}, <super>->getPosX()I` + `move-result v0` + `return v0` (`.registers 2`) so `ProvinceBox389.layout()`'s `setPosX()` is authoritative and rendered positions match hitboxes 100%.
   - Do NOT touch `Menu_InGame_ProvinceAction.<init>()` or `actionElement(I)V`.
2. **Phase 25 — Focus & Research Double-Tap Direct Start (`FocusTrees$Panel$11.smali` + `TechView$Panel$11.smali`)**:
   - Inspect exact fields & constructors of `FocusTrees$Panel$11.smali`, `FocusTrees$Panel$9.smali`, `TechView$Panel$11.smali`, `TechView$Panel$9.smali` in the disassembled smali directory.
   - In `FocusTrees$Panel$11.smali` (`run()V`): before overwriting `panel.selectedId`, check `GameUiPolish399s9.checkFocusDoubleTap(prevId, tappedId)` and `CountryPanelLive399s9.panelCanStart(cid, node)`; if true, construct & invoke existing `FocusTrees$Panel$9(...).run()` and `return-void`.
   - In `TechView$Panel$11.smali` (`run()V`): before overwriting `panel.selectedId`, check `GameUiPolish399s9.checkTechDoubleTap(prevId, tappedId)` and `GameUiPolish399s9.canDoubleTapStartTech(cid, tappedId)`; if true, construct & invoke existing `TechView$Panel$9(...).run()` and `return-void`.
   - Keep both patches label-independent and idempotent.
