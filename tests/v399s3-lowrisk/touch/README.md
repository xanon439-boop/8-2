# Android 系统取消回归

输入序列来自 Android 后端现有的取消标记 `0x17b`。补丁扩展游戏端 `Gesture379a.systemCancel`，保留输入队列与后端清指针的顺序。取消不会进入释放事件或提交入口。

把原版和候选 DEX 分别转换为 JVM JAR 后，在本目录运行。

```sh
./run.sh baseline /path/to/d3e8c85.jar
./run.sh candidate /path/to/patched.jar
```

测试执行 DEX 转译的取消、地图触控分发、草稿恢复与原生命令释放方法。测试外壳提供 CFG、视图、无 GL 的平移与缩放接收器，以及提交断言。另有直接运行 Android 后端事件分发的离线复核。窗口尺寸变更期间的事件顺序需要真机验证，P2-02 不在此补丁中。
