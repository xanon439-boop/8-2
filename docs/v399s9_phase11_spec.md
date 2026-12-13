# v399s9 Phase 11 Spec — HOI4 Signature UI Textures, Bottom Army Dock Centering & Top HUD / Country Panel Polish

## Base
Built directly on top of our unified `v399s9d + Phase 10` baseline (`e5fe2ff9...`, preserving 100% of `v399s9a–d`'s 165 fixes and Phases 1–10 UI).

## 5 New Custom HOI4 PNG Assets (`assets/UI/v399s9_panel/`, total 15 PNGs)
1. `hoi4_leader_frame.png` (`128x160`, transparent center) — antique brushed-brass portrait frame
2. `hoi4_tension_ring.png` (`128x128`, transparent exterior & center) — circular brass World Tension gauge ring
3. `hoi4_flag_frame.png` (`128x80`, transparent center) — beveled brass top-left flag frame
4. `hoi4_army_card.png` (`256x96`, 9-patch) — brushed slate-steel bottom theater army card plate
5. `hoi4_spirit_medallion.png` (`96x96`) — embossed dark gunmetal + antique brass national spirit medallion slot

## Batch 11A — Assets & Country Panel (`CountryPanelAssets399s9.java`, `CountryPanelRenderer399s9.java`, `CountryPanelChrome399s9.java`)
1. `CountryPanelAssets399s9.java`:
   - Add 5 `Asset` enum entries: `HOI4_LEADER_FRAME("hoi4_leader_frame.png")`, `HOI4_TENSION_RING("hoi4_tension_ring.png")`, `HOI4_FLAG_FRAME("hoi4_flag_frame.png")`, `HOI4_ARMY_CARD("hoi4_army_card.png")`, `HOI4_SPIRIT_MEDALLION("hoi4_spirit_medallion.png")`.
2. `CountryPanelRenderer399s9.java`:
   - In `drawPolitics(...)` right after `ui.icon(...)` draws the leader portrait: overlay `Asset.HOI4_LEADER_FRAME` across the portrait rect; if missing, draw 4 thin 2px brass border rectangles (never filling the interior so the portrait is never obscured).
   - At line ~347 where `SPIRIT_SLOT` is drawn: prefer `Asset.HOI4_SPIRIT_MEDALLION` with fallback to `Asset.SPIRIT_SLOT`.
3. `CountryPanelChrome399s9.java`:
   - In `drawSpiritSlotBg(...)`: prefer `Asset.HOI4_SPIRIT_MEDALLION` -> fallback `Asset.SPIRIT_SLOT` -> procedural brass-trimmed slate slot.
   - In `drawSpiritLetterTile(...)`: include `HOI4_SPIRIT_MEDALLION` in `hasSlot` check so centered ivory/gold Chinese spirit glyphs remain crisp.

## Batch 11B — Phase 11 Java Helpers (`src/v399s9-panel/GameUiPolish399s9.java`)
Add 4 zero-allocation static helpers (strict `try { ... } finally { oSB.setPackedColor(prevPacked); }`, zero lambdas, safe fallbacks when PNGs missing):
1. `public static boolean drawArmyCardPlate(SpriteBatch oSB, int x, int y, int w, int h, Color accent)`
   - Draws `Asset.HOI4_ARMY_CARD` via `drawNinePatchAsset` (fallback: HOI4 dark-slate `#161E26` + 1px brass border `#8C784A`) + crisp 2px top accent bar (using `accent` if non-null, else `#C4A564` muted gold). Returns `true` if drawn cleanly.
2. `public static void drawTensionRingOverlay(SpriteBatch oSB, int x, int y, int w, int h, float tensionFrac)`
   - Draws `Asset.HOI4_TENSION_RING` over `(x, y, w, h)` with subtle dynamic tint based on `tensionFrac` (`0..1`: cool steel-brass -> amber -> war crimson); safe no-op if asset missing.
3. `public static void drawTopFlagFrameOverlay(SpriteBatch oSB, int x, int y, int w, int h)`
   - Draws `Asset.HOI4_FLAG_FRAME` over `(x, y, w, h)`; if missing, draws crisp 2px antique brass 4-edge frame around `(x, y, w, h)`.
4. `public static void drawAlertHookChrome(SpriteBatch oSB, int x, int y, int w, int h, boolean ready)`
   - Draws a crisp HOI4 2px antique brass top hanger bar (`#C4A564`) + subtle bottom accent (`#C4A564` when `ready`, `#6F7A84` when disabled/dimmed) inside `(x, y, w, h)`.

## Batch 11C — Phase 11 Smali Patcher (`scripts/v399s9_panel.py`)
Add `patch_phase11_hoi4_signature_ui(root)` invoked right after `patch_phase10_chrome_and_polish(root)` (also callable standalone on `v399s9d` smali):
1. `Command376.smali`:
   - `drawCard(SpriteBatch, long, int, int, int)V`: hook `GameUiPolish399s9.drawArmyCardPlate(...)` for individual army card background (preserving existing dynamic accent stripe / labels / touch bounds).
   - `draw(SpriteBatch)V`: hook `GameUiPolish399s9.drawArmyCardPlate(...)` for army group cards & `+ 集团军群（元帅）` card (preserving `remember` & labels).
2. `FormationDockUi.smali`:
   - `drawEmpty(...)` & compact creation card in `paint(...)`: hook `GameUiPolish399s9.drawArmyCardPlate(...)` with `null` accent for creation card background.
   - `bottomRow(...)`: center the actual occupied dock width cleanly inside the selected free gap (`gapLeft .. gapRight`) while preserving obstacle avoidance (minimap, province bar, turn button) and overflow fallbacks!
3. `Tension358.smali`:
   - `draw(SpriteBatch, int, int, int, int)V`: right after line 202 (before percentage text), call `GameUiPolish399s9.drawTensionRingOverlay(oSB, v3, v4, v5, v6, frac)` using exact globe geometry `v3..v6` and `v0 / 100f`.
4. `Button_Flag_JustFrame.smali`:
   - `drawButtonBG(SpriteBatch, int, int, boolean)V`: right after hover/normal draws (~line 325), guard with `instance-of p0, Menu_InGame$4` and call `GameUiPolish399s9.drawTopFlagFrameOverlay(oSB, x, y, w, h)`.
5. `Alert397x.smali` & `HeaderRows.smali`:
   - `Alert397x.draw`: call `GameUiPolish399s9.drawAlertHookChrome(oSB, v2, v3, v4, v5, ready)` cleanly preserving clip bounds and dimming.
   - `HeaderRows.messages`: add crisp 2px–4px vertical clearance under the 10-tab command bar so alerts never touch the tab border.

## Verification Criteria
- All 5 new PNG assets present with valid RGBA transparency (`center_alpha == 0` for the 3 cutout frames).
- Built directly on top of `v399s9d` (`classes.dex`), preserving 100% of `v399s9a–d`'s 165 fixes + Phases 1–10.
- `verify_dalvik_regs.py` `0/0`, `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs), independent `gpt-6.3-astra` `codex_verify` **PASS**.
