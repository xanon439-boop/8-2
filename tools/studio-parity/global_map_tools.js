const globalMapToolData = (() => {
  const encoder = new TextEncoder(), decoder = new TextDecoder();
  const scalesPath = 'data/scales/provinces/';
  function bytesOf(value) {
    return encoder.encode(value);
  }
  function contiguous(map) {
    const ids = [...map.ids].map(Number).sort((a,b) => a-b);
    if (!ids.length || ids.some((id,i) => id !== i)) throw Error('省份编号必须从 0 连续排列');
    return ids;
  }
  async function dataPackage(map) {
    const ids = contiguous(map), parts = new Map();
    for (let start=0; start<ids.length; start+=16) {
      const page = await Promise.all(ids.slice(start,start+16).map(async id =>
        [id,await globalMapTransform(Wire.pack(map.row(id)), 'gzip', true)]));
      for (const [id,bytes] of page) parts.set(id,bytes);
    }
    return globalMapWritePack(parts,true);
  }
  async function scaleValues(root) {
    const bytes = await globalRead(root + '/' + scalesPath + 'Age_of_Civilizations');
    const indexed = bytes ? decoder.decode(bytes).trim().split(';').filter(Boolean) : ['1'];
    if (!indexed.length || indexed.some(scale => !/^\d+$/.test(scale) || +scale < 1 || +scale > 100)) {
      throw Error('原生比例索引损坏');
    }
    return [...new Set(indexed.map(Number))];
  }
  async function scalePack(map, scale, isOcean, draft = new Map()) {
    const root = map.source.root, ids = contiguous(map), parts = new Map();
    const packPath = root + '/' + scalesPath + 'provinces_' + scale + '.pack';
    const existing = await globalRead(packPath);
    const fallback = existing && globalMapReadPack(existing,true).parts;
    for (const id of ids) {
      const path = root + '/' + scalesPath + (isOcean(id) ? 1 : scale) + '/' + id;
      const data = draft.has(path) ? draft.get(path) : await globalRead(path);
      parts.set(id,data || fallback?.get(id) || new Uint8Array());
    }
    if (![...parts.values()].some(part => part.length)) throw Error('缺少所选比例的省份蒙版');
    return globalMapWritePack(parts,false,true);
  }
  function polygon(context, points, x, y, scale) {
    context.beginPath();
    points.forEach(([px,py],i) => context[i ? 'lineTo' : 'moveTo']((px-x)*scale,(py-y)*scale));
    context.closePath();
  }
  function canvasFor(width, height) {
    if (!(width > 0 && height > 0) || width * height > 16000000 || width > 8192 || height > 8192) {
      throw Error('图像尺寸超出工作台可生成范围，请降低打印宽度或使用较小的地图比例');
    }
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext('2d', {willReadFrequently:true});
    if (!context) throw Error('当前设备无法生成该图像');
    return {canvas, context};
  }
  async function rebuildMasks(map, ids, scale, isOcean) {
    const changes = new Map(), root = map.source.root;
    for (const id of ids) {
      const points = map.points(id);
      if (points.length < 3) continue;
      const [left,top,right,bottom] = globalMapBounds(points);
      if (left === right || top === bottom) continue;
      const factor = isOcean(id) ? 1 : scale;
      const data = await globalMapCim(points,factor);
      changes.set(root + '/' + scalesPath + factor + '/' + id,data);
    }
    if (!changes.size) throw Error('所选省份没有可绘制的轮廓');
    const affected = ids.some(isOcean) ? await scaleValues(root) : [scale];
    for (const factor of new Set([...affected,scale])) {
      const path = root + '/' + scalesPath + 'provinces_' + factor + '.pack';
      if (await globalRead(path)) changes.set(path,await scalePack(map,factor,isOcean,changes));
    }
    return changes;
  }
  function seaRoutes(map, isSea) {
    const ids = contiguous(map), seas = new Set(ids.filter(isSea));
    const shore = new Set(ids.filter(id => !seas.has(id) && map.neighbors(id,true).length));
    const adjacent = new Map([...seas].map(id => [id,map.neighbors(id).filter(other => seas.has(other))]));
    const candidates = [...seas].filter(id => map.neighbors(id).some(n => shore.has(n)));
    const startIds = candidates.filter(id => map.neighbors(id).some(n => !shore.has(n)));
    const results = new Map();
    for (const from of startIds) {
      const previous = new Map(), queue = [...adjacent.get(from)];
      for (const next of queue) previous.set(next, from);
      previous.set(from, null);
      for (let i=0; i<queue.length; i++) {
        for (const next of adjacent.get(queue[i])) {
          if (!previous.has(next)) {
            previous.set(next,queue[i]);
            queue.push(next);
          }
        }
      }
      for (const to of startIds) {
        if (to <= from || !previous.has(to) || previous.get(to) === from) continue;
        const route = [];
        for (let step=to; step!==from; step=previous.get(step)) route.unshift(step);
        results.set(map.source.root + '/data/sea_routes/' + from + '_' + to, bytesOf(route.join(',')));
      }
    }
    return results;
  }
  function aoH3Rows(map, document, terrain) {
    if (!Array.isArray(document) || !document.length) throw Error('ProvinceDetails.json 应为包含 pid、tr、gr 的数组');
    if (!terrain.length) throw Error('缺少当前游戏的地形索引');
    const available = new Set(contiguous(map)), seen = new Set();
    let largest = 0;
    for (const row of document) {
      if (!row || !available.has(row.pid) || seen.has(row.pid) || !Number.isInteger(row.tr) || row.tr < 0 || row.tr >= terrain.length ||
          typeof row.gr !== 'number' || !Number.isFinite(Math.fround(row.gr)) || row.gr < 0 || row.gr > 2147483647) {
        throw Error('ProvinceDetails.json 含无效或重复省份、地形或增长率');
      }
      largest = Math.max(largest, Math.trunc(Math.fround(row.gr)));
      seen.add(row.pid);
    }
    if (largest <= 0) throw Error('ProvinceDetails.json 的最大增长率取整后必须大于 0');
    return new Map(document.map(({pid, tr, gr}) => {
      const row = map.row(pid), info = get(row,'provinceInfo');
      const nativePercent = Math.trunc(Math.fround(Math.fround(Math.fround(gr) / largest) * 100));
      set(info,'fGrowthRate',studioSettingsData.raw('F',Math.fround(Math.max(1,nativePercent)/100)));
      set(info,'sTerrainTAG',Wire.str(terrain[tr]));
      return [pid,row];
    }));
  }
  function parseOwners(bytes, count, countryCount) {
    const {root} = Wire.parse(bytes);
    if (root.d.name !== studioSettingsData.packageName + 'Scenario_GameData_Province2')
      throw Error('剧本归属文件类型不符');
    const owners = of(root,'lProvinceOwners').map(row => val(row,'value'));
    if (owners.length !== count || owners.some(owner => !Number.isInteger(owner) || owner < 0 || owner > countryCount))
      throw Error('剧本归属必须与当前地图、省份数和国家槽位一致');
    return owners;
  }
  function borderPlan(tags, capitals, owners) {
    const rows = tags.map((tag,index) => ({tag,index,capital:capitals[index],owned:[]}));
    owners.forEach((slot,id) => { if (slot) rows[slot-1].owned.push(id); });
    return rows.filter(({tag,capital,index,owned}) => tag !== 'ran' && /^[\p{L}\p{N}_-]+$/u.test(tag) &&
      owned.length && owners[capital] === index + 1);
  }
  function borderObject(old, country) {
    const m = studioSettingsData;
    const typeName = m.packageName + 'PreDefined_Borders_GameData';
    const rowName = m.packageName + 'PreDefined_Borders_Data_GameData';
    const graph = old ? Wire.parse(old) : {descs:new Map()};
    const type = m.descriptor(graph,typeName,'0000000000000000',[['L','lData','java.util.List']]);
    const rowType = m.descriptor(graph,rowName,'0000000000000000',
      [['I','iCapitalProvinceID'],['L','lProvinces','java.util.List']]);
    if (graph.root && graph.root.d.name !== typeName) throw Error('预制边界的 Java 数据类型错误');
    const root = graph.root || Wire.instantiate(type);
    const rows = graph.root ? of(root,'lData') : [];
    const owned = new Set(country.owned);
    if (rows.some(row => {
      const ids = of(row,'lProvinces').map(province => val(province,'value'));
      return ids.length === owned.size && ids.every(id => owned.has(id));
    })) return null;
    const row = Wire.instantiate(rowType);
    set(row,'iCapitalProvinceID',m.raw('I',country.capital));
    set(row,'lProvinces',m.arrayList(graph,country.owned.map(id => m.boxed(graph,'I',id))));
    set(root,'lData',m.arrayList(graph,[...rows,row]));
    return Wire.pack(root);
  }
  async function scenarioDerived(map, tags, capitals, owners, suggestions, borders) {
    const changes = new Map(), {root} = map.source;
    for (const country of borderPlan(tags,capitals,owners)) {
      if (suggestions) {
        const path = root + '/suggested_owners/' + country.capital;
        const existing = changes.get(path) || await globalRead(path);
        const slots = existing ? decoder.decode(existing).split(';').filter(Boolean) : [];
        if (!slots.includes(country.tag)) changes.set(path,bytesOf([...slots,country.tag].join(';')+';'));
      }
      if (borders) {
        const path = root + '/data/predefined_borders/' + country.tag;
        const bytes = borderObject(changes.get(path) || await globalRead(path),country);
        if (bytes) changes.set(path,bytes);
      }
    }
    return changes;
  }
  async function zipMap(root) {
    const readPacked = await studioZip.packedWriter(studioGlobal.archive);
    async function* entries() {
      for (const path of globalFiles(root + '/')) {
        const name = 'assets/' + path;
        const existing = studioGlobal.visible?.get(path);
        if (existing && !studioGlobal.edits.has(path)) {
          yield {...existing,name,data:await readPacked(existing)};
        } else {
          yield await studioZip.replacement(name,await globalRead(path),false);
        }
      }
    }
    return studioZip.write(entries(),false);
  }
  return {contiguous,dataPackage,scaleValues,scalePack,rebuildMasks,
    polygon,canvasFor,seaRoutes,aoH3Rows,parseOwners,borderPlan,
    borderObject,scenarioDerived,zipMap};
})();

