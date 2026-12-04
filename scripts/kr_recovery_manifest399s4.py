"""按当前内置文件生成供体校验；不触碰用户本地剧本。"""
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "release/v399s3-local-owner-recovery/AoC2_v399s3_本地4397归属恢复.zip"
FOLDER = Path("assets/map/Earth/scenarios")
TAG = "kaissreich"
MANIFEST = TAG + "_OWNER_RECOVERY.json"


def sync():
    destination = ROOT / FOLDER / TAG
    with ZipFile(BASE) as archive:
        raw = archive.read((FOLDER / TAG / MANIFEST).as_posix())
        index = archive.read((FOLDER / "Age_of_Civilizations.owner-recovery").as_posix())
    manifest = json.loads(raw)
    manifest["donorSha256"] = {path.relative_to(destination).as_posix(): hashlib.sha256(path.read_bytes()).hexdigest()
                               for path in sorted(destination.rglob("*")) if path.is_file() and path.name != MANIFEST}
    (destination / MANIFEST).write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    (destination.parent / "Age_of_Civilizations.owner-recovery").write_bytes(index)


if __name__ == "__main__":
    sync()
