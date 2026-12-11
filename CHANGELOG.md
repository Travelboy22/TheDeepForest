# The Deep Forest 1.0.2 for 1.21.1 and 1.20.1

A small fix for the Portal Sign screen.

## Fixes

- The Portal Sign screen no longer runs off the top and bottom of small windows. In the default 854 x 480 window (GUI scale 2) a Deep Forest portal's sign showed its title cut off and the Done button below the edge of the screen. The screen now measures itself first: when the full page doesn't fit, it uses a compact version with tighter spacing and without the help paragraphs, so the title and Done always stay visible. Larger windows look the same as before.
- The link list's footer now reads "Showing 1 to 5 of 9" instead of using a dash.

# The Deep Forest 1.0.1 for 1.21.1 and 1.20.1

These are the first releases of The Deep Forest for Minecraft 1.21.1 (NeoForge) and 1.20.1 (Forge). They are ports of the 26.1.2 version (1.0.0) with everything it has: the dimension, the corrupting portal, Portal Signs with naming, linking and two-sided portals, Deepwood and Black Tulips. They also add new features that the 26.1.2 version does not have yet: endless night, deepwood bushes, a stone bottom layer, escape camps and the guide book.

## New: Field Journal

- Added the *Field Journal*, an in-game guide book made with Patchouli. Craft a Book with almost any Deep Forest item, such as Deepwood planks, a sapling, a Black Tulip or Compressed Xylem to get it; that item stays in the crafting grid, like the milk bucket when making a cake.
- The recipe is a custom shapeless recipe (`the_deep_forest:guide_book`) that accepts any item in the tag `the_deep_forest:guide_catalysts`. Edit the tag or remove `data/the_deep_forest/recipe/guide_book.json` (`recipes` on 1.20.1) to change it.
- A small advancement tab tracks the first steps with the mod, and the book's later chapters unlock from those advancements.
- **Patchouli is now a required dependency.** It is not bundled; the CurseForge app installs it automatically.

## New: Portal Signs show their details

- A Portal Sign now always shows, right on the plaque: the portal's name (or "Unnamed portal"), the dimension it leads to, and the portal you will arrive at. Before, it only showed the name, and you had to right-click it to see anything else.
- The arrival line follows the same order the portal uses when you travel: the linked portal first ("Linked: name"), then the remembered travel partner (its name, or its coordinates if it has none), then "nearest portal" if the portal has not been used yet.
- Two-sided portals list both sides: the front leads to the Overworld and the back to the Nether, each with its own destination.
- Dimensions are colour coded: Overworld in aqua, Nether in red, Deep Forest in teal.
- When a portal is renamed or relinked, the signs of other portals that lead to it update too, as long as their chunks are loaded.

## New: endless night, bushes and a way home

- The Deep Forest is now always midnight (`fixed_time` 18000 in the dimension type), with the moon straight overhead.
- No mob spawns there naturally, even in the dark. The biome has no spawners, and natural spawning in this dimension is also cleared through the `PotentialSpawns` event, so biome modifiers from other mods cannot add spawns (config `blockMobSpawns` turns this off).
- Added patches of deepwood bushes: one Deepwood log wrapped in Deepwood leaves (`the_deep_forest:deepwood_bush_patch`).
- The layer just above the bedrock is now stone instead of dirt, so cobblestone for a furnace is always within reach.
- Added escape camps (feature `the_deep_forest:escape_cache`) in ten styles: an open pavilion, a cabin, a ruined cabin, a lean-to, a stone hut, a campfire camp, a lookout platform, a tent, a hollow fallen log and a wayside shrine. Each has a lantern so it can be spotted in the dark, and is turned to a random direction. Its chest uses the loot table `the_deep_forest:chests/escape_cache`: 6 Compressed Xylem and 2 Obsidian every time, plus a few supplies. Edit that loot table to change the contents.
- Camps are rare: placement modifier `the_deep_forest:escape_cache_grid` allows one camp per 256 by 256 block region (configurable), in a chunk picked from the world seed. From any spot the nearest camp is usually 100 to 200 blocks away.
- The Field Journal has a new "Stranded" entry, and the dimension page mentions the night.
- These changes apply to newly generated chunks. The night and the spawn rule also apply in existing worlds.

