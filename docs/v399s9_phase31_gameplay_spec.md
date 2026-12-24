# Phase 31 Spec: Gameplay Logic Hardening (Trade, Peace Conference, Occupation & Battle Plans)

## Scope & Constraints
Fix 4 verified Major gameplay logic bugs and 2 Minor gameplay logic bugs uncovered by our multi-domain `gpt-6.3-astra` gameplay audits.
- Built directly atop `v399s9d` + Phases 10–30.
- Zero `Serializable` field changes, zero new UI clutter, zero Java lambdas, label-independent & idempotent smali patches.

## Batch 31A: `src/v399s9-panel/GameUiPolish399s9.java`
Add 1 pure static helper:
- `public static double sanitizePercent(double v)`:
  - Returns `0.0` if `Double.isNaN(v) || Double.isInfinite(v)`, else clamps to `[0.0, 100.0]`.

## Batch 31B: `scripts/v399s9_panel.py`
Add `patch_phase31_gameplay_logic_fixes(root: Path)` (invoked right after `patch_phase28_night_map_visuals(root)`):

1. **MAJOR-1 — `CampaignTrade.smali` (`baseLabor(I)D`, lines ~481–503)**:
   - After computing consumer-adjusted `base = max(0, civilianFactories - consumerUsed)`, invoke `Kr398g.capacity(I, D)D` with `(civId, base)` so civilian factories reserved by active projects cannot be double-spent by manual or automatic imports.
2. **MAJOR-2 — `WarDiplomacyRules.smali` (`handlePeaceTap`, lines ~3829–4005)**:
   - When `makeDemand_Province()` returns `false` on a counterbid, roll back the counterbid cleanly (restore previous bidder's demand, points, ownership, availability, and bid metadata) and return `false` without displaying a success message.
3. **MAJOR-3 — `WarDiplomacyRules.smali` (`handlePeaceTap`, lines ~4008–4052)**:
   - When normal territorial selection removes an existing DMZ on that province, refund the DMZ cost (`max(1, provinceValue / 5)`) to the original DMZ payer exactly once (matching explicit DMZ cancellation at lines ~3515–3528).
4. **MAJOR-4 & Minor — `Occ340.smali` (lines ~1934–2025, ~2194–2219)**:
   - Sanitize resistance and compliance through `GameUiPolish399s9.sanitizePercent(D)D` so NaN cannot survive clamping or suppress uprisings.
   - Right after calling `revolt()` at ~L2197, check whether ownership actually transferred (i.e. province `getCivID() != occupierCivId`); if the uprising failed / caught an exception without transferring ownership, skip clearing the occupation state & garrison.
5. **Minor — `BattlePlans.smali` (lines ~5511–5540)**:
   - When updating an assigned plan with objectives, branch on the plan's `enabled` flag: if already enabled, set an active status string (using only existing in-game Chinese glyphs, e.g. `"已更新战线；执行中"`) instead of `"已更新战线；点击启动即可"`.
