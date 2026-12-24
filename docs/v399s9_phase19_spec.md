# v399s9 Phase 19 Spec — HOI4 Focus Tree 4-State Chrome & Path Highlighting + Research Slot Blueprint Cards

## Base
Built directly atop our unified `v399s9d + Phase 10–18` baseline (zero overlap with `v399s9d` `DEX类变更.txt`, zero `Serializable` drift).

## Batch 19A — Zero-Allocation Focus & Research Helpers (`src/v399s9-panel/GameUiPolish399s9.java`)
Add 3 public static methods (exact signatures, zero lambdas, zero per-frame allocations, `solidRect` pixel-height compensated, packed color restored in `finally`):

1. `public static void drawFocusNodeChrome(SpriteBatch oSB, int x, int y, int w, int h, int state, float progress, boolean selected)`
   - Draws HOI4 4-state metallic node frame & status accents (NEVER filling opaque over the center icon!):
     - `state == 3` (Completed): 2px antique brass outer border (`BAR_GOLD`) + crisp 3px emerald completion bar/check accent at top-right.
     - `state == 2` (Active/In-Progress): 2px bright gold outer frame + bottom 4px recessed dark track with military emerald progress fill (`clamp(progress, 0..1)`).
     - `state == 1` (Available): 2px highlighted slate-blue/steel top & side trim (`#5A8BB8` / `BAR_STEEL`).
     - `state == 4` (Excluded): dimmed dark border + crisp crimson top-left/bottom-right corner trims (`#B84444`).
     - `state == 0` (Locked): subtle muted slate 1px border.
     - If `selected`: add crisp 1px bright gold outer highlight ring.

2. `public static void drawResearchSlotBlueprintChrome(SpriteBatch oSB, int x, int y, int w, int h, boolean active, boolean empty, float progress)`
   - Draws a HOI4 Research Slot Blueprint card:
     - Deep blueprint navy-slate recessed backdrop (`#101B29`) + subtle 1px engineering grid lines (`#1B2E45`, spaced every 16px inside bounds, zero allocations).
     - Border: bright amber-gold (`#E5B24C`) 2px border when `empty` (calling player attention to idle slot!), antique brass (`BAR_GOLD`) when `active`, steel-brass (`BAR_STEEL`) otherwise.
     - If `!empty && progress > 0f`: crisp 4px bottom emerald-gold progress bar inside the lower edge.

3. `public static void drawResearchNodeAccent(SpriteBatch oSB, int x, int y, int w, int h, int status, int pct, int clipX, int clipY, int clipW, int clipH)`
   - Clipped helper (`clippedSolidRect` intersecting `[clipX, clipX + clipW]` and `[clipY, clipY + clipH]` so scrolling tech cards never bleed outside viewport!).
   - `status == 2` (Researching): bright gold 2px top/outer trim + bottom 4px military emerald progress bar (`clamp(pct, 0..100) / 100f`).
   - `status == 3` (Completed): antique brass 2px top/outer trim + emerald completion accent.
   - `status == 1` (Available): crisp blueprint-blue 2px top trim.
   - `status == 0` (Locked): subtle muted steel 1px top trim.

## Batch 19B — Smali Patcher (`scripts/v399s9_panel.py`)
Add `patch_phase19_focus_and_research_ui(root)` invoked right after `patch_phase18_simplified_land_warfare(root)` (idempotent):
1. **`Focus398f.smali`**:
   - In `background()` (~lines 981–1023): when `Focus398f$Clip` fully contains the card, invoke `GameUiPolish399s9.drawFocusNodeChrome(v2..v9)` (passing `state = 4` when excluded, normalized float progress, and `selected = (v0 == Model.selected)`), keeping clipped `UiPolish399b.cardAccent` fallback for partially clipped edge cards and preserving white reset at 1025–1027!
   - In `lines()`: upgrade selected-focus connector colors at **2128** (children) and **2227** (prerequisites) to bright HOI4 gold, and **2196** (mutually exclusive rivals) to crisp crimson!
2. **`TechView$Panel$3.smali`**:
   - In `drawButtonBG` (~lines 37–46, `.registers 5 -> 13`): replace `Theme.card` with `GameUiPolish399s9.drawResearchSlotBlueprintChrome(batch, x, y, w, h, active, empty, progress)` reading current slot status safely from `ResearchUi` / `Research$State` (guarding null/zero turns!).
3. **`TechView$NodeCard.smali`**:
   - In `drawButtonBG` (~lines 573–625): replace `UiPolish399b.cardAccent` with `GameUiPolish399s9.drawResearchNodeAccent(batch, x, y, w, h, status, pct, clipX, clipY, clipW, clipH)` (reusing existing registers `v2..v12`, zero `.registers` increase!).
