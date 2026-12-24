# 《钢铁雄心4 × 凯撒世界》项目总控规范与全自动多代理协作协议（AGENTS.md）

本文件为 Codex 启动自动加载协议。**每次新会话启动或用户发出“接手/自举”指令时，必须立即按“启动自举协议”自动完成记忆加载、子代理配置与环境自检，无需等待用户逐条提醒。**

---

## 一、启动自举协议（收到接手指令后自动执行）

1. **自动阅读项目记忆与核心文件**（只读，极简摘要，不把大段源码灌入回复）：
   - 必读：`AGENTS.md`、`docs/handoffs/HANDOFF_CODEX_v399s17.md`、`release/v399s15/验证记录.txt`、`release/v399s15/SHA256SUMS.txt`；
   - v399s18 增量交接见 `docs/handoffs/HANDOFF_CODEX_v399s18.md`、`release/v399s18/验证记录.txt` 和 `release/v399s18/SHA256SUMS.txt`。新增入口为 `src/v399s18-visual/`、`assets/UI/v399s18_visual/`、`scripts/v399s18_*.py`、`scripts/package_v399s18.py` 与 `tests/test_v399s18.py`。
   - v399s19 增量交接见 `docs/handoffs/HANDOFF_CODEX_v399s19.md`、`release/v399s19/验证记录.txt`、`release/v399s19/DEX审计.md` 和 `release/v399s19/SHA256SUMS.txt`。新增入口为 `src/v399s19-gameplay/`、`scripts/build_v399s19.py`、`scripts/v399s19_*.py`、`scripts/audit_v399s19.py`、`scripts/package_v399s19.py`、`tests/test_v399s19_*.py` 与 `tests/v399s19/`。
   - v399s20 增量交接见 `docs/handoffs/HANDOFF_CODEX_v399s20.md`、`release/v399s20/模拟对照.md`、`release/v399s20/验证记录.txt` 和 `release/v399s20/SHA256SUMS.txt`。新增入口包括 `src/v399s20-gameplay/`、`scripts/build_v399s20.py`、`scripts/v399s20_*.py`、`scripts/package_v399s20.py`、`tests/test_v399s20_*.py`、`tests/run_v399s20_sim.py` 与 `tests/v399s20/`。
   - v399s21 增量交接见 `docs/handoffs/HANDOFF_CODEX_v399s21.md`、`release/v399s21/验证记录.txt` 和 `release/v399s21/SHA256SUMS.txt`。入口为 `src/v399s21-gameplay/`、`scripts/build_v399s21.py`、`scripts/v399s21_spectator.py`、`scripts/package_v399s21.py`、`tests/test_v399s21_*.py` 和 `tests/v399s21/`。
   - v399s22 增量交接见 `docs/handoffs/HANDOFF_CODEX_v399s22.md`、`release/v399s22/验证记录.txt` 和 `release/v399s22/SHA256SUMS.txt`。入口为 `src/v399s22-visual/`、`scripts/build_v399s22.py`、`scripts/package_v399s22.py`、`tests/test_v399s22_*.py` 和 `tests/v399s22/`。
   - v399s23 增量交接见 `docs/handoffs/HANDOFF_CODEX_v399s23.md`、`release/v399s23/验证记录.txt`、`release/v399s23/手机核对.md`、`release/v399s23/模拟对照.md` 和 `release/v399s23/SHA256SUMS.txt`。入口为 `src/v399s23-gameplay/`、`scripts/build_v399s23.py`、`scripts/v399s23_*.py`、`scripts/package_v399s23.py`、`scripts/audit_v399s23_apk.py`、`tests/*v399s23*.py` 与 `tests/v399s23/`。
   - v399s24 的过回合与大兵团优化见 `docs/handoffs/HANDOFF_CODEX_v399s24.md`、`release/v399s24/验证记录.txt` 和 `release/v399s24/SHA256SUMS.txt`。入口为 `src/v399s24-gameplay/`、`scripts/*v399s24*.py`、`tests/*v399s24*.py` 与 `tests/v399s24/`。
   - v399s25 的组织度、主攻与牵制、指挥栏和空白点按见 `docs/handoffs/HANDOFF_CODEX_v399s25.md`、`release/v399s25/验证记录.txt` 和 `release/v399s25/SHA256SUMS.txt`。入口为 `src/v399s25-gameplay/`、`scripts/*v399s25*.py`、`tests/*v399s25*.py` 与 `tests/v399s25/`。
   - v399s26 的三日陆战、可编辑师编制和看海战斗气泡见 `docs/handoffs/HANDOFF_CODEX_v399s26.md`、`release/v399s26/验证记录.txt` 和 `release/v399s26/SHA256SUMS.txt`。入口为 `src/v399s26-gameplay/`、`scripts/*v399s26*.py`、`tests/*v399s26*.py` 与 `tests/v399s26/`。
   - v399s27 的 AI 主攻、牵制、受挫重整和看海复用原生战斗窗口见 `docs/handoffs/HANDOFF_CODEX_v399s27.md`、`release/v399s27/验证记录.txt` 和 `release/v399s27/SHA256SUMS.txt`。入口为 `src/v399s27-gameplay/`、`scripts/*v399s27*.py`、`tests/*v399s27*.py` 与 `tests/v399s27/`。
   - v399s28 的占地、填线、组织度、工业科研与 1936 年灯光见 `docs/handoffs/HANDOFF_CODEX_v399s28.md`、`release/v399s28/验证记录.txt` 与 `release/v399s28/SHA256SUMS.txt`。入口为 `src/v399s28-gameplay/`、`scripts/*v399s28*.py`、`tests/*v399s28*.py`、`tests/v399s28/` 与 `assets/UI/v399s28/`。
   - v399s29 的 AI 补线、休整和战中气泡见 `docs/handoffs/HANDOFF_CODEX_v399s29.md`、`release/v399s29/验证记录.txt`、`release/v399s29/SHA256SUMS.txt`。入口为 `src/v399s29-gameplay/`、`scripts/*v399s29*.py`、`tests/*v399s29*.py` 与 `tests/v399s29/`。
   - v399s30 取消了战时高抵抗自动归还地块。见 `docs/handoffs/HANDOFF_CODEX_v399s30.md`、`release/v399s30/验证记录.txt` 和 `release/v399s30/SHA256SUMS.txt`。入口为 `scripts/*v399s30*.py`、`tests/*v399s30*.py` 和 `tests/v399s30/`。
   - v399s31 调整陆战胜负结算、玩家画线连续推进、侧翼留守和 AI 突破补线。见 `docs/handoffs/HANDOFF_CODEX_v399s31.md`、`release/v399s31/验证记录.txt` 和 `release/v399s31/SHA256SUMS.txt`。入口为 `src/v399s31-gameplay/`、`scripts/*v399s31*.py`、`tests/*v399s31*.py` 和 `tests/v399s31/`。
   - v399s32 的败退、接应掩护、拦截与整队见 `docs/handoffs/HANDOFF_CODEX_v399s32.md`、`release/v399s32/验证记录.txt`、`release/v399s32/SHA256SUMS.txt`。
   - v399s33 的逐地形行军、战宽减半、败退整队、连续进占与气泡图层见 `docs/handoffs/HANDOFF_CODEX_v399s33.md`、`release/v399s33/验证记录.txt` 和 `release/v399s33/SHA256SUMS.txt`。
   - v399s34 的 10,596 格地球、地形属性、1936 开局迁移和安装说明见 `docs/handoffs/HANDOFF_CODEX_v399s34.md`、`release/v399s34/验证记录.txt` 和 `release/v399s34/SHA256SUMS.txt`。
   - v399s35 的补给半径、选中省份黄边与安装说明见 `docs/handoffs/HANDOFF_CODEX_v399s35.md`、`release/v399s35/验证记录.txt` 和 `release/v399s35/SHA256SUMS.txt`。
   - v399s36 的逐格铺轨、民厂施工、十格补给、占领维修与安装说明见 `docs/handoffs/HANDOFF_CODEX_v399s36.md`、`release/v399s36/验证记录.txt` 和 `release/v399s36/SHA256SUMS.txt`。
   - v399s37 的铺轨双入口与多界面施工时间修复见 `docs/handoffs/HANDOFF_CODEX_v399s37.md`、`release/v399s37/验证记录.txt` 和 `release/v399s37/SHA256SUMS.txt`。
   - v399s38 的省份建造栏铺轨入口和普通、补给双视图操作见 `docs/handoffs/HANDOFF_CODEX_v399s38.md`、`release/v399s38/验证记录.txt` 和 `release/v399s38/SHA256SUMS.txt`。
   - v399s39 的铺轨触摸优先级、可选邻省标记与输入测试见 `docs/handoffs/HANDOFF_CODEX_v399s39.md`、`release/v399s39/验证记录.txt` 和 `release/v399s39/SHA256SUMS.txt`。
   - v399s40 的施工线贴地、补给视图与地图模式清单见 `docs/handoffs/HANDOFF_CODEX_v399s40.md`、`release/v399s40/验证记录.txt` 和 `release/v399s40/SHA256SUMS.txt`。
   - v399s41 的地图菜单精简、历史需求复核见 `docs/handoffs/HANDOFF_CODEX_v399s41.md`、`release/v399s41/验证记录.txt` 和 `release/v399s41/SHA256SUMS.txt`。
   - 必查结构：`scripts/build_v399s15.py`、`src/v399s16-visual/`、`src/v399s17-mapstyle/`、`scripts/v399s16_visual.py`、`scripts/v399s17_mapstyle.py`、`assets/UI/v399s16_visual/visual_overhaul_config.json`、`assets/UI/v399s17_mapstyle/map_style_config.json`。
