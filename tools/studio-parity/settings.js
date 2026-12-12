const studioSettingsData = (() => {
  const packageName = 'age.of.civilizations2.jakowski.lukasz.';
  const intMax = 2147483647;
  const standardMoney = -999999;
  const starting = [
    ['iStartingMoney', '起始资金', 'I', 0, intMax],
    ['iStartingEconomy', '起始经济', 'I', 0, intMax],
    ['iStartingPopulation', '起始人口', 'I', 0, intMax],
    ['iStartingArmyInCapitals', '首都起始兵力', 'I', 0, intMax],
    ['iNeutralArmy', '中立省份兵力', 'I', 0, intMax],
  ];
  const modifiers = [
    ['iPopulationGrowthRate_Modifier', '人口增长修正（%）', 'F', -100, 10000, 100],
    ['iEconomyGrowthRate_Modifier', '经济增长修正（%）', 'F', -100, 10000, 100],
    ['iDiseasesDeathRate_Modifier', '疾病死亡率修正（%）', 'F', -100, 10000, 100],
    ['COLONIZATION', '允许殖民荒地', 'Z'],
    ['ENABLE_COLONIZATION_NEUTRAL_PROVINCES', '允许殖民中立省份', 'Z'],
    ['COLONIZATION_TECH_LEVEL', '殖民所需科技（%）', 'F', 0, 100, 100],
  ];
  const rules = [
    ['claimBaseTurns', '制造宣称所需回合', 'I', 5, 730, 1, 60],
    ['claimValidTurns', '宣称有效回合', 'I', 1, 730, 1, 50],
    ['stalemateTurns', '战争僵持回合', 'I', 10, 1998, 1, 120],
    ['peaceMaxPasses', '和谈最多跳过次数', 'I', 0, 10, 1, 2],
    ['banWarUntilYear', '禁战至年份（0 为关闭）', 'I', 0, 9999, 1, 0],
    ['capitulationThreshold', '投降所需领土损失（%）', 'D', 10, 100, 100, 0.8],
    ['peacePassBonusPct', '跳过和谈奖励（%）', 'D', 0, 50, 100, 0.15],
  ];
  const dataFields = [
    ['Z', 'kit398q'], ['I', 'population398e'],
    ['L', 'divisions', packageName + 'DivisionModel$State'],
    ['L', 'globalRules', packageName + 'ScenarioSetup$GlobalRules'],
    ['L', 'industry', packageName + 'IndustryRules$Country'],
    ['L', 'initialClaimProgress', 'java.util.Map'],
    ['L', 'initialClaimTargets', 'java.util.List'],
    ['L', 'initialDmzDuration', 'java.util.Map'],
    ['L', 'initialDmzProvinces', 'java.util.List'],
    ['[', 'initialEquipment', '[D'],
    ['L', 'initialManpower', 'java.lang.Long'],
    ['L', 'initialStability370', 'java.lang.Float'],
    ['L', 'partyOpening185', packageName + 'PartyPolitics$State'],
    ['L', 'researchStart', packageName + 'Research$State'],
    ['L', 'spirits', 'java.util.List'],
  ];
  function require(condition, message) {
    if (!condition) throw new Error(message);
  }
  function numeric(raw, label, low, high, integer = true) {
    const value = Number(raw);
    require(String(raw).trim() && Number.isFinite(value) && value >= low && value <= high
      && (!integer || Number.isSafeInteger(value)), `${label}应为 ${low}–${high} 之间的${integer ? '整数' : '数值'}`);
    return value;
  }
  const view = bytes => new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  function raw(kind, value) {
    const bytes = new Uint8Array('DJ'.includes(kind) ? 8 : kind === 'Z' ? 1 : 4);
    if (kind === 'Z') bytes[0] = value ? 1 : 0;
    else if (kind === 'F') view(bytes).setFloat32(0, value);
    else if (kind === 'D') view(bytes).setFloat64(0, value);
    else if (kind === 'J') view(bytes).setBigInt64(0, BigInt(value));
    else view(bytes).setInt32(0, value);
    return bytes;
  }
  function numberAt(object, field, kind) {
    const data = view(get(object, field));
    return kind === 'F' ? data.getFloat32(0) : kind === 'D' ? data.getFloat64(0)
      : kind === 'J' ? data.getBigInt64(0)
      : kind === 'Z' ? !!data.getUint8(0) : data.getInt32(0);
  }
  function has(object, field) {
    return object?.parts.some(part => Object.prototype.hasOwnProperty.call(part.vals, field));
  }
  function entry(kind, name, type) {
    const sig = kind === 'L' ? Wire.str('L' + type.replace(/\./g, '/') + ';') : kind === '[' ? Wire.str(type) : null;
    return {k: kind, name, sig};
  }
  function descriptor(graph, name, uid, fields, flags = 2, sup = null) {
    let type = graph.descs.get(name);
    if (!type) {
      type = {t: 114, name, uid: Uint8Array.from(uid.match(/../g), byte => parseInt(byte, 16)),
        flags, fields: fields.map(args => entry(...args)), sup, ann: []};
      graph.descs.set(name, type);
    }
    return type;
  }
  function addField(graph, name, field, defaultValue) {
    const type = graph.descs.get(name);
    require(type, '当前文件缺少 ' + name);
    if (type.fields.some(value => value.name === field.name)) return;
    type.fields.push(field);
    type.fields.sort((a, b) => Number('L['.includes(a.k)) - Number('L['.includes(b.k))
      || (a.name < b.name ? -1 : a.name > b.name ? 1 : 0));
    const visited = new Set();
    function visit(object) {
      if (!object || typeof object !== 'object' || ArrayBuffer.isView(object) || visited.has(object)) return;
      visited.add(object);
      if (object.parts) for (const part of object.parts) {
        if (part.d === type) part.vals[field.name] = defaultValue;
        Object.values(part.vals).forEach(visit);
        part.ann.forEach(visit);
      }
      if (Array.isArray(object.items)) object.items.forEach(visit);
    }
    visit(graph.root);
  }
  function boxed(graph, kind, value) {
    const base = descriptor(graph, 'java.lang.Number', '86ac951d0b94e08b', []);
    const [name, uid] = {I:['Integer', '12e2a0a4f7818738'], F:['Float', 'daedc9a2db3cf0ec'],
      J:['Long', '3b8be490cc8f23df'], D:['Double', '80b3c24a296bfb04']}[kind];
    const type = descriptor(graph, 'java.lang.' + name, uid, [[kind, 'value']], 2, base);
    const object = Wire.instantiate(type);
    set(object, 'value', raw(kind, value));
    return object;
  }
  function arrayList(graph, values) {
    const type = descriptor(graph, 'java.util.ArrayList', '7881d21d99c7619d', [['I', 'size']], 3);
    const result = Wire.instantiate(type);
    result.parts[result.parts.length - 1].ann = [{t: 119, b: raw('I', 0)}];
    items(result, values);
    return result;
  }
  function shallowCopy(object) {
    return {...object, parts: object.parts.map(part => ({...part, vals: {...part.vals}}))};
  }
  function dataRow(graph, index, modify) {
    const root = graph.root;
    if (!has(root, 'initialCountrySetup')) addField(graph, root.d.name, entry('L', 'initialCountrySetup', 'java.util.List'), null);
    const container = get(root, 'initialCountrySetup');
    const rows = container ? list(container) : [];
    const tags = of(root, 'lCivsTags');
    while (rows.length < tags.length) rows.push(null);
    const type = descriptor(graph, packageName + 'ScenarioSetup$Data', '0000000000000001', dataFields);
    const row = rows[index] ? shallowCopy(rows[index]) : Wire.instantiate(type);
    modify(row);
    rows[index] = row;
    set(root, 'initialCountrySetup', arrayList(graph, rows));
  }
  function globalRules(graph) {
    const root = graph.root;
    if (!has(root, 'initialCountrySetup')) return null;
    const table = get(root, 'initialCountrySetup');
    const first = table ? list(table)[0] : null;
    return has(first, 'globalRules') ? get(first, 'globalRules') : null;
  }
  function moveGlobalRules(graph, rules) {
    if (rules !== globalRules(graph)) dataRow(graph, 0, row => set(row, 'globalRules', rules));
  }
  function ruleValue(object, spec) {
    const [field, , kind, , , , fallback] = spec;
    if (!has(object, field)) return fallback;
    const current = numberAt(object, field, kind);
    return ['claimBaseTurns', 'claimValidTurns', 'stalemateTurns'].includes(field)
      && (!has(object, 'clock390') || !numberAt(object, 'clock390', 'Z')) ? current * 2 : current;
  }
  function writeRules(graph, changes) {
    if (!changes.size) return;
    const ruleName = packageName + 'ScenarioSetup$GlobalRules';
    const type = descriptor(graph, ruleName, '0000000000000001',
      [...rules.map(([name, , kind]) => [kind, name]), ['Z', 'clock390']]
        .sort((a, b) => a[1] < b[1] ? -1 : a[1] > b[1] ? 1 : 0));
    const previous = globalRules(graph);
    const writes = rules.map(spec => [spec, changes.has(spec[0]) ? changes.get(spec[0]) : ruleValue(previous, spec)]);
    if (!type.fields.some(field => field.name === 'clock390')) {
      addField(graph, ruleName, entry('Z', 'clock390'), raw('Z', false));
    }
    const replacement = previous ? shallowCopy(previous) : Wire.instantiate(type);
    for (const [[name, , kind], value] of writes) set(replacement, name, raw(kind, value));
    set(replacement, 'clock390', raw('Z', true));
    dataRow(graph, 0, row => set(row, 'globalRules', replacement));
  }
  function countries(graph) {
    require(graph?.root?.d.name === packageName + 'Scenario_GameData', '缺少有效的剧本主档');
    return of(graph.root, 'lCivsTags').map(tag => tag.s);
  }
  const textBytes = value => new TextEncoder().encode(JSON.stringify(value, null, 2) + '\n');
  function metadata(bytes) {
    const json = globalPresetData.gameJSON(bytes);
    require(Array.isArray(json.Data_Scenario_Info) && json.Data_Scenario_Info.length
      && json.Data_Scenario_Info[0] && typeof json.Data_Scenario_Info[0] === 'object'
      && !Array.isArray(json.Data_Scenario_Info[0]), '剧本信息缺少有效的 Data_Scenario_Info 首条记录');
    return {json, row: json.Data_Scenario_Info[0]};
  }
  function jsonSource(bytes) {
    const source = new TextDecoder('utf-8', {fatal: true, ignoreBOM: true}).decode(bytes);
    const whitespace = /(?:[\s\uFEFF]+|\/\/[^\n]*|\/\*[\s\S]*?\*\/)*/y;
    const quoted = /"(?:[^"\\]|\\[\s\S])*"/y;
    function skip(offset) {
      whitespace.lastIndex = offset;
      whitespace.exec(source);
      return whitespace.lastIndex;
    }
    function scalar(start, stops) {
      if (source[start] === '"') {
        quoted.lastIndex = start;
        const match = quoted.exec(source);
        require(match, '剧本 JSON 字符串缺少引号');
        return quoted.lastIndex;
      }
      let end = start;
      while (end < source.length && !stops.includes(source[end]) &&
        !(source[end] === '/' && ['/', '*'].includes(source[end + 1]))) end++;
      return start + source.slice(start, end).trimEnd().length;
    }
    function value(offset, keep = false) {
      const start = skip(offset), kind = source[start];
      if (kind !== '{' && kind !== '[') return {start, end: scalar(start, ',]}\r\n')};
      const properties = new Map();
      const close = kind === '{' ? '}' : ']';
      let cursor = skip(start + 1), lastEnd = cursor, index = 0;
      while (source[cursor] !== close) {
        require(cursor < source.length, '剧本 JSON 容器未结束');
        let name = index++;
        if (kind === '{') {
          const end = scalar(cursor, ':\r\n');
          const key = source.slice(cursor, end);
          name = key.startsWith('"') ? JSON.parse(key) : key;
          cursor = skip(end) + 1;
        }
        const item = value(cursor);
        require(item.end > cursor, '剧本 JSON 值不完整');
        if (keep) properties.set(name, item);
        lastEnd = item.end;
        cursor = skip(item.end);
        if (source[cursor] === ',') cursor = skip(cursor + 1);
      }
      return {start, end: cursor + 1, properties, lastEnd};
    }
    return {source, value};
  }
  function patchMetadata(bytes, changes) {
    const {row} = metadata(bytes);
    const pending = [...changes].filter(([key, value]) => row[key] !== value);
    if (!pending.length) return bytes;

    // Leave extension values and the rest of the author's JSON bytes intact.
    const {source, value} = jsonSource(bytes);
    const top = value(0, true).properties.get('Data_Scenario_Info');
    const {properties, lastEnd} = value(top.start + 1, true);
    const inserted = [];
    const edits = [];
    for (const [key, value] of pending) {
      const span = properties.get(key);
      if (span) edits.push({...span, value: JSON.stringify(value)});
      else inserted.push(JSON.stringify(key) + ': ' + JSON.stringify(value));
    }
    if (inserted.length) {
      edits.push({start: lastEnd, end: lastEnd,
        value: (properties.size ? ', ' : '') + inserted.join(', ')});
    }
    let result = source;
    for (const edit of edits.sort((a, b) => b.start - a.start)) {
      result = result.slice(0, edit.start) + edit.value + result.slice(edit.end);
    }
    return new TextEncoder().encode(result);
  }
  function date(row) {
    const year = numeric(row.Year, '年份', -9999999, 9999999);
    const month = numeric(row.Month, '月份', 1, 12);
    const maxDay = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][month - 1];
    const day = numeric(row.Day, '日期', 1, maxDay);
    return {Year: year, Month: month, Day: day};
  }
  function itemFor(graph, field, index) {
    const array = get(graph.root, field);
    const values = array ? list(array) : [];
    require(index >= 0 && index < values.length, '开局列表缺少当前国家的数据');
    return {array, values, value: values[index]};
  }
  function continents(graph, index) {
    const value = itemFor(graph, 'lTechnologyByContinents', index).value;
    return value ? list(value).map(row => [numberAt(row, 'iContinentID', 'I'), numberAt(row, 'iPercentage', 'I')]) : [];
  }
  function putContinent(graph, index, id, percent) {
    const {array, values, value} = itemFor(graph, 'lTechnologyByContinents', index);
    const rows = value ? list(value) : [];
    const existing = rows.findIndex(row => numberAt(row, 'iContinentID', 'I') === id);
    if (percent === null) {
      if (existing >= 0) rows.splice(existing, 1);
    } else {
      const type = descriptor(graph, packageName + 'Scenario_GameData_Technology', '0000000000000000',
        [['I', 'iContinentID'], ['I', 'iPercentage']]);
      const row = existing >= 0 ? shallowCopy(rows[existing]) : Wire.instantiate(type);
      set(row, 'iContinentID', raw('I', id));
      set(row, 'iPercentage', raw('I', percent));
      if (existing >= 0) rows[existing] = row;
      else rows.push(row);
    }
    values[index] = rows.length ? arrayList(graph, rows) : null;
    items(array, values);
  }
  function countryValue(graph, field, index, kind) {
    const item = itemFor(graph, field, index).value;
    return item == null ? null : numberAt(item, 'value', kind);
  }
  function countrySetupValue(graph, index, name, kind, fallback) {
    const rows = has(graph.root, 'initialCountrySetup') ? get(graph.root, 'initialCountrySetup') : null;
    const row = rows && list(rows)[index];
    if (!has(row, name)) return fallback;
    const value = get(row, name);
    return value == null ? fallback : kind === 'I' ? numberAt(row, name, kind) : numberAt(value, 'value', kind);
  }
  function putCountryValue(graph, field, index, kind, value) {
    const {array, values} = itemFor(graph, field, index);
    values[index] = boxed(graph, kind, value);
    items(array, values);
  }
  function putPopulation(graph, index, value) {
    dataRow(graph, index, row => {
      if (!has(row, 'population398e')) {
        addField(graph, row.d.name, entry('I', 'population398e'), raw('I', 0));
        row.parts.find(part => part.d === row.d).vals.population398e = raw('I', 0);
      }
      set(row, 'population398e', raw('I', value));
    });
  }
  function putStability(graph, index, value) {
    dataRow(graph, index, row => set(row, 'initialStability370', value == null ? null : boxed(graph, 'F', value)));
  }
  function countryScales(graph) {
    require(graph?.root?.d.name === packageName + 'Save_Scenarios_Zetvl', '缺少国家出生人口分片');
    const map = get(graph.root, 'initPopulations');
    if (!map) return {part: null, rows: []};
    const part = map.parts.find(value => value.d.name === 'java.util.HashMap');
    const block = part?.ann[0];
    require(block?.b?.length === 8 && block.t === 119 && part.ann.length % 2 === 1
      && view(block.b).getInt32(4) === (part.ann.length - 1) / 2, '国家出生人口表格式不完整');
    const rows = [];
    for (let i = 1; i < part.ann.length; i += 2) {
      rows.push([numberAt(part.ann[i], 'value', 'I'), part.ann[i], part.ann[i + 1]]);
    }
    return {part, rows};
  }
  function putCountryScale(graph, id, value, count) {
    const model = countryScales(graph);
    numeric(id, '国家槽', 0, value === null ? intMax : count);
    if (!model.part) {
      const map = Wire.instantiate(descriptor(graph, 'java.util.HashMap', '0507dac1c31660d1',
        [['F', 'loadFactor'], ['I', 'threshold']], 3));
      set(map, 'loadFactor', raw('F', .75));
      set(graph.root, 'initPopulations', map);
      model.part = map.parts[0];
    }
    const match = model.rows.findIndex(row => row[0] === id);
    if (value === null) {
      if (match >= 0) model.rows.splice(match, 1);
    } else {
      const row = [id, boxed(graph, 'I', id), boxed(graph, 'F', value)];
      if (match >= 0) model.rows[match] = row;
      else model.rows.push(row);
    }
    let capacity = 16;
    const factor = view(model.part.vals.loadFactor).getFloat32(0);
    require(Number.isFinite(factor) && factor > 0, '国家倍率表负载因子无效');
    while (capacity * factor < model.rows.length) capacity *= 2;
    const block = new Uint8Array(8);
    view(block).setInt32(0, capacity);
    view(block).setInt32(4, model.rows.length);
    model.part.ann = [{t: 119, b: block}, ...model.rows.flatMap(row => row.slice(1))];
    model.part.vals.threshold = raw('I', model.rows.length ? Math.floor(capacity * factor) : 0);
    const maximum = model.rows.length ? Math.max(...model.rows.map(row => numberAt(row[2], 'value', 'F'))) : 1;
    set(graph.root, 'maxInitPop', raw('F', maximum));
  }
  function editableTag(tag) {
    return typeof tag === 'string' && !!tag && !/[\\/;\u0000-\u001f]/u.test(tag) && tag !== '.' && tag !== '..';
  }
  return {intMax, standardMoney, starting, modifiers, rules, require, numeric, raw, numberAt, has,
    countries, metadata, textBytes, date, globalRules, moveGlobalRules, ruleValue, writeRules, continents, putContinent,
    countryValue, countrySetupValue, putCountryValue, putPopulation, putStability, countryScales, putCountryScale,
    editableTag, packageName, descriptor, entry, addField, dataRow, boxed, arrayList, shallowCopy, view, patchMetadata, jsonSource};
})();

