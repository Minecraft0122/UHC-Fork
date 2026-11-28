# UHC-Fork

UHC-Fork is a Minecraft 26.3-focused fork of UhcCore. The in-game plugin
name, commands, configuration folder, and Java package names are still UhcCore
for compatibility with existing servers and addons.

UHC, or Ultra Hardcore, is a classic PvP gamemode in which players or teams
fight to be the last one standing in survival mode, with natural health
regeneration disabled. The only sources of healing are golden apples, potions
and other such items which grant status effects, so players must be careful
not to take unnecessary damage!

The original gamemode was [invented by the Mindcrack community][uhc-origins]
over 10 years ago, but this plugin adds many new features:

- 40+ scenarios that alter the game in fun ways, with a voting system
    - Nether start
    - Randomized block drops
    - Upside down crafting
    - Dragon rush
    - Superheroes
    - And many more...
- Easy GUI menu for team creation (no commands required)
- Configurable start kits
- Configurable crafting recipes
- Shrinking world border and deathmatch options
- Option to pre-generate worlds to avoid lag during the game
- Option to remove oceans from the terrain generation
- 2:1 nether scale instead of the default 8:1
- And many more can be found in the configuration files...

[uhc-origins]: https://www.reddit.com/r/mindcrack/comments/syqitq/the_origins_of_the_uhc_mod_10_years_ago/

## Downloads

