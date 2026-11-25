import sys; sys.path.insert(0,'/home/claude/w/tools'); import jser
def show(x, depth=0, maxd=3, maxl=4, key=''):
    pad='  '*depth
    x=jser.val(x)
    if isinstance(x, jser.Obj):
        print(pad+key+'<'+x.cls.split('.')[-1]+'>')
        if depth>=maxd: return
        for k,v in x.fields.items():
            if k in ('_list','_map'): continue
            show(v, depth+1, maxd, maxl, k+': ')
        if '_list' in x.fields:
            l=x.fields['_list']; print(pad+'  _list len=%d'%len(l))
            for v in l[:maxl]: show(v, depth+2, maxd, maxl)
        if '_map' in x.fields:
            m=x.fields['_map']; print(pad+'  _map len=%d'%len(m))
            for k,v in m[:maxl]: show(v, depth+2, maxd, maxl, repr(jser.val(k))+' => ')
    elif isinstance(x, list):
        print(pad+key+'[list %d] '%len(x) + (repr([jser.val(i) for i in x[:12]]) if x and not isinstance(jser.val(x[0]),(jser.Obj,list)) else ''))
        if x and isinstance(jser.val(x[0]),(jser.Obj,list)) and depth<maxd:
            for v in x[:maxl]: show(v, depth+1, maxd, maxl)
    else:
        print(pad+key+repr(x)[:120])
