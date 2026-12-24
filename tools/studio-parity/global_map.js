const globalMapNormalField='lNeighboringProvinces';
const globalMapSeaField='lNeighboringSeaProvinces';
const globalMapText=new TextDecoder('utf-8',{fatal:true});
const globalMapEncoder=new TextEncoder();

function globalMapSources(workspace=studioGlobal) {
  const files=globalFiles('map/',workspace);
  const packages=[], folders=new Set();
  for (const path of files) {
    const binary=/^(map\/[^/]+)\/data\/([^/]+)\.dat$/.exec(path);
    if (binary) packages.push({root:binary[1],tag:binary[2],path});
    const row=/^(map\/[^/]+)\/data\/provinces\/\d+$/.exec(path);
    if (row) folders.add(row[1]);
  }
  for (const root of folders)
    if (!packages.some(source=>source.root===root))
      packages.push({root,tag:root.split('/').at(-1),path:null});
  return packages.sort((a,b)=>a.root.localeCompare(b.root)||a.tag.localeCompare(b.tag));
}

function globalMapHas(row,key) {
  return !!row?.parts?.some(part=>Object.hasOwn(part.vals,key));
}

function globalMapNumber(node,key='value') {
  const part=node.parts.find(part=>Object.hasOwn(part.vals,key));
  const field=part.d.fields.find(field=>field.name===key);
  return primitive(part.vals[key],field.k);
}

function globalMapValues(row,key) {
  return globalMapHas(row,key)&&get(row,key)?of(row,key).map(node=>globalMapNumber(node)): [];
}

function globalMapRecord(bytes,type) {
  const result=Wire.parse(bytes);
  if (classId(result.root)!==type) fail('文件类型不符，应为 '+type);
  return result;
}

function globalMapDescriptor(name,fields,uid=0n,sup=null,flags=2) {
  const data=new Uint8Array(8);
  new DataView(data.buffer).setBigInt64(0,uid);
  return {t:114,name,uid:data,flags,ann:[],sup,
    fields:fields.map(([k,name,signature])=>({k,name,sig:signature?str(signature):null}))};
}

const globalMapJavaNumber=globalMapDescriptor('java.lang.Number',[],-8742448824652078965n);
const globalMapJavaShort=globalMapDescriptor('java.lang.Short',[['S','value']],7515723908773894738n,globalMapJavaNumber);
const globalMapJavaInt=globalMapDescriptor('java.lang.Integer',[['I','value']],1360826667806852920n,globalMapJavaNumber);
const globalMapJavaList=globalMapDescriptor('java.util.ArrayList',[['I','size']],8683452581122892189n,null,3);
const globalMapJavaBorder=globalMapDescriptor(P+'Province_Border_GameData',[
  ['I','withProvinceID'],['L','lPointsX','Ljava/util/List;'],['L','lPointsY','Ljava/util/List;'],
]);

function globalMapList(entries) {
  const result=Wire.instantiate(globalMapJavaList);
  result.parts[0].ann=[{t:119,b:number('I',0)}];
  items(result,entries);
  return result;
}

function globalMapBox(value,short) {
  const row=Wire.instantiate(short?globalMapJavaShort:globalMapJavaInt);
  let data=number('I',value);
  if (short) data=data.subarray(2);
  set(row,'value',data);
  return row;
}

function globalMapWriteValues(row,key,values) {
  const prior=get(row,key);
  if (prior) items(prior,values);
  else set(row,key,globalMapList(values));
}

function globalMapCoordinates(row) {
  const xs=globalMapValues(row,'lPointsX'), ys=globalMapValues(row,'lPointsY');
  if (xs.length!==ys.length) fail('省界横纵坐标数量不一致。');
  return xs.map((x,i)=>[x,ys[i]]);
}

function globalMapBounds(points) {
  const result=[Infinity,Infinity,-Infinity,-Infinity];
  for (const [x,y] of points) {
    result[0]=Math.min(result[0],x);result[2]=Math.max(result[2],x);
    result[1]=Math.min(result[1],y);result[3]=Math.max(result[3],y);
  }
  return result;
}

function globalMapWritePoints(row,points) {
  if (points.length<3 || points.length>16384 ||
      points.some(point=>point.length!==2||point.some(value=>!Number.isInteger(value)||value<-32768||value>32767)))
    fail('省界需有 3 至 16384 个有效顶点，坐标为有符号 16 位整数。');
  const area=points.reduce((sum,[x,y],i)=>{
    const [a,b]=points[(i+1)%points.length];
    return sum+x*b-y*a;
  },0);
  if (area===0) fail('省界面积不能为零。');
  globalMapWriteValues(row,'lPointsX',points.map(point=>globalMapBox(point[0],true)));
  globalMapWriteValues(row,'lPointsY',points.map(point=>globalMapBox(point[1],true)));
}

async function globalMapTransform(bytes,format,encode=false) {
  const Constructor=encode?globalThis.CompressionStream:globalThis.DecompressionStream;
  if (!Constructor) fail('请更新浏览器或 Android WebView 以读取压缩地图。');
  const reader=new Blob([bytes]).stream().pipeThrough(new Constructor(format)).getReader();
  const chunks=[];
  let size=0;
  try {
    while(true) {
      const {done,value}=await reader.read();
      if (done) break;
      size+=value.length;
      if (size>128*1024*1024) fail('地图单项解压后超出容量。');
      chunks.push(value);
    }
  } finally {await reader.cancel()}
  const data=new Uint8Array(size);
  let offset=0;
  for(const part of chunks) {data.set(part,offset);offset+=part.length}
  return data;
}

function globalMapReadPack(bytes,texture=false) {
  const view=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
  if (bytes.length<(texture?4:5)) fail('地图分包头不完整。');
  const count=view.getInt32(0), gzip=!texture&&bytes[4]===1;
  if (count<1 || count>32768 || !texture&&bytes[4]>1) fail('地图分包省份数量或压缩标志无效。');
  const parts=new Map();
  let cursor=texture?4:5;
  for (let index=0;index<count;index++) {
    if (cursor+(texture?8:4)>bytes.length) fail('地图分包提前结束。');
    const id=texture?view.getInt32(cursor):index;
    if (texture) cursor+=4;
    const length=view.getInt32(cursor);cursor+=4;
    if (id<0||id>32767||parts.has(id)||length<(texture?0:1)||cursor+length>bytes.length)
      fail('地图分包记录无效 · 省份 '+id);
    parts.set(id,bytes.subarray(cursor,cursor+length));cursor+=length;
  }
  if (cursor!==bytes.length) fail('地图分包包含多余数据。');
  return {parts,gzip};
}