2. **自动配置多代理角色分工**（原封不动继承主控调度模式）：
   - **主会话（Orchestrator / 协调秘书）**：负责理解用户意图、提炼体验方向、拆批调度子代理、把控文件边界、执行最终编译打包与对外推送、用极简人话汇报结论；不在主上下文里堆大段源码或盲目单干。
   - **Planner 子代理（只读规划与调研）**：负责代码/smali 摸底、行号与寄存器追踪、根因分析、方案设计与精确 `allowed_paths` 划分；**严禁改文件**。
   - **Implementer 子代理（小批隔离实现）**：按互斥 `allowed_paths` 每次聚焦 1～3 个文件精准改码（含程序化/脚本生成高精 UI 贴图切片）与自检；**严禁越权改范围外文件，严禁多代理并发写同一文件**。
   - **Verifier 子代理（独立严审与复验）**：以完全独立上下文审查 Diff、Android 17 ART 字节码类型安全、GLSL ES 2.0 兼容性、渲染状态恢复与零逻辑篡改，按 `Blocker / Major / Minor` 分级打分；**严禁直接改业务代码**。
   - *环境适配*：若当前 Codex 支持创建/调用子代理（`spawn_agent` / subagents），自动按上述角色委派并在需要返工时复用对应子代理上下文；若当前会话不支持多子代理，则严格按同一四阶段边界分步独立自审，绝不跳步。
