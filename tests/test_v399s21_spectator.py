"""Check native menu preservation and replay on s19 inputs or s21 build output."""
import argparse
from hashlib import sha256
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import v399s21_spectator as hooks

BASELINE = SMALI = None


def read_sources(root):
    if (root / hooks.PKG).is_dir():
        root = root / hooks.PKG
    return {k: (root / (k + ".smali")).read_text(encoding="utf-8") for k in hooks.ORIGINAL}


class SpectatorPatch(unittest.TestCase):
    def test_message_edits(self):
        messages = [edit for edit in hooks.edits() if edit[0] == hooks.MESSAGES]
        self.assertEqual(len(messages), 6)
        self.assertEqual([(*edit[:-1], edit[-1].replace(hooks.HOOK, hooks.previous.HOOK))
                          for edit in messages],
                         [e for e in hooks.previous.edits() if e[0] == hooks.MESSAGES])
        self.assertEqual(sum(e[-1].count(hooks.HOOK + "hasMessageBox()Z") for e in messages), 1)

    def test_patch(self):
        if SMALI is None and BASELINE is None:
            self.skipTest("Supply --smali or --baseline")
        patched = read_sources(SMALI) if SMALI else hooks.transform(read_sources(BASELINE))
        self.assertEqual(hooks.transform(patched), patched)
        original = patched.copy()
        for owner, signature, registers, anchor, code in hooks.edits():
            head = f".method {signature}\n    .registers {registers}\n\n"
            body = original[owner].split(head, 1)[1].split(".end method", 1)[0]
            self.assertEqual(body.count(anchor + code), 1)
            original[owner] = original[owner].replace(anchor + code, anchor, 1)
        for owner, source in original.items():
            self.assertEqual(sha256(source.encode()).hexdigest(), hooks.ORIGINAL[owner])
            self.assertNotIn(hooks.previous.HOOK, patched[owner])
        if BASELINE:
            self.assertEqual(original, read_sources(BASELINE))
        self.assertEqual(hooks.transform(original), patched)

        self.assertIn("    if-gtz v12, :cond_43\n\n"
                      f"    sget-boolean v6, {hooks.MODE}\n\n    if-eqz v6, :s21_empty\n\n"
                      f"    sget v6, {hooks.P}Decide358;->panelH:I\n\n"
                      f"    invoke-static {{v2, v3, v11, v4, v6}}, {hooks.HOOK}fill(Ljava/util/List;IIII)Z\n\n"
                      "    move-result v6\n\n    if-eqz v6, :s21_empty\n\n"
                      "    return-object v2\n\n    :s21_empty\n    .line 48", patched["Decide358"])
        release = patched["MenuManager"].split(" actionUp(II)Z\n")[1].split(".end method")[0]
        self.assertEqual(patched["MenuManager"].count(hooks.HOOK), 1)
        self.assertLess(release.index("->scrollTheMenu()V"), release.index(hooks.HOOK))
        self.assertTrue(release.endswith(
            "    :catch_4d6\n    :cond_4d6\n"
            f"    sget-boolean v0, {hooks.MODE}\n\n    if-eqz v0, :s21_capture\n\n"
            f"    invoke-static {{p0}}, {hooks.HOOK}ownsRelease({hooks.P}MenuManager;)Z\n\n"
            "    move-result v0\n\n    :s21_capture\n"
            f"    invoke-static {{v0, p0}}, {hooks.P}HudInput399s;->captureResult(Z{hooks.P}MenuManager;)Z\n\n"
            "    move-result v0\n\n    return v0\n"))
        flag = patched["Menu_InGame"].split(" clickFlagAction()V\n")[1].split(".end method")[0]
        self.assertIn("    if-nez v0, :cond_56\n\n"
                      f"    sget-boolean v0, {hooks.MODE}\n\n    if-nez v0, :s21_rts\n\n", flag)
        self.assertIn("->updateSpendingsOfCiv(IJ)V\n\n    :s21_rts\n"
                      f"    invoke-static {{}}, {hooks.P}RTS;->isEnabled()Z", flag)
        self.assertNotIn(hooks.HOOK, flag)

        for owner, menu, reg, before, after in (
            ("NoMoney291", "p0", "v0", "    :cond_3\n",
             f"    invoke-virtual {{p0}}, {hooks.P}SliderMenu;->getMenuElementsSize()I"),
            ("Panel307", "v0", "v2", f"    invoke-static {{}}, {hooks.P}PopExport320;->maybe()V\n\n"
             "    if-eqz v0, :cond_200\n\n", "    .line 30\n    :try_start_9\n"),
        ):
            self.assertEqual(patched[owner].count(hooks.HOOK), 1)
            self.assertIn(before + f"    sget-boolean {reg}, {hooks.MODE}\n\n"
                          f"    if-eqz {reg}, :s21_native\n\n"
                          f"    invoke-static {{{menu}}}, {hooks.HOOK}isList({hooks.P}SliderMenu;)Z\n\n"
                          f"    move-result {reg}\n\n    if-eqz {reg}, :s21_native\n\n"
                          "    return-void\n\n    :s21_native\n" + after, patched[owner])

        for newline in ("\n", "\r\n"):
            with tempfile.TemporaryDirectory() as tmp:
                root = Path(tmp)
                paths = {k: root / (k + ".smali") for k in original}

                def write(sources):
                    for name, path in paths.items():
                        path.write_bytes(sources[name].replace("\n", newline).encode())

                def snapshot():
                    return {k: path.read_bytes() for k, path in paths.items()}

                write(original)
                hooks.patch_all(root)
                self.assertEqual(read_sources(root), patched)
                expected = {k: v.replace("\n", newline).encode() for k, v in patched.items()}
                self.assertEqual(snapshot(), expected)
                hooks.patch_all(root)
                self.assertEqual(snapshot(), expected)
                for owner in original:
                    for broken in (dict(original, **{owner: patched[owner]}),
                                   dict(original, **{owner: original[owner] + "# drift\n"}),
                                   dict(patched, **{owner: patched[owner].replace(hooks.MODE, "bad", 1)})):
                        write(broken)
                        before = snapshot()
                        with self.assertRaises(ValueError):
                            hooks.patch_all(root)
                        self.assertEqual(snapshot(), before)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--baseline", type=Path)
    args, rest = parser.parse_known_args()
    BASELINE, SMALI = args.baseline, args.smali
    unittest.main(argv=[sys.argv[0], *rest])
