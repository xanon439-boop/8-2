# AoC2 v399s3 第一轮静态审计

下文保留原始基线的发现与优先级。当前已完成 19 项中的 16 项。3 项 P0 和 12 项 P1 均已有修复与离线回归，余下 3 项属于 P2。[七项修复、剩余项与手机复测](../../release/v399s3-critical/修改清单与手机验收.md) · [上一版八项修复](../../release/v399s3-lowrisk/修改清单与手机验收.md)

本轮发现 **3 项 P0、12 项 P1、4 项 P2**。应最先修复 P0-01。玩家在带有内置剧本的地图上首次保存自建剧本，就可能让该地图下次启动停在失败页。P0-02 和 P0-03 涉及写入失败和暂存分片损坏，两者的触发条件与恢复方式不同。

| 基线与证据 | 结果 |
| --- | --- |
| 用户提供的 ZIP | `AoC2_v399s3_陆军行军与燃油效率调整.zip`，仅含根目录的 `classes.dex`，与仓库底包逐字节一致 |
| DEX | 13,041,568 字节，SHA-256 `60f819aeda36504ac6b12dc71d0cdbe16a5bc068ab9f2955ca0faa96def3e591` |
| 全库扫描 | 9,391 个类，54,735 个方法定义，29,876 个字段定义。对照原始 ID 表检查 541,916 处调用和 352,298 处字段访问，扫描范围内确定的内部链接错误为 0 |
| 行为核验 | 直接追踪该 DEX 的 smali。从原 DEX 转译的 JVM 方法在临时目录或受控输入下运行了剧本索引、存档恢复、事件日期、双指取消四组对照 |
| 范围边界 | 当前基线没有完整 APK、Manifest、原配 v399s3 资源、Android 真机或用户存档。DEX 全库做了结构扫描，业务入口按模块追踪和抽查。资源覆盖、ART、整局模拟及手机帧率仍待验证 |

下文的“离线复现”指运行转译后的原游戏方法，替换文件根、平台对象或输出观察点。“静态确认”指可以从可达方法和明确的状态变化推出结果。“条件”列明需具备的文件、数据或设备状态。方法名与行号以该版本 baksmali 输出为准。[核验记录](evidence/verification.md) · [完整链接扫描计数](evidence/dex-link-summary.txt) · [横屏交互方案](hud.md)

## P0 · 启动和数据完整性

### P0-01　首个自建剧本污染地图索引，重启停在失败页〔离线复现〕

- **触发**　当前地图有内置剧本，本地尚无剧本索引，至少一个将被复制的内置标签在本地没有可读的同名 `_INFO.json`。在 Android 本地保存第一个自建剧本，再回读或以该地图冷启动。
- **根因**　`ScenarioEvents399s.updateIndex` 把内置标签复制进本地索引，再追加自建标签。`Game_Scenarios.loadGame_Scenarios(boolean)` 先登记内置，再把同名本地行登记一次。读取不存在的本地内置 `_INFO.json` 时退出整段元数据循环，排序继续按标签表长度访问年份表。样本内置 `builtin`、自建 `custom`，两个加载参数均实抛 `IndexOutOfBoundsException: Index 1 out of bounds for length 1`。`Menu_InitGame.loadAssets → reportStartupFailure` 把加载步置为 −1 并显示失败页。
- **根治与验收**　本地索引只登记本地剧本，读取时按来源解析并校验完整记录后一次入表。迁移旧污染索引时验证本地实体，保留真正存在的自建或覆盖版本。用全新、已污染、内置与本地同名三套测试目录，核对编辑保存、剧情列表、冷启和切换地图。只改测试索引为 `custom;`，原方法已可正常加载同一份元数据。

### P0-02　覆盖剧本不是整套提交，失败可留下两代数据〔静态确认 · I/O 条件〕

