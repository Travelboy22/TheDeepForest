# The Deep Forest (Forge 1.20.1)

A peaceful, always-midnight forest dimension at a 1:64 coordinate scale. You reach it through a portal you build yourself: a frame of Burnt Compressed Xylem, filled with obsidian that corrupts into a portal. Portal Signs name, link and steer your portals, and one portal can lead to the Overworld from one side and the Nether from the other.

This is the **Minecraft 1.20.1 / Forge** version, on the `1.20.1` branch. The NeoForge 1.21.1 version is on the [`1.21.1` branch](../../tree/1.21.1).

## Contents

- [Features](#features)
- [Getting there](#getting-there)
- [Travel and Portal Signs](#travel-and-portal-signs)
- [Blocks and items](#blocks-and-items)
- [The Field Journal](#the-field-journal)
- [For modpack makers](#for-modpack-makers)
- [Requirements and compatibility](#requirements-and-compatibility)
- [Building from source](#building-from-source)
- [Branches](#branches)
- [License and credit](#license-and-credit)

## Features

- **A peaceful dimension.** Low hills, shallow streams, tall dark deepwood trees and patches of low deepwood bushes. Nothing spawns there naturally, not even in the dark.
- **Endless night.** It is always midnight, with the moon straight overhead.
- **Fast travel.** One block in the Deep Forest is 64 blocks in the Overworld and 8 in the Nether. Only horizontal distance is scaled; height stays the same.
- **Portals you build.** Fill a small frame with obsidian and watch it darken, drip and melt into a portal over four seconds.
- **Portals that remember.** Every portal remembers the portal it first connected to in each dimension, so round trips bring you back where you started, even with the 64x scale.
- **Portal Signs.** Name a portal, choose whether it leads to the Overworld or the Nether, and link it to one particular portal on the other side. The sign shows the name and destination as floating text.
- **Two-sided portals.** A Deep Forest portal with a sign and partners in both the Overworld and the Nether sends you to the Overworld from the sign side and to the Nether from the back.
- **A way home.** Rare lantern-lit escape camps in ten styles hold a chest with everything for a portal home, and the bottom layer of the dimension is stone, so a stranded player can always make a furnace.
- **Deepwood and Black Tulips.** A dark wood type and a rare black flower that only grow in the Deep Forest.
- **No experimental-settings warning** for worlds that contain the dimension.
- **Modpack friendly.** A config file, block tags, data files and optional KubeJS events.

## Getting there

1. Craft **Compressed Xylem** (shapeless) from one Dark Oak Log, one Spruce Log, one Mangrove Log and one Warped Stem.
2. Smelt it into **Burnt Compressed Xylem**. You need six. It needs an iron pickaxe or better to mine.
3. Build the six blocks into a frame around a gap one block wide and two blocks tall (one block below, one above, two on each side). It can face along either horizontal axis.
4. Place **obsidian** in both spaces of the gap. The obsidian turns into Corrupting Obsidian, darkens and drips for 4 seconds (8 stages of 10 ticks) and becomes a Deep Forest portal.

Breaking any frame block closes the portal. If the frame breaks while the obsidian is still corrupting, the obsidian comes back.

Stand in the portal for as long as you would in a Nether portal (4 seconds, or at once in creative). Other entities go through at once.

## Travel and Portal Signs

**Where a portal leads.** Portals in the Overworld and the Nether lead to the Deep Forest. Portals in the Deep Forest lead to the Overworld, or to the Nether if their Portal Sign says so.

**Where you arrive.** In this order:

1. The portal it is **linked** to on its Portal Sign, if that portal still exists.
2. Its **travel partner** in that dimension: the portal it connected to on an earlier trip.
3. The **closest existing portal** near the scaled position: within 128 blocks in the Overworld, 16 in the Nether and 16 in the Deep Forest.
4. A **new portal** built near the scaled position, on solid ground (or on a small platform if there is none).

**Portal Sign.** Craft one (shaped) from four Deepwood Signs in the corners, four Emeralds on the sides and a Deepwood Log in the middle. Place it on the front or back face of a lit portal's top frame block; each portal takes one sign. Right-click it to:

- **Name** the portal (up to 32 characters). The name floats on the sign and shows on the signs of portals that lead here.
- **Toggle** Overworld or Nether (Deep Forest portals only).
- **Link** it to one portal in the other dimension, one way. The list shows portals near where this portal leads: within 16 Deep Forest blocks, which is 1024 Overworld blocks or 128 Nether blocks. Operators and creative players also get a wider admin list (64 Deep Forest blocks). Linking makes that portal the travel partner too.
- **Unlink** to go back to the normal behaviour.

**Two-sided portals.** Give a Deep Forest portal a sign, set it to the Overworld and travel through, then set it to the Nether and travel again. From then on the sign side leads to the Overworld and the back to the Nether, shown by floating labels on both sides.

All portal data (names, toggles, links, partners) is saved with the world in `data/the_deep_forest_portals.dat`.

## Blocks and items

| Block or item | How to get it | Use |
|---|---|---|
| Compressed Xylem | Shapeless: Dark Oak Log, Spruce Log, Mangrove Log, Warped Stem | Smelt into the frame block |
| Burnt Compressed Xylem | Smelt Compressed Xylem | Portal frame (iron pickaxe to mine) |
| Corrupting Obsidian | Appears while a portal lights | Animation only, not obtainable |
| Deep Forest Portal | Lighting a frame | Travel |
| Portal Sign | Shaped: 4 Deepwood Signs, 4 Emeralds, 1 Deepwood Log | Name, toggle and link a portal |
| Deepwood Log | Deepwood trees in the Deep Forest | Wood, fuel |
| Deepwood Planks | 1 Deepwood Log makes 4 | Building, signs |
| Deepwood Leaves | Deepwood trees and bushes | Drop saplings and sticks |
| Deepwood Sapling | Deepwood Leaves | Grows a deepwood tree anywhere |
| Deepwood Sign | 6 Deepwood Planks and a stick make 3 | A normal sign; Portal Sign ingredient |
| Black Tulip | Rare large patches in the Deep Forest | Black dye; suspicious stew (Blindness) |

**Escape camps.** About one per 256 x 256 blocks, so the nearest is usually 100 to 200 blocks away. The ten styles are a pavilion, a cabin, a ruined cabin, a lean-to, a stone hut, a campfire, a raised platform, a tent, a hollow log and a wayside shrine. Each has a crafting table, lanterns and a chest with six Compressed Xylem, two Obsidian and a few supplies (bread, apples, torches, coal and a pickaxe).

## The Field Journal

The in-game guide is a Patchouli book. Craft a Book with any item from the item tag `the_deep_forest:guide_catalysts` (Deepwood Log, Planks, Sapling or Sign, Black Tulip, Compressed Xylem, Burnt Compressed Xylem or Portal Sign). You get the Field Journal and keep the item. Later entries unlock with the mod's advancements (entering the Deep Forest, getting a Portal Sign).

## For modpack makers

Everything below can be changed without touching the code.

### Config: `config/the_deep_forest-common.toml`

A common config, read on the server side. Each option has a comment with its default and range in the file.

| Section | Option | Default | Range | What it does |
|---|---|---|---|---|
| portals | `corruptionTicksPerStage` | 10 | 1 to 1200 | Ticks per corruption stage; 8 stages, so 4 seconds by default |
| portals | `chargeTicks` | -1 | -1 to 72000 | Ticks a player stands in a portal before travelling; -1 uses the vanilla Nether portal wait (80 ticks, 1 in creative) |
| portals | `cooldownTicks` | -1 | -1 to 72000 | Cooldown after travelling; -1 keeps vanilla (10 ticks for players, 300 for other entities) |
| portals | `searchRadiusOverworld` | 128 | 1 to 1024 | How far to look for an existing portal when arriving in the Overworld, in Overworld blocks |
| portals | `searchRadiusNether` | 16 | 1 to 1024 | The same for the Nether, in Nether blocks |
| portals | `searchRadiusDeepForest` | 16 | 1 to 1024 | The same for the Deep Forest, in Deep Forest blocks |
| signs | `naturalLinkRange` | 16 | 1 to 4096 | Link list range for everyone, in Deep Forest blocks (x64 Overworld, x8 Nether) |
| signs | `adminLinkRange` | 64 | 1 to 4096 | Link list range for admins, in Deep Forest blocks |
| signs | `adminPermissionLevel` | 2 | 0 to 4 | Permission level that counts as admin |
| signs | `creativeIsAdmin` | true | | Creative players also get the admin range |
| signs | `signLabelScale` | 0.33 | 0.1 to 1.0 | Size of the floating text on a Portal Sign |
| signs | `sideLabelScale` | 0.5 | 0.1 to 2.0 | Size of the "Overworld" and "Nether" labels on two-sided portals |
| dimension | `blockMobSpawns` | true | | Stop all natural mob spawning in the Deep Forest, including spawns other mods add to every biome |
| worldgen | `generateCamps` | true | | Whether escape camps generate |
| worldgen | `campRegionSize` | 16 | 2 to 256 | One camp per region of this many chunks square |
| worldgen | `campSpread` | 12 | 1 to 256 | The camp is placed within the first spread x spread chunks of its region (capped at the region size) |
| worldgen | `bushRarity` | 3 | 0 to 10000 | One patch of deepwood bushes in 1 out of this many chunks; 0 turns bushes off |
| worldgen | `blackTulipRarity` | 120 | 0 to 10000 | One patch of black tulips in 1 out of this many chunks; 0 turns tulips off |

Worldgen options only affect chunks generated afterwards. Changing the camp grid also moves where camps would be in chunks not generated yet.

### Tags

| Tag | Default | What it does |
|---|---|---|
| `the_deep_forest:portal_frame` (block) | Burnt Compressed Xylem | Blocks that count as a portal frame. Portals the mod builds on arrival use Burnt Compressed Xylem while it is in the tag, otherwise the tag's first block. Portal Signs hang on any frame block. |
| `the_deep_forest:portal_igniters` (block) | Obsidian | Blocks that corrupt into a portal when they fill a frame (both spaces must be igniters, they may differ). An interrupted corruption turns back into obsidian while it is in the tag, otherwise the tag's first block. |
| `the_deep_forest:guide_catalysts` (item) | Deepwood Log, Planks, Sapling and Sign, Black Tulip, Compressed and Burnt Compressed Xylem, Portal Sign | Items that craft the Field Journal with a Book |

### Data files

| File | What you can change |
|---|---|
| `data/the_deep_forest/worldgen/configured_feature/escape_cache.json` | `styles`: which camp styles can generate (`pavilion`, `cabin`, `ruined_cabin`, `lean_to`, `stone_hut`, `campfire`, `platform`, `tent`, `hollow_log`, `wayshrine`); an empty list means no camps. `loot_table`: the camp chest's loot table. |
| `data/the_deep_forest/loot_tables/chests/escape_cache.json` | The camp chest contents |
| `data/the_deep_forest/worldgen/placed_feature/deepwood_bush_patch.json` and `black_tulip.json` | Bush and tulip placement. Both use the placement modifier `the_deep_forest:config_rarity` (`"setting": "bushes"` or `"black_tulips"`), which reads the rarity from the config; replace it with a vanilla `rarity_filter` to fix the rarity in data instead. |
| `data/the_deep_forest/worldgen/placed_feature/escape_cache.json` | Camp placement; `the_deep_forest:escape_cache_grid` is the seed grid controlled by the config |
| `data/the_deep_forest/worldgen/configured_feature/deepwood_tree.json`, `deepwood_bush.json` | The tree and bush shapes |
| `data/the_deep_forest/worldgen/biome/the_deep_forest.json` | The biome: colours, sounds and features. It has no mob spawners. |
| `data/the_deep_forest/forge/biome_modifier/*.json` | Add trees, bushes, tulips and camps to the biome |
| `data/the_deep_forest/dimension_type/the_deep_forest_dimension.json` | `fixed_time` (18000, midnight), `coordinate_scale` (64), light and height. The time of day is not in the config: override this file with a datapack to change it, or remove `fixed_time` for a normal day cycle. |
| `data/the_deep_forest/dimension/the_deep_forest_dimension.json` | The dimension's generator and terrain |
| `data/the_deep_forest/recipes/*.json` | All recipes are normal JSON recipes; `guide_book.json` is the Field Journal recipe |

### KubeJS (optional)

With [KubeJS](https://www.curseforge.com/minecraft/mc-mods/kubejs) 2001.6 or newer (and its dependencies Rhino and Architectury) installed, server scripts get three events in the group `DeepForestEvents`. Without KubeJS the mod works the same; nothing of KubeJS is required or bundled. Every event can be cancelled with `event.cancel()`.

| Event | When | Properties | Changes |
|---|---|---|---|
| `DeepForestEvents.portalLit` | Igniter blocks filled a frame and are about to corrupt | `level`, `pos` (lower portal block), `axis` (`"x"` or `"z"`), `entity` (who placed the block, may be null) | `cancel()` keeps the blocks as they are |
| `DeepForestEvents.portalTravel` | An entity is about to travel; the destination is already worked out (a new arrival portal already exists) | `entity`, `level` and `fromDimension` (where it comes from), `fromPortal`, `toDimension`, `toX`, `toY`, `toZ`, `toPortal` (null after a change) | `setDestination(dimension, x, y, z)` sends it elsewhere (returns false if the dimension isn't loaded); `cancel()` keeps it here |
| `DeepForestEvents.campGenerate` | An escape camp is about to generate | `pos`, `style`, `enabledStyles`, `allStyles`, `lootTable` | `setStyle(name)`, `setLootTable(id)`, `cancel()` builds nothing |

`campGenerate` runs during world generation, which may be on a worker thread: only read and set the event's values there.

Example, `kubejs/server_scripts/deep_forest.js`:

```js
// Only players may light Deep Forest portals
DeepForestEvents.portalLit(event => {
  if (!event.entity || !event.entity.player) event.cancel()
})

// Portals in the Nether send you to spawn in the Overworld instead
DeepForestEvents.portalTravel(event => {
  if (event.fromDimension == 'minecraft:the_nether') {
    event.setDestination('minecraft:overworld', 0.5, 100, 0.5)
  }
  // no mobs through Deep Forest portals
  if (!event.entity.player) event.cancel()
})

// Only tents, with dungeon loot
DeepForestEvents.campGenerate(event => {
  event.setStyle('tent')
  event.setLootTable('minecraft:chests/simple_dungeon')
})
```

Java mods can register a listener with `net.travelboy.thedeepforest.api.DeepForestEvents.register(...)`, which is what the KubeJS plugin does.

## Requirements and compatibility

- Minecraft 1.20.1 with Forge 47.
- [Patchouli](https://www.curseforge.com/minecraft/mc-mods/patchouli) (required, for the Field Journal). The CurseForge app installs it automatically.
- [KubeJS](https://www.curseforge.com/minecraft/mc-mods/kubejs) 2001.6 or newer (optional).
- Needed on both the client and the server.
- Other mods' dimensions are not affected; portals only connect the Overworld, the Nether and the Deep Forest.

## Building from source

You need Java 17. Gradle downloads a matching JDK automatically if none is installed.

```sh
./gradlew build
```

The mod jar, reobfuscated and ready to install, is written to `build/libs/`. Other tasks:

- `./gradlew runClient` starts a development client.
- `./gradlew runGameTestServer` runs the GameTests in `src/gametest` (portal lighting through the tags, the camp grid) on a headless server.
- Add `-PwithKubeJS` to either to load KubeJS too; scripts go in `run/kubejs/server_scripts`.

## Branches

| Branch | Minecraft | Loader |
|---|---|---|
| `1.21.1` | 1.21.1 | NeoForge |
| `1.20.1` | 1.20.1 | Forge |

## License and credit

[MIT](LICENSE). Made by Travelboy22. You are welcome to include The Deep Forest in modpacks.
