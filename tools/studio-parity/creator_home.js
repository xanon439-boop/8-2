// Project actions share the editors' existing file pickers and save lifecycle.
function creatorShowEditor() {
  $('creator-start').hidden=true;
}
function creatorRender() {
  if (name) creatorShowEditor();
  else if (ready && !$('creator-start').dataset.visited) $('creator-start').hidden=false;
}
function creatorAvailable() {
  return ready && !busy && !openOwner && !exportOwner && !activeDialog();
}
function creatorOpenTool(action) {
  if (!creatorAvailable()) return;
  const home=$('creator-start'), origin=tab;
  const fromHome=!home.hidden;
  if (fromHome) {
    home.dataset.visited='1';
    creatorShowEditor();
  }
  function returnHome() {
    const dialog=activeDialog();
    if (dialog) {
      dialog.addEventListener('close',returnHome,{once:true});
      return;
    }
    const work=api(tab).snapshot();
    if (name || workbench.projects.current() || work.scope || work.e || work.df || work.de) return;
    delete home.dataset.visited;
    if (tab!==origin) go(origin);
    creatorRender();
  }
  try { return action(); }
  finally { if (fromHome) returnHome(); }
}
function creatorDialog(title) {
  const dialog=uiDialog(title);
  dialog.className='creator-dialog';
  return dialog;
}
function creatorText(parent, text, tag='p') {
  const child=document.createElement(tag);
  child.textContent=text;
  parent.append(child);
  return child;
}
function creatorClose(dialog) {
  const actions=document.createElement('div');
  actions.className='creator-dialog-actions';
  dialog.append(actions);
  return button(actions,'关闭',()=>dialog.close());
}
function creatorConfirm(heading, message, onConfirm) {
  const dialog=creatorDialog(heading);
  creatorText(dialog,message);
  const status=creatorText(dialog,'');
  status.className='creator-status';
  status.setAttribute('role','status');
  const actions=document.createElement('div');
  actions.className='creator-dialog-actions';
  dialog.append(actions);
  const ok=button(actions,'确认删除',async()=>{
    ok.disabled=cancel.disabled=true;
    try {
      await onConfirm();
      if (dialog.open) dialog.close();
    } catch(error) {
      status.textContent=error.message;
      ok.disabled=cancel.disabled=false;
    }
  });
  ok.className='creator-danger';
  const cancel=button(actions,'取消',()=>dialog.close());
  return dialog;
}
function creatorOpenSection(section) {
  return creatorOpenTool(()=>{
    go('events');
    return api('events').scenarioEditor(section);
  });
}
function creatorFile(dialog, caption, action) {
  const label=creatorText(dialog,caption,'label');
  label.className='creator-file';
  const picker=document.createElement('input');
  picker.type='file';picker.accept='.zip,application/zip';picker.setAttribute('aria-label',caption);
  label.append(picker);
  const status=creatorText(dialog,'');status.setAttribute('role','status');
  picker.onchange=async()=>{
    const file=picker.files[0];
    if (!file) return;
    picker.disabled=true;
    status.textContent='正在读取 '+file.name+'…';
    try { await action(file,dialog); }
    catch(error) { status.textContent=error.message; }
    finally { picker.disabled=false;picker.value=''; }
  };
}
function creatorChooseSource(mode) {
  if (!creatorAvailable()) return;
  const dialog=creatorDialog(mode==='copy'?'从现有剧本复制':'从空白开始');
  creatorText(dialog,mode==='copy'?'选择要复制的完整剧本。新项目可以单独编辑。':'选择与目标地图配套的完整剧本，使用它的省份编号和开局日期。');
  const useSource=()=>{
    dialog.close();go('events');api('events').newScenario(mode);
  };
  const scope=api('events').snapshot().scope;
  if (scope && api('events').hasScenarioFiles()) {
    button(dialog,'使用当前剧本 · '+scope.map+' / '+scope.tag,useSource).className='creator-primary';
  }
  creatorFile(dialog,'选择完整剧本 ZIP',async file=>{
    if (await open(file,true) && dialog.open) useSource();
  });
  creatorClose(dialog);
}
function creatorContinue() {
  if (!creatorAvailable()) return;
  const dialog=creatorDialog('项目');
  const summary=creatorText(dialog,'正在读取最近项目…');
  const rows=document.createElement('div');dialog.append(rows);
  async function show() {
    const {currentId,projects,storageError}=await workbench.projects.list();
    if (!dialog.open) return;
    rows.replaceChildren();
    summary.textContent=storageError || (projects.length?'最近项目':'打开一份完整剧本 ZIP 即可继续制作。');
    for (const project of projects) {
      const row=document.createElement('div');row.className='creator-project-row';rows.append(row);
      const current=project.id===currentId;
      const title=[project.map,project.tag].filter(Boolean).join(' / ')||project.name||'项目草稿';
      const label=(current?'当前 · ':'')+title;
      const pick=button(row,label,async()=>{
        await workbench.projects.activate(project.id);
        if (dialog.open) {dialog.close();creatorOpenSection('剧本设置');}
      });
      const changedAt=new Date(project.time).toLocaleString([], {month:'numeric',day:'numeric',hour:'2-digit',minute:'2-digit'});
      const extra=creatorText(pick,[project.sourceName,changedAt].filter(Boolean).join(' · '),'small');
      extra.className='creator-project-source';
      if (projects.filter(other=>other.map===project.map && other.tag===project.tag).length>1) {
        extra.append(' · '+project.id.slice(-6));
      }
      if (!project.sourceLinked) creatorFile(row,'重新关联原包',async file=>{
        await workbench.projects.relink(project.id,file);
        await show();
      });
      const del=button(row,'删除',()=>{
        creatorConfirm('删除草稿','删除草稿「'+title+'」？原始 ZIP 不受影响。',async()=>{
          const wasCurrent=project.id===currentId;
          await workbench.projects.remove(project.id);
          if (wasCurrent) {
            if (dialog.open) dialog.close();
            delete $('creator-start').dataset.visited;
            creatorRender();
          } else {
            await show();
          }
        });
      });
      del.className='creator-project-delete';
    }
  }
  show().catch(error=>{summary.textContent=error.message;});
  creatorFile(dialog,'打开剧本 ZIP',async file=>{
    if (await open(file,true) && dialog.open) dialog.close();
  });
  for (const [caption,mode] of [['从现有剧本复制','copy'],['从空白开始','new']]) {
    button(dialog,caption,()=>{dialog.close();creatorChooseSource(mode);});
  }
  creatorClose(dialog);
}
function creatorHelp() {
  if (!creatorAvailable()) return;
  const dialog=creatorDialog('操作帮助');
  for (const [heading, text] of [
    ['打开或新建剧本', '点顶栏「项目」或首页按钮，可打开已有剧本 ZIP、从现有剧本复制，或从空白开始新建。'],
    ['在哪里编辑', '顶栏「地图」改省份归属与地形，「国家」改国家与首都，「剧本」进入全部剧本设置与军政外交，「国策」编辑国策画布，「事件」编辑剧本事件。'],
    ['两种导出方式', '点「检查与导出」选择目标：「给游戏导入」生成修改包，在游戏剧本编辑器中导入；「给他人继续制作」导出完整剧本 ZIP，可在制作台直接打开。'],
    ['草稿与备份', '草稿保存在本机，重开页面可继续制作；卸载应用或清理数据前请先导出。'],
  ]) {
    creatorText(dialog,heading,'h3');
    creatorText(dialog,text);
  }
  creatorClose(dialog);
}
function creatorMore() {
  if (!creatorAvailable()) return;
  const dialog=creatorDialog('更多工具');
  for (const id of ['creator-projects','creator-map','creator-country','full-editor','global-editor','library','audit']) {
    const item=$(id);
    button(dialog,item.title||item.textContent,()=>{dialog.close();item.click();});
  }
  button(dialog,'操作帮助',()=>{dialog.close();creatorHelp();});
  creatorClose(dialog);
}
function creatorPublish() {
  if (!creatorAvailable()) return;
  activeBlur();
  if (tab!=='events') go('events');
  const dialog=creatorDialog('检查与导出');
  const summary=api('events').creatorChangeSummary();
  creatorText(dialog,summary.scope?summary.scope.map+' / '+summary.scope.tag:'独立编辑文件','h3');
  if (summary.details) creatorText(dialog,summary.details);
  const plan=api('events').derivedPublishPlan();
  let destination;
  if (plan) {
    const field=creatorText(dialog,'游戏中的目标 ','label');
    destination=document.createElement('select');
    destination.setAttribute('aria-label','游戏中的目标');field.append(destination);
    if (plan.mode!=='existing-only') destination.add(new Option('首次创建 · 从 '+plan.sourceTag+' 建立 '+plan.tag,'create'));
    destination.add(new Option('更新游戏中已有的 '+plan.tag,'update'));
    const note=creatorText(dialog,'');
    const explain=()=>{
      note.textContent=destination.value==='create'
        ? '在游戏里先选 '+plan.sourceTag+'。导入后将创建 '+plan.tag+'。'
        : (plan.mode==='existing-only'?'首次创建副本需要关联原模板。':'')+
          '在游戏里先选 '+plan.tag+'。更新会核对原文件；如游戏已重新保存，请以游戏最新导出的完整 ZIP 为底稿。';
    };
    destination.onchange=explain;explain();
    if (plan.warning) creatorText(dialog,plan.warning);
  }
  for (const [label,target,description] of [
    ['给游戏导入','game','在游戏的剧本编辑器中导入此次修改。'],
    ['给他人继续制作','full','导出完整剧本 ZIP，另一位作者可在制作台直接打开。'],
  ]) {
    const item=button(dialog,label,()=>{
      dialog.close();
      if (target==='game' && destination?.value==='update') {
        workbench.creatorChecks.open(frames.events.contentWindow,{export:true,target,copy:{mode:'update-existing'}});
      } else inspect(true,target);
    });
    item.disabled=target==='full'&&!summary.complete;
    creatorText(dialog,description);
  }
  if (!summary.complete) creatorText(dialog,'完整导出需要完整剧本原包，可在「项目」中打开或重新关联。');
  let inheritedCount=0;
  try { inheritedCount=workbench.creatorChecks.collect().inherited.length; } catch {}
  if (inheritedCount>0) {
    const hint=creatorText(dialog,'模板自带 '+inheritedCount+' 条旧提示，可在『检查引用』查看','small');
    hint.className='creator-inherited-hint';
  }
  button(dialog,'查看检查结果',()=>{dialog.close();inspect();});
  creatorClose(dialog);
}
$('creator-projects').onclick=creatorContinue;
$('creator-more').onclick=creatorMore;
$('creator-map').onclick=()=>creatorOpenSection('省份与地图');
$('creator-country').onclick=()=>creatorOpenSection('国家与首都');
$('start-continue').onclick=creatorContinue;
$('start-copy').onclick=()=>creatorChooseSource('copy');
$('start-blank').onclick=()=>creatorChooseSource('new');
$('start-help').onclick=creatorHelp;
for (const id of ['full-editor','global-editor','library']) {
  const item=$(id), open=item.onclick;
  item.onclick=event=>creatorOpenTool(()=>open.call(item,event));
}
document.addEventListener('click',event=>{
  if (event.target.closest('header button:not(#creator-projects):not(#creator-more)') && !activeDialog() && ready) {
    $('creator-start').dataset.visited='1';
  }
},true);
