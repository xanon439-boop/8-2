# v399s42 高优先级闭环：10,596 格大地图 GC 性能优化 + 补给/铺轨硬 Bug 修复 + 完整 APK 双 DEX 审计

[精简 DEX 包](release/v399s42/AoC2_v399s42_DEX.zip) · [主程序](release/v399s42/classes.dex) · [校验清单](release/v399s42/SHA256SUMS.txt) · [验证记录](release/v399s42/验证记录.txt)

已装 `v399s41` 的手机**只需替换 APK 根目录 `classes.dex`** 并重新签名，保留 `classes2.dex` 和 `assets`，无需新开局。本版不改变任何战斗、经济、AI 规则或存档结构。

## 本版核心改动

1. **10,596 格大地图 GC 与大兵团性能热点优化**
   - `src/v399s36-gameplay/RailWorks399s36.java`：`flows()` 改用可复用 `flowQueue / flowQueued / flowEpoch` 缓冲并加入 `flowInUse` 重入保护（同线程嵌套调用自动回退局部缓冲，`try/finally` 释放），消除每次调用约 53 KB 临时数组分配与 O(N) 全表清零；新增轻量 `stateRev` 修订计数。
   - `src/v399s23-gameplay/TurnPerf399s15.java`：`fastPaths()` 保留原三参数签名，新增可复用 `Paths` 四参数重载并仅局部复位访问过的节点，消灭大兵团高频 10 层 BFS 的全图分配开销。
2. **补给视图与铺轨施工 3 项实锤硬 Bug 修复**
   - `src/v399s39-gameplay/RailTouch399s39.java`：新增 `public static void reset()` 彻底清零 `pressed / bar / blocked / time`。
   - `src/v399s36-gameplay/SupplyMap399s36.java`：
     - 统一所有失活分支（退出补给模式、看海、选项、终局、笔刷、`OrderMenu`）调用 `clearActive()` / `RailTouch399s39.reset()`，彻底根治反复切换补给视图后输入锁死；
     - 将错误的 `!getVisible_InGame()` 停用条件修正为 `!getInGameView()`，消除补给视图隐藏基础 HUD 时铺轨自失活；
     - `trace()` 接入 `RailWorks399s36.stateRev` 与 `railLeft` 零分配缓存失效校验（命中缓存绝不调 `Rail361.flows(c)`），并补齐 `CFG.game / getCiv(c) / flow / hub / cap` 判空与越界保护，同回合断线/失守/作业变更后立即刷新连线。
3. **完整 APK 与双 DEX 交叉审计（桌面 `The Moe Reich_1.0.1_sign_sign.apk`）**
   - 247.4 MB / 22,742 文件 ZIP 完整性 **PASS**；
   - `v399s41` 补丁包全部 11,544 个文件与 APK 逐字节一致（0 差异）；
   - 记录 `classes.dex`（9,723 类）与 `classes2.dex`（34 类）存在 5 个历史事件编辑器重名类（`Event_Conditions_NationalSpiritTag` / `WarSupport` / `Event_Outcome_AddNationalSpirit` / `RemoveNationalSpirit` / `WarSupport`），主 DEX 优先加载。

## 审查与构建验证
- 独立审查官 A（性能与重入）：**PASS（Blocker 0 / Major 0 / Minor 0）**
- 独立审查官 B（补给与铺轨修复）：**PASS（Blocker 0 / Major 0 / Minor 0）**
- `scripts/build_v399s42.py` 全量 42 层叠加构建：**PASS（exit 0，27s）**
