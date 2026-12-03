// Scenario coordinates are independent of the event document and participate in draft storage.
let projectScope = null;

function scopeOfPath(path, kind) {
  const match = /(?:^|\/)(?:map\/([^/]+)\/)?scenarios\/([^/]+)\/(.+)$/.exec(path || '');
  if (!match) return null;
  const [, map, tag, tail] = match;
  if (!safePart(tag) || (map && !safePart(map))) fail('地图或剧本目录名无效 · ' + path);
  if (kind === 'F' && tail !== tag + '_FOCUSES.json') return null;
  return {map: map || '', tag};
}

function scopeRoot(map, tag) {
  return 'assets/map/' + map + '/scenarios/' + tag + '/';
}

function focusName(scope) {
  return scope ? scope.tag + '_FOCUSES.json' : 'focuses.json';
}

function selectFocus(entries, folder, tag, scope) {
  const at = path => entries.find(entry => entry.name === path);
  const pairs = tag && [at(folder + tag + '_FOCUSES.json'), at(folder + tag + '_CONTENT.json')];
  const [canonical, manifest] = pairs || [];
  const fallback = (scope && (at(folder + 'focuses.json') || at(folder + 'focus.json')))
    || at('assets/frontline/focuses.json') || at('frontline/focuses.json')
    || at('assets/frontline/focus.json') || at('frontline/focus.json')
    || at('focuses.json') || at('focus.json');
  const nested = entries.filter(entry => /(?:^|\/)focus(?:es)?\.json$/i.test(entry.name)
    && !/(?:^|\/)scenarios\//i.test(entry.name));
  if (!canonical && !fallback && nested.length>1)
    fail('包里有多份共享国策文件，请保留项目要使用的一份。');
  return {canonical, manifest, fallback: fallback || nested[0]};
}

function jsonDocument(data) {
  return JSON.parse(new TextDecoder().decode(data).replace(/^\uFEFF/, '').replace(/^[ \t]*\/\/[^\r\n]*/gm, ''));
}

async function scopedFocus(files, read) {
  const {canonical, manifest, fallback} = files;
  if (manifest) {
    let declaration;
    try {
      declaration = jsonDocument(await read(manifest));
      if (!jsonObject(declaration)) fail('内容清单根节点必须是对象');
      if (Object.hasOwn(declaration, 'focuses') && typeof declaration.focuses !== 'boolean')
        fail('focuses 必须为布尔值');
    } catch (error) {
      fail(manifest.name + ' · ' + error.message);
    }
    // Legacy aliases are accepted when reading an old ZIP in the original 1.11.
    // A package declaring canonical authority must carry its canonical document.
    if (declaration.focuses && !canonical)
      fail(manifest.name + ' · 缺少声明的剧本国策文件');
  }
  const entry = canonical || fallback;
  if (!entry) return {entry, raw: null, doc: {trees: {}}};
  try {
    const raw = await read(entry), doc = jsonDocument(raw);
    baseChecks(doc);
    return {entry, raw, doc};
  } catch (error) {
    fail(entry.name + ' · ' + error.message);
  }
}

function hasScenarioPreviewIcon(doc) {
  return Object.values(doc.trees).some(tree => Array.isArray(tree) && tree.some(node =>
    /(?:^|\/)scenario\/preview\.png(?:#\d+)?$/.test(node.image || '')));
}

function restoreProjectScope(state) {
  return Object.hasOwn(state, 'scope') ? state.scope : scopeOfPath(state.path);
}

function importFocusScope(file) {
  const source = scopeOfPath(file.studioPath, 'F');
  if (source && projectScope && (source.tag !== projectScope.tag
      || (source.map && projectScope.map && source.map !== projectScope.map)))
    fail('国策文件属于另一剧本，请用顶部「打开剧本」切换项目 · ' + file.studioPath);
  const tag = /^(.*)_FOCUSES\.json$/.exec(file.name)?.[1];
  if (tag && (!safePart(tag) || (projectScope && tag !== projectScope.tag)))
    fail('国策文件名和当前剧本不符 · ' + file.name);
  if (source || (!projectScope && tag)) projectScope = source || {map: '', tag};
  return projectScope ? focusName(projectScope) : file.name;
}

// Saving or verifying a ZIP does not confirm that the running game imported it.
let baselineKinds = {};

function zipBaselines(project, entry, event) {
  if (!project.map) return {};
  const {folder, tag, docs} = project;
  const fullProject = !!(docs[''] && docs._PD);
  return {
    F: entry?.name === folder + focusName({tag}) ? 'original' : fullProject ? 'new' : undefined,
    E: event?.name === folder + 'events/' + tag + '_E' ? 'original' : !event && fullProject ? 'new' : undefined
  };
}

async function addBaselines(zip, selected, map, tag) {
  if (!globalThis.crypto?.subtle) return;
  const baselines = selected.map(({k,path,doc}) => {
    const model = k === 'E' ? M : F;
    const raw = doc ? doc.original : baselineKinds[k] === 'original' ? originals.get(model) : null;
    const isNew = baselineKinds[k] === 'new' || (!projectScope && k && model && !originals.has(model));
    return {path,raw,isNew};
  });
  const files = {};
  for (const {path,raw,isNew} of baselines) {
    if (raw) {
      const bytes = new Uint8Array(await crypto.subtle.digest('SHA-256',raw));
      files[path] = Array.from(bytes, byte=>byte.toString(16).padStart(2,'0')).join('');
    } else if (isNew) files[path] = null;
  }
  if (Object.keys(files).length) zip.file('studio-base.json',JSON.stringify({version:1,map,tag,files},null,2));
}

function checkProjectScope(source, tag) {
  if (projectScope && (tag && tag !== projectScope.tag
      || source?.map && projectScope.map && source.map !== projectScope.map))
    fail('文件属于另一剧本，请使用顶部「打开剧本 ZIP」切换项目。');
}

function importedEventName(file) {
  const source = scopeOfPath(file.studioPath);
  const tag = file.name.replace(/_E$/i,'');
  checkProjectScope(source,tag);
  if (source && !projectScope) projectScope = source;
  return file.name;
}
