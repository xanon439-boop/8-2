function globalArchiveScenarios(source=studioGlobal) {
  const groups=new Map();
  if (!source.archive) return [];
  for (const [name,entry] of source.archive.entries) {
    if (name.endsWith('/')) continue;
    const path=globalWorkspacePath(name,source.prefix,source.bareMap);
    const match=path?.match(/^map\/([^/]+)\/scenarios\/([^/]+)\/(.+)$/);
    if (!match) continue;
    const [,map,tag,relative]=match;
    if (!safePart(map)||!safePart(tag)||relative.split('/').some(part=>part.startsWith('.')||
       part.toLowerCase().endsWith('.idx')||part.toLowerCase()==='saves')) continue;
    const key=map+'/'+tag;
    if (!groups.has(key)) groups.set(key,{key,map,tag,files:new Map()});
    groups.get(key).files.set(relative,entry);
  }
  return [...groups.values()].filter(({files,tag})=>files.has(tag)&&files.has(tag+'_PD'))
    .sort((a,b)=>a.key.localeCompare(b.key));
}

async function globalScenarioFile(scenario) {
  const archive=studioGlobal.archive, token=studioGlobal.token;
  const prefix='assets/map/'+scenario.map+'/scenarios/'+scenario.tag+'/';
  const root='map/'+scenario.map+'/scenarios/'+scenario.tag+'/';
  async function* entries() {
    for (const [relative,entry] of scenario.files) {
      const edited=studioGlobal.edits.get(root+relative);
      if (edited) yield await studioZip.replacement(prefix+relative,edited.bytes,entry.method!==0,entry);
      else yield {...entry,name:prefix+relative,data:await studioZip.packed(archive,entry)};
    }
  }
  const data=await studioZip.write(entries(),false);
  if (archive!==studioGlobal.archive||token!==studioGlobal.token) throw Error('全局资源已变更，请重新选择剧本');
  return new File([data],scenario.tag+'.zip',{type:'application/zip'});
}

