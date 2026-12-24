# Phase 29 Spec: Native Engine Deduplication & Overlap Cleanup

## Principle
Always inspect existing `v399s9d` code before adding new mechanisms; reuse and tune native engines instead of duplicating or double-drawing.

## Verified Duplicates & Overlaps Removed
1. **Replace duplicate Map Tint & City Glow with Native `Light397` + `CityLights399a` Tuning**:
   - Remove redundant `Map_BG.smali` tint hook (which conflicted with `Light397` and tinted minimap/editor) and remove redundant `City.smali` `drawCityGlow` hooks (which doubled up on `CityLights399a`).
   - Remove unused `Asset.HOI4_CITY_GLOW`, `beginNightMapTint`, `endNightMapTint`, `drawCityGlow`, and unused `hoi4_city_glow.png`.
   - Tune native `Light397.smali` (both GPU shader lines 9 & 4501 AND CPU fallback lines 4952, 4984, 5001, 5016):
     - `shadowA`: `0.38` -> `0.62` (deep HOI4 midnight-navy shadows while preserving daytime clarity & sunset band)
     - `nightEmit` RGB: `(0.006, 0.015, 0.044)` -> `(0.009, 0.022, 0.055)`
   - Tune native `CityLights399a.smali` (`draw()`):
     - Large halo size/alpha: `1.85 / 0.34` -> `2.00 / 0.40`
     - Medium halo size/alpha: `1.60 / 0.25` -> `1.75 / 0.30`
     - Small halo size/alpha: `1.38 / 0.16` -> `1.48 / 0.19`
     - Halo green/blue: `0.62 / 0.20` -> `0.72 / 0.28`
     - Satellite size/brightness/green: `0.62 / 0.86 / 0.84` -> `0.69 / 0.98 / 0.91`
   - Keep `Province.smali:3764` (`255.0f` -> `384.0f`) moody translucent political fill (no duplicate exists).
2. **Dead Field & Minor Visual Overlap Cleanup**:
   - `GameUiPolish399s9.java`: remove write-only dead field `activeDragChanged` and its assignments.
   - `Menu_InGame_ProvinceAction.smali`: remove redundant pre-layout `updateButtonWidth(5, ...)` right before `ProvinceBox389.layout()`.
   - `BattleBubble397j.smali`: inset legacy `PLANNED_ACCENT` bar 2px below the top edge so it does not overwrite our brass frame top border.