function globalMapWritePack(parts,gzip=false,texture=false) {
  const header=texture?4:5, stride=texture?8:4;
  const total=[...parts.values()].reduce((sum,data)=>sum+stride+data.length,header);
  const bytes=new Uint8Array(total),view=new DataView(bytes.buffer);
  view.setInt32(0,parts.size);
  if (!texture) bytes[4]=gzip?1:0;
  let cursor=header;
  for (const [id,data] of parts) {
    if (texture) {view.setInt32(cursor,id);cursor+=4}
    view.setInt32(cursor,data.length);cursor+=4;
    bytes.set(data,cursor);cursor+=data.length;
  }
  return bytes;
}

function globalMapInfo(row) {
  const info=get(row,'provinceInfo');
  if (!info || classId(info)!=='Province_Info_GameData3') fail('省份缺少原版基本信息。');
  return info;
}

function globalMapAttrs(row) {
  const info=globalMapInfo(row),port=val(row,'iLevelOfPort');
  return {
    sea:port< -1,port,portX:val(row,'iPort_ShiftX'),portY:val(row,'iPort_ShiftY'),
    armyX:val(info,'iShiftX'),armyY:val(info,'iShiftY'),continent:val(info,'iContinentID'),
    region:val(info,'iRegionID'),terrain:optionalField(info,'sTerrainTAG'),growth:globalMapNumber(info,'fGrowthRate'),
  };
}

function globalMapNumberList(raw) {
  const trimmed=raw.trim();
  if (!trimmed) return [];
  return [...new Set(trimmed.split(/[,，、;；\s]+/).filter(Boolean).map(value=>{
    if (!/^\d+$/.test(value)||!Number.isSafeInteger(Number(value))) fail('省份编号须为非负整数。');
    return Number(value);
  }))];
}

function globalMapNeighbor(row,id,adding,water) {
  const field=water?globalMapSeaField:globalMapNormalField;
  const values=globalMapValues(row,field);
  if (values.includes(id)===adding) return false;
  globalMapWriteValues(row,field,(adding?[...values,id]:values.filter(value=>value!==id))
    .map(value=>globalMapBox(value,true)));
  return true;
}

function globalMapLinkRows(aId,a,bId,b,adding) {
  if (aId===bId) fail('省份不能与自身连接。');
  const one=globalMapAttrs(a),two=globalMapAttrs(b);
  for (const [row,target,from,to] of [[a,bId,one,two],[b,aId,two,one]]) {
    const water=!from.sea&&to.sea;
    globalMapNeighbor(row,target,adding,water);
    globalMapNeighbor(row,target,false,!water);
    if (!from.sea) {
      const coastal=globalMapValues(row,globalMapSeaField).length>0;
      if (coastal&&from.port<0) int(row,'iLevelOfPort',0);
      if (!coastal&&from.port>=0) int(row,'iLevelOfPort',-1);
    }
  }
}

function globalMapSegments(selected,shapes) {
  const groups=new Map();
  const gcd=(a,b)=>b?gcd(b,a%b):a;
  function collect(id,points,first) {
    for (let i=0;i<points.length;i++) {
    const [x,y]=points[i],[a,b]=points[(i+1)%points.length];
    let dx=a-x,dy=b-y;
    if (!dx&&!dy) continue;
    const q=gcd(Math.abs(dx),Math.abs(dy));
    dx/=q;dy/=q;
    if (dx<0||!dx&&dy<0) {dx=-dx;dy=-dy}
    const position=dx*x+dy*y,end=dx*a+dy*b;
    const key=[dx,dy,dx*y-dy*x].join(':');
    if (!groups.has(key)) {
      if (!first) continue;
      groups.set(key,[]);
    }
    groups.get(key).push({id,start:Math.min(position,end),end:Math.max(position,end),
      points:position<end?[[x,y],[a,b]]:[[a,b],[x,y]]});
  }
  }
  for (const id of selected) collect(id,shapes.get(id),true);
  for (const [id,points] of shapes) if(!selected.has(id)) collect(id,points,false);
  const relations=new Map();
  for (const entries of groups.values()) {
    if (entries.length<2||!entries.some(item=>selected.has(item.id))) continue;
    entries.sort((a,b)=>a.start-b.start||a.end-b.end);
    for (let i=0;i<entries.length;i++) {
      const first=entries[i];
      for (let j=i+1;j<entries.length&&entries[j].start<first.end;j++) {
        const second=entries[j];
        if (first.id===second.id||!selected.has(first.id)&&!selected.has(second.id)) continue;
        const a=Math.min(first.id,second.id),b=Math.max(first.id,second.id),key=a+':'+b;
        if (!relations.has(key)) relations.set(key,{a,b,lines:[]});
        const end=first.end<second.end?first.points[1]:second.points[1];
        relations.get(key).lines.push([second.points[0],end]);
      }
    }
  }
  return relations;
}

function globalMapBorder(root,id,segments) {
  const field='lProvinceBorder';
  const previous=get(root,field);const records=previous?of(root,field):[];
  const keep=records.filter(row=>val(row,'withProvinceID')!==id);
  const descriptor=records[0]?.d||globalMapJavaBorder;
  for (const segment of segments) {
    const record=Wire.instantiate(descriptor);int(record,'withProvinceID',id);
    set(record,'lPointsX',globalMapList(segment.map(point=>globalMapBox(point[0],true))));
    set(record,'lPointsY',globalMapList(segment.map(point=>globalMapBox(point[1],true))));
    keep.push(record);
  }
  if (segments.length||keep.length!==records.length) globalMapWriteValues(root,field,keep);
}


async function globalMapCim(points,scale) {
  const [minX,minY,maxX,maxY]=globalMapBounds(points), width=(maxX-minX)*scale,height=(maxY-minY)*scale;
  if (width<1||height<1||width*height>16*1024*1024) fail('省份遮罩尺寸无效或过大。');
  const canvas=document.createElement('canvas');canvas.width=width;canvas.height=height;
  const context=canvas.getContext('2d',{willReadFrequently:true});
  context.beginPath();
  points.forEach(([x,y],i)=>context[i?'lineTo':'moveTo']((x-minX)*scale,(y-minY)*scale));
  context.closePath();context.fillStyle='#ffffff';context.fill();
  const image=context.getImageData(0,0,width,height).data;
  const data=new Uint8Array(12+width*height*2),view=new DataView(data.buffer);
  view.setInt32(0,width);view.setInt32(4,height);view.setInt32(8,2); // Gdx2D LuminanceAlpha.
  for (let i=0;i<width*height;i++) if (image[4*i+3]>=128) {data[12+2*i]=255;data[13+2*i]=255}
  return globalMapTransform(data,'deflate',true);
}

