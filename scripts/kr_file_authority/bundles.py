"""按 libGDX/Java properties 的转义和续行规则核对 APK 自带三套 Bundle。"""
import re
from zipfile import ZipFile


def unescape(text):
    out = []
    pos = 0
    while pos < len(text):
        c = text[pos]
        pos += 1
        if c != "\\":
            out.append(c)
            continue
        if pos == len(text):
            break
        c = text[pos]
        pos += 1
        if c == "u":
            digits = text[pos:pos + 4]
            if not re.fullmatch("[0-9a-fA-F]{4}", digits):
                raise ValueError("无效的 Unicode 转义 " + digits)
            out.append(chr(int(digits, 16)))
            pos += 4
        else:
            out.append({"t": "\t", "n": "\n", "r": "\r", "f": "\f"}.get(c, c))
    return "".join(out)


def properties(raw, report_duplicate=None):
    text = raw.decode("utf-8")
    if text.startswith("\ufeff"):
        raise ValueError("UTF-8 带 BOM")
    result = {}
    locations = {}
    pending = ""
    continued = False
    start = 0
    for number, line in enumerate(re.split(r"\r\n|\n|\r", text) + [""], 1):
        line = line.lstrip(" \t\f")
        if not continued:
            if not line or line[0] in "#!":
                continue
            start = number
        pending += line
        slashes = len(pending) - len(pending.rstrip("\\"))
        continued = bool(slashes % 2)
        if continued:
            pending = pending[:-1]
            continue
        match = re.match(r"((?:\\.|[^ \t\f:=\\])*)(?:[ \t\f]*[=:][ \t\f]*|[ \t\f]+)?(.*)$", pending)
        if not match:
            raise ValueError("键值分隔或续行无效")
        key, value = map(unescape, match.groups())
        if key in result:
            if report_duplicate is None:
                raise ValueError(f"重复本地化键 {key}（第 {locations[key]}、{start} 行）")
            report_duplicate(key, locations[key], start)
        result[key] = value
        locations[key] = start
        pending = ""
    return result


def placeholders(value):
    return set(re.findall(r"\{(\d+)(?:,[^{}]+)?\}", value))


def check_apk(path, report):
    with ZipFile(path) as apk:
        for directory in ("", "civilizations/", "loading/"):
            base = "assets/game/languages/" + directory + "Bundle"
            catalog = {}
            base_present = False
            for name in sorted(apk.namelist()):
                match = re.fullmatch(re.escape(base) + r"(?:_(\w+))?\.properties", name)
                if match:
                    locale = match[1] or ""
                    base_present |= locale == ""

                    def duplicate(key, earlier, later):
                        report.check(False, name,
                                     f"重复本地化键 {key}（第 {earlier}、{later} 行，后项覆盖前项）", "Warning/P2")

                    try:
                        catalog[locale] = properties(apk.read(name), duplicate)
                    except (ValueError, UnicodeError) as e:
                        report.check(False, name, str(e))
            if not base_present:
                report.check(False, base + ".properties", "缺少基础语言包")
            if "" not in catalog:
                continue
            for locale, content in sorted(catalog.items()):
                if not locale:
                    continue
                fallback = catalog[""].copy()
                for suffix in range(1, len(locale.split("_"))):
                    fallback.update(catalog.get("_".join(locale.split("_")[:suffix]), {}))
                for key, value in content.items():
                    if key in fallback:
                        report.check(placeholders(value) == placeholders(fallback[key]), base + "_" + locale + "/" + key,
                                     "格式参数与回退文本不一致", "Warning/P2")
                missing = fallback.keys() - content.keys()
                if missing:
                    report.check(False, base + "_" + locale, "%d 个键由父语言或基础语言提供" % len(missing),
                                 "Warning/P2")
            report.counts["bundles_" + (directory.strip("/") or "ui")] = len(catalog)
        paths = [name for name in apk.namelist() if name.startswith("assets/game/civilizations/")]
        report.counts["civilization_files"] = sum(not x.endswith("/") for x in paths)
        if not paths:
            report.unverified.append("APK 内无 assets/game/civilizations/ 清单")
        report.unverified.append("中文字体实际渲染与安卓真机触控")
