# Province 1.1.0 · Fabric

One JAR per row, supporting 24 stable Minecraft releases. On 1.21.2 use the built-in coordinate canvas with P. The exported layer has no terrain.

## Using it

### Opening the editor

Open Xaero's world map and press **P** to enter the editor; press it again to leave. You can rebind P in Options → Controls → Key Binds, under the "Province" category — the editor is keyboard-only, there is no button on the map.

In the same screen, **R** toggles the whole region layer on and off, so you don't have to dig through settings just to look at the terrain. R is rebindable too.

Once the editor is open the map still pans and zooms as usual, with a panel down the left side. **P** is the only switch for the editor: one press in, one press out.

### Making a selection

The top two columns of the panel are the tools:

| Tool | What it does |
| --- | --- |
| Brush | Hold and drag; everything the brush touches gets selected |
| Line | Drag a straight selection between two points (hold Shift to lock to the axes) |
| Rectangle | Drag out a solid rectangle (hold Shift for a square) |
| Circle | Drag out a solid ellipse (hold Shift for a circle) |
| Eraser | Remove whatever is currently selected |
| Magic wand | Click once to select the whole area enclosed around the click |

The brush and eraser use the "Brush & eraser N px" value below, one pixel per block, from 2 to 48. The other tools ignore it.

Selections always land on blocks (see "Snapping boundaries to blocks" below): the brush starts from whatever cell the cursor is over and steps along cell edges, so a boundary always runs along the edges of blocks. Diagonals come out stair-stepped and circles are assembled cell by cell.

**Hold Shift while dragging** and the Line, Rectangle and Circle tools snap to regular shapes: the line stays horizontal or vertical (whichever direction you dragged further), the rectangle becomes a square, the ellipse becomes a circle. Press or release Shift mid-drag and it just follows the current state; letting go of the mouse locks it in. Shift isn't a rebindable shortcut here, it's only a drag modifier.

The wand follows your selection, sibling and parent boundaries, and the guides from this edit. To share a border, draw the remaining sides with the brush, release the mouse and click inside before saving. The wand can bridge a one-block horizontal or vertical gap from the tip to an existing border. If it cannot find an enclosed region, your selection stays unchanged. With no strokes, a child region can still select connected free space in its parent.

Selections are **temporary**: press Save to commit them to the region, Cancel to throw them away.

### Tiers

"Tier L n" in the panel is the level you're editing, L1 through L5.

- Tier 1 is the top (provinces, states and the like), tier 5 the finest.
- A tier-N region can only be drawn inside a tier-(N-1) region, and siblings cannot overlap.
- Pick the wrong tier and nothing gets drawn — tier 1 has no parent, so its regions can only be laid out next to each other.

### Creating a region

Open **Region tree** in the editor panel.

- "＋ New top-level region" in the footer creates a tier-1 region.
- The **checkbox** at the start of each row controls whether that region shows on the map. By default it follows "Which tier to show" in settings: pick tier 2 there and every tier-2 region gets ticked, the rest don't. Once you tick or untick a row yourself, that sticks until you touch "Which tier to show" again — at which point the whole batch resets to the default. Newly created regions follow the same rule right away.
- The **small triangle** (next to the checkbox, ▼ expanded / ▶ collapsed) only appears on regions that have children: click to fold the subtree, click again to unfold. This is purely how the tree looks — **nothing on the map changes**. Collapsed state is saved to the settings file and restored next time.
- "＋" creates a child region underneath this one.
- **⚙** opens region settings for names, color, level and water removal.
- **Delete region** in settings removes this region and all descendants after confirmation. Undo is available at the bottom of the tree.
- "≡" drags a row up or down to reorder it **among its siblings**, children coming along. This only changes the order in the tree, never what's drawn on the map; dropping it under a different parent isn't accepted.
- Clicking a row selects it and takes you back to the map to edit its extent.

Creating a region opens the naming screen straight away: native name, English name, tier, and a representative colour picked from the 16 dye colours. Both name fields are always there — switch the interface to English and the first field is still your native name and the second the English one, so there's no "which field do I leave empty" to remember.

The tier list holds a hundred-odd historical and modern administrative names. The last entry is **"(no suffix)"**, which displays the bare region name. Two small buttons sit on the right of the footer:

- **"＋ Custom…"** (the last cell of the tier list, or the "+" in the footer) adds your own tier name. The native name is required — that's what the cell identifies it by — and leaving the English name blank makes it follow the native one.
- **"-"** only deletes tiers you added yourself (the ones with a gold border); built-in entries are refused. Regions that already use a deleted suffix keep it; they just fall back to the default "Province" when displayed.

Many countries have their own version of the same institution, so duplicated names in the list carry a parenthesised qualifier, kept as short as possible: modern countries get a single character — **县（中）**, **県（日）**, **County（US）**, **Powiat（PL）** — while Switzerland and the Arab world are spelled out. Chinese historical units (都, 郡, 州, 道, 路, 府, 军, 厅, 卫, 所, 里, 邑, 乡 …) are all grouped as **（古中国）** regardless of dynasty. The Japanese set is transliterated instead: 都 To, 道 Do, 府 Fu, 県 Ken, 郡 Gun, 市 Shi, 区 Ku, 町 Machi, 村 Mura. These qualifiers only appear in the tier cell and the "Tier:" line above it — **names on the map stay clean, e.g. "XX县"**. The **（县级）市** and **（地级）市** tiers append only "市" when composed into a name: "A市", not "A（县级）市", and English appends only "City".

