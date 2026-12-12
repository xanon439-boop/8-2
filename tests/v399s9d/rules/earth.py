"""验证 Earth 覆盖文件、旧版索引、全部邻接、铁路及原地块属性。"""
import gzip
from pathlib import Path
import struct
import sys
from zipfile import ZipFile

repo = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(repo/'scripts'))
from check_kr_scenario import items, json_data, serial_data

base = ZipFile(sys.argv[1])
patch = ZipFile(sys.argv[2])
folder = 'Earth/data/'
pack = patch.read('assets/map/' + folder + 'Earth_6596.dat')
index = patch.read('assets/map/' + folder + 'Earth_6596.idx')
previous = base.read(folder+'Earth_6596.idx')
assert index[:8] == previous[:8] and len(index) == len(previous)
old, new, changes = [], [], set()
cursor, offset = 8, 5
for i in range(6596):
    start, size, raw = struct.unpack_from('>III', index, cursor)
    assert start == offset+4 and struct.unpack_from('>I', pack, offset)[0] == size
    payload = gzip.decompress(pack[start:start+size])
    offset = start+size
    assert len(payload) == raw
    name = folder+'provinces/'+str(i)
    source = base.read(name)
    if payload != source:
        changes.add(i)
        assert patch.read('assets/map/'+name) == payload
    length = 49+(16 if i<4397 else 0)+40*index[cursor+48]
    for a,b in [(12,36),(44,length)]:
        assert previous[cursor+a:cursor+b] == index[cursor+a:cursor+b]
    cursor += length
    row = serial_data(payload).fields
    before = serial_data(source).fields if i in changes else row
    for key in ('lPointsX','lPointsY','lNeighboringSeaProvinces'):
        assert items(row[key]) == items(before[key])
    assert row['provinceInfo'].fields == before['provinceInfo'].fields
    assert row['iLevelOfPort'] == before['iLevelOfPort']
    old.append(items(before['lNeighboringProvinces']) + items(before['lNeighboringSeaProvinces']))
    current = items(row['lNeighboringProvinces']) + items(row['lNeighboringSeaProvinces'])
    assert len(current) == len(set(current)) and i not in current
    assert set(current) <= set(old[-1])
    new.append(current)
assert offset == len(pack) == struct.unpack_from('>I',index,cursor)[0] and cursor+4 == len(index)
assert len(changes) == 49 and sum(map(len,old))-sum(map(len,new)) == 57
for i, group in enumerate(new):
    assert all(i in new[j] for j in group)
    assert not old[i] or group
rail = json_data((repo/'assets/map/Earth/scenarios/kaissreich/kaissreich_RAIL.json').read_bytes())
for row in rail['rails']:
    assert all(b in new[a] for a,b in zip(row['path'],row['path'][1:]))
print('PASS Earth', len(new),'provinces',len(changes),'changed, all links reciprocal, no new isolated provinces,',len(rail['rails']),'rail routes')
