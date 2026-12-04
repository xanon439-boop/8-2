import base64
import functools
from http.server import ThreadingHTTPServer
import io
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import threading
import unittest
from zipfile import ZipFile, ZIP_DEFLATED
import zlib

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ServerHandler, SOURCES, fixture_html


NATIVE_FIXTURE = r"""
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
class Maps {
  static void put(Object o,String key,Object value) throws Exception {
    Field f=o.getClass().getDeclaredField(key);f.setAccessible(true);f.set(o,value);
  }
  static Object get(Object o,String key) throws Exception {
    Field f=o.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(o);
  }
  static Object make(String name) throws Exception {
    var c=Class.forName("age.of.civilizations2.jakowski.lukasz."+name).getDeclaredConstructor();
    c.setAccessible(true);return c.newInstance();
  }
  static Object read(byte[] data) throws Exception {
    try (var in=new ObjectInputStream(new ByteArrayInputStream(data))) {return in.readObject();}
  }
  static byte[] serialize(Object value) throws Exception {
    var bytes=new ByteArrayOutputStream();
    try(var out=new ObjectOutputStream(bytes)) {out.writeObject(value);}
    return bytes.toByteArray();
  }
  static Object province(int x, boolean water) throws Exception {
    Object row=make("Province_GameData2"), info=make("Province_Info_GameData3");
    put(row,"lPointsX",new ArrayList<Short>(List.of((short)x,(short)(x+10),(short)(x+10),(short)x)));
    put(row,"lPointsY",new ArrayList<Short>(List.of((short)0,(short)0,(short)10,(short)10)));
    put(row,"iLevelOfPort",water?-2:-1);put(row,"provinceInfo",info);
    put(info,"iRegionID",7);put(info,"iContinentID",3);put(info,"sTerrainTAG","plains");put(info,"fGrowthRate",.3f);
    return row;
  }
  static void ensure(boolean ok) {if(!ok)throw new AssertionError();}
  public static void main(String[] args) throws Exception {
    Path root=Path.of(args[1]);
    if(args[0].equals("make")) {
      try(var out=new DataOutputStream(Files.newOutputStream(root.resolve("original.dat")))) {
        out.writeInt(3);out.writeBoolean(true);
        for(int i=0;i<3;i++) {
          byte[] raw=serialize(province(i*10,i==2));
          var temp=new ByteArrayOutputStream();try(var gzip=new GZIPOutputStream(temp)) {gzip.write(raw);}
          byte[] record=temp.toByteArray();out.writeInt(record.length);out.write(record);
          if(i==0) Files.write(root.resolve("loose0"),raw);
          if(i==1) Files.write(root.resolve("loose1"),serialize(province(35,false)));
        }
      }
      return;
    }
    try (var in=new DataInputStream(Files.newInputStream(root.resolve("edited.dat")))) {
      ensure(in.readInt()==3&&in.readBoolean());
      var records=new ArrayList<Object>();
      for(int i=0;i<3;i++) {
        var gzip=new GZIPInputStream(new ByteArrayInputStream(in.readNBytes(in.readInt())));
        records.add(read(gzip.readAllBytes()));
      }
      Object a=records.get(0),b=records.get(1),sea=records.get(2);
      ensure(((List<?>)get(a,"lPointsX")).get(0).equals((short)-2));
      ensure(((List<?>)get(a,"lNeighboringProvinces")).equals(List.of((short)1)));
      ensure(((List<?>)get(b,"lNeighboringSeaProvinces")).equals(List.of((short)2)));
      ensure(((List<?>)get(sea,"lNeighboringProvinces")).equals(List.of((short)1)));
      ensure(get(b,"iLevelOfPort").equals(0));ensure(get(sea,"iLevelOfPort").equals(-2));
      ensure(get(get(a,"provinceInfo"),"iRegionID").equals(11));
      ensure(get(((List<?>)get(a,"lProvinceBorder")).get(0),"withProvinceID").equals(1));
    }
    try(var pack=new DataInputStream(Files.newInputStream(root.resolve("edited.pack")))) {
      ensure(pack.readInt()==3&&pack.readInt()==0);
      var mask=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(pack.readNBytes(pack.readInt()))));
      ensure(mask.readInt()==12&&mask.readInt()==10&&mask.readInt()==2);
      ensure(mask.readAllBytes().length==240);
    }
  }
}
"""


