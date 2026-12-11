# v399s9 Phase 6 — 全面简化弹窗路径与看板原地秒切规格书

Status: **FROZEN (Co-designed with GPT-6.2-Sol — 1-Tap In-Place Controls & Zero-Ping-Pong Quick-Jump)**

## 0. Hard Invariants

1. Zero `.field` drift on all `Serializable` / vanilla classes vs `v399s8`.
2. Zero synthetic lambdas / method references in all modified/new classes.
3. Zero Dalvik `VerifyError`: ALL modified/new methods must pass `verify_dalvik_regs.py` (`undefined_reg_uses=0, live_after_mismatches=0`).
4. Whole-package `tools/resolve.py` (all 8,237 classes) reports `missing 0`; whole-package font glyph audit reports `0` missing non-ASCII glyphs.
5. Every custom draw method restores `SpriteBatch` color cleanly in `finally`.
6. Two Golden UX Rules (co-designed with GPT):
   - **Rule 1 (In-Place Execution)**: Instant toggles / single-step commands (auto-build civilian, auto-build military, auto-expand dockyard, synthetic refinery queue/cancel, auto-fill idle research) execute **IN-PLACE** without closing `Board400`, immediately refresh state & preserve clamped `scroll`, and show receipt text in `Board400.notice(...)`.
   - **Rule 2 (Clean Handoff)**: Detail & cross-desk jumps (`HOT_QUICK` footer bar + detail card/row buttons) cleanly call `clearView()` then launch the verified target desk/modal with zero click-through and zero double-modal overlap.

---

## 1. Mutually Exclusive Implementation Batches

### Batch 6A — Law & Intel Clean Cold-Start Entry Points (`src/v399s6j-perf/LawDesk400.java` + `src/v399s9-panel/IntelPanel399s9.java`)
1. **`LawDesk400.java`**:
   - Keep `openParties()`, `openParty(...)`, `openOcc(int, Runnable)`, and `openTrade()` (which opens raw-materials TradeDesk400 with return-to-Law callback) **100% intact** for existing callers!
   - Add two clean cold-start entry points for `Board400`:
     - `static boolean openLaws()`: clears any stale pending confirmation return state (`clearPending()`), opens `Law400.PARTY` if `Law400.partyState(self()) != null`, else falls back to `Law400.TRADE` (so nations without party state can still open the Law Desk cleanly!), reusing existing `show(...)` / exception safety / mutual exclusion.
     - `static boolean openTradeLaw()`: clears any stale pending return state (`clearPending()`), opens `Law400.TRADE` directly via `show(Law400.TRADE, null)`.
2. **`IntelPanel399s9.java`**:
   - Keep `public static void open(SliderMenu source)` 100% intact!
   - Add `public static boolean openForCiv(int target)`: verifies `CFG.game != null && CFG.menuManager != null && FrontlineRules.valid(target) && CFG.game.getCiv(target) != null`, opens `IntelPanel399s9` directly for `(DiplomaticIntel.viewer(), target)`, activates `ModalGuard399s9.activate(manager, panel, panel.header.getHeight())`, and returns `true` (or `false` if unavailable). Zero lambdas/method refs.

### Batch 6B — Board Data, Actions, Layout & In-Place Transactions (`src/v399s6d-board/BoardData400.java` + `src/v399s6d-board/BoardLayout400.java` + `src/v399s6j-perf/Board400.java`)

