"""Run the native battle and spectator probes with only live map targets."""
import argparse
from hashlib import sha256
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
from unittest.mock import patch

import test_v399s29_bubble as bubble
from test_v399s27_campaign import replace_once

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import build_v399s33 as build
import package_v399s33 as package


def replay(jar, gdx):
    original = bubble.fixtures

    def fixtures(work):
        path = original(work)
        src = path.read_text(encoding='utf-8')
        # 21 defenders at width 18, with 105 space on this one-direction front.
        src = replace_once(src, '预计参战师  11', '预计参战师  5')
        src = replace_once(src, '战斗预备队  10', '战斗预备队  16')
        # Keep prior native panel, hold, order validation, fog and save checks.
        start = src.index('        draw("战报");', src.index('static void spectator('))
        end = src.index('        CFG.SPECTATOR_MODE = false;', start)
        src = src[:start] + '''        draw();
        miss(600, 300);
        assert battles.get(10) != null;
        assert CFG.game.current == current && Arrays.equals(before, save());
        Game_Calendar.TURN_ID = 43;
        draw();
        miss(600, 300);
        Game_Calendar.TURN_ID = 44;
        draw();
        Game_Calendar.TURN_ID = 42;
        draw();
''' + src[end:]
        start = src.index('        draw("战报");', src.index('public static void main('))
        end = src.index('        FrontlineRules.fog = true;', start)
        src = src[:start] + '''        draw();
        assert CampaignOps.boxes.isEmpty() && !Markers397r.tap(600, 300);
        assert battles.get(10) != null && battles.get(10).attackerPct == 35;
        CampaignOps.boxes.add(new int[]{580, 280, 620, 320, 10});
        assert !Markers397r.tap(600, 300);
        CampaignOps.boxes.clear();
        String playerReport = "";
''' + src[end:]
        src = replace_once(src, '        wideBattle();', '''        wideBattle();
        // A map-frame cache must not reopen a record which just ended.
        DivisionMap.CombatBubble ending = battles.get(10);
        int days = ending.days397k;
        ending.days397k = 0;
        miss(540, 300);
        ending.days397k = days;''')
        src = replace_once(src, '        ObserverBattle399s26.draw(batch);', """        ObserverBattle399s26.draw(batch);
        assert UiLayout.labels.isEmpty() : "bubble painted into terrain";
        Color prior = new Color(batch.getColor());
        BattleLayer399s33.draw(batch);
        assert batch.getColor().equals(prior);
        BattleLayer399s33.draw(batch); // a second flush must not duplicate hits""")
        src = replace_once(src, '        if (CFG.SPECTATOR_MODE) release(x, y, true);', """        Tilt381.screenX = Tilt381.downX = x;
        Tilt381.screenY = Tilt381.downY = y;
        if (CFG.SPECTATOR_MODE) release(x, y, true);""")
        src = replace_once(src, '        for (int c = 1; c <= 2; c++) {\n            CFG.game.current = CFG.game.getCiv(c);', """        CFG.game.current = CFG.game.getCiv(1);
        for (float k : new float[]{0f, .1f, .23f, .37f}) {
            Tilt381.drawnK = k;
            draw("64");
            int[] hit = CampaignOps.boxes.get(0);
            long center = TerrainMesh384.counterAnchor(540, 300, 1f);
            int x = (int)(center >> 32), y = (int)center;
            assert Arrays.equals(hit, new int[]{x-16, y-16, x+17, y+17, 10});
            if (k > 0f) assert y != 300;
            Tilt381.screenX = x;
            Tilt381.screenY = y;
            assert Markers397r.tap(540, 300);
            CombatPanel397q.active.onBackPressed();
            closed();
        }
        Tilt381.drawnK = 0;
        for (int c = 1; c <= 2; c++) {
            CFG.game.current = CFG.game.getCiv(c);""")
        src = replace_once(src, '        CampaignOps.boxes.add(new int[]{580, 280, 620, 320, 10});',
                           """        Tilt381.screenX = 600;
        Tilt381.screenY = 300;
        CampaignOps.boxes.add(new int[]{580, 280, 620, 320, 10});""")
        src = replace_once(src, '        guards();', """        guards();
        // Exercise the game's actual height mesh and forward projection.
        java.lang.reflect.Field field = TerrainMesh384.class.getDeclaredField("displayed");
        field.setAccessible(true);
        Object previous = field.get(null);
        TerrainSurface384 surface = new TerrainSurface384(1280, 720);
        try {
            field.set(null, surface);
            int previousY = Integer.MIN_VALUE;
            for (final float h : new float[]{0f, 35f, 75f}) {
                surface.update(new TerrainSurface384.Heights() {
                    public float sample(float x, float y) { return h + (x - 540f) * .05f; }
                }, 0f, 0f, 1f, 1f, .37f);
                draw(PanelProbe.rating());
                long center = TerrainMesh384.counterAnchor(540, 300, 1f);
                int x = (int)(center >> 32), y = (int)center;
                assert y != previousY;
                previousY = y;
                miss(x - 17, y);
                miss(x + 17, y);
                miss(x, y - 17);
                miss(x, y + 17);
                // Deliver map coordinates to the router and screen coordinates
                // to Tilt381 just as terrain picking does on the device.
                Tilt381.screenX = Tilt381.downX = x + 16;
                Tilt381.screenY = Tilt381.downY = y - 16;
                release(540, 300, true);
                assert CombatPanel397q.active != null;
                CombatPanel397q.active.onBackPressed();
                closed();
            }
        } finally {
            field.set(null, previous);
        }""")
        path.write_text(src, encoding='utf-8')
        return path

    with TemporaryDirectory() as tmp, patch.object(bubble, 'fixtures', fixtures):
        print(bubble.run(jar, gdx, Path(tmp)))
    print('Live player and spectator bubbles, stale taps, reports and existing panels PASS')


def check(old, new, dex):
    def files(root):
        return {p.relative_to(root): sha256(p.read_bytes()).digest() for p in root.rglob('*.smali')}
    before, after = files(old), files(new)
    assert not before.keys() - after.keys()
    assert {p.stem for p in after.keys() - before.keys()} == set(build.ADDED)
    changed = {p.stem for p in before if before[p] != after[p]}
    assert changed == set(build.TARGETS) | set(build.REPLACED), changed
    for name in build.TARGETS:
        path = Path(build.PKG) / (name + '.smali')
        x = (old / path).read_text(encoding='utf-8')
        y = (new / path).read_text(encoding='utf-8')
        assert build.convert(name, x) == y and build.convert(name, y, True) == x
    build.post_overlay(new)
    assert files(new) == after
    package.GameplayDex(dex)
    print('Only the expected map and pursuit classes changed. Reversible edits and replay PASS')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('baseline', 'smali', 'dex', 'jar', 'gdx'):
        parser.add_argument('--' + key, type=Path, required=True)
    args = parser.parse_args()
    replay(args.jar, args.gdx)
    check(args.baseline, args.smali, args.dex)
