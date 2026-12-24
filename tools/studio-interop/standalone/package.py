#!/usr/bin/env python3
"""从已审核的 1.11 工作台生成可与原版并装的模组版 APK。"""

import argparse
import hashlib
from io import BytesIO
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile, ZipInfo

ORIGINAL_SHA = "8048ee429dd61980db5ffd7dff5369df0a0ad8713284e21c80278b83614e3016"
MANIFEST = Path(__file__).resolve().with_name("AndroidManifest.xml")
PACKAGE = "studio.scenario.krinterop"
ACTIVITY = "studio.scenario.files.Studio"


def executable(tools, name):
    return tools / (name + (".exe" if os.name == "nt" else ""))


def run(*command, env=None, capture=False):
    return subprocess.run(
        [str(part) for part in command], check=True, env=env,
        stdout=subprocess.PIPE if capture else None, encoding="utf-8", errors="replace",
    ).stdout


def directory_tools_env(tools):
    env = dict(os.environ)
    if os.name != "nt":
        libraries = tools / "lib64"
        if libraries.is_dir():
            existing = env.get("LD_LIBRARY_PATH")
            env["LD_LIBRARY_PATH"] = str(libraries) + (os.pathsep + existing if existing else "")
    return env


def signing_env_name(parser, name):
    if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", name) or not os.environ.get(name):
        parser.error(f"签名密码环境变量未设置或名称无效 {name}")
    return "env:" + name


def add_payload(linked, raw, dex, html):
    with ZipFile(linked) as source, ZipFile(raw, "w") as target:
        for item in source.infolist():
            target.writestr(item, source.read(item))
        for name, contents, compression in (
            ("classes.dex", dex, ZIP_STORED),
            ("assets/studio.html", html, ZIP_DEFLATED),
        ):
            info = ZipInfo(name)
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            target.writestr(info, contents, compress_type=compression)


def check_manifest(tools, apk, env):
    badging = run(executable(tools, "aapt2"), "dump", "badging", apk, env=env, capture=True)
    for text in (f"package: name='{PACKAGE}'", f"launchable-activity: name='{ACTIVITY}'",
                 "targetSdkVersion:'34'", "application: label='剧本制作台·模组版'"):
        if text not in badging:
            raise ValueError(f"APK 清单未通过检查 · {text}")
    if not re.search(r"^(?:minSdkVersion|sdkVersion):'24'$", badging, re.MULTILINE):
        raise ValueError("APK 清单最低 SDK 不是 24")
    if re.search(r"^uses-permission", badging, re.MULTILINE):
        raise ValueError("APK 清单出现额外权限")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--original-apk", type=Path, required=True, help="原版剧本制作台 1.11 APK")
    parser.add_argument("--html", type=Path, required=True, help="替换的 UTF-8 studio.html")
    parser.add_argument("--build-tools", type=Path, required=True, help="含 aapt2、zipalign 和 apksigner 的目录")
    parser.add_argument("--android-jar", type=Path, default=os.getenv("ANDROID_JAR"), help="含框架资源的 SDK android.jar")
    parser.add_argument("--java", default=str(Path(os.environ["JAVA_HOME"]) / "bin/java") if "JAVA_HOME" in os.environ else "java")
    parser.add_argument("--keystore", type=Path, required=True, help="调用方自己的密钥库")
    parser.add_argument("--alias", required=True, help="调用方密钥库中的别名")
    parser.add_argument("--ks-pass-env", default="STUDIO_KEYSTORE_PASSWORD", help="存储密钥库密码的环境变量名")
    parser.add_argument("--key-pass-env", default="STUDIO_KEY_PASSWORD", help="存储签名密钥密码的环境变量名")
    parser.add_argument("--output", type=Path, required=True, help="新签名 APK 的路径")
    args = parser.parse_args()
    if args.android_jar is None or not Path(args.android_jar).is_file():
        parser.error("需要 --android-jar 或 ANDROID_JAR")
    if args.output.exists():
        parser.error("输出文件已存在，请使用新路径")
    ks_pass = signing_env_name(parser, args.ks_pass_env)
    key_pass = signing_env_name(parser, args.key_pass_env)
    tools = args.build_tools.resolve()
    tool_env = directory_tools_env(tools)
    apk = args.original_apk.read_bytes()
    if hashlib.sha256(apk).hexdigest() != ORIGINAL_SHA:
        raise ValueError("原工作台 APK 的 SHA-256 与已审核的 1.11 版不同")
    with ZipFile(BytesIO(apk)) as original:
        dex = original.read("classes.dex")
    html = args.html.read_bytes()
    if not html.strip():
        raise ValueError("studio.html 为空")
    html.decode("utf-8")
    signer = tools / "lib/apksigner.jar"
    if not signer.is_file():
        raise ValueError("build-tools 缺少 lib/apksigner.jar")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".studio-package-", dir=args.output.parent) as directory:
        work = Path(directory)
        linked, raw, aligned, signed = (work / name for name in ("linked.apk", "raw.apk", "aligned.apk", "signed.apk"))
        run(executable(tools, "aapt2"), "link", "-I", args.android_jar, "--manifest", MANIFEST,
            "-o", linked, env=tool_env)
        add_payload(linked, raw, dex, html)
        run(executable(tools, "zipalign"), "-f", "4", raw, aligned, env=tool_env)
        base_signer = (args.java, "-jar", signer)
        run(*base_signer, "sign", "--ks", args.keystore.resolve(), "--ks-key-alias", args.alias,
            "--ks-pass", ks_pass, "--key-pass", key_pass, "--v1-signing-enabled", "false",
            "--v2-signing-enabled", "true", "--v3-signing-enabled", "false", "--v4-signing-enabled", "false",
            "--out", signed, aligned)
        signature = run(*base_signer, "verify", "--verbose", signed, capture=True)
        if "Verified using v2 scheme (APK Signature Scheme v2): true" not in signature:
            raise ValueError("APK 未通过 v2 签名校验")
        run(executable(tools, "zipalign"), "-c", "4", signed, env=tool_env)
        check_manifest(tools, signed, tool_env)
        with ZipFile(signed) as output:
            names = output.namelist()
            allowed = {"AndroidManifest.xml", "resources.arsc", "classes.dex", "assets/studio.html"}
            if (len(set(names)) != len(names) or set(names) != allowed or output.testzip() is not None
                    or output.read("classes.dex") != dex or output.read("assets/studio.html") != html):
                raise ValueError("APK 分片、字节或 ZIP CRC 校验失败")
        # Publish only the already verified complete file, with no overwrite.
        os.link(signed, args.output)
    print(hashlib.sha256(args.output.read_bytes()).hexdigest(), args.output)


if __name__ == "__main__":
    main()
