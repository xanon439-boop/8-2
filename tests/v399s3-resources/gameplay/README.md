# 资源回归

运行环境需要 JDK 17 或更高版本、dex2jar 和 ASM。第二个参数是含相应 JAR 的目录。第一个参数可以是 DEX 或由该 DEX 转出的 JAR。

```sh
export PATH="$JAVA_HOME/bin:$PATH"
# 以下命令从仓库根目录或源码包根目录执行。
bash tests/v399s3-resources/gameplay/run.sh build/classes.dex /path/to/dex2jar/lib \
  release/kaissreich/kaissreich \
  release/kaissreich-6596/kaissreich_6596_完整剧本.zip fixed
```

基线 DEX 使用相同命令和 `baseline` 模式。两次运行共用一个 `ROUNDTRIP_DIR` 临时目录，即可用本版恢复上一版真正写出的待审档。主分片直接采用原始 Java 序列化数据。新局走实际 HubSupply.restore 和 ResourceDeposits.seed，单档及拆分档走实际 DiplomaticIntel.restoreSeed、ResourceDeposits.restore 和 seed。产量比较覆盖全部 406 省及每省六种资源，并检查地块详情、资源视图以及贸易国产量入口。

JVM 没有 APK 里的 6596 省多边形。实际 Game 和 Province 对象使用合成几何，地图指纹及各地块指纹取自对应作者主分片的完整签名，通过 ASM 只接管这两个几何输出。退出这一夹具后，用合成几何执行生产哈希代码，验证相同形状通过、同省数时不同形状被拒，另外检查显式空、缺失资源、游戏编辑后跨版及存档恢复、混合待审记录。该脚本没有覆盖 Android 绘制或真机几何输入。
