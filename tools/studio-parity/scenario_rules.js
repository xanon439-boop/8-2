const studioRuleFiles = (() => {
  const limits = {file: 128 * 1024 ** 2, archive: 160 * 1024 ** 2};
  const intMax = 2147483647;
  const decoder = new TextDecoder('utf-8', {fatal: true, ignoreBOM: true});
  const files = new Map([
    ['_RULES.json', ['剧本脚本规则', '配置国家别名、国策树绑定、任务与剧本基础规则。', '主要字段：calendarOrigin、canonicalTags、focusTrees、missions 等。']],
    ['_COMPAT.json', ['旧档兼容', '配置旧国策与科研编号迁移、默认图标及开局师模板。', '主要字段：focusMigrations、startingTemplates、retiredResearch 等。']],
    ['_RESEARCH.json', ['科研目录', '列出全部科研项目及兼容的旧反应堆项目编号。', '主要字段：projects（科研项目）、legacyReactorProjects（兼容反应堆编号）。']],
    ['_NAVY.json', ['海军开局', '按国家设置初始船坞与舰艇数量，以及按港口数推算的默认值。', '主要字段：countries（按国家配置）、coastal（按港口默认值）。']],
    ['_ECONOMY.json', ['工业与装备开局', '设置初始工厂与燃油、装备目标及 AI 师模板。', '主要字段：industry（工厂与燃油）、equipmentTargets（装备目标）、aiTemplates（AI 师模板）。']],
  ]);

  function requireValue(condition, path, expected) {
    if (!condition) throw Error(`${path} ${expected}`);
  }
  function object(value, path) {
    requireValue(value !== null && typeof value === 'object' && !Array.isArray(value), path, '须为对象');
  }
  function array(value, path, length) {
    requireValue(Array.isArray(value) && (length === undefined || value.length === length), path,
      length === undefined ? '须为数组' : `须为 ${length} 项的数组`);
  }
  function number(value, path, min = -Infinity, max = Infinity, integer = false) {
    requireValue(Number.isFinite(value) && value >= min && value <= max && (!integer || Number.isInteger(value)),
      path, (Number.isFinite(min) && Number.isFinite(max) ? `须在 ${min} 至 ${max} 之间` : '须为有限数值') + (integer ? '且为整数' : ''));
  }
  function string(value, path) {
    requireValue(typeof value === 'string', path, '须为文字');
  }
  function boolean(value, path) {
    requireValue(typeof value === 'boolean', path, '须为 true 或 false');
  }
  function projectId(value, path) {
    requireValue(typeof value === 'string' && /^[a-zA-Z0-9_-]{1,48}$/.test(value), path, '科研编号无效');
  }
  function properties(value, path, check) {
    object(value, path);
    for (const [key, item] of Object.entries(value)) check(item, `${path}.${key}`);
  }
  function items(value, path, check, length) {
    array(value, path, length);
    value.forEach((item, index) => check(item, `${path}[${index}]`));
  }
  function optional(value, path, fields) {
    object(value, path);
    for (const [key, check] of Object.entries(fields)) {
      if (Object.hasOwn(value, key)) check(value[key], `${path}.${key}`);
    }
  }
  function date(year, month, day, path) {
    number(year, path + '.year', -9999999, 9999999, true);
    number(month, path + '.month', 1, 12, true);
    const leap = year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0);
    number(day, path + '.day', 1, [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][month - 1], true);
  }
  const strings = (value, path) => items(value, path, string);
  const stringTable = (value, path) => properties(value, path, string);
  const ruleShapes = {
    '_RULES.json': (value, path) => optional(value, path, {
      calendarOrigin: (row, at) => { array(row, at, 3); date(...row, at); },
      aiSeed: (seed, at) => number(seed, at, -(2 ** 63), 2 ** 63, true),
      catalogs: (rows, at) => properties(rows, at, (entry, key) => {
        if (typeof entry !== 'boolean') object(entry, key);
      }),
      canonicalTags: stringTable, regions: stringTable,
      countryAliases: (rows, at) => properties(rows, at, (list, index) => items(list, index, (row, name) => {
        object(row, name);
        string(row.tag, name + '.tag');
        optional(row, name, {nameContains: strings, factionLeader: boolean});
      })),
      focusTrees: (rows, at) => properties(rows, at, (list, index) => items(list, index, (row, name) => {
        object(row, name);
        string(row.tree, name + '.tree');
        optional(row, name, {subject: boolean});
      })),
      ideology: (rows, at) => properties(rows, at, (list, index) => items(list, index, (row, name) => {
        object(row, name);
        string(row.focus, name + '.focus');
        string(row.value, name + '.value');
      })),
      previousFocusTrees: (rows, at) => properties(rows, at, strings),
      eventContexts: (rows, at) => properties(rows, at, boolean),
      stateRights: (rows, at) => properties(rows, at, strings),
      stateFlags: (rows, at) => properties(rows, at, (row, name) => properties(row, name, object)),
      missions: (rows, at) => properties(rows, at, (row, key) => optional(row, key, {
        onDueNative: (branches, name) => items(branches, name, (branch, where) => {
          array(branch, where, 2);
          array(branch[0], where + '[0]');
          array(branch[1], where + '[1]', 2);
          requireValue(branch[1][0] === 'nativeEvent', where + '[1]', '须为原生事件动作');
          requireValue(typeof branch[1][1] === 'string' && !!branch[1][1].trim(), where + '[1][1]', '须为事件 ID');
        }),
      })),
      ownershipActions: (rows, at) => properties(rows, at, object),
      namedOwnershipActions: (rows, at) => properties(rows, at, object),
      boundedVariables: (rows, at) => properties(rows, at, object),
      legacy: (row, at) => optional(row, at, {timerKeys: strings}),
    }),
    '_COMPAT.json': (value, path) => optional(value, path, {
      migrationAnchor: string, migrationPrefix: string, legacyTree: string, defaultIcon: string,
      focusMigrations: stringTable, milestones: stringTable, iconNames: stringTable,
      planningEnd: (row, at) => { object(row, at); date(row.year, row.month, row.day, at); },
      startingTemplates: (rows, at) => items(rows, at, (row, name) => {
        object(row, name);
        string(row.name, name + '.name');
        items(row.line, name + '.line', (unit, cell) => number(unit, cell, -1, 4, true));
        requireValue(row.line.length <= 25, name + '.line', '最多 25 格');
      }),
      legacyResearchFingerprints: (rows, at) => properties(rows, at, object),
      retiredResearch: (rows, at) => items(rows, at, (row, name) => {
        object(row, name);
        projectId(row.id, name + '.id');
        for (const key of ['name', 'group', 'groupId']) string(row[key], `${name}.${key}`);
        number(row.year, name + '.year', -5000, 9999, true);
        number(row.turns, name + '.turns', 1, intMax, true);
        number(row.bonus, name + '.bonus');
        number(row.kind, name + '.kind', 0, intMax, true);
      }),
      navalRewards: (rows, at) => items(rows, at, (row, name) => {
        object(row, name);
        string(row.focus, name + '.focus');
        string(row.legacyEffect, name + '.legacyEffect');
        requireValue(['navalWidth', 'commandSpirit'].includes(row.stat), name + '.stat', '须为 navalWidth 或 commandSpirit');
        if (row.stat === 'navalWidth') number(row.before, name + '.before');
        number(row.after, name + '.after');
      }),
    }),
    '_RESEARCH.json': (value, path) => {
      if (!Object.keys(value).length) return;
      const ids = new Set();
      items(value.projects, path + '.projects', (row, at) => {
        object(row, at);
        projectId(row.id, at + '.id');
        requireValue(!ids.has(row.id), at + '.id', `科研编号重复 ${row.id}`);
        ids.add(row.id);
        string(row.name, at + '.name');
        string(row.effect, at + '.effect');
        for (const [key, min, max] of [['year', -5000, 9999], ['turns', 1, 1000], ['bonus', 1, 25], ['col', 0, 30], ['row', 0, 62]]) {
          number(row[key], `${at}.${key}`, min, max, true);
        }
        optional(row, at, {category: string, categoryId: string, image: string,
          aheadPenaltyPerYear: (penalty, name) => number(penalty, name, 0, 2),
          prereq: (list, name) => items(list, name, projectId)});
      });
      optional(value, path, {legacyReactorProjects: (list, at) => items(list, at, projectId)});
    },
    '_NAVY.json': (value, path) => optional(value, path, {
      coastal: (row, at) => {
        object(row, at);
        for (const [key, max] of [['dockyards', 60], ['destroyers', 200], ['submarines', 200]]) {
          if (!Object.hasOwn(row, key)) continue;
          object(row[key], `${at}.${key}`);
          for (const field of ['perPort', 'max']) number(row[key][field], `${at}.${key}.${field}`, 0, max, true);
        }
      },
      countries: (rows, at) => properties(rows, at, (row, name) => {
        object(row, name);
        items(row.ships, name + '.ships', (ship, cell) => number(ship, cell, 0, 200, true), 4);
        optional(row, name, {
          dockyards: (count, cell) => number(count, cell, 0, 60, true),
          lines: (list, cell) => items(list, cell, (count, slot) => number(count, slot, 0, intMax, true), 4),
        });
      }),
    }),
    '_ECONOMY.json': (value, path) => optional(value, path, {
      industry: (row, at) => {
        if (row === null) return;
        object(row, at);
        if (!Object.keys(row).length) return;
        number(row.troopsPerStep, at + '.troopsPerStep', 1, intMax, true);
        for (const key of ['minimumSteps', 'maximumSteps', 'factoriesPerStep', 'extraFactories',
          'civilianFirst', 'civilianInterval', 'capitalCap', 'regionalCap']) number(row[key], `${at}.${key}`, 0, 1000, true);
        requireValue(row.maximumSteps >= row.minimumSteps, at + '.maximumSteps', '不能小于 minimumSteps');
        for (const key of ['factoryEfficiency', 'fuelPerSoldier']) number(row[key], `${at}.${key}`, 0, 1);
      },
      equipmentTargets: (rows, at) => {
        if (Array.isArray(rows) && rows.length === 0) return;
        items(rows, at, (amount, name) => number(amount, name, 0, 1e12), 5);
      },
      aiTemplates: (rows, at) => items(rows, at, (row, name) => {
        object(row, name);
        string(row.name, name + '.name');
        items(row.counts, name + '.counts', (count, cell) => number(count, cell, 0, 25, true), 5);
        requireValue(row.counts.reduce((total, count) => total + count, 0) <= 25, name + '.counts', '总营数最多 25');
        optional(row, name, {support: (list, cell) => items(list, cell, (id, slot) => number(id, slot, 0, 4, true))});
      }),
    }),
  };

  function validate(suffix, source) {
    const bytes = studioEncoder.encode(source);
    requireValue(bytes.length <= limits.file, suffix, '超过 128 MiB');
    const parsed = globalPresetData.gameJSON(bytes);
    object(parsed, suffix);
    ruleShapes[suffix](parsed, suffix);
    return bytes;
  }

  return {files, limits, decode: bytes => decoder.decode(bytes), validate};
})();