async function globalMapMasks(source,changed,previous,changes) {
  const base=source.root+'/data/scales/provinces/';
  const visible=globalFiles(base);
  const index=await globalRead(base+'Age_of_Civilizations');
  const scales=new Set(index?globalMapNumberList(globalMapText.decode(index)).filter(scale=>scale>0):[]);
  for (const name of visible) {
    const key=name.slice(base.length);
    const match=/^(?:provinces_(\d+)\.pack|(\d+)\/\d+)$/.exec(key);
    if (match) scales.add(Number(match[1]||match[2]));
  }
  if (!scales.size) fail('几何修改需要原地图缩放目录或遮罩包，可载入包含 data/scales/provinces 的游戏资源。');
  const generated=new Map();
  for (const scale of scales) {
    const path=base+'provinces_'+scale+'.pack', raw=await globalRead(path);
    const pack=raw&&globalMapReadPack(raw,true);
    for (const [id,points] of changed) {
      const loose=base+scale+'/'+id;
      const oldMask=pack?.parts.get(id) || (visible.includes(loose) ? await globalRead(loose) : null);
      let effectiveScale=scale;
      if(oldMask?.length) {
        const old=await globalMapTransform(oldMask,'deflate');
        const [x,y,a,b]=globalMapBounds(previous.get(id));
        if(old.length>=12&&a>x&&b>y) {
          const info=new DataView(old.buffer,old.byteOffset,old.byteLength);
          const horizontal=info.getInt32(0)/(a-x),vertical=info.getInt32(4)/(b-y);
          // The native texture pack can store ocean masks at scale 1 within a larger scale.
          if(Number.isInteger(horizontal)&&horizontal>0&&horizontal===vertical) effectiveScale=horizontal;
        }
      }
      const mask=await globalMapCim(points,effectiveScale);
      if (!pack||visible.includes(loose)) changes.set(loose,mask);
      if (pack) pack.parts.set(id,mask);
      if (!generated.has(id)) generated.set(id,new Map());
      generated.get(id).set(scale,mask);
    }
    if (pack) changes.set(path,globalMapWritePack(pack.parts,false,true));
  }
  return generated;
}

const studioEarth6596ScaleSlots=[1,3,4,5,7];
const studioEarth6596IndexRows=6596;
const studioEarth6596LegacyRows=4397;
const studioEarth6596Magic=0x45364131;
const studioEarthHashOffset=0xcbf29ce484222325n;
const studioEarthHashPrime=0x100000001b3n;
const studioEarthCRC=Uint32Array.from({length:256},(_,index)=>{
  let crc=index;
  for(let bit=0;bit<8;bit++) crc=crc&1 ? (crc>>>1)^0xedb88320 : crc>>>1;
  return crc;
});

function studioEarthCrc(bytes) {
  let crc=-1;
  for(const byte of bytes) crc=(crc>>>8)^studioEarthCRC[(crc^byte)&255];
  return (crc^-1)>>>0;
}

function studioEarthHashMix(hash,value) {
  return BigInt.asUintN(64,(hash^BigInt(value>>>0))*studioEarthHashPrime);
}

function studioEarthHashList(hash,values) {
  return values.reduce(studioEarthHashMix,studioEarthHashMix(hash,values.length));
}

function studioEarthPointHash(row) {
  return studioEarthHashList(studioEarthHashList(studioEarthHashOffset,globalMapValues(row,'lPointsX')),
    globalMapValues(row,'lPointsY'));
}

function studioEarthEdgeHash(row) {
  let hash=studioEarthHashOffset;
  for (const field of [globalMapNormalField,globalMapSeaField])
    hash=studioEarthHashList(hash,globalMapValues(row,field).sort((a,b)=>a-b));
  const borders=get(row,'lProvinceBorder')?of(row,'lProvinceBorder'):[];
  hash=studioEarthHashMix(hash,borders.length);
  for(const border of borders) {
    hash=studioEarthHashMix(hash,val(border,'withProvinceID'));
    hash=studioEarthHashList(hash,globalMapValues(border,'lPointsX'));
    hash=studioEarthHashList(hash,globalMapValues(border,'lPointsY'));
  }
  return hash;
}

function studioMapStableGeometry(model) {
  let hash=studioEarthHashOffset;
  for (const id of model.ids) {
    const province=model.attributes(id),raw=model.points(id);
    // Province's constructor appends its last native point before ResourceDeposits hashes the edges.
    const points=raw.length?[...raw,raw.at(-1)]:[];
    hash=studioEarthHashMix(studioEarthHashMix(hash,province.sea?1:0),points.length);
    const edges=points.map(([x,y],i)=>{
      const [a,b]=points[(i+1)%points.length];
      return x<a||x===a&&y<=b?x+','+y+'/'+a+','+b:a+','+b+'/'+x+','+y;
    }).sort();
    for(const edge of edges) for(let i=0;i<edge.length;i++) hash=studioEarthHashMix(hash,edge.charCodeAt(i));
  }
  return hash.toString(16);
}

function studioMapProvinceShape(points) {
  return edgeHash(points.length?[...points,points.at(-1)]:points);
}

function studioEarthIndexRows(bytes,pack,packLength) {
  const view=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
  if(bytes.length<12||view.getUint32(0)!==studioEarth6596Magic||view.getUint32(4)!==studioEarth6596IndexRows||
      !pack.gzip||pack.parts.size!==studioEarth6596IndexRows) fail('Earth_6596.idx 的类型或数量与省份包不符。');
  const rows=[];
  let cursor=8,start=5;
  for (const [id,payload] of pack.parts) {
    const fixed=49+(id<studioEarth6596LegacyRows?16:0);
    if (cursor+fixed+4>bytes.length) fail('Earth_6596.idx 记录结束过早 · '+id);
    const masked=view.getUint8(cursor+48),length=fixed+(masked?40:0);
    if (masked>1||cursor+length+4>bytes.length||
        view.getUint32(cursor)!==start+4||view.getUint32(cursor+4)!==payload.length||
        view.getUint32(cursor+8)<1||view.getUint32(cursor+8)>8*1024*1024)
      fail('Earth_6596.idx 的省份偏移或长度与原包不符 · '+id);
    rows.push({start:cursor,mask:masked?cursor+fixed:null});
    cursor+=length;start+=4+payload.length;
  }
  if (cursor+4!==bytes.length||view.getUint32(cursor)!==packLength||start!==packLength)
    fail('Earth_6596.idx 的整包长度与原包不符。');
  return rows;
}