Stable builds are published on the
[GitHub Releases](https://github.com/Minecraft0122/UHC-Fork/releases) page.
Download the `UHC-Fork-<version>.jar` asset from the latest release. See
[CHANGELOG.md](CHANGELOG.md) for the changes in each release.

Development builds are produced by GitHub Actions on every push and can be
downloaded as workflow artifacts from the
[Actions](https://github.com/Minecraft0122/UHC-Fork/actions) page. These beta
builds are named after the commit hash (`UHC-Fork-beta-<commit>.jar`).

You can also build from source with `gradlew build`. The plugin JAR is written
to `build/libs/`; pass `-PreleaseVersion=<version>` to produce a release-named
jar instead of a beta build.

The original public UhcCore release page is still available on
[Spigot](https://www.spigotmc.org/resources/uhccore.102507/history), but this
fork has diverged for latest-version support and addon API work.

## Setup guide

UhcCore targets Paper 26.3 and Java 25. Folia 26.3 uses a separate world and
scheduling mode described below. Use a dedicated UHC server.

**Setup steps**

1. Download the plugin to the `plugins/` directory and start the server.
2. Set the `enable-uhc` option to `true` in `plugins/UhcCore/config.yml` (NOTE: This will erase player data, e.g. inventories).
3. Restart the server.
4. Wait for the world to pre-generate (see console output for progress).
5. Your players can now join! The game starts when enough players have joined
(according to the configuration file), or when the `/start` command is issued.

After running the plugin for the first time, configuration files will be
generated in the `plugins/UhcCore/` directory. Changes can be taken into
effect by restarting the server.

### Folia 26.3

Folia mode uses region/entity schedulers and asynchronous teleports. Match
startup waits for world/lobby preparation and successful player teleports.
Install PacketEvents 2.14.0+ for the Folia sidebar, health display and team
nametags. Without it, these displays are unavailable; core match logic still
runs. `packet-backend` continues to choose the nickname integration only.

Folia does not support dynamic world loading/unloading. Before enabling UHC,
configure worlds that the server already loads at startup, then opt in:

```yaml
folia:
  use-loaded-worlds: true
  worlds:
    normal: world
    nether: world_nether
    the-end: world_the_end
```

UHC changes rules, borders and lobby blocks in these worlds, but preserves
world/player files on Folia. To rotate or reset maps, stop the server and
replace the world files before the next startup. Missing worlds or mismatched
dimensions prevent match initialization.

Folia currently uses the glass lobby and center deathmatch instead of
WorldEdit schematics. Underground-nether schematics and ocean-biome replacement
must be prepared externally before startup. TeamInventory is unavailable on
Folia because sharing one live Bukkit inventory across independent regions is
unsafe. Timber, VeinMiner and leaf decay stay within the executing region;
blocks across a region boundary may require another player action.

The automated checks cover scheduling ownership, rejected/retired entity
teleports, chunk-load failures, and waiting for teleport completion. A local
Folia 26.3 smoke run validates pre-generation, lobby preparation and reaching
the waiting state. A full multiplayer match and every scenario/dependency
combination still require in-game verification.

Make sure to read [the FAQ][faq] if you're having trouble, or you can also
ask for help on [the Discord server][discord].

Optional nickname scenarios (Anonymous and Silent Night) prefer the standalone
PacketEvents plugin (2.14.0 or newer). With the default `packet-backend: auto`, if
PacketEvents is missing, too old, or cannot initialize, UHC-Fork falls back to
ProtocolLib 5.4.0 or newer. When both are
available, only PacketEvents handles nickname packets. Install a packet plugin
build compatible with your server version; UHC-Fork bundles neither dependency.
Without either backend, only the nickname scenarios are unavailable.

Set `packet-backend` in `plugins/UhcCore/config.yml` to `auto`, `PacketEvents`, or
`ProtocolLib` (case-insensitive). An explicit backend never falls back to the
other library; if it cannot be used, nickname scenarios remain unavailable.
Existing configurations without this option default to `auto`. Invalid values
produce a warning and use `auto`. Restart the server after changing the setting.

[faq]: https://uhccore.zerodind.net/faq/
[discord]: https://discord.gg/fDCaKMX

## Community

If you have any questions about the plugin, want to discuss features
or bugs, or just chat with the community, feel free to join
[the UhcCore Discord server][discord]!

## Submitting feature requests and bug reports

If you have an idea for a new feature, or found a bug that needs to be
fixed, you can [create an issue][issue-tracker] at the GitHub repository.
Please be as descriptive as possible and include all relevant information,
such as error messages and/or server logs when submitting a bug report.
You are also welcome to discuss the matter on
[the Discord server][discord], in the `#bugs` or `#suggestions` channel.

[issue-tracker]: https://github.com/Minecraft0122/UHC-Fork/issues

## Documentation and API

Please see the FAQ for more details:

- ["Where can I read more about configuration, commands etc? Is there a wiki?"][faq-wiki]
- ["Does UhcCore have an addon API?"][faq-api]
- ["Can I add my own custom scenarios?"][faq-scenarios]

[faq-wiki]: https://uhccore.zerodind.net/faq/#where-can-i-read-more-about-configuration-commands-etc-is-there-a-wiki
[faq-api]: https://uhccore.zerodind.net/faq/#does-uhccore-have-an-addon-api
[faq-scenarios]: https://uhccore.zerodind.net/faq/#can-i-add-my-own-custom-scenarios

## Contributing

Contributions are highly appreciated and can be sent as pull requests to
[the GitHub repository][github-repo]! See [CONTRIBUTING.md][contributing-md]
and [the FAQ][faq-contrib] more for more details.

[github-repo]: https://github.com/Minecraft0122/UHC-Fork
[contributing-md]: https://github.com/Minecraft0122/UHC-Fork/blob/main/CONTRIBUTING.md
[faq-contrib]: https://uhccore.zerodind.net/faq/#i-want-to-help-contribute-code-to-this-project-where-do-i-start

## Building the plugin from source code

*Note: You will need to install a Java Development Kit (JDK)
in order to build the source code.*

This plugin uses the [Gradle](https://gradle.org) build tool.
To build the plugin from source code, first open a terminal and navigate
to the root directory of the repository. Next, run one of the following
commands to build the project depending on your operating system:

**Build command on Windows**

```
gradlew build
```

**Build command on Linux and macOS**

```
./gradlew build
```

After running the build command, you should hopefully see a
`BUILD SUCCESSFUL` message. The resulting plugin JAR file
is located in the `build/libs/` directory.

## Acknowledgments

Special thanks to Mezy and val59000mc, the original authors, who maintained
the plugin prior to version `1.20.0`. See below for historical reference:

- [Mezy's plugin page](https://www.spigotmc.org/resources/uhccore-automated-uhc-for-minecraft-1-8-8-1-16.47572/)
    - [GitHub repository](https://github.com/Mezy/UhcCore/)
- [val59000mc's plugin page](https://www.spigotmc.org/resources/playuhc.3956/)
    - [Archived Bitbucket repository](https://archive.softwareheritage.org/browse/origin/directory/?origin_url=https://bitbucket.org/val59000/playuhc.git)

## License

```
Copyright (C) 2015 Valentin Baert
Copyright (C) 2017-2021 Pieter de Bot and others
Copyright (C) 2022-2025 Odin Dahlström and others

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>.
```