- **触发**　编辑已有剧本，改变事件与其他内容。事件分片写成后，后续分片写失败。另一路是省份 Buff 分片 `_PB` 写失败。
- **根因**　`Game.saveScenarioFiles399s → ScenarioEvents399s.write` 先发布 `_E`，之后逐个写其他分片、信息及索引。`Game.saveScenarioResult399s` 的失败结果无法恢复先前已替换的旧事件。`PBBridge.onScenarioSave → PBManager.saveScenarioBuffs` 的写错只作提示，外层仍可能返回成功。影响对象是剧本编辑器的覆盖保存。
- **根治与验收**　用同一文件系统暂存完整一代剧本，包含事件、Buff、元数据和各分片。全部校验后才切换有效代，保留上一完整代。把每个分片的写入结果交回同一提交者。用剧本副本分别在写完 `_E` 后及写 `_PB` 时注入失败，核对失败反馈、重启选中的代和全套文件内容；恢复空间后再次保存要能成功。

### P0-03　一个损坏的待提交存档可挡住同地图所有槽〔离线复现 · 复合故障〕

- **触发**　战役存档已写 `ready`，一份待发片损坏，校验失败就会挡住同地图存档列表。如果此前已有分片发布，受影响的槽还会混合新旧数据。离线实验复现了两种后果同时发生的情形；单纯在两片之间中断，原恢复流程可完成提交。
- **根因**　`SaveDisk399s.recover` 拒绝校验失败的待发片，但已发布片没有可切回的完整旧代，`ready` 继续存在。`SaveStore399s.recoverAndRead` 在读取地图存档目录前要求事务恢复，`rows` 在失败分支返回空表，后续保存、删除同样要先恢复。这会阻断访问其他槽，不能据此断定其他槽的数据已损坏。
- **根治与验收**　保留按槽可恢复的完整代，在切换有效指针前完成校验。恢复失败时隔离具体事务，界面列出健康槽并指出受影响的槽。用两个测试槽，在其中一个触发上述顺序，另一个须可列出、读写。验证正常中断前滚以及删除事务在索引替换前后恢复的两个对照，现版这三种正常恢复均已通过离线测试。

## P1 · 游戏规则与跨回合状态

