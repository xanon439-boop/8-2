"""Run the v399s19 and v399s20 DEX probes with JDK 17 on PATH."""

import argparse
import hashlib
import os
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "tests/v399s20"
PACKAGE = "age.of.civilizations2.jakowski.lukasz."
GROUPS = {
    "player_host": ("PlayerOrderProbe", "BattleCampaignProbe", "AiCampaignProbe"),
    "ai_host": ("AiOrderProbe",),
}
MAVEN = "https://repo.maven.apache.org/maven2"
# Pin the local cache as well as new downloads.
SHA256 = {
    "dex-reader": "c419dfe50c06360b610e69699b452c6feeb40a20e66f6033f24bb42e4147b287",
    "d2j-base-cmd": "603c5c5cca1e0145f833823afd8511a1cde013013a7126e3531802d422bf4e8c",
    "dex-ir": "c85a1f826fc61a308e4da4492d6d5b791ba7c27a840b93a193cd2a6e15e6af5c",
    "dex-translator": "08be804ec4bf07d36593d8f56b79a3f3308888ea6545d727772399de16eb4b72",
    "d2j-external": "394814c8def817c0972df7bb811257c9f0de7a9ab04c597e9086f912d0e6e9b2",
    "dex-reader-api": "a2a38c66f767d5acbac5518b37b798b7570bd1947dce09cc2f9cbe44d3a6c8e4",
    "asm": "876eab6a83daecad5ca67eb9fcabb063c97b5aeb8cf1fca7a989ecde17522051",
    "asm-tree": "14b7880cb7c85eed101e2710432fc3ffb83275532a6a894dc4c4095d49ad59f1",
    "asm-util": "8ba0460ecb28fd0e2980e5f3ef3433a513a457bc077f81a53bdc75b587a08d15",
    "asm-commons": "3301a1c1cb4c59fcc5292648dac1d7c5aed4c0f067dfbe88873b8cdfe77404f4",
    "asm-analysis": "e640732fbcd3c6271925a504f125e38384688f4dfbbf92c8622dfcee0d09edb9",
    "gdx": "8d3209e948211fde9cdacc2b01faced323e548aa52ef78e5c760845a88746970",
}


def dependency(directory, name, download):
    jar = directory / (name + ".jar")
    if jar.is_symlink():
        raise ValueError(f"Expected regular file at {jar}")
    missing = not jar.exists()
    if missing:
        if not download:
            raise FileNotFoundError(f"Missing {jar}. Use --download to populate the cache.")
        if name == "gdx":
            group, version = "com/badlogicgames/gdx", "1.12.1"
        elif name.startswith("asm"):
            group, version = "org/ow2/asm", "9.8"
        else:
            group, version = "de/femtopedia/dex2jar", "2.4.28"
        url = f"{MAVEN}/{group}/{name}/{version}/{name}-{version}.jar"
        with urlopen(url, timeout=60) as response:
            data = response.read()
    else:
        data = jar.read_bytes()
    if hashlib.sha256(data).hexdigest() != SHA256[name]:
        raise ValueError(f"SHA-256 mismatch for {jar}")
    if missing:
        directory.mkdir(parents=True, exist_ok=True)
        with jar.open("xb") as stream:
            stream.write(data)
    return str(jar)


def simulate(work, jars, versions):
    compiler = ["javac", "--release", "8", "-encoding", "UTF-8"]
    tools = os.pathsep.join(path for name, path in jars.items() if name != "gdx")
    subprocess.run([*compiler, "-cp", tools, "-d", work, SRC / "Convert.java"], check=True)
    for version, dex in versions:
        print(f"Translating {dex}", flush=True)
        whole = work / f"whole{version}.jar"
        subprocess.run(["java", "-Xmx2G", "-cp", str(work) + os.pathsep + tools,
                        "Convert", dex, whole], check=True)
        libs = os.pathsep.join((str(whole), jars["gdx"]))
        for host, probes in GROUPS.items():
            classes = work / (host + version)
            classes.mkdir()
            sources = [SRC / (name + ".java") for name in (host, *probes)]
            subprocess.run([*compiler, "-cp", libs, "-d", classes, *sources], check=True)
            for probe in probes:
                suffix = "csv" if probe.endswith("CampaignProbe") else "txt"
                result = work / f"{probe}{version}.{suffix}"
                print(f"Running {probe} v399s{version}", flush=True)
                with result.open("wb") as stream:
                    subprocess.run(["java", "-Xverify:all", "-ea", "-cp",
                                    str(classes) + os.pathsep + libs, PACKAGE + probe,
                                    version], stdout=stream, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--deps", type=Path, required=True, help="Directory of pinned JARs")
    parser.add_argument("--output", type=Path, required=True, help="Results outside the repository")
    parser.add_argument("--dex", type=Path, default=ROOT / "release/v399s20/classes.dex")
    parser.add_argument("--download", action="store_true", help="Fetch missing JARs from Maven Central")
    args = parser.parse_args()
    output, deps = args.output.resolve(), args.deps.resolve()
    for directory in (output, deps):
        if directory == ROOT or ROOT in directory.parents or os.pathsep in str(directory):
            parser.error(f"Use an external directory without '{os.pathsep}' in its path: {directory}")
    versions = (("19", ROOT / "release/v399s19/classes.dex"), ("20", args.dex.resolve()))
    for _, dex in versions:
        if not dex.is_file():
            parser.error(f"Missing DEX: {dex}")
    jars = {name: dependency(deps, name, args.download) for name in SHA256}
    output.mkdir(parents=True, exist_ok=True)
    # Publish only after all eight probes have succeeded.
    with TemporaryDirectory(dir=output) as temp:
        work = Path(temp)
        simulate(work, jars, versions)
        for result in work.iterdir():
            if result.suffix in (".jar", ".txt", ".csv"):
                result.replace(output / result.name)


if __name__ == "__main__":
    main()
