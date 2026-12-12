// Project actions share the editors' existing file pickers and save lifecycle.
let creatorSuppressLanding = false;
let creatorLandingScheduled = false;

function creatorCloseHostDialogs() {
  for (const open of document.querySelectorAll('dialog[open]')) open.close();
}

function creatorSyncHeaderState() {
  const homeVisible = !$('creator-start').hidden;
  const mapOpen = !!(ready && api('events')?.isMapWorkspaceOpen?.());
  const parity = ready ? frames.events?.contentDocument?.querySelector?.('dialog.studio-parity[open]') : null;
  const scenarioOpen = parity?.dataset?.editorKind === 'scenario';
  const states = {
    'creator-map': !homeVisible && !scenarioOpen && mapOpen,
    'full-editor': !homeVisible && scenarioOpen,
    'focus': !homeVisible && !scenarioOpen && !mapOpen && tab === 'focus',
    'events': !homeVisible && !scenarioOpen && !mapOpen && tab === 'events',
  };
  for (const [id, active] of Object.entries(states)) {
    const el = $(id);
    if (el) el.setAttribute('aria-pressed', active ? 'true' : 'false');
  }
}
window.creatorSyncHeaderState = creatorSyncHeaderState;

function creatorShowEditor() {
  $('creator-start').hidden = true;
  creatorSyncHeaderState();
}

async function creatorSyncHome() {
  const primary = $('start-continue');
  if (!primary) return;
  let projects = [];
  try {
    if (window.workbench?.projects?.list) {
      ({ projects = [] } = await workbench.projects.list());
    }
  } catch {}
  if (!projects.length) {
    primary.textContent = '打开剧本 ZIP';
    primary.dataset.homeMode = 'open';
    primary.title = '直接选择本地完整剧本 ZIP 开始制作';
  } else {
    const latest = projects[0];
    const title = [latest.map, latest.tag].filter(Boolean).join(' / ') || latest.name || '最近草稿';
    primary.textContent = '继续制作 · ' + title;
    primary.dataset.homeMode = 'continue';
    primary.title = '打开最近项目列表或继续上次草稿';
  }
}

function creatorRender() {
  if (name) {
    creatorShowEditor();
  } else if (ready && !$('creator-start').dataset.visited) {
    $('creator-start').hidden = false;
    creatorSyncHome();
  }
  creatorSyncHeaderState();
}

function creatorAvailable() {
  return ready && !busy && !openOwner && !exportOwner && !activeDialog();
}

function creatorOpenTool(action) {
  if (!creatorAvailable()) return;
  creatorLandingScheduled = false;
  const home = $('creator-start'), origin = tab;
  const fromHome = !home.hidden;
  if (fromHome) {
    home.dataset.visited = '1';
    creatorShowEditor();
  }
  function returnHome() {
    const dialog = activeDialog();
    if (dialog) {
      dialog.addEventListener('close', returnHome, { once: true });
      return;
    }
    const work = api(tab).snapshot();
    if (name || workbench.projects.current() || work.scope || work.e || work.df || work.de) {
      creatorSyncHeaderState();
      return;
    }
    delete home.dataset.visited;
    if (tab !== origin) go(origin);
    creatorRender();
  }
  try { return action(); }
  finally { if (fromHome) returnHome(); }
}

function creatorDialog(title) {
  creatorCloseHostDialogs();
  const dialog = uiDialog(title);
  dialog.className = 'creator-dialog';
  return dialog;
}

function creatorText(parent, text, tag = 'p') {
  const child = document.createElement(tag);
  child.textContent = text;
  parent.append(child);
  return child;
}

function creatorClose(dialog) {
  const actions = document.createElement('div');
  actions.className = 'creator-dialog-actions';
  dialog.append(actions);
  return button(actions, '关闭', () => dialog.close());
}

function creatorEmptyScenarioDialog(title, message) {
  const dialog = creatorDialog(title);
  creatorText(dialog, message);
  const actions = document.createElement('div');
  actions.className = 'creator-empty-actions';
  dialog.append(actions);
  button(actions, '打开剧本 ZIP', () => {
    dialog.close();
    $('open').click();
  }).className = 'creator-primary';
  button(actions, '最近项目', () => {
    dialog.close();
    creatorContinue();
  });
  creatorClose(dialog);
  return dialog;
}