function studioRuleExportFor(scope) {
  const projects = projectHost.projects;
  const source = projects?.source ? projects.source() : projectHost.scenarioRuleExportSource;
  return source && scope?.map === source.map && scope.tag === source.tag &&
    (source.synthetic || sameBytes(studioDoc('')?.original, source.main)) ? source : null;
}

function studioNativeEventCount(bytes) {
  const root = Wire.parse(bytes).root;
  if (root.d?.name !== P + 'Events_GameData' || !get(root, 'lEvents')) {
    throw Error('事件分片缺少原生事件列表');
  }
  return of(root, 'lEvents').length;
}

function studioSynchronizeEventSummary(zip, selected, snapshots, map, tag, copy) {
  const eventIndex = selected.findIndex(row => row.k === 'E');
  const doc = studioDoc('_INFO.json');
  if (eventIndex < 0 || !doc?.bytes) return;
  const chosen = selected.find(row => row.doc === doc);
  const base = chosen ? doc.bytes : doc.saved || doc.original || doc.bytes;
  const count = studioNativeEventCount(snapshots[eventIndex].snapshot);
  const bytes = studioSettingsData.patchMetadata(base, new Map([['iEventSize', count]]));
  if (bytes === base) return;
  const path = chosen?.path || scopeRoot(map, tag) + studioName('_INFO.json', tag);
  zip.file(path, bytes);
  if (!chosen) selected.push({doc, path});
}

