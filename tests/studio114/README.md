# 制作台 1.14 剧本建档与作者交接回归

构建空白项目一次导入所需的游戏 DEX。

```bash
python scripts/build_studio114_exchange.py --output /tmp/studio114/classes.dex
```

该构建读取 v399s4 已发布 DEX，输出 SHA-256 和新的 `classes.dex`。制作台的空容器可通过 `tools/studio-parity/blank_project.py` 从同版游戏 ABI JAR 重新生成。

在 Chromium 验证关闭建档窗口保全原稿、独立复制、同图空白建档、归属、省份资源、事件、两种导出和浏览器刷新。交接测试使用另一个 Chromium 上下文重开完整 ZIP，验证原始国家槽和 SHA，修改国策与资源并分别导出首次创建和更新已有版本的改件。手工改过的完整 ZIP 仍可打开，制作台撤下其未经验证的首次创建记录。

```bash
python tools/studio-parity/build.py --output /tmp/studio114/studio.html
python tests/studio114/browser_author_flow.py /tmp/studio114/studio.html \
    /path/to/exported-1440.zip /tmp/studio114/browser \
    --legacy --atlas /path/to/Earth.zip --handoff
```

对已有布局签名的 KR 模板改用其完整场景 ZIP，移除 `--legacy`。游戏从 1440 创建时使用真实所选旧模板的主档和归属 SHA-256，并在当前游戏地图上重新核对布局。来自旧版模板的主档由游戏按实际布局重新序列化。更新该主档（如省份资源）需以实际游戏导出的对应版本为更新底稿。同一版的其他未重写分片可按原有 v1 SHA-256 导出更新。

`run-art.sh` 使用真实游戏导入、原生开局和分片读取路径。夹具目录的 `internal/` 下放实际地图和原剧本目录，保留 `map/Earth/data/Earth_6596.idx`、`Earth_6596.dat`、`map/Earth/scenarios/Age_of_Civilizations`、`map/Earth/scenarios/1440/` 和用于测试的游戏注册资料。目录根放 `River-1440-Game.zip`，并可放同一包第二位作者导出的 `River-1440-Update.zip` 和 `River-1440-Create.zip`。

```bash
tests/studio114/run-art.sh /tmp/studio114/classes.dex /path/to/game-abi.jar \
    /path/to/android.jar /path/to/art-runtime /path/to/fixture-world
```

用 `STUDIO114_HANDOFF=1` 验证 Chromium 测试导出的 `new-edited.zip`、`existing-after-handoff.zip` 和 `new-edited-after-handoff.zip`。用 `STUDIO114_UPGRADED=true` 或 `false` 和 `STUDIO114_SOURCE=1440` 或 `kaissreich` 运行新旧协议矩阵。该矩阵使用对应的 `<source>-new-edited.zip`、`<source>-copy.zip`、`<source>-tampered.zip`，以及 1440 的 `1440-bad-template.zip`，KR 回归另使用旧版描述符式 `blank-zip.zip` 和旧版 v1 `edited.zip`。
