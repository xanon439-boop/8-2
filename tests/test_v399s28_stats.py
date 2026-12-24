"""Replay the s26 stat fixtures on s27 and test the s28 organization and support rules."""
import argparse
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from test_v399s25_ai import fixture
from test_v399s26_stats import HERE, JAVA, JAVAC, PACKAGE


def candidate(root, source):
    # Keep each numeric profile intact except for its organization and hospital HP.
    caps = [
        ('"foot", template(0), 1000', '88', '60'),
        ('"horse", template(1), 1000', '284./3', '70'),
        ('"guns", template(2), 500', '46.16', '0'),
        ('"motor", template(3), 1200', '88', '60'),
        ('"armor", template(4), 500', '51.293333333', '10'),
        ('"mountain", template(5), 1000', '284./3', '70'),
        ('"marine", template(6), 1000', '284./3', '70'),
        ('"engineer", support(0), 1300', '224./3', '40'),
        ('"recon", support(1), 1500', '224./3', '40'),
        ('"artillery", support(2), 1300', '68', '30'),
        ('"hospital", support(3), 1500', '224./3, 4.5, 27', '40, 4.5, 29.5'),
        ('"logistics", support(4), 1500', '214./3', '35'),
        ('"AT", support(5), 1300', '68', '30'),
        ('"mixed", mix(), 4200', '220./3', '38'),
        ('"eight", template(0,0,0,0,0,0,0,0), 8000', '88', '60'),
        ('"armor + guns + AT", combined, 2100', '179./3', '17.5'),
    ]
    edits = [(f'design({key}, {old},', f'design({key}, {new},') for key, old, new in caps]
    edits.extend([
        ('assert cap > 40 : name;', 'near(name + " template cap", t.stabilityCap(), cap);'),
        ('"half staffing cap", d.cap(), 154./3', '"half staffing cap", d.cap(), 26.6'),
        ('"组织度", "88", "73.3", "−14.7"', '"组织度", "60", "38", "−22"'),
        ('d.stability = 39.999;', 'd.stability = Math.nextDown((40. / 88) * 38);'),
        ('d.stability = 40;', 'd.stability = (40. / 88) * 38;'),
        ("""// Native low-cap allowance is 85% of cap for an all-artillery formation.
        d = DivisionTactics.full(template(2));
        d.stability = 39.23;
        assert !AttackReadiness.stable(d, 40);
        d.stability = 39.24;
        assert AttackReadiness.stable(d, 40);""", """// An unusually high opening threshold still saturates at 85% of cap.
        d = DivisionTactics.full(template(4));
        d.stability = Math.nextDown(8.5);
        assert !AttackReadiness.stable(d, 90);
        d.stability = 8.5;
        assert AttackReadiness.stable(d, 90);
        d = DivisionTactics.full(template(2));
        assert !AttackReadiness.stable(d, 40);
        d.stability = 40;
        assert !AttackReadiness.stable(d, 40);"""),
        ('recover(template(2), 1.5);', '''recover(template(2), 0);
        recover(template(0, 2), 3);'''),
        ('s26 7 battalions', 's28 7 battalions'),
    ])
    return fixture(root, source, edits)


def run(version, jar, gdx):
    with TemporaryDirectory() as tmp:
        root = Path(tmp)
        host = fixture(root, HERE / "v399s24/manpower_host.java", [
            ("class CFG {", """class CFG {
    static int TEXT_HEIGHT = 16, PADDING = 4;
    static int frontTextWidth(String s) { return s.length() * TEXT_HEIGHT; }""")])
        source = HERE / "v399s26/StatsProbe.java"
        probes = [source] if version == "27" else [
            candidate(root, source), HERE / "v399s28/SupportProbe.java"]
        cp = os.pathsep.join(map(str, (jar, gdx)))
        subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                        "-d", root, host, *probes], check=True)
        for probe in probes:
            subprocess.run([JAVA, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8",
                            "-cp", tmp + os.pathsep + cp, PACKAGE + probe.stem, version],
                           check=True, timeout=90)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, required=True, type=Path)
    args = parser.parse_args()
    print("s27 baseline with original s26 fixtures", flush=True)
    run("27", args.baseline_jar, args.gdx)
    run("28", args.jar, args.gdx)
