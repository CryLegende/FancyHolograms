# FancyHolograms (SkyHand)

FancyHolograms 2.12.0+200 by FancyInnovations ([FancyPlugins](https://github.com/FancyInnovations/FancyPlugins),
`plugins/fancyholograms-v2`, commit `9e01eac8`, Minecraft 26.1 to 26.4, MIT licence) with the changes SkyHand needs to run one hologram plugin
instead of three (DecentHolograms, FancyHolograms and SHHoloPages). Plugin name, package and API are unchanged: every
plugin built against FancyHolograms 2.x keeps working (the API only gained methods).

## Changes

- **Pages turned by click.** A text hologram can have more pages (`pages:` in `holograms.yml`). Each player reads his
  own page and turns it by clicking the text; every page keeps the top of page 1. Page actions (`click_left`,
  `click_right`): `next_page`, `previous_page`, `page <n>`, `player_command <command>`, `console_command <command>`
  (`{player}` = the player's name).
- **Page icons.** `icon: <item>` shows an item above the text of a page, spinning like an item on the ground.
- A page turn plays the navigation sound of the SkyHand sound charter to the player alone (`pages.page_sound`,
  `page_sound_volume`, `page_sound_pitch` in `config.yml`).
- Click boxes and icons are sent by packets with packetevents (optional: without it, pages show but cannot be clicked).
- **Commands:** `/hologram edit <name> page list|add|remove <n>|<n> setLine|addLine|removeLine ...`,
  `/hologram edit <name> click <page> <left|right> <action|clear>`, `/hologram edit <name> icon <page> <item|none>`;
  `/hologram create <type> <name> <world> <x> <y> <z> [yaw]` and `/hologram edit <name> moveTo <x> <y> <z> [yaw] [pitch] [world]`
  also work from the console.
- **Style of new holograms** (`new_holograms` in `config.yml`): transparent background, text shadow, not seen through
  blocks, vertical billboard by default. Holograms made by other plugins through the API keep the style they set.
- **DecentHolograms conversion** (`/fancyholograms convert DecentHolograms <regex>`): every page, page icons, click
  actions, same place (DecentHolograms hangs its lines from the top, a text display stands on its bottom), update
  interval read as ticks, names as `/dh` shows them.
- **Lighter updates.** A placeholder refresh only sends the text, only to players whose text changed (upstream sends a
  teleport and every entity value to every viewer at each refresh). The visibility check reads each player's position
  once per pass and only looks closely at holograms of the player's world.

## Build

Java 25 and Maven:

```bash
mvn clean package
```

The plugin classes are compiled from `src/`; the libraries the upstream build shades (FancySitula, FancyLib,
FancyAnalytics, config, jdb, relocated ChatColorHandler) are copied unchanged from the upstream release jar in `lib/`.
The jar is generated in `target/`.

## Licence

MIT, see `LICENSE` (copyright Oliver Schlüter / FancyInnovations).
