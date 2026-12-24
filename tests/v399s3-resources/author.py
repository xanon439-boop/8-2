"""逐省核对两版剧本作者的六类资源及地图标识，可导出原始资源清单。"""
import argparse
import csv
import hashlib
from pathlib import Path
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools'))
from jser import Reader, val


def read(data):
    reader = Reader(data)
    value = reader.read()
    assert reader.o == len(data), '序列化流未完整读取'
    return value.fields


def resources(main, expected_hash):
    assert hashlib.sha256(main).hexdigest() == expected_hash
    data = read(main)
    records = data['resourceDeposits'].fields['_map']
    rows = {val(province): tuple(values) for province, values in records}
    key, raw_shapes = data['depositsMapKey'].split('|')
    shapes = dict(item.split(':') for item in raw_shapes.rstrip(',').split(','))
    shapes = {int(province): shape for province, shape in shapes.items()}
    assert len(records) == len(rows) == len(shapes) == 406 and rows.keys() == shapes.keys()
    assert all(len(v) == 6 and all(n >= 0 for n in v) and any(v) for v in rows.values())
    return key, shapes, rows, data['lCivsTags'].fields['_list']


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, help='导出原剧本资源量 TSV')
    args = parser.parse_args()
    legacy = (ROOT / 'release/kaissreich/kaissreich').read_bytes()
    with ZipFile(ROOT / 'release/kaissreich-6596/kaissreich_6596_完整剧本.zip') as archive:
        updated = archive.read('kaissreich/kaissreich')
        owners = read(archive.read('kaissreich/kaissreich_PD'))['lProvinceOwners'].fields['_list']
    old_key, old_shapes, old_rows, _ = resources(legacy, '6b097c0a4da5204da8037867d8cbaa69c69e7052e2f008d38177384f67b81b94')
    key, shapes, rows, countries = resources(updated, '6780776715467eb9b5230e80a5cb62c9de239142c4cfef5213616de1de495f3c')
    assert old_key == 'Earth:4397:shape-334f2fdc239896c8' and key == 'Earth:6596:shape-afe27708bf02fd6'
    assert rows == old_rows, '两个作者版存在移动或变更的矿点'
    assert sum(old_shapes[p] != shapes[p] for p in rows) == 196
    totals = tuple(map(sum, zip(*rows.values())))
    assert totals == (3562, 1784, 1869, 1596, 1733, 1461)
    print('406 个省号和六维资源逐行相同，210 个矿省轮廓相同，196 个改变。')
    print('钢、油、橡胶、铝、钨、铬原始总量', *totals)
    if args.output:
        with args.output.open('w', encoding='utf-8', newline='') as handle:
            table = csv.writer(handle, delimiter='\t', lineterminator='\n')
            table.writerow(('省号', '开局国家标签', '钢铁', '石油', '橡胶', '铝', '钨', '铬', '4397省形状', '6596省形状'))
            for province, values in sorted(rows.items()):
                owner = val(owners[province])
                nation = countries[owner - 1] if owner else '中立'
                table.writerow((province, nation, *values, old_shapes[province], shapes[province]))


if __name__ == '__main__':
    main()
