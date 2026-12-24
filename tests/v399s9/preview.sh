#!/usr/bin/env bash
# 国家信息面板预览（Java2D 示意）。图标素材只在运行时读取，不进仓库。
# 用法：preview.sh [图标目录(含 economy.png 等)] [用户截图] [对比图输出路径]
#   图标目录可由 trimmed.apk 的 assets/UI/H/icons 解出。
set -euo pipefail
here=$(cd -- "$(dirname -- "$0")" && pwd)
root=$(cd -- "$here/../.." && pwd)
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}
export LC_ALL=${LC_ALL:-C.UTF-8}
sp=/tmp/claude-0/-home-user-8-2/0d2a4fff-a615-5f8a-9fad-e6a3d1f9726b/scratchpad/v399s9
icons=${1:-$sp/assets/assets/UI/H/icons}
shot=${2:-/root/.claude/uploads/0d2a4fff-a615-5f8a-9fad-e6a3d1f9726b/434ed99c-image.jpg}
ba=${3:-$sp/before_after.png}
build=$(mktemp -d)
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$build" "$here/PanelPreview.java"
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -Dfile.encoding=UTF-8 -cp "$build" PanelPreview "$root/notes/v399s9-panel-preview" "$icons" "$shot" "$ba"
rm -rf "$build"