3. **`BoardData400.java`**:
   - All new fixed action IDs MUST stay strictly `< ACT_FLEET` (`100`):
     - In-place actions (whitelist via `static boolean inPlace(int action)`):
       * `ACT_AUTO_CIV = 31` (`IndustryRules.toggleAuto(me, false)`)
       * `ACT_AUTO_MIL = 32` (`IndustryRules.toggleAuto(me, true)`)
       * `ACT_AUTO_DOCK = 33` (`NavalRules.toggleAutoDockyard(me)`)
       * `ACT_REF_QUEUE = 34` (`Res340.queue(me)`)
       * `ACT_REF_CANCEL = 35` (`Res340.cancel(me)`)
       * `ACT_AUTO_RESEARCH = 36` (`Research310.autoFill(me)`)
     - New detail / quick-jump actions (handoff after `clearView()`):
       * `ACT_PARTY = 41` (`PartyPanel399s9.open(g, me)` — verify `PartyPolitics.state(me) != null`, else return `"本国暂无政党数据"`)
       * `ACT_SPIRITS = 42` (`SpiritPanel399s9.open(me, 0)`)
       * `ACT_INTEL = 43` (`IntelPanel399s9.openForCiv(me)` -> `null` or `"当前无法打开国力情报"`)
       * `ACT_LAW_ALL = 44` (`LawDesk400.openLaws()` -> `null` or `"当前无法打开法律面板"`)
       * `ACT_LAW_TRADE = 45` (`LawDesk400.openTradeLaw()` -> `null` or `"当前无法打开贸易法"`)
       * `ACT_TECH = 46` (`TechView.open()`)
       * `ACT_DIP = 47` (`DipDesk400.openTab(me)` -> `null` or `"当前无法打开外交面板"`)
       * `ACT_ARMY = 48` (`ArmyDesk400.openPool()` -> `null` or `"当前无法打开陆军调拨面板"`)
   - **建设页 (`INDUSTRY`) Card Order (clean 2-column pairing)**:
     - Pair 1: **`民用工厂（民工）`** | **`自动施工总控`**
       * `自动施工总控` card (header button `建造 ›` -> `ACT_BUILD`):
         - Row 1: `自动建民用工厂` — value `开` (`GOOD`) / `关` (`DIM`), `.action(ACT_AUTO_CIV)`, detail `"点按原地切换，下次结算自动排单"`
         - Row 2: `自动建军用工厂` — value `开` (`GOOD`) / `关` (`DIM`), `.action(ACT_AUTO_MIL)`
         - Row 3: `自动扩建船坞` — value `开` (`GOOD`) / `关` (`DIM`), `.action(ACT_AUTO_DOCK)`
         - Optional status detail from `IndustryRules.autoStatus(me)` (guarded with `try/catch`).
     - Pair 2: **`军工与船坞`** | **`库存与产出`**
       * `库存与产出` card keeps existing 4 rows (`装备总库存`, `燃油`, `上回合产量`, `占领区产能`), AND inside a separate `try/catch` appends synthetic refinery controls:
         - Line: `新建合成炼油厂` — value `"已建 " + built + " · 在建 " + queued + " / 上限 " + cap`, `.action(ACT_REF_QUEUE)` (tone `GOOD` if `built + queued < cap` else `DIM`, detail `"提供合成石油与橡胶，点按原地排队 +1 座"`).
         - Only when `queued > 0`: Line `取消 1 座在建炼油厂` — value `"在建 " + queued + " 座"`, `.tone(BAD).action(ACT_REF_CANCEL)`.
     - Row 3 (odd card): **`建造队列`**
   - **政治页 (`POLITICS`) Card Order (perfect 3 pairs = 6 cards!)**:
     - Pair 1: **`政府`** | **`国策`**
       * `政府` card gets header button `"国力情报 ›"` -> `ACT_INTEL`!
       * Always include a clickable `执政党` row (`.action(ACT_PARTY)`) — even when party summary is absent, show readable `"查看政党"` label!
       * Add `民族精神` row (counting `bonus != null && bonus.BONUS_TYPE == CivBonus_Type.BONUS` safely) showing `count + " 项"` (or `"暂无"`), `.action(ACT_SPIRITS)`!
     - Pair 2: **`法案`** | **`内阁顾问`**
       * `法案` card gets header button `"法案总台 ›"` -> `ACT_LAW_ALL`!
       * Split `贸易法 · 占领法` into TWO separate 1-tap rows:
         - `贸易法` (value = current trade law name) `.tone(GOLD).action(ACT_LAW_TRADE)`
         - `占领法` (value = current occupation law name) `.tone(GOLD).action(ACT_OCC)`
       * Keep `经济法案` (`ACT_ECONOMY`) and `征兵法案` (`ACT_CONSCRIPTION`) intact!
     - Pair 3: **`决议`** | **`科研快捷`**
       * `科研快捷` card has header button `"科技树 ›"` -> `ACT_TECH`!
       * Reads `Research310.summary(me)` (inside `try/catch`) to display current research status lines.
       * Adds 1-tap in-place row `一键安排空闲科研` — value `"自动填槽"`, `.tone(GOOD).action(ACT_AUTO_RESEARCH)`, detail `"点按自动填满全部空闲科研槽位"`.
   - **海军页 (`NAVY`)**:
     - Inside `海军概况` card:
       * Keep explicit clickable `造舰` row (`used + " / " + s.dockyards + " 座"`, `.action(ACT_SHIPS)`, detail `"点按打开造舰与船坞分配"`).
       * Add 1-tap in-place row `自动扩建船坞` (`开` `GOOD` / `关` `DIM`, `.action(ACT_AUTO_DOCK)` — exact same toggle action as Industry page!).
   - **In-Place Receipt Messages** (`runInPlace(int me, int action)` or `run(Page p, int action)`):
     - `ACT_AUTO_CIV`: `String msg = IndustryRules.toggleAuto(me, false);` -> return non-empty `msg` or `(IndustryRules.autoEnabled(me, false) ? "已开启自动建民用工厂" : "已关闭自动建民用工厂")`.
     - `ACT_AUTO_MIL`: `IndustryRules.toggleAuto(me, true)`.
     - `ACT_AUTO_DOCK`: `NavalRules.toggleAutoDockyard(me)`.
     - `ACT_REF_QUEUE`: `Res340.queue(me) ? "已排队新建 1 座合成炼油厂" : "当前无法新建合成炼油厂（可能已达上限或条件不足）"`.
     - `ACT_REF_CANCEL`: `Res340.cancel(me) ? "已取消 1 座在建合成炼油厂" : "当前没有可取消的在建炼油厂"`.
     - `ACT_AUTO_RESEARCH`: `int n = Research310.autoFill(me); return n > 0 ? "已自动安排 " + n + " 项空闲科研" : "本次未安排科研（无空闲槽位或暂无可研项目）";`.

