"""Attach the project launcher and compact toolbar to the original Android host."""
from pathlib import Path

HERE = Path(__file__).resolve().parent


def patch_host(source):
    start = source.index('<body><header>')
    end = source.index('</header><main></main>', start) + len('</header><main></main>')
    source = source[:start] + (HERE / 'creator_header.html').read_text() + source[end:]
    source = source.replace('</style></head>', (HERE / 'creator_home.css').read_text() + '\n</style></head>', 1)
    for old, new in (
        ('function renderHead(){', 'function renderHead(){creatorRender();'),
        (' activeBlur();views[tab]=api(tab).loc();', ' creatorShowEditor();activeBlur();views[tab]=api(tab).loc();'),
        ("$('export').onclick=()=>inspect(true);", "$('export').onclick=creatorPublish;"),
        (' ready=true;\n', ' ready=true;creatorRender();syncHeaderDialogs();\n'),
    ):
        if source.count(old) != 1:
            raise ValueError('制作台首页接入位置不唯一 · ' + old)
        source = source.replace(old, new)
    end = source.rindex('</script></')
    return source[:end] + '\n' + (HERE / 'creator_home.js').read_text() + '\n' + source[end:]