To the left of the page buttons "◀ ▶" sits a small **"中 / EN"** toggle (shown as "EN / 中" when the interface is English): it switches the names in the cells between native and English. It's display only — the same tier stays selected, and entries without an English name fall back to the native one. English names are often much longer, so a cell that can't fit one shows just the beginning and **slowly scrolls left** while the cursor rests on it, then starts over; moving away resets it. The qualifiers scroll along with the name.

### Remove water

1. Open Settings → Remove water and set the threshold in square blocks. It defaults to 10,000. Set it to zero to exclude all detected surface water.
2. Save or cancel pending map edits. In the region tree, open ⚙ → Remove water. Only cells within this region count. Adjacent cells must share an edge. At a threshold of 16 a 4 × 4 pond stays and a 6 × 4 pond qualifies.
3. Wait for the progress bar, review the count and area, then confirm or cancel. The edit clips this region and all its descendants, leaving world blocks intact. Use Undo in the tree to restore the previous bounds.

Loaded chunks supply surface data first. Xaero surface maps can supply explored areas farther away. Without Xaero, only loaded chunks are available. Missing cells are counted and kept, so a lake may be split into smaller parts. Outdated maps, bridges and other cover can affect detection. Explore the area again to refresh the map. Stay on the screen until completion. If memory runs low, process smaller regions.

### Exporting a map

Hover over **Export map**, then move right to choose **Current view**, **Whole map** or **Custom area…**. Enter inclusive X1, X2, Z1 and Z2 block coordinates for a custom area. Negative and reversed coordinates work. Each side is limited to 4096 blocks.

The PNG lands in `province/exports/` inside your save folder, and the folder opens when it's done. The screen shows "Exporting…" first, then the file name.

The image is what Xaero itself would export, plus the regions: fills, borders and place names are all redrawn at the export resolution. Names use a system font (one that renders Chinese correctly in the image), so they match what you see on screen.

**If a patch of colour is in the image, it has a name.** When a large region is sliced by the edge of the rectangle, the old "anchor at the bounding-box centre" rule failed because the centre fell outside the picture; now it falls back to a point inside the part that is still visible. If a name really does collide with another one it gets drawn anyway — a slightly crowded name beats a nameless patch.

### Settings

"Settings" in the editor panel:

- **Interface**: display language (base mod: 简体中文 / English; with the translation mod installed there's also "Follow the system" plus the other languages)
- **Display**: show regions on the world map / on the minimap / which tier to show / show region names / how far a name may spill over its region (slider, −12 to +12) / name format / fill regions / fill opacity / smart fill precision / smart border precision / square-kiloblock units / serial marks / legend corner
- **Automatic border**: border style (solid / dashed / dash-dot) / border thickness
- **Map export**: include regions in exports
- **Region entry prompt**: enable title / enable subtitle / trigger tier / prompt format / fade-in / hold / fade-out

Fill opacity defaults to 50%, and the +/- buttons step by 5%.

**Square-kiloblock units** is off by default. Turn it on and regions larger than one million square blocks are shown in **square kiloblocks** with three decimals (`1234.567 sq km`), while anything smaller stays in square blocks. Areas in the region tree and the "Selection N" readout in the editor panel follow the same rule.

### Interface language

Under Settings → Interface → Display language. Switching takes effect immediately, no restart. The base mod only carries Simplified Chinese and English, so there are exactly two choices here: a Chinese system language lands on 简体中文, everything else on English. With only the base mod installed there is no "Follow the system" entry, because both languages can be named directly. For more languages, install **Province Translation**.

With the translation mod installed the language list gains a **"Follow the system"** entry, and only then can you pick the 繁體中文, Français, Русский, Español, 日本語 and 한국어 it brings. If the system language matches one that has text, that entry reads "Follow the system"; if it doesn't (German, Portuguese…), it reads "English (Default)" instead of offering you an option whose name doesn't match anything.

Optional languages · Put `ProvinceTranslation-1.1.0.0.jar` in `mods` alongside this 1.1.0 file. The same pack covers every supported Minecraft version on this loader. Remove it to return to the two built-in languages. The ? button opens download information.

How game languages are mapped: Classical Chinese (`lzh`) counts as Traditional Chinese — the classics are written in Traditional anyway; Traditional variants (`zh_tw` / `zh_hk` / `zh_mo` / `zh_hant`) share one set; Simplified and the remaining Chinese variants go to Simplified; English variants (`en_us` / `en_gb`) and Spanish variants (`es_es` / `es_mx`) fold into English and Spanish respectively. Anything else (German, Portuguese…) falls back to Simplified Chinese or English depending on whether the system language is Chinese, when only the base mod is installed.

The interface language and the two name columns of a region are independent. **With "Native + tier suffix" as the name format, the suffix follows the interface language** — a Chinese interface gives 静冈县, an English one gives Shizuoka Prefecture, and a French one also gets the English Prefecture (tier suffixes only exist in Chinese and English so far). No "Paris省" hybrids.

English runs longer than Chinese, so buttons and setting rows don't try to squeeze it in: they show the beginning and scroll left slowly while hovered (starting after 0.6 s at 30 px/s), resetting when the cursor leaves.

### Where names go

Names are only constrained **horizontally**: if the bounding box can't fit the whole string, the region is skipped and the serial marks take over. Whether it fits is decided by the "How far a name may spill" slider — 0 by default (don't draw if the text is wider than the region), +12 lets a line stick out 12 pixels, and −12 demands the region be wider than the text. Height is not constrained: thin regions would otherwise never get a name.

