const studioSpiritBuilder = (() => {
  const EFFECT_OPS = [
    ['add', '增减 (add)', '增减'],
    ['percent', '百分比增减 (percent)', '按百分比增减'],
    ['set', '设为 (set)', '设为']
  ];
  const CONDITION_OPS = [
    ['>=', '≥ (>=)', '≥'],
    ['<=', '≤ (<=)', '≤'],
    ['==', '= (==)', '='],
    ['!=', '≠ (!=)', '≠'],
    ['>', '> (>)', '>'],
    ['<', '< (<)', '<']
  ];
  const EFFECT_OP_SET = new Set(EFFECT_OPS.map(item => item[0]));
  const CONDITION_OP_SET = new Set(CONDITION_OPS.map(item => item[0]));
  const NUMBER_RE = /^[+-]?(?:\d+(?:\.\d+)?|\.\d+)$/;

  const FALLBACK_CATALOG = {
    'manpower.available': ['可用人力', true, true],
    'support.base': ['基础战争支持度 %', true, false],
    'support.final': ['最终战争支持度 %', false, false],
    'diplomacy.points': ['外交点数', true, true],
    'move.points': ['政治点（每10单位为1 PP）', true, true],
    'technology.level': ['科技等级', true, false],
    'happiness': ['国家稳定度 / 快乐度 %', true, true],
    'factories.civilian': ['民用工厂总数', true, true],
    'factories.military': ['军用工厂总数', true, true],
    'stock.fuel': ['燃油库存', true, false],
    'stock.infantry': ['步兵装备库存', true, false],
    'stock.artillery': ['火炮库存', true, false],
    'stock.armor': ['装甲车辆库存', true, false],
    'economy.law': ['经济法案 (0民用-3总动员)', true, true],
    'conscription.law': ['征兵法案 (0-6)', true, true],
    'capitulation.progress': ['投降进度 (失地VP %)', false, false],
    'rate.navalWidth': ['海战宽度基础倍率 %', true, true],
    'effective.navalWidth': ['实际海战宽度（点）', false, true],
    'navy.commandSpirit': ['民族精神 · 海上联合指挥', true, true],
    'politics.neighborRelations': ['和平邻国关系', true, true],
    'navy.operationalDocks': ['在运船坞', false, true],
    'country.mobilizationReadiness': ['动员紧迫度（交战时为100）', false, true],
    'navy.freeDockSites': ['沿海船坞可放置空位', false, true],
    'navy.portAccess': ['可用港口（有＝1）', false, true],
    'politics.pp': ['政治点 PP', true, false],
    'world.tension': ['世界紧张度 %', true, false],
    'stock.trucks': ['运输车辆库存', true, false],
    'stock.support': ['支援器材库存', true, false],
    'rate.sailing': ['舰队航速基础倍率 %', true, false],
    'effective.sailing': ['舰队航速实际倍率 %', false, false],
    'rate.recovery': ['休整稳固度恢复基础倍率 %', true, false],
    'effective.recovery': ['休整稳固度恢复实际倍率 %', false, false],
    'rate.navalOutput': ['船坞产出基础倍率 %', true, false],
    'effective.navalOutput': ['船坞产出实际倍率 %', false, false],
    'rate.breakthrough': ['部队突破基础倍率 %', true, false],
    'effective.breakthrough': ['部队突破实际倍率 %', false, false],
    'army.stability': ['现役师平均稳固度（占各师上限 %）', true, false],
    'army.entrenchment': ['现役师平均堑壕进度（占各师上限 %）', true, false],
    'army.integrity': ['现役师平均完整度 %', false, false],
    'army.divisions': ['现役师团数', false, true],
    'army.personnel': ['现役师团总人数', false, true],
    'army.fronts': ['本国战线计划数', false, true],
    'navy.dockyards': ['船坞总数', true, true],
    'reserve.destroyer': ['预备队 · 驱逐舰', true, true],
    'reserve.cruiser': ['预备队 · 巡洋舰', true, true],
    'reserve.battleship': ['预备队 · 战列舰', true, true],
    'reserve.submarine': ['预备队 · 潜艇', true, true],
    'build.destroyer': ['驱逐舰建造进度 %', true, false],
    'build.cruiser': ['巡洋舰建造进度 %', true, false],
    'build.battleship': ['战列舰建造进度 %', true, false],
    'build.submarine': ['潜艇建造进度 %', true, false],
    'navy.ships': ['全国舰船总数', false, true],
    'navy.voyages': ['有航行命令的舰队数', false, true],
    'industry.overtime': ['加班剩余回合', true, true],
    'industry.ration': ['配给剩余回合', true, true],
    'industry.output': ['上次军工产出', false, false],
    'industry.lostGear': ['本回合已记录的装备损失', false, false],
    'research.slots': ['科研槽位（1–5）', true, true],
    'rate.research': ['科研基础速度 %', true, false],
    'research.boost': ['待用科研工作量', true, false],
    'stock.supply': ['军需储备（补充拥堵与战斗用量）', true, false]
  };

  function catalog() {
    if (typeof statCatalog === 'object' && statCatalog) return statCatalog;
    return FALLBACK_CATALOG;
  }

  function statEntries(isCondition) {
    const entries = Object.entries(catalog());
    return isCondition ? entries : entries.filter(([, spec]) => Boolean(spec[1]));
  }

  function validateRow(row, isCondition) {
    const cat = catalog();
    const key = String(row.key || '').trim();
    const op = String(row.op || '').trim();
    const rawVal = String(row.value ?? '').trim();
    if (!key) return '请选择统计项';
    const spec = cat[key];
    if (!spec) return '未知统计项：' + key;
    if (!isCondition && !spec[1]) return '「' + spec[0] + '」仅可用作条件';
    const ops = isCondition ? CONDITION_OP_SET : EFFECT_OP_SET;
    if (!ops.has(op)) return '不支持的运算符：' + (op || '空');
    if (!rawVal) return '请填写数值';
    if (!NUMBER_RE.test(rawVal)) return '数值格式无效：' + rawVal;
    const numeric = Number(rawVal);
    if (!Number.isFinite(numeric)) return '数值超出范围：' + rawVal;
    if (!isCondition && spec[2] && op !== 'percent' && !Number.isInteger(numeric)) {
      return '「' + spec[0] + '」需要整数';
    }
    return '';
  }

  function parseExpression(text, isCondition) {
    const rows = [];
    const unknown = [];
    const source = String(text || '');
    if (!source.trim()) return {rows, unknownText: ''};
    const parts = source.split(';');
    for (const part of parts) {
      const trimmed = part.trim();
      if (!trimmed) continue;
      const tokens = trimmed.split(/\s+/);
      if (tokens.length === 3) {
        const candidate = {key: tokens[0], op: tokens[1], value: tokens[2]};
        if (!validateRow(candidate, isCondition)) {
          rows.push(candidate);
          continue;
        }
      }
      unknown.push(trimmed);
    }
    return {rows, unknownText: unknown.join(';')};
  }

  function serializeExpression(rows, unknownText) {
    const parts = rows.map(row => String(row.key || '').trim() + ' ' + String(row.op || '').trim() + ' ' + String(row.value ?? '').trim());
    const extra = String(unknownText || '').trim();
    if (extra) {
      for (const seg of extra.split(';')) {
        const trimmed = seg.trim();
        if (trimmed) parts.push(trimmed);
      }
    }
    return parts.join(';');
  }

  function describeRow(row, isCondition) {
    const cat = catalog();
    const spec = cat[row.key];
    const rawLabel = spec ? spec[0] : row.key;
    const isPercentLabel = /\s*%$/.test(rawLabel);
    const cleanLabel = isPercentLabel ? rawLabel.replace(/\s*%$/, '') : rawLabel;
    const valText = String(row.value ?? '').trim();
    const numeric = Number(valText);
    if (isCondition) {
      const symbol = (CONDITION_OPS.find(item => item[0] === row.op) || [row.op, row.op, row.op])[2];
      return cleanLabel + ' ' + symbol + ' ' + valText + (isPercentLabel ? '%' : '');
    }
    if (row.op === 'add') {
      const signed = Number.isFinite(numeric) && numeric >= 0 && !valText.startsWith('+') ? '+' + valText : valText;
      return cleanLabel + ' ' + signed + (isPercentLabel ? '%' : '');
    }
    if (row.op === 'percent') {
      const signed = Number.isFinite(numeric) && numeric >= 0 && !valText.startsWith('+') ? '+' + valText : valText;
      return cleanLabel + ' ' + signed + '%（按比例）';
    }
    return cleanLabel + ' 设为 ' + valText + (isPercentLabel ? '%' : '');
  }

  function describeCombined(effectRows, conditionRows, effectUnknown, conditionUnknown, auraRows = [], auraUnknown = '') {
    const parts = [];
    if (effectRows.length) {
      parts.push(effectRows.map(row => describeRow(row, false)).join('；'));
    }
    if (auraRows.length) {
      parts.push('持续修正：' + auraRows.map(row => describeRow(row, false)).join('；'));
    }
    if (conditionRows.length) {
      parts.push('当 ' + conditionRows.map(row => describeRow(row, true)).join(' 且 ') + ' 时生效');
    }
    const extras = [];
    if (String(effectUnknown || '').trim()) extras.push('含原样保留效果');
    if (String(auraUnknown || '').trim()) extras.push('含原样保留持续修正');
    if (String(conditionUnknown || '').trim()) extras.push('含原样保留条件');
    if (!parts.length && !extras.length) return '未设置统计效果、条件或持续修正';
    if (!parts.length) return extras.join('、');
    return parts.join('；') + (extras.length ? '（' + extras.join('、') + '）' : '');
  }

  function ensureStyle() {
    if (document.getElementById('studio-spirit-builder-style')) return;
    const style = document.createElement('style');
    style.id = 'studio-spirit-builder-style';
    style.textContent = [
      '.studio-spirit-overlay{position:fixed;inset:0;z-index:50;display:grid;grid-template-rows:auto auto minmax(0,1fr);background:#f6f6ef;color:#22352e;font:14px/1.35 system-ui,sans-serif;overflow:hidden;box-sizing:border-box}',
      '.studio-spirit-overlay *{box-sizing:border-box}',
      '.studio-spirit-head{display:flex;align-items:center;gap:6px;padding:4px max(8px,env(safe-area-inset-right)) 4px max(8px,env(safe-area-inset-left));background:#e4e9df;border-bottom:1px solid #bec9bc;min-height:48px;flex-wrap:nowrap;overflow-x:auto;overflow-y:hidden}',
      '.studio-spirit-head button{min-height:44px;min-width:44px;padding:0 10px;white-space:nowrap;flex:none}',
      '.studio-spirit-title{font-weight:700;font-size:15px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0;flex:1 1 auto}',
      '.studio-spirit-tabs{display:flex;gap:4px;flex:none}',
      '.studio-spirit-tabs button[aria-selected="true"]{background:#285745;color:#fff;border-color:#285745}',
      '.studio-spirit-apply{background:#285745;color:#fff;border-color:#285745;font-weight:600}',
      '.studio-spirit-apply:disabled{opacity:.45;cursor:not-allowed}',
      '.studio-spirit-preview{padding:6px 10px;background:#edf0e6;border-bottom:1px solid #c9d1c5;display:flex;flex-direction:column;gap:3px;min-width:0;overflow:hidden}',
      '.studio-spirit-zh{font-size:13px;font-weight:600;color:#22352e;overflow-wrap:anywhere}',
      '.studio-spirit-code-details{margin:2px 0 0;padding:0;border:0;background:transparent}',
      '.studio-spirit-code-details>summary{font-size:12px;color:#3d5347;cursor:pointer;padding:2px 0;min-height:0;user-select:none}',
      '.studio-spirit-exprs{display:flex;flex-wrap:wrap;gap:6px 12px;font-size:12px;color:#3d5347;margin-top:4px}',
      '.studio-spirit-code{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;background:#fff;border:1px solid #cfd7cc;border-radius:4px;padding:1px 6px;word-break:break-all}',
      '.studio-spirit-error{color:#a12424;font-size:13px;font-weight:600;margin:0}',
      '.studio-spirit-body{min-height:0;overflow-y:auto;overflow-x:hidden;padding:8px 10px 14px;overscroll-behavior:contain}',
      '.studio-spirit-bar{display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap;margin-bottom:6px}',
      '.studio-spirit-bar button{min-height:44px;min-width:44px;padding:0 12px}',
      '.studio-spirit-note{font-size:12px;color:#526657}',
      '.studio-spirit-rows{display:flex;flex-direction:column;gap:6px}',
      '.studio-spirit-row{display:grid;grid-template-columns:minmax(100px,130px) minmax(160px,1.6fr) minmax(110px,130px) minmax(80px,96px) auto;gap:6px;align-items:center;padding:6px;background:#fff;border:1px solid #c9d1c5;border-radius:7px;max-width:100%}',
      '.studio-spirit-row input,.studio-spirit-row select{min-height:44px;width:100%;min-width:0;font:inherit;padding:4px 6px}',
      '.studio-spirit-row-invalid{border-color:#c93b3b;background:#fff6f6}',
      '.studio-spirit-row-actions{display:flex;gap:4px;flex:none}',
      '.studio-spirit-row-actions button{min-height:44px;min-width:44px;padding:0 8px}',
      '.studio-spirit-row-err{grid-column:1 / -1;color:#a12424;font-size:12px}',
      '.studio-spirit-unknown{margin-top:10px;padding:8px;background:#fff;border:1px solid #c9d1c5;border-radius:7px}',
      '.studio-spirit-unknown label{display:flex;flex-direction:column;gap:4px;font-size:13px;font-weight:600}',
      '.studio-spirit-unknown textarea{width:100%;min-height:56px;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:12px;padding:6px}',
      '@media(max-width:700px){.studio-spirit-row{grid-template-columns:minmax(0,1fr) minmax(0,1fr)}.studio-spirit-row-actions{grid-column:1 / -1;justify-content:flex-end}}'
    ].join('\n');
    document.head.appendChild(style);
  }

  function makeNode(tag, parent, text, className) {
    const node = document.createElement(tag);
    if (text != null) node.textContent = text;
    if (className) node.className = className;
    if (parent) parent.appendChild(node);
    return node;
  }

  function open(options = {}) {
    const auraField = options.auraField || null;
    const effectsField = options.effectsField || null;
    const whenField = options.whenField || null;
    const initialTab = options.focus === 'conditions'
      ? 'conditions'
      : options.focus === 'aura'
        ? 'aura'
        : 'effects';
    const spiritTitle = String(options.title || '民族精神').trim() || '民族精神';
    const hostDialog = (auraField || effectsField || whenField)?.closest?.('dialog') || document.querySelector('dialog.studio-parity[open]');
    const mountRoot = hostDialog || document.body;

    const existing = mountRoot.querySelector('.studio-spirit-overlay');
    if (existing) existing.remove();
    ensureStyle();

    const parsedAura = parseExpression(auraField ? auraField.value : '', false);
    const parsedEffects = parseExpression(effectsField ? effectsField.value : '', false);
    const parsedConditions = parseExpression(whenField ? whenField.value : '', true);

    const state = {
      tab: initialTab,
      aura: parsedAura.rows,
      effects: parsedEffects.rows,
      conditions: parsedConditions.rows,
      auraUnknown: parsedAura.unknownText,
      effectUnknown: parsedEffects.unknownText,
      conditionUnknown: parsedConditions.unknownText
    };

    const overlay = makeNode('div', mountRoot, null, 'studio-spirit-overlay');
    overlay.setAttribute('role', 'region');
    overlay.setAttribute('aria-label', '统计表达式可视化编辑器');
    overlay.dataset.studioSpiritOverlay = '1';

    const head = makeNode('div', overlay, null, 'studio-spirit-head');
    const cancelBtn = makeNode('button', head, '取消');
    cancelBtn.type = 'button';
    makeNode('span', head, '表达式 · ' + spiritTitle, 'studio-spirit-title');
    const tabs = makeNode('div', head, null, 'studio-spirit-tabs');
    tabs.setAttribute('role', 'tablist');
    const effectTabBtn = makeNode('button', tabs, '效果表达式');
    effectTabBtn.type = 'button';
    effectTabBtn.setAttribute('role', 'tab');
    const condTabBtn = makeNode('button', tabs, '条件表达式');
    condTabBtn.type = 'button';
    condTabBtn.setAttribute('role', 'tab');
    const auraTabBtn = makeNode('button', tabs, '持续修正');
    auraTabBtn.type = 'button';
    auraTabBtn.setAttribute('role', 'tab');
    const applyBtn = makeNode('button', head, '应用', 'studio-spirit-apply');
    applyBtn.type = 'button';

    const preview = makeNode('div', overlay, null, 'studio-spirit-preview');
    const zhLine = makeNode('div', preview, '', 'studio-spirit-zh');
    const codeDetails = makeNode('details', preview, null, 'studio-spirit-code-details');
    codeDetails.open = (window.innerHeight || 0) > 480;
    makeNode('summary', codeDetails, '详细信息（表达式原文）');
    const exprLine = makeNode('div', codeDetails, null, 'studio-spirit-exprs');
    const effectCodeWrap = makeNode('span', exprLine, '效果：');
    const effectCode = makeNode('code', effectCodeWrap, '（空）', 'studio-spirit-code');
    const condCodeWrap = makeNode('span', exprLine, '条件：');
    const condCode = makeNode('code', condCodeWrap, '（空）', 'studio-spirit-code');
    const auraCodeWrap = makeNode('span', exprLine, '持续修正：');
    const auraCode = makeNode('code', auraCodeWrap, '（空）', 'studio-spirit-code');
    const errorLine = makeNode('p', preview, '', 'studio-spirit-error');
    errorLine.setAttribute('role', 'alert');
    errorLine.hidden = true;

    const body = makeNode('div', overlay, null, 'studio-spirit-body');

    function close() {
      document.removeEventListener('keydown', onKeyDown, true);
      if (hostDialog) hostDialog.removeEventListener('cancel', onDialogCancel, true);
      overlay.remove();
    }

    function onKeyDown(event) {
      if (event.key === 'Escape') {
        event.preventDefault();
        event.stopImmediatePropagation();
        close();
      }
    }

    function onDialogCancel(event) {
      event.preventDefault();
      event.stopImmediatePropagation();
      close();
    }

    document.addEventListener('keydown', onKeyDown, true);
    if (hostDialog) hostDialog.addEventListener('cancel', onDialogCancel, true);

    cancelBtn.onclick = close;
    effectTabBtn.onclick = () => { state.tab = 'effects'; renderBody(); updatePreview(); };
    condTabBtn.onclick = () => { state.tab = 'conditions'; renderBody(); updatePreview(); };
    auraTabBtn.onclick = () => { state.tab = 'aura'; renderBody(); updatePreview(); };

    function collectErrors() {
      const errors = [];
      state.effects.forEach((row, index) => {
        const msg = validateRow(row, false);
        if (msg) errors.push('效果 #' + (index + 1) + '：' + msg);
      });
      state.conditions.forEach((row, index) => {
        const msg = validateRow(row, true);
        if (msg) errors.push('条件 #' + (index + 1) + '：' + msg);
      });
      state.aura.forEach((row, index) => {
        const msg = validateRow(row, false);
        if (msg) errors.push('持续修正 #' + (index + 1) + '：' + msg);
      });
      return errors;
    }

    function updatePreview() {
      effectTabBtn.textContent = '效果表达式 (' + state.effects.length + ')';
      condTabBtn.textContent = '条件表达式 (' + state.conditions.length + ')';
      auraTabBtn.textContent = '持续修正 (' + state.aura.length + ')';
      effectTabBtn.setAttribute('aria-selected', String(state.tab === 'effects'));
      condTabBtn.setAttribute('aria-selected', String(state.tab === 'conditions'));
      auraTabBtn.setAttribute('aria-selected', String(state.tab === 'aura'));

      const effText = serializeExpression(state.effects, state.effectUnknown);
      const condText = serializeExpression(state.conditions, state.conditionUnknown);
      const auraText = serializeExpression(state.aura, state.auraUnknown);
      effectCode.textContent = effText || '（空）';
      condCode.textContent = condText || '（空）';
      auraCode.textContent = auraText || '（空）';
      zhLine.textContent = describeCombined(
        state.effects, state.conditions, state.effectUnknown, state.conditionUnknown,
        state.aura, state.auraUnknown
      );

      const errors = collectErrors();
      if (errors.length) {
        errorLine.textContent = '无法应用：' + errors[0];
        errorLine.hidden = false;
        applyBtn.disabled = true;
      } else {
        errorLine.textContent = '';
        errorLine.hidden = true;
        applyBtn.disabled = false;
      }
    }

    function apply() {
      if (collectErrors().length) return;
      const effText = serializeExpression(state.effects, state.effectUnknown);
      const condText = serializeExpression(state.conditions, state.conditionUnknown);
      const auraText = serializeExpression(state.aura, state.auraUnknown);
      for (const [field, value] of [[effectsField, effText], [whenField, condText], [auraField, auraText]]) {
        if (!field) continue;
        field.value = value;
        field.dispatchEvent(new Event('input', {bubbles: true}));
        field.dispatchEvent(new Event('change', {bubbles: true}));
      }
      close();
    }

    applyBtn.onclick = apply;

    function buildRowEl(rows, index, isCondition, rowPrefix) {
      const row = rows[index];
      const entries = statEntries(isCondition);
      const ops = isCondition ? CONDITION_OPS : EFFECT_OPS;
      const prefix = rowPrefix || (isCondition ? '条件' : '效果');

      const wrap = makeNode('div', null, null, 'studio-spirit-row');
      wrap.dataset.spiritRow = String(index);

      const search = makeNode('input', wrap);
      search.type = 'search';
      search.placeholder = '搜索统计项';
      search.setAttribute('aria-label', prefix + ' ' + (index + 1) + ' 搜索统计项');

      const statSel = makeNode('select', wrap);
      statSel.setAttribute('aria-label', prefix + ' ' + (index + 1) + ' 统计项');
      for (const [key, spec] of entries) {
        const opt = makeNode('option', statSel, spec[0] + ' · ' + key);
        opt.value = key;
      }
      if (!entries.some(([key]) => key === row.key) && row.key) {
        const opt = makeNode('option', statSel, row.key);
        opt.value = row.key;
      }
      statSel.value = row.key;

      search.oninput = () => {
        const query = search.value.trim().toLowerCase();
        const opts = Array.from(statSel.options);
        if (!query) {
          for (const opt of opts) opt.hidden = false;
          return;
        }
        const matches = opts.filter(opt => (opt.textContent + ' ' + opt.value).toLowerCase().includes(query));
        if (matches.length === 1) {
          for (const opt of opts) opt.hidden = opt !== matches[0];
          if (statSel.value !== matches[0].value) {
            statSel.value = matches[0].value;
            row.key = statSel.value;
            refreshRowState();
          }
          return;
        }
        const matchSet = new Set(matches);
        for (const opt of opts) opt.hidden = !matchSet.has(opt) && !opt.selected;
      };

      const opSel = makeNode('select', wrap);
      opSel.setAttribute('aria-label', prefix + ' ' + (index + 1) + (isCondition ? ' 比较' : ' 运算'));
      for (const [opVal, opLabel] of ops) {
        const opt = makeNode('option', opSel, opLabel);
        opt.value = opVal;
      }
      opSel.value = row.op;

      const valInput = makeNode('input', wrap);
      valInput.type = 'text';
      valInput.inputMode = 'decimal';
      valInput.placeholder = '数值';
      valInput.value = String(row.value ?? '');
      valInput.setAttribute('aria-label', prefix + ' ' + (index + 1) + ' 数值');

      const actions = makeNode('div', wrap, null, 'studio-spirit-row-actions');
      const upBtn = makeNode('button', actions, '↑');
      upBtn.type = 'button';
      upBtn.setAttribute('aria-label', '上移');
      upBtn.disabled = index === 0;
      upBtn.onclick = () => {
        if (index <= 0) return;
        const moved = rows[index];
        rows[index] = rows[index - 1];
        rows[index - 1] = moved;
        renderBody();
        updatePreview();
      };

      const downBtn = makeNode('button', actions, '↓');
      downBtn.type = 'button';
      downBtn.setAttribute('aria-label', '下移');
      downBtn.disabled = index === rows.length - 1;
      downBtn.onclick = () => {
        if (index >= rows.length - 1) return;
        const moved = rows[index];
        rows[index] = rows[index + 1];
        rows[index + 1] = moved;
        renderBody();
        updatePreview();
      };

      const delBtn = makeNode('button', actions, '删除');
      delBtn.type = 'button';
      delBtn.setAttribute('aria-label', '删除行');
      delBtn.onclick = () => {
        rows.splice(index, 1);
        renderBody();
        updatePreview();
      };

      const rowErr = makeNode('div', wrap, '', 'studio-spirit-row-err');
      rowErr.hidden = true;

      function refreshRowState() {
        const msg = validateRow(row, isCondition);
        rowErr.textContent = msg;
        rowErr.hidden = !msg;
        wrap.classList.toggle('studio-spirit-row-invalid', Boolean(msg));
        updatePreview();
      }

      statSel.onchange = () => { row.key = statSel.value; refreshRowState(); };
      opSel.onchange = () => { row.op = opSel.value; refreshRowState(); };
      valInput.oninput = () => { row.value = valInput.value; refreshRowState(); };

      const initMsg = validateRow(row, isCondition);
      if (initMsg) {
        rowErr.textContent = initMsg;
        rowErr.hidden = false;
        wrap.classList.add('studio-spirit-row-invalid');
      }
      return wrap;
    }

    function renderBody() {
      body.replaceChildren();
      const isCondition = state.tab === 'conditions';
      const isAura = state.tab === 'aura';
      const rows = isCondition ? state.conditions : isAura ? state.aura : state.effects;
      const rowPrefix = isCondition ? '条件' : isAura ? '持续修正' : '效果';
      const bar = makeNode('div', body, null, 'studio-spirit-bar');
      makeNode(
        'span',
        bar,
        isCondition
          ? '行间关系：全部满足（每条条件均需成立）'
          : isAura
            ? '精神存续期间持续生效的统计倍率修正'
            : '每回合按顺序执行各条统计效果',
        'studio-spirit-note'
      );
      const addBtn = makeNode('button', bar, isCondition ? '+ 添加条件' : isAura ? '+ 添加持续修正' : '+ 添加效果');
      addBtn.type = 'button';
      addBtn.onclick = () => {
        const defaultKey = isCondition ? 'support.base' : isAura ? 'rate.breakthrough' : 'happiness';
        const fallbackKey = statEntries(isCondition)[0]?.[0] || defaultKey;
        const key = catalog()[defaultKey] ? defaultKey : fallbackKey;
        rows.push({key, op: isCondition ? '>=' : 'add', value: isCondition ? '50' : '5'});
        renderBody();
        updatePreview();
      };

      const listEl = makeNode('div', body, null, 'studio-spirit-rows');
      if (!rows.length) {
        makeNode(
          'p',
          listEl,
          isCondition
            ? '暂无统计条件，点击「+ 添加条件」新增。'
            : isAura
              ? '暂无持续修正，点击「+ 添加持续修正」新增。'
              : '暂无统计效果，点击「+ 添加效果」新增。',
          'studio-spirit-note'
        );
      } else {
        rows.forEach((_, idx) => listEl.appendChild(buildRowEl(rows, idx, isCondition, rowPrefix)));
      }

      const unknownVal = isCondition ? state.conditionUnknown : isAura ? state.auraUnknown : state.effectUnknown;
      const unknownBox = makeNode('div', body, null, 'studio-spirit-unknown');
      const unknownLabel = makeNode('label', unknownBox, '无法识别的部分（原样保留）');
      const unknownArea = makeNode('textarea', unknownLabel);
      unknownArea.value = unknownVal;
      unknownArea.placeholder = '无（无法解析的表达式片段会保留在此并拼回结果）';
      unknownArea.setAttribute('aria-label', '无法识别的部分（原样保留）');
      unknownArea.oninput = () => {
        if (isCondition) state.conditionUnknown = unknownArea.value;
        else if (isAura) state.auraUnknown = unknownArea.value;
        else state.effectUnknown = unknownArea.value;
        updatePreview();
      };
    }

    renderBody();
    updatePreview();
    return {overlay, close};
  }

  return {
    EFFECT_OPS,
    CONDITION_OPS,
    parseExpression,
    serializeExpression,
    validateRow,
    describeRow,
    describeCombined,
    open
  };
})();
