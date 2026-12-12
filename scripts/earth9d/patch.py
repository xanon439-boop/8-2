"""针对核验过的原始 Earth 合并包重建邻接，保留几何及遮罩。"""
import gzip
import hashlib
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import zipfile

HERE = Path(__file__).resolve().parent
DATA = 'Earth/data/'
DAT = DATA + 'Earth_6596.dat'
IDX = DATA + 'Earth_6596.idx'


def build(source, jar, dest):
    if hashlib.sha256(source.read_bytes()).hexdigest() != '4934cbae7ff7301fcd11565aa27b3ec2ad35945b6361d7c7e72adfc1182f0c55':
        raise ValueError('仅用于原始 Earth 合并包，不能套用其他版图')
    with zipfile.ZipFile(source) as z, tempfile.TemporaryDirectory() as tmp:
        src, idx = z.read(DAT), bytearray(z.read(IDX))
        data = bytearray(src[:5])
        edits = HERE / 'edits.tsv'
        for line in edits.read_text().splitlines():
            pid = line.split()[0]
            (Path(tmp)/pid).write_bytes(z.read(DATA+'provinces/'+pid))
        subprocess.run(['javac', '-classpath', jar, '-d', tmp, HERE/'Adjust.java'], check=True)
        log = subprocess.check_output(['java', '-cp', tmp+':'+str(jar),
                                       'age.of.civilizations2.jakowski.lukasz.Adjust', tmp, edits], text=True)
        updated = dict(tuple(map(int, line.split())) for line in log.splitlines())
        offset, cur = 5, 8
        files = {}
        for i in range(6596):
            size, = struct.unpack_from('>I', src, offset)
            offset += 4
            if struct.unpack_from('>II', idx, cur) != (offset, size):
                raise ValueError('分片位置错误 '+str(i))
            packed = src[offset:offset+size]
            offset += size
            if i in updated:
                raw = (Path(tmp)/str(i)).read_bytes()
                packed = gzip.compress(raw, mtime=0)
                files[DATA+'provinces/'+str(i)] = raw
                struct.pack_into('>I', idx, cur+8, len(raw))
                struct.pack_into('>Q', idx, cur+36, updated[i])
            struct.pack_into('>II', idx, cur, len(data)+4, len(packed))
            data += struct.pack('>I', len(packed)) + packed
            cur += 49 + (16 if i < 4397 else 0) + 40*idx[cur+48]
        if offset != len(src) or cur+4 != len(idx):
            raise ValueError('索引长度错误')
        struct.pack_into('>I', idx, cur, len(data))
        files.update({DAT: data, IDX: idx})
        dest.mkdir(exist_ok=True, parents=True)
        with zipfile.ZipFile(dest/'Earth.zip', 'w', zipfile.ZIP_DEFLATED) as full:
            for name in z.namelist():
                full.writestr(name, files[name] if name in files else z.read(name))
        with zipfile.ZipFile(dest/'Earth_patch.zip', 'w', zipfile.ZIP_DEFLATED) as patch:
            for name, content in files.items():
                patch.writestr('assets/map/'+name, content)
        print('Earth updated:', len(updated), 'provinces, packed size', len(data))


if __name__ == '__main__':
    build(*map(Path,sys.argv[1:]))
