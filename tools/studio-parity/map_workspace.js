// 地图工作台：全屏交互式省份涂色、填充、吸管与右侧省份面板。
let mwAdjacencyCache = { geometry: null, map: null };
let mwActiveInstance = null;

const mwToolNames = {
  view: '查看',
  paint: '涂色',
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

function mwCountryShortName(world, civId) {
  if (!civId || civId <= 0) return '无主';
  const tag = world.tags[civId - 1];
  if (!tag) return '#' + civId;
  if (typeof countryNames === 'object' && countryNames && typeof countryAlias === 'function') {
    const zh = countryNames[countryAlias(tag)];
    if (zh) return zh;
  }
  return tag;
}

function mwCountryDisplay(world, civId) {
  if (!civId || civId <= 0) return '无主 #0';
  const tag = world.tags[civId - 1];
  if (!tag) return '#' + civId;
  const zh = (typeof countryNames === 'object' && countryNames && typeof countryAlias === 'function')
    ? countryNames[countryAlias(tag)] : '';
  return (zh && zh !== tag ? zh + ' · ' : '') + tag + ' #' + civId;
}

function mwCountryColor(civId, colors) {
  if (typeof atlasProvinceColor === 'function') {
    return atlasProvinceColor({ sea: false }, civId, colors);
  }
  return civId ? 'hsl(' + ((civId * 137.5) % 360) + ' 34% 62%)' : '#d7e2d4';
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

function studioOpenMapWorkspace(options = {}) {
  if (!projectScope || !studioDoc('') || !studioDoc('_PD')) {
    throw Error('请先打开剧本');
  }
  if (mwActiveInstance) {
    mwActiveInstance.refreshAll();
    return mwActiveInstance;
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
  let bounds = [0, 0, 1, 1];
  let viewX = 0, viewY = 0, zoom = 1, base = 1;
  let rafId = 0;

  let adjacency = null;
  let adjacencyReady = false;
  let adjJobId = 0;

  const previewOverrides = new Map();
  const strokeIds = new Set();
  const activePointers = new Map();
  let gesture = null;

  const root = document.createElement('section');
  root.id = 'studio-map-workspace';
  root.className = 'mw-root';
  root.setAttribute('aria-label', '地图工作台');

  // 1. 顶部工具栏
  const toolbar = document.createElement('div');
  toolbar.className = 'mw-toolbar';
  root.append(toolbar);

  const backBtn = document.createElement('button');
  backBtn.type = 'button';
  backBtn.className = 'mw-back';
  backBtn.textContent = '‹ 返回';
  backBtn.setAttribute('aria-label', '返回');
  toolbar.append(backBtn);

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
  toolbar.append(toolsGroup);

  const toolButtons = {};
  for (const [key, label] of [['view', '查看'], ['paint', '涂色'], ['fill', '填充'], ['eyedropper', '吸管']]) {
    const b = document.createElement('button');
    b.type = 'button';
    b.dataset.tool = key;
    b.textContent = label;
    b.setAttribute('aria-pressed', key === tool ? 'true' : 'false');
    b.addEventListener('click', () => setTool(key));
    toolsGroup.append(b);
    toolButtons[key] = b;
  }

  const historyGroup = document.createElement('div');
  historyGroup.className = 'mw-history';
  toolbar.append(historyGroup);

  const undoBtn = document.createElement('button');
  undoBtn.type = 'button';
  undoBtn.className = 'mw-undo';
  undoBtn.textContent = '撤销一笔';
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
  toolbar.append(moreBtn);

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

  // 右侧省份面板
  const panel = document.createElement('aside');
  panel.className = 'mw-panel' + (panelCollapsed ? ' collapsed' : '');
  panel.setAttribute('aria-label', '省份面板');
  main.append(panel);

  const panelHead = document.createElement('div');
  panelHead.className = 'mw-panel-head';
  const panelTitle = document.createElement('h3');
  panelTitle.className = 'mw-panel-title';
  panelTitle.textContent = '省份详情';
  const panelToggle = document.createElement('button');
  panelToggle.type = 'button';
  panelToggle.className = 'mw-panel-toggle';
  panelToggle.textContent = panelCollapsed ? '‹' : '›';
  panelToggle.setAttribute('aria-label', panelCollapsed ? '展开省份面板' : '收起省份面板');
  panelHead.append(panelTitle, panelToggle);

  const panelBody = document.createElement('div');
  panelBody.className = 'mw-panel-body';
  panel.append(panelHead, panelBody);

  function setStatus(message) {
    statusTool.textContent = '工具：' + (mwToolNames[tool] || tool);
    if (message !== undefined) statusMsg.textContent = message;
  }

  function setPanelCollapsed(next) {
    panelCollapsed = !!next;
    panel.classList.toggle('collapsed', panelCollapsed);
    panelToggle.textContent = panelCollapsed ? '‹' : '›';
    panelToggle.setAttribute('aria-label', panelCollapsed ? '展开省份面板' : '收起省份面板');
    mwWriteStorage('studio-map-panel-collapsed', panelCollapsed ? '1' : '0');
    schedulePaint();
  }
  panelToggle.addEventListener('click', () => setPanelCollapsed(!panelCollapsed));

  function updateSwatch() {
    swatch.style.background = mwCountryColor(currentCountry, colors);
  }

  function setCurrentCountry(civId) {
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
    renderPanel();
    schedulePaint();
  }

  function setTool(next) {
    if (next === 'fill' && !adjacencyReady) return;
    tool = next;
    for (const [key, b] of Object.entries(toolButtons)) {
      b.setAttribute('aria-pressed', key === tool ? 'true' : 'false');
    }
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

  function refreshWorld() {
    world = studioProvinceWorld();
    wasteland = typeof studioProvinceClosed === 'function' ? studioProvinceClosed() : new Set();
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
  }

  let countryFilterSearch = null;
  function populateCountries() {
    const prevValue = String(currentCountry);
    const existingFilter = countryBox.querySelector('.studio-country-filter');
    if (existingFilter) existingFilter.remove();
    delete countrySelect.dataset.studioCountryFilter;

    countrySelect.replaceChildren();
    const choices = typeof studioProvinceCountryChoices === 'function'
      ? studioProvinceCountryChoices(world, [['0', '无主 #0']])
      : [['0', '无主 #0'], ...world.tags.map((tag, i) => [String(i + 1), mwCountryDisplay(world, i + 1)])];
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
    }
    updateSwatch();
  }

  countrySelect.addEventListener('change', () => {
    currentCountry = Number(countrySelect.value) || 0;
    updateSwatch();
    renderPanel();
    schedulePaint();
  });

  function loadColors() {
    if (typeof atlasCurrentColors !== 'function' || !world) return;
    const snapshotScope = projectScope;
    atlasCurrentColors(world.tags).then(result => {
      if (closed || snapshotScope !== projectScope) return;
      if (result?.colors instanceof Map) {
        colors = result.colors;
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
    if (!hasGeo) {
      paths = [];
      pathCache = new Map();
      adjacency = null;
      adjacencyReady = false;
      updateFillButton();
      return;
    }
    paths = Array.from(geometry.values(), mwEnsureBounds).filter(a => a && Array.isArray(a.points) && a.points.length >= 2);
    pathCache = new Map();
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
    ctx.fillStyle = '#dfe7df';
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

    const currentCountryPaths = [];
    const visibleCapitals = [];
    const labelAnchors = showLabels ? new Map() : null;

    ctx.lineWidth = 0.65 / s;
    for (let i = 0; i < paths.length; i++) {
      const a = paths[i];
      if (a.maxX < minVX || a.minX > maxVX || a.maxY < minVY || a.minY > maxVY) continue;
      const path = getPath(a);
      const owner = previewOverrides.has(a.id) ? previewOverrides.get(a.id) : (world.owners[a.id] || 0);
      ctx.fillStyle = typeof atlasProvinceColor === 'function'
        ? atlasProvinceColor(a, owner, colors)
        : (a.sea ? '#9ebdce' : mwCountryColor(owner, colors));
      ctx.fill(path);

      const isWaste = wasteland.has(a.id);
      if (isWaste) {
        ctx.strokeStyle = '#4e4236';
        ctx.setLineDash([2 / s, 2 / s]);
        ctx.stroke(path);
        ctx.setLineDash([]);
      } else {
        ctx.strokeStyle = '#51695e';
        ctx.stroke(path);
      }

      if (currentCountry > 0 && owner === currentCountry && a.sea !== true) {
        currentCountryPaths.push(path);
      }
      const isCap = capitalSet.has(a.id);
      if (showCapitals && isCap) {
        visibleCapitals.push(a);
      }
      if (labelAnchors && owner > 0 && a.sea !== true) {
        const area = (a.maxX - a.minX) * (a.maxY - a.minY);
        const existing = labelAnchors.get(owner);
        const isOwnerCap = isCap && capitalByProvince.get(a.id) === owner;
        if (!existing || isOwnerCap || (!existing.isCap && area > existing.area)) {
          labelAnchors.set(owner, {
            cx: (a.minX + a.maxX) / 2,
            cy: (a.minY + a.maxY) / 2,
            area,
            isCap: isOwnerCap,
          });
        }
      }
    }

    // 当前国家领土描深色边
    if (currentCountryPaths.length) {
      ctx.strokeStyle = '#1b3b2d';
      ctx.lineWidth = 1.8 / s;
      for (let i = 0; i < currentCountryPaths.length; i++) {
        ctx.stroke(currentCountryPaths[i]);
      }
    }

    // 选中省高亮描边
    if (selectedProvince !== null && pathCache.has(selectedProvince)) {
      ctx.strokeStyle = '#8b410c';
      ctx.lineWidth = 2.4 / s;
      ctx.stroke(pathCache.get(selectedProvince));
    }

    // 首都小圆点
    if (showCapitals && visibleCapitals.length) {
      const radius = 3.2 / s;
      ctx.lineWidth = 1 / s;
      for (let i = 0; i < visibleCapitals.length; i++) {
        const a = visibleCapitals[i];
        const cx = (a.minX + a.maxX) / 2;
        const cy = (a.minY + a.maxY) / 2;
        ctx.beginPath();
        ctx.arc(cx, cy, radius, 0, Math.PI * 2);
        ctx.fillStyle = '#f8d76e';
        ctx.fill();
        ctx.strokeStyle = '#382e1e';
        ctx.stroke();
      }
    }

    // 国家名称标签
    if (labelAnchors && labelAnchors.size) {
      ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
      ctx.font = '600 11px system-ui, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.lineWidth = 3;
      ctx.strokeStyle = 'rgba(255,255,255,0.85)';
      ctx.fillStyle = '#1b2b24';
      for (const [civId, info] of labelAnchors) {
        const sx = width / 2 + (info.cx - viewX) * s;
        const sy = height / 2 + (info.cy - viewY) * s;
        if (sx < 10 || sx > width - 10 || sy < 10 || sy > height - 10) continue;
        const text = mwCountryShortName(world, civId);
        ctx.strokeText(text, sx, sy);
        ctx.fillText(text, sx, sy);
      }
    }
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
    const id = hit.id;
    if (hit.sea === true) return;
    if (wasteland.has(id)) return;
    const origOwner = world.owners[id] || 0;
    if (capitalSet.has(id)) {
      if (origOwner !== currentCountry) {
        setStatus('首都不可直接涂走，请先迁都');
      }
      return;
    }
    if (origOwner === currentCountry || strokeIds.has(id)) return;
    strokeIds.add(id);
    previewOverrides.set(id, currentCountry);
    schedulePaint();
  }

  function runFloodFill(startId) {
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
    const ok = commitOwnership(collected, currentCountry, '已填充');
    if (ok && collected.length >= LIMIT) {
      setStatus('已填充 ' + collected.length + ' 个省（已达单次上限 3000）');
    }
  }

  function runEyedropper(id) {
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

  canvas.addEventListener('pointerdown', e => {
    if (e.button !== undefined && e.button !== 0 && e.pointerType === 'mouse') return;
    try { canvas.setPointerCapture(e.pointerId); } catch {}
    activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

    if (activePointers.size >= 2) {
      startPinch();
      return;
    }
    if (tool === 'paint') {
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

    if (g.type === 'paint') {
      const ids = [...strokeIds];
      strokeIds.clear();
      previewOverrides.clear();
      if (!cancelled && ids.length) {
        commitOwnership(ids, currentCountry, '已涂');
      } else {
        schedulePaint();
      }
      return;
    }
    if (cancelled) return;
    const dist = Math.hypot(e.clientX - g.sx, e.clientY - g.sy);
    if (g.type === 'pan' && !g.moved && dist < 8) {
      const hit = hitProvince(e.clientX, e.clientY);
      if (hit) selectProvince(hit.id);
    } else if (g.type === 'tap' && dist < 12) {
      const hit = hitProvince(e.clientX, e.clientY);
      if (!hit) return;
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
  }
  fallbackBtn.addEventListener('click', openFallbackProvince);
  fallbackInput.addEventListener('keydown', e => {
    if (e.key === 'Enter') openFallbackProvince();
  });

  // 右侧省份面板逻辑
  function selectProvince(id, forceExpand = false) {
    selectedProvince = id;
    if (forceExpand && panelCollapsed) setPanelCollapsed(false);
    renderPanel();
    schedulePaint();
  }

  function mwProvinceTitle(id) {
    const name = projectHost?.provinceName?.(id) || '';
    return name ? name + ' #' + id : '#' + id;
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
        setStatus('已设 #' + id + ' 为 ' + mwCountryShortName(world, owner) + ' 的首都');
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
    if (selectedProvince === null || !world || selectedProvince < 0 || selectedProvince >= world.owners.length) {
      panelTitle.textContent = '省份详情';
      const hint = document.createElement('p');
      hint.className = 'mw-panel-placeholder';
      hint.textContent = '在“查看”模式下点击地图省份，或输入省号以查看和编辑该省信息。';
      panelBody.append(hint);
      return;
    }

    const id = selectedProvince;
    panelTitle.textContent = mwProvinceTitle(id);

    const geoRow = geometry?.get(id);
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
      missing.textContent = '剧本缺少 _C 分片';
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

  // 响应外部数据变化（例如在剧本编辑器中修改后返回）
  const onProjectChanged = () => {
    if (closed || !studioDoc('') || !studioDoc('_PD')) return;
    refreshWorld();
    renderPanel();
    schedulePaint();
  };
  if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.add(onProjectChanged);

  const onResize = () => schedulePaint();
  window.addEventListener('resize', onResize);

  function close(fromPopstate = false) {
    if (closed) return;
    closed = true;
    adjJobId++;
    if (rafId) { cancelAnimationFrame(rafId); rafId = 0; }
    if (draftObserver) draftObserver.disconnect();
    if (typeof studioDirtyHooks !== 'undefined') studioDirtyHooks.delete(onProjectChanged);
    window.removeEventListener('resize', onResize);
    root.remove();
    if (mwActiveInstance === instance) mwActiveInstance = null;
    if (typeof options.onClose === 'function') options.onClose(fromPopstate);
  }

  backBtn.addEventListener('click', () => close(false));

  function refreshAll() {
    refreshWorld();
    populateCountries();
    loadColors();
    syncGeometry(false);
    renderPanel();
    setStatus();
  }

  const instance = { close, refreshAll, selectProvince };
  mwActiveInstance = instance;

  document.body.append(root);
  refreshWorld();
  populateCountries();
  loadColors();
  renderPanel();
  setStatus('点选省份或切换工具开始编辑');

  if (geometry && geometry.size > 0) {
    syncGeometry(true);
  } else {
    syncGeometry(false);
    if (typeof atlasRestoreGeometry === 'function') {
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

projectAPI.openMapWorkspace = studioOpenMapWorkspace;
projectAPI.closeMapWorkspace = (fromPopstate = false) => {
  if (!mwActiveInstance) return false;
  mwActiveInstance.close(fromPopstate);
  return true;
};
projectAPI.isMapWorkspaceOpen = () => !!mwActiveInstance;
