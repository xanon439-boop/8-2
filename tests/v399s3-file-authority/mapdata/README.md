# 凯撒帝国地图与归属回归

新建和选国从当前登记的内置或本地目录读取同一对剧本主档和 `_PD`。恢复填满地图也读当前选中的文件，完整表中的 `0` 按中立地块处理。旧表长度不足或主档地图指纹不符时，界面提示原因并保留当前已载入的世界。旧战役存档继续读自身领土。

Earth 4397 和 Earth 6596 的作者主档各有 406 项资源。剧本保留主档明示的空表、自定值与补给枢纽。旧存档由玩家打开资源审核并确认后，才应用 `assets/frontline/migration/earth-resource-pairs.tsv` 给出的跨地图几何对应。

下面的命令从两个作者主档重建资源迁移对照，并单独导出 6596 原版归属覆盖文件。导出的 `_PD` 用于需要安装原版归属的 6596 剧本。现用完整自定义 `_PD` 可继续直接使用。

```sh
python3 -B scripts/kr_file_authority/export_mapdata.py \
  --migration-output assets/frontline/migration/earth-resource-pairs.tsv \
  --owners-overlay /tmp/kr-authority-map-overlay/kaissreich
```

迁移现有短表时，在另一个 Earth 6596 剧本目录采用 6596 主档，并把旧 `_PD` 放到该目录对应位置，再用 `--extend-short` 追加新省份。工具会按国家标签对照和备份原表，保留旧表已有的中立行。只在确认要恢复某个中立地块的作者归属时才加 `--repair-neutral 1822` 或其他明确的地块编号。

```sh
python3 -B scripts/install_kaissreich_owners.py \
  --source release/kaissreich-6596/kaissreich_6596_完整剧本.zip \
  --scenarios /path/to/6596/map/Earth/scenarios --extend-short
```

```sh
python3 -B -m unittest discover -s tests/kaissreich-owners -v
bash tests/v399s3-file-authority/mapdata/run.sh /path/to/candidate.jar \
  release/kaissreich-6596/kaissreich_6596_完整剧本.zip
```

既有 `tests/v399s3-kr-owners/run.sh` 继续验证 6,596 个地块的选国、编辑、填满地图及国家概览缓存。`tests/v399s3-resources/run.sh` 验证两代存档、同图资源生产、跨图明确确认，以及资源地图和省份卡片。
