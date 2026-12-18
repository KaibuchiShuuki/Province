# Province 1.1.0 · Fabric

[简体中文](README.md) · [English](README_EN.md) · [Changelog](CHANGELOG-1.1.0+1.20.3-1.21.4.md)

Put only `Province-1.1.0+1.20.3-1.21.4.jar` in `mods` for this mod. Remove any older copy first. Install Fabric Loader (tested with 0.20.1), Fabric API and Xaero’s World Map for your Minecraft release. Install Xaero’s Minimap for minimap overlays. On the world map, **P** toggles editing and **R** toggles the layer.

**1.21.2** has no matching [Xaero world map release](https://modrinth.com/mod/xaeros-world-map/versions). Press **P** in a world to edit on the coordinate grid. Right-drag to pan and scroll to zoom. The yellow dot shows your position. PNG files contain the province layer on transparency. Terrain and minimap overlays are unavailable.

## Tested dependencies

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

Shares Java 17 bytecode. Minecraft 1.20.5 and later still require Java 21. Use the standalone canvas on 1.21.2.

[Player guide](GUIDE_EN.md) · [Test results](VALIDATION.md)

## Build

Build from this directory with `./gradlew.bat build --offline` when dependencies are cached. Keep the `shared/` directory at the repository root and the local `_refs/` compile dependencies. Output goes to `build/libs/`.

## 1.1.0

- Cache region paths, skip offscreen edges and extend a brush or eraser stroke incrementally. Saved boundaries and the precision controls stay intact.
- Each row keeps settings, add child and reorder. Region settings group names, level and color. Deleting a region and its descendants requires confirmation. Undo is in the tree footer.
- Remove water scans surface water inside the region. Change the threshold in Settings. By default, only bodies larger than 10,000 square blocks qualify. Track progress or cancel, then confirm to clip all descendants in one undoable edit. Unknown cells stay in place.
- Hover over Export map to choose Current view, Whole map or Custom area.
- Optional translation pack 1.1.0.0 matches Province 1.1.0. Use one file per loader.

Optional languages · Put `ProvinceTranslation-1.1.0.0.jar` in `mods` alongside this 1.1.0 file. The same pack covers every supported Minecraft version on this loader.