async function studioEarthUpdateIndex(bytes,oldPack,oldLength,nextParts,payloads,records,masks) {
  const result=bytes.slice(), indexes=studioEarthIndexRows(result,oldPack,oldLength);
  const view=new DataView(result.buffer,result.byteOffset,result.byteLength);
  let packEnd=5;
  for(const [id,packed] of nextParts) {
    const {start,mask}=indexes[id];
    packEnd+=4;
    view.setUint32(start,packEnd);view.setUint32(start+4,packed.length);
    packEnd+=packed.length;
    if (!payloads.has(id)) continue;
    const row=records.get(id), points=globalMapCoordinates(row);
    const [x,y,a,b]=globalMapBounds(points);
    view.setUint32(start+8,payloads.get(id).length);
    view.setBigUint64(start+20,studioEarthPointHash(row));
    view.setBigUint64(start+36,studioEarthEdgeHash(row));
    view.setUint16(start+44,a-x);view.setUint16(start+46,b-y);
    if (mask===null) continue;
    for (const [scale,bitmap] of masks.get(id)||[]) {
      const slot=studioEarth6596ScaleSlots.indexOf(scale);
      if(slot<0) continue;
      const raw=await globalMapTransform(bitmap,'deflate');
      const binary=new Uint8Array((raw.length-12)/2);
      for(let i=0;i<binary.length;i++) binary[i]=raw[12+2*i]?1:0;
      view.setUint32(mask+slot*8,studioEarthCrc(bitmap));
      view.setUint32(mask+slot*8+4,studioEarthCrc(binary));
    }
  }
  view.setUint32(result.length-4,packEnd);
  return result;
}

async function globalMapOpen(source,progress=()=>{},workspace=studioGlobal) {
  const loosePrefix=source.root+'/data/provinces/';
  const listed=globalFiles(loosePrefix,workspace).filter(path=>/^\d+$/.test(path.slice(loosePrefix.length)));
  const looseIds=new Set(listed.map(path=>Number(path.slice(loosePrefix.length))));
  let sourceRaw=source.path&&await globalRead(source.path,workspace), format='loose',pack=null,container=null;
  const earthIndexPath=source.path==='map/Earth/data/Earth_6596.dat'?'map/Earth/data/Earth_6596.idx':null;
  let earthIndex=earthIndexPath&&await globalRead(earthIndexPath,workspace);
  const rows=new Map(),looseBaselines=new Map();
  if (sourceRaw&&sourceRaw[0]===0xac&&sourceRaw[1]===0xed) {
    format='java';container=globalMapRecord(sourceRaw,'Provinces_PackageData').root;
    of(container,'lProvincesData').forEach((row,id)=>{if (row) rows.set(id,Wire.pack(row))});
  } else if (sourceRaw) {
    format='framed';pack=globalMapReadPack(sourceRaw);
    if(earthIndex) studioEarthIndexRows(earthIndex,pack,sourceRaw.length);
    const entries=[...pack.parts];
    for (let start=0;start<entries.length;start+=16) {
      const unpacked=await Promise.all(entries.slice(start,start+16).map(async([id,bytes])=>
        [id,pack.gzip?await globalMapTransform(bytes,'gzip'):bytes]));
      for (const [id,bytes] of unpacked) rows.set(id,bytes);
      progress(rows.size,entries.length);
    }
  } else {
    for (const id of [...looseIds].sort((a,b)=>a-b)) {
      const bytes=await globalRead(loosePrefix+id,workspace);
      rows.set(id,bytes);looseBaselines.set(id,bytes);
      if(rows.size%16===0||rows.size===looseIds.size) progress(rows.size,looseIds.size);
    }
  }
  if (!rows.size) fail('没有载入省份数据。');
  function row(id) {
    const value=rows.get(id);
    if (!value) fail('地图缺少省份编号 '+id);
    try {return globalMapRecord(value,'Province_GameData2').root}
    catch(error) {fail('省份 '+id+' · '+error.message)}
  }
  const ids=[...rows.keys()],shapes=new Map(),info=new Map();
  const refresh=id=>{
    const province=row(id),parsed=globalMapCoordinates(province),previous=shapes.get(id);
    const points=previous&&parsed.length===previous.length&&parsed.every(([x,y],i)=>x===previous[i][0]&&y===previous[i][1])?previous:parsed;
    shapes.set(id,points);
    info.set(id,{...globalMapAttrs(province),bounds:globalMapBounds(points),ordinaryNeighbors:globalMapValues(province,globalMapNormalField),waterNeighbors:globalMapValues(province,globalMapSeaField)});
  };
  for (const id of ids) refresh(id);
  let saving=false;
  async function apply(proposed,options) {
    if (!proposed.size) return false;
    const token=studioGlobal.token,archive=studioGlobal.archive;
    if (source.path&&!sameBytes(sourceRaw,await globalRead(source.path))) fail('地图已经在其他工具中更新，请重新打开。');
    const records=new Map(proposed);
    const record=id=>{if(!records.has(id)) records.set(id,row(id));return records.get(id)};
    const newShapes=new Map(shapes), changed=new Map();
    for (const [id,value] of records) {
      if (!rows.has(id)||classId(value)!=='Province_GameData2') fail('省份写入类型或编号不符 · '+id);
      const a=globalMapCoordinates(value), b=shapes.get(id);
      if (a.length!==b.length||a.some(([x,y],i)=>x!==b[i][0]||y!==b[i][1])) {
        const [left,top,right,bottom]=globalMapBounds(a),[oldLeft,oldTop,oldRight,oldBottom]=globalMapBounds(b);
        if (left>=oldRight||right<=oldLeft||top>=oldBottom||bottom<=oldTop)
          fail('新轮廓与原省份位置分离，无法保留省号兼容性 · #'+id);
        changed.set(id,a);newShapes.set(id,a);
      }
    }
    if (changed.size||options.auto?.size) {
      const focus=new Set([...changed.keys(),...(options.auto||[])]);
      const before=changed.size?globalMapSegments(focus,shapes):new Map();
      const after=globalMapSegments(focus,newShapes);
      for (const relation of before.values()) if (!after.has(relation.a+':'+relation.b)) {
        const a=record(relation.a),b=record(relation.b);
        globalMapLinkRows(relation.a,a,relation.b,b,false);
        globalMapBorder(a,relation.b,[]);globalMapBorder(b,relation.a,[]);
      }
      for (const {a,b,lines} of after.values()) {
        const first=record(a),second=record(b);
        globalMapLinkRows(a,first,b,second,true);
        globalMapBorder(first,b,lines);globalMapBorder(second,a,lines);
      }
    }
    const updates=new Map(),payloads=new Map();
    const nextAttribute=id=>records.has(id)?{
      ...globalMapAttrs(records.get(id)),ordinaryNeighbors:globalMapValues(records.get(id),globalMapNormalField),
      waterNeighbors:globalMapValues(records.get(id),globalMapSeaField),
    }:info.get(id);
    const waterChanges=new Set([...records].filter(([id,row])=>info.get(id).sea!==globalMapAttrs(row).sea).map(([id])=>id));
    const afterModel={source,ids,attributes:nextAttribute,points:id=>newShapes.get(id)};
    if(waterChanges.size) {
      for(const [id,port] of options.water?.ports||[]) {
        const prior=info.get(id),destination=nextAttribute(port);
        const changedPort=prior?.port>0&&nextAttribute(id).port<=0;
        if(changedPort&&destination&&!destination.sea&&destination.waterNeighbors.some(n=>nextAttribute(n)?.sea))
          int(record(port),'iLevelOfPort',Math.max(prior.port,destination.port));
      }
      await globalMapMigrateWater({source,ids,attributes:id=>info.get(id),points:id=>shapes.get(id)},
        afterModel,waterChanges,options.water,updates);
      if(options.water.preview)return options.water.report;
    }
    for (const [id,record] of records) {
      const raw=Wire.pack(record);
      if (sameBytes(raw,rows.get(id))) continue;
      payloads.set(id,raw);
      if (format==='loose'||looseIds.has(id)) {
        const path=loosePrefix+id,previous=await globalRead(path);
        if (format==='loose'&&!sameBytes(looseBaselines.get(id),previous)) fail('省份文件已变化，请重新打开 · '+id);
        if (format!=='loose' && !sameBytes(previous,rows.get(id))) {
          const standalone=globalMapRecord(previous,'Province_GameData2').root;
          // An older loose layout remains a separate fallback and cannot override the active package.
          if (JSON.stringify(globalMapCoordinates(standalone))!==JSON.stringify(shapes.get(id))) continue;
        }
        updates.set(path,raw);
      }
    }
    if (!payloads.size) return false;
    let nextRaw,nextParts;
    if (format==='framed') {
      const parts=new Map(pack.parts);nextParts=parts;
      for (const [id,raw] of payloads) parts.set(id,pack.gzip?await globalMapTransform(raw,'gzip',true):raw);
      nextRaw=globalMapWritePack(parts,pack.gzip);
    } else if (format==='java') {
      const graph=globalMapRecord(sourceRaw,'Provinces_PackageData').root;
      const values=of(graph,'lProvincesData');
      for (const id of payloads.keys()) values[id]=records.get(id);
      replace(graph,'lProvincesData',values);
      nextRaw=Wire.pack(graph);
    }
    if (nextRaw) updates.set(source.path,nextRaw);
    const masks=changed.size?await globalMapMasks(source,changed,shapes,updates):new Map();
    let nextIndex;
    if(earthIndexPath) {
      if(!earthIndex || !nextParts) fail('修改 Earth_6596.dat 需要同源的 Earth_6596.idx。');
      nextIndex=await studioEarthUpdateIndex(earthIndex,pack,sourceRaw.length,nextParts,payloads,records,masks);
      updates.set(earthIndexPath,nextIndex);
      if(!sameBytes(earthIndex,await globalRead(earthIndexPath))) fail('地图索引已变化，请重新打开。');
    }
    if (waterChanges.size||changed.size&&ids.every((id,index)=>id===index&&shapes.get(id).length>=3)) {
      const tag=source.root.split('/').at(-1), key=source.root+'/data/studio-map-layout.json';
      const before=studioMapStableGeometry({ids,attributes:id=>info.get(id),points:id=>shapes.get(id)});
      const after=studioMapStableGeometry(afterModel);
      if(before!==after) {
        const raw=await globalRead(key), old=raw?jsonDocument(raw):null;
        const existing=old?.version===1&&old.map===tag&&old.provinces===ids.length&&old.shape===before&&Array.isArray(old.previous)
          ?old.previous.filter(item=>typeof item==='string'&&/^[0-9a-f]{1,16}$/.test(item)):[];
        const previous=waterChanges.size?[]:[...new Set([...existing,before])].filter(shape=>shape!==after).slice(-32);
        updates.set(key,globalMapEncoder.encode(JSON.stringify({version:1,map:tag,provinces:ids.length,shape:after,previous},null,2)+'\n'));
      }
    }
    if (source.path&&!sameBytes(sourceRaw,await globalRead(source.path))) fail('地图已经在其他工具中更新，请重新打开。');
    if(token!==studioGlobal.token||archive!==studioGlobal.archive)fail('全局工作区已变化，请重新打开地图。');
    await globalWriteMany(updates,waterChanges.size>0);
    if(nextIndex) earthIndex=nextIndex;
    if (nextRaw) {
      sourceRaw=nextRaw;
      if(format==='framed') pack=globalMapReadPack(nextRaw);
    }
    for (const [id,raw] of payloads) {
      rows.set(id,raw);refresh(id);
      if (format==='loose') looseBaselines.set(id,raw);
    }
    return true;
  }
  async function commit(proposed,options={}) {
    if (workspace!==studioGlobal) fail('项目地图用于读取。请在全局编辑器修改地图本身。');
    if (saving) fail('请等待正在保存的地图修改。');
    saving=true;
    try {return await apply(proposed,options)}
    finally {saving=false}
  }
  return {source,ids,row,points:id=>shapes.get(id),attributes:id=>info.get(id),
    neighbors:(id,sea=false)=>[...info.get(id)[sea?'waterNeighbors':'ordinaryNeighbors']],commit};
}