async function globalMapTools(panel, section) {
  if (section !== '地图工具') return;
  const dialog = panel.closest('dialog');
  const d = globalMapToolData, decoder = new TextDecoder('utf-8',{fatal:true});
  const helpUrl = 'http://www.ageofcivilizationsgame.com/map_editor.html';
  const help = el('fieldset',panel);
  el('legend',help,'原版地图制作');
  const address = input(help,'原版地图制作地址',helpUrl,null);
  address.readOnly = true;
  const link = el('a',help,'在浏览器打开地图制作页面');
  link.href = helpUrl;
  link.target = '_blank';
  link.rel = 'noopener noreferrer';
  link.onclick = event => {
    const bridge = parent.ScenarioDocuments;
    if (!bridge) return;
    event.preventDefault();
    if (typeof bridge.openMapEditorHelp === 'function') bridge.openMapEditorHelp();
    else address.select();
  };
  const copyStatus = el('output',help);
  copyStatus.setAttribute('aria-live','polite');
  btn(help,'复制地图制作地址',() => {
    address.focus();
    address.select();
    let copied = false;
    try { copied = document.execCommand('copy'); } catch (error) {
      if (error.name !== 'NotAllowedError' && error.name !== 'SecurityError') throw error;
    }
    copyStatus.textContent = copied ? '已复制地图制作地址' : '地址已选中，可长按复制';
  });
  const sources = globalMapSources();
  if (!sources.length) {
    el('p',panel,'载入完整游戏 APK 或全局资源 ZIP 后可以使用离线地图工具。');
    return;
  }
  const picker = select(panel,'地图',sources.map((source,index) =>
    [index,source.root + ' · ' + (source.path?.split('/').at(-1) || '散装省份')]));
  const actions = el('div',panel), notice = el('output',panel);
  notice.setAttribute('role','status');
  let busy = false, sequence = 0, cached;

  function group(title) {
    const fieldset = el('fieldset',actions);
    el('legend',fieldset,title);
    return fieldset;
  }

  function action(container,label,fn,reload = false) {
    return btn(container,label,async () => {
      if (busy) return;
      busy = true;
      picker.disabled = true;
      notice.textContent = '正在处理…';
      try {
        const revision = studioGlobal.token;
        const source = sources[Number(picker.value)];
        const map = !reload && cached?.source === source && cached.revision === revision
          ? cached.map : await globalMapOpen(source);
        const check = () => {
          if (revision !== studioGlobal.token) throw Error('全局资源已更改，请再次执行');
        };
        check();
        cached = {source,map,revision};
        await fn(map,check);
      } catch (error) {
        notice.textContent = error.message;
      } finally {
        busy = false;
        picker.disabled = false;
      }
    });
  }

  async function save(changes,check) {
    check();
    const changed = changes.size && await globalWriteMany(changes);
    if (changed) {
      const {root} = cached.source;
      if ([...changes.keys()].some(path => path.startsWith(root+'/data/provinces/') || path.endsWith('.dat'))) {
        cached = undefined;
      } else cached.revision = studioGlobal.token;
    }
    notice.textContent = changed ? '已应用全局资源 · '+changes.size+' 个文件' : '没有需要应用的改动';
  }

  function integer(field,min,max) {
    const value = Number(field.value);
    if (!field.value.trim() || !Number.isInteger(value) || value<min || value>max) throw Error('数值须为 '+min+'–'+max+' 的整数');
    return value;
  }

  async function isOcean(map) {
    const raw = await globalRead(map.source.root + '/config.json');
    let id = -1;
    if (raw) {
      const data = globalPresetData.gameJSON(raw);
      const matching = data.Map?.find(row => row.MapName === map.source.tag) || data.Map?.[0];
      if (matching?.ContinentsPackage) {
        const path = 'map/data/continents/packges/' + matching.ContinentsPackage;
        const index = await globalRead(path);
        if (index) id = of(Wire.parse(index).root,'lContinentsTags').findIndex(row => row.s === '1486419009922xximucak');
      }
    }
    return province => id === -1 ? map.attributes(province).sea : map.attributes(province).continent === id;
  }

  function scenarioChoices(source) {
    const choices = [];
    const main = studioDoc(''), owners = studioDoc('_PD'), mapTag = source.root.split('/').at(-1);
    if (main?.bytes && owners?.bytes && main.map === mapTag && owners.map === mapTag &&
        main.scenario === owners.scenario) choices.push(['draft','当前剧本草稿 · '+main.scenario]);
    const prefix = globalArchiveName(source.root + '/scenarios/');
    if (prefix === null) return choices;
    for (const name of studioGlobal.archive.entries.keys()) {
      if (!name.startsWith(prefix)) continue;
      const [tag,file,...rest] = name.slice(prefix.length).split('/');
      if (!rest.length && tag && file === tag && studioGlobal.archive.entries.has(name+'_PD')) {
        choices.push([name,'资源包 · '+tag]);
      }
    }
    return choices;
  }

  async function scenario(map, selection) {
    let main, owners;
    if (selection === 'draft') {
      if (!scenarioChoices(map.source).some(([key])=>key==='draft')) throw Error('当前剧本草稿与地图不匹配');
      main = studioDoc('').bytes;
      owners = studioDoc('_PD').bytes;
    } else if (selection) {
      const archive = studioGlobal.archive;
      const entry = archive.entries.get(selection), ownerEntry = archive.entries.get(selection+'_PD');
      if (!entry || !ownerEntry) throw Error('找不到所选剧本的主档和归属分片');
      [main,owners] = await Promise.all([studioZip.read(archive,entry),studioZip.read(archive,ownerEntry)]);
    } else {
      throw Error('请从当前地图的资源包载入剧本主档与归属，或先打开匹配地图的剧本草稿');
    }
    const graph = Wire.parse(main);
    if (graph.root.d.name !== studioSettingsData.packageName + 'Scenario_GameData') throw Error('剧本主档类型不符');
    const tags = studioSettingsData.countries(graph);
    const capitals = of(graph.root,'lCivsCapitals').map(row=>val(row,'value'));
    if (tags.length !== capitals.length) throw Error('剧本国家与首都槽位不一致');
    return {tags,capitals,owners:d.parseOwners(owners,map.ids.length,tags.length)};
  }

  async function showTools() {
    const token = ++sequence, source = sources[Number(picker.value)];
    actions.replaceChildren();
    const packages = group('地图包与比例');
    const choices = await d.scaleValues(source.root);
    if (token !== sequence) return;
    const scaleField = select(packages,'游戏比例',choices.map(value => [value,'×'+value]));
    const scopeField = input(packages,'重建省份编号（留空应用全部）','',null,'area');
    action(packages,'生成省份数据包',async (map,check) => {
      const path = map.source.path || map.source.root + '/data/' + map.source.tag + '.dat';
      const bytes = await d.dataPackage(map);
      await save(new Map([[path,bytes]]),check);
    });
    action(packages,'生成该比例贴图包',async (map,check) => {
      const factor = Number(scaleField.value);
      const bytes = await d.scalePack(map,factor,await isOcean(map));
      const path = map.source.root + '/data/scales/provinces/provinces_'+factor+'.pack';
      await save(new Map([[path,bytes]]),check);
    });
    action(packages,'重建省份背景遮罩',async (map,check) => {
      const nominated = globalMapNumberList(scopeField.value);
      const ids = nominated.length ? nominated : map.ids;
      if (ids.some(id=>!map.ids.includes(id))) throw Error('重建范围包含不存在的省份');
      await save(await d.rebuildMasks(map,ids,Number(scaleField.value),await isOcean(map)),check);
    });
    action(packages,'导出地图全局资源 ZIP',async (map,check) => {
      const kind=studioExportKinds.rebuiltResources;
      notice.textContent='正在整理地图资源'+studioExportLimitText(kind);
      const blob = await d.zipMap(map.source.root);
      check();
      await globalDeliver(blob,map.source.tag+'-global-resources.zip',notice,dialog,kind);
    });
    el('small',packages,'要随原资源包保留剧本，请使用「资源与修改」里的「导出重打包资源」。');

    const generated = group('海路、预制边界与建议文明');
    const scenarioField = select(generated,'地图剧本',[['','选择剧本'],...scenarioChoices(source)]);
    action(generated,'自动生成海路',async (map,check) =>
      save(d.seaRoutes(map,id=>map.attributes(id).sea),check));
    function generate(suggestions,borders) {
      return async (map,check) => {
        const data = await scenario(map,scenarioField.value);
        await save(await d.scenarioDerived(map,data.tags,data.capitals,data.owners,suggestions,borders),check);
      };
    }
    action(generated,'生成预制边界',generate(false,true));
    action(generated,'生成建议文明',generate(true,false));

    const print = group('地图预览与打印');
    const printWidth = input(print,'打印宽度（像素）','1600',null,'number');
    const preview = el('div',print);
    async function drawing(map) {
      const width = integer(printWidth,160,4096);
      const points = map.ids.map(id => map.points(id));
      const bounds = [Infinity,Infinity,-Infinity,-Infinity];
      for (const polygon of points) {
        if (polygon.length<3) continue;
        const [l,t,r,b] = globalMapBounds(polygon);
        bounds[0] = Math.min(bounds[0],l);
        bounds[1] = Math.min(bounds[1],t);
        bounds[2] = Math.max(bounds[2],r);
        bounds[3] = Math.max(bounds[3],b);
      }
      const factor = width/(bounds[2]-bounds[0]);
      const {canvas,context} = d.canvasFor(width,Math.ceil((bounds[3]-bounds[1])*factor));
      const ownership = scenarioField.value ? (await scenario(map,scenarioField.value)).owners : null;
      context.fillStyle = '#c4d8e2';
      context.fillRect(0,0,canvas.width,canvas.height);
      context.lineWidth = .6;
      context.strokeStyle = '#4b5659';
      map.ids.forEach((id,index) => {
        if (points[index].length<3) return;
        const owner = ownership?.[id];
        context.fillStyle = map.attributes(id).sea ? '#c4d8e2'
          : owner ? 'hsl('+((owner*137.5)%360)+' 34% 63%)' : '#e9e3ce';
        d.polygon(context,points[index],bounds[0],bounds[1],factor);
        context.fill();
        context.stroke();
      });
      return canvas;
    }
    action(print,'生成地图预览',async (map,check) => {
      const canvas = await drawing(map);
      check();
      canvas.style.width = '100%';
      canvas.setAttribute('aria-label','地图预览');
      preview.replaceChildren(canvas);
      notice.textContent = canvas.width+' × '+canvas.height+' 像素';
    });
    action(print,'保存地图 PNG',async (map,check) => {
      const kind=studioExportKinds.mapImage;
      notice.textContent='正在生成地图 PNG'+studioExportLimitText(kind);
      const canvas = await drawing(map);
      const image = await new Promise(resolve=>canvas.toBlob(resolve,'image/png'));
      if (!image) throw Error('地图 PNG 生成失败');
      check();
      await globalDeliver(image,map.source.tag+'-map.png',notice,dialog,kind);
    });

    const convert = group('数据刷新与 AoH3 转换');
    const file = input(convert,'AoH3 ProvinceDetails.json（可选，默认读取地图目录）','',null,'file');
    file.accept = '.json,application/json';
    action(convert,'转换 AoH3 地形与增长数据',async (map,check) => {
      const selected = file.files?.[0];
      const sourceBytes = selected ? new Uint8Array(await selected.arrayBuffer())
        : await globalRead(map.source.root+'/ProvinceDetails.json');
      const index = await globalRead('game/terrain_types/Age_of_Civilizations');
      if (!sourceBytes) throw Error('缺少 AoH3 ProvinceDetails.json');
      if (!index) throw Error('缺少当前游戏的地形索引');
      const names = decoder.decode(index).trim().split(';').filter(Boolean);
      if (!names.length) throw Error('当前游戏的地形索引为空');
      const rows = d.aoH3Rows(map,JSON.parse(decoder.decode(sourceBytes)),['',...names]);
      check();
      const changed = await map.commit(rows);
      if (changed) cached.revision = studioGlobal.token;
      notice.textContent = changed ? '已应用 AoH3 地形与增长数据 · '+rows.size+' 省' : '没有需要应用的改动';
    });
    action(convert,'重新读取当前地图数据',async (map,check) => {
      check();
      preview.replaceChildren();
      notice.textContent = '已重新读取 · '+map.ids.length+' 省';
    },true);
  }

  picker.onchange = () => showTools().catch(error=>{notice.textContent=error.message;});
  await showTools();
}
