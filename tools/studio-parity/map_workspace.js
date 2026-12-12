// 地图工作台：全屏交互式省份涂色、填充、吸管、右侧省份面板与选择模式。
let mwAdjacencyCache = { geometry: null, map: null };
let mwActiveInstance = null;
let mwActivePicker = null;
let mwPickClipboard = '';
const mwLegacyShowMap = typeof showMap === 'function' ? showMap : null;

const mwToolNames = {
  view: '查看',
  paint: '画（涂色）',
  erase: '擦（设为无主）',
  fill: '填充',
  eyedropper: '吸管',
};

function mwReadStorage(key, fallback) {
  try {
    const value = localStorage.getItem(key);
    return value === null ? fallback : value;
  } catch {
    return fallback;
  }
}

function mwWriteStorage(key, value) {
  try {
    localStorage.setItem(key, value);
  } catch {}
}

let mwBundleNamesCache = { docs: null, map: null };

function mwParsePropertiesNames(text, target) {
  if (!text) return;
  const lines = text.split(/\r?\n/);
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i].trim();
    if (!line || line.startsWith('#') || line.startsWith('!')) continue;
    const m = /^([^=:＝\s]+)\s*[=:＝]\s*(.+)$/.exec(line);
    if (!m) continue;
    const key = m[1].trim();
    const value = m[2].trim();
    if (key && value && !target.has(key)) target.set(key, value);
  }
}

function mwGetBundleNames() {
  const docs = typeof provinceProject !== 'undefined' ? provinceProject?.docs : null;
  if (mwBundleNamesCache.docs === docs && mwBundleNamesCache.map) {
    return mwBundleNamesCache.map;
  }
  const map = new Map();
  if (docs && typeof docs.entries === 'function') {
    const bundles = [];
    for (const [key, doc] of docs.entries()) {
      if (/^reference:game\/languages\/civilizations\/Bundle[^/]*\.properties$/.test(key) && doc?.bytes) {
        bundles.push([key, doc.bytes]);
      }
    }
    bundles.sort((a, b) => {
      const score = k => (/Bundle_zh(?:_CN)?\.properties$/.test(k) ? 0 : /Bundle\.properties$/.test(k) ? 1 : 2);
      return score(a[0]) - score(b[0]) || a[0].localeCompare(b[0]);
    });
    for (const [, bytes] of bundles) {
      try {
        const text = typeof studioDecoder !== 'undefined' ? studioDecoder.decode(bytes) : new TextDecoder('utf-8').decode(bytes);
        mwParsePropertiesNames(text, map);
      } catch {}
    }
  }
  mwBundleNamesCache = { docs, map };
  return map;
}

function mwBaseTag(tag) {
  const raw = String(tag || '').trim();
  const idx = raw.indexOf('_');
  return idx > 0 ? raw.slice(0, idx) : raw;
}

function mwCustomCivName(tag) {
  if (!tag || typeof provinceProject === 'undefined' || !provinceProject?.docs) return '';
  const doc = provinceProject.docs.get('reference:game/civilizations_editor/' + tag + '/' + tag + '_NM');
  if (!doc?.bytes) return '';
  try {
    const text = typeof globalCivData === 'object' && globalCivData?.customName
      ? globalCivData.customName(doc.bytes)
      : (typeof studioDecoder !== 'undefined' ? studioDecoder.decode(doc.bytes) : new TextDecoder('utf-8').decode(doc.bytes));
    return String(text || '').trim();
  } catch {
    return '';
  }
}

function mwCountryNameInfo(world, civId) {
  if (!civId || civId <= 0) return { name: '无主', tag: '', base: '', hasName: false };
  const tag = world?.tags?.[civId - 1] || '';
  if (!tag) return { name: '#' + civId, tag: '', base: '', hasName: false };
  const base = mwBaseTag(tag);
  const alias = typeof countryAlias === 'function' ? countryAlias(tag) : base.toUpperCase();
  const dict = typeof countryNames === 'object' && countryNames ? countryNames : null;
  const bundle = mwGetBundleNames();

  // 1) 该标签的中文名
  const exactName = bundle.get(tag) || (dict && dict[tag]) || '';
  if (exactName) return { name: exactName, tag, base, hasName: true };

  // 2) 基础标签的中文名
  const baseName = bundle.get(base) || bundle.get(alias) || (dict && (dict[base] || dict[alias])) || '';
  if (baseName) return { name: baseName, tag, base, hasName: true };

  // 3) 剧本/游戏中该国名称字段
  const fieldName = String(world?.names?.[civId - 1] || '').trim() || mwCustomCivName(tag) || mwCustomCivName(base);
  if (fieldName) return { name: fieldName, tag, base, hasName: true };

  // 4) 标签原样
  return { name: tag, tag, base, hasName: false };
}

function mwCountryMapLabel(world, civId) {
  if (!civId || civId <= 0) return '无主';
  const info = mwCountryNameInfo(world, civId);
  if (!info.tag) return info.name;
  return info.hasName ? info.name : info.base;
}

function mwCountryShortName(world, civId) {
  return mwCountryMapLabel(world, civId);
}

function mwCountryDisplay(world, civId) {
  if (!civId || civId <= 0) return '无主 #0';
  const info = mwCountryNameInfo(world, civId);
  if (!info.tag) return info.name;
  return (info.hasName && info.name !== info.tag ? info.name + ' · ' : '') + info.tag + ' #' + civId;
}

function mwProvinceDisplayName(id, ctx = null) {
  // 1) projectHost.provinceName(id)
  const hostName = String(
    (ctx && typeof ctx.hostProvinceName === 'function' ? ctx.hostProvinceName(id) : projectHost?.provinceName?.(id)) || ''
  ).trim();
  if (hostName) return hostName + ' #' + id;

  // 2) 位于该省的城市名（复用 globalMapSetData.cityCatalogue 解析的版图城市）
  const cities = ctx?.provinceCities !== undefined
    ? ctx.provinceCities
    : (typeof atlasProvinceCities !== 'undefined' ? atlasProvinceCities : null);
  const cityName = String((cities && typeof cities.get === 'function' ? cities.get(id) : '') || '').trim();
  if (cityName) return cityName + ' #' + id;

  // 3) 若该省是某国首都：“××首都”
  const world = ctx?.world || null;
  let capOwner = 0;
  if (ctx?.capitalByProvince && typeof ctx.capitalByProvince.get === 'function') {
    capOwner = ctx.capitalByProvince.get(id) || 0;
  } else if (Array.isArray(world?.capitals)) {
    const idx = world.capitals.indexOf(id);
    if (idx >= 0) capOwner = idx + 1;
  }
  if (capOwner > 0) {
    return mwCountryShortName(world, capOwner) + '首都 #' + id;
  }

  // 4) province_names/names 中的名字
  const names = ctx?.provinceNames !== undefined
    ? ctx.provinceNames
    : (typeof atlasProvinceNames !== 'undefined' ? atlasProvinceNames : null);
  const tableName = String((Array.isArray(names) ? names[id] : '') || '').trim();
  if (tableName) return tableName + ' #' + id;

  // 5) 兜底
  return '省份 #' + id;
}

function mwFill(row, owner, colorMap, isWaste) {
  if (row && row.sea === true) return '#a9cbe0';
  if (isWaste || (row && row.wasteland === true)) return '#cfc8b8';
  if (!owner || owner <= 0) return '#e6e1d3';
  const mapped = colorMap && typeof colorMap.get === 'function' ? colorMap.get(owner) : '';
  if (mapped) return mapped;
  const hue = Math.round((((owner * 137.508) % 360) + 360) % 360);
  const sat = 55 + ((owner * 3) % 11);
  const light = [52, 62, 72][owner % 3];
  return 'hsl(' + hue + ', ' + sat + '%, ' + light + '%)';
}

function mwCountryColor(civId, colors) {
  return mwFill({ sea: false }, civId, colors, false);
}

function mwEnsureBounds(row) {
  if (row && Array.isArray(row.points) && row.points.length && (row.minX === undefined || row.maxX === undefined || row.minY === undefined || row.maxY === undefined)) {
    let minX = Infinity, maxX = -Infinity, minY = Infinity, maxY = -Infinity;
    for (const pt of row.points) {
      if (pt[0] < minX) minX = pt[0];
      if (pt[0] > maxX) maxX = pt[0];
      if (pt[1] < minY) minY = pt[1];
      if (pt[1] > maxY) maxY = pt[1];
    }
    row.minX = minX;
    row.maxX = maxX;
    row.minY = minY;
    row.maxY = maxY;
  }
  return row;
}

function mwScheduleIdle(fn) {
  if (typeof requestIdleCallback === 'function') {
    return requestIdleCallback(fn, { timeout: 60 });
  }
  return setTimeout(fn, 0);
}

function mwBuildAdjacencyAsync(geoMap, isCancelled, onDone) {
  if (mwAdjacencyCache.geometry === geoMap && mwAdjacencyCache.map) {
    onDone(mwAdjacencyCache.map);
    return;
  }
  const rows = [];
  for (const row of geoMap.values()) {
    if (row && row.sea !== true && Array.isArray(row.points) && row.points.length >= 2) {
      rows.push(row);
    }
  }
  const vertexToProvs = new Map();
  let phase = 1;
  let index = 0;
  let vertexIter = null;
  const pairCounts = new Map();
  const adj = new Map();
  const STRIDE = 65536;

  function addEdge(a, b) {
    let listA = adj.get(a);
    if (!listA) { listA = []; adj.set(a, listA); }
    listA.push(b);
    let listB = adj.get(b);
    if (!listB) { listB = []; adj.set(b, listB); }
    listB.push(a);
  }

  function step() {
    if (isCancelled()) return;
    const start = performance.now();
    if (phase === 1) {
      let processed = 0;
      while (index < rows.length && (processed < 80 || performance.now() - start < 10)) {
        const row = rows[index++];
        const id = row.id;
        const pts = row.points;
        const seen = new Set();
        for (let i = 0; i < pts.length; i++) {
          const rx = Math.round(pts[i][0]);
          const ry = Math.round(pts[i][1]);
          const key = (rx + 1048576) * 4194304 + (ry + 1048576);
          if (seen.has(key)) continue;
          seen.add(key);
          let list = vertexToProvs.get(key);
          if (!list) {
            list = [id];
            vertexToProvs.set(key, list);
          } else {
            list.push(id);
          }
        }
        processed++;
      }
      if (index >= rows.length) {
        phase = 2;
        vertexIter = vertexToProvs.values();
      }
      mwScheduleIdle(step);
      return;
    }

    let processed = 0;
    while (processed < 400 || performance.now() - start < 10) {
      const next = vertexIter.next();
      if (next.done) {
        mwAdjacencyCache = { geometry: geoMap, map: adj };
        onDone(adj);
        return;
      }
      const list = next.value;
      const len = list.length;
      if (len >= 2) {
        for (let i = 0; i < len; i++) {
          const a = list[i];
          for (let j = i + 1; j < len; j++) {
            const b = list[j];
            const lo = a < b ? a : b;
            const hi = a < b ? b : a;
            const pk = lo * STRIDE + hi;
            const count = (pairCounts.get(pk) || 0) + 1;
            pairCounts.set(pk, count);
            if (count === 2) addEdge(lo, hi);
          }
        }
      }
      processed++;
    }
    mwScheduleIdle(step);
  }

  mwScheduleIdle(step);
}

function mwEnsureAdjacencySync(geoMap) {
  if (!geoMap || !geoMap.size) return new Map();
  if (mwAdjacencyCache.geometry === geoMap && mwAdjacencyCache.map) {
    return mwAdjacencyCache.map;
  }
  const vertexToProvs = new Map();
  for (const row of geoMap.values()) {
    if (!row || row.sea === true || !Array.isArray(row.points) || row.points.length < 2) continue;
    const id = row.id;
    const pts = row.points;
    const seen = new Set();
    for (let i = 0; i < pts.length; i++) {
      const rx = Math.round(pts[i][0]);
      const ry = Math.round(pts[i][1]);
      const key = (rx + 1048576) * 4194304 + (ry + 1048576);
      if (seen.has(key)) continue;
      seen.add(key);
      let list = vertexToProvs.get(key);
      if (!list) {
        list = [id];
        vertexToProvs.set(key, list);
      } else {
        list.push(id);
      }
    }
  }
  const pairCounts = new Map();
  const adj = new Map();
  const STRIDE = 65536;
  for (const list of vertexToProvs.values()) {
    const len = list.length;
    if (len < 2) continue;
    for (let i = 0; i < len; i++) {
      const a = list[i];
      for (let j = i + 1; j < len; j++) {
        const b = list[j];
        const lo = a < b ? a : b;
        const hi = a < b ? b : a;
        const pk = lo * STRIDE + hi;
        const count = (pairCounts.get(pk) || 0) + 1;
        pairCounts.set(pk, count);
        if (count === 2) {
          let listA = adj.get(lo);
          if (!listA) { listA = []; adj.set(lo, listA); }
          listA.push(hi);
          let listB = adj.get(hi);
          if (!listB) { listB = []; adj.set(hi, listB); }
          listB.push(lo);
        }
      }
    }
  }
  mwAdjacencyCache = { geometry: geoMap, map: adj };
  return adj;
}

