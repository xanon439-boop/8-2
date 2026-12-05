const studioIndustryData = (() => {
  const m = studioSettingsData;
  const prefix = m.packageName;
  const uid = '0000000000000001';
  const countryType = prefix + 'IndustryRules$Country';
  const siteType = prefix + 'IndustryRules$Site';
  const factoryType = prefix + 'IndustryRules$Factory';
  const researchType = prefix + 'Research$State';
  const economy = ['民用经济', '部分动员', '战时动员', '总动员'];
  const conscription = ['非军事化国家', '志愿兵役制', '有限征兵', '广泛征兵', '按需求服役', '所有成年人服役', '榨干人力'];
  const goods = ['步兵装备', '火炮', '运输车辆', '装甲车辆', '支援器材', '燃油'];
  const optional = (object, field) => m.has(object, field) ? get(object, field) : null;
  const scalar = (object, field, kind, fallback) => m.has(object, field) ? m.numberAt(object, field, kind) : fallback;
  const intValue = object => m.numberAt(object, 'value', 'I');
  const rows = value => value ? list(value) : [];
  const record = (graph, type, fields) => Wire.instantiate(
    m.descriptor(graph, type, uid, [...fields].sort((a, b) =>
      Number('L['.includes(a[0])) - Number('L['.includes(b[0])) || (a[1] < b[1] ? -1 : a[1] > b[1] ? 1 : 0))));

  function put(graph, object, field, kind, value, namespace) {
    if (!m.has(object, field)) {
      const initial = 'L['.includes(kind) ? null : m.raw(kind, 0);
      m.addField(graph, object.d.name, m.entry(kind, field, namespace), initial);
      if (!m.has(object, field)) object.parts.find(part => part.d === object.d).vals[field] = initial;
    }
    set(object, field, 'L['.includes(kind) ? value : m.raw(kind, value));
  }
  function array(graph, kind, values) {
    const name = kind === 's' ? '[Ljava.lang.String;' : '[' + kind;
    const serial = {s:'add256e7e91d7b47', I:'4dba602676eab2a5', D:'3ea68c14ab635a1e'}[kind];
    const d = m.descriptor(graph, name, serial, []);
    if (kind === 's') return {t:117, d, n:values.length, items:values.map(value => value == null ? null : Wire.str(value))};
    const width = kind === 'D' ? 8 : 4;
    const bytes = new Uint8Array(width * values.length);
    values.forEach((value, index) => bytes.set(m.raw(kind, value), width * index));
    return {t:117, d, n:values.length, items:bytes};
  }
  function arrayValues(node, kind) {
    if (!node) return [];
    if (kind === 's') return node.items.map(item => item?.s ?? null);
    return Array.from({length:node.n}, (_, index) => kind === 'I'
      ? m.view(node.items).getInt32(index * 4) : m.view(node.items).getFloat64(index * 8));
  }
  function mapRows(node) {
    if (!node) return [];
    const p = node.parts.find(part => part.d.name === 'java.util.HashMap');
    const block = p?.ann[0];
    m.require(block?.t === 119 && block.b?.length === 8
      && m.view(block.b).getInt32(4) * 2 + 1 === p.ann.length, '原生 HashMap 格式不符');
    const result = [];
    for (let i = 1; i < p.ann.length; i += 2) result.push([p.ann[i], p.ann[i + 1]]);
    return result;
  }
  function nativeMap(graph, original, values) {
    const type = m.descriptor(graph, 'java.util.HashMap', '0507dac1c31660d1', [['F','loadFactor'], ['I','threshold']], 3);
    const output = original ? m.shallowCopy(original) : Wire.instantiate(type);
    const p = output.parts.find(part => part.d.name === 'java.util.HashMap');
    const factor = original ? m.numberAt(output, 'loadFactor', 'F') : .75;
    m.require(factor > 0 && Number.isFinite(factor), '原生 HashMap 负载因子无效');
    let capacity = 16;
    while (capacity * factor < values.length) capacity *= 2;
    const block = new Uint8Array(8);
    m.view(block).setInt32(0, capacity);
    m.view(block).setInt32(4, values.length);
    set(output, 'loadFactor', m.raw('F', factor));
    set(output, 'threshold', m.raw('I', Math.floor(capacity * factor)));
    p.ann = [{t:119, b:block}, ...values.flat()];
    return output;
  }
  function intMapPut(graph, object, field, id, value) {
    const old = optional(object, field);
    const table = mapRows(old);
    const index = table.findIndex(([key]) => intValue(key) === id);
    if (value == null && index >= 0) table.splice(index, 1);
    if (value != null) {
      const next = [m.boxed(graph, 'I', id), value];
      if (index >= 0) table[index] = next;
      else table.push(next);
    }
    put(graph, object, field, 'L', nativeMap(graph, old, table), 'java.util.Map');
  }
  function flagSetEntries(node) {
    if (!node) return [];
    const p = node.parts.find(part => part.d.name === 'java.util.HashSet');
    const block = p?.ann[0];
    m.require(block?.b?.length === 12 && m.view(block.b).getInt32(8) === p.ann.length - 1,
      '科研完成表格式不符');
    return p.ann.slice(1).map(value => value.s);
  }
  function nativeSet(graph, original, values) {
    const base = m.descriptor(graph, 'java.util.HashSet', 'ba44859596b8b734', [], 3);
    const type = m.descriptor(graph, 'java.util.LinkedHashSet', 'd86cd75a95dd2a1e', [], 2, base);
    const output = original ? m.shallowCopy(original) : Wire.instantiate(type);
    const p = output.parts.find(part => part.d.name === 'java.util.HashSet');
    const block = new Uint8Array(12);
    let capacity = 16;
    while (capacity * .75 < values.length) capacity *= 2;
    m.view(block).setInt32(0, capacity);
    m.view(block).setFloat32(4, .75);
    m.view(block).setInt32(8, values.length);
    p.ann = [{t:119, b:block}, ...values.map(Wire.str)];
    return output;
  }

  const data = (graph, country) => rows(optional(graph.root, 'initialCountrySetup'))[country - 1] ?? null;
  const industry = (graph, country) => optional(data(graph, country), 'industry');
  function mutableIndustry(graph, country, edit) {
    m.dataRow(graph, country - 1, data => {
      const old = optional(data, 'industry');
      const state = old ? m.shallowCopy(old) : record(graph, countryType, [
        ['Z','armorScale229'], ['D','consumerOffset'], ['[','equipmentOutput','[D'], ['Z','equipmentReady'],
        ['[','equipmentStock','[D'], ['I','initialConscription'], ['I','initialEconomy'], ['Z','initialized'],
        ['I','kitSchema398q'], ['I','politicalPointsEncoded'], ['D','repairShare'], ['Z','scenarioLaws'],
        ['L','sites','java.util.Map'], ['D','stock'], ['I','turn'],
      ]);
      if (!old) {
        for (const [field, kind, value] of [['armorScale229','Z',true], ['equipmentReady','Z',true],
          ['repairShare','D',.25], ['kitSchema398q','I',2], ['turn','I',-2147483648]]) {
          put(graph, state, field, kind, value);
        }
        for (const field of ['equipmentStock','equipmentOutput']) {
          put(graph, state, field, '[', array(graph, 'D', Array(6).fill(0)), '[D');
        }
        put(graph, state, 'sites', 'L', nativeMap(graph, null, []), 'java.util.Map');
      }
      edit(state, data);
      put(graph, data, 'industry', 'L', state, countryType);
    });
  }
  function owning(provinces, country, id) {
    m.require(Number.isInteger(id) && id >= 0 && id < provinces.owners.length
      && provinces.owners[id] === country && !provinces.waste.has(id), '请选择该国拥有的非荒地省份');
  }
  function readProvinces() {
    const owners = of(studioGraph('_PD').root, 'lProvinceOwners').map(intValue);
    const waste = studioDoc('_W')?.bytes ? new Set(of(studioGraph('_W').root, 'lWastelandProvincesIDs').map(intValue)) : new Set();
    return {owners, waste};
  }
  const sites = industry => mapRows(optional(industry, 'sites')).map(([id, site]) => [intValue(id), site]);
  const factories = site => rows(optional(site, 'factories'));
  const isMilitary = factory => scalar(factory, 'military', 'Z', false);
  function editFactoryCount(graph, source, military, wanted) {
    let count = source.filter(row => isMilitary(row) === military).length;
    const result = [...source];
    for (let i = result.length - 1; i >= 0 && count > wanted; i--) {
      if (isMilitary(result[i]) === military) {
        result.splice(i, 1);
        count--;
      }
    }
    while (count < wanted) {
      const factory = record(graph, factoryType, [['D','efficiency'],['D','health'],['Z','manualEquipment'],
        ['Z','military'],['Z','openingAssigned398z'],['I','product'],['I','rifleLine350']]);
      for (const [field, kind, value] of [['efficiency','D',.5], ['health','D',1], ['military','Z',military]]) {
        put(graph, factory, field, kind, value);
      }
      result.push(factory);
      count++;
    }
    return result;
  }
  function configureSite(graph, industryState, country, province, edits) {
    const original = sites(industryState).find(([key]) => key === province)?.[1];
    const site = original ? m.shallowCopy(original) : record(graph, siteType, [
      ['I','controller'],['L','factories','java.util.List'],['I','flips'],
      ['L','job',prefix + 'IndustryRules$Job'],['I','province'],['I','slotBase292'],['I','slots'],
    ]);
    let existing = factories(site);
    const civil = edits.civil ?? existing.filter(factory => !isMilitary(factory)).length;
    const military = edits.military ?? existing.filter(isMilitary).length;
    const previousSlots = scalar(site, 'slots', 'I', 0);
    const slots = edits.slots ?? previousSlots;
    m.require(civil + military <= slots, '民工和军工合计超过省份工业槽位');
    existing = editFactoryCount(graph, editFactoryCount(graph, existing, false, civil), true, military);
    if (edits.health !== undefined || edits.efficiency !== undefined) {
      existing = existing.map(factory => {
        const revised = m.shallowCopy(factory);
        if (edits.health !== undefined) put(graph, revised, 'health', 'D', edits.health);
        if (edits.efficiency !== undefined) put(graph, revised, 'efficiency', 'D', edits.efficiency);
        return revised;
      });
    }
    for (const [field, value] of [['controller', country], ['province', province], ['slots', slots]]) {
      put(graph, site, field, 'I', value);
    }
    if (slots !== previousSlots) put(graph, site, 'slotBase292', 'I', 0);
    put(graph, site, 'factories', 'L', m.arrayList(graph, existing), 'java.util.List');
    intMapPut(graph, industryState, 'sites', province, site);
    put(graph, industryState, 'initialized', 'Z', true);
  }
  function editNationalSites(graph, state, country, provinces, civil, military, efficiency) {
    const editable = sites(state).filter(([id, site]) => provinces.owners[id] === country
      && !provinces.waste.has(id) && scalar(site, 'controller', 'I', country) === country);
    const desired = editable.map(([id, site]) => [id, scalar(site, 'slots', 'I', 0),
      factories(site).filter(factory => !isMilitary(factory)).length, factories(site).filter(isMilitary).length]);
    const targets = [civil, military];
    for (const [index, target] of targets.entries()) {
      if (target === undefined) continue;
      let remove = desired.reduce((sum, row) => sum + row[index + 2], 0) - target;
      for (const row of [...desired].reverse()) {
        if (remove <= 0) break;
        const shift = Math.min(remove, row[index + 2]);
        row[index + 2] -= shift;
        remove -= shift;
      }
    }
    for (const [index, target] of targets.entries()) {
      if (target === undefined) continue;
      let add = target - desired.reduce((sum, row) => sum + row[index + 2], 0);
      for (const row of desired) {
        if (add <= 0) break;
        const shift = Math.min(add, Math.max(0, row[1] - row[2] - row[3]));
        row[index + 2] += shift;
        add -= shift;
      }
      m.require(add === 0, '本国已设省份的剩余工业槽不足，请先设置省份槽位');
    }
    for (const [id, , civil, military] of desired) {
      configureSite(graph, state, country, id, {civil, military, efficiency});
    }
  }
  function warBase(graph, country, amount) {
    const root = graph.root;
    const row = rows(optional(root, 'initialWarBases'));
    while (row.length < m.countries(graph).length) row.push(null);
    row[country - 1] = m.boxed(graph, 'F', amount);
    put(graph, root, 'initialWarBases', 'L', m.arrayList(graph, row), 'java.util.List');
  }
  function setGoods(graph, country, goodsChanges) {
    mutableIndustry(graph, country, (state, data) => {
      const current = arrayValues(optional(data, 'initialEquipment'), 'D');
      const fromIndustry = arrayValues(optional(state, 'equipmentStock'), 'D');
      while (current.length < goods.length) current.push(fromIndustry[current.length] ?? 0);
      while (fromIndustry.length < goods.length) fromIndustry.push(0);
      for (const [id, value] of goodsChanges) {
        current[id] = value;
        fromIndustry[id] = value;
        if (id === 5) put(graph, state, 'stock', 'D', value);
      }
      put(graph, data, 'initialEquipment', '[', array(graph, 'D', current), '[D');
      put(graph, state, 'equipmentStock', '[', array(graph, 'D', fromIndustry), '[D');
    });
  }
  function setClaim(graph, country, target, progress) {
    m.require(Number.isInteger(target) && target >= 1 && target <= m.countries(graph).length && target !== country,
      '宣称目标须为另一现有国家');
    m.dataRow(graph, country - 1, data => {
      const list = rows(optional(data, 'initialClaimTargets')).filter(key => intValue(key) !== target);
      if (progress !== null) list.push(m.boxed(graph, 'I', target));
      put(graph, data, 'initialClaimTargets', 'L', m.arrayList(graph, list), 'java.util.List');
      const previous = optional(data, 'initialClaimProgress');
      if (Array.isArray(progress) || previous) {
        intMapPut(graph, data, 'initialClaimProgress', target, Array.isArray(progress) ? array(graph, 'I', progress) : null);
      }
    });
  }
  function setDmz(graph, country, provinces, id, duration) {
    owning(provinces, country, id);
    m.dataRow(graph, country - 1, data => {
      const list = rows(optional(data, 'initialDmzProvinces')).filter(key => intValue(key) !== id);
      if (duration !== null) list.push(m.boxed(graph, 'I', id));
      put(graph, data, 'initialDmzProvinces', 'L', m.arrayList(graph, list), 'java.util.List');
      intMapPut(graph, data, 'initialDmzDuration', id, duration === null ? null : m.boxed(graph, 'I', duration));
    });
  }
  function research(graph, country) {
    const state = optional(data(graph, country), 'researchStart');
    return {state, slots:scalar(state, 'slots', 'I', 2), done:flagSetEntries(optional(state, 'done')),
      running:arrayValues(optional(state, 'running'), 's')};
  }
  function setResearch(graph, country, slots, done, running) {
    const previous = research(graph, country).state;
    const state = previous ? m.shallowCopy(previous) : record(graph, researchType, [
      ['L','done','java.util.Set'], ['I','lastTurn'], ['[','running','[Ljava.lang.String;'],
      ['I','slots'], ['D','speed'],
    ]);
    if (!previous) {
      put(graph, state, 'lastTurn', 'I', -2147483648);
      put(graph, state, 'speed', 'D', 100);
    }
    put(graph, state, 'slots', 'I', slots);
    put(graph, state, 'done', 'L', nativeSet(graph, optional(state, 'done'), done), 'java.util.Set');
    const projects = [...running];
    while (projects.length < Math.max(4, slots)) projects.push(null);
    put(graph, state, 'running', '[', array(graph, 's', projects), '[Ljava.lang.String;');
    m.dataRow(graph, country - 1, data => put(graph, data, 'researchStart', 'L', state, researchType));
  }
  return {economy, conscription, goods, optional, scalar, intValue, rows, put, mapRows, arrayValues, data, industry,
    mutableIndustry, owning, readProvinces, sites, factories, isMilitary, configureSite, editNationalSites,
    warBase, setGoods, setClaim, setDmz, research, setResearch};
})();

