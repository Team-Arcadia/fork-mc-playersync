# Changelog

All notable changes to **PlayerSync** are documented here.

---

## [2.3.2] - 2026-12-30 (containers of other mods)

### Fixed

- **Backpacks and chests registered by another mod lost their contents between servers** - Botania adds its own Sophisticated backpacks, chests and barrels. PlayerSync only knew the ones whose id starts with `sophisticatedbackpacks` or `sophisticatedstorage`, so the item followed the player and looked empty on the next server. They are recognised by their class now.
- **Storage boats and minecarts carried as items** - the contents of the storage inside a Sophisticated Storage in Motion boat or minecart were not synchronised either.

### Compatibility notes

- **Nothing to migrate** - contents stay in the world where the container was last filled until its owner joins that server and is saved with this version. From then on they follow.

### Correctifs

- **Les sacs et coffres ajoutés par un autre mod perdaient leur contenu entre les serveurs** - Botania ajoute ses propres sacs, coffres et tonneaux Sophisticated. PlayerSync ne connaissait que ceux dont l'identifiant commence par `sophisticatedbackpacks` ou `sophisticatedstorage` : l'objet suivait le joueur et paraissait vide sur le serveur suivant. Ils sont maintenant reconnus par leur classe.
- **Bateaux et wagonnets de stockage portés en objet** - le contenu du stockage placé dans un bateau ou un wagonnet de Sophisticated Storage in Motion n'était pas synchronisé non plus.

### Notes de compatibilité

- **Rien à migrer** - le contenu reste dans le monde où le conteneur a été rempli en dernier, jusqu'à ce que son propriétaire rejoigne ce serveur et soit sauvegardé avec cette version. Ensuite il le suit.

---

## [2.3.1] - 2026-12-20 (curio copies, heavy items)

### Fixed

- **A curio worn in a slot that stopped accepting it was copied at every login** - when a mod or datapack takes an item out of a slot's tag (Reliquified Artifacts moves seven Artifacts charms from `belt` to `charm`), Curios hands the local copy to the player, and PlayerSync put the stored copy back in the slot: one more item per login. The stored item now goes to the inventory when its slot refuses it, and the local copy Curios was about to hand out is dropped, since the stored one replaces it. The same local copy is dropped for Curios and Accessories items whose slot is gone or smaller.
- **One heavy item could block every save of a player** - the off hand, armor, effects, cursor and Curios columns were `BLOB`, capped at 64 KB. A shulker of written books in the off hand or in a curio slot made each save of that player fail (or got cut off on a database without strict mode). They are now `MEDIUMBLOB`, like the inventory.

### Compatibility notes

- **Copies already handed out stay** - PlayerSync cannot tell them from the real item.
- **The first server started with this version rebuilds `player_data` and `curios`** - a one-time `ALTER TABLE`, about a second per 100 MB of table. Saves from the servers already running wait until it ends. The log says when it starts and how long it took. If the database account may not `ALTER`, the error is logged and the server starts as before: run the logged statement by hand, servers stopped.

### Correctifs

- **Un curio porté dans un emplacement qui ne l'accepte plus était copié à chaque connexion** - quand un mod ou un datapack retire un objet de l'étiquette d'un emplacement (Reliquified Artifacts fait passer sept charmes d'Artifacts de `belt` à `charm`), Curios donne la copie locale au joueur, et PlayerSync remettait la copie enregistrée dans l'emplacement : un objet de plus par connexion. L'objet enregistré va maintenant dans l'inventaire quand son emplacement le refuse, et la copie locale que Curios allait donner est abandonnée, puisque celle de la base la remplace. La même copie locale est abandonnée pour les objets Curios et Accessories dont l'emplacement a disparu ou rétréci.
- **Un objet très lourd pouvait bloquer toutes les sauvegardes d'un joueur** - les colonnes de la main gauche, de l'armure, des effets, du curseur et de Curios étaient en `BLOB`, limitées à 64 Ko. Une shulker de livres écrits dans la main gauche ou dans un emplacement curio faisait échouer chaque sauvegarde de ce joueur (ou était tronquée sur une base sans mode strict). Elles passent en `MEDIUMBLOB`, comme l'inventaire.

### Notes de compatibilité

- **Les copies déjà données restent** - PlayerSync ne peut pas les distinguer de l'objet d'origine.
- **Le premier serveur démarré avec cette version reconstruit `player_data` et `curios`** - un `ALTER TABLE` unique, environ une seconde par 100 Mo de table. Les sauvegardes des serveurs déjà lancés attendent qu'il finisse. Le log indique le début et la durée. Si le compte de la base n'a pas le droit `ALTER`, l'erreur est loguée et le serveur démarre comme avant : lancer la requête loguée à la main, serveurs arrêtés.

---

## [2.3.0] - 2026-12-07 (offline deaths, full audit)

### Fixed

- **A player who died while disconnected came back at 1 HP, starving and slowed** - PlayerSync stood the dead player back up at their respawn point instead of respawning them. They kept what Revive Me gives a downed player (1 food, a hidden Slowness IV that never ends), and the save of a dead or downed player stored those values, so they came back at every login on every server. Such a player now gets a real respawn before being asked to log in again (full health and food, no effects, other mods see the respawn), and a dead or downed player is saved as the respawn leaves them.
- **Effects that never end are no longer synced** - Revive Me's downed effects last `Integer.MAX_VALUE` ticks, which the "infinite" test missed. They are skipped on save and on restore: a player already stuck with the slowness loses it at their next login.
- **Curios and Accessories items without a slot were erased** - an item stored in a slot this server does not have (different slot count, slot granted by another worn item) was dropped without a word. It goes to the inventory now.
- **A failed container read looked like "nothing stored"** - when the backpack / shulker / disk query failed during a join, the old local contents were kept, then saved over the stored ones. The join stops and asks for a reconnect instead.
- **A rejoin could overtake its own logout save** - after 15 s the join restored the old row anyway, and a quick leave could clear the online flag before that save landed. Both wait for the save now.
- **A downed logout ignored `[sync_toggles]`** - it cleared the stored inventory, curios, accessories and cosmetic armor even on a server set not to sync them.
- **Sophisticated Storage and Refined Storage without Sophisticated Backpacks** - the table they share was only created with Backpacks installed, so shulkers and disks never synced.
- **Admin commands** - `/playersync clearorphans <id>` with this server's own id marked every online player offline, and `wipe` with a selector matching several players wiped the first one. Both are refused.
- **Small ones** - `kick_message` was never read (it is the duplicate-login kick text when set); crash recovery always reported a clean previous stop; an invalid `table_prefix` fell back to the unprefixed tables in silence; the last `sync.log` lines of an emergency flush could be lost; a save refused for its size left the player flagged online; a server stopped while the database was down ended in a crash report; the `sync_world` warning was logged at every save.

### Compatibility notes

- **Rows saved by 2.2.2 or older from a dead player** hold health 0: their health and hunger are ignored at restore, the player keeps what the respawn gave them.

### Correctifs

- **Un joueur mort pendant sa déconnexion revenait à 1 PV, affamé et ralenti** - PlayerSync remettait le joueur mort debout à son point de réapparition au lieu de le faire réapparaître. Il gardait ce que Revive Me donne à un joueur à terre (1 de faim, un Slowness IV caché qui ne finit jamais), et la sauvegarde d'un joueur mort ou à terre enregistrait ces valeurs : elles revenaient à chaque connexion, sur chaque serveur. Ce joueur a maintenant une vraie réapparition avant qu'on lui demande de se reconnecter (vie et faim pleines, aucun effet, les autres mods voient la réapparition), et un joueur mort ou à terre est sauvegardé tel que la réapparition le laisse.
- **Les effets sans fin ne sont plus synchronisés** - les effets « à terre » de Revive Me durent `Integer.MAX_VALUE` ticks, ce que le test « infini » ne voyait pas. Ils sont ignorés à la sauvegarde et à la restauration : un joueur déjà coincé avec la lenteur la perd à sa prochaine connexion.
- **Les objets Curios et Accessories sans emplacement étaient effacés** - un objet rangé dans un emplacement que ce serveur n'a pas (nombre d'emplacements différent, emplacement donné par un autre objet porté) disparaissait sans un mot. Il va maintenant dans l'inventaire.
- **Une lecture de conteneurs en échec passait pour « rien d'enregistré »** - quand la requête des sacs / shulkers / disques échouait pendant une connexion, l'ancien contenu local était gardé, puis sauvegardé par-dessus celui de la base. La connexion s'arrête et demande de se reconnecter.
- **Une reconnexion pouvait doubler sa propre sauvegarde de déconnexion** - après 15 s d'attente, la connexion restaurait quand même l'ancienne ligne, et un départ rapide pouvait retirer le drapeau « en ligne » avant l'arrivée de cette sauvegarde. Les deux attendent maintenant la sauvegarde.
- **Une déconnexion à terre ignorait les `[sync_toggles]`** - elle vidait l'inventaire, les curios, les accessoires et l'armure cosmétique enregistrés, même sur un serveur réglé pour ne pas les synchroniser.
- **Sophisticated Storage et Refined Storage sans Sophisticated Backpacks** - la table qu'ils partagent n'était créée qu'avec Backpacks installé : shulkers et disques n'étaient jamais synchronisés.
- **Commandes admin** - `/playersync clearorphans <id>` avec l'id de ce serveur marquait hors ligne tous les joueurs connectés, et `wipe` avec un sélecteur visant plusieurs joueurs effaçait le premier. Les deux sont refusés.
- **Petits correctifs** - `kick_message` n'était jamais lu (c'est le texte d'expulsion pour double connexion quand il est rempli) ; la reprise après crash annonçait toujours un arrêt propre ; un `table_prefix` invalide retombait sur les tables sans préfixe sans rien dire ; les dernières lignes de `sync.log` d'une sauvegarde d'urgence pouvaient se perdre ; une sauvegarde refusée pour sa taille laissait le joueur marqué en ligne ; un arrêt du serveur avec la base injoignable finissait en rapport de crash ; l'avertissement `sync_world` était écrit à chaque sauvegarde.

### Notes de compatibilité

- **Les lignes enregistrées par la 2.2.2 ou plus ancienne depuis un joueur mort** contiennent une vie à 0 : leur vie et leur faim sont ignorées à la restauration, le joueur garde ce que la réapparition lui a donné.

---

## [2.2.2] - 2026-11-01 (Revive Me and Corpse audit)

### Fixed

- **Every fall was saved as a death** - Revive Me with `Run_Death_Event_First = true` fires a normal death event each time a player is downed, and only turns it into the fallen state once every mod has seen it. PlayerSync took it for a real death and wrote a death save each time: about 1400 on Server1 since September, for about 380 real respawns. The death save now waits until the event is over and only runs if the player is really dead.
- **One item that cannot be saved blocked every save of its owner** - an item Minecraft refuses to encode (on Server2, an edited helmet with `max_stack_size = 128`) made the whole save fail. The logout of 2026-10-14 was lost, and every later save of that player would have failed as long as they carried it. The item is now saved with the rejected component reset to its default (items inside a shulker box or a bundle are repaired one by one, so the container keeps everything else), and the rest of the save goes through. The vanilla player file fails on the same item, so the rejected value could not be kept anywhere.
- **The logout save could run before other mods were done** - it ran at the same priority as Revive Me (force death of a downed player), Arcadia Dungeon (teleport out of a run) and Corpse Curios Compat (curios handed back to the inventory), so the result depended on mod load order, and an item one of them put back after the snapshot was lost. The logout save now runs last, like the vanilla player file.

### Changed

- **Players who died while disconnected are told where their corpse is** - a downed player who disconnects is killed by Revive Me, and PlayerSync asks them to log in once more when they come back dead. That message read "An error occurred while creating playerEntity", with no death screen, so players believed their items had vanished. It now gives the place of death and says the items are in the corpse there when one was made (keepInventory off, Corpse or Gravestone installed), and a chat reminder follows when they are back in within 30 minutes.
- **Restore timing in the log** - "slow restore" warned on the total time, which mostly counts the wait for the previous server on a server switch (1 to 4.5 s in production) and stalls nothing. The log now shows the time spent on the server thread, and only that triggers a warning.
- **Quiet regular stops** - the JVM shutdown hook logged two warnings on every regular stop (`no server instance`, `could not mark server stopped`) although the regular stop had already done both jobs.

### Compatibility notes

- **Corpse deletes corpses that still hold items when `corpse.despawn.force_time` runs out** (`config/corpse-server.toml`). Its default is `-1` (never). At `144000`, the value found on Server1, Server2 and Server3, a corpse is removed after 2 hours spent in a loaded chunk, added up over every visit, and its items despawn 5 minutes later if nobody is there. PlayerSync cannot bring them back: the items are no longer in the database by design, the corpse holds them. Keep `-1` on a network where players come back later or from another server.
- **A corpse stays on the server where the player died.** Arcadia Dungeon teleports a downed player out of the run before Revive Me kills them on disconnect, so the corpse can be at the dungeon return point rather than in the dungeon.

