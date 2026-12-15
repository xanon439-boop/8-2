# v399s18 · 地图与指挥界面

[手机补丁](release/v399s18/AoC2_v399s18.zip) · [组件预览](release/v399s18/preview.png) · [验证记录](release/v399s18/验证记录.txt) · [校验清单](release/v399s18/SHA256SUMS.txt)

本版从 `codex/v399s15-hoi4-complete` 的 `eb742ac26908` 接续。相对 [v399s17](HANDOFF_CODEX_v399s17.md)，修改范围限于显示层和构建、检测、交付工具。预览用模拟地形、控件和数值演示运行时绘制，实际字库、地图图层和屏幕比例由宿主提供。

## 手机安装

1. 准备已含 v399s9 或后续兼容资源的游戏 APK。保留一份可用的原包、存档和改过的 JSON。补丁需要宿主的地图、字体以及原有 UI 资源，无法单独安装。
2. 下载 `AoC2_v399s18.zip` 即可。若整包下载不便，下载 [第一卷](release/v399s18/分卷/AoC2_v399s18.zip.001) 和 [第二卷](release/v399s18/分卷/AoC2_v399s18.zip.002)，放在一起，从 .001 打开或按数字顺序二进制拼接。解压后应直接看到 `classes.dex` 和 `assets/`。
3. 在 APK 副本根目录替换 `classes.dex`，按原相对路径合并 `assets/UI/` 下的文件，保留 `classes2.dex` 和其他资源。请勿整目录删除或重复嵌套 `assets`。已经自定义过 v399s10 至 s15 配置的玩家可保留自己的同名文件，本次未改这些配置。
4. 用与已安装版本匹配的签名保存并覆盖安装。签名不匹配时先停止，保留现有安装与存档。完全退出游戏再启动，先用测试存档检查。
5. 需要回退时，恢复同一版本的原 APK 和配套配置。仅想对比某个视觉效果时，可关掉对应开关后重启。

## 功能与开关

文件路径均相对 APK 内的 `assets/UI/`。各组可用 `enabled` 独立控制，首次载入后缓存。

| 配置 | 影响范围 | 验收要点 |
| --- | --- | --- |
| `v399s16_visual/visual_overhaul_config.json` | 顶栏、导航、告警、油量槽、编组卡、回合键、暗角与纸调 | 窄屏仍有边框，卡片 2 像素组色条不盖肖像，回合键内层不再被旧纹理重画 |
| `v399s17_mapstyle/map_style_config.json` | 政治色、地形、海面、国境与城市夜灯 | 远景区分国家，近景可读地形与省界。新增 `relief_max_alpha` 和 `ocean_glint_mul`，兼容旧配置 |
| `v399s18_visual/labels.json` | 国名暖象牙色、字缘和缩放过渡 | 两侧跨界文字位置、旋转与淡出一致，地图缩放时留意长国名 |
| `v399s18_visual/counters.json` | 陆军兵牌、堆叠、选框与组织度等状态条 | 保留国色和计数，`frontlines` 可单独关掉陆军战线提亮 |
| `v399s18_visual/panel.json` | 政治面板肖像、内阁、国策、民族精神 | 可用 `leader_frame`、`cabinet`、`focus_strip`、`spirits` 逐区关闭。国策条沿用基座的 `v399s9_panel/focus_strip.png`，缺图时回退暗底 |

城市绘制参数中 `p6` 是城市等级，真实缩放取自 `Light397.lights` 的 `p1`。新版本以每次绘制的缩放控制灯光密度和附属点数量。铁路灯、闪光、点击范围及结算保持原样。

## 构建与复验

沿用根目录 `AGENTS.md` 的协作模式和 `scripts/build_v399s15.py` 入口，默认输出到 `release/v399s18/`。构建环境使用 Python 3.12、Temurin 17.0.21.1+2、R8/D8 8.5.35、smali 和 baksmali 3.0.4。JDK 路径与工具目录按环境替换。建议使用全新的临时目录导出 smali。

```sh
python -B scripts/build_v399s15.py --tools /workspace/aoc2-toolchain \
  --jdk /workspace/aoc2_tools/jdk-17.0.21.1+2 --keep-smali ../aoc2-v399s18-smali
python -B tests/test_v399s18.py --smali ../aoc2-v399s18-smali
python -B scripts/package_v399s18.py
python -B scripts/package_v399s18.py --verify
```

要做全量基线对照，在独立检出目录以 `eb742ac26908` 的构建脚本和相同工具链导出 s17 smali，再给测试命令追加 `--baseline ../aoc2-v399s17-smali`。脚本以 v399s9 DEX 为固定输入。所有构建都按同一套文件顺序组装，以免不同平台的路径排序改变 DEX 字节。

8 张原创贴图已经随仓库提交，常规构建无需重新生成。若要检查生成结果，用 NumPy 2.3.5 与 Pillow 13.0.0 执行 `python -B scripts/v399s18_art.py --out ../v399s18-art-check`，对比该目录的 `UI/` 和仓库 `assets/UI/`。清单中资产路径相对仓库根目录，成品、整包及分卷相对发布目录，推荐直接用打包脚本的 `--verify`。

## 下一轮实机验收

优先保留同一存档、同一地点和同一昼夜时刻的远、中、近三档截图。随后检查夜景平移、跨图边界国名、密集兵牌的选中与取消、编组卡、回合键，以及本国和外国政治面板。记录设备、Android 版本、屏幕分辨率及 UI 缩放，另行观察长局帧率、温度与触控响应。当前未完成这些手机端检查。
