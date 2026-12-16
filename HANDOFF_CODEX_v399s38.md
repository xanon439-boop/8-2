# v399s38 从省份建造栏铺设铁路

[小补丁](release/v399s38/AoC2_v399s38_DEX.zip) · [classes.dex](release/v399s38/classes.dex) · [完整补丁](release/v399s38/AoC2_v399s38_PATCH.zip) · [验证记录](release/v399s38/验证记录.txt)

## 操作

1. 玩家下令阶段，在普通地图或补给地图选中一块己方控制的陆地。
2. 点左下角「建造」，在建筑列表首行点「铺设铁路」。选中的省份就是起点。建造栏收起，地图模式保持不变。
3. 一格一格点相邻陆地。可以撤回上一步或取消。选好后点「确认施工」，核对新建和升级段数、民厂及预计工期，再点「开始施工」。
4. 已有工程时，从任意己方有效陆地打开「建造 → 铁路施工」，可查看或取消当前工程。取消后保留已通车路段。

地图上已撤掉常驻铺轨按钮，只有编辑线路时会显示操作条。补给中心菜单恢复为原来的配送范围设置。看海模式不能施工。已确认的工程随存档保存，未确认的草稿跨回合清空。[工期和民厂规则](HANDOFF_CODEX_v399s37.md) 沿用前版。

## 安装

先备份 APK 和存档。已装 v399s34 至 v399s37 完整扩展地图时，只需解压小补丁，用其中的 `classes.dex` 替换 APK 根目录的同名文件。保留 `classes2.dex` 和原资源，再按原方式签名。使用更早地图时，下载完整补丁并参照 [扩展地图安装说明](HANDOFF_CODEX_v399s34.md) 替换文件，新开 1936。两种补丁任选一种，均不含已签名的 APK。

## 复验

沿用前版 JDK 17 和工具链。jar35 至 jar38 是对应成品 DEX 经 `tests/v399s20/Convert.java` 导出的文件。deps 目录含 libGDX、桌面 natives、jnigen loader 和 Gson。

```sh
python -B scripts/build_v399s38.py --jdk "$J" --tools "$T" --output "$d/classes.dex"
python -B scripts/package_v399s38.py "$d/classes.dex" "$d/release"
unzip -oq "$d/release/AoC2_v399s38_PATCH.zip" -d "$d/sim"
bash tests/v399s38/run.sh "$d/sim" "$jar38:$deps/*" "$d/check" "$jar35" "$jar36" "$jar37"
```

建造栏在原有排序完成后加入首行，保留旧按钮的索引。两种视图共用一份草稿，普通地图在编辑时临时绘制铁路网络。实机需重点核对建造栏滚动、选点与倾斜地图上的预览位置。
