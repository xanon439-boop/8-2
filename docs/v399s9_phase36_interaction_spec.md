# Phase 36 Spec: Deep Mobile Interaction & Gesture Polish

## Scope & Constraints
Eliminate verified mobile touch, scroll, Back-key, and state-leakage friction points uncovered by our 4-way `gpt-6.3-astra` interaction audit.
- Built atop `v399s9d` + Phases 10–35.
- Zero `Serializable` drift, zero Java lambdas, zero new per-frame heap allocations, label-independent & idempotent smali patches.

## Batch 36A: `src/v399s9-panel/GameUiPolish399s9.java`
1. **Fix Diagonal Seller-List Dead-Zone (`moveTradeSellerDrag`)**:
   - Preserve horizontal lock hysteresis (`ax * 5 > ay * 7` once `ax >= slop`) for deliberate horizontal drags.
   - If the gesture remains undecided (`|dy| < |dx| <= 1.4 * |dy|`) and total movement exceeds `Math.max(slop * 2, 24)` (`ax + ay >= resolveThreshold` or `ay >= slop`), resolve it cleanly to vertical scrolling (return vertical/cancel code) so diagonal drags NEVER stall permanently!
2. **Add `public static boolean handleOrderMenuBack()`**:
   - Respect active system dialogs (`Game.menuManager.getInGame_Dialog()` / `Dialog.GO_TO_LINK` or exact dialog/keyboard guard used in `ModalGuard399s9.java`!) — if dialog or soft keyboard is visible, return `false`.
   - Inspect `OrderMenu.smali` (`active` field & visibility/owner/group checks) to safely check if `OrderMenu.active` is currently open & visible; if so, invoke `OrderMenu.active.onBackPressed()` once and return `true` (consuming the Android Back key cleanly without leaking into Pause/Options). Wrap in `try/catch (Throwable t) { return false; }`.

## Batch 36B: `src/v399s6j-perf/Board400.java`
1. **Fix Secondary Pointer Cancel (`cancel(int pointer)`)**:
   - Clear only the cancelled pointer's capture; only reset the active Board scroll/press state if `pointer == activePointer` (the owning pointer), so cancelling pointer 1 never aborts pointer 0's active scroll.
2. **Fix First Slop-Crossing Scroll Loss (`move(...)`)**:
   - When movement crosses drag slop, preserve the displacement beyond slop (e.g. set `downY = downY + (dy > 0 ? slop : -slop)` instead of overwriting `downY = y`) so the very first flick/MOVE scrolls smoothly and immediately instead of dropping the movement.

## Batch 36C: `scripts/v399s9_panel.py`
Add `patch_phase36_interaction_polish(root: Path)` (invoked right after `patch_phase33_hoi4_top_hud(root)`, strictly label-independent & idempotent):
1. `AoCGame.smali` (`keyUp(I)Z`, ~L3124–3135): right after `Touch399s6b.keyUp(I)Z` returns `false`, if `p1 == 4` (Android Back), invoke `GameUiPolish399s9.handleOrderMenuBack()Z` and return `1` if handled.
2. `FocusTrees.smali` (~L2588–2616 open, ~L4296–4303 close): invoke `GameUiPolish399s9.clearFocusDoubleTap()V` on both open and close transitions so reopening within 450ms never misfires double-tap start.
3. `TechView.smali` (~L22–50 open, ~L150–157 close): invoke `GameUiPolish399s9.clearTechDoubleTap()V` on both open and close transitions so reopening within 450ms never misfires double-tap start.