function mwParseProvinceText(raw, maxId) {
  const str = String(raw || '').trim();
  if (!str) return [];
  const tokens = str.replace(/(\d+)\s*[-–—~]\s*(\d+)/g, '$1-$2').split(/[\s,，、;；]+/);
  const out = [];
  const seen = new Set();
  const add = id => {
    if (!Number.isInteger(id) || id < 0) return;
    if (Number.isInteger(maxId) && maxId > 0 && id >= maxId) return;
    if (seen.has(id)) return;
    seen.add(id);
    out.push(id);
  };
  for (const tok of tokens) {
    if (!tok) continue;
    const m = /^(\d+)-(\d+)$/.exec(tok);
    if (m) {
      let a = Number(m[1]), b = Number(m[2]);
      if (a > b) [a, b] = [b, a];
      if (b - a > 100000) continue;
      for (let id = a; id <= b; id++) add(id);
    } else if (/^\d+$/.test(tok)) {
      add(Number(tok));
    }
  }
  return out;
}

function studioOpenMapWorkspace(options = {}) {
  const isPickMode = options.mode === 'pick';
  if (isPickMode) {
    if (typeof studioCheckGlobalGeometry === 'function') studioCheckGlobalGeometry();
    if (!geometry || !geometry.size) return null;
    if (mwActivePicker) mwActivePicker.cancel();
  } else {
    if (!projectScope || !studioDoc('') || !studioDoc('_PD')) {
      throw Error('请先打开剧本');
    }
    if (mwActiveInstance) {
      mwActiveInstance.refreshAll();
      return mwActiveInstance;
    }
  }

  let closed = false;
  let world = null;
  let wasteland = new Set();
  let capitalSet = new Set();
  let capitalByProvince = new Map();
  let colors = new Map();

  let currentCountry = 1;
  let tool = 'view';
  let selectedProvince = null;
  let showCapitals = true;
  let showLabels = true;
  let panelCollapsed = mwReadStorage('studio-map-panel-collapsed', '0') === '1';

  let paths = [];
  let pathCache = new Map();
  let landEdges = [];
  let avgProvSize = 16;
  let fillCache = new Map();
  let countryStats = new Map();
  let sortedCountryLabels = [];
  let coastBorderPath = null;
  let countryBorderPath = null;
  let currentCountryBorderPath = null;
  let bounds = [0, 0, 1, 1];
  let viewX = 0, viewY = 0, zoom = 1, base = 1;
  let rafId = 0;

  let adjacency = null;
  let adjacencyReady = false;
  let adjJobId = 0;

  const previewOverrides = new Map();
  const fillPreviewIds = new Set();
  const strokeIds = new Set();
  const activePointers = new Map();
  let gesture = null;
  let layerPlugin = null;
  let pendingFill = null;

  const pickMulti = options.multi !== false;
  const pickTitleText = options.title || (pickMulti ? '选择多个省份' : '选择一个省份');
  const pickSelected = new Set();
  if (isPickMode && Array.isArray(options.initial)) {
    for (const rawId of options.initial) {
      const id = Number(rawId);
      if (Number.isInteger(id) && id >= 0) {
        pickSelected.add(id);
        if (!pickMulti) break;
      }
    }
  }
  let pickBrush = false;
  let pickErase = false;
  let pickSettled = false;

  const returnFocusEl = document.activeElement instanceof HTMLElement ? document.activeElement : null;
  const useModalDialog = isPickMode || !!document.querySelector('dialog[open]');
  const root = document.createElement(useModalDialog ? 'dialog' : 'section');
  root.id = isPickMode ? 'studio-map-picker' : 'studio-map-workspace';
  root.className = isPickMode ? 'mw-root mw-pick-mode' : 'mw-root';
  root.setAttribute('aria-label', isPickMode ? pickTitleText : '地图工作台');

  // 1. 顶部工具栏（支持横向滑动与两端渐隐提示）
  const toolbarWrap = document.createElement('div');
  toolbarWrap.className = 'mw-toolbar-wrap';
  const toolbar = document.createElement('div');
  toolbar.className = 'mw-toolbar';
  toolbarWrap.append(toolbar);
  root.append(toolbarWrap);

  function updateToolbarFade() {
    const canLeft = toolbar.scrollLeft > 2;
    const canRight = toolbar.scrollLeft + toolbar.clientWidth < toolbar.scrollWidth - 2;
    toolbarWrap.classList.toggle('has-scroll-left', canLeft);
    toolbarWrap.classList.toggle('has-scroll-right', canRight);
  }
  toolbar.addEventListener('scroll', updateToolbarFade, { passive: true });

  const backBtn = document.createElement('button');
  backBtn.type = 'button';
  backBtn.className = isPickMode ? 'mw-back mw-pick-cancel' : 'mw-back';
  backBtn.textContent = isPickMode ? '‹ 取消' : '‹ 返回';
  backBtn.setAttribute('aria-label', isPickMode ? '取消' : '返回');
  toolbar.append(backBtn);

  let pickTitleEl = null;
  let pickCountEl = null;
  let brushBtn = null;
  let eraseBtn = null;
  let selToolsBtn = null;
  let doneBtn = null;

  if (isPickMode) {
    pickTitleEl = document.createElement('span');
    pickTitleEl.className = 'mw-pick-title';
    pickTitleEl.textContent = pickTitleText;
    toolbar.append(pickTitleEl);
  }

  const countryBox = document.createElement('div');
  countryBox.className = 'mw-country-box';
  toolbar.append(countryBox);

  const swatch = document.createElement('span');
  swatch.className = 'mw-swatch';
  swatch.setAttribute('aria-hidden', 'true');
  countryBox.append(swatch);

  const countrySelect = document.createElement('select');
  countrySelect.className = 'mw-country-select';
  countrySelect.setAttribute('aria-label', '当前国家');
  countryBox.append(countrySelect);

  const toolsGroup = document.createElement('div');
  toolsGroup.className = 'mw-tools';
  toolsGroup.setAttribute('role', 'group');
  toolsGroup.setAttribute('aria-label', '地图工具');
  const toolButtons = {};
  for (const [key, label] of [['view', '查看'], ['paint', '画'], ['erase', '擦'], ['fill', '填充'], ['eyedropper', '吸管']]) {
    const b = document.createElement('button');
    b.type = 'button';
    b.dataset.tool = key;
    b.textContent = label;
    if (key === 'paint') b.setAttribute('aria-label', '涂色（画）');
    else if (key === 'erase') b.setAttribute('aria-label', '擦除（设为无主）');
    b.setAttribute('aria-pressed', key === tool ? 'true' : 'false');
    b.addEventListener('click', () => setTool(key));
    toolsGroup.append(b);
    toolButtons[key] = b;
  }

  const historyGroup = document.createElement('div');
  historyGroup.className = 'mw-history';
  const undoBtn = document.createElement('button');
  undoBtn.type = 'button';
  undoBtn.className = 'mw-undo';
  undoBtn.textContent = '撤销';
  undoBtn.setAttribute('aria-label', '撤销');
  historyGroup.append(undoBtn);
  const redoBtn = document.createElement('button');
  redoBtn.type = 'button';
  redoBtn.className = 'mw-redo';
  redoBtn.textContent = '重做';
  historyGroup.append(redoBtn);

  const moreBtn = document.createElement('button');
  moreBtn.type = 'button';
  moreBtn.className = 'mw-more';
  moreBtn.textContent = '更多';

  if (isPickMode) {
    pickCountEl = document.createElement('span');
    pickCountEl.className = 'mw-pick-count';
    pickCountEl.setAttribute('aria-live', 'polite');
    toolbar.append(pickCountEl);

    if (pickMulti) {
      brushBtn = document.createElement('button');
      brushBtn.type = 'button';
      brushBtn.className = 'mw-pick-brush';
      brushBtn.textContent = '刷选';
      brushBtn.setAttribute('aria-pressed', 'false');
      toolbar.append(brushBtn);

      eraseBtn = document.createElement('button');
      eraseBtn.type = 'button';
      eraseBtn.className = 'mw-pick-erase';
      eraseBtn.textContent = '擦除';
      eraseBtn.setAttribute('aria-pressed', 'false');
      toolbar.append(eraseBtn);
    }

    selToolsBtn = document.createElement('button');
    selToolsBtn.type = 'button';
    selToolsBtn.className = 'mw-pick-tools';
    selToolsBtn.textContent = '选区工具';
    toolbar.append(selToolsBtn);

    doneBtn = document.createElement('button');
    doneBtn.type = 'button';
    doneBtn.className = 'mw-pick-done';
    doneBtn.textContent = '完成';
    toolbar.append(doneBtn);
  } else {
    toolbar.append(toolsGroup, historyGroup, moreBtn);
  }

  // 2. 状态行
  const statusBar = document.createElement('div');
  statusBar.className = 'mw-statusbar';
  statusBar.setAttribute('role', 'status');
  statusBar.setAttribute('aria-live', 'polite');
  root.append(statusBar);

  const statusTool = document.createElement('span');
  statusTool.className = 'mw-status-tool';
  const statusMsg = document.createElement('span');
  statusMsg.className = 'mw-status-msg';
  const statusDraft = document.createElement('span');
  statusDraft.className = 'mw-status-draft';
  statusBar.append(statusTool, statusMsg, statusDraft);

  // 镜像宿主 #draft
  const hostDraft = parent?.document?.getElementById?.('draft');
  const syncDraft = () => {
    if (hostDraft) statusDraft.textContent = hostDraft.textContent || '';
  };
  syncDraft();
  let draftObserver = null;
  if (hostDraft && typeof MutationObserver === 'function') {
    draftObserver = new MutationObserver(syncDraft);
    draftObserver.observe(hostDraft, { childList: true, characterData: true, subtree: true });
  }

  // 3. 主区域（画布 + 右侧面板）
  const main = document.createElement('div');
  main.className = 'mw-main';
  root.append(main);

  const canvasWrap = document.createElement('div');
  canvasWrap.className = 'mw-canvas-wrap';
  main.append(canvasWrap);

  const canvas = document.createElement('canvas');
  canvas.className = 'mw-canvas';
  canvas.setAttribute('aria-label', '剧本地图画布');
  canvasWrap.append(canvas);

  // 当前工具角标与大范围填充确认条
  const modeBadge = document.createElement('div');
  modeBadge.className = 'mw-mode-badge';
  modeBadge.setAttribute('aria-hidden', 'true');
  modeBadge.hidden = isPickMode;
  if (!isPickMode) canvasWrap.append(modeBadge);

  const fillConfirmBar = document.createElement('div');
  fillConfirmBar.className = 'mw-fill-confirm';
  fillConfirmBar.setAttribute('role', 'region');
  fillConfirmBar.setAttribute('aria-label', '填充确认');
  fillConfirmBar.hidden = true;
  const fillConfirmText = document.createElement('span');
  fillConfirmText.className = 'mw-fill-confirm-text';
  const fillConfirmActions = document.createElement('div');
  fillConfirmActions.className = 'mw-fill-confirm-actions';
  const fillConfirmOk = document.createElement('button');
  fillConfirmOk.type = 'button';
  fillConfirmOk.className = 'mw-fill-confirm-ok';
  fillConfirmOk.textContent = '确认填充';
  const fillConfirmCancel = document.createElement('button');
  fillConfirmCancel.type = 'button';
  fillConfirmCancel.className = 'mw-fill-confirm-cancel';
  fillConfirmCancel.textContent = '取消';
  fillConfirmActions.append(fillConfirmOk, fillConfirmCancel);
  fillConfirmBar.append(fillConfirmText, fillConfirmActions);
  if (!isPickMode) canvasWrap.append(fillConfirmBar);

  // 画布右下角悬浮控制按钮组
  const fabGroup = document.createElement('div');
  fabGroup.className = 'mw-fab-group';
  fabGroup.setAttribute('role', 'group');
  fabGroup.setAttribute('aria-label', '地图视图控制');
  fabGroup.hidden = true;

  const zoomInBtn = document.createElement('button');
  zoomInBtn.type = 'button';
  zoomInBtn.className = 'mw-fab mw-fab-zoom-in';
  zoomInBtn.textContent = '＋';
  zoomInBtn.setAttribute('aria-label', '放大');
  zoomInBtn.title = '放大';

  const zoomOutBtn = document.createElement('button');
  zoomOutBtn.type = 'button';
  zoomOutBtn.className = 'mw-fab mw-fab-zoom-out';
  zoomOutBtn.textContent = '－';
  zoomOutBtn.setAttribute('aria-label', '缩小');
  zoomOutBtn.title = '缩小';

  const locateBtn = document.createElement('button');
  locateBtn.type = 'button';
  locateBtn.className = 'mw-fab mw-fab-locate';
  locateBtn.textContent = '定位';
  locateBtn.setAttribute('aria-label', '定位当前国家');
  locateBtn.title = '定位当前国家';

  const fitFabBtn = document.createElement('button');
  fitFabBtn.type = 'button';
  fitFabBtn.className = 'mw-fab mw-fab-fit';
  fitFabBtn.textContent = '全图';
  fitFabBtn.setAttribute('aria-label', '全图');
  fitFabBtn.title = '全图';

  fabGroup.append(zoomInBtn, zoomOutBtn, locateBtn, fitFabBtn);
  canvasWrap.append(fabGroup);

  // 无轮廓占位层
  const emptyOverlay = document.createElement('div');
  emptyOverlay.className = 'mw-empty';
  emptyOverlay.hidden = true;
  const emptyCard = document.createElement('div');
  emptyCard.className = 'mw-empty-card';
  emptyOverlay.append(emptyCard);

  const emptyTitle = document.createElement('h3');
  emptyTitle.textContent = '尚未载入省份轮廓';
  const emptyDesc = document.createElement('p');
  emptyDesc.textContent = '关联当前剧本对应的版图包后，即可在地图上直接涂色、填充和点选省份；也可先输入省号直接编辑。';

  const bindLabel = document.createElement('label');
  bindLabel.className = 'mw-file-btn';
  bindLabel.textContent = '关联版图包';
  const bindInput = document.createElement('input');
  bindInput.type = 'file';
  bindInput.multiple = true;
  bindInput.setAttribute('aria-label', '关联版图包');
  bindLabel.append(bindInput);

  const fallbackRow = document.createElement('div');
  fallbackRow.className = 'mw-fallback-row';
  const fallbackInput = document.createElement('input');
  fallbackInput.type = 'number';
  fallbackInput.min = '0';
  fallbackInput.step = '1';
  fallbackInput.placeholder = '输入省号直接编辑…';
  fallbackInput.setAttribute('aria-label', '按省号编辑');
  const fallbackBtn = document.createElement('button');
  fallbackBtn.type = 'button';
  fallbackBtn.textContent = '打开省份';
  fallbackRow.append(fallbackInput, fallbackBtn);

  const emptyStatus = document.createElement('div');
  emptyStatus.className = 'mw-empty-status';
  emptyStatus.setAttribute('role', 'status');

  emptyCard.append(emptyTitle, emptyDesc, bindLabel, fallbackRow, emptyStatus);
  canvasWrap.append(emptyOverlay);

  // 右侧省份面板（选择模式不显示）
  const panel = document.createElement('aside');
  panel.className = 'mw-panel' + (panelCollapsed ? ' collapsed' : '');
  panel.setAttribute('aria-label', '省份面板');
  if (!isPickMode) main.append(panel);

  const panelHead = document.createElement('div');
  panelHead.className = 'mw-panel-head';
  const panelHeading = document.createElement('div');
  panelHeading.className = 'mw-panel-heading';
  const panelTitle = document.createElement('h3');
  panelTitle.className = 'mw-panel-title';
  panelTitle.textContent = '省份详情';
  const panelSub = document.createElement('div');
  panelSub.className = 'mw-panel-sub';
  panelSub.hidden = true;
  panelHeading.append(panelTitle, panelSub);
  const panelToggle = document.createElement('button');
  panelToggle.type = 'button';
  panelToggle.className = 'mw-panel-toggle';
  panelToggle.textContent = panelCollapsed ? '‹' : '›';
  panelToggle.setAttribute('aria-label', panelCollapsed ? '展开省份面板' : '收起省份面板');
  panelHead.append(panelHeading, panelToggle);

  const panelBody = document.createElement('div');
  panelBody.className = 'mw-panel-body';
  panel.append(panelHead, panelBody);

  function updatePickCount() {
    if (pickCountEl) pickCountEl.textContent = '已选 ' + pickSelected.size + ' 个';
  }

  function setStatus(message) {
    if (isPickMode) {
      statusTool.textContent = !pickMulti ? '模式：单选' : (pickBrush ? (pickErase ? '模式：擦除' : '模式：刷选') : '模式：点选');
    } else {
      statusTool.textContent = layerPlugin?.getStatusTool?.(tool) || ('工具：' + (mwToolNames[tool] || tool));
    }
    if (message !== undefined) statusMsg.textContent = message;
  }

  if (brushBtn) {
    brushBtn.addEventListener('click', () => {
      pickBrush = !pickBrush;
      if (!pickBrush) pickErase = false;
      brushBtn.setAttribute('aria-pressed', pickBrush ? 'true' : 'false');
      if (eraseBtn) eraseBtn.setAttribute('aria-pressed', pickErase ? 'true' : 'false');
      setStatus(pickBrush ? '单指划过加入选区，双指平移缩放' : '单击切换选中，单指拖动平移');
    });
  }
  if (eraseBtn) {
    eraseBtn.addEventListener('click', () => {
      pickErase = !pickErase;
      if (pickErase) pickBrush = true;
      if (brushBtn) brushBtn.setAttribute('aria-pressed', pickBrush ? 'true' : 'false');
      eraseBtn.setAttribute('aria-pressed', pickErase ? 'true' : 'false');
      setStatus(pickErase ? '单指划过移出选区，双指平移缩放' : (pickBrush ? '单指划过加入选区，双指平移缩放' : '单击切换选中'));
    });
  }

  function setPanelCollapsed(next) {
    panelCollapsed = !!next;
    panel.classList.toggle('collapsed', panelCollapsed);
    panelToggle.textContent = panelCollapsed ? '‹' : '›';
    panelToggle.setAttribute('aria-label', panelCollapsed ? '展开省份面板' : '收起省份面板');
    mwWriteStorage('studio-map-panel-collapsed', panelCollapsed ? '1' : '0');
    layerPlugin?.onPanelToggle?.(panelCollapsed);
    schedulePaint();
  }
  panelToggle.addEventListener('click', () => setPanelCollapsed(!panelCollapsed));

  function updateSwatch() {
    swatch.style.background = mwCountryColor(currentCountry, colors);
  }

  function updateModeVisual() {
    if (isPickMode) return;
    canvasWrap.dataset.mode = tool;
    const label = layerPlugin?.getModeBadge?.(tool) || ({
      view: '查看模式',
      paint: '涂色模式 · 画',
      erase: '擦除模式 · 擦',
      fill: '填充模式',
      eyedropper: '吸管模式',
    }[tool] || '');
    modeBadge.textContent = label;
    modeBadge.hidden = !label;
  }

  function clearPendingFill(silent = false) {
    if (!pendingFill && !fillPreviewIds.size) return;
    pendingFill = null;
    fillPreviewIds.clear();
    previewOverrides.clear();
    fillConfirmBar.hidden = true;
    schedulePaint();
    if (!silent) setStatus('已取消填充');
  }

  function setCurrentCountry(civId, focus = true) {
    clearPendingFill(true);
    const max = world ? world.tags.length : 0;
    const clamped = Number.isInteger(civId) && civId >= 0 && civId <= max ? civId : 0;
    currentCountry = clamped;
    const filterInput = countryBox.querySelector('.studio-country-filter');
    if (filterInput && filterInput.value) {
      filterInput.value = '';
      filterInput.dispatchEvent(new Event('input'));
    }
    countrySelect.value = String(currentCountry);
    updateSwatch();
    rebuildCurrentCountryBorderPath();
    renderPanel();
    if (focus && currentCountry > 0) focusCountry(currentCountry, false);
    schedulePaint();
  }

  function setTool(next) {
    if (next === 'fill' && !adjacencyReady) return;
    clearPendingFill(true);
    tool = next;
    for (const [key, b] of Object.entries(toolButtons)) {
      b.setAttribute('aria-pressed', key === tool ? 'true' : 'false');
    }
    layerPlugin?.onToolChange?.(tool);
    updateModeVisual();
    setStatus();
  }

  function updateFillButton() {
    const b = toolButtons.fill;
    if (!geometry || !geometry.size) {
      b.textContent = '填充';
      b.disabled = true;
      return;
    }
    if (!adjacencyReady) {
      b.textContent = '正在准备…';
      b.disabled = true;
      if (tool === 'fill') setTool('view');
    } else {
      b.textContent = '填充';
      b.disabled = false;
    }
  }

  function rebuildFillCache() {
    fillCache = new Map();
    fillCache.set(0, mwFill({ sea: false }, 0, colors, false));
    const count = world ? world.tags.length : 0;
    for (let i = 1; i <= count; i++) {
      fillCache.set(i, mwFill({ sea: false }, i, colors, false));
    }
  }

  function buildLandEdges() {
    landEdges = [];
    if (!paths.length) {
      avgProvSize = 16;
      return;
    }
    const edgeBuckets = new Map();
    let sizeSum = 0;
    let landCount = 0;
    for (let i = 0; i < paths.length; i++) {
      const a = paths[i];
      if (a.sea === true) continue;
      sizeSum += ((a.maxX - a.minX) + (a.maxY - a.minY)) * 0.5;
      landCount++;
      const pts = a.points;
      const n = pts.length;
      if (n < 2) continue;
      for (let j = 0; j < n; j++) {
        const p1 = pts[j];
        const p2 = pts[(j + 1) % n];
        const k1 = (Math.round(p1[0]) + 1048576) * 4194304 + (Math.round(p1[1]) + 1048576);
        const k2 = (Math.round(p2[0]) + 1048576) * 4194304 + (Math.round(p2[1]) + 1048576);
        if (k1 === k2) continue;
        const lo = k1 < k2 ? k1 : k2;
        const hi = k1 < k2 ? k2 : k1;
        let bucket = edgeBuckets.get(lo);
        let matched = false;
        if (bucket) {
          for (let b = 0; b < bucket.length; b += 2) {
            if (bucket[b] === hi) {
              const edge = landEdges[bucket[b + 1]];
              if (edge[5] < 0 && edge[4] !== a.id) {
                edge[5] = a.id;
                matched = true;
                break;
              }
            }
          }
        } else {
          bucket = [];
          edgeBuckets.set(lo, bucket);
        }
        if (!matched) {
          const idx = landEdges.length;
          landEdges.push([p1[0], p1[1], p2[0], p2[1], a.id, -1]);
          bucket.push(hi, idx);
        }
      }
    }
    avgProvSize = landCount ? sizeSum / landCount : 16;
  }

  function rebuildCurrentCountryBorderPath() {
    if (!landEdges.length || !world || !currentCountry || currentCountry <= 0) {
      currentCountryBorderPath = null;
      return;
    }
    const owners = world.owners;
    const p = new Path2D();
    let hasAny = false;
    for (let i = 0; i < landEdges.length; i++) {
      const e = landEdges[i];
      const oa = owners[e[4]] || 0;
      const ob = e[5] >= 0 ? (owners[e[5]] || 0) : 0;
      if ((oa === currentCountry) !== (ob === currentCountry)) {
        p.moveTo(e[0], e[1]);
        p.lineTo(e[2], e[3]);
        hasAny = true;
      }
    }
    currentCountryBorderPath = hasAny ? p : null;
  }

  function rebuildBorderPaths() {
    if (!landEdges.length || !world) {
      coastBorderPath = null;
      countryBorderPath = null;
      currentCountryBorderPath = null;
      return;
    }
    const owners = world.owners;
    const coast = new Path2D();
    const border = new Path2D();
    const curBorder = new Path2D();
    let hasCoast = false, hasBorder = false, hasCur = false;
    for (let i = 0; i < landEdges.length; i++) {
      const e = landEdges[i];
      const oa = owners[e[4]] || 0;
      if (e[5] < 0) {
        coast.moveTo(e[0], e[1]);
        coast.lineTo(e[2], e[3]);
        hasCoast = true;
        if (currentCountry > 0 && oa === currentCountry) {
          curBorder.moveTo(e[0], e[1]);
          curBorder.lineTo(e[2], e[3]);
          hasCur = true;
        }
      } else {
        const ob = owners[e[5]] || 0;
        if (oa !== ob) {
          border.moveTo(e[0], e[1]);
          border.lineTo(e[2], e[3]);
          hasBorder = true;
        }
        if (currentCountry > 0 && ((oa === currentCountry) !== (ob === currentCountry))) {
          curBorder.moveTo(e[0], e[1]);
          curBorder.lineTo(e[2], e[3]);
          hasCur = true;
        }
      }
    }
    coastBorderPath = hasCoast ? coast : null;
    countryBorderPath = hasBorder ? border : null;
    currentCountryBorderPath = hasCur ? curBorder : null;
  }

  function rebuildCountryStats() {
    countryStats = new Map();
    sortedCountryLabels = [];
    if (!paths.length || !world) return;
    const groups = new Map();
    for (let i = 0; i < paths.length; i++) {
      const a = paths[i];
      if (a.sea === true) continue;
      const owner = world.owners[a.id] || 0;
      if (owner <= 0) continue;
      const area = Math.max(1, (a.maxX - a.minX) * (a.maxY - a.minY));
      const cx = (a.minX + a.maxX) * 0.5;
      const cy = (a.minY + a.maxY) * 0.5;
      const cont = Number.isInteger(a.continent) ? a.continent : -1;
      let g = groups.get(owner);
      if (!g) {
        g = { civId: owner, totalArea: 0, count: 0, byCont: new Map() };
        groups.set(owner, g);
      }
      g.totalArea += area;
      g.count++;
      let c = g.byCont.get(cont);
      if (!c) {
        c = { area: 0, count: 0, sumX: 0, sumY: 0, minX: a.minX, minY: a.minY, maxX: a.maxX, maxY: a.maxY };
        g.byCont.set(cont, c);
      }
      c.area += area;
      c.count++;
      c.sumX += cx * area;
      c.sumY += cy * area;
      if (a.minX < c.minX) c.minX = a.minX;
      if (a.minY < c.minY) c.minY = a.minY;
      if (a.maxX > c.maxX) c.maxX = a.maxX;
      if (a.maxY > c.maxY) c.maxY = a.maxY;
    }
    for (const [civId, g] of groups) {
      const capId = world.capitals[civId - 1];
      const capRow = capId >= 0 ? geometry?.get(capId) : null;
      let main = null;
      if (capRow && capRow.sea !== true && (world.owners[capId] || 0) === civId) {
        const capCont = Number.isInteger(capRow.continent) ? capRow.continent : -1;
        main = g.byCont.get(capCont) || null;
      }
      if (!main) {
        for (const c of g.byCont.values()) {
          if (!main || c.area > main.area) main = c;
        }
      }
      if (!main) continue;
      const stat = {
        civId,
        count: g.count,
        totalArea: g.totalArea,
        minX: main.minX,
        minY: main.minY,
        maxX: main.maxX,
        maxY: main.maxY,
        cx: main.sumX / main.area,
        cy: main.sumY / main.area,
        label: mwCountryShortName(world, civId),
      };
      countryStats.set(civId, stat);
      sortedCountryLabels.push(stat);
    }
    sortedCountryLabels.sort((u, v) => v.totalArea - u.totalArea || v.count - u.count);
  }

  function refreshWorld() {
    if (projectScope && studioDoc('') && studioDoc('_PD')) {
      world = studioProvinceWorld();
      wasteland = typeof studioProvinceClosed === 'function' ? studioProvinceClosed() : new Set();
    } else {
      world = { owners: [], tags: [], capitals: [], main: null };
      wasteland = new Set();
    }
    capitalSet = new Set();
    capitalByProvince = new Map();
    for (let i = 0; i < world.capitals.length; i++) {
      const cap = world.capitals[i];
      if (cap >= 0) {
        capitalSet.add(cap);
        capitalByProvince.set(cap, i + 1);
      }
    }
    if (currentCountry > world.tags.length) currentCountry = world.tags.length ? 1 : 0;
    if (isPickMode) countryBox.hidden = world.tags.length === 0;
    rebuildFillCache();
    rebuildBorderPaths();
    rebuildCountryStats();
    layerPlugin?.onRefreshWorld?.();
  }

  function focusBox(minX, minY, maxX, maxY) {
    if (!paths.length) return false;
    viewX = (minX + maxX) * 0.5;
    viewY = (minY + maxY) * 0.5;
    const bw = Math.max(1, maxX - minX);
    const bh = Math.max(1, maxY - minY);
    const width = canvas.clientWidth || 1;
    const height = canvas.clientHeight || 1;
    const curBase = Math.min(width / Math.max(1, bounds[2] - bounds[0]), height / Math.max(1, bounds[3] - bounds[1])) * 0.96;
    if (curBase > 0) base = curBase;
    const targetS = Math.min((width * 0.6) / bw, (height * 0.6) / bh);
    const targetZoom = base > 0 ? targetS / base : 1;
    zoom = Math.max(1, Math.min(24, targetZoom));
    schedulePaint();
    return true;
  }

  function focusSelection() {
    if (!paths.length || !pickSelected.size) return false;
    let x1 = Infinity, y1 = Infinity, x2 = -Infinity, y2 = -Infinity;
    let count = 0;
    for (const id of pickSelected) {
      const row = geometry?.get(id);
      if (!row) continue;
      if (row.minX < x1) x1 = row.minX;
      if (row.minY < y1) y1 = row.minY;
      if (row.maxX > x2) x2 = row.maxX;
      if (row.maxY > y2) y2 = row.maxY;
      count++;
    }
    if (!count) return false;
    return focusBox(x1, y1, x2, y2);
  }

  function focusCountry(civId, forceZoom = false) {
    if (!paths.length || !world || !civId || civId <= 0) return false;
    const capId = world.capitals[civId - 1];
    const capRow = capId >= 0 ? geometry?.get(capId) : null;
    const stats = countryStats.get(civId) || null;
    if (!capRow && !stats) return false;
    if (capRow) {
      viewX = (capRow.minX + capRow.maxX) * 0.5;
      viewY = (capRow.minY + capRow.maxY) * 0.5;
    } else {
      viewX = stats.cx;
      viewY = stats.cy;
    }
    if (forceZoom || zoom <= 1.5) {
      const box = stats || capRow;
      const bw = Math.max(1, box.maxX - box.minX);
      const bh = Math.max(1, box.maxY - box.minY);
      const width = canvas.clientWidth || 1;
      const height = canvas.clientHeight || 1;
      const curBase = Math.min(width / Math.max(1, bounds[2] - bounds[0]), height / Math.max(1, bounds[3] - bounds[1])) * 0.96;
      if (curBase > 0) base = curBase;
      const targetS = Math.min((width * 0.6) / bw, (height * 0.6) / bh);
      const targetZoom = base > 0 ? targetS / base : 1;
      zoom = Math.max(1, Math.min(24, targetZoom));
    }
    schedulePaint();
    return true;
  }

  function focusProvince(id) {
    if (!paths.length) return false;
    const row = geometry?.get(id);
    if (!row) return false;
    viewX = (row.minX + row.maxX) * 0.5;
    viewY = (row.minY + row.maxY) * 0.5;
    const bw = Math.max(1, row.maxX - row.minX);
    const bh = Math.max(1, row.maxY - row.minY);
    const width = canvas.clientWidth || 1;
    const height = canvas.clientHeight || 1;
    const curBase = Math.min(width / Math.max(1, bounds[2] - bounds[0]), height / Math.max(1, bounds[3] - bounds[1])) * 0.96;
    if (curBase > 0) base = curBase;
    const targetS = Math.min((width * 0.35) / bw, (height * 0.35) / bh);
    const targetZoom = base > 0 ? targetS / base : 4;
    zoom = Math.max(2.5, Math.min(24, targetZoom));
    schedulePaint();
    return true;
  }

  let countryFilterSearch = null;
  function populateCountries() {
    const prevValue = String(currentCountry);
    const existingFilter = countryBox.querySelector('.studio-country-filter');
    if (existingFilter) existingFilter.remove();
    delete countrySelect.dataset.studioCountryFilter;

    countrySelect.replaceChildren();
    const choices = [['0', '无主 #0'], ...world.tags.map((tag, i) => [String(i + 1), mwCountryDisplay(world, i + 1)])];
    for (const [value, label] of choices) {
      const opt = document.createElement('option');
      opt.value = value;
      opt.textContent = label;
      countrySelect.append(opt);
    }
    if (currentCountry === 1 && world.tags.length === 0) currentCountry = 0;
    countrySelect.value = world.tags.length >= Number(prevValue) ? prevValue : (world.tags.length ? '1' : '0');
    currentCountry = Number(countrySelect.value) || 0;
    if (typeof studioCountryFilter === 'function') {
      countryFilterSearch = studioCountryFilter(countrySelect);
      if (countryFilterSearch) countryFilterSearch.placeholder = '搜国家';
    }
    updateSwatch();
    requestAnimationFrame(updateToolbarFade);
  }

  countrySelect.addEventListener('change', () => {
    clearPendingFill(true);
    currentCountry = Number(countrySelect.value) || 0;
    updateSwatch();
    rebuildCurrentCountryBorderPath();
    renderPanel();
    if (currentCountry > 0) focusCountry(currentCountry, false);
    schedulePaint();
  });

  function loadColors() {
    if (typeof atlasCurrentColors !== 'function' || !world) return;
    const snapshotScope = projectScope;
    atlasCurrentColors(world.tags).then(result => {
      if (closed || snapshotScope !== projectScope) return;
      if (result?.colors instanceof Map) {
        colors = result.colors;
        rebuildFillCache();
        updateSwatch();
        schedulePaint();
      }
    }).catch(() => {});
  }

  function syncGeometry(autoFit = true) {
    if (typeof studioCheckGlobalGeometry === 'function') studioCheckGlobalGeometry();
    const hasGeo = geometry && geometry.size > 0;
    emptyOverlay.hidden = hasGeo;
    canvas.hidden = !hasGeo;
    fabGroup.hidden = !hasGeo;
    if (!hasGeo) {
      paths = [];
      pathCache = new Map();
      landEdges = [];
      coastBorderPath = null;
      countryBorderPath = null;
      currentCountryBorderPath = null;
      countryStats = new Map();
      sortedCountryLabels = [];
      adjacency = null;
      adjacencyReady = false;
      updateFillButton();
      return;
    }
    paths = Array.from(geometry.values(), mwEnsureBounds).filter(a => a && Array.isArray(a.points) && a.points.length >= 2);
    pathCache = new Map();
    buildLandEdges();
    rebuildBorderPaths();
    rebuildCountryStats();
    if (autoFit) fit();
    else schedulePaint();

    // 异步准备共享顶点邻接表
    const myJob = ++adjJobId;
    if (mwAdjacencyCache.geometry === geometry && mwAdjacencyCache.map) {
      adjacency = mwAdjacencyCache.map;
      adjacencyReady = true;
      updateFillButton();
    } else {
      adjacency = null;
      adjacencyReady = false;
      updateFillButton();
      const targetGeo = geometry;
      mwBuildAdjacencyAsync(targetGeo, () => closed || myJob !== adjJobId || geometry !== targetGeo, result => {
        if (closed || myJob !== adjJobId || geometry !== targetGeo) return;
        adjacency = result;
        adjacencyReady = true;
        updateFillButton();
      });
    }
  }

  function fit() {
    if (!paths.length) return;
    let x1 = Infinity, x2 = -Infinity, y1 = Infinity, y2 = -Infinity;
    for (const a of paths) {
      if (a.minX < x1) x1 = a.minX;
      if (a.minY < y1) y1 = a.minY;
      if (a.maxX > x2) x2 = a.maxX;
      if (a.maxY > y2) y2 = a.maxY;
    }
    bounds = [x1, y1, x2, y2];
    viewX = (x1 + x2) / 2;
    viewY = (y1 + y2) / 2;
    zoom = 1;
    schedulePaint();
  }

  function getPath(a) {
    let path = pathCache.get(a.id);
    if (!path) {
      path = new Path2D();
      const pts = a.points;
      for (let i = 0; i < pts.length; i++) {
        if (i) path.lineTo(pts[i][0], pts[i][1]);
        else path.moveTo(pts[i][0], pts[i][1]);
      }
      path.closePath();
      pathCache.set(a.id, path);
    }
    return path;
  }

  function screenToWorld(clientX, clientY) {
    const rect = canvas.getBoundingClientRect();
    const s = base * zoom;
    return [
      viewX + (clientX - rect.left - rect.width / 2) / s,
      viewY + (clientY - rect.top - rect.height / 2) / s,
    ];
  }

  function hitProvince(clientX, clientY) {
    if (!paths.length) return null;
    const [px, py] = screenToWorld(clientX, clientY);
    const ctx = canvas.getContext('2d');
    ctx.save();
    ctx.resetTransform();
    let found = null;
    for (let i = 0; i < paths.length; i++) {
      const a = paths[i];
      if (px < a.minX || px > a.maxX || py < a.minY || py > a.maxY) continue;
      if (ctx.isPointInPath(getPath(a), px, py)) {
        found = a;
        break;
      }
    }
    ctx.restore();
    return found;
  }

  function schedulePaint() {
    if (closed || rafId) return;
    rafId = requestAnimationFrame(() => {
      rafId = 0;
      paint();
    });
  }

  function paint() {
    if (closed || !paths.length || !world) return;
    const width = canvas.clientWidth, height = canvas.clientHeight;
    if (!width || !height) return;
    const ratio = Math.min(window.devicePixelRatio || 1, 2);
    const targetW = Math.round(width * ratio);
    const targetH = Math.round(height * ratio);
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }
    const ctx = canvas.getContext('2d');
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.fillStyle = '#cfe1ec';
    ctx.fillRect(0, 0, targetW, targetH);

    base = Math.min(width / Math.max(1, bounds[2] - bounds[0]), height / Math.max(1, bounds[3] - bounds[1])) * 0.96;
    const s = base * zoom;
    const tx = (width / 2 - viewX * s) * ratio;
    const ty = (height / 2 - viewY * s) * ratio;
    ctx.setTransform(s * ratio, 0, 0, s * ratio, tx, ty);

    const minVX = viewX - width / (2 * s);
    const maxVX = viewX + width / (2 * s);
    const minVY = viewY - height / (2 * s);
    const maxVY = viewY + height / (2 * s);

    const showProvBorders = avgProvSize * s >= 6;
    const visibleWastes = [];
    const visibleCapitals = [];
    const previewPaths = [];

    // 1. 填充省份 + 放大时描陆地省界（海省永不描边）
    ctx.lineWidth = 0.6 / s;
    ctx.strokeStyle = 'rgba(0,0,0,0.25)';
    for (let i = 0; i < paths.length; i++) {
      const a = paths[i];
      if (a.maxX < minVX || a.minX > maxVX || a.maxY < minVY || a.minY > maxVY) continue;
      const path = getPath(a);
      if (a.sea === true) {
        ctx.fillStyle = '#a9cbe0';
        ctx.fill(path);
        continue;
      }
      const isWaste = wasteland.has(a.id);
      const hasPreview = previewOverrides.has(a.id);
      const owner = hasPreview ? previewOverrides.get(a.id) : (world.owners[a.id] || 0);
      const layerFill = layerPlugin?.getProvinceFill?.(a, owner, isWaste, ctx, s);
      if (layerFill) {
        ctx.fillStyle = layerFill;
      } else if (isWaste) {
        ctx.fillStyle = '#cfc8b8';
        visibleWastes.push(path);
      } else {
        ctx.fillStyle = fillCache.get(owner) || mwFill(a, owner, colors, false);
      }
      ctx.fill(path);
      if (showProvBorders && (!isWaste || layerFill)) {
        ctx.stroke(path);
      }
      if (hasPreview) previewPaths.push(path);
      if (showCapitals && capitalSet.has(a.id)) {
        visibleCapitals.push(a);
      }
    }

    // 2. 荒地虚线边
    if (visibleWastes.length) {
      ctx.save();
      ctx.strokeStyle = '#6b5f50';
      ctx.lineWidth = 0.8 / s;
      ctx.setLineDash([3 / s, 2 / s]);
      for (let i = 0; i < visibleWastes.length; i++) {
        ctx.stroke(visibleWastes[i]);
      }
      ctx.restore();
    }

    // 3. 海岸线与国界（缓存 Path2D，单次描边）
    if (coastBorderPath) {
      ctx.strokeStyle = 'rgba(55,75,90,0.45)';
      ctx.lineWidth = (showProvBorders ? 0.9 : 0.7) / s;
      ctx.stroke(coastBorderPath);
    }
    if (countryBorderPath) {
      ctx.strokeStyle = showProvBorders ? 'rgba(30,30,30,0.68)' : 'rgba(40,40,40,0.55)';
      ctx.lineWidth = (showProvBorders ? 1.2 : 0.8) / s;
      ctx.stroke(countryBorderPath);
    }

    // 4. 当前国家领土描 2 屏幕像素深色边
    if (currentCountryBorderPath) {
      ctx.strokeStyle = '#143326';
      ctx.lineWidth = 2 / s;
      ctx.stroke(currentCountryBorderPath);
    }
    if (previewPaths.length) {
      ctx.strokeStyle = '#143326';
      ctx.lineWidth = 1.6 / s;
      for (let i = 0; i < previewPaths.length; i++) {
        ctx.stroke(previewPaths[i]);
      }
    }
    if (fillPreviewIds.size) {
      ctx.save();
      ctx.fillStyle = 'rgba(245, 158, 11, 0.38)';
      ctx.strokeStyle = '#b45309';
      ctx.lineWidth = 2.2 / s;
      for (const pid of fillPreviewIds) {
        const row = geometry?.get(pid);
        if (!row || row.maxX < minVX || row.minX > maxVX || row.maxY < minVY || row.minY > maxVY) continue;
        const p = getPath(row);
        ctx.fill(p);
        ctx.stroke(p);
      }
      ctx.restore();
    }

    // 5. 选中省高亮
    if (isPickMode) {
      if (pickSelected.size > 0) {
        ctx.lineJoin = 'round';
        const showDots = pickSelected.size <= 30;
        for (const id of pickSelected) {
          const selRow = geometry?.get(id);
          if (!selRow) continue;
          if (selRow.maxX < minVX || selRow.minX > maxVX || selRow.maxY < minVY || selRow.minY > maxVY) continue;
          const selPath = getPath(selRow);
          ctx.fillStyle = 'rgba(255, 198, 0, 0.45)';
          ctx.fill(selPath);
          ctx.strokeStyle = '#6b2d00';
          ctx.lineWidth = 3.6 / s;
          ctx.stroke(selPath);
          ctx.strokeStyle = '#fff3a0';
          ctx.lineWidth = 1.6 / s;
          ctx.stroke(selPath);

          if (showDots) {
            const provScreenSpan = Math.max(selRow.maxX - selRow.minX, selRow.maxY - selRow.minY) * s;
            if (zoom < 2.2 || provScreenSpan < 16) {
              const scx = (selRow.minX + selRow.maxX) * 0.5;
              const scy = (selRow.minY + selRow.maxY) * 0.5;
              const ringR = 8 / s;
              ctx.beginPath();
              ctx.arc(scx, scy, ringR, 0, Math.PI * 2);
              ctx.strokeStyle = '#6b2d00';
              ctx.lineWidth = 2.8 / s;
              ctx.stroke();
              ctx.beginPath();
              ctx.arc(scx, scy, ringR, 0, Math.PI * 2);
              ctx.strokeStyle = '#fff3a0';
              ctx.lineWidth = 1.4 / s;
              ctx.stroke();
            }
          }
        }
      }
    } else if (selectedProvince !== null) {
      // 白内黑外双描边（≥3 屏幕像素），全图缩放下加半径 14px 定位圈
      const selRow = geometry?.get(selectedProvince);
      if (selRow) {
        const selPath = getPath(selRow);
        ctx.lineJoin = 'round';
        ctx.strokeStyle = '#111111';
        ctx.lineWidth = 4.6 / s;
        ctx.stroke(selPath);
        ctx.strokeStyle = '#ffffff';
        ctx.lineWidth = 2.2 / s;
        ctx.stroke(selPath);

        const provScreenSpan = Math.max(selRow.maxX - selRow.minX, selRow.maxY - selRow.minY) * s;
        if (zoom < 2.2 || provScreenSpan < 22) {
          const scx = (selRow.minX + selRow.maxX) * 0.5;
          const scy = (selRow.minY + selRow.maxY) * 0.5;
          const ringR = 14 / s;
          ctx.beginPath();
          ctx.arc(scx, scy, ringR, 0, Math.PI * 2);
          ctx.strokeStyle = '#111111';
          ctx.lineWidth = 3.2 / s;
          ctx.stroke();
          ctx.beginPath();
          ctx.arc(scx, scy, ringR, 0, Math.PI * 2);
          ctx.strokeStyle = '#ffffff';
          ctx.lineWidth = 1.6 / s;
          ctx.stroke();
        }
      }
    }

    // 6. 首都小圆点
    if (showCapitals && visibleCapitals.length) {
      const radius = 3.2 / s;
      ctx.lineWidth = 1 / s;
      for (let i = 0; i < visibleCapitals.length; i++) {
        const a = visibleCapitals[i];
        const cx = (a.minX + a.maxX) * 0.5;
        const cy = (a.minY + a.maxY) * 0.5;
        ctx.beginPath();
        ctx.arc(cx, cy, radius, 0, Math.PI * 2);
        ctx.fillStyle = '#f8d76e';
        ctx.fill();
        ctx.strokeStyle = '#382e1e';
        ctx.stroke();
      }
    }

    // 6.5 图层叠加绘制（补给范围、补给中心标记、画笔预览）
    layerPlugin?.paintOverlay?.(ctx, { s, ratio, width, height, viewX, viewY, minVX, maxVX, minVY, maxVY, avgProvSize, strokeIds });

    // 7. 国家名称与图层数字共用同一碰撞表（悬浮按钮组区域不放任何标签，国家名优先于数字）
    const placed = [];
    if (!fabGroup.hidden) {
      const cRect = canvas.getBoundingClientRect();
      const fRect = fabGroup.getBoundingClientRect();
      if (fRect.width > 0 && fRect.height > 0) {
        placed.push([
          fRect.left - cRect.left - 4,
          fRect.top - cRect.top - 4,
          fRect.right - cRect.left + 4,
          fRect.bottom - cRect.top + 4,
        ]);
      }
    }
    if (showLabels && sortedCountryLabels.length) {
      ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.lineJoin = 'round';
      ctx.strokeStyle = 'rgba(255,255,255,0.9)';
      ctx.fillStyle = '#182620';
      for (let i = 0; i < sortedCountryLabels.length; i++) {
        const info = sortedCountryLabels[i];
        const sx = width * 0.5 + (info.cx - viewX) * s;
        const sy = height * 0.5 + (info.cy - viewY) * s;
        if (sx < 8 || sx > width - 8 || sy < 8 || sy > height - 8) continue;
        const screenW = (info.maxX - info.minX) * s;
        if (screenW < 18) continue;
        const fontSize = Math.max(10, Math.min(16, Math.round(screenW / 8)));
        ctx.font = '600 ' + fontSize + 'px system-ui, sans-serif';
        const text = info.label;
        const textW = ctx.measureText(text).width;
        if (screenW < textW) continue;
        const padX = 4;
        const padY = 2;
        const x1 = sx - textW * 0.5 - padX;
        const x2 = sx + textW * 0.5 + padX;
        const y1 = sy - fontSize * 0.5 - padY;
        const y2 = sy + fontSize * 0.5 + padY;
        let overlaps = false;
        for (let j = 0; j < placed.length; j++) {
          const r = placed[j];
          if (x1 < r[2] && x2 > r[0] && y1 < r[3] && y2 > r[1]) {
            overlaps = true;
            break;
          }
        }
        if (overlaps) continue;
        placed.push([x1, y1, x2, y2]);
        ctx.lineWidth = Math.max(2.5, fontSize * 0.24);
        ctx.strokeText(text, sx, sy);
        ctx.fillText(text, sx, sy);
      }
    }

    // 7.5 图层数字标签（优先级低于国家名，共用同一碰撞表）
    layerPlugin?.paintLabels?.(ctx, { s, ratio, width, height, viewX, viewY, minVX, maxVX, minVY, maxVY, avgProvSize, placed });
  }

  function commitOwnership(ids, country, verb) {
    if (!ids.length) return false;
    try {
      const writes = studioProvinceOwnership(ids, country === 0 ? 'clear' : 'set', country);
      if (!writes.size) {
        setStatus('所选省份已经是目标归属');
        return false;
      }
      studioSaveMany(writes);
      refreshWorld();
      renderPanel();
      schedulePaint();
      setStatus(verb + ' ' + ids.length + ' 个省');
      return true;
    } catch (error) {
      refreshWorld();
      schedulePaint();
      setStatus(error.message);
      return false;
    }
  }

  function paintAt(e) {
    const hit = hitProvince(e.clientX, e.clientY);
    if (!hit) return;
    if (layerPlugin?.strokeAt?.(hit, tool)) return;
    const id = hit.id;
    if (hit.sea === true) return;
    if (wasteland.has(id)) return;
    const targetCountry = tool === 'erase' ? 0 : currentCountry;
    const origOwner = world.owners[id] || 0;
    if (capitalSet.has(id)) {
      if (origOwner !== targetCountry) {
        setStatus('首都不可直接涂走，请先迁都');
      }
      return;
    }
    if (origOwner === targetCountry || strokeIds.has(id)) return;
    strokeIds.add(id);
    previewOverrides.set(id, targetCountry);
    schedulePaint();
  }

  function runFloodFill(startId) {
    clearPendingFill(true);
    if (!adjacencyReady || !adjacency) {
      setStatus('填充邻接关系正在准备中…');
      return;
    }
    const startRow = geometry.get(startId);
    if (!startRow || startRow.sea === true) return;
    if (wasteland.has(startId)) {
      setStatus('荒地不可直接填充');
      return;
    }
    const origOwner = world.owners[startId] || 0;
    if (capitalSet.has(startId)) {
      if (origOwner !== currentCountry) setStatus('首都不可直接涂走，请先迁都');
      return;
    }
    if (origOwner === currentCountry) {
      setStatus('目标省份已经是该归属');
      return;
    }
    const LIMIT = 3000;
    const queue = [startId];
    const visited = new Set([startId]);
    const collected = [];
    let head = 0;
    while (head < queue.length && collected.length < LIMIT) {
      const cur = queue[head++];
      collected.push(cur);
      const neighbors = adjacency.get(cur);
      if (!neighbors) continue;
      for (let i = 0; i < neighbors.length; i++) {
        const nb = neighbors[i];
        if (visited.has(nb)) continue;
        if (geometry.get(nb)?.sea === true) continue;
        if (wasteland.has(nb)) continue;
        if (capitalSet.has(nb)) continue;
        if ((world.owners[nb] || 0) !== origOwner) continue;
        visited.add(nb);
        queue.push(nb);
      }
    }
    if (collected.length > 50) {
      pendingFill = {
        ids: collected,
        country: currentCountry,
        hitLimit: collected.length >= LIMIT,
      };
      fillPreviewIds.clear();
      previewOverrides.clear();
      for (let i = 0; i < collected.length; i++) {
        fillPreviewIds.add(collected[i]);
        previewOverrides.set(collected[i], currentCountry);
      }
      const targetName = mwCountryShortName(world, currentCountry);
      fillConfirmText.textContent = '将填充 ' + collected.length + ' 个省'
        + (pendingFill.hitLimit ? '（已达上限）' : '')
        + '为「' + targetName + '」';
      fillConfirmBar.hidden = false;
      setStatus('已预览 ' + collected.length + ' 个省，请点“确认填充”或“取消”');
      schedulePaint();
      return;
    }
    const ok = commitOwnership(collected, currentCountry, '已填充');
    if (ok && collected.length >= LIMIT) {
      setStatus('已填充 ' + collected.length + ' 个省（已达单次上限 3000）');
    }
  }

  fillConfirmOk.addEventListener('click', () => {
    if (!pendingFill) return;
    const { ids, country, hitLimit } = pendingFill;
    clearPendingFill(true);
    const ok = commitOwnership(ids, country, '已填充');
    if (ok && hitLimit) {
      setStatus('已填充 ' + ids.length + ' 个省（已达单次上限 3000）');
    }
  });
  fillConfirmCancel.addEventListener('click', () => clearPendingFill(false));

  function runEyedropper(id) {
    if (layerPlugin?.onEyedropper?.(id)) return;
    const row = geometry.get(id);
    if (row?.sea === true) {
      setStatus('海区无归属');
      return;
    }
    const owner = world.owners[id] || 0;
    setCurrentCountry(owner);
    setTool('paint');
    setStatus('已吸取 ' + mwCountryDisplay(world, owner) + '，已切回涂色');
  }

  function getTwoPointers() {
    const iter = activePointers.values();
    return [iter.next().value, iter.next().value];
  }

  function startPinch() {
    if (strokeIds.size || previewOverrides.size) {
      strokeIds.clear();
      previewOverrides.clear();
      schedulePaint();
    }
    const [p1, p2] = getTwoPointers();
    const midX = (p1.x + p2.x) / 2;
    const midY = (p1.y + p2.y) / 2;
    const dist = Math.hypot(p2.x - p1.x, p2.y - p1.y) || 1;
    const [wx, wy] = screenToWorld(midX, midY);
    gesture = { type: 'pinch', startDist: dist, startZoom: zoom, anchorWX: wx, anchorWY: wy };
  }

  function applyPickBrushAt(e) {
    const hit = hitProvince(e.clientX, e.clientY);
    if (!hit) return;
    const id = hit.id;
    const had = pickSelected.has(id);
    if (pickErase) {
      if (!had) return;
      pickSelected.delete(id);
    } else {
      if (had) return;
      pickSelected.add(id);
    }
    updatePickCount();
    setStatus((pickErase ? '已移出 ' : '已加入 ') + mwProvinceTitle(id));
    schedulePaint();
  }

  function handlePickTap(hit) {
    if (!hit) return;
    const id = hit.id;
    if (!pickMulti) {
      pickSelected.clear();
      pickSelected.add(id);
      updatePickCount();
      setStatus('已选 ' + mwProvinceTitle(id) + '，点“完成”确认');
      schedulePaint();
      return;
    }
    if (pickSelected.has(id)) {
      pickSelected.delete(id);
      setStatus('已取消选中 ' + mwProvinceTitle(id));
    } else {
      pickSelected.add(id);
      setStatus('已选中 ' + mwProvinceTitle(id));
    }
    updatePickCount();
    schedulePaint();
  }

  canvas.addEventListener('pointerdown', e => {
    if (e.button !== undefined && e.button !== 0 && e.pointerType === 'mouse') return;
    try { canvas.setPointerCapture(e.pointerId); } catch {}
    activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

    if (activePointers.size >= 2) {
      startPinch();
      return;
    }
    if (isPickMode) {
      if (pickMulti && pickBrush) {
        gesture = { type: 'pick-brush', pointerId: e.pointerId };
        applyPickBrushAt(e);
      } else {
        gesture = { type: 'pan', pointerId: e.pointerId, sx: e.clientX, sy: e.clientY, vx: viewX, vy: viewY, moved: false };
      }
      return;
    }
    const isPaintLike = tool === 'paint' || tool === 'erase';
    if ((isPaintLike && !layerPlugin?.isTapTool?.(tool)) || layerPlugin?.isStrokeTool?.(tool)) {
      gesture = { type: 'paint', pointerId: e.pointerId };
      strokeIds.clear();
      previewOverrides.clear();
      paintAt(e);
    } else if (tool === 'view') {
      gesture = { type: 'pan', pointerId: e.pointerId, sx: e.clientX, sy: e.clientY, vx: viewX, vy: viewY, moved: false };
    } else {
      gesture = { type: 'tap', pointerId: e.pointerId, sx: e.clientX, sy: e.clientY };
    }
  });

  canvas.addEventListener('pointermove', e => {
    if (!activePointers.has(e.pointerId)) return;
    activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

    if (activePointers.size >= 2 && gesture?.type === 'pinch') {
      const [p1, p2] = getTwoPointers();
      const midX = (p1.x + p2.x) / 2;
      const midY = (p1.y + p2.y) / 2;
      const dist = Math.hypot(p2.x - p1.x, p2.y - p1.y) || 1;
      const nextZoom = Math.max(0.5, Math.min(128, gesture.startZoom * (dist / gesture.startDist)));
      zoom = nextZoom;
      const rect = canvas.getBoundingClientRect();
      const s = base * zoom;
      viewX = gesture.anchorWX - (midX - rect.left - rect.width / 2) / s;
      viewY = gesture.anchorWY - (midY - rect.top - rect.height / 2) / s;
      schedulePaint();
      return;
    }

    if (!gesture || gesture.pointerId !== e.pointerId) return;
    if (gesture.type === 'pan') {
      const dx = e.clientX - gesture.sx;
      const dy = e.clientY - gesture.sy;
      if (Math.hypot(dx, dy) >= 6) gesture.moved = true;
      const s = base * zoom;
      viewX = gesture.vx - dx / s;
      viewY = gesture.vy - dy / s;
      schedulePaint();
    } else if (gesture.type === 'paint') {
      paintAt(e);
    } else if (gesture.type === 'pick-brush') {
      applyPickBrushAt(e);
    }
  });

  function finishPointer(e, cancelled) {
    activePointers.delete(e.pointerId);
    if (gesture?.type === 'pinch') {
      if (activePointers.size < 2) gesture = null;
      return;
    }
    if (!gesture || gesture.pointerId !== e.pointerId) return;
    const g = gesture;
    gesture = null;

    if (g.type === 'pick-brush') return;

    if (g.type === 'paint') {
      const ids = [...strokeIds];
      strokeIds.clear();
      previewOverrides.clear();
      if (!cancelled && ids.length) {
        if (!layerPlugin?.commitStroke?.(ids, tool)) {
          commitOwnership(ids, tool === 'erase' ? 0 : currentCountry, tool === 'erase' ? '已擦除' : '已涂');
        }
      } else {
        schedulePaint();
      }
      return;
    }
    if (cancelled) return;
    const dist = Math.hypot(e.clientX - g.sx, e.clientY - g.sy);
    if (g.type === 'pan' && !g.moved && dist < 8) {
      const hit = hitProvince(e.clientX, e.clientY);
      if (isPickMode) {
        if (hit) handlePickTap(hit);
      } else if (hit) {
        selectProvince(hit.id);
        setStatus('已选 ' + mwProvinceTitle(hit.id));
      }
    } else if (g.type === 'tap' && dist < 12) {
      const hit = hitProvince(e.clientX, e.clientY);
      if (!hit) return;
      if (layerPlugin?.onTap?.(hit, tool)) return;
      if (tool === 'fill') runFloodFill(hit.id);
      else if (tool === 'eyedropper') runEyedropper(hit.id);
    }
  }

  canvas.addEventListener('pointerup', e => finishPointer(e, false));
  canvas.addEventListener('pointercancel', e => finishPointer(e, true));

  canvas.addEventListener('wheel', e => {
    if (!paths.length) return;
    e.preventDefault();
    const [wx, wy] = screenToWorld(e.clientX, e.clientY);
    const factor = e.deltaY < 0 ? 1.25 : 1 / 1.25;
    zoom = Math.max(0.5, Math.min(128, zoom * factor));
    const rect = canvas.getBoundingClientRect();
    const s = base * zoom;
    viewX = wx - (e.clientX - rect.left - rect.width / 2) / s;
    viewY = wy - (e.clientY - rect.top - rect.height / 2) / s;
    schedulePaint();
  }, { passive: false });

  // 撤销与重做
  undoBtn.addEventListener('click', () => {
    clearPendingFill(true);
    try {
      const changed = studioUndo();
      if (changed) {
        refreshWorld();
        renderPanel();
        schedulePaint();
        setStatus('已撤销一笔');
      } else {
        setStatus('没有可撤销的编辑');
      }
    } catch (error) {
      setStatus(error.message);
    }
  });

  redoBtn.addEventListener('click', () => {
    clearPendingFill(true);
    try {
      const changed = studioRedo();
      if (changed) {
        refreshWorld();
        renderPanel();
        schedulePaint();
        setStatus('已重做');
      } else {
        setStatus('没有可重做的编辑');
      }
    } catch (error) {
      setStatus(error.message);
    }
  });

  // 查找省份或国家弹窗
  function openSearchDialog() {
    if (document.querySelector('dialog.mw-search-dialog[open]')) return;
    const dlg = document.createElement('dialog');
    dlg.className = 'mw-search-dialog';
    dlg.addEventListener('close', () => dlg.remove());

    const head = document.createElement('div');
    head.className = 'mw-search-head';
    const h = document.createElement('h3');
    h.textContent = '查找省份或国家';
    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.className = 'mw-search-close';
    closeBtn.textContent = '关闭';
    closeBtn.addEventListener('click', () => dlg.close());
    head.append(h, closeBtn);

    const input = document.createElement('input');
    input.type = 'search';
    input.className = 'mw-search-input';
    input.placeholder = '输入省号、省名、国家名或标签…';
    input.setAttribute('aria-label', '查找省份或国家');

    const results = document.createElement('div');
    results.className = 'mw-search-results';

    function renderResults() {
      results.replaceChildren();
      const raw = input.value.trim();
      const q = raw.toLowerCase();
      const items = [];
      const maxProv = world?.owners?.length || 0;

      if (!q) {
        const hint = document.createElement('div');
        hint.className = 'mw-search-hint';
        hint.textContent = '输入省号（如 2142）、省名、国家名或标签即可定位并选中。';
        results.append(hint);
        const topCivs = world?.tags?.length ? Math.min(8, world.tags.length) : 0;
        for (let cid = 1; cid <= topCivs; cid++) {
          items.push({ kind: 'country', id: cid, label: mwCountryDisplay(world, cid) });
        }
      } else {
        // 1) 精确省号优先
        const numMatch = /^#?(\d+)$/.exec(raw);
        if (numMatch) {
          const pid = Number(numMatch[1]);
          if (Number.isInteger(pid) && pid >= 0 && pid < maxProv) {
            items.push({ kind: 'province', id: pid, label: mwProvinceTitle(pid) });
          }
        }
        // 2) 国家匹配
        if (world && Array.isArray(world.tags)) {
          for (let i = 0; i < world.tags.length && items.length < 30; i++) {
            const cid = i + 1;
            const display = mwCountryDisplay(world, cid);
            if (display.toLowerCase().includes(q) || String(cid) === raw) {
              items.push({ kind: 'country', id: cid, label: display });
            }
          }
        }
        // 3) 省份名称或编号匹配
        const exactPid = numMatch ? Number(numMatch[1]) : -1;
        for (let pid = 0; pid < maxProv && items.length < 40; pid++) {
          if (pid === exactPid) continue;
          const title = mwProvinceTitle(pid);
          if (title.toLowerCase().includes(q)) {
            items.push({ kind: 'province', id: pid, label: title });
          }
        }
      }

      if (!items.length) {
        const empty = document.createElement('div');
        empty.className = 'mw-search-hint';
        empty.textContent = '未找到匹配的省份或国家';
        results.append(empty);
        return;
      }

      for (const item of items) {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'mw-search-item';
        const kind = document.createElement('span');
        kind.className = 'mw-search-kind';
        kind.textContent = item.kind === 'country' ? '国家' : '省份';
        const lbl = document.createElement('span');
        lbl.className = 'mw-search-label';
        lbl.textContent = item.label;
        btn.append(kind, lbl);
        btn.addEventListener('click', () => {
          dlg.close();
          if (item.kind === 'country') {
            setCurrentCountry(item.id, false);
            focusCountry(item.id, true);
            let targetPid = world?.capitals?.[item.id - 1];
            if (!(Number.isInteger(targetPid) && targetPid >= 0)) {
              targetPid = -1;
              for (let p = 0; p < (world?.owners?.length || 0); p++) {
                if (world.owners[p] === item.id && geometry?.get(p)?.sea !== true) {
                  targetPid = p;
                  break;
                }
              }
            }
            if (targetPid >= 0) selectProvince(targetPid, true);
            setStatus('已定位到国家：' + item.label);
          } else {
            selectProvince(item.id, true);
            focusProvince(item.id);
            setStatus('已定位到 ' + item.label);
          }
        });
        results.append(btn);
      }
    }

    input.addEventListener('input', renderResults);
    input.addEventListener('keydown', e => {
      if (e.key === 'Enter') {
        const first = results.querySelector('.mw-search-item');
        if (first) {
          e.preventDefault();
          first.click();
        }
      }
    });

    dlg.append(head, input, results);
    document.body.append(dlg);
    renderResults();
    dlg.showModal();
    input.focus();
  }

  // 更多菜单
  moreBtn.addEventListener('click', () => {
    if (document.querySelector('dialog.mw-more-dialog[open]')) return;
    const dlg = document.createElement('dialog');
    dlg.className = 'mw-more-dialog';
    dlg.addEventListener('close', () => dlg.remove());
    const h = document.createElement('h3');
    h.textContent = '地图选项';
    const list = document.createElement('div');
    list.className = 'mw-more-list';

    const searchBtn = document.createElement('button');
    searchBtn.type = 'button';
    searchBtn.textContent = '查找省份或国家';
    searchBtn.addEventListener('click', () => {
      dlg.close();
      openSearchDialog();
    });
    list.append(searchBtn);

    const fitBtn = document.createElement('button');
    fitBtn.type = 'button';
    fitBtn.textContent = '显示全图';
    fitBtn.disabled = !paths.length;
    fitBtn.addEventListener('click', () => {
      fit();
      dlg.close();
    });
    list.append(fitBtn);

    const capLabel = document.createElement('label');
    const capCheck = document.createElement('input');
    capCheck.type = 'checkbox';
    capCheck.checked = showCapitals;
    capCheck.addEventListener('change', () => {
      showCapitals = capCheck.checked;
      schedulePaint();
    });
    capLabel.append(capCheck, document.createTextNode('显示首都'));
    list.append(capLabel);

    const lblLabel = document.createElement('label');
    const lblCheck = document.createElement('input');
    lblCheck.type = 'checkbox';
    lblCheck.checked = showLabels;
    lblCheck.addEventListener('change', () => {
      showLabels = lblCheck.checked;
      schedulePaint();
    });
    lblLabel.append(lblCheck, document.createTextNode('显示国家名'));
    list.append(lblLabel);

    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.textContent = '关闭';
    closeBtn.addEventListener('click', () => dlg.close());
    list.append(closeBtn);

    dlg.append(h, list);
    document.body.append(dlg);
    dlg.showModal();
  });

  // 无轮廓页：关联版图包 & 按省号编辑
  bindInput.addEventListener('change', async () => {
    const files = Array.from(bindInput.files || []);
    bindInput.value = '';
    if (!files.length) return;
    bindInput.disabled = true;
    emptyStatus.textContent = '正在核对版图包…';
    try {
      if (typeof atlasBindProjectResource !== 'function') {
        throw Error('当前环境不支持关联版图包');
      }
      const { cached } = await atlasBindProjectResource('map', files, (count, total) => {
        emptyStatus.textContent = '正在读取省份轮廓 · ' + count + ' / ' + total;
      });
      if (closed) return;
      emptyStatus.textContent = cached ? '已关联版图包' : '已关联版图包（本次会话可用）';
      syncGeometry(true);
      setStatus('已载入 ' + geometry.size + ' 个省份轮廓');
    } catch (error) {
      if (!closed) emptyStatus.textContent = error.message;
    } finally {
      bindInput.disabled = false;
    }
  });

  function openFallbackProvince() {
    const raw = fallbackInput.value.trim();
    const id = Number(raw);
    if (!raw || !Number.isInteger(id) || id < 0 || !world || id >= world.owners.length) {
      emptyStatus.textContent = '请输入 0 至 ' + ((world?.owners.length || 1) - 1) + ' 的有效省号';
      return;
    }
    emptyStatus.textContent = '';
    selectProvince(id, true);
    setStatus('已选 ' + mwProvinceTitle(id));
  }
  fallbackBtn.addEventListener('click', openFallbackProvince);
  fallbackInput.addEventListener('keydown', e => {
    if (e.key === 'Enter') openFallbackProvince();
  });

  // 悬浮视图控制按钮
  zoomInBtn.addEventListener('click', () => {
    if (!paths.length) return;
    zoom = Math.max(0.5, Math.min(128, zoom * 1.5));
    schedulePaint();
  });
  zoomOutBtn.addEventListener('click', () => {
    if (!paths.length) return;
    zoom = Math.max(0.5, Math.min(128, zoom / 1.5));
    schedulePaint();
  });
  locateBtn.addEventListener('click', () => {
    if (!paths.length) return;
    if (!focusCountry(currentCountry, true)) {
      setStatus('当前国家暂无领土或首都');
    }
  });
  fitFabBtn.addEventListener('click', () => {
    fit();
  });

  // 右侧省份面板逻辑
  function selectProvince(id, forceExpand = false) {
    selectedProvince = id;
    if (forceExpand && panelCollapsed) setPanelCollapsed(false);
    renderPanel();
    schedulePaint();
  }

  function mwProvinceTitle(id) {
    return mwProvinceDisplayName(id, { world, capitalByProvince });
  }

  function mwSection(labelText) {
    const sec = document.createElement('div');
    sec.className = 'mw-section';
    const lbl = document.createElement('div');
    lbl.className = 'mw-section-label';
    lbl.textContent = labelText;
    sec.append(lbl);
    panelBody.append(sec);
    return sec;
  }

  function mwSetCapital(id, owner) {
    try {
      const working = studioGraph('');
      const ownersRoot = studioCountryRoot('_PD');
      const rows = of(working.root, 'lCivsCapitals');
      const next = studioCountryProvince(
        String(id),
        of(ownersRoot, 'lProvinceOwners'),
        rows.map(node => val(node, 'value')),
        owner,
        false
      );
      if (val(rows[owner - 1], 'value') !== next) {
        rows[owner - 1] = boxed(next);
        replace(working.root, 'lCivsCapitals', rows);
        studioSaveMany(new Map([['', Wire.pack(working.root)]]));
        refreshWorld();
        renderPanel();
        schedulePaint();
        setStatus('已设 ' + mwProvinceTitle(id) + ' 为 ' + mwCountryShortName(world, owner) + ' 的首都');
      }
    } catch (error) {
      setStatus(error.message);
    }
  }

  function mwAddCore(id, civId) {
    try {
      const writes = studioProvinceCores([id], 'set', civId, 'CoreArea', 100);
      if (!writes.size) {
        setStatus('该省已有此国核心');
        return;
      }
      studioSaveMany(writes);
      refreshWorld();
      renderPanel();
      setStatus('已添加 ' + mwCountryShortName(world, civId) + ' 核心');
    } catch (error) {
      setStatus(error.message);
    }
  }

  function mwRemoveCore(id, civId) {
    try {
      const writes = studioProvinceCores([id], 'remove', civId, null, 0);
      if (!writes.size) return;
      studioSaveMany(writes);
      refreshWorld();
      renderPanel();
      setStatus('已移除 ' + mwCountryShortName(world, civId) + ' 核心');
    } catch (error) {
      setStatus(error.message);
    }
  }

  function renderPanel() {
    panelBody.replaceChildren();
    layerPlugin?.renderBrushPanel?.(panelBody);
    if (selectedProvince === null || !world || selectedProvince < 0 || selectedProvince >= world.owners.length) {
      panelTitle.textContent = '省份详情';
      panelSub.textContent = '';
      panelSub.hidden = true;
      const hint = document.createElement('p');
      hint.className = 'mw-panel-placeholder';
      hint.textContent = '在“查看”模式下点击地图省份，或输入省号以查看和编辑该省信息。';
      panelBody.append(hint);
      return;
    }

    const id = selectedProvince;
    panelTitle.textContent = mwProvinceTitle(id);

    const geoRow = geometry?.get(id);
    const subParts = [];
    if (geoRow && Number.isInteger(geoRow.continent) && geoRow.continent >= 0) {
      subParts.push('大洲 #' + geoRow.continent);
    }
    if (geoRow && Number.isInteger(geoRow.region) && geoRow.region >= 0) {
      subParts.push('地区 #' + geoRow.region);
    }
    panelSub.textContent = subParts.join(' · ');
    panelSub.hidden = subParts.length === 0;
    const isSea = geoRow?.sea === true;
    const isWaste = wasteland.has(id);
    const owner = world.owners[id] || 0;
    const capOwner = capitalByProvince.get(id) || 0;

    if (isSea || isWaste) {
      const badges = document.createElement('div');
      if (isSea) {
        const b = document.createElement('span');
        b.className = 'mw-badge';
        b.textContent = '海区';
        badges.append(b);
      }
      if (isWaste) {
        const b = document.createElement('span');
        b.className = 'mw-badge';
        b.textContent = '荒地';
        badges.append(b);
      }
      panelBody.append(badges);
    }

    // 图层专属单省编辑
    layerPlugin?.renderProvinceSection?.(panelBody, id);

    // 归属
    const ownerSec = mwSection('归属');
    const ownerVal = document.createElement('div');
    ownerVal.className = 'mw-section-val';
    ownerVal.textContent = mwCountryDisplay(world, owner);
    ownerSec.append(ownerVal);

    const ownerBtns = document.createElement('div');
    ownerBtns.className = 'mw-btn-row';
    const setCurBtn = document.createElement('button');
    setCurBtn.type = 'button';
    setCurBtn.className = 'mw-primary';
    setCurBtn.textContent = '改为当前国家';
    setCurBtn.disabled = isSea || isWaste || owner === currentCountry;
    setCurBtn.addEventListener('click', () => {
      if (capOwner) {
        setStatus('首都不可直接涂走，请先迁都');
        return;
      }
      commitOwnership([id], currentCountry, '已修改归属');
    });

    const neutralBtn = document.createElement('button');
    neutralBtn.type = 'button';
    neutralBtn.textContent = '设为无主';
    neutralBtn.disabled = isSea || owner === 0;
    neutralBtn.addEventListener('click', () => {
      if (capOwner) {
        setStatus('首都不可直接涂走，请先迁都');
        return;
      }
      commitOwnership([id], 0, '已设为无主');
    });
    ownerBtns.append(setCurBtn, neutralBtn);
    ownerSec.append(ownerBtns);

    // 首都
    const capSec = mwSection('首都');
    if (capOwner > 0) {
      const capVal = document.createElement('div');
      capVal.className = 'mw-section-val';
      capVal.textContent = mwCountryShortName(world, capOwner) + '的首都';
      capSec.append(capVal);
    } else if (owner > 0 && !isSea && !isWaste) {
      const setCapBtn = document.createElement('button');
      setCapBtn.type = 'button';
      setCapBtn.textContent = '设为该国首都';
      setCapBtn.addEventListener('click', () => mwSetCapital(id, owner));
      capSec.append(setCapBtn);
    } else {
      const noneCap = document.createElement('div');
      noneCap.className = 'mw-section-val';
      noneCap.textContent = '无';
      capSec.append(noneCap);
    }

    // 核心
    const coreSec = mwSection('核心');
    if (!studioDoc('_C')) {
      const missing = document.createElement('div');
      missing.className = 'mw-section-val';
      missing.textContent = '剧本缺少核心数据';
      coreSec.append(missing);
    } else {
      const coreRows = of(studioGraph('_C').root, 'lProvinces');
      const provCore = coreRows.find(row => val(row, 'iProvinceID') === id);
      const cores = provCore ? of(provCore, 'lCores') : [];
      const coreCivs = new Set();
      if (!cores.length) {
        const noneCore = document.createElement('div');
        noneCore.className = 'mw-section-val';
        noneCore.textContent = '无核心';
        coreSec.append(noneCore);
      } else {
        for (const c of cores) {
          const cid = val(c, 'iCivID');
          coreCivs.add(cid);
          const rowDiv = document.createElement('div');
          rowDiv.className = 'mw-core-row';
          const span = document.createElement('span');
          const typeName = studioProvinceCoreTypes.find(([t]) => t === get(c, 'Type')?.name?.s)?.[1] || '核心';
          const pct = Math.round(primitive(get(c, 'fPercPop'), 'F') * 100);
          span.textContent = mwCountryShortName(world, cid) + ' · ' + typeName + ' ' + pct + '%';
          const rmBtn = document.createElement('button');
          rmBtn.type = 'button';
          rmBtn.textContent = '移除';
          rmBtn.setAttribute('aria-label', '移除 ' + mwCountryShortName(world, cid) + ' 核心');
          rmBtn.addEventListener('click', () => mwRemoveCore(id, cid));
          rowDiv.append(span, rmBtn);
          coreSec.append(rowDiv);
        }
      }
      if (currentCountry > 0 && !isSea && !coreCivs.has(currentCountry)) {
        const addCoreBtn = document.createElement('button');
        addCoreBtn.type = 'button';
        addCoreBtn.textContent = '加当前国家核心';
        addCoreBtn.addEventListener('click', () => mwAddCore(id, currentCountry));
        coreSec.append(addCoreBtn);
      }
    }

    // 资源（只读 + 编辑…）
    const resSec = mwSection('资源');
    const resParts = [];
    for (let slot = 0; slot < studioProvinceResources.length; slot++) {
      const { value } = studioProvinceResourceAmounts(world.main, slot)(id);
      if (value > 0) resParts.push(studioProvinceResources[slot] + ' ' + value);
    }
    const resVal = document.createElement('div');
    resVal.className = 'mw-section-val';
    resVal.textContent = resParts.length ? resParts.join(' · ') : '无';
    const resEditBtn = document.createElement('button');
    resEditBtn.type = 'button';
    resEditBtn.textContent = '编辑…';
    resEditBtn.setAttribute('aria-label', '编辑资源');
    resEditBtn.addEventListener('click', () => {
      studioOpen('省份与地图', { province: id, reuse: true });
    });
    resSec.append(resVal, resEditBtn);

    // 开局驻军（只读 + 编辑…）
    const armySec = mwSection('开局驻军');
    const armyParts = [];
    if (studioDoc('_A')) {
      for (const row of of(studioGraph('_A').root, 'lArmies')) {
        if (val(row, 'iProvinceID') === id) {
          const cid = val(row, 'iCivID');
          armyParts.push(mwCountryShortName(world, cid) + ' ' + val(row, 'iArmy'));
        }
      }
    }
    const armyVal = document.createElement('div');
    armyVal.className = 'mw-section-val';
    armyVal.textContent = armyParts.length ? armyParts.join(' · ') : '无';
    const armyEditBtn = document.createElement('button');
    armyEditBtn.type = 'button';
    armyEditBtn.textContent = '编辑…';
    armyEditBtn.setAttribute('aria-label', '编辑开局驻军');
    armyEditBtn.addEventListener('click', () => {
      studioOpen('省份与地图', { province: id, reuse: true });
    });
    armySec.append(armyVal, armyEditBtn);
  }

  // 选择模式：选区工具弹窗
  function openSelectionToolsDialog() {
    if (document.querySelector('dialog.mw-more-dialog[open]')) return;
    const dlg = document.createElement('dialog');
    dlg.className = 'mw-more-dialog mw-pick-tools-dialog';
    dlg.addEventListener('close', () => dlg.remove());
    const h = document.createElement('h3');
    h.textContent = '选区工具';
    const list = document.createElement('div');
    list.className = 'mw-more-list';

    const addItem = (label, handler, disabled = false) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.textContent = label;
      b.disabled = disabled;
      b.addEventListener('click', async () => {
        dlg.close();
        await handler();
      });
      list.append(b);
      return b;
    };

    if (pickMulti) {
      const curName = currentCountry > 0 ? mwCountryShortName(world, currentCountry) : '未选国家';
      addItem('选当前国家全部领土（' + curName + '）', () => {
        if (!world || !currentCountry || currentCountry <= 0) {
          setStatus('请先在顶栏选择国家');
          return;
        }
        let added = 0;
        for (let id = 0; id < world.owners.length; id++) {
          if (world.owners[id] === currentCountry && geometry?.get(id)?.sea !== true) {
            if (!pickSelected.has(id)) added++;
            pickSelected.add(id);
          }
        }
        updatePickCount();
        schedulePaint();
        if (pickSelected.size) focusCountry(currentCountry, false);
        setStatus('已选中 ' + mwCountryShortName(world, currentCountry) + ' 全部领土（共 ' + pickSelected.size + ' 个）');
      }, !world || world.tags.length === 0 || currentCountry <= 0);

      addItem('所选省份所属国家的全部领土', () => {
        if (!world || !pickSelected.size) {
          setStatus('请先至少选择一个省份');
          return;
        }
        const civs = new Set();
        for (const id of pickSelected) {
          const owner = world.owners[id] || 0;
          if (owner > 0) civs.add(owner);
        }
        if (!civs.size) {
          setStatus('所选省份均为无主或海区');
          return;
        }
        for (let id = 0; id < world.owners.length; id++) {
          if (civs.has(world.owners[id]) && geometry?.get(id)?.sea !== true) {
            pickSelected.add(id);
          }
        }
        updatePickCount();
        schedulePaint();
        if (civs.size === 1) focusCountry([...civs][0], false);
        setStatus('已扩展至所属国家全部领土（共 ' + pickSelected.size + ' 个）');
      }, !world || !pickSelected.size);

      addItem('向外扩一圈', () => {
        if (!pickSelected.size || !geometry || !geometry.size) {
          setStatus('当前选区为空');
          return;
        }
        const adj = adjacencyReady && adjacency ? adjacency : mwEnsureAdjacencySync(geometry);
        adjacency = adj;
        adjacencyReady = true;
        const toAdd = [];
        for (const id of pickSelected) {
          const nbs = adj.get(id);
          if (!nbs) continue;
          for (let i = 0; i < nbs.length; i++) {
            const nb = nbs[i];
            if (!pickSelected.has(nb) && geometry.get(nb)?.sea !== true) {
              toAdd.push(nb);
            }
          }
        }
        for (let i = 0; i < toAdd.length; i++) pickSelected.add(toAdd[i]);
        updatePickCount();
        schedulePaint();
        setStatus('向外扩一圈：新增 ' + toAdd.length + ' 个，共 ' + pickSelected.size + ' 个');
      }, !pickSelected.size);

      addItem('向内缩一圈', () => {
        if (!pickSelected.size || !geometry || !geometry.size) {
          setStatus('当前选区为空');
          return;
        }
        const adj = adjacencyReady && adjacency ? adjacency : mwEnsureAdjacencySync(geometry);
        adjacency = adj;
        adjacencyReady = true;
        const prevSize = pickSelected.size;
        const kept = new Set();
        for (const id of pickSelected) {
          const nbs = adj.get(id);
          if (!nbs || !nbs.length) continue;
          let allIn = true;
          for (let i = 0; i < nbs.length; i++) {
            if (!pickSelected.has(nbs[i])) {
              allIn = false;
              break;
            }
          }
          if (allIn) kept.add(id);
        }
        pickSelected.clear();
        for (const id of kept) pickSelected.add(id);
        updatePickCount();
        schedulePaint();
        setStatus('向内缩一圈：移出 ' + (prevSize - pickSelected.size) + ' 个，剩余 ' + pickSelected.size + ' 个');
      }, !pickSelected.size);

      addItem('只留陆地', () => {
        let removed = 0;
        for (const id of [...pickSelected]) {
          if (geometry?.get(id)?.sea === true) {
            pickSelected.delete(id);
            removed++;
          }
        }
        updatePickCount();
        schedulePaint();
        setStatus(removed ? '已移出 ' + removed + ' 个海省，剩余 ' + pickSelected.size + ' 个' : '选区中没有海省');
      }, !pickSelected.size);
    }

    addItem('清空', () => {
      pickSelected.clear();
      updatePickCount();
      schedulePaint();
      setStatus('已清空选区');
    }, !pickSelected.size);

    addItem('复制省号', async () => {
      const ids = [...pickSelected].sort((a, b) => a - b);
      const text = ids.join(', ');
      mwPickClipboard = text;
      try {
        if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
          await navigator.clipboard.writeText(text);
        }
      } catch {}
      setStatus('已复制 ' + ids.length + ' 个省号');
    });

    addItem('粘贴省号', async () => {
      let raw = '';
      try {
        if (navigator.clipboard && typeof navigator.clipboard.readText === 'function') {
          raw = await navigator.clipboard.readText();
        }
      } catch {}
      if (!raw || !raw.trim()) raw = mwPickClipboard;
      const maxId = world?.owners?.length || 0;
      const parsed = mwParseProvinceText(raw, maxId);
      if (!parsed.length) {
        setStatus('未读取到有效省号');
        return;
      }
      if (!pickMulti) {
        pickSelected.clear();
        pickSelected.add(parsed[0]);
      } else {
        for (let i = 0; i < parsed.length; i++) pickSelected.add(parsed[i]);
      }
      updatePickCount();
      schedulePaint();
      setStatus('已粘贴 ' + (pickMulti ? parsed.length : 1) + ' 个省号（共 ' + pickSelected.size + ' 个）');
    });

    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.textContent = '关闭';
    closeBtn.addEventListener('click', () => dlg.close());
    list.append(closeBtn);

    dlg.append(h, list);
    document.body.append(dlg);
    dlg.showModal();
  }

  if (selToolsBtn) {
    selToolsBtn.addEventListener('click', openSelectionToolsDialog);
  }

  // 响应外部数据变化（例如在剧本编辑器中修改后返回）
  const onProjectChanged = () => {
    if (closed || !studioDoc('') || !studioDoc('_PD')) return;
    refreshWorld();
    if (!isPickMode) renderPanel();
    schedulePaint();
  };
  if (!isPickMode && typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.add(onProjectChanged);

  const onResize = () => {
    updateToolbarFade();
    schedulePaint();
  };
  window.addEventListener('resize', onResize);

  function finishPick(result) {
    if (pickSettled) return;
    pickSettled = true;
    close(false);
    if (typeof options.onPickResult === 'function') options.onPickResult(result);
  }

  function close(fromPopstate = false, replacing = false) {
    if (closed) return;
    clearPendingFill(true);
    closed = true;
    gesture = null;
    activePointers.clear();
    strokeIds.clear();
    previewOverrides.clear();
    adjJobId++;
    if (rafId) { cancelAnimationFrame(rafId); rafId = 0; }
    if (draftObserver) draftObserver.disconnect();
    layerPlugin?.destroy?.();
    if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.delete(onProjectChanged);
    window.removeEventListener('resize', onResize);
    if (atlasBindTarget) atlasBindTarget.removeEventListener('studio-atlas-geometry-ready', onAtlasBindingsChanged);
    if (useModalDialog && root.open) {
      try { root.close(); } catch {}
    }
    root.remove();
    if (returnFocusEl && returnFocusEl.isConnected && typeof returnFocusEl.focus === 'function') {
      try { returnFocusEl.focus({ preventScroll: true }); } catch {
        try { returnFocusEl.focus(); } catch {}
      }
    }
    if (isPickMode) {
      if (mwActivePicker === instance) mwActivePicker = null;
      if (!pickSettled) {
        pickSettled = true;
        if (typeof options.onPickResult === 'function') options.onPickResult(null);
      }
    } else {
      if (mwActiveInstance === instance) mwActiveInstance = null;
    }
    if (typeof options.onClose === 'function') options.onClose(fromPopstate, replacing);
  }

  if (isPickMode) {
    backBtn.addEventListener('click', () => finishPick(null));
    doneBtn.addEventListener('click', () => {
      if (!pickMulti && pickSelected.size === 0) {
        setStatus('请先选择一个省份');
        return;
      }
      finishPick([...pickSelected]);
    });
    root.addEventListener('cancel', e => {
      e.preventDefault();
      finishPick(null);
    });
    root.addEventListener('close', () => finishPick(null));
  } else {
    backBtn.addEventListener('click', () => close(false));
    if (useModalDialog) {
      root.addEventListener('cancel', e => {
        e.preventDefault();
        close(false);
      });
      root.addEventListener('close', () => close(false));
    }
  }

  const atlasBindTarget = (typeof parent !== 'undefined' && parent && parent.addEventListener) ? parent : window;
  function onAtlasBindingsChanged() {
    if (closed) return;
    if (typeof studioCheckGlobalGeometry === 'function') studioCheckGlobalGeometry();
    const hadGeo = emptyOverlay.hidden;
    const hasGeo = geometry && geometry.size > 0;
    if (!hadGeo && hasGeo) {
      emptyStatus.textContent = '';
      syncGeometry(true);
      loadColors();
      setStatus('已载入 ' + geometry.size + ' 个省份轮廓');
    }
  }
  atlasBindTarget.addEventListener('studio-atlas-geometry-ready', onAtlasBindingsChanged);

  function refreshAll() {
    refreshWorld();
    populateCountries();
    loadColors();
    syncGeometry(false);
    if (!isPickMode) renderPanel();
    setStatus();
  }

  const instance = {
    close,
    cancel: () => finishPick(null),
    refreshAll,
    selectProvince,
    focusCountry,
    getView: () => ({ viewX, viewY, zoom, base }),
    getSelected: () => [...pickSelected],
    getCountryLabels: () => sortedCountryLabels.map(s => ({ civId: s.civId, tag: world?.tags?.[s.civId - 1] || '', label: s.label })),
  };
  if (isPickMode) mwActivePicker = instance;
  else {
    mwActiveInstance = instance;
    if (typeof mwAttachLayers === 'function') {
      layerPlugin = mwAttachLayers({
        root, toolbar, canvasWrap, panel, panelBody, toolsGroup, toolButtons, countryBox,
        getWorld: () => world, getWasteland: () => wasteland, getCapitalSet: () => capitalSet,
        getColors: () => colors, getFillCache: () => fillCache, getPaths: () => paths, getPath,
        getAdjacency: () => (adjacencyReady && adjacency ? adjacency : mwEnsureAdjacencySync(geometry)),
        getCurrentCountry: () => currentCountry, setCurrentCountry,
        getTool: () => tool, setTool, getSelectedProvince: () => selectedProvince, selectProvince,
        isPanelCollapsed: () => panelCollapsed, setPanelCollapsed, getStrokeIds: () => strokeIds,
        refreshWorld, renderPanel, schedulePaint, setStatus,
        updateToolbarFade, updateModeVisual, clearPendingFill,
        mwProvinceDisplayName: mwProvinceTitle, mwProvinceTitle, mwCountryShortName,
      });
    }
  }

  document.body.append(root);
  if (useModalDialog) root.showModal();
  refreshWorld();
  populateCountries();
  loadColors();
  updateModeVisual();
  requestAnimationFrame(updateToolbarFade);
  if (isPickMode) {
    updatePickCount();
    setStatus(pickMulti ? '单击切换选中，双指平移缩放' : '单击选择一个省份，点“完成”确认');
  } else {
    renderPanel();
    setStatus('点选省份或切换工具开始编辑');
  }

  if (geometry && geometry.size > 0) {
    syncGeometry(true);
    if (isPickMode && pickSelected.size > 0) {
      focusSelection();
    }
  } else {
    syncGeometry(false);
    if (!isPickMode && typeof atlasRestoreGeometry === 'function') {
      const snapScope = projectScope;
      atlasRestoreGeometry(
        (done, total) => {
          if (!closed) emptyStatus.textContent = '正在读取版图缓存 · ' + done + ' / ' + total;
        },
        notice => {
          if (!closed && notice) setStatus(notice);
        }
      ).then(restored => {
        if (closed || snapScope !== projectScope) return;
        if (restored && geometry.size > 0) {
          emptyStatus.textContent = '';
          syncGeometry(true);
          setStatus('已载入 ' + geometry.size + ' 个省份轮廓');
        }
      }).catch(error => {
        if (!closed) emptyStatus.textContent = error.message;
      });
    }
  }

  return instance;
}

