#!/usr/bin/env bash
set -euo pipefail

if (( $# != 1 )); then
    printf '%s\n' '用法：bash run.sh 发布版classes.dex或dex2jar生成的JAR' >&2
    exit 2
fi
here=$(cd -- "$(dirname -- "$0")" && pwd)
artifact=$1
sources=$here/host
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT

java=${JAVA_HOME:+$JAVA_HOME/bin/}java
javac=${JAVA_HOME:+$JAVA_HOME/bin/}javac
if [[ $artifact == *.dex ]]; then
    : "${DEX2JAR_LIB:?请设置 dex2jar 依赖目录 DEX2JAR_LIB}"
    "$java" -Xmx1536m -cp "$DEX2JAR_LIB/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o "$work/game.jar" "$artifact"
    artifact=$work/game.jar
fi

printf '\n[%s]\n' '真实发布 DEX 规则：仅 CFG 使用无渲染替身'
mkdir "$work/real"
"$javac" -encoding UTF-8 -cp "$artifact" -d "$work/real" "$here/GuaranteeHeadlessCFG.java" "$here/GuaranteeRealSetter.java"
"$java" -Xverify:all -cp "$work/real:$artifact" age.of.civilizations2.jakowski.lukasz.GuaranteeRealSetter

printf '\n[%s]\n' '真实发布 DEX 面板：桌面 JVM 触控探针，宿主模拟真实保障和燃油仓容契约'
mkdir "$work/ui"
"$javac" -encoding UTF-8 -cp "$artifact" -d "$work/ui" "$here/DipHost.java" "$sources/DipProbe.java" \
    "$sources/com/badlogic/gdx/graphics/g2d/SpriteBatch.java" "$here/DipRegressionAudit.java" "$here/IntelProbe.java"
"$java" -Xverify:all -cp "$work/ui:$artifact" age.of.civilizations2.jakowski.lukasz.DipRegressionAudit
"$java" -Xverify:all -cp "$work/ui:$artifact" age.of.civilizations2.jakowski.lukasz.IntelProbe
