"""Independent checks on the read-back archive and original unmodified input."""
import sys,struct,json,zlib,hashlib
from pathlib import Path
from zipfile import ZipFile
from itertools import pairwise
from collections import Counter,defaultdict
from shapely.geometry import Polygon,Point
from shapely.ops import unary_union

def outline(p):return Polygon(list(zip(p['lPointsX'],p['lPointsY'])))
def neighbors(p):return p['lNeighboringProvinces']+p['lNeighboringSeaProvinces']
def sea(p):return p['iLevelOfPort']<-1
def extract(root):return list(map(json.loads,(root/'provinces.jsonl').open()))
def read(root,k):return json.loads((root/k).read_bytes())
def external(d,ids):
    edges=set()
    for k,p in enumerate(d):
        ns=neighbors(p)
        assert len(ns)==len(set(ns)) and k not in ns,k
        for j in ns:
            assert 0<=j<len(d) and k in neighbors(d[j]),(k,j)
            if ids[k]!=ids[j]:edges.add((ids[k],ids[j]))
        for line in p['lProvinceBorder'] or []:
            if len(d)>6596 and not sea(p):assert line['withProvinceID'] in ns
            assert len(line['lPointsX'])==len(line['lPointsY'])
            if len(d)>6596:assert len(set(zip(line['lPointsX'],line['lPointsY'])))>=2
    return edges

def cores(root):
    c=defaultdict(list)
    for r in read(root,'scenario_C')['lProvinces']:c[r['iProvinceID']].append(r['lCores'])
    return c