| 编号与证据 | 触发与影响 | 根因定位 | 根治方案与验收 |
| --- | --- | --- | --- |
| **P1-01 三日回合漏事件** · 离线复现 | 普通剧本事件只在 1936-01-02 开放。回合采样日为 1、4、7 日，事件连条件判断都没进入。作为对照，4 日单日事件进入一次，单独扫描 2 日也进入一次 | `Game_Calendar.updateDateNextTurn → nextDays(3)` 整体推进。随后 `Turn_NewTurn.doAction → EventsManager.checkEvents → Calendar398k.scan` 只比较当前日期与起止窗口。限普通日历事件，`krdef:` 模板另走执行器 | 对日历事件保存上次完成扫描的游戏日期，按跨过的日期及窗口交集调度，复用原有条件与排队防重。验证单日、跨月、长窗口条件晚成立、可重复事件和同回合重读档，分别核对日期与触发次数 |
| **P1-02 同图读档串剧本** · 静态 | 先选 KR 再载同一地图的非 KR 战役，或反向操作。科研特例及起始日期可来自先前剧本 | `Game.loadSavedGame / loadSavedGame_NEW` 恢复 `Game_Scenarios.sActiveScenarioTag`，没有同步依赖的 `Game.scenarioID`。`Calendar398k.official → GuardResearch398n.extend` 及 `PartyElections.openingDate` 仍按序号取剧本信息 | 在读取回调和科研安装前，用稳定标签恢复本局唯一身份并刷新据此生成的缓存。双向交叉载入、冷启动直接载入，分别比较科研选项及选举日期；单测已移除剧本标签的兼容流程 |
| **P1-03 旧档继承上局 AI 侵略性** · 静态，兼容条件 | 先加载高或低侵略性的战役 A，再加载缺辅助分片 `_2` 的旧战役 B。B 的行为可因先前进入的 A 不同而改变 | 两条 `Game.loadSavedGame*` 路径只在成功读取该分片后覆盖静态 `Game_Calendar.AI_AGGRESSIVNESS`。`Game_NewGame.updateDeclareWar` 读取这项值 | 在战役载入端按文件版本恢复完整设置。旧格式合法缺项采用该格式的明确初始值，已损坏的新格式给出读档诊断。用同一 B 分别从高、低侵略性的 A 进入，结果须相同 |
| **P1-04 宣传顾问加成无效** · 静态 | 任命内置“战时宣传部长”花 100 政治点数，面板显示战争支持度 +14 个百分点。基础 65、其他修正为零时仍为 65，错过 75% 对应的政治点数增益 | `Advisors.equip` 保存任命，`Advisors.warSupportBonus` 汇总槽位，全 DEX 没有调用它。`WarSupportRules.valueAtBase` 结算精神、厌战和损失时遗漏顾问；`PoliticalPower.baseGain390` 使用此有效值 | 在有效支持度公式加入顾问比例 ×100，统一限幅，基础值仍独立存档。核对任命后 79、卸任回到 65、读档后无重复叠加，以及点数收益的 75% 门槛 |
| **P1-05 燃油征购满库仍扣费** · 静态 | “紧急燃油征购”承诺 250 燃油、40.0 政治点数、10 回合冷却。450/450 时实收 0，440/450 时实收 10，两者都扣全价并进冷却 | `DecisionDesk$Status.ready / requirement` 的可执行判断忽略余量，`DecisionDesk.purchaseEquipment` 调用无回执的 `Equipment.add`。`FuelStorage.credit → post → limited` 将实际入库截到容量 | 保留固定 250 的交易。展示与执行共用库存容量报价，确认可完整入库后一次提交入库、扣费及冷却。玩家和 AI 共用该条件。测试可用空间 0、10、249、250 及连续点击 |
| **P1-06 缺油舰队仍可给满岸轰** · 静态 | 无敌舰的海区，仍在任务中的己方舰队燃油供应率降到 0。贴岸 6 艘战列舰仍能给邻岸攻击 +15% | `ShoreSupport399s.bombardment` 按巡洋舰、战列舰原始数量统计。`NavalRules.fleetControl` 在敌方海力为零时给出通航制海值 1。`FuelLogistics.missionPower` 的缺油修正没有进入舰炮贡献；`DivisionCombat.turnlogBody_strength` 将其乘进攻强 | 保留海区和沿岸条件，按实际舰队燃油作战能力缩放每支舰队的岸轰贡献。用舰队撤离、0%、部分、100% 供应以及有敌舰场景，对照预览与每日实际结算 |
| **P1-07 运输交付失败仍结算撤退损失** · 静态，故障条件 | 某国本轮应收到运输船，交付暂时失败。若无备用运力且撤退已等候 3 次，这轮可额外损失约四分之一人员；本轮稍后补发运输船无法纠正 | `NavalSettlement.deliverTransports` 丢弃 `step` 的失败结果。`PhaseSettlement.advance` 继续调用 `LandingCombat.retreatCountry / stranded` 并登记撤退已结算，`NavalSettlement.fleets` 的后续重试只补交付 | 按国家记录本轮交付已完成或无须交付，再结算该国的不可逆撤退损失。以有岸线、无备用船、等待计数 3 的测试档，在一次交付故障与健康分支对照人员、船数、结算次数；其他国家应继续结算 |
| **P1-08 双段行军执行前不复核装备** · 静态 | 摩托化师下令时车辆齐装率刚达约 87.5%，路线含一段粗糙地形。回合维护先造成磨损、供给通路仍在，原已排订单仍可通行，而相同装备重新下令不能选此路线 | 下令时 `MobileReserve.allowed / via → CrossProvinceMarch.roughLegs` 检查装备与两段地形。`DivisionCombat.turnlogBody_resolve → MobileReserve.checkRoutes / settlementAllowed` 只重查控制和通行；先执行的 `DivisionLogistics.maintain → Equipment.wear` 可改变车辆 | 结算时以订单内的实际师和原路线重算双段资格，失败给出中止原因并释放预留。用 87.5% 两侧、平地对照和下令后磨损三种条件验收，同时核对军需、燃油只计实际动作 |
| **P1-09 暂停的多阶段计划被清空** · 静态 | 暂停计划后，友方推进或撤退使旧线五跳内找不到新边线。有部队在案时，下回合前线、目标和后续阶段可一起消失 | `BattlePlans.player → ArmySlots.step` 在暂停时仍随动。`ArmySlots.nearestFront` 的搜索上限是五跳；`followFront` 在候选为空时清掉用户计划。前线为空后，后续更新也不再重建 | 区分用户锚点、阶段与计算出的当前边线。失联时记录待重算状态，暂停下令并保留原阶段。用暂停三阶段案把边界移开六省再移回，检验目标、顺序、手动暂停和读档恢复 |
| **P1-10 并行战争和约串场** · 静态 | 多场战争并行，一场已发和约待答。序号更小的战争先结束，后面的序号整体前移。直接接受、AI 接受或投降检查可认错待处理战争 | `Game.removeWarData` 压缩 `lWars`。`WarRepair195.pendingTreaty` 用持久化的 `iWarID`，`WarDiplomacyRules.checkAllWarsCapitulation` 使用该结果。`Message_PeaceTreaty.onAction` 只在查看时按 `WAR_TAG` 重查。`DiplomacyManager.acceptPeaceTreaty` 在领土、附庸等副作用之后才按标签找战争 | 用稳定 `WAR_TAG` 贯穿待答、确认及履约，在任何副作用前核对战争、参与方和是否已履约。用三场战争、玩家直接接受、先查看再接受及 AI 接受分别验证，同一提案只能结算一次 |
| **P1-11 旧备战队列可绕过宣战限制** · 静态，旧档条件 | 旧存档保留玩家的协同备战队列，最后一回合恰在禁战年内，或已无有效宣称，可自动开战 | `DiplomacyManager.acceptPrepareForWar` 创建旧 `CivPlans.warPreparations`。`Turn_NewTurn.doAction` 倒计时到零直接调用 `Game.declareWar`，跳过 `War313.banned` 及正常宣称入口 | 在宣战提交处按来源校验资格，迁移旧队列为可核验的待执行动作。测试禁战年、无宣称、合法宣称、事件与国策的合法例外，检查战争记录与紧张度各只产生一次 |
| **P1-12 KR 项目脚本可以单独升温** · 静态，配置条件 | 独立项目的即时动作或到期奖励包含 `["stat","world.tension",8]`，即使本次没有正式宣战、完成国策或触发事件，也可把 30 推到 38。v399s3 附件没有默认剧本配置，无法统计有多少实际项目使用它 | `Projects398k.tick` 或 `Kr398g.purchase → launch` 经 `Kr398g.run / act / base399g → CampaignRules.apply` 进入与剧本事件共用的正向写入，`TensionBalance.scriptOperation` 收不到项目来源 | 由已有动作入口携带实际来源到同一个写入点，执行“仅事件、国策、正式宣战能增长”。保留项目其他奖励和合法负值。用独立项目、真实事件、真实国策各执行 +8，再测项目 −5，核对账本来源与实际总值 |