function globalMapSetAttribute(row,field,raw) {
  const info=globalMapInfo(row), attrs=globalMapAttrs(row), value=Number(raw);
  if (field==='terrain') {
    const tag=raw.trim();
    if (!tag || !/^[\p{L}\p{N}_-]+$/u.test(tag)) fail('请输入有效的原版地形标签。');
    txt(info,'sTerrainTAG',tag);return;
  }
  if (field==='growth') {
    if (!raw.trim() || !Number.isFinite(value) || !Number.isFinite(Math.fround(value)) || value<0)
      fail('增长率须为非负数值。');
    set(info,'fGrowthRate',encodeNum('F',value));return;
  }
  if (!raw.trim()||!Number.isSafeInteger(value)||value< -32768||value>32767) fail('请输入有效整数。');
  if (field==='port') {
    if (attrs.sea || value< -1 || value>=0&&!globalMapValues(row,globalMapSeaField).length)
      fail('港口等级只能定义在有水域连接的陆地。');
    int(row,'iLevelOfPort',value);return;
  }
  const root={portX:'iPort_ShiftX',portY:'iPort_ShiftY'};
  if (Object.hasOwn(root,field)) {
    if (attrs.sea) fail('水域不设港口坐标。');
    int(row,root[field],value);return;
  }
  const fields={armyX:'iShiftX',armyY:'iShiftY',continent:'iContinentID',region:'iRegionID'};
  if (!Object.hasOwn(fields,field) || (field==='continent'||field==='region')&&value< -1)
    fail('地图属性或编号无效。');
  int(info,fields[field],value);
}

