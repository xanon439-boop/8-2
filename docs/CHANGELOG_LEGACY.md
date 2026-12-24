# 文明时代2（AoC2）安卓模组 · 钢铁雄心4 / 凯撒帝国风格

简体中文。基于 Age of Civilizations II（The Moe Reich / Earth 地图）安卓版进行深度改造，向《钢铁雄心4》（HOI4）即时制玩法与界面体系看齐，剧本参照《凯撒帝国》（Kaiserreich）。

- **当前主线版本**：**`v530`**（`2026-12-23`）
- **最新构建产物**：[`release/v530/classes.dex`](release/v530/classes.dex)（[SHA-256 校验值](release/v530/SHA256SUMS.txt)：`596fd8ee97db181d8c6bb60d4a3d6caaa8af5429bc2573cb313fb5029473d575`）
- **10,596 省地球地图数据包**：[`release/v399s34/`](release/v399s34/)（`data.zip`、`kaissreich.zip`、`terrain_types.zip` 及 `assets/`）

---

## 最新版本亮点（v520 – v530）

- **v530**：清除残留的回合制界面痕迹（无缝 `00:00` HUD 与玩家身份识别、拦截 RTO2 滚动/操作泄漏、将 33 处回合制文案统一为“天”）。
- **v528 – v529**：彻底去除回合制时间残留（64 位行军编解码与即时抵达、单日战斗与民族精神时间统一、RTS 单一时钟驱动与非暂停菜单、修复 `00:00` 卡死）。
- **v524 – v527**：Plan A 交互与平衡性大修（精简陆军操作、单点卡片编入、铁路一键战略部署、双击选省、拖动防误触、战斗下限与多方向/要塞/超宽修正、AI 生产预算与海陆平衡、音效反馈与性能缓存）。
- **v520 – v523**：HOI4 顶栏 9 图标与抽屉、四态战术 HUD、防线/撤退线、拆分一半部队、战斗/补给预警与三轮深层审计修复。
- **v500 – v519**：Clausewitz 风格实时时钟引擎、3D 工事/工厂/港口与建设系统直连、手机快捷指挥 HUD、HOI4 陆战完整机制。
- **v399s34 – v400**：10,596 格高精度地球地图与地形参数、逐格铺轨与补给半径、地图模式精简。

> 历史版本的详细更新日志已归档至 [`docs/CHANGELOG_LEGACY.md`](docs/CHANGELOG_LEGACY.md)，各阶段交接文档位于 [`docs/handoffs/`](docs/handoffs/)，早期版本的完整发布包可在 [GitHub Releases](../../releases) 及历史 Tag 中获取。

---

## 仓库目录结构

| 目录 / 文件 | 用途说明 |
| --- | --- |
| `src/` | 按阶段组织的 Java 模组源码（`v399s*`、`v400`、`v500` 等模块） |
| `scripts/` | 当前主线构建与校验脚本（核心入口 `scripts/build_v530.py`、打包与地图工具） |
| `release/` | 仅保留构建基座 `v399s9/classes.dex`、10,596 省地图数据 `v399s34/` 与最新构建 `v530/` |
| `assets/` | UI 贴图皮肤、国策与资源表、1936 凯撒帝国（`kaissreich`）剧本与事件配置 |
| `data/` | 地图投影、坐标表、KR 美术素材清单与 DEX 裁切分析表 |
| `tests/` | 单元测试、模拟战局验证与 DEX 完整性检查 |
| `tools/` | DEX 调用解析、反汇编分析、制作台一致性工具等 |
| `docs/` | 各阶段设计规格文档（`v399s9_*_spec.md`）、历史日志与交接文档（`docs/handoffs/`） |
| `notes/` | 长期参考笔记（`AoC2_对话记忆.md`、`国策树编写教程.txt`） |
| `archive/` | 已归档的早期历史脚本（`archive/scripts/`）与旧审计/预览包（`archive/notes/`） |
| `AGENTS.md` | 多代理协作协议、历史踩坑记录与项目硬约束 |

---

## 安装与构建

### 安装最新 DEX（v530）
1. 先备份原游戏 APK（适用 The Moe Reich 1.0.1 / 配套 10,596 省地球底包）与本地存档。
2. 使用 [`release/v530/classes.dex`](release/v530/classes.dex) 替换 APK 根目录下的同名 `classes.dex`（保留副 DEX 及原有资源）。
3. 如首次升级至 10,596 省地图，请同时合入 [`release/v399s34/`](release/v399s34/) 下的地图、地形与剧本文件。
4. 重新签名并覆盖安装，建议新开存档体验。

### 从源码构建 v530
构建链以 [`release/v399s9/classes.dex`](release/v399s9/classes.dex) 为基座，需准备好 JDK（Java 8 编译目标）、`smali/baksmali` 与 `r8lib.jar`：

```bash
python3 scripts/build_v530.py
```

默认输出新的 `release/v530/classes.dex` 与 `release/v530/SHA256SUMS.txt`；也可通过 `--output <路径>` 指定自定义输出位置。