async function studioRuleFullExport(source, dialog) {
  const intent = await studioHandoffIntent(source);
  const root = intent ? studioHandoffRoot(source.map, source.tag) : source.folder || source.tag + '/';
  const files = new Map();
  for (const entry of source.entries) {
    const path = root + studioScenarioArchivePath(entry.name.slice(source.folder.length), source.tag);
    if (files.has(path)) throw Error('剧本文件重名 · ' + path);
    files.set(path, entry);
  }
  const focusPath = root + studioName('_FOCUSES.json', source.tag);
  const mirrorPath = root + 'focuses.json';
  const infoPath = root + studioName('_INFO.json', source.tag);
  const eventPath = root + studioName('events/_E', source.tag);
  const read = async entry => entry instanceof Uint8Array ? entry : new Uint8Array(await entry.async('uint8array'));
  const originalFocus = files.get(focusPath);
  const originalMirror = files.get(mirrorPath);
  let separateFocusFiles = false;
  if (originalFocus && originalMirror) {
    const [focus, mirror] = await Promise.all([read(originalFocus), read(originalMirror)]);
    separateFocusFiles = !sameBytes(focus, mirror);
  }
  for (const doc of provinceProject.docs.values()) {
    if (doc.readOnly || doc.map !== source.map || doc.scenario !== source.tag) continue;
    if (source.synthetic || !doc.original || !sameBytes(doc.bytes, doc.original)) files.set(root + doc.name, doc.bytes);
  }
  for (const [suffix, edited] of [['_FOCUSES.json', editedF], ['events/_E', editedE]]) {
    const doc = studioDoc(suffix);
    if (!doc?.bytes) continue;
    const original = doc.original;
    let changed = edited || source.synthetic;
    if (!changed && original && !sameBytes(original, doc.bytes)) {
      changed = suffix === '_FOCUSES.json'
        ? JSON.stringify(globalPresetData.gameJSON(original)) !== currentJSON()
        : !sameBytes(exportEvent(fileModel(original, schema), true), doc.bytes);
    }
    if (changed) {
      const bytes = suffix === '_FOCUSES.json' ? studioEncoder.encode(focusJSON(F)) : exportEvent(M);
      files.set(root + doc.name, bytes);
    }
  }
  // Keep independent author files and synchronize copies created as mirrors.
  const nativeFocus = files.get(focusPath) || files.get(mirrorPath) || studioDoc('_FOCUSES.json')?.original;
  if (nativeFocus) {
    files.set(focusPath, nativeFocus);
    if (!separateFocusFiles) files.set(mirrorPath, nativeFocus);
  }
  const localRoot = scopeRoot(source.map, source.tag);
  for (const [path, raw] of await projectHost.exportArt(['F','E'])) {
    const destination = path.startsWith(localRoot) ? root + path.slice(localRoot.length) : path;
    if (!(files.get(destination) instanceof Uint8Array)) files.set(destination, new Uint8Array(raw));
  }
  for (const [key,doc] of provinceProject.docs) {
    if (doc.readOnly && key.startsWith('reference:') && studioReferencePath(doc.name) &&
        (!doc.name.startsWith('map/') || doc.name.startsWith('map/' + source.map + '/'))) {
      files.set('assets/' + doc.name, doc.bytes);
    }
  }
  const serializedEvent = files.get(eventPath);
  const originalInfo = files.get(infoPath);
  if (serializedEvent && originalInfo) {
    const [events, info] = await Promise.all([read(serializedEvent), read(originalInfo)]);
    const count = studioNativeEventCount(events);
    files.set(eventPath, events);
    files.set(infoPath, studioSettingsData.patchMetadata(info, new Map([['iEventSize', count]])));
  }
  // 等所有原生分片和元数据确定后再计算恢复清单，交接摘要必须覆盖更新后的清单本身。
  const manifestPath = root + source.tag + '_OWNER_RECOVERY.json';
  const donors = new Map();
  let manifest, updated = false;
  if (files.has(manifestPath)) {
    const raw = await read(files.get(manifestPath));
    manifest = globalPresetData.gameJSON(raw);
    if (manifest.version !== 1 || manifest.tag !== source.tag || !studioHandoffObject(manifest.donorSha256))
      throw Error('归属恢复清单与剧本不匹配 · ' + manifestPath);
    for (const suffix of ['', '_PD', '_A', '_C', '_D', '_INFO.json', '_W']) {
      if (!Object.hasOwn(manifest.donorSha256, source.tag + suffix))
        throw Error('归属恢复清单缺少必需供体 · ' + source.tag + suffix);
    }
    for (const name of Object.keys(manifest.donorSha256)) {
      const path = root + name;
      if (!/^[A-Za-z0-9_.-]+(?:\/[A-Za-z0-9_.-]+)*$/.test(name) ||
          name.split('/').some(part => part === '.' || part === '..') || path === manifestPath)
        throw Error('归属恢复供体路径无效 · ' + name);
      if (!files.has(path)) throw Error('归属恢复清单缺少供体文件 · ' + name);
      donors.set(path, name);
    }
    files.delete(manifestPath);
    files.set(manifestPath, raw);
  }
  let total = 0;
  const zip = new JSZip();
  const checksums = Object.create(null);
  for (const [path, entry] of files) {
    if (!dialog.open) return null;
    const file = path === manifestPath && updated
      ? studioEncoder.encode(JSON.stringify(manifest, null, 2) + '\n') : entry;
    if (path.split('/').some(part => !part || part === '.' || part === '..') || path.includes('\\')) {
      throw Error('剧本文件路径无效 · ' + path);
    }
    const size = file instanceof Uint8Array ? file.length : file._data?.uncompressedSize;
    if (!Number.isSafeInteger(size) || size < 0) throw Error('无法核对剧本文件大小 · ' + path);
    if (size > studioRuleFiles.limits.file)
      throw Error('剧本文件超过 128 MiB，超出 '+(size-studioRuleFiles.limits.file).toLocaleString('zh-CN')+' 字节 · '+path);
    total += size;
    if (total > studioRuleFiles.limits.archive)
      throw Error('完整剧本解压后超过 160 MiB，目前超出 '+(total-studioRuleFiles.limits.archive).toLocaleString('zh-CN')+' 字节 · '+path);
    // ZIP entries are read in the focus iframe and written in the events iframe.
    const bytes = file instanceof Uint8Array ? file : new Uint8Array(await file.async('uint8array'));
    if (bytes.length !== size) throw Error('剧本文件数据长度不符 · ' + path);
    zip.file(path, bytes);
    if (intent || donors.has(path)) {
      const digest = await studioExchangeDigest(bytes);
      if (intent) checksums[path] = digest;
      if (donors.has(path) && manifest.donorSha256[donors.get(path)] !== digest) {
        manifest.donorSha256[donors.get(path)] = digest;
        updated = true;
      }
    }
  }
  if (intent) zip.file(studioHandoffName, JSON.stringify({format:studioHandoffKind,version:1,map:source.map,
    tag:source.tag,intent,files:checksums},null,2));
  return zip.generateAsync({type: 'blob', compression: 'DEFLATE'});
}

