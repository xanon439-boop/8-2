"""Package 10,596 native cells, compressed scales and the migrated 1936 opening."""
import json, hashlib, sys, struct, csv, shutil, re
from pathlib import Path
from collections import deque, Counter, defaultdict
from itertools import pairwise
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
from geometry import BASE, TOTAL, PORT, LAND, INFO
from masks import SCALES
from terrain import FIELDS

ROOT=Path(__file__).resolve().parents[2]
SCEN='kaissreich'
EARTH='assets/map/Earth/'
TYPES='assets/game/terrain_types/'
PATCH='AoC2_v399s34_PATCH.zip'

def sha(raw):return hashlib.sha256(raw).hexdigest()
def encode(obj):return (json.dumps(obj,ensure_ascii=False,indent=2)+'\n').encode()
def archive(path,entries):
    with ZipFile(path,'w',allowZip64=False) as z:
        for k,b in sorted(entries.items()):
            info=ZipInfo(k)
            info.external_attr=0o100644<<16
            z.writestr(info,b,compress_type=ZIP_DEFLATED,compresslevel=7)
    print(path.name,len(entries),path.stat().st_size,flush=True)

def route(start,end,data,parent):
    assert start!=end
    allowed={parent[start],parent[end]}
    queue=deque([start]);prev={start:None}
    while queue:
        u=queue.popleft()
        if u==end:
            result=[]
            while u!=start:
                result.append(u);u=prev[u]
            return result[::-1]
        for v in data[u][LAND]:
            if parent[v] in allowed and v not in prev:
                prev[v]=u;queue.append(v)
    raise ValueError(('rail',start,end))

def migrate(base,raw,data,parent,binary):
    with ZipFile(raw) as z:
        result={k[len(SCEN)+1:]:z.read(k) for k in z.namelist()}
    for k in binary.namelist():
        if k.startswith(SCEN+'/'):result[k.split('/')[1]]=binary.read(k)
    # Only replace the serialized ASCII string and its modified-UTF length.
    # No other serialized country, fuel, equipment or army record is rewritten.
    old=(base/'key').read_bytes()
    new=(base/'key34').read_bytes()
    def record(b):return b't'+struct.pack('>H',len(b))+b
    assert result[SCEN].count(record(old))==1
    result[SCEN]=result[SCEN].replace(record(old),record(new))
    rails=json.loads(result[SCEN+'_RAIL.json'])
    fixes=segments=0
    for row in rails['rails']:
        path=[row['path'][0]]
        for a,b in pairwise(row['path']):
            if b in data[a][LAND]:path.append(b)
            else:
                fixes+=1
                path.extend(route(a,b,data,parent))
        # Remove local loops where two consecutive rails share an entry tile.
        simplified=[]
        for p in path:
            if p in simplified:simplified=simplified[:simplified.index(p)+1]
            else:simplified.append(p)
        assert simplified[0]==row['path'][0] and simplified[-1]==row['path'][-1]
        assert all(b in data[a][LAND] for a,b in pairwise(simplified))
        row['path']=simplified
        segments+=len(simplified)-1
    print('Reconnected',fixes,'rail links, now',segments,'hops on',len(rails['rails']),'lines')
    result[SCEN+'_RAIL.json']=encode(rails)
    meta=SCEN+'_OWNER_RECOVERY.json'
    spec=json.loads(result[meta])
    spec['targetLayout']=new.decode().split('|')[0]
    spec['donorSha256']={k:sha(b) for k,b in sorted(result.items()) if k!=meta}
    result[meta]=encode(spec)
    return {SCEN+'/'+k:b for k,b in result.items()}

def atlas(masks,data,s):
    # Prefix-sum offset table. One directly addressable zlib CIM per land cell.
    chunks=[];pos=[4*(TOTAL+2)]
    for i,p in enumerate(data):
        b=masks.read(f'data/scales/provinces/{s}/{i}') if p[PORT]>=-1 else b''
        chunks.append(b);pos.append(pos[-1]+len(b))
    return struct.pack(f'>{len(pos)+1}I',TOTAL,*pos)+b''.join(chunks)

