#!/bin/bash
# 用法: d8.sh 输出目录 class文件...
out=$1; shift
JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java -cp /home/claude/tools/r8lib.jar com.android.tools.r8.D8 --release --min-api 19 --lib /usr/lib/jvm/java-21-openjdk-amd64 --classpath /home/claude/work/api292.jar --output "$out" "$@" 2>&1 | grep -v "^Picked up"