function creatorConfirm(heading, message, onConfirm, onCancel) {
  const dialog = creatorDialog(heading);
  let confirmed = false;
  creatorText(dialog, message);
  const status = creatorText(dialog, '');
  status.className = 'creator-status';
  status.setAttribute('role', 'status');
  const actions = document.createElement('div');
  actions.className = 'creator-dialog-actions';
  dialog.append(actions);
  const ok = button(actions, '确认删除', async () => {
    ok.disabled = cancel.disabled = true;
    try {
      confirmed = true;
      await onConfirm();
      if (dialog.open) dialog.close();
    } catch (error) {
      confirmed = false;
      status.textContent = error.message;
      ok.disabled = cancel.disabled = false;
    }
  });
  ok.className = 'creator-danger';
  const cancel = button(actions, '取消', () => dialog.close());
  if (typeof onCancel === 'function') {
    dialog.addEventListener('close', () => {
      if (!confirmed) queueMicrotask(onCancel);
    }, { once: true });
  }
  return dialog;
}

function creatorOpenSection(section) {
  return creatorOpenTool(() => {
    go('events');
    return api('events').scenarioEditor(section);
  });
}

function creatorFile(dialog, caption, action) {
  const label = creatorText(dialog, caption, 'label');
  label.className = 'creator-file';
  const picker = document.createElement('input');
  picker.type = 'file'; picker.accept = '.zip,application/zip'; picker.setAttribute('aria-label', caption);
  label.append(picker);
  const status = creatorText(dialog, ''); status.setAttribute('role', 'status');
  picker.onchange = async () => {
    const file = picker.files[0];
    if (!file) return;
    picker.disabled = true;
    status.textContent = '正在读取 ' + file.name + '…';
    try { await action(file, dialog); }
    catch (error) { status.textContent = error.message; }
    finally { picker.disabled = false; picker.value = ''; }
  };
}

function creatorChooseSource(mode) {
  if (!creatorAvailable()) return;
  const dialog = creatorDialog(mode === 'copy' ? '从现有剧本复制' : '从空白开始');
  creatorText(dialog, mode === 'copy'
    ? '选择要复制的完整剧本。新项目可以单独编辑，不会改动原剧本。'
    : '选择与目标地图配套的完整剧本作为底稿，复用它的省份编号与开局日期。');
  const hint = creatorText(dialog, '提示：完整剧本 ZIP 可在游戏剧本编辑器中导出，或直接使用下载的剧本压缩包。', 'small');
  hint.className = 'creator-inherited-hint';
  const useSource = () => {
    dialog.close();
    if (api('events')?.isMapWorkspaceOpen?.()) api('events').closeMapWorkspace(false);
    go('events');
    api('events').newScenario(mode);
  };
  const scope = api('events').snapshot().scope;
  if (scope && api('events').hasScenarioFiles()) {
    button(dialog, '使用当前剧本 · ' + scope.map + ' / ' + scope.tag, useSource).className = 'creator-primary';
  }
  creatorFile(dialog, '选择完整剧本 ZIP', async file => {
    creatorSuppressLanding = true;
    try {
      if (await open(file, true) && dialog.open) useSource();
    } finally {
      creatorSuppressLanding = false;
    }
  });
  creatorClose(dialog);
}

