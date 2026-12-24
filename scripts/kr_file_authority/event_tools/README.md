# KR 事件档案与离线导入

游戏读取所选剧本的 `events/<剧本标签>_E`。原生记录在游戏的剧本编辑器中编辑。手工维护的旧版脚本仍可存于同一分片的 `krContent398j`。已有原生标记的分片以原生记录列表为准，清空或删除其中的记录后，进入编辑器不会从 DEX 重贴修订。

## 作者资料核对

用户给出的 `kaissreich.zip` 和 d9e1ad1 的 Earth6596 发布包拥有相同的 `kaissreich_E` 与 `kaissreich_INFO.json`。`kaissreich_E` 的 SHA-256 为 `eee158fd7ab0153a3ccc7c1f601faa44fe9102258bde58ca31ebc64655a704ad`。真实列表有 0 条，`krContent398j` 为 null。INFO 里的 76 是随附件保留的历史计数。两个来源文件随本次迁移照原样保留。

最早可用的作者 v399s3 DEX 与 d9e1ad1 的 399f、399g 压缩内容相同。399f 包含 526 条替换、11 条公式修订和 19 条引用。399g 包含 183 条替换、64 条配套表修订和 111 条引用。差分合计针对 377 个事件 ID，缺少这些事件的完整根。399g 另带 32 个有完整定义的补充事件，但原版 `Upgrade399g.apply` 没有读取该组。32 个定义引用 30 个未找到完整定义的其他事件，ID 见来源清单。

## 提取档案

```sh
python3 scripts/kr_file_authority/event_archive.py \
    --baseline-dex /path/to/d9e1ad1/classes.dex \
    --output /path/to/staging
```

输出目录内的 `kaissreich/events/` 包含四个 UTF-8 JSON 文件。`kaissreich_KR399f.json` 与 `kaissreich_KR399g.json` 保留作者载荷的列表顺序和数值。`kaissreich_KR_event_archive.json` 记录核验摘要。`kaissreich_KR_event_hooks.json` 外置了到期任务的条件和目标，以及领导人到党派的记录规则。党派精确键优先，其次选择最长的 `*` 前缀。空字符串停用一条匹配。到期任务的第一条满足条件的行决定后续事件，空目标取消分派。带 `guardResearchProjects` 的剧本由该表启用科研扩展，剧本改名后也适用。

## 导入到选中的剧本副本

```sh
python3 scripts/kr_file_authority/event_import.py \
    --baseline-dex /path/to/d9e1ad1/classes.dex \
    --dex2jar /path/to/dex2jar/lib \
    --scenario /path/to/selected/kaissreich \
    --archives /path/to/staging/kaissreich/events \
    --author-root /path/to/verified-author-krContent398j.json \
    --output /path/to/copy/kaissreich
```

已经内嵌作者配置的剧本可省略 `--author-root`。导入器复用旧迁移方法，经比较原值后仅应用匹配的修订。提供 `--include-complete-recovery` 可显式把 32 个完整补充定义加入副本，也可用于单独查看这些条目。该选项没有完整作者根时只保证这 32 条的独立记录，缺失的触发链与地图表仍需作者资料。导入更新副本的真实计数，保留选中目录和已经存在的同名记录。游戏本身不读取这些迁移档，也不会在游玩时执行导入。

已开始的战役保留其存档内的事件记录、日期、选择与领导人状态。存档若缺少新增的任务和领导人映射字段，两个额外分派依其现存场景数据决定，缺表时停止新增分派。旧存档序列化类型未变。

## 回归

```sh
tests/v399s3-file-authority/events/run.sh ORIGINAL_DEX PATCHED_DEX DEX2JAR_LIB
```

测试用真实事件类读取原始空剧本和离线导入副本，检查标记、事件条件与效果块、本地优先、标题和触发状态、存档日历、删除条目、清空保存与文件缺失的错误路径。候选还测试任务条件分派、领导人映射和自定义科研表。
