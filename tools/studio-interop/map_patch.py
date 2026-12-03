def frame_map(source, here, replace):
    # Geographic selection and batch editing are provided by the event iframe in 1.11.
    start = source.index("let geometry=new Map();")
    end = source.index("function geoButton(", start)
    source = source[:start] + (here / "geometry.js").read_text(encoding="utf-8") + source[end:]
    source = replace(source, " geometry=new Map();provinceProject.docs=new Map",
                     " clearGeometry();provinceProject.docs=new Map")
    source = replace(source,
                     "if(!docs.has('Scenario_GameData_Province2'))fail('请同时载入剧本的 _PD 文件');for(const d of docs.values())d.map=map||'';",
                     """if(!docs.has('Scenario_GameData_Province2'))fail('请同时载入剧本的 _PD 文件');
 if(projectScope&&(projectScope.tag!==scenario||map&&projectScope.map&&map!==projectScope.map))
  fail('批改文件来自另一剧本，请通过顶部「打开剧本 ZIP」切换项目。');
 projectScope={map:map||projectScope?.map||'',tag:scenario};
 fName=focusName(projectScope);
 for(const d of docs.values())d.map=projectScope.map;
 clearGeometry();""")
    source = replace(source, " if(cid<1||cid>tags.length)fail('请按主文件选择有效国家');",
                     " if(!Number.isInteger(cid)||cid<(op==='owner'?0:1)||cid>tags.length)fail('请按主文件选择有效国家');")
    source = replace(source, """before=c?(get(c,'Type')?.name.s||'核心记录'):'无';after=op==='core'?'CoreArea':'无';if(before!==after){""",
                     """const kind=c?(get(c,'Type')?.name?.s||'核心记录'):'无';
 const ratio=c?primitive(get(c,'fPercPop'),'F'):0,target=Math.fround(amount/100);
 before=c?kind+' '+Number((ratio*100).toFixed(5))+'%':'无';
 after=op==='core'?'CoreArea '+amount+'%':'无';
 if(op==='core'?(!c||kind!=='CoreArea'||ratio!==target):!!c){""")
    source = replace(source, """int(c,'iCivID',cid);set(c,'fPercPop',encodeNum('F',amount/100));replace(p,'lCores',[...cores,c])}set(c,'Type',""",
                     """int(c,'iCivID',cid);replace(p,'lCores',[...cores,c])}set(c,'fPercPop',encodeNum('F',target));set(c,'Type',""")
    source = replace(source, """'剧本国家',tags.map((t,i)=>[i+1,(countryNames[countryAlias(t.s)]||t.s)+' · '+t.s+' #'+(i+1)]))""",
                     """'剧本国家',[[0,'中立 #0'],...tags.map((t,i)=>[i+1,(countryNames[countryAlias(t.s)]||t.s)+' · '+t.s+' #'+(i+1)])])""")
    source = replace(source, """const reset=()=>{apply.disabled=true;plan=null;preview.textContent='';n.parentElement.hidden=""",
                     """const reset=()=>{apply.disabled=true;plan=null;preview.textContent='';
  c.options[0].disabled=op.value!=='owner';if(c.options[0].disabled&&c.value==='0')c.value='1';
  n.parentElement.hidden=""")
    # Preserve the operation and destination after applying or undoing a batch.
    source = replace(source, "const info=el('p',d),p=el('div',d);function refresh(){p.replaceChildren();",
                     """const info=el('p',d),p=el('div',d);function refresh(){
 const previous=Object.fromEntries([...p.querySelectorAll('select,input')].map(field=>[field.getAttribute('aria-label'),field.value]));
 p.replaceChildren();""")
    source = replace(source, "p.oninput=reset;p.onchange=reset;reset();",
                     """for(const field of [c,op,n,slots,ids]){
  const value=previous[field.getAttribute('aria-label')];
  if(value!==undefined)field.value=value;
 }
 p.oninput=reset;p.onchange=reset;reset();""")
    return source