4. **`BoardLayout400.java`**:
   - Add `static final int HOT_QUICK = 5;` and static final quick-jump definitions (6 items in fixed order):
     * Labels: `{"生产", "贸易", "外交", "陆军", "科研", "国策"}`
     * Actions: `{BoardData400.ACT_PRODUCTION, BoardData400.ACT_TRADE, BoardData400.ACT_DIP, BoardData400.ACT_ARMY, BoardData400.ACT_TECH, BoardData400.ACT_FOCUS}`
   - Add footer layout fields to `Layout`: `int quickCount; int noticeX; int noticeW;` (keeping `footY`, `footH`, `x0`, `x1`).
   - **Unified Footer Sizing (shared by BOTH `usable(Params, Measure)` and `compute(...)`!)**:
     * Keep existing `usable(Params p)` overload delegating cleanly using a safe default width estimator (or pass `MEASURE` from `Board400`!).
     * Left quick buttons + right notice strip on the SAME footer row:
       - Button height `quickH = Math.max(touch, th + pad * 2)` (`>= 48dp`), button width `Math.max(touch, measure(label) + pad * 4)`, gap between buttons `gap = dp(density, 8)`.
       - Reserve right notice net text width `>= dp(density, 160)` PLUS notice horizontal padding (`pad * 4`) PLUS gap (`gap`) between buttons and notice!
       - Pick highest tier in `{6, 4, 2, 0}` where ALL `tier` buttons fit on the left AND notice still has `>= dp(density, 160)` net text width AND body height with `footH = quickH` still meets `bodyH >= (th + pad) * 3`!
       - If vertical space with `quickH` would fail `bodyH >= (th + pad) * 3`, drop to `tier = 0` with original pure-notice `footH = Math.max(dp(density, 28), th + pad * 2)` so narrow/short screens (like 800×480 at high density) NEVER lose Board usability!
       - Register complete unclipped `HOT_QUICK` hots (`arg = actionId`, `arg2 = index`) in `r.hots`, all strictly inside `[x0, x1] x [footY, footY + footH]` with `w >= 48dp, h >= 48dp`, `8dp` gaps!

