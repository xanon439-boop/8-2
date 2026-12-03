#!/usr/bin/env python3

import argparse
import base64
import functools
import hashlib
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import io
import json
from pathlib import Path
import re
import struct
import tempfile
import threading
from zipfile import ZipFile, ZIP_DEFLATED

from playwright.sync_api import expect, sync_playwright

from build import APK_SHA256, ASSET, build

REPO = Path(__file__).resolve().parents[2]
PROJECT = "assets/map/Earth/scenarios/kaissreich/"
FOCUS = PROJECT + "kaissreich_FOCUSES.json"
NATIVE = PROJECT + "events/kaissreich_E"
SHARED = "assets/frontline/focuses.json"
ICON = PROJECT + "studio-assets/focus/custom.png"
PNG = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aEEcAAAAASUVORK5CYII=")


def zip_bytes(entries):
    output = io.BytesIO()
    with ZipFile(output, "w", ZIP_DEFLATED) as archive:
        for key, value in entries.items():
            archive.writestr(key, value)
    return output.getvalue()


def unzip(data):
    with ZipFile(io.BytesIO(data)) as archive:
        return {key: archive.read(key) for key in archive.namelist() if not key.endswith("/")}


def parse_focus(data):
    return json.loads(re.sub(r"^[ \t]*//[^\r\n]*", "", data.decode("utf-8-sig"), flags=re.M))


def file_input(locator, data, name="project.zip"):
    locator.set_input_files({"name": name, "mimeType": "application/zip", "buffer": data})


def launch(browser, url, candidate):
    page = browser.new_page()
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    page.goto(f"{url}/{'candidate' if candidate else 'original'}.html")
    page.wait_for_function("document.querySelectorAll('iframe').length===2 && /草稿/.test(document.querySelector('#draft').textContent)")
    return page, errors


def open_project(page, data, label="kaissreich", choice=None):
    file_input(page.locator("#open"), data)
    if choice:
        page.get_by_role("button", name=choice, exact=True).click()
    expect(page.locator("#open")).to_have_value("", timeout=30000)
    expect(page.locator("#project")).to_have_text(label, timeout=30000)
    return page.frames[1:]


def edit(field, value):
    field.fill(value)
    field.dispatch_event("change")


def make_bundle(event, choices):
    event.evaluate("projectAPI.bundle()")
    dialog = event.locator("dialog[open]")
    for checkbox in dialog.get_by_role("checkbox").all():
        caption = checkbox.locator("..").inner_text()
        checkbox.set_checked(any(caption.startswith(choice) for choice in choices))
    dialog.get_by_role("button", name="生成修改包").click()
    download = event.get_by_role("link", name="下载文件")
    expect(download).to_be_visible(timeout=30000)
    with event.page.expect_download() as pending:
        download.click()
    return pending.value.path().read_bytes()


def finish_bundle(event, data, confirm=True):
    if confirm:
        file_input(event.get_by_label("选择已保存的文件以核对"), data)
        expect(event.get_by_role("link", name="下载文件")).to_have_count(0)
    else:
        event.locator("dialog[open]").get_by_role("button", name="关闭", exact=True).click()


def add_native_event(event, title):
    event.get_by_role("button", name="添加事件", exact=True).click()
    edit(event.get_by_label("事件标题", exact=True), title)
    expect(event.locator("#editor h2").first).to_have_text(title)


def batch(event, op, country, province, amount=None):
    dialog = event.locator("dialog[open]")
    dialog.get_by_label("修改项目").select_option(op)
    dialog.get_by_label("剧本国家").select_option(str(country))
    edit(dialog.get_by_label("所选省份编号"), str(province))
    if amount is not None:
        edit(dialog.locator('input[aria-label="每省目标数量"]'), str(amount))
    dialog.get_by_role("button", name="预览修改").click()
    return dialog.get_by_role("button", name="应用此批修改")


