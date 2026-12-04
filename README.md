# The Deep Forest (NeoForge 1.21.1)

A dark, ancient forest dimension reached through portals of burnt compressed xylem, at 1:64 scale to the Overworld.

This is the **Minecraft 1.21.1 / NeoForge** version, on the `1.21.1` branch. The Forge 1.20.1 version is on the [`1.20.1` branch](../../tree/1.20.1).

## Features

- **The Deep Forest dimension:** dense deepwood forests, black tulips, and travel at 1:64 scale (1 block there is 64 in the Overworld, 8 in the Nether).
- **Portals:** build a frame of Burnt Compressed Xylem, fill it with obsidian and watch it corrupt into a portal. Portals remember their partners, so round trips land where you started.
- **Portal Sign:** name a portal, choose whether it leads to the Overworld or the Nether, and link it to a specific portal. With partners in both, the sign side leads to the Overworld and the back to the Nether.
- **Deepwood:** logs, planks, leaves, saplings and signs, plus Compressed and Burnt Compressed Xylem.
- **No experimental-settings warning** for worlds using the dimension.

## Requirements

- Minecraft 1.21.1 with NeoForge 21.1
- Requires: [Patchouli](https://modrinth.com/mod/patchouli) (for the in-game guide book)

## Building

You need Java 21 or newer. Gradle downloads a matching JDK automatically if none is installed.

```sh
./gradlew build
```

The mod jar is written to `build/libs/`. `./gradlew runClient` starts a development client with the mod.

## License

[MIT](LICENSE) © 2026 Travelboy22

## Guide book

Craft a Book together with any item from this mod to get the *Deep Forest Field Journal*, a Patchouli guide. The mod item stays in the crafting grid. Change the recipe with the item tag `the_deep_forest:guide_catalysts`.
