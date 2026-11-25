#!/usr/bin/env python3
"""验证标准格式化没有改变指令、字段或调试信息。
仅允许字段/方法排序、空白、同地址的 .line 与标签顺序，以及 goto 指令编码宽度变化。
随后构建脚本以该标准格式的 smali 再组装，供最终“只忽略标签名”的严格验收。
"""
from pathlib import Path
import collections,re,sys
sys.path.insert(0, str(Path(__file__).resolve().parent))
from verify320 import canonical

def cls(s):
    methods={}
    def method(m):
        raw=m[0]; name=raw.splitlines()[0]
        debug=collections.Counter(re.findall(r'^\s*\.line[^\n]*',raw,re.M))
        body=re.sub(r'^\s*\.line[^\n]*\n','',raw,flags=re.M)
        body=re.sub(r'(?m)^(\s*)goto(?:/16|/32)? ',r'\1goto ',body)
        body='\n'.join(l.strip() for l in canonical(body).splitlines() if l.strip() and not l.strip().startswith('#'))
        assert name not in methods;methods[name]=(body,debug)
        return ''
    rest=re.sub(r'^\.method[^\n]*\n.*?^\.end method',method,s,flags=re.M|re.S)
    lines=rest.splitlines();fields={}; other=[];i=0
    while i<len(lines):
        if not lines[i].startswith('.field '):other.append(lines[i]);i+=1;continue
        block=[lines[i]];key=lines[i];i+=1;j=i
        while j<len(lines) and not lines[j].strip():j+=1
        if j<len(lines) and lines[j].lstrip().startswith('.annotation'):
            while i<len(lines):
                block.append(lines[i]);i+=1
                if block[-1]=='.end field':break
        fields[key]='\n'.join(l.strip() for l in block if l.strip())
    other='\n'.join(l.strip() for l in other if l.strip() and not l.strip().startswith('#'))
    return methods,fields,other

a,b=map(Path,sys.argv[1:3]); files={p.relative_to(a) for p in a.rglob('*.smali')}
assert files=={p.relative_to(b) for p in b.rglob('*.smali')}
count=0
for name in sorted(files):
    x=(a/name).read_text();y=(b/name).read_text()
    if canonical(x)==canonical(y):continue
    assert cls(x)==cls(y),str(name)
    count+=1
print('标准格式化语义检查通过：%d 类，%d 类只有排序、空白、调试标签位置或 goto 编码宽度差异。'%(len(files),count))
