# v399s9 Phase 16 Spec — Final 9 Legacy Popups HOI4 Chrome Closure

## Base
Built directly atop our unified `v399s9d + Phase 10–15` baseline (zero overlap with `v399s9d` `DEX类变更.txt`, zero `Serializable` drift).

## Batch 16A — Alpha-Aware HOI4 Banner Chrome Helper (`src/v399s9-panel/GameUiPolish399s9.java`)
Add 1 zero-allocation public static helper with exact signature:
```java
public static void drawLegacyBannerRectAlpha(SpriteBatch oSB, int x, int y, int w, int h, float alpha)
```
- Guards: `if (oSB == null || !oSB.isDrawing() || w <= 0 || h <= 0) return;`
- Clamp `a = Math.max(0f, Math.min(1f, alpha))`; `if (a <= 0.001f) return;`
- Save `float prevPacked = oSB.getPackedColor();` and restore via `try { ... } finally { oSB.setPackedColor(prevPacked); }`.
- Draw using `Image pix = ImageManager.getImage(Images.pix255_255_255);` with `y - pix.getHeight()` pixel-height compensation (zero vertical displacement!) and `oSB.setColor(c.r, c.g, c.b, c.a * a)` (NEVER mutating shared `Color` constants, zero per-frame allocations!):
  - Dark-slate backdrop (`BAR_SLATE`, `#161E26` * `a`)
  - Subtle top header tint (`BAR_HEADER`, `#1E2933` * `a`, height `Math.min(h / 3, CFG.BUTTON_HEIGHT)`)
  - 1px steel left/right borders (`BAR_STEEL` * `a`)
  - 1px brass bottom border (`BAR_BRASS` * `a`)
  - 2px muted-gold top trim (`BAR_GOLD` * `a`, height `Math.min(2, h)`)

## Batch 16B — Smali Patcher for All 9 Deferred Legacy Popups (`scripts/v399s9_panel.py`)
Add `patch_phase16_final_legacy_banners(root)` invoked right after `patch_phase15_hoi4_shortcuts(root)` (standalone-callable on `v399s9d` smali):
1. **Six fading banners** (`Menu_InGame_War`, `Menu_InGame_AllianceInfo`, `Menu_InGame_CapitalMoved`, `Menu_InGame_CityFounded`, `Menu_InGame_GameSaved`, `Menu_InGame_VassalReleased`):
   - Replace legacy `line_32_off1` background draw blocks (exact ranges from Plan 16) with private `getPosX2()+p2`, `getPosY2()+p3`, `getWidth2()`, `getHeight2()` + `invoke-static/range {v1 .. v6}, GameUiPolish399s9;->drawLegacyBannerRectAlpha(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIIIF)V`.
   - Recreate downstream live registers `v9 = 1.0f`, `v10 = v8 * 1.0f`, `v11 = 1` cleanly using their original instructions!
   - Preserve `GameSaved` timer, `War`/`AllianceInfo` foreground decorations, tint/WHITE resets, and existing `.registers` counts.
2. **Two uncolonized banners** (`Menu_InGame_Uncolonized_BorderOrArmy`, `Menu_InGame_UncolonizedJust`):
   - Replace legacy background draw blocks (`233–643`, `177–587`) with `getPosX2()+p2`, `getPosY2()+p3`, `getWidth2()`, `getHeight2()`, `alpha = 1.0f`, calling `drawLegacyBannerRectAlpha`.
   - For `Uncolonized_BorderOrArmy`, explicitly restore `const v1, 0x3f266666` (`0.65f`) afterward so downstream font scaling at line 725 is 100% preserved!
3. **`Menu_InGame_RTO_Bot2`**:
   - Replace legacy `new_game_box` + brown separator block (`502–598`) with `getPosX()+p2`, `getPosY()+p3`, `getWidth()`, `getHeight()`, `alpha = 1.0f`, calling `drawLegacyBannerRectAlpha`.
   - Preserve 250ms slide animation (`455–501`), `:cond_25`, WHITE reset (`600–602`), `p3 + 1`, and `invoke-super`.

## Verification Criteria
- All 9 classes contain `drawLegacyBannerRectAlpha`, 0 overlap with `v399s9d` `DEX类变更.txt`.
- `verify_dalvik_regs.py` (`0/0` — critically verifies `v9/v10/v11/v1` live-out preservation!), `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs), independent `gpt-6.3-astra` `codex_verify` **PASS**.
