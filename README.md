<img src="src/main/resources/assets/stashfinder/icon.png" width="96" align="right" alt="">

# Stashfinder

Remembers what you saw in every chest, so you can search for an item and be led to it.

![Screenshot](docs/screenshot.png)

## What it does

- Search every container you have opened: chests, barrels, shulker boxes, hoppers, droppers, dispensers and your ender chest.
- Search by item name, by the name you gave it on an anvil, or by enchantment: `mending` finds the book.
- Looks inside shulker boxes that are stored in a chest.
- Click a result: an arrow and the distance lead you to the nearest one, and the chest sparkles when you are close.
- Forgets a container when it is gone. Every world and server keeps its own list.

## Keys

| Key | What it does |
|---|---|
| K | Search your stashes |

Every key can be changed in Options > Controls.

## Good to know

- Client side only, works on any server. It only knows containers you opened yourself; it never looks through walls and never asks the server for anything.
- What it shows is what you last saw. If somebody else takes the items, it learns that when you open the chest again.
- English and Turkish.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) for Minecraft 1.21.11.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) and the jar from [Releases](https://github.com/wKerem-tech/stashfinder/releases) in your `mods` folder.

## Build

`./gradlew build` needs Java 25 for Gradle and Java 21 for the mod, and puts the jar in `build/libs`. `./gradlew runClientGameTest` starts the real game and plays through the mod; the same test runs on every push.

## License

[MIT](LICENSE). The code was written with [Claude Code](https://claude.com/claude-code).
