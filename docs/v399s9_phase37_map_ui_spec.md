# Phase 37 Spec: Authentic HOI4 Map Feel, Gentle Zoom Tilt, Bright Night Battles & Country/Province UI Polish

## Scope
Directly addresses user screenshot feedback (#1 HOI4 map feel, #3 Country Panel & dim Province Action text, #4 night too dark & zoom tilt too steep) with zero duplication and zero `Serializable` drift.

## Batch 37A: `GameUiPolish399s9.java`, `CountryPanelChrome399s9.java`, `CountryPanelTabs399s9.java`
1. `GameUiPolish399s9.java`:
   - Add `public static Color provinceActionTextColor(boolean clickable, boolean hovered, boolean pressed)` using 4 static preallocated `Color` instances (zero per-frame allocations):
     - Normal: `#F2E9D5` (bright warm ivory)
     - Hovered: `#FFE3A0` (warm gold)
     - Pressed: `#FFD479` (bright brass gold)
     - Disabled: `#A4A9AD` (opaque muted steel)
2. `CountryPanelChrome399s9.java`:
   - Add 3-layer fallback section divider (dark shadow + brass main + subtle steel highlight) and stronger recessed action-area inner framing.
   - Add `public static void drawSpiritCabinet(SpriteBatch oSB, int x, int y, int w, int h, int cols, int slotSize, int gap)` (recessed `#101820` dark-steel cabinet backing, brass end-caps, faint 20% empty slot frames aligned to actual `cols`/`slotSize`/`gap`).
3. `CountryPanelTabs399s9.java`:
   - Upgrade active tab to HOI4 antique bronze-steel (`#594322`) with bright gold top line, inner bevel, and bright ivory text; inactive tab deep gunmetal `#182129`; raise text scale cap from `0.78f` to `0.86f`.

## Batch 37B: `scripts/v399s9_panel.py`
Update `patch_phase28_night_map_visuals` + add `patch_phase37_hoi4_map_and_chrome(root: Path)` (invoked right after `patch_phase36_interaction_polish(root)`, strictly label-independent & idempotent):
1. `Light397.smali`: update GPU shaders (lines ~9, ~4501) AND CPU fallback (lines ~4952, 4984, 5001, 5016) to `shadowA = 0.46` and `nightEmit = (0.014, 0.028, 0.068)` so night battles stay crisp and readable.
2. `Tilt381.smali:1304`: reduce max zoom perspective multiplier from `0.37f` (`0x3ebd70a4`) to `0.23f` (`0x3e6b851f`, `-37.8%`).
3. `Map382.smali`:
   - Country names (`L2499–2507`): change dark `#1A1714` (`0.10, 0.09, 0.08`, alpha `0.78`) to HOI4 silver-white `#DCE6F2` (`0x3f5cdcdd`, `0x3f66e6e7`, `0x3f72f2f3`, alpha `0.92f` `0x3f6b851f`).
   - Borders (`L585, 627, 155, 159`): boost national border glow (`0.20->0.30` `0x3e99999a`, `0.34->0.52` `0x3f051eb8`) and soften internal province borders (`0.88->0.44` `0x3ee147ae`, `0.12->0.06` `0x3d75c28f`).
4. `CFG.smali:2912`: reduce sea-by-sea grid alpha from `0.07f` (`0x3d8f5c29`) to `0.04f` (`0x3d23d70a`).
5. `Menu_InGame_ProvinceAction$1..$7` & `ProvinceBox389`: inject `getColor(Z)Lcom/badlogic/gdx/graphics/Color;` calling `GameUiPolish399s9.provinceActionTextColor(getClickable(), getIsHovered(), p1)` so `征兵 / 建造 / 框选 / 战线` text is crisp ivory on dark steel (without altering other menus!).
