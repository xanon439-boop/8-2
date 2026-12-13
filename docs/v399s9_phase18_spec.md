# v399s9 Phase 18 Spec — Remove Field Marshals / Army Groups + Simplified HOI4 Mobile Land Warfare

## Base
Built directly atop our unified `v399s9d + Phase 10–17` baseline (zero `Serializable` drift, zero overlap with `v399s9d` `FieldTouch` / `ArmySlots` / `Roster399s9d` / `AssignBar400`).

## Patcher Function (`scripts/v399s9_panel.py`)
Add `patch_phase18_simplified_land_warfare(root)` invoked right after `patch_phase17_outliner_and_hud_polish(root)` (standalone-callable on `v399s9d` smali after Phases 10–17):

1. **Remove Field Marshals / Army Groups (`Command376.smali` + `GroupStrip379a.smali` check)**:
   - `Command376.smali` `draw(SpriteBatch)V`: immediately after lines ~577–584 reset `hitCount = 0` and `drawn = null`, insert `return-void` so the marshal/group bar, group cards, and `+ 集团军群（元帅）` are never rendered. Preserve `Command376.drawCard` (individual armies), `prepareCards`, `groupColor`, `cancelTouch`.
   - `Command376.smali` `down`, `move`, `pinch`, `up`: preserve the initial `Pick368` delegation call at lines ~472, 1948, 2030, 2369 and immediately `return v0` (its boolean result), preventing any group-bar hit interception or `Command375Ui.groups()`/`group(J)` activation while keeping all `Pick368` division selection intact.
   - Check `GroupStrip379a.smali` and `Army378Detail.smali`: if any residual visible "集团军群" / "元帅" entry exists, hide/disable it cleanly without breaking existing indices or `v399s9d` logic.

2. **Eliminate Duplicate Army Creation Entry (`FormationDockUi.smali`)**:
   - Keep the single persistent bottom `+` army creation tile.
   - In `FormationDockUi.smali` `showGroups` picker (~lines 4526–4685): remove the duplicate `+ 新集团军` button from the overflow picker while keeping pagination (`上一页`/`下一页`), selectable armies, and click-index dispatch 100% synchronized!
   - Preserve `GameUiPolish399s9.drawArmyCardPlate`, Phase 11 dock centering, Phase 11 B1 touch-index clamp, and Phase 12 320ms repeat-tap deselection!

3. **Simplify Combat Command Bar (`Army378.smali`)**:
   - In `Army378.smali` (`prepareDesk` / `actionLabel` / `tap` around lines 1954–2067): remove the destructive `解散` (Disband) button from the primary combat command row so players never accidentally disband an army mid-battle, while strictly preserving original action index dispatch for all remaining combat controls (`前线`, `进攻线`, `执行/暂停`, `撤销`, `详情`, `返回`)!
   - Leave `AssignBar400.smali`, `AoCGame.smali`, `FieldTouch.smali`, `ArmySlots.smali`, `Roster399s9d.smali` 100% untouched.

## Verification Criteria
- Built directly atop `v399s9d` (`classes.dex`) with Phases 10–18 applied cleanly.
- `verify_dalvik_regs.py` (`0/0`), `full_dex_audit.py` (`resolve.py missing=0`, `0` missing glyphs), `0` `Serializable` drift.
- Independent `gpt-6.3-astra` (`high`) `codex_verify` returns **PASS** (0 Blocker, 0 Major).
