"""Keep the spectator equipment threshold in sync with the opening check."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
P = "L" + PKG + "/"
DATA = "CountryData399s22"
CHART = "CountryChart399s22"
OLD = "    const-wide v19, 0x3feb333333333333L    # 0.85"
# The original v19:v20 pair feeds mul-double. Parameters start at v21.
NEW = (f"    invoke-static {{}}, {P}ArmyStock399s20;->openingThreshold399s23()D\n\n"
       "    move-result-wide v19")

# Match the s22 method and its enclosing class, including the 28% reserve target.
TARGETS = (
    (DATA, f"readiness({P}DivisionModel$Division;{P}Equipment$Recipe;[D[D)I", OLD, NEW, 1,
     "70d28485856ae5ce30b8f6256665b57c9a141e004980fda69ed53a39ba13bde5",
     "1244cecf95bdcb9acf4f0e708e1e4e723d703e55854da101479472254a9b6547"),
    (CHART, f"layout({P}{DATA};IIII)Ljava/util/List;", "85%", "80%", 2,
     "bf07d60eea2e3c8fd972c0999182da0a40dd8df2abfbefc079b79ac05f89ebb4",
     "ba805488ace993bdac1573170e4fcec3f24e403f2bc7b57c15fe73bcf2e80622"),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    writes = {}
    for owner, signature, old, new, count, method_hash, class_hash in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        methods = list(re.finditer(r"(?ms)^\.method [^\n]* " + re.escape(signature)
                                   + r"\n.*?^\.end method$", source))
        if len(methods) != 1:
            raise ValueError(f"Expected one {owner}.{signature}")
        match = methods[0]
        body = match.group()
        original = body.replace(new, old)
        patched = original.replace(old, new)
        restored = source[:match.start()] + original + source[match.end():]
        if (original.count(old) != count or body not in (original, patched)
                or sha256(original.encode()).hexdigest() != method_hash
                or sha256(restored.encode()).hexdigest() != class_hash):
            raise ValueError(f"Unexpected readiness overlay in {owner}")
        if body == original:
            result = source[:match.start()] + patched + source[match.end():]
            if "\r\n" in raw:
                result = result.replace("\n", "\r\n")
            writes[path] = result.encode()
    if writes and len(writes) != len(TARGETS):
        raise ValueError("Mixed readiness versions")
    for path, data in writes.items():
        path.write_bytes(data)
