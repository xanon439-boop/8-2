#!/usr/bin/env python3
"""v515: counter glide, combat effects and sound hooks."""
import argparse
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory

import build_v502
import build_v514

version = "v515"
base = build_v514.base
BATCH = build_v514.BATCH
PROVINCE = base.P + "Province;"


def sources(root):
    folder = Path(__file__).resolve().parents[1] / "src/v506-hoi4world"
    return [*build_v514.sources(root), folder / "Hoi4CombatFx515.java",
            folder / "Hoi4Sound515.java"]


def splice(body, newline, before, old, after, hook):
    # Match nonblank lines only, preserving surrounding whitespace and line endings.
    indices = [i for i, line in enumerate(body) if line.strip()]
    lines = [body[i].strip() for i in indices]
    expected = before + (hook if hook[0] in lines else old) + after
    matches = [i for i in range(len(lines)) if lines[i:i + len(expected)] == expected]
    if len(matches) != 1 or lines.count(hook[0]) > 1:
        raise ValueError("Missing, ambiguous or misplaced hook: " + hook[0])
    if hook[0] not in lines:
        pos = matches[0] + len(before)
        start = indices[pos]
        end = indices[pos + len(old) - 1] + 1 if old else start
        body[start:end] = ["    " + line + newline for line in hook]
    return body


def counter_body(body, newline):
    for axis, dest in (("x", "v11"), ("y", "v1")):
        call = ("invoke-static/range {p0 .. p0}, " + base.P +
                "Hoi4HourlyMarch506;->counterGlideD" + axis + "(" + PROVINCE + ")F")
        splice(body, newline, ["int-to-float v1, v1"], ["nop"],
               ["mul-float v1, v1, p2", "float-to-int " + dest + ", v1"],
               [call, "move-result v2", "add-float/2addr v1, v2"])
    return body


def combat_body(body, newline):
    # p3:p4 has the upper bound applied. The Java callback clamps both bounds.
    call = "invoke-static/range {p0 .. p4}, " + base.P + "Hoi4CombatFx515;->onCombatRecorded(IIID)V"
    return splice(body, newline, [], [], ["return-void"], [call])


TERRAIN = "invoke-static {p0}, " + base.P + "Hoi4TerrainProps506;->draw(" + BATCH + ")V"
EFFECTS = TERRAIN.replace("Hoi4TerrainProps506", "Hoi4CombatFx515")


def render_body(body, newline):
    return splice(body, newline, [TERRAIN], [], [], [EFFECTS])


def prepare_render(body, newline):
    # v506 requires terrain and march calls to be adjacent on every pass.
    if any(line.strip() == EFFECTS for line in body):
        render_body(body, newline)  # Validate placement before removing our hook.
        body = [line for line in body if line.strip() != EFFECTS]
    return body


def sound_body(body, newline):
    call = ("invoke-static {p0, p1, p2}, " + base.P + "Hoi4Sound515;->tryPlay(" +
            base.P + "SoundsManager;IF)Z")
    label = ":cond_s515_sound"
    if sum(line.strip() == label for line in body) != int(any(line.strip() == call for line in body)):
        raise ValueError("Conflicting sound fallback label")
    return splice(body, newline, [".registers 5"], [], [":try_start_0"],
                  [call, "move-result v0", "if-eqz v0, " + label, "return-void", label])


def resume_body(body, newline):
    hooks = ["invoke-static {}, " + base.P + name + ";->invalidateGl()V"
             for name in ("Hoi4CombatFx515", "Hoi4HourlyMarch506")]
    lines = [line.strip() for line in body]
    if lines.count(hooks[0]) != lines.count(hooks[1]):
        raise ValueError("Incomplete GL invalidation hooks")
    return splice(body, newline, [], [], ["return-void"], hooks)


def overlay(work_dir):
    folder = Path(work_dir) / base.PKG
    patch = build_v514.patch_method
    render = folder / "Game_Render.smali"
    header = ".method protected static draw(" + BATCH + ")V"
    patch(render, header, prepare_render)
    build_v514.overlay(work_dir)
    patch(folder / "AoCGame.smali", ".method public resume()V", resume_body)
    patch(folder / "DivisionCounters.smali",
          ".method static draw(" + PROVINCE + BATCH + "F)Z", counter_body)
    patch(folder / "DivisionMap.smali", ".method static recordCombat(IIID)V", combat_body)
    patch(render, header, render_body)
    patch(folder / "SoundsManager.smali", ".method protected final playSound(IF)V", sound_body)
    build_v502.verify_smali_integrity(work_dir)


def main():
    # Mirror the shared builder's output option without consuming its arguments.
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--output", type=Path,
                        default=Path(__file__).resolve().parents[1] / "release" / version / "classes.dex")
    args, _ = parser.parse_known_args()
    dex = args.output.resolve()
    sums = dex.with_name("SHA256SUMS.txt")
    if dex == sums:
        parser.error("DEX output conflicts with SHA256SUMS.txt")
    with TemporaryDirectory(prefix=version + "-") as d:
        base.prev.old.prev.prev.old.s34.build(
            version, list(sources(Path(d))), overlay, __doc__, base.prev.old.prev.api,
        )
    digest = hashlib.sha256(dex.read_bytes()).hexdigest()
    sums.write_bytes(f"{digest}  {dex.name}\n".encode("utf-8"))


if __name__ == "__main__":
    main()
