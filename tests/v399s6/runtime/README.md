# v399s6 游戏读档、身份与国策回归

`run-art.sh` 用 Android 9 ART 执行发行 DEX。需要 Java 签名 JAR（可用 v399s5 游戏 JAR 编译探针）、Android SDK、D8、`enter-art.sh` 和同版游戏资源目录。资源目录为 APK 的 `assets/`，需含游戏纹理、Earth 几何与 KR。几何可用 `Earth_6596.idx/.dat` 或已有的 `studio-test-geometry.bin`。

```bash
tests/v399s6/runtime/run-art.sh split "$dex" "$game_abi_jar" "$art_dir" "$android_jar" "$game_assets"
tests/v399s6/runtime/run-art.sh campaign "$dex" "$game_abi_jar" "$art_dir" "$android_jar" "$game_assets" "$studio_delta"
tests/v399s6/runtime/run-art.sh mirror "$dex" "$game_abi_jar" "$art_dir" "$android_jar" "$game_assets" "$game_full_export"
tests/v399s6/runtime/run-art.sh review "$dex" "$game_abi_jar" "$art_dir" "$android_jar" "$game_assets" "$game_full_export"
```

- **split** 使用游戏序列化类创建分卷和整体旧档。验证 `_2X` 缺失和 `_11` 类型错误时保留当前战役和继续入口，以及完整档的读取。启动框架提供文件服务和无显卡的纹理边界。
- **campaign** 用制作台标准改件将发布 KR 复制为本地，保存规则版本，改动同名文件和两个共享目录，再恢复旧战役。亦覆盖旧档首次固定规则、其他场景的来源隔离及损坏配置下保留已运行战役。
- **mirror** 使用游戏完整导出的场景副本（含 `focuses.json`）。通过游戏导入器修改后再次完整导出，验证规范文件和兼容副本字节一致。兼容路径原本为独立作者内容时，事务保留内容且导出指出冲突。
- **review** 对同一游戏备份执行真实「局势审阅」前置修正的确认回调。检查两次连续修改、重新选档与完整导出，另验证独立作者文件仍被保留。设置 `AOC2_REVIEW_EXPECT=baseline` 可用旧 DEX 重放原始分叉。

创建 `studio_delta` 时，从正式 v399s5 的 KR 场景打开制作台，德国国策 `GER_interfaction_committee` 改名「跨党团委员会·联合审议」并导出游戏修改包。通过游戏导入修改包，再从游戏导出完整包作为 `game_full_export`。所有写入均在独立测试目录。
