# v399s21 · 看海菜单与各国概况

[手机覆盖补丁](release/v399s21/AoC2_v399s21.zip) · [仅主 DEX](release/v399s21/classes.dex) · [验证记录](release/v399s21/验证记录.txt) · [DEX 审计](release/v399s21/dex-audit.json) · [SHA-256](release/v399s21/SHA256SUMS.txt)

## 在看海模式下使用

在可操作地图时点左上国旗，即可打开原菜单。再次点国旗可以收起。回合正在结算时，请等地图恢复操作。

| 想做什么 | 在哪里操作 |
| --- | --- |
| 输入指令 | 点菜单顶部写有「点按输入控制台指令」的输入框。键入指令并提交。原有指令权限保持不变。 |
| 退出本局 | 点菜单右侧「选项」，选「退出到主菜单」并确认。需要保存进度时先存档。 |
| 存档、统计 | 使用输入框右边原有的存档和统计图标。也可在「选项」中存档。 |
| 浏览各国 | 在左侧「各国概况」中上下滑动。所有国家连成一张表，没有分页。 |
| 快速定位某国 | 收起菜单，点该国省份，再打开左上国旗。当前观察国会置顶并标成绿色。 |
| 查看最新数字 | 重新打开国旗菜单。浏览期间使用打开时的数据，滑动不会切国或发命令。 |

![左列离屏预览，使用测试国家与替代字库](release/v399s21/preview.png)

图中只展示左列。数据来自模拟国家，使用转译后的菜单和绘制代码、桌面字体及离屏画布，手机上的字号和行数可能不同。

每国占三行。国名旁显示省份数，空间足够时附工厂数。下面列出人口、人力、陆军师数和兵力。当前观察国之后，先列有领土国家，再列无领土国家。两组各自按游戏内编号排列。人力取最近一次已初始化的记录。工厂数按控制地的现有厂房汇总，包含闲置或受损工厂，实际产能还会受其他因素影响。没有可靠记录时显示短横线。长国名会按栏宽省略，窄屏会缩短数字。