def original_path(browser, url, real, artifacts):
    page, errors = launch(browser, url, candidate=False)
    focus, event = open_project(page, zip_bytes(real))
    assert focus.evaluate("allNodes().length") == 0
    assert event.evaluate("provinceProject.docs.size") == 4
    page.close()

    page, errors = launch(browser, url, candidate=False)
    focus, event = open_project(page, zip_bytes({**real, PROJECT + "focuses.json": real[FOCUS]}))
    assert focus.evaluate("allNodes().length") == 1865
    edit(focus.get_by_label("国策名称", exact=True), "原签名工作台修改")
    page.locator("#events").click()
    add_native_event(event, "原签名工作台事件")
    event.locator("summary").get_by_text("剧本国家与地图", exact=True).evaluate("s=>s.parentElement.open=true")
    event.get_by_role("button", name="地图批量修改", exact=True).click()
    province, civil = event.evaluate("""() => {
      const docs=provinceProject.docs, main=Wire.parse(docs.get('Scenario_GameData').bytes).root;
      const owners=of(Wire.parse(docs.get('Scenario_GameData_Province2').bytes).root,'lProvinceOwners').map(n=>val(n,'value'));
      const caps=of(main,'lCivsCapitals').map(n=>val(n,'value'));
      return [owners.findIndex((id,i)=>id>0&&!caps.includes(i)),1];
    }""")
    button = batch(event, "army", civil, province, 7777)
    expect(button).to_be_enabled()
    button.click()
    event.locator("dialog[open]").evaluate("d=>d.close()")
    data = make_bundle(event, ("国策", "事件", "kaissreich_A"))
    outputs = unzip(data)
    assert set(outputs) == {SHARED, NATIVE, PROJECT + "kaissreich_A"}
    assert "原签名工作台修改" in outputs[SHARED].decode()
    assert "原签名工作台事件" in outputs[NATIVE].decode(errors="ignore")
    assert outputs[PROJECT + "kaissreich_A"] != real[PROJECT + "kaissreich_A"]
    if artifacts:
        (artifacts / "studio-1.11-original.zip").write_bytes(data)
        (artifacts / "studio-1.11-original-expected.json").write_text(json.dumps({
            "map": "Earth", "tag": "kaissreich", "focus": {"id": focus.evaluate("selected"), "name": "原签名工作台修改"},
            "nativeEvent": {"title": "原签名工作台事件", "tag": event.evaluate("getrows()[0][0]")},
            "army": {"province": province, "civ": civil, "value": 7777},
        }, indent=2, ensure_ascii=False), encoding="utf-8")
    assert not errors, errors
    page.close()
    print("PASS original 1.11: canonical miss reproduced; alias restores 1,865 focuses; real native event and province army export")