### Correctifs

- **Chaque chute était sauvegardée comme une mort** - Revive Me avec `Run_Death_Event_First = true` envoie un événement de mort normal chaque fois qu'un joueur tombe à terre, et ne le transforme en état « à terre » qu'après que tous les mods l'ont vu. PlayerSync le prenait pour une vraie mort et écrivait une sauvegarde de mort à chaque fois : environ 1400 sur Server1 depuis septembre, pour environ 380 vraies réapparitions. La sauvegarde de mort attend désormais la fin de l'événement et ne s'exécute que si le joueur est vraiment mort.
- **Un objet impossible à sauvegarder bloquait toutes les sauvegardes de son propriétaire** - un objet que Minecraft refuse d'encoder (sur Server2, un casque modifié avec `max_stack_size = 128`) faisait échouer toute la sauvegarde. La déconnexion du 2026-10-14 a été perdue, et chaque sauvegarde suivante de ce joueur aurait échoué tant qu'il portait l'objet. L'objet est maintenant sauvegardé avec le composant refusé remis à sa valeur par défaut (les objets dans une shulker ou un bundle sont réparés un par un, le conteneur garde donc tout le reste), et le reste de la sauvegarde passe. Le fichier joueur vanilla échoue sur le même objet, la valeur refusée ne pouvait donc être gardée nulle part.
- **La sauvegarde de déconnexion pouvait passer avant les autres mods** - elle tournait à la même priorité que Revive Me (mort forcée d'un joueur à terre), Arcadia Dungeon (téléportation hors d'un run) et Corpse Curios Compat (curios rendus à l'inventaire). Le résultat dépendait donc de l'ordre de chargement des mods, et un objet remis par l'un d'eux après l'instantané était perdu. La sauvegarde de déconnexion passe maintenant en dernier, comme le fichier joueur vanilla.

### Changements

- **Les joueurs morts pendant leur déconnexion savent où est leur corps** - un joueur à terre qui se déconnecte est tué par Revive Me, et PlayerSync lui demande de se reconnecter une fois de plus quand il revient mort. Ce message affichait « An error occurred while creating playerEntity », sans écran de mort, et les joueurs croyaient leurs objets disparus. Il donne maintenant le lieu de la mort et précise que les objets sont dans le corps à cet endroit quand un corps a été créé (keepInventory désactivé, Corpse ou Gravestone installé), et un rappel s'affiche dans le chat si le joueur revient dans les 30 minutes.
- **Durée des restaurations dans le log** - « slow restore » se basait sur la durée totale, qui compte surtout l'attente du serveur précédent lors d'un changement de serveur (1 à 4,5 s en production) et ne bloque rien. Le log indique maintenant le temps passé sur le thread serveur, et seul ce temps déclenche un avertissement.
- **Arrêts normaux silencieux** - le hook d'arrêt de la JVM écrivait deux avertissements à chaque arrêt normal (`no server instance`, `could not mark server stopped`) alors que l'arrêt normal avait déjà fait les deux.

### Notes de compatibilité

- **Corpse supprime les corps qui contiennent encore des objets quand `corpse.despawn.force_time` est écoulé** (`config/corpse-server.toml`). Sa valeur par défaut est `-1` (jamais). À `144000`, la valeur trouvée sur Server1, Server2 et Server3, un corps est supprimé après 2 heures passées dans un chunk chargé, cumulées sur toutes les visites, et ses objets disparaissent 5 minutes plus tard si personne n'est là. PlayerSync ne peut pas les rendre : par conception, les objets ne sont plus en base, c'est le corps qui les détient. Gardez `-1` sur un réseau où les joueurs reviennent plus tard ou depuis un autre serveur.
- **Un corps reste sur le serveur où le joueur est mort.** Arcadia Dungeon téléporte un joueur à terre hors du run avant que Revive Me le tue à la déconnexion : le corps peut donc se trouver au point de retour du donjon plutôt que dans le donjon.

---

## [2.2.1] - 2026-10-14 (toss guard crash fix)

### Fixed

- **Server crash when a pending player could not take a tossed item back** - while a restore is pending, `SyncPendingGuard` cancels a toss and hands the stack back with `placeItemBackInInventory`. With a full inventory that method drops the item again, which fired the toss event again, forever: Server1 died of a `StackOverflowError` on 2026-10-14, seven seconds after a player logged in. The drop made while handing a stack back now goes through, so the item lands on the ground instead of looping or being lost.

### Correctifs

- **Crash serveur quand un joueur en attente ne pouvait pas reprendre un objet jeté** - pendant qu'une restauration est en attente, `SyncPendingGuard` annule le jet et rend l'objet avec `placeItemBackInInventory`. Avec un inventaire plein, cette méthode rejette l'objet, ce qui relançait l'événement de jet, sans fin : Server1 est tombé sur une `StackOverflowError` le 2026-10-14, sept secondes après la connexion d'un joueur. Le jet fait pendant la remise passe désormais, l'objet tombe au sol au lieu de boucler ou d'être perdu.

---

## [2.2.0] - 2026-10-06 (anti-duplication audit, main-thread relief, honest configuration)

### Fixed (English first)

- **Items used before the restore came back twice** - between login and the restore the player stands in the world with the stale inventory of their local `.dat` file: under a second normally, up to a minute while the previous server finishes its save. Anything tossed, stored or dropped in that window stayed in the world and the restore then handed back the database copy. While a restore is pending the player can now neither toss, pick up, use, place, break, attack, open a container nor take damage (`SyncPendingGuard`), and the 2x2 crafting grid is cleared with the rest of the inventory.
- **Container contents could be read stale by the next server** - backpack, Sophisticated Storage and Refined Storage blobs were committed in their own unguarded transaction after the player row had already said `online=0`. A peer could claim the player in between and keep the items they had just taken out of a backpack. Containers are now written in the same transaction as the player row, under the same `last_server` guard.
- **Server stop duplicated dead and downed players** - the stop and emergency paths skipped dead players (their pre-death inventory stayed in the database while the drops stayed in the world) and saved Revive Me downed players normally right before their corpse formed. They now take exactly the decision the logout path takes, including `keepInventory`.
- **Players stuck "already online" after leaving during a join** - a player who disconnected while the join was still waiting for the previous server got claimed anyway, with nobody left to release the flag, and was then refused on every server. Joins now carry a per-login session token: they stop waiting when the player leaves, give the claim back if it was already taken, and never touch a newer session. The offline-only writes are guarded by `last_server`, so they can no longer clear another server's flag and silence its auto-saves.
- **A failed restore was saved as the truth** - an item that could not be read aborted the whole restore after the inventory had been cleared, and the partial state was then saved over the database. Each slot is now restored on its own and an unreadable item becomes a placeholder that keeps the stored data; if a restore still fails, nothing from that session is saved and the player is asked to reconnect. A database error while reading at join now does the same instead of letting the stale `.dat` state be saved.
- **Unreadable stored items were deleted** - binary data that failed to decode, or old text data that neither parser accepted, came back as an empty slot, which the next save wrote back. They are kept as placeholders holding the original data.
- **Older snapshots could land after a logout** - periodic, respawn and death saves now require `online=1` inside their SQL, and carry the login session they were taken for. A save queued before a logout, or before a quick leave and rejoin, can no longer overwrite the final logout state.
- **Advancements rolled back on a quick server switch** - they were read the moment the player logged in, before the previous server had committed. They are now read and applied with the rest of the restore, after the claim.
- **A slow but alive server lost its last save** - a logout save that took more than 10 s was declared stuck and its ownership claimed, so its final write was rejected. The threshold now follows `jdbc_socket_timeout_seconds`, and the marker is stamped when the save starts rather than when it was queued.
- **NeoForge attachments were never restored** - the data was wrapped in a key NeoForge does not read, so Ars Nouveau, Iron's Spells, Apotheosis or Aether attachments never crossed servers (the log said "unknown or non-serializable data attachment neoforge:attachments"). Fixed, behind the new `sync_attachments` option (see Changed).
- **sync.log could go silent for good** - a write error during a flush left the queued-line counter too high; after enough of them the logger believed its queue was full and dropped every new line.
- **The JVM shutdown hook raced the normal stop** - on Ctrl+C / SIGTERM the emergency flush read live players from the hook thread and wrote them unlocked while the server was saving them properly. It now waits for the normal stop and only runs if it did not finish.

### Performance (English first)

- **No more database calls on the main thread at login and logout** - the "already online elsewhere" check ran one to three blocking queries on the tick thread for every login (the network-thread cache it relied on is never filled on NeoForge 21.1), and every logout stamped `logout_started_at` synchronously. Both run in the background now.
- **Logout no longer waits on a lock held across a database write** - the main thread blocked on the per-player lock whenever an auto-save of that player was writing, freezing the tick for the whole write.
- **No autosave spike** - the vanilla autosave snapshotted every player in the same tick. It now feeds the staggered one-player-per-tick queue, deduplicated with PlayerSync's own auto-save.
- **Joins have their own threads** - a wave of server transfers could put every save worker to sleep waiting for peers, including the logout saves those joins were waiting for.
- **Less work and less traffic per save** - the advancements blob (up to 1 MB) is only re-sent when it changed; the separate `online` pre-check query is gone (the check lives in the UPDATE); Curios, Accessories, Cosmetic Armor, attachments and persistent data are serialized on the writer thread instead of the main thread; empty slots are no longer re-compressed on every save; the duplicate heartbeat writes are gone.
- **Advancements are not reloaded when unchanged** - a rejoin whose stored advancements match the local file skips the file write and the reload.

### Changed (English first)

- **`sync_attachments` (new, default false)** - restores NeoForge attachments on join. Attachments are always saved, so the stored copy is current the day it is enabled, but since they never actually synced before, enabling it changes what players get back on a server switch: try it on one server first. **`attachment_blacklist`** (default `curios:inventory`, `accessories:inventory_holder`, `revive_me:fallen_data`) keeps attachments that carry items synced elsewhere, or a transient state, out of it.
- **Settings that did nothing now work** - `sync_inventory`, `sync_ender_chest`, `sync_xp`, `sync_effects`, `sync_health_food` (a category that is off is neither restored nor written, so the servers that sync it keep their data), `skip_saves_when_tps_below` (pauses periodic saves only), `log_structured_json` and `kick_grace_period_ms` (a player whose previous server is visibly finishing their logout save is no longer kicked as a duplicate login). `sync_curios`, `sync_accessories` and `sync_cosmetic_armor` now gate the save side as well as the restore side. With the defaults nothing changes.
- **`/playersync compat`** names `sync_attachments` for the attachment-based mods and uses Ars Nouveau's real mod id.

### Correctifs (miroir français)

- **Objets utilisés avant la restauration rendus en double** - entre la connexion et la restauration, le joueur est dans le monde avec l'inventaire périmé de son fichier `.dat` local : moins d'une seconde en temps normal, jusqu'à une minute si le serveur précédent termine sa sauvegarde. Ce qui était jeté, rangé ou posé pendant ce temps restait dans le monde, puis la restauration rendait la copie de la base. Tant qu'une restauration est en attente, le joueur ne peut plus jeter, ramasser, utiliser, poser, casser, attaquer, ouvrir un conteneur ni subir de dégâts (`SyncPendingGuard`), et la grille d'artisanat 2x2 est vidée avec le reste de l'inventaire.
- **Contenu des conteneurs lu périmé par le serveur suivant** - les blobs des sacs à dos, de Sophisticated Storage et de Refined Storage étaient validés dans une transaction séparée, sans garde, après que la ligne du joueur indiquait déjà `online=0`. Un autre serveur pouvait réclamer le joueur entre les deux et garder les objets qu'il venait de sortir d'un sac. Les conteneurs sont maintenant écrits dans la même transaction que la ligne du joueur, sous la même garde `last_server`.
- **L'arrêt du serveur dupliquait les joueurs morts ou à terre** - les chemins d'arrêt et d'urgence ignoraient les joueurs morts (l'inventaire d'avant la mort restait en base pendant que le butin restait dans le monde) et sauvegardaient normalement les joueurs à terre de Revive Me juste avant la création de leur corps. Ils prennent désormais exactement la même décision que la déconnexion, `keepInventory` compris.
- **Joueurs bloqués « déjà en ligne » après être partis pendant une connexion** - un joueur qui se déconnectait pendant que la connexion attendait encore le serveur précédent était quand même réclamé, sans plus personne pour libérer le drapeau, puis refusé sur tous les serveurs. Les connexions portent maintenant un jeton de session : elles arrêtent d'attendre quand le joueur part, rendent la réclamation si elle était déjà prise, et ne touchent jamais une session plus récente. Les écritures « hors ligne » sont gardées par `last_server` et ne peuvent plus effacer le drapeau d'un autre serveur ni couper ses sauvegardes automatiques.
- **Une restauration ratée était sauvegardée comme la vérité** - un objet illisible interrompait toute la restauration après le vidage de l'inventaire, puis l'état partiel écrasait la base. Chaque emplacement est maintenant restauré séparément, et un objet illisible devient un objet de remplacement qui conserve la donnée stockée ; si une restauration échoue malgré tout, rien de cette session n'est sauvegardé et le joueur est invité à se reconnecter. Une erreur de base de données à la lecture fait maintenant de même au lieu de laisser sauvegarder l'état périmé du `.dat`.
- **Les objets stockés illisibles étaient supprimés** - une donnée binaire impossible à décoder, ou une ancienne donnée texte refusée par les deux analyseurs, revenait comme un emplacement vide que la sauvegarde suivante réécrivait. Elles sont conservées dans des objets de remplacement qui gardent la donnée d'origine.
- **Des instantanés plus anciens pouvaient passer après une déconnexion** - les sauvegardes périodiques, de réapparition et de mort exigent désormais `online=1` dans leur SQL et portent la session pour laquelle elles ont été prises. Une sauvegarde mise en file avant une déconnexion, ou avant un départ suivi d'un retour rapide, ne peut plus écraser l'état final de la déconnexion.
- **Progrès (advancements) revenus en arrière lors d'un changement rapide de serveur** - ils étaient lus dès la connexion, avant que le serveur précédent ait validé. Ils sont maintenant lus et appliqués avec le reste de la restauration, après la réclamation.
- **Un serveur lent mais vivant perdait sa dernière sauvegarde** - une sauvegarde de déconnexion de plus de 10 s était déclarée bloquée et sa propriété réclamée, ce qui rejetait son écriture finale. Le seuil suit désormais `jdbc_socket_timeout_seconds`, et le marqueur est posé au début de la sauvegarde plutôt qu'à sa mise en file.
- **Les attachments NeoForge n'étaient jamais restaurés** - les données étaient enveloppées dans une clé que NeoForge ne lit pas : les attachments d'Ars Nouveau, Iron's Spells, Apotheosis ou Aether ne passaient jamais d'un serveur à l'autre (le log indiquait « unknown or non-serializable data attachment neoforge:attachments »). Corrigé, derrière la nouvelle option `sync_attachments` (voir Modifications).
- **sync.log pouvait devenir muet définitivement** - une erreur d'écriture pendant un vidage laissait le compteur de lignes en file trop haut ; à force, le logger croyait sa file pleine et jetait toutes les nouvelles lignes.
- **Le hook d'arrêt de la JVM faisait la course avec l'arrêt normal** - sur Ctrl+C / SIGTERM, le flush d'urgence lisait les joueurs vivants depuis le thread du hook et les écrivait sans verrou pendant que le serveur les sauvegardait correctement. Il attend désormais l'arrêt normal et ne s'exécute que si celui-ci n'a pas abouti.

### Performance (miroir français)

- **Plus d'appel à la base sur le thread principal à la connexion et à la déconnexion** - la vérification « déjà en ligne ailleurs » exécutait une à trois requêtes bloquantes sur le thread de tick à chaque connexion (le cache réseau sur lequel elle s'appuyait n'est jamais rempli sous NeoForge 21.1), et chaque déconnexion posait `logout_started_at` de façon synchrone. Les deux tournent maintenant en arrière-plan.
- **La déconnexion n'attend plus un verrou tenu pendant une écriture** - le thread principal se bloquait sur le verrou du joueur dès qu'une sauvegarde automatique de ce joueur écrivait, ce qui figeait le tick pendant toute l'écriture.
- **Plus de pic à la sauvegarde automatique** - la sauvegarde vanilla prenait un instantané de tous les joueurs dans le même tick. Elle alimente maintenant la file échelonnée d'un joueur par tick, dédoublonnée avec la sauvegarde automatique de PlayerSync.
- **Les connexions ont leurs propres threads** - une vague de changements de serveur pouvait endormir tous les threads de sauvegarde en attente des autres serveurs, y compris les sauvegardes de déconnexion que ces connexions attendaient.
- **Moins de travail et de trafic par sauvegarde** - le blob des progrès (jusqu'à 1 Mo) n'est renvoyé que s'il a changé ; la requête séparée de vérification `online` disparaît (la vérification est dans l'UPDATE) ; Curios, Accessories, Cosmetic Armor, attachments et données persistantes sont sérialisés sur le thread d'écriture et non plus sur le thread principal ; les emplacements vides ne sont plus recompressés à chaque sauvegarde ; les écritures de heartbeat en double disparaissent.
- **Les progrès ne sont plus rechargés s'ils n'ont pas changé** - une reconnexion dont les progrès stockés correspondent au fichier local saute l'écriture du fichier et le rechargement.

### Modifications (miroir français)

- **`sync_attachments` (nouveau, désactivé par défaut)** - restaure les attachments NeoForge à la connexion. Ils sont toujours sauvegardés, donc la copie stockée est à jour le jour où l'option est activée ; mais comme ils n'ont jamais réellement été synchronisés jusqu'ici, l'activer change ce que les joueurs récupèrent en changeant de serveur : à tester d'abord sur un serveur. **`attachment_blacklist`** (par défaut `curios:inventory`, `accessories:inventory_holder`, `revive_me:fallen_data`) écarte les attachments qui portent des objets déjà synchronisés ailleurs, ou un état transitoire.
- **Des réglages qui ne faisaient rien fonctionnent désormais** - `sync_inventory`, `sync_ender_chest`, `sync_xp`, `sync_effects`, `sync_health_food` (une catégorie désactivée n'est ni restaurée ni écrite, et les serveurs qui la synchronisent gardent leurs données), `skip_saves_when_tps_below` (ne met en pause que les sauvegardes périodiques), `log_structured_json` et `kick_grace_period_ms` (un joueur dont le serveur précédent termine visiblement sa sauvegarde de déconnexion n'est plus expulsé comme double connexion). `sync_curios`, `sync_accessories` et `sync_cosmetic_armor` s'appliquent maintenant à la sauvegarde comme à la restauration. Avec les valeurs par défaut, rien ne change.
- **`/playersync compat`** indique `sync_attachments` pour les mods à base d'attachments et utilise le vrai identifiant d'Ars Nouveau.

---

## [2.1.8] - 2026-09-29 (Per-world keys inside shared persistent data)

### Fixed (English first)

- **Known waystones wiped after playing on another server (Arcadia #285)** - Waystones stores a player's known waystones under `PlayerPersisted -> WaystonesData`, through Balm. `sync_persistent_data` mirrored the whole `PlayerPersisted` compound, so the destination server pruned waystones that do not exist in its world and the pruned list overwrote the origin server's list on the next join. `persistent_data_blacklist` now accepts dotted entries naming a nested key (`"PlayerPersisted.WaystonesData"`): the key is left out of the stored data and each server keeps its own value on join, while the other keys of the same compound (Corail Tombstone's `tb_player_tag`) keep syncing. Top-level entries behave as before.

### Corrigé (français)

- **Waystones connues effacées après un passage sur un autre serveur (Arcadia #285)** - Waystones range les waystones connues d'un joueur sous `PlayerPersisted -> WaystonesData`, via Balm. `sync_persistent_data` recopiait tout le bloc `PlayerPersisted` : le serveur d'arrivée supprimait les waystones absentes de son monde, et la liste réduite écrasait celle du serveur d'origine au join suivant. `persistent_data_blacklist` accepte désormais des entrées pointées qui désignent une clé imbriquée (`"PlayerPersisted.WaystonesData"`) : la clé n'est plus stockée et chaque serveur garde sa propre valeur au join, tandis que les autres clés du même bloc (le `tb_player_tag` de Corail Tombstone) continuent de se synchroniser. Les entrées de premier niveau fonctionnent comme avant.

---

## [2.1.7] - 2026-09-21 (Sophisticated Backpacks API compatibility)

### Fixed (English first)

- **Server crash on player join with recent Sophisticated Backpacks releases** - `PlayerInventoryProvider.runOnBackpacks` changed its return type from `void` to `boolean`. PlayerSync was compiled against the old signature, so the JVM could no longer link the call and threw `NoSuchMethodError` in the server tick loop (`collectBackpackUuids` during `doPlayerJoin`). The method is now resolved by name and parameter types at runtime, which works with both the old and the new Sophisticated Backpacks API.

### Corrigé (Français)

- **Crash du serveur à la connexion avec les versions récentes de Sophisticated Backpacks** - `PlayerInventoryProvider.runOnBackpacks` renvoie désormais `boolean` au lieu de `void`. PlayerSync était compilé contre l'ancienne signature, la JVM ne trouvait plus la méthode et levait `NoSuchMethodError` dans la boucle de tick du serveur. La méthode est maintenant résolue à l'exécution par son nom et ses paramètres, ce qui fonctionne avec l'ancienne comme avec la nouvelle API.

---

## [2.1.6] - 2026-08-04 (container duplication, Refined Storage loss, AE2 + Corail Tombstone)

### Fixed (English first)

- **Backpack duplication when a container is emptied (#238)** — Sophisticated Backpacks keeps a carried backpack's contents in a world SavedData keyed by the container UUID, and `getOrCreateBackpackContents` is a `computeIfAbsent`: asking about a container PlayerSync had never loaded silently created an empty entry. The save path could therefore not tell "the player emptied this backpack" from "this server has never seen it", and a guard skipped the write whenever the database still held data. Emptying a backpack into a chest and reconnecting re-injected the old contents — the items then existed in both places. Save and restore now speak an explicit protocol: PlayerSync records which containers it actually established for a session (`StorageOwnership`), reads the mod's SavedData through a non-creating probe, and writes an explicit empty tombstone that the next restore mirrors by clearing its local copy. A container this server never loaded is never written, so it can no longer overwrite fresher data either.
- **Refined Storage 2 disks losing everything after a server change** — PlayerSync resolved RS2's private `createCodec(Runnable)` once and cached the resulting codec with a no-op listener. That Runnable is the change listener baked into every storage the codec decodes (the repository's own constructor passes `this::markAsChanged`), so every disk PlayerSync restored came back deaf: RS2 never marked its SavedData dirty when the player subsequently used that disk, the world save skipped the file, and everything written since the transfer was gone after the next restart. Only the reflective method handle is cached now; the codec is rebuilt per repository with a live `markAsChanged` listener.
- **Refined Storage 2 disks silently not saved** — disk encoding ran on the background writer thread, reading the live `StorageRepository` while the main thread could mutate it. A failed encode was logged at DEBUG and skipped, so the disk simply never reached the database and the player arrived on the next server with an empty one. Encoding now happens on the main thread with the same snapshot-then-write pattern the backpack and Sophisticated Storage paths already use, and an encode failure is logged as an error naming the disk.
- **Containers carried in Curios slots were never synced** — the Sophisticated Storage and RS2 disk collectors only walked the vanilla inventory and the ender chest. A shulker or a storage disk kept in a belt / back / charm slot was neither saved nor restored, so its contents diverged between servers. All three collectors now share one definition of "everything the player carries": inventory, armor, offhand, ender chest and Curios slots.
- **`join_peer_alive_max_wait_seconds` was documented but never read** — the join protocol force-claimed ownership from an ALIVE peer after a hardcoded 2 seconds, the exact behaviour the config comment described as risky. Claiming makes every later write from that peer fail its `last_server` guard, so anything it recorded after the claim (a pickup, a drop, a deposit) is discarded while the world still holds the matching entity. The key now applies; its documented default (600 s = never force-claim on a live peer) is finally in effect.
- **sync.log could grow the heap without bound** — the write queue was unbounded while the flusher drained at most 100 lines every 500 ms. A database outage produces far more than 200 lines/s, so the backlog grew indefinitely. The queue is now capped at 20 000 lines with the overflow counted and reported in the log itself, and the drain batch is large enough to keep up.
- **Final log entries lost on shutdown** — `shutdown()` ran a single flush pass, so on a busy stop the last entries (the save results an admin needs after an incident) were dropped. It now drains fully.
- **NPE when a save races server stop** — `getConnection` read the pool field twice, letting `shutdownPool()` null it between the guard and the call. Callers catch `SQLException`, not `NullPointerException`, so the failure escaped as an unhandled error. The volatile is read once.
- **A dead-but-connected MySQL could freeze every save path** — no socket timeout was set, so a query to a host that dies with the TCP connection half-open blocked its worker until the OS keepalive expired. New `jdbc_socket_timeout_seconds` (default 60).

### Added (English first)

- **Corail Tombstone support** — Tombstone stores knowledge, alignment, perks and watcher knowledge in the player's persistent-data tag (`PlayerPersisted → tb_player_tag`) and writes through on every setter. PlayerSync only synced NeoForge attachments, so a player changing server arrived with their whole Tombstone progression reset. The persistent-data tag is now mirrored as well, which also covers the long tail of other mods still using that scratchpad. Governed by `sync_persistent_data` (default true) with a `persistent_data_blacklist` for world-bound keys. Graves stay in the world where the player died; that is a property of the mod, not something a sync can move.
- **Applied Energistics 2 support** — AE2 storage cells keep their contents in item components (`ae2:storage_cell_inv`), so they travel with the inventory serialization; this release verifies and declares that path rather than leaving it to chance. Spatial cells and wireless links remain bound to the world that owns them.
- **Item component integrity canary** — everything a modern mod keeps "inside" an item is a DataComponent (an AE2 cell's inventory, a shulker's `minecraft:container`, Apotheosis affixes). If one is ever dropped during a restore the item arrives looking correct and simply empty. PlayerSync now compares the component keys the stored tag declared against those the parsed stack carries and reports the exact item and component instead of leaving an admin with "my cell came back empty".
- **`/playersync compat`** — lists every integration PlayerSync knows about, whether the mod is present, which mechanism carries its data, and whether its sync toggle is on. Also lists the known mods that are absent here, which is what an asymmetric mod list between two servers of the same network looks like. Runs without touching the database, so it stays usable while diagnosing the database. The same report is printed once at server start, with a warning for any mod installed while its toggle is off.

### Performance (English first)

- **Sophisticated Storage and RS2 disks join the staggered auto-save** — they used to be persisted only at logout and shutdown, so a hard crash lost everything a player had moved into a shulker or a disk since login. Cost stays bounded: one player per tick, and unchanged blobs are still skipped by their per-UUID hash.
- **One batched transaction per save instead of three** — backpack, Sophisticated Storage and RS2 blobs all live in `backpack_data`; they are now captured into a single map and written in one transaction.
- **Brand-new containers no longer cost a query each** — the join prefetch now records which UUIDs it queried, so a UUID that came back without a row is known absent and the restore takes its "missing" branch without a second SELECT on the main thread.
- **The mod's SavedData is no longer polluted by snapshots** — reading a container through `getOrCreateBackpackContents` inserted an empty entry and marked the SavedData dirty. The non-creating probe leaves it untouched.
- **Dead death-time curios cache removed** — it serialized every player's curios on each logout, death and shutdown into a map whose only reader had been unreachable for several releases. Pure work on the hot paths.
- **Auto-save queue holds UUIDs, not entities** — queueing `ServerPlayer` references kept a disconnected player's whole object graph (inventory, container menus, level links) reachable for up to a full auto-save cycle. Resolution through the PlayerList at drain time is O(1) and always yields the live entity.
- **Dead code removed** — the unreachable legacy store/restore paths in `ModsSupport` and `ModCompatSync`, the curios cache, `alterColumnIfNeeded`, and the unused `JDBCsetUp.update` helper.

### Changed (English first)

- **Sync toggles are now symmetric** — `sync_backpacks` and `sync_refined_storage` gated the restore side only, so a server with the toggle off kept publishing container blobs it never read back and its stale local copy eventually overwrote everyone else's. Both halves are gated now.
- **`join_peer_alive_max_wait_seconds` changes join behaviour on a live peer.** With its default of 600 s the poll budget (`join_poll_max_attempts` × `join_poll_interval_ms`) runs out first and the player is asked to reconnect instead of taking ownership from a peer that may still be committing. Set it to 15-30 to restore a fast ghost-session takeover, accepting the duplication risk the key documents.

### Correctifs (miroir français)

- **Duplication de backpack quand un conteneur est vidé (#238)** — Sophisticated Backpacks garde le contenu d'un backpack porté dans une SavedData indexée par l'UUID du conteneur, et `getOrCreateBackpackContents` est un `computeIfAbsent` : interroger un conteneur que PlayerSync n'avait jamais chargé créait silencieusement une entrée vide. Le chemin de sauvegarde ne pouvait donc pas distinguer « le joueur a vidé ce backpack » de « ce serveur ne l'a jamais vu », et un garde annulait l'écriture dès que la base contenait encore des données. Vider un backpack dans un coffre puis se reconnecter réinjectait l'ancien contenu — les objets existaient alors aux deux endroits. Sauvegarde et restauration suivent désormais un protocole explicite : PlayerSync mémorise les conteneurs réellement établis pour une session (`StorageOwnership`), lit la SavedData du mod via une sonde qui ne crée rien, et écrit une pierre tombale vide que la restauration suivante reflète en effaçant sa copie locale. Un conteneur que ce serveur n'a jamais chargé n'est jamais écrit, il ne peut donc plus écraser des données plus fraîches non plus.
- **Disques Refined Storage 2 vidés après un changement de serveur** — PlayerSync résolvait le `createCodec(Runnable)` privé de RS2 une fois et mettait en cache le codec obtenu avec un listener vide. Ce Runnable est le listener de changement intégré à chaque stockage décodé par le codec (le constructeur du dépôt passe `this::markAsChanged`) : chaque disque restauré par PlayerSync revenait donc sourd. RS2 ne marquait plus sa SavedData modifiée quand le joueur utilisait ce disque, la sauvegarde du monde ignorait le fichier, et tout ce qui avait été écrit depuis le transfert disparaissait au redémarrage suivant. Seul le handle réflexif est mis en cache maintenant ; le codec est reconstruit par dépôt avec un listener `markAsChanged` vivant.
- **Disques Refined Storage 2 silencieusement non sauvegardés** — l'encodage tournait sur le thread d'écriture en arrière-plan, lisant le `StorageRepository` vivant pendant que le main thread pouvait le modifier. Un échec d'encodage était logué en DEBUG puis ignoré : le disque n'atteignait jamais la base et le joueur arrivait sur le serveur suivant avec un disque vide. L'encodage se fait maintenant sur le main thread, selon le même schéma snapshot-puis-écriture que les backpacks et Sophisticated Storage, et un échec est logué en erreur avec l'identifiant du disque.
- **Les conteneurs portés dans des slots Curios n'étaient jamais synchronisés** — les collecteurs Sophisticated Storage et disques RS2 ne parcouraient que l'inventaire vanilla et l'ender chest. Un shulker ou un disque rangé dans un slot ceinture / dos / charme n'était ni sauvegardé ni restauré, et son contenu divergeait entre serveurs. Les trois collecteurs partagent désormais une seule définition de « tout ce que le joueur porte » : inventaire, armure, main secondaire, ender chest et slots Curios.
- **`join_peer_alive_max_wait_seconds` était documentée mais jamais lue** — le protocole de connexion réclamait la propriété à un pair VIVANT après 2 secondes codées en dur, exactement le comportement que le commentaire de la clé décrit comme risqué. Réclamer la propriété fait échouer le garde `last_server` de toute écriture ultérieure du pair : ce qu'il avait enregistré après la réclamation (un ramassage, un drop, un dépôt) est perdu alors que le monde contient toujours l'entité correspondante. La clé s'applique enfin ; sa valeur par défaut documentée (600 s = jamais de réclamation forcée sur un pair vivant) est effective.
- **sync.log pouvait faire croître la heap sans limite** — la file d'écriture était non bornée alors que le flush drainait au plus 100 lignes toutes les 500 ms. Une panne de base produit bien plus que 200 lignes/s, le retard grandissait donc indéfiniment. La file est plafonnée à 20 000 lignes, le débordement est compté et signalé dans le log lui-même, et le lot de drainage suit la cadence.
- **Dernières entrées de log perdues à l'arrêt** — `shutdown()` ne faisait qu'une passe de flush : lors d'un arrêt chargé, les dernières entrées (les résultats de sauvegarde dont un admin a besoin après un incident) étaient perdues. Le drainage est maintenant complet.
- **NPE quand une sauvegarde croise l'arrêt du serveur** — `getConnection` lisait le champ du pool deux fois, laissant `shutdownPool()` le mettre à null entre le garde et l'appel. Les appelants attrapent `SQLException`, pas `NullPointerException` : l'échec remontait en erreur non gérée. Le volatile est lu une seule fois.
- **Un MySQL mort mais connecté pouvait figer tous les chemins de sauvegarde** — aucun socket timeout n'était défini : une requête vers un hôte qui meurt avec la connexion TCP à moitié ouverte bloquait son worker jusqu'à expiration du keepalive OS. Nouvelle clé `jdbc_socket_timeout_seconds` (60 par défaut).

### Ajouts (miroir français)

- **Support de Corail Tombstone** — Tombstone stocke connaissance, alignement, perks et savoir du Gardien dans le tag de données persistantes du joueur (`PlayerPersisted → tb_player_tag`) et écrit à chaque setter. PlayerSync ne synchronisait que les attachements NeoForge : un joueur changeant de serveur arrivait avec toute sa progression Tombstone réinitialisée. Le tag persistant est désormais répliqué, ce qui couvre aussi les nombreux autres mods utilisant encore ce stockage. Piloté par `sync_persistent_data` (true par défaut) avec une `persistent_data_blacklist` pour les clés liées à un monde. Les tombes restent dans le monde où le joueur est mort ; c'est une propriété du mod, pas quelque chose qu'une synchronisation peut déplacer.
- **Support d'Applied Energistics 2** — les cellules de stockage AE2 gardent leur contenu dans des composants d'item (`ae2:storage_cell_inv`) : il voyage donc avec la sérialisation de l'inventaire. Cette version vérifie et déclare ce chemin au lieu de le laisser au hasard. Les cellules spatiales et les liens sans fil restent attachés au monde qui les possède.
- **Sentinelle d'intégrité des composants d'item** — tout ce qu'un mod moderne garde « dans » un item est un DataComponent (l'inventaire d'une cellule AE2, le `minecraft:container` d'un shulker, les affixes Apotheosis). Si l'un d'eux disparaissait pendant une restauration, l'item arrivait correct en apparence et simplement vide. PlayerSync compare maintenant les composants déclarés par le tag stocké à ceux que porte l'item désérialisé et signale l'item et le composant exacts, au lieu de laisser un admin face à « ma cellule est revenue vide ».
- **`/playersync compat`** — liste toutes les intégrations connues de PlayerSync, la présence du mod, le mécanisme qui porte ses données et l'état de son toggle. Liste aussi les mods connus absents ici, ce à quoi ressemble une liste de mods asymétrique entre deux serveurs d'un même réseau. Ne touche pas la base, donc reste utilisable pendant qu'on diagnostique la base. Le même rapport est affiché une fois au démarrage, avec un avertissement pour tout mod installé dont le toggle est désactivé.

### Performance (miroir français)

- **Sophisticated Storage et les disques RS2 rejoignent l'auto-save échelonnée** — ils n'étaient persistés qu'au logout et à l'arrêt : un crash brutal perdait tout ce qu'un joueur avait déplacé dans un shulker ou un disque depuis sa connexion. Le coût reste borné : un joueur par tick, et les blobs inchangés sont toujours ignorés par leur hash par UUID.
- **Une transaction groupée par sauvegarde au lieu de trois** — les blobs backpack, Sophisticated Storage et RS2 vivent tous dans `backpack_data` ; ils sont désormais capturés dans une seule map et écrits en une transaction.
- **Les conteneurs neufs ne coûtent plus une requête chacun** — le prefetch de connexion mémorise les UUID interrogés : un UUID revenu sans ligne est connu absent et la restauration prend sa branche « absent » sans second SELECT sur le main thread.
- **La SavedData du mod n'est plus polluée par les snapshots** — lire un conteneur via `getOrCreateBackpackContents` y insérait une entrée vide et marquait la SavedData modifiée. La sonde sans création la laisse intacte.
- **Cache curios de mort supprimé** — il sérialisait les curios de chaque joueur à chaque logout, mort et arrêt dans une map dont le seul lecteur était inatteignable depuis plusieurs versions. Du travail pur sur les chemins chauds.
- **La file d'auto-save contient des UUID, pas des entités** — mettre en file des `ServerPlayer` gardait accessible tout le graphe d'objets d'un joueur déconnecté (inventaire, menus, liens de niveau) pendant un cycle complet. La résolution via la PlayerList au drainage est en O(1) et donne toujours l'entité vivante.
- **Code mort supprimé** — les anciens chemins store/restore inatteignables de `ModsSupport` et `ModCompatSync`, le cache curios, `alterColumnIfNeeded` et l'utilitaire inutilisé `JDBCsetUp.update`.

### Modifications (miroir français)

- **Les toggles de synchronisation sont symétriques** — `sync_backpacks` et `sync_refined_storage` ne gardaient que la restauration : un serveur toggle désactivé continuait à publier des blobs de conteneurs qu'il ne relisait jamais, et sa copie locale périmée finissait par écraser celle des autres. Les deux moitiés sont gardées.
- **`join_peer_alive_max_wait_seconds` modifie le comportement de connexion face à un pair vivant.** Avec sa valeur par défaut de 600 s, le budget de poll (`join_poll_max_attempts` × `join_poll_interval_ms`) s'épuise d'abord et il est demandé au joueur de se reconnecter, plutôt que de prendre la propriété à un pair qui peut encore être en train de committer. Réglez-la à 15-30 pour retrouver une reprise rapide des sessions fantômes, en acceptant le risque de duplication que la clé documente.

---

## [2.1.6] - 2026-06-09 (full audit: server performance + security + dup hardening)

### Performance (English first)

- **Executor pool was pinned at 4 threads** — Standard `ThreadPoolExecutor` semantics only spawn threads beyond `corePoolSize` when the work queue is FULL; the 4..16 config therefore never created thread #5 until 512 tasks were backlogged. Every save path (logout, auto-save, death, shutdown) funneled through 4 workers. Now `core == max == 16` with `allowCoreThreadTimeOut(true)` — real 16-wide parallelism, idle threads still reaped after 30s.
- **Main thread can no longer execute blocking DB work under load** — `CallerRunsPolicy` ran rejected tasks inline on the submitting thread; for tasks submitted from the server thread (joins, tick saves) that meant full DB transactions — or doPlayerJoin's up-to-60s poll — freezing ticks under queue overflow. New rejection policy: background submitters keep classic CallerRuns backpressure, main-thread submissions divert to a dedicated single-thread overflow lane. No save is ever dropped.
- **`SELECT *` removed from the join path** — the join read pulled the `advancements` MEDIUMBLOB (hundreds of KB to MB on modpacks) on every join and discarded it (`onDataPackSyncEvent` fetches it separately). Explicit 10-column projection now.
- **Advancements SELECT off the main thread** — `onDatapackSyncEvent` ran a synchronous MySQL round-trip on the main thread per join. The SELECT now runs on the executor; only the file write + `reload()` hop back to the main thread.
- **New-player init no longer blocks the main thread** — the first-join path ran a synchronous INSERT plus one REPLACE per backpack/SS/RS2 item inside `server.execute()` (worst case 10s `connectionTimeout` stall per statement). Converted to the established snapshot-on-main / write-on-executor pattern; the legacy `store()` method is removed. The `player_synced` tag is added only after the INSERT lands.
- **Backpack write amplification eliminated** — the snapshot hash-skip did not cover backpack/SS MEDIUMBLOBs: every effective auto-save rewrote every blob even when unchanged (the dominant write volume), and conversely a change INSIDE a backpack was skipped when the core hash matched. New per-storage-UUID hash skips unchanged blobs on auto-save paths AND persists backpack-only changes; logout/shutdown/emergency keep always-write semantics.
- **Save batch reduced from 9 to 5 statements** — curios / mod_player_data writes used UPDATE + `INSERT IGNORE...SELECT` pairs (each blob bound twice). Replaced by single guarded `INSERT ... ON DUPLICATE KEY UPDATE` upserts that preserve the `last_server` guard. `REPLACE INTO backpack_data` (InnoDB delete+insert) became an upsert too.
- **`rewriteBatchedStatements` actually engages now** — `executeBatchTransaction` groups consecutive identical statements into JDBC `addBatch()`/`executeBatch()` so Connector/J performs true multi-row rewrites (N backpack rows = 1 round-trip). Unique-SQL entries (the guarded core UPDATE whose `counts[0]` callers check) keep exact per-statement counts.
- **3 mod-data SELECTs per join collapsed into 1** — accessories / cosmeticarmor / neoforge_attachments were read with three sequential round-trips on the same uuid; a single `WHERE uuid=?` range scan on the (uuid, mod_id) PK now returns all rows.
- **Unbounded advancements cache fixed** — the PHASE 17 file cache retained the FULL advancements JSON for every player that ever joined (hundreds of MB over weeks on a hub). Entries are now evicted on logout via `removePlayerLock`.
- **ReviveMe reflection cached** — `isReviveMeFallen` resolved `Class.forName` + 2× `getMethod` on every call (every logout, every join, plus re-invocations inside log statements). Handles are now resolved once and cached; call sites pass the booleans down instead of re-invoking.
- **HikariCP config keys actually applied** — `hikari_pool_max_size` / `hikari_leak_threshold_ms` were documented and displayed by `/playersync status` but `initPool()` hardcoded 15/25000. They are now read (with safe fallbacks); `PoolStatsReporter` thresholds derive from the same config instead of hardcoded 14/15 and 400/512.
- **Index added for cleanup queries** — `player_data` had only the uuid PK; crash-recovery / clearorphans / peerkill queries full-scanned the table (with gap locks). Idempotent startup migration adds `idx_online_server (online, last_server)`.
- **Admin commands moved off the main thread** — Brigadier executes handlers on the server thread; status/info/dump/wipe/orphans/clearorphans/peers/peerkill/cleanup/inventory each ran 1-3 synchronous JDBC calls there (up to 10s stall each on a slow DB). All DB-touching command bodies now run on the executor and deliver chat output back via `server.execute()`. Item deserialization for `inventory` stays on the main thread (registry access).
- **Staggered auto-save skips disconnected players** — players who logged out while queued were still snapshotted (entity retains the `player_synced` tag) and burned a DB round-trip before the online=0 guard caught it; `hasDisconnected()` check added.

### Fixed (English first)

- **MySQL credential disclosure to a rogue/MITM server** — `allowPublicKeyRetrieval=true` was hardcoded while `use_ssl` defaults to false: with `caching_sha2_password` over a non-TLS link, Connector/J RSA-encrypts the password with WHATEVER public key the server presents — a DNS-spoofed or MITM'd endpoint could recover the DB password. The flag is now appended only when `use_ssl=true` or the host is loopback (the default localhost config keeps working unchanged); a clear WARN explains the remediation for remote no-TLS setups.
- **Log injection + log-flood via item NBT** — item NBT contains player-authored content (anvil renames, book pages) and SNBT does not escape raw newlines, so logging payloads verbatim let a crafted book forge multi-line entries in `latest.log` (the file carrying `[admin-dump]`/`[admin-wipe]` audit records); one WARN also dumped the full compound tag for every placeholder item on every join. All payload logging now goes through a 256-char, control-character-neutralizing preview helper; the per-placeholder dump is removed.
- **Zip-bomb OOM via DB blobs** — `deserializeBinaryBase64Tag` used `NbtAccounter.unlimitedHeap()`: a crafted/corrupt row (gzip ratios up to ~1000×) could allocate multi-GB tags. Decompression is now capped at 64 MB (far beyond any legitimate payload; writes are already capped at 10 MB serialized).
- **Latent SQL-injection surface removed** — the `String.format`-based `executeQuery`/`executeUpdate(String, Object...)` helpers (zero data-bearing callers, but one future misuse away from injection) are deleted; DDL goes through a single-arg `executeUpdate(String)`, data through the `?`-placeholder variants.
- **sync.log rotation now actually runs** — rotation executed only at startup, so a long session grew the file without bound; the flush thread re-checks every ~10s. The documented `log_rotation_size_mb` / `log_rotation_max_files` config keys are finally read instead of hardcoded constants.

### Changed (English first)

- **Destructive admin commands now require permission level 3** — `/playersync wipe|resync|clearorphans|peerkill|cleanup` were gated at level 2, the level command blocks and datapack functions execute at — any player able to place a command block could wipe any player's cross-server data. Level 3 excludes command blocks/datapacks while keeping console, RCON and full-op access. Read-only commands stay at level 2.
- **Dead code removed** — unused `peerHeartbeatAgeMs`, the legacy `store()` method, and the format-string SQL helpers.

### Performance (miroir français)

- **Le pool d'exécution était figé à 4 threads** — La sémantique standard de `ThreadPoolExecutor` ne crée des threads au-delà de `corePoolSize` que lorsque la queue est PLEINE ; la config 4..16 ne créait donc jamais le thread n°5 avant 512 tâches en attente. Tous les chemins de sauvegarde passaient par 4 workers. Désormais `core == max == 16` avec `allowCoreThreadTimeOut(true)` — vrai parallélisme à 16, les threads inactifs sont toujours libérés après 30s.
- **Le main thread ne peut plus exécuter de travail DB bloquant sous charge** — `CallerRunsPolicy` exécutait les tâches rejetées sur le thread soumetteur ; pour les tâches du thread serveur cela signifiait des transactions DB complètes — ou le poll de 60s de doPlayerJoin — gelant les ticks. Nouvelle politique : les soumetteurs background gardent la contre-pression CallerRuns classique, les soumissions du main thread sont déviées vers une voie de débordement dédiée. Aucune sauvegarde n'est jamais perdue.
- **`SELECT *` supprimé du chemin de join** — la lecture tirait le MEDIUMBLOB `advancements` (centaines de Ko à plusieurs Mo) à chaque join pour le jeter (`onDataPackSyncEvent` le récupère séparément). Projection explicite de 10 colonnes.
- **SELECT advancements hors du main thread** — `onDatapackSyncEvent` faisait un aller-retour MySQL synchrone sur le main thread par join. Le SELECT tourne sur l'executor ; seuls l'écriture fichier + `reload()` reviennent au main thread.
- **L'init nouveau-joueur ne bloque plus le main thread** — le premier join exécutait un INSERT synchrone plus un REPLACE par backpack/SS/RS2 dans `server.execute()` (pire cas 10s de stall par statement). Converti au pattern snapshot-main / write-executor ; la méthode legacy `store()` est supprimée. Le tag `player_synced` n'est ajouté qu'après l'INSERT.
- **Amplification d'écriture backpack éliminée** — le hash-skip ne couvrait pas les MEDIUMBLOBs backpack/SS : chaque auto-save effective réécrivait tous les blobs même inchangés, et inversement un changement DANS un backpack était ignoré si le hash core était identique. Nouveau hash par UUID de stockage : skip des blobs inchangés en auto-save ET persistance des changements backpack-only ; logout/shutdown/emergency gardent l'écriture inconditionnelle.
- **Batch de sauvegarde réduit de 9 à 5 statements** — les écritures curios / mod_player_data utilisaient des paires UPDATE + `INSERT IGNORE...SELECT` (chaque blob lié deux fois). Remplacées par des upserts `INSERT ... ON DUPLICATE KEY UPDATE` gardés qui préservent le guard `last_server`. `REPLACE INTO backpack_data` (delete+insert InnoDB) devient un upsert aussi.
- **`rewriteBatchedStatements` s'active enfin** — `executeBatchTransaction` groupe les statements identiques consécutifs via `addBatch()`/`executeBatch()` pour de vrais multi-row rewrites (N rows backpack = 1 aller-retour). Les entrées à SQL unique (l'UPDATE core gardé dont les appelants vérifient `counts[0]`) gardent des compteurs exacts.
- **3 SELECT mod-data par join fusionnés en 1** — accessories / cosmeticarmor / neoforge_attachments étaient lus en trois allers-retours séquentiels ; un seul range scan `WHERE uuid=?` sur la PK (uuid, mod_id) retourne tout.
- **Cache advancements non borné corrigé** — le cache fichier PHASE 17 retenait le JSON complet de chaque joueur jamais connecté (centaines de Mo sur un hub). Les entrées sont évincées au logout via `removePlayerLock`.
- **Réflexion ReviveMe cachée** — `isReviveMeFallen` résolvait `Class.forName` + 2× `getMethod` à chaque appel (chaque logout, chaque join, plus les ré-invocations dans les logs). Handles résolus une fois et cachés ; les sites d'appel passent les booléens au lieu de ré-invoquer.
- **Les clés de config HikariCP sont enfin appliquées** — `hikari_pool_max_size` / `hikari_leak_threshold_ms` étaient documentées et affichées par `/playersync status` mais `initPool()` codait 15/25000 en dur. Elles sont maintenant lues ; les seuils de `PoolStatsReporter` dérivent de la même config.
- **Index ajouté pour les requêtes de cleanup** — `player_data` n'avait que la PK uuid ; crash-recovery / clearorphans / peerkill scannaient toute la table (avec gap locks). Migration idempotente au démarrage : `idx_online_server (online, last_server)`.
- **Commandes admin sorties du main thread** — Brigadier exécute les handlers sur le thread serveur ; status/info/dump/wipe/orphans/clearorphans/peers/peerkill/cleanup/inventory y faisaient 1-3 appels JDBC synchrones (jusqu'à 10s de stall chacun). Tous les corps de commande DB tournent sur l'executor et renvoient la sortie chat via `server.execute()`. La désérialisation d'items pour `inventory` reste sur le main thread (accès registres).
- **L'auto-save échelonnée saute les joueurs déconnectés** — les joueurs partis pendant qu'ils étaient en file étaient quand même snapshotés et brûlaient un aller-retour DB avant que le guard online=0 ne les attrape ; check `hasDisconnected()` ajouté.

### Correctifs (miroir français)

- **Divulgation du mot de passe MySQL à un serveur pirate/MITM** — `allowPublicKeyRetrieval=true` était codé en dur alors que `use_ssl` est false par défaut : avec `caching_sha2_password` sans TLS, Connector/J chiffre le mot de passe avec N'IMPORTE QUELLE clé publique présentée par le serveur — un endpoint MITM pouvait récupérer le mot de passe DB. Le flag n'est ajouté que si `use_ssl=true` ou si l'hôte est loopback (la config localhost par défaut fonctionne sans changement) ; un WARN clair explique la remédiation pour les setups distants sans TLS.
- **Injection de logs + flood via NBT d'items** — le NBT contient du contenu écrit par les joueurs (renommages d'enclume, pages de livres) et le SNBT n'échappe pas les retours à la ligne : un livre forgé pouvait injecter de fausses entrées multi-lignes dans `latest.log` (le fichier qui porte les traces d'audit `[admin-dump]`/`[admin-wipe]`) ; un WARN dumpait aussi le tag complet pour chaque item placeholder à chaque join. Tout le logging de payload passe par un helper de prévisualisation (256 chars, caractères de contrôle neutralisés) ; le dump par placeholder est supprimé.
- **OOM par zip-bomb via blobs DB** — `deserializeBinaryBase64Tag` utilisait `NbtAccounter.unlimitedHeap()` : une row forgée/corrompue (ratios gzip jusqu'à ~1000×) pouvait allouer des tags de plusieurs Go. Décompression plafonnée à 64 Mo.
- **Surface d'injection SQL latente supprimée** — les helpers `executeQuery`/`executeUpdate(String, Object...)` à base de `String.format` (zéro appelant avec données, mais à un mésusage de l'injection) sont supprimés ; le DDL passe par `executeUpdate(String)` mono-argument, les données par les variantes à placeholders `?`.
- **La rotation de sync.log tourne vraiment** — la rotation ne s'exécutait qu'au démarrage, donc une longue session faisait grossir le fichier sans limite ; le thread de flush revérifie toutes les ~10s. Les clés documentées `log_rotation_size_mb` / `log_rotation_max_files` sont enfin lues.

### Modifications (miroir français)

- **Les commandes admin destructives exigent le niveau de permission 3** — `/playersync wipe|resync|clearorphans|peerkill|cleanup` étaient au niveau 2, celui des command blocks et des fonctions datapack — tout joueur capable de poser un command block pouvait wiper les données cross-serveur de n'importe qui. Le niveau 3 exclut command blocks/datapacks tout en gardant console, RCON et full-op. Les commandes en lecture seule restent au niveau 2.
- **Code mort supprimé** — `peerHeartbeatAgeMs` inutilisé, la méthode legacy `store()`, et les helpers SQL à format-string.

---

## [2.1.6] - 2026-05-21 (r7)

### Fixed (English first)

- **Revive-disconnect dup — the `dieOnDisconnect` path (r7)** — r6 fixed the case where a fallen player reconnects STILL fallen, but the dup came back for the more common config. Decompiling `revive_me-1.21.1-5.7.14` (`CapabilityEvents.onLogout`) + `corpse-neoforge-1.21.1-1.1.13` (`DeathEvents`) revealed the real mechanism: Revive Me's `onLogout` handler, when the config `dieOnDisconnect` is true, calls `FallenData.forceDeath()` **on disconnect** — applying lethal damage that fires `LivingDeathEvent` → `LivingDropsEvent`, which the Corpse mod turns into a corpse holding the full inventory (plus curios / cosmetics via `corpsecurioscompat` / `cosmeticcorpsecompat`). Because Revive Me's `onLogout` and PlayerSync's `onPlayerLogout` are both at NORMAL priority, their order is undefined — and whenever PlayerSync ran first it captured and saved the still-attached pre-death inventory, which the next join restored alongside the corpse = duplication. r6's join-side skip never triggered because the reconnecting player is no longer "fallen" (they were force-killed). r7 adds the matching logout-side guard: `onPlayerLogout` now detects `isReviveMeFallen(player) || player.isDeadOrDying()` (exact, via Revive Me's `FallenData`) and routes to the new `handleFallenLogout` — which clears every item-bearing DB column (inventory / armor / left_hand / cursors / curios / accessories / cosmetic_armor) so the corpse is the single source of truth, regardless of handler order. Gated on the `keepInventory` game rule being OFF (with it ON, death drops nothing and forms no corpse — clearing would destroy the player's items, so the normal save runs instead). r6's join-side skip is kept for the `dieOnDisconnect=false` path where the player reconnects still fallen.

### Correctifs (r7 — French mirror)

- **Dup revive-déconnexion — le chemin `dieOnDisconnect` (r7)** — r6 corrigeait le cas où un joueur fallen se reconnecte ENCORE fallen, mais la dup revenait pour la config la plus courante. La décompilation de `revive_me-1.21.1-5.7.14` (`CapabilityEvents.onLogout`) + `corpse-neoforge-1.21.1-1.1.13` (`DeathEvents`) a révélé le vrai mécanisme : le handler `onLogout` de Revive Me, quand la config `dieOnDisconnect` est activée, appelle `FallenData.forceDeath()` **à la déconnexion** — applique des dégâts létaux qui firent `LivingDeathEvent` → `LivingDropsEvent`, que le mod Corpse transforme en cadavre contenant l'inventaire complet (+ curios / cosmétiques via `corpsecurioscompat` / `cosmeticcorpsecompat`). Comme `onLogout` de Revive Me et `onPlayerLogout` de PlayerSync sont tous deux en priorité NORMAL, leur ordre est indéfini — et chaque fois que PlayerSync passait en premier, il capturait et sauvegardait l'inventaire pré-mort encore attaché, que le prochain join restaurait à côté du cadavre = duplication. Le skip côté-join de r6 ne se déclenchait jamais car le joueur qui se reconnecte n'est plus "fallen" (il a été force-tué). r7 ajoute la garde côté-logout correspondante : `onPlayerLogout` détecte maintenant `isReviveMeFallen(player) || player.isDeadOrDying()` (exact, via `FallenData` de Revive Me) et route vers le nouveau `handleFallenLogout` — qui vide toutes les colonnes DB porteuses d'items (inventory / armor / left_hand / cursors / curios / accessories / cosmetic_armor) pour que le cadavre soit la source unique de vérité, quel que soit l'ordre des handlers. Conditionné à la game rule `keepInventory` désactivée (avec elle activée, la mort ne drop rien et ne forme pas de cadavre — vider détruirait les items du joueur, donc la sauvegarde normale tourne à la place). Le skip côté-join de r6 est conservé pour le chemin `dieOnDisconnect=false` où le joueur se reconnecte encore fallen.

---

## [2.1.6] - 2026-05-20 (r6)

### Fixed (English first)

- **Revive-disconnect dup — definitive fix via exact ReviveMe state detection (r6)** — r2–r5 tried to detect the "downed" state with logout-side heuristics (canceled-`LivingDeathEvent` tracking, HP thresholds, infinite-effect signatures). Every variant either missed the state (dup returned) or false-positived (inventory wrongly cleared). Root cause finally identified by decompiling `revive_me-1.21.1-5.7.14.jar`: Revive Me holds a downed player in a "fallen" state exposed by `invoker54.reviveme.common.capability.FallenData` (a NeoForge AttachmentType `revive_me:fallen_data`), it **pauses the fall timer on logout** and resumes it on reconnect. The dup was a race in `doPlayerJoin`: it restored the DB inventory AFTER the resumed timer finalized the death and a corpse/gravestone mod had already captured the items. r6 replaces all heuristics with an **exact** check — new `isReviveMeFallen(player)` reflectively calls `FallenData.get(player).isFallen()` (zero false positives: the player is fallen iff Revive Me says so). `doPlayerJoin` now **skips the entire DB data apply** when the rejoining player is still fallen (or has already died during the join delay — `isDeadOrDying()` guard covers the race), leaving the vanilla `.dat` inventory in place as the single source of truth. A successful revive is then captured by the next auto-save / logout-save; a finalized death is captured by `onPlayerRespawn` (empty inventory → DB). No dup, no item loss, no heuristic. All r2–r5 logout-side machinery removed (`deathCanceledRecently` map, `onPlayerDeathAttempt`/`onPlayerHeal` hooks, `handleReviveCanceledLogout`, `writeReviveLogoutClearItemsToDB`, auto-save tracking-clear) — the logout save is now unchanged from the pre-r2 baseline.

### Correctifs (r6 — French mirror)

- **Dup revive-déconnexion — correctif définitif via détection exacte de l'état ReviveMe (r6)** — r2–r5 tentaient de détecter l'état "downed" avec des heuristiques côté-logout (tracking de `LivingDeathEvent` annulé, seuils HP, signatures d'effets infinis). Chaque variante soit ratait l'état (dup revenait), soit false-positivait (inventaire vidé à tort). Cause racine enfin identifiée en décompilant `revive_me-1.21.1-5.7.14.jar` : Revive Me maintient un joueur downed dans un état "fallen" exposé par `invoker54.reviveme.common.capability.FallenData` (un AttachmentType NeoForge `revive_me:fallen_data`), il **met le timer de chute en pause au logout** et le reprend au reconnect. La dup était une race dans `doPlayerJoin` : il restaurait l'inventaire DB APRÈS que le timer repris finalise la mort et qu'un mod corpse/gravestone ait déjà capturé les items. r6 remplace toutes les heuristiques par un check **exact** — nouveau `isReviveMeFallen(player)` appelle réflexivement `FallenData.get(player).isFallen()` (zéro false positive : le joueur est fallen si et seulement si Revive Me le dit). `doPlayerJoin` **skip maintenant tout l'apply des données DB** quand le joueur qui rejoint est encore fallen (ou est déjà mort pendant le délai de join — le guard `isDeadOrDying()` couvre la race), laissant l'inventaire `.dat` vanilla en place comme source unique de vérité. Un revive réussi est ensuite capturé par la prochaine auto-save / logout-save ; une mort finalisée est capturée par `onPlayerRespawn` (inventaire vide → DB). Pas de dup, pas de perte d'items, pas d'heuristique. Toute la machinerie logout-side r2–r5 est supprimée (`deathCanceledRecently`, hooks `onPlayerDeathAttempt`/`onPlayerHeal`, `handleReviveCanceledLogout`, `writeReviveLogoutClearItemsToDB`, clear de tracking dans l'auto-save) — la sauvegarde logout est de nouveau identique à la baseline pré-r2.

---

## [2.1.6] - 2026-05-20 (r5)

### Fixed (English first)

- **Inventory disappears after a revive + deco/reco — r5 hardens detection against false positives** — A player reported losing their inventory on disconnect/reconnect 10 minutes after dying. The r4 detection had two false-positive paths: (a) the heuristic (infinite-duration effect + HP < 50%) fired for any player wearing a long-lived effect from Aether / Apotheosis / Iron's Spellbooks / Ars Nouveau / etc. who happened to disconnect with sub-50% HP (after combat or simply not yet regenerated post-revive). (b) The 2-minute TTL on the canceled-death tracking expired before the player either healed enough to clear it (`onPlayerHeal` required ≥80% maxHealth) or hit the auto-save loop. r5 removes the heuristic entirely, tightens the logout-time check to `HP ≤ 1.0 OR isDeadOrDying()` (matches the typical revive-mod downed-state clamp at exactly 1 HP), drops the `onPlayerHeal` clear threshold to `HP > 1.0` so any non-trivial heal ends the tracking, adds an explicit tracking-clear in the auto-save loop (every 5 minutes, players with HP > 1.0 get the entry dropped), and extends the TTL to 1 hour as a safety net for the rare path where none of the explicit clears fire. Combined, the detection now triggers ONLY when the player is genuinely still in a downed-state disconnect at the moment of logout — never on a legitimate post-revive disconnect.

### Correctifs (r5 — French mirror)

- **Inventaire qui disparait après un revive + deco/reco — r5 durcit la détection contre les false positives** — Un joueur a rapporté avoir perdu son inventaire à la deco/reco 10 minutes après être mort. La détection r4 avait deux chemins de false-positive : (a) l'heuristique (effet infinite-duration + HP < 50%) firait pour tout joueur portant un effet long-lived d'Aether / Apotheosis / Iron's Spellbooks / Ars Nouveau / etc. qui se déconnectait avec moins de 50% HP (après combat ou simplement pas encore régénéré post-revive). (b) Le TTL de 2 minutes sur le tracking de mort-annulée expirait avant que le joueur soit soigné assez pour clear le tracking (`onPlayerHeal` exigeait ≥80% maxHealth) ou que la boucle d'auto-save fasse son cycle. r5 supprime entièrement l'heuristique, durcit le check au logout à `HP ≤ 1.0 OU isDeadOrDying()` (correspond au clamp typique des mods de revive à exactement 1 HP en état downed), baisse le seuil de clear `onPlayerHeal` à `HP > 1.0` pour que tout heal non-trivial termine le tracking, ajoute un clear explicite du tracking dans la boucle auto-save (toutes les 5 minutes, les joueurs avec HP > 1.0 voient leur entrée droppée), et étend le TTL à 1 heure en filet de sécurité pour le rare chemin où aucun clear explicite ne fire. Combiné, la détection ne se déclenche QUE quand le joueur est vraiment encore en état downed-disconnect au moment du logout — jamais sur une déconnexion légitime post-revive.

---

## [2.1.6] - 2026-05-20 (r4)

### Fixed (English first)

- **Item dup on revive-disconnect — mod-slot extension (r4)** — r3 fixed the main inventory / armor / off-hand / cursor dup but the `writeReviveLogoutClearItemsToDB` clear-list was limited to the `player_data` row. Curios slots, Accessories slots (used by The Aether), and Cosmetic Armor Reworked slots are stored in separate tables (`curios.curios_item`, `mod_player_data.data_value` for `mod_id IN ('accessories','cosmeticarmor')`), and the corpse mod's curios/accessories compat catches their items into the corpse on the post-disconnect death finalize — so they were still dup'ing on the next join. r4 extends the revive-logout batch to also clear those columns (set to the empty-map encoding `{}` which the `apply*FromData` functions interpret as "no data, leave slots empty"). NeoForge attachments (`mod_id='neoforge_attachments'`) are deliberately left untouched: they hold per-player progression (Aether `AETHER_PLAYER` — portals, darts, flight timer, life shards; Apotheosis `WORLD_TIER`; Apothic Attributes `AUX_DMG_TRACKER`; Ars Nouveau mana; Iron's Spellbooks mana; etc.), not items. All clears run in the same `executeBatchTransaction` as the core `player_data` UPDATE, so they only commit when the cross-server `last_server` guard passes.

### Correctifs (r4 — French mirror)

- **Dup items revive-disconnect — extension slots mod (r4)** — r3 corrigeait la dup de l'inventaire principal / armure / main secondaire / curseur mais la clear-list de `writeReviveLogoutClearItemsToDB` se limitait à la row `player_data`. Les slots Curios, Accessories (utilisés par The Aether), et Cosmetic Armor Reworked sont stockés dans des tables séparées (`curios.curios_item`, `mod_player_data.data_value` pour `mod_id IN ('accessories','cosmeticarmor')`), et le compat curios/accessories du mod corpse capture leurs items dans le cadavre à la finalisation de mort post-déconnexion — donc ils dupliquaient toujours au prochain join. r4 étend le batch revive-logout pour clear ces colonnes aussi (set à l'encodage map vide `{}` que les fonctions `apply*FromData` interprètent comme "pas de données, laisser slots vides"). Les attachments NeoForge (`mod_id='neoforge_attachments'`) restent volontairement intouchés : ils contiennent de la progression par joueur (Aether `AETHER_PLAYER` — portails, dards, timer de vol, life shards ; Apotheosis `WORLD_TIER` ; Apothic Attributes `AUX_DMG_TRACKER` ; Ars Nouveau mana ; Iron's Spellbooks mana ; etc.), pas des items. Tous les clears tournent dans le même `executeBatchTransaction` que l'UPDATE core `player_data`, donc ils ne commit que quand le guard cross-server `last_server` passe.

---

## [2.1.6] - 2026-05-20 (r3)

### Fixed (English first)

- **Item dup on revive-disconnect — r2 still leaked (r3)** — The r2 fix detected canceled `LivingDeathEvent` via a programmatic listener at LOWEST priority + a heuristic (infinite-duration effects + HP < 50%). It still failed in production because (a) some revive mods may prevent death without ever canceling `LivingDeathEvent` (they cancel `LivingDamageEvent` or use Mixins, so no canceled event ever reaches our listener), and (b) the heuristic required infinite-duration effects which not every revive mod applies. r3 fixes both gaps by moving detection to a `@SubscribeEvent(priority = HIGHEST)` hook (`onPlayerDeathAttempt`) that fires for EVERY `LivingDeathEvent` BEFORE any other handler can cancel it. The cancel filter is bypassed cleanly: at HIGHEST priority, no earlier handler exists, so `isCanceled()` is always `false` when our handler runs and the dispatcher always delivers the event. Adds a new `LivingHealEvent` hook (`onPlayerHeal`) that clears the tracking when the player is healed back to ≥80% maxHealth — covers the legitimate "revived and continued playing" case so a later normal logout isn't wrongly treated as a death-pending disconnect. The heuristic in `onPlayerLogout` is kept as a secondary safety net for revive mods that prevent death entirely without firing `LivingDeathEvent`. Removes the now-unused programmatic listener from `register()` and the dead `if (event.isCanceled())` branch in the LOW-priority `onPlayerDeath`.

### Correctifs (r3 — French mirror)

- **Dup items revive-disconnect — r2 fuyait encore (r3)** — Le fix r2 détectait les `LivingDeathEvent` annulés via un listener programmatique à priorité LOWEST + une heuristique (effets infinite-duration + HP < 50%). Il échouait toujours en production parce que (a) certains mods de revive peuvent empêcher la mort sans jamais annuler `LivingDeathEvent` (ils annulent `LivingDamageEvent` ou utilisent des Mixins, donc aucun event annulé n'arrive à notre listener), et (b) l'heuristique exigeait des effets infinite-duration qui ne sont pas appliqués par tous les mods de revive. r3 corrige les deux failles en déplaçant la détection vers un hook `@SubscribeEvent(priority = HIGHEST)` (`onPlayerDeathAttempt`) qui fire pour TOUT `LivingDeathEvent` AVANT que tout autre handler puisse l'annuler. Le filtre de cancellation est contourné proprement : à priorité HIGHEST, aucun handler antérieur n'existe, donc `isCanceled()` retourne toujours `false` quand notre handler tourne et le dispatcher livre toujours l'event. Ajoute un nouveau hook `LivingHealEvent` (`onPlayerHeal`) qui efface le tracking quand le joueur est soigné à ≥80% de maxHealth — couvre le cas légitime "revived et continue à jouer" pour qu'une déconnexion normale plus tard ne soit pas faussement traitée comme un disconnect death-pending. L'heuristique dans `onPlayerLogout` est conservée comme filet de sécurité secondaire pour les mods de revive qui empêchent complètement la mort sans firer `LivingDeathEvent`. Supprime le listener programmatique désormais inutilisé de `register()` et la branche `if (event.isCanceled())` morte dans le `onPlayerDeath` LOW.

---

## [2.1.6] - 2026-05-20 (r2)

### Fixed (English first)

- **Item dup on revive-disconnect — r1 hardening (r2)** — The r1 fix relied on `@SubscribeEvent(receiveCanceled = true)` to catch canceled `LivingDeathEvent` firings, but **NeoForge bus 8.x ignores this annotation flag at dispatch time** (`SubscribeEventListener.invoke` unconditionally skips canceled events for `ICancellableEvent`; only programmatic `addListener(priority, receiveCanceled, ...)` respects it). So r1 never received the canceled events — the tracking map stayed empty and the bug remained. r2 fixes this with two complementary detection paths: (1) a **programmatic** `LivingDeathEvent` listener registered in `VanillaSync.register()` at LOWEST priority with `receiveCanceled=true`, which actually fires for canceled deaths; (2) a **heuristic** at `onPlayerLogout`: if the player has at least one infinite-duration MobEffect AND health is below 50% of max, treat as downed-state regardless of whether `LivingDeathEvent` was canceled. The heuristic catches revive mods that prevent death via `LivingDamageEvent` cancel or Mixin (no canceled `LivingDeathEvent` ever fires in that case). Diagnostic logging (`[revive-detect]`, `[revive-track]`) now lines the path so future regressions are debuggable from `sync.log`.

## [2.1.6] - 2026-05-20 (r1, superseded by r2)

### Fixed (English first)

- **Item duplication on death + disconnect from revive interface + reconnect** — When a revive mod (Revive Me / Hardcore Revival / Corail Tombstone) canceled `LivingDeathEvent` at NORMAL/HIGH priority, NeoForge skipped PlayerSync's LOW-priority handler entirely (`receiveCanceled` defaulted to `false`), so the mod had no record of the canceled death. The player kept their full inventory in the downed state; on disconnect the logout-save captured that inventory and wrote it to DB. The revive timer then finalized the death post-disconnect, items dropped, and the corpse/gravestone mod created a body holding the same inventory. On reconnect: the player respawned with the restored inventory AND the corpse held a second copy — full duplication. Fix tracks canceled `LivingDeathEvent` firings (via `receiveCanceled = true` on `onPlayerDeath`) in a new `deathCanceledRecently` map (2-min TTL). When a tracked player disconnects with the `keepInventory` game rule off, the new `handleReviveCanceledLogout` path persists progression (xp / effects / score / food / health / advancements) but explicitly clears the item-dropping columns (`inventory`, `armor`, `left_hand`, `cursors`) in DB so the corpse becomes the single source of truth. Tracking entries auto-clear on `PlayerRespawnEvent` and `removePlayerLock`. The keepInventory=on branch falls through to the normal save path (no drop, no corpse, no dup risk — clearing would destroy the player's items).

### Correctifs (r2 — French mirror)

- **Dup items revive-disconnect — r1 endurci (r2)** — Le fix r1 reposait sur `@SubscribeEvent(receiveCanceled = true)` pour attraper les `LivingDeathEvent` annulés, mais **NeoForge bus 8.x ignore ce flag d'annotation au dispatch** (`SubscribeEventListener.invoke` skip toujours les événements annulés pour `ICancellableEvent` ; seul `addListener(priority, receiveCanceled, ...)` programmatique respecte le flag). r1 ne recevait donc jamais les événements annulés — la map de tracking restait vide et le bug persistait. r2 corrige avec deux détections complémentaires : (1) un listener **programmatique** sur `LivingDeathEvent` enregistré dans `VanillaSync.register()` en priorité LOWEST avec `receiveCanceled=true`, qui fire réellement sur les morts annulées ; (2) une **heuristique** dans `onPlayerLogout` : si le joueur a au moins un MobEffect infinite-duration ET HP < 50% du max, traiter comme downed-state quel que soit le statut de cancellation de `LivingDeathEvent`. L'heuristique attrape les mods de revive qui empêchent la mort via cancel de `LivingDamageEvent` ou Mixin (aucun `LivingDeathEvent` annulé ne fire dans ce cas). Logs diagnostiques (`[revive-detect]`, `[revive-track]`) marquent maintenant le chemin pour rendre toute régression future debuggable depuis `sync.log`.

### Correctifs (r1 — superseded by r2)

- **Duplication d'items mort + déconnexion depuis l'interface revive + reconnexion** — Quand un mod de revive (Revive Me / Hardcore Revival / Corail Tombstone) annulait `LivingDeathEvent` en priorité NORMAL/HIGH, NeoForge sautait complètement le handler LOW de PlayerSync (`receiveCanceled` par défaut à `false`), donc le mod n'avait aucune trace de la mort annulée. Le joueur conservait son inventaire complet en état "downed" ; à la déconnexion la sauvegarde logout capturait cet inventaire et l'écrivait en DB. Le timer de revive finalisait ensuite la mort post-déconnexion, les items tombaient, et le mod corpse/gravestone créait un corps contenant le même inventaire. Au reconnect : le joueur respawnait avec l'inventaire restauré ET le corpse contenait une seconde copie — duplication complète. Le fix track les firings de `LivingDeathEvent` annulés (via `receiveCanceled = true` sur `onPlayerDeath`) dans une nouvelle map `deathCanceledRecently` (TTL 2 min). Quand un joueur tracké se déconnecte avec la game rule `keepInventory` désactivée, le nouveau chemin `handleReviveCanceledLogout` persiste la progression (xp / effects / score / food / health / advancements) mais vide explicitement les colonnes d'items-droppables (`inventory`, `armor`, `left_hand`, `cursors`) en DB pour que le corpse devienne la seule source de vérité. Les entrées de tracking sont auto-nettoyées au `PlayerRespawnEvent` et au `removePlayerLock`. La branche keepInventory=on retombe sur le chemin normal de sauvegarde (pas de drop, pas de corpse, pas de risque de dup — vider la DB détruirait les items du joueur).

---

## [2.1.5] - 2026-04-22 (cont.)

### Added (Phase 8: configs + admin commands)

- **Structured config sections** — `connection`, `general`, `save_triggers`, `sync_toggles`, `performance`, `safety`, `observability`. Old keys still accepted thanks to NeoForge's lenient loader.
- **Sync toggles** — `sync_inventory`, `sync_ender_chest`, `sync_xp`, `sync_effects`, `sync_health_food`, `sync_curios`, `sync_accessories`, `sync_backpacks`, `sync_cosmetic_armor`, `sync_refined_storage`. All default true. Wired as restore-side guards in each mod-compat path.
- **Save triggers** — `save_on_death` (default true), `save_on_respawn` (default true). `save_on_dimension_change` kept from Phase 4.
- **Perf configs** — `heartbeat_interval_seconds` (default 30), `peer_stale_threshold_seconds` (default 60), `join_poll_max_attempts` (default 120), `join_poll_interval_ms` (default 500), `pool_stats_interval_minutes` (default 5, 0 to disable), `hikari_pool_max_size` (default 15), `hikari_leak_threshold_ms` (default 25000).
- **Safety configs** — `refuse_empty_inventory_write` (default true) now enforced inside `writeSnapshotToDB`: if the snapshot inventory is empty/tiny AND the DB row currently has real data, the write is refused and logged as `DATA_LOSS`. `max_inventory_size_bytes` (default 10 MB) rejects oversized snapshots. `skip_saves_when_tps_below` placeholder for future use. `kick_message`, `kick_grace_period_ms`.
- **Observability configs** — `log_structured_json` (future), `log_rotation_size_mb`, `log_rotation_max_files`.
- **Admin commands — `/playersync`** — full toolkit for diagnosis and maintenance:
  - `status` — server id, heartbeat age, executor + Hikari pool snapshot, online count
  - `poolstats` — immediate log of current pool stats
  - `flush [player]` — force save of all online players or a specific one
  - `info <player>` — DB row metadata (last_server, online flag, data sizes)
  - `dump <player>` — full DB row dump into server log
  - `resync <player>` — clear player_synced tag and kick to force fresh restore
  - `wipe <player> confirm` — DANGER: DELETE all rows for a player
  - `orphans` — list online=1 rows whose peer is dead/stale
  - `clearorphans [server_id]` — clear orphaned online flags
  - `peers` — list all peer servers with their heartbeat age and ALIVE/STALE/STOPPED tag
  - `peerkill <server_id>` — force-disable a zombie peer
  - `cleanup` — one-shot orphans + stale peers cleanup
  - `reload` — status note about runtime config reload
  - `help` — in-chat command reference
- All commands require permission level 2 (op) and log to `SyncLogger` as `ADMIN_*` events for audit trail.

### Changed

- `JDBCsetUp.executePreparedUpdate` now delegates to `executePreparedUpdateRet` which returns rows affected. Existing callers unchanged; admin commands use the ret version for meaningful counts.
- `HeartbeatService` + `PoolStatsReporter` + `doPlayerJoin` poll all read their interval/threshold from the new config keys instead of hardcoded constants.

### Ajouts (French mirror — Phase 8)

- **Sections config structurées** — `connection`, `general`, `save_triggers`, `sync_toggles`, `performance`, `safety`, `observability`.
- **Toggles de sync** — 10 clés pour activer/désactiver la sync par catégorie.
- **Triggers de sauvegarde** — `save_on_death`, `save_on_respawn`, `save_on_dimension_change`.
- **Configs perf** — intervalles heartbeat/poll/pool-stats/hikari, seuils peer-stale.
- **Configs sécurité** — `refuse_empty_inventory_write` (enforce-wipe protection), `max_inventory_size_bytes` (anti-bloat), `kick_message`, `kick_grace_period_ms`.
- **Commandes admin `/playersync`** — 14 commandes pour diagnostic et maintenance (status, flush, info, dump, resync, wipe, orphans, clearorphans, peers, peerkill, cleanup, poolstats, reload, help).
- Toutes les commandes requièrent permission op (niveau 2) et logguent dans `SyncLogger` pour traçabilité.

---

## [2.1.5] - 2026-04-22

### Fixed (English first)

- **Critical item duplication on drop + quick disconnect + reconnect** — Race condition between the auto-save background task and the logout background task could commit a stale snapshot AFTER the logout save, resurrecting dropped items. Triple guard now applied: `pendingLogoutSaves` check (early + under lock) and `SELECT online FROM player_data` skip if logout already committed. Logout BG now acquires `bgLock` with blocking `.lock()` for proper serialization.
- **Backpack / Sophisticated Storage merge-on-restore duplication** — `setBackpackContents` / `setStorageContents` upstream are shallow merges, not replaces. Restore now calls `removeBackpackContents` / `removeStorageContents` (with reflection fallback if absent) AND passes a defensive NBT copy. Fixes mass-duplication of items in backpacks/shulkers on every cross-server transfer.
- **Cross-server save overwrite** — When `writeSnapshotToDB`'s `last_server` guard blocked the core player_data UPDATE, the downstream backpack/SS/RS2 saves still executed and overwrote the claiming server's data. The function now returns a boolean; all 5 callers short-circuit downstream writes on guard block.
- **30-second join delay on zombie peer servers** — `doPlayerJoin` poll waited the full 60 attempts (30s) for server_ids that no longer existed (legacy `server_id=0` rows, or peers that crashed without clearing `online=0`). New `isPeerServerStale` check (peer_id=0 OR heartbeat >60s) takes over immediately and force-clears the orphaned flag. Poll max raised from 60 to 120 attempts (60s) for legitimate slow shutdowns.
- **Curios wipe on dead player** — Legacy `StoreCurios` wrote an empty flatMap when the Curios capability was unavailable, wiping DB data. Now early-returns with a WARN log.

### Added

- **JVM shutdown hook (kill -9 / OOM / SIGTERM recovery)** — New `CrashRecovery.installShutdownHook` registers a non-daemon hook that calls `VanillaSync.emergencyFlushAll` synchronously to snapshot and write every online player before process exit. Marks `server_info.enable=0` so peers detect the shutdown.
- **Startup orphan-flag recovery** — `CrashRecovery.clearOrphanedOnlineFlags` runs at `onServerStarting` to clear any `player_data.online=1` rows left by a previous ungraceful exit. Logs the count via `SyncLogger`.
- **Zombie-peer reporter** — `CrashRecovery.reportZombiePeers` logs peer `server_id`s whose heartbeat is stale or missing at boot time.
- **Server heartbeat service** — `HeartbeatService` pings `server_info.last_update` every 10 seconds so peer servers can distinguish live from dead via the new `isPeerServerStale` check.
- **Periodic full-save scheduler** — `PeriodicSaveService` triggers a complete save (player data + backpacks + SS + RS2) for every online synced player every `auto_save_interval_minutes` (new config, default 10, range 0-1440). Independent of NeoForge's vanilla `PlayerEvent.SaveToFile` cadence.
- **Dimension-change save trigger** — New `onPlayerChangeDimension` handler, gated by `save_on_dimension_change` config (default false). Protects against mid-teleport crashes.
- **Executor + HikariCP pool stats reporter** — `PoolStatsReporter` logs `[POOL] executor active/queue/idle, hikari active/idle` every 5 minutes. WARN thresholds trigger when queue >400/512 or Hikari active >=14/15.
- **Structured logging events** — `SyncLogger` gained `containerForceClosed`, `modCompatSkip`, `modCompatSaved`, `modCompatRestored`, `storageSave`, `poolStats`, `warnPlayer`, `nbtAnomaly` for finer-grained diagnostics.

### Changed

- **`writeSnapshotToDB` signature** — Now returns `boolean` instead of `void`. `true` means the core UPDATE persisted, `false` means the `last_server` guard blocked. All callers MUST check the return before firing downstream backpack/SS/RS2 writes.
- **Default `auto_save_interval_minutes`** — 10 min (new config key). Trades data-loss window on crash for DB load. Set to 0 to disable.
- **Backpack / SS restore** — Now uses two-step clear (public API + reflection fallback) and defensive NBT copy before upstream setter. Full log line per restore with `cleared_via=api|reflection` and `nbt_keys=N`.

---

### Correctifs (French mirror)

- **Duplication d'items critique lors d'un drop + déconnexion rapide + reconnexion** — Race condition entre la task auto-save background et la task logout background pouvait commiter un snapshot périmé APRÈS le save logout, ressuscitant les items drop. Triple garde maintenant appliquée : check `pendingLogoutSaves` (early + sous lock) et skip via `SELECT online FROM player_data` si le logout a déjà commité. La task logout BG acquiert maintenant `bgLock` en blocking `.lock()` pour sérialiser proprement.
- **Duplication Backpack / Sophisticated Storage par merge au restore** — `setBackpackContents` / `setStorageContents` en amont sont des merges shallow, pas des replaces. Le restore appelle maintenant `removeBackpackContents` / `removeStorageContents` (avec fallback reflection si absent) ET passe une copie défensive du NBT. Corrige la duplication massive d'items dans les backpacks/shulkers à chaque transfert cross-server.
- **Écrasement cross-server des saves** — Quand le guard `last_server` de `writeSnapshotToDB` bloquait l'UPDATE core player_data, les saves downstream backpack/SS/RS2 s'exécutaient quand même et écrasaient les données du serveur ayant claim. La fonction retourne maintenant un boolean ; les 5 callers court-circuitent les writes downstream en cas de guard block.
- **Délai de 30 secondes à la connexion sur serveurs zombies** — Le poll `doPlayerJoin` attendait les 60 tentatives (30s) pour des `server_id` n'existant plus (lignes legacy `server_id=0`, ou peers ayant crashé sans clear `online=0`). Nouveau check `isPeerServerStale` (peer_id=0 OU heartbeat >60s) prend la main immédiatement et force-clear le flag orphelin. Poll max passé de 60 à 120 tentatives (60s) pour couvrir les shutdowns lents légitimes.
- **Wipe Curios sur joueur mort** — La méthode legacy `StoreCurios` écrivait un flatMap vide quand la capability Curios était absente, wipant les données DB. Elle early-return maintenant avec un log WARN.

### Ajouts (French mirror)

- **Hook JVM shutdown (kill -9 / OOM / SIGTERM recovery)** — Nouveau `CrashRecovery.installShutdownHook` enregistre un hook non-daemon qui appelle `VanillaSync.emergencyFlushAll` synchronement pour snapshot et écrire chaque joueur online avant la fin du process. Marque `server_info.enable=0` pour que les peers détectent le shutdown.
- **Recovery des flags orphelins au boot** — `CrashRecovery.clearOrphanedOnlineFlags` tourne au `onServerStarting` pour clear les rows `player_data.online=1` laissées par une sortie ungracieuse précédente. Log le compte via `SyncLogger`.
- **Reporter de peers zombies** — `CrashRecovery.reportZombiePeers` log les `server_id` peers dont le heartbeat est stale ou absent au boot.
- **Service heartbeat** — `HeartbeatService` ping `server_info.last_update` toutes les 10 secondes pour que les peers distinguent live vs dead via le nouveau check `isPeerServerStale`.
- **Scheduler de sauvegarde périodique** — `PeriodicSaveService` déclenche une save complète (player data + backpacks + SS + RS2) pour chaque joueur online synced toutes les `auto_save_interval_minutes` (nouvelle config, défaut 10, plage 0-1440). Indépendant de la cadence vanilla `PlayerEvent.SaveToFile` de NeoForge.
- **Trigger save sur changement de dimension** — Nouveau handler `onPlayerChangeDimension`, gated par la config `save_on_dimension_change` (défaut false). Protège contre les crashes en plein téléport.
- **Reporter stats executor + HikariCP** — `PoolStatsReporter` log `[POOL] executor active/queue/idle, hikari active/idle` toutes les 5 min. Seuils WARN quand queue >400/512 ou Hikari active >=14/15.
- **Événements structurés** — `SyncLogger` a gagné `containerForceClosed`, `modCompatSkip`, `modCompatSaved`, `modCompatRestored`, `storageSave`, `poolStats`, `warnPlayer`, `nbtAnomaly` pour un diagnostic plus fin.

### Modifications

- **Signature `writeSnapshotToDB`** — Retourne maintenant `boolean` au lieu de `void`. `true` = l'UPDATE core a persisté, `false` = le guard `last_server` a bloqué. Tous les callers DOIVENT vérifier le retour avant de déclencher les writes downstream backpack/SS/RS2.
- **Défaut `auto_save_interval_minutes`** — 10 min (nouvelle clé config). Trade-off entre fenêtre de perte de données sur crash et charge DB. 0 pour désactiver.
- **Restore Backpack / SS** — Utilise maintenant un clear en deux étapes (API publique + fallback reflection) et une copie défensive NBT avant le setter upstream. Log complet par restore avec `cleared_via=api|reflection` et `nbt_keys=N`.

---
