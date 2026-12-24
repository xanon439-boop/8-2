#!/usr/bin/env python3
"""Build the v399s26 land combat, template and observer overlay on v399s9."""
from hashlib import sha256
from importlib import import_module
from pathlib import Path
import re
import shutil
from tempfile import TemporaryDirectory

import build_v399s25 as s25
from v399s10_startup import P, PKG

base = s25.base
SRC = s25.SRC
GAMEPLAY = SRC / "v399s26-gameplay"
source_overrides = s25.source_overrides
MODULES = ("stats", "combat", "terrain", "templates", "bubble")
ADDED = ("ArmyStats399s26", "LandExchange399s26", "Terrain399s26",
         "Presets399s26", "ObserverBattle399s26")


def modules():
    return [import_module("v399s26_" + name) for name in MODULES]


def declarations(patches):
    """One reversible writer per class. Keep both sides of every DEX call explicit."""
    targets, calls = {}, {}
    for module in patches:
        if not module.TARGETS or not module.CALLS:
            raise ValueError(f"Incomplete s26 module {module.__name__}")
        for name, digest in module.TARGETS.items():
            if name in targets:
                raise ValueError(f"Conflicting s26 patches for {name}")
            if not re.fullmatch(r"[A-Za-z0-9_$]+", name) or not re.fullmatch("[0-9a-f]{64}", digest):
                raise ValueError(f"Invalid s25 baseline for {name}")
            targets[name] = module
        for caller, expected in module.CALLS.items():
            if caller in calls or not expected or any(count < 1 for count in expected.values()):
                raise ValueError(f"Conflicting or empty s26 calls for {caller}")
            calls[caller] = expected
    return targets, calls


def check_calls(smali):
    # Check s25 again on the final files, including owners touched by both versions.
    s25.check_calls(smali)
    _, calls = declarations(modules())
    required = set(calls).union(*calls.values())
    methods = {}
    for owner in set(ADDED) | {key[0] for key in required}:
        source = (smali / PKG / (owner + ".smali")).read_text(encoding="utf-8")
        if not re.fullmatch(r"\.class (?:\S+ )*" + re.escape(P + owner + ";"), source.partition("\n")[0]):
            raise ValueError(f"Unexpected class declaration for {owner}")
        for block in source.split("\n.method ")[1:]:
            header, _, body = block.partition("\n")
            *flags, signature = header.split()
            name, _, proto = signature.partition("(")
            key = (owner, name, "(" + proto)
            if key in required:
                body, end, _ = body.partition("\n.end method")
                if key in methods or {"native", "abstract"}.intersection(flags) or not end:
                    raise ValueError(f"Expected one implementation for {key}")
                methods[key] = (flags, body)
    missing = required - methods.keys()
    if missing:
        raise ValueError(f"Missing s26 implementations: {sorted(missing)}")

    for caller, expected in calls.items():
        for target, count in expected.items():
            owner, name, proto = target
            flags, _ = methods[target]
            if "static" not in flags or ("private" in flags and caller[0] != owner):
                raise ValueError(f"Missing accessible static {target}")
            invoke = r"(?m)^[ \t]*invoke-static(?:/range)?[ \t]+\{[^}\n]*\},[ \t]*"
            actual = len(re.findall(invoke + re.escape(P + owner + ";->" + name + proto) + "$",
                                    methods[caller][1]))
            if actual != count:
                raise ValueError(f"{caller}: expected {count} calls to {target}, found {actual}")


def restore_source(module, name, source):
    original = module.restore(name, source)
    if sha256(original.encode("utf-8")).hexdigest() != module.TARGETS[name]:
        raise ValueError(f"Wrong s25 baseline for {name}")
    return original


def patch_all(smali):
    patches = modules()
    targets, _ = declarations(patches)
    for module in patches:
        module.patch_all(smali)
    for name, module in targets.items():
        restore_source(module, name, (smali / PKG / (name + ".smali")).read_text(encoding="utf-8"))
    check_calls(smali)


def post_overlay(smali):
    targets, _ = declarations(modules())
    if not any(b"399s26" in (smali / PKG / (name + ".smali")).read_bytes() for name in targets):
        s25.post_overlay(smali)
        patch_all(smali)
        return

    # Undo only s26 in an isolated copy. s25 then replays s24 and earlier
    # versions against their exact inputs, even for classes edited repeatedly.
    with TemporaryDirectory(prefix="v399s26-replay-") as temp:
        stage = Path(temp) / "smali"
        shutil.copytree(smali, stage)
        for name, module in targets.items():
            path = stage / PKG / (name + ".smali")
            raw = path.read_bytes()
            newline = "\r\n" if b"\r\n" in raw else "\n"
            restored = restore_source(module, name, raw.decode("utf-8").replace("\r\n", "\n"))
            path.write_bytes(restored.replace("\n", newline).encode("utf-8"))
        s25.post_overlay(stage)
        patch_all(stage)
        files = {p.relative_to(smali) for p in smali.rglob("*.smali")}
        if files != {p.relative_to(stage) for p in stage.rglob("*.smali")}:
            raise ValueError("Changed smali file set on replay")
        for path in files:
            if (smali / path).read_bytes() != (stage / path).read_bytes():
                raise ValueError(f"Non-idempotent patch in {path}")


def main():
    s24 = s25.s24
    s23 = s24.s23
    s22 = s23.s22
    sources = sorted((SRC / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(SRC / "v399s20-gameplay" / (owner + ".java") for _, owner in s22.s21.COMBAT))
    sources.extend(sorted(SRC / "v399s22-visual" / (owner + ".java") for owner in s22.VISUAL))
    sources.append(SRC / "v399s23-gameplay" / (s23.REFIT + ".java"))
    sources.extend(s24.GAMEPLAY / (owner + ".java") for owner in s24.ADDED)
    sources.extend(s25.GAMEPLAY / (owner + ".java") for owner in s25.ADDED)
    added = sorted(GAMEPLAY.glob("*.java"))
    if [path.stem for path in added] != sorted(ADDED):
        raise ValueError(f"Expected exactly {ADDED} under {GAMEPLAY}")
    declarations(modules())
    base.main(version="v399s26", extra_sources=sources + added, source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
