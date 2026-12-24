const studioPoliticsData = (() => {
  const main = P + 'Scenario_GameData';
  const setup = P + 'ScenarioSetup$Data';
  const party = P + 'PartyPolitics$State';
  const spirit = P + 'Event_Outcome_AddNationalSpirit';
  const outcome = P + 'Event_Outcome';
  const person = P + 'LeaderOfCiv_GameData';
  const javaList = 'java.util.ArrayList';
  const hashMap = 'java.util.HashMap';
  const treeMap = 'java.util.TreeMap';
  const successorsKey = '_scenarioLeaderDates242.';
  const integer = 'java.lang.Integer';
  const boolean = 'java.lang.Boolean';
  const strings = '[Ljava.lang.String;';
  const ints = '[I';
  const stringSignature = 'Ljava/lang/String;';
  const mapSignature = 'Ljava/util/Map;';
  const listSignature = 'Ljava/util/List;';
  const modifiers = {
    fModifier_AttackBonus: '攻击加成', fModifier_DefenseBonus: '防御加成',
    fModifier_EconomyGrowth: '经济增长', fModifier_IncomeProduction: '生产收入',
    fModifier_IncomeTaxation: '税收收入', fModifier_MilitaryUpkeep: '军费维护',
    fModifier_MovementPoints: '行动点', fModifier_PopGrowth: '人口增长',
    fModifier_Research: '科研速度', systemCapitulationLimit: '投降阈值',
    systemConsumerGoods: '消费品', systemExportShare: '出口份额',
    systemFactorySpeed: '建造速度', systemMilitaryOutput: '军工产出',
    systemStability: '稳定度', systemSupplyUse: '补给消耗',
    systemTrainingSpeed: '训练速度', systemWarSupport: '战争支持度'
  };
  const spiritTexts = {
    sTag: '精神标签', sName: '精神名称', sDescription: '说明', sIconName: '图标文件',
    systemSpiritGroup: '精神互斥组', statAura: '统计影响范围',
    statEffects: '统计效果表达式', statWhen: '统计条件表达式'
  };
  const spiritInts = {
    iConditionType: '生效条件', iEndYear: '到期年份', iIconSize: '图标规格',
    iTurnsLeft: '持续回合', systemSpiritRule: '精神叠加规则'
  };
  const rules = {
    electionYears: ['选举周期（年）', 1, 12],
    earlySupport: ['提前选举支持率（%）', 51, 99],
    earlyPP: ['提前选举政治点', 0, 2000],
    referendumSupport: ['公投支持率（%）', 50, 100],
    referendumPP: ['公投政治点', 0, 2000],
    civilWarSupport: ['内战支持率（%）', 15, 100],
    civilWarMaxStability: ['内战最高稳定度（%）', 1, 100],
    civilWarPP: ['内战政治点', 0, 2000],
    referendum: ['允许公投'], civilWar: ['允许内战'], civilWarInWar: ['战争期间允许内战']
  };
  const families = {
    democratic: '民主阵营', communist: '共产主义阵营', fascist: '法西斯阵营', nonaligned: '不结盟阵营'
  };
  const sig = name => 'L' + name.replaceAll('.', '/') + ';';
  const field = (k, name, signature) => ({k, name, sig: signature ? str(signature) : null});
  const refFields = (names, signature = stringSignature) => names.map(name => field('L', name, signature));
  const primitiveFields = (k, names) => names.map(name => field(k, name));
  const ref = f => f.k === 'L' || f.k === '[';
  const fieldOrder = (a, b) => Number(ref(a)) - Number(ref(b)) || (a.name < b.name ? -1 : Number(a.name > b.name));

  function descriptor(name, uid, fields = [], flags = 2, sup = null) {
    const bytes = new Uint8Array(8);
    new DataView(bytes.buffer).setBigInt64(0, uid);
    return {t: 114, name, uid: bytes, flags, sup, fields: fields.sort(fieldOrder), ann: []};
  }

  const schemas = new Map([
    [javaList, descriptor(javaList, 8683452581122892189n, primitiveFields('I', ['size']), 3)],
    [hashMap, descriptor(hashMap, 362498820763181265n, [field('F', 'loadFactor'), field('I', 'threshold')], 3)],
    [integer, descriptor(integer, 1360826667806852920n, primitiveFields('I', ['value']), 2,
      descriptor('java.lang.Number', -8742448824652078965n))],
    [boolean, descriptor(boolean, -3665804199014368530n, primitiveFields('Z', ['value']))],
    [strings, descriptor(strings, -5921575005990323385n)],
    [ints, descriptor(ints, 5600894804908749477n)],
    [setup, descriptor(setup, 1n, [
      field('Z', 'kit398q'), field('I', 'population398e'), field('[', 'initialEquipment', '[D'),
      field('L', 'divisions', sig(P + 'DivisionModel$State')),
      field('L', 'globalRules', sig(P + 'ScenarioSetup$GlobalRules')),
      field('L', 'industry', sig(P + 'IndustryRules$Country')),
      ...refFields(['initialClaimProgress', 'initialDmzDuration'], mapSignature),
      ...refFields(['initialClaimTargets', 'initialDmzProvinces', 'spirits'], listSignature),
      field('L', 'initialManpower', 'Ljava/lang/Long;'),
      field('L', 'initialStability370', 'Ljava/lang/Float;'),
      field('L', 'partyOpening185', sig(party)),
      field('L', 'researchStart', sig(P + 'Research$State'))
    ])],
    [party, descriptor(party, 1n, [
      ...primitiveFields('Z', ['baselineCaptured', 'electionsPaused', 'initialLeaderPending', 'scenarioOffice']),
      ...primitiveFields('I', ['nextBan', 'nextDecision', 'nextElection', 'termOrigin']),
      field('L', 'banned', 'Ljava/util/Set;'), field('L', 'baselineLeader', sig(person)),
      field('L', 'government', sig(P + 'PartyGovernment$Ledger')), field('L', 'history', sig(P + 'PartyHistory')),
      ...refFields(['incumbent']), ...refFields(['localRules', 'nominees', 'supportBeforeBan253'], mapSignature),
      field('[', 'parties', '[Ljava/lang/String;'), field('[', 'shares', '[I')
    ])]
  ]);
  const stockSpirit = descriptor(spirit, 1n, [
    ...primitiveFields('F', Object.keys(modifiers).filter(key => key.startsWith('fModifier_'))),
    ...primitiveFields('I', ['iCivID', ...Object.keys(spiritInts).filter(key => key !== 'systemSpiritRule')]),
    ...refFields(['sDescription', 'sIconName', 'sName', 'sTag'])
  ], 2, descriptor(outcome, 0n, [
    ...primitiveFields('F', Object.keys(modifiers).filter(key => key.startsWith('system'))),
    field('I', 'systemSpiritRule'),
    ...refFields(['statAura', 'statEffects', 'statWhen', 'systemSpiritGroup'])
  ]));
  schemas.set(spirit, stockSpirit);

  const optional = (node, key) => node?.parts.find(p => Object.hasOwn(p.vals, key))?.vals[key];
  const readList = node => node == null ? [] : list(node);
  const view = raw => new DataView(raw.buffer, raw.byteOffset, raw.byteLength);

  function writeRef(node, key, signature, value) {
    if (optional(node, key) !== undefined) {
      set(node, key, value);
      return;
    }
    const old = node.d;
    const part = node.parts.find(p => p.d === old);
    // Earlier object streams omit optional scenario fields. Extend this object's descriptor only.
    node.d = {...old, fields: [...old.fields, field('L', key, signature)].sort(fieldOrder)};
    part.d = node.d;
    part.vals[key] = value;
  }

  function instance(g, name) {
    return Wire.instantiate(g.descs.get(name) || schemas.get(name));
  }

  function javaArray(g, name, values) {
    const entries = name === strings ? values.map(str) : new Uint8Array(values.length * 4);
    if (name === ints) values.forEach((value, i) => view(entries).setInt32(i * 4, value));
    return {t: 117, d: g.descs.get(name) || schemas.get(name), n: values.length, items: entries};
  }

  function javaArrayList(g, values) {
    const node = instance(g, javaList);
    node.parts.find(p => p.d.name === javaList).ann = [{t: 119, b: number('I', 0)}];
    items(node, values);
    return node;
  }

  function mapPart(node) {
    const part = node.parts.find(p => p.d.name === hashMap);
    if (part) return part;
    const sorted = node.parts.find(p => p.d.name === treeMap);
    if (!sorted) throw Error('本页不支持该游戏映射类型');
    return sorted;
  }

  function mapEntries(node) {
    if (node == null) return [];
    const part = mapPart(node);
    const [header, ...payload] = part.ann;
    const sizeOffset = part.d.name === treeMap ? 0 : 4;
    if (header?.b?.length !== sizeOffset + 4 || view(header.b).getInt32(sizeOffset) * 2 !== payload.length) {
      throw Error('游戏映射的条目计数不符');
    }
    const entries = [];
    for (let i = 0; i < payload.length; i += 2) entries.push([payload[i], payload[i + 1]]);
    return entries;
  }

  function mapWrite(g, node, entries) {
    if (!node) node = instance(g, hashMap);
    const part = mapPart(node);
    if (part.d.name === treeMap) {
      part.ann = [{t: 119, b: number('I', entries.length)}, ...entries.flat()];
      return node;
    }
    let capacity = 16;
    while (capacity * 0.75 < entries.length) capacity *= 2;
    const b = new Uint8Array(8);
    view(b).setInt32(0, capacity);
    view(b).setInt32(4, entries.length);
    view(part.vals.loadFactor).setFloat32(0, 0.75);
    part.vals.threshold = number('I', capacity * 0.75);
    part.ann = [{t: 119, b}, ...entries.flat()];
    return node;
  }

  function boxed(g, name, value) {
    const node = instance(g, name);
    set(node, 'value', number(name === integer ? 'I' : 'Z', value));
    return node;
  }

  function stringMap(node) {
    return new Map(mapEntries(node).map(([key, value]) => [key.s, value]));
  }

  function writeStringMap(g, old, entries) {
    return entries.size ? mapWrite(g, old, Array.from(entries, ([key, value]) => [str(key), value])) : null;
  }

  function root(g) {
    if (g.root?.d?.name !== main) throw Error('文件不是游戏剧本主档');
    return g.root;
  }

  function countries(g) {
    return of(root(g), 'lCivsTags').map(node => node.s);
  }

  function country(g, id, create = false) {
    const file = root(g);
    const count = countries(g).length;
    if (!Number.isInteger(id) || id < 1 || id > count) throw Error('请选择剧本中的国家');
    const data = optional(file, 'initialCountrySetup');
    const rows = readList(data);
    if (!rows[id - 1] && create) {
      while (rows.length < count) rows.push(null);
      rows[id - 1] = instance(g, setup);
      if (data) items(data, rows);
      else writeRef(file, 'initialCountrySetup', listSignature, javaArrayList(g, rows));
    }
    return rows[id - 1];
  }

  function finiteInt(value, min, max, label) {
    if (!Number.isInteger(value) || value < min || value > max) {
      throw Error(label + '应为 ' + min + '–' + max + ' 内的整数');
    }
    return value;
  }

  function spiritRows(g, id) {
    return readList(optional(country(g, id), 'spirits'));
  }

  function readSpirit(row) {
    if (!row) return {};
    const fields = {};
    for (const key of Object.keys(spiritTexts)) fields[key] = optional(row, key)?.s ?? '';
    for (const key of Object.keys(spiritInts)) {
      const raw = optional(row, key);
      fields[key] = raw ? view(raw).getInt32(0) : 0;
    }
    for (const key of Object.keys(modifiers)) {
      const raw = optional(row, key);
      fields[key] = raw ? view(raw).getFloat32(0) : 0;
    }
    return fields;
  }

  function writeSpirits(g, id, values) {
    const data = country(g, id, true);
    const old = optional(data, 'spirits');
    if (old) items(old, values);
    else writeRef(data, 'spirits', listSignature, javaArrayList(g, values));
  }

  function editSpirit(g, id, index, values) {
    const rows = spiritRows(g, id);
    if (!Number.isInteger(index) || index < -1 || index >= rows.length) throw Error('找不到这条民族精神');
    const tag = values.sTag?.trim();
    if (!tag || !values.sName?.trim()) throw Error('请填写民族精神的标签和名称');
    if (rows.some((row, i) => i !== index && val(row, 'sTag') === tag)) throw Error('该国已有相同标签的民族精神');
    const node = rows[index] || Wire.instantiate(stockSpirit);
    const original = readSpirit(node);
    for (const key of Object.keys(spiritTexts)) {
      if (values[key] === undefined || values[key] === original[key]) continue;
      if (optional(node, key) !== undefined) txt(node, key, key === 'sTag' ? tag : values[key]);
      else if (values[key]) throw Error('该剧本格式缺少民族精神字段 · ' + key);
    }
    for (const [key, label] of Object.entries(spiritInts)) {
      const value = values[key];
      if (value === undefined || value === original[key]) continue;
      finiteInt(value, 0, key === 'iConditionType' ? 2 : 2147483647, label);
      if (optional(node, key) !== undefined) int(node, key, value);
      else throw Error('该剧本格式缺少民族精神字段 · ' + key);
    }
    for (const [key, label] of Object.entries(modifiers)) {
      const value = values[key];
      if (value === undefined || value === original[key]) continue;
      if (!Number.isFinite(Math.fround(value))) throw Error(label + '超出游戏数值范围');
      const raw = optional(node, key);
      if (!raw) throw Error('该剧本格式缺少民族精神修正 · ' + label);
      const next = new Uint8Array(4);
      view(next).setFloat32(0, value);
      set(node, key, next);
    }
    int(node, 'iCivID', id);
    rows[index < 0 ? rows.length : index] = node;
    writeSpirits(g, id, rows);
  }

  function removeSpirit(g, id, index) {
    const rows = spiritRows(g, id);
    if (!rows[index]) throw Error('找不到这条民族精神');
    rows.splice(index, 1);
    writeSpirits(g, id, rows);
  }

  const object = value => value !== null && typeof value === 'object' && !Array.isArray(value);
  const countryTag = tag => tag.trim().toLowerCase();

  function catalogSource(settings, key, reference) {
    if (settings !== undefined && !object(settings)) throw Error('剧本 _RULES.json 必须为对象');
    const catalogs = settings?.catalogs;
    if (catalogs !== undefined && !object(catalogs)) throw Error('剧本 catalogs 必须为对象');
    const choice = Object.hasOwn(catalogs || {}, key) ? catalogs[key] : undefined;
    if (choice === false || choice === undefined) return {data: null, label: '剧本未启用'};
    if (object(choice)) return {data: choice, label: '剧本内联'};
    if (choice !== true) throw Error('剧本 catalogs.' + key + ' 必须为布尔值或目录对象');
    const bytes = reference();
    if (!bytes) return {data: null, label: '缺少相应的游戏共享资料'};
    return {data: globalPresetData.gameJSON(bytes), label: '游戏共享资料'};
  }

  function catalog(raw, tag) {
    const parties = new Map(), colors = new Map();
    if (!raw) return {available: false, parties, colors, preset: null};
    if (!Array.isArray(raw.parties)) throw Error('政党目录缺少 parties 列表');
    const normalized = countryTag(tag);
    const base = normalized.split('_')[0];
    for (const definition of raw.parties) {
      if (typeof definition?.id !== 'string') continue;
      const allowed = Array.isArray(definition.countries)
        ? definition.countries.map(country => countryTag(String(country))) : [];
      if (!allowed.length || allowed.includes(normalized) || allowed.includes(base)) {
        parties.set(definition.id, String(definition.name || definition.id));
        const color = typeof definition.color === 'string' && definition.color.trim();
        if (color && /^#?[0-9a-f]{6}$/i.test(color)) colors.set(definition.id, '#' + color.replace(/^#/, ''));
      }
    }
    let preset = raw.countries?.[normalized]?.krOpening || raw.countries?.[base]?.krOpening || null;
    if (preset && (!object(preset.shares) || !Object.keys(preset.shares).length)) preset = null;
    return {available: true, parties, colors, preset};
  }

  function politicalDefaults(raw, tag) {
    if (!raw) return {};
    for (const key of ['defaults', 'families', 'parties', 'countries', 'advisors', 'focusParties']) {
      if (!object(raw[key])) throw Error('政治规则中的 ' + key + ' 必须为对象');
    }
    const exact = countryTag(tag);
    const base = exact.split('_')[0];
    return {...raw.defaults, ...raw.countries[base], ...raw.countries[exact]};
  }

  function applyPreset(draft, preset) {
    const current = new Map(draft.rows.map(row => [row.id, row]));
    draft.rows = Object.entries(preset.shares).map(([id, share]) => ({id, share, family: current.get(id)?.family || ''}));
    draft.incumbent = preset.incumbent;
  }

  function leaderDate(node) {
    return val(node, 'Year') * 10000 + Math.max(1, val(node, 'Month')) * 100 + Math.max(1, val(node, 'Day'));
  }

  function opening(g, id) {
    const state = optional(country(g, id), 'partyOpening185');
    if (!state) return {rows: [], incumbent: '', local: new Map(), nominees: new Map(), successors: new Map()};
    const ids = optional(state, 'parties');
    const shares = optional(state, 'shares');
    if (!ids || !shares || ids.n !== shares.n) throw Error('开局政党名单和支持率的长度不符');
    const local = stringMap(optional(state, 'localRules'));
    const perParty = stringMap(local.get('parties'));
    return {
      rows: ids.items.map((node, i) => {
        const rulesForParty = stringMap(perParty.get(node.s));
        return {id: node.s, share: view(shares.items).getInt32(i * 4), family: rulesForParty.get('family')?.s || ''};
      }),
      incumbent: val(state, 'incumbent'),
      local: new Map(Object.entries(rules).flatMap(([key, info]) => {
        const node = local.get(key);
        if (!node) return [];
        const value = val(node, 'value');
        return [[key, info.length > 1 ? value : Boolean(value)]];
      })),
      nominees: stringMap(optional(state, 'nominees')),
      successors: new Map(ids.items.map(node => [node.s, new Map(
        mapEntries(local.get(successorsKey + node.s)).map(([key, value]) => [val(key, 'value'), value])
      )]))
    };
  }

  function normalize(rows) {
    const sum = rows.reduce((total, row) => total + finiteInt(row.share, 0, 1000, '党派支持率'), 0);
    if (!sum) throw Error('至少给一个政党填写非零支持率');
    const scaled = rows.map((row, i) => {
      const next = row.share * 1000 / sum;
      return {i, whole: Math.floor(next), fraction: next % 1};
    });
    const missing = 1000 - scaled.reduce((total, item) => total + item.whole, 0);
    const priority = [...scaled].sort((a, b) => b.fraction - a.fraction || a.i - b.i);
    priority.slice(0, missing).forEach(item => item.whole++);
    scaled.forEach(item => { rows[item.i].share = item.whole; delete rows[item.i].input; });
  }

  function writeOpening(g, id, draft, directory) {
    if (!draft.rows.length) throw Error('请添加政党，或清除剧本的开局政党设置');
    const current = opening(g, id);
    const allowed = new Set([...directory.parties.keys(), ...current.rows.map(row => row.id)]);
    const ids = draft.rows.map(row => row.id);
    if (new Set(ids).size !== ids.length || ids.some(key => !key || !allowed.has(key))) {
      throw Error('政党重复或缺少对应的国家政党资料');
    }
    if (!ids.includes(draft.incumbent)) throw Error('请选择名单内的开局执政党');
    const sum = draft.rows.reduce((total, row) => total + finiteInt(row.share, 0, 1000, '党派支持率'), 0);
    if (sum !== 1000) throw Error('开局政党支持率合计必须是 100.0%。当前 ' + (sum / 10).toFixed(1)
      + '%，' + (sum > 1000 ? '超出 ' : '还差 ') + (Math.abs(sum - 1000) / 10).toFixed(1) + ' 个百分点');
    const data = country(g, id, true);
    const state = optional(data, 'partyOpening185') || instance(g, party);
    const oldRules = optional(state, 'localRules');
    const local = stringMap(oldRules);
    const oldParties = local.get('parties');
    const perParty = stringMap(oldParties);
    for (const [key, info] of Object.entries(rules)) {
      if (!draft.local.has(key)) local.delete(key);
      else {
        const value = draft.local.get(key);
        if (info.length > 1) finiteInt(value, info[1], info[2], info[0]);
        else if (typeof value !== 'boolean') throw Error('请选择' + info[0]);
        local.set(key, boxed(g, info.length > 1 ? integer : boolean, value));
      }
    }
    for (const row of draft.rows) {
      const old = perParty.get(row.id);
      const custom = stringMap(old);
      if (!row.family) custom.delete('family');
      else {
        if (!Object.hasOwn(families, row.family) && current.rows.find(x => x.id === row.id)?.family !== row.family) {
          throw Error('请选择游戏中的意识形态阵营');
        }
        custom.set('family', str(row.family));
      }
      if (custom.size) perParty.set(row.id, writeStringMap(g, old, custom));
      else perParty.delete(row.id);
    }
    if (perParty.size) local.set('parties', writeStringMap(g, oldParties, perParty));
    else local.delete('parties');
    if (draft.successors) for (const row of draft.rows) {
      const records = draft.successors.get(row.id);
      if (!records) continue;
      const key = successorsKey + row.id;
      if (!records.size) { local.delete(key); continue; }
      const entries = [...records].sort(([a], [b]) => a - b).map(([date, candidate]) => {
        if (candidate.d?.name !== person || leaderDate(candidate) !== date) throw Error('继任领导人的任职日期无效');
        return [boxed(g, integer, date), candidate];
      });
      local.set(key, mapWrite(g, local.get(key), entries));
    }
    set(state, 'parties', javaArray(g, strings, ids));
    set(state, 'shares', javaArray(g, ints, draft.rows.map(row => row.share)));
    txt(state, 'incumbent', draft.incumbent);
    writeRef(state, 'localRules', mapSignature, writeStringMap(g, oldRules, local));
    if (draft.nominees) {
      const selected = new Map([...draft.nominees].filter(([key]) => ids.includes(key)));
      if ([...selected.values()].some(value => value.d?.name !== person)) throw Error('候选领导人格式与游戏不符');
      writeRef(state, 'nominees', mapSignature, writeStringMap(g, optional(state, 'nominees'), selected));
    }
    writeRef(data, 'partyOpening185', sig(party), state);
  }

  function clearOpening(g, id) {
    const data = country(g, id);
    if (optional(data, 'partyOpening185')) set(data, 'partyOpening185', null);
  }

  function readMusic(g) {
    const music = optional(root(g), 'music358');
    return mapEntries(music).flatMap(([id, bucket]) => readList(bucket).map((song, index) => {
      const raw = song.s;
      if (typeof raw !== 'string') throw Error('特殊音乐规则缺少文本');
      const parts = raw.split('|');
      const [tag, rings] = parts;
      const path = parts.slice(2, parts.length > 3 && /^(0|1)$/.test(parts.at(-1)) ? -1 : undefined).join('|');
      return {province: val(id, 'value'), index, tag, rings: Number(rings), path, raw};
    }));
  }

  function editMusic(g, previous, next, provinceCount) {
    if (next) {
      finiteInt(next.province, 0, provinceCount - 1, '目标省份');
      finiteInt(next.rings, 0, 3, '邻域圈数');
      if (!countries(g).includes(next.tag)) throw Error('请选择剧本中的占领国家');
      const path = next.path.trim();
      if (!path || path.split('/').some(part => !part || part === '..' || part === '.') || /[\\|:\u0000-\u001f]/.test(path)) {
        throw Error('请选择 music/ 目录中的文件，使用无竖线的相对路径');
      }
      next = {...next, encoded: [next.tag, next.rings, path, 0].join('|')};
    }
    const file = root(g);
    const old = optional(file, 'music358');
    const provinces = new Map(mapEntries(old).map(([id, bucket]) => [val(id, 'value'), {id, bucket, rows: readList(bucket)}]));
    if (previous) {
      const found = provinces.get(previous.province);
      if (found?.rows[previous.index]?.s !== previous.raw) throw Error('音乐规则已经变化，请重新打开');
      if (next?.province === previous.province) {
        found.rows[previous.index] = str(next.encoded);
        next = null;
      } else found.rows.splice(previous.index, 1);
    }
    if (next) {
      let destination = provinces.get(next.province);
      if (!destination) {
        destination = {id: boxed(g, integer, next.province), bucket: javaArrayList(g, []), rows: []};
        provinces.set(next.province, destination);
      }
      destination.rows.push(str(next.encoded));
    }
    const entries = [];
    for (const {id, bucket, rows} of provinces.values()) {
      if (!rows.length) continue;
      items(bucket, rows);
      entries.push([id, bucket]);
    }
    writeRef(file, 'music358', mapSignature, mapWrite(g, old, entries));
  }

  return {
    countries, catalogSource, catalog, politicalDefaults, applyPreset, opening, normalize, writeOpening, clearOpening,
    rules, families, leaderDate,
    spiritRows, readSpirit, editSpirit, removeSpirit, modifiers, spiritTexts, spiritInts,
    readMusic, editMusic
  };
})();

function studioPolitics(panel, section) {
  const data = studioPoliticsData;
  const read = () => studioGraph('');
  const tags = data.countries(read());
  const formatCountry = (tag, i) => typeof studioCountryDisplay === 'function'
    ? studioCountryDisplay(tag, i + 1) : tag + ' · ' + (i + 1);
  const countries = tags.map((tag, i) => [String(i + 1), formatCountry(tag, i)]);
  const names = new Map(countries);
  const countryName = id => names.get(String(id)) || '国家 #' + id;
  const save = g => studioSave('', Wire.pack(g.root));
  const body = el('div', panel);

  if (!document.getElementById('studio-politics-sticky-style')) {
    const style = document.createElement('style');
    style.id = 'studio-politics-sticky-style';
    style.textContent = [
      '.studio-spirit-sticky-bar{position:sticky;bottom:0;z-index:6;background:#f6f6ef;border-top:1px solid #c9d1c5;padding:8px 0;margin-top:8px;display:flex;gap:8px;flex-wrap:wrap}',
      '.studio-spirit-sticky-bar button{min-height:44px;min-width:44px;padding:0 14px}',
      '.studio-spirit-sticky-save{background:#285745;color:#fff;border-color:#285745;font-weight:600}',
      '@media(max-height:300px){.studio-spirit-sticky-bar{position:static}}',
    ].join('\n');
    document.head.appendChild(style);
  }

  if (section === '特殊音乐') {
    music();
    return;
  }
  if (section !== '开局政治') throw Error('未知的开局政治页面');

  if (typeof studioEnsureCountryLinks === 'function') studioEnsureCountryLinks(panel, '开局政治');
  const initialId = typeof studioEditorCountry === 'function' && tags.length
    ? Math.min(Math.max(1, studioEditorCountry(panel, tags)), tags.length)
    : (tags.length ? 1 : 0);
  const countryField = select(body, '国家', countries);
  countryField.dataset.studioNav = '1';
  if (initialId) countryField.value = String(initialId);
  if (typeof studioCountryFilter === 'function') studioCountryFilter(countryField);
  const content = el('div', body);
  const partyDrafts = new Map();
  let id = +countryField.value;
  let spiritDirty = false;
  let partyDirty = false;
  if (id && typeof studioSetEditorCountry === 'function') studioSetEditorCountry(panel, tags, id);
  countryField.onchange = () => {
    const next = +countryField.value;
    if (next === id) return;
    const proceed = () => {
      spiritDirty = false;
      partyDirty = false;
      id = next;
      if (id && typeof studioSetEditorCountry === 'function') studioSetEditorCountry(panel, tags, id);
      render();
    };
    if (spiritDirty && typeof studioConfirmDialog === 'function') {
      studioConfirmDialog({
        title: '切换国家',
        message: '当前民族精神表单有未保存的修改，切换国家将放弃这些修改。',
        confirmLabel: '放弃并切换',
        cancelLabel: '继续编辑',
        onConfirm: proceed,
        onCancel: () => { countryField.value = String(id); }
      });
      return;
    }
    proceed();
  };
  events();
  render();

  function render() {
    content.replaceChildren();
    if (!id) {
      el('p', content, '请选择剧本中的国家。');
      return;
    }
    const spirits = group(content, '开局民族精神');
    spirits.open = true;
    showSpirits(spirits);
    const parties = group(content, '开局政党及意识形态');
    parties.open = true;
    showParties(parties);
  }

  function showSpirits(panel) {
    const spiritStatus = el('p', panel);
    spiritStatus.setAttribute('role', 'status');
    spiritStatus.dataset.studioSpiritStatus = '';
    const editor = el('div', panel);
    const listing = el('div', panel);
    function reportSpirit(msg) {
      spiritStatus.textContent = msg;
      if (typeof status === 'function' && msg) status(msg);
    }
    function refresh() {
      listing.replaceChildren();
      const rows = data.spiritRows(read(), id);
      if (!rows.length) el('p', listing, '该国没有开局民族精神。');
      for (const [i, row] of rows.entries()) {
        const spirit = data.readSpirit(row);
        const line = el('div', listing);
        el('span', line, (spirit.sName || '未命名') + ' · ' + spirit.sTag + ' ');
        btn(line, '编辑', () => edit(i, spirit));
        btn(line, '移除', () => {
          const doRemove = () => {
            const g = read();
            if (val(data.spiritRows(g, id)[i], 'sTag') !== spirit.sTag) throw Error('民族精神已经变化，请重新打开');
            data.removeSpirit(g, id, i);
            save(g);
            spiritDirty = false;
            editor.replaceChildren();
            refresh();
            reportSpirit('已移除民族精神 · ' + (spirit.sName || spirit.sTag));
          };
          if (typeof studioConfirmDialog === 'function') {
            studioConfirmDialog({
              title: '移除民族精神',
              message: '确定要移除民族精神「' + (spirit.sName || spirit.sTag) + '」吗？',
              confirmLabel: '确认移除',
              cancelLabel: '取消',
              danger: true,
              onConfirm: () => {
                try { doRemove(); } catch (error) { reportSpirit(error.message); }
              }
            });
          } else {
            doRemove();
          }
        });
      }
    }

    function edit(index, original = {}) {
      editor.replaceChildren();
      spiritDirty = false;
      const p = el('fieldset', editor);
      el('legend', p, index < 0 ? '添加' : '编辑');
      p.addEventListener('input', () => { spiritDirty = true; });
      p.addEventListener('change', () => { spiritDirty = true; });
      const text = {};
      const integers = {};
      const effects = {};
      for (const [key, label] of Object.entries(data.spiritTexts)) {
        text[key] = input(p, label, original[key] || '', null, key === 'sDescription' ? 'area' : 'text');
      }
      if (typeof studioSpiritBuilder === 'object' && studioSpiritBuilder) {
        const openBuilder = focus => studioSpiritBuilder.open({
          auraField: text.statAura,
          effectsField: text.statEffects,
          whenField: text.statWhen,
          focus,
          title: text.sName.value.trim() || original.sName || original.sTag || '民族精神'
        });
        text.statAura.parentElement.after(btn(p, '可视化编辑持续修正', () => openBuilder('aura')));
        text.statEffects.parentElement.after(btn(p, '可视化编辑效果', () => openBuilder('effects')));
        text.statWhen.parentElement.after(btn(p, '可视化编辑条件', () => openBuilder('conditions')));
      }
      const conditions = [[0, '始终生效'], [1, '战争期间'], [2, '和平期间']];
      const condition = original.iConditionType ?? 0;
      if (!conditions.some(([value]) => value === condition)) conditions.push([condition, '现有值 · ' + condition]);
      integers.iConditionType = select(p, data.spiritInts.iConditionType, conditions);
      integers.iConditionType.value = String(condition);
      for (const [key, label] of Object.entries(data.spiritInts).filter(([key]) => key !== 'iConditionType')) {
        integers[key] = input(p, label, original[key] ?? 0, null, 'number');
        integers[key].min = '0';
      }
      el('small', p, '持续回合从开局起算，0 表示无回合限制。');
      const bonuses = group(p, '修正（%）');
      for (const [key, label] of Object.entries(data.modifiers)) {
        const percent = original[key] ? Number((original[key] * 100).toPrecision(7)) : 0;
        const field = input(bonuses, label + '（%）', percent, null, 'number');
        field.step = 'any';
        effects[key] = {field, displayed: field.value};
      }
      const stickyBar = el('div', p);
      stickyBar.className = 'studio-spirit-sticky-bar';
      const saveBtn = btn(stickyBar, '保存民族精神', () => {
        const g = read();
        if (index >= 0 && val(data.spiritRows(g, id)[index], 'sTag') !== original.sTag) {
          throw Error('民族精神已经变化，请重新打开');
        }
        const values = Object.fromEntries(Object.entries(text).map(([key, field]) => [key, field.value]));
        for (const [key, field] of Object.entries(integers)) values[key] = num(field.value);
        for (const [key, {field, displayed}] of Object.entries(effects)) {
          if (field.value !== displayed) values[key] = num(field.value, -Infinity, Infinity, false) / 100;
        }
        data.editSpirit(g, id, index, values);
        save(g);
        spiritDirty = false;
        editor.replaceChildren();
        refresh();
        reportSpirit('已保存民族精神 · ' + (values.sName?.trim() || values.sTag?.trim() || ''));
      });
      saveBtn.className = 'studio-spirit-sticky-save';
      btn(stickyBar, '取消', () => {
        spiritDirty = false;
        editor.replaceChildren();
      });
    }
    btn(panel, '添加民族精神', () => edit(-1));
    refresh();
  }

  function showParties(panel) {
    const tag = tags[id - 1];
    const problem = el('p', panel);
    problem.setAttribute('role', 'alert');
    const status = el('p', panel);
    status.setAttribute('role', 'status');
    status.dataset.studioPartyStatus = '';
    let ruleDoc;
    try {
      const bytes = studioDoc('_RULES.json')?.bytes;
      ruleDoc = bytes ? globalPresetData.gameJSON(bytes) : undefined;
    } catch (error) {
      el('p', panel, '无法读取剧本规则配置（_RULES.json） · ' + error.message);
    }
    function readSource(key, path, label, decode) {
      try {
        const source = data.catalogSource(ruleDoc, key, () => studioReference(path));
        el('p', panel, label + ' · ' + source.label);
        if (source.label.startsWith('缺少')) {
          const detail = el('details', panel);
          el('summary', detail, '详细信息');
          el('small', detail, '可在项目资源或全局编辑器中关联游戏资料包（需包含 ' + path + '）。');
        }
        return decode(source.data, tag);
      } catch (error) {
        el('p', panel, label + ' · ' + error.message);
        return decode(null, tag);
      }
    }
    panel.addEventListener('input', () => { partyDirty = true; });
    panel.addEventListener('change', () => { partyDirty = true; });
    const directory = readSource('parties', 'frontline/parties.json', '政党目录', data.catalog);
    const defaults = readSource('politicalRules', 'frontline/political_rules.json', '政治规则', data.politicalDefaults);
    if (!partyDrafts.has(id)) partyDrafts.set(id, {draft: data.opening(read(), id), overrides: new Map()});
    const {draft, overrides} = partyDrafts.get(id);
    const rows = el('div', panel);
    const summary = el('p', panel);
    let supportField;
    function partyAction(action, errorTarget) {
      return () => {
        problem.textContent = status.textContent = '';
        try { action(); }
        catch (error) {
          problem.textContent = error.message;
          const field = errorTarget?.();
          if (field) {
            field.closest('details').open = true;
            field.focus({preventScroll:true});
          }
          problem.scrollIntoView({block:'nearest'});
        }
      };
    }
    const updateTotal = () => {
      summary.textContent = '总支持率 ' + (draft.rows.reduce((sum, row) => sum + row.share, 0) / 10).toFixed(1) + '%';
    };
    const leaderChoices = projectHost.people();
    const dateDoc=studioDoc('_INFO.json');
    let openingDate=0;
    if (dateDoc) {
      const date=jsonDocument(dateDoc.bytes)?.Data_Scenario_Info?.[0];
      if (date && Number.isInteger(date.Year) && Number.isInteger(date.Month) && Number.isInteger(date.Day)) {
        openingDate=date.Year*10000+date.Month*100+date.Day;
      }
    }
    function selectedPerson(field) {
      if (!field.value) throw Error('请选择已载入的游戏人物');
      const effect=Wire.parse(new Uint8Array(projectHost.outcome(field.value,id))).root;
      return get(effect,'data');
    }
    function humanDate(value) {
      return Math.floor(value/10000)+'-'+Math.floor(value/100)%100+'-'+value%100;
    }
    const pickParty = select(panel, '新政党', [['', '请选择'], ...directory.parties]);
    btn(panel, '加入名单', partyAction(() => {
      const key = pickParty.value;
      if (!directory.parties.has(key)) throw Error('请选择当前国家可用的政党');
      if (draft.rows.some(row => row.id === key)) throw Error('该政党已在名单中');
      draft.rows.push({id: key, share: 0, family: ''});
      if (!draft.incumbent) draft.incumbent = key;
      fill();
    })).disabled = !directory.available;
    if (directory.preset) {
      btn(panel, '读取所选政党资料中的开局预设', partyAction(() => {
        const omitted = draft.rows.filter(row => !Object.hasOwn(directory.preset.shares, row.id));
        data.applyPreset(draft, directory.preset);
        fill();
        if (omitted.length) status.textContent = '预设不含 ' + omitted.length + ' 个原名单政党，保存后使用预设名单。';
      }));
    }
    btn(panel, '将支持率按比例调至 100%', partyAction(() => { data.normalize(draft.rows); fill(); }));
    const rules = group(panel, '本剧本的政治规则');
    const controls = new Map();
    for (const [key, [label, min, max]] of Object.entries(data.rules)) {
      const saved = draft.local.get(key);
      const inherited = defaults[key];
      const carry = overrides.get(key);
      if (min !== undefined) {
        const field = input(rules, label, carry ?? saved ?? '', null, 'number');
        field.placeholder = typeof inherited === 'number' ? '沿用 ' + inherited : '沿用政治资料';
        field.min = String(min);
        field.max = String(max);
        field.oninput = () => overrides.set(key, field.value);
        controls.set(key, {field, read: () => field.value ? num(field.value, min, max) : undefined});
      } else {
        const hint = typeof inherited === 'boolean' ? '沿用 · ' + (inherited ? '允许' : '禁止') : '沿用政治资料';
        const field = select(rules, label, [['', hint], ['yes', '允许'], ['no', '禁止']]);
        field.value = carry ?? (saved === undefined ? '' : saved ? 'yes' : 'no');
        field.onchange = () => overrides.set(key, field.value);
        controls.set(key, {field, read: () => field.value ? field.value === 'yes' : undefined});
      }
    }
    let invalidControl;
    const saveParty = btn(panel, '保存开局政党', partyAction(() => {
      invalidControl = null;
      const local = new Map(draft.local);
      for (const [key, control] of controls) {
        invalidControl = control.field;
        const value = control.read();
        if (value === undefined) local.delete(key);
        else local.set(key, value);
      }
      invalidControl = null;
      const g = read();
      data.writeOpening(g, id, {...draft, local}, directory);
      save(g);
      partyDirty = false;
      partyDrafts.delete(id);
      render();
      content.querySelector('[data-studio-party-status]').textContent = '已保存开局政党';
      if (typeof status === 'function') status('已保存开局政党');
    }, () => invalidControl || supportField || rows.querySelector('input[type="number"]')));
    panel.insertBefore(problem, saveParty);
    btn(panel, '清除开局政党设置', () => {
      const doClear = () => {
        const g = read();
        data.clearOpening(g, id);
        save(g);
        partyDirty = false;
        partyDrafts.delete(id);
        render();
        const node = content.querySelector('[data-studio-party-status]');
        if (node) node.textContent = '已清除开局政党设置';
        if (typeof status === 'function') status('已清除开局政党设置');
      };
      if (typeof studioConfirmDialog === 'function') {
        studioConfirmDialog({
          title: '清除 ' + countryName(id) + ' 的开局政党设置',
          message: '游戏将根据政治资料生成默认的开局党派。',
          confirmLabel: '清除',
          cancelLabel: '取消',
          danger: true,
          onConfirm: doClear
        });
      } else {
        const confirm = popupStudio('清除 ' + countryName(id) + ' 的开局政党设置');
        el('p', confirm, '游戏将根据政治资料生成默认的开局党派。');
        btn(confirm, '清除', () => { confirm.close(); doClear(); });
      }
    }).disabled = !draft.rows.length;
    fill();

    function fill() {
      supportField = null;
      rows.replaceChildren();
      const choices = draft.rows.map(row => [row.id, directory.parties.get(row.id) || row.id]);
      const incumbent = select(rows, '开局执政党', [['', '请选择'], ...choices]);
      incumbent.value = draft.incumbent;
      incumbent.onchange = () => { draft.incumbent = incumbent.value; };
      for (const [index, row] of draft.rows.entries()) {
        const heading = choices[index][1];
        const p = group(rows, '');
        const caption = p.querySelector('summary');
        const color = directory.colors.get(row.id);
        if (color) {
          const swatch = el('span', caption, '■ ');
          swatch.style.color = color;
          swatch.setAttribute('aria-hidden', 'true');
          swatch.title = color;
        }
        const rowSummary = el('span', caption);
        const showShare = () => {
          rowSummary.textContent = heading + ' · ' + (Number.isFinite(row.share) ? (row.share / 10).toFixed(1) + '%' : '支持率无效');
        };
        showShare();
        const support = input(p, '支持率（%）', row.input ?? (row.share / 10).toFixed(1), null, 'number');
        support.step = '0.1';
        support.min = '0';
        support.max = '100';
        support.oninput = () => {
          supportField = support;
          row.input = support.value;
          const amount = Number(support.value);
          row.share = support.value && Number.isFinite(amount) && Math.abs(amount * 10 - Math.round(amount * 10)) < 1e-8
            ? Math.round(amount * 10) : NaN;
          showShare();
          updateTotal();
        };
        const familyOptions = [['', '沿用政治资料'], ...Object.entries(data.families)];
        if (row.family && !Object.hasOwn(data.families, row.family)) familyOptions.push([row.family, '现有值 · ' + row.family]);
        const family = select(p, '意识形态阵营', familyOptions);
        family.value = row.family;
        family.onchange = () => { row.family = family.value; };
        if (draft.nominees.has(row.id)) {
          el('p', p, '候选领导人 · ' + (val(draft.nominees.get(row.id), 'sName') || '已选'));
          btn(p, '清除候选领导人', () => { draft.nominees.delete(row.id); fill(); });
        }
        const successors=draft.successors.get(row.id)||new Map();
        for (const [date,candidate] of [...successors].sort(([a],[b])=>a-b)) {
          const line=el('div',p);
          el('span',line,humanDate(date)+' · '+val(candidate,'sName')+' ');
          btn(line,'移除继任人选',()=>{ successors.delete(date); fill(); });
        }
        if (leaderChoices.length) {
          const leader = picker(p, '候选领导人', leaderChoices);
          btn(p, '设为该党候选领导人', () => {
            const candidate=selectedPerson(leader);
            if (openingDate && data.leaderDate(candidate)>openingDate) throw Error('此人物的任职日在开局之后，请添加为继任人选');
            draft.nominees.set(row.id,candidate);
            fill();
          });
          btn(p,'按资料的任职日期添加继任人选',()=>{
            const candidate=selectedPerson(leader), date=data.leaderDate(candidate);
            if (!openingDate) throw Error('请先在剧本设置中填写开局日期');
            if (date<=openingDate) throw Error('继任人选的任职日必须晚于开局日期');
            if (successors.has(date)) throw Error('同一任职日已有继任人选，请先移除该人选');
            successors.set(date,candidate);
            draft.successors.set(row.id,successors);
            fill();
          });
        }
        btn(p, '移出名单', () => {
          draft.rows.splice(index, 1);
          draft.nominees.delete(row.id);
          if (draft.incumbent === row.id) draft.incumbent = '';
          fill();
        });
      }
      updateTotal();
    }
  }

  function events() {
    const box = group(body, '政治事件与剧情测试');
    if (typeof M === 'undefined' || !M) {
      el('p', box, '打开同一剧本的事件文件后即可检查和试跑。');
      return;
    }
    function open(tag) {
      if (!M.native.some(event => val(event, 'sEventTag') === tag)) throw Error('请先选择事件');
      panel.closest('dialog')?.close();
      $('type').value = 'native';
      $('search').value = '';
      active = tag;
      page = Math.floor(getrows().findIndex(row => row[0] === tag) / 24);
      draw();
    }
    const isPolitical = event => of(event, 'lDecisions').some(option => of(option, 'lOutcomes').some(effect => {
      const kind = effect.d.name.slice(P.length);
      return /Ideology|NationalSpirit|Party|Leader|Government/.test(kind) ||
        kind === 'EventData$Outcome' && /^(party|politics|government|leader|ideology|spirit)([./]|$)/i
          .test(effect.parts.find(part => Object.hasOwn(part.vals, 'key'))?.vals.key?.s || '');
    }));
    const native = M.native;
    const political = native.filter(isPolitical);
    const selection = select(box, '事件', [['', '请选择'], ...[...political, ...native.filter(event => !political.includes(event))]
      .map(event => [val(event, 'sEventTag'), (isPolitical(event) ? '政治 · ' : '') + val(event, 'sEventName') + ' · ' + val(event, 'sEventTag')])]);
    btn(box, '打开选项条件与效果编辑器', () => open(selection.value)).disabled = !native.length;
    btn(box, '新增政治事件', () => {
      panel.closest('dialog')?.close();
      $('type').value = 'native';
      resetList();
      $('new').click();
    });
    function start(sweep) {
      const event = native.find(event => val(event, 'sEventTag') === selection.value);
      if (!event) throw Error('请先选择试跑的事件');
      const country = val(event, 'iCivID_Recipient');
      trial(event, false, country > 0 ? countryAlias(tags[country - 1] || '#' + country) : '#1', sweep);
    }
    btn(box, '试跑所选事件', () => start(false)).disabled = !native.length;
    btn(box, '试跑全部路线', () => start(true)).disabled = !native.length;
    btn(box, '检查剧情', () => {
      const issues = examine();
      const dialog = popupStudio('剧情检查');
      if (!issues.length) el('p', dialog, '事件日期、选项和引用检查通过。');
      for (const [type, tag, message] of issues) {
        const line = el('div', dialog);
        el('span', line, tag + ' · ' + message + ' ');
        if (type === 'native') btn(line, '打开事件', () => { dialog.close(); open(tag); });
      }
    });
  }

  function music() {
    if (!studioDoc('_PD')) {
      el('p', body, '请从同一剧本打开省份归属文件，以便核对省份编号。');
      return;
    }
    const total = of(studioGraph('_PD').root, 'lProvinceOwners').length;
    const musicStatus = el('p', body);
    musicStatus.setAttribute('role', 'status');
    musicStatus.dataset.studioMusicStatus = '';
    const reportMusic = msg => {
      musicStatus.textContent = msg;
      if (typeof status === 'function' && msg) status(msg);
    };
    const editor = el('div', body);
    const results = el('div', body);
    const filter = input(body, '筛选省份、国家或音乐', '', null, 'search');
    body.insertBefore(filter.parentElement, results);
    filter.oninput = refresh;
    btn(body, '新增占领音乐', () => edit(null));
    refresh();

    function refresh() {
      results.replaceChildren();
      const query = filter.value.trim().toLowerCase();
      const rows = data.readMusic(read()).filter(row =>
        [row.province, row.tag, row.path].some(value => String(value).toLowerCase().includes(query)));
      if (!rows.length) el('p', results, '没有对应的特殊音乐规则。');
      for (const row of rows) {
        const line = el('div', results);
        el('span', line, '省份 #' + row.province + ' · ' + row.tag + ' · 邻域 ' + row.rings + ' 圈 · ' + row.path + ' ');
        btn(line, '编辑', () => edit(row));
        btn(line, '删除', () => {
          const doDelete = () => {
            const g = read();
            data.editMusic(g, row, null, total);
            save(g);
            editor.replaceChildren();
            refresh();
            reportMusic('已删除音乐规则 · 省份 #' + row.province);
          };
          if (typeof studioConfirmDialog === 'function') {
            studioConfirmDialog({
              title: '删除特殊音乐规则',
              message: '确定要删除省份 #' + row.province + '（' + row.tag + ' · ' + row.path + '）的音乐规则吗？',
              confirmLabel: '确认删除',
              cancelLabel: '取消',
              danger: true,
              onConfirm: () => {
                try { doDelete(); } catch (error) { reportMusic(error.message); }
              }
            });
          } else {
            doDelete();
          }
        });
      }
    }

    function edit(previous) {
      editor.replaceChildren();
      const p = el('fieldset', editor);
      el('legend', p, previous ? '编辑占领音乐' : '新增占领音乐');
      const province = input(p, '目标省份编号', previous?.province ?? '', null, 'number');
      province.min = '0';
      province.max = String(total - 1);
      if (typeof showMap === 'function') btn(p, '在地图上选择目标省份', () => showMap(province, false));
      const tag = select(p, '占领国家', [['', '请选择'], ...tags.map((tag, i) => [tag, countryName(i + 1)])]);
      tag.value = previous?.tag || '';
      if (typeof studioCountryFilter === 'function') studioCountryFilter(tag);
      const rings = select(p, '邻域圈数', [[0, '仅目标省份'], [1, '1 圈'], [2, '2 圈'], [3, '3 圈']]);
      rings.value = String(previous?.rings ?? 0);
      const path = input(p, '音乐文件相对路径', previous?.path ?? '', null);
      path.placeholder = 'music/theme.ogg';
      btn(p, '保存音乐规则', () => {
        const g = read();
        const nextProvince = num(province.value, 0, total - 1);
        data.editMusic(g, previous, {province: nextProvince, tag: tag.value,
          rings: +rings.value, path: path.value}, total);
        save(g);
        editor.replaceChildren();
        refresh();
        reportMusic('已保存音乐规则 · 省份 #' + nextProvince);
      });
      btn(p, '取消', () => editor.replaceChildren());
    }
  }
}
