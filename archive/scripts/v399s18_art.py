"""Generate the eight original v399s18 PNGs with NumPy and Pillow.

python -B scripts/v399s18_art.py --out assets --only hoi4_hud_nav_btn.png
Omit --only for the full set. No source textures, fonts or network required.
"""
import argparse
from functools import partial
from math import cos, pi, sin
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw


def pixels(array):
    return Image.fromarray(np.clip(np.rint(array), 0, 255).astype(np.uint8))


def grain(rng, w, h, dx=1, dy=1):
    """Unit noise with an adjustable correlation length in each direction."""
    field = rng.standard_normal((h // dy, w // dx), dtype=np.float32)
    if dx == dy == 1:
        return field
    return np.asarray(Image.fromarray(field).resize((w, h), Image.Resampling.BICUBIC))


def fastener(face, cx, cy, radius):
    """Recessed socket with a bevel facing the light at upper left."""
    y, x = np.mgrid[:face.shape[0], :face.shape[1]]
    x, y = (x - cx) / radius, (y - cy) / radius
    r = np.hypot(x, y)
    shade = np.interp(r, [0, .45, .73, .81, 1, 1.12, 1.25],
                      [73, 64, 27, 6, 9, 48, 19])
    shade += (x + y) * np.where(r < .8, -36, 28)
    shade += 97 * np.exp(-16 * ((x + .34)**2 + (y + .39)**2))
    mask = np.clip((1.27 - r) * radius, 0, 1)[..., None]
    face += (shade[..., None] * [1.08, 1, .82] - face) * mask


def steel(w, h, edge, base, *, menu=False, green=False):
    rng = np.random.default_rng(39918 + w + h)
    y, x = np.mgrid[:h, :w]
    u, v = x / (w - 1), y / (h - 1)
    a, b = np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)
    # Mitred steel with a thin bronze lip, a dark pressed groove and a rolled rim.
    d = np.minimum(a, b)
    depth = np.minimum(d, np.floor((a + b - (9 if menu else 4)) / 1.42))
    north = np.where(a < b, u < .5, v < .5)
    light = 12 * (1 - v) ** 3 - 11 * v**2 + 5 * np.cos(4 * u - 1)
    light += 4 * np.exp(-((u + .47 * v - .39) / .18)**2)
    light -= (19 if menu else 10) * np.exp(-np.maximum(0, depth - 6) / (15 if menu else 4))
    face = base + light[..., None]
    # Directional reflection on the raised edges.
    flash = .9 + .18 * np.cos(13*u + 5*v) + .08 * np.cos(30*u - 9*v)
    bevels = [
        ((7, 11, 14), (6, 9, 11)),
        ((129, 143, 144), (44, 52, 54)),
        ((83, 98, 106), (30, 38, 42)),
        ((17, 22, 23), (14, 20, 24)),
        ((176, 141, 83), (136, 102, 56)),
        ((42, 37, 30), (71, 54, 36)),
        ((13, 19, 22), (12, 17, 20)),
        ((74, 88, 95), (42, 54, 62)),
    ]
    if green:
        bevels[2] = ((150, 121, 65), (91, 69, 39))
        bevels[4] = ((225, 188, 107), (181, 142, 73))
        bevels[7] = ((125, 141, 89), (56, 69, 43))
    if menu:
        bevels[4:5] = [((222, 185, 114), (173, 137, 79)),
                       ((128, 95, 55), (92, 69, 40))]
        bevels.extend([((37, 46, 51), (11, 17, 24)),
                       ((11, 17, 21), (18, 28, 32)),
                       ((63, 54, 40), (115, 87, 50))])
    for i, (bright, dark) in enumerate(bevels):
        mask = depth == i
        face[mask] = np.where(north[mask, None], bright, dark) * flash[mask, None]
    face[depth < 0] = (10, 15, 18)
    # Short, stepped gussets and fasteners must stay within the fixed corners.
    if menu:
        plate = (d >= 7) & (a + b < 43)
        face[plate] = (49, 58, 63)
        face[plate & (a + b == 41)] = (185, 145, 80)
        face[plate & (a + b == 42)] = (9, 13, 15)
        face[plate & (a + b == 39)] = (15, 21, 28)
    p, r = (14.5, 5) if menu else (edge * .57, edge * .16)
    for cx in (p, w - 1 - p):
        for cy in (p, h - 1 - p):
            fastener(face, cx, cy, r)
    brush = 2.1 * grain(rng, w, h) + 2.75 * grain(rng, w, h, 10)
    brush += 1.6 * grain(rng, w, h, 52) + 1.6 * grain(rng, w, h, 29, 17)
    return pixels(face + brush[..., None])


def loading_bar():
    art = steel(512, 64, 18, [49, 63, 72])
    draw = ImageDraw.Draw(art)
    for i, color in enumerate(('#0a1014', '#aa824a', '#3c3022', '#070d10')):
        draw.rectangle((17+i, 12+i, 494-i, 51-i), outline=color)
    for y in range(16, 48):
        level = round(9 + 10 * (1 - np.exp(-(y-16) / 6)))
        draw.line((21, y, 490, y), (level-5, level+2, level+7))
    return art


def paper():
    rng = np.random.default_rng(180512)
    size = 512
    y, x = np.mgrid[:size, :size]
    a, b = np.minimum(x, 511-x), np.minimum(y, 511-y)
    d = np.minimum(a, b)
    # Mottling and laid fibres, with denser pigment along the cut edges.
    pulp = sum(weight * grain(rng, size, size, dx, dy) for weight, dx, dy in
               [(3, 1, 1), (1.6, 5, 1), (1.5, 3, 3), (1.8, 23, 29), (2, 82, 85)])
    patina = 25*np.exp(-d / 9) + 8*np.exp(-d / 60) + 9*np.exp(-(a+b) / 77)
    sheet = [240, 228, 200] + (pulp - patina)[..., None] * [0.8, 1, 1.2]
    # Restrained double rule and tiny corner diamonds, outside the text area.
    sheet[d == 9] -= [69, 74, 70]
    sheet[d == 11] -= [31, 35, 37]
    sheet[np.abs(a - 11) + np.abs(b - 11) <= 4] -= [36, 45, 50]
    sheet[d < 2] -= [72, 78, 74]
    return pixels(sheet)


def crest():
    # Draw a height/tone index at 4x. Zero is transparent, 1..31 is blued
    # enamel, and the higher values sample a shaded brass palette.
    scale = 4
    plate = Image.new('L', (512*scale, 128*scale))
    draw = ImageDraw.Draw(plate)

    def path(points, tone, width=0):
        scaled = [(round(x*scale), round(y*scale)) for x, y in points]
        if width:
            draw.line(scaled, tone, round(width * scale), joint='curve')
        else:
            draw.polygon(scaled, tone)

    def disc(cx, cy, radius, tone):
        draw.ellipse(tuple(round(i*scale) for i in
                           (cx-radius, cy-radius, cx+radius, cy+radius)), tone)

    # Engraved vanes fan out from a fluted mounting bracket.
    for i in range(6, -1, -1):
        x, y = 5 + 19*i, 6 + 14*i
        tip = (x, y)
        root = (172, 24 + 8*i)
        ridge = (x+15, y+10)
        path([tip, root, (172, root[1]+15), (x+13, y+13)], 2)
        path([(x+5, y+2), root, (172, root[1]+12), ridge], 103)
        path([(x+5, y+2), root, (172, root[1]+5), (x+12, y+6)], 198)
        path([(x+7, y+2), root], 243, 1)
        path([ridge, (172, root[1]+12)], 55, 1)
    path([(77, 30), (144, 35), (166, 49), (210, 72), (254, 93),
          (252, 112), (177, 91), (144, 79)], 3)
    path([(76, 30), (143, 83)], 2, 3)
    path([(77, 30), (144, 82)], 138, 1)
    for i in range(4):
        x, y = 78 + 17*i, 30 + 13*i
        path([(x, y), (151, 37+10*i), (183, 52+10*i),
              (152, 45+10*i), (x+12, y+8)], 145)
        path([(x, y), (151, 37+10*i), (x+10, y+4)], 231)
    path([(144, 70), (180, 89), (214, 106), (235, 111)], 2, 5)
    path([(143, 70), (230, 67), (252, 103), (181, 90)], 111)
    path([(144, 70), (225, 73), (232, 87), (181, 87)], 200)
    path([(170, 78), (226, 79), (229, 96), (191, 88)], 15)
    path([(192, 83), (225, 85), (226, 89)], 161)
    path([(216, 91), (226, 91), (228, 93)], 221)
    path([(178, 90), (224, 98), (244, 111), (199, 103)], 140)
    path([(178, 90), (224, 98), (201, 98)], 227)
    for r, tone in [(16, 2), (14, 187), (12, 65), (10, 10), (7, 160), (4, 72)]:
        disc(148, 53, r, tone)
    plate.paste(plate.crop((0, 0, 256*scale, 128*scale)).transpose(
        Image.Transpose.FLIP_LEFT_RIGHT), (256*scale, 0))

    # Riveted title cartouche. Keep x164..353, y24..61 dark for live text.
    for inset, tone in enumerate([2, 3, 201, 107, 51, 7, 127, 8]):
        l, t, b = 150 + inset, 16 + inset, 70 - inset
        r, cut = 512-l, 10-inset
        path([(l+cut, t), (r-cut, t), (r, t+cut), (r, b-cut),
              (r-cut, b), (l+cut, b), (l, b-cut), (l, t+cut)], tone)
    for cx in (156, 356):
        for cy in (27, 59):
            disc(cx, cy, 3.2, 2)
            disc(cx, cy, 2, 180)
            disc(cx-.4, cy-.6, 1, 240)
    path([(187, 15), (233, 11), (256, 4), (279, 11), (325, 15)], 95)
    path([(187, 15), (256, 8), (325, 15)], 204)
    path([(236, 15), (256, 7), (276, 15)], 24)
    path([(247, 15), (256, 4), (265, 15)], 208)
    path([(256, 15), (256, 4), (265, 15)], 110)

    # Graduated compass dial with contrasting facets on the eight points.
    center = (256, 94)
    for r, tone in [(32, 2), (30, 109), (29, 222), (27, 99), (26, 3),
                    (25, 15), (20, 95), (19, 8), (14, 21)]:
        disc(*center, r, tone)

    def polar(angle, length):
        return 256 + length * sin(angle), 94 - length * cos(angle)

    for i in range(48):
        a = pi*i/24
        path([polar(a, 21 if i % 3 else 20), polar(a, 24)], 166, .8 if i % 3 else 1.5)
    for i in range(8):
        a = pi*i/4
        tip = polar(a, 18 if i % 2 else (29 if i in (0, 4) else 25))
        path([center, polar(a-pi/8, 8), tip], 180 if i % 2 else 245)
        path([center, polar(a+pi/8, 8), tip], 62 if i % 2 else 129)
    disc(*center, 5, 3)
    disc(*center, 3.6, 160)
    disc(255, 93, 2, 249)

    index = np.asarray(plate)
    y, x = np.ogrid[:128*scale, :512*scale]
    sheen = 19*np.sin(x/59+y/121) + 13*np.cos(x/97-y/63)
    noise = grain(np.random.default_rng(512128), 512*scale, 128*scale, 6, 2)
    tone = np.where(index >= 32, np.maximum(32, index + sheen + 8*noise), index)
    tone = np.where(index == 8, 8 + np.cos(y / 50) + noise * .43, tone)
    palette = [[0, 0, 0], [4, 8, 11], [22, 33, 42], [38, 77, 83],
               [44, 29, 22], [118, 76, 37], [195, 152, 82], [249, 220, 144], [255, 247, 200]]
    rgb = [np.interp(tone, [0, 2, 8, 31, 32, 96, 167, 225, 255], c)
           for c in zip(*palette)]
    art = pixels(np.dstack([*rgb, 255*(index > 0)]))
    return art.resize((512, 128), Image.Resampling.LANCZOS)


HUD = 'UI/v399s16_visual'
PANEL = 'UI/v399s9_panel'
ASSETS = {
    'hoi4_hud_steel_bar.png': (HUD, partial(steel, 512, 64, 18, [33, 44, 54])),
    'hoi4_hud_nav_btn.png': (HUD, partial(steel, 192, 64, 14, [47, 62, 73])),
    'hoi4_hud_army_card.png': (HUD, partial(steel, 256, 96, 18, [32, 43, 49])),
    'hoi4_hud_turn_btn.png': (HUD, partial(steel, 256, 80, 14, [64, 82, 49], green=True)),
    'hoi4_menu_panel.png': (PANEL, partial(steel, 512, 512, 40, [28, 40, 51], menu=True)),
    'hoi4_dispatch_paper.png': (PANEL, paper),
    'hoi4_loading_bar.png': (PANEL, loading_bar),
    'hoi4_startup_crest.png': (PANEL, crest),
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, required=True, help='asset root containing UI/')
    parser.add_argument('--only', nargs='+', choices=ASSETS, action='extend')
    args = parser.parse_args()
    for name in args.only or ASSETS:
        directory, generate = ASSETS[name]
        target = args.out / directory / name
        target.parent.mkdir(parents=True, exist_ok=True)
        generate().save(target)
        print(target)


if __name__ == '__main__':
    main()
