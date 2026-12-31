# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A fork of **CityWorld** — originally a Bukkit/Spigot 1.14 plugin that procedurally generates worlds
full of cities, roads, buildings, mines, sewers, farms and nature — ported to a modern **NeoForge**
mod, since v5.11.0 to **MinecraftForge on 1.20.1**, and since v7.7.1 to **Fabric** on every version. The port is built in place at the
repo root; the original Bukkit project was removed from the working tree and lives on in git history
as the reference implementation.

**Read `PORTING.md` first.** It is the living plan and the source of truth for decisions, progress,
verified API notes, and what to do next. Start at its "Resume here" section.

| | |
|---|---|
| Minecraft | **this checkout** 1.21.11 — six versions ship (1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3), each on two loaders: twelve jars |
| Loader | NeoForge 21.11.42 here; **MinecraftForge 47 on the 1.20.1 line only**; Fabric on all six versions (since 7.7.1), each a branch of its own |
| Java | 21 here — **17 on 1.20.x, 21 on the 1.21 lines, 25 on 26.1+** |
| Build | Gradle + ModDevGradle (`net.neoforged.moddev`; the 1.20.1 line adds its `legacyforge` addon); Loom on the Fabric lines |
| Licence | **GPL-3.0-only** (see below — non-negotiable) |
| Branch | work happens on `master` (the `neoforge-port` branch was merged into it and deleted) |

## ▶ Resume here (2026-12-27): v8.1.0 is released (language support, twelve jars); next is Cyberpunk, then City Kit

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

### The lines, and what carries a change to them

- **A change goes to TWELVE lines**: six Minecraft versions, each on NeoForge (MinecraftForge on 1.20.1) and on
  Fabric. `master` is 1.21.11 NeoForge. Worktrees in `../CityWorld-ReForged-worktrees/`: `mc1.20.1`, `mc1.21.1`,
  `mc26.1`, `mc26.2`, `mc26.3`, and for Fabric `mc1.20.1-fabric`, `fabric-1.21.1` (branch `mc1.21.1-fabric`),
  `mc1.21.11-fabric`, `mc26.1-fabric`, `mc26.2-fabric`, `mc26.3-fabric`. Each line's dialect is in memory
  `cityworld-fabric-port`.
- **A Fabric client change is gated by `scripts/mixin_targets_check.py` on every line, BAD 0.** The server self-test
  loads no client class: three 26.x Fabric lines once crashed at start with every self-test green.