function studioIndustry(panel, section) {
  const m = studioSettingsData;
  const d = studioIndustryData;
  const note = el('p', panel);
  note.setAttribute('role','status');
  if (!studioDoc('')?.bytes || !studioDoc('_PD')?.bytes) {
    note.textContent = '请先打开包含主文件及省份归属的剧本。';
    return;
  }
  const all = m.countries(studioGraph(''));
  if (!all.length) {
    note.textContent = '剧本没有国家。';
    return;
  }
  function group(p, text) {
    const area = el('fieldset', p);
    el('legend', area, text);
    return area;
  }
  function control(p, label, value, type = 'number') {
    const field = el('input', el('label', p, label));
    field.setAttribute('aria-label', label);
    field.type = type;
    if (type === 'checkbox') field.checked = !!value;
    else field.value = value ?? '';
    if (type === 'number') field.step = 'any';
    return field;
  }
  function option(parent, key, label) {
    const field = el('option', parent, label);
    field.value = key;
    return field;
  }
  function choice(p, label, choices) {
    const field = el('select', el('label', p, label));
    field.setAttribute('aria-label', label);
    for (const [key, label] of choices) option(field, key, label);
    return field;
  }
  function action(p, caption, run) {
    const item = btn(p, caption, async () => {
      item.disabled = true;
      try {
        await run();
        note.textContent = '已应用修改';
        note.className = '';
      } catch (error) {
        note.textContent = error.message;
        note.className = 'error';
      } finally {
        item.disabled = false;
      }
    });
    return item;
  }
  function numeric(node, label, min, max, integer = true) {
    return m.numeric(node.value, label, min, max, integer);
  }
  function fixture() {
    const current = studioGraph('');
    const actual = m.countries(current);
    m.require(actual.length === all.length && actual.every((tag, index) => all[index] === tag),
      '国家名单已改变，请重新打开本页');
    return current;
  }
  async function commit(run) {
    const graph = fixture();
    run(graph);
    await studioSave('', Wire.pack(graph.root));
  }
  const nationChoices = all.map((tag, index) => [index + 1, '#' + (index + 1) + ' ' + tag]);
  const countrySelect = choice(panel, '编辑国家', nationChoices);
  countrySelect.dataset.studioNav = '1';
  const body = el('div', panel);
  let country = studioEditorCountry(panel, all);
  countrySelect.value = String(country);
  if (typeof studioCountryFilter === 'function') studioCountryFilter(countrySelect);
  let copiedFields;
  let catalogue = new Map();

  function readResearch(text) {
    const json = JSON.parse(text.replace(/"(?:\\.|[^"\\])*"|\/\/[^\n]*|\/\*[\s\S]*?\*\//g,
      token => token[0] === '"' ? token : ''));
    m.require(Array.isArray(json.projects), '科研目录未包含 projects 列表');
    catalogue = new Map();
    for (const project of json.projects) {
      m.require(typeof project.id === 'string' && /^[a-zA-Z0-9_./-]{1,160}$/u.test(project.id)
        && !catalogue.has(project.id), '科研目录有无效项目 ID');
      catalogue.set(project.id, project);
    }
  }
  if (typeof studioReference === 'function') {
    const reference = studioReference('frontline/research.json');
    if (reference) {
      try { readResearch(new TextDecoder().decode(reference)); }
      catch (error) { note.textContent = error.message; }
    }
  }
  const fieldValue = field => field.type === 'checkbox' ? field.checked : field.value;

  function inputs(p, specs) {
    return specs.map(([key, label, seed, decode, settings]) => {
      const node = settings?.options ? choice(p, label, settings.options)
        : control(p, label, seed, settings?.type || 'number');
      if (settings?.options) node.value = seed;
      return {key, node, original: fieldValue(node), decode};
    });
  }
  function saveFields(fields) {
    const delta = new Map();
    for (const field of fields) {
      const value = fieldValue(field.node);
      if (field.original !== value) delta.set(field.key, field.decode(field.node));
    }
    return delta;
  }
  function accept(fields) {
    for (const field of fields) field.original = fieldValue(field.node);
  }
  function setupValues(p) {
    const graph = fixture();
    const state = d.industry(graph, country);
    const row = d.data(graph, country);
    const laws = d.scalar(state, 'scenarioLaws', 'Z', false);
    const war = d.rows(d.optional(graph.root,'initialWarBases'))[country - 1];
    const manpower = d.optional(row,'initialManpower');
    const currency = m.countryValue(graph, 'lStartingMoney', country - 1, 'I');
    const diplo = d.optional(row, 'initialDiplomacyPoints');
    const pp = d.scalar(state, 'politicalPointsEncoded', 'I', 0);
    const ppMax = 2000;
    const stores = d.arrayValues(d.optional(row,'initialEquipment'),'D');
    const startFuel = stores[5] ?? d.scalar(state,'stock','D',0);
    const stability = m.countrySetupValue(graph, country - 1, 'initialStability370', 'F', null);
    const fields = inputs(p, [
      ['war', '基础战争支持度（%）', war == null ? 50 : m.numberAt(war,'value','F'), n => numeric(n,'战争支持度',0,100,false)],
      ['manpower', '可用人力（留空沿用默认）', manpower ? m.numberAt(manpower,'value','J') : '',
        n => n.value === '' ? null : numeric(n,'人力',0,Number.MAX_SAFE_INTEGER)],
      ['law', '指定开局法案', laws, n => n.checked, {type:'checkbox'}],
      ['initialEconomy', '开局经济法案', d.scalar(state,'initialEconomy','I',0), n => numeric(n,'经济法',0,3),
        {options:d.economy.map((label,index) => [index,label])}],
      ['initialConscription', '开局征兵法案', d.scalar(state,'initialConscription','I',0), n => numeric(n,'征兵法',0,6),
        {options:d.conscription.map((label,index) => [index,label])}],
      ['fuel', '初始燃油', startFuel, n => numeric(n,'燃油',0,1e12,false)],
      ['consumerOffset', '消费品修正（百分点）', d.scalar(state,'consumerOffset','D',0) * 100,
        n => numeric(n,'消费品修正',-35,40,false)/100],
      ['repairShare', '自动修复使用产能（%）', d.scalar(state,'repairShare','D',.25) * 100,
        n => numeric(n,'自动修复',0,100,false)/100],
      ['cash', '初始国库（留空继承全局）', currency === m.standardMoney ? '' : currency,
        n => n.value === '' ? m.standardMoney : numeric(n,'初始国库',-2147483648,2147483647)],
      ['diplo', '初始外交点（留空沿用时代）', diplo ? d.intValue(diplo) : '',
        n => n.value === '' ? null : numeric(n,'外交点',0,2147483647)],
      ['politicalPointsEncoded', '开局政治点数（PP）', pp > 0 ? (pp - 1) / 10 : '', n => {
        if (n.value === '') return 0;
        const points = numeric(n, '政治点数', 0, ppMax, false);
        const tenths = Math.round(points * 10);
        m.require(tenths / 10 === points, '政治点数最多保留一位小数');
        return tenths + 1;
      }],
      ['stability', '开局政治稳定度（%）', stability == null ? '' : Math.round(stability * 1e6) / 1e4,
        n => n.value === '' ? null : numeric(n,'政治稳定度',1,100,false)/100],
    ]);
    const ppField = fields.find(field => field.key === 'politicalPointsEncoded').node;
    ppField.min = '0';
    ppField.max = String(ppMax);
    ppField.step = '0.1';
    action(p, '应用国家工业与法案', async () => {
      const delta = saveFields(fields);
      if (!delta.size) return;
      await commit(graph => {
        for (const [field, value] of delta) {
          if (field === 'war') d.warBase(graph,country,value);
          else if (field === 'cash') m.putCountryValue(graph,'lStartingMoney',country - 1,'I',value);
          else if (field === 'stability') m.putStability(graph,country - 1,value);
          else if (field === 'manpower' || field === 'diplo') {
            const long = field === 'manpower';
            m.dataRow(graph,country - 1,row => d.put(graph,row,
              long ? 'initialManpower' : 'initialDiplomacyPoints','L',
              value === null ? null : m.boxed(graph,long ? 'J' : 'I',value),
              long ? 'java.lang.Long' : 'java.lang.Integer'));
          } else if (field === 'fuel') d.setGoods(graph,country,new Map([[5,value]]));
        }
        const native = [['law','scenarioLaws','Z'], ['initialEconomy','initialEconomy','I'],
          ['initialConscription','initialConscription','I'], ['consumerOffset','consumerOffset','D'],
          ['repairShare','repairShare','D'], ['politicalPointsEncoded','politicalPointsEncoded','I']];
        if (native.some(([key]) => delta.has(key))) {
          d.mutableIndustry(graph,country,state => {
            for (const [key, field, kind] of native) if (delta.has(key)) d.put(graph,state,field,kind,delta.get(key));
            if (!delta.has('law') && (delta.has('initialEconomy') || delta.has('initialConscription'))) {
              d.put(graph,state,'scenarioLaws','Z',true);
              const toggle = fields.find(field => field.key==='law');
              toggle.node.checked = true;
            }
          });
        }
      });
      accept(fields);
    });
    action(p, '复制国家工业表单', () => {
      copiedFields = new Map(fields.map(field => [field.key, fieldValue(field.node)]));
    });
    action(p, '粘贴到当前国家表单', () => {
      m.require(copiedFields, '请先复制国家工业表单');
      for (const field of fields) {
        if (field.node.type === 'checkbox') field.node.checked = copiedFields.get(field.key);
        else field.node.value = copiedFields.get(field.key);
      }
    });
  }
  function siteEditor(p) {
    const sitesPane = group(p, '省份工厂');
    const province = control(sitesPane, '工业省份 ID', '');
    const slots = control(sitesPane, '工业槽位', '');
    const civil = control(sitesPane, '此省民工', '');
    const military = control(sitesPane, '此省军工', '');
    const health = control(sitesPane, '工厂完整度统一为（%）', '');
    const efficiency = control(sitesPane, '工厂生产效率统一为（%）', '');
    const table = choice(sitesPane, '已配置厂区', [['','选择厂区']]);
    const totalsPane = group(p, '国家工厂总数');
    const totalCivil = control(totalsPane, '本国民工总数', '');
    const totalMilitary = control(totalsPane, '本国军工总数', '');
    const totalEfficiency = control(totalsPane, '本国工厂生产效率统一为（%）', '');
    el('small', totalsPane, '总数分配使用本国已有厂区的空闲槽位。');
    function stateOfProvince() {
      const id = numeric(province,'工业省份 ID',0,m.intMax);
      d.owning(d.readProvinces(),country,id);
      return id;
    }
    function showSite() {
      const id = stateOfProvince();
      const entry = d.sites(d.industry(fixture(),country)).find(([key]) => key === id)?.[1];
      const units = d.factories(entry);
      slots.value = entry ? m.numberAt(entry,'slots','I') : 0;
      civil.value = units.filter(factory => !d.isMilitary(factory)).length;
      military.value = units.filter(d.isMilitary).length;
      health.value = '';
      efficiency.value = '';
    }
    function refresh() {
      const land = d.readProvinces();
      const entries = d.sites(d.industry(fixture(),country)).filter(([id, site]) =>
        land.owners[id] === country && !land.waste.has(id) && d.scalar(site,'controller','I',country) === country);
      table.replaceChildren();
      option(table,'','选择厂区');
      for (const [id, site] of entries) option(table,id,'省份 #' + id + ' · ' + d.factories(site).length + ' 座');
      const list = entries.flatMap(([,site]) => d.factories(site));
      totalMilitary.value = list.filter(d.isMilitary).length;
      totalCivil.value = list.length - Number(totalMilitary.value);
      totalEfficiency.value = '';
    }
    table.onchange = () => {
      if (table.value !== '') {
        province.value = table.value;
        showSite();
      }
    };
    action(sitesPane, '读取厂区', showSite);
    action(sitesPane, '应用省份工厂', async () => {
      const id = stateOfProvince();
      const changes = {
        slots:numeric(slots,'工业槽位',0,1000), civil:numeric(civil,'民工',0,1000),
        military:numeric(military,'军工',0,1000),
      };
      if (health.value !== '') changes.health = numeric(health,'工厂完整度',0,100,false)/100;
      if (efficiency.value !== '') changes.efficiency = numeric(efficiency,'生产效率',50,100,false)/100;
      await commit(graph => d.mutableIndustry(graph,country,state => {
        const existing = d.sites(state).find(([key]) => key === id)?.[1];
        m.require(!existing || d.scalar(existing,'controller','I',country) === country, '该厂区属于其他控制方');
        d.configureSite(graph,state,country,id,changes);
      }));
      refresh();
    });
    action(totalsPane, '应用国家工厂总数', async () => {
      const newCivil = numeric(totalCivil,'全国民工',0,1000000);
      const newMilitary = numeric(totalMilitary,'全国军工',0,1000000);
      const newEfficiency = totalEfficiency.value === '' ? undefined
        : numeric(totalEfficiency,'生产效率',50,100,false)/100;
      const land = d.readProvinces();
      await commit(graph => d.mutableIndustry(graph,country,state =>
        d.editNationalSites(graph,state,country,land,newCivil,newMilitary,newEfficiency)));
      refresh();
    });
    refresh();
  }

  function stockEditor(p) {
    const graph = fixture(), data = d.data(graph,country);
    const attributed = d.arrayValues(d.optional(data,'initialEquipment'),'D');
    const stocks = d.arrayValues(d.optional(d.industry(graph,country),'equipmentStock'),'D');
    const groupPane = group(p, '分类装备与燃油');
    const fields = inputs(groupPane, d.goods.map((label,id) => [id,label,attributed[id] ?? stocks[id] ?? 0,
      field => numeric(field,label,0,1e12,false)]));
    action(groupPane,'应用分类库存', async () => {
      const delta = saveFields(fields);
      if (delta.size) await commit(graph => d.setGoods(graph,country,delta));
      accept(fields);
    });
  }
  function researchEditor(p) {
    const pane = group(p,'现代科研开局');
    const initial = d.research(fixture(),country);
    const slots = control(pane,'初始科研槽位',initial.slots);
    const picker = choice(pane,'选择科研项目',[]);
    const completed = el('select',el('label',pane,'已完成项目'));
    completed.setAttribute('aria-label','已完成项目');
    const running = el('select',el('label',pane,'启动科研队列'));
    running.setAttribute('aria-label','启动科研队列');
    const done = [...initial.done];
    const queue = [...initial.running];
    function show() {
      const prior = picker.value;
      picker.replaceChildren();
      option(picker,'','选择科研项目');
      for (const [id, project] of catalogue) option(picker,id,(project.name || id) + ' [' + id + ']');
      picker.value = prior;
      completed.replaceChildren();
      for (const id of done) option(completed,id,catalogue.get(id)?.name || id);
      running.replaceChildren();
      for (const [index, id] of queue.entries()) {
        if (id) option(running,id,'槽位 ' + (index + 1) + ' · ' + (catalogue.get(id)?.name || id));
      }
    }
    const loader = control(pane,'载入游戏科研目录 research.json','','file');
    loader.onchange = async () => {
      try {
        const file = loader.files?.[0];
        if (!file) return;
        m.require(file.size <= 2 * 1024 * 1024,'科研目录超过 2 MiB');
        readResearch(await file.text());
        show();
      } catch (error) { note.textContent = error.message; }
      finally { loader.value = ''; }
    };
    function selected() {
      const id = picker.value;
      m.require(catalogue.has(id),'请先选择科研目录中的项目');
      return id;
    }
    action(pane,'标记完成', () => {
      const id = selected();
      if (!done.includes(id)) done.push(id);
      if (queue.includes(id)) queue[queue.indexOf(id)] = null;
      show();
    });
    action(pane,'移除完成标记', () => {
      const index = done.indexOf(completed.value);
      m.require(index >= 0,'请选择已完成项目');
      done.splice(index,1);
      show();
    });
    action(pane,'加入启动队列', () => {
      const id = selected();
      m.require(!queue.includes(id) && !done.includes(id),'项目已完成或已在启动队列中');
      const count = numeric(slots,'科研槽位',1,5);
      const vacant = Array.from({length:count},(_, index) => index).find(index => !queue[index]);
      m.require(vacant !== undefined,'启动队列超出科研槽位');
      queue[vacant] = id;
      show();
    });
    action(pane,'移出启动队列', () => {
      const index = queue.indexOf(running.value);
      m.require(index >= 0,'请选择启动队列中的项目');
      queue[index] = null;
      show();
    });
    action(pane,'应用开局科研', async () => {
      const count = numeric(slots,'科研槽位',1,5);
      m.require(queue.slice(count).every(id => !id),'启动队列超出科研槽位');
      for (const id of queue.filter(Boolean)) {
        const unlocked = catalogue.get(id)?.prereq;
        m.require(!Array.isArray(unlocked) || unlocked.every(key => done.includes(key)),
          '启动科研 ' + id + ' 仍有未完成前置');
      }
      await commit(graph => d.setResearch(graph,country,count,done,queue.slice(0,count)));
    });
    show();
  }
  function warfare(p) {
    const rulesPane = group(p,'剧本战争与和会规则');
    const source = m.globalRules(fixture());
    const rules = inputs(rulesPane,m.rules.map(spec => {
      const [key,label,kind,min,max,scale] = spec;
      return [key,label,(m.ruleValue(source,spec) ?? 0) * scale,
        node => numeric(node,label,min,max,kind==='I') / scale];
    }));
    action(rulesPane,'应用战争与和会规则', async () => {
      const delta = saveFields(rules);
      if (delta.size) await commit(graph => m.writeRules(graph,delta));
      accept(rules);
    });
    action(rulesPane,'恢复默认规则', async () => {
      await commit(graph => m.writeRules(graph,new Map(m.rules.map(spec => [spec[0],spec[6]]))));
      for (const field of rules) {
        const spec = m.rules.find(spec => spec[0] === field.key);
        field.node.value = spec[5] * spec[6];
      }
      accept(rules);
    });
    const claims = group(p,'初始战争宣称');
    const target = choice(claims,'宣称目标',nationChoices.filter(([id]) => id!==country));
    if (typeof studioCountryFilter === 'function') studioCountryFilter(target);
    const summary = el('p',claims);
    const required = control(claims,'宣称所需回合',60);
    const elapsed = control(claims,'宣称已推进回合',0);
    const expiry = control(claims,'宣称剩余有效回合（-1 为未到期）',-1);
    const dmzPane = group(p,'省份非军事区（DMZ）');
    const province = control(dmzPane,'DMZ 省份 ID','');
    const duration = control(dmzPane,'DMZ 持续回合（999999 为永久）',999999);
    const dmzIndex = el('p',dmzPane);
    function refresh() {
      const current = d.data(fixture(),country);
      const active = d.rows(d.optional(current,'initialClaimTargets')).map(d.intValue);
      const zones = d.rows(d.optional(current,'initialDmzProvinces')).map(d.intValue);
      summary.textContent = active.length ? active.map(id => all[id-1] || '#' + id).join('、') : '尚无开局宣称。';
      dmzIndex.textContent = zones.length ? zones.map(id => '#' + id).join('、') : '尚无开局非军事区。';
      const raw = d.mapRows(d.optional(current,'initialClaimProgress')).find(([id]) => d.intValue(id) === Number(target.value));
      const values = raw ? d.arrayValues(raw[1],'I') : [];
      required.value = values[0] ?? m.ruleValue(source,m.rules[0]);
      elapsed.value = values[1] ?? 0;
      expiry.value = values[2] ?? -1;
    }
    target.onchange = refresh;
    const markClaim = async kind => {
      const id = numeric(target,'目标国家',1,all.length);
      let values = kind === 'remove' ? null : true;
      if (kind === 'progress') {
        const turns = numeric(required,'所需回合',1,730);
        values = [turns,numeric(elapsed,'已推进回合',0,turns),numeric(expiry,'剩余有效期',-1,999999)];
      }
      await commit(graph => d.setClaim(graph,country,id,values));
      refresh();
    };
    action(claims,'授予已就绪宣称', () => markClaim('ready'));
    action(claims,'保存进行中宣称', () => markClaim('progress'));
    action(claims,'移除宣称', () => markClaim('remove'));
    const zone = async remove => {
      const id = numeric(province,'DMZ 省份 ID',0,m.intMax);
      const turns = remove ? null : numeric(duration,'DMZ 持续回合',1,999999);
      await commit(graph => d.setDmz(graph,country,d.readProvinces(),id,turns));
      refresh();
    };
    action(dmzPane,'应用非军事区', () => zone(false));
    action(dmzPane,'移除非军事区', () => zone(true));
    refresh();
  }
  function draw() {
    body.replaceChildren();
    if (section === '战争与和会') {
      warfare(body);
    } else {
      setupValues(group(body,'国家工业与法律'));
      siteEditor(body);
      stockEditor(body);
      researchEditor(body);
    }
  }
  countrySelect.onchange = () => {
    country = Number(countrySelect.value);
    studioSetEditorCountry(panel, all, country);
    draw();
  };
  draw();
}
