#!/bin/bash
# 用法: release.sh 版本号
set -e
V=$1; cd /home/claude/work
python3 -I -c "
import zlib,struct,hashlib
d=open('out292.dex','rb').read()
assert d[:8]==b'dex\n035\x00' and struct.unpack('<I',d[32:36])[0]==len(d) and zlib.adler32(d[12:])==struct.unpack('<I',d[8:12])[0] and hashlib.sha1(d[32:]).digest()==d[12:32]
print('DEX 头正确')"
rm -rf rt292 && /home/claude/tools/bak.sh d out292.dex -o rt292
for f in $(diff -rq build/smali rt292 | awk '{print $2}'); do g=${f/build\/smali/rt292}; n=$(diff <(grep -v '^\s*#' $f | grep -v '^\.field' | sed -E 's/:[a-z_0-9]+/:L/g' | grep -v '^\s*$' | grep -v '^\s*:L$') <(grep -v '^\s*#' $g | grep -v '^\.field' | sed -E 's/:[a-z_0-9]+/:L/g' | grep -v '^\s*$' | grep -v '^\s*:L$') | wc -l); [ "$n" != 0 ] && echo "回编差异 $(basename $f) $n"; done; echo 回编核对完成
python3 -I - "$V" <<'PY'
import zipfile, hashlib, sys
v=sys.argv[1]
src='/mnt/user-data/uploads/e4fec785-AoC2_Campaign_v291.zip'; dst='/home/claude/work/release/AoC2_Campaign_v%s.zip'%v
dex=open('/home/claude/work/out292.dex','rb').read(); js=open('/home/claude/work/assets292/frontline/growth_rules.json','rb').read()
zi=zipfile.ZipFile(src)
with zipfile.ZipFile(dst,'w') as zo:
    for info in zi.infolist():
        ni=zipfile.ZipInfo(info.filename,date_time=(2026,11,24,0,0,0)); ni.compress_type=info.compress_type; ni.external_attr=info.external_attr
        data = dex if info.filename=='classes.dex' else zi.read(info.filename)
        if info.filename=='assets/frontline/generals.json': data=open('/home/claude/work/assets292/frontline/generals.json','rb').read()
        zo.writestr(ni, data)
    ni=zipfile.ZipInfo('assets/frontline/growth_rules.json',date_time=(2026,11,24,0,0,0)); ni.compress_type=zipfile.ZIP_DEFLATED; ni.external_attr=zi.getinfo('assets/frontline/parties.json').external_attr
    zo.writestr(ni, js)
b=zipfile.ZipFile(dst); print('条目', len(b.namelist()), '损坏', b.testzip(), 'DEX', hashlib.sha256(dex).hexdigest())
PY
cd release && sha256sum AoC2_Campaign_v$V.zip && stat -c %s AoC2_Campaign_v$V.zip
rm -rf parts$V && mkdir parts$V && split -b 2400000 -d -a 3 --numeric-suffixes=1 AoC2_Campaign_v$V.zip parts$V/AoC2_Campaign_v$V.zip.
cat parts$V/* | sha256sum; sha256sum parts$V/*
cd /home/claude/work && rm -rf srcpkg/v292/java srcpkg/v292/test && cp -r src292 srcpkg/v292/java && mkdir -p srcpkg/v292/test && cp -r test292/fakes test292/src test292/results.txt srcpkg/v292/test/ && cp scripts/*.py scripts/*.sh srcpkg/v292/scripts/
cd srcpkg && rm -f ../release/AoC2_v${V}_source.zip && python3 -I -c "
import zipfile,os,sys
with zipfile.ZipFile('/home/claude/work/release/AoC2_v%s_source.zip'%sys.argv[1],'w',zipfile.ZIP_DEFLATED) as z:
    [z.write(os.path.join(r,f)) for r,_,fs in os.walk('v292') for f in fs]
" $V && sha256sum ../release/AoC2_v${V}_source.zip
