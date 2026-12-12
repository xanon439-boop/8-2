"""在导出目录内做破坏性夹具测试，离开时恢复原清单，禁止传入项目原件。"""
import copy
import json
import os
from pathlib import Path
import subprocess
import sys

repo = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(repo / "scripts"))
from sync_owner_recovery import build_manifest

root = Path(os.environ["WORK"]) / "assets/map/Earth/scenarios/kaissreich"
if root.resolve().is_relative_to(repo):
    raise ValueError("测试目录必须位于项目外")
path = root / "kaissreich_OWNER_RECOVERY.json"
original = path.read_bytes()
doc = json.loads(original)
command = [sys.executable, "-B", str(repo / "scripts/sync_owner_recovery.py"), str(root), "--check"]
subprocess.run(command, check=True)
try:
    cases = [
        ("missing PD", lambda m: m["donorSha256"].pop("kaissreich_PD")),
        ("bad count", lambda m: m.update(sourceCount=30)),
        ("different map", lambda m: m.update(targetLayout="Other:6596:shape-abc")),
        ("invalid shape", lambda m: m.update(legacyLayout="Earth:4397:shape-nope")),
        ("alias overlap", lambda m: m.update(aliases=[["A", "B"], ["A", "C"]])),
        ("invalid policy", lambda m: m.update(archiveUnmarked=1)),
        ("invalid path", lambda m: m["donorSha256"].update({"events/../kaissreich": "0" * 64})),
        ("self reference", lambda m: m["donorSha256"].update({path.name: "0" * 64})),
    ]
    for label, change in cases:
        value = copy.deepcopy(doc)
        change(value)
        data = (json.dumps(value, ensure_ascii=False, indent=2) + "\n").encode()
        path.write_bytes(data)
        if label == "missing PD":
            result = subprocess.run(command, capture_output=True, text=True)
            assert result.returncode and "恢复清单缺少内置供体 kaissreich_PD" in result.stderr
        try:
            build_manifest(root)
        except ValueError:
            assert path.read_bytes() == data
        else:
            raise AssertionError(label)
    print("PASS E05 rejected", len(cases), "invalid manifests including mandatory PD")
finally:
    path.write_bytes(original)
