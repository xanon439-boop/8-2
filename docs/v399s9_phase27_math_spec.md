# Phase 27 Spec: Verified Data & Numerical Calculation Bug Fixes

## Scope
Fix all verified Major and Minor numerical calculation defects uncovered by our 5-way `gpt-6.3-astra` math audit, built cleanly atop `v399s9d` + Phases 10–26, with zero `Serializable` drift and zero Java lambdas.

## Batch 27A: `src/v399s9-panel/GameUiPolish399s9.java`, `src/v399s9-panel/CountryPanelLayout399s9.java`
1. `GameUiPolish399s9.java`:
   - `public static int computeSliderPosX(int iCurrent, int iMin, int iMax, int width)`:
     - Guard `width <= 0` -> `0`; `iMax <= iMin` -> `0`.
     - Clamp `long cur = Math.max((long) iMin, Math.min((long) iMax, (long) iCurrent))`.
     - Compute `double ratio = (double) (cur - (long) iMin) / (double) ((long) iMax - (long) iMin)`.
     - Return clamped `(int) Math.round(ratio * (double) width)` in `[0, width]` (fixes M1 overflow + m1 1px release snap).
   - `computeSmoothSliderValue(...)`: ensure `iMax <= iMin` returns `iMin` deterministically (fixes M2).
   - `public static String formatDipTenths(int v)`:
     - `long av = Math.abs((long) v);`
     - `String prefix = (v < 0) ? "-" : "";`
     - Return `prefix + (av / 10L) + "." + (av % 10L)` (fixes DipData400 `-0.1..-0.9` missing minus sign & `Integer.MIN_VALUE`).
   - `public static String formatOccupiedProductivity(int civId)`:
     - Inspect `Occ340.smali` to compute the real weighted average occupation factory productivity across `civId`'s occupied provinces (using exact `Occ340` helper via safe call/reflection, guarded by `try/catch`). If `civId` has no occupied provinces, return `"无占领区"` (or `"--"` if any glyph missing — verify every char against existing `GameUiPolish399s9.java` / `CountryPanel*`!). Otherwise return rounded integer percentage `pct + "%"`.
2. `CountryPanelLayout399s9.java`:
   - Reserve positive width for both secondary management actions before allocating `actionGap` (fixes Minor 5).

## Batch 27B: `src/v399s6j-perf/Board400.java`, `src/v399s6j-perf/DipView400.java`, `src/v399s6j-perf/LawView400.java`
1. `Board400.java`:
   - Line ~440: promote scroll-wheel addition to `long` before clamping to `[0, l.maxScroll]` (fixes Minor 2).
   - Lines ~766–767: promote scrollbar thumb height and position multiplications to `long` before dividing (fixes Minor 3).
2. `DipView400.java` & `LawView400.java`:
   - Ensure column widths `aW` and `bW` never exceed actual `usable` budget even when `usable` is `0..2` (fixes Minor 4).

## Batch 27C: `scripts/v399s9_panel.py`
Add `patch_phase27_math_fixes(root: Path)` (invoked right after `patch_phase24_25_province_focus_tech(root)`, label-independent & idempotent):
1. `BoardData400.smali` (note: `BoardData400` is restored from `SMALI_9D` in Pass 2 — so apply `patch_phase27_math_fixes` in `pre_assemble` OR right after Pass 2 restore! We will also ensure `build_unified_v399s9d_phase10.py` runs `patch_phase27_math_fixes` on `BoardData400.smali` & `DipData400.smali` after restoring from `SMALI_9D`!):
   - **MAJOR-01**: Fix civilian factory double-counting (`l.total + l.consumer` -> `l.total`) for both displayed civilian factory total and progress-bar denominator.
   - **MAJOR-02**: Replace hardcoded `"40%"` for `"占领区产能"` with `GameUiPolish399s9.formatOccupiedProductivity(civId)`.
2. `Slider.smali`:
   - Route `updateCurrentPosX()V` through `GameUiPolish399s9.computeSliderPosX(iCurrent, iMin, iMax, getWidth())`.
   - Call `updateCurrentPosX()` at the end of `setMin(I)V` and `setMax(I)V` so cached knob position never goes stale.
3. `TradeDesk400.smali`:
   - Fix M3 endpoint collision in `sliderAt()`: when touch is at or beyond the left/right endpoint of the track, return exact `0` / `budgetMax+1` without preserving an adjacent rounded-center budget like `1` or `999`.
4. `DipData400.smali`:
   - Route `tenths(I)Ljava/lang/String;` to `GameUiPolish399s9.formatDipTenths(I)`.
