// 地图工作台图层与画笔扩展：归属 / 开局驻军 / 补给中心 / 资源 / 荒地 / 开局数值。

const MW_LAYER_DEFS = [
  ['owner', '归属'],
  ['army', '开局驻军'],
  ['hubs', '补给中心'],
  ['resources', '资源'],
  ['waste', '荒地'],
  ['stats', '开局数值'],
];

const MW_ARMY_TIERS = [
  { max: 999, color: '#d8ebcb', label: '1–999' },
  { max: 4999, color: '#a6d695', label: '1k–5k' },
  { max: 19999, color: '#62b262', label: '5k–20k' },
  { max: 49999, color: '#2e8540', label: '20k–50k' },
  { max: Infinity, color: '#145224', label: '50k+' },
];

const MW_RESOURCE_TIERS = [
  { max: 4, color: '#fef0c7', label: '1–4' },
  { max: 14, color: '#fdd07a', label: '5–14' },
  { max: 34, color: '#f59e3d', label: '15–34' },
  { max: 79, color: '#d95f1e', label: '35–79' },
  { max: Infinity, color: '#8f250c', label: '80+' },
];

const MW_STATS_COLORS = ['#dce8f8', '#a6c8f0', '#619de2', '#2c6cc4', '#173f82'];
const MW_HUB_COLORS = ['', '#e09f3e', '#d96b27', '#b83227', '#8c1d40', '#5c1033'];

function mwFormatCompact(n) {
  if (n >= 1000000) return (n / 1000000).toFixed(n >= 10000000 ? 0 : 1).replace(/\.0$/, '') + 'M';
  if (n >= 10000) return (n / 1000).toFixed(n >= 100000 ? 0 : 1).replace(/\.0$/, '') + 'k';
  return String(Math.round(n * 100) / 100);
}

function mwStatsTiersForField(field) {
  const prop = typeof studioProvinceStatsFields !== 'undefined' ? studioProvinceStatsFields.get(field) : null;
  const max = prop ? prop[1] : 100;
  let bounds;
  if (max <= 20) bounds = [[2, '1–2'], [5, '3–5'], [10, '6–10'], [15, '11–15'], [Infinity, '16–20']];
  else if (max <= 100) bounds = [[20, '1–20'], [40, '21–40'], [60, '41–60'], [80, '61–80'], [Infinity, '81–100']];
  else if (max <= 100000) bounds = [[999, '1–999'], [4999, '1k–5k'], [19999, '5k–20k'], [49999, '20k–50k'], [Infinity, '50k+']];
  else bounds = [[9999, '1–10k'], [49999, '10k–50k'], [199999, '50k–200k'], [999999, '200k–1M'], [Infinity, '1M+']];
  return bounds.map(([m, label], idx) => ({ max: m, color: MW_STATS_COLORS[idx], label }));
}

function mwPickTierColor(val, tiers) {
  for (let i = 0; i < tiers.length; i++) {
    if (val <= tiers[i].max) return tiers[i].color;
  }
  return tiers[tiers.length - 1].color;
}

function mwFadeColor(raw) {
  if (!raw) return '#f0eee6';
  const hex = /^#([0-9a-f]{6})$/i.exec(raw.trim());
  if (hex) {
    const n = parseInt(hex[1], 16);
    const r = Math.round(((n >> 16) & 255) * 0.38 + 244 * 0.62);
    const g = Math.round(((n >> 8) & 255) * 0.38 + 245 * 0.62);
    const b = Math.round((n & 255) * 0.38 + 240 * 0.62);
    return 'rgb(' + r + ',' + g + ',' + b + ')';
  }
  const hsl = /^hsl\(\s*([\d.]+)[,\s]+([\d.]+)%[,\s]+([\d.]+)%\s*\)$/i.exec(raw.trim());
  if (hsl) {
    const h = Number(hsl[1]);
    const s = Math.round(Number(hsl[2]) * 0.42);
    const l = Math.round(Number(hsl[3]) * 0.35 + 95 * 0.65);
    return 'hsl(' + h + ', ' + s + '%, ' + l + '%)';
  }
  return '#e8ece6';
}

function mwCreateWastePattern(ctx) {
  const tile = document.createElement('canvas');
  tile.width = 12;
  tile.height = 12;
  const g = tile.getContext('2d');
  g.fillStyle = '#626662';
  g.fillRect(0, 0, 12, 12);
  g.strokeStyle = '#3c403c';
  g.lineWidth = 2.2;
  g.beginPath();
  g.moveTo(-3, 12);
  g.lineTo(12, -3);
  g.moveTo(0, 15);
  g.lineTo(15, 0);
  g.stroke();
  return ctx.createPattern(tile, 'repeat');
}

