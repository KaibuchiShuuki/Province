# Province 1.1.0 · Fabric

[简体中文](README.md) · [English](README_EN.md) · [Changelog](CHANGELOG-1.1.0+1.21.9-1.21.11.md)

Put only `Province-1.1.0+1.21.9-1.21.11.jar` in `mods` for this mod. Remove any older copy first. Install Fabric Loader (tested with 0.20.1), Fabric API and Xaero’s World Map for your Minecraft release. Install Xaero’s Minimap for minimap overlays. On the world map, **P** toggles editing and **R** toggles the layer.

## Tested dependencies

| Minecraft | Java | Fabric API | World Map | Minimap |
|---|---|---|---|---|
| 1.21.9 | 21 | 0.134.1+1.21.9 | 1.39.17 | 25.2.15 |
| 1.21.10 | 21 | 0.138.4+1.21.10 | 1.47.0 | 26.6.0 |
| 1.21.11 | 21 | 0.141.7+1.21.11 | 1.47.2 | 26.6.2 |

Handles input events, key categories and explicit NBT quotas across all three releases.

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
