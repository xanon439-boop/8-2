# v399s23 · 1936 年开局、AI 进攻与编制升级

[手机单文件包](release/v399s23/AoC2_v399s23_DEX.zip) · [主 DEX](release/v399s23/classes.dex) · [手机原包核对](release/v399s23/手机核对.md) · [模拟对照](release/v399s23/模拟对照.md) · [验证记录](release/v399s23/验证记录.txt) · [离线核对工具](tools/check_apk_v399s23.html)

## 给 The Moe Reich 1.0.1 的安装文件

这份手机安装使用自己的主题、图像、剧本与事件。原主 DEX 已确认与仓库 v399s22 相同。**只需替换 APK 根目录的 `classes.dex`。** 手机上下载单文件 ZIP 后，解压一次就能得到该文件。直接下载主 DEX 也可以，选一种即可。

1. 先备份完整原包和存档。在 APK 副本内直接替换根目录的同名文件。
2. 保留 `classes2.dex`、`assets/` 及其他内容。不要把 APK 展开到大小写不敏感的目录。原包存在大小写不同、内容也不同的资源。
3. 由用户按原安装的签名方式重新签名，再安装验证。签名不匹配时先保留原应用与数据，避免因卸载丢档。需要回退时恢复备份。

[通用覆盖包](release/v399s23/AoC2_v399s23.zip) 供需要仓库 UI 资源的兼容基座使用，包含主 DEX 和 22 个资源文件。另有[分卷一](release/v399s23/分卷/AoC2_v399s23.zip.001)和[分卷二](release/v399s23/分卷/AoC2_v399s23.zip.002)，可按顺序二进制拼接。使用此通用包会覆盖同路径图像和配置。所有补丁都需要已有游戏、地图和字体。

## 新游戏与旧存档

普通新开局只保留 `Earth/kaissreich`，1936 年 1 月 1 日《世界大战的遗产》。点击整张横幅或底部「选择国家」进入选国，选择阵营仍可预选国家。选国页原来的默认「切换剧本」改为「返回剧本」，自定义名称保留。选国界面的旧列表、换图和前后切换快捷入口不再另开剧本。

按当前地图、标签和日期查找实际索引，允许本地覆盖改变顺序。缺少对应资源时提示并中止。保留原生加载与地图兼容校验，包括有效国家槽位。未删除 1440 年或其他存档可能依赖的文件。教程、编辑器、读档独立保留。

![剧本页桌面测试样例](release/v399s23/preview.png)

预览用转译后的游戏绘制代码、仓库贴图、桌面字体和四个测试国家。空国旗框来自测试宿主。实机使用原有国家与旗帜，阵营的实际行数随剧本数据变化。手机首段中读取的启动资源亦已用于离屏重放。

## 进攻与整补

- AI 普通陆战按每个出击师当前实员逐类计算必需主战装备。首攻和复攻均要求每类达到 80%。已经交战的部队按 70% 续战，避免刚开始损耗就频繁撤停。没有独立的仓库最低库存要求。
- 多方向协同时优先有利目标。条件不够时也会尝试单路或相对较好的弱势方向。保留路径、在途命令、燃料、战宽、补给和重点留守要求。每次调用最多挑一个额外突破目标，之后保留常规发令流程。装备过线不保证每支部队一定发令或进攻必胜。
- 同一出发地选定但还没有提交的批次也计入补给预占。共用节点避免重复计入，满载目标可让位给其他目标。玩家命令、现有阵营和条约规则、损耗与战宽倍率沿用原版。
- [看海图表](release/v399s23/overview.png)仍在国旗菜单左栏，只显示选中国家。80% 表示战备达标线，28% 用于全军储备覆盖估算。指令、统计、存档与退出保留。

## 编制、招募与性能

同类候选满足军工和资源条件、设计评分提升超过 5% 且火炮与装甲营数量不减少时才考虑升级。已有 AI 标记的旧师也可纳入。优先评估更有价值的模板，同时给可负担的新招募设计加权。战时每次最多换 1 师，和平按每 25 师一个名额、下限 1 上限 4。接敌、行军、执行命令、撤退、骑兵、志愿军和专用兵种等保留原配置。跨回合计算尚欠的人员和物资，真实扣退仍由原生换编事务执行。

补给容量刷新改为按需重读，保留同回合预占和重入保护。驻防寻路不再重复检查已拒绝省份，装甲产量估算直接读取模板，异常编制缺少有效支援数组时跳过估算。物资分配复用一次调用内部的数组，交易复用已找到的路线，科研在分支预算为空时跳过无效遍历。实测数据和不利战例见模拟对照。

