#!/usr/bin/env python3
"""Build the v399s18 complete overlay from the pinned v399s9 DEX."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import zipfile
import zlib

import v399s10_startup
import v399s11_ai
import v399s12_combat_night
import v399s13_supply_ai
import v399s14_land
import v399s14_naval
import v399s14_map_supply
import v399s15_naval_ui
import v399s15_force_perf
import v399s15_commander_ledger
import v399s16_visual
import v399s17_mapstyle
import v399s18_counters
import v399s18_labels
import v399s18_ui

ROOT = Path(__file__).resolve().parents[1]
DIGEST = "5e3cb43927256433e0586deccf889b3dc397d1b4a8de78044a888e516ab9729d"


def run(*args):
    subprocess.run(list(map(str, args)), check=True)


def export_smali(smali, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    staged = Path(tempfile.mkdtemp(prefix=".smali-", dir=target.parent))
    backup = staged.with_name(staged.name + ".backup")
    try:
        shutil.copytree(smali, staged, dirs_exist_ok=True)
        had_target = target.exists()
        if had_target:
            target.rename(backup)
        try:
            staged.rename(target)
        except BaseException:
            if had_target:
                backup.rename(target)
            raise
    finally:
        if staged.exists():
            shutil.rmtree(staged)
    if had_target:
        shutil.rmtree(backup)


def patch_focus(smali):
    path = smali / v399s10_startup.PKG / "CountryPanelChrome399s9.smali"
    prefix = v399s10_startup.P
    state = prefix + "FocusTrees$CountryState;"
    node = prefix + "FocusTrees$Node;"
    country = prefix + "IndustryRules$Country;"
    days = f""".method public static focusDays(I{state})I
    .locals 4

    if-lez p0, :zero
    if-eqz p1, :zero
    iget v0, p1, {state}->progress:I
    int-to-long v0, v0
    const-wide/16 v2, 0x6
    mul-long/2addr v0, v2
    iget-object v2, p1, {state}->activeId:Ljava/lang/String;
    if-eqz v2, :clamp
    invoke-static {{p0}}, {prefix}IndustryRules;->country(I){country}
    move-result-object p0
    if-eqz p0, :clamp
    iget-object v3, p0, {country}->focusClock148:Ljava/lang/String;
    invoke-virtual {{v2, v3}}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :clamp
    iget v2, p0, {country}->focusDayCarry148:I
    if-lez v2, :clamp
    int-to-long v2, v2
    add-long/2addr v0, v2
    :clamp
    const-wide/16 v2, 0x0
    cmp-long v2, v0, v2
    if-lez v2, :zero
    const-wide/32 v2, 0x7fffffff
    invoke-static {{v0, v1, v2, v3}}, Ljava/lang/Math;->min(JJ)J
    move-result-wide v0
    long-to-int v0, v0
    return v0
    :zero
    const/4 v0, 0x0
    return v0
