#!/bin/bash
JAVA_TOOL_OPTIONS= _JAVA_OPTIONS= java -jar /home/claude/tools/baksmali.jar "$@" 2>&1 | grep -v "^Picked up" | head -40
