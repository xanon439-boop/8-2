import os
import re
import shutil
import tempfile
from pathlib import Path

PACKAGE = Path("age/of/civilizations2/jakowski/lukasz")
FONT = re.compile(r'(const-string v0, ")(\\u4eba\\u529b\\u5de5\\u5382[^"]*)(")')


def once(text, old, new, label):
    n = text.count(old)
    if n != 1:
        raise ValueError(f"{label} 匹配 {n} 处，预期 1 处")
    return text.replace(old, new)


def glyphs(text, wanted):
    matches = list(FONT.finditer(text))
    if len(matches) != 1:
        raise ValueError("无法唯一定位字库")
    m = matches[0]
    have = set(re.sub(r"\\u([0-9a-fA-F]{4})", lambda x: chr(int(x[1], 16)), m[2]))
    extra = sorted(set(wanted) - have - {"\ufffd"})
    escaped = "".join("\\u%04x" % ord(c) for c in extra)
    return text[:m.end(2)] + escaped + text[m.end(2):], len(extra)


class PatchFiles:
    """先完整校验，然后切换文件；中途失败时恢复已经切换的文件。"""
    def __init__(self, package):
        self.package = package
        self.before = {}
        self.after = {}

    def read(self, name):
        if name in self.after:
            text = self.after[name]
        else:
            raw = (self.package / name).read_bytes()
            self.before[name] = raw
            text = raw.decode("utf-8").replace("\r\n", "\n")
        return re.sub(r"\n    \.line \d+\n", "\n", text)

    def write(self, name, text):
        if name not in self.before:
            raise ValueError(f"未读取 {name}")
        self.after[name] = text

    def commit(self):
        with tempfile.TemporaryDirectory(dir=self.package, prefix=".patch-") as tmp:
            tmp = Path(tmp)
            for key, value in self.after.items():
                orig = self.package / key
                if orig.read_bytes() != self.before[key]:
                    raise ValueError(f"{key} 在验证期间已变更")
                shutil.copy2(orig, tmp / (key + ".old"))
                new = tmp / (key + ".new")
                new.write_bytes(value.encode("utf-8"))
                shutil.copymode(orig, new)
            done = []
            try:
                for key in self.after:
                    os.replace(tmp / (key + ".new"), self.package / key)
                    done.append(key)
            except BaseException:
                for key in reversed(done):
                    os.replace(tmp / (key + ".old"), self.package / key)
                raise