projectAPI.resetProjectMap = () => {
  mwActivePicker?.cancel();
  mwActiveInstance?.close(false, true);
};
projectAPI.openMapWorkspace = studioOpenMapWorkspace;
projectAPI.closeMapWorkspace = (fromPopstate = false) => {
  if (mwActivePicker) {
    mwActivePicker.cancel();
    return true;
  }
  if (!mwActiveInstance) return false;
  mwActiveInstance.close(fromPopstate);
  return true;
};
projectAPI.isMapWorkspaceOpen = () => !!mwActiveInstance;
projectAPI.getMapWorkspaceView = () => (mwActivePicker || mwActiveInstance)?.getView?.() || null;

projectAPI.pickProvinces = ({ initial = [], multi = true, title = '' } = {}) => {
  if (typeof studioCheckGlobalGeometry === 'function') studioCheckGlobalGeometry();
  if (!geometry || !geometry.size) return Promise.resolve(null);
  return new Promise(resolve => {
    const inst = studioOpenMapWorkspace({
      mode: 'pick',
      initial: Array.isArray(initial) ? initial : [],
      multi: multi !== false,
      title: title || (multi !== false ? '选择多个省份' : '选择一个省份'),
      onPickResult: result => resolve(result),
    });
    if (!inst) resolve(null);
  });
};

window.showMap = showMap = function studioShowMap(w, multi, options = {}) {
  if (typeof studioCheckGlobalGeometry === 'function') studioCheckGlobalGeometry();
  if (options?.preview || !geometry || !geometry.size) {
    return mwLegacyShowMap ? mwLegacyShowMap(w, multi, options) : undefined;
  }
  let initial = [];
  try {
    if (multi) {
      initial = (typeof decodeSeq === 'function' ? decodeSeq(w.value) : [])
        .filter(n => Number.isInteger(n) && n >= 0);
    } else {
      const raw = String(w?.value ?? '').trim();
      if (raw !== '') {
        const n = Number(raw);
        if (Number.isInteger(n) && n >= 0) initial = [n];
      }
    }
  } catch {
    initial = [];
  }
  const title = options?.title || (multi ? '选择多个省份' : '选择一个省份');
  return projectAPI.pickProvinces({ initial, multi: !!multi, title }).then(picked => {
    if (picked === null) return null;
    if (!multi && !picked.length) return null;
    w.value = picked.join(', ');
    w.dispatchEvent(new Event('input', { bubbles: true }));
    w.dispatchEvent(new Event('change', { bubbles: true }));
    return picked;
  });
};
