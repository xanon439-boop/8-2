"""Connect scenario-native focus actions to both workbench editors."""

from pathlib import Path


def edit(source, old, replacement):
    if source.count(old) != 1:
        raise ValueError("无法定位国策与事件接入点 · " + old[:100])
    return source.replace(old, replacement, 1)


def trial_preview(source):
    source = edit(source, " const {day,fmt}=cal;", """ const {day,fmt}=cal;
 const actor=isFocus?select(dlg,'试跑执行者',[['player','玩家'],['ai','AI']]):null;
 const nativePosted=new Set();""")
    source = edit(source, " if(op==='done'||op==='decision')return state.get(ctxKey(t,op+':'+k))??null;",
                  """ if(op==='done')return state.get(ctxKey(t,op+':'+k))??null;
 if(op==='decision'){
  const scope=typeof o==='string'?countryAlias(o):t;
  const chosen=state.get(ctxKey(scope,'decision:'+k));
  if(chosen!==undefined)return chosen;
  const receipt=/^(.+)_(\\d+)$/.exec(k);
  return receipt&&state.get(ctxKey(scope,'picked:'+receipt[1]))?false:null;
 }
 if(op==='eventTaken')return state.get(ctxKey(typeof o==='string'?countryAlias(o):t,'picked:'+k))??null;
 if(op==='flag')return state.get(ctxKey(t,'flag:'+k))??null;""")
    source = edit(source, " function act(a,t){", """ function postNative(id,t){
  const event=studioHookTarget(id,model);
  if(!event){say('找不到原生事件 · '+id);return}
  const recipient=val(event,'iCivID_Recipient');
  if(recipient<1||countryTags().length&&recipient>countryTags().length){say('原生事件没有有效收件国 · '+id);return}
  if(queue.some(job=>job.direct&&job.id===id)||!val(event,'repeatable')&&nativePosted.has(id))return;
  nativePosted.add(id);
  queue.push({id,t,earliest:clock,latest:clock,direct:true});
  say(fmt(clock)+' · 投递原生事件「'+val(event,'sEventName')+'」 · 收件国 '+countryText(recipient));
 }
 function hook(n,phase,t){
  if(!Array.isArray(n[phase]))return;
  n[phase].forEach(a=>act(a,t));
 }
 function act(a,t){""")
    source = edit(source, " if(op==='event'){schedule(k,t,x,v);return}",
                  " if(op==='nativeEvent'){if(a.length===2)postNative(k,t);else say('nativeEvent 格式无效 · '+pretty(a));return}\n"
                  " if(op==='event'){schedule(k,t,x,v);return}")
    source = edit(source, "function event(job){const e=find(job.id),def=",
                  "function event(job){const e=job.direct?studioHookTarget(job.id,model):find(job.id),def=")
    source = edit(source, "if(!e&&!def){say('找不到事件 '+job.id);",
                  "if(!e&&(job.direct||!def)){say('找不到事件 '+job.id);")
    source = edit(source, "cal.valid(since);cal.valid(until);\n const due=Math.max(clock,job.earliest,since?",
                  "if(!job.direct){cal.valid(since);cal.valid(until)}\n const due=Math.max(clock,job.earliest,!job.direct&&since?")
    source = edit(source, "const attempt=cal.tick(epoch,due);if(until&&attempt>day(until))",
                  "const attempt=job.direct?due:cal.tick(epoch,due);if(!job.direct&&until&&attempt>day(until))")
    source = edit(source, " if(e){const rows=of(e,'lTriggers'),groupValues=[];",
                  " if(e&&!job.direct){const rows=of(e,'lTriggers'),groupValues=[];")
    source = edit(source, " else {overall=gate(def[2],t);tests.push([def[2],overall])}",
                  " else if(!e){overall=gate(def[2],t);tests.push([def[2],overall])}")
    source = edit(source, "state=new Map();queue=[];step=0;const selected=",
                  "state=new Map();queue=[];nativePosted.clear();step=0;const selected=")
    source = edit(source, "say(fmt(clock)+' · 开始 '+n.name);(model.rules?.start?.[n.id]||[]).forEach(a=>act(a,t));",
                  """say(fmt(clock)+' · 开始 '+n.name);
 hook(n,'onStart',t);if(actor?.value==='ai')hook(n,'onAI',t);
 (model.rules?.start?.[n.id]||[]).forEach(a=>act(a,t));""")
    source = edit(source, " const finish=()=>{clock=Math.max(clock,end);put(t,'done:'+n.id,true);",
                  """ const finish=()=>{clock=Math.max(clock,end);
  const tests=n.completionGate?[[n.completionGate,gate(n.completionGate,t)]]:[];
  requirePreview(combine(tests.map(x=>x[1]),'AND'),tests,()=>{put(t,'done:'+n.id,true);""")
    source = edit(source, "；该事件由游戏按日历、收件国和完整条件检查。');next()};",
                  "；该事件由游戏按日历、收件国和完整条件检查。');hook(n,'onComplete',t);next()})};")
    return edit(source, "if(country.value.trim())begin();",
                "if(country.value.trim()&&date.value)begin();")


