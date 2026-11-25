#!/bin/bash
set -e -o pipefail
cd /home/claude/work
python3 -I scripts/patch292.py v291/smali v290/smali build/smali | tail -3
python3 -I /home/claude/tools/gen_stubs.py build/smali api292.jar
rm -rf jbuild jdex jsmali; mkdir jbuild jdex
JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= javac --release 8 -Xlint:-options -nowarn -encoding UTF-8 -cp api292.jar -d jbuild src292/age/of/civilizations2/jakowski/lukasz/*.java > javac.log 2>&1 || { cat javac.log; echo "javac 失败"; exit 1; }
/home/claude/tools/d8.sh jdex $(find jbuild -name "*.class") || true
/home/claude/tools/bak.sh d jdex/classes.dex -o jsmali || true
cp jsmali/age/of/civilizations2/jakowski/lukasz/*.smali build/smali/age/of/civilizations2/jakowski/lukasz/
rm -f out292.dex
/home/claude/tools/sma.sh a build/smali -o out292.dex > smali292.log 2>&1 || true
echo "smali log lines: $(wc -l < smali292.log)"; ls -l out292.dex
cd test292 && rm -rf out && mkdir -p out/fakes out/test
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
javac -nowarn -encoding UTF-8 -d out/fakes fakes/age/of/civilizations2/jakowski/lukasz/*.java 2>&1 | grep -v Picked || true
javac -nowarn -encoding UTF-8 -cp out/fakes:../jbuild -d out/test src/age/of/civilizations2/jakowski/lukasz/Test292.java 2>&1 | grep -v "Picked\|Note" || true
java -Dstdout.encoding=UTF-8 -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -cp out/test:out/fakes:../jbuild age.of.civilizations2.jakowski.lukasz.Test292 2>&1 | grep -v Picked | tee results.txt
