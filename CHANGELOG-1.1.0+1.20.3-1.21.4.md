# Province 1.1.0 · Fabric · 1.20.3-1.21.4

`Province-1.1.0+1.20.3-1.21.4.jar`

共用一份 Java 17 字节码，游戏从 1.20.5 起仍需要 Java 21。1.21.2 使用内置画布。

Shares Java 17 bytecode. Minecraft 1.20.5 and later still require Java 21. Use the standalone canvas on 1.21.2.

| Minecraft | Java | Fabric API | World Map | Minimap |
|---|---|---|---|---|
| 1.20.3 | 17 | 0.91.1+1.20.3 | 1.39.12 | 25.2.10 |
| 1.20.4 | 17 | 0.97.3+1.20.4 | 1.47.0 | 26.6.0 |
| 1.20.5 | 21 | 0.97.8+1.20.5 | 1.39.4 | 25.2.0 |
| 1.20.6 | 21 | 0.100.8+1.20.6 | 1.39.12 | 25.2.10 |
| 1.21 | 21 | 0.102.0+1.21 | 1.39.12 | 25.2.10 |
| 1.21.1 | 21 | 0.116.19+1.21.1 | 1.47.0 | 26.6.0 |
| 1.21.2 | 21 | 0.106.1+1.21.2 | — | — |
| 1.21.3 | 21 | 0.114.1+1.21.3 | 1.40.6 | 25.3.5 |
| 1.21.4 | 21 | 0.119.4+1.21.4 | 1.46.0 | 26.5.0 |

## 更新内容

- 大范围区划的轮廓按版本缓存，按视野筛选线段，合并可连续绘制的直线。选区笔和选区擦只追加变化的笔迹。保留矢量边界和已有的显示精度选项。
- 区划树每行保留设置、新建下级和拖动排序。区划设置把名称、级别、配色与操作分组，删除整块区划需要再次确认，包含全部下级。撤销入口在区划树下方。
- “删除水体”按区划内的连通面积筛选地表水。总设置可调整面积阈值，默认严格大于 10,000 平方方块。进度条显示扫描和裁剪进度，可取消。确认后同步裁剪全部下级，保留缺少数据的区域。
- 将三种 PNG 导出方式合并到“导出地图”悬停菜单。支持当前视野、世界全图和指定范围。
- 可选翻译包升级至 1.1.0.0。每种加载器各用一份，匹配本体 1.1.0。

可选翻译包 · 将 `ProvinceTranslation-1.1.0.0.jar` 与 1.1.0 本体一起放进 `mods`。同一加载器的所有游戏版本共用这一份。

## Changes

- Cache region paths, skip offscreen edges and extend a brush or eraser stroke incrementally. Saved boundaries and the precision controls stay intact.
- Each row keeps settings, add child and reorder. Region settings group names, level and color. Deleting a region and its descendants requires confirmation. Undo is in the tree footer.
- Remove water scans surface water inside the region. Change the threshold in Settings. By default, only bodies larger than 10,000 square blocks qualify. Track progress or cancel, then confirm to clip all descendants in one undoable edit. Unknown cells stay in place.
- Hover over Export map to choose Current view, Whole map or Custom area.
- Optional translation pack 1.1.0.0 matches Province 1.1.0. Use one file per loader.

Optional languages · Put `ProvinceTranslation-1.1.0.0.jar` in `mods` alongside this 1.1.0 file. The same pack covers every supported Minecraft version on this loader.
