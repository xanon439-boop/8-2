#!/usr/bin/env python3
"""生成 v392 全部国策的中文名称、中文前置、旧版显示迁移表及分页图集。"""
import argparse
import hashlib
import json
from pathlib import Path
import re
from zipfile import ZipFile

from PIL import Image

from focusart392 import Atelier, CELL, GRID

ROOT=Path(__file__).resolve().parents[1]
ORDER=("ger","fra","eng","can","aus","rus","usa","jap","jap_subject","any","__v146_generic","__v147_generic")
NATIONAL=set(ORDER[:9])
ID=re.compile(r'"id"\s*:\s*"([A-Za-z0-9_-]+)"')
IDENTIFIER=re.compile(r'\b[A-Z]{2,5}_[A-Za-z0-9_-]+\b')
CHINESE=re.compile(r'[\u3400-\u9fff]')

def parse_config(s):
    return json.loads(re.sub(r"(?m)^\s*//[^\n]*","",s))

def references(expr):
    if not expr:return
    op,*args=expr
    if op in ("done","route","notRoute"):
        yield args[0]
    elif op=="foreignDone":
        yield args[1]
    elif op in ("not","any","all"):
        for child in args: yield from references(child)

def gate_text(node, old, titles):
    text=node.get("krGateText","")
    replacements={}
    for key in references(node.get("krGate")):
        if key not in titles:raise ValueError("缺少前置国策中文名："+key)
        replacements[key]=titles[key]
        if old[key]!=titles[key]:replacements[old[key]]=titles[key]
    if replacements:
        pattern=re.compile("|".join(re.escape(k) for k in sorted(replacements,key=len,reverse=True)))
        text=pattern.sub(lambda m:replacements[m[0]],text)
    if IDENTIFIER.search(text):raise ValueError("执行条件含有未翻译的国策 ID："+node["id"])
    return text

def write_json(file,value):
    file.write_text(json.dumps(value,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")

def preserve_comments(source, edits):
    matches=list(ID.finditer(source))
    if len(matches)!=len(edits) or {m[1] for m in matches}!=set(edits):
        raise ValueError("原配置中的国策 ID 不完整")
    output=[source[:matches[0].start()]]
    for i,m in enumerate(matches):
        block=source[m.start():(matches[i+1].start() if i+1<len(matches) else len(source))]
        for field,value in edits[m[1]].items():
            pattern=r'("'+field+r'"\s*:\s*)"(?:[^"\\]|\\.)*"'
            block,n=re.subn(pattern,lambda a:a[1]+json.dumps(value,ensure_ascii=False),block)
            if n!=1:raise ValueError(m[1]+" 的显示字段数量异常："+field)
        output.append(block)
    return "".join(output)

def generate(previous, data, target):
    text=previous.read_text(encoding="utf-8"); baseline=parse_config(text); trees=baseline["trees"]
    titles=json.loads((data/"titles.zh.json").read_text())
    art=json.loads((data/"artwork.json").read_text())["nodes"]
    national={node["id"] for tag in NATIONAL for node in trees[tag]}
    if set(trees)!=set(ORDER) or set(titles)!=national or set(art)!=national:
        raise ValueError("国策列表、译名和美术来源的 ID 应当一致")
    old={n["id"]:n["name"] for nodes in trees.values() for n in nodes}
    titles={**old,**titles}
    if len(old)!=1865:raise ValueError("需要 v391 的 1,865 个原始节点")
    if any(not CHINESE.search(s) for s in titles.values()):raise ValueError("存在未汉化标题")
    with ZipFile(data/"artwork.zip") as archive:
        originals={item["path"]:item["sha256"] for item in art.values() if item["path"]}
        if set(originals)!=set(archive.namelist()):raise ValueError("图案与来源清单不匹配")
        for path,wanted in originals.items():
            if hashlib.sha256(archive.read(path)).hexdigest()!=wanted:raise ValueError(path)
    icon_dir=target/"focus392"
    icon_dir.mkdir(parents=True,exist_ok=True)
    atelier=Atelier(data);catalog={};edits={};page=None
    try:
        for tree in ORDER:
            for node in trees[tree]:
                idx=len(catalog);sheet,slot=divmod(idx,GRID*GRID)
                if slot==0:page=Image.new("RGBA",(CELL*GRID,CELL*GRID))
                key=node["id"]
                image_name=f"focus392/atlas{sheet:02}.png"
                label=gate_text(node,old,titles)
                sprite=atelier.render(tree,node,art.get(key,{}))
                page.paste(sprite,(slot%GRID*CELL,slot//GRID*CELL))
                catalog[key]={"name":titles[key],"oldName":node["name"],"image":image_name+"#"+str(slot),
                              "oldImage":node["image"],"oldGate":node.get("krGateText",""),"gate":label}
                edit={"name":catalog[key]["name"],"image":catalog[key]["image"]}
                if "krGateText" in node:edit["krGateText"]=label
                edits[key]=edit;node.update(edit)
                if slot==GRID*GRID-1 or idx==len(old)-1:
                    page.save(target/image_name,compress_level=9)
    finally:
        atelier.close()
    result=preserve_comments(text,edits)
    if parse_config(result)!=baseline:raise ValueError("除标题、图片和执行提示外出现配置差异")
    (target/"focuses.json").write_text(result,encoding="utf-8")
    write_json(icon_dir/"catalog.json",catalog)
    print(f"{len(national)} 项国别国策，{len(old)-len(national)} 项通用及兼容项目，{sheet+1} 页图集")

if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("previous",type=Path,help="v391 的 focuses.json")
    cli.add_argument("target",type=Path,help="输出的 assets/frontline 目录")
    cli.add_argument("--data",type=Path,default=ROOT/"data/kr392")
    args=cli.parse_args()
    generate(args.previous,args.data,args.target)
