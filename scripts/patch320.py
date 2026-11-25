#!/usr/bin/env python3
"""v320：只在 NavalRules.state 首次生成状态、持久化之前读取开局海军配置。"""
from pathlib import Path
import sys

root = Path(sys.argv[1])
pkg = 'age/of/civilizations2/jakowski/lukasz/'
owner = 'L' + pkg
path = root / pkg / 'NavalRules.smali'
text = path.read_text()
header = '.method static state(I)' + owner + 'NavalRules$SavedState;'
assert text.count(header) == 1, 'NavalRules.state 方法不唯一'
start = text.index(header)
end = text.index('.end method', start)
body = text[start:end]
assert body.count('    .registers 9') == 1, '寄存器布局不符'
old = '    :cond_7d\n    iput-object v1, v0, ' + owner + 'IndustryRules$Country;->persistedNaval:' + owner + 'NavalRules$SavedState;'
assert body.count(old) == 1, '开局海军挂接原文不唯一'
new = '    :cond_7d\n    invoke-static {p0, v1}, ' + owner + 'Navy320;->opening(I' + owner + 'NavalRules$SavedState;)V\n\n' + old.split('\n', 1)[1]
path.write_text(text[:start] + body.replace(old, new) + text[end:])
print('通过 v320 开局海军挂接，替换原文唯一。')
