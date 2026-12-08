# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A fork of **CityWorld** — originally a Bukkit/Spigot 1.14 plugin that procedurally generates worlds
full of cities, roads, buildings, mines, sewers, farms and nature — ported to a modern **NeoForge**
mod, and since v5.11.0 to **MinecraftForge on 1.20.1** as well. The port is built in place at the
repo root; the original Bukkit project was removed from the working tree and lives on in git history
as the reference implementation.

**Read `PORTING.md` first.** It is the living plan and the source of truth for decisions, progress,
verified API notes, and what to do next. Start at its "Resume here" section.

| | |
|---|---|
| Minecraft | **this checkout** 1.21.11 — six lines ship: 1.20.1, 1.21.1, 1.21.11, 26.1, 26.2, 26.3 |
| Loader | NeoForge 21.11.42 here; **MinecraftForge 47 on the 1.20.1 line only** |
| Java | 21 here — **17 on 1.20.x, 21 on the 1.21 lines, 25 on 26.1+** |
| Build | Gradle + ModDevGradle (`net.neoforged.moddev`; the 1.20.1 line adds its `legacyforge` addon) |
| Licence | **GPL-3.0-only** (see below — non-negotiable) |
| Branch | work happens on `master` (the `neoforge-port` branch was merged into it and deleted) |

## ▶ Where this is, and what's next (2026-10-15)

**▶ Resume here (2026-12-08): v7.4.0 is RELEASED, and CityWorld: Cyberpunk 1.0.0 with it.**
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
  `../CityWorld-ReForged-worktrees/{mc1.20.1,mc1.21.1,mc26.1,mc26.2,mc26.3}`, each with a `tools` symlink back to this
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
- **A slice-and-join edit of a long doc can silently drop the rest of it.** `s = s[:start] + new + tail`
  with the wrong `tail` truncated PORTING.md from 4,297 lines to 203 for a day (2026-09-17; `git diff --stat`
  showed only the intended hunk because the drop was one big deletion). After any such edit, `wc -l` before and
  after, and `grep` for a heading you know sits near the end.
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
  built jar for it across master + the five worktrees (`--version X.Y.Z` for a release, `--build` to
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
- **⚠ The 1.20.1 Forge line breaks five rules the NeoForge lines let you assume** (full account in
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
  **Before publishing a jar of a new KIND** (new loader, Java, or channel), read the uploader for
  values it *assumes* rather than derives — and check the workflow log's
  `Minecraft <v> = <id>, <Loader> = <id>` line, because that lookup needs the API token and cannot be
  tested locally.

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
decoration across 13 world styles, on six Minecraft versions across two loaders (1.20.1 on
MinecraftForge; 1.21.1, 1.21.11, 26.1, 26.2, 26.3 on NeoForge). It suppresses *most* vanilla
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
