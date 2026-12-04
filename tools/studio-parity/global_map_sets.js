const globalMapSetData = (() => {
  // 正式游戏的 City、WastelandMap_GameData、FormableCivs_GameData 对象流类型。
  const template = [
    'rO0ABXNyABNqYXZhLnV0aWwuQXJyYXlMaXN0eIHSHZnHYZ0DAAFJAARzaXpleHAAAAAEdwQAAAAEc3IAKmFnZS5vZi5jaXZpbGl6',
    'YXRpb25zMi5qYWtvd3NraS5sdWthc3ouQ2l0eQAAAAAAAAAAAgAFSQAKaUNpdHlMZXZlbEkABWlQb3NYSQAFaVBvc1lJAAZpV2lk',
    'dGhMAAlzQ2l0eU5hbWV0ABJMamF2YS9sYW5nL1N0cmluZzt4cAAAAAAAAAAAAAAAAAAAAABwc3IAO2FnZS5vZi5jaXZpbGl6YXRp',
    'b25zMi5qYWtvd3NraS5sdWthc3ouV2FzdGVsYW5kTWFwX0dhbWVEYXRhAAAAAAAAAAACAAJMABZsV2FzdGVsYW5kUHJvdmluY2Vz',
    'SURzdAAQTGphdmEvdXRpbC9MaXN0O0wABXNOYW1lcQB+AAN4cHNxAH4AAAAAAAB3BAAAAAB4dAAAc3IAO2FnZS5vZi5jaXZpbGl6',
    'YXRpb25zMi5qYWtvd3NraS5sdWthc3ouRm9ybWFibGVDaXZzX0dhbWVEYXRhAAAAAAAAAAACAARJABJpQ2FwaXRhbFByb3ZpbmNl',
    'SURMAApsUHJvdmluY2VzcQB+AAZMAApzQ2xhaW1hbnRzcQB+AAZMAA9zRm9ybWFibGVDaXZUYWdxAH4AA3hw/////3NxAH4AAAAA',
    'AAB3BAAAAAB4c3EAfgAAAAAAAHcEAAAAAHhwc3IAEWphdmEubGFuZy5JbnRlZ2VyEuKgpPeBhzgCAAFJAAV2YWx1ZXhyABBqYXZh',
    'LmxhbmcuTnVtYmVyhqyVHQuU4IsCAAB4cAAAAAB4',
  ].join('');
  const indexFile = 'Age_of_Civilizations';
  const decoder = new TextDecoder('utf-8', {fatal: true});
  const encoder = new TextEncoder();
  const readText = bytes => bytes ? decoder.decode(bytes) : '';
  const bytes = text => encoder.encode(text);
  const intMax = 2147483647;
  const types = {
    city: {className: 'City', folder: 'data/cities/'},
    wasteland: {className: 'WastelandMap_GameData', folder: 'data/wasteland_maps/'},
    formable: {className: 'FormableCivs_GameData', folder: 'formable_civs/'},
  };
  const provinceKey = /^(?:0|[1-9][0-9]*)$/;
  let schema;

  function schemaGraph() {
    return schema ||= Wire.parse(Uint8Array.from(atob(template), char => char.charCodeAt(0)));
  }

  function object(name) {
    const d = schemaGraph().descs.get(name.includes('.') ? name : P + name);
    if (!d) fail('缺少原生类型 · ' + name);
    return Wire.instantiate(d);
  }

  function nativeList(values) {
    const node = object('java.util.ArrayList'), part = node.parts.at(-1);
    const size = number('I', values.length);
    part.vals.size = size;
    part.ann = [{t: 119, b: size}, ...values];
    return node;
  }

  function box(value) {
    const node = object('java.lang.Integer');
    int(node, 'value', value);
    return node;
  }

  function readObject(raw, name) {
    if (!raw) return null;
    const node = Wire.parse(raw).root;
    if (node?.d.name !== P + name) fail('游戏文件与预期类型不符 · ' + name);
    return node;
  }

  function label(value, message = '请填写名称') {
    const text = String(value ?? '').trim();
    if (!text || /[\u0000-\u001f]/.test(text)) fail(message);
    return text;
  }

  function key(value) {
    const text = label(value, '请填写有效的文件标识');
    if (!/^[\p{L}\p{N}_-]{1,100}$/u.test(text) || text === indexFile) fail('文件标识只能包含字母、数字、下划线和连字符');
    return text;
  }

  function integer(value, min, max, message) {
    const numeric = Number(value);
    if (!String(value).trim() || !Number.isInteger(numeric) || numeric < min || numeric > max) fail(message);
    return numeric;
  }

  function point(value) {
    return integer(value, -2147483648, intMax, '请输入有效整数坐标');
  }

  function words(value) {
    return String(value).trim().split(/[，,、;；\s]+/).filter(Boolean);
  }

  function provinceIDs(value, available, empty = false) {
    const raw = words(value), values = raw.map(entry => integer(entry, 0, intMax, '请输入有效省份编号'));
    if (!values.length && !empty) fail('至少选择一个省份');
    if (values.some(id => available && !available.has(id))) fail('省份编号超出所选地图');
    return [...new Set(values)];
  }

  function getIndex(raw) {
    const text = readText(raw);
    if (!text.trim()) return [];
    const entries = text.split(';').filter(part => part.length);
    for (const entry of entries) {
      if (entry !== entry.trim() || /[\\/\u0000-\u001f]/.test(entry) || entry === '.' || entry === '..')
        fail('原版索引包含无效文件名');
    }
    if (entries.length !== new Set(entries).size) fail('原版索引包含重复记录');
    return entries;
  }

  function indexedChanges(base, entries, oldKey, newKey, record) {
    if (oldKey && !entries.includes(oldKey)) fail('记录已变更，请重新打开');
    if (newKey && oldKey !== newKey && entries.includes(newKey)) fail('已有相同的文件标识');
    const changes = new Map();
    let next = entries;
    if (newKey && oldKey !== newKey) next = oldKey ?
      next.map(entry => entry === oldKey ? newKey : entry) : [...next, newKey];
    if (oldKey && oldKey !== newKey) {
      next = next.filter(entry => entry !== oldKey);
      changes.set(base + oldKey, null);
    }
    if (newKey) changes.set(base + newKey, record);
    if (next !== entries) changes.set(base + indexFile, bytes(next.length ? next.join(';') + ';' : ''));
    return changes;
  }

  function editedRecord(kind, raw, fields) {
    const name = types[kind].className;
    const node = readObject(raw, name) || object(name);
    if (kind === 'city') {
      txt(node, 'sCityName', label(fields.name));
      int(node, 'iPosX', point(fields.x));
      int(node, 'iPosY', point(fields.y));
      int(node, 'iCityLevel', integer(fields.level, 0, 4, '请选择城市级别'));
    } else if (kind === 'wasteland') {
      txt(node, 'sName', label(fields.name));
      set(node, 'lWastelandProvincesIDs', nativeList(fields.provinces.map(box)));
    } else {
      const tag = key(fields.tag), claimants = [...new Set(words(fields.claimants).map(key))];
      if (claimants.includes(tag)) fail('成立国家与宣称国家必须不同');
      const capital = integer(fields.capital, -1, intMax, '请输入首都省份编号，或填 -1');
      if (capital >= 0 && !fields.provinces.includes(capital)) fail('首都须在成立所需的省份中');
      txt(node, 'sFormableCivTag', tag);
      int(node, 'iCapitalProvinceID', capital);
      set(node, 'sClaimants', nativeList(claimants.map(str)));
      set(node, 'lProvinces', nativeList(fields.provinces.map(box)));
    }
    return Wire.pack(node);
  }

  function rects(raw) {
    const source = readText(raw).trim();
    if (!source) return [];
    const values = source.replace(/;$/, '').split(';').map(point);
    if (values.length % 4) fail('海区方框文件的坐标数不完整');
    return Array.from({length: values.length / 4}, (_, i) => values.slice(i * 4, i * 4 + 4));
  }

  function encodeRects(rows) {
    const coordinates = rows.map(row => row.map(point));
    return coordinates.length ? bytes(coordinates.flat().join(';') + ';') : null;
  }

  function groups(raw, available) {
    const content = readText(raw).trim();
    if (!content) return [];
    return content.split(/\r?\n/).map(line => provinceIDs(line, available));
  }

  function upsertGroup(rows, index, members) {
    if (!members.length) fail('优化区必须包含省份');
    const assigned = new Set(members);
    const next = rows.map((group, position) => position === index ? members :
      group.filter(province => !assigned.has(province)));
    if (index === rows.length) next.push(members);
    return next.filter(row => row.length);
  }

  function encodeGroups(rows) {
    return rows.length ? bytes(rows.map(row => row.join(';') + ';').join('\n')) : null;
  }

  function cityCatalogue(raw) {
    if (!raw) return {name: 'Cities', cities: []};
    const text = readText(raw).replace(/^\uFEFF/, '');
    let parsed;
    try { parsed = JSON.parse(text); }
    catch (_) {
      let at = 0;
      function space() {
        while (at < text.length) {
          if (/\s/.test(text[at])) { at++; continue; }
          if (text.startsWith('//', at)) {
            const end = text.indexOf('\n', at + 2);
            at = end < 0 ? text.length : end + 1;
            continue;
          }
          if (text.startsWith('/*', at)) {
            const end = text.indexOf('*/', at + 2);
            if (end < 0) fail('城镇文件的注释未结束');
            at = end + 2;
            continue;
          }
          break;
        }
      }
      function word(stop) {
        space();
        const start = at;
        if (text[at] === '"') {
          at++;
          while (at < text.length) {
            const ch = text[at++];
            if (ch === '\\') at++;
            else if (ch === '"') return JSON.parse(text.slice(start, at));
          }
          fail('城镇文件字符串未结束');
        }
        while (at < text.length && !stop.test(text[at])) at++;
        return text.slice(start, at).trim();
      }
      function element(depth) {
        if (depth > 60) fail('城镇文件嵌套过深');
        space();
        const opening = text[at];
        if (opening !== '{' && opening !== '[') {
          const quoted = opening === '"', token = word(/[,\]}\r\n]/);
          if (!token && !quoted) fail('缺少城镇数据');
          if (quoted) return token;
          try { return JSON.parse(token); } catch (_) { return token; }
        }
        at++;
        const dictionary = opening === '{', closing = dictionary ? '}' : ']';
        const result = dictionary ? Object.create(null) : [];
        space();
        while (at < text.length && text[at] !== closing) {
          if (dictionary) {
            const name = word(/[:}\r\n]/);
            if (!name || text[at++] !== ':' || Object.hasOwn(result, name)) fail('城镇文件中的键无效或重复');
            result[name] = element(depth + 1);
          } else result.push(element(depth + 1));
          space();
          if (text[at] === ',') { at++; space(); }
        }
        if (text[at++] !== closing) fail('城镇文件缺少结束标记');
        return result;
      }
      parsed = element(0);
      space();
      if (at !== text.length) fail('城镇文件含无效尾部');
    }
    if (!parsed || !Array.isArray(parsed.cities) || parsed.cities.some(city => !city ||
        typeof city.Name !== 'string' || !Number.isInteger(city.x) || !Number.isInteger(city.y))) fail('城镇文件中的城市记录无效');
    return parsed;
  }

  function cityPath(base, level) {
    return base + 'cities/cities' + (level ? '_' + level : '') + '.json';
  }

  return {types, indexFile, bytes, readText, point, provinceIDs, label, key, readObject, getIndex, indexedChanges,
    editedRecord, rects, encodeRects, groups, upsertGroup, encodeGroups, cityCatalogue, cityPath, provinceKey};
})();