function creatorContinue() {
  if (!creatorAvailable()) return;
  const dialog = creatorDialog('项目');
  const summary = creatorText(dialog, '正在读取最近项目…');
  const rows = document.createElement('div'); dialog.append(rows);
  async function show() {
    const { currentId, projects, storageError } = await workbench.projects.list();
    if (!dialog.open) return;
    rows.replaceChildren();
    summary.textContent = storageError || (projects.length ? '最近项目' : '打开一份完整剧本 ZIP 即可继续制作。');
    for (const project of projects) {
      const row = document.createElement('div'); row.className = 'creator-project-row'; rows.append(row);
      const current = project.id === currentId;
      const title = [project.map, project.tag].filter(Boolean).join(' / ') || project.name || '项目草稿';
      const label = (current ? '当前 · ' : '') + title;
      const pick = button(row, label, async () => {
        await workbench.projects.activate(project.id);
        if (dialog.open) { dialog.close(); creatorOpenSection('剧本设置'); }
      });
      const changedAt = new Date(project.time).toLocaleString([], { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' });
      const extra = creatorText(pick, [project.sourceName, changedAt].filter(Boolean).join(' · '), 'small');
      extra.className = 'creator-project-source';
      if (projects.filter(other => other.map === project.map && other.tag === project.tag).length > 1) {
        extra.append(' · ' + project.id.slice(-6));
      }
      if (!project.sourceLinked) creatorFile(row, '重新关联原包', async file => {
        await workbench.projects.relink(project.id, file);
        await show();
      });
      const del = button(row, '删除', () => {
        creatorConfirm('删除草稿', '删除草稿「' + title + '」？原始 ZIP 不受影响。', async () => {
          const wasCurrent = project.id === currentId;
          await workbench.projects.remove(project.id);
          if (wasCurrent) {
            if (api('events')?.isMapWorkspaceOpen?.()) api('events').closeMapWorkspace(false);
            delete $('creator-start').dataset.visited;
            creatorRender();
          } else {
            queueMicrotask(creatorContinue);
          }
        }, () => creatorContinue());
      });
      del.className = 'creator-project-delete';
    }
  }
  show().catch(error => { summary.textContent = error.message; });
  creatorFile(dialog, '打开剧本 ZIP', async file => {
    if (await open(file, true) && dialog.open) dialog.close();
  });
  for (const [caption, mode] of [['从现有剧本复制', 'copy'], ['从空白开始', 'new']]) {
    button(dialog, caption, () => { dialog.close(); creatorChooseSource(mode); });
  }
  creatorClose(dialog);
}
window.creatorContinue = creatorContinue;

function creatorHelp() {
  if (!creatorAvailable()) return;
  const dialog = creatorDialog('操作帮助');
  for (const [heading, text] of [
    ['打开或新建剧本', '点首页「打开剧本 ZIP」或顶栏「项目」，可打开已有剧本 ZIP、从现有剧本复制，或从空白开始新建。'],
    ['在哪里编辑', '顶栏「地图」进入可视化地图工作台，「剧本」编辑剧本设置、国家与军政外交，「国策」编辑国策画布，「事件」编辑剧本事件，「查找」可全剧本快速搜索定位。'],
    ['两种导出方式', '点「检查与导出」选择目标：「给游戏导入」生成修改包，在游戏剧本编辑器中导入；「给他人继续制作」导出完整剧本 ZIP，可在制作台直接打开。'],
    ['草稿与备份', '草稿保存在本机，重开页面可继续制作；卸载应用或清理数据前请先导出。'],
  ]) {
    creatorText(dialog, heading, 'h3');
    creatorText(dialog, text);
  }
  creatorClose(dialog);
}

function creatorSearch(options = {}) {
  if (!ready || busy || openOwner || exportOwner) return;
  if (!options.allowModal && activeDialog()) return;
  let index;
  try { index = api('events').searchIndex(); }
  catch { index = { hasScenario: false, countries: [], provinces: [], focuses: [], events: [] }; }
  let focuses = index.focuses || [];
  if (tab === 'focus') {
    try {
      const snap = api('focus').snapshot();
      const parsed = typeof snap.f === 'string' ? JSON.parse(snap.f) : snap.f;
      if (parsed?.trees) {
        focuses = [];
        for (const [tree, nodes] of Object.entries(parsed.trees)) {
          if (!Array.isArray(nodes)) continue;
          for (const node of nodes) {
            if (node && typeof node === 'object' && node.id) {
              focuses.push({ kind: 'focus', tree, id: String(node.id), name: node.name ? String(node.name) : '' });
            }
          }
        }
      }
    } catch {}
  }
  const hasScenario = index.hasScenario || !!api(tab).snapshot().scope || focuses.length > 0 || (index.events?.length > 0);
  if (!hasScenario) {
    say('请先打开剧本');
    creatorEmptyScenarioDialog('查找', '请先打开剧本');
    return;
  }
  const items = [];
  for (const c of index.countries || []) {
    const label = (c.name && c.name !== c.tag ? c.name + ' · ' : '') + c.tag + ' #' + c.slot;
    items.push({ ...c, badge: '国家', label, text: (c.name + ' ' + c.tag + ' #' + c.slot + ' ' + c.slot).toLowerCase() });
  }
  for (const f of focuses) {
    const label = (f.name ? f.name + ' · ' : '') + f.id + (f.tree ? ' · ' + f.tree : '');
    items.push({ ...f, badge: '国策', label, text: (f.id + ' ' + f.name + ' ' + f.tree).toLowerCase() });
  }
  for (const e of index.events || []) {
    const label = (e.title ? e.title + ' · ' : '') + e.id;
    items.push({ ...e, badge: '事件', label, text: (e.id + ' ' + e.title).toLowerCase() });
  }
  for (const p of index.provinces || []) {
    const label = (p.name ? p.name + ' ' : '') + '#' + p.id;
    items.push({ ...p, badge: '省份', label, text: (p.name + ' #' + p.id + ' ' + p.id).toLowerCase() });
  }
  const dialog = creatorDialog('查找');
  dialog.dataset.creatorSearch = '1';
  const input = document.createElement('input');
  input.type = 'search';
  input.className = 'creator-search-input';
  input.setAttribute('aria-label', '全局查找');
  input.placeholder = '搜索国家、省份、国策、事件…';
  dialog.append(input);
  const status = creatorText(dialog, '输入名称、标签、编号开始查找。');
  status.className = 'creator-inherited-hint';
  const list = document.createElement('div');
  list.className = 'creator-search-list';
  dialog.append(list);
  function navigate(item) {
    dialog.close();
    if (item.kind === 'country') {
      creatorShowEditor();
      go('events');
      api('events').scenarioEditor('国家与首都', { country: item.slot, reuse: true });
    } else if (item.kind === 'province') {
      creatorShowEditor();
      go('events');
      api('events').scenarioEditor('省份与地图', { province: item.id, reuse: true });
    } else if (item.kind === 'focus') {
      api('events').closeScenarioEditor(() => {
        if (api('events')?.isMapWorkspaceOpen?.()) api('events').closeMapWorkspace(false);
        creatorShowEditor();
        go('focus');
        api('focus').creatorTarget({ tree: item.tree, id: item.id });
      });
    } else if (item.kind === 'event') {
      api('events').closeScenarioEditor(() => {
        if (api('events')?.isMapWorkspaceOpen?.()) api('events').closeMapWorkspace(false);
        creatorShowEditor();
        go('events', { event: item.id });
      });
    }
  }
  function renderResults() {
    const query = input.value.trim().toLowerCase();
    list.replaceChildren();
    if (!query) {
      status.textContent = '输入名称、标签、编号开始查找。';
      return;
    }
    const matched = [];
    let overflow = false;
    for (const item of items) {
      if (!item.text.includes(query)) continue;
      if (matched.length < 50) matched.push(item);
      else { overflow = true; break; }
    }
    if (!matched.length) {
      status.textContent = '没有找到匹配项。';
      return;
    }
    status.textContent = overflow ? '仅显示前 50 条结果，请输入更精确的关键词。' : '找到 ' + matched.length + ' 条结果。';
    for (const item of matched) {
      const row = document.createElement('button');
      row.type = 'button';
      row.className = 'creator-search-row';
      const badge = document.createElement('span');
      badge.className = 'creator-search-tag';
      badge.textContent = item.badge;
      const text = document.createElement('span');
      text.textContent = item.label;
      row.append(badge, text);
      row.onclick = () => navigate(item);
      list.append(row);
    }
  }
  let timer = 0;
  input.addEventListener('input', () => {
    clearTimeout(timer);
    timer = setTimeout(renderResults, 150);
  });
  dialog.addEventListener('close', () => clearTimeout(timer));
  creatorClose(dialog);
  input.focus();
}
window.creatorSearch = creatorSearch;

function creatorIsVisible(el) {
  if (!el || el.hidden) return false;
  const style = getComputedStyle(el);
  return style.display !== 'none' && style.visibility !== 'hidden';
}

function creatorMore() {
  if (!creatorAvailable()) return;
  const dialog = creatorDialog('更多工具');
  for (const id of ['creator-open', 'creator-map', 'global-editor', 'library', 'audit']) {
    const item = $(id);
    if (!item || creatorIsVisible(item)) continue;
    const label = item.title || item.textContent.trim();
    button(dialog, label, () => {
      dialog.close();
      if (id === 'creator-open') $('open').click();
      else item.click();
    });
  }
  button(dialog, '操作帮助', () => { dialog.close(); creatorHelp(); });
  creatorClose(dialog);
}

function creatorPublish() {
  if (!creatorAvailable()) return;
  creatorLandingScheduled = false;
  activeBlur();
  const mapWasOpen = !!api('events')?.isMapWorkspaceOpen?.();
  if (!mapWasOpen && tab !== 'events') go('events');
  const dialog = creatorDialog('检查与导出');
  const summary = api('events').creatorChangeSummary();
  creatorText(dialog, summary.scope ? summary.scope.map + ' / ' + summary.scope.tag : '独立编辑文件', 'h3');
  if (summary.details) creatorText(dialog, summary.details);
  const plan = api('events').derivedPublishPlan();
  let destination;
  if (plan) {
    const field = creatorText(dialog, '游戏中的目标 ', 'label');
    destination = document.createElement('select');
    destination.setAttribute('aria-label', '游戏中的目标'); field.append(destination);
    if (plan.mode !== 'existing-only') destination.add(new Option('首次创建 · 从 ' + plan.sourceTag + ' 建立 ' + plan.tag, 'create'));
    destination.add(new Option('更新游戏中已有的 ' + plan.tag, 'update'));
    const note = creatorText(dialog, '');
    const details = document.createElement('details');
    details.className = 'creator-export-details';
    const detailSummary = document.createElement('summary');
    detailSummary.textContent = '了解更多';
    details.append(detailSummary);
    const detailNote = creatorText(details, '');
    if (plan.warning) creatorText(details, plan.warning);
    const explain = () => {
      const isCreate = destination.value === 'create';
      note.textContent = isCreate
        ? '在游戏里先选 ' + plan.sourceTag + '。导入后将创建 ' + plan.tag + '。'
        : '在游戏里先选 ' + plan.tag + '，导入后将更新该剧本。';
      detailNote.textContent = isCreate
        ? '首次创建会基于原模板 ' + plan.sourceTag + ' 生成新剧本目录 ' + plan.tag + '。'
        : (plan.mode === 'existing-only' ? '首次创建副本需要关联原模板。' : '') +
          '更新会核对原文件；如游戏已重新保存，请以游戏最新导出的完整 ZIP 为底稿。';
    };
    destination.onchange = explain; explain();
    dialog.append(details);
  }
  const cards = document.createElement('div');
  cards.className = 'creator-export-cards';
  dialog.append(cards);
  for (const [label, target, description] of [
    ['给游戏导入', 'game', '国家重排修改包以原剧本为底稿。游戏已导入上一包时，请先从游戏重新导出完整剧本再继续编辑。'],
    ['给他人继续制作', 'full', '发给别人继续改 · 导出完整剧本 ZIP，可在制作台直接打开。'],
  ]) {
    const card = document.createElement('div');
    card.className = 'creator-export-card';
    cards.append(card);
    const item = button(card, label, () => {
      dialog.close();
      if (target === 'game' && destination?.value === 'update') {
        workbench.creatorChecks.open(frames.events.contentWindow, { export: true, target, copy: { mode: 'update-existing' } });
      } else inspect(true, target);
    });
    if (target === 'game') item.className = 'creator-primary';
    item.disabled = target === 'full' && !summary.complete;
    creatorText(card, description);
  }
  if (!summary.complete) creatorText(dialog, '完整导出需要完整剧本原包，可在「项目」中打开或重新关联。');
  let inheritedCount = 0;
  try { inheritedCount = workbench.creatorChecks.collect().inherited.length; } catch {}
  if (inheritedCount > 0) {
    const hint = creatorText(dialog, '模板自带 ' + inheritedCount + ' 条旧提示，可在「剧本检查」查看', 'small');
    hint.className = 'creator-inherited-hint';
  }
  const actions = document.createElement('div');
  actions.className = 'creator-dialog-actions';
  dialog.append(actions);
  button(actions, '查看检查结果', () => { dialog.close(); inspect(); });
  if (api('events').hasScenarioFiles()) {
    button(actions, '另存为新剧本', () => {
      dialog.close();
      if (tab !== 'events') go('events');
      api('events').copyScenarioDialog?.();
    });
  }
  button(actions, '关闭', () => dialog.close());
}

let creatorMapIgnorePop = false;
function creatorOpenMapWorkspace() {
  if (!creatorAvailable()) return;
  creatorLandingScheduled = false;
  if (!api('events').hasScenarioFiles()) {
    say('请先打开剧本');
    creatorEmptyScenarioDialog('地图工作台', '请先打开剧本，才能在地图工作台编辑省份归属与地形。');
    return;
  }
  const originTab = tab;
  if (api('events').isMapWorkspaceOpen?.()) {
    const showingEmpty = !!frames.events?.contentDocument?.querySelector?.('#studio-map-workspace .mw-empty:not([hidden])');
    if (showingEmpty) {
      api('events').closeMapWorkspace(false);
    } else {
      creatorSyncHeaderState();
      return;
    }
  }
  creatorShowEditor();
  if (tab !== 'events') go('events');
  try {
    if (!history.state?.studioMapWorkspace) {
      history.pushState({ studioMapWorkspace: true }, '');
    }
  } catch {}
  api('events').openMapWorkspace({
    onClose(fromPopstate, replacing) {
      if (!fromPopstate && history.state?.studioMapWorkspace) {
        creatorMapIgnorePop = true;
        try { history.back(); } catch { creatorMapIgnorePop = false; }
      }
      if (!replacing && originTab && originTab !== 'events' && tab === 'events') {
        go(originTab);
      }
      creatorSyncHeaderState();
    }
  });
  creatorSyncHeaderState();
}

window.addEventListener('popstate', () => {
  if (creatorMapIgnorePop) {
    creatorMapIgnorePop = false;
    if (api('events').isMapWorkspaceOpen() && !history.state?.studioMapWorkspace) {
      history.pushState({ studioMapWorkspace: true }, '');
    }
    return;
  }
  if (api('events')?.isMapWorkspaceOpen?.()) {
    api('events').closeMapWorkspace(true);
  }
});

const creatorBaseDismiss = window.dismissEditorLayer;
window.dismissEditorLayer = () => {
  if (activeDialog()) return creatorBaseDismiss();
  if (api('events')?.isMapWorkspaceOpen?.()) {
    api('events').closeMapWorkspace(false);
    return true;
  }
  return creatorBaseDismiss();
};

// Wrap renderHead, go, and applyProject to keep header highlights and post-open landing consistent.
const creatorBaseRenderHead = renderHead;
renderHead = function() {
  creatorBaseRenderHead();
  creatorSyncHeaderState();
};

const creatorBaseGo = go;
go = function(next, link = {}) {
  creatorLandingScheduled = false;
  if (next === 'focus' && api('events')?.isMapWorkspaceOpen?.()) {
    api('events').closeMapWorkspace(false);
  }
  const result = creatorBaseGo(next, link);
  creatorSyncHeaderState();
  return result;
};
workbench.go = go;

function creatorScheduleLanding() {
  if (creatorLandingScheduled || creatorSuppressLanding) return;
  creatorLandingScheduled = true;
  const tryLand = () => {
    if (!creatorLandingScheduled) return;
    if (busy) { setTimeout(tryLand, 30); return; }
    creatorLandingScheduled = false;
    if (creatorSuppressLanding || !ready || openOwner || exportOwner || activeDialog()) return;
    if (!api('events')?.hasScenarioFiles?.()) return;
    if (api('events')?.isMapWorkspaceOpen?.()) { creatorSyncHeaderState(); return; }
    creatorOpenMapWorkspace();
  };
  setTimeout(tryLand, 0);
}

const creatorBaseApplyProject = applyProject;
applyProject = function(s, restoring) {
  creatorLandingScheduled = false;
  creatorBaseApplyProject(s, restoring);
  if (!restoring && !creatorSuppressLanding && api('events')?.hasScenarioFiles?.()) {
    creatorScheduleLanding();
  }
  creatorSyncHeaderState();
};

// Configure header layout: remove redundant "国家" button, reorder "地图" before "剧本",
// rename "检查引用" -> "剧本检查", and add persistent "查找" button with icon.
(function creatorInitHeaderAndHome() {
  const countryBtn = $('creator-country');
  if (countryBtn) countryBtn.hidden = true;
  const fullBtn = $('full-editor');
  const mapBtn = $('creator-map');
  if (fullBtn) fullBtn.title = '剧本设置、国家与军政外交';
  if (mapBtn && fullBtn && fullBtn.parentNode) {
    fullBtn.parentNode.insertBefore(mapBtn, fullBtn);
  }
  const auditBtn = $('audit');
  if (auditBtn) {
    auditBtn.textContent = '剧本检查';
    auditBtn.title = '剧本检查';
  }
  const exportBtn = $('export');
  if (exportBtn && !$('creator-search')) {
    const searchBtn = document.createElement('button');
    searchBtn.type = 'button';
    searchBtn.id = 'creator-search';
    searchBtn.title = '全局查找';
    searchBtn.innerHTML = '<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><line x1="20" y1="20" x2="16.65" y2="16.65"/></svg><span>查找</span>';
    searchBtn.onclick = () => creatorSearch();
    exportBtn.parentNode.insertBefore(searchBtn, exportBtn);
    if (typeof studioHeaderControls !== 'undefined' && Array.isArray(studioHeaderControls)) {
      studioHeaderControls.push([searchBtn, null]);
    }
  }
  const startContainer = $('creator-start')?.firstElementChild;
  if (startContainer && !startContainer.querySelector('.creator-home-note')) {
    const note = creatorText(
      startContainer,
      '可直接打开从游戏导出或下载的完整剧本 ZIP；复制现有剧本或从空白新建时，也需要先选择一份同地图的完整剧本作为底稿。'
    );
    note.className = 'creator-home-note';
  }
  const primary = $('start-continue');
  if (primary) {
    primary.textContent = '打开剧本 ZIP';
    primary.dataset.homeMode = 'open';
  }
})();

$('creator-projects').onclick = creatorContinue;
$('creator-more').onclick = creatorMore;
$('creator-map').onclick = creatorOpenMapWorkspace;
$('creator-country').onclick = () => {
  if (api('events')?.isMapWorkspaceOpen?.()) api('events').closeMapWorkspace(false);
  creatorOpenSection('国家与首都');
};
for (const id of ['events', 'focus']) {
  const item = $(id), prev = item.onclick;
  item.onclick = event => {
    creatorLandingScheduled = false;
    if (api('events')?.isMapWorkspaceOpen?.()) api('events').closeMapWorkspace(false);
    return prev.call(item, event);
  };
}
$('start-continue').onclick = () => {
  if ($('start-continue').dataset.homeMode === 'open') {
    if (!creatorAvailable()) return;
    $('open').click();
  } else {
    creatorContinue();
  }
};
$('start-copy').onclick = () => creatorChooseSource('copy');
$('start-blank').onclick = () => creatorChooseSource('new');
$('start-help').onclick = creatorHelp;
for (const id of ['full-editor', 'global-editor', 'library']) {
  const item = $(id), openHandler = item.onclick;
  item.onclick = event => creatorOpenTool(() => openHandler.call(item, event));
}
document.addEventListener('click', event => {
  if (event.target.closest('header button:not(#creator-projects):not(#creator-more):not(#creator-search)') && !activeDialog() && ready) {
    $('creator-start').dataset.visited = '1';
  }
}, true);
window.addEventListener('studio-projects-changed', creatorSyncHome);

// Review #19: scroll focused inputs into view & disable sticky dialog actions on very short viewports.
(function creatorInstallViewportAndFocusHelpers() {
  document.addEventListener('focusin', event => {
    const target = event.target;
    if (!target || !target.matches?.('input:not([type=file]):not([type=checkbox]):not([type=radio]), textarea, select')) return;
    if (typeof target.scrollIntoView === 'function') {
      setTimeout(() => {
        if (document.activeElement === target) {
          try { target.scrollIntoView({ block: 'center', inline: 'nearest' }); } catch {}
        }
      }, 120);
    }
  });
  const syncViewport = () => {
    const h = window.visualViewport ? window.visualViewport.height : window.innerHeight;
    document.documentElement.classList.toggle('creator-short-viewport', h <= 300);
  };
  if (window.visualViewport) window.visualViewport.addEventListener('resize', syncViewport);
  window.addEventListener('resize', syncViewport);
  syncViewport();
})();