看海时继续隐藏事件交互和完成提醒。省份旗帜、国策、情报、存档、选项和统计均使用原入口。普通玩家保留原决议栏。此次沿用 [v399s20 的陆战、装备磨损和 AI 整补规则](HANDOFF_CODEX_v399s20.md#装备与库存)。

## 手机安装与回退

1. 先备份原 APK、存档和个人配置。需要已有兼容 v399s9 或后续版本地图、字体与资源的游戏 APK。
2. 已有完整 v399s18、v399s19 或 v399s20 资源时，只下载主 DEX，替换 APK 副本根目录的 `classes.dex` 即可。保留其他 DEX。
3. 其他兼容版本下载覆盖补丁 ZIP，将其中的 `classes.dex` 和 `assets/UI/` 按原路径合入 APK 副本。下载受限时可改用[第一卷](release/v399s21/分卷/AoC2_v399s21.zip.001)及[第二卷](release/v399s21/分卷/AoC2_v399s21.zip.002)，放在同一目录从 `.001` 打开，或按顺序二进制拼接后解压。
4. 用与原安装匹配的签名保存并安装。签名不匹配时先保留原安装和数据，避免卸载丢档。完全退出游戏后重启，先用存档副本验证。
5. 需要回退时恢复备份的原 APK、配置和存档。

## 开发交接

- 分支 `codex/v399s15-hoi4-complete`，起点 `9cd9d13755fc`。固定 v399s9 基座和 v399s19 叠加步骤，继续编译 v399s20 的 balance、ai、pace、advance、wear、stock 六个模块。排除上一版全屏详情及三个明细提供类。历史代码和成品仍单独保留，便于复现。
- `Menu_InGame.clickFlagAction` 恢复系统菜单开关，看海时跳过对被观察国的支出更新。`Decide358.build` 只在看海且没有可操作国家时填充左列。若世界尚未就绪则沿用旧占位。新增简表只读，原生统计栏仍有原版的平均发展度缓存刷新。
- `NoMoney291.ui` 和 `Panel307.sync` 识别已装入概况行的左栏，避免误删带有财务词的国名、重排行间距和附加隐藏卡片。`MenuManager.actionUp` 保留原惯性处理，仅对实际命中可见简表的松手事件阻止向地图转发。短表的最后一行覆盖底部空白，绘制高度保持原值。
- `Menu_InGame_Messages` 复用 v399s20 的消息隐藏和过期和平请求清理。构建与打包检查均拒绝旧看海面板引用。

## 从基座构建与复验

仓库根目录下运行。下面使用 Python 3.12、JDK 17、D8 8.5.35 和 smali/baksmali 3.0.4。请按本地位置设置 JDK 及工具目录。模拟依赖带固定 SHA-256，已有缓存时可使用相应的依赖目录并省去 `--download`。

```sh
set -eu
export JAVA_HOME=/workspace/aoc2_tools/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"
TOOLS=/workspace/aoc2-toolchain
WORK=$(mktemp -d)
for v in 19 20
do
  python -B "scripts/build_v399s${v}.py" --jdk "$JAVA_HOME" --tools "$TOOLS" \
    --output "$WORK/s$v.dex" --keep-smali "$WORK/s$v"
  cmp "$WORK/s$v.dex" "release/v399s$v/classes.dex"
done
python -B scripts/gpt378a/gen_stubs.py "$WORK/s19" "$WORK/api.jar" --declared-exceptions
python -B scripts/build_v399s21.py --jdk "$JAVA_HOME" --tools "$TOOLS" --keep-smali "$WORK/s21"
DEX=release/v399s21/classes.dex
python -B tests/run_v399s20_sim.py --deps "$WORK/lib" --download --output "$WORK/sim" --dex "$DEX"
JAR="$WORK/sim/whole20.jar"
GDX="$WORK/lib/gdx.jar"
python -B tests/test_v399s21_build.py --smali "$WORK/s21" --dex "$DEX"
python -B tests/test_v399s21_scope.py --baseline "$WORK/s19" --s20 "$WORK/s20" --smali "$WORK/s21"
python -B tests/test_v399s21_spectator.py --baseline "$WORK/s19" --smali "$WORK/s21"
python -B tests/test_v399s21_menu.py --smali "$WORK/s21" --jar "$JAR" --gdx "$GDX"
python -B tests/test_v399s21_scroll.py --jar "$JAR" --gdx "$GDX"
for area in advance balance pace
do
  python -B "tests/test_v399s20_${area}.py" --smali "$WORK/s21"
done
for area in ai stock
do
  python -B "tests/test_v399s20_${area}.py" --smali "$WORK/s21" --jar "$JAR" --gdx "$GDX"
done
python -B tests/test_v399s20_wear.py --smali "$WORK/s21" --api "$WORK/api.jar" \
  --whole-jar "$WORK/sim/whole19.jar" --lib "$WORK/lib"
javac --release 8 -encoding UTF-8 -cp "$TOOLS/jars/*" -d "$WORK" tests/v399s19/DexRegisterAudit.java
java -Xmx2G -cp "$TOOLS/jars/*:$WORK" DexRegisterAudit "$DEX"
python -B scripts/audit_v399s19.py "$DEX" --output "$WORK/audit.json"
cmp "$WORK/audit.json" release/v399s21/dex-audit.json
python -B scripts/package_v399s21.py
python -B scripts/package_v399s21.py --verify
```

模拟脚本保留旧的输出文件名。传入 `--dex release/v399s21/classes.dex` 后，`whole20.jar` 及文件名以 20 结尾的四个结果对应 v399s21。可在另一输出目录中用原 v399s20 DEX 重跑，分别对比两组 CSV 和 TXT。实机仍需核对手机键盘唤起、原签名安装、存档写入与重载、触控及长局显示。
