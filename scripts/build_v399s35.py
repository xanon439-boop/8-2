#!/usr/bin/env python3
"""Expanded Earth supply radii and native province selection outlines."""
from pathlib import Path
import build_v399s34 as s34
from v399s10_startup import P, PKG

SOURCE = Path(__file__).resolve().parents[1] / 'src/v399s35-gameplay/EarthBorders399s35.java'
FIX = P + 'EarthBorders399s35;'

def post_overlay(smali):
    s34.post_overlay(smali)
    root = smali / PKG
    anchor = '    if-ne v1, p0, :cond_1c'
    draw = '    :goto_6e\n    sget-object v0, Lcom/badlogic/gdx/graphics/Color;->WHITE:'
    changes = [
        ('HubSupply', 'static effectiveRange(I)I', 'add-int/lit8 p0, p0, 0x1', 'add-int/lit8 p0, p0, 0x3'),
        ('EarthAlignment386', 'static published(Ljava/lang/Object;)V', anchor, anchor + f'''

    iget-object v1, v0, {P}EarthAlignment386$Session;->game:{P}Game;
    invoke-static {{v1}}, {FIX}->normalize({P}Game;)V'''),
        ('Game', 'public final drawActiveProvinceBorder(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V',
         draw, draw.replace('    sget-object', f'''    invoke-static {{p0, p1}}, {FIX}->draw({P}Game;Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V

    sget-object''')),
    ]
    staged = {}
    for name, method, old, new in changes:
        path = root / (name + '.smali')
        text = path.read_text()
        start = text.index('.method ' + method + '\n')
        end = text.index('.end method', start)
        body = text[start:end]
        if body.count(new) == 1:
            continue
        if body.count(old) != 1:
            raise ValueError('unexpected method ' + method)
        staged[path] = text[:start] + body.replace(old, new) + text[end:]
    if staged and len(staged) != len(changes):
        raise ValueError('partial s35 installation')
    for path, text in staged.items():
        path.write_text(text)

if __name__ == '__main__':
    s34.build('v399s35', [SOURCE], post_overlay, __doc__)
