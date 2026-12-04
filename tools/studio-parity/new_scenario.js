function studioNewScenario(){
  if(!projectScope||!studioDoc('')||!studioDoc('_PD'))throw Error('请先打开同一地图的完整剧本作为地图模板');
  const template={map:projectScope.map,tag:projectScope.tag};
  const owners=of(studioGraph('_PD').root,'lProvinceOwners');
  const layout=get(studioGraph('').root,'depositsMapKey')?.s?.split('|')[0];
  const dialog=popupStudio('新建空白剧本');
  const tag=input(dialog,'新剧本目录名','',null);
  const title=input(dialog,'剧本名称','',null);
  const civ=input(dialog,'第一个国家的标签','',null);
  const suggestions=new Set();
  const list=el('datalist',dialog);
  list.id='studio-new-country-tags';civ.setAttribute('list',list.id);
  for(const path of ['game/civilizations/Age_of_Civilizations','game/civilizations_editor/Age_of_Civilizations']){
    const content=studioReference(path);
    if(!content)continue;
    for(const item of new TextDecoder('utf-8').decode(content).split(';').map(value=>value.trim())){
      if(item&&safePart(item)&&!suggestions.has(item)){
        suggestions.add(item);el('option',list).value=item;
      }
    }
  }
  const capital=input(dialog,'首都省份编号','',null);
  capital.type='number';capital.min='0';capital.max=String(owners.length-1);capital.step='1';
  btn(dialog,'在图上选择首都',()=>showMap(capital,false));
  const author=input(dialog,'作者（可选）','',null);
  el('p',dialog,'地图模板只用于核对省份编号和初始日期。新剧本除首都外均为中立地块。导回游戏时，请保持选中该模板。');
  const notice=el('output',dialog);
  const send=btn(dialog,'导出新建剧本包',async()=>{
    if(send.disabled)return;
    try{
      if(!projectScope||projectScope.map!==template.map||projectScope.tag!==template.tag)throw Error('地图模板已切换，请重新打开新建窗口');
      const id=Number(capital.value);
      const label=tag.value.trim(),name=title.value.trim(),nation=civ.value.trim();
      if(!safePart(label)||label===template.tag)throw Error('请输入与模板不同的有效剧本目录名');
      if(!name||[name,nation,author.value].some(value=>value.length>256))throw Error('请填写名称，名称、国家和作者最多256字');
      if(!safePart(nation))throw Error('请填写游戏中已有的国家标签');
      if(!capital.value.trim()||!Number.isInteger(id)||id<0||id>=owners.length)throw Error('请选择地图中的首都省份');
      const data={version:2,mode:'new',map:template.map,sourceTag:template.tag,tag:label,files:{},
        scenario:{name,civ:nation,capital:id,author:author.value.trim(),provinces:owners.length,...(layout?{layout}:{})}};
      const zip=new JSZip();zip.file('studio-base.json',JSON.stringify(data,null,2));
      send.disabled=true;
      const blob=await zip.generateAsync({type:'blob',compression:'DEFLATE'});
      await globalDeliver(blob,label+'-new.zip',notice,dialog);
    }catch(error){notice.textContent=error.message;}
    finally{send.disabled=false;}
  });
  return dialog;
}
window.studioNewScenario=studioNewScenario;
