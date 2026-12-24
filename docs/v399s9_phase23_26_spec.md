# Phase 23 & 26 Spec: Desk Navigation, Scroll Memory, Country Panel & Unified Back

## Constraints
- Built atop `v399s9d` (`a9fc4d41...`) + Phases 10–22.
- Pass 2 compiles ONLY `Board400.java`, `DipView400.java`, `LawView400.java` (from `src/v399s6j-perf/`) and restores `BoardData400*`, `BoardLayout400*`, `DipDesk400*`, `DipLayout400*`, `LawDesk400*`, `LawLayout400*` from `v399s9d`. Therefore, Phase 23 MUST NOT add/change method signatures on those restored classes — keep all Phase 23 changes self-contained in `Board400.java`, `DipView400.java`, `LawView400.java`.
- Zero Java lambdas, zero new per-frame heap allocations, zero missing Chinese glyphs (stick to characters already present in `GameUiPolish399s9` / `CountryPanel*`), zero `Serializable` drift.

## Batch 23A: `src/v399s6j-perf/Board400.java`, `DipView400.java`, `LawView400.java`
1. `Board400.java`:
   - **Per-tab scroll memory**: store `private static final int[] TAB_SCROLL = new int[4]` (for tabs 0..3). On tab switch, save outgoing tab's `scroll` and restore incoming tab's saved `scroll` clamped to `[0, maxScroll]`. If the user taps the **already-active** tab, jump to `scroll = 0` (back to top).
   - **Return-tab memory on Back**: track `private static int LAST_TAB = -1` when switching tabs within `Board400`; when pressing Back (`keyDown`) while a previous tab exists in the same session, return to `LAST_TAB` (clearing `LAST_TAB = -1`), and a second Back (or explicit Close button) closes to the map cleanly. Reset `LAST_TAB = -1` on explicit Close.
2. `DipView400.java`:
   - **Stable country list column widths**: in `columns(...)`, compute deterministic proportional/clamped widths from the list panel width rather than varying by currently visible rows, eliminating horizontal column jitter while scrolling.
3. `LawView400.java`:
   - **Stable column widths**: in `columns(...)`, prevent a single outlier row from crushing all other rows; clamp category/info columns deterministically so names and action controls remain readable on narrow screens.

## Batch 26A: `src/v399s9-panel/CountryPanelTabs399s9.java`, `CountryPanelLayout399s9.java`, `CountryPanelInput399s9.java`
1. `CountryPanelTabs399s9.java`:
   - **Short-screen lower-panel floor**: in `syncLowerPanel()`, ensure short landscape screens preserve a clickable tab bar + at least 1 actionable row whenever physically possible without overlapping the minimap, instead of prematurely hiding all lower menus.
   - **Clear tab semantics**: clarify foreign tab labels if ambiguous (using only existing in-game Chinese glyphs).
2. `CountryPanelLayout399s9.java`:
   - Preserve usable minimum touch target heights and prevent oversized single rows from burying common management actions.
3. `CountryPanelInput399s9.java`:
   - Allow scroll events at viewport top/bottom boundaries to propagate cleanly instead of trapping input.
   - Preserve all existing action-index mappings, foreign focus restrictions, and safe confirmation flows.

## Batch 26B: `src/v399s9-panel/ModalGuard399s9.java`
1. In `handleBack()`:
   - Add the same system-dialog / soft-keyboard guard used by `routeTouch()` so Back is never swallowed while a system dialog or Android soft keyboard is active.
   - Close only the single topmost active modal layer per Back press (not nuking unrelated state), and preserve existing `Touch399s6b` compatibility.
