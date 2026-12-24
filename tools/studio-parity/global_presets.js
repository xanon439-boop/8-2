const globalPresetData = (() => {
  const indexName = 'Age_of_Civilizations';
  const allianceIndexLabel = 'Data';
  const encoder = new TextEncoder();
  const decoder = new TextDecoder('utf-8', {fatal: true});
  const string = (key, label, options = {}) => ({key, label, type: 'text', ...options});
  const bool = (key, label) => ({key, label, type: 'bool'});
  const numeric = (key, label, min, max, type = 'int') => ({key, label, min, max, type});
  const color = (key, label) => ({key, label, type: 'object', of: 'Color_GameData', color: true});
  const listOf = (key, label, of, options = {}) => ({key, label, type: 'list', of, ...options});
  const scalar = (label, options = {}) => string('', label, options);
  const country = scalar('文明标签', {token: true, source: 'civilizations'});
  const mandatory = {required: true};
  const name = string('sName', '显示名称', mandatory);
  const packageName = string('sPackageName', '包名称', mandatory);
  const countryColor = [
    numeric('iR', '红色', 0, 255), numeric('iG', '绿色', 0, 255), numeric('iB', '蓝色', 0, 255)
  ];
  const mapColor = [
    numeric('fR', '红色', 0, 1, 'float'), numeric('fG', '绿色', 0, 1, 'float'), numeric('fB', '蓝色', 0, 1, 'float')
  ];
  const terrainFields = [
    name, string('sIconName', '地形图标', {source: 'terrain'}), color('oColor', '地图颜色'),
    numeric('fMovementCost', '移动花费', undefined, undefined, 'float'),
    numeric('fDefensiveModifier', '防御修正', undefined, undefined, 'float'),
    numeric('fMilitaryUpkeepModifier', '军费维护修正', undefined, undefined, 'float'),
    numeric('fPopulationGrowthModifier', '人口增长修正', undefined, undefined, 'float'),
    numeric('fEconomyGrowthModifier', '经济增长修正', undefined, undefined, 'float'),
    numeric('fBuildCostModifier', '建筑成本修正', undefined, undefined, 'float'),
    numeric('fBaseDevelopmentLevel', '基础发展修正', undefined, undefined, 'float'),
    numeric('iBaseProvinceValue', '基础省份价值'),
    numeric('frontlineCombatWidth', '战场宽度', 0)
  ];
  const diplomacyColors = {
    ALLIANCE: '同盟', AT_WAR: '交战', DEFENSIVE_PACT: '防御条约',
    INDEPENDENCE: '独立保障', MILITARY_ACCESS: '军事通行', NEUTRAL: '中立',
    OWN_PROVINCES: '本国省份', PACT: '互不侵犯', PACT_MAX: '条约强色', VASSAL: '附庸'
  };
  const definitions = {
    Color_GameData: mapColor,
    Line_GameData: [
      string('sImageName', '纹理文件', {source: 'lines', token: true, required: true}),
      bool('flipX', '水平镜像'), bool('movable', '允许移动'), bool('reapeatImage', '平铺纹理')
    ],
    ServiceRibbon_GameData: [listOf('lLayers', '奖章图层（按绘制顺序）', 'ServiceRibbon_Overlay_GameData', {min: 1})],
    ServiceRibbon_Overlay_GameData: [
      numeric('iPosX', '横向位置'), numeric('iWidth', '显示宽度', 1), bool('reflected', '镜像')
    ],
    Alliances_Names_GameData: [packageName, listOf('lBundles', '词组（按拼接顺序）', 'Alliances_Names_GameData_Bundle', {min: 1})],
    Alliances_Names_GameData_Bundle: [listOf('sWords', '候选词', scalar('候选词', mandatory), {min: 1})],
    Unions_GameData: [listOf('lUnions', '文明联盟预设', 'Union_GameData')],
    Union_GameData: [
      string('lCreateCivTag', '合并后的文明', {token: true, source: 'civilizations'}),
      listOf('lCivsTags', '可参与文明', country, {min: 2, unique: true})
    ],
    PalletOfCivsColors_Civ_GameData: [color('oColor', '文明颜色')],
    Civilization_GameData3: [
      ...countryColor, string('sCivTag', '文明标签', {token: true, readOnly: true}),
      {key: 'sr_GameData', label: '文明奖章', type: 'object', of: 'Civilization_ServiceRibbon_GameData'}
    ],
    Civilization_GameData: countryColor,
    Civilization_ServiceRibbon_GameData: [
      string('sSRTAG', '奖章样式', {source: 'ribbons', token: true, allowEmpty: true}),
      listOf('lColors', '奖章图层颜色', 'Color_GameData')
    ],
    DiplomacyColors_GameData2: [
      name, ...Object.entries(diplomacyColors).map(([key, label]) => color('COLOR_DIPLOMACY_' + key, label)),
      ...[['NEGATIVE', '负面关系'], ['POSITIVE', '正面关系']].map(([key, label]) =>
        ({key: 'COLOR_DIPLOMACY_' + key, label, type: 'array', of: 'Color_GameData', count: 10}))
    ],
    Continent_GameData: [name, ...mapColor],
    Region_GameData: [name, ...mapColor],
    Package_ContinentsData: [packageName, listOf('lContinentsTags', '大洲顺序', scalar('大洲标签', {token: true, source: 'continentData'}), {min: 1, unique: true})],
    Package_RegionsData: [packageName, listOf('lRegionsTags', '区域顺序', scalar('区域标签', {token: true, source: 'regionData'}), {min: 1, unique: true})]
  };
  const terrain = 'game/terrain_types/';
  const lines = 'game/lines/';
  const ribbons = 'game/service_ribbons/';
  const alliances = 'game/alliance_names/';
  const diplomacy = 'game/diplomacy_colors/packages/';
  const civs = 'game/civilizations/';
  const palette = 'game/pallets_of_civs_colors/';
  const continent = 'map/data/continents/';
  const region = 'map/data/regions/';
  const sections = {
    terrain: {label: '地形类型', prefix: terrain, index: terrain + indexName, ext: '.json', json: terrainFields},
    unions: {label: '文明联盟', path: 'game/unions/data', schema: 'Unions_GameData'},
    allianceNames: {label: '随机联盟名称包', prefix: alliances, index: alliances + indexName + '.json', jsonIndex: true, schema: 'Alliances_Names_GameData'},
    palette: {label: '文明颜色盘', prefix: palette, index: palette + indexName, schema: 'PalletOfCivsColors_Civ_GameData', hierarchy: true},
    ribbons: {label: '奖章样式', prefix: ribbons, index: ribbons + indexName, schema: 'ServiceRibbon_GameData'},
    diplomacy: {label: '外交配色', prefix: diplomacy, index: diplomacy + indexName, schema: 'DiplomacyColors_GameData2'},
    lines: {label: '线条样式', prefix: lines, index: lines + indexName, schema: 'Line_GameData'},
    playable: {label: '可游戏文明注册', prefix: civs, index: civs + indexName, schema: 'Civilization_GameData3', legacy: 'Civilization_GameData'},
    continentPacks: {label: '大洲包', prefix: continent + 'packges/', schema: 'Package_ContinentsData'},
    continentData: {label: '大洲名称与颜色', prefix: continent + 'packges_data/', schema: 'Continent_GameData'},
    regionPacks: {label: '区域包', prefix: region + 'packges/', schema: 'Package_RegionsData'},
    regionData: {label: '区域名称与颜色', prefix: region + 'packges_data/', schema: 'Region_GameData'}
  };

  function plain(value) {
    return value && typeof value === 'object' && !Array.isArray(value);
  }

  function token(value) {
    if (typeof value !== 'string' || !/^[\p{L}\p{N}_][\p{L}\p{N}_.-]*$/u.test(value) ||
        value === indexName || value.length > 120 || value.endsWith('.')) throw Error('请填写有效的游戏资源标签');
    return value;
  }

  function text(bytes) {
    return bytes ? decoder.decode(bytes).replace(/^\uFEFF/, '') : '';
  }

  function binaryText(value) {
    return encoder.encode(value);
  }

  function gameJSON(bytes) {
    const source = text(bytes);
    try {
      return JSON.parse(source);
    } catch {
      // LibGDX's minimal JSON format also allows bare names and bare string values.
      let offset = 0;
      function skip() {
        const match = /^(?:\s+|\/\/[^\n]*|\/\*[\s\S]*?\*\/)*/.exec(source.slice(offset))[0];
        offset += match.length;
      }
      function stringValue(stop) {
        skip();
        const quoted = /^"(?:[^"\\]|\\.)*"/.exec(source.slice(offset));
        if (quoted) {
          offset += quoted[0].length;
          return JSON.parse(quoted[0]);
        }
        const start = offset;
        while (offset < source.length && !stop.includes(source[offset]) && !/^\/[/*]/.test(source.slice(offset, offset + 2))) offset++;
        const value = source.slice(start, offset).trim();
        if (!value) throw Error('LibGDX JSON 字段为空');
        return value;
      }
      function read() {
        skip();
        const start = source[offset];
        if (start === '{' || start === '[') {
          offset++;
          const result = start === '{' ? Object.create(null) : [];
          const end = start === '{' ? '}' : ']';
          skip();
          while (source[offset] !== end) {
            if (start === '{') {
              const key = stringValue(':\r\n');
              skip();
              if (source[offset++] !== ':') throw Error('LibGDX JSON 字段缺少分隔符');
              result[key] = read();
            } else result.push(read());
            skip();
            if (source[offset] === ',') offset++;
            else if (source[offset] !== end && /\S/.test(source.slice(offset - 1, offset))) {
              throw Error('LibGDX JSON 列表缺少分隔符');
            }
            skip();
          }
          offset++;
          return result;
        }
        const quoted = source[offset] === '"';
        const raw = stringValue(',]}\r\n');
        if (quoted) return raw;
        if (raw === 'true' || raw === 'false' || raw === 'null') return JSON.parse(raw);
        return /^-?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?$/.test(raw) ? Number(raw) : raw;
      }
      const result = read();
      skip();
      if (offset !== source.length) throw Error('LibGDX JSON 有额外内容');
      return result;
    }
  }

  function jsonBytes(value) {
    return binaryText(JSON.stringify(value, null, 2) + '\n');
  }

  function index(bytes, json = false) {
    if (!json) return text(bytes).split(';').map(value => value.trim()).filter(Boolean).map(key => ({key, enabled: true}));
    const model = bytes ? gameJSON(bytes) : {Age_of_Civilizations: allianceIndexLabel, Data_Random_Alliance_Names: []};
    if (!Array.isArray(model.Data_Random_Alliance_Names)) throw Error('随机联盟索引缺少 Data_Random_Alliance_Names');
    return model.Data_Random_Alliance_Names.map(row => ({key: row.Tag, enabled: Boolean(row.Enabled)}));
  }

  function indexBytes(rows, json = false, previous = null) {
    if (new Set(rows.map(row => row.key)).size !== rows.length) throw Error('注册表重复引用同一标签');
    if (!json) return binaryText(rows.map(row => token(row.key) + ';').join(''));
    const model = previous ? gameJSON(previous) : {Age_of_Civilizations: allianceIndexLabel};
    const prior = new Map((model.Data_Random_Alliance_Names || []).map(row => [row.Tag, row]));
    model.Data_Random_Alliance_Names = rows.map(row => ({...prior.get(row.key), Tag: token(row.key), Enabled: row.enabled}));
    return jsonBytes(model);
  }

  const ref = name => 'L' + (P + name).replaceAll('.', '/') + ';';
  const colorArray = '[L' + P + 'Color_GameData;';
  const arrayList = 'java.util.ArrayList';

  function javaField(f) {
    switch (f.type) {
      case 'text': return {k: 'L', name: f.key, sig: str('Ljava/lang/String;')};
      case 'bool': return {k: 'Z', name: f.key};
      case 'int': return {k: 'I', name: f.key};
      case 'float': return {k: 'F', name: f.key};
      case 'list': return {k: 'L', name: f.key, sig: str('Ljava/util/List;')};
      case 'object': return {k: 'L', name: f.key, sig: str(ref(f.of))};
      case 'array': return {k: '[', name: f.key, sig: str('[' + ref(f.of))};
      default: throw Error('未知的游戏预设字段');
    }
  }

  function descriptor(name, uid, fields, flags = 2) {
    const bytes = new Uint8Array(8);
    new DataView(bytes.buffer).setBigInt64(0, uid);
    const ref = f => Number(f.k === 'L' || f.k === '[');
    fields.sort((a, b) => ref(a) - ref(b) || (a.name < b.name ? -1 : Number(a.name > b.name)));
    return {t: 114, name, uid: bytes, fields, flags, sup: null, ann: []};
  }

  const descs = new Map(Object.entries(definitions).map(([name, fields]) =>
    [P + name, descriptor(P + name, 0n, fields.map(javaField))]));
  descs.set(arrayList, descriptor(arrayList, 8683452581122892189n, [{k: 'I', name: 'size'}], 3));
  descs.set(colorArray, descriptor(colorArray, -2679087712373584748n, []));

  function rawNumber(raw, type) {
    const data = new DataView(raw.buffer, raw.byteOffset, raw.byteLength);
    return type === 'float' ? data.getFloat32(0) : data.getInt32(0);
  }

  function nodeValues(node, name) {
    if (!node || node.d.name !== P + name) throw Error('预设数据的游戏类类型不符 · ' + name);
    return Object.fromEntries(definitions[name].map(f => [f.key, fromWire(f, get(node, f.key))]));
  }

  function fromWire(f, raw) {
    if (raw == null) return defaultValue(f);
    if (f.type === 'text') return raw.s;
    if (f.type === 'bool') return Boolean(raw[0]);
    if (f.type === 'int' || f.type === 'float') return rawNumber(raw, f.type);
    if (f.type === 'object') return nodeValues(raw, f.of);
    const records = f.type === 'array' ? raw.items : list(raw);
    return records.map(node => typeof f.of === 'string' ? nodeValues(node, f.of) : fromWire(f.of, node));
  }

  function defaultFields(fields) {
    return Object.fromEntries(fields.map(f => [f.key, defaultValue(f)]));
  }

  function defaultValue(f) {
    switch (f.type) {
      case 'text': return '';
      case 'bool': return false;
      case 'int':
      case 'float': return f.min > 0 ? f.min : 0;
      case 'array': return Array.from({length: f.count}, () => defaultFields(definitions[f.of]));
      case 'list': return [];
      case 'object': return defaultFields(definitions[f.of]);
      default: throw Error('未知的游戏预设字段');
    }
  }

  function validate(f, value) {
    if (f.type === 'text') {
      if (typeof value !== 'string' || f.required && !value.trim()) throw Error('请填写' + f.label);
      if (f.token && (value || !f.allowEmpty)) token(value);
    } else if (f.type === 'bool') {
      if (typeof value !== 'boolean') throw Error('请选择' + f.label);
    } else if (f.type === 'float' || f.type === 'int') {
      const valid = f.type === 'int' ? Number.isInteger(value) && value >= -2147483648 && value <= 2147483647
        : Number.isFinite(Math.fround(value));
      if (!valid || value < f.min || value > f.max) throw Error(f.label + '超出游戏允许范围');
    } else if (f.type === 'object') validateFields(definitions[f.of], value);
    else {
      if (!Array.isArray(value) || f.count != null && value.length !== f.count ||
          f.min != null && value.length < f.min) throw Error(f.label + '数量不符合要求');
      if (f.unique && new Set(value).size !== value.length) throw Error(f.label + '有重复项');
      value.forEach(row => typeof f.of === 'string' ? validateFields(definitions[f.of], row) : validate(f.of, row));
    }
  }

  function validateFields(fields, values) {
    if (!plain(values)) throw Error('缺少预设记录');
    for (const f of fields) validate(f, values[f.key]);
  }

  function toWire(f, value, graph, previous) {
    if (f.type === 'text') return str(value);
    if (f.type === 'bool' || f.type === 'int') return number(f.type === 'bool' ? 'Z' : 'I', value);
    if (f.type === 'float') {
      const raw = new Uint8Array(4);
      new DataView(raw.buffer).setFloat32(0, value);
      return raw;
    }
    if (f.type === 'object') return writeNode(f.of, value, graph, previous);
    const old = previous ? (f.type === 'array' ? previous.items : list(previous)) : [];
    const nodes = value.map((row, i) => typeof f.of === 'string'
      ? writeNode(f.of, row, graph, old[i]) : toWire(f.of, row, graph, old[i]));
    if (f.type === 'array') {
      return {t: 117, d: previous?.d || graph?.descs.get(colorArray) || descs.get(colorArray), n: nodes.length, items: nodes};
    }
    const node = previous || Wire.instantiate(graph?.descs.get(arrayList) || descs.get(arrayList));
    if (!previous) node.parts[0].ann = [{t: 119, b: number('I', 0)}];
    items(node, nodes);
    return node;
  }

  function writeNode(name, values, graph, previous) {
    const expected = P + name;
    if (previous && previous.d.name !== expected) throw Error('预设数据类型不符 · ' + name);
    const node = previous || Wire.instantiate(graph?.descs.get(expected) || descs.get(expected));
    for (const f of definitions[name]) {
      const old = get(node, f.key);
      const value = values[f.key];
      if (previous && f.type === 'float' && rawNumber(old, f.type) === value) continue;
      set(node, f.key, toWire(f, value, graph, old));
    }
    return node;
  }

  function read(definition, bytes, key) {
    if (definition.json) {
      const previous = bytes ? gameJSON(bytes) : {};
      if (!plain(previous)) throw Error('地形文件应是 Terrain_GameData3 记录');
      return {fields: definition.json, values: {...defaultFields(definition.json), ...previous,
        oColor: {...defaultFields(mapColor), ...previous.oColor}}, previous};
    }
    const graph = bytes ? Wire.parse(bytes) : null;
    const actual = graph?.root.d.name.startsWith(P) ? graph.root.d.name.slice(P.length) : null;
    if (bytes && actual !== definition.schema && actual !== definition.legacy) throw Error('预设文件的游戏类类型不符');
    const schema = actual || definition.schema;
    const fields = definitions[schema];
    const values = graph ? nodeValues(graph.root, schema) : defaultFields(fields);
    if (schema === 'Civilization_GameData3' && !values.sCivTag) values.sCivTag = key || '';
    return {graph, fields, values, schema};
  }

  function write(definition, model, key) {
    const {fields, values, graph, schema} = model;
    if (schema === 'Civilization_GameData3') values.sCivTag = token(key);
    validateFields(fields, values);
    if (definition.json) return jsonBytes({...model.previous, ...values});
    return Wire.pack(writeNode(schema, values, graph, graph?.root));
  }

  function path(definition, key, parent) {
    return definition.path || definition.prefix + (parent ? token(parent) + '/' : '') + token(key) + (definition.ext || '');
  }

  return {indexName, sections, definitions, defaultFields, defaultValue, token, text, binaryText, gameJSON, index, indexBytes, read, write, path};
})();

function globalPresets(panel, section) {
  if (section !== '游戏规则与预设') throw Error('未知的游戏预设页面');
  const presets = globalPresetData;
  const definitions = presets.sections;
  const labels = Object.entries(definitions).map(([key, definition]) => [key, definition.label]);
  const sectionSelect = select(panel, '项目', labels);
  const body = el('div', panel);
  const notice = el('output', panel);
  notice.setAttribute('role', 'status');
  let generation = 0;

  function report(error) {
    notice.textContent = error.message;
  }

  function action(parent, label, fn) {
    const button = btn(parent, label, () => {
      button.disabled = true;
      notice.textContent = '';
      Promise.resolve().then(fn).catch(report).finally(() => { button.disabled = false; });
    });
    return button;
  }

  function immediate(prefix, ext = '') {
    return globalFiles(prefix).flatMap(path => {
      const item = path.slice(prefix.length);
      if (!item || item.includes('/') || !item.endsWith(ext)) return [];
      const key = ext ? item.slice(0, -ext.length) : item;
      try { return [presets.token(key)]; } catch { return []; }
    });
  }

  function source(key) {
    const folders = {
      continentData: ['map/data/continents/packges_data/', ''],
      regionData: ['map/data/regions/packges_data/', ''],
      ribbons: ['game/service_ribbons/', ''],
      civilizations: ['game/civilizations/', ''],
      terrain: ['terrain/', '.png'], lines: ['game/lines/', '.png']
    };
    const folder = folders[key];
    if (!folder) return [];
    const values = immediate(...folder);
    return values.filter(value => !/\.(png|json|txt)$/i.test(value));
  }

  async function render(sectionKey = sectionSelect.value, parentKey = '', selected = '') {
    const ticket = ++generation;
    body.replaceChildren();
    const definition = definitions[sectionKey];
    if (!definition) throw Error('请选择游戏预设项目');
    if (definition.path) {
      await edit(body, definition, '', '');
      return;
    }
    let prefix = definition.prefix;
    let indexPath = definition.index;
    if (definition.hierarchy) {
      const packs = presets.index(await globalRead(indexPath));
      if (ticket !== generation) return;
      const combinations = globalFiles(prefix).map(path => path.slice(prefix.length))
        .filter(path => path.endsWith('/' + presets.indexName)).map(path => path.split('/')[0]);
      const tags = [...new Set([...packs.map(row => row.key), ...combinations])];
      const pack = select(body, '颜色盘', [['', '选择颜色盘'], ...tags.map(key => [key, key])]);
      pack.value = parentKey || tags[0] || '';
      pack.onchange = () => render(sectionKey, pack.value).catch(report);
      parentKey = pack.value;
      const inputTag = input(body, '新增颜色盘标签', '', null);
      action(body, '创建颜色盘', async () => {
        const key = presets.token(inputTag.value.trim());
        const file = prefix + key + '/' + presets.indexName;
        if (await globalRead(file)) throw Error('颜色盘标签已经存在');
        const original = await globalRead(indexPath);
        const rows = presets.index(original);
        if (rows.some(row => row.key === key)) throw Error('颜色盘已在游戏注册表中');
        await globalWriteMany(new Map([[indexPath, presets.indexBytes([...rows, {key, enabled: true}])],
          [file, presets.indexBytes([])]]));
        await render(sectionKey, key);
      });
      if (!parentKey) return;
      prefix += presets.token(parentKey) + '/';
      indexPath = prefix + presets.indexName;
    }

    const indexRaw = indexPath ? await globalRead(indexPath) : null;
    if (ticket !== generation) return;
    const registered = indexPath ? presets.index(indexRaw, definition.jsonIndex) : [];
    const selectedKeys = new Set(registered.map(row => row.key));
    const available = registered.map(row => [row.key, row.key + (row.enabled ? '' : ' · 停用')]);
    for (const key of immediate(prefix, definition.ext).filter(key => !/\.(png|txt|json)$/i.test(key))) {
      if (!selectedKeys.has(key)) available.push([key, key + (indexPath ? ' · 未登记' : '')]);
    }
    const query = input(body, '筛选标签', '', null, 'search');
    const listing = select(body, definition.label, []);
    const refresh = () => {
      listing.replaceChildren(new Option('请选择', ''));
      const match = query.value.trim().toLowerCase();
      for (const [key, label] of available.filter(([key]) => key.toLowerCase().includes(match))) {
        listing.add(new Option(label, key));
      }
      listing.value = [...listing.options].some(row => row.value === selected) ? selected : '';
    };
    query.oninput = refresh;
    refresh();
    const record = el('div', body);
    listing.onchange = () => {
      selected = listing.value;
      record.replaceChildren();
      if (selected) edit(record, definition, selected, parentKey, indexPath).catch(report);
    };
    if (selected) listing.onchange();
    action(body, '新增' + definition.label, () => {
      record.replaceChildren();
      return edit(record, definition, '', parentKey, indexPath);
    });
  }

  async function edit(container, definition, savedKey, parentKey, indexPath) {
    const oldPath = savedKey || definition.path ? presets.path(definition, savedKey, parentKey) : '';
    const sectionKey = sectionSelect.value;
    const [bytes, registry] = await Promise.all([
      oldPath ? globalRead(oldPath) : null, indexPath ? globalRead(indexPath) : null
    ]);
    if (!container.isConnected) return;
    if (oldPath && savedKey && !bytes) el('p', container, '该标签已登记，可以在此补齐资料文件。');
    const model = presets.read(definition, bytes, savedKey);
    const form = el('fieldset', container);
    el('legend', form, savedKey || definition.label);
    const tagField = definition.path ? null : input(form, '资源标签', savedKey, null);
    if (savedKey) tagField.readOnly = true;
    const registryEntry = indexPath ? presets.index(registry, definition.jsonIndex).find(row => row.key === savedKey) : null;
    let active;
    if (definition.jsonIndex) active = toggle(form, '启用随机联盟名称包', registryEntry?.enabled ?? true, () => {});
    let wiki;
    if (definition === definitions.playable) {
      const information = savedKey ? await globalRead('game/civilizations_informations/' + savedKey) : null;
      wiki = input(form, '文明资料条目（可选）', presets.text(information), null);
    }
    const values = el('div', form);
    fields(values, model.fields, model.values);
    action(form, '保存预设', async () => {
      const key = tagField ? presets.token(tagField.value.trim()) : '';
      const path = presets.path(definition, key, parentKey);
      if (!savedKey && tagField && await globalRead(path)) throw Error('该资源标签已经存在');
      const changes = new Map([[path, presets.write(definition, model, key)]]);
      if (indexPath) {
        const existing = await globalRead(indexPath);
        const entries = presets.index(existing, definition.jsonIndex);
        const row = entries.find(row => row.key === key);
        if (row) row.enabled = active?.checked ?? true;
        else entries.push({key, enabled: active?.checked ?? true});
        changes.set(indexPath, presets.indexBytes(entries, definition.jsonIndex, existing));
      }
      if (wiki && wiki.value.trim()) {
        changes.set('game/civilizations_informations/' + key, presets.binaryText(wiki.value.trim().replaceAll(' ', '_')));
      }
      await globalWriteMany(changes);
      notice.textContent = '已保存游戏预设';
      if (sectionSelect.value === sectionKey) await render(sectionKey, parentKey, key);
    });
    const activeDiplomacy = 'game/diplomacy_colors/Age_of_Civilizations_Active';
    if (savedKey && bytes && definition === definitions.diplomacy) {
      const activeKey = presets.text(await globalRead(activeDiplomacy)).trim();
      if (activeKey === savedKey) el('p', form, '当前外交配色');
      else action(form, '设为当前外交配色', async () => {
        await globalWriteMany(new Map([[activeDiplomacy, presets.binaryText(savedKey)]]));
        if (sectionSelect.value === sectionKey) await render(sectionKey, parentKey, savedKey);
      });
    }
    if (savedKey && definition !== definitions.terrain) {
      action(form, definition === definitions.playable ? '移出可游戏文明注册表' : '删除预设', () => {
        const confirm = popupStudio('移除 ' + savedKey);
        action(confirm, '确认移除', async () => {
          const changes = new Map();
          if (definition !== definitions.playable) changes.set(oldPath, null);
          if (indexPath) {
            const existing = await globalRead(indexPath);
            const entries = presets.index(existing, definition.jsonIndex);
            changes.set(indexPath, presets.indexBytes(entries.filter(row => row.key !== savedKey), definition.jsonIndex, existing));
          }
          if (definition === definitions.diplomacy && presets.text(await globalRead(activeDiplomacy)).trim() === savedKey) {
            changes.set(activeDiplomacy, null);
          }
          await globalWriteMany(changes);
          confirm.close();
          if (sectionSelect.value === sectionKey) await render(sectionKey, parentKey);
        });
      });
    }
  }

  function fields(container, specs, values) {
    for (const spec of specs) control(container, spec, () => values[spec.key], next => { values[spec.key] = next; });
  }

  function control(parent, f, getValue, setValue) {
    const current = getValue();
    if (f.type === 'object') {
      const box = group(parent, f.label);
      if (f.color) {
        colorInput(box, current);
        return;
      }
      fields(box, presets.definitions[f.of], current);
      return;
    }
    if (f.type === 'list' || f.type === 'array') {
      const box = group(parent, f.label);
      const rows = el('div', box);
      const rebuild = () => {
        rows.replaceChildren();
        for (const [i, row] of current.entries()) {
          const line = group(rows, f.label + ' ' + (i + 1));
          if (f.of === 'Color_GameData') colorInput(line, row);
          else if (typeof f.of === 'string') fields(line, presets.definitions[f.of], row);
          else control(line, f.of, () => current[i], value => { current[i] = value; });
          if (f.type === 'array') continue;
          btn(line, '上移', () => { [current[i - 1], current[i]] = [current[i], current[i - 1]]; rebuild(); }).disabled = i === 0;
          btn(line, '下移', () => { [current[i], current[i + 1]] = [current[i + 1], current[i]]; rebuild(); }).disabled = i === current.length - 1;
          btn(line, '移除', () => { current.splice(i, 1); rebuild(); });
        }
      };
      if (f.type === 'list') btn(box, '添加' + f.label, () => {
        current.push(typeof f.of === 'string' ? presets.defaultFields(presets.definitions[f.of]) : presets.defaultValue(f.of));
        rebuild();
      });
      rebuild();
      return;
    }
    if (f.type === 'bool') {
      toggle(parent, f.label, current, setValue);
      return;
    }
    const numeric = f.type === 'int' || f.type === 'float';
    const entry = input(parent, f.label, current, null, numeric ? 'number' : 'text');
    entry.readOnly = Boolean(f.readOnly);
    if (f.min != null) entry.min = f.min;
    if (f.max != null) entry.max = f.max;
    if (f.type === 'float') entry.step = 'any';
    entry.oninput = () => setValue(numeric ? (entry.value === '' ? NaN : Number(entry.value)) : entry.value);
    if (f.source) {
      const keys = source(f.source);
      if (keys.length) {
        const pickerField = picker(parent, '从资料选择' + f.label, keys.map(key => [key, key]));
        pickerField.onchange = () => { if (pickerField.value) setValue(entry.value = pickerField.value); };
      }
    }
  }

  function colorInput(parent, color) {
    const channels = ['fR', 'fG', 'fB'];
    const hex = channels.map(key => Math.round(color[key] * 255).toString(16).padStart(2, '0')).join('');
    const field = input(parent, 'RGB 颜色', '#' + hex, null, 'color');
    field.oninput = () => {
      channels.forEach((key, i) => { color[key] = parseInt(field.value.slice(1 + i * 2, 3 + i * 2), 16) / 255; });
    };
  }

  sectionSelect.onchange = () => render().catch(report);
  render().catch(report);
}
