#!/usr/bin/env python3
"""Export verified Earth resource migration geometry and the 6596 owner file."""

import argparse
from pathlib import Path
import sys
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from build399s3_resources import EXPANDED, EXPANDED_HASH, LEGACY, LEGACY_HASH, author_rows
from install_kaissreich_owners import OWNER_FILE, owner_source, zip_members

LEGACY_KEY = "Earth:4397:shape-334f2fdc239896c8"
EXPANDED_KEY = "Earth:6596:shape-afe27708bf02fd6"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--migration-output", type=Path, required=True)
    parser.add_argument("--owners-overlay", type=Path, help="新建的剧本覆盖文件目录，例如 /tmp/kr-authority-map-overlay/kaissreich")
    args = parser.parse_args()
    old, old_values = author_rows(LEGACY.read_bytes(), LEGACY_HASH, LEGACY_KEY)
    with ZipFile(EXPANDED) as archive:
        new, new_values = author_rows(archive.read("kaissreich/kaissreich"), EXPANDED_HASH, EXPANDED_KEY)
        _, _, owners = owner_source(archive, zip_members(archive))
    if old_values != new_values:
        raise ValueError("作者两份资源表的地块归属未完全对应")
    changed = [province for province in sorted(old) if old[province] != new[province]]
    if len(changed) != 196:
        raise ValueError("作者两份资源表的地块形状差异与已核实数量不符")
    args.migration_output.parent.mkdir(parents=True, exist_ok=True)
    rows = [f"{LEGACY_KEY}\t{EXPANDED_KEY}"]
    rows.extend(f"{province}\t{old[province]}\t{new[province]}" for province in changed)
    args.migration_output.write_text("\n".join(rows) + "\n", encoding="utf-8")
    if args.owners_overlay:
        args.owners_overlay.mkdir(parents=True, exist_ok=True)
        path = args.owners_overlay / OWNER_FILE
        if not path.exists():
            with path.open("xb") as output:
                output.write(owners)
        elif path.read_bytes() != owners:
            raise ValueError(f"已存在不同内容的覆盖文件 {path}")


if __name__ == "__main__":
    main()
