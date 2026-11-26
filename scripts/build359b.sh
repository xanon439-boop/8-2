#!/bin/bash
# v359b：以 v359 输出为基线，只取消紧张度自然回落（纯 smali 补丁）。
set -e
cd /home/claude/w/v359b; rm -rf work out.dex
cp -r /home/claude/w/v359/work work
python3 -I patch359b.py work > patch.log
env JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java -jar /home/claude/tools/smali.jar a work -o out.dex
ls -l out.dex