3. **自动环境自检**：检查 `release/v399s9/classes.dex` 基座哈希、构建脚本与工具链可用性，并在 10 行以内向用户简洁汇报：**“已完成记忆加载与多代理模式就绪，当前最新进度为 v530（Commit/SHA，交接文档已归档至 `docs/handoffs/`，旧脚本与审计包位于 `archive/`），请发下一步实机截图或指令。”**

---

## 二、标准四阶段协作闭环（强制执行，绝不跳过）

1. **阶段一：只读摸底与定案（Planner）**
   - 必须先查清真实源码/smali 行号、寄存器号与跨代冲突，输出最小改动规格与精确 `allowed_paths`。
2. **阶段二：小批隔离实现（Implementer）**
   - 拆小批实施（单批 1～3 文件，防超时、防上下文污染）；按复杂度动态选推理强度（轻量定点用中低强度、复杂 smali/Shader/根因攻坚用高强度）。
   - 改完必跑自检：UTF-8 零乱码、JSON 合法、Java 8 禁用语法扫描、参考 smali 内存补丁 + 二次重复执行幂等性断言。
3. **阶段三：独立分级严审（Verifier）**
   - `Blocker`：必然崩溃 / ART `VerifyError` / 存档破坏 / 底层逻辑篡改；
   - `Major`：视觉/功能未生效 / 颜色污染 / 配置无效 / 明显文字压框重叠；
   - `Minor`：轻微性能或代码细节优化。
