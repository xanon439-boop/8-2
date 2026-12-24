/* ZIP central directory and compressed file slices. The game APK stays on disk while
   editing; unchanged entries can be copied without inflating the game's map or art. */
const studioZip = (() => {
  const utf = new TextDecoder('utf-8',{fatal:true}), enc = new TextEncoder();
  const endSig=0x06054b50, centralSig=0x02014b50, localSig=0x04034b50, max32=0xffffffff;
  const zip64EndSig=0x06064b50, zip64LocatorSig=0x07064b50, max16=0xffff;
  const crcTable=Uint32Array.from({length:256},(_,n)=>{
    let x=n; for(let i=0;i<8;i++) x=x&1 ? 0xedb88320^(x>>>1) : x>>>1;
    return x>>>0;
  });
  const crc=bytes=>{let sum=max32;for(const value of bytes)sum=crcTable[(sum^value)&255]^(sum>>>8);return (sum^max32)>>>0;};
  const header=n=>{const bytes=new Uint8Array(n);return {bytes,view:new DataView(bytes.buffer)};};
  const u16=(v,p)=>v.getUint16(p,true),u32=(v,p)=>v.getUint32(p,true);
  const p16=(v,p,n)=>v.setUint16(p,n,true),p32=(v,p,n)=>v.setUint32(p,n,true);
  function safeName(name) {
    const trimmed=name.endsWith('/')?name.slice(0,-1):name;
    if(!trimmed || trimmed.length>4096 || /[\\:\u0000-\u001f]/.test(trimmed) ||
       trimmed.split('/').some(part=>!part || part==='.' || part==='..')) throw Error('资源路径无效 · '+name);
    return name;
  }
  async function sliceView(file,start,length) {
    if(!Number.isSafeInteger(start)||!Number.isSafeInteger(length)||start<0||length<0||start+length>file.size)
      throw Error('ZIP 目录或文件长度已超出归档');
    return new DataView(await file.slice(start,start+length).arrayBuffer());
  }
  function volumeOrder(input) {
    const parts=Array.isArray(input)?input:[input];
    if(!parts.length || parts.some(part=>!part || !Number.isSafeInteger(part.size) || !part.size)) {
      throw Error('请选择有效的游戏 APK、ZIP 或全部 ZIP 分卷');
    }
    if(parts.length===1) {
      if(/\.z\d+$/i.test(parts[0].name||'')) throw Error('请选择全部 ZIP 分卷，包含最后的 .zip');
      return parts;
    }
    const volumes=new Map();let final,name;
    for(const part of parts){
      const m=/^(.+)\.(zip|z(\d{2,}))$/i.exec(part.name||'');
      if(!m || name!==undefined && name!==m[1])throw Error('请同时选择同名的全部 ZIP 分卷');
      name=m[1];
      if(m[2].toLowerCase()==='zip'){
        if(final)throw Error('只可选择一个最后的 .zip 分卷');
        final=part;
      }else {
        const number=Number(m[3]);
        if(!Number.isSafeInteger(number)||number<1||volumes.has(number))throw Error('ZIP 分卷编号无效或重复');
        volumes.set(number,part);
      }
    }
    if(!final)throw Error('请选择最后的 .zip 分卷');
    const ordered=[];
    for(let number=1;number<=volumes.size;number++){
      if(!volumes.has(number))throw Error('ZIP 分卷缺少 .z'+String(number).padStart(2,'0'));
      ordered.push(volumes.get(number));
    }
    return [...ordered,final];
  }
  async function open(input) {
    const parts=volumeOrder(input),split=parts.length>1,last=parts.at(-1);
    const file=split?new Blob(parts):last;
    let sizeSoFar=0;
    const disks=parts.map(part=>{const start=sizeSoFar;sizeSoFar+=part.size;return start;});
    function address(disk,relative) {
      if(!Number.isSafeInteger(disk)||disk<0||disk>=parts.length||
         !Number.isSafeInteger(relative)||relative<0||relative>parts[disk].size)throw Error('ZIP 分卷内偏移无效');
      return disks[disk]+relative;
    }
    if(split && (await sliceView(parts[0],0,4)).getUint32(0,true)!==0x08074b50){
      throw Error('ZIP 第一分卷缺少分卷标记');
    }
    const tailStart=Math.max(0,last.size-65557),tail=await sliceView(last,tailStart,last.size-tailStart);
    const lastDisk=parts.length-1;
    let at=tail.byteLength-22;
    for(;at>=0;at--) if(u32(tail,at)===endSig && at+22+u16(tail,at+20)===tail.byteLength)break;
    if(at<0)throw Error('ZIP 缺少完整的结束目录，请检查最后的 .zip 文件');
    const endOffset=disks[lastDisk]+tailStart+at;
    let current=u16(tail,at+4),directoryDisk=u16(tail,at+6),localCount=u16(tail,at+8);
    let count=u16(tail,at+10),size=u32(tail,at+12),relative=u32(tail,at+16),directoryLimit=endOffset;
    if([current,directoryDisk,localCount,count].includes(65535)||relative===max32||size===max32){
      const locator=endOffset>=20?await sliceView(file,endOffset-20,20):null;
      if(locator && u32(locator,0)===zip64LocatorSig){
        if(u32(locator,16)!==parts.length)throw Error('ZIP64 分卷总数不一致');
        directoryLimit=address(u32(locator,4),Number(locator.getBigUint64(8,true)));
        const ext=await sliceView(file,directoryLimit,56);
        if(u32(ext,0)!==zip64EndSig)throw Error('ZIP64 目录无效');
        current=u32(ext,16);directoryDisk=u32(ext,20);
        localCount=Number(ext.getBigUint64(24,true));count=Number(ext.getBigUint64(32,true));
        size=Number(ext.getBigUint64(40,true));relative=Number(ext.getBigUint64(48,true));
      }
    }
    if(current!==lastDisk)throw Error('ZIP 分卷数量与目录不一致，请同时选择全部分卷');
    const off=address(directoryDisk,relative);
    if(![count,localCount,size].every(Number.isSafeInteger)||localCount>count||
        count>600000||size>128*1024*1024||off+size>directoryLimit)throw Error('ZIP 中央目录尺寸无效');
    const d=await sliceView(file,off,size),entries=new Map();let i=0,seenOnLastDisk=0;
    for(let idx=0;idx<count;idx++){
      if(i+46>d.byteLength||u32(d,i)!==centralSig)throw Error('ZIP 中央目录损坏');
      if(off+i>=disks[lastDisk])seenOnLastDisk++;
      const nl=u16(d,i+28),xl=u16(d,i+30),cl=u16(d,i+32),finish=i+46+nl+xl+cl;
      if(finish>d.byteLength)throw Error('ZIP 中央目录被截断');
      const name=safeName(utf.decode(new Uint8Array(d.buffer,i+46,nl)));
      if(entries.has(name))throw Error('ZIP 出现同名文件 · '+name);
      const flags=u16(d,i+8),method=u16(d,i+10);
      if((flags&1)||![0,8].includes(method))throw Error('不能读取加密或非标准压缩文件 · '+name);
      let compressed=u32(d,i+20),length=u32(d,i+24),relative=u32(d,i+42),disk=u16(d,i+34);
      if([compressed,length,relative].includes(max32)||disk===65535){
        let j=i+46+nl;const max=j+xl;
        let found=false;
        for(;j+4<=max;){
          const type=u16(d,j),len=u16(d,j+2);j+=4;
          if(j+len>max)throw Error('ZIP64 扩展损坏');
          if(type===1){
            const end=j+len;
            const read=()=>{
              if(j+8>end)throw Error('ZIP64 长度缺失');
              const n=Number(d.getBigUint64(j,true));j+=8;return n;
            };
            if(length===max32)length=read();
            if(compressed===max32)compressed=read();
            if(relative===max32)relative=read();
            if(disk===65535){
              if(j+4>end)throw Error('ZIP64 分卷编号缺失');
              disk=u32(d,j);
            }
            found=true;break;
          }
          j+=len;
        }
        if(!found)throw Error('缺少 ZIP64 文件条目');
      }
      const offset=address(disk,relative);
      if(![compressed,length].every(Number.isSafeInteger)||offset+30+compressed>off)throw Error('ZIP 条目长度无效 · '+name);
      entries.set(name,{name,method,compressed,length,offset,crc:u32(d,i+16),time:u16(d,i+12),date:u16(d,i+14),attributes:u32(d,i+38)});
      i=finish;
    }
    if(i!==size||seenOnLastDisk!==localCount)throw Error('ZIP 文件计数与中央目录不一致');
    const archive={file,entries,directoryOffset:off,name:last.name,split};
    if(split)await verifyPayloads(archive);
    return archive;
  }
  function verifyHeader(header,position,e,limit) {
    if(u32(header,position)!==localSig||u16(header,position+8)!==e.method)
      throw Error('ZIP 本地文件头不匹配 · '+e.name);
    const start=e.offset+30+u16(header,position+26)+u16(header,position+28);
    if(start+e.compressed>limit)throw Error('ZIP 文件数据被截断 · '+e.name);
    return start;
  }
  async function verifyPayloads(archive) {
    if(archive.payloadsVerified)return;
    const ordered=[...archive.entries.values()].sort((a,b)=>a.offset-b.offset), windows=[];
    for(let first=0;first<ordered.length;){
      const start=ordered[first].offset;
      let end=first+1;
      while(end<ordered.length && ordered[end].offset-start+30<=1024*1024 &&
            ordered[end].offset-ordered[end-1].offset<=64*1024)end++;
      windows.push({first,end,start,size:ordered[end-1].offset-start+30});
      first=end;
    }
    for(let i=0;i<windows.length;i+=16){
      await Promise.all(windows.slice(i,i+16).map(async ({first,end,start,size})=>{
        const header=await sliceView(archive.file,start,size);
        for(let j=first;j<end;j++){
          const entry=ordered[j],limit=ordered[j+1]?.offset??archive.directoryOffset;
          entry.payload=verifyHeader(header,entry.offset-start,entry,limit);
        }
      }));
    }
    archive.payloadsVerified=true;
  }
  async function payloadStart(archive,e,limit=archive.directoryOffset) {
    if(archive.payloadsVerified && e.payload!==undefined)return e.payload;
    return verifyHeader(await sliceView(archive.file,e.offset,30),0,e,limit);
  }
  async function packed(archive,e) {
    const start=await payloadStart(archive,e);
    return archive.file.slice(start,start+e.compressed);
  }
  async function packedWriter(archive) {
    if(archive.entries.size<4096)return e=>packed(archive,e);
    await verifyPayloads(archive);
    if(archive.file.size>96*1024*1024)return e=>packed(archive,e);
    const source=new Uint8Array(await archive.file.arrayBuffer());
    return e=>source.subarray(e.payload,e.payload+e.compressed);
  }
  async function read(archive,e) {
    if(e.length>256*1024*1024)throw Error('此文件展开超过 256 MiB · '+e.name);
    const data=await packed(archive,e);
    let bytes;
    if(!e.method)bytes=new Uint8Array(await data.arrayBuffer());
    else {
      const temp=await write([{...e,name:'entry',data}],false);
      const z=await JSZip.loadAsync(temp);
      bytes=await z.file('entry').async('uint8array');
    }
    if(bytes.length!==e.length||crc(bytes)!==e.crc)throw Error('ZIP 文件校验不匹配 · '+e.name);
    return bytes;
  }
  async function replacement(name,bytes,compress,old) {
    let data=bytes,compressed=bytes.length,method=0;
    if(compress&&bytes.length>128){
      const z=new JSZip();z.file('entry',bytes);
      const b=await z.generateAsync({type:'blob',compression:'DEFLATE',compressionOptions:{level:5}});
      const a=await open(b),e=a.entries.get('entry');
      if(e.compressed<compressed){data=await packed(a,e);compressed=e.compressed;method=8;}
    }
    return {name,data,method,compressed,length:bytes.length,crc:crc(bytes),
            time:old?.time||0,date:old?.date||33,attributes:old?.attributes||0};
  }
  async function write(source,align) {
    const bodies=[], directory=[];let pos=0,dirSize=0,count=0;
    for await(const e of source){
      const name=enc.encode(safeName(e.name));
      if(name.length>65535||pos>=max32||e.compressed>=max32||e.length>=max32)throw Error('输出条目超过传统 ZIP/安卓安装包限制');
      const boundary=align&&!e.method?(/^lib\/[^/]+\/[^/]+\.so$/.test(e.name)?16384:4):1;
      const pre=pos+30+name.length;
      let pad=(boundary-pre%boundary)%boundary;
      if(pad>0&&pad<6)pad+=Math.ceil((6-pad)/boundary)*boundary;
      const l=header(30),v=l.view;
      p32(v,0,localSig);p16(v,4,20);p16(v,6,0x800);p16(v,8,e.method);
      p16(v,10,e.time);p16(v,12,e.date);p32(v,14,e.crc);p32(v,18,e.compressed);p32(v,22,e.length);
      p16(v,26,name.length);p16(v,28,pad);bodies.push(l.bytes,name);
      if(pad){const x=header(pad);p16(x.view,0,0xd935);p16(x.view,2,pad-4);p16(x.view,4,boundary);bodies.push(x.bytes);}
      bodies.push(e.data);
      const c=header(46),d=c.view;p32(d,0,centralSig);p16(d,4,0x0314);p16(d,6,20);p16(d,8,0x800);p16(d,10,e.method);
      p16(d,12,e.time);p16(d,14,e.date);p32(d,16,e.crc);p32(d,20,e.compressed);p32(d,24,e.length);
      p16(d,28,name.length);p32(d,38,e.attributes);p32(d,42,pos);directory.push(c.bytes,name);
      pos=pre+pad+e.compressed;dirSize+=46+name.length;count++;
    }
    if(align&&count>max16)throw Error('APK 超过 65,535 个条目，无法用安卓签名工具签署。请导出完整地图 ZIP 或全局修改包。');
    if(pos+dirSize>=max32)throw Error('输出目录偏移超过当前 ZIP 写入上限，可改为导出全局修改包');
    const extended=[];
    if(count>max16){
      const zip64=header(56), view=zip64.view, locator=header(20), loc=locator.view;
      p32(view,0,zip64EndSig);view.setBigUint64(4,44n,true);
      p16(view,12,45);p16(view,14,45);
      view.setBigUint64(24,BigInt(count),true);view.setBigUint64(32,BigInt(count),true);
      view.setBigUint64(40,BigInt(dirSize),true);view.setBigUint64(48,BigInt(pos),true);
      p32(loc,0,zip64LocatorSig);loc.setBigUint64(8,BigInt(pos+dirSize),true);p32(loc,16,1);
      extended.push(zip64.bytes,locator.bytes);
    }
    const end=header(22);p32(end.view,0,endSig);
    p16(end.view,8,Math.min(max16,count));p16(end.view,10,Math.min(max16,count));
    p32(end.view,12,dirSize);p32(end.view,16,pos);
    return new Blob([...bodies,...directory,...extended,end.bytes],{type:'application/octet-stream'});
  }
  return {open,read,packed,packedWriter,write,replacement,safeName};
})();
