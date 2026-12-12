"""Suspend keyboard capture and gestures when Android pauses the game."""


def apply(root):
    path = root / 'AoCGame.smali'
    text = path.read_text(encoding='utf-8')
    start = text.index('.method public pause()V')
    end = text.index('.end method', start)
    pause = text[start:end]
    invoke = '    invoke-static {}, Lage/of/civilizations2/jakowski/lukasz/'
    anchor = invoke + 'FieldTouch;->pause()V'
    reset = invoke + 'HudInput399s;->clearPointers399s6()V'
    if pause.count(anchor) != 1:
        raise ValueError('AoCGame.pause: unexpected FieldTouch.pause call count')
    if reset not in pause:
        pause = pause.replace(anchor, anchor + '\n\n' + reset)
        path.write_text(text[:start] + pause + text[end:], encoding='utf-8')