## New: modpack support (config, tags, data and KubeJS)

Pack makers can now change almost every number and rule without touching code. All of it is documented in the README under "For modpack makers".

### Config file `config/the_deep_forest-common.toml`

A common config, read on the server side. Every option has a comment with its default and range.

- `portals.corruptionTicksPerStage` (default 10, 1 to 1200): ticks per stage of the corrupting animation; 8 stages, so 4 seconds by default.
- `portals.chargeTicks` (default -1, -1 to 72000): how long a player stands in a portal before travelling. -1 keeps the vanilla Nether portal timing (the `playersNetherPortalDefaultDelay` and `playersNetherPortalCreativeDelay` game rules on 1.21.1; 80 ticks, 1 in creative, on 1.20.1). Other entities always travel at once.
- `portals.cooldownTicks` (default -1, -1 to 72000): cooldown after travelling; -1 keeps vanilla (10 ticks for players, 300 for other entities).
- `portals.searchRadiusOverworld` (default 128), `portals.searchRadiusNether` (default 16), `portals.searchRadiusDeepForest` (default 16), each 1 to 1024: how far around the arrival spot to look for an existing portal before building a new one, in that dimension's blocks.
- `signs.naturalLinkRange` (default 16, 1 to 4096): how far the Portal Sign link list reaches for everyone, in Deep Forest blocks (x64 in the Overworld, x8 in the Nether). The sign screen's help text shows the configured range.
- `signs.adminLinkRange` (default 64, 1 to 4096): the wider admin list range, in Deep Forest blocks.
- `signs.adminPermissionLevel` (default 2, 0 to 4) and `signs.creativeIsAdmin` (default true): who gets the admin range.
- `signs.signLabelScale` (default 0.33, 0.1 to 1.0): size of the floating text on a Portal Sign; the line width adjusts so the text still fits the plaque.
- `signs.sideLabelScale` (default 0.5, 0.1 to 2.0): size of the "Overworld" and "Nether" labels on two-sided portals.
- `dimension.blockMobSpawns` (default true): turn off to let biome modifiers add mobs to the Deep Forest.
- `worldgen.generateCamps` (default true): escape camps on or off.
- `worldgen.campRegionSize` (default 16 chunks, 2 to 256) and `worldgen.campSpread` (default 12 chunks, 1 to 256, capped at the region size): the camp grid. One camp per region, in a chunk picked from the seed within the first spread x spread chunks.
- `worldgen.bushRarity` (default 3, 0 to 10000) and `worldgen.blackTulipRarity` (default 120, 0 to 10000): one patch in 1 out of N chunks; 0 turns them off. These work through a new placement modifier, `the_deep_forest:config_rarity` (`"setting": "bushes"` or `"black_tulips"`), used in the placed features `deepwood_bush_patch` and `black_tulip`.
- The fixed time of day is not a config option: it is `fixed_time` (18000) in `data/the_deep_forest/dimension_type/the_deep_forest_dimension.json`, which a datapack can override (or remove `fixed_time` for a normal day cycle).

### Tags

- New block tag `the_deep_forest:portal_frame` (default: Burnt Compressed Xylem): which blocks make a valid portal frame. Portal Signs hang on any frame block. Portals the mod builds on arrival use Burnt Compressed Xylem while it is in the tag, otherwise the tag's first block.
- New block tag `the_deep_forest:portal_igniters` (default: obsidian): which blocks corrupt into a portal when they fill a frame. An interrupted corruption turns back into obsidian while it is in the tag, otherwise the tag's first block.
- Existing item tag `the_deep_forest:guide_catalysts`: items that craft the Field Journal.

