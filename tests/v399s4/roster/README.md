# 剧本开局海军、工业和 AI 编制回归

```bash
ANDROID_DATA_HOST=/path/to/android-data D8_JAR=/path/to/r8.jar \
  bash tests/v399s4/roster/run-art.sh game.dex original.dex original.jar /path/to/enter-art.sh
```

夹具在 Android 9 ART 上用同一个候选 DEX 打开更换国家标签的空剧本、原 KR 目录和本地同名剧本。港口和省份由游戏数据类型构造。基线 DEX 写出两个真实老版本的国家序列化对象，候选 DEX 读回并检查开局数据。当 DEX 的同名旧全局资源仍在时，也要保持明确的空舰队、装备目标和工厂。独立 ART 使用最小图形环境替身，海军、工业、装备和陆军初始化调用候选 DEX。
