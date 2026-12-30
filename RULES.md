# Project Rules & AI/IDE Instructions

Single source of truth for anyone (human or tooling) working on this repository. Read entirely before changing anything.

## 1. Project Identity

| Field        | Value                                                              |
|--------------|--------------------------------------------------------------------|
| Project      | PlayerSync (Team Arcadia fork)                                     |
| Mod ID       | `playersync`                                                       |
| Package      | `vip.fubuki.playersync`                                            |
| Version      | 2.3.2 (VERSION LOCKED — see §3)                                    |
| Tech stack   | Java 21, NeoForge 21.1.x (Minecraft 1.21.1), Gradle (ModDevGradle) |
| Storage      | MySQL / MariaDB via HikariCP                                       |
| Authors      | mlus (upstream), Team Arcadia / vyrriox (fork maintenance)         |
| License      | GPL-3.0                                                            |
| Dependencies | HikariCP, MySQL Connector/J; soft-deps: Curios, Accessories, Cosmetic Armor Reworked, Sophisticated Backpacks/Storage, Refined Storage 2, ReviveMe, Corpse |

## 2. Git Workflow

- Single branch: `Arcadia-Fix` (default). All work is committed and pushed there; no other branch is kept on the repository. PRs target the upstream repository only when explicitly requested.
- Commit style: `type: short message` (`fix:`, `perf:`, `docs:`, `chore:`, `audit:`). Iterative bugfix campaigns are suffixed `rN` (see git log: `fix: revive-dup r7 — ...`).
- Push directly to `Arcadia-Fix` after build passes. No force-push.
- Pushing ANY tag triggers `build.yml`, which publishes to Modrinth: tag a release only when it is meant to be published.
- NEVER commit: `test-procedures/`, `TEST_PROCEDURE_*.html`, `.claude/`, `CLAUDE.md`, `run/`, `build/`.

## 3. Code Conventions