def candidate_path(browser, url, real):
    page, errors = launch(browser, url, candidate=True)
    doc = parse_focus(real[FOCUS])
    node = next(node for tree in doc["trees"].values() if isinstance(tree, list) for node in tree)
    node.update({"studioUnknown": {"enabled": [1, False]}, "image": "focuses/scenario/studio-assets/focus/custom.png"})
    doc["studioMetadata"] = {"keep": ["value", 42]}
    content = json.dumps(doc, ensure_ascii=False).encode()
    shared = b'{"trees":{"any":[{"id":"unscoped","name":"Shared fallback"}]}}'
    focus, event = open_project(page, zip_bytes({**real, FOCUS: content, SHARED: shared, ICON: PNG}))
    assert focus.evaluate("allNodes().length") == 1865
    assert focus.evaluate("projectAPI.snapshot().fName") == "kaissreich_FOCUSES.json"
    assert event.evaluate("provinceProject.docs.size") == 4
    assert focus.evaluate("parent.workbench.resolveArt('focus','focuses/scenario/studio-assets/focus/custom.png')") == ICON.removeprefix("assets/")
    edit(focus.get_by_label("国策名称", exact=True), "专属剧本更名")
    expect(focus.locator("#editor h2").first).to_have_text("专属剧本更名")

    page.evaluate("flushDraft()")
    expect(page.locator("#draft")).to_contain_text("草稿已保存")
    page.reload()
    expect(page.locator("#project")).to_have_text("kaissreich", timeout=30000)
    focus, event = page.frames[1:]
    expect(focus.get_by_label("国策名称", exact=True)).to_have_value("专属剧本更名")
    assert focus.evaluate("projectAPI.snapshot().scope") == {"map": "Earth", "tag": "kaissreich"}

    page.locator("#events").click()
    add_native_event(event, "原生事件新建")
    event.locator("summary").get_by_text("剧本国家与地图", exact=True).evaluate("s=>s.parentElement.open=true")
    event.get_by_role("button", name="地图批量修改", exact=True).click()
    dialog = event.locator("dialog[open]")
    select = dialog.get_by_label("剧本国家")
    assert select.locator('option[value="0"]').text_content() == "中立 #0"
    ids = event.evaluate("""() => {
      const docs=provinceProject.docs, main=Wire.parse(docs.get('Scenario_GameData').bytes).root;
      const caps=of(main,'lCivsCapitals').map(n=>val(n,'value'));
      const pd=of(Wire.parse(docs.get('Scenario_GameData_Province2').bytes).root,'lProvinceOwners');
      const c=of(Wire.parse(docs.get('Province_Cores_GameData').bytes).root,'lProvinces')[0],core=of(c,'lCores')[0];
      return {neutral:pd.findIndex((n,i)=>val(n,'value')>0&&!caps.includes(i)&&!of(main,'initialCountrySetup')
       .map(n=>get(n,'industry')).filter(Boolean).some(o=>mapEntries(get(o,'sites')).has(i))),
       core:val(c,'iProvinceID'),civ:val(core,'iCivID'),count:pd.length};
    }""")
    assert ids["count"] == 6596 and ids["neutral"] >= 0
    button = batch(event, "owner", 0, ids["neutral"])
    expect(button).to_be_enabled()
    button.click()
    button = batch(event, "core", ids["civ"], ids["core"], 73)
    expect(button).to_be_enabled()
    button.click()
    button = batch(event, "core", ids["civ"], ids["core"], 81)
    expect(button).to_be_enabled()
    button.click()
    button = batch(event, "core", ids["civ"], ids["core"], 81)
    expect(button).to_be_disabled()
    def core_values():
        return event.evaluate("""([province,civ])=>{
          const doc=provinceProject.docs.get('Province_Cores_GameData');
          const row=of(Wire.parse(doc.bytes).root,'lProvinces').find(n=>val(n,'iProvinceID')===province);
          const core=of(row,'lCores').find(n=>val(n,'iCivID')===civ);
          return [Math.round(100*primitive(get(core,'fPercPop'),'F')),get(core,'Type').name.s];
        }""", [ids["core"], ids["civ"]])
    assert core_values() == [81, "CoreArea"]

    dialog.evaluate("d=>d.close()")
    first = make_bundle(event, ("国策",))
    assert set(unzip(first)) == {FOCUS, ICON, "studio-base.json"}
    assert json.loads(unzip(first)["studio-base.json"]) == {
        "version": 1, "map": "Earth", "tag": "kaissreich",
        "files": {FOCUS: hashlib.sha256(content).hexdigest()},
    }
    finish_bundle(event, first)
    assert event.evaluate("projectAPI.mapDirty()")
    assert event.evaluate("projectAPI.snapshot().de")
    event.evaluate("projectAPI.bundle()")
    expect(event.get_by_label("地图目录")).to_have_value("Earth")
    expect(event.get_by_label("剧本目录")).to_have_value("kaissreich")
    assert event.get_by_label("地图目录").evaluate("x=>x.readOnly")
    assert event.get_by_label("剧本目录").evaluate("x=>x.readOnly")
    event.locator("dialog[open]").get_by_role("button", name="取消", exact=True).click()
    second = make_bundle(event, ("事件", "kaissreich_PD", "kaissreich_C"))
    outputs = unzip(second)
    base = json.loads(outputs.pop("studio-base.json"))
    assert set(outputs) == {NATIVE, PROJECT + "kaissreich_PD", PROJECT + "kaissreich_C"}
    assert base["files"] == {key: hashlib.sha256(real[key]).hexdigest() for key in outputs}
    assert "原生事件新建" in outputs[NATIVE].decode(errors="ignore")
    assert all(value != real[key] for key, value in outputs.items())
    finish_bundle(event, second)
    assert not event.evaluate("projectAPI.mapDirty()")
    assert not event.evaluate("projectAPI.snapshot().de")

    changed = parse_focus(unzip(first)[FOCUS])
    expected = next(n for tree in changed["trees"].values() if isinstance(tree, list) for n in tree if n["id"] == node["id"])
    assert expected["name"] == "专属剧本更名"
    assert expected["studioUnknown"] == node["studioUnknown"] and expected["image"] == node["image"]
    assert changed["studioMetadata"] == doc["studioMetadata"]

    third = make_bundle(event, ("国策",))
    assert unzip(third) == unzip(first)
    finish_bundle(event, third, confirm=False)
    assert not errors, errors
    page.close()

    page, errors = launch(browser, url, candidate=True)
    focus, event = open_project(page, zip_bytes({**real, **unzip(first), **outputs}))
    expect(focus.get_by_label("国策名称", exact=True)).to_have_value("专属剧本更名")
    assert core_values() == [81, "CoreArea"]
    assert event.evaluate("getrows()")[0][1] == "原生事件新建"
    assert event.evaluate("""province=>val(of(Wire.parse(provinceProject.docs.get('Scenario_GameData_Province2').bytes).root,'lProvinceOwners')[province],'value')""", ids["neutral"]) == 0
    assert not errors, errors
    page.close()
    print("PASS candidate: 20 real shards, IndexedDB restore, provenance-bound checked exports, native events, neutral owner, core percentage/type, real re-import")


