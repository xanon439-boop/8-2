#!/bin/bash
# ctx.sh file line before after
sed -n "$(( $2 - ${3:-12} )),$(( $2 + ${4:-8} ))p" "$1" | grep -v "^\s*$\|\.line" | sed 's/Lage\/of\/civilizations2\/jakowski\/lukasz\///g'
