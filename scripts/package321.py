#!/usr/bin/env python3
"""以 v320 完整包为模板，仅替换施工单指定的四个条目。"""
import sys,zipfile
from pathlib import Path
base,dex,source,target=map(Path,sys.argv[1:])
replace={'classes.dex':dex.read_bytes()}
for name in ['growth_rules.json','research.json','focuses.json']:replace['assets/frontline/'+name]=(source/'assets/frontline'/name).read_bytes()
with zipfile.ZipFile(base) as a,zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as b:
    for entry in a.infolist():b.writestr(entry,replace.get(entry.filename,a.read(entry)))
print('已生成模组候选包：'+str(target))
