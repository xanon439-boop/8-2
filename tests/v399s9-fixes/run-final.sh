#!/bin/bash
set -eu
dex=$(realpath "$1")
game=$(realpath "$2")
api=$(realpath "$3")
art=$(realpath "$4")
r8=$(realpath "$5")
assets=$(realpath "$6")
mkdir -p "$7"
logs=$(realpath "$7")
cd "$(dirname "$0")"
sha256sum "$dex" "$game"
kr=$assets/map/Earth/scenarios/kaissreich
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
testcase(){
 name=$1;shift
 rc=0
 "$@" > "$logs/$name.log" 2>&1 || rc=$?
 echo "EXIT $rc" >> "$logs/$name.log"
 echo "$name $rc"
 return "$rc"
}
laws(){
 javac -encoding UTF-8 -cp "$game" -d "$tmp" first/LawRuleProbe.java first/RuleHost.java && java -cp "$tmp:$game" age.of.civilizations2.jakowski.lukasz.LawRuleProbe "$assets"
}
art_args=("$dex" "$game" "$api" "$art" "$r8")
failed=0
testcase art bash core/art.sh "${art_args[@]}" "$PWD/first" &
p=$!
testcase spirit bash law/run.sh "$game" "$kr/kaissreich_CONTENT.json" || failed=1
testcase laws laws || failed=1
testcase diplomacy bash first/diptest/run.sh "$game" || failed=1
wait $p || failed=1
testcase shortcuts bash shortcuts/run.sh "$game" || failed=1
testcase oldtouch bash oldtouch/run.sh "$game" || failed=1
for name in scenario reload layout dip trade market; do
 testcase "$name-art" bash core/art-more.sh "${art_args[@]}" "$name" || failed=1
done
testcase army bash army/run.sh "$game" "$assets" || failed=1
testcase focusgraph python3 core/focus_graph.py "$kr/kaissreich_FOCUSES.json" || failed=1
javac -cp "$game:$api" -d "$tmp" core/TreeProbe.java core/UnionFlagsToGenerate_Manager.java
testcase tree java -cp "$tmp:$game:$api" age.of.civilizations2.jakowski.lukasz.TreeProbe "$kr/kaissreich_FOCUSES.json" || failed=1
if [ "$failed" -eq 0 ]; then
 python3 -B check_results.py "$logs"
fi
exit $failed
