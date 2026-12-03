# 1.11 素材和原生事件回归

```sh
tests/v399s3-editor-interop/media/run.sh \
  /path/to/candidate.jar /path/to/dex2jar/lib \
  /path/to/c85ce454/kaissreich_E /path/to/workbench-event-delta.zip
```

第三项是 c85ce454 原始剧本中的 213 字节事件分片。第四项可在原版 1.11 打开该剧本，在事件页新建一条原生事件后使用「导出修改」得到，包内应含 `assets/map/Earth/scenarios/kaissreich/events/kaissreich_E`。

媒体测试给同名 PNG 写入不同像素，验证本地、内置、另一标签、不同地图和已恢复战役的实际字节。它还验证本地领导人档案在事件解释器和编辑器中的读取、图片移除时的回落、专属国策路径、普通图集和导入后的缓存失效。原生事件走实际的 `ScenarioEvents399s.load`、`Record399e.editor` 和 `Game.saveScenarioResult399s`，覆盖保存后再读事件与素材。测试使用无图形界面的文件入口和 DEX 转译，手机上的纹理显示及系统文件选取需要实际设备核验。
