"""Reproduce the opening-population and party migration of the complete KR scenario."""

import argparse
from collections import Counter
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import struct
import subprocess
import sys
import tempfile
from zipfile import ZipFile

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from install_kaissreich_owners import (
    GAME_PACKAGE, GOVERNMENT_VARIANTS, SCENARIO_CLASS, TAG, array_list, zip_members,
)
from jser import ClassDesc, Obj, Reader


ROOT = Path(__file__).resolve().parents[2]
AUTHOR = ROOT / "release/kaissreich-6596/kaissreich_6596_完整剧本.zip"
AUTHOR_MAIN_HASH = "6780776715467eb9b5230e80a5cb62c9de239142c4cfef5213616de1de495f3c"
PARTIES = ROOT / "assets/frontline/parties.json"
TOOLCHAIN = Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain"))
PACKAGE_PATH = Path(*GAME_PACKAGE.rstrip(".").split("."))
JAVA_SOURCE = Path(__file__).with_name("MigrateOpening.java")
POPULATION_FIELD = "population398e"
PARTY_FIELD = "partyOpening185"


class SchemaReader(Reader):
    """Retain object-field descriptors for the offline Java DTOs."""

    def classdesc(self):
        token = self.u1()
        if token == 0x70:
            return None
        if token == 0x71:
            return self.handles[self.i4() - 0x7e0000]
        if token != 0x72:
            raise ValueError(f"未知 Java 类描述符字节 {token:02x}")
        name = self.utf()
        uid = struct.unpack_from(">q", self.b, self.o)[0]
        self.o += 8
        desc = ClassDesc(name, uid, 0, [], None)
        self.newh(desc)
        desc.flags = self.u1()
        desc.types = {}
        for _ in range(self.u2()):
            kind, field = chr(self.u1()), self.utf()
            desc.fields.append((kind, field))
            desc.types[field] = self.content() if kind in "L[" else kind
        self.annotation()
        desc.sup = self.classdesc()
        return desc


def read_scenario(data):
    reader = SchemaReader(data)
    scenario = reader.read()
    if not isinstance(scenario, Obj) or scenario.cls != SCENARIO_CLASS or reader.o != len(data):
        raise ValueError("主档类型或长度无效")
    descriptors = {obj.name: obj for obj in reader.handles if isinstance(obj, ClassDesc)}
    return scenario, descriptors


def extract_populations(package):
    source = (package / "KrOpeningPopulation.smali").read_text(encoding="utf-8")
    method = source.split(".method static targetFor(Ljava/lang/String;)I\n", 1)[1].split(".end method", 1)[0]
    switches = re.findall(
        r'const-string v1, ("[^"]+")\n.*?const/(?:4|16) v2, (0x[0-9a-f]+)\n',
        method, re.S,
    )
    cases = re.findall(r"(:pswitch_[0-9a-f]+)\n    const(?:/16|/4)? p0, (0x[0-9a-f]+)\n", method)
    labels = re.search(r"\.packed-switch 0x0\n(.*?)\.end packed-switch", method, re.S)[1].split()
    values = {label: int(value, 0) for label, value in cases}
    result = {json.loads(tag): values[labels[int(index, 0)]] for tag, index in switches}
    if (len(result) != 108 or len(values) != 108 or len(labels) != 108
            or {int(index, 0) for _, index in switches} != set(range(108))
            or min(result.values()) <= 0):
        raise ValueError("原发布 DEX 的 108 项人口表不完整")
    return result


def opening_parties(path):
    contents = path.read_text(encoding="utf-8")
    # The distributed catalog starts with a single JavaScript line comment.
    config = json.loads(contents.split("\n", 1)[1] if contents.startswith("//") else contents)
    parties = {row["id"]: row.get("countries", []) for row in config["parties"]}
    countries = {tag: row["krOpening"] for tag, row in config["countries"].items() if "krOpening" in row}
    if len(countries) != 108:
        raise ValueError("原发布政党目录的 108 项开局数据不完整")
    return parties, countries


