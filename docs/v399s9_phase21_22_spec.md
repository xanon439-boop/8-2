# Phase 21 & 22 Spec: Vintage Newspaper Events, War Overview & Diplomacy Grouping

## Scope & Constraints
- Built directly atop `v399s9d` (`a9fc4d41...`) + Phases 10–20.
- Zero overlap with `v399s9d` `DEX类变更.txt`.
- Zero gameplay, warscore, hitbox, or `Serializable` drift.
- Zero per-frame heap allocations; all `SpriteBatch` color mutations MUST save `oSB.getPackedColor()` and restore via `oSB.setPackedColor(prevPacked)` in `finally`.
- All libGDX `Image.draw` / `solidRect` calls MUST follow `GameUiPolish399s9`'s pixel-height compensation convention.
- No Java lambdas (Dex/dx compatibility).

## Batch 21A: `src/v399s9-panel/CountryPanelAssets399s9.java`
- Add `HOI4_NEWS_HEADER("hoi4_news_header.png")` to the `Asset` enum (matching the newly generated `512x80` asset at `assets/UI/v399s9_panel/hoi4_news_header.png`).

## Batch 21B: `src/v399s9-panel/GameUiPolish399s9.java`
Add 5 public static zero-allocation rendering helpers:
1. `public static void drawEventNewspaperFrame(SpriteBatch oSB, int x, int y, int w, int h)`
   - Guards `oSB == null || w <= 8 || h <= 8`.
   - Draws vintage newsprint double-ink border: outer dark charcoal hairline (`#26221C`) + 3px inset thin ink rule (`#4E463A`) around `(x, y, w, h)`.
2. `public static void drawEventNewspaperMasthead(SpriteBatch oSB, int x, int y, int w, int h)`
   - Guards `oSB == null || w <= 8 || h <= 6`.
   - Attempts to load `CountryPanelAssets399s9.Asset.HOI4_NEWS_HEADER` via existing `CountryPanelAssets399s9` helper and draw stretched across `(x, y, w, h)` with pixel-height compensation.
   - Fallback (if texture missing/unloaded): fills warm newsprint parchment (`#DCD2BC`, alpha `0.94f`) + top/bottom double dark-ink masthead rules (`#2B261F`).
3. `public static void drawLegacyEventNewspaperOverlay(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - Guards `menu == null || oSB == null`.
   - Computes menu bounds `(mx = menu.getPosX() + ox, my = menu.getPosY() + oy, mw = menu.getWidth(), mh = menu.getHeight())`.
   - Draws subtle vintage newsprint double-ink frame + top masthead header band (`min(54, mh / 6)`) behind legacy `Menu_InGame_Event` text without obscuring body readability.
4. `public static void drawWarOverviewChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - Guards `menu == null || oSB == null`.
   - Computes menu bounds `(mx, my, mw, mh)` (including title bar offset if present).
   - Draws HOI4 Left-vs-Right war theater accents:
     - Left half (Aggressor): 3px muted crimson top accent bar (`#9A3333`) + subtle dark crimson wash (`alpha 0.10f`).
     - Right half (Defender): 3px steel-blue top accent bar (`#356088`) + subtle steel-blue wash (`alpha 0.10f`).
     - Center: 1px antique brass (`#C9A45C`, `alpha 0.55f`) vertical divider down the body + 1px brass top/bottom header trim.
5. `public static void drawDiplomacyRelationChrome(SliderMenu menu, SpriteBatch oSB, int ox, int oy)`
   - Guards `menu == null || oSB == null`.
   - Computes menu bounds `(mx, my, mw, mh)`.
   - Draws crisp HOI4 diplomacy panel framing: steel header trim, subtle recessed section background, and a clean 4-segment color-coded relation key strip along the top sub-header (crimson war `#9A3333`, emerald alliance `#3B7D4F`, gold vassal/pact `#C9A45C`, steel neutral `#466078`) strictly within menu bounds, touching zero element bounds or hitboxes.

## Batch 21C: `scripts/v399s9_panel.py`
Add `patch_phase21_22_news_war_diplo(root: Path)` (label-independent idempotent, invoked right after `patch_phase20_combat_ui(root)`):
1. `EventPaper282.smali`:
   - Frame hook at `:goto_b6` (replacing the old gold border rules right after `:goto_b6`): calls `GameUiPolish399s9.drawEventNewspaperFrame(SpriteBatch, int, int, int, int)` with `(v10, v0, v11, v12, v13)`, preserving all live registers.
   - Masthead hook right before title text draw: calls `GameUiPolish399s9.drawEventNewspaperMasthead(SpriteBatch, int, int, int, int)` over the title masthead rect, preserving all live registers and `Color.WHITE`.
2. `Menu_InGame_Event.smali`:
   - Calls `GameUiPolish399s9.drawLegacyEventNewspaperOverlay(SliderMenu, SpriteBatch, int, int)` via `invoke-static/range {p0 .. p3}` right after the background chrome draw and before event text / `drawMenu()`, preserving `v0, v9..v15`.
3. `Menu_InGame_WarDetails.smali`:
   - Calls `GameUiPolish399s9.drawWarOverviewChrome(SliderMenu, SpriteBatch, int, int)` via `invoke-static/range {p0 .. p3}` right after `drawLegacyPanelChrome` and before `Color.WHITE` reset & `drawMenu`.
4. `Menu_InGame_CivInfo_Stats_Diplomacy.smali`:
   - Calls `GameUiPolish399s9.drawDiplomacyRelationChrome(SliderMenu, SpriteBatch, int, int)` via `invoke-static/range {p0 .. p3}` right after `drawActionsChrome` and before `Color.WHITE` reset & `drawMenu`.
