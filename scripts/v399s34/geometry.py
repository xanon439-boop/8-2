"""Cut the supplied Earth polygons on integer grid lines, keeping all old IDs."""
from collections import Counter, defaultdict
from copy import deepcopy
from pathlib import Path
import heapq
import json
import math
import sys
import numpy as np
from shapely.geometry import LineString, Point, Polygon
from shapely.ops import polylabel
from shapely import prepare, STRtree
from itertools import pairwise
import re

BASE = 6596
TARGETS = {1:1300, 2:1000, 3:700, 5:1000}
TOTAL = BASE + sum(TARGETS.values())
INFO = 'provinceInfo'
LAND, SEA = 'lNeighboringProvinces', 'lNeighboringSeaProvinces'
BORDER, PORT = 'lProvinceBorder', 'iLevelOfPort'

def ring(p):
    return list(zip(p['lPointsX'],p['lPointsY']))

def coords(r):
    return {'lPointsX':[x for x,y in r], 'lPointsY':[y for x,y in r]}

def cities(src):
    for i,f in enumerate(sorted(src.glob('cities*.json'))):
        for name,x,y in re.findall(r'Name:\s*"(.+?)",\s*x:\s*(\d+),\s*y:\s*(\d+)',f.read_text()):
            yield (i,name,int(x),int(y))