def expected_party(tag, previous, catalog, definitions):
    if not previous:
        return None
    tag = tag.lower()
    base = tag.partition("_")[0]
    opening = catalog.get(base)
    if opening is None:
        return None
    fields = previous.fields
    shares = fields.get("shares")
    party_ids = fields.get("parties")
    if (fields.get("incumbent") != opening["previousIncumbent"]
            or any(fields.get(name) is not None for name in ("nominees", "localRules", "banned", "government", "history"))
            or fields.get("electionsPaused") or fields.get("nextElection")
            or shares is None or party_ids is None
            or len(shares) != len(party_ids) or len(party_ids) != len(opening["previous"])
            or dict(zip(party_ids, shares)) != opening["previous"]):
        return None
    values = opening["shares"]
    incumbent = opening["incumbent"]
    if (not 0 < len(values) <= 128 or incumbent not in values
            or any(type(value) is not int or not 0 <= value <= 1000 for value in values.values())
            or sum(values.values()) != 1000
            or any(party not in definitions or (
                definitions[party] and tag not in definitions[party] and base not in definitions[party]
            ) for party in values)):
        raise ValueError(f"政党目录中的 {tag} 开局配置无效")
    return incumbent, values


def migration_plan(scenario, descriptors, populations, definitions, catalog):
    tags = array_list(scenario, "lCivsTags", "剧本主档")
    setup = array_list(scenario, "initialCountrySetup", "剧本主档")
    if len(tags) != len(setup):
        raise ValueError("国家标签与开局槽位数量不符")
    variant_targets = {
        local: populations[donor]
        for variants in GOVERNMENT_VARIANTS
        for local in variants
        for donor in variants - {local}
        if donor in populations
    }
    edits = []
    party_desc = descriptors[GAME_PACKAGE + "PartyPolitics$State"]
    java_zeros = {"Z": False, "F": 0.0, "D": 0.0}
    for slot, (tag, row) in enumerate(zip(tags, setup)):
        if row is None:
            raise ValueError(f"发行剧本国家缺少开局槽位：{tag}")
        fields = row.fields
        target = populations.get(tag, variant_targets.get(tag, 0))
        fields.setdefault(POPULATION_FIELD, 0)
        if fields[POPULATION_FIELD] <= 0 and target > 0:
            edits.append([slot, tag, "population", target])
            fields[POPULATION_FIELD] = target
        party = expected_party(tag, fields.get(PARTY_FIELD), catalog, definitions)
        if party is not None:
            incumbent, shares = party
            values = [value for pair in shares.items() for value in pair]
            edits.append([slot, tag, "party", incumbent, *values])
            state = Obj(party_desc.name)
            state.fields.update(
                (name, None if kind in "L[" else java_zeros.get(kind, 0))
                for kind, name in party_desc.fields
            )
            state.fields.update(incumbent=incumbent, parties=list(shares), shares=list(shares.values()))
            fields[PARTY_FIELD] = state
    return edits


def java_type(signature):
    if signature[0] == "[":
        return java_type(signature[1:]) + "[]"
    if signature[0] == "L":
        return signature[1:-1].replace("/", ".")
    return dict(Z="boolean", B="byte", C="char", D="double", F="float",
                I="int", J="long", S="short")[signature]


def declare_dtos(work, descriptors):
    # Reuse the exact names, SUIDs and field types in the author stream. Java preserves
    # object references and collection encoding when reading and rewriting the graph.
    classes = {
        name: desc for name, desc in descriptors.items() if name.startswith(GAME_PACKAGE)
    }
    referenced = {
        java_type(signature).removesuffix("[]")
        for desc in classes.values() for signature in desc.types.values()
    }
    generated = []
    for name in sorted(classes.keys() | {name for name in referenced if name.startswith(GAME_PACKAGE)}):
        if not re.fullmatch(re.escape(GAME_PACKAGE) + r"[a-zA-Z_$][a-zA-Z0-9_$]*", name):
            raise ValueError(f"无效的剧本数据类 {name!r}")
        short = name.removeprefix(GAME_PACKAGE)
        desc = classes.get(name)
        if desc is None:
            body = f"class {short} {{}}\n"
        else:
            if desc.flags != 2 or desc.sup and desc.sup.name not in classes:
                raise ValueError(f"无法迁移自定义序列化类 {name}")
            superclass = f" extends {desc.sup.name}" if desc.sup else ""
            body = f"class {short}{superclass} implements java.io.Serializable {{\n"
            body += f"    private static final long serialVersionUID = {desc.suid}L;\n"
            fields = dict(desc.types)
            if short == "ScenarioSetup$Data":
                fields[POPULATION_FIELD] = "I"
            for field, signature in fields.items():
                type_name = java_type(signature)
                if not re.fullmatch(r"[a-zA-Z_$][a-zA-Z0-9_.$]*(?:\[\])*", type_name) or not re.fullmatch(
                    r"[a-zA-Z_$][a-zA-Z0-9_$]*", field
                ):
                    raise ValueError(f"无效的剧本字段 {name}.{field} {type_name}")
                body += f"    {type_name} {field};\n"
            body += "}\n"
        path = work / (short + ".java")
        path.write_text(f"package {GAME_PACKAGE[:-1]};\n\n" + body, encoding="utf-8")
        generated.append(path)
    return generated


