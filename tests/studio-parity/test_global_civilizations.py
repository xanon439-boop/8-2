import base64
import functools
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import io
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import tempfile
import threading
import unittest
from zipfile import ZipFile, ZIP_DEFLATED
import zlib

from playwright.sync_api import expect, sync_playwright


ROOT = Path(__file__).resolve().parents[2]
SOURCES = ROOT / "tools/studio-parity"
BASE = ROOT / "release/v399s3-editor-interop/剧本制作台_模组兼容版.apk"


def image(width, height, color):
    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))

    lines = (b"\0" + bytes(color) * width) * height
    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
            + chunk(b"IDAT", zlib.compress(lines)) + chunk(b"IEND", b""))


def fixture_zip():
    files = {
        "assets/game/leaders/Age_of_Civilizations": "base;",
        "assets/game/civilizations_editor/Age_of_Civilizations": "old;",
        "assets/game/flags_editor/divisions.json": json.dumps({"Division": [{"sName": "full", "iLayers": 1}]}),
        "assets/game/flags_editor/overlays.json": json.dumps({"Overlay": [{"iOverlayID": 7}]}),
        "assets/game/flags_editor/divisions/full_0.png": image(68, 44, [255, 255, 255, 255]),
        "assets/game/flags_editor/overlays/7.png": image(10, 10, [255, 255, 255, 255]),
    }
    output = io.BytesIO()
    with ZipFile(output, "w", ZIP_DEFLATED) as archive:
        for path, value in files.items():
            archive.writestr(path, value)
    return output.getvalue()


def fixture_html():
    with ZipFile(BASE) as archive:
        text = archive.read("assets/studio.html").decode("utf-8")
    match = re.search(r'(<script id="page-events" type="application/octet-stream">)([^<]+)(</script>)', text)
    frame = base64.b64decode(match[2], validate=True).decode("utf-8")
    parts = [SOURCES / f"{name}.js" for name in ("global_zip", "global_workspace", "global_civilizations")]
    code = "\n".join(path.read_text(encoding="utf-8") for path in parts)
    pos = frame.rindex("</script></html>")
    frame = frame[:pos] + "\n" + code + "\n" + frame[pos:]
    return text[:match.start(2)] + base64.b64encode(frame.encode()).decode() + text[match.end(2):]


class ServerHandler(SimpleHTTPRequestHandler):
    def log_message(self, *_):
        pass


