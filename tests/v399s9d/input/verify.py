"""只需 Android build-tools 的公开校验工具，不需要签名密钥。"""
import base64
import io
import os
import re
import subprocess
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[3]
OLD = ROOT / 'release/studio-1.23/KR-Studio-1.23.apk'
NEW = Path(os.getenv('STUDIO_APK', ROOT / 'release/studio-1.24/KR-Studio-1.24.apk'))
TOOLS = Path(os.environ['BUILD_TOOLS'])
os.environ['LD_LIBRARY_PATH'] = str(TOOLS / 'lib64') + os.pathsep + os.environ.get('LD_LIBRARY_PATH', '')


def check(apk, code, name):
    print(apk.name, sha256(apk.read_bytes()).hexdigest())
    badge = subprocess.check_output([TOOLS / 'aapt2', 'dump', 'badging', apk], text=True)
    assert f"package: name='studio.scenario.krstudio.creator' versionCode='{code}' versionName='{name}'" in badge
    assert "launchable-activity: name='studio.scenario.files.Studio'" in badge
    assert not re.search(r'^uses-permission', badge, re.MULTILINE)
    print(badge.splitlines()[0])
    subprocess.run([TOOLS / 'zipalign', '-c', '4', apk], check=True)
    signature = subprocess.check_output(['java', '-jar', TOOLS / 'lib/apksigner.jar', 'verify',
                                         '--verbose', '--print-certs', apk], text=True)
    assert "Verified using v2 scheme (APK Signature Scheme v2): true" in signature
    cert, = re.findall(r'Signer #\d+ certificate SHA-256 digest: ([a-f0-9]{64})', signature)
    print('PASS v2 + zipalign', cert)
    return cert


assert check(OLD, 25, '1.23') == check(NEW, 26, '1.24')
with ZipFile(OLD) as old, ZipFile(NEW) as new:
    assert new.testzip() is None
    assert old.read('classes.dex') == new.read('classes.dex')
    html = new.read('assets/studio.html')
    crc, text = re.search(rb'id="studio-builtin-earth"[^>]+data-sha256="([a-f0-9]+)">([^<]+)</script>', html).groups()
    raw = base64.b64decode(text, validate=True)
    assert sha256(raw).hexdigest().encode() == crc
    print('PASS 同包名、同证书、版本递增、DEX 未变、CRC 通过，内置 Earth SHA-256', crc.decode())
    if 'EARTH_ZIP' in os.environ:
        with ZipFile(io.BytesIO(raw)) as builtin, ZipFile(os.environ['EARTH_ZIP']) as expected:
            for member in builtin.namelist():
                assert expected.read(member) == builtin.read(member)
            assert any(path.endswith('Earth/data/Earth_6596.dat') for path in builtin.namelist())
            assert any(path.endswith('Earth/data/Earth_6596.idx') for path in builtin.namelist())
            print('PASS 内置地图与指定 Earth 数据逐项一致', len(builtin.namelist()))
