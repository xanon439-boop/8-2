const studioHookPhases = {
  onStart: '开工',
  onComplete: '完工',
  onAI: 'AI 开工',
};

function studioHookWalk(actions, path, visit) {
  if (!Array.isArray(actions)) return;
  actions.forEach((row, index) => {
    if (!Array.isArray(row)) return;
    const at = [...path, index];
    visit(row, at, actions, index);
    if (row[0] === 'foreign') {
      studioHookWalk(row[2], [...at, 2], visit);
    } else if (row[0] === 'branch' && Array.isArray(row[1])) {
      row[1].forEach((branch, slot) => studioHookWalk(branch?.[1], [...at, 1, slot, 1], visit));
    }
  });
}

function studioHookNodes(data = F) {
  return Object.entries(data?.trees || {}).filter(([, nodes]) => Array.isArray(nodes))
    .flatMap(([tree, nodes]) => nodes.filter(node => node && typeof node === 'object')
      .map(node => [tree, node]));
}

function studioHookRows(data = F) {
  const refs = [];
  for (const [tree, node] of studioHookNodes(data)) {
    for (const phase of Object.keys(studioHookPhases)) {
      studioHookWalk(node[phase], [], (action, indices, list, index) => {
        if (action[0] === 'nativeEvent') refs.push({tree, node, phase, action, indices, list, index});
      });
    }
  }
  return refs;
}

function studioHookIndex(model) {
  const index = new Map();
  for (const row of model?.native || []) {
    const id = val(row, 'sEventTag');
    const matches = index.get(id) || [];
    matches.push(row);
    index.set(id, matches);
  }
  return index;
}

function studioHookPath(ref) {
  return ref.phase + (ref.indices || []).map(index => '[' + index + ']').join('');
}

function studioHookDiagnostic(ref, severity, code, text) {
  const path = studioHookPath(ref);
  const event = typeof ref.action?.[1] === 'string' ? ref.action[1] : '';
  const id = ref.node.id || '';
  const tree = ref.tree;
  const location = tree + ' / ' + id + ' / ' + path;
  return {severity, code, key: JSON.stringify([code, tree, id, ref.phase, event]), tree, id,
    phase: ref.phase, path, event, message: location + ' · ' + text};
}

function studioFocusHookDiagnostics(data, model, tags = []) {
  const index = studioHookIndex(model), issues = [];
  for (const [tree, node] of studioHookNodes(data)) {
    for (const phase of Object.keys(studioHookPhases)) {
      const actions = node[phase];
      if (actions == null) continue;
      if (!Array.isArray(actions)) {
        issues.push(studioHookDiagnostic({tree, node, phase}, 'error', 'hook-list',
          '国策动作须为数组'));
        continue;
      }
      actions.forEach((action, index) => {
        if (!Array.isArray(action) || typeof action[0] !== 'string') {
          issues.push(studioHookDiagnostic({tree, node, phase, indices:[index]},
            'error', 'hook-action-shape', '动作须为包含类型的数组'));
        }
      });
    }
  }
  for (const ref of studioHookRows(data)) {
    const [op, id] = ref.action;
    const add = (severity, code, text) => issues.push(studioHookDiagnostic(ref, severity, code, text));
    if (ref.action.length !== 2 || typeof id !== 'string' || !id.trim() || id.trim() !== id) {
      add('error', 'hook-action', op + ' 须填写一个有效的原生事件 ID');
      continue;
    }
    if (!model) {
      add('warning', 'hook-unverified', '未载入配套事件文件，无法核对 ' + id);
      continue;
    }
    const records = index.get(id) || [];
    if (records.length !== 1) {
      add('error', records.length ? 'hook-duplicate-event' : 'hook-missing-event',
        (records.length ? '原生事件 ID 重复 · ' : '找不到原生事件 · ') + id);
      continue;
    }
    const cid = val(records[0], 'iCivID_Recipient');
    if (!Number.isInteger(cid) || cid < 1 || tags.length && cid > tags.length) {
      add('error', 'hook-recipient', '原生事件须指定剧本中的收件国 · ' + id + ' · #' + cid);
    }
  }
  return issues;
}