async function studioFullScenarioExport(checked = false, options = {}) {
  const scope = options.scope || projectScope;
  if (!checked && projectHost.creatorChecks) {
    options.dialog?.close();
    return projectHost.creatorChecks.open(window, {export:true, target:'full'});
  }
  let dialog = options.dialog;
  if (!dialog) {
    const alreadyOpen = document.querySelector('dialog[data-studio-full-export][open]');
    if (alreadyOpen) return;
    dialog = popupStudio('导出完整剧本 ZIP');
    dialog.dataset.studioFullExport = '';
  }
  const notice = options.notice || el('p', dialog);
  notice.setAttribute('role', 'status');
  try {
    projectHost.creatorChecks?.assertExport(window);
    const source = studioRuleExportFor(scope);
    if (!source) throw Error('完整导出需要本次打开的原始剧本 ZIP');
    if (source.attachmentWarning) el('p', dialog, source.attachmentWarning);
    notice.className = '';
    const kind=studioExportKinds.scenario;
    notice.textContent = '正在生成完整剧本 ZIP…'+studioExportLimitText(kind);
    const blob = await studioRuleFullExport(source, dialog);
    if (blob && dialog.open && scope === projectScope) {
      await globalDeliver(blob, source.tag + '_完整剧本.zip', notice, dialog, kind);
    }
  } catch (error) {
    notice.className = 'error';
    notice.textContent = error.message;
  }
}

