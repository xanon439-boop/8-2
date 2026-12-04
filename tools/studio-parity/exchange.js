function studioMappedName(doc, target) {
  const suffix=studioSuffix(doc.name,doc.scenario);
  if (suffix===undefined) throw Error('剧本分片的名称与来源不符 · '+doc.name);
  return studioName(suffix,target);
}
function studioCountryBatch(selected) {
  const main=studioDoc('');
  if (!main?.countrySlots) return null;
  const required=new Set(['',...(main.countryRequired||[])]);
  const present=new Set(selected.map(row=>row.k==='F'?'_FOCUSES.json':row.k==='E'?'events/_E':studioSuffix(row.doc.name,row.doc.scenario)));
  if (![...present].some(s=>required.has(s))) return null;
  const missing=[...required].filter(s=>{
    const doc=studioDoc(s);
    return doc && (s==='' || !sameBytes(doc.bytes,doc.saved)) && !present.has(s);
  });
  if (missing.length) throw Error('国家编号已变动，请一并勾选 '+missing.map(s=>studioName(s,projectScope.tag)).join('、'));
  return main.countrySlots;
}
async function studioBaselines(zip,selected,map,tag,copy) {
  const slots=studioCountryBatch(selected);
  if (!copy && !slots && !selected.some(r=>r.doc && !r.doc.original)) {
    return addBaselines(zip,selected,map,tag);
  }
  const files={};
  for (const row of selected) {
    const model=row.k==='E'?M:F;
    const source=row.doc ? row.doc.original : baselineKinds[row.k]==='original'?originals.get(model):null;
    const trusted=row.doc || baselineKinds[row.k]==='new' || baselineKinds[row.k]==='original';
    if (!trusted && (copy || slots)) throw Error('缺少文件来源，请重新打开游戏导出的完整剧本 · '+row.path);
    if (!trusted) continue;
    if (source) {
      if (!globalThis.crypto?.subtle) throw Error('当前 WebView 不支持文件校验。请更新 Android System WebView 后再导出。');
      const sum=new Uint8Array(await crypto.subtle.digest('SHA-256',source));
      files[row.path]=Array.from(sum,b=>b.toString(16).padStart(2,'0')).join('');
    } else files[row.path]=null;
  }
  const result=copy?{version:2,map,sourceTag:copy.sourceTag,tag,mode:'copy',files}:{version:1,map,tag,files};
  if (slots) result.countrySlots=slots;
  zip.file('studio-base.json',JSON.stringify(result,null,2));
}
