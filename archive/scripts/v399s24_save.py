"""Retarget only the 18 save-shard serializers. Validate both files before writing."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
OLD = f"L{PKG}/CFG;->serialize(Ljava/lang/Object;)[B"
NEW = OLD.replace("/CFG;", "/SaveBuffer399s24;")
TARGETS = (
    ("SaveManager", "static saveBody399s()V", 16, [0] * 13 + [8, 8, 3, 2],
     "fecc735d30cae091874796ea0045b5b3c2a429d745333b61d5b684a72bbb38fc"),
    ("PBSaveData", "protected static save()V", 3, [1],
     "4a6e756ca7f0671cb07a9ad3dd34e36c943396f6bd4d80472f20b47a16141b4e"),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    pending = []
    for owner, method, registers, args, digest in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes()
        text = raw.replace(b"\r\n", b"\n").decode("utf-8")
        original = text.replace(NEW, OLD)
        header = f".method {method}\n    .registers {registers}\n"
        body = original.partition(header)[2].partition(".end method")[0]
        calls = [line for line in body.splitlines() if OLD in line]
        if (sha256(original.encode()).hexdigest() != digest
                or original.count(OLD) != len(args)
                or calls != [f"    invoke-static {{v{v}}}, {OLD}" for v in args]):
            raise ValueError(f"Unexpected save serializer in {owner}")
        if text == original:
            pending.append((path, raw.replace(OLD.encode(), NEW.encode())))
        elif OLD in text:
            raise ValueError(f"Partial save patch in {owner}")
    if pending and len(pending) != len(TARGETS):
        raise ValueError("Partial save patch across files")
    for path, updated in pending:
        path.write_bytes(updated)
