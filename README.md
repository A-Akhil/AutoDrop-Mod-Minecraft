# AutoDrop Mod

A Fabric client-side mod for Minecraft 1.21.x that automatically drops specified items when picked up.

## Features

- **Command-based configuration** using `/dropitem` client command with tab-completion
- **Automatic item dropping** - Immediately drops items from your configurable drop list when picked up
- **Persistent settings** - Configuration saved to JSON and loaded on game start
- **Zero chat spam** - Silent dropping with command feedback only
- **2-second cooldown** - Prevents re-pickup loops

## Commands

| Command | Description |
|---------|-------------|
| `/dropitem mode on` | Enable auto-drop feature |
| `/dropitem mode off` | Disable auto-drop feature |
| `/dropitem items` | Show current drop list |
| `/dropitem items <item_id> [item_id...]` | Add/remove items (tab-completion for IDs) |
| `/dropitem clear` | Clear all items from drop list |
| `/dropitem settings` | Show current settings |
| `/dropitem settings timing <immediate\|next_tick\|delayed>` | Set drop timing strategy |
| `/dropitem settings fullstack <true\|false>` | Toggle dropping full stacks |
| `/dropitem settings direction <front\|back\|left\|right>` | Set drop direction (Default: front) |
| `/dropitem settings humanizer <true\|false>` | Enable stationary-only humanizer mode |
| `/dropitem settings humanizer_delay <ms>` | Delay between queued stack drops in humanizer mode |

## Installation

1. Ensure you have [Fabric Loader](https://fabricmc.net/use/) installed for Minecraft 1.21.x
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) and place it in your `mods` folder
3. Download `autodrop-1.4.0.jar` from releases
4. Place the jar in your `.minecraft/mods` folder
5. Launch Minecraft with Fabric

## Usage Example

```
/dropitem mode on
/dropitem items minecraft:cobblestone minecraft:dirt minecraft:gravel
```

Now whenever you pick up cobblestone, dirt, or gravel, it will automatically be dropped from your inventory.

To remove an item from the drop list, simply add it again:
```
/dropitem items minecraft:dirt
```

## Configuration

Settings are stored in `.minecraft/config/autodrop.json` and include:
- Enabled/disabled state
- Drop list (item IDs)
- Drop timing (immediate/next tick/delayed)
- Drop full stack vs single item
- Humanizer mode (drop only when stationary)
- Humanizer delay in milliseconds
- Notification preferences

## Compatibility

- **Minecraft**: 1.21.x series (tested on 1.21.10)
- **Fabric Loader**: 0.16.5+
- **Fabric API**: Required
- **Java**: 21+

Works alongside other mods including Baritone, Wurst Client, and MaLiLib.

## Building from Source

```bash
git clone <repository-url>
cd AutoDropMod
./gradlew build
```

The compiled jar will be in `build/libs/autodrop-1.4.0.jar`.

## License

CC0-1.0

## Author

Akhil
