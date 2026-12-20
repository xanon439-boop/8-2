# HANDOFF_CODEX_v399s57

- **Branch**: `codex/v399s15-hoi4-complete`
- **Build Script**: `scripts/build_v399s57.py`
- **Release DEX**: `release/v399s57/classes.dex` (`bd552f93b76013a55de013b983d1a4acc2169d1f78d0714fa4bc73f1da25ae50`)
- **Release ZIP**: `release/v399s57/AoC2_v399s57_DEX.zip` (`e6500ba7ccc1685f99a993a96ba23ef654789eada32d0755cf2d9b22d5118739`)
- **Desktop APK**: `The Moe Reich_v399s57_v2signed.apk` (zipalign + apksigner v2/v3 verified, 39/39 authentic HOI4 single-frame PNGs)
- **Independent Review**: `gpt-6.3-astra` `codex_verify` PASS ×2 (Blocker 0 / Major 0 / Minor 0)
- **Next Option B Step (`v399s58`)**: Hourly land marches (`PhaseSettlement.settleMarch`) & hourly combat micro-steps (`DivisionCombat` / `Daily398t`) plugged into `HourlyScheduler399s57` + `Clock399s43.markCombatHour/remainingCombatHours`.