地堡图标按原名 `b_bunker.png`、手机现有 `bBunker.png`、兜底图 `b_fort.png` 的顺序读取。无需补图。

## 开发复验

以 `codex/v399s15-hoi4-complete` 上的 `f9ed818fb44ad702af0e095dbdbc418b7f16ace3` 为起点。s23 复用 s22 构建顺序，替换六份同名源码，新增 AiRefit399s23。旧版本没有指定替换表时仍走原序列。旧版推进节奏补丁在重放时额外认可已经完整安装的 s23 进攻方法指纹。未放开残缺或未知版本的识别。

在仓库根目录用 Bash、Python 3、JDK 17 和项目工具链运行。先按实际环境设好 JAVA_HOME 和 TOOLS。离屏测试使用 Noto Sans CJK SC。构建目录和模拟依赖放在仓库外。

```bash
set -euo pipefail
export PATH="$JAVA_HOME/bin:$PATH"
WORK=$(mktemp -d)
for v in 19 22 23
do
  python -B "scripts/build_v399s${v}.py" --jdk "$JAVA_HOME" --tools "$TOOLS" \
    --output "$WORK/s$v.dex" --keep-smali "$WORK/s$v"
  cmp "$WORK/s$v.dex" "release/v399s$v/classes.dex"
done
python -B scripts/gpt378a/gen_stubs.py "$WORK/s19" "$WORK/api.jar" --declared-exceptions
python -B tests/run_v399s23_sim.py --deps "$WORK/lib" --download --output "$WORK/sim" --dex "$WORK/s23.dex"
s=(--baseline "$WORK/s22" --smali "$WORK/s23")
j=(--jar "$WORK/sim/whole23.jar" --gdx "$WORK/lib/gdx.jar")
v=(--baseline-jar "$WORK/sim/whole22.jar")
python -B tests/test_v399s23_build.py "${s[@]}" --dex "$WORK/s23.dex"
python -B tests/test_v399s23_apk.py
python -B tests/test_v399s23_icons.py "${s[@]}" "${j[@]}"
python -B tests/test_v399s23_supply.py "${j[@]}" "${v[@]}"
python -B tests/test_v399s23_research.py "${s[@]}" "${j[@]}" "${v[@]}"
for area in economy refit
do
  python -B "tests/test_v399s23_${area}.py" "${s[@]}" "${j[@]}" "${v[@]}" --api "$WORK/api.jar"
done
for area in scenario readiness
do
  python -B "tests/test_v399s23_${area}.py" "${s[@]}" "${j[@]}" --api "$WORK/api.jar" --output "$WORK/$area"
done
for v in 22 23
do
  label=baseline
  if [ "$v" = 23 ]; then label=candidate; fi
  cp="$WORK/sim/whole$v.jar:$WORK/lib/gdx.jar"
  mkdir -p "$WORK/path$v"
  javac --release 8 -encoding UTF-8 -cp "$cp" -d "$WORK/path$v" tests/v399s23/PathProbe.java
  java -ea -Xverify:all -cp "$WORK/path$v:$cp" age.of.civilizations2.jakowski.lukasz.PathProbe "$label"
done
python -B tests/test_v399s21_menu.py --smali "$WORK/s23" "${j[@]}"
python -B tests/test_v399s20_pace.py --smali "$WORK/s22"
python -B tests/test_v399s20_advance.py --smali "$WORK/s23"
python -B tests/test_v399s20_balance.py --smali "$WORK/s23"
javac --release 8 -encoding UTF-8 -cp "$TOOLS/jars/*" -d "$WORK" tests/v399s19/DexRegisterAudit.java
java -Xmx2G -cp "$TOOLS/jars/*:$WORK" DexRegisterAudit "$WORK/s23.dex"
python -B scripts/audit_v399s19.py "$WORK/s23.dex" --output "$WORK/dex-audit.json"
cmp "$WORK/dex-audit.json" release/v399s23/dex-audit.json
python -B scripts/package_v399s23.py --verify
```

旧节奏测试会主动拆除钩子，故在 s22 对照树执行。s23 由新构建测试验证补丁完整性、拒绝局部安装，并通过实际进攻和占领模拟复验。手机单文件 ZIP 只压缩主 DEX，单独校验见 [手机文件哈希](release/v399s23/手机文件.sha256)。
