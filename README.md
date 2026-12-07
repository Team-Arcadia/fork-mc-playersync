# PlayerSync

PlayerSync is a Minecraft Forge mod that synchronizes player data across multiple servers using a MySQL backend. It allows players to maintain their inventory, equipment, experience, advancements, and more when moving between servers in a network.

## Mod Support

The following mods are explicitly handled by PlayerSync — their per-player state survives a server transfer:

* [Curios API](https://www.curseforge.com/minecraft/mc-mods/curios) — functional **and** cosmetic stacks across all slot types
* [Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks) — equipped & ender-chest backpack contents, upgrades and settings
* [Sophisticated Storage](https://www.curseforge.com/minecraft/mc-mods/sophisticated-storage) — shulker / barrel / chest contents carried as items
* [Sophisticated Core](https://www.curseforge.com/minecraft/mc-mods/sophisticated-core) — required dependency for the two above
* [Refined Storage](https://www.curseforge.com/minecraft/mc-mods/refined-storage) — disk contents linked to disk items in the inventory, ender chest and Curios slots
* [Extra Disks](https://www.curseforge.com/minecraft/mc-mods/extra-disks) — handled by the Refined Storage disk path
* [Applied Energistics 2](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2) — storage cell contents travel in item components (`ae2:storage_cell_inv`). Spatial cells and wireless links stay bound to the world that owns them
* [Corail Tombstone](https://www.curseforge.com/minecraft/mc-mods/corail-tombstone) — knowledge, alignment, perks and watcher knowledge (stored in the player persistent-data tag). Graves stay in the world where the player died
* [Accessories](https://github.com/wisp-forest/accessories) — all Accessories slots (used by The Aether)
* [The Aether](https://github.com/The-Aether-Team/The-Aether) — Accessories slots; the `AETHER_PLAYER` attachment (portals, dart count, flight timer, life shards…) with `sync_attachments` (see below)
* [Cosmetic Armor Reworked](https://www.curseforge.com/minecraft/mc-mods/cosmetic-armor-reworked) — the 4 cosmetic armor slots
* [Apotheosis](https://www.curseforge.com/minecraft/mc-mods/apotheosis) — item DataComponents (affixes, sockets, gems, purity…); the `WORLD_TIER` / `RADIAL_MINING_MODE` attachments with `sync_attachments`
* [Apothic Enchanting](https://www.curseforge.com/minecraft/mc-mods/apothic-enchanting) — DataComponents on items (CRESCENDO, CHROMATIC…)
* [Apothic Attributes](https://www.curseforge.com/minecraft/mc-mods/apothic-attributes) — bonus attribute modifiers; the `AUX_DMG_TRACKER` attachment with `sync_attachments`
* [Apothic Spawners](https://www.curseforge.com/minecraft/mc-mods/apothic-spawners) — world-side only, no per-player state to sync
* [Revive Me](https://www.curseforge.com/minecraft/mc-mods/revive-me) — a downed player is never treated as dead (also with `Run_Death_Event_First = true`, which fires a death event for every fall); a disconnect while downed leaves the items to the corpse instead of the database, whatever the mod load order; a player who died while disconnected gets a real respawn when they come back, never the health, hunger or effects of the downed state
* [Corpse](https://www.curseforge.com/minecraft/mc-mods/corpse) / [Gravestone](https://www.curseforge.com/minecraft/mc-mods/gravestone-mod) (+ Curios-Compat) — dead players' curios are not overwritten with empty data; a player who died while disconnected is told where their corpse is. The corpse stays on the server where the player died, and Corpse deletes a corpse that still holds items once `corpse.despawn.force_time` (in `corpse-server.toml`, counted in ticks while its chunk is loaded) runs out: keep it high on a network where players come back later or from another server

Any mod still using the older **player persistent-data tag** is synced automatically (`sync_persistent_data`).

Mods that store their per-player state through **NeoForge AttachmentTypes** (Ars Nouveau, Iron's Spellbooks, Pehkui, Spice of Life: Onion, etc.) are saved on every sync, and restored on join only when `sync_attachments = true` (off by default since 2.2.0: before that version the restore silently did nothing, so turning it on changes what players get back; test it on one server first). `attachment_blacklist` excludes attachments that carry items already synced elsewhere (Curios, Accessories) or a transient state (Revive Me).

Run `/playersync compat` on a live server to see exactly which of these are installed, how each one's data is carried, and whether its sync toggle is enabled. The same report is printed to the log at server start.

Any other mods support is also possible.

## Development Setup

### Database Setup (Docker)

A `docker-compose.yml` file is provided for easily setting up a MariaDB database instance for development testing.

1.  Make sure Docker is installed.
1.  Inside your work directory run:
    ```sh
    docker compose up -d
    ```
    This will download the MariaDB image (if not already present) and start a database container in the background.
1.  Stoppinng the Database
    ```sh
    docker compose down
    ```

**Data Persistence:** The database uses a Docker volume, ensuring your data persists even if you stop and restart the containers.

#### Database Management Tool
The `docker-compose.yml` also includes an [Adminer](https://www.adminer.org/) service, a lightweight database management tool.

* Access Adminer in your web browser at http://localhost:8080.
* Log in using the server with
  - username: `playersync`
  - database: `playersync`
  - password: see [docker-compose.yml](./docker-compose.yml)

For debugging purposes, you can enable `use_legacy_serialization` to have readable database fields. This can cause crashes and unintended side-effects. **Do not enable this on a production server if not absolutely necessary!**


### Running the Mod

The project uses Gradle for building and running. Use the provided Gradle wrapper (`gradlew` for Linux/macOS, `gradlew.bat` for Windows).

1.  Make sure that the MySQL database you configured is running.
1.  Run the Server
    ```sh
    ./gradlew runServer
    ```
    or on Windows:
    ```bat
    .\gradlew.bat runServer
    ```
    This task compiles the mod and starts a dedicated Minecraft server instance with the mod loaded in the `run` directory.
1.  Run the Client
    ```sh
    ./gradlew runClient
    ```
    or on Windows:
    ```bat
    .\gradlew.bat runClient
    ```
