# v399s9 Phase 13 Spec — Silky-Smooth Sliders & Max-3-Level HOI4 Menu Flattening

## Goal
1. Eliminate slider stepping, first-drag jumps, release discrepancies, and redundant per-pixel `GlyphLayout`/callback spam across ALL vanilla/budget/recruit/move sliders and the Trade Desk budget slider.
2. Flatten confusing menu entry labels (`More` -> `Build`) so province construction is unmistakably ≤2–3 taps like HOI4.
3. Preserve 100% of `v399s9d` (165 fixes) + Phases 1–12 and guarantee 0 `Serializable` drift.

## Batch 13A — Zero-Field Silky Slider State Engine (`src/v399s9-panel/GameUiPolish399s9.java`)
Add static slider-smoothing state & helpers (zero new fields on `Slider`, zero lambdas, zero per-frame allocations):
- `private static Slider activeDragSlider;`
- `private static int activeDragPixelX;`
- `private static int activeDragLastVal;`
- `private static boolean activeDragChanged;`

Public static API (exact signatures):
1. `public static void beginSliderDrag(Slider s, int localX)`
   - Records `activeDragSlider = s`, clamps `activeDragPixelX` to `[0, s.getWidth()]`, initializes `activeDragLastVal = s.getCurrent()`, `activeDragChanged = false`.
2. `public static int computeSmoothSliderValue(Slider s, int localX, int min, int max)`
   - Clamps `clampedX` to `[0, Math.max(1, s.getWidth())]`.
   - If `s == activeDragSlider`, updates `activeDragPixelX = clampedX`.
   - Computes rounded value `min + Math.round((float) (max - min) * clampedX / (float) Math.max(1, s.getWidth()))` clamped to `[min, max]` (eliminating truncation bias!).
   - Sets `activeDragChanged = (s != activeDragSlider || val != activeDragLastVal)`.
   - If `s == activeDragSlider`, updates `activeDragLastVal = val`.
   - Returns `val`.
3. `public static boolean shouldFireSliderMoveCallback(Slider s)`
   - Returns `true` if `s != activeDragSlider || activeDragChanged` (skips redundant `actionElement()` calls when logical value didn't change, while `CFG.setRender_3(true)` still redraws smooth visual thumb movement!).
4. `public static int getSmoothSliderPosX(Slider s, int quantizedPosX)`
   - If `s != null && s == activeDragSlider`, returns `activeDragPixelX` (smooth 1px finger tracking with zero stepping!).
   - Otherwise returns `quantizedPosX`.
5. `public static void endSliderDrag()`
   - Clears `activeDragSlider = null`, `activeDragChanged = false`.
6. Also add a tiny Trade Desk grab-offset helper pair (zero fields added to `TradeDesk400`!):
   - `private static int tradeGrabOffsetX;`
   - `public static void beginTradeSliderDrag(int touchX, int knobCenterX, int knobHalfW)` -> if `Math.abs(touchX - knobCenterX) <= Math.max(knobHalfW, 18)` stores `tradeGrabOffsetX = touchX - knobCenterX`, else `0` (so grabbing the knob never jumps, while tapping far along the track jumps directly to the tap!).
   - `public static int adjustTradeSliderTouchX(int touchX)` -> returns `touchX - tradeGrabOffsetX`.
   - `public static void endTradeSliderDrag()` -> sets `tradeGrabOffsetX = 0`.

## Batch 13B — Trade Desk Slider Visual Upgrade (`src/v399s3-trade/TradeDeskView400.java`)
- Upgrade the auto-trade budget slider rendering (~lines 491–517):
  - Thicker, crisper HOI4 recessed dark-steel track (`max(6, sliderH / 6)`) with brass outline.
  - Higher-contrast filled progress bar (military emerald/gold) + prominent brushed-brass thumb knob with dark center groove so mobile fingers can see and grab it effortlessly.
  - Zero per-frame allocations, zero lambdas.

## Batch 13C — Smali Patcher (`scripts/v399s9_panel.py`)
Add `patch_phase13_silky_sliders_and_flattening(root)` invoked right after `patch_phase12_hoi4_operation_logic(root)` (also standalone-callable on `v399s9d` smali):
1. `Slider.smali`:
   - In `updateSlider(I)V` (~1505–1578): compute rounded `iCurrent` via `GameUiPolish399s9.computeSmoothSliderValue(this, p1, iMin, iMax)` and skip redundant `GlyphLayout` / `sText` rebuild if `iCurrent` did not change (always updating `iSliderPosX` smoothly).
   - In `draw(...)` (~142–177) / `drawSliderBG(...)`: use `GameUiPolish399s9.getSmoothSliderPosX(this, this.iSliderPosX)` so the visual fill & thumb follow the finger at 1px resolution while dragging, then snap cleanly to the final integer value on release!
2. `MenuManager.smali`:
   - On slider grab (`~7481–7533`): call `GameUiPolish399s9.beginSliderDrag(slider, localX)` and explicitly disarm parent menu scrolling (`inGame_Scroll` / menu scroll mode) so dragging a slider never fights scrolling.
   - On slider drag (`~4245–4261`): always keep `CFG.setRender_3(true)`, and gate `actionElement()` with `GameUiPolish399s9.shouldFireSliderMoveCallback(slider)` so unchanged-value drag frames skip redundant callbacks!
   - On slider release (`~10124–10151`): sample the final release X (`updateSlider(finalLocalX)`), call `GameUiPolish399s9.endSliderDrag()`, and commit `actionElement()` once cleanly!
3. `TradeDesk400.smali`:
   - On budget slider grab (`~3347–3460`), drag (`~3534–3590`), and release/reset (`~3677–3780`, `resetTouch`): wire `beginTradeSliderDrag` / `adjustTradeSliderTouchX` / `endTradeSliderDrag` so grabbing the knob off-center never jumps!
4. `Menu_InGame_ProvinceAction.smali`:
   - In `updateLanguage()` (~line 1637): rename misleading `"More"` label on the Build/Construction button to `"Build"` (`CFG.langManager.get("Build")`) so Province -> Build is unmistakably 2 taps!

## Verification Criteria
- Built directly atop `v399s9d` (`classes.dex`) with Phases 10 + 11 + 12 + 13 applied cleanly.
- `verify_dalvik_regs.py` (`0/0`), `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs), `0` `Serializable` drift.
- Independent `gpt-6.3-astra` `codex_verify` (`mode="review"`, `reasoning_effort="medium"`) returns **PASS** (0 Blocker, 0 Major).