5. **`Board400.java`**:
   - **Press-Time Snapshot Validation & Atomic In-Place Commit**:
     * On pointer down (`down`), record `pressData = data`, `pressPage = page`, `pressTurn = turn`, `pressAction = resolvedAction(pressed)` (for `HOT_CARD` / `HOT_LINE` / `HOT_QUICK`), `pressScreenKey = key`.
     * On release (`up`), if `!stillValid()` close & consume; if `Game_Calendar.TURN_ID != pressTurn` discard tap, trigger clean refresh, show `notice("回合已更新，请重新点击")`; if `pressData != data || pressPage != page` discard stale tap!
     * Dispatch `HOT_QUICK` directly by its action ID (`h.arg`) BEFORE card/line index dispatch!
     * For `BoardData400.inPlace(action)`:
       - Keep `open == true`, keep `page`, capture `int oldScroll = scroll; int sessionTurn = turn; int sessionMe = me; Game sessionGame = (Game) gameRef;`.
       - Execute the rule ONCE inside `try/catch`; if it throws, set `ruleMsg = "操作结果未确认"` and still attempt read-only state refresh (NEVER replay the rule!).
       - Verify session is still valid (`open && CFG.game == sessionGame && self() == sessionMe && ArmyDesk.panel == null`); if turn changed during execution, refresh to new turn without replaying!
       - Rebuild `BoardData400.Page nextData = BoardData400.build(page, sessionMe);` and `BoardLayout400.Layout nextLayout = ...` into LOCAL variables first; compute `int nextScroll = Math.max(0, Math.min(oldScroll, nextLayout.maxScroll));`, recompute/finalize layout with `nextScroll` so `key.scroll == nextScroll`, and atomically publish `data`, `turn = nextData.turn`, `builtAt`, `builds`, `scroll = nextScroll`, `cached`, `key`, `bodyStale = false`, `notice(ruleMsg)`!
       - If rebuild/layout throws: keep old `data` for display, set `bodyStale = true` (disabling `HOT_CARD` / `HOT_LINE` body actions until next successful refresh; Close, Tabs, and `HOT_QUICK` remain usable!), record `retryAt` throttle, and show `notice(ruleMsg + " · 数据暂未刷新")`!
     * Also fix `ensureFresh()` so `turn` is only updated AFTER `BoardData400.build(...)` + layout succeeds!
     * For non-in-place (detail / quick-jump) actions: call `clearView()`, then `BoardData400.run(p, action)`, show `FieldTouch.note(why)` if non-null, and `redraw()`!
   - **Render Footer Quick-Jump Pills**:
     * In `drawFooter(SpriteBatch b, BoardLayout400.Layout l)`: draw each `HOT_QUICK` button using HOI4 steel-brass pill styling (`BTN` / `BTN_DOWN` fill, `BRASS` edge, crisp `TEXT` centered), and draw the notice strip in `[l.noticeX, l.x1]` with `l.noticeW`!
     * Visually distinguish active/ON in-place rows cleanly (existing `GOOD` green `开` vs `DIM` `关` + `›` / toggle indicator).
   - Zero lambdas/method refs; preserve `SpriteBatch` color restore in `finally`.
