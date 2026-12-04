#!/usr/bin/env python3
"""Exercise the ZIP entry-count boundary without requiring a multi-gigabyte map."""
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest
from zipfile import ZipFile


ZIP_CODE = Path(__file__).resolve().parents[2] / 'tools/studio-parity/global_zip.js'


class Zip64Tests(unittest.TestCase):
    def test_count_only_zip64(self):
        fixture = """
const assert=require('node:assert/strict'), fs=require('node:fs/promises');
(async ()=>{
  const bytes=new Uint8Array([4,9]);
  const sample=await studioZip.replacement('Earth/data/0',bytes,false);
  function *entries(count){
    for(let i=0;i<count;i++)yield {...sample,name:'Earth/data/'+i};
  }
  const regular=await studioZip.write(entries(65535),false);
  assert.equal((await studioZip.open(regular)).entries.size,65535);
  const blob=await studioZip.write(entries(65536),false);
  const reopened=await studioZip.open(blob);
  assert.equal(reopened.entries.size,65536);
  const final=reopened.entries.get('Earth/data/65535');
  assert.deepEqual(await studioZip.read(reopened,final),bytes);
  const content=final.offset+30+final.name.length;
  const changed=new Blob([blob.slice(0,content),new Uint8Array([12]),blob.slice(content+1)]);
  const corrupt=await studioZip.open(changed);
  await assert.rejects(studioZip.read(corrupt,corrupt.entries.get(final.name)),/ZIP 文件校验不匹配/);
  await assert.rejects(studioZip.write(entries(65536),true),/完整地图 ZIP 或全局修改包/);
  await fs.writeFile(process.argv[2],new Uint8Array(await blob.arrayBuffer()));
})().catch(err=>{console.error(err);process.exitCode=1;});
"""
        with tempfile.TemporaryDirectory() as directory:
            script = Path(directory) / 'roundtrip.cjs'
            output = Path(directory) / 'entry-count.zip'
            script.write_text(ZIP_CODE.read_text(encoding='utf-8') + fixture, encoding='utf-8')
            subprocess.run(['node', str(script), str(output)], check=True)
            raw = output.read_bytes()
            locator, disk, offset, total = struct.unpack_from('<IIQI', raw, len(raw) - 42)
            self.assertEqual((locator, disk, total), (0x07064B50, 0, 1))
            start, record_size, made, needed = struct.unpack_from('<IQHH', raw, offset)
            self.assertEqual((start, record_size, made, needed), (0x06064B50, 44, 45, 45))
            self.assertEqual(struct.unpack_from('<QQ', raw, offset + 24), (65536, 65536))
            with ZipFile(output) as archive:
                self.assertEqual(len(archive.namelist()), 65536)
                self.assertEqual(archive.read('Earth/data/65535'), b'\x04\x09')
                self.assertIsNone(archive.testzip())
            if os.environ.get('AOC2_ZIP64_FIXTURE'):
                Path(os.environ['AOC2_ZIP64_FIXTURE']).write_bytes(raw)


if __name__ == '__main__':
    unittest.main()