- **Language**: all code, comments, log messages in English. User-facing docs (README/CHANGELOG) bilingual EN+FR.
- **Version lock**: NEVER bump `mod_version` (gradle.properties), CHANGELOG version headers, or any other version number unless explicitly instructed.
- **Naming**: standard Java (`PascalCase` classes, `camelCase` members). Existing files keep their historical style.
- **SQL**: ONLY the `executePrepared*` / `update` / `executeBatchTransaction` helpers with `?` placeholders for anything carrying data. Plain-string `executeUpdate(String)` is for startup DDL with validated identifiers only. Never reintroduce format-string SQL helpers.
- **Threading model (critical)**: entity reads/writes ONLY on the server main thread; DB I/O ONLY on `VanillaSync.executorService` (or the network thread for `PlayerNegotiationEvent`). The established pattern is snapshot-on-main → write-on-executor (`DeferredPlayerSnapshot.materialize()` runs on BG). Never block the main thread on JDBC — including Brigadier command handlers.
- **What NOT to do**:
  - No behavioral heuristics (HP thresholds, effect signatures) to gate destructive DB actions — explicit signals only (ERROR_LOG 2026-05-20).
  - `@SubscribeEvent(receiveCanceled = true)` is silently non-functional on NeoForge bus 8.x for `ICancellableEvent` — use programmatic `EVENT_BUS.addListener(priority, true, ...)` if canceled events are needed.
  - Any item-clearing DB logic MUST check the `keepInventory` game rule.
  - Never write an "empty" state to DB when the source is uncertain (absent capability ≠ empty data).
  - Always clear-before-restore for stores that merge instead of replace (BackpackStorage, SS contents).
  - A background task that outlives a tick must carry the login session it works for (`joinSessions` token) and re-check it before any visible write; the uuid alone cannot tell a departed or new session apart.
  - Never write `online` without `AND last_server=?`. Periodic writes (core row, curios, mod data, containers) also require `online=1` inside the SQL itself.
  - `player_synced` is stripped at login and means "restored in THIS session"; a session without it never writes.
  - Calling a NeoForge/MC method reflectively: read its body, not just its signature (attachments wrapper bug, ERROR_LOG 2026-10-06). Before relying on an event, check that the loader actually posts it.
  - An uncancelled `LivingDeathEvent` is not a death: Revive Me (`Run_Death_Event_First=true`) posts it for every fall. Decide after the event chain (`server.tell(new TickTask(...))`, then `isDeadOrDying()`); `server.execute` called on the server thread runs inline (ERROR_LOG 2026-11-01).
  - A slot restore (Curios, Accessories) puts stored items back with the slot mod's own validity test and empties the list of stacks that mod rejected from the .dat: the stored copy replaces them (ERROR_LOG 2026-12-20).
  - Recognise a container by its class (`BackpackItem`, `StorageBlockItem`), never by the namespace of its id: another mod can register its own (ERROR_LOG 2026-12-30).
  - Item encoding never throws out of a snapshot: one item must not abort a whole save (`serializeNBT` / `encodeRejectedItem`).
  - Never bring a dead player back by editing the entity (`setHealth`, teleport): run the vanilla respawn (`respawnDeadOnJoin`) so every mod gets its clone and respawn events (ERROR_LOG 2026-12-07).
  - The health, food and effects of a dead or downed player are not player data: `snapshotPlayerData` stores what a respawn gives. Effects that never end (`isEndlessEffect`, including Revive Me's `Integer.MAX_VALUE`) are neither saved nor restored.
  - A lookup that can fail must not return its "absent" value on failure: "no row" lets the restore keep local data (`prefetchStorageContents` throws).
  - `onPlayerLogout` runs at LOWEST on purpose: it saves the state the player leaves with, after other mods' logout handlers (Revive Me force death, dungeon teleports, curios hand-back).

## 4. Project Structure

```
src/main/java/vip/fubuki/playersync/
├── PlayerSync.java          # Mod entry: DB/DDL init, migrations, services startup
├── CommandInit.java         # /playersync admin commands (DB bodies run async on the executor)
├── config/JdbcConfig.java   # All config keys (general / save_triggers / sync_toggles / performance / safety / observability)
├── sync/
│   ├── VanillaSync.java     # CORE: join/logout/death/save pipeline, executors, guards, snapshots
│   ├── SyncPendingGuard.java # Freezes interactions while a restore is pending (pre-restore dup window)
│   └── addons/
│       ├── ModsSupport.java     # Curios + Sophisticated Backpacks/Storage + RS2 save/restore
│       ├── ModCompatSync.java   # Accessories / CosmeticArmor / NeoForge attachments
│       └── CuriosCache.java     # Death-time curios snapshot cache
└── util/
    ├── JDBCsetUp.java       # HikariCP pool + query helpers + batch transactions
    ├── Tables.java          # Table-name prefix resolution (validated)
    ├── SyncLogger.java      # Async file logger (logs/playersync/sync.log, rotated)
    ├── CrashRecovery.java   # JVM shutdown hook + orphaned-flag cleanup at boot
    ├── HeartbeatService.java / PeriodicSaveService.java / PoolStatsReporter.java
    ├── LocalJsonUtil.java   # Map<->string codecs for the legacy storage format
    └── PSThreadPoolFactory.java
docs/                        # Design notes
ERROR_LOG.md                 # MANDATORY reading: every past bug + prevention rule
CHANGELOG.md                 # Bilingual, strict template, most recent on top
```

## 5. Adding a New Feature (Step by Step)

1. Read `ERROR_LOG.md` entirely — check whether a prevention rule constrains your approach.
2. Map which save/restore paths your change touches (join / logout / death / auto-save / periodic / shutdown / emergency-flush) — a guard added to one path usually must exist in all of them.
3. Implement following the threading model (§3). New DB columns/tables/indexes go through idempotent `INFORMATION_SCHEMA`-checked migrations in `PlayerSync.onServerStartingUnchecked`.
4. `.\gradlew.bat compileJava` must pass with no new warnings.
5. Update `CHANGELOG.md` (EN first, FR mirror) — do NOT bump the version.
6. If a bug was found and fixed along the way, log it in `ERROR_LOG.md` with a prevention rule.
7. Commit `type: message` and push to `Arcadia-Fix`.

## 6. Testing Checklist

- [ ] `.\gradlew.bat compileJava` passes
- [ ] Single-server: join (new player + existing), logout, rejoin — data intact
- [ ] Drop item + instant disconnect + reconnect — no dup (ERROR_LOG 2026-04-22)
- [ ] Death with corpse mod + disconnect from ReviveMe fallen state (`dieOnDisconnect` both true and false) — no dup, no loss (r1-r7)
- [ ] `keepInventory=true` death + disconnect — items preserved
- [ ] Get downed by Revive Me, die, close the game on the death screen, log back in: one "died while you were disconnected" kick, then full health and hunger, no slowness, at the respawn point
- [ ] Revive Me with `Run_Death_Event_First=true`: a fall writes no DEATH save in sync.log, a real death writes one; a disconnect while downed then a rejoin shows the corpse position
- [ ] Carry an item with an out-of-range component (e.g. `max_stack_size` 128): logout save completes, `[item-encode]` error names the component
- [ ] Cross-server transfer: backpack / curios / accessories / attachments follow, no dup
- [ ] Stop the server with SIGTERM / Ctrl+C — the graceful save runs once, the emergency flush stays idle
- [ ] `kill -9` the server — no hook runs; at next boot `CrashRecovery` clears the orphan flags; rejoin on a peer works once the heartbeat is stale
- [ ] Join, then disconnect while the join is still waiting for the previous server — no stuck `online=1`, rejoin works anywhere
- [ ] During a slow join (peer still saving) the player cannot toss, pick up, open containers or take damage
- [ ] `/playersync status|info|inventory|orphans` respond without tick stall on a slow DB
- [ ] Non-op in a command block CANNOT run `wipe`/`peerkill`/`cleanup`/`clearorphans`/`resync`
- [ ] sync.log rotates past the configured size

## 7. Environment Setup

```bash
git clone <fork-url> && cd player-sync
docker compose up -d              # MariaDB + Adminer (localhost:3306 / :8080)
scripts/test-db.sh start          # or: throwaway MariaDB on 127.0.0.1:3307, no Docker/root (Linux)
.\gradlew.bat compileJava         # build check
.\gradlew.bat runServer           # dev dedicated server (configure config/playersync-common.toml)
```
- IDE: import as Gradle project, JDK 21. NeoForge sources attach via ModDevGradle automatically.
- Windows note: never edit source files with PS 5.1 `Get-Content`/`Set-Content` — it corrupts UTF-8 and adds a BOM (ERROR_LOG 2026-06-09).

## 8. AI Assistant Instructions

1. Read `ERROR_LOG.md` and this file before any change; its prevention rules override default instincts.
2. Respect the version lock (§3) and the bilingual CHANGELOG template.
3. Never weaken an anti-duplication guard (`last_server` CAS, `pendingLogoutSaves`, `bgLock`, online-flag check, session token, hash-skip invalidation, fallen-state detection, `SyncPendingGuard`) without proving every interleaving safe in BOTH handler orders.
4. Keep the threading model intact: no JDBC on the main thread, no entity access off it.
5. Destructive operations (force-push, mass deletion, DB schema drops) require explicit human confirmation.
6. When fixing mod-interaction bugs, decompile the other mod's actual handlers (`javap -p -c`) instead of guessing its event semantics.
7. Test or compile before claiming success; state explicitly when something could not be verified.
