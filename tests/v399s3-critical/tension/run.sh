#!/usr/bin/env bash
set -euo pipefail

if (( $# < 1 || $# > 2 )) || [[ ${2-} != "" && ${2-} != baseline ]]; then
    echo "Usage: $0 <game.dex|translated-game.jar> [baseline]" >&2
    exit 2
fi

artifact="$(realpath "$1")"
fixture_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
scratch="$(mktemp -d "${TMPDIR:-/tmp}/aoc2-tension-test.XXXXXXXX")"
trap 'rm -rf -- "$scratch"' EXIT
toolchain="${AOC2_TOOLCHAIN:-/workspace/aoc2-toolchain}"
jdk="${JAVA_HOME:-}"
if [[ -z "$jdk" ]]; then
    for installation in "$toolchain"/temurin-*; do
        if [[ -x "$installation/bin/javac" ]]; then
            jdk="$installation"
            break
        fi
    done
fi
java="${jdk:+$jdk/bin/}java"
javac="${jdk:+$jdk/bin/}javac"
jar="${jdk:+$jdk/bin/}jar"

if [[ "$artifact" == *.dex ]]; then
    if [[ -z "${DEX2JAR_CP:-}" ]]; then
        echo "Set DEX2JAR_CP to the dex2jar tools and dependencies classpath" >&2
        exit 2
    fi
    sha256sum "$artifact"
    "$java" -cp "$DEX2JAR_CP" com.googlecode.dex2jar.tools.Dex2jarCmd \
        --force -o "$scratch/game.jar" "$artifact"
    artifact="$scratch/game.jar"
fi

mapfile -d '' -t sources < <(find "$fixture_dir" -name '*.java' -print0)
"$jar" tf "$artifact" > "$scratch/classes.list"
if ! grep -Fxq 'age/of/civilizations2/jakowski/lukasz/CampaignIdentity399s$Identity.class' "$scratch/classes.list"; then
    cat > "$scratch/CampaignIdentity399s.java" <<'JAVA'
package age.of.civilizations2.jakowski.lukasz;
final class CampaignIdentity399s {
    static final class Identity {}
}
JAVA
    sources+=("$scratch/CampaignIdentity399s.java")
fi
"$javac" -encoding UTF-8 -cp "$artifact" -d "$scratch/classes" "${sources[@]}"
"$java" -Xverify:all -cp "$scratch/classes:$artifact" \
    age.of.civilizations2.jakowski.lukasz.TensionProjectCases "${2-}"