let studioCalendarBytes, studioCalendarDate = '';
function studioScenarioCalendarDate() {
  const bytes = studioDoc('_INFO.json')?.bytes;
  if (studioCalendarBytes === bytes) return studioCalendarDate;
  studioCalendarBytes = bytes;
  studioCalendarDate = '';
  if (bytes) {
    try {
      const {row} = studioSettingsData.metadata(bytes);
      const {Year, Month, Day} = studioSettingsData.date(row);
      if (Year >= 1 && Year <= 9999) {
        studioCalendarDate = [Year, Month, Day].map((value, index) =>
          String(value).padStart(index ? 2 : 4, '0')).join('-');
      }
    } catch {
      // An unreadable or unsupported opening date leaves calendar inputs empty.
    }
  }
  return studioCalendarDate;
}

function studioSettings(panel, section) {
  const model = studioSettingsData;
  const root = studioDoc('')?.bytes ? studioGraph('').root : null;
  const infoDoc = studioDoc('_INFO.json');
  const notices = el('p', panel);
  notices.setAttribute('role', 'status');

  function note(message, error = false) {
    notices.textContent = message;
    notices.className = error ? 'error' : '';
  }
  function action(p, caption, operation) {
    p.dataset.studioApply = '1';
    const button = btn(p, caption, async () => {
      button.disabled = true;
      try {
        const message = await operation();
        if (message) note(message);
      } catch (error) {
        note(error.message, true);
      } finally {
        button.disabled = false;
      }
    });
    return button;
  }
  function fresh(suffix) {
    const doc = studioDoc(suffix);
    model.require(doc?.bytes, '缺少剧本分片 ' + (suffix || '主档'));
    return Wire.parse(doc.bytes);
  }
  function uiGroup(p, title) {
    const group = el('fieldset', p);
    el('legend', group, title);
    return group;
  }
  function control(p, label, value, type = 'text') {
    const box = el('label', p, label);
    const field = el('input', box);
    field.type = type;
    field.setAttribute('aria-label', label);
    if (type === 'checkbox') field.checked = !!value;
    else field.value = value ?? '';
    return field;
  }
  function option(p, value, label) {
    const node = el('option', p, label);
    node.value = value;
    return node;
  }
  function choice(p, label, options) {
    const select = el('select', el('label', p, label));
    select.setAttribute('aria-label', label);
    for (const [key, text] of options) option(select, key, text);
    return select;
  }
  const pretty = number => number == null ? '' : Math.round(number * 1e6) / 1e6;
  const decoder = new TextDecoder('utf-8', {fatal: true});
  function decodeReference(path) {
    const bytes = typeof studioReference === 'function' ? studioReference(path) : undefined;
    return bytes && decoder.decode(bytes);
  }
  function localReference(p, exact, apply) {
    const picker = control(p, '载入游戏参考文件 · ' + exact, '', 'file');
    picker.onchange = async () => {
      try {
        const file = picker.files?.[0];
        if (!file) return;
        model.require(file.size <= 2 * 1024 * 1024, '参考文件超过 2 MiB');
        apply(decoder.decode(await file.arrayBuffer()));
        note('已载入参考文件');
      } catch (error) {
        note(error.message, true);
      } finally {
        picker.value = '';
      }
    };
  }
  function specFields(p, specs, values) {
    return specs.map(spec => {
      const [key, label, kind, min, max, scale = 1] = spec;
      const value = values(spec);
      const show = kind === 'Z' ? !!value : String(pretty(value * scale));
      const field = control(p, label, show, kind === 'Z' ? 'checkbox' : 'number');
      if (kind !== 'Z') {
        field.min = min;
        field.max = max;
        field.step = kind === 'I' ? '1' : 'any';
      }
      return {key, kind, field, original: show, read: raw => kind === 'Z' ? raw
        : model.numeric(raw, label, min, max, kind === 'I') / scale};
    });
  }
  function changed(fields) {
    const writes = new Map();
    for (const descriptor of fields) {
      const value = descriptor.kind === 'Z' ? descriptor.field.checked : descriptor.field.value;
      if (value !== descriptor.original) {
        writes.set(descriptor.key, descriptor.read(value));
      }
    }
    return writes;
  }
  const accept = fields => fields.forEach(field => {
    field.original = field.kind === 'Z' ? field.field.checked : field.field.value;
  });

  if (!root) {
    note('请先打开完整剧本 ZIP 或剧本目录');
    return;
  }
  if (section === '剧本设置') {
    if (!infoDoc?.bytes) {
      note('缺少剧本信息 _INFO.json', true);
      return;
    }
    const info = model.metadata(infoDoc.bytes).row;
    const general = uiGroup(panel, '剧本信息');
    const knownAges = new Map();
    const ageReference = studioReference('game/Ages.json');
    if (ageReference) {
      try {
        const ages = globalPresetData.gameJSON(ageReference).Age;
        model.require(Array.isArray(ages) && ages.length && ages.every(age => typeof age?.Name === 'string' && age.Name.trim()),
          '游戏纪元表缺少有效的 Age 或 Name');
        ages.forEach((age, index) => knownAges.set(index, age.Name));
      } catch (error) {
        el('small', general, '无法读取游戏纪元表 · ' + error.message);
      }
    }
    const editInfo = [
      ['Name', '剧本名称'], ['Author', '作者'], ['Wiki', 'Wiki'],
      ['Year', '年份'], ['Month', '月份'], ['Day', '日期'], ['Age', '纪元 ID'],
    ].map(([key, label]) => {
      const text = ['Name', 'Author', 'Wiki'].includes(key);
      const field = control(general, label, info[key], text ? 'text' : 'number');
      return {key, field, kind: text ? 'L' : 'I', original: field.value, read: value => {
        if (text) {
          const result = value.trim();
          model.require(key !== 'Name' || result, '剧本名称不能为空');
          return result;
        }
        if (key === 'Age') {
          const age = model.numeric(value, label, 0, model.intMax);
          model.require(!knownAges.size || knownAges.has(age), '该纪元不在游戏纪元表中');
          return age;
        }
        return model.numeric(value, label, -9999999, 9999999);
      }};
    });
    if (knownAges.size) {
      const ageField = editInfo.find(item => item.key === 'Age').field;
      const ageOptions = choice(general, '从游戏纪元表选择', [...knownAges]);
      ageOptions.value = String(info.Age);
      ageOptions.onchange = () => { ageField.value = ageOptions.value; };
    }
    const baseline = model.starting.filter(([name]) => model.has(root, name));
    const edits = specFields(uiGroup(panel, '全局开局默认值'), baseline,
      ([field, , kind]) => model.numberAt(root, field, kind));
    edits.push(...specFields(uiGroup(panel, '增长与殖民'),
      model.modifiers.filter(([name]) => model.has(root, name)),
      ([field, , kind]) => model.numberAt(root, field, kind)));

    const paletteSection = uiGroup(panel, '国家颜色调色板');
    const paletteKey = 'ACTIVE_PALLET_OF_COLORS_TAG';
    const currentPalette = model.has(root, paletteKey) ? val(root, paletteKey) : '';
    const palette = choice(paletteSection, '颜色调色板', []);
    let palettes = [];
    function putPalettes(text) {
      if (text !== undefined) {
        palettes = [...new Set(text.split(';').map(value => value.trim()).filter(model.editableTag))];
        model.require(palettes.length, '调色板索引没有有效条目');
      }
      const prior = palette.value || currentPalette;
      const options = [...palettes];
      if (!options.includes(currentPalette)) options.push(currentPalette);
      palette.replaceChildren();
      for (const value of options) option(palette, value,
        value === currentPalette ? (value || '未指定') + ' · 当前' : value === palettes[0] ? value + ' · 游戏默认' : value);
      palette.value = prior;
    }
    putPalettes(decodeReference('game/pallets_of_civs_colors/Age_of_Civilizations'));
    localReference(paletteSection, '调色板 Age_of_Civilizations', putPalettes);
    let savedPalette = currentPalette;

    const rulesSection = uiGroup(panel, '剧本游戏规则');
    const rules = specFields(rulesSection, model.rules,
      spec => model.ruleValue(model.globalRules(studioGraph('')), spec));
    el('small', rulesSection, '迷雾、难度等玩家开局选项由游戏单独选择。');
    action(panel, '应用剧本设置', async () => {
      const infoChanges = changed(editInfo);
      const rootChanges = changed(edits);
      const ruleChanges = changed(rules);
      const paletteChanged = palette.value !== savedPalette;
      const updates = new Map();
      if (infoChanges.size) {
        const bytes = studioDoc('_INFO.json').bytes;
        if (['Year', 'Month', 'Day'].some(key => infoChanges.has(key))) {
          const {row} = model.metadata(bytes);
          model.date({...row, ...Object.fromEntries(infoChanges)});
        }
        updates.set('_INFO.json', model.patchMetadata(bytes, infoChanges));
      }
      if (rootChanges.size || ruleChanges.size || paletteChanged) {
        const graph = fresh('');
        for (const spec of [...model.starting, ...model.modifiers]) {
          const [key, , kind] = spec;
          if (rootChanges.has(key)) set(graph.root, key, model.raw(kind, rootChanges.get(key)));
        }
        if (paletteChanged) {
          model.require(palettes.includes(palette.value), '该调色板不在已载入目录中');
          set(graph.root, paletteKey, Wire.str(palette.value));
        }
        model.writeRules(graph, ruleChanges);
        updates.set('', Wire.pack(graph.root));
      }
      if (!updates.size) return '剧本设置没有修改';
      await studioSaveMany(updates);
      accept(editInfo); accept(edits); accept(rules);
      savedPalette = palette.value;
      return '已应用剧本设置';
    });
    studioScenarioRules(panel);
    return;
  }

  const stock = studioGraph('');
  const tags = model.countries(stock);
  const namePicker = choice(panel, '国家', tags.map((tag, index) => [index, '#' + (index + 1) + ' ' + tag]));
  namePicker.dataset.studioNav = '1';
  if (typeof studioCountryFilter === 'function') studioCountryFilter(namePicker);
  const countryFields = el('div', panel);
  const drawn = new Map();
  const continentsList = new Set();
  for (let i = 0; i < tags.length; i++) for (const [id] of model.continents(stock, i)) continentsList.add(id);
  const continentOrder = [...continentsList].sort((a, b) => a - b);
  function drawCountry(index) {
    for (const view of drawn.values()) view.box.hidden = true;
    if (drawn.has(index)) {
      drawn.get(index).box.hidden = false;
      return;
    }
    const box = uiGroup(countryFields, '国家开局默认值');
    const expected = tags[index];
    el('p', box, '当前国家标签：' + expected + '。政府／意识形态在「国家名单与首都」页修改。');
    drawn.set(index, {box});
    const mood = model.countryValue(stock, 'lHappiness', index, 'I');
    const cash = model.countryValue(stock, 'lStartingMoney', index, 'I');
    const state = model.countrySetupValue(stock, index, 'initialStability370', 'F', null);
    const population = model.countrySetupValue(stock, index, 'population398e', 'I', 0);
    const nation = [
      ['lHappiness', '省份开局幸福度（%）', mood, text => model.numeric(text, '幸福度', 0, 100)],
      ['lStartingMoney', '国家起始资金（留空继承全局）', cash === model.standardMoney ? '' : cash,
        text => text === '' ? model.standardMoney : model.numeric(text, '国家资金', -model.intMax - 1, model.intMax)],
      ['initialStability370', '政治稳定度（% ，留空沿用默认）', state == null ? '' : pretty(state * 100),
        text => text === '' ? null : model.numeric(text, '政治稳定度', 1, 100, false) / 100],
      ['population398e', '国家开局人口总量（留空沿用省份分布）', population || '',
        text => text === '' ? 0 : model.numeric(text, '国家人口', 1, model.intMax)],
    ].map(([key, label, value, read]) => {
      const field = control(box, label, value, 'number');
      return {key, field, kind: 'I', original: field.value, read};
    });
    action(box, '应用此国开局修改', async () => {
      const changes = changed(nation);
      if (!changes.size) return '国家开局没有修改';
      const graph = fresh('');
      model.require(model.countries(graph)[index] === expected, '国家名单已改变，请重新打开本页');
      for (const [key, value] of changes) {
        if (key === 'population398e') model.putPopulation(graph, index, value);
        else if (key === 'initialStability370') model.putStability(graph, index, value);
        else model.putCountryValue(graph, key, index, 'I', value);
      }
      await studioSave('', Wire.pack(graph.root));
      accept(nation);
      return '已应用 ' + expected + ' 的开局修改';
    });

    const tech = uiGroup(box, '按洲科技等级');
    el('small', tech, '分区百分比用于该国在该分区的开局人口与经济计算。移除覆盖后恢复为 100%。现代科研开局在工业与法律设置。');
    const area = control(tech, '大洲或分区 ID', '', 'number');
    area.min = 0;
    area.step = '1';
    const amount = control(tech, '该分区科技（%）', 100, 'number');
    amount.min = 5;
    amount.max = 600;
    const existing = el('div', tech);
    const table = choice(existing, '已有设置', []);
    function refreshTech() {
      const graph = studioGraph('');
      const overrides = new Map(model.continents(graph, index));
      table.replaceChildren();
      option(table, '', '选择已有分区');
      for (const id of new Set([...overrides.keys(), ...continentOrder])) {
        option(table, id, '分区 #' + id + (overrides.has(id) ? ' · ' + overrides.get(id) + '%' : ' · 默认 100%'));
      }
      if (area.value !== '') amount.value = overrides.get(Number(area.value)) ?? '100';
    }
    refreshTech();
    table.onchange = () => {
      if (table.value !== '') {
        area.value = table.value;
        refreshTech();
      }
    };
    area.onchange = refreshTech;
    const saveArea = async reset => {
      const graph = fresh('');
      model.require(model.countries(graph)[index] === expected, '国家名单已改变，请重新打开本页');
      const id = model.numeric(area.value, '分区 ID', 0, model.intMax);
      const value = reset ? null : model.numeric(amount.value, '按洲科技', 5, 600);
      model.putContinent(graph, index, id, value);
      await studioSave('', Wire.pack(graph.root));
      refreshTech();
      return reset ? '已恢复该分区的默认科技' : '已应用该分区的科技等级';
    };
    action(tech, '应用分区科技', () => saveArea(false));
    action(tech, '移除此分区覆盖', () => saveArea(true));
  }
  namePicker.onchange = () => {
    const index = Number(namePicker.value);
    studioSetEditorCountry(panel, tags, index+1);
    drawCountry(index);
  };
  if (tags.length) {
    const index = studioEditorCountry(panel, tags) - 1;
    namePicker.value = String(index);
    drawCountry(index);
  }

  const province = uiGroup(panel, '省份出生人口');
  el('p', province, '先应用国家倍率，再应用省份倍率。同省如设置全省总人口则以总人口为准，按原比例分配。省份倍率结果上限为一亿。');
  const id = control(province, '出生人口省份 ID', '', 'number');
  id.min = '0';
  id.step = '1';
  const factor = control(province, '该省出生人口倍率（%）', 100, 'number');
  factor.min = '0';
  factor.step = 'any';
  function infoProvince() {
    const count = of(fresh('_PD').root, 'lProvinceOwners').length;
    const selected = model.numeric(id.value, '省份 ID', 0, count - 1);
    studioProvinceLand([selected]);
    return {count, selected};
  }
  action(province, '读取该省倍率', () => {
    const {count, selected} = infoProvince();
    const row = studioProvinceStatsDocument(count).provinces[selected];
    factor.value = row?.populationScale ?? 100;
    return '已读取省份 #' + selected + (row?.population != null ? '，本省设置了绝对总人口' : '');
  });
  const saveProvince = async reset => {
    const {count, selected} = infoProvince();
    const value = reset ? null : model.numeric(factor.value, '省份出生人口倍率', 0, 100000, false);
    const writes = studioProvinceStatsEdit([selected], 'populationScale', value, reset ? 'clear' : 'set', count);
    if (writes.size) await studioSaveMany(writes);
    if (reset) factor.value = 100;
    return '已应用省份 #' + selected + ' 的出生人口倍率';
  };
  action(province, '应用该省倍率', () => saveProvince(false));
  action(province, '恢复该省默认倍率', () => saveProvince(true));

  if (studioDoc('_Zetvl')?.bytes) {
    const list = uiGroup(panel, '国家出生人口倍率');
    el('p', list, '旧版制作台曾把省号写入国家倍率表。请核对下列国家槽，若原意为修改省份，请先在上方另设省份倍率，再移除此处对应记录。');
    const slots = choice(list, '国家倍率记录', []);
    const amount = control(list, '该国出生人口倍率（%）', 100, 'number');
    amount.step = 'any';
    function refresh(id) {
      const rows = model.countryScales(fresh('_Zetvl')).rows;
      const values = new Map(rows.map(([key,,value]) => [key, pretty(model.numberAt(value, 'value', 'F') * 100)]));
      const keys = [...new Set([...values.keys(), ...tags.map((_, i) => i + 1)])];
      slots.replaceChildren();
      for (const key of keys) {
        const label = key === 0 ? '中立' : tags[key - 1] || '越界旧键，请核对后移除';
        option(slots, key, '#' + key + ' ' + label + (values.has(key) ? ' · ' + values.get(key) + '%' : ''));
      }
      slots.value = String(keys.includes(id) ? id : keys[0]);
      slots.onchange = () => { amount.value = values.get(+slots.value) ?? 100; };
      slots.onchange();
    }
    refresh(+namePicker.value + 1);
    const saveScale = async reset => {
      const graph = fresh('_Zetvl'), slot = +slots.value;
      model.require(model.countries(fresh('')).join(';') === tags.join(';'), '国家名单已改变，请重新打开本页');
      const value = reset ? null : model.numeric(amount.value, '国家出生人口倍率', 0, 100000, false) / 100;
      model.putCountryScale(graph, slot, value, tags.length);
      await studioSave('_Zetvl', Wire.pack(graph.root));
      refresh(slot);
      return '已保存国家槽 #' + slot + ' 的出生人口倍率';
    };
    action(list, '应用国家倍率', () => saveScale(false));
    action(list, '移除该条倍率', () => saveScale(true));
  }
}