### Data

- `worldgen/configured_feature/escape_cache.json` now has a config: `styles` lists the camp styles that can generate (`pavilion`, `cabin`, `ruined_cabin`, `lean_to`, `stone_hut`, `campfire`, `platform`, `tent`, `hollow_log`, `wayshrine`; an empty list means no camps), and `loot_table` sets the chest's loot table (default `the_deep_forest:chests/escape_cache`). Both are optional.
- Camp chest contents stay in the loot table `the_deep_forest:chests/escape_cache`.

### KubeJS (optional)

- New optional integration with KubeJS (2101.x on 1.21.1, 2001.x on 1.20.1). It is compile-only and loaded by KubeJS itself through `kubejs.plugins.txt`, so the mod runs exactly the same without KubeJS. KubeJS is listed as an optional dependency in the mod metadata.
- Server events in the group `DeepForestEvents`, all cancellable with `event.cancel()`:
  - `portalLit`: igniter blocks filled a frame and are about to corrupt. `event.level`, `event.pos`, `event.axis`, `event.entity`. Cancelling keeps the blocks as they are.
  - `portalTravel`: an entity is about to travel and the destination is worked out. `event.entity`, `event.level`, `event.fromDimension`, `event.fromPortal`, `event.toDimension`, `event.toX`, `event.toY`, `event.toZ`, `event.toPortal`. `event.setDestination(dimension, x, y, z)` sends it anywhere in a loaded dimension; cancelling keeps it where it is.
  - `campGenerate`: an escape camp is about to generate. `event.pos`, `event.style`, `event.enabledStyles`, `event.allStyles`, `event.lootTable`, `event.setStyle(name)`, `event.setLootTable(id)`. Cancelling builds nothing. Runs during world generation.
- The hooks behind these events are a small Java API (`net.travelboy.thedeepforest.api.DeepForestEvents`) that other mods can listen to as well.

### Other

- The Field Journal mentions what changes when a modpack edits these rules, the Portal Sign link range and the wider admin list, and its longer pages were split so none runs off the page.
- Dev-only GameTests (portal lighting through the tags, the camp grid) run with `gradlew runGameTestServer`, optionally with `-PwithKubeJS`. They are not part of the jar.

## Porting notes

- The dimension, biome, features and recipes were rewritten in the older data formats used by 1.21.1 and 1.20.1. The forest looks the same: sky, fog, water and foliage colours, terrain, trees, streams and flower patches all match the 26.1.2 version.
- 1.21.1 and 1.20.1 mark every dimension other than the Overworld, Nether and End as experimental, which made the game show the "Worlds using Experimental Settings are not supported" warning when opening a world with this mod. A mixin into `WorldDimensions#checkStability` now marks only this mod's own dimension as stable. Other mods' dimensions are left alone.
- 1.21.1 also marks worldgen entries from mod data packs (biome, dimension type, noise settings, features) as experimental. A second mixin into `RegistryDataLoader` marks this mod's own entries as stable, so the warning no longer appears. Other mods' entries are untouched.
- On 1.20.1 Forge, Deepwood signs are added to the vanilla sign block entity through a small accessor mixin, because 1.20.1 Forge has no event for this. The floating portal labels use accessor mixins for the text display entity, which keep working with obfuscated names in production.
- Added display names for every block to the language file, and removed unused leftovers: an old sign texture, an unused block model, empty loot tables for the unbreakable portal blocks and unused item name keys.
- The 26.1.2 access transformer and the 26.1 item model definition files are not used on the older versions.

## Other changes

- License set to MIT, so the mod can be included in modpacks without asking.
- Author credited as Travelboy22.

## Requirements

- 1.21.1: NeoForge 21.1 or newer.
- 1.20.1: Forge 47 or newer.
- Patchouli, for the guide book.
- Optional: KubeJS 2101.7 or newer on 1.21.1, KubeJS 2001.6 or newer (with Rhino and Architectury) on 1.20.1.