## P2 · 触控与显示

| 编号与证据 | 触发与影响 | 根因定位 | 根治方案与验收 |
| --- | --- | --- | --- |
| **P2-01 双指取消后单指仍被当成缩放** · 离线复现 | 地图双指按下，系统发 `ACTION_CANCEL`，当前活动继续运行且没有 `UP`。下一次单指拖动进入双指移动重载，读到上次第二指的坐标 | `AndroidTouchHandler.onTouch` 清后端指针并入队 `0x17b`。`DefaultAndroidInput.processEvents` 只调用 `Gesture379a.systemCancel`；本应清理 `MapPinch385 / MapOrder398a / Dept397y` 的 `AoCGame.touchCancelled` 被绕过。新 `MapPinch385.down` 与旧掩码做 OR | 让 CANCEL 经当前输入所有者完整撤销所有指针、控件按压及未提交预览。验收同屏双指→取消→单指，必须只平移；再次双指须能缩放。取消过程不应下令或改变既有计划 |
| **P2-02 调整视口时仍用旧坐标释放** · 静态，需系统先发 resize 且未发 CANCEL | 手指按住按钮或拖动命令，活动内可用区域改变，随后抬手。绘制使用新视口，释放仍可解释为旧位置 | `MenuSurface.begin` 固定 `gesture`，`MenuSurface.resize` 更新 `current`；`dragX / dragY` 及后端抬手仍取旧快照。`AoCGame.resize` 只清部分手势 | 视口实际变更时先取消当前捕获，再统一更新绘制和命中变换；同一手势的迟到 UP 不得确认旧控件。按住“执行”、改窗口大小、松手，核对零命令；重新点击应正常 |
| **P2-03 单边挖孔无法由当前安全区表示** · 静态，物理遮挡待验 | 切换左、右横屏或导航栏占用某一边时，顶部状态或底部触控区域可能贴进不可用边缘 | `Margin358.init / measure` 只得出一个横向裁减量，`resize` 复用；`MenuSurface.resize` 据此建立视口，没有四边独立的安全区域 | 从 Android 窗口读取四边实际 Insets，映射一次并共享给绘制、布局和触控。用左右挖孔、手势导航/三键导航和同活动尺寸改变核对四条边及按钮中心 |
| **P2-04 窄屏操作条可压缩到难以点中** · 静态，具体 dp 待测 | 部门栏和陆军选中条争用宽度时，多个相邻动作各自变窄。实际达到多少 dp 受分辨率、皮肤和缩放影响 | `FieldTouch.selectionBar` 对陆军动作按 `(selectionSpace−2×pad)/6` 限宽。`MapRail.sync` 的行高取决于文本、皮肤与逻辑像素，缺少共同的 Android 触控尺寸约束。`Command376.draw` 在扣除障碍后空间不足会隐藏标签 | 在同一底栏分配绘制和触控矩形，按 48 dp 热区与 8 dp 间距决定可放按钮数，其余入口进入同一组“计划/更多”。真机核对每个命中矩形、按钮间隙、窄屏时隐藏项的替代入口 |