function studioHookState(state) {
  if (state == null) return [F, M, countryTags()];
  const data = typeof state.f === 'string' ? JSON.parse(state.f) : state.f;
  return [data, state.e == null ? null : fileModel(new Uint8Array(state.e), schema), state.tags || []];
}

function studioAssertFocusHooks(state) {
  const errors = studioFocusHookDiagnostics(...studioHookState(state));
  const first = errors.find(row => row.severity === 'error');
  if (first) fail(first.message);
}

function studioMissionReferences(bytes) {
  if (!bytes) return [];
  const rules = globalPresetData.gameJSON(bytes);
  const references = [];
  for (const [mission, definition] of Object.entries(rules?.missions || {})) {
    const branches = definition?.onDueNative;
    if (!Array.isArray(branches)) continue;
    branches.forEach((branch, slot) => {
      const action = branch?.[1];
      if (Array.isArray(action) && action[0] === 'nativeEvent' && typeof action[1] === 'string')
        references.push({mission, slot, event:action[1], path:'_RULES.json · '+mission+' / onDueNative['+slot+']'});
    });
  }
  return references;
}

function studioMissionEventIssues(bytes, model) {
  const references = studioMissionReferences(bytes);
  if (!references.length) return [];
  const index = studioHookIndex(model);
  return references.flatMap(ref => {
    const count = index.get(ref.event)?.length || 0;
    if (count === 1) return [];
    const code = count ? 'mission-event-duplicate' : 'mission-event-missing';
    return [{severity:'error', code, where:'events', section:'剧本设置',
      key:JSON.stringify([code, ref.mission, ref.slot, ref.event]),
      message:ref.path+' · '+(count?'原生事件 ID 重复 ':'缺少原生事件 ')+ref.event}];
  });
}

function studioRenameMissionEvent(bytes, old, next) {
  const references = studioMissionReferences(bytes).filter(ref => ref.event === old);
  if (!references.length) return null;
  const {source, value} = studioSettingsData.jsonSource(bytes);
  const read = (node, key) => value(node.start, true).properties.get(key);
  const missions = read(value(0), 'missions');
  const spans = references.map(({mission, slot}) => {
    const branch = read(read(read(missions, mission), 'onDueNative'), slot);
    return read(read(branch, 1), 1);
  });
  let text = source;
  for (const span of spans.sort((a,b) => b.start-a.start)) {
    text = text.slice(0, span.start) + JSON.stringify(next) + text.slice(span.end);
  }
  return studioEncoder.encode(text);
}

function studioHookAssertBundle(selected) {
  const kinds = new Set(selected.map(row => row.k));
  const rules = studioDoc('_RULES.json');
  if (rules) {
    const bytes = selected.some(row => row.doc === rules) ? rules.bytes : rules.original;
    const before = M && originals.get(M);
    const events = kinds.has('E') ? M : before ? fileModel(new Uint8Array(before), schema) : null;
    const error = studioMissionEventIssues(bytes, events)[0];
    if (error) fail(error.message+'。请一起勾选剧本规则与事件，或修正关联。');
  }
  if (!kinds.has('E') && !kinds.has('F')) return;
  if (kinds.has('E') && kinds.has('F')) return studioAssertFocusHooks();
  const beforeFocus = F && originals.get(F), beforeEvents = M && originals.get(M);
  let focus = F, events = M;
  if (!kinds.has('F') && beforeFocus) {
    const text = new TextDecoder().decode(beforeFocus).replace(/^\uFEFF/, '').replace(/^[ \t]*\/\/[^\r\n]*/gm, '');
    focus = JSON.parse(text);
  } else if (!kinds.has('F') && baselineKinds.F === 'new') focus = null;
  if (!kinds.has('E') && beforeEvents) events = fileModel(new Uint8Array(beforeEvents), schema);
  else if (!kinds.has('E') && baselineKinds.E === 'new') events = {native:[]};
  const error = studioFocusHookDiagnostics(focus, events, countryTags()).find(row => row.severity === 'error');
  if (error) fail(error.message + '。请一起勾选国策和事件，或修正关联。');
}

function studioHookLocation(ref) {
  return ref.tree + ' / ' + (ref.node.name || ref.node.id) + ' / ' + studioHookPath(ref);
}