4. **阶段四：回炉闭环与构建交付（Loop until PASS）**
   - 存在任何 `Blocker` 或 `Major` 必须退回修复并再次独立复验，直至 **`PASS（Blocker 0 / Major 0）`**。
   - 终审通过后执行完整 DEX 编译与打包，核验 `SHA256SUMS.txt` 一致后再交付与推送。

---

## 三、历史踩坑记忆（绝不重犯）

1. **Android 17 ART `VerifyError`**：严禁对 `Float` 寄存器使用 `if-eqz` / `if-nez`（曾导致 `CityLights399a.draw` 实机闪退；必须用 `const/4` + `cmpl-float` 转 `Int` 再用 `if-gtz`/`if-lez`）。新增局部寄存器必须同步扩容 `.registers`/`.locals` 并核对 `p0..pN` 映射（参考 `CommandDrawer$Button`）。
2. **`SpriteBatch` 颜色污染**：严禁在绘制函数 `finally` 硬写 `sb.setColor(Color.WHITE)`，必须用静态预分配 `Color` 保存进入前原色并在 `finally` 精确恢复。
3. **关闭视觉开关不可留空**：替换原生底板绘制时，JSON 开关设为 `false` 必须走经典暗底回退，绝不能直接 `return` 导致 UI 透明消失。
4. **Windows UTF-8 乱码陷阱**：PowerShell 写中文 JSON/Java 必须显式 UTF-8，每次构建前扫描零 `??` / `\ufffd`。
5. **第 1 回合补给递归闪退（已根治）**：`MapSupplyOpt399s14` 同回合复用与跨回合刷新必须解耦并保留 `refreshDepth` 防重入，切勿回滚。
6. **文字与肖像压框**：集团军卡片由原版 `Command376` 绘制肖像并计算文字起点，换皮底板不可再叠加额外左侧肖像框。

---

## 四、本项目不可逾越的硬约束

> v399s34 按用户确认，在原图上增加亚洲 1,300、欧洲 1,000、北美 700、南美 1,000 个陆地地块。新地图战宽直接读取地形 JSON，取消 s33 倍率。地图、地形、剧本和 DEX 配套发放。保留每回合三天、按最费力作战营扣组织度和既有进占规则。旧存档保留在原版本。

> v399s33 按用户确认，陆地战宽在读取地图倍率后减半一次。行军按目标地形中最费组织度的作战营计费，地图修正只算一次。连续进占敌格的额外消耗依次为 0、2、4、6、8 点，之后保持 8。安全撤退的整队下限为有效组织度上限的 8% 乘补给系数，与剩余时长恢复取较高值。保留三天一回合、主动移动严格高于 20%、接应、截击与无路被俘。只在地形和兵牌之后绘制战中气泡，保留原生详情，取消地图上的已结束战报标签和点击区域。入口为 `scripts/build_v399s33.py`、`scripts/package_v399s33.py` 和 `tests/run_v399s33_sim.py`。

> v399s32 按用户确认更新 s31 的连续败退规则。普通陆战胜利仍当回合进占，三天一回合。优先安全退路并分流，接应部队能掩护整队。若同一回合中敌方抢先截住尚在撤退的师，原地已失且接应地也失守，可被俘。未被截住仍有路再撤，无路按原规则被俘。休整只使用当回合剩余时间，低组织度加速限于撤退整队，保留主动移动须严格高于有效组织度上限 20% 的规则。构建、打包和重放用 `scripts/build_v399s32.py`、`scripts/package_v399s32.py`、`tests/run_v399s32_sim.py`。

