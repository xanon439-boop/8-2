# 剧本制作台 1.11 互通补丁

用用户原 APK 生成离线 HTML。脚本检查来源 APK 的 SHA-256，生成物保留两个原有编辑器 iframe、安卓文档桥接和 IndexedDB 草稿数据库。

```sh
python tools/studio-interop/build.py "剧本制作台_1.11.apk" output/assets/studio.html
python tools/studio-interop/test_chromium.py "剧本制作台_1.11.apk" --artifacts /tmp/studio-game-fixtures
```

生成的 HTML 不依赖网络资源。Chromium 若禁止打开本地文件，可运行 `python -m http.server --bind 127.0.0.1 --directory output`，再访问 `http://127.0.0.1:8000/assets/studio.html`。已有签名的 1.11 APK 仍可配合游戏导出的兼容别名使用。浏览器使用独立草稿空间。若在同来源替换 HTML，原 IndexedDB 草稿可继续打开。

### 文件对应

| 编辑内容 | 剧本 ZIP 文件 |
| --- | --- |
| 国策 | `<tag>_FOCUSES.json` |
| 原生事件 | `events/<tag>_E` |
| 民用、军用工厂和工业场地 | `<tag>` |
| 省份归属 | `<tag>_PD` |
| 核心及人口比例 | `<tag>_C` |
| 初始驻军 | `<tag>_A` |

国策首先读取当前剧本的 `<tag>_FOCUSES.json`。历史 ZIP 可从同目录 `focuses.json` 或共享文件读取，保存修改时使用当前剧本专属文件。合法的空树保留为空。剧本专属图标的引用为 `focuses/scenario/<相对路径>`，图片放在所选剧本目录下。附带的 KR 事件 JSON 和原生 `_E` 使用不同格式，当前工作台编辑器处理 `_E`。

地图批改支持手动录入省份编号。轮廓选取需要能核对地图和 `_PD` 的完整轮廓，编号范围必须与已载入的剧本一致。

有可信来源时，导出 ZIP 的 `studio-base.json` 记录变更文件打开时的 SHA-256。导出核对只确认 ZIP 已正确保存。如果已经将先前修改包导入游戏，再修改同一文件之前应从游戏导出当前副本并在制作台打开。测试使用系统 Chromium、Python Playwright 和仓库内的 20 个真实剧本文件。可选测试产物由浏览器实际生成，可供游戏导入回归直接使用。