function studioHookCaption(record) {
  return val(record, 'sEventName') + ' · ' + countryText(val(record, 'iCivID_Recipient')) +
    ' · ' + val(record, 'sEventTag');
}

function studioHookTarget(id, model = M) {
  const records = (model?.native || []).filter(record => val(record, 'sEventTag') === id);
  return records.length === 1 ? records[0] : null;
}

function studioHookFocusSlots(node, visit) {
  for (const phase of Object.keys(studioHookPhases)) {
    studioHookWalk(node[phase], [], row => {
      if (['complete','bypass'].includes(row[0]) && typeof row[1] === 'string') visit(row, 1, row[1], '');
      if (row[0] === 'branch' && Array.isArray(row[1])) {
        row[1].forEach(branch => focusSlots(branch?.[0], visit));
      }
    });
  }
}

function studioFocusMentions(node, id) {
  const fields = {...node};
  for (const phase of Object.keys(studioHookPhases)) delete fields[phase];
  if (mentions(fields, id)) return true;
  let found = false;
  studioHookFocusSlots(node, (_, key, target) => { if (target === id) found = true; });
  return found;
}

function studioHookConditionSlots(node, visit) {
  function read(expr) {
    if (!Array.isArray(expr)) return;
    if (['decision','eventTaken','事件选项'].includes(expr[0])) visit(expr);
    if (['all','any','not'].includes(expr[0])) expr.slice(1).forEach(read);
  }
  for (const key of ['krGate', 'completionGate', 'bypassWhen']) read(node[key]);
  for (const phase of Object.keys(studioHookPhases)) {
    studioHookWalk(node[phase], [], row => {
      if (row[0] === 'branch' && Array.isArray(row[1])) row[1].forEach(branch => read(branch?.[0]));
    });
  }
}

function studioHookCheckMutation(id, deleting, receipts, ref) {
  if (deleting) for (const row of studioMissionReferences(studioDoc('_RULES.json')?.bytes)) {
    if (row.event === id) ref(row.path, -1, () => {}, 'R');
  }
  if (!F) return;
  for (const row of studioHookRows()) {
    if (deleting && row.action[1] === id) ref(studioHookLocation(row), -1, () => {}, 'F');
  }
  for (const [tree, node] of studioHookNodes()) {
    studioHookConditionSlots(node, row => {
      const where = '国策 ' + tree + ' / ' + (node.name || node.id);
      if (deleting && row[0] === 'eventTaken' && row[1] === id) ref(where, -1, () => {}, 'F');
      if (row[0] === 'decision' && receipts.has(row[1])) {
        ref(where, receipts.get(row[1]), next => { row[1] = id + '_' + next; }, 'F');
      }
    });
  }
}