def append_script(doc, text):
    import re
    match = re.search(r'(<script id="page-events" type="application/octet-stream">)([^<]+)(</script>)', doc)
    frame = base64.b64decode(match[2], validate=True).decode()
    close = frame.rindex("</script></html>")
    patched = frame[:close] + "\n" + text + "\n" + frame[close:]
    return doc[:match.start(2)] + base64.b64encode(patched.encode()).decode() + doc[match.end(2):]


class GlobalMapTest(unittest.TestCase):
    def test_real_native_geometry_and_packed_masks(self):
        jar = os.environ.get("STUDIO_GAME_JAR")
        if not jar:
            self.skipTest("Set STUDIO_GAME_JAR to the translated game DEX JAR")
        with tempfile.TemporaryDirectory(prefix="studio-global-map-") as folder:
            path = Path(folder)
            fixture = path / "Maps.java"
            fixture.write_text(NATIVE_FIXTURE, encoding="utf-8")
            self.run_java(fixture, path, jar, "make")
            html = append_script(fixture_html(), (SOURCES / "global_map.js").read_text(encoding="utf-8"))
            (path / "studio.html").write_text(html, encoding="utf-8")
            server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler,directory=folder))
            threading.Thread(target=server.serve_forever,daemon=True).start()
            try:
                self.check_browser(f"http://127.0.0.1:{server.server_port}",path)
                self.run_java(fixture,path,jar,"check")
            finally:
                server.shutdown()
                server.server_close()

    def test_author_6596_map_and_earth_index(self):
        original = os.environ.get("STUDIO_EARTH_GAME")
        if not original:
            self.skipTest("Set STUDIO_EARTH_GAME to the author's Earth assets ZIP")
        with tempfile.TemporaryDirectory(prefix="studio-real-earth-") as folder:
            path=Path(folder)
            html=append_script(fixture_html(), (SOURCES/"global_map.js").read_text(encoding="utf-8"))
            (path/"studio.html").write_text(html,encoding="utf-8")
            server=ThreadingHTTPServer(("127.0.0.1",0),functools.partial(ServerHandler,directory=folder))
            threading.Thread(target=server.serve_forever,daemon=True).start()
            try:
                self.check_author_earth(f"http://127.0.0.1:{server.server_port}",original,path)
                if jar:=os.environ.get("STUDIO_GAME_JAR"):
                    self.verify_earth_index_with_game(path,jar)
            finally:
                server.shutdown()
                server.server_close()

    def check_author_earth(self,url,original,path):
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium",args=["--no-sandbox"])
            page=browser.new_page()
            errors=[]
            page.on("pageerror",lambda error:errors.append(str(error)))
            page.goto(url+"/studio.html")
            page.wait_for_function("document.querySelectorAll('iframe').length===2 && /草稿/.test(document.querySelector('#draft').textContent)")
            page.locator("#events").click()
            event=page.frames[2]
            event.evaluate("""()=>{
              const panel=document.createElement('div'), loader=document.createElement('input');
              loader.type='file';loader.id='earth-zip';panel.id='earth-test';
              document.body.prepend(panel,loader);
              const render=globalMapPanel;
              globalMapPanel=(node,model)=>{globalThis.authorModel=model;render(node,model)};
            }""")
            event.locator("#earth-zip").set_input_files(original)
            self.assertTrue(event.evaluate("""async()=>{
              const result=await globalLoad(document.querySelector('#earth-zip').files[0]);
              globalMap(document.querySelector('#earth-test'),'地图与省界');return result;
            }"""))
            panel=event.locator("#earth-test")
            panel.get_by_label("地图省份源",exact=True).select_option(label="map/Earth/data/Earth_6596.dat")
            panel.get_by_role("button",name="打开地图",exact=True).click()
            expect(panel.get_by_label("当前省份编号",exact=True)).to_be_visible(timeout=90000)
            before=event.evaluate("""()=>{
              const m=authorModel,id=m.ids.find(id=>{
                const a=m.attributes(id);
                return id>10&&a.port>=0&&m.neighbors(id,true).length>0&&m.points(id).length>=5&&m.points(id).length<45;
              });
              return {source:m.source.path,count:m.ids.length,id,portX:m.attributes(id).portX,points:m.points(id),shape:studioMapStableGeometry(m)};
            }""")
            self.assertEqual(before["source"],"map/Earth/data/Earth_6596.dat")
            self.assertEqual(before["count"],6596)
            self.assertEqual(before["shape"],"afe27708bf02fd6")
            self.assertIsNotNone(before["id"])
            current=panel.get_by_label("当前省份编号",exact=True)
            current.fill(str(before["id"]));current.dispatch_event("change")
            outline=panel.get_by_label("省界顶点（每行 X,Y）",exact=True)
            outline.fill(outline.input_value()+"\n ")
            current.fill(str(before["id"]+1));current.dispatch_event("change")
            expect(panel.get_by_role("status")).to_contain_text("请先保存或放弃当前省界修改")
            expect(current).to_have_value(str(before["id"]))
            panel.get_by_role("button",name="放弃当前省界草稿",exact=True).click()
            port=panel.get_by_label("港口 X 偏移",exact=True);port.fill(str(before["portX"]+1))
            panel.get_by_role("button",name="保存当前省份设置",exact=True).click()
            expect(panel.get_by_role("status")).to_have_text("已保存到全局资源工作区。",timeout=60000)
            after_port=event.evaluate("""()=>{
              const prefix='map/Earth/data/';
              return [...studioGlobal.edits.keys()].map(path=>path.slice(prefix.length)).sort();
            }""")
            self.assertEqual(set(after_port)-{"Earth_6596.idx"},{"Earth_6596.dat","provinces/"+str(before["id"])})
            self.assertTrue(event.evaluate("async()=>{const base='map/Earth/data/', raw=await globalRead(base+'Earth_6596.dat'), index=await globalRead(base+'Earth_6596.idx'); return studioEarthIndexRows(index,globalMapReadPack(raw),raw.length).length===6596}"))
            points=before["points"]
            points[0][0]-=1
            panel.get_by_label("省界顶点（每行 X,Y）",exact=True).fill("\n".join(f"{x},{y}" for x,y in points))
            panel.get_by_role("button",name="保存省界与派生数据",exact=True).click()
            expect(panel.get_by_role("status")).to_have_text("已保存到全局资源工作区。",timeout=120000)
            after=event.evaluate("""async id=>{
              const m=authorModel,base='map/Earth/data/', dat=await globalRead(base+'Earth_6596.dat'),
               idx=await globalRead(base+'Earth_6596.idx'), packed=globalMapReadPack(dat),
               index=studioEarthIndexRows(idx,packed,dat.length),
               loose=await globalRead(base+'provinces/'+id), raw=await globalMapTransform(packed.parts.get(id),'gzip'),
               compatible=JSON.parse(new TextDecoder().decode(await globalRead(base+'studio-map-layout.json'))),
               mask=await globalRead(base+'scales/provinces/1/'+id);
              return {portX:m.attributes(id).portX,points:m.points(id),identical:sameBytes(raw,loose),
               indexLen:index.length,compatible,shape:studioMapStableGeometry(m),mask:!!mask,
               changed:[...studioGlobal.edits.keys()]};
            }""",before["id"])
            self.assertEqual(after["portX"],before["portX"]+1)
            self.assertEqual(after["points"],points)
            self.assertTrue(after["identical"])
            self.assertTrue(after["mask"])
            self.assertEqual(after["indexLen"],6596)
            self.assertEqual(after["compatible"],{"version":1,"map":"Earth","provinces":6596,
                "shape":after["shape"],"previous":[before["shape"]]})
            self.assertNotEqual(after["shape"],before["shape"])
            self.assertFalse(any("/scenarios/" in name for name in after["changed"]))
            print(f"Earth {before['id']} shape {before['shape']} -> {after['shape']}, {len(after['changed'])} parts")
            for filename in ["Earth_6596.dat","Earth_6596.idx","studio-map-layout.json",
                             "scales/provinces/1/"+str(before["id"])]:
                contents=event.evaluate("""async name=>{
                   const raw=await globalRead('map/Earth/data/'+name),parts=[];
                   for(let i=0;i<raw.length;i+=24576) parts.push(btoa(String.fromCharCode(...raw.subarray(i,i+24576))));
                   return parts.join('');
                }""",filename)
                (path/filename.split("/")[-1]).write_bytes(base64.b64decode(contents))
            (path/"record.txt").write_text(str(before["id"]))
            if folder:=os.environ.get("STUDIO_EARTH_ARTIFACTS"):
                output=Path(folder);output.mkdir(parents=True,exist_ok=True)
                for name in ["Earth_6596.dat","Earth_6596.idx","studio-map-layout.json","record.txt"]:
                    (output/name).write_bytes((path/name).read_bytes())
            self.assertEqual(errors,[])

    def verify_earth_index_with_game(self,path,jar):
        shim=path/"CFG.java"
        shim.write_text("""package age.of.civilizations2.jakowski.lukasz;
import java.io.*;
public final class CFG {
  static Object deserialize(byte[] bytes) throws Exception {
    try (var in=new ObjectInputStream(new ByteArrayInputStream(bytes))) {return in.readObject();}
  }
}
""",encoding="utf-8")
        # Only bypass CFG's GL/audio initialization; Table and its hash/mask methods come from the actual game.
        proof=path/"EarthIndexProof.java"
        proof.write_text("""import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.lang.reflect.*;
import java.nio.file.*;
class EarthIndexProof {
  public static void main(String[] args) throws Exception {
    Path root=Path.of(args[0]);
    int found=javax.tools.ToolProvider.getSystemJavaCompiler().run(null,null,null,"-d",args[0],root.resolve("CFG.java").toString());
    if(found!=0)throw new AssertionError();
    var fs=com.badlogic.gdx.Files.class;
    Gdx.files=(com.badlogic.gdx.Files)Proxy.newProxyInstance(fs.getClassLoader(),new Class[]{fs},
        (o,m,a)->new FileHandle(root.resolve(a[0].toString()).toFile()));
    int changed=Integer.parseInt(Files.readString(root.resolve("record.txt")));
    Class<?> type=Class.forName("age.of.civilizations2.jakowski.lukasz.EarthAlignment386$Table");
    var constructor=type.getDeclaredConstructor(FileHandle.class,FileHandle.class);constructor.setAccessible(true);
    Object table=constructor.newInstance(new FileHandle(root.resolve("Earth_6596.idx").toFile()),
        new FileHandle(root.resolve("Earth_6596.dat").toFile()));
    var original=type.getDeclaredMethod("original",int.class);original.setAccessible(true);
    var points=type.getDeclaredField("points");points.setAccessible(true);
    var edges=type.getDeclaredField("edges");edges.setAccessible(true);
    var masks=type.getDeclaredField("mask");masks.setAccessible(true);
    var alignment=Class.forName("age.of.civilizations2.jakowski.lukasz.EarthAlignment386");
    var province=Class.forName("age.of.civilizations2.jakowski.lukasz.Province_GameData2");
    var pointHash=alignment.getDeclaredMethod("pointHash",province);pointHash.setAccessible(true);
    var edgeHash=alignment.getDeclaredMethod("edgeHash",province);edgeHash.setAccessible(true);
    var matches=alignment.getDeclaredMethod("matches",type,int.class,int.class,byte[].class);matches.setAccessible(true);
    for(int id:new int[]{0,Math.max(0,changed-1),changed,Math.min(changed+1,6595),4396,4397,6595}) {
      Object row=original.invoke(table,id);
      if(!pointHash.invoke(null,row).equals(((long[])points.get(table))[id])||
         !edgeHash.invoke(null,row).equals(((long[])edges.get(table))[id]))throw new AssertionError("geometry "+id);
    }
    if(((int[][])masks.get(table))[changed]!=null&&!Boolean.TRUE.equals(matches.invoke(null,table,changed,0,
        Files.readAllBytes(root.resolve(Integer.toString(changed))))))throw new AssertionError("CIM "+changed);
    System.out.println("PASS actual EarthAlignment386.Table reader "+changed);
  }
}
""",encoding="utf-8")
        process=subprocess.run(["java","-cp",str(path)+os.pathsep+jar,str(proof),str(path)],capture_output=True,text=True)
        self.assertEqual(process.returncode,0,process.stdout+process.stderr)

    def run_java(self, source, path, jar, action):
        process = subprocess.run(["java","-cp",jar,str(source),action,str(path)],capture_output=True,text=True)
        self.assertEqual(process.returncode,0,process.stdout+process.stderr)

    def check_browser(self,url,path):
        mask = zlib.compress(struct.pack(">III",10,10,2) + (b"\xff\xff"*100))
        mask_pack = struct.pack(">I",3) + b"".join(struct.pack(">II",i,len(mask))+mask for i in range(3))
        files = {
            "assets/map/Earth/data/Earth.dat": (path/"original.dat").read_bytes(),
            "assets/map/Earth/data/provinces/0": (path/"loose0").read_bytes(),
            "assets/map/Earth/data/provinces/1": (path/"loose1").read_bytes(),
            "assets/map/Earth/data/regions": "0;1;2\n",
            "assets/map/Earth/data/scales/provinces/Age_of_Civilizations": "1;",
            "assets/map/Earth/data/scales/provinces/provinces_1.pack": mask_pack,
        }
        archive = io.BytesIO()
        with ZipFile(archive,"w",ZIP_DEFLATED) as zipper:
            for key, value in files.items():
                zipper.writestr(key,value)
        with sync_playwright() as playwright:
            browser=playwright.chromium.launch(executable_path="/usr/bin/chromium",args=["--no-sandbox"])
            page=browser.new_page()
            errors=[]
            page.on("pageerror",lambda error:errors.append(str(error)))
            page.goto(url+"/studio.html")
            page.wait_for_function("document.querySelectorAll('iframe').length===2 && /草稿/.test(document.querySelector('#draft').textContent)")
            page.locator("#events").click()
            event=page.frames[2]
            event.evaluate("""async b64=>{
                await globalLoad(new File([Uint8Array.from(atob(b64),s=>s.charCodeAt(0))],'native-map.zip'));
                const panel=document.createElement('div');panel.id='test-map';document.body.prepend(panel);
                globalMap(panel,'地图与省界');
            }""",base64.b64encode(archive.getvalue()).decode())
            event.get_by_role("button",name="打开地图",exact=True).click()
            map_view=event.locator("#test-map")
            field=map_view.get_by_label("省界顶点（每行 X,Y）",exact=True)
            expect(field).to_have_value("0,0\n10,0\n10,10\n0,10")
            count=event.evaluate("""async()=>{
                const collected=[];
                const count=await studioGlobalGeometry('Earth',3,point=>collected.push(point));
                try {await studioGlobalGeometry('Earth',2,()=>{throw Error('called unexpectedly')})}
                catch(error) {if (!error.message.includes('地图版本不符')) throw error}
                return [count,collected.map(p=>[p.id,p.region,p.sea])];
            }""")
            self.assertEqual(count,[3,[[0,7,False],[1,7,False],[2,7,True]]])

            selected=map_view.get_by_label("批改省份编号",exact=True)
            selected.fill("0,1")
            selected.dispatch_event("change")
            map_view.get_by_role("button",name="按共享省界自动连接",exact=True).click()
            status=map_view.get_by_role("status")
            expect(status).to_have_text("已保存到全局资源工作区。")
            field.fill("-2,0\n10,0\n10,10\n0,10")
            map_view.get_by_role("button",name="保存省界与派生数据",exact=True).click()
            expect(status).to_have_text("已保存到全局资源工作区。")
            self.assertEqual(event.evaluate("async()=> (await globalMapOpen(globalMapSources()[0])).points(0)[0][0]"),-2)
            region=map_view.get_by_label("地区编号",exact=True)
            region.fill("11")
            map_view.get_by_role("button",name="保存当前省份设置",exact=True).click()
            expect(status).to_have_text("已保存到全局资源工作区。")
            self.assertEqual(event.evaluate("async()=> (await globalMapOpen(globalMapSources()[0])).attributes(0).region"),11)
            self.assertEqual(event.evaluate("""async()=>{
                const loose=await globalRead('map/Earth/data/provinces/1');
                const text=new TextDecoder().decode(await globalRead('map/Earth/data/regions'));
                return [globalMapCoordinates(Wire.parse(loose).root)[0][0],text];
            }"""),[35,"0;1;2\n"])
            for file,key in [("edited.dat","map/Earth/data/Earth.dat"),("edited.pack","map/Earth/data/scales/provinces/provinces_1.pack")]:
                (path/file).write_bytes(bytes(event.evaluate("async key=>Array.from(await globalRead(key))",key)))
            confirms=[]
            def confirm(dialog):
                confirms.append(dialog.message)
                dialog.accept()
            page.on("dialog",confirm)
            map_view.get_by_role("button",name="清除整张地图的所有连接",exact=True).click()
            expect(status).to_have_text("已保存到全局资源工作区。")
            self.assertEqual(len(confirms),2)
            self.assertEqual(event.evaluate("""async()=>{
                const model=await globalMapOpen(globalMapSources()[0]);
                return model.ids.map(id=>[model.neighbors(id),model.neighbors(id,true),
                    model.attributes(id).port,of(model.row(id),'lProvinceBorder').length]);
            }"""),[[[],[],-1,0],[[],[],-1,0],[[],[],-2,0]])
            self.assertTrue(event.evaluate("async()=>globalUndo()"))
            self.assertEqual(event.evaluate("async()=> (await globalMapOpen(globalMapSources()[0])).neighbors(1,true)"),[2])
            self.assertEqual(errors,[])


if __name__=="__main__":
    unittest.main()