def scope_path(browser, url, real):
    page, errors = launch(browser, url, candidate=True)
    a = "assets/map/OtherMap/scenarios/kaissreich/"
    blank = b'{"trees":{},"customKey":false}'
    shared = b'{"trees":{"any":[{"id":"fallback","name":"Shared fallback"}]}}'
    mixed = {**real, a + "kaissreich_FOCUSES.json": blank, SHARED: shared,
             a + "studio-assets/focus/custom.png": PNG}
    focus, event = open_project(page, zip_bytes(mixed), choice=a.rstrip("/"))
    assert focus.evaluate("allNodes().length") == 0
    assert focus.evaluate("projectAPI.snapshot().scope") == {"map": "OtherMap", "tag": "kaissreich"}
    page.locator("#events").click()
    outputs = make_bundle(event, ("国策",))
    files = unzip(outputs)
    assert files.pop(a + "kaissreich_FOCUSES.json") == json.dumps(json.loads(blank), indent=2).encode()
    assert json.loads(files["studio-base.json"])["files"] == {a + "kaissreich_FOCUSES.json": hashlib.sha256(blank).hexdigest()}
    finish_bundle(event, outputs, confirm=False)

    legacy = {key:value for key,value in real.items() if key not in {FOCUS, PROJECT + "kaissreich_CONTENT.json"}}
    focus, event = open_project(page, zip_bytes({**legacy, SHARED: shared}))
    expect(focus.get_by_label("国策名称", exact=True)).to_have_value("Shared fallback")
    assert focus.evaluate("projectAPI.snapshot().scope") == {"map": "Earth", "tag": "kaissreich"}
    file_input(page.locator("#open"), zip_bytes({**legacy, PROJECT + "kaissreich_CONTENT.json": b'{"focuses":true}', SHARED: shared}))
    expect(page.locator("#draft")).to_contain_text("kaissreich_CONTENT.json · 缺少声明的剧本国策文件")
    expect(focus.get_by_label("国策名称", exact=True)).to_have_value("Shared fallback")
    focus, event = open_project(page, zip_bytes({"backup/focuses.json":shared}), label="project")
    assert focus.evaluate("projectAPI.snapshot().scope") is None
    page.locator("#events").click()
    standalone = unzip(make_bundle(event, ("国策",)))
    assert set(standalone) == {SHARED}
    assert not errors, errors
    page.close()
    print("PASS candidate: same tag on two maps, canonical empty wins, unknown root keys and explicit fallback")



