# CityWorld ReForged — the session log

The dated "Resume here" entries that used to sit in `CLAUDE.md`, moved here verbatim on 2026-12-08 after 7.4.0 shipped
(they had grown to ~1,950 lines, loaded into every session). Newest first. Each entry was true **when written**: an
entry that says "unreleased", "local" or "not on the five lines" has since shipped unless a later entry says
otherwise. The traps each arc paid for are recorded in its entry; grep here before re-deriving one.

**Second move, 2026-12-24, after 8.0.0 shipped:** the entries from 7.4.0 to 8.0.0 follow directly, verbatim, as they
stood in `CLAUDE.md` (newest first; the 8.0.0 "Resume here" block, then the long account of how 8.0 was built). After
them: the trap notes taken out of `CLAUDE.md`'s "Build & run" the same day (their general rules went to the global
`~/.claude/CLAUDE.md`), and then everything before 7.4.0 as moved on 2026-12-08.

**Third move, 2026-12-27, after 8.1.0 shipped:** the next entry is `CLAUDE.md`'s "Resume here" of 2026-12-26/27
(the language-support work, written while it was in hand: "uncommitted", "not pushed" and "not on the other lines"
there all shipped in v8.1.0), and after it the "Not released yet (after 8.0.0)" note, which shipped in 8.1.0 too.

## 8.3.0 released, 2027-01-01 (17:55 to 18:32): DragN's Valiant Vehicles

His word, after looking at the cars in his 1.20.1 Forge instance: "ok cars are working - release them". 8.3.0 and not 8.2.2: it adds a mod and a thing for pack makers.
- **What is in it:** 8.2.1, the cars of issue #18 (the commit of each `cars-<line>` branch, cherry-picked by sha; the same patch on every line) and their docs. The mod exists for Minecraft 1.20.1 only, so the other eleven jars gain only
  `"at": "clearing:WxL"` and the **Parked vehicles** switch for spawn files.
- **Gates:** each line's tree is the one whose self-test passed the night before (12 of 12), but for `gradle.properties`; the 1.20.1 Forge jar is the one he tried, but for version and stamp; against 8.2.1 each jar has twelve data files more and
  `Spawns*`, version and stamp changed; scan 0/0/0 on 12 jars after 4/1 on three positives; `smoke.sh` with City Kit 1.0.1 and Cyberpunk 1.1.0 on a real server of every line: 12 of 12 up, 0 ERROR lines; CI 53177750457 on `b89b6033`: 12 of 12, and "Same seed, same city".
- **Shas:** master `b89b6033`, 1.20.1 `583d1eaa`, 1.21.1 `3b79e929`, 26.1 `7fcb4671`, 26.2 `4db8f67f`, 26.3 `e51572fc`, Fabric 1.20.1 `3840848a`, 1.21.1 `ecc89e56`, 1.21.11 `1ea1caa2`, 26.1 `e426476a`, 26.2 `4cb134b4`, 26.3 `f3846c63`.
- **CurseForge:** 10804489 to 10804505 (run 53180594853), each jar's loader line read; the files on GitHub are the checked ones (sha256). Wiki pushed (Building-Palettes, Configuring-CityWorld). Fleet: 20 instances `DEPLOYED-v8.3.0`, his `1.20.1  Forge` among them.
- **Announced:** all seven networks (run 53180868315), Facebook and Instagram again with them. The pictures rotate since this day (memory `release-announcer`).
- **Tools:** `~/.cache/cityworld-82port/release/{check830.sh,gh830.sh,smoke830.sh,notes-830.md}`, `~/.cache/cityworld-83port/land830.sh`.

## 8.2.1 and City Kit 1.0.1 released, 2027-01-01 (13:41 to 14:12)

His word, asked whether to release and whether the cars of issue #18 should go in: "yeah get 8.2.1/1.0.1vout whilst i check the cars". Read as: without the cars, which wait for what he says of them.
- **8.2.1 is 8.2.0 and the bee, nothing else.** Against the 8.2.0 jars, entry by entry, on all twelve: `SpawnProvider`, the self-test, the version and the stamp. The cars' commits were moved to local branches `cars-master` and `cars-<line>` (one commit on
  each line, two with the docs on master), to be cherry-picked when he has looked; a 1.20.1 Forge jar with them is in his instance `1.20.1  Forge`.
- **City Kit 1.0.1** against the jars tried in a client (`~/.cache/cityworld-citykit/jars101/`): version and stamp only.
- **Gates:** the twelve self-tests of the night before on the same code with the cars; the bee test again on the 8.2.1 jar's own classes (76 bees, no refusal, no hole); scan 0/0/0 on 24 jars after 4/1 on three positives; `smoke.sh` with both new jars and Cyberpunk
  1.1.0 on a real server of every line: 12 of 12 up, 0 ERROR lines; CI 53147224142 on `5a85a686`: 12 of 12.
- **Shas:** CityWorld master `5a85a686`, 1.20.1 `58c94ad7`, 1.21.1 `1fb01fa7`, 26.1 `29669c91`, 26.2 `3aaeb6bc`, 26.3 `b4654324`, Fabric `ba1ada2f`, `c643f568`, `275c130c`, `988f3eeb`, `208b2201`, `42ee4986`. City Kit main `73d587b`.
- **CurseForge:** CityWorld 10798050 to 10798066 (run 53149543826), City Kit 10797983 to 10797998 (run 53149245931), each jar's loader line read; the files on GitHub are the checked ones (sha256). Wiki: nothing to publish. Fleet: 19 instances `DEPLOYED-v8.2.1`,
  `CityWork-ReForged` with City Kit 1.0.1.
- **Announced:** 8.2.1 (run 53149591722) and City Kit 1.0.1 (run 53149901927; with a text of its own, as its first post ever: its page was passed by the morning) on Bluesky, Mastodon, Tumblr and Discord; Threads took the second at the second try; Facebook and Instagram refused both (the same dead
  token).
- **Traps:** the Fabric half of `smoke.sh` needs Cyberpunk's Fabric checkouts in `release/clones/` and says only an empty "Done" without them (read "world made by CityWorld: 1", not the error count). `build-all2.sh` copies every jar in `build/libs`: clear
  the old ones, and move the last release's out of `release/jars/`, before a build. A kit release whose page was hidden is marked "seeded" by the announcer and is never posted by itself.

## After 8.2.0: the kit's two faults, issue #18, and what was behind issue #20, 2027-01-01 (00:10 to 02:00; nothing released then)

His word: "can you do those two little fixed for city kit - and issue #18 the car mod - i think it just needs cars adding to the pool - tho it does have some trailers that might need a little work to spawn - those can go on
farms. also can you decode #20? I think they have a bad chunk for some reaosn".

- **City Kit** (twelve branches, still 1.0.0): its `PLAN.md` section 21.
- **Issue #18, DragN's Valiant Vehicles** (1.20.1 Forge, needs GeckoLib): nine vehicle files and three spawn files for farms. New for any pack: a spawn file's `"at": "clearing:WxL"` (`worldgen/Spawns`), and a spawn file with a `vehicle`
  places none when `roads.vehicles.enabled` is off. Parked with a nobody as `owner`: the mod fails when a vehicle with no owner is hit. Not in Apocalypse. Counted on a real server (seed 8675309), then looked at in a real 1.20.1
  client on Vivo: a horse trailer and a pickup on a farm's grass (539 65 594), cars in their bays. No livestock trailer in a picture: none stood at the places looked at.
- **Issue #20** (8.1.0, 1.21.1, "Apocalypse / Vanilla", C2ME, LARION): a long and friendly text with ONE fault in it, a square hole in a city with C2ME. Cause found, on Minecraft 1.20.1 and 1.21.1 only (read in the bytecode of all six; the newer bees dropped it): `Bee`'s constructor makes two goals that read `Level.random`, the live
  world's, on the generating thread; C2ME puts a source there that refuses any thread but its owner. The chunk is then lost ("Error upgrading chunk [x, z] to minecraft:features") and a full save never ends. Bees are made in a flower
  forest biodome and a zoo's bee pen, never in ruined districts, so in an Apocalypse world only in an abandoned one; the marker in the reporter's picture says "Biodome: FLOWER_FOREST". **Very likely their hole, not proven:** their log is
  not known. Their log would say "ThreadLocalRandom accessed from a different thread".
  - **Measured on real NeoForge 1.21.1 servers** with test jars in which every biodome is a flower forest with a bee: 8.1.0 with C2ME 0.4.0-alpha.0.124: 18 refusals, chunks lost, the save hangs, in a Modern world and in an Apocalypse
    world of abandoned districts; without C2ME none; the cured one with C2ME none, 76 bees. The damaged world opened with the cured jar: the lost chunks are made, 59 bees. Unmodified 8.1.0 with C2ME over 3,267 chunks of ruined city on
    each kind of land, and with LARION over 15,876 chunks: nothing lost, so no second cause was met.
  - **The cure:** `SpawnProvider.placeByData` writes a bee into the chunk as data, as cars are; the same rolls, so nothing after it moves. Any other mob that is refused (a zoo takes another mod's animal) goes the same way after one
    refusal: proved with a jar whose bee rule answers no. The two household villagers now go through `finalizeGenerated` too, which holds the villager types' lock.
  - **The check:** the self-test makes one of every mob on the server thread and watches whether the level's random moved: `spawn.reads_world_random`. It answered "none of 89" on 1.21.11, which was read as a blind detector and was the truth: that is how the "every version" in the first draft was caught.
    It now rolls once itself and fails when it does not see that. **And it must run on the server thread:** beside it, the
    server's own rolls were taken for a mob's, and 1.21.1 blamed a camel, a piglin, a vindicator, other ones each run.
  - **Traps:** `/cityfind` needs a player, so a console test needs its own finder; the first flower-forest run had no bees at all (ruined worlds have no animals), so count the bees before believing "no fault".
- Tools: `~/.cache/cityworld-i20/`, `~/.cache/cityworld-valiant/`; the eleven lines were ported in clones on the Linux disk, `~/.cache/cityworld-83port/` (`port.sh`, `build.sh`, `lane.sh`).
- **Trap of the clones:** they had none of the lines' usual test mods (`run/mods`, on 1.21.1 Fabric `run/devmods`). 1.21.1 then plans as master does (c4b95b7c / fd6df8c0): its "own" hashes f29cd995 / fa29df71 come from its mods,
  not from its code. Compare with a line's LATEST report (`~/.cache/cityworld-82port/reports-rails/`): `reports-82/` is from before the railways' default and differs in `roads.laid`.
- **Self-tests, 03:45 to 05:46, on the code as committed, each line with its usual test mods:** twelve of twelve pass, 0 `populateLots FAILED`; against each line's last 8.2.0 report the plan hashes and `roads.laid` are the same, no key is gone, and
  the one new key is `spawn.reads_world_random`: `[minecraft:bee]` on the four lines of 1.20.1 and 1.21.1, `[]` on the other eight. Servers only, but for the 1.20.1 Forge client above.

## 8.2.0, City Kit 1.0.0 and Cyberpunk 1.1.0 released, 2026-12-31 (21:59 to 23:10)

His word, 21:59: "ok i'll get the living room screenshot while you get started on release." Order: CityWorld, City Kit, Cyberpunk.
- **Versions** on all 36 branches by `bump.py` and `commit-bump.sh` (`~/.cache/cityworld-82port/release/`): "Bump to 8.2.0" (master `3757a9a8`), "Bump to 1.0.0; needs CityWorld 8.2" (`29d92270`), "Bump to 1.1.0; needs
  CityWorld 8.2" (`b69480a8`). Lines pushed first, masters last. CI 53048341535 on `3757a9a8`: 13 of 13.
- **36 jars** from clean clones on the Linux disk (`build-all2.sh`, three lanes, 13 minutes; a clone from /mnt/d did not finish in 2.5 minutes, from a bare mirror on the Linux disk it takes seconds). Checked on every one:
  build commit = its branch's bump commit, no `-dirty`, the loader's own metadata file, mapped names (Fabric below 26: `class_`; Forge: SRG), version, need of 8.2 in both add-ons; `scan_jar.sh` 0/0/0 on 36, after 4/1 on each
  positive. The three 1.21.11 NeoForge jars against the ones he tested, entry by entry: only the version, the needed CityWorld and the build stamp differ (`jarcmp.py`, proved on a planted change).
- **The three release jars together on one real dedicated server, all twelve lines** (`smoke/smoke.sh`): a new Cyberpunk world each, up to "Done", 0 ERROR lines, 0 `populateLots FAILED`. With CityWorld 8.1.0 both add-ons are refused
  with "requires cityworld 8.2 or above". **Trap:** NeoForge 26.1 first "passed" with the FABRIC jars in its folder (a loose glob): NeoForge ignores them and starts a vanilla world without an error. The script now asks the saved world
  whether its generator is `cityworld:city` (26.x keeps that in `data/minecraft/world_gen_settings.dat`). Servers only: no client was opened with these jars; his own play was on the same code (above).
- **CurseForge**, each jar's loader line read: CityWorld 10783247 to 10783264, City Kit 10783289 to 10783306, Cyberpunk 10783299 to 10783317. The files on GitHub are the checked ones (sha256).
- **City Kit's page** has a living room, its README a flat with an open kitchen (his pictures of 22:17 and 22:19; `57ce051`).

**Fifth move, 2026-12-31, after 8.2.0 shipped:** `CLAUDE.md`'s "Resume here" of 2026-12-27 to 31, verbatim ("uncommitted", "not released" and "in hand" were true when written).

### As it stood: Resume here (2026-12-27): v8.1.0 is released (language support, twelve jars); next is Cyberpunk, then City Kit

**v8.1.0, 2026-12-27** (owner: "port it over and lets get it released"): the screens and command replies in the
player's game language, a world's signs and names in the WORLD's language, a new world stamped with its maker's game
language. Simplified Chinese, Spanish, French, German, Brazilian Portuguese, and the game's joke languages (Pirate
Speak `en_pt`, Shakespearean `enws`, LOLCAT `lol_us`). The two Fabric Terrarium spawn fixes rode along. Tag `v8.1.0`
at master `ae502077`; CI 52050518477 green (13 jobs); CurseForge 10641086–10641099 (run 52052865740, each jar's
loader line read); wiki pushed (Translating page); announcer 52052969997; fleet 19 instances `DEPLOYED-v8.1.0`
(`CityWork-ReForged` since 2026-12-27 midday, with the City Kit spike jar (Cyberpunk's non-cyber dressing ported in, dashed road line) and Cyberpunk disabled there; the new
`CyberPunk` instance, its clone, holds the Cyberpunk spike and a CityWorld built WITH the 8.2 hooks,
`cityworld-8.1.0+mc1.21.11-hooks82.jar`: a fleet deploy without `--only` would put the released jar over it); the pinned message is up in
`#translations`. The full record, the owner's words and the port's traps are in `HISTORY.md` (first entry) and memory
`cityworld-language-support`. **Left for the owner:** paste `CURSEFORGE.md` into the page (new section "In your
language", new "Latest Changes" paragraph).

**How language support works (for the next change to it):**
- **Screens and command replies:** `Support/Say.tr("English %s", args)` makes the key from the English and sends the
  English as the fallback. `scripts/gen_lang.py` collects the texts into `assets/cityworld/lang/en_us.json`, says what
  each language lacks and writes the regional copies; texts it cannot follow go in its `EXTRA`. A Customize row's
  label is its identity: `Say.english(component)` gives the English back.
- **What is written into the world:** one file a language, `data/<ns>/cityworld/language/<lang>.json` (registry
  `cityworld:language`, `worldgen/WorldLanguages`, `Support/WorldText`). Every sign passes one lookup by its English
  (`SupportBlocks.setSignText`; the railway classes through `WorldText.written()`), so a new fixed sign needs only a
  line in `scripts/gen_world_lang.py`'s `SIGNS`. `language/en_us.json` is the generated REFERENCE, never a language.
  Whole-name lists are picked by the English name's hash: no extra draw, the same seed builds the same world.
- **Which language:** `naming.language`, else the generator's `language` stamp (`client/WorldTypeLock.stampLanguage`
  on the Create World screen; saved in `level.dat`, on 26.x in `data/minecraft/world_gen_settings.dat`), else English.
- **Gates:** `gen_lang.py --check`, `gen_world_lang.py --check`, the self-test's `language.*` keys (equal on all
  twelve lines), English names unchanged (`~/.cache/cityworld-lang/Names.java`, 19,476 names, sha256 e6dc725f...),
  `scripts/sign_scan.py <region dir> --latin`, `~/.cache/cityworld-lang/lang_check.py <lang>` for a new language
  (briefs for translating and porting agents are beside it).
- **Known gaps:** the map tooltips, schematics' own signs, the add-ons' own texts are English; no native speaker has read any language; only 1.21.11 NeoForge and the six Fabric lines
  were seen on a client (the Fabric rig: `~/dev/CityWorld-addons-fabric/go-lang.sh` and `chain-lang.sh` on Vivo).
- **Translations arrive** as GitHub issues (label `translation`, form `translation.yml`) and in Discord
  `#translations` (memory `sablecraft-discord-bot`): a file from there is untrusted, keep only the reference's keys.

**The owner's queue (2026-12-26, his words are in memory):**
1. **Cyberpunk on current CityWorld**: "make it work on latest cityworld - with roads and railways - and make maglift
   trains to run in the railways. a new rail that is just regular rail with new model/texture to look like maglift
   track. And maglift trains to run overground and then same but a monorail track and cyberpunk metro trains for the
   subway." Repo `/mnt/d/Repos/sable/CityWorld-Cyberpunk` (memory `cityworld-cyberpunk-mod-notes`).
   **A SPIKE IS BUILT (2026-12-27), UNCOMMITTED in both repos, waiting for his look:** four track blocks, four
   train entities (driven by the rider, cars coupled), the preset on stamp 78 with railways, three road kinds, a
   dark viaduct. Its record, what was checked and what was not: the mod's `PLAN.md` section 6p and memory
   `cityworld-cyberpunk-rails-arc`. **In THIS working tree, uncommitted, for an 8.2.0** (CHANGELOG "Unreleased
   (8.2.0)", PALETTES.md, CURSEFORGE-CONFIGURATION.md): `#cityworld:fittings/subway_rail*` (the subway's own
   track; `Railway.inSubway`), `#cityworld:railway/locomotive|carriage` and a look's copy of every train tag
   (`Railway.types`), `#cityworld:rail/bed`, `roads.kinds.railways.throughTrains` (0 as shipped), and a spawn file's `group`
   (`worldgen/Spawns.shadowed`: a look's file of a group stands, the group's other files stand aside; proved
   headless with a gold-block file, 188 in a Modern world and 0 in a Cyberpunk one beside an ungrouped control). Each changes
   nothing until a pack fills it: master's self-test with them passes, its 278 keys, sixteen railway keys, gravel
   and rail counts and `roads.laid` equal to 8.1.0's. NOT ported to the eleven lines, NOT released (his call). ⚠ `build/libs` here
   holds the RELEASED 8.1.0 jar again (a `gradlew jar` overwrites it with a dirty one that `deploy-fleet.sh
   --version 8.1.0` would then pick: copy it back from `~/.cache/cityworld-released/8.1.0/`).
2. **CityWorld: City Kit**, a new add-on (client and server) of the blocks, furniture, road materials, signs and
   vehicles that make a city look like a city: memory `cityworld-client-addon-city-stuff` has his brief word for
   word. **A SPIKE IS BUILT (2026-12-27), UNCOMMITTED, waiting for his look:** repo
   `/mnt/d/Repos/sable/CityWorld-CityKit` (1.21.11 NeoForge only): a road, a street light and a sign, six pieces of
   furniture, a wheeled car and an ATM that reads Standards, all laid by CityWorld from data. Its `PLAN.md` says
   what is real, what is placeholder, what was checked, and four hooks CityWorld lacks for it.
   **Since then, to 2026-12-28 02:45, still UNCOMMITTED and nothing ported:** Cyberpunk's non-cyber dressing, sofas
   with corner pieces, and his feedback round of 2026-12-27 23:50 (memory has his words): a kerb with corner
   pieces, a stop line, a worn road with potholes for industrial streets, three sloped roofs, wooden stairs and
   banisters in twelve woods, 36 road signs, a metro and a mainline train with an automatic mode, station marker
   blocks. `PLAN.md` sections 5 and 6 say what was measured, what was seen on a DEV client (kerbs, crossing, worn
   road, two roofs, both stair styles, a steel stairwell, trains parked by CityWorld, a train on automatic
   stopping over a marker) and what was not (road signs close up, the slate roof, anything in HIS game).
   **Open for him:** the sign set follows `roads.driveOnLeft` (left: UK set and Give Way; right: `_us` set and
   STOP, on the world's own numbers 30/50, no 25/35/55 signs); marker blocks show between the sleepers; every
   pitched house roof is one of the three roofs by dice; the lobby floor is an open hall.
   **In his instances since 02:39:** `CityWork-ReForged` has `cityworld-8.1.0+mc1.21.11-hooks82.jar` (the 8.2
   working tree of 02:12, `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook.jar`) and the kit jar of
   01:58 (`~/.cache/cityworld-citykit/jars/`); `CyberPunk` has the same CityWorld jar. His save `New World (198)`
   was made on the RELEASED jar (stamp 78): the stamp-82 fixes need a new world. The CurseForge app re-downloads
   the released CityWorld jar into `CityWork-ReForged` now and then (renamed `.disabled` once): two CityWorld
   jars there stop the game.
3. **The add-ons' translations** (Terrarium first; Compass, Zoo, Cyberpunk), each its own release. NOT started.


Tag `v8.0.0` at master `2ec87996`: railways, road kinds, widths and verges, highways between towns, twelve jars. Every
line is committed and pushed, and the owner has pasted the CurseForge page. The ids, gates and the release recipe are
in memory `cityworld-release-and-curseforge`. Nothing is half done.

**Everything dated lives in `HISTORY.md`**: each release's record, each arc's design notes, the owner's words, what
was measured and the traps each arc paid for. The entries were moved there verbatim from this file (7.4.0 to 8.0.0 on
2026-12-24, everything earlier on 2026-12-08). Each was true **when written**: "uncommitted" or "not on the lines"
there has since shipped unless a later entry says otherwise. **Grep it before re-deriving anything**; for railways and
roads the long 8.0 account is its first entry.

### 8.2.0 in hand: on all twelve lines, tested and pushed; the release waits for his word (2026-12-31)

**He gave the go on 2026-12-31, 00:00:** "work through the issues from the checklist ... start porting it to all the other verisons and commiting/pushing code up. I can check the last few
issues in morning". Committed and pushed that night: here, `CityWorld-Cyberpunk` and `CityWorld-CityKit` (GitHub, public, `main`; CurseForge project **1921672**, its id and token are set
in the repo). **The release itself (version bump, tag, upload, announcement) is still his word.** Every CityWorld line passed its self-test and is pushed; City Kit and Cyberpunk are on twelve
branches each, pushed (`../CityWorld-CityKit-worktrees/`, `../CityWorld-Cyberpunk-worktrees/`; the record of each port: `~/.cache/cityworld-82port/{kit,cyber}-*.md`; how a change is carried: the kit's `PLAN.md`
section 20, Cyberpunk's 10). The account of the port: the end of `HISTORY.md`'s first entry. **On the release day:** `~/.cache/cityworld-82port/release/bump.py <date>` (a dry run; `--write` does it) sets the
versions, the add-ons' need of 8.2, the changelogs and the READMEs on all 36 branches.

**What each round did, his words' whereabouts, what was measured and what was only seen:**
`HISTORY.md`, first entry, verbatim. **What a player gets:** CHANGELOG "Unreleased (8.2.0)". His asks word for word: memory.

- **Where things live.** Flats: `Support/FlatPlan`, `GrandPlan`, `RoomFit`, `Fit*`. Offices, civic buildings, warehouses,
  factories: `Support/FloorGrid`, `OfficePlan`, `CivicPlan`, `OfficeFitter`, `DepotFitter`, `FactoryFitter`, drawn by
  `Plats/WorkFloors`; settings `treasures.interiors` (`worldgen/WorkplaceSettings`). Shops: `ShopPlan`, `ShopFloor`,
  `CornerShop`. Names on buildings and desks: `BuildingNames`, `BuildingSigns`, `SignDesign`, `SignRuins`, `SignTools`,
  `DeskPlates` (vanilla text displays). Gardens: `Support/Gardens`, `GardenLot`. Ruined railways and highways:
  `worldgen/RailRuin`, `HighwayRuin`: every answer is a hash of the place, never a dice. A schematic's rooms:
  `Clipboard/SchematicInterior`, `Support/InteriorPlan`. What stands by itself in a ruin (silos, tanks, monuments): `Support/Wreck`.
- **Measures, each with a way to prove it on a planted fault:** `scripts/{floor_plan,room_map,office_shop_map}.py`;
  `~/.cache/cityworld-work/{tools-*,railruin}/`, `stair_walk.py`; `~/.cache/cityworld-citykit/*.py`;
  `~/.cache/cityworld-interiors/{try.sh,stamp78/pair.sh}` (a world stamped 78 against released 8.1.0: only window, ore and
  moss dice may differ). **A world for them:** `~/.cache/cityworld-work/railruin/line.sh <side copy> <name> <pack> <level type>
  "<probe options>"` with `SEED=` (left out it is another world: that cost a comparison). Side copies: `~/.cache/cityworld-work/`
  `flats` (port 25632, no kit), `offices` (25634, kit), `signs` (25636, kit and Ultimate Car Mod), `~/.cache/cityworld-sidebuild`
  (25630, no kit: self-tests).
- **Pictures:** by day on Vivo, `~/dev/CityWorld-jm-rig/run.sh <save> <shots file>` (its script commands `world <save>` opens another
  world in the same session, `fullmap` JourneyMap's map). A save made by a probe has no spawn area: the first minutes are its
  generating, so keep `renderDistance` at 5.
- **What the port needed by hand:** the registry `cityworld:sign_style` and its bind by hand (`SignStyles.bind`), two constants in `TextSigns`
  (1.20.1, 1.21.1), `ConfiguredFeature` in `RailRuin.grow` on 26.3. The TRACE lines, the "PROBE" warnings and
  `CityPlanStress` are out of the source since 2026-12-31: `git apply scripts/trace-lines.patch` brings them back for the three map scripts, `-R` takes them out. Cyberpunk's dependency `[7.5,)` becomes `[8.2,)`; the wiki's Examples 26 is still 8.1.0's text.
- **Issue #17 (floating railways on Terrarium's Earth) is fixed on every line that has Terrarium**, measured and seen at the reporter's own place
  (memory `cityworld-issues-17-19-create`). It goes out with 8.2, not before (his word, 2026-12-30).
- **Mainline railways are on by default in a world stamped 82** (2026-12-31): `enabled` is an `Optional`, `enabled(flatWalls())` answers for a world that says nothing. Never move that into the codec's
  default or the presets: worlds of 8.0 and 8.1 read those from the jar at every load.
- **What is left before 8.2, City Kit and Cyberpunk go out is on his checklist** (memory `cityworld-82-launch-checklist`): read his ticks first.
- **Not done:** the registered-sites API (memory); the tunnel's shoulder caps a metro's height at 47 px and `Railway.SPACING` is one
  number for every pack's cars; a roof kit's slopes against a gable; a single-track line's wide deck end has no wall across it.

## 8.2.0 in hand, 2026-12-27 to 30: rounds 1 to 20, before any commit

**Fourth move, 2026-12-30:** rounds 1 to 16 as they stood in `CLAUDE.md`, verbatim. "Uncommitted", "in his instances" and "open for
him" were true when written.

**Rounds 19 and 20, 2026-12-30 night (uncommitted):** his 22:00 message with six pictures (world 214, dial 1.5) and two checklist notes.
- **"decayed silos weirdness - one had liguid above it", "bit weirdly intact silos on high decay levels", "might need to build dilo - decay - then fill upto breaks",
  "monuments weirdly intacct as well":** a silo's and a tank's filling was laid up to two blocks over its walls and before the ruin; the ruin reached `buildingIntensity` of a few floors at the
  foot only; monuments, hill statues and biodomes had none. Now `Support/Wreck` (`topOf`, `bringDown`: what no longer rests on the ground falls, 40% of it as rubble; `fill`: level by level, stops
  under the lowest break) and `PlatLot.destroyFreestanding`; `isRuinedAlone()` keeps a neighbour's blasts out of a tank's chunk (it may be drawn after them, already filled). Setting
  `decay.freestanding` 0.5 of a building's holes: a full share (1.0) leaves 9 to 16% standing and makes a quarter to a half vanish altogether (simulated, `~/.cache/cityworld-work/tanks/sim2.py`).
  **A factory's vats** had the same fault (142 cells of chemicals, 53 with air beside them): `WorldBlocks.drain` lets what is held run out down to a hole just made; a pack's
  chemicals anywhere, water and lava only over the street and in the chunk being drawn. NOT done: water towers (a ruined one is a crater already).
  **Measured** in his world's seed, old code against new (`tanks.py`, `loose.py` there; worlds `before15`/`after15b`, `before05`/`after05b`). Dial 1.5: silos 10,191 -> 7,377 blocks, monuments 4,396 ->
  2,808, hanging in the air 155 -> 17, liquid with air beside it 85 -> 0. Dial 0.5: silos 98%, monuments 99%, vats and whole silos still full. An Apocalypse stamped 78, 8.1.0 against the new code
  (`tanks/old78.sh`): above the street only window glass and plants differ, but for one building in ONE of the two new runs, which the other new run drew as 8.1.0 does. Seen on Vivo.
- **"floating in air instead of slumping n missing wheels"** (checklist `r-wrecks`): City Kit's `WHEEL` table had left and right the wrong way round; 6 of 10 looks stood on air, now 0
  (`~/.cache/cityworld-citykit/wreck_stance.py`). Cyberpunk's hover wrecks were right.
- **"can we add drivable vans as well as cars - love the van model"** (checklist `k-parked`): City Kit's `van`, its `PLAN.md` section 19. CityWorld's part: a `cityworld:vehicle` file may give a `weight`
  (`Vehicles.pick`; no file with one = the draw it always was). In two generated Modern cities 13 vans beside 75 cars (a fifth is what 0.25 asks for).
- **"ok ive reviewed everything and made notes"** (23:32): every check in the checklist ticked but two that were in hand, no mark on the art review, and one new fault, Cyberpunk's flat monorail track
  (`c-metro`): Slash Rails draws a smoothed run as a flat ribbon, and CityWorld asks it to smooth every subway bend. Fixed in Cyberpunk (`client/SmoothTrack`, its `PLAN.md` section 6z), nothing changed here.
- **Checked:** the self-test on the final code (`round20.json`): 284 keys, the new one `wreck`, `roads.laid` equal, `populateLots FAILED` 0, no failure but the side copy's build stamp. Jar scan 0/0/0.
- **In his instances since 23:52:** `cityworld-8.2-dev-round20.jar` in both, `kit-1230-van.jar` in `CityWork-ReForged` (`~/.cache/cityworld-work/deploy-1230f.sh`).
- **City Kit is on GitHub** (his words, 23:47: "also need a github repo for City-Kit"): https://github.com/Sablednah/CityWorld-CityKit, public, `main`. He is making its CurseForge project; its page text is `CURSEFORGE.md` there.

**Round 18, 2026-12-30 evening (uncommitted but for the issue forms, `e7c303ce`):**
- **"terracotta buildings - floors/walls. Can they rotage to match the pattern":** `Support/TilePattern`, called at the end of `PlatLot.generateBlocks`
  for a STRUCTURE lot (`laysTiles`; not `ClipboardLot`), a function of the cell, no dice. The arrangement is the corner he turned by hand (self-test
  `tiles.floor`). Tools `~/.cache/cityworld-work/glazed/`: `seams.py` (the colour step across every seam, from the game's model file, not our rule),
  `ideal.py`, `cells.py <region> <chunks>`. His shop rebuilt: green 37.3 -> 0.5, light gray 61.2 -> 2.2, his 16 hand-turned tiles all agree. A
  pack that puts tiles in walls: 27,335 floor cells right and 0 wrong, walls above the street all right; magenta (arrows) cannot join.
  Trap: the wall code hands each block the list of sides it runs to (for panes), so a tile in a north-south wall faces EAST, not north.
- **"i dont know US signs, but yes use whatever US uses":** `RoadLot.limit`: a limit of 0 (now the default of all three) is the usual one of the country the signs
  are from; American where the road kit has `speedlimit_35_us`. City Kit's `_us` limits are 10 to 75 in fives.
- **City Kit recipes** (his: "stonecutter recopies where we can"): the kit's `scripts/recipes.py`, 398 for all 389 items; its check was proved on three planted faults.
- **City Kit's banner, wordmark and square badge**; `~/.cache/cityworld-citykit/fastgen.sh` runs the kit's generator on the Linux disk (35 s; on /mnt/d 8 min 37 s).
- **His decisions** (checklist notes, 2026-12-30): City Kit and Cyberpunk go out on all twelve lines; Create and MTR track go into the 1.20.1 port; versions 1.0.0 and 1.1.0.
- **Checked, 21:15:** self-test of the final source: only the side copy's build stamp fails, 283 keys (`tiles.floor` new), `populateLots FAILED` 0. City and homes stamped 78 against 8.1.0: only
  ores, stone, moss, wool-and-glass and sugar cane differ, as two runs of the same code do, and the lichen fix. Generated: 25 and 35 in town, 65 at a cities-apart gate.
  Seen on Vivo: floors, the 25 and 35. NOT seen on a client: the kit's icon in the mod list, the 65, crafting. A second self-test with nothing beside it: chests as in round 17
  (1,624 with things in them; the first run's 1,593 was a busy machine).
- **City Kit art review page** (memory `cityworld-82-launch-checklist`).
- **The tower's floors are whole** (his "its floors are half slabs so everything floats - can you make them full blocks in the refit"; checklist `w-pagoda`). `InteriorPlan.raise`,
  kind `LOW` (a slab in the lower half), `SchematicInterior.whole`: every half slab that is a storey's floor, under what stands on it and under low arches too, is doubled; one beside something
  half a block lower (the head of a stair, a way in) stays, and nothing stands on it. Any shell with `Interior:`; the hotel and pagoda have no such floors. Measured offline
  (`~/.cache/cityworld-work/tools-schem/raise/raise.py <schematic> <ground layer> [--noladder] [--all]`, real heights): 3,433 made whole, 4 left, nothing out of reach; with those 4 raised too (planted)
  281 places by the lobby stair are lost. In a world (`tower1` before, `tower3` after; `tools-schem/on_slabs.py <world> tower 45 -12`): 1,038 things stood on half slabs, now 12, all the
  building's own. Seen on Vivo. Jar `spike/cityworld-8.2-dev-round18b.jar` (only `InteriorPlan*` and `SchematicInterior` differ from round 18's), deploy `~/.cache/cityworld-work/deploy-1230d.sh`.
- **Tools:** `~/.cache/cityworld-interiors/selftest/run.sh <name>` waits for the self-test and refuses an old report (`setsid` without `--wait` had returned at once and the old file was read as
  the new run's). Vivo has a side copy for headless worlds: `~/dev/CityWorld-side/go.sh <name> "<probe options>"` (port 25634, City Kit in it; sync `src` first).

**Round 17, 2026-12-30 (uncommitted; his asks of 10:45 to 13:25, word for word in memory
`cityworld-planned-workplaces-and-name-signs`):**
- **Highways between towns have a ruined version** (`worldgen/HighwayRuin`, drawn by `RoadLot`; settings `decay.highways`): potholes, faded
  lines, moss and grass, gaps in decks and barriers, dark tunnels. **"without a train or truck running along roads the
  treas would grow back over":** `RailRuin.grow` stands the biome's own trees, one candidate place in each 5 by 5 square
  by a hash; shares 0.75 on the edges, 0.6 in the median, 0.18 in a lane, 0.4 on a railway's bed, 0.15 of those on open land; settings
  `decay.highways.trees`, `decay.railways.trees` (0 to 4). Measured on his world 211's seed: 697 of 2,217 road columns under
  trees (404 with the first shares, 47 with the overhang alone; Modern 0 of 2,421; overgrowth off 0 of 2,339); two runs
  of it equal in all 2,038 columns. A line: 86 of 3,562 rails under trees, 9 of 22 where it runs in woods. Seen on Vivo.
- **Police cells** (`Support/CellFront`): a lever on the corridor side of every iron cell door, both floors; a pack's own bars
  (`fittings/cell_bars`, `cell_door`) in line with the leaf.
- **"name says law court - but its 1 chunk court - 1 chunk coutgouse and the rest city hall":** a joined government building is one
  institution (`GovernmentBuildingLot.oneUse`, stamp 82). `railruin/institutions.py`: 14 buildings with desk plates, 0
  with plates of two institutions; with neighbours joined on purpose it finds 3. Two buildings of two kinds may stand side by side.
- **Tall shops** (`interiors.shops.maxFloors`, `salesFloors`, `upperStorage`, `loadingBay`); **chillers** (`shops.chilled`,
  `furniture/chiller`, `freezer_cabinet`, `freezer_chest`, `serve_over`).
- **Factories planned** (`Support/FactoryFitter`, `interiors.factories`): control room, belts, vats, racked store, yards.
- **Schematics.** `Interior:` in a sidecar furnishes an empty shell (`Clipboard/SchematicInterior`, `Support/InteriorPlan`; tower, Hotel, pagoda_titan);
  only where a city stands it, not by `/cityschem`. A fit-out line at an empty cell adds its block. The City Kit refits
  Midwich and Condo (`scripts/gen_fitouts.py` there); the pub and richards_house left alone: wood suits them.
- **"ghost zones and districts on journy map with citties apart":** the client plugin never cleared what one world had
  drawn when it was left. Seen both ways on Vivo: the released jar shows world A's streets on B's map, this one does not.
  Leaving such a world still waits for the region being planned (as before, not changed).
- **Broken cables** (`decay.cables`; the pack draws the break, `cityworld_broken` in the bracket): 21 of 63 parted, Modern 0.
- **Cars of blocks** on multi-storey decks (`ParkingLot.deckCar`), wrecks on ruined ones; `Spawns.keepNamed` keeps a file's own state
  (`[askew=true]`) on a piece of several cells.
- **Issue #17, floating Create track on Terrarium's Earth** (settings and an F3 picture came, no seed; the cities are the real world's, so any seed
  meets the same place). Cause: Terrarium's `EarthTerrainEnvelopePostProcessor.enforceChunk`, at the end of the carvers, clears every block
  over its ground. `applyCarvers` has drawn the HIGHWAYS again since 2026-11-23; the railways of 8.0 were never added to it, and their
  sweep then lays track and one gravel block whatever is under them. `RailwayDrawing.draw(.., again)`; parked trains are entities and
  are stood on the first drawing only. **Measured** on 1.21.1 NeoForge at his place (24622 96 -806; Create 6.0.8, Terrarium Expanded 1.1.2, our add-on 1.1.0,
  seed 8675309): released 8.1.0's code hangs 145 of 284 track blocks, up to 5 blocks of air under them; with the fix 0 of the same 284, on a sand and
  grass bank. A station at 24948 98 -806: 38 of 264, then 0; drawn twice, 26 of about 6,460 built cells differ there (moss dice). Tools `~/.cache/cityworld-issues/`
  (`probe.sh`, `floating.py`, `station_cmp.py`, `fix17.py [--flag]`, which puts the change on a line: `--flag` where `setBlockState` takes a boolean).
- **Issue #19, "refuses to recognise Create 6.0.8":** Create track is the 1.21.1 line's own. On 1.20.1 (6.0.8 is that version's newest) a real Forge
  server with released 8.1.0 and Create 6.0.8 starts, generates 2,025 chunks with no error, Create's ores in the ground, and vanilla rails. On 1.21.1 the same 6.0.8 is found and its track laid (the runs above).
- **Rack posts one block high** in a storey three blocks high (the kit agent's find: 93 in a Cyberpunk city): racked to the ceiling now; `rackposts.py fact17`
  29 posts of one block, now 29 of three with 29 more beams.
- **GitHub issue forms**: `.github/ISSUE_TEMPLATE/{bug,mod_support,feature,config}.yml`.
- **Closed 15:58, 2026-12-30.** Self-test of the final source: only the side copy's build stamp fails; 282 keys, none gone or new against round 16; `populateLots FAILED` 0.
  Stocked shelves 3,838 -> 760 and chests with items 6,221 -> 1,623 against round 16 (tall shops keep fewer sales floors; not traced to a lot). Vanilla rails on Terrarium: 168 of 357
  floating, then 0. Seen on Vivo: ruined highway, cells, chillers, factory, racks, Midwich, Condo, cables, wrecks, car parks. Deployed to `CityWork-ReForged` (CityWorld, kit `kit-1230-round17b.jar`) and
  `CyberPunk` (CityWorld, `cyberpunk-round17.jar`); jars in `~/.cache/cityworld-cyberpunk/spike/`. NOT seen on a client: the railway fix, and Cyberpunk's new pieces.
- **Traps paid for:** a control run without `SEED=` is another world; `office_shop_map.py` read a vine over a stair's top step as a
  wall (99 cells "unreachable"); a probe's world has no spawn area, so a client spends minutes making it.

**Uncommitted on master (all of it for an 8.2.0; CHANGELOG "Unreleased" lists each): `MADE_WITH` is 82** (the
  thirteen presets too) for 8.2's apartment walls (`MADE_WITH_FLAT_WALLS`, `OfficeBuildingLot.getFloorsInteriorStyle`:
  the constructor ran `calculateOptions` before `contentStyle` was set, so 5 apartment chunks in 15 had no walls).
  **Also uncommitted, the owner's 2026-12-27 order ("yes add the tower setting and start the apartment spike"):**
  `cities.lots.towerShapes` (which stepped shapes a tower may take; measured, the roll unchanged) and **planned
  flats, a spike**: `Support/FlatPlan` (pure Java, proved outside the game by `~/.cache/cityworld-interiors/try.sh`)
  plans each apartment floor as a hall from the stairs, flats with one front door, rooms with roles and a kept
  walkway; `FinishedBuildingLot.planFlats/drawFlats`, `OfficeBuildingLot.plansFlats`, settings
  `treasures.interiors.flats`. **Its measure is `scripts/floor_plan.py`** (a floor walked in the generated blocks,
  unreachable floor in red) against a world with `flats.planned` false: the plan's own check passed on every floor
  while the world had sealed rooms. What is placeholder, the A/B worlds and the traps: memory
  `cityworld-interiors-planned-layouts`. Houses by archetype are NOT started. **Master's self-test with all of it
  (2026-12-27 17:43): PASS**, the same 278 keys, the three plan hashes, `roads.laid`, railway and language keys equal
  to the run before stamp 82, `populateLots FAILED` 0; fourteen readback keys differ (the world is stamped 82 now:
  blocks, beds, barrels, also orchard logs, flowers and a mall's paintings), NOT separated from run-to-run variation
  (reports in `~/.cache/cityworld-interiors/selftest/`).
  **Added 2026-12-27 night and 2026-12-28 (same tree, uncommitted):** studio floors and an open lobby floor
  (`interiors.flats.studios` / `lobbies`), L sofas; for road kits: kerbs laid AFTER a street's arms are paved
  and along a bend's curve, corner shapes (a kerb block with `shape`), no kerb over a manhole lid, a `stop_line`
  piece by surface, `<sign>_us` in a world that drives on the right, Give Way at a T in one that drives on the
  left (the kerb order, curve, corners and Give Way are stamp 82; the lid and the crossing sign standing ON the
  pavement are not gated); pools `#cityworld:fittings/stairwell`, `fittings/rail_stop_marker`,
  `rail_terminus_marker` (a named stop marker marks stops without Improvement Minecarts). **Self-test with all of
  it, 2026-12-28 02:12 to 02:33: PASS**, 278 keys, the three plan hashes, `roads.laid` and the railway keys equal
  to the run before, `populateLots FAILED` 0. **A world stamped 78 generates as released 8.1.0 does: checked on
  1.21.11** (two areas, cell by cell against the tag's source with two same-code controls; only the two ungated
  fixes differ, and with the City Kit one office cubicle, by the spawn-file `group` change that needs a pack
  using `group`). The tools, the traps and a pre-existing 8.1.0 fault found on the way (a viaduct station's
  platform base missing in some runs) are in memory `cityworld-interiors-planned-layouts`. Probes with the kit
  and client looks: `~/.cache/cityworld-citykit/` (`kitprobe.sh`, `kit_scan.py`, `kerb_scan.py`, `kitclient.sh`).
  **Added 2026-12-28 morning (same tree, uncommitted; his asks "look into the dumpsters and viaduct platform base"
  and "what is in a lobby floor? can we fit it out appropriately"):** `worldgen/Drawn.set` (the station, crossing
  and railway drawings write straight into the chunk, which left a replaced block's entity data behind: "Failed to
  create block entity" in the log; a Cyberpunk probe's 4 such lines went to 0); `StationDrawing.Plan.fill(chunk,
  slopes, groundCap)` (a viaduct station's platform base: the late drawing took the heightmap, already raised by
  a neighbour's share of the platform, for the ground; with the street level as the cap all 152 base cells equal
  the one complete run, while the heightmap was still wrong; NOT gated, a fault in every world); **the lobby
  fit-out**: `FlatPlan.Role.RECEPTION/MAIL/LOUNGE`, `Furniture.reception/mailboxes/lounge/doormat`, pool
  `#cityworld:furniture/mailbox`, room-file places `lobby/*`, one desk a block (the chunk with none of its
  building north or west), and the lobby's street doors are now only those `doExteriorDoor` cuts (even chunk x:
  west and east; odd: north and south). Probed with and without the kit (`~/.cache/cityworld-citykit/lobby_map.py`,
  `scripts/floor_plan.py`); seen on NO client. **Self-test with all of it, 10:22 to 10:41: PASS**, 278 keys, the
  plan hashes, `roads.laid` and the railway keys equal to the night's run, `populateLots FAILED` 0. The test jar of
  10:42 (scanned 0/0/0, `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook.jar`) is in `CityWork-ReForged`
  and `CyberPunk` as `cityworld-8.1.0+mc1.21.11-hooks82.jar` (stamp `DEPLOYED-8.2-dev-lobby-dumpster-viaduct-...-1042`).
  **Added 2026-12-28 midday (same tree, uncommitted; his asks of 10:50 and 11:45, word for word in memory
  `cityworld-client-addon-city-stuff`):** **house gardens** (`Support/Gardens`, `Plats/Rural/GardenLot`, settings
  `cities.lots.gardens`, stamp 82): a fence, a hedge or a pack's picket fence round a house beside a road, a gate,
  a path to the nearest door, a mailbox at the gate (`#cityworld:fittings/garden_fence`, `hedge`, `house_mailbox`,
  `garden_path`, `garden_flower`, `garden_decor`), back yards in the middle of a block, some halved between two
  houses; a pavement spawn file of a house mailbox rests in a world with gardens (Decocraft's). And a stairwell's
  tread is picked in its district and look in an 82 world (it was picked with neither on the thread). The rules,
  the traps and the measure (`~/.cache/cityworld-citykit/garden_map.py`, `--planted` proves its three fault
  counts) are in memory `cityworld-house-gardens`. **The City Kit** (its repo, uncommitted) gained `mailbox_bank`,
  `mailbox`, `white_mailbox`, `white_picket_fence` and gate, and three indoor stairwell stairs with landings
  (`concrete_`, `terrazzo_`, `carpeted_stairs`: `fittings/stairwell`; the steel fire escape stays for
  `district/industrial`): its `PLAN.md` section 7. **Checked:** three neighbourhood probes (no doubled fence, no
  corner gap, no blocked door; with the kit jar 617 picket fences, 4 gates, 12 mailboxes, the three stairs in
  stairwells); a stamp-78 world against released 8.1.0 with same-code controls of BOTH builds: nothing of the
  gardens, only the kit's 8.2 pools and the two ungated fixes. **Not shown:** an industrial lot with a stairwell
  (none in the sweep); the whole-block-pavement branch (seen only forced on); anything on a client. ⚠ Found on
  the way, in RELEASED 8.1.0: a factory's window pattern differs between two runs of the same code on the same
  seed (`~/.cache/cityworld-interiors/stamp78/G-A` against `G-A2`, chunk -6,-2): not looked into.
  **Self-test with the gardens and the stairwell change, 12:44 to 13:09: PASS**, 278 keys, 9 differing of the
  run-to-run kinds, plan hashes and `roads.laid` equal. **In his instances since 13:15:** `CityWork-ReForged` and
  `CyberPunk` hold that build as `cityworld-8.1.0+mc1.21.11-hooks82.jar` (stamp `DEPLOYED-8.2-dev-gardens-stairs-
  ...-1310`; cached `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook.jar`), `CityWork-ReForged` the kit
  jar of 12:10 (mailboxes, picket fence, indoor stairs). A NEW world is needed for gardens (stamp 82).
  **Round 3, his asks of 13:05 (in memory, word for word; same tree, uncommitted):** pools
  `#cityworld:light/strip` and `light/strip_broken` (a subway's rod lines become wall strips: `Subway.rods`,
  ungated; office, shop, works and government ceilings: `FinishedBuildingLot.lightInterior(generator, ...)`,
  `stripLit()`, stamp 82; settings `treasures.interiors.lights`), a back yard's sand garden and stepping-stone
  paths (`Gardens.sandGarden`, `way`; `lots.gardens.sandGardens`, `steppingStones`; the zen palette parts), and
  `SupportBlocks.joinFurniture` asks neighbours of the same CLASS, not only the same block (two colours of a
  pack's sofa meeting in a corner; ungated; `~/.cache/cityworld-citykit/sofa_scan.py`: 10 of 814 before, 0
  after). His sofa picture was the KIT's corner MODEL, redrawn there. The kit (its `PLAN.md` section 8): `gas_pump`
  on the three gas stations by schematic fit-outs (they stand aside for UCM and Immersive Vehicles), `strip_light`
  and `flickering_strip_light`, the zen palette tags, coupling by hand, a train CityWorld parks starts on
  automatic. **Checked:** probes with the real kit jar (1,698 subway strips all on a wall, no end rod left; 586
  ceiling strips; 32 pump halves at a gas_stop; a sand garden; 63 stones as paths; gardens' three fault counts 0;
  no block-entity failure); the kit's trains HEADLESS over RCON (`~/.cache/cityworld-citykit/traintest.sh`: a
  parked train waits, runs, stops over a marker, turns at a terminus, carriages 3.35 behind; a control stays;
  two nose to nose turn back). **Self-test 13:45 to 14:15: PASS**, 278 keys, plan hashes, `roads.laid`, railway
  and language keys equal. **Not checked:** anything on a client; coupling by hand (needs a player); a stamp-78
  comparison of this round; strips in a ruined subway.
  **Round 4, his asks of 14:00 (Cyberpunk's trains; memory `cityworld-cyberpunk-rails-arc`, that repo's PLAN.md
  6q, uncommitted there):** both trains redrawn to the measured clearances (one block wide below the platform
  top, floor a pixel over it; the metro 22 px wide and 45 high, capped by the tunnel's shoulder; the maglev 40
  wide), the City Kit's automatic mode and markers carried over, two faults found by running it and repaired in
  BOTH mods' train entity (a train took another train for the end of the line; a train pushing its carriages home
  ran them into the buffers). **Here, same tree:** `Railway.stopRail()` lays the line's own track over a pack's
  stop marker (it laid vanilla rail: a break in Cyberpunk's guideway at every stop; ungated, acts only where a
  pack names a marker; in a generated Cyberpunk world all 46 markers now lie under monorail or maglev track, and
  parked trains stood about 195 ticks over them). **Self-test with it, 15:50 to 16:19: PASS**, 278 keys, plan
  hashes, `roads.laid`, railway and language keys equal to the 14:15 run, `populateLots FAILED` 0. Rigs: `~/.cache/cityworld-cyberpunk/autotrain/` (Cyberpunk, port 25640),
  `~/.cache/cityworld-citykit/traintest.sh` (the kit, side copy). **Nothing of round 4 seen on a client.**
  **Round 5, his asks of 16:30 (whole, in memory `cityworld-interiors-planned-layouts`: thin the subway's
  pillars; storage on floors too small for a studio; kitchens and bathrooms fleshed out; offices and shops PLANNED
  as the flats were; big-letter building name signs above doors):**
  - DONE here: `#cityworld:fittings/subway_pillar` (shipped `stone_brick_wall`; stamp 82): a hall pillar is a
    full plinth at platform height and a wall column above, the pair joined across the hall (`Subway.hall`,
    `joined`). **Seen in his game 2026-12-28 evening: "the stone brick walls pillars in subways look amazine"**: keep
    them. Probed: 52 columns, every one five high with its twin, FAILED 0. **Self-test 18:09 to
    18:39: PASS**, 278 keys, plan hashes, `roads.laid`, all railway, subway and language keys equal to the 16:19 run
    (`after-pillars-1228.json` is the baseline to compare the agents' merged work with).
  - DONE here (evening): **the run-to-run façade difference found and fixed** (the factory at chunk -6,-2 noted
    above was one case): a building's chunks share one `Factories/MaterialFactory`, which held the first chunk's own
    dice, and chunks are drawn on different threads; the RANDOM window rhythm and every decayed pane threw them, and
    moved that chunk's later throws too. In a stamp-82 world they go by the cell's place (`byPlace`). Two runs of one
    code over 361 chunks: 1,898 built cells differed before, 88 after (wildflowers; about 25 wall fittings of the
    kit's on one building and two road signs, a smaller order effect NOT looked into), no window or container.
    `~/.cache/cityworld-citykit/twice.sh <name> "<probe options>"` runs the pair, `world_diff.py A B --built`
    compares two worlds in two seconds. A world stamped 78 still differs from run to run there: expect it in an A/B.
    **And in a ruined (APOCALYPSE) city** the blast rubble did the same (`Support/WorldBlocks.sprinkleDebris`, one dice
    for a chunk's whole demolition): each item goes by its place now (`debrisItem`, stamp 82). 82 chunks, two runs:
    1,869 built cells differed with the window fix alone, 54 with both (moss, mushrooms, a few kit wall fittings); the
    share of glass is as before (12,876 against 12,891 and 12,881). `~/.cache/cityworld-citykit/decayed2.sh`.
  - WAS in progress, four agents, all finished by 21:00 and merged (see "Round 5 MERGED" below) (started 16:40): the kit's blocks in `/mnt/d/Repos/sable/CityWorld-CityKit`
    (bathroom, kitchen, shop, office; its PLAN.md section 9; renders `~/.cache/cityworld-citykit/renders-round5/`),
    and three in SIDE COPIES of this tree, `~/.cache/cityworld-work/{flats,offices,signs}` (ports 25632/4/6; brief
    `COMMON.md` there): `flats` = storage floors, bathrooms by size, kitchens; `offices` = planned offices and
    shops; `signs` = building names on vanilla `text_display` entities. **`~/.cache/cityworld-work/base` is this
    tree's `src` and `scripts` as copied at 16:38** (before the pillar change): each agent's work comes back by a
    three-way merge per file (`git merge-file <master> <base> <theirs>`; new files copied), then compile, probe,
    self-test HERE. New furniture pools agreed with all four: `furniture/shower`, `basin`, `towel_rack`,
    `bathroom_cabinet`, `wall_unit`, `oven_hood`, `dryer`, `kettle`, `blender`, `jar`, `spice_rack`, `knife_rack`,
    `checkout`, `goods_shelf`, `peg_shelf`, `clothes_rail`, `chiller`, `partition`, `meeting_table`, `whiteboard`,
    `water_cooler`, `photocopier`. Nothing an agent reports is true until checked here. The merge tool:
    `~/.cache/cityworld-work/merge-back.py <name> [--apply]` (dry run without `--apply`). All four were cut off by a
    usage limit at 16:55; new agents (Opus: a RESUMED agent keeps its old model) took over at 18:20 from the briefs
    and logs in `~/.cache/cityworld-work/handover/`. The kit agent also has the kit's trains to redraw, last.
  **In his instances since 16:50 (both took every jar):** `CityWork-ReForged` and `CyberPunk`: the CityWorld jar
  of 16:47 (`DEPLOYED-8.2-dev-thin-pillars-...-1647`, cached `~/.cache/cityworld-cyberpunk/spike/
  cityworld-8.2-dev-hook.jar`); `CityWork-ReForged` the kit jar of 15:33 (the two train repairs); `CyberPunk`
  Cyberpunk `cyberpunk-rails-f.jar` of 15:29. He confirmed coupling by hand works (the kit's, 16:30).
  **Round 6, his asks of 19:12 to 20:00 (trains of BOTH mods, Cyberpunk's strip lights and monorail beam, stair rails; his
  words in memory `cityworld-cyberpunk-rails-arc` and `cityworld-client-addon-city-stuff`): DONE, uncommitted**, the records
  are the kit's PLAN.md sections 10 and 11 and Cyberpunk's 6r. Checked headless (`~/.cache/cityworld-cyberpunk/autotrain/
  doors.py`, 89 claims; a generated Cyberpunk city, its stations and strips) and on a client on Vivo (doors, beam, strips,
  a player riding, automatic by the jump key, off onto the platform, coupling and uncoupling by sneak-use, the stair rails
  by a wall). The kit agent is finished; its blocks (section 9) were NOT yet laid by CityWorld in a generated world. In
  `CyberPunk` since 20:31: `cyberpunk-rails-i.jar`. In `CityWork-ReForged` since 20:50: the kit jar of 20:27 (stamp
  `DEPLOYED-citykit-0.1.0-rooms-doors-stairrails-1228-2027`). **Self-test with the pillars and the window fix, 19:06 to 20:11: PASS**
  (`after-windows-1228.json`, 278 keys, plan hashes and `roads.laid` equal); the rubble change came after it.
  **Round 5 MERGED here, 2026-12-28 21:05 (uncommitted; all three agents finished):** flats (`Support/RoomFit`, `FitKitchen`,
  `FitBathroom`, `FitStore`, `FitBed`, `FlatPlan.storage`), offices and shops (`Plats/WorkFloors`, `Support/FloorGrid`,
  `OfficePlan`, `OfficeFitter`, `ShopPlan`, `ShopFloor`, `worldgen/WorkplaceSettings`), names on buildings
  (`Support/BuildingNames`, `BuildingSigns`, `TextSigns`, `worldgen/SignStyles`, registry `cityworld:sign_style`,
  `cities.lots.signs`; vanilla text displays). All stamp 82. ⚠ `Lots` is at sixteen fields now. Added here on top:
  `FurnitureTags.pickLike` (a kitchen's sink and wall units in the look of its units) and `SupportBlocks.isBeforeKeptDoor`
  (no street piece before a street door). The measures: `scripts/room_map.py`, `scripts/office_shop_map.py` (both with
  `--planted`), `~/.cache/cityworld-work/tools-signs/signs_scan.py`, `~/.cache/cityworld-citykit/{kitchen_looks,l_corners,
  doorway_clutter}.py`; a probe in a side copy with the kit: `~/.cache/cityworld-citykit/sideprobe.sh <copy> "<options>"
  <name>`. Copies of `src` before each merge: `~/.cache/cityworld-work/master-before-{flats,offices,signs}`. For the
  port: `SignStyles.bind` and the registry by hand on the lines, two constants in `TextSigns` (1.20.1, 1.21.1).
  **Checked, 2026-12-28 21:11 to 21:45:** self-test of the merge PASS (`after-merge-1228.json`: 278 keys, plan hashes and
  `roads.laid` equal, FAILED 0); a downtown with the kit (289 to 441 chunks): shop faults 0, no door blocked, sign faults
  0, offices one unreachable cell and eight cosmetic; **a world stamped 78 against released 8.1.0**, two runs of each
  over 289 chunks without a pack: 929 cells differ, fewer than between mixed pairs (3,038 and 1,480), no name, planned
  office, shop or flat among them (`~/.cache/cityworld-interiors/stamp78/run-in.sh <side copy> <A|B> <name> "<options>"`,
  `~/.cache/cityworld-work/tools-offices/fourway.py`). After that merge's self-test three small changes: street doors kept
  clear, a pack's racks on stock floors, a stock room's side racks face the room (`ShopPlan.furnish`).
  **Self-test of that final source, 21:32 to 21:55, in the side copy** (`final-1228.json`): 278 keys, plan hashes, roads,
  railway and language keys equal to the merge's, FAILED 0; its one failure is the build stamp, "unknown" in a copy without
  `.git` (the jar's own is right). **In both instances since 21:57:** that build as
  `cityworld-8.1.0+mc1.21.11-hooks82.jar` (stamp `DEPLOYED-8.2-dev-rooms-offices-signs-1e070e37-dirty-1228-2150`; the
  jar before it is kept as `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook-1647-thin-pillars.jar`). Seen on a
  client (Vivo, with the kit): office floors, cubicles, a meeting room, shops, a stock floor, a studio kitchen, a big
  bathroom, names by day and night. **Not shown:** a storage floor of a tapered tower on a client; what stocked vanilla
  shelves cost in frames (self-test world 227 before, 3,860 now; at most about 380 within view in a city without a pack;
  Vivo draws in software, its readings said nothing); street lamps stand before a letter or two of some names.
  **Asks of CityWorld the Cyberpunk agent listed, NOT done:** the tunnel's shoulder caps the metro's height at 47
  px, `Railway.SPACING` (3.35) is one number for every pack's car length. (The kit's own trains were redrawn to the
  measured clearances by the kit agent, 2026-12-28 evening.)
  **Not done:** the eleven lines, a release, the registered-sites API (memory `cityworld-registered-sites-api`:
  a design study only, its claims unchecked).
  **Round 7, his test evening of 2026-12-28 (22:05 to 23:58; each remark word for word in memory
  `cityworld-planned-workplaces-and-name-signs` and `cityworld-client-addon-city-stuff`), same tree, uncommitted. In
  master since 00:41 on 2026-12-29:** a small bathroom in one-room flats; JourneyMap's info line at once on joining
  (`compat` client plugin); a block of ONE storey has flats, not only a lobby; **offices**: partitions run through the
  desks, filing cabinets, a washroom (`Support/Washroom`), phones, a coffee machine, no candle (`decor/not_at_work`),
  a cabinet faces the chair; **loot**: ovens empty, cupboards by what they are (`ContainerLoot`); **corner shops**
  (`Support/CornerShop`, `PlannedShop`, `ShopPlan.house`, `StructureOnGroundProvider`'s `shop`): the ground floor
  planned as a shop, a home upstairs; racks two high under the arches (`ArchUnits`, `ShopFitter`, `ShopFloor.stacks`);
  **nothing is stood where it would shut off floor** (`Furniture.shutsOff`: houses, planned flats, the clutter pass).
  All stamp 82 but the loot of cookers and JourneyMap. New pools: `filing_cabinet`, `desk_phone`, `conference_phone`,
  `coffee_machine`, `stall_panel`, `stall_door`, `hand_dryer`.
  **Merged 01:20 to 02:10:** a lamp beside whatever stands in a room's middle (`FloorGrid.lampAt`, `lightRoom`,
  `Furniture.lampIfNone`; every bathroom of 442 lit, 128 of 428 and 12 of 14 dark before); the names' second round
  (`Support/SignDesign`, `SignRuins`, `SignTools`; `cities.lots.signs.{sizes,rounded,ruin,byHand}`; a Customize switch): three
  sizes by share of the front, rounded boards, ruined ones, and taken down, put up and written by a vanilla client.
  **Checked (headless, his seed and settings: `~/.cache/cityworld-citykit/hisprobe.sh <copy> "<options>" <name>`):**
  4 corner shops, every fault 0; 32 house floors with none shut off (11 of 31 before; `~/.cache/cityworld-work/
  tools-offices/houses.py`); 41 office floors, faults 0, candles 0; flats' boxed-in cells 142 to 16 in 2,178 rooms with
  the same pieces placed; 12 of 12 racks two high. **A world stamped 78 downtown** (289 chunks, two runs of each build):
  only window and ore dice differ, as between two runs of 8.1.0. **Seen on a client** (`sideclient.sh`, this machine):
  the corner shop outside and in, its living room, three arch shops; the kit's shower, stalls, phones, coffee machine and
  filing cabinets as CityWorld laid them; three names in his downtown. **The dry-run merge tool:**
  `~/.cache/cityworld-work/bring-back.py <copy> <base> [--apply]`.
  **Of the names, checked by me on the merged tree:** the scan's 22 faults 0 downtown and in his neighbourhood
  (`~/.cache/cityworld-work/tools-signs2/signs2_scan.py <world> --copy <tree>`, `--planted` proves each); no display at all
  with `enabled` false; not one built block differs from the same area without the merge; 21 signs a city built itself each
  fell with their wall as one item (`tools-offices/signfall.sh`); a world stamped 78 has none and differs from released 8.1.0 by
  946 cells of windows and ores in 289 chunks, as two runs of 8.1.0 do. **From the agent only:** everything a player's hand does
  to them (a vanilla client on Vivo), 13 ways of losing a wall, ruins, the Chinese world. **Self-test of the merged source,
  01:46 to 02:15, in the side copy: PASS but for the build stamp a copy without `.git` lacks** (`final-1229.json`): the 278
  keys, plan hashes and `roads.laid` equal, FAILED 0; after it one constant in `SignRuins` (the jar equals the tested build
  but for that class). **In his instances since 02:20:** `CityWork-ReForged` and `CyberPunk` hold that build as
  `cityworld-8.1.0+mc1.21.11-hooks82.jar` (stamp `DEPLOYED-8.2-dev-cornershops-washrooms-namesigns-...-1229-0219`; the one
  before is `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook-2150-rooms-offices-signs.jar`), `CityWork-ReForged` the kit jar
  of 01:16, `CyberPunk` `cyberpunk-rails-j.jar` (trains turn back at the edge of the running area; six models mended). A NEW world
  is needed. **Open for him:** small is the commonest size of a name; a building to let is still an open shell of odds and
  ends; mainline trains stand only at a line's ends (`throughTrains` 0).
  **Round 8, his answers of 2026-12-29 09:20 (whole, in memory `cityworld-planned-workplaces-and-name-signs`), same tree,
  uncommitted:** *"yes have mainline trains wait at stations along the line too. and yes emptyer vacant lots. Maybe some storage
  bits instead, so it looks like someone moving out or in."* `roads.kinds.railways.throughTrains` is 0.5 now (stamp 82; the
  Customize row sets both odds); **buildings to let** (`Support/FitVacant`, settings `treasures.interiors.vacant`, pool
  `#cityworld:furniture/moving_box`): open floors, half of them bare, the rest a few heaps. Measures:
  `~/.cache/cityworld-work/tools-offices/vacant_map.py` (needs the TRACE line `~/.cache/cityworld-work/sync-trace.sh` adds in a
  side copy), `~/.cache/cityworld-citykit/rail_line.sh <name> we:10:2:10` (a line through three stations: five trains, none in a
  world stamped 78, `rail78.sh`). ⚠ A world's stamp comes from the SOURCE's presets: a settings pack cannot change it.
  **Checked:** 163 vacant floors downtown on his seed, nothing shut off, in the air or dark, 80 with something on them; seen on a
  client (Vivo): boxes, sheeted desks, the decorators' scaffold. A parked train stands its ten seconds (`trainStationDwell`), then
  runs; three seen waiting at two stations with time frozen (`tick freeze` first: a client loads slower than ten seconds). A world stamped 78 against released 8.1.0 (289 chunks, two runs of each): 1,088 cells, all window, ore, cobweb and grass
  dice. **Self-test 10:01 to 10:21 in the side copy: PASS but for the build stamp a copy without `.git` lacks**
  (`vacant-trains-1229.json`; keys, plan hashes, `roads.laid`, railway and language keys equal to `final-1229.json`, FAILED 0).
  Cyberpunk's last flickering faces are gone (its PLAN.md 6u: 13,231 states, 0 pairs, measured from the files). **In his instances
  since 10:21:** both hold that build as `cityworld-8.1.0+mc1.21.11-hooks82.jar` (stamp `DEPLOYED-8.2-dev-throughtrains-vacant-
  ...-1229-1008`; the one before is `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook-0219-cornershops-namesigns.jar`),
  `CityWork-ReForged` the kit jar of 09:36, `CyberPunk` `cyberpunk-rails-k.jar`. A NEW world is needed.
  **Round 9, 2026-12-29 afternoon (uncommitted; his words: "I feel like the houses look a little too well-preserved for the
  Apocalypse style" was a Discord player's remark, *"personally i think its spot on - i wanted 'i am legend" style"*, then
  *"yeah, unlock the dial for the Apocalypse type in 8.2 please"*):** an Apocalypse's own `decay` settings count in a
  stamp-82 world (`CityWorldSettings.takeOwnDecay`, called where the generator sets `flatWalls`); a value left at its general
  default (1.0 / 1.0 / 0.0 / 0.20) still means the style's 0.5 / 0.4 / 0.3 / no fire. **The default stays: do not raise it.**
  Also: the Customize style switch keeps a pack's numbers, an export from the ruined Nether writes its overworld's, the
  settings example shows 0.5 for an Apocalypse. No Customize row (offered to him). Measured (`~/.cache/cityworld-decaydial/`:
  `dial82.sh` makes the worlds, `ruin.py` the share of each house gone): 5% unset, 32% at 1.1; a world stamped 78 asking for
  1.1 stays at the style's. New self-test key `decay.damage`. **EXAMPLES.md section 26** is the 8.2 text; the wiki has the
  8.1.0 text of it (an all-ruined Modern world, kept in `~/.cache/cityworld-decaydial/wikiroot/`): the 8.2 release's
  `gen-wiki.sh --push` replaces it.
  **Self-test 13:26 to 13:48 in the side copy: PASS but for the build stamp a copy without `.git` lacks**
  (`dial-1229.json`: the 279 keys and `decay.damage`, plan hashes and `roads.laid` equal, FAILED 0). The wiki's preset was
  loaded through the Presets page on a client with the released 8.1.0 jar (Vivo, `preset-run.sh`); the 8.2 dial on NO client,
  only in generated worlds. **In his instances since 13:50:** both hold that build as
  `cityworld-8.1.0+mc1.21.11-hooks82.jar` (stamp `DEPLOYED-8.2-dev-apocalypse-dial-...-1229-1334`; the one before is
  `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-hook-1008-throughtrains-vacant.jar`).
  **Round 10, 2026-12-29 afternoon (uncommitted; his asks of 13:50 to 15:57, word for word in memory
  `cityworld-planned-workplaces-and-name-signs` and `cityworld-client-addon-city-stuff`):** the blank building sign in the
  creative Functional Blocks tab (`CityWorldClient.onBuildCreativeTab`: a client with CityWorld only); **station signs**
  (`BuildingNames` kinds `subway`, `platform`; `SubwayStationLot`, `Subway`); a vacant part joined to a library is library
  (`EmptyBuildingLot.isToLet`); **name plates on desks** (`Support/DeskPlates`, form `desk` of a `sign_style`, lists
  `deskPlates.<kind>`, `cities.lots.signs.desks`; by hand: a building sign used on the TOP of a block); **frosted windows**
  (`Support/FrostedGlass`, `interiors.bathrooms.frosted`, pools `fittings/frosted_glass`, `_pane`): flats' and houses'
  bathrooms, offices' washrooms. All stamp 82. The kit (its PLAN.md section 13): desk tops run on to a partition behind
  them, frosted glass and pane, no cushion's or desk edge's picture squeezed.
  **Checked headless** (his seed, with and without the kit; a neighbourhood): 374, 326 and 73 plates, every fault 0
  (`~/.cache/cityworld-work/tools-desks/desk_scan.py`); no clear glass in 524 bathrooms (`frost_scan.py`) nor within
  sight of 1,376 toilets, stalls and basins (`washroom_scan.py <world> x0 x1 z0 z1`), each with `--planted`; the names' scan 0
  (`signs2_scan.py`, which passes over desk plates and knows a station's boards); a world stamped 78 has no plate and no
  frosted glass, and differs from 8.1.0 by window, ore and mangrove dice, as two runs of 8.1.0 do.
  The plan is untouched: the area of his office picture, made by the source of before and after, is equal in every chunk; with
  his seed, settings AND his own schematics it is his world, and the window he photographed (-294, 71, 609) is frosted
  (`~/.cache/cityworld-citykit/hisprobe205.sh`; without his schematics that office comes out a shop).
  **Seen on a client** (Vivo, 1.21.11 NeoForge, with the kit; pictures `~/.cache/cityworld-work/shots-r10/`): a tower's frosted
  bathrooms beside clear kitchens, two reception plates, an executive's, the station's entrance and platform boards, the sofas
  and chairs, the sign in the creative tab (after the last hanging sign, before the chests), a plate put on a desk by hand,
  written and taken off again. **In his instances:** `CyberPunk` since 16:16 (stamp `DEPLOYED-8.2-dev-deskplates-stations-
  frosted-...-1229-1613`; jar kept as `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-round10.jar`); `CityWork-ReForged`
  was open: `~/.cache/cityworld-work/deploy-1229c.sh` puts that jar and the kit's of 16:10 there once it is closed (it skips a
  jar in use, and says which are in). A NEW world is needed for all but the kit's models and the creative tab.
  **Self-test of that source, 15:49 to 16:28 in the side copy: PASS but for the build stamp a copy without `.git` lacks**
  (`desks-1229.json`: the 280 keys, plan hashes, roads, railway, subway and language keys equal to `dial-1229.json`, FAILED 0).
  Two signs fewer are meant (37 to 35: a station's big board stands in place of the two small ones over that door), and 56
  clear panes are frosted. The desk backs were seen on the client too (`shots-r10/s5.png`).
  **Round 11, 2026-12-29 evening (uncommitted; his asks of 16:55 to 17:20, word for word in memory
  `cityworld-client-addon-city-stuff`):** "messy roof", "give way signs wrong way around?", a railway cutting a piece out of a
  road bridge, wooden fences all over industrial lots ("about 3:1"). All stamp 82:
  - **Hipped roofs of L-shaped houses** (`StructureOnGroundProvider`, ANGLED): a course keeps a cell only under all EIGHT of the
    course below, and `cornerFacing` turns the corners of a ridge two blocks wide. `~/.cache/cityworld-work/tools-roofs/
    roof_scan.py`: 28 bare slope sides on his three hipped houses before, 0 after; seen on a client from his own spot.
  - **A line on the ground passes under a street's raised bridge** (`CountryRailDrawing.drawPiece`: `beneath`); where it would meet
    the bridge's slope, or runs on its viaduct, the whole street is the low deck (`RoadLot.clearOfRailway`). His bridge
    (chunk 552,624 of his seed) seen whole on a client; a viaduct over a low deck in generated blocks.
  - **`cities.lots.metalFences`** (0.75; `Lots` has a flat `Tail` now, so there is room again): the thirds were building, metal, wood.
  - **Nothing hangs on a road bridge's sides** (`Spawns.foreign`): 27 and 33 of the kit's ducts and air conditioners on his, 0 now.
  - **The kit's tall give-way sign is out of generation** (its PLAN.md section 13): all 18 found were wrong by the rules of the
    road, none of the 10 CityWorld stands itself (`road_signs.py`).
  A world stamped 78 has the roofs of released 8.1.0 (505 stair and roof cells, 0 differ; same packs in both, or every cell does).
  So has it his bridge, cut as before, and his industrial district (`tools-roofs/old78.sh`: 301,056 cells of the district, 0 differ;
  round the bridge only water plants, as between two runs of 8.1.0, and 45 cells of buried ore and stone). Not shown: a line at a
  bridge's SLOPE (none met in the plans searched). Seen, not changed (8.0's): where a single-track line leaves the arches, whose
  deck is always two tracks wide, for a narrow span, the wide deck's end has no wall across it (8832..8847, 73, 8713..8715).
  **Self-test 17:39 to 18:07 in the side copy: PASS but for the build stamp a copy without `.git` lacks**
  (`bridge-roofs-1229.json`: the 280 keys, plan hashes and `roads.laid` equal to `desks-1229.json`, FAILED 0); the deployed jar's
  1,086 classes equal that build's. **In his instances:** `CyberPunk` since 18:08 (stamp `DEPLOYED-8.2-dev-roofs-railbridges-
  metalfences-...-1229-1742`; jar kept as `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-round11.jar`);
  `CityWork-ReForged` was open: `~/.cache/cityworld-work/deploy-1229d.sh` puts that jar and the kit's of 16:59
  (`~/.cache/cityworld-citykit/jars/kit-1229-1659.jar`) there once it is closed (it replaces `deploy-1229c.sh` of round 10; its
  output, and the `DEPLOYED-` stamps in the folder, say which are in). A NEW world is needed.
  **Round 12, 2026-12-29 evening (uncommitted; his words of 18:52 in memory `cityworld-interiors-planned-layouts`):** "weird 1 chunk
  building - with bricks lining inside the windows". An apartment block of one storey and one chunk with stairs in its middle had no
  room for a hall and flats: every such block was built with NO home, its strips solid. Stamp 82: it is a **home on the ground**
  (`FlatPlan.home`), and on every floor of flats a strip too narrow for a room, or a wall that parts nothing, is hall
  (`FlatPlan.landings`). Outside the game (`~/.cache/cityworld-interiors/try.sh home`, `single`, and plain; `-Dquick=true` leaves the
  planted faults out): 1,440 homes, 0 faults, 4,320 planted faults caught; upper floors keep the same 23,267 flats and their rooms, brick
  behind windows 46,416 cells to 6,321. His building regenerated and seen on a client (Vivo, `~/.cache/cityworld-work/shots-s12/`); 289
  chunks round it: `room_map.py` finds 3 cut-off cells in two rooms that are the same in his save. **Cyberpunk** ("yeah fix
  cyberpunk too"): its leather sofas and office chairs at the leather's own scale (its PLAN.md 6v; seen on the same client).
  Self-test 19:10 to 19:32 in the side copy: PASS but for the build stamp a copy without `.git` lacks (`storey-1229.json`: 280 keys, plan
  hashes, roads, railway, subway and language keys equal to `bridge-roofs-1229.json`, FAILED 0). Jars: `~/.cache/cityworld-cyberpunk/spike/
  cityworld-8.2-dev-round12.jar`, `cyberpunk-rails-l.jar`, put in by `~/.cache/cityworld-work/deploy-1229e.sh` (the `DEPLOYED-` stamps in
  each instance say which are in). Not run: a stamp-78 comparison of this round (`plansFlats` needs `flatWalls`).
  **Round 13, 2026-12-29 evening (uncommitted; his asks of 19:33 and 20:07, word for word in memory
  `cityworld-planned-workplaces-and-name-signs` and `cityworld-client-addon-city-stuff`):** *"put the new signs on sailway stations
  too"*, *"cloths rails ... should be two blocks tall"*. **Railway stations have their names in big letters**
  (`StationDrawing.plan(..., named)`, `Plan.boards`, `nameBoard`, `hungBoard`; lettered by `BuildingSigns.railway`; kinds `railway` and
  `railway_platform`, list `buildingNames.railway` in every language, share `cities.lots.signs.shares.railway`): over the door on a gable
  or a flat front, along a halt's back, and on every platform, on posts at its ends or under its canopy. An unnamed layout is what it
  was, so older worlds and the self-test's numbers do not move. New self-test key `stations.named`. **The kit's clothes rails are two
  halves** (its PLAN.md section 14); `SupportBlocks.setFurniture` joins a piece of several cells, `ShopFloor.shuts` lets a rail stand
  before a window. **Checked:** outside the game (`~/.cache/cityworld-work/tools-stations/try.sh [real|planted]`, seconds; `draw.py`):
  21,504 layouts, 0 new faults, every planted one caught; one station of each of 51 sorts on his 204 seed (`hunt-patch.py` in a side
  copy), all 142 on its lines named, and one name too tall, held to `sizes.tallest` since; 646 rails in his own shop whole and joined
  (`~/.cache/cityworld-citykit/rails_two.py`, `--planted`). **Seen on a client** (Vivo, `~/.cache/cityworld-work/shots-r13/`): a gabled
  front, a hung board from both sides, a viaduct from the street. **Self-test 20:26 to 20:56 in the side copy: PASS but for the build stamp a
  copy without `.git` lacks** (`stations-1229.json`: the 280 keys and the new one, plan hashes, roads, railway, subway and language
  keys equal to `storey-1229.json`, FAILED 0), on the source before the hung boards' last two rules and the height limit; run again on
  the final source it ran out of its half hour with other jobs beside it (no failure logged, no verdict): round 14's run covers it. **In his instances since 20:57:** both hold `~/.cache/cityworld-cyberpunk/spike/
  cityworld-8.2-dev-round13.jar` (stamp `DEPLOYED-8.2-dev-railway-names-...-round13`), `CityWork-ReForged` the kit's
  `~/.cache/cityworld-citykit/jars/kit-1229-round13.jar`. A NEW world is needed. Not shown: a big terminus's platforms have few boards
  (its shed leaves no room: small signs stay); a ruined city's stations; a stamp-78 comparison of this round.
  **Round 14, 2026-12-29 evening (uncommitted; his screenshot of 21:08, "hole in a roof"):** the attic pass of
  `StructureOnGroundProvider` hollowed the taller wing's gable cell just behind the end tile of a lower wing's ridge (`besideRidge`
  keeps it; `slopeRoof` returns `Pitched(gable, ridge)`; stamp 82). `~/.cache/cityworld-work/tools-roofs/ridge_holes.py <world> cx0
  cx1 cz0 cz1 [--planted]`: his cell (73,74,-216) and one more in his save, 0 of 13 pitched roofs in his street regenerated. A roof
  KIT whose slopes are not stair-shaped may have the same gap: not looked at. Self-test 21:35 to 22:18 in the side copy: PASS but
  for the build stamp a copy without `.git` lacks (`holes-1229.json`: 281 keys, plan hashes, roads, railway, subway and language
  keys equal to `stations-1229.json`, FAILED 0; platform names 2,064 to 2,160 are round 13's last two rules).
  **Round 15, 2026-12-29 night (uncommitted; his "yeah go ahead" of about 20:45): Cyberpunk has the City Kit's rooms, offices,
  kerbs, stairs, road signs, ATM, letter boxes and gas pump in its own look.** The table, how it is made and what was checked: its
  PLAN.md 6w. **Here, for it:** a schematic fit-out's `looks` (`SchematicFitOuts`, `Clipboard`; PALETTES.md): the mod's charging
  posts stand at the three gas stations of a Cyberpunk world, and a Modern world with the mod installed has none of its blocks.
  Found by looking at it: **a kerb went round no roundabout** (left out since 6.13 with the centre line, when Macaw's kerb had no
  corners): in an 82 world a kerb with a stair's `shape` does (`RoadLot.kerbTurns`; 12 bends and 7 T-junctions of rings without
  one before, 0 after). `FitKitchen.food` no longer asks a tall fridge's other half for its food (a WARN of the game's for each, 387 in one city).
  **Checked:** the kerb scan (`~/.cache/cityworld-citykit/kerb_scan.py`) on one lowrise city: 24 gaps in a kerb line before, 0 after, no
  lid covered; the City Kit's ring likewise; the same city with the ring's kerbs switched off is else the same. **A world stamped 78
  against released 8.1.0, rounds 12 to 15** (`~/.cache/cityworld-interiors/stamp78/pair.sh`, two runs of each, a downtown and a
  neighbourhood of 121 chunks): 0 cells of the downtown differ for good; in the neighbourhood only window, torch and ore dice, as
  between two runs of 8.1.0. **Self-test 22:20 to 22:51 in the side copy: PASS but for the build stamp a copy without `.git` lacks**
  (`round15-1229.json`: 281 keys, plan hashes, roads, railway, subway and language keys equal to `holes-1229.json`, FAILED 0; the
  jar's classes equal that build's). **In his instances since 22:51:** both hold `~/.cache/cityworld-cyberpunk/spike/
  cityworld-8.2-dev-round15.jar` (stamp `DEPLOYED-8.2-dev-gable-hole-ring-kerbs-...-round15`), `CyberPunk` the mod's
  `cyberpunk-rooms-f.jar` (22:54). A NEW world is needed.
  **Round 16, the night of 2026-12-29 to 30 (uncommitted; his asks of 23:21 to bed time, word for word in memory
  `cityworld-planned-workplaces-and-name-signs` and `cityworld-interiors-planned-layouts`).** All stamp 82 unless said:
  - **An office partition fills its cell at a run's end** (both add-ons: the kit's PLAN.md section 15).
  - **A wall missing beside an office door** (`FloorGrid`): 21 in his street regenerated before, 1 after.
  - **Ruined railways** (`worldgen/RailRuin`: a hash of the place, null unless roads or buildings decay there; `decay.railways`): gaps
    in the track, grown beds, viaduct edges, station roofs and glass, crossings. **A train parked in a ruin stands** (`Railway` writes
    `Automatic: false`, which both add-ons' trains read; `decay.railways.trains`).
  - **Customize, More options: Decay amount** (`CityWorldCustomizeScreen.decayAmount`): None and greyed while nothing decays.
  - **Public buildings are planned** (`Support/CivicPlan` on `FloorGrid`, `WorkFloors.civic`; settings `treasures.interiors.civic`): city
    hall, courthouse, school, library; police and fire stations through `DataBuildingLot.useOf` (a data kind opts out with
    `interior.planned: false`). **Warehouses** (`Support/DepotFitter`; `treasures.interiors.warehouses`): racks, a loading bay, an office.
  - **Large homes** (`Support/GrandPlan`, `FitGrand`; a kind's `cityworld:grand_flats`, `cityworld:lobby`), for Cyberpunk's executive
    apartments; stairs that wind round their well where a flight is not four high (`BuildingLot.windingStairs`, data kinds only).
  - **A landing** (`FlatPlan.landing`): a strip round the stairs too narrow for a home, the building going on beside it, fell back on the
    old grid, whose walls cut two homes in 45 of a Cyberpunk tower off. After: every floor of the 11 chunks of that area's towers is
    reached from the street (`~/.cache/cityworld-work/stair_walk.py <world> --wide <cx> <cz>...`).
  - **Glow lichen without a side** (`SupportBlocks.clinging`; NOT gated, a fault of released 8.1.0, about one a chunk of a city): a
    wall piece from a pool was written with no side to hold on to, which the game draws as a cube in the air. 70 of 1,748 in one
    downtown and 136 of 174 in another before, 0 after, none lost. New self-test key `readback.clinging`.
  - **The self-test reads its core chunks once** (three sweeps asked the server thread for each of seven million blocks: a run with other
    jobs beside it was cut off at its half hour, by a thread dump at work and not stuck).
  The survey of every other style, what was left alone and why: memory `cityworld-planned-workplaces-and-name-signs`.
  **Checked headless:** warehouses, a library, offices, police and fire stations by `scripts/office_shop_map.py` (`--kind depot` for a
  warehouse; `--planted` proves it), faults 0 in whole buildings; a Cyberpunk spire's floors 4 and 10, cut off before, reached now;
  a ruined line the same in two runs (406 of 2,880 track cells bare, 128 in a whole one), nothing growing on its bed with overgrowth
  off; ten parked trains of both add-ons with time running (six in a ruin and four told to stand: 0 blocks; four controls: 65 each);
  **a world stamped 78 against released 8.1.0** (downtown, neighbourhood, warehouses, two runs of each): window, ore and moss dice
  only, and an Apocalypse line stamped 78 is whole. The last was run before the lichen change, which is meant to reach old worlds.
  **Seen on a client** (this machine; pictures `~/.cache/cityworld-work/shots-{civic,dorm2,ends,cyend,decay*}`): a hall's counters, a
  council chamber, a library's desk, police cells, a fire station's dormitory, a warehouse, partition ends in both add-ons' looks, the
  ruined line, the Decay amount row. A Destroyed world's line in generated blocks only
  (843 of 2,880 track cells bare). In a Modern world dealt into standing and ruined zones the same line is
  bare in the three districts its zone map calls ruined (7, 8, 9) and whole in the six others. **Left:** highways between towns
  have no ruined version; an iron cell door upstairs has neither lever nor button.
  **Self-test of the final source, 02:44 to 03:07 in the side copy: PASS but for the build stamp a copy without `.git` lacks**
  (`round16b-1230.json`: the 281 keys and `readback.clinging`, plan hashes, `roads.laid`, stations, railway, subway and language keys
  equal to `round15-1229.json`, FAILED 0). The run before it (02:10) was cut off by the script's half hour: no verdict, and the report
  file then lying in `build/selftest` was round 15's. **In his instances:** `CityWork-ReForged` since 03:07 (stamp `DEPLOYED-8.2-dev-
  civic-warehouses-ruined-rails-...-1230-round16`; jar kept as `~/.cache/cityworld-cyberpunk/spike/cityworld-8.2-dev-round16.jar`, its
  classes equal to the tested build's) with the kit's `kit-1229-round16.jar`; `CyberPunk` since
  10:37 with that jar and `cyberpunk-rooms-h.jar` (`~/.cache/cityworld-work/deploy-1230.sh`). A NEW world is needed for all but the partition models and the lichen.

### The port of 8.2 to the other eleven lines (night of 2026-12-30 to 31)

**His go, 2026-12-31 about 00:03:** "work through the issues from the checklist - not many of them - almost there!! - and i guess start porting it to
all the other verisons and commiting/pushing code up. I can check the last few issues in morning and hopefully close to this big release :)"
And on the checklist at 00:02: "will post #17 tomorrow - #19 - can we add mtr and create railway stuff to 1.20.1 as well ?" The release itself is still his word.

**How.** `port-rail2.py <worktree> --base ~/.cache/cityworld-base-r25/src --src ~/.cache/cityworld-base-r26/src`: **r26 is master's `src` at `e4bac2cc`**.
A further round needs `--base r26` and a new copy as r27; never the same round again on a line that holds it. The tools, each with its use in
its first line: `~/.cache/cityworld-82port/` (`port-all.sh`, `errs.sh`, `commit-line.sh`, `fast-lane.sh`, `vivo-push.sh`, `vivo-lane.sh`, `vsm.py`, `vivo-report.sh`).
`/mnt/d` is slow (copying the resources takes minutes): the lanes test a copy of a line on the Linux disk or on Vivo.
**New in the lines' dialect:** the registry `cityworld:sign_style` and its bind by hand on 1.20.1 and Fabric (`SignStyles`), two constants of
`TextSigns` on 1.20.1 and 1.21.1, `ConfiguredFeature` in `RailRuin.grow` on 26.3; 26.3 has no carver stage, so it lacks the second drawing of a railway
(issue #17) on purpose: there is no Terrarium build for it. On 1.20.1 and 1.21.1 the building sign's item looks like paper (no item model component there).
**A self-test check for the building sign** came with it (`signs.styles`, `signs.recipe`, `signs.words`): the recipe and the sign's own words.

**What was measured.** `scripts/mixin_targets_check.py` BAD 0 on all six Fabric lines; the self-test's report of every line against master's and against
the line's own 8.1.0 report (`vsm.py`): every line passes with 0 failures and no `populateLots FAILED`.

| line | checks recorded | ERROR lines | against its own 8.1.0 report |
|---|---|---|---|
| 1.21.11 (master) | 286 | 0 | |
| 1.21.11 Fabric | 284 | 0 | nothing gone |
| 26.1, 26.1 Fabric | 286, 284 | 0, 0 | nothing gone |
| 26.2, 26.2 Fabric | 308, 284 | 1, 0 | nothing gone |
| 26.3, 26.3 Fabric | 285, 284 | 1, 0 | nothing gone |
| 1.21.1 | 292 | 38, all other mods' own | the same |
| 1.21.1 Fabric | 286 | 36, Yuushya's recipes and Cobblemon's data fixers | the same |
| 1.20.1, 1.20.1 Fabric | 281, 280 | 0, 0 | `countryrail.check` alone: it checks the lines as Create's and Transit Railway's track too now |

The plan hashes are as in 8.1.0 on every line (the 1.21.1 lines' own ones come from Cobblemon being installed: without it they are master's).
**Three faults the lines showed that master could not.** On 1.20.1 and 1.21.1 the game reads a text display's `alignment` without asking whether it is there,
and logged "Display entity: Not a string" at ERROR for every building sign (649 lines in a self-test that passed): `TextSigns` writes it there now. The self-test
read a sign's words by a method's NAME, which a Fabric run of 1.20.1, 1.21.1 and 1.21.11 does not have: by what it returns now, on all twelve. And the settings rows of
Create's and Transit Railway's track (24 texts on 1.21.1) were English in every language since 8.1.0: translated (`~/.cache/cityworld-82port/track-texts/`,
`track_texts.py <worktree>`, then `line_lang.sh <worktree>`, which runs master's `gen_lang.py` on a line).
**A world-making difference that is no fault.** 26.3 hung a fifth more of City Kit's street dressing than 26.2: on 356 chunks with the same buildings it is
1,104 (26.2) against 1,033 (26.3), and the rest stands in 85 chunks where 26.3 plans a dense district.
**Create's and Transit Railway's track on 1.20.1, Forge and Fabric (issue #19; his word: "get it in 1.20.1").** The kits of the 1.21.1 line in that game's form; the
notes with every number: `~/.cache/cityworld-82port/create-1201.md`; tools and runs: `~/.cache/cityworld-1201rail/` (`tools/readback.py <run>` reads a saved world and the mods' own files
without CityWorld's code). Measured on production servers (seed 8675309, Create 6.0.8, Transit Railway 4.0.5), the same on both loaders: a whole railway on vanilla land 1,440 of 1,440
track blocks, 42 curves each an edge of Create's graph, both ends of each track joined; Transit Railway 106 of 106 rails, 160 of 160 platform edges; CityWorld's own land and the
metro whole too; a Create train under way on its timetable. Nobody has seen it on a client. **What differs from 1.21.1:** a world made before 8.2 keeps its rails (`TrackKits.mayLay`: 8.0
and 8.1 laid lines there without a record of what each was begun in); a value a setting cannot take reads as its default, where 1.21.1 refuses the file; Create's hand-over tells
the game's methods by what they take and give, because a shipped 1.20.1 game has other NAMES for them (by name it froze the server for 106 s in one call; a dev run hides that).
**Found on the way, on 1.21.1 too:** a station on CityWorld's own land could lose Transit Railway's platform edges (0 of 60 in one run, 60 of 60 after): its side chunk lays the station's
blocks again after the line's. Fixed on all three lines (`CountryRailDrawing.draw`).
**Issue #17 seen** at the reporter's own place on the ported 1.21.1 line, in a client: Create's track on banks and in cuttings, nothing floating
(`~/.cache/cityworld-82port/clients/terrarium/`). **All six Fabric lines opened in a production client** with City Kit (Vivo; pictures in the folders beside it): worlds made
through Customize, no mixin failure, every version alike.
**A self-test that times out on a busy machine is not a fault yet:** 1.21.1 ran 90 minutes on Vivo beside two game clients without ending, and 27 here; a test whose
log is silent for an hour may also be gone (one was, taken down with its lane): `watch-lane.sh <line>` notices, `dumps.sh <line>` shows where it is.
**Both add-ons in one instance** (four worlds of one seed, 361 chunks each): a Cyberpunk world has none of City Kit's street dressing and as many cables as with
Cyberpunk alone (366 against 363); a Modern one has nothing of Cyberpunk's and the kit's 54,645 blocks are the same, block for block, as with the kit alone.
**A plain vanilla client** (1.21.11, no loader) joined an 8.2 server, saw the names on the buildings, and hung and wrote a sign by hand.
**City Kit:** public repo https://github.com/Sablednah/CityWorld-CityKit, CurseForge project 1921672, page `mc-mods/cityworld-citykit`; eight languages.
Its and Cyberpunk's `.gitignore` had a bare `build/`, which had kept tag folders of that name out of git: fixed in both.
**What stocked shelves cost a client (2026-12-31).** A vanilla shelf draws each thing on it by itself, through walls, to 64 blocks. In one city (seed -3773886231372079409, chunks
within nine of 0,0, no mods) the most stocked shelves within four chunks of one place were 490 in a world made by 8.1.0 and 1,835 (4,102 things) in 8.2 as first ported: 994 of
them in one tower of flats, two thirds of those in the store rooms, whose racks were three shelves high. On an RTX 4060 through WSL (a slow path: read the shares, not the times;
six pairs, the shelves' drawing off and on in turn) they were 28 % of a frame in that tower's corridor, 12 % in a store room, 31 % from the street. A rack is now a box, a shelf,
and here and there a second one: 1,131 shelves and 2,495 things at the same place, nothing `FAILED`. **A shelf left EMPTY there is filled later** with what every container of the
building gets, so a rack leaves it out. Tools: `~/.cache/cityworld-work/shelf_count.py <region dir>`, `~/.cache/cityworld-work/fpsrig/`. Not measured again on a client since.
**26.3 writes a block as `{id, properties}`**, not `{Name, Properties}`, in every saved tag. The desk plates' bodies were written the old way there: forty "Failed to decode value"
lines in the log of a PASSING self-test, and plates with no body until a client showed it. Cured on both 26.3 lines (`DeskPlates`; `StandIns` and `LitematicSchematic` read both
forms there), and `scripts/selftest.sh` fails on such a line on every line since.
**What only a client on each version showed (2026-12-31).** Every headless check had passed. City Kit was opened on all twelve and every block and item looked at on the six
NeoForge/Forge ones: water, ice and glass vanished behind a vehicle's windows on every version (the pass writes depth and the level's own see-through blocks are drawn later: `entityNoOutline`,
on 26.x `bannerPattern`), light dashes between the van's doors, the cash machine's screen left the world bright on 1.20.1, desk plates without bodies on 26.3. The same cures are in Cyberpunk.
On Fabric what fails is what NeoForge changes in the GAME, not in a mod: boosters, plants on a mod's soil, a mod's place of work, a ladder under a trapdoor, each without a word in the log.
**Rigs on Vivo:** `~/dev/CityWorld-82-clients/go-kit.sh` and `cyber/go-cyber.sh` (Fabric), `~/dev/CityWorld-82-nfclients/go.sh` (NeoForge/Forge); camera scripts are made by
`~/.cache/cityworld-82port/clients/shots_cyber.py` and `nf/shots_nf.py`. Three software-drawn clients at once make each take 25 to 45 minutes: run them one after another.
**Finished at 12:24:** Cyberpunk too was opened on all twelve (the five ported NeoForge/Forge ones last, 54 pictures each, no mixin failure), and one game with both add-ons (1.21.1 Fabric).
Two things in those pictures that are no fault: a statue's hologram stays when a script replaces its plinth with `/setblock` (from about 1.21.5 that command skips a block's clean-up, flag 256; read
in 1.21.11's bytecode; breaking the plinth runs it), and the chemicals stand as cubes while the server is behind. "Block-attached entity at invalid position" is the script's own item frames.
**A queue's own check stopped it for an hour:** `go3.sh` refuses while a client of ours runs, the last client took a minute to close, and four runs ended in a second each. Try again, do not skip.
**Mainline railways are on by default from 8.2 (2026-12-31, after the port).** The owner: "can we have mainline railways default to on for 8.2 worlds". `enabled` of `cities.railways` and
`roads.kinds.railways` is an `Optional` now (`Railways.asked`, `CountryRailways.asked`), and `enabled(since82)` answers for a world whose settings say nothing: on where the world is stamped 82, off before.
Not the codec's default and not the presets' files: a world of 8.0 or 8.1 that never opened Customize reads `cityworld:modern` from the jar at every load, and would have grown track at the edge of
what it had explored. Customize writes `true` or `false` outright, so an Off stays off. A set of settings SAVED by 8.1 with railways off left the field out: used for a new world it now reads On.
**Seen in worlds** (seed -3773886231372079409, headless): stamp 82 and nothing set, 122 of 126 stretches built on CityWorld's land, and lines on vanilla land; switched off, none on either; stamp 78 and
nothing set, none on either. Master's self-test PASS, the same 286 keys; car parks, malls and the subway's sample station moved, as ground has gone to the lines.
**What it costs** (CPU seconds of a headless world, spawn and a sweep, each case run twice): on CityWorld's land, 17 by 17 chunks on Vivo, seed -3773886231372079409 on 1741/1842 against off 1577/1536 (+15%),
seed 4219184499881406683 on 1580/1668 against off 1629/1553 (+2%), the spawn's time no different beyond noise. On vanilla land ("Cities apart"), 9 by 9 chunks here, on 1294/1416 against off 1162/1301
(+10%); its first start took 94, 110 and 123 s on against 55, 56 and 66 s off.
**So the start was mended** (the same evening): `Railways` asked which roads are BUILT of every city in sight, and that judges the cells round the partners' partners; `Highways` had asked it only of the
pairs whose box reaches the chunk since 8.0, for this very reason. `linesNear` filters by the raw partner's box first now, and `linksTouching` goes through it. The start: 66 and 86 s, 812/1109 CPU
seconds against 1372/1542/1731. The survey of 15 lines (profiles, stations, crossings, routes passed over) is the same with the planning times masked, on a comparison shown to catch a planted change.
On CityWorld's land the lines' plans are about 4% of the profile (`CountryRail`), and released 8.1.0 gives the same survey times.
**The trap:** the first measure (a busy machine, one sweep) was read as "no longer to create a world", from the CityWorld-land runs only. Time the start of BOTH lands.

**Flats without walls, once more** (owner, 2026-12-31, 19:22, a picture of an open floor at -555 70 -1547: "apartments with no walls still? not sure whats happened in here?"): the block had rolled an ATRIUM.
`OfficeBuildingLot` gave one in five to every office block it did not deal out as flats itself, before it knew that the office mix had rolled flats, and `plansFlats()` answers no to an atrium: such a block kept the old
grid of cells and furniture on every floor, whether an atrium opened in it or not (here none did: the F3 line said Apartments like any other). A block of flats whose floors are planned has none now; the dice is thrown all
the same, so nothing after it moves. Measured on his world's seed and settings, his building with the change and without: without, his floor cell for cell; with, a hall, flats and a front door each on all three
chunks, one walkable whole (530 cells, 0 cut off; before, 63 of 644). Of 180 chunks round it only the building's own planned otherwise (the rest: road blocks of Ultimate Car Mod, which one of the two copies has, and leaves).
**All three changes (railways by default, the faster start, no atrium over flats) went to the eleven lines that evening**, each line's self-test passed on exactly the source that was pushed, plan hashes right, no
`populateLots FAILED`, and against its own earlier 8.2 report each line differs in the same kinds of key (the test world has railways now). `fabric-1.21.1` keeps the 36 error lines it had (Yuushya recipes, word for word).
**Trap:** 1.20.1 Fabric runs its Gradle on JDK 21 (Loom 1.17 refuses 17), though the line's own code is Java 17: `mc1.20.1-fabric:jdk21` in a lane's queue.

## ▶ Resume here (2026-12-26): v8.0.0 is released; a Fabric fix waits for 8.0.1, after one more change

**Next (owner, 2026-12-26, asked whether to release 8.0.1 for the two Fabric lines): "ok we'll do another change
before that".** So no 8.0.1 yet: the change he then named is **language support** (below), it goes in first, and the
Terrarium spawn fix ships with it. Master is ahead of origin, NOT pushed: a few docs commits and the language-support commit (a push of that one
runs CI, and makes the issue form and the guide live).

### The owner's orders of 2026-12-26 (late), in his words: do them in this order

"ok structures works. So this is good to go. so bunch of stuff: can we do pirate, Shakespearian, and lolcat
translations. port it over and lets get it released. then two new jobs: CyberPunk - make it work on latest
cityworld - with roads and railways - and make maglift trains to run in the railways. - a new rail that is just
regular rail with new model/texture to look like maglift track. And maglift trains to run overground and then same
but a monorail track and cyberpunk metro trains for the subway. Then a new add on mod for cityworld. A one stop set
of "stuff" - So cityworld is server only. But this pack will be the client addon. All the stuff thats extra blocks
that needs client side. A lot of this can be stolen from cyberpunk world. so to include to start with:" The list
came in his next message and is kept word for word in memory `cityworld-client-addon-city-stuff`.
1. Pirate (`en_pt`), Shakespearean (`enws`) and LOLCAT (`lol_us`) as languages, both kinds of file.
2. Port language support to the eleven other lines, then RELEASE 8.1.0 (his word: this is the go-ahead to push and
   release; the two Fabric Terrarium spawn fixes ride along; the `#translations` pin goes up with it).
3. Cyberpunk on current CityWorld (roads, railways), maglev track and trains, monorail and metro trains.
4. The new add-on of city blocks, furniture, vehicles and an ATM, **"CityWorld: City Kit"** (his name), then the add-ons' translations (agreed earlier, after the main mod).

**Update 2026-12-27 03:30: PUSHED, waiting on CI before the tag.** Bump commits "Bump to 8.1.0": master ae502077,
1.20.1 8d578e22, 1.20.1-fabric 798b9c0a, 1.21.1 ad6c08c6, 1.21.1-fabric 37d3ccb0, 1.21.11-fabric 39db124d, 26.1
52c3eb63, 26.1-fabric 8115e8a0, 26.2 2b27723a, 26.2-fabric 1bf62390, 26.3 369c92a4, 26.3-fabric 24cc71a7. The
twelve jars built from those commits are in `~/.cache/cityworld-lang/release/jars/` (scan 0/0/0 after a 1/1 positive
on a Java 21 and a Java 25 jar; the 1.20.1 Forge jar is the reobfuscated one). All six Fabric lines seen on a
production client on Vivo in zh_cn (stamp logged, Customize in Chinese, a world created from the screen whose save
holds `language: zh_cn`: level.dat on 1.20.1/1.21.x, `data/minecraft/world_gen_settings.dat` on 26.x). NOT seen on a
client: the NeoForge/Forge lines other than 1.21.11. CI run 52050518477 on ae502077. THEN: `git tag v8.1.0
ae502077`, push the tag, `gh release create` with the twelve jars and `~/.cache/cityworld-lang/release/notes.md`
(that publishes to CurseForge: read each jar's loader line in the workflow log), `scripts/gen-wiki.sh --push`, the
announcer, WEBSITE.md, `deploy-fleet.sh --version 8.1.0`, the `#translations` pin, memory and HISTORY.

**Update 2026-12-27 02:55:** master c4e4a357 (joke languages, `{th}`), self-test PASS, 278 keys. ALL ELEVEN lines
ported, self-tested PASS (each report's `language.*` values equal master's; the keys only master has are the dev
mods' and 1.20.1's missing structures; road counts differ a little on some lines, as a 12-22 report of mc1.21.1
already did) and COMMITTED locally, one commit a line, "Language support, from master 04fc3be4 and c4e4a357".
Nothing pushed. Left before the release: a production Fabric client on Vivo (`~/dev/CityWorld-addons-fabric/go.sh
<line> <shots>`; first line `customize city 2 4 create` makes a world from the screen), then bump, build, scan,
push lines then master, CI, tag, release, wiki, announcer, fleet, the `#translations` pin. The text below is older.

**Update 2026-12-26 23:35:** the three joke languages are written and pass `lang_check.py` (mine); master has
them UNCOMMITTED with a `{th}` place for `format.ordinal` (English ending), compiled, its self-test running.
Snapshot of that is `~/.cache/cityworld-base-r25/src`, carried to the seven ported lines with `port-rail2.py ...
--base r24 --src r25 --ours worktree` (**`--ours worktree`, or an uncommitted round is lost**). Ported, compiled
and checked by me (registry, bind, `checkLanguage`, hook): mc26.1, mc26.2, mc26.3 and their Fabric lines,
mc1.21.11-fabric. **The tool's resolvers for `CityWorldRegistries` and (Fabric) `CityWorldServerEvents` DROP the
new registry and its bind silently: the agents added both by hand; never rerun the tool over those two files.**
The 1.21.1 pair is ported and checked the same way (its 24 Create/MTR Customize texts have no key: English in
every language, a known gap). An agent is still on mc1.20.1 + mc1.20.1-fabric. Self-tests run in two lanes
(`selftest-lane2.sh`, queue `~/.cache/cityworld-roads710/rail-port2/queue.txt`, verdicts
`~/.cache/cityworld-roads710/verdicts-rail2/<line>.txt`): append `<line>:<jdk>` to the queue. Nothing on any line
is committed yet.

**State of those orders (2026-12-26, 23:10), for a session that picks this up:** master's language support is
commit 04fc3be4. Agents are writing `en_pt`, `enws`, `lol_us` (two files each, to
`~/.cache/cityworld-lang/translate-brief.md` + a joke-language note; check each with `lang_check.py <lang>`, then
`gen_lang.py`, `gen_world_lang.py`, a master self-test). The PORT: base `~/.cache/cityworld-base-r23/src` (master
c55d05df, what the lines carry), target `~/.cache/cityworld-base-r24/src` (04fc3be4); agents work to
`~/.cache/cityworld-lang/port-brief.md`, one Minecraft version each (NeoForge line then Fabric), compile only, no
commits. Mine afterwards on every line: read the diff of `WorldTypeLock`, the registry and the self-test; the three
joke languages by a second tool round (base r24, a new snapshot); `selftest-one.sh` three at a time; each report's
KEYS against master's (`vsmaster.py`); `mixin_targets_check.py` BAD 0 on Fabric; a production client on Vivo for one
Fabric line at least. Then the release recipe (memory `cityworld-release-and-curseforge`).

### In hand (2026-12-26): language support for 8.1.0, committed on master (not pushed), not on the other lines

Owner: "someone asked for translations. Apparently CityWorld is big in China. Can we add language support". Then, to
my three questions: **"yes go ahead with all three as recommended"** (a new world takes its maker's game language by
itself; machine translations ship, marked as unread by a speaker; this is **8.1.0**, and the Terrarium spawn fix
below rides with it), **"spanish/french/german ... and brazil - so portugese"** as well as Chinese, and **"a place
to ask people to add and correct translations"**: that is `TRANSLATING.md` (also the wiki page Translating) and the
issue form `.github/ISSUE_TEMPLATE/translation.yml`. **Three kinds of text, each its own way:**
- **The screens and the command replies:** the reader's own game language. `Support/Say.tr("English %s", args)` makes
  the key from the English and sends the English as the fallback, so nothing ever shows a raw key.
  `scripts/gen_lang.py` collects every text into `assets/cityworld/lang/en_us.json`, says what each language lacks,
  and writes the regional copies (`es_mx` from `es_es`, marked `cityworld.copy_of`). **A Customize row's label is
  its identity** (the short list, the style locks): `Say.english(component)` gives the English back.
- **What is written into the world** (signs, street, place, people's, shop, mall, mine and hospital names, the
  landmark announcements, a book): the WORLD's language. One file a language, `data/<ns>/cityworld/language/<lang>.json`
  (datapack registry `cityworld:language`, `worldgen/WorldLanguages`): `words`, `lists`, `also` (the other game
  languages it serves). `Support/WorldText` is what the code asks. **Every sign passes one lookup by its English**
  (`SupportBlocks.setSignText`, and the four railway classes through `WorldText.written()`, a thread-local set where
  their drawing is entered): `"SUBWAY"` is `sign.subway`, a number is `{n}`. So a new fixed sign needs no key in the
  Java, only a line in `scripts/gen_world_lang.py`'s `SIGNS`. `language/en_us.json` is the REFERENCE that script
  writes (every key with its English), never a language. Names that English joins from adjective and noun are whole
  lists in a language (`WorldText.named`, picked by the English name's hash: **no extra draw, so the same seed
  builds the same world in every language**).
- **Which language a world is in:** `naming.language` where set (the Customize row "Signs and names"; `en_us` is
  English on purpose), else the generator's `language` stamp, written by `client/WorldTypeLock.stampLanguage` on the
  Create World screen from the player's game language, else English. A dedicated server has no stamp: its settings.
- Why the world's language and not the reader's: a sign is a string in the save, cut to fit and decayed letter by
  letter, and the API, JourneyMap and the commands hand the same name on.

**Gates for this work:** `scripts/gen_lang.py --check`, `scripts/gen_world_lang.py` (exit 1 on a key the code never
asks for), the self-test's `language.*` keys (a street, place, person, shop and three signs in every language, each
part different from the English; the reference's keys are the ones the code makes), English names unchanged
(`~/.cache/cityworld-lang/Names.java`, 19,476 names, sha256 e6dc725f...), and `scripts/sign_scan.py <region dir>
--latin` on a language world (what is still English in the save).

**Measured 2026-12-26 (master, the working tree):** the self-test PASSES twice running (275 keys: 8.0.0's plus
seven `language.*`; plan hashes and `roads.laid` are 8.0.0's; the dozen values that differ between the two runs,
flowers and frames among them, differ by themselves); English names hash the same; a probed world in each of the
five languages read back from its save has no English fixed word on a sign (117 signs each; the Chinese one has no
Latin letter at all); a real client on Vivo in `zh_cn` logged the stamp on the Create World screen and drew the row
"告示牌与名称: 自动（简体中文）" (picture `~/.cache/cityworld-lang/customize_auto_zh.png`). **Not seen on a client:**
a world CREATED from that screen (the stamp's save and reload is the self-test's `language.stamp`), any language
but Chinese on the screens, the in-world signs of the four new languages. The jar is DEPLOYED to the owner's
`CityWork-ReForged` (his word, 2026-12-26; over 8.0.0, stamp `DEPLOYED-lang-8.1-test-c55d05df-dirty`): his to try.
The four new languages were written by agents to `~/.cache/cityworld-lang/translate-brief.md` and checked with
`lang_check.py <lang>` beside it; `probe-langs.sh` there makes the per-language worlds in the side build.

**At the 8.1.0 release, besides the usual recipe:** post and pin the `#translations` message (its text is approved
and kept word for word in memory `cityworld-language-support`), and tell the owner the CurseForge page has a new
section to paste ("In your language").

**Found by the owner in game (2026-12-26, Chinese):** the Structures screen named vanilla's sets in English (fixed:
the twenty names and the three realms are texts in `gen_lang.py`'s `EXTRA`; another mod's sets keep their id's
name; built and deployed to his instance, not seen on a client by me); the Terrarium add-on's rows are English
because an add-on's rows are its own text (`api.CustomizeRows` takes Components: the add-on must ship its own lang
files, as must Compass, Zoo and Cyberpunk). **He said yes to translating the add-ons, AFTER the main mod is done**
("lets get main done first"); he has more CityWorld changes and another add-on coming first; the world type reads "CityWorld" on purpose (a name).

**Not done:** master is not pushed (his word: "commit it on master", no more); nothing is on the eleven other lines (the port must carry `WorldTypeLock`'s hook
in each Fabric dialect, and the 1.20.1/1.21.1 sign-text formats); the map tooltips (`CityWorldNetwork.describe`,
`CityPlanOverlay.tooltip`) and schematics' own signs stay English; the Discord channel `#translations` exists (the owner made it, 2026-12-26; to read or post
there see memory `sablecraft-discord-bot`, and show him a post's text first); no speaker has read any language. The measured state of this round is in memory
`cityworld-language-support`.

### Not released yet (after 8.0.0): local commits, NOT pushed; they wait for 8.0.1

- **CityWorld, two Fabric lines:** `mc1.21.1-fabric` 2d7f1842 and `mc1.21.11-fabric` 1048bd90 move a new world's spawn
  on Terrarium Expanded's Earth to its own point (the NeoForge lines' server-started fallback; the spike had left it
  out while Terrarium Expanded had no Fabric build). Self-tests PASS, plans unchanged. It ships in 8.0.1
  (see "Resume here"); until then a Fabric Earth world spawns at 0, 0 in the Gulf of Guinea. Only those two lines
  have Terrarium Expanded, so no other line needs it. The
  released 8.0.0 jars of the two lines are kept in `~/.cache/cityworld-released/8.0.0/`.
  Both fixed jars are DEPLOYED to the test instances `1.21.1Fabric` and `1.21.11 fabric` (2026-12-24, over the same
  version, stamps `DEPLOYED-2d7f1842` / `DEPLOYED-1048bd90`): that is all the owner asked for ("deploy the two
  cityworld fixes"). The Terrarium add-on's 1.1.0 changelog tells Fabric players about the spawn at 0, 0.

## ▶ Resume here (2026-12-24): v8.0.0 IS RELEASED (railways, road kinds, highways; twelve jars)

Owner: "ok - all good - lets get this realeased". Tag `v8.0.0` at master `2ec87996`; GitHub release (twelve jars,
latest); CurseForge 10579543–10579557 (run 51610104661); CI 51605775100 green; scan 0/0/0 on all twelve; wiki pushed
(+507); announcer 51610274125; WEBSITE.md noted; fleet `DEPLOYED-v8.0.0` on 19 instances. Every line is committed
and pushed (bump commits in memory `cityworld-release-and-curseforge`). **Found at the gate and fixed in 8.0.0:**
the highways between towns on CityWorld land were never built on ten lines (a port round dropped
`CountryHighways.of` / `dropStarts` from their generator AND the self-test check, so every self-test passed:
memory `port-merges-drop-hunks-silently`); 1.20.1's new block tags were in `tags/block/` (1.20.1 reads
`tags/blocks/`: the viaduct/arch tags and `road/unpaved` had been empty there); a parked Choo Choo train came apart
(spacing 3.35, heading inside `ChooChooEngine`). The long account below is how 8.0 was built; the "uncommitted"
in it describes the day. The port tools (`port-rail2.py`, now mapping 1.20.1's tag folders; `lost-hunks.py`;
`vsmaster.py`) are in `~/.cache/cityworld-roads710/tools/`. Not done: nothing queued; his standing to-dos are under
"Open items carried forward". The owner pasted CURSEFORGE.md into the CurseForge page (2026-12-24): nothing of
8.0.0 is left.

## ▶ Where this is, and what's next (2026-12-12)

**▶ 2026-12-18 night: ROUNDS 3 TO 5 ARE COMMITTED LOCALLY on all twelve lines (owner: "ok all those worked, great!",
"yes commit locally and port the railway"), NOT pushed.** Master `1a9c7890` (+ this file); the lines one commit each:
1.20.1 `4205547a`, 1.20.1-fabric `baf39ca1`, 1.21.1 `172e305b`, fabric-1.21.1 `f9a2d611`, 1.21.11-fabric `e5d78b25`,
26.1 `994c2e6f`, 26.1-fabric `cb4e4158`, 26.2 `cade1d0a`, 26.2-fabric `96ce130e`, 26.3 and 26.3-fabric (see their
`git log -1`). Where the bullets below say "uncommitted" they describe the day it was built. The eleven lines'
self-tests on that state were NOT run (started, then stopped by me to free the worktrees for the rail port).
**His asks that night, for the morning (his words):** "mtr/create rails would be cool - and improved stations (and of
course datapack options for people to configure them) - it'd be good if they did cross over roads/rails so they had
viaducts/level crossings or road bridges sometimes as appropriate. And then finally ... the longer gaps between
cities in regular city world could be joined by highways too - even if they are plotted 2 chunk wide plots - and
if we can also get a railway network in - probably more level crossings there". **Set going overnight, four agents,
each in its own copy, each to hand back `~/.cache/cityworld-overnight/<name>.patch` against the base
`~/.cache/cityworld-base-r5/src` (= master `1a9c7890`), `<name>-docs.md` and `pics/`:** `stations` (station kinds as
datapack files, `~/.cache/cityworld-agent-stations`), `crossings` (rail over/under roads and rails,
`~/.cache/cityworld-agent-cross`), `country` (highways and a rail network on CityWorld's own land,
`~/.cache/cityworld-agent-country`), `port` (the railway onto the eleven lines IN the worktrees, by a re-runnable
`~/.cache/cityworld-roads710/tools/port-rail.py`; verdicts in `~/.cache/cityworld-roads710/verdicts-rail/`). A
fifth for Create and MTR track on 1.21.1 starts when the port reaches that line. The brief every agent read is
`~/.cache/cityworld-overnight/COMMON.md`. **Nothing an agent reports is true until checked** (merge the three master
patches, compile, self-test, read back, then tell him).
**Morning of 2026-12-19:** a usage limit stopped every agent twice in the night (00:05 and 03:20). **THE PORT IS
DONE, UNCOMMITTED, in all eleven worktrees** (15 files each: the five rail classes new, ten hooks; each line's state
also saved as `~/.cache/cityworld-roads710/rail-port/<line>.patch`): all eleven compile and their self-tests PASS
(04:20 to 06:35; I read each report: failures 0, all three plan hashes, `railways.check` "8 lines (8 of two
tracks) ... the same planned twice" as master, no `populateLots FAILED`). A line generated and walked buffer to
buffer (3904 of 3904 cells, line 7) on mc1.21.1, mc1.20.1, mc26.3 and mc1.21.11-fabric by the agent (NOT rechecked
by me). To port master's rail again after it changes: `git checkout -- . && git clean -fdq src` in the worktree,
then `port-rail.py <worktree>`. ⚠ Differences it reported: 26.3 has no carving mask (the path's cave step returns
early) and no `OVERWORLD_CARVER_REPLACEABLES` tag (`pathClears` uses stone, dirt, sand, terracotta tags); 26.3
saves a default-state rail with no properties (`mywalk.py` needs a missing `shape` read as `north_south`); with
Railcraft in `run/mods` the rails are Railcraft's and the walker stops. ⚠ **Seed 8675309 now plans 8 lines and 1 NOT
planned at cells 2** (was 9 and 0 before round 5's highway snapping: every route of (-656,-3328) to (4912,-1200) is
refused at a road bridge at 4041,-1192); the crossings agent's planner brings it back. Agents `stations`,
`crossings`, `create` resumed at 09:12 (progress in `~/.cache/cityworld-overnight/<name>-progress.md`); `mtr` and
`country` are held (cut off within half an hour of starting, little done) until one of those finishes.
**2026-12-19 14:30:** the limit cut the agents off a third time (11:20). **STATIONS: MERGED INTO MASTER'S SOURCE,
uncommitted** (`stations.patch`, clean; registry `cityworld:station`, `worldgen/StationKinds` + `StationDrawing`,
seven built-ins in `data/cityworld/cityworld/station/`, setting `cities.railways.stations` true; docs text waiting in
`~/.cache/cityworld-overnight/stations-docs.md`, NOT yet in CHANGELOG / CURSEFORGE-CONFIGURATION / PALETTES):
master's self-test PASS (plans unchanged, `stations.check` 7 kinds, 112 layouts, none in a train's way; no
`populateLots FAILED`); four stations generated from the merged source and read back by me (kinds' blocks there, no
rail with a block in the three above); **deployed `DEPLOYED-roads710-rail-wip16`** (CityWork-ReForged, 10:46, built
in the side copy). Not on the eleven lines. Limits: every station is a terminus; no Customize row. **CREATE TRACK:
on the mc1.21.1 WORKTREE's source, uncommitted, over the port** (`create.patch` against
`~/.cache/cityworld-base-1211/src`: `integration/TrackKit`, `TrackKits`, `CreateTrackLayout`, `CreateTrack`;
`Railways.Link` gains `Runs`; settings record `Railways(..., String track)` "auto"|"vanilla"|"create"; Customize
row "Railway track"): that line's self-test PASS without Create (f29cd995 / 5be00684 / fa29df71); with Create
6.0.10 I generated line 6 and read it back: 1440 of 1440 planned `create:track`, 4 `create:track_station`, no
vanilla rail, nothing over the track, two graphs in the log (90 and 89 nodes). The agent's own, NOT repeated by me:
a two-carriage train assembled at Westcrest drove to Coalham and back on each track (1067 ticks), restart keeps the
graphs. ⚠ Its traps: Create reads a curve through the REAL level when the curve's first end ticks (bends are radius
23, ramps at most 16 long, or it loads chunks on the server thread: 3 s tick measured); write Create blocks through
the chunk, not the region; `survey:rails:gen` now also writes `rail-track.txt`. Test listener (not in the patch):
`~/.cache/cityworld-overnight/create-work/devtest-kept/`. **Deployed to the owner's `1.21.1` instance as
`DEPLOYED-rail-create-wip1`** (it already has Create 6.0.10). ⚠ My agent copies were made with `rsync --exclude
build`, which dropped `data/cityworld/tags/block/build` (11 tag files): restored in the create, mtr and country
copies; the stations and crossings copies always had it. `crossings`, `mtr` (uses Create's seam;
`mtr-over-create.patch`) and `country` (`worldgen/CountryRail*`, `Plats/RailLot`, setting `roads.kinds.railways`)
resumed at 14:12; their notes are in `<name>-progress.md`.
**2026-12-19 15:00: CROSSINGS MERGED INTO MASTER'S SOURCE over stations, uncommitted** (three-way `git merge-file`
against `~/.cache/cityworld-base-r5/src`; five conflicts, all "keep both": the settings record is now
`Railways(enabled, poweredEvery, levelCrossings, doubleTrack, boolean stations, RailCrossings crossings)` with 4- and
5-argument convenience constructors; ⚠ Create's patch on 1.21.1 adds a `String track` to the same record: a third
merge there). What it is: `Crossings` rewritten (each crossing takes the allowed way that moves the line least:
single road level/over/under, wide road over/under, road bridge under/over, tunnel over, tube clear, railway
over/under), new `worldgen/RailCrossingDrawing` (two-pass columns, piers outside kerbs and in a median, covered way
under a ground road with parapets, level-crossing barriers/signs/stop lines, stand-alone `levelCrossing(...)` never
yet called), planner in `Railways` (`frame`, lines planned in a strict order, `apart` 24, `tooClose`, a crossing
costs `detour` 200 not 1500, a station either side of its highway), settings `cities.railways.crossings`
{roadBridges, overEachOther, clearance 8, apart 24, detour 200, gates}. **Master's self-test on the merged code:
PASS** (14:53; failures 0, plans unchanged, `railways.check` "... crossings {} ...", `stations.check` as before, no
`populateLots FAILED`). **Read back by me from the merged build** (side copy, seed 8675309, 613 chunks, `FAILED` 0):
town station and terminus as before the merge; level crossing at -1670,-967 (38 rails on the road's surface,
barrier walls, lanterns, signs); road over rail at -2739,6487 and 3748,-1288 (35 and 36 rails under a deck); no rail
with a block in the three above anywhere. Rides and the four-seed table (121 -> 125 lines, 6 -> 2 not built, 8 wide
roads crossed) are the agent's, not repeated. ⚠ No two lines cross in any real world (they meet only beside a
shared city's stations, with no room to climb); a shared corridor into a city is NOT built. Docs are in
(CHANGELOG 8.0.0, CURSEFORGE-CONFIGURATION `stations` + `crossings.*`, PALETTES "Station kinds (from 8.0)").
**Deployed `DEPLOYED-roads710-rail-wip17`** (CityWork-ReForged). Not on the eleven lines: re-port with
`port-rail.py` after extending it for the two new classes, the station registry (per-line registry dialect, Fabric
`DynamicRegistries`) and the seven JSON files.
**2026-12-19 15:30: the last two agents handed back.** **MTR: on the mc1.21.1 worktree's source over Create,
uncommitted** (`mtr-over-create.patch`: `integration/mtr/MtrLayout` (pure geometry) + `MtrTrack` (kit `"mtr"`, MTR
4.1.0-beta.2 by reflection: `mtr:rail` nodes, `mtr:platform` edges at generation; the whole line handed to MTR from
`tick()` in batches of 128, once, recorded in `<world>/data/cityworld_tracks.json`), `Railways.settings()`, record
field `Mtr mtr {lineSpeed 120, bendSpeed 80}`, `cities.railways.track` takes `"mtr"`; "auto" = Create first, then
MTR): **that line's self-test PASS with Create + MTR support in and neither installed** (f29cd995 / 5be00684 /
fa29df71, `railways.check` as before, no NoClassDefFoundError); saved as
`~/.cache/cityworld-roads710/rail-port/mc1.21.1-with-create-mtr.patch`; **deployed to his `1.21.1` instance as
`DEPLOYED-rail-create-mtr-wip2`** (the instance has Create, not MTR). Everything with MTR installed is the AGENT'S
(line 6 as 108 MTR rails, 2 stations, 4 platforms, MTR's path finder platform to platform, restart no doubles,
about one skipped tick a line, a train only in MTR's `Simulator` class by a test program): none repeated by me.
MTR has builds for 1.21.1 (4.1.0-beta.2) and 1.20.1 (4.0.5, an older mod layer `org.mtr.mod.*`: not built) only.
Docs text NOT yet in the repo: `~/.cache/cityworld-overnight/create-docs.md`, `mtr-docs.md`.
**COUNTRY (a railway on CityWorld's OWN land): MERGED INTO MASTER'S SOURCE, uncommitted** (`country.patch`, one
"keep both" conflict in the self-test): `worldgen/CountryRail` (planner: west-east lines in platmap chunk row 4,
north-south in column 9, a line in every `every` 3 rows/columns by seed, a station in the most built-up district of
each `stationEvery` 4 platmaps by an ESTIMATE of town-ness from 25 heights, segments up to `longestRun` 24, refused
over open water wider than `longestViaduct` 640 or through a street bridge's ramp; dead level at street level),
`CountryRailDrawing` (overlay at the end of decoration; `drawStation`, `level`, `signals` are the marked places to
swap for `StationDrawing` and `RailCrossingDrawing.levelCrossing`), `CountrySurvey` (`survey:country[:plan|:gen:we|ns:
<line>:<from>:<to>]`), `Plats/RailLot`, `ShapeProvider.populateLots` claims after `validateRoads`; setting
`roads.kinds.railways {enabled false, ...}`, Customize "Railways between towns"; self-test `checkCountryRail`.
**Read back by me from the merged build** (side copy, pack `~/.cache/cityworld-overnight/country-work/countrypack`,
`survey:country:gen:we:-3:-3:2`, `FAILED` 0): both tracks (z -410 and -406, y 65) 896 rails unbroken from x -464 to
431, 49 powered all lit, none with a block in the three above, 96 on a street's surface. The agent's own, not
repeated: 2432 of 2432 on both tracks of the longer run, a cart with a passenger end to end and back (6115 / 6157
ticks), the line-over-line bridge, the step-1 measurements (seed 8675309: 123 towns, gaps median 320 blocks, hills
57% / farm 25% / sea 18%, the grid joins 18 of 86 nearest pairs). **Highways across the gaps: designed, NOT built**
(its report: lay `RoadLot`s through a hill or sea gap on a highway line by a pure judge; a 14-wide dual road fits
one chunk). Docs text NOT yet in the repo: `country-docs.md`. **Deployed `DEPLOYED-roads710-rail-wip18`**
(CityWork-ReForged, 15:14) = master's source with stations + crossings + country. **Master's self-test on it: PASS**
(failures 0, plans unchanged c4b95b7c / 5be00684 / fd6df8c0, `railways.check`, `stations.check`, `countryrail.check`
"22 lines, 110 stations, 103 segments built ... the same planned twice", no `populateLots FAILED`).
**OPEN, in order:** (1) his look at wip18 and at `1.21.1`'s Create track; (2) the docs text for Create, MTR and
country into CHANGELOG / CURSEFORGE-CONFIGURATION / PALETTES; (3) stations + crossings + country onto the eleven
lines (extend `port-rail.py`), then Create + MTR merged with them on 1.21.1 (the `Railways` settings record is
changed by four patches); (4) wire `StationDrawing` and `RailCrossingDrawing.levelCrossing` into the country
railway; (5) highways across the gaps on CityWorld land; (6) a shared corridor for two lines into one city; (7)
commits: NOTHING since `1a9c7890` is committed (he has not said).
**2026-12-19 18:30: COMMITTED LOCALLY on all twelve (owner: "ok loading now - commit away whilst i look"), NOT
pushed.** Master `af338960` (stations + crossings + country + docs), `a8c61a67` (docs for Create, MTR, country);
mc1.21.1 `5af52198` (rail port) + `eab45594` (Create + MTR); the other ten one commit each, the rail port (1.20.1
`09789067`, 1.20.1-fabric `62984a79`, fabric-1.21.1 `74211f02`, 1.21.11-fabric `858473a5`, 26.1 `ddd4fb96`,
26.1-fabric `53441ce4`, 26.2 `08e931a6`, 26.2-fabric `cec438f2`, 26.3 `ad3cb77f`, 26.3-fabric `cb9955ea`). So items
(2) and (7) above are done. **His decisions on the CityWorld-land railway (memory `cityworld-railways-plan`):**
density "sounds alot", he will say after looking (OPEN); a cart rolling through a station is fine; level crossings
every 80 blocks in town are too close: "we'll need over/under. We can put small office/shop plots UNDER them london
arches style" (photo: `~/.cache/cityworld-overnight/ref/london-arches.png`); stations claim lots, and "if they
happen to be near subways they go "grander" and all link up". **Two agents running from 18:20:** the country agent
resumed on that batch (viaduct through built-up districts, units in the arches, stations by kind on claimed lots,
the subway link; copy `~/.cache/cityworld-agent-country` refreshed to `af338960`, base
`~/.cache/cityworld-base-r6/src`, hands back `arches.patch` / `arches-docs.md` / `arches-progress.md`), and a new
port agent (stations + crossings + country onto the eleven lines IN the worktrees, uncommitted, by a re-runnable
`~/.cache/cityworld-roads710/tools/port-rail2.py`; `mc1.21.1` last, merged three-way with Create + MTR; notes
`~/.cache/cityworld-overnight/port2-progress.md`, patches `~/.cache/cityworld-roads710/rail-port2/`). Neither's
report is true until checked.
**2026-12-19 21:00, his look at wip18 (words in memory `cityworld-railways-plan`):** cities-apart stations "10/10";
three tweaks to the CityWorld-land railway (arched tunnels, metal fencing in industrial districts, bridge ramps the
whole chunk long) and "variation in city stations" passed to the arches agent; and ONE BUG, fixed by me on master,
UNCOMMITTED: a gas station's drive joined the side of a street bridge (Rosebrook, chunk 329,217). `RoadLot.takesDrives`
(not a bridge, not a tunnel: `dropKerbs` returns, `ClipboardLot.paveDriveways` skips that side; every world),
`PlatMap.isRoadForADrive` (stamp 78: `placeClipByDriveway` counts only a road that is not `isTunnelOrOverWater`),
and (his follow-up: "if they have no non-bridge roads dont place that building") `placeSpecificClip` /
`placeClipScanning` return false for a build with a driveway that no road suits (stamp 78). Read back on seed
8675309 (side copy, `railpack`, probe 329,217 radius 3, `FAILED` 0): before, 48 asphalt cells through the bridge's
kerb and parapet at z 3485..3487; after, 0, the parapet whole, the station one chunk west on the plain street.
**Master's self-test PASS, plans UNCHANGED** (c4b95b7c / 5be00684 / fd6df8c0, no `populateLots FAILED`). CHANGELOG
8.0.0 "Fixed". **Deployed `DEPLOYED-roads710-rail-wip19`** (CityWork-ReForged). Not on the eleven lines (the next
`port-rail2.py` round carries it: three files outside the rail set, check the script takes them). The port agent
handed back early (all eleven compile, self-tests in two unattended lanes: six PASS by 20:36 by the lane's own
line, verdicts to be read by me with `~/.cache/cityworld-roads710/tools/verdict2.py <line>` only after `lane.log`
says a line ended; both probes NOT run; ⚠ on mc1.21.1 the MTR kit lays its platform blocks only where the old
platform's polished andesite edge stands, so with station kinds on it probably lays none: unchecked).
**2026-12-19 22:00: THE ARCHES BATCH IS MERGED INTO MASTER'S SOURCE, uncommitted** (`arches.patch`, clean `patch -p1`
over r6 + the driveway fix): `worldgen/ArchUnits` (new), `CountryRail` / `CountryRailDrawing` / `CountrySurvey`,
`Plats/RailLot` (the arches are drawn WITH the lot), `StationDrawing` (one change: `plan(..., int below)`, the old
6-argument `plan` = below 0), `Support/ShopFitter` (three methods public, `tills()`), `MaterialTags`, six tags in
`data/cityworld/tags/block/rail/` (`viaduct_brick`, `viaduct_girder`, `arch_footway`, `arch_shutter`,
`industrial_fence`, `industrial_panel`), settings `roads.kinds.railways.{gates, arches {enabled, rise 8, gap 1,
units, shuttered 0.2, lampEvery 2}, panelEvery 6}`. What: a brick viaduct through built-up districts (the agent's
land-only town estimate) with every street under a girder span, a unit in each bay (shop / office / workshop /
lock-up / open), stations by kind on a claimed lot with stairs up, `RailCrossingDrawing.levelCrossing` at ground
crossings, arched bores, iron-bar fence (or parapet) in industrial districts, a line-over-line ramp a block in 3
over the whole chunk. **Read back by me** (side copy, `countrypack`, `survey:country:gen:we:-3:-3:2`, `FAILED` 0):
both tracks 896 of 896 at y 73, powered all lit, none blocked; the bays hold glass fronts, shutters, doors,
lanterns, shelves, barrels. **Master's self-test PASS** (plans unchanged, `countryrail.check` "... bridges over a
line 103 ...", no `populateLots FAILED`). Docs in (CHANGELOG, CURSEFORGE-CONFIGURATION `railways.gates` to
`panelEvery`, PALETTES "The railway viaduct and its arches"). **Deployed `DEPLOYED-roads710-rail-wip20`**. The
agent's own, not repeated: 116 bays / 102 doors none blocked, 12 streets under with headroom, the rides, five
stations walked, 58 stations surveyed (25 terminus, 25 town, 4 halt, 4 desert; 21 platforms only: 15 beside a
roundabout). **His decisions on it (memory):** subway "a mix - sometimes grander building - sometimes - have them
truely join"; industrial arches "machine shops and storage"; viaduct ramps "two chunks". **The agent is resumed on
those three** (copy and base refreshed to `~/.cache/cityworld-base-r7/src` = master's source now; hands back
`arches2.patch`, `arches2-docs.md`). **Port lanes:** ten of eleven self-tests ended PASS by 21:43 (the lane's own
line; reports to be read by me), mc1.20.1-fabric last.
**2026-12-19 22:25: THE SECOND PORT (stations + crossings + country at master `af338960`) IS PROVED ON ALL ELEVEN
LINES, UNCOMMITTED in the worktrees** (22 paths each; `~/.cache/cityworld-roads710/tools/port-rail2.py <worktree>
[--base <old master src> --src <new master src>] [--ours head|worktree]`, a three-way merge of master's delta in the
line's dialect onto the line's committed file; patches `rail-port2/<line>.patch`). **All eleven self-tests PASS, each
report read by me** (`verdict2.py`: failures 0, plans as before, `populateLots FAILED` 0, `railways.check` and
`stations.check` as master's, `countryrail.check` as master's at `af338960` ("bridges over a line 78"; master now
reads 103 with the arches)). `stations.check` reads 89448 blocks, not 89616, on mc1.21.1 and mc26.1: the two lines
with Railcraft in `run/mods` (its buffer stop replaces the iron block). **Generated and walked by me:** mc1.21.1
(Railcraft moved aside and put back), `survey:rails:gen:7`: 1472 of 1472 in the planned order, 70 powered on
redstone, none blocked, an iron block and a sign at each end, a town station at one end (bricks 146, deepslate tile
stairs 136: master's own counts) and a terminus at the other (glass 468), `FAILED` 0; mc1.20.1-fabric,
`survey:country:gen:we:-3:-3:2`: both tracks 896 rails x -464..431, 49 powered all lit, none blocked, `FAILED` 0
(master's own numbers). ⚠ `probe2.sh` defaults to port 25643, which the country agent's copy uses: give a port.
NEXT for the port: one more round for r6 -> master with the arches, the driveway fix (three files outside the rail
set) and `arches2`, with `--ours worktree` ONCE.
**2026-12-19 23:15: `arches2.patch` MERGED INTO MASTER'S SOURCE, uncommitted** (clean `patch -p1` over r7; his three
decisions): `roads.kinds.railways.joinSubway` 0.5 (`Support/Subway.placeStationAt`, `SubwayStationLot` door onto a
`RailLot`; a west-east line's hall beside the square, a north-south line's at the stairs' foot with no station
building), `arches.industrialUnits` {workshop 5, lockup 4, open 1} + tag `rail/arch_machine`, `arches.rampChunks` 2
(8 in 32). Docs in. **Read back by me** (side copy, `FAILED` 0): ramps at x -959..-931 and -797..-769 a block every 4
on both tracks, lit, none blocked; under chunk 15,-27 a subway station now (60 rails, 120 stairs, 6 signs) where
wip20 had 14 rails of tunnel. **Deployed `DEPLOYED-roads710-rail-wip21`**; he is testing it. Master's self-test on
it: background task, verdict in `build/selftest/1.21.11.json` (check it ran after 23:10). **Port round 2 applied to
all eleven worktrees** (`port-rail2.py <wt> --base ~/.cache/cityworld-base-r6/src --src ~/.cache/cityworld-base-r8/src
--ours worktree`, dry run clean; r8 = master's source at 23:10; DO NOT run it again with `--ours worktree`),
compiling by `compile2.sh` (results `rail-port2/compile-<line>.log`); their self-tests NOT yet run on this round
(queue: `rail-port2/queue.txt` + `selftest-lane2.sh <port> <lane>`). The owner's allowance was at 9% at 23:15,
renewing 00:10: no agents until then. UNCOMMITTED: master (driveway fix, arches, arches2, docs), eleven worktrees
(port rounds 1 and 2).
**2026-12-20 01:45: `arches3.patch` MERGED INTO MASTER'S SOURCE, uncommitted** (clean `patch -p1` over r8; his look at
wip21, words in memory `cityworld-railways-plan`): `railways.every` 3 -> 4; `arches.share` 0.5 (`CountryRail.lifted`:
one roll per town, the densest likelier raised; the rest on the ground with level crossings); `oneBuilding` 0.5 (of
the joined stations: the subway hall in the station kind's materials, wall to wall, a 3-wide doorway); whole brick at
the arch shoulders; an open workshop has no door; canopy posts on both rows (`StationDrawing`, so "Cities apart"
stations too); trees cut back over the whole strip (`trim`). Docs in. **Read back by me** (side copy, `FAILED` 0 in
five runs): ground town we -7 chunks 31..37,-66 both tracks 112 of 112 at y 65, lit, none blocked, 13 to 14 rails on
a street's concrete; doorway at 559,66..68,-1061..-1059 open with the hall's stairs (128) and 64 subway rails
beside; on the wip21 layout (pack `country-work/countrypack-e3s1`) the agent's `archcheck.py <region> -416 64 -464
431`: holes 520 -> 0, door beside an open front 16 -> 0, 74 bays; Deervale's canopy 96 slabs, 0 with no post within
4, posts on both rows of both platforms; growth over the strip with open air beneath (we -3 platmaps -7..-5) 76 ->
0. **Deployed `DEPLOYED-roads710-rail-wip22`** (01:41). Master's self-test on it: background, verdict in
`build/selftest/1.21.11.json` (must be later than 01:45; the agent's own run read `countryrail.check` "18 lines, 85
stations, 81 segments built ... bridges over a line 84", `stations.check` 90680 blocks). r9 = master's source now
(`~/.cache/cityworld-base-r9/src`). **Port round 2's self-tests** (lanes, `rail-port2/lane.log`): PASS by the
lane's own line on mc1.21.1, mc26.3, mc1.20.1, mc1.21.11-fabric, mc26.1, mc26.2, mc26.1-fabric, mc26.2-fabric so far;
verdicts to be read by `verdict2.py`. **Port round 3 (r8 -> r9) NOT yet applied**: after the lanes end,
`port-rail2.py <wt> --base ~/.cache/cityworld-base-r8/src --src ~/.cache/cityworld-base-r9/src --ours worktree`.
**02:40: master's self-test on wip22 PASS** (02:09; failures 0, plans unchanged, `countryrail.check` "18 lines, 85
stations, 81 segments built ... bridges over a line 84", `stations.check` 90680 blocks, `populateLots FAILED` 0).
**Port round 2: all eleven self-tests PASS, read by me** (`verdict2.py`; failures 0, plans as before). **Port round 3
(r8 -> r9) APPLIED to all eleven worktrees and all compile** (a third 26.x rule in `port-rail2.py`: a `ChunkPos`
local named `centre`); their self-tests queued in the two lanes at 02:40 (`rail-port2/lane.log`; round 2's log is
`lane-round2.log`, round 2's patches `<line>-round2.patch`; run `save-patch2.sh <line>` after they pass).
**05:15: PORT ROUND 3: ALL ELEVEN SELF-TESTS PASS, each verdict read by me** (failures 0, plans as before,
`populateLots FAILED` 0, `railways.check` and `countryrail.check` master's word for word on all eleven,
`stations.check` master's on nine and its Railcraft number on mc1.21.1 and mc26.1). So every line carries master's
source as deployed in wip22; patches saved `rail-port2/<line>.patch`. Nothing generated on a ported line this round.
OPEN: his look at wip22 (a NEW world) and his four rulings (level crossings 31 -> 97 in ground towns, canopy posts
on "Cities apart" stations too, the parked car on a crossing, an iron door nobody can open on shut units); commits
(NOTHING since `308c7184` on master or `eab45594` / the ports on the lines; he has not said).
**2026-12-20 16:15, his look at wip22: "all the above looks ok. found a few quirks but mostly there - need to check
create and mtr"** (so the four rulings stand as built) and three quirks, fixed by me on master, UNCOMMITTED:
`CountryRailDrawing.unhang` (a giant mushroom's cap with no stem goes as a leaf does; ⚠ a red cap's skirt touches the
rest only at a corner, so caps are followed through 26 neighbours and only a stem holds one: the first try stripped
48 cap blocks off whole mushrooms), `Mall.onCityGround` (never a chunk `countryRail.pieceOn` answers for: where the
ground is not flat the line leaves the lot wild and a car park took it), `RoadLot.plantBoulevard` (none in a chunk a
line crosses). Read back before/after at his spots (side copy, `FAILED` 0; seed 8675309 probe 1,-66: caps with no
stem 9 -> 0, 216 left all with a stem; seed 4952276913314907633 probe -17,-16: row -16 Parking -> Nature, both
tracks 112 rails; probe 289,36: cherry leaves in the crossing chunk 78 -> 0). **Master's self-test PASS** (15:52,
plans unchanged). **Deployed `DEPLOYED-roads710-rail-wip23`.** r10 = master's source now. **Port round 4 (r9 -> r10)
applied to all eleven, all compile.**
**CREATE AND MTR WITH STATION KINDS, mc1.21.1 ONLY, fixed by me in that worktree** (`RailwayDrawing`: the kits'
`draw` AFTER `StationDrawing.draw`, and the kits' `sweep` once more after `StationDrawing.sweep`; `MtrTrack.wanted`:
a platform edge goes into any whole block that is not gravel, not only polished andesite). Before (round 3 code, line
7, Create 6.0.10): 1440 of 1440 track, graphs whole, but 4 of 4 `create:track_station` AIR. After: 4 of 4 with entity
and name, track as before; MTR 4.1.0-beta.2: 160 of 160 `mtr:platform` as planned (was 0), 110 nodes, 108 rails given
to MTR, `FAILED` 0. Recipe: Railcraft to `run/mods-held`, the mod's jar from
`~/.cache/cityworld-overnight/mtr-work/jars/` into `run/mods`, `probe2.sh mc1.21.1 jdk21 $T/railpack
"-Dcityworld.probe=survey:rails:gen:7 -Dcityworld.probe.cells=2" <out> 25645`, then
`create-work/tools/trackcheck.py` / `mtr-work/tools/mtrcheck.py <out>/region <out>/rail-track.txt <master>/scripts`.
⚠ These two edits are the LINE'S OWN (master has no kits): `port-rail2.py` merges onto the worktree's file, so a
later round keeps them only with `--ours worktree` or once committed. **Deployed to his `1.21.1` instance as
`DEPLOYED-rail-create-mtr-wip3`** (16:09; Create there, no MTR). Self-tests of round 4 on all eleven queued 16:12
(`rail-port2/lane.log`; round 3's is `lane-round3.log`). Not done: a train on Create track through a station kind;
MTR's own path finder on this build.
**18:52: PORT ROUND 4: ALL ELEVEN SELF-TESTS PASS, each verdict read by me** (failures 0, plans as before,
`populateLots FAILED` 0, `railways.check` and `countryrail.check` master's word for word on all eleven,
`stations.check` master's on nine, the Railcraft number on mc1.21.1 and mc26.1; mc1.21.1 with the kit-order fix in).
Every line = master's source as in wip23; patches `rail-port2/<line>.patch` saved. OPEN: his look at Create on
`1.21.1`; commits (NOTHING since `308c7184` / the first ports; he has not said).
**2026-12-21 morning: COMMITTED LOCALLY on all twelve (owner: "commmit, and carry on"), NOT pushed.** Master
`6c148988` (everything since `308c7184`) + `525cb64a` (CLAUDE.md); lines one commit each: 1.20.1 `30e033dd`,
1.20.1-fabric `3cdad0cf`, 1.21.1 `ae8bc372` (with kits2), fabric-1.21.1 `cb119a2d`, 1.21.11-fabric `6badc0ee`, 26.1
`3248b602`, 26.1-fabric `525c700e`, 26.2 `a314f477`, 26.2-fabric `fba4ebd7`, 26.3 `cefad173`, 26.3-fabric `fe177955`.
**Deployed `DEPLOYED-rail-create-mtr-wip6`** to `1.21.1` (Build-Commit `ae8bc372`, clean). Where the bullets below say
"uncommitted" they describe the night it was built. The next `port-rail2.py` round's base is
`~/.cache/cityworld-base-r13/src` (= master `6c148988`).
**The sofa-join lift fix is proved** (mc1.21.1, Another Furniture 4.0.3, his seed, `hispack`, probe -47,-45 r4): a
probe's chunks away from spawn never tick, so every sofa there stays `single` (701 of 701, a false alarm: my CityWorld-
land "control" at 0,0 joined because the spawn area ticks); instead the saved chunks' pending `PostProcessing` lists
were read: 540 of 540 sofas with a like neighbour marked on their own cell, 0 at the cell `lift` (3) under it. ⚠ To
see a join happen, the probe must be at spawn, or read the `PostProcessing` list.
**2026-12-20 23:50 to 12-21 01:00 (his look at wip23/wip3 on `1.21.1`; then "work through those fixes. and then port
the create/mtr stuff to cityworld land cities too ... im off to bed - so press on - be mindful of limits"), ALL
UNCOMMITTED:** (1) **No railway in his Cities-apart world:** he had turned on Roads' "Railways between towns", not
Land's "Railways": the two rows are now ONE switch (`CityWorldCustomizeScreen.setRailways`). (2) **Bare square grass
blocks by rivers** were RUSTIC ("natural bank") `ShorelineLot`s levelled flat: `isBuiltLot` false for them in stamp-78
worlds (shaped as open ground, vanilla surface), `ShorelineLot.drawJetty` at decoration; `bankToRivers` banks water
columns below the city as land; built lots get a QUAY edge at low drops (`cities.riverQuays` 2; `wallRiverside(...,
quay, wall, underBridge)`, also from open/ring chunks). Measured, his seed 6207342099373706095, pack
`~/.cache/cityworld-roads710/tools/hispack`, `tools/fb6/edges.py`: built/bare/water faces 564 -> 35, flat open
blocks 0; on mc1.21.1 too. Deployed `DEPLOYED-roads710-rail-wip24` (CityWork-ReForged) and
`DEPLOYED-rail-create-mtr-wip4` (`1.21.1`, 00:00). **Master's self-test on r11 (= wip24): PASS** (00:32, failures 0,
plans fd6df8c0 / 5be00684, `populateLots FAILED` 0). Port round 5 (r10 -> r11) applied to all eleven, all compile
(`rail-port2/compile-round5.txt`); their self-tests NOT run. r11 = `~/.cache/cityworld-base-r11/src`.
(3) **"Tried to access a block entity before it was created", 3,301 lines in his log:** every one Decocraft or
Cluttered furniture in Cities-apart cities. `compat/Block` and `SupportBlocks.dropPlaceholderBlockEntity` removed the
placeholder at the DRAWN position straight on the chunk, which the lifting `ShiftedRegion` does not lift: the wrong
cell's went. Fixed (`Block.inChunk`); side copy + Decocraft, his seed, probe -47,-45 r3: 8165 warnings -> 0, "Tried
to load" 4951 -> 0, `FAILED` 0. **His ask "check for any other lift issues":** audited every direct chunk call and
every position-taking read; three more fixed: `ShiftedRegion.getNoiseBiome` (vanilla's biome manager reads the
chunk's biomes through `getNoiseBiome`, NOT `getUncachedNoiseBiome`: every biome a lifted city read was `shift`
under it), `SupportBlocks.joinWhenFinished` (post-processing mark one cell low), `RealBlocks.coldEnoughToSnow`
(height). Already right: RoadKit, Wraps, Vehicles, Railway carts, Spawns, PoleSigns (given lifted coords), ContainerLoot.
(4) **"crossings that clash"** (his 00.06.23/48/57 at -1602,-968 and -1415,-924): two highways into Frostmoor from
the west, (-4624,-3392) and (-3200,-448), ran to two gates: side by side at different heights, then one across the
other at grade through the median. **`cities.highways.merge` (true; `Highways.cuts/meets/cutOf/reaches`):** a city's
roads taken widest first then shortest; a road that comes within `MERGE_ROOM` 24 of a road taken before it turns in
(a cubic) and ends square at its kerb at that road's height (`Link.joinA/joinB`, `Link.gate(end)` keeps the old
gate for the railway's stations; `nearest` cuts a joined end square; `halfAt` does not narrow it; no gate street
for it, `exitsAt`/`exitRoadAt` skip it; no signs at that end). Survey on his seed: CROSSING 1 -> 0, `JOINS
(-3200,-448)->(-768,-720) end 1 at -1604 -975 y68 BRIDGE`. Self-test `checkHighwayJunctionEnd`. His 00.07.14 (rail
bridge under the road bridge at -1314,-809) is the crossing table's `UNDER ROAD_BRIDGE at (-1321,-824) bed 65 deck
73`, not luck. ⚠ A junction onto a TUNNEL stretch is not prevented (rare; unseen).
**01:56: master's self-test on r13 PASS** (failures 0, plans c4b95b7c / fd6df8c0 / 5be00684, `highways.junction` 0
wrong, `populateLots FAILED` 0; its first run on r12 FAILED that new check and found two real faults: `halfAt` overflowed
for a road joined at both ends, and a joined end was not cut square: the next segment took the column; fixed).
Junction generated and rendered (side copy, `railpack`, probe -101,-61): the road out of its tube climbs 62 -> 68 to
the motorway's kerb at its height, the motorway's railing open only there, `FAILED` 0. Rail survey with the merge on
his seed: 11 lines, the same 2 not planned, 0 breaks, 0 too close. **Deployed `DEPLOYED-roads710-rail-wip26`**
(CityWork-ReForged). **Port rounds 6 (r11 -> r12, a resolver `snow_lift` for 1.20.1/1.21.1's one-argument snow test)
and 7 (r12 -> r13) applied to all eleven, all compile; their self-tests in the lanes from 01:21**
(`rail-port2/lane.log`; the round-6 lanes were stopped by me for round 7, `lane-round6-stopped.log`). r13 =
`~/.cache/cityworld-base-r13/src` = master's source now.
(5) **Agent `kits2` (opus) started 00:20** in `~/.cache/cityworld-agent-kits` (a copy of the mc1.21.1 worktree, base
`~/.cache/cityworld-base-kits/src`, port 25650): Create/MTR track on the CityWorld-land railway, and his "excess
gravels" beside Create track on a climbing bend (-566,76,-416). Hands back `~/.cache/cityworld-overnight/kits2.patch`,
`kits2-progress.md`, `kits2-docs.md`. Nothing it reports is true until checked.
(6) **`kits2` HANDED BACK 02:30; MERGED INTO THE mc1.21.1 WORKTREE over rounds 6/7** (clean `patch -p1` of
`kits2.patch` with offsets; the worktree's src before it saved as `rail-port2/mc1.21.1-src-before-kits2.tgz`;
compiles). What: Create/MTR track on the CityWorld-land railway (`worldgen/CountryTrack`, `integration/StraightTrack`;
same setting `cities.railways.track`; Customize "Railway track" no longer greyed on CityWorld land; keys
`country:<we|ns>:<line>:<platmap>:<track>` in `data/cityworld_tracks.json`), and the gravel beside Create track on a
climbing bend (`CreateTrackLayout.BED_REACH` 2, `DEEP` give-way). **Checked by me on the worktree's own build**
(Create 6.0.10, Railcraft and Slash Rails moved aside and put back): country line `survey:country:gen:we:-16:-9:5`,
seed 8675309, `countrypack`: 4398 of 4398 planned `create:track` stand, 0 blocks in the three over, 0 vanilla rail or
redstone on the line's cells, 10 of 10 `create:track_station` with entity and name, the survey's two graphs of 372
nodes, `FAILED` 0. His line 7 (`survey:rails:gen:7 -Dcityworld.probe.at=-566,-416 -Dcityworld.probe.cells=2`, his
seed, `railpack`): 2956 of 2956 track, 0 over, 4 of 4 stations named (Frostmoor, Springbrook); the agent's
`excess.py` (copy that skips `crossing` lines: scratchpad `excess2.py`) on its "before" world and on mine: his spot
bed blocks more than half a block over the track 16 -> 2, over at all 63 -> 30; whole line 162 -> 58, 1526 -> 765.
MTR 4.1.0-beta.2 on the same country line, my run: 186 of 186 nodes `mtr:rail`, 180 of 180 platform edges
`mtr:platform`, 72 of 72 slabs, 0 over a node, 0 vanilla rail, every track "given to Minecraft Transit Railway",
`FAILED` 0. NOT checked by me: MTR's path finder and the restart (the agent's), a train on either kit.
Docs in (CHANGELOG 8.0.0 after the MTR bullets, CURSEFORGE-CONFIGURATION `track` and `railways.enabled` rows).
**04:30: PORT ROUNDS 6+7: ALL ELEVEN SELF-TESTS PASS, each verdict read by me** (failures 0, plans as before,
`populateLots FAILED` 0, `highways.junction` 0 wrong, `railways.check` master's on all; `stations.check` the Railcraft
number on mc1.21.1 and mc26.1), and mc1.21.1 AGAIN with kits2 in: PASS (`countryrail.check` adds "as a train mod's
tracks 151 (302 station stops), sound"). Patches saved (`rail-port2/<line>.patch`). **Deployed
`DEPLOYED-rail-create-mtr-wip5`** to his `1.21.1` instance (04:31). ⚠ kits2 lives ONLY in the mc1.21.1 worktree
(master has no kits): a later `port-rail2.py` round must keep it (`--ours worktree`, or commit first).
The car on a level crossing (his 23.11.37) is `RoadLot.parkStreetVehicle`, left alone on his word. ⚠ An existing
world takes the new defaults in new chunks: lines move; he needs a new world to judge.

**2026-12-21 midday, UNCOMMITTED on master (lines not ported):** (1) **Customize short view** (owner: "yes build it
that way"): opens on 23 rows under World / Cities / Land / Transport / Feel (`SHORT` in the screen; every row is still
made, `addRow` keeps the short ones by label, `layOutShort`), "More options..." / "Fewer options" reopen the screen
(`showAll`, static: kept until the game closes); rows **Mainline railways** (both lands' switch; Off / Vanilla track,
plus Automatic and each installed track mod once `trackMods()` names some: none on master) and **Metro** (was
Subways; style lock key "Metro" in `CityWorldSettings.styleLocks`). Seen on Vivo in both views (it found Mainline
railways greyed on CityWorld land: it had been among the vanilla-only `cityDials`). (2) **Highways between towns on
CityWorld land** (agent `gaps`, `~/.cache/cityworld-overnight/gaps.patch`, applied `-p5` over master; the screen's
row by hand; master src before it: `~/.cache/cityworld-roads710/master-src-before-gaps.tgz`): `worldgen/CountryHighways`
(pure judge, `lay` from `populateLots`, `dropStarts`), `GapSurvey` (`survey:gaps[:plan|:gen:<we|ns>:<line>:<a>:<b>]`),
tunnel junctions drawn as chambers, setting `roads.kinds.highways {enabled true, mainRoads, longestGap 1280,
longestBridge 640, townReach 3, giveWay false}`, row "Highways between towns" (More options). Read back by me (side
copy, seed 8675309 now there, pack `gaps-work/gapspack`, `FAILED` 0): sea gap we -12 -31..-26: deck 14 wide, fences
both sides, ramps 65 -> 69, asphalt at 64 both ends (deck is the street bridge's birch slabs); hill gap we -2 1..4:
roadway open 6 high (5 over pavements) x 144..271, 0 open to sky. **Master's self-test PASS** (13:09; plans unchanged,
`countryhighways.check` "12 lines, 38 gaps, 34 built ... the same judged twice", `populateLots FAILED` 0). Docs in.
Deployed `DEPLOYED-roads710-rail-wip28`. ⚠ The plan hashes plan without road kinds: they cannot see this feature.
(3) **Metro in a track mod's track, mc1.21.1 WORKTREE ONLY, uncommitted** (agent `metro`,
`~/.cache/cityworld-overnight/metro.patch` applied `-p1` clean over `ae8bc372`): `subways.track` (auto = MTR, Create,
vanilla; chosen once a network, key `metro` in `data/cityworld_tracks.json`; stamp 78 overworld only),
`integration/MetroLine|MetroKit|MetroKits|MetroSurvey` (`survey:metro[:cx:cz:r][:gen:n]`, writes `metro-*.txt`),
kit worlds' subway without pillars/batteries/rods/stops; the line's screen has "Mainline railways" + "Metro" with the
installed kits (NOT master's short view). Read back by me (worktree, empty pack, `survey:metro:gen:19`, Railcraft and
Slash Rails moved aside and back, `FAILED` 0): Create 360 of 360 track, 0 in the 3 above, no vanilla rail at subway
depth (the 431 rails in those chunks are the MINES at y 23..-41), graphs 56 nodes each; MTR 22 of 22 nodes, 192 of 192
`mtr:platform`, 0 above, given to MTR. **Line self-test PASS** (15:59; plans f29cd995 / 5be00684 / fa29df71,
`subway.metro` "384 lines (25 loops) ... sound"). Deployed `DEPLOYED-rail-create-mtr-wip7` to `1.21.1`. Agent's own,
not repeated: a Create train between two halls (305 / 301 ticks), MTR's Simulator running 1995 tube stock. ⚠ Tube cars
(20 long) cut the corners of the radius 9 / 6 bends, and a 41-long train overhangs a 30-long platform: a geometry
change, not made. Docs in master's CHANGELOG / CURSEFORGE-CONFIGURATION.
(4) **Port round 8 (r13 -> r14 = master's source with the short screen and the highways) on all eleven, uncommitted**:
`port-rail2.py <wt> --base ~/.cache/cityworld-base-r13/src --src ~/.cache/cityworld-base-r14/src --keep
client/CityWorldCustomizeScreen.java` (mc1.21.1 `--ours worktree`, its metro kept), then
`~/.cache/cityworld-roads710/tools/screen8.py <wt>` (the screen in each line's dialect: rawRow/rawHeader on the
1.20.1/1.21.1 lines, the 1.20.1 footer placed by hand, `gui.setScreen` on 26.2+, mc1.21.1's own track rows kept); a
dialect rule for `GapSurvey` on the old lines (`registryOrThrow`). All compile; **all eleven self-tests PASS, each read by
me** (19:47; plans as before, `countryhighways.check` master's word for word [⚠ UNTRUE, found 2026-12-24: ten lines had neither the check nor the feature's hook], mc1.21.1 `subway.metro` 387 lines: the
highways change its plan). Patches `rail-port2/<line>.patch`. Deployed `DEPLOYED-rail-create-mtr-wip8` to `1.21.1`. The
lines' short view NOT seen in a client. Next round's base: r14.
**2026-12-21 night (his look at wip8 on `1.21.1`), UNCOMMITTED, master + all eleven (port round 9, r14 -> r15 =
`~/.cache/cityworld-base-r15/src`):** (1) **undersea tube roofed in patches** (his 21.38 shots, New World (37), Springbrook
790,553 / 821,585): a tube column chose arch or open cut by its OWN column's water, so a slanting shore roofed half the
road and a tide pool under a beach deck left glass strips over the open road. Stamp 78: `Highways.Link.roofed()` (a
new last component; planned in the ramp loop: `ys < surface - 1`), the drawing reads it by sample
(`round(along / STEP)`); old worlds the column test. Reproduced from his `level.dat` in the side copy
(`scratchpad/probe-his.sh`, a probe-pack.sh that copies `HIS_LEVEL` into `run/world`): glass strips gone, roof starts
square across. (2) **tree remnants** (his 20.56..21.33 shots, New World (36), Create line at Pinemoor):
`RailwayDrawing.cutOff` (trunk up to 32 more, box kept) + `CountryRailDrawing.unhang(level, centre, box...)` (the
Frame one now a wrapper; `grows` package-visible), and a tree AT the bed's level is cut (a kit's AIR ballast left a
hole a spruce grew in). Measured with `scratchpad/remnants.py`: master's vanilla track (his seed, chunks 61..69,-24..-16)
floating trunk blocks 7 -> 0, unheld leaves 6 -> 0; mc1.21.1 + Create from his level.dat against his save: stumps 2 ->
0, floating 10 -> 0, unheld 3 -> 0. mc1.21.1's `RailwayDrawing` conflict (its kit `keeper`) resolved by hand (kept both).
**Master's self-test PASS** (23:42, plans unchanged, `populateLots FAILED` 0). All eleven compile; their self-tests in ONE
lane from 23:44 (`rail-port2/lane.log`; round 8's is `lane-round8.log`). CHANGELOG 8.0.0 Fixed has both.
**His subway ride (Create train) and MTR try, same night:** "the yellow line blocks are in the train ... the track area
needs to be 1 block wider each side ... and rework the curves" -> agent `metro2` (opus, copy
`~/.cache/cityworld-agent-metro`, base `~/.cache/cityworld-base-metro2/src`, ports 25652/25653; progress
`~/.cache/cityworld-overnight/metro2-progress.md`, hands back `metro2.patch`); "can we add trains in the subway and
mainline to match the track type ... give me mtr and create trains i can drive in the morning" -> agent `trains`
(opus, copy `~/.cache/cityworld-agent-trains`, base `~/.cache/cityworld-base-trains/src` = the 1.21.1 worktree WITH
round 9, ports 25654/25655; `trains-progress.md`, `trains.patch`). Two agents at once on his word ("work overnight";
his 7-day allowance on track at 75%). Neither's report is true until checked.
**01:40: `metro2` HANDED BACK, MERGED INTO THE mc1.21.1 WORKTREE** (over round 9; clean `patch -p1`; src before it
`rail-port2/mc1.21.1-src-before-metro2.tgz`; compiles). Kit worlds only: tracks at 5 and 10 across (were 6/9), yellow edges
3/12, platforms 3 wide, tunnel 8 wide, rods in the crown; S bends of two 45-degree arcs, setting `subways.bendRadius` 32
(12..40, stepping down 2; 67 of 387 self-test lines keep the old in-chunk jog: too little room); stairs in flights of 6,
spiral interchange stairs. **Read back by me** (worktree, Create 6.0.10, `survey:metro:gen:10`, `FAILED` 0): 420 of 420
`create:track` on the plan's cells; my own check of a 3-wide train's cells (track +-1 across, rail level to +3) on all
394 straight cells: 0 blocked; the same check on the OLD layout's world (`scratchpad/metro-create19`): 198 blocked, 190
yellow concrete (so it fires); the agent's `metro2-work/envcheck.py` (curves too): 9650 cells 0 blocked, curves laid at
radius 29.6 / 35.4. Docs in master's CHANGELOG / CURSEFORGE-CONFIGURATION (`bendRadius`). Not checked: an MTR train on it,
a Create train through a radius 12..14 curve, a client; terminus platforms still 30 long for a 41-long two-car train.
Its self-test is first in the lane again.
**04:50: `trains` HANDED BACK, MERGED INTO THE mc1.21.1 WORKTREE over metro2** (`patch -p1`, offsets only; src before it
`rail-port2/mc1.21.1-src-before-trains.tgz`; compiles). Settings `cities.railways.trains {service both|timetable|drive|none,
siding 40}`, `mtr {cars, trainsPerHour 8, driveSpeed 120, takeOver 10}`, `create {carriages 2, dwell 20}`; the `Railways`
record is 10 fields (8-argument constructor kept). `integration/mtr/MtrTrains` (siding on the line's own track past a
platform, depot, a route each way, one train), `integration/CreateTrains` (carriages stood on the platform once the station's
chunk is loaded, put together by Create's own `StationBlockEntity.assemble`, controls each end facing in, seat = to drive,
lit blaze burner = conductor of a timetable train), `TrackKits.trainsLeft` (an unbuilt Create train asked for again at
start-up); on CityWorld land only a run's first segment gets Create trains; subway lines none. **Checked by me on the merged
worktree, seed 8675309, line 6, the agent's test watchers through `trains-work/build.gradle.with-test-hook` for those runs
only (build.gradle and run/mods put back, checked):** MTR 4.1.0-beta.2: "2 sidings, 2 depots, 4 routes", both depots
SUCCESSFUL, MTR's saved data 2 stations / 4 platforms / 198 rails, all four platform-to-platform paths FOUND (1876 blocks),
siding nodes at -712/-708,99,1768 and 1808 with nothing over; restarted with the watcher: the timetable train ran Westcrest
North <-> The Flats South round after round for 9000 ticks; the driver's train sat in its siding until a test driver held
power at t 1200, stopped at The Flats platform 1, full power to Westcrest platform 1 (stopped by t 2700), let go at t 2600
it ran back into its siding by itself (t 4700). Create 6.0.10 (fresh world, one session): both trains built ("to drive, at
its platform", "on a timetable"), 2 carriages, two-ended; the timetable train round trips by itself, never derailed; the
driver's train sent by Create's navigation at t 4363 reached Westcrest Station by t 6000 (1856 blocks). NOT checked: a real
player driving either (no client), CityWorld-land trains (the agent's kc5: 6 trains 0 derailed), the restart doubling
check for Create (the agent's k5). Docs in master's CHANGELOG (the "runs no trains" bullet replaced) and
CURSEFORGE-CONFIGURATION (eight rows, "Driving a train" for both mods). Its self-test first in the lane (04:50).
**05:40: ROUND 9 SELF-TESTS: ALL ELEVEN PASS, each verdict read by me** (failures 0, plans as before, `populateLots FAILED` 0;
patches `rail-port2/<line>.patch` saved). mc1.21.1 with metro2 + trains: PASS (268 keys, `railways.trains` 8 of 8,
`countryrail.trains` 15 of 151, `subway.metro.bends` as the agent's). **Deployed `DEPLOYED-rail-create-mtr-wip11`** to his
`1.21.1` (05:20; MTR on there, Create `.disabled`). metro2 and trains live ONLY in the mc1.21.1 worktree (master has no kits):
a later `port-rail2.py` round must keep them (`--ours worktree`, or commit first). UNCOMMITTED: master since `ac676d85`
(highways between towns, short screen, round 9, docs), all eleven worktrees since their morning commits.
**2026-12-22 (his New World (40)/(41) reports on wip11, then "speed ... lookups we can cache ... savings in the planners"),
ALL UNCOMMITTED, master + eleven worktrees (port rounds 10 to 14; bases r16..r20 = `~/.cache/cityworld-base-rN/src`, r20 =
master's source now):** fixes: `CountryRailDrawing.dropLoose` (mangrove propagules / moss / snow left over air above the
track), `worldgen/SubwayFence` (a region wrapper refusing vanilla features' writes in the subway band: fossils, lush caves;
`subwayBand` asks `Subway.known`, memo only, never plans). **Speed, measured on a 1,024-chunk wide load (WideLoad listener in
`~/.cache/cityworld-perf/` copies ONLY, never in the repo):** (1) `fillFromNoise` on CityWorld land runs `buildCity` on
`Util.backgroundExecutor()` (`net.minecraft.Util` on 1.20.1/1.21.1); (2) `ShapeProvider.perciseYs` shares each chunk's
`findPerciseY` array (cap 12288 chunks); (3) `Subway.searchSideBySide`: three of the four station searches on the pool;
(4) `StructureForecast.compute` draws a start BEFORE asking `isWildernessAt`, and `createStructures` asks wild lazily: dry
plans 842 -> 258 over a 301x301 forecast sweep with the SAME 140 starts (hash 1594744763 both). 1.21.11 66.9/72.3 s ->
33.1/37.6 s before (4); 1.21.1 with Create (wip11 -> rounds 10..13) 61.3/60.0 -> 32.4/30.0 s. Built-block comparisons
within the same-code control's noise. CHANGELOG 8.0.0 "### Changed" (its numbers predate (4): time again on a quiet
machine); quiet-machine timing at 19:30, all four changes: 1.21.11 44/46 -> 28/24 s, 1.21.1 + Create 43/46 -> 29/24 s (with
metro3), now in the CHANGELOG). Master self-test PASS on r20 (plans unchanged, wild.dry = wild.plan 435). Rounds 13 and 14 PASS on all eleven, each
verdict read (patches saved); mc1.21.1 again with metro3: PASS (270 keys). **Deployed `DEPLOYED-rail-create-mtr-wip12`** to
his `1.21.1` (Create on; MTR, Railcraft, Slash Rails disabled). **metro3 (agent) MERGED INTO THE mc1.21.1 WORKTREE over round 14** (clean
`patch -p1`; src before it `rail-port2/mc1.21.1-src-before-metro3.tgz`): wide interchange loops in kit worlds
(`subways.loops` wide|tight|none), metro trains (`subways.trains.{service, mtrCars, carriages, siding}`), Create trains on
CityWorld land built at the first station of a run to load, the start-up resume. Checked by me (copy
`~/.cache/cityworld-perf/m3`): World 40 loop 133,4 with Create and with MTR, envcheck3 and metro2's envcheck 0 blocked,
floor at most 1.82 under; Create two lines through North 12nd Street: 6 trains, 0 derailed, timetable round trips to t 8000;
the West/East-renamed line (far hall forced, `-Dcw.alsoforce`): round trips, driver arrived. Not checked: the overlap
detector on a positive, `tight`/`none` in a world, the agent's one unexplained derailment (World 41, 1455,42,1194). Docs in.
**2026-12-22/23, mc1.21.1 WORKTREE ONLY, uncommitted:** Customize rows **Mainline trains** / **Metro trains** (On/Off,
short view, shown only with a train mod; `trainService`). **Create graph gaps (his stuck trains, both now run: "ok -
trains worked"):** each line or stretch was handed to Create with little of its neighbour shown, and Create's walk left a
dead end where two meet (country: Oakmouth station seam z -336..-320; metro: a shared through hall, East Middlevania Bend
z -544..-528, a train stopped either side). `CreateTrack.mendSeams` (after each hand-over and on the handed path): a node
with under 2 ways on a straight level piece, with the line's own track past it, gets `onRailAdded` on the block past it
over a full view (`besideWide`, `SEAM` 40 + `SEAM_SHOWN` 64 for straights; every straight piece for metro), up to 4 passes;
`TrackKits.MENDED` ("mended" in `cityworld_tracks.json`): every handed Create metro line not yet mended is resumed once at
start-up; `MetroKits.loaded` no longer skips handed lines. Checked on copies of his New World (42) and (44) and fresh
worlds from his level.dat (graph read with scratchpad `graph3.py`): joined, 0 derailed, `FAILED` 0. Self-test PASS.
Deployed `DEPLOYED-rail-create-mtr-wip14`. CHANGELOG Fixed. Not checked: "Create's station could not put the train
together" (two country tracks in his 42 log). The self-test runs without Create: it cannot see a graph gap.
**2026-12-23, COMMITTED LOCALLY on all twelve at his "commit away"** (master `9a085775`; 1.21.1 `6e591d97`; the others
one commit each), NOT pushed. **Since then, UNCOMMITTED:** (1) **Mainline stops and parked trains** (owner: "train stops
and parked trains - can we make those work with this new lot ... a global on/off for both - and then separate track
type/stops/train amounts selectors"): settings `cities.railways.stops` (true) and `cities.railways.oddsOfTrain` (0.5),
`RailwayDrawing.trainMods` (fill: gold under a vanilla rail 3 in from the buffers on every track, a Choo Choo train facing
out; sweep: the sign beside it, toward the other track; the sweep keeps a station's gold/lapis and its standing signs),
`CountryRailDrawing.trainMods` (lapis mid-platform where a track runs on, gold where it ends, train only where it ends),
`Railway.marksStops(boolean)` / `parkTrain(ChunkAccess, shift, ...)`. Master's screen: Mainline railways and Metro
On/Off; Mod support "Mainline stops"/"Metro stops", "Mainline parked trains"/"Metro parked trains". mc1.21.1's screen also
"Mainline track"/"Metro track" (no Off), "Mainline trains"/"Metro trains" as Both/To drive/On a timetable/None, Metro loops
there; the short view's Transport is Roads, Road styles, Mainline railways, Metro; on mc1.21.1 the train mods only on
vanilla track (`TrackKits.of`, `CountryTrack.kitFor`). Read back (seed 8675309, IM, Choo Choo 1.2.0 on NeoForge 21.1.268 in
a swapped `run/mods`, put back): line 7 four gold stops with signs, a train at each end at odds 1; country Frostfield
(through, lapis both tracks) and Everhill (terminus, gold, a train). ⚠ A probe's `full` chunks keep their entities in
`run/world/entities`, which `probe2.sh` does not copy. ⚠ West-east country line -3 no longer exists (every 4): use
`survey:country:gen:ns:-3:-4:-2` / `we:-18:-9:-7`. Master's self-test PASS (plans unchanged). r21 =
`~/.cache/cityworld-base-r21/src` = master with the stops, before surfaces. Port to mc1.21.1 done (r20 -> r21, `--keep`
screen, settings, both drawings: merged by hand); **deployed `DEPLOYED-rail-create-mtr-wip16`** to `1.21.1`. The other ten
lines NOT ported. (2) **Surfaces (part 4, agent)**: `surfaces.patch` applied to master (src before it
`~/.cache/cityworld-roads710/master-src-before-surfaces.tgz`): car parks, multi-storey decks and drives paved by the road
they open onto (`parking` kind field, `#cityworld:road/unpaved`), vanilla highway deck by the kind; probe
`survey:parking`, self-test `roads.parking`. Read back by me: its car park 3,-16 with `surfpack` 142 red concrete + 46 red
terracotta, lines 40 + 12 as before, `FAILED` 0. Docs in.

**▶ 2026-12-18 evening: FEEDBACK ROUND 5 (station paths graded, ending at a highway's kerb and crossing a verge;
brick bridge piers; highway kerbs straight to the block) follows round 4's bullet below, uncommitted.**

**▶ 2026-12-18: FEEDBACK ROUND 4 (road gaps at a city's edge, cliffs by rivers, highway wiggles, station paths to
squares) is on all twelve lines' source, uncommitted: its bullet follows round 3's below.**

**▶ 2026-12-17 evening: the owner's FEEDBACK ROUND 3 (stations, footpaths, gates, double track) is built on
master's source and its road-level part (with the riverside retaining wall, `cities.riverWalls`) on the eleven
other lines' source, ALL UNCOMMITTED: see the "FEEDBACK ROUND 3" bullet below.**

**▶ Resume here (2026-12-17, morning): 7.8 ROADS, 7.9 WIDTHS and 7.10 HIGHWAYS (+ its review fixes, "710b") are
BUILT on all twelve lines, and a first 8.0 RAILWAY on master only (default off): COMMITTED LOCALLY on all twelve
(owner, 2026-12-17: "yes commit locally"), NOT pushed, version still 7.7.1** — master `94b23b1e` (7.8), `9dd8d6c2`
(7.9), `f0792712` (7.10), `1ea89ef0` (rail) + CLAUDE.md; each line three commits (7.8, 7.9, 7.10), heads: 1.20.1
`3b1a544a`, 1.20.1-fabric `f960fefc`, 1.21.1 `49b26cb9`, 1.21.1-fabric `5f0a0e30`, 1.21.11-fabric `06cf7ada`, 26.1
`f327a932`, 26.1-fabric `64893c60`, 26.2 `7bc5b890`, 26.2-fabric `eb6c4ce7`, 26.3 `7750baf6`, 26.3-fabric `2a5bbfee`.
The stage commits were cut from the states saved through the night (`~/.cache/cityworld-roads78|79|710/`) with a
temporary index; the 7.8 and 7.9 commits were compiled and tested when they were the working state, not again at
commit time. Where the bullets below say "uncommitted" they describe the night it was built. **Vivo is at
`192.168.4.75` (wired) from 2026-12-17.**  (owner: "all good - lets get the ball rolling. Go ahead and build"; plan and his decisions in memory
`cityworld-roads-by-district-next` and `cityworld-railways-plan`; stages 7.8 kinds, 7.9 widths, 7.10 highways, 8.0 rail).
- **What 7.8 is:** road kinds as data (`data/<ns>/cityworld/road/<name>.json`, registry `cityworld:road`,
  `worldgen/RoadKinds`): `where` (tiers main/side, districts, styles, looks, states, land) and parts (surface as block,
  tag or weighted mix; sidewalk; lines; bridge; bridge_rail; markings/lamps/signals). Most-specific wins (look 16,
  state 8, style 4, district 2, tier 1), then weight, one draw a platmap. Main roads: a grid line in every
  `mainSpacing` (3) moved by `mainJitter` (1), by seed, `RoadKinds.mainLine`; a highway's exit street is main; a
  roundabout's ring answers for its junction. Nine built-in kinds in `data/cityworld/cityworld/road/`. World stamp
  `made_with` 78 (`MADE_WITH_ROAD_KINDS`; all 13 presets), `generator.roadKinds`; settings `roads.kinds`
  {enabled, mainSpacing, mainJitter, missingStreets} (Roads' codec is at sixteen fields: new road settings go in
  `Kinds`). Customize rows Road styles, Missing streets; F3 "road kind"; probe `survey:roads` (+ a `SURVEY water` map).
  In a 78 world a main road is never one of a district's missing streets (`PlatMap.rollMissingRoads`).
- **Streets over water (78 worlds):** `RoadLot.isBridge` = over water AND `bridgedOverWater` (straight, the whole run
  straight, shore both ends, run up to 48 chunks, measured shore to shore so every chunk of a run agrees); anything
  else is the flat street on `deckOverWater` (edge under the pavements, four piles, rails over water). ⚠
  `bridgedOverWater` reads other platmaps' plans: for drawing only, never while a platmap is planned (self-join).
- **Measured (master, seed 8675309):** 44,100 planned chunks: 183 straight raised, 5 straight + 3 dead ends flat
  (piers), no junction or bend over water; a pier generated and read back (deck, piles, rails, closed end). A
  vanilla-land city (datapack overriding `world_settings/modern.json` with `cities.vanillaTerrain`; script
  pattern: copy `scripts/probe.sh`, make `run/world/datapacks/<pack>` after its `rm -rf run/world`): kinds by
  district, exit street main, `FAILED` 0.
- **7.8 self-tests: eleven of twelve PASS, plans unchanged** (c4b95b7c / 5be00684 / fd6df8c0; the two 1.21.1 lines
  their own fa29df71 / f29cd995; `roads.kinds` 9, mains 2 to 4 apart on every line); 26.3-fabric was still running
  when this was written (`scratchpad/roads/selftest-mc26.3-fabric.log`, or run it again). Master, 1.20.1, 1.21.1 and
  26.3 ran before the roundabout-ring fix, which only changes a ring's tier; all twelve compile with it.
  **The 7.8-only state of every line is saved outside the repo: `~/.cache/cityworld-roads78/<line>.patch` +
  `<line>-untracked.tgz`** (so 7.8 and 7.9 can be committed apart).
- **Ported by four sonnet agents from a patch** (`git apply -3`, then that line's `ZoneKinds` dialect:
  `ResourceLocation`/`registryOrThrow`/`.location()` on 1.20.1 and 1.21.1, `displayer.accept` in the F3 entry there,
  `event.worldRegistry` on 26.3, `DynamicRegistries.register` + the Fabric `CityWorldServerEvents` on Fabric). ⚠ The
  3-way merge dragged master's `surveyThemes` probe method into eight lines that never had it: removed by hand.
  No mixin source changed on any Fabric line.
- **Deployed for the owner's look:** `CityWork-ReForged` only, `DEPLOYED-roads78-wip1` (jar named 7.7.1,
  Build-Commit `2fa2c5c5-dirty`). The built-in kinds' blocks are a first guess: his to tune.
- **Create track spike (agent, opus):** worldgen-written Create track works when commissioned over the PLAN through
  a proxy level (memory `cityworld-railways-plan`); local branch `spike/create-track` `5354f6f2`, not pushed.
- **7.9 WIDTHS AND VERGES is built too (same night), on all twelve lines' source, uncommitted.** A road kind's
  `width` (4 to 10, even) and `verge` (block, tag or mix; grass by default); `RoadKinds.Road.verge()` is cells a
  side. `RoadLot.layStreet` makes a per-cell layout (0 roadway, 1 pavement, 2 verge; null = the street as it was,
  so a full-width road runs the old code untouched), `drawVerges` lays it OVER the full-width paving after the lines
  and before a market street's paving. A straight keeps its own verge (at a grid crossing with one line built, its
  arms'); a junction/bend/dead end: each arm's channel to the middle, the box as wide as the widest arm, pavement
  in the corner squares, along an armless side and beside an arm that has a crossing, verge elsewhere. No verge
  for a roundabout, tunnel, bridge, deck over water, out of town (`RoadLot.verge`, memoised). Followers:
  `dropKerbs` (a drive crosses the verge), kerb parking (only at 8+ wide), boulevard trees in the verge, a road
  kit's kerb lip along the new edge, `Spawns` (`sidewalk` never on a verge, `roadway:a-b` cut to the roadway).
  Setting `roads.kinds.narrowRoads` (true) + Customize "Narrow roads". Built-ins: lane, farm_track, country_track,
  park_drive 6 wide; farm_road, country_road 8. Self-test `roads.verges`. Docs under `## 7.9.0 (unreleased)`.
  ⚠ Gated only by `generator.roadKinds` (stamp 78): if 7.8 is released WITHOUT 7.9, widths need a stamp of their own.
  **Measured (master, seed 8675309, generated and read back, `FAILED` 0 each):** a farm track 3+2+6+2+3, a lane
  with boulevard trees in its verge, a T where 8-wide main meets a 6-wide track (pavement steps out to the
  crossing), a lane's dead end, a crossing-point straight; with a test pack narrowing town side streets, a car
  park's open side drops pavement and verge to the roadway. NOT seen: a road mod's kerb lip on a narrow road (no
  kerb kit in the dev set), a schematic's raised forecourt across a verge, anything in a client.
  Port: one patch (`git apply`, clean on all eleven) + the six JSON files; compiles were running.
- **Customize tooltip fix (owner, 2026-12-16: "when i change a setting - the tool tip stops for that setting"):**
  vanilla's `CycleButton` sets its tooltip again from its BUILDER's supplier at every change of value, so one given
  by `setTooltip` afterwards is gone at the first press. Every tooltip in the Customize screen goes through
  `stick(...)` and comes back in the button's callback (`keepTip`); the Structures page uses `withTooltip`. All
  twelve lines by script. Not yet seen in a client (the game was open, so the deploy was skipped).
- **Owner's first look, same night (feedback round 1), built on all twelve lines' source, uncommitted:**
  (1) "would look better 1 block lower ... no 1 block jumps anywhere": a 7.9 **verge lies at ROAD level**
  (`drawVerges` writes `pavementLevel` and clears the cell above), and a kind's **`flush`** lays its pavement at
  road level too (`RoadLot.getSidewalkLevel` override, `plainStreet`: not a roundabout, tunnel or over water);
  lamps/signs/poles follow the pavement down, parked cars and `generateEntities` stand on `pavementLevel + 1`.
  `farm_track`, `country_track`, `farm_road`, `country_road` are flush. (2) "all sand materials/sandstones ... in
  sand biomes": **`where.biomes`** (`BiomeMatch` over `generator.buildingBiomeAt` of the road chunk; rank look 32,
  state 16, biome 8, style 4, district 2, tier 1) + six built-ins `desert_*` / `badlands_*` `_track|_road|_lane`
  (15 kinds now). (3) "dirt-dirt-rural-dirt-dirt": at a grid crossing with ONE line built the road takes that
  line's tier (`PlatMap.retierCrossings` after `populateLots`, `crossingTier`, `RoadKinds.tier(generator, platmap,
  x, z)`; the lot is made again with `newLike`); self-test `roads.crossings`. (4) "not sure about the yellow road
  markings" (UK: yellow = no parking): `industrial_road` lost its `lines`. Read back on master (seed 8675309):
  farm track -11,-3 grass level with the dirt, junction -13,-3, lanes 2,12 / 5,12 (crossing chunk 2,12 now a lane,
  trees in the verge), desert track -48,22 (5 sand + 6 sandstone mix + 5 sand) and desert road -43,21; `FAILED` 0.
  Port: `scratchpad/roads/p79/feedback1.patch` (made by diffing master against `mc1.21.11-fabric`; clean on seven,
  the four 1.20.1/1.21.1 lines needed the `new Loaded(...)` hunk by sed) + the road folder by rsync +
  `scratchpad/roads/st-crossings.py <checkout>` for the self-test. Master's 7.9 self-test BEFORE this round: PASS,
  plans unchanged, verges {0=1464, 1=103, 2=247}; 26.3-fabric's 7.8 self-test PASS (so all twelve passed 7.8).
  Deployed `DEPLOYED-roads79-wip2` (verges + odd chunk); the sand build is in master's `build/libs` and was
  SKIPPED (game open): `scripts/deploy-fleet.sh --only "CityWork-ReForged" --stamp roads79-wip3` when it closes.
  ⚠ Master's jar there is built in the side copy `~/.cache/cityworld-sidebuild` (Build-Commit `unknown`), which
  also runs probes (`run/` on port 25630) while master's own `run/` is busy with a self-test.
- **Feedback round 2 (his screenshots, seed -8858093904672542315, tunnels at chunks -83,28 and -78,30), on all
  twelve lines' source:** (1) "a dirt track lead to a major bridge or long tunnel / the tunnel goes dirt":
  `PlatMap.retierRoads` (replaces `retierCrossings`; `roadTier`, by lot): a line with a tunnel or over-water road
  lot in the platmap (`RoadLot.isTunnelOrOverWater`), or a hill/sea within `WORKS_AHEAD` 3 chunks past an end
  that has a road (land only: no other platmap's plan), is MAIN for its whole length there; a `flush` kind's
  ground pavement gives way to the world's paving in a tunnel and on a deck. (2) "trees in tunnels":
  `scatterRoofTrees` planted at the land's height where the hill is no higher than the bore (a 7.7.1 bug too);
  now only above `streetLevel + tunnelHeight + 2` on real ground. Read back on his seed: both tunnels asphalt,
  slab pavements, no logs. Port `scratchpad/roads/p79/feedback2.patch`. Deployed `DEPLOYED-roads79-wip4`.
  ⚠ To reproduce a spot of his: seed from the save's `level.dat` (`\x04\x00\x04seed` + 8 bytes), into the side
  copy's `run/server.properties`, then a probe there.
- **7.10 HIGHWAYS, overnight 2026-12-16/17 (owner at bedtime: "press on with road+rail work, get as much as you can
  over night"): built on master, then ported to the eleven other lines the same night (see the verdicts bullet
  below); uncommitted.**
  (1) **CityWorld land:** a third tier `highway` (one main line in every `roads.kinds.highwayEvery`, 3:
  `RoadKinds.lineLevel` / `highwayLine` / `tierOf`; `PlatMap.retierRoads` works in levels 0/1/2); a kind's `width`
  may be 12 or 14 and it may have a `median {width, block, rail, lamps}`; `RoadLot.dualKind` / `layDual` /
  `drawDual` draw a dual carriageway (layout type 3 = median) on straight plain chunks, narrowing over five blocks
  to a junction, tunnel, bridge or town street (`dualAt` reads the neighbour's plan: drawing only). Built-ins
  `highway`, `desert_highway`, `badlands_highway` (farm/nature/outland; in town a highway is the main road).
  Customize "Dual carriageways". Read back on seed 8675309, chunks 23..26,-8. Self-test `roads.highways.*`.
  (2) **Vanilla land (`worldgen/Highways`), each gated on stamp 78 by the constructor's `taut` flag:**
  `cities.highways.smoothing` (6): the deck is the taut string in a band round the ground (`Highways.slopes` +
  `taut`; self-test `highways.taut`), 0 = the old rolling average; `dual` (3) / `motorway` (4): `Link.half` by the
  smaller city's districts (default cities are 2 to 4 across), `Link.halfAt(along)` widens from the street's width
  32 blocks past a gate, a block every 8; `drawDeck(..., dual)` lays a 3-wide median with a wall barrier and lane
  dashes; ⚠ `Highways.halfWidth()` is now the WIDEST deck (for reach), a column's own is `near.link().halfAt`;
  `prune` (true): `built()` = `partner()` unless the road is the longest side of a triangle of roads
  (`longestOfATriangle`; triangles are worked out only for the roads a chunk needs, `prejudgeBuilt`: asked for
  every city in sight a new world judged 508 cells before its first chunk against 303).
  **Measured (side copy, vanilla-land Modern via `scratchpad/roads/probe-pack.sh` + `vanillapack`, seed
  1688298913692546204, `survey:highways` cells 3):** reversals of climb 8.7 -> 2.5 a km, bridge 31 -> 32%, tunnel
  5 -> 4%; 44 links / 95.6 km -> 38 / 75.7 km, 5 triangles -> 0, 1 crossing pair -> 0, 30 cities still one
  network; widths 17 single, 19 dual, 2 motorway; world start 30 to 39 s either way (noisy: self-tests running).
  A motorway generated and read back (chunk 246,179: kerb, 9 of carriageway with two dashed lines, median with its
  wall, 9, kerb; from its gate at x 3440 the deck widens 12 -> 23 by x 3528, rails and barrier on its bridge),
  `FAILED` 0. The survey prints `network`, `widths`, `triangles`, `WIDE` and `CROSSING` lines now.
  A kind with a `median` works in town too (test pack: a 14-wide boulevard with a hedge and lamps, chunk 5,-18;
  a leaf `rail` is laid persistent). **Master's 7.10 self-test: PASS**, plans unchanged, `highways.taut` 200 / 0,
  `roads.highways` 667 of 2000 mains, kinds 18.
  **7.9 final self-tests:** master, mc1.20.1, mc1.20.1-fabric, mc1.21.1, fabric-1.21.1 PASS (plans unchanged,
  crossings 78 / 0); the other seven were running in two lanes (`scratchpad/roads/selftest-fb2-<line>.log`,
  copies in `verdicts79/`). The 7.9 state of every line is saved in `~/.cache/cityworld-roads79/`.
  **7.10 port:** `scratchpad/roads/p710/710.patch` (master's 7.9 tree rebuilt in `p710/a` from HEAD + the saved
  7.9 patch, diffed against master) + `scratchpad/roads/port710.sh <line>` (`git apply --reject`, the refused
  hunks by `patch -F3`, the `new Highways(...)` line by sed). Clean on the five 1.21.11/26.1/26.2 lines; two
  files need the fuzzy pass on 1.20.1 and 1.21.1 (both loaders), one on 26.3. **Applied and compiling on
  mc1.20.1, mc1.20.1-fabric, mc1.21.1, fabric-1.21.1** (their `drawHighways`/`drawDeck` equal master's but for
  dialect); their 7.10 self-tests were running (`selftest-710-<line>.log`). The seven others get it when their 7.9
  self-test ends. Deployed `DEPLOYED-roads710-wip6` (CityWork-ReForged only; without the hedge fix).
  **Review of 7.10 (an agent, read-only, 02:25): no hang, no old-world change, no memo race; eight smaller
  defects, fixed on master as `scratchpad/roads/p710/710b.patch`** (`port710.sh` applies it after 7.10, guard
  `nearestDeck`): an exit street crossing an unbuilt highway line was a one-chunk dual carriageway
  (`PlatMap.retierRoads`: `wayOut`); a column went to the nearest CENTRELINE, wrong beside a wider road
  (`Highways.nearestDeck`: nearest deck edge; the motorway at chunk 246,179 reads the same); `linkedTo` asked
  `built()` of roads that do not come here (raw `partner` first); a drive's raised forecourt ran into a dual
  road's lane (`dropKerbs`); **a wall or fence median rail had a gap at every chunk seam (CONFIRMED by readback:
  4 of 4 seams; now the edge cell copies the cell beside it, 0 broken)**; two dual kinds of different sections
  both neck where they meet (`dualAt(..., like)`); a median is an even width (odd rounds up); `dual: 0` turns
  motorways off too. ⚠ A 2-wide median with a wall `rail` is two walls side by side (posts, chunky): his to judge.
  **Pictures (Vivo, display :2; WSLg here hung in `glfwShowWindow` again):** the CityWorld-land dual
  carriageway seen in a client (taper, zebra crossing, grass median, lamps, lane dashes);
  `scratchpad/roads/pics/`, rig at Vivo `~/dev/CityWorld-shotrig` (memory `cityworld-roads-by-district-next`).
  Also from the pictures: **a highway's bridge railing and median barrier were rows of separate wall posts**
  (written in `fillFromNoise`, default state); `sweepHighways` now joins this chunk's own
  (`Highways.joinsRails()`, stamp 78; read back: 120 walls, none without an arm). In 710b.
- **8.0 RAILWAYS, FIRST VERSION, ON MASTER ONLY, default OFF (same night; opus agent, two stages, then merged
  and checked by me).** Vanilla land. `worldgen/Railways` (planner: a line beside each highway that is `built`,
  stations 48 or 96 blocks to one side of the highway's gate, 45-degree bends of radius 32, grade 1 in 40, the
  cheapest of 20 routes), `RailwayDrawing` (`draw` in `fillFromNoise` after `drawHighways`, `sweep` after
  `sweepHighways`: gravel bed, cuttings/embankments, stone-brick viaducts, lined bores, stations, buffers, name
  signs, footpath to the nearest street, powered rail on every climb and every `poweredEvery` rails),
  `Crossings` (THE TABLE: single road = over at deck + 8 else level; dual/motorway = over only; road bridge =
  under else over; tunnel = over + 12; tube = clear; railway = refused; a crossing longer than a 45-degree one
  "runs along it" and is refused; a line with no route left is not built), `LinearWorks` (THE KEEP-CLEAR
  REGISTER: highways + railways, asked by `Mall.onCityGround` through `generator.works` and by
  `dropStartsOnHighways`), `RailwaySurvey` (probe `survey:rails`, `survey:rails:gen:<n>[:<from>:<to>]` writes
  `run/rail-cells.txt` and generates and walks the line). Setting **`cities.railways` {enabled false,
  poweredEvery 24, levelCrossings true}** in the Cities codec's `Tail`; built only with highways on and stamp
  78; Customize "Railways". No system property. Docs: CHANGELOG `## 8.0.0 (unreleased)`,
  CURSEFORGE-CONFIGURATION `railways`. Patch over the 7.10 state: `~/.cache/cityworld-roads710/rail-on-710b.patch`
  (⚠ the agent's own `rail.patch` REVERSES `joinsRails`: use mine). Master's 7.10 state without rail:
  `~/.cache/cityworld-roads710/CityWorld-ReForged.patch` + `-untracked.tgz`.
  **Checked by me on master's merged source (side copy, seed 1688298913692546204, pack `railpack` =
  vanilla land + railways on):** `survey:rails` cells 2: 17 lines, 2 refused (with reasons), 0 crossings, 0
  blocking, 57 s; line 5 generated (213 chunks, 28 s) and walked from the saved region by MY OWN script
  (`scratchpad/roads/rail/mywalk.py`, follows the rails' shapes): 1088 of 1088 from buffer to buffer in the
  planned order, 1036 on gravel, 52 powered rails all powered on redstone blocks, no rail with a block in the
  three above, an iron block and a sign at each end, at most 24 rails between powered rails; `FAILED` 0.
  **The agent's numbers I did NOT check:** a level crossing (seed 4242, 16 rails on the deck, posts each side),
  an over-crossing (seed 1688..., cells 4, line 8), the control (railways off: no rail but the vanilla
  structure's 43), seeds 8675309 / 12345 / 4242. **Not done:** a wide road was never crossed in any seed (every
  such route was refused); rail meeting rail is reported, not prevented; rail mods (the subway's rail pools)
  untried; no self-test check; no cart has run on it; planning costs 1 to 9 s a line at first approach;
  stations are a platform, a roof and a sign; not on the eleven other lines.
  **Later the same night:** master's self-test with 710b + rail merged PASS (plans unchanged, 259 keys); then
  a check of its own, `checkRailways` (`railways.check`: the highway check's synthetic land, every line one
  track, stations level, slopes powered, the gap rule, the crossings table, the same planned twice; result in
  the session's last report). **A level crossing read back by me** (seed 4242, `probe.cells` 3, line 0, cells
  8495..8510 at 263..278,69,-1416: 16 plain rails on the road's own deck, kerbs made whole, the lane line under
  them, powered rails on redstone either side, three blocks of air over each; `survey:rails:gen:0:8430:8580`:
  151 of 151 walked). That survey also showed **two lines within two blocks of each other** (10 and 14 at
  -1220,2424): rail meeting rail is real, not only a worry. **Pictures (Vivo):** tunnel mouth with its
  stone-brick portal in a cutting, a viaduct over a river on three piers, a diagonal in a cutting, station B
  beside its town (`devtools/shotrig/run/roads-710/rail_*.png`); the Customize screen with the "Railways" row
  (greyed with Highways on CityWorld land). From the viaduct picture: **its parapets were separate wall posts**;
  `RailwayDrawing.sweep` joins this chunk's own (read back: 110 walls, none without an arm; a station's roof
  posts left alone). Deployed `DEPLOYED-roads710-rail-wip9` (CityWork-ReForged: 7.10 + 710b + rail, off until
  turned on in Customize with Land "Cities apart"). ⚠ `scratchpad/roads/probe-pack.sh` needs `JAVA_HOME` set in
  the same call (a fresh shell has none: "regions: 0" and no log).
  **A CART HAS RUN ON IT (04:15):** a minecart with a passenger (a pig; a push of 0.2) sent along line 5 on a
  ticking server with the line's chunks forced: buffer to buffer in 1639 ticks (82 s), back in 1720 (86 s),
  never more than half a block off the planned cells, passenger aboard at both ends; and over the level
  crossing on seed 4242 both ways (`-Dcw.ride.from=8433 -Dcw.ride.to=8577`, 145 cells in 10 s). The test is NOT in the
  mod (a tick listener copied into the side copy: `~/.cache/cityworld-roads710/tools/RideTest.java` +
  `probe-ride.sh`, `-Dcityworld.probe=survey:rails:gen:5 -Dcw.ride=1`; it waits for `PROBE complete`, the
  probe runs on its own thread). **Where planning's 1 to 14 s a line goes (timed in the side copy):** the
  exact ground, 4 to 5 ms a sample, one every 8 cells (0.6 s for 1088 cells, 3.4 s for 5744, AGAIN for every
  route tried: a line that laid its eighth route spent 9 s there), and up to 11 s for the first line of an
  area, which is the highways round it being planned (theirs anyway). Not changed. The tools of the night are
  kept in `~/.cache/cityworld-roads710/tools/` (the scratchpad does not survive a restart).
  **The self-test's `checkRailways`** (master only): 8 lines on the highway check's land, {BORE 270, GROUND
  15150, VIADUCT 100}, at most 24 rails between powered rails, the same planned twice, the crossings table, and
  `cities.railways` through its codec (and absent = off). **Proved on a positive:** the side copy with two
  faults planted (powered every 30; one bed cell of a station two up) FAILS with the station, the track and the
  gap messages on every line. After that: the exact ground is kept between one line's route tries (a
  `HashMap` in `plan`; same 17 lines and cell counts on the survey; NOT measured as faster, the machine was
  busy). Deployed `DEPLOYED-roads710-rail-wip10` = master's source as it stands. Master's state with rail:
  `~/.cache/cityworld-roads710/CityWorld-ReForged-with-rail.patch` + `-with-rail-untracked.tgz`.
  ⚠ **Before a release with rail:** `RailwaySurvey`'s `gen` mode WRITES `rail-cells.txt` / `rail-chunks.txt` in
  the server folder and reads a file named by `-Dcityworld.probe.chunkfile`: probe-only, but more than the other
  surveys do (they log). His call whether that ships.
  **The ride again with VANILLA carts (05:40):** the dev set has Improvement Minecarts, which changes a cart's
  physics, so the 82 s above was not vanilla's. With it and Slash Rails moved aside: arrived both ways, 2295 and
  2324 ticks (114 s / 116 s for 1088 rails). ⚠ `run/mods` of master and of the side copy hold
  `Improvement-Minecarts` and `slashrails`: move them aside for a vanilla measurement.
  **With Slash Rails the line's bends and diagonals are smoothed** (`RailSmoothing.queueRailway`, from the same
  chunk-load hook as the subway's bends, same setting `subways.smoothBends`, same Choo Choo exception; it asks
  only for lines ALREADY planned, `Railways.plannedTouching` + `CityWorldChunkGenerator.railwaysIfBuilt`, because
  it runs on the server thread: a chunk read from disk in a later session, whose line nothing has planned yet,
  is not retried until something plans it). Measured on line 5 with Slash Rails 0.3.0: 519 of 1088 rails in a
  smoothed run, **406 of 406 corner rails**, no refusal logged, and the cart still arrives both ways (2434 /
  2410 ticks). Docs: CHANGELOG 8.0.0, `subways.smoothBends` row.
  Seen in a client on Vivo (`roads-710/rail_smooth_bend_start.png`: the diagonal in its cutting is one curve;
  a run still ends at each climb). **Master's self-test on this final code: PASS** (06:18; plans unchanged,
  `railways.check` as above, `subway.bend.smoothed` 32 of 32, 0 chunks loaded from inside the smoothing).
  **Deployed `DEPLOYED-roads710-rail-wip11`** (CityWork-ReForged only) = master's source as it stands; the
  saved state and `rail-on-710b.patch` in `~/.cache/cityworld-roads710/` were made again after it, and every
  line's 7.10 + 710b state is there too (`<line>.patch` + `<line>-untracked.tgz`, `verdicts/`).
- **FEEDBACK ROUND 3 (owner's eleven screenshots, 2026-12-17 evening; world `New World (186)`: seed 8675309,
  Modern, Land "Cities apart", rivers and railways on). UNCOMMITTED EVERYWHERE.** Master has all of it; the
  road-level part (`Highways` gate + `streetStart`, `farm_track.json`, `country_track.json`) is applied to the
  eleven other lines' source too (`~/.cache/cityworld-roads710/fb3-roads.patch`, clean `git apply` on each,
  all eleven compile; their self-tests NOT run again, their docs not touched). Rail is master only.
  What each was, and what was done:
  (1) "railway track into a road and gap" was the station's FOOTPATH (gravel, no rails) along the city's edge,
  cut by a cave. The path is now planned once a station (`RailwayDrawing.pathOf` / `planPath`: from the platform
  to the nearest road lot that has an open side, two straight legs, a block over water costs eight, never
  across the track or a built lot; no such street = straight to the city's built edge), the caves are kept from
  under it at the fill stage (`path`) and it is LAID IN THE SWEEP (`layPath`): ⚠ at the fill stage a city's ring
  is bare rock, and a path written then was buried by the surface (measured: 19 blocks set, none in the world).
  Dirt path on earth, cobblestone on rock, sandstone on sand, spruce planks on piles over water.
  (2) "stone on the track": a taiga's mossy boulders on the bed. The sweep clears the bed and its shoulders
  (not at a station). (3) "water leaking": a pond in a cutting's side; the sweep dries the cutting and walls the
  pond off. (4) "extreme carving": a city at y 98 over its own river at y 62 (`cities.rivers` keeps the channel
  as vanilla made it): a RETAINING WALL, see the end of this bullet (owner: "go with the retaining wall"). (5) "station through a road" / (9) "which side is
  nearest city": `Railways.stationStart` walks from OUTSIDE in to the last city chunk on the rows the station
  uses, a route with any cell on a city's ground is refused (`CLEAR_OF_CITY`, across the heading only), and the
  platform is on the side of the city's centre (`platformA` / `platformB`). (6) "bridge just ending": the exit
  street stopped at the city's centre line, one chunk short of its junction, over a river chunk:
  `Highways.streetStart`. (7) "station path into water": (1)'s water cost. (8) "highway road cut by farm
  track": `Highways.gate` walked out from the centre and stopped at a notch in the city's wandering edge, so
  the highway ran on through city chunks; it now walks from outside in (`gatesFromOutside`, stamp 78).
  (10) "dirt track is not growing on me": `farm_track` is dirt path only, `country_track` coarse + rooted dirt.
  (11) "yet to see a dual carriageway": on "Cities apart" land they run between cities both 3 districts
  across; on CityWorld's own land seed 8675309 has one at chunks 23..26,-8.
  **And his new ask, "Most rail lines are dual ... single track for lesser routes": `cities.railways.doubleTrack`
  (3):** a line with a city that many districts across at EITHER end has a second track, the first translated
  `Railways.TWIN` = 4 blocks across (`Link.twinX/twinZ`, `twin()`; same cells, beds, shapes). ⚠ Not 3: a
  diagonal has a three-in-a-row straight every 12 cells (a powered rail cannot be a corner) and at 3 apart the
  two tracks' straights met end to end (182 touching cells on one line). The bed is whole between the tracks
  (`inner` in `draw`), a platform each side, a buffer each, level crossings lengthened by the apron.
  **Measured (side copy, seed 8675309, pack `railpack`, `FAILED` 0 throughout):** survey 9 lines, 0 not planned,
  8 of two tracks (the one between two 2-district towns is single); lines 7 and 3 generated whole and walked by
  `mywalk.py` on BOTH tracks: 1440 of 1440 and 1472 of 1472 each, buffer to buffer, every powered rail lit
  (line 3 has 938 diagonal cells, bores and viaducts); a cart with a passenger along both tracks of line 3 both
  ways (2534 to 2546 ticks) with Slash Rails smoothing 936 of 938 corners on each, no refusal; a two-track level
  crossing read back on seed 4242 (line 0, cells 8479..8494, a diagonal road: both rows of rail whole across
  the deck). Before/after on his spots with detectors that fired on the "before" world: boulders on the bed
  35 blocks -> 0, water with air beside it in a cutting 1 -> 0. Stations 1A, 1B, 6A, 6B, 4A, 0B: each path
  ends at a street on dry land; 5A's nearest street is walled in by houses, so its path ends at the city's edge.
  Renders: his bridge (exit street whole across the river chunk) and his highway/street spot (the deck starts
  at the city's real edge and meets a junction square). NOT seen in a client; the Customize screen has no
  double-track row. Tools kept: `~/.cache/cityworld-roads710/tools/fb3/` (`col.py`, `find.py`,
  `railcheck2.py`, chunk lists) and `RideTest.java` (now takes `-Dcw.ride.dx/dz` for the second track).
  The side copy's seed is 8675309 now (was 1688298913692546204).
  **Master's self-test on this code: PASS** (20:50; plans unchanged c4b95b7c / 5be00684 / fd6df8c0, failures 0,
  `railways.check` "8 lines (8 of two tracks) ... the same planned twice", with new fails for a cell on a
  city's chunk, a main line with one track, and second-track rails touching the first; the single-track branch
  is not exercised there: all 8 are double). Jar built in master (`119d5ea6-dirty`); **deployed
  `DEPLOYED-roads710-rail-wip12`** (CityWork-ReForged only, 22:32, the same bytes as master's `build/libs`). A
  station or line moves only in chunks made with the new build.
  **Later the same evening (owner: "and yes either end is right - go with the retaining wall"):** the double-track
  rule (a 3-district city at EITHER end) is confirmed. **`cities.riverWalls` (8; 0 = none; in the Cities codec's
  `Tail`, `Cities.RIVER_WALLS`), stamp 78, ON ALL TWELVE LINES' SOURCE, uncommitted:**
  `CityWorldChunkGenerator.wallRiverside` (from `shapeCityGround`'s river branch, after `pourRiver`, for an unbuilt
  river chunk): along a side whose neighbour is city ground flat to its edge (`retainsItsEdge`: a built lot, or
  open ground that is not a bank) and where the city stands `riverWalls` or more above the bank or water in the
  river chunk's own edge column: stone bricks from the bed to level + 1, a slab coping at level + 2 (not wall
  blocks: no connections at the fill stage), mossy up to sea level + 2, cracked now and then (by place, a hash),
  a buttress one column out every 5 blocks (by world coordinate) where the drop is 6 or more, a stair cap; the
  carving mask keeps caves out; a `ShorelineLot` that `berthsOn` that side keeps it open. Nothing is written in
  the built lot. **Measured (side copy, seed 8675309, his spot, chunks round -32,84):** before 0 coped wall
  columns, after 70 in four chunks with 13 buttresses (x -465, z 1344..1375: 36 blocks of brick from y 62 to 98,
  coping at 99); a low riverside city (chunks round 200,72) 0; `FAILED` 0. Not seen in a client. Port:
  `~/.cache/cityworld-roads710/tools/fb3/port-riverwalls.py <checkout>` (the lines' `Cities` has no `railways`,
  so it is a script, not a patch; 1.20.1/1.21.1 take `setBlockState(.., false)` and the mask's `Carving.AIR`,
  26.3 has no mask: vanilla carves before us there); all eleven compile, their self-tests NOT run. Docs on
  master (CHANGELOG 7.10.0, CURSEFORGE-CONFIGURATION `riverWalls`); self-test: the setting through its codec.
  **Master's self-test on this code: PASS** (23:17; failures 0, plans unchanged c4b95b7c / 5be00684 / fd6df8c0,
  `railways.check` as before, no `populateLots FAILED`). It does not generate a wall: the wall is proved only
  by the readback above.
  **Deployed `DEPLOYED-roads710-rail-wip13`** (CityWork-ReForged, 22:50). ⚠ I ran `git checkout -- <file>` on
  six worktrees' `CityWorldChunkGenerator.java` to redo the port, BEFORE checking what else was uncommitted in
  it (nothing: round 3's road patch is `Highways.java` + two JSON): check first next time.
- **FEEDBACK ROUND 4 (owner's six screenshots, 2026-12-18 morning, same world, on wip13). UNCOMMITTED, on all
  twelve lines' source (the station path is master only).** His verdict on the rest: "new dirt only paths are good -
  paths/roads in general are working well - as are the dual roads and railway tracks". All four changes are
  gated on stamp 78. What each was:
  (1) "missing road ... even if right it looks like a bug" (chunks -23,83..84 and -52..-51,102): NOT the missing
  streets setting. A city's edge is `radius * (1 + WOBBLE * noise(x, z))`, which is not star-shaped: it leaves
  notches and holes one or two chunks wide, and a RoadLot planned in one is not drawn (not a city chunk).
  `CitySites.isCityChunk` = `inDisc` OR `closesNotch` (city ground one or two chunks away on both sides along the
  row or the column, three apart at most; memoised; constructor flag `closeNotches`); `isClosedNotch` for the
  ring, which eases to such a chunk as it does to a mall past the edge (`groundBeside`). The Flats: 31 chunks
  gained, 0 lost, road-gap-road along a line 2 -> 0 (`survey:sites` + `probe.at` prints the `PLAN` map).
  And "the roads dont end nicely": a RoadLot is planned past the city's edge too and never drawn, so the last
  drawn chunk thought it went on and ended as cut asphalt (read back: no cap at z 1360). `SurroundingRoads.offCity`
  (`generator.roadKinds` + `citySites`): such a neighbour is no road, so the street ends as a dead end does and a
  junction has no arm that way; a highway's exit still counts (`highwayExits` is set after). Seen in a render.
  (2) "flat faced cliffs next to city - no city there" (chunk -30,102): open ground brought to the city's level
  (an unbuilt city chunk with no CHANNEL chunk beside it, or the ring) beside a river chunk that is not the
  city's, which is left natural. `bankToRivers` (after the targets, for every chunk that is not a built lot):
  by column, natural at a river chunk's edge, the target past `BANK_EASE` 12 (up to 32 where the difference is
  taller), the target at an edge with a built lot; replaces the old bank branch in such a world;
  `easeRiverLand` eases toward BUILT neighbours only; the retaining wall is beside built lots only
  (`retainsItsEdge`). Measured with `~/.cache/cityworld-roads710/tools/fb4/cliffs.py` (steps of 10+ between
  neighbouring columns, x -560..-400, z 1552..1712): 386 (248 on a chunk edge) -> 234 (70, of which 56 are a
  bridge's deck over the gorge). The "before" was made in the side copy with `banked` forced false.
  (3) "ALMOST straight - but has these tiny 1 block wiggles" (his highway: Rosebrook 5424,3360 to 7360,3408):
  `Highways.straightRoute` (flag `straightRuns` = `taut`; `route()` kept untouched for old worlds): the
  waypoints are set out along runs on the compass and at 45 degrees (the diagonal between two halves of the
  straight where the road leaves and arrives along it), a waypoint's heading is the runs' own (a chord of 48
  either side, so a corner turns it), and a sideways move is made wholly between the two waypoints that differ.
  `survey:highways` prints `lines`: lone one-block jogs 2.1 -> 0.3 a km, line more than 32 blocks from its last
  step sideways 5% -> 19% (27 links, 71.6 -> 73.7 km; the "before" with `straightRuns` forced false in the side
  copy). His stretch generated and read back: the carriageway's edge at z 3392 from x 5736 to 6586.
  (4) "could have connected to the park/plaza lot nearby": `RailwayDrawing.walkedOn` (RoadLot, ConcreteLot,
  ParkLot, PlazaLot) are all doors for a station's footpath; his station at -710,1700 now walks 20 blocks to
  the square. Port: `~/.cache/cityworld-roads710/tools/fb4/port-fb4.py <checkout>` (lifts the blocks from
  master as it stands; after `fb3/port-riverwalls.py`); all eleven compile, their self-tests NOT run.
  ⚠ The survey's jog count must not `floor()` a coordinate lying exactly on a block's edge (a quarter is added).
  **Master's self-test on the final code: PASS** (2026-12-18 12:35; failures 0, plans unchanged c4b95b7c /
  5be00684 / fd6df8c0, `highways.taut` 200 bands 0 outside, `highways.check` 8 links, `railways.check` as
  before, no `populateLots FAILED`). **Deployed `DEPLOYED-roads710-rail-wip14`** (CityWork-ReForged, 12:01): the
  jar was built in the side copy from the same source while master's self-test ran (Build-Commit `unknown`),
  and copied into master's `build/libs`.
  NOT done: no self-test check for the notches, the banks or the straight runs; nothing seen in a client.
- **FEEDBACK ROUND 5 (owner's thirteen screenshots, 2026-12-18 16:26 to 16:50, same world, on wip14).
  UNCOMMITTED; the path is master only, the rest is on all twelve lines' source.** His words: the wall "loving
  this", the path to the railway "routes alot better now". What each was:
  (1) "path over the road" (-1554,3396; 9427,10731; -9157,-9517): a street's door for a station path is the middle
  of an open side of its chunk, and where a highway leaves by that side the middle is the highway's own
  carriageway. `Railways.deckMet(x, z, ground, clear)`: the deck's y where a column is on a highway's deck or
  kerb; MIN_VALUE for none, a tunnel, a tube, or a bridge more than `PATH_UNDER` 4 over the ground (walked
  under); MAX_VALUE for a lower bridge (a parapet: that candidate is refused). `planPath` ends a path at the
  first such column (the kerb), `layPath` never lays on one.
  (2) "doesnt go over verge" (-9080,-9807, a farm track's bend): the path stopped at the lot's edge with the
  verge between it and the track. `RoadLot.softEdge(generator, platmap, platX, platZ, dx, dz)` (the cells from
  the middle of a side in to the roadway, from `layStreet`); `planPath` adds them as `VERGE` cells, laid by
  **`RailwayDrawing.stepIn`, called from `applyBiomeDecoration`'s built-lot branch AFTER the lot's
  `generateBlocks`** (verges are drawn at decoration; a neighbour's sweep would be painted over), on soft ground
  only (grass, earth, sand).
  (3) "struggles with elevations ... a 2 block or more drop to its ends": the path was laid on the ground as
  found. A path's cells are now `{x, z, heading, y, kind}`: `grade()` reads `Railways.exactGround` every
  `PATH_EXACT` 4 cells (over water: sea level), clamps to a step a column from the platform's block
  (`bed + 1`) and from the street's (`site.level()`, or the deck met), then the two-pass min-plus (no step over
  one; cut-only). `layPath` lays at that y: level or banked up to `PATH_FILL` 3 (dirt under dirt path), a plank
  walk on piles over water or a bigger drop, cut into the land's own blocks (`pathClears`) up to `PATH_CUT` 6
  (deeper = the plan misread the ground: the ground's own height). ⚠ `WORLD_SURFACE_WG` is NOT updated during
  features: it is the ground before trees and before our own cut or fill, so every later sweep finds the same
  start; each branch is idempotent. A sandstone path stays sandstone (a second sweep made it cobblestone).
  The survey's chunk mode prints `SURVEY rails path <a> to <b> end <e>: x,z,y,kind ...` for every station.
  (4) "can we carry it through to the bridge support parts": `RoadLot.masonryPiers` (vanilla land, stamp 78,
  overworld): `placeBridgeColumn` in the wall's brick (`pierBrick`; ⚠ the lot is drawn at CityWorld's own height
  through `ShiftedRegion`, so "near the water" is by the water the column itself passed, not `seaLevel`: the
  first try was mossy to the deck), the caps (`placeEWBridgeCap` / `placeNSBridgeCap`) stone brick under the
  road's surface, and `wallRiverside(..., underBridge)` runs in a built RoadLot river chunk too, to level - 1
  with no coping.
  (5) "still a bit jiggly ... this whole stretch could be straight line": **my round-4 measure hid it.** A run
  along the compass lies on a chunk's middle line, where the deck's edge column is EXACTLY `half + 0.5` out; the
  resampled points differed by a rounding error, so the column was in at one sample and out at the next. I had
  added a quarter in the survey so that it would "not read this as stepping": the drawing read it exactly so.
  `Highways.plan` snaps a straight-run world's points to 1/64 (exact in binary); the survey's fudge is gone.
  **Measured (side copy, seed 8675309, `railpack`, `FAILED` 0 in every run):** his highway stretch: the asphalt's
  north edge ONE run at z 3392 and its south edge one at z 3407 over x 5736..6585 (wip14: 70 runs between 3392
  and 3393); `survey:highways` 0.5 lone jogs a km with the honest count, 27 links, 73.7 km. Eight station paths
  at his spots read back by `~/.cache/cityworld-roads710/tools/fb5/pathcheck.py <log> <region>`: every column
  laid at its planned height, biggest step as laid 0 or 1, headroom everywhere, none on asphalt; the farm
  track's 5 verge cells laid; the bridge-side path ends at a ground-level kerb two blocks before the parapet
  begins. The bridge at chunks -29,87: piers brick from the bed, mossy to y 65 only, the abutment brick with a
  buttress every 5, smooth stone only in the road's surface row. Port:
  `~/.cache/cityworld-roads710/tools/fb5/port-fb5.py <checkout>` (after `fb4/port-fb4.py`); chunk lists beside it.
  **Deployed `DEPLOYED-roads710-rail-wip15`** (CityWork-ReForged, 17:46; built in the side copy). **Master's
  self-test on this code: PASS** (18:11; failures 0, plans unchanged c4b95b7c / 5be00684 / fd6df8c0,
  `highways.taut`, `highways.check` and `railways.check` as before, no `populateLots FAILED`); all eleven other
  lines compile with the port, their self-tests NOT run.
  NOT done: nothing seen in a client; no self-test check of a path's grade or its ends; a path may be a long
  plank walk over open water where land was a little further round (3208,1071: 51 planks).
- **7.10 + 710b ON EVERY LINE, self-tests (final states, 2026-12-17 03:30 to 06:40):** master PASS (also with
  rail); mc1.20.1, mc1.20.1-fabric PASS before and after 710b; mc26.1, mc26.2, mc26.3, mc1.21.11-fabric,
  mc26.1-fabric, mc26.2-fabric, mc26.3-fabric PASS with 710b; mc1.21.1 (05:52) and fabric-1.21.1 (06:23) PASS
  before and after 710b: **all twelve PASS on the final 7.10 code.** Every report:
  plans unchanged (c4b95b7c / 5be00684 / fd6df8c0; the 1.21.1 lines f29cd995 / 5be00684 / fa29df71), `roads.kinds`
  18, `highways.taut` 200 bands 0 outside, `roads.highways` 667 of 2000, failures 0. Rail is NOT on these lines.
- **Not done:** commits (he has not said), car parks/driveways/highway surfaces still ask the world's one road
  (`RoadLot.cityPavement`), the Cyberpunk preset still stamps 75, 7.10 onwards.

**▶ Resume here (2026-12-16, morning): v7.7.1 IS RELEASED, with CityWorld's FIRST FABRIC JARS (owner: "get 7.7.1 out -
and include fabric"). Twelve jars: GitHub release v7.7.1 (tag at master `d4c467cc`), CurseForge 10345238–10345250
(run 49680889698: Fabric = 7499, Forge = 7498, Fabric API a required relation), CI 49672245442 green on all twelve at
the release heads, scan 0/0/0 on all twelve after positives (the scan now knows halt()'s intermediary names
`method_3747` / `method_73822`), wiki pushed (+7), announcer 49680987070, WEBSITE.md noted, fleet on the release jars
(1.21.11 stamped `DEPLOYED-v7.7.1`, the other lines by sha: their fixes came after the bump). Heads: master `971b1f2a`
(docs after the tag), 1.20.1 `9c6baa23`, 1.20.1-fabric `422c020a`, 1.21.1 `4a5f75ed`, fabric-1.21.1 `0a8f9e1f`,
1.21.11-fabric `62c83e13`, 26.1 `b256158f`, 26.1-fabric `3b786565`, 26.2 `adf058a2`, 26.2-fabric `ab111386`, 26.3
`46628399`, 26.3-fabric `b16fc8ec`. Found in the owner's last testing and fixed IN 7.7.1: (1) **26.3 statues were empty
plinths** (SkinStatues wrote `{Name}`, 26.3 reads `{id}` and does not upgrade a current-version template: now
`NbtUtils.writeBlockState`; the self-test's statue check never decodes the template, which is why it passed: worth a
check); (2) **a new world stuck at "Preparing spawn area: 16%" with Lithostitched + C2ME** (CME in Lithostitched's
`VillagerType.byBiome` cache from our shop workers on parallel workers: `SpawnProvider.VILLAGER_TYPES` lock, every
line; NOT reproduced on a server in two tries, the owner's stuck worlds load with it); (3) CI's 1.20.1 Forge compile
"variable o is already defined in constructor <anonymous>" (not reproducible here even on CI's JDK): the data-map
loader is a named class there. Local self-tests on the final code: ALL TWELVE PASS, plans unchanged (master's first
run died on the watchdog in `checkAncientCityDepth` under load, not the lock; alone it passed). **The four add-ons released as 1.1.0
the same night** (owner: "yeah do the 4 add-ons"; Fabric in each jar): tags `<addon>-1.1.0` at `28da0c3e`, CurseForge
Neutral Palette 10351082, All Vanilla Structures 10351083, Biome Palettes 10351085, LootLinker 10351087 (each Forge +
NeoForge + Fabric), announced; measured on Fabric 26.3 and 1.20.1 against a control. The owner pasted all five
CurseForge descriptions (2026-12-16). **NOTHING IS OPEN: every repo and branch is committed and pushed. NEXT (owner):
ROADS** (issue #16 + his own asks: memory `cityworld-roads-by-district-next`), then the warped-forest-with-BoP fix.
From now on a change goes to TWELVE lines (six NeoForge/Forge + six Fabric; per-line dialect in memory
`cityworld-fabric-port`), and a Fabric client change is gated by `scripts/mixin_targets_check.py` on every line.

**▶ Resume here (2026-12-14, afternoon): Fabric on ALL SIX lines (owner: "port it to all the key versions ... 1.20.1
1.21.1 1.21.11 26.1.2 26.2 and 26.3"; "start with 1.21.11 and add the mod menu bits"). Committed LOCALLY, NOT pushed;
nothing half done.** Branches + worktrees `../CityWorld-ReForged-worktrees/mc<v>-fabric`: `mc1.21.11-fabric`
`c5621306`, `mc26.1-fabric` `497d99c4`, `mc26.2-fabric` `e2cb8cac`, `mc26.3-fabric` `f5f14f95`, `mc1.20.1-fabric`
`195baeec`; `mc1.21.1-fabric` (pushed earlier) has two local commits more, `fc5fadde` (Mod Menu links) and `63afa33d`.
Master (local): CI matrix + deploy-fleet entries for each (`97eec380`, `cb63aa8e`, `7175ee17`, `73159bf4`; a Fabric
1.20 line builds on Java 21). **Self-tests PASS on every new line, plans c4b95b7c / fd6df8c0 / 5be00684** (248 checks;
1.20.1 238). Against the same version's NeoForge/Forge report the only differences are that checkout's dev mods,
decoration draws and water plants, EXCEPT two measured and explained: NeoForge 26.3 reads 13 fewer block entities over
identical blocks (Fabric 26.3 = the 1.21.11 lines; not looked into), and on 1.21.1/1.20.1 the mall readback counts 28
more item frames on Fabric, but the SAVED worlds agree (1.20.1: 494 vs 492 frames, 276 paintings each, no doubles): the
live readback's entity timing. Per-line dialect: memory `cityworld-fabric-port`. 1.20.1 needed its own
`RegistryDataLoaderMixin` (Fabric API 0.92 ignores `fabric:load_conditions` on worldgen files: the BoP override stopped
the server). **Production clients, ALL SIX lines, on Vivo (2026-12-14 evening; owner: "9-5 favour vivo"):** Customize
screen, the experimental warning skipped, F3's CityWorld lines, JourneyMap's minimap and full map with the city plan
(caption, landmarks); Mod Menu links on 1.21.1 and 1.21.11. **That found all three 26.x lines CRASHING AT START**
(the F3 mixin's `loadDefaultProfile` is 1.21.11-only; 26.2 moved `Minecraft.setScreen`/`screen` to `Gui`): fixed
`233e7f1d` (26.1), `879a5121` (26.2), `44cce44d` (26.3); the server self-test cannot see it (no client class loads).
**Gate for any Fabric change: `scripts/mixin_targets_check.py`** (master `9abd6a7f`) on every line, BAD 0. Shot
helper ported to every line (26.1 `782cd438`, 1.20.1 `4e5edd89`, 26.2/26.3 in the fix commits); recipe and launcher
in memory `cityworld-vivo-test-machine`. **Fabric instances (owner made them 2026-12-14):** `1.20.1 fabric`, `1.21.11 fabric`, `1.21.1Fabric`,
`26.1.2 - fabric` (a CurseForge instance cannot change version: it was made again on 26.1.2), `26.2 - fabric`,
`26.3 fabric`; deploy-fleet gives each its `-fabric` jar (it reads the loader), all on clean builds of the pushed heads
(`1.21.1Fabric` redeployed `63afa33d` once the game closed). **Test mod sets (2026-12-15 night):** each instance has
its line's Modrinth builds of the 1.21.1 set (no duplicate ids; Cobblemon, furniture mods and Alex's Caves have no
1.21.11/26.x build). **Production server probes with those sets, seed 8675309, 13x13: all six ours, FAILED 0**
(1.21.11 103 mods, 26.1.2 107, 26.2 107, 26.3 111, 1.20.1 138); Macaw's, BoP, FD, Decocraft, Yuushya (1.20.1, 26.3),
Cobblemon/Urban Decor/Valhelsia/Another/Handcrafted/Let's Do/Dusty (1.20.1) all place blocks. **⚠ FOUND: on 1.20.1
Terralith makes a CityWorld world VANILLA, on both loaders, released 7.7.0 included** (1.20.1's `WorldDimensions.bake`
takes a datapack `dimension/overworld.json` over the world type's; no error). Fixed on Fabric 1.20.1 `7359dec2`
(mixin `WorldDimensionsMixin`; control: a vanilla world with Terralith keeps Terralith). **Forge 1.20.1 fixed too** (owner: "fix the 1.20.1
forge"): `mc1.20.1` `84eb62fe`, the line's FIRST mixin (MDG legacyforge `mixin { add/config }`, Mixin 0.8.5 processor,
refmap `bake` -> `m_245300_`, `MixinConfigs` in the manifest); real Forge server: Terralith -> ours, control vanilla +
Terralith -> Terralith's; self-test PASS, plans unchanged. NOT pushed, NOT released (a 7.7.1 when he says).
Memory `cityworld-1201-datapack-dimension-wins`. ⚠ WSLg here hung in window
creation (2026-12-14 ~14:10): local clients only after he restarts it (`wsl --shutdown` ends this session); by day
clients go to Vivo anyway (memory `clients-vivo-by-day-local-overnight`). `wsl --shutdown` ends this session). Clients start muted (memory `test-clients-start-muted`).

**▶ Before that (2026-12-14, overnight): the Fabric 1.21.1 line, owner's order "customise first - then f3 and
journy map then testing in a "real" client ... get 1.21.1 as far as you can towards matching neoforge version ...
supports all the available mods on first release". All LOCAL commits on `mc1.21.1-fabric` (NOT pushed, not in CI);
nothing half done.** Heads: client/JM `7b9ea6ce`, tag removals `42bb2743`, permissions + production self-test
`c9db46e4`, TerraBlender End `283e97c2`, dev tools `540e1d59`.
- **Seen in a PRODUCTION client** (Loom's `ClientProductionRunTask`, `./gradlew prodClient [-PprodWorld=<save>]
  [-PprodMods=<dir>] [-PprodHeap=10G] [-PwithJourneyMap]`, run folder `prodrun/`, helper mod
  `devtools/shotmod-fabric` built by its own `remapJar`): the Customize screen (mixin on
  `WorldCreationUiState.getPresetEditor`), Done -> Create makes a world, the experimental warning skipped (mixin on
  `Minecraft.setScreen`), F3's CityWorld lines (mixin on `DebugScreenOverlay.getGameInformation`), JourneyMap's
  full-screen map with the city plan and the hover caption (entrypoints `journeymap` / `journeymap_server`). With all
  41 Fabric mods (133 with libraries) too: Customize, create, F3, the minimap, buildings drawn (needs 10 GB; 6 ran out).
- **Self-test PASS on `540e1d59`** with Cobblemon, Farmer's Delight Refabricated and Yuushya in `run/devmods`: **plans
  fa29df71 / 5be00684 / f29cd995 = NeoForge 1.21.1's exactly** (same lot counts, 53 Poké Centres). `runSelfTest` on
  this branch is a PRODUCTION server (Cobblemon names an intermediary class, `class_4048`, and cannot run on the dev
  classpath; Fabric Loader's own remap of `run/mods` dies on its set); `runSelfTestDev` is the old dev run; dev mods go
  in `run/devmods`, never `run/mods`. Every other report difference traces to mods NeoForge's dev set has and Fabric
  lacks (Immersive Vehicles, Railcraft, Slash Rails, LootLinker), or to Cobblemon's Fabric build adding its fossils to
  a cave biome, EXCEPT a melon field, 2 Cobblemon berry block entities and orchard/flower counts in the readback
  (decoration draws; plan identical; cause NOT measured: tag order from a different datapack order is a guess).
- **Production server probe, all 41 mods** (`./gradlew prodServer -PprodMods=<dir> -PprodJvmArgs="-D..."`, folder
  `prodserver/`, seed 8675309): our generator, `FAILED` 0, every content mod places blocks (13x13: Alex's Caves
  1.39M, Yuushya 88k, Urban Decor 54k, Macaw's BoP 22k, Macaw's furniture 2.9k, Decocraft 1.6k, Unusual 1.0k,
  Valhelsia 849, Cobblemon 819, CobbleFurnies 763, Another 688, Handcrafted 679, Let's Do 564, Dusty 539, FD 288,
  Lootr 114...); BoP overworld, Nether (4 biomes) and End (3) biomes on our land. The ERROR lines are Urban Decor's and
  Yuushya's own recipes/advancements.
- **Fixed on the way:** (1) tag `remove` lists: Fabric API reads only `fabric:remove` AND files it under the wrong
  tag for a tag in a folder (`tags/block/build/planks.json` -> `planks`; 0.116.19 is the last for 1.21.1): mixin
  `TagLoaderMixin` reads ours with the real id into Fabric's own machinery (measured: oak out of `build/planks`, seen
  by a tag including it). (2) **`getMethod("<Minecraft name>")` breaks in production** (intermediary names):
  `TerraBlenderBridge.endBiomes` lost every BoP End biome (13 NoSuchMethodException a start); a typed call now.
  The NeoForge lines run Mojang names in production, so only 1.20.1 (SRG) shares this trap. (3) permissions on
  lucko's `fabric-permissions-api` 0.3.1, inside our jar (`include`), same nodes and defaults.
- **Build:** Loom **1.17.21** (FLK 1.14.4 is built with 1.17.20; Loom 1.18+ needs Gradle on Java 25), wrapper
  **Gradle 9.9.4** (this branch only).
- **`cityworld:linked_table` on Fabric (2026-12-14, owner: LootLinker "one of the more used"):** the Fabric branch's
  `Support/LinkedTableLoot` reads the same files and the same `neoforge/loot_modifiers/global_loot_modifiers.json`
  list itself (reload listener), and every `cityworld:` table gets one pool more (`LootTableEvents.MODIFY`) whose
  entry `cityworld:linked_tables` rolls that table's links when rolled. The LootLinker jar has a `fabric.mod.json`
  now (same jar; `build.sh` checks the three versions agree; still 1.0.0: bump to 1.1.0 at release), and
  `curseforge-upload-addon.sh` tags Fabric when a jar has one. Self-test with LootLinker in `run/devmods`: 25 links,
  Farmer's Delight 662 / Cobblemon 125 through a link (NeoForge 1.21.1: 662 / 125), LootLinker extras mine 317,
  vault_floor3 351, shop_butcher 153 (NeoForge 320 / 348 / 153). A link without `targets` reaches only CityWorld's
  tables on Fabric. **The other three add-ons too** (owner: "the full set of datapacks launches"): Neutral Palette,
  All Vanilla Structures, Biome Palettes have a `fabric.mod.json` (pure data: tags, a data map, a datapack registry;
  nothing else needed). Measured on a Fabric production server, seed 8675309, 13x13, each alone against a control:
  Neutral Palette copper 5,964 -> 0, coloured wool 3,318 -> 0, concrete 3,868 -> 0, iron 8 -> 0 (266 amethyst left are
  a geode at y -7, same in the control); All Vanilla Structures 16 -> 17 sets placed (mineshafts); Biome Palettes
  151,630 blocks changed, mud brick 352 -> 36,365. **All four add-ons are still 1.0.0: release them as 1.1.0** (the
  released 1.0.0 jars have no Fabric file). **Still left out on Fabric:** the Terrarium spawn hook (no Terrarium on Fabric). Slash Rails and
  Refurbished Furniture (CurseForge-only, the owner fetched them) work: subway 32 of 32 rails smoothed, 386
  Refurbished blocks in 13x13. **Fabric 1.21.1 builds do not exist for:** Doomsday
  Decoration, Cluttered, Create: Interiors, Whimsy Deco, WoodDye, Pam's, Immersive Vehicles, Railcraft, Mekanism,
  Cataclysm, Fantasy's Furniture, UCM, Modern Life; **CurseForge-only (I could not fetch them):** Slash Rails' Fabric
  build, Refurbished Furniture.
- **Found, not Fabric's, NOT changed (released behaviour, his call):** with BoP installed, seed 8675309's ruined
  Nether has NO warped forest: 7.7's `VANILLA_SHARES` gives warped an offset of -0.131, and a modded biome's point
  (random per seed) near warped's corner takes the rest. Same code on every loader.
- **2026-12-14 (owner: "get this pushed and on ci and work on the upload scripts"):** branch PUSHED, in the CI matrix
  (`selftest.yml`: report `1.21.1-fabric.json`, cache keyed on Loom + Fabric API); the publish scripts read a loader
  suffix off the jar (`+mc1.21.1-fabric` -> Fabric, Fabric API a required dependency on CurseForge (slug
  `fabric-api`) and Modrinth (`P7dR8mSH`), "(Fabric)" in the CurseForge display name; an unknown suffix stops the
  upload). Dry-run with a fake curl: Modrinth whole, CurseForge's parsing lines (no jq here). Owner's next: finish
  Fabric, then the warped-forest-with-BoP fix.
- **Not done:** the fabric.mod.json `custom` Customize presets for add-ons (read, never tried with an add-on), the
  Platform seam into the six NeoForge lines, a vanilla client joining a Fabric server (untested).

**▶ Resume here (2026-12-13, evening): v7.7.0 IS RELEASED. Everything is committed and pushed but the Fabric spike
(local branch `mc1.21.1-fabric`, deliberately). Nothing is half done.**
- **CityWorld 7.7.0** (zones, the settlement spill + `cities.settledLargest` + Terrarium rivers, issue #15): bumps master
  `60a22443` (+ docs `ba47ea4d`, the tag), 1.21.1 `7f5f16d4`, 1.20.1 `c520bd66`, 26.1 `eb4cc4de`, 26.2 `a9448355`, 26.3
  `fa65c500`; GitHub release v7.7.0 (six jars, `--latest`); CurseForge 10285019–10285024 (run 49149783417); CI
  49147028060 green on the bump heads; six self-tests PASS on the bump commits (250/250/239/250/272/249, plans
  unchanged); scan 0/0/0 after the positive (1/1); 1.20.1 SRG present; fleet `DEPLOYED-v7.7.0` on 12; wiki +124;
  announcer 49149924466 green; WEBSITE.md noted. **The owner pastes** CURSEFORGE.md (7.7.0 headline) and posts the
  issue #15 reply (draft given in the session; not posted).
- **Issue #15** (endermen piling up holding mushrooms in a warped forest): measured on a real NeoForge 21.1.268 server
  with 7.6.0: an enderman picks a mushroom up and puts it down (6 s, held 47 s, again 25 s later), and its saved
  `PersistenceRequired` read 0b at all 90 readings (the reporter's "=1" is not ours or vanilla's). The cause is
  vanilla (a carrier never despawns and is not counted in the mob cap) fed by our farms. Fixed: Nether farms grow
  nether wart, not mushroom beds (`FarmLot.setNetherCrop` remaps after the draw), no mushrooms in Nether growth;
  **their wart had never grown** (`applyBiomeGround` counted soul-sand beds as Nether ground and cleared them:
  `FarmLot.wantsBiomeGround`); and the ruined Nether's biomes take vanilla's shares in `made_with` 77 worlds
  (`CityWorldNetherBiomeSource.VANILLA_SHARES`, offsets off the squared distance: warped 19.5% -> 7.3%, vanilla 6.6%).
  25x25 Nether chunks: 92 farm mushrooms + 0 wart before, 127 wart after.
- **Fabric line** (SUPERSEDED by the 2026-12-14 block above; its "left out" list is stale) (owner: "start the fabric run"; then "go with branches, carry on with the self-test port"): worktree
  `../CityWorld-ReForged-worktrees/fabric-1.21.1` (the folder kept its spike name: Windows held it open), LOCAL branch
  **`mc1.21.1-fabric`** (was `spike/fabric-1.21.1`; off mc1.21.1, NOT pushed): spike `a5219c59`, self-test `ff608409`,
  report name `25acf8fa`. **The self-test runs and PASSES on Fabric** (`scripts/selftest-one.sh <worktree> jdk21
  <port>`, report `build/selftest/1.21.1-fabric.json`; 248 checks, the plans fd6df8c0 / 5be00684 / c4b95b7c = the five
  NeoForge lines without Cobblemon). Against NeoForge 1.21.1's report every difference is that line's `run/mods`
  (Cobblemon, Farmer's Delight, Railcraft, Slash Rails, Yuushya, furniture); Fabric's `run/mods` is empty. On Fabric
  the harness starts on `SERVER_STARTED`, the rail watch is `ServerChunkEvents.CHUNK_LOAD`, the jockey check reads
  its 4000 tries off the zombie (no FinalizeSpawnEvent there, so the world's own spawns are not watched), and the
  permission and linked_table checks only record that neither is on Fabric yet. Loom **1.15.5** (1.20 needs Gradle 9.9; we are on
  9.2.1), Mojang mappings, Fabric API 0.116.19, loader 0.20.1. About 510 of 529 files compile unchanged; the seam is
  `platform/Platform` (isModLoaded, server, configDir, modName) and `platform/DataMap` (our own loader for the
  NeoForge data map files: ids, `replace`, `neoforge:conditions`; its class must be loaded in `onInitialize` or the
  first reload finds no maps). `fabric:load_conditions` beside `neoforge:conditions` in the five files with a
  top-level one (without it BoP's feature override fails the whole registry load). A dev server on seed 8675309 makes
  a CityWorld world: our generator, 13x13 chunks, 253 block kinds, ERROR/FAILED 0. Left out: client (Customize needs
  a mixin for the preset editor), JourneyMap, network, self-test, linked_table (LootTableEvents), Transfer API,
  permissions API, the Terrarium spawn (mixin). Run it with the scratchpad's `fabric-run.sh` pattern (rm the old
  latest.log first, or the wait loop reads the last run's "PROBE complete"). **Open, his call:** own repo vs branches
  (my advice: same repo, Fabric branches, 1.21.1 first, Platform seam into the six NeoForge lines first). Research
  (2026-12-13): Fabric leads on Modrinth on every version from 1.21.4; 1.21.1 is NeoForge's one lead; the prize is
  Cobblemon on 1.21.1 (27.4M Fabric vs 2.85M NeoForge downloads). Lost on Fabric 1.21.1: Whimsy Deco, Fantasy's
  Furniture, Pam's, Cataclysm, Dungeon Crawl, Battle Towers, Mekanism, Railcraft, Choo Choo, IV, UCM, Modern Life,
  WoodDye, and Create/Interiors/Cluttered (not on 1.21.1).

**Before that (2026-12-13, night): 7.7 = zones + the settlement spill + Terrarium rivers, all six lines, committed
locally, NOT pushed, NOT released (version still 7.6.0). Nothing is half done.**
- **Spill** (owner: "ok settlement spill next"): a settlement map's city reaches over its `spacing` cell (`CitySites`
  `spill`, rings, `couldMeet`; worlds stamped `made_with` 77, `MADE_WITH_SPILL`). Master `7e1fb2cc` + docs `9ce39241`.
  Then (owner, after the zoom-12 London map: "remove the district cap and let terrariums rivers through"): master
  `0e931b4e` + docs `fdd8a5c0`: **`cities.settledLargest`** (default 16, Customize "Biggest real city"; Cities' codec
  is at sixteen fields, so `lots` + `settledLargest` ride in a nested `Tail`) and **Terrarium's rivers as river
  ground** (`TerrariumBridge.riversOf` = its `WaterBodyKind.RIVER`, `CitySites.withInlandRivers`; the water poured by
  `pourRiver` in the city AND its blend ring, because Terrarium's own refill runs at the end of the carvers, which a
  city's whole patch skips on the Earth). Lines, spill then cap: 1.21.1 `6c5b233b` `a9b9471d`, 1.20.1 `45f52b20`
  `c1fcb06a`, 26.1 `2f9a3460` `faafbfa3`, 26.2 `bc8c8910` `fb5f6f08`, 26.3 `c8b6af86` `8d8ef236` (on 1.21.1/1.20.1
  `pourRiver`'s `setBlockState` takes `, false`). **Self-tests all six PASS** on the cap code (2026-12-13 00:24 to
  01:42; 250/250/239/250/272/249 checks, plans unchanged, `cities.spill` the same on every line). Measured on the
  Earth (seed 1234, zoom 12, spacing 1024, 9x9 cells round London): London 16 across (was 4, then 8), 877 river
  chunks, 0 pairs sharing ground, the Thames continuous through the city and out through the ring with bridges,
  `FAILED` 0. Terrarium's LAKES in a city's ring are water already (its fill stage makes them; measured 2026-12-13: 224 lake
  columns in four stretches of London's ring, none dry). **Not done:** the Cyberpunk mod's
  preset still stamps 75 (no spill there until it moves).
- **Screenshot rig** (owner: Biome Palettes has no pictures on CurseForge): master `5e80e9ee`, `devtools/shotrig`
  (README) + probe `-Dcityworld.probe=survey:themes`. Pictures: ten themes, one each, and six with/without pairs in
  `devtools/shotrig/run/for-curseforge/` (git-ignored, on disk). He uploads them.
- **Modrinth, one last try** (owner): the six 7.6.0 release jars re-packed with the mod list's images from the
  wordmark only, uploaded as Modrinth versions (run 49040858149); he resubmits on the website. Memory
  `modrinth-rejected-ai-policy` has the no-release upload recipe. Nothing in the repo changed for it.
- **Fleet: 12 instances on these builds** (`DEPLOYED-5e80e9ee` on the five 1.21.11, `a9b9471d` 1.21.1 x2, `c1fcb06a`
  1.20.1, `faafbfa3` 26.1.2, `fb5f6f08` 26.2 x3, `8d8ef236` 26.3).

**Before that (2026-12-12, afternoon): ZONES are being built for 7.7 (not released, NOT pushed). Then the
settlement spill (owner: "do zones first - then the spill can be next").** Memory `cityworld-ruin-zones-idea` has
his words and the design.
- **What it is.** A CurseForge comment asked for "a map layout that combines destroyed, normal, and uninhabited
  areas". Built as **zones**: a zone kind is a datapack file `data/<ns>/cityworld/zone/<name>.json` =
  `{state?, look?, weight?}` (`worldgen/ZoneKinds`; the built-ins `cityworld:standing|abandoned|ruined` are in
  code). `state`: standing (as built), abandoned (as built, overgrown, nobody home), ruined (decay, overgrowth, the
  Apocalypse dressing), or unset = the world's own. **`look` is the same name as `world.look`**, so every
  look-keyed surface (palettes, pools, building kinds, rooms, spawns, shops, wraps, schematics) targets a zone
  with no new format: the owner's ask ("an Avatar theme could zone each vanilla city as earth/fire/water ... let
  all the datapacks for palettes ... target a zone. And let them make new zone declarations").
- **Settings:** top-level `zones: {mix: {id: weight}, size, by}`. `mix` unset = every installed zone with a
  `weight` (none without a pack: the world is unchanged), `{}` = off. `by`: `area` (Voronoi patches of whole
  platmaps, `size` districts across), `city` (vanilla land: a city's cell is one zone, the wild between is
  none), `auto`. Plus `decay.vaults` and `decay.hiddenSpawners`, `Optional<Boolean>`, unset = as the style has it
  (`CityWorldGenerator.hasVaults()`, `hidesSpawners()`). Customize rows under "Decay and light": Zones, Zone size,
  Zones follow, Vaults, Cellar spawners. F3 names the zone. Probe `-Dcityworld.probe=survey:zones`
  (`probe.cells`, `probe.at`, `probe.districts`).
- **How:** the zone rides on a thread-local (`CityWorldGenerator.HERE`, a `Dealt(id, state, look)`) that
  `PlatMap` sets while a platmap is PLANNED (its constructor) and while each chunk is drawn, BEFORE
  `MaterialTags.enterLook`. `isApocalypseStyle()`, `styleHere()`, `decaysBuildings()`, `decaysRoads()`,
  `lookHere()` (behind `Palettes.lookOf`) answer by it; `kindAt` / `zoneAt` by chunk; `knownKindAt` for the
  render thread (finding a city judges its cell: never from F3). A ruined zone of a non-Apocalypse world takes
  the Apocalypse's decay numbers and no burning rubble where the world left the setting at its default (owner:
  "the fires can be out for zones"). Nobody is spawned in an abandoned zone (`SpawnProvider.spawnEntity`).
- **⚠ The top-level settings codec is at sixteen fields**: `zones` rides in the `Tail` group with `roads` and
  `addons` (still flat in the JSON). `Features` is at sixteen too, which is why the two switches are in `decay`.
- **Seen (1.21.11 dev server, seed 8675309):** against the same area with zones off, an abandoned high-rise
  district 12,215 overgrowth blocks against 1,325 and no decay; ruined districts 26 spawners against 1; a
  standing district the same in a Modern and an Apocalypse world. A test pack with two looks: red nether brick
  walls 0 -> 5,431 in the "fire" districts and none outside. Vanilla land: each city one zone on the survey map;
  a fire city (489 sections with its bricks) and a ruined one (92 spawners, moss, vines, no fire). A zoned
  Modern world finds and draws a vault (chunk 1,-49). `FAILED` 0 throughout.
- **State (2026-12-12 16:40): committed on all six lines, NOT pushed** (he has not asked). Master `52ffc5b2`
  (first spike) + `1c8488d8` (named kinds, by city, vaults) + `97af15fd` (docs: CHANGELOG `7.7.0 (unreleased)`,
  CURSEFORGE-CONFIGURATION `zones`, PALETTES "Zones: a look by place", EXAMPLES 24); one commit a line: 1.21.1
  `0f6e9207`, 1.20.1 `94a964d2`, 26.1 `c999ff6c`, 26.2 `fb6dc68a`, 26.3 `6c0af118`. The lines took it by
  `git apply -3` of master's diff, then the line's dialect: `ZoneKinds.java` (`ResourceLocation`,
  `registryOrThrow`, `.location()` on 1.20.1 and 1.21.1), `displayer.accept` in the F3 entry there, and
  `event.worldRegistry` on 26.3. **Self-tests: all six PASS** (15:35 to 16:35; 249 checks on 1.21.11, 1.21.1 and
  26.1.2, 238 on 1.20.1, 271 on 26.2, 248 on 26.3; plans unchanged fd6df8c0 / 5be00684 / c4b95b7c, 1.21.1 its own
  fa29df71 / f29cd995; the zone tally the same on every line). **Fleet: 12 instances on these builds**
  (`DEPLOYED-<the sha above>`; the jars are still named 7.6.0). A test pack for him (fire, water and earth zones
  that change wall blocks) is `cityworld-zones-test-elements.zip` in the `CityWork-ReForged` instance folder.
  ⚠ A world made with the first spike build kept its zones under `decay.zones`, which nothing reads now.
- **Not done:** a zone condition of its own in spawn/room files (they go by look and style); the Customize
  screen cannot list a pack's zones (its row offers Default, Off and mixes of the built-in three); zones on the
  ruined Nether twin and the End not looked at; version still 7.6.0.

**Before that (2026-12-12): v7.6.0 IS RELEASED (the furniture update), and CityWorld: Cyberpunk 1.0.1 with it.
Everything is committed and pushed; nothing is half done.** Owner, 2026-12-11 late, after a decayed, overgrown
cyberpunk cities-apart world on 26.3: "time to get this out the door ... the cyberpunk bump to 1.0.1 for its little
fix as well".
- **CityWorld 7.6.0**: bumps master `62368226`, 1.21.1 `b83aa478`, 1.20.1 `c1beec5c`, 26.1 `b8780470`, 26.2
  `3e6091cb`, 26.3 `f3e227f3`; tag `v7.6.0` at `62368226`; GitHub release (six jars, `--latest`); CurseForge
  10233200–10233207 (run 48912118969); CI 48908701958 green on the bump heads; six self-tests PASS on the final
  code (2026-12-11 23:02 to 12-12 00:44, the shift fix in; plans unchanged, `--compare` five-way with 1.21.1 its
  own); scan 0/0/0 on all six after a fresh positive (1/1); 1.20.1 SRG 958; fleet `DEPLOYED-v7.6.0` on 12; wiki
  pushed (+154: Building-Palettes, Configuring-CityWorld, Loot-Tables); announcer run 48912342080 green;
  WEBSITE.md noted. Docs commit `550fa3ff` (CHANGELOG date, CURSEFORGE.md "New in 7.6.0", the 7.2.0 headline
  dropped to keep four).
- **CityWorld: Cyberpunk 1.0.1**: the preset's `made_with` 74 -> 75 (highways meet real water, tubes on the sea
  bed) and the toml's CityWorld range `[7.5,)`: main `53f4d6bd`, mc1.20.1 `7f156112`, mc1.21.1 `bfcd0a08`,
  mc26.1 `05ff82fb`, mc26.2 `062c2ffa`, mc26.3 `61037503`; tag `v1.0.1` at `53f4d6bd`; GitHub release (six jars);
  CurseForge project 1859853 files 10233582–10233587 (run 48915118767); announced. Gate: a fresh cyberpunk world
  on a real server on every line (13x13, seed 8675309; 1.21.1 with the 7.6.0 jar, the others with that line's
  build of the same code): our generator, `FAILED` 0, ERROR 0, the world stamped 75; scan 0/0/0. In the seven
  instances that had 1.0.0. ⚠ Its `mc1.21.1` worktree has NO `tools` symlink (give `JAVA_HOME` from this
  checkout) and 17,544 resource files (14,082 block models): `processResources` there takes about 20 minutes on
  this disk and prints nothing, it is not hung. ⚠ A Cyberpunk jar built before its commit says
  `Build-Commit: <sha>-dirty`: commit, then build with `--no-configuration-cache`.
- **The owner pastes** `CURSEFORGE.md` (7.6.0 headline) into CityWorld's page and the mod's `CURSEFORGE.md`
  ("Needs CityWorld ReForged 7.5 or newer") into project 1859853, and posts the issue #13 reply (a draft was
  given to him in the session's last report).
- **Asked at release, not started (owner, 2026-12-11): a Fabric port.** My answer: 46 of 528 Java files touch
  NeoForge (130 references, about 35 classes, no mixins); do it ourselves on Fabric API in a
  common/neoforge/fabric layout, no Architectury; the real work is data maps, tag `remove` lists and
  `neoforge:conditions` (no vanilla twin), restructuring six branches at once, and a doubled test matrix;
  spike first on 1.21.1 behind a platform seam. No decision from him yet.
- **Still open, his call:** mc26.3's `neo_version` is 26.3.0.58-beta (the jar runs on 26.3.0.119, self-test PASS
  against it); the four packs' `lowcodefml` deprecation WARN; a 26.4 port.

**The 7.6 record (2026-12-10 to 12-11): the furniture update as it was built and play-tested** (written while it
was committed locally and not pushed: "NOT pushed" below is how it stood then).
Owner: a big "furniture compatibility" update before the other to-dos (issue #13 and CurseForge comments): thirteen
mods, most of them 1.20.1/1.21.1 only. Another Furniture, CobbleFurnies, Unusual Furniture, Handcrafted, Urban Decor,
Whimsy Deco, Doomsday Decoration, Cluttered, Decocraft, Create: Interiors, Valhelsia Furniture, Dusty Decorations,
[Let's Do] Furniture. Memory `cityworld-furniture-compat-update` has the scope, the traps and the lines each is on.
- **How it is made:** one table a mod in `scripts/furniture_mods/<mod>.py`, written by
  `scripts/gen_mod_furniture.py --jars <folder> --root <checkout> --version <mc>` (`--report` to look and write
  nothing; **⚠ without `--root` it writes into the script's own checkout, master**: run from a worktree with master's
  script it put 1.21.1's Doomsday data into master on 2026-12-11, undone by hand; always `--root "$PWD"`) into tags,
  furniture-map entries, spawn files and room files. **Each line's data is made from that line's
  jars**, which are in each checkout's git-ignored `run/mods-aside/furniture/` (libraries too). PALETTES.md has the
  table of mods and what a pack maker needs; CHANGELOG has `7.6.0 (unreleased)`; CURSEFORGE.md has the rows.
- **Java (master, and applied to the five worktrees BY PATCH, not cherry-pick):** a layout cell's `turn`
  (`CityWorldDataMaps.Part`, `SupportBlocks.partOf`), `fittings/block_car_wreck` for a ruined car park
  (`ParkingLot.blockCar`), a lounge takes couches up to three wide (`Furniture.living`), a spawn file's block stands
  dry and a `[facing=*]` piece of several cells is tried four ways (`Spawns`); and three things only the real
  servers found: `SupportBlocks.shapedByNeighbours` (Another Furniture 3 on 1.20.1 casts the level in `updateShape`:
  a Forge server died making its spawn), `compat/Block.setBlockData` drops the block-entity placeholder of a block
  that has no entity (1,816 "Tried to load a block entity" lines from Decocraft in one spawn area), and
  `SupportBlocks.joinWhenFinished` (a `reconnect` piece with one like it beside it goes on vanilla's
  post-processing list, so sofas whose mod answers nothing during generation join when the chunk first ticks).
  **⚠ That last method is `markPosForPostprocessing` up to 26.1 and `markPosForPostProcessing` on 26.2 and 26.3**:
  the two worktrees have the capital P, a cherry-pick of master's will not compile there until it is changed.
- **Committed 2026-12-10 (owner: "commit away"), NOT pushed** (he has not asked): master `259c84d8` (code,
  tables, generator), `b7cf6033` (Decocraft data for 1.21.11), `b67de316` (docs). The code commit picked into
  each line, then that line's own data: 1.20.1 `647a820c` + `383c0d65`, 1.21.1 `ab0c4382` + `7a0b0ecb`, 26.1
  `2505a1eb` + `f2b1dd99`, 26.2 `4268642b` + `6aa798bd`, 26.3 `75536480` + `cd8b2cf8` (the two 26.x picks amended
  for the capital P). Version is still 7.5.1 in `gradle.properties`: bump at release.
- **Deployed for his testing:** fleet `DEPLOYED-<the sha above>` on 12 instances. The mods themselves are NOT in
  his instances: each line's jars and libraries are in that checkout's `run/mods-aside/furniture/` (1.21.1 also
  needs `kotlinforforge` and `architectury`, which his `1.21.1` instance has, the first disabled). Best pair to
  test: `1.21.1` (all thirteen) and `1.20.1  Forge` (twelve, where the real-server bugs were).
- **Seen working:** every kind of piece of all thirteen on the 1.21.1 screenshot rig (fronts, multi-cell pieces,
  cars). **Real servers, twelve mods (Dusty cannot load on a 1.21.1 server), seed 8675309:** Forge 1.20.1
  (`scripts/forge120-probe.sh`, mod jars as ABSOLUTE paths) and NeoForge 1.21.1 (installed in the session
  scratchpad): no `FAILED`, no chunk errors, no block-entity warnings, every mod places 1,400 to 2,000 blocks;
  whole Doomsday cars in the car parks (chunks 0..6, -17..-11) and wrecks there in an Apocalypse world; Another
  Furniture's, CobbleFurnies' and Unusual Furniture's sofas joined, every pair. Dev probes: Decocraft on 1.21.11
  (5,329 blocks), Valhelsia on 26.1 (1,828), 26.2 (2,948, ALONE: with that worktree's 27 other mods Valhelsia
  Furniture fails to load 3 times of 3, its own load-order race) and 26.3 with CobbleFurnies on NeoForge
  26.3.0.64-beta (1,518 and 3,296).
- **Self-tests:** all six lines PASS on the final code (2026-12-10, 17:11 to 17:48), plans unchanged
  (fd6df8c0 / 5be00684 / c4b95b7c; 1.21.1 its own fa29df71 / f29cd995). ⚠ After the play-test round every checkout's `build/libs/cityworld-7.5.1+*.jar` is a TEST build of that round
  (Build-Commit = the line's sha below), not the released 7.5.1: fetch a release jar back with
  `gh release download v7.5.1 -R Sablednah/CityWorld-ReForged` before anything needs one.
- **Play-test round 1 (owner on the `1.21.1` instance, 2026-12-10 late), committed, NOT pushed:** master
  `5e5f42df` (code, tables, generator) + `cb03797f` (docs); picked into the lines as 1.20.1 `7b4bfc09` (+ data
  `b074fb38`), 1.21.1 `55b732f6` (+ data `4b684d36`), 26.1 `6b602259`, 26.2 `457820ba`, 26.3 `1ede8a62`. What it
  is: a wall shelf's topper faces the room; `decor/pelmet` (a top-strip curtain hangs in the window's top row
  only); the `build/*` whole-block pools drop non-opaque-cubes (`MaterialTags.load`, Cluttered's spools in
  `#minecraft:wool`) and the generator writes `remove` lists for them; sewing pieces to the draper's, gumball
  machines out of the any-trade `shop/wares`; Doomsday's partition desks as single / closed pair / closed three;
  spawn spots `window[:a-b]` and `door`; a multi-cell spawn piece needs whole ground under its foot and clears
  vanilla cover (`Spawns.footing`, `uncovered`: an Apocalypse road is strewn with moss carpet, and NO wreck found
  a place on one until it cleared it); Doomsday outdoors for Apocalypse (boards on windows and doors, blood,
  cracks, more remains and litter, odds raised: 62 spawn files). Probe, seed 8675309, 17x17, Apocalypse, 1.21.1
  with 19 furniture jars: no `FAILED`, 28 wrecks all on whole roadway, 14 boards (11 glass, 3 doors).
  **Instance `1.21.1 Doomsday`** (made for him: the `1.21.1` instance's own mods + Doomsday alone). **Open
  question put to him:** a per-piece `weight` in the furniture map (tags have no weights, so a piece in six
  colours is six times as likely). Self-tests of this round: see the session's last report.
- **Play-test rounds 2 and 3 (2026-12-10 late / 12-11 overnight), committed, NOT pushed:** master `d6361123`
  (code, tables, generator) + `bf41c4e6` (docs); the lines by PATCH: 1.20.1 `307fb18c` (+ data `d3f354c2`), 1.21.1
  `ae286180` (+ data `3e8495a1`), 26.1 `782c1881`, 26.2 `95ccb4d9`, 26.3 `4c6fc4b6`; then the lamp correction
  (only Doomsday's LIT lantern is a street lamp: the mod has each lamp lit and dead, and the name does not say
  which) master `56785112`, 1.20.1 `7077282b`, 1.21.1 `871a8ccd`, 26.1 `e398afef`, 26.2 `f1f0c1a2`, 26.3
  `a3521732`; then the last batch (armed street lamps on a pavement with `"lift": 4`, a checkpoint boom at
  `roadway:12-12`, motorcycles in six colours, parasols, rails, roof fans, the big generator on the roadway:
  a foot of more than three cells takes whole blocks only, `Spawns.footing`) master `cad81d38`, 1.20.1
  `f6418f2c`, 1.21.1 `5c2b7852`, 26.1 `6ded399a`, 26.2 `3c9260cd`, 26.3 `5934e37e`: these are the line heads.
  ⚠ **The machine restarted overnight (Windows update, about 01:20 on 12-11)**: the self-tests of this code were
  cut off and the session scratchpad was wiped (probe logs, check scripts, my model renderer, the Forge 1.20.1
  and NeoForge 1.21.1 test servers: `scripts/forge120-probe.sh` installs the first again). **Self-tests run
  again on the line heads, 2026-12-11 07:40 to 08:53: all six PASS, plans unchanged** (fd6df8c0 / 5be00684 /
  c4b95b7c; 1.21.1 its own fa29df71 / f29cd995). Fleet on the heads' builds (`1.21.1` and `1.21.1 Doomsday`
  `DEPLOYED-5c2b7852`, `1.20.1  Forge` `DEPLOYED-f6418f2c`; the others carry the round-three builds, whose code is
  the same). **Round 2** (his finds): the
  furniture map's `weight` (`MaterialTags.weighted`), `overgrowth.moss` + Customize row, `#cityworld:cover` (a
  spawn block stands through moss and clears it), a window is glass with wall over it (boards went on fences),
  rows on slab pavements, `pad` all round, the camera on walls, barriers whole; ten Doomsday rear halves are drawn
  white by the MOD (left out). **Round 3** (owner at bedtime: "overnight work out how to get as much doomsday into
  apocalypse as you can"; runs across roads, more remains, lights, speakers, shutters, a lab for vaults/offices,
  an "outbreak"): spawn spot **`roadway[:a-b]`** (a row runs kerb to kerb), spawn **`block` as `#tag`**, **room
  files for a vault** (`vault/lab|armoury|office|quarters|mess`: `RoomFiles.drawNamedRoom`, `VaultLot.fileRoom`,
  own rooms weigh 3), room **`chance`**, a garage door block without `part` is a flat panel, a lifted piece's
  footing is at its lowest cells. Doomsday is now 470 entries in 61 pools, 143 spawn files, 10 room files (497 of
  its 1,144 blocks). ⚠ **35 Doomsday blocks stand ONE CELL UP** (`RaisedBlockItem`: ambulance box, hummers,
  airdrop, vending machines, `wc`): `room` cell at up -1, spawn `"lift": 1`, room cell one up. ⚠ **A facade band is
  in blocks above the STREET and a town's pavement is one up**: `facade:3` is head height.
  **Probes (1.21.1, Apocalypse, seed 8675309, Doomsday alone, final data):** 17x17 at 0,0: generator line ours,
  `FAILED` 0, block-entity warnings 0, 161 spawn files and 14 room files loaded, 6,328 Doomsday blocks of 289
  kinds; sandbag walls 10 and 4 long ACROSS the street, a concrete line of 5, signs and horns on their poles,
  lanterns on poles, raised blocks over a held cell on a slab made whole. `find:VaultLot` (chunk 1,-49, radius 3):
  labs, armouries and server rooms in the vault, loot chests kept. A test probe with every ruin file at odds
  0.5 to 0.6 and no districts stood every kind but the park ones (no park there). Pictures of the pieces came
  from my own model renderer (scratchpad, not kept): NOT yet looked at on a client. Look for a vault with
  `-Dcityworld.probe=find:VaultLot`. A real Forge 1.20.1 server with the twelve mods (Apocalypse, before the last
  batch): `FAILED` 0, block-entity warnings 0, 148 spawn files, the same runs across the streets, 28 lit lanterns
  and 3 dead ones on their poles. The last batch on 1.21.1 with its odds raised: 54 armed lamps on four poles, 16
  booms each with five bars across the roadway, 25 parasols, 16 big generators on asphalt.
- **Play-test round 4 and after (2026-12-11, afternoon), committed, NOT pushed:** master `75167d84` (round 4 +
  the notes) + `72184496` (docs), `a06863ff` (cameras at `facade:6-8`), `a3e6715a` (trails, `doorstep`, the
  table's `fitouts`) + `dd03c8e4` (docs). The lines by PATCH, each with its data commit where it has Doomsday:
  Then the trail's gap (a trail begins beside the body's own block, through the `minecraft:light` cells it
  holds for its model: his screenshots) master `bad66aed` + `cf81503e` (docs).
  Then the BIOME LOOKUP fix (not furniture: his fresh spawn on `1.21.1` crawled, see ⚠ below) master `d6f7b2d0`
  + `84cccfd5` (CHANGELOG), the lines by `fixbiome.py`-style patch.
  Then Valhelsia's curtains as pelmets (table + each line's `decor/pelmet` tag, no Java: his 26.3 screenshot
  had a rail across the middle of the glass; real 26.3.0.119 server: 433 of 1,091 stacked before, 0 of 639
  after) master `f16bea6b`. ⚠ `gen_mod_furniture.py --only <mod>` moves that mod's entries to the END of the
  shared files (a 4,000-line reorder of `furniture.json`): when a change adds to one tag only, keep that file
  and `git checkout` the reordered ones after checking they are the same but for order.
  Then the VANILLA-LAND SHIFT fix (not furniture; in 7.4.0 to 7.5.1 on every line; owner on a cities-apart
  cyberpunk world on 26.3: "billboard truss have 1 block gap", kiosks, food trucks, fire escapes, bins floating
  on slab pavements) master `17ae97b4` + `f86746f0` (CHANGELOG, probe script). `SpawnStructures.stackUp` added
  `ShiftedRegion.shiftOf` to its spot AND placed into the ShiftedRegion (which is a `WorldGenRegion`, so the
  `instanceof` took it): every structure file stood `shift` blocks high; and `Spawns.place`'s slab checks read
  `lift == 0` from the city's shift, not the file's `lift`, so no slab was made whole on a shifted city. The
  local is `shift` now, the file's is `b.spawn().lift()`. ⚠ **`shift` is only for what is written straight
  into the ProtoChunk** (block-entity position, post-processing mark, entity NBT): anything through `chunk`
  or the region is raised already. Proof: his save (`New World (44)`: copy `level.dat` +
  `data/minecraft/world_gen_settings.dat`, `CITYWORLD_PROBE_WORLD=<that folder> scripts/neoforge-probe.sh`)
  on a real 26.3.0.119 server: truss feet over a block of air with 7.5.1 and the build before, on the roof
  after; standing pieces over a bottom slab 12 -> 0. He saw it right in new chunks. ⚠ 26.3 saves a block in
  its default state with NO properties: a slab without `type` is a BOTTOM slab (my detector read 0 until then).
  **Heads** 1.21.1 `81d3bce2`, 1.20.1 `2a6daaa3`, 26.1 `39a3fc13`, 26.2 `77d017c2`, 26.3 `4433a902`.
  **Round 4** (his finds): remains by pose (lying hold their cells; slumped only at a wall: spawn spot
  `wallfoot`, room piece `backed`; three on a rope: room `"at": "ceiling"`), footprints from the model
  (`scripts/model_bounds.py`; `Spawns.SLAB_FOOT` 9), desk calendar, a TV stand is one cell high, hospital beds head
  to the wall, suits on walls, and **CityWorld's hospitals draw from pools** (`furniture/hospital_bed`,
  `decor/ward`, `decor/lab_*`, `decor/sick_bay`: `HospitalLot`). **Notes** (he asked for the scientists' memos):
  `chests/notes`, twelve written books of our own, from `scripts/gen_style_loot.py` in each line's dialect (a
  book's pages are NBT JSON strings on 1.20.1, JSON strings in a component on 1.21.1, plain components from
  1.21.11), linked from `apocalypse/building`, `apocalypse/nightstand`, `vault_office`, `vault_quarters`;
  self-test `checkNotes` (`Loot.bookPages`/`bookTitle`, per line). **Then:** cameras four clear blocks up;
  **`trail`** on a spawn file and a room piece (`Spawns.Trail`: Blood 5 in a line from remains or a `doorstep`,
  Blood 6 its end, each turned to face back the way it came, whole blocks only: on a slab it would float);
  **Doomsday's pump on the three gas stations** (`schematic_fitout/doomsday_decoration/*`, ids sort before `iv_*`
  and `ucm_*`, so a vehicle mod's pump wins; ⚠ the 1.21.1 dev `run/mods` has Immersive Vehicles + three packs
  that need it: move all four aside to see Doomsday's pumps).
  **Probes (1.21.1, Apocalypse, seed 8675309, boosted):** round 4: `FAILED` 0, slumped 191 of 192 indoors and 62
  of 62 outdoors with a wall behind, hanging 173 of 177 under a ceiling, a hospital with 163 medical beds;
  trails: 1,074 in 17x17, none on a slab, the anomalies all decay (71 strips cut off, 26 ends alone); only 2
  door trails at odds 0.7 (outside doors on a whole block are rare: real odds set to 0.4); pumps 14 of 16 on the
  islands. Blood 6's direction is from the model file, NOT seen on a client.
  **Self-tests:** all six PASS with the biome lookup fix (2026-12-11 18:51 to 20:20; no failures, 12 notes on
  every line, no `populateLots FAILED`, plans unchanged fd6df8c0 / 5be00684 / c4b95b7c, 1.21.1 its own
  fa29df71 / f29cd995). The round on the heads above (shift fix) was started at 23:02 and was still running
  when this was written: read the session's last report, or run them again.
  **Deployed (whole fleet, 12 instances, on the heads):** `1.21.1` and `1.21.1 Doomsday` `DEPLOYED-81d3bce2`,
  `1.20.1  Forge` `DEPLOYED-2a6daaa3`, `26.1.2` `39a3fc13`, the three 26.2 `77d017c2`, `26.3` `4433a902`, the
  five 1.21.11 `f86746f0`. The owner on `1.21.1` Modern with the thirteen mods after the biome fix: "much
  better ... just the usual chunk lag as you fly - no lockups". He calls Doomsday done ("trails look good"),
  `1.21.1` Modern and 1.20.1 look good to him; he still means to play the newer lines "for real".
  **Real installed NeoForge servers, the built jars, his instances' loader versions (2026-12-11 evening,
  `scripts/neoforge-probe.sh`, seed 8675309, 13x13):** 1.21.11 on 21.11.45 + Decocraft (5,329 blocks of 132
  kinds), 26.1.2 on 26.1.2.95 and 26.2 on 26.2.0.72 + Valhelsia (2,948 of 63 each), 26.3 on 26.3.0.58-beta +
  Valhelsia (2,946), 26.3 on 26.3.0.64-beta + Valhelsia + CobbleFurnies (1,518 and 3,296 of 106): generator
  ours, `FAILED` 0, ERROR lines 0, block-entity warnings 0 on every one. ⚠ **CobbleFurnies 1.2.1 for 26.3 needs
  NeoForge 26.3.0.64-beta or above and his `26.3` instance is 26.3.0.58-beta**: it stops the game loading
  there. **He had me copy the mods in (2026-12-11 evening):** Decocraft into `CityWork-ReForged`, Valhelsia
  into `26.1.2`, `BoP+Cityworld` and `26.3`; he then moved `26.3` to **NeoForge 26.3.0.119** himself (in the
  app: the instance's stored loader record holds a CurseForge CDN id that cannot be derived, do not hand-edit
  it) and I added CobbleFurnies + Architectury + Athena there.
  **The collection on the newest 26.3 (26.3.0.119; non-beta builds begin at .76), owner: "make sure the
  cityworld collection works on the latest 26.3 releases":** a real server with CityWorld (released 7.5.1 and
  the 7.6 build), Compass 1.0.1, Cyberpunk 1.0.0, Zoo 1.0.0 and the four packs: clean, default and cyberpunk
  worlds; the mc26.3 self-test with `ORG_GRADLE_PROJECT_neo_version=26.3.0.119` PASS (245 checks, plans
  unchanged). `gradle.properties` there still says 26.3.0.58-beta: move it at release (my suggestion, not yet
  his call). The four packs' `modLoader="lowcodefml"` draws a deprecation WARN on .119 (still loads; the same
  jar serves the old lines, so not changed). 26.4 is in early beta (26.4.0.20-beta): no port asked for yet.
  ⚠ **Valhelsia Furniture 1.1.0 crashed his `26.3` instance twice at load** (its dependency on Valhelsia Core
  is `ordering = "NONE"` and mods are built in parallel: `ValhelsiaCore.INSTANCE` null). His instance's
  `config/fml.toml` now has `dependencyOverrides = {valhelsia_furniture = ["+valhelsia_core"]}` (backup
  beside it) and loaded with it. On a 25-mod server it failed 1 of 9 without and 0 of 9 with: too few to
  call proof.
  ⚠ **A generating worker PARKED under `ServerChunkCache.getChunk` is a real-level read from generation code.**
  `RealBlocks.getBiomeKey`/`getBiomeHolder`/`isSwampBiome`, the snow test and `Overgrowth.biomeLeaves` asked
  `sla.getLevel().getBiome(pos)`: from a worker that waits for the server thread, twice a column of
  `PlatLot.applyBiomeGround` (three dumps of his game, 2026-12-11; on every line since 2026-09-01). They read
  the region now (`sla.getBiome`): both asked at 40,000 columns, 0 disagreements; a 24x24 wide load on 1.21.1
  36.1/34.3 s against 43.1/46.3 s. A probe cannot show this class (its sweep runs FROM the server thread):
  time with master's `scripts/wideload.sh` by absolute path. ⚠ Two runs of the same code and seed on 1.21.1
  differ underground by 3,000 to 14,000 blocks in 17x17 (dripstone, stone varieties, cave clay and moss,
  ores; cause not looked into): a before/after world comparison needs two controls.
  ⚠ **"Locked up generating" after a compass teleport on 1.21.1 is not a hang** (memory
  `cityworld-1211-generation-one-chunk-at-a-time`): five dumps showed one busy worker of 21; our terrain step
  runs in line on the generation thread there. Not fixed; the owner: walking there it would be planned already.
- **Follow-ups not built:** pieces that join only as a player places them
  (Valhelsia desks and curtains, Let's Do sofas, Create: Interiors seats, Another Furniture curtains) stand single;
  floor-standing ATMs; Decocraft beds and baths.
- **The rig for looking:** `../CityWorld-Cyberpunk-worktrees/mc1.21.1/devtools/shotmod-1.21.1`, with the thirteen in
  its `run/mods`; run it with `-Pneo_version=21.1.268 -Pclient_heap=8G`.

**Before that (2026-12-10): ALL CLEAR. v7.5.1 is the latest release (7.5.0 + its loading-hang fix), with CityWorld:
Terrarium Compatibility 1.0.0 (public repo). Every repo and worktree is committed and pushed; the owner pasted both
CurseForge pages and answered issue #12 (left open for the reporter); fleet on `DEPLOYED-v7.5.1`. Nothing is half
done. Next batch, the owner's pick:** (1) settlement cities spill over their spacing cell (the next release's
headline, owner 2026-12-09); (2) optional Cyberpunk 1.0.1 (`made_with` 75 for tubes); (3) the standing to-dos under
"Open items" below. A player's comment on the **CurseForge page** (not issue #12: interiors "liminal", loot "always
bones") was answered there by the owner on 2026-12-10: Apocalypse's everyday tables are junk by design, finds are 1 in
13 of any container (`treasures.oddsOfFinds`), LootLinker, rooms as data — no code change asked. ⚠ CurseForge
comments drop a long reply silently (green "posted" flash, nothing appears): the full draft with two links vanished
twice, a three-paragraph plain-text one with a single link posted. Keep drafts for that page short.

**The 7.5 record (2026-12-09): v7.5.0 RELEASED, and CityWorld: Terrarium Compatibility 1.0.0 with it.**
- **CityWorld 7.5.0**: issue #12 (highways meet a terrain mod's real water level; glass tubes on the sea bed under
  the land tunnel's arch, `highways.underwater`, `made_with` 75), settlement maps (`api.CitySettlements`, real city
  and district names), add-on settings + Customize rows (`api.CustomizeRows`, settings `addons`), `api.LandPresets`,
  F3 city line, JourneyMap info line leads with the place (and follows the player again: it stuck on the last
  hovered chunk, and dropped requests were never re-asked). Bumps: master `6fe60a45`, 1.21.1 `ac78150f`, 1.20.1
  `c69386f1`, 26.1 `291421e9`, 26.2 `97ecce2e`, 26.3 `2d71816b`; tag `v7.5.0` at `6fe60a45`; GitHub release (six
  jars, `--latest`); CurseForge 10173340–10173347 (run 48404653312); CI 48396390347 green on the bump heads; scan
  0/0/0 on all six after a fresh positive (2/2), 1.20.1 SRG present; wiki pushed (+49: tubes, `addons`, stamp 75,
  MODDING section 11); announcer run 48405038124 green; WEBSITE.md noted. Fleet `DEPLOYED-v7.5.0` on 10;
  **CityWork-ReForged was SKIPPED (game open): it still runs `c53f7a5b`** (same code) — deploy when closed, and swap
  its add-on jar for the release one.
- **CityWorld: Terrarium Compatibility 1.0.0** (repo `../CityWorld-Terrarium`, `main` + worktree mc1.21.1): tag
  `v1.0.0` at `802d4a3`, GitHub release (two jars), CurseForge project 1862339 files 10173371/10173372. Repo made
  PUBLIC 2026-12-09 (owner); announced (release-announcer entry added; its picture is the owner's England-and-Wales
  map, `images/england-and-wales-on-the-map.jpg` — `screenshots/` is git-ignored there, for store uploads).
  ⚠ Never push to release-announcer while its run is going: its "save what was announced" push then fails (the
  posts still went out; `state/announced.json` was written by hand).
- **CI fix**: `scripts/selftest.sh` sets `max-tick-time=300000` (run 48032882418: 1.21.1's ancient-city check loaded a
  chunk on the server thread past vanilla's 60 s watchdog on a slow runner).
- **Not done, deliberately:** the Cyberpunk mod's preset stays `made_with` 74 (it gets 7.4's bridges, no tubes;
  moving it is a Cyberpunk 1.0.1 release). Owner pasted both CurseForge pages and replied on issue #12 (2026-12-10); the issue is left open for the reporter.
- **v7.5.1 RELEASED 2026-12-09/10** (the hang below): tag `v7.5.1` at master bump `82110250` (1.21.1 `372dafd0`,
  1.20.1 `60c440b2`, 26.1 `2b4f1ea0`, 26.2 `95162d14`, 26.3 `6ab5ba40`); CurseForge 10179367–10179373 (run
  48435519698); CI 48431298269 green on the bump heads; scan 0/0/0 after the positive; fleet `DEPLOYED-v7.5.1` on 11
  (CityWork-ReForged included); announced; wiki unchanged.
- **7.5.0 HANG, fixed in `41c6f1c4`, released as 7.5.1:** a settlement map's cell
  judging waits on its neighbours, and `judgeAll` queued ~800 cells on `Planners.BURST` whose threads all waited on
  neighbours still queued (owner's New World (178): spacing 1024, highway reach 6, "Loading terrain" forever). A/B
  on its level.dat: 7.5.0 never completes in 15 min, the fix in 3. Deployed `DEPLOYED-41c6f1c4` with the release
  add-on jar.
- **NEXT RELEASE (owner):** settlement cities spill over their spacing cell (see open items).
- **Tubes on the owner's world** (seed 1234, zoom 12, spacing 1024, reach 1): none in 162 UK highways (estuaries too
  shallow at zoom 12); two by Sicily: `/tp 43560 49 -120976` (702 blocks, N of Sicily) and `/tp 45119 42 -119159`
  (1,694 blocks, E coast). Recipe: copy the save's `level.dat` to `run/<name>/`, level-name, test jars in run/mods,
  `survey:highways` with `probe.at` + `probe.cells=2` (~5 min an area at zoom 12, tile downloads).

**Before that (2026-12-08, later): 7.5 was built locally** (the record of that arc, kept):
7.5 built (owner: "commit and
cherry-pick, call it 7.5"). Issue #12 (highways into Terrarium's raised water: bridges over the real water level +
glass tubes under long deep crossings, `highways.underwater`, `made_with` 75) and real-world cities through hooks
`api.CitySettlements` / `api.CustomizeRows` / settings `addons`. Master `4e183887` (code), `18b37532` (docs),
`2c0b228a` (no `Math.ceilDiv`: Java 17); picked into all five lines (1.21.1 `41015ecb`+`6681194d`, 1.20.1 `deeb32c0`
(ceilDiv folded in), 26.1 `e79d5e01`+`876fd254`, 26.2 `41e07ec6`+`f955fb23`, 26.3 `fc5154ae`+`70c903af`); on
1.21.1/1.20.1 the tube's `setBlockState` takes `, false` and the Customize screen uses `header()`. Master self-test
PASS, plans unchanged (c4b95b7c / 5be00684 / fd6df8c0); all six lines PASS 2026-12-09, plans unchanged (1.21.1 keeps its own f29cd995 / fa29df71). **Version still says 7.4.0 in gradle.properties: bump at
release.** The add-on is a new repo **`../CityWorld-Terrarium`** ("CityWorld: Terrarium Compatibility", mod
`cityworld_terrarium`, `main` = 1.21.11 + worktree `../CityWorld-Terrarium-worktrees/mc1.21.1`; GitHub
`Sablednah/CityWorld-Terrarium` PRIVATE, both branches pushed; CurseForge 1862339 `cityworld-terrarium-compat`, repo
variable and CURSEFORGE_TOKEN secret set 2026-12-09) — its CLAUDE.md has the design and the Earth test recipe. Owner trying it in
CityWork-ReForged (`DEPLOYED-6bef97c7`, add-on test jar built with range [7.4,), Terrarium + architectury re-enabled). **2026-12-09, after the owner's first play:** F3 city line (`49f4352d`/`67c8a385`), tubes on the sea bed under the land tunnel's arch + `api.LandPresets` (`6bef97c7`), add-on Zoom/Spawn rows (`2c2ddd0`); all picked into the five lines, all six self-tests PASS with plans unchanged; add-on mc1.21.1 `f06410d`, both add-on branches pushed. **Real city names** (owner: "go ahead"): `0696c6be` (`SettlementMap.placeName`, `CitySites.realName`, picked into the five) + add-on `77b0fa9` (GeoNames cities1000, CC BY 4.0, `places.bin`); deployed `DEPLOYED-0696c6be`. Clash fix `f941ea9f` (a cell weighs only the biggest town centred in it: London 4 districts at zoom 10, was 2), picked into the five; deployed with district names: CityWorld `0311543e` (`districtName`, `PlaceNames.cityAt` for gantries) + add-on `9c0ec2b` (PPLX kept as rank -1 for districts) + `58bb7fc` (city name searched to 2r, weighted by distance: Gainsborough read "Canal Street"); `DEPLOYED-0311543e`. JourneyMap info line leads with the place ("Brent, London · ...", `api.CityWorldAPI.cityName`,
`f7e56ba9`, picked into the five). Not yet run: either
line on a 1.21.1 Terrarium (none on this machine), zooms above 8. Before release: the Cyberpunk mod's presets to
`made_with` 75, wiki (`gen-wiki.sh`), WEBSITE.md note, the issue #12 reply is the owner's, once 7.5 is out.

**Before that (2026-12-08): v7.4.0 is RELEASED, and CityWorld: Cyberpunk 1.0.0 with it.**
- Owner: "lets get cityworld 7.4 and cyberpunk on all versions - make sure they run and then out the door".
  hooks-7.4 merged into master (`45cea106`), docs (`5b1aa84d`, `64dba02f`, `19411422`), bumps master `f19a3047`,
  1.21.1 `be5b1ad7`, 26.1 `55f1302f`, 26.2 `da91159f`, 26.3 `7f6b80ad`, 1.20.1 `92e2b453`. Tag `v7.4.0` at
  `19411422` (docs after the bump), GitHub release with six jars (`--latest`), CurseForge 10125159–10125164, fleet
  `DEPLOYED-v7.4.0` on 11 (ZARP opts out), wiki pushed (+1,752 lines: new page **Make-a-City-of-Your-Own** from
  `MODDING.md`, Examples 15–23), announcer, WEBSITE.md. Gates: six self-tests PASS (245 checks on 1.21.x) with
  plans unchanged, `--compare` five-way (1.21.1 by Cobblemon), CI 47952596006 green, scan 0/0/0 on all twelve jars
  (CityWorld + mod) after a fresh positive (2/1), 1.20.1 SRG 50. **`selftest-one.sh` on 1.21.11/1.21.1 now takes
  over 45 minutes with two at once: never wrap it in `timeout 2700`** (it cut both runs off; the servers finished
  on their own and were judged by hand).
- **Smoke runs, CityWorld 7.4.0 + Cyberpunk 1.0.0, fresh cyberpunk world, seed 8675309, 13x13 chunks, every line**
  (scratchpad `smoke.sh`; 1.20.1 on a real Forge server via `scripts/forge120-probe.sh` with Yuushya): no error
  from either mod. **Found and fixed on 26.3:** the mod's holograms from its own templates read `{Name}` and 26.3's
  codec wants `{id}` (290 decode failures, holograms quartz): `HologramBlockEntity.SHOWN =
  withAlternative(BlockState.CODEC, LEGACY)`, mod `mc26.3` `6334c9b8`; PALETTES notes the 26.3 form of
  `cityworld_wrapped`.
- **CityWorld: Cyberpunk 1.0.0**: repo PUBLIC (owner, 2026-12-07), tag `v1.0.0` at main `297df6a6`, GitHub release
  with six jars, CurseForge project **1859853** (owner made it; `CURSEFORGE_TOKEN` secret + `CURSEFORGE_PROJECT_ID`
  variable on the mod repo), files 10125166–10125172 via the mod's own `.github/workflows/curseforge.yml` +
  `scripts/curseforge-upload.sh` (CityWorld ReForged required, WATERMeDIA optional). Toml needs CityWorld `[7.4,)`.
  In the six instances that had it. Announcer: added to `projects.json` (release-announcer `13437ee`).
- **The owner pastes** `CURSEFORGE.md` (7.4.0 headline) into CityWorld's page and the mod's `CURSEFORGE.md` into
  project 1859853, and posts the issue #11/#12 replies (drafts in the session scratchpad `replies/issue11-reply.md`, `issue12-reply.md`; they promise 7.4, which is out).
  The `hooks-7.4` branch and worktree are merged and can go. Next: nothing queued.

**Open items carried forward** (gathered from `HISTORY.md` on 2026-12-08; each was open when last written, so check
its entry there before acting):
- **Owner's standing to-dos:** make (almost) every gameplay constant a setting (memory `constants-should-be-configurable`);
  better biome blending (not scoped); the ruined Nether twin's rivers (lava / dry ravines / none, no pick yet).
- **Compat to look at:** Modern Life (WITH a space, Modrinth `modern-life`, furniture; same mod id `modernlife` as the
  Modernlife economy mod 6.10 supports, so the two cannot share a pack).
- **CityWorld Compass 1.0.1 released** (2026-12-08, CF 10139901–10139906): the search hardening, built against 7.4.0.
- **Waiting on the owner:** the old statue players' real account names or skin PNGs (Joster, Judgement, Knife, Richard,
  Spiritwind, L88t, Carasamara; their hand-built schematics stay meanwhile). Issue #10 (Abyssia) is on hold.
- **NEXT RELEASE after 7.5 (owner, 2026-12-09):** a settlement map's biggest cities spill over their `spacing`
  cell instead of being capped by it (today 1024 fits 4 across, 1536 6, 2048 8), so a low spacing can make every
  market town a city at zoom 12 without cutting Leeds or London down. Memory `cityworld-terrarium-settlements-arc`.
- **Building kinds, not built in 7.4:** kinds in neighbourhoods and farms (only `UrbanContext` deals them), a police
  yard with cars.

**Everything before 7.4.0** — every release's record, each arc's design notes and the traps it paid for (the
subway, malls, the forecast, rivers, Cobblemon, trains, the cyberpunk mod's build log, ...) — is in **`HISTORY.md`**,
moved there verbatim from this file. Grep it before re-deriving anything.

## Traps moved out of CLAUDE.md's "Build & run" on 2026-12-24 (verbatim)

- **A slice-and-join edit of a long doc can silently drop the rest of it.** `s = s[:start] + new + tail`
  with the wrong `tail` truncated PORTING.md from 4,297 lines to 203 for a day (2026-09-17; `git diff --stat`
  showed only the intended hunk because the drop was one big deletion). After any such edit, `wc -l` before and
  after, and `grep` for a heading you know sits near the end.
- **⚠ Nothing in the shipped jar may be able to stop a server — not even behind a developer flag.**
  CurseForge **rejected 5.7.0 and 5.8.0**: "Please remove any function that shuts the Minecraft server
  down." The self-test harness and the chunk probe each ended in `server.halt(false)`, dormant unless
  `-Dcityworld.selftest=true` / `-Dcityworld.probe=` was set — but a reviewer greps the shipped bytecode,
  not the flag guarding it, and they are right to. `v5.8.1` removed both: ending a headless run now
  belongs to the script that starts it (the harness logs `SELFTEST: complete`, `scripts/selftest.sh`
  waits for it and kills the run's **process group** — job control, never a `pkill` pattern, and never
  the gradle pid alone or you orphan a server that holds port 25599 into the *next* run).
  Every tag from 5.5.0 carried the same two calls and passed review: that is **volunteer moderators with
  differing thoroughness, not a rule that changed**, so *a past approval is never evidence that something
  is allowed*. And verify a claim like this **against bytecode with a detector proved on a
  known-positive first** (`javap -p -c`, grep `\.halt:|System\.exit:`; a real 5.8.0 jar shows 4 hits —
  **`build/libs/cityworld-5.8.0+mc26.1.2.jar` from Sep 14; the 1.21.11 "5.8.0" jar there was rebuilt after
  the fix and reads 0, so it is NOT a control** — 5.8.1+ none; scan a whole jar with one `javap -cp . <all
  classes>`, not one javap per class, which takes over ten minutes). A `strings`-based check reported 0 for everything — including methods that were certainly
  there — because constant-pool entries sit adjacent. **Never trust a zero from a detector that has never
  produced a positive.**
- **⚠ The same caution applies to DIAGNOSTIC code, not just shutdown code.** `Support/Timings` was
  off unless `-Dcityworld.timing=true`, cost nothing when off, and only ever logged — and it was still
  stripped before release, on the owner's call: *"we got but by one before - and although its just
  timeing - no need to trigger people or bots looking for 'hidden' code."* A reviewer greps the shipped
  bytecode, not the flag guarding it. Restore it from history for a debugging session, strip it again
  before shipping, and verify with a detector **proved on a positive first** — the pre-strip jar reads
  1 `Timings` class, a stripped one reads 0.
- **⚠ A detector that has never fired is worth nothing, and a polling one can lie by timing.** The
  stall watchdog's first run produced **zero** dumps with nothing broken: it polled every 2 s while the
  phase it watched took ~800 ms locally, so every phase began and ended inside one poll gap. Only a
  tunable interval (25 ms) proved it worked. Same family as the `strings`-based halt check that read 0
  for everything.
- **⚠ "Measured in game" is not a measurement.** `StructureReservations`' memo javadoc claimed the memo
  fixed the minute-long stall because the symptom seemed to go away once. It had not: proper timing put
  reservation at 2125 ms across 492,863 calls against a single 71,557 ms `populateMap`. A false claim
  in a comment is worse than no comment. Always A/B against a control on the same seed.
- (from "The publish scripts key their loader off the Minecraft version")
  **Before publishing a jar of a new KIND** (new loader, Java, or channel), read the uploader for
  values it *assumes* rather than derives — and check the workflow log's
  `Minecraft <v> = <id>, <Loader> = <id>` line, because that lookup needs the API token and cannot be
  tested locally.

## Everything before 7.4.0 (moved 2026-12-08)


**▶ Resume here (2026-11-23 evening): v7.3.0 is RELEASED — palettes by biome, every structure in the wild.**
- Owner: "all ok and ready to release once tests are done". Tag `v7.3.0` at the master bump `f48dfdae` (docs before
  it; branch bumps 50cea528/962de44a/fad6f635/e9b2770b/92b10a70), GitHub release with six jars (`--latest`),
  CurseForge 9779661–9779675 (run 45259481123; 1.20.1 = Forge), fleet `DEPLOYED-v7.3.0` on 11 (ZARP opts out), wiki
  pushed (+201 lines), WEBSITE.md handover. **Biome Palettes 1.0.0** = tag `biome-palettes-1.0.0` (same commit),
  CurseForge project 1826195 file 9779743 (run 45259696509), v7.3.0 set back to latest; the four instances that had
  the `-test72` jar now hold the real one. Gates: six self-tests PASS + `--compare` five-way on the pre-bump heads
  (the client-only re-create commit `e33dddfc` came after them: compiled on every line, in CI on the bump heads),
  CI 45255013570 green (+ "Same seed, same city"), scan 0/0/0 after a fresh synthetic positive (2/1), 1.20.1 SRG 788.
  **The owner pastes `CURSEFORGE.md`** (7.3.0 headline, the Biome Palettes section, the Terrarium Works-with row)
  and `packs/biome-palettes/CURSEFORGE.md` into the add-on's page, and posts the issue #9 follow-up (draft in the
  spike worktree's `spike-notes/replies/issue9-followup.md`). Docs link the add-on as
  `curseforge.com/projects/1826195` (its slug was not known). Not seen in a client by this session: the re-create
  restamp (`WorldTypeLock.onRestamp`). Owner declined a spawn fix for a non-Earth world with Terrarium installed
  ("if someone's installed terrarium AND city world they likely want them together"). Next: nothing queued.

**▶ Resume here (2026-11-24): v7.3.1 is RELEASED, and the cyberpunk mod has begun.**
- **7.3.1** = Customize "Sea under a city" (`cities.maxWater`; from a deleted issue #9 comment about Lithosphere and
  the owner's Terrarium west coast: a vanilla-land city fills in up to 35% sea under its disc). Tag `v7.3.1` at the
  master bump `182e9841` (branch bumps 39776c5d/96353dc1/5d3a9140/d7267484/a35a5142), CurseForge 9787797–9787802
  (run 45356860260), fleet `DEPLOYED-v7.3.1` on 10 (ZARP opts out; **`CityWork-ReForged` was held back with a
  temporary `.sablecraft-no-deploy` and carries the hooks build `DEPLOYED-hooks74-<sha>` + the cyberpunk mod**),
  wiki pushed. Gates: six PASS + compare five-way, CI 45352953331, scan 0 after the positive, SRG 917.
  **`mc26.1/run/server.properties` had `max-tick-time=60000` (the other five beds say -1): its self-test died on the
  watchdog under load inside `checkForecast`'s wild-chunk generation; set to -1.** The PC suspended overnight
  (23:55–06:45): background self-tests simply resumed.
- **The cyberpunk mod** (owner's next project; memory `cityworld-cyberpunk-mod-notes.md` has his whole brief):
  repo `../CityWorld-Cyberpunk` (GitHub **Sablednah/CityWorld-Cyberpunk, PRIVATE** since 2026-12-06, all six branches pushed; working title/id `cityworld_cyberpunk`, NeoForge 1.21.11
  first), `PLAN.md` = brief, who-owns-what, hook list, obstacle log, decisions for the owner; `docs/research/` =
  the research report (107 sources) and notes; `scripts/gen_blocks.py` (23 placeholder blocks + textures + Java
  registry from one table), `scripts/gen_data.py` (palettes by district, spawn files, settings, world preset).
  **His rule: the mod's blocks are its own flash, but everything about how they are used and how the city is
  shaped goes through PUBLIC CityWorld hooks; whatever is missing is added to CityWorld for every modder. Keep the
  obstacle log (PLAN.md section 8).** The research workspace (`research_notes/`, `reports/`) is excluded from git.
- **Branch `hooks-7.4`** (worktree `../CityWorld-ReForged-worktrees/hooks-7.4`, local, 1.21.11 only so far, for
  7.4; master `7.3.1` merged in). Every hook is documented in PALETTES/SCHEMATICS/CONFIGURATION + CHANGELOG 7.4.0:
  `world.look` (a world's look by name: `palette/look/<look>/<part>`; spawn files list it under `styles`; a
  schematic sidecar's `Look:` line), palettes by district (`palette/district/<d>/<part>`,
  `palette/look/<look>/district/<d>/<part>`; the lot passes `Palettes.districtOf(platmap)` — never ask the
  generator from inside a pick, it would plan the platmap being planned), `cities.districtMix`
  (`ShapeProvider.remix`, own dice), part `building/trim` (a course at each floor line, `drawWallParts`), spawn
  `at` kinds `facade[:a-b]`, `alley`, `sidewalk`, `market`, `roof` (`Spawns.placedSpots`/`marketRoll`: the market
  roll is the STREET's, so files agree; a block with a horizontal facing turns away from its wall), a spawn
  block's `[prop=*]` (any value each time), **schematics as datapack files**
  (`data/<ns>/cityworld/schematics/<family>/` — LOWER-case family: Minecraft refuses a capital in a datapack
  path; `SchematicLibrary.bindDatapack` at ServerAboutToStart through the resource manager).
  Self-test PASS on the branch before the last three (plans unchanged: MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`;
  `checkDistrictMix` 34 of 256); the spawn/schematic additions are probe-measured with the mod, not self-tested;
  nothing ported to the five lines. The branch's `run/` is set to the cyberpunk world type with the mod in
  `run/mods` (move it out and set `level-type=cityworld\:city` for a self-test).
  Measured with the mod (seed 8675309): farm 94 -> 0 and outland 45 -> 0 of 576 platmaps with every un-named
  district unchanged; ~17,000 neon trim blocks; 381 signs, 500 air-conditioners, market streets; a datapack
  schematic placed 6x in the Cyberpunk world and 0x in Modern. A dev client (`./gradlew runClient` in the mod's
  repo, CityWorld's hooks jar in its `run/mods`) loads both with no model/texture errors.
- **Overnight 2026-11-24/25 (owner's bedtime list, "press on with everything really")**, hooks-7.4 `98c51860`
  `5a409ec2` + mod `5d40360` `c47e998`, all local: more look-wide hooks (`#cityworld:look/<look>/<pool>` for every
  pool, `cityworld:look_swap`, palette parts `building/post` and `street/pedestrian`, spawn `row`/`stack`/`lift`/
  `run: across`, spot kind `gap`, chest pairs + two-high blocks + a neighbour-shape pass), `cities.marketStreets`
  (paved pedestrian streets, stalls along the kerbs), `cities.districtRuin` (a district's ruin chance in a standing
  world; district on the thread: `Palettes.drawingDistrict`), RoadKit `<surface>_half_broken_line` (two blocks make
  a centre line), facade/alley spots read a wall in the neighbouring chunk. The mod's road is now its asphalt
  kit via the look's `fittings/road` pool (**a `street/surface` palette sets a road kit aside**). Probe-measured,
  dev client clean, NOT self-tested and not seen in game; the owner's instance still has `DEPLOYED-hooks74-9ab8f6e0`
  (his game held the jars all night): deploy both jars when it is closed.
- **2026-11-25 (two looks by the owner, all local): hooks-7.4 `80512990`, mod `7468e66`, both in his instance
  (`DEPLOYED-hooks74-80512990`).** Hooks added: spawn `structure`/`structure_bottom`/`structure_top`/`every`
  (templates stacked up a wall; a piece may overhang the next chunk by four cells and one with an empty back row
  hangs), slabs as floors, `fan`/`spread`/`run: drape`, **`per`** (a facade file's odds and count for each so many
  blocks of the band; `Spawns.Scan` reads a chunk's walls once), palette part `street/bridge` (a slab),
  `RoadLot.isBridge` (no sidewalk/market/facade spawn on one), a row `across` may run four cells into the next
  chunk (`row` to 24) and a `gap`'s far wall may be next door. **A wall is two cells of backing with the lower above
  the pavement** (a kerb counted: a junction box in a roundabout, girders round a park). Mod: fire escapes with
  edge rails (`GrateBlock`, `RailStairBlock`) and a drop ladder, bins with inventories, metal fence gates, the wall
  kit (ducts, vents, dishes, aerials), wire bundles. Measured by probe (seed 8675309, 17x17 chunks): 88 stair
  flights, wall kit to 114 above the street, no wire lower than 6. Not seen in game by this session: the rails'
  and handrails' models, the gates. Tools in the scratchpad `tools/` (heights.py, plan.py, beamfit.py) are worth
  moving to `scripts/` if used again. Still on his list: food trucks and static kiosks in markets.
- **Overnight 2026-11-25/26 (owner's third look + "plow on through the list"), all local: hooks-7.4 `e2aa9aa3`,
  mod `6e36b3e`.** Self-test PASS on the branch at `4f397e33` (plans unchanged: MODERN `c4b95b7c`, APOCALYPSE
  `fd6df8c0`; the one commit after it only narrows `roof` spots); nothing ported to the five lines. Hooks added (PALETTES + CHANGELOG 7.4.0): a bridge's pavements from `street/sidewalk`, palette
  part `street/bridge_rail`, its centre line and kerbs from pieces found by the deck's name
  (`<deck>_half_broken_line`, `<deck>_kerb`; a deck with neither is untouched), pools `fittings/crane_hook`,
  `fittings/crane_line`, `light/warning` (construction crane's head, a roof mast's tip), spot kind `roof:n`, a
  spawn `structure` at a non-wall spot STANDS on the ground (`SpawnStructures.stackUp(..., standing)`), `sidewalk`
  spots face the road (`kerbYaw`), spawn `whole` (all of a row and stack or none), and a wall is not a post
  (`standsAlone`: a crane's mast took vent boxes), nor a roof a beam's top. Mod: one `market_stall` block whose canopy joins its neighbours
  (four colours as a property, L-shaped templates), crane hook/magnet/grab + cable, `warning_light`, bridge kerb
  and line slabs, **billboards** (`billboard` panels: any rectangle is one screen, drawn by a renderer from 14
  built-in animations, GIFs/stills in `config/cityworld_cyberpunk/billboards/` or a resource pack, and video
  through WATERMeDIA 3.x when installed: one optional class, compile-only), **failing neon + a "Steady lights"
  client option** (a resource pack inside the jar laid on top while it is on), **kiosks** and **food trucks**
  (templates stood by 5.23), **festoon lights** (`festoon_bracket`: the cable span with bulbs). **Seen in game this time:** `../CityWorld-Cyberpunk/devtools/shotmod` drives a dev
  client and saves screenshots (memory `verify-on-a-real-client.md`); every item above was looked at that way,
  video included. **Owner to decide:** WATERMeDIA's licence is source-available non-commercial, not
  GPL-compatible (PLAN.md 6c). The branch's `run/` is back on the cyberpunk world type with the mod in `run/mods`.
- **2026-11-26 morning (owner playing and sending notes), all local: hooks-7.4 `3246e9a1`, mod `95be37c`, both
  in his instance (`DEPLOYED-hooks74-3246e9a1`, with WATERMeDIA 3.0.2 + binaries and a sample clip: video works
  there).** Hooks: a **`shopping` district** (`Context/ShoppingContext`, `SchematicFamily.SHOPPING` LAST in the
  enum; dealt only by `cities.districtMix`), **`cities.oceans.seas`** (raises the sea bed: 1 = as ever; measured
  15% -> 5% ordinary sea at 0.8; `ShapeProvider_Normal.naturalY(.., lift)`), spawn **`windows`** (glass counts as
  wall for that file) and the spawn code's top is the world's (`Spawns.worldTop`; it stopped at y 254 / roofs at
  street+160), probes `survey:seas` and `find:district:<name>`. Mod: a 4x2x2.5 food truck (16 cells, models reach
  across), stall counters and kiosk bars that turn corners, tea/eats kiosks never alone, whole-object item icons
  (`miniature`), glitching billboards, flickering festoons, a `light_truss` frame behind roof boards, the
  shopping district as a square of screens. Self-test PASS on `3246e9a1` (plans unchanged: MODERN `c4b95b7c`,
  APOCALYPSE `fd6df8c0`); nothing ported to the five lines.
- **Same day, from a CurseForge comment ("a mode that only uses players' own custom schematics"): hooks-7.4
  `728462dd`, in his instance (`DEPLOYED-hooks74-728462dd`).** `world.schematics` = `all` | `own` (bundled left
  out: `SchematicLibrary.family(family, ownOnly)`) | `only` (no generated buildings anywhere: `includeBuildings`
  forced off at load; each city district filled from its family folder by `ClipboardList.fill` +
  `PlatMap.placeClipScanning`); the Customize **Schematics** button is now Off / All / Mine only / Mine, nothing
  else (not seen on screen). World's codec is now at the 16-field cap. Self-test PASS, plans unchanged. Draft
  reply for the owner to post: session scratchpad `replies/curseforge-own-schematics.md` (it promises 7.4).
- **Same afternoon: hooks-7.4 `616e34b2` (a cell walled in on four sides within four cells is a shaft, not a
  facade: wall kit hung inside a factory chimney), mod `41c052f`, both in his instance
  (`DEPLOYED-hooks74-616e34b2`).** Mod: `light_truss` grows stubs to members that run into it, stall counters in
  pieces (back and front corners, one tiling goods board), kiosk corner roofs, truck names on both roof edges,
  neon signs with a `failing` state (about one in eight), a sleek highrise (four new clean blocks, no wall kit),
  shopping alleys full of rubbish. The hooks commit was probed, not self-tested (it only narrows facade spots).
  Test rigs in the dev client: `setblock ... strict` for a two-high block's first half (see the session's shots).
- **Same evening (owner: "can we go for level 2. I'd like to roll out fire and police stations with next
  release, so as well as all the API stuff, regular city users get something too"): BUILDING KINDS, hooks-7.4
  `8ebb10b9`, mod `854931c`.** Registry `cityworld:building` (`worldgen/BuildingCatalog`), lot
  `Plats/Urban/DataBuildingLot extends FinishedBuildingLot`, format and field list in **`BUILDINGS.md`** (new wiki
  page Building-Kinds, emit line added). A kind is placed as a `site` (claimed beside a road before backfill, own
  dice per kind) or `infill` (a share of the district's picks: one roll from the platmap's dice only while an
  infill kind is in the running). Shipped as data: `fire_station` (hall `cityworld:engine_bay`, block-built
  engines unless a vehicle pack has a `fire_engine`, `roadOpening` drops the kerb, roof extra
  `cityworld:hose_tower`) and `police_station` (hall `cityworld:police_front`), loot `chests/fire_station` and
  `chests/police_station`. **Gated on `made_with` >= 74 (`MADE_WITH` is now 74; the thirteen presets and the
  mod's are stamped 74)** through `CityWorldGenerator.buildingKinds`, which a plan-only generator leaves off: the
  plan hashes did not move (MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`). `/cityfind lot` suggests `hospital` and
  every kind; `CityWorldAPI.findables` lists kinds as `place:<name>` (a new group failed `checkFindables` and
  would have been unknown to the Compass). Probes `survey:buildings[:platmaps]`, `find:building:<id>`; self-test
  `checkBuildingKinds`. Measured (seed 8675309, Modern, 31x31 platmaps): 32 fire and 43 police chunks at odds
  0.15. Seen in the dev client: both stations inside and out, the mod's corporate spire and executive
  apartments (floors of 5 over a ground floor of 8). An Apocalypse station probed clean. **Not built:** kinds in
  neighbourhoods and farms (not `UrbanContext`), a police yard with cars, a Customize toggle, the five lines.
  `BUILDING-DATAPACKS-PLAN.md` carries a status box on what differs from the plan. Memory
  `cityworld-building-kinds.md`. Self-test PASS on `8ebb10b9`. The owner needs a NEW world to see stations.
- **Then (same evening): hooks-7.4 `89409002`, mod `414efc4` (+ a PLAN.md commit), both in his instance
  (`DEPLOYED-hooks74-89409002`).** The clean highrise tower wore ducts and cables on a district seam:
  `Spawns.walls` now skips a wall in the next chunk when that chunk is another district's (`Scan.foreign`; 105
  pieces on one tower's west face -> 0), and a kind with `walls.flat` draws no outset ledges (they were what the
  kit hung on). `ucm_fire_engine` (Ultimate Car Mod's transporter in red, kind `fire_engine`; Immersive
  Vehicles' official fire truck already had the kind: neither seen in a bay, no vehicle mod in the dev bed). Mod:
  rare highrise decor back on his word (3 units, 1 grille, 4 dishes in one district). Self-test PASS on
  `89409002`, plans unchanged.
- **Late that night (owner's look at `89409002`): hooks-7.4 `3e37c573`, mod `1e0ceec`, both in his instance
  (`DEPLOYED-hooks74-3e37c573`).** Read from his SAVE (`saves/New World (152)`, `scripts/region_slice.py`): the
  police station's counter left its gap in front of the cells' wall, so the back and the stairs were sealed off,
  and a two-chunk station left the cells open on the far side: counter now runs from the cells' wall (gap at the
  left), cells get their own wall where `rightWall() != 14`. New hook: spawn **`view`** (cells of open air in
  front; a standing `structure` with no heading turns to a side that has it; `Spawns.clearView`), from "a lot of
  billboards face towards a wall": 71 of 204 screens had something within 8 cells, 8 of 173 after. Mod: stall
  canopy z-fight at an L's inner elbow (east/west overhang strips a hair lower), truss stub UVs turned, **failing
  signs were 1 in 56 when counted, not the "1 in 8" written down** (now a failing twin of every sign file at a
  fifth of its odds: 1 in 5.7), highrise wall kit x3. Self-test PASS on `3e37c573`, plans unchanged.
- **Overnight 2026-11-26/27 (owner: "plow through that list of cyberpunk tasks over night"): hooks-7.4 `085b505d`,
  mod `7912f62`, both in his instance (`DEPLOYED-hooks74-085b505d`). Self-test PASS on `085b505d` (plans
  unchanged: MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`, CLASSIC `5be00684`; `shopKinds.share` 2544 of 6400 at 0.4).**
  Five hooks, each in PALETTES/BUILDINGS + CHANGELOG 7.4.0: **pools by district** (`MaterialTags.resolve` reads
  `look/<look>/district/<d>/<pool>`, then `district/<d>/<pool>`, while a chunk is drawn: `Palettes.drawingDistrict`),
  a fit-out file's **`wrap`** (`SchematicFitOuts.Wrapper`; the schematic pasted as a pack's block, whose block
  entity is told `cityworld_wrapped`, one decision a placement by its NW corner), **`cityworld:shop_kind`**
  (`worldgen/ShopKinds`: a trade under another name; applied in `Support/ShopFitter` from one seed+chunk number,
  never the lot's dice; the `ShopTrade` enum and the API are untouched; self-test `checkShopKinds`), a building
  kind of **`"type": "cityworld:square"`** (`Plats/Urban/SquareLot`; `Spawns.marketRoll` answers 0 for it, so
  every market file dresses it; `BuildingCatalog.entryOf(lot)` for find/probe/commands), and **any mod's own
  vehicle** (`Vehicles.Vehicle.data`, `isEntity()`: a vehicle file whose `vehicle` is an entity type; the registry
  no longer needs IV or UCM to be read). Mod (PLAN.md 6d): fourteen pieces of furniture in two tiers by district,
  the hologram block + plate + recipe (CityWorld's statue schematics as holograms six in ten), a cable spool,
  eight shop kinds, a market square, a megabuilding (a `site` kind along its road), rats, statue plinths that
  stand a vanilla **mannequin** of someone who has played (profile by UUID from `playerdata`: the client finds
  the skin, the mod fetches nothing), a hover car ridden like a horse, a furnished pyramid, holographic trees (templates with block-entity data), and holographic statues (the mod's own `holo_figure` entity: a render state that IS an `AvatarRenderState` goes to the game's player renderer whatever made it). Every one seen in the
  dev client except the spool's two clicks and DRIVING the car (the shot script cannot hold a key). **⚠ With a
  vehicle file for a real entity present, car parks draw NO block-built cars (`ParkingLot`: real vehicles are few,
  the other bays empty): the mod's settings raise `roads.vehicles` to 3/0.6.** Decompiled 1.21.11 sources for the
  mod's client code: the session scratchpad `mcsrc/` (unzipped from `build/moddev/artifacts/*-sources.jar`).
  Not built: a market in a roundabout's middle, spans' other half, the pyramid as a kind, real textures.
- **2026-11-27 (owner's look at the overnight build, then a list of finds "for when you're done"), all local:
  hooks-7.4 `84b58b08`, mod `8320622` (superseded the same night: see the next entry); master `fe27c4e8` (scripts).**
  **His task list is an artifact now: https://claude.ai/artifact/7EdV6Qxyp1Q7tZo7a2yjDy** (sections and tasks are
  rows in its database: `ArtifactData` on collections `sections`, `tasks` {section, order, what, how, tag
  ready|todo|doing|wait|parked} and `checks` {state ok|problem, note}; he ticks Works/Problem and leaves notes
  there: READ `checks` at the start of a session, retag a task `ready` when it is in his instance).
  CityWorld (each in BUILDINGS/PALETTES/SCHEMATICS/CONFIGURATION + CHANGELOG 7.4.0):
  **places of worship** (`church`, `synagogue`, `mosque`, `temple`: four kinds in one `placement.group`, hall
  `cityworld:worship`, roof extras gable/steeple/dome/minaret/tiered_roof, loot `chests/worship`,
  `walls.dressed: false` keeps spawn files off a kind); **schematic stand-ins** (`Clipboard/StandIns`,
  `cityworld/schematic_standins.json`: a newer game's blocks swapped on an older game, one log line; ALSO ON
  `mc1.20.1` `126a0c9b` with the church, the other four lines not yet) and the Sponge v3 block-entity `Data`
  unwrap (signs in a v3 `.schem` were blank on every line); **Lamb of God Church** bundled (Lowrise, Municipal,
  Neighborhood; cut to a chunk with `scripts/schem_cut.py`), taco church retired; **statues from skins**
  (`Clipboard/SkinStatues`: a 64x64 skin PNG in `cityworld/statues/` (two shipped: `sablednah`, in place of his hand-built statue, and `echurchill`; fetched once from Mojang by name on his word) or
  `config/cityworld/statues/` is a `statue_<name>` Roundabout + Park schematic, nearest of 89 blocks from
  `cityworld/statue_palette.json`, nothing fetched; a fit-out's `schematic` may end in `*`; the eight hand-built
  player statues filled with black wool by `scripts/schem_fill.py`); **wraps** (`worldgen/Wraps`, registry
  `cityworld:wrap`: targets `tree`, `street_tree`, `art`; a thread-local at BOTH block seams, `compat/Block` and
  `InitialBlocks.put`); **boulevards** (`cities.boulevards` 0.1, worlds made with 7.4 only:
  `Spawns.streetKey`/`boulevard`, `RoadLot.plantBoulevard`); a `facade` wall may lie three cells under an
  overhang (his megabuilding widens as it rises: 1 -> 83 pieces below the step on his own chunk, read from his
  save and regenerated with his seed); a multi-storey car park's top deck is no `roof`; **no vehicle ever parked
  at a kerb with a road kit that has a kerb piece** (the lip lay in the lane the check wants clear). Trap: a nested
  `DataBuildingLot.of` cleared the thread-locals its caller was inside (`populateLots FAILED`, the platmap built as
  nature): save and restore. Self-test PASS on the final head (plans unchanged: MODERN `c4b95b7c`, APOCALYPSE
  `fd6df8c0`, CLASSIC `5be00684`); **keep `run/config/cityworld/statues/` empty for a self-test**
  (`checkSkinStatues` fails with a skin there: it adds statues to the plan). Mod (PLAN.md 6e): tables and desks
  flush-topped, computers as their own blocks (`furniture/computer`, `decor/desk`), a hover car the size of a car
  with a hollow glazed cabin (glass as a translucent render layer of its own: translucent models are drawn after
  every solid one) and glide handling, holograms in the block's own colours, the player statue as a
  Roundabout/Park schematic (`player_statue`), **a profile with an id AND a name is complete to the game and
  wears a default skin: send the id alone**, wrap files for trees/boulevards/art, rats that nose in rubbish.
  **Waiting on the owner:** the old statue players' REAL account names or skin PNGs: Joster, Judgement, Knife,
  Richard and Spiritwind are accounts today whose skins are nothing like the statues (other people now: NOT
  used), L88t and Carasamara have no account; their hand-built schematics stay. The mod's figure statues take
  names from its `statuePlayers` option (Sablednah, echurchill). Not driven by this session: the hover car (the shot rig cannot hold a key). `/cityschem`
  from the shot rig pasted nothing and said nothing (not chased: the probe's `find:schematic:` is the test).
- **Evening 2026-11-27 and overnight to the 28th (owner: district mix, hydroponics, zen gardens, "lots filled in
  ... work on that overnight - and also these parked items"), all local: hooks-7.4 `e910bd50`, mod `6978297`,
  both in his instance (`DEPLOYED-hooks74-e910bd50`).** Self-test PASS on the final head (240 checks; plans unchanged: MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`, CLASSIC `5be00684`; `buildingKinds.pyramid` 33 over 256 platmaps).
  CityWorld (each in BUILDINGS/PALETTES/SCHEMATICS/CONFIGURATION/COMMANDS + CHANGELOG 7.4.0):
  **`cities.lots`** (a nested record, `cities` is at the 16-field cap: `greenhouses` 0.1, `zenGardens` 0.06,
  `verticalFarms` 0.25, `marketRoundabouts` 0; palette parts `farm/greenhouse_frame|glass|light`, `farm/soil`,
  `park/zen_ground|rake|rock`); paintings by look (`cityworld:look/<look>/paintings` painting-variant tags,
  `WallDecor.paintings`); **`/cityfind` answers are clickable** (`CityWorldCommands.found`, not seen on screen);
  a boulevard's trees by `TreeProvider.drawStreetTree` (persistent leaves, trunk 3 to 5, a species by the
  street); `dropKerbs` clears a kit's kerb lip in the corner columns; sidecar **`NoLoot:`** (`Clipboard.keepsEmpty`);
  `Rooms/CellRoom` (bars across the front only, walls down the sides, a wall of its own behind where the floor
  is open: an upper floor's rooms have no walls); a taller fire engine; F3 names a shop kind;
  **`#cityworld:fittings/park_bench`** (a stairs-like block for a park's seats);
  **a market in a roundabout's middle** (`RoundaboutCenterLot.marketAt`/`isMarket`, `Spawns.marketIsland`,
  lots name `RoundaboutMarket`; **`placedSpots` returns nothing for a ROUNDABOUT lot except `market` on a market
  island**: that guard is why it first got no stalls); **spot kind `overstreet[:a-b]`** (`Spawns.wallBeyond`: the
  ROAD's chunk sees both walls of a street, each up to `REACH` 4 cells past its edge, and draws the girder or
  strings the span; **a building's own chunk cannot see the far side of a street**, so `facade` spans from a
  road lot worked only for a wall flush with the chunk's edge); `Spawns.setOne` hands a block entity past the
  chunk's edge to the chunk there (`getWorld().getChunk(pos).setBlockEntityNbt`), a span's far bracket likewise;
  **`"type": "cityworld:pyramid"`** (`Plats/Urban/PyramidLot extends ConcreteLot`: a square of chunks from
  `placement.width` 2 to 4, never under the kind's least; every chunk draws its part from the building's own
  dice (seed, kind id, the square's first chunk); stairs in a walled passage up the middle, flights in two lanes
  by turns; rooms in chunk-local slots 1/5/9/13 so none crosses a seam; `BuildingCatalog.freeSquare`/
  `claimSquare`, `entryOf`; self-test `buildingKinds.pyramid`); and **`compat/Block.setBlockData` removes the old
  block entity when a block with one replaces another kind that has one** (a region does not: a cabinet whose
  loot was set, then drawn over by a chiseled bookshelf, logged "Failed to create block entity").
  Mod (PLAN.md 6e/6f, hooks 5.38 to 5.43): district mix re-dealt (midrise 30%), hydroponic glasshouses and
  vertical farms on `wet_roots`, zen gardens, 20 paintings, rat sounds, more cables and truss in industry;
  **sitting** (`entity/SeatEntity`: **an entity type with `noSave()` cannot be mounted**, `Entity.startRiding`
  refuses it), sofas that turn corners (`SofaBlock`, a stair's `shape`), `metal_bench` (a `StairBlock`),
  cabinets in three colours and lockers as storage (`StorageBlock`, the bin's block entity through
  `BlockEntityTypeAddBlocksEvent`; CityWorld gives each a loot table as it does any furniture mod's storage),
  statues that cannot be hurt or `/kill`ed while on their plinth (tag `cityworld_cyberpunk.statue` +
  `LivingIncomingDamageEvent`; and no hearts in Jade's tooltip: mod `c733ff8`, in his instance, `client/JadeStatues`,
  an optional compile-only Jade provider on his yes of 2026-11-28. **Jade lays its box out before the
  "tooltip collected" callback, so removing a line there does nothing: register a provider that runs after the
  health one (-8000) and `tooltip.remove(JadeIds.MC_ENTITY_HEALTH)`. A client's copy of an entity can stand a
  hair under a block's top: `onPlinth` reads from half a block up.**), `seamless_glass` + pane (`ambientocclusion: false` or every
  block's outline shows), `banner_bracket` (cloth on a cable, the cable renderer), `corporate_pyramid` as a kind
  (the schematic and `scripts/gen_pyramid.py` retired), half the roundabouts markets. `devtools/shotmod` gained
  `use`, `hold <key> on|off`, `camera`, `where`, `screen keep|close`: **the hover car was DRIVEN with it**, and
  sitting and a cabinet's doors tested. Seen in the dev client: all of the above except the statue's glass top in
  the world (the template was read: a diamond of twelve) and the clickable coordinates. Measured (seed 8675309,
  21 by 21 chunks): banner brackets 2 to 44, festoons 10 to 96, cable brackets 1,380 to 1,961; 15 pyramids over
  101 highrise platmaps at odds 0.25, all three chunks square, eight tiers. **Trap met again:** a
  `pgrep -f` whose pattern is in its own command line killed the shell that ran it (kill by cwd, as the recipe
  says). His task list rows are retagged `ready`.
- **2026-11-28 morning (his first look at `overstreet`: "immediately obvious too many cables"), all local: mod
  `c7cf2b4` in his instance (CityWorld jar unchanged, `DEPLOYED-hooks74-e910bd50`); hooks-7.4 `1a02683f` is a
  probe-only commit after it (`survey:buildings` prints the districts as a map), not deployed.** The mod's
  `scripts/gen_data.py` splits every cable and banner spawn file by district (`STREET_CABLES`, `OTHER_CABLES`,
  `STREET_BANNERS`; a district left at full strength keeps the file's name and so its dice) and now removes spawn
  files its table no longer names. His levels: street cables as before the change, industry's cables 1.5 times
  what they were, banners halved outside shopping, string lights left alone (he named cables and banners only).
  **Measured, not guessed:** wires counted from block entities over 51 by 51 chunks, before, at full strength
  and tuned (`CityWorld-Cyberpunk/devtools/measure/spans.py`; `mkvariant.py`/`respawn.py` make a jar variant in a
  second, no Gradle build); the table is PLAN.md 6g. `overstreet` at unchanged odds strung 6.5 times the street
  cables (151 to 987 outside industry): **a hook that makes a placement succeed more often is a density change;
  measure the files that use it before shipping.**
- **2026-11-28 evening (a CurseForge comment in Chinese: the city is a ghost town even with villagers at
  maximum), all local: hooks-7.4 `05ed3e09`, waiting to go into his instance when his game closes (scratchpad
  `deploy_when_closed.sh`; the stamp will read `DEPLOYED-hooks74-05ed3e09`); mod `32cef03` (rig only).**
  **"Beings" never worked on a street:** `SpawnProvider.spawnGoodOrBad` asked for the spot itself to be solid,
  and `spawnEntity` then for the same spot to be empty (the original plugin reads the same). Measured on 961
  chunks of Modern city, villagers saved with the chunks (scratchpad `tools/people.py` on a probe's `region` +
  `entities`): 33 at the default, 48 at Always; with the test put right 145 and 273. Built on his word ("yes to
  both - and then set defaults so it's a little bit more than now at the half level", "move [witches] from
  villager to baddie"): the fix; **`spawns.residents`** (`streets` 0.25 tries a road chunk, `floors` 1/64 a floor
  of a building's chunk: `FinishedBuildingLot.spawnFloorResidents`, towers had nobody; `places` 0.5, the chance a
  workplace's one spot is tried, by position, no dice); Customize **People on streets / People indoors** (None,
  Few, Some, Many, Busy, Crowded); the goodies' witch is a villager. Defaults give 42 on that ground; Always +
  Crowded + Crowded 1,170. **Customize regrouped** (his "getting a bit muddled"): World, Terrain, Features, Decay
  and light, Spawns, Treasures and a new **Mod support** (Cobblemon, ATMs, train mods, vehicles, bridges, modded
  biomes, each with a tooltip naming its mod); the same 86 controls under the same labels (locks and the
  vanilla-land greying go by label). Seen on a client: `devtools/shotmod` now takes a script whose first line
  is `customize <world type path> <shots> <scroll>` (title menu, Create New World, that type's Customize,
  screenshots while scrolling; run the dev client WITHOUT `-PquickPlay`: scratchpad `shots-menu.sh`). Self-test
  PASS on the resident code (plans unchanged); the regrouping compiled after it. The reply he posted (Chinese +
  English, a two-file datapack for 7.3.1) promises these for 7.4: scratchpad `replies/curseforge-villagers.md`.
  Nothing ported to the five lines.
- **Overnight 2026-11-28/29 (his notes on the task list, "work through them"; pictures dropped on rows are
  assets: `Artifact` read with `path` = the id, one a call), all local: hooks-7.4 `aa50930c`, mod `4ad7b0b` (+ a
  devtools commit), both in his instance (`DEPLOYED-hooks74-aa50930c`).** Self-test PASS on the hooks code (plans
  unchanged: MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`, CLASSIC `5be00684`); nothing ported to the five lines.
  CityWorld (each in BUILDINGS/PALETTES/CONFIGURATION + CHANGELOG 7.4.0): a `farm/soil` palette lays the WHOLE
  bed (`FarmLot.packBed`, `sweepBed`: no earth rows, no channels, what the cover provider tilled swept back);
  a glasshouse's walls a cell in from the lot's edge with the pavement run to them, a doorway only toward a road
  (`drawShell`, part `farm/greenhouse_door`); `cities.lots.verticalFarmTiers` (5; 3 to 12) and **`cities.lots.barns`**
  (0; `drawBarn`: a HAYSTACK field as a barn, parts `farm/barn_frame|wall|roof|crate`, barrels roll
  `chests/farmworks_output`); zen: part `park/zen_step` (a thin piece is laid ON the sand), a block with an `axis`
  turned the way the rake ran, the tree through `Wraps.TREE`; **paintings of any size that fits**
  (`WallDecor.hangPainting`: every cell clear and backed, cells hung in remembered per chunk and thread, bigger
  likelier by area, still one roll; regular worlds get vanilla's big pictures too); pyramid furnisher names
  `cityworld:lobby`, `desk_rows`, `boardroom` (`PyramidLot.PLANS`, `furnishPlan`: one plan across a tier's chunks
  from the building's dice); worship: the hall open under a gable, a dome and a tiered roof (now a glazed
  lantern), lamps on chains, steeple and minaret solid, the temple's cap on whole blocks, roof extras
  `cityworld:turrets` and `cityworld:tablets`, hall option `rose` (the synagogue's front: my reading of the
  19th-century ones, flagged to him); a raised drive across a slab pavement in `<surface>_slab`
  (`RoadKit.slabOf`); cell bars joined to their doors (`CellRoom.joinToDoor`: bars do not join a door of
  themselves); `CityWorldAPI.shopLine` (F3, `/cityinfo`, the map hover name a shop kind). Mod (PLAN.md 6h):
  `glass_door`, `raked_sand` (HORIZONTAL_AXIS, sand by tag), `stepping_stone` (`scripts/garden.py`,
  `GardenBlocks`), twenty bigger paintings, `wet_roots` with NO fluid state (a waterlogged block drips under
  itself), a sitter turned to the seat's front (`ServerPlayer.forceSetRotation`), district mix and wire levels.
  **Measured:** farm 1.6% and park 2.2% of 1,521 districts (asked 1.5 and 2); street wires midrise 72/19/9
  cable/lights/banners (asked 70/20/10), shopping 23/54/23 (asked 25/50/25); 4,395 paintings in 51 by 51 chunks,
  1,013 bigger than a block; 4 of 14 zen garden chunks with a holo tree. **Seen in the dev client:** all of it
  except the F3 shop line (the rig cannot open F3). His "kerbs now drawing next to it" was read as "right now"
  and nothing changed: the row says so. Traps: **a python edit block that never writes its file back fails
  silently** (the mod's palette parts and lot settings were missing from a jar through one round of probes:
  grep the generated data for a new key before probing); shotmod `cmd` lines run as the SERVER (`@p`, never
  `@s`); a district change moves the ground under a before/after count (compare rates by the chunk).
- **2026-11-29 evening (his look at `aa50930c`: "zoo bars are being swapped ... it's letting out the animals", and
  three notes on the new rows), all local: hooks-7.4 `3927612e`, mod `9bfe736`, both in his instance since 23:12
  (`DEPLOYED-hooks74-3927612e`; the four task rows `n29-*` are `ready`).** The mod's look swap turns every wooden fence into a
  free-standing steel post, and a zoo habitat names its fence as a BLOCK, so pens were rings of posts. New pool
  **`#cityworld:fittings/zoo_fence`** (`ZooEnclosure.penFence`/`penGate`: one of the pool a pen, its gate found
  by name `<fence>_gate`; empty as shipped); `ZooLot`'s name sign stood IN the fence's line and now stands on the
  walk outside it; `ParkLot` lays no thin stepping stone where a rock stands. **A swap is for posts: anything
  that must close (a pen, a paddock, a yard) needs a pool** (paddocks and barns already use `fittings/farm_fence`).
  Self-test PASS on the zoo change (plans unchanged); the stepping-stone line after it, by probe with a control
  (2 rocks over a stone before, 0 after). Mod: chain-link pens, whoever boards the hover car is turned to its
  heading (it steers to its driver's look), one banner in ten a striped pride flag (`CableRenderer.FLAGS`),
  raked sand redrawn at 32 px with curving grooves. Seen in the dev client: the car, the flags, the sand; the pen
  read from a probe. **Asked, not built (his pick wanted): what replaces the hot-air balloons** (offered: a
  tethered aerostat, a cargo lifter, a giant hologram, a police spinner, sky lanterns; my pick the aerostat in the
  wild plus a hologram in town, through one hook that lets a look name a template for the balloon) **and big
  screens down the airship's flanks.** His oval lake with a sand crescent in the city is one of 7.0's deep
  oceans (a two-octave mask over a threshold makes a smooth blob; the shelf is the beach).
- **Night of 2026-11-29/30 (he picked the balloon replacements: "i like 1, 3 and 4. the odd 3 over industry", "yes all
  your suggestions for blimps", then "can we mockup some of the rat stuff"), all local: hooks-7.4 `2a589853`, mod
  `fd6b191`, both in his instance (`DEPLOYED-hooks74-2a589853`); task rows under section `sky-rats-nov29`.**
  Self-test PASS on the hooks head (plans unchanged). CityWorld (PALETTES "What flies" + CHANGELOG 7.4.0):
  registry **`cityworld:airborne`** (`worldgen/Airborne`: a structure template for `balloon` or `saucer`, with
  `base`, `tether`, `height`, `title`, `weight`, `looks`, `styles`; `HotairBalloonLot`/`FlyingSaucerLot` ask it
  first); a spawn `structure` at a non-wall spot with a `lift` **hovers** (no floor asked:
  `SpawnStructures.fits(.., hover)`); an airship's dress from pools `fittings/airship_screen` (14 by 4 a flank),
  `light/airship`, `light/warning` (`StructureInAirProvider.Airship.drawDress`, no roll while a pool is empty);
  probe `find:` skips an orphan airship half and says what took the other, `-Dcityworld.probe.skip`,
  `-Dcityworld.probe.rings`. Mod (PLAN.md 6i): `scripts/sky.py` (aerostat + station, holograms koi/cat/planet,
  spinner), `SkyBlocks` searchlight + `client/SearchlightRenderer`; rats are `TamableAnimal`s (food tag
  `rat_food`, follow, sit curled, stand up), perch on a shoulder, `RatCageBlock` (six joined-side properties +
  `bed`/`tube`), `RatThings` (sneak-punch through `PlayerInteractEvent.LeftClickBlock`). shotmod gained `attack`.
  **⚠ A complete airship is all but absent from the cyberpunk world:** `AirshipLot` halves are sited in the nature
  pass and a road or a quay laid later takes one (none whole within 50 platmaps of spawn on seed 8675309), so the
  dress was read on a MODERN world with the pools filled for the test (112 panels, 44 strips, 2 warning lights).
  Told him; airships over the city itself is not built. **Traps:** nothing can ride a player (`startRiding`
  refuses a vehicle whose type does not save: PLAYER), so the shoulder rat holds itself there each tick on both
  sides; a `TemptGoal` on a mob without `Animal.createAnimalAttributes()` stops the game on its first tick
  (`minecraft:tempt_range`), caught in the dev client before shipping; shotmod `cmd` lines are the server's
  (`@p`). Measured: 6 holograms in 720 shop and tower chunks at odds 0.012 (before the planet was shrunk to fit a
  roof), 2 to 3 spinners in 2,601 chunks, none over industry in 310 chunks (unseen). Seen in the dev client: every
  sky template, the beam by day and night, taming by wheat (log), shoulder, cage in and out, bed and tube, the
  curled and standing poses.
- **2026-11-30 morning ("rare airships over city too please"), all local: hooks-7.4 `31c2fa11`, mod `cadaab2`, both
  in his instance (`DEPLOYED-hooks74-31c2fa11`).** **`cities.lots.streetAirships`** (0 as shipped; the mod 0.04): a
  share of the city's districts fly an airship over two road chunks end to end (`RoadLot.streetAirship`: from the
  seed and the platmap's place and its lots as planned, no junction beside either chunk, both on the level;
  `drawStreetAirship` draws each half from the FIRST chunk's dice through `generateAirship`, keel 46 to 85 over the
  street; made_with 74, not in a ruin, follows `includeAirborneStructures`; not a nature platmap). `Lots` has
  seven fields. Probe `survey:buildings` lists them; self-test `checkStreetAirships`. Self-test PASS (plans
  unchanged; 133 of 256 Modern districts could fly one, none as shipped). Counted in the cyberpunk world: 42 in
  1,521 districts. Seen in the dev client broadside (the flank screen plays), nose-on and from the street, day and
  night. **The shot rig's player falls after a `tp` into the air: `fill` a glass pad under the spot first.**
  Offered, not done: the same setting on for regular Modern worlds.
- **2026-11-30 evening into 12-01 (his notes on the list, then "we're close to the end game": textures, the hover
  car model, finessing), all local: hooks-7.4 `2b38448e`, mod `30f8c23`, both in his instance
  (`DEPLOYED-hooks74-2b38448e`); task rows under section `notes-nov30`.** Self-test PASS on the Modern airships and
  the `joined` swaps (241 checks, plans unchanged; 4 of 256 Modern districts fly one); the rest was probed and the
  self-test on `2b38448e` then PASSED too (241 checks, plans unchanged: MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`, CLASSIC `5be00684`).
  CityWorld (PALETTES/CONFIGURATION/CHANGELOG 7.4.0): `cities.lots.streetAirships` 0.04 in `modern.json`;
  **look_swap `joined`** (a run of fence takes it, a lone one its `swaps` entry; a schematic's fences come unjoined,
  so `Clipboard.substitutes` judges them in `finalizeProcessing` by a fence, gate, wall or pane beside them): his
  kids' park railing was a row of steel posts; **spawn `grounded`** (`Spawns.hangs`/`rooted`/`afloat`: a wall or a
  footing with more than twelve empty cells under it and under the four cells behind it hangs in the air; the
  file's own choice, on his word: "the odd bit of cable, ducting, vent on spinners and blimps was actually kinda
  cool. So just signs/billboards"); `cities.lots.fallowFields` (`Lots` has eight fields); a `farm/soil` palette
  under crops only (`FarmLot.lowCrop`); glasshouse and barn doorways in every wall where the strip is paved, on a
  sill over a slab pavement (a lintel at the bed's level is half a block too low for anyone on the slab); a ladder
  up a vertical farm (post 8,8, cell 8,9); `BarnLot` in `farm/barn_wall|roof`; fit-out **`leave_out`**
  (`SchematicFitOuts.leftOut`, read by `Clipboard.fitsWorld`); a pyramid's stair hole is four steps long.
  **Found in regular CityWorld (since 5.16):** `FarmContext` removes a roundabout (centre paved, corners emptied)
  and left its four arms `roundaboutPart`, which draw no centre line and no kerb; re-paved as plain streets in
  worlds made with 7.4 (0/0 to 32/32 line/kerb cells on all four arms of the probed crossroads; `-Dcityworld.watch`
  showed the line was never written). Measured: signs and panels on the same 936 chunks before and after
  `grounded` 5,670/7,888 and 5,774/7,751; 7 patrol craft in 2,601 chunks, none with a sign, 10 pieces of wall kit.
  Mod (PLAN.md 5.57 to 5.60, obstacles 91 to 95): billboards show the WHOLE picture (`BillboardAds.copies`: copies
  on a long screen, a stretch of a fifth, dark edges past that), a manned hover car lifts, bobs and pitches
  (`HoverCarEntity.hover/tilt`, `HoverCarRenderer.setupRotations`), a perched rat pushes nobody unless named Remy
  (a living thing's own `pushEntities` shoved its owner), `spinner_twin`, a searchlight beam that ends where a
  ray lands and fades there, `fallowFields` off, `crops_*` left out. Seen in the dev client: the adverts on six
  screen shapes, both craft and the beam by day and night, the lifted car beside an empty one. NOT seen: the car's
  pitch (the rig's camera rides in it), the rat, the pyramid stairs walked, the farm doors walked (read from a probe).
  **The art hand-over:** https://claude.ai/artifact/VjxUEcBMXHf1HL4unr4cPt "Cyberpunk Texture Review" (db
  collection `marks/<texture id with / as __>` {texture, state fine|tweak|redo, note}; `sheet.json` from the mod's
  `scripts/texture_sheet.py`, `briefs.json` from `docs/art/brief-*.md`; page source in the session scratchpad
  `texsheet/`): he marks every texture, writes `variants` where a block should pick from several (blockstate
  variant lists, in the game since 1.8), then asks for two packs (Tweak, Redo) for another image model to redraw;
  `scripts/art_pack.py <marks dir> <sheet.json> <out>` builds them (mod `a2b6f83`; tried on two made-up marks only). Memory `cityworld-texture-review.md`. His 1.20.1 instance has the
  branch head `126a0c9b` (stand-ins, the v3 sign fix, the church) and he is testing those there.
  **His review came back the same night** (333 fine, 41 tweak, 17 redo, 63 notes; saved in the scratchpad
  `texsheet/db/marks`): the packs are `CityWorld-Cyberpunk/art-packs/cyberpunk-textures-{tweak,redo}.zip` (32 and
  9 textures; git-ignored; `texsheet/overrides.json` lists what was left out: the hover car's seven, which wait
  for his new model, and the code fixes). Thirty textures are asked for in three versions (his "blockstate
  variants" notes): the importer is the mod's **`scripts/art.py`** (`import <folder>` copies delivered pictures
  into `art/textures/`; `gen_blocks.py` lays that folder over the placeholders at the end of every run, and a
  `<name>_2.png`/`_3.png` beside a base becomes a variant list on every block state that wears it). **First batch
  back 2026-12-01, mod `703da34` in his instance:** the redo pack's eleven from his zip, and the rat egg and tube,
  which came as one sheet on a finer grid than 16 (cut with the scratchpad's `tools/eggcut.py`/`eggfinish.py`,
  kept at their own pixels on 32-pixel icons: a 24-pixel icon would cost the atlas a mip level). **Second batch
  the same day, mod `701a4a3` in his instance:** the tweak pack's 32 with 54 extra versions (86 pictures; sizes
  and transparency checked against the placeholders with the scratchpad's `tools/artcheck.py`). 29 textures have
  versions, on 33 block states. Seen in the dev client as walls and rows of objects. Not back: nothing; the hover
  car's seven wait for his model. He is checking the patched sheet metal (its three versions share an edge tone,
  so a wall reads as plates), and grimy and stained concrete still band along each block's top.
  **Afternoon of 2026-12-01, mod `9023b0d` (+ a docs commit) in his instance, each seen in the dev client:**
  `art.py` grew `unframe` (the frames off the three unpolished marbles and the sheet metal, after the artist
  failed twice), `streaks` (more drips on the redrawn concretes), `DERIVED` (Black Leather Sofa, Black Office
  Chair, Red Plastic Chair: recolours), `art/weights.json` (a plain sheet metal `_4` on two faces in five), and
  **a version to each face**: a full cube's three pairs of faces take different versions, six models a block (his
  parapet showed the same patch on top and side). Mapping fixes: a crate stack and every leather cushion wear the
  whole picture (`whole=True`: cut to a face smaller than a block, straps and seams sat off-centre); black gloss's
  streak is faint. **The art step makes `gen_blocks.py` take about three minutes on this drive, and a build five:
  a round trip with a dev-client look is about twelve.** Code fixes from the review, mod `9151e02` in his instance:
  an advert hangs as a painting only at its own shape (twelve middle-square ones gone, the tall ones 2x3), the
  equaliser painting animated (a painting's picture is a sprite: a strip and an .mcmeta work), the fan's blades
  turn and one fan in four wears Threadwork's `recycler_side.png` (his mod, MIT), cage bars five pixels apart.
  All four seen in the dev client.
- **2026-12-01 afternoon (his "big one": "can we have villagers decide to get in the hovercars and go for a
  drive ... so there's traffic in the city"), mod `da0ea98` in his instance (CityWorld jar unchanged,
  `DEPLOYED-hooks74-2b38448e`); task rows under section `dec01`.** No CityWorld change: the mod reads the city's
  plan through the PUBLIC API by reflection (`traffic/CityRoads`: `lotAtIfPlanned`, `lotAtAsync`, `streetLevel`;
  a chunk not planned this session is asked for and known a few seconds later), so it still compiles against
  nothing but NeoForge. `traffic/Trip` plans four to nine streets with a turn or two (right-hand traffic, 1.15
  from the centre line, parked 3.5 from it; a roundabout anticlockwise: its ring is the same ten-cell roadway,
  read from a probe); `HoverCarEntity.traffic`/`selfDrive` call a villager within 14 blocks by day (WALK_TARGET),
  drive, stop for what is in the lane, park square and put the driver on the pavement. Seen from above in the dev
  client (spectator, `execute at @e[tag=test] run tp @p ~ ~24 ~ 180 90` each three seconds): a whole drive with a
  turn and a park, and a roundabout entered and a quarter driven. **Not built: car parks and multi-storeys;
  `roads.driveOnLeft` (not in the public API: a `CityWorldAPI.roadAt` would be the hook); settings for its
  numbers. Unmeasured: how much traffic a real city gets.** The shot rig's `data get` output is not logged: use
  pictures, or a temporary log line removed before the commit.
- **2026-12-01 evening: hooks-7.4 `e5e88b9d`, mod `788a12c`, both in his instance (`DEPLOYED-hooks74-e5e88b9d`).**
  **A mod's world type had no Customize button** (CityWorld registers its editor for `cityworld:city` and a
  pack-locked CityWorld preset only; he read it as "locked"). Hook: a mod's `neoforge.mods.toml`
  `[modproperties.<modid>] cityworld_customize = "<modid>:<preset>"` (`CityWorldClient.declaredPresets`, read from
  `ModList` because presets are data not loaded when editors are registered; style held). Client only: compiled
  and seen on the dev client's Create World screen for the cyberpunk type (shotmod `customize cyberpunk 4 8`);
  NOT self-tested after it (no server code changed since the PASS on `2b38448e`), and not on the five lines
  (`getModProperties` is on Forge 1.20.1 too, unchecked). The mod's world type now defaults to
  `spawns.residents.streets` 1 (People on streets: Many) for its traffic. **Kiosks are jobs, mod `147da02` in his
  instance:** `CyberVillagers` (a POI per kiosk `kind` on the booth's lower half, professions Noodle Vendor, Tea
  Seller, Newsagent, Parts Dealer, trades by `VillagerTradesEvent`, `#minecraft:acquirable_job_site`, outfits by
  `creatures.py`); four jobless villagers each took the right kiosk in the dev client; the trading screen was not
  opened; kiosks generated before the build have no POI record. **Asked, not built: traffic to and from car parks** (a `ParkingLot`
  chunk: bays z 1..5 and 10..14, aisle z 6..9, lamp posts down the aisle).
- **2026-12-01 late evening (his four zips of drawn art and seven clips), mod `75beb1b` in his instance (CityWorld
  jar unchanged, `DEPLOYED-hooks74-e5e88b9d`).** Drawn art that is NOT a redraw has folders the generators read:
  `art/signs` (40 designs tinted to every colour: a neon sign has 48, the count generated into
  `CyberBlocks.SIGN_DESIGNS`), `art/billboards` (47 pictures as built-in adverts, `_2` = a second frame; all of
  his "dystopian" set, sixteen of the softer first set as `ad_soft_*`, and `ad_wrong_universe_wide`, Aurebesh for
  "I'm in the wrong universe"), `art/paintings` (40 with `titles.txt`). No data file changed (`[design=*]`, a
  screen takes any advert near its shape, the look's painting tag). **Video:** no ffmpeg is installed here; the
  `imageio-ffmpeg` wheel in a scratchpad virtual environment has one (`scratchpad/ffmpeg.path`). Two clips were a
  720-pixel square in a 1280 by 720 frame (one the last ten seconds of its file): cut to 480 by 480, silent; the
  koi clip is 16:9 and was only shrunk. They are in `art/video/` (not in the jar) and in his instance's
  `config/cityworld_cyberpunk/billboards/video/`. `VideoScreens`: a `videos.txt` line may end with the clip's
  shape (`... 1:1`), a screen plays only clips near its own shape, and a clip is shown whole
  (`BillboardRenderer.fit`). Seen in the dev client (WATERMeDIA put in `run/mods` for the test, taken out after):
  the adverts, signs and five paintings on a wall, both square clips on three-by-three screens. NOT seen: the koi
  clip playing, the paintings and signs in a generated city. Half of generated signs are now pictograms (the
  design is any of 48); a weight for writing over pictures would need a hook. `gen_blocks.py` took 4 minutes and a
  build 2 to 11 on this drive tonight. **Four more clips after that** (`koi`, `orbital` 16:9; `nyx_cola` cut to
  the billboard in its shot, `2:3`; `ward_eye` rebuilt as a blink loop from its text-free 3.2 s with the
  misspelt caption drawn again by `drawtext`), and a screen of six panels or more, two at least each way, may
  now take a listed video (it was three wide or more). `WaterMediaVideo.MOST` = 3 videos at once: a fourth
  screen in view shows an advert, which is what a "video did not play" test with four screens is. **WATERMeDIA's
  texture is not the picture's shape** (`scale(512, 512)` fits each side separately: 640 by 360 arrives as 512
  by 360): showing clips whole put a dark strip each side of every 16:9 clip until `WaterMediaVideo` read
  `sourceWidth`/`sourceHeight` (mod `75beb1b`; measured in the shots, seen fixed).
- **2026-12-02 (his first look at the traffic: "villagers dont sit. head pokes out top - and they look at me so
  riding backwards lol ... and the car park driving now the concept works"): hooks-7.4 `a7f014be`, mod `e7dc4e8`.**
  **Sitting:** the game has no sitting pose for a villager (one stands in a boat), and a model is posed as it is
  drawn, so the mod has its FIRST MIXIN: `mixin/VillagerModelMixin` (client; `cityworld_cyberpunk.mixins.json`,
  `[[mixins]]` in the toml template) bends the legs and hides the robe's skirt for a villager whose render state is
  marked (`client/SeatedVillagers`, NeoForge `RegisterRenderStateModifiersEvent`); `HoverCarEntity` seats a
  non-player 0.77 lower and `positionRider` holds them to the car's heading (head free 55 degrees).
  **Car parks:** `traffic/CarParks` (a `ParkingLot` chunk by `LotInfo.lotClass`; bays x 2.5/6.5/10.5/14.5, rows z
  3.5 and 12.5, aisle z 8): out and in across the pavement where a row fronts a street, or along the aisle to a
  street at its end, or out through an empty bay; a hover car turns ON THE SPOT in the aisle (the aisle is 4 wide,
  a car 4.25 long). `Trip.Stop(at, how)`: DRIVE, SLOW, CREEP (pivot first), BACK. Every leg is swept with
  `noBlockCollision` before it is offered. Also: `Trip.fromKerb` (a car whose kerb place is taken sidesteps to its
  lane), a waiting car nudges loiterers aside, `Trip.pullOver` (a given-up drive ends at the kerb), `Trip.open`
  (street legs swept for stray blocks). **CityWorld:** `ParkingLot.LAMP_POSTS` moved from the aisle (3,7)/(11,7) to
  the bay lines (4,5)/(12,10): a real vehicle could not pass them (new chunks only; CHANGELOG 7.4.0).
  **Seen in the dev client** (overhead shots + a temporary log of every drive, removed): every route at two car
  parks, the last run eleven drives and none given up; the seated villager from four sides. **Test sites, seed
  8675309 cyberpunk:** car park chunk -15,13 (street north only), the mall's car park both sides of the street at
  chunk x -28, z -10/-9 (aisle ends); chunk 16,9's street is a MARKET street (not drivable). The probe bed's
  `run/mods` must hold the CURRENT mod jar or its plan is not the dev client's. **Not built: multi-storeys** (decks
  sized for a 2 by 4 block car: bays 4 deep, aisle 2 wide; needs CityWorld's deck re-laid: asked the owner).
  `Trip.pullOver` was not seen fire. The shipped jar's mixin was only run from the dev classes, not from the jar.
  Self-test PASS on `a7f014be` (plans unchanged). Both in his instance since 16:06 (`DEPLOYED-hooks74-a7f014be`).
- **Same afternoon, his note on the list about the searchlight ("still shrinking away from blocks ... back to full
  length and end to fade to transparent instead of hard ending"): mod `a60a247`.** **`RenderTypes.textBackground()`
  DISCARDS every pixel under a tenth opaque**: the beam's fade was cut in a hard rim from the first build, and the
  2026-11-30 "fix" (end the beam at a ray hit) only moved the rim short of the target. I had called both "seen
  fading" from screenshots: his screenshot showed an even cone with a rim. `SearchlightRenderer` now uses
  `RenderTypes.dragonRays()` (added light, triangles, no discard, no depth write), 56 blocks always, 40% strength
  at noon. Seen by night, day and dusk. **For any faded translucent geometry use `dragonRays` (additive) or
  `debugQuads` (plain blend), never `textBackground`.** In his instance since 16:38 (mod jar only changed).
- **Night of 2026-12-02/03 (his notes on the list: "car movement is a bit juddery", "let them use cars at night
  too", and the sheet metal's "dark area stands out in a wall"): mod `adbcd28`** (CityWorld jar unchanged,
  `DEPLOYED-hooks74-a7f014be`). **Judder, measured:** a temporary per-tick log on both sides showed the SERVER's car
  even (0.2909 a tick, sd 0.0014) and the client's copy uneven, with the pitch (worked out on each side from the
  speed's change) nodding at every hitch. Fixes: the hover car's `updateInterval(1)`; pitch from a smoothed speed
  (`PACE_EASE` 0.3 where `isLocalInstanceAuthoritative()`, 0.08 where watched); `yBodyRot = yHeadRot = yRot` every
  tick on both sides (**a client works a mob's body rotation out itself, `BodyRotationControl`, and for a mob
  standing still with a mob passenger it does nothing: a pivot was not drawn, then jumped**). **The dev client
  under WSLg draws too few frames to judge smoothness (its per-tick client speeds stay uneven whatever is sent):
  his look is the test.** Night: `isBrightOutside` is gone from `traffic()`. Sheet metal: `scripts/art.py flatten
  <texture>` (plain surface averaged over 7 pixels, each pixel moved to one level for all versions; a plane fit
  was tried first and sloped flat areas). Task rows `d03-judder`, `d03-night`, `d03-sheet`. Scratchpad tools:
  `jud.py`/`jus.py` (read the JUD/JUS log lines, which are no longer in the code). In his instance since 01:56.
- **2026-12-03 (owner: "yes re-lay the multi-storey decks for real vehicles"): hooks-7.4 `1b12071a`, mod `e93507f`, both in his
  instance since 08:59 (`DEPLOYED-hooks74-1b12071a`). Self-test PASS on `1b12071a` (plans unchanged).**
  **CityWorld `MultiStoreyCarParkLot.generateWideDecks`, gated on `generator.buildingKinds` (worlds made with 7.4;
  an older world keeps the first layout and `PITCH` 5):** decks `RISE` 4 apart; rows 0-2 and 3-5 two ramp lanes,
  6-10 the aisle, 11-15 four bays nose south; the way up from an even deck is the outer lane (foot x 4, rising
  east), from an odd deck the inner (foot x 11, rising west); a ramp is 7 half-block cells + an 8th level with the
  deck above; **the well over a ramp runs `WELL_BEFORE` 2 cells past its foot (a vehicle's box rides as high as the
  step under its tail while its nose is still under the floor above: the mod's car stuck at both feet until then)**;
  rails are open IRON TRAPDOORS on the cell's edge (`rail()`: an open trapdoor stands on the side AWAY from its
  `facing`; one to a cell, so a corner uses the cell beside it, `railBeside`), because 3+3+5+5 leaves no cell for a
  parapet; `roadOpening` masks N 0-3, S 1-3, E/W 6-10; ladder at (12,14) on the pillar (12,15); lights set after
  every floor is laid (**the first layout's lanterns were covered by the next deck's floor: it never had lights**).
  CHANGELOG 7.4.0 + CURSEFORGE-CONFIGURATION. **Mod `traffic/Decks`** (lot class `MultiStoreyCarParkLot` + a ramp
  signature that tells new decks from old; levels counted from the floor over the aisle): out of a bay on any deck
  and down, in and up to a deck with a free bay; `Trip.SLIDE` (to a stop without turning) and `Trip.TURN` (face a
  place, on the spot) because a three-wide lane has no room to turn; the nudge now pushes away from the car too.
  **Seen in the dev client** (drive log): street -> ramp -> deck 1 bay, parked; deck 2 bay -> two ramps -> street,
  parked at a kerb. Test site, seed 8675309 cyberpunk: multi-storey chunk 8,3 (four decks, street north, joined
  south). **Not seen:** E/W/S ways in, an aisle through joined chunks, deck 3 up, ruins, a plain Modern world.
  To regenerate a dev-world region after a layout change: delete `run/saves/probe/{region,entities,poi}/r.X.Z.mca`.
  **Then two cars met nose to nose on a ramp** (both drives given up): `Decks.busy` (one drive at a time begins or
  ends in a multi-storey chunk) and `HoverCarEntity.passesCars` (in a car park a car that has waited 100 ticks for
  another car drives through it; never on a street). Also from the logs, compiled but NOT run again: `pullOver`
  ignores pedestrians at the kerb, a car held at a taken kerb place with no onward drive gives up at 120 ticks,
  `Trip.open` refuses a drive through ground that is not entity-ticking. **The drive log (TRAFFIC/POS lines, a
  temporary `TEMP` logger, removed) is the way to test traffic: put it back for a session, read every car's path.**
  **The dev client and the probe bed can disagree on a lot's dice only if their data differ; the same mod jar in
  both gave the same four-deck car park.** Not asked, noticed: the mod's wall kit hangs fire-escape pieces on a
  multi-storey's west rail cells.
- **Night of 2026-12-03/04 (his gifts: three car models, two clips, two logos; then "getting a lot of slowdowns
  generating - cant keep up"): mod `3ce7605` in his instance since 00:04 (CityWorld jar unchanged,
  `DEPLOYED-hooks74-1b12071a`).** **Cars:** `art/models/{everyday,executive,split_arm}/` hold his Blockbench
  projects, Java exports and skins as delivered; `scripts/cars.py` (called from `creatures.py`) checks each export
  statement is a model part and nothing else, writes `client/HoverCarMeshes.java` (GENERATED) and the textures
  `entity/hover_car/<design>_<paint>.png`; `HoverCarEntity.DESIGNS` (commuter, executive, outrider), a `Design` tag,
  a car with none takes it from its UUID; the renderer swaps `this.model` in `submit` (as `AgeableMobRenderer`
  does). The placeholder model, its skins and `car_bbmodel.py` are gone; the texture review's seven hover car
  textures are answered by these. **Clips** `static_fm`, `weather` (nine now). **Logo:** `art/logo/`, wordmark as
  `logoFile`. **The slowdown, measured:** `jstack` on his running game x14: 11 samples in villager
  `AcquirePoi` (the search for a bed, job, meeting place: every ~30 ticks per villager per kind, 48 blocks of
  POI storage and a path to five). His save: 1,126 villagers (742 jobless), 351 rats; he had set People on streets
  to Busy (2.0) and indoors to 1/16; he killed 1.7k and it recovered. **`Crowds` + `mixin/AcquirePoiMixin`**
  (`@ModifyConstant` on `lambda$create$8`, `require = 0`): the 20-tick wait times villagers/50, capped 16.
  **Measured in the dev client by switching it with the weather in ONE run** (a temporary line, removed): 408
  villagers, 165 ms a tick off, 68 on, 150 off. Rats: at most 20 ms a tick for 400 packed together (upper bound),
  none of the 14 samples: not changed, his call. **To read a save's settings:** `region_dump.read_nbt(io.BytesIO(
  gzip.open(level.dat).read()))['Data']['WorldGenSettings']['dimensions']`. **A server that cannot keep up runs few
  server ticks per client tick: time a test's phases by something the script sets (weather, time), not by tick
  counts.**
- **2026-12-04 (his answers): hooks-7.4 `e36eafc5`, mod `cb7aaa8` (+ a PLAN commit); in his instance since 14:01
  with the flicker fix below (`DEPLOYED-hooks74-e36eafc5`, mod jar `d9cd7a7`).** Rats stay ("they work well"). **Customize:** `crowd(label, init, setter, heavy, tip)`
  writes People on streets from Busy, and People indoors from Many, in gold (Crowded red) and ends their tip in a
  warning (`CycleButton.Builder.withTooltip`, a tip per value); seen on the dev client's screen by raising the mod's
  preset for the picture (`customize cyberpunk 12 12` reaches Spawns at shot 8; the menu rig needs ~25 minutes for
  twelve shots here: `shots-menu-long.sh`). Client only: compiled and seen, not self-tested after it. **Logos
  (memory `cyberpunk-mod-logos-for-porting.md`):** the mod's toml names `iconFile` (badge), `bannerFile` and
  `logoFile` (wordmark); 26.2+ must drop `logoFile`.
- **Same day (his three screenshots: "some z fighting in the cars - flickery bits"): mod `d9cd7a7`, deployed with
  hooks `e36eafc5` at 14:01.** `scripts/cars.py` `apart()`: every pair of boxes in a delivered
  model with faces on one plane facing the same way and overlapping (63 over the three designs, body and glass
  together) gets levels by greedy colouring, biggest boxes first, and a box's level times 0.08 px goes into its
  `CubeDeformation`. Seen clean in close-ups in the dev client. A hairline gap where a sloped part meets a box is
  the models' own.
- **Same afternoon ("item order in creative tab is a little haphazard ... In jei too ... make recipes for
  everything - well not spawn eggs"): mod `3d6e334`, in his instance since 15:01 (CityWorld jar unchanged,
  `DEPLOYED-hooks74-e36eafc5`).** `scripts/catalogue.py` = ONE table of the mod's 171 items in eighteen sections,
  each line an item and its recipe (`KEPT` where another script wrote it already, `NONE` for the spawn egg). It
  writes 160 recipes, 174 recipe-book unlocks (`advancement/recipes/`) and the GENERATED `CyberOrder.java` the
  creative tab reads, and refuses a missing or doubled item, an ingredient the game does not have, or two recipes
  on one grid, ours or the game's (checked against `build/moddev/artifacts/*-client-extra*.jar`: **the game's own
  data is in that jar; the `-merged` jar holds only NeoForge's 372 re-stated recipes and no tags**). Run at the
  end of `gen_blocks.py`: **a new item must go in the table or the generator stops.** His JEI sorts
  `MOD_NAME, INGREDIENT_TYPE, CREATIVE_MENU`, so the tab's order is JEI's. Seen in the dev client (shotmod
  `creative <tab id> <row>`): the tab in order, 171 items; 1,645 recipes loaded, no error. NOT done: nothing
  crafted by hand; JEI not seen (his JEI jar needs NeoForge 21.11.44 and `mezz_config`, the dev bed is .42). The
  recipes are my picks. shotmod is built with the MOD's wrapper (`cd devtools/shotmod && ../../gradlew build`)
  and copied into `run/mods`.
- **Same evening ("recipes all good. Can we split the car recipes into 3 one for each type. and dyes for changing
  colour"): mod `a73adf5`, in his instance since 19:10 (CityWorld jar unchanged, `DEPLOYED-hooks74-e36eafc5`).**
  Items `hover_car` (Commuter, the old id), `hover_car_executive`, `hover_car_outrider`
  (`entity/HoverCarItem extends SpawnEggItem`, `CyberEntities.HOVER_CAR_ITEMS`; `HOVER_CAR_ITEM` is gone): the
  item's `minecraft:entity_data` is `{id, Design[, Paint]}`. A recipe each (middle row iron/redstone/iron,
  gold/redstone/gold, redstone/iron/redstone), 15 shapeless "car + dye" recipes whose result carries the
  component, and the five paints' dyes used on a standing car repaint it (`mobInteract`). A car picked up is
  `HoverCarItem.stack(design, paint)`. **The item's picture by paint is a `minecraft:select` on property
  `minecraft:component` / component `minecraft:entity_data`: the case is the WHOLE value, so the item, the
  recipes and the model file must spell the data alike** (all three written in `creatures.py` + `HoverCarItem`).
  `catalogue.py` now also checks and unlocks recipes another script writes beside a KEPT item
  (`<item>_<something>.json`). Seen in the dev client: icons, a car stood from each item, a dye repainting one, a
  non-paint dye ignored; 1,662 recipes loaded. NOT done: crafting on a grid, picking a car up by hand. The 15
  icons are drawn placeholders. shotmod `use` with a spawn-egg item in `hotbar.0` stands the entity.
- **Same night ("Cars are uk steering on right. can we mirror them for USA and have them drive according to the
  left/right toggle in settings"): hooks-7.4 `4faea784`, mod `b8777ea` (code `3ea5c0b`), both in his instance
  since 20:47 (`DEPLOYED-hooks74-4faea784`).** Hook: `CityWorldAPI.drivesOnLeft(level)` (Optional<Boolean>, the
  world's `roads.driveOnLeft`; CHANGELOG 7.4.0; compiled and used by the mod in both test runs, NOT self-tested:
  one getter). Mod: `CityRoads.drivesOnLeft` (reflection, once a level; false on an older CityWorld),
  `Trip.keep` (1 right, -1 left, set at the start of `plan`/`pullOver`) behind `Trip.sideX/sideZ` (were
  `rightX/rightZ`: every place the side enters, CarParks and Decks included) and `RING[at + keep]`; the car's
  synced `WHEEL_LEFT` (server sets it = the world drives on the right), the driver's seat by it, and
  `HoverCarModel.MIRRORED` meshes from `scripts/cars.py mirrored()` (x of every box and part negated, y and z
  turns reversed, `CubeListBuilder.mirror()`). **A model drawn through `pose.scale(-1, 1, 1)` comes out dark on
  1.21.11: the entity shader lights back faces as facing away and a mirror makes every face a back face; mirror
  the MESH.** Seen in the dev client in a right-hand and a left-hand world (the mod's `world_settings/cyberpunk.json`
  given `driveOnLeft` for one run, then `git checkout`; an existing dev world follows it, its settings are by id).
  NOT seen: a roundabout clockwise, car parks or multi-storeys keeping left, a villager in the seat. **shotmod
  traps:** a villager `/ride`d onto a parked car is put out again by the traffic code (it stands on the roof: the
  default dismount place); use the player (`ride @p mount`, `camera front`, `where`).
- **Yuushya Townscape (same night: "yes plan yuushya support on 1.21.1", then "go", then "yes in the pack - and
  ratio as described ... use it for building materials - we can put this all in the next cityworld release along
  with the hooks for cyberpunk mod").** Plan, survey, decisions and measurements: **`YUUSHYA-PLAN.md`** (master).
  Mod id `yuushya`, 2.3.0: 5,773 plain block states, the SAME ids on Forge 1.20.1, NeoForge 1.21.1 and 26.1 (its
  only builds: **none for 1.21.11**, and its 1.21.1 jar cannot run there, 63 classes use `ResourceLocation`), no
  block entities, no worldgen; needs Architectury. **Stage 1 is built:** `scripts/gen_yuushya_tags.py --jar <jar>
  [--root <checkout>]` (master `b8979f3c`) writes 166 blocks into 24 pools (`furniture/*`, `decor/*`,
  `build/modern_stones|concrete|planks`) and 132 furniture-map entries from ONE hand-picked table, checks it
  against the jar (ids, properties, how far a model overhangs), removes every old `yuushya:` entry first and
  touches no other mod's. Committed on **hooks-7.4 `22df0670`** (with PALETTES, CHANGELOG 7.4.0, the Works-with
  row) and, for testing, on **mc1.21.1 `00e7d2e3`** (LOCAL, data only; that branch is otherwise 7.3.1: mind it if a
  7.3.x patch is ever cut). Test bed: `mc1.21.1/run/mods` holds `yuushya-2.3.0-neoforge-1.21.1.jar` and
  `architectury-13.0.12-neoforge.jar` (jars also in the scratchpad `yt/`, `dl-architectury/`). **Measured by
  probe:** its `facing` is a piece's BACK (`facingOffset: 180` for all: 1,413 of 1,447 seats face their table,
  503 of 503 wall pieces back on to the wall; scratchpad `yt_facecheck.py`); joining properties (`pos`, `shape`)
  are set to their stand-alone value; `form` is varied. **`setHangingLantern` does not read the furniture map**, so
  a light told its place by `face` came out `face=floor`: only its `face`-less ceiling lamps are pooled (Stage 2.0).
  Self-test PASS with the mod and PASS without, plans identical (1.21.1's own: MODERN `f29cd995`, APOCALYPSE
  `fa29df71`, CLASSIC `5be00684`). His `1.21.1` instance already had Yuushya 2.2.3 + Architectury (same ids, table
  checked against it) and has the test jar (`DEPLOYED-00e7d2e3`).
  NOT done: no client look on 1.21.1 (no screenshot rig there: his look is the test); the "third" is the lists'
  ratio, not a measured share. Stage 2 (shops by trade, road
  kit by table, lamp posts, street furniture, block cars, windows, roofs) and Stage 3 (facades, wires) need code
  and 7.4's hooks on 1.21.1. **Cyberpunk:** he wants its blocks for a Cal-Asian / Pacific Rim look; possible only
  where both exist (1.21.1 or 26.1): memory `cityworld-cyberpunk-mod-notes.md`.
- **Overnight 2026-12-04/05 (owner at bedtime: "cyberpunk checks all done btw. so if we can get that onto all
  branches so i can test it along with cityworld 7.4 stuff over to all versions. and push in with stage two over
  night ... Get the mod pack as much integrated and using its interior blocks as much as we can. Nows the time
  before 7.4 cityworld goes out - lets get everything a modder/modpack needs in place ... press on overnight").**
  IN PROGRESS when this was written; read the entries after it for how it ended.
  **(1) 7.4 to the version branches, by ONE patch:** `git diff 182e9841..246a1268 --binary -- . ':(exclude)*.md'
  ':(exclude)scripts'` (scratchpad `port74/7.4.patch`), `git apply --3way --index` in the worktree, take the 7.4
  side of each conflict, then compile-fix. On `mc1.21.1` (after reverting its two Yuushya data commits, branch
  `yuushya-on-7.3.1` keeps them): 6 conflicted files of ~190, ~35 errors, all renames (`Identifier` ->
  `ResourceLocation`, `.identifier()` -> `.location()`, `lookupOrThrow` -> `registryOrThrow`, `org.jspecify` ->
  `javax.annotation.Nullable` (not a type-use annotation), the old NBT API (`getCompound`, `getList(key, type)`,
  `getAllKeys`), `ClickEvent`/`HoverEvent` constructors, `Direction.getNearest`, `getMaxBuildHeight() - 1`,
  `TagParser.parseTag`, `setBlockState(pos, state, false)`, CycleButton `withValues` before `withInitialValue`,
  the Customize screen's `header(...)`). A helper agent is doing 26.1 -> 26.2 -> 26.3 the same way (26.2 and
  26.3 by cherry-pick of the line before). 1.20.1 is to be cherry-picked from the 1.21.1 port commit.
  **(2) Yuushya Stage 2 (hooks-7.4 `aa1c7531` + later):** `setFurniture` joins a `reconnect` piece as it is placed
  (`joinFurniture`), `setHangingLantern` reads the map's `props`/`vary`, pools `cityworld:shop/<trade>/wares`,
  `shop/wares`, `shop/till` (`ShopFitter.tradeWares`, up to 4 racks a chunk along walls), a spawned block turned
  by its `facingOffset`. The table (`scripts/gen_yuushya_tags.py`, master) gained `join`, `tall` (its THREE-CELL
  pieces: fridge, vending machine, cars: `pos` bottom/middle/top one over another, only the middle has a model,
  one block alone is INVISIBLE), `stack` (goods shelves two high). His bookcase report: `bookshelf_*` is the
  bookcase, `decoration_bookshelf_*` a wall shelf.
  **(3) A screenshot rig for 1.21.1:** scratchpad `shot1211/` (its own dev client project; `shots-1211.sh` runs
  `run/shots.txt` in save `probe`; `showroom.py <shots.txt> <x> <z> <prefix> <block>...` builds a platform of
  blocks at y 280, each alone, in a run of three and stacked, `<block>!tall` for a three-cell piece). **A fresh
  run dir needs an `options.txt` with `onboardAccessibility:false` or the client sits at the first-launch screen.**
  Its world is a copy of the owner's `New World (17)`; mods: CityWorld 1.21.1 jar, Yuushya 2.2.3, Architectury.
  Under load the server lags the client: `wait 70` before a `shot`, not 25. NOT in git: copy it into
  `CityWorld-Cyberpunk/devtools/` if it is to be kept.
- **00:45, 2026-12-05: 7.4 is on `mc1.21.1` and in his `1.21.1` instance (`DEPLOYED-7345ee3e`).** Port commit
  `34975d50` (self-test PASS, 243 checks, with Yuushya + Cobblemon loaded; plans as before the port: MODERN
  `f29cd995`, APOCALYPSE `fa29df71`, CLASSIC `5be00684`, that bed's own), then `7a138941` + `7345ee3e` = Yuushya
  Stage 2 (hooks-7.4 `aa1c7531`, `dc672559`, `8ba06b67`; the Java by `git diff 246a1268..dc672559 -- src/main/java`
  applied three-way, the data by the generator). Probed on 1.21.1 (21 by 21 chunks, FAILED 0): couches
  left/middle/right, park benches joined, 765 hanging and ring lights all `face=ceiling`, goods racks and a till in
  the one apothecary, 98+20+31 condensers, 5 hydrants, 9 bins, 4 vending machines and a scooter as three cells
  each, 13 dishes, 30 posters. Seen on the rig (save `gen` = that probe's world): the couches joined, the park
  benches, the vending machines, the scooter, a hydrant, the apothecary's racks, a kitchen's cooker. **A facade
  spot counts a cliff as a wall** in a district's own wild chunk (a condenser on a hillside): the Yuushya wall,
  roof and alley files carry `"lots": ["structure", "road"]`. No fridge was placed in eight kitchens (the kitchen
  wants a wall seven long for one; not Yuushya's doing). **Helper agents running when written:** 7.4 to
  26.1/26.2/26.3; 7.4 to 1.20.1 (cherry-pick of `34975d50`); the cyberpunk mod to 1.21.1 (worktree
  `../CityWorld-Cyberpunk-worktrees/mc1.21.1`, branch `mc1.21.1`).
- **01:15, 2026-12-05: STOPPED HERE (usage limit). Read this first.** Done and in his `1.21.1` instance
  (`DEPLOYED-104b19af`): 7.4 on `mc1.21.1` + Yuushya Stage 2 + roads (hooks-7.4 `e72d9975` = `mc1.21.1`
  `104b19af`): `RoadKit` reads `#cityworld:road_kit/<ns>/<path>/<piece>` (half_line, broken_line, crosswalk,
  manhole, kerb) where a name finds nothing and turns a half line by the furniture map's `facingOffset`; a pooled
  lamp with `#cityworld:street_lamp/<ns>/<path>/post` is a head on that post. Yuushya's `asphalt` is in
  `fittings/road` (probe: 15,787 asphalt, 1,248 `road_marking_0`, 565 `road_marking_1`, 110 lanterns, FAILED 0;
  seen on the rig at night: centre line, crossing, lanterns). **The 1.21.1 self-test was NOT run again after
  Stage 2 or the road hooks** (it passed on the port commit `34975d50`).
  **Three helper agents were stopped mid-work, their results UNREVIEWED:**
  (a) `mc26.1` `054f0140`, `mc26.2` `bd62555a`, `mc26.3` `1c1690cd`: 7.4 port commits exist and the trees are
  clean, but the agent never reported: **whether each compiles and passes its self-test is unknown. Run
  `scripts/selftest-one.sh` on each and read the diff before trusting them.** They are at hooks-7.4 `246a1268`
  only: Stage 2 (`aa1c7531`, `dc672559`, `8ba06b67`, `e72d9975`) is not on them, nor on 1.20.1.
  (b) `mc1.20.1`: a `git cherry-pick 34975d50` is IN PROGRESS with 175 files changed and conflicts part
  resolved (it had got as far as ServerEvents, the Customize screen and the data maps). Finish it or
  `git cherry-pick --abort`.
  (c) The cyberpunk mod on 1.21.1: worktree `../CityWorld-Cyberpunk-worktrees/mc1.21.1` (branch `mc1.21.1`), 71
  files changed and NOTHING committed: mechanical renames under way, it does not compile. Not started: the mod
  on 26.x or 1.20.1. The brief each agent had is in the session transcript.
  **Yuushya, not built:** block cars, utility poles and wires, traffic signs and lights, windows, roofs, beds;
  `YUUSHYA-PLAN.md` does not yet record Stage 2 as built (PALETTES and CHANGELOG on hooks-7.4 do).
- **Morning 2026-12-05 (resumed): 7.4 is on ALL SIX lines; the cyberpunk mod is on 1.21.1.** The stopped agents
  were resumed and finished. **CityWorld 7.4 ports (each self-test PASS, FAILED 0):** `mc26.1` `054f0140` (patch
  applied with no conflict; one `ChunkPos.pack`), `mc26.2` `bd62555a` (Clipboard's paste processor kept that
  line's interface form), `mc26.3` `1c1690cd` (`worldRegistry`, `getStructureTemplateManager`, three loot tables
  rewritten in its dialect by scratchpad `port74/tools/loot263.py`), all three MODERN `c4b95b7c` APOCALYPSE
  `fd6df8c0` CLASSIC `5be00684`; `mc1.20.1` `6eec724c` (cherry-pick of `34975d50`; Forge's
  `DataPackRegistryEvent.NewRegistry` for the five new registries, loot in `loot_tables/` with `set_nbt` for
  dyed leather, `PaintingVariant.getWidth()/16`, the Bank plaza row kept under Mod support; same three hashes).
  **Stage 2 + roads on top of each** (the Java as one patch, the data by the generator; no conflicts, compiles):
  `mc26.1` `49dc18ed`, `mc26.2` `e51c467a`, `mc26.3` `93dc7e99`, `mc1.20.1` `80da4e12`; `mc1.21.1` `104b19af`
  self-test PASS (243 checks, with Yuushya loaded: its asphalt IS that bed's road now; plans unchanged). The
  four others' self-tests on those heads were running when this was written: see the next entry or re-run.
  NOT done on any line by anyone: a client look at the regrouped Customize screen, a `./gradlew build` on
  1.20.1 (no reobfuscated jar, no SRG check), fleet deploys.
  **The cyberpunk mod on 1.21.1:** worktree `../CityWorld-Cyberpunk-worktrees/mc1.21.1`, branch `mc1.21.1`, head
  `1f1aa9e` (LOCAL). Compiles, server starts clean with CityWorld `104b19af` (0 errors, the world type
  generates), client loads with no errors naming it; **seen on the 1.21.1 rig (save `cyber`): the city, neon
  signs, a zen garden with its holo tree, a kiosk with its lettering, trusses, by day and night.** In his
  `1.21.1` instance beside `DEPLOYED-104b19af`. What differs there (its report): no mannequin on 1.21.1 so a
  solid statue's plinth stands nothing (**his decision**), one icon per car design (no `select` item model),
  the car's glass drawn after entities by `RenderLevelStageEvent`, an access transformer for the neon sign
  font, `compat/Registers` and `compat/Turn` shims, `scripts/mc1211.py` (every generated file converted on its
  way to disk: `items/` -> `models/item/`, `light_emission` -> `neoforge_data`, recipe ingredients as objects).
  NOT exercised there: riding and traffic, sitting, kiosk trades, rats, video, the Steady lights pack.
  A helper agent is porting the mod to 26.1 -> 26.2 -> 26.3 (worktrees `../CityWorld-Cyberpunk-worktrees/mc26.x`).
- **Midday 2026-12-05: self-tests on the Stage 2 heads all PASS, FAILED 0** (`mc26.1` `49dc18ed`, `mc26.2`
  `e51c467a`, `mc26.3` `93dc7e99`, `mc1.20.1` `80da4e12` 232 checks; MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`,
  CLASSIC `5be00684`). **The cyberpunk mod on 26.x** (helper agent, LOCAL): `mc26.1` `101c1e3`, `mc26.2` `a421dc8`,
  `mc26.3` `952ffe9`; each compiles, starts a server with 0 errors and loads a client clean, BUT was run against
  CityWorld 7.3.1 jars; **re-run at 13:08-13:16 with the 7.4 jars (fresh world each, seed 8675309, the cyberpunk
  type): Done, 0 ERROR, 0 FAILED on all three** (scratchpad `cyber26-smoke.sh`). That run showed four new WARNs
  ("block tag #cityworld:shop/wares is empty or unbound", `shop/till`, `shop/<trade>/wares`, a `road_kit/` tag) on
  any world without Yuushya: `MaterialTags.load` now says nothing for `shop/`, `road_kit/`, `street_lamp/` (hooks-7.4
  `603b3e27`, picked: 1.21.1 `c73786aa`, 26.1 `b4e5f5d2`, 26.2 `0f40e1ad`, 26.3 `a76a6a6f`, 1.20.1 `bb073e89`;
  compiled, not self-tested: a log line). **Deployed 13:30:** those heads to `1.21.1`, `26.1.2`, `26.2`, `26.2.test`,
  `BoP+Cityworld`, `26.3`, `1.20.1  Forge` (1.20.1 jar reobfuscated: SRG names in `SpawnProvider`; all six jars
  scanned 0/0/0), hooks `603b3e27` + mod `b8777ea` to `CityWork-ReForged`; the mod's 26.x jars into `26.1.2`,
  `26.2.test`, `26.3`. That instance holds BOTH watermedia 3.0.2 and 3.0.3 (+ binaries 3.0.2 and 3.0.4): told him.
  What moved there: trades as data, neon signs as block models (26.2+), `logoFile` gone (26.2+), block codecs gone and
  the cable drawn on the leash shader, a `-local.toml` config, `scripts/dialect.py` (26.3). **1.21.1 statues: all
  holograms** (owner: "in 1.21.1 all holograms"; mod `mc1.21.1` `35304c2`, in his `1.21.1` instance). **The mod on
  1.20.1 Forge:** (see below) a helper agent was porting it from `mc1.21.1` (worktree `../CityWorld-Cyberpunk-worktrees/mc1.20.1`)
  when this was written: read the entry after this one, or that branch's log and PLAN.md "1.20.1" section.
- **Afternoon 2026-12-05, two finds from the owner's instances, both fixed and confirmed by him:**
  (1) **1.21.1 client out of memory at model bake** with the cyberpunk mod (crashed at 4 GB and 6.7 GB). **1.21.1
  (and 1.20.1) bake a multipart once PER BLOCK STATE with every part** (1.21.4+ once per definition): the eight neon
  signs are 6,144 states x 400 parts. Mod `mc1.21.1` `dd3d9f3`: `scripts/mc1211.py` turns a multipart past 50,000
  state-part bakes into variants over `neoforge:composite` models (`models/block/_mp/<block>/`). Rig heap after a
  full GC 6.1 GB -> 1.68 GB, signs shot before/after alike (scratchpad `heap1211.sh`, `signs-shots.txt`,
  `memtools/states.py` estimates any jar's state x part load). The 1.20.1 port agent was told (Forge's loader is
  `forge:composite`). (2) **26.3 wall kit stacked to the sky** (fire escapes past the roof and over the street):
  **26.3's `NbtUtils.writeBlockState` writes `{id, properties}`, earlier lines `{Name, Properties}`**, and
  `SpawnStructures.cells` read "Name" from `template.save`, so every template cell was empty and every piece "hung"
  from the one above. Fixed on `mc26.3` `aa2841a8` (also `Templates.solidCells` = the driveway kerb mask, and
  `stripAir` for a 26.3-saved .nbt); same seed: grates 950 -> 308, exactly 26.2's. In his `26.3` instance; self-test
  PASS on `aa2841a8` (242 checks, plans unchanged).
  **Any reader of a saved template/region palette on 26.3 must take a bare id string and `id`/`properties`**
  (`scripts/region_tally.py` now does, master `d99ddd59`). His `CityWork-ReForged` keeps only WATERMeDIA 3.0.3 +
  binaries 3.0.4 (he updated it; the 3.0.2 pair removed, `deploy_when_closed.sh` no longer re-adds it).
- **▶ Resume here (evening 2026-12-05): finish Yuushya, then 7.4.0. READ `YUUSHYA-PLAN.md` section 8 FIRST.**
  Owner: "I think cyberpunk is done - or at least ready. it needs 7.4.0 cityworld - and id rather not have yuu half
  done. so note plan - deep dive on yuu ... its roofs and electronics etc etc." Section 8 has the heads of every
  checkout and instance, the housekeeping (cyberpunk locker + ladder fixes `75297a48`/`1c69310f` to the mod's
  26.x and 1.20.1 branches; self-tests on the shop-facing heads; rebuild AND COMMIT the 1.21.1 shot rig, which was
  lost with the scratchpad), the deep dive (`YUUSHYA-INVENTORY.md` from the jar's blockstates, models and
  `data/yuushya/collision/`), and the build order: his two finds (the water dispenser wants `large_water_bottle`
  above it; `package_0/1` and `uncovered_package` are 12 px tall so crates stacked on them float), a roof kit
  (`roof_N` slope, `roof_corner_N_inner/outer`, `roof_ridge_N` in four colours, laid by `slopeRoof`, which today
  takes only stair-shaped `*_roof` blocks), appliances and electronics, beds, materials and windows, street poles,
  wires, lights and block cars. This afternoon's fixes, all in his instances: shop wares, racks and tills turned by
  the furniture map's `facingOffset` (`ShopFitter`; hooks-7.4 `557fd0a4`, picked to all five lines, NOT
  self-tested); `decoration_bookshelf_*` moved from `furniture/shelf` to `decor/wall` (master `02cdb93b`); the
  mod's dented locker out of neighbourhood houses (`DISTRICT_POOLS`, mod `75297a48`); the mod's ladders and
  fire-escape stairs drew vanilla's `ladder`/`outer_stairs` as their parent, which the Yuushya resource pack
  replaces (see-through): now their own elements (mod `1c69310f`, `scripts/fire_escape.py` `own_shape`). **A mod
  model must never take a vanilla shape model as its parent: a resource pack can replace it.** The 1.21.1
  slowness he saw was chunk saving while flying plus villager AI (server 128 ms a tick) and shaders (17 fps), not
  CityWorld or the mod. The 1.20.1 cyberpunk jar `e7d335d9` is in `1.20.1  Forge` (not run in game by me).
- **▶ Resume here (morning 2026-12-06): Yuushya Stage 3 is BUILT on all six lines (owner at bedtime: "work through
  all the yuu stuff and get is as good as you can for morning").** Read `YUUSHYA-PLAN.md` "Stage 3 as built" (it has
  the hook table and the numbers) and `YUUSHYA-INVENTORY.md`. Heads: hooks-7.4 `271706f0` + `8ce84109`; `mc1.21.1`
  `2ea7dd02`, `mc26.1` `d8e6d664`, `mc26.2` `a1589dfa`, `mc26.3` `766936e2`, `mc1.20.1` `a4c35575` (one commit
  each, the hooks by patch, data by `scripts/gen_yuushya_tags.py`); master `d4775b48` (table, plan, inventory),
  `57bb31f5` (`scripts/forge120-probe.sh`). New hooks for any mod: furniture-map `top` (the water cooler's
  bottle), a layout part's `"block"` (bed frame + mattress, a car's two halves), low pieces only atop a stack
  (`SupportBlocks.isLowPiece`), roof kits (`fittings/roof_kit`, `cities.lots.roofKits` 1/3), block cars
  (`fittings/block_car`, also half the bays a vehicle mod's real cars leave empty), spawn `pad` (his "vending machine
  looks perched"), **overhead lines** (`fittings/utility_pole` + `utility_pole/<ns>/<pole>/arm|wire`,
  `cities.lots.utilityPoles` 0.5, lower-built districts: the wire's `distance`/`facing`/`isend` laid as Yuushya's
  `CableBlock.updateDistanceFromPost` works them out; only a `CablePostBlock` is a post, the deployed service drop
  beside the pole is the crossarm) and **traffic lights** (`fittings/traffic_light` + `traffic_light/<ns>/<head>/post`,
  `cities.lots.trafficLights` 0.6, built-up junctions, on the two corners WITHOUT a street lamp: the lamp corners
  hold a ring of name signs). `Lots` has eleven fields. Yuushya's traffic signs are not used (60/90 only; no stop or
  dead end). Measured (1.21.1 21x21 chunks, FAILED 0): parcel-on-parcel 101 -> 0, fridges 0 -> 10, beds whole, 11
  poles / 90 wires (every span 0..7..0), signals at two junctions; 26.1 and 1.20.1 probed WITH Yuushya 2.3.0
  (downloaded from Modrinth into the scratchpad `dl-y261/`, `dl-y1201/`), FAILED 0, the same pieces placed.
  **1.20.1 + Yuushya cannot run in the dev runtime** (Architectury's SRG mixins): `scripts/forge120-probe.sh` runs a
  real Forge server. Seen on the 1.21.1 rig: poles with the wire sagging down a street, a signal facing its lane,
  roofs, cars in bays, the vending machine's pad, a bed, the cooler. Rig: `CityWorld-Cyberpunk-worktrees/mc1.21.1/
  devtools/shotmod-1.21.1/` (not committed in the mod's repo yet; its `run/mods` holds this build as
  `cityworld-stage3+mc1.21.1.jar`, the old one in `run/mods-aside/`; save `gen` is the probe world, `gen.old` the
  previous). The cyberpunk mod's locker + ladder fixes are on its four other branches (mc26.1 `77cc8d6a`, mc26.2
  `c5bf8897`, mc26.3 `8d7a4628`, mc1.20.1 `aeffd007`; on 1.20.1 git's rename detection put a generated tag edit on
  the wrong district: regenerate after any pick there). **Self-tests PASS on
  all six heads** (1.21.1 and 26.1 WITH Yuushya in `run/mods`, plans unchanged: 1.21.1 MODERN `f29cd995` APOCALYPSE
  `fa29df71` CLASSIC `5be00684`; the other five `c4b95b7c`/`fd6df8c0`/`5be00684`). **Deployed** (jars scanned 0/0/0;
  1.20.1 reobfuscated, SRG names present): `1.21.1` `DEPLOYED-2ea7dd02` (his Yuushya 2.2.3: the table checks clean
  against it), `26.1.2` `DEPLOYED-d8e6d664` + Yuushya 2.3.0 added, `1.20.1  Forge` `DEPLOYED-a4c35575` + Yuushya
  2.3.0 added (his Architectury 9.2.14 was there), `26.2`, `26.2.test`, `BoP+Cityworld` `a1589dfa`, `26.3`
  `766936e2`, `CityWork-ReForged` `DEPLOYED-hooks74-8ce84109` (by hand: `deploy-fleet.sh` would put master's 7.3.1
  there). **Next: his look** in `1.21.1`, `26.1.2`, `1.20.1  Forge` (a NEW world or unexplored ground: poles in
  neighbourhoods/lowrise/industry, signals at highrise/midrise junctions, roof kits, beds, cars in car parks); then
  7.4.0 (hooks-7.4 to master, bump, the release recipe) and the cyberpunk release.
- **▶ Resume here (afternoon 2026-12-06): issues #11/#12 fixed and ROOMS AS DATA built on all six lines, local.**
  hooks-7.4 `79f7346a` (stair/door keep-out, the Yuushya batch), `ee6c1f5f`+`7570f27d` (issue #12: Apocalypse
  overgrowth can be turned off; `CityWorldSettings.styleForcedOvergrowth` keeps pre-7.4 worlds and the twins as they
  were), `7d3c58ab` (**`cityworld:room`**, `worldgen/RoomFiles`: format in PALETTES "Rooms as data", what differs from
  the plan in `ROOM-TEMPLATES-PLAN.md` "As built"; `treasures.interiors` {clutter, pets, roomFiles}; pool
  `decor/pet`, Yuushya's four cats + fish tanks; four Yuushya room files from `gen_yuushya_tags.py` `ROOMS`). Lines:
  1.21.1 `94cb8359`, 26.1 `35c0e78c`, 26.2 `afbfd071`, 26.3 `560d7bce`, 1.20.1 `ab83e312`. hooks-7.4 self-test PASS on
  the room code (plans unchanged, `rooms.files` 0 without Yuushya); self-test `checkRoomFiles` proves the room frame
  against vanilla's template rotation. Measured on 1.21.1 + Yuushya (21x21 chunks, FAILED 0): 59 kitchenettes, 211
  meeting rooms, 350 studies, 241 lounges; 24 pets, every colour. Reply drafts in the session scratchpad
  `replies/issue11-reply.md`, `issue12-reply.md` (the owner posts). Owner's answers: room files apply to old worlds,
  new `for` names, the #11 reporter helps after release. Terrarium highways over raised rivers (issue #12): 7.4.1.
  **Then:** a building kind may name its own interior (`"floors": ["yourpack:lab"]` = only the room files `for` it:
  `Rooms/Populators/FileRooms`; BUILDINGS "Your own kind of interior"; probed with a test kind, 3-4 lab rooms a floor),
  hooks-7.4 `21e9d583`; lines 1.21.1 `1daf2f9b`, 26.1 `c78509bd`, 26.2 `531e9f64`, 26.3 `63e139ad`, 1.20.1 `d12be3b5`.
  Self-tests PASS on all six on the room commits (plans unchanged; 1.21.1 and 26.1 `rooms.files` 4 with Yuushya); the
  FileRooms commit after them is compiled and probed only. Deployed: those heads to `1.21.1`, `26.1.2`,
  `1.20.1  Forge`, `26.2`, `26.2.test`, `BoP+Cityworld`, `26.3` (jars scanned 0/0/0, 1.20.1 SRG 49),
  `CityWork-ReForged` `DEPLOYED-hooks74-21e9d583`. **Cyberpunk mod:** README + 26 screenshots (`screenshots/`, the
  owner's), dev-tool paths from the environment, and on 1.21.1/1.20.1 a hover car's glass drawn at once under a
  shader pack (`client/Shaders`: Iris/Oculus re-draw entities for shadows and the deferred pane landed in the sky);
  pushed to the private GitHub repo; the glass fix in his `1.21.1` and `1.20.1  Forge` instances, NOT yet seen with
  shaders. The owner says the `art/` folder may go public.
  **Then (his look, glass confirmed right under Complementary):** Yuushya block cars were two halves drawn into each
  other (each half's model is three cells round its block: `part_b` now `back: 3`, the car 3 wide by 6 long, front
  block on the bay's first row so its back meets the aisle and the nose reaches over the edge cell, cleared of verge
  plants; the mall sign moved from (1,1), inside the first bay, to (0,1)); traffic-light and utility posts stood half a
  block over the cyberpunk look's slab pavement: `RoadLot.footing` puts the lamp posts' smooth stone under any post
  whose cell has no whole top. Probed on 1.21.1 + Yuushya (FAILED 0): 5 cars whole of 5, 9 posts all on smooth stone.
  Heads hooks-7.4 `fa561d40`, 1.21.1 `42b13ea7`, 26.1 `1d3faac8`, 26.2 `66f3927d`, 26.3 `4a36c803`, 1.20.1 `81fad2e0`
  (not self-tested: road dressing and the car park only), all deployed; master `bdf25967` (the table).
- **Night of 2026-12-06/07 (his 1.21.1 look, save `New World (21)`): hooks-7.4 `7e874704` + `b92f39dc`; lines 1.21.1
  `22522488`, 26.1 `156bee4e`, 26.2 `bc6e3589`, 26.3 `dc330925`, 1.20.1 `d9cec64b`; master `76a73b50` (the table); all
  deployed (`CityWork-ReForged` `DEPLOYED-hooks74-b92f39dc`; stamps live in each instance's `mods/`).** A floor cell with
  no ceiling over it is claimed (`BuildingLot.claimOpenSky`: a rounded corner's porch, a strip past a wall), and the shop
  fitter's cells must be roofed (`ShopFitter.roofed`, `SupportBlocks.isSturdyBottom`); `RegisterRoom`'s quartz-stair till
  is a `#cityworld:shop/till` piece where one exists; glasshouse/barn double doors drawn from cell 8 (cell 8 is a post,
  drawn over the leaf); **overhead lines through junctions and bends** (`junctionLines`, `armAlong`, `layWire`: straight
  over a crossing, a pole on the NW corner in the lamp's place where a line turns, east-west lines one block above
  north-south), `cities.lots.utilityPoles` 0.5 -> 0.7; Yuushya: toilet alone (cistern built in), no washing machine
  (1.5 x 2 cells), awnings `facade:4-4`. Probe 1.21.1 + Yuushya (21x21, FAILED 0): pole columns 11 -> 45, wires 90 -> 267,
  runs up to 31 through junctions, 0 vanilla tills, awnings at y 68. **Trap: `new SurroundingRoads` on a lot that is not a
  road NPEs (`getNeighborPlatLots` is null there)** and the probe died at its first wire. Self-tests PASS on 1.21.1 and
  26.2 (plans unchanged: `f29cd995`, `c4b95b7c`); the other lines compiled and built only. Kerb cars: his save holds 147
  hover cars, 21 at kerb spots in 32 platmaps (the mod's 3 a platmap at 0.6; villagers drive them off); his instance has
  no vehicle mod, so the hover car is the only one. Not seen in a client: any of it.
- **2026-12-07 morning (his 1.21.1 look: overhangs, posters, graffiti, kerb cars, sporadic lines): hooks-7.4 `6d0a030c`
  `297de04f` `10248934` `66a0aaae`; lines 1.21.1 `d081caf2`, 26.1 `5bb0f657`, 26.2 `9a95e278`, 26.3 `989df018`, 1.20.1
  `cac85160`; master `68061642` (table); mod main `928e32a1`, mc1.21.1 `a33b9e6d`, 26.1 `d16a9442`, 26.2 `ddc5efaf`, 26.3
  `2b29ebf5`, 1.20.1 `1c90bf8d`. In his `1.21.1` instance (`DEPLOYED-d081caf2` + the mod `a33b9e6d`); nothing else
  deployed.** Indoors = roofed AND walled: a walk along the floor any of four ways meets a wall before it leaves the
  ceiling (`BuildingLot.claimOpenSky`, `ShopFitter.roofed`): a ledge under the outset floor above took a shop's counter
  and racks. A spawn file's block whose furniture map has `spread` hangs only with wall behind all its picture
  (Yuushya graffiti 3x3; table key `picture`). Yuushya posters `lift=1`. **Settings `cities.lots.utilityPoleDistricts`
  / `trafficLightDistricts`** (`Lots` has thirteen fields). Probe `survey:buildings` counts road chunks with lines by
  district: on a cyberpunk world (41x41 platmaps) 46% of straight streets in the six line districts, none in the
  1,016 platmaps of midrise/highrise/municipal/shopping/park, 17% overall; the mod now adds midrise. Mod: **graffiti**
  (`scripts/graffiti.py`: a plate on its wall, twelve 32-px tags as a blockstate variant list, a CLUTTER row
  own_model; spawn files `slum_graffiti*`, `alley_graffiti`, `midrise_graffiti`), kerb cars `streetVehicles` 10 at
  odds 1. Probe 1.21.1 + Yuushya + the mod (21x21 chunks, 0 FAILED): 486 graffiti, 1 Yuushya graffiti, posters at
  y 67, 109 pole columns / 633 wires; 17 kerb and car-park vehicles, 16 of them IV's (IV is in that bed and shares the
  kind "car"). Self-test PASS on hooks-7.4 `66a0aaae` (plans unchanged). On the mod's 1.21.1 branch the regeneration
  turned kiosk and market_stall into composite variants (`mc1211.py`'s multipart limit; they were stale since
  12-05): not seen in a client. The 1.21.1 probe bed's `run/` is on the cyberpunk type with the mod in `run/mods`
  (set `level-type=cityworld\:city` and move the mod out for a self-test).
- **Queued after the cyberpunk mod (owner, 2026-11-24): police stations and fire stations** (BUILT 2026-11-26 as
  building kinds, see above; read
  `BUILDING-DATAPACKS-PLAN.md` first).
- Next: the owner's first look at the world type in a client (nothing of the mod has been seen in game by this
  session), then PLAN.md's hook list (trim palette part, schematics from a mod jar, condition by district,
  furniture by look/district, shop kinds as data, spans between lots), and his new ideas (holographic blocks,
  player statues from skins).

**▶ (2026-11-23 overnight, before the release): palettes by biome, the Biome Palettes add-on, schematics by biome and the
Terrarium Expanded spawn — BUILT on all six lines for 7.3.0, unreleased, nothing pushed.**
- From GitHub issues #9/#10 (owner posted both replies 2026-11-22; **Abyssia #10 is on hold**, its deep sea needs
  its own generator class). Owner's asks: biome palettes as a separate mod, one palette per building, every modded
  biome covered, and a schematic sidecar `Biome:` with part-matching.
- **`worldgen/BiomeMatch`**: ONE biome list for themes and for a schematic's `Biome:` line — exact id, `#tag`, a
  word (any mod's biome with it in its name), a `*` pattern, `!` to exclude. **`worldgen/BiomeThemes`**: registry
  `cityworld:palette_theme` (`{ "biomes": [...], "priority": 0, "theme": "..." }`), bound at level load; a biome
  goes to the theme that lists its exact id, else the higher priority, else the first file id (a tag is NOT above a
  word: with five biome mods loaded the mods' tags stole biomes). A building reads
  `#cityworld:palette/biome/<theme>/<part>` before the style's and the general palette; the street's picks went to
  `Palettes.pickWorld` (one per world, unthemed). `CityWorldGenerator.buildingBiomeAt`: CityWorld land = the
  chunk's biome at natural ground; vanilla land = the biome at the city's centre; a twin asks its source (26.3:
  `createResolver(vanillaOverworldClimate)`). `PlatMap.footprintInBiome` gates a limited clip, which is placed by
  scan. Ships EMPTY (self-test `checkBiomeThemes` fails with a theme installed: keep the add-on out of `run/mods`
  for a self-test). F3 shows `palette theme`; `-Dcityworld.diagnostics=true` logs every biome's theme; probes
  `find:theme:<name>` (`-Dcityworld.probe.min`) and `survey:schematics` (biomes of limited clips).
- **Add-on `packs/biome-palettes`** (`cityworld_biome_palettes`, needs `[7.3,)`; `./build.sh --test` makes a
  `-test72` jar that loads beside 7.2.x): ten themes from `gen.py`'s tables; `gen.py --check <harvest.json>`
  simulates assignments (harvest = `{namespace: {biome: …}}` from mod jars). **No base stones in a palette** (stone,
  andesite, diorite, tuff, deepslate: vanilla's ore pass replaces them). Its own CurseForge project is **1826195** (owner made it
  2026-11-23, signed the themes off in game); tag `biome-palettes-<version>` uploads there (`curseforge-addons.yml`).
- **Measured:** desert district 35/37 buildings themed (sandstone family dominant); vanilla-land desert city 39/39
  and boreal 46/46; a `Biome: desert, badlands` schematic placed 12 times, all in `minecraft:desert`, a tag-limited
  one 22 times in its two biomes, the control 52; with Biomes O' Plenty + Terralith + Regions Unexplored +
  Dreamwoods + Nyctophobia together on 1.21.1, 233 of 356 biomes take a theme and every difference from the
  word-only simulation is a mod's own tag being right; add-on loads on Forge 1.20.1 (`tags/blocks/`) and 26.2 (BoP).
  **Not seen built:** badlands, coastal and blossom — no platmap within 6,400 blocks of seed 8675309 has six
  buildings in any of them on CityWorld land (cities sit in the lowland band), nor a badlands city on vanilla land;
  their 56 block ids all exist on every line (checked against each version's block loot tables).
- **Terrarium Expanded** (1.21.1 + 1.21.11 only; `world.packPreset "terrarium_expanded:earth"` + vanilla land):
  it forces the spawn on EVERY start, to block 0,0 for a generator it does not know (open sea).
  `worldgen/TerrariumBridge` (reflection) + `CityWorldServerEvents.onCreateSpawn`/`onServerStartedSpawn` (LOWEST)
  put it at the preset's own point (6034, 63, -81). The 8-minute first start was vanilla's spawn search generating
  ocean chunks at 0,0, each asking the highway planner for ~250 city cells (2048 blocks each) of remote tiles:
  1.21.11 now starts in 3 s and pays at the first chunks (6.5 min / 430 MB cold at `highways.reach` 3; 3.5 min /
  170 MB at reach 1; 36 s warm); 1.21.1 (spawn chunks) starts in 114 s at reach 1. `Highways.prejudge` logs once at
  30 s+. **Terrarium's `io.shared_tile_threads=32` made its tile server drop connections: do not recommend it, and
  do not run cold starts in a loop against it.** 1.20.1 has the bridge class but not the handlers (no Terrarium
  there, and it already has an `onCreateSpawn`).
- **The owner's first Earth (2026-11-23 afternoon), every report reproduced on the dev server with his seed 1234
  and his tile cache (copy `Instances/<x>/cache/terrarium_expanded` into `run/cache/`: no downloads), then
  regenerated fixed** — commit `24c0c168` (+ picks). **Terrarium ends `applyCarvers` with
  `EarthTerrainEnvelopePostProcessor.enforceChunk` + `InlandWaterChunkPostProcessor.fillChunk`**: blocks above its
  ground cleared, water refilled to the level of the ground it remembers. So (1) highways, drawn at fill, lost
  slabs/bridges and flooded → `drawHighways(.., again=true)` after vanilla's carvers when
  `TerrariumBridge.isEarth`, draining the cut (outermost row: sources → stone); (2) city-patch chunks the city had
  lowered filled with water → on the Earth `applyCarvers` returns for any chunk `citySites.influencing` a city.
  General vanilla-land fixes found the same afternoon: `sweepHighways` relays a deck a lake feature cut (air,
  fluid or base stone at deck y) and turns lava at deck level beside it to stone; `PlatMap.populateRoads` no
  longer paves a ROUNDABOUT centre with the highway's exit street (7.0 bug); `ClimateZone.at` uses the real
  biome on vanilla land (`generator.vanillaLand`, `Biome.getBaseTemperature` + `getModifiedClimateSettings()
  .downfall()`): a park lay under snow in a jungle; `world.packPreset` is read through the twin (`4e69155b`).
  How it was found: log the cell after each stage (fill, surface, carvers) — the slab was there after surface and
  gone after carvers; `javap -p -c` on the mod's mixin named the two post-processors. **Highway writes bypass
  `-Dcityworld.watch`.** Not done: bridges over Terrarium's inland water (needs its water levels at plan time);
  Owner re-tested every spot in a new seed-1234 world: "all great", and the one-block
  step where a city street met the highway (2597,-2634) is "now a slab". Biome Palettes signed off in game. Gates on
  these heads: six self-tests PASS, `--compare` five-way agrees.
- **Evening, same day (2026-11-23), three more for 7.3, on all six lines:**
  (1) **Customize "Terrain from"** (`7b74e3c5` + `44300b69`): a row under Land lists every world preset whose
  overworld is a `NoiseBasedChunkGenerator` (`CityWorldClient.terrains`, names through `Language.has`: `I18n.exists`
  is gone on 26.2+) and sets `world.packPreset`; one that is not multi-noise switches Land to vanilla; Terrarium's
  Earth sets the new **Highway reach** dial to 1. The owner used it (his `te_apoc` preset).
  (2) **7.3's structure defaults** (`c2e70848`; owner: wild-only "stops the gappy ness", and "structures all to
  default on except mineshafts"): `structures.wildernessOnly` and the new `structures.placeAll` are
  `Optional<Boolean>`, unset = by the world's age: on when `CityWorldChunkGenerator.wideStructures()` — stamp
  `made_with` >= **73** (`MADE_WITH` is now 73 = 7.3; 7 still gates oceans/highways) AND
  `Structures.wideStyle` (MODERN, APOCALYPSE, CLASSIC, DESTROYED, SPARSE: the styles that are a terrain keep the
  tag, unmeasured there). Old worlds re-read the same settings entry, so the default could not simply flip: their
  half-built platmaps plan around structures. `StructureBase` TAG / WIDE (all but `#cityworld:off_by_default` =
  mineshafts, unless `#cityworld:allowed` holds the set) / EVERY (vanilla land); `StructureChoices.Entry.as(base)`
  feeds the Structures page; `/cityexport` and the settings example write both resolved. Self-test
  `checkStructureDefaults`; **`checkForecast` and the ancient-city check now look only where a kept-out set may
  start** (the city round spawn has none: the first run failed "no structure start to compare"). Plan hashes did
  not move. A pack with its own world preset keeps its old stamp (ZARP: tell its session before it restamps).
  (3) **A mall past the city's edge on vanilla land** (`69fb6b80`; his seed 1234, chunk -58,57): outside the disc
  `findPerciseY` answers street+1, which passes `isLevellableLots`, so a mall was planned across the edge and
  built only inside it. `CitySites.spillSite` (as far as the ring can ease the rise back: 104 blocks on flat
  land; no river, no water), `Mall.onCityGround` in `fits` and the car parks, `PlatLot.buildsBeyondCity`,
  `isBuiltLot` -> `isSpillLot`, `shapeCityGround` levels under it and eases around it (`groundBeside`). A first
  cut at a fixed 64 blocks refused that mall outright: measure the refusal reasons before choosing a limit.
- Commits: master `d4c06713` `d0667f48` `482ee6b9` `382ae23d` `094255a8`; 1.21.1 `0f5f634d` `1bf1a1df`; 26.1
  `e14e9e4d` `6ede218d`; 26.2 `9ce97260` `fdacd735`; 26.3 `dc69efd3` `6e84ae29`; 1.20.1 `6535bf7f` `14b41fbb`
  (ported by patch, not cherry-pick: master's self-test held its checkout). Gates so far: six self-tests PASS on
  those heads, `--compare` five-way agrees (MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0`; 1.21.1 by its Cobblemon),
  master jar scan 0/0/0. Docs: PALETTES "Palettes by biome" + reference rows, EXAMPLES 13, SCHEMATICS `Biome`,
  BIOMES "Terrain mods (vanilla land only)", CHANGELOG 7.3.0 (unreleased); `gen-wiki.sh` dry run clean (+149).
- Deployed for the owner's look: `1.21.1` `DEPLOYED-1bf1a1df`, `CityWork-ReForged` `DEPLOYED-094255a8`,
  `BoP+Cityworld` `DEPLOYED-fdacd735`, `1.20.1  Forge` `DEPLOYED-14b41fbb`, each with
  `cityworld-biome-palettes-1.0.0-test72.jar` (remove it when the real 1.0.0 goes in). A follow-up draft for issue
  #9 is in the spike worktree's `spike-notes/replies/issue9-followup.md` (that worktree,
  `../CityWorld-ReForged-worktrees/spike-biome-palettes`, is otherwise superseded and can go). Next: the owner's
  look, then 7.3.0 + the add-on's release (its CurseForge project first).

**▶ Resume here (2026-11-21): v7.2.1 is RELEASED — issue #8 (SporeWithin hang) fixed.**
- Tag `v7.2.1` at the master bump `f5bcbccc` (docs `9e86f54b` before it; branch bumps 364af169/bd00c25c/e490752b/
  a877c3b1/5c63f710), GitHub release with six jars (`--latest`), CurseForge 9732192–9732199 (run 44905318041; 1.20.1 =
  Forge), fleet `DEPLOYED-v7.2.1` on 11 (ZARP opts out), wiki unchanged (nothing to publish). Gates: six PASS + compare
  five-way on the fix heads, CI 44903438979 green on the bump heads, scan 0/0/0 after the synthetic positive read 2/1,
  1.20.1 SRG 49 in SpawnProvider. The owner posted the issue #8 reply (2026-11-21).
  SporeWithin has no issue tracker: a private message to its author (the bug, why `hasChunkAt` misses it, ocean ruins
  hit it in vanilla, fix `if (!(event.getLevel() instanceof ServerLevel)) return;`) was sent by the owner
  (2026-11-22); the author thanked them and released SporeWithin with the fix. Next: nothing queued.

**▶ (2026-11-21, before the release): issue #8 (SporeWithin hang) FIXED on all six lines.**
- A worldgen baby zombie's `finalizeSpawn` (no group data) can build a chicken and finalise it as `JOCKEY`: a nested
  FinalizeSpawnEvent that SporeWithin (filters STRUCTURE/CHUNK_GENERATION/SPAWNER, not JOCKEY) answered with
  `mob.level().getHeight` from the worker → `Level.getChunk` joined the server thread waiting on that chunk (Chunky).
  `SpawnProvider.finalizeGenerated` passes `ZombieGroupData(baby roll, false)`. Self-test `spawn.jockeys`: 4000 zombie
  villagers through it (old code 5/4000, fixed 0 on all six; 1.21.1 run with Spore + SporeWithin 1.3.0 loaded). Master
  `7139248b`, 1.21.1 `8c9eb28f`, 26.1 `b8bb9640`, 26.2 `09a70c85`, 26.3 `2de69d93`, 1.20.1 `0e94d3fc` (26.2+ need
  `EntityTypes.*`). Six PASS (26.1's first run hit the 60 s watchdog in subway planning beside another self-test; alone
  it passed); compare: five agree, 1.21.1 by Cobblemon. CHANGELOG 7.2.1. Issue reply draft in the session
  scratchpad `issue8/reply.md`.

**▶ Resume here (2026-11-20): the add-ons are on CurseForge, and releases announce themselves.**
- The three add-ons have their OWN CurseForge projects (approved 2026-11-20): Neutral Palette 1814778
  `cityworld-neutral-palette`, LootLinker 1814804 `cityworld-lootlinker`, All Vanilla Structures 1814818
  `cityworld-all-vanilla-structures` (Mods, not Data Packs). `.github/workflows/curseforge-addons.yml` +
  `scripts/curseforge-upload-addon.sh` upload an add-on tag's ONE jar there (all six MC versions, Forge + NeoForge,
  CityWorld required); never to CityWorld's project. Descriptions to paste: `packs/<addon>/CURSEFORGE.md`. The
  `lowcodefml` warning stays (1.21.1's FML 4 requires `modLoader`). Docs link CurseForge first.
- **Release announcer**: https://github.com/Sablednah/release-announcer (`../Release-Announcer`, its own README/SETUP):
  polls all 20 of the owner's mods every 30 min and posts new releases to Bluesky, Mastodon, Tumblr, Facebook,
  Instagram, Threads (no X: it charges), plus a "Ko-fi: …" paste issue. LIVE; 7.2.0 was the first post. A release
  note `<!-- announce: skip -->` keeps one quiet. Memory `release-announcer.md` has the Meta token traps.
- `CURSEFORGE.md` gained "Three ways in" (`/cityworld`, world type, `level-type` on a server) and lost the 7.0.0
  headline (folded into the body). **The owner pastes it** into the CurseForge page. Next: nothing queued.

**▶ Resume here (2026-11-18): v7.2.0 is RELEASED — trains in the subway, and LootLinker.**
- Owner: "curve lockups not happening now - so lets get this out the door". Tag `v7.2.0` at the master bump `db5cd135`
  (docs `93f6a607` before it; branch bumps 5d3a7e39/3395f5cf/f19ffd34/fa5efb05/b4fabf71), GitHub release with six jars
  (`--latest`), CurseForge 9683262–9683267 (run 44312027856; 1.20.1 = Forge), fleet `DEPLOYED-v7.2.0` on 11 (ZARP opts
  out), wiki pushed (+100 lines). **LootLinker 1.0.0** is its own release `lootlinker-1.0.0` (jar requires `[7.2,)`;
  never on CurseForge), v7.2.0 set back to latest after it. Gates: six PASS + `--compare` five-way on the final heads,
  CI 44308432624 green on the bump heads, scan 0/0/0 after the synthetic positive read 2/1, 1.20.1 SRG 402. **The owner
  pastes `CURSEFORGE.md`** (7.2.0 headline, the LootLinker add-on section, four Works-with rows) and replies to the
  loot commenter with the LootLinker link. Next: nothing queued.

**▶ Resume here (2026-11-18 overnight): the exploring pauses were the bend smoothing — fixed on all six lines, unreleased.**
- Owner: "taking awhile to load chunks ... a good 10-15 second pause". Forty jstacks of the running game put the server
  thread in `Level.getChunk` under Slash Rails' `Clearance.compute` under `RailSmoothing.drain`: `RunService.smooth`'s
  clearance reads one block round every rail, a run stopped at the loaded edge ends on a chunk edge, so it read (and
  the server generated) the next chunk, whose own bends did the same — 48 chunks for one bend. `RailSmoothing.smooth`
  now takes the mod's steps (`RunDetector.detect` with a stop predicate "surroundings not loaded or in another run",
  `Clearance`, `SmoothRunRegistry.add`, `curve`, `Platform.sendRuns`); a bend waits for its four neighbours, is queued
  again on ANY full chunk load (disk too) of itself or a neighbour, retries a minute. Self-test `subway.bend.loads`
  (a `ChunkEvent.Load` with `RailSmoothing` on the stack; a before/after set read 0 on the old code — proved at 48)
  and a 3-minute wait for the five chunks (1.21.1 with Cobblemon took ~4). Master `c9aab3b5` `b1d3c6f5` + docs; six
  PASS on final heads (1.21.1 `79ee2bf2`), compare five-way. Owner's 1.21.1 `DEPLOYED-79ee2bf2`. Also: owner
  confirmed the Railcraft corners ("flowed perfectly") and LootLinker (Railcraft steel sword from a vault office roll);
  "Network Protocol Error" clicking a loco = spectator mode, Railcraft's bug. Nothing pushed. Next: the owner's look
  (explore new ground over the subway: no pauses), then 7.2.0 + LootLinker release.

**▶ Resume here (2026-11-16 evening): the owner's train look, and LootLinker — built on all six lines, unreleased.**
- Owner's screenshots: (1) **mine stairs cut the subway**: a level's "going up" stairs climbed into the level the subway
  had blocked (`Subway.blocksMines`) and cleared a trench through its floor and rails; now both stair directions ask
  `blocksMines` of the level they reach (`PlatLot.generateVerticalMineLevel`; reproduced and fixed by probe on the
  owner's seed -8089239306972652689, chunk 3,-1, x 54). (2) **Railcraft bends drawn in twisted bits under Slash
  Rails**: Slash Rails meshes a non-vanilla rail with its model's PARTICLE sprite, and Railcraft's corner models
  (parent `rail_curved`) take `#rail` = the curved texture. CityWorld ships the six corner models with only
  `"particle"` set to the straight texture (26.x copies without `render_type`, like Railcraft's own), plus a
  `railcraft` optional `ordering="AFTER"` dependency (Forge: `mandatory=false`). Not verifiable headless — the owner's
  look. Upstream bug is Slash Rails'.
- **`cityworld:linked_table`** (`Support/LinkedTableLoot`): rolls a table AS ITSELF into a CityWorld container (a
  nested `loot_table` entry and `neoforge:add_table` roll RAW: loot mods add by modifier, every one in the owner's
  instances). Fields `targets` (CityWorld's own list, so one JSON reads on every loader: the table-id condition and
  26.3's condition key differ), `table`, `chance`, `max_stacks`. Per-line API: 1.21.1 `getParam`/`net.minecraft.Util`;
  26.1/26.2 `(conditions, priority)`; 26.3 `Optional<Holder<condition>>, priority` + `getOptional`; 1.20.1 Forge
  `Codec`, `ResourceLocation` table, `getResolver().getLootTable`. Loaders: 1.20.1/1.21.x read a list file, **26.x
  loads every file in `loot_modifiers/`** — the add-on's two list files carry `neoforge:conditions [neoforge:never]`.
- **LootLinker add-on** `packs/lootlinker/` (`gen.py` writes the 25 links, `build.sh`, data-only `lowcodefml` jar, one
  for every line, requires CityWorld `[7.2,)`; test beds use `scratchpad/lootlinker-test/…-test71.jar` with `[7.1,)`
  until the bump). Its own GitHub release, never CurseForge (memory `cityworld-addon-jars-not-on-cf.md`). Self-tests
  `loot.linked` (1.21.1: Farmer's Delight 662 + Railcraft 148 linked, 0 raw; Cobblemon edits the table itself, so shows
  both sides) and `loot.lootlinker` (links fire on mine/vault_floor3/shop_butcher on all six lines).
- Website session's two doc reports fixed (`b8469e91`): `/cityfind lot pokecenter|gym`; Cobblemon full on 1.21.1,
  partial on 1.20.1. Six self-tests PASS on final heads (master `b8469e91`, 1.21.1 `2e498cc4`, 26.1 `fe443a1d`, 26.2
  `ee40a531`, 26.3 `bef4d275`, 1.20.1 `592dae9d`), `--compare` five-way agrees (1.21.1 by Cobblemon). Owner's 1.21.1
  instance `DEPLOYED-2e498cc4` + Improvement Minecarts + the LootLinker test jar. Nothing pushed. Next: the owner's
  look (bends with Slash Rails + Railcraft, a mine near the subway, a few chests), then 7.2.0 (+ LootLinker release).

**▶ Resume here (2026-11-16 overnight): an ELECTRIC subway with Railcraft Reborn, built on all six lines — `TRAINS-PLAN.md` §7.**
- Owner at bedtime: *"have a try at the electric line over night - answer your queries with tests - and then build the
  best result. If theres a way to recharge we can built into the station somehow"*. Built: with
  `#cityworld:fittings/rail_electric` filled (Railcraft's `electric_track`) and `subways.electric` on (default), a line
  that is not a ruin is all electric track (pools `rail_electric`, `_booster`, `_buffer_stop`, `_stop`; pickers never
  fall back to plain rail, which would split the grid), two `fittings/rail_battery` (nickel-zinc) at each hall's
  middle-pillar feet, one against each track (BESIDE a rail connects, UNDER one does not), fed by `Support/Substations`
  at `subways.stationCharge` 20/tick (1.21.1 `IEnergyStorage`; 1.21.11/26.x `Capabilities.Energy` + `Transaction`;
  1.20.1 Railcraft's `Charge` API by reflection), and parked `#cityworld:subway/electric_locomotive` with a MINECART
  yaw (`atan2(dz,dx)`; a mob yaw stood it across the track). Every question answered by probe on 1.21.1 (§7 table):
  lazy network registration needs nothing at worldgen, a 226-node grid per station, a started loco runs at 6 b/s and
  rides a smoothed bend, no shock, survives a restart; the locking track does not hold a running loco. **Probe trap:
  an empty level stops ticking entities 300 ticks after emptying — `level.resetEmptyTime()` in every probe wait.**
  Master `695a2f25` `cf1d2079` + docs; picked to the five lines (26.x `ChunkPos.x()`/`pack()`, 1.20.1 Forge events +
  `tags/blocks/`, `tags/entity_types/`). Railcraft exists for 1.20.1/1.21.1/26.1 only; it is now in `mc26.1/run/mods`
  (26.1's self-test `subway.electric` reads track live), and 26.x test beds' `run/server.properties` now say
  `pause-when-empty-seconds=-1`. Self-tests PASS: 1.21.1 `587e86f6`, 26.1 `69f343cb`, 26.2 `13451f4e`, 26.3
  `c5f6f3f9`, master `cf1d2079`, 1.20.1 `1261b318`; `--compare` five-way agrees (MODERN `c4b95b7c`, APOCALYPSE
  `fd6df8c0`, 26.1 with Railcraft included: the electric line changes no plan; 1.21.1 differs by its Cobblemon). Deployed to the owner's `1.21.1` instance `DEPLOYED-587e86f6` (that instance has
  Slash Rails but not Railcraft: add `railcraft-reborn-1.21.1-1.2.17.jar` to see the line). Issue reply draft updated
  (scratchpad `trains/issue7-reply.md`). Nothing pushed. Next: the owner's look, then 7.2.0.

**▶ Resume here (2026-11-15): issue #7 train mods BUILT on all six lines, unreleased — `TRAINS-PLAN.md`.**
- Owner: *"see what we can add support in for"* (Slash Rails, Improvement Minecarts, Railcraft Reborn, Choo Choo).
  Built: subway bends are staircase arcs in a rounded tunnel (Slash Rails smooths 160/192 rails, none tight; self-test
  `subway.bend`, proved failing with one rail removed per curve); track from `#cityworld:fittings/rail*` (Railcraft's
  five, optional; `Support/Railway`); Improvement Minecarts stops (lapis/gold + station-name sign, `subways.stops`,
  mod id or its `tick` function); Choo Choo parked trains (`subways.oddsOfTrain` 0.5, `trainCarriages` 2, entity tags
  `#cityworld:subway/locomotive|carriage`, coupled by `Support/TrainCouplings`; a carriage needs `PassengerNose` +
  `TwoSeatVersion` NBT). **A headless dedicated server with nobody on stops ticking after 60 s
  (`pause-when-empty-seconds`, 1.21.2+): master's `run/server.properties` now says -1.** Choo Choo needs NeoForge
  21.1.256+/21.11.45+ (`ORG_GRADLE_PROJECT_neo_version` for a probe; out of `run/mods` for a self-test). Master
  `8838d255` `0f000d7f` `44562d82` + docs; picked to all five lines (drift: `ResourceLocation`, `ITEM.get`,
  26.x `entityTags()`, 1.20.1 Forge events + `tags/blocks/`, `tags/entity_types/`). Reply draft for the issue in the
  session scratchpad `trains/issue7-reply.md`. Gates: six self-tests PASS on the final heads (1.21.1 `8409c56f`,
  26.1 `4eb898de`, 26.2 `4c3a0760`, 26.3 `eab666fc`, 1.20.1 `182b9bae`), `--compare` five-way agrees (MODERN
  `c4b95b7c`, APOCALYPSE `fd6df8c0`; 1.21.1 differs by its Cobblemon, as at 7.1.0); Improvement Minecarts' 1.21.1 jar
  fails the parse gate on its own `iron_chain` predicate, so it stays out of `mc1.21.1/run/mods` for a self-test.
  Deployed to the owner's `1.21.1` instance `DEPLOYED-8409c56f` (scan 0/0/0).
- **Then (same day): bends smoothed for the player, and all four mods checked together** (`TRAINS-PLAN.md` §1, §6).
  `Support/RailSmoothing` calls Slash Rails' `RunService.smooth` by reflection on each new bend chunk (+ its loaded
  neighbours' unsmoothed bends; `subways.smoothBends` true) — **but not while Choo Choo is loaded**: on a smoothed run
  Slash Rails moves every cart itself, and a RUNNING Choo Choo locomotive stood still there (it drives the same bend
  unsmoothed, with Slash Rails installed or not; probe `rideBend` in the scratchpad `trains/TrainProbe-1.21.1.java`).
  CityWorld's five rail pools are added to `#improvement_minecarts:rails` (IM saw only vanilla's four). `LushCaves`
  laid moss/clay over subway rails in lush regions (any air over solid): rock/soil only now. Master `57062bd8`
  `1c5b0670` + docs; picked to the five lines (26.x `ChunkPos.x()`, 1.20.1 Forge `ChunkEvent`/`ModList`,
  `tags/blocks/`). Six self-tests PASS (`subway.bend.smoothed` 32/32 on 1.21.11, 1.21.1, 26.1 with Slash Rails in
  `run/mods`), `--compare` five-way agrees. Deployed `DEPLOYED-4abed721`. Nothing pushed. Next: the owner's look
  (with the four mods in that instance), then 7.2.0.

**▶ Resume here (2026-11-14 evening): v7.1.0 is RELEASED — Cobblemon.**
- Owner: "all good - tested and working now - cut a release". Tag `v7.1.0` at the master bump `02d4b366` (docs
  `ca5f882c` before it; branch bumps b7a1d113/6780705a/3b2c2248/215c300d/cb0a58e0), GitHub release with six
  jars (`--latest`), CurseForge 9617454–9617464 (run 43633691634; 1.20.1 = Forge/Java 17, the rest NeoForge),
  fleet `DEPLOYED-v7.1.0` on 12 (ZARP opts out), wiki pushed (+119 lines: Cobblemon palettes/examples/loot/settings),
  WEBSITE.md handover note. Gates: six self-tests PASS + `--compare` five-way on the pre-bump heads, CI 43632152743
  green on the bump heads (+ "Same seed, same city"), scan 0/0/0 on all six after the positive read 2/2, 1.20.1
  SRG 55. **The owner pastes `CURSEFORGE.md`** (7.1.0 headline + the Cobblemon Works-with row). Next: nothing
  queued — the owner's playtest is the queue; gym-leader variation (resource pack) and the street Mart on a
  stairwell chunk are the known leftovers.

**▶ Resume here (2026-11-14 overnight): the owner's first Cobblemon look, every call answered — `COBBLEMON-PLAN.md` §9.**
- Their walk on 1.21.1 (2026-11-13 evening) and the fixes, all on master + five lines: herd names in `/checkspawns`,
  awning off the doorway, Cobblemon's PC/pasture/healing machine turned to the room (`facingOffset: 180` — their
  `facing` is the PLACER'S look; read a mod block's `getStateForPlacement`), healing machine = the counter's middle
  block, beds head-to-wall, the nurse always (`spawnKeyWorker`), **double doors hinged on the outside for every
  facing** (`setDoubleDoor`: the leaf on the state facing's counter-clockwise side is LEFT — east/south-facing pairs
  were mirrored since 6.x; hospital unaffected), gym leaders in Cobblemon's trainer model (`resourceIdentifier:
  cobblemon:standard`; no identifier = the green dummy), **Centers/gyms never flood** (`PlatLot.floodsNeighbours()`
  false; fourteen in a row) and rarer: Centers 1/55 (new picker rung "Scarce"), gyms 1/21; **a Poké Mart unit in the
  mall** (`Mall.Kind.POKEMART`, `shopKinds()` adds it only while `fittings/pc` resolves, `chests/mall_pokemart`).
  **`-Dcityworld.probe=survey:cobblemon`** = Cobblemon's `/checkspawns` headless at a chunk of every zone (street,
  sewer, park, each district, subway, wild control), on FORCED tickets (its zone generator never loads a chunk).
  Measured, then fixed: a district's own entries were drowned by the city pool (Spearow at weight 30 = one in
  seventy on a roof) → `cityworld_districts.json` rescaled to 1500/350/150 per bucket (roof now Pidove 19.9% +
  Spearow 14.9%); Cobblemon's block-read temples/stronghold (cobblestone, sandstone, stone bricks = a city's walls)
  made 37% of a street's commons → `CobblemonBridge` answers `affectWeight` 0 for them on `cityworld:city`
  (`STRUCTURE_READS`); park entries key on `cityworld:lot/park`. Six self-tests PASS on final heads (1.21.1
  `92b8fa7b`, 26.1 `53123d0b`, 26.2 `92e0d9be`, 26.3 `d41d510d`, 1.20.1 `9ddef785`); `selftest-one.sh` now waits
  for the killed server to exit (its shutdown save undid the next run's fresh world). Deployed to the owner's
  `1.21.1` instance `DEPLOYED-92b8fa7b`. **Then the owner's second look (afternoon):** nurses/PCs/pastures/leaders
  right; Center beds now laid by head+foot cell through the frame (`setBed(headX,y,headZ,footX,footZ,m)` — the
  anchor form lays toward +x/+z in WORLD terms); **apricorn orchards were 0** because Cobblemon's
  `ApricornTreeFeature` refuses a generating chunk outside its `has_feature/apricorns_*` biome tags and rolls 0.1
  inside them → `Support/ApricornTree` draws it (0 → 205 logs / 204 apricorns in 8 orchards; self-test
  `orchard.apricorns` + gate; 26.2 `CompositeFeatureConfiguration`, 26.3 `Feature` record + `getSubFeatures()`).
  Six PASS on final heads (1.21.1 `0aad3c24`, 26.1 `32ac4a34`, 26.2 `c31eb473`, 26.3 `cee565a4`, 1.20.1
  `75f18f42`), compare five-way, deployed `DEPLOYED-0aad3c24`. Nothing pushed; 7.1.0 unreleased. Next: the owner's
  look (beds, an orchard, roof birds, a park), then 7.1.0.

**▶ Resume here (2026-11-13 overnight): Cobblemon Stage 1 + Stage 2 BUILT on all six lines, unreleased — `COBBLEMON-PLAN.md` §8.**
- Owner at bedtime: *"do as much cobble mon support as you can overnight"*. Built: `worldgen/CobblemonBridge` (markers +
  civilisation through Cobblemon's `SpawningInfluenceDetector`, two spawn pools in `data/cityworld/spawn_pool_world/`,
  NOT on 1.20.1 — Cobblemon 1.5.2 has no markers), `Plats/Urban/PokecenterLot` (lowrise/midrise/highrise, road-fronting,
  `shops.oddsOfPokecenter` 1/55), `Plats/Urban/GymLot` (municipal, `shops.oddsOfGym` 1/21, typed by position, a
  `cobblemon:npc` leader of class `cityworld:gym_leader_<type>` at `shops.gymLeaderLevel` 25 — `isStatic: false`, the
  party forms at challenge time; a static one loaded from NBT never battles), `ShopTrade.POKEMART` (dealt only while
  its mod is loaded), pools `fittings/{healing_machine,pc,pasture}` — **the switch: all three are planned only while
  the healing-machine pool resolves**, so a world without Cobblemon takes no new draw. Loot by
  `scripts/gen_cobblemon_loot.py` (run per dialect; tables conditioned on the mod). Both lots drawn in a canonical
  frame (`PokecenterLot.Frame`) turned to the fronting road. **Measured on 1.21.1 with Cobblemon:** self-test PASS,
  `cobblemon.lots = 190 Pokémon Centers, 157 gyms, 133 Poké Marts in 301² chunks`; probes `find:PokecenterLot` /
  `find:GymLot` read the whole ground floor as designed (counter, healing machine, PC bank, pasture, beds; arena,
  gem centre, bleachers, chests) and four gym leaders saved as `cobblemon:npc` with their class names; the pasture came
  out `waterlogged=true` (Cobblemon's default state leaves the property unset → first value) — `setFurniture` now
  places every piece dry. Docs done (CONFIGURATION rows, PALETTES "Cobblemon" section + reference rows, LOOT, EXAMPLES,
  CHANGELOG 7.1.0). Master `80e1bb13`; picks on all five lines (1.20.1 keeps `bankPlazaRadius` in `Shops`; **1.20.1's
  three Cobblemon loot tables hold vanilla stand-ins** — Forge 1.20.1 has no loot-table condition hook, an unknown
  `cobblemon:` item failed the whole parse, `gen_cobblemon_loot.py` handles it). **Six self-tests PASS on the final
  heads** (1.21.1 `8725c2cb`, 26.1 `ff247c54`, 26.2 `544e2861`, 26.3 `5d549ef6`, 1.20.1 `8ac7fa18`). `--compare`: the
  five lines without Cobblemon agree (MODERN `c4b95b7c`, APOCALYPSE `fd6df8c0` — the hashes 1.21.1 itself gave before
  the lots existed), **1.21.1 differs because Cobblemon is in its `run/mods`** and the lots roll there: expected, and
  it will differ at every compare while that bed keeps Cobblemon (move the two jars out for a release compare, or read
  the five-way agreement as the gate). Deployed to the owner's `1.21.1` instance `DEPLOYED-8725c2cb`. Nothing pushed.
  Next: the owner's look (a Center, a gym battle, `/checkspawns` on a street), then 7.1.0.

**▶ Resume here (2026-11-12 evening): Cobblemon (issue #6) surveyed and planned — `COBBLEMON-PLAN.md`.**
- Cobblemon 1.8.4 read from its GitLab source; test bed = Cobblemon + Kotlin for Forge in `mc1.21.1/run/mods`
  (git-ignored; copies in the session scratchpad; Modrinth `cobblemon` 1.8.4NF, `kotlin-for-forge` 5.12.0). Self-test
  PASS with it. Measured: apricorn wood already in buildings (vanilla planks tag), wild land gets its trees/berries/
  mints/roots, ores + type gems everywhere, **0 of its 67 structures in 14,203 chunks** because its ten sets are not in
  `#cityworld:allowed`. No gym exists in the mod; its Pokémon Centers are village houses; the nurse is villager
  profession `cobblemon:nurse`. Village-only spawns need a structure start → the `SpawningInfluenceDetector` seam.
- **Then (same evening), the owner's ask "if Cobblemon is installed, villages in the wild":** new data map
  `cityworld:placed_sets` on structure sets (`CityWorldDataMaps.PlacedSet {allow, wild}`, entries carry
  `neoforge:conditions mod_loaded`), read by `onlyAllowed`, the wilderness-only set and the Structures page's default
  tick; ships villages + Cobblemon's ten sets, all wild, guarded on `cobblemon`. Self-test `checkPlacedSets`.
  His `/checkspawns` walk (read from the instance's `latest.log`: the client logs chat) is in `COBBLEMON-PLAN.md`
  §7: streets read as jungle/desert temples (building walls), the sewer is a `derelict` habitat already, parks are
  fine, **no urban species anywhere** (needs natural ground within 4 blocks of concrete). ⚠ 1.20.1's hand-rolled
  data-map loader must evaluate the `mod_loaded` condition for this map (villages are vanilla's — the key always
  exists). **Measured:** six self-tests PASS; 1.21.1 world 0 → 14 Cobblemon starts; two full villages (plains,
  desert) in all-Nature platmaps via the probe at predicted attempt chunks (`scripts/structure_sites.py <seed>` +
  `structure_starts.py`, both new), city attempts INVALID; deployed to the `1.21.1` instance `DEPLOYED-89bfb660`.
  ⚠ a probe beside a running self-test collides on port 25599 and reads `chunks 0`. Nothing pushed. Next: the
  owner's look at villages on 1.21.1 (a new world, or unexplored land), then Stage 2 (Center lot, gym, spawn
  influence).

**▶ Resume here (2026-11-12 later): the wiki has an Examples page, the CurseForge page has pictures, the README is at 7.0.**
- `EXAMPLES.md` → wiki **Examples** (emit line + Home "Start here" link in `scripts/gen-wiki.sh`): complete
  one-thing-each recipes for modders; every claim in it was checked against the code or an existing doc (there is NO
  `CityWorld substitutes:` log line — do not invent one). PALETTES.md ends with "Everything a datapack can touch",
  the one-table reference of every registry, data map, tag family and loot hook — **add a new pool or registry
  there as well as in its own section.** `CURSEFORGE.md` embeds the 11 new `screengrabs/cityworld-*.jpg` by raw
  GitHub URL (owner: "work some appropriate images into the description - its a bit wordy"); README.md at 7.0.
  Master `8064cd20` and the close-out commit, wiki pushed (+ an archaeology paragraph in the structures section:
  CityWorld never places suspicious sand/gravel; only vanilla's structures do). **The owner pastes `CURSEFORGE.md`**
  (with the images). Next: nothing queued — the owner's playtest is the queue.

**▶ Resume here (2026-11-12): v7.0.0 is RELEASED — deep oceans, highways, car parks and real cars.**
- Tag `v7.0.0` at the master bump `e552a48e` (branch bumps 4d388bfe/07a78094/550e10c1/0e7e495d/3d75e448), CurseForge
  9574494–9574499, fleet `DEPLOYED-v7.0.0` on 11 (ZARP opts out), wiki pushed. Gates: six self-tests PASS +
  `--compare`, CI 43228577361, scan 0 after the positive, 1.20.1 SRG. **The owner pastes `CURSEFORGE.md`** (7.0.0
  headline, with the Macaw's Roads + Ultimate Car Mod line) and moves ZARP to 7.0.0 in the app when they choose.
  PORTING.md "▶ Resume here — 2026-11-11 (later)" has the release record. Next: nothing queued — the owner's playtest
  is the queue (`BUILDING-DATAPACKS-PLAN.md` and the constants-as-settings sweep are the standing to-dos).

**▶ Resume here (2026-11-11 afternoon): car-park mouths, the stairwell, lamp posts, and Midwich 0×0×0 on 1.20.1.**
- PORTING.md "▶ Resume here — 2026-11-11 (later)" items 6–7: a car park's mouth clears the whole sidewalk strip
  (lamp posts, a bend's rounded corner, the corner square) to the lamp head's height; the multi-storey stairwell
  moved out of the east entrance; **on 1.20.1/1.21.1 `getCompound` of a missing key answers EMPTY, not absent**, so
  a Sponge v2 `.schem` read 0×0×0 there (branch-only fix; self-test `schematics.loaded`; memory
  `cityworld-old-nbt-api-empty-not-absent.md`). Master `dcd7db56`, six self-tests PASS + `--compare`, 1.20.1
  deployed `DEPLOYED-2ed94d77`. Owner: Midwich pastes and appears. Then the owner's reworked hotel + graveyard `.schem`
  replaced the legacy files under the same names (item 8; master `5c9aa344`, 1.20.1 `DEPLOYED-f3055347`, six PASS +
  `--compare`). Nothing pushed. Next: the owner's look, then 7.0.0.

**▶ Resume here (2026-11-11 later): the owner's fourth look — car parks off the road, hotel fountains, bank edge, midwich.**
- PORTING.md "▶ Resume here — 2026-11-11 (later)" has it: a car park is picked only for a chunk that fronts a road
  (`PlatMap.frontsRoad`; self-test `carpark.offRoad`); the hotel's fountains are still pools (schematic bytes
  patched, `scripts/schem_patch.py`); the bank's east edge opens beside the old cyan patch with
  `Driveway: east 25-30` (a Driveway is the OPENING, not the edge); `Randallsentry` removed; **midwich never
  placed** because schematics rolled in index order after five likelier 2×2s, the subway station went first,
  and `PlatMap.getOddsGenerator()` is re-seeded identically per call so the head of the clip list shared its roll
  with the hospital campus — biggest first, schematics before the station, clips on a salted stream, a Midrise copy,
  odds 0.1, the owner's fixed `midwich.schem`; census probe `survey:schematics`. Master `1ad68e18` `9d88e056`, picked
  to the five lines, six self-tests PASS + `--compare`, 1.20.1 deployed `DEPLOYED-6be779f6`. Nothing pushed.

**▶ Resume here (2026-11-11): the owner's third look — kerbs by the build's own floor, ramps off the wall, car parks really halved, the diner 16×16.**
- PORTING.md "▶ Resume here — 2026-11-11" has it: a schematic's kerb is dropped flat when its drive is at road level
  and ramped when its floor stands on the pavement (`Clipboard.isSolid`/`drivewayOnLayer`); a schematic's height is
  by FAMILY (city = pavement, wild = ground), not by lot; multi-storey ramps start at x4/x11 with the north entrance
  at 1–3; car park odds 1/68 — and `CarParks.DEFAULT` (what every shipped preset takes) had still said 1/13, so the
  1/34 cut never reached a world: self-test `checkSettingsDefaults` now compares every group default with its
  fields'; the diner cropped to one chunk (`scratchpad/tools/schem_crop.py`, `schem_footprints.py`). Nothing pushed.

**▶ Resume here (2026-11-10 late): the owner's second look — rarer car parks, random fuel, UCM roads + Macaw's signs.**
- PORTING.md "▶ Resume here — 2026-11-10 late" has it: car park odds 1/13 → 1/34 (a multi-storey FLOODS over
  neighbours like any building, so count car parks by connected key — `carpark.multistorey.count`), parked tanks a
  random `roads.vehicles.fuelMin`–`fuel` (0–1000 mB), `car:asphalt` wins the road pick with Macaw's picture signs
  on Macaw's rod where it has one (text only for the town board), the three gas stations sunk a block (probed),
  canola + UCM's five fluids pooled, `IMC_eaglman13_home_entry` gone. Master `bbfcf8f4` `e8177b28`, picked to the
  five lines, 1.20.1 deployed. Nothing pushed. Next: the owner's look (both road mods together is unmeasured), then 7.0.0.

**▶ Resume here (2026-11-10 evening): car parks, Ultimate Car Mod, schematic driveways — issue #4 found.**
- PORTING.md "▶ Resume here — 2026-11-10 evening" has it: surface + multi-storey car parks (`roads.carParks`,
  `MultiStoreyCarParkLot`, `PlatLot.roadOpening` + `RoadLot.dropKerbs`), Ultimate Car Mod (asphalt in the road pool,
  paint-mode markings, text signs, `car:car` cars, pumps in the gas stations), sidecar `Driveway:` lines with
  road-facing siting (`PlatMap.placeClipByDriveway`), the spawn datapack proved with two cars in a car park. Code
  commits `65ddb5f4` `fb6448b3` `65acae2a` on master and all five lines (docs `71ede4a2` master only). **Issue #4
  is WWOO's Towering Tepuis** grown on CityWorld's jungle mountains (ground already ≥ y 135), reproduced with WWOO
  2.3.4 + the add-on; WWOO 2.6.4+ gates them off on 1.21; Cliffs and Coves only digs coves. Reply draft for the
  owner in the scratchpad `issue4/reply.md`. Nothing pushed. Next: the owner's look (UCM on 1.20.1), then 7.0.0.

**▶ Resume here (2026-11-10): "driving a car away locked up Minecraft" — IV's division by zero at yaw 180.**
- PORTING.md "▶ Resume here — 2026-11-10" has it: a heap dump of the frozen game (`jcmd GC.heap_dump` +
  `scripts/hprof_fields.py`) read NaN camera angles out of IV's camera handler; IV ≤ 24.0.0's
  `RotationMatrix.interploate` divides by w = 0 for a yaw of exactly 180 the first frame the vehicle turns, and a
  quarter of CityWorld's parked cars faced exactly 180. `Vehicles.safeHeading` keeps parked headings half a degree
  off it (self-test `vehicle.heading180`). The client loops in vanilla's `Frustum.offsetToFullyIncludeCameraCube`
  (JOML returns a plane index for NaN, never INSIDE) while the server drives the car on — hence the wreck in the
  building. Upstream fixed it 2026-10-27, after 24.0.0. Six self-tests PASS + `--compare`; 1.20.1 deployed
  `01bed8c5`. Same day: WoodDye's legacy fireproof planks/doors/trapdoors removed from the five pools that draw on
  vanilla wood tags (`596e835f`; WoodDye 3 still lists them in its `data/minecraft/tags` — the root fix is WoodDye's):
  724 → 0 conversions on the Forge bed, six self-tests PASS + `--compare`, 1.20.1 deployed `820b7bcc`.
  Nothing pushed. Next: the owner's look, then 7.0.0.

**▶ Resume here (2026-11-09 evening): the owner's 1.20.1 look — floating IV poles were `clearVegetation`.**
- PORTING.md "▶ Resume here — 2026-11-09 evening" has it: the biome-ground pass swept "anything that does not block
  motion" as weeds, and IV's poles/pumps block none (18/29 poles short → 0; fixed `5d0e651a`, all six lines; 1.20.1
  deployed `091d08d5`). Vehicles are FEW now (`roads.vehicles`, 1 a car-park chunk, 1 a district at a kerb; his mall
  ran at 1 fps), signs on a smooth stone base, vanilla-land loot pass fixed, JourneyMap overlay NPE on vanilla land
  fixed. Test bed for IV on 1.20.1: the Forge dedicated server in the scratchpad (recipe in PORTING.md). Six self-tests PASS
  on the fixed heads + `--compare` agrees. Nothing pushed. Next: the owner's look, then the 7.0.0 release on their go.

**▶ Resume here (2026-11-08 overnight): 7.0.0 grew Immersive Vehicles, pole signs, spawns and place names.**
- `6a7ba4ed` IV parked cars (mall car parks) + fuel pumps (gas stations); `121fb2e7` road signs on IV poles with
  town names + highway gantries (`cityworld:pole_signs`), `cityworld:spawn` (anything by lot/district/place/style,
  ships empty), place names (`naming.place*`, `CityWorldAPI.placeName`, F3). On all six lines, nothing pushed.
  PORTING.md "▶ Resume here — 7.0.0 overnight" has the measurements (signs with town names on both lands, a
  gantry naming the city ahead, +1.3 ms/tick for a mall of parked cars) and what is NOT confirmed (a client look at
  IV's poles; the pole keys were checked against IV's source, not seen built). Naming and roads are at the 16-field
  codec cap. `BUILDING-DATAPACKS-PLAN.md` is Fable's plan for building kinds as
  data (fire/police stations, airports, styles) — the owner's to read and choose from.

**▶ Resume here (2026-11-06 night): 7.0.0 is BUILT on all six lines, unreleased — deep oceans + highways.**
- Owner's "world-changing drop" (version 7.0.0, their pick): rare deep oceans on CityWorld land and CityWorld's own
  highways between vanilla-land cities (issue #3). Both gated by the generator stamp `"made_with": 7` (pre-7.0 worlds
  never get either). PORTING.md "▶ Resume here — 7.0.0" has the design, per-line drift and measurements. Master
  `86e74c21` + docs `7de94756`; all five branches carry the picks + per-line fixes. Nothing pushed.
  Open: above-sea lakes beside a highway cut (measure), the rivers note (measure pre-6.0 preset worlds, fix docs
  only), Alex's Caves abyssal chasm (offered), the owner's look, then the release recipe on the owner's go.

**▶ Resume here (2026-11-05 night): v6.14.0 is released — weighted substitutes and per-part palettes.**
- **v6.14.0 is released** (2026-11-05) on all six lines — tag `v6.14.0` at the master bump `e530b67e` (branch bumps
  a212e950/7a845b1e/b89dca58/e09a15b4/2e46605c), CurseForge 9465296–9465302, fleet `DEPLOYED-v6.14.0` on 11 (ZARP
  opts out), wiki pushed (+ new page **Custom-Schematics** from `SCHEMATICS.md`). From GitHub issue #5:
  `cityworld:substitute` takes a weighted list and bare shorthand (pick by position hash, `withPropertiesOf`);
  `Support/Palettes`: 28 parts, tags `cityworld:palette/<part>` and `palette/<style>/<part>` (style wins), shipped
  EMPTY so an untouched world makes no extra rolls; a filled `street/surface` sets aside RoadKit. Self-test
  `checkWeightedSubstitutes` + `checkPalettesShipEmpty` (proved failing with a shipped tag). Gates: six self-tests
  PASS + `--compare`, CI 42125568437, scan 0 after the positive, 1.20.1 SRG 1,591. Follow-up posted on #5. Issue #6
  (Cobblemon centres/gyms) is the owner's reply: custom schematics, now documented. **The owner pastes
  `CURSEFORGE.md`** (6.14.0 headline; 6.11.0 moved to Other recent changes). Future styles (cyberpunk/neon,
  Rapture) are to be built on the palette parts — not started, owner's call.
- **v6.13.1 is released** (earlier the same day) — settings export fixed.
- **v6.13.1 is released** (2026-11-05) on all six lines — tag `v6.13.1` at the master bump `c096c9f6`, CurseForge
  9455909–9455918, fleet `DEPLOYED-v6.13.1` on 11 (ZARP opts out), wiki pushed. From GitHub issue #5 (a player's
  Chipped pack did nothing): `/cityexport` now writes the entry the world reads (`modern` for the City preset and
  `/cityworld`, `apocalypse`, `default` for the rest; Customize's inline settings go to their style's entry) with
  every group (it dropped caves/subways/structures/cities/roads + 7 world fields), the codec's encoding overlaid so
  nothing can be lost; `config/cityworld/settings-example/` is rewritten per build with the three shipped entries in
  full + a README (the 400-line hand-kept reference is gone). Self-test `checkSettingsExport` (proved failing with
  the export sabotaged). Same day: the wiki was audited against the code (three agents) and corrected, and gained
  `DATAPACKS.md` → **Beginners-Guide-to-Datapacks**. Gates: six self-tests PASS + `--compare`, CI 42064039771,
  scan 0 after the positive, 1.20.1 SRG 1,591. **Next (owner's go): weighted substitutes (6.14), then per-part
  palettes** — memory `cityworld-per-part-palettes-and-future-styles.md`. The owner pastes `CURSEFORGE.md`.
- **v6.13.0 is released** (2026-11-05) — Macaw's paths, roads and bridges.
- **v6.13.0 is released** (2026-11-05) on all six lines — tag `v6.13.0` at the master bump `c422d9cf`, CurseForge
  9446389–9446396, fleet `DEPLOYED-v6.13.0` on 11 (ZARP opts out), wiki pushed (settings group `roads`). Gates: six
  self-tests PASS + `--compare`, CI 41937328041 green on the bump heads, scan 0 after the positive, 1.20.1 SRG 1,591.
  **The owner pastes `CURSEFORGE.md`** (6.13.0 headline). The 26.2.test instance now runs the release jar (the test
  jar is in `26.2.test/cityworld-old-test/`). Next: nothing queued — the owner's playtest is the queue.
- **v6.12.0 is released** (2026-11-03 ~01:20) on all six lines — tag `v6.12.0` at the master bump `4cc16142`,
  CurseForge 9413582–9413587, fleet `DEPLOYED-v6.12.0` on 12 (ZARP opts out), wiki unchanged (no new settings):
  **a lighter server.** `lotAt`'s `subway` flag means "is a station" (the old meaning planned six platmaps each way:
  ZARP's 55 s stall); `lotAtIfPlanned`/`lotAtAsync`/`subwayAtIfPlanned`; one `Support/Planners` pool; bounded hovers;
  find family documented BLOCKING with budgets and a >100 ms server-thread WARN once per caller; byte-block memos;
  far-evicting river caches; build-once forecasts and dry plans; subway memos per world; F3/suggestions never plan;
  `getBaseHeight` from the shaper (+ `checkBaseHeight`); generation-time loot sized to its container
  (`ContainerLoot.fillSized`, 35 → 0 over-fill warnings); the bank schematic titled "Bank". Gates: six self-tests
  PASS with the sized fill + `--compare` agrees, CI 41559487150 green, halt/exit 0 after the positive, 1.20.1 SRG
  names (70). Measurements and the remaining backlog: PORTING.md "▶ Backlog — server-thread heavy work";
  `scripts/plantiming.sh`. **The owner pastes `CURSEFORGE.md`** (6.12.0 headline) and moves ZARP from the test jar
  `cityworld-6.11.0-test-c32a2cfe+mc26.2.jar` to the CurseForge 6.12.0 in the app (then deletes the test jar and
  `cityworld-released-backup/`).
- **6.13 draft: Macaw's Paths and Pavings, Roads and Streets, Bridges — built, measured, on all six lines
  (2026-11-03 morning), unreleased.** Owner (2026-11-02 bedtime): "amaze me with paths, roads and rope bridges in
  the morning". Pools `fittings/{path,track,road,skybridge,rope_bridge}` (empty without the mods; every lot draws
  what it drew before), `Support/RoadKit` (ONE surface pick per world from `#cityworld:fittings/road`, every other
  piece — dashed line, zebra, manhole, kerb `sidewalk_step`, `roadsign_rod`, signs — found from the surface's id BY
  NAME, so a pack can point the tag at another road mod), RoadLot markings/crosswalks/kerbs/signs (STOP at a T, DEAD
  END, speed limit 30/50 by `getNaturePercent`, town board + its `end=true` "leaving" face where a road leaves for
  the wild by the dry plan), skybridges between neighbouring towers of different buildings
  (`FinishedBuildingLot.drawSkybridges`: pair decides from ONE seed; highest rise both have a floor at; wall = three
  stacked solid cells at `floorAt`; doorway cut; deck `connection=side_*` rows), rope bridges over dips in the wild
  (`NatureLot.drawRopeBridge`: middle row, ends within `wildBridgeStep` 3 and above sea, drop ≥ `wildBridgeDepth`
  4, the low end built up with its own ground), settings group `bridges` (**the top-level settings codec is now at
  the 16-field cap**), Customize toggles, PALETTES rows, CURSEFORGE-CONFIGURATION section, CHANGELOG "6.13.0
  (unreleased)". Memory `cityworld-macaws-paths-roads-bridges.md`; measurements in PORTING.md "Backlog — Macaw's
  Paths and Bridges pools" ("Measured 2026-11-03"): roads 19k asphalt / 896 lines / 714 zebra / 2,252 kerbs / 20
  signs in 441 chunks; 3 skybridges there; rope bridges 0 → 14 in 625 wild chunks after the step/depth change. The
  probe found a runaway skybridge deck loop (128k far-chunk setBlock errors) and an asymmetric floor pick: both
  fixed and picked to the five lines. **Test bed:** the dev mc26.2 server with ZARP's three jars in `run/mods`
  (they load on NeoForge .59; the scratchpad's earlier "Macaw's" jars were not ZARP's builds and did not load —
  check md5 against `LegendQuest ZARP/mods` before blaming the loader). 26.x region files live under
  `run/world/dimensions/minecraft/overworld/region`. Next: the owner's look in `26.2.test` (test jar
  `cityworld-6.12.0-test-<sha>+mc26.2.jar` + the three Macaw's jars staged there), then the six-line release recipe
  for 6.13.0 (self-tests, `--compare`, bump, CI, scan_jar on the positive, SRG, tag, CF, fleet, wiki, WEBSITE.md).
  **The owner's look (2026-11-03 evening) and what it changed** (PORTING.md "The owner's look"): the mod's
  `broken_center_line` texture is a solid stripe 3–6 px from one EDGE (a one-column line never centres on the
  12-wide road) → `broken_line` in column 7, stripe turned to the 7|8 edge; `sidewalk_step` is a 1/16 lip for the
  ROAD cell at the sidewalk's foot (in the sidewalk cell it trenched every chunk); roundabout chunks get no line or
  kerb; Macaw's rope pieces are named by RAILS and by where the bridge CONTINUES (`middle_ew` walks north-south,
  `middle_end_n` is the south end) — **read a mod block's model/texture before placing it by state name.** Then
  three calls: *"more rope bridges to pillars ... too common - would want 0-2 per mountain range"* → a wild rope
  bridge is a VALLEY SPAN read from the terrain alone (`NatureLot.drawRopeBridges`: ridge crest on the middle
  row, far side within `wildBridgeStep` at least a chunk on, valley ≥ `wildBridgeDepth` 8 below both, up to
  `wildBridgeSpan` 48 through as many chunks as it takes, each chunk drawing its part, `oddsOfWildBridge` 1/2,
  a 3×2 bank under the low end); *"bridges between skyscrapers - should be apocalypse only. survivors make
  connections to get about the city. So they can be rope ones as well. But not in regular modern"* →
  `skybridges` default false, Apocalypse soft default true (`styleDefaults` + `apocalypse.json` `bridges`),
  a coin per pair picks rope (one wide, `fittings/rope_bridge`) or solid deck, deck level with the floor.
  Zebra crossings and signs: fine. Bridges settings record is 8 fields. Then: park pavings are plates OR blocks
  (decided by collision shape: plate on the ground, block in it), one paving per platmap like the fence; a wild
  span reads the PLAN of each chunk it crosses (not `getFarBlockY`, which a city's levelling makes wrong) and every
  crossed chunk must be a plain `NatureLot`; skybridges are drawn after the ruin's decay (before, decay ate all).
  **The late look (22:36–22:52) and what it changed** (PORTING.md item 9): settings group `bridges` → **`roads`**
  (`driveOnLeft` + Customize "Drive on", `speedLimitUrban` 50 / `speedLimitRural` 30, `oddsOfSpeedRepeat`,
  `oddsOfStreetRope`, `wildBridgeRegion` 32; `wildBridgeStep` gone); signs via `RoadLot.signFor` on the driver's
  side facing their traffic, limit changes as back-to-back pairs, repeats in the slower zone, a post on a slab
  replaces it; wild bridges at most ONE per 32-chunk region (first span the plan agrees with, memoised per region),
  deck one above the crest running until the far ground meets it, no bank; skybridge halves run until they meet a
  block (a flush wall takes the first piece in its doorway); one rope across a street per platmap at most
  (Apocalypse). Probed on 26.2: 11 city signs all on the right, pairs at limit lines; wild spans land on ground
  both ends. **`scripts/probe.sh` runs in the checkout it lives in: call the worktree's own copy.**
  **Owner signed the batch off (2026-11-04 afternoon):** "skybridges join nicely. wild bridges are rare - and
  dont need banks - working well - paths cover if thin or block properly - road all a-ok. i think that batch is
  done." (after the doorway fix: cut through to the room, deck every doorway cell). Released as 6.13.0 (2026-11-05).
- **Instances moved (2026-11-03): `/mnt/d/minecraft/Instances`** (Windows `D:\minecraft`). `deploy.sh`,
  `scripts/deploy-fleet.sh`, `count_worlds.py`, `gen_furniture_tags.py` re-pointed (`0211132d`); the old C: path
  holds only stale non-CityWorld packs. WSL ran out of memory at 02:56 and 2026-11-03 ~09:30: one JVM at a time
  (a probe server plus builds in other checkouts is fine; never two servers plus a production bed).
- **v6.11.0 is released** (2026-10-30 evening) on all six lines — tag `v6.11.0` at the bump `7411f2b4`, CurseForge
  9377104–9377109, fleet `DEPLOYED-v6.11.0` (ZARP opts out), wiki pushed: **your biome mods, in the city too.**
  PORTING.md "▶ Resume here — biome mods on both lands" has every measurement. (1) TerraBlender biomes never reached
  CityWorld's own land on 1.21.1/1.20.1 (`instanceof Registry` false there; server-registry fallback). (2) foreign =
  not a vanilla `Biomes` constant (pale garden places); `terrablender:deferred_placeholder` excluded. (3)
  `world.packPreset` (Terralith, Grand Terrain inline biomes, both lands). (4) `LithostitchedBridge` (Regions
  Unexplored, vanilla land; surface-rule pass once per settings object). (5) `world.moddedBiomeGrain` 64: the foreign
  decision per warped cell — patches ≤2 chunks 38%→4%. (6) rivers freeze by the bank biome; quays freeze whenever
  vanilla won't decorate them (`PlatLot.vanillaDecoratesHere`, the one gate). (7) `structures.wildernessOnly` +
  `#cityworld:wilderness_only` judged by a DRY plan without structure reservations (terrain share is NOT a proxy:
  bunkers on a mountain plan as lowrise); strongholds never filtered. (8) 1.21.1/1.20.1 only: CycleButton
  `withValues` before `withInitialValue` (Style button ping-ponged). Test bed `../CityWorld-ReForged-worktrees/exp-1.21.1`
  (mods in `run/mods`, `scratchpad/tools/modprobe.sh`, `patch_sizes.py`). Gates: six self-tests PASS + `--compare`,
  CI 41126015138 green, halt/exit 0 after the positive, 1.20.1 SRG names. Owner playtested CityWorld and vanilla land.
  Not measured: the dry-plan rule in game. **The owner pastes `CURSEFORGE.md`** (6.11.0 headline).
- **v6.10.0 is released** (2026-10-30 01:12) on all six lines — tag `v6.10.0` at the bump `ae5104a0`, CurseForge
  9367760–9367765, fleet `DEPLOYED-v6.10.0` on 12 (ZARP opts out), wiki regenerated and pushed. Gates: six self-tests
  PASS + `--compare`, CI 40982728581 green, halt/exit 0 after the synthetic positive, 1.20.1 SRG names present.
  **The owner pastes `CURSEFORGE.md`** (6.10.0 headline) into the CurseForge page.
- Open items:
- **ZARP** runs the test jar `cityworld-6.11.0-test-c32a2cfe+mc26.2.jar` (2026-11-02: 6.11.0 + the lotAt fix + the
  non-blocking plan API + the bank title; the CurseForge 6.11.0 jar sits in `LegendQuest ZARP/cityworld-released-backup/`).
  The owner moves it to the CurseForge 6.12.0 in the app when that ships, then deletes the test jar and the backup
  folder. ZARP's rule (its CLAUDE.md, 2026-11-01): test jars are welcome there until the pack goes live — game closed,
  the app's jar moved to the backup folder, build identifiable by name — but the owner still says the word here. Its instance skips the fleet (`.sablecraft-no-deploy`). Test jars in ZARP are the
  owner's call; ZARP's own session (Remote Control, another machine) owns Threadwork/the pack — pass pack-side bugs
  to it rather than editing its repo. Its world_settings set `spawns.wildAnimals` and `spawns.cityAnimals` true.
- **The owner posts the reply to F4L70** (CurseForge comment, 1.21.1 End freeze with Forgified Fabric API — fixed 6.8.0).
- **The owner should paste `CURSEFORGE.md` into the CurseForge page** (6.8.0, 6.7.0, 6.6.0 headlines; 6.8.2 and 6.8.1
  head "Other recent changes").
- **The owner posts the C2ME reply** to the same player (6.8.2 fixes the End with C2ME).
- **6.10.0 is built on every line, release in progress (2026-10-29/30).** Four things: (1) **Modern/Apocalypse everyday
  loot** — `chests/modern|apocalypse/{building,nightstand,food}` + `_find` twins, chosen at placement by
  `treasures.oddsOfFinds` (1/13, "Finds in drawers"; `LootProvider_LootTable.keyFor(generator, loc, tier, seed)`),
  written per loot dialect by `scripts/gen_style_loot.py` (RUN IT in each checkout after a change; 26.3 differs); the
  vault mess hall takes `modern/food` everywhere. Owner: "loot is looking good". (2) **ATMs** — `Support/Atms` from
  `#cityworld:fittings/atm` (+ `atm_base`) in civic/shop/mall at `shops.oddsOfAtmIn*`; the rules (base block, indoors,
  3-high wall) came from the owner's 1.20.1 look with Modernlife. (3) **Paved reserved sites** —
  `CityWorldAPI.reservePlaza`, `Plats/PlazaLot`, `Site.margin/paved`, roads cross a paved ring
  (`isReservedFromRoads`); self-test `api.reservePlaza`. (4) **1.20.1 only:** `Support/ModernlifeBank` reserves an
  80-block square at spawn (`shops.bankPlazaRadius` 2) on `LevelEvent.CreateSpawnPosition` when `modernlife:atm`
  exists; Modernlife's bank lands two blocks from the player, so the square must hold its flat-land check's corners
  (43 blocks out) — radius 1 put a corner on a road's lamp post and the bank walked 24 blocks (overhead shots).
  **Modernlife (no space, CF 1623799, 1.20.1 Forge, needs Architectury + Automobility) ≠ Modern Life (space,
  Modrinth `modern-life`, furniture, owner's to-do); both are mod id `modernlife`.** The owner's `1.20.1  Forge`
  instance carries `modernlife-1.1.1-forge.jar` and `automobility-0.4.2+1.20.1-forge.jar` for this test.
- **TODO (owner, 2026-10-27): make (almost) every constant a setting.** *"Any time we pick a number - any constant
  - should be configurable - we're just picking the default ... only where it would break or be unworkable we keep
  things fixed."* A standing to-do, not started: sweep the gameplay constants (odds, rates, counts, sizes, depths,
  heights) into world settings with today's value as the default, a CURSEFORGE-CONFIGURATION.md row each, and a
  Customize widget whose picker contains the default. Mind the 16-field codec cap (new groups, not squeezed ones).
  The first one is `treasures.oddsOfFinds` (6.10.0). New features add their numbers as settings from the start.
- **Furniture compat to look at: Modern Life (WITH a space, Modrinth `modern-life`, mod id `modernlife`, 1.20.1
  Forge + 1.21.1 NeoForge)** has a lot of good furniture (owner, 2026-10-29). Not the same mod as **Modernlife**
  (no space, CurseForge 1623799, by Radinsaeb12, 1.20.1 only: the economy mod whose `modernlife:atm` 6.10 places).
  ⚠ Both use mod id `modernlife`, so a pack can't install both, and a tag entry under `modernlife:` must name a
  block only one of them has (`atm` is Modernlife's alone).
- **6.9.0 confirmed on the full ZARP pack** (ZARP session, 2026-10-26: seed 20261025, apocalypse, C2ME on): the vault
  swaps are gone, ~20 man-made blocks differ (single contested cells), 900 chunks in ~27 s with C2ME. The owner moves
  ZARP to 6.9.0 through the app.
- **CityWorld Compass**: a hardening commit (search frees the player in the worker + on logout/server stop) is pushed on
  all six branches, unreleased — ship it with the Compass's next real change as 1.0.1.
- **JourneyMap 6.0.10 for 26.3 works on NeoForge 26.3.0.58** (it needs .45+; checked 2026-10-18: CityWorld's map plugin
  initialises, self-test PASS). It replaced 6.0.8 in `mc26.3/run/mods`, so 26.3 self-tests no longer set JourneyMap aside.
  The owner's `26.3` instance still has 6.0.10 renamed `.jar.disabled`; it can go back on.
- **CityWorld Compass 1.0.0 is released** (2026-10-18; `../CityWorld-Compass`, https://github.com/Sablednah/CityWorld-Compass,
  CurseForge project 1752214 https://www.curseforge.com/minecraft/mc-mods/cityworld-urban-compass, files 9240462–9240467; its own CLAUDE.md). It requires CityWorld `[6.6.0,)` and uses only
  `CityWorldAPI.findables`/`find`/`vaultEntrance`: change those with care, and message nobody — this session owns both.
- **Confirm 6.4.1 in the `1.20.1  Forge` instance log:** no "could not read TerraBlender's End biomes" lines. The dev
  1.20.1 runtime has no TerraBlender to show it.
- **The owner's 26.2 world-creation hang is fixed in 6.4.0** (`worldgen/Waiting`). It was a race the dev server never
  reproduced, so if a world creation hangs again, take a jstack before anything else.
- **The Zoo mod** (`../CityWorld-Zoo`, its own session "zoo") builds against 6.4.0's `ZooCatalog`. Message that session
  if the zoo schema moves.
- **Better biome blending** — the owner's to-do, not scoped (PORTING.md, rivers section).
- **The ruined Nether twin's rivers** — owner hasn't chosen lava / dry ravines / none; it has none today.
- **Vanilla land's coasts** could take the coastal quays/beaches (needs the lift-aware drawing ShorelineLot has);
  vanilla moorings draw as the slip (a jetty would stand in the river's own chunk).
- **The self-test does not cover vanilla land or rivers.** Verify them by probe on a seed: vanilla land by setting
  `cities.vanillaTerrain: true` in `world_settings/modern.json` for the run (revert after), rivers with the river
  checks below and `-Dcityworld.rivers.off=true` as the control.
- Tools from this arc: probes `survey:rivers`, `survey:treasure`, `survey:harbour`, `find:QuaysideLot`,
  `find:ShorelineLot`; `-Dcityworld.rivers.quay=<KIND>`, `-Dcityworld.rivers.find=<FIND_*>`; `/cityfind river [tp]`;
  `scripts/river_{spill,pillars,depth,hollows}.py` (region checks), `scripts/count_worlds.py` (promo stat).
- The owner's test seeds: CityWorld land 5670300453504745606 (their mountain, the falls, both mouths), vanilla land
  1688298913692546204 (the bridge at x 704–751 z −1000; quays at 661,−824 and 712,−1095).

**v6.9.0 is released** (2026-10-26) on all six lines — tag `v6.9.0` (`5d1fc61e`), CurseForge 9331893–9331907, fleet
`DEPLOYED-v6.9.0` on 11 (ZARP opts out): **the same seed builds the same city.** ZARP found two same-seed runs built
different cities. A lot decorated from ONE random stream, and many steps roll only for a cell they find free; a
neighbour chunk's decoration (timing) filling one such cell re-rolled everything after it (traced with a temporary
counting Random + per-draw stacks: `Furniture.tableLamp` -> `clearFloor`, then the roof picked at draw 169 vs 181).
Fix: `Odds.fork()` (child seeded from ONE parent draw), `PlatLot.phaseDice` (each pass after the lot's own drawing
on its own seeded stream), `withForkedDice` around house rooms, office interiors and the bare-floor sweep, the ore
pass, each mine level and each of its steps; the house roof pick is forked before the rooms; mine slab coins are
tossed for every cell; Overgrowth forks per column/nook/wall/sapling/dripstone try, LushCaves per column;
SchematicLibrary sorts the custom folder. **Rule: a roll that only happens when a cell is free goes on a fork, or is
rolled unconditionally.** Measured as CityWorld-placed blocks differing between two same-seed runs: ZARP's seed
(apocalypse, 26x26) 1964 -> 97, dev seed (modern, 30x30) 5047 -> 2546; the rest is single contested cells and mod
decoration. New chunks differ in detail from 6.8.x on the same seed; plans are unchanged (`--compare` agrees). Gates:
six self-tests PASS, CI green on the bump heads, halt/exit 0 after a synthetic positive, 1.20.1 reobfuscated.

**v6.8.2 is released** (2026-10-25) on all six lines — tag `v6.8.2` (`608e7768`), CurseForge 9324321–9324326:
**C2ME compatibility.** The End generated nothing with C2ME (a player's 1.21.1 report, mclo.gs Ao9ZkhN): C2ME's DFC
compiles the router's density functions, and a compiled function's `mapAll` casts each visited cache node to its own
`IFastCacheLike`, so `EndTerrain`'s `ColumnMemo` threw `ClassCastException` at the biome stage. `EndTerrain
.seeThroughCompiled` wraps the visitor in a Proxy that also implements C2ME's `IBlendingAwareVisitor` (by name), and C2ME
then maps the vanilla tree it keeps behind each compiled function; the proxy matches the visitor method by SIGNATURE,
since 1.20.1's runtime name is SRG. 26.3's End (unbaked router + `createClimateSampler`) was unaffected. Also: the loot
pass is caught per container (Refurbished's cutting board NPEs in `setItem` with a null level and emptied the rest of
its chunk). Measured on 26.2 (WideLoad 30x30): 71–76 s without C2ME, 24–32 s with; the block diff with/without is the
same size and kind as two runs without (vanilla decoration noise). Every line's self-test passes with its own C2ME in
`run/mods` (none exists for Forge 1.20.1; jars are on Modrinth `c2me-neoforge`, removed from dev mods afterwards). The
ZARP session is to trial C2ME on 26.2 (owner's call). The C2ME OpenCL module only replaces vanilla's noise/biome stages
(nothing for CityWorld land), is experimental and needs Java 25: not pursued.

**v6.8.1 is released** (2026-10-25) on all six lines — tag `v6.8.1` (`d3fe5434`), CurseForge 9316111–9316116, fleet
`DEPLOYED-v6.8.1` on 11 (ZARP opts out; it holds `cityworld-6.8.0-test-a2ee521f+mc26.2.jar`, CurseForge 6.8.0 in
`cityworld-released-backup/`): **twins take their state from their own settings entry** — a twin plans with its
source's settings (street for street, names and all) but a dimension that names a `settings` entry now takes working
lights, overgrowth and the mobs lists from it (`CityWorldSettingsData.withStateOf`). ZARP's pre-apocalypse
`cityworld:city` (→ `cityworld:modern`) had the ruin's lights off. Presets' Nether and End name no entry, so they follow
the overworld (owner: right), and a pack can give them one. Probe of `cityworld:city` under an Apocalypse overworld:
0 lit / 51 lamps → 174 lit. Gates: six self-tests PASS, CI green, halt/exit 0 after a synthetic positive, 1.20.1
reobfuscated.

**v6.8.0 is released** (2026-10-22) on all six lines — tag `v6.8.0` (`1c61b819`), CurseForge 9285277–9285282, fleet
`DEPLOYED-v6.8.0` on 11 (ZARP opts out; it holds the test jar `cityworld-6.7.0-test-f432d5be+mc26.2.jar`, owner
tested animals there and updates it via the CurseForge app): **vanilla's generation-time animals on CityWorld land**
(`spawnOriginalMobs`: `spawns.wildAnimals` default on for non-built chunks, `spawns.cityAnimals` default off for built
chunks with no grass column > street+4; NaturalSpawner called directly, NEVER via `vanillaOverworld()` on CityWorld land
— that hands the biome source to vanilla; 26.3's spawner takes a BlockPos; measured 4 → 171 animals on a Nature+decayed
seed; city animals are sparse because vanilla animals need grass) and **the End froze with Forgified Fabric API** plus a
mod adding End biomes through it: `EndTerrain` built its Climate.Sampler by hand, and Fabric's TheEndBiomeSource pick
needs the seed its mixin hangs on RandomState samplers ("MultiNoiseSampler doesn't have a seed set"); `carryFabricSeed`
copies it by method name (reproduced on 1.21.1 + FFAPI 0.116.15+2.3.6 on NeoForge 21.1.264 with a reflective test
highlands biome + an End probe at chunk 100,0: 3 errors → 0). FFAPI alone registers no End biomes, so it does NOT
reproduce without one. 26.3 uses `createClimateSampler` and is unaffected. Gates: six self-tests PASS, CI green, halt/exit
0 after a synthetic positive, 1.20.1 reobfuscated.

**v6.7.0 is released** (2026-10-21) on all six lines — tag `v6.7.0` (`ce041437`), CurseForge 9279847–9279854, fleet
`DEPLOYED-v6.7.0` on 11 (ZARP opts out; it holds the pre-release test jar `cityworld-6.6.0-test-c988b3c7+mc26.2.jar`,
the CurseForge 6.6.0 jar in `cityworld-released-backup/` — the owner updates it through the CurseForge app):
**Customize presets** (`client/CityWorldPresets` + `CityWorldPresetsScreen`, `config/cityworld/presets/<name>.json`:
style, realms, the settings in datapack form; a pack's style lock keeps its style), **All on / All off** on the
Structures page, **a style change in Customize loads that style's world-preset settings** (`CityWorldClient.styleBases`
reads every `cityworld:` world preset; `CityWorldSettings.styleSettings` applies the style), **Apocalypse defaults
airborne structures and working lights off** (soft: `styleDefaults` + `world_settings/apocalypse.json`), **road trees on
a slab deck replace the slab** (owner's ZARP bridge), and **nothing carries into the next world in the same game**
(audit after ZARP's Threadwork bug: bunker materials and the subway link memo were statics, now weak per-generator maps
from the seed; the map-plan choice resets on logout/server stop). Gates: six self-tests PASS, CI green on the bump heads,
halt/exit 0 after a synthetic positive, 1.20.1 reobfuscated; presets/All on/style switch driven on Vivo clients (26.2,
1.20.1). The Compass got matching hardening (search frees the player in the worker; pushed, unreleased: a "busy forever"
bug was suspected but a Vivo world-A/world-B test could not produce it).

**v6.6.0 is released** (2026-10-18) on all six lines — tag `v6.6.0` (`394e84df`), CurseForge 9240305–9240312, fleet
`DEPLOYED-v6.6.0` on 11 (ZARP opts out): **the find-anything API** (`CityWorldAPI.findables` → `Findable(id, group,
title)`: city, 33 places, 14 shop trades, 11 districts, every schematic by Title; `find(level, from, id, radius, limit,
budget)`; `findLots(…, Predicate<LotInfo>, …)`; `nearestCity`) for the CityWorld Compass, with each search ring's
platmaps planned side by side (`planAll`, a 2–4 thread daemon pool; hospital at ~1000 blocks 9.1 s → 2.9 s), and
**deep vault loot**: containers below level 3 had named `vault_<room>_floor4..7`, which do not exist (empty chests,
Lootr chat spam, ZARP's report). `keyFor` clamps to `DEEPEST_LOOT_TIER`, and `VaultLot.lootTier(k, levels)` spreads the
levels over the four tiers, entry included (owner's spec: 8 levels = entry, entry, 1, 1, 2, 2, 3, 3). Also 26.2/26.3
drop `logoFile` (NeoForge 26.2+ stopped at a warning screen for it). Self-test `checkFindables`,
`checkVaultLootTiers` (proved failing without the clamp). Gates: six self-tests PASS, CI green on the bump heads,
halt/exit 0 after a synthetic positive, 1.20.1 reobfuscated.

**v6.5.0 is released** (2026-10-16) on all six lines — tag `v6.5.0` (`c47698ab`), CurseForge 9206957–9206962, fleet
`DEPLOYED-v6.5.0` on 11 (ZARP opts out): **schematic fit-outs** (`worldgen/SchematicFitOuts`, registry
`cityworld:schematic_fitout`; PALETTES.md "Schematic fit-outs"). Block swaps (`/setblock` syntax) go through a paste
processor keyed on the processor's stored `raw.pos()`, so vanilla turns them with the building. Item frames (`/give`
syntax) are hung by `Clipboard.hangFrames` after decay, only where the cell is clear and the wall stands. Probe
`find:schematic:<name>`; self-test `checkFitOuts`, whose sample item string differs per line. Per-line drift: 26.x
`ItemParser.parse` → `ItemInput`; 26.2+ processor is an interface (`process(…, template)` + `codec()`); 26.3
`worldRegistry`; 1.20.1 `parseForItem` → NBT, and its processor override ships as SRG `m_7382_` (checked). It also
carries the TerraBlender quieting to the other five lines. Gates: six self-tests PASS, CI green on the bump heads,
halt/exit 0 after a synthetic positive, 1.20.1 reobfuscated.

**v6.4.1 is released for 1.20.1 only** (2026-10-15, tag `v6.4.1` at the master docs commit `7041988b`, bump
`aa250e4b`, CurseForge 9193319, `1.20.1  Forge` instance `DEPLOYED-v6.4.1`): TerraBlender for 1.20.1 (3.0.1) has no
`EndBiomeRegistry`, and `TerraBlenderBridge.endBiomes` logged a stack trace for every End biome source built (840
lines in one log) — a `ClassNotFoundException` there is now silent. The fix (`1da2a5ad`) is on every branch and
pushed; the other lines ship it with their next release.

**v6.4.0 is released** (2026-10-15) on all six lines — tag `v6.4.0` (`e6c6686b`), CurseForge 9184970–9184975, fleet
`DEPLOYED-v6.4.0` on 11 (ZARP opts out): **zoos are data** (`worldgen/ZooCatalog`: datapack registries
`cityworld:zoo/animal` + `cityworld:zoo/habitat`, bound at level load, sorted by id; the ten residents ship as data;
format in PALETTES.md "Zoos") — the consumer is the owner's **CityWorld-Zoo** mod (`../CityWorld-Zoo`, mod id
`cityworld_zoo`, its own Claude session "zoo": message it if the schema moves) — and **a world-creation hang fixed**:
`CompletableFuture.join()` on a ForkJoin worker runs other queued tasks, so a worker building a river region ran a
neighbour chunk's biome task that waited for that same region (the owner's 26.2 world, jstack at "Preparing spawn
area", since 6.0.0). **Every build-once wait goes through `worldgen/Waiting.join`** (parks via `managedBlock`) —
never a bare `join()` in worldgen. The dev server never hit the race in four fresh worlds; a standalone one-worker
demo deadlocks with `join()` every time and never with `Waiting.join`. Gates: six self-tests PASS, CI green on the
bump heads, halt/exit 0 after a synthetic positive, 1.20.1 reobfuscated.

**v6.3.0 is released** (2026-10-12) on all six lines — tag `v6.3.0` (`1b243627`), CurseForge 9146620–9146626, fleet
`DEPLOYED-v6.3.0` on 11 (ZARP has a hand-copied pre-release test jar of the same code, `915a2f5b`, and its 6.0.0 jar in
`LegendQuest ZARP/cityworld-released-backup/`): **radio towers have a hut you can walk into** (`RadioTowerLot`: 4x4
room three high, door by the ladder, pooled chair + table, lantern, one chest on `cityworld:chests/radio_tower` + the
`_extra` hook — the ONLY container on that table, and decay runs before the fit-out, because ZARP's quest "The
Signal" adds guaranteed loot to it by an `add_table` loot modifier), and **hospital medicine chests keep their
medicine** — a chest with a loot table AND real items saves no items in vanilla, and Lootr's swap
(`setBlock` flag 2) spills them (153 potions + 51 paper on one hospital's floors, 0 after). Gates: six self-tests
PASS on the code heads, CI green on the bump heads, halt/exit 0 after a synthetic positive, 1.20.1 reobfuscated
(489 SRG methods). **NeoForge 26.3 left beta at 26.3.0.76**; the 26.3 line compiles against it (ships on .58-beta,
range `[26.3.0.20-beta,26.4)` admits it).

**v6.2.0 is released** (2026-10-10) on all six lines — tag `v6.2.0` (`87005e1f`), CurseForge 9123060–9123068, fleet
`DEPLOYED-v6.2.0` on 11: **Working lights off puts out every light CityWorld draws** (all three block seams —
`InitialBlocks.put`, `compat/Block.setBlockData`, schematics — run `CityWorldDataMaps.substitute` with lights off:
the new `cityworld:unlit` data map, then any `lit` property false), **the vault keeps its own power**
(`CityWorldDataMaps.ownPower(Runnable)`, a thread-local scope around vault drawing), and **vaults are 4–8 levels**
(`VaultLot.levelsFor`, per vault by seed and platmap, fewer where the world floor is near) with lights fading
bright → dim → dead by floor (`lightKind`: sea lantern / lit oxidized copper bulb, light 4, low enough for spawners
/ unpowered redstone lamp; 1.20.1 has no copper bulb, its dim light is magma), wear and spawners +2/10 and +15% per
level. Self-test records `vault.levels`. Gates: six self-tests PASS (1.21.1 once died on the vanilla hang watchdog
with two tests running, passed alone), CI green on the bump heads, halt/exit 0 on all six after a synthetic positive,
1.20.1 reobfuscated (488 SRG methods; devlibs 0). Newest NeoForge compiles fine on every line except 26.2.0.90,
which fails in NeoForge's own Minecraft recompile (as .88 did) — 26.2 stays on .59.

**v6.1.1 is released for 26.3 only** (2026-10-08 evening, tag `v6.1.1` at `b952aaa0`, CurseForge 9101834, `26.3` instance `DEPLOYED-v6.1.1`): the owner's users asked for NeoForge 26.3.0.58; the 26.3
line now builds on .58-beta (`02166746`, bump `28e49aac`), range unchanged `[26.3.0.20-beta,26.4)`, self-test PASS on
.58. ⚠ **JourneyMap 6.0.8 for 26.3 does not load on .58** (FML 12 removed `ModConfig.Type.SERVER`; CityWorld
registers only STARTUP) — the dev `run/mods` copy had to be set aside for the self-test, and users on .58 will hit
it too. Single-line release, the 5.15.2 pattern: tag at a master docs commit, CI dispatched by hand.

**v6.1.0 is released** (2026-10-08) on all six lines — tag `v6.1.0` (`af9d1f1d`), CurseForge 9100379–9100385, fleet
`DEPLOYED-v6.1.0` on 11: **warm mountains are no longer snow-capped.** A player's "cold next to tropical with no
transition" was the biome matrix, not the climate noise: warm highland was windswept hills/forest, which vanilla
snows above ~y 120, directly above sparse jungle and savanna plateau hills. `CityWorldClimateBiomeSource.highland`/
`peak` now follow vanilla's `OverworldBiomeBuilder` (windswept for cold/temperate only; warm → windswept savanna /
forest / sparse jungle; hot → eroded badlands / windswept savanna / jungle; peaks stony above warm). Measured on seed
2884287148936112549 over 8 km: snow-to-hot borders 1,207 → 126, patch sizes unchanged, 3.3% of chunks change.
Owner tested in game ("much better"). **The offline loop:** `-Dcityworld.probe=survey:biomes` (biome + temperature
maps, grid CSV), `scripts/biome_seams.py`, `scripts/biome_matrix_sim.py` (a Python copy of the matrix scored over
the CSV; its `current` must match the probe pixel for pixel, then the Java must match `candidate` the same way),
`scripts/biome_map_render.py` (the before/after sheet). ⚠ `selftest.sh --compare` reads only master's
`build/selftest/*.json`: copy each worktree's fresh report in first, or it compares yesterday's. Gates: six
self-tests PASS and `--compare` on fresh reports, CI 37810746511 green, halt/exit 0 on all six (synthetic positive
read 2), 1.20.1 reobfuscated (62 SRG names), 26.3 compiles against NeoForge 26.3.0.57-beta (ships on .33).

**v6.0.0 was released** (2026-10-07) on all six lines — tag `v6.0.0` (`5dad4495`), CurseForge 9092756–9092761:
rivers on CityWorld's own land (falls, hollows and finds), the waterside by district on both lands (quays, slips,
loading quays, harbours, beaches, lighthouses, rustic jetties), harbour districts, vanilla-land bridge and quay
fixes. Major version on the owner's call: cities in vanilla Minecraft plus rivers is a new way to play, and
5.19 vanilla-land worlds lay out new chunks differently. Gates: six self-tests PASS and `--compare` agrees on the
pre-bump heads, CI green on the bump heads, halt/exit 0 on all six (synthetic positive first), 1.20.1 reobfuscated.
Sample add-on `all-vanilla-structures-1.0.0` is its own GitHub release.

**Rivers on CityWorld's own land are committed on all six lines (2026-10-06), unreleased** — owner signed off
the look; PORTING.md "▶ Resume here — rivers on CityWorld's own land" has the design, the traps (per-column
rules make pillars; never touch columns below sea level) and the tools. Quays, harbours, lighthouses, city
beaches and flat street crossings followed overnight (2026-10-07), then a day of fixes from his walks (waterside
by district on both lands, harbour districts, vanilla-land bridges and quays, mossy waterfall hollows) — he signed
it off as "looking good". All on six lines, unreleased; master pushed, the five branches not. Next: a release (5.20.0).

**v5.19.1 is released** (2026-10-05) on all six lines — tag `v5.19.1` (`1853f507`), CurseForge 9064267–9064273: vanilla
land failed every chunk with TerraBlender (BoP) or Alex's Caves, because both hook vanilla's `MultiNoiseBiomeSource`
and set it up only for real dimension stems — the inner source answered null. Now `TerraBlenderBridge
.initializeOverworld` and `ModdedBiomeSources.prepareOverworld` (Alex's Caves: key map, cave biomes, seed) prepare it,
the handover falls back to CityWorld's biome on a null, and the river test takes null as no river. Neither mod runs
in the 1.20.1 dev runtime: the owner's instance was the test (both mods' biomes now appear in vanilla land).

**v5.19.0 was released** (2026-10-04) on all six lines — tag `v5.19.0` (`653bff89`), GitHub release with six jars,
CurseForge files 9061385–9061390, fleet `DEPLOYED-v5.19.0` on 10 (`MobHealth - Forge` was running: rerun
`scripts/deploy-fleet.sh --version 5.19.0 --only "MobHealth - Forge"`; ZARP opts out). It is: **vanilla land**
(Customize's Land row, settings group `cities`: cities like villages in a vanilla world, each on its own level,
lifted at the block seam by `InitialBlocks.yShift` + `worldgen/ShiftedRegion`; rivers kept vanilla's and navigable,
`ShorelineLot` quays and natural banks; owner's playtest on his seed passed) and the **block substitutes** data map
(`cityworld:substitute`, both seams + schematics). The **Neutral Palette add-on** is its own GitHub release
(`neutral-palette-1.0.0`, `packs/neutral-palette/`) and **never goes on CurseForge** (CF would serve it as the
latest CityWorld) — `curseforge.yml` now runs only for `v*` tags, and `gh release edit v5.19.0 --latest` puts
CityWorld back as GitHub's latest after an add-on release. Gates: six self-tests PASS, `--compare` agrees, a
vanilla-land city generated on every line (entities lifted on 1.20.1 and 26.3), the add-on measured on 1.21.11,
1.20.1 and 26.3, CI green, halt/exit 0 on all six after a synthetic positive, 1.20.1 reobfuscated. Per-line drift
for the port is in PORTING.md.

**v5.18.0 is released** (2026-10-02) on all six lines — tag `v5.18.0` (`44bb0d4b`), GitHub release with six jars,
CurseForge files 9039342–9039349, fleet `DEPLOYED-v5.18.0` on all 11 deployable instances (ZARP opts out). It is:
**Farmer's Delight support** (kitchens from its cabinets/stove/pots/boards, feasts on dining tables, rice
paddies, rich soil, compost, crates and bales on farms, canvas shop signs — all tag pools, empty and odds-free
without the mod; the mod exists for 1.20.1 and 1.21.1 only, and **its 1.21.1 jar lives in `mc1.21.1/run/mods`**,
so that line's self-test runs with it); **street shops stock their trade** (`chests/shop_<trade>` x14, written
per loot dialect by `scripts/gen_shop_loot.py` — re-run it on `mc1.20.1` and `mc26.3` after picking a change to
it); **a trade per shop chunk** (`StoreBuildingLot.pickShopType`, by position; it was one per building); and
cutting boards hold food instead of the building's loot. Gates: six self-tests PASS and `--compare` agrees on
the pre-bump heads (0 loot tables failing to parse on every line), CI green on the bump heads, halt/exit 0 on
all six (synthetic positive first), 1.20.1 jar reobfuscated, 26.3 compiled against NeoForge 26.3.0.41-beta, and
three owner playtest rounds on 1.20.1. PORTING.md "▶ Resume here — Farmer's Delight". **`scripts/
gen_furniture_tags.py` must only be run with `--static-only`** (a full run drops pools: the scanned instance no
longer has every mod). The owner pasted the 5.18.0 CURSEFORGE.md into the CurseForge page (2026-10-02).

**Open items, none started (2026-10-02) — the owner's playtest is the queue:**
- **ZARP `checkSite`**: a dry-run "would `reserveSite` work here" API was offered (two seeds got no camp: no
  vault within 1500 blocks); the owner has not said yes or no.
- **Astral nexus / map rooms** (Ed's TODOs): parked by the owner "for another one".
- **Farmer's Delight leftovers**: its loot modifiers only reach vanilla tables (CityWorld's `_extra` hooks are
  the seam); rope, safety net, rope fence and baskets unused; skillets stay empty (they refuse an insert through
  the item handler); mall grocer/bakery produce and pies are coded but no mall fell in the measured area.
- **`checkDirectLoad` covers one museum district on MODERN.** A wider one-off (40x40 chunks, MODERN and
  APOCALYPSE, on mc26.2 with its mods) passed on 2026-10-01; widening the permanent check was not done.
- **`mc1.20.1`'s copy of `gen_furniture_tags.py` writes to `tags/block/`** (that line uses `tags/blocks/`): its
  tags arrive by cherry-pick. Do not run the script there.
- The owner's `1.20.1  Forge` instance has two test jars renamed `.jar.disabled` at his request
  (`allstructures-cityworld-test`, `cataclysm-cityworld-compat`). **Leave them off** (his word, 2026-10-02) —
  not an open item, and not something to "restore".

**Tools this arc added to `scripts/`** (each was a scratchpad helper first, and each paid for itself):
`selftest-one.sh <checkout> <jdk> <port>` (one self-test + kill the leftover server by its cwd; two at a time at
most), `scan_jar.sh <jar>…` (the shutdown/Timings/debug gate — prove it on a positive first; it now errors on a
jar it cannot open instead of printing zeros), `wideload.sh` + `debug/WideLoad.java` (FORCED tickets on a block of
chunks at once: the way to reproduce a decoration deadlock and to generate an area for measuring),
`region_tally.py <region dir> <id prefix>` (exact block counts by palette decode), `gen_shop_loot.py` (the
per-trade shop tables, in the checkout's loot dialect).

**v5.17.0 was released** (2026-10-01 night) on all six lines — tag `v5.17.0` (`96b0c1be`), GitHub release with six
jars, CurseForge files 9031937–9031942, fleet `DEPLOYED-v5.17.0` on all 11 deployable instances (ZARP opts out).
It is four things: the **Structures page** (Customize screen → every installed structure set, vanilla's and
mods', on/off; stored as settings `structures: {allow, deny}` over `#cityworld:allowed`; twins follow the
overworld), the **MCA fix** (villagers spawn as `STRUCTURE` residents, so Minecraft Comes Alive converts them),
the **museum deadlock fix** (5.16.0 could hang world creation at "Preparing spawn area" — see "A hang at
Preparing spawn area" below; the self-test's `checkDirectLoad` is the new detector), and on `mc1.20.1` only the
**pack lock config read at startup by hand** (Forge read it before loading it: silent defaults in a shipped jar).
Gates: six self-tests PASS and `--compare` agrees on the pre-bump heads, CI green on the bump heads, halt/exit 0
on all six (detector proved on a synthetic positive), 1.20.1 jar reobfuscated, 26.3 compiled against NeoForge
26.3.0.40-beta, the screen driven on real clients (Vivo) on 1.21.11, 1.20.1, 26.2 and 1.21.1, and the owner's
1.20.1 playtest (world creates, ticked structures appear). His test jars `allstructures-cityworld-test` and
`cataclysm-cityworld-compat` in the `1.20.1  Forge` instance are renamed `.jar.disabled` at his request.
PORTING.md "▶ Resume here — the Structures page and MCA".

**v5.16.0 was released** (2026-10-01) on all six lines — tag `v5.16.0` (`dbfc155b`), GitHub release with six jars,
CurseForge files 9028088–9028093, fleet `DEPLOYED-v5.16.0` on all 11 deployable instances (ZARP opts out and
takes the CurseForge jar). It is the round built from Ed Churchill's own upstream TODO comments — missing roads
(`oddsOfMissingRoad`, dead since 2012), lane lines, ruined tunnels, office atria, helipads, split-level and modern
houses, park gazebos/ponds/benches, cocoa plantations, farmyard wells, climbable bunker towers, monuments on the
hills and in the civic squares — plus museums (four drawn fossil skeletons, exhibits that are worn loot from three
item tags), the reserveSite ring slope for ZARP, scattered loot in furniture-mod storage, and 26.3's red shrub and
shelf mushroom in the overgrowth. Gates: six local self-tests PASS and `--compare` agrees (before the comment
sweep and bump), CI green on the bump head, halt/exit 0 on all six (detector proved on a synthetic positive),
1.20.1 jar reobfuscated, 26.3 compiled against NeoForge 26.3.0.39-beta (the FML `ModConfig.Type` rename does not
touch us: we register only `STARTUP`). PORTING.md "▶ Resume here — Ed's TODOs, museums and monuments" has the
design of each and what each cost. Parked by the owner: the Astral nexus rooms; the boat (his schematics cover it).

**v5.15.3 is released** (2026-09-29) on all six lines: `reserveSite` levels to `y` (5.15.1/5.15.2 gave `y + 1`;
old site files load as ground `y + 1`, and Threadwork passes `y - 1` below 5.15.3), mall cafe stair seats face
their tables, and structure_fit entries are guarded by `mod_loaded`. Tag `v5.15.3` (`6a7b2f91`), CurseForge
9012676–9012681, fleet deployed (branch instances stamped with a sha because the mall fix landed after the bump).
26.2 did not compile against NeoForge 26.2.0.88, but the failure was in NeoForge's own `createMinecraftArtifacts`
recompile, not ours, and no class was removed between .59 and .88; 26.2 still builds on .59.

**v5.15.2 is released for 26.3 only** (2026-09-29): NeoForge 26.3.0.20 renamed the datapack-registry event, so
earlier 26.3 jars crash on current NeoForge; the 26.3 line now builds on .33 and requires .20+. CurseForge 9008253.

**v5.15.1 is released** (2026-09-29): API-only, from the ZARP ask. `CityWorldAPI.findLot(s)`,
`findVaultEntrances`/`vaultEntrance` and `reserveSite` (a persisted, levelled, vault-safe camp site,
`worldgen/ReservedSites`). CurseForge 9007687–9007694, fleet `DEPLOYED-v5.15.1`. PORTING.md "the camp-site API".

**v5.15.0 was released** on all six lines — tag `v5.15.0` (`6dcc8e8d`), GitHub release with six jars, CurseForge
files 9003156–9003161, fleet `DEPLOYED-v5.15.0` on all 11 deployable instances (ZARP opts out). It is the
subway (stations, long links and loops, interchanges, the sloped loop joining an interchange's dead ends),
shopping malls (wings, car parks, lit and dressed shops, per-position loot), and the vault by depth. Gates: six
self-tests PASS, `--compare` agrees, CI green on the bump head, halt/exit 0 on all six (detector proved on a
synthetic positive), 1.20.1 jar reobfuscated (SRG names present).

**⚠ Modrinth no longer publishes on release.** Modrinth rejected the projects under its rule 6.1 (AI-generated
logos/descriptions); the owner won't fight it. `modrinth.yml`'s `release:` trigger is commented out
(`workflow_dispatch` remains). Do not suggest resubmitting.

**NEXT: nothing queued** — the owner's playtest is the queue. PORTING.md "▶ Resume here" sections carry the
subway, mall and vault designs and the playtest rounds that shaped them.

## ▶ The subway, in one breath (shipped in 5.15.0)

A `SubwayStationLot` per urban platmap (claimed first, beside a road, off the road lines 2/7), and every tunnel
chunk a pure function of two stations (`Subway.at`) — east-west lines 24 under the street, north-south 32, so
lines never junction and a station on both is an interchange; an interchange with one line each way joins its
dead ends in a three-chunk sloped loop (`Subway.Ramp`; sloped rails only on a bend's straight arms). Links reach
the first station up to `REACH` (6) platmaps away. **Planning never looks at a neighbour platmap; drawing does**
(`stationNear` → `getPlatMap` at decoration time only). Modern-family only; its own `subways` settings group
because `Features` is at the 16-field cap. `scripts/region_slice.py` (plan / x-section / z-section of a saved
region as characters) is how its shape was read back — and how the owner's hand fixes in his save are diffed
against a regenerated chunk of the same seed.

## ▶ Before that

**v5.14.0 is released** (2026-09-25 evening) on all six lines — tag `v5.14.0` (`1513c89c`), GitHub release
with six jars, CurseForge files 8974359–8974364, Modrinth `XouovttV gH5dPP55 RE5TKg5L QFtsFBcV SS1UebU3
SDDtTAEJ`, fleet `DEPLOYED-v5.14.0` on all 12. Gates: six self-tests PASS, `--compare` agrees, CI green on
every bump head, halt/exit scan 0 on all six — **proved on a synthetic positive, because no real
known-positive jar exists any more** (both 5.8.0 jars on disk were rebuilt after the fix). The ZARP pack
(LegendQuest ZARP, 26.2; its own Claude session) takes only released CurseForge jars and was told.

**NEXT: nothing queued.** The owner's playtest is the queue, as always. Cavern density: confirmed good
(2026-09-30). `ContainerLoot` is now ONE source on every branch; what differs per loader (table key and lookup,
the item-handler capability) is the per-branch `compat/Loot` — keep the branch's copy on a conflict, like
`compat/Material`. Unbuilt ideas from Ed's own upstream TODOs (lane lines, tunnel decay, helipad, park
pond/gazebo, lowland statue, dead `oddsOfMissingRoad`, ...) were swept 2026-09-30 and offered; none asked for.

**What 5.14.0 is** (2026-09-24 evening → 25th; PORTING.md "the owner's next four mods" has the measurements):
- **Four mods from his 1.20.1 instance, read from their jars with `unzip`/`javap`, never wikis.** Alex's Caves
  reaches the overworld only through a mixin on `MultiNoiseBiomeSource`, so CityWorld's biome source never
  had it: five of its biomes now join `#cityworld:cave_pool` with bands `-64..40` (its cave SHAPES are
  `raw_generation` structures gated on the biome at their origin, y -48..59), painted SOLID in its rock
  (`CaveRegions.SOLID_ROCK`: its surface rules replace every stone, and its ores target that rock), and the
  cave-pool decoration pass reads every step but ores (`CAVE_POOL_STEPS`; the mod puts its look in LAKES,
  SURFACE_STRUCTURES, even STRONGHOLDS). Pam's crops are tag entries; Pam's trees needed a seam —
  `#cityworld:orchard/{temperate,cold,dry,tropical}` configured-feature pools grown through the tree's own
  feature (vanilla cherry sits in temperate so the self-test proves the path everywhere). Battle Towers,
  Dungeon Crawl, Cataclysm and Alex's structure sets ship in `#cityworld:allowed` as optional entries.
- **`structure_fit` `reserve: true`** for an underground-step structure with a surfacing part (Dungeon
  Crawl's entrance tower came up through a highrise roof): reserves only the chunks its pieces reaching the
  raw ground touch, plus a one-chunk doorstep — never its buried box.
- **Every container gets a loot table** (`Support/ContainerLoot`, end of `PlatLot.generateBlocks`; the lot's
  `defaultLoot()`, or `ownLootTable()` when that table exists — a schematic's `chests/schematic/<name>` or
  its sidecar's `Loot:`). Three tiers: `RandomizableContainer` deferred, plain `Container` filled now, a
  capability-only mod inventory filled through the handler. **⚠ Ask the REGION for a block entity, never
  the chunk:** a block placed during generation is a `DUMMY` NBT stub in the proto-chunk until
  `WorldGenRegion.getBlockEntity` materialises it; `ChunkAccess.getBlockEntity` answers null, and the first
  version found only the chests `setChest` had already touched — 848 skipped, 0 handled, with three
  furniture mods installed. Every table ends in an `_extra` hook a pack can own (`scripts/add_loot_extras.py`).
- **The armoury** (`Support/Armoury`): item frames from item tag `#cityworld:armoury/weapons`, armour stands
  from `#cityworld:armoury/armour` (`getEquipmentSlotForItem` picks the slot), ammo shelves rolling
  `chests/vault_ammo`. Entities built directly and added through the region — never `create`/`survives`.
- **Large caverns** (`largeCaverns`, `ShapeProvider_Normal.inCavern`): region × room × texture noises, a
  sawtooth on the threshold for shelves, y -52..26, on for MODERN/APOCALYPSE. Owner: *"just the right
  shapes."* `scripts/CavernScan.java <seed> <x> <z> <r>` lists them with `/tp` points from the noise alone.
- **For modpacks:** `worldCreation.lockCustomize` removes the Customize button for a locked preset, so a
  pack's replaced `world_settings` entry is authoritative (Customize is what bakes an inline copy).

**Traps this arc paid for, each once:**
- **A probe that prints the same picture three times has not run.** `scripts/probe.sh` deletes the stale
  `latest.log` first: a leftover `PROBE complete` line made the wait loop kill the new server at once.
- **`modern.json`/`apocalypse.json` name every cave toggle explicitly**, so a style default in
  `styleDefaults` never reaches a preset world; a new Terrain toggle goes in both files. Terrain's codec
  is at its 16-field cap.
- **26.3 has its own loot dialect** (typed rolls, `modifier` not `functions`); a table cherry-picked in the
  1.21 form stops its server at registry load. **1.20.1 keeps `loot_tables/`, `tags/blocks/`, `tags/items/`
  and the `name` key**, and git's rename detection carries master's `value` key straight into them: grep
  after any loot pick.
- **A conflict resolver that asserts before writing leaves the markers in place**, and `git add -A` then
  commits them. Grep for `<<<<` after every resolved pick.

**5.13.0 (2026-09-24) was one idea: the planner knows exactly where every structure will be.** `StructureForecast`
makes vanilla's own `createStructures` call from the planner, for any chunk, before it exists, and the
self-test proves it against the stored start on every version (`checkForecast`: compare footprint, floor
and piece count — never maxY, which a chunk reload rebuilds for a terrain-matching piece). Everything
else follows from it. PORTING.md "▶ Resume here — v5.13.0" has the measurements. The rules, each paid for in a
playtest round:

- **Reserve the real footprint, plus as far as the blend will reach.** Reservation = a forecast start's
  box + `reserveMarginChunks(start)`: one chunk for anything the pad leaves alone, otherwise the same
  taper arithmetic the pad uses. One 2,809-chunk sweep: 1160 → 279 chunks reserved, 804 → 0 reserved for
  a structure that never came. A city planned inside the taper gets lifted around (houses in pits, a road
  into a wall) — so the reservation and the blend must be sized by the SAME number.
- **The blend is sized by the RISE and wobbled by noise.** `PAD_SLOPE` 2.5 blocks of run per block of
  climb, never under 16, capped at 120 (the forecast path gathers 8 chunks out; the region fallback keeps
  the pipeline's one-chunk ceiling). A 40-block rise through a 16-block taper is a terraced pyramid.
- **Blend toward the plane the pad can REACH, never the box bottom.** Outside a piece the ground never
  goes below `seaLevel + 1`; a box bottom can be underground chambers (the cursed pyramid: ~35 blocks
  down), and aiming at it sized an 88-block taper and sank the whole ring to the beach line. Under a
  piece the ground may settle to `seaLevel` (a dry beach in CityWorld), which is what closes the trench
  under a structure that sinks itself below the heightmap (Cataclysm's desert village, `start_height -3`).
- **A beard aims at a FLOOR, a shave at a box BOTTOM.** `box.minY() + groundLevelDelta - 1` is a rigid
  jigsaw's single ground plane — every acropolis piece reported y199 while the hill it cuts sits at y60,
  and the shave shaved nothing. A structure that cuts removes everything from its box bottom up, so a
  shave lowers the plan to the LOWEST box bottom below natural ground and feathers outside; only ever
  lowering. Beards: under a piece the LOWEST floor wins (the base, not the roof); outside a footprint
  only GROUND pieces pull (pieces with no lower-floored piece under them in X/Z), weighted by the square
  of inverse-square so the piece beside you owns the edge (no ridge).
- **Every structure is beard, carve, shave or neither.** Carve = a cavern for something BURIED, halo only
  then. Neither = anything that levels itself (`ScatteredFeaturePiece`) or genuinely floats.
- **Two rules keep the forecast a pure function:** `getBaseHeight` answers RAW terrain (vanilla asks it
  while placing; answering the plan would make a real chicken-and-egg), and no reservation answer is
  memoised before the forecast has bound to its level (a timing-dependent plan). Fill the forecast memo
  OUTSIDE any map lock — a jigsaw assembly inside `computeIfAbsent` is the stall below in another coat.
- **Left as Cataclysm's own:** the acropolis pillar bases one block into the water (its absolute start
  height; identical in a vanilla world). Not worth tricking the heightmap answer, which would float
  every village by one.

**The stall (fixed in the same release).** It was never random: the owner's logs put every 60-80 s
`plan.build` on the SAME platmap of the same seed. `UrbanContext.fillOutBuilding` ignored `setLot`'s
refusal of a reserved chunk, so every monotone path through the reservation re-entered it, building a
fresh lot (256 noise columns) per visit — exponential in the reservation's width. 37,669 ms → 1,040 ms.
And `getPlatMap` no longer plans inside `ConcurrentHashMap`'s bin lock (a resize locks every bin, so one
slow plan froze unrelated workers and the server thread). **A stall that looks random is a platmap: ask
which chunk, and whether the same chunk stalls twice, before reasoning.** Two code diagnoses were wrong;
the restored `Support/Timings` watchdog (at `4671737d^`, strip before shipping) named it in one run.

**Reproducing a modded structure locally.** Cataclysm's jar (like every code mod in the owner's
instance) carries SRG-named mixins that cannot apply in a named dev runtime. What works: a datapack-only
stand-in jar with its `structure_set` JSONs + `*_avoid` tags verbatim, its template pools with
`processors` rewritten to `minecraft:empty`, its NBTs, biome tags stripped to vanilla entries, and a
named transcription of any custom placement type registered under the mod's namespace from a debug
class (deleted before committing — `find me -path '*debug*'` in the jar must read 0). Its jigsaw
assembler is NOT vanilla's, so the pieces are an approximation: good for exercising a mechanism, never
for the real shape — that is the owner's playtest. Recipe in PORTING.md "The stall, found and fixed".

**⚠ Cherry-picking the pad to a version branch:** the branches never received master's `fitIndex`
refactor and a hunk-level merge mixed two generations of that code. Splice master's whole fit-index
and `padPlanForStructures` regions between the two comment anchors that exist verbatim on every branch,
then let the compiler name the API drift (26.x: `ChunkPos` is a record, `pack()`/`x()`; 26.3:
`getStructureTemplateManager`, a `Climate.Sampler` on `Structure.generate`, two-arg
`getStartForStructure`; 1.20.1/1.21.1: ten-arg `generate`, `location()`, Forge's server hooks).