def content_tree(value):
    if isinstance(value, Obj):
        # JVM and Android may use different collection capacity and handle ordering.
        if "_map" in value.fields:
            entries = tuple((content_tree(key), content_tree(row)) for key, row in value.fields["_map"])
            return value.cls, frozenset(entries) if value.cls == "java.util.HashMap" else entries
        if "_list" in value.fields:
            rows = content_tree(value.fields["_list"])
            return value.cls, frozenset(rows) if value.cls == "java.util.HashSet" else rows
        return value.cls, content_tree(value.fields)
    if isinstance(value, dict):
        return tuple((key, content_tree(row)) for key, row in sorted(value.items()))
    if isinstance(value, list):
        return tuple(content_tree(row) for row in value)
    return value


def convert_main(data, populations, definitions, catalog, jdk):
    scenario, descriptors = read_scenario(data)
    edits = migration_plan(scenario, descriptors, populations, definitions, catalog)
    counts = Counter(row[2] for row in edits)
    if hashlib.sha256(data).hexdigest() == AUTHOR_MAIN_HASH and counts != {"population": 108, "party": 108}:
        raise ValueError(f"发行剧本没有完整迁移 108 项人口和 108 项政党：{counts}")
    if not edits:
        return data, counts
    with tempfile.TemporaryDirectory(prefix="kr-opening-migration-") as temp:
        work = Path(temp)
        source, plan, dest = (work / name for name in ("scenario", "plan.tsv", "result"))
        source.write_bytes(data)
        plan.write_text("".join("\t".join(map(str, row)) + "\n" for row in edits), encoding="utf-8")
        dto = declare_dtos(work, descriptors)
        classes = work / "classes"
        subprocess.run([jdk / "bin/javac", "-encoding", "UTF-8", "-d", classes, *dto, JAVA_SOURCE], check=True)
        subprocess.run([jdk / "bin/java", "-cp", classes, GAME_PACKAGE + "MigrateOpening", source, plan, dest], check=True)
        rewritten = dest.read_bytes()
    actual, _ = read_scenario(rewritten)
    if content_tree(actual) != content_tree(scenario):
        raise ValueError("迁移后的剧本字段与计划不一致")
    return rewritten, counts


def overlay(package, output, author=AUTHOR, parties=PARTIES, jdk=TOOLCHAIN / "temurin-21.0.11+10"):
    package = Path(package)
    populations = extract_populations(package)
    definitions, catalog = opening_parties(parties)
    with ZipFile(author) as archive:
        members = zip_members(archive)
        original = archive.read(members[PurePosixPath(TAG)])
        rewritten, counts = convert_main(original, populations, definitions, catalog, jdk)
        for name, member in members.items():
            target = output / TAG / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(rewritten if name == PurePosixPath(TAG) else archive.read(member))
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path, required=True, help="未修改的发布 DEX 的 smali 包目录")
    parser.add_argument("--output", type=Path, required=True, help="剧本覆盖层输出目录")
    parser.add_argument("--author", type=Path, default=AUTHOR)
    parser.add_argument("--parties", type=Path, default=PARTIES)
    parser.add_argument("--jdk", type=Path, default=TOOLCHAIN / "temurin-21.0.11+10")
    args = parser.parse_args()
    counts = overlay(args.smali, args.output, args.author, args.parties, args.jdk)
    print(f"开局人口 {counts['population']} 项，政党 {counts['party']} 项")


if __name__ == "__main__":
    main()
