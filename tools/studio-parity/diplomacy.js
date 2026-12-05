const studioDiplomacyData = (() => {
  const diplomacy = P + 'Scenario_GameData_Diplomacy2';
  const empire = P + 'HolyRomanEmpire_GameData';
  const relation = P + 'Scenario_GameData_Diplomacy_Data';
  const subject = P + 'Scenario_GameData_Diplomacy_VassalsData';
  const alliance = P + 'Scenario_GameData_Diplomacy_AlliancesData';
  const color = P + 'Color_GameData';
  const integer = 'java.lang.Integer';
  const arrayList = 'java.util.ArrayList';
  const entries = {
    lRelations: ['关系', '观察国', '对象国', -100, 100, 0, false],
    lPacts: ['互不侵犯条约', '国家一', '国家二', 1, 40, 40, true],
    lDefensivePacts: ['防御条约', '国家一', '国家二', 1, 40, 40, true],
    lTruces: ['休战', '国家一', '国家二', 1, 40, 40, true],
    lGuarantee: ['保障独立', '保障国', '受保障国', 1, 100, 100, false],
    lMilitaryAccess: ['军事通行', '通行国', '开放领土国', 1, 40, 40, false],
    lVassals: ['附庸', '附庸国', '宗主国'],
    lAlliances: ['联盟']
  };

  function descriptor(name, fields, uid = 0n, flags = 2, sup = null) {
    const bytes = new Uint8Array(8);
    new DataView(bytes.buffer).setBigInt64(0, uid);
    return {
      t: 114, name, uid: bytes, flags, ann: [], sup,
      fields: fields.map(([k, name, signature]) => ({k, name, sig: signature ? str(signature) : null}))
    };
  }

  const schemas = new Map([
    [arrayList, descriptor(arrayList, [['I', 'size']], 8683452581122892189n, 3)],
    [integer, descriptor(integer, [['I', 'value']], 1360826667806852920n, 2,
      descriptor('java.lang.Number', [], -8742448824652078965n))],
    [relation, descriptor(relation, [['I', 'iCivA'], ['I', 'iCivB'], ['I', 'iValue']])],
    [subject, descriptor(subject, [['I', 'iCivID'], ['I', 'iCivLordID']])],
    [color, descriptor(color, [['F', 'fB'], ['F', 'fG'], ['F', 'fR']])],
    [alliance, descriptor(alliance, [
      ['L', 'lCivs', 'Ljava/util/List;'],
      ['L', 'oColor', 'L' + color.replaceAll('.', '/') + ';'],
      ['L', 'sName', 'Ljava/lang/String;']
    ])]
  ]);

  function newObject(g, name) {
    const d = g.descs.get(name) || schemas.get(name);
    if (!d) throw Error('缺少游戏类描述 · ' + name);
    const node = Wire.instantiate(d);
    if (name === arrayList) node.parts.find(p => p.d.name === arrayList).ann = [{t: 119, b: number('I', 0)}];
    return node;
  }

  function array(g, node, key) {
    let value = get(node, key);
    if (value == null) {
      value = newObject(g, arrayList);
      set(node, key, value);
    }
    return value;
  }

  function integers(g, node, key, values) {
    items(array(g, node, key), values.map(value => {
      const item = newObject(g, integer);
      int(item, 'value', value);
      return item;
    }));
  }

  const intList = (node, key) => {
    const value = get(node, key);
    return value == null ? [] : list(value).map(item => val(item, 'value'));
  };
  const rows = (node, key) => {
    const value = get(node, key);
    return value == null ? [] : list(value);
  };
  const setRows = (g, key, values) => items(array(g, g.root, key), values);
  const keyOf = (field, a, b) => entries[field][6] ? [Math.min(a, b), Math.max(a, b)].join('/')
    : field === 'lVassals' ? String(a) : a + '/' + b;

  function checkRoot(g, expected) {
    if (g?.root?.d?.name !== expected) throw Error('剧本文件类型不符 · ' + expected.split('.').at(-1));
    return g;
  }

  function civ(id, count) {
    if (!Number.isInteger(id) || id < 1 || id > count) throw Error('请选择剧本中存在的国家');
  }

  function range(value, min, max, label) {
    if (!Number.isInteger(value) || value < min || value > max) throw Error(label + '应为 ' + min + '–' + max + ' 内的整数');
    return value;
  }

  function unique(values, label) {
    if (new Set(values).size !== values.length) throw Error(label + '有重复项');
  }

  function endpoints(field, row) {
    return field === 'lVassals' ? [val(row, 'iCivID'), val(row, 'iCivLordID')]
      : [val(row, 'iCivA'), val(row, 'iCivB')];
  }

  function pair(g, field, index, a, b, value, mirror, count) {
    checkRoot(g, diplomacy);
    if (!Object.hasOwn(entries, field) || field === 'lAlliances') throw Error('无效的外交表');
    civ(a, count);
    civ(b, count);
    if (a === b) throw Error('请选择两个不同的国家');
    const subjects = field === 'lVassals';
    if (!subjects) range(value, entries[field][3], entries[field][4], field === 'lRelations' ? '关系' : '回合');
    const records = rows(g.root, field);
    if (index >= records.length || index < -1) throw Error('这条记录已被更改，请重新打开');
    const original = records[index];
    const remaining = records.filter((_, i) => i !== index);
    const selected = keyOf(field, a, b);
    if (remaining.some(row => keyOf(field, ...endpoints(field, row)) === selected)) {
      throw Error(subjects ? '该附庸国已有宗主国' : '这两个国家已有对应记录，请编辑现有记录');
    }
    if (subjects) {
      const lords = new Map(remaining.map(row => endpoints(field, row)));
      const visited = new Set([a]);
      for (let lord = b; lord !== undefined; lord = lords.get(lord)) {
        if (visited.has(lord)) throw Error('附庸关系会形成循环');
        visited.add(lord);
      }
    }

    const update = (row, from, to) => {
      if (subjects) {
        int(row, 'iCivID', from);
        int(row, 'iCivLordID', to);
      } else {
        int(row, 'iCivA', from);
        int(row, 'iCivB', to);
        int(row, 'iValue', value);
      }
      return row;
    };
    const bidirectional = field === 'lRelations' && (mirror || value === -100 || original && val(original, 'iValue') === -100);
    if (field === 'lRelations' && original && val(original, 'iValue') === -100) {
      const [from, to] = endpoints(field, original);
      const reverse = remaining.findIndex(row => {
        const [x, y] = endpoints(field, row);
        return x === to && y === from && val(row, 'iValue') === -100;
      });
      if (reverse >= 0) remaining.splice(reverse, 1);
    }
    if (bidirectional) {
      const reverse = remaining.findIndex(row => keyOf(field, ...endpoints(field, row)) === keyOf(field, b, a));
      if (reverse >= 0 && value === 0) remaining.splice(reverse, 1);
      else if (reverse >= 0) update(remaining[reverse], b, a);
      else if (value !== 0) remaining.push(update(newObject(g, relation), b, a));
    } else if (field === 'lRelations' && remaining.some(row => keyOf(field, ...endpoints(field, row)) === keyOf(field, b, a)
        && val(row, 'iValue') === -100)) {
      throw Error('反向仍为交战，请同时设置两方关系');
    }
    if (field !== 'lRelations' || value !== 0) {
      const record = update(original || newObject(g, subjects ? subject : relation), a, b);
      remaining.splice(index < 0 ? remaining.length : index, 0, record);
    }
    setRows(g, field, remaining);
  }

  function remove(g, field, index) {
    checkRoot(g, diplomacy);
    if (!Object.hasOwn(entries, field)) throw Error('无效的外交表');
    const collection = rows(g.root, field);
    const record = collection[index];
    if (!record) throw Error('这条记录已被更改，请重新打开');
    let next = collection.filter((_, i) => i !== index);
    if (field === 'lRelations' && val(record, 'iValue') === -100) {
      const [a, b] = endpoints(field, record);
      next = next.filter(row => keyOf(field, ...endpoints(field, row)) !== keyOf(field, b, a)
        || val(row, 'iValue') !== -100);
    }
    setRows(g, field, next);
  }

  function readColor(node, field) {
    const bytes = get(node, field);
    return new DataView(bytes.buffer, bytes.byteOffset, 4).getFloat32(0);
  }

  function colorHex(row) {
    if (!row || !get(row, 'oColor')) return '#587994';
    return '#' + ['fR', 'fG', 'fB'].map(field => Math.max(0, Math.min(255,
      Math.round(readColor(get(row, 'oColor'), field) * 255))).toString(16).padStart(2, '0')).join('');
  }

  function saveAlliance(g, index, name, hue, members, count) {
    checkRoot(g, diplomacy);
    name = name.trim();
    if (!name) throw Error('请填写联盟名称');
    if (!/^#[0-9a-fA-F]{6}$/.test(hue)) throw Error('联盟颜色无效');
    members.forEach(id => civ(id, count));
    unique(members, '联盟成员');
    const records = rows(g.root, 'lAlliances');
    if (index >= records.length || index < -1) throw Error('这条联盟已被更改，请重新打开');
    for (const [i, row] of records.entries()) {
      if (i === index) continue;
      if (val(row, 'sName') === name) throw Error('已有同名联盟');
      if (intList(row, 'lCivs').some(id => members.includes(id))) throw Error('一国只能加入一个联盟');
    }
    const node = records[index] || newObject(g, alliance);
    if (!records[index] || !get(node, 'oColor') || hue.toLowerCase() !== colorHex(node)) {
      const rgb = get(node, 'oColor') || newObject(g, color);
      ['fR', 'fG', 'fB'].forEach((field, i) => {
        const bytes = new Uint8Array(4);
        new DataView(bytes.buffer).setFloat32(0, parseInt(hue.slice(1 + i * 2, 3 + i * 2), 16) / 255);
        set(rgb, field, bytes);
      });
      set(node, 'oColor', rgb);
    }
    txt(node, 'sName', name);
    integers(g, node, 'lCivs', members);
    records.splice(index < 0 ? records.length : index, index < 0 ? 0 : 1, node);
    setRows(g, 'lAlliances', records);
  }

  function readEmpire(g) {
    const {root} = checkRoot(g, empire);
    const princes = intList(root, 'lPrinces');
    const electors = intList(root, 'lElectors').map(index => princes[index]);
    if (electors.some(id => id == null)) throw Error('神罗选帝侯指向不存在的诸侯');
    const emperorIndex = val(root, 'iEmperorID');
    if (emperorIndex !== -1 && princes[emperorIndex] == null) throw Error('神罗皇帝指向不存在的诸侯');
    const votes = intList(root, 'lVotesFor');
    return {
      princes, electors, emperor: princes[emperorIndex] ?? -1, provinces: intList(root, 'lProvinces'),
      votes: new Map(electors.map((id, i) => [id, votes[i]]))
    };
  }

  function saveEmpire(g, data, count, provinceCount) {
    const {root} = checkRoot(g, empire);
    const {princes, electors, emperor, provinces, votes} = data;
    princes.forEach(id => civ(id, count));
    unique(princes, '诸侯');
    unique(electors, '选帝侯');
    unique(provinces, '帝国领地');
    if (electors.length > 7 || electors.some(id => !princes.includes(id))) throw Error('最多七名选帝侯，且须为诸侯');
    if (emperor !== -1 && !princes.includes(emperor)) throw Error('皇帝须从帝国诸侯中选择');
    if (provinceCount != null) provinces.forEach(id => range(id, 0, provinceCount - 1, '省号'));
    integers(g, root, 'lPrinces', princes);
    integers(g, root, 'lElectors', electors.map(id => princes.indexOf(id)));
    integers(g, root, 'lProvinces', provinces);
    integers(g, root, 'lVotesFor', electors.map(id => princes.includes(votes.get(id)) ? votes.get(id) : id));
    int(root, 'iPrincesSize', princes.length);
    int(root, 'iElectorsSize', electors.length);
    int(root, 'iProvincesSize', provinces.length);
    int(root, 'iEmperorID', emperor === -1 ? -1 : princes.indexOf(emperor));
  }

  return {
    diplomacy, empire, entries, checkRoot, endpoints, rows, intList, pair, remove,
    colorHex, saveAlliance, readEmpire, saveEmpire
  };
})();

function studioDiplomacy(panel, section) {
  const data = studioDiplomacyData;
  const isEmpire = section === '神圣罗马帝国';
  const suffix = isEmpire ? '_HRE' : '_D';
  const body = el('div', panel);
  if (!studioDoc(suffix)) {
    el('p', body, '请从剧本 ZIP 打开 ' + suffix + ' 文件。');
    return;
  }
  if (!studioDoc('')) {
    el('p', body, '请同时打开剧本主文件，以便核对国家编号。');
    return;
  }
  const countries = of(studioGraph('').root, 'lCivsTags').map((tag, i) => [i + 1, tag.s + ' · ' + (i + 1)]);
  const countryNames = new Map(countries);
  const countryName = id => countryNames.get(id) || ('国家 ' + id);
  const provinceCount = studioDoc('_PD') ? of(studioGraph('_PD').root, 'lProvinceOwners').length : null;
  let field = 'lRelations';
  let editing = -1;
  let page = 0;
  let query = '';

  function save(g) {
    studioSave(suffix, Wire.pack(g.root));
  }

  function country(p, label, value, options = countries, placeholder = '请选择国家') {
    const control = select(p, label, [['', placeholder], ...options]);
    control.value = value > 0 ? String(value) : '';
    if (typeof studioCountryFilter === 'function') studioCountryFilter(control);
    return control;
  }

  function controls(table, graph) {
    const info = data.entries[field];
    const row = data.rows(graph.root, field)[editing];
    el('h3', table, row ? '编辑' + info[0] : '新增' + info[0]);
    const feedback = el('p', table);
    feedback.setAttribute('role', 'alert');
    const localAction = action => () => {
      feedback.textContent = '';
      try { action(); }
      catch (error) { feedback.textContent = error.message; }
    };
    if (field === 'lAlliances') {
      const name = input(table, '联盟名称', row ? val(row, 'sName') : '');
      const hue = input(table, '联盟颜色', data.colorHex(row), null, 'color');
      const members = new Set(row ? data.intList(row, 'lCivs') : []);
      const listBox = el('ul', table);
      const member = country(table, '成员国');
      function drawMembers() {
        listBox.replaceChildren();
        for (const id of members) {
          const line = el('li', listBox, countryName(id));
          btn(line, '移除成员', () => { members.delete(id); drawMembers(); });
        }
      }
      btn(table, '加入联盟成员', localAction(() => {
        if (!member.value) throw Error('请选择成员国');
        members.add(Number(member.value));
        drawMembers();
      }));
      drawMembers();
      btn(table, '保存联盟', localAction(() => {
        const g = studioGraph(suffix);
        data.saveAlliance(g, editing, name.value, hue.value, [...members], countries.length);
        save(g);
        editing = -1;
        render();
      }));
    } else {
      const [a, b] = row ? data.endpoints(field, row) : [];
      const first = country(table, info[1], a);
      const second = country(table, info[2], b);
      const score = field === 'lVassals' ? null : input(table, field === 'lRelations' ? '关系值' : '剩余回合',
        row ? val(row, 'iValue') : info[5], null, 'number');
      let mirror = null;
      if (score) {
        score.min = info[3];
        score.max = info[4];
      }
      if (field === 'lRelations') {
        const label = el('label', table, '同时设置反向关系');
        mirror = el('input', label);
        mirror.type = 'checkbox';
        mirror.checked = !row;
        el('p', table, '−100 表示交战。0 清除当前关系设置。');
        btn(table, '设为交战', () => {
          score.value = -100;
          mirror.checked = true;
        });
      }
      btn(table, '保存' + info[0], localAction(() => {
        if (score && !score.value.trim()) throw Error('请填写数值');
        const g = studioGraph(suffix);
        data.pair(g, field, editing, Number(first.value), Number(second.value),
          score ? Number(score.value) : null, mirror?.checked || false, countries.length);
        save(g);
        editing = -1;
        render();
      }));
    }
    if (row) btn(table, '取消编辑', () => { editing = -1; render(); });
  }

  function diplomacyPanel() {
    const graph = data.checkRoot(studioGraph(suffix), data.diplomacy);
    const choice = select(body, '外交类别', Object.entries(data.entries).map(([key, info]) => [key, info[0]]));
    choice.dataset.studioNav = '1';
    choice.value = field;
    choice.onchange = () => { field = choice.value; editing = -1; page = 0; render(); };
    const search = input(body, '筛选外交记录', query, null, 'search');
    const results = el('div', body);
    const form = el('div', body);

    function resultsFor() {
      results.replaceChildren();
      const collection = data.rows(graph.root, field).map((row, index) => {
        if (field === 'lAlliances') {
          const names = data.intList(row, 'lCivs').map(countryName);
          return [index, val(row, 'sName') + ' · ' + (names.join('、') || '无成员')];
        }
        const [a, b] = data.endpoints(field, row).map(countryName);
        const suffix = field === 'lVassals' ? '' : ' · ' + val(row, 'iValue');
        return [index, a + (data.entries[field][6] ? ' ↔ ' : ' → ') + b + suffix];
      }).filter(([, label]) => label.toLowerCase().includes(query.toLowerCase()));
      page = Math.min(page, Math.max(0, Math.ceil(collection.length / 12) - 1));
      const list = el('ul', results);
      for (const [index, label] of collection.slice(page * 12, (page + 1) * 12)) {
        const li = el('li', list, label);
        const edit = btn(li, '编辑', () => {
          editing = index;
          form.replaceChildren();
          controls(form, graph);
        });
        edit.setAttribute('aria-label', '编辑 ' + label);
        const remove = btn(li, '删除', () => {
          const g = studioGraph(suffix);
          data.remove(g, field, index);
          save(g);
          editing = -1;
          render();
        });
        remove.setAttribute('aria-label', '删除 ' + label);
      }
      if (!collection.length) el('p', results, '没有匹配记录。');
      if (collection.length > 12) {
        btn(results, '上一页', () => { page--; resultsFor(); }).disabled = page === 0;
        btn(results, '下一页', () => { page++; resultsFor(); }).disabled = (page + 1) * 12 >= collection.length;
      }
    }
    search.oninput = () => { query = search.value; page = 0; resultsFor(); };
    resultsFor();
    controls(form, graph);
  }

  function empirePanel() {
    const g = studioGraph(suffix);
    const current = data.readEmpire(g);
    const emperor = country(body, '皇帝', current.emperor, current.princes.map(id => [id, countryName(id)]), '无皇帝');
    const mutate = change => {
      const g = studioGraph(suffix);
      const state = data.readEmpire(g);
      change(state);
      data.saveEmpire(g, state, countries.length, provinceCount);
      save(g);
      render();
    };
    btn(body, '保存皇帝', () => mutate(state => {
      state.emperor = emperor.value ? Number(emperor.value) : -1;
    }));
    el('h3', body, '诸侯与选帝侯');
    const prince = country(body, '加入帝国的国家', null, countries.filter(([id]) => !current.princes.includes(id)));
    btn(body, '添加诸侯', () => mutate(state => {
      if (!prince.value) throw Error('请选择国家');
      state.princes.push(Number(prince.value));
    }));
    const list = el('ul', body);
    for (const id of current.princes) {
      const isElector = current.electors.includes(id);
      const line = el('li', list, countryName(id) + (isElector ? ' · 选帝侯' : ''));
      btn(line, isElector ? '取消选帝侯' : '设为选帝侯', () => mutate(state => {
        if (isElector) state.electors = state.electors.filter(elector => elector !== id);
        else state.electors.push(id);
      }));
      btn(line, '移除诸侯', () => mutate(state => {
        state.princes = state.princes.filter(member => member !== id);
        state.electors = state.electors.filter(elector => elector !== id);
        if (state.emperor === id) state.emperor = -1;
      }));
    }
    el('h3', body, '帝国领地');
    if (provinceCount == null) {
      el('p', body, '打开省份归属文件后可核对和编辑帝国领地。');
    } else {
      const ids = input(body, '帝国领地省号', current.provinces.join(', '), null, 'area');
      btn(body, '保存帝国领地', () => mutate(state => {
        const parts = ids.value.trim() ? ids.value.trim().split(/[\s,，、]+/) : [];
        if (parts.some(part => !/^\d+$/.test(part))) throw Error('省号应为非负整数，使用逗号或空格分隔');
        state.provinces = parts.map(Number);
      }));
    }
  }

  function render() {
    body.replaceChildren();
    if (isEmpire) empirePanel();
    else diplomacyPanel();
  }
  render();
}
