# v399s9 Phase 15 Spec — HOI4 Production Acceleration & First-Screen Priority Ordering (Budget, Map Modes, Build)

## Base
Built directly atop our unified `v399s9d + Phase 10–14` baseline (zero overlap with `v399s9d` `DEX类变更.txt`, zero `Serializable` drift, zero element-index changes).

## Batch 15A — Pure-Java Y-Reordering Helpers (`src/v399s9-panel/GameUiPolish399s9.java`)
Add 3 static helpers that ONLY update `MenuElement.setPosY(int)` while strictly preserving `List` order (indices) and paired same-Y buttons (zero lambdas, safe against null/empty lists and hidden/zero-height elements):

1. `public static void reorderBudgetMenuElements(List<MenuElement> elems)`
   - Guard: `if (elems == null || elems.size() <= 17) return;`
   - Identifies the top Y start (`minY`) among visible non-background rows (excluding the full-height transparent background element at index 20 if `elems.size() > 20`).
   - Groups elements that share the same original `getPosY()` (e.g., slider + label or paired buttons on the same row) into visual rows, preserving original order within each row.
   - Moves the rows containing **Taxes (index 11) → Goods (index 13) → Investments (index 17)** (and their immediately preceding header/label rows if adjacent) to the very top starting at `minY`, followed by all remaining visible rows in their original relative order!
   - Keeps disabled/hidden elements (`!getVisible()` or `getHeight() <= 0`) and the full-menu transparent background (index 20) untouched!

2. `public static void reorderMapModesElements(List<MenuElement> elems)`
   - Guard: `if (elems == null || elems.size() < 23) return;`
   - Groups elements by original `getPosY()` (preserving any paired elements on the same row).
   - Floats the 5 essential HOI4 map modes to the very top visible rows in order:
     1. **政治** (index `0`)
     2. **外交** (index `22`)
     3. **补给** (index `15`)
     4. **抵抗 / 占领区** (element whose class name ends with `Desk348$Mode` and is not sea mode — check first visible `Desk348$Mode`; if absent, fallback to **建筑** index `10`)
     5. **地形** (index `13`)
   - Stacks all remaining visible rows cleanly below them using each row's actual `maxHeight + CFG.PADDING`, keeping hidden/retired elements untouched!

3. `public static void reorderBuildMenuElements(List<MenuElement> elems)`
   - Guard: `if (elems == null || elems.isEmpty()) return;`
   - Groups elements sharing the same original `getPosY()` (so every building button and its paired Destroy button move together as one atomic row!).
   - Assigns priority tier by class name (checking `e.getClass().getName()`):
     - Tier 0: Fort (`Menu_InGame_Build$2` / `$3`)
     - Tier 1: Farm (`Menu_InGame_Build$8` / `$9`)
     - Tier 2: Workshop (`Menu_InGame_Build$10` / `$11`)
     - Tier 3: Armoury (`Menu_InGame_Build$14` / `$15`)
     - Tier 4: Factory (`FactoryConstruction`)
     - Tier 5: all remaining visible rows in their original relative order
   - Repacks visible rows top-to-bottom starting from original `minY` with each row's original vertical spacing (`maxH + CFG.PADDING` or original row gap), keeping all `List` indices 100% unchanged!

## Batch 15B — Surgical Smali Hooks (`scripts/v399s9_panel.py`)
Add `patch_phase15_hoi4_shortcuts(root)` invoked right after `patch_phase14_subclasses_and_trade_drag(root)` (standalone-callable on `v399s9d` smali):
1. `Touch397s.smali`: change long-press hold tick interval `0x5f` (95ms) -> `0x32` (50ms) at line ~81 (2-second hold allocates 81 instead of 25 factories/dockyards while preserving 350ms threshold, ±1 single taps, and scroll cancellation!).
2. `Menu_InGame_FlagAction_Budget.smali`: immediately before `initMenu` (~line 2417, passing `v9`), insert `invoke-static {v9}, GameUiPolish399s9;->reorderBudgetMenuElements(Ljava/util/List;)V`.
3. `Menu_InGame_MapModes.smali`: immediately before `initMenu` (~line 269–271, passing `v0`), insert `invoke-static {v0}, GameUiPolish399s9;->reorderMapModesElements(Ljava/util/List;)V`.
4. `Menu_InGame_Build.smali`: immediately before `initMenu` (~line 4528–4530, passing `v7`), insert `invoke-static {v7}, GameUiPolish399s9;->reorderBuildMenuElements(Ljava/util/List;)V`.

## Verification Criteria
- Built atop `v399s9d` with Phases 10–15 applied, 0 overlap with `v399s9d` `DEX类变更.txt`.
- `verify_dalvik_regs.py` `0/0`, `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs), independent `gpt-6.3-astra` `codex_verify` **PASS**.