def check(base,release):
    result=release/'read'
    old=extract(base);new=extract(result)
    parents=list(map(int,(base/'parents').read_text().splitlines()))
    assert len(old)==6596 and len(new)==len(parents)==10596
    assert parents[:6596]==list(range(6596)) and set(parents)==set(range(6596))
    assert Counter(new[i]['provinceInfo']['iContinentID'] for i in range(6596,10596))=={1:1300,2:1000,3:700,5:1000}
    groups=defaultdict(set)
    for i,k in enumerate(parents):groups[k].add(i)
    assert not any(len(groups.get(k,()))>1 for k in read(base,'caps'))
    assert external(old,list(range(len(old))))==external(new,parents)
    ctr=area=children=0
    for k,group in groups.items():
        p=old[k]
        assert p['iLevelOfPort']==new[k]['iLevelOfPort'],k
        if len(group)==1:
            for key in ['lPointsX','lPointsY','iPort_ShiftX','iPort_ShiftY']:
                assert p[key]==new[k][key]
            continue
        assert not sea(p)
        shapes=[]
        seen={k}
        for i in group:
            entry=new[i]
            assert not sea(entry) and entry['lNeighboringProvinces']
            assert bool(entry['lNeighboringSeaProvinces'])==(entry['iLevelOfPort']==0)
            for field in ['iContinentID','fGrowthRate','iRegionID']:
                assert p['provinceInfo'][field]==entry['provinceInfo'][field]
            sh=outline(entry);assert sh.is_valid and sh.area>=32,(i,sh.area)
            a,b,c,d=sh.bounds
            q=Point((a+c)//2+entry['provinceInfo']['iShiftX']/5,(b+d)//2+entry['provinceInfo']['iShiftY']/5)
            assert sh.contains(q),(i,q)
            shapes.append(sh)
        while True:
            prior=len(seen)
            seen|={j for i in seen for j in neighbors(new[i]) if j in group}
            if prior==len(seen):break
        assert seen==group
        shape=outline(p)
        assert shape.equals(unary_union(shapes)) and sum(x.area for x in shapes)==shape.area,k
        ctr+=1;area+=shape.area;children+=len(shapes)
    print('PASS',ctr,'parents,',children,'parts, exact covered area',area,'no gaps, overlaps or asymmetric edges')
    print('PASS old edges and ports, anchored capitals, 4,000 new cells,',sum(len(neighbors(p)) for p in new)//2,'undirected edges')
    a,b=[read(d,'scenario_PD')['lProvinceOwners'] for d in (base,result)]
    assert b==[a[k] for k in parents] and read(result,'caps')==read(base,'caps')
    c,d=map(cores,(base,result))
    za,zb=[read(r,'scenario_Zetvl') for r in (base,result)]
    assert za['initPopulations']==zb['initPopulations']
    for i,k in enumerate(parents):
        assert c[k]==d[i] and za['provinceCores'][k]==zb['provinceCores'][i]
    for f in base.glob('waste*'):
        original=set(read(base,f.name))
        assert set(read(result,f.name))=={j for j,k in enumerate(parents) if k in original}
    assert len(list(base.glob('waste*')))==5
    print('PASS all province owners, both core layers, population overrides, five wasteland files')
    out=release/'release'
    with ZipFile(out/'AoC2_v399s34_PATCH.zip') as z:
        names=z.namelist()
        assert len(names)==len(set(names)) and z.testzip() is None
        assert z.read('classes.dex')==(release/'classes.dex').read_bytes()
        cfg,=json.loads(z.read('assets/map/Earth/config.json'))['Map']
        assert cfg['NumberOfProvinces']==10596 and cfg['MapScale']==5 and cfg['Scenario']=='kaissreich'
        for name in names:
            if name.endswith('.json'):
                blob=z.read(name)
                if name.lower().endswith('research.json'):
                    # Existing KR research tables use full-line libGDX comments.
                    blob=b'\n'.join(line for line in blob.splitlines() if not line.lstrip().startswith(b'//'))
                json.loads(blob)
        for k,prefix in [('data.zip','assets/map/Earth/'),('terrain_types.zip','assets/game/'),('kaissreich.zip','assets/map/Earth/scenarios/')]:
            with ZipFile(out/k) as sub:
                for name in sub.namelist():assert z.read(prefix+name)==sub.read(name)
        root='assets/map/Earth/scenarios/kaissreich/'
        owner=json.loads(z.read(root+'kaissreich_OWNER_RECOVERY.json'))
        for path,value in owner['donorSha256'].items():assert hashlib.sha256(z.read(root+path)).hexdigest()==value
        r=json.loads(z.read(root+'kaissreich_RAIL.json'))
        assert len(r['rails'])==519
        for line in r['rails']:
            assert all(b in new[a]['lNeighboringProvinces'] for a,b in pairwise(line['path']))
        assert sorted(map(int,z.read('assets/map/Earth/data/regions').replace(b'\n',b'').strip(b';').split(b';')))==list(range(10596))
        tags=set(z.read('assets/game/terrain_types/Age_of_Civilizations').decode().strip(';').split(';'))
        assert tags=={'平原','森林','丘陵','山地','丛林','沼泽','citi','沙漠','荒芜之地','河流','港口','小镇'}
        for p in new:
            if not sea(p):assert p['provinceInfo']['sTerrainTAG'] in tags
        total=0
        for s in [1,3,4,5,7]:
            blob=z.read(f'assets/map/Earth/data/scales/provinces/masks_10596_{s}.bin')
            n,*idx=struct.unpack_from('>10598I',blob)
            assert n==len(new) and idx[0]==4*10598 and idx[-1]==len(blob)
            for p,(a,b) in zip(new,pairwise(idx)):
                if sea(p):
                    assert a==b
                    continue
                raw=zlib.decompress(blob[a:b]);w,h,pix=struct.unpack_from('>iii',raw)
                assert pix==2 and w*h*2+12==len(raw) and any(raw[13::2])
                assert (w,h)==tuple((max(p[key])-min(p[key]))*s for key in ['lPointsX','lPointsY'])
                total+=1
        print('PASS all four ZIPs,',total,'CIM planes, 519 connected rail lines, regions, tags, component equality')
if __name__=='__main__':check(*map(Path,sys.argv[1:]))
