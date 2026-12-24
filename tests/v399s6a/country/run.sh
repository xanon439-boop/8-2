#!/usr/bin/env bash
# 用法：run.sh 候选DEX或JAR dex2jar依赖目录 [旧版DEX或JAR]
# 旧版默认取 release/v399s3-resources 里的 DEX，其 Country 不含 scenarioRoster399s4。
set -euo pipefail
if (( $# < 2 || $# > 3 )); then
    printf '%s\n' '用法：run.sh 候选DEX或JAR dex2jar依赖目录 [旧版DEX或JAR]' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
repo=$(cd -- "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
deps=$(realpath -- "$2")
jar_of() {
    if [[ $1 == *.dex ]]; then
        "$java" -Xmx1536m -cp "$deps/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/$2.jar" "$1" > "$work/$2.log" 2>&1 || { cat "$work/$2.log"; exit 1; }
        printf '%s' "$work/$2.jar"
    else
        printf '%s' "$1"
    fi
}
candidate=$(jar_of "$(realpath -- "$1")" candidate)
if (( $# == 3 )); then
    old=$(jar_of "$(realpath -- "$3")" old)
else
    unzip -p "$repo/release/v399s3-resources/AoC2_v399s3_省份资源修复.zip" classes.dex > "$work/old.dex"
    old=$(jar_of "$work/old.dex" old)
fi
mkdir "$work/classes"
"$javac" -nowarn -cp "$candidate" -d "$work/classes" "$here/CountryRosterProbe.java"
probe=age.of.civilizations2.jakowski.lukasz.CountryRosterProbe
"$java" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all -cp "$work/classes:$old" $probe legacy-write "$work/old-country.bin"
"$java" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all -cp "$work/classes:$candidate" $probe roundtrip
"$java" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xverify:all -cp "$work/classes:$candidate" $probe legacy-read "$work/old-country.bin"
printf '%s\n' 'PASS CountryRosterProbe'