- **Porting master's source to the lines** is by the tools in `~/.cache/cityworld-roads710/tools/` (`port-rail2.py
  <worktree> --base <old master src> --src <new master src>`, a three-way merge in the line's dialect; `lost-hunks.py`,
  `vsmaster.py`, `verdict2.py <line>`, `probe2.sh`). The bases are saved copies of master's `src`
  (`~/.cache/cityworld-base-rN/src`): r25 is master's `src` as released in 8.1.0; **r28 is master's `src` as every line carries it in 8.2** (r27: before the railways' default). Run a
  second round over uncommitted work with `--ours worktree`. ⚠ The tool's resolvers for `CityWorldRegistries` and
  (Fabric) `CityWorldServerEvents` keep the line's file: a NEW registry and its bind must be added by hand there.
- **After any port, compare the self-test report's KEYS and `roads.laid` with master's**, not only pass/fail. Port
  round 8 dropped the highways between towns AND their self-test check from ten lines, and every self-test passed
  (memory `port-merges-drop-hunks-silently`).
- **Create and MTR track, their trains, and the metro in a track mod's track are on three lines only** (`integration/`): `mc1.21.1`, and since 8.2
  `mc1.20.1` and `mc1.20.1-fabric` (there in worlds stamped 82 and later). Master has no kits: a port round onto those lines must keep their files, and a change to
  the kits goes to all three. Their 27 settings texts: `~/.cache/cityworld-82port/line_texts.sh <worktree>`.
- **The self-test's plan hashes**: c4b95b7c / 5be00684 / fd6df8c0 (the 1.21.1 lines their own, f29cd995 / 5be00684 /
  fa29df71). They plan without road kinds, so they cannot see a road-kind feature; grep every report for
  `populateLots FAILED` too.
- **New generation behaviour is gated on the world's `made_with` stamp**, so an old world does not change: 74 building
  kinds, 75 tubes, 77 the settlement spill, 78 road kinds and all of 8.0. **82 all of 8.2** (the thirteen
  presets carry it; `CityWorldGenerator.flatWalls` is the test for it).
- **The settings codecs are at sixteen fields** (top level, `Roads`, `Cities`, `Features`): a new setting goes in a
  nested group (`Tail`, `Roads.Kinds`, `decay`).
- **Two worldgen rules 7.6 and 7.8 paid for:** on vanilla land `shift` is only for what is written straight into the
  ProtoChunk (anything through the chunk wrapper or the region is raised already); and reading ANOTHER platmap's plan
  is for drawing only, never while a platmap is planned (it joins itself).
- **Probes while master's `run/` is busy** go to the side copy `~/.cache/cityworld-sidebuild` (port 25630; give
  `JAVA_HOME` and a port in the same call). The dev `run/mods` hold mods that change a measurement (Improvement
  Minecarts, Slash Rails, Railcraft): move them aside for a vanilla number and put them back.
- **`selftest-one.sh` takes over 45 minutes with two running at once**: never wrap it in a short `timeout`.

### Released 2026-12-25: the add-ons on Fabric (1.1.0 of all three)

Owner, 2026-12-24: "zoo - compass - Terrarium Compatibility - can we make fabric versions of these", then "bump the
versions as appropriate and release add ons". Each add-on has a Fabric branch per line (`mc<v>-fabric`) beside its
NeoForge ones, and one release carries both loaders' jars:
- **CityWorld Compass 1.1.0**: twelve jars, CurseForge 10590001–10590018; also "Seeking the nearest city".
- **CityWorld: Zoo 1.1.0**: ten jars, CurseForge 10590096–10590106; also `sounds/credits.md` in lower case.
- **CityWorld: Terrarium Compatibility 1.1.0**: four jars, CurseForge 10589948–10589952.
All announced. Each repo's upload script now reads a jar's `-fabric` suffix (CityWorld's rule). The account, the
traps and the client rig on Vivo are in memory `cityworld-addons-fabric-port` and each add-on's `CLAUDE.md`; the
tools are in `~/.cache/cityworld-addons-fabric/` (its README lists them). Left for the owner: paste each add-on's
`CURSEFORGE.md` into its page (they now say Fabric); the 1.1.0 add-on jars are in none of his instances.

### Open items carried forward

Each was open when last written: check its entry in `HISTORY.md` before acting.
- **Owner's standing to-dos:** make (almost) every gameplay constant a setting (memory `constants-should-be-configurable`);
  better biome blending (not scoped); the ruined Nether twin's rivers (lava / dry ravines / none, no pick yet).
- **Named as next after roads (owner, 2026-12-16):** the warped forest missing from the ruined Nether with BoP
  installed (memory `cityworld-warped-gone-with-bop`).
- **Compat to look at:** Modern Life (WITH a space, Modrinth `modern-life`, furniture; same mod id `modernlife` as the
  Modernlife economy mod 6.10 supports, so the two cannot share a pack).
- **Waiting on the owner:** the old statue players' real account names or skin PNGs (Joster, Judgement, Knife, Richard,
  Spiritwind, L88t, Carasamara; their hand-built schematics stay meanwhile). Issue #10 (Abyssia) is on hold.
- **His call, not made:** mc26.3's `neo_version` is still 26.3.0.58-beta (the jar runs on 26.3.0.119); the four packs'
  `lowcodefml` deprecation WARN; a 26.4 port.
- **Not built:** building kinds in neighbourhoods and farms (only `UrbanContext` deals them), a police yard with cars;
  a shared corridor for two railway lines into one city; the `Platform` seam into the six NeoForge lines; the
  Cyberpunk mod's preset still stamps 75.

## Licence — important

Upstream CityWorld is **GPL-3**, so this port is a derivative work and **must stay GPL-3**.
GPL-3 → MIT is not permitted. Don't "helpfully" relabel it. (An early `mod_license=MIT` was an
unverified assumption and has been corrected.)

A useful consequence: because we're GPL-3 and Bukkit's API is GPL-3, we **may vendor** Bukkit's
`SimplexNoiseGenerator`/`SimplexOctaveGenerator` (with attribution) to preserve CityWorld's exact
terrain shape. See `PORTING.md`.

## Build & run

There is **no system Java**; the JDKs live in `./tools/` (git-ignored) — `jdk17`, `jdk21` and `jdk25`.
**This checkout (1.21.11) needs JDK 21**; the worktrees need their own (17 for 1.20.1, 25 for 26.x), and
they reach these same JDKs through a `tools` symlink:

```bash
export JAVA_HOME="$PWD/tools/jdk21"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew compileJava   # fast inner loop while porting
./gradlew build         # -> build/libs/cityworld-<version>.jar
./gradlew runServer     # dev dedicated server
./gradlew runClient     # dev client (needs a display)
```

- `./deploy.sh` builds and copies the jar into the CurseForge test instance
  (`CityWork-ReForged`); it sets `JAVA_HOME` itself.
- The dev server's `run/server.properties` is already set to `level-type=cityworld\:city`, so
  `runServer` generates using our generator. **Delete `run/world` to force regeneration.**
- Gradle can't forward piped stdin to the server console — to verify in-world behaviour, register a
  temporary `ServerStartedEvent` listener that logs what you need, rather than piping commands.
- **Build the version branches in their worktrees, don't switch branches here.** `master` is 1.21.11;
  `mc1.20.1`, `mc1.21.1`, `mc26.1`, `mc26.2` and `mc26.3` are checked out permanently at
  `../CityWorld-ReForged-worktrees/{mc1.20.1,mc1.21.1,mc26.1,mc26.2,mc26.3}` (and the six Fabric worktrees listed
  under "Resume here"), each with a `tools` symlink back to this
  checkout's JDKs (`tools/` is git-ignored, so a worktree has none of its own). Build with an explicit
  `JAVA_HOME` — **1.20.x needs JDK 17, the 1.21 lines need JDK 21, 26.1+ needs JDK 25**. A new Minecraft line is a worktree
  branched from the previous one plus `gradle.properties`/MDG bumps, then compile-fix against the
  decompiled sources; **26.3 was not a one-liner** (PORTING.md "26.3 port — what actually moved": the
  density engine, `ConfiguredFeature`, `buildTerrain`, concurrent registry loading, loot-table schema). `compat/Material.java` is generated per
  branch: a cherry-pick that conflicts on it is resolved by taking the branch's copy and re-running
  `scripts/gen_material.py` there (the template edits live in the script):

  ```bash
  cd ../CityWorld-ReForged-worktrees/mc26.2
  JAVA_HOME="$PWD/tools/jdk25" PATH="$PWD/tools/jdk25/bin:$PATH" ./gradlew build
  ```

  **Why, and it is not just tidiness:** the owner often has a second Claude session working in this
  repo (the sablecraft.co.uk website one). Switching branches in the shared checkout rewrites its
  files underneath it (when `WEBSITE.md` was tracked on master only, a switch tried to delete it and
  aborted — or worse, landed mid-edit). `WEBSITE.md` is now **git-ignored and local-only**: it is the
  note-passing file between this session and the website one, so read and write it freely, never
  commit it. Worktrees keep `master`'s tree still. They share
  the Gradle cache, so a build there is no slower after the first.
- **The ship loop** (used ~30 times in the furniture arc, every trap below hit at least once):
  commit on master → `git cherry-pick <EXPLICIT SHA>` in the worktree (**never `$(git rev-parse
  HEAD)` in a chain — it resolves to the worktree's own HEAD**; hit six times) → **one commit per
  cherry-pick invocation** (multi-commit picks stall the sequencer) → **verify `git log` shows your
  sha before building** (a `| tail -1` once masked a conflict through three "successful" deploys) →
  PALETTES/PORTING/CHANGELOG conflicts resolve `--ours` (docs live on master) → build → deploy →
  `DEPLOYED-$(git log --format=%h -1)` stamp → selftest. F3 shows a jar mtime stamp in-game, so
  "is the game on the new jar" is checkable at a glance.
- **Debugging worldgen: measure, don't hypothesize.** `-Dcityworld.diagnostics=true` sweeps every
  tag pool at startup and shouts empties (the classic silent-fallback bug class);
  `-Dcityworld.probe=<chunkX>,<chunkZ>` (via `JAVA_TOOL_OPTIONS` on `runServer`, seed pinned in
  `run/server.properties`, `rm -rf run/world`) force-generates a region, dumps per-layer block
  tallies + furnishing traces, and halts. The probe solved in two runs what four patch-and-playtest
  rounds could not. Verify fixes by re-probe BEFORE deploying.
  **`-Dcityworld.watch=<x>,<y>,<z>`** (world coords, alongside the probe) logs every write to that cell
  with the CityWorld stack behind it — "who draws this block?" answered in one run (the line-of-blocks
  building was `drawInteriorColumns` through a CENTER stairwell; zero WATCH lines after the fix).
- **⚠ Read `PROBE: dimension <id> generator <class>` BEFORE believing any number from it.**
  Until 2026-09-17 the world presets defined **vanilla** realms (CityWorld's were swapped in by `CityWorldRealms`
  from the Customize toggles, which a dedicated server never goes through), so `runServer` gave a vanilla Nether
  and End — and with BoP installed the wrong world still shows crimson forest and withered abyss, so it looks
  convincingly right. Four probe runs measured the wrong dimension on 2026-09-16 and "proved" a fix using blocks
  vanilla's own surface rules had placed; it was committed, pushed and deployed before the generator line was
  read. The presets now ship CityWorld's Nether and End, so a **fresh** `run/world` has them — one made before
  that, or with its realms switched back, does not, and the line is still the first thing to read.
  `CityWorldChunkGenerator` = ours, `NoiseBasedChunkGenerator` = vanilla (PORTING.md has a
  `run/world/datapacks/` recipe for forcing either), and `-Dcityworld.probe=find:biome:<id>` checks a biome is present before you call its feature
  broken. Three more probe traps, each of which cost a run: the **server watchdog kills any sweep over 60s**
  (it runs as one long tick — set `max-tick-time=-1` in the gitignored `run/server.properties`); a roofed
  dimension's `WORLD_SURFACE` is the *ceiling*; and a small sweep sits in ONE biome, so zero there means
  "wrong place", not "broken".
- **Shape questions need a picture, and there are two that need no client.** `-Dcityworld.probe=survey:end`
  (with `-Dcityworld.probe.dim=minecraft:the_end`) prints the End's *plan* as a chunk map — void, island, road,
  structure — for 10,000 chunks in 5 s without generating one; it found 40-chunk roads across the void and 685
  farms on end stone in its first two runs. `scripts/region_render.py <region dir> x0 x1 y0 y1 z0 z1 out.png`
  renders a generated box as a plan plus a side elevation (kill the server first so the region is flushed;
  1.21.11's End is `run/world/DIM1/region`, 26.x's `dimensions/minecraft/the_end/region`). Block tallies said the
  first End was fine; one screenshot said it was chunk-square slabs. And when "the map says city, the world says
  empty", `-Dcityworld.probe.radius=N` now prints `PLANvWORLD` — per swept chunk, the planned lot class and how
  many blocks stand above the street — which is the disagreement itself, chunk by chunk. The owner's F3 line
  (`context NeighborhoodContext` over `EndNatureLot nature 100%`) diagnosed the levelled-empties bug in one
  screenshot; ask for F3 before hypothesising.
- **Overriding another mod's datapack file takes two things, and each fails differently.**
  (1) `ordering="AFTER"` on an optional dependency in the `neoforge.mods.toml` template — a mod's pack only
  wins a file conflict if it sorts after the mod it overrides; without it the override is a **silent
  no-op** (measured identical block counts either way). (2) A
  `"neoforge:conditions": [{"type": "neoforge:mod_loaded", …}]` guard — the file references that mod's
  objects, and when the mod is absent the reference is unbound, which fails the **whole registry load** and
  **stops the server starting at all** (`Unbound values in registry …`). A dangling *feature* reference is
  fatal; a dangling *tag* entry is merely dropped. The self-test caught this on the two branches that have
  no BoP in `run/mods` — which is exactly why every branch gets tested, not one.
- **⚠ A hang at "Preparing spawn area" is a DEADLOCK until a thread dump says otherwise — and no sweep can
  reproduce it.** 5.16.0's museum podium called `ItemFrame.setRotation(int)`, which notifies comparators through
  the frame's level — the real `ServerLevel` — from a generation worker: `hasChunkAt` → `getBlockState` →
  `getChunk` joins the server thread, which is waiting for that chunk. `hasChunkAt` is true only when the chunk
  already holds a FULL ticket while it decorates (spawn area, teleport, login, forced chunk); a chunk that
  decorates as its neighbour's ring answers false, and every probe, sweep and self-test loads chunks one after
  another, so each had already decorated as a neighbour. The self-test's `checkDirectLoad` (FORCED tickets on a
  whole museum district at once, via `updateChunkForced` — `setChunkForced` loads synchronously and hangs the
  harness itself) is the only check that sees this class. **An entity built during decoration holds the real
  level: read any vanilla method you call on it, and take the overload that does not notify.** To dump the
  owner's hung game from WSL: `tasklist.exe` for the big `javaw.exe` PID, then
  `/mnt/c/Users/darre/.gradle/jdks/eclipse_adoptium-21-amd64-windows.2/bin/jstack.exe <pid>`.
- **A quiet worldgen failure looks like scarcity, and the plan hash does not see it.** `ShapeProvider.populateLots`
  catches every exception and logs `populateLots FAILED`; the platmap then generates as nature. A coin-flip pool
  hook called twice (`garageDoorPool()`) handed `MaterialTags.pick` a null tag, and for half a day every
  industrial district was silently dropped while the plan — measured before population — hashed identical. Grep
  any probe or self-test log for `FAILED` before believing "there is little of X"; `MaterialTags.resolve(null)`
  is now an empty pool, and a hook that rolls odds must be called once.
- **Lot connection keys are positional, and a replaced lot's neighbours keep matching it.** `ConnectedLot`'s key
  comes from the chunk position; flood-filled copies take the source's key; `CivilizedContext.validateMap`
  swaps a `trulyIsolated` STRUCTURE with an isolated neighbour for a fresh backfill lot — which is born with
  the same positional key the copies carry, so a warehouse counted a silo battery as its own wing and drew no
  wall. `isConnected` now also requires the same kind of lot; a lot meant to cluster is not `trulyIsolated`.
- **⚠ Nothing in the shipped jar may be able to stop a server, and no dormant diagnostic code ships either** (the
  rule is in the global `~/.claude/CLAUDE.md`; CurseForge rejected 5.7.0 and 5.8.0 over `server.halt(false)` behind
  developer flags). Here: ending a headless run belongs to the script that starts it (the harness logs
  `SELFTEST: complete`, `scripts/selftest.sh` waits for it and kills the run's **process group**: never the gradle pid
  alone, or an orphaned server holds port 25599 into the *next* run). Every release is gated by `scripts/scan_jar.sh`
  on every jar AFTER it has been proved on a positive (`javap -p -c`, grep `\.halt:|System\.exit:`, and halt()'s
  intermediary names `method_3747` / `method_73822` on Fabric; one `javap -cp . <all classes>` a jar, not one a
  class, which takes over ten minutes). The old 5.8.0 jars are gone
  (2026-12-28): make the positive, a jar of one class that calls `System.exit` and one named `Timings` (reads 1/1). `Support/Timings` was stripped
  for the same reason: restore it from history for a debugging session, strip it again before shipping.
- **Never compile in a checkout whose dev server or self-test is running.** `runSelfTest`/`runServer`
  run off that checkout's `build/classes`; a `compileJava` mid-run replaces class files under the JVM
  and the harness dies with `NoClassDefFoundError: …CityWorldSelfTest$1`. That is a race, not a code
  fault. Master and each worktree have separate build dirs, so build *another* checkout meanwhile.
- **Furniture mods are three families** (see `PALETTES.md`): Macaw's + Refurbished (tags/data map
  generated by `scripts/gen_furniture_tags.py` — re-run it when THOSE mods update) and Fantasy's
  Furniture sets, which share one vocabulary (`src/main/resources/cityworld/furniture_vocabulary/`)
  and are recognised from the block registry at runtime by `Support/FurnitureSets` — a new set needs
  NO regen or rebuild. Multi-block pieces place through `SupportBlocks.setFurniture` only; both plain
  `setBlock` overloads route declared furniture there, so never bypass it for pool furniture.
- **Two placement rules that each cost a playtest round:** (1) anything drawn between `claimStairs`
  and `drawStairs` (columns, `lightInterior`) must consult `isStairClaimed` — the stairs cut later;
  (2) a "wall" for art/sconces/shelves is `isWallBacking` (full cube, sturdy, not glass, not pooled),
  checked behind EVERY cell of a wide piece, and blocks go before entities (a painting is invisible to
  `isEmpty`, so a chandelier chain went through one).
- **⚠ Every release triggers the release announcer** (owner, 2026-11-24: GitHub ran its half-hourly schedule only
  every 7–11 hours): after the GitHub release, `gh workflow run announce.yml -R Sablednah/release-announcer -f
  repo=Sablednah/CityWorld-ReForged -f tag=<tag> -f dry_run=false`, for the `v*` tag and each add-on tag. The
  schedule is the backstop; an announced release is skipped.
- **⚠ Every release updates the wiki: `scripts/gen-wiki.sh --push`** (owner, 2026-10-26: *"fold 'update the wiki'
  into the rollout process"*). The wiki is GENERATED from `CURSEFORGE-CONFIGURATION.md`, `CURSEFORGE-COMMANDS.md`,
  `PALETTES.md`, `LOOT.md`, `BIOMES.md` (biome mods and biome datapacks, 6.11) and `NODES.md`. It had gone a month and fifteen releases stale, with no loot page and
  none of 5.19–6.8's settings, when a user was about to be pointed at it. So the release recipe is: user-facing
  changes go into those docs in the release's docs commit (a new setting -> its row in CURSEFORGE-CONFIGURATION.md;
  a new or changed loot table -> LOOT.md, and `scripts/gen_style_loot.py`/`gen_shop_loot.py` if generated), then
  after the tag `scripts/gen-wiki.sh` (dry run: read the diff) and `--push`, and tell the website session (WEBSITE.md)
  what changed. A release with "nothing to publish" from gen-wiki is fine; a release that added a setting is not.
- **Fleet deploy: `scripts/deploy-fleet.sh`** (`--dry-run` first). Twelve CurseForge instances carry a
  CityWorld jar — five on 1.21.11 (`CityWork-ReForged`, `MobHealth - Forge`, `Neoforge 1.21.11 - sci
  fi/wasteland`, `Standards`), `26.1.2`, three on 26.2 (`26.2`, `26.2.test`, `BoP+Cityworld`), `26.3`, `1.21.1`
  and **`1.20.1  Forge`** (⚠ TWO spaces in that folder name — `--only` matches the exact basename, so
  `--only 1.20.1` silently matches nothing and reports "no instances carry CityWorld"). The
  fleet is whatever `Instances/*/mods` already holds a `cityworld-*.jar` or `DEPLOYED-*` stamp, so a
  brand-new instance is invisible until one jar is copied in by hand; the
  script reads each instance's Minecraft version from `minecraftinstance.json`, picks the newest
  built jar for it across master + the eleven worktrees, by Minecraft version AND loader (the six Fabric
  instances, made 2026-12-14, take their `-fabric` jars; `--version X.Y.Z` for a release, `--build` to
  build them all first), and stamps `DEPLOYED-<sha|vX.Y.Z>` (vX.Y.Z when the jar's Build-Commit is
  the tag or a "Bump to X.Y.Z" commit). A running game locks its jar ("Permission denied") — the
  script reports SKIPPED and carries on; rerun for that one after the game is closed.
- **Kill the previous `runServer` before starting another.** A backgrounded one keeps the dev port —
  **25599**, not 25565 (`run/server.properties`; the self-test moved off 25565 because it collided
  with another mod's dev server, override with `CITYWORLD_SELFTEST_PORT`). The second run then fails
  with `bind(..) failed: Address already in use` → `Failed to initialize server` → a crash report and
  an NPE in `overworld()` on shutdown. That reads like a code fault and isn't one. Kill it **by PID**
  and confirm the process is gone — `pkill -f "gradlew runServer"` returns success without killing
  the JVM, which then holds `run/world/session.lock` and the next run dies with
  `DirectoryLock$LockException: already locked` instead. Never match a `pkill`/`pgrep` pattern that
  appears in your own command line: it kills your own shell.
- Versions/metadata live in `gradle.properties` and expand into
  `src/main/templates/META-INF/neoforge.mods.toml` at build time — **edit the template and
  gradle.properties, never a generated `mods.toml`**. On the **1.20.1 Forge** line that template is
  `META-INF/mods.toml` instead, and its schema differs: `mandatory=true/false`, not `type="required"`.
- Mod id `cityworld`; `@Mod` entrypoint `me.daddychurchill.CityWorld.CityWorldMod`.
- **⚠ The 1.20.1 Forge line breaks six rules the NeoForge lines let you assume** (full account in
  PORTING.md "1.20.1 **Forge**"; released as v5.11.0):
  1. **`pack.mcmeta` is MANDATORY.** Forge injects no pack metadata, so without that file Minecraft
     discards the **entire mod datapack** — every tag empty, no world preset, no dimension. NeoForge
     synthesises it, so no other branch ships one. One missing file, 21 self-test failures.
  2. **Ship `build/libs`, never `build/devlibs`.** legacyforge writes **same-named jars** to both and
     only `build/libs` is reobfuscated (check the SRG count, not the filename). The dev-mapped one
     installs and loads fine, then crashes at every access-transformed call site.
  3. **Verify an override of a vanilla method by its SRG name**, not the readable one —
     `getScrollbarPosition` ships as `m_5756_`. Grepping the readable name finds nothing and looks
     exactly like "the fix never made it into the build". Map it via
     `build/moddev/artifacts/intermediateToNamed.srg`, and `javap -p -cp .` — the `-cp .` is not optional.
  4. **`scripts/selftest.sh` writes `run/eula.txt` itself.** NeoForge's dev `runServer` accepts the
     EULA; the legacyforge path does not, and a clean checkout has no `run/` at all.
  5. **The `@Mod` class needs a no-arg constructor**; FML injects nothing. Get the bus and container
     from `FMLJavaModLoadingContext.get()` / `ModLoadingContext.get()`.
  6. **CI compiles it against the game's raw jar**, where every constructor argument is named `o`: an anonymous class whose parent takes two arguments
     compiles here and not there. Before pushing this line: `CI=true ./gradlew compileJava --rerun-tasks`.
- **⚠ The workflows live ONLY on `master`, deliberately — so no push to a version branch ever runs CI.**
  Every branch used to carry its own copies, cut at different times and never synced, and they had
  drifted badly: `mc26.1` fired on its own pushes while `mc1.20.1` and `mc1.21.1` did not, `mc26.2` and
  `mc26.3` had no workflow at all, and the version branches' `curseforge.yml`/`modrinth.yml` were still
  the pre-fix copies that hardcoded the NeoForge loader. Deleted from every version branch on
  2026-09-21 (owner's call: *"cant drift if they dont exist"*).
  **The gate is a `master` push**, whose matrix checks out each branch's head (`actions/checkout` with
  `ref: ${{ matrix.branch }}`) — so coverage is unchanged. **Push the version branch FIRST, then
  master**, or the gate tests a tree you are not releasing. Note `paths-ignore: ['**.md', …]`: a
  docs-only commit deliberately fires nothing.
- **The publish scripts key their loader off the Minecraft version** (`1.20.* -> Forge/forge/Java 17`,
  else NeoForge). Both once hardcoded NeoForge, which was invisible until the first non-NeoForge jar.
  The scripts also read a loader suffix off the jar (`+mc1.21.1-fabric` -> Fabric, with Fabric API a required
  dependency); an unknown suffix stops the upload. After an upload read the workflow log's
  `Minecraft <v> = <id>, <Loader> = <id>` line: that lookup needs the API token and cannot be tested locally.

## Reading the original Bukkit source

It is **not in the working tree**. Two ways in:

```bash
# One file, from the last pre-port commit (stable sha; 9827bcf removed the tree):
git show 251078e:src/me/daddychurchill/CityWorld/Support/AbstractBlocks.java

# Or restore the whole reference tree (self-bootstrapping; finds the commit itself):
python3 scripts/gen_material.py     # -> /tmp/cityworld-portgen/bukkit-ref/src/...
```

That script also extracts decompiled Minecraft sources to `/tmp/cityworld-portgen/mcsrc/`. Grep them
to **verify API signatures instead of guessing** — 1.21.11 renamed and reshaped things (see the
"1.21.11 API notes" in `PORTING.md`; e.g. `ResourceLocation` is now `Identifier`).

## Conventions specific to this port

- **Package tree is preserved**: ported code keeps the original `me.daddychurchill.CityWorld.*`
  packages (minimizes churn across ~300 files, keeps attribution). The Gradle group id is lowercase
  `me.daddychurchill.cityworld` — that's fine, it needn't match.
- **Port by mechanical transform, not retyping.** Large files (e.g. the 768-line `AbstractBlocks`)
  were ported by scripting the import/type swaps and then fixing residuals against the compiler.
  Preserve the original logic and comments; keep diffs reviewable.
- **`compat/` holds the Bukkit shims** — the trick that makes this tractable:
  - `Material` — interned wrapper over `Block`/`BlockState` **and** `Item`. Its constant block is
    **generated by `scripts/gen_material.py` — do not hand-edit**; change the generator and re-run.
  - `BlockFace` → vanilla `Direction`; `WoodSpecies` → Bukkit `TreeSpecies`.
  - `Block` → Bukkit's live positioned block (`LevelAccessor` + `BlockPos`).
  - Mappings worth remembering: Bukkit `BlockData` ≡ modern `BlockState`; Bukkit "apply physics" ≡
    vanilla update flags (`UPDATE_ALL` vs `UPDATE_CLIENTS`).

## Architecture being ported

The original funnels nearly all Bukkit block coupling through one seam, which is what makes this
possible:

- **`AbstractBlocks`** → **`InitialBlocks`** (generation side, on `ChunkAccess`) — **done**.
- **`SupportBlocks`** → `RealBlocks`/`RelativeBlocks`/`WorldBlocks`/`CornerBlocks` (decoration side,
  on `LevelAccessor`) — **done**. Rests on one abstract method, `getActualBlock(x,y,z)`.
- **`PlatMap`** — a 10×10 grid of chunks; the unit of city planning. Seed-deterministic (important
  for the multithreaded modern chunk pipeline).
- **`PlatLot`** subclasses (`RoadLot`, `BuildingLot`, `ConnectedLot`, `NatureLot`, …) — one chunk's
  worth of "what goes here".
- **`Context/`** (`DataContext` subclasses) — decide which lots populate a PlatMap.
- **Provider pattern** (`Plugins/`) — `ShapeProvider`, `CoverProvider`, `OreProvider`, `TreeProvider`,
  `LootProvider`, `MaterialProvider`, `PasteProvider`, … selected per world style/environment.
- **`Support/Odds`** — deterministic RNG wrapper; prefer it over raw randomness.

**⚠ The brain is one mutually-recursive cycle** (`ShapeProvider ↔ PlatMap ↔ PlatLot ↔ Context ↔
Plugins ↔ Rooms ↔ Clipboard`) — measured: every seed yields the same 316-file / ~40k-line closure.
**There is no "terrain-only" slice.** Port it as a mass transform in waves plus shims. The cycle's
edges are often thin (single method signatures), so they can be stubbed to break it.

Modern worldgen wraps this in a codec-registered `ChunkGenerator` (`worldgen/CityWorldChunkGenerator`,
registered `cityworld:city`), exposed as both a dimension and a world preset. **The port is complete
and the brain is wired in** — it generates real CityWorld terrain, cities, interiors, mines, caves and
decoration across 13 world styles, on six Minecraft versions across three loaders (1.20.1 on
MinecraftForge; 1.21.1, 1.21.11, 26.1, 26.2, 26.3 on NeoForge; all six on Fabric). It suppresses *most* vanilla
structures/decoration/carvers so CityWorld owns the chunk, with deliberate exceptions: strongholds,
trial chambers and ancient cities are placed (see PORTING.md), and vanilla biome features may decorate
wild land depending on `world.wildDecoration`.

**The other realms (5.9.0) invert that.** The ruined Nether is the overworld's twin (`twin_of`, same plan,
`environment: nether`, decayed harder) on CityWorld terrain. **The End is vanilla's terrain everywhere** —
`vanillaEnd()` (a real `NoiseBasedChunkGenerator` inside ours) fills every chunk, and CityWorld only *reports*
those heights to the planner (`worldgen/EndTerrain`, an exact re-implementation of `NoiseChunk`'s
interpolation, proved column-for-column against `getBaseHeight` by the self-test) so upstream's "buildable =
flat at street level" rule puts cities on island tops. `ShapeProvider_TheEnd` shapes nothing: it terraces the
ground only under built lots plus a 12-block apron, keeps island roads (`keepsIsolatedRoads`), thins by a
regional noise (`settled`; retune with `-Dcityworld.end.settled=<n>` + `survey:end`), and answers no to every
shaft/cave. Its biomes come from the real `TheEndBiomeSource` through `EndTerrain.sampler()` — that is the
only way TerraBlender/BoP End biomes exist, because TerraBlender mixes into that class. **BoP + TerraBlender
are installed only in the `mc26.2` worktree's `run/mods`** — verify any mod interaction there. All 13 world
presets ship both realms by default; the Customize toggles switch either back to vanilla.

**Verify changes with `scripts/selftest.sh`** — a headless dedicated server on a fixed seed that
checks ~88 things and writes a JSON report per Minecraft version. It exists because "looks right in
game" repeatedly disagreed with what the code did; several bugs in this project were a feature
silently doing nothing while looking exactly like working software.

## Reference port

`../MobHealth-Forge` is a completed NeoForge port of another Bukkit plugin by the same author. Its
Gradle setup, `mods.toml` template, config (`ModConfigSpec`), Brigadier commands, and permission
handling are the patterns this project copies. (It's a simple event-driven mod, so it has no
worldgen or registration examples.)