def map_data(base,src,data,parent,files):
    with ZipFile(src/'one.zip') as z, ZipFile(base/'masks.zip') as masks:
        root='data/scales/provinces/'
        for k in [root+'Age_of_Civilizations','data/wasteland_maps/Age_of_Civilizations',
                  'data/resource-pairs.tsv']:files[k]=z.read(k)
        for s in SCALES:
            files[root+f'masks_10596_{s}.bin']=atlas(masks,data,s)
        # Native ocean/impassable rendering retains its original separate files.
        for k in masks.namelist():
            if data[int(k.split('/')[-1])][PORT]<-1:files[k]=masks.read(k)
        rows=[[int(x) for x in row.split(b';') if x] for row in z.read('data/regions').splitlines()]
        regions={i:row for row in rows for i in row}
        # Game.loadRegions puts unlisted provinces into the last region.
        extra=[i for i in range(BASE) if i not in regions]
        if extra:
            rows.append(extra)
            for i in extra:regions[i]=extra
        for j in range(BASE,TOTAL):regions[parent[j]].append(j)
        assert sorted(i for row in rows for i in row)==list(range(TOTAL))
        files['data/regions']=(''.join(';'.join(map(str,row))+';\n' for row in rows)).encode()
        pairs=json.loads(z.read('data/resource-migrations.json'))
        old=(base/'key').read_text().split('|')[0];new=(base/'key34').read_text().split('|')[0]
        h0,h1=[json.loads((base/(k+'-shapes.json')).read_text()) for k in ('old','new')]
        rows=[old+'\t'+new]+[f'{i}\t{a}\t{h1[i]}' for i,a in h0.items() if a!=h1[i]]
        name='resource-pairs-10596.tsv'
        files['data/'+name]=('\n'.join(rows)+'\n').encode()
        pairs.append({'from':old,'to':new,'file':name})
        files['data/resource-migrations.json']=encode(pairs)

def main(base,src,dex,out):
    out.mkdir(parents=True,exist_ok=True)
    data=list(map(json.loads,(base/'result.jsonl').open()))
    parent=list(map(int,(base/'parents').read_text().splitlines()))
    assert len(data)==len(parent)==TOTAL
    with ZipFile(base/'binary.zip') as binary:
        files={k:binary.read(k) for k in binary.namelist() if k.startswith('data/')}
        scenario=migrate(base,ROOT/'release/v399s33/kaissreich.zip',data,parent,binary)
    map_data(base,src,data,parent,files)
    terrain={'terrain_types/'+p.name:p.read_bytes() for p in (base.parent/'assets/game/terrain_types').iterdir()}
    cfg=(src/'config.json').read_text()
    # The phone export uses libGDX minimal JSON. Quote unquoted keys and
    # the root type, and remove the trailing comma for standard JSON readers.
    cfg=re.sub(r'(?m)^(\s*)([A-Za-z_]+):', r'\1"\2":',cfg)
    cfg=cfg.replace('"Age_of_Civilizations": Map','"Age_of_Civilizations": "Map"')
    cfg=json.loads(re.sub(r',(\s*\])',r'\1',cfg))
    earth,=cfg['Map']
    assert earth['NumberOfProvinces']==BASE and earth['MapName']=='Earth'
    earth.update(NumberOfProvinces=TOTAL,Scenario=SCEN)
    patch={'classes.dex':dex.read_bytes(),EARTH+'config.json':encode(cfg),
           'assets/frontline/research.json':(ROOT/'assets/frontline/research.json').read_bytes()}
    patch.update({'assets/game/'+k:v for k,v in terrain.items()})
    patch.update({EARTH+'scenarios/'+k:v for k,v in scenario.items()})
    patch.update({EARTH+k:v for k,v in files.items()})
    for k,v in patch.items():
        if k.startswith(EARTH+'data/') or k.startswith(EARTH+'scenarios/') and not k.endswith('_RESEARCH.json'):continue
        path=out/k;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(v)
    with (out/'地形参数.csv').open('w',encoding='utf-8-sig') as f:
        writer=csv.writer(f,lineterminator='\n')
        writer.writerow(['地形','战宽','增宽','行军成本','损耗系数','进攻修正','敌方空优','要塞上限','疾病','补给惩罚','卡车损耗','温度偏移'])
        for tag in terrain['terrain_types/Age_of_Civilizations'].decode().rstrip(';').split(';'):
            item=json.loads(terrain['terrain_types/'+tag+'.json'])
            w=item[FIELDS[0]]
            writer.writerow([item['sName'],w,w//2]+[item[k] for k in FIELDS[1:]])
    (out/'地块对应.csv').write_bytes((base/'terrain.csv').read_bytes().replace(b'\r\n',b'\n'))
    archive(out/'kaissreich.zip',scenario)
    archive(out/'terrain_types.zip',terrain)
    archive(out/'data.zip',files)
    archive(out/PATCH,patch)

if __name__=='__main__':main(*map(Path,sys.argv[1:]))
