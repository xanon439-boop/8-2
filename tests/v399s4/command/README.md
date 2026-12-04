# 和会与岸轰回归

`run.sh` 接受 1.12.1 基线 JAR、对应基线 DEX、待验 DEX、原版 `Earth.zip` 和 Android 9 ART 运行时目录。脚本用未修改的 DEX 生成旧和约存档，再用待验 DEX 读档。

```bash
tests/v399s4/command/run.sh "$baseline_jar" "$baseline_dex" "$candidate_dex" "$earth_zip" "$art_runtime"
```

岸轰夹具加载 Earth 的 1 号陆省与 3809 号海省，核对断油、重新补油、连续供油和同轮存读档后的海军阶段扣油。和会夹具核对 0%、15%、30% 及三次跳过限制。提案夹具走普通收件和强制和会入口，覆盖非领袖单独议和、切换和会、存读档，并分别检查原生金钱赔款账项、扩展装备赔偿库存、非军事区和重复确认。运行时以无图形夹具代替启动贴图和历史消息的字体测量。