.end method
"""
    label = f""".method public static focusProgressLabel({state}{node}I)Ljava/lang/String;
    .locals 3

    if-eqz p0, :empty
    if-eqz p1, :empty
    iget v0, p1, {node}->krDays391:I
    if-lez v0, :turns
    const-string v1, "天"
    goto :format
    :turns
    iget p2, p0, {state}->progress:I
    iget v0, p1, {node}->turns:I
    const-string v1, "回合"
    :format
    new-instance v2, Ljava/lang/StringBuilder;
    invoke-direct {{v2}}, Ljava/lang/StringBuilder;-><init>()V
    invoke-virtual {{v2, p2}}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string p2, "/"
    invoke-virtual {{v2, p2}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {{v2, v0}}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {{v2, v1}}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {{v2}}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    return-object v2
    :empty
    const-string v2, ""
    return-object v2
.end method
"""

    def edit(text):
        for method in (days, label):
            header = method.splitlines()[0]
            if header not in text.splitlines():
                text = text.rstrip("\n") + "\n\n" + method
        return text

    original = path.read_text(encoding="utf-8")
    patched = edit(original)
    if edit(patched) != patched:
        raise ValueError("Non-idempotent focus patch")
    if patched != original:
        path.write_text(patched, encoding="utf-8", newline="\n")


def check_visual_calls(smali):
    """smali accepts unresolved references. Check the visual hook owners before assembly."""
    root = smali / v399s10_startup.PKG
    implementations = ("Visual399s16", "MapVisual399s16", "MapStyle399s17",
                       "CounterStyle399s18", "MapLabels399s18", "Panel399s18")
    callers = (
        "Decide358", "FormationDockUi", "Command376", "ArmyDesk", "AoCGame",
        "CommandHud326", "CommandDrawer$Button", "Alert397x",
        *v399s17_mapstyle.RULES, "MapStyle399s17$Lazy",
        "DivisionCounters", "UprightCounters", "BattlePlans", "Civilization_Region",
        *(owner for owner, _, _, _ in v399s18_ui.TARGETS),
    )
    exposed = {}
    for owner in implementations:
        source = (root / (owner + ".smali")).read_text(encoding="utf-8")
        if not re.search(r"(?m)^\.class .* " + v399s10_startup.P + owner + r";$", source):
            raise ValueError(f"Unexpected visual class declaration: {owner}")
        exposed[owner] = set()
        for header in re.findall(r"(?m)^\.method (.+)$", source):
            *flags, signature = header.split()
            if "static" in flags and not {"private", "abstract", "native"}.intersection(flags):
                exposed[owner].add(signature)

    call = re.compile(r"(?m)^[ \t]*invoke-static(?:/range)? \{[^}]*\}, "
                      + v399s10_startup.P + r"(\w+);->(\S+)")
    for caller in (*callers, *implementations):
        source = (root / (caller + ".smali")).read_text(encoding="utf-8")
        for owner, signature in call.findall(source):
            if owner in exposed and caller != owner and signature not in exposed[owner]:
                raise ValueError(f"{caller}: missing accessible static {owner}.{signature}")


def order_smali(smali, ordered):
    # smali.Main sorts File objects in a TreeSet. Number the inputs in Windows
    # path order so that other hosts reproduce the same DEX type-list order.
    def windows_key(path):
        name = path.relative_to(smali).as_posix().replace("/", "\\")
        return name.lower(), name

    ordered.mkdir()
    for index, path in enumerate(sorted(smali.rglob("*.smali"), key=windows_key), 1):
        target = ordered / f"{index:05d}.smali"
        try:
            os.link(path, target)
        except OSError:
            shutil.copyfile(path, target)


def historical_release(path, version="v399s18"):
    release = (ROOT / "release").resolve()
    return path.is_relative_to(release) and not path.is_relative_to(release / version)


def apply_source_overrides(sources, source_overrides):
    """Replace a unique Java input in place in the compilation order."""
    if not source_overrides:
        return sources
    names = [path.name for path in sources]
    if len(set(names)) != len(names):
        raise ValueError("Duplicate Java source name before overrides")
    for original, replacement in source_overrides.items():
        if not all(isinstance(path, Path) and path.is_absolute() for path in (original, replacement)):
            raise ValueError("Source overrides require absolute Path objects")
        if original not in sources or not original.is_file():
            raise ValueError(f"Missing original Java source: {original}")
        if original.suffix != ".java" or replacement.name != original.name:
            raise ValueError(f"Expected same-name Java replacement for {original}: {replacement}")
        if not replacement.is_file() or original.samefile(replacement):
            raise ValueError(f"Missing or duplicate Java replacement: {replacement}")
    return [source_overrides.get(path, path) for path in sources]


def build(args, work, source, *, version="v399s18", extra_sources=(), post_overlay=None,
          source_overrides=None, prepare_api=None):
    dest = args.output.resolve()
    jdk17 = args.tools.parent / "aoc2_tools/jdk-17.0.21.1+2"
    jdk = args.jdk or (jdk17 if jdk17.is_dir() else args.tools / "temurin-21.0.11+10")
    blocked = [args.tools, ROOT / "src", ROOT / "scripts", jdk]
    if args.cached_smali:
        blocked.append(args.cached_smali)
        package = args.cached_smali / v399s10_startup.PKG
        if not (package / "AoCGame.smali").is_file() or any(args.cached_smali.rglob("*399s1*.smali")):
            raise ValueError("Refusing invalid or already-patched --cached-smali directory")
    if (historical_release(dest, version) or dest == args.base.resolve()
            or any(dest.is_relative_to(path.resolve()) for path in blocked)):
        raise ValueError("Unsafe --output destination")

    sources = [ROOT / path for path in (v399s10_startup.SOURCES + v399s11_ai.SOURCES
                                        + v399s12_combat_night.SOURCES)]
    supply_sources = sorted((ROOT / "src/v399s13-supply-ai").glob("*.java"))
    sources.extend(supply_sources)
    warfare_sources = sorted((ROOT / "src/v399s14-warfare").glob("*.java"))
    sources.extend(warfare_sources)
    complete_sources = sorted((ROOT / "src/v399s15-complete").glob("*.java"))
    sources.extend(complete_sources)
    sources.extend(sorted((ROOT / "src/v399s16-visual").glob("*.java")))
    sources.extend(sorted((ROOT / "src/v399s17-mapstyle").glob("*.java")))
    sources.extend(ROOT / "src/v399s18-visual" / (name + ".java")
                   for name in ("CounterStyle399s18", "MapLabels399s18", "Panel399s18"))
    sources.extend(extra_sources)
    sources = apply_source_overrides(sources, source_overrides)
    java = jdk / "bin/java"
    jars = args.tools / "jars/*"
    smali = work / "smali"
    api = work / "api.jar"
    classes = work / "classes"
    dex = work / "compiled"
    overlay = work / "overlay"
    classes.mkdir()
    dex.mkdir()

    def disassemble(path, dest):
        run(java, "-cp", jars, "com.android.tools.smali.baksmali.Main",
            "disassemble", "--jobs", "4", path, "-o", dest)

    if args.cached_smali:
        shutil.copytree(args.cached_smali, smali)
    else:
        base = work / "base.dex"
        base.write_bytes(source)
        disassemble(base, smali)
    startup_sources = sources[:len(v399s10_startup.SOURCES)]
    v399s10_startup.apply(smali, startup_sources)
    v399s11_ai.apply(smali)
    v399s12_combat_night.apply(smali)
    v399s13_supply_ai.apply(smali)
    v399s14_land.apply(smali)
    v399s14_naval.apply(smali)
    v399s14_map_supply.apply(smali)
    v399s15_naval_ui.apply(smali)
    v399s15_force_perf.apply(smali)
    v399s15_commander_ledger.apply(smali)
    restore_api = prepare_api(smali) if prepare_api else None
    run(sys.executable, "-B", ROOT / "scripts/gpt378a/gen_stubs.py", smali, api,
        "--declared-exceptions")
    if restore_api:
        restore_api()
    run(jdk / "bin/javac", "--release", "8", "-encoding", "UTF-8", "-cp", api,
        "-d", classes, *sources)
    classes_jar = work / "classes.jar"
    with zipfile.ZipFile(classes_jar, "w", zipfile.ZIP_STORED) as jar:
        for p in sorted(classes.rglob("*.class")):
            jar.writestr(zipfile.ZipInfo(p.relative_to(classes).as_posix()), p.read_bytes())
    run(java, "-cp", args.tools / "jars/r8-8.5.35.jar", "com.android.tools.r8.D8",
        "--release", "--min-api", "19", "--lib", jdk, "--classpath", api,
        "--output", dex, classes_jar)
    disassemble(dex / "classes.dex", overlay)
    for path in sorted(overlay.rglob("*.smali")):
        target = smali / path.relative_to(overlay)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, target)
    post = getattr(v399s10_startup, "apply_post_overlay", None)
    if post:
        post(smali)
    patch_focus(smali)
    v399s16_visual.patch_all(smali)
    v399s17_mapstyle.patch_all(smali)
    v399s18_counters.patch_all(smali)
    v399s18_labels.patch_all(smali)
    v399s18_ui.patch_all(smali)
    if post_overlay:
        post_overlay(smali)
    check_visual_calls(smali)
    if args.keep_smali:
        target = args.keep_smali
        if target.is_symlink() or (hasattr(target, "is_junction") and target.is_junction()):
            raise ValueError("Refusing linked --keep-smali destination")
        target = target.resolve()
        protected = [ROOT, Path.cwd(), work, args.base, args.output, args.tools, jdk]
        if args.cached_smali:
            protected.append(args.cached_smali)
        if historical_release(target, version) or any(path.resolve().is_relative_to(target) for path in protected):
            raise ValueError("Unsafe --keep-smali destination")
        if target.exists():
            if any(target.iterdir()) and not (target / v399s10_startup.PKG / "AoCGame.smali").is_file():
                raise ValueError("Refusing to replace unrelated --keep-smali directory")
    output = work / "classes.dex"
    # 单线程固定 DEX 类型列表的写入顺序，使同一份源码能重建出相同字节。
    ordered = work / "ordered"
    order_smali(smali, ordered)
    run(java, "-cp", jars, "com.android.tools.smali.smali.Main", "assemble", "--jobs", "1", ordered, "-o", output)
    data = output.read_bytes()
    if (data[:8] != source[:8] or struct.unpack_from("<I", data, 32)[0] != len(data)
            or data[12:32] != hashlib.sha1(data[32:]).digest()
            or struct.unpack_from("<I", data, 8)[0] != zlib.adler32(data[12:])):
        raise ValueError("生成的 DEX 校验失败")
    if args.keep_smali:
        export_smali(smali, target)
    # 发布物只在完整构建和校验成功后替换。
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=dest.parent, delete=False) as f:
        pending = Path(f.name)
    try:
        shutil.copyfile(output, pending)
        pending.chmod(0o644)
        os.replace(pending, dest)
    finally:
        pending.unlink(missing_ok=True)
    print("v399s14:", ", ".join(path.stem for path in warfare_sources))
    print("v399s15:", ", ".join(path.stem for path in complete_sources))
    print(hashlib.sha256(data).hexdigest(), dest)


def main(*, version="v399s18", extra_sources=(), post_overlay=None, description=__doc__,
         source_overrides=None, prepare_api=None):
    parser = argparse.ArgumentParser(description=description)
    parser.add_argument("--base", type=Path, default=ROOT / "release/v399s9/classes.dex")
    parser.add_argument("--cached-smali", type=Path, help="Trusted v399s9 disassembly directory")
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--output", type=Path, default=ROOT / "release" / version / "classes.dex")
    parser.add_argument("--keep-smali", type=Path, nargs="?", const=ROOT.parent / f"aoc2-{version}-smali",
                        help="Copy final smali, replacing a previous smali export")
    args = parser.parse_args()
    source = args.base.read_bytes()
    if hashlib.sha256(source).hexdigest() != DIGEST:
        parser.error("Expected v399s9 classes.dex SHA-256 " + DIGEST)
    with tempfile.TemporaryDirectory(prefix=f"aoc2-{version}-") as stage:
        build(args, Path(stage), source, version=version, extra_sources=extra_sources,
              post_overlay=post_overlay, source_overrides=source_overrides, prepare_api=prepare_api)


if __name__ == "__main__":
    main()
