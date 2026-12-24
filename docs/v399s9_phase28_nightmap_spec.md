# Phase 28 Spec: HOI4 Night-Map Cinematic Visuals

## Goal
Transform the world map rendering toward a moody HOI4 night-map aesthetic (deep midnight-navy oceans, darkened translucent political fills letting terrain relief shine through, and warm golden city-light blooms around cities & capitals) with zero per-frame allocations and negligible frame-time overhead.

## Asset
- `assets/UI/v399s9_panel/hoi4_city_glow.png` (`128x128` 32-bit ARGB warm golden radial city-light cluster glow with smooth transparent alpha edge).

## Batch 28A: `src/v399s9-panel/CountryPanelAssets399s9.java`, `src/v399s9-panel/GameUiPolish399s9.java`
1. `CountryPanelAssets399s9.java`:
   - Add `HOI4_CITY_GLOW("hoi4_city_glow.png")` to `Asset` enum.
2. `GameUiPolish399s9.java`:
   - `public static float beginNightMapTint(SpriteBatch oSB)`:
     - If `oSB == null`, return `Color.WHITE.toFloatBits()`.
     - Save `float prev = oSB.getPackedColor();`, call `oSB.setColor(0.42f, 0.49f, 0.65f, 1.0f);`, return `prev`.
   - `public static void endNightMapTint(SpriteBatch oSB, float prevPacked)`:
     - If `oSB != null`, call `oSB.setPackedColor(prevPacked);`.
   - `public static void drawCityGlow(City city, SpriteBatch oSB, Image marker, int x, int y)`:
     - Guard `oSB == null || marker == null`.
     - Load `Image glow = CountryPanelAssets399s9.get(CountryPanelAssets399s9.Asset.HOI4_CITY_GLOW);` (returns null silently if missing, zero crash).
     - Determine glow diameter from `marker.getWidth()` and `city` level (`int lvl = (city != null) ? city.getCityLevel() : 0;`):
       - Base diameter = `Math.max(24, marker.getWidth() * 3)`; boost larger cities/capitals gently up to `Math.min(64, base + (lvl <= 1 ? 14 : 6))` (inspect `City.getCityLevel()` convention in `City.smali` — note in AoC2 `Images.city` / level `0` is capital/largest and higher index is smaller!).
     - Center the glow around the marker center `(cx = x + marker.getWidth() / 2, cy = y + marker.getHeight() / 2)` using `Image.draw(oSB, gx, gy, size, size)` with exact AoC2 Y-coordinate convention matching `City.smali`'s `marker.draw(oSB, x, y)`.
     - Save `oSB.getPackedColor()`, apply warm golden tint `(1.0f, 0.92f, 0.72f, 0.78f)`, draw glow, and ALWAYS restore `oSB.setPackedColor(prev)` in `finally`. Zero allocations!

## Batch 28B: `scripts/v399s9_panel.py`
Add `patch_phase28_night_map_visuals(root: Path)` (invoked right after `patch_phase27_math_fixes(root)`, label-independent & idempotent):
1. `Map_BG.smali` (and inspect `HdMap383.smali` `drawStrip` first to verify it doesn't overwrite `oSB` color — if it does, apply the tint in `HdMap383.smali` instead!):
   - Wrap `worldMap_Shaders.drawMap(...)` with `beginNightMapTint(oSB)` and `endNightMapTint(oSB, prev)` so the ocean & terrain drop into deep HOI4 midnight-navy while all UI/flags/minimap remain untouched.
2. `Province.smali`:
   - In `draw(SpriteBatch, int, int, float, int)` (line ~3764): replace `const/high16 v1, 0x437f0000` (`255.0f`) with `const/high16 v1, 0x43c00000` (`384.0f`) so political fills stay moody & translucent, revealing dark terrain relief underneath.
3. `City.smali`:
   - Insert zero-register-expansion `invoke-static {..., ..., ..., ..., ...}, L.../GameUiPolish399s9;->drawCityGlow(L.../City;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;L.../Image;II)V` immediately before the three `Image.draw(SpriteBatch, int, int)` calls in `draw(...)` (~L324), `drawCityImage_Level(...)` (~L442), and `drawInLine(...)` (~L570).
