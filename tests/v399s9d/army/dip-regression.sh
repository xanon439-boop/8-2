#!/usr/bin/env bash
# 旧外交测试自建了缩略师数据。只在临时目录补齐真实 DEX 已有的字段，沿用原脚本和全部断言。
set -euo pipefail
repo=$(cd "$(dirname "$0")/../../.." && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/army-dip.XXXXXXXX")
trap 'find "$work" -depth -delete' EXIT
mkdir -p "$work/tests/v399s9b" "$work/tests/v399s9c"
ln -s "$repo/assets" "$work/assets"
ln -s "$repo/tests/v399s9-fixes" "$work/tests/v399s9-fixes"
cp -R "$repo/tests/v399s9c/dip" "$work/tests/v399s9c"
cp -R "$repo/tests/v399s9b/dip" "$work/tests/v399s9b/"
old="$work/tests/v399s9b/dip/VolAudit.java"
sed -i -e 's/static class State {/static class State { List<BattlePlans.Plan> battlePlans=new ArrayList<>();/' \
    -e 's/static class Division {/static class Division { int retreatShipTurn,retreatWait,retreatProgress,retreatEnemy,ferryCoast,travelEnemy,marchEnemy,marchWait;boolean retreatCoastal,marchAttack;String marchBlocked;long stagingRoute180,staged180,retreatLanding;/' "$old"
sed -i -e 's/static class State {/static class State { Map<Long,Long> armyMembers=new HashMap<>();/' \
    -e 's/static class Division {/static class Division { int retreatSettledTurn;long retreatPacket180,retreatRoute162;/' \
    "$old" "$work/tests/v399s9c/dip/events/ForeignRetreat.java"
bash "$work/tests/v399s9c/dip/run.sh" "$(realpath "$1")" "$(realpath "${2:-/tmp/s9b/release/game.jar}")"