function studioRenameNativeEvent(record, input) {
  const old = val(record, 'sEventTag'), id = required(input);
  if (old === id) return;
  if (templateId(record)) fail('移植事件保留原有脚本 ID');
  if (!/^[A-Za-z0-9_.-]+$/.test(id)) fail('事件 ID 只可使用英文字母、数字、点、下划线和短横线');
  if (M.native.some(event => event !== record && val(event, 'sEventTag') === id)) fail('事件 ID 已存在 · ' + id);
  if (M.native.filter(event => val(event, 'sEventTag') === old).length !== 1) fail('旧事件 ID 重复，无法安全改名 · ' + old);
  if (!F && !confirm('当前没有配套国策文件，无法核对国策引用。仍要更改事件 ID？')) return;

  const missionBytes = studioRenameMissionEvent(studioDoc('_RULES.json')?.bytes, old, id);

  const writes = [], receipts = new Map(of(record, 'lDecisions').map((_, i) => [old + '_' + i, id + '_' + i]));
  let focusChanged = false, rulesChanged = false;
  const focusSlot = (array, index, value) => {
    focusChanged = true;
    writes.push(() => { array[index] = value; });
  };
  const remapGate = row => {
    if ((row[0] === 'eventTaken' || row[0] === '事件选项') && row[1] === old) return id;
    if (row[0] === 'decision') return receipts.get(row[1]);
    return undefined;
  };
  for (const row of studioHookRows()) if (row.action[1] === old) focusSlot(row.action, 1, id);
  for (const [, node] of studioHookNodes()) studioHookConditionSlots(node, row => {
    const value = remapGate(row);
    if (value !== undefined) focusSlot(row, 1, value);
  });
  for (const event of M.native) {
    for (const child of children(event)) {
      if (classId(child) === 'Event_Outcome_TriggerAnotherEvent' && val(child, 'sText') === old)
        writes.push(() => txt(child, 'sText', id));
      if (classId(child) === 'Event_Conditions_DecisionTaken') {
        const value = receipts.get(val(child, 'sTag'));
        if (value !== undefined) writes.push(() => txt(child, 'sTag', value));
      }
    }
    eachInlineScript(event, (object, field, prefix, pair) => {
      if (!pair) fail('请先修正内嵌脚本 · ' + val(event, 'sEventName'));
      let touched = false;
      walkScript(pair[1], row => {
        const value = row[0] === 'nativeEvent' && row[1] === old ? id : remapGate(row);
        if (value !== undefined) { row[1] = value; touched = true; }
      });
      if (touched) writes.push(() => txt(object, field, prefix + JSON.stringify(pair)));
    });
  }
  const ruleSlot = (object, index, value) => {
    if (value === undefined) return;
    rulesChanged = true;
    writes.push(() => { object[index] = value; });
  };
  if (M.rules) {
    for (const values of Object.values(M.rules.votes || {}))
      values.forEach((value, i) => ruleSlot(values, i, receipts.get(value)));
    for (const values of Object.values(M.rules.sync || {}))
      values.forEach(row => ruleSlot(row, 0, receipts.get(row[0])));
    for (const [key, value] of Object.entries(M.rules.native || {}))
      ruleSlot(M.rules.native, key, receipts.get(value));
    for (const key of ['events','spec','start','bypass','projects']) {
      visit(M.rules[key], row => {
        if (Array.isArray(row))
          ruleSlot(row, 1, row[0] === 'nativeEvent' && row[1] === old ? id : remapGate(row));
      });
    }
  }
  function writeEvent() {
    for (const write of writes) write();
    txt(record, 'sEventTag', id);
    if (rulesChanged) M.rulesDirty = true;
  }
  if (missionBytes) {
    const previous = projectState();
    const updates = new Map([['_RULES.json',missionBytes]]);
    try {
      writeEvent();
      updates.set('events/_E',exportEvent(M,true));
      if (focusChanged) updates.set('_FOCUSES.json',studioEncoder.encode(focusJSON(F)));
    } finally {
      receive(previous,true);
    }
    studioSaveMany(updates);
    status('已更改事件 ID 并更新剧本规则');
  } else {
    writeEvent();
    changed(focusChanged ? 'EF' : 'E');
  }
  active = id;
  $('search').value = '';
  page = Math.max(0, Math.floor(getrows().findIndex(row => row[0] === id) / 24));
  draw();
}

function studioEditHookAt(node, phase, indices, value) {
  function edit(actions, depth) {
    const result = actions.slice(), index = indices[depth];
    if (depth + 1 === indices.length) {
      if (value === undefined) result.splice(index, 1);
      else result[index] = value;
    } else result[index] = edit(result[index], depth + 1);
    return result;
  }
  return changeProp(node, phase, edit(node[phase], 0));
}

function studioHookAdd(node, phase, event) {
  const id = val(event, 'sEventTag'), cid = val(event, 'iCivID_Recipient');
  if (!id || !Number.isSafeInteger(cid) || cid < 1 || countryTags().length && cid > countryTags().length)
    fail('请选择有效的原生事件及收件国');
  const before = node[phase];
  if (before != null && !Array.isArray(before)) fail(phase + ' 格式无效，请先修正国策动作');
  if (studioHookRows({trees:{current:[node]}}).some(row => row.phase === phase && row.action[1] === id))
    fail('已关联相同阶段及事件 · ' + id);
  return changeProp(node, phase, [...(before || []), ['nativeEvent', id]]);
}

