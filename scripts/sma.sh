#!/bin/bash
JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java -jar /home/claude/tools/smali.jar "$@" 2>&1 | grep -v "^Picked up"