def focus_frame(source):
    source = edit(source, "function eventLink(p,n){if(!M)",
                  "function eventLink(p,n){studioHookPanel(group(p,'开工／完工即投递原生事件'),n);if(!M)")
    source = edit(source, " const eligible= M?eventTargets(M):()=>false;const action=",
                  " studioHookPanel(group(d,'开工／完工即投递原生事件'),n,d);\n"
                  " const eligible= M?eventTargets(M):()=>false;const action=")
    source = edit(source, " action.onchange=form;form();\n}\nfunction referenceRows(",
                  " action.onchange=form;form();btn(d,'关闭',()=>d.close());\n}\nfunction referenceRows(")
    source = edit(source, "function script(src,a){walkScript(a,r=>{if(r[0]==='event')",
                  "for(const ref of studioHookRows()){const id=ref.action[1];"
                  "if(studioHookTarget(id))edge('f:'+ref.node.id,'e:'+id,studioHookPhases[ref.phase]+'投递')}\n"
                  " function script(src,a){walkScript(a,r=>{if(r[0]==='event')")
    source = edit(source, "['krGate','statEffects','statConditions'])walk(v[k],'F',v.name)",
                  "['krGate','completionGate','bypassWhen','statEffects','statConditions'])walk(v[k],'F',v.name)")
    source = edit(source, "if(v!==n&&mentions(v,id))out.push",
                  "if(v!==n&&studioFocusMentions(v,id))out.push")
    source = edit(source, "if(other!==n&&mentions(other,n.id))btn",
                  "if(other!==n&&studioFocusMentions(other,n.id))btn")
    source = edit(source, "['krGate','completionGate','bypassWhen','statEffects','statConditions'])walk(v[k],'F',v.name)}",
                  """['krGate','completionGate','bypassWhen','statEffects','statConditions'])walk(v[k],'F',v.name);
  studioHookFocusSlots(v,(row,key,target,lead)=>{if(target===old)stage(row,key,lead+id,'F')})}""")
    source = edit(source, "$('audit').onclick=()=>run(()=>{const a=issues(),d=modal(",
                  "$('audit').onclick=()=>run(()=>{const a=[...issues(),...projectAPI.focusHookDiagnostics()"
                  ".map(row=>[row.tree,row.id,row.message])],d=modal(")
    return source


def events_frame(source):
    source = edit(source, " if(native){countryField(editor,'接收国家 ID（0 为世界事件）'",
                  " if(native){studioHookEventPanel(e);countryField(editor,'接收国家 ID（0 为世界事件）'")
    source = edit(source, " const others=rename&&rename!==name?M.native.filter(",
                  " studioHookCheckMutation(id,deleting,receipts,ref);\n"
                  " const others=rename&&rename!==name?M.native.filter(")
    source = edit(source, "function eventTools(e,native){let d=group(editor,'事件排序、复制与删除');let id=active;el('code',d,id);",
                  """function eventTools(e,native){let d=group(editor,'事件排序、复制与删除');let id=active;el('code',d,id);
 if(native&&!templateId(e)){
  const newId=input(d,'新的事件 ID',id,null);
  btn(d,'更改事件 ID 并更新引用',()=>studioRenameNativeEvent(e,newId.value));
 }""")
    source = edit(source, "if(native){remapNative(e,[],{deleting:true});removePair(e);",
                  "if(native){if(!F&&!confirm('当前没有配套国策文件，无法核对国策引用。仍要删除事件？'))return;"
                  "remapNative(e,[],{deleting:true});removePair(e);")
    source = edit(source, "const issues=examine(),modal=el('dialog',document.body);",
                  """const hooks=projectAPI.focusHookDiagnostics(),issues=examine(),modal=el('dialog',document.body);""")
    source = edit(source, "issues.length?'发现 '+issues.length+' 项可核对的问题':'日期、选项和事件引用检查通过'",
                  "issues.length+hooks.length?'发现 '+(issues.length+hooks.length)+' 项可核对的问题':'日期、选项和事件引用检查通过'")
    source = edit(source, "btn(modal,'关闭',()=>modal.close());for(const [type,id,reason] of issues)",
                  """btn(modal,'关闭',()=>modal.close());for(const row of hooks)btn(modal,row.message,()=>{
 modal.close();projectHost.go('focus',{focus:row.id,tree:row.tree})
 });for(const [type,id,reason] of issues)""")
    source = edit(source, " for(const {k,path,doc} of selected){",
                  " if(!backup)studioHookAssertBundle(selected);\n for(const {k,path,doc} of selected){")
    return source


def patch_frame(source, key):
    """Attach diagnostics, previews and author controls to one completed iframe."""
    if key not in ("focus", "events"):
        raise ValueError("无效的编辑器页面 · " + key)
    module = Path(__file__).with_suffix(".js").read_text(encoding="utf-8")
    helpers, api = module.split("\nprojectAPI.focusHookDiagnostics = ", 1)
    source = edit(source, "\nfunction fileModel(bytes,reference){", "\n" + helpers + "\nfunction fileModel(bytes,reference){")
    source = edit(source, "</script></html>", "\nprojectAPI.focusHookDiagnostics = " + api + "\n</script></html>")
    source = edit(source, " function source(k){\n   const value=k==='E'?M:F;",
                  " function source(k){\n   studioAssertFocusHooks();\n   const value=k==='E'?M:F;")
    source = trial_preview(source)
    return focus_frame(source) if key == "focus" else events_frame(source)