Names are drawn in a **final pass** after every fill and border, so an earlier region's name can't be covered by a later neighbour's fill. Serial marks are one layer later still, always on top.

The anchor must have its **centre inside the region**, and then the position that both fits and sits near the centre wins: the bounding-box centre is tried first, and if it doesn't fit (it may fall into a notch), the whole region is searched on a grid, with **"fits" ranked above "near the centre"**. Odd shapes therefore push their name towards the roomy end instead of insisting on the middle; if nothing fits anywhere, the serial mark takes over. Each exclave is treated separately.

**Very odd shapes can leave a name looking awkward.** In a U-shape, a thin crescent, a region with a hole, or a ring, the text may end up pushed to an edge, over the border, or tucked into a corner of an exclave. Only positions the shape allows are considered, and when the outline offers nothing better, that's what you get. The direct fix is to draw a tidier shape.

#### Serial marks

Off by default. Turn it on and regions whose **names never fit** are no longer blank: a ①②③… is drawn on them, with a legend in a screen corner saying which number is which region. The numbers are circled digits drawn exactly like any other place name — no box, no shadow.

- The trigger is the fitting rule above: a region gets a number only if its name never got drawn once (each exclave counts separately, so a region with at least one drawn name doesn't qualify).
- Numbers are handed out in region-tree order, up to 20 — ①②…⑳ is all the circled digits there are, and more than that stops being readable.
- **Only regions on screen get a number.** Off-screen regions don't consume numbers, and they can't fill up the legend either.
- Serial marks and the legend count as map content like names: they follow the map zoom, whether or not the editor panel is open.
- The legend corner setting (top-left / top-right / bottom-left / bottom-right) decides where it sits; top-left automatically steps around the editor panel.
- It only makes sense with "Show region names" on: hiding all names and then numbering every region would just be noise.

Settings save immediately to `config/mc-province/settings.nbt`. Custom tier names live separately in `config/mc-province/levels.nbt` — the built-in entries are in code and never enter that file, so deleting it only loses the ones you added.

#### Smart fill precision / smart border precision

Two switches in the Display group, both **off** by default.

Keeping them separate makes sense: fill cost grows with **area**, border cost grows with **outline length**, and those are different things to save. A huge but simple region only needs the fill switch off-turned; a ragged coastline of a region with modest area only needs the border one. They default to off because the exact mode looks best; turn them on when you start dropping frames, independently if you like.


| Screen pixels per block | Snapped to | When you'll see it |
|---|---|---|
| ≥ 1.0 | single block (no snapping) | normal viewing, boundaries hug the blocks exactly |
| ≥ 0.125 | 4×4 blocks | single-block edges are no longer visible |
| ≥ 0.03 | one chunk (16×16) | a block is a few hundredths of a pixel, only chunk outlines remain |
| below that | 4×4 chunks (64×64) | a block is under 0.03 px, thirty-odd blocks share one pixel |


- **Fill**: scanlines skip rows as needed. The more outline edges and the more zoomed-out the map, the wider the row spacing. The colour still joins up; edges just get a little rougher at small scales.
- **Borders**: edges too short to see (under 0.15 px) are merged into the previous one, saving dots that could never be sampled. On a region zoomed to fill the screen, more than half of its boundary segments are shorter than that.
- **Editing snaps too**: what you see while drawing uses the same grid as when viewing, coarser the further out you are — WYSIWYG. Zoom back in with the wheel to see precise boundaries.

**With both switches off, every boundary is drawn exactly at every scale**: no edge merging, no snapping, one sample per screen pixel. Cleanest picture, at the cost of very bad stutter once the outline is complicated — a ragged region can eat hundreds of thousands of dots.


### Region entry prompt

When you walk into a new region in game, its name flashes up in the middle of the screen in vanilla title style. Off by default; enable it in settings. Fade-in / hold / fade-out default to 10 / 40 / 10 ticks.

## Files and recovery

Single player uses `<world>/province/<dimension>.nbt`. Multiplayer uses `config/province/worlds/server_<address>/<dimension>.nbt`. The `exports/` folder sits next to the dimension files. These files are local. Exit the game before copying or restoring them. A `.failed-backup` preserves the failed input. A `.recovery` contains later edits separately. Keep both files until you have checked the contents.