def edge_points(points):
    # Extra endpoints must be lattice points *on* the old border. Do not
    # round a line intersection to the nearest pixel on either side.
    pts=[]
    for (a,b),(c,d) in pairwise(points+[points[0]]):
        n=math.gcd(abs(c-a),abs(d-b))
        if n:
            pts.append((a,b))
            if max(abs(c-a),abs(b-d))>=4:
                for j in range(1,n):
                    pts.append((a+(c-a)*j//n,b+(d-b)*j//n))
    return pts

def split(r, size, seed):
    pts=edge_points(r)
    p=Polygon(pts)
    if len(pts)<4 or not p.is_valid or p.area<2*size:return
    prepare(p)
    n=len(pts)
    # Rank chords by perimeter, area balance, and center distance.
    v=np.array(pts,dtype=np.float64)
    a,b=v.T
    cross=a*np.roll(b,-1)-b*np.roll(a,-1)
    integral=np.r_[0,cross.cumsum()]
    length=np.r_[0,np.linalg.norm(v-np.roll(v,-1,axis=0),axis=1).cumsum()]
    ix=np.linspace(0,n,min(n,96),endpoint=False,dtype=int)
    u,t=np.triu_indices(len(ix),1)
    i,j=ix[u],ix[t]
    ar=np.abs(integral[j]-integral[i]+a[j]*b[i]-a[i]*b[j])*.5
    br=p.area-ar
    d=np.hypot(a[i]-a[j],b[i]-b[j])
    pa=length[j]-length[i]
    pb=length[-1]-pa
    score=(np.maximum(0,np.minimum(ar,br))/p.area*2)**.75*np.minimum(ar/(pa+d)**2,br/(pb+d)**2)/(d+.22*math.sqrt(p.area))
    score[(np.minimum(ar,br)<max(size,p.area*.301))|(d<3)]=-1
    for k in score.argsort()[::-1][:40]:
        if score[k]<0:break
        x,y=i[k],j[k]
        a1,b1=pts[x];a2,b2=pts[y]
        dx=a2-a1;dy=b2-b1
        # Short doglegs follow the visual grain of the old border. The
        # straight chord is the last choice for very narrow cells.
        for w in ((1,-1,.55,0) if d[k]>6 else (.6,-.6,0)):
            bends=[]
            if w:
                sign=1 if seed%2 else -1
                for idx in range(1,max(2,min(6,round(d[k]/4)))):
                    frac=idx/max(2,min(6,round(d[k]/4)))
                    offset=w*sign*min(2,d[k]*.091)*(.96 if idx%3 else .44)/d[k]
                    dot=round(a1+dx*frac-dy*offset),round(b1+dy*frac+dx*offset)
                    if dot not in bends and dot not in (pts[x],pts[y]):bends.append(dot)
                    sign=-sign
            line=LineString([pts[x],*bends,pts[y]])
            if not p.covers(line) or not line.relate_pattern(p.boundary,'F********'):continue
            r1=pts[x:y+1]+bends[::-1];r2=pts[y:]+pts[:x+1]+bends
            # Preserve old vertices, but drop unused collinear helper points.
            keep=set(r)|{pts[x],pts[y]}|set(bends)
            r1=[q for q in r1 if q in keep];r2=[q for q in r2 if q in keep]
            parts=[Polygon(r1),Polygon(r2)]
            if any(not q.is_valid or q.area<size or q.area/q.envelope.area<.255
                   or q.area/q.length**2<.009 or min(q.bounds[2]-q.bounds[0],q.bounds[3]-q.bounds[1])<5 for q in parts):continue
            if sum(q.area for q in parts)==p.area:return r1,r2
    return None

def label(poly):
    pt=polylabel(poly,tolerance=.38)
    x,y,xx,yy=map(int,poly.bounds)
    return round(5*(pt.x-(x+xx)//2)), round(5*(pt.y-(y+yy)//2))

def center(p,port=False):
    x,y,xx,yy=map(int,Polygon(ring(p)).bounds)
    shift=p if port else p[INFO]
    prefix='iPort_Shift' if port else 'iShift'
    return Point((x+xx)//2+shift[prefix+'X']/5,(y+yy)//2+shift[prefix+'Y']/5)

def split_world(old,base,src):
    parents=list(range(BASE))
    rings=list(map(ring,old)); polys=list(map(Polygon,rings))
    groups={i:[i] for i in range(BASE)}
    caps=set(json.loads((base/'caps').read_text()))
    # Avoid cutting through a national capital. All original port, army and
    # capital references continue to name the original province.
    city=defaultdict(list);tree=STRtree(polys)
    for rank,name,x,y in cities(src):
        for j in sorted(tree.query(Point(x,y),predicate='covered_by')):
            if old[j][PORT]>=-1:
                city[j].append((rank,Point(x,y)));break
    for continent,count in TARGETS.items():
        heap=[]
        def submit(k):
            i=parents[k];info=old[i][INFO];p=polys[k]
            if (info['iContinentID']!=continent or old[i][PORT]<-1 or i in caps
                    or not p.is_valid or not old[i][LAND] or info['sTerrainTAG']=='荒芜之地'):return
            # Growing population and many neighbours indicate major fronts.
            # Limit repeated splitting of huge arctic and remote provinces.
            weight=(.5+max(0,min(1,info['fGrowthRate']))*.68)*min(1.13,.73+len(old[i][LAND])*.06)
            if city[i]:weight*=1.13
            if p.centroid.y < 620 and continent!=5:weight*=.32
            if continent==3 and p.centroid.y<880:weight*=.6
            heapq.heappush(heap,(-weight*math.sqrt(p.area),k))
        for i in range(BASE):submit(i)
        start=len(rings)
        while len(rings)<start+count:
            if not heap:raise ValueError('insufficient eligible land')
            _,k=heapq.heappop(heap)
            parent=parents[k]
            if len(groups[parent])>={1:6,2:5,3:6,5:10}[continent]:continue
            parts=split(rings[k],{1:62,2:32,3:72,5:48}[continent],len(rings))
            if not parts:continue
            j=len(rings)
            parents.append(parent);groups[parent].append(j)
            rings[k]=parts[0];rings.append(parts[1])
            polys[k]=Polygon(parts[0]);polys.append(Polygon(parts[1]))
            submit(k);submit(j)
        print('cuts',continent,len(rings)-start,flush=True)
    for i,g in groups.items():
        if len(g)==1:continue
        target=city[i][0][1] if city[i] else center(old[i])
        port=center(old[i],True)
        def weight(j):
            q=polys[j]
            coast=any(q.boundary.intersection(polys[n].boundary).length>0 for n in old[i][SEA])
            distance=min((q.boundary.distance(polys[n].boundary) for n in old[i][SEA]),default=0)
            return (coast,-distance,-q.distance(target),-q.distance(port) if coast else 0,q.area)
        best=max(g,key=weight)
        rings[i],rings[best]=rings[best],rings[i]
        polys[i],polys[best]=polys[best],polys[i]
    return parents,rings,groups,polys

def topology(old, parents, rings, groups, polys):
    new=[deepcopy(old[i]) for i in parents]
    for k,p in enumerate(new):
        if len(groups[parents[k]])>1:
            p.update(coords(rings[k]))
            p[INFO]['iShiftX'],p[INFO]['iShiftY']=label(polys[k])
        p[LAND]=[];p[SEA]=[];p[BORDER]=[]
    bounds=[p.boundary for p in polys]
    def link(a,b):
        for x,y in [(a,b),(b,a)]:
            i,j=parents[x],parents[y]
            k=SEA if i!=j and j in old[i][SEA] else LAND
            if y not in new[x][k]:new[x][k].append(y)
    def draw(a,b,line):
        pts=[(round(x),round(y)) for x,y in line]
        if len(set(pts))>1:new[a][BORDER].append({'withProvinceID':b,**coords(pts)})
    def lines(geom):
        if geom.geom_type=='LineString' and geom.length>0:yield geom
        elif hasattr(geom,'geoms'):
            for g in geom.geoms:yield from lines(g)
    from shapely import line_merge
    # Each original link is preserved between its touching children only.
    # Abstract straits and other non-touching links keep one nearest pair.
    changed={i for i,g in groups.items() if len(g)>1}
    ports=defaultdict(list); external={}
    for i,g in groups.items():
        for off,a in enumerate(g):
            for b in g[off+1:]:
                ls=list(lines(line_merge(bounds[a].intersection(bounds[b]))))
                if ls:
                    link(a,b)
                    for seg in ls:draw(a,b,seg.coords)
        for j in old[i][LAND]+old[i][SEA]:
            if j<=i:continue
            if i not in changed and j not in changed:link(i,j);continue
            pairs=[]
            for a in g:
                for b in groups[j]:
                    line=bounds[a].intersection(bounds[b])
                    if line.length:
                        pairs.append((a,b))
                        if old[j][PORT]<-1:ports[a].extend(lines(line))
                        if old[i][PORT]<-1:ports[b].extend(lines(line))
            if not pairs:
                pairs=[min(((a,b) for a in g for b in groups[j]),
                    key=lambda ab:(bounds[ab[0]].distance(bounds[ab[1]]),
                                   polys[ab[0]].centroid.distance(polys[ab[1]].centroid)))]
            for a,b in pairs:link(a,b)
            external[i,j]=pairs
            external[j,i]=[(b,a) for a,b in pairs]
    # The engine stores a visible polyline on one of its two owners, not both.
    # Keep the original side and split existing strokes exactly at cut endpoints.
    for i,p in enumerate(old):
        for border in p[BORDER] or []:
            j=border['withProvinceID']
            if len(set(ring(border)))<2:continue
            # Sea outlines include a few coast strokes without travel links.
            # They are visual strokes only. Never grant a crossing there.
            if (i,j) not in external and j in changed:
                line=LineString(ring(border))
                b=min(groups[j],key=lambda u:(-line.intersection(bounds[u]).length,line.distance(bounds[u])))
                draw(i,b,ring(border));continue
            if (i,j) not in external:
                new[i][BORDER].append(border);continue
            pairs=external[i,j]
            if len(pairs)==1:
                a,b=pairs[0];draw(a,b,ring(border));continue
            path=[];last=None
            tips={q for k in groups[i]+groups[j] for q in rings[k]}
            for u,v in pairwise(ring(border)):
                if u==v:continue
                pts=[u,v]
                if math.gcd(abs(u[0]-v[0]),abs(u[1]-v[1]))>1:
                    pts=sorted({u,v}|{t for t in tips if min(u[0],v[0])<=t[0]<=max(u[0],v[0])
                        and min(u[1],v[1])<=t[1]<=max(u[1],v[1])
                        and (u[0]-t[0])*(v[1]-t[1])==(u[1]-t[1])*(v[0]-t[0])},
                        key=lambda t:math.dist(t,u))
                for s,t in pairwise(pts):
                    mid=Point((s[0]+t[0])/2,(s[1]+t[1])/2)
                    pair=min(pairs,key=lambda ab:bounds[ab[0]].distance(mid)+bounds[ab[1]].distance(mid))
                    if pair!=last:
                        if path:draw(*last,path)
                        path=[s];last=pair
                    path.append(t)
            if path:draw(*last,path)
    for k,p in enumerate(new):
        i=parents[k]
        for key in [LAND,SEA]:
            ordering={x:j for j,x in enumerate(old[i][key])}
            p[key].sort(key=lambda n:(ordering.get(parents[n],BASE),n))
        if i not in changed:continue
        p[PORT]=0 if p[SEA] else -1
        p['iPort_ShiftX']=p['iPort_ShiftY']=0
        if p[SEA]:
            x,y,xx,yy=map(int,polys[k].bounds)
            pt=max(ports[k],key=lambda s:s.length).interpolate(.5,normalized=True) if ports[k] else center(old[i],True)
            p['iPort_ShiftX']=round(5*(pt.x-(x+xx)//2));p['iPort_ShiftY']=round(5*(pt.y-(y+yy)//2))
    return new

def main(base,src):
    old=[json.loads(l) for l in (base/'provinces.jsonl').open()]
    parents,rings,groups,polys=split_world(old,base,src)
    print('groups',Counter(map(len,groups.values())),flush=True)
    new=topology(old,parents,rings,groups,polys)
    with (base/'geometry.jsonl').open('w') as out:
        for p in new:print(json.dumps(p,ensure_ascii=False,separators=(',',':')),file=out)
    (base/'parents').write_text(''.join(str(i)+'\n' for i in parents))

if __name__=='__main__':main(*map(Path,sys.argv[1:]))
