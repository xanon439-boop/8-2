import functools
from http.server import ThreadingHTTPServer
from pathlib import Path
import subprocess
import tempfile
import threading
import unittest

from playwright.sync_api import expect, sync_playwright

from test_global_civilizations import ROOT, ServerHandler
from test_studio118 import collect_undersized_controls


SCENARIO = ROOT / "release/v399s4-studio-1.13/Kaiserreich-6596-Scenario.zip"


class StudioUxU2Test(unittest.TestCase):
    def test_u2_header_home_editor_shell_checks_and_back_navigation(self):
        with tempfile.TemporaryDirectory(prefix="studio-ux-u2-") as location:
            html = Path(location) / "studio.html"
            subprocess.run(
                ["python3", "-B", ROOT / "tools/studio-parity/build.py", "--output", html],
                check=True,
            )
            server = ThreadingHTTPServer(
                ("127.0.0.1", 0),
                functools.partial(ServerHandler, directory=location),
            )
            threading.Thread(target=server.serve_forever, daemon=True).start()
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            url = f"http://127.0.0.1:{server.server_port}/studio.html"

            with sync_playwright() as playwright:
                browser = playwright.chromium.launch(
                    executable_path="/usr/bin/chromium",
                    args=["--no-sandbox"],
                )
                page = browser.new_page(
                    has_touch=True,
                    is_mobile=True,
                    viewport={"width": 844, "height": 390},
                    device_scale_factor=2,
                )
                page.set_default_timeout(20000)
                errors = []
                page.on("pageerror", lambda error: errors.append(str(error)))
                page.goto(url)

                home = page.locator("#creator-start")
                # 1. 无草稿时首页主按钮为“打开剧本 ZIP”，顶栏“国策”不高亮，无冗余“国家”，常驻“查找”
                expect(home.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible(timeout=30000)
                expect(home.get_by_role("button", name="继续制作", exact=True)).to_have_count(0)
                for btn_id in ("#creator-map", "#full-editor", "#focus", "#events"):
                    expect(page.locator(btn_id)).to_have_attribute("aria-pressed", "false")
                expect(page.locator("#creator-country")).to_be_hidden()
                search_btn = page.locator("#creator-search")
                expect(search_btn).to_be_visible()
                expect(search_btn).to_have_text("查找")
                self.assertEqual(search_btn.locator("svg").count(), 1)
                self.assertEqual(collect_undersized_controls(page), [])
                self.assertLessEqual(page.evaluate("document.documentElement.scrollWidth"), 844)

                # 2. “更多工具”仅包含顶栏未展示的工具，不重复顶栏已有按钮
                page.locator("#creator-more").tap()
                more = page.locator("dialog.creator-dialog[open]")
                expect(more).to_have_count(1)
                more_labels = more.locator("button").evaluate_all(
                    "els => els.map(e => e.textContent.trim())"
                )
                self.assertEqual(
                    more_labels,
                    ["全局地图、文明与旗帜", "素材", "剧本检查", "操作帮助", "关闭"],
                )
                more.get_by_role("button", name="关闭", exact=True).tap()
                expect(more).to_have_count(0)

                # 3. 未打开剧本时的空状态均提供“打开剧本 ZIP”和“最近项目”快捷按钮
                page.locator("#creator-map").tap()
                empty_map = page.locator("dialog.creator-dialog[open]")
                expect(empty_map.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible()
                expect(empty_map.get_by_role("button", name="最近项目", exact=True)).to_be_visible()
                empty_map.get_by_role("button", name="关闭", exact=True).tap()

                page.locator("#creator-search").tap()
                empty_search = page.locator("dialog.creator-dialog[open]")
                expect(empty_search.get_by_text("请先打开剧本", exact=True)).to_be_visible()
                expect(empty_search.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible()
                expect(empty_search.get_by_role("button", name="最近项目", exact=True)).to_be_visible()
                empty_search.get_by_role("button", name="关闭", exact=True).tap()

                page.locator("#full-editor").tap()
                events = page.frames[2]
                empty_editor = events.locator("dialog.studio-parity[open]")
                expect(empty_editor.get_by_text("尚未打开剧本", exact=True)).to_be_visible()
                expect(empty_editor.get_by_role("button", name="打开剧本 ZIP", exact=True)).to_be_visible()
                expect(empty_editor.get_by_role("button", name="最近项目", exact=True)).to_be_visible()
                empty_editor.locator(".studio-back").tap()
                expect(empty_editor).to_have_count(0)
                expect(home).to_be_visible()

                # 4. 打开真实 KR 剧本后默认落在地图工作台，顶栏“地图”高亮且不阻塞顶栏
                page.get_by_label("打开剧本 ZIP", exact=True).set_input_files(str(SCENARIO))
                expect(page.locator("#project")).to_have_text("kaissreich", timeout=45000)
                expect(home).to_be_hidden()
                ws = events.locator("#studio-map-workspace")
                expect(ws).to_be_visible(timeout=20000)
                expect(page.locator("#creator-map")).to_have_attribute("aria-pressed", "true")
                expect(page.locator("#focus")).to_have_attribute("aria-pressed", "false")
                self.assertEqual(collect_undersized_controls(page), [])
                self.assertLessEqual(page.evaluate("document.documentElement.scrollWidth"), 844)

                # 安卓返回键可退出地图工作台
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(ws).to_have_count(0)

                # 5. 剧本编辑器页头去掉“×”与“另存”，左栏不重复“国策画布”“事件编辑”，返回键先退分区再关闭
                page.locator("#full-editor").tap()
                editor = events.locator("dialog.studio-parity[open]")
                expect(editor).to_be_visible()
                expect(page.locator("#full-editor")).to_have_attribute("aria-pressed", "true")
                expect(editor.locator(".studio-close")).to_have_count(0)
                expect(editor.get_by_role("button", name="另存为新剧本", exact=True)).to_have_count(0)
                expect(editor.locator("nav").get_by_role("button", name="国策画布", exact=True)).to_have_count(0)
                expect(editor.locator("nav").get_by_role("button", name="事件编辑", exact=True)).to_have_count(0)
                self.assertEqual(collect_undersized_controls(events), [])

                editor.locator("nav").get_by_role("button", name="国家与首都", exact=True).tap()
                expect(editor.locator("h2")).to_have_text("国家与首都")
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(editor.locator("h2")).to_have_text("剧本设置")
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(editor).to_have_count(0)

                # 6. 全局编辑器页头/底栏与剧本编辑器一致，且无英文 Choose File，返回键一致关闭
                page.locator("#creator-more").tap()
                page.locator("dialog.creator-dialog[open]").get_by_role(
                    "button", name="全局地图、文明与旗帜", exact=True
                ).tap()
                global_editor = events.locator("dialog.studio-parity[open]")
                expect(global_editor).to_be_visible()
                expect(global_editor.locator(".studio-close")).to_have_count(0)
                expect(global_editor.locator(".studio-head").get_by_role("button", name="撤销上次修改", exact=True)).to_be_visible()
                expect(global_editor.locator(".studio-head").get_by_role("button", name="导出全局修改包", exact=True)).to_be_visible()
                expect(global_editor.locator(".studio-head").get_by_role("button", name="导出重打包资源", exact=True)).to_be_visible()
                footer_box = global_editor.locator(".studio-footer.studio-footer-slim").bounding_box()
                self.assertIsNotNone(footer_box)
                self.assertLessEqual(footer_box["height"], 1)
                self.assertEqual(
                    global_editor.locator("label.studio-file-pick input[type=file]").count(),
                    2,
                )
                self.assertEqual(collect_undersized_controls(events), [])
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(global_editor).to_have_count(0)

                # 7. 检查与导出简化卡片 + “另存为新剧本”收进导出 + 统一检查面板 + 最多一层弹窗
                page.locator("#export").tap()
                pub = page.locator("dialog.creator-dialog[open]")
                expect(pub).to_have_count(1)
                expect(pub.locator(".creator-export-card")).to_have_count(2)
                expect(pub.get_by_role("button", name="另存为新剧本", exact=True)).to_be_visible()
                pub.get_by_role("button", name="另存为新剧本", exact=True).tap()
                expect(page.locator("dialog[open]")).to_have_count(0)
                copy_dlg = events.locator("dialog[open]")
                expect(copy_dlg.get_by_text("另存为新剧本", exact=True)).to_be_visible()
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(copy_dlg).to_have_count(0)

                # 事件页内“检查剧本”与国策页内“检查完整国策树”统一打开宿主剧本检查面板
                page.locator("#events").tap()
                events.get_by_role("button", name="检查剧本", exact=True).tap()
                checks = page.locator("dialog[data-creator-checks][open]")
                expect(checks).to_have_count(1)
                expect(checks.locator("h2")).to_have_text("剧本检查")
                # 校准回合日关闭旧弹窗后再开新弹窗，始终最多 1 层
                checks.get_by_role("button", name="校准回合日 · 1936-01-01", exact=True).tap()
                expect(page.locator("dialog[open]")).to_have_count(1)
                expect(page.locator('dialog[open] input[type="date"]')).to_have_value("1936-01-01")
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(page.locator("dialog[data-creator-checks][open]")).to_have_count(1)
                self.assertTrue(page.evaluate("() => window.dismissEditorLayer()"))
                expect(page.locator("dialog[open]")).to_have_count(0)

                # 8. 矮屏（高度 280px）取消粘性底栏（审查 #19）
                page.set_viewport_size({"width": 844, "height": 280})
                page.locator("#export").tap()
                actions_pos = page.locator("dialog.creator-dialog[open] .creator-dialog-actions").evaluate(
                    "el => getComputedStyle(el).position"
                )
                self.assertEqual(actions_pos, "static")
                page.locator("dialog.creator-dialog[open]").get_by_role("button", name="关闭", exact=True).tap()
                page.set_viewport_size({"width": 844, "height": 390})

                # 9. 项目删除草稿始终最多 1 层弹窗，取消后返回项目列表；有草稿时首页显示最近项目名
                page.evaluate("async () => await window.flushDraft()")
                page.locator("#creator-projects").tap()
                proj = page.locator("dialog.creator-dialog[open]")
                expect(proj).to_have_count(1)
                proj.locator(".creator-project-row").first.get_by_role("button", name="删除", exact=True).tap()
                expect(page.locator("dialog[open]")).to_have_count(1)
                page.locator("dialog.creator-dialog[open]").get_by_role("button", name="取消", exact=True).tap()
                expect(page.locator("dialog.creator-dialog[open]").get_by_role("heading", name="项目", exact=True)).to_be_visible()
                page.locator("dialog.creator-dialog[open]").get_by_role("button", name="关闭", exact=True).tap()

                self.assertEqual(errors, [])
                browser.close()


if __name__ == "__main__":
    unittest.main()