function studioHookPanel(p, node, dialog = null) {
  if (dialog) p.open = true;
  const close = () => { if (dialog?.open) dialog.close(); };
  const available = [...studioHookIndex(M).values()]
    .filter(records => records.length === 1 && !templateId(records[0])).map(records => records[0]);
  const rows = studioHookRows({trees:{[treeId]:[node]}});
  for (const row of rows) {
    const id = row.action[1], target = studioHookTarget(id), line = el('div', p);
    line.className = 'row';
    const label = studioHookPhases[row.phase] + ' · ';
    if (target) btn(line, '打开 · ' + label + studioHookCaption(target), () => {
      close();
      projectHost.go('events', {event:id, from:node.id});
    });
    else el('p', line, label + '待核对 · ' + String(id) + ' · ' + studioHookPath(row));
    btn(line, '解除' + studioHookPhases[row.phase] + '投递', () => {
      commit([studioEditHookAt(node, row.phase, row.indices)]);
      if (dialog?.open) { close(); quickLink(node); }
    });
  }

  const phase = select(p, '投递时机', Object.entries(studioHookPhases).map(([k, label]) => [k, label + '即投递']));
  const choices = available.map(event => [val(event, 'sEventTag'), studioHookCaption(event)]);
  if (choices.length) {
    const choose = picker(p, '已有原生事件', choices);
    btn(p, '关联所选原生事件', () => {
      const id = required(choose.value), event = studioHookTarget(id);
      if (!event) fail('找不到原生事件 · ' + id);
      commit([studioHookAdd(node, phase.value, event)]);
      close();
      projectHost.go('events', {event:id, from:node.id});
    });
  }
  btn(p, '新建并投递原生事件', () => {
    const timing = phase.value;
    close();
    const create = modal('新建原生事件 · ' + studioHookPhases[timing] + '即投递');
    const title = input(create, '事件标题', '', null);
    const nation = countryField(create, '事件收件国 ID', resolveTag(treeId), null);
    const folder = !M ? input(create, '剧本目录名', projectScope?.tag || scenarioInfo.key, null) : null;
    el('small', create, '国策会立即把事件送入收件国的队列，不等待日历。可在事件编辑器补正文及选项。');
    btn(create, '创建并编辑事件', () => {
      const name = required(title.value), cid = num(nation.value, 1, countryTags().length || 2147483647);
      const model = M || fileModel(newEventBytes(), schema);
      const event = addEvent({...model, native:[]}, name, cid, '');
      const steps = [studioHookAdd(node, timing, event), changeProp(model, 'native', [...model.native, event])];
      if (folder) {
        const tag = required(folder.value);
        if (!safePart(tag)) fail('请填写有效的剧本目录名');
        const before = {model:M, name:eName, key:scenarioInfo.key};
        steps.unshift({
          forward() { M = model; eName = tag + '_E'; scenarioInfo.key = tag; },
          back() { M = before.model; eName = before.name; scenarioInfo.key = before.key; },
        });
      }
      commit(steps, 'EF');
      create.close();
      projectHost.go('events', {event:val(event, 'sEventTag'), from:node.id});
    });
    btn(create, '取消', () => create.close());
  });
}

function studioHookEventPanel(record) {
  const id = val(record, 'sEventTag'), rows = studioHookRows().filter(row => row.action[1] === id);
  if (rows.length) {
    const panel = group(editor, '由国策投递');
    el('p', panel, '实际收件国 · ' + countryText(val(record, 'iCivID_Recipient')));
    for (const row of rows) btn(panel, studioHookPhases[row.phase] + ' · ' + studioHookLocation(row),
      () => projectHost.go('focus', {focus:row.node.id, tree:row.tree}));
  }
}

projectAPI.focusHookDiagnostics = state => studioFocusHookDiagnostics(...studioHookState(state));
projectAPI.assertFocusHooks = studioAssertFocusHooks;
projectAPI.focusHookRefs = () => {
  const index = studioHookIndex(M);
  return studioHookRows().map(row => {
    const event = row.action[1], matches = index.get(event) || [];
    const record = matches.length === 1 ? matches[0] : null;
    return {tree:row.tree, id:row.node.id, phase:row.phase, path:studioHookPath(row), event,
      title:record ? val(record, 'sEventName') : null,
      recipient:record ? val(record, 'iCivID_Recipient') : null,
      recipientLabel:record ? countryText(val(record, 'iCivID_Recipient')) : null};
  });
};
