# Phase 33–35 Spec: Major HOI4 UI & Layout Overhaul (Zero Duplication)

## Design Language (Unified HOI4 Gunmetal & Brushed Brass)
- Panel gunmetal: `#182028` / `#1E2732`
- Recessed well: `#0E141C` (border `#344354`)
- Antique brass trim: `#B89A62` / bright active gold `#E6C578`
- Positive emerald: `#3E8E5A`, Deficit crimson: `#A83842`
- Zero per-frame heap allocations, zero Java lambdas, packed color restored in `finally`, zero `Serializable` drift, zero restored-class API changes.

## Batch 33A: `src/v399s9-panel/GameUiPolish399s9.java`
1. Upgrade `drawProvinceResourcesBar` in-place: keep the existing 3×2 grid container and calculations, and paint **individual recessed dark-steel HOI4 resource tiles** (`#0E141C` fill + `#344354` 1px hairline + subtle top bevel) behind each of the 6 resource cells (only when cell width/height >= 14px so narrow screens stay clean).
2. Upgrade `drawProvinceBarChrome` in-place: deepen the interior to HOI4 gunmetal with a crisp 1px inner recessed hairline and bold 2px antique brass top rail.
3. Add 2 zero-allocation static helpers for Phase 33B smali hooks:
   - `public static void drawTopMetricCell(SpriteBatch oSB, int x, int y, int w, int h)` — paints a crisp recessed HOI4 metric cell (`#0F151D` fill + `#38485A` 1px border + 1px subtle top brass accent) strictly inside `(x, y, w, h)` with pixel-height compensation and `finally` color restore.
   - `public static void drawTopMetricDividers(SpriteBatch oSB, int x, int y, int w, int h, int split1X, int split2X)` — paints 2 crisp 1px vertical dark-brass dividers inside the 3-segment Civ|Mil|Dock factory metric box.

## Batch 34: `src/v399s9-panel/CountryPanelLive399s9.java`, `CountryPanelChrome399s9.java`, `CountryPanelTabs399s9.java`
Upgrade the live Country Politics panel in-place toward HOI4's iconic Politics screen:
1. `CountryPanelLive399s9.java`:
   - Enlarge Leader Portrait width cap from `22%` to **`28%`** (aspect-preserving, safely clamped so ruling party & pie chart keep full readability).
   - Enlarge desired National Focus banner height from `44dp` to **`54dp`** (still respecting short-screen compression floor so lower tabs never disappear).
   - Raise Decision card minimum height from `32dp` to **`40dp`** when vertical space permits.
2. `CountryPanelChrome399s9.java`:
   - Give the National Focus banner a deeper recessed dark-steel well + crisp brass header/border framing + bolder progress bar track.
   - Give Stability & War Support gauge bars recessed dark-steel tracks (`>= 5px` tall when density allows) and give Spirit medallion slots a subtle recessed dark-steel backing behind `hoi4_spirit_medallion.png`.
3. `CountryPanelTabs399s9.java`:
   - Raise preferred tab bar height from `32dp` to **`40dp`** (preserving the safe compact short-screen fallback so 800×480 never loses tabs or collides with the minimap).

## Batch 35A: `src/v399s3-trade/TradeDeskView400.java`
1. Add clean, zero-allocation package-private static helpers usable across Pass 2 desks too (since `TradeDeskView400` compiles in Pass 1!):
   - `static void paintRecess(SpriteBatch oSB, int x, int y, int w, int h)`
   - `static void paintActiveEdge(SpriteBatch oSB, int x, int y, int w, int h)`
2. Upgrade the top 6 strategic resource tabs (Steel/Oil/Rubber/Alum/Tungsten/Chromium) into **HOI4 Resource Balance Gauge Cards**:
   - Recessed `#0E141C` interior, bold 2px bright-gold top active edge on the selected resource, and a crisp **3px bottom supply/deficit status bar** (crimson `#B83B44` when net < 0, emerald `#3E8E5A` when net > 0, steel `#4A5C70` when balanced) strictly inside the existing tab bounds!
3. Upgrade the right-side National Overview panel with recessed stat wells and a crisp brass divider above the auto-trade budget controls.

## Batch 35B: `src/v399s6j-perf/Board400.java`, `DipView400.java`, `LawView400.java`
1. `Board400.java`:
   - Upgrade the existing 6-button bottom military command strip (`国策|科研|外交|贸易|生产|陆军`) with a dark recessed console backing, crisp 1px brass top separator, and bold beveled button framing.
   - Deepen card interiors and progress tracks to HOI4 `#0E141C` recessed wells with sharper brass header accents.
2. `DipView400.java` & `LawView400.java`:
   - Wrap header statistics (Diplomacy Points / Political Power) in crisp HOI4 **recessed dark-steel stat tiles** with brass hairlines instead of bare floating header text.
   - Strengthen active selection gold glow and section framing consistently with `Board400` & `TradeDeskView400`.
   - Zero changes to restored `*Layout400` / `*Desk400` signatures!
