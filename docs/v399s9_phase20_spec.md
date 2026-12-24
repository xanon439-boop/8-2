# v399s9 Phase 20 Spec — HOI4 Combat Bubbles & Left-vs-Right Battle Report Card

## Base
Built directly atop our unified `v399s9d + Phase 10–19` baseline (zero overlap with `v399s9d` `DEX类变更.txt`, zero `Serializable` drift).

## Batch 20A — Zero-Allocation Combat UI Helpers (`src/v399s9-panel/GameUiPolish399s9.java`)
Add 2 public static methods (exact signatures, zero lambdas, zero per-frame allocations, `solidRect` pixel-height compensated, packed color restored in `finally`):
1. `public static void drawBattleCardChrome(SpriteBatch oSB, int x, int y, int w, int h, int mode)`
   - `mode == 0` (Title header): 2px antique brass top trim (`BAR_GOLD`) + 1px brass bottom divider + 1px steel left/right edges.
   - `mode == 1` (Left / Attacker side header): 2px HOI4 military emerald-blue (`#3E8E68`) top cap + 1px antique brass right/bottom divider.
   - `mode == 2` (Right / Defender side header): 2px HOI4 war crimson (`#B84444`) top cap + 1px antique brass left/bottom divider.
   - `mode == 3` (Tug-of-war progress rail): recessed dark `#111820` rail backdrop + crisp 1px antique brass outer border (`BAR_BRASS`).
2. `public static void drawCombatBubbleFrame(SpriteBatch oSB, int x, int y, int w, int h)`
   - Draws an exterior-only 1px dark keyline (`#18120C`) at `(x-1, y-1, w+2, h+2)` + crisp 1px antique brass (`#D5AD62`) border at `(x, y, w, h)` so map combat bubbles pop cleanly at every zoom level without obscuring the percentage or crossing badge or changing hitboxes!

## Batch 20B — Smali Patcher (`scripts/v399s9_panel.py`)
Add `patch_phase20_combat_ui(root)` invoked right after `patch_phase19_focus_and_research_ui(root)` (label-independent idempotent):
1. **`CombatPanel397q.smali`** (3 zero-register-expansion hooks):
   - Immediately after title frame (`~line 402`): stage `mode = 0` and call `drawBattleCardChrome(v0..v5)`.
   - Immediately after side header background (`~line 2683`, preserving `v0` Side): set `v6 = (p3 == 0 ? 1 : 2)` (or `add-int/lit8 v6, p3, 0x1` since `p3` is `0` for left / `1` for right!) and call `drawBattleCardChrome(v1..v6)`.
   - Immediately after tug-of-war rail background (`~line 701`, preserving `v6/v8`): stage `mode = 3` and call `drawBattleCardChrome(v0..v5)`.
2. **`BattleBubble397j.smali`** (1 zero-register-expansion hook):
   - In `drawPlannedBubbles` between lines 583 and 585 (preserving `v24` & `v27:v28` and hitboxes at 627–635): call `invoke-static/range {v19 .. v23}, GameUiPolish399s9;->drawCombatBubbleFrame(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIII)V`.
