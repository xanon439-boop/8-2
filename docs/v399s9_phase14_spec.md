# v399s9 Phase 14 Spec — 18 Slider Subclasses Smoothing + Trade Desk Axis-Locked Seller Drag

## Base
Built directly atop our unified `v399s9d + Phase 10–13` baseline (zero overlap with `v399s9d` `DEX类变更.txt`, zero `Serializable` drift).

## Batch 14A — Seller-Drag State Engine (`src/v399s9-panel/GameUiPolish399s9.java`)
Add static zero-allocation seller-drag state & helpers (exact public static signatures):
- States: `IDLE (0) -> PENDING (1) -> HORIZONTAL (2) / VERTICAL (3)`.
- `public static void beginTradeSellerDrag(int rowIdx, int civId, String sellerKey, int tab, int startLots, boolean canPlus, int downX, int downY)`
  - Sets `max = canPlus ? 100000 : Math.max(0, startLots)` (`CampaignTrade.MAX_LOTS = 100000`), `preview = Math.max(0, startLots)`, `state = PENDING`.
- `public static int moveTradeSellerDrag(int x, int y)`
  - Returns: `0` = not active/vertical (delegate to legacy scroll), `1` = pending (suppress scroll until axis resolves), `2` = horizontal locked (preview updated, caller should redraw & return!).
  - Uses `dp10 = Math.max(10, Touch399s6b.dp(10))` dead zone and `dp12 = Math.max(12, Touch399s6b.dp(12))` per lot.
  - Locks `HORIZONTAL` when `Math.abs(dx) > dp10 && Math.abs(dx) * 5 > Math.abs(dy) * 7`; locks `VERTICAL` when `Math.abs(dy) > dp10 && Math.abs(dy) >= Math.abs(dx)`.
  - Once `HORIZONTAL`, computes signed delta from `(dx > 0 ? dx - dp10 : dx + dp10) / dp12` clamped to `[0, max]`.
- `public static boolean isTradeSellerDragHorizontal()`
- `public static int getTradeSellerDragRow()`
- `public static int getTradeSellerDragCiv()`
- `public static String getTradeSellerDragKey()`
- `public static int getTradeSellerDragTab()`
- `public static int getTradeSellerDragStartLots()`
- `public static int getTradeSellerDragPreviewLots()`
- `public static int tradeSellerDragPreview(int civId, String sellerKey)`
  - Returns preview lots (`>= 0`) iff `state == HORIZONTAL` and `civId == activeCiv` and (`activeKey == null ? sellerKey == null : activeKey.equals(sellerKey)`), else `-1`.
- `public static void endTradeSellerDrag()`
  - Resets `state = IDLE`, clears key/row/civ/preview.

## Batch 14B — Trade Desk Seller Drag Visual Preview (`src/v399s3-trade/TradeDeskView400.java`)
- In both compact (`~270–274`) and standard (`~399–424`) seller row rendering:
  - Query `int preview = GameUiPolish399s9.tradeSellerDragPreview(s.civ, s.key);` (check exact field name for seller key in `TradeDeskData400$Seller` — if `s.key` or `s.civ` only, use the verified field!).
  - When `preview >= 0`: draw a crisp inset HOI4 emerald fill bar (`denom = Math.max(10, Math.max(s.lots, preview))`) with thin brass outline behind the row text/controls, and display `preview` as the live lot count in the lots column / compact line!
  - Zero per-frame allocations, zero lambdas.

## Batch 14C — Smali Patcher (`scripts/v399s9_panel.py`)
Add `patch_phase14_subclasses_and_trade_drag(root)` invoked right after `patch_phase13_silky_sliders_and_flattening(root)` (standalone-callable on `v399s9d` smali):
1. **18 Slider Subclasses (105 draw reads + 2 `updateSlider` overrides)**:
   - Programmatically hook all 105 `iget D, R, L.../Slider;->iCurrentPosX:I` reads inside `draw` / `drawSliderBG` across all 18 classes (`Slider_Age`, `Slider_BG_CNG`, `Slider_CrossTheBorder`, `Slider_Defensive`, `Slider_FlagAction`, `Slider_FlagAction_Clear`, `Slider_FlagAction_Clear_Flag`, `Slider_FlagAction_Clear_Flag_Tribute`, `Slider_FlagAction_Date`, `Slider_FlagAction_Gold`, `Slider_FlagAction_Military`, `Slider_FlagAction_Taxes`, `Slider_Guarantee`, `Slider_MilitartAccess`, `Slider_Pact`, `Slider_Relations`, `Slider_Relations2`, `Slider_Truce`) with `invoke-static {R, D}, ...->getSmoothSliderPosX(...)` + `move-result D`.
   - Gate `Slider_FlagAction_Date.updateSlider(I)V` (`.registers 2` -> `4`) and `Slider_CrossTheBorder.updateSlider(I)V` on unchanged `getCurrent()` while preserving `p1 < 0` initialization.
2. **Trade Desk Axis-Locked Seller Drag (`TradeDesk400.smali`)**:
   - `touchDown` (`~3546–3558`): on unoccupied seller row body (excluding gaps and `-`/`+` hot zones), call `beginTradeSellerDrag(...)`.
   - `touchMove` (`~3628`): call `moveTradeSellerDrag(x, y)`; if `1` (pending) return without scrolling; if `2` (horizontal) set `dragged=true`, `listDrag=false`, call `redraw()`, and return; if `0` fall through to legacy vertical scrolling.
   - `touchUp` (`~3733` before reset): if `isTradeSellerDragHorizontal()`, snapshot state, validate tab/row/civ/key/startLots, reset touch (`endTradeSellerDrag()`), and if `target != startLots`, invoke `setLots(seller, target - startLots)` once and return!
   - `resetTouch` (`~2230–2233`): call `endTradeSellerDrag()` alongside `endTradeSliderDrag()`.

## Verification Criteria
- Exactly 105 subclass draw hooks + 2 override guards + TradeDesk400 seller drag hooks verified.
- `verify_dalvik_regs.py` `0/0`, `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs), independent `gpt-6.3-astra` `codex_verify` **PASS**.
