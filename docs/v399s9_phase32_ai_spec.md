# Phase 32 Spec: AI Warfare, Economy & Peace-Conference Hardening

## Scope & Constraints
Fix 4 verified Major AI logic defects uncovered by our 4-way `gpt-6.3-astra` AI audit without touching `Serializable` fields or re-enabling intentionally disabled `v399s9d` legacy routines.
- Built atop `v399s9d` + Phases 10–31.
- All patches in `scripts/v399s9_panel.py` inside `patch_phase32_ai_fixes(root: Path)` (invoked right after `patch_phase31_gameplay_logic_fixes(root)`), label-independent and idempotent.

## 4 Verified AI Fixes
1. **AI-M1 — `Army333.smali` (`distribute(...)`, lines ~1085–1216)**:
   - On a failed march for one division to a destination, do NOT overwrite the destination's target quota with its current troop count (which cancelled reinforcement for all other reachable divisions). Instead, break/skip this division cleanly without destroying the destination's quota so subsequent divisions can still reinforce the front (and preserve loop termination with zero infinite retries!).
2. **AI-M2 — `Army333.smali` (`allies(...)`, lines ~299–410)**:
   - Pass the calculated 40% allied troop allocation cap (`round(totalDivisions * 0.4)`) into `distribute(...)` instead of `0x7fffffff` (or clamp the total allied dispatches to that cap) so AI does not send 250% of its cap and strip its homeland bare.
3. **AI-M3 — `TradeBudget399s.smali` (`buy(...)`, lines ~22–120)**:
   - For AI-controlled civs ONLY (never player civs!), when available remaining trade labor is `>= 2`, reserve 1 civilian factory for industrial construction (`cap = min(cap, remaining - 1)`) so AI continues building factories during prolonged wartime resource shortages while still importing critical resources.
4. **AI-M4 — `PeaceTreaty_Data.smali` (candidate filter around lines ~955–975)**:
   - Replace raw `iProvinceValue` affordability check with `WarDiplomacyRules.provinceCost(III)I` (side-effect-free adjusted cost including 50% core discount, 30% occupation discount, and 150% remote surcharge), so AI claims affordable discounted cores/occupied provinces AND never picks unaffordable 150% remote provinces that trigger recursive retry / wiped victory points.