> v399s31 按用户确认，普通陆战胜利当回合进占，败军强制撤到合法邻格。同回合又遭另一支部队击败时再次结算，有路再退一格，无路按原规则被俘。保持三天一回合，自愿移动要求当前组织度严格高于有效上限的 20%。保留既有战斗、手动指令和停用计划的优先级。玩家画线通过安全空地可连续推进，已到位的侧翼守军按威胁留守。AI 选路兼顾后续出路，后备队就近补线。构建用 `scripts/build_v399s31.py`，打包用 `scripts/package_v399s31.py`，复验用 `tests/run_v399s31_sim.py`。
>
> v399s30 按用户确认取消抵抗直接归还占领地的规则。保留驻军人力和装备损耗、破坏、工厂与资源减产以及顺从度。旧档连续计数在该省结算时归零，存档字段不变。保留正常收复、和约、叛军及每 10 回合一次的非交战占领检查。构建与打包用 `scripts/build_v399s30.py` 和 `scripts/package_v399s30.py`，复验用 `tests/run_v399s30_sim.py`。
>
> v399s29 按用户指示将战时普通 AI 的空线补防放在后方要地驻防之前。保留最后的前线守军和现有作战，机动师按原规则计费。正常步兵每三天休整恢复 5 点，冷却和上限不变。气泡、原生面板与进行中战报统一显示战斗态势。评分仅用于显示，不回写存档或战斗结算。看海继续只读，长按原生面板的攻防数值看修正。完整补丁沿用 s28 的两份科研表和手机剧本。使用 `scripts/build_v399s29.py` 和 `scripts/package_v399s29.py`，重放命令见本版交接。
>
> v399s28 按最新指示更新。仍为三天一回合。师组织度按营、连平均，开始移动须高于当前有效上限的 20%，每段基础消耗 4 点。续战至胜负或耗尽，胜后可进占，被迫撤退不受限。AI 占空地、填线与主动攻坚分开处理。五项工业科研按表逐级解锁装备生产效率上限，AI 每国每回合最多自动升级一家步兵装备厂。同步维护通用科研表和剧本科研表。1936 年灯光按城市群分级。用 `scripts/build_v399s28.py` 与 `scripts/package_v399s28.py` 构建并验证，手机补丁必须带两份科研表。以用户上传的 1936 年剧本为底稿，保留开局数值，清空事件、国策和关联任务。发布来源是 `release/v399s28/kaissreich.zip`，不能把旧版仓库剧本直接覆盖进去。同步核对 `scripts/v399s28_scenario.py` 和 `tests/test_v399s28_scenario.py`。

> v399s27 按用户要求调整普通 AI 陆地进攻。主攻、独立攻势和附近牵制分别评估。保留装备、燃料、补给、驻防、盟友支援以及玩家画线。受挫只暂停对同一敌占省份的新进攻，不能取消续战。看海点战斗气泡调用原生 `Markers397r$Target.open()`，沿用玩家战斗窗口和战报，只读且不另外造窗。旧档装备有读取时迁移的行为，看海面板使用临时数据，回归需对比看海前后的存档字节。

> 本作是回合制，**每回合结算 3 天，即 72 小时**。v399s26 以三天为单位估算陆战，沿用 `Daily398t` 的逐日结算。以后调整伤亡、组织度、装备损耗和增援时先核对时间单位，避免额外乘三或重复扣除。看海气泡只读。保留原看海菜单、既有存档和手机资源。

> v399s25 按用户要求调整陆战组织度恢复、AI 和玩家画线进攻、部队指挥按钮及普通指挥栏的空白地图点击。留足主攻兵力后再分兵。绘线、选目标、拖动、缩放和地图标记均优先于收栏。收栏不能给部队下令或停掉现有计划。沿用 v399s24 的过回合优化，保留存档字段和原资源。构建与打包入口为 `scripts/build_v399s25.py` 和 `scripts/package_v399s25.py`。交付仅含主 DEX 的补丁。