function studioOpenGlobal(section = '资源与修改') {
  if (typeof studioInstallBackHook === 'function') studioInstallBackHook();
  if (document.querySelector('dialog[open]')) return;
  const sections = [
    ['资源与修改', null],
    ['文明', globalCivilizations], ['旗帜', globalCivilizations], ['领导人', globalCivilizations],
    ['游戏规则与预设', globalPresets],
    ['地图与省界', globalMap],
    ['地图工具', globalMapTools],
    ['城市与港口', globalMapSets],
    ['地图分组', globalMapSets]
  ];
  const dialog = el('dialog', document.body);
  dialog.className = 'studio-parity';
  dialog.dataset.editorKind = 'global';
  dialog.dataset.studioGlobalEnhanced = '1';
  const sectionHistory = [];
  const MAX_HISTORY = 20;
  let steppingBack = false;
  dialog.addEventListener('close', () => {
    dialog.remove();
    try { parent?.creatorSyncHeaderState?.(); } catch {}
  }, {once: true});
  const header = el('div', dialog);
  header.className = 'studio-head';
  const backBtn = btn(header, '‹ 返回', () => stepBack());
  backBtn.className = 'studio-back';
  backBtn.setAttribute('aria-label', '返回');
  const syncBackBtn = () => {
    backBtn.title = sectionHistory.length ? '返回上一分区' : '返回并关闭全局编辑器';
  };
  syncBackBtn();
  const titleBox = el('div', header);
  titleBox.className = 'studio-head-title';
  const titleMain = el('div', titleBox);
  titleMain.className = 'studio-head-main';
  el('strong', titleMain, '全局编辑器');
  const source = el('span', titleMain);
  source.className = 'studio-head-scope';
  const headActions = el('div', header);
  headActions.className = 'studio-head-actions';
  const body = el('div', dialog);
  body.className = 'studio-body';
  const navigation = el('nav', body);
  navigation.setAttribute('aria-label', '全局编辑项目');
  const panel = el('section', body);
  panel.className = 'studio-fields';
  const navCtl = typeof studioAttachNavToggle === 'function'
    ? studioAttachNavToggle(dialog, header, navigation, panel, backBtn)
    : null;
  const footer = el('div', dialog);
  footer.className = 'studio-footer studio-footer-slim';
  const notice = el('output', footer);
  notice.setAttribute('role', 'status');
  const links = new Map();
  const needsResources = name => !['资源与修改','地图工具'].includes(name);
  let loading = true;
  let pending = false;
  let active = section;

  function stepBack() {
    if (!dialog.open) return;
    while (sectionHistory.length) {
      const prev = sectionHistory.pop();
      syncBackBtn();
      const targetBtn = links.get(prev);
      if (targetBtn && !targetBtn.disabled) {
        steppingBack = true;
        try { show(prev); }
        finally { steppingBack = false; }
        return;
      }
    }
    dialog.close();
  }
  dialog.studioBack = stepBack;
  dialog.addEventListener('cancel', event => {
    event.preventDefault();
    stepBack();
  });

  function report(error) {
    notice.textContent = error.message;
  }

  function handle(fn) {
    return async () => {
      if (pending) return;
      pending = true;
      notice.textContent = '';
      summary();
      try { await fn(); }
      catch (error) { report(error); }
      finally { pending = false; summary(); }
    };
  }

  function chooser(parent, label, accept, callback, multiple = false) {
    const file = input(parent, label, '', null, 'file');
    file.accept = accept;
    file.multiple = multiple;
    file.parentElement?.classList?.add('studio-file-pick');
    file.onchange = handle(async () => {
      const selected = Array.from(file.files || []);
      file.value = '';
      if (selected.length) await callback(multiple ? selected : selected[0]);
    });
    return file;
  }

  function summary() {
    source.textContent = studioGlobal.archive
      ? studioGlobal.name + ' · ' + studioGlobal.edits.size + ' 个改动'
      : loading ? '正在恢复全局草稿' : '请选择资源包';
    for (const [name, button] of links) {
      button.disabled = pending || loading || needsResources(name) && !studioGlobal.archive;
    }
    undo.disabled = pending || loading || !studioGlobal.history.length;
    patchExport.disabled = pending || loading || !studioGlobal.edits.size;
    packageExport.disabled = pending || loading || !studioGlobal.archive;
    for (const field of panel.querySelectorAll('input[type="file"][data-global-source]')) field.disabled = pending || loading;
    for (const field of panel.querySelectorAll('input[type="file"][data-global-patch]')) field.disabled = pending || loading || !studioGlobal.archive;
    for (const field of panel.querySelectorAll('[data-global-scenario]')) field.disabled = pending || loading;
  }

  function show(name) {
    const record = sections.find(row => row[0] === name);
    if (!record) throw Error('未知的全局编辑项目');
    if (!steppingBack && dialog.dataset.section && dialog.dataset.section !== name) {
      sectionHistory.push(dialog.dataset.section);
      if (sectionHistory.length > MAX_HISTORY) sectionHistory.shift();
      syncBackBtn();
    }
    active = name;
    dialog.dataset.section = name;
    panel.replaceChildren();
    el('h2', panel, name);
    for (const [item, link] of links) link.setAttribute('aria-current', item === name ? 'page' : 'false');
    if (loading) el('p', panel, '正在读取存储的资源与全局草稿。');
    else if (name === '资源与修改') overview();
    else if (!studioGlobal.archive && needsResources(name)) el('p', panel, '请先在资源与修改中打开游戏 APK 或资源 ZIP。');
    else Promise.resolve().then(() => {
      if (active === name && dialog.isConnected) return record[1](panel, name);
    }).catch(report);
    panel.scrollTop = 0;
    if (navCtl) navCtl.closeDrawer();
    summary();
  }

  function overview() {
    const project = el('fieldset', panel);
    el('legend', project, '游戏资源');
    chooser(project, '打开完整游戏 APK 或资源 ZIP', '', async files => {
      notice.textContent = '正在核对资源档案目录';
      if (await globalLoad(files)) {
        notice.textContent = '已打开 ' + studioGlobal.name;
        show('资源与修改');
      } else notice.textContent = '保留当前资源草稿';
    }, true).dataset.globalSource = '';
    el('small', project, '分卷 ZIP 请同时选择同名的 .z01、.z02 等分卷和最后的 .zip。');
    chooser(project, '导入全局修改包', '.zip,application/zip', async file => {
      const changed = await globalApplyPatch(file);
      notice.textContent = changed ? '已导入全局修改包' : '修改包内容已在当前项目';
      show('资源与修改');
    }).dataset.globalPatch = '';
    if (studioGlobal.archive) {
      el('p', project, globalFiles().length.toLocaleString() + ' 个可读取的资源文件。全局修改和当前资源会保存在此设备的草稿中。');
    }
    el('p', project, '编辑完整游戏 APK 时，请使用已替换成随包 DEX 的游戏 APK。');
    if (studioGlobal.apk) el('p', project, '重打包结果为未签名 APK。须用原签名签署后才可覆盖安装。');
    const scenarios=globalArchiveScenarios();
    if (scenarios.length) {
      const box=el('fieldset',panel);
      el('legend',box,'资源包内的剧本');
      const chooser=select(box,'选择剧本',scenarios.map(scenario=>[scenario.key,scenario.key]));
      chooser.dataset.globalScenario='';
      const edit=btn(box,'编辑此剧本',handle(async()=>{
        const scenario=scenarios.find(row=>row.key===chooser.value);
        if(!scenario)throw Error('请选择要编辑的剧本');
        notice.textContent='正在读取 '+scenario.key;
        const bundle=await globalScenarioFile(scenario);
        if (!dialog.open) return;
        if (await projectHost.openGlobalScenario(window,bundle)) {
          dialog.close();
          studioOpen();
        } else notice.textContent='保留当前剧本草稿';
      }));
      edit.dataset.globalScenario='';
    }
    const review = el('section', panel);
    el('h3', review, '修改明细');
    if (!studioGlobal.edits.size) {
      el('p', review, '当前没有全局文件改动。');
      return;
    }
    const filter = input(review, '筛选已改文件', '', null, 'search');
    const tableWrap = el('div', review);
    tableWrap.className = 'studio-table-wrap';
    const table = el('table', tableWrap);
    const head = el('tr', el('thead', table));
    for (const label of ['操作', '相对路径', '新文件大小']) el('th', head, label);
    const entries = el('tbody', table);
    const update = () => {
      entries.replaceChildren();
      const needle = filter.value.trim().toLowerCase();
      const rows = [...studioGlobal.edits].filter(([path]) => path.toLowerCase().includes(needle)).sort(([a], [b]) => a.localeCompare(b));
      for (const [path, edit] of rows) {
        const row = el('tr', entries);
        el('td', row, edit.bytes === null ? '删除' : edit.base === null ? '新增' : '替换');
        el('td', row, path);
        el('td', row, edit.bytes ? edit.bytes.length.toLocaleString() + ' 字节' : '—');
      }
    };
    filter.oninput = update;
    update();
  }

  for (const [name] of sections) links.set(name, btn(navigation, name, () => show(name)));
  const undo = btn(headActions, '撤销', handle(async () => {
    notice.textContent = await globalUndo() ? '已撤销上次全局修改' : '没有可撤销的修改';
    show(active);
  }));
  undo.setAttribute('aria-label', '撤销上次修改');
  undo.title = '撤销上次修改';
  const patchExport = btn(headActions, '导出修改包', handle(async () => {
    const kind=studioExportKinds.globalChanges;
    notice.textContent = '正在整理修改包'+studioExportLimitText(kind);
    const stem = studioGlobal.name.replace(/\.(apk|zip)$/i, '');
    await globalDeliver(await globalPatch(), stem + '_全局修改.zip', notice, dialog, kind);
  }));
  patchExport.setAttribute('aria-label', '导出全局修改包');
  patchExport.title = '导出全局修改包';
  const packageExport = btn(headActions, '重打包', handle(async () => {
    const kind=studioExportKinds.rebuiltResources;
    notice.textContent = '正在重打包游戏资源'+studioExportLimitText(kind);
    const stem = studioGlobal.name.replace(/\.(apk|zip)$/i, '');
    await globalDeliver(await globalRebuild(), stem + (studioGlobal.apk ? '-global-unsigned.apk' : '-global-resources.zip'), notice, dialog, kind);
  }));
  packageExport.className = 'studio-primary-action';
  packageExport.setAttribute('aria-label', '导出重打包资源');
  packageExport.title = '导出重打包资源';
  const updated = () => { if (active === '资源与修改' && !pending) show(active); else summary(); };
  document.addEventListener('global-editor-changed', updated);
  dialog.addEventListener('close', () => document.removeEventListener('global-editor-changed', updated), {once: true});
  dialog.showModal();
  try { parent?.creatorSyncHeaderState?.(); } catch {}
  if (navCtl) navCtl.sync();
  show(active);
  globalReady().catch(report).finally(() => {
    loading = false;
    if (dialog.isConnected) show(active);
  });
}
projectAPI.globalEditor = studioOpenGlobal;
