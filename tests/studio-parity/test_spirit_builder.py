import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import sys
import tempfile
import threading
import unittest
from zipfile import ZipFile

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler

sys.path.insert(0, str(ROOT / "tools"))
import jser  # noqa: E402


SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"
SHOT_DIR = Path("/tmp/claude-0/-home-user-8-2/0d2a4fff-a615-5f8a-9fad-e6a3d1f9726b/scratchpad/shot/out9")


def real_spirit_expressions():
    with tempfile.TemporaryDirectory(prefix="spirit-exprs-") as tmp:
        with ZipFile(SCENARIO) as archive:
            main_path = archive.extract("kaissreich/kaissreich", tmp)
        sc = jser.load(main_path)
        setups = sc.fields["initialCountrySetup"].fields["_list"]
        found = []
        for idx, setup in enumerate(setups, start=1):
            if not setup or not setup.fields.get("spirits"):
                continue
            for spirit in setup.fields["spirits"].fields["_list"]:
                expr = spirit.fields.get("statAura") or spirit.fields.get("statEffects") or ""
                if expr:
                    found.append((idx, spirit.fields.get("sTag", ""), spirit.fields.get("sName", ""), expr))
        return found


class SpiritBuilderTest(unittest.TestCase):
    def assert_layout_and_touch(self, frame, overlay):
        metrics = overlay.evaluate("""node => {
          const body = node.querySelector('.studio-spirit-body');
          const buttons = [...node.querySelectorAll('button')].filter(b => {
            const st = getComputedStyle(b);
            const r = b.getBoundingClientRect();
            return st.display !== 'none' && st.visibility !== 'hidden' && r.width > 0 && r.height > 0;
          });
          const small = buttons.filter(b => b.getBoundingClientRect().height < 43.5).map(b => ({
            text: b.textContent.trim(), h: Math.round(b.getBoundingClientRect().height)
          }));
          return {
            docOverflow: document.documentElement.scrollWidth > window.innerWidth + 1,
            overlayOverflow: node.scrollWidth > node.clientWidth + 1,
            bodyOverflow: body ? body.scrollWidth > body.clientWidth + 1 : false,
            buttonCount: buttons.length,
            smallButtons: small,
            dialogCount: document.querySelectorAll('dialog[open]').length
          };
        }""")
        self.assertFalse(metrics["docOverflow"], f"document horizontal overflow: {metrics}")
        self.assertFalse(metrics["overlayOverflow"], f"overlay horizontal overflow: {metrics}")
        self.assertFalse(metrics["bodyOverflow"], f"body horizontal overflow: {metrics}")
        self.assertGreater(metrics["buttonCount"], 0)
        self.assertEqual(metrics["smallButtons"], [], f"buttons smaller than 44px: {metrics['smallButtons']}")
        self.assertEqual(metrics["dialogCount"], 1, "must not stack a second <dialog>")

    def test_spirit_visual_builder(self):
        real_spirits = real_spirit_expressions()
        self.assertGreaterEqual(len(real_spirits), 5)
        sample_spirits = [
            next(row for row in real_spirits if row[1] == "kr_MEX_revolution_military"),
            next(row for row in real_spirits if row[1] == "kr_HON_a_military_in_name_only"),
            next(row for row in real_spirits if row[1] == "kr_BRA_state_armies1"),
            next(row for row in real_spirits if row[1] == "kr_AST_oversized_fleet"),
            next(row for row in real_spirits if row[1] == "kr_AST_anzac_spirit_1"),
        ]

        SHOT_DIR.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="studio-spirit-builder-") as directory:
            html = Path(directory) / "studio.html"
            subprocess.run(
                ["python3", "-B", str(ROOT / "tools/studio-parity/build.py"), "--output", str(html)],
                check=True,
            )
            server = ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(ServerHandler, directory=directory))
            worker = threading.Thread(target=server.serve_forever, daemon=True)
            worker.start()
            try:
                url = f"http://127.0.0.1:{server.server_port}/studio.html"
                self.run_browser_checks(url, sample_spirits)
            finally:
                server.shutdown()
                server.server_close()
                worker.join()

    def run_browser_checks(self, url, sample_spirits):
        with sync_playwright() as tools:
            browser = tools.chromium.launch(executable_path="/usr/bin/chromium", args=["--no-sandbox"])
            try:
                context = browser.new_context(
                    viewport={"width": 844, "height": 390},
                    device_scale_factor=2,
                    has_touch=True,
                    is_mobile=True,
                )
                try:
                    page = context.new_page()
                    errors = []
                    page.on("pageerror", lambda err: errors.append(str(err)))
                    page.set_default_timeout(45000)
                    page.goto(url)
                    page.locator("#open").set_input_files(SCENARIO)
                    expect(page.locator("#project")).to_have_text("kaissreich", timeout=60000)
                    page.wait_for_function("!busy && workbench.projects.current()?.persisted")
                    page.locator("#full-editor").tap()

                    events = page.frames[2]
                    editor = events.locator("dialog.studio-parity[open]")
                    editor.locator("nav").get_by_text("开局与军政", exact=True).tap()
                    editor.locator("nav").get_by_role("button", name="开局政治", exact=True).tap()

                    # 1. Exact round-trip on real scenario spirit expressions
                    for _, tag, _, expr in sample_spirits:
                        result = events.evaluate(
                            """expr => {
                              const parsed = studioSpiritBuilder.parseExpression(expr, false);
                              const serialized = studioSpiritBuilder.serializeExpression(parsed.rows, parsed.unknownText);
                              return {rows: parsed.rows.length, unknown: parsed.unknownText, serialized};
                            }""",
                            expr,
                        )
                        self.assertEqual(result["unknown"], "", f"{tag} had unrecognized parts")
                        self.assertGreater(result["rows"], 0)
                        self.assertEqual(result["serialized"], expr, f"{tag} round-trip mismatch")

                    # Select Mexico (slot 33) and edit real spirit kr_MEX_revolution_military
                    mex_slot, mex_tag, mex_name, mex_expr = sample_spirits[0]
                    editor.get_by_label("国家", exact=True).select_option(str(mex_slot))
                    spirit_row = editor.locator("span", has_text=mex_tag).locator("xpath=parent::div")
                    spirit_row.get_by_role("button", name="编辑", exact=True).tap()

                    aura_input = editor.get_by_label("统计影响范围", exact=True)
                    effects_input = editor.get_by_label("统计效果表达式", exact=True)
                    when_input = editor.get_by_label("统计条件表达式", exact=True)

                    # Aura (statAura) round-trip + edit check on real KR spirit kr_MEX_revolution_military
                    expect(aura_input).to_have_value(mex_expr)
                    editor.get_by_role("button", name="可视化编辑持续修正", exact=True).tap()
                    overlay = events.locator(".studio-spirit-overlay")
                    expect(overlay).to_be_visible()
                    self.assert_layout_and_touch(events, overlay)
                    expect(overlay.get_by_role("tab", name="持续修正 (2)", exact=True)).to_have_attribute(
                        "aria-selected", "true"
                    )
                    expect(overlay.locator(".studio-spirit-row")).to_have_count(2)
                    expect(overlay.locator(".studio-spirit-code").nth(2)).to_have_text(mex_expr)
                    overlay.get_by_role("button", name="应用", exact=True).tap()
                    expect(overlay).to_have_count(0)
                    expect(aura_input).to_have_value(mex_expr)

                    # Edit one value in Aura tab and verify statAura updates while other fields stay intact
                    editor.get_by_role("button", name="可视化编辑持续修正", exact=True).tap()
                    expect(overlay).to_be_visible()
                    aura_parts = mex_expr.split(";")
                    first_tokens = aura_parts[0].split()
                    new_val = "17" if first_tokens[2] != "17" else "19"
                    expected_aura = ";".join([" ".join([first_tokens[0], first_tokens[1], new_val]), *aura_parts[1:]])
                    overlay.get_by_label("持续修正 1 数值", exact=True).fill(new_val)
                    overlay.get_by_role("button", name="应用", exact=True).tap()
                    expect(overlay).to_have_count(0)
                    expect(aura_input).to_have_value(expected_aura)
                    aura_input.fill(mex_expr)

                    # UI round-trip check with Mexico's real expression + screenshot 1
                    effects_input.fill(mex_expr)
                    editor.get_by_role("button", name="可视化编辑效果", exact=True).tap()
                    expect(overlay).to_be_visible()
                    self.assert_layout_and_touch(events, overlay)
                    expect(overlay.locator(".studio-spirit-row")).to_have_count(2)
                    expect(overlay.locator(".studio-spirit-code").first).to_have_text(mex_expr)
                    page.screenshot(path=str(SHOT_DIR / "01_real_spirit_editor.png"))

                    # Apply without modifying -> exact text preserved
                    overlay.get_by_role("button", name="应用", exact=True).tap()
                    expect(overlay).to_have_count(0)
                    expect(effects_input).to_have_value(mex_expr)

                    # 2. Escape closes only the overlay, not the underlying studio dialog
                    editor.get_by_role("button", name="可视化编辑效果", exact=True).tap()
                    expect(overlay).to_be_visible()
                    page.keyboard.press("Escape")
                    expect(overlay).to_have_count(0)
                    expect(editor).to_be_visible()

                    # 3. Invalid value disables Apply and shows reason
                    effects_input.fill("happiness add 5")
                    editor.get_by_role("button", name="可视化编辑效果", exact=True).tap()
                    expect(overlay).to_be_visible()
                    val_input = overlay.get_by_label("效果 1 数值", exact=True)
                    apply_btn = overlay.get_by_role("button", name="应用", exact=True)
                    val_input.fill("abc")
                    expect(apply_btn).to_be_disabled()
                    expect(overlay.get_by_role("alert")).to_contain_text("数值格式无效")
                    val_input.fill("2.5")
                    expect(apply_btn).to_be_disabled()
                    expect(overlay.get_by_role("alert")).to_contain_text("需要整数")
                    val_input.fill("5")
                    expect(apply_btn).to_be_enabled()
                    overlay.get_by_role("button", name="取消", exact=True).tap()
                    expect(overlay).to_have_count(0)

                    # 4. Unrecognized portion preserved verbatim
                    mixed = "happiness add 5;unknown.custom_op ??? 42"
                    effects_input.fill(mixed)
                    editor.get_by_role("button", name="可视化编辑效果", exact=True).tap()
                    expect(overlay).to_be_visible()
                    expect(overlay.locator(".studio-spirit-row")).to_have_count(1)
                    unknown_area = overlay.get_by_label("无法识别的部分（原样保留）", exact=True)
                    expect(unknown_area).to_have_value("unknown.custom_op ??? 42")
                    overlay.get_by_role("button", name="应用", exact=True).tap()
                    expect(effects_input).to_have_value(mixed)

                    # 5. Create 2 effects + 1 condition, apply, save, reopen and read back identically
                    effects_input.fill("")
                    when_input.fill("")
                    editor.get_by_role("button", name="可视化编辑效果", exact=True).tap()
                    expect(overlay).to_be_visible()
                    overlay.get_by_role("button", name="+ 添加效果", exact=True).tap()
                    overlay.get_by_role("button", name="+ 添加效果", exact=True).tap()
                    overlay.get_by_label("效果 1 统计项", exact=True).select_option("happiness")
                    overlay.get_by_label("效果 1 运算", exact=True).select_option("add")
                    overlay.get_by_label("效果 1 数值", exact=True).fill("5")
                    overlay.get_by_label("效果 2 统计项", exact=True).select_option("rate.research")
                    overlay.get_by_label("效果 2 运算", exact=True).select_option("add")
                    overlay.get_by_label("效果 2 数值", exact=True).fill("10")

                    # Switch to Conditions tab, add 1 condition, capture screenshot 2
                    overlay.get_by_role("tab", name="条件表达式 (0)", exact=True).tap()
                    overlay.get_by_role("button", name="+ 添加条件", exact=True).tap()
                    overlay.get_by_label("条件 1 统计项", exact=True).select_option("support.base")
                    overlay.get_by_label("条件 1 比较", exact=True).select_option(">=")
                    overlay.get_by_label("条件 1 数值", exact=True).fill("50")
                    self.assert_layout_and_touch(events, overlay)
                    expect(overlay.locator(".studio-spirit-zh")).to_contain_text("国家稳定度 / 快乐度 +5%")
                    expect(overlay.locator(".studio-spirit-zh")).to_contain_text("当 基础战争支持度 ≥ 50% 时生效")
                    page.screenshot(path=str(SHOT_DIR / "02_after_new_condition.png"))

                    overlay.get_by_role("button", name="应用", exact=True).tap()
                    expect(overlay).to_have_count(0)
                    expect(effects_input).to_have_value("happiness add 5;rate.research add 10")
                    expect(when_input).to_have_value("support.base >= 50")

                    # Save national spirit via original button, then reopen and verify persistence
                    editor.get_by_role("button", name="保存民族精神", exact=True).tap()
                    reopened_row = editor.locator("span", has_text=mex_tag).locator("xpath=parent::div")
                    reopened_row.get_by_role("button", name="编辑", exact=True).tap()
                    expect(editor.get_by_label("统计效果表达式", exact=True)).to_have_value(
                        "happiness add 5;rate.research add 10"
                    )
                    expect(editor.get_by_label("统计条件表达式", exact=True)).to_have_value(
                        "support.base >= 50"
                    )

                    self.assertEqual(errors, [])
                finally:
                    context.close()
            finally:
                browser.close()


if __name__ == "__main__":
    unittest.main()
