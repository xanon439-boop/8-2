# v399s29 · 优先补线与战斗态势

[完整手机补丁](release/v399s29/AoC2_v399s29_PATCH.zip) · [单独下载 classes.dex](release/v399s29/classes.dex) · [1936 剧本单包](release/v399s29/kaissreich.zip) · [校验值](release/v399s29/SHA256SUMS.txt) · [验证记录](release/v399s29/验证记录.txt)

## 手机安装

适用于 The Moe Reich 1.0.1。先备份 APK 和存档，在副本上操作。

- **已装 v399s28 完整版**，只替换 APK 根目录的 `classes.dex`。两份科研表和剧本与上版相同，已有存档可以继续使用。
- **从更早版本升级**，请下载完整包。按包内路径替换 `classes.dex` 和 `assets/frontline/research.json`。先移走副本里旧的 `assets/map/Earth/scenarios/kaissreich/`，再放入补丁的整个同名目录。合并文件夹会残留旧国策。若有优先读取的自制同名剧本，备份后移开旧副本。要使用清空事件和国策的初始状态，请新开 1936 年剧本。
- 保留 `classes2.dex` 和其余资源。编辑后由你重新签名，覆盖安装须沿用原签名。补丁不含签名密钥和完整 APK。

## 玩的时候看哪里

点地图上的战斗气泡。进攻方看攻击与突破，防守方看攻击与防御。下方两条短条分别表示组织度与现役兵力占比。**按住任一侧约 0.45 秒**，可查该侧的软攻、硬攻、敌方硬度、经验、燃油、地形、过河、计划或堑壕、战宽和装甲修正。松手关闭，拖动取消。玩家与看海使用同一个原生窗口，原有指令和退出入口保留。

| 看到的内容 | 含义 |
| --- | --- |
| 50 | 双方态势相当。高于 50 有利于当前一方。看海默认从进攻方看 |
| 攻方 43，守方 57 | 同一仗的两个视角，合计 100。分数不表示占领进度或获胜概率 |
| 守退 | 守方已没有能接替的部队，存在明确的本省撤退命令，攻方仍可作战。等待原有撤退和进占结算 |

战斗窗口的攻防点数只统计当前前线。攻击按实际装备及敌方硬度折算，长按所见的主要修正按战力加权，各项不能简单相加。尚未建立外交数据时，AI 计划栏可显示“待确认”。战中态势另计仍能参战的预备队。已结束战报保留当时的原始百分比。

### 为什么原来会卡在 99

旧显示只取最后一天的参战前排。前排被打空时，后方还有整队人能接替，旧算法也可能算成 100，再被截到 99。还有一种情况是守军已经溃退，尚未完成撤离。现在分别按剩余战力重算，或者显示“守退”。

新分数使用两侧仍有兵员和组织度的参战师与预备队，排除重复、耗尽和待撤部队。战宽限制同时输出的火力，后备力量按递减权重影响形势。评分综合有效组织度、实装攻防、硬度、穿甲、渡河和堑壕。首个三日回合后，守方组织度和兵力保持得越好，长时间未突破对进攻优势的折减越大。守军组织度降至 35% 以下时这项折减归零。

旧档没有逐日战损序列，停滞由交战天数和守方现状估算。可正常计算的交战分数范围是 2 到 98。旧资料不完整且无法重建时，退回原始记录。评分在结算、撤单和读档时刷新，地图绘制时直接取值。显示数据与战斗结算、AI 决策、存档字段相互独立。

## 补线和休整

战时普通 AI 会先寻找裸露的前线省份，再分配后方驻军。先调后方可用部队，必要时调前线富余师。首都、港口、堡垒仍有守备需求，不能为了这些后方目标抽走前线最后的守军。已有战斗、强制撤退、玩家指令和盟友支援保持各自的处理方式。

三天一回合。满补给普通步兵在允许恢复时每回合由 4.5 点提高到 5 点。保留 6 点上限、补给影响、作战冷却和同回合防重复。仍需高于有效满组织度的 20% 才能开始下一段主动行军。基础每段消耗 4 点，符合原生条件的两段机动照常计费。

## 复验

[补线站位对照](release/v399s29/补线站位对照.csv) · [补线回合](release/v399s29/补线回合.csv) · [战中气泡](release/v399s29/战中气泡.csv) · [地图推进](release/v399s29/地图推进.csv) · [战局对照](release/v399s29/战局对照.csv) · [玩家画线](release/v399s29/玩家画线.csv)

以仓库根目录为工作目录。用 JDK 17，设置 `JDK`、`TOOLS` 和位于仓库外的空目录 `WORK`。测试首次下载校验过的依赖时可加 `--download`，离线时将已有依赖放在 `$WORK/lib`。

~~~bash
export PATH="$JDK/bin:$PATH"
python -B scripts/build_v399s28.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s28" --output "$WORK/old.dex"
python -B scripts/build_v399s29.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s29" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s28/classes.dex
cmp "$WORK/classes.dex" release/v399s29/classes.dex
python -B tests/run_v399s29_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s28" --smali "$WORK/s29" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
python -B tests/test_v399s29_grid.py --baseline-jar "$WORK/results/whole28.jar" --jar "$WORK/results/whole29.jar" --gdx "$WORK/lib/gdx.jar" --output "$WORK/grid.csv"
python -B scripts/package_v399s29.py --output "$WORK"
python -B scripts/package_v399s29.py --output "$WORK" --verify
python -B scripts/package_v399s29.py --verify
(cd release/v399s29 && sha256sum -c SHA256SUMS.txt)
~~~

构建从 v399s9 基座逐层应用。`src/v399s29-gameplay/` 中三个沿用旧类名的源文件由构建脚本替换旧版输入，避免重复定义。打包使用 `release/v399s28/kaissreich.zip` 作为开局资源来源。原始剧本和清理方式详见[上版交接](HANDOFF_CODEX_v399s28.md)。
