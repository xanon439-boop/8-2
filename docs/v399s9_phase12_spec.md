# v399s9 Phase 12 Spec — HOI4 Operation Logic & 1-Tap Interaction Overhaul

## Goal
Eliminate multi-tap friction, broken toggles, wrong alert destinations, and stuck modals so mobile touch interaction matches authentic Hearts of Iron IV (HOI4) muscle memory — built cleanly atop our unified `v399s9d + Phase 10 + Phase 11` baseline.

## Batch 12A — Direct 1-Tap Top-Bar Metric Jumps (`src/v399s9-panel/GameUiPolish399s9.java`)
1. `handleTopBarClick(...)` & `openMetricShortcutMenu(...)`:
   - Always call `ModalGuard399s9.closeAll()` before opening any target desk.
   - **Manpower** (`ManpowerSupport$ManpowerTop`): 1-tap direct jump to `BoardData400.openConscription(CFG.game, civId)` (no 3-option popup!).
   - **Stability** (`Top397w` stability click): 1-tap direct jump to `Board400.openPolitics()` (fallback `DomesticDesk.open()`).
   - **War Support** (`Top397w` war support click): 1-tap direct jump to `LawDesk400.openLaws()`.
   - Keep blocked/spectator tap consumption intact so taps never leak through to the map.
2. Add 2 tiny helper methods for clean alert routing (zero lambdas, zero allocations):
   - `public static void openResourceShortageAlert()` -> calls `ModalGuard399s9.closeAll()`, then `Top397w.trade(false)`.
   - `public static void openManpowerShortageAlert()` -> calls `ModalGuard399s9.closeAll()`, gets active player `civId` safely, then calls `BoardData400.openConscription(CFG.game, civId)`.

## Batch 12B — Top-Bar Toggle, Modal Cleanup, Alert Routing & Army Re-Tap Deselect (`scripts/v399s9_panel.py`)
Add `patch_phase12_hoi4_operation_logic(root)` invoked right after `patch_phase11_hoi4_signature_ui(root)` (and standalone-callable on `v399s9d` smali):
1. **Top 10-Tab HOI4 Toggle-Close (`Dept397y.smali`)**:
   - In `up(III)Z` (~line 2046–2048): remove same-tab rejection while preserving `front()` validation.
   - In `switchTo(SliderMenu;I)V` (~line 1285–1368): save `boolean sameTab = (tab(p0) == p1)` before closing; handle nested `OrderMenu` early-return cleanly; after existing close logic, if `sameTab` is true, trigger redraw (`CFG.setRender_3(true)`) and return without reopening!
   - Before direct Production (`~1436`) and Naval (`~1507`) opens in `Dept397y.smali`, insert `invoke-static {}, ModalGuard399s9;->closeAll()V`.
2. **Global Tab Modal Cleanup (`Dept314.smali`)**:
   - In `open(I)V` immediately after `:cond_7` (~line 734–735), insert `invoke-static {}, ModalGuard399s9;->closeAll()V` so switching to ANY top tab cleanly closes Party / Intel / Spirit modals.
3. **Top-Bar Civ Factory & Fuel 1-Tap Routing (`Top397w.smali`)**:
   - Civ Factories (`~line 257`): pass `false` for priority flag so tapping Civ Factories opens Construction directly without an extra priority popup (`T:829`).
   - Fuel (`~line 267`): route directly to `Top397w.trade(false)` so low-fuel taps jump straight to Oil Trade!
4. **Fix Wrong Alert Destinations & Modal Stacking (`Alert352$6.smali`, `Alert352$7.smali`, `Alert352$2..$5.smali`, `Hoi4Hud$2..$4,$7.smali`)**:
   - `Alert352$6.smali` (资源短缺): replace `IndustryUi.open(false, null)` with `GameUiPolish399s9.openResourceShortageAlert()`.
   - `Alert352$7.smali` (人力不足): replace `IndustryUi.open(false, null)` with `GameUiPolish399s9.openManpowerShortageAlert()`.
   - For confirmed modal-opening alerts (`Alert352$2`, `$3`, `$4`, `$5`, `Hoi4Hud$2`, `$3`, `$4`, `$7`): insert `invoke-static {}, ModalGuard399s9;->closeAll()V` right before opening the target desk (leaving map-toggle/focus/news/overflow callbacks `$1`, `$8`, `$9`, `$10`, `Hoi4Hud$5` untouched per GPT's safety recommendation).
5. **Bottom Army Card Re-Tap Toggle-Deselect (`FormationDockUi.smali`)**:
   - At tap-only army card handlers (`~4209–4211` and collapsed `~4175`), if tapping the SAME positive `ArmyDesk.slot` AND refreshed `FieldTouch.units` is empty, clear selection (`ArmyDesk.slot = 0` + clean redraw, matching slot-zero precedent at `~3938–3940`) and return!
   - Preserve division-assignment when divisions ARE selected, and preserve drag/scroll/long-press/group taps.

## Verification Criteria
- Built directly atop `v399s9d` (`classes.dex`) with Phases 10 + 11 + 12 applied cleanly.
- `verify_dalvik_regs.py` (`0/0`), `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs).
- Independent `gpt-6.3-astra` `codex_verify` (`mode="review"`, `reasoning_effort="medium"`) returns **PASS** (0 Blocker, 0 Major).
