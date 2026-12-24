"""Check user exports, obtain the public geographic data and join split ZIP disks."""
import hashlib
from pathlib import Path
import struct
from subprocess import run
import sys
from zipfile import ZipFile
import elevation

def join(src):
    disks=[(src/('data.'+s)).read_bytes() for s in ['z01','z02','z03','zip']]
    blob=bytearray(b''.join(disks))
    eocd=len(blob)-22
    assert blob[eocd:eocd+4]==b'PK\x05\x06'
    n,size=struct.unpack_from('<HI',blob,eocd+10)
    start=eocd-size
    p=start
    for _ in range(n):
        assert blob[p:p+4]==b'PK\x01\x02'
        name,extra,comment,disk=struct.unpack_from('<4H',blob,p+28)
        offset=struct.unpack_from('<I',blob,p+42)[0]+sum(len(d) for d in disks[:disk])
        assert blob[offset:offset+4]==b'PK\x03\x04'
        struct.pack_into('<H',blob,p+34,0)
        struct.pack_into('<I',blob,p+42,offset)
        p+=46+name+extra+comment
    assert p==eocd and n==39087
    struct.pack_into('<HH',blob,p+4,0,0)
    struct.pack_into('<I',blob,p+16,start)
    dest=src/'one.zip'
    dest.write_bytes(blob)
    with ZipFile(dest) as z:assert z.testzip() is None
    print('Original map',n,'entries, SHA256',hashlib.sha256(blob).hexdigest())

def main(src):
    elevation.fetch(src/'elevation')
    for row in Path(__file__).with_name('input.sha256').read_text().splitlines():
        expected,name=row.split('  ')
        f=src/name
        if not f.exists() and name.startswith('ne_10m_'):
            group='10m_cultural' if 'populated' in name else '10m_physical'
            run(['curl','--fail','--retry','2','-sSL',f'https://naturalearth.s3.amazonaws.com/{group}/{name}',
                 '-o',str(f)],check=True)
        if hashlib.sha256(f.read_bytes()).hexdigest()!=expected:raise ValueError('Wrong input '+name)
    join(src)

if __name__=='__main__':main(Path(sys.argv[1]))
