# PlayerSync — Error Log

Journal des erreurs rencontrées et corrigées. Chaque entrée documente un bug, sa cause racine, son correctif et la règle de prévention à appliquer systématiquement.

---

## [2026-12-30 12:00] — Botania backpacks and chests looked empty on the next server
**Context:** compatibility check of the Arcadia V2 mod list after Botania (Revived) was added. It registers `BackpackItem`, `ChestBlockItem` and `BarrelBlockItem` instances of its own.
**Error:** no error logged. `snapshotBackpackData` and `snapshotSSData` returned nothing for these items; only the UUID travelled with the inventory.
**Root cause:** `isBackpackItem` and `isSophisticatedStorageItem` compared the namespace of the item id with `sophisticatedbackpacks` / `sophisticatedstorage`. The Storage in Motion boats and minecarts hold their storage in a component, so they were skipped for the same reason.
**Fix:** both tests use the class of the item (`BackpackItem`, `StorageBlockItem`); `unwrapMovingStorage` reads the storage carried by a boat or a minecart. A game test registers a backpack under another namespace.
**Prevention:** recognise a container by its class or by the component that holds its UUID, never by its namespace. When a mod is added to the network, look for classes that extend or instantiate the containers PlayerSync knows.

## [2026-12-20 19:30] — A curio refused by its slot came back once more at every login
**Context:** ticket #553: one new `artifacts:crystal_heart` in the inventory at every login. Hundreds of players held one of seven Artifacts charms in the Curios `belt` slot after Reliquified Artifacts moved them from the `curios:belt` tag to `charm`.
**Error:** no error logged. Each login added one copy to the inventory while the slot still held the item.
**Root cause:** Curios loads the .dat curios through `DynamicStackHandler.isItemValid` and queues the refused stacks (`CurioInventory.invalidStacks`), handed to the player at the end of the next tick. `applyCuriosFromData` then cleared the slots and put the stored copy back with `setStackInSlot`, which checks nothing. The .dat copy reached the inventory, the stored one sat in the refused slot, and both were saved at logout. Accessories queues the same way (`AccessoriesHolderImpl.invalidStacks`) for a slot that is gone or smaller, so the stored copy sent to the inventory by `returnUnplacedItem` came with the local one once.
**Fix:** the stored stack goes through `isItemValid` of the functional handler (what Curios' own load uses, cosmetics included) and to `returnUnplacedItem` when refused; after the slots are cleared, `discardPendingStacks` empties the pending list of Curios and Accessories by reflection, with a warning if the field no longer resolves. Covered by the `CuriosRestoreTests` game test (`runGameTestServer`), which fails with either half removed.
**Prevention:** a restore that replaces what another mod loaded must also cancel what that mod queued from the replaced data. Put stored items back with the checks the mod applies on its own load; a raw `setStackInSlot` can leave an item where the mod will pull it out again.

## [2026-12-07 13:30] — Offline death came back at 1 HP, 1 food and a hidden slowness
**Context:** a player reported logging back in after 2 to 3 days next to their bed, with their corpse where they had disconnected, 1 HP, 1 food, slow ever since and no reset of what a death normally resets.
**Error:** no error logged. The player had been downed by Revive Me, died (disconnect while downed, or timer) and never went through the respawn screen.
**Root cause:** three parts. `doPlayerJoin` stood a player who logged in dead back up (teleport to the respawn point, `setHealth(1)`, kick) instead of respawning them, so the entity kept Revive Me's downed state: food forced to 1 and `minecraft:slowness:3` hidden with `Integer.MAX_VALUE` ticks. The dead and downed saves (`writeReviveLogoutClearItemsToDB`, `writeNonItemSnapshotToDB`, periodic saves while downed) stored that health, food and effect. And the "skip infinite effects" filter used `isInfiniteDuration()`, which is `duration == -1` only.
**Fix:** `respawnDeadOnJoin` runs the vanilla respawn (`handleClientCommand(PERFORM_RESPAWN)`) before the kick; `snapshotPlayerData` saves a dead or downed player as a respawn leaves them; `isEndlessEffect` covers both forms on save and restore; a stored health of 0 (row from 2.2.2 or older) no longer overrides the local health and food.
**Prevention:** never bring a dead player back by editing the entity: go through the vanilla respawn so every mod resets its own state. What a transient state of another mod writes on the entity (health, food, effects) is not player data. When a comment says an API covers a case, open the API: `isInfiniteDuration()` did not cover `Integer.MAX_VALUE`.

## [2026-12-07 13:30] — A failed query read as "no row"
**Context:** 2.3.0 audit of the join restore.
**Error:** `prefetchStorageContents` logged the SQL error and returned what it had; the restore then treated every container it had asked for as "no stored row, keep the local contents".
**Root cause:** absence from the result map meant two things: no row, or no answer. The stale local backpack / shulker / disk contents were adopted and saved over the stored ones at the next save.
**Fix:** the method throws; the restore fails and the session ends unsynced through `abortUnsyncedSession`.
**Prevention:** a lookup that can fail must not share its "absent" value with its failure. Same family: `releaseOwnFlag` now leaves the online flag to a logout save that is still pending, and the 15 s wait for that save ends the join instead of restoring.

## [2026-11-01 12:26] — Corpses full of items deleted by Corpse's force despawn
**Context:** players on Server1-3 reported dying with Revive Me, then finding no corpse and no items.
**Error:** no error in any log; the Corpse death file of a forced death (2026-10-30 22:13, Server3) held 35 stacks, the corpse was gone.
**Root cause:** `corpse-server.toml` has `corpse.despawn.force_time = 144000` on all three servers (since 2025-12-05). Corpse discards a corpse even when full once its age passes that value (`CorpseEntity.tick`, age counted while the chunk ticks, saved across visits); the default is `-1` (never). The dropped items then despawn 5 minutes later.
**Fix:** configuration, not code: `force_time = -1` recommended. PlayerSync 2.2.2 also tells a player who died while disconnected where the corpse is.
**Prevention:** when items "vanish with the corpse", read the corpse mod's despawn config against its defaults before touching sync code; check the Corpse death file (`world/deaths/<uuid>/`, kept `death_storage_duration` days) to prove what the corpse held.

## [2026-11-01 12:26] — Every Revive Me fall ran a death save
**Context:** 2.2.2 audit of production sync logs.
**Error:** Server1 logged ~1400 `DEATH` saves for ~380 respawns; "Death-save (non-item) completed" appeared when a player was only downed.
**Root cause:** with `Run_Death_Event_First=true`, Revive Me's `CommonHooksMixin.onLivingDeath` posts `LivingDeathEvent` itself, uncancelled, and turns the death into the fallen state only after every listener ran. The LOW-priority handler assumed "uncancelled = finalized death".
**Fix:** `onPlayerDeath` queues the save with `server.tell(new TickTask(...))` and runs it only if `isDeadOrDying()` is still true after the event chain.
**Prevention:** never treat an uncancelled death event as proof of death; check the entity state once the chain is over. `server.execute` on the server thread runs inline, use `tell`.

## [2026-11-01 12:26] — One unencodable item aborted the whole save
**Context:** Server2, 2026-10-14 00:23, logout of a player carrying an item edited with `max_stack_size=128`.
**Error:** `IllegalStateException: Value must be within range [1;99]: 128` from `ItemStack.save` in `DeferredPlayerSnapshot.materialize`; `LOGOUT FAILED`, nothing written.
**Root cause:** `serializeNBT` let the codec exception escape, so one slot aborted the snapshot, and every save of that player failed for as long as they carried the item.
**Fix:** encode with `ItemStack.CODEC.encode` and, on failure, reset each component whose value does not encode on its own (`encodeRejectedItem`), then the bare item as a last resort.
**Prevention:** a per-item failure must stay per-item on every save path; log it with the item id and the rejected component.

## [2026-11-01 12:26] — Entity region scan found no entity at all
**Context:** looking for corpse entities in `Arcadia_World/entities/*.mca` with a stdlib Python NBT reader.
**Error:** zero entities in 177 regions; first chunk failed with `EOFError`, compression byte 4.
**Root cause:** the world uses LZ4 region compression (type 4), which the Python standard library cannot read; the scanner only handled zlib/gzip.
**Fix:** none needed for the investigation (the death files answered the question); a scanner must decode type 4 or say so.
**Prevention:** check the compression byte and fail loudly on an unknown type instead of skipping chunks; validate any scanner by counting all entity ids first.

---

## [2026-10-14 22:31] — StackOverflowError when a pending player tossed an item with a full inventory
**Context:** Server1 (2.2.0) crashed seven seconds after a player logged in, while the restore was still pending.
**Error:** `java.lang.StackOverflowError: Exception in server tick loop`, cycle `Player.drop` -> `CommonHooks.onPlayerTossEvent` -> `SyncPendingGuard.onToss` -> `Inventory.placeItemBackInInventory` -> `Player.drop`; the shutdown that followed hung and the watchdog killed it.
**Root cause:** `onToss` cancels the toss and hands the stack back with `placeItemBackInInventory`, which drops whatever does not fit through `Player.drop`, firing `ItemTossEvent` again for the same pending player.
**Fix:** 2.2.1 lets the drop made while handing a stack back through (thread-local re-entrance flag), so the overflow lands on the ground.
**Prevention:** A handler of an event must never call code that can fire the same event for the same entity without a re-entrance guard; `placeItemBackInInventory`, `Player.drop` and `ItemHandlerHelper.giveItemToPlayer` all fire `ItemTossEvent` when the inventory is full.

---

## [2026-10-06] — NeoForge attachments never restored (wrapper key)
**Context:** 2.2.0 compatibility audit against the production mod jars.
**Error:** every join logged `Encountered unknown or non-serializable data attachment neoforge:attachments. Skipping.`; Ars Nouveau, Iron's Spells, Apotheosis, Aether attachments never crossed servers although they were saved.
**Root cause:** `AttachmentHolder.deserializeAttachments` reads each top-level key as an attachment id. PlayerSync wrapped the data under `"neoforge:attachments"` (the key `Entity#load` strips before that same call), so NeoForge saw one unknown id.
**Fix:** pass the attachment compound directly. Gated behind the new `sync_attachments` (default false) because enabling it changes what players get back; `attachment_blacklist` drops `curios:inventory`, `accessories:inventory_holder` and `revive_me:fallen_data`, which would otherwise duplicate Curios/Accessories items (notably with a corpse) once the restore works.
**Prevention:** when calling a NeoForge/MC method reflectively, read its body (`javap -c` or the sources jar), not just its signature, and check the log for the "Skipping" line it prints on bad input. A feature that "works" must be verified end to end on a second server.

## [2026-10-06] — PlayerNegotiationEvent is never posted on NeoForge 21.1
**Context:** 2.2.0 performance audit.
**Error:** `doPlayerConnect` never ran, its cache was always empty, and `onPlayerLoggedInKickCheck` ran one to three blocking JDBC queries on the main thread for every login.
**Root cause:** the event class still exists in NeoForge 21.1.137 but nothing constructs it (grep of the merged sources).
**Fix:** the already-online check runs on the join thread (`checkAlreadyOnlineElsewhere`), with `kick_grace_period_ms` and logout-in-progress awareness.
**Prevention:** before relying on an event, grep the loader sources for `new <Event>(` / `post(new <Event>`; a class that compiles is not proof the event fires.

## [2026-10-06] — Join task kept acting for a player who had left
**Context:** 2.2.0 anti-duplication audit.
**Error:** a player leaving while the join polled the previous server got claimed anyway (`online=1, last_server=self` for nobody) and was then refused everywhere as "already online"; the logout's unguarded `online=0` could also clear another server's flag and silence its auto-saves.
**Root cause:** the join task only knew the uuid, which cannot tell "still here", "gone" and "gone and back as a new session" apart; the offline writes had no `last_server` guard.
**Fix:** per-login session token (`joinSessions`) checked in the poll, after the claim (claim released if gone) and before the apply; `markOfflineIfOwned` guards every offline-only write.
**Prevention:** any background task that outlives a tick must carry the session it works for and re-check it before each externally visible write. Never write `online` without `AND last_server=?`.

## [2026-10-06] — Bash heredoc rejected a Python patch script
**Context:** applying multi-line Java edits through `python - <<'EOF'` in the Bash tool.
**Error:** `unexpected EOF while looking for matching ''` although the heredoc delimiter was quoted.
**Root cause:** the tool's command wrapper mis-parses some quote/apostrophe combinations inside long heredocs.
**Fix:** write the patch script to the scratchpad with the Write tool and run `python <file>`.
**Prevention:** for multi-line patches, never inline the script in a heredoc; use a script file.

---

## [2026-08-04] — #238 : duplication de backpack, `getOrCreate` rend « vide » et « inconnu » indiscernables

**Context** : Bug #238 signalé par Darkdiamons. Backpack posé sur une chute avec un coffre en dessous, contenu transféré dans le coffre, backpack repris avant déconnexion → à la reconnexion, le stuff existait dans le coffre ET de nouveau dans le backpack.

**Error** : Duplication silencieuse du contenu d'un conteneur vidé, sans aucune erreur dans les logs.

**Root cause** : `BackpackStorage.getOrCreateBackpackContents(uuid)` est un `computeIfAbsent` (vérifié au bytecode : il insère un `CompoundTag` vide et appelle `setDirty()` quand l'UUID est absent). Le chemin de sauvegarde l'utilisait comme une simple lecture, donc un conteneur jamais chargé sur ce serveur ressortait avec un tag vide — exactement comme un conteneur réellement vidé. Un garde `saveBackpackSnapshots` annulait alors l'écriture dès que la base contenait plus de 50 octets, pour éviter d'écraser des données réelles. Conséquence : la ligne DB gardait l'ancien contenu et la connexion suivante le réinjectait dans un backpack que le joueur avait vidé.

**Fix** : Protocole explicite en trois parties. (1) `StorageOwnership` mémorise les conteneurs dont PlayerSync a réellement appliqué une copie DB pendant la session — seul cas où une entrée locale absente prouve que le conteneur est vide. (2) Sonde réflexive sans création (`peekBackpackContents`, match sur le type de valeur `Map<UUID, CompoundTag>` pour ne jamais viser `accessLogRecords`) ; `ItemContentsStorage` expose déjà `has(UUID)` publiquement. (3) Pierre tombale : un tag vide est écrit délibérément et la restauration suivante efface sa copie locale. Un conteneur non « owned » n'est jamais écrit, donc il ne peut pas non plus écraser des données plus fraîches.

**Prevention** :
- **Ne jamais utiliser un `getOrCreateX()` d'un mod tiers comme une lecture.** Vérifier au bytecode (`javap -p -c`) si c'est un `computeIfAbsent` : il mute l'état ET détruit l'information « absent vs vide ».
- **Une donnée absente et une donnée vide doivent rester distinguables jusqu'à la décision d'écriture.** Un garde du type « ne pas écrire du vide si la DB a des données » masque le symptôme et transforme une perte en duplication.
- **La décision revient au snapshot, pas à l'écrivain.** L'écrivain doit persister exactement ce qu'on lui donne ; toute heuristique côté écriture est aveugle au contexte de session.
- **Toute logique save/restore doit balayer le même ensemble d'items.** L'asymétrie (inventaire seul d'un côté, inventaire + Curios de l'autre) produit exactement la même classe de bug.

---

## [2026-08-04] — Disques Refined Storage 2 vidés : listener de codec no-op

**Context** : Rapport utilisateur — des joueurs changent de serveur avec des disques Refined Storage et « ont tout perdu ».

**Error** : Contenu des disques perdu après un transfert de serveur, souvent au redémarrage suivant du serveur de destination.

**Root cause** : Deux défauts cumulés. (1) `StorageRepositoryImpl.createCodec(Runnable)` reçoit le listener de changement qui sera intégré à chaque stockage décodé — le dépôt lui-même passe `this::markAsChanged`. PlayerSync passait `() -> {}` **et mettait le codec résultant en cache statique**. Chaque disque restauré revenait donc avec un listener mort : RS2 ne marquait plus sa SavedData modifiée quand le joueur utilisait ce disque, la sauvegarde du monde ignorait le fichier, et tout était perdu au redémarrage. (2) L'encodage tournait sur le thread d'écriture en arrière-plan en lisant le `StorageRepository` vivant ; un échec était logué en DEBUG et ignoré, le disque n'atteignant jamais la base.

**Fix** : Seul le `Method` réflexif est mis en cache ; le codec est reconstruit par dépôt avec un listener lié à `markAsChanged()`. L'encodage passe sur le main thread (schéma snapshot-puis-écriture), et un échec d'encodage est logué en erreur avec l'UUID du disque.

**Prevention** :
- **Un `Runnable` / `Consumer` passé à une factory d'un mod tiers est presque toujours un callback vivant.** Ne jamais le remplacer par un no-op « puisqu'on n'en a pas besoin » : décompiler l'appelant d'origine pour voir ce que le mod y met.
- **Ne jamais mettre en cache un objet construit à partir d'un état lié à une instance** (ici un codec portant un listener lié à un dépôt). Cacher le handle de résolution, pas le produit.
- **Un échec de sérialisation sur un chemin de sauvegarde est une erreur, pas un DEBUG.** Perdre silencieusement un conteneur est indiscernable d'un fonctionnement normal côté joueur.

---

## [2026-06-09] — Corruption UTF-8 d'un fichier source via PowerShell 5.1 Get-Content/Set-Content

**Context** : Suppression d'un bloc de lignes (méthode morte `store()`) dans `VanillaSync.java` via un one-liner PowerShell `Get-Content` + slicing + `Set-Content -Encoding utf8`.

**Error** : 171 occurrences de mojibake (`→` devenu `â†'`, `§` devenu `Â§`, accents cassés) + BOM UTF-8 ajouté en tête de fichier (javac refuse le BOM : `illegal character: '﻿'`).

**Root cause** : Sous Windows PowerShell 5.1, `Get-Content` sans `-Encoding` lit avec la codepage ANSI système (Windows-1252) — les octets UTF-8 multi-octets sont décodés en caractères CP1252 puis `Set-Content -Encoding utf8` les réencode en UTF-8 → mojibake. De plus `-Encoding utf8` en PS 5.1 écrit TOUJOURS un BOM.

**Fix** : Inversion déterministe via .NET : `ReadAllText(path, UTF8)` (consomme le BOM) → `GetEncoding(1252).GetBytes(text)` → `UTF8.GetString(bytes)` → `WriteAllText(path, fixed, new UTF8Encoding(false))`. Réversible sans perte car le codec .NET windows-1252 fait un round-trip best-fit des octets de contrôle.

**Prevention** :
- **NE JAMAIS éditer un fichier source UTF-8 avec Get-Content/Set-Content en PowerShell 5.1.** Utiliser les outils d'édition dédiés, ou `[System.IO.File]::ReadAllText/WriteAllText` avec `System.Text.UTF8Encoding($false)` explicite.
- **Après toute manipulation de fichier par script, vérifier** : (a) absence de BOM (`ReadAllBytes`[0..2] ≠ 239,187,191), (b) absence de mojibake (`grep 'â€|â†|Ã©|Â§'`), (c) taille du `git diff --stat` cohérente avec l'édit attendu.

---

## [2026-05-21 — r6 incomplete: ReviveMe dieOnDisconnect force-deaths the player at logout

**Context** : Après r6, le user rapporte que la dup revient. Scénario : joueur tombe → fallen → déco → reco → cadavre au sol + stuff dans l'inventaire = dup.

**Error** : r6 (skip apply au join si fallen) ne se déclenchait pas — au reconnect le joueur n'était PAS fallen.

**Root cause** (décompilation `revive_me-1.21.1-5.7.14.jar` `CapabilityEvents` + `corpse-neoforge-1.21.1-1.1.13.jar` `DeathEvents`) :
- `CapabilityEvents.onLogout(PlayerLoggedOutEvent)` de ReviveMe : si le joueur est fallen → `pauseTimerOnLogout()` + `removeAllEffects()` + **si `ReviveMeConfig.dieOnDisconnect` == true → `FallenData.forceDeath()`**.
- `forceDeath()` applique des dégâts létaux → `LivingDeathEvent` → `LivingDropsEvent`.
- Mod Corpse : `DeathEvents.playerDeath(LivingDropsEvent)` → crée le cadavre via `DeathManager.addDeath()`. (Le hook `LivingDeathEvent` ne fait que `Death.fromPlayer` — le cadavre est créé sur `LivingDropsEvent`.) Les compats `corpsecurioscompat` + `cosmeticcorpsecompat` y mettent curios + cosmétiques.
- Donc avec `dieOnDisconnect=true`, le joueur est FORCE-TUÉ à la déconnexion. Au reconnect il n'est plus fallen → le skip-apply r6 ne fire pas → `doPlayerJoin` restaure l'inventaire DB → dup avec le cadavre.
- `onLogout` de ReviveMe et `onPlayerLogout` de PlayerSync sont tous deux en priorité NORMAL → ordre indéfini. Si PlayerSync passe en premier, il sauve l'inventaire pré-mort complet en DB avant le `forceDeath`.

**Fix (r7)** :
- `onPlayerLogout` : nouvelle branche AVANT le save normal — si `isReviveMeFallen(player) || player.isDeadOrDying()` (détection exacte via `FallenData`) ET `keepInventory` OFF → `handleFallenLogout`.
- `handleFallenLogout` + `writeReviveLogoutClearItemsToDB` : vide TOUTES les colonnes d'items en DB (inventory/armor/left_hand/cursors + curios + accessories + cosmeticarmor), sauve la progression non-item, online=0. Marche quel que soit l'ordre des handlers : si PlayerSync passe avant ReviveMe → joueur fallen détecté → clear ; si après → joueur dead détecté → clear.
- Garde `keepInventory` : si la game rule est ON, la mort ne drop rien et ne forme pas de cadavre → on NE clear PAS (ça détruirait les items) → save normal.
- Le skip-apply côté-join de r6 est conservé pour le cas `dieOnDisconnect=false` (joueur se reco encore fallen → garde son `.dat`).

**Prevention** :
- **Décompiler le handler logout/login du mod, pas seulement son state**. r6 avait la bonne détection (`isFallen()`) mais ratait que ReviveMe FORCE la mort au logout — il fallait lire `CapabilityEvents.onLogout` en entier.
- **Quand deux mods hookent le même event à priorité égale (NORMAL), l'ordre est indéfini**. Une correction qui dépend de "qui passe en premier" est cassée. La solution doit être correcte dans les DEUX ordres → ici, détecter `fallen OR dead` couvre PlayerSync-avant (fallen) ET PlayerSync-après (dead).
- **Toujours garder la game rule `keepInventory` en tête** pour toute logique qui vide des items en DB.

---

## [2026-05-20 22:30] — r2-r5 wrong approach: revive dup needs JOIN-side fix + exact ReviveMe state, not logout heuristics

**Context** : Après r5, le user clarifie le scénario exact : un joueur tombe de haut, ReviveMe le met en état "fallen" (mort-mais-encore-en-vie). Il se déconnecte PENDANT cette phase. Au reconnect → cadavre au sol avec son stuff + stuff dans son inventaire = duplication.

**Error** : r2-r5 corrigeaient au mauvais endroit (côté logout) avec des heuristiques peu fiables. Soit ça ratait l'état fallen (dup), soit ça false-positivait (perte d'inventaire).

**Root cause** (identifiée en décompilant `revive_me-1.21.1-5.7.14.jar` via `javap`) :
- ReviveMe maintient un joueur downed dans un état "fallen" via la classe `invoker54.reviveme.common.capability.FallenData`, un AttachmentType NeoForge enregistré `revive_me:fallen_data`.
- `FallenData` expose `public static FallenData get(LivingEntity)` + `public boolean isFallen()`.
- ReviveMe `pauseTimerOnLogout()` au logout, `resumeFallTimer()` au reconnect.
- La VRAIE séquence de dup : joueur fallen se déco → `.dat` sauvé avec inventaire complet + attachment fallen. PlayerSync sauve aussi en DB. Reconnect → ReviveMe reprend le timer → la mort se finalise → corpse mod capture l'inventaire dans un cadavre. MAIS `doPlayerJoin` restaure l'inventaire DB **APRÈS** que le cadavre soit formé (race : doPlayerJoin est async + `server.execute()` différé) → le joueur a l'inventaire restauré + le cadavre a une copie = DUP.

**Fix (r6 — refonte complète de l'approche)** :
- Nouveau `isReviveMeFallen(Player)` : détection EXACTE par réflexion — `Class.forName("invoker54.reviveme.common.capability.FallenData").getMethod("get", LivingEntity.class).invoke(null, player)` puis `.isFallen()`. Zéro heuristique, zéro false positive. Le joueur est fallen si et seulement si ReviveMe le dit.
- `doPlayerJoin` : dans le bloc apply (`server.execute`), AVANT le `clearContent()` + restore, si `isReviveMeFallen(player) || player.isDeadOrDying()` → **skip tout l'apply**. Le `.dat` vanilla reste la source unique de vérité pour l'inventaire pendant la phase transitoire. Le `|| isDeadOrDying()` couvre la race où la mort se finalise pendant le délai async du join.
- Suppression COMPLÈTE de toute la machinerie r2-r5 côté logout : `deathCanceledRecently`, `onPlayerDeathAttempt`, `onPlayerHeal`, `handleReviveCanceledLogout`, `writeReviveLogoutClearItemsToDB`, le clear de tracking dans l'auto-save, le clear dans `onPlayerRespawn`/`removePlayerLock`. `onPlayerLogout` revient à la baseline pré-r2 (save normal).
- Résultat : revive réussi → joueur garde son `.dat` → prochaine save normale capture l'état. Mort finalisée → cadavre prend l'inventaire `.dat`, joueur respawn vide → `onPlayerRespawn` sauve vide en DB. Pas de dup, pas de perte.

**Prevention** :
- **Pour un état spécifique à un mod, détecter via l'API/state EXACT de ce mod (réflexion sur sa capability/attachment), JAMAIS via heuristique**. Décompiler le jar du mod (`javap -p -c`) pour trouver le bon hook. 5 itérations d'heuristiques ratées vs 1 détection exacte qui marche.
- **Corriger au bon endroit dans le pipeline**. La dup venait de `doPlayerJoin` qui restaurait trop tard (après formation du cadavre). Corriger côté logout (r2-r5) ne pouvait jamais marcher proprement — le problème était le RESTORE, pas le SAVE.
- **Quand un état est transitoire et géré par un autre mod (downed/fallen), s'écarter complètement** : laisser le `.dat` vanilla gérer, ne pas imposer la DB. PlayerSync reprend la main quand l'état transitoire est résolu.
- **Décompiler tôt**. J'aurais dû décompiler ReviveMe dès r1 au lieu de supposer "ReviveMe annule LivingDeathEvent". Le jar était disponible sur le système (`Desktop/serverpack/mods/`).

---

## [2026-05-20 21:15] — r4 fix caused false positive: inventory disappears 10 min after death + reco

**Context** : User signale qu'un joueur, après être mort puis revived, et avoir joué 10 minutes, a perdu son inventaire à une déco/reco normale. Le dup principal (r4) est bien corrigé mais introduction d'un false-positive sur les déconnexions légitimes post-revive.

**Error** : `handleReviveCanceledLogout` se déclenche pour un joueur qui n'est PAS en état revive-pending au moment du logout, clearant son inventaire DB → à la reconnexion l'inventaire est vide.

**Root cause** : Deux chemins de false-positive dans r4 :

1. **L'heuristique `infiniteEffects + HP < 50%`** était trop large. Beaucoup de mods modernes appliquent des effets infinite-duration sur le joueur en jeu normal :
   - The Aether : effets racial / vol persistants
   - Apotheosis : affixes qui grantent des effets permanents
   - Iron's Spellbooks : marqueurs de spell appris / mana auras
   - Ars Nouveau : auras de mana
   Combiné à un HP < 50% (combat normal, faim, fall damage léger), l'heuristique fire à tort.

2. **TTL trop court (2 min)**. Si `onPlayerHeal` ne fire pas (revive mod utilise `setHealth()` direct au lieu de `heal()`), le tracking reste actif. Mais après 2 min, le TTL le rend inerte → `trackedCancel` retourne false au logout. Hmm wait, ça ne cause pas le bug r4 ici... mais peut-être que le joueur est resté en revive interface pendant 10 min, et le TTL expirait, MAIS l'heuristique firait quand même → fix path déclenché → DB cleared → à la reconnexion inventaire vide.

**Fix** :
- **Suppression complète de l'heuristique**. La détection se fait UNIQUEMENT via le tracking de `LivingDeathEvent` à priorité HIGHEST (qui capture déjà tous les événements de mort).
- **Check HP au logout durci** à `HP ≤ 1.0 absolu OU isDeadOrDying()`. Plus de seuil ratio. Les mods de revive clamp typiquement le joueur downed à exactement 1 HP (demi-cœur) — ce check le détecte. Un joueur revived avec HP > 1 (même 1.5 ou 2) n'est plus considéré downed.
- **Seuil `onPlayerHeal` baissé** à `HP > 1.0` (au lieu de `≥80% maxHealth`). N'importe quel heal qui amène le HP au-dessus de 1 HP clear le tracking. Couvre les mods de revive qui partiel-heal à 5 HP, 10 HP, etc.
- **Clear explicite dans la boucle auto-save** : toutes les 5 minutes, pour chaque joueur eligible (alive + synced + HP > 1.0), on clear `deathCanceledRecently`. Couvre le cas où `LivingHealEvent` ne fire pas (revive mod utilise `setHealth()` direct).
- **TTL étendu à 1 heure** (au lieu de 2 min) en filet de sécurité pour les rares cas où aucun clear explicite ne fire (joueur reste en revive interface > 5 min sans heal event).

Multi-layered defense : (a) HIGHEST hook capture tous les événements de mort, (b) onPlayerHeal clear sur heal, (c) onPlayerRespawn clear sur respawn, (d) auto-save clear sur eligibility + HP haut, (e) removePlayerLock clear sur fin de session, (f) TTL 1h en backup, (g) check HP strict au logout.

**Prevention** :
- **Ne JAMAIS faire confiance à une heuristique "comportementale" en code de sync de données**. Les signaux comme `infiniteEffects` ou `low HP` ont trop de mods qui peuvent les produire en gameplay normal. N'utiliser que des signaux EXPLICITES (events spécifiques) pour déclencher une action destructive comme clearer une row DB.
- **Pour une détection d'état transitoire avec TTL, multi-coucher les chemins de cleanup**. Au minimum : event-based (heal, respawn), state-based (alive + healthy), session-based (logout/lock-remove), et TTL-based. Si une seule couche échoue (revive mod utilise setHealth → pas de heal event), les autres compensent.
- **Pour les seuils HP**, préférer les valeurs ABSOLUES aux ratios. Les ratios de maxHealth donnent des seuils trop variables (4 HP / 20 max ≠ 4 HP / 40 max si maxHealth changée par mod). Un seuil absolu (HP > 1.0) est plus prévisible et matche les conventions de mods de revive (clamp à exactement 1 HP).

---

## [2026-05-20 20:30] — r3 fixed main inv but mod slots (curios / accessories / cosmetic armor) still dup

**Context** : User a testé r3 (commit `b34cd3a`). Inventaire principal / armure / main secondaire / curseur ne dupliquent plus. Mais les slots Curios, slots Accessories (utilisés par The Aether), et Cosmetic Armor Reworked dupliquent encore.

**Error** : Duplication partielle — seulement sur les slots de mods, pas les slots vanilla.

**Root cause** : `writeReviveLogoutClearItemsToDB` ne mettait à jour QUE la row `player_data`. Les items de mods sont dans des tables séparées :
- Curios → table `curios` (colonne `curios_item`), keyed par player UUID
- Accessories → table `mod_player_data` avec `mod_id='accessories'`
- Cosmetic Armor → table `mod_player_data` avec `mod_id='cosmeticarmor'`

Au moment où le corpse mod capture les items dropped post-finalize, il capture aussi les curios/accessories/cosmétiques via leur compat respectif. La DB gardait l'ancienne copie de ces items → au rejoin, restored + corpse contient = dup.

**Fix** : Extension de `writeReviveLogoutClearItemsToDB` pour clear aussi :
- `UPDATE curios SET curios_item='{}' WHERE uuid=?`
- `UPDATE mod_player_data SET data_value='{}' WHERE uuid=? AND mod_id='accessories'`
- `UPDATE mod_player_data SET data_value='{}' WHERE uuid=? AND mod_id='cosmeticarmor'`

Les fonctions `applyCuriosFromData` / `applyAccessoriesFromData` / `applyCosmeticArmorFromData` détectent toutes `data == null || data.length() <= 2` et skip la restauration (les slots restent vides après le clear initial). `{}` (length 2) déclenche ce skip-path.

Tous les clears sont dans le même `executeBatchTransaction` que l'UPDATE core, donc atomiquement guardés par `last_server` pour la safety cross-server.

**MUST PRESERVE** :
- `mod_player_data` avec `mod_id='neoforge_attachments'` — contient la progression par joueur (Aether AETHER_PLAYER : portails / dards / timer de vol / life shards ; Apotheosis WORLD_TIER ; Apothic Attributes AUX_DMG_TRACKER ; Ars Nouveau mana ; Iron's Spellbooks mana ; etc.). Ce ne sont PAS des items et ils ne droppent PAS sur la mort. Clear → destruction de progression.
- `backpack_data`, `sophisticatedstorage_data`, RS2 data — keyed par ITEM UUID, pas par player UUID. Le backpack/shulker drop dans le corpse avec son UUID propre, et la data suit l'item au retrieval. Pas de dup.
- `enderchest` — ne drop pas en vanilla, ne forme pas de cadavre.

**Prevention** :
- **Pour tout fix de duplication d'items, TOUJOURS auditer TOUTES les tables qui stockent des items**, pas juste celle qu'on suspecte. PlayerSync utilise au moins 5 tables différentes pour des items (player_data, curios, mod_player_data, backpack_data, et SS/RS2 sont dans modPlayerData ou backpack_data selon le mod).
- **Distinguer items-keyed-par-player vs items-keyed-par-UUID-d'item** : seuls les premiers ont besoin d'être cleared (les seconds suivent leur item physique).
- **Distinguer items vs progression** dans `mod_player_data` par `mod_id` : clear items, préserver progression.

---

## [2026-05-20 19:45] — r2 fix still leaks: revive mods may prevent death without canceling LivingDeathEvent

**Context** : User a testé le fix r2 (commit `8e945a8`) → bug toujours présent. Duplication reproductible. Le tracking via le listener programmatique LOWEST + receiveCanceled=true ne fire pas, et l'heuristique (infinite effects + HP < 50%) ne fire pas non plus.

**Error** : Ni le tracking ni l'heuristique ne détectaient l'état "revive me interface".

**Root cause** : Deux failles dans r2 :
1. **Le listener programmatique LOWEST avec receiveCanceled=true ne fire que si LivingDeathEvent est ANNULÉ**. Mais certains mods de revive empêchent la mort SANS annuler `LivingDeathEvent` — ils annulent `LivingDamageEvent` plus tôt dans le pipeline, OU utilisent un Mixin sur `LivingEntity.die()` ou `LivingEntity.actuallyHurt()`. Dans ces cas, `LivingDeathEvent` ne fire JAMAIS, donc notre listener n'a rien à voir, et le tracking reste vide.
2. **L'heuristique (infinite-duration effects + HP < 50%) est trop restrictive**. Le mod de revive utilisé par le user n'applique peut-être pas d'effet infinite-duration, OU clamp HP à une valeur ≥ 50% du max, OU les deux. L'heuristique ne fire pas → fall-through au save normal → duplication.

**Fix** :
- **Hook à priorité HIGHEST** : nouveau `@SubscribeEvent(priority = HIGHEST) onPlayerDeathAttempt(LivingDeathEvent)`. À priorité HIGHEST, AUCUN autre handler n'a encore eu la chance d'annuler l'event. `event.isCanceled()` est toujours `false` au moment où on tourne. Le dispatcher délivre TOUJOURS l'event à notre handler. → On capture TOUTE tentative de mort, qu'elle soit ensuite annulée ou non.
- **Suppression du listener programmatique LOWEST** (devenu redondant).
- **Suppression de la branche `if (event.isCanceled())` morte dans `onPlayerDeath` LOW** (le dispatcher la skip déjà — code mort).
- **Nouveau hook `LivingHealEvent`** : si le joueur est soigné à ≥80% de maxHealth, clear le tracking. Couvre le cas "revived avec succès et continue à jouer" pour éviter de clear l'inventaire DB lors d'une déconnexion normale plus tard.
- **Conservation de l'heuristique en filet de sécurité** pour les mods qui empêchent la mort sans firer `LivingDeathEvent` du tout (cancel `LivingDamageEvent` / Mixin pur).

**Prevention** :
- **Pour détecter une cancellation d'event, hooker à HIGHEST priority** (avant tout cancel) plutôt qu'à LOWEST + `receiveCanceled=true`. Plus simple, plus robuste, marche pour tous les types de mods (priority-based, Mixin-based, alternative-event-based).
- **Ne jamais reposer sur un seul signal pour un fix critique de duplication**. Avoir au moins (a) un event-based primary + (b) un state-based fallback (heuristique sur health/effects/etc.).
- **Le check de `event.isCanceled()` dans un handler `@SubscribeEvent` est presque toujours du code mort** dans NeoForge bus 8.x. Le dispatcher skip les events annulés automatiquement. Soit on n'a pas besoin du check (le handler ne fire jamais sur cancel), soit on doit utiliser `addListener(priority, true, ...)` programmatique pour recevoir les cancels.

---

## [2026-05-20 18:30] — r1 fix non-effective: @SubscribeEvent(receiveCanceled=true) ignored by NeoForge bus 8.x

**Context** : User a testé le fix r1 (commit `39aee07`) → bug toujours présent, duplication identique. Le tracking via `deathCanceledRecently` ne fonctionnait pas.

**Error** : `@SubscribeEvent(priority = LOW, receiveCanceled = true)` ne livrait JAMAIS les événements annulés au handler annoté.

**Root cause** : Lecture du source de `net.neoforged:bus:8.0.1` (jar dans `~/.gradle/caches`) :
- `SubscribeEventListener.invoke()` (line 47-49) :
  ```java
  if (!((ICancellableEvent) event).isCanceled()) {
      handler.invoke(event);
  }
  ```
  Le dispatcher skip TOUJOURS les événements annulés pour les `ICancellableEvent`, **sans consulter le flag `receiveCanceled` de l'annotation**.
- Le constructeur `SubscribeEventListener(target, method)` lit `subInfo = method.getAnnotation(SubscribeEvent.class)` mais n'utilise que `subInfo.priority()` — jamais `subInfo.receiveCanceled()`.
- `ListenerList.canUnwrapListeners = !ICancellableEvent.class.isAssignableFrom(eventClass)` → pour les événements cancellables, on ne peut PAS unwrap le check de cancellation.
- Seul `EventBus.addListener(priority, receiveCanceled, eventType, consumer)` programmatique respecte le flag via `passNotGenericFilter(receiveCanceled)`.

**Fix** :
- Le handler annoté `@SubscribeEvent(priority = LOW)` reste pour les morts non-annulées (real death path).
- Ajout de `VanillaSync.register()` qui enregistre programmatiquement un listener sur `LivingDeathEvent` avec `NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingDeathEvent.class, VanillaSync::onCanceledLivingDeath)`. Ce listener REÇOIT les événements annulés et alimente `deathCanceledRecently`.
- Ajout d'une **heuristique fallback** dans `onPlayerLogout` : si le joueur a au moins un MobEffect `isInfiniteDuration() == true` ET HP < 50% du max → traiter comme downed-state. Couvre les mods de revive qui empêchent la mort via cancel de `LivingDamageEvent` ou Mixin (cas où aucun `LivingDeathEvent` n'est annulé du tout).
- Logging diagnostique `[revive-track]` au moment du cancel et `[revive-detect]` au logout (montre quel signal a déclenché : `trackedCancel=true/false`, `heuristic=true/false`, HP ratio, keepInventory).

**Prevention** :
- **NeoForge bus 8.x : `@SubscribeEvent(receiveCanceled = true)` est SILENCIEUSEMENT NON-FONCTIONNEL pour les ICancellableEvent**. Toujours utiliser `EVENT_BUS.addListener(priority, true, eventType, consumer)` programmatique pour les listeners qui doivent recevoir des événements annulés. Documenter dans le code chaque fois qu'un listener doit être programmatique pour cette raison.
- **Toujours vérifier l'API d'un event bus en allant lire le source du dispatcher** (`SubscribeEventListener`, `EventBus.addListener`, `ListenerList.unwrapListeners`) plutôt que de se fier aux comments existants — ceux du code initial PlayerSync disaient "`priority=LOW + skip canceled events defends against mods like Revive Me`" mais cette logique était fausse car le handler ne fire jamais en premier lieu.
- **Pour les fixes critiques de duplication, toujours implémenter au moins deux détections indépendantes** (event-based + heuristic). Une seule détection qui échoue silencieusement = bug persistant en production.

---

## [2026-05-20 14:00] — Item duplication on death + disconnect from revive interface + reconnect

**Context** : Un joueur meurt, le mod Revive Me (ou Hardcore Revival / Corail Tombstone) affiche son interface "downed/revive" en annulant `LivingDeathEvent`. Le joueur se déconnecte depuis cette interface. À la reconnexion : il respawn avec son inventaire complet ET un cadavre/gravestone au point de mort contient également l'inventaire complet — duplication intégrale.

**Error** : Duplication reproductible 100% avec ReviveMe + un mod corpse/gravestone.

**Root cause** :
1. `@SubscribeEvent` de NeoForge a `receiveCanceled = false` par défaut → un handler n'est PAS appelé pour un événement annulé sauf opt-in explicite.
2. `onPlayerDeath` était `@SubscribeEvent(priority = LOW)` (sans `receiveCanceled = true`) → quand ReviveMe annule `LivingDeathEvent` en NORMAL/HIGH, le handler PlayerSync est SAUTÉ. Le check `if (event.isCanceled()) return;` était donc dead code.
3. PlayerSync n'avait aucune trace de l'état "downed" du joueur. À la déconnexion, `onPlayerLogout` exécutait son chemin normal de save : snapshot capturait l'inventaire COMPLET (encore sur le joueur, car ReviveMe n'avait pas drop les items), écriture en DB.
4. Post-déconnexion : le timer revive expirait, la mort se finalisait, les items tombaient au sol, le mod corpse/gravestone créait un corps avec l'inventaire complet.
5. Reconnexion : `doPlayerJoin` restaurait l'inventaire depuis DB (complet) + le cadavre dans le monde contenait l'inventaire complet → 2× items.

**Fix** :
- `onPlayerDeath` annoté `@SubscribeEvent(priority = LOW, receiveCanceled = true)` → le handler reçoit maintenant les événements annulés.
- Branche `if (event.isCanceled())` ajoute le joueur à `deathCanceledRecently` (ConcurrentHashMap uuid → timestamp, TTL 2 min).
- `onPlayerLogout` consulte `deathCanceledRecently` AVANT le chemin normal de save. Si entrée récente :
  - Si `keepInventory=ON` : fall-through au chemin normal (pas de drop, pas de corpse, pas de dup risque).
  - Si `keepInventory=OFF` : appelle `handleReviveCanceledLogout` qui persiste la progression (xp / effects / score / food / health / advancements) MAIS écrit explicitement des valeurs vides (`{}` / `B64:e30=`) dans `inventory` / `armor` / `left_hand` / `cursors`. `online=0` et `logout_started_at=NULL` set atomiquement dans le même UPDATE.
- Nouvelle méthode `writeReviveLogoutClearItemsToDB` bypasse le guard `refuse_empty_inventory_write` (l'écriture vide est INTENTIONNELLE ici).
- Tracking auto-nettoyé : `PlayerRespawnEvent` (joueur ressuscité) + `removePlayerLock` (nettoyage de session) + TTL 2 min.
- `lastWrittenSnapshotHash.remove(uuid)` dans la BG task pour qu'une auto-save pending ne puisse pas ressusciter l'inventaire effacé via le skip de hash.

**Prevention** :
- **TOUJOURS spécifier `receiveCanceled = true` sur un handler qui doit fonctionner après cancellation**. Le check `if (event.isCanceled())` ne suffit pas si NeoForge n'appelle même pas le handler.
- **NE JAMAIS faire confiance à un comment qui dit "we run after cancel and check isCanceled"** sans vérifier les flags d'annotation. La sémantique NeoForge des handlers d'événements annulés est opt-in.
- **Tout chemin de save qui s'exécute pendant un état transitoire (downed, mort-pas-encore-finalisée, respawn-pas-encore-validé) DOIT vérifier la game rule `keepInventory`** avant de décider quoi écrire en DB — un blanket-clear casse le cas où les items doivent rester sur le joueur.

---

## [2026-04-22 02:54] — Item duplication on drop + quick disconnect + reconnect

**Context** : Un joueur drop un item au sol, se déconnecte très rapidement, puis se reconnecte → l'item est présent deux fois (en inventory restauré + encore au sol).

**Error** : Duplication systématique reproductible en production.

**Root cause** : Race condition entre `onPlayerSaveToFile` background task (auto-save périodique) et `onPlayerLogout` background task.
1. `SaveToFile` capture un snapshot sur main thread AVANT le drop (item encore en inventory) → task async soumise.
2. Le joueur drop l'item → inventory vide, ItemEntity dans le monde.
3. Le joueur disconnect → logout capture un snapshot FRESH (sans item), soumet le write.
4. Les deux BG tasks s'exécutent en parallèle. Si la task auto-save (qui portait une snapshot STALE avec l'item) commit APRÈS la task logout (qui portait FRESH sans l'item), la DB finit en STALE.
5. Reconnexion → inventory restauré avec l'item + ItemEntity toujours au sol → 2 copies.

**Fix** (commit `bea5f80`) : Triple guard dans l'auto-save BG task :
- Early skip si `pendingLogoutSaves.containsKey(uuid)` avant tryLock.
- Re-check sous lock après tryLock (race window fermée).
- `SELECT online FROM player_data WHERE uuid=?` — skip si online=0 (logout a committé).

Logout BG task acquiert maintenant `bgLock.lock()` (blocking) pour sérialiser proprement avec les auto-save BG qui utilisent `tryLock`. `removePlayerLock` réordonné avant `bgLock.unlock()` pour que les auto-save BG qui wake après unlock voient `containsKey=false` et skip.

**Prevention** : **JAMAIS de BG task qui modifie la DB sans un guard `online=0` + `pendingLogoutSaves` check**. Si deux paths peuvent écrire le même row, ils DOIVENT partager un lock blocking OU le path "fresh" doit être détectable via DB state (online flag, version column).

---

## [2026-04-22 03:15] — Backpack duplication on cross-server transfer

**Context** : Un joueur utilise un backpack Sophisticated Backpacks sur Server A, change de serveur, et constate que le contenu du backpack est dupliqué.

**Error** : Duplication systématique d'items dans les backpacks et shulkers Sophisticated Storage lors de transferts cross-server ou reconnexions.

**Root cause** : `BackpackStorage.setBackpackContents()` et `ItemContentsStorage.setStorageContents()` en amont sont des **merges shallow**, pas des replaces. Quand le restore applique le snapshot sauvegardé, il MERGE avec les contents existants en mémoire (SavedData persistée sur disk localement ou vue ouverte par un autre joueur). Les sous-tags "items" survivent → duplication.

**Fix** (commit `c84f920`) :
- Backpack : appel `store.removeBackpackContents(uuid)` EXPLICITE avant `setBackpackContents`. Si l'API throw (absent dans certaines versions), fallback reflection qui parcourt les champs `Map` de `BackpackStorage` et remove l'entrée directement.
- SS : nouveau helper `clearSSStorageContents` qui tente `removeStorageContents(UUID)` via reflection, puis fallback reflection sur champs Map. `setDirty()` appelé pour forcer le flush.
- Les deux paths passent maintenant une **copie défensive** (`nbt.copy()`) à l'upstream setter, jamais la référence partagée.

**Prevention** :
- **Toujours clear avant restore pour toute structure qui merge au lieu de replace** (backpack, SS, RS2 disks).
- **Toujours passer une copie défensive** d'un CompoundTag à un setter qui peut la stocker en interne.
- **Logger `clear_via=api/reflection`** pour diagnostiquer les régressions upstream.

---

## [2026-04-22 03:20] — Cross-server saves can overwrite claimed data

**Context** : Deux serveurs sauvent un même joueur simultanément (edge case lors de changements de serveurs rapides).

**Error** : Les données de l'un écrasent silencieusement les données de l'autre. Backpack/SS/RS2 perdus.

**Root cause** : `writeSnapshotToDB` retournait `void`. Même si son guard `last_server=?` bloquait le write du core player_data (rows affected = 0), les appels downstream `saveBackpackSnapshots` / `saveSSSnapshots` / `saveRS2DisksByLevel` s'exécutaient INCONDITIONNELLEMENT et écrasaient `backpack_data` (qui n'a pas de guard propre — keyé par storage UUID, pas player UUID).

**Fix** (commit `c84f920`) : `writeSnapshotToDB` retourne maintenant `boolean`. Les 5 callers (logout, shutdown, auto-save SaveToFile, staggered auto-save, death-save) vérifient le retour et **short-circuitent** les writes downstream si le core a été blocké.

**Prevention** : **Une fonction qui a un guard silencieux DOIT signaler son résultat au caller**. Ne jamais supposer que les writes downstream sont implicitement protégés par un guard en amont — vérifier explicitement.

---

## [2026-04-22 03:25] — 30s delay on player join (RACE timeout 60/60)

**Context** : À chaque connexion, log flood `Waiting for server X to finish saving (attempt 60/60)` et le joueur attend 30s avant de récupérer ses données.

**Error** : Poll timeout systématique sur des server_ids qui n'existent plus ou sur un server_id=0.

**Root cause** :
- Le poll `doPlayerJoin` attend que l'autre serveur clear `online=0`. Si l'autre serveur a crashé sans le faire (pas de shutdown hook), le poll attend jusqu'à épuisement des 60 tentatives.
- `server_id=0` est une ligne orpheline héritée d'une écriture legacy (avant que le default `Random().nextInt(1, MAX-1)` soit appliqué).

**Fix** (commit `c84f920`) :
- Nouvelle méthode `isPeerServerStale(peerId, staleMs)` qui check `server_info.last_update`. Si l'heartbeat est vieux de >60s OU si `peerId == 0`, le poll considère le serveur comme zombie et force-clear `online=0`.
- Poll max passé de 60 à 120 tentatives (60s total) pour couvrir les shutdowns lents.
- Phase 3 : `HeartbeatService` tick toutes les 10s → permet aux peers de détecter les zombies.
- Phase 3 : `CrashRecovery.clearOrphanedOnlineFlags()` au boot → nettoie les rows stuck à online=1 après un crash ungracieux.

**Prevention** : **Tout état "en cours" en DB doit avoir un heartbeat OU un timeout**. Un flag `online=1` sans heartbeat est un bug en attendant de se produire (le process qui l'a set peut crasher).

---

## [2026-04-22 03:30] — StoreCurios NPE / data wipe on dead player

**Context** : Un joueur meurt puis se déconnecte rapidement. Son curios sont vidés de la DB.

**Error** : Méthode legacy `StoreCurios` écrivait un flatMap vide quand `CuriosApi.getCuriosInventory(player)` retournait un `Optional.empty()` (capability détachée après death).

**Root cause** : La méthode utilisait `handlerOpt.ifPresent(...)` mais fallait au `REPLACE INTO` même si le flatMap était vide → wipe DB data pour un joueur mort.

**Fix** (commit `c84f920`) : Early return avec log `WARN [store-curios] handler unavailable for UUID — skipping write to avoid wiping DB data` si `handlerOpt.isEmpty()`.

**Prevention** : **Ne JAMAIS écrire un état "vide" dans la DB si la source est incertaine**. Une capability absente ≠ joueur sans curios — c'est un état indéterminé. Skip write + log.

---

## [2026-04-22 03:40] — Player data loss on kill -9 / OOM

**Context** : Process serveur tué via `kill -9` ou OOM — au redémarrage, les joueurs qui étaient online ne récupèrent pas leurs données des dernières minutes.

**Error** : `ServerStoppingEvent` n'est pas déclenché lors d'un kill ungracieux, donc aucune save n'est exécutée. Les rows `player_data` restent aussi à `online=1` → le poll de doPlayerJoin sur un autre serveur attend 30s pour rien.

**Fix** (commit `746cb56`, Phase 3) :
- `CrashRecovery.installShutdownHook(() -> emergencyFlushAll())` — JVM hook non-daemon enregistré au boot. Appelle une méthode synchrone qui snapshot et write tous les joueurs online sans passer par l'executor (qui peut être déjà mort).
- Marque `server_info.enable=0` à la sortie pour notifier les peers.
- `CrashRecovery.clearOrphanedOnlineFlags()` au boot suivant — clear les rows stuck et log le nombre via SyncLogger.
- `HeartbeatService` tick toutes les 10s pendant le run — permet aux peers de détecter la mort.

**Prevention** :
- **Tout process long-running doit avoir un JVM shutdown hook** pour couvrir SIGTERM / kill doux / OOM soft.
- **Tout flag "en cours" persistant doit avoir un recovery path au boot suivant**.
- **Un heartbeat périodique est obligatoire** si d'autres processus dépendent de savoir si on est alive.

---

## [2026-04-22 03:50] — Inventory loss window of 30 min between auto-saves

**Context** : Les auto-saves ne se déclenchaient que lors des PlayerEvent.SaveToFile natifs (cadence vanilla = autosave world, typiquement 6000 ticks). Si un crash survenait entre deux saves, jusqu'à 15+ minutes de jeu étaient perdus.

**Fix** (commit `c70ca9f`, Phase 4) :
- `PeriodicSaveService` — scheduler indépendant qui déclenche un full-flush toutes les `auto_save_interval_minutes` (défaut 10). Hops au main thread pour snapshotter, puis soumet les writes async via `snapshotAndQueueSave`.
- `onPlayerChangeDimension` — trigger additionnel gated par `save_on_dimension_change` (défaut false). Sauve avant teleport cross-dimension.

**Prevention** : **Ne jamais dépendre uniquement des events du framework** pour déclencher une sauvegarde critique. Doubler avec un scheduler indépendant et rendre l'intervalle configurable.

---

## [2026-04-22 04:00] — Executor queue saturation invisible

**Context** : Sous charge (35+ joueurs), l'executor `PlayerSync` peut saturer (queue >400) et déclencher `CallerRunsPolicy` qui bloque le main thread. Aucune alerte dans les logs.

**Fix** (commit `bd0482c`, Phase 5) :
- `PoolStatsReporter` — scheduler dédié 5-min qui log `[POOL] executor active/queue/idle, hikari active/idle`.
- WARN log si queue > 400/512 ou hikari active >= 14/15.
- Accesseur `JDBCsetUp.getPoolMXBean()` pour exposer Hikari en read-only.

**Prevention** : **Tout pool/queue critique doit être monitoré périodiquement** avec des seuils d'alerte sous la capacité max. Invisible ≠ sain.

---

## [2026-09-21 08:50] — Gradle build exhausted host RAM
**Context:** Running `./gradlew build` for the 2.1.7 Sophisticated Backpacks fix while the VS Code Java extension was also importing the project.
**Error:** Several JVMs aborted with "insufficient memory for the Java Runtime Environment" (hs_err_pid*.log in the project root); over 100 java processes on the host.
**Root cause:** `org.gradle.parallel=true` plus daemons at -Xmx1G each, competing with the IDE's own Gradle import; crashed daemons were respawned.
**Fix:** `./gradlew --stop`, then `./gradlew build --no-daemon --no-parallel --max-workers=1`.
**Prevention:** Always build with `--no-daemon --no-parallel --max-workers=1` on this machine, and announce the build before running it.

## [2026-09-21 08:40] — NoSuchMethodError on runOnBackpacks (Sophisticated Backpacks)
**Context:** Player join on a server with a recent Sophisticated Backpacks release.
**Error:** `NoSuchMethodError: void PlayerInventoryProvider.runOnBackpacks(Player, BackpackInventorySlotConsumer)` in `ModsSupport.collectBackpackUuids`, crashing the server tick loop.
**Root cause:** Upstream changed the return type from void to boolean; the descriptor compiled into PlayerSync no longer resolves. `catch (Exception)` does not catch `Error`.
**Fix:** `runOnBackpacksCompat` resolves the method reflectively by name and parameter types.
**Prevention:** Call soft-dependency APIs whose signatures may change through reflection, or catch `LinkageError` at the integration boundary.