class GlobalCivilizationsTest(unittest.TestCase):
    def test_native_editor_files(self):
        with tempfile.TemporaryDirectory(prefix="studio-global-civ-") as folder:
            path = Path(folder)
            (path / "studio.html").write_text(fixture_html(), encoding="utf-8")
            server = ThreadingHTTPServer(("127.0.0.1",0), functools.partial(ServerHandler,directory=folder))
            threading.Thread(target=server.serve_forever,daemon=True).start()
            try:
                self.check_workbench(f"http://127.0.0.1:{server.server_port}",path)
            finally:
                server.shutdown()
                server.server_close()

    def check_workbench(self, url, path):
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium",args=["--no-sandbox"])
            page = browser.new_page()
            errors = []
            page.on("pageerror", lambda error: errors.append(str(error)))
            page.goto(url + "/studio.html")
            page.wait_for_function("document.querySelectorAll('iframe').length===2 && /草稿/.test(document.querySelector('#draft').textContent)")
            page.locator("#events").click()
            event = page.frames[2]
            data = base64.b64encode(fixture_zip()).decode()
            self.assertTrue(event.evaluate("""async b64=>{
                const archive=new File([Uint8Array.from(atob(b64),s=>s.charCodeAt(0))],'author.zip');
                return await globalLoad(archive);
            }""",data))
            self.assertEqual(event.evaluate(r"""()=>{
                const raw='RUS2=原名\r\nR\\u0055S2   :  生效\\\r\n\t 名\\t\\b\\=  \r\nNAT 单项';
                const renamed=' 新名\\结尾 \t\n';
                const edited=globalCivData.propertySet(raw,'RUS2',renamed);
                return [globalCivData.propertyName(raw,'RUS2'),globalCivData.propertyName(edited,'RUS2'),
                    globalCivData.propertyName(edited,'NAT'),edited.startsWith('RUS2=原名\r\n')];
            }"""), ["生效名\t\b=  ", " 新名\\结尾 \t\n", "单项", True])

            def section(name):
                event.evaluate("""name=>{
                    document.querySelector('#test-section')?.remove();
                    const section=document.createElement('div');section.id='test-section';
                    document.body.prepend(section);
                    return globalCivilizations(section,name);
                }""",name)

            def saved():
                expect(event.get_by_role("status").filter(has_text="已保存到全局资源工作区")).to_be_visible()

            section("文明")
            event.get_by_label("文明标签",exact=True).fill("ZTest")
            event.get_by_label("文明名称",exact=True).fill("自定义文明")
            event.get_by_label("地图颜色",exact=True).fill("#123456")
            event.get_by_role("button",name="保存文明",exact=True).click()
            saved()
            self.assertEqual(event.evaluate("""async()=>{
                const base='game/civilizations_editor/ZTest/ZTest';
                const data=Wire.parse(await globalRead(base)).root;
                return [classId(data),val(data,'sCivTag'),val(data,'iR'),val(data,'iG'),val(data,'iB'),
                  new TextDecoder().decode(await globalRead(base+'_NM'))];
            }"""),["Civilization_GameData3","ZTest",18,52,86,"自定义文明"])

            section("旗帜")
            event.get_by_label("分区颜色 1",exact=True).fill("#009966")
            event.get_by_role("button",name="添加图形",exact=True).click()
            event.get_by_role("button",name="添加图形",exact=True).click()
            event.get_by_label("图形颜色",exact=True).nth(0).fill("#fe0000")
            event.get_by_label("图形颜色",exact=True).nth(1).fill("#0055eb")
            event.get_by_role("button",name="下移一层",exact=True).nth(1).click()
            event.get_by_role("button",name="保存旗帜设计",exact=True).click()
            saved()
            self.assertEqual(event.evaluate("""async()=>{
                const base='game/civilizations_editor/ZTest/ZTest';
                const art=globalCivData.readFlag(await globalRead(base+'_FD'));
                const bitmap=await createImageBitmap(new Blob([await globalRead(base+'_FLH.png')]));
                const canvas=document.createElement('canvas');canvas.width=68;canvas.height=44;
                const context=canvas.getContext('2d');context.drawImage(bitmap,0,0);
                return [art.overlays.map(row=>[row.id,row.color]),bitmap.width,bitmap.height,
                  Array.from(context.getImageData(34,22,1,1).data)];
            }"""),[[[0,"#0055eb"],[0,"#fe0000"]],68,44,[254,0,0,255]])

            for quality in ("普通", "高清"):
                event.get_by_label("替换" + quality + " PNG", exact=True).set_input_files({
                    "name": "replacement.png", "mimeType": "image/png",
                    "buffer": image(68,44,[202,10,173,255]),
                })
            event.get_by_role("button",name="保存导入的旗帜图片",exact=True).click()
            pixel = "canvas=>[...canvas.getContext('2d').getImageData(canvas.width/2,canvas.height/2,1,1).data]"
            actual = ["已保存的普通旗帜", "已保存的高清旗帜"]
            for name in actual:
                event.wait_for_function("""name=>{
                    const canvas=document.querySelector('canvas[aria-label="'+name+'"]');
                    return canvas && canvas.getContext('2d').getImageData(canvas.width/2,canvas.height/2,1,1).data[0]===202;
                }""",arg=name)
                self.assertEqual(event.get_by_label(name,exact=True).evaluate(pixel),[202,10,173,255])
            section("旗帜")
            for name in actual:
                self.assertEqual(event.get_by_label(name,exact=True).evaluate(pixel),[202,10,173,255])
            self.assertEqual(event.get_by_label("旗帜设计草稿",exact=True).evaluate(pixel),[254,0,0,255])

            section("领导人")
            event.get_by_label("领导人文件名",exact=True).fill("studio-leader")
            event.get_by_label("领导人姓名",exact=True).fill("制作台人物")
            event.get_by_label("任职文明标签（分号分隔）",exact=True).fill("ZTest;GER")
            event.get_by_label("导入肖像 PNG",exact=True).set_input_files({
                "name":"portrait.png","mimeType":"image/png","buffer":image(21,32,[10,20,40,255]),
            })
            event.get_by_role("button",name="保存领导人",exact=True).click()
            saved()
            self.assertEqual(event.evaluate("""async()=>{
                const doc=Wire.parse(await globalRead('game/leaders/studio-leader')).root,
                 person=get(doc,'leaderOfCiv');
                return [val(person,'sName'),val(person,'sImage'),of(doc,'sCivs').map(row=>row.s),
                 new TextDecoder().decode(await globalRead('game/leaders/Age_of_Civilizations'))];
            }"""),["制作台人物","studio-leader.png",["ZTest","GER"],"base;studio-leader;"])
            files = {
                "civ": "game/civilizations_editor/ZTest/ZTest",
                "flag": "game/civilizations_editor/ZTest/ZTest_FD",
                "leader": "game/leaders/studio-leader",
            }
            for name, file in files.items():
                (path / name).write_bytes(bytes(event.evaluate("async file=>Array.from(await globalRead(file))",file)))
            self.assertEqual(errors,[])
        if jar := os.environ.get("STUDIO_GAME_JAR"):
            self.verify_java(path,jar)

    def test_author_game_archive(self):
        original = os.environ.get("STUDIO_GLOBAL_GAME")
        if not original:
            self.skipTest("Set STUDIO_GLOBAL_GAME to the author's game resources ZIP")
        with tempfile.TemporaryDirectory(prefix="studio-author-game-") as folder:
            path=Path(folder)
            html=fixture_html()
            script=re.search(r'(<script id="page-events" type="application/octet-stream">)([^<]+)(</script>)',html)
            frame=base64.b64decode(script[2],validate=True).decode()
            declarations="const studioDecoder=new TextDecoder('utf-8', {fatal:true});\n"
            frame=frame.replace("</script></html>",declarations+"</script></html>")
            html=html[:script.start(2)]+base64.b64encode(frame.encode()).decode()+html[script.end(2):]
            (path/"studio.html").write_text(html,encoding="utf-8")
            server=ThreadingHTTPServer(("127.0.0.1",0),functools.partial(ServerHandler,directory=folder))
            threading.Thread(target=server.serve_forever,daemon=True).start()
            try:
                self.check_author_archive(f"http://127.0.0.1:{server.server_port}",original)
            finally:
                server.shutdown()
                server.server_close()

    def check_author_archive(self,url,original):
        with sync_playwright() as tools:
            browser=tools.chromium.launch(executable_path="/usr/bin/chromium",args=["--no-sandbox"])
            page=browser.new_page()
            errors=[]
            page.on("pageerror",lambda error:errors.append(str(error)))
            page.goto(url+"/studio.html")
            page.wait_for_function("document.querySelectorAll('iframe').length===2 && /草稿/.test(document.querySelector('#draft').textContent)")
            page.locator("#events").click()
            event=page.frames[2]
            event.evaluate("""()=>{
              const input=document.createElement('input');input.id='real-game';input.type='file';document.body.prepend(input);
            }""")
            event.locator("#real-game").set_input_files(original)
            self.assertTrue(event.evaluate("async()=>globalLoad(document.querySelector('#real-game').files[0])"))
            self.assertGreater(event.evaluate("globalFiles().length"),7000)
            def section(name):
                event.evaluate("""name=>{
                  document.querySelector('#author-section')?.remove();
                  const section=document.createElement('article');section.id='author-section';document.body.prepend(section);
                  return globalCivilizations(section,name);
                }""",name)
                return event.locator("#author-section")
            def saved(panel):
                expect(panel.get_by_role("status").filter(has_text="已保存到全局资源工作区")).to_be_visible(timeout=60000)
            tag="1544372214811aiomucxo"
            path="game/civilizations_editor/"+tag+"/"+tag
            panel=section("文明")
            panel.get_by_label("文明资源",exact=True).select_option(label=tag+" · 自定义")
            expect(panel.get_by_label("文明名称",exact=True)).to_have_value("Kościuszko Uprising")
            panel.get_by_label("地图颜色",exact=True).fill("#6a365a")
            panel.get_by_role("button",name="保存文明",exact=True).click()
            saved(panel)
            self.assertEqual(event.evaluate("""async()=>new TextDecoder().decode(await globalRead(
              'game/civilizations_editor/Age_of_Civilizations'))"""),tag+";1545230833259lgloyyzg;")
            self.assertFalse(event.evaluate("path=>studioGlobal.edits.has(path)",path+"_NM"))

            panel=section("旗帜")
            event.evaluate("""path=>{
              const read=globalRead;
              let resume;
              const paused=new Promise(resolve=>{resume=resolve});
              globalRead=async name=>{if(name===path+'_FD')await paused;return read(name);};
              window.resumeFlagRead=()=>{globalRead=read;resume();};
            }""",path)
            try:
                panel.get_by_label("旗帜所属文明",exact=True).select_option(label=tag+" · 自定义")
                expect(panel.get_by_label("图形颜色",exact=True)).to_have_count(0)
                expect(panel.get_by_role("button",name="保存旗帜设计",exact=True)).to_have_count(0)
            finally:
                event.evaluate("window.resumeFlagRead()")
            expect(panel.locator("legend").first).to_have_text("图形 1")
            first=panel.get_by_label("图形编号",exact=True).first
            expect(first).to_have_value("9")
            root_ordinal=event.evaluate("async()=> (await globalCivFlagCatalogs()).graphics[9].name")
            self.assertTrue(root_ordinal.startswith("over"))
            panel.get_by_label("图形颜色",exact=True).first.fill("#6197ef")
            panel.get_by_role("button",name="保存旗帜设计",exact=True).click()
            saved(panel)
            self.assertEqual(event.evaluate("""async path=>{
              const flag=globalCivData.readFlag(await globalRead(path+'_FD'));
              const normal=await createImageBitmap(new Blob([await globalRead(path+'_FL.png')]));
              const high=await createImageBitmap(new Blob([await globalRead(path+'_FLH.png')]));
              return [flag.overlays[0].id,flag.overlays[0].color,normal.width,normal.height,high.width,high.height];
            }""",path),[9,"#6197ef",27,18,68,44])

            panel.get_by_label("旗帜所属文明",exact=True).select_option(label="GER")
            panel.get_by_label("旗帜政体变体",exact=True).select_option("_工")
            panel.get_by_label("替换普通 PNG",exact=True).set_input_files({
              "name":"flag.png","mimeType":"image/png","buffer":image(27,18,[37,82,64,255]),
            })
            panel.get_by_role("button",name="保存导入的旗帜图片",exact=True).click()
            saved(panel)
            self.assertTrue(event.evaluate("studioGlobal.edits.has('game/flags/GER_工.png')"))

            panel=section("领导人")
            person="1753190449114rjmqknxp"
            panel.get_by_label("领导人资料",exact=True).select_option(person)
            expect(panel.get_by_label("领导人姓名",exact=True)).to_have_value("皮埃尔·莫那特")
            expect(panel.get_by_label("肖像文件名",exact=True)).to_have_value("mnt.png")
            panel.get_by_label("副手姓名",exact=True).fill("新任副手")
            panel.get_by_label("简介",exact=True).fill("新版人物资料")
            panel.get_by_role("button",name="保存领导人",exact=True).click()
            saved(panel)
            patch=event.evaluate("""async()=>{
              globalThis.testAuthorPatch=new File([await globalPatch()],'author-mod.zip');
              const archive=await studioZip.open(testAuthorPatch);
              const manifest=JSON.parse(new TextDecoder().decode(await studioZip.read(archive,archive.entries.get('global-assets.json'))));
              return manifest.files.map(row=>row.path);
            }""")
            self.assertEqual(set(patch),{path,path+"_FD",path+"_FL.png",path+"_FLH.png",
                "game/civilizations_editor/Age_of_Civilizations","game/flags/GER_工.png","game/leaders/"+person})
            page.on("dialog",lambda dialog:dialog.accept())
            reopened=event.evaluate("""async()=>{
              if (!await globalLoad(document.querySelector('#real-game').files[0])) return false;
              return await globalApplyPatch(testAuthorPatch);
            }""")
            self.assertTrue(reopened)
            self.assertEqual(event.evaluate("""async tag=>{
              const row=globalCivData.readType(await globalRead('game/leaders/'+tag),['Leader_GameData']);
              const person=get(row,'leaderOfCiv');
              return [val(person,'deputyName'),val(person,'sDesc'),val(person,'sImage')];
            }""",person),["新任副手","新版人物资料","mnt.png"])
            self.assertEqual(errors,[])

    def verify_java(self, path, jar):
        probe = path / "GlobalAssetsCheck.java"
        probe.write_text(r"""
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
public class GlobalAssetsCheck {
  static Object get(Object o,String key) throws Exception {
    Field field=o.getClass().getDeclaredField(key);field.setAccessible(true);return field.get(o);
  }
  static Object read(Path path) throws Exception {
    try (var f=new ObjectInputStream(Files.newInputStream(path))) {return f.readObject();}
  }
  static void ensure(boolean valid) {if(!valid)throw new AssertionError();}
  public static void main(String[] args) throws Exception {
    Path base=Path.of(args[0]);
    Object civ=read(base.resolve("civ")), flag=read(base.resolve("flag")), leader=read(base.resolve("leader"));
    ensure(get(civ,"sCivTag").equals("ZTest") && get(civ,"iR").equals(18));
    ensure(get(get(civ,"sr_GameData"),"lColors") instanceof List && get(flag,"iDivisionID").equals(0));
    var overlays=(List<?>)get(flag,"lOverlays");
    ensure(overlays.size()==2 && get(get(overlays.get(1),"oColor"),"fR").equals((float)254/255));
    Object person=get(leader,"leaderOfCiv");
    ensure(get(person,"sName").equals("制作台人物") && get(person,"Year").equals(1900));
    ensure(get(leader,"sCivs").equals(List.of("ZTest","GER")));
  }
}
""", encoding="utf-8")
        result = subprocess.run(["java","-cp",jar,str(probe),str(path)],capture_output=True,text=True)
        self.assertEqual(result.returncode,0,result.stdout+result.stderr)


if __name__ == "__main__":
    unittest.main()