function mwAttachLayers(host) {
  const {
    toolbar, canvasWrap, toolsGroup, toolButtons, countryBox,
    getWorld, getWasteland, getCapitalSet, getColors, getFillCache,
    getPaths, getPath, getAdjacency,
    getCurrentCountry, getTool, setTool,
    getSelectedProvince, selectProvince,
    isPanelCollapsed, setPanelCollapsed, getStrokeIds,
    refreshWorld, renderPanel, schedulePaint, setStatus,
    updateToolbarFade, updateModeVisual, clearPendingFill,
    mwProvinceDisplayName, mwProvinceTitle, mwCountryShortName,
  } = host;
  const provinceLabel = id => (mwProvinceDisplayName || mwProvinceTitle)(id);

  const state = {
    layer: 'owner',
    legendCollapsed: typeof window !== 'undefined' && window.innerHeight <= 480,
    brushPanelOpen: false,
    armyAmount: 1000,
    armyMode: 'set',
    armyCountryMode: 'owner', // 'owner' (-1) | 'current' (currentCountry)
    hubLevel: 1,
    hubRange: 1,
    resourceSlot: 0,
    resourceAmount: 10,
    resourceMode: 'set', // 'set' | 'add' | 'clear'
    statsField: 'economy',
    statsAmount: 10,
    statsMode: 'set', // 'set' | 'clear'
  };

  // 图层缓存
  let dataVersion = 0;
  let armyTotals = new Map();
  let armyDetails = new Map();
  let hubInfo = null;
  let hubProvinces = [];
  let resourceReader = null;
  let statsDoc = { version: 1, provinces: {} };
  const fadedByColor = new Map();
  let wastePattern = null;
  let wastePatternScale = 0;
  let hubRangeCache = { id: null, range: 0, version: -1, set: null };

  // 1. 顶栏图层下拉与子项下拉
  const layerSelect = document.createElement('select');
  layerSelect.className = 'mw-layer-select';
  layerSelect.setAttribute('aria-label', '地图图层');
  for (const [val, label] of MW_LAYER_DEFS) {
    const opt = document.createElement('option');
    opt.value = val;
    opt.textContent = label;
    layerSelect.append(opt);
  }
  layerSelect.value = state.layer;

  const subSelect = document.createElement('select');
  subSelect.className = 'mw-layer-subselect';
  subSelect.setAttribute('aria-label', '图层细项');
  subSelect.hidden = true;

  toolbar.insertBefore(layerSelect, countryBox);
  toolbar.insertBefore(subSelect, countryBox);

  // 2. 收起面板时的单行画笔参数摘要条
  const summaryBar = document.createElement('button');
  summaryBar.type = 'button';
  summaryBar.className = 'mw-brush-summary';
  summaryBar.setAttribute('aria-label', '展开画笔参数');
  summaryBar.hidden = true;
  summaryBar.addEventListener('click', () => setPanelCollapsed(false));
  canvasWrap.append(summaryBar);

  // 4. 画布左下角可收起图例
  const legendBox = document.createElement('div');
  legendBox.className = 'mw-legend';
  legendBox.setAttribute('role', 'region');
  legendBox.setAttribute('aria-label', '图层图例');

  const legendToggle = document.createElement('button');
  legendToggle.type = 'button';
  legendToggle.className = 'mw-legend-toggle';
  legendToggle.addEventListener('click', () => {
    state.legendCollapsed = !state.legendCollapsed;
    renderLegend();
  });

  const legendItems = document.createElement('div');
  legendItems.className = 'mw-legend-items';
  legendBox.append(legendToggle, legendItems);
  canvasWrap.append(legendBox);

  function rebuildDataCaches() {
    dataVersion++;
    const world = getWorld();
    armyTotals = new Map();
    armyDetails = new Map();
    hubInfo = null;
    hubProvinces = [];
    resourceReader = null;
    statsDoc = { version: 1, provinces: {} };
    hubRangeCache = { id: null, range: 0, version: -1, set: null };

    if (!world || !world.main) return;

    // 驻军
    if (studioDoc('_A')) {
      try {
        const rows = of(studioGraph('_A').root, 'lArmies');
        for (let i = 0; i < rows.length; i++) {
          const row = rows[i];
          const pid = val(row, 'iProvinceID');
          const civ = val(row, 'iCivID');
          const amt = val(row, 'iArmy');
          armyTotals.set(pid, (armyTotals.get(pid) || 0) + amt);
          let list = armyDetails.get(pid);
          if (!list) { list = []; armyDetails.set(pid, list); }
          list.push({ civ, army: amt });
        }
      } catch {}
    }

    // 补给中心
    if (typeof studioProvinceHubLevels === 'function') {
      try {
        const map = hasField(world.main, 'supplyHubs') ? get(world.main, 'supplyHubs') : null;
        const rows = map ? mapEntries(map) : new Map();
        const railDoc = studioDoc('_RAIL.json');
        let rail = null;
        if (railDoc) {
          try { rail = studioProvinceRail(railDoc.bytes); } catch {}
        }
        hubInfo = studioProvinceHubLevels(world, rows, rail);
        const total = world.owners.length;
        for (let id = 0; id < total; id++) {
          if (hubInfo.level(id) > 0) hubProvinces.push(id);
        }
      } catch {}
    }

    // 资源
    if (typeof studioProvinceResourceAmounts === 'function') {
      try {
        resourceReader = studioProvinceResourceAmounts(world.main, state.resourceSlot);
      } catch {}
    }

    // 开局数值
    if (typeof studioProvinceStatsDocument === 'function') {
      try {
        statsDoc = studioProvinceStatsDocument(world.owners.length);
      } catch {
        statsDoc = { version: 1, provinces: {} };
      }
    }
  }

  function populateSubSelect() {
    subSelect.replaceChildren();
    if (state.layer === 'resources') {
      subSelect.hidden = false;
      subSelect.setAttribute('aria-label', '选择资源种类');
      for (let i = 0; i < studioProvinceResources.length; i++) {
        const opt = document.createElement('option');
        opt.value = String(i);
        opt.textContent = studioProvinceResources[i];
        subSelect.append(opt);
      }
      subSelect.value = String(state.resourceSlot);
    } else if (state.layer === 'stats') {
      subSelect.hidden = false;
      subSelect.setAttribute('aria-label', '选择开局数值字段');
      for (const [key, prop] of studioProvinceStatsFields) {
        const opt = document.createElement('option');
        opt.value = key;
        opt.textContent = prop[0];
        subSelect.append(opt);
      }
      subSelect.value = state.statsField;
    } else {
      subSelect.hidden = true;
    }
  }

  function syncToolButtonsForLayer() {
    const paintBtn = toolButtons.paint;
    const eraseBtn = toolButtons.erase;
    const fillBtn = toolButtons.fill;
    const layer = state.layer;

    fillBtn.hidden = layer !== 'owner';
    countryBox.hidden = layer !== 'owner' && layer !== 'army';

    const paintHints = {
      owner: '涂色（画）',
      army: '驻军笔（画）',
      hubs: '放置补给中心（画）',
      resources: '资源笔（画）',
      waste: '设为荒地（画）',
      stats: '数值笔（画）',
    };
    const eraseHints = {
      owner: '擦除归属（设为无主）',
      army: '清除驻军（擦）',
      hubs: '拆除补给中心（擦）',
      resources: '恢复默认资源（擦）',
      waste: '设为可用陆地（擦）',
      stats: '恢复默认数值（擦）',
    };
    paintBtn.textContent = '画';
    paintBtn.setAttribute('aria-label', paintHints[layer] || '画');
    paintBtn.title = paintHints[layer] || '画';
    if (eraseBtn) {
      eraseBtn.textContent = '擦';
      eraseBtn.setAttribute('aria-label', eraseHints[layer] || '擦');
      eraseBtn.title = eraseHints[layer] || '擦';
      eraseBtn.hidden = false;
    }

    const curTool = getTool();
    if (curTool === 'fill' && layer !== 'owner') {
      setTool('view');
    }
    requestAnimationFrame(() => updateToolbarFade?.());
  }

  function buildSummaryText() {
    const world = getWorld();
    const isErase = getTool() === 'erase';
    if (state.layer === 'army') {
      if (isErase) return '驻军笔：擦除（清除驻军）';
      const m = { set: '设为', add: '增加', subtract: '减少', clear: '清除' }[state.armyMode] || '设为';
      const who = state.armyCountryMode === 'owner'
        ? '按省归属'
        : mwCountryShortName(world, getCurrentCountry());
      return '驻军笔：' + m + (state.armyMode === 'clear' ? '' : ' ' + state.armyAmount) + ' · ' + who;
    }
    if (state.layer === 'hubs') {
      return isErase
        ? '补给中心：擦除（拆除）'
        : '补给中心：等级 ' + state.hubLevel + ' · 范围 ' + state.hubRange;
    }
    if (state.layer === 'resources') {
      const name = studioProvinceResources[state.resourceSlot] || '资源';
      if (isErase) return '资源笔：' + name + ' 擦除（恢复默认）';
      const m = { set: '设为', add: '增加', clear: '清除' }[state.resourceMode] || '设为';
      return '资源笔：' + name + ' ' + m + (state.resourceMode === 'clear' ? '' : ' ' + state.resourceAmount);
    }
    if (state.layer === 'waste') {
      return isErase ? '荒地笔：擦除（设为可用）' : '荒地笔：画（设为荒地）';
    }
    if (state.layer === 'stats') {
      const label = studioProvinceStatsFields.get(state.statsField)?.[0] || state.statsField;
      if (isErase) return '数值笔：' + label + ' 擦除（恢复默认）';
      const m = state.statsMode === 'clear' ? '恢复默认' : '设为 ' + state.statsAmount;
      return '数值笔：' + label + ' ' + m;
    }
    return '';
  }

  function updateSummaryBar() {
    if (state.layer === 'owner' || !isPanelCollapsed()) {
      summaryBar.hidden = true;
      return;
    }
    summaryBar.textContent = buildSummaryText() + ' ▾';
    summaryBar.hidden = false;
  }

  function renderLegend() {
    legendBox.classList.toggle('collapsed', state.legendCollapsed);
    const layerLabel = MW_LAYER_DEFS.find(([k]) => k === state.layer)?.[1] || '图例';
    legendToggle.textContent = layerLabel + (state.legendCollapsed ? ' ▴' : ' ▾');
    legendToggle.setAttribute('aria-expanded', state.legendCollapsed ? 'false' : 'true');
    legendItems.replaceChildren();
    if (state.legendCollapsed) return;

    const addItem = (swatchStyle, text, extraClass = '') => {
      const row = document.createElement('span');
      row.className = 'mw-legend-item';
      const sw = document.createElement('span');
      sw.className = 'mw-legend-swatch' + (extraClass ? ' ' + extraClass : '');
      if (swatchStyle) sw.style.background = swatchStyle;
      const lbl = document.createElement('span');
      lbl.textContent = text;
      row.append(sw, lbl);
      legendItems.append(row);
    };

    if (state.layer === 'owner') {
      addItem('#6ba382', '国家归属');
      addItem('#e6e1d3', '无主');
      addItem('#cfc8b8', '荒地');
      addItem('#a9cbe0', '海区');
    } else if (state.layer === 'army') {
      addItem('#e4e6e1', '0');
      for (const t of MW_ARMY_TIERS) addItem(t.color, t.label);
    } else if (state.layer === 'hubs') {
      addItem(MW_HUB_COLORS[1], '1 级', 'mw-legend-sq-sm');
      addItem(MW_HUB_COLORS[2], '2 级', 'mw-legend-sq-md');
      addItem(MW_HUB_COLORS[3], '3 级+', 'mw-legend-sq-lg');
      addItem('rgba(41,138,212,0.45)', '补给范围');
    } else if (state.layer === 'resources') {
      const resName = studioProvinceResources[state.resourceSlot] || '资源';
      addItem('#e4e6e1', resName + ' 0');
      for (const t of MW_RESOURCE_TIERS) addItem(t.color, t.label);
    } else if (state.layer === 'waste') {
      addItem('', '荒地', 'mw-legend-hatch');
      addItem('#ffffff', '可用陆地');
      addItem('#a9cbe0', '海区');
    } else if (state.layer === 'stats') {
      const prop = studioProvinceStatsFields.get(state.statsField);
      addItem('#e4e6e1', (prop ? prop[0] : '') + ' 默认');
      for (const t of mwStatsTiersForField(state.statsField)) addItem(t.color, t.label);
    }
  }

  function setLayer(next) {
    if (state.layer === next) return;
    clearPendingFill?.(true);
    state.layer = next;
    layerSelect.value = next;
    const curTool = getTool();
    state.brushPanelOpen = curTool === 'paint' || curTool === 'erase';
    populateSubSelect();
    syncToolButtonsForLayer();
    rebuildDataCaches();
    renderLegend();
    updateSummaryBar();
    updateModeVisual?.();
    renderPanel();
    schedulePaint();
    const label = MW_LAYER_DEFS.find(([k]) => k === next)?.[1] || next;
    setStatus('已切换至「' + label + '」图层');
  }

  layerSelect.addEventListener('change', () => setLayer(layerSelect.value));
  subSelect.addEventListener('change', () => {
    if (state.layer === 'resources') {
      state.resourceSlot = Number(subSelect.value) || 0;
    } else if (state.layer === 'stats') {
      state.statsField = subSelect.value;
      const prop = studioProvinceStatsFields.get(state.statsField);
      if (prop && state.statsAmount > prop[1]) state.statsAmount = prop[1];
    }
    rebuildDataCaches();
    renderLegend();
    updateSummaryBar();
    renderPanel();
    schedulePaint();
  });

  // 5. 写入复用辅助（一笔一提交，复用 provinces.js 函数）
  function commitWrites(writes, successMsg, emptyMsg = '所选省份已经是目标值') {
    if (!writes || !writes.size) {
      setStatus(emptyMsg);
      return false;
    }
    if (!studioSaveMany(writes)) {
      setStatus(emptyMsg);
      return false;
    }
    refreshWorld();
    renderPanel();
    schedulePaint();
    setStatus(successMsg);
    return true;
  }

  function applyArmy(ids, mode, countryMode, amountRaw) {
    if (!studioDoc('_A')) { setStatus('剧本缺少驻军数据'); return false; }
    const landIds = ids.filter(id => geometry.get(id)?.sea !== true);
    if (!landIds.length) { setStatus('海区不能设置驻军'); return false; }
    try {
      const amt = mode === 'clear' ? 0 : num(amountRaw, 0, 2147483647);
      const civ = countryMode === 'owner' ? -1 : getCurrentCountry();
      const writes = studioProvinceArmies(landIds, mode, civ, amt, studioProvinceWorld());
      return commitWrites(writes, '已更新 ' + landIds.length + ' 省驻军');
    } catch (error) {
      setStatus(error.message);
      return false;
    }
  }

  function applyHub(ids, level, range) {
    try {
      const lv = num(level, 0, 3);
      const rg = Math.max(1, Math.min(3, Number(range) || 1));
      const writes = studioProvinceHubEdit(ids, lv, rg);
      if (!writes.size) {
        const cap = ids.length === 1 && hubInfo?.capitals?.has(ids[0]);
        setStatus(lv === 0 && cap ? '首都补给中心等级至少为 1，无法拆除' : '所选省份已经是目标补给配置');
        return false;
      }
      const hubTarget = ids.length === 1 ? provinceLabel(ids[0]) + ' ' : '';
      const ok = commitWrites(writes, lv === 0
        ? '已拆除 ' + hubTarget + '补给中心'
        : '已设置 ' + hubTarget + '补给中心（等级 ' + lv + ' · 范围 ' + rg + '）');
      if (ok && ids.length === 1 && lv > 0) selectProvince(ids[0]);
      return ok;
    } catch (error) {
      setStatus(error.message);
      return false;
    }
  }

  function applyResource(ids, slot, mode, amountRaw) {
    const landIds = ids.filter(id => geometry.get(id)?.sea !== true);
    if (!landIds.length) { setStatus('海区不能设置资源'); return false; }
    try {
      if (mode === 'clear') {
        const writes = studioProvinceResourceEdit(landIds, slot, 0, 'clear');
        return commitWrites(writes, '已恢复 ' + landIds.length + ' 省默认' + studioProvinceResources[slot]);
      }
      const amt = num(amountRaw, 0, studioProvinceResourceMax);
      if (mode === 'set') {
        const writes = studioProvinceResourceEdit(landIds, slot, amt, 'set');
        return commitWrites(writes, '已设 ' + landIds.length + ' 省' + studioProvinceResources[slot] + '为 ' + amt);
      }
      // mode === 'add'：按目标产量分组并链式复用 studioProvinceResourceEdit，单次 studioSaveMany 提交
      const reader = studioProvinceResourceAmounts(studioGraph('').root, slot);
      const groups = new Map();
      for (let i = 0; i < landIds.length; i++) {
        const id = landIds[i];
        const nextVal = Math.min(studioProvinceResourceMax, reader(id).value + amt);
        let list = groups.get(nextVal);
        if (!list) { list = []; groups.set(nextVal, list); }
        list.push(id);
      }
      if (groups.size === 1) {
        const [[nextVal, groupIds]] = groups;
        const writes = studioProvinceResourceEdit(groupIds, slot, nextVal, 'set');
        return commitWrites(writes, '已增加 ' + landIds.length + ' 省' + studioProvinceResources[slot] + ' +' + amt);
      }
      const mainDoc = studioDoc('');
      const origBytes = mainDoc.bytes;
      let finalWrites = new Map();
      try {
        for (const [nextVal, groupIds] of groups) {
          const w = studioProvinceResourceEdit(groupIds, slot, nextVal, 'set');
          if (w.has('')) {
            mainDoc.bytes = w.get('');
            finalWrites = w;
          }
        }
      } finally {
        mainDoc.bytes = origBytes;
      }
      return commitWrites(finalWrites, '已增加 ' + landIds.length + ' 省' + studioProvinceResources[slot] + ' +' + amt);
    } catch (error) {
      setStatus(error.message);
      return false;
    }
  }

  function applyWasteland(ids, mode) {
    if (!studioDoc('_W')) { setStatus('剧本缺少荒地数据'); return false; }
    const caps = getCapitalSet();
    let skippedCap = 0;
    const valid = [];
    for (let i = 0; i < ids.length; i++) {
      const id = ids[i];
      if (geometry.get(id)?.sea === true) continue;
      if (mode === 'set' && caps.has(id)) {
        skippedCap++;
        continue;
      }
      valid.push(id);
    }
    if (!valid.length) {
      setStatus(skippedCap ? '首都不可设为荒地，已跳过' : '没有可修改的陆地省份');
      return false;
    }
    try {
      const writes = studioProvinceWasteland(valid, mode);
      const msg = (mode === 'set' ? '已设 ' + valid.length + ' 省为荒地' : '已设 ' + valid.length + ' 省为可用')
        + (skippedCap ? '（跳过 ' + skippedCap + ' 个首都）' : '');
      return commitWrites(writes, msg);
    } catch (error) {
      setStatus(error.message);
      return false;
    }
  }

  function applyStats(ids, field, mode, amountRaw) {
    const world = getWorld();
    const landIds = ids.filter(id => geometry.get(id)?.sea !== true);
    if (!landIds.length) { setStatus('海区不能设置开局数值'); return false; }
    const prop = studioProvinceStatsFields.get(field);
    if (!prop) { setStatus('未知的开局数值字段'); return false; }
    try {
      const valNum = mode === 'clear' ? 0 : num(amountRaw, 0, prop[1], prop[2]);
      const writes = studioProvinceStatsEdit(landIds, field, valNum, mode, world.owners.length);
      return commitWrites(writes, mode === 'clear'
        ? '已恢复 ' + landIds.length + ' 省' + prop[0] + '默认'
        : '已设 ' + landIds.length + ' 省' + prop[0] + '为 ' + valNum);
    } catch (error) {
      setStatus(error.message);
      return false;
    }
  }

  // 6. 补给范围 BFS 缓存
  function getHubRangeSet(hubId) {
    if (!hubInfo || hubId === null || hubId === undefined) return null;
    const lv = hubInfo.level(hubId);
    if (lv <= 0) return null;
    const rg = hubInfo.range(hubId);
    if (hubRangeCache.id === hubId && hubRangeCache.range === rg && hubRangeCache.version === dataVersion) {
      return hubRangeCache.set;
    }
    const adj = getAdjacency();
    const visited = new Set([hubId]);
    let frontier = [hubId];
    for (let step = 0; step < rg; step++) {
      const next = [];
      for (let i = 0; i < frontier.length; i++) {
        const nbs = adj.get(frontier[i]);
        if (!nbs) continue;
        for (let j = 0; j < nbs.length; j++) {
          const nb = nbs[j];
          if (visited.has(nb) || geometry.get(nb)?.sea === true) continue;
          visited.add(nb);
          next.push(nb);
        }
      }
      frontier = next;
      if (!frontier.length) break;
    }
    hubRangeCache = { id: hubId, range: rg, version: dataVersion, set: visited };
    return visited;
  }

  // 7. 图层绘制钩子
  function getProvinceFill(a, owner, isWaste, ctx, s) {
    if (state.layer === 'owner') return null;
    if (state.layer === 'waste') {
      if (!isWaste) return '#ffffff';
      if (!wastePattern) wastePattern = mwCreateWastePattern(ctx);
      if (wastePattern && typeof wastePattern.setTransform === 'function' && typeof DOMMatrix === 'function' && wastePatternScale !== s) {
        wastePattern.setTransform(new DOMMatrix().scale(1 / s));
        wastePatternScale = s;
      }
      return wastePattern || '#5e625e';
    }
    if (isWaste) return '#cfc8b8';
    if (state.layer === 'army') {
      const amt = armyTotals.get(a.id) || 0;
      return amt <= 0 ? '#e4e6e1' : mwPickTierColor(amt, MW_ARMY_TIERS);
    }
    if (state.layer === 'hubs') {
      if (!owner || owner <= 0) return '#f0eee6';
      const baseCol = getFillCache().get(owner) || mwFill(a, owner, getColors(), false);
      let faded = fadedByColor.get(baseCol);
      if (!faded) {
        faded = mwFadeColor(baseCol);
        fadedByColor.set(baseCol, faded);
      }
      return faded;
    }
    if (state.layer === 'resources') {
      const amt = resourceReader ? resourceReader(a.id).value : 0;
      return amt <= 0 ? '#e4e6e1' : mwPickTierColor(amt, MW_RESOURCE_TIERS);
    }
    if (state.layer === 'stats') {
      const v = statsDoc?.provinces?.[a.id]?.[state.statsField];
      if (v === undefined) return '#e4e6e1';
      if (v <= 0) return '#eef4fb';
      return mwPickTierColor(v, mwStatsTiersForField(state.statsField));
    }
    return null;
  }

  function paintOverlay(ctx, view) {
    const { s, ratio, width, height, viewX, viewY, minVX, maxVX, minVY, maxVY, avgProvSize, strokeIds } = view;
    const paths = getPaths();

    // 1) 补给中心：选中中心范围高亮 + 所有中心方块标记
    if (state.layer === 'hubs' && hubInfo) {
      const sel = getSelectedProvince();
      const rangeSet = getHubRangeSet(sel);
      if (rangeSet && rangeSet.size) {
        ctx.save();
        ctx.fillStyle = 'rgba(41, 138, 212, 0.36)';
        ctx.strokeStyle = 'rgba(20, 95, 160, 0.85)';
        ctx.lineWidth = 1.6 / s;
        for (const rid of rangeSet) {
          const row = geometry.get(rid);
          if (!row || row.maxX < minVX || row.minX > maxVX || row.maxY < minVY || row.minY > maxVY) continue;
          const p = getPath(row);
          ctx.fill(p);
          ctx.stroke(p);
        }
        ctx.restore();
      }
      if (hubProvinces.length) {
        ctx.save();
        for (let i = 0; i < hubProvinces.length; i++) {
          const pid = hubProvinces[i];
          const row = geometry.get(pid);
          if (!row || row.maxX < minVX || row.minX > maxVX || row.maxY < minVY || row.minY > maxVY) continue;
          const lv = hubInfo.level(pid);
          const cx = (row.minX + row.maxX) * 0.5;
          const cy = (row.minY + row.maxY) * 0.5;
          const half = (3.8 + lv * 1.8) / s;
          ctx.fillStyle = MW_HUB_COLORS[Math.min(5, lv)] || '#b83227';
          ctx.strokeStyle = '#ffffff';
          ctx.lineWidth = 2.4 / s;
          ctx.strokeRect(cx - half, cy - half, half * 2, half * 2);
          ctx.fillRect(cx - half, cy - half, half * 2, half * 2);
          ctx.strokeStyle = '#1d2622';
          ctx.lineWidth = 0.9 / s;
          ctx.strokeRect(cx - half, cy - half, half * 2, half * 2);
        }
        ctx.restore();
      }
    }

    // 2) 非归属画笔划过预览
    if (state.layer !== 'owner' && strokeIds && strokeIds.size) {
      const isErase = getTool() === 'erase';
      ctx.save();
      ctx.fillStyle = isErase ? 'rgba(201, 74, 41, 0.36)' : 'rgba(40, 87, 69, 0.36)';
      ctx.strokeStyle = isErase ? '#8c2312' : '#143326';
      ctx.lineWidth = 1.8 / s;
      for (const sid of strokeIds) {
        const row = geometry.get(sid);
        if (!row) continue;
        const p = getPath(row);
        ctx.fill(p);
        ctx.stroke(p);
      }
      ctx.restore();
    }

  }

  function paintLabels(ctx, view) {
    const { s, ratio, width, height, viewX, viewY, minVX, maxVX, minVY, maxVY, avgProvSize, placed } = view;
    if (!((state.layer === 'army' || state.layer === 'resources' || state.layer === 'stats') && avgProvSize * s >= 16)) {
      return;
    }
    const paths = getPaths();
    const boxes = Array.isArray(placed) ? placed : [];
    const fontSize = 11;
    const padX = 3;
    const padY = 2;
    ctx.save();
    ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.lineJoin = 'round';
    ctx.font = '600 ' + fontSize + 'px system-ui, sans-serif';
    ctx.lineWidth = 3;
    ctx.strokeStyle = 'rgba(255,255,255,0.92)';
    ctx.fillStyle = '#112018';
    for (let i = 0; i < paths.length; i++) {
      const a = paths[i];
      if (a.sea === true) continue;
      if (a.maxX < minVX || a.minX > maxVX || a.maxY < minVY || a.minY > maxVY) continue;
      const provScreenW = (a.maxX - a.minX) * s;
      const provScreenH = (a.maxY - a.minY) * s;
      if (provScreenW < 16 || provScreenH < 12) continue;
      let text = '';
      if (state.layer === 'army') {
        const amt = armyTotals.get(a.id) || 0;
        if (amt > 0) text = mwFormatCompact(amt);
      } else if (state.layer === 'resources') {
        const amt = resourceReader ? resourceReader(a.id).value : 0;
        if (amt > 0) text = mwFormatCompact(amt);
      } else if (state.layer === 'stats') {
        const v = statsDoc?.provinces?.[a.id]?.[state.statsField];
        if (v !== undefined) text = mwFormatCompact(v);
      }
      if (!text) continue;
      const textW = ctx.measureText(text).width;
      if (provScreenW < textW) continue;
      const sx = width * 0.5 + ((a.minX + a.maxX) * 0.5 - viewX) * s;
      const sy = height * 0.5 + ((a.minY + a.maxY) * 0.5 - viewY) * s;
      if (sx < 8 || sx > width - 8 || sy < 8 || sy > height - 8) continue;
      const x1 = sx - textW * 0.5 - padX;
      const x2 = sx + textW * 0.5 + padX;
      const y1 = sy - fontSize * 0.5 - padY;
      const y2 = sy + fontSize * 0.5 + padY;
      let overlaps = false;
      for (let j = 0; j < boxes.length; j++) {
        const r = boxes[j];
        if (x1 < r[2] && x2 > r[0] && y1 < r[3] && y2 > r[1]) {
          overlaps = true;
          break;
        }
      }
      if (overlaps) continue;
      boxes.push([x1, y1, x2, y2]);
      ctx.strokeText(text, sx, sy);
      ctx.fillText(text, sx, sy);
    }
    ctx.restore();
  }

  // 8. 画笔与吸管交互钩子
  function isStrokeTool(t) {
    if (state.layer === 'owner' || state.layer === 'hubs') return false;
    return t === 'paint' || t === 'erase';
  }

  function isTapTool(t) {
    if (state.layer === 'hubs') return t === 'paint' || t === 'erase';
    return false;
  }

  function strokeAt(hit, t) {
    if (state.layer === 'owner' || state.layer === 'hubs') return false;
    if (!hit || hit.sea === true) return true;
    const id = hit.id;
    const strokeIds = getStrokeIds();
    if (state.layer === 'waste' && t === 'paint' && getCapitalSet().has(id)) {
      setStatus('首都不可设为荒地，已跳过');
      return true;
    }
    if (!strokeIds.has(id)) {
      strokeIds.add(id);
      schedulePaint();
    }
    return true;
  }

  function commitStroke(ids, t) {
    if (state.layer === 'owner') return false;
    if (state.layer === 'army') {
      const mode = t === 'erase' ? 'clear' : (state.armyMode === 'clear' ? 'set' : state.armyMode);
      applyArmy(ids, mode, state.armyCountryMode, state.armyAmount);
      return true;
    }
    if (state.layer === 'resources') {
      const mode = t === 'erase' ? 'clear' : (state.resourceMode === 'clear' ? 'set' : state.resourceMode);
      applyResource(ids, state.resourceSlot, mode, state.resourceAmount);
      return true;
    }
    if (state.layer === 'waste') {
      applyWasteland(ids, t === 'erase' ? 'clear' : 'set');
      return true;
    }
    if (state.layer === 'stats') {
      const mode = t === 'erase' ? 'clear' : (state.statsMode === 'clear' ? 'set' : state.statsMode);
      applyStats(ids, state.statsField, mode, state.statsAmount);
      return true;
    }
    return false;
  }

  function onTap(hit, t) {
    if (state.layer !== 'hubs') return false;
    if (t === 'paint') {
      applyHub([hit.id], state.hubLevel, state.hubRange);
      return true;
    }
    if (t === 'erase') {
      applyHub([hit.id], 0, 1);
      return true;
    }
    return false;
  }

  function onEyedropper(id) {
    if (state.layer === 'owner') return false;
    const row = geometry.get(id);
    if (row?.sea === true) {
      setStatus('海区无此图层数据');
      return true;
    }
    if (state.layer === 'army') {
      const amt = armyTotals.get(id) || 0;
      state.armyAmount = amt;
      state.armyMode = 'set';
      setTool('paint');
      renderPanel();
      updateSummaryBar();
      setStatus('已吸取 ' + provinceLabel(id) + ' 驻军 ' + amt);
      return true;
    }
    if (state.layer === 'hubs') {
      const lv = hubInfo ? hubInfo.level(id) : 0;
      const rg = hubInfo ? hubInfo.range(id) : 0;
      if (lv > 0) {
        state.hubLevel = Math.min(3, lv);
        state.hubRange = Math.max(1, Math.min(3, rg || 1));
        setTool('paint');
        setStatus('已吸取 ' + provinceLabel(id) + ' 补给中心：等级 ' + state.hubLevel + ' · 范围 ' + state.hubRange);
      } else {
        setTool('erase');
        setStatus(provinceLabel(id) + ' 无补给中心，已切至擦除');
      }
      renderPanel();
      updateSummaryBar();
      return true;
    }
    if (state.layer === 'resources') {
      const amt = resourceReader ? resourceReader(id).value : 0;
      state.resourceAmount = amt;
      state.resourceMode = 'set';
      setTool('paint');
      renderPanel();
      updateSummaryBar();
      setStatus('已吸取 ' + studioProvinceResources[state.resourceSlot] + ' ' + amt);
      return true;
    }
    if (state.layer === 'waste') {
      const isW = getWasteland().has(id);
      setTool(isW ? 'paint' : 'erase');
      renderPanel();
      updateSummaryBar();
      setStatus('已吸取状态：' + (isW ? '荒地（画）' : '可用（擦）'));
      return true;
    }
    if (state.layer === 'stats') {
      const v = statsDoc?.provinces?.[id]?.[state.statsField];
      const prop = studioProvinceStatsFields.get(state.statsField);
      if (v === undefined) {
        state.statsMode = 'clear';
        setTool('erase');
        setStatus('已吸取 ' + (prop?.[0] || state.statsField) + '：沿用默认');
      } else {
        state.statsAmount = v;
        state.statsMode = 'set';
        setTool('paint');
        setStatus('已吸取 ' + (prop?.[0] || state.statsField) + '：' + v);
      }
      renderPanel();
      updateSummaryBar();
      return true;
    }
    return false;
  }

  // 9. 右侧面板：画笔参数面板（顶部） + 当前图层单省编辑
  function makeField(parent, labelText, control) {
    const wrap = document.createElement('label');
    wrap.className = 'mw-field';
    const span = document.createElement('span');
    span.className = 'mw-field-label';
    span.textContent = labelText;
    wrap.append(span, control);
    parent.append(wrap);
    return control;
  }

  function makeSelect(options, value, ariaLabel, onChange) {
    const sel = document.createElement('select');
    sel.setAttribute('aria-label', ariaLabel);
    for (const [v, text] of options) {
      const opt = document.createElement('option');
      opt.value = String(v);
      opt.textContent = text;
      sel.append(opt);
    }
    sel.value = String(value);
    sel.addEventListener('change', () => onChange(sel.value));
    return sel;
  }

  function makeNumber(value, min, max, step, ariaLabel, onInput) {
    const inp = document.createElement('input');
    inp.type = 'number';
    inp.value = String(value);
    if (min !== undefined) inp.min = String(min);
    if (max !== undefined) inp.max = String(max);
    inp.step = String(step);
    inp.setAttribute('aria-label', ariaLabel);
    inp.addEventListener('input', () => onInput(inp.value));
    inp.addEventListener('change', () => onInput(inp.value));
    return inp;
  }

  function renderBrushPanel(panelBody) {
    updateSummaryBar();
    if (state.layer === 'owner') return;
    const sec = document.createElement('div');
    sec.className = 'mw-section mw-brush-panel' + (state.brushPanelOpen ? '' : ' collapsed');

    const toggleBtn = document.createElement('button');
    toggleBtn.type = 'button';
    toggleBtn.className = 'mw-brush-panel-toggle';
    toggleBtn.setAttribute('aria-expanded', state.brushPanelOpen ? 'true' : 'false');
    toggleBtn.setAttribute('aria-label', state.brushPanelOpen ? '收起画笔参数' : '展开画笔参数');
    const toggleText = document.createElement('span');
    toggleText.className = 'mw-brush-panel-toggle-text';
    toggleText.textContent = buildSummaryText();
    const toggleCaret = document.createElement('span');
    toggleCaret.className = 'mw-brush-panel-toggle-caret';
    toggleCaret.setAttribute('aria-hidden', 'true');
    toggleCaret.textContent = state.brushPanelOpen ? '▴' : '▾';
    toggleBtn.append(toggleText, toggleCaret);
    toggleBtn.addEventListener('click', () => {
      state.brushPanelOpen = !state.brushPanelOpen;
      renderPanel();
    });
    sec.append(toggleBtn);

    const fieldsWrap = document.createElement('div');
    fieldsWrap.className = 'mw-brush-panel-fields';
    fieldsWrap.hidden = !state.brushPanelOpen;
    sec.append(fieldsWrap);

    const syncSummary = () => {
      toggleText.textContent = buildSummaryText();
      updateSummaryBar();
    };

    if (state.layer === 'army') {
      const modeSel = makeSelect(
        [['set', '设为'], ['add', '增加'], ['subtract', '减少'], ['clear', '清除']],
        state.armyMode, '驻军画笔模式',
        v => {
          state.armyMode = v;
          amtInp.disabled = v === 'clear';
          if (v === 'clear' && getTool() === 'paint') setTool('erase');
          else if (v !== 'clear' && getTool() === 'erase') setTool('paint');
          syncSummary();
        }
      );
      makeField(fieldsWrap, '模式', modeSel);

      const amtInp = makeNumber(state.armyAmount, 0, 2147483647, 1, '驻军画笔数量', v => {
        const n = Number(v);
        if (Number.isFinite(n) && n >= 0) state.armyAmount = Math.floor(n);
        syncSummary();
      });
      amtInp.disabled = state.armyMode === 'clear';
      makeField(fieldsWrap, '兵力', amtInp);

      const countrySel = makeSelect(
        [['owner', '按省份归属'], ['current', '当前国家']],
        state.armyCountryMode, '驻军归属国',
        v => { state.armyCountryMode = v; syncSummary(); }
      );
      makeField(fieldsWrap, '归属', countrySel);
    } else if (state.layer === 'hubs') {
      const lvSel = makeSelect(
        [['1', '1 级'], ['2', '2 级'], ['3', '3 级']],
        state.hubLevel, '补给中心等级',
        v => { state.hubLevel = Number(v) || 1; syncSummary(); }
      );
      makeField(fieldsWrap, '等级', lvSel);

      const rgSel = makeSelect(
        [['1', '1 圈'], ['2', '2 圈'], ['3', '3 圈']],
        state.hubRange, '补给中心范围',
        v => { state.hubRange = Number(v) || 1; syncSummary(); }
      );
      makeField(fieldsWrap, '范围', rgSel);
    } else if (state.layer === 'resources') {
      const resSel = makeSelect(
        studioProvinceResources.map((name, idx) => [String(idx), name]),
        state.resourceSlot, '画笔资源种类',
        v => {
          state.resourceSlot = Number(v) || 0;
          subSelect.value = String(state.resourceSlot);
          rebuildDataCaches();
          renderLegend();
          syncSummary();
          renderPanel();
          schedulePaint();
        }
      );
      makeField(fieldsWrap, '资源', resSel);

      const modeSel = makeSelect(
        [['set', '设为'], ['add', '增加'], ['clear', '清除']],
        state.resourceMode, '资源画笔模式',
        v => {
          state.resourceMode = v;
          amtInp.disabled = v === 'clear';
          if (v === 'clear' && getTool() === 'paint') setTool('erase');
          else if (v !== 'clear' && getTool() === 'erase') setTool('paint');
          syncSummary();
        }
      );
      makeField(fieldsWrap, '模式', modeSel);

      const amtInp = makeNumber(state.resourceAmount, 0, studioProvinceResourceMax, 1, '资源画笔数量', v => {
        const n = Number(v);
        if (Number.isFinite(n) && n >= 0) state.resourceAmount = Math.floor(n);
        syncSummary();
      });
      amtInp.disabled = state.resourceMode === 'clear';
      makeField(fieldsWrap, '数量', amtInp);
    } else if (state.layer === 'waste') {
      const hint = document.createElement('div');
      hint.className = 'mw-section-val';
      hint.textContent = '选择顶栏“画”（设荒地）或“擦”（设可用）划过陆省；首都与海区自动跳过。';
      fieldsWrap.append(hint);
    } else if (state.layer === 'stats') {
      const fieldSel = makeSelect(
        [...studioProvinceStatsFields].map(([k, p]) => [k, p[0]]),
        state.statsField, '画笔开局字段',
        v => {
          state.statsField = v;
          subSelect.value = v;
          const p = studioProvinceStatsFields.get(v);
          if (p && state.statsAmount > p[1]) state.statsAmount = p[1];
          rebuildDataCaches();
          renderLegend();
          syncSummary();
          renderPanel();
          schedulePaint();
        }
      );
      makeField(fieldsWrap, '字段', fieldSel);

      const prop = studioProvinceStatsFields.get(state.statsField) || ['数值', 100, true];
      const modeSel = makeSelect(
        [['set', '设为'], ['clear', '恢复默认']],
        state.statsMode, '数值画笔模式',
        v => {
          state.statsMode = v;
          amtInp.disabled = v === 'clear';
          if (v === 'clear' && getTool() === 'paint') setTool('erase');
          else if (v !== 'clear' && getTool() === 'erase') setTool('paint');
          syncSummary();
        }
      );
      makeField(fieldsWrap, '模式', modeSel);

      const amtInp = makeNumber(state.statsAmount, 0, prop[1], prop[2] ? 1 : 'any', '数值画笔设定值', v => {
        const n = Number(v);
        if (Number.isFinite(n) && n >= 0) state.statsAmount = prop[2] ? Math.floor(n) : n;
        syncSummary();
      });
      amtInp.disabled = state.statsMode === 'clear';
      makeField(fieldsWrap, '数值', amtInp);
    }

    panelBody.append(sec);
  }

  function renderProvinceSection(panelBody, id) {
    if (state.layer === 'owner') return;
    const world = getWorld();
    const geoRow = geometry?.get(id);
    const isSea = geoRow?.sea === true;
    const isWaste = getWasteland().has(id);
    const isCap = getCapitalSet().has(id);

    const sec = document.createElement('div');
    sec.className = 'mw-section mw-layer-province-sec';
    const lbl = document.createElement('div');
    lbl.className = 'mw-section-label';
    const layerTitle = MW_LAYER_DEFS.find(([k]) => k === state.layer)?.[1] || '';
    lbl.textContent = '此省' + layerTitle;
    sec.append(lbl);

    const valEl = document.createElement('div');
    valEl.className = 'mw-section-val';
    sec.append(valEl);

    if (state.layer === 'army') {
      const entries = armyDetails.get(id) || [];
      valEl.textContent = entries.length
        ? entries.map(e => mwCountryShortName(world, e.civ) + ' ' + e.army).join(' · ')
        : '当前无驻军';
      const inp = makeNumber(armyTotals.get(id) || state.armyAmount, 0, 2147483647, 1, '此省驻军数量', () => {});
      makeField(sec, '数量', inp);
      const row = document.createElement('div');
      row.className = 'mw-btn-row';
      const applyBtn = document.createElement('button');
      applyBtn.type = 'button';
      applyBtn.className = 'mw-primary';
      applyBtn.textContent = '仅改此省';
      applyBtn.disabled = isSea;
      applyBtn.addEventListener('click', () => applyArmy([id], 'set', state.armyCountryMode, inp.value));
      const clrBtn = document.createElement('button');
      clrBtn.type = 'button';
      clrBtn.textContent = '清除驻军';
      clrBtn.disabled = isSea;
      clrBtn.addEventListener('click', () => applyArmy([id], 'clear', state.armyCountryMode, 0));
      row.append(applyBtn, clrBtn);
      sec.append(row);
    } else if (state.layer === 'hubs') {
      const lv = hubInfo ? hubInfo.level(id) : 0;
      const rg = hubInfo ? hubInfo.range(id) : 0;
      valEl.textContent = lv > 0 ? ('等级 ' + lv + ' · 范围 ' + rg + ' 圈' + (isCap ? '（首都）' : '')) : '无补给中心';
      const lvSel = makeSelect([['1', '1 级'], ['2', '2 级'], ['3', '3 级']], lv > 0 ? Math.min(3, lv) : state.hubLevel, '此省补给等级', () => {});
      const rgSel = makeSelect([['1', '1 圈'], ['2', '2 圈'], ['3', '3 圈']], rg > 0 ? rg : state.hubRange, '此省补给范围', () => {});
      makeField(sec, '等级', lvSel);
      makeField(sec, '范围', rgSel);
      const row = document.createElement('div');
      row.className = 'mw-btn-row';
      const applyBtn = document.createElement('button');
      applyBtn.type = 'button';
      applyBtn.className = 'mw-primary';
      applyBtn.textContent = '仅改此省';
      applyBtn.disabled = isSea || isWaste;
      applyBtn.addEventListener('click', () => applyHub([id], lvSel.value, rgSel.value));
      const delBtn = document.createElement('button');
      delBtn.type = 'button';
      delBtn.textContent = '拆除';
      delBtn.disabled = lv <= 0;
      delBtn.addEventListener('click', () => applyHub([id], 0, 1));
      row.append(applyBtn, delBtn);
      sec.append(row);
    } else if (state.layer === 'resources') {
      const resName = studioProvinceResources[state.resourceSlot] || '资源';
      const info = resourceReader ? resourceReader(id) : { base: 0, override: 0, value: 0 };
      valEl.textContent = resName + ' ' + info.value + (info.override ? '（剧本覆盖，原 ' + info.base + '）' : '');
      const inp = makeNumber(info.value, 0, studioProvinceResourceMax, 1, '此省资源数量', () => {});
      makeField(sec, resName, inp);
      const row = document.createElement('div');
      row.className = 'mw-btn-row';
      const applyBtn = document.createElement('button');
      applyBtn.type = 'button';
      applyBtn.className = 'mw-primary';
      applyBtn.textContent = '仅改此省';
      applyBtn.disabled = isSea;
      applyBtn.addEventListener('click', () => applyResource([id], state.resourceSlot, 'set', inp.value));
      const clrBtn = document.createElement('button');
      clrBtn.type = 'button';
      clrBtn.textContent = '恢复原值';
      clrBtn.disabled = isSea || !info.override;
      clrBtn.addEventListener('click', () => applyResource([id], state.resourceSlot, 'clear', 0));
      row.append(applyBtn, clrBtn);
      sec.append(row);
    } else if (state.layer === 'waste') {
      valEl.textContent = isSea ? '海区' : (isWaste ? '荒地' : ('可用陆地' + (isCap ? '（首都）' : '')));
      const row = document.createElement('div');
      row.className = 'mw-btn-row';
      const setBtn = document.createElement('button');
      setBtn.type = 'button';
      setBtn.className = 'mw-primary';
      setBtn.textContent = '设为荒地';
      setBtn.disabled = isSea || isWaste || isCap;
      setBtn.addEventListener('click', () => applyWasteland([id], 'set'));
      const clrBtn = document.createElement('button');
      clrBtn.type = 'button';
      clrBtn.textContent = '设为可用';
      clrBtn.disabled = isSea || !isWaste;
      clrBtn.addEventListener('click', () => applyWasteland([id], 'clear'));
      row.append(setBtn, clrBtn);
      sec.append(row);
    } else if (state.layer === 'stats') {
      const prop = studioProvinceStatsFields.get(state.statsField) || ['数值', 100, true];
      const cur = statsDoc?.provinces?.[id]?.[state.statsField];
      valEl.textContent = prop[0] + '：' + (cur !== undefined ? cur : '沿用开局默认');
      const inp = makeNumber(cur !== undefined ? cur : state.statsAmount, 0, prop[1], prop[2] ? 1 : 'any', '此省开局数值', () => {});
      makeField(sec, prop[0], inp);
      const row = document.createElement('div');
      row.className = 'mw-btn-row';
      const applyBtn = document.createElement('button');
      applyBtn.type = 'button';
      applyBtn.className = 'mw-primary';
      applyBtn.textContent = '仅改此省';
      applyBtn.disabled = isSea;
      applyBtn.addEventListener('click', () => applyStats([id], state.statsField, 'set', inp.value));
      const clrBtn = document.createElement('button');
      clrBtn.type = 'button';
      clrBtn.textContent = '恢复默认';
      clrBtn.disabled = isSea || cur === undefined;
      clrBtn.addEventListener('click', () => applyStats([id], state.statsField, 'clear', 0));
      row.append(applyBtn, clrBtn);
      sec.append(row);
    }

    panelBody.append(sec);
  }

  function getStatusTool(t) {
    const layerLabel = MW_LAYER_DEFS.find(([k]) => k === state.layer)?.[1] || '';
    if (state.layer === 'owner') return '';
    if (t === 'view') return layerLabel + ' · 查看';
    if (t === 'eyedropper') return layerLabel + ' · 吸管';
    if (t === 'erase') {
      const map = { army: '清除驻军', hubs: '拆除', resources: '恢复默认', waste: '设可用', stats: '恢复默认' };
      return layerLabel + ' · 擦（' + (map[state.layer] || '擦除') + '）';
    }
    if (t === 'paint') {
      const map = { army: '驻军笔', hubs: '放置', resources: '资源笔', waste: '设荒地', stats: '数值笔' };
      return layerLabel + ' · 画（' + (map[state.layer] || '画笔') + '）';
    }
    return '';
  }

  function getModeBadge(t) {
    if (state.layer === 'owner') return '';
    return getStatusTool(t);
  }

  // 初始化状态
  populateSubSelect();
  syncToolButtonsForLayer();
  renderLegend();
  updateSummaryBar();

  return {
    setLayer,
    getLayer: () => state.layer,
    getProvinceFill,
    paintOverlay,
    paintLabels,
    isStrokeTool,
    isTapTool,
    strokeAt,
    commitStroke,
    onTap,
    onEyedropper,
    renderBrushPanel,
    renderProvinceSection,
    getStatusTool,
    getModeBadge,
    onRefreshWorld() {
      rebuildDataCaches();
      renderLegend();
      updateSummaryBar();
    },
    onPanelToggle() {
      updateSummaryBar();
    },
    onToolChange(nextTool) {
      if (nextTool === 'paint' || nextTool === 'erase') {
        state.brushPanelOpen = true;
      } else if (nextTool === 'view') {
        state.brushPanelOpen = false;
      }
      updateSummaryBar();
      if (state.layer !== 'owner') renderPanel();
    },
    destroy() {
      legendBox.remove();
      summaryBar.remove();
      layerSelect.remove();
      subSelect.remove();
    },
  };
}
