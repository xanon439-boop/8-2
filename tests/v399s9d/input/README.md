# 创作版 1.24 交互回归

在仓库根目录执行。需要 Python Playwright、/usr/bin/chromium、Java 与 Android SDK build-tools。签名核验只读取证书，测试不会读取私钥。STUDIO_KR 可指定另一份同版本 KR 完整 ZIP，默认使用 release/v399s9c/kaissreich.zip。

```bash
export STUDIO_APK="$PWD/release/studio-1.24/KR-Studio-1.24.apk"
export BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
python3 -Bu tests/v399s9d/input/verify.py
python3 -Bu tests/v399s9d/input/regression.py
```

设定 EARTH_ZIP 为构建所用地图归档会额外逐项对比内置版图。regression.py 从旧、新 APK 解出 assets/studio.html，在相同来源和同一份 IndexedDB 上重开 KR，使用真实页面保存、编辑、撤销与项目切换。退出回调以记录器代替 Android 原生桥，拒写场景通过关闭当前页面数据库连接触发。上述测试不替代 Android 系统安装和设备断电试验。

## 手机复核

1. 先保留 1.23 的完整剧本 ZIP 备份，直接覆盖安装 1.24，不清数据。打开最近草稿核对一个已应用的改动。旧版 1.22 和 1.23 的包名不同，需要用完整剧本 ZIP 迁入。
2. 在地图上把一个省份改归其他国家。保持地图打开，从项目页再打开原 ZIP，点击地图三次，核对新项目仍显示原归属。再改一次，切回两份同名草稿核对各自归属。
3. 在国家开局页填写资金，暂不应用。另行修改并应用省份倍率。执行返回、撤销、重做均需先确认。选择继续编辑，核对资金输入和撤销栈未变。应用资金后返回应能直接关闭。
4. 修改已应用数据后即刻尝试打开损坏 ZIP 或删除另一份临时草稿。退出重开，核对当前项目仍有最新修改。对大包加载过程中按返回和连按返回做系统级核对。