function globalMapPlanWater(model,ids,toSea) {
  const records=new Map();
  const take=id=>{if(!records.has(id)) records.set(id,model.row(id));return records.get(id)};
  const selected=new Set(ids);
  const pairs=new Map();
  for (const id of model.ids) {
    const edges=[...model.neighbors(id),...model.neighbors(id,true)];
    for (const other of edges) {
      if (other===id || !selected.has(id)&&!selected.has(other)) continue;
      if (!model.attributes(other)) fail('邻接记录指向不存在的省份 '+other);
      const a=Math.min(id,other),b=Math.max(id,other);
      pairs.set(a+':'+b,[a,b]);
    }
  }
  for (const id of ids) if (model.attributes(id).sea!==toSea)
    int(take(id),'iLevelOfPort',toSea?-2:-1);
  for (const [a,b] of pairs.values()) if (records.has(a)||records.has(b))
    globalMapLinkRows(a,take(a),b,take(b),true);
  return records;
}

function globalMapClearLinks(model) {
  const records=new Map();
  for (const id of model.ids) {
    const row=model.row(id),attrs=model.attributes(id);
    if (!model.neighbors(id).length&&!model.neighbors(id,true).length&&
        (!get(row,'lProvinceBorder')||!of(row,'lProvinceBorder').length)&&(attrs.sea||attrs.port===-1)) continue;
    for (const field of [globalMapNormalField,globalMapSeaField,'lProvinceBorder'])
      globalMapWriteValues(row,field,[]);
    if (!attrs.sea) int(row,'iLevelOfPort',-1);
    records.set(id,row);
  }
  return records;
}

function globalMapPointText(raw) {
  return raw.trim().split(/\r?\n|;/).filter(line=>line.trim()).map(line=>{
    const fields=line.trim().split(/[\s,，]+/);
    if (fields.length!==2 || fields.some(value=>!/^-?\d+$/.test(value))) fail('每个顶点填写一对 X,Y 整数。');
    return fields.map(Number);
  });
}

function globalMapNativeUpdate(raw) {
  const halves=raw.trim().split(';');
  if (halves.length!==2) fail('原版更新文件须使用 X1,X2;Y1,Y2 格式。');
  const xs=halves[0].split(','),ys=halves[1].split(',');
  if (xs.length!==ys.length || xs.some(x=>!/^-?\d+$/.test(x.trim())) || ys.some(y=>!/^-?\d+$/.test(y.trim())))
    fail('原版更新文件的横纵坐标不符。');
  return xs.map((x,i)=>[Number(x),Number(ys[i])]);
}

