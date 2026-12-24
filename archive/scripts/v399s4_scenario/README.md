# 重新生成 KR 原生事件分片

`events/kaissreich_equivalent_events.json` 是 AoC2 等效事件的编辑源。游戏和原生事件编辑器读取同目录的 `kaissreich_E`。仓库保留 `kaissreich_KR399f.json`、`kaissreich_KR399g.json` 和对应档案，供作者找到完整事件根后核对。等效表的内容来自现有开局书签和国策，省号来自作者提供的 Earth 6596 地图。它包含 14 条事件，包括两条美国内战战线和两种德国谈判结果。

```bash
python3 scripts/build_kr_equivalent_events.py assets/map/Earth/scenarios/kaissreich \
    --game-jar /path/to/game.jar
```

`game.jar` 是用 dex2jar 转换的相同版本游戏 DEX。编译会解析剧本的原生国家槽位，必要时在末尾加入两支休眠政权，生成或更新同标识的事件，并从生成的列表同步 `iEventSize`。一条原生事件的第一个决策存为 `事件标识_0`，依次递增。调整谈判选项顺序时，须一并调整国策文件的 `decision` 结果条件。

美国在总统就职并确认后，于 1937 年 3 月启动事件。联邦须收复两组起事省份、结束战争并公布胜利，才可执行重建国策。德国恢复跨党团委员会开工时触发筹备，完成时触发谈判。开局选项和国策路径的 AI 偏好分别由事件选项的 `ai` 和国策的 `aiWeight` 配置。

用 `tests/v399s4/scenario/run-art.sh game.dex game.jar enter-art.sh` 回归原生事件。测试读取真实剧本分片，以无图形夹具执行原生开战及兵力结算，并模拟战后归属，核对和谈与胜利的门槛、存档结果及剧本切换。