function globalMapSets(panel, section) {
  const d = globalMapSetData;
  const mapNames = [...new Set(globalFiles('map/').map(path => path.split('/')[1])
    .filter(name => name && name !== 'data' && !name.includes('.')))];
  if (!mapNames.length) {
    el('p', panel, '当前资源中没有地图目录。');
    return;
  }
  const chooseMap = select(panel, '地图', mapNames.map(name => [name, name]));
  const chooseSource = select(panel, '地图省份分包', []);
  const maps = typeof globalMapSources === 'function' ? globalMapSources() : [];
  const navigation = el('div', panel);
  navigation.className = 'row';
  const body = el('div', panel);
  const notice = el('output', panel);
  notice.setAttribute('role', 'status');
  const choices = section === '城市与港口' ?
    [['towns', '地图城镇'], ['city', '自定义城市'], ['names', '省份名称'], ['ports', '港口等级']] :
    [['formable', '可成立国家与宣称'], ['wasteland', '荒地模板'], ['optimized', '优化区域'],
      ['boxes', '海区军队方框'], ['trade', '贸易区']];
  let tab = choices[0][0], generation = 0, pending = false, opened;
  const buttons = [];

  function selectSource() {
    const rows = maps.filter(source => source.root + '/' === base());
    chooseSource.replaceChildren(...rows.map(source => new Option(source.tag, source.path || '')));
    const active = rows.find(source => source.tag === chooseMap.value) || rows[0];
    chooseSource.value = active?.path || '';
    chooseSource.parentElement.hidden = rows.length < 2;
    opened = null;
  }

  function activeSource(root) {
    return maps.find(source => source.root + '/' === root && source.path === (chooseSource.value || null));
  }

  async function openMap(root) {
    const source = activeSource(root);
    if (!source) return null;
    if (!opened || opened.source !== source) opened = {source, map: globalMapOpen(source)};
    return opened.map;
  }

  function base() {
    return 'map/' + chooseMap.value + '/';
  }

  function act(fn) {
    return async () => {
      if (pending) return;
      pending = true;
      chooseMap.disabled = chooseSource.disabled = true;
      notice.textContent = '';
      try { await fn(); }
      catch (error) { notice.textContent = error.message; }
      finally {
        pending = false;
        chooseMap.disabled = chooseSource.disabled = false;
      }
    };
  }

  async function write(changes) {
    return globalWriteMany(changes);
  }

  async function bytesAt(path, expected) {
    const current = await globalRead(path);
    if (current === null || expected === null) {
      if (current === expected) return;
    } else if (current.length === expected.length && current.every((value, index) => value === expected[index])) return;
    fail('记录已在另一个编辑操作中更改，请重新打开本页');
  }

  function textField(parent, label, value = '', type = 'text') {
    return input(parent, label, value, null, type);
  }

  function numeric(parent, label, value = '') {
    const out = textField(parent, label, value, 'number');
    out.step = 1;
    return out;
  }

  function subarea(parent) {
    const area = el('div', parent);
    area.className = 'studio-subarea';
    return area;
  }

  function provinceFiles(root) {
    const candidates = globalFiles(root + 'data/provinces/').filter(path => d.provinceKey.test(path.split('/').at(-1)));
    return new Map(candidates.map(path => [Number(path.split('/').at(-1)), path]));
  }

  async function namesOf(root) {
    const data = await globalRead(root + 'province_names/names');
    const text = d.readText(data);
    if (!text) return [];
    const names = text.split(/\r?\n/);
    if (names.at(-1) === '') names.pop();
    return names;
  }

  async function availableProvinces(root) {
    const source = activeSource(root);
    if (source?.path) {
      const raw = await globalRead(source.path);
      if (raw?.[0] === 0xac && raw[1] === 0xed) {
        const pack = globalMapRecord(raw, 'Provinces_PackageData').root;
        return new Set(of(pack, 'lProvincesData').flatMap((row, id) => row ? [id] : []));
      }
      if (raw) return new Set(globalMapReadPack(raw).parts.keys());
    }
    const files = provinceFiles(root);
    const names = await namesOf(root);
    if (names.length > files.size) return new Set(names.keys());
    return files.size ? new Set(files.keys()) : null;
  }

  async function checkLand(root, ids) {
    const map = await openMap(root);
    if (!map) return;
    for (const id of ids) {
      if (map.attributes(id)?.sea) fail('此项不能包含海域省份 · #' + id);
    }
  }

  function recordsSelector(parent, title, records, onSelect) {
    const filter = textField(parent, '查找' + title, '', 'search');
    const choose = select(parent, title, []);
    function update(wanted) {
      const query = filter.value.trim().toLocaleLowerCase();
      const options = records.filter(([, name]) => !query || name.toLocaleLowerCase().includes(query));
      choose.replaceChildren(new Option('请选择', ''), ...options.map(([id, name]) => new Option(name, id)));
      choose.value = wanted ?? '';
    }
    filter.oninput = () => update(choose.value);
    choose.onchange = act(() => onSelect(choose.value));
    update('');
    return {choose, update};
  }

  function fieldsForPoint(parent, record) {
    return [numeric(parent, '地图 X', record?.x), numeric(parent, '地图 Y', record?.y)];
  }

  async function renderTowns(panel, root) {
    const level = select(panel, '城镇级别目录', [0,1,2,3,4].map(id => [id, '级别 ' + id]));
    const zone = subarea(panel);
    async function open(wanted = '') {
      zone.replaceChildren();
      const oldLevel = Number(level.value);
      const path = d.cityPath(root, oldLevel), raw = await globalRead(path);
      const catalogue = d.cityCatalogue(raw);
      const form = document.createElement('fieldset');
      const records = catalogue.cities.map((city, i) => [String(i), city.Name + ' · (' + city.x + ', ' + city.y + ')']);
      const picker = recordsSelector(zone, '城镇', records, id => edit(id));
      btn(zone, '新建城镇', () => { picker.update(''); edit(''); });
      zone.append(form);
      function edit(index) {
        form.replaceChildren();
        const existing = index !== '';
        const row = existing ? catalogue.cities[Number(index)] : null;
        el('legend', form, existing ? '编辑地图城镇' : '新建地图城镇');
        const name = textField(form, '城镇名称', row?.Name);
        const [x, y] = fieldsForPoint(form, row);
        const target = select(form, '保存至级别', [0,1,2,3,4].map(id => [id, '级别 ' + id]));
        target.value = oldLevel;
        btn(form, '保存城镇', act(async () => {
          await bytesAt(path, raw);
          const city = {...row, Name: d.label(name.value), x: d.point(x.value), y: d.point(y.value)};
          const to = Number(target.value), changes = new Map();
          let destination = index;
          if (to === oldLevel) {
            if (existing) catalogue.cities[Number(index)] = city;
            else { destination = String(catalogue.cities.length); catalogue.cities.push(city); }
            changes.set(path, d.bytes(JSON.stringify(catalogue, null, 2) + '\n'));
          } else {
            if (existing) {
              catalogue.cities.splice(Number(index), 1);
              changes.set(path, d.bytes(JSON.stringify(catalogue, null, 2) + '\n'));
            }
            const toPath = d.cityPath(root, to);
            const destinationList = d.cityCatalogue(await globalRead(toPath));
            destination = String(destinationList.cities.length);
            destinationList.cities.push(city);
            changes.set(toPath, d.bytes(JSON.stringify(destinationList, null, 2) + '\n'));
          }
          await write(changes);
          level.value = to;
          await open(destination);
          notice.textContent = '已保存城镇';
        }));
        if (existing) btn(form, '移除此城镇', act(async () => {
          await bytesAt(path, raw);
          catalogue.cities.splice(Number(index), 1);
          await write(new Map([[path, d.bytes(JSON.stringify(catalogue, null, 2) + '\n')]]));
          await open();
          notice.textContent = '已移除城镇';
        }));
      }
      picker.update(wanted);
      edit(wanted);
    }
    level.onchange = act(() => open());
    await open();
  }

  async function renderIndexed(panel, root, kind, selected = '') {
    const config = d.types[kind], path = root + config.folder;
    const rawIndex = await globalRead(path + d.indexFile);
    const entries = d.getIndex(rawIndex);
    const available = kind === 'city' ? null : await availableProvinces(root);
    const name = {city: '自定义城市', wasteland: '荒地模板', formable: '可成立国家'}[kind];
    const pickBody = el('div', panel);
    const form = el('fieldset', panel);
    const options = entries.map(id => [id, id]);
    const picker = recordsSelector(pickBody, name, options, show);
    const refresh = async (target, message) => {
      if (!panel.isConnected) return;
      panel.replaceChildren();
      await renderIndexed(panel, root, kind, target);
      notice.textContent = message;
    };
    btn(pickBody, '新建' + name, act(async () => { picker.update(''); await show(''); }));
    async function show(id) {
      form.replaceChildren();
      const rowBytes = id ? await globalRead(path + id) : null;
      const node = d.readObject(rowBytes, config.className);
      if (id && !node) fail('原版索引中的记录没有对应文件 · ' + id);
      el('legend', form, id ? '编辑' + name : '新建' + name);
      const native = (field, fallback = '') => node ? val(node, field) : fallback;
      const storedIDs = field => node && get(node, field) ? of(node, field).map(item => val(item, 'value')) : [];
      const recordKey = textField(form, kind === 'formable' ? '成立国家标签' : '文件标识',
        kind === 'formable' ? native('sFormableCivTag') : id);
      let readFields;
      if (kind === 'city') {
        const displayName = textField(form, '城市名称', native('sCityName'));
        const [x, y] = fieldsForPoint(form, {x: native('iPosX'), y: native('iPosY')});
        const level = select(form, '城市级别', [0,1,2,3,4].map(id => [id, '级别 ' + id]));
        level.value = native('iCityLevel', 0);
        readFields = () => ({name: displayName.value, x: x.value, y: y.value, level: level.value});
      } else if (kind === 'wasteland') {
        const displayName = textField(form, '荒地模板名称', native('sName'));
        const provinceList = textField(form, '荒地省份编号', storedIDs('lWastelandProvincesIDs').join('、'), 'area');
        readFields = () => ({name: displayName.value, provinces: d.provinceIDs(provinceList.value, available)});
      } else {
        const capital = numeric(form, '首都省份编号（-1 为自动）', native('iCapitalProvinceID', -1));
        const priorClaimants = node && get(node, 'sClaimants') ? of(node, 'sClaimants').map(value => value.s).join('、') : '';
        const claimants = textField(form, '宣称国家标签', priorClaimants, 'area');
        const provinceList = textField(form, '成立所需省份编号', storedIDs('lProvinces').join('、'), 'area');
        readFields = () => ({tag: recordKey.value, claimants: claimants.value, capital: capital.value,
          provinces: d.provinceIDs(provinceList.value, available)});
      }
      btn(form, '保存' + name, act(async () => {
        const next = d.key(recordKey.value);
        const values = readFields();
        if (values.provinces) await checkLand(root, values.provinces);
        await bytesAt(path + d.indexFile, rawIndex);
        if (id) await bytesAt(path + id, rowBytes);
        if (next !== id && (await globalRead(path + next))) fail('此文件标识已被现有记录占用');
        const record = d.editedRecord(kind, rowBytes, values);
        await write(d.indexedChanges(path, entries, id, next, record));
        await refresh(next, '已保存' + name);
      }));
      if (id) btn(form, '移除' + name, act(async () => {
        await bytesAt(path + d.indexFile, rawIndex);
        await bytesAt(path + id, rowBytes);
        await write(d.indexedChanges(path, entries, id, '', null));
        await refresh('', '已移除' + name);
      }));
    }
    picker.update(selected);
    await show(selected);
  }

  async function renderNames(panel, root) {
    const path = root + 'province_names/names', raw = await globalRead(path);
    const names = await namesOf(root);
    const provinces = await availableProvinces(root);
    if (!provinces) {
      el('p', panel, '请载入包含地图省份或名称表的资源包。');
      return;
    }
    const details = document.createElement('fieldset');
    const rows = [...provinces].map(id => [String(id), (names[id] || '未命名') + ' · #' + id]);
    const picker = recordsSelector(panel, '省份名称', rows, show);
    panel.append(details);
    function show(id) {
      details.replaceChildren();
      if (!id) return;
      el('legend', details, '省份 #' + id);
      const field = textField(details, '省份名称', names[Number(id)]);
      btn(details, '保存省份名称', act(async () => {
        await bytesAt(path, raw);
        const next = [...names];
        const index = Number(id);
        while (next.length <= index) next.push('');
        next[index] = field.value.trim() ? d.label(field.value) : '';
        await write(new Map([[path, d.bytes(next.join('\n') + '\n')]]));
        panel.replaceChildren();
        await renderNames(panel, root);
        notice.textContent = '已更新省份名称';
      }));
    }
    picker.update('');
  }

  async function renderPorts(panel, root) {
    const map = await openMap(root);
    if (!map) {
      el('p', panel, '请载入地图省份记录或游戏使用的地图省份分包。');
      return;
    }
    const names = await namesOf(root);
    const editor = document.createElement('fieldset');
    const ports = map.ids.filter(id => !map.attributes(id).sea && map.attributes(id).port >= 0);
    recordsSelector(panel, '沿海省份', ports.map(id => [String(id), (names[id] || '省份') + ' · #' + id]), async chosen => {
      editor.replaceChildren();
      if (chosen === '') return;
      const id = Number(chosen), record = map.row(id);
      el('legend', editor, (names[id] || '沿海省份') + ' · #' + id);
      const level = numeric(editor, '港口等级', val(record, 'iLevelOfPort'));
      btn(editor, '保存港口等级', act(async () => {
        const value = Number(level.value);
        if (!level.value.trim() || !Number.isInteger(value) || value < -1 || value > 2147483647)
          fail('请输入港口等级整数，-1 为不可建设');
        int(record, 'iLevelOfPort', value);
        await map.commit(new Map([[id, record]]));
        notice.textContent = '已保存港口等级';
      }));
    });
    panel.append(editor);
  }

  async function renderGroups(panel, root, current = '') {
    const path = root + 'data/regions', raw = await globalRead(path), available = await availableProvinces(root);
    const groups = d.groups(raw, available);
    const form = document.createElement('fieldset');
    const selectGroup = select(panel, '优化区', [['', '新建优化区'], ...groups.map((members, id) =>
      [String(id), '优化区 #' + id + ' · ' + members.length + ' 个省份'])]);
    selectGroup.value = current;
    selectGroup.onchange = () => show();
    panel.append(form);
    function show() {
      form.replaceChildren();
      const index = selectGroup.value === '' ? groups.length : Number(selectGroup.value);
      const members = groups[index];
      el('legend', form, members ? '编辑优化区 #' + index : '新建优化区');
      const provinces = textField(form, '区内省份编号', members?.join('、'), 'area');
      btn(form, '保存优化区', act(async () => {
        await bytesAt(path, raw);
        const values = d.provinceIDs(provinces.value, available);
        const updated = d.upsertGroup(groups, index, values);
        await write(new Map([[path, d.encodeGroups(updated)]]));
        panel.replaceChildren();
        await renderGroups(panel, root, String(updated.indexOf(values)));
        notice.textContent = '已保存优化区';
      }));
      if (members) btn(form, '移除此优化区', act(async () => {
        await bytesAt(path, raw);
        await write(new Map([[path, d.encodeGroups(groups.filter((_, id) => index !== id))]]));
        panel.replaceChildren();
        await renderGroups(panel, root);
        notice.textContent = '已移除优化区';
      }));
    }
    show();
  }

  async function renderBoxes(panel, root) {
    const folder = root + 'army_boxes/';
    const available = await availableProvinces(root);
    const existing = globalFiles(folder).map(path => path.slice(folder.length)).filter(id => d.provinceKey.test(id));
    const provincePicker = select(panel, '已有海区', [['', '选择或输入编号'], ...existing.map(id => [id, '#' + id])]);
    const province = numeric(panel, '海域省份编号');
    const content = el('div', panel);
    provincePicker.onchange = act(async () => {
      province.value = provincePicker.value;
      if (province.value) await open();
    });
    btn(panel, '读取海区方框', act(open));
    async function open() {
      const [id] = d.provinceIDs(province.value, available);
      if (String(id) !== province.value.trim()) fail('请输入一个海域省份编号');
      const map = await openMap(root);
      if (map && !map.attributes(id)?.sea) fail('军队海区方框需设置在海域省份');
      const path = folder + id, raw = await globalRead(path), rows = d.rects(raw);
      content.replaceChildren();
      const list = el('div', content);
      function draw() {
        list.replaceChildren();
        rows.forEach((row, index) => {
          const fields = el('fieldset', list);
          el('legend', fields, '方框 ' + (index + 1));
          ['起点 X', '起点 Y', '终点 X', '终点 Y'].forEach((label, field) => {
            const value = numeric(fields, label, row[field]);
            value.onchange = () => { row[field] = value.value; };
          });
          btn(fields, '移除此方框', () => { rows.splice(index, 1); draw(); });
        });
      }
      btn(content, '添加方框', () => { rows.push(['', '', '', '']); draw(); });
      btn(content, '保存海区方框', act(async () => {
        await bytesAt(path, raw);
        await write(new Map([[path, d.encodeRects(rows)]]));
        if (rows.length && !existing.includes(String(id))) {
          existing.push(String(id));
          provincePicker.add(new Option('#' + id, String(id)));
        } else if (!rows.length) {
          const index = existing.indexOf(String(id));
          if (index >= 0) existing.splice(index, 1);
          [...provincePicker.options].find(option => option.value === String(id))?.remove();
        }
        provincePicker.value = rows.length ? String(id) : '';
        await open();
        notice.textContent = '已保存海区方框';
      }));
      draw();
    }
  }

  async function render() {
    const turn = ++generation, root = base(), active = tab;
    const view = document.createElement('div');
    body.replaceChildren();
    for (let i = 0; i < choices.length; i++) buttons[i].setAttribute('aria-pressed', String(choices[i][0] === tab));
    if (active === 'towns') await renderTowns(view, root);
    else if (active === 'names') await renderNames(view, root);
    else if (active === 'ports') await renderPorts(view, root);
    else if (active === 'optimized') await renderGroups(view, root);
    else if (active === 'boxes') await renderBoxes(view, root);
    else if (active === 'trade') el('p', view, '此版本的原版贸易区菜单没有可保存的编辑操作。');
    else await renderIndexed(view, root, active);
    if (turn === generation) body.replaceChildren(view);
  }

  selectSource();
  chooseSource.onchange = act(async () => { opened = null; await render(); });
  chooseMap.onchange = act(async () => { selectSource(); await render(); });
  for (const [id, label] of choices) {
    buttons.push(btn(navigation, label, act(async () => {
      tab = id;
      await render();
    })));
  }
  return act(render)();
}