## 模块覆盖及保留的既有行为

| 模块 | 追到的正常行为与需要对照的边界 |
| --- | --- |
| 回合、国策、科研 | `Game_Ages.getAge_TurnDays` 固定 3。`FocusRewards.advanceProgress / FocusClock391.reached` 保存日数余量，KR 按实际累计天数完成。`Tempo390.research / ResearchSettlement.effective` 以同一基础速度的半倍计算。核对跨月、取消重选、并行槽及存读档。P1-01 属于普通剧本事件扫描 |
| 政治、建设、工厂、生产、贸易 | 顾问建造、军工、攻防及政治点数分别有 `IndustryRules / Equipment / DivisionBalance / PoliticalPower` 消费者。`PortSupply.freeTransports` 扣除贸易占用。全套 v399s3 JSON、国策名称、图标图集与事件编号需在原配资源上再做逐项映射 |
| 紧张度 | 普通行为不产生正增。正式新增战争与正值国策字段共用每三游戏日最多 +3 的队列。对 20 省目标普通宣战的原始 +7，在没有其他贡献时按 +3、+3、+1 计入。真实剧本事件的显式 `world.tension` 经 `EventData$Outcome.outcomeAction → TensionBalance.applyScript` 直接写入，最终限 0–100；脚本指定 +40 可以在一回合从 0 到 40。界面所见突升有此合法来源，缺少该局账本无法对应截图。P1-12 另列独立项目的来源问题 |
| 师、陆战、补给、海战 | `DivisionUi$Panel.saveTemplate` 校验 25 营位、5 个支援位，现役改编经 `DivisionModel.convertUnit201`。`Rules397k.march` 不会对持续交战每天再收一次行军费用。`FuelLogistics.drawFuel` 抵扣本回合已供部分，`SeaMap.advance` 先验航路及离港油。双段行军的军需按两段、燃油按一次活动系数，这一差异要与设计目标核对才可定性 |
| 港口、封锁与 AI | `SupplyRules.ensure / invalidateMaritime → SupplyNetwork.rebuild → PortSupply.link` 同步海运修订。`NavalSupply.blockedByControl / status` 使用制海 <35% 或敌方破交 ≥65%，`PortSupply$SeaSearch` 排除封锁；两端泊位及剩余运力也参与计算。`ArmyAutomation.prepareOrders` 主路径先刷新供给。需用双航路、换港、登陆与交易争船、两阈值各自上下界核验地图和 AI 一致性 |
| 集团军与集团军群 | `ArmyLimit389.efficiency / scale` 在标准 24 师以内保留全部将领加成，25–29 师依次保留约 79.2%、58.3%、37.5%、16.7%、0%。`CommandStrength376a.resolve` 和 `Command375.turnlogBody_marchCost` 使用该比例。`Marshal389Ui.append / begin` 提供元帅线，`ArmyDesk` 的 `fallback` 计划可集结与布防 |
| 通知、渲染和性能 | 已有“未编师”消息及一键全选，在下令阶段按实际师重算。`Menu_InGame.draw` 会按当前文明给国旗旁色带着色，`Decide358.fuel` 随库存给燃油条着色。不能由此推断整条顶栏闪色。绘制时选中条、集团军卡、元帅条、海军控件有多个所有者；历史截图不能直接证明本版某机型的重叠坐标。点击透传、字体裁切、长列表卡顿及不同机型帧耗仍需实测 |
| DEX、平台与热座 | 23 个 libGDX Android 具体类/抽象签名组合缺实现，另有 9 个依赖外部父类。例：创建 `GLProfiler` 时会调 `Graphics.getGL32`，现有 `AndroidGraphics` 无实现；在当前游戏 DEX 未找到构造入口。Fragment 后端的 AndroidX 类取决于最终 APK。热座 `WarDiplomacyRules.triggerForcedPeaceConference` 对任一获胜方人类开会，`onPeaceAction` 按当前玩家取分；应实测非参战玩家当值时的窗口归属，尚无永久卡死证据 |

## 确认后的施工顺序

1. **先单修 P0-01**。写入、读取、兼容已有污染索引一起验收；交付独立补丁、触及的完整方法、文件清单、手机复现与复测步骤。
2. **拆开修 P0-02、P0-03**。剧本编辑器与战役存档走不同的提交链，各自独立构建、分别验证故障前后文件，再合并。
3. **按模块处理 P1**。先修日期与读档，再修政治经济和紧张度、陆海军与计划、外交和会。每个批次分别核对 DEX 成员签名、继承和跨类调用，并比较改动前后方法 ID 数。
4. **再落地 P2 与横屏布局**。先闭合 CANCEL 和视口生命周期，再共用安全区、绘制矩形和命中矩形，最后迁移按钮、折叠入口、调整材质。每一步保留可独立安装、回归和比对的版本。

故障注入只使用新建的测试槽或副本。每批手机验收记录原分辨率、密度、可用安全区、系统导航方式、存档与操作顺序。完整 APK 和配套资源到位后，再补上 ART 冷启、原剧本数据及实机交互记录。
