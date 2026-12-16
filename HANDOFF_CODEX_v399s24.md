# v399s24 · 大兵团与定期结算

[手机补丁](release/v399s24/AoC2_v399s24_DEX.zip) · [单独的 classes.dex](release/v399s24/classes.dex) · [验证记录](release/v399s24/验证记录.txt) · [SHA-256](release/v399s24/SHA256SUMS.txt)

## 在 The Moe Reich 1.0.1 上使用

1. 备份原 APK 和存档。上面两个下载任选其一。ZIP 解压后只有一份 `classes.dex`，其中已包含 v399s23 的主程序改动。
2. 在 APK 副本中直接替换根目录的 `classes.dex`。保留原 `classes2.dex`、`assets/` 和其他文件。原包里有仅大小写不同的资源，避免把整个 APK 解压到大小写不敏感的文件系统。
3. 用原安装对应的签名方式重新签名安装。若出现签名冲突，先保留原应用及数据。需要回退时使用原备份。

原 APK 只收到部分分卷。可核对的条目、签名限制和历史版本见 [v399s23 手机核对记录](release/v399s23/手机核对.md)。此版本没有重签或发布原 APK。

## 哪些回合值得观察

普通回合也会计算部队补员和 AI 命令。兵团越大、在途命令越多，这部分工作越重。大规模进攻建议用同一份开战前存档，在相同视角和速度下比较两版。可以在一次明显慢的回合结束后立刻输入 `turnlog`，记录同一存档的普通回合与慢回合各一份。日志路径为 `AoC2_Frontline/turnlog.txt`，下一次导出前请另存前一次。

| 手机触发条件 | 涉及工作 | v399s24 的处理 |
| --- | --- | --- |
| 每 4 回合 | 双向外交关系更新 | 每次只复用一个方向的读取，另一方向在写入后重新读。战争查询和原来的非对称调整量保留 |
| 每 10 回合 | 占领状态校正 | 海洋、荒地、占领判断共用当次取得的省份，仍检查全图 |
| 每 12 回合 | 城市和省值排序 | 在同一次静态城市更新内复用省值。动态城市仍走原有计算 |
| 自动保存默认每 50 回合 | 存档分片和写盘 | 先分块写入内存，最后合并。保留同步写盘、校验、恢复和原有保存设置 |

若从回合 1 开始、计数为零、每次自动保存都成功且没有手动存档，前 300 回合中有 38 个回合叠加了上表至少两项。第 60 回合有前三项，第 300 回合有全部四项。手动存档成功会重置保存计数。其他游戏任务也会影响耗时，这份推演无法判定某一次手机卡顿的主因。

## 大兵团优化边界

- 人力。仅在一次同国补员、招募或换编中复用核心人口总数。实际余额、动员进度、扣除、装备和失败回滚仍逐次执行。三条同步路径中未发现省份人口、核心或归属变化。未来若在其中加入这类写入，需要先使本次汇总失效。
- 进攻。选路只复用发令前的原始燃料预算。同一个目标的各路候选共享队列快照，分别追加自己的参战单位。保留守军、补给、随身燃料、战宽和命令顺序。新命令或回滚后重新取值。首攻与复攻的主装门槛仍为 80%，持续作战仍在低于 70% 时因缺装中止。
- 兵力分布。只把正兵力写入新建的计划快照。读取缺项为零，空省仍计算留守。以后若复用计划对象，需要先清空上一份快照。

单一剧本、看海菜单、玩家指令和存档字段均沿用 [v399s23](HANDOFF_CODEX_v399s23.md)。没有降低 AI 决策频率或延长自动存档间隔。

## 复验

使用 JDK 17，游戏源码按 Java 8 编译。下列命令的 `WORK` 是仓库外的新建工作目录，`JDK`、`TOOLS` 指向现有构建链。将该 JDK 的 `bin` 置于 PATH 首位。模拟依赖沿用 `tests/run_v399s20_sim.py` 的校验清单，首次下载可在模拟命令末尾追加 `--download`。

```bash
python -B scripts/build_v399s23.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s23" --output "$WORK/old.dex"
python -B scripts/build_v399s24.py --jdk "$JDK" --tools "$TOOLS" --keep-smali "$WORK/s24" --output "$WORK/classes.dex"
cmp "$WORK/old.dex" release/v399s23/classes.dex
cmp "$WORK/classes.dex" release/v399s24/classes.dex
python -B tests/run_v399s24_sim.py --deps "$WORK/lib" --output "$WORK/results" --baseline "$WORK/s23" --smali "$WORK/s24" --baseline-dex "$WORK/old.dex" --dex "$WORK/classes.dex"
python -B scripts/package_v399s24.py --output "$WORK"
python -B scripts/package_v399s24.py --output "$WORK" --verify
python -B scripts/package_v399s24.py --verify
```

模拟脚本对两份 DEX 独立转译，在受控宿主中执行游戏方法，并对比进攻、玩家命令、开局和战役四组输出。计时不作通过门槛。手机功耗、Android 运行时和实际存档所在介质的写入速度不在这组测试内。

结果文件名末尾的 23 或 24 表示实际使用的 DEX。为了逐字节比较，CSV 中的 `version` 表示沿用的测试断言版本，开局为 23，战役为 20。两份旧探针需要的对照文件只在临时目录生成。
