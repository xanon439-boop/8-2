"""对 baksmali 3.0.4 的 v380w 或 v381 目录应用 v381a。重复运行会校验并跳过已更新的类。"""
from hashlib import sha256
from pathlib import Path
from tempfile import NamedTemporaryFile
import json
import re
import sys

HERE = Path(__file__).resolve().parent
PACKAGE = Path('age/of/civilizations2/jakowski/lukasz')
HUNK = re.compile(r'^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@')

def read_patches(version):
    patches = {}
    lines = (HERE / (version + '.diff')).read_text(encoding='utf-8').splitlines(True)
    for line in lines:
        if line.startswith('--- '):
            name = line[4:].strip()
            patches[name] = []
        elif line.startswith('+++ '):
            if line[4:].strip() != name:
                raise ValueError('补丁目标名不匹配')
        else:
            patches[name].append(line)
    return patches

def patched(data, changes):
    original = data.decode('utf-8').splitlines(True)
    result, offset = [], 0
    for line in changes:
        header = HUNK.match(line)
        if header:
            start = max(0, int(header[1]) - 1)
            if start < offset:
                raise ValueError('补丁区间重叠')
            result.extend(original[offset:start])
            offset = start
        else:
            op, body = line[0], line[1:]
            if op not in ' +-':
                raise ValueError('补丁格式有误')
            if op in ' -':
                if offset >= len(original) or original[offset] != body:
                    raise ValueError('补丁上下文不匹配')
                offset += 1
            if op in ' +':
                result.append(body)
    result.extend(original[offset:])
    return ''.join(result).encode('utf-8')

def main(root):
    folder = root / PACKAGE
    versions = ('v381', 'v380w')
    hashes = json.loads((HERE / 'tilt381_hashes.json').read_text())
    patches = {v: read_patches(v) for v in versions}
    writes = {}
    for name, expected in hashes.items():
        path = folder / name
        data = path.read_bytes() if path.exists() else b''
        before = sha256(data).hexdigest()
        if before == expected['v381a']:
            continue
        version = next((v for v in versions if before == expected[v]), None)
        if version is None:
            raise ValueError(f'{name} 与支持的版本不符，请核对基线')
        after = patched(data, patches[version][name])
        if sha256(after).hexdigest() != expected['v381a']:
            raise ValueError(f'{name} 生成结果校验失败')
        writes[path] = after
    # 全部类核对后才开始落盘。单文件原子替换，中断后可直接重跑。
    for path, data in writes.items():
        with NamedTemporaryFile(dir=folder, delete=False) as output:
            staged = Path(output.name)
            output.write(data)
        try:
            staged.replace(path)
        finally:
            staged.unlink(missing_ok=True)
    print(f'v381a 校验通过，本次更新 {len(writes)} 个类')

if __name__ == '__main__':
    if len(sys.argv) != 2:
        sys.exit('用法：python3 patch381.py <smali 目录>')
    main(Path(sys.argv[1]))
