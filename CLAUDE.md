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
