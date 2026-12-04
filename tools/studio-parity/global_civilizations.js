const globalCivData = (() => {
  const custom='game/civilizations_editor/';
  const stock='game/civilizations/';
  const leaderRoot='game/leaders/';
  const portraitRoot='game/leadersIMG/';
  const index='Age_of_Civilizations';
  const flagRoot='game/flags_editor/';
  const language='game/languages/civilizations/Bundle';
  const listSig='Ljava/util/List;';
  const strSig='Ljava/lang/String;';
  const classSig=name=>'L'+(P+name).replaceAll('.','/')+';';
  const modifiers=[
    ['Administration','行政'],['AttackBonus','攻击'],['DefenseBonus','防御'],['EconomyGrowth','经济增长'],
    ['IncomeProduction','生产收入'],['IncomeTaxation','税收收入'],['MilitaryUpkeep','军队维护'],
    ['MovementPoints','移动点'],['PopGrowth','人口增长'],['Research','科研'],
  ];
  const objects=new Map();
  function describe(name, spec, uid=0n, flags=2) {
    const qualified=name.includes('.')?name:P+name;
    const bytes=new Uint8Array(8);
    new DataView(bytes.buffer).setBigInt64(0,uid);
    const fields=spec.map(([kind,field,signature])=>({k:kind,name:field,sig:signature?str(signature):null}));
    const order=field=>field.k==='L'||field.k==='['?1:0;
    fields.sort((a,b)=>order(a)-order(b)||(a.name<b.name?-1:a.name>b.name?1:0));
    objects.set(name,{t:114,name:qualified,uid:bytes,flags,fields,ann:[],sup:null});
  }
  describe('java.util.ArrayList',[['I','size']],8683452581122892189n,3);
  describe('Civilization_GameData',['iR','iG','iB'].map(key=>['I',key]));
  describe('Civilization_GameData3',[
    ...['iR','iG','iB'].map(key=>['I',key]),['L','sCivTag',strSig],
    ['L','sr_GameData',classSig('Civilization_ServiceRibbon_GameData')],
  ]);
  describe('Civilization_ServiceRibbon_GameData',[['L','lColors',listSig],['L','sSRTAG',strSig]]);
  describe('Color_GameData',['fR','fG','fB'].map(key=>['F',key]));
  describe('Flag_GameData',[['I','iDivisionID'],['L','lDivisionColors',listSig],['L','lOverlays',listSig]]);
  describe('Flag_Overlay_GameData',[
    ...['iHeight','iOverlayID','iPosX','iPosY','iWidth'].map(key=>['I',key]),['L','oColor',classSig('Color_GameData')],
  ]);
  describe('Leader_GameData',[['L','leaderOfCiv',classSig('LeaderOfCiv_GameData')],['L','sCivs',listSig]]);
  describe('LeaderOfCiv_GameData',[
    ...['Day','Month','Year'].map(key=>['I',key]),
    ...modifiers.map(([key])=>['F','fModifier_'+key]),
    ...['deputyImage','deputyName','sDesc','sImage','sName','sTag','sWiki'].map(key=>['L',key,strSig]),
  ]);
  const make=name=>Wire.instantiate(objects.get(name));
  const listOf=values=>{
    const list=make('java.util.ArrayList');
    list.parts[0].ann=[{t:119,b:number('I',0)}];
    items(list,values);
    return list;
  };
  const text=bytes=>new TextDecoder('utf-8',{fatal:true}).decode(bytes||new Uint8Array());
  function customName(bytes) {
    try {return text(bytes)}
    catch (error) {
      if (!(error instanceof TypeError)) throw error;
      return new TextDecoder('windows-1250').decode(bytes);
    }
  }
  function gameCatalog(bytes) {
    const source=text(bytes);
    let position=0;
    function skip() {
      const token=/^(?:\s+|\/\/[^\r\n]*|\/\*[\s\S]*?\*\/)*/.exec(source.slice(position))[0];
      position+=token.length;
    }
    function token(stops) {
      skip();
      const quoted=/^"(?:[^"\\]|\\.)*"/.exec(source.slice(position));
      if (quoted) {position+=quoted[0].length;return {value:JSON.parse(quoted[0]),quoted:true}}
      const start=position;
      while (position<source.length&&!stops.includes(source[position])&&!/^\/[/*]/.test(source.slice(position,position+2)))
        position++;
      const value=source.slice(start,position).trim();
      if (!value) fail('资源目录缺少字段值。');
      return {value,quoted:false};
    }
    function read(depth=0) {
      if (depth>64) fail('资源目录嵌套过深。');
      skip();
      const start=source[position];
      if (start!=='{'&&start!=='[') {
        const {value,quoted}=token(',]}\r\n');
        if (quoted) return value;
        if (/^(?:null|true|false|-?(?:\d+\.?\d*|\.\d+)(?:e[+-]?\d+)?)$/i.test(value)) {
          if (value==='null'||value==='true'||value==='false') return JSON.parse(value);
          if (Number.isFinite(Number(value))) return Number(value);
        }
        return value;
      }
      position++;
      const end=start==='{'?'}':']', result=start==='{'?Object.create(null):[];
      skip();
      while (position<source.length&&source[position]!==end) {
        if (start==='{') {
          const key=token(':\r\n').value;
          skip();
          if (source[position++]!==':') fail('资源目录缺少键值分隔符。');
          result[key]=read(depth+1);
        } else result.push(read(depth+1));
        skip();
        if (source[position]===',') {position++;skip()}
        else if (source[position]!==end) fail('资源目录缺少项目分隔符。');
      }
      if (source[position++]!==end) fail('资源目录没有闭合。');
      return result;
    }
    const result=read();skip();
    if (position!==source.length) fail('资源目录结尾包含多余内容。');
    return result;
  }
  const utf8=value=>new TextEncoder().encode(value);
  const fileName=value=>{
    if (!safePart(value) || value.length>100 || /[;\r\n]/.test(value) || value===index)
      fail('资源名称无效 · '+value);
    return value;
  };
  const civilizationTag=(value,variant=false)=>{
    const tag=fileName(value.trim());
    if (!(variant?/^[A-Za-z0-9][A-Za-z0-9-]*(?:_[\p{L}\p{N}]{1,20})?$/u:/^[A-Za-z0-9][A-Za-z0-9-]*$/).test(tag))
      fail('文明标签应使用英文字母、数字或短横线。');
    return tag;
  };
  const customFile=(tag,suffix='')=>custom+tag+'/'+tag+suffix;
  const labels=(raw)=>raw.split(';').map(item=>item.trim()).filter(Boolean);
  function includeIndex(raw, key) {
    if (labels(raw).includes(key)) return raw;
    const body=raw.trimEnd();
    return (body&&!body.endsWith(';')?body+';':body)+key+';';
  }
  function readType(bytes, names) {
    const root=Wire.parse(bytes).root;
    if (!names.includes(classId(root))) fail('选择的文件并非 '+names.join(' / '));
    return root;
  }
  function getString(row,key) {
    return row && hasField(row,key)?get(row,key)?.s||'':'';
  }
  function rgb(value) {
    if (!/^#[0-9a-f]{6}$/i.test(value)) fail('颜色格式无效。');
    return [1,3,5].map(index=>parseInt(value.slice(index,index+2),16));
  }
  function hex(rgb) {
    return '#'+rgb.map(value=>Math.round(Math.max(0,Math.min(255,value))).toString(16).padStart(2,'0')).join('');
  }
  function colorFloat(color) {
    const node=make('Color_GameData');
    rgb(color).forEach((value,i)=>set(node,['fR','fG','fB'][i],encodeNum('F',value/255)));
    return node;
  }
  function readFloat(row, key) {
    return hasField(row,key)?primitive(get(row,key),'F'):0;
  }
  function floatColor(color) {
    return color?hex(['fR','fG','fB'].map(key=>readFloat(color,key)*255)):'#ffffff';
  }
  function civilization(bytes,tag,color) {
    const root=bytes?readType(bytes,['Civilization_GameData','Civilization_GameData3']):make('Civilization_GameData3');
    if (!bytes) {
      const ribbon=make('Civilization_ServiceRibbon_GameData');
      set(ribbon,'lColors',listOf([]));
      set(root,'sr_GameData',ribbon);
    }
    if (hasField(root,'sCivTag')) txt(root,'sCivTag',tag);
    rgb(color).forEach((value,i)=>int(root,['iR','iG','iB'][i],value));
    return Wire.pack(root);
  }
  function propertyEntry(raw,tag) {
    let start=0, buffer='', separator=-1, spaceAfterKey=false, continued=false, found;
    const escapes={b:'\b',f:'\f',n:'\n',r:'\r',t:'\t'};
    const finish=end=>{
      const split=separator<0?buffer.length:separator;
      if ((buffer.length||separator>=0)&&buffer.slice(0,split)===tag)
        found={start,end,value:buffer.slice(split)};
      start=end;buffer='';separator=-1;spaceAfterKey=false;continued=false;
    };
    for (let i=0;i<raw.length;i++) {
      const ch=raw[i];
      if ((ch==='#'||ch==='!')&&!buffer.length&&separator<0) {
        while(i+1<raw.length&&!/[\r\n]/.test(raw[i+1]))i++;
      } else if (ch==='\r'||ch==='\n') {
        if (ch==='\r'&&raw[i+1]==='\n')i++;
        finish(i+1);
      } else if (ch==='\\') {
        if (spaceAfterKey&&separator<0) separator=buffer.length;
        const next=raw[++i];
        if (next==='\r'||next==='\n') {
          if (next==='\r'&&raw[i+1]==='\n')i++;
          continued=true;
          continue;
        }
        if (next==='u') {
          const hex=raw.slice(i+1,i+5).replace(/[０-９Ａ-Ｆａ-ｆ]/g,c=>String.fromCharCode(c.charCodeAt(0)-0xfee0));
          if (!/^[\da-f]{4}$/i.test(hex)) fail('文明名称包含无效的 Unicode 转义。');
          buffer+=String.fromCharCode(parseInt(hex,16));i+=4;
        } else if (next===undefined) {
          if (separator>=0)buffer+='\0';
        } else buffer+=Object.hasOwn(escapes,next)?escapes[next]:next;
        continued=false;
      } else if ((ch==='='||ch===':')&&separator<0) {
        separator=buffer.length;spaceAfterKey=false;continued=false;
      } else if (/[ \t\f]/.test(ch)&&(!buffer.length||buffer.length===separator||continued||separator<0)) {
        if (buffer.length&&separator<0&&!continued)spaceAfterKey=true;
      } else {
        if (spaceAfterKey&&separator<0)separator=buffer.length;
        buffer+=ch;continued=false;
      }
    }
    finish(raw.length);
    return found;
  }
  function propertyName(raw,tag) {
    return propertyEntry(raw,tag)?.value??'';
  }
  function propertySet(raw,tag,name) {
    const newline=raw.match(/\r\n|\r|\n/)?.[0]??'\n';
    const escape=text=>text.replace(/[\\\u0000-\u0020:=#!]/g,ch=>
      '\\u'+ch.charCodeAt(0).toString(16).padStart(4,'0'));
    const next=escape(tag)+'='+escape(name);
    const entry=propertyEntry(raw,tag);
    if (entry) {
      const end=raw.slice(entry.start,entry.end).match(/(?:\r\n|\r|\n)$/)?.[0]??'';
      return raw.slice(0,entry.start)+next+end+raw.slice(entry.end);
    }
    const tail=raw.match(/(\\+)(?:\r\n|\r|\n)?$/)?.[1];
    const separator=(!raw||/[\r\n]$/.test(raw)?'':newline)+(tail?.length%2===1?newline:'');
    return raw+separator+next+newline;
  }
  function readFlag(bytes) {
    if (!bytes) return null;
    const root=readType(bytes,['Flag_GameData']);
    return {
      division:val(root,'iDivisionID'),
      colors:of(root,'lDivisionColors').map(floatColor),
      overlays:of(root,'lOverlays').map(row=>({
        id:val(row,'iOverlayID'),x:val(row,'iPosX'),y:val(row,'iPosY'),
        width:val(row,'iWidth'),height:val(row,'iHeight'),color:floatColor(get(row,'oColor')),
      })),
    };
  }
  function flagData(art) {
    const root=make('Flag_GameData');
    int(root,'iDivisionID',art.division);
    set(root,'lDivisionColors',listOf(art.colors.map(colorFloat)));
    set(root,'lOverlays',listOf(art.overlays.map(layer=>{
      const node=make('Flag_Overlay_GameData');
      const named={iOverlayID:layer.id,iPosX:layer.x,iPosY:layer.y,iWidth:layer.width,iHeight:layer.height};
      for (const [key,value] of Object.entries(named)) int(node,key,value);
      set(node,'oColor',colorFloat(layer.color));
      return node;
    })));
    return Wire.pack(root);
  }
  function leaderData(bytes,key,fields) {
    const root=bytes?readType(bytes,['Leader_GameData']):make('Leader_GameData');
    let person=bytes?get(root,'leaderOfCiv'):make('LeaderOfCiv_GameData');
    if (!person || classId(person)!=='LeaderOfCiv_GameData') fail('人物档案缺少领导人数据。');
    const missing=objects.get('LeaderOfCiv_GameData').fields.filter(field=>
      !hasField(person,field.name)&&fields[field.name]?.trim());
    if (missing.length) {
      const propertyOrder=field=>field.k==='L'||field.k==='['?1:0;
      const schema={...person.d,fields:[...person.d.fields,...missing].sort((a,b)=>
        propertyOrder(a)-propertyOrder(b)||(a.name<b.name?-1:a.name>b.name?1:0))};
      const next=Wire.instantiate(schema);
      for (const field of person.d.fields) set(next,field.name,get(person,field.name));
      person=next;
    }
    const oldTag=getString(person,'sTag');
    if (!oldTag || !bytes) txt(person,'sTag',key);
    const name=fields.sName.trim();
    if (!name) fail('请填写领导人姓名。');
    const day=Number(fields.Day), month=Number(fields.Month), year=Number(fields.Year);
    const lengths=[31,28,31,30,31,30,31,31,30,31,30,31];
    if (![day,month,year].every(Number.isInteger) || year< -9999 || year>9999 || month<1 || month>12 || day<1 || day>lengths[month-1])
      fail('领导人出生日期不符合游戏日历。');
    for (const [field,value] of Object.entries({Day:day,Month:month,Year:year})) int(person,field,value);
    for (const key of ['sName','sDesc','sWiki','sImage','deputyName','deputyImage']) {
      const value=fields[key]?.trim()||'';
      if (value && (key==='sImage'||key==='deputyImage')) fileName(value);
      if (hasField(person,key)) txt(person,key,value);
    }
    for (const [label] of modifiers) {
      const field='fModifier_'+label, value=Number(fields[field]);
      if (!Number.isFinite(value) || !Number.isFinite(Math.fround(value))) fail('领导人修正数值无效 · '+label);
      if (hasField(person,field)) set(person,field,encodeNum('F',value));
    }
    set(root,'leaderOfCiv',person);
    const civs=[...new Set(fields.sCivs.split(/[;,\s]+/).filter(Boolean).map(value=>civilizationTag(value,true)))];
    if (!civs.length) fail('请至少填写一个任职文明标签。');
    set(root,'sCivs',listOf(civs.map(str)));
    return Wire.pack(root);
  }
  return {
    custom, stock, leaderRoot, portraitRoot, index, flagRoot, language, modifiers,
    text, customName, gameCatalog, utf8, fileName, civilizationTag, customFile, labels, includeIndex, readType, getString,
    rgb, hex, readFloat, civilization, propertyName, propertySet, readFlag, flagData, leaderData,
  };
})();

function globalCivEntries() {
  const d=globalCivData;
  const result=[];
  for (const path of globalFiles(d.custom)) {
    const [tag,file,extra]=path.slice(d.custom.length).split('/');
    if (tag && tag===file && !extra) result.push({tag,path,custom:true});
  }
  for (const path of globalFiles(d.stock)) {
    const tag=path.slice(d.stock.length);
    if (tag && !tag.includes('/') && tag!==d.index) result.push({tag,path,custom:false});
  }
  return result.sort((a,b)=>a.tag.localeCompare(b.tag)||Number(b.custom)-Number(a.custom));
}

function globalCivField(panel,label,value='',type='text') {
  return input(panel,label,value,null,type);
}

function globalCivActions(panel, placeholder) {
  const body=el('div',panel);
  const message=el('p',panel);
  message.setAttribute('role','status');
  let revision=0;
  async function replaceBody(task) {
    const key=++revision, content=document.createElement('div');
    body.replaceChildren();
    el('p',body,'正在读取资料…');
    message.textContent='';
    try {
      await task(content);
      if (key===revision) body.replaceChildren(content);
    } catch(error) {
      if (key===revision) {body.replaceChildren();message.textContent=error.message;}
    }
  }
  async function save(action) {
    try {await action();message.textContent='已保存到全局资源工作区。'}
    catch(error) {message.textContent=error.message}
  }
  el('p',body,placeholder);
  return {body,replaceBody,save,message};
}

async function globalCivCatalog() {
  const data=await globalRead('game/Governments.json');
  if (!data) return [['','默认政体']];
  const choice=[['','默认']];
  const governments=globalCivData.gameCatalog(data).Government;
  if (!Array.isArray(governments)) fail('Governments.json 缺少 Government 列表。');
  for (const government of governments) {
    const raw=government.Extra_Tag??government.extraTag;
    if (typeof raw!=='string' || !raw) continue;
    const suffix=raw.startsWith('_')?raw:'_'+raw;
    if (/^_[\p{L}\p{N}]{1,20}$/u.test(suffix)) choice.push([suffix,government.Name||government.sName||government.name||suffix]);
  }
  return [...new Map(choice)];
}

async function globalCivBitmap(bytes,path) {
  if (!bytes?.length) fail('缺少图片 · '+path);
  try {return await createImageBitmap(new Blob([bytes]));}
  catch (error) {fail('无法解码图片 · '+path+' · '+error.message);}
}

async function globalCivCanvasBytes(canvas) {
  const blob=await new Promise(resolve=>canvas.toBlob(resolve,'image/png'));
  if (!blob) fail('无法生成 PNG 图像。');
  return new Uint8Array(await blob.arrayBuffer());
}

async function globalCivFilePNG(file,width,height) {
  const bitmap=await globalCivBitmap(new Uint8Array(await file.arrayBuffer()),file.name);
  try {
    const canvas=document.createElement('canvas');
    canvas.width=width||bitmap.width;canvas.height=height||bitmap.height;
    if (canvas.width>4096 || canvas.height>4096) fail('图片超过 4096 像素。');
    canvas.getContext('2d').drawImage(bitmap,0,0,canvas.width,canvas.height);
    return await globalCivCanvasBytes(canvas);
  } finally {bitmap.close();}
}

function globalCivFlagPaths(entry,suffix) {
  const d=globalCivData, key=entry.tag+suffix;
  return entry.custom?{
    normal:d.customFile(entry.tag,'_FL.png'),high:d.customFile(entry.tag,'_FLH.png'),design:d.customFile(entry.tag,'_FD'),
  }:{normal:'game/flags/'+key+'.png',high:'game/flagsH/'+key+'.png',design:null};
}

function globalCivCivilizations(panel) {
  const d=globalCivData, entries=globalCivEntries(), status=globalCivActions(panel,'请选择文明或新建自定义文明。');
  const pick=select(panel,'文明资源',[['','新建自定义文明'],...entries.map((row,index)=>[String(index),row.tag+(row.custom?' · 自定义':' · 内置')])]);
  panel.insertBefore(pick.parentElement,status.body);
  async function choose(content) {
    const entry=pick.value===''?null:entries[Number(pick.value)];
    const old=entry?d.readType(await globalRead(entry.path),['Civilization_GameData','Civilization_GameData3']):null;
    const locales=globalFiles(d.language).filter(path=>/\.properties$/.test(path)).sort();
    const preferred=locales.find(path=>/Bundle_zh(?:_CN)?\.properties$/.test(path))||locales[0];
    const culture=entry&&!entry.custom?select(content,'文明名称的语言文件',locales.map(path=>[path,path.split('/').pop()])):null;
    if (culture && preferred) culture.value=preferred;
    const tag=globalCivField(content,'文明标签',entry?.tag||'');
    tag.readOnly=!!entry;
    const displayed=entry?.custom?d.customName(await globalRead(d.customFile(entry.tag,'_NM'))):
      entry&&preferred?d.propertyName(d.text(await globalRead(preferred)),entry.tag):'';
    const name=globalCivField(content,'文明名称',displayed);
    if (culture && !preferred) {
      name.disabled=true;
      el('p',content,'载入文明语言文件后可修改内置文明名称。');
    }
    const color=globalCivField(content,'地图颜色',old?d.hex(['iR','iG','iB'].map(key=>val(old,key))):'#3f7857','color');
    if (culture) culture.onchange=async()=>{try {name.value=d.propertyName(d.text(await globalRead(culture.value)),entry.tag)}
      catch(error) {status.message.textContent=error.message}};
    const normal=globalCivField(content,'普通旗帜（可选）','','file');
    const hq=globalCivField(content,'高清旗帜（可选）','','file');
    for (const field of [normal,hq]) field.accept='image/*';
    el('p',content,'开局政体由剧本中的文明标签及政体后缀设置。内置政体变体的旗帜可在旗帜工具中编辑。');
    btn(content,'保存文明',()=>status.save(async()=>{
      const key=entry?entry.tag:d.civilizationTag(tag.value);
      if (!entry && globalCivEntries().some(row=>row.tag===key)) fail('文明标签已存在 · '+key);
      const title=name.value.trim();
      if (!title && (!entry || entry.custom || culture.value)) fail('请填写文明名称。');
      const path=entry?.path||d.customFile(key), bytes=await globalRead(path);
      const files=new Map([[path,d.civilization(bytes,key,color.value)]]);
      if (!entry || entry.custom) {if(title!==displayed) files.set(d.customFile(key,'_NM'),d.utf8(title));}
      else if (culture.value) {
        const locale=culture.value, original=await globalRead(locale);
        if (!original) fail('请先载入所选文明的原版语言文件。');
        files.set(locale,d.utf8(d.propertySet(d.text(original),key,title)));
      }
      const flags=globalCivFlagPaths(entry||{tag:key,custom:true},'');
      if (normal.files.length) files.set(flags.normal,await globalCivFilePNG(normal.files[0],27,18));
      if (hq.files.length) files.set(flags.high,await globalCivFilePNG(hq.files[0],68,44));
      if (!entry||entry.custom) {
        const pathIndex=d.custom+d.index;
        const previous=d.text(await globalRead(pathIndex));
        const next=[...new Set([...globalCivEntries().filter(row=>row.custom).map(row=>row.tag),key])]
          .reduce((index,tag)=>d.includeIndex(index,tag),previous);
        if (next!==previous) files.set(pathIndex,d.utf8(next));
      }
      if (!entry && (!files.has(flags.normal) || !files.has(flags.high))) {
        const canvas=document.createElement('canvas');canvas.width=68;canvas.height=44;
        const context=canvas.getContext('2d');context.fillStyle=color.value;context.fillRect(0,0,68,44);
        const filled=await globalCivCanvasBytes(canvas);
        if (!files.has(flags.high)) {
          const file=new Blob([files.get(flags.normal)||filled],{type:'image/png'});
          files.set(flags.high,await globalCivFilePNG(file,68,44));
        }
        if (!files.has(flags.normal)) {
          const file=new Blob([files.get(flags.high)||filled],{type:'image/png'});
          files.set(flags.normal,await globalCivFilePNG(file,27,18));
        }
      }
      await globalWriteMany(files);
      if (!entry) {
        tag.readOnly=true;
        const added={tag:key,path,custom:true};entries.push(added);
        pick.add(new Option(key+' · 自定义',String(entries.length-1)));pick.value=String(entries.length-1);
        await status.replaceBody(choose);
      }
    }));
  }
  pick.onchange=()=>status.replaceBody(choose);
  return status.replaceBody(choose);
}

async function globalCivFlagCatalogs() {
  const d=globalCivData;
  const divisions=await globalRead(d.flagRoot+'divisions.json');
  const overlays=await globalRead(d.flagRoot+'overlays.json');
  const layouts=divisions?d.gameCatalog(divisions).Division:[];
  const graphics=overlays?d.gameCatalog(overlays).Overlay:[];
  if (!Array.isArray(layouts) || !Array.isArray(graphics)) fail('旗帜资源的 Division 或 Overlay 目录无效。');
  return {
    layouts:layouts.map((row,id)=>({id,name:d.fileName(row.Name??row.sName),layers:Number(row.Layers??row.iLayers)})),
    graphics:graphics.map((row,index)=>({id:index,name:d.fileName(row.Name??row.sName??String(row.iOverlayID??index)),scale:Number(row.Scale??1)})),
  };
}

async function globalCivRenderFlag(canvas,art,catalog) {
  const d=globalCivData;
  const layout=catalog.layouts[art.division];
  if (!layout || !Number.isInteger(layout.layers) || layout.layers<1 || layout.layers>32)
    fail('请载入原版旗帜分区及图层图片。');
  const context=canvas.getContext('2d');
  context.clearRect(0,0,68,44);
  async function paint(path,color,x,y,width,height) {
    const bitmap=await globalCivBitmap(await globalRead(path),path);
    try {
      const work=document.createElement('canvas');work.width=width;work.height=height;
      const target=work.getContext('2d');target.imageSmoothingEnabled=false;
      target.drawImage(bitmap,0,0,width,height);
      target.globalCompositeOperation='multiply';target.fillStyle=color;target.fillRect(0,0,width,height);
      target.globalCompositeOperation='destination-in';target.drawImage(bitmap,0,0,width,height);
      context.drawImage(work,x,y);
    } finally {bitmap.close();}
  }
  context.fillStyle=art.colors[0]||'#ffffff';
  context.fillRect(0,0,68,44);
  for (let i=0;i<layout.layers-1;i++)
    await paint(d.flagRoot+'divisions/'+layout.name+'_'+i+'.png',art.colors[i+1]||'#ffffff',0,0,68,44);
  for (const layer of art.overlays) {
    const graphic=catalog.graphics[layer.id];
    if (!graphic) fail('找不到旗帜图形编号 '+layer.id);
    await paint(d.flagRoot+'overlays/'+graphic.name+'.png',layer.color,layer.x,layer.y,layer.width,layer.height);
  }
}

function globalCivFlags(panel) {
  const d=globalCivData, entries=globalCivEntries().filter(entry=>entry.custom||!entry.tag.includes('_')), status=globalCivActions(panel,'请选择有文明资料的旗帜。');
  const standalone=new Map();
  for (const folder of ['game/flags/','game/flagsH/']) for (const path of globalFiles(folder)) {
    const key=path.slice(folder.length), match=/^([A-Za-z0-9][A-Za-z0-9-]*)(_([\p{L}\p{N}]+))?\.png$/u.exec(key);
    if (!match) continue;
    if (!standalone.has(match[1])) standalone.set(match[1],new Set());
    if (match[2]) standalone.get(match[1]).add(match[2]);
  }
  for (const tag of standalone.keys()) if (!entries.some(entry=>entry.tag===tag && !entry.custom)) entries.push({tag,custom:false});
  if (!entries.length) return el('p',panel,'请载入带文明或旗帜的游戏资料，或在文明工具新建。');
  const choose=select(panel,'旗帜所属文明',entries.map((name,index)=>[String(index),name.tag+(name.custom?' · 自定义':'')]));
  panel.insertBefore(choose.parentElement,status.body);
  async function draw(content) {
    const entry=entries[Number(choose.value)], catalog=await globalCivFlagCatalogs();
    const governments=entry.custom?[['','本文明旗帜']]:
      [...new Map([...Array.from(standalone.get(entry.tag)||[],value=>[value,value]),...await globalCivCatalog()])];
    const variant=select(content,'旗帜政体变体',governments);
    const flagBody=el('div',content);
    async function changeFlag() {
      flagBody.replaceChildren();
      const actionBody=el('div',flagBody);
      if(flagBody.isConnected)status.message.textContent='';
      const paths=globalCivFlagPaths(entry,variant.value);
      const canvasFor=(container,label,width,height,displayWidth)=>{
        const canvas=el('canvas',container);canvas.width=width;canvas.height=height;
        canvas.style.width=displayWidth+'px';canvas.style.imageRendering='pixelated';
        canvas.setAttribute('aria-label',label);
        return canvas;
      };
      const previews=el('div',actionBody);
      const savedFlags=[
        [paths.normal,'已保存的普通旗帜',27,18],
        [paths.high,'已保存的高清旗帜',68,44],
      ].map(([path,label,width,height])=>{
        const view=el('div',previews);
        const caption=el('p',view,label);
        return {path,label,caption,canvas:canvasFor(view,label,width,height,108)};
      });
      const showSaved=()=>Promise.all(savedFlags.map(async ({path,label,caption,canvas})=>{
        const file=await globalRead(path);
        canvas.hidden=!file;
        caption.textContent=file?label:label+' · 尚无图片';
        if (!file) return;
        const bitmap=await globalCivBitmap(file,path);
        try {
          const context=canvas.getContext('2d');
          context.clearRect(0,0,canvas.width,canvas.height);
          context.drawImage(bitmap,0,0,canvas.width,canvas.height);
        } finally {bitmap.close()}
      }));
      await showSaved();
      const normal=globalCivField(actionBody,'替换普通 PNG','','file');
      const high=globalCivField(actionBody,'替换高清 PNG','','file');
      for (const field of [normal,high]) field.accept='image/*';
      btn(actionBody,'保存导入的旗帜图片',()=>status.save(async()=>{
        if (!normal.files.length&&!high.files.length) fail('请先选择普通或高清旗帜。');
        const files=new Map();
        if (normal.files.length) files.set(paths.normal,await globalCivFilePNG(normal.files[0],27,18));
        if (high.files.length) files.set(paths.high,await globalCivFilePNG(high.files[0],68,44));
        await globalWriteMany(files);
        await showSaved();
      }));
      if (!catalog.layouts.length) {
        el('p',actionBody,'载入游戏 game/flags_editor 目录后可使用原版分区和图形。');
        return;
      }
      const saved=paths.design&&d.readFlag(await globalRead(paths.design));
      const art=saved||{division:0,colors:[],overlays:[]};
      const originalLayers=el('div',actionBody);
      el('p',originalLayers,'旗帜设计草稿');
      const display=canvasFor(originalLayers,'旗帜设计草稿',68,44,204);
      const division=select(originalLayers,'原版旗帜分区',catalog.layouts.map(item=>[String(item.id),item.name]));
      division.value=String(art.division);
      const colors=el('div',originalLayers), overlays=el('div',originalLayers);
      let previewRevision=0;
      const show=async()=>{
        const next=++previewRevision;
        try {
          const copy=document.createElement('canvas');copy.width=68;copy.height=44;
          const plan=JSON.parse(JSON.stringify(art));
          await globalCivRenderFlag(copy,plan,catalog);
          if (next===previewRevision) {const ctx=display.getContext('2d');ctx.clearRect(0,0,68,44);ctx.drawImage(copy,0,0);}
        } catch(error) {if(display.isConnected)status.message.textContent=error.message}
      };
      const redraw=()=>{
        colors.replaceChildren();overlays.replaceChildren();
        const layout=catalog.layouts[art.division];
        if (!layout || !Number.isInteger(layout.layers) || layout.layers<1 || layout.layers>32) return;
        const palette=['#d7dbdd','#2554a0','#bc3434'];
        while(art.colors.length<layout.layers) art.colors.push(palette[art.colors.length%palette.length]);
        for (let i=0;i<layout.layers;i++) {
          const pick=globalCivField(colors,'分区颜色 '+(i+1),art.colors[i],'color');
          pick.oninput=()=>{art.colors[i]=pick.value;show()};
        }
        for (const [index,layer] of art.overlays.entries()) {
          const group=el('fieldset',overlays);el('legend',group,'图形 '+(index+1));
          const shape=select(group,'图形编号',catalog.graphics.map(item=>[String(item.id),item.name+' · '+item.id+' · '+item.scale]));
          shape.value=String(layer.id);shape.onchange=()=>{layer.id=Number(shape.value);show()};
          const color=globalCivField(group,'图形颜色',layer.color,'color');
          color.oninput=()=>{layer.color=color.value;show()};
          for (const [field,label,max] of [['x','横坐标',68],['y','纵坐标',44],['width','宽度',136],['height','高度',88]]) {
            const number=globalCivField(group,label,layer[field],'number');
            number.onchange=()=>{
              const value=Number(number.value),size=['width','height'].includes(field);
              if (!Number.isInteger(value)||value<(size?1:-max)||value>max) {number.value=String(layer[field]);return}
              layer[field]=value;show();
            };
          }
          const move=step=>{
            const next=index+step;
            [art.overlays[index],art.overlays[next]]=[art.overlays[next],art.overlays[index]];redraw();
          };
          btn(group,'下移一层',()=>move(-1)).disabled=index===0;
          btn(group,'上移一层',()=>move(1)).disabled=index===art.overlays.length-1;
          btn(group,'删除图形',()=>{art.overlays.splice(index,1);redraw()});
        }
        show();
      };
      division.onchange=()=>{art.division=Number(division.value);redraw()};
      btn(originalLayers,'添加图形',async()=>{
        if (!catalog.graphics.length) {status.message.textContent='图形目录为空。';return}
        const graphic=catalog.graphics[0],path=d.flagRoot+'overlays/'+graphic.name+'.png';
        try {
          const bitmap=await globalCivBitmap(await globalRead(path),path);
          const width=Math.min(136,Math.max(1,Math.trunc(bitmap.width*graphic.scale)));
          const height=Math.min(88,Math.max(1,Math.trunc(bitmap.height*graphic.scale)));
          bitmap.close();
          art.overlays.push({id:graphic.id,x:Math.trunc((68-width)/2),y:Math.trunc((44-height)/2),width,height,color:'#ffffff'});
          redraw();
        } catch(error) {status.message.textContent=error.message}
      });
      btn(originalLayers,'保存旗帜设计',()=>status.save(async()=>{
        const canvas=document.createElement('canvas');canvas.width=68;canvas.height=44;
        await globalCivRenderFlag(canvas,art,catalog);
        const png=await globalCivCanvasBytes(canvas);
        const normal=await globalCivFilePNG(new Blob([png],{type:'image/png'}),27,18);
        const changes=new Map([[paths.normal,normal],[paths.high,png]]);
        if (paths.design) changes.set(paths.design,d.flagData(art));
        await globalWriteMany(changes);
        await showSaved();
      }));
      redraw();
    }
    variant.onchange=()=>changeFlag().catch(error=>{status.message.textContent=error.message});
    await changeFlag();
  }
  choose.onchange=()=>status.replaceBody(draw);
  return status.replaceBody(draw);
}

function globalCivLeaders(panel) {
  const d=globalCivData, status=globalCivActions(panel,'请选择或新建领导人资料。');
  const names=globalFiles(d.leaderRoot).map(path=>path.slice(d.leaderRoot.length))
    .filter(name=>name && name!==d.index && !name.includes('/')).sort();
  const selection=select(panel,'领导人资料',[['','新建领导人'],...names.map(name=>[name,name])]);
  panel.insertBefore(selection.parentElement,status.body);
  async function show(content) {
    const existing=selection.value;
    const raw=existing?await globalRead(d.leaderRoot+existing):null;
    const root=raw?d.readType(raw,['Leader_GameData']):null;
    const person=root&&get(root,'leaderOfCiv');
    const key=globalCivField(content,'领导人文件名',existing);key.readOnly=!!existing;
    const fields={};
    for (const [field,label] of [
      ['sName','领导人姓名'],['sDesc','简介'],['sWiki','百科链接'],
      ['sImage','肖像文件名'],['deputyName','副手姓名'],['deputyImage','副手肖像文件名'],
    ]) fields[field]=globalCivField(content,label,d.getString(person,field),field==='sDesc'?'area':'text');
    const defaults={Day:1,Month:1,Year:1900};
    for (const [field,label] of [['Year','出生年'],['Month','出生月'],['Day','出生日']])
      fields[field]=globalCivField(content,label,person?val(person,field):defaults[field],'number');
    fields.sCivs=globalCivField(content,'任职文明标签（分号分隔）',root?of(root,'sCivs').map(item=>item.s).join(';'):'');
    const bonuses=el('details',content);el('summary',bonuses,'初始领导人修正');
    for (const [field,label] of d.modifiers) {
      const name='fModifier_'+field;
      fields[name]=globalCivField(bonuses,label,person?d.readFloat(person,name):0,'number');
      fields[name].step='any';
    }
    const portraits=[
      ['sImage',globalCivField(content,'导入肖像 PNG','','file')],
      ['deputyImage',globalCivField(content,'导入副手肖像 PNG','','file')],
    ];
    for (const [field,loader] of portraits) {
      loader.accept='image/*';
      const path=d.getString(person,field);
      if (!path) continue;
      const source=await globalRead(d.portraitRoot+path);
      if (source) {
        const bitmap=await globalCivBitmap(source,path);
        const canvas=el('canvas',content);
        const scale=Math.min(1,100/Math.max(bitmap.width,bitmap.height));
        canvas.width=Math.max(1,Math.round(bitmap.width*scale));canvas.height=Math.max(1,Math.round(bitmap.height*scale));
        try {canvas.getContext('2d').drawImage(bitmap,0,0,canvas.width,canvas.height)} finally {bitmap.close()}
      }
    }
    btn(content,'保存领导人',()=>status.save(async()=>{
      const name=d.fileName(key.value.trim());
      const path=d.leaderRoot+name;
      if (!existing && globalFiles(d.leaderRoot).includes(path)) fail('领导人文件名已存在。');
      const changes=new Map();
      const values=Object.fromEntries(Object.entries(fields).map(([k,v])=>[k,v.value]));
      for (const [field,loader] of portraits) if (loader.files.length) {
        const candidate=values[field].trim()||name+(field==='deputyImage'?'-deputy':'')+'.png';
        if (!/\.png$/i.test(candidate)) fail('导入的肖像文件请使用 .png 名称。');
        const target=d.portraitRoot+d.fileName(candidate);
        if (changes.has(target)) fail('领导人与副手肖像应使用不同的文件名。');
        if (globalFiles(d.portraitRoot).includes(target) && d.getString(person,field)!==candidate)
          fail('肖像文件名已被使用，请选择其他名称。');
        values[field]=candidate;
        changes.set(target,await globalCivFilePNG(loader.files[0]));
      }
      changes.set(path,d.leaderData(await globalRead(path),name,values));
      const indexPath=d.leaderRoot+d.index, original=await globalRead(indexPath);
      if (!existing && !original) fail('新建领导人前请先载入游戏 leaders/Age_of_Civilizations 名册。');
      const before=d.text(original), after=d.includeIndex(before,name);
      if (before!==after) changes.set(indexPath,d.utf8(after));
      await globalWriteMany(changes);
      if (!existing) selection.add(new Option(name,name));
      selection.value=name;
      await status.replaceBody(show);
    }));
  }
  selection.onchange=()=>status.replaceBody(show);
  return status.replaceBody(show);
}

function globalCivilizations(panel,section) {
  if (section==='文明') return globalCivCivilizations(panel);
  if (section==='旗帜') return globalCivFlags(panel);
  if (section==='领导人') return globalCivLeaders(panel);
}
