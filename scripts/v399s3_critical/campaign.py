"""Publish a campaign slot as one generation, retaining the v399s3 journal reader."""
import re

from patch388 import PKG, method, once

P = f"L{PKG}/"
DISK = P + "SaveDisk399s;"
STORE = P + "SaveStore399s;"
SLOT = P + "CampaignSlot399;"
FILE = "Ljava/io/File;"
STRING = "Ljava/lang/String;"


def body(original, registers, instructions):
    header = original.splitlines()[0]
    annotation = re.search(r"    \.annotation system Ldalvik/annotation/Throws;.*?    \.end annotation\n", original, re.S)
    throws = annotation[0] if annotation else ""
    return f"{header}\n    .registers {registers}\n{throws}\n{instructions}\n.end method"


def patch(tree):
    directory = tree / PKG
    disk = directory / "SaveDisk399s.smali"
    source = disk.read_text()
    for signature in ("digestFile(", "sha256("):
        source = once(source, ".method private static " + signature, ".method static " + signature)
    source = method(source, f"mkdir({FILE})V", lambda old: body(old, 1, f"    invoke-static {{p0}}, {P}DirectorySync399s;->mkdirs({FILE})V\n\n    return-void"))
    source = method(source, f"prepare({STRING})V", lambda old: body(old, 4, f"""    iget-object v0, p0, {DISK}->lengths:Ljava/util/LinkedHashMap;

    iget-object v1, p0, {DISK}->hashes:Ljava/util/LinkedHashMap;

    invoke-static {{p0, p1, v0, v1}}, {SLOT}->prepare({DISK}{STRING}Ljava/util/Map;Ljava/util/Map;)V

    return-void"""))
    signature = ".method recover()V"
    recover = method(source, "recover()V", lambda old: once(old, signature, ".method recoverLegacy()V") + "\n\n" + body(old, 2, f"""    const/4 v0, 0x0

    invoke-static {{p0, v0}}, {SLOT}->recover({DISK}Z)V

    return-void"""))
    disk.write_text(recover)

    store = directory / "SaveStore399s.smali"
    source = store.read_text()
    source = once(source, ".method private static raw()", ".method static raw()")
    original = f"    invoke-virtual {{v1}}, {DISK}->recover()V"
    source = method(source, "commit()V", lambda old: once(old, original, f"""    const/4 v2, 0x1

    invoke-static {{v1, v2}}, {SLOT}->recover({DISK}Z)V"""))
    def rows(old):
        anchor = f"    invoke-static {{v2}}, {STORE}->recoverAndRead({DISK}){STRING}"
        begin = old.index(anchor)
        end = old.index("    :try_end_", begin)
        return old[:begin] + f"""    invoke-static {{v2}}, {SLOT}->browse({DISK})[Ljava/lang/String;

    move-result-object v1
""" + old[end:]
    source = method(source, "rows()[Ljava/lang/String;", rows)
    call = f"    invoke-static {{v1, v0, v2}}, {P}DeleteDisk399s;->delete({FILE}{STRING}{STRING})Z"
    source = method(source, "delete(I)V", lambda old: once(old, call, f"    invoke-static {{v1, v0}}, {SLOT}->ensureAvailable({FILE}{STRING})V\n\n" + call))
    store.write_text(source)