def roundtrip_path(browser, url, real, artifacts):
    page, errors = launch(browser, url, candidate=True)
    focus, event = open_project(page, zip_bytes(real))
    focus_id = focus.evaluate("selected")
    assert focus.evaluate("parent.workbench.hasLibrary()") is False
    edit(focus.get_by_label("国策名称", exact=True), "互通测试 · 国策")
    page.locator("#events").click()
    add_native_event(event, "互通测试 · 原生事件")
    event_id = event.evaluate("getrows()[0][0]")
    event.locator("summary").get_by_text("剧本国家与地图", exact=True).evaluate("s=>s.parentElement.open=true")
    event.get_by_role("button", name="地图批量修改", exact=True).click()
    ids = event.evaluate("""() => {
      const docs=provinceProject.docs, main=Wire.parse(docs.get('Scenario_GameData').bytes).root;
      const caps=of(main,'lCivsCapitals').map(n=>val(n,'value'));
      const pd=of(Wire.parse(docs.get('Scenario_GameData_Province2').bytes).root,'lProvinceOwners');
      const c=of(Wire.parse(docs.get('Province_Cores_GameData').bytes).root,'lProvinces')[0],core=of(c,'lCores')[0];
      const setups=of(main,'initialCountrySetup'), sites=new Map();
      for (const setup of setups) {
        const industry=get(setup,'industry');
        if (!industry) continue;
        for (const [id,site] of mapEntries(get(industry,'sites'))) sites.set(id,site);
      }
      const owned=pd.findIndex((n,i)=>val(n,'value')>0&&!caps.includes(i)&&!sites.has(i));
      const [province, site]=[...sites].find(([id,site])=>val(pd[id],'value')>0&&val(site,'slots')-of(site,'factories').length>=2);
      const factories=of(site,'factories');
      return {neutral:{province:owned,owner:0},core:{province:val(c,'iProvinceID'),civ:val(core,'iCivID'),percent:81,type:'CoreArea'},
        industry:{province,civ:val(pd[province],'value'),civilian:factories.filter(f=>!val(f,'military')).length+1,military:factories.filter(f=>val(f,'military')).length+1},
        army:{province,civ:val(pd[province],'value'),value:7777}};
    }""")
    for op, field, amount in (("owner", "neutral", None), ("core", "core", "percent"),
                               ("civ", "industry", "civilian"), ("mil", "industry", "military"),
                               ("army", "army", "value")):
        target = ids[field]
        button = batch(event, op, target.get("civ",0), target["province"], target[amount] if amount else None)
        expect(button).to_be_enabled()
        button.click()
    event.locator("dialog[open]").evaluate("d=>d.close()")
    data = make_bundle(event, ("国策", "事件", "kaissreich"))
    entries = unzip(data)
    assert set(entries) == {FOCUS,NATIVE,PROJECT+"kaissreich",PROJECT+"kaissreich_PD",
                            PROJECT+"kaissreich_C",PROJECT+"kaissreich_A","studio-base.json"}
    baselines = json.loads(entries["studio-base.json"])
    assert baselines["files"] == {key:hashlib.sha256(real[key]).hexdigest() for key in entries if key != "studio-base.json"}
    if artifacts:
        (artifacts / "studio-candidate.zip").write_bytes(data)
        (artifacts / "studio-candidate-expected.json").write_text(json.dumps({
            "map":"Earth","tag":"kaissreich","focus":{"id":focus_id,"name":"互通测试 · 国策"},
            "nativeEvent":{"tag":event_id,"title":"互通测试 · 原生事件"},**ids,
        }, ensure_ascii=False, indent=2), encoding="utf-8")
    assert not errors, errors
    page.close()
    print("PASS candidate: one ZIP generated from unmodified real input contains event, focus, main industry, owner, core and army changes")

def geometry_zip(count):
    def utf(value):
        text = value.encode()
        return struct.pack(">H", len(text)) + text

    def descriptor(name, fields, flags=2, parent=b"\x70"):
        return b"\x72" + utf(name) + struct.pack(">qBH", 1, flags, len(fields)) + b"".join(
            kind.encode() + utf(key) + (b"\x74" + utf("Ljava/util/List;") if kind == "L" else b"")
            for kind, key in fields
        ) + b"\x78" + parent

    def integer(value):
        return b"\x73" + descriptor("java.lang.Integer", [("I", "value")]) + struct.pack(">i", value)

    def listing(items):
        size = struct.pack(">i", len(items))
        return (b"\x73" + descriptor("java.util.ArrayList", [("I", "size")], flags=3)
                + size + b"\x77\x04" + size + b"".join(items) + b"\x78")

    prefix = "age.of.civilizations2.jakowski.lukasz."
    triangle = (b"\x73" + descriptor(prefix + "Province_GameData2", [("L", "lPointsX"), ("L", "lPointsY")])
                + listing([integer(i) for i in (0, 20, 10)]) + listing([integer(i) for i in (0, 0, 20)]))
    package = (b"\xac\xed\x00\x05\x73" + descriptor(prefix + "Provinces_PackageData", [("L", "lProvincesData")])
               + listing([triangle] + [b"\x70"] * (count - 1)))
    return zip_bytes({"assets/map/Earth/data/provinces/0": package})


