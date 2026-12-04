"""Install shared workbench diagnostics and preserve existing report actions."""
from pathlib import Path

HERE = Path(__file__).resolve().parent
SOURCE = HERE / "creator_checks.js"


def edit(source, old, new):
    if source.count(old) != 1:
        raise ValueError("找不到唯一的检查与导出接入位置 · " + old[:95])
    return source.replace(old, new, 1)


def patch_host(source):
    _, host = SOURCE.read_text(encoding="utf-8").split("// Workbench host\n", 1)
    start = "function inspect(pre=false){"
    end = "window.workbench={"
    if source.count(start) != 1 or source.count(end) != 1:
        raise ValueError("找不到唯一的宿主检查入口")
    first = source.index(start)
    last = source.index(end, first)
    source = source[:first] + host + "\n" + source[last:]
    return edit(source, end, end + "creatorChecks:studioCreatorChecks,")


def patch_frame(source, key):
    frame, _ = SOURCE.read_text(encoding="utf-8").split("// Workbench host\n", 1)
    if key == "focus":
        source = edit(source, "function issues(){let out=[];",
                      """function issues(focus=F,M=creatorCurrentEvents()){
 let out=[];
 const trees=Object.entries(focus?.trees||{}).filter(([,nodes])=>Array.isArray(nodes));""")
        source = edit(source,
                      "if(M){const ids=new Set(allNodes().map(([,n])=>n.id));for(const e of M.native)",
                      "if(M){const ids=new Set(trees.flatMap(([,nodes])=>nodes.map(n=>n.id)));for(const e of M.native)")
        source = edit(source,
                      "out.push([treeId,selected,'事件「'+val(e,'sEventName')+'」引用不存在的国策 '+id])",
                      """out.push([treeId,selected,'事件「'+val(e,'sEventName')+'」引用不存在的国策 '+id,
 {where:'events',id:val(e,'sEventTag'),code:'missing-focus',ref:id}])""")
        source = edit(source, "const add=(t,n,msg)=>out.push([t,n.id,msg]);for(const [t,ns] of treeEntries()){const ids=new Map(),pos=new Map(),reachable=dependencies(ns);",
                      """const add=(t,n,msg,data)=>out.push(data?[t,n.id,msg,data]:[t,n.id,msg]);for(const [t,ns] of trees){const ids=new Map(),pos=new Map(),reachable=dependencies(ns);""")
        source = edit(source, "if(n.image)try{focusIconReference(n.image)}catch(e){add(t,n,e.message)}",
                      "if(n.image)try{focusIconReference(n.image)}catch(e){add(t,n,e.message,{code:'invalid-focus-art',path:n.image})}")
        source = edit(source, "if(pos.has(k))add(t,n,'与「'+pos.get(k)+'」坐标重合（可能为替代路线）');else pos.set(k,n.name)",
                      """if(pos.has(k)){const other=pos.get(k);add(t,n,'与「'+other.name+'」坐标重合（可能为替代路线）',
 {code:'focus-position',ref:other.id})}else pos.set(k,n)""")
    elif key == "events":
        source = edit(source, "function examine(){const knownNativeIds",
                      """function examine(M=creatorCurrentEvents(),F=creatorCurrentFocus()){
 const focuses=Object.entries(F?.trees||{}).filter(([,nodes])=>Array.isArray(nodes)).flatMap(([tree,nodes])=>nodes.map(node=>[tree,node]));
 const knownNativeIds""")
        source = edit(source, "window.openBundle=(copy=null)=>{", "window.openBundle=(copy=null,backupOnly=false)=>{")
        source = edit(source, " async function generate(backup){\n if(generating||!dlg.open)return;",
                      """ async function generate(backup){
 if(generating||!dlg.open||backupOnly&&!backup)return;""")
        source = edit(source, " let failure;\n try{\n const map=",
                      """ let failure;
 try{
 if(!backup)projectHost.creatorChecks?.assertExport(window);
 const map=""")
        source = edit(source, "generateButton.disabled=false;update();if(failure)",
                      "generateButton.disabled=backupOnly;update();if(failure)")
        source = edit(source, "generateButton=btn(dlg,'生成修改包',()=>generate(false));",
                      """generateButton=btn(dlg,'生成修改包',()=>generate(false));
 generateButton.disabled=backupOnly;""")
    else:
        raise ValueError("未知检查视图 · " + key)
    source = edit(source, "function resourceIssues(found=null){",
                  "function resourceIssues(found=null,focus=F,model=M){")
    source = edit(source, "function check(kind,ref,where,whereId,option,txt){",
                  "function check(kind,ref,where,whereId,option,txt,tree){")
    source = edit(source, "result.push({where,id:whereId,option,msg:txt+' · '+ref})",
                  "result.push({where,id:whereId,option,msg:txt+' · '+ref,kind,ref,tree})")
    source = edit(source,
                  "if(projectFocus){for(const [tr,n] of allNodes())if(n.image){try{check('focus',focusIconReference(n.image),'focus',n.id,null,n.name+' · 缺图标')}catch{}}return result}",
                  """if(projectFocus){for(const [tree,nodes] of Object.entries(focus?.trees||{})){
 if(!Array.isArray(nodes))continue;
 for(const node of nodes)if(node.image){
  let ref;
  try{ref=focusIconReference(node.image)}catch(error){
   result.push({where:'focus',id:node.id,tree,kind:'invalid-focus-art',ref:node.image,msg:error.message});
   continue;
  }
  check('focus',ref,'focus',node.id,null,node.name+' · 缺图标',tree);
 }
 }return result}""")
    source = edit(source, "for(const e of M?.native||[]){const id=val(e,'sEventTag'),name=val(e,'sEventName');",
                  "for(const e of model?.native||[]){const id=val(e,'sEventTag'),name=val(e,'sEventName');")
    source = edit(source, "const cmd=refCommand(M,optionalField(a,'key'));walkScript(cmd,r=>",
                  "const cmd=refCommand(model,optionalField(a,'key'));walkScript(cmd,r=>")
    # The file save buttons keep the original bridge and visible errors.
    source = edit(source, "function save(k){deliver(source(k))}",
                  "function save(k){projectHost.creatorChecks?.assertExport(window);deliver(source(k))}")
    return edit(source, "</script></html>", frame + "\n</script></html>")