function globalMapPanel(panel,model) {
  panel.replaceChildren();
  const selection=new Set([model.ids[0]]);
  let current=model.ids[0],zoom=1,offsetX=0,offsetY=0,drag=null,preview=null,dirtyPoints=false;
  let bounds=[Infinity,Infinity,-Infinity,-Infinity];
  const paths=new Map(),paintedPoints=new Map();
  const makePath=points=>{
    const path=new Path2D();
    points.forEach(([x,y],i)=>path[i?'lineTo':'moveTo'](x,y));path.closePath();
    return path;
  };
  const refreshPaths=()=>{
    bounds=[Infinity,Infinity,-Infinity,-Infinity];
    for (const id of model.ids) {
      const [x,y,a,b]=model.attributes(id).bounds;
      if (!Number.isFinite(x)) continue;
      bounds=[Math.min(bounds[0],x),Math.min(bounds[1],y),Math.max(bounds[2],a),Math.max(bounds[3],b)];
      const points=model.points(id);
      if (paintedPoints.get(id)!==points) {paintedPoints.set(id,points);paths.set(id,makePath(points));}
    }
  };
  refreshPaths();
  const tools=el('div',panel);
  const view=select(tools,'地图操作',[
    ['select','点选与平移'],['multi','多选省份'],['vertex','拖动省界顶点'],['port','定位港口坐标'],['army','定位部队坐标'],
  ]);
  const samePoint=el('input',el('label',tools,'同时移动相同坐标的顶点'));
  samePoint.type='checkbox';samePoint.checked=true;samePoint.setAttribute('aria-label','同时移动相同坐标的顶点');
  const field=globalCivField;
  const message=el('p',panel);message.setAttribute('role','status');
  const viewport=el('canvas',panel);viewport.style.cssText='width:100%;height:55vh;background:#e4efed;touch-action:none';
  const ctx=viewport.getContext('2d');
  const country=field(panel,'当前省份编号',current,'number');
  const selected=field(panel,'批改省份编号',String(current));
  let transform={scale:1,cx:0,cy:0};
  const pointArea=field(panel,'省界顶点（每行 X,Y）','','area');
  pointArea.rows=5;
  const edited=el('fieldset',panel);el('legend',edited,'省份分类和位置');
  const values={
    region:field(edited,'地区编号','','number'),continent:field(edited,'大洲编号','','number'),
    terrain:field(edited,'地形标签'),growth:field(edited,'增长率','','number'),
    port:field(edited,'港口等级','','number'),portX:field(edited,'港口 X 偏移','','number'),
    portY:field(edited,'港口 Y 偏移','','number'),armyX:field(edited,'部队 X 偏移','','number'),armyY:field(edited,'部队 Y 偏移','','number'),
  };
  values.growth.step='any';
  const overview=el('p',edited), currentView=el('p',panel);
  function refresh() {
    const info=model.attributes(current);
    country.value=String(current);selected.value=[...selection].join(',');
    overview.textContent=(info.sea?'水域':'陆地')+' · '+model.points(current).length+' 个顶点';
    currentView.textContent='普通邻接 '+model.neighbors(current).join('、')+' · 水域邻接 '+model.neighbors(current,true).join('、');
    for (const [key,input] of Object.entries(values)) input.value=String(info[key]);
    if (!dirtyPoints) pointArea.value=model.points(current).map(item=>item.join(',')).join('\n');
    paint();
  }
  function paint() {
    if (!viewport.isConnected||!viewport.clientWidth||!viewport.clientHeight||!Number.isFinite(bounds[0])) return;
    const device=Math.min(2,devicePixelRatio||1),width=viewport.clientWidth,height=viewport.clientHeight;
    viewport.width=Math.round(width*device);viewport.height=Math.round(height*device);
    const scale=Math.min(width/Math.max(1,bounds[2]-bounds[0]),height/Math.max(1,bounds[3]-bounds[1]))*.95*zoom;
    const cx=width/2-(bounds[0]+bounds[2])*scale/2+offsetX;
    const cy=height/2-(bounds[1]+bounds[3])*scale/2+offsetY;
    transform={scale,cx,cy};
    ctx.setTransform(scale*device,0,0,scale*device,cx*device,cy*device);
    ctx.lineWidth=.8/scale;
    for (const [id,path] of paths) {
      const info=model.attributes(id), box=info.bounds;
      if (box[2]*scale+cx<0||box[0]*scale+cx>width||box[3]*scale+cy<0||box[1]*scale+cy>height) continue;
      const paintPath=id===current&&preview?makePath(preview):path;
      ctx.fillStyle=selection.has(id)?'#d8a13f':info.sea?'#9ebdce':'#d8dfbd';
      ctx.strokeStyle=id===current?'#573413':'#537865';
      ctx.fill(paintPath);ctx.stroke(paintPath);
    }
    if (view.value==='vertex') {
      ctx.fillStyle='#412918';
      for (const [x,y] of preview||model.points(current)) {
        ctx.beginPath();ctx.arc(x,y,3/scale,0,Math.PI*2);ctx.fill();
      }
    }
  }
  const position=ev=>{
    const box=viewport.getBoundingClientRect(),{scale,cx,cy}=transform;
    return [(ev.clientX-box.left-cx)/scale,(ev.clientY-box.top-cy)/scale];
  };
  function hit([x,y]) {
    ctx.save();ctx.resetTransform();
    const result=model.ids.find(id=>{
      const [a,b,c,d]=model.attributes(id).bounds;
      return paths.has(id)&&x>=a&&x<=c&&y>=b&&y<=d&&ctx.isPointInPath(paths.get(id),x,y);
    });
    ctx.restore();return result;
  }
  function setCurrent(id,toggle=false) {
    if (!model.attributes(id)) fail('地图缺少省份编号 '+id);
    if (dirtyPoints&&id!==current) fail('请先保存或放弃当前省界修改。');
    current=id;
    if (!toggle) selection.clear();
    if (toggle&&selection.has(id)) selection.delete(id);
    else selection.add(id);
    refresh();
  }
  let applying=false;
  const work=action=>async()=>{
    if (applying) return;
    applying=true;
    message.textContent='正在保存地图修改…';
    try {await action();message.textContent='已保存到全局资源工作区。';refreshPaths();refresh()}
    catch(error) {message.textContent=error.message}
    finally {applying=false}
  };
  const zoomBy=factor=>{zoom=Math.max(.5,Math.min(256,zoom*factor));paint()};
  btn(tools,'放大地图',()=>zoomBy(1.6));btn(tools,'缩小地图',()=>zoomBy(1/1.6));
  btn(tools,'显示整张图',()=>{zoom=1;offsetX=offsetY=0;paint()});
  viewport.addEventListener('wheel',event=>{event.preventDefault();zoomBy(event.deltaY<0?1.3:1/1.3)},{passive:false});
  viewport.onpointerdown=event=>{
    viewport.setPointerCapture(event.pointerId);
    const point=position(event);
    const nearest=(preview||model.points(current)).findIndex(([x,y])=>
      Math.hypot(x-point[0],y-point[1])*transform.scale<=12);
    drag={x:event.clientX,y:event.clientY,offsetX,offsetY,vertex:view.value==='vertex'?nearest:-1};
    if (drag.vertex>=0) {
      if (!preview) preview=model.points(current).map(p=>p.slice());
      drag.before=preview[drag.vertex].slice();
    }
  };
  viewport.onpointermove=event=>{
    if (!drag) return;
    if(drag.vertex>=0) {
      const point=position(event).map(Math.round);
      preview[drag.vertex]=point;
      if (samePoint.checked && draggedVertices.has(drag.vertex)) draggedVertices.get(drag.vertex).to=point;
      else if (samePoint.checked) draggedVertices.set(drag.vertex,{from:drag.before,to:point});
      dirtyPoints=true;
      pointArea.value=preview.map(item=>item.join(',')).join('\n');
    } else if(view.value==='select'||view.value==='multi') {
      offsetX=drag.offsetX+event.clientX-drag.x;offsetY=drag.offsetY+event.clientY-drag.y;
    }
    paint();
  };
  viewport.onpointerup=event=>{
    const start=drag;drag=null;
    if (!start||start.vertex>=0||Math.hypot(event.clientX-start.x,event.clientY-start.y)>8) return;
    const point=position(event);
    const found=hit(point);
    if (view.value==='port'||view.value==='army') {
      const [x,y,a,b]=model.attributes(current).bounds, kind=view.value;
      values[kind+'X'].value=String(Math.round(point[0]-(x+a)/2));
      values[kind+'Y'].value=String(Math.round(point[1]-(y+b)/2));
    } else if (found!==undefined) {
      try {setCurrent(found,view.value==='multi')}
      catch(error) {message.textContent=error.message}
    }
  };
  viewport.onpointercancel=()=>{drag=null};
  view.onchange=paint;
  country.onchange=()=>{
    try {setCurrent(country.value.trim()?Number(country.value):NaN);message.textContent=''}
    catch(error) {country.value=String(current);message.textContent=error.message}
  };
  selected.onchange=()=>{
    try {
      const next=globalMapNumberList(selected.value);
      if (!next.length||next.some(id=>!model.attributes(id))) fail('请填写当前地图中的省份编号。');
      selection.clear();for (const id of next) selection.add(id);
      paint();
    } catch(error) {message.textContent=error.message}
  };
  const fieldNames={
    region:'地区编号',continent:'大洲编号',terrain:'地形标签',growth:'增长率',port:'港口等级',
    portX:'港口 X 偏移',portY:'港口 Y 偏移',armyX:'部队 X 偏移',armyY:'部队 Y 偏移',
  };
  btn(edited,'保存当前省份设置',work(async()=>{
    const row=model.row(current),attrs=model.attributes(current);
    for (const [key,input] of Object.entries(values))
      if (String(attrs[key])!==input.value) globalMapSetAttribute(row,key,input.value);
    await model.commit(new Map([[current,row]]));
  }));
  const batch=el('fieldset',panel);el('legend',batch,'批量归类与数值');
  const what=select(batch,'批改字段',Object.entries(fieldNames));
  const replacement=field(batch,'批改值');
  btn(batch,'应用到所选省份',work(async()=>{
    const records=new Map();
    for (const id of selection) {
      const row=model.row(id);
      globalMapSetAttribute(row,what.value,replacement.value);
      records.set(id,row);
    }
    await model.commit(records);
  }));
  const waterMigration=el('div',batch);
  btn(batch,'将所选设为水域',()=>globalMapWaterEditor(waterMigration,model,[...selection],true,work));
  btn(batch,'将所选设为陆地',()=>globalMapWaterEditor(waterMigration,model,[...selection],false,work));
  const scaleFrom=field(batch,'原版位置比例',1,'number'),scaleTo=field(batch,'目标位置比例',2,'number');
  const scaleKind=select(batch,'换算位置',[['army','部队位置'],['port','港口位置']]);
  btn(batch,'换算所选位置',work(async()=>{
    const base=Number(scaleFrom.value),target=Number(scaleTo.value),kind=scaleKind.value;
    if (![base,target].every(value=>Number.isSafeInteger(value)&&value>0)) fail('缩放比例须为正整数。');
    const records=new Map();
    for (const id of selection) {
      const row=model.row(id), attrs=model.attributes(id);
      if (kind==='port'&&attrs.sea) continue;
      for (const axis of ['X','Y']) {
        const key=kind+axis;
        globalMapSetAttribute(row,key,String(Math.trunc(attrs[key]*target/base)));
      }
      records.set(id,row);
    }
    await model.commit(records);
  }));
  const link=el('fieldset',panel);el('legend',link,'普通与水域连接');
  const neighbor=field(link,'相邻省份编号','','number');
  const type=select(link,'连接类型',[['ordinary','普通（两个陆地）'],['water','水域（至少一个水域）']]);
  async function changeLink(adding) {
    const other=Number(neighbor.value);
    if (!neighbor.value.trim()||!model.attributes(other)) fail('请输入当前地图中的相邻省份编号。');
    const a=model.row(current),b=model.row(other);
    const involvesSea=model.attributes(current).sea||model.attributes(other).sea;
    if (adding&&involvesSea!==(type.value==='water')) fail('连接类型和两端的海陆属性不符。');
    globalMapLinkRows(current,a,other,b,adding);
    const pairShapes=new Map([[current,model.points(current)],[other,model.points(other)]]);
    const line=adding?[...globalMapSegments(new Set(pairShapes.keys()),pairShapes).values()][0]?.lines||[]:[];
    globalMapBorder(a,other,line);globalMapBorder(b,current,line);
    await model.commit(new Map([[current,a],[other,b]]));
  }
  btn(link,'双向添加连接',work(()=>changeLink(true)));
  btn(link,'双向删除连接',work(()=>changeLink(false)));
  btn(link,'按共享省界自动连接',work(()=>model.commit(
    new Map([...selection].map(id=>[id,model.row(id)])),{auto:new Set(selection)})));
  btn(link,'清除整张地图的所有连接',async()=>{
    if (applying || !confirm('清除 '+model.source.tag+' 的全部普通及水域连接、边界连接线和陆地港口等级？此操作影响所有 '+model.ids.length+' 个省份。')) return;
    if (!confirm('再次确认清除整张地图的连接。可通过全局编辑器撤销。')) return;
    await work(()=>model.commit(globalMapClearLinks(model)))();
  });
  const draggedVertices=new Map();
  pointArea.oninput=()=>{dirtyPoints=true;preview=null;draggedVertices.clear()};
  const locate=field(panel,'导入本省原版 update 文件','','file');
  const importUpdate=bytes=>{
    preview=globalMapNativeUpdate(globalMapText.decode(bytes));
    dirtyPoints=true;draggedVertices.clear();pointArea.value=preview.map(point=>point.join(',')).join('\n');paint();
  };
  locate.onchange=async()=>{
    try {if(locate.files[0]) importUpdate(new Uint8Array(await locate.files[0].arrayBuffer()))}
    catch(error) {message.textContent=error.message}
  };
  btn(panel,'读取项目中的 update 文件',async()=>{
    try {
      const bytes=await globalRead(model.source.root+'/update/'+current);
      if (!bytes) fail('当前项目未载入该省的 update 文件。');
      importUpdate(bytes);
    } catch(error) {message.textContent=error.message}
  });
  btn(panel,'放弃当前省界草稿',()=>{dirtyPoints=false;preview=null;draggedVertices.clear();refresh()});
  btn(panel,'保存省界与派生数据',work(async()=>{
    const points=globalMapPointText(pointArea.value), row=model.row(current);
    globalMapWritePoints(row,points);
    const plan=new Map([[current,row]]);
    for (const id of model.ids) {
      if(id===current||!draggedVertices.size) continue;
      let touched=false;
      const next=model.points(id).map(([x,y])=>{
        const movement=[...draggedVertices.values()].find(edit=>edit.from[0]===x&&edit.from[1]===y);
        if (!movement) return [x,y];
        touched=true;return movement.to;
      });
      if (touched) {
        const item=model.row(id);globalMapWritePoints(item,next);plan.set(id,item);
      }
    }
    await model.commit(plan);
    dirtyPoints=false;preview=null;draggedVertices.clear();
  }));
  const resize=new ResizeObserver(paint);
  resize.observe(viewport);
  const owner=panel.closest('dialog')||panel.parentElement;
  const removed=new MutationObserver(()=>{
    if (!viewport.isConnected) disconnect();
  });
  function disconnect() {resize.disconnect();removed.disconnect()}
  if (owner) {
    removed.observe(owner,{childList:true,subtree:true});
    owner.addEventListener('close',disconnect,{once:true});
  }
  refresh();
  requestAnimationFrame(paint);
}

