"""Connect the existing province picker to per-project resources."""
from pathlib import Path

HERE = Path(__file__).resolve().parent


def replace(source, old, new):
    if source.count(old) != 1:
        raise ValueError("找不到唯一的项目版图接入位置 · " + old[:100])
    return source.replace(old, new)


def patch_host(source):
    return source


def patch_frame(source, key):
    if key != "events":
        return source
    source = replace(
        source,
        "const result=el('p',modal);\n function fit(){paths=Array.from(geometry.values());",
        """const result=el('p',modal);
 if(options.atlas){
  modal.classList.add('studio-atlas-picker');
  canvas.style.height='clamp(125px,41vh,420px)';
  result.setAttribute('aria-live','polite');
  atlasProvinceLegend(modal,options.atlas);
 }
 function fit(){paths=Array.from(geometry.values());""",
    )
    source = replace(
        source,
        """  ctx.fillStyle=selected.has(a.id)?'#d49e49':owner?'hsl('+((owner*137.5)%360)+' 34% 62%)':'#d7e2d4';ctx.strokeStyle='#51695e';ctx.fill(path);ctx.stroke(path);""",
        """  ctx.fillStyle=options.atlas?atlasProvinceColor(a,owner,options.atlas.colors):
    selected.has(a.id)?'#d49e49':owner?'hsl('+((owner*137.5)%360)+' 34% 62%)':'#d7e2d4';
  ctx.strokeStyle='#51695e';ctx.fill(path);
  const waste=options.atlas?.wasteland.has(a.id);
  if(waste){ctx.strokeStyle='#4e4236';ctx.setLineDash([2/s,2/s]);}
  ctx.stroke(path);
  if(waste)ctx.setLineDash([]);""",
    )
    source = replace(
        source,
        """ result.textContent='已选 '+selected.size+' 个省份 · '+Array.from(selected,id=>{const name=projectHost.provinceName(id);return name?name+' #'+id:'#'+id}).join('、')}""",
        """ if(options.atlas){
  ctx.strokeStyle='#8b410c';ctx.lineWidth=2/s;
  for(const id of selected)if(current.has(id))ctx.stroke(current.get(id));
 }
 const ids=options.atlas?[...selected].slice(0,10):[...selected];
 result.textContent='已选 '+selected.size+' 个省份'+(ids.length?' · '+ids.map(id=>{
  const name=projectHost.provinceName(id);return name?name+' #'+id:'#'+id;
 }).join('、'):'')+(ids.length<selected.size?'…':'')}""",
    )
    source = replace(
        source,
        """ const row=el('div',modal);row.className='row';btn(row,'放大'""",
        """ const row=el('div',modal);row.className=options.atlas?'row studio-atlas-picker-tools':'row';btn(row,'放大'""",
    )
    source = source.replace(
        "</style>",
        """
.studio-atlas-picker-tools{position:sticky;bottom:0;background:#f6f6ef;padding:4px 0;display:flex;flex-wrap:wrap;gap:4px}
.studio-atlas-picker button,.studio-atlas-picker select{min-height:44px}
.studio-atlas-picker p{margin:4px 0}
.studio-atlas-legend ul{display:flex;flex-wrap:wrap;gap:3px 10px;list-style:none;padding:4px;max-height:18vh;overflow:auto}
.studio-atlas-legend li{display:inline-flex;align-items:center;gap:4px}
.studio-atlas-legend li span:first-child{width:12px;height:12px;border:1px solid #4e4236}
.studio-atlas-results{max-height:36vh;max-width:100%;overflow:auto;overflow-x:auto}
.studio-atlas-results table{width:100%;border-collapse:collapse}
.studio-atlas-results th,.studio-atlas-results td{text-align:left;vertical-align:top;padding:4px;border-bottom:1px solid #cbd6cd}
.studio-atlas-results th{position:sticky;top:0;background:#e4e9df}
.studio-atlas-results tr[data-conflict]{background:#f4ddcd}
[data-atlas-resources] small{margin-right:5px}
</style>""",
        1,
    )
    code = (HERE / "atlas_project.js").read_text(encoding="utf-8")
    return replace(source, "</script></html>", code + "\n</script></html>")
