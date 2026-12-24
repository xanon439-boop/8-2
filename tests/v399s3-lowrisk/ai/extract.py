"""Extract and relocate only each shipped loader's _2 instruction block."""
import re
from pathlib import Path
import sys

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
APP = "L" + PACKAGE + "/"
HANDLE = "Lcom/badlogic/gdx/files/FileHandle;"


def unique(pattern, text, label):
    matches = list(re.finditer(pattern, text, re.MULTILINE))
    if len(matches) != 1:
        raise ValueError(f"{label}: expected one {pattern!r}, found {len(matches)}")
    return matches[0]


def method_block(source, name):
    header = unique(rf"^\.method [^\n]*\b{name}\(I\)V\n", source, name)
    tail = source.index("\n.end method", header.end())
    return source[header.end():tail]


def probe(source, name, probe_name, mode):
    method = method_block(source, name)
    registers = unique(r"^\s*\.registers (\d+)$", method, name).group(1)
    suffix = unique(r'^\s*const-string(?:/jumbo)? [vp]\d+, "_2"\s*$', method, name)
    selectors = list(re.finditer(
        rf"^    invoke-static \{{\}}, {APP}CFG;->readLocalFiles\(\)Z$", method[:suffix.start()], re.MULTILINE
    ))
    if not selectors:
        raise ValueError(f"{name}: missing local/internal selector")
    start = selectors[-1].start()
    before_read = method[suffix.end():]
    if mode == "candidate":
        helper = unique(
            rf"^    invoke-static \{{([vp]\d+), ([vp]\d+)\}}, {APP}SaveSafe;->restoreAggressiveness\({HANDLE}Z\)Z$",
            before_read, name,
        )
        outcome = before_read[helper.end():]
        guard = re.match(
            r"\s*move-result (?P<result>[vp]\d+)\s+if-nez (?P=result), (?P<done>:[\w$]+)\b", outcome
        )
        if not guard:
            raise ValueError(f"{name}: expected helper result to guard success")
        end = re.search(rf"^    {re.escape(guard['done'])}$", outcome, re.MULTILINE)
        if not end:
            raise ValueError(f"{name}: missing success label")
        body_end = suffix.end() + helper.end() + end.end()
        preserved = outcome[guard.end():end.start()]
        if "return-void" not in preserved or "SaveManager;->saveTag:" not in preserved:
            raise ValueError(f"{name}: damaged settings must cancel the load")
        wrap = ""
    else:
        store = unique(
            rf"^    sput [vp]\d+, {APP}Game_Calendar;->AI_AGGRESSIVNESS:F$",
            before_read, name,
        )
        body_end = suffix.end() + store.end()
        wrap = """    :try_end_legacy_probe
    .catch Lcom/badlogic/gdx/utils/GdxRuntimeException; {:try_start_legacy_probe .. :try_end_legacy_probe} :legacy_ignored
    .catch Ljava/io/IOException; {:try_start_legacy_probe .. :try_end_legacy_probe} :legacy_ignored
    .catch Ljava/lang/ClassNotFoundException; {:try_start_legacy_probe .. :try_end_legacy_probe} :legacy_ignored

    return-void

    :legacy_ignored
    move-exception v0
"""
    original = method[start:body_end]
    arrays = set(re.findall(r"^    aget-object [vp]\d+, ([vp]\d+), p1$", original, re.MULTILINE))
    appends = re.findall(
        r"^    invoke-virtual \{[vp]\d+, ([vp]\d+)\}, Ljava/lang/StringBuilder;->append\(Ljava/lang/String;\)",
        original, re.MULTILINE,
    )
    if len(arrays) != 1 or len(appends) != 12 or appends[0] != appends[6] or appends[3] != appends[9]:
        raise ValueError(f"{name}: cannot identify slot array, base path and separator")
    (slot_array,) = arrays
    prefix, slash = appends[0], appends[3]
    if len(set((slot_array, prefix, slash))) != 3:
        raise ValueError(f"{name}: overlapping live inputs")
    temps = [f"v{i}" for i in range(int(registers)-2) if f"v{i}" not in (slot_array, prefix, slash)]
    index, slot = temps[-2:]
    # Only the host's index read is substituted. The original source selector and I/O stay intact.
    bootstrap = f"""
    const-string {prefix}, "saves/games/"

    const-string {slash}, "/"

    const/4 {index}, 0x1

    new-array {slot_array}, {index}, [Ljava/lang/String;

    const-string {slot}, "test"

    const/4 {index}, 0x0

    aput-object {slot}, {slot_array}, {index}
"""
    ignored = re.compile(r"^\s*(?:\.catch\b|\.catchall\b|\.line\b|:(?:try_start|try_end)_\w+\s*$)")
    body = "\n".join(line for line in original.splitlines() if not ignored.match(line))
    baseline_begin = "    :try_start_legacy_probe\n" if wrap else ""
    return (
        f".method static {probe_name}(II)V\n    .registers {registers}\n"
        + bootstrap + "\n" + baseline_begin + body + "\n\n"
        + wrap + "    return-void\n.end method\n"
    )


def main():
    source_dir, destination, mode = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
    if mode not in ("candidate", "baseline"):
        raise ValueError(f"Unknown mode {mode}")
    source = (source_dir / PACKAGE / "Game.smali").read_text(encoding="utf-8")
    package_dir = destination / PACKAGE
    package_dir.mkdir(parents=True, exist_ok=True)
    compiled = [
        f".class final {APP}SettingsPathProbe;\n.super Ljava/lang/Object;\n",
        probe(source, "loadSavedGame", "legacy", mode),
        probe(source, "loadSavedGame_NEW", "modern", mode),
    ]
    (package_dir / "SettingsPathProbe.smali").write_text("\n".join(compiled), encoding="utf-8")
    # JVM runtime executes the exact shipped SaveSafe bytecode too.
    safe = (source_dir / PACKAGE / "SaveSafe.smali").read_bytes()
    (package_dir / "SaveSafe.smali").write_bytes(safe)


if __name__ == "__main__":
    main()
