import re
TOK=re.compile(r'"(?:[^"\\]|\\.)*"|[{}]|[<>!]?=|[<>]|[^\s{}=<>"#]+|#[^\n]*')
def tokens(s):
    for m in TOK.finditer(s):
        t=m.group(0)
        if t.startswith('#'): continue
        yield t
def parse(s):
    toks=list(tokens(s)); pos=0
    def block():
        nonlocal pos
        out=[]
        while pos<len(toks):
            t=toks[pos]
            if t=='}': pos+=1; return out
            if pos+1<len(toks) and toks[pos+1] in ('=','<','>','<=','>=','!='):
                op=toks[pos+1]; pos+=2
                if pos<len(toks) and toks[pos]=='{': pos+=1; v=block()
                else: v=unq(toks[pos]) if pos<len(toks) else None; pos+=1
                out.append((unq(t),op,v))
            elif t=='{': pos+=1; out.append((None,'',block()))
            else: out.append((None,'',unq(t))); pos+=1
        return out
    return block()
def unq(t): return t[1:-1] if t and t.startswith('"') else t
def load(path):
    return parse(open(path,encoding='utf-8-sig',errors='replace').read())
def get(b,k,d=None):
    for kk,op,v in b:
        if kk==k: return v
    return d
def all_(b,k): return [v for kk,op,v in b if kk==k]