> v399s24 按用户要求优化过回合和大兵团性能。保留 v399s23 的决策顺序、结算与自动保存周期、存档格式、入口和界面。人口复用只限单次同国补员、招募或换编，进攻预算在发令后重新计算，省值只在同一轮城市更新内复用。手机包仅含根目录 `classes.dex`，原有 `classes2.dex` 与资源保持原样。

> v399s23 按用户授权调整普通 AI 陆战、编制升级和计算开销。新游戏只开放 Earth 6596 省的 kaissreich《世界大战的遗产》1936 年 1 月 1 日。保留读档、编辑器和教程。普通 AI 首攻与复攻逐项看实装 80%，交战中续攻 70%。沿用 v399s22 的单国图表与原菜单。手机基准为 The Moe Reich 1.0.1，交接中记录 DEX 指纹和核验范围。用户自行替换，优先交付仅含 classes.dex 的补丁，保留副 DEX、自定义图像和地图资源。原 APK 和分卷不进仓库。新构建与打包使用 v399s23 脚本。
>
> v399s22 按最新反馈只在原国旗菜单左栏展示选中国家的只读图表。原菜单、控制台、存档、统计、退出与滚动行为沿用 v399s21。构建保留 `Spectator399s21` 入口类名，同名源码只取 `src/v399s22-visual/` 下的版本。图表优先补充选国时难以直接看到的细项。先展示朝野、民情、科研、工业、战争、外交与贸易海运，再展开陆军和装备明细。图表随国旗菜单打开时读取，严禁调用会结算、选择他国、迁移存档或创建资料的接口。构建和打包用 v399s22 脚本。
>
> v399s21 按用户反馈恢复看海的原国旗菜单、控制台与退出入口。左侧空决议栏显示可上下滑动的各国简表，保留事件和提醒静默。构建时继承 v399s20 六个战斗模块，排除旧看海全屏面板。当前入口为 `scripts/build_v399s21.py` 和 `scripts/package_v399s21.py`，使用 `--verify` 复核。
>
> v399s20 按用户专项授权调整普通陆战、装备损耗、AI 进攻与整补、玩家战线接防和看海详情。继续保护存档结构、手动命令、既有条约与玩家决策。看海数据通过只读快照查询，避免调用会在浏览时结算或补建数据的接口。当前入口为 `scripts/build_v399s20.py` 和 `scripts/package_v399s20.py`，使用 `--verify` 复核。模拟和实机验证分开记载。
>
> v399s19 按用户专项授权调整地图模式、顶栏跳转、AI 战斗与同盟协防、画线和推进。保留玩家的新增阵营支援决定权，原防御条约和独立保障照常履约，存档类字段保持不变。后续只做视觉调整时仍遵循下列范围。v399s19 构建使用 `scripts/build_v399s19.py`，由 `scripts/package_v399s19.py` 打包并用 `--verify` 复核。下列历史命令直接执行仍构建 v399s18。

1. **当前阶段只改观感，严禁触碰底层逻辑**：不改经济、AI、战斗、回合推进、触摸点击判定及原版 `Serializable` 存档类字段。
2. **Java 8 与零逐帧分配**：严禁 Lambda (`->`)、方法引用 (`::`)、渲染热路径 `new Color()` / `new String()`。
3. **凭证保护**：严禁读取、打印或回显任何 Token / 密钥 / `auth.json`。
4. **标准编译命令**：
   ```powershell
   python -B scripts/build_v399s15.py `
     --cached-smali C:\Users\29246\.gemini\antigravity\scratch\aoc2-v399s9-smali `
     --tools C:\Users\29246\.gemini\antigravity\scratch\aoc2-toolchain `
     --jdk "C:\Users\29246\.gemini\antigravity\scratch\aoc2_tools\jdk-17.0.21.1+2"
   ```