def geometry_path(browser, url, real):
    page, errors = launch(browser, url, candidate=True)
    focus, event = open_project(page, zip_bytes(real))
    page.locator("#events").click()
    event.locator("summary").get_by_text("剧本国家与地图", exact=True).evaluate("s=>s.parentElement.open=true")
    event.get_by_role("button", name="地图批量修改", exact=True).click()
    event.get_by_role("button", name="在地图上点选地块", exact=True).click()
    dialog = event.locator("dialog[open]").last
    loader = dialog.get_by_label("载入省份轮廓")
    file_input(loader, geometry_zip(4397))
    expect(dialog).to_contain_text("剧本有 6596 个省份，载入 4397 个")
    assert event.evaluate("geometry.size") == 0
    file_input(loader, geometry_zip(6596))
    expect(dialog).to_contain_text("已载入 1 个省份")
    assert event.evaluate("geometry.size") == 1
    dialog.get_by_role("button", name="取消").click()
    event.locator("dialog[open]").evaluate("d=>d.close()")
    folder = "assets/map/Alternate/scenarios/kaissreich/"
    renamed = {key.replace(PROJECT, folder): value for key, value in real.items()}
    focus, event = open_project(page, zip_bytes(renamed))
    assert event.evaluate("geometry.size") == 0
    page.locator("#events").click()
    event.locator("summary").get_by_text("剧本国家与地图", exact=True).evaluate("s=>s.parentElement.open=true")
    event.get_by_role("button", name="地图批量修改", exact=True).click()
    event.get_by_role("button", name="在地图上点选地块", exact=True).click()
    dialog = event.locator("dialog[open]").last
    file_input(dialog.get_by_label("载入省份轮廓"), geometry_zip(6596))
    expect(dialog).to_contain_text("地图不匹配，请载入 Alternate")
    assert event.evaluate("geometry.size") == 0
    assert not errors, errors
    page.close()
    print("PASS candidate: 4,397/6,596 serialized-outline mismatch, matched outline, same-tag map switch clears prior outlines")


def draft_upgrade(browser, url, real):
    page, errors = launch(browser, url, candidate=False)
    focus, event = open_project(page, zip_bytes({**real, PROJECT + "focuses.json": real[FOCUS]}))
    edit(focus.get_by_label("国策名称", exact=True), "旧版未导出草稿")
    page.evaluate("flushDraft()")
    expect(page.locator("#draft")).to_contain_text("草稿已保存")
    page.goto(url + "/candidate.html")
    expect(page.locator("#project")).to_have_text("kaissreich")
    focus, event = page.frames[1:]
    expect(focus.get_by_label("国策名称", exact=True)).to_have_value("旧版未导出草稿")
    assert focus.evaluate("projectAPI.snapshot().scope") == {"map": "Earth", "tag": "kaissreich"}
    page.locator("#events").click()
    draft = unzip(make_bundle(event, ("国策",)))
    assert set(draft) == {FOCUS}
    assert "旧版未导出草稿" in draft[FOCUS].decode()
    assert not errors, errors
    page.close()
    print("PASS candidate: same-origin original 1.11 IndexedDB upgrades in place without fabricated digests")


class QuietHandler(SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass


def main(apk, chromium, artifacts):
    if artifacts:
        artifacts.mkdir(parents=True, exist_ok=True)
    assert hashlib.sha256(apk.read_bytes()).hexdigest() == APK_SHA256
    real = {f.relative_to(REPO).as_posix(): f.read_bytes()
            for f in (REPO / PROJECT).rglob("*") if f.is_file()}
    assert len(real) == 20
    with tempfile.TemporaryDirectory(prefix="studio-interop-") as tmp:
        service = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(QuietHandler, directory=tmp))
        threading.Thread(target=service.serve_forever, daemon=True).start()
        url = "http://127.0.0.1:" + str(service.server_port)
        with ZipFile(apk) as original:
            (Path(tmp) / "original.html").write_bytes(original.read(ASSET))
        build(apk, Path(tmp) / "candidate.html")
        try:
            with sync_playwright() as runner:
                browser = runner.chromium.launch(executable_path=chromium, args=["--no-sandbox"])
                original_path(browser, url, real, artifacts)
                candidate_path(browser, url, real)
                roundtrip_path(browser, url, real, artifacts)
                scope_path(browser, url, real)
                geometry_path(browser, url, real)
                draft_upgrade(browser, url, real)
        finally:
            service.shutdown()
            service.server_close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--chromium", default="/usr/bin/chromium")
    parser.add_argument("--artifacts", type=Path)
    args = parser.parse_args()
    main(args.apk, args.chromium, args.artifacts)
