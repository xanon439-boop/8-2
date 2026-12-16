"""A width-18 infantry division survives the new zero-organization artillery rule."""
import argparse
from pathlib import Path
import shutil
import tempfile
import unittest

import test_v399s27_bubble as windows
from test_v399s27_campaign import replace_once


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    windows.ARGS = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        src = windows.SRC
        windows.SRC = Path(tmp)
        try:
            shutil.copyfile(src / "bubble_host.java", windows.SRC / "bubble_host.java")
            old = (src / "BubbleProbe.java").read_text(encoding="utf-8")
            # Six gun battalions have no organization. Nine infantry
            # battalions keep the width and both original rosters.
            new = replace_once(old, 'standard("Inf", 0, 6)', 'standard("Inf", 9, 0)')
            # The shared runner calls its two VMs 26 and 27. Our two exports
            # are 27 and 28, both of which use the same native window.
            new = replace_once(new, 'patched = args[0].equals("27");',
                               'args[0] = args[0].equals("26") ? "27" : "28"; patched = true;')
            if new.count("d.men = 6000;") != 2:
                raise AssertionError("The two width-18 rosters have changed")
            new = new.replace("d.men = 6000;", "d.men = d.template.manpower();")
            (windows.SRC / "BubbleProbe.java").write_text(new, encoding="utf-8")
            suite = unittest.defaultTestLoader.loadTestsFromTestCase(windows.Bubble)
            if not unittest.TextTestRunner().run(suite).wasSuccessful():
                raise SystemExit(1)
        finally:
            windows.SRC = src


if __name__ == "__main__":
    main()
