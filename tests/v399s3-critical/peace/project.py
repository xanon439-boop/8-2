import re
import sys
from pathlib import Path


PACKAGE = Path("age/of/civilizations2/jakowski/lukasz")
DESCRIPTOR = "Lage/of/civilizations2/jakowski/lukasz/"
fixture_tree, source_tree, candidate_tree = map(Path, sys.argv[1:4])
fixture = fixture_tree / PACKAGE
actual = source_tree / PACKAGE
helper = candidate_tree / PACKAGE
baseline = sys.argv[4] == "baseline"


def find_method(source, signature):
    pattern = re.compile(r"^\.method [^\n]*\b" + re.escape(signature) + r"\n.*?^\.end method", re.M | re.S)
    found = list(pattern.finditer(source))
    if len(found) != 1:
        raise ValueError(signature)
    return found[0]


def real(owner, signature):
    return find_method((actual / (owner + ".smali")).read_text(), signature)[0]


def replace(owner, signature, replacement):
    path = fixture / (owner + ".smali")
    source = path.read_text()
    found = find_method(source, signature)
    path.write_text(source[:found.start()] + replacement + source[found.end():])


def install(owner, signature):
    replace(owner, signature, real(owner, signature))


for operation in ("accept", "decline"):
    if not baseline:
        install("DiplomacyManager", operation + "PeaceTreaty(ILjava/lang/String;)V")

signature = "acceptPeaceTreaty(ILjava/lang/String;)V" if baseline else "acceptPeaceNative399(II)V"
native = real("DiplomacyManager", signature)
after_vote = list(re.finditer(
    rf"^    if-eqz v3, (:[a-zA-Z0-9_]+)\n\n(?:    invoke-static \{{\}}, "
    rf"{DESCRIPTOR}PeaceIdentity399;->nativeStarted\(\)V\n\n)?    move p0, v1$",
    native, re.M,
))
if len(after_vote) != 1:
    raise ValueError("Missing unique native branch immediately before settlement")
gate = after_vote[0]
label = gate[1]
prefix = native[:gate.start()] + f"    if-eqz v3, {label}\n"
if baseline:
    tail = f"""
    invoke-static {{p1}}, {DESCRIPTOR}Fixture;->commit(I)V

    {label}
    return-void
.end method"""
else:
    started = rf"(?m)^    invoke-static \{{\}}, {DESCRIPTOR}PeaceIdentity399;->nativeStarted\(\)V$"
    succeeded = rf"(?m)^    invoke-static \{{\}}, {DESCRIPTOR}PeaceIdentity399;->nativeSucceeded\(\)V$"
    handler = rf"(?m)^    move-exception p0\n\n    invoke-static \{{p0\}}, {DESCRIPTOR}PeaceIdentity399;->reportFailure\(Ljava/lang/Throwable;\)V\n\n    return-void$"
    starts = re.findall(started, native)
    ends = re.findall(succeeded, native)
    handlers = re.findall(handler, native)
    if len(starts) != 1 or len(ends) != 1 or len(handlers) != 6:
        raise ValueError("Missing native settlement start, completion or exceptional exit")
    if native.index("->postPeaceCleanup()V") > native.index("->nativeSucceeded()V"):
        raise ValueError("Native completion must follow cleanup")
    if "Ljava/util/List;->remove(I)Ljava/lang/Object;" in native[native.index("->postPeaceCleanup()V") - 1000:]:
        raise ValueError("Native must preserve proposal until its caller receives completion")
    tail = f"""
    invoke-static {{}}, {DESCRIPTOR}Fixture;->rejectNative()Z

    move-result v0

    if-nez v0, {label}

{starts[0]}

    :fixture_start
    invoke-static {{p1}}, {DESCRIPTOR}Fixture;->commit(I)V
    :fixture_end
    .catch Ljava/lang/IndexOutOfBoundsException; {{:fixture_start .. :fixture_end}} :fixture_failure

    invoke-static {{}}, {DESCRIPTOR}Fixture;->cleanup()V

{ends[0]}

    {label}
    return-void

    :fixture_failure
{handlers[0]}
.end method"""
replace("DiplomacyManager", signature, prefix + tail)

install("WarRepair195", "pendingTreaty(I)Z")
install("Message_PeaceTreaty", "onAccept(I)V")

if not baseline:
    install("WarDiplomacyRules", f"onPeaceTreatySent({DESCRIPTOR}PeaceTreaty_GameData;)V")
    install("Game", "removeWarData(I)V")
    install("DiplomacyManager", f"sendPeaceTreaty(ZI{DESCRIPTOR}PeaceTreaty_GameData;)V")

    view_signature = "onAction(I)V"
    view = real("Message_PeaceTreaty", view_signature)
    view_match = re.search(r"^    move-result v0$", view, re.M)
    if view_match is None or "PeaceIdentity399;->viewIndex" not in view[:view_match.end()]:
        raise ValueError("Missing native view validation")
    replace("Message_PeaceTreaty", view_signature, view[:view_match.end()] + f"""

    invoke-static {{v0}}, {DESCRIPTOR}Fixture;->view(I)V

    return-void
.end method""")

    send_signature = f"sendPeaceNative399(ZI{DESCRIPTOR}PeaceTreaty_GameData;)V"
    send_native = real("DiplomacyManager", send_signature)
    queue_start = f"    sget-object p0, {DESCRIPTOR}CFG;->game:{DESCRIPTOR}Game;"
    new_row = send_native.find(f"    new-instance v0, {DESCRIPTOR}PeaceTreaty_GameData_MessageData;")
    if new_row < 0:
        raise ValueError("Missing native peace queue insertion")
    before_queue = send_native.rfind(queue_start, 0, new_row)
    if before_queue < 0 or "PeaceIdentity399;->validToQueue" not in send_native[:before_queue]:
        raise ValueError("Missing native send validation")
    send_prefix = re.sub(r"^    :try_start_\w+\n", "", send_native[:before_queue], flags=re.M)
    replace("DiplomacyManager", send_signature, send_prefix + f"""    invoke-static {{p2}}, {DESCRIPTOR}Fixture;->queue({DESCRIPTOR}PeaceTreaty_GameData;)V

    return-void
.end method""")

helpers = sorted(helper.glob("PeaceIdentity399*.smali"))
if not helpers:
    raise ValueError("Missing PeaceIdentity399 and implementation classes in candidate")
for class_file in helpers:
    (fixture / class_file.name).write_bytes(class_file.read_bytes())
    print("age.of.civilizations2.jakowski.lukasz." + class_file.stem)