function globalMap(panel,section) {
  if (section!=='地图与省界') return;
  const sources=globalMapSources();
  if (!sources.length) return el('p',panel,'请载入含地图省份包或 data/provinces 原始文件的游戏资源。');
  const choose=select(panel,'地图省份源',sources.map((source,index)=>[String(index),source.path||source.root+'/data/provinces']));
  const results=el('div',panel);
  async function open() {
    results.replaceChildren();const progress=el('p',results,'正在读取地图省份…');
    try {
      const map=await globalMapOpen(sources[Number(choose.value)],(loaded,total)=>{
        progress.textContent='正在读取地图省份 · '+loaded+' / '+total;
      });
      globalMapPanel(results,map);
    } catch(error) {
      results.replaceChildren();el('p',results,error.message).setAttribute('role','alert');
    }
  }
  btn(panel,'打开地图',open);
}

function studioGlobalGeometrySource(mapTag,expectedLength,workspace=studioGlobal) {
  if (!Number.isSafeInteger(expectedLength)||expectedLength<1) fail('缺少可核对的剧本省份数量。');
  const candidates=globalMapSources(workspace).filter(source=>source.root==='map/'+mapTag);
  const canonical=candidates.find(source=>source.tag===mapTag+'_'+expectedLength)||candidates.find(source=>source.tag===mapTag);
  const source=canonical||(candidates.length===1?candidates[0]:null);
  if(!source) fail('全局工作区缺少可唯一确定的 '+mapTag+' 地图。');
  return source;
}

async function studioGlobalGeometry(mapTag,expectedLength,accept,progress=()=>{},workspace=studioGlobal,validate=()=>{}) {
  const source=studioGlobalGeometrySource(mapTag,expectedLength,workspace);
  const model=await globalMapOpen(source,progress,workspace);
  if(model.ids.length!==expectedLength || model.ids.some((id,i)=>id!==i))
    fail('地图版本不符，剧本有 '+expectedLength+' 个省份，全局地图有 '+model.ids.length+' 个。');
  validate(model);
  for(const id of model.ids) {
    const points=model.points(id), {bounds,region,continent,sea}=model.attributes(id);
    if(points.length<3) continue;
    const [minX,minY,maxX,maxY]=bounds;
    accept({id,points,region,continent,sea,minX,minY,maxX,maxY});
  }
  return model.ids.length;
}
