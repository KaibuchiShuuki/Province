# Province 1.1.0 · Fabric

[简体中文](README.md) · [English](README_EN.md) · [Changelog](CHANGELOG-1.1.0+26.1-26.1.2.md)

Put only `Province-1.1.0+26.1-26.1.2.jar` in `mods` for this mod. Remove any older copy first. Install Fabric Loader (tested with 0.20.1), Fabric API and Xaero’s World Map for your Minecraft release. Install Xaero’s Minimap for minimap overlays. On the world map, **P** toggles editing and **R** toggles the layer.

## Tested dependencies

| Minecraft | Java | Fabric API | World Map | Minimap |
|---|---|---|---|---|
| 26.1 | 25 | 0.155.5+26.1.2 | 1.47.2 | 26.6.2 |
| 26.1.1 | 25 | 0.155.5+26.1.2 | 1.47.2 | 26.6.2 |
| 26.1.2 | 25 | 0.155.5+26.1.2 | 1.47.2 | 26.6.2 |

Uses afterExtract for 26.1, 26.1.1 and 26.1.2.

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