function studioScenarioRules(panel) {
  const section = el('details', panel);
  section.dataset.studioApply = '1';
  el('summary', section, '剧本规则文件');
  section.ontoggle = () => {
    if (!section.open) return;
    section.ontoggle = null;
    const scope = projectScope;
    const select = el('select', el('label', section, '剧本规则文件'));
    select.setAttribute('aria-label', '剧本规则文件');
    select.dataset.studioNav = '1';
    for (const [suffix, [title]] of studioRuleFiles.files) {
      el('option', select, title).value = suffix;
    }
    const summary = el('p', section);
    const description = el('small', section);
    const techDetails = el('details', section);
    el('summary', techDetails, '详细信息');
    const techInfo = el('small', techDetails);
    const text = el('textarea', section);
    text.setAttribute('aria-label', '规则文件内容');
    text.rows = window.innerHeight <= 480 ? 6 : 14;
    text.spellcheck = false;
    text.style.cssText = 'display:block;width:100%;margin:8px 0;font-family:monospace';
    const notice = el('p', section);
    notice.setAttribute('role', 'status');
    const drafts = new Map();
    let suffix;
    let original;
    const normalized = value => value.replace(/\r\n?/g, '\n');
    const changed = () => text.value !== normalized(original);
    const report = (message, error = false) => {
      notice.textContent = message;
      notice.className = error ? 'error' : '';
    };
    function checkedBytes() {
      if (scope !== projectScope) throw Error('当前剧本已切换，请重新打开规则文件');
      const source = original.includes('\r\n') ? text.value.replace(/\n/g, '\r\n') : text.value;
      return studioRuleFiles.validate(suffix, source);
    }
    btn(section, '在地图选省号', async () => {
      if (text.disabled) return;
      if (typeof studioCheckGlobalGeometry === 'function') studioCheckGlobalGeometry();
      if (!geometry || !geometry.size) {
        report('尚未载入省份轮廓，请先关联版图包', true);
        return;
      }
      const start = text.selectionStart ?? text.value.length;
      const end = text.selectionEnd ?? start;
      const picked = await projectAPI.pickProvinces?.({ initial: [], multi: true, title: '选择规则省号' });
      if (!picked || !picked.length) return;
      const before = text.value.slice(0, start);
      const after = text.value.slice(end);
      const stack = [];
      let inStr = false, esc = false;
      for (let i = 0; i < before.length; i++) {
        const ch = before[i];
        if (inStr) {
          if (esc) esc = false;
          else if (ch === '\\') esc = true;
          else if (ch === '"') inStr = false;
        } else if (ch === '"') {
          inStr = true;
        } else if (ch === '[' || ch === '{') {
          stack.push(ch);
        } else if (ch === ']' && stack[stack.length - 1] === '[') {
          stack.pop();
        } else if (ch === '}' && stack[stack.length - 1] === '{') {
          stack.pop();
        }
      }
      const inArray = !inStr && stack[stack.length - 1] === '[';
      const listText = picked.join(', ');
      let snippet;
      if (inArray) {
        const prevChar = before.trimEnd().slice(-1);
        const nextChar = after.trimStart().slice(0, 1);
        const prefix = prevChar && prevChar !== '[' && prevChar !== ',' ? ', ' : '';
        const suffix = nextChar && nextChar !== ']' && nextChar !== ',' ? ', ' : '';
        snippet = prefix + listText + suffix;
      } else {
        snippet = '[' + listText + ']';
      }
      text.value = before + snippet + after;
      const pos = start + snippet.length;
      try { text.setSelectionRange(pos, pos); } catch {}
      text.dispatchEvent(new Event('input', { bubbles: true }));
      report('已插入 ' + picked.length + ' 个省号');
    });
    btn(section, '校验规则文件', () => {
      try { checkedBytes(); report('规则文件校验通过'); }
      catch (error) { report(error.message, true); }
    });
    const save = btn(section, '保存规则文件', () => {
      try {
        const bytes = checkedBytes();
        if (studioDoc(suffix)?.bytes && !changed()) return report('规则文件未修改');
        studioSave(suffix, bytes);
        drafts.delete(suffix);
        show();
        report('已保存规则文件');
      } catch (error) { report(error.message, true); }
    });
    const full = btn(section, '导出完整剧本 ZIP', async () => {
      if (full.disabled) return;
      full.disabled = true;
      try {
        if (changed() || drafts.size) throw Error('请先保存规则文件中的草稿');
        await studioFullScenarioExport(false, {scope, dialog: section.closest('dialog'), notice});
      } catch (error) { report(error.message, true); }
      finally { full.disabled = false; }
    });
    function show() {
      const doc = studioDoc(suffix);
      const spec = studioRuleFiles.files.get(suffix);
      summary.textContent = spec[0] + (doc ? '' : ' · 尚未创建');
      description.textContent = spec[1];
      techInfo.textContent = '文件名：' + studioName(suffix, scope.tag) + (spec[2] ? ' · ' + spec[2] : '');
      save.textContent = doc ? '保存规则文件' : '创建规则文件';
      try {
        original = doc ? studioRuleFiles.decode(doc.bytes) : '{}\n';
        text.value = drafts.get(suffix) ?? normalized(original);
        text.disabled = save.disabled = false;
        report('');
      } catch (error) {
        original = '';
        text.value = '';
        text.disabled = save.disabled = true;
        report('无法读取 UTF-8 规则文件 · ' + error.message, true);
      }
    }
    select.onchange = () => {
      if (changed()) drafts.set(suffix, text.value);
      else drafts.delete(suffix);
      suffix = select.value;
      show();
    };
    suffix = select.value;
    show();
  };
}
