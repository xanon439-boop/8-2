#!/bin/bash
set -euo pipefail
game=$(realpath "$1")
cd "$(dirname "$0")"
work=$(mktemp -d "$PWD"/check.XXXXXX)
trap 'rm -rf -- "$work"' EXIT
javac -encoding UTF-8 -cp "$game" -d "$work" ShortcutProbe.java SpriteBatch.java
java -cp "$work:$game" age.of.civilizations2.jakowski.lukasz.ShortcutProbe
javap -c -p -classpath "$game" age.of.civilizations2.jakowski.lukasz.MenuManager |
    awk '/ void openConscriptionLaw\(\);/{inCall=1}
        inCall&&/new .*ManpowerSupport\$Panel$/{panel=1}
        inCall&&/SliderMenu.setVisible:/{show++}
        inCall&&/setOrderOfMenu:/{order=1}
        inCall&&/return$/{inCall=0}
        END{if(!panel||show!=2||!order)exit 1; print "PASS MenuManager.openConscriptionLaw -> ManpowerSupport$Panel, visibility and order"}'
