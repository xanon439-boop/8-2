let geometry = new Map(), geometryRevision = 0;

function clearGeometry() {
  geometry = new Map();
  geometryRevision++;
}

function outlines(bytes, name, into, ids) {
  const root = Wire.parse(bytes).root;
  function shape(o, id) {
    if (ids.has(id)) fail('省份轮廓编号重复 · ' + id);
    ids.add(id);
    if (!o) return;
    const positions = key => of(o,key).map(value => {
      const part = value.parts.at(-1);
      return primitive(part.vals.value,part.d.fields.find(field=>field.name==='value').k);
    });
    const xs = positions('lPointsX'), ys = positions('lPointsY');
    if (xs.length < 3 || xs.length !== ys.length) return;
    into.set(id,{id,points:xs.map((x,i)=>[x,ys[i]]),minX:Math.min(...xs),maxX:Math.max(...xs),minY:Math.min(...ys),maxY:Math.max(...ys)});
  }
  if (classId(root)==='Provinces_PackageData') of(root,'lProvincesData').forEach(shape);
  else if (classId(root)==='Province_GameData2' && /^\d+$/.test(name)) shape(root,Number(name));
  else fail('请选择地图省份轮廓包或以省份编号命名的文件');
}

async function readShapes(fileInput) {
  const all = [...fileInput.files];
  if (!all.length) return;
  const revision = geometryRevision, scope = projectScope;
  const owners = provinceProject.docs.get('Scenario_GameData_Province2');
  if (!scope?.map || !owners || owners.scenario !== scope.tag || owners.map !== scope.map)
    fail('缺少可核对轮廓的剧本地图和 _PD；可继续输入省份编号。');
  const count = of(Wire.parse(owners.bytes).root,'lProvinceOwners').length;
  const mapOf = path => path.match(/(?:^|\/)map\/([^/]+)\//)?.[1];
  const result = new Map(), ids = new Set();
  let names;
  for (const file of all) {
    const bytes = new Uint8Array(await readPicked(file,false));
    if (bytes[0] === 80 && bytes[1] === 75) {
      const zip = await JSZip.loadAsync(bytes);
      const entries = Object.values(zip.files).filter(e=>!e.dir);
      const shapes = entries.filter(e=>/(?:^|\/)data\/provinces\/\d+$|^\d+$/.test(e.name));
      const selected = shapes.filter(e=>mapOf(e.name) === scope.map);
      if (!selected.length && shapes.some(e=>mapOf(e.name)))
        fail('地图不匹配，请载入 '+scope.map+' 的轮廓。');
      const usable = selected.length ? selected : shapes.filter(e=>!mapOf(e.name));
      if (!usable.length) fail('ZIP 中没有 data/provinces/编号 文件；分卷地图请先解压。');
      for (const item of usable)
        outlines(await item.async('uint8array'),item.name.split('/').pop(),result,ids);
      const table = entries.find(e=>cleanArtPath(e.name)==='map/'+scope.map+'/province_names/names');
      if (table) names = (await table.async('string')).split(/\r?\n/);
    } else outlines(bytes,file.name,result,ids);
  }
  if (ids.size !== count || [...ids].some(id=>id<0 || id>=count))
    fail('轮廓编号无法核对，剧本有 '+count+' 个省份，载入 '+ids.size+' 个。请载入同版本完整轮廓，或输入省份编号。');
  if (!result.size) fail('未读到省份轮廓');
  if (revision !== geometryRevision || scope !== projectScope) fail('剧本已切换，请重新载入轮廓。');
  if (names) projectHost.loadNames('map/'+scope.map+'/province_names/names',names);
  geometry = result;
  return result.size;
}
