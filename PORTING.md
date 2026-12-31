# CityWorld — Bukkit → NeoForge port plan

## ▶ 7.0.0 (2026-11-08 evening): cities cut to fit, highways past empty cells — and what highways cost at spawn

The owner's 1.20.1 world (New World (56), seed -5605502670739223417, spacing 1024, districts 6 +/- 2) had almost no
highways. A city of *d* districts across needs a cell of about 179 *d* + 284 blocks (`CitySites.marginFor`), so at 1024
nothing over 4 fits, and the old rule refused every bigger roll: 19 cities in 169 cells (`survey:sites`, cells 6), few
side by side, and a highway only joined next-door cells.
- `CitySites` (7.0 worlds only, `fitToCell` = the generator's `oceansStamped()`): a too-big roll is cut to
  `largestThatFits(spacing)`. Same world: **19 -> 57 cities**, all 4 across.
- `Highways.partner`: the next cell's city as before, else the nearest city up to `highways.reach` (3) cells away whose
  straight line passes no other city; east is dx > |dz|, south dz >= |dx| (every pair is one city's). `exitsAt`
  (`linkedTo`), `linksTouching` and `linksOfCells` follow it.
- Customize: City size reads "(N fit)" in gold when size + variance cannot fit the spacing.
- Self-test `checkCityFitAndReach` (`cities.fit`, `highways.reach`: two islands three cells apart, joined at reach 3,
  not at reach 1).

**What highways cost at spawn, and the fix (2026-11-09 night).** Measured on the 1.20.1 dev server (23x23 spawn
area, the owner's level.dat copied into `run/world` by a probe-script variant; `survey:sites` and `survey:highways`
print `CitySites.costs()`: cells judged, exact columns, ms):

| World (1.20.1 dev server) | highways off | before (7.0 as built, reach 1) | reach 3, first cut | **now** |
|---|---|---|---|---|
| defaults (2048, 3 +/- 1) | **29 s** (4 cells judged) | 94 s | 130 s | **51 s** (298 cells) |
| owner's (1024, 6 +/- 2, cut to fit) | — | 105 s | 180 s | **41 s** |

Two things, found by thread dumps during spawn preparation (`jstack` every 4 s, tallied by innermost CityWorld frame):
1. **The gate read the far city's PLAN** (`streetGate` -> `cityPlanAt` -> `getPlatMap`), and planning a city's rim
   platmaps judges the cells around them. Owner's idea: decide the gate from the sites alone and make the city conform.
   `Highways.gate` is now geometry (the road line nearest the centre-to-centre crossing, within `GATE_REACH`, out to
   the last chunk of city ground); `PlatMap.populateRoads` paves that street from the centre line to the gate
   (`Highways.exitRoadAt`) before the buildings, so a highway always leaves by a street. `CityPlan`/`usePlan`,
   `builtCrossing`, the run lengthening and `around` are gone (the route's `CITY_COST` already keeps it off the
   discs). Survey on the owner's world: 28/28 ends meet a street, 0 built ahead, 0 chunks over built lots.
2. **Judging was serial.** 201 cells (25,055 exact columns at 3.9 ms) judged one after another on the first worker
   that wanted a road — 89 s of a 95 s spawn — while 21 cores idled and every other worker waited on that link. The
   `Planners` pool is 4 wide by design. Now `CitySites.judgeAll` claims each cell once (`pending` futures; a cell
   another thread has is waited for) and judges on `Planners.BURST` (cores - 2, MIN_PRIORITY), and
   `Highways.prejudge` judges the square a chunk's links can come from, then the partner-search cones of the cities
   in it, before any link is claimed. Under contention a column costs 6.5–8.5 ms (noise generation on 20 threads).

What remains is inherent: reach 3 at a 2 km spacing judges a ~14-cell square (28 km) around spawn, ~300 cells, once
per world. `highways.reach` 1 judges 25. The judge itself (3 tries x ~40 exact columns) is untouched: changing it
moves cities in 5.19–6.14 vanilla-land worlds.

## ▶ Resume here — 2026-11-11 (later): car parks off the road, the hotel's fountains, the bank's edge, Randallsentry gone, midwich placed

Four messages after the third look's deploy; on master, picked to the five lines, 1.20.1 deployed. Nothing pushed.

1. **Car parks with no road beside them** (two screenshots, each a surface car park a chunk in from the street,
   savanna and woodland). `UrbanContext.getBuilding` rolled a car park for ANY backfill chunk; the roads are laid
   before the backfill, so the pick now rolls only where `PlatMap.frontsRoad(x, z)` (a road or roundabout on one of
   the four sides, in platmap coordinates — a neighbour platmap's roads need no look, since a road row runs the whole
   platmap and the chunk itself would be road). A flood-filled copy may still sit behind the picked chunk: it joins
   through it (`ParkingLot.belongs`, a multi-storey's joined side), so `MultiStoreyCarParkLot`'s "no road: cut a south
   entrance anyway" fallback now applies only to a chunk joined on no side (never, after the pick rule) — a copy
   behind the road chunk cut an entrance into the verge. Self-test `carpark.offRoad` (every surface patch reaches a
   road through adjacent surface chunks; every multi-storey key has a chunk at a road) fails on any.
2. **The hotel's two lobby fountains flowed when placed.** `Hotel.schematic` (Midrise + Municipal, one file) held
   each as a 3×3 ring of source water sunk in the floor (y0) round a glowstone pedestal, falling water (data 9/8)
   at y1 and a source with level-1 spill at y2: falling water landing on a source spreads sideways, so it ran across
   the lobby. Edited in the schematic bytes (`scripts/schem_patch.py`: patches `Blocks`/`Data` inside the
   raw NBT so everything else is byte-identical; `scripts/schem_read.py` prints a box of id:data): y1/y2 water → air, y1
   centre a quartz pillar (155:2), y2 centre an end rod up (198:1). The y0 ring stays (sources walled by the rim,
   solid below): a still lit pool round a spire.
3. **The bank's car park edge.** `chayats-bank.schematic` (Lowrise + Municipal) had a cyan wool patch (x 27–30,
   z 25–30) at the car park's east edge, a grass verge (x 31, y0) and a row of stone slabs (x 31, y1, z 1–30, double
   slab posts at z 0/16) along the whole east side, with `Driveway: east 1-30` — the slab row made the drive
   "raised" and ramped the kerb along the whole edge. Now: cyan → black wool like the floor, the verge and slabs
   beside it (z 25–30) → floor and air, and `Driveway: east 25-30` — only that opening drops the kerb, flat (no
   block on the street+1 layer), the rest of the edge keeps the sidewalk.
4. **`Randallsentry` removed** (owner: "an old too large house that looks out of place in new cityworld") — files
   and its `index.txt` line; the two stale `IMC_eaglman13_home_entry` index lines from the second look went too
   (the loader skips a listed file it cannot find, silently).

5. **"midwich doesn't seem to spawn naturally — where would it be better?"** It is 64×64, a 4×4, and a platmap's
   road lines at 2 and 7 leave ONE road-free 4×4 site, the centre block 3..6 — which also has to be flat
   (`footprintBuildable`: every chunk buildable at street level). Measured with the new census probe
   (`-Dcityworld.probe=survey:schematics[:platmaps]`, dry plans, by context and clip name, plus `<ctx>.flatCentre`
   = platmaps whose centre block is flat) on the dev seed over 40×40 platmaps: Lowrise 125 platmaps, 27 flat
   centres; Municipal 35/35; Midrise 80/61; Highrise 77/77. Three things then threw the roll away:
   (a) list order — the family list was index order (alphabetical), so five 2×2 builds at 0.2 rolled before
   midwich at 0.02, and one of them on a chunk of the centre block ended it (`DataContext.getSchematics` now
   sorts biggest first, stable); (b) the subway station claimed its chunk BEFORE the schematics
   (`UrbanContext.populateMap`: schematics first now; a one-chunk station can go beside any road);
   (c) **`PlatMap.getOddsGenerator()` is a fresh `Odds` seeded the same every call** — so the first draw of
   `ClipboardList.populate` was the SAME number as the first draw of `MunicipalContext`'s hospital roll and the
   backfill's first lot: the clip at the head of the list came up exactly on the platmaps whose centre the hospital
   had taken (midwich in Municipal: 0 of 35, with 9 water towers → 2 and 9 polar gas → 1 in the same run once the
   sort put them at the head). Clips now roll on `new Odds(getOddsGenerator().getRandomLong() ^ 0xC11B0A7DL)`,
   as `populateRoads` already did. **Any pass that takes `getOddsGenerator()` and rolls shares its first numbers
   with every other such pass — salt a stream, as roads do.** Counts on the same seed (odds 0.06 during the test):
   baseline 3 (Lowrise 3, Municipal 0); sort + station-after 1; salted + a Midrise copy 5 (Lowrise 1, Midrise 4,
   Municipal 0; Condo 6 → 13 too). Shipped at `OddsOfAppearance: 0.1` in Lowrise/Midrise/Municipal, ≈8 per 6.4 km
   square. The owner's fixed `midwitch.schem` (Sponge v2, DataVersion 3465, 64×25×64 — the same 25 layers as the
   old file's y0–24, so `GroundLevelY: 6` holds; the old water column fell from the tower top) replaces the three
   `.schematic` copies as `midwich.schem` (+ `midwich.schem.yml`, index lines). `scripts/schem_sponge.py`
   dumps a Sponge file (size, offset, per-layer blocks, fluids).

6. **"car parks are attached — but attaching to corners for roads is leaving the curve of the corner ... a 1 block
   strip that doesn't reach road because of corner."** `RoadLot.dropKerbs` walked depths 0..3 of the straight
   sidewalk only (`along` 3..12). A BEND's `generateRoundedOut` lays an L of pavement one cell further in (depth 3,
   along 3..6, plus a notch), and the sidewalk's corner squares (along 0..2 / 13..15) are outside the loop — so a
   car park's mouth kept a stepped kerb with a one-block strip of road behind it. Now each open column clears
   while the cell at street+1 is this lot's `pavementSidewalk` (at most four deep; the road cell after it loses
   the kit's lip), and an opening that reaches along 3 / 12 also takes the corner square beside it (those
   columns stop at the square so the sidewalk along the OTHER edge is untouched). Probed on master
   (`find:ParkingLot`, radius 4, `region_slice.py plan 65`): the road north of a surface car park clears its
   whole south sidewalk, corner squares included; one smooth-stone cell left at depth 2 is a lamp post's base.
   The bend case is by construction, not probed (no bend-adjacent car park near the dev spawn). Then two more
   looks the same afternoon: *"pillar gets in way of carpark"* — the multi-storey's stairwell column (east edge,
   z 8) stood in the middle of the east entrance cut (z 7–8): moved to the south strip's end (z 14), clear of the
   ramp, the entrance and the corner pillar (`833e128a`); and *"still some of the curve in the way ... declare the
   block with the pillar to drop its curb"* + *"definitely need lamp posts clearing"* — the per-column walk
   stopped at the first non-pavement cell, so a lamp post's base (corner square, (2,2)) kept everything behind it
   as a stepped remnant. The sidewalk strip in an opening now goes whatever stands on it, cleared to the lamp
   head's height (`street + lightpostHeight + 4`), and only the cell after the strip is tested (a bend's
   rounded corner) (`ed195d5a`, `dcd7db56`). Lamp posts are drawn BEFORE `dropKerbs` in `generateActualBlocks`,
   so the drop sees them.
7. **"trying to find a midwich and can't ... pasted midwich 0x0x0."** On 1.20.1 and 1.21.1 — the lines on the OLD
   NBT API — `SpongeSchematic.read` did `tag.getCompound("Schematic")` for v3's wrapper, and there a missing key
   answers an EMPTY compound, not absent: a v2 file (WorldEdit's default, the owner's `midwitch.schem`) read as
   0×0×0, planned nowhere (a 0-chunk footprint) and pasted nothing. Same for `root.getCompound("Blocks")` (v3 only),
   which made the v2 branch unreachable. Branch-only fixes (`contains(key, TAG_COMPOUND) ? … : …`): mc1.20.1
   `c1a73f57`, mc1.21.1 `2258ef65`. No bundled `.schem` had ever existed, so the path had never run on those lines —
   the silent-fallback class again. Self-test `checkBundledSchematics` (`schematics.loaded`; fails on any clip with
   no size) on every line. Control: 1.20.1 probe `find:schematic:midwich` → "no schematic:midwich planned within 20
   platmaps"; after: 1.21.1 placed it at chunk −47,2 with its blocks. **On 1.20.1/1.21.1, every `getCompound`/
   `getList` of an optional key needs a `contains` first.**

**Released 2026-11-12 as v7.0.0** on all six lines, on the owner's go ("ok good to go - cut a release") after
their look at 1.20.1 and the fleet carrying every line's head: tag `v7.0.0` at the master bump `e552a48e`
(branch bumps mc1.20.1 `4d388bfe`, mc1.21.1 `07a78094`, mc26.1 `550e10c1`, mc26.2 `0e7e495d`, mc26.3
`3d75e448`), docs `cf51cad9` (CHANGELOG dated with the six fixes under Fixed; CURSEFORGE.md 7.0.0 headline with
the owner's "Macaw's Roads and Streets works well with Ultimate Car Mod" line, 6.12.0 folded into Other recent
changes; WEBSITE.md handover). Gates: six self-tests PASS + `--compare` on the pre-bump heads, CI 43228577361
green on the bump heads (six lines + same-seed), scan_jar 0/0/0 on all six after the synthetic positive read 2/2,
1.20.1 SRG 15 on the generator (jar from `build/libs`). GitHub release with the six jars; CurseForge run
43232247155: files 9574494 (1.20.1), 9574495 (1.21.1), 9574496 (1.21.11), 9574497 (26.1.2), 9574498 (26.2),
9574499 (26.3). Fleet `DEPLOYED-v7.0.0` on 11 (ZARP opts out). Wiki pushed (+195 palette lines: the vehicle,
spawn and pole-sign registries; +97 config lines: `cities.oceans`, `cities.highways`, `roads.carParks`,
`roads.vehicles`, `naming.place*`). **The owner pastes `CURSEFORGE.md`** (7.0.0 headline) and moves ZARP to 7.0.0
through the app when they choose.

**After the release (2026-11-12):** 11 screenshots from the owner's 26.3 instance converted to optimised, descriptively
named JPGs (`screengrabs/cityworld-*.jpg`); `CURSEFORGE.md` restructured so everything before 7.0.0 is folded into
the feature sections (one headline, no per-version list) and then given a picture per section by raw GitHub URL;
`README.md` brought to 7.0; the wiki gained **Examples** (`EXAMPLES.md`: thirteen one-thing-each recipes for modders,
each claim checked against the code) and Building-Palettes the one-table reference "Everything a datapack can touch"
(the coverage grep had found pools with no page: `loot/never`, `loot/food`, `decor/grim_*`, `fittings/atm_base`, the
item tags, the orchard and nether-tree feature pools, `carve_cavern`, `structure_fit`). Master `6ceac9e5` `8064cd20`
`bb5061d3`, wiki pushed. Asked and answered: CityWorld never places suspicious sand or gravel; they come only through
vanilla's structures (ocean ruins in 7.0 deep oceans, every set on vanilla land, desert wells by wild decoration —
the well not measured in a probe) — now a paragraph in CURSEFORGE-CONFIGURATION.md's structures section.

8. **The owner's reworked `hotel.schem` and `graveyard.schem`** (evening, 2026-11-11: the hotel's pools and the
   graveyard's water fixed by hand) replace the legacy `Hotel.schematic` (Midrise + Municipal) and
   `graveyard_knife.schematic` (Park + Farm) under the SAME names, sidecars (`GroundLevelY` unchanged: the new
   files' bottom layers match the old ones') and index entries, so nothing else moves. Hotel 32×48×32 → 32×32×32,
   graveyard 32×29×32 → 32×14×32. Master `5c9aa344`, picked (heads mc1.20.1 `f3055347`, mc1.21.1 `f96312a1`, mc26.1
   `6b8f3803`, mc26.2 `a2ab0a8b`, mc26.3 `e95837ae`); six self-tests PASS (59 loaded) + `--compare` agrees; 1.20.1
   deployed `DEPLOYED-f3055347` (the jar carries all four `.schem` copies). Nothing pushed.

Gates for the afternoon's round (kerb mouths, stairwell, lamp posts, Sponge v2): master `709d0423` `833e128a`
`ed195d5a` `dcd7db56`, picked to the five lines (heads mc1.20.1 `2ed94d77`, mc1.21.1 `6c207b24`, mc26.1 `57989b3a`,
mc26.2 `d8a31446`, mc26.3 `4abdc189`; the Sponge fix is branch-only on 1.20.1/1.21.1); six self-tests PASS on
those heads (`schematics.loaded` 59 everywhere, `carpark.offRoad` 0) + `--compare` "All versions agree"; 1.20.1
built reobfuscated (15 SRG names) and deployed `DEPLOYED-2ed94d77`. Owner: Midwich pastes and appears in the wild.
Nothing pushed.

Gates: master `1ad68e18` + `9d88e056` (docs `87230a4c`), picked to the five lines (mc1.20.1 `6be779f6`, mc1.21.1
`2641b0dc`, mc26.1 `f3282213`, mc26.2 `beaf5d46`, mc26.3 `defcf5a8`); six self-tests PASS (`carpark.offRoad` 0 on
each) and `--compare` agrees on the fresh reports; 1.20.1 built from `build/libs` (SRG names in the generator) and
deployed `DEPLOYED-6be779f6`. Nothing pushed.

Not measured in game: the bank's new opening, the hotel pool, the new midwich (the owner's look). Next: the owner's look, then 7.0.0.

## ▶ Resume here — 2026-11-11: the owner's third look — kerbs, ramps, car parks halved again, the diner cropped

Four screenshots and two messages after the second look's deploy; all on master, picked to the five lines, 1.20.1
deployed. Nothing pushed.

1. **The kerb in front of a schematic's drive.** `ClipboardLot.roadOpeningRaised()` always said raised (sidewalk kept
   at its height, surfaced like the road, a slab ramp at the kerb) — right for a forecourt floored on the pavement
   (the condo's car park), a step DOWN for a gas station whose apron was just sunk to the road. Now it reads the
   build's own blocks: raised iff most driveway cells hold a block on the layer that lands at `streetLevel + 1`
   (`Clipboard.isSolid` from a `BitSet` of the template's non-air cells — `Templates.solidCells` reads
   `template.save()`'s palette + blocks, the one form every reader produces; `drivewayOnLayer(layer)`; layer =
   `groundLevelY + (street + 1 - surfaceLevel)`). `PlatLot.roadOpeningRaised` now takes the generator. Probed on
   master (UCM asphalt kit): polar gas (GroundLevelY 1, apron at the road) → the sidewalk cut to the road surface, no
   slab; the bank (now GroundLevelY 1; its forecourt floor is its layer 1, at pavement height) and the condo
   (GroundLevelY 2) → surfaced sidewalk + slab ramp. `gas_stop`/`G45station` stay at GroundLevelY 1; `polar_gas`
   back to 1 (the owner: it was right); `chayats-bank` 0 → 1.
2. **"Does the height of a schematic change by lot?"** No — by FAMILY. `ClipboardLot.surfaceLevel` is
   `streetLevel + 1` for a city family (its ground layer stands on the pavement block, a block above the road and
   half a block above the sidewalk slab) and `streetLevel` for Farm/Nature/Outland/Astral (the natural surface).
   The same file in a city folder and a wild folder sits a block apart, and a city build at `GroundLevelY: 0` reads
   a block proud of the road: the "often 1 off" the owner saw. SCHEMATICS.md's `GroundLevelY` row now says so.
3. **Multi-storey ramps two cells further from the wall.** `rampX`: north `4 + i` (was `2 + i`), south `11 - i` (was
   `13 - i`), so the foot has three free cells to turn a car onto it; the north entrance moves to parapet cells 1–3
   (was 12–14, which the shifted ramp's top now fills) — `roadOpening` and the k == 0 cut agree. Sliced on master at
   chunk −19,−20: slab at x4 on the deck, full blocks x5.., the north parapet uncut where no road is north, the
   south entrance at x 6–9.
4. **Car parks halved again — and why the first cut never showed.** 1/34 → 1/68 (`oddsExtremelyUnlikely / 2`).
   The self-test count did not move at 1/34 because a preset that names no `carParks` group (every shipped one)
   takes `CarParks.DEFAULT`, a separate record that still said 1/13; the fields' codec defaults apply only to a
   group that is present but sparse. (The 530 → 421 chunk change at the second look was the eagleman removal
   shifting the schematic picks.) Fixed both; new self-test `checkSettingsDefaults` decodes `{}` and compares it
   with `DEFAULT`, reporting the differing paths (`settings.defaultsAgree`). Measured in the dev seed's 301×301
   plan: 202 car parks / 456 surface chunks (really 1/13) → 34 car parks / 149 surface chunks.
5. **The diner cropped to 16×16** (`dinner.schematic`, 17×14×17: its outermost ring was 33 grass blocks, the rest
   air; dropped the east column and south row, every kept cell and its six block entities byte-identical —
   scratchpad `tools/schem_crop.py inspect|crop`, a dependency-free legacy-NBT reader/writer). It claims one chunk,
   not four. `tools/schem_footprints.py` lists every bundled schematic's size, chunk claim, fill and croppable
   border: the diner was the only one a trim brings down a chunk (Randallsentry 27×22 in 2×2 at 58% and the
   condo 39×64 in 3×4 are building, not border).

Gates: master self-test PASS (count + defaults check), 1.20.1 and 1.21.1 self-tests PASS on the picked heads
(`Templates.solidCells` is per-line NBT: `getList(name, type)`/`getCompound`/`getInt` on 1.20.1 and 1.21.1, folded
into their pick commits `5e0f1407`/`04661f6c`; 26.x take master's), five lines compile, 1.20.1 built and deployed
`DEPLOYED-5e0f1407` (its plan: 38 car parks / 184 surface chunks). Next: the owner's look, then 7.0.0.

## ▶ Resume here — 2026-11-10 late: the owner's second look — rarer car parks, fuel, UCM roads with Macaw's signs

The owner's second 1.20.1 look (after the ramp-hole fix `60abd4e2`) asked for six things; all on master `bbfcf8f4` +
`e8177b28` (self-test count), picked to the five lines, 1.20.1 deployed.

1. **Both car park kinds rarer** — *"they both seem quite common"*. `roads.carParks.oddsOfSurface` and
   `oddsOfMultiStorey` default `oddsExtremelyUnlikely` (1/34, was 1/13). ⚠ A multi-storey car park is a
   `ConnectedLot` with `newLike`, so `UrbanContext.fillOutBuilding` floods it over neighbouring chunks like any
   building: the self-test's `carpark.multistorey` histogram counts CHUNKS by deck count, and fell only 530 → 421 in
   the 301×301 plan sweep. `carpark.multistorey.count` (new) counts car parks by connected key — the number the odds
   actually govern: 202 car parks over those 421 chunks (about two chunks each), 456 surface car park chunks, in the
   dev seed's 301×301 plan. Customize has only the on/off toggles, and no shipped preset pins either group.
2. **Parked vehicles with a random tank** — *"can the UCM cars spawn with a random amount of fuel?"*.
   `roads.vehicles.fuel` is now the MOST a tank holds (default 1000 mB, was 0 = dry) and `fuelMin` the least (0);
   `CityWorldSettings.vehicleFuelFor(odds)` rolls per vehicle on the lot's dice, at the four `Vehicles.park`
   callers (RoadLot kerbs, ParkingLot, MultiStoreyCarParkLot, Spawns). IV gets lava, UCM bio diesel; `fuel: 0`
   parks them all dry as before. Vehicles is 7 codec fields.
3. **UCM's road wins the pick, Macaw's signs where it has one** — *"ucms signs are good only for the leaving XXX
   kind of signs - not the 30/50/70"*. `RoadKit.pick` takes `car:asphalt` whenever it is in
   `#cityworld:fittings/road` (a pack that wants Macaw's removes it from the tag), else the seeded pool pick as
   before. Beside Macaw's Roads, the kit's `signNamespace` is `mcwroads` (probed by its `roadsign_rod`), so
   `sign(name)` finds Macaw's picture signs and `pictureRod` its rod; `owns()` answers for both namespaces (the
   road sweep leaves both standing). `RoadLot.placeRoadSign`: IV pole signs first (unchanged), then a text sign
   only for the town board or when there is no picture sign, else the picture sign on the picture rod.
4. **Gas stations a block lower** — `gas_stop` and `G45station` sidecars `GroundLevelY: 0 → 1`, `polar_gas`
   `1 → 2` (its bottom layer was already one under), in every family folder. Probed on master
   (`find:schematic:gas_stop`, chunk 3,6 of the dev seed): the apron layer now sits at y 64 with the street, the
   pumps at 65 — before, the apron stood on the pavement at 65.
5. **Canola and UCM's fluids** — `car:canola` in `#cityworld:farm/crops`; `car:bio_diesel`, `canola_oil`,
   `methanol`, `glycerin`, `canola_methanol_mix` in `#cityworld:build/chemicals` (what the industrial tanks and
   silos hold). Optional entries; 1.20.1 keeps them under `tags/blocks/` (checked after the pick).
6. **`IMC_eaglman13_home_entry` removed** from every family folder (*"wrong size - and doesnt fit the style"*).

Gates: master self-test PASS on `bbfcf8f4` (and again with the count), 1.20.1 self-test PASS on the picked head,
1.20.1 rebuilt and deployed. Not measured: Macaw's + UCM together in a world (the dev beds have UCM alone; the
owner's 1.20.1 instance has both — their look). Nothing pushed. Next: the owner's look, then 7.0.0.

## ▶ Resume here — 2026-11-10 evening: car parks, Ultimate Car Mod, schematic driveways — and issue #4 found

The owner's three asks before 7.0.0: **car parks incl. multi-storey**, **Ultimate Car Mod** (UCM — "simpler cars,
road surfaces, paint markings and signs in one popular mod"), and **GitHub issue #4** (WWOO towers). Mid-way: *"some
of the schematics have a drive way or a side to connect to the road … we need a way to specify which side and where
connect to road — so we can remove the sidewalk"*, and *"test out the datapack entity system, see if we can add a
car to both carparks"*. All built on master and picked to the five lines (code commits `65ddb5f4` car parks,
`fb6448b3` UCM, `65acae2a` driveways; docs `71ede4a2` stays on master — the pick is empty on a branch, abort it).

**Car parks** (`roads.carParks`: enabled, oddsOfSurface, oddsOfMultiStorey, minLevels, maxLevels; Roads is at 15 of
its 16 codec fields). `Plats/Urban/MultiStoreyCarParkLot`: decks `PITCH` apart with painted bays, a ramp strip
alternating north/south per deck, pillars, a one-block parapet with the entrance cut through at street level on the
sides that front a road (N cells 1–3 since the third look — was 12–14 — S 6–9, E/W 7–8), a ladder stairwell on the east wall, lamp posts on the roof;
real vehicles in some bays, block wrecks in a ruin; self-test records `carpark.multistorey` (levels histogram).
**The kerb drop:** `PlatLot.roadOpening(generator, toward)` answers which cells of the edge facing a road are a way
in (`toward` is the NEIGHBOUR's side that faces us: a road north of a lot asks it with SOUTH) and
`roadOpeningRaised()` whether the lot stands at street+1; `RoadLot.dropKerbs` (after the sidewalks, before nothing
else) turns those sidewalk cells (along 3..12 only) into the road's own surface — the road kit's surface when a kit
is in play, else the pavement — with a `SMOOTH_STONE_SLAB` ramp at the kerb and the road cell's lip cleared.
Probed: the multi-storey's south entrance at cells 6..9 reads as a 4-wide gap in the sidewalk row, slab at the kerb.

**Ultimate Car Mod** (All Rights Reserved; read for interop only, nothing copied): `car:asphalt` joins
`#cityworld:fittings/road`; `RoadKit` gains a *paint mode* — UCM's markings (`car:line_middle`, `car:arrow_zebras`)
are blocks laid ON the road at street+1, not road variants — and `textSign` (`car:sign` on `car:sign_post` ×2 on a
smooth stone base). `Vehicles.ultimateCar` writes a `car:car` entity by NBT (battery 1000, licence plate, a paint
from the vehicle file's `subs`); **its position is the spot itself** — an IV vehicle's origin sits `centre` behind
the wheelbase middle, a UCM car's origin is its own middle. Four `cityworld:vehicle/ucm_*.json`, three
`schematic_fitout/ucm_*.json` (16 pumps per gas stop), all inert without the mod. `car-neoforge-1.21.11-1.0.51.jar`
sits in master's `run/mods` (gitignored) so the self-test exercises the path. Highway gantries have no UCM text
equivalent (IV pole signs only) — open.

**Driveways.** A sidecar's `Driveway: <side> [from-to]` lines (unrotated schematic, counted from the west end of a
N/S edge or the north end of an E/W edge, from 0; a side alone = the whole edge; commas or several lines).
`Clipboard.drivewayCells(rotation, mirror)`; `ClipboardLot.roadOpening` only for the edge that lies in THIS chunk of
a multi-chunk build; `paveDriveways` paves from the build's edge to the chunk edge toward a RoadLot. **Siting:**
`PlatMap.placeClipByDriveway` tries every rotation × mirror at every buildable site and keeps the fits where a
driveway cell's edge faces an existing road (roads are planned before schematics: `populateRoads → validateRoads →
context`), one picked by the odds; no fit → the old random siting, with no extra draws. Condo, bank, G45station,
gas_stop, polar_gas carry theirs. Probed at the gas stop: east driveways facing road chunk −8,20/21, asphalt + slab
ramp in the sidewalk, lip cleared. **Spawn datapack proved:** a `cwtest` `cityworld:spawn` file put two `car:car`
into the multi-storey car park (`scripts/region_entities.py <entities dir> car: --pos`).

**Traps paid for today:** (1) `gradlew runServer` COMPILES the checkout first, so an edit made while a probe starts
moves the thing you are watching (`-Dcityworld.watch` logged nothing because the gas stop had moved); (2) copy
`run/world/region` in the SAME command as the probe — a parallel call's `rm -rf run/world` raced it and every slice
read `?`; (3) a random rotation put the driveways on the roadless sides (hence the siting); (4) the kerb's surface
must be the KIT's (`pavementMat` gave a cyan terracotta ramp on a UCM road); (5) a cherry-pick of a docs-only
commit onto a branch that lacks the file (`SCHEMATICS.md`) cannot take `--ours` — abort it, docs live on master.

**Issue #4 — found, not a CityWorld bug (reply draft in the scratchpad `issue4/reply.md`, the owner posts).** The
towers are WWOO's **Towering Tepuis** (`wythers:terrain/feature/tepui*`: deepslate disks re-placed at
`WORLD_SURFACE` ×128, tuff/basalt bands, caverns, amethyst crystals, flat top at y 234), which WWOO grows wherever
the ground is ALREADY y 135–230 in a biome whose feature list carries them — only `minecraft:jungle`, through the
Towering Tepuis add-on. Vanilla jungle hardly reaches 135; CityWorld's hot mountains are jungle at 150–203, so each
became one. Reproduced on the dev seed in the exp-1.21.1 bed with WWOO **2.3.4** (June 2024, the only other
NeoForge 1.21.1 build on Modrinth; 3 classes, data in `data/`, ungated) + the add-on, the mountain's biomes given
the add-on's jungle list: top 203 → 239, 323k deepslate / 154k tuff / 66k basalt / 275k cave_air above y 150
(`scripts/region_render.py` pictures in `issue4/`). **WWOO 2.6.4+ (May 2026) gates every tepui feature on 1.21 behind
a never-true `block_predicate_filter`** (moss_block at minY+1 AND sculk at minY+2 at the chunk origin), so with
2.6.7 + Cliffs + Tepuis on 1.21.1 nothing grew in ~4,000 chunks (origin 25×25, the jungle city, the mountain) against
a no-WWOO control. **Cliffs and Coves** is ONE placed feature (`wythers:terrain/carver/ocean`: air disks where the
surface is 67–70), byte-identical across 1.2.2/1.3.0/1.3.1 and an embedded config-flag pack in the 2.6.x mod: it
cannot raise anything. City chunks never run biome features (`applyBiomeDecoration` only on wild NATURE lots), so
skyscraper roofs at 220 grew nothing even ungated. Catalogue, archives and tools: scratchpad `wwoo/CATALOGUE.md`,
`wwoo_terrain_scan.py <region> <y>` (terrain top per chunk by block, tally above y, marker count — a WORLD_SURFACE
"raise" is buildings and trees, so compare TERRAIN blocks against a same-seed control), `biome_tally.py`,
`probe_dp_exp*.sh` (a probe with a world datapack staged). Possible CityWorld-side mitigation if the owner wants
one: a data-driven deny list of placed features on CityWorld land — not built.

**The owner's 1.20.1 look (22:01–22:10) and what it changed:** *"steps up in the multi story still have the roof"* /
*"the gap IS there but wrong place"* — the hole in deck k was cut on `!rampNorth(k-1)`, the strip OPPOSITE the ramp
below it, so every ramp ran into the deck and the gap opened over bare floor; now `rampNorth(k-1)` (`60abd4e2`;
probed: the k=0 ramp's hole on the north strip at y 69 over its cells 3..10, the k=1 ramp's on the south strip at
y 74). *"how common are the car parks"* — each building pick in an urban district rolls multi-storey at 1/13 then
surface at 1/13 (`roads.carParks.oddsOfMultiStorey`/`oddsOfSurface` 0.077), about one plot in seven; the self-test's
150-chunk plan radius holds 446 multi-storey. *"can we park a car outside the condo via datapack"* — spawn files
gained `schematics` (names, matches ClipboardLot by `clip.name`; the Spawn codec is now at the 16-field cap) and
`at: driveway` (`ClipboardLot.drivewayStands`: the build's edge row at each driveway plus the paving out to the
chunk edge, each with the yaw that faces the road; a vehicle's heading is the mirror of Minecraft's yaw,
`(360 - yaw) % 360`). Probed with `{ "vehicle": "car", "schematics": ["Condo"], "at": "driveway" }`: one `car:car`
on the condo's north driveway row, yaw −179.5 (the nudge), nose to the road.

**Gates:** six self-tests PASS on the picked heads (master `71ede4a2`, branches 836e9976 / d0071e87 / f7397c37 / 6901ce04 / 5e3989f2; `carpark.multistorey {2=140, 3=127, 4=179}` within the 150-chunk plan radius, `vehicle.files` 16) and `--compare` agrees on the fresh reports (MODERN, APOCALYPSE, CLASSIC identical); 1.20.1 built from `build/libs` with SRG names present (15 in the generator and client classes) and deployed to the `1.20.1  Forge` instance as `DEPLOYED-836e9976`. Not pushed, not released. Not yet seen on a client: a UCM car driven, the kerb ramp walked, the multi-storey's ladder and ramps. The owner's look is next, then 7.0.0.

## ▶ Resume here — 2026-11-10: "driving a car away locked up Minecraft" — IV's yaw-180 division by zero

The owner's two lock-ups (one killed; the second left open for diagnosis, PID 41696, 7 GB javaw on Mojang's
java-runtime-gamma 17.0.8): a parked CityWorld car, the game froze the moment it moved; after the first, reloading
put them "inside a building in a wrecked car at the end of the street". Logs clean, no crash report.

**What the dumps said.** jstack ×8: the Render thread RUNNABLE in `Frustum.offsetToFullyIncludeCameraCube`
(`m_194441_`, Frustum.java:41) every time, CPU climbing; the Server thread alive and ticking (`waitUntilNextTick`
/ `ChunkMap`), the car's saved position moving between two autosaves — so the server kept driving the car with
the frozen client's last throttle, which is the wreck in the building. Zero `daddychurchill` frames. That vanilla
loop runs `while (intersectAab(...) != INSIDE) cam -= viewVector*4`, and JOML's int `intersectAab` returns a plane
index (never INSIDE) for a NaN input (bytecode: `fcmpl; iflt → return plane`): any NaN in the camera ends the
client. jhsdb (the serviceability agent, Temurin 17.0.8+7 downloaded to `tools/jdk17win-dl/`) failed with
"bad SID 0"; what worked was `jcmd.exe <pid> GC.heap_dump` (the hung JVM writes 4.4 GB in 13 s) and a 100-line
hprof reader, now `scripts/hprof_fields.py` (statics + instances by class name, SRG field names mapped through
`intermediateToNamed.srg`, value classes followed two levels; instance fields are laid out most-derived class
FIRST — the first version had it backwards and printed garbage for anything with a superclass). It read:
`Frustum.viewVector = (NaN, NaN, NaN, -0.1)`, `Camera.xRot/yRot = NaN` with a finite quaternion (Forge's
`setAnglesInternal` stores the `ComputeCameraAngles` event's angles without rebuilding it, then the projection
is built from them), `Camera.position` finite, the player's rotation finite, and IV's static
`InterfaceEventsEntityRendering.cameraAdjustedOrientation` all NaN with `adjustedCamera = true` — IV's camera
handler fed NaN yaw/pitch/roll into the event. The player's `PartSeat` (and its vehicle): `prevOrientation` =
yaw **180.0 exactly**, `orientation` = yaw −179.9925 (the first frame it turned).

**The bug (IV's, read from its source for interop only).** `RotationMatrix.interploate` in the shipped 24.0.0
jar (bytecode checked against the pre-fix source at the base of upstream PR #2232) converts each matrix to a
quaternion as `w = sqrt(1 + trace)/2`, then `i,j,k = (m21−m12 …)/(4w)`, guarded only when BOTH w < 1e-6. A yaw
of exactly 180 is trace −1, w = 0; the moment the car turns, the current matrix has w ≈ 6.5e-5 (≥ 1e-6), the
guard fails and the previous quaternion is 0/0 = NaN. A Python replay of the shipped algorithm on the dump's
own seat and car matrices gives `start quat = (0, NaN, Inf, −Inf)`; the new upstream algorithm (merged
2026-10-27, "Fixed RotationMatrix operations", after 24.0.0) gives finite values for the same inputs. Crafted
cars take the player's yaw and almost never hit 180.0 exactly; CityWorld parks at 0/90/180/270 (car-park rows
and kerbs, `Spawns` by a coin), so a quarter of its cars were landmines — standing still both w are 0 and the
guard holds, the first turn kills the client. (A parked car bumped by another would do it too: the renderer
interpolates every vehicle on screen.)

**The fix (ours, `Vehicles.safeHeading`, `HEADING_NUDGE` 0.5°):** a parked heading within half a degree of 180
(mod 360) becomes 179.5 — w = 0.0044, a five-block car's tail moves 0.04 blocks. Self-test `checkVehicles`
proves 180 and −180 move within a degree and 90 stays (proved failing with the helper sabotaged). Existing
worlds keep their 180° cars: the owner's world has them; updating IV past 24.0.0 (when a build ships) is the
real cure there. Nothing else in CityWorld writes a vehicle orientation; pumps and poles are block entities
(no interpolation).

**Recovery of the open game:** nothing to save — the server autosaves while the client spins; kill the javaw
(`taskkill.exe /PID 41696 /F`). The 4.4 GB `tools/jdk17win-dl/hang.hprof` and the Temurin zip were deleted
after the read; the extracted field reports live in the session scratchpad only.

**Gates:** six self-tests PASS on the picked heads (master `e47da5a9`, 1.20.1 `01bed8c5`, 1.21.1 `24be56ed`, 26.1
`26bbe7ed`, 26.2 `27a3566e`, 26.3 `3a9100a9`), `--compare` agrees on the fresh reports; the 1.20.1 jar deployed to
the owner's instance (`DEPLOYED-01bed8c5`). Nothing pushed.

**Same day, the WoodDye noise (`596e835f`).** The owner's log carried "WoodDye: converted N legacy fireproof blocks in
chunk" for new chunks. WoodDye 3.0.2 (the owner's mod, `../WoodDye`) marks fireproofing on a position (`SavedData`)
and keeps its 2.0 `wooddye:fireproof_*` blocks registered only so old worlds convert on load — but its
`data/minecraft/tags/block/{planks,wooden_doors,wooden_trapdoors,logs,…}.json` still list them, so every pool
built on `#minecraft:planks` / `#minecraft:wooden_doors` / `#minecraft:wooden_trapdoors` rolled them and WoodDye
converted each new chunk. CityWorld's five such pools (`build/planks`, `fittings/door`, `interior_door`,
`store_door`, `trapdoor`) now carry a `remove` list of the nine legacy blocks each could draw (optional entries;
Forge 1.20.1 treats every removal as optional anyway, `TagLoader.java:78`). Marked (fireproof) wood cannot be
placed at generation: the mark lives in WoodDye's saved data, not the block. The root fix is WoodDye's: drop the
legacy blocks from its ten vanilla tag files and every mod stops drawing them (told the owner; the WoodDye session
owns that repo). Measured on the Forge 1.20.1 bed with WoodDye 3.0.2 in `mods` (`scratchpad/wdtest.sh`, the probe
area at chunk −45,49 radius 7 regenerated per jar): the control jar had WoodDye convert **724 legacy fireproof
blocks in 24 chunks**; the fixed jar, **no conversion at all** (WoodDye logs only its start-up lines). The saved
region holds no `wooddye:` block either way, because WoodDye converts them before the chunk is saved — count the
conversion line, not the blocks. Gates: six self-tests on the picked heads (master `596e835f`, 1.20.1 `820b7bcc`,
1.21.1 `203fa62d`, 26.1 `87e7d279`, 26.2 `b1d2ad3f`, 26.3 `bb2be68c`) all PASS, `--compare` agrees on the fresh
reports, the 1.20.1 jar deployed to the owner's instance (`DEPLOYED-820b7bcc`). Nothing pushed.

## ▶ Resume here — 2026-11-09 evening: the owner's 1.20.1 look at Immersive Vehicles

Four fixes from the owner's screenshots and words, on master and the five branches (nothing pushed), the 1.20.1
jar deployed to the `1.20.1  Forge` instance (stamp `091d08d5`):

- **Floating pole signs / "gas_stop has no pumps" — found and fixed (`5d0e651a`).** Every IV pole on a BoP verge
  had lost its two lowest segments. `PlatLot.clearVegetation` (used by `applyBiomeGround`, the MODERN pass that
  gives exposed natural ground its biome's signature block, and by NatureLot) cleared *anything non-air that does not
  block motion* at top+1 and top+2 before laying the ground — and IV's blocks block no motion. So wherever the
  biome has a signature ground (BoP's old growth woodland → coarse dirt through `#cityworld:ground/coarse_dirt`)
  the pass took the pole's bottom two segments and any pump standing on grass. Now `PlatLot.isVegetation`: a
  replaceable block, FLOWERS/SAPLINGS/CROPS, or a `VegetationBlock` (`BushBlock` on 1.20.1/1.21.1; 26.2 has no
  SAPLINGS tag; 26.3 reads `isSolid()` for `blocksMotion()`), never a block entity. **Rule: "does not block
  motion" is not "empty-ish" — vehicle and decor mods' blocks have no collision.**
  How it was found, because three cheaper theories were wrong: a Forge 1.20.1 dedicated server in the scratchpad
  (`forge120/`, installer 47.4.10, the owner's `level.dat`, his mods copied in, commands on stdin: `forceload add`
  to make chunks tick, or `-Dcityworld.probe=<x>,<z>` + `probe.radius` to generate without ticking). CityWorld
  alone: intact. + Macaw's: intact. The owner's full mod set: broken. BoP + IV alone: broken. BoP with the biome's
  vegetal features emptied by a world datapack: STILL broken (so not a feature spilling from the neighbour chunk).
  Then a scratch jar with a per-pipeline-stage logger at one cell: the segments were gone right after the lot's own
  `generateBlocks`. Measured: 18 of 29 pole columns short → 0 of 25 (all complete) with the fix; the nearest gas stop
  (chunk 50,78, a vanilla biome, pumps on the forecourt's wool) keeps its 16 `builder_fluidtank` pumps with either
  jar — the pass only sweeps where the biome HAS a signature ground, so the pumps the owner lost stood in a BoP
  biome; not A/B'd at such a one. ⚠ `-Dcityworld.watch` compares the LOT frame: on
  vanilla land subtract the city's shift from the world y, or it logs nothing (it cost one run here).
  Not reproduced: the owner's `/cityschem gas_stop` pumps "vanishing a couple of seconds later" — a runtime paste
  (`Clipboard.paste` → `placeInWorld`, flag 2) runs no CityWorld pass afterwards, IV's own removal path logs
  "Failed to load tile entity" and his log has none; the one "Failed to load entity" line is his `/summon`. If it
  recurs after this jar, a relog tells client (reappears) from server (does not).
- **Parked vehicles are few (`88767f5b`)**: settings group `roads.vehicles` (nested record; roads has 14 fields):
  `carParkVehicles` 1 per car-park chunk at `oddsOfParkedVehicle` 1/2, `streetVehicles` 1 per district at a kerb of
  a straight street (`RoadLot.parkStreetVehicle`, picked by platmap seed), `fuel` 0. The owner's mall of parked cars
  ran at 1 fps. Not built: a stand-alone car park lot / multi-storey car park (his "maybe").
- **Road signs stand on a smooth stone base (`74e53ce5`)** like the lamp posts (they were sunk into the pavement).
- **Vanilla land loot (`ccc2a7bd`)**: the end-of-lot container pass asked the lifted cell; 23 → 148 tabled of 190.
- **JourneyMap (`a4fa485e`)**: the plan overlay skips a platmap with no plan (vanilla land outside a city threw an
  NPE per sweep, ~1000 lines in his log).
Gates: six self-tests PASS on the fixed heads (1.21.11 `5d0e651a`, 1.20.1 `091d08d5`, 1.21.1 `d874153f`, 26.1 `8c8dc738`,
26.2 `6ea68cf1`, 26.3 `49c2e76b`) and `--compare` agrees on the fresh reports. Not pushed. Then the 7.0.0 release
recipe on the owner's go.

## ▶ Resume here — 7.0.0 overnight (2026-11-07/08): Immersive Vehicles, pole signs, spawns, place names

The owner's overnight ask (2026-11-07 bedtime): "work on immersive and the roads/signs and so on, and then a system to
let modders (or us) add compatibility for entity spawning in certain lots etc. And then plan ideas for how to do a
building datapack ... fire stations, police stations - and very rare airports/runways outside of cities. use Fable -
to check everything over for cars and to plan the datapacks so we have an extra test/walkthrough of them to polish."
All on master and the five branches, nothing pushed:

- `6a7ba4ed` **Immersive Vehicles**: `cityworld:vehicle` (12 files by `scripts/gen_iv_vehicles.py`, OCP + OAmP road
  vehicles; `--kind/--out/--list` for a third-party pack), parked in mall car parks (`ParkingLot`, settings
  settings group `roads.vehicles`, a nested record, so **roads has 14 fields**; 2026-11-09: thinned to ~1 a car-park chunk + 1 a district at a kerb after the owner's 1-fps mall), written as IV's own entity
  NBT (`mts:builder_existing` + flat IV keys) into the generating ProtoChunk. Fuel pumps (`mts:fuelpump` + tank NBT)
  on gas_stop, G45station, polar_gas via fit-outs (`iv_core_*` IV's own pump, `iv_*` OCP's over it); fit-out lines
  now carry block-entity data and a `heading` that turns/mirrors (`SchematicFitOuts.placed`). Fable reviewed it
  against IV's source (`scratchpad/fable-iv-review.md`): all fixed except **server load (M3): measure TPS with a mall
  of parked IV cars on the 1.21.1 bed** (IV vehicles tick physics every tick; 0.5 x 8 bays per car-park chunk).
  Measured on 1.21.1 (IV 24.0.0, OCP V29, OAmP V3): 7/7 cars in ticking chunks built as `EntityVehicleF_Physics`,
  16/16 gas_stop pumps built with full tanks.
- `121fb2e7` **Pole signs** (`worldgen/PoleSigns`, registry `cityworld:pole_signs`, osip priority 20 + OCP 10 ship):
  CityWorld's sign names -> a pack's pole components + text fields; `RoadLot` signs through a `RoadSign` record (IV
  first, Macaw's fallback; Macaw's draws as before — its board look is still the same draw), town boards with the
  town's name, `motorway_end` for traffic coming into a city, an overhead **gantry** 24 samples out naming the city
  ahead (`highwayGantry`: posts on both kerbs, a bar of `mts:pole` at deck + 6). **Spawns** (`worldgen/Spawns`,
  registry `cityworld:spawn`, ships empty): entity SNBT / vehicle kind / block + data by lot, district family, style,
  place, environment, land; outdoors/indoors/anywhere; odds + count; hooked in `PlatMap.generateBlocks` after the lot.
  **Place names** (`Support/PlaceNames`, `naming.placeNames/placeStarts/placeEnds/placeFormat/districtSize`,
  `CityWorldAPI.placeName` for Diorama, F3 line). Probe (1.21.1, seed 8675309, chunks 70,80 x24, osip+OCP+IV):
  19 pole signs (stop 5, speed limit 9 with "30"/"50", limit end 1, dead end 2, town entrance/exit "Parkside"), 42
  test allays (a world datapack `spawn/allay.json`, roads, outdoors, odds 0.5) all persistent. **Not confirmed: that
  IV builds the pole objects from the data** — the probe read the block entities before IV's first tick (the pumps
  read unbuilt in the same run, built in the run before). Needs a client look; gantries were not in the probe area
  (vanilla land only, where highways are).
- `BUILDING-DATAPACKS-PLAN.md` — Fable's plan for building kinds as data (`cityworld:building`: tower/campus/kit/
  schematic; fire station phase 0, police campus phase 1, outland airport kit phase 2-3, style ids as data phase 4;
  vanilla jigsaw NOT reused for v1). For the owner to read and pick from; nothing built.
- Fable's pack-author walkthrough of spawns/pole signs (`scratchpad/fable-spawns-signs-review.md`, checked against
  IV's source: our pole keys are exactly what `TileEntityPole` reads, no UUID needed, SOUTH faces south) found the
  **highway kerb sweep would have deleted IV highway signs and gantry posts** on vanilla land — fixed `b983591f`
  (`PoleSigns.owns`), plus diagonal gantry bars (IV joins poles only side-to-side: corner cells), cached spots,
  entity ids checked at bind (`848dd911`: by registry key name; `EntityType.byString` is gone on 26.x), doc gaps.
  Left as is: spots depend on neighbour-timing content to within a cell (the 6.9.0 class, on the file's own
  stream); `pack` must be a mod id (IV loads non-mod packs from `mods/` that CityWorld cannot see); OCP-only gives
  mixed IV/Macaw's signs; with IV only, `townBoard`'s draw shifts later draws versus the same seed without IV (no
  change without IV). **Naming is now at the 16-field cap too.**
- **Vanilla-land probe after the fix** (1.21.1, seed 1688298913692546204, world datapack setting
  `cities.vanillaTerrain`, chunks -166,68 x18): motorway at (-2512,73,1213) facing west (the Macaw's spot),
  motorway end at (-2512,73,1203) facing east, a gantry at x -2481 naming "Thornfield": posts on both kerbs (z 1202,
  1212), the bar continuous at y 78 (deck 72 + 6) with its corner cell at z 1208.
- **Server load of parked cars (Fable's M3), measured:** seed 8675309, chunks 77,84 x12 around a mall, 30 s settle
  then 3 x 100-tick samples: 66 IV vehicles (15 built in ticking chunks) mean 2.4-2.8 ms/tick (max 8.1) against
  1.1-1.2 ms (max 2.9) with `roads.vehicles` off. About +1.3 ms for a mall's worth: default kept at 0.5.
- Probe recipe (this session's scratchpad, gone after it): `scratchpad/wl-iv.sh <checkout> <jdk> <x,z,size>` = `scripts/wideload.sh` + a test spawn datapack in
  the fresh world; needs `scratchpad/WideLoad-mts.java`-derived debug class in `src/.../debug/` (DELETE after).

## ▶ Resume here — 7.0.0: deep oceans and highways (built 2026-11-06, unreleased)

The owner's "world-changing drop": two things that change new worlds, released together as **7.0.0**.

**The stamp.** Every world_preset overworld generator and Customize write `"made_with": 7`
(`CityWorldChunkGenerator.MADE_WITH`); level.dat keeps the generator block whole, so a world made before 7.0 has
none, and `madeWith()` (following a twin's source) gates both features off there. Preset worlds re-read
`cityworld:modern` etc. from the jar every load, so a settings default alone would have leaked into old worlds:
that is why the gate is a generator field. A world without the stamp logs once why it has neither.

**Deep oceans** (`cities.oceans {enabled, size 6000, rarity 0.5, depth 30, shelf 0.1}`; Customize Oceans + Ocean
share 62/56/50/44/38 = ~2/4/6/9/13% measured over 80 km on three seeds): `ShapeProvider_Normal.oceanAt` lowers
`naturalY` behind a smoothstep shelf (Modern, Apocalypse, Classic, Sparse only; seas on, decayed nature off);
`classify`'s deep row becomes vanilla's deep oceans by temperature; `OCEAN_STRUCTURE_SETS` join the allowed sets
only where oceans are effective (a deny still wins). The Nether twin gets a lava sea for free. Self-test
`checkOceans`; plan sweeps pinned to oceans OFF (`planGenerator`) so `--compare` still agrees with 6.14. Trap: the
ocean sets (buried treasure is a candidate in 1% of chunks) used up checkForecast's candidate budget (`oceanSet()`
skip). Mod sea structures: Cataclysm Sunken City (deep oceans only), Acropolis (warm ocean), Battle Towers ocean
tower; Alex's Caves' abyssal chasm is NOT in the cave pool (offered, not done).

**Highways** (vanilla land only; GitHub issue #3 asked for Highways & Byways, which is ARR, 1.21.1-only and joins
vanilla structures, so CityWorld builds its own): `worldgen/Highways` plans a link from each CitySites cell to its
east and south neighbour — gates on a city road line (chunk index 2/7) at the city's level, a 40-block run-out,
then a Viterbi search over sideways offsets (13 × 48 blocks, waypoints every 192, turn cost, water cost) on a 64-block
grid of vanilla's cheap surface estimate (bias calibrated per world as the median gap to 16 exact heights),
Catmull-Rom, resampled every 2 blocks, ground read exactly every 4 samples **through `CitySites.groundAt`** (raw
heights made a "tunnel" at a gate under a hill the city had levelled), river biome per sample, deck smoothed then
held to the grade by Lipschitz passes and pinned to both cities' levels. Kinds GROUND / BRIDGE (water, or deeper
than `fillMax`) / TUNNEL (ground more than `tunnel` above the deck; < 16 blocks becomes a cut). `drawHighways` in
`fillFromNoise` (non-city chunks): deck + kerb, half slabs from the exact deck height (whole rounded steps where the
surface has no slab), the city's street surface (pack palette → RoadKit/Macaw's → style), bridges with railings and
piers every 16, tunnels with walls and a lit roof only where the real hill covers the roof, 1:1 cut and bank slopes
(added to `cutColumns`), a 4-block bed over caves, and the road volume in the carving mask so ravines pass beneath.
Settings `cities.highways {enabled, width 9, grade 0.1, fillMax 8, clearance 5, tunnel 12}`; Customize Highways.

Per-line drift: surface estimate — 1.21.11/26.1/26.2 `router.preliminarySurfaceLevel()`; 1.20.1/1.21.1 have none,
so the column is scanned top-down a cell at a time on `initialDensityWithoutJaggedness` (> 0.390625, vanilla's own
old estimate); 26.3 `RandomState.sampleBlockValueUncached(settings.noiseRouter().chunkSurfaceLevel(), x, 0, z)`.
Carving — 1.20.1/1.21.1 `getOrCreateCarvingMask(GenerationStep.Carving.AIR)`; **26.3 carves inside vanilla's own
`fillFromNoise`, before CityWorld draws, and its CarvingMask is output-only**, so there the road just draws over a
ravine. 26.x `ChunkPos.pack`; 1.20.1/1.21.1 three-argument `setBlockState`, `getMin/MaxBuildHeight`, `ResourceLocation`.

Measured on vanilla-land seed 1688298913692546204 (`survey:highways`, `find:highway:<n>[:start|tunnel|bridge]`, run
with `cities.vanillaTerrain: true` in `world_settings/modern.json` and that seed in `run/server.properties` — revert
both): 17 links in 2×2 cells, 758–2,686 blocks, steepest 2 in 16, bridges 10–70%, tunnels on 11 of 17 at 2–14%;
planning 0.3–0.9 s a link; 441 chunks across a highway 40.6 s with highways vs 41.4 s without. An independent review
(Fable) found `linksTouching`'s rough box built from the city CENTRES, not the gates — a road could stop at a chunk
edge — and a ring one cell short; fixed, and the survey's handed-road count reads 0 of 12,488 chunks over 30 links
(it fires with the box shrunk). Also from it: single-flight planning through `Waiting.join`, failures not memoised.

Open before release: above-sea lakes beside a cut (the review's "plausible": measure on the seed), the rivers note
(measure whether pre-6.0 preset worlds grew rivers, then correct the 6.0 docs — no behaviour change), the owner's
look in game, then the release recipe (the owner's go).

## ▶ Released: v5.15.2 (2026-09-29): 26.3 only, NeoForge 26.3.0.20+

**NeoForge 26.3.0.20 renamed `DataPackRegistryEvent.NewRegistry` → `NewDatapackRegistryEvent`
(`dataPackRegistry` → `worldRegistry`)**, so every 26.3 jar built against .7 died at mod construction on .20+
(`NoClassDefFoundError`, observed by the LegendQuest session on .33). Bisected by downloading universal jars from
maven: .19 old, .20 new. `mc26.3` now builds against `26.3.0.33-beta` and its range is `[26.3.0.20-beta,26.4)`,
so an older NeoForge gets a refusal, not a crash (`ddff5710`, bump `d200410b`). The other four NeoForge lines'
newest builds (21.1.252, 21.11.45, 26.1.2.112, 26.2.0.88) all still carry the old class. Tag at master docs
`76faad84` (the 5.10.1 pattern); CI run 36557959815 dispatched by hand (a docs-only master push fires nothing);
CurseForge file 9008253; `26.3` instance `DEPLOYED-v5.15.2`, the owner confirmed it in game on .33.
**Lesson: `[26.3,26.4)` on a beta NeoForge admits builds with different APIs.** Check the loader's newest build
against every line before a release, not just the one the instance runs.

## ▶ Released: v5.15.1 (2026-09-29): the camp-site API, nothing visible

Tag `v5.15.1` at the master bump `70c889a8`; the only code since 5.15.0 is the ZARP API below (owner: a patch
number, because people expect a visible feature from 5.16). CurseForge files 9007687, 9007689, 9007690, 9007691,
9007693, 9007694 (1.20.1 Forge → 26.3). Gates: six self-tests PASS with fresh reports, all six plan hashes
identical (`dceb5705 db5a2698 29ad6798`, the same as 5.15.0: no site = the old plan), CI run 36547917326 green,
halt/exit 0 on all six after a synthetic positive read 2, 1.20.1 jar reobfuscated. Fleet `DEPLOYED-v5.15.1` on
all 11 (ZARP opts out). Branch drift for the pick: 26.x `ChunkPos` record accessors and `pack`; 1.20.1/1.21.1
`location()` and `getMin/MaxBuildHeight`; 1.20.1 Forge's `LevelEvent`.

## ▶ Released: v5.15.0 (2026-09-28 evening)

Tag `v5.15.0` at the master bump `6dcc8e8d`; CurseForge files 9003156–9003161 (1.20.1 Forge first, then 1.21.1,
1.21.11, 26.1.2, 26.2, 26.3). **No Modrinth upload** — its release trigger is off (rejected under Modrinth rule
6.1; owner's call). Before tagging: a comment-rot sweep over everything since 5.14.0 (about thirty stale
comments, orphaned javadocs re-attached) turned up one real bug, car-park east/west verges transposed onto the
north/south edges; and the interchange stair top was fixed from the owner's hand edit in his save (headroom
over a two-step flight; the shaft's track-side wall is the platform edge again).

## ▶ Released: v6.1.1 (2026-10-08 evening): 26.3 only, built on NeoForge 26.3.0.58-beta — tag at `b952aaa0`, CurseForge 9101834, CI 37837389747

Users asked for .58. `mc26.3` `02166746` sets `neo_version=26.3.0.58-beta` (range still `[26.3.0.20-beta,26.4)`),
bump `28e49aac`; compiles clean, self-test PASS on .58. The first self-test run died before the harness ran:
**JourneyMap 6.0.8 for 26.3 fails to construct on .58** — `NoSuchFieldError: ModConfig$Type.SERVER` (FML 12 dropped
it; CityWorld only registers `STARTUP`, as noted at 5.16.0). The dev jar in `run/mods` was set aside for the run and
put back after. Tag at a master docs commit (the 5.15.2 pattern), CI dispatched by hand, one jar on the release.

## ▶ Released: v6.1.0 (2026-10-08) — biome seams: warm mountains were snow-capped

Tag `v6.1.0` at the master bump `af9d1f1d`; CurseForge files 9100379–9100385 (1.20.1 Forge → 26.3); GitHub release
with six jars; fleet `DEPLOYED-v6.1.0` on 11 (ZARP opts out). Same recipe: picks `3ea716e2` + `ee17a00c` to the five
branches (docs conflicts `--ours`; drift: `k.location()` on 1.20.1/1.21.1, 26.3's `createClimateSampler` +
`createResolver` for the probe), six self-tests PASS two at a time, `--compare` on FRESH reports (the first run read
master's stale copies and still said OK — copy the worktrees' reports into `build/selftest/` first), CI
37810746511 green, halt/exit 0 after the synthetic positive read 2, 1.20.1 reobfuscated, 26.3 compiled against
26.3.0.57-beta. The owner tested the 1.21.11 jar in game on the reported seed before the rollout ("much better").

A player's comment: "biome transitions are very abrupt: cold biomes and tropical biomes can appear right next to
each other with no transition at all". Measured on their seed 2884287148936112549 (MODERN, 8192 blocks square at
a chunk a pixel) with a new probe, `-Dcityworld.probe=survey:biomes`: the temperature field is smooth (every
cold region sits inside temperate, then warm, then hot; a cold-to-hot crossing is 300–600 blocks wide, snowy
lowland never within 176 blocks of hot lowland). **The seams were the matrix's elevation tiers**: warm-wet hills
were sparse jungle and warm highland was windswept forest, which vanilla's height rule snows above about y 120
(`Biome.getHeightAdjustedTemperature`: 0.2 − (y − 80) × 0.00125 < 0.15), so a jungle at y 126 climbed into
snow-capped spruce at y 147 across one tier line. 1,567 such borders on that seed, plus savanna plateau against
windswept hills.

**The fix is in `CityWorldClimateBiomeSource.highland`/`peak` only**, following vanilla's `OverworldBiomeBuilder`
(read from the sources jar: windswept hills/forest exist for temperature indices 0–2 only; warm slopes take the
plateau row; warm peaks are stony, hot peaks badlands): warm highland → windswept savanna / forest / sparse
jungle (dry / normal / wet); hot highland → eroded badlands / windswept savanna / jungle; cold dry highland →
windswept (gravelly) hills, so those two keep a home; peaks → frozen (cold), jagged or snowy slopes (temperate,
by humidity), stony (warm and hot). Lowland and hills untouched, so cities' surroundings do not move.

**The loop that found and tested it, all without a client:** `survey:biomes` (biome map, temperature-band map,
grid CSV at 6 decimals — 3 decimals disagreed with the Java at 650 band-edge pixels), `scripts/biome_seams.py`
(borders by vanilla-temperature class, the pairs with `/tp` points, snowy-to-hot distances),
`scripts/biome_matrix_sim.py` (a Python copy of the matrix re-run over the CSV's climate; `current` must match
the probe pixel for pixel as the control, then candidates score in seconds), `scripts/biome_map_render.py`
(the before/after sheet with map colours, hill-shade, climate map, zoom and legend). Result on that seed:
snow-to-hot borders 1,207 → 126 (the rest are windswept forest against windswept savanna at the temperate/warm
line, which vanilla also allows), patches 8,688 → 8,595 of the same mean size, windswept forest 2.9% → 0.8%,
forest/jungle/sparse jungle gain it. Not cherry-picked to the branches yet; the owner wanted the maps first.

## ▶ Released: v6.13.0 (2026-11-05) — Macaw's Paths and Pavings, Roads and Streets, Bridges (ZARP's ask, 2026-11-02)

**Released 2026-11-05** on all six lines: tag `v6.13.0` at the master bump `c422d9cf`, CurseForge 9446389–9446396 (run 41939675463), fleet `DEPLOYED-v6.13.0` on 11 (ZARP opts out), wiki pushed (the `roads` group, 13 settings). Gates: six self-tests PASS + `--compare` on the pre-bump heads, CI 41937328041 green on the bump heads, scan_jar 0/0/0 on all six after a synthetic positive read 2/1/2, 1.20.1 `build/libs` 1,591 SRG names (devlibs 0). The owner signed the batch off 2026-11-04 afternoon.

**Built 2026-11-03 (6.13 draft).** Pools `fittings/{path,track,road,skybridge,
rope_bridge}`, `Support/RoadKit` (surface pick → pieces by name), RoadLot markings/crosswalks/kerbs/signs,
`FinishedBuildingLot.drawSkybridges`, `NatureLot.drawRopeBridge`, settings group `bridges`. CLAUDE.md's resume note
and memory `cityworld-macaws-paths-roads-bridges` carry the design; the inventory below is what it was built from.

**Measured 2026-11-03 (morning), dev mc26.2 server (NeoForge 26.2.0.59) with ZARP's three jars in `run/mods`** —
`mcw-paths-1.1.1`, `mcw-roads-1.0.0`, `mcw-bridges-3.1.2` for 26.2, copied from `/mnt/d/minecraft/Instances/LegendQuest
ZARP/mods`. ⚠ Two other "Macaw's" 26.2 jars that had been in the scratchpad were NOT ZARP's builds (different md5) and
failed to load with "Block id not set" on .59 AND on a production .93 server; the real jars load on .59 (they declare
no NeoForge range), so no production bed is needed. `scripts/probe.sh "-Dcityworld.probe=0,0 -Dcityworld.probe.radius=10
-Dcityworld.diagnostics=true"` then `scripts/region_tally.py run/world/dimensions/minecraft/overworld/region mcwroads`
(26.x keeps the overworld under `dimensions/minecraft/overworld/region`; `run/world/region` does not exist there).
- All five pools populated (120 / 4 / 1 / 7 / 8 blocks). Seed 8675309, 441 chunks around spawn: asphalt 19,171, dashed
  centre line 896, crosswalk 714, kerb `sidewalk_step` 2,252, manhole 13, rod 40 (20 signs: stop 4, dead end 1, limit
  30 ×2, limit 50 ×13; no town board — the sweep never reached a built platmap's edge). Paths: six pavings in parks
  (two kinds, 60 each), tracks 759 (dirt 258, podzol 211, gravel 198, sand 92).
- **Skybridges: three in 441 chunks** (iron, glass, deepslate; 6–8 deck blocks each: the deck is two rows from each
  tower's wall to the chunk edge, so a tower whose wall sits one block in gives a one-cell half). Two bugs found by
  the probe, both fixed: (1) the deck loop stepped INWARD from the wall and never met its end — 128,119 "Detected
  setBlock in a far chunk" errors at one y, z running away one block per write (a runaway loop on a worker, not a
  crash); (2) the floor was picked from one tower's storey height (asymmetric: the two halves could choose different
  floors) and the wall scan stopped at a one-block ledge outside the wall, so the doorway cut the ledge and the deck
  stopped a cell short. Now the highest rise both towers have a floor at (symmetric), a wall = three stacked solid
  cells, headroom over the deck cleared. Verified by dumping the cells: deck from the chunk edge to a doorway cut
  through the real wall on both sides.
- **Rope bridges: with level ends (±1) and a six-block drop, ZERO in 625 wild chunks** (probe at 40,40 radius 12;
  the heightmap of every full chunk's middle row and column was scored offline: the only two qualifying rows were a
  building's pit). CityWorld's land is gently shaped. With `wildBridgeStep` 3 (the lower end built up to the deck
  with its own ground) and `wildBridgeDepth` 4: **14 rope bridges in 625 chunks**, seven woods, one per ~45 chunks;
  sections show a 16-long deck over a 5–6 block dip with a 3-block grass abutment at the low end. The offline scorer
  (`ravines2.py`, scratchpad; reads `MOTION_BLOCKING_NO_LEAVES` of chunks with Status `minecraft:full` only — a
  probe's ring of half-generated neighbours is NOT decorated and must not be counted) gives the grid: wild, ends≤1:
  depth≥6 2 rows, depth≥4 5; ends≤3: depth≥6 8, depth≥4 16; ends≤4: depth≥4 25 (of 1,252 rows, buildings included).
- **The owner's look (2026-11-03 evening, `26.2.test`, nine screenshots) — four things the tallies could not see,
  each settled by reading the mod's own files, not by guessing again:**
  (1) `asphalt_broken_center_line`'s texture is a SOLID stripe at pixels 3–6 from one edge (per-column brightness
  of the 16×16 PNG: 79 79 80 184 185 185 184 80 …), so a one-column line on CityWorld's twelve-wide road (columns
  2–13, centre at the 7|8 boundary) sat 0.6–0.8 blocks off centre — "on the right-hand side". `asphalt_broken_line`
  is a 4-px DASHED stripe on the block's edge (columns 0–3, rows 4–7 and 12–15): laid in column 7 with that edge
  turned to the 7|8 boundary (facing SOUTH on a north-south road, WEST on an east-west one; blockstate y rotation is
  clockwise from above, confirmed by where the old stripe landed) it lies within 0.25 of the centre. `center_line`
  / `half_center_line` are centred IN the block (0.5 off). `RoadKit.brokenLine` is now `<surface>_broken_line`.
  (2) `sidewalk_step` is a 1/16-thick stone-brick plate on the half of its block that faces its `facing` — a lip
  for the ROAD cell at the sidewalk's foot. Placed in the sidewalk's edge cell it replaced a full block with a
  near-empty one: a trench outlining every chunk ("the sidewalk is going into the road"). Now on the road cell
  beside the sidewalk, at the sidewalk's level, facing it, only where that cell is air over road and the sidewalk
  cell is solid, only when the sidewalk stands one above the road; convex corner cells left bare.
  (3) Roundabout chunks (`roundaboutRoad`) see roads on two sides and drew a centre line down the ring: no line
  and no kerbs there.
  (4) Macaw's rope bridge pieces are named by their RAILS and by where the bridge CONTINUES, not by the run:
  `rope/parent/middle` has rails along z at x 1 and 14 and planks spanning x → the unrotated model (blockstate
  `middle_ew`) walks NORTH-SOUTH; `middle_ns` (y 90) walks east-west. `middle_end` has its anchor posts at z 13–16
  (south) with the rope strips coming from the north: `middle_end_n` is the SOUTH end piece ("continues north"),
  so a north-south bridge is `middle_end_s` … `middle_ew` … `middle_end_n`, an east-west one `middle_end_e` …
  `middle_ns` … `middle_end_w`. Both were the other way round ("rails not lining up"; an end anchored to nothing).
  The lower end's abutment was a 1×1 column of ground up to three high ("links to a pillar?"): now a 3-wide, 2-long
  bank. The skybridge pieces (`side_n` = rail on the north edge) were right.
  (5) Macaw's Paths is TWO kinds of block in one pool: the `*_paving` patterns are plates HALF A PIXEL thick
  (`models/block/square.json`, `clover.json`: y 0–0.5) and flagstone / running bond / crystal floor / windmill
  weave are `cube_all`. `ParkLot` put every pick in the ground cell, so a paving path was a trench with a tile at
  the bottom ("too low ... meant to be a thin cover like carpet"; the weave paths "ARE blocks and are ok"). Now
  the pick's own collision shape decides: empty or under half a block high → laid over the ground at `surfaceY`,
  otherwise it replaces the ground block as the grass path does. `fittings/track` (path BLOCKS) is unchanged.
  The park's paving is one pick per PLATMAP (a fork of `platmap.getOddsGenerator()`), the fence's scope: the
  owner asked that "where the fence is the same, the path is the same too" (it was per chunk).
  (6) Wild rope bridges after the owner's "0–2 per mountain range" became valley spans (crest → far side, depth 8,
  ≤ 48 long, multi-chunk, odds 1/2). The first cut read `getFarBlockY`, the NATURAL terrain, and a probe found
  what that costs: a city levels its nature lots, so one "bridge" stood on flat ground at spawn, and two stopped
  dead at a chunk edge because the next chunk was not a lot that draws the pass. **A multi-chunk feature must be
  read from the plan the chunks will draw (`getPlatMap(cx,cz).getMapLot(...)` + the lot's own `getBlockY`), and
  every chunk it crosses must be a lot that draws it** — anything else reads as a wall (`NO_BRIDGE`). Only
  `NatureLot` exactly runs the pass (Flooded/Maze/Dunes override `generateActualBlocks` without super; the plaza
  must not take one). `scratchpad/tools/bridge_list.py` lists each span with its end pieces, the drop under each
  end, and whether its chunks are full — a span ending in a middle piece in full chunks is this bug.
  (7) Skybridges (Apocalypse-only now): an Apocalypse probe of 441 chunks found NONE: the pass ran before the
  ruin's decay (`destroyLot` applies at once through the decoration WorldBlocks), which took the decks. Survivors'
  work goes in after the collapse, from whatever wall still stands.
  (8) **A -1 "none" sentinel is a real coordinate west/north of the origin.** `spanEnd` answered -1 for no span and
  the caller's "ends before this chunk" test (`e < o`) passed it for every chunk at negative coordinates: bogus
  spans ending at block -1 (the 11-long one at spawn) and, where -1 lay beyond the row cache, an
  ArrayIndexOutOfBounds that failed the chunk's decoration and stalled the probe for 30 minutes (its server then
  held the port and the next three probes failed to bind; `probe.sh` now stops a leftover server by its cwd).
  Found by a 30-line random-terrain harness of the scan (`scratchpad/harness/Span.java`), not by the probes,
  which mostly sweep positive chunks. Use `Integer.MIN_VALUE` (`NO_SPAN`) for "none" in any coordinate search.
  (9) **The owner's late look (22:36–22:52), six screenshots, and what each changed.** Two signs faced each other
  and the north-south STOP/DEAD END/board sat on the wrong side: every sign now goes through one helper
  (`RoadLot.signFor`: the traffic's direction of travel, entering or leaving the chunk, the driver's side by the
  new `roads.driveOnLeft`, facing against the traffic — an unrotated Macaw's sign shows its picture to the north).
  Posts on a slab floated half a block: the rod now replaces a not-sturdy top. "Entering a 30 means the other way
  is entering a 50": limits are signed as a pair back to back at a platmap line where they differ (drawn by the
  east/south chunk only), and at a town's edge the board, then a chunk in the limit and its end face; repeats only
  in the slower zone ("ok in the lower speed zones"). "Seven bridges in one screenshot — one, maybe two in that
  whole range": at most one wild bridge per region of `wildBridgeRegion` 32 chunks, odds 1/2. "If it had carried
  on two more blocks it would have reached the mountain" (twice) and "supports should match biome surface" (a
  grass-and-dirt bank in a badlands): the bank is GONE — the deck is one above the crest and runs to where the far
  ground comes back up to it (≤ 2 above: a one-step notch), so nothing needs a support. Skybridge halves stopped
  short when no three-high wall stood where they looked, leaving the other half in mid-air: each half now runs in
  from the chunk edge until it meets any block at the floor. "Rarely a rope crossing a street, one per region
  max": `FinishedBuildingLot.streetRope`, one per platmap at most (`oddsOfStreetRope` 1/3), between two towers of
  different buildings across a road chunk, Apocalypse (with skybridges). The settings group `bridges` became
  `roads` (unreleased, so no migration). **The first region rule picked ONE line per region and drew nothing in
  1,681 chunks**: replaying the region dice in Python (`scratchpad/tools/jrandom.py`, `region_dice.py` — a
  java.util.Random replica) showed both picked lines crossed no valley, while an offline scan of the saved
  heightmaps (`scratchpad/tools/span_scan.py`) found a span on 38 of 82 lines. A region now orders all its lines
  by seed and takes the first span on the first line with one, memoised per region and world (the search reads
  `getFarBlockY`, identical from any chunk; the plan check stays per chunk). And **`scripts/probe.sh` probes the
  checkout it lives in**: run the worktree's own copy, or it runs master's server (no Macaw's) for eight minutes.
  Measured after (26.2, seed 8675309): the region search found a span in every region that rolled one (2 of 7 near
  spawn); a span crossing a city chunk is now skipped for the region's next candidate instead of leaving it bare.
  City probe (441 chunks): 11 signs — 4 STOP, 6 limits as back-to-back 30/50 pairs, 1 DEAD END — every one on the
  traffic's right, every rod on a full block (`scratchpad/tools/sign_list.py`). Apocalypse probe: two solid
  skybridges, one wild span (49 long, both ends on ground); with `oddsOfStreetRope` forced to 1 a street rope 182
  up began with a middle piece where the north tower was flush with its chunk edge — the first piece now goes in
  the doorway cell, and the re-probe shows end pieces at both ends.
  (10) **The owner's look, 2026-11-04 (five screenshots): a hole beside every solid skybridge where it met its
  building.** Read from his save (`New World (28)`, seed 8285781734467126163, Apocalypse): the first block the deck
  met at the floor was a Macaw's Windows shutter hung OUTSIDE the wall; the doorway was cut there — a cell with no
  floor under it — and the real wall (tuff at walk level, a window strip above) stood on a cell further in. The
  doorway now runs through every solid cell behind the first, up to three deep, and every doorway cell gets a deck
  piece. A probe of his seed at the same chunk (the dev 26.2 mods include Macaw's Windows, so the building is
  identical) shows the deck running through both doorway cells to the room's floor. **To reproduce an owner's
  building, read the seed from `data/minecraft/world_gen_settings.dat` (26.x keeps it there, not in level.dat).**

ZARP is adding Macaw's Bridges 3.1.2 and Macaw's Paths and Pavings 1.1.1 (26.2). Today only `#cityworld:build/plaza`
takes paving (and only for reserved squares — a datapack may extend that tag freely). Proposed, in the fittings
pattern of PALETTES.md: `#cityworld:fittings/path` (full paving blocks; vanilla fallback = today's path material) for
park and garden walkways, campground trails, cemetery/allotment paths, farm tracks — cheap. `#cityworld:fittings/
footbridge` (+ stair/pier) where a park path meets water, campground rope bridges, rope or log bridges between
surviving buildings in the flooded/ruined contexts — involved: directional blocks with connection states, so a
drawn feature, not a palette pick. **Owner's call (2026-11-02): both, after 6.12.0** — paths first ("seem to work
well"); bridges too, since a Macaw's player goes all in, with his ideas: **skybridges between the upper floors of
neighbouring skyscrapers** and **bridges across ravines in the wild** ("no idea if that can work well, and quickly").

Read from the 1.21.1 jars (`scratchpad/macaws/`; `mcw-bridges-3.1.2`, `mcw-mcwpaths-1.1.1`; mod ids `mcwbridges`,
`mcwpaths`): Paths has 316 blocks — stateless full pavings per stone (`<stone>_{basket_weave,clover,diamond,dumble,
honeycomb,square}_paving`, `<stone>_{flagstone,running_bond,crystal_floor,windmill_weave}` + `_slab`/`_stairs`), and
`facing`-only `<stone>_*_path` / `<wood>_planks_path` path blocks — pool material. Bridges has 146: `<wood>_log_bridge
_middle` and `<stone>_bridge` with `connection` = base | middle_ns | middle_ew | corner_nw/ne/se/sw… (11 states; Macaw's
sets it from neighbours on placement, so worldgen must set it explicitly — a straight span is `middle_ns`/`middle_ew`
per block), `rope_<wood>_bridge` (facing + connection, 48 states, has `middle_end_n/s`), `*_bridge_stair`
(facing + base/left/right/double), stateless `*_bridge_pier`, `balustrade_<stone>_bridge` rails, `bridge_lantern`/
`bridge_torch`, `*_rail_bridge` (facing + powered). Design sketch: skybridge = two adjacent tower lots (HighriseContext,
both ≥ N floors, no road between) share a floor; each chunk draws its half of the span from the plan (both lots'
floor heights are plan facts), forked dice per pair; wild ravine = a NatureLot whose HeightInfo shows a narrow deep
V (measure how often with a probe before promising); park/campground water crossings = `Waterside`-style, where a
path meets a river or pond.

**Macaw's Roads and Streets 1.0.0** (`mcwroads`, CurseForge-only; read from ZARP's `mcw-roads-1.0.0-mc26.2neoforge.jar`,
owner: "a no-brainer", and "lots of signs we might be able to use"): 217 blocks. Road surface = `asphalt` plus ~35
marking variants as full blocks (`asphalt_center_line`, `_broken_center_line`, `_double_center_line`, `_half_center
_line`, `_shoulder_line` + inner/outer corners, `_crosswalk`/`_crosswalk_side(_flipped)`, `_left/right/straight_*
_arrow`, `_diagonal_line`, `_zig_zag_line`, `_manhole`, yellow twins, `bicycle_lane`, `speed_bump`), kerbs
(`sidewalk_step`: facing + stair-like shape, and `_with_roadsign`), `*_reflector_guide_post` (white/red/yellow/blue/
dotted), `roadsign_rod`/`portable_roadsign_rod`, and **103 signs** (facing only): stop, give way, speed limits 10–120,
turn/curve/junction warnings, roundabout, dead end, residential zone, schools, hospital/police/petrol/toilet/snack
bar/tourist information, city_1..5_sign (town-name boards), roadworks, tunnel, motorway/expressway. Design sketch:
a `#cityworld:fittings/road_surface` pool (asphalt) with marking twins chosen by RoadLot's existing lane-line logic
(centre/broken/double by road kind, crosswalks at intersections, arrows at turn lanes, manholes over sewers), kerbs
from `sidewalk_step` at the pavement edge, signs on rods at intersections by context (stop/give way at minor-major,
speed limit per district, dead end where a road ends, hospital/police/petrol beside those lots, city boards on the
roads into town, roundabout at roundabouts) — all vanilla-fallback-free pools (empty without the mod).

## ▶ Backlog — server-thread heavy work (ZARP's audit, 2026-11-02; owner asked for it)

The ZARP session audited CityWorld + its companions for work that lands on the server thread. **Measure with
`scripts/plantiming.sh <checkout> <jdk>`** (copies `scripts/debug/PlanTiming.java` in for the run and deletes it):
on the dev seed a cold platmap plans in 62 ms median / p90 168 / max 958; the subway cross 3.1 s cold (a first city
chunk's decoration pays it, and any server thread waiting for that chunk); `lotAt` 668 ms cold / 96 µs warm /
`lotAtIfPlanned` 14 µs; `findLot` hospital at 1,500 blocks 11.4 s on the calling thread; `getBaseHeight` 436 ms cold
and ~760 µs per warm call. Done 2026-11-02 (6.12): `lotAt`'s subway flag no longer plans six platmaps each way;
`lotAtIfPlanned` / `lotAtAsync` / `subwayAtIfPlanned` (`peekPlatMap` / `planPlatMapAsync`); one `Support/Planners`
pool for every non-worker planner (was five pools + a raw thread per command); hover lookups clamped (96 chunks,
one in flight per player); the API's javadoc says the find family blocks, `findVaultEntrances`/`nearestCity` take a
budget, and a >100 ms plan on the server thread through the API is logged once per calling class with its name;
reservation memo as byte blocks (29,900 chunks → 299 blocks); vanilla land's river-chunk memo the same and never
wiped; river tiles evict far tiles instead of `clear()`; forecast `startsAt` and `isWildernessAt` build once per
origin (futures, `Waiting.join`); subway `firstStation`/`Piece` memos per world (invalidated by `forgetPlatMap`);
F3 and `SUGGEST_STREETS` never plan on their threads; failed schematic loads cached; `reserveSite` documented as
world-creation only. Still open, by the audit's ranking:

- **HIGH** `lotAt`/`getFullInfo`/`shopAt`/`vaultEntrance` plan a whole platmap synchronously (forecast over ~50x50
  chunks, jigsaw ~80 ms a start, `isWildernessAt` dry plans, vanilla land's `CitySites.siteAt` ~0.5 s per unjudged
  cell). Idea: WARN once with the caller's stack when a cold platmap is planned on the server thread; a budget.
- **HIGH** `findLot(s)`/`find`/`findVaultEntrances`/`nearestCity` are javadoc'd server-thread safe but can block up to
  `FIND_BUDGET_MS` (120 s) on PLANNERS; `findVaultEntrances` has no budget; vanilla land's `nearestCity` →
  `sites.nearest` has none (~40 s for 81 cells). Clamp on the server thread or answer from planned platmaps; async
  variants; fix the javadoc.
- **HIGH (half done)** `subwayAt`/`isSubway` plan up to 24 platmaps plus `linkOk` routes — memoised now;
  `subwayAtIfPlanned` answers from planned platmaps; the cold cross itself is inherent to "a line is a function of
  two stations" unless station placement becomes a pure function of the seed.
- **MED-HIGH** every city lot's decoration calls `Subway.generate` → `Subway.at` (PlatLot ~383), so the first chunk of
  a cold city plans a 13-platmap cross, and a server thread waiting on that chunk (teleport, login, another mod's
  getChunk) waits for all of it; our own post-find teleports do `getChunk` then `getHeight` (CityWorldCommands).
  Warm with an async ticket.
- **MED (left)** unbounded caches still unbounded: platmap futures (every planned platmap for the life of the
  world — the plan cache), `StructureForecast.memo` (full `StructureStart`s; bbox/floor summaries would do),
  `RiverNetwork.courses` (one per spring), `Subway.LINKS`/`FIRST`/`PIECES` (per world, weak). The river course cache
  (~738/807) still clears. A dedicated pool for the river region build (it runs on the common pool).
- **MED** `getBaseHeight` ~760 µs per warm call and 436 ms cold (river region build) — vanilla asks it on the server
  thread for `/locate`, explorer maps and dolphins; per-column memo or a cheaper river test.
- **MED** the Compass calls `findables()` twice per seek on the server thread (its side).
- Fine as is: the overlay tick, hover planning off-thread, /cityfind off-thread, landmark chat via execute, the Zoo mod.

**The structural fix behind most of it:** plans are not saved, so every restart starts cold and the first asker
pays. Persisting platmap plans (or at least the forecast's reservations) per world is the arc this backlog points at.

## ▶ Resume here — biome mods on both lands, structures only in the wild (6.11, 2026-10-30 overnight)

**The report** (a CurseForge commenter trying biome mods with CityWorld, all on 1.21.1): Arboria's structures cut
cities in two; Dreamwoods + Grand Terrain biomes never appear; VanillaBackport's pale garden has no pale oaks;
Nyctophobia's webbed trees are missing. The owner asked for all of them to work on CityWorld land AND vanilla
land, for "structures only in wilderness" globally and per structure, and for "other TerraBlender mods" to be
pre-empted. Everything below is measured in `../CityWorld-ReForged-worktrees/exp-1.21.1` (a scratch worktree of
`mc1.21.1` with TerraBlender, Nyctophobia, VanillaBackport + Platform, Dreamwoods, Grand Terrain in `run/mods`;
`scratchpad/tools/modprobe.sh <checkout> <label> <probe> <tally prefixes> [datapack]` runs a `find:biome:` probe
in a fresh world and tallies the region by block prefix; the vanilla-land datapack is `scratchpad/biomemods/vanillaland`).

**There are three roads into vanilla's overworld, and CityWorld's own land saw one — and only on four lines.**
1. **TerraBlender regions** (BoP, BWG, Nyctophobia, VanillaBackport's overlay). `TerraBlenderBridge` harvests them,
   but `CityWorldClimateBiomeSource.terraBlender()` built it only when the codec's `retrieveRegistryLookup` was
   `instanceof Registry`. **On 1.21.1 and 1.20.1 it never is** (`MappedRegistry.asLookup()` is a separate object
   there; on 1.21.11/26.x `Registry extends HolderLookup.RegistryLookup`). So the bridge was silently null on those
   two lines since they shipped — 0 modded columns of 140,625 with two TerraBlender mods installed. Fix: fall back
   to the server's registry (`registryOrThrow` on 1.20.1/1.21.1, `lookupOrThrow` elsewhere) and never memoise a
   "no server yet" null. After: Nyctophobia 2.8% of columns, haunted forest found.
2. **Datapack world presets** (Terralith, Dreamwoods' Grand Terrain). They rewrite `minecraft:normal` and write
   their biomes INLINE in its overworld `MultiNoiseBiomeSource`, never into the `minecraft:overworld` parameter
   list CityWorld read for vanilla land (so vanilla land had Grand Terrain's terrain and none of its biomes).
   `worldgen/PresetBiomes` reads the preset named by **`world.packPreset`** (default `minecraft:normal`): vanilla
   land takes its noise settings + biome source from it; CityWorld's land gets its foreign points through the bridge
   (same `moddedBiomeShare` mechanics). Points come back through `BiomeSource.CODEC` → JSON, not a private field
   (1.20.1 production is SRG-named). After: Dreamwoods 39.8% of CityWorld-land columns, its trees in the tally.
3. **Lithostitched** (Regions Unexplored; Terralith's modifiers). It walks the level-stem registry at server start,
   patches each `NoiseBasedChunkGenerator`'s surface rules and WRAPS its biome source in an `InjectorBiomeSource`
   (density-function layouts, not climate points). CityWorld's stem is skipped. `worldgen/LithostitchedBridge`
   hands vanilla land's generator to the same two passes through a one-stem `MappedRegistry` and reads the source
   back (`vanillaOverworld()` now builds, runs both bridges, THEN binds the handover). After: Regions Unexplored
   14.5% of vanilla-land columns (0 before). CityWorld's own land cannot take these (nothing to harvest) — logged once.

**Two rules that fell out:** "modded" is `PresetBiomes.isForeign` = not a vanilla `Biomes` constant (the namespace
test called VanillaBackport's `minecraft:pale_garden` vanilla → never placed; after: 1,229 pale oak logs), and
`terrablender:deferred_placeholder` — a region's "vanilla here" marker, a real registry entry — is never foreign and
never listed (it was 15.5% of the columns the moment the bridge worked). Pale oaks growing also proves a foreign
biome's own features run in CityWorld's wild pass, so Nyctophobia's trees do too (its haunted forest was found
inside a city, 17 columns — not measured on wild land).

**Structures only in the wild.** `structures.wildernessOnly` (Customize: "Structures: only in the wild") and the
tag `#cityworld:wilderness_only` (structure sets; Arboria's five lake sets ship in it, optional). Applied in BOTH
places a start is born — `StructureForecast.compute` skips the set, `createStructures` sets the start back to
`INVALID_START` after vanilla placed it — judged by `CityWorldGenerator.isWildernessAt`: a DRY plan of the platmap
(`new PlatMap` with a thread-local that makes `isStructureReserved` ignore the structure reservations, the one
input that asks the forecast — the cycle this cuts; reserved sites still count). Reservations only ever ADD nature,
so dry-wild ⇒ real `NatureContext`; dry-built-but-real-wild drops a structure from wild land, the cheap error. The
dry plan is thrown away (one boolean memoised per platmap). ⚠ The TERRAIN alone was tried first and is NOT a usable
proxy: the nature pass turns unbuildable chunks into bunkers, shacks and special places before the ladder counts,
so a mountain full of bunkers plans as LOWRISE — 37 of 472 self-test platmaps disagreed, 17 of them urban. The
self-test (`plan.<style>.wild.{dry,plan}`) fails on any dry-wild platmap the real plan builds. Concentric-ring sets
(strongholds) are never filtered: `/locate` and the eyes of ender answer from the ring layout whether or not the
start exists. **Measured** on exp-1.21.1 with Arboria installed as the datapack it is (its jar has no mods.toml) and
its five sets allowed: a 9x9-chunk sweep around a located lake bore 6 tagged starts; the normal run removed 1 (a
built platmap) and kept 5 in the wild, and with every platmap forced built (`-Dcityworld.debug.allBuilt`, exp only)
it removed all 6 — the detector proved on a positive. ⚠ `LOGGER.debug` lines do NOT reach the dev server's
`latest.log` (an earlier "0 kept" was the detector being blind): measure with INFO lines, then take them out.

**Patch size (owner's first look, 2026-10-30 afternoon):** haunted forests were "a few blocks across, inside the
city". Per-column foreign lookups sliver: a direct win at the edge of a narrow climate box, and the share's
`findModded` tessellating a mod's many close points. Fix: the foreign decision is made per CELL
(`world.moddedBiomeGrain` 64, climate read at the cell's centre warped by weirdness/erosion × grain/2, for both the
direct and the share lookup). `scratchpad/tools/patch_sizes.py` over `survey:biomes` CSVs (4 km, a chunk a pixel):
patches ≤ 2 chunks 38% → 4% (Dreamwoods), 36% → 4% (Nyctophobia), medians 6 → 20 and 4 → 28 chunks, coverage 47.1% →
46.5%. A first attempt (direct win must also win at the cell centre, share untouched) moved Dreamwoods only — the
share path was the Nyctophobia sliver maker. Rivers: frozen by the bank biome's `getBaseTemperature() < 0.15`,
not CityWorld's climate number (an open river through a snowy Dreamwoods grove).

**Lithostitched trap (cost one probe run):** its surface-rule pass edits the registry's `NoiseGeneratorSettings` object
IN PLACE, and a server builds two vanilla-land generators from the same holder — applied twice, the merged rule
nests inside a reference to itself and every chunk dies with `StackOverflowError` in `SurfaceRules.apply` (487 in
one log). `LithostitchedBridge` runs that pass once per settings object (weak identity set) and never over a rule
that is already a `TransientMergedRule`; the injector pass is per generator and runs every time.

**Not done / open:** a `CityWorldVanillaBiomeSource` world made before 6.11 keeps its registry-list source (fine).
Lithostitched on CityWorld land. Nyctophobia's trees not seen on wild land (mechanism proven by pale oaks). The
census shares above are one seed, radius 3000.

## ▶ Resume here — rivers on CityWorld's own land (2026-10-05 → 10-06, unreleased)

Committed on all six lines: master `3322451d` + `1912bf1a`; each branch adds one drift commit. Owner signed off
the look on 2026-10-06 after nine playtest rounds on seed 5670300453504745606 (his "New World" saves).

**Shape of it** (`worldgen/RiverNetwork`, wired through `ShapeProvider_Normal`):
- CityWorld land has no ocean: mountain islands in a flat street-level plain with 100–600-block seas. Springs (one
  candidate per 448-block cell, ground ≥ sea+24) follow drainage off the mountains on a 32-block node grid; on
  the plain (where drainage is all pits and made 7 km loops) a course takes the cheapest route (Dijkstra in a
  ±64-node box, plain arrays + array heap) to a sea of ≥256 nodes; smaller ponds are lakes on the way.
- Width mostly by distance run (×3 faster once on the plain), a little by joining streams; cap 28.
- Water level set once per drawn curve point from the lowest natural ground sampled across the valley
  (±(half+6), staggered 4-block grid); hill levels quantised into 5-block falls with plunge pools; a hollow
  behind each lip; 1 in 4 hollows hide crystals or out-of-place ore, 1 in 40 of those a buried_treasure chest
  with the Riverbank Kids' note (`Support/HiddenTreasure`, per-branch `compat/WrittenNote`).
- **The column is built only from continuous pieces**: valley side = MIN over every nearby stretch (rising from
  its water's edge; under the sea and on beach-height ground, from the channel floor); water floor = MAX over
  nearby stretches (land falls ≤1/block from any water); then min with natural ground. Earlier rounds combined
  per-column rules (levees, single-column props, per-stretch picking) and their seams were pillars and fins —
  measured 35 fins in the river band vs 1 natural; now 0 pillars, 0 spills. Containment and the beach-bar breach
  must never touch columns below sea level (both once dug or raised the sea's own floor into ridges).
- A chunk with river water at street level reads SEA in `HeightInfo.riverCheck`, so roads bridge it.
- Settings `cities.rivers` (default off; modern/apocalypse/default presets on); Customize Land row "Rivers".

**Tools**: `survey:rivers` (network PNG, no chunks), `/cityfind river [tp]`, `-Dcityworld.rivers.off=true` (same
land, no rivers — the control for any river measurement), `-Dcityworld.rivers.find=<FIND_*>` (force a hollow
find), and the scratch checks `spill.py` / `pillars.py` / `depth.py` (still water with air beside it not over
lower water; columns 3+ above neighbours; water depth maps) — worth promoting to `scripts/` if rivers continue.

**Speed**: spawn preparation 62.6 s → 20.6 s (14.3 s with rivers off). Climate sampling reads natural height
(`findNaturalBlockY`) — it had been building river chunks far away; courses trace in parallel.

**Waterside (2026-10-07 overnight, on all six lines):** `Plats/River/QuaysideLot` on a city's river chunk follows
the water's real edge column by column (`riverWaterAt`, across chunk edges): paved quay at street level, quay
wall to the bed, coping and parapet; promenade / mooring (jetties on pilings) / loading (derrick, cargo). With
`coast` the sea's water counts too, so on a city's coastal chunk (land and sea both) the wall follows the shore:
a harbour with 10-block jetties and a 15% lighthouse, or a beach (boardwalk, umbrellas, lifeguard tower). Planned
in `ShapeProvider_Normal.validateLots` (65% of street-level river chunks, 50% of coastal chunks, city contexts
only); `PlatMap.setLot` lets a QuaysideLot onto a river chunk. Traps: a STRUCTURE lot gets a foundation pad unless
`generatesNaturalStrata()` — it filled the sea in to the street; a lot on whole sea chunks put its wall along a
chunk edge out in the water (dropped). Roads over a street-level river with no sea beneath are flat (`RoadLot`
`culvert`), the river's water put back under the deck. Probe aids: `find:QuaysideLot`,
`-Dcityworld.rivers.quay=BEACH|MOORING|LOADING|PROMENADE`. On the owner's seed: river quays at chunk (10, −4), a
flat crossing at (196, −60), a coast with a lighthouse around (246, 394).

**To do (owner, 2026-10-07): better biome blending** — biomes change abruptly at their edges today; work out
where (climate cells, river and coast biomes, cave patches) and blend them. Not started; not yet scoped with him.

**Next (not started)**: the ruined Nether twin's rivers (owner hasn't chosen lava / dry / none); vanilla land's
coasts could take the coastal quayside too (its cities are lifted, so it needs the lift-aware drawing
ShorelineLot has).

## ▶ Resume here — cities in a vanilla world: the "Vanilla" terrain mode (spike, 2026-10-02 night)

**The ask (a CurseForge comment, relayed by the owner):** *"is there a way to make the cities spawn just like a
village? like generating small city while the rest of the world is normal?"* Owner's design calls, 2026-10-02
evening: a little variation in street level is **needed** but within a range ("not too high!"), each city on ONE
level; big, so spaced "2000 or maybe more" blocks apart; "3x3 districts, maybe +/- 1"; and a terrain *mode* on
the modern family rather than a fourteenth style, so Apocalypse can have it too. Then bedtime: *"see how far you
can get and i'll preview in the mornings."* **State: UNCOMMITTED on master** (the whole spike is in the working
tree, `git status` lists it), built, deployed to `CityWork-ReForged` as `DEPLOYED-1b51af91-vanilla-spike`,
`scan_jar.sh` 0/0/0. **1.21.11 only** — no branch has it.

**What it is.** `"terrain": "vanilla"` on the generator (new codec field, seventh) and a preset
`cityworld:vanilla` ("CityWorld: Vanilla (cities in a normal world)", in `#minecraft:normal` so it is in the
world-type cycle; vanilla Nether and End; no Customize button, none is registered for it). Every chunk is filled by
a real vanilla overworld generator held inside ours (`vanillaOverworld()`, the End's pattern), biomes by
vanilla's `multi_noise` source wrapped in `cityworld:vanilla` (`CityWorldVanillaBiomeSource`: the sampler a
non-noise generator is handed is a dummy, so the wrapper is bound the real one at `createState`). Then:
- **`worldgen/CitySites`** — one city per 2048-block cell (`CELL`, `-Dcityworld.sites.cell`), a disc 2/3/4
  districts across (25/50/25%), centre random inside the cell with a margin so disc + wobble + ring never leave it
  (so a column has at most one city, and only its own cell is ever asked). Three tries per cell, each judged from
  ~49 samples of vanilla's `getBaseHeight(OCEAN_FLOOR_WG)` on a grid over the disc: refused for water > 35% of
  columns (was 15%: 11 of 49 cells; at 35%, 20 of 49 on seed 8675309), median ground above `64 + MAX_RISE`
  (40, `-Dcityworld.sites.maxrise`), or under 75% of columns within 16 of the level. Level = max(64, median).
  Judging a cell costs ~0.5 s (23 s for 49), once, memoised; it runs on whichever worker first asks (the first
  chunk of a cell, at STRUCTURE_STARTS). Pure function of seed + raw vanilla noise, so any thread agrees.
- **The ground.** `shapeCityGround` right after vanilla's fill: every column of a city chunk (centre + four
  corners inside the disc — the same five columns `HeightInfo` samples, so buildable = levelled) goes to the
  level; outside, `groundAt` eases vanilla's top to the level with the pad's arithmetic in reverse (6-block
  apron, taper max(16, rise × 2.5) capped 120, smoothstep). Fill is stone; a cut column is remembered and, after
  vanilla's surface rules (which skip ground far below the noise's own surface), dressed with the biome's ground
  (`coverCutGround`, `BiomeSurface`, null = grass on dirt — the first run crashed on that null). Never digs below
  the level, which is never below 64, so no pit for water.
- **The plan.** `ShapeProvider_Vanilla` (extends Normal) tells the planner street level (64) for a city chunk and
  65 for everything else, and never looks at terrain. Districts by distance from the centre
  (`getContext(platmap)`: the platmap holding the centre is downtown, then a working-town band, then houses and
  farms) because the nature-share ladder would only measure where the disc cut the platmap grid. Roads kept when
  isolated, bridge reach 0, subways off, shafts/caves/mines all "no", `applyVanillaTerrain()` turns off mines,
  subways, bunkers, caves, caverns, lava, ores (vanilla's come through `placeUndergroundOres`), bones, airborne.
  `VanillaNatureContext`/`VanillaNatureLot`: a nature lot draws nothing, as in the End.
- **The lift — the hard part, and it is two files.** CityWorld plans and draws at ONE street level (hundreds of
  `generator.streetLevel` reads), so a city is drawn at 64 and lifted by `level - 64` at the block seam:
  `InitialBlocks.yShift` (its `at()` is the only place the generation side makes a position) and
  `worldgen/ShiftedRegion`, a `WorldGenRegion` subclass over the same chunk cache (AT on `cache`, `center`,
  `generatingStep`) that raises every position and lowers every height, forwarding to the region vanilla made
  rather than `super` (vanilla's own methods call each other). Block entities, loot, schematics, vanilla tree
  features and entities (`addFreshEntity` raises the entity) all end at those methods. The planner's ceiling is
  lowered by `MAX_RISE` so the tallest tower still fits. **Measured** (`scripts/region_heights.py`, new): the
  y 98 city has villagers at 96..103, signs at 96+, chests from 88 up, and nothing at 64.
- **Per-chunk routing in the generator** (`fillFromNoise`, `buildSurface`, `applyCarvers`, `createBiomes`,
  `createStructures`, `applyBiomeDecoration`, `spawnOriginalMobs`, `getSeaLevel` 63, `getBaseHeight/Column`):
  outside any city's influence everything is vanilla's and no platmap is ever planned; a nature lot inside gets
  vanilla's surface, carvers, features, structures and animals; a built lot gets CityWorld's surface + build,
  then vanilla's structure pieces reaching in and its ores. **No structure STARTS inside a city's influence**
  (disc + ring): vanilla seats them on the raw land, which is about to move. Everything, including underground
  ones and a stronghold if one falls there — to refine. `StructureReservations` is not built in this mode.
- **Tools.** `-Dcityworld.probe=survey:sites` (`-Dcityworld.probe.cells=N`): every cell's verdict (site or why
  each try was refused) and the nearest city's PLAN as a chunk map, no chunk generated. `/cityfind city [tp]`
  (`CitySites.nearest`, off-thread). F3 line names the cell's city, districts, level and edge distance.
  `scripts/region_heights.py <world> cx0 cx1 cz0 cz1`: entity and block-entity y histograms.

**Measured on seed 8675309 (dev server, `run/server.properties` level-type `cityworld:vanilla` for the runs,
restored after):** survey 7×7 cells: 20 cities (6 two-district, 12 three, 2 four), 18 at y 64..71, one 72, one
96. City at (-656, -3328), 3 districts, y 64, coastal (29% water): 637 city chunks, 562 built (88%), planned in
3.4 s; 3,024 chunks generated with 0 failures; rendered (`region_render.py`) — flat streets, towers mid, farms at
the rim, vanilla forest and sea around, the shore filled in. City at (3392, -1408), y 98, on a plateau with
hills above it: same, and the lift measured as above.

**Also done the same night:** preset `cityworld:vanilla_apocalypse` ("CityWorld: Vanilla Apocalypse (ruined
cities in a normal world)") — the same file with `"style": "apocalypse"` and the apocalypse settings; 840 chunks
of the (-656, -3328) city generated under it with 0 failures, rendered ruined and overgrown (11k moss blocks,
87k mossy cobble in the swept area). Both presets are in the deployed jar. The ordinary self-test (`cityworld:city`, seed 8675309) still PASSES after
all of this: 179 checks, 0 parse failures, 0 block-entity warnings — the shared paths are gated on the mode.

**Not done / to decide (the morning's list):**
- **Memory, found by the owner's first play (2026-10-03): `/cityfind lot hosp` searched 9,120 blocks of wild and
  every platmap on the way was planned and cached forever — 4 GB gone.** Fixed: `ShapeProvider.plansNothingAt`
  / `CitySites.touches` leave a platmap no city reaches all-null (every reader already takes null as wild); the
  F3 line now reads only an already-judged cell. Reviewed for the same class afterwards: the JourneyMap overlay
  and the lot/street/schematic searches were the other wide planners and are covered by the same fix; the cell
  memo and `cutColumns` are small and bounded; judging runs only on workers and the finder's own thread.
- **⚠ Every city is a pure function of the seed and the constants in `CitySites`** (cell size, size odds, water
  and roughness limits, `MAX_RISE`, the wobble). Change any of them and every existing vanilla-terrain world's
  cities move or change level under chunks already generated. So before release they must become world-settings
  fields baked into the world at creation (as `Customize` bakes settings), never system properties or
  code constants that a later version may retune.
- **Rivers (2026-10-03, two owner rounds).** Settings group `cities` (spacing, districts ± variance, level
  range, maxWater, minNear; Customize "Land" row; the two stand-alone presets removed; vanilla-ignored options grey
  out). A river chunk inside the city (river BIOME under 3 of HeightInfo's 5 columns — at 2 the channel ran half
  again too wide, the biome climbs the banks) is a **channel**: `digChannel` makes it water edge to edge, 4 deep
  on gravel; the planner reads it as sea, `refusesLotAt` keeps every lot but a road off it (a building lot
  judged it by height range and stood in the river), bridges run ACROSS the river (`getBridgePolarityAt` from
  the river biome's spread, not the noise that refused half the crossings) with reach 10 (one hop is 5 —
  reach 4 bridged nothing) and piers sunk through the water. City ground beside a channel is a
  **`ShorelineLot`** (planned in `VanillaNatureContext` before buildings): promenade, mooring slip with spruce
  boardwalk, loading quay with a derrick and cargo, or a green bank left to slope to the water. Museums were
  empty because `applyVanillaTerrain` forced `includeBones` off, which also gates the museum hall.
- **Rivers, round three (2026-10-04, after the owner's night look):** channels dropped. The river is vanilla's
  inside the city too; a chunk is a river chunk when a river biome cell (4x4) is under water at its centre, or
  borders a wet river cell across a chunk edge (`CitySites.isRiverChunk`, memoised; "most of five columns"
  filled corner crossings and cut the river, "any river biome" lost half the city to dry banks). Riverside city
  chunks: 45% `ShorelineLot` (promenade / mooring / loading; the green bank kind went), the rest nature, whose
  ground eases from a built neighbour over a 12-block apron (the End's rule) so the natural bank shows. Moorings
  and loading quays face the side with most river, and `dredgeBerths` cuts the bank in front of them out to the
  water. The ring never touches river chunks and eases to the natural bank near them. Measured with the new
  `scripts/region_water_path.py`: the water bodies through the test city are identical to the untouched river.
- **Rivers, round four (2026-10-04, owner's world: seed -3148036531376794442, cities 6+-2 districts, spacing 4096,
  levelRange 0, snowy hills).** Measured on his seed regenerated headless against his save, with the new
  scratch checks (straight natural-ground chunk-edge cliffs; chunks 10+ above/below all neighbours; water bodies by
  `region_water_path.py`): 34 chunk cliffs -> 0-2 (the 2 are a 2-block waterside step), 1 tower -> 0, river bodies
  intact and joined where the save had them cut. What changed: city chunks left to nature are levelled again unless
  they are banks (unlevelled, a hill city had towers and pits); a bank is natural at the river's edge easing to
  the city's level over 12 blocks inland and at its city edges, its water untouched; a river chunk's land eases
  toward the city at city edges (never the water or 3 blocks round it); a bridge chunk is cleared above the
  street (decks ran into hills); a river passing diagonally between two dry chunks keeps the top-row one as river.
- **Neutral Palette add-on (2026-10-04, from a player's comment: iron/gold/copper blocks are free resources
  in a survival pack, and Apocalypse is too colourful).** New block data map `cityworld:substitute`
  (`CityWorldDataMaps.SUBSTITUTE`: `{"with": block, "realms": [overworld|nether|end]}`), applied at both
  block seams (`InitialBlocks.put`, `compat.Block.setBlockData`) and to schematics through a template
  processor (`Clipboard.substitutes`; schematics wrote wool straight past the seams). Ships empty. The add-on
  lives in `packs/neutral-palette/` (data-only jar, `lowcodefml`, both `neoforge.mods.toml` and Forge's
  `mods.toml`, tags under both `tags/block` and `tags/blocks`; `build.sh`): 157 substitutes plus narrowed
  `build/*` tags. Measured on the dev seed, 21x21 chunks: copper blocks 87,917 -> 0, coloured concrete and
  wool ~44k -> 0, prismarine/purpur/netherrack ~45k -> 0. Left on purpose: redstone blocks (they power the
  subway rails), ores (CLASSIC's own veins go through the seam), vanilla structures (trial-chamber copper).
  **Released in 5.19.0 (2026-10-04) on all six lines; the add-on is GitHub release `neutral-palette-1.0.0`.**
- **5.19.0 port drift (2026-10-04), for the next pick of this code:** 1.21.1/1.20.1 — `RandomState.create(settings,
  noiseGetter, seed)`, `applyCarvers(..., step)`, `setBlockState(pos, state, false)`, `scheduleTick` overrides (the
  private `createTick` cannot be), `serverLevel()`, seven-argument `teleportTo` with `RelativeMovement`, jetbrains
  `Nullable`; 1.20.1 also Forge's `ServerLifecycleHooks`, executor-taking `fillFromNoise`/`createBiomes`, codec
  `DISPATCH` for the vanilla biome source, SRG ATs (`f_9475_` cache, `f_143480_` generatingStatus, `f_143481_`
  writeRadiusCutoff) and the substitute map on its JSON loader. 26.x — `ChunkPos.pack`, the schematic processor as
  the `StructureProcessor` interface (`process(...)`, `codec()` -> `NopProcessor.MAP_CODEC`). 26.3 — `buildTerrain`
  fills, surfaces AND carves first, so `shapeCityGround` runs after it and raised columns are marked for
  `coverCutGround` too; `ShiftedRegion` rebuilds its holder cache from `chunkMap.getUpdatingChunkIfPresent` (26.3
  keeps only mapped chunks); biomes via `createResolver(sampler)`; one shared NON-caching `SamplerContext` sampler
  (a caching one is stateful); `createForNormal` takes the origin.
- **Banked for the next phase (owner, 2026-10-04): rivers in CityWorld's OWN terrain.** Trace them from the
  mountains: streams that gather, waterfalls where the drop is big, then on down to the sea. Cities on those
  rivers get the same riverside lots as the vanilla mode (quays, moorings, loading quays, natural banks, bridges).
  Not started; the vanilla-terrain river work (`ShorelineLot`, `dredgeBerths`, river-aware bridge polarity) is
  the part to reuse.
- Next asked for (owner): more waterside lots — moorings, docks, beach pieces where a city meets the coast.
- The owner's look. Then: settings for cell size / size range / max rise (system properties now), the other five lines (26.3's
  router names its surface function differently; 1.20.1's `WorldGenRegion` constructor differs; `createTick`
  overloads and `getUncachedNoiseBiome` may differ per line), self-test coverage, Customize for the preset.
- TerraBlender/BoP are not bridged for the inner generator (the End has `TerraBlenderBridge.initializeEnd`; the
  overworld needs the same for a `NoiseBasedChunkGenerator` stem that is not a stem). Alex's Caves mixes into
  `MultiNoiseBiomeSource`, which IS the wrapped source, so it may just work — unmeasured.
- Structures: let underground starts through (mineshafts, ancient cities, trial chambers, strongholds) and refuse
  only surface ones; the ring's blend can still shift ground under a piece from a start outside.
- Cave-biome decoration under a city is skipped (only ores run); `caveOnlyFeatures` could run there.
- World spawn is wherever vanilla puts it; a city is up to ~1,500 blocks away. `/cityfind city tp`. Consider
  spawning at the nearest city.
- A city on a river/lake fills it in (water ≤ 35% of samples). Bridges over rivers would be the nicer answer.
- `getUncachedNoiseBiome` and `getBiome` through the shifted region answer for the drawing height, not the real
  one (cave biomes only; harmless so far). `noCollision`-style checks read chunks directly and are not shifted.
- A chunk saved between NOISE and SURFACE loses its cut-column note and keeps bare stone on cut slopes.

## ▶ Resume here — Farmer's Delight, shop stock and shop trades (v5.18.0, 2026-10-02)

**Owner:** *"i added farmers delight to 1.20.1 — have a look in it see what it adds — it mentions decor and
soil types"*, then, to six proposals, *"all seems simple enough to support a REAAALY common mod — so lets do the
lot."* Master `112470d1`, `42e2599b`, `1d35d5b2` + picks on every branch. **Released as v5.18.0** (tag
`44bb0d4b`, CurseForge 9039342–9039349) with the shop work the same playtest asked for (below). Read from the jars, never a wiki:
`FarmersDelight-1.20.1-1.3.4` (his instance) and `-1.21.1-1.3.4` (Modrinth) have **identical block lists**; the
mod exists for those two lines only. **The 1.21.1 jar is in `mc1.21.1/run/mods`** — NeoForge runs Mojang names,
so a production jar loads in that dev server; the 1.20.1 one is SRG and does not (owner's playtest there).

**Everything is a pool, empty without the mod, and no caller draws odds from an empty pool** — a world without
it is built block for block as before. That rule is why `decor/feast` and `decor/stove_top` have no vanilla seed.

| Pool | What | Where it is used |
|---|---|---|
| `furniture/stove`, `cutting_board`, `cabinet`, **and `counter`** | stove, board, 11 cabinets | `Furniture.kitchen` — its cabinets ARE the counter run, so the mod alone gets real kitchens |
| `furniture/crate` | six produce crates, rice bag | warehouse / storeroom stacks, workshops |
| `decor/stove_top` | cooking pot, skillet | on the cooker, two in three (`stoveTop`; only on a sturdy top) |
| `decor/feast` | five feasts, three pies | `Furniture.dining` (one table in two; the fallback table becomes an upturned oak stair so a dish can stand on it); pies on a mall bakery counter |
| `decor/rug` | canvas rug, half tatami mat | rugs |
| `fittings/shop_sign` | 17 hanging canvas signs | `ShopFitter`: half the shops; the wall form by name (`MaterialTags.wallHangingSign`) |
| `farm/soil` | rich soil farmland | one field in three (`FarmLot.fieldSoil`); onions held on it through 40 s of ticks |
| `farm/compost`, `farm/produce` | organic compost; crates, rice bag | beside the composter; barn stalls; greengrocer flank; mall grocer display |
| `farm/bales` | straw bale, rice bale | half the haystack fields and barn loft piles |
| `farm/paddy` | rice | `FarmLot.paddyField` |

- **The paddy.** Rice (`RiceBlock`) is its own water — `getFluidState` is a water source, no waterlogging — needs
  `#minecraft:dirt` beneath (mud is in it) and at age 3 holds `rice_panicles` above with `supporting=true`. So the
  field is taken down one block: mud at `cropY - 2`, rice or water at `cropY - 1` (level with the ground round the
  field, held in by the field's own border: 120 water cells checked, all `level=0`), panicles at `cropY`. The
  three needs are read off the block, not named. It replaces half the REED fields and one WHEAT-family field in
  five — **decided from the connection key (`fieldRoll`), not the chunk's odds**, so every chunk of a field
  agrees; adding a `CropType` to the climate tables would have reshuffled every farm in every world.
- **`farmersdelight:rice_crop` never existed** (the block is `rice`): the optional entry in `farm/crops` had been
  silently dropped since the day it was written. Removed.
- **`gen_furniture_tags.py` must not be re-run in full.** It rewrites every furniture and decor tag from ONE
  mods folder, and the 26.2 instance it scans no longer holds every mod the committed files were built from (a
  run on 2026-10-02: roof pool 0, cabinets 164 from 257). Hand-classified mods go in its `STATIC_MODS` table and
  are merged with `--static-only`, which only adds. On `mc1.20.1` that script's paths are stale (`tags/block`);
  the tags there arrive by cherry-pick, which git renames into `tags/blocks/` (new files show as `UA`: `git add`).
- **Measured on 1.21.1 with the real jar** (seed 8675309, 50x50 chunks loaded at once, 40 s of ticks, exact
  counts by `scratchpad tally.py`-style palette decode): 53 stoves, 38 pots/skillets, 123 cabinets, 36 cutting
  boards, 27 feasts and pies, 627 rice + 400 panicles, 98 rich soil farmland (81 onions standing), 132 bales,
  635 crates and sacks, 3 canvas-signed shops, cabbages/onions/tomatoes in the fields, and no `populateLots
  FAILED`. It also found the one bug: a three-cell kitchen stood the cutting board on the stove (the topper's
  candidate cells included the cooker's) — fixed (`appliancesFrom`).
- **Free, via the mod's own tags and biome modifiers:** its wild crops are `#minecraft:small_flowers`, so they
  turn up in flower fields; its wild rice, sandy shrub and wild crops also generate in the wild land (its biome
  modifiers run under CityWorld's wild decoration); its compost-pile pieces come with villages when those are on.
- **The owner's first look (1.20.1, same day), three things, fixed in `cffd3cba`:** (1) *"the chopping board is
  a container — so its picking up building items — paintings and the like"*: `ContainerLoot` now gives anything
  in block tag `#cityworld:loot/food` (every pooled cutting board, and the skillet) ONE item from item tag
  `#cityworld:kitchen/food`, two in three, instead of the lot's table; the stove and cooking pot joined
  `loot/never`. Measured: 22 of 31 boards hold one food; the skillet takes nothing through its handler and stays
  empty. (2) *"the skillet handle is facing away from the front"*: `facingOffset: 180` — its handle points away
  from `facing` (18 of 18 now read `north` over a `south` stove). (3) *"whole clusters of fletchers — and drapers
  — in the same block"*: see below.
- **Shop trades are per chunk now, by position** (`StoreBuildingLot.pickShopType`). The trade used to be rolled
  once and copied across the connected building in `makeConnected` ("one building = one shop") while `ShopFitter`
  fitted a counter, keeper, name and sign in EVERY chunk. Now: the district's trades shuffled once per platmap
  (world seed ^ platmap origin), indexed by `chunkX + 2 * chunkZ`. The old `chunkOdds` roll is still drawn and
  discarded so the stream after it is unmoved. Measured on the plan (250x250 chunks): 899 store chunks, 831
  touching pairs, 1 with the same trade (across a platmap boundary, where the shuffles differ).
- **Street shops stock their trade (same day, `efcd466c`).** Owner: *"i was looking in chests around counter of
  an armourer — and just found the usual paper, paintings etc 'building' loot."* `ShopFitter`'s barrel rolled one
  `chests/shop` for all fourteen trades and `StoreBuildingLot` never overrode `defaultLoot`, so the rest of the
  building rolled BUILDING. Now `chests/shop_<trade>` x14 (`ShopType.stockTable()`), written by
  **`scripts/gen_shop_loot.py`** in the dialect of the checkout it runs in — standard, 1.20.1 (`loot_tables/`,
  hook under `name`) or 26.3 (typed entries, `modifier`). **After picking a change to that script, re-run it on
  `mc1.20.1` and `mc26.3`** (the pick carries master's standard-dialect files; 1.20.1's arrive as `UA` in
  `loot_tables/`). A store also restocks chests a room builder had already tabled
  (`PlatLot.ownLootReplacesTabled` → `ContainerLoot.restock`); a corner shop's house keeps its own. Items were
  checked against each version's vanilla item list (the `assets/minecraft/models/item` / `items` folder of the
  client-resources jar, with a control) — grepping `Items.java` for the id reads "missing" for every block item.
  Measured on 1.21.1: ten shop chunks, every container on its trade's table.
- **Not done:** its loot modifiers only target vanilla tables (CityWorld's `_extra` hooks are the seam if
  wanted); rope, safety net and rope fence are unused; baskets are not pooled (open-topped hoppers do not stack).

## ▶ Resume here — the Structures page, MCA and the museum deadlock (v5.17.0, 2026-10-01)

**Owner:** *"at the moment people have to datapack to turn them on. Would it be possible in config to have a
section that shows all available structures for the install (inc from mods) — and let them be toggled — with
current defaults ticked?"* and, on MCA, *"hold release, we'll drop mca and structures together as then they can
enable villages easier."* Both are built, self-tested on six lines, and the screen is checked on four real
clients. **Released as v5.17.0** (tag `96b0c1be`, CurseForge 9031937–9031942), together with the fix for the
museum deadlock his 1.20.1 playtest of this very feature found in 5.16.0 (below).

**The structure choice.** `CityWorldSettingsData.Structures(allow, deny)` — the 14th top-level settings group
(the top codec's cap is 16) — is two lists of structure-SET ids laid over `#cityworld:allowed`:
`allows(id, inTag) = !deny.contains(id) && (inTag || allow.contains(id))`. Differences only, never a copy of the
tag, so a world keeps following the tag for whatever it never touched. `createState` builds vanilla's structure
state from `onlyAllowed(lookup, choice)`; **a twin (Nether, End, `/cityworld`) takes its source's choice**
(`twinSource(false)` — the overworld level exists by then, levels are created overworld first), because the
Customize screen edits one settings object. One INFO line per dimension says what was read and which ids name
nothing installed. `worldgen/StructureChoices.list(registries)` is the list the screen shows: every set, its mod
(`ModList` display name), its structures, whether the tag holds it, and a realm hint.

- **The realm hint comes from biome TAGS, not from the generator's `possibleBiomes()`.** `possibleBiomes()` is
  memoised on the biome source, and the generator object on the create-world screen is the one the world then
  runs: asking it there would freeze the answer before TerraBlender's regions (and our tag pools) are final.
  `is_overworld`/`is_nether`/`is_end` on the structures' biomes is a pure question. It labels; it does not
  promise the biome exists in this world — vanilla's own filter in `createForNormal` still decides that.
- **The tag is bound on the create-world screen** (`context.worldgenLoadContext()` has tags, the same way the
  world-type list reads `#normal`): the button read "5 of 20" on a vanilla install on first try.
- **The page never returns to the screen that opened it.** `back.apply(choice)` builds a fresh Customize screen
  (`reopened`, via `settings.withStructures`), as a style change does (there, an in-place rebuild stacked a
  ghost list). Whether simply re-showing the old screen would be safe on every line was not tested; the fresh
  screen is the path already proven on all six. Cancel and Escape go back the same way with the choice the page
  was opened with.
- **Per-line drift:** 26.2/26.3 `minecraft.gui.setScreen`; 26.3 `createForNormal` takes the origin
  (`getOrigin(randomState)`, in the generator AND the self-test); 1.21.1 has no `OptionsList.addHeader` (a
  centred `StringWidget` row); 1.20.1 has no widget-holding options list at all — the page extends `Screen` and
  reuses the Customize screen's own `Rows` (made package-private), `ResourceLocation`/`location()`, Forge's
  `ModList`.
- **Measured (seed 8675309, master):** no `village_plains` within 100 chunks by default; with
  `allow: ["minecraft:villages"]` (a `run/world/datapacks` override of `world_settings/modern.json`) a
  125-piece village at chunk 1,25 — bells, beds, 11 villagers, a golem — and the log line for all three realms.
  Self-test `structures.choices` / `structures.chosen`. **`run/mods` in master and mc26.2 has carried a
  `villages-cityworld-compat` jar that tags villages**: the self-test tolerates it, but a "no village by default"
  control needs it moved out.

**MCA (Minecraft Comes Alive).** No worldgen at all; it swaps a vanilla villager for its own as the villager is
added (mixins on `ServerLevel`/`ProtoChunk.addEntity`), but only for the spawn reasons in its config, default
`natural` and `structure`. Ours were `CHUNK_GENERATION`; they are `STRUCTURE` now (`SpawnProvider.RESIDENT`,
villagers and zombie villagers; `MobSpawnType` on 1.20.1/1.21.1). Three runs with the real jar in the mc26.2 dev
server: stock 3 vanilla / 0 MCA; `"chunk_generation"` added to MCA's `allowedSpawnReasons` 6 MCA; fix with MCA's
defaults 5 MCA / 0 vanilla. **A chained command that failed early once skipped the config reset and the patch
both, and the run still printed MCA villagers** — verify the patched file and the config before believing a run.

**1.20.1 pack lock (found by the client check, fixed on `mc1.20.1` only).** Forge 1.20.1 has no STARTUP config
type, so `CityWorldPackConfig` rode on CLIENT — and every read (`WorldTypeLock.register` in the mod constructor,
the preset editors) precedes Forge's CLIENT load. `ForgeConfigSpec.get()` throws for that **only in a dev
environment**; a shipped jar gets defaults silently, so the lock never applied on 1.20.1 and the file was
`cityworld-client.toml`. `CityWorldPackConfig.load()` now opens `config/cityworld-startup.toml` itself
(night-config `CommentedFileConfig` + `SPEC.setConfig`). It was found because `runClient` on that line would not
start (the throw is unconditional in dev, so no dev client can have run on that line since the lock was
ported; its earlier client sign-off was the owner's installed jar). *A client check per line is not optional.*

**The museum deadlock (5.16.0, found 2026-10-01 evening in the owner's 1.20.1 playtest; fixed `35a52032`).**
His new world stopped at "Preparing spawn area: 63%" and he took it for slowness from having every structure on.
The log had simply stopped; `jstack` on the game (a Windows JDK's `jstack.exe` from
`C:\Users\darre\.gradle\jdks\…\bin`, run from WSL against the `javaw` PID) showed a `Worker-Main` in
`Exhibits.podium` → `ItemFrame.setRotation(int)` → `Level.updateNeighbourForOutputSignal` → `getBlockState` →
`ServerChunkCache.getChunk` (a join on the server thread), and the server thread parked in `getChunk` waiting for
that chunk. `setRotation(int)` always passes `updateNeighbours = true`; the frame's level is the real `ServerLevel`.

- **Why nothing had caught it.** `updateNeighbourForOutputSignal` first asks `hasChunkAt`, which is true only when
  the chunk's holder has a ticket at FULL level. A chunk decorating as the *neighbour ring* of another sits one
  level out and answers false — and every sweep, probe and self-test asks for chunks one after another, so each
  had decorated as a neighbour before it was asked for (measured: the probe's sweep around a museum completes on
  the unfixed code; forcing the museum's own chunks hangs). Exploring presumably does the same at the edge of
  view distance — a week of the owner's flying about on 26.3 never hung. A spawn area, a teleport, a login into
  new land or a forced chunk tickets the chunk FIRST. 1.20.1's spawn area is 23 chunks square, the likeliest
  reason it surfaced there; the vanilla code is the same on every line, and 1.21.11 hangs identically under a
  direct load (the other four were not run unfixed).
- **The fix:** AT `ItemFrame.setRotation(IZ)V` public (`m_31772_` on 1.20.1), and the podium passes `false`.
  `setItem(stack, false)` was already used everywhere; `setRotation` was the one call nobody had looked inside.
- **The check that can see this class of bug:** self-test `checkDirectLoad` puts FORCED tickets on all 100 chunks
  of a far museum district at once and requires them all to reach FULL. Two traps it paid for:
  `ServerLevel.setChunkForced` LOADS each chunk synchronously on the server thread, so with the fault present the
  check's own first call never returned and the harness hung instead of failing — use
  `getChunkSource().updateChunkForced` (tickets only); and `getChunkNow` answers null off the server thread on
  1.20.1, so the count is asked ON it, with a timeout (a deadlocked server thread never answers). A/B on the same
  seed: unfixed `0/100 … Exhibits.podium:82 <- MuseumBuildingLot.drawExhibits:164`, fixed `100/100 in 8.5 s`.
- **Gates after the fix (2026-10-01 night):** six full self-tests PASS with `directload` 100/100 (6–12.5 s),
  `--compare` agrees, and a one-off wide load on mc26.2 (BoP + the furniture mods; a temporary debug listener,
  deleted) — FORCED tickets on 40x40 chunks at once — finished 1600/1600 on MODERN (88 s) and APOCALYPSE (82 s).
  The owner's 1.20.1 world then created normally on the installed jar, with the structures he ticked.
- **The rule:** an entity built during decoration holds the REAL level. Any method on it that "notifies" —
  neighbours, comparators, sounds, `setChanged` — reaches the chunk system from a worker. Read the vanilla method
  before calling it; prefer the overload with the `false`. Signs (`markUpdated`), frames (`setItem`'s sound, now
  `setRotation`) have each cost one.

**Client checks on Vivo** (display `:2`, throwaway rsynced copies `~/dev/CityWorld-ReForged-ui*`, deleted after;
a JDK 17 now lives at `~/dev/jdk17-cityworld` there): 1.21.11, 1.20.1, 26.2 and 1.21.1 each driven with
`xdotool` — title, Create New World, World tab, World Type to CityWorld (five clicks from Default), Customize,
the Structures button, toggle, Done, create — and the created world's log read back. The window is 854x480 at
(213,120) on the 1280x720 display at `guiScale:2`. **NeoForge 26.2 shows a "Warning while loading mods" screen
about `logoFile` in dev only** (`LogoFileWarningsHandler` returns at once when `FMLEnvironment.isProduction()`);
players never see it. And a kill loop that also matched `pgrep -f <script name>` killed its own ssh shell — match
java PIDs by `/proc/<pid>/cwd`, nothing else.

## ▶ Resume here — Ed's TODOs, museums and monuments (v5.16.0, 2026-09-30 → 10-01)

**Owner:** *"check back in the old 1.8 branches upstream — Eddie's stuff — for any old comments of stuff he was
gonna add."* 580 upstream commits swept for planned-feature comments: 58 ideas, 24 never built. He picked a
batch; two playtest rounds on his 26.3 instance shaped it. What shipped, and what each cost:

- **`oddsOfMissingRoad`** (set per context since 2011, disconnected in 2012): `PlatMap.rollMissingRoads` drops up
  to two of a platmap's four INNER road stretches at the context's odds, from a stream of its own. **Only inner
  stretches**: the planner never looks at a neighbour platmap, so a shared stretch could not be decided the same
  way on both sides. Side effect the owner loves: blocks merge and buildings sprawl across them.
- **Lane lines** must be drawn AFTER the second paving of the crosswalk arms, or each chunk's end dashes vanish.
- **Atria** (`FinishedBuildingLot.cutAtrium`): the third design is the right one. A chunk of a big building is a
  4x4 room in each corner, walled at x/z = 4 and 11, with hallways between; the atrium **replaces one corner room
  exactly** — room cleared, a pillar at its corner, railing on the wall lines, the hallway is the gallery, stairs
  `CENTER`. (A 5x5 void with a cleared walkway cut across the plan: half doors, sealed rooms, a stairwell in the
  walkway, stairs up the outside of an inset building.) Railing panes get **explicit faces**: `reconnect` never
  joins across the chunk seam and grabs nearby walls. Over a basement the pool is a moss garden.
- **Split-level houses** (`joinSplitLevels`): **`clearDoorways` runs before any post-pass and treats a door's
  approach as furniture** — it took the lower wing's ceiling block (the roof) and the raised wing's floor block
  beside the shared wall. Both treads sit on the RAISED side (one in the wall, one replacing the raised floor
  block), where the headroom is; under the entry hall's main staircase (it hugs that wall in two of four
  layouts) the flight starts a cell further in and the ceiling there, which is the main stairwell, is left alone.
  Split houses take flat roofs. **A tally said the first two versions were fine; a section through a regenerated
  house showed they were not.**
- **Hill statues** (`NatureContext.placeHillStatue`): the lowland case Ed's TODO sat in is the flat edge of town.
  Now the platmap's highest natural chunk, >= street + 10, chunk range <= 8, a dozen buildable chunks in the
  platmap, two in three by a position hash (no roll: both planning passes run it).
- **`Support/Monuments`**: five designs, all EVEN-width (centred on the 7|8 seam, the middle of a chunk) and two
  deep; shared by `HillStatueLot` and `GovernmentMonumentLot`, whose pedestal went from five wide to six.
- **Museums**: the lot overrides `drawInteriorParts`, so no room populator ever ran there (the dead one is
  removed). `Support/Fossils`: four drawn skeletons, species by chunk position `(x + 2z) mod 4` so neighbouring
  halls differ — **rolled from `chunkOdds`, four halls in a row matched; neighbouring chunks' first rolls are
  correlated.** `Support/Exhibits`: podium + flat item frame, armour stand (`Armoury.armourStand` generalised),
  shelf; item tags `museum/{artifacts,relics,armour}`, durability worn to 5-40%. Entities read back from a saved
  world with `region_dump.chunk_nbt(<world>/entities, cx, cz)['Entities']`.
- **Per-branch:** prefer `Material.X` over `Blocks.X` (26.2 dropped the copper block fields; `IRON_CHAIN`,
  `GRASS_PATH` map per branch); on `mc1.20.1` new item tags live in `tags/items/` and `Armoury` keeps
  `Mob.getEquipmentSlotForItem`; `ContainerLoot` is one source everywhere, its per-version half is `compat/Loot`.
- **Method that worked:** a temporary `@EventBusSubscriber` listener under `debug/` that finds lots by class in
  the plan, generates them and saves; then `scripts/region_slice.py` or a few lines over `region_dump` to read
  them back. Deleted before every commit (`find src build/classes -path '*debug*'` must read 0).
- **Parked by the owner:** the boat (his schematics cover it), the Astral nexus rooms ("another one").

## ▶ Resume here — the camp-site API for ZARP (2026-09-29)

**Asked by the ZARP session, Sable approved:** Threadwork picks a camp site beside a vault at world spawn from
`LevelEvent.CreateSpawnPosition`, before any chunk exists. Four calls on `CityWorldAPI`: `findLot`/`findLots`
(the `/cityfind lot` match, nearest first), `findVaultEntrances`/`vaultEntrance` (the block outside the hut
door, `VaultLot.DOORSTEP_X/Z`, height from the plan), and `reserveSite` → `SiteResult`.
- **A site is a structure reservation with a floor.** `ReservedSites` folds into `isStructureReserved` (so
  `setLot`/`paveLot` refuse it: nature, no road, no CityWorld trees), its core is kept from vanilla wild
  decoration and swamp pools (`isSiteCore`), and `levelReservedSite` (after the structure pad, one-shot per
  chunk via `AbstractCachedYs.isSiteLevelled`) sets the plan to `y + 1` in the core and eases back to natural
  over the `MARGIN` ring (2 chunks, also reserved) with the pad's own taper arithmetic.
- **⚠ The plan is `y`, not `y + 1` (fixed after 5.15.2, `87d51c9f`).** 5.15.1 planned `y + 1` on a "measurement"
  from a self-test that took one off `ChunkAccess.getHeight`, which already answers the TOP BLOCK
  (`getFirstAvailable - 1`; only `Level.getHeight` answers the first air). So every pad came out one high; ZARP
  found it in a real world (asked 65, got 66). A 5.15.1/5.15.2 `cityworld_sites.json` has only `"y"` and loads as
  ground `y + 1`; new saves write `"ground"`. Threadwork passes `y - 1` below 5.15.3. **A wrong measurement fed
  into a "fix" is worse than no test: check which `getHeight` you are calling.**
- **Persisted, because it changes the plan:** `data/cityworld_sites.json` keyed by dimension, bound on
  `LevelEvent.Load` before anything plans. `reserveSite` forgets and re-plans the platmaps it touches — only
  sound before their chunks generate (documented as the contract).
- **Never costs a vault:** refused (`OVERLAPS_VAULT`) if the reservation covers a vault chunk, rolled back
  (`VAULT_MOVED`) if the re-plan changes any vault entrance in the touched platmaps.
- **Vault search skips non-vault regions without planning them** (`NatureContext.isVaultRegion(ctx, ox, oz)`):
  5 entrances out to 2,500 blocks went 90 s → 15 s on the server thread. The self-test's `checkVaultRegions`
  plans 144 APOCALYPSE platmaps in full and fails on any vault outside a region (126 lots, 0 outside).
- Proved on an APOCALYPSE world with a throwaway `CreateSpawnPosition` listener (deleted): the doorstep had the
  iron door north of it and grass under it; the site core generated 2300/2304 flat; a restart rebound the site
  from the file. Plan hashes unchanged (no site = the old plan).

## ▶ Resume here — the interchange loop (2026-09-28, `2821e80c`)

**Owner** (screenshot of an interchange whose two halls both end in buffers, one above the other): *"when two
terminating subway stations join like this, can they instead use sloped tracks to join the two tracks into a
corner bend."* A single corner cannot do it: the lower hall runs under the SAME chunk at right angles, so the
upper line has to go out past its end and come back — three chunks round the station's corner (out, across,
back), every one a bend turning the same way, so the two tracks never cross (outer-with-outer, as `rails`).
`Subway.Ramp` per chunk: the side at the upper end, the lower, the drop at the upper edge, and how many sloped
rails each arm carries — 1+2, 1+1, 2+1 = the eight blocks between the levels. **Sloped rails cannot curve**, so
the descent is on each bend's straight arms (cells 1..r from an edge; the edge cell and the centre square stay
level); the tunnel is built as a 3-D solid of interior cells over a per-column floor and lined around it, so
the stepped floor and ceiling are sealed like the rest. Sloped rails are powered over redstone (a cart climbs
back up); plain in a ruin. Planned only when the station has exactly one line each way and the three chunks
are not a road crossing (roundabout centres dig through the band), a bunker/vault, or under-roofed ground —
they are always inside the station's own platmap, where only that station's own links run. Self-test: 90 loop
chunks (30 loops) on the fixed seed, every side answered (a ramp side is answered by any level), rails read
back; `region_slice.py` sections showed each step of the descent and the lower hall's buffers gone.

## ▶ Resume here — mall lighting and walls, dead lights, aquarium fish (2026-09-28)

**Owner:** *"new ones looking good, nearly there — parking works, wings work, pet shop fixed, stairs OSHA approved.
The corridor between wings is a little dark, as are some shops: the top floor is OK but others have no ceiling
lights; some show through where a wall is, but not reliably."* Cause, exactly that pattern: a floor's ceiling
lights were set into the slab above, and the NEXT floor's floor pass redraws that slab later, so every floor but
the top had its lights paved over — except under walls, which the upper floor does not repave. **Fix:
`Wing.lighting`, drawn last** — walkways, shops, anchors and links; flush sea lanterns in the roof on the top
floor, lanterns hung under the slab below that. **`Wing.walls`, after it** (entities last): each shop's goods in
item frames at eye height (`Mall.GOODS`, per kind, vanilla items from 1.20.1 on) along both side walls and the
back wall, every other cell a SHELF of its stock where the version has one (`WallDecor.shelf`: the
`#cityworld:furniture/shelf` pool, one wood per shop, filled now from the shop's own table through
`ContainerLoot.assignTableAt` — a vanilla shelf is a plain container, so its items show); the art shop hangs
1x1 paintings; the link corridors and anchor walls get paintings too. `Support/WallDecor` holds frame, painting and
shelf (entities constructed directly and added through the region, the Armoury/Furniture rule).

**His follow-ups, same day:** *"a lot of them broken in apocalypse — the lighting WAS good for zombie spawns"*:
in a ruined world three in four fittings are dead (a dead copper bulb in the roof; a bare chain or nothing
where a lantern hung) and half the atrium's lanterns are gone. *"Fish in the fishtanks?"*:
`SpawnProvider.spawnAquariumFish` — always placed (does not roll the animal chance), pattern from the normal
finalize-spawn, and marked from-a-bucket (`Bucketable.setFromBucket`, set in `placeEntity` behind a thread-local
flag) so they never despawn. Self-test readback now counts hung lanterns, frames, paintings, fish and shelves.

**Then:** *"can leather armour take trims? … the latest fashions — jeweller needs rare diamonds."* Leather in the
fashion/department frames is dressed by `Support/Fashion` (a dye from ten colours, a trim from sixteen patterns ×
ten materials); the chests' leather comes from 16 pre-dressed variants in `gen_mall_tables.py`, which now takes a
dialect per line — `1.20` (set_nbt `{Trim:{…},display:{color:n}}`), `1.21.1` (set_components, `dyed_color`
`{"rgb":n}`), `1.21.5` (1.21.11/26.1/26.2: `dyed_color` a plain int — proved: the `{"rgb"}` form makes the
server log "Couldn't parse data file 'cityworld:chests/mall_fashion'"), `26.3`. Jeweller: a second pool, one or
two diamonds in ~1 case in 10, and a diamond block among the display pieces (~1 in 12).
**1.20.1 found in passing:** PaintingVariant sizes are PIXELS there (kebab is 16×16), blocks from 1.21 — the
"1×1 only" filter asked for 1, so that line never hung a painting, in malls or building interiors (fixed on the
branch only: `== 16`). Found by reading a probe's saved entities (672 frames, 0 paintings).

## ▶ Resume here — bigger malls in wings, the first mall playtest, and API for ZARP (2026-09-27 night)

**Owner, on finding his first mall:** *"love it — just a few extras on top of making them bigger."* Everything below
is on master and all five branches; unreleased; he tests in the morning.

**Bigger, and not rectangles (`Mall.Wing`).** A mall is now one main wing (5–8 chunks long, 3 wide) plus up to two
arms (2–4 chunks) joined to its flanks: bar, L, T, U, Z or cross (`shapeSpec`), anywhere in plat 1..8 of its
platmap, over the platmap's own roads if need be (their stubs dead-end at the walls) but never over a building,
a roundabout or a reservation (`fits`). Each wing is the old mall geometry in its own coordinates, with two
additions: an OPEN end (no apron, no anchor, walkways and atrium run to the edge; wall only across the shop bands)
and per-side aprons (a flank an arm joins has none, so the walls stand back to back). The main wing cuts a
**link** through its shop band and wall on every floor, as wide as the arm's walkways + atrium (`Wing.links`), so
the ground floor runs through and the balconies bridge across; shop units partition round the links and the
ground-floor entrance corridor (which moves off any flank a link uses). Each wing clips its drawing to its own
rectangle (`Canvas.in`). Lifts, escalators and the fountain only where a wing's atrium is long enough for them
(12/14/16). Car parks: wild levellable lots touching the building, then touching those, kept only where the chain
reaches a road. `Mall.sites()` now counts shapes; the probe showed a T (5-long main, 2-long arm) at 83,91.

**His playtest list, all done:** dropped kerbs (`RoadLot.dropKerbs`: a road's pavement strip facing a
`ParkingLot` is lowered to road level; `RoadLot.cityPavement` is the surface both use now, so the car park matches
the road); the pet-shop tanks leaked (glass above and below only — now a sealed 4×3 glass box, and never across a
chunk edge, where the water could run before the other half's glass exists); panes not joining (a chunk-edge pane
is placed before its neighbour exists; the mall now reconnects one row into each neighbour, `reconnect(-1, 17)`);
lanterns not on their chains (placed standing: `Canvas.hanging` → `setHangingLantern`); escalators ("OSHA would not
approve"): the handrail is two bars high at each step so consecutive steps' bars share a height and join, a
two-cell landing at the top (and the bottom of the free-standing upper flight) railed on its open side and end, and
the balcony gap sits at the landing. The fountain now waits for the lifts and escalators to claim their cells and
takes the free spot nearest the middle, sized to the gap between the escalators (a 12-wide atrium had none).

**API for the ZARP pack (Threadwork's zone music).** `LotInfo` gains `streetLevel` and `subway`;
`CityWorldAPI.streetLevel(level)`, `isSubway(level, pos)` and `subwayAt(level, pos)` → `SubwayInfo` (station,
east-west, north-south, both floor heights, `height`, and `contains(y)` for "is this height inside a tunnel").
`MallLot` keeps its class name — ZARP keys a music zone on it.

## ▶ Resume here — shopping malls (2026-09-27)

**The owner's ask:** *"a new multi chunk lot, rare, big, on the edge or outside cities, like real malls. Shops from
1 chunk to many, different themes, around an open atrium with walkways, seating, flowers, fountains and
sculptures; balconies over the atrium; elevators between several levels; each shop a random name and type with
loot tables and furnishing to match — music, flowers, fashion, hardware, food, food kiosks and more. Outside,
plenty of parking the road connects to."*

**Files.** `Plats/Urban/Mall` (the plan, the placer and all the drawing), `MallLot` (a building chunk),
`ParkingLot` (a car-park chunk); hooks at the top of `NeighborhoodContext`, `FarmContext` and `OutlandContext`
`populateMap`; `scripts/gen_mall_tables.py` (19 tables × 3 dialects); self-test `checkMalls`.

**Where (the planning rule).** Regions of 4×4 platmaps; each nominates ONE platmap from macro-noise dice
(`Mall.nominated`); that platmap builds a mall only if it is one of the three edge-of-town contexts, modern-family,
`shops.malls` on, a 75% roll on its own dice, and the ring-road block (plat 3..6 both ways) is empty, flat
(`PlatMap.isBuildableLots`, the schematic footprint test made public), unreserved, and has road on at least two
sides. Spacing without ever looking at a neighbour platmap. The building takes 4×3 or 4×4 of that block; the rest
of it and every empty buildable lot across the ring road become `ParkingLot`s.

**How it draws.** One `Mall` object per mall, shared by all its lots. Everything is laid out in mall coordinates
(`a` along the long axis, `c` across) and drawn through `Mall.Canvas`, which maps to world columns and clips to
the chunk being decorated — so each chunk runs the whole drawing and keeps its slice (the hospital's
world-coordinate mask idea, generalised). Across: apron 2 | shops (11 or 15 deep) | walkway 4 | atrium (10 or 18)
| walkway | shops | apron. Along: anchor store (11/13) | units round the atrium | anchor. Floors 2–3, 6 high;
upper floors leave the atrium open to a raised glass skylight, walkways become balconies railed in glass panes.
Ground-floor entrance corridors cut both long sides at the middle; each anchor has its own outside entrance and
stairs between its floors. **The atrium is laid out on a reservation grid in the constructor** (lifts, escalators,
fountain, kiosks first; then sculptures, planters with azalea trees and benches only where still free) — without
it the first draft put planters on the escalators.

**Units.** Each floor/side is cut into units 5–15 wide with one-block walls (`partition`); each gets a `Kind`
(music, florist, fashion, hardware, grocer, bakery, cafe, books, toys, pets, jeweller, electronics, sports,
pharmacy, furniture, gifts, art; anchors are department/grocer/furniture; kiosks sell food), a name from the kind's
nouns/adjectives or a surname (`shopName`), a fascia in the kind's colour with the name on wall signs, and
`fit`: side shelving, a counter across the back with the till, stock chest and barrels against the back wall,
display islands (or the kind's special — cafe tables, clothes rails, fish tanks, a furniture showroom from the
furniture pools). **Loot by position:** `PlatLot.lootTableAt(x, y, z)` (default `ownLootTable()`) is new;
`ContainerLoot.apply` resolves it per container (memoised per id within a chunk), and `MallLot` answers the table
of the unit/anchor/kiosk the container stands in: `cityworld:chests/mall_<kind>`, each ending in its `_extra`
hook. Containers are placed bare and take their table in that pass.

**Lifts:** a 4×4 glass tower at two opposite atrium corners, quartz back, iron core, a ladder right inside the
door on every floor with an iron threshold, a gap in the balcony rail (vanilla has no lift car). **Escalators:**
two-wide stair flights in the atrium beside the long balconies (ground→1st on one side; 1st→2nd on the other when
there is a third floor), a handrail on the open side, rail gaps where they land.

**Car parks:** asphalt at road level, two bay rows with painted lines round a yellow-dashed aisle, lamp posts,
verges only on sides that are not road/mall/car park (so roads run straight in), cars (2×4 body, glass cabin,
dark wheels; rusted and broken in APOCALYPSE), a customer-parking sign.

**Settings:** `shops.malls` (default true; a Customize toggle "Malls"; drawn only on MODERN/APOCALYPSE). `mall` is
a default announced landmark.

## ▶ Resume here — the subway, and the vault by depth (2026-09-26, owner out for the afternoon)

**UNRELEASED — on master and all five branches (pushed; CI run 36235322156 green on every job), deployed to the fleet as the branch shas (`DEPLOYED-7ffcbf51` on 1.21.11, `ac6d9e65` on his `1.20.1  Forge`), self-tested on every line, not playtested.** Two things built while he was out: the vault
worsening floor by floor (the ZARP heads-up from the 25th), and a commenter's idea he relayed — *"a station
is each city clump, steps zigzagging down to either side of a 2 track subway with platform either side, and
tunnel and tracks like the road tunnels to another station."* Vault first (small, one file plus data), then
the subway (`Support/Subway`, `Plats/Urban/SubwayStationLot`, a settings group, hooks in four places).

### The vault, floor by floor (`VaultLot`, commit `1769938c`)

`generateLevel` now takes its floor index (0 = the entry level with the lobby, 3 = the bottom) and everything
that worsens keys off it: **lights** (`lightAt`: 0/2/4/7 in ten dead — a dark `COPPER_BULB`, or from the
second floor down half of those smashed to bare ceiling), **corridor lanterns** missing from their chains at
the same rate, **wear** (`wear`: 4/6/8/9 in ten of the wear points, more points per floor, and the deeper
cases — gravelled floor, cracked/mossy wall, standing water, web-and-moss — only exist from the first floor
down), **spawners** (`haunt`: 0/20/40/60% of rooms, zombies with skeletons joining on floor 3, in the open on a
free floor cell, gated on `spawnersInBunkers`), and **loot** the other way: `putLoot(..., depth)` →
`setChest(..., lootTier)` → `LootProvider.setLoot(..., tier)` → `keyFor(loc, tier)` =
`cityworld:chests/<name>_floor<k>`. `PlatLot.lootTierAt(y)` (VaultLot and RoadThroughVaultLot answer the band)
lets `ContainerLoot`'s end-of-lot pass tier the pooled furniture too, and `Armoury.ammoShelf` takes the tier.
**Data:** `scripts/gen_vault_floor_tables.py <dir> <key> <dialect>` writes 18 tables — `vault_floor<k>`
(the bonus: iron/gold one down, diamonds two down, netherite scrap/notch apple/totem at the bottom, ending in
the `vault_floor<k>_extra` hook ZARP asked for) and `vault_<room>_floor<k>` = [100% `vault_<room>`] +
[100% `vault_floor<k>`], which is how one chest id composes two tables. Dialects: `legacy` (1.20.1 through
26.2) and `26.3`; key `value` or `name`. Run it on every branch after the cherry-pick rather than picking the
JSON. `add_loot_extras.py` skips `_floor` names.

### The subway (`Support/Subway`, `SubwayStationLot`) — how it is plannable

The whole design is two rules, both there so that **planning a platmap never looks at another platmap**
(that is planning inside planning, the stall's cousin):

1. **The station is a lot**, claimed first in `UrbanContext.populateMap` (`Subway.placeStation`): a chunk in
   plat 1..8 both ways, empty after the roads, beside a road; its own dice (`Odds(origin hash)`) so every other
   roll in the platmap is what it was; recorded as `platmap.subwayStation`. Every `UrbanContext` platmap
   gets one — highrise, midrise, lowrise, municipal, construction, industrial, park. Neighborhoods (rural)
   do not. That is what "a station per city clump" became: the network's extent IS the clump.
2. **Every tunnel chunk is a pure function of two stations** (`Subway.at`): station A in P links to station B
   in P+East along A's row to P's last column, a jog along that column to B's row, then along B's row into B.
   Same to P+South on the other axis. A chunk asks only where its platmap's station is and where the four
   neighbours' are (`stationNear` → `getPlatMap` — allowed at DRAW time, never at plan time; `blocksMines`,
   which runs at terrain time, deliberately asks nothing and just keeps the band clear under every city chunk).

**Two levels, so lines never junction:** east-west on the upper level (floor `streetLevel - 24` = 39), north-south
eight lower (31). A station always has an east-west hall (both ends bricked with buffer stops if no link that
way) and a north-south hall too when a N/S link exists — an interchange, with two more switchback stairs. The
depths were chosen so the rises are multiples of four: 24 to the ticket hall = six stair pairs, 8 between halls
= two. Cisterns bottom at 48, basements at 51, sewers 56–62; the upper box is 39–45.

**Geometry (all in `Subway`):** a tunnel is the 6×6 centre plus an arm to each open side, walled/floored/roofed
one block out (`tunnel`), so straight, bend and junction are one shape; tracks at 6 and 9; a bend pairs
outer-with-outer so the two curves never cross (`rails`, the comment has the derivation); powered rail over a
redstone block every eighth block; lights on the crown every four; a brick ring every four. A hall (`hall`):
platforms 1..5 and 10..14 a block above the bed at 6..9, yellow edge, white tile walls with the station's
line-colour stripe, pillars between the tracks, lit, benches, a lost-property chest. The chunk either side of
the station along a line is drawn as hall too (`ewPlatform`) so the platform is 48 long. The stairs (`zigzag`):
a 4×4 shaft, two 2-wide lanes, landing–step–step–landing and back, four of rise per pair, with the first
flight rising in the open off the platform (walls start at the hall ceiling) — surface stairs in the NW and SE
corners, interchange stairs NE/SW, each arriving on the lower hall's platform through a side door.

**Settings:** `Features` is at the 16-field codec cap, so a new group `subways { enabled, spawners }`
(`CityWorldSettingsData.Subways`); `includeSubways` is forced false for every style but MODERN/APOCALYPSE in
`validateSettingsAgainstWorldStyle`, so it locks (greys) there; `applyEndRealm` turns it off; the Nether twin
plans the stations (same plan) but `drawsIn` requires `Environment.NORMAL`, so it gets the ticket halls as
ruins and nothing below. `ShapeProvider.supportsSubways()`: Normal true; Floating, Flooded, Maze, TheEnd false.
`subway` is a landmark kind (default-off announce list).

**Self-test** `checkSubways`: the plan over the 300-chunk square (stations, interchanges, tunnel pieces, and a
mask-consistency check — every open side must be answered by the chunk it faces on the same level, which is
the arithmetic of `at` proving itself), then a station chunk and a plain straight generated and read back
(rails, stairs, lights). **All six lines PASS** (1.21.11 and 26.1/26.3/1.21.1 158 checks, 26.2 181, 1.20.1
148; `--compare` identical on all three styles): a fresh generator plans **264 stations** in the square on
every version; the live sweep reads 230 on 1.21.11 and 26.2 and 248 on the other four — the two with
structure test packs in `run/mods` (`villages-cityworld-compat`, `desertpyramid`, `beardoptin`) reserve
chunks, and a platmap whose every road-side interior chunk is reserved gets no station. Station chunk
`-149,-106`: 24 rails, 112 stair blocks, 30 lights; straight `-150,-146`: 32 rails. **Pictures** (the
`scripts/region_slice.py` sections, seed 8675309): the switchback shaft with every landing and step from
y 42 to 65; the E-W hall (platform 1..5 / edge / bed 6..9 / edge / platform, pillars at along 2/7/12,
stripe at floor+3); the lower hall with buffer stops at its closed end; and at chunk column -151 two jog
columns turning east into their target rows with the two curves at rows 6 and 9 as derived.

**First playtest (evening):** *"the mechanism, joining up and everything, is great."* Asked for and done:
panes joined (`reconnect` over the hall and the rims — panes and bars only join when told), the name signs
outside as well as inside (the hall is inset one from the chunk edge now, so the outside sign has a cell),
longer flights (`zigzag(..., flight)`: four steps a run, a 6-long shaft, three pairs; the interchange keeps
two), and the tunnels restyled as the road tunnels' arch (`lo(dy)`: full width three high, a step in, the
crown), a block taller (`HEIGHT` 6), white concrete for the sandstone, and end rods laid end to end along
each wall at head height as a glowing conduit (`rods`; `Material.withFacing` sets the six-way FACING). The
booth moved to the hall's north-east corner: centred, it sat on both stair rims.

**Long links and loops (2026-09-27, the owner's next ask: "longer links and loops between city clusters").**
A station now links to the FIRST station along its row/column within `REACH` platmaps (6, i.e. up to 60
chunks; `-Dcityworld.subway.reach`), not only the next-door one. Still a pure function: a chunk in a platmap
with no station asks for the first station each way (`firstStation`) and lies on the line if `linkMask` says
so — the same row / jog-in-the-column-before-B's-platmap / B's-row route as before, generalised past one
platmap. Consecutive stations are symmetric by construction (A's first east is B iff B's first west is A).
**`linkOk`** gates every link on its route (memoised, filled outside the map): each chunk's planned min
terrain must stay `HEIGHT + 4` over the level's floor (so the roof never breaks out under a valley, river,
sea or a road bridge), and none may be a bunker or vault lot. Loops fall out of the grid: wherever clusters
connect both along rows and columns. Self-test: tunnel pieces 2,309 → 7,692, **3,963 of them in
station-less platmaps**, interchanges 148 → 216, mismatches 0; `run/cityworld-subway-map.txt` is the
network as characters (S station, # east-west, | north-south, + both).

### Traps met this afternoon

- The first stair version cut the platform under the whole 4×4, leaving a 1-deep pit round the first flight;
  the air fill starts at the bottom STAND now, not below it.
- Buffer stops placed before the rails were overwritten by them; rails, then stubs cleared, then buffers.
- A station's `Piece` is only trusted if the lot at the recorded cell still IS a `SubwayStationLot` — nothing
  replaces it today, but a hall with no stairs is the failure that would follow if something did.

## ▶ Resume here — the owner's next four mods (2026-09-24 evening): Alex's Caves, Pam's, Battle Towers, Dungeon Crawl

**RELEASED as v5.14.0 (2026-09-25 evening).** Tag `v5.14.0` = master bump `1513c89c`; branch bumps
`3bf8569f` (1.20.1), `420d7020` (1.21.1), `ab541b78` (26.1), `cafeb36a` (26.2), `24d4d190` (26.3). GitHub
release with six jars; CurseForge files **8974359–8974364** (1.20.1 → 26.3 in order, loader line
`1.20.1 = 9990, Forge = 7498, Java 17`, the rest NeoForge 10150); Modrinth `XouovttV gH5dPP55 RE5TKg5L
QFtsFBcV SS1UebU3 SDDtTAEJ`. Gates: six self-tests PASS at the pre-bump heads (141–175 checks),
`--compare` agrees, CI run 36176398954 green on every bump head, halt/exit scan 0 on all six (detector
proved on a synthetic positive: 2 hits; ⚠ the 26.1 worktree's `cityworld-5.8.0+mc26.1.2.jar` is dated
Sep 18 — rebuilt after the fix — so it is NOT a control either; only a jar built from the 5.8.0 tag
would be). Fleet `DEPLOYED-v5.14.0` on all 12 (26.2.test on the morning after, once his game was closed).
Owner's verdict on the caverns in 26.2.test: *"amazing — just the right shapes."* ZARP told.

**Where it was.** Master `1dc14234` (code) + `057a9503` (docs); branch heads `533fc1a4` (1.20.1),
`28052687` (1.21.1), `3cb4c1f3` (26.1), `a38785ef` (26.2), `2eeb0d65` (26.3), all pushed. Gates: six
self-tests PASS (141–174 checks, 0 failures; `orchard.lotsWithCherry` 6–7 of 8 temperate orchards on
every version, 527–682 cherry logs; `biome.caveFeatures` unchanged at 12 on the lines without sulfur,
16 on 26.3 where the wider read adds `rooted_sulfur_spring` and `sulfur_pool` to the sulfur set),
`--compare` agrees on all three styles, CI run 36063649182 green on every branch head. Deployed to the
owner's `1.20.1  Forge` instance as `DEPLOYED-533fc1a4` (jar was not locked, so his game was closed).
**Unreleased** — it waits on
his playtest, because none of the four mods can load in the named dev runtime (SRG mixins, same as
Cataclysm), so what the self-test proves is the MECHANISM on vanilla content and what only he can see is
the look: an Alex's cave in galena, a Battle Tower seated, a Pam orchard with fruit.

**What he added and why** (his words: *"battle towers, dungeon crawl, to see how they work with new
structure detection. And also Alexes caves to add to caves list. and pams harvest so we can add crops and
trees"*). Everything below was read out of the jars with `unzip`/`javap`, not guessed from wikis.

### Structures: Battle Towers (`ba_bt` 3.0.0-beta3.2.1) and Dungeon Crawl (2.3.15)

Both are ordinary vanilla structure sets, so the forecast sees them the moment they are allowed — and
**nothing is placed unless its set is in `#cityworld:allowed`**, which is why a mod that "does not
generate in CityWorld" is a one-line tag question before it is anything else. The shipped tag now carries
every set the owner has installed, all `"required": false`: Cataclysm's eleven (so the hand-built
`cataclysm-cityworld-compat-1.0.jar` from the 21st is redundant — it can stay, duplicates are harmless),
Dungeon Crawl's one, Battle Towers' three, and twelve of Alex's Caves' fourteen (below).

| | placement | step | terrain | verdict |
|---|---|---|---|---|
| `ba_bt:land_tower` | `ba_bt:tower_structure_placement` extends `RandomSpreadStructurePlacement` (spacing 24/20, avoids villages/outposts/mansions… none of which we place) | surface | `getBaseHeight(WORLD_SURFACE_WG)` at its centre, adaptation absent | **beard**, clearance 3 (`structure_fit`) |
| `ba_bt:ocean_tower` | same class (44/36) | surface | in water | neither (the pad never lowers below the waterline anyway) |
| `ba_bt:core_tower` | same class (36/24), `locate_offset y -60` | underground | buried | neither, not reserved |
| `dungeoncrawl:dungeon` | random_spread 32/12 | underground, `terrain_adaptation: none` | its own entrance stair reaches the surface | neither, not reserved |

The forecast already handles the custom placement (a `RandomSpreadStructurePlacement` subclass takes the
per-cell candidate path; anything else falls back to the flat scan). The land tower's beard is the one
declaration made without seeing it: it stands on raw terrain with no adaptation, exactly the case the
pad exists for. **If he photographs it floating or buried, the fix is in `structure_fit.json`, not code.**

### Alex's Caves (2.0.2) — five biomes in the cave pool, and what the pool had to learn

**How the mod places itself, and why none of it happens in a CityWorld world.** Its biomes reach the
overworld through ONE mixin, `MultiNoiseBiomeSourceMixin` on `getNoiseBiome` (`ACBiomeRarity` Voronoi
cells + per-biome `BiomeGenerationNoiseCondition`: overworld only, depth `0.15..1.5`, i.e. the whole
underground column from ~20 blocks below the surface to bedrock). CityWorld's biome source is not a
`MultiNoiseBiomeSource`, so Alex's biomes exist nowhere in it — until `#cityworld:cave_pool` emits them.
That was the plan since wave A ("Alex's Caves is then one cave_pool line"), and it turned out to be one
line plus three things the pool had never needed:

1. **Its cave SHAPES are structures, not carvers.** `ferrocave`, `dino_bowl`, `forlorn_canyon`,
   `cake_cave`, `ocean_trench` are `raw_generation`-step structures (`AbstractCaveGenerationStructure`),
   gated on the biome at their origin — ferrocave at `y 20 + rand(40)`, dino bowl `y -1`, forlorn canyon
   `y -10`, cake cave `y -48` — then sized by `biomeContinuesInDirectionFor` in six directions. So the
   patch band must contain those origins and reach bedrock: **`-64..40`** for all five, the 40 chosen so
   a carve can never break into the cisterns (y 49) or sewers (57–62). Cells are bigger (160–224) and
   rarer (1–2%) than the vanilla types: the caves themselves are 100–200 blocks across. Toxic caves has
   no carver of its own (vanilla carvers + acid lakes), so it gets CityWorld's caves in radrock.
2. **Its rock is the whole column, not a lining.** `ACSurfaceRules` replaces EVERY stone in the biome —
   galena (with energized bands), limestone, radrock, guanostone/coprolith, chocolate/frosted chocolate —
   and its ores and features then target THAT rock (galena iron ore replaces galena, the ferrocave carves
   through it). Sulfur's lining rule was the wrong model, hence `CaveRegions.SOLID_ROCK`: for those five
   the paint pass skips the "touches cave air" test and paints the band solid.
3. **Its look lives in every decoration step.** Acid lakes in LAKES, magnetic ruins in
   UNDERGROUND_STRUCTURES, ice-cream scoops and the subterranodon roost in SURFACE_STRUCTURES, lollipops,
   thornwood trees and the caveman house in **STRONGHOLDS**, magnetic nodes and acid vents in
   FLUID_SPRINGS, sulfur stacks and the nuclear siren in TOP_LAYER_MODIFICATION. On the three steps the
   cave pass used to read, magnetic caves would have kept one feature (tesla bulb) and toxic caves one
   (underweed). `CAVE_POOL_STEPS` is now every step but ORES (the ore pass already runs the bottom biome's
   ores, and a band that reaches bedrock IS the bottom biome). Safe for the same reason as before: only
   features NO surface biome can place survive the filter, every survivor is biome-checked at its
   position, and the self-test's "surface feature reached the cave-only set" guard still stands. The
   Nether/End own-biome pass keeps its two steps — that was tuned by playtest and springs would flood
   the ruined city.

**Left out on purpose:** `abyssal_chasm` — a sea-floor biome (continentalness −0.95..−0.65) whose
`ocean_trench` carves down from the sea bed; under dry land that is a pit open to the sky. With it, its
two sets (`abyssal_ruins`, `ocean_trench`) stay out of the allow-list. `underground_cabin` (any overworld
biome, spacing 10) IS allowed: a small cabin in a cave pocket, not reserved; if it turns up inside a
sewer that is a tag line to remove.

**Not verifiable here.** Everything above is bytecode-read. The ferrocave's carve against our band, the
solid galena, the strongholds-step features: his playtest. Ask for F3 (biome line) and a screenshot from
inside the cave.

### Pam's HarvestCraft 2 (crops 1.0.3, trees 1.0.2)

- **Crops** are `pamhc2crops:pam<name>crop`, plain `CropBlock`s with `age 0..7`; thirty field crops are
  in `#cityworld:farm/crops` (`required: false`). The field code needed nothing: one draw per field,
  farmland under, the levelled setter finds the age property. Not the gardens (`aridgarden` etc., wild
  bushes) and not the water/tropical oddities.
- **Trees** are the real addition. Pam's fifty are `pamhc2trees:<fruit>` configured features of type
  `minecraft:tree` (vanilla trunk placer + its own fruit foliage placer, oak logs — so a log tally does
  NOT identify a Pam tree; note their id `pamhc2trees:gauva`). New seam: **`#cityworld:orchard/{temperate,
  cold,dry,tropical}`** on the configured-feature registry, resolved in `FarmLot.plantFruitOrchard` and
  grown through `ConfiguredFeature.place` on the live level — the Nether huge-fungus idiom
  (`CoverProvider_Nether.hugeTree`), which is the only way a modded tree's placers run. Climate comes from
  the orchard's `CropType` (`orchardPoolFor`: OAK/BIRCH → temperate, PINE → cold, ACACIA → dry,
  JUNGLE/SWAMP → tropical), so the MODERN palettes' choice of orchard already picks the pool. Two orchards
  in three draw from a non-empty pool; the roll is not made when the pool is empty, so a world with no
  tagged tree generates block for block as before. **Vanilla's `minecraft:cherry` is in the temperate
  pool** — partly because cherry orchards look right, mostly so the self-test can prove the path on every
  version without a mod: `checkOrchards` hunts eight temperate orchards and fails if the pool holds cherry
  and none grew one ((1/3)^6 to be wrong).

### Same evening, from the ZARP session (the LegendQuest ZARP pack, 26.2, on 5.13.0)

Two asks built, one noted. **`worldCreation.lockCustomize`** (startup config, default false): with a
preset lock, register NO preset editor for the locked preset — vanilla shows no Customize button for a
preset without one, and since Customize is what bakes an inline settings copy, a world made without it
carries the preset's `world_settings` entry by reference, so a pack that replaces that entry
(Threadwork's TOP built-in datapack replacing `cityworld:apocalypse`) is authoritative. **`_extra`
hooks on every chest table**: `scripts/add_loot_extras.py <dir> <key>` gave the thirteen hook-less
tables (warehouse first among them — ZARP seeds quest parts there) an empty companion at weight 15,
idempotent, parametrised because 1.20.1 keeps `loot_tables/` and the `name` key. **Heads-up, not built:**
the owner wants the vault to worsen floor by floor (loot, spawners, broken lights by depth) — a
lot-level depth gradient in the vault generator; if built, expose a per-floor loot hook
(`vault_<room>_extra_<depth>` or a depth-indexed name) for Threadwork to fill.

### The morning after (2026-09-25): all vanilla structures for the playtest, loot everywhere, the armoury

**Playtest pack.** `scripts/gen_allow_structures_pack.py forge 15 <jar>` writes a lowcode datapack jar
admitting all fifteen vanilla surface/underground sets to `#cityworld:allowed`; one is installed in the
owner's `1.20.1  Forge` instance as `allstructures-cityworld-test-1.0.jar` so he can watch the forecast,
reservation and pad handle each of vanilla's own structures. Not for shipping (CityWorld builds its own
villages and mines), and NOT a `structure_fit` carrier: on 1.20.1 a second pack's structure_fit replaces
the shipped one whole. Villages and outposts beard themselves (`beard_thin`); mansions, monuments and the
scattered features self-level; mineshafts and trail ruins are underground and unreserved.

**`ContainerLoot`** (Support): the end-of-lot pass from `PlatLot.generateBlocks`, after everything else,
over `ChunkAccess.getBlockEntitiesPos()` of the chunk being decorated. Three tiers, read from what the
mods actually are (`javap`): Macaw's `StorageTileEntity extends RandomizableContainerBlockEntity` → a
deferred table like a chest; vanilla shelves and chiseled bookshelves are plain `Container`s → filled now
by `LootTable.fill`; Fantasy's Furniture is an apexcore `InventoryBlockEntity` that is neither — it holds
a NeoForge `ItemStacksResourceHandler` and exposes it only through `Capabilities.Item.BLOCK` — so
`fillViaCapability` rolls the table and inserts through the transfer API (21.11/26.x), `IItemHandler`
on 1.21.1, `ForgeCapabilities.ITEM_HANDLER` on 1.20.1: **the one loader-specific method, adapt it per
branch**. `PlatLot.defaultLoot()` = BUILDING; overrides FarmLot→FARMWORKS, IndustrialBuildingLot and
StorageLot→WAREHOUSE, HospitalLot→HOSPITAL, CornerShopLot→SHOP, VaultLot→VAULT_QUARTERS. Guards:
`#cityworld:loot/never` (machines), a `*furniture_station` id, anything already holding items or a table.
Self-test line `loot.containers` counts each path; on a run with no furniture mods only `deferred` moves.

**Armoury** (`Support/Armoury`, from `VaultLot.armoury`, room type 7): item frames with weapons from item
tag `#cityworld:armoury/weapons` on whichever wall backs them (`isWallBacking`, the sconce rule), armour
stands (`ArmorStand` built directly, `getEquipmentSlotForItem` picks the slot so a mod's helmet lands on
the head, `slot.isArmor()` filters the rest) along the side wall, barrels + a pooled shelf over each on the
far wall rolling `chests/vault_ammo` (`ContainerLoot.assignAt` for the shelf, a new `LootLocation.VAULT_AMMO`).
Item tags live in `tags/item/` (1.21+) — `tags/items/` on 1.20.1, like `blocks/` and `loot_tables/`.

### Playtest round 2 (2026-09-25 late morning): what he saw, and the two things it asked for

**Owner's report on the 1.20.1 instance:** Alex's Caves all appearing and working (the dino cave carves
its own, the cake cave covers well; the donut arch and friends sometimes lack room, which is fine);
Battle Towers great; every vanilla structure from the playtest pack worked; Pam's crops in the fields
and its trees in the orchards. **The one misbehaviour: Dungeon Crawl placed wherever it liked** —
screenshots `2026-09-25_11.28.02/11.28.08/11.35.47.png`: its brick entrance tower up through a highrise
and out of a roof. Cause: its set is `underground_structures`, and both reservation paths keep only
surface-step sets (rightly — reserving for every ancient city would punch meadows through cities).
Fix: `structure_fit` gains **`reserve: true`**, `reachesTheSurface` honours it, and on the forecast path
`CityWorldChunkGenerator.surfacesAt(start, chunk)` reserves only the chunks (plus a one-chunk ring)
touched by a piece whose box top reaches the raw ground (`shapeProvider.findBlockY`) — the doorstep,
not the dungeon. Shipped for `dungeoncrawl:dungeon`; the 1.20.1 hand-rolled fit loader mirrors the
field. **If any other buried-with-an-entrance mod turns up, it is a data line.**

**Large caverns** (`largeCaverns`, Terrain's sixteenth and last codec field): his ask was *"another cave
noise layer — large rare caverns in the deepslate layer to just above it, crossing the boundary, so mods
like Alex's Caves can get to work, as well as big vanilla lush caverns; not just a big blob though —
shelves and texture inside."* `ShapeProvider_Normal.inCavern`: a 2D region noise (1/400 blocks,
threshold 0.60, smoothstepped over 0.12) says WHERE, a 3D room noise (1/60, 1/30 vertical) says the
room, a 1/11 texture noise at 0.22 roughens it, a vertical envelope fades the room out over the top and
bottom 14 blocks of the y -52..26 band so every cavern closes, and the SHELVES are the threshold
itself: `+ 0.14 * (y mod 6)/6`, a sawtooth that steps the wall in through each six-block band and snaps
it out again — terraces with a vertical face. Overworld only (the Nether keeps its own cheese). Seeds
909/919/929 off the world seed, so nothing existing resamples. Tunable live: `-Dcityworld.caverns.region`
(higher = rarer), `-Dcityworld.caverns.room` (lower = bigger). **The proof is a picture**: probe with
`region=0.05` so fields are everywhere, then `scripts/region_render.py run/world/region -80 80 -64 64 0 3
out.png 4 north` for the cross-section. Independent of the cave-pool patches on purpose: a cavern under a
lush patch is a lush cavern, under an Alex's patch Alex's own carvers add to it.

**Per-schematic loot** (his follow-up question, "can a chest pull from multiple?"): a chest holds ONE table
id; composition is inside the table (a `loot_table` entry is *instead of* its pool-mates, a second pool is
*as well as*). So `ClipboardLot.ownLootTable()` names `cityworld:chests/schematic/<sanitised file name>`,
or the sidecar's `Loot:`; `ContainerLoot.ownTableOrNull` uses it only if the registry has it, else the lot
default. `chests/schematic/winchester.json` ships as the example — its second pool is a 100% reference to
`chests/building`, which is how "schematic-specific AND generic" is spelled. Self-test line
`lotsWithOwnTable` counts lots that resolved one.

**Caverns: owner-confirmed (2026-09-25 evening).** On his 1.20.1 apocalypse world (seed
6532995379955308710) `scripts/CavernScan.java` listed the rooms round him from the noise alone; he
teleported into five: *"confirmed — they are there — the last one is blatant — but they all look natural,
not standing out, which is a pass for what we're after."* Density as shipped: 172 rooms of any size in a
3,000×3,000 sweep (fields cover ~10% of the land, rooms every 60–100 blocks inside one). Not retuned; he
said pass. If "rarer" ever comes: `cavernRegionThreshold`; "bigger": `cavernRoomThreshold`.

### Ship notes

- **⚠ 26.3 has its own loot-table dialect, and a table in the 1.21 form stops the server.** Typed rolls
  (`"rolls": {"type": "minecraft:uniform", "min": 2, "max": 4}`) and a single `"modifier": {"type":
  "set_count", "count": {...typed...}}` per entry instead of `"functions": [...]`. `vault_ammo.json`
  cherry-picked in the 1.21 form failed registry loading ("Not a number: {min:2,max:4}") and the CI 26.3
  job's server never started — the local 26.3 self-test had not been re-run since the previous night, so
  CI caught it. Every other 26.3 table was already in its dialect; write a new one from one of them.
- **⚠ A cherry-pick onto 1.20.1 carried the 1.21 loot key into `loot_tables/`.** Git's rename detection
  merged master's edits to `loot_table/chests/*.json` into the branch's `loot_tables/chests/*.json` — hunk
  by hunk, so the thirteen new `"type": "minecraft:loot_table", "value": …` entries landed verbatim, and
  1.20.1 wants `"name"`. A mis-keyed reference entry is a table that fails to parse and logs once at
  datapack load, which is silent from in-game. After any loot cherry-pick onto 1.20.1:
  `grep -l '"value": "cityworld:chests' src/main/resources/data/cityworld/loot_tables/chests/*.json` must
  read nothing. `scripts/add_loot_extras.py` is parametrised (`loot_tables name`) for exactly this.
- Cherry-pick order and the usual API drift: `Identifier.fromNamespaceAndPath` → `new ResourceLocation`,
  `lookupOrThrow` → `registryOrThrow`, `k.identifier()` → `k.location()` on 1.20.1; the 1.20.1 tag folder
  is `tags/blocks/` (plural), so `farm/crops.json` moves.
- `Map.of` takes ten entries at most; `GEOMETRY` is `Map.ofEntries` now.

## ▶ Resume here — 5.12.0 staged (2026-09-23): the structure/terrain seam, all six versions

**Where it is.** `mod_version=5.12.0` on **all six** branches (up from 5.11.0 on 1.21.11/1.20.1,
5.10.0 on 1.21.1/26.1/26.2, 5.10.1 on 26.3). Everything below is pushed; **not tagged, not uploaded**.
All six self-tests PASS with 0 datapack parse failures, and `selftest.sh --compare` agrees on MODERN,
APOCALYPSE and CLASSIC plan hashes across all six on same-day reports.

**What the release is.** One arc: a structure from another mod now sits IN the land rather than on it.
The pad (vanilla's `beard_thin` half that CityWorld never ran) blends one chunk past a structure's
box, never digs below the waterline, and aims at a building's BASE rather than its roof. The carve
only opens a cavern for something genuinely BURIED — a standing structure gets no halo, nothing below
`max(ground, sea)`, and a floating one (Cataclysm's acropolis) is left alone entirely. Schematic
footprints are all-or-nothing against a reservation. Each of those came from the owner finding it in
game; the sections below carry the measurements and the several wrong turns.

**⚠ Two things are open, and neither is a mystery.**
1. **The worldgen stall is FIXED** (2026-09-23 evening, after the 5.12.0 release — unreleased as of
   this note). `UrbanContext.fillOutBuilding` recursed through chunks that `setLot` had refused as
   reserved, constructing a full lot per visit, exponentially many times through a large reservation.
   A/B on the owner's seed's platmap 0,160: 37,669 ms → 1,040 ms. Full account under "The stall,
   found and fixed" below; the section before it keeps the measurements that led there.
2. **Reservation-driven levelling**, for structures larger than vanilla's 128-block bound. Accepted
   as-is for this release (owner's call); see "Structures larger than vanilla's own bound".

**Before tagging:** the halt/exit bytecode scan with a detector proved on a known positive first, and
push version branches BEFORE master so the CI gate tests the trees being released.

## ▶ Resume here — v5.13.0 (2026-09-24): the forecast arc, playtested and released

**Shipped.** Tag `v5.13.0` on master (`b2775285`), six jars on the GitHub release; CurseForge files
**8966281–8966287** (loader line correct on both loaders again: `1.20.1 = 9990, Forge = 7498, Java 17`,
the rest NeoForge 10150); Modrinth `gSXLf5YU CYcEY1fC xpoxUL4J vNZLvnhP 3TDOFtcs v6z7b6UX`; fleet stamped
`DEPLOYED-v5.13.0` on all 12. Gates: six local self-tests PASS with `--compare` agreeing, CI run
36041227097 green on every branch head, halt/exit scan 0 over ~620 classes per jar after the Sep 14
control read 4, the 1.20.1 jar from `build/libs` (108 SRG names in the generator class).

**Release day.** Five rounds of owner playtest on his 1.20.1 instance, each fixed and redeployed the
same day: the acropolis shave aimed at a floor no piece had (box BOTTOM, lowest below ground); the
prison's beard as a terraced pyramid (taper sized by the rise, noise on the distance, 8-chunk gather);
the one-block trench under a self-sinking village (beards settle at seaLevel, a dry beach); houses in
pits and a road into the mound (reserve as far as the blend reaches, per start); and the pyramid's
barren sand ring with snaking edges (blend and reserve toward the plane the pad can REACH --
max(floor, seaLevel + 1) -- because a box bottom can be underground chambers). Left as Cataclysm's own:
the acropolis pillar bases one block into the water (its absolute start height, same in vanilla).

### The forecast is BUILT (2026-09-24, small hours): reserve, pad and shave from vanilla's own starts

**Where it is.** Commits on master: `03abc4bb` (spike), `8fc88c4a` (the feature); cherry-picked to all
five version branches with one "Adapt the structure forecast to the X line" commit each (three
`Structure.generate` shapes, `ChunkPos` as a record on 26.x, `getStructureTemplateManager` and a
`Climate.Sampler` on 26.3, Forge's server hooks and `location()` on 1.20.1). Unreleased. The owner
said "go ahead and build it" at 23:5x on the 23rd; the plan below is what was built, and this
section records what was measured.

**Measured.** Same 2,809-chunk sweep (`find:structure:minecraft:village_plains`, radius 26, seed
8675309, villages + desert pyramids enabled), old clearance path (`-Dcityworld.reserve=clearance`)
against the footprint path:

    reserved chunks                       1160 -> 279
    reserved but never receive a piece    1040 -> 182
      of which: candidate never placed     804 -> 0
      of which: gaps inside a start's box  114 -> 117
      of which: margin ring                122 -> 65
    surface pieces left unreserved           0 -> 0

Forecast vs stored starts: 5 of 5 on footprint, floor and piece count, in three separate runs; the
self-test's new `checkForecast` reads `structures.forecast.compared 6 / matched 6` on 1.21.11 and
PASSES (141 checks). Cost after planning has run: 0.15 ms per chunk for the placement scan, and the
starts themselves are already memoised by the time the pad asks.

**Owner's playtest (2026-09-24 morning):** "acropalypse is still cutting - but everything else works
great. City now generates right against structures - the prison blends on all sides." The acropolis
was a real bug, found with the pad log on his seed via a stand-in that carries Cataclysm's REAL
template pools (processors rewritten to `minecraft:empty`, `cataclysm_jigsaw` rewritten to
`minecraft:jigsaw` with `size` clamped to 1.20.1's limit of 7, biome tags stripped to vanilla
entries): every piece reported `top 199.0`. A beard aims at `box.minY() + groundLevelDelta - 1`, and
for a rigid jigsaw that delta encodes the structure's ONE ground plane -- the acropolis's start
height of 200 -- so no piece floor was ever at or below the hill and the shave shaved nothing. Fixed
in `b86d3925`: a shave uses the piece box BOTTOM (`minY - 1`, what a cut leaves), and where pieces
stack, the LOWEST one below natural ground. Proved on the stand-in lowered to y80 so its pieces
intersect the hill: 256 of 256 columns shaved inside the box, 12-129 in the ring chunks, and
`region_render.py` shows a plateau at the waterline with the hill sloping down onto it. The real
acropolis's shape is still his to judge.

**Not measured here before his playtest:** the prison's far side
(#2) and the acropolis shave (#1) on his seed. Cataclysm cannot load in a dev run, and its jigsaw
type has its own assembler and a `size` of 25 that vanilla's codec caps at 20, so a template-level
stand-in would assemble a DIFFERENT prison. The village case (745/745 seated) is what the harness
proves; the ground-only blend and the shave are reasoned from the code plus the owner's two
screenshots, and are written to be measured with `-Dcityworld.padlog` (each PLANPAD line now says
`GROUND` or `upper` per piece, `SHAVE` or `BEARD`, and whether the starts came from `forecast` or
`region`).

**Traps met building it.**
- Every version branch had drifted from master's `fitIndex` refactor (they still carried
  `FITS_BY_STRUCTURE`/`BEARD_OPT_IN`), so the cherry-pick conflicted in 5-9 hunks per branch and a
  hunk-level "theirs" produced code mixing both generations. The fix was to splice master's two
  self-contained regions (the fit index and `padPlanForStructures`, between two comment anchors that
  exist verbatim on every branch) into each branch's own file, then let the compiler name the API
  drift. `scripts/`-less; the splice script lived in the scratchpad.
- A forecast memo must not be filled inside `computeIfAbsent` -- it assembles a jigsaw. Same lesson
  as the stall, applied on the same night.
- A reservation answer computed before the forecast has bound to its level must NOT be memoised, or
  the plan would depend on timing.

### The plan as written before building (kept: it says why)

Written overnight at the owner's request ("step back and look again at 3 things ... think and plan on
this"). Three complaints, one root: **the planner does not know a structure's real footprint**, so it
reserves a square guess (over-reserving, #3), the pad can only see starts within the chunk pipeline's
8-chunk reach (the prison's vertical side, #2), and the acropolis gets "neither" because nothing knew
its true box early enough to shape around it (#1).

### The foundation, PROVED tonight: `StructureForecast`

Vanilla's `ChunkGenerator.createStructures` is a pure function: seed, structure sets, the generator's
own `getBaseHeight`/biome answers, and the template files. It reads a chunk only to count references,
which never moves a piece. So the same call can be made **from the planner, for any chunk, at any
distance, with no chunk in existence** — and it must give the same `StructureStart`. Not "override
where structures go": compute what vanilla will compute, earlier. Cataclysm's own structure classes
(`CataclysmStructure`, `CataclysmJigsawStructure`, decompiled) read nothing outside the
`GenerationContext` either.

`worldgen/StructureForecast` (on master, spike) replicates `createStructures` for one chunk: per set,
`placement.isStructureChunk`, then vanilla's exact weighted draw (same `WorldgenRandom`, same
`setLargeFeatureSeed`), then `structure.generate(...)`. The probe compares it with what the chunk
really carries (`-Dcityworld.probe.forecast=true`, with `find:structure:` and a radius):

    FORECAST: 2809 chunks, 5 with real starts: match 3, mismatch 2, missing 0, extra 0;
              total 420 ms (149 us/chunk), 5 forecast starts costing 396 ms together

The two "mismatches" are the same start in every way that matters — identical footprint, identical
minY, identical 81/125 pieces, and a re-forecast is byte-identical — except that the STORED
`TERRAIN_MATCHING` village streets have 1-block-tall boxes where the forecast has 13. That is vanilla's
own reload quirk: `JigsawPlacement` grows a terrain-matching child's box upward with
`BoundingBox.encapsulate` (line ~440), and a chunk that was evicted and reloaded from disk rebuilds the
piece from its template without that growth. A 441-chunk sweep never evicted, and matched 1/1; the
2809-chunk one evicted and "mismatched" on box TOPS only. The pad beards RIGID pieces only and the
carve runs for buried starts only, so neither reads a terrain-matching top. **Compare footprint, floor
and piece count, not maxY.**

Cost: ~80 ms per start the first time (template loads included), 0.15 ms per chunk for the placement
scan over every set. Memoised per (set, origin chunk) it is paid once per structure per world.

**What it needs at planning time**, all available: the generator, `structureState` (from
`createState`), `RegistryAccess` and the `StructureTemplateManager` (both from the server —
`ServerLifecycleHooks.getCurrentServer()`, already used elsewhere — or stashed on the first
`createStructures` call), a `LevelHeightAccessor` (the `ServerLevel`, or the dimension's min/max), and
the dimension key. Three `Structure.generate` shapes across the six lines, so three small adapters:
1.20.1 and 1.21.1 (10 args), 1.21.11/26.1/26.2 (12: `Holder<Structure>` + dimension first), 26.3
(13: plus a `Climate.Sampler`).

**Two rules that keep it a pure function.** (1) `getBaseHeight` must keep answering the RAW terrain
(`shapeProvider.findBlockY`), never the planned or padded height — vanilla asks it while placing, and
if it answered the plan there WOULD be a chicken-and-egg cycle (plan needs forecast, forecast needs
plan). Today it is raw, which is why there is no cycle: forecast → reserve → plan → pad. (2) The
forecast must never recurse into `getPlatMap` and never throw into planning: catch, reserve nothing,
log `FORECAST FAILED` under diagnostics.

**Self-test check to add:** for every chunk in the test region carrying a start, forecast == stored on
footprint, minY and piece count. That re-proves the claim on all six versions every release, which is
the only way a claim like this stays true.

### #3 Over-reserving → reserve the footprint

`StructureReservations.isReserved(chunk)` becomes: for each surface-step set, enumerate the ORIGIN
chunks whose structure could reach this chunk. For a `RandomSpreadStructurePlacement` (Cataclysm's
placement is a subclass) there is exactly one candidate per region cell, `getPotentialStructureChunk`,
so within reach R that is a handful of cells rather than a (2R+1)^2 scan; R = jigsaw
`max_distance_from_center / 16 + 1` (acropolis 187 -> 12), 8 for anything else (vanilla's own 128-block
bound), overridable by `structure_fit`. Other placement types keep the flat scan. Each candidate:
`isStructureChunk` -> forecast (memo) -> does its bounding box, plus a margin M (default 1 chunk, the
pad's taper), overlap this chunk?

What changes: the reservation IS the footprint plus one chunk. A candidate whose biome or water check
fails forecasts INVALID, exactly as vanilla will, and reserves nothing — the "sometimes nothing ends up
in there" meadows go away. The acropolis's 25x25-chunk square (clearance 12) becomes its real ~12x12
plus a ring. `clearance` survives as an optional extra ring for a structure that wants breathing room,
default 0. Plan hashes stay stable because the forecast is deterministic; `selftest.sh --compare`
proves that across versions.

Answer to the chicken-and-egg question: **there is no egg.** Vanilla places from raw terrain, which
the plan never changes, so the structure can be known before the first road is drawn.

### #2 The prison's vertical side → pad from the forecast, and aim outside the box at the BASE

The pad gathers starts from the forecast (every origin within reach), not from
`structureManager.startsForStructure` — no region reads, so no 8-chunk ceiling and no "unreadable
neighbour". `BLEND_CHUNKS` stops being a pipeline limit and becomes a taper choice; the 16-block taper
stays, it is the right slope.

The mound itself is a second defect, visible in the screenshot: the far side is raised ~30 blocks and
ends in a cliff. Outside a footprint the blend averages EVERY piece's floor in range by 1/(d^2+1) — all
storeys, not the base. Beside a wall whose floors are y65/85/112/132 that aims at ~98, which is the
~y95 cliff top the owner stood on (F3: terrainY 64). Fix: outside the box, only GROUND pieces
contribute — a piece is ground if no piece of the same start with a lower floor overlaps its X/Z
footprint. Measure first: extend the probe to print, for a column at the cliff, the target and the
pieces that fed it. `region_pieceground` must still read 745/745 on the village afterwards.

To measure the prison locally: extend tonight's Cataclysm stand-in (PORTING.md "The stall, found and
fixed") with the REAL template pools and NBTs, with every `processors` reference rewritten to
`minecraft:empty` (unknown blocks load as air, which is fine for boxes; an unknown processor type is
an unbound reference and stops the server).

### #1 The acropolis → SHAVE in the plan, feather outside

A new `structure_fit` mode, `"shave": true`, for a standing structure whose NBT cuts its own volume:
inside the box, lower the PLAN to the piece floor wherever natural ground is above it — the cut then
happens in the plan, so the surface pass paints grass on the new floor instead of leaving a raw strata
face; outside the box, feather from the floor at the box edge back to natural over the taper. Only
ever lowering (raising was the 40-block strata column), never below `seaLevel + 1` (the moat rule).
The hill then slopes down onto a plateau the structure stands on: no vertical face, no rectangle. It
needs the forecast, because the acropolis reaches 12 chunks from its origin.

The straight line in the water is the structure's own doing — its `water_logging_fix` processor and
the NBT's water/air replace the seabed's plants inside the box — and is not ours to fix; but with the
reservation exact, our own edge no longer coincides with it.

### Order, and what to measure at each step

1. Forecast + adapters on all six lines + the self-test check. Restore `Support/Timings` for the
   session; add `forecast` to its table; strip before shipping.
2. Reserve by footprint, behind `structures.reserveByFootprint` (default on) with the clearance path
   as the fallback. Prove with `--compare` and with a probe `PLANvWORLD` around a village.
3. Pad from the forecast + ground-only blend. Measure the prison on the extended stand-in and the
   village with `region_pieceground`.
4. Shave mode; measure the acropolis on the stand-in with `region_render.py`.
5. Owner playtest on his seed (839526485548327865): the acropolis at chunk -311,573, the prison at
   -212,664, the pyramid at 22,178.

Risks, named: a giant jigsaw's first forecast may cost a second on a planning thread (measure; it can
be pre-warmed when the reservation is built); a third-party structure type that reads outside its
`GenerationContext` would forecast wrongly (the probe check is the tool; Cataclysm's do not); memory
per retained start is small and bounded by explored area.

## v5.11.0 (2026-09-21): the 1.20.1 **Forge** line, and the first non-NeoForge jar

**Where it is.** Branch `mc1.20.1` (worktree, cut from `mc1.21.1`), head `9c2e9f9d`. **Shipped**: tag
`v5.11.0` on master (`6227b71b`), **one jar**, `cityworld-5.11.0+mc1.20.1.jar`. CurseForge file **8937666**
(tags resolved `Minecraft 1.20.1 = 9990, Forge = 7498, Client = 9638, Server = 9639, Java 17 = 8326`),
Modrinth version **`nRwF1TTF`**, `loaders: ["forge"]`. The other five lines are unchanged: 5.10.1 on 26.3,
5.10.0 on 1.21.1 / 1.21.11 / 26.1 / 26.2. Deployed to the owner's new `1.20.1  Forge` instance
(`DEPLOYED-v5.11.0`). CI matrix is **six** branches; `deploy-fleet.sh` knows the worktree.

**Owner playtested it and signed off** (2026-09-21): Nether, End, **strongholds**, BoP biomes, furniture
packs and JourneyMap all correct. **One bug found, and only a human looking at the screen could have found
it:** the Customize scrollbar (`2666b5aa`). 1.20.1's `AbstractSelectionList.getScrollbarPosition()` is
`width/2 + 124` — the stock 220-wide row plus a 14px gap — and our rows are 310 wide, so the bar drew 31px
**inside** them. Not merely cosmetic: `getEntryAtPosition` gates clicks on `mouseX < getScrollbarPosition()`,
so the right ~21% of every right-column button was **dead to clicks**. Draw, drag and click all read that one
method, so a single override fixed all three; derived from the row width, so it holds at any GUI scale
(owner confirmed across scales). 1.20.1-only — no other branch has the `Rows` class at all.

**Post-release (2026-09-21): two more 1.20.1-only bugs, both from one crash.** The owner reported the game
"locked up" after a `/tp`; it was a **crash**, and `tail latest.log` named it in a single look — an NPE in
`HospitalLot.medicineChest` during chunk generation (*"Exception generating new chunk"*, chunk `-330,-299`).
Fixed in `23124c3e`, rebuilt, deployed, and confirmed in the owner's own client: a hospital generates, and the
custom-named "Bandage" paper is in its chests.

1. **The hospital medicine chest could not be written to.** It set a loot table and *then* hand-placed
   potions and a bandage. 1.20.1's `RandomizableContainerBlockEntity.setItem` calls `unpackLootTable`, whose
   guard is `this.lootTable != null && this.level.getServer() != null` — it dereferences a level it never
   null-checks, and a block entity handed back over a `ProtoChunk` during worldgen has none. **1.21 moved that
   method to `RandomizableContainer` and added `level != null`**, which is why the *character-identical* code
   on the other five branches cannot crash. The chest is now placed with `LootLocation.EMPTY`, the items
   written, and the table applied last — a plain field write that never touches the level (see
   `LootProvider_LootTable`) — so the finished chest matches every other branch's.
   ⚠ **This is the backport shape to watch for: not a missing API, but a null check vanilla added _later_.**
   It compiles everywhere, reviews as identical, and fails on exactly one line.
2. **Seven loot tables were unparseable** — see the correction under "The content gap is almost nothing" below.

⚠ **"Locked up" is a crash until the log says otherwise.** Reaching for `jstack` (the 2026-09-15 Nether-hang
recipe) was the wrong first move: the integrated server thread had died and the client sat on a frozen world,
which is indistinguishable from a hang at the window. Read `logs/latest.log` and `crash-reports/` **first**,
and grep the log with `-a` — it carries CRLF/NUL bytes, and a plain `grep -c` silently printed nothing at all.

**Two things this release taught that outlive it.** (1) **Both publish scripts hardcoded NeoForge** — the
CurseForge loader tag and Modrinth's `loaders` array — and the Java case mapped `1.*` to 21, so a Java 17 jar
would have been tagged Java 21. All three now key off `$MC_VERSION`; neither workflow needed changing, since
they already read it from the jar's `+mc` suffix. *A publishing script is only ever exercised by the kinds of
jar you have already shipped.* (2) **Push the version branch BEFORE master**: the matrix checks out each
branch's head, so the wrong order gives a green gate for a tree you are not releasing.

> ⚠ **Correction (2026-09-21).** I first wrote that as "`selftest.yml` fires only on master pushes", which
> was **not true when written** — every branch carried its own drifted copy of the workflow, and `mc26.1`'s
> *did* list itself, so pushes there fired their own runs while identical pushes to `mc1.20.1` and
> `mc1.21.1` fired nothing. I generalised from a single observation. It is true *now*, but only because the
> workflows were then deleted from every version branch (owner: *"cant drift if they dont exist"*), leaving
> master as the sole copy. Right advice, invented reason — check `gh run list --branch <b>` rather than
> assuming either way.

**Next up:** nothing queued for 1.20.1. See "▶ Next up" further down for the standing queue.

## ▶ Resume here — v5.10.1 released (2026-09-20): the Minecraft 26.3 line, single-version

**Where it is.** Branch `mc26.3` (from `mc26.2`), checked out at `../CityWorld-ReForged-worktrees/mc26.3` with the
`tools` symlink and a Java-25 build like the other 26.x lines, one commit (`2fe0c3d0`, "Target Minecraft 26.3").
NeoForge `26.3.0.7-beta` (the owner's `26.3` instance runs `.3`; the range `[26.3,26.4)` covers both), MDG
`2.0.147`, JourneyMap API `26.3-2.0.0` / range `[26.3-6.0.0,)` — the same three bumps Standards and Factions made
(read their `CROSS-VERSION.md`: the SDL mouse-button renumbering that broke every modded click there does not
touch us, measured — no literal button compares in our client code). **Self-test PASS, 141 checks**, plan hashes
`886d202b / f5916d4e / db5a2698` identical to the other four lines' reports of the same day; `end.terrain.wrong = 0`
over 144 columns, which is the check that matters most after this port (see the delta). Jar built and dropped in
the owner's **`26.3` instance** (`DEPLOYED-2fe0c3d0`), halt/exit scan 0 with the detector proved on a synthetic
positive (the local 5.8.0 jars are all rebuilt now — none is a control any more; `javac` a two-line class that
calls `System.exit`/`Runtime.halt` and scan that). Master has `mc26.3` in the CI matrix, `deploy-fleet.sh` and
the self-test header. **Shipped.** Tag `v5.10.1` on master (`931d3fc4`), bump `104f0e43` on `mc26.3`; **one jar** on the GitHub
release (`cityworld-5.10.1+mc26.3.jar`) because only 26.3 changed — the other four lines are unchanged and stay
on 5.10.0, which is the first single-version release this project has cut. CI green on all five matrix branches
plus the cross-version compare; halt/exit scan 0 with the detector proved on a synthetic positive first (build a
two-line class calling `System.exit`/`Runtime.halt` and scan that — every local 5.8.0 jar has been rebuilt and
none is a control any more). Deployed to the owner's `26.3` instance (`DEPLOYED-v5.10.1`). `CURSEFORGE.md` has
the 26.3 row and a 5.10.1 headline — **the owner pastes that by hand.**

**The owner's 26.3 playtest passed everything (2026-09-19 late):** poplar seen and used as a build material,
Nether and End, the Customize screen, and no experimental warning.

**Earlier in the port:** The dev client was booted here with JourneyMap 26.3 in `run/mods` and
put in-world with the new `./gradlew runClient -PcwWorld=selftest` (the self-test's `run/world` copied to
`run/saves/selftest`): title screen clean, JourneyMap client plugin found, integrated server up, JourneyMap
server API found, plan overlay indexing, fresh chunks generating — no CityWorld errors in `latest.log`. Two
things the dev client cannot show: the **Customize screen + experimental-warning skip on world creation** (the
flow and NeoForge's `ScreenEvent.Opening` hook are unchanged in 26.3's sources, but it is unexercised), and the
Nether/End on a real renderer. The owner offered the 26.3 instance for real eyes; that is the next step.
⚠ Opening a **server-made** world in single-player shows NeoForge's `BackupConfirmScreen` ("this world uses
experimental settings… back up?") — the big one — because only the create flow sets `hasConfirmedExperimentalWarning`;
the WSLg dev-client window appears on the owner's desktop, and that is the "much scarier" screen they saw
on 2026-09-19 (they clicked through it for me). Not a 26.3 change; a skip for that path would need the level's
dimensions from inside `WorldOpenFlows`, which the screen event does not carry.

**What 26.3 moved, for us** (full section "26.3 port — what actually moved" further down; **this drop was NOT the
"one API change" kind** — six API reshapes and two datapack schema changes, and none of them was in the sibling
mods' notes because none of them has worldgen or loot):
1. the density-function engine rewritten (compiled samplers; `EndTerrain` rewritten to ask the engine, 220 →
   130 lines, exact by construction);
2. `ConfiguredFeature` gone — `Feature` carries its config, registry `worldgen/feature`, tags move too;
3. `fillFromNoise`+`buildSurface`+`applyCarvers` → one `buildTerrain`;
4. `BiomeSource.getNoiseBiome` → `createResolver(sampler)`;
5. datapack registries load **concurrently** — a preset codec never sees the biome registry, only a
   `ConcurrentHolderGetter`, so `retrieveRegistryLookup` stops the server (fixed: optional, server fallback);
6. small ones: sign text via `SignText.Mutable`/`SignTextSlot`, `StructureManager` by section coords,
   `createForNormal` wants an origin, `RegistryFileCodec.create` wants `allowInline`, `FeaturePlacer`,
   `RegistryLayer.WORLD`, `blocksMotion` → `isSolid`;
7. **loot tables**: `functions` list → single `modifier` (a list is an inline sequence), and `{min,max}` ranges need
   `"type": "minecraft:uniform"` — 27 tables converted by script (kept in the commit message's spirit: regenerate,
   don't hand-edit);
8. **dimension types**: `bed_rule.explodes` → `destroy_on_use` plus a `straw_bed_rule` — `ruined_nether.json`
   regenerated from 26.3's `the_nether.json` with our five overrides, as the per-version rule says.
Plus the two things the August reconnaissance queued: `dappled_forest` in the MODERN palette (damper quarter of
the temperate dry lowland band) and poplar, which arrives through `#planks`/`#leaves` with no code.

**Open from this port:** (a) client verification — Customize screen, F3 line, JourneyMap layer, Nether and End on
the 26.3 instance; (b) the End's surface pass now runs under city chunks before the city draws (vanilla does fill
and surface in one step now) — harmless in a vanilla End, with BoP it lays BoP ground under the city's apron; look
once BoP has a 26.3 build; (c) `data/biomesoplenty/worldgen/placed_feature/large_rose_quartz.json` references
BoP's feature by the same id in the new `worldgen/feature` registry — unverifiable until BoP ships for 26.3;
(d) wool/concrete stairs as a shape vocabulary (queued since August, still 26.3-only). **Wool-stair tents are
DONE** (`5c30b3a4` master / `6b88dbeb` mc26.3, 2026-09-20): `Colors.getWoolStairs()` finds a colour's stairs by name
and answers null on a line without them, so the campground draws vanilla's abandoned-camp shape (8-wide roof of
inward-facing stairs, two back to back at the ridge, open sides, posts under the eaves, straw beds) on 26.3 and
the stepped wool tent elsewhere, rolling the same odds either way; probe `find:CampgroundLot` on 26.3 tallied
48 stairs = 4 courses × 12 and `region_render.py` showed the pitch. The owner's 26.3 playtest (2026-09-19 late)
passed everything: poplar seen and used as a build material, Nether and End, Customize screen, no experimental
warning. ⚠ 26.3 changed the **chunk palette format** (`{Name, Properties}` → a bare id string, or
`{id, properties}`; one entry came back as `{'': id}` through our reader) — `scripts/region_dump.py` now reads
all three, and vanilla's structure templates (`.nbt`) use `id`/`properties` too.

## ▶ Resume here — v5.10.0 released (2026-09-19 evening): the fittings arc, industry, and a 1.21.1 line

**Shipped.** Tag `v5.10.0` on master (`cd06e192`), bump commits on `mc26.1` (`bd7115a8`), `mc26.2` (`1fb2e14c`),
`mc1.21.1` (`b7851927`); four jars on the GitHub release; CurseForge files 8923521–8923524 (moderation
pending as always), Modrinth green; fleet of ten on it; `CURSEFORGE.md` has the 5.10.0 sections (the owner
pastes it). Everything below this heading from "the fittings arc" through "the owner's industry look" is in it.
The release memory has the recipe as it ran, including the one change: **the local `5.8.0+mc1.21.11.jar` is no
longer a halt-detector control** (rebuilt after the fix) — prove the detector on `5.8.0+mc26.1.2.jar` (4 hits).

**Open, in the order I would take them:** the eave overhang on pitched roofs (owner said "I'll think about
eaves"); a "tidy the top" rule for notched hip roofs; wood-only stairs if the stone treads grate; the
double-armed street lamp always faces north; Macaw's gutters/awnings; the Refurbished-vs-Macaw's lamp split.
Nothing is broken or waiting on a fix.

## The fittings arc (2026-09-18, afternoon): Macaw's doors, windows, fences, roofs, lights — as it was built

**Status.** Built while the owner was out; **committed on master (`f781711e`…`0379bc6d`), cherry-picked to
`mc26.2` and `mc26.1`, self-tested on all three (1.21.11 139 checks, 26.1 139, 26.2 153 — with the Macaw's jars
installed — plan hashes identical on all three and to the pre-arc baseline), all three jars built, NOT yet
playtested, and deployed to nothing:** `deploy-fleet.sh --only 26.2.test` found the game running (jar locked)
and skipped, as it should. Rerun that once the game is closed; the other instances wait for the playtest.** The owner asked for two things: a once-over of
the `26.2.test` instance (the future modpack, "a lot of performance plugins") and integration of the nine Macaw's
jars there (doors, fences, furniture, lights, roofs, stairs, trapdoors, windows, plus the Biomes O' Plenty
add-on). Both done; the details and the measurements are in "The fittings arc" below, the pools in PALETTES.md
("Fittings"), the change in CHANGELOG.md (Unreleased).

**Owner's first playtest (2026-09-18, 16:00–17:00), all fixed the same evening and redeployed to 26.2.test
(`DEPLOYED-8f3a6ecb`):** gable roof ends were stacks of stairs (the pass counted air on the gable axis →
gables slope on one axis, end walls solid); the joins between wings had no inner corner (a valley cell is now a
stair and reconnect derives `inner_*`; and an outer corner faces the neighbour that runs across it, else the
mod leaves a sawtooth of straight stairs on a diagonal hip — measured 21 outer + 11 inner on a hip house);
barbed wire round a house balcony and a park, a stockade round a paddock, and a four-chunk park with a different
fence per side (three pools — `fence`/`farm_fence`/`site_fence` — and parks/farms pick once per platmap from
`platmap.getOddsGenerator()`, which also leaves the per-chunk odds stream untouched); every shop lost its sign
(`ShopFitter.isDoor` knew six vanilla doors by id → any `DoorBlock`); ceiling lights hung outside set-back floors
under the overhang above (`lightInterior` now gets the floor's insets and skips positions outside them). And the
owner hand-built Macaw's staircases in two houses — read from the save (the houses were in the
**`cityworld:city` dimension**, `dimensions/cityworld/city/region`, not the overworld; and a running game
does not flush chunks, so read after it closes) and reproduced piece for piece as `fittings/stairs`
(`drawStairRun`: one method for the four corner cases, vanilla branch measured block-identical to the old
code; ⚠ the rail-style draw happens only when a pooled stair exists, or the whole house shifts on a vanilla
world). All on master, mc26.2 and mc26.1, **self-tested on all three after the evening's commits** (1.21.11 141
checks, 26.1 141, 26.2 164 with the mods; plan hashes unchanged and identical across versions); the second
round below (roofs from the hand-fix, stairwells) is on all three and self-tested too — see its own line.

**Second playtest (evening): the owner rebuilt two roofs and an office stairwell by hand** — read from the save
(overworld this time, world "New World (4)", seed `5849594295338630083`, plain MODERN) and **diffed against the same
chunks regenerated here on that seed** (materials differ — the instance's extra mods widen the palettes — but the
seed fixes the geometry, so a shape-only comparison works; the plan/owner side-by-side printer is in this
session's scratch, worth keeping if the trick is needed again). Four things: the slope starts at the ceiling
layer's own edge (an eave on the wall tops — `yFrom = roofBottom`); gable ends in the wood the roof block is made
of (`gableWallFor`: `<base>` / `<base>_log` / `<base>_planks` by path in any namespace); the holes where a lower
roof met a taller wing's gable (the attic pass cleared cells whose only neighbours were the other roof's blocks —
`besideSlope`, corner-aware via `SupportBlocks.stairHighSides`, keeps them and a final sweep makes them the gable
wood); and the office stairwell as compact treads + platforms (`FinishedBuildingLot` takes a `fittings/stairs`
tread and `MaterialTags.stairPart(tread, "platform")`). After this the gable house regenerates as the owner
rebuilt it bar the hollow inside the top layer; **the hip house still differs at its L-shaped notch near the top,
which the owner squared off by hand** — a "tidy the top" rule for notched footprints is the open item. Iron bars:
the owner had not seen any (1 of ~14 in `site_fence`) → construction sites and factory yards flip a coin between
iron bars and the pool. Deployed `DEPLOYED-39bda246`; self-tested on all three (1.21.11 141, 26.1 141, 26.2 164;
plans unchanged and identical).

**Then the spur trim** (`trimHipLayer`, MODERN hip roofs only: a cell hanging off a layer by one side whose one
neighbour has three or more goes, and a two-or-three-cell top that is not a straight line goes; straight ridge
ends, pyramid tips and 2×2 tops stay). On the owner's hip house the ragged `OvO/>#</OIO=/><` + `=/^=` top became
`OvO/>#</OI</OO` + a two-cell ridge — not what the owner built by hand (one layer lower) but no stubs. Deployed
`DEPLOYED-b1b9e0bb`; **the owner looked: "much better."** The stone-stairs question (Macaw's stone treads in the
stairs pool) was not raised again — left in.

**Fourth look (late evening):** shop hanging signs were placed facing outward — a wall hanging sign's bar runs
ALONG its facing axis, so the bar floated and the board sat flat against nothing; facing across the wall puts the
bar into the lintel and the board out over the door like a pub sign. House stairs: the banister beside the top
tread sat at floor level and replaced a floor block of the room above (skip a railing whose cell is not empty),
and the balcony rail stopped a cell short of the wall (rail k=0..3, the corner landing's cell is open too).
Office stairwells "worked perfectly". Deployed `DEPLOYED-57c79c36`; **owner: "all fixed good."**

**Overnight 2026-09-19 (owner asked for the Macaw's leftovers, then a 1.21.1 version):**

- **Leftovers, all on master + mc26.2 + mc26.1, probe-verified with the mods:** ornamental metal fences in
  `fittings/fence` (`Material.withFaces` sets a mod's own north/east/south/west booleans by name; the
  industrial ones stayed OUT of `site_fence` because a three-high stack wants `fencepart=bottom` under `top`
  and the generation stage cannot set it per row); `fittings/gate` (vanilla gates by id + Macaw's single-block
  highley/pyramid gates, both plain `FenceGateBlock`s) on paddocks and barn pens, picked with the fence's
  platmap odds; `fittings/garage_door` on half the factories/warehouses — the door frame's three columns
  become `part=middle` under `part=top`, facing turned ACROSS the outward direction (the mod's `facing=east`
  is a panel along x) and `open=false` set explicitly (the block's default is open); `light/tiki` — three
  two-tall stacks round a campground fire, reconnected (measured `part=bottom` + lit `top`); `light/garden`
  on the inner post of each park entrance (16 in one sweep). Not re-self-tested after these (the last
  full run was on the signed-off state); do that before release.
- **1.21.1: branch `mc1.21.1`, worktree `../CityWorld-ReForged-worktrees/mc1.21.1`, NeoForge 21.1.251, JDK 21,
  self-test PASS (141 checks, plan hashes identical).** ~800 javac errors in ~40 themes, all mechanical (the
  commit message lists them). `gen_material.py` grew `FALLBACKS`: an EXTRA the target version lacks stands in
  as the nearest older block (34 on 1.21.1: pale oak → oak, copper chest → chest, leaf litter → moss carpet…),
  and the copper weathering families likewise. `ruined_nether`'s dimension type is rewritten in the classic
  field set (the 1.21.9+ attributes form fails registry load — the registry-JSON-is-per-version trap again).
  The F3 lines go through `CustomizeGuiOverlayEvent.DebugText` there. The one discrepancy the first run
  showed — 33 of 55 signs with front text against 53 elsewhere — was the **schematic** signs: on the 1.21.1
  line a text component in NBT is a JSON string, and `LegacySchematic.signText` wrote bare strings (fine from
  1.21.5); JSON-quoted there, the second run read back 52. Jar built (`cityworld-5.9.0+mc1.21.1.jar`); the
  fleet script and the self-test CI matrix know the line (`mc1.21.1` checkout, JDK 21; the jar matcher keeps
  1.21.11 instances off the 1.21.1 jar — dry-run checked). Not deployed anywhere: no 1.21.1 instance exists.
  The leftovers commits are on all four branches; 26.2.test carries `DEPLOYED-5fad44d4` (leftovers included).

**Morning 2026-09-19, owner's look at the leftovers:** garage doors "too short" at two → 3..7 high, one height per
building, capped by the floor (measured 5 on a warehouse); the iron-bar and spruce-fence "railings" the owner
asked about were the bars-for-windows building style and the wood-column corner style, not pools → the bars
style draws from `fittings/railing` (iron bars + metal fences); parks may fence with Macaw's stone walls;
construction sites pick one fence per platmap and the industrial metal fences are in `site_fence` after all —
`InitialBlocks.stackFenceParts` sets `fencepart` bottom/top over the chunk once drawn. Deployed
`DEPLOYED-b68eb571`; the 1.21.1 instance got `DEPLOYED-d64a7fd6` (the fittings + port, before this round).
Industrial scarcity the owner asked about is upstream's mix, unchanged: 29 of 961 platmaps, identical plan hash.

**1.21.1 client-verified by the owner (2026-09-19 morning): "working great — End/Nether/palettes look fine, F3
works, customise world all working."** Site fences re-weighted the same morning (barbed wire was the whole
pool by numbers): `MaterialTags.pickSiteFence` — iron bars 40%, industrial metal 35%, wire 25% (`site_wire`).
Deployed `DEPLOYED-d6891893`.

**Afternoon 2026-09-19 — industry.** The owner: the nether/brick silo schematics were "swamping industrial"
(gone: `nethersilo16/32/64`, `bricksilo16`, then `slabsilo16/32` too, out of the Industrial index; only the G45 station stays —
the plan changes, so every branch must carry the same commit before `--compare`); "industrial factories without
any door at all"; a factory yard with two fence styles; and two new lots, a metal silo and a gasometer.
- **Doors.** Two causes. `FactoryBuildingLot` overrides `drawInteriorParts` and never reached the street-door
  pass → walled factories call `drawExteriorDoors` at the end of theirs (probe: metal doors on two walls of a
  2×1 factory, seed `5185204886772182104`, the owner's world 10). Fenced yards had a coin-flip gap per street
  side and nothing else → `BuildingLot.drawFence` guarantees one opening per street chunk and takes a gate
  material — wood yards get a `fittings/gate` gate picked per platmap (probe: four bamboo gates on the 2×2 yard
  at chunk (0,55), seed 8675309). Yard fences are picked in the constructor from `platmap.getOddsGenerator()`
  and copied in `makeConnected`, one fence per factory. The owner's own chunks can be read straight from the
  save (`saves/<world>/dimensions/minecraft/overworld/region`, 26.x) — world 10's factory at (-10,-64) was an
  11-high resin-brick + glass wall with no door, i.e. the walled kind, world 9's at (6251,614) the same.
- **⚠ The bug behind "industrial is scarce", found by the silo probe:** `garageDoorPool()` on an industrial
  lot is a coin flip, and `FinishedBuildingLot.calculateOptions` called it twice (`pool == null ? … :
  pick(pool…)`) → yes-then-no handed `pick` a null tag → `ConcurrentHashMap.computeIfAbsent` NPE →
  **`ShapeProvider.populateLots FAILED` and the whole industrial platmap was dropped**, silently, since this
  morning's garage-door commit (every probe log from 12:54 on carries the line; the 09:00 "29 of 961, plan
  hash unchanged" answer measured the plan, not the population). Asked once now, and `MaterialTags.resolve(null)`
  is an empty pool. After the fix the nearest silo on seed 8675309 moved from 55 chunks out to 10. **Read the
  probe log for `FAILED` before believing a "nothing here".**
- **`SiloLot`** (single chunk, `IndustrialContext.getBuilding` one in five, so the backfill's flood-fill makes
  batteries that share height and paint via `makeConnected`): a radius-5.5 cylinder centred at (6.5, 7.5) on
  four red legs with two ring beams, a hopper cone to an iron-trapdoor chute two blocks up, the tank part-filled
  with hay/sand/gravel/dirt, a stepped cone roof edged in andesite slabs with a hatch, and a 5×5 iron-bar cage
  in the north-east corner round a 3×3 spiral of `polished_andesite_stairs` on a red mast (one step per ring
  cell, eight per turn, `tankTop - base ≡ 7 mod 8` so the last step lands level with a slab catwalk onto the
  roof ring; a girder ring per turn). Two or three turns. New `Material` EXTRAS for it: `IRON_TRAPDOOR`,
  `POLISHED_ANDESITE_STAIRS/_SLAB`, `SMOOTH_STONE_SLAB` (regenerate per branch as usual).
- **`GasometerLot`** (2×2, or 3×3 one time in three; one industrial platmap in four; `IsolatedLot` slices on
  the BigBiodome pattern, claimed in `IndustrialContext.populateMap` before the backfill): a water trough
  inside a low wall, `size*8` guide columns round it with a slab girder + iron-bar rail every six levels (the
  top ring a walkway, a ladder up the west column with a step off either side), and the bell as three nested
  lifts — the crown (radius −2, with a shallow domed top) always shows, the middle and outer lifts rise out of
  the trough as `fill` (0..frameHeight−1, rolled once per structure) climbs past a lift height each, so the
  holder stands anywhere from nearly empty to full, as the owner asked. Frame 24–36 / 30–48 high. Probe: seed
  8675309 has one at chunk (−7,−5), 2×2, bell about two-thirds up. `reportLocation("silo"|"gasometer")`.
- All on the four branches (`d6ad374a`, `be6fa99a`, `ae8de51b`, `6f225c31` on master), built, 26.2.test
  `DEPLOYED-806c4ee8`; **self-tested on all four after these commits (1.21.11 141, 26.1 141, 26.2 164, 1.21.1 141;
  `--compare`: plans identical on every version — a new baseline, since the schematic removal moved the plan).**
  Region renders of both lots are the quickest check: `region_render.py … 8 west`.

**Owner's look at the industry round (2026-09-19, 17:00), all four reproduced on the world's seed
(`5928053031699630699`, "New World (11)") and fixed the same hour:** yard gates did not join their fence —
`InitialBlocks.setAtmosphereBlock` clears the neighbours' faces (the old MultipleFacing cleanup) and the gate went
into the hole afterwards → `reconnectNeighbours` after a gate; **half a warehouse** — a silo battery was planned
at that chunk, `CivilizedContext.validateMap` swaps a `trulyIsolated` STRUCTURE with an isolated neighbour for a
fresh backfill lot (I had copied the flag from StorageLot), and the replacement warehouse inherited the position's
key that the flood-filled silos had copied → `isConnected` true across classes → no wall (the DBG log of lot
creation showed `new SiloLot at -22,-12 … connect SiloLot <- SiloLot … new WarehouseBuildingLot at -22,-12`; ⚠
keys are positional, so a replaced lot's neighbours keep matching it). Silos are not trulyIsolated now and
`ConnectedLot.isConnected` also requires `isInstance` either way. Silo stairs, per the owner's hand test: the
bottom step in the doorway, the first ring cell a solid landing, and every step faces the way you ARRIVE on it
(a corner step keeps the previous run's direction, back to the cage). Silos one in thirteen (was one in five,
"waaay too common" — 16 in view). Gasometer paving rolled once per structure (`paveSeed`); silo paving shared
across a battery. Deployed `DEPLOYED-60fbf57a`; the owner found the gasometer "good", silos "great",
JourneyMap on 1.21.1 "perfect".

**Open, in the order I would take them:**

0. ~~JourneyMap on 1.21.1~~ — owner: "works perfect" (2026-09-19 afternoon). Nothing on the 1.21.1 line is unseen now.
0. **Release** — now four jars; the release workflow's CurseForge/Modrinth game-version mapping reads the
   jar name, so `+mc1.21.1` should just work, but check the first upload. Everything from the fittings arc is on all three branches, self-tested, and playtested three
   times on 26.2.test. Bump, changelog is written (Unreleased), fleet deploy, tag — the recipe in the release memory.
0. **The owner's second look at 26.2.test** (`DEPLOYED-8f3a6ecb`): roofs (gables, valleys, hips), the three fence pools, the staircases
   (the pool includes Macaw's *stone* stairs — a stone-brick staircase with harp railings appeared; wood-only
   is one line in `fittings/stairs.json` if the owner prefers), shop signs, no lights outside.
1. **Owner playtest on 26.2.test.** The look of: a MODERN house's pitched roof (does the ridge cap read? do
   the eaves want an overhang?), the framed window bands, Macaw's street lamps along every street (the
   double-armed lamp is placed with `facing=north` whatever the road's direction — cosmetic, worth a look),
   shop-front glass doors, metal factory doors. F3 on any of them names the block.
2. **Ship it**: everything is cherry-picked, built and self-tested (26.2's is the one that exercises the mods —
   its `run/mods` now carries the Macaw's jars and `addonslib` permanently); `scripts/deploy-fleet.sh --only
   26.2.test` when that game is closed, the whole fleet after the playtest, then a version bump and release.
3. **Not done, by choice (each is its own small arc):** Macaw's *Stairs* (single-block loft/compact/terrace
   stairs, balconies and railings — not a drop-in for the stairwells CityWorld draws); metal fences and the
   two-tall gates (own connection logic; a lone gate-top was measured in the first sweep); tiki torches on
   campgrounds/beaches and garden lights on park paths (pools would be `light/tiki`, `light/garden`; no
   placer yet); an eave overhang on the pitched roofs; Macaw's roof *gutters/awnings*; the Refurbished-vs-
   Macaw's lamp split (both are floor lamps now).

### The fittings arc (2026-09-18) — what was built and what was measured

**The 26.2.test once-over.** The instance's own `latest.log` (a client session of 2026-09-18 12:36–12:42, 74
mods) shows CityWorld loading, a world generated (spawn area in 6 s), the furniture sets recognised, the
JourneyMap/ZombieMod/Chronicler hooks firing, and no CityWorld exception. The only ERROR lines are CreativeCore's
"Could not load default style", addonslib's malformed global loot modifier, and spark's shutdown
`CancellationException`; the blockstate WARNs are `mcwbiomesoplenty`'s own (client models). Then the real
check: **the 26.2 self-test with the server side of that mod list installed** (51 jars — ModernFix, FerriteCore,
Clumps, spark, Lootr, Sophisticated*, Tom's Storage, Storage Drawers, Balm, PuzzlesLib, the owner's five mods,
all nine Macaw's jars; JEI dropped because it wants NeoForge ≥ 26.2.0.67 and the dev environment is .59) **passed
151 checks with plan hashes identical to the clean baseline** (MODERN `db687d0f`, APOCALYPSE `66c0777c`, CLASSIC
`98569760`), 0 broken multi-block pieces, every seat oriented. The 28 differing report keys all trace to the
different mod set (Royal instead of Bone/Necrolord, a newer BoP) — none to the performance mods. So: no clash.

**What Macaw's blocks are, measured from the jars (26.2 builds):**

- **Doors** (267): 261 are vanilla `DoorBlock`s or a subclass using vanilla's property instances
  (`facing/half/hinge/open`), so `setDoor` places them unchanged; the 6 garage doors and portcullises are a
  different shape (`part`) and are left out. Every style has a family tag (`#mcwdoors:cottage_doors` …), and
  **the BoP add-on ships entries into those same tags**, so the pools reference tags, not ids.
- **Trapdoors** (195): all `TrapDoorBlock`; they tag themselves into `#minecraft:wooden_trapdoors`.
- **Windows** (346): `Window`/`WindowBarred` (`facing` + a `part` the mod derives from neighbours: base,
  single_l/m/r, top/middle/bottom …), `ConnectedWindow` (`window2`, `four_window`, `pane_window`: its own
  `facing` property, not vanilla's, plus a `windowstate`), shutters, blinds, curtains, parapets, gothic and
  arrow slits. The frame is a thin centred pane (`z 7..9`), symmetric, so east and west are the same answer.
- **Fences** (188): picket/horse/stockade/wired fences and hedges extend `FenceBlock` (vanilla `north/…`
  booleans — `withFaces` works); metal fences are their own class with their own property instances and a
  `fencepart`; walls; and 17 **gates**, which Macaw's ALSO lists in `#minecraft:wooden_fences`.
- **Roofs** (619): `<material>_roof` is stair-shaped (`HorizontalDirectionalBlock.FACING`, `HALF`,
  `STAIRS_SHAPE` — vanilla's instances, so `setStair` works and `reconnect` derives the corner shapes);
  `_lower/_steep/_upper_*` are other pitches, `_attic_roof` a dormer, `_top_roof` the ridge cap (`part`:
  top_end/three_way/four_way/pyramid/switched, derived by the mod). 80 materials, +26 from the BoP add-on. No
  family tag, so `fittings/roof.json` is generated.
- **Lights** (142): `LightBaseTall` (`lit`, `part` base/bottom/middle/top — a stack of one id, derived by
  `updateShape`): lamps, ceiling lights, street lamps, tiki torches; wall lanterns/lamps/candle holders
  (`facing` = the way the light looks, away from its wall: at the unrotated facing=north variant the bracket
  is at z 7..16, on the south face — offset 0); torches are face-attached like buttons; chandeliers, garden
  lights and paper lamps have no properties; lanterns are vanilla `LanternBlock`s.
- **Stairs** (232): loft/compact/skyline/terrace/bulk stairs are single blocks with a `facing`; balconies
  connect; railings have `facing/style/toggle`. Not a drop-in for anything CityWorld draws today.

**The mechanism, and the three generic changes that made most of it free:**

- `MaterialTags.pick(tag, odds, fallback)` — every pool is consumed this way, so a caller that always built a
  birch door keeps building one until a mod says otherwise; `MaterialTags.named(tag, path)` matches a roof
  block to its wall.
- `Material.withFaces` — a block with **no connection faces but a horizontal facing** is turned *across* the
  run the faces name (panes asked to connect N–S sit in a wall that runs N–S; a thin window in that wall
  faces E/W). The wall factories (`MaterialFactory.placeMaterial`) place every glass column with the pane
  faces, so they place a window the right way round on all four walls without knowing about windows.
  ⚠ The house bands did NOT pass faces, and the first 26.2 probe showed every east/west-wall window
  `facing=north, part=base` — sideways and unconnected. They pass them now (`f4bda81d`).
- `Material.withFacing` — sets a mod's own `facing` property **by name** when vanilla's instance is absent
  (Macaw's hinged windows).
- `SupportBlocks.reconnect(box)` — `Block.updateFromNeighbourShapes` over every cell after a group is placed:
  the mod's own neighbour logic then does what survival placement would (a window band becomes one run of
  frames, a roof ring gets its inner/outer corners and the ridge its cap, a lamp stack its base/shaft/head).
  Only possible at the decoration stage (`RealBlocks`); the generation stage (`InitialBlocks`, no level)
  cannot, which is why an office wall gets single frames (`part=base`) and a house band gets runs.

**The pitched roof** (`StructureOnGroundProvider.slopeRoof`): each stepped layer above the ceiling is a
rectangle inset one from the layer below, so its edge blocks are exactly where a 45° slope wants a stair. A
`matRoof` block with air on ONE side (or two adjacent) becomes a stair facing away from the open side; air on
two opposite sides, three or four is the ridge (`*_top_roof`, or the full block when there is no cap). ⚠ It
must run **before the attic pass hollows the layers** — measured with it after: 6 stairs a layer instead of
35, because a ring block then has air on its inside too and reads as ridge. Verified by probe on master
(vanilla fallback: `Oak Stairs=35/30/23/12` a layer over a pale-oak house — Mapper has no PALE_OAK entry,
so it takes OAK) and on 26.2 (`Willow Planks Roof` 37/33/27/23 with straight + outer_left/right shapes and
a `Willow Planks Top Roof[part=switched_0]`), and by `region_render.py`: a triangle roof on a two-storey
house. MODERN/APOCALYPSE only; CLASSIC keeps the 1.8 stepped roof.

**Measured in the 26.2 sweeps** (seed 8675309; `scripts/probe.sh find:HouseLot …`, `find:StoreBuildingLot
-Dcityworld.probe.radius=2`, `find:FactoryBuildingLot`): a house with `crimson_tropical_door` front,
`umbran_barn_door` inside, `magic_mystic_trapdoor` hatch, `stripped_jungle_log_window` bands (after the fix:
17 `single_m` + 8 `single_l` + 8 `single_r` per axis, zero `base`), a copper wall candle holder and a chain
wall lantern on its walls; offices with 1,258 `sandstone_window[part=base]` facing east/north by wall and
`spruce_plank_four_window[windowstate=closed]`; `classic_street_lamp` and `double_street_lamp` posts as
bottom/middle/middle/top with a lit head; jungle picket and dark-oak horse fences connected along their
runs; `willow_mystic_door`, `empyreal_paper_door`, `acacia_waffle_door`, `magic_classic_door` on offices
and shops; `metal_door` on the factory and warehouse; umbran picket fences round a yard. And one defect:
`oak_curved_gate[fencepart=top]` ×8 — a two-tall gate's top half, from `#minecraft:wooden_fences` — fixed by
seeding the fence pool with the vanilla fences by id (`c5a1c587`).

**`scripts/gen_furniture_tags.py`** now classifies `mcwlights` by family suffix (`LIGHTS`), writes
`fittings/roof.json` from `mcwroofs` + `mcwbiomesoplenty`, limits the generic suffix classification to the
furniture namespaces (**a storage mod's filing cabinet, framing table and decoration table had been swept
into the roles** — `GENERIC_NAMESPACES`), and reads Macaw's measured offsets for the BoP add-on through
`OFFSET_ALIAS`. Run it against a folder holding BOTH the `26.2` and `26.2.test` instances' jars (symlinks are
fine) or the baked sets shrink to whichever instance you point it at.

**`scripts/probe.sh <spec> [-D…]`** runs one probe headlessly and stops the server (the probe must not —
CurseForge). `find:HouseLot -Dcityworld.probe.radius=1` is the whole fittings check; then tally block
*states* from the region with a small reader over `region_dump.block_at_fn` (26.x overworld region:
`run/world/dimensions/minecraft/overworld/region`) — the layer tallies name blocks, and half of the bugs
here were in the states.

## ▶ Resume here — v5.9.0 released (2026-09-18): the End on vanilla's islands, realms by default

**Status 2026-09-18.** The End was rebuilt from scratch on 2026-09-17, playtested by the owner through four
rounds the same day ("looking much better" → basements + pylons → palette/lights/pristine → thin it, BoP →
levelled empties fixed → **"tested and it looks great: density is good, clumps of city, clumps of nature, not
levelled outside the build area, and the smoothing to blend is working great"**), and shipped as **v5.9.0**
together with the whole ZARP realms arc (ruined Nether, `/cityworld` twin, pack locks, realms on by default).
The section below ("The End, second build") has the design, every measurement, and the dials.

**Open after 5.9.0:** the plan does not know about end cities (a lot under one still reads as its planned lot
in F3/JourneyMap — cosmetic); the owner's `CURSEFORGE.md` paste for the new "Beyond the overworld" section;
and nothing else queued — ask the owner. **Released 2026-09-18:** master `764b80b0` (tag `v5.9.0`), `mc26.1
cd5fbaf9`, `mc26.2 13afda28`; CurseForge files 8910914/5/6, Modrinth green, fleet on `DEPLOYED-v5.9.0`.

**⚠ This file lost 4,200 lines for a day** (commit `c2d3f5be`, 2026-09-17): an edit that rebuilt the End section
joined the wrong tail. Restored in `764b80b0` from `42eb98e9`. If a section you remember is missing, check
`git log -p --follow PORTING.md` before assuming it never existed.

**The End in five lines** (full write-up under "The End, second build"): vanilla fills every End chunk;
`EndTerrain` reports its heights exactly (self-test `end.terrain.wrong` = 0); cities plan only on flat island tops
(street 59, ±4 terrace, ground moved only under built lots + 12-block apron); island roads are kept; a regional
noise (`settled`, threshold −0.2 ≈ half of unthinned) leaves clumps of wild End where TerraBlender/BoP biomes
generate through the real `TheEndBiomeSource`; palette = overworld's + `#cityworld:build/end_stones`, end rods,
never ruined, basements capped by island thickness, pylons on obsidian or none.

**What the owner asked for (2026-09-17), after playing the first End:** it "just didn't look right at all" —
square-edged slabs with solid chunk boundaries, and the overworld's mines hanging out of the bottom. The middle was
perfect (dragon spawned and was fightable, fountain formed, portal home, gateways led to the city). So: *keep
the End islands as vanilla generates them, and add the city on top of where an island is — no foundation fills.*
The owner is happy for the End to plan differently from the overworld and Nether; "some echo-semblance would be nice, but
getting something that works is priority".

**Open, in the order I would take them:**

1. **Owner playtest of the new End** — the look of the terrace edge (4-block planing + 4-block blend), bridges
   between islands (pylons only over real ground, on obsidian; max total span 10 chunks), how dense the city feels, what an end city
   inside a district looks like, and gateways landing in a city. All dials are constants at the top of
   `ShapeProvider_TheEnd`.
2. **The dragon fight has now been fought end to end by the owner on the first build** (2026-09-16) and the centre
   is untouched by the rebuild (same delegation), so that open question is closed.
3. **End-flavoured palette / decay.** The End city is the overworld's twin in style, materials and decay. Nothing
   End-specific (purpur, end stone bricks, end rods as street lights, shulker-box loot) has been tried; the owner
   has not asked, and should see the plain version first.
4. **The plan does not know about end cities.** `endStructureHere` stops CityWorld drawing in a chunk an end city
   occupies, but the lot is still planned (F3/JourneyMap say "RoadLot"). Connected buildings beside the gap keep
   their party walls open. Cosmetic; measured 2 of 7 end cities start inside a lot.

## The ZARP realms arc (2026-09-16: everything below is shipped and pushed)

**Shipped on all three branches, each self-tested (1.21.11 122 checks, 26.1 122, 26.2 127) and pushed:**
the modpack world-type lock, `/cityworld` as the pre-apocalypse twin, the ruined-city 1:1 Nether (biomes,
ground, ores, lava seas, fortresses+bastions, heavier ruin), the Customize **Realms → Nether** toggle and its
`ruinedNether` pack lock, Nether trees (`#cityworld:nether_trees`), the experimental-settings warning skip,
the **world-freeze fix** (`RoadLot.decaySidewalk`) and **bastion caverns + ruined shafts**. Master jar
redeployed to `CityWork-ReForged`. Two follow-ups worth knowing: the Vivo look at a bastion shaft was
**inconclusive** (unlit Nether on llvmpipe — the measured campfire/halo counts are the evidence), and the
End is **not started**.

**Owner's in-game report on the first shipped build (2026-09-16), both fixed and pushed:**

- **Crimson/warped/soul-sand-valley had no ground** — `applyBiomeGround` only swapped grass/dirt/coarse
  dirt/podzol, so in the Nether (ground = the ore provider's netherrack) it never fired; its height gates are
  overworld datums (sea level, icecap) and are skipped there; grass counts as swappable there too, because
  parks and farms were laying lawns. Measured over a radius-6 sweep: soul sand valley 99 soul soil / 25
  netherrack, warped forest 30 nylium / 23, basalt deltas 13 basalt, nether wastes 804 netherrack, stray
  grass 60 → 8 and 12 → 2. ⚠ Basalt deltas had *looked* right all along because `LavaLakes` lines pools with
  basalt — a biome can pass a glance on someone else's blocks.
- **The bastion shaft stopped short** — it built to `streetLevel`, a planned datum. The vault hut's upward
  scan (`VaultLot.groundedHutFloor`) does not transfer: that column is solid rock, while a bastion sits in its
  own carved cavern, so the scan found air at once and campfires landed at y 50 under a y 76 surface.
  `Heightmap.Types.WORLD_SURFACE` answers it directly — deltas now −1/−1/−1/−8 (the −8 has a build overhead),
  and no shaft at all when the surface is not meaningfully above the roof.

**Confirmed working in game by the owner:** 1:1 portals, Nether trees in parks, no experimental warning,
nether wastes and basalt deltas.

### The End, second build — vanilla's islands, the city on the flat of them (2026-09-17)

**Shape of it.** Every End chunk is filled by a real vanilla End generator (`vanillaEnd()` —
`NoiseBasedChunkGenerator(TheEndBiomeSource, NoiseGeneratorSettings.END)` with its own `RandomState`), so the islands,
their undersides and the void are vanilla's everywhere, not only in the centre. CityWorld then runs **on top**:
`ShapeProvider_TheEnd` (chosen by `environment`, outranking the style, like the ore and cover providers) shapes
nothing; it *reports* vanilla's terrain to the planner, and the planner's one upstream rule does the rest — a chunk
is buildable only where all five `HeightInfo` samples stand exactly at street level. So roads and buildings exist
only on island tops; every other chunk is an `EndNatureLot`, which draws nothing, and gets vanilla's own biome
decoration (chorus). The centre (1,024 blocks) is still vanilla's alone — `inEndCentre` — and
`ShapeProvider_TheEnd.inDragonZone` keeps the planner out of it (the first probe planned a road over the podium: the
central island is flat at exactly the wrong height).

- **`worldgen/EndTerrain`** answers "how high is vanilla's island here" without generating. Vanilla's
  `getBaseHeight` measured **1.6–1.9 ms per column** (it rebuilds a `NoiseChunk` each call; 50,000 calls) — 40 s
  per platmap. `EndTerrain` reproduces `NoiseChunk` instead: the function inside the router's `interpolated` marker,
  evaluated at noise-cell corners (8×4×8) and interpolated trilinearly, solid where > 0; the 2D end-islands field
  (≈600 simplex lookups) memoised per column via a `DensityFunction.Visitor`. **0 of 2,880 columns wrong against
  vanilla, 0.42 ms per *chunk*** (≈1,100× per column). The self-test re-proves exactness on every branch
  (`end.terrain.wrong`), because a Minecraft version that reshapes the End router would break it silently.
- **The terrace.** Survey of vanilla's outer islands (10,000 chunks, seed 8675309): 37% of chunks are solid at all
  five samples; of those **57% top out within y 57..60 (top block)** and 76% vary by < 6 blocks in the chunk.
  Street level → share of solid chunks wholly within ±4: **59 → 66%**, 61 → 58%, 57 → 50%; within ±6: 80%. So
  `STREET_LEVEL = 59`, tops within ±4 (`TERRACE`) are planed to it and the next 4 (`BLEND`) ease back to natural
  height. It is a rule of the *terrain*, applied to every column of every chunk alike — that is why no
  chunk-square edge can appear (the first End's squares were the city's own slab).
- **The void is a strait.** A void column reports `VOID_FLOOR` (street − 4, below "sea level" 58), so a gap reads
  as sea and `RoadLot` crosses it with its ordinary bridge; the pylons stop at that height (stubs, not columns to
  y 0). Upstream's bridge search had no maximum length (its own TODO) and drew roads 40 chunks across the void;
  `ShapeProvider.getMaxBridgeReach()` (End: 10 chunks, everyone else unlimited → overworld plans unchanged) caps
  the **total** span — a per-side cap left the middle of a too-long gap paving itself, an orphan stretch of bridge.
- **Districts are graded by island, not by platmap.** The overworld ladder grades a platmap by how much of it is
  wild; here most "wild" is void, which graded nearly every island as farmland (**685 farm lots** in the first
  survey). `getContext` now counts only chunks that touch an island, and keeps to the city — no farm or outland
  contexts. ⚠ `PlatMap.isNaturalLot` is true for a lot *nobody has claimed yet*; use `!isEmptyLot && isNaturalLot`
  at that point in planning or everything reads as wilderness.
- **Nothing digs.** `CityWorldSettings.applyEndRealm()` turns off mines, sewers, cisterns, bunkers,
  caves, lava, ores, bones and fluids whatever the overworld twin has on; the provider answers "no" to every
  shaft/cave question. Measured over 169 chunks: below y 55 the only blocks are end stone and chorus.
- **Owner's first look (2026-09-17): "looking much better."** The odd glitch where an end city meets its
  neighbouring chunks, "but nothing that wouldn't be explained by the builders sculpting to build the buildings".
  Two asks, both done the same day: **basements back in** — `ShapeProvider.getMaxBasementFloors` (unlimited
  everywhere but the End) caps each `BuildingLot.depth` by the island's thickness under *that chunk*
  (`EndTerrain.chunkUndersides`, 4 blocks of cover, none where any column is void); measured over 169 chunks:
  basements to y 48, and the lowest block of every column is still end stone. And **bridge pylons** "either need
  to vanish or rest on obsidian": `RoadLot.placeBridgeColumn` — in the End each pylon column looks for real ground
  beneath it and stands on an obsidian footing, or is not drawn at all over void.
- **Palette, lights, and a pristine End (owner's three answers, 2026-09-17).** *"Blend it in"*: the new
  `#cityworld:build/end_stones` tag (purpur block + pillar, end stone bricks, obsidian, amethyst) is folded into the
  building/house/government/factory/water-tower pools **in the End only**, weighted at half of what each pool already
  holds → about one pick in three (`MaterialProvider`, after the MODERN fold). ⚠ A tag pool picks evenly, so an
  "accent" is as common as the staple: crying obsidian came out at 824 blocks against purpur's 711 in the first
  probe and was dropped. *End rods for street lights*: `RoadLot.generateLightPost` stacks two where the lamp goes;
  the fence post stays because the street signs hang from its top block. *Pristine*: the End never decays, whatever
  it mirrors — lore: the dragon kept people away until it was killed, which is why ZARP's voidlings only appear
  afterwards. `decayed: false` in the presets and `CityWorldRealms`, **and** defaulted in `context()` so an End
  created before today is pristine too; self-test `end.pristine`.
- **Owner's second look (2026-09-17): "looking good — bridges are fine now. But there's a bit TOO much, and not
  much nature, so BoP isn't triggering... it can be as much as half what's covered now."** Two separate faults:
  - **BoP could never have triggered.** TerraBlender adds End biomes by *mixing into `TheEndBiomeSource`*
    (`MixinTheEndBiomeSource`: four weighted `Area`s from `EndBiomeRegistry`, initialised by
    `LevelUtils.initializeBiomes` for each **dimension stem** at server start). Our stem holds CityWorld's generator
    and source, so TerraBlender never saw an End at all. Fix: `CityWorldEndBiomeSource` now asks the *real*
    `TheEndBiomeSource` inside `vanillaEnd()`, with `EndTerrain.sampler()` — a `Climate.Sampler` whose erosion is the
    memoised end-islands field (vanilla's own costs ~600 simplex evaluations a call) — and
    `TerraBlenderBridge.initializeEnd` calls TerraBlender's own `initializeBiomes` on that generator (reflection, soft
    dependency), which also sets the END surface-rule category on the End noise settings. The modded biomes are added
    to `possibleBiomes` (or their features never run), and wild chunks — nature lots and end-city chunks — now get
    `vanillaEnd().buildSurface`, which is where BoP's algal/null end stone comes from. Measured on 26.2 with BoP:
    census over 4,000 blocks end_wilds 15,887 / end_reef 10,882 / end_flats 5,994 / end_corruption 1,484 columns;
    a generated end_wilds area held 285 algal end stone, empyreal logs and leaves, endbloom, enderphyte.
  - **Thinning is by region** (`ShapeProvider_TheEnd.settled`): a slow simplex field (1/1100) splits the outer
    islands into city country and wild country; the terrace fades out with it, so wild ground is vanilla's exactly,
    and outside city country a column that happens to stand at street level is *reported* one higher so the planner
    never builds there. Share of island chunks built, 200×200 chunks: unthinned **26%**, −0.35 17%, −0.2 12%, 0.0 9%
    → threshold **−0.25**. ⚠ At 1/384 the patches were smaller than the road grid can use (intersections every five
    chunks, and `validateRoads` reclaims a platmap's roads unless one leaves it): 88 road lots to 630 buildings. A
    platmap with no roads now keeps no buildings (`validateLots`). `-Dcityworld.end.settled=<n>` with `survey:end`
    re-tunes it in one run per value.
- **Owner's third look (2026-09-17/18): BoP all there, city thinned — but whole regions were planed flat and
  empty**, F3 reading a Midrise/Neighborhood context over `EndNatureLot nature 100%`. Two causes. (1) Upstream's
  `PlatMap.validateRoads` reclaims every road in a platmap unless one reaches its edge; on an island, none can, so
  the roads went — and the no-streets-no-city rule then cleared the buildings. `ShapeProvider.keepsIsolatedRoads()`
  (End only) skips the reclaim. (2) The terrace moved blocks everywhere in city country. The planner is still *told*
  the terrace everywhere (buildable cannot depend on built), but `preGenerateChunk` now levels only under a built
  lot and across a 12-block `APRON` beside one. Coverage with roads kept: unthinned 28%, −0.25 16%, 0.0 9% →
  threshold **−0.2**. Diagnosed from the owner's F3 line in one screenshot; `PLANvWORLD` in the probe (per chunk:
  planned lot + blocks standing above the street) is the tool for the next "the map says city, the world says empty".
- **Biomes are vanilla's.** `CityWorldEndBiomeSource` reads the same end-islands field through `EndTerrain`
  (`TheEndBiomeSource`'s own sample point and thresholds). ⚠ It is bound in **`createState`**, not at first chunk:
  structure placement asks for biomes before any chunk exists, and unbound it answered "barrens" — the probe's
  locate ground through 87,000 candidate cells in five minutes and found no end city. After: 7 of 7 found.
- **End cities.** Both gates (lowest of four columns ≥ y 60, highlands/midlands) pass in 8.5% of surveyed chunks.
  2 of 7 located starts fell inside a CityWorld lot, so `endStructureHere` makes CityWorld draw nothing in any chunk
  a structure piece overlaps (checked in `fillFromNoise` and decoration; the chunk decorates as vanilla).
- **Realms are the default now.** All 13 `world_preset/*.json` define the ruined Nether and the CityWorld End;
  the Customize toggles read the selected dimensions, so they open on "on" and can still go back to Vanilla. A
  dedicated server gets them too — **which retires the `run/world/datapacks` recipe below for the End and Nether**
  (the generator line is still the first thing to read in any probe).

**Tools added for this.** `-Dcityworld.probe=survey:end` (with `probe.dim=minecraft:the_end`): on a vanilla End it
surveys surface heights and checks `EndTerrain` against `getBaseHeight`; on CityWorld's it prints the **plan as a
chunk map** (`PLAN` lines: void, island edge, wild island, `#` road, `B` structure) plus the end-city gates —
planning only, no chunk generated, 5 s for 10,000 chunks. `-Dcityworld.probe.layers=<y1>..<y2>` tallies each layer
of a sweep. **`scripts/region_render.py`** renders a box of a saved world to a PNG (plan above, side elevation
below) with no dependencies — shape is what the End was about, and block tallies cannot show it. 1.21.11 saves the
End to `run/world/DIM1/region`; 26.x to `dimensions/minecraft/the_end/region`.

### The End, first build (2026-09-16) — superseded, kept for what it measured

> Replaced on 2026-09-17: CityWorld built its own FLOATING-shaped islands outside the centre, as the overworld's
> plain twin. In game it read as square-edged slabs with solid chunk boundaries and mines hanging underneath.

**Shape of it.** `cityworld:end` (`CityWorldEndBiomeSource`) + the generator's `environment: "the_end"`, on
**vanilla's `minecraft:the_end` dimension type** (1.21.11 gives the dragon fight only to that type; 26.x asks
the type's `has_ender_dragon_fight`, which vanilla's sets). Within **1,024 blocks of the origin — vanilla's own
radius, the `x²+z² <= 4096` sections test `TheEndBiomeSource` uses — the chunk is generated by a real vanilla
End generator** (`NoiseBasedChunkGenerator(TheEndBiomeSource.create(biomes), NoiseGeneratorSettings.END)`, its
own `RandomState`, built lazily via `ServerLifecycleHooks`): `fillFromNoise`, `buildSurface` and
`applyBiomeDecoration` all delegate, so the central island, the obsidian pillars (an `end_spike` feature of
`the_end`), the spawn platform and the void ring are vanilla's. Outside it CityWorld builds FLOATING-shaped
islands in end stone (`OreProvider_TheEnd`: end stone strata, **no fluids — its seas are the void**, End
accents for ores; `CoverProvider_TheEnd`: chorus flowers, nothing else). Biomes follow island height —
highlands ≥ sea+24, midlands ≥ sea+8, barrens ≥ sea-8, else small islands — and all five are in
`possibleBiomes`, which is what lets **`minecraft:end_cities`** (added to `#cityworld:allowed`) place at all.
Customize gains **Realms → End** (default vanilla) with a `cityworldEnd` pack lock.

**First probe (seed 8675309, end spike datapack).** Centre (0,0, r=4): End Stone 114,453 + **Obsidian 2,884**,
biome `the_end` across all 2,304 columns — vanilla's island and spikes. Outer (chunk 100,100, r=3): End Stone
149,173, city blocks on the islands, chorus plant/flower on highlands, biomes barrens 2,040 / midlands 264.
Three faults found and fixed: a **bedrock floor** (708 blocks — the End must be void below), **lush-cave
decoration** (moss, cave vines, dripleaf, spore blossoms) and **lava-lake basalt** (708) leaking in; the lush
and lava passes are now overworld/Nether-gated.

**Still to verify:** end city placement (needs ground ≥ y 60 in highlands/midlands — `find:structure:minecraft:end_city`),
gateways landing on end stone, and the dragon fight end to end on a real client.


### BoP in the Nether — swept 2026-09-16 (owner's in-game report)

**What was actually wrong, and what wasn't:**

- **Flesh tendons were a real bug with a ground cause.** Visceral Heap generated on netherrack, so
  `flesh_tendon`/`hanging_flesh_tendons` had nothing to attach to: 0–2 across a 49x49-chunk sweep. With a
  `cityworld:ground` entry (flesh over porous flesh) they measure **61 tendons + 49 strands**. The owner
  guessed "might be taste"; it was not.
- **Caves under crimson/warped were bare because of CityWorld.** `placeCaveDecoration` returns early unless
  the chunk holds a *cave-pool* biome, and the Nether/End sources have no pool — so `UNDERGROUND_DECORATION`
  and `LOCAL_MODIFICATIONS` ran only on wild NATURE lots (which take vanilla's whole pass via `super`). A
  pool-less dimension now runs the features of the biomes present in the chunk, those two steps only
  (`VEGETAL_DECORATION` anchors to the heightmap and would decorate rooftops). Measured off → on: rose quartz
  buds 333 → 759, orpiment 7,436 → 9,271, pus bubbles 2 → 80, eyebulbs 2 → 24.
- **Ground: only two of the five BoP Nether biomes need an entry** — `withered_abyss` (blackstone),
  `visceral_heap` (flesh). Measured against a *vanilla* BoP Nether: erupting inferno (329 orpiment + 292 buds),
  crystalline chasm (202 large rose quartz buds) and undergrowth (930 brambles, 138 burning blossom) are
  netherrack whose character is entirely features.
- **⚠ Willow is not a Nether plant.** BoP grows willow trees only in `subtropics`/`wetland`; undergrowth plants
  **hellbark**. The willow-vine *block* reaches the Nether only through `nether_vines`, which hangs strands from
  ceilings — 634 in the sweep, **every one enclosed** (0 with open air above, vs orpiment buds 229 open / 556
  covered). "No willow vines in the wild" is therefore not a bug to fix.
- **⚠ My "one cause, five symptoms" reading was wrong**, and the A/B caught it: willow vine 622 → 633 with the
  fix off → on, i.e. BoP features were already generating in bulk via wild lots. The fix is worth having; it was
  not the explanation.
- **⚠ Blackstone spines/bulbs: fine all along — confirmed in game by the owner** ("Withered has spines and
  obsidian patches"). I reported zero three times; twice the biome was absent from the swept area, and the
  third time the probe's own matcher was broken (below). `withered_abyss` is real but uncommon: 6,080 of
  251,001 sampled columns. Check the biome is present before calling a feature missing — and when the probe
  disagrees with the owner's eyes, suspect the probe.

**Probe traps this cost (all mine):** a roofed dimension's `WORLD_SURFACE` is the *ceiling* (every Nether biome
read as bedrock); scanning down from it finds the netherrack *under* the roof (crimson forest "23,702 netherrack,
no nylium"); a 3x3 region sits in ONE biome so it can never witness another's features (sweep-wide tallies now);
`JAVA_TOOL_OPTIONS` splits on spaces, so `-Dcityworld.probe.where=Willow Vine` kills the JVM — match block ids;
and a shell without `JAVA_HOME` fails instantly and looks like a code fault. Probe gained
`-Dcityworld.probe.where=<block_id,...>` (y-bands, open-vs-covered, and the blocks directly above/below).

**⚠ The probe's `where` matcher was itself broken (found 2026-09-16, fixed).** It compared the block's
registry **path alone** against whatever was passed, so a *namespaced* id — `minecraft:obsidian`, the obvious
reading of "match block ids" and the only unambiguous way to name a modded block — matched nothing and
printed a confident `0`. Bare paths (`willow_vine`) had always worked, which is exactly why it went unnoticed.
It now accepts either form. This produced three wasted runs and one wrong report to the owner. **A diagnostic
that answers "none" when it means "I did not understand the question" is worse than no diagnostic at all.**
Two more: the **server watchdog kills any sweep over 60s** (`java.lang.Error: ServerWatchdog detected that a
single server tick took 60.00 seconds`, thrown inside the probe's own `getChunk` — it runs as one long tick),
so probe runs set `max-tick-time=-1` in the gitignored `run/server.properties`; and on 26.2 a Nether sweep
logs ~196,000 `Detected unsafe terrain read during worldgen` errors into a 46MB log, which is what pushed that
run over the limit. New mode **`-Dcityworld.probe=find:biome:<id>`** answers "is this biome anywhere near?"
from the biome source with **no chunk generation at all**, plus a census of what it did find.

### BoP second report — the caves had no biome at all (2026-09-16)

The owner, on the deployed build: "crimson and warped look great on the surface, but unlike some others they
don't seem to want to do anything with the caves below"; and "same for all the biomes with a surface really".
He was right, and it was never crimson/warped specific.

- **Cause: `applyBiomeGround` only ever swapped the TOP of a column.** CityWorld never runs a biome's surface
  rules; vanilla's nether gets nylium/soul soil/basalt from rules that apply to *every* air-facing face,
  including the ones inside caves. Ours touched the surface and nothing else, so underground every biome was
  raw netherrack — right fog, right canopy, a cave system belonging to no biome.
- **Fix: `Support/NetherCaveGround`** coats air-facing cave **floors** with the biome's ground. Floors only,
  which is both what vanilla does (nylium floor, netherrack walls and ceiling) and what the features want —
  BoP's flesh tendons grow *upward*, so a coated floor is what puts them in a cave. It reads raw block states
  through one `MutableBlockPos` rather than `SupportBlocks`'s per-read wrapper: unlike `LushCaves` (~5% of
  columns) this runs on every nether column, and the wrapper would allocate ~30,000 objects per chunk.
- **Measured (26.2, seed 8675309, ruined Nether, centre 0,0 r=6):** soul soil **1,258** — **1,082 covered vs
  176 open-sky**, y-bands 0→64 with **591 below y48**, and **Netherrack directly below (832)**. The surface
  pass can only write at a column's terrain top, and nothing else in the codebase *writes* soul soil
  (`CoverProvider_Nether` and `PlatLot` only read it via `isOfTypes`; `OreProvider_Nether` lays soul *sand*),
  so soul soil on netherrack at y0–48 with air above is cave-floor coating and nothing else.
- **⚠ The first "proof" of this was worthless and shipped anyway.** It measured crimson nylium on a
  `runServer` world — whose Nether is **vanilla** (below) — where nylium on cave floors is exactly what
  vanilla's own surface rules produce. Four consecutive probe runs measured the wrong world before the
  `PROBE: dimension ... generator` line was read. **Read that line first, every time.**
- **Rose quartz pillars — placement dilution, not cave size and not a tag.** See the dedicated section below.
  Two wrong diagnoses were published before the right one: the `#minecraft:dripstone_replaceable_blocks` tag
  (it only gates growing *into* solid — the pillar builds in cave air), then cave size, from **inverting**
  `max_column_radius_to_cave_height_ratio`. That ratio **caps the radius from the height**; it does not demand
  height. Vanilla's `LargeDripstoneFeature`, which BoP's copies, rejects a column only at
  `column$range.height() < 4`.
- **Decided, not a bug:** flesh tendons grow upward forever because they are meant to reach a nether ceiling
  and ours has none. Owner: "I like it — tag it as noticed and decided not a bug." Do not "fix" this.
- **Confirmed in game by the owner:** flesh tendons ("suitably creepy"), withered abyss spines + obsidian
  patches, willow vines in caves.

### ⚠ `runServer` does NOT give you the ruined Nether (2026-09-16)

`world_preset/city.json` defines a **stock vanilla Nether** (`minecraft:noise` + `minecraft:nether`). The
ruined one is swapped in by `CityWorldRealms.withNether` at **world creation**, driven by the Customize
toggle — a path a dedicated server started from `level-type=cityworld:city` never takes. So every headless
Nether probe silently measures vanilla, and BoP's biomes still appear (BoP injects into vanilla's Nether),
which makes the wrong world look convincingly right.

**To probe the real thing,** drop a datapack in `run/world/datapacks/<name>/` (create it *after* wiping
`run/world`, before starting) with `pack.mcmeta` (`pack_format` 46 on 26.2) and an override of
`data/cityworld/worldgen/world_preset/city.json` whose Nether is
`{"type": "cityworld:ruined_nether", "generator": {"type": "cityworld:city", "twin_of": "minecraft:overworld",
"style": "apocalypse", "decayed": true, "environment": "nether", "biome_source": {"type": "cityworld:nether"}}}`.
Confirm with the probe's own `PROBE: dimension ... generator CityWorldChunkGenerator` line before believing a
single number.

**⚠ And generate before asking for biomes.** `find:biome` sampled the biome source at server start, before any
chunk existed; the Nether/End sources classify through a context bound only during generation, so unbound they
answered `nether_wastes` for all 63,001 columns of a world that plainly held six biomes. It now forces one
chunk first.

### Chunkier Nether caves (2026-09-16)

Owner: "the width and height of the cave carvers are variables — can we adjust them for Nether so it averages
a little bigger. Same noodles and holes, just chunkier?" Done, in `ShapeProvider_Normal`: the Nether uses
`netherWormEps` 0.125 (vs 0.095), `netherCheeseThreshold` 0.845 (vs 0.865) and `netherCaveThreshold` 0.70 (vs
0.75). **Only iso-levels move** — widening a threshold grows the caves already there, in place. The scales
(`wormScale`, `wormScaleY`, `cheeseScale`) are deliberately untouched: a frequency change resamples the noise
and *moves* the tunnels, which would be different caves rather than bigger ones.

**Measured (26.2, ruined Nether, centre 0,0 r=6, same seed):** Netherrack **655,149 → 639,517** (−15,632,
−2.4% of standing rock), soul soil **1,258 → 1,490** (+18% — more cave floor for `NetherCaveGround` to coat),
basalt 39,828 → 41,152.

**Amplified further (owner: "I'm happy for tunnels to be bigger — it's supposed to be very cavernous").** The
**Y scales are the amplifier and they are safe to move**: a *horizontal* scale change resamples the field and
relocates the caves, but changing only the Y scale rescales one axis, so the pattern at any (x, z) is the same
one stretched vertically — same caves, same footprints, taller. `cheeseScaleY` sampling Y at **double** the
horizontal frequency is why every cavern was squashed to half height. Nether now: `wormEps` 0.150,
`wormScaleY` 1/140, `cheeseThreshold` 0.830, `cheeseScaleY` `cheeseScale*0.9`, `caveThreshold` 0.68.
Measured: columns clearing 9 blocks of headroom **33% → 52%** (12-block bucket 176 → 452, 16-block 106 → 285),
netherrack 638,621 → 626,172.

The probe gained **cave headroom** — the tallest unbroken air run per column, bucketed, plus the share
clearing 9 blocks. A block tally cannot answer "can a feature needing N blocks of height stand here": fewer
solid blocks can mean wider caves *or* taller ones, and a −2.4% netherrack reading came with zero change in
pillars.

### Rose quartz pillars: BoP's placement, diluted by our taller Nether (solved 2026-09-16)

**Cause.** BoP places `large_rose_quartz` with `count: 6` over a `height_range` spanning the dimension —
tuned for vanilla's 128-block Nether. The ruined Nether is full height (−64..319), ~3x taller, so the same six
attempts scatter over three times the column and nearly all land in solid rock or open sky. Cave size was
never the constraint: amplifying the caves moved `Block of Rose Quartz` 9 → 6 (noise) even as headroom went
33% → 52%.

**Measured** (26.2, ruined Nether, centre 0,0 r=6, same seed), by datapack override in the probe world:

| placement | Block of Rose Quartz |
|---|---|
| BoP's shipped `count 6`, dimension-wide | **6** |
| `count 24`, y −50..100 | **314** |
| `count 6` (BoP's own density), y −50..100 | **75** — 44 with quartz directly above *and* below |

**Shipped:** `data/biomesoplenty/worldgen/placed_feature/large_rose_quartz.json` in our jar, keeping BoP's
own `count: 6` and only aiming the band at where our caves are. The owner chose the in-jar override over an
instance-only pack or an opt-in built-in pack, accepting that it also applies to a CityWorld+BoP player on a
stock vanilla Nether (band 0..100 rather than 0..128). ⚠ It is an override of another mod's file, so **mod
resource load order decides who wins** — verified by measurement from the jar, not assumed.

**Next:** optional Nether polish — bastion shaft look in-game on real hardware, a server-side way to choose
the ruined Nether (the probe datapack above is the pattern). Note the same dilution applies in principle to
*every* BoP Nether feature whose `height_range` spans the dimension; only rose quartz was reported, and its
buds/clusters look right, so nothing else has been changed.

## ▶ The ZARP realms arc (opened 2026-09-15)

**Goal (owner):** CityWorld in the ZARP modpack. (1) New single-player worlds locked to
`cityworld:apocalypse`; (2) a **ruined-city Nether** at 1:1 — same seed, same city plan, more ruined,
"nature" = Nether biomes incl. BoP; (3) a **CityWorld End** — vanilla central island + dragon fight,
CityWorld buildings on the outer islands, chorus/End biomes, end cities still spawning.

**Owner's decisions (2026-09-15, all the recommended options):**

- Nether is **full height, no roof**: `-64..319` like the overworld so the city stands at identical heights.
- Nether keeps **fortresses + bastions** (blaze rods → eyes of ender → the End is still reachable).
- Nether/End variants ship as **Customize toggles** (default vanilla), not a change to the Apocalypse
  preset — other CityWorld users are unaffected; the pack config turns them on and locks them.
- The lock is **type locked, settings open**: World Type greyed, Customize works, its style picker locked.

**Order, cheapest proof first:** (1) the lock — **built, see below**; (2) a Nether spike; (3) the End.

### 1. The world-type lock

`config/cityworld-startup.toml` → `[worldCreation] lockedWorldPreset = "cityworld:apocalypse"`
(`client/CityWorldPackConfig`, `client/WorldTypeLock`). **STARTUP, not CLIENT**: FML opens a STARTUP config
on registration (checked in `ConfigTracker` bytecode, loader 10.0.36); CLIENT loads at a later stage and
`PresetEditorManager.init` (from `ClientHooks.initClientHooks`) is not guaranteed to follow it. Vanilla
hardcodes `WorldPresets.NORMAL` in `CreateWorldScreen.openFresh`, so there is no data-only lock: the hook
selects the preset (only if not already — init re-runs on return from Customize), trims the ui state's
mutable preset lists to it (re-trimmed by a ui-state listener, since `setSettings` refills them), and greys
the World Type button each frame (it lives in a private tab class and its own listener re-enables it).
Only `cityworld:city` had a Customize editor; the locked preset now gets one too, style picker greyed.
A dedicated server already takes `level-type=cityworld:apocalypse`.

**Verified 2026-09-15 on a real 1.21.11 client** (WSLg, a throwaway self-driving probe, not committed):
opens on `cityworld:apocalypse` with both preset lists cut to 1; a `setSettings` refresh and a forced
`setWorldType(minecraft:normal)` both left it on apocalypse; World Type button `active=false`; Customize
present with "Style: Apocalypse" greyed (screenshots checked). Compiles on 26.1 and 26.2 — 26.2 only needs
its `minecraft.gui.setScreen` spelling in `onStyleChanged`. The probe also caught a **pre-existing** gap:
`generator.cityworld.apocalypse` was never in `en_us.json`, so the World Type button showed the raw key —
fixed. Future client checks for this arc belong on **Vivo** (see "Vivo — the shared test machine"): the
WSLg window lands on the owner's desktop.

### 1b. `/cityworld` = the city before the fall (owner, 2026-09-15)

For the quest's flashback/time travel. `cityworld:city` (`data/cityworld/dimension/city.json`) is now
`"twin_of": "minecraft:overworld"` + `"decayed": false`. **`twin_of`** (new optional generator field) makes
the context take the named dimension's CityWorld style and settings at runtime (`twinSource()` via
`ServerLifecycleHooks`) — static JSON can't name a Customize world's inline settings. Same seed + style +
settings = same plan; `decayed` picks the era. The dimension's own `style`/`settings` stay as the fallback
for a non-CityWorld overworld. Biomes come from the twin's own biome source (a source binds to one context).

**`decayed: false` is now "pristine"**, and it had a bug: the override ran *before*
`validateSettingsAgainstWorldStyle`, which switches decay back on for APOCALYPSE/DESTROYED, so a pristine
twin of a ruined world came out ruined. It now runs after, and additionally sets the runtime-only
`CityWorldSettings.pristine` (overgrowth off, `spawnBaddies` back to the data's value).
`isApocalypseStyle()` is false when pristine (grim pools, `ApocalypseSpawners` — the latter switched from
`worldStyle ==` to the method), while `worldStyle` stays APOCALYPSE so the **vault** (a planning decision
in `NatureContext`) still plans. Rule: planning code tests `worldStyle`, drawing code tests the methods.

**Measured, not assumed:** the first self-test run of this failed — 395 of 96,100 lots differed.
`OutlandContext` only plans upstream's woodworks/stoneworks yards when `includeDecayedBuildings` is off, a
planning decision reading a drawing setting. Fixed with the runtime-only `planDecayedBuildings` (the value
before the per-dimension override), which planning code reads instead. Any future planning-side read of a
decay/overgrowth setting must use the plan's value, or twins drift apart — `twin.differ` will say so.

Self-test: `twin.lots`/`twin.differ` (APOCALYPSE vs its pristine twin, lot class by lot class, after first
asserting the ruined one really is ruined) and `twin.dimension.*` (runtime: `cityworld:city` resolved its
twin, same style as the overworld, pristine). The Nether reuses the same seam with `decayed: true`.

### 2. Nether — verified facts (1.21.11 sources)

- **1:1 is a dimension-type field.** `NetherPortalBlock.getPortalDestination` picks the target by *key*
  (`Level.NETHER` ↔ `Level.OVERWORLD`) and scales by `DimensionType.getTeleportationScale` =
  `coordinateScale` ratio. A custom `cityworld:nether` dimension type with `coordinate_scale: 1.0` on the
  `minecraft:the_nether` level stem gives 1:1. Nothing else keys off `BuiltinDimensionTypes.NETHER` except
  `WorldDimensions` (lifecycle/experimental check) — Nether behaviour (beds explode, piglins, fog) is the
  type's `EnvironmentAttributeMap`, so copy vanilla's attributes into ours.
- **The generator hardcodes overworld heights**: `getMinY() = -64`, `getGenDepth() = 384`. Fine for the
  chosen full-height Nether (type `min_y -64, height 384`), but the End keeps vanilla's `0..256` type, so
  these must come from the dimension there.
- **Same plan, more ruin — the precedent exists.** The `cityworld:city` dimension is already "same seed,
  `decayed: true`". Plan-affecting settings must match the overworld's or the plan diverges; the
  self-test's plan hash (`--compare`) is the check. Decay intensity (`Decay.buildingIntensity`,
  `roadIntensity`, `oddsOfDecayFire`) is a settings knob, not code.
- **Upstream had a Nether environment** that the port dropped: `worldEnvironment` is hardwired `NORMAL`
  (`CityWorldGenerator`). `OreProvider_Nether` (netherrack strata, lava fluids, quartz/glowstone/soul
  sand ores) and `CoverProvider_Nether` (extends Decayed; crops/flowers/trees → nether flora, fire) are
  small files at `251078e`. `FarmLot` already branches on `Environment.NETHER` (netherwart).
- **Biomes need a Nether source.** CityWorld pulls biomes from its own sources; `TerraBlenderBridge` only
  harvests `RegionType.OVERWORLD` (BoP's Nether biomes arrive as TerraBlender NETHER regions).
- **Structures:** `minecraft:nether_complexes` (fortress 2 : bastion 3, random_spread 27/4) gated by
  `#has_structure/nether_fortress` / `bastion_remnant`. The allow-list tag seam (`cityworld:allowed`) and
  vanilla's own biome filtering carry over — the biome source must emit tagged Nether biomes.

### 2b. Nether spike — built and probed (2026-09-15)

**Pieces:** `dimension_type/ruined_nether.json` (vanilla Nether attributes, `coordinate_scale` 1, `-64..319`,
`has_ceiling` false); generator field **`environment`** (`"nether"` → `CityWorldGenerator.worldEnvironment`);
`OreProvider_Nether` (netherrack over blackstone, lava seas on magma, Nether ores), `CoverProvider_Nether`
(roots/fungus on nylium, soul fire, netherwart for crops); `CityWorldNetherBiomeSource` (`cityworld:nether`,
`#cityworld:nether_pool` = `#minecraft:is_nether` + `#c:is_nether`); `CityWorldSettings.applyNetherRuin()`
(decay ×2 floor 1.2, decay fires on ≥0.15, no pristine roads/buildings, no overgrowth — drawing only, plan
untouched); ground-map entries for the five vanilla Nether biomes; `minecraft:nether_complexes` in the
allowed structure tag; `CaveRegions.none()`/`SurfaceRegions.none()`; `CityWorldRealms` builds the stem in
code for the Customize toggle and the pack lock.

**How to probe it:** a world datapack overriding `data/minecraft/dimension/the_nether.json` — datapack stems
beat the preset's (`WorldDimensions.bake` checks the datapack registry first) — plus the probe's new
`-Dcityworld.probe.dim=minecraft:the_nether`, which also dumps a 3x3-chunk full-height block tally, surface
biomes, and a no-generation climate sample (percentiles + the biome split `classify` gives over ~12 km).

**First probe (seed 8675309, chunk 0,0, apocalypse overworld):** generator installed; a ruined building
interior (bookshelves, shelves, candles) in netherrack/blackstone with magma, lava, ancient debris (16),
quartz and gold ore, 171 fire. Climate: temperature p5/25/50/75/95 = .136/.442/.615/.776/.981 (warm-leaning,
`climateWarmth`), humidity .047/.316/.506/.697/.944. Raw-anchor split over 147k samples: basalt 26%,
crimson 28%, wastes 22%, soul sand 12%, warped 11% — so the anchors moved to rank space. ⚠ I first read the
3x3 region's "2,287 wastes / 17 basalt" as an imbalance; it was one climate region. Sample at scale.

**Rank-space split, measured (147k samples):** basalt 19.5%, crimson 21.3%, wastes 17.9%, soul sand 21.8%,
warped 19.5%.

**Seen on a real client (Vivo `:2`, 2026-09-15, config `lockedWorldPreset = cityworld:apocalypse`,
`ruinedNether = cityworld`, seed 8675309):** World Type greyed at "CityWorld: Apocalypse"; Customize shows
"Style: Apocalypse" and the new **Realms → "Nether: Ruined city (1:1)"** both greyed. Creating the world
raised vanilla's **"experimental settings" warning** — `WorldDimensions.checkStability` only calls a Nether
stable on the built-in Nether type with a `NoiseBasedChunkGenerator`, so any CityWorld Nether is experimental
(the CityWorld overworld is not: `isStableOverworld` only checks the type). NeoForge confirms it so it is
shown once, at creation. Suppressing it means intercepting that `ConfirmScreen` — an owner decision, not done.
`execute in minecraft:the_nether run tp @s ~ 130 ~` landed at the same x/z inside **the same weathered-copper
tower, ruined**: netherrack through the floors, red fog, and far too much fire — the data default
`oddsOfDecayFire` 0.20 set most rubble alight, so the Nether now uses 0.08. Wide views on llvmpipe showed
stale frames after a teleport (chat confirmed the move; the picture did not change) — judge scale from the
probe's tallies, not a skyline screenshot.

**⚠ The dimension type is per-branch data.** `ruined_nether.json` copied from 1.21.11 **broke 26.1 and 26.2
completely** — registry loading failed (`No key has_ender_dragon_fight`), so no server or world could start —
while both branches compiled and built green. Only the per-version self-test caught it. 26.x's
`DimensionType` gained a required `has_ender_dragon_fight` (and `default_clock`, optional) and vanilla added the
`minecraft:visual/ambient_light_color` attribute. Each branch's file is built from **that version's own**
`data/minecraft/dimension_type/the_nether.json` (in `~/.gradle/caches/neoformruntime/artifacts/minecraft_<v>_client.jar`)
with scale 1, `-64..319`, no roof — so on a cherry-pick, keep the branch's copy. Any future dimension-type or
other registry JSON (the End) needs the same per-version treatment, and **a green build is not evidence**:
run the self-test on every branch before deploying.

**The "experimental settings" warning — solved (2026-09-15).** The owner reported it had *always* shown for
CityWorld worlds, and the cause is not the Nether: `WorldDimensions.bake` makes a world stable only with
exactly the three vanilla dimensions (`list.size() == VANILLA_DIMENSION_COUNT`), and `cityworld:city` is a
fourth. `client/ExperimentalWarningSkip` cancels the `ConfirmScreen` as it opens (`ScreenEvent.Opening`, current
screen `CreateWorldScreen`, title key `selectWorld.warning.experimental.title`) and answers its `callback`
(access-transformed public) on the next tick via `Minecraft.schedule` — but only if no experimental feature
flags are on, no non-`cityworld` registry in the STATIC/WORLDGEN layers is unstable, and every dimension is a
CityWorld generator or passes a replica of vanilla's private `isVanillaLike`. Seen on Vivo: one click on Create
New World went straight into the world, log line "skipped the experimental-settings warning".

**Nether trees.** `CoverProvider_Nether` turns every tree request into a feature from
`#cityworld:nether_trees` (configured-feature tag: vanilla `crimson_fungus_planted`, `warped_fungus_planted`,
`huge_red_mushroom`, `huge_brown_mushroom`; optional `biomesoplenty:hellbark_tree`/`big_hellbark_tree` — ids read
from BoP 26.x's jar), placed with `ConfiguredFeature.place` on `RealBlocks.getServerLevel()` after laying the
matching nylium (huge fungi require their own; mushrooms take any `MUSHROOM_GROW_BLOCK`). **Measured first:**
the "parks grow overworld trees" worry was wrong the other way — a decayed `ParkLot` calls `destroyLot` and plants
*nothing* (upstream), in the Apocalypse overworld and the Nether alike; the first park probe (chunk -20,-20)
found no stems, caps or even sprouts. The Nether branch now plants trees on whatever ground survived the wreck.

**⚠ The first in-game Nether hung the whole world (owner, 2026-09-15).** Chunks stopped arriving (black void),
and leaving hung on "Saving world". No exception, no crash report. Diagnosed from the running game, not guessed:
Windows `jstack.exe` from Gradle's Windows JDK (`C:\Users\darre\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2`
— the CurseForge runtime is a JRE with no `jcmd`) against the `javaw` PID, **two dumps ten seconds apart**: one
worker RUNNABLE with CPU 639.6 s → 650.1 s inside `RoadLot.decaySidewalk` (line 1637), every other worker idle,
the server thread parked in `ServerChunkCache.getChunk` waiting on that chunk. Cause: upstream's
`while (amount > 0)` only decrements when the block above a random sidewalk cell is empty, so a sidewalk wholly
covered — under the Nether's lava sea, under burning rubble — never exits. Fixed with an attempt cap
(4× the area; ordinary sidewalks finish long before it). The chunk never completed, so it was never saved, and
regenerates with the fix. **Proven on the owner's own world** (copied save, seed 4007804917611692315): a
radius-10 sweep on the *old* code around the saved position did not hang — the stuck chunk was further out, and
covered-ness depends on neighbours decorating first, so a one-at-a-time sweep need not hit it — but a radius-32
sweep on the fixed code (4,224 chunks, all generated) logged `decaySidewalk gave up with 3 left at chunk -166, -88`:
the sidewalk that hung the world, inside the owner's view distance. Probe gained `-Dcityworld.probe.radius=N` (generate every chunk within N, logging each
first, so a hang names its chunk) and `find:structure:<id>`.

**Bastions: cavern + ruined shaft (owner's pick, 2026-09-15).** `#cityworld:carve_cavern`
(`data/cityworld/tags/worldgen/structure/`, ships `minecraft:bastion_remnant`) widens `carveForStructures` beyond the
beard adaptations, so a bastion gets the same carved cavern an ancient city does. `drawCavernShafts` (end of
`applyBiomeDecoration`, the structure's start chunk only) draws a 5x5 cracked-polished-blackstone shaft with a
ladder and shroomlight, a broken collar and a soul campfire at street level, down onto the highest roof under
one of three candidate columns. **Measured first:** the nearest bastion in the owner's world (-400, 208, a
NatureLot on y 54 ground) has a start box of **y 31..86** over 93 pieces — most tops y 33..55, but towers to
y 74..86, above the y 64 street. So bastions are *not* always buried; they already broke the surface before
any of this. **Twelve more starts on a 1,600-block ring all did the same:** boxes from y 29..32 up to y 75..102
over a y 64 street, in NatureLot, FarmLot, BunkerLot, FactoryBuildingLot, OfficeBuildingLot, ClipboardLot
alike — a tower or two breaks the surface while the bulk sits at y 33..55. A "only if wholly buried" shaft
therefore never fired (0 ladders in every start chunk). The shaft is the way *down to the bulk*: of a 3x3 grid
of columns over the start chunk it lands on the highest roof still four under the street, never on a tower.
In the start chunk alone that found a low roof for only 2 of 12, so the column is chosen over the **whole
footprint** (4-block grid, two blocks inside a chunk) and drawn only by the chunk that owns it — deterministic
from the pieces, so one shaft per bastion.

**How often a shaft lands, measured over the same 12:** 7 of 12 get one (soul campfires counted across every
chunk of the footprint; ladders alone are no proxy — city buildings have their own). The five misses are the
**tall bastions** (boxes to y 95..102, bridge-type): no column has a roof four blocks under the street, because
their pieces sit at or above it — those are walked into rather than climbed down to. Relaxing the landing
requirement from a 5x5 to a 3x3 core changed nothing (same 7), so the limit is the bastion's shape, not the rule.

**The cavern is real, measured with a control:** cells just outside every piece (within 3 blocks) and below
the street — solid netherrack unless carved — were 78–100% air in 10 of the 12 sampled start chunks
(e.g. 1102/1200, 1125/1200, 877/960); the two exceptions had tiny samples where the pieces barely reach the
start chunk (0/48, 87/198).
Probe: `find:structure:<id>` plus `-Dcityworld.probe.samples=N` (N starts on a 1,600-block ring, each logged
with its Y range, street, lot, buried-or-not and ladders in the start chunk).

**Open:** bastions start at absolute y 33 (buried under a full-height city); fortresses at y 48-70 cut
through streets; parks/yards still pick overworld trees via `TreeProvider`; building water stays water;
BoP Nether biomes unmeasured; a dedicated server can only get it by datapack today.

### 3. End — verified facts (1.21.11 sources)

- **The dragon fight needs the vanilla End type.** `ServerLevel` creates `EndDragonFight` only when
  `dimension() == Level.END && dimensionTypeRegistration().is(BuiltinDimensionTypes.END)`. Keep
  `minecraft:the_end` as the type.
  **26.x differs:** there it is `if (this.dimensionType().hasEnderDragonFight())` (`ServerLevel` line 304 on
  26.1.2) — a `has_ender_dragon_fight` field on the type, no key or builtin-type check. So on 26.x a custom End
  type could keep the fight; on 1.21.11 it cannot. Keeping `minecraft:the_end` works on all three.
- **Vanilla's End biome source cannot run under our generator.** `TheEndBiomeSource` reads
  `sampler.erosion()`, and `ChunkMap` only builds a real `RandomState` for a `NoiseBasedChunkGenerator`
  (dummy settings otherwise). We need our own End biome source (`the_end` within 64 sections of 0,0 —
  vanilla's own radius — then highlands/midlands/barrens/small islands from CityWorld noise).
- **Central island:** the pillars (`end_spike`) and platform are *biome features* of `minecraft:the_end`,
  and the exit podium is placed by `EndDragonFight` at the heightmap over 0,0. Plan: delegate the central
  zone to vanilla End noise generation, CityWorld outside it.
- **End cities** (`end_cities`, random_spread 20/11, biomes highlands+midlands) refuse a start whose
  lowest corner of a 5×5 box is below **y 60** (`EndCityStructure.findGenerationPoint`).
- **Gateways** land you on the nearest **`END_STONE`** with two non-full blocks above it in the target chunk,
  else spawn an `end_island` feature at y 75 — so outer-island ground should stay end stone.
- Upstream's `OreProvider_TheEnd` / `CoverProvider_TheEnd` exist at `251078e` too. The FLOATING style is the
  natural shape base for outer islands.
- **The arena, measured from `EndDragonFight`:** it holds a ticket of radius 9 on chunk 0,0; `hasActiveExitPortal`
  / `findExitPortal` scan chunks -8..8 for an end-portal block entity, and failing that `spawnExitPortal` puts
  `EndPodiumFeature` on the `MOTION_BLOCKING_NO_LEAVES` heightmap over 0,0 (sinking past bedrock to y 63). The
  ten obsidian pillars are `SpikeFeature` (`end_spike`, a SURFACE_STRUCTURES feature of the `the_end` biome),
  radius 42 around the origin, heights from `SpikeFeature.getSpikesForLevel(seed)`. The island itself is
  `DensityFunctions.EndIslandDensityFunction` (`100 - dist*8` around the origin, outer islands only where the
  cell is outside `k²+l² > 4096`).

**End plan (not started):** keep `minecraft:the_end` as the type (dragon fight). A generator that **delegates the
central zone to a real vanilla End `NoiseBasedChunkGenerator`** — public ctor `(BiomeSource, Holder<NoiseGeneratorSettings>)`
plus `RandomState.create(registries, NoiseGeneratorSettings.END, seed)` — for chunks inside the void ring, so
the island, pillars and podium are vanilla's own; CityWorld (FLOATING-shaped, end stone, `the_end` environment,
own End biome source that answers `the_end` inside 64 sections) outside it. End cities need ground at y ≥ 60 and
the highlands/midlands biomes; gateways need `END_STONE` with headroom. Probe with `-Dcityworld.probe.dim=minecraft:the_end`.

## ▶ Resume here (re-evaluated 2026-09-14)

**Nothing is in flight. `v5.8.0` is released on all three versions (2026-09-14):** the two-chunk
airship with the owner's reworked car (`src/main/resources/cityworld/airship/car.txt`, captured from
the save with `scripts/region_dump.py`), street names in `/cityinfo`/F3/the map plus
`/cityfind street`, the owner's names in the default pools, the furniture-tag log fix, and the
`Clipboard` rotated paste + `saveTemplate()` StoryTeller probes for. `CURSEFORGE.md` has the new
lines; the owner pastes it, and sablecraft.co.uk lags. The
queues further down this file were re-read against `CHANGELOG.md` and the code on 2026-09-14 and
**most of what they listed as "not yet built" shipped in 5.4.0–5.6.0** — each is struck through
where it sits, so this block is the only live to-do. Do not trust an unstruck "queued" list below
without checking the changelog first; they read exactly like open work.

**Genuinely open — small, all optional, in rough priority:**

1. **Stage 3 of the cross-version arc: pick the steady state.** Branch-per-version (`master` =
   1.21.11, `mc26.1`, `mc26.2`, cherry-pick shipping) has now carried five releases without trouble.
   The recorded recommendation stands: hold the decision until **26.3** lands and its delta is
   measured (see "Stage 3: what the two deltas say" and "26.3 reconnaissance"). 26.3 brings poplar
   and the wool/concrete slab+stair tags, both already checked: no palette hazard, and the slabs are
   a *shape* vocabulary to wire in deliberately, not a wall-palette widening.
2. ~~**`scripts/deploy-fleet.sh`**~~ **DONE (2026-09-14)** — self-defining fleet, version-matched jars,
   release-vs-sha stamps, locked-jar skip; see `CLAUDE.md`. Exercised against a fake instance tree and
   dry-run against the real nine (all "up to date" on v5.7.1).
3. ~~**JourneyMap overlay budget on real hardware**~~ **MEASURED 2026-09-14 (owner, CityWork-ReForged,
   1.21.11, JourneyMap 6.0.0):** `-Dcityworld.mapstress=true`, five-second samples after a few minutes'
   travel. Default budget 2000: 104–111 fps, 2.6–4.2 ms frame. `/citymap keep 200`: 104–109 fps,
   2.6–4.6 ms. `/citymap off`: 105–111 fps, 3.0–5.2 ms. **No difference — the three are one noise
   band** (the ~105–111 fps plateau is a frame cap; the 2.6–5.2 ms jitter is the client's own).
   Overlay cost is below measurement at the accumulation a normal session reaches, so **2000 stays the
   default.** Caveat, so this is not over-read: the run held however many overlays a few minutes of
   travel accrues (~12 per 160 blocks, so tens, not thousands), which is the realistic load, not the
   budget ceiling. If someone ever reports a heavy map, the same flag and `/citymap keep` are the
   two-minute answer.
4. **Parked decoration ideas, none started, none asked for:** block-entity-backed decorations
   (plushie, skull blossoms, widow bloom), hanging herbs on ceilings, richer shop-furniture
   vocabulary (themed counters). The lectern-stood-on-a-chest oddity in Newsagent corner shops was
   never investigated (shop fitter, predates the furniture pass — probably).
5. **Per-mod compat, the remaining unpromised half:** Twilight Forest / Apotheosis palettes are
   "trivial datapack" items nobody has asked for. **BoP is DONE** (biome source folds registered
   biomes in, cave pool, flowers, ground data map — 5.4.0). **Farmer's Delight crops are DONE**
   (farm mix pools, 5.4.0). Alex's Caves does not exist for any version we ship, so it is not a
   compatibility question yet.

**Struck as stale on 2026-09-14 (all shipped; see `CHANGELOG.md`):** cinnabar/sulfur palettes
(5.4.0, both stone families in MODERN/APOCALYPSE on 26.2 — the owner dislikes the sulfur colour and
said taste should not dictate it; a datapack `remove` drops one block); industrial fluids incl. 18
Mekanism ids pre-wired, water towers full (5.5.0); basements of occupied buildings hold storage
(5.5.0); FOR SALE / TO LET signs on vacant buildings (5.5.0); factory control rooms with console
banks (5.5.0); paintings + item frames + sconces wall pass (5.5.0/5.6.0); hallways and upstairs
landings furnished (5.6.0); wardrobes, bedside lamps, 2×2 beds (5.5.0/5.6.0); grim seeds (5.6.0).

**Where the versions live.** One branch per version: `master` = 1.21.11, `mc26.1` = 26.1.2,
`mc26.2` = 26.2, checked out permanently as worktrees (see `CLAUDE.md`). Jars carry their target
(`cityworld-5.7.1+mc26.2.jar`); the version inside `neoforge.mods.toml` stays plain. Documentation
lives on `master` only.

**`compat/Material.java` was the predicted fragility, and the defence held.** 691 constants feeding
3,096 call sites; 26.1 touched none, 26.2 broke 145, and because the file is *generated* the entire
repair was teaching `scripts/gen_material.py` new rules. Keep generated code generated.

## ▶ Resume here after v5.7.0 (2026-09-09)

**`v5.7.0` is released: the JourneyMap arc.** Built, playtested across several rounds, and shipped on
all three versions. The write-up below is the reference; nothing in it is outstanding except the
optional follow-ups named at its end.

## ▶ JourneyMap integration (2026-09-08)

**What it does.** With JourneyMap installed: rare landmarks become waypoints as they generate,
`/cityfind`/`/cwlocate` results become a marker on the searcher's map, and **the city plan is drawn
on the map — districts tinted by family, streets as merged rectangles — for cities nobody has
explored.** That last one is the part only CityWorld can do: JourneyMap maps what a player has seen,
and CityWorld knows where every road goes before anyone arrives. `/citymap [on|off]`, on by default.

**Verified facts about the JourneyMap API (2.0.0), measured not guessed:**

- **There are release artifacts for all three of our Minecraft versions**, on `maven.blamejared.com`
  (`info.journeymap:journeymap-api-neoforge`): `2.0.0-1.21.11`, `2.0.0-26.1`, `26.2-2.0.0`. The API
  source branches for those three (`1.21.11_2.0.0`, `26.1_2.0.0`, `26.2_2.0`) have an **identical**
  server-side surface, so the integration is the same code on every branch — only
  `journeymap_api_version` and `journeymap_version_range` in `gradle.properties` differ.
- **API 2.0 added a *server* plugin API** (`IServerPlugin` / `IServerAPI`), which is what makes this
  tractable: the plan lives on the server, and the server can push waypoints
  (`addGlobalWaypoint`, `addPlayerWaypoint`) and polygon overlays (`getOverlayApi().show(player,
  modId, ServerPolygon...)`) straight to clients. **No networking of our own, no client-side code.**
- **JourneyMap 6.0.0 for 1.21.11 declares no `side`**, so it loads on dedicated servers too, and it
  JarJars both the API and `common-networking` — one jar in `run/mods/` is the whole dev dependency.
  The shipped jar does contain `journeymap/api/v2/server/overlay/*`, so the overlay API is not just
  in the source repo.
- A `ServerPolygon` carries **many** `OverlayPolygon`s under one id and one set of props, so a
  platmap's whole street grid is a single overlay. Re-`show()`ing the same `(modId, overlayId)`
  replaces it; `remove` takes it away.
- Server admins can switch waypoints off (`allowWaypoints`, `globalWaypointsOnly` in
  `journeymap.server.global.config`), so every call is wrapped — a refused waypoint must not fail a
  chunk.

**The canonical write-up now lives in the code**, at
`integration/journeymap/package-info.java` — the five decisions worth copying, the traps, the
measured costs, and how to add a second map mod (that half is on `api/MapMarkers`). It is written to
be cribbed for another mod's integration; keep it current rather than duplicating it here.

**How it is kept a soft dependency.** The API is `compileOnly` and never shipped. Everything that
touches a `journeymap.*` type lives in `me.daddychurchill.CityWorld.integration.journeymap`, and
**nothing else in the mod may reference that package** — JourneyMap finds the plugin itself by
scanning for `@JourneyMapPlugin`, so with JourneyMap absent those classes are never loaded. The
generator talks to the map only through `me.daddychurchill.CityWorld.api.MapMarkers`, which is in
CityWorld's own types: another map mod (Xaero's, FTB Chunks) can hook the same seam without the
generator learning about it.

**Two verification tools, because none of this is visible from a headless server:**

- `-Dcityworld.maptest=true` fires one synthetic landmark at the origin at server start and logs
  whether a map mod is listening — "is the hook wired up?" answered in one run. It also makes the
  plan overlay build its polygons for platmap 0,0 and log the counts and timings, so the geometry
  (plan reading, road-strip merging) is checkable without a client. Measured on a cold cache at
  spawn: 40 overlays / 59 shapes for the 7×7 sweep, rings landing at 2.5 s / 7.1 s / 11.9 s / 13.9 s
  — which is why the sweep pushes ring by ring instead of all at the end, and why every player's
  sweep shares one worker (planned platmaps are cached, so the second player pays almost nothing).
  A single platmap's 100 road chunks merge to 1–7 rectangles.
- The plain startup line `CityWorld: map integration active` appears whenever anything is listening.

**Two cross-version deltas in this integration, both now isolated:**

1. `ChunkPos` is a record from 26.1 on (`.x()` vs `.x`) — the same single API change the 26.1 port
   cost. Avoided outright by taking the platmap from `player.blockPosition()`, which reads the same
   on every version.
2. **26.2 moved `Context`** from `journeymap.api.v2.client.display` to `journeymap.api.v2.common`,
   and `OverlayShapeProps` names it. That import now lives alone in `OverlayProps.java`, so
   `CityPlanOverlay` is identical on all three branches and cherry-picks never conflict on it. The
   whole per-branch delta for this feature is therefore: two `gradle.properties` values and one
   import line.

**The client plugin, and the crash it cost (2026-09-09).** JourneyMap binds an `Option` to its
stored config **after** the options-registry event returns, so calling `option.get()` inside that
event throws an NPE — and thrown inside JourneyMap's event bus during client setup, that is a
**crash on the loading screen**, not a logged complaint. Every option read now goes through a
`planOn()` that catches, and every JourneyMap callback CityWorld registers is wrapped so a failure
of ours can never take the host game down. The generator already extends map mods that courtesy;
this is the same rule pointing the other way.

**A dev client runs here.** WSLg provides `DISPLAY=:0`, so `./gradlew runClient` with the JourneyMap
jar in `run/mods/` starts a real client — which is what catches a client-plugin crash before it
reaches a player. The crash above was shipped because only the dedicated server had been exercised.

**The second client crash, and why it looked like "the map crashes on J" (2026-09-09).** The toolbar
button's icon was taken from JourneyMap's own example mod,
`journeymap:/resources/assets/journeymap/theme/flat/icon/grid.png` — a path that does not resolve in
the shipped mod, where the asset is `assets/journeymap/theme/flat/icon/grid.png`. A missing icon is
not a cosmetic fault here: the button renders a null texture, JourneyMap throws inside
`jm.fullscreen.render()` **every frame**, and closes the fullscreen map to keep the game alive. The
minimap was unaffected, which is exactly how it presents — "J opens and instantly closes". Found in
`journeymap/journeymap.log` inside the instance, **not** in `logs/latest.log`; that file is the first
place to look for anything map-side. CityWorld now ships its own icon
(`assets/cityworld/textures/gui/city_plan.png`, drawn by a few lines of zlib in the commit) so no
part of this depends on another mod's internal asset layout.

**Roads through wild land were invisible** because the sweep skipped NATURE platmaps whole, tint and
streets together. Wild land still gets no tint — the map already shows what it looks like — but its
roads are drawn, and the street radius went to 5×5 platmaps: the streets read better in play than
anything else the overlay draws.

**Running a dev client here (WSLg).** `DISPLAY=:0` is available, so `./gradlew runClient` starts a
real client — the only thing that catches a client-plugin crash before a player does. Three
one-time fixes to `run/options.txt` (git-ignored, so each checkout needs its own):
`onboardAccessibility:false` — otherwise the accessibility onboarding screen blocks quick-play and
the client never connects — and every `soundCategory_*:0.0`, because the window plays through the
owner's speakers while they are working. To join a server straight from the launcher:
`./gradlew runClient -PcwJoin=127.0.0.1` (added to the client run config; `--args` does **not** work
— ModDevGradle treats it as the main class).

**The server/client test: DONE, and it passes (2026-09-09).** A dedicated `runServer` with
JourneyMap installed, and a separate `runClient -PcwJoin=127.0.0.1:25599` joining it — note the dev
server's port is **25599**, not 25565. The client connected, the optional payload channel negotiated
(a mismatch would have refused the login), and both plugins reported themselves on their own sides.
That covers what single-player cannot: the payload channel, and overlays and waypoints crossing a
real wire to another JVM.

**The overlay budget, and what could not be measured.** How many overlays a client can hold is the
one real cost of keeping the plan drawn — the server neither re-plans nor re-sends a retained one —
so the ceiling is a per-player setting (`MapMarkers.cityPlanBudget`, default 2000, from JourneyMap's
options or `/citymap keep`), and over budget the *furthest* overlays are dropped rather than
everything outside a box.

**The stress test could not produce a trustworthy number here, and the tooling exists so it can be
run where it counts.** WSLg renders in software: the client idles at ~28 fps on a menu and drops to
single digits in-world with terrain loading, and JourneyMap's own `RegionTexture.bindRegionTexture`
throws `IllegalArgumentException` every frame against that GL stack. Any overlay cost is far below
that noise. `-Dcityworld.mapstress=true` (taken out of the source on 2026-12-31 with the other diagnostic lines:
`scripts/trace-lines.patch` brings it back) logs fps and frame time every five seconds on the client, so
the measurement is one run on real hardware: note the frame time at `/citymap keep 2000`, then at
`/citymap keep 200`, and compare. Measured growth for context: **~2 overlays and ~5.5 shapes per
platmap**, and straight-line travel sweeps a 7-platmap-wide band, so roughly **12 overlays per 160
blocks** — about 75 per 1000 blocks travelled.

**Trap paid for here:** the dev server's `run/world/session.lock` outlives a `pkill` that does not
actually kill (`pkill -f "gradlew runServer"` returned 144 and left the JVM up), and the second run
dies with `DirectoryLock$LockException: already locked` → `Couldn't find Minecraft server thread`.
Same shape as the `Address already in use` trap already recorded: check the process is gone by PID,
not by the exit code of `pkill`.

## ▶ Furniture mods — built, playtested, and what is left (2026-09-02)

**Status 2026-09-02 (later the same day): all five items below are FIXED in code, awaiting playtest.**
What changed, and what the diagnoses turned out to be:

1. **Half baths** — fixed. `parts: 2` on the data map entry; `SupportBlocks.setTwoPartFurniture`
   places `type=bottom` at the anchor and `type=head` one cell along `facing` (measured from
   `BathBlock.setPlacedBy` — it is exactly the vanilla bed contract). The `type` property is found by
   *name*, so any mod following that contract works.
2. **"Half tables" — identified without Jade.** Not a two-block model at all: it is **one-sided
   auto-connect**. Placing piece B beside piece A fires `updateShape` on A only (the world updates
   neighbours; the placed block's own connection state comes from `getStateForPlacement`, which only
   players trigger). So A dropped its legs toward B while B kept its complete standalone default —
   one legless "half table" beside a whole one, on every multi-piece run. Fixed with
   `SupportBlocks.reconnect` (`Block.updateFromNeighbourShapes`) after each furniture placement.
   The mcw coffee table's `connection=center` model (a floating legless top) is what makes this so
   visible.
3. **Kitchen fronts / 4. toilet** — fixed. `FACING_OFFSET` now covers every oriented family and
   every placement routes through `facingFor`. ⚠ The measured conventions are wilder than "per mod,
   per role": **Macaw's classic chair is 0 but its modern_chair is 180**; its counters/kitchen
   cabinets/sinks are 180 while its drawers/wardrobes/bookshelves are 270 (fronts at −X like its
   sofa). Refurbished is uniformly 180 (one shared base class, six families verified). Offsets are
   keyed per (namespace, family suffix), longest suffix wins. Macaw desks are deliberately absent:
   their facing is a custom two-value axis property (north|east) that `withFacing` cannot set, and
   the models read the same front-and-back.
5. **Three decoration pools** — built: `#cityworld:decor/{floor,surface,wall}`, generated with
   vanilla seeds; modded lamps land in `surface` and get an end table stood under them (in the
   lounge corner and in the accent pass). Wall pieces mount at eye height on the wall the cell backs
   onto; glow-lichen-style face-attached blocks attach toward the wall while torch-style blocks face
   away (`hasFaces()` distinguishes).

Self-test now also fails if oriented furniture resolves with no offsets, if baths resolve with no
two-part declaration, or if a decor pool resolves empty. The original brief follows for the record.

**Playtest round 2 (2026-09-02 evening) — fixed same day (`37f59c6`):** modern_chair offset was a
false measurement (truncated element dump; all Macaw chairs are 0); **reconnect corrupted Macaw
couch runs into corner shapes** (their `updateShape` reads neighbours via THEIR facing convention,
which our offset-rotated facing disagrees with — reconnect is now explicit-only, for
counters/tables/desks which playtested good); the bath moved to the **window wall** (nearest chunk
edge, like beds) because a door cut after furnishing beheaded it; toilet centres on an adjacent wall
instead of staring at the basin; amethyst is table decor (surface pool) now.

**Owner's accepted order (2026-09-02): 1) bedroom + hallway variance, 2) wall decor pass
(paintings + item frames with clocks etc.), 3) ceiling pass — Refurbished ships
`<wood>_dark/light_ceiling_fan` blocks (28 of them; Macaw has none) plus microwaves for kitchen
surfaces. Add a `furniture/ceiling_fan` role (or `decor/ceiling`) to the generator, measure
whether fans carry facing, and hang them from room ceilings the way the chandelier does.**

**Owner's in-game scouting (2026-09-02, Refurbished):** TVs; **fridge — a vertical two-block**
(like the bath but stacked, so `parts` needs an UP direction or a second marker); stove that can
take a frying pan; cutting board (counter surface piece); bin; light switches (wall piece —
harmless without wiring); **a whole power system we deliberately avoid**. Ceiling: fans AND
hanging lanterns (chandelier already hangs lanterns — reuse that). Macaw wardrobes/bookshelves
connect **vertically** (`connection=bottom/top`, measured earlier) as well as horizontally —
a 2-tall wardrobe stack is possible where ceilings allow.

**The interiors round (overnight 2026-09-02→03, `6e1b62e`).** The Rooms system (42 room types +
per-building populators, inherited from upstream) predates the pools; 17 room types were converted
to pooled primitives on `PlatRoom` (`drawDesk`/`drawTable`/`drawSeat`/`drawCouchSeat` — stair
fallback keeps the classic look, and `drawCouchSeat` takes the room's single sofa pick because
PlatRooms are SHARED instances, no state allowed). New roles: computer/crate/workbench. New rooms:
ClassRoom, CourtRoom, ExhibitRoom, WorkshopRoom, BedNookRoom. **Government buildings (previously
EMPTY — the BuildingLot default provider is EmptyWithNothing) are now city halls / courthouses /
schools, one flavour per building; museums get exhibit floors; factories get workshops; warehouse
stacks blend crates; ~half of formerly-empty office towers are residential (lobby + flats).**
LoungeTVRoom honours upstream's 12-year-old `// TODO add picture to wall` with a television.
Not touched: UnfinishedBuildingLot (construction props idea remains open) and HospitalLot (has its
own campus interiors).

~~**Queued from the interiors playtest (2026-09-03), not yet built:**~~ **ALL FOUR SHIPPED** — fluids/silos and
basement storage and FOR SALE signs and factory control rooms are all in 5.5.0 (re-checked against
`CHANGELOG.md` and the code 2026-09-14; this list went stale the week it was written). Kept for the head-starts:
- **Fluids setting (BIG)** — owner wants an optional "fluids" toggle, default ON for MODERN, OFF
  for APOCALYPSE: fills the industrial silos with a random fluid and the water towers with water.
  Head start: `includeAbovegroundFluids` ALREADY EXISTS and `drawWaterTower` already checks it —
  the job is per-style defaults + finding the silo drawing (IndustrialContext, the big round tanks)
  and filling those too. Check what currently sets includeAbovegroundFluids.
- **Basements (BIG)** — buildings have `depth` (basement floors exist). If the building is
  occupied (not Vacant/Empty), furnish basement floors with a storage populator (WarehouseWith*
  pool or similar). Find where basement floors call roomProviderForFloor (floor < 0? the
  basementFloorHeight path around FinishedBuildingLot:854).
- **Factory control panels** — the factory's room-within-a-room (machinery boxes / offices in the
  tall halls, drawn in FactoryBuildingLot.drawInteriorParts singleFloor branch) wants control-panel
  strips: levers/observers/redstone-ish blocks on the box walls.
- **For-sale signs** — Vacant towers (OfficeBuildingLot EMPTY) and EmptyBuildingLot get a "For
  Sale" wall sign by the ground-floor door. Sign text helpers exist (setSignText).

**▶ RESUME HERE (fresh slate, post-5.6.0, 2026-09-07).** Everything through the Fantasy's Furniture
arc is released and on every instance. Nothing is in flight. Parked ideas, none started:
block-entity-backed decorations (plushie, skull blossoms, widow bloom); hanging herbs on ceilings;
more vanilla grim seeds; a `scripts/deploy-fleet.sh` for the nine instances (done by hand this cycle);
CURSEFORGE.md paste + sablecraft.co.uk (owner, today). Next feature: owner's call.

**v5.6.0 RELEASED 2026-09-07** — tag on master `79def65` (docs `c2b76e3`), three jars on GitHub
(https://github.com/Sablednah/CityWorld-ReForged/releases/tag/v5.6.0), Modrinth workflow green,
CurseForge workflow fired; all nine instances on the release jars (`DEPLOYED-v5.6.0`). Still manual:
paste `CURSEFORGE.md` (furnished section updated for 5.6.0) as the CurseForge description; the site
lags. Branches `mc26.1`/`mc26.2` pushed with their own "Bump to 5.6.0" commits. Everything below is
the record of the arc that became 5.6.0.

**(was) RESUME HERE (Fantasy's Furniture, 2026-09-04).** The furniture + interiors arc shipped in
5.5.0; the next mod family — **Fantasy's Furniture** (base + Nordic + Necrolord sets + Decorations,
all 26.2.4 on apexcore 26.2.3) — is integrated in code and awaiting playtest. What was built:

- **The sets are one vocabulary.** Every `fantasyfurniture_<set>` mod registers the same 39 block
  names through the base mod's `FurnitureUtil`, so `gen_furniture_tags.py` has a `SET` table keyed by
  block name (chair/stool/cushion/bench → chair, sofa, table, desk_left/right → desk, counter,
  drawer/dresser → drawer, wardrobe, bookshelf, chest → crate, oven → stove, bed_single/double → bed,
  floor_light → floor_lamp, shelf → shelf, lockbox → surface decor, chandelier → hanging_light,
  wall_light/paintings → wall decor, carpet → rug). A set is recognised by its `neoforge.mods.toml`
  dependency on `fantasyfurniture` (or the namespace prefix); unknown block names are REPORTED, and
  a layout whose part count disagrees with the blockstate's `multi_block_index` values is skipped
  with a shout. Planks/wool join palettes via vanilla tags; Necrolord bricks were hand-added to
  `build/modern_stones`.
- **Multi-block placement is generic now.** Data map `Facing` gained `layout` (cells as right/up/back
  relative to the piece's OWN facing, + per-cell `props`), `props`, `vary`, `indexProperty`,
  `reconnect`. `SupportBlocks.setFurniture` is the one placer: rotates the layout exactly as
  apexcore's `MultiBlock.rotate` does (+z local = facing.getCounterClockWise = viewer's right, +x =
  facing.getOpposite = back), writes whole-or-nothing (all cells in-chunk + empty; grounded cells
  need support), sets the index and named props per cell, randomises `vary` props by
  `Mth.getSeed(pos)`. `setTwoPartFurniture` is gone — `parts: 2` synthesises the bed-contract layout.
  `FurnitureTags.pick(role, odds)` now filters to 1×1×2 footprints; `pick(role, odds, w, d, h)` for
  callers with room (bedroom bed/wardrobe/dresser, study desk/bookcase, hallway console, bathroom
  bath, PlatRoom.drawDesk tiles a region by walking cells and skipping filled ones).
- **Measured conventions (fantasyfurniture):** facing = FRONT for everything (one apexcore base
  class, `getHorizontalDirection().getOpposite()`; geometry at facing=north: chair/sofa backrests,
  painting canvas, wall light all at +Z). Beds are vanilla-contract (offset 180, head at back −1);
  the double is origin + (−1,0,0) + (−1,0,−1) + (0,0,−1), head = indices 1,2. Sofa/shelf DEFAULT
  state is `connection=center` (armless middle) → `props: connection=single` + `reconnect` (safe:
  their connection logic reads the same facing we write). Sets do not cross-link (same-block check)
  — irrelevant, rooms pick one piece per role.
- **New in rooms:** bed pool (16 vanilla + modded, foot-cell anchors, double falls back to single);
  wall shelf at waist height + surface topper (Fantasy's shelf / vanilla `*_shelf` / top-half slab
  fallback, owner's idea) as a third of `wallDecor`; freestanding floor-lamp role; rug pool; decor
  placers apply `vary` + a random facing; wall pass tries a 2-wide piece (painting_wide, large
  mirror) half the time.
- **Self-test:** offsets check now "is declared" (a fantasy-only world has offsets of 0); new checks:
  multi-block layouts match the block's index property; every installed `fantasyfurniture_*` set
  has ≥6 pieces in the pools; hanging_light + rug pools non-empty.

**Shipped to the 26.2 instance (`DEPLOYED-a0bee92`), selftest PASS on 26.2 (96 checks; readback
"71 multi-block pieces whole, 0 broken") and on 1.21.11 (94; bed=16 vanilla, shelf=12 vanilla);
mc26.1 built. ⚠ The one trap found by measurement, not by reading: the first survey had HALF-CHAIRS
— rooms that place seats through the plain `setBlock(material, facing)` overload wrote the origin
cell only. That overload now hands any data-map-declared piece to `setFurniture`, so every call
site, present and future, places whole or not at all; the self-test's `readback.multiBlockPieces`
integrity check (recomputes each cell's origin from the layout) is what caught it.

**Follow-up (same day):** (1) **runtime set detection** — `Support/FurnitureSets` scans the block
registry at first use for any namespace holding ≥4 of the vocabulary's `detect` names (bed_single,
desk_left, floor_light, lockbox… — names no other mod uses), derives roles/layouts from
`src/main/resources/cityworld/furniture_vocabulary/fantasyfurniture.json` (the ONE source of truth,
also read by the generator), unions into `MaterialTags.resolve` and backs `furnitureDataFor`
(datapack entry wins). PROVEN 2026-09-04: a 26.2 jar generated against a mods folder WITHOUT the fantasy jars
(0 baked entries) still self-tested PASS with `setsDetected=[necrolord, nordic]`, 50 pieces pooled,
72 multi-block pieces whole. Final full jar deployed as `DEPLOYED-19b0550`; 1.21.11 PASS; mc26.1 built. (2) **Grim pools** `decor/grim_{floor,surface,wall}`, vanilla-seeded
(skulls with `vary: rotation`, cobwebs), Decorations' macabre pieces; `Furniture.grim()` = APOCALYPSE
&& coin flip, threaded through placeAccent/wallDecor (which now takes the generator)/wallShelf.

**Later the same evening (2507f4b, c04d5a3):** vanilla shelves are containers → `stockShelf` writes
items into the BE (plain list write; self-test `readback.shelves`); wall pass now runs in
`sweepBareFloor` (offices/shops/flats, 3 rolls per floor); wall mounts require sturdy NON-GLASS
backing (`isGlass`); two-tall wall pieces mount at y+1; `decor/desk` pool on office desks;
`FurnitureSets` asks apexcore's `MultiBlock.getMultiBlockLocationPositions()` by reflection when a
block's index count disagrees with the vocabulary (Dunmer oven) and the generator infers two-part
shapes from `_left/_right` vs `_bottom/_top` model names. **Both plain `setBlock` overloads now
route declared furniture to `setFurniture`** — the hospital's desk toppers went through the
no-facing one and never varied (owner: "every cup and tankard and platter is single"); the
self-test tallies `count` values (`readback.stackCounts`). The Bone pack (two sets in one jar,
NO blockstates or tags in the jar — generated at runtime) is the proof the registry scan was the
right call: five sets detected, all pooled, 76 multi-block pieces whole.

**Playtest sign-off (owner, 2026-09-05):** beds solid on 26.2 after the nightstand guard (da2f2a3);
1.21.11 with NO furniture mods "look furnished, well furnished — not just ok, still good". Two
in-play finds fixed same day: 195 "Tried to load a block entity" lines (DUMMY placeholder on
non-origin multi-block cells → dropped in setFurniture, counted by selftest.sh) and beds missing a
cell (the nightstand barrel overwrote the head cell in narrow rooms — NOT decay; the building was
intact, which was the clue). All nine CurseForge instances redeployed (1.21.11 da2f2a3, 26.1
7bf1c54, 26.2 18d03af).

**Evening 2026-09-05 (f9b9e7b, 8fcd6c0, da5c825):** paintings on chandeliers had TWO causes —
house rooms ran wallDecor before accentRoom (a painting is an entity; the chandelier chain saw an
empty cell) → walls now come after accents in all 11 branches; and the Fantasy chandelier's collision
box passes `isFaceSturdy`, so the wall pass took it for a wall → `SupportBlocks.isWallBacking` = full
cube + sturdy + not glass + not in ANY pool (`FurnitureTags.isPooled`, all pools by reflection, plus
the data map). Wall pieces were rare because vanilla art went first and always wins on a sturdy wall
→ shelf/art/pool now a third each; wide/tall rolls use `pickExactly`. Kitchens take a 2-wide cooker
(Dunmer oven) anchored one cell in. Both self-tests PASS (26.2: 89 pieces whole, 206 shelves
stocked, stacks {0=36,1=19,2=17}); all nine instances redeployed.

**2026-09-06/07 (bf7c964):** wide paintings hung half over windows / past wall ends → `mountOnWall`
checks `isWallBacking` behind EVERY cell (`SupportBlocks.furnitureCells` exposes the layout cells);
office wall pass hung art inside stairwells → candidate cells must be standable floor (air at foot,
solid below). Owner confirmed in play: Dunmer oven, banners, double beds. Fleet on bf7c964/d6243f1/dee2caf.

**NEXT (still open to look at):** an APOCALYPSE world for the grim pools; Dunmer/Bone sets in
kitchens (2-wide oven); tall wall pieces (large mirror, banner) actually appearing: chairs 2-tall in dining/offices, wardrobes in
bedrooms, double beds, sofa runs (arms at the ends), shelf+topper, decorations on tables. Watch for:
a piece that never appears (footprint filter too strict) and mis-rotated 2-wide pieces (the
right-hand rule). Ideas parked: an APOCALYPSE-only pool for the macabre decorations (bone piles,
spider webs, gravestones), plushies (block-entity backed), the base mod's furniture_station as a
workshop workbench.
- **2026-09-07 — line-of-blocks building SOLVED (589a9b7):** seed -3729467216436926281, block
  24 76 -169, StoreBuildingLot COLUMNS_OFFICES. New instrument `-Dcityworld.watch=x,y,z` (ChunkProbe)
  named it in one run: `drawInteriorColumns` draws the narrow layout's 2×2 pillar at x7..8/z7..8 full
  height, a CENTER stairwell sits there, the stairs carved most of it and left a row across the stair
  head every floor. Columns now skip stair-claimed cells (claim is filled before the style switch).
  Re-probe: 0 WATCH lines. Also today: wide wall pieces need wall behind EVERY cell; office wall pass
  keeps to standable floor (was inside stairwells).
- **Same seed, chandelier over the stairs (8880e5a):** `lightInterior` runs after `claimStairs` but
  BEFORE `drawStairs`, and its grid's centre position is a CENTER stairwell — it found the intact
  ceiling, hung the light, then the stairs cut the ceiling. Claimed positions skipped. Rule of the
  day: anything drawn between claimStairs and drawStairs must consult the claim.
- Watch-list: ~~the line-of-blocks building~~ (solved above);
  CurseForge review + Modrinth approval pending; owner pastes CURSEFORGE.md; site lags a release.
Everything below this line is historical record of the arc.

**Queued (2026-09-03 evening):**
- **▶ OVERNIGHT (2026-09-03→04): the four-times-escaped empty School lobby.** Jar-stamp-verified
  on 22:56 build (claim-footprint fix AND sweep self-calibration both live, upstairs furnishes,
  lobby still bare). Seed 2720459862006157221, block 90 69 -107, chunk (5,-7). STOP PATCHING —
  instrument: probe-gated tracing inside sweepBareFloor + GovernmentBuildingLot.drawInteriorParts
  (log per-floor: called-or-not, style, y1, calibrated yf, bounds, claim count, per-cell failure
  tallies), a `-Dcityworld.probe=<chunkX>,<chunkZ>` ServerStarted listener that forces the region,
  logs, halts. Run on the mc26.2 worktree dev server (mods present) with that seed in
  run/server.properties (level-type cityworld:city, do NOT run selftest.sh — it overwrites seed).
  Candidate causes the tracing must separate: sweep never called for floor 0 (style/skip path),
  doBuilding(heights) false for this chunk, singleFloor special-casing, calibration finding no
  standable level, bounds inverted by per-side insets, claim covering all (shouldn't now).
- **⚠ REPRO IN HAND — empty School/City-hall GROUND floors (upper floors fine).** Seed
  2720459862006157221, block 90 69 -107 (chunk 5,-7), GovernmentBuildingLot interior=School,
  MunicipalContext; confirmed on jar-stamped fresh world (F3 stamp works). Diagnosis so far:
  GovernmentBuildingLot.drawInteriorParts passes `floorAt + higher` (higher=2) to super and draws
  foundation columns AFTER furnishing; hypothesis: off-by-one between the raised y and the real
  floor slab makes bareFloor's solid-underfoot test fail on every ground-floor cell → sweep places
  nothing. Verify with the plan-probe workflow (memory: cityworld-worldgen-verify-probe) on the dev
  server at that seed — CityWorld is seed-deterministic, so the dev server reproduces the exact
  building.
- **Stairwell/room interplay — the remaining interior defects (F3'd, three symptoms, one root):**
  (1) sweep rooms now sit flush to stairs and furniture crowds the stair exit (needs a 1-cell
  buffer around stair blocks); (2) the 90° corner-landing and 2-wide stair styles still leave bare
  voids the 4-step sweep grid misses; (3) a GRID room's wall panel generated THROUGH a staircase —
  grid rooms draw BEFORE stairs and never check the floor. Likely right fix: draw stairs FIRST,
  then grid rooms with a bareFloor check, then the sweep with a stair-adjacency margin — one
  ordering, all three symptoms.
  **Deeper design note (owner: "we yo-yo — fix it and then furniture clips"):** every yo-yo came
  from a furnishing stage INFERRING stair positions — geometric guesses, emptiness probes, each at
  a different pipeline moment, each wrong differently. The reliable shape: `drawStairs` (and the
  stairwell walls) RECORDS the cells it claims — footprint plus the approach/exit cells — into a
  per-floor claim mask on the lot, and every furnisher (grid rooms, sweep, decorateLanding,
  accents) consults that mask instead of guessing. One source of truth, ordering-insensitive, and
  exit cells are claimable without being solid — which no emptiness probe can ever see.
- **Hospitals + vaults: light furnishing pass** — structurally fine, just want orientation-aware
  pool furniture (the placeFacing/pool machinery, not new layouts).
- **Debug diagnostics mode** — normally-off logging (config/system property) that reports silent
  fallbacks: "tag X resolved empty", "material Y not found", "offset undeclared for Z". Would have
  caught the chemicals-namespace bug and every empty-pool trap this project keeps hitting.

~~**Queued from round 2, not yet built:**~~ **Re-checked 2026-09-14: bedroom variance, the paintings/item-frame
wall pass and hallway/landing furnishing all shipped (5.5.0/5.6.0), and furnishing now runs AFTER the
doors are cut (`Furniture.bedroom` comments record it). Still open: only the lectern-on-a-chest
oddity (never investigated).**
- **Furnish after doors** — the wall-nearest-edge trick dodges most door clashes, but the real fix
  is ordering: find where the colonial house cuts doors vs. styles rooms and furnish afterwards.
- **Bedroom variance** — mostly bed+barrel today. Add a wardrobe/drawer against a wall, a rug, and
  make the bedside-table-with-lamp appear more often.
- **Wall decor pass with paintings + item frames** — owner wants paintings and item frames (holding
  clocks and such). These are ENTITIES, not blocks: the decoration `LevelAccessor` is a
  `WorldGenRegion` (a `ServerLevelAccessor`), so `addFreshEntity` works — structures spawn entities
  this way. New capability, worth its own careful pass.
- **Hallways/landings are empty** — a console table, cupboards, and the wall pass belong there.
  Find where the house room-splitter labels hallway cells.
- **Lectern stood on a chest** in a Newsagent corner shop looks odd — that's the shop fitter, not
  the furniture pass; check whether it predates this work before touching it.

**Read this before touching furniture.** The concept is proven in-world; four specific things are
wrong and all of them are diagnosed with measurements below, so none of it needs re-deriving.

### What exists

- `scripts/gen_furniture_tags.py` — **generates** the role tags and the facing data map from installed
  furniture mods. 982 blocks across 13 roles from Macaw's Furniture + Refurbished Furniture. Re-run it
  when a mod updates; nothing here is hand-maintained.
- `#cityworld:furniture/<role>` — chair, table, sofa, desk, counter, cabinet, drawer, wardrobe,
  bookshelf, sink, toilet, bath, lamp. All entries `"required": false`.
- `cityworld:furniture` data map — `{"facingOffset": degrees}` per block.
- `Support/FurnitureTags.java` — `pick(role, odds)`, `has(role)`, `facingFor(piece, look)`.
- `Support/Furniture.java` — kitchen / dining / living / bathroom / **study** (new) draw from the pools
  and fall back to the old vanilla-block furniture when a role is empty.
- Self-test reports `furniture.roles` and `furniture.seatsWithOffset`, and fails if seats resolve with
  no offsets declared.

### Playtest verdict (owner, 2026-09-02)

> "the concepts seem sound — houses have rooms and the rooms have been kitted out. lounges have
> couches — cabinets in kitchens — all good… chairs seem to be correct everywhere so that bit worked."

So: role tags, room wiring, the fallback, and the **chair** facing offsets are all confirmed working
in-world. What follows are the four defects.

### ⚠ 1. Half baths — multi-block furniture is placed as one block

**Cause, measured:** Refurbished baths carry `type=bottom|head` — they are two-block furniture like a
bed. 27 blocks, and they are the *only* multi-block furniture in either mod. A scan of every
blockstate property across both jars:

| property | mod | count | on |
|---|---|---|---|
| `type=bottom\|head` | refurbished | 27 | **baths — the two-blockers** |
| `shape` | mcw | 16 | couches |
| `shape` | refurbished | 59 | kitchen cabinetry |
| `left`/`right` | refurbished | 22 | desks, drawers |
| `tucked` | refurbished | 11 | chairs |

**Fix:** place both halves, the way `placeBed` already does in `Furniture.java`. Needs a
"two-block" marker — cleanest as a field on the data map entry (`{"parts": 2}`), since the data map
already carries these blocks and a tag would be a second place to look.

### ⚠ 2. "Half tables" — not yet identified

Tables in **both** mods are connection-based (`north/east/west/south` booleans, like fences), not
multi-block, so a lone table block is legitimate. The owner saw something table-shaped that is clearly
meant to be two blocks. Candidates, by property: Refurbished **desks** (`left`/`right`), Refurbished
**kitchen cabinetry** (`shape`), Macaw **couches** (`shape=single/left/middle/right`).

**Do not guess.** Jade is installed in the 26.2 instance — get the block id from in-world and work from
that.

### ⚠ 3. Kitchen fronts face the wall — non-seat roles have no facing offset

**This is one bug, not several.** Offsets were only declared for `chair` and `sofa`; every other
oriented role got the default 0, so counters, cabinets and sinks were placed with their backs to the
room. Measured from model geometry against each blockstate's rotation table:

| block | unrotated variant | geometry | `facing` means | offset needed |
|---|---|---|---|---|
| mcw `oak_kitchen_cabinet` | `facing=east` | door + handle at **x 4.9–6 (west)**, body east | the **back** | **180** |
| mcw `oak_kitchen_sink` | `facing=south` | raised tap rim at **z 1–3 (north)** | the **back** | **180** |
| refurbished `oak_toilet` | `facing=north` | cistern **z 0–5 (north)**, bowl z 5–15 | the **back** | **180** |

(#4 below is the same defect — the toilet is just the most obvious instance.)

**Fix:** extend `FACING_OFFSET` in the generator to cover counter, cabinet, sink, toilet, bath, desk,
drawer, wardrobe, bookshelf, and have the room code route *every* oriented placement through
`FurnitureTags.facingFor` rather than passing a raw `BlockFace`.

### ⚠ 4. Toilet backwards — same cause as #3

### ⚠ 5. Decoration needs three placement pools

Owner's design call, and it is the right shape:

> "I think 3 pools of decorations are needed — 'on the floor', 'on a surface', 'on a wall'."

Refurbished lamps are single-block, **y 0–14, and carry no `facing`** — they are *table* lamps, which
is why they read wrong standing on the floor. The fix is not to move them but to classify:

- **floor** — sofas, tables, cabinets, counters, beds: placed on the ground.
- **surface** — lamps, plates, toasters, potted plants, candles: **require a surface beneath**, so the
  placer puts a table/end table/counter under them, or only places them on one already there.
- **wall** — anything wall-mounted (paintings, wall lamps, shelves).

Whether a *freestanding* floor lamp exists in either mod is unchecked — if it does it belongs in the
floor pool and the tabletop ones in surface.

### How to derive a facing offset (the method, so it need not be rediscovered)

1. Open the block's blockstate JSON, find the variant with **no `y` rotation**.
2. Open that variant's model (follow `parent` until you reach `elements`).
3. Find the identifying geometry — a chair's backrest, a cabinet's door and handle, a toilet's cistern.
4. The piece's **front** is the opposite side to the back. The offset is the clockwise turn from that
   front direction to the variant's own `facing` value.

⚠ **The mods disagree, and one disagrees with itself** — Macaw's chair is offset 0 while Macaw's sofa
is 270 — so offsets must be measured per (mod, role), never assumed per mod.

## ▶ Next up (queued 2026-08-17)

In rough priority order. **#1, #2 and #3 are DONE (2026-08-27) — see "Caves, structures and 3D
biomes" and "Wave C" below. #4 is DONE (5.4.0). #5 is done for everything anyone asked for** (BoP,
Farmer's Delight, Fantasy's Furniture — 5.4.0/5.6.0); only unrequested Twilight Forest/Apotheosis
palettes remain, see the top of this file.

### 1. ~~⚠ Vanilla structures never generate — including strongholds~~ **DONE (2026-08-27)**

`CityWorldChunkGenerator.createState` returns `ChunkGeneratorStructureState.createForFlat(…,
Stream.empty())`, so **no vanilla structure is ever placed**. That is deliberate for villages and
mineshafts — CityWorld builds its own — but it takes strongholds with it, and **no stronghold means
no End portal**. Eyes of ender have nothing to find, so as far as I can tell a CityWorld world cannot
reach the End by normal play. *Read from the code, not yet confirmed in-game — verify before acting
on it.*

Worth deciding as a gameplay question, not just a feature: does a CityWorld world want to be
completable? If yes, the minimum is placing strongholds somewhere sensible and making
`findNearestMapStructure` agree with where they went, or eyes will point at nothing.

### 2. ~~"Put a structure here" — ancient cities, trial chambers, strongholds~~ **DONE (2026-08-27)**

**Researched 2026-08-17 against the 26.2 data — the answers are more encouraging than expected.**

**Suppression can be selective, easily.** `createState` passes `Stream.empty()` to
`ChunkGeneratorStructureState.createForFlat`, and that argument is a stream of `StructureSet`
holders — pass a *filtered* stream and exactly those come back. Vanilla even does the hard part:
both factory methods drop any set whose biomes the biome source cannot produce
(`hasBiomesForStructureSet`), so unavailable structures exclude themselves with no special-casing.

**The placement conditions, from `data/minecraft/worldgen/structure_set/` in 26.2:**

| | Placement | Biome requirement (`tags/worldgen/biome/has_structure/`) |
|---|---|---|
| Stronghold | `concentric_rings` — count 128, distance 32, spread 3 | `#minecraft:is_overworld` — *any* overworld biome |
| Trial chambers | `random_spread` — spacing 34, separation 12 | a long list of ordinary **surface** biomes |
| Ancient city | `random_spread` — spacing 24, separation 8 | **`minecraft:deep_dark` only** |

So **strongholds and trial chambers need no cave biome and would work today** — the surface biomes
CityWorld emits already satisfy both. **Ancient cities cannot**, and will be silently filtered out
until the biome source can emit `deep_dark` (see #3).

**Geodes are not structures.** `amethyst_geode` is a *placed feature* (underground decoration), which
is why they already appear in CityWorld worlds while strongholds do not: we run vanilla decoration on
nature chunks but zero the structure state. Features and structures are separate pipelines — ores
arrive the same way geodes do. Worth keeping straight, since "I can see geodes" naturally reads as
"structures work".

**⚠ The wrinkle, so this doesn't look like a five-minute change.** `createForFlat` passes `0L` as the
concentric-rings seed where `createForNormal` passes the level seed — and that seed is precisely what
positions strongholds. Re-enabling them through the current call would put every CityWorld world's
strongholds in *identical* places. The constructor taking both seeds is **private**, so the options
are `createForNormal` (enables everything the biome source supports, not a chosen subset) or an
access transformer. The selective part is trivial; the correctly-seeded part is the actual work.

The owner's idea, and it stacks on top of #1: let the planner deliberately place vanilla underground
structures, the way it already places its own vaults and mines. Ancient City and Trial Chambers are
jigsaw structures, so this means driving the jigsaw generator at a chosen position rather than
copying a template.

The eye-of-ender caveat the owner raised is real and bigger than it looks: vanilla places strongholds
on a fixed ring pattern and the eye asks the *structure placement system* where they are. A
hand-placed stronghold that the placement system does not know about is a stronghold the eye cannot
find.

### 3. ~~Decorative caves as a pool, not just lush~~ **DONE (2026-08-27)**

Biomes in wave A, decoration in wave C — see both dated blocks below. The pool is the datapack tag
`#cityworld:cave_pool`, so a new cave type (vanilla's or a mod's) needs no code. **The analysis below
is kept for its research value but its conclusion is superseded** — in particular, the decoration
half turned out *not* to be "run `UNDERGROUND_DECORATION`"; see wave C for why that would have put
trees on the roads.

Generalise the existing lush-cave patch mechanic into **one decorative cave type drawn from a pool**:
lush, **sulfur** (26.2's sulfur caves, with sulfur dripstone), **deep-dark / sculk** (ancient-city
flavour without necessarily the city), and room for modded and future types. The owner explicitly
wants this data-driven enough that a new cave type — vanilla or modded — can slot in without a code
change. Alex's Caves is the obvious modded case.

**⚠ The blocker under this, #1 and #2 alike: the biome source emits no cave biomes and cannot.**
Verified: the biomes it can produce are all *surface* biomes — no `DEEP_DARK`, no `LUSH_CAVES`, no
`DRIPSTONE_CAVES`. And `createBiomes` classifies **per column (2D)** — "classify once per (quartX,
quartZ) and reuse down the column" — so biome cannot vary with depth at all. Today's lush-cave
patches are decorative *block placement*, not the lush caves biome.

Consequences, and they are the crux of this whole group of ideas:

- **Ancient City cannot place**, because it is gated on `deep_dark` (the owner spotted this).
- Anything biome-driven underground is unavailable: sculk spread, warden spawning, cave ambience.
- **Modded cave mods that define their own biomes (Alex's Caves) will not appear either**, for the
  same reason — so this is the same problem as the worldgen half of #5.

So "decorative cave pool" splits into two very different jobs: *decorative blocks* (cheap, extends
what already works) versus *real cave biomes* (needs the biome source to become 3D, which is a
genuine piece of architecture and would unlock ancient cities and modded caves at the same time).
Worth deciding which one is actually wanted before starting.

### 4. ~~26.2's new stone families are not in any palette~~ **DONE (5.4.0)**

**Shipped:** cinnabar and sulfur join the MODERN/APOCALYPSE build palette on 26.2 (`build/modern_stones`,
`"required": false` entries), sulfur caves are in the cave pool, and a datapack `remove` list can drop
any single block. The text below is the analysis that led there.

26.2 ships full **cinnabar** and **sulfur** families (`CINNABAR`, `CINNABAR_BRICKS`,
`CHISELED_CINNABAR`, `SULFUR`, `SULFUR_BRICKS`, `POLISHED_SULFUR`, `CHISELED_SULFUR`,
`POTENT_SULFUR`, plus slabs/stairs/walls) and CityWorld uses none of them. Two reasons, both worth
remembering:

- They are absent from `Material.java`, which is generated from names the 1.14 Bukkit source used
  plus a curated `EXTRAS` list. Post-1.14 blocks only exist there because someone added them.
- `cityworld:build/modern_stones` is 24 explicitly-listed blocks, **not** a reference to `#c:stones`.
  Deliberate — it is a curated look — but it means the tag layer widens *within* chosen families and
  cannot discover a new one.

**This is the honest limit of the 5.0.3 tag work**: six woods became twelve automatically, but a
brand-new stone family still needs a human. Both would suit MODERN (the palette is light on warm
colours) and sulfur is an obvious mine-wall accent. 26.2 branch only; `"required": false` keeps the
same tag file safe on older versions.

~~**⚠ 26.3 is reported to add wool and concrete slabs and stairs — check the tags when it lands.**~~
**CHECKED 2026-08-28 against 26.3-snapshot-10: the hazard does not happen.** The worry was that our
palettes assume every block in a tag is a **full cube** (they are used as walls, floors and ceilings),
so wool slabs landing in `#minecraft:wool` would have had CityWorld building *walls out of slabs*.
Mojang put them in **separate tags** — `#minecraft:wool_slabs`, `wool_stairs`, `concrete_slabs`,
`concrete_stairs` — and `#minecraft:wool` still holds exactly the sixteen full cubes. Terracotta and
concrete powder are untouched. **No action needed.** See the 26.3 reconnaissance below.

The upside is real too: slab and stair variants of wool and concrete are exactly what the builders
lack for edges, steps and roof trim, so they are worth wiring in deliberately — as their own shape
vocabulary, not by widening the wall palettes.

### 5. Per-mod compatibility datapacks — **mostly DONE**

**Status 2026-09-14:** Biomes O' Plenty (biome source folds registered biomes in, cave pool, flowers,
ground data map — 5.4.0), Farmer's Delight crops (tag-driven farm mix — 5.4.0) and Fantasy's Furniture
(runtime set detection — 5.6.0) are all shipped and playtested. The "worldgen mods may not appear"
worry below was answered by measurement: BoP offered 113 biomes and CityWorld placed them. Alex's
Caves has no build for any version we ship. Remaining below is unrequested: Twilight Forest and
Apotheosis palettes.

The owner is choosing mods. The useful split is by **what the mod needs from us**, because tags only
decide what a block is *made of* — anything needing placement semantics needs a new seam first:

- **Free or a trivial datapack** (blocks joining existing palettes): Twilight Forest, Biomes O' Plenty
  blocks, Apotheosis bookshelves.
- **Needs a new tag seam, then datapack-able**: Farmer's Delight crops (farm fields are not
  tag-driven yet), Apotheosis spawners, cave decoration (#3).
- **Needs real feature work**: Fantasy's Furniture. The owner's instinct is right — furniture carries
  orientation and semantics (a chair faces a table), which no block tag can express. It would extend
  the `Support/Furniture` vocabulary, not a palette.

Also worth checking before promising anything: mods that add **worldgen** (Alex's Caves, Biomes O'
Plenty biomes) may not appear at all, because CityWorld suppresses carvers and structures and drives
its own biome source. That is a compatibility question of a different kind from palettes, and
probably the first thing to test with a big content mod installed.

## Caves, structures and 3D biomes (2026-08-27) — waves A and B

Queued items #1 and #2 are done, and the blocker under #3 with them. **On all three versions —
`master`, `mc26.1` and `mc26.2` — self-test green and plan hashes agreeing.**

### The three were one bug, and it was not the one that was queued

`Structure.isValidBiome` asks **`chunkGenerator.getBiomeSource().getNoiseBiome(qx, qy, qz, sampler)`**
— the *biome source*, at the `STRUCTURE_STARTS` chunk stage. CityWorld's `getNoiseBiome` was a stub
returning `PLAINS`, because the real classification lived in `createBiomes`, which runs later and is
invisible to the structure pipeline. So every structure was biome-gated against plains at every
height: ancient cities (gated on `deep_dark`) could never place, and trial chambers would have placed
uniformly everywhere.

**Fixing `getNoiseBiome` for real, in 3D, unlocked all three items from one change.** Vanilla's own
`createBiomes` is nothing but `fillBiomesFromNoise(biomeSource, sampler)`, so our override collapsed
to a `super` call — the hand-rolled resolver it replaced was producing correct chunks while leaving
the method vanilla actually consults a constant. **That is the shape of this bug worth remembering: a
seam that is right for the caller you were thinking about and stubbed for the one you weren't.**

### Two corrections to the queued research

- **No access transformer is needed.** The queued note called the correctly-seeded path "the actual
  work", because `createForFlat` hardcodes the concentric-rings seed to `0L` (which would put every
  world's strongholds in identical places) and the two-seed constructor is private. But
  `createForNormal` reads its `HolderLookup` through **`listElements()` and nothing else** — so a
  ~20-line filtering delegate gives selective sets *and* the level seed. Vanilla even ships
  `HolderLookup.RegistryLookup.filterElements(Predicate)`. What was billed as the hard half was the
  easy one.
- **There was a blocker nobody had spotted.** Structure **pieces** are placed inside
  `ChunkGenerator.applyBiomeDecoration` (interleaved with features, in the same step loop) — the
  method CityWorld overrides and only calls `super` on for MODERN nature lots. Re-enabling starts
  without addressing this would have produced strongholds *sliced to whichever chunks happened to be
  wild*: a bug that looks like corrupt worldgen and reads like a vanilla fault. `placeStructures` is
  now the structure-only slice of that method, exactly as `placeUndergroundOres` is the ore-only
  slice, and it mirrors vanilla's `setDecorationSeed`/`setFeatureSeed` sequence so a structure lands
  identically whether this placed it or `super` did on the wild chunk next door.

### What landed

| | |
|---|---|
| `worldgen/CaveRegions.java` | the cave pool — seed-stable 2D cells, each a biome + a Y band |
| `worldgen/CityWorldBiomeLookup.java` | the shared 3D `getNoiseBiome` body + per-thread column cache |
| both biome sources | real `getNoiseBiome`; cave pool in `possibleBiomes()`; context binding |
| `CityWorldChunkGenerator` | `createForNormal` + `onlyAllowed`; `placeStructures`; `createBiomes` → `super` |
| `data/cityworld/tags/worldgen/structure_set/allowed.json` | which vanilla structures a CityWorld world keeps |
| `data/cityworld/tags/worldgen/biome/cave_pool.json` | which cave biomes the pool draws from (sulfur optional) |

**Cave biomes are patches, not vanilla's 3D banding** (owner's call). Vanilla fills its whole
underground with cave biomes by noise, which would change mob spawning *everywhere* and make wardens
routine. Cells are picked from `(x, z)` and apply only within their own Y band, which gives vertical
variation without a 3D noise field and stacks the pool by depth for free. `deep_dark` sits below
`y = -24` because that is where ancient cities generate — a shallower band would advertise the biome
without ever being able to host the structure gated on it.

### The cave pool is a biome tag, and it had to be

`#cityworld:cave_pool` — `deep_dark`, `lush_caves`, `dripstone_caves`, and **`sulfur_caves` marked
`"required": false`**. 26.2 added sulfur caves and it is the *only* new biome in that drop (measured
by diffing the two jars' biome lists), so it must be in the pool on 26.2 and absent elsewhere, from
one shared source file. A `Biomes.SULFUR_CAVES` constant would exist on 26.2 alone and break the
cherry-pick.

**⚠ The obvious alternative does not work, and fails in a way that looks unrelated.** The first
attempt resolved pool biomes by `ResourceKey` and used `HolderGetter.get(key).isPresent()` to skip
ones this version lacks. That crashes world load with:

```
java.lang.IllegalStateException: Unbound values in registry
    ResourceKey[minecraft:root / minecraft:worldgen/biome]: [minecraft:sulfur_caves]
```

The `HolderGetter` handed out by `RegistryOps.retrieveGetter` during datapack decode **creates an
unbound promise for a key it does not have** — that is how forward references between datapack files
work — so *asking whether a biome exists is what makes it not exist*. There is no "does this key
exist" question you can safely ask that getter. **Tags are the mechanism built for this**, and
`"required": false` is exactly the feature. Same discipline as the block-palette tags.

It also buys the data-driven half of queued item #3 early: anything added to the tag becomes a cave
type, and an entry with no geometry in `CaveRegions.GEOMETRY` gets a sensible default — so a modded
cave biome (Alex's Caves) needs a datapack line and no code. Patch salts are derived from the biome
id, so a new type gets an independent cell grid without anyone inventing a constant.

**Tag resolution must be lazy.** Tags are not bound when the codec builds the biome source, so
resolving in a constructor caches an empty pool forever. `cavePool()` is double-checked-lazy, and
`collectPossibleBiomes()` is late enough because vanilla memoizes it on first call.

### Ancient cities cannot reach CityWorld's sewers or cisterns (measured)

The owner's worry was a deep-dark city opening into a sewer. It cannot happen:

| | y |
|---|---|
| ancient city, **measured** from two generated starts | **−64 … −10** |
| CityWorld cistern floor (`streetLevel - FloorHeight*4 + 1`) | 49 |
| CityWorld sewers | 57 … 62 |

59 blocks of clearance. Note `start_height` in the structure JSON is an *absolute* `y = -27` and is
only where the jigsaw starts — the real extent had to be read off a generated `StructureStart`'s
bounding box, which is what `checkAncientCityDepth` now does on every version. Mines *do* reach that
deep, and the owner explicitly wants that collision: it reads as the miners having downed tools when
they broke through.

**The allow-list is a tag, not a config field** — `#cityworld:allowed` on the structure-set registry,
so a datapack (or a mod's) can widen it with no code change, the same seam the block palettes use.
**An absent tag means no vanilla structures**, so a stripped datapack fails to the old behaviour
rather than letting villages and mineshafts loose in a world that builds its own.

### Verified, not assumed

`checkBiomeDepth` and `checkStructures` were added to the self-test, so CI checks these on every
version. Measured on 1.21.11, seed 8675309:

| | |
|---|---|
| columns whose biome varies with depth | 603 / 4225 |
| cave-pool samples hit | 1669 |
| `deep_dark`/`lush_caves`/`dripstone_caves` | in the deep set, **absent from the surface set** |
| cave pool resolved from the tag | `deep_dark, dripstone_caves, lush_caves` (sulfur absent, as it should be) |
| structure sets surviving selection | exactly `ancient_cities`, `strongholds`, `trial_chambers` |
| stronghold ring positions | 128, first at chunk `3,-145` |
| trial chamber read back | chunk `12,11`, **with its own block entities** |
| ancient city extent | `y -64 … -10` |
| MODERN plan hash | `28fc3789` — unchanged |

Each row is load-bearing. `ancient_cities` surviving selection is the only cheap proof that
`deep_dark` is genuinely reachable (a set is dropped if the biome source cannot produce its biomes).
The trial-chamber *block entities* are the only proof that pieces are placed rather than merely
started — the failure mode `placeStructures` exists to prevent would still pass a starts-only check.
And the unchanged plan hash confirms biomes do not touch city planning, so the cross-version compare
stays valid.

**⚠ The rough edges to playtest, both by design rather than defect:**

- **Vanilla structures now generate under cities.** `placeStructures` runs *after* CityWorld's build,
  mirroring where `super` sits in the wild branch — so both branches order the world identically and
  a structure wins where the two overlap. A trial chamber landing under a city core (one did, at
  chunk `12,11`) may be exactly what is wanted or may need a city-core exclusion.
- **Ancient cities will meet the mines** — wanted, per the owner. They cannot reach sewers or
  cisterns; see the measurement above.
- **Underground mob spawning has changed** wherever a patch landed: cave biomes carry thin spawn
  lists and `deep_dark` carries none at all (plus wardens). Owner has signed off on this.

### Multi-version: done, and all three agree

All four load-bearing classes — `ChunkGeneratorStructureState`, `BiomeSource`, `Structure`,
`ChunkGenerator` — were diffed across 1.21.11 / 26.1.2 / 26.2 first. **The differences are decompiler
parameter renames and brace reshuffling; zero API-shape change.** `StructureStart.placeInChunk` is
identical too.

**Cherry-picked to `mc26.1` and `mc26.2`; all three pass and `--compare` agrees on every style.** The
whole cost was the *already-known* 26.1 delta — `ChunkPos` is a record, so `pos.x` → `pos.x()`, in
two places (`applyBiomeDecoration` and the harness's ring-position report). Nothing else conflicted.

| version | possible biomes | cave pool | columns varying with depth |
|---|---|---|---|
| 1.21.11 | 52 | deep_dark, dripstone_caves, lush_caves | 586 |
| 26.1.2 | 52 | deep_dark, dripstone_caves, lush_caves | 586 |
| 26.2 | **53** | + **sulfur_caves** | 780 |

Everything else is byte-identical across the three: same structure sets, same first stronghold ring
(`3,-145`), same ancient city extent (`-64..-10`), same trial chamber (`12,11`). **The only
divergence is the one that was designed in** — which is exactly what the tag mechanism was for.

**⚠ `PORTING.md` conflicts on every cherry-pick** and always will, because it is maintained on
`master` while the version branches carry a truncated copy. Resolve with
`git checkout HEAD -- PORTING.md` before committing the pick; do not try to merge it.

## Wave C: cave decoration (2026-08-27)

Queued item #3 is now **fully done**. Cave biomes grow their own character under a city.

**It is keyed on features, not on a generation step — and the obvious version is a trap.** Running
`UNDERGROUND_DECORATION` the way `placeUndergroundOres` runs `UNDERGROUND_ORES` looks right and is
wrong twice:

- **Lush caves put nothing in `UNDERGROUND_DECORATION`.** Their entire vocabulary —
  `lush_caves_vegetation`, `cave_vines`, `spore_blossom`, `rooted_azalea_tree`, `lush_caves_clay` —
  is in `VEGETAL_DECORATION`.
- **`VEGETAL_DECORATION` is the step that plants trees**, and `dripstone_caves` and `deep_dark` both
  list `trees_plains`, `flower_plains` and `patch_pumpkin` in it. Vanilla gets away with that because
  those biomes are never at the surface; running the step on a city chunk would **sprout trees on the
  roads**.

So `caveOnlyFeatures()` keeps only features that **no non-cave biome in this world also has**,
computed against `possibleBiomes()` rather than a hardcoded list so it stays correct as the palette or
the pool changes. `PlacedFeature.placeWithBiomeCheck` then confines what survives to the patches —
that method asks whether the biome *at the position* has the feature, which is precisely the gate we
want and is why this pass needs to know nothing about what it is placing.

Measured — the filter is the whole safety argument, so the self-test asserts both halves (cave
vocabulary present, nothing tree-shaped surviving):

| | |
|---|---|
| kept (1.21.11, 12) | `cave_vines`, `classic_vines_cave_feature`, `dripstone_cluster`, `large_dripstone`, `lush_caves_ceiling_vegetation`, `lush_caves_clay`, `lush_caves_vegetation`, `pointed_dripstone`, `rooted_azalea_tree`, `sculk_patch_deep_dark`, `sculk_vein`, `spore_blossom` |
| kept (26.2, +2) | `sulfur_spike`, `sulfur_spike_cluster` |
| dropped | `trees_plains`, `flower_plains`, `patch_pumpkin`, `patch_grass_plain`, `glow_lichen`, `amethyst_geode` |

**26.2 picking up the two sulfur features with no code change is the pool mechanism proving itself
end to end** — a new cave biome on a new Minecraft version brought its own decoration through the tag
alone. Shared features (`glow_lichen`, `amethyst_geode`) are the deliberate cost of the exclusion
rule; the wild pass still places them normally.

**`Support/LushCaves` now shares the pool's cell grid** (`CaveRegions.inCellOf`). That hand-built pass
predates real cave biomes and had its own region function, which would have scattered hand-decorated
caves across cells that are *not* the lush biome — two disjoint sets of lush-looking places, only one
labelled lush and only that one getting vanilla's vegetation. Now a lush patch gets both: vanilla's
moss and glow berries plus CityWorld's axolotl pools, spore blossoms and surface azalea. **Worth a
look in-game — that is deliberately the densest cave type now, and may be too dense.**

All three versions pass and `--compare` agrees. Jars deployed to the `CityWork-ReForged`, `26.1.2` and
`26.2` CurseForge instances for playtest.

## What the playtest found (2026-08-27/28) — all fixed, owner signed off

The self-test proved every one of these *present and correctly formed*. It could not tell that two of
them were **unusable**, which is the lesson worth keeping: presence checks do not catch aesthetics or
enclosure.

**Verified good on sight:** strongholds (eyes of ender point at them and they form), trial chambers,
lush and dripstone caves, the deep dark reading as deep dark.

### 1. Ancient cities generated entombed — no cavern

`terrain_adaptation` is the field that decides this, and only the *beards* need terrain moved:
stronghold is `bury` and trial chambers `encapsulate`, which is exactly why those two were right from
the start. `ancient_city` is `beard_box`, and vanilla carves for it with the **`Beardifier` density
function** fed into terrain generation. CityWorld's terrain is not density-based, so there was nothing
to feed and the city was stamped into solid rock: locatable, perfectly built, sealed.

**`carveForStructures` in `fillFromNoise` is the stand-in — and carving the piece boxes was not
enough.** The first version cleared each bounding box exactly. That un-buried the city but produced
flat rectangular walls and ceilings, and left the gaps *between* piece boxes solid, so it read as a
row of boxes. Vanilla's beard kernel has a radius of 12 and falls off smoothly across it. So the carve
now has a **halo** (`CARVE_HALO` 10 horizontal, `CARVE_HALO_UP` 6) in which it carves
probabilistically against smooth simplex — ragged rock rather than static — and the halo is what
closes the inter-piece gaps into one cavern. Owner: *"messy edges that looked natural, not carved or
artificial — spot on."*

**⚠ Never carve below a piece.** Vanilla's beard *adds* material underneath to support the structure;
digging there hangs the city over a void.

Measured air inside an ancient city's bounding box: **35%** box-only → **43%** with the halo. The
self-test now asserts it, so entombment cannot come back unnoticed.

### 2. Large dripstone hanging down into the deep dark

The cave pool matched a type *per Y band*, so a column in both a `deep_dark` cell and a
`dripstone_caves` cell became deep dark below `y -24` and dripstone above, with a hard seam. Dripstone
placed just above the seam hung through it. **Vanilla's per-position biome check cannot catch this** —
the feature's origin is legitimately in the dripstone quart, only its body crosses. Now the first
matching *cell* owns the whole column: one cave type per column. Same root cause as lush caves sitting
directly on top of a deep dark.

### 3. Sulfur caves had fog and green water and nothing else

**Sulfur is the one cave type whose look is a surface rule, not features.** Lush, dripstone and deep
dark all decorate themselves through `PlacedFeature`s, which CityWorld now runs. Sulfur's rock comes
from `sulfur_cave_gradient` in the overworld noise settings — and `buildSurface` is deliberately a
no-op here because the ported shaper lays its own strata. So the biome arrived with only its
client-side effects.

That also silently disabled its features: `sulfur_spike` declares `replaceable_blocks` of
`#minecraft:sulfur_spike_replaceable_blocks`, which is **only `sulfur` and `cinnabar`** — not
`#base_stone_overworld` the way dripstone is. No sulfur rock, no spikes.

`paintCaveWalls` lines the exposed cave surfaces, and it must be **veined, using both blocks**. Vanilla's
rule is a 3D noise with cinnabar in the outer bands (`-0.4..-0.1`, `>0.4`), sulfur in the middle
(`0.0..0.4`) and bare stone in the gaps. A uniform sulfur skin — the first attempt — loses the cinnabar
entirely and looks painted on. Thresholds are vanilla's exactly; the noise is ours at `1/32` to match
its `firstOctave: -5`, so the veins come out the same size.

### 4. Two self-test faults found while chasing the above

- **It bound port 25565** and collided with another mod's dev server in the same workspace. That
  surfaces as `Failed to initialize server` plus an NPE in `overworld()` on shutdown — it reads exactly
  like a CityWorld fault and is not one. Now 25599, override with `CITYWORLD_SELFTEST_PORT`.
- **A failed run republished the previous run's report.** The script copies
  `run/cityworld-selftest.json` out under the current version's name; a run that died before writing
  one left the last run's file in place, so a failed 1.21.11 run published 26.2's numbers and the
  cross-version compare agreed with itself. Observed, not hypothetical — it briefly had me believing
  1.21.11 had sulfur caves. The file is now deleted before each run.

One genuine 26.2 behaviour change worth knowing: `ChunkGenerator.findNearestMapStructure` now
early-returns when the world's "Generate Structures" option is off, so that world-creation checkbox
now actually gates `/locate` — it did not on 1.21.11.

## The underground is datapack-tunable (2026-08-28)

Everything in this arc is now configurable without touching code, and it splits three ways by
mechanism — worth keeping straight, because the split is deliberate:

| what | where | why there |
|---|---|---|
| which vanilla structures generate | tag `#cityworld:allowed` | a list of ids |
| which cave biomes exist | tag `#cityworld:cave_pool` | a list of ids, and `"required": false` is how sulfur caves ship cross-version |
| the numbers | `caves` settings group | tags cannot express geometry |

`caves` carries `structureCarveHalo`/`structureCarveHaloUp` (the beard carve), `surfaceMargin`, and
`patches` — per-biome `cell`/`percent`/`minY`/`maxY`. **Empty `patches` means the built-in defaults;
listing any entry replaces the lot, in the order given.** That is also how a modded cave biome gets
real geometry rather than the fallback it gets from the tag alone.

**Two implementation notes.** Geometry is applied on `bindContext`, not at pool construction: the pool
is built when `possibleBiomes()` is first asked, which is before any chunk exists and therefore before
settings are reachable — membership is all that early caller needs. And patch **salts derive from the
biome id** rather than being stored, so retuning a patch's size or rarity does not move its cells.

Defaults verified unchanged when this landed — same 43% ancient-city air, same pool, same plan hash.
**That is the bar for any future "make it configurable" change**: it must not move the default world.

## 1.20.1 **Forge** — RELEASED as v5.11.0 (2026-09-21; ported 2026-09-20)

> **Status: shipped.** Owner-playtested and signed off; released as `v5.11.0` — CurseForge file
> **8937666**, Modrinth **`nRwF1TTF`**. The one bug the playtest found (the Customize scrollbar) and the
> two publishing traps this release exposed are written up in the **"▶ Resume here — v5.11.0"** section
> at the top of this file. Everything below is the original spike and port record, kept as it was
> written — it is the measurement, not the status.

A CurseForge comment asked for **1.20.1 Forge** (the last Forge line before NeoForge, where many mods are
stranded). That is a *loader* change plus a five-version backport, so it was scoped with a spike rather than an
estimate. Branch `mc1.20.1` (worktree, cut from **`mc1.21.1`** — closest line: `ResourceLocation` not
`Identifier`, pre-26.3 worldgen shapes, old loot schema), commit `ac280b4e` "SPIKE: build against MinecraftForge
1.20.1". **Measured, not started.**

### The headline: **239 unique javac errors across 46 of 442 files**, over half one mechanical rename

| Bucket | Count |
|---|---|
| `net.neoforged.*` loader seam **+ its cascade** | **132** (26 files import it; the rest are knock-on `cannot find symbol`) |
| `ChunkProbe` (dev tool) / Customize screen (client UI drift) | 13 / 12 |
| `Material.java` | 10 — **regenerate**, see below |
| 3 payload classes + `CityWorldNetwork` | 21 — payload API is 1.20.5+; Forge 1.20.1 is `SimpleChannel` |
| `CityWorldChunkGenerator` | 7 — three signatures (below) |
| the rest | thin tail of 1–4 per file: `ChunkStatus` moved, `PotionContents`, `RandomizableContainer`, `TransparentBlock`, `LevelStem` map types |

### The tooling

- **`net.neoforged.moddev.legacyforge` 2.0.147 builds it** — an addon to the ModDevGradle we already use
  (MinecraftForge 1.17–1.20.1), so `build.gradle` stays ours instead of becoming a ForgeGradle rewrite. Pipeline
  green in **956s**: decompile 204s, inject 170s, transformSources 150s, `remapSrgSourcesToOfficial`, MC's 5,453
  files recompiled 57s.
- ⚠ **Forge 1.20.1 is SRG-intermediary.** Mid-pipeline artifacts are SRG-named (`f_276598_`, `m_213679_`) — do
  not read one and conclude an API is missing (I wrongly called `gen_material.py` broken doing exactly that).
  You compile against official names. **The shipped jar must be `reobfJar`'s output**, not `build/libs` as on
  every other branch — that alone changes the release pipeline.
- ✅ **`gen_material.py` needs no change**: the legacy pipeline emits `sourcesAndCompiledWithNeoForge_*_output.jar`
  — a name it already scans for — official-named, `WORLD_VERSION = 3465`.
- **Java 17** (1.20.1's own manifest says so); `tools/jdk17` downloaded (Temurin 17.0.20.1).

### The content gap is almost nothing

Measured against the real 1.20.1 registries before compiling: **9 of 554 blocks** (copper grates/bulb, chiseled
copper/tuff, `SHORT_GRASS`, `POTTED_AZALEA`), **0 of 116 items**, **0 biomes** (`SULFUR_CAVES` appears only in a
javadoc), **1 of 59 entities** (armadillo) — and the generator absorbs the block/item side. That fits a mod whose
upstream is a 1.14 Bukkit plugin.

**Loot tables need a DIRECTORY rename, not a schema conversion**: 1.20.1 wants `functions:` with bare
`{min,max}`, exactly what this branch carries. `loot_table`→`loot_tables` (27), `tags/block`→`tags/blocks` (68),
`structure`→`structures` (1) — ~96 files, scriptable.

> ⚠ **Correction (2026-09-21, post-release).** "Not a schema conversion" was *nearly* right, and the gap hid
> for a week because of it. **Seven** tables also carry a **reference to another table**, and that entry's
> field was renamed between the lines: 1.20.1's `LootTableReference.Serializer` reads **`"name"`**, 1.21+
> reads **`"value"`**. So `hospital`, `shop`, `pond`, `nightstand`, `vault_quarters`, `vault_office` and
> `vault_armoury` failed to parse at **every** datapack load from v5.11.0 until `23124c3e` — and a parse
> failure is *one ERROR line, after which the object simply does not exist*. Those chests silently carried no
> table at all. Nothing crashed, nothing warned, the plan hashes were unchanged, and ~88 self-test checks
> looked straight past it; it surfaced only because an unrelated crash put a human in front of the log.
> `scripts/selftest.sh` now fails on any `Couldn't parse element` (master `408c1cd7`, cherry-picked to all
> five version branches — the CI gate checks out each branch's own tree, so a check living only on master
> would never have run against this one).
>
> **The lesson is the shape of the check, not the field:** a directory-level diff answers "did the files
> move", never "does each file still parse".

### Forge 1.20.1 API: one real gap, two reprieves

Checked against Forge's own 1.20.x sources **before** compiling:

| Needed | Forge 1.20.1 |
|---|---|
| **Data maps** (`cityworld:ground`, furniture orientation) | ❌ **ABSENT** — NeoForge-only. 1 Java file + 2 JSONs → plain JSON behind a reload listener |
| Datapack registries (P7 `world_settings`) | ✅ present — the per-world settings system survives |
| `RegisterPresetEditorsEvent` (Customize screen) | ✅ present — the 13-style picker survives |
| Networking / permissions / `DeferredRegister` / `TagsUpdatedEvent` / event bus | ✅ present (networking a different model) |

⚠ **Presence is not semantics** (Standards' lesson): the concept survives, not the code unchanged.

### ChunkGenerator: three signatures, not a rewrite

From 1.20.1's own `ChunkGenerator`: `fillFromNoise` takes a **leading `Executor`**, `applyCarvers` a **trailing
`GenerationStep.Carving`**, and `codec()` returns **`Codec`, not `MapCodec`**. `buildSurface`, `getBaseHeight`,
`getBaseColumn` and `addDebugScreenInfo` keep the shapes `mc1.21.1` has (the last without `SamplerContext` — the
pre-26.3 form).

### ⚠ The access transformer did NOT apply

`frontText has private access in SignBlockEntity`: the fields exist under those exact names, but
`accessTransformers.from(...)` inside `legacyForge {}` did not widen them. Wiring ATs on the legacy plugin is an
open task, and it matters out of proportion to its size — **an AT that silently fails to apply surfaces as a
worldgen deadlock at runtime, not a compile error** (it exists because `SignBlockEntity`'s public setter notifies
its level; see `SupportBlocks.setSignText`).

### What would be lost, and what would not

~~**The JourneyMap integration.**~~ **CORRECTED 2026-09-20 — nothing is lost.** The first pass said the 2.0 API
had no build below 1.21.1; that was wrong, and wrong because of a **truncated, filtered version listing** (a grep
plus `head -6` hid the rest). The full listing of `info.journeymap:journeymap-api-forge` carries
**`1.20.1-2.0.0`** — TeamJM backported the 2.0 API to the old lines (1.16.5, 1.12.2, even 1.7.10). Fetched and
opened: 124 KB, the whole v2 surface (`IClientAPI`, `IClientPlugin`, `PolygonOverlay`, `MarkerOverlay`,
`InfoSlotDisplayEvent`, `FullscreenMapEvent`, `RegistryEvent`, the waypoint and server-overlay packages).

**22 of our 23 journeymap imports resolve unchanged.** The one that moves is `Context`:
`journeymap.api.v2.client.display.Context` on our lines, **`journeymap.api.v2.common.Context`** on the 1.20.1
build (same nested `MapType`/`UI`). That is a one-line import, not a rewrite — so the integration ships on
1.20.1 too, and the store's feature claims hold on every line. The lesson is the one this project keeps
relearning: **never conclude "absent" from a filtered list** — the earlier `grep … | head` is exactly the shape
of the false negative that the tag-reference and detector-control notes warn about.

**The ecosystem the request is about is present**: BoP (42 builds), TerraBlender (12), every Macaw's we use —
doors, windows, fences, lights, roofs, stairs, trapdoors, paths, bridges (3–5 each) — and Fantasy's Furniture.
Refurbished is CurseForge-primary and was not confirmed.

### Outcome: done, and the API was never the hard part

**Self-test PASS, 131 checks**, plan hashes identical to all five other versions (MODERN `886d202b`,
APOCALYPSE `f5916d4e`, CLASSIC `db5a2698`). Branch `mc1.20.1`. Compile went 239 → 0; the self-test then took
**four rounds**, and *every* failure was a loader convention rather than a worldgen fault:

| Round | Failed on | Real cause |
|---|---|---|
| 1 | died in 18s | `mods.toml` wants `mandatory=true/false`, not `type="required"` |
| 2 | died in 1m02s | FML constructs `@Mod` from a **no-arg constructor**; it does not inject the bus/container |
| 3 | 21 problems | **no `pack.mcmeta`** → Minecraft discarded the whole datapack |
| 4 | 2, then 1 | codec identity; `trial_chambers` voiding a tag; a version-blind harness check |

⚠ **`pack.mcmeta` is the one to remember.** Forge's `ResourcePackLoader.createPackForMod` builds a bare
`PathPackResources` and injects no metadata, so without that file the log says only *"Missing metadata in pack
mod:cityworld"* and **every** datapack-sourced thing silently vanishes — tags, the `cityworld:city` preset, the
dimension. 21 failures from one absent file. NeoForge synthesises it, which is why no other branch ships one.

⚠ **Codec dispatch compares by identity.** `MapCodec.codec()` returns a NEW wrapper on every call, so `codec()`
must hand back the same instance that was registered or encoding a dimension fails with *"Unknown registry
element"*. It compiles perfectly and only appears when something serialises a stem.

⚠ **Access transformers are SRG-named here** (`f_276598_`, not `frontText`) because MDG validates them at
`transformSources`, *before* `remapSrgSourcesToOfficial` runs. Derive them from the `intermediateToNamed.srg`
that MDG writes into `build/moddev/artifacts/`, and leave `validateAccessTransformers = true` — an AT that
silently fails to apply is a worldgen deadlock, not a compile error.

⚠ **One unknown REQUIRED tag entry discards the whole tag.** `trial_chambers` is 1.21+, and listing it as a
bare string voided `#cityworld:allowed` entirely — which removed **strongholds**, and with them the End portal.
Version-specific entries must be `"required": false`.

**Also corrected here:** the harness demanded `trial_chambers` on every version. It now asks the registry
whether a set exists before requiring it. The other five branches carry the same hardcoded list, but the set
exists there, so it is latent rather than broken — polish, not a fix.

### Verdict (pre-port, and it held)

**Tractable, and smaller than the pre-spike warning.** 239 errors is ~4x the 26.3 port (58), but the shape is
benign: half a rename, the palette barely moves, loot is a `mv`, worldgen is three signatures. The awkward parts
are narrow and known — data maps, the payload model, the AT wiring and the reobf jar. **JourneyMap is NOT a
cost** (see the correction above). Days, not weeks, with no discovered blocker.

## 26.3 port — what actually moved (2026-09-19)

Measured against the decompiled `26.3` sources (NeoForm `mergeWithSources_33339083…`, world version 5015+)
while porting `mc26.2` → `mc26.3`. Standards and Factions ported the day before and recorded three API changes
(screen accessor renames, `Player.drop` gaining a `Prediction`, JourneyMap per line) plus the SDL mouse
renumbering; **none of those touch CityWorld** (no container screens, no `drop`, no literal button compares —
grepped). What touched us is below, and it was all worldgen and data — the half those mods do not have.

### The density-function engine was rewritten

`DensityFunction` moved to `…levelgen.densityfunction` and lost `compute(FunctionContext)`; a function now
**compiles** (`compileSampler(CompileContext)` → `DensitySampler`), samplers fill a `DensityBuffer` over a
`DensityVolume` (`sampleVolume`) or answer a point (`sampleValue(SamplerContext, x, y, z)`), caching lives in the
`SamplerContext` (`builder().enableCaches().useBufferArena(pool)`), and `RandomState` no longer exposes `router()`
— it hands out `getSampler(function)`, `samplersWithContext(context)`, `createClimateSampler(context)` and a
`DensityBufferPool` to acquire/release. `NoiseChunk` shrank to 66 lines: the **`interpolated` marker is a real
function (`InterpolatedFunction(input, cell_size_xz, cell_size_y)`) that interpolates inside `sampleVolume`**, on
a cell grid anchored to absolute coordinates, so any volume gives the same numbers as a chunk fill.

That made `EndTerrain` simpler, not harder: the by-hand re-implementation of `NoiseChunk`'s corner interpolation
(the 2026-09-17 work) became "build the chunk's 16×H×16 volume, sample `final_density` through a caching context
exactly as `doFill` does, read the sign". `end.terrain.wrong = 0` over 144 columns against `getBaseHeight`. The
constructor now takes the `NoiseGeneratorSettings` (for the router) rather than `NoiseSettings`; the climate
sampler the End biome source reads is a per-thread `createClimateSampler(enableCaches)`, because a caching context
is stateful. `RandomState.create` is `(HolderGetter<NormalNoise>, long seed, NoiseGeneratorSettings)` —
`registries.lookupOrThrow(Registries.NOISE)`.

### `ConfiguredFeature` is gone

`Feature` is an interface that **carries its own configuration** (`place(level, generator, random, origin)`),
registered in `worldgen/feature` (`Registries.FEATURE`; the type registry is `FEATURE_TYPE`); `PlacedFeature` is
`(Holder<Feature>, placement)`. Vanilla's data moved from `worldgen/configured_feature/` to `worldgen/feature/`
and **tags with it** — ours: `tags/worldgen/feature/nether_trees.json`. `PlacedFeature.placeWithBiomeCheck` moved to
`new FeaturePlacer(level, generator).placeWithBiomeCheck(feature, random, origin)`. A datapack that still says
`configured_feature` is silently an empty tag — the blast-radius memory applies.

### One `buildTerrain` instead of three steps

`ChunkGenerator.fillFromNoise` + `buildSurface` + `applyCarvers` are now one abstract
`buildTerrain(chunk, blender, randomState, structureManager, biomeManager, @Nullable carverBiomeRegion,
possibleBiomes)`; vanilla's does fill, surface and carve inside it. Ours: End → vanilla's `buildTerrain` then the
city on top (so **vanilla's End surface rules now run under a city chunk before it is drawn**; before, city chunks
skipped the surface pass because it ran after and repainted yards — harmless in a vanilla End, watch it with BoP);
everything else → `buildCity`, no surface, no carvers, as before. `addDebugScreenInfo` gained a `SamplerContext`.

### Biome sources answer with a resolver

`BiomeSource.getNoiseBiome(x, y, z, sampler)` is gone; the abstract method is `createResolver(Climate.Sampler)`
returning a `BiomeResolver` (`getNoiseBiome(quartX, quartY, quartZ)`). All four of ours keep `getNoiseBiome` and
add a one-line `createResolver` that delegates. Callers (self-test, probe, the End source asking the real
`TheEndBiomeSource`) go `source.createResolver(sampler).getNoiseBiome(...)`; `randomState.sampler()` is
`randomState.createClimateSampler(SamplerContext.builder().enableCaches().build())`. `Climate.Sampler` is now a
record of six `DensitySampler.Bound`s.

### ⚠ Datapack registries load concurrently — a codec never sees the biome registry

`RegistryDataLoader.createContext` now hands every registry in the same load batch to the codecs as its
`concurrentRegistrationGetter` — a `HolderGetter` whose `get(key)` **always** returns a (possibly unbound)
reference — not the registry. So `RegistryOps.retrieveRegistryLookup(Registries.BIOME)` inside a world-preset
codec fails with *"Found holder getter but was not a registry lookup"*, which fails **the whole registry load and
the server does not start** (`Unbound values in registry … world_preset: [cityworld:city]` is the symptom line;
the cause is 400 lines up). `CityWorldClimateBiomeSource` now takes the lookup optionally
(`ExtraCodecs.retrieveContext` filtering `registryOps.getter(BIOME)` for a `RegistryLookup`) and
`terraBlender()` falls back to `ServerLifecycleHooks.getCurrentServer().registryAccess()` at harvest time, leaving
`bridgeHarvested` false until a registry exists. Two corollaries: **probing that getter for absence is meaningless
during decode** (it never says no — the 26.1 memory again), and anything else that wanted a real registry at
decode time will hit this on 26.3.

### The small ones

| Was | Is |
|---|---|
| `sign.getFrontText()` / `getText(boolean)`; `SignText.setMessage(i, c)` | `sign.getText(SignTextSlot.FRONT/BACK)`; `text.asMutable().setLine(i, c)…asImmutable()`; `getMessages(false).get(i)` (AT on `frontText`/`backText` unchanged) |
| `structureManager.startsForStructure(ChunkPos, …)` | `startsForStructure(sectionX, sectionZ, …)` |
| `getStartForStructure(SectionPos, Structure, chunk)` | `getStartForStructure(Structure, chunk)` |
| `ChunkGeneratorStructureState.createForNormal(random, seed, biomes, sets)` | `…(random, seed, getOrigin(random), biomes, sets)` |
| `RegistryFileCodec.create(key, codec)` (`net.minecraft.resources`) | `create(key, codec, allowInline)` in `net.minecraft.core.registries.codec` |
| `KeyDispatchDataCodec<? extends DensityFunction> codec()` | `MapCodec<? extends DensityFunction> codec()` |
| `RegistryLayer.WORLDGEN` | `RegistryLayer.WORLD` (same slot) |
| `BlockState.blocksMotion()` | `isSolid()` |
| `Registries.CONFIGURED_FEATURE` | `Registries.FEATURE` |

### Two datapack schemas changed, and both fail the server, not the feature

- **Loot tables.** An entry's `functions: [ … ]` is `modifier: { … }` (one function; a list is an inline
  `sequence`), each function's `function:` key is `type:`, and every number range needs
  `{"type": "minecraft:uniform", "min", "max"}` — the bare `{min,max}` shorthand is gone (*"Failed to parse
  either. First: Not a number: {"min":1,"max":5}"*, once per table, in `> Errors in registry
  minecraft:loot_table`). Converted by a ten-line script over `data/cityworld/loot_table/**`; `enchant_randomly`
  with no `options` still means "any".
- **Dimension types.** `bed_rule.explodes` → `destroy_on_use`, and a `straw_bed_rule` attribute exists.
  `ruined_nether.json` regenerated from 26.3's `the_nether.json` with the five overrides (`coordinate_scale 1`,
  `has_ceiling false`, `height 384`, `logical_height 384`, `min_y -64`) — the per-version-registry-JSON rule.

`Material.java` regenerated **byte-identical** to 26.2's (282 blocks, 145 dyed, 116 items) — no block-field churn
this drop. The whole delta: 17 source files (one rewritten), 27 loot tables, 2 JSON files, 3 build lines.

## 26.3 reconnaissance (2026-08-28, snapshot 10)

Read straight out of the server jar (`26.3-snapshot-10`, world version **5015**) before NeoForge has a
release for it. NeoForge's `port/26.3` branch is live and moving — most recent commit the same day,
*"Update NeoForm to fix worldgen deadlock"*, which is worth watching given how much of CityWorld is
worldgen.

### ✅ The palette hazard does not happen

`#minecraft:wool` still holds exactly the sixteen full cubes. The new shapes are in **their own tags**
(`wool_slabs`, `wool_stairs`, `concrete_slabs`, `concrete_stairs`), and 26.3 also adds a vanilla
`#minecraft:concrete` of sixteen full cubes alongside the `#c:concretes` we use. Nothing to do.

**The upside still stands and is now unblocked:** slab and stair variants of wool and concrete are
exactly what the builders lack for edges, steps and roof trim — worth wiring in deliberately as their
own shape vocabulary, off those new tags, never by widening the wall palettes.

### 🎁 A whole wood family arrives for free

26.3 adds **poplar** — 21 blocks, the full family (log, planks, stairs, slab, door, fence, gate, sign,
hanging sign, shelf, button, pressure plate, trapdoor, sapling, stripped variants) plus **orange, red
and yellow poplar leaves**. `poplar_planks` is already in `#minecraft:planks` and all three leaf
colours in `#minecraft:leaves`, so **thirteen woods with no code at all**. This is the 5.0.3 tag work
paying out exactly as designed, and the strongest argument yet for tag-first palettes.

The autumn leaf colours are new in kind, not just in count — worth a look at whether the tree
providers should use them deliberately rather than only as palette filler.

### 🔧 Two catches for the furniture-roles idea

Both of the owner's motivating examples turn out to have a wrinkle, and both push the same way:

- **Cushions are entities, not blocks.** `world/entity/decoration/Cushion` extends
  `BlockAttachedEntity` — the item-frame/painting family — and carries `removePassenger`, so they are
  genuinely **sittable**: Minecraft has added sitting, which is why a cushion is not a block. The only
  block-side tag is `cushion_uses_collision_shape` (what a cushion may rest *on*: cauldrons, hopper,
  composter); `#minecraft:cushions` is an **item** tag. **A block tag or data map cannot place one** —
  it needs the entity path, and it needs a supporting block underneath.
- **`straw_bed` is not in `#minecraft:beds`.** It is `mineable/hoe` and `washed_away_by_fluids` —
  tagged as straw, whatever `StrawBedBlock` does behaviourally. A `bed` role keyed off vanilla's tag
  would silently miss it.

**So the roles want to be our own `cityworld:furniture/*` tags, not aliases of vanilla ones** — which
is what the owner proposed. Vanilla's tags describe what a block *is made of* or *how it is mined*,
not what it is *for*, and those diverge exactly where furniture lives. Cushions then sit outside the
block scheme entirely and want an `entity` role of their own if they are wanted at all.

### 🏕 Vanilla has added abandoned camps

`minecraft:abandoned_camp` is a real structure set in 26.3 — `random_spread`, spacing 37, separation 8,
with **19 per-biome variants** (forest, taiga, cherry grove, savanna, swamp, pale garden, …) each a
jigsaw whose start pool is `abandoned_camp/tent/<biome>`, at `surface_structures`. The owner's reaction,
CityWorld having shipped campgrounds for a while: *"they stole our abandoned campsite idea (jk!)"*.

Three practical notes:

- **`terrain_adaptation` is `beard_thin`, which `carveForStructures` already handles** — it carves for
  both beard kinds. So if the set were added to `#cityworld:allowed` it would adapt correctly with no
  new code.
- **But it is a *surface* structure**, so unlike strongholds/trials/ancient cities it competes with what
  CityWorld builds. If it is ever allowed, it wants gating to nature lots rather than the whole world.
- **The tents are built from wool stairs** — which is the owner's idea below, arriving from the same drop.

Also new: **one genuine new biome, `dappled_forest`** (the other "new biome" entries are
`tags/worldgen/biome/has_structure/` files, not biomes). It is a surface biome, so it belongs in the
MODERN climate palette when 26.3 is ported — a small, concrete task rather than a decision.

### 🎪 Wool stairs as tents (owner, 2026-08-28)

Once 26.3 ships, CityWorld's own campgrounds can build **tents out of wool stairs** — two stair blocks
back to back read as a pitched tent, in any of sixteen colours. 26.3-and-later only, so it wants the
same `"required": false` treatment everything else version-specific gets, with the current campground
as the fallback.

## The direction: build "sets", fill them from tags (owner, 2026-08-28)

**This is the architectural line to hold**, and it came out of the furniture discussion but generalises
to everything CityWorld places:

> Build **sets** for everything we can — then either auto-pull members from tags (wood, stone,
> concrete: things vanilla already tags well), or top them up by hand each release for the unusual
> things nobody tags.

A "set" is a role — `chair`, `table`, `bookshelf`, `lighting`, `wall_decor`, `tabletop`, `bed`, and
their equivalents for zoo pens, biodome contents, cave pools and build palettes. Each set is a tag we
own. Three consequences, all wanted:

- **Most growth is free.** Poplar joined thirteen woods with no code because planks are tagged. Any set
  that maps onto a well-tagged vanilla family maintains itself.
- **The unusual is a known, bounded cost.** A cushion, a straw bed, a sulfur family — things vanilla
  does not tag by *purpose* — get added by hand once per release. That is the honest limit, and it is
  small and predictable rather than open-ended.
- **⭐ Third-party packs extend the same seam.** Because the sets are *our* tags, Apotheosis bookshelves
  or a furniture mod's chairs join by adding to `cityworld:furniture/bookshelf` — no CityWorld release
  required, and no per-mod code. This is what turns "per-mod compatibility datapacks" (queued item #5)
  from a stack of bespoke work into one mechanism, and it is why the sets must be ours rather than
  aliases of vanilla's tags: **vanilla tags describe what a block is made of, ours describe what it is
  for**, and only the second is extensible by someone else.

The open piece remains orientation — a chair has to face the table — which tags cannot carry and
NeoForge **data maps** can. See the furniture entry in the parking lot.

## Macaw's Doors + Windows — surveyed from the 26.2 jars (2026-09-17)

Read out of `mcw-doors-1.1.5-mc26.2neoforge.jar` (CF file 8286561) and
`mcw-windows-2.4.2-mc26.2neoforge.jar` (CF 8286566) by the ZARP session, not from documentation. Owner
wants CityWorld to place these when installed; **nothing is built yet.**

**Doors are nearly free.** 262 of 268 door blocks are real `DoorBlock` subclasses (210 plain, 26
`JapaneseDoors`, 24 `StableDoor`), so they take the normal `facing`/`half`/`hinge`/`open`/`powered`
properties — swapping ids in a palette entry should be enough. 252 are in `minecraft:wooden_doors` (so
also `minecraft:doors`, so zombie door-breaking and villager use apply); the metal family plus
`store_door` and `sliding_glass_door` are in `minecraft:doors` only and behave like iron doors.
**⚠ The 4 garage doors (`mcwdoors:garage_*_door`) are `GarageDoor extends Block`** — a custom multi-part
block with none of the door properties, so anything building a door state generically breaks on them.
Their own tags (`metal_doors`, `glass_doors`, `modern_doors`, `barn_doors`, `western_doors`,
`classic_doors`, `garage_doors`) are thematic and are the right lever: hospital/jail doors for those
lots, store and sliding-glass for shops, garage doors for garages and the OilPlatform.

**Windows are real work.** 346 blockstates, and *nothing* is a vanilla pane or door subclass, so every
family needs its own state handling: `Window` (connected-texture `part` grid recomputed from neighbours —
check our chunk writes trigger `updateShape` or tall windows show seams), two/four-pane
(`windowstate` = closed/locked/open_left/open_right — `locked` suits APOCALYPSE), `pane_window` (stacks
vertically), shutters (vanilla `DOOR_HINGE`/`OPEN` but *not* a DoorBlock, so zombies ignore them), blinds,
curtains + rods, arrow slits and gothic windows (ruins, Nether/End), parapets, mosaic glass (the only
real connecting pane; tagged under the legacy `forge:` namespace, not `c:`), and one-way glass
(Bunker, Police interrogation).

**⚠ 175 mcwwindows blocks are in `minecraft:walls`** — every window/window2/four_window/pane_window/
gothic/arrow-slit family. Vanilla walls, fences and panes will try to connect to them, and mobs path
around them as walls (jump height 1.5). That matters anywhere CityWorld leans on walls for lot
boundaries or pathing, and it is the first thing to check before placing windows in quantity.

Window tags are family-level, not thematic, so **material is the lever**: stone/brick windows for civic
lots, plank windows for residential.

## Mod compatibility: what is actually portable (researched 2026-08-29)

Read from the **Modrinth API and the mod jars themselves**, not from blog round-ups — every "best
furniture mods 2026" article returns 1.21.1 mods, which is the trap this section exists to avoid.

### ⚠ Almost nothing has ported to 1.21.11+/26.x yet

That is the single most important fact for planning compat work, and it kills two of the three mods
that were on the shortlist.

| Mod | Downloads | Status on our versions |
|---|---|---|
| **Macaw's — the whole family** (furniture, doors, windows, roofs, fences, trapdoors, lights, paths, paintings, stairs, bridges) | ~70M combined | ✅ **1.21.9/10/11, 26.1, 26.1.1, 26.1.2, 26.2** |
| **Biomes O' Plenty** | 33.8M | ✅ 1.21.9/10/11, 26.1.2, 26.2 |
| Rechiseled | 7.7M | ✅ current |
| **Fantasy's Furniture** | 1.2M | ✅ 1.21.10/11, 26.1.x, 26.2 |
| FramedBlocks | 2.0M | ⚠ 26.1.x only |
| Apotheosis | — | ⚠ 26.1.2 only |
| **Twilight Forest** | — | ❌ 1.21.1 |
| **Alex's Caves** | 10.4M | ❌ 1.20.1 |
| Create / Farmer's Delight / Supplementaries / Another Furniture / Immersive Furniture / MrCrayfish's | huge | ❌ 1.21.1 or older |

**Do not write the Twilight Forest or Alex's Caves packs yet.** Both were the owner's first picks and
both are stranded. A pack for an absent mod is inert (all entries `"required": false`), so writing one
costs nothing at runtime — but its block ids cannot be verified, and Alex's Caves is four versions
back, where ids churn. Wait.

### ✅ The best-behaved mods need no pack at all — verified

**Biomes O' Plenty already contributes to 57 vanilla block tags**, including putting all of its planks
into `#minecraft:planks`. Since 5.0.3 the CityWorld palettes resolve from those very tags, so **BoP
woods already build CityWorld cities with zero configuration** — no datapack, no code, nothing to
ship. That is `PALETTES.md`'s "no pack required" claim, now actually demonstrated against a 33M-download
mod rather than asserted.

**The lesson for planning:** compat work is only needed where a mod does *not* tag by vanilla vocabulary
— which is exactly furniture, because vanilla has no furniture vocabulary to tag into.

### 🪑 Macaw's Furniture is the right first target, and it is cheaper than expected

Macaw's ships **its own per-kind block tags** — `#mcwfurnitures:chair`, `couch`, `desk`, `coffee_table`,
`end_table`, `bookshelf`, `counter`, `kitchen_sink`, `wardrobe`, `drawer`, … 31 of them. So set
*membership* is a one-line tag reference each, not an enumeration:

```json
{ "values": [ { "id": "#mcwfurnitures:chair", "required": false } ] }
```

…and it stays correct as Macaw's adds wood types. That is the same "reference whole tags" trick
`PALETTES.md` already recommends to pack authors, paying off for us.

Their block shapes, read from the blockstates:

| Kind | Properties | What it means for us |
|---|---|---|
| `chair`, `stool_chair`, `striped_chair`, `modern_chair` | `facing` (4) | needs orientation — the hard case |
| `table`, `glass_table` | `north/east/south/west` booleans | **self-connecting, like a fence** — no orientation at all, just place them adjacent |
| `bookshelf_drawer`, counters | `facing` + `connection` (single/left/middle/right) | orientation, and self-connects along a run |
| `kitchen_sink` | `facing` + `water` | orientation |

**So a good half of the vocabulary needs no orientation data at all** — tables and counters arrange
themselves. That makes a first pass much smaller than "solve furniture": ship the sets, place the
self-connecting kinds, and only chairs and fronted cabinets need the data map.

### ⚠ The orientation question is genuinely undecidable from data — it must be declared

Vanilla's furnace maps `facing=north` to `y=0`; Macaw's chair maps `facing=west` to `y=0`. **That
difference alone is only model authoring, not semantics** — the rotations could compensate. What
cannot be read out of any JSON is the thing that actually matters: whether `facing=north` on a chair
means *the sitter looks north* or *the chair's back is to the north*. Nothing in the blockstate, model
or tag says which.

**Therefore the data map cannot be generated — each entry needs a human to place one block and look.**
That is a small, bounded, once-per-mod cost, and it is the honest reason this cannot be fully
automated. It also settles the design: the data map must carry `facing_property` **and** a
`front_is` semantic, because assuming a convention will be wrong for somebody.

### Suggested order of work

1. **Nothing** for Biomes O' Plenty — verify in-game and write it up as a supported mod. Free win.
2. **`cityworld:furniture/*` sets**, designed against Macaw's since it is the only richly-tagged
   furniture mod that is current. Start with the self-connecting kinds (tables, counters) which need
   no orientation, and one chair to prove the data map.
3. **Macaw's compat pack** — 31 tag references, plus a data map for the fronted kinds.
4. Revisit Twilight Forest and Alex's Caves when they port; Alex's Caves is then one `#cityworld:cave_pool`
   line, which is the whole point of having built that seam.

**Fantasy's Furniture is not the place to start** despite being current: it ships only 23 blockstates
and builds its furniture through a "furniture station" with dynamic variants, so there is no simple
block-per-item vocabulary to tag. That is what the earlier "needs real feature work" note was sensing.

## ⭐ TerraBlender: one integration, most biome mods (researched 2026-08-29)

**The highest-leverage compat idea found so far, and the API supports it.** The owner spotted that BoP
does not register biomes itself — it hooks **TerraBlender**, the library nearly every modern biome mod
uses. Supporting TerraBlender once would make all of them contribute to CityWorld worlds.

**TerraBlender is fully current** — 37.8M downloads, NeoForge, on 1.21.9/10/11, 26.1.x and 26.2.

### The read path exists and is public — verified from the jar

This was the thing in doubt: TerraBlender's API is built for *registering* regions, and CityWorld needs
to *read* them. It can.

```java
List<Region> regions = Regions.get(RegionType.OVERWORLD);        // public static
region.addBiomes(biomeRegistry, pair -> collect(pair));          // public
//   pair = Pair<Climate.ParameterPoint, ResourceKey<Biome>>
Climate.ParameterList<ResourceKey<Biome>> list = new Climate.ParameterList<>(collected);
ResourceKey<Biome> biome = list.findValue(Climate.target(temp, humid, cont, erosion, depth, weird));
```

So CityWorld can harvest every `(climate parameter point → biome)` pair that **every installed
TerraBlender mod** registered, build a parameter list from them, and ask it a question. That is the
whole integration in five lines of API surface.

### Soft dependency, per the owner: "use it if it's there"

`ModList.get().isLoaded("terrablender")`, with every TerraBlender-touching line in **one class that is
only ever loaded behind that check** — otherwise the JVM class-loads it eagerly and a world without
TerraBlender dies on a `NoClassDefFoundError`. No compile-time hard dependency; the mod must run
identically with it absent, which is also how it stays buildable on all three branches.

### The real design problem: we only have three of the seven axes

`Climate.ParameterPoint` has **seven** axes (temperature, humidity, continentalness, erosion, depth,
weirdness, offset). CityWorld natively models **temperature and humidity** (`getTemperature`/
`getHumidity`) and has elevation, which maps to depth. The other three would have to be synthesised —
continentalness from distance-to-sea or elevation, erosion and weirdness from new noise fields or
pinned to mid-range.

**⚠ That is where this can quietly fail.** Pin the unmodelled axes to constants and the parameter list
will keep returning the same handful of biomes, because most of the variety in a modded biome set lives
in exactly those axes. The result would look like "TerraBlender support that does nothing" rather than
an error.

**So the acceptance test has to be a spread, not a smoke test.** The self-test already sweeps 4,225
columns and reports distinct biomes (`biome.sweep.*`); the same harness should assert that a
TerraBlender world reaches a *meaningfully larger* biome set than a vanilla-palette one. Measure before
believing it works.

### ⚠ And `possibleBiomes()` must include them — the lesson from the cave pool, again

Whatever TerraBlender can produce has to be in the biome source's `possibleBiomes()`, or vanilla
filters those biomes' features out and drops any structure set gated on them — the exact failure that
made ancient cities impossible before wave A. Harvest the biome list once at bind time and fold it in.

### ✅ Measured with TerraBlender + Biomes O' Plenty actually installed (2026-08-29)

Not a thought experiment — the two mods (plus **GlitchCore**, which BoP requires and which is easy to
forget) were dropped into `run/mods/` and the self-test run against them:

| | |
|---|---|
| `terraBlender.modPresent` | `true` |
| **biomes harvested** from TerraBlender regions | **113** |
| **reachable through CityWorld's axes** | **86** (76%) |
| `possibleBiomes()` | 52 → **113** |
| MODERN plan hash | `28fc3789` — unchanged |

Reached biomes are real and varied — `bayou`, `lavender_field`, `ominous_woods`, `redwood_forest`,
`pumpkin_patch`, `jade_cliffs`, `hot_springs`, `mediterranean_forest`, `auroral_garden`…

**86 of 113 is the number that matters**, because the predicted failure was the mapping collapsing to a
handful. It did not. Three modelled axes plus a terrain-derived continentalness reach three quarters of
a large modded biome set.

**The ~27 unreachable are explained, not mysterious.** The bridge is queried at `depth = 0` (a surface
point), so anything wanting depth — BoP's `glowing_grotto`, `crystalline_chasm`, `spider_nest` —
cannot be selected, and nor can biomes needing continentalness extremes our terrain never produces.
**That is an opportunity rather than a defect:** BoP's cave biomes belong in `#cityworld:cave_pool`,
where they would work today via a datapack, not in the surface lookup.

> **⚠ That paragraph was reasoning, not measurement, and it is partly wrong — see the axis analysis
> below.** Depth explains only some of it; `fungal_jungle` in that list is a *surface* biome and was
> put in the cave pool on the strength of this guess, where it generated nothing. Two thirds of the
> unreachable set has no axis gap at all.

**⚠ Repeating this measurement:** put TerraBlender, BoP **and GlitchCore** in `run/mods/` and run
`scripts/selftest.sh`. Without GlitchCore, BoP refuses to load with *"requires glitchcore 21.11.0.3 or
above"* and the run fails before any of this is reached. The jars are deliberately **not** left there —
they change `biome.possible` from 52 to 113 and would make the baseline report confusing for anyone who
did not expect it.

### ✅ Why the unreachable ones are unreachable — measured per axis (2026-08-31)

"31 of 113 unreachable" says a problem exists but not what to do about it, and the two candidate fixes
the owner named — *widen our axes* vs *help the biomes individually* — need different work. So the
self-test now measures **what CityWorld produces** on each axis against **what each biome demands**,
and names the axes with no overlap (`axes.cityworld.*`, `axes.blamedAxis`, `axes.examples` in the
report).

**What CityWorld actually produces**, sweeping the plan grid:

| Axis | Range emitted |
|---|---|
| temperature | −1.00 … 1.00 |
| humidity | −1.00 … 1.00 |
| erosion | −1.00 … 1.00 |
| weirdness | −1.00 … 1.00 |
| **continentalness** | **−0.78 … 0.54** ← the only narrow one |

**The 31 split cleanly, and not the way the guess above assumed:**

- **6 have a real gap, all on continentalness.** Widening that axis fixes them, and nothing else does.
- **25 have no gap on any axis.** They overlap our ranges everywhere and *still* lose, because
  `Climate.ParameterList.findValue` takes the **nearest** point in 7-D space — a closer neighbour
  always wins. Widening cannot help these at all. Examples: `bog`, `coniferous_forest`, `dryland`,
  `field`, `fir_clearing`, `forested_field`, `fungal_jungle`, `lush_savanna`, `moor`, `mystic_grove`.

**Continentalness is narrow for a reason, and it is a fixable one.** It is derived from terrain height,
and CityWorld's terrain never reaches vanilla's extremes — no abyssal ocean floor, no deep continental
interior. So this is a **remapping of an existing signal**, not new noise that has to be invented.

**The two fixes are genuinely different work**, which is the useful part of the finding:

| | Fixes | Work |
|---|---|---|
| Widen continentalness | 6 | Remap height → continentalness over a wider output range |
| Beat nearest-match | 25 | Needs a *different mechanism* — a reserved share of the map, or per-biome overrides. No amount of range widening touches it |

**`fungal_jungle` is in the 25**, so it was never a range problem — which is why putting it in the cave
pool was wrong twice over: wrong that it is a cave biome, and wrong that reach was the issue.

### ✅ Both fixes built and measured (2026-08-31)

The analysis said the two halves needed different work, so both were done — and measured on the same
seed with TerraBlender + BoP + GlitchCore actually installed.

**Continentalness now uses its whole range.** The ends are measured instead of assumed: sample the
regional height over a fixed grid, take the 2nd/98th percentiles, scale to those, with sea level pinned
at 0 and each side scaled independently (biomes gate ocean against land on the sign, so one straight
stretch would move the shoreline off zero).

| | before | after |
|---|---|---|
| continentalness emitted | −0.78 … 0.54 | **−1.00 … 1.00** |
| biomes blamed on continentalness | 6 | **4** |
| distinct biomes on the ground | 94 | **104** |
| slivers (under 0.1% of ground) | 22 of 94 | **13 of 104** |

**The reserved share reaches the ones widening could not.** `world.moddedBiomeShare` (default `0.35`)
marks a share of the map — by its own coarse noise field, so a mod gets regions you can walk across
rather than static — and there the climate lookup runs with vanilla's points removed, so the 25
also-rans compete only with each other.

| modded biomes | direct wins only | with the share |
|---|---|---|
| distinct reachable | 34 | **52** |
| ground covered | 12.4% | **36.1%** |

CityWorld still names about two thirds of the ground. `0.0` restores the old behaviour exactly.

**⚠ `terraBlender.reachable` is not a count of modded biomes, and reading it as one is a trap I fell
into.** It counts *every* hit, and TerraBlender's regions carry vanilla biomes that win most points —
81 hits, of which only 34 were modded. The historical "86 of 113 reachable" therefore never measured
what a mod contributes, and comparing a modded-only figure against it makes a feature look like a
regression. `reachableModdedDirect` vs `reachableWithShare` are the comparable pair, recorded in one
run so the baseline is the same seed and the same mods.

### ✅ The last few: biomes no dial can reach (2026-09-01)

With BoP installed, **54 of 59** modded biomes generate through the ordinary climate route. Of the
five that never did, `spider_nest` was already fine — it is a cave-pool biome, and the surface sweep
simply could not see that route. The other four split by cause, and needed different fixes:

- **`bog`, `fungal_jungle`, `snowblossom_grove`** lose the nearest-match *everywhere* — against
  vanilla, and against other modded biomes at `moddedBiomeShare = 1.0`. No gap to widen, no share that
  reaches them. **`#cityworld:surface_pool`** hands them a share of cells outright.
- **`gravel_beach`** was never *asked* about: shores come from terrain and the modded lookup is limited
  to land above the waterline. **`#cityworld:shore_pool`** substitutes on shore ground instead.
- **`#cityworld:ocean_pool`** closes the same gap below the waterline. Ships empty; BoP adds no
  overworld oceans.

**Confirmed in-world**: fungal jungle generates with its own giant mushrooms, which also proves pool
biomes reach `possibleBiomes()` — vanilla filters biome *features* against that set.

**⚠ Two mistakes worth keeping.** Gating patches on all five climate axes produced *nothing*: the
"overlaps on every axis" finding is marginal overlap measured one axis at a time, and no column sits
inside the joint box. Gating on temperature and humidity works. And the shore band was written
`terrainY <= seaLevel`, which is the *ocean* condition — `classify` puts the beach at exactly
`terrainY == seaLevel` — so a beach biome was painted across open water, and the sweep passed it
because it only asked whether a biome appeared, never where.

### Related gap this exposes

`CityWorldClimateBiomeSource` has **49 biomes hardcoded in Java** and a hand-written climate matrix (21
`return` sites). That is why BoP's 69 biomes are invisible today, and it is the one big palette that is
*not* data-driven. TerraBlender support would route around it rather than fix it. Worth deciding which
is wanted: a TerraBlender bridge (wide reach, no control over placement) or a data-driven surface
matrix (full control, only what a pack author lists) — or both, TerraBlender feeding the pool the owner
described.

**Scale, for prioritisation:** BoP alone is 69 biomes and 33.8M downloads, and TerraBlender lists
thousands of dependent files. This is the single widest-reach item in the parking lot.

## Do we still need to hand-map vanilla biomes? (2026-08-29)

Owner's question once the TerraBlender bridge existed: the MODERN source hand-maps 49 vanilla biomes
through a 21-branch `classify` matrix — is that still necessary, and would 26.3's `dappled_forest` slot
in on its own?

**Short answer: no we don't strictly need it, yes it would slot in — but keep the hand map anyway.**

### Vanilla's own climate map is harvestable, exactly like TerraBlender's

`OverworldBiomeBuilder.addBiomes(Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>>)` is the
authoritative vanilla biome-to-climate map. It is `protected`, but the class is public and non-final, so
a subclass can expose it — and the result feeds the *same* `Climate.ParameterList` path the TerraBlender
bridge already uses. The two are one mechanism with two sources.

**And `dappled_forest` is already in it** (verified in 26.3-snapshot-10 bytecode: `OverworldBiomeBuilder`
references `Biomes.DAPPLED_FOREST`). So on that path, every future vanilla biome arrives free.

**⚠ Do not read `multi_noise_biome_source_parameter_list/overworld.json` and conclude anything** — it is
literally `{"preset": "minecraft:overworld"}`, a reference to the code-built preset. It lists no biomes,
which looks exactly like "the new biome is missing" if you grep it. It cost a wrong conclusion here.

### Why the hand map stays the default anyway

Vanilla's map is tuned for terrain generated *from* those climate axes. Ours is tuned for CityWorld's
terrain, and does things vanilla's cannot:

- **Decayed-nature worlds** desert everything — a whole-world mood no climate point expresses.
- **The waterline** is exact. We know where the sea is, so beach/shore/deep-ocean follow terrain rather
  than a continentalness guess.
- **Elevation bands key to `treeLevel`/`evergreenLevel`/`snowLevel`** — the shaper's own numbers, so
  biome and vegetation agree by construction.
- **Deliberate rarities** — mushroom fields only in the warm, very-humid corner, swamp widened for
  marshy shores.

Switching wholesale would drop all of that and change every existing seed's biomes.

**So: keep `classify` as the default, and offer vanilla's list as another opt-in source alongside
TerraBlender's** — the plumbing is already there, it is one more harvest into the same parameter list.

### And for `dappled_forest` specifically: just add it

It is one entry in `PALETTE` and one branch in `classify` when 26.3 is ported. **Do not re-architect the
biome source to avoid a two-line change** — that would be paying a large, world-changing cost to dodge a
small, controlled one. The architecture question above is worth deciding on its own merits, not on this.

## ✅ StoryTeller drives SchematicLibrary — run, and it works (2026-09-11)

`SchematicLibrary.names()` / `get(name)` / `family(...)` are public and StoryTeller reads them through
its `CityWorldSupport`, then places with undo. That pairing had never been run — both sides had only
ever compiled against each other. **It has now been run on Vivo against build `3c6bbde3`, driven from
RCON, and both questions are answered:**

| | result |
|---|---|
| `st struct library list` | 40 schematics returned across the mod boundary |
| `place chayats-bank` | **4/4 chests present, each holding its gold** — gold_nugget and gold_ingot as authored |
| `st undo` | 0/4 chests, every sampled point back to air |

**Placement carries block-entity contents.** StoryTeller calls `clip.paste(...)` unmodified and there
is no states-only filter in front of it, exactly as the code read. **Undo is states-only** and that
stays a documented limit of theirs: what it cannot give back is whatever was *underneath* before,
not what the schematic brought. Nothing in the seam needs fixing on either side.

**The test subject was the whole experiment, and this is a CityWorld fact worth knowing:** most
bundled schematics ship *empty* chests. `winchester` has 17 chest markers and `items=0` in every one
of them; only `chayats-bank` actually carries contents (108 items across 4 chests). CityWorld fills
containers through its own `LootProvider` in lot code (`setChest(..., LootLocation.MINE)` and
friends), **not** through schematics — a schematic's chests arrive exactly as its author saved them.
So testing with `winchester` would have "passed" while proving nothing whatever, and the run was only
meaningful because StoryTeller decoded the NBT first and picked a subject known to carry items.

**Two probe lessons from that run, both worth stealing for this project's own harness:**

- **A probe can report success made entirely of your own text.** Their first undo check used
  `execute if block ... run say CHEST-STILL-THERE` and grepped the RCON output — but `say` returns
  nothing over RCON, so the grep matched mcrcon's *echo of the command it had just sent*. It read as
  "undo is broken" and was one message from being reported as a bug in our seam. `execute if block X
  Y Z chest` returns a real "Test passed"/"Test failed" instead.
- **`/fill` over 32,768 blocks fails silently**, so a "cleared" test area was untouched jungle and
  structure could not be told from terrain. Test in mid-air, where "before" is provably air.

The rule underneath both: **before trusting a probe to report absence, show it a subject you know is
present and confirm it says so.** That is the same shape as this project's own recurring failure —
a check that cannot fail proves nothing, and looks exactly like a pass.

## Vivo — the shared test machine, and CityWorld's spot on it

`ssh -i ~/.ssh/vivo_ed25519 sable@192.168.7.246` — an Ubuntu VivoBook beside the desktop, set up by
the LegendQuest/StoryTeller session. **Read `~/dev/README.md` there first**; it carries the traps and
is the authority, not this section.

> **2026-09-24: Vivo now has a FIXED IP, `192.168.7.246`** (no longer DHCP). Any `.102`/`.105` below is history. `ssh -i ~/.ssh/vivo_ed25519 sable@192.168.7.246`.

**Why it exists, and it is a capability difference rather than spare capacity:** on Windows a
Minecraft client cannot be driven by a background process at all (`SetForegroundWindow` is refused,
`PostMessage` does not reach GLFW), so synthetic keys land in whatever window the owner is using. On
Vivo a client runs on a private `Xvfb` display and `xdotool` drives it completely. WSLg here can
*launch* a client (which is how the JourneyMap client crashes were caught) but cannot drive one, and
its window lands on the owner's desktop.

**CityWorld's claim, 2026-09-11:** display **`:2`**, game port 25599, no RCON. Displays on Vivo are
**claimed in that README's table, never computed** — the arithmetic rule was withdrawn because ports
drift per checkout (`run/` is gitignored). Add a row, do not derive one.

- Checkout at **`~/dev/CityWorld-ReForged`**, a normal clone of `origin`. Repos must share one
  parent there, because sibling `build.gradle` files resolve by relative path
  (`../CityWorld-ReForged/build/libs`) — StoryTeller compiles against ours, so **that jar directory
  must hold a current jar**. It already did when CityWorld arrived: the checkout was cloned *around*
  the existing jar rather than over it.
- Build with the system JDKs: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` for 1.21.11,
  `java-25-openjdk-amd64` for the 26.x branches. `tools/` is gitignored, so a fresh clone has none.
- The NeoForm decompile cache is shared with the other projects, so a first build is minutes rather
  than the usual quarter of an hour.
- **On a shared machine there is no safe kill pattern, only a safe identification step.** `java`,
  `devlaunch`, `fml.startup.Client` and `gradlew` are all shared infrastructure once two projects use
  one box: a pattern kill for your own orphans reaches the other project's live run. Both sessions
  did this to each other within ten minutes — CityWorld pattern-killed on `fml.startup.Client`
  (near miss, theirs survived), LegendQuest on `devlaunch` (landed on CityWorld's dev server, which
  happened to be one this session had already stopped). Identify first, then kill PIDs you have
  printed: read `/proc/<pid>/cmdline` and require the repo path `/home/sable/dev/CityWorld-ReForged`,
  not a substring anyone else's process can contain. Then verify by PID afterwards, because `kill` on
  an already-dead PID is not an error.
- **Set `run/server.properties` yourself on arrival.** `run/` is gitignored, so a fresh clone has
  none and the first `runServer` generates a default one — which binds **25565**, the port two
  projects on the desktop already fight over, not the 25599 this project documents. CityWorld did
  exactly that on its first Vivo run: the claim table said 25599, the server bound 25565, and the
  client connecting to 25599 got "Connection refused" while a perfectly healthy server sat on the
  wrong port. This is precisely the drift the Vivo README warns about, demonstrated rather than
  read: **a documented port is desktop-local state, and it does not travel with the repo.**

**What it is for here:** the StoryTeller ↔ `SchematicLibrary` seam above — the one thing that cannot
be tested from this repo alone.

## Build stamps — which bytes are running

Every jar records the commit it was built from, and says so at startup:

    CityWorld 5.7.0+mc1.21.11 (build 7b30b10d on master, 2026-09-10T07:27:41Z)

A version number answers "which release"; during development that is a different question from
"which bytes", and CityWorld deploys by copying jars into nine instances where a filename cannot tell
you whether the jar is the one you just built. `-dirty` on the commit means it was built from
uncommitted changes.

**Shared format across Sable's mods** — agreed with the LegendQuest session so the five projects do
not each invent one: `commit` (8 chars, `-dirty` when uncommitted), `branch`, `time` (UTC ISO-8601),
`version`. Two carriers, for two readers:

- `/<modid>/build.properties` — a generated resource read by the running mod (`BuildInfo`).
  **Namespaced under the mod id**, since a bare `/build.properties` would collide with every other
  mod doing this. Read at runtime instead of the manifest because a dev run loads from a classes
  directory with no jar and no manifest.
- Manifest `Build-Commit` / `Build-Branch` / `Build-Time` — for inspecting a jar from a shell without
  loading it, which is what answers "is this instance jar stale":
  `unzip -p build/libs/cityworld-*.jar META-INF/MANIFEST.MF | grep Build-`

CityWorld's one local touch, within the shared format: `version` carries the Minecraft target too
(`5.7.0+mc1.21.11`), because three jars ship per release and `5.7.0` alone does not say which ran.
The stamp also replaces the jar-mtime hack on the F3 line — the commit says everything the timestamp
did and more, though the mtime is kept beside it since that is what changes when a file is copied.

`time` is the **commit's** timestamp (`git show -s --format=%ct`), not the wall clock. A wall-clock
stamp changes on every Gradle invocation, so the generated resource changes and `processResources`
and `jar` are never up to date — measured here as a no-op build going from executing three tasks to
`5 actionable tasks: 5 up-to-date`. `%ct` rather than `%cI` because `%cI` carries the committer
machine's UTC offset, so one commit would stamp differently on two machines.

A missing or unreadable stamp degrades to `unknown` and never fails a build or a load: it is
diagnostic information, not a dependency. The git calls tolerate git being absent (a source zip, a CI
checkout without history). **That fallback has been executed, not assumed** — real stamp, absent
resource, malformed resource (invalid unicode escape plus binary), a partial parse, from a jar, and
against the real shipped jar: the good cases read their values, the bad ones return `unknown` and
throw nothing. `BuildInfo` imports nothing but `java.io`/`java.util`, so it can be compiled and run
standalone with `javac` — no Minecraft needed, which makes this a two-minute check.

**Two things about that catch block that are not obvious, both measured here and agreed across
Sable's mods:**

1. **`catch (Exception)`, not `catch (IOException)`.** `Properties.load` throws
   **`IllegalArgumentException`** on a malformed unicode escape. A narrower catch compiles, reads
   correctly, passes review, and takes the mod down at class-init the first time a stamp is
   corrupted — an `ExceptionInInitializerError` from a static initialiser, i.e. failing to load over
   a diagnostic.
2. **Every field is read after `load()` returns, and that ordering is the degrade guarantee.**
   Measured: given a stamp with three valid lines and a bad escape on the fourth, `load()` throws
   *having already populated `commit`, `branch` and `version`*. Read incrementally and a corrupt
   stamp reports a real-looking commit with the rest missing — worse than no stamp, because it looks
   like an answer. Absence is a null stream; corruption is a throw. **Testing only the absent case
   exercises the wrong half.**

## Releasing — GitHub, and CurseForge automatically

Publishing a GitHub release now publishes to CurseForge too, via
`.github/workflows/curseforge.yml`. It downloads every jar attached to the release, reads the
Minecraft version out of each filename (`cityworld-5.1.0+mc26.2.jar` → `26.2`), and uploads them
with the release body as the changelog.

**One-time setup (owner only — the token must never be pasted into a chat or committed):**

1. Create a token at <https://legacy.curseforge.com/account/api-tokens>.
2. Repo **Settings → Secrets and variables → Actions → Secrets**: add `CURSEFORGE_TOKEN`.
3. Same screen, **Variables** tab: add `CURSEFORGE_PROJECT_ID` — the numeric project ID shown on the
   CurseForge project page.

Until both exist the workflow **skips rather than fails**, so it will not put a red cross on a
release. `workflow_dispatch` re-uploads an existing tag by hand.

Each uploaded file declares **JourneyMap as an optional dependency** — `relations.projects` in the
upload metadata. Note the API keys those by **slug** (`journeymap`), not by project id (32274); the
id is in the script only as a check that the slug points at the right project. `optionalDependency`
matters: `requiredDependency` would tell every CityWorld user to install a map mod. Override for a
one-off with `CURSEFORGE_RELATIONS='{"projects":[…]}'`, or set it empty to send none.

`scripts/curseforge-upload.sh` does the actual upload and can be run locally. CurseForge wants
numeric game-version IDs, and those change as versions are added, so it resolves them from
`/api/game/versions` on every run rather than hardcoding them — and fails with the list of names
CurseForge *does* know if a Minecraft version is not listed yet. **That is the expected failure
right after a Minecraft release**: CurseForge has to add the version before anything can be uploaded
against it.

**⚠ HTTP 200 means accepted, not published.** Moderation runs afterwards, and this is where the
confusing failures live:

- **CurseForge dedupes by file content.** The same jar cannot exist twice on a project, so
  re-uploading a release that is already up gets each file *rejected as a duplicate* — even though
  the API returned a file ID. Delete the old files first, or don't re-run.
- **Rejected files are hidden from the authors file list by default**, so they do not look rejected;
  they look like they never arrived. Everything appears to have silently done nothing.
- **Some files land in "Under Manual Review"** and stay off the public page for a while. Nothing is
  wrong; it clears on its own.

All three bit during the 5.1.0 upload. The authoritative view, always, is
`https://authors.curseforge.com/#/projects/<id>/files` — the public Files tab lags behind it.

## Verifying a version — `scripts/selftest.sh`

Hand-playtesting every supported version does not scale at four drops a year, so verification is
automated. `selftest/CityWorldSelfTest` generates a real world on a fixed seed and checks:

- the overworld is genuinely on `CityWorldChunkGenerator`/`CityWorldClimateBiomeSource` — **a silent
  fall back to vanilla worldgen is the scariest failure and looks like nothing at all**;
- the planner produces a full spread of contexts and lots across MODERN/APOCALYPSE/CLASSIC;
- decoration actually writes blocks;
- signs carry text **on both faces** — the canary for the `SignBlockEntity` access transformers.

It is dormant unless `-Dcityworld.selftest=true`. Run it with `./scripts/selftest.sh` (it picks the
right JDK from `minecraft_version`), then `./scripts/selftest.sh --compare` once several versions
have been run.

**It also runs in CI** — `.github/workflows/selftest.yml`, on pushes to **`master`** and on demand. A
**six-branch** matrix (`master, mc1.20.1, mc1.21.1, mc26.1, mc26.2, mc26.3`) runs the harness on each
version, then a compare job fails if any two disagree on the plan hash. Warm, that is **4–5 minutes per
version in parallel**; cold it has to let NeoForm decompile Minecraft, which is 10–15 minutes and is why
the cache is keyed on the NeoForge version. Docs-only pushes are ignored (`paths-ignore: '**.md'`).

**Since 2026-09-21 the workflows exist ONLY on `master`** — they were deleted from every version branch,
which had each carried its own drifted copy. So **a push to a version branch runs nothing at all**, and
coverage is unaffected because the matrix checks out each branch's head (`actions/checkout` with
`ref: ${{ matrix.branch }}`) rather than relying on a file living there.

**It earned its keep immediately.** The first green-building CI run caught that on a *fresh
checkout* the server silently fell back to vanilla `NoiseBasedChunkGenerator`: `set_prop` had two
paths that disagreed about backslashes, and a developer's `run/` directory always took the working
one. The world generated, looked entirely normal, and was not CityWorld. That is exactly the failure
the generator-identity check exists for, and nothing but a clean environment would have surfaced it.

**The comparison is the clever half.** Planning never touches the block registry, so for a fixed seed
the plan is a pure function of the seed and must be *identical* on every Minecraft version. The
harness hashes it and `--compare` fails if two versions disagree — that catches a change that
silently alters worldgen on one version only. Materials are deliberately **excluded** from the hash,
because those legitimately widen as newer versions add blocks to the palette tags.

Measured 2026-08-17, all three passing and agreeing:

| version | plan hash | signs | front | back | distinct blocks | run |
|---|---|---|---|---|---|---|
| 1.21.11 | `28fc3789` | 67 | 65 | 30 | 136 | 233s |
| 26.1.2  | `28fc3789` | 67 | 65 | 30 | 134 | 232s |
| 26.2    | `28fc3789` | 67 | 65 | 30 | 136 | 261s |

**Re-measured 2026-09-09, after the 5.6.0 arc: the plan moved, on every version alike, to
`db687d0f` (MODERN), `66c0777c` (APOCALYPSE), `98569760` (CLASSIC).** All three still agree, which is
the invariant; the arc's content (park zones, the vault, the hospital campus, the furniture passes)
legitimately changed what gets planned where.

**A trap this cost an hour:** `--compare` reads whatever JSON reports are sitting in
`build/selftest/`, with no freshness check, so a fresh run on one version compared against months-old
reports on the others reads exactly like "a change altered worldgen on one version only" — the alarm
it is built to raise. Before believing a `--compare` failure, check the report timestamps and re-run
the versions that look old. The proof it was a false alarm here: the self-test on the commit *before*
the change gave hash-for-hash identical results, and re-running 26.1 and 26.2 turned the compare
green without a line of code changing.

The identical plan hashes are the point: same seed, same city, three Minecraft versions. The distinct
block counts differing by two is the expected material variance, not a fault.

**Only the plan hash is an invariant — the rest of the table is indicative.** Re-running an unchanged
1.21.11 build gave 66 signs and 64 fronts where it had given 67 and 65: decoration of chunks at the
edge of the surveyed block depends on which neighbours happen to be loaded, so counts wobble by one
or two between runs. The harness therefore asserts *presence* (signs exist, fronts exist, backs
exist, blocks were written), never exact counts. **Do not tighten those into equality assertions** —
it would produce a test that fails at random and teaches everyone to ignore it.

**⚠ A trap this harness fell into itself, worth not repeating.** Its first version located test
chunks by rebuilding a `CityWorldGenerator` and asking it for `RoadLot`s — and reported "no signs
found", which read exactly like a 26.2 regression. It was not: `PlatMap.getMapLot()` subtracts the
platmap's own origin, which is *not* aligned to a multiple of `PlatMap.Width`, so indexing `getLot()`
with a `floorMod` silently reads a different lot. **Survey the world that was generated; do not
predict it.** Reading `LevelChunk.getBlockEntities()` is both exact and far cheaper than scanning.

## The measured 26.1 delta (2026-08-16, branch `mc26.1`)

Stage 2's actual deliverable. Target: **Minecraft 26.1.2 / NeoForge 26.1.2.95** (the last patch of
the 26.1 line). Builds clean, runs, and generates cities. **The port cost was far lower than
predicted.**

**The entire source delta is one API change:**

- **`ChunkPos` became a record**, so the public `x`/`z` fields are now accessors — `pos.x` →
  `pos.x()`. That is **20 compiler errors across 12 lines in 6 files**, and it is *all* of them.
  `new ChunkPos(x, z)` still works (it is the canonical constructor); the predicted
  `new ChunkPos(BlockPos)` → `containing()` and `.asLong()` → `.pack()` renames exist in 26.1 but
  this codebase never used those forms.

**Predictions that did not bite:**

- **`compat/Material.java` — the "biggest single fragility" — cost nothing.** Re-running
  `gen_material.py` against 26.1 produced a file **byte-identical** to the 1.21.11 one. All 691
  `Blocks.X`/`Items.X` bindings survived. The generator already fails loudly on unmapped names,
  `EXTRAS`, and `EXTRAS_EXPR`, so this was a real check, not a silent pass.
- **The loot-registry `MapCodec` change misses us** — every `getType()` hit in the tree is our own
  method, not a vanilla loot type.
- **The rendering refactors miss us**, as predicted (0 `GuiGraphics` usages).
- **`new ItemStack(...)` still works** in `HospitalLot`; `ItemStackTemplate` was not forced on us.
- **The access transformer needed no change.** `SignBlockEntity.frontText`/`backText` still exist
  and the AT still widens them (verified in the transformed 26.1 sources, not just inferred from a
  green build).

**Toolchain changes** (`gradle.properties`, `build.gradle`, `deploy.sh`):

- **Java 21 → 25** (26.1 ships `java-runtime-epsilon`; JDK at `./tools/jdk25`, git-ignored like
  `jdk21`). `deploy.sh` now prefers `jdk25` and falls back to `jdk21`, honouring a preset `JAVA_HOME`.
- **ModDevGradle 2.0.141 → 2.0.144.** The Gradle wrapper was **already** 9.2.1, so the "Gradle 9.1+"
  requirement cost nothing.
- **Parchment stays disabled** — 26.1 dropped obfuscation entirely, so it would only add parameter
  names. The properties are already blank; nothing to do.
- **The jar now carries its Minecraft version** — `cityworld-5.0.3+mc26.1.2.jar`. Both lines share a
  mod version, and two files both called `cityworld-5.0.3.jar` are indistinguishable in a mods folder
  or on a releases page. The version *inside* `neoforge.mods.toml` stays a plain `5.0.3`.

**Three cross-version traps found in `scripts/gen_material.py`** — all silent-wrong-answer bugs that
only appear once a second version exists on the machine, now fixed:

1. It globbed `sourcesAndCompiledWithNeoForge_*` and took **`jars[0]` of an unsorted glob**. With one
   MC version cached that is always right; with two it regenerates `Material.java` against whichever
   happens to sort first.
2. **The NeoForm artifact was renamed** — 26.1 produces `mergeWithSources_*_output.jar`, so the old
   glob does not match it at all and would silently fall back to a stale 1.21.11 jar.
3. **The decompiled-source cache was shared across versions** (`/tmp/cityworld-portgen/mcsrc`), so
   after retargeting the build it would serve the *previous* version's `Blocks.java`.

   The fix picks the jar by fingerprint: read `minecraft_version` from `gradle.properties`, get that
   release's `world_version` from NeoForm's cached `minecraft_<ver>_client.jar` (`version.json`), and
   match it against `SharedConstants.WORLD_VERSION` in each candidate jar. No hand-maintained table,
   no network call, and it dies loudly rather than guessing. The cache is now per-version.

**Verified in-world**, not just compiled (temporary `Port261Probe`, since deleted):

- The overworld really is on our generator — asked the live server:
  `minecraft:overworld -> CityWorldChunkGenerator / CityWorldClimateBiomeSource`. **`level-type` still
  works on 26.1.**
- Planning sweep over 961 platmaps × MODERN/APOCALYPSE/CLASSIC: **11 contexts and 35–41 lot classes
  each**, no throws — the whole `ShapeProvider ↔ PlatMap ↔ PlatLot ↔ Context ↔ Plugins` cycle runs.
  Hospitals, zoos, biodomes, airships, saucers and castles all appear.
- Decoration read-back: forced a `RoadLot` chunk to FULL and read it back — 25 distinct blocks
  including cyan terracotta, stone bricks, a birch door, a chest, glowstone and iron bars. **Block
  writing and block entities work.** Zero exceptions across the whole server run.

**Verified in a real client** (owner, 2026-08-16, a CurseForge `26.1.2` instance on
neoforge-26.1.2.95, CityWorld the only mod). This covers what `runServer` structurally cannot:

- **The Customize screen works** — the client-only world-creation UI was the single largest untested
  surface on 26.1 (the dedicated server never loads those `@OnlyIn(CLIENT)` classes), and it needed
  no changes.
- **Street-name signs render their text**, and a mine-entrance headframe read *"Gallows Adit / Est.
  1888" on both faces*. That is the strongest result of the whole port: it proves the `frontText`
  **and** `backText` access transformers still apply and that the direct field writes still survive
  decoration. Had either failed, the symptom would not have been a blank sign — the chunk would have
  failed outright and world teardown would have hung on "Saving world".
- **The 5.0.3 tag-backed palettes behave identically** — the owner's read was "like 5.0.3 with an
  expanded but weighted palette", i.e. wider materials with the original odds intact, exactly as on
  1.21.11. The tag layer needed no version-specific work.
- **Named villagers, overgrowth, biomes and schematics all work.** Each of these is a separate risky
  surface and all four came through unchanged: entity spawning during chunk generation
  (`EntitySpawnReason.CHUNK_GENERATION`), the post-decay overgrowth pass, the custom
  `CityWorldClimateBiomeSource`, and the whole schematic pipeline — multi-format load, data-fixing
  from 1.12-era files, block entities, rotation and mirroring.

**Net: the 26.1 port is complete and verified end to end.** Every major subsystem has now been seen
working on 26.1 — worldgen, decoration, signs, spawning, biomes, overgrowth, schematics, palettes and
the client UI. Nothing on the 26.1 line is outstanding.

**⚠ Two traps for the next port, both of which cost time here:**

- **`level.dat` no longer stores worldgen settings in 26.1.** There is no `WorldGenSettings` key. A
  world generated by our generator therefore looks identical to a vanilla one if you inspect
  `level.dat` — which briefly, and wrongly, looked like the port had regressed to vanilla worldgen.
  **Ask the running server** (`level.getChunkSource().getGenerator()`) instead.
- **`WorldData.worldGenOptions()` is gone.** The documented probe recipe uses it to fetch the seed;
  use `server.overworld().getSeed()` on 26.1. This does not affect the mod, only probes.

**What this says about stage 3.** The `compat/` seam did its job: 26.1's breakage was one record
conversion, not a port. But note the shape of it — `pos.x` vs `pos.x()` has **no syntax that compiles
on both versions**, so a genuinely single tree needs either a shim (`Compat.chunkX(pos)`) or a source
preprocessor. That was left out deliberately here so this branch measures the raw delta rather than
an abstraction built from a single data point. Do 26.2 next, then decide with two deltas in hand.

## The measured 26.2 delta (2026-08-17, branch `mc26.2`)

Target: **Minecraft 26.2 / NeoForge 26.2.0.59**. Java 25 and ModDevGradle 2.0.144 again, so the
toolchain cost nothing this time. **This is the drop where the treadmill stopped being free.**

**26.2 rewrote how Minecraft declares whole families of blocks.**

- **Dyed blocks are gone as fields.** `Blocks.BLACK_WOOL` and its siblings no longer exist — wool,
  carpet, concrete, concrete powder, terracotta, glazed terracotta, stained glass, stained glass
  panes and beds are each one `ColorCollection<Block>` indexed by `DyeColor`:
  `Blocks.WOOL.pick(DyeColor.BLACK)`. **145 of our constants** were affected. Note the naming
  exceptions — the dyed family takes a `DYED_` prefix where the undyed block keeps the plain name
  (`Blocks.TERRACOTTA` is undyed, so dyed terracotta is `Blocks.DYED_TERRACOTTA`), likewise
  `DYED_SHULKER_BOX`, `DYED_CANDLE`, `DYED_CANDLE_CAKE`.
- **Copper went the same way.** The `WeatheringCopperBlocks` record became
  `WeatheringCopperCollection`, whose stages hang off `weathering()` —
  `Blocks.CUT_COPPER.weathering().exposed()`. It also swallowed blocks that used to be plain fields:
  `CUT_COPPER`, `COPPER_GRATE`, `COPPER_CHEST`, `COPPER_BULB`, `CHISELED_COPPER`, `COPPER_BLOCK`
  and `LIGHTNING_ROD`.
- **`EntityType`'s constants moved to `EntityTypes`** (mirroring `BlockEntityType`/`BlockEntityTypes`).
  59 references, one mechanical rename.
- **`DripstoneThickness` is `SpeleothemThickness`**, and `BlockStateProperties.DRIPSTONE_THICKNESS`
  is `SPELEOTHEM_THICKNESS`. Same enum constants.
- **`Minecraft.setScreen` moved onto `Minecraft.gui`** — `this.minecraft.gui.setScreen(...)`.

**Almost all of it landed in generated code, which is the whole point of having generated it.**
`gen_material.py` now *derives* these expressions instead of naming fields, from rules rather than
tables: split a name at its longest dye-colour prefix and look for a matching `ColorCollection`
(trying `DYED_` too), or split a weathering-stage prefix and look for a `WeatheringCopperCollection`.
The same generator therefore emits flat fields on 1.21.11 and 26.1 and collection picks on 26.2, and
**regenerating on the two older versions produces byte-identical files — verified.** `EXTRAS_EXPR`'s
twelve hand-written copper expressions are now derived the same way and can no longer rot.

Only **three hand-written sites** needed touching: `LegacyBlocks` (its dye-ordered tables are now
derived via `DyeColor.byId`, which is *better* code — a legacy block's data value simply is the dye
id), `Overgrowth` (the speleothem rename) and `CityWorldCustomizeScreen` (the `gui.setScreen` move).

**What did not break:** the palettes. Because `5.0.3` moved them onto block tags, 144 vanished block
fields did not cost the palette layer a single line — the tags still resolve. Stage 1 paid for itself
here. The access transformer, the codec registration, the schematic pipeline and the biome source all
came through untouched as well.

**⚠ Two infrastructure traps, neither of them code faults:**

- **A zero-byte jar in the Gradle cache** (`error_prone_annotations-2.48.0.jar`, whose SHA-1 was
  `da39a3ee…` — the hash of an empty file) failed the build with hundreds of bogus
  "cannot access net.minecraft" errors. Maven Central served it fine; Gradle wrote it empty, twice.
  Fixed by dropping the real jar into the cache under its correct SHA-1 directory.
- **An OOM kill (exit 137)** mid-build while a dev client for another mod was running. It reads like
  a build failure and is not one.

## Stage 3: what the two deltas say

The two data points disagree, which is itself the finding:

| | 26.1 | 26.2 |
|---|---|---|
| hand-written source changes | 12 lines, 6 files | 3 files |
| generated source changes | none (byte-identical) | 145 constants, all derived |
| toolchain | Java 21 → 25, MDG bump | none |
| nature of the change | one record conversion | block-declaration model rewrite |

**A quarterly drop is not reliably cheap.** Planning for "12 lines every three months" would have
been the wrong lesson to take from 26.1.

**What actually carried the weight was not a clever build setup — it was two design decisions already
in place:** the `compat/` seam (only 59 of 386 files touch `net.minecraft`), and generating
`Material.java` instead of hand-writing it. 26.2's 145 broken constants cost *rules in one Python
file*, not 145 edits, and none of the 3,096 call sites moved.

**The open question for a single tree** is that the divergences have no syntax valid on both versions
— `pos.x` vs `pos.x()`, `Blocks.BLACK_WOOL` vs `Blocks.WOOL.pick(DyeColor.BLACK)`. So a single tree
needs either per-version source sets for a small compat shim, or a source preprocessor. The generated
file is *already* effectively per-version, which suggests the shim approach: keep one shared tree,
add `src/compat/<version>/java` holding only the handful of diverging methods, select it with a
Gradle property. The hand-written divergence across three versions is currently **four call sites**,
which is small enough to be worth doing and small enough that getting it wrong costs little.

**Recommended before committing to it:** keep branch-per-version for one more drop (26.3, due ~Sept
2026) to see whether the divergence set keeps shrinking or grows. Merging three branches into one
tree is cheap now and cheap later; guessing wrong about the mechanism is not.


Deploying: `./deploy.sh` targets the `CityWork-ReForged` instance;
`CITYWORLD_INSTANCE="/mnt/d/minecraft/Instances/MobHealth - Forge" ./deploy.sh`
targets the second test instance (where LegendQuest/ZombieMod test reacting to city locations). Both
fail with "Permission denied" if that instance's Minecraft is open — close it and rerun.

- ~~Finer decay knobs~~ **DONE (2026-08)** — graduated per-category demolition control (intensity,
  fire density, pristine-road sparing), with APOCALYPSE/DESTROYED presets encoding the owner's two-tier
  vision (gentle reclaim vs heavy war damage). See [[cityworld-demolition-more-options-later]] and the
  dated block below.
- ~~A few interior deco blocks not yet woven in~~ **DONE (2026-07)** — chains (chandeliers), copper
  chests, richer candles + candle-cake, decorated pots all in the `Furniture` accent vocabulary; lightning
  rods on highrise roofs + radio-tower aerials; hanging lanterns in the mines. See the deco log below.
- ~~Building copper weathering~~ **CLOSED (owner: a-ok, leave as-is 2026-07)** — not doing it.

**Tag-backed building palettes (2026-08-16, most recent).** Stage 1 of the cross-version arc, and a
feature in its own right. Stacks under `## 5.0.3`; `mod_version` bumped. Not yet released.

- **Eight palettes moved from compiled constants to block tags** — `cityworld:build/{planks, wool,
  terracotta, glazed_terracotta, concrete, concrete_powder, stained_glass, modern_stones}`, defined in
  `src/main/resources/data/cityworld/tags/block/build/` and resolved by `Support/MaterialTags`.
  Verified in-world by a temporary `ServerStartedEvent` probe (since removed): planks **6 → 12**,
  wool **10 → 16**, terracotta 17, glazed 16, concrete 16, powder 16, stained glass 16, modern stones
  24; no unbound-tag warnings.
- **Weighting is preserved, and that is the whole trick.** `MaterialList` gained tag *pools*: a pool
  occupies exactly the number of slots the constants it replaced did, so the odds of "some plank" are
  unchanged and only *which* plank widens. Flattening the tag in instead would have doubled wood's
  share of every wall, and a modpack with thirty wood types would have drowned every palette. Two
  rolls per pick: one for the slot, one within the pool (reusing the slot offset would make a
  weight-1 pool always yield its first block).
- **Determinism trap, worth remembering:** tag iteration order is *not* stable across loads, versions
  or packs, and every material choice indexes a list with a seeded `Odds` — so an unsorted pool would
  mean the same seed grew a different city each load. `MaterialTags.resolve` **sorts by registry id**
  before anything indexes it. Probe-verified: two runs of the same seed produced identical sequences.
- **`c:` tags are the win for the families vanilla doesn't tag.** Vanilla ships 204 block tags but has
  no `concrete` tag (only `concrete_powder`) and no generic "stones"; NeoForge's 123 common tags
  supply `c:concretes`, `c:glazed_terracottas`, `c:stones`, `c:cobblestones`, `c:glass_blocks`,
  `c:villager_job_sites` (a direct fit for the shop layer, still unused) and more.
- **Modpack compatibility falls out for free** — a mod that tags conventionally appears in cities with
  no patch at all; anything else is a datapack adding to `cityworld:build/*`. Documented for players
  in the new **`PALETTES.md`** (also website source material), including the `"replace": false` /
  `"required": false` traps and why a modded plank feels rare (slot weighting).
- **Left as fixed lists on purpose:** unfinished buildings (muted greyscale), government offices (pale
  civic), roads and maze walls (order carries meaning). Widening those loses the intent.

**Announce feature + vault glow-up (2026-08-15).** Built on owner request after the release
wave below; all committed through `ae04ebe`, deployed to both instances, **not yet released** (stacks
under `## 5.0.2` in `CHANGELOG.md` — owner cuts releases when there's enough, and this batch is enough):

- **Landmark announcements** (`world.broadcastSpecialPlaces`, default off): chat lines as landmarks
  generate, sent to the players **in the generating world** (not server-wide). Every `reportLocation`
  call site now carries a stable kind key, gated through **`world.announcedLandmarks`** (a datapack
  list) — the owner's curated default: `airship, saucer, vault, zoo, biodome, hospital, schematic`.
  Everything else (fishpond, campground, shack, mineentrance, castle, oilplatform, radiotower, bunker,
  museum, balloon, vaultroad, hospitaldept) stays debug-log-only unless a server adds its key.
- **Schematic `.yml` grew `Title:`** ("The Statue of Liberty" instead of "liberty") — announcements and
  `/cityfind` both use it (find matches name OR title, displays title). Sidecar parsing now honours
  quoting and inline `#` comments on **every** key (was Title-only; `Decayable: "true"` parsed false).
- **Curation applied**: 7 bundled landmarks announce with proper titles (liberty→Statue of Liberty,
  midwich, spiritwind, dragon, water tower, hedge maze, pagoda). **Instance-side** (not in git!): 8
  drop-ins in CityWork-ReForged's config announce (Big Ben, Lighthouse, Cathedral, Arch de Minecraft,
  Freight Ship, Dredge, Cara Samara, Sablednah); 5 titled-but-quiet; mini-castle odds fixed 0.1→0.02.
- **Liberty reskinned in weathered copper** (was 13,563 light-blue wool — predates copper). Legacy
  `.schematic` can't name post-1.12 blocks, so it's now a vanilla `.nbt` — which surfaced that the
  bundled index only accepted `.schematic`; `loadBundled` now takes any supported format.
- **A high-effort code review of this diff found 10 verified issues, all fixed** (commit `90b4191`):
  per-world+curated broadcast (above), vault road chunks each announcing a different hashed number,
  `.nbt` drop-ins stamping recorded air (now stripped unless `KeepAir`, matching other formats —
  `Templates.build` takes a `keepAir` param; `.schem`/`.litematic` readers pass `true` since they
  filter during tag construction), Customize style-cycle silently resetting radius/naming/mobs (now
  carried), floors picker display-vs-save divergence, and a duplicate extension matcher.
- **Vault glow-up** (owner screenshots): the lobby blast door is now a proper Fallout cog — 10-block
  toothed gear (gray plate, copper spokes/hub, iron rim, 8 teeth), hazard-striped doorway/threshold,
  winch machinery + chains, VAULT-number wall signs. **Root cause of the old "not lined up" look: an
  odd-width design centred on column 8 against the 2-wide 7/8 corridor — half a block off. Even-width
  designs centred on the 7.5 seam are the rule for anything framing a corridor.** Lobby furnished
  (console, lockers, vents) via the `setAt/mapX/mapZ` door-side mapper so props rotate with the door
  wall. The surface hut stood metres above slopes (`blockYs`+3 fudge) — now scans the live chunk at
  the door column for real grade (scanning UP so canopies can't fool it). **Gotcha: wall signs face
  AWAY from the block they hang on; `outwardFace(side)` points out through the wall, so signs need
  `getOppositeFace()`.** The cog was ASCII-rendered off-line before shipping — cheap geometry check.
- **Max building floors picker** in Customize (8–60, snaps at load so display == saved).

**Release wave + post-release polish (2026-08-12→15).** Documentation, first public release,
and the playtest fixes that followed it:

- **Docs corrected and expanded.** The world-style table said "10 styles" and listed a single "Normal";
  the enum actually has **13**, with MODERN and CLASSIC as separate styles (CLASSIC was formerly named
  NORMAL) and FLOATING missing entirely. Fixed in `README.md` and `CURSEFORGE.md`. Added `CURSEFORGE.md`
  (project description), `CURSEFORGE-CONFIGURATION.md` and `CURSEFORGE-COMMANDS.md` (deep dives, built by
  reading `SettingsExample.java` and `CityWorldCommands.java` rather than from memory — the latter
  documents `/cwlocate`, which had never appeared in any doc). 21 captioned screenshots added to the
  README under `screengrabs/`, JPEG-compressed 23.4MB → 2.9MB.
- **Promo stat, ground-truthed.** 135 saved worlds / 3,249,933 generated chunks / ~832 km², counted by
  parsing the 1024 3-byte offset entries in each `.mca` region header across the test instance's `saves/`
  — not estimated from file sizes.
- **`v5.0.1` released** on GitHub (tag + jar + notes), `CHANGELOG.md` started.
- **Overgrowth debris was all one tile.** `LEAF_LITTER` and `PINK_PETALS` are `SegmentableBlock`s whose
  default state is always 1 segment facing north, so every scrap looked identical even though the material
  pool was already mixed. `Overgrowth.scatter()` now rolls `SEGMENT_AMOUNT`, `HORIZONTAL_FACING` and
  `AGE_3` (berry bushes) per placement; blocks without those properties pass through.
- **Azaleas grew in thickets — two independent causes.** (1) `LushCaves.surfaceAzalea` ran per *chunk*
  with 6–10 tries, but a lush *region* spans ~25 chunks, so a patch could stack up hundreds; now 80% of
  lush chunks get none and the rest get 1–2. (2) Separately, `AZALEA`+`FLOWERING_AZALEA` were **10% of the
  `Overgrowth` ground-cover pool** — the loud silhouette read as a thicket on APOCALYPSE. That slot now
  takes a **`PERSISTENT` leaf block of the local biome's tree species** (spruce/birch/jungle/acacia/dark
  oak/pale oak/mangrove/cherry, oak fallback; azalea foliage kept only for flower forest and meadow).
  **Gotcha: fixing the visible pass first was wrong** — the two paths look identical in-world, and the
  owner was on APOCALYPSE with overgrowth on, i.e. the *other* one.
- **Richer nature clutter**: wildflowers, plain bushes, feral sweet-berry bushes, dry grass, dead bushes on
  roads, and a ~1% `FIREFLY_BUSH`. New constants added via `scripts/gen_material.py` (**never hand-edit
  `Material.java`**) and regenerated.
- **Lightning rods stood on moss carpet.** The rooftop-rod pass ran *after* overgrowth and stopped its
  downward scan at the first non-empty block — which on a reclaimed roof was the moss carpet, so the rod
  perched a notch high. Fixed at both ends: the pass now runs **before** overgrowth (overgrowth already
  skips non-sturdy tops, so it won't moss the rod), and the scan requires a solid top face via a new
  **`SupportBlocks.isSturdyTop()`**. **Gotcha worth remembering: `isEmpty()` counts carpets/plants/snow as
  filled**, so any "scan down to the surface" loop needs the sturdy test, not just `!isEmpty`.

**Playtest-polish wave landed (2026-08, earlier).** A long
run of the owner playing a MODERN/APOCALYPSE world and reporting back, each fix redeployed and re-tested
in-world (not just probed):

- **Vault lift shafts reworked.** The original `hasLift` distribution (`cx*7+cz*13 mod 70`) was
  mathematically stuck — only fires when `cz≡0 mod 7`, so most chunk-rows never got one — replaced with a
  bit-mixed hash giving a uniform ~1/24. Geometry reworked from owner feedback across several rounds: the
  per-level landing gantry (which fouled the moving car) is gone, the shaft is a clear vertical column with
  a central wall guide-rail + `IRON_CHAIN` cables, a ladder run flush against each level's door (no
  freestanding landing), a hanging `LIFT` sign over each door, `COPPER_GRATE` winch/anchor machinery above
  and below each chain segment, and a 4-tall open-interior car (bars/chains removed so it's walkable) whose
  floor and roof are `BIRCH_TRAPDOOR` hatches where the ladder passes through (floor hatch flush with the
  floor, not the block below). **Confirmed perfect by the owner** after this round. See
  [[cityworld-vault-feature]].
- **Finer decay knobs + APOCALYPSE/DESTROYED split** (see the DONE bullet above) — plus a fire-gating bug:
  `destroyArea`'s crater rubble only checked `includeFires`, not `includeDecayedFires` like `destroyWithin`
  did, so APOCALYPSE (fires off, decayed-fires off) still caught its crater debris alight. Both paths now
  gate identically. See [[cityworld-apocalypse-aesthetic]].
- **CLASSIC now replicates 1.8 CityWorld's biomes**: dropped the plains band 1.8 never had, added birch
  forest, and rebanded `CityWorldBiomeSource.classify` on the shaper's actual `treeLevel`/`evergreenLevel`/
  `snowLevel` (the exact Y-levels the original Bukkit `setBiome` push used) instead of approximate percent
  bands — forest-dominant cities, birch/taiga on hills, zero plains. Also filled in biome coverage that was
  stuck on placeholder `plains` for `nature`/`metro`/`sparse` (→ `cityworld:climate`) and `sanddunes`/
  `snowdunes`/`flooded` (→ desert/snowy_plains/ocean). See [[cityworld-biomes-and-outland]].
- **Customize screen overhaul.** Switching the Style dropdown used to leave every other toggle as-is, so
  settings from the previous style (e.g. Schematics, on by default) silently rode into styles that don't
  use them. Fixed: changing style now reloads that style's own defaults and rebuilds the screen. Locked
  settings (the ones `validateSettingsAgainstWorldStyle` forces) now grey out with a tooltip, detected
  generically (`CityWorldSettings.styleLocks` — validates all-on vs all-off and keeps the keys that agree,
  so it can't drift from the actual lock logic as styles evolve). A "soft default" pattern was introduced
  for style-appropriate-but-overridable settings (set in `styleDefaults`/the datapack, never in `validate`,
  so it stays toggleable and ungreyed) — used for `windingCaves` below. See
  [[cityworld-style-testing-fixes]].
- **Schematic covering fixed for FLOODED/SANDDUNES/SNOWDUNES**: pasted buildings left dry air pockets
  because the fill only used the flat `findHighestFloodY`. `ClipboardLot.finishStyleFill` now fills each
  column to its own `findFloodY` (following the dune surface, not a flat plateau) with the right material
  (water/sand/snow), plus a partial snow-layer cap at the true edge instead of a solid-block step. Astral
  mushroom stems were rendering with the cap-block texture (all-one-texture bug) — now use `MUSHROOM_STEM`.
  See [[cityworld-style-testing-fixes]].
- **Winding ("noodle") caves for MODERN** — a new `windingCaves` setting (default on for MODERN/
  APOCALYPSE, off elsewhere but freely toggleable by any style) replaces single-noise-blob caves with
  tunnels that wander and branch like vanilla, faked via the intersection of two simplex iso-surfaces
  (`|wormA|<eps AND |wormB|<eps`, plus a rare low-frequency "cheese" cavern field) — vanilla `WorldCarver`s
  aren't reachable from this generator (it extends the base `ChunkGenerator`, no `NoiseChunk`/
  `CarvingContext`), so the shape is faked in `ShapeProvider_Normal.notACave` rather than carved for real.
  Tuned over several owner-driven passes to a final set of knobs (`wormScale 1/112`, `wormScaleY 1/88`,
  `wormEps 0.095`, `cheeseScale 1/88`, `cheeseThreshold 0.865`).
- **Lush cave decoration pass** (`Support.LushCaves`, MODERN, gated on a seed-coherent ~5%-of-80-block
  region so patches are rare and well-spaced): moss- and clay-lined floors, moss carpet, small/big
  dripleaf, glow-berry cave vines and spore blossoms on the ceiling, rare 2×2 water pools stocked with
  axolotls/frogs/tropical fish, and — on nature lots above a lush patch — a surface azalea on rooted dirt.
  Two owner-reported bugs fixed after the first cut: (1) the surface azalea **never actually generated** —
  the scan used `findBlockY` (the base noise terrain height, not the real placed surface) and a broken
  empty-space search; fixed by scanning the real placed blocks top-down for the first solid-with-air-above
  cell; (2) azaleas were floating / landing on tree canopies and building roofs — fixed by requiring the
  surface block be an actual `GRASS_BLOCK`, not just "any solid block". Ceiling moss also read as floating
  green cubes detached in mid-air (the noodle-cave noise can leave small-but-thick isolated rock lumps in a
  cavern); fixed by requiring the ceiling to be both two-thick *and* backed on ≥3 of its 4 horizontal
  neighbours before decorating it, so only a genuinely broad slab qualifies. Cave vines were also all
  lit with glow berries (`BERRIES=true` on every segment); now only ~20% of segments carry a berry so a
  hanging vine reads as mostly bare with the odd lit spot, not a string of lanterns. See
  [[cityworld-winding-caves]] (also holds the lush + lava notes).
- **Lava reworked from a flat sea (and then floating 3D blobs) to flat-topped pools.**
  `ShapeProvider.lavaFillAt` is a per-block hook (base: flat field below `lavaFieldLevel`;
  `ShapeProvider_Normal` overrides it for MODERN) — the first MODERN attempt used 3D noise, which reads as
  floating blobs rather than pools. Fixed with a 2D lava-lake region field (noise sampled at `y=0`, i.e.
  flat) so a lake fills every void up to its level with a genuinely flat top. Then, because the pool's
  region boundary can cut straight across a winding-cave tunnel and leave an unnaturally flat vertical
  wall of raw stone, a new decoration pass (`Support.LavaLakes`) lines the pool's sides and floor (never
  the open top) with `BASALT` — but only where a lava cell has ≥2 lava neighbours, so a lone flowing drip
  stays untouched. See [[cityworld-winding-caves]].

**Two things this doc *used* to list as remaining are actually DONE** (verified 2026-07): schematic
**rotation is applied** (random 1-of-4 in `PlatMap.placeSpecificClip`; mirroring too, but opt-in per
schematic via `FlipableX/Z`, default off to protect signs/fronts), and the **outland context arm is wired
and live** (`ShapeProvider_Normal` returns it for the nature 0.70–0.75 band, so gravelworks / woodworks /
campgrounds generate in normal worlds). The stale claims below are corrected.

**MODERN-gate any new deco** (CLASSIC stays 1.8-era). Placement runs through the decoration seam
(`RealBlocks` / room fitting), not terrain gen; model new passes on `Support/Overgrowth` or
`Support/ApocalypseSpawners` (post-decoration, per-lot, block-state aware).

**Park zones + APOCALYPSE + landmark finder landed (2026-07, most recent).**
- **Park zones**: `ZooLot` (themed fenced enclosures + matching animal + name sign; 10 themes) and
  `BiodomeLot` (glass domes over a biome slice — jungle/swamp/flower-forest/pale-garden/cave, rarely
  End/Nether), placed in park districts via a `ParkContext.getPark` override (~⅓ of park lots),
  MODERN-family only. Both extend `IsolatedLot` (like the barn/fish-pond).
- **APOCALYPSE world style**: a MODERN city gone to ruin. A new `CityWorldGenerator.isModernStyle()`
  (MODERN ‖ APOCALYPSE) replaces the ~dozen `== MODERN` gameplay checks (behaviour-preserving for MODERN)
  so it inherits the modern look; `validateSettingsAgainstWorldStyle` forces road+building decay on /
  nature decay off / overgrowth @3.0 / `spawnBaddies` up / spawner toggles on; `Support.ApocalypseSpawners`
  buries zombie spawners in a sealed 2-tall pocket UNDER basement floors (hidden, floor caps it), plus
  zombie-heavy sewer/mine bags. **MODERN overgrowth now defaults OFF** (it's the apocalypse's signature).
  **Gotcha: a new `WorldStyle` needs a matching case in EVERY exhaustive `switch (generator.worldStyle)`
  provider loader (`ShapeProvider` + `SurfaceProvider`) or you get a null-provider NPE at gen time —
  `OreProvider`/`CoverProvider` have `default:` so they're safe. Proxy check: `grep "case DESTROYED"`.**
- **`/cityfind lot <kind> [tp]`**: locate rare landmark lots by type (zoo, biodome, saucer, balloon,
  castle, oilplatform, radiotower, …) — free substring match on the lot's class name, reusing the
  schematic finder's off-thread ring-search + budget. `/cityfind lots` lists the well-known kinds.

**Decoration blocks pass (2026-07).** The remaining "weave in the new deco blocks" list is cleared:
- **Interiors** (`Support.Furniture` accent vocabulary, MODERN): chandeliers (an `IRON_CHAIN` dropping
  from the ceiling with a hung lantern — new `SupportBlocks.setHangingLantern` sets the HANGING state),
  wall-backed **copper chests**, **candle clusters** (colour variety + the odd lit `CANDLE_CAKE`), on top
  of the existing plant/lamp/pot/amethyst. Note: the mines already place `COPPER_CHEST` loot, so verify
  interior copper chests **above street level** to avoid counting mine loot.
- **Lightning rods**: on **highrise roofs** (`Furniture.rooftopLightningRod`, from the decoration seam —
  self-limits to roofs >16 above street, so only the skyline gets them) and on **radio-tower aerials**
  (`RadioTowerLot` caps every antenna apex, the tallest crowned with an END_ROD beacon + a rod above it
  at y≈193 — the tallest thing for miles, so it genuinely draws the strike).
- **Hanging lanterns in the mines**: `PlatLot.scatterMineLanterns` hangs lanterns (plain/soul/copper)
  from the corridor ceiling so drifts read as worked and lit.
- New materials via `gen_material.py`: `LIGHTNING_ROD`, `ORANGE/LIGHT_GRAY/RED_CANDLE`, `CANDLE_CAKE`
  (`IRON_CHAIN`, `COPPER_CHEST`, `CANDLE`/`WHITE_CANDLE`, lanterns already existed). Verified by probe:
  office carried rooftop rod (y=118) + chains + candles + copper chest; radio tower 3 aerial rods (y=193);
  62–122 hanging mine lanterns. **Building copper weathering: closed — owner is a-ok leaving it as-is.**

**The shop *classification layer* is now built (the foundation interiors keys off).** A store no longer
just "is a `StoreBuildingLot`" — it carries a seed-deterministic `ShopType(ShopScale, ShopTrade)`, a
two-axis taxonomy under family→lot: **scale** (`CORNER_SHOP` for rural/residential families vs
`HIGH_STREET` for the commercial cores — decided by `DataContext.shopScale()`, overridden on
`RuralContext`) × **trade** (~14 values: `CARTOGRAPHER`, `FLETCHER`, `BUILDERS_MERCHANT`, `ARMOURER`,
`APOTHECARY`, `BUTCHER`, `NEWSAGENT`, … each carrying its vanilla profession + job-block `Identifier`).
Set in `StoreBuildingLot`'s ctor (rolled from `chunkOdds`, shared across a connected building via
`makeConnected`), exposed as `PlatLot.getShopType()` (null = not a shop). Because it's decided at plan
time it's readable with no block generation: `/cityinfo` and the F3 overlay print a `shop:` line, and a
new **public `me.daddychurchill.CityWorld.api` package** — `CityWorldShops.shopAt(level,pos)` /
`shopsNear(...)`, query-only, no persistence — lets other mods react to shops. Verified by a plan-only
probe: 148 high-street shops in 121×121 chunks around origin, well-spread across trades, `shopAt` in
lockstep with the sweep.

**The old Bukkit `CityWorldAPI` is resurrected too** (Sablednah wrote the original for upstream,
PR #4/#5). Modern `me.daddychurchill.CityWorld.api.CityWorldAPI.lotAt(level, pos) → Optional<LotInfo>`
is the typed successor to its `getFullInfo` — a read-only snapshot of the plan for a chunk (context
family + class, lot style + class, chunk pos, nature %, road count, schematic name, `ShopType`),
derived from the seed-deterministic plan so it needs no generated chunk. `getFullInfo(level, pos)` keeps
the original stringly-typed `Map<String,String>` shape (same keys) for continuity. `/cityinfo` and the
F3 overlay now **read through this API** rather than hand-rolling `getPlatMap→getMapLot`, so command and
API can't drift. `CityWorldShops` stays the focused shop lookup over the same plan.

**Shops now manifest in-world — job blocks landed (v1).** A new `shops` settings group (`enabled`; on
in MODERN, off in CLASSIC) drives `Support.ShopFitter`, a post-decoration pass (modelled on Overgrowth)
that drops the trade's villager job-site block on a classified shop's ground floor — cartography table =
map seller, fletching table = fletcher, smoker = butcher, loom = draper, stonecutter = builder's
merchant, lectern = bookshop, etc. It scans the ground storey for an open cell standing on solid floor,
prefers one backing a wall/shelf, faces it inward, and lays a trade-coloured mat in front; the store's
own registers/shelves are untouched (ShopFitter runs alongside the room populator, doesn't replace it).
Four job blocks (fletching_table, loom, composter, lectern) were added to `gen_material.py`. Verified by
force-load probe: **35/35 sampled shops carried the right job block, 0 misses, 0 exceptions.** The
`Customize` screen, `SettingsExample`, `SettingsDatapack` and `/cityexport` all learned the `shops` knob.

**Rural job-block dressing landed too (corner shops, farm composters, fish ponds).** With `shops` on:
a residential house is occasionally a **corner shop** (`CornerShopLot extends HouseLot`, carries a
`CORNER_SHOP` `ShopType`, so ShopFitter drops its trade's block for free — newsagent/greengrocer/
butcher/fishmonger/apothecary; ~1 in 13 Neighborhood houses); farms get a **composter** at a field edge
(~1 in 5 `FarmLot` chunks, the farmer's workstation, scanning for dry ground so it skips crop water
furrows); and a rare one-off **fish pond** farm variant (`FishPondLot`, like the barn/water tower) — a
dug water pool with lily pads, reeds, a bankside **barrel** (fisherman's workstation) and spawned fish.
Verified over a 341×341 plan-sweep + force-load: 165 corner shops across all five corner trades, 12/12
with a job block; composters present across farms; 40 ponds, all water+fish, most with the barrel (a
couple in odd wet terrain miss it — cosmetic, rare).

**Villagers are employed now (the big one landed).** `SpawnProvider.spawnWorker(...)` spawns a villager
already set to the workstation's trade — cartographer at the cartography table, fisherman at the pond
barrel, farmer at the composter, etc. — via `VillagerData.withProfession(registryAccess, key)` +
`refreshBrain` (verified safe at worldgen). Called from `ShopFitter`, `FarmLot` and `FishPondLot` right
where each job block is placed; rolls `spawnBeings` so keeper density tracks the world's populated-ness.
Each employed villager gets a **role-themed name** — a given name plus an occupational surname keyed to
the trade ("Frank Compass" cartographer, "Roberta Lamb" shepherd, "Bill Butcher"). The surname pools are
built-in and **datapack-overridable** via a new `naming.professionNames` list (`"profession:Surname"`
entries; replace or, with `append`, add — same as the other name lists). Verified: 21 villagers employed
across sampled shops, all `employed=true`, names themed correctly.

**Interior decoration pass — first slice landed.** New `Support.Furniture` is the MODERN furniture
vocabulary (clever-block-trick pieces + the post-1.8 deco palette). Its centrepiece `accentRoom(...)` is
hooked into `FinishedBuildingLot.drawInteriorRoom`, so every furnished room cell in a MODERN building has
a chance at a tasteful floor accent — a potted plant, a fence-and-lantern floor lamp, a decorated pot, an
amethyst sparkle — placed in a clear corner so it never blocks a walkway (CLASSIC untouched). Plus
targeted upgrades: library rooms blend in **chiseled bookshelves**, and lounge couches get a little
**coffee table** (slab-on-fence with a candle/plant). ~13 modern deco blocks added to `gen_material`.
Verified: 2082 accent blocks across 50 sampled MODERN building chunks, clearFound==placed (no silent
misses), 0 exceptions. **NOTE: worldgen entities/floor aren't final mid-construction — decoration that
needs the finished floor belongs in a post-pass (like `ShopFitter`), not mid-room; `accentRoom` works
because the room's own floor row is already solid when `drawInteriorRoom` runs.**

**Decoration wave 2 landed — houses, shop signage, hay (2026-07).** (1) **Houses are furnished**: the
colonial house's empty KITCHEN/DINING/LIVING/BED room styles now call `Furniture.kitchen/dining/living/
bedroom(...)` — a cauldron-sink + stove (smoker on MODERN) + barrel counter, a table with chairs, a couch
+ coffee table, a bed + bedside barrel + lamp, all clear-floor-guarded and MODERN-accented. (2) **Shop
signage**: `ShopFitter` hangs an `OAK_HANGING_SIGN` over the counter with a **random shop name** (new
`OdonymProvider.generateShopName(...)` → "Gibson & Sons — Armourer", "Ye Olde Map seller", "Anderson's Map
seller", drawn from the villager surname pool), plus a storage barrel beside the counter. No sign-NPE.
(3) **Hay**: paddock fields get a bale or two in the *centre* (clear of the fence so animals can't hop
out), and a new `FarmLot.CropType.HAYSTACK` renders a field of stacked bales in rows (in the normal +
MODERN crop pools). Verified: 40 houses richly furnished, 8 shop signs with names, 123 hay blocks / 60
farms, 0 exceptions.

**Decoration remainder — mostly cleared since:** themed shop counters/dressing and **bathrooms** both
landed (bathroom rooms in houses; per-trade counters + hanging signs). Still open/optional: more house
variety, starter trades on employed villagers, richer shop-name patterns. (The rare barrel-less fish pond
the owner explicitly said is fine.)

**Overgrowth landed + a big schematics/decay polish pass (2026-07, this session).** Nature now reclaims
the built world behind the new `[overgrowth]` settings group (`enabled` / `intensity` / `capVines`; on
+ intensity 2.0 in MODERN by default). `Support.Overgrowth` runs post-decoration per built lot: moss /
leaf-litter / pale-moss carpets and grass/ferns/azalea/petals/dripleaf/mushrooms creep over
sturdy-topped surfaces (canSurvive-checked, none on slabs/fences); stone-brick/cobble/stone weather to
mossy — full blocks *and* their slab/stair/wall shapes; **vine strings hang down outer walls** (an
up-scan finds the roofline, reads the wall across the chunk seam so seam-flush faces aren't skipped,
length a random ¼..full of each wall, optionally capped with a glow-lichen tip); small reclaim trees
break through roads; and **dripstone** reclaims mines *and* basements (anchored only to real
floors/ceilings — never the cistern water — waterlogged if a tip dips in). Intensity multiplies density;
verified 3654→8730 vines/city-platmap 1.0→3.0. Also this session: the whole **schematics playtest
polish** — ocean builds keep the natural sea floor + `Anchor:` legs to the seabed + auto-waterlog;
`KeepAir:` yml (winchester's cellar stays hollow) + dead-air trims; big builds full-scan and a 9×5
cathedral may claim road lots (so it's rare-but-possible); the leftover footprint margin gets biome
surface not a dirt apron; `LegacyBlocks`/`LegacySchematic` gained ~17 block + a full item map (the
cathedral renders in its real materials, chests keep loot); water-edge/shallows builds pulled;
`/cityfind` range widened. And **decay-as-probability completed**: `PlatLot.buildingsDecay()` gives
ordinary buildings the rare-pristine roll schematics already had. All verified by read-back probes; see
the memory notes [[cityworld-overgrowth-done]], [[cityworld-p6-schematics-done]].

**CityWorld generates cities, and they're inhabited.** Terrain, roads with named street signs,
buildings with furnished interiors, parks, roundabouts, farms, civic districts, trees and ground
cover — all verified by reading blocks back out of a real world, deterministically, no exceptions.

**Three jars are stashed in `builds/`** (git-ignored) for comparing progress by hand:
`cityworld-p5-trees-and-streets.jar`, `cityworld-p5-plus-farms-and-civic.jar`, then
`cityworld-p5-mobs-and-loot.jar`. Remember: **new world each time** — existing chunks never
regenerate.

**The cities are inhabited, the chests have things in them, and the sewers run wet** (2026-07).
Villagers with names, animals in the fields, fish in the sea, spawners in the mines and sewers, and
13 loot tables that vanilla rolls on first open. **All confirmed in play, not just by probe** — named
villagers, sewer and barn chests with contents, flowing sewer water. See "Closed: mobs and loot"
below: both were *smaller* than this document predicted, because two of the risks recorded here
rested on unchecked assumptions.

**Two bugs that shipped in the same session are the more valuable record**, both found by the owner
playing rather than by any probe, and both written up above: the **dry sewers** (a verbatim port of a
line whose meaning depended on running in a live world) and the **worldgen deadlock** (a previous
fix's `setLevel` turning a load-bearing null into a hang). Read those two before the next wave.

**Industrial landed too** (2026-07) — factories, warehouses and storage yards, with bunkers under the
factories. Nine of the ladder's ten arms are now live. See "Closed: industrial" below; it was **less
than half** the predicted work, because this document's own estimate had gone stale.

**Outland landed** (2026-07) — `OutlandContext` and its six lots (`GravelMineLot`, `CampgroundLot`,
`WoodframeLot`, `MineEntranceLot`, `GravelworksLot`, `WoodworksLot`) ported and wired into the
ladder's tenth and last arm. A deterministic plan-sweep of 6,561 platmaps confirmed it: the outland
band selects `OutlandContext` (212 platmaps) and all six lot types generate without throwing —
`GravelworksLot` and `WoodworksLot` in bulk, the four singletons (`Campground`, `GravelMine`,
`MineEntrance`, `Woodframe`) at their intended rarity. **Every ladder arm is now live.** It was a
straight mechanical port: all its support (`StructureOnGroundProvider`, `GravelLot`'s hole/pile/
tailings helpers, the `WOODWORKS`/`STONEWORKS` loot) was already in place from earlier waves.

**Nature set-pieces landed** (2026-07) — `NatureContext.populateMap`'s full survey is restored, so
the wild parts of the world now get their landmarks. Eight lot families ported to feed it:
`MountainFlatLot` (parent) with `MountainShackLot`/`MountainTentLot`, the airborne `FlyingSaucerLot`/
`HotairBalloonLot` (over `StructureInAirProvider`, which was already ported), and the three medium
builds `OilPlatformLot`/`OldCastleLot`/`RadioTowerLot`. `BunkerLot` is now planned **as a lot** (not
just via its statics), and `HeightInfo`'s `HeightState` classification finally has consumers: bunkers
buried under midlands/highlands, and one "special" lot at the platmap's highest and lowest inner
points chosen by terrain — oil platforms in deep sea, saucers/balloons overhead, mine entrances in
midlands, radio towers on highlands, a castle on a peak. Added `includeBunkers` to settings, three
`materialProvider` selectors (oil-platform floor/column, castles), and a stubbed 7-arg `destroyWithin`
(since wired — see "Demolition landed" below; castles/decayed radio towers now spawn as ruins). A 25,921-platmap
plan-sweep confirmed all nine set-piece types generate without throwing (rarest: `OldCastleLot`=112,
`FlyingSaucerLot`=134).

**Demolition landed** (2026-07) — `destroyWithin`/`destroyArea` are no longer stubs. The full
`WorldBlocks` demolition machinery (sphere dispersal, debris sprinkle, fire) was already ported;
the gap was purely wiring the generator's three entry points to a `WorldBlocks` bound to the live
decoration level. Done with a **thread-local** `WorldBlocks` on the per-world generator, re-seeded
per chunk from the chunk position — *not* upstream's single shared `decayBlocks`/`Odds`, which would
race and go non-deterministic under the concurrent decoration workers (the same trap `RealBlocks` and
`getConnectionKey` already dodge). `CityWorldChunkGenerator.applyBiomeDecoration` binds it via
`beginDecoration`/`endDecoration` (in a `finally`, so a worker never carries a stale level forward).
Now the ruined styles actually chew holes: castles/radio towers/oil platforms/unfinished buildings
crumble even at default settings (they demolish unconditionally), and `includeDecayedBuildings`/
`includeDecayedRoads` finally bite. **Verified end-to-end**: with `includeDecayedBuildings` forced on,
a 41×41 (1,681-chunk) force-load generated with **0 chunk failures, 90 demolitions on live levels,
zero far-chunk write warnings, zero stacktraces, zero watchdog trips** — the debris radius (≤~10
blocks) stays inside the decorating chunk's writable region, so PORTING.md's top-risk #2 (neighbour
access) doesn't bite here. `includeDecayedBuildings=true` is the owner's "apocalypse server" preset,
so this path matters in play, not just in theory. **Confirmed in play** (2026-07): with the decay
config on (buildings + roads + nature, fires off) the owner walked a fresh world — ruined buildings,
rubbled roads, remote structures and oil rigs all reading right. City 17.

**⚠ Correction (2026-07): top-risk #2 DID bite once schematics decay too, and "≤~10 blocks stays
in-chunk" was the load-bearing assumption that failed.** With `includeSchematics` *and*
`includeDecayedBuildings` both on (a combo the new Customize screen makes one click away), a placed
schematic building being demolished — `ClipboardLot.generateActualBlocks` → `PlatLot.destroyLot` →
`WorldBlocks.destroyWithin` — threw `IllegalStateException: Requested chunk unavailable during world
generation` from `WorldBlocks.disperseLine` → `Block.isEmpty` → `level.getBlockState`, crashing chunk
generation (and then the world's teardown deadlocked, which is what "stuck on Saving world" was).
Schematic footprints are larger and can sit at a chunk edge, so the blast's *read* reached a chunk
outside the `WorldGenRegion`. Fix: `WorldBlocks` now guards every demolition read/drop with
`world.hasChunk(x>>4, z>>4)` and skips what it can't reach — the neighbour decays its own slice, the
same "don't cross the edge" rule `RealBlocks` already relies on. Verified: a 961-chunk force-load with
schematics + decayed buildings + decayed roads all on → **0 failures, 0 unavailable-chunk throws, 0
far-chunk write warnings**. **Found by the owner playing it, not a probe** — the earlier 1,681-chunk
decay test had no schematics on, so it never demolished a `ClipboardLot`. The generalisation holds:
an "it stays in-chunk" assumption is only as good as the widest thing that can be demolished.

**Mines got a full MODERN pass** (2026-07) — a long cosmetic + gameplay arc on the underground, all in
`PlatLot`'s mine methods (the `SupportBlocks`/decoration side) plus `MineEntranceLot`. Landed in order:

- **Density → "rare but big + rambling"**: mine shafts cluster into rare *fields* (a low-frequency
  `mineRegionShape` in `ShapeProvider_Normal.inMineField`, with a mountain bonus), instead of being
  dense everywhere. Mine *entrances* gate on `hasMineShaftBelow` (so they always connect to a real
  shaft) and appear at any land band over a field, common under mountains.
- **Copper-age theme, weathered by depth**: corridors get copper wall torches, cut-copper support
  frames (posts + a full-width copper-grate ceiling vent + a hung chain), and the vanilla oak-fence
  supports recolour to copper bars so nothing wooden clashes. Everything patinas with depth — fresh
  near the surface → exposed → weathered → oxidised in the deepest shafts (`copperWeatherStage`).
- **Deep + worthwhile + risky + abandoned**: `lowestMineSegment` dropped to −48; depth-graded ore
  veins in the walls (`oreForDepth`: coal/iron/copper up top → deepslate gold/redstone/lapis/diamond
  deep → a rare scrap of **ancient debris** at the bottom); gravel fall-in + cave-in rubble that scale
  with depth; glow lichen and mossy-cobble decay thickening downward; cobwebs scaling with depth.
- **Cave-spider nests**: dedicated cave-spider spawners on the corridor centreline in a dense web
  tangle, rare up top and common deep. The spawner is *forced* — `SpawnProvider.setSpawner` got a
  `force` overload that bypasses the `spawnBaddies` roll (~0.048), which was silently skipping the
  spawner ~95% of the time and leaving webs with nothing at their heart.
- **Miners' camp props**: a weighted pool (furnace/blast furnace/smoker/stonecutter/smithing table/
  grindstone/anvil/barrel/crafting table/cauldron/cartography table, three lantern types incl. the new
  copper lantern, chest/decorated pot/campfire/soul campfire/bell, and weighted-up scaffolding +
  ladders) scattered on the ledge *opposite the rail* so it never fouls the track.
- **Vertical lift shafts** at 4-way crossings: a 5×5 cut-copper frame around a hollow 3×3 you can drop
  straight down, a chain cable down the centre, a ladder up one corner, and a copper-grate landing at
  the bottom — carved through the crossing rails so nothing floats. **Reworked 2026-08** — see the
  playtest-polish wave in "Resume here" above; the landing gantry and freestanding car interior described
  here are gone, replaced by hanging signs, in-frame door thresholds, and trapdoor-hatch floors/roofs.
- **Named entrances**: each mine mouth gets a dark-oak gallows headframe with an `OAK_HANGING_SIGN`
  swinging beneath, procedurally named from a 20×20 prefix/noun table ("Sable's Gorge", "Widow's Lode",
  … "Est. 18xx"). Signs write **both faces** so they read front and back.

**⚠ Two `WeatheringCopperBlocks` gotchas worth remembering.** (1) The 1.21.9 "copper age" *is* in
1.21.11, but `COPPER_CHAIN`/`COPPER_BARS`/`COPPER_LANTERN` are declared as `WeatheringCopperBlocks`
*records* (a 4-stage bundle), **not** `public static final Block` fields — so `gen_material.py`'s
field-name scan can't see them and an early grep wrongly concluded they didn't exist. Reach the stages
via accessors (`Blocks.COPPER_CHAIN.exposed()`); the generator now emits those through a new
`EXTRAS_EXPR` table (plain copper Block fields still go in `EXTRAS`). Proof they exist: read them out
of a save's region NBT (`palette` strings). (2) **The two-sided sign crash** — writing the *back* text
via `SignBlockEntity.setText(text, false)` routes through `markUpdated()`, which dereferences the block
entity's `level`; that level is **null during decoration** (the load-bearing rule this port already
follows for `frontText`), so it NPEs and fails the chunk — and the world's teardown then hangs on
"Saving world". Fix: an access-transformer entry widening `backText` (mirroring the existing
`frontText` one), then a direct field write. **Same NPE-on-null-level / deadlock-on-real-level trap as
`frontText`** — any BE mutation during decoration must be a plain field write, never a setter that
notifies the level.

**What's left is breadth, not architecture.** The most valuable next steps:

1. ~~**P6 schematics polish** (rotation/mirroring, foundation dig)~~ **DONE (2026-07)** — rotation,
   mirroring, foundation dig/carve, centring, water-edge + ocean builds, biome surround, NATURE
   placement, and a big bundled-family cleanup all landed in a playtest pass; see "Schematics — the big
   playtest pass" below. **P7 config is done** (2026-07): per-world settings now come from a datapack
   registry (`cityworld:world_settings`), naming/mob lists included, verified end-to-end — see "P7 —
   Config + commands" below and top risk #4.

### ▶▶ Next up (planned 2026-07, after the P7 session) — read this first

A triage of "what's left" found that **most of it is design-gated on one big decision**, plus one
real gap. In priority order:

1. **⭐ The Modern vs Classic world-style split (owner's call, needs a greenlight).** This is the
   organizing decision. Today's `NORMAL` becomes `CLASSIC` (faithful 1.8 look); a new `MODERN` style
   (full modern MC — tall builds, modern blocks/ores/mobs/trees/ice, some vanilla structures) becomes
   the default. **Most of the loose polish below is really a facet of Modern**, so decide this first.
   Full write-up + the open sub-decisions in "Future ideas → Modern vs Classic". Suggested execution
   order once greenlit: (a) rename `NORMAL`→`CLASSIC` (+ its preset/lang), keeping behaviour identical;
   (b) add a `MODERN` `WorldStyle` cloning Classic, wire the `loadProvider` switches + a `world_preset`;
   (c) move per-style knobs onto it — building height (raise the `buildingMaximumY` cap for Modern
   only), tree style, cover/ice, ore distribution; (d) flip the codec default to Modern (or just make
   it the top preset — that's a sub-decision).

2. ~~**⚠ Ores are not placed (real gap, not polish).**~~ **MODERN done, then CLASSIC done (2026-07).**
   MODERN reuses vanilla's own ore distribution: `CityWorldChunkGenerator.placeUndergroundOres` runs
   just the `UNDERGROUND_ORES` decoration step of each chunk's biome on the non-wild chunks (the wild
   chunks already get it via the full `super.applyBiomeDecoration`). So the stone under
   cities/roads/structures mineralises with the exact vanilla veins (incl. deepslate variants), no
   lakes/springs/trees. Verified: city chunks ~342 ore blocks/chunk vs nature ~336.
   **CLASSIC now ported too:** `OreProvider.sprinkleOres` (+ `sprinkleOre`/`growVein`/`placeOre`/
   `placeBlock`) is a faithful port of upstream's vein algorithm, with two port-specific changes. (a)
   The 1.14 ore tables are Y-values in a 0-based world; the floor is now -64, so **primary placement
   shifts down by `worldMinY`** — a 1:1 remap of the old 0..128 column onto the new -64..64 underground
   that lands the deep ores near the new bedrock. The `mirror` (upper-terrain) half is *not* shifted:
   mountain cores sit in surface coordinates, unchanged by the floor drop. (b) 1.14 had no deepslate,
   so `placeBlock` now replaces **either** stone or deepslate, swapping in the ore's deepslate variant
   (`deepVariant`) below the deepslate line — without which the shifted-down veins wouldn't place at all
   (the stratum there isn't stone). `PlatLot.generateOres` gates MODERN off so the two paths never
   stack. **Verified by a place-and-read-back probe** on a fresh CLASSIC world (44 spawn chunks, 0 gen
   errors): coal ~107/chunk spanning y-7..55 in both variants, iron ~82/chunk, the deep ores all
   deepslate variants near bedrock (diamond -62..-50, redstone avg -53, gold/lapis/emerald deep). The
   probe caught nothing wrong with the maths — but a rebase like this is exactly where an off-by-64
   hides, so it was worth reading the blocks back rather than trusting the shift.

3. ~~**Schematic rotation/mirroring** (P6)~~ **DONE (2026-07).** Buildings now take a random quarter-turn
   (and an optional mirror on axes the `.yml` marks flippable). The "fiddly multi-chunk origin maths"
   turned out to be a solved problem in vanilla: `StructureTemplate.getZeroPositionWithTransform(target,
   mirror, rotation)` returns the placement offset that lands the transformed structure's **minimum
   corner** exactly on `target` (pivot left at `ZERO`) — the same pairing `FossilFeature` uses. So
   `Clipboard.pasteChunk` takes a `Rotation`/`Mirror`, and the reservation swaps the footprint's X/Z
   extents for the 90°/270° turns (`footprintChunkX/Z`, `swapsFootprint`) so a non-square building fits
   its reserved grid — the piece upstream skipped (it reserved `chunkX×chunkZ` regardless and would have
   spilled rotated non-square builds into neighbouring lots). Rotation is chosen **once** in
   `PlatMap.placeSpecificClip` (from the platmap's deterministic `Odds`) so every footprint chunk shares
   it; the roundabout-statue single path picks one too. **Verified with a place-and-read-back probe** (as
   this very line advised): a 2×1-chunk building placed in all four rotations — block count identical
   across all four (1558 — nothing clipped), block-box dims swap for 90°/270° and match for 180°, NW
   corner exactly on target every time → PASS.

### ▶▶ Schematics — the big playtest pass (2026-07), everything below landed

A long owner-driven playtest loop turned the schematic system from "places, mostly" into something
that reads right in the world. All committed + deployed; the drop-in folder `README.txt`
(`SchematicLibrary.README`) documents every `.yml` key. In rough order:

- **Foundation dig / air-carve** (`ClipboardLot.shapeFoundation`, was the last open scope item). A
  converted template omits air and carries no ground, so on any non-flat terrain it floated or got
  speared by a hillside. Now, in the decoration pass before the paste, it clears the build's whole
  vertical span (kills terrain poking in) and backfills a stone foundation down to solid ground.
  Verified: 256-chunk force-load, 0 gen failures, 0 floating columns under 28 building-chunks.
- **Centre in footprint.** The footprint is whole chunks (ceil of the size), so a smaller build hugged
  the NW corner. `buildNwX/buildNwZ` shift it by half the slack — deterministic, so every footprint
  chunk agrees and the slices still tile.
- **Placement terrain rules — three tiers** (all in `PlatMap.placeSpecificClip`, checked after
  `isEmptyLots`): normal → `footprintBuildable` (flat, buildable, at street level — keeps builds off
  mountains *and* water, the fix for the 40-block dirt scars and the buildings-in-the-ocean);
  **water-edge** → `footprintAtWaterline` (flat ground at the shore/shallows); **ocean** →
  `footprintDeepWater` (deep open sea). A 2601-platmap sweep confirmed 0 placements on non-buildable
  ground with NATURE still at ~1595.
- **Water-edge builds** (`Clipboard.waterEdge`, auto-detected: most of the footprint's outer ring is
  water — catches watertemple and moated castles). They may sit at the shore and get water pooled
  around them **at sea level** (63, a block under the land) so it reads flush with the ocean, not a
  raised puddle.
- **Ocean builds** (`Ocean: true` in the `.yml`) — rigs/ships/lighthouses. Place only in deep water,
  ride the surface (`surfaceLevel = seaLevel`), and get **no foundation** — `shapeFoundation` fills the
  below-waterline volume with water so the schematic's own legs/hull hold it up. Schematic-driven
  `OilPlatformLot`. Put them in `Nature/`; they self-segregate from land builds by terrain.
- **Biome-correct surround.** `isValidStrataY` was excluding the build's Y-span strata for the *whole*
  footprint chunk, so the strata pass skipped the leftover corners' grass and left a bare dirt apron.
  Made it footprint-aware (`buildNwX/Z`): clear strata only *under* the building, so the surround keeps
  its natural biome surface (grass/sand).
- **NATURE schematics enabled** (`NatureContext.populateMap` had `populateSchematics` commented out).
  Two traps: (1) `populateMap` runs **twice** for a nature platmap (pre-road survey, then the committed
  post-road pass) — placing in the survey let the road grid stamp over half each build and drop a
  duplicate behind it, so it's gated on `PlatMap.roadsPopulated` to place only after roads; (2)
  uncapped, 100 empty wild lots carpet the wilderness, so it's capped at 2 per platmap.
- **Bundled family cleanup** (`index.txt`). One demo build, `midwich` (a school), was listed in all 8
  families at `OddsOfAppearance: 1.0` and carpeted every platmap; several others sat in daft families.
  Re-homed midwich/winchester(pub)/IMCHospital/G45station/chayats-bank/eaglman to sensible families and
  odds, and deleted 17 orphan `.schematic` files left behind (present in resources but not in
  `index.txt`, so dead weight). Resources now balance: 70 entries = 70 files = 70 ymls, all ≤ their
  family footprint cap.
- **⚠ A real crash surfaced here, unrelated to schematics** — see "the RoadLot/BuildingLot cast" below.

The one open cosmetic follow-up: plant-decorate the (now grass) leftover corners of a non-square
footprint. `GroundLevelY` tuning is per-build and owner-driven (sea 63 vs land 64 means water builds
usually want their waterline layer at 63).

### ⚠ A latent upstream crash: RoadLot cast to BuildingLot (the "Saving world" hang)

**Found by the owner playing it** — a mid-game `ClassCastException` crashing chunk generation, which
then wedged teardown on "Saving world". `BuildingLot.getNeighboringBasementCounts`/`...FloorCounts`
cast every "connected" neighbour to `BuildingLot`. The connected-neighbour filter is *key*-based
(`isConnected` compares `connectedkey`), and the port derives a building's key from `worldSeed +
(chunkX<<32 ^ chunkZ)` while roads use a fixed `worldSeed + 101` — which **collide at chunk (0,101)**
(and parks' `+102` at `(0,102)`). So a road next to a building there slips through the filter and the
cast throws. Rare coordinate collision → intermittent. Upstream has the identical unchecked cast (it
relied on the filter); the port's determinism refactor of the key is what created the specific
collision. Fixed defensively with an `instanceof BuildingLot` guard at the cast (a non-building
neighbour contributes 0 floors/basement) — more robust than upstream.

4. **Smaller, orthogonal, lower-value:** loot tables → native 1.21 datapack format (they already work);
   GameTest/unit coverage (the `gameTestServer` run is already wired in `build.gradle`); furnished-Rooms
   polish; the huge-mushroom all-cap cosmetic gap.

Done in the P7 session and safe to build on: the datapack settings + Customize + export + example,
the two playtest bugfixes (schematic-decay crash, schematic filename spaces), command tab-complete,
and a rewritten README.

### ⚠ The single most important thing to know: CityWorld builds in the DECORATION pass

Not in the chunk generator. Upstream's `ChunkGenerator.generateChunkData` only ever shaped *terrain*;
a separate `BlockPopulator` drew the cities afterwards. `RoadLot.generateActualChunk` is **literally
empty**, commented "moved to other chunk generator" — all 1,600-odd lines of road live in
`generateActualBlocks`, which needs a **live level** rather than a raw chunk.

This was discovered the hard way: the planner reported 1,142 road lots while the world showed zero
road blocks. Planning and drawing are different passes.

So the two passes map onto modern worldgen as:

| upstream | port | writes to |
|---|---|---|
| `generateChunkData` → `platmap.generateChunk` | `CityWorldChunkGenerator.fillFromNoise` | `InitialBlocks` (raw `ChunkAccess`) — terrain only |
| `BlockPopulator` → `platmap.generateBlocks` | `CityWorldChunkGenerator.applyBiomeDecoration` | `RealBlocks` (live `WorldGenLevel`) — **the whole city** |

`applyBiomeDecoration` is the modern `BlockPopulator`: it runs at the decoration stage and hands over
a `WorldGenLevel`, which is exactly what `RealBlocks` was built to take. Not calling `super` there is
also what suppresses vanilla's own decoration. **Neighbour access is the live constraint** (top risk
#2): a `WorldGenRegion` only permits writes near the chunk being decorated, which is why
`RealBlocks` refusing to look past its chunk edge matters more now than it did under Bukkit.

### ⚠ Lesson: a Customize picker whose steps miss the default silently edits it

`world.climateWarmth` (default `0.25`) was first wired to the screen's `Chance` widget. Two faults, and
the invisible one is the one to remember.

**Visible:** `Chance`'s labels are *probabilities* — "Never / Rare / Unlikely / Likely / Always" — so a
temperature bias displayed as **"Unlikely"**, which means nothing.

**Invisible, and worse:** `Chance.nearest(0.25)` snaps to the closest step, `UNLIKELY = 0.2`. The screen
does not just *show* the wrong thing, it **hands 0.2 back to `buildResult()`**. Opening the Customize
screen and pressing Done — touching nothing — would have silently changed the setting. The player sees
a plausible label and gets a different world.

**The rule: a picker's step list must contain the setting's own default, exactly.** If it does not, the
widget is a value-editing round-trip masquerading as a display. When adding a knob, either reuse a
scale whose steps already include the default, or give it its own — `WARMTH_CHOICES` and
`FLOOR_CHOICES` are both purpose-built for this reason. `Chance` is for genuine odds only (treasure
chances, spawn rates), never for a value that merely happens to be a `0..1` double.

### ⚠ Lesson: a "simplified" stub silently rewired the whole world

`NatureContext.populateMap` was stubbed to a no-op in wave 2 on the reasoning that its job was to
place nature *set-pieces*, which aren't ported. That reasoning missed its real job, and the result
shipped: **it surveys every chunk and hands the unbuildable ones to nature before anything else is
planned.** Without it,

- nothing is ever marked natural, so `PlatMap.getNaturePercent()` reads **0.00 for every platmap**
  and `getContext`'s ladder grades the entire world as downtown highrise — the other nine bands
  become unreachable (a `HouseLot` could not exist);
- mountains and seas are never excluded, so buildings get planned on them and flatten them;
- the only lots left natural are roads that `validateRoads` reclaims — each one a 16×16 column of
  untouched terrain standing in a flattened downtown. That is what "mountains mid-city" and "random
  columns of stone" actually were.

**How it was found:** not by a probe — by the owner playing it. And the first two diagnoses were
wrong. A data race in `allocateContexts` (real, latent, since fixed) looked like an excellent
suspect, and a probe built to reproduce it *appeared* to, until the probe turned out to be varying
the seed per attempt. Rebuilt to hold the seed fixed and compare concurrent planning against a
sequential reference, it reported **0 differences over 6 runs** — clearing the race and forcing the
search back to the actual cause. Correlating each lot's planned style against real terrain heights is
what exposed it: 625 chunks, `NATURE=0`.

Worth generalising: **stubs are behaviour, not absence.** Before stubbing something out, check what
the callers *read back* from having called it — here, `naturalPlats`, three lines away.

### ⚠ Never let a block entity have a real level during decoration (the deadlock)

**Symptom:** world creation wedged at "Preparing spawn area: 27%" forever. **Found by the owner
playing it**, again — and the fix for it was itself the cause of the previous fix.

An earlier pass found that placing a sign during generation NPE'd, because a block entity reached
through a `WorldGenRegion` over a `ProtoChunk` **has no level** — it is built on demand by
`newBlockEntity` and never told where it lives, and `SignBlockEntity.markUpdated` does
`this.level.sendBlockUpdated(…)`. That pass silenced the NPE with `sign.setLevel(server.getLevel())`.
That looked reasonable, shipped, and armed a deadlock:

```
applyBiomeDecoration                       ← on a chunk-generation worker
 └ setSignText → updateText → markUpdated
    └ setChanged()                          ← no longer a no-op: the BE has a level now
       └ Level.blockEntityChanged → getChunkAt
          └ ServerChunkCache.getChunk → CompletableFuture.join()   ← waits forever
```

A generation worker asking the chunk system for a chunk **synchronously, from inside chunk
generation**. The future needs a worker; the worker is blocked on the future. Every worker parked at
0% CPU, the server thread in `managedBlock`, nothing computing. `BlockEntity.setChanged()` is guarded
by `if (this.level != null)` — *the levelless block entity was already correct*, and giving it a level
is what broke it.

**The fix: don't give it one.** No notification is wanted during worldgen — there are no clients to
update, and the block entity is already held by the chunk (`WorldGenRegion.getBlockEntity` calls
`setBlockEntity` on the one it builds), so it saves without being marked. But every public way into a
sign (`updateText`/`setText` → `setFrontText`) ends at `markUpdated`, so the port writes
`SignBlockEntity.frontText` directly via an **access transformer**
(`src/main/resources/META-INF/accesstransformer.cfg`, wired in `build.gradle` — note adding it forces
a one-off re-run of the NeoForm decompile, which takes minutes). Verified: 124 signs, 124 with text,
0 blank; and the owner's exact hung seed (`-8325793622667797117`, pulled from `level.dat`) now
generates in 2.6s.

**The rules this leaves:**
- **A block entity touched during decoration must never hold a real `Level`.** Anything that
  notifies — `setChanged`, `sendBlockUpdated`, neighbour updates — can re-enter the chunk system from
  a worker and deadlock. Loot and spawners are safe precisely because `setLootTable` and
  `setEntityId` only write fields (see "Closed: mobs and loot").
- **An NPE is a symptom, not a diagnosis.** The null level was load-bearing. Silencing a null without
  asking *why it is null* replaced a loud crash with a silent hang — a far worse bug, and one that
  only showed up under someone else's seed.
- **A hang is not slowness.** `jstack` on the running process named the culprit in one shot after two
  wrong theories. For a client: `tasklist.exe` for the `javaw` pid, then the CurseForge runtime's
  `jstack.exe`. Workers at 0% CPU ⇒ deadlock, not work.

### ⚠ A faithful port of a physics-dependent line is still wrong: the dry sewers

**Found by the owner playing it** — sewer water had gaps. Not a transcription error; `RoadLot` is
verbatim upstream. The platform moved underneath it.

CityWorld fills a sewer channel in two halves: **static** water stubs at the four chunk edges
(physics off, commented *"prevent cross-chunk domino effect"*), and four **single source blocks**
inland placed with `setDoPhysics(true)`, expecting the water to *flow* and fill the ~12 blocks
between. Under Bukkit that worked, because a `BlockPopulator` ran on a live, ticking world: physics
fired immediately and the flow was baked into the chunk.

Decoration writes through a `WorldGenRegion` onto a `ProtoChunk`, and **`ProtoChunk.setBlockState`
never calls `onPlace` and never notifies neighbours** — it writes the section, heightmaps and light,
and stops. `WorldGenRegion.setBlock` only consults the update flags for one post-processing check.
So `UPDATE_ALL` is very nearly inert during generation, and `LiquidBlock.onPlace` — *the thing that
schedules a fluid's first tick* — never runs. Placed water is just a block that sits there.

Measured before the fix: **0 pending fluid ticks**, every water block a source, **zero** flowing, and
the channel between the stubs open air. That is exactly what "gaps" looked like.

**Vanilla hits the same wall and works around it explicitly**: `SpringFeature` and `LakeFeature`
follow their `setBlock` with a hand-written `scheduleTick(pos, fluid, …)` *for this very reason*.
So does `compat/Block.setBlockData` now — one seam, so any future fluid works too, and `RoadLot` is
untouched. After: **0 → 292** pending ticks (4 per sewer chunk = the four `setDoPhysics(true)`
calls), and they fire once chunks tick.

The one remaining difference from upstream: water flows **when the chunk ticks**, not during
generation. **Confirmed in play by the owner — the sewers have flowing water**, so the deferral is
invisible as predicted, and the fallback (fill the channel statically in `RoadLot` and stop depending
on flow) is *not* needed. Worth noting the probe could only ever prove the ticks were scheduled
(0 → 292); that flow actually fills the channel was settled by walking into one.

**Two generalisations worth more than the bug:**
- **`setDoPhysics(true)` had exactly one caller in the whole tree** — this water. A seam with one
  user, silently doing nothing. Grep for lone callers of a compat flag; they are where the
  assumptions hide.
- **The dangerous ports are the faithful ones.** A line that reads identically to upstream and
  compiles clean can still be wrong, because upstream's line depended on *when* and *where* it ran.
  Anything relying on ticks, physics, neighbours or a live world is suspect at decoration time.

**Same bug, second site: dry roundabout channels** (2026-07). **Found by the owner playing it.** A
roundabout's underground WATER pit has four half-pipe channels that should run water down into the
pit. Upstream never wets them from *this* chunk — it wets only the pool and leans on the neighbouring
sewer's flowing water spilling through the edge notches. But the neighbour caps its water at its own
edge (the same "prevent cross-chunk domino" static stubs) and cross-chunk flow never fires during
generation — so the channels read dry. **This is the dry-sewers bug at a different lot.** Fix
(`RoundaboutCenterLot.generateActualBlocks`, WATER pit): the roundabout seeds its own water, exactly
like `RoadLot` — static stubs at the four channel mouths (edge columns → physics auto-suppressed) plus
a flowing source one block inland at (8,1)/(8,14)/(1,8)/(14,8), inside a `setDoPhysics(true)` block so
the `compat/Block.setBlockData` seam schedules each fluid's tick. **Placement at 1/14 not 0/15 is
load-bearing**: `SupportBlocks.getDoPhysics` suppresses physics on edge columns (`onEdgeXZ`), so a
source at 0/15 would silently sit static — the same lone-caller trap.

**Follow-up (same playtest): the mouth step, then channel width.** Took three deploys, each fixing what
the previous one's screenshot exposed — a good example of "confirm fluids by walking them, not by
reasoning about coordinates":
- **Deploy 1** flowed the channels but left a 1-block dry gap at each mouth. That step down
  (`yPitPipes+1`→`yPitPipes`) is upstream-intentional: the sewer feeds in at the higher level and the
  channel floor is one lower. Neither source bridged the lip — the mouth stub sits at the top of the
  step but is static (edge column), and the channel source sits at the bottom and only flows *toward
  centre*, never climbing the step.
- **Deploy 2** added a flowing source at the *top* of the step (`yPitPipes+1`, inland) so it cascades
  down the lip. Fixed the gap, but seeded only a single column while the channel is **2 wide** (x7-8 /
  z7-8), so half the width filled by spill-flow and read misaligned.
- **Deploy 3** widened every seeded block to the full 2-wide channel with `setBlocks` (matching the
  mouth stubs, already 2-wide). **Confirmed perfect in play.**

Final shape: each WATER-pit channel seeds three tiers, all 2-wide — static mouth stub, a top-of-step
flowing source, and a channel-floor flowing source feeding the centre pour. Generalises the first
generalisation: **any lot that expected a fluid to arrive from a neighbour is suspect**, not just the
one that placed it — the neighbour's water stops at the shared edge by design.

### ⚠ Lesson: probe the whole world before shipping, not one feature at a time

A null sign line crashed **chunk generation** — `Component.literal(null)` throws where Bukkit's
`setLine` blanked the line, and `OdonymProvider`'s fossil names fill only line 1 of a `String[4]`.
The chunk failed outright, leaving holes wherever a museum tried to label a fossil.

It was latent in the block seam from the start and only became reachable when `MuseumBuildingLot` —
the only fossil sign in the game — landed. **Every probe in that session targeted one feature at a
time, and none of them placed a museum.** It was caught by one last end-to-end pass over the exact
jar about to be handed over, and that is the only reason it didn't ship.

So: a per-feature probe proves a feature. It does not prove a world. Do a whole-world pass over the
artefact you are actually shipping — the interesting bugs live where two features meet.

### ✔ Closed: all context families (outland landed 2026-07)

The context ladder in `ShapeProvider_Normal.getContext(PlatMap)` is **fully live — all ten arms**: park,
highrise, construction, midrise, lowrise, neighborhood, municipal, farm, industrial, and **outland**.
The outland arm returns `outlandContext` for the `nature 0.70–0.75` band (`getContext`, ~5% of built
bands), so `OutlandContext` and its lots — `GravelMineLot`, `GravelworksLot`, `WoodworksLot`,
`CampgroundLot`, `MineEntranceLot` — generate in normal worlds. (An earlier draft of this section listed
outland as unwired; that was stale — see "Outland landed" in the Resume log above.)

### ✔ Closed: industrial (2026-07)

`IndustrialContext` (55), `IndustrialBuildingLot` (38), `FactoryBuildingLot` (703),
`WarehouseBuildingLot` (99), `StorageLot` (121), `BunkerLot` (1037) and `RoadThroughBunkerLot` (73) —
**2,126 lines, copied verbatim**, `includeIndustrialSectors` back on at upstream's default.

**The "90 compiler fixes" estimate was stale and this section told you not to re-derive it — derive it
anyway.** The real number was 200 before the import transform and **40 after**, and they collapsed
into three small buckets, because the things Factory was said to be blocked on had all quietly
arrived with later waves: `InteriorStyle`, `insetWallNS/WE`, `firstFloorHeight`, `RoofStyle`,
`RoofFeature`, `InsetStyle` were *already there*. What was actually missing:

- **Six `MaterialProvider` lists**, not the two named here: `itemsSelectMaterial_FactoryInsides`,
  `_FactoryTanks`, `_BunkerBuildings`, `_BunkerPlatforms`, `_BunkerBilge`, `_BunkerTanks`.
- **Three settings**: `treasuresInBunkers`, `spawnersInBunkers`, `oddsOfTreasureInBunkers`.
- **Two stub methods**: `StructureOnGroundProvider.generateShed` and
  `StructureInAirProvider.generateSaucer`. Both call sites are `void` and read nothing back — checked,
  because of the `NatureContext.populateMap` lesson — so no-op stubs were safe. (`generateShed` has
  since been ported for real; see "Closed: StructureOnGroundProvider".)

**`IndustrialBuildingLot` was missing from the list above** — the abstract parent of Factory and
Warehouse. `BunkerLot`'s role was also mis-stated: Factory needs only its **static** generators
(`generateRecallBunker`, `generateTankBunker`, `generateBallsyBunker`, `generateQuadBunker`,
`generateGrowingBunker`), not `BunkerLot` as a lot. `BunkerLot` as a *lot* is still unplanned —
that's `NatureContext`'s set-pieces, still outstanding.

**The transform is mechanical and worth reusing** (measured on already-ported lots, which differ from
upstream by 0–22 lines): `org.bukkit.Material` → `compat.Material`, `org.bukkit.block.BlockFace` →
`compat.BlockFace`, `org.bukkit.TreeSpecies` → `compat.WoodSpecies` (+ the type refs),
`ChunkGenerator.BiomeGrid` → `compat.BiomeGrid`, `Bisected.Half` →
`properties.Half`, `Stairs.Shape.X` → `StairsShape.X`. That is the whole port for a lot file.

**Verified by probing planning *and* drawing** (they are different passes — that is the 1,142-road-lots
lesson): 2 of 25 platmaps chose `IndustrialContext`; 77 `FactoryBuildingLot`, 26
`WarehouseBuildingLot`, 6 `StorageLot` planned; and in the world, **41 `chests/warehouse` and 13
`chests/bunker`** — both previously unreachable — plus a **blaze spawner**, i.e.
`itemsEntities_Bunker` reached for the first time. 625 chunks, 8s, no exceptions. Those bunker chests
and spawners are factories building bunkers beneath themselves via `generateTreat`/`generateTrick`,
which is exactly what the three new settings gate.

### P5: what's deliberately not done

Trees, ground cover, street names, statues, fossils, **mobs and loot** are ported.

Also stubbed, documented at its site: `StructureInAirProvider` (207 — balloons, blimps, saucers).

### ✔ Closed: StructureOnGroundProvider (2026-07) — and the houses were empty

Ported whole (1158 lines, copied verbatim), plus **nine** `MaterialProvider` lists
(`_HouseWalls/_HouseFloors/_HouseCeilings/_HouseRoofs`, `_ShackWalls/_ShackRoofs`,
`_ShedWalls/_ShedRoofs`, `_WaterTowers`) and one setting (`includeFires`). 26 compiler errors, all of
them those ten symbols. `org.bukkit.DyeColor` → `net.minecraft.world.item.DyeColor` joins the import
transform; no shim was needed because `Support/Colors` already used the vanilla enum.

**This was reordered ahead of outland, and the reason matters more than the port.** The plan had
outland next. Surveying it first showed two things that changed the order:

- **`HouseLot:56` keyed off `generateHouse`, which the stub returned `0` from** — so *every*
  `HouseLot` was a vacant plot. `NeighborhoodContext` is the most common civilized context (7 of 25
  platmaps in a sample) and the planner made 146 `HouseLot`s per 2,500. A large, populated-looking
  fraction of the world was bare ground, and the stub's own doc-comment described this as correct
  behaviour ("lays out its plots and leaves them vacant") rather than as a hole.
- **`CampgroundLot`'s entire body is `generateCampground(…)`**. Porting outland first would have
  shipped campgrounds that compile, plan, draw — and are bare terrain.

**Verified by asking the planner which chunks it made houses on, then measuring those exact chunks**:
27 of 27 sampled `HouseLot`s now carry ~552 blocks above street level; **0 vacant**. The first attempt
at this probe was worthless and worth recording as a method note — it counted "house tells" (doors,
stairs, bookshelves, glass panes) across the whole world, which offices and libraries also place, and
it flagged the *absence* of beds as suspicious when `generateHouse` carries upstream's own
`// TODO add bed`. **A probe that cannot distinguish the feature from its neighbours proves nothing.**

Still stubbed here on purpose, both `void` with nothing read back:
`StructureInAirProvider.generateSaucer` (bunkers have no saucer parked in them).

### ✔ Closed: mobs and loot (2026-07)

Both landed, and both were **smaller than this document estimated** — in each case because a risk
recorded here turned out to rest on an assumption nobody had checked. Worth reading before trusting
the other estimates.

- **Top risk #1 (`generator.getWorld()` does not exist) was never a real problem.** `SpawnProvider`
  was the one caller that supposedly needed a whole `World`, and it doesn't: Bukkit's `Location`
  carried its world, and so does `compat/Location`. Upstream had the level in its hand — `at` — at
  the moment it called `getWorld()`. The port reads `blocks.getBlockLocation(…).getLevel()` and the
  risk evaporates. It is struck from the list below.
- **The `BiomeGrid` problem is real, unfixable here, and doesn't matter.** There is no `setBiome` on
  `LevelAccessor`, `ChunkAccess` or `LevelChunk`; section biome containers are `PalettedContainerRO`
  (read-only) and `BIOMES` settles five chunk-statuses before `FEATURES`. Upstream used it for
  exactly two entries — wolf→`FOREST`, ocelot→`JUNGLE` — as cosmetic tidying before a spawn. Dropped
  and documented in `SpawnProvider`. Directly-placed mobs ignore natural spawn rules, so nothing
  depends on it. If it is ever wanted, it belongs to the `BiomeSource`.
- **The loot tables needed almost no migration.** The estimate here was "number-provider objects,
  `enchant_randomly` options, `pack_format` bump". Checked against the codecs instead of assumed:
  `NumberProviders.CODEC` is `Codec.withAlternative(TYPED_CODEC, UniformGenerator.CODEC)`, so bare
  `{"min":…,"max":…}` still reads as uniform; `enchant_randomly`'s `options` is an
  `optionalFieldOf`; and the top-level `type` is a `lenientOptionalFieldOf`. The 13 files needed
  **no content edits at all** — only the `loot_tables` → `loot_table` directory rename (the
  registry key is `loot_table`), and a `"type": "minecraft:chest"` added for explicitness. All 205
  item ids they name still exist in 1.21.11.
- **A mod jar is a datapack**, so upstream's extract-into-`<world>/datapacks/`-then-`reloadData()`
  machinery is gone; the tables just sit in `data/cityworld/loot_table/chests/`. That retired
  `saveLoots()` (already empty in both upstream implementations) and the `worldPrefix` argument
  (passed everywhere, read by neither — it keyed per-world tables, and the port has no per-world
  anything).
- **Only the loot-table implementation is ported**, not `LootProvider_Normal`. It was upstream's
  default (`useMinecraftLootTables = true`) and the imperative path would need a dozen
  `itemsRandomMaterials_*Chests` lists rebuilt to say what vanilla says better.

Two modern gotchas the code comments carry, worth knowing before touching this again:

- **`EntityType.spawn(...)` is unusable at decoration** — every overload demands a concrete
  `ServerLevel` and would add the mob to the live level, bypassing the region. Vanilla's own worldgen
  never calls it. The idiom (`OceanMonumentPieces`, `SwampHutPiece`, `MineshaftPieces`) is
  `create(level.getLevel(), reason)` → `snapTo` → `finalizeSpawn(region, …)` →
  `region.addFreshEntityWithPassengers(…)`: `getLevel()` only to *construct*, the accessor to place.
- **`WorldGenRegion.addFreshEntity` does not bounds-check like `setBlock` does.** It never consults
  `ensureCanWrite`; it resolves the chunk directly, and one outside the region's cache throws
  `ReportedException` — a server crash, not a declined write. Upstream's `insideXYZ`/`clampXZ` guards
  are load-bearing now, not politeness.
- **Use `EventHooks.finalizeMobSpawn`, not `Mob.finalizeSpawn`** — NeoForge marks the latter
  `@ApiStatus.OverrideOnly`. The hook fires `FinalizeSpawnEvent` so other mods get a say; a cancelled
  spawn needs no handling on our side, as `WorldGenRegion.addFreshEntity` drops marked mobs.
- **Chests need no `setLevel` guard**, unlike signs: `setLootTable` is a plain field write that never
  notifies its level. Spawners likewise — `SpawnerBlockEntity.setEntityId` passes its `@Nullable`
  level straight through and the trailing `setChanged()` guards on it.

**Verified by generating 625 chunks and reading them back** (`PopulationProbe`, since deleted), over
three seeds: 60–88 mobs across 15–20 kinds, 27–42 spawners across 7–8 kinds, 443–485 chests of which
**every single one carried a loot table**, villagers with names ("Hazel Simmons", "Christine
Johnson", "Curtis Nichols"), zero exceptions.

**And separately: all 13 tables resolved and rolled 20× each, every one yielding items** — including
the seven whose lots aren't ported, so they're known-good ahead of time. This was worth doing on its
own: a chest tagged with a table that doesn't parse is exactly as empty as one with no table at all,
and `setLootTable` only stores a key, so counting tagged chests proves nothing about the data. The
first attempt at this probe *itself* crashed on `Missing registry: minecraft:loot_table` — loot
tables are **not** in `level.registryAccess()`, they are a reloadable datapack registry reached via
`server.reloadableRegistries().getLootTable(key)`.

**Confirmed in play by the owner (2026-07): sewer and barn chests have contents, and villagers have
names.** That closes the gap the probe could not: it read chests *in memory during generation*, which
proves the table was attached but says nothing about the save/load round trip a player actually
meets. Barn chests are the nicer confirmation — `FARMWORKS` is a coin-flip inside a coin-flip
(`BarnLot.placeChest`) and never once turned up in a probe sample.

`BUNKER`, `WAREHOUSE` and `itemsEntities_Bunker` came alive with the industrial family — measured in
a world: 13 bunker chests, 41 warehouse chests, and a blaze spawner. `STORAGE_SHED` became reachable
with `StructureOnGroundProvider`. **`WOODWORKS(_OUTPUT)` / `STONEWORKS(_OUTPUT)` are reachable too**
(corrected 2026-08 — the outland lots ARE ported: `WoodworksLot` + `GravelworksLot`, wired into
`OutlandContext`). Probe-verified in a city world: 506 woodworks / 407 gravelworks lots, and across 20
sampled lots each, woodworks yielded 10 chests + crafting tables + furnaces and gravelworks 4 shed
chests. `RANDOM` has no caller outside the Astral styles.

Both former items here are now **DONE** (corrected 2026-08 — they were stale):
- ~~`NatureContext.populateMap` lacks its set-pieces~~ **DONE** — `populateMap` is implemented and, via
  the ported `HeightInfo` height survey, seeds bunkers (+ entrances), the APOCALYPSE vault, and the
  height-special lots (oil platforms, radio towers, flying saucers, hot-air balloons, mine entrances,
  castle). Confirmed by `/cityfind lot <kind>` locating each.
- ~~schematic-backed roundabout centre~~ **DONE** — `RoadContext.createRoundaboutStatueLot` pulls a
  single-chunk `ROUNDABOUT` schematic (a statue) and places it as a `ClipboardLot` (with a random
  rotation), falling back to the generated `RoundaboutCenterLot` only when none is available.
  `PlatMap.placeSpecificClip` is fully implemented (rotation + opt-in per-schematic mirror).

### ✔ Closed: the "sea level might be 64" scare was a stale comment (2026-07)

An earlier pass flagged that upstream's commented-out reference line in `initializeWorldInfo` —

> `seabed = 35 deepsea = 50 sea = 64 sidewalk = 65 tree = 110 evergreen = 156 snow = 202 top = 249`

— only reproduces at `seaLevel = 64`, while we pass 63, and worried this undercut terrain parity.
**It doesn't. That comment cannot be evidence about 1.14, because it references `sidewalkLevel`,
which is not a field on `CityWorldGenerator` and has not been one for years** — in the 1.14 source
it is a *local* in `PlatLot.getSidewalkLevel()` (`streetLevel + 1` inside a city). The commented line
would not even compile against the code it sits in. It is a fossil from an older CityWorld with
different formulas, which is also why its `deepsea = 50` matches no version of the maths. Two of its
numbers agreeing with a `seaLevel = 64` reading is a property of that dead version, not of 1.14.

**So 63 is right**, and it is what both 1.14 Bukkit and modern Minecraft use. The lesson is narrower
and worth keeping: *don't infer behaviour from upstream's commented-out code* — check whether it
still type-checks against the tree it lives in first. Terrain parity was independently confirmed by
eye anyway (above).

### Sea level: what the number means to vanilla vs to CityWorld

Related, and a real difference that has to be translated rather than "fixed":

- **CityWorld** fills water *through* its sea level, inclusive (`for (y = subsurfaceY + 1; y <= coverY; y++)`,
  `coverY = seaLevel`). With `seaLevel = 63` the topmost water block is **63** and the surface plane
  is **64.0**. Its beaches sit flush with that waterline (sand at 63, dry) — which is exactly what
  makes them read as beaches, so this is intentional and must not be "corrected".
- **Vanilla** means the opposite by the same word: `Aquifer.FluidStatus.at(y)` gives fluid only where
  `y < fluidLevel`, so sea level is *the first Y that is not water* — the top water block is
  `seaLevel - 1`.

The two conventions differ by one, so `CityWorldChunkGenerator.getSeaLevel()` returns
`UPSTREAM_SEA_LEVEL + 1` (64). Reporting 63 told vanilla our oceans were a block deeper than they
are. Found by standing on a beach and reading F3: player at Y=64, water at 63.

### Verified by reading blocks back out of a generated world (2026-07)

A `ServerStartedEvent` probe (since deleted) generated a real world and read it back:

- **Layout**: `minY=-64 maxY=319`, generator is ours. Bedrock at **-64**, and y=0 is *stone, not
  bedrock* — i.e. the old 1.14 floor is gone.
- **Deepslate blend**: 100% deepslate at y=-8 ramping smoothly to 100% stone at y=0, mixed on all 7
  rows between. Ragged like vanilla, not a flat seam.
- **Real terrain**: surface varies **64..211** across a ±512 grid; sample columns show continuous
  strata from bedrock through deepslate to stone to a grass surface at y=129/65/123, with scattered
  air pockets that are caves (5–29 per column, no long runs — so no void gaps).
- **Seas and beaches run**: ~52 of 289 sampled columns are water-topped, and 8 are sand — so the
  sea/beach/fluid branches of `preGenerateChunk` genuinely execute, not just the mountain branch.
- **`getBaseHeight` agrees with generated terrain on 288/289.** The one outlier is a surface cave,
  which `getBaseColumn` deliberately does not model.

**And confirmed by eye**: the project owner played a generated world and recognised it — "mountains,
flat areas with beaches and lots of caves — looks just like the old CityWorld terrain I remember".
That is the payoff of vendoring Bukkit's noise rather than approximating it with vanilla's, and it is
evidence no probe can produce. It does **not** settle the sea-level question below: a uniform
one-block shift is invisible to the eye.

**Confirmed again once the cities landed** (after the `NatureContext` fix): "bridges, tunnels,
mountains, buildings, roundabouts — it all feels right, like old CityWorld". Worth noting what that
covers that nothing here tested: **bridges and tunnels**. Several hundred lines of `RoadLot` — the
polarity search in `PlatMap.isBridgeTowards` that decides a crossing is worth building, then the
bridge caps, railings and tunnel linings — and no probe ever looked for them. They work.

**A bug this caught:** `getBaseHeight` first returned the *terrain* height, which disagreed with the
world on **63 of 289** columns — every sea column, because `WORLD_SURFACE` counts water as the
surface while `OCEAN_FLOOR` doesn't. Vanilla uses it to place spawn, so it would have dropped players
under the sea. Both it and `getBaseColumn` now model the fluid fill, and `getBaseHeight` is derived
*from* `getBaseColumn` via the heightmap's own predicate, exactly as vanilla does, so the two cannot
drift apart again.

### And earlier, driving the provider directly (seed 12345, `256`/`63`)

- **The datums derive correctly**: `height=256 seaLevel=63 streetLevel=64 landRange=186 seaRange=28`,
  `deepsea=54 tree=109 evergreen=155 snow=201`. `streetLevel = seaLevel + 1` as predicted.
- **Terrain varies and stays in range**: over a 2000×2000 sample, `minY=47 maxY=218` (bounds are
  `3..253`).
- **Deterministic** — required, since the modern pipeline generates chunks on many threads: repeated
  calls agree, and a *fresh generator on the same seed* agrees. A different seed moves **1222 of
  1521** sampled columns, so the seed really is plumbed through (the rest are flat areas clamped to
  sea/street level).
- **The cached-Ys path agrees with the provider** column-for-column, and `TraditionalCachedYs`
  classifies chunk (0,0) as `BUILDING` (it is flat at exactly `streetLevel`).
- **Caves carve**: `notACave` is false for ~4.6% of sampled blocks — so the strata loop's cave branch
  is live, not a no-op.

(The write path — `preGenerateChunk` → `generateStratas` → `chunk.setBlock` — was unexercised at that
point; wiring `fillFromNoise` is what proved it, above.)

### How wave 1 was cut (so wave 2 can be cut the same way)

The measured closure from `ShapeProvider` is **250 files / ~29k lines** — the earlier "~843 lines"
estimate counted only `ShapeProvider` + `_Normal` themselves and missed that their dependencies pull
the whole cycle (it also missed `AbstractYs`, `Point`, and the ~20 contexts). **There is no
terrain-only slice**; what makes it tractable is that the cycle's edges are thin, so wave 1 ported
the terrain spine for real and stubbed the city-planning side:

| ported for real | stubbed (wave 2) |
|---|---|
| `compat/noise/*` (5 classes, vendored verbatim) | `Plats/PlatLot` — only `style`/`blockYs`/`isValidStrataY`/`getChunkBiome`/`generate*` |
| `Plugins/ShapeProvider` + `_Normal` (terrain maths, strata, caves/mines noise) | `Support/PlatMap` — no lot grid |
| `Support/AbstractYs`, `AbstractCachedYs`, `TraditionalCachedYs`, `Point` | `Context/DataContext`, `NatureContext`, `RoadContext` |
| `CityWorldGenerator` (now the real per-world context) | `CityWorldSettings` — only the flags the shaper branches on, at upstream defaults |
| `OreProvider`'s strata palette | `OreProvider`'s ore *placement*; the other 8 `ShapeProvider` variants |

Two deferrals worth knowing about, both documented at their sites:
- **`ShapeProvider_Normal.getContext(PlatMap)`** — the ten-way nature-percent ladder that decides
  whether a platmap becomes downtown or farmland. Thresholds are recorded verbatim in its javadoc;
  it returns `natureContext` until the contexts land. This is *why* wave-1 worlds have terrain but
  no cities.
- **`loadProvider`** — all 10 style arms currently construct `_Normal` rather than failing.

**Verify behaviour, don't just compile.** Every wave so far was proven with a temporary
`ServerStartedEvent` probe (Gradle can't pipe stdin to the server console). It has caught real bugs
the compiler couldn't. Delete the probe before committing.

---

Living checklist for porting CityWorld from a Spigot 1.14 plugin to a modern **NeoForge** mod.

This repo is a fork of the original CityWorld; the NeoForge port is being built **in place at the
repo root**. The original Bukkit 1.14 project was removed from the working tree but remains the
**reference implementation**, recoverable from git history (e.g. `git show HEAD~1:src/me/...`) and
the upstream fork. Loot tables and schematics will be pulled back from history and converted at
Phases 5–6.

## Target

| | |
|---|---|
| Minecraft | 1.21.11 |
| Loader | NeoForge 21.11.42 |
| Java | 21 |
| Build | Gradle + ModDevGradle (`net.neoforged.moddev`) |

## Decisions locked in

- **Delivery: both** a custom **dimension** (`cityworld:city`, entered via `/cityworld`) *and* a
  **world preset** (whole-world generation at creation). Both sit on one shared `ChunkGenerator`.
- **World layout: modernize now** — full `-64..319` height, deepslate strata, modern cave carvers
  (not a 1:1 copy of the 1.14 `0..255` layout). **Settled 2026-07 — "extend down, keep the shape":**
  the world runs `-64..319`, but **terrain still scales against a 256 ceiling**. These are two
  different numbers, and upstream conflated them in `world.getMaxHeight()`. `landRange` (which sets
  mountain amplitude) is derived from that ceiling, so feeding the shaper 384 would not make the
  world taller — it would make *mountains* half again as tall (peaks ~345, clipping the 319 ceiling)
  and discard the shape the noise vendoring exists to preserve. So modernization goes **downward**:
  64 blocks of new underground, deepslate below y=0, sky/building headroom to 319. Sea level is 63
  in both 1.14 and modern Minecraft, so the surface band already lines up.
- **Package tree preserved**: keep `me.daddychurchill.CityWorld.*` across all ported files to
  minimize churn and keep attribution. Gradle `mod_group_id = me.daddychurchill.cityworld`.

## Why this is a big port (vs. MobHealth)

MobHealth was event-driven (hook damage → draw a bar). CityWorld is a **world generator**, and
Bukkit's imperative `ChunkGenerator.generateChunkData()` + `BlockPopulator` model does not exist in
modern Minecraft. Modern worldgen is a **codec-registered `ChunkGenerator`** running in a **staged,
multithreaded** pipeline with **restricted neighbor access**, using `BlockState` (not Bukkit
`Material`) and a `-64..319` world.

## ⚠ There is no "terrain-only" slice (measured, 2026-07)

The original plan assumed we could port the terrain shaper first and add cities later. **We can't.**
Following *only* explicit imports, the transitive closure is **identical (316 files / ~39,780 lines)**
from every one of these seeds:

- `Plugins/ShapeProvider_Normal` (the terrain shaper)
- `Plugins/ShapeProvider` (the abstract base)
- `Support/PlatMap`

The brain is one mutually-recursive cycle — `ShapeProvider ↔ PlatMap ↔ PlatLot ↔ Context ↔ Plugins
↔ Rooms ↔ Clipboard` — so touching any of it pulls in essentially the whole codebase. `ShapeProvider`
also references `RealBlocks` in its method signatures, so the **decoration-side block seam is a hard
prerequisite**, not a P5 concern.

**Revised strategy:** port the brain as a scripted **mass transform in waves** (as was done for
`AbstractBlocks`: rewrite imports/types mechanically, then fix residuals against the compiler),
backed by a **shim layer** for the remaining Bukkit surface. Not incremental feature-by-feature.

### Remaining Bukkit coupling (whole tree, by import count)

| Surface | Uses | Plan |
|---|---:|---|
| `Material` | 150 | ✅ done (`compat/Material`, all 557 constants) |
| `block.BlockFace` | 82 | ✅ done (`compat/BlockFace`) |
| `ChunkGenerator.BiomeGrid` + `block.Biome` | 56 uses, but only **12 files** | ✅ **shimmed** (`compat/Biome`, `compat/BiomeGrid`). The whole tree names only **12 biome constants**, and `BiomeGrid`'s entire used surface is `setBiome(x, z, biome)`. **4 of the 12 no longer exist** — the 1.18 rework deleted every `*_HILLS` variant plus `SNOWY_MOUNTAINS` — so they remap to the nearest survivor (`BIRCH_FOREST`, `TAIGA`, `DESERT`, `SNOWY_SLOPES`); costs colour/mob flavour, not terrain. The real change (CityWorld pushes biomes per column, modern gen pulls via `BiomeSource`) is **DONE** (2026-07/08): custom `cityworld:climate`/`cityworld:terrain` biome sources pull the same seed-deterministic terrain height and classify it, replacing the discarded push — see the biome entries near the end. |
| `util.noise.*` (`NoiseGenerator`, `SimplexNoiseGenerator`, `SimplexOctaveGenerator`) | 25 | ✅ **done** — vendored verbatim into `compat/noise` (GPL-3 permits it; see licence section), preserving CityWorld's exact terrain shape. 5 classes: the 3 above plus `PerlinNoiseGenerator` and `OctaveGenerator` (their base classes). Only change: the `org.bukkit.World` convenience ctors are dropped. `NoiseGenerator.floor` is just `Mth.floor`, but it comes along with the vendored base anyway. |
| `block.data.*` (`Bisected.Half`, `Slab.Type`, `Stairs`, `Rail.Shape`, `Bed`, `Door`, `Leaves`, `Snow`, `Chest`, …) | ~45 | ✅ done — **no shims needed**: each maps onto a vanilla property enum (`Half`, `SlabType`, `StairsShape`, `RailShape`, `BedPart`, `DoorHingeSide`, `ChestType`, …), and the `instanceof` chains became `hasProperty` guards in `SupportBlocks`. |
| `World`, `Chunk`, `Location`, `Bukkit`, `Environment` | ~30 | Decoration-side → `WorldGenLevel`/`ServerLevel`. |
| `entity.*` (`EntityType`, `Entity`, `Player`, `Item`) | ~15 | → modern `EntityType` (P5). |
| `configuration.*` | ~10 | → `ModConfigSpec` (P7). |
| `command.*`, `plugin.*`, `event.*` | ~15 | → Brigadier / drop plugin lifecycle (P7). |
| misc (`DyeColor`, `Axis`, `NamespacedKey`, `TreeType`, `ItemStack`, `Inventory`, `Sign`, `CreatureSpawner`, `MushroomBlockTexture`) | ~12 | Small shims, as encountered. `DyeColor` and `Axis` need none (vanilla has both); `Sign` and `Location` are done. |

## The key seam (why it's tractable)

The original author already funneled all block writing through one family:
`AbstractBlocks → InitialBlocks/RealBlocks/SupportBlocks`. Reimplementing that single layer against
modern `ChunkAccess`/`BlockState` isolates most Bukkit coupling from the ~300 algorithm files.

Coupling inventory (from the 1.14 source):
- `org.bukkit.Material` used in **150 files**, **557** `Material.X` references → needs a
  name → `BlockState` mapping table.
- `org.bukkit` touched in **199 files** (blocks, `BlockFace`, biomes, entities).
- WorldEdit coupling in only **3 files** (`PasteProvider`/`Clipboard`).

## Phases

- [x] **P0 — Scaffold.** ModDevGradle project at repo root, `@Mod` entrypoint (`CityWorldMod`),
      builds empty (`cityworld-<version>.jar`), `runClient`/`runServer` available. **Done.**
- [x] **P1 — Block seam. Done** (bar the mass import rewrite, which happens per-file as the brain is
      ported). `AbstractBlocks`/`InitialBlocks` (generation side, on `ChunkAccess`) and
      `SupportBlocks`/`RealBlocks`/`RelativeBlocks`/`WorldBlocks` (decoration side, on
      `LevelAccessor`) all reimplemented on `BlockState`; `BlockFace` → `Direction`; oriented
      placement (stairs, doors, facing, waterlogging) verified in a live world. **This unblocks
      `ShapeProvider`, and with it the whole generation brain.**
    - [x] Compat foundation compiling: `compat/BlockFace` (enum mirroring Bukkit values +
          `toDirection`/`getOppositeFace`) and `compat/Material` (interned `BlockState` wrapper +
          orientation helpers `withFacing`/`withFaces`/`asSlab`/`asDoorHalf` + id resolver +
          representative constant set). Strategy: `Material` is a value-vocabulary (never
          switched-on across the source), so it becomes interned wrappers, not an enum.
    - [x] Port `Support/Odds` (Material/BlockFace → shims; Vector → `Vec3`; TreeSpecies →
          `compat/WoodSpecies`).
    - [x] **Generation-side seam** compiling: `AbstractBlocks` (768 lines, surgically transformed —
          all `final` convenience methods intact), `InitialBlocks` (on `ChunkAccess`/`ProtoChunk`,
          world-coord mapping + heightmap-auto-update), `Factories/MaterialFactory`, and a minimal
          `CityWorldGenerator` skeleton exposing only what the block layer needs (grows in P3).
    - [x] **Decoration-side seam — done.** Was a **hard prerequisite for `ShapeProvider`** (its
          signatures take `RealBlocks`), not a P5 concern as first assumed. Binds to `LevelAccessor`
          (live world) rather than `ChunkAccess`.
        - [x] `compat/Block` — shim for Bukkit's live positioned block reference, pairing a
              `LevelAccessor` + `BlockPos`. This is the single primitive the whole decoration layer
              rests on (`SupportBlocks.getActualBlock(x,y,z)` is its *only* abstract method).
              Key mappings: Bukkit `BlockData` ≡ modern `BlockState`; "apply physics" ≡ update
              flags (`UPDATE_ALL` vs `UPDATE_CLIENTS`).
        - [x] **`SupportBlocks` (971) — done, and verified in a live world.** All 77 original
              methods ported. The Bukkit `instanceof` chains (`Directional`, `Bisected`, `Levelled`,
              `Ageable`, `Snow`, `Rail`, `Chest`, …) became `hasProperty` guards — that is what those
              interfaces were really testing — via one helper, `with(state, property, value)`, which
              leaves the state alone when the property is absent, exactly as the old `instanceof`
              fell through. The read-modify-write idiom (`setType` → `getBlockData` → mutate →
              `setBlockData`) collapsed into deriving the state first and writing **once**.
              Notes worth keeping:
            - `withScaledLevel` looks its property up **by name** (`age`/`level`/`layers`), because
              there is no single `AGE` property to reference — vanilla declares `AGE_1 … AGE_25`, and
              `LEVEL` alongside `LEVEL_CAULDRON`, each with its own range.
            - Signs: a block entity reached through a `WorldGenRegion` over a `ProtoChunk` **has no
              level**, and `SignBlockEntity.updateText` → `markUpdated` dereferences it. `setSignText`
              hands it one first; without that, placing a sign during generation NPEs.
            - `setCauldron` no longer fills the cauldron — the 1.13 flattening split levelled
              `CAULDRON` into `cauldron` + `water_cauldron`, and only the latter has a level. Left
              for P5, when the callers land.
            - Upstream's `setDoorBlock`/`setBedBlock` took a `doPhysics` flag **they never read**
              (both ended `setBlockData(data, getDoPhysics(x, z))`), so the `true` at those call
              sites never did anything. Parameter dropped; behaviour unchanged.
            - `Material.hasFaces()` (Bukkit's `MultipleFacing`) **excludes walls**: 1.16 moved them
              off boolean faces onto a `WallSide` enum, so they take the bulk-placement branch of
              `setWalls`/`fillBlocks`. Revisit at P5 if wall connections look wrong.
        - [x] Supporting work that fell out of it: `compat/Location`; `Material.isOccluding()`
              (→ `BlockState.canOcclude()`), `Material.hasFaces()`; ported `Support/Colors` (491,
              a pure leaf — vanilla has its own `DyeColor`, so it was a two-import swap); stubbed
              `Context/DataContext` (`torchMat`), `Plugins/LootProvider`/`LootLocation` + `Provider`;
              added `CityWorldGenerator.reportFormatted`. `NoiseGenerator.floor` → `Mth.floor`.
        - [x] **`RealBlocks` (41), `RelativeBlocks` (34), `WorldBlocks` (202) — done.** Each exists
              to define `getActualBlock`; all three verified in a live world (origin arithmetic incl.
              negative chunk coords, edge-crossing, writes landing at the right position).
              The original took `world` from `generator.getWorld()`; the port passes a
              `LevelAccessor` in at construction instead, because a modern `ChunkGenerator` is shared
              and immutable and cannot hold a per-world reference (top risk #1). So `RealBlocks` now
              takes `(generator, LevelAccessor, ChunkPos)` in place of a Bukkit `Chunk`, and
              `WorldBlocks` takes the level too; `RelativeBlocks` borrows both origin and level from
              the section it is relative to, so its signature is unchanged.
              The `RealBlocks`/`RelativeBlocks` split matters more now than it did under Bukkit:
              `RealBlocks` refuses to look past the chunk edge (returns false), `RelativeBlocks`
              crosses freely — and the modern pipeline restricts neighbour access during generation.
        - [x] **`CornerBlocks` (1222) — done**, two import swaps. Worth correcting the record: it is
              **not** a `SupportBlocks` subclass, it is a standalone corner-style table that takes an
              `AbstractBlocks` as a parameter and only calls `setBlock`/`setBlocks`/`setDoor` on it.
              A pure leaf.
    - [ ] Mass import rewrite across ported files: `org.bukkit.Material` →
          `me.daddychurchill.CityWorld.compat.Material`, `org.bukkit.block.BlockFace` → `compat.BlockFace`
          (done per-file as each is ported).
- [x] **P2 — Material mapping. Done.** All **557** referenced `Material.X` constants are mapped and
      compiling, generated by `scripts/gen_material.py` (self-bootstrapping: pulls the Bukkit source
      from git history and the `Blocks`/`Items` field lists from the NeoForm sources jar, so it
      re-runs from a clean machine). Breakdown:
    - **427** map 1:1 onto a modern `Blocks.X`.
    - **14** legacy/renamed hand-mapped in the generator's `LEGACY` table (e.g. `GRASS` →
      `SHORT_GRASS`, `GRASS_PATH` → `DIRT_PATH`, `QUARTZ_ORE` → `NETHER_QUARTZ_ORE`,
      `ENCHANTMENT_TABLE` → `ENCHANTING_TABLE`; most survive only in commented-out code).
    - **116** are **item-only** (loot/chest contents) — Bukkit's `Material` spanned blocks *and*
      items, so `Material` now carries an optional `Item` and `isBlock()`/`getBlockState()` return
      null for these. Proper item handling lands with loot in P5.
    - The constant block is **generated — do not hand-edit**; change the generator and re-run.
    - Note: modern blocks the 1.14 vocabulary never knew (deepslate, tuff, deepslate ores) are
      deliberately absent; P4 adds them as it needs them (or use `Material.of("deepslate")`).
- [x] **P1.5 — The brain, wave 1: the terrain spine. Done, runtime-verified.**
      `Plugins/ShapeProvider` + `ShapeProvider_Normal` ported and producing real, deterministic
      CityWorld heights; Bukkit's noise stack vendored verbatim into `compat/noise`; `compat/Biome`
      + `BiomeGrid` shimmed; the `Ys` family (`AbstractYs`, `AbstractCachedYs`,
      `TraditionalCachedYs`, `Point`) ported; `CityWorldGenerator` grown from a skeleton into the
      real per-world context. The city-planning side (`PlatMap`, `PlatLot`, the contexts) is stubbed
      at thin edges — see "How wave 1 was cut" above. **Terrain heights are real; nothing writes
      them into a chunk yet.**
- [ ] **P3 — Custom `ChunkGenerator` + registration (vertical slice).** Codec-registered
      `CityWorldChunkGenerator` driving `PlatMap` via `fillFromNoise`; `buildSurface`,
      `getBaseHeight`/`getBaseColumn`; custom `BiomeSource`. Register the dimension (datapack JSON)
      and world preset. **Gate: teleport into `cityworld:city` and see terrain.**
    - [x] **Infrastructure spike PROVEN.** `CityWorldChunkGenerator` (codec-registered under
          `cityworld:city` via `DeferredRegister` on `Registries.CHUNK_GENERATOR`) implements the
          full 11-method `ChunkGenerator` contract and writes a placeholder bedrock/stone/grass
          profile through the real `InitialBlocks`→`Material` seam. Datapacks: `dimension/city.json`,
          `worldgen/world_preset/city.json`, and a `#minecraft:normal` world-preset tag (dropdown).
          A headless `runServer` (level-type `cityworld:city`) confirmed the overworld generator is
          ours and blocks are exactly the placeholder profile (stone at y=0 where vanilla is
          deepslate) — no exceptions. Verified via a temporary `ServerStartedEvent` diagnostic
          (since removed). **This validates the whole Phase 1 seam plugs into modern worldgen.**
    - [ ] **Replace the placeholder fill with the real terrain shaper — this is the next task; see
          "Resume here".** No longer blocked: P2 and wave 1 (`ShapeProvider_Normal`, and enough of
          `PlatLot`/`PlatMap`) are done, and `CityWorldChunkGenerator` already builds the per-world
          context lazily and thread-safely. Needs a `BiomeGrid` implementation and a decision on the
          Y offset. Contexts/cities are *not* needed for the terrain gate — they are wave 2.
    - [x] Add the `/cityworld` teleport into the `cityworld:city` dimension. (Done — see P7 below.)
- [ ] **P4 — Height modernization.** Mostly done (2026-07); see "extend down, keep the shape" above.
    - [x] **`ShapeProvider` Y math for `-64..319`.** The key insight is that upstream's single
          `height` meant two things — the world's ceiling *and* the ceiling terrain scales against —
          and they now differ. `CityWorldGenerator` splits them: `getTerrainCeiling()` (256, feeds
          `landRange`) vs `worldMinY`/`worldMaxY` (-64/319, the real bounds).
          `ShapeProvider.bottomOfWorld` was a hardcoded `0` and now reads `generator.worldMinY`, so
          the strata reach the real floor instead of opening onto a void.
    - [x] **Deepslate strata.** `OreProvider.stratumMaterialAt` blends stone→deepslate across
          `y = 0..-8` like vanilla, ragged rather than a flat seam, off seed-derived noise (so it
          stays deterministic under the multithreaded pipeline). It only substitutes for *this*
          provider's stone, so the Nether/End/Astral strata are untouched when those land.
    - [x] **Y constants that were secretly floor-relative.** `OreProvider.lavaFieldLevel` was an
          absolute `12` that only meant "12 above bedrock" because bedrock was at 0; at -64 it would
          have flooded 76 blocks. Now `lavaFieldDepth` + `worldMinY`. `AbstractBlocks.insideY`/
          `clampY` were `0..height` and would have rejected/mis-clamped the new underground — fixed
          preventively (nothing calls them until wave 2's lots do).
    - [ ] **⚠ Ore veins are not placed at all yet — `OreProvider.sprinkleOres` is an empty stub**
          (found 2026-07). So generated worlds have the stone/deepslate strata but **no coal/iron/gold/
          diamond/… to mine** (vanilla ore features are suppressed, and CityWorld's own placement is a
          no-op). This is a real playability gap, not just polish. The port: upstream's `sprinkleOre`
          vein algorithm + the `ore_types`/`ore_minY`/`ore_maxY`/`ore_iterations`/… tables (~80 lines).
          **The catch is a parity decision, so surface it before doing it:** upstream's ore depths are
          **1.14-calibrated** (`minY`/`maxY` like 2/16/128 against a 0..255 world with bedrock at 0).
          In the modern `-64..319` world those must be re-based (the same floor-relative trap
          `lavaFieldLevel` hit in P4). And *what* distribution to use is itself a **Modern/Classic**
          choice — Classic wants the literal 1.14 depths/rarities, Modern wants the modern spread
          (diamonds deep in deepslate, etc.). So do this as a per-style facet, and add the deepslate
          **ore** variants (`deepslate_coal_ore`, … via `EXTRAS` in `gen_material.py`) as part of it,
          picking the variant by Y in `sprinkleOre`. Verify with a block-read probe (count veins by
          type and Y-band). See the Modern/Classic parking-lot entry.
    - [ ] `SurfaceProvider`; modern carvers; revisit `DataContext.buildingMaximumY` (still capped at
          the 256 terrain ceiling, though the world now allows 319).
- [ ] **P5 — Decoration (old `BlockPopulator`).** Loot chests, spawners, furnished `Rooms`,
      neighbor-aware roads/parks → feature placement / post-gen, respecting neighbor limits (the
      seed-deterministic `PlatMap` makes per-chunk regeneration viable). Migrate datapack loot
      tables to 1.21 format and bundle them in mod resources (drop the runtime extraction).
      `SpawnProvider` → modern `EntityType`.
- [x] **P6 — Schematics.** *Done: conversion, library, paste command, worldgen placement, multi-format
      loading, drop-in folder, data-fixing, block entities, and **rotation/mirroring** all landed and
      verified. Rotation IS applied — `PlatMap.placeSpecificClip` picks a random 1-of-4 orientation
      (`Clipboard.ROTATIONS`) for every placed building (and roundabout statues via `RoadContext`).
      Mirroring is applied too, but **opt-in per schematic**: it only fires when the `.yml` meta sets
      `FlipableX`/`FlipableZ` (both default false, deliberately — a mirrored building with signs or a
      deliberate front reads backwards). So "flip not used" is a per-schematic default, not a missing
      feature.* Formats read:
      legacy `.schematic`, WorldEdit `.schem` (Sponge v2/v3), Litematica `.litematic`, and vanilla
      `.nbt` — each converted to a `StructureTemplate` and run through the vanilla structure data-fixer
      (`Templates.build`) so older files are upgraded rather than losing renamed blocks to air (a 2017
      DataVersion-1343 `.nbt` recovered 585→1273 non-air). Block entities (chests/signs/pots) are
      carried for every format. Players drop their own into `config/cityworld/schematics/<Family>/`
      (external scan alongside the bundled set; created with a README on first run). `/cityfind <name>`
      locates the nearest; `/cityinfo` names the one underfoot.
      The seam: `LegacySchematic` reads a legacy MCEdit `.schematic` (numeric ids +
      `Data`, `Width/Height/Length`) and converts it to a native `StructureTemplate` (the vanilla
      `.nbt` representation) via `LegacyBlocks` (legacy id+data → modern `BlockState`). `LegacyBlocks`
      now covers **every one of the 91 legacy ids** the classic catalog uses — verified: **all 86
      bundled schematics convert with zero unmapped ids and zero failures** (5.69M blocks). `Clipboard`
      wraps the template + parsed `.yml` metadata and pastes in one native call; `SchematicLibrary`
      indexes/loads/caches all 86 across 11 families (via a shipped `index.txt`, since jars can't list
      resource dirs). `/cityschem <name>` (op) pastes any classic at the player; `/cityschem list`
      enumerates them. **Decisions:** modern target = vanilla `.nbt` (native, no deps); WorldEdit
      `.schem` deferred; legacy→`.nbt` is one reusable conversion.
      **Bugfix (2026-07): bundled schematics with a space in the filename never loaded from the jar.**
      `Class.getResourceAsStream` builds an internal `jar:` URI, and a space is an illegal URI char
      (`URISyntaxException`), so the 3 copies of `IMC eaglman13 home entry.schematic` failed (caught →
      WARN → skipped). Only *bundled* resources hit it — external drop-ins load via a filesystem `Path`
      and were always fine. Fixed by renaming the 6 offending bundled files to underscores and updating
      `index.txt`; the surviving-with-spaces catalog is otherwise unaffected. Surfaced once
      `includeSchematics` became a one-click Customize toggle.

      **Worldgen auto-placement — WIRED (behind `includeSchematics`, default off; awaiting in-world
      visual check).** The full path is live: `DataContext.populateSchematics` (gated on the setting)
      → `getSchematics` builds a `ClipboardList` from `SchematicLibrary.family(...)`, footprint-filtered
      to the context's `schematicMax` → `ClipboardList.populate` rolls each clip's `oddsOfAppearance`
      on the platmap's own `Odds` → `PlatMap.placeSpecificClip` finds a run of empty `platLots` big
      enough (`isEmptyLots`, ≤16 tries) and fills it with one `ClipboardLot` per footprint chunk, each
      carrying its `(lotX, lotZ)` offset. `ClipboardLot.generateActualBlocks` reconstructs the whole
      building's NW origin (`chunk.getOriginX() − lotX*16`) and calls `Clipboard.pasteChunk`, which is
      `StructureTemplate.placeInWorld` with `StructurePlaceSettings.setBoundingBox(thisChunk)` — the box
      clips the write to the chunk being decorated (verified in the 1.21.11 source: `placeInWorld` skips
      any block whose pos is outside the box), so a multi-chunk building is placed legally within the
      `WorldGenRegion` radius as each overlapping chunk decorates its own slice. The seams line up
      because every chunk computes the same origin. Height = `streetLevel − groundLevelY`; decay reuses
      `destroyLot` when `includeDecayedBuildings`. `RealBlocks.getServerLevel()` hands `placeInWorld` the
      live `ServerLevelAccessor`.

      *Verified headlessly (plan-sweep probe, 1089 platmaps):* the gate works (0 `ClipboardLot`s with
      the setting off), and with it on **2,035 building cells** were planned across every urban/farm
      family (Highrise/Midrise/Lowrise/Industrial/Municipal/Neighborhood/Construction/Park/Farm) with
      no exceptions — the whole planning path is sound and deterministic. Block-writing itself
      (`placeInWorld`) was already proven by `/cityschem` (gas_stop matched block counts exactly), and
      `pasteChunk` only adds the source-verified bounding-box clip.

      **What still needs the owner's eyes in-world** (turn on `[schematics] includeSchematics` in the
      config, fresh world): buildings flush with streets (not floating/buried/half-clobbering roads),
      and the deliberate first-cut simplifications below.

      *First-cut simplifications (parity-first; refine after the visual check):*
      • No rotation yet — all buildings face the same way (`Rotation.NONE`); random facing swaps the
        footprint for 90/270° and complicates the origin maths, so deferred.
      • No foundation dig / air-carve — the converted template omits air, so a building sits cleanly on
        flat city ground but won't hollow a hillside or basement pocket (`groundLevelY > 0` schematics
        will want the upstream backfill in `generateActualChunk`, currently a no-op).

      *Confirmed in play (2026-07, owner):* schematics drop in, frequency reads right. Fixes that
      followed the feedback (verified via a live place-and-read-back probe on the Winchester pub):
      **sign text now carried** (legacy `Sign` `Text1..4` → modern `front_text.messages`; "The /
      Winchester / Tavern" reads back exactly), **double doors fixed** (both halves decoded together so
      the hinge — which lives on the upper block — is set; place-back shows both LEFT and RIGHT hinges),
      and **roundabout player-statues wired** (the `ROUNDABOUT` family — `sablednah`, `richard`, … — via
      `RoadContext.createRoundaboutStatueLot` → `getSingleSchematic`; sweep found 118 placed). New op
      commands: `/cityfind <name>` (async nearest-match search) and `/cityinfo` now names the schematic
      you're standing on.

      *Container contents now carried too* (2026-07): legacy `Chest`/`Furnace`/`Trap`(=old dispenser)
      tile-entity `Items` → a modern `Items` list via a tiny legacy item-id map (only six ids appear in
      the catalog: gold ingot/nugget, emerald, potion, golden helmet, slimeball). Only three buildings
      ship stock — **chayats-bank** (a vault, 108 gold stacks), **IMCHospital**, **winchester** (one
      emerald) — verified by place-and-read-back. Unknown item ids are logged once and skipped, never
      guessed. Decay currently leaves a stocked vault intact except where `destroyLot` happens to blow
      through it; thinning contents under `includeDecayedBuildings` is a possible later refinement.

      Also still to do: build-time (or cached-on-disk) `.schematic`→`.nbt` so the legacy parser isn't a
      runtime cost; refine orientation (door facing mapping and stairs facing may need a rotation tweak
      once eyeballed); building rotation and the foundation dig above.
      Assets recovered: `../Schematics for zarp.zip` (Era-3 backup, ~297 KB, 186 files) holds the
      building schematics grouped by style (`Lowrise/`, `Industrial/`, `Municipal/`, …). Each
      `.schematic` has a `.schematic.yml` sidecar with CityWorld placement metadata — port both.
      Format is the **old flat-array MCEdit `.schematic`** (2013, MC ~1.5): numeric block IDs in
      `Blocks`/`Data` byte arrays — not WorldEdit `.schem`, not vanilla `.nbt`. Conversion needs a
      numeric-ID → modern `BlockState` mapping pass on top of the NBT reshaping.
- [x] **P7 — Config + commands. Config done (2026-07): per-world settings via a datapack registry.**
      Commands: `/cityinfo` (anyone; reports context/lot/nature under the player — the modern
      Brigadier port of Sablednah's upstream PR #4) and `/cityworld` + `/cityworld leave` (op;
      teleport into/out of the `cityworld:city` dimension, landing on the surface at the player's
      X/Z) are **done** — `CityWorldCommands`, registered via `CityWorldServerEvents` on
      `RegisterCommandsEvent`. Command gating uses Brigadier permission levels (op for teleport),
      matching the reference port's command pattern. `/cityexport [name]` (op) bottles a world's
      effective settings into a ready datapack (see "Trial → export → ship" below). `/citychunk`
      deliberately **not** ported: its `regen` relied on Bukkit's `World.regenerateChunk`, which
      modern MC has no safe runtime equivalent for. Still open: a proper `NeoForge` permission-node
      layer if per-node control is wanted beyond op levels.

  - **The config problem and how it was solved.** CityWorld's ~100 settings were *per-world* (parsed
    from each world's YAML); a NeoForge `ModConfigSpec` is *per-instance* (top risk #4), so it cannot
    say "this world crazy, that world plain". **A datapack registry can, and that's what the port now
    uses.** `CityWorldSettingsData` (a codec'd record, `worldgen/`) is registered as the datapack
    registry `cityworld:world_settings` (via `DataPackRegistryEvent.NewRegistry`), so entries live at
    `data/<ns>/cityworld/world_settings/<name>.json`. The generator codec carries an optional
    `RegistryFixedCodec` holder field `settings` — **resolved at codec-decode time, which is the one
    place registry access is clean** (`fillFromNoise` never gets a `registryAccess()`). The bundled
    `cityworld:default` (spelled-out defaults, a copy-and-edit template) is referenced by
    `cityworld:city` and every world preset; a server op ships a datapack overriding `default.json`
    per save, or points a dimension at its own profile. `CityWorldSettings.applyData` copies the
    resolved data onto its fields *before* the world-style validation and the `decayed` override, so
    those still win (a style's "THIS MUST BE SET" invariants and the ruined-twin are unchanged).
    **This retired `CityWorldConfig` (the old per-instance `[decay]`/`[schematics]` `ModConfigSpec`) —
    the datapack is now the single source of truth.** Every field is `optionalFieldOf(default)`, so a
    JSON lists only what it overrides and a bare `{}` is a full-default world; the knobs are grouped
    (features / terrain / spawns / treasures / world / radius) to stay under RecordCodecBuilder's
    16-field ceiling.

  - **Villager / street names and mob lists fold in here too** (the parking-lot "let players write
    their own names" item). `CityWorldSettingsData` carries a `naming` group (nine word lists) and a
    `mobs` group (ten weighted entity-id bags). **Each list defaults to empty, meaning "keep the
    compiled hundreds"** — exactly upstream's "take the configured list, else the hardcoded one"
    fallback, so they stay out of `default.json` to keep it readable. `OdonymProvider_Normal` reads
    the nine (via its `CityWorldSettings`); `SpawnProvider` reads the ten through a new
    `AbstractEntityList.applyOverride` (the override list *is* the weighted bag — repetition is
    weight). Mob ids resolve via a new `EntityType.of(String)`; an unknown id is **logged once and
    skipped, never guessed** — the `tag*`/`getListName` seams the earlier waves kept are what made
    this a plug-in, not a redesign.

  - **Verified end-to-end** (temporary `ServerStartedEvent` probes, since deleted — the usual method;
    Gradle can't pipe stdin). Two runs: default, then the same world with a world datapack overriding
    `cityworld:default`. The value knobs flipped as written (`includeRoundabouts` true→false,
    `includeDecayedBuildings` false→true, `spawnBaddies` 0.0476→0.99, `oddsOfTreasureInMines`
    0.5→0.123) while *unspecified* fields kept their defaults — field- and group-level merge both
    work. Names came back `"Zorp Xyzzy"` / `"East New Quuxglorp Boulevard"` (a `streetPrefixes: []`
    correctly fell through to the compiled default), the sewer bag became `minecraft:allay` only
    (which isn't one of the 48 hardcoded constants — so `EntityType.of(String)` reaches the whole
    registry), and a bogus `minecraft:not_a_real_mob` was logged-and-skipped. Zero exceptions; the
    override is picked up on world *load* (the holder re-resolves each load), so no regen is needed to
    retune spawn odds / names / decay — only terrain-shaping knobs want a fresh world.

  - **Per-dimension decay override** (the "ruined twin"). The generator codec also carries an optional
    `decayed` boolean; when present it forces `includeDecayedBuildings`/`includeDecayedRoads` on/off
    for that dimension, winning over the datapack settings (absent = follow settings). The
    `cityworld:city` dimension ships with `decayed: true`, so — because both dimensions seed off the
    same world seed — `/cityworld` visits the *same city in ruins* while the overworld follows the
    settings. Scoped to buildings/roads, not `includeDecayedNature` (that drains the seas / deserts
    the world — a whole-world mood, not "this city is wrecked"), so the twin stays wet and green.
    Backward compatible: existing worlds lack the field → `Optional.empty()` → settings.

  - **Trial → export → ship, and a documented example** (2026-07, follow-up). Three additions turn the
    datapack layer into a usable workflow for server ops ("trial in single-player, then set the
    worlds"):
    - **The single-player Customize screen now edits every value knob**, not just the style —
      `CityWorldCustomizeScreen` became an `OptionsSubScreen` with scrollable, headed sections
      (Features / Terrain / Spawns / Treasures / World), booleans as on/off cycles, odds as a named
      `Chance` ladder, enums as cycles. On Done it bakes the edited settings **inline** into the
      generator. That needed the codec to move from `RegistryFixedCodec` (reference-only) to
      `RegistryFileCodec` (reference *or* inline) — so `"settings"` in a dimension JSON is now either
      `"cityworld:default"` or a full `{…}` object; both verified to decode, existing reference worlds
      unaffected. The screen carries the radius/naming/mob groups through untouched (those stay
      datapack-only — impractical as GUI widgets). **Compiled and wired, but not visually verified —
      no display in the port harness; it wants an in-world look on the owner's client** (like the
      schematics visual check).
    - **`/cityexport [name]`** snapshots the current world's *effective* settings
      (`CityWorldSettings.toData()` — post style-validation and decay override) into a ready datapack at
      `config/cityworld/exports/<name>/`. Drop it into another world's `datapacks/` and it applies.
    - **A first-run example** at `config/cityworld/settings-example/` (next to the schematics drop-in):
      a full datapack whose `default.json` spells out *every* knob at its default, plus
      `settings-reference.txt` documenting each setting, its type and sensible range — the "download
      the defaults and see everything that can change, with commentary" ask.
    - **One codec gotcha worth keeping:** `optionalFieldOf(name, default)` **omits** any field equal to
      its default on *encode* (a default world round-trips to `{}`). Correct for reading, useless as a
      human template — so the written datapacks use a hand-rolled full serializer (`SettingsDatapack.
      toFullJson`), not the codec. Also: 1.21.9+ changed `pack.mcmeta` to require `min_format`/
      `max_format` (each `[major, minor]`); the writer emits them from the running version, verified to
      load with no "incompatible" warning.
    - Verified headlessly: an edited *full* export pack dropped into a world loaded clean (no format
      warning), decoded every field, and applied (`includeRoundabouts`/`spawnBaddies` flipped).

  - **Still open on the settings layer** (small): the `darkEnvironment` flag is runtime-only (set by
    the alien/nether styles), deliberately not a datapack knob; the Customize screen omits the
    radius/naming/mob groups by design (datapack-authored). Nothing blocking.
- [x] **P8 — World styles (done 2026-07).** All 10 styles are live behind an optional `style` field
      on the generator codec (mirrors `decayed`): NORMAL, NATURE, METRO, SPARSE, DESTROYED (terrain =
      Normal, differ via `validateSettingsAgainstWorldStyle` — ported, with the city-radius maths and
      `SubSurfaceStyle`), plus the six that needed their own terrain closures — FLOODED, SANDDUNES,
      SNOWDUNES, MAZE, FLOATING, ASTRAL — each a full `ShapeProvider`/`SurfaceProvider`(/Ore/Cover)
      + `Context/<style>/*` + `Plats/<style>/*` port wired into the provider `loadProvider` switches.
      Exposure: a `world_preset/<style>.json` per style (`level-type=cityworld:<style>` on servers) +
      a single-player **Customize button** (`RegisterPresetEditorsEvent` → `CityWorldCustomizeScreen`
      style picker), and prettified `generator.cityworld.*` lang. Each style headless-verified (spawn
      100%, 0 exceptions). One known cosmetic gap: huge mushrooms render all-cap (the 1.12
      `MushroomBlockTexture` model is gone). See the `cityworld-next-p8-world-styles` memory.
- [ ] **P8 remainder — Parity & polish.** GameTest coverage; README/docs; furnished-Rooms polish;
      loot tables to native 1.21 datapack.

**Critical path to first playable slice:** P0 → P1 → P2 → P3 (terrain in `cityworld:city`, no
cities yet). Cities/decoration/loot layer on after.

## Licence: GPL-3 (settled)

Upstream CityWorld is **GPL-3** (confirmed by the project owner; the upstream tree carries no
`LICENSE` file and no `<licenses>` in `pom.xml`, which is why this was ambiguous at first). This
port is a **derivative work**, so it **must remain GPL-3** — GPL-3 → MIT is not permitted
(compatibility runs the other way only: MIT code may be absorbed into a GPL-3 work).

An earlier `mod_license=MIT` was an unverified assumption copied from the MobHealth template; it has
been corrected to `GPL-3.0-only`, and a verbatim GPL-3 `LICENSE` now lives at the repo root.

**The original author knows about this port and has approved it** (2026-07). GPL-3 already permitted
the fork, so his blessing was not required — it was asked for anyway, which seems the right way to
treat someone whose project this was. Worth recording because it is otherwise undocumented, and
because it means open questions about upstream's *intent* — as opposed to its behaviour, which the
code answers — now have somewhere to go. (Fittingly, his own plea is still in the tree: the log line
in `ShapeProvider_Normal.getContext(int, int)` asking whoever sees it to email him. It is preserved
verbatim.)

**Consequence — the noise question resolves the good way:** since we are GPL-3 and Bukkit's API is
GPL-3, we **may vendor** Bukkit's `SimplexNoiseGenerator`/`SimplexOctaveGenerator` (with notices and
attribution intact) and so **preserve CityWorld's exact terrain shape**, rather than approximating
it with vanilla noise and getting different terrain.

**Done** (2026-07): the five classes now live in `me.daddychurchill.CityWorld.compat.noise`
(`NoiseGenerator`, `PerlinNoiseGenerator`, `SimplexNoiseGenerator`, `OctaveGenerator`,
`SimplexOctaveGenerator`), each carrying an attribution header naming Bukkit as the source, the
GPL-3 basis for vendoring, and the only change made (dropping the `org.bukkit.World` ctors). Bukkit
ships no per-file licence headers — its licence is repo-level — which is precisely why the header we
add matters. Upstream Bukkit in turn derived them from Stefan Gustavson's public-domain simplex
paper; that credit is preserved too.

Known wrinkle (not blocking, owner's call): GPL + linking against proprietary Minecraft is a
long-standing grey area in the modding ecosystem; many GPL mods ship regardless.

## Top risks

1. **Threading/determinism** in the multithreaded chunk pipeline (mutable caches → concurrent or
   per-chunk-recomputed). Biggest one. **Hit in full at wave 2 (2026-07) and dealt with** — two
   separate bugs, both invisible to the compiler:
    - `getPlatMap` cached in a `Hashtable` with a **non-atomic get-then-put**, so concurrent chunks
      would each build their own PlatMap for the same origin. Now a `ConcurrentHashMap` with
      `computeIfAbsent`, which builds exactly once per key however many threads ask.
    - Far worse: `ConnectedLot` drew its identity from `connectionKeyGen.getRandomLong()` — **one
      shared, mutable RNG**, so a lot's key depended on how many lots had been built before it.
      Single-threaded Bukkit made that reproducible; concurrent, arbitrarily-ordered planning would
      have made **the same seed produce a different world every run**, and raced the RNG besides.
      Now derived from the lot's position (`CityWorldGenerator.getConnectionKey(chunkX, chunkZ)`) —
      only key *equality* is ever tested, so the meaning is identical and it is order-independent.
      Verified: same seed + fresh generator ⇒ identical plan across a 25-platmap sample.

   The pattern to watch for in the rest of the port: **anything whose value depends on call order**.
   `CityWorldGenerator.getRelatedSeed()` is the remaining one — it advances a counter per call, so
   the provider stack must keep being built in upstream's order, on one thread.
2. **Neighbor access** during decoration for connected roads/parks. **Now live** — the city is drawn
   in `applyBiomeDecoration` against a `WorldGenRegion`, which restricts how far a write may reach.
   `RealBlocks` refusing to cross its chunk edge is what keeps this legal. **Sharper than it looks
   for entities**: `WorldGenRegion.addFreshEntity` skips the `ensureCanWrite` check that `setBlock`
   gets, and resolving a chunk outside the region's cache *throws* rather than declining — so an
   out-of-chunk spawn crashes the server instead of being quietly dropped. See `SpawnProvider`.
3. **Performance** — the original disabled several styles for perf even on Bukkit.
4. ~~**Per-world config** doesn't match NeoForge's per-instance config model.~~ **Resolved (2026-07,
   P7):** settings are a *datapack registry* (`cityworld:world_settings`), not a `ModConfigSpec`, so
   they are genuinely per-world/per-dimension — a server op ships a pack per save. The generator
   references a settings holder resolved at codec-decode. The name and mob lists landed in the same
   pass. See "P7 — Config + commands". `ModConfigSpec` was retired. What a datapack registry does
   *not* give is per-node runtime editing — settings are authored, frozen at world load; that suits
   the use case (retuning wants a datapack edit + reload/restart, not a live command).

**Struck: the old risk #1, "`generator.getWorld()` does not exist".** It was only ever needed by
`SpawnProvider`, which doesn't need it either — `compat/Location` carries its level exactly as
Bukkit's `Location` carried its world. See "Closed: mobs and loot". The numbering above is kept as-is
so older notes referring to "top risk #2" still point at neighbour access.

## ⚠ Tag gotchas (learned the hard way, 2026-08-31)

- **A missing *required* tag reference discards the WHOLE tag, not just that entry.**
  `#cityworld:farm/flowers` referenced `#minecraft:tall_flowers`, which does not exist as a block tag —
  and that one bad line silently took out `#minecraft:small_flowers` and every BoP flower with it. The
  pool resolved to zero, every flower field fell back to its hardcoded vanilla flower, and the only
  in-world symptom was "the feature does nothing", which is indistinguishable from looking at chunks
  generated by an older jar. The log says it plainly if you look:
  `Couldn't load tag cityworld:X as it is missing following references:`.
  The `"required": false` habit protects *mod* ids and gave no protection here, because the broken
  entry was the one written as required. **Verify a vanilla tag exists before referencing it** — the
  block tags are in `data/minecraft/tags/block/` of the extracted server jar.
- **There is no `minecraft:tall_flowers` block tag.** Vanilla lists sunflower/lilac/peony/rose_bush/
  pitcher_plant individually inside `#minecraft:flowers` — which also carries cherry leaves, flowering
  azalea, mangrove propagules, pink petals and chorus flowers, so it is the wrong tag to inherit for
  anything plantable.
- **Inheriting a mod's tag inherits its judgement.** BoP registers `waterlily` into
  `#minecraft:small_flowers`, so a farm field planted lily pads on tilled earth. NeoForge's `remove`
  list subtracts one entry while keeping the inheritance, which is better than hand-listing.
- **An empty pool must fail loudly.** A pool that resolves to nothing degrades to a hardcoded default
  and looks like working software. The self-test now reports what each farm pool resolves to and fails
  the run if one is empty.
- **⚠ `git rev-parse HEAD` inside a worktree resolves to that branch's HEAD.** Using it as a
  cherry-pick argument from a worktree is a silent no-op that prints "nothing to commit" and exits
  zero — so the verification run afterwards measures unchanged code and reports a confident wrong
  answer. Resolve the hash in the master checkout and pass it explicitly.

## 1.21.11 API notes (verified against the decompiled NeoForge sources)

These bit us / would bite anyone porting; confirmed by grepping the neoform sources jar
(`~/.gradle/caches/neoformruntime/.../sourcesAndCompiledWithNeoForge_*.jar`):

- **`ResourceLocation` is renamed `net.minecraft.resources.Identifier`** in 1.21.11. Factories:
  `Identifier.withDefaultNamespace(path)`, `Identifier.fromNamespaceAndPath(ns, path)`,
  `Identifier.parse(str)`.
- **`ChunkAccess.setBlockState(BlockPos, BlockState, int flags)`** — the third arg is an
  `@Block.UpdateFlags int`, **not** the old `boolean isMoving`. A 2-arg convenience
  `setBlockState(pos, state)` defaults to flags `3`. `ProtoChunk` updates heightmaps automatically.
- **Bukkit's "apply physics = false" is `UPDATE_SKIP_ALL_SIDEEFFECTS | UPDATE_CLIENTS`, not
  `UPDATE_CLIENTS`.** This bit us and was only caught by placing blocks in a live world. Writing
  with `UPDATE_CLIENTS` alone still lets the block run `onPlace` — so a powered rail re-reads the
  redstone around it and **un-powers itself**, and a plant checks what it is standing on and
  **deletes itself** — quietly corrupting whatever the generator placed. `LevelChunk.setBlockState`
  gates the side effects on flags: `onPlace` unless `UPDATE_SKIP_ON_PLACE` (512), container drops
  unless `UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS` (256). `UPDATE_SKIP_ALL_SIDEEFFECTS` (816) is
  vanilla's name for the whole inert combination. Fixed in `compat/Block`.
- **`ResourceKey.location()` is now `identifier()`** — same rename family as `ResourceLocation` →
  `Identifier`. So a dimension's path is `level.dimension().identifier().getPath()`.
- **`SignBlockEntity`**: text goes in via `updateText(UnaryOperator<SignText>, true /* front */)`,
  and `SignText.setMessage(i, Component)` returns a **new** `SignText`. It notifies its level on
  change, and a block entity built on demand through a `WorldGenRegion`/`ProtoChunk` has none — see
  the `SupportBlocks` note above.
- **Registry lookups**: `BuiltInRegistries.BLOCK.getValue(Identifier)` returns a `@Nullable Block`;
  `.get(Identifier)` returns `Optional<Holder.Reference<Block>>`; `.getKey(block)` returns the
  `Identifier`.
- **State properties** live in `net.minecraft.world.level.block.state.properties.BlockStateProperties`:
  `FACING`/`HORIZONTAL_FACING` (`Direction`), `AXIS` (`Direction.Axis`), `SLAB_TYPE` (`SlabType`),
  `HALF` (`Half`), `DOUBLE_BLOCK_HALF` (`DoubleBlockHalf`), `WATERLOGGED`, and boolean connection
  faces `NORTH/EAST/SOUTH/WEST/UP/DOWN`. Apply with `state.setValue(prop, val)` /
  guard with `state.hasProperty(prop)`.

## Build notes

- No system Java; build with `JAVA_HOME=../MobHealth-Forge/tools/jdk21` (also copied to
  `./tools/jdk21`, git-ignored). `./gradlew compileJava` is the fast inner loop while porting.
- Decompiled MC/NeoForge sources (for checking signatures) extract from the neoform jar above.

## Future ideas (parking lot)

- ~~**Vary grass / soil / foliage / trees by BIOME (owner, 2026-07).**~~ **Done (2026-07) for the
  colour/terrain half.** `CityWorldBiomeSource` (registered `cityworld:terrain`) carries a configurable
  8-biome palette keyed to CityWorld's height bands, and `CityWorldChunkGenerator.createBiomes` fills
  each column by classifying its deterministic terrain height (the same bands the shaper used) — deep
  ocean / ocean / beach / low / mid / high / peak, plus a dry biome for nature-decayed worlds. So
  grass, water and foliage colour and biome mobs now follow the land (verified: ocean below sea, beach
  at the waterline, plains→forest→taiga→snowy up the height bands). The palette lives in the
  biome-source JSON, so CLASSIC and MODERN (and each style) can use different biomes for the same band.
  Wired into the classic preset. **Extended 2026-08:** the `nature`, `metro` and `sparse` presets now
  point at `cityworld:climate` too (varied biomes verified: 12 distinct in a nature world), and the
  themed styles got their correct fixed biome (sanddunes→desert, snowdunes→snowy_plains, flooded→ocean)
  instead of the placeholder plains. Still on a fixed/placeholder biome by choice: `destroyed` (owner's
  active style — left untouched pending their call), `astral` (needs End biomes), `floating`, `maze`.

  **MODERN climate biomes done (2026-07):** `CityWorldClimateBiomeSource` (`cityworld:climate`) crosses
  CityWorld's elevation with a slow temperature+humidity field (`CityWorldGenerator.getTemperature/
  getHumidity`, seeded off the world) and a matrix maps the pair to the **full overworld biome spread**
  — deserts/savannas warm-dry, jungle/swamp/mangrove warm-wet, snowy/ice-spikes cold, cherry-grove/
  dark-forest temperate hills, badlands/windswept/old-growth up high, warm→frozen oceans by latitude.
  Both sources share the elevation bands via the `CityWorldBiomes` interface, driven uniformly by
  `createBiomes` (CLASSIC ignores the climate). The `cityworld:city` preset + dimension + the Customize
  MODERN path use it; verified: **36 distinct biomes** in one 65×65 area, temp/humid span 0..1.
  **Cover — hybrid, trial (2026-07):** owner's call — CityWorld's own cover in the built areas, vanilla
  wild decoration on the nature lots. Since each chunk is one lot, `applyBiomeDecoration` calls
  {@code super.applyBiomeDecoration} (vanilla biome features) after CityWorld's pass, gated on
  {@code lot.style == NATURE} and {@code MODERN}. Verified: 841 chunks force-loaded, 0 failures, and
  the nature lots grow biome-appropriate vanilla vegetation — acacia/cherry/dark-oak/jungle/mangrove/
  spruce/birch trees, bamboo, a full coral reef + seagrass in warm oceans, mushrooms. ~~**Open (owner to
  eyeball):**~~ **CLOSED 2026-08-28 — owner: "nothing in nature is looking too much, whatever it's at
  now looks good."** CityWorld's nature lots keep placing their own cover alongside vanilla's; the
  doubled density that was feared did not materialise, so leave both in. City-area cover unchanged.

- ~~**"Zoo" / "Bio Dome" lot to cover biome-block gaps (owner, 2026-07).**~~ **DONE** — both landed as
  park-district attractions (themed zoo pens with animals, glass biome domes).

  **Revisit only when Minecraft adds a weird animal or a rare biome worth showcasing** (owner,
  2026-08-28). At that point the right move is not to hand-edit the lot: make the *contents*
  data-driven — a datapack describing what is in each zoo pen and each biodome, so a new animal or
  biome is a datapack line rather than a code change. Same treatment `#cityworld:cave_pool` got. Not
  worth doing speculatively; do it the first time the hand-edit is actually needed.

- **MODERN "overgrown" look + full 1.21 palette (owner, 2026-07).** Use the whole modern block range in
  MODERN's providers — and for a decayed/overgrown MODERN, drape **moss carpet, vines, leaf litter,
  azalea, glow lichen** over ruins and nature (the CoverProvider + the decay path). Rides the
  per-style settings-profile pattern (`cityworld:modern`) and, ideally, the biome work above.

- ~~**Decay as a probability, not on/off — rare pristine buildings/schematics (owner, 2026-07).**~~
  **DONE (2026-07).** A building/schematic can survive intact even in an apocalypse world (a small
  global pristine chance, `[terrain] oddsOfPristineBuilding`, default tiny 0.0001), overridable
  per-schematic via a `PristineChance:` yml key. Schematics shipped first (rolled from the build's NW
  origin so a multi-chunk build agrees). **Regular buildings now too:** new `PlatLot.buildingsDecay()`
  helper — `includeDecayedBuildings && !pristine`, rolled once per lot and cached, seeded from the
  building's `getConnectedKey()` (position fallback for isolated lots) so every chunk of a multi-chunk
  building agrees. The scattered `includeDecayedBuildings` checks in the ordinary building lots
  (`FinishedBuildingLot`, `HouseLot`, `BarnLot`, `FactoryBuildingLot`, `StorageLot`, `MuseumBuildingLot`,
  `WaterTowerLot`) now test `buildingsDecay()` instead; the always-ruined nature set-pieces (castle,
  radio tower, oil platform), floating-style lots, the unfinished-building lot, and the spawner logic
  were left on the raw flag by design. Verified: at a 0.3 test setting, 29.6% of 29,605
  `FinishedBuildingLot`s came back pristine — the roll fires at the configured rate.

- **⭐ "Modern" vs "Classic" — a modernization world style, made default (owner's idea, 2026-07).**
  The big one. Rename today's `NORMAL` style to **`CLASSIC`** (it faithfully reproduces the 1.8-era
  look — old blocks, old height feel, no vanilla structures) and add a new **`MODERN`** style that
  becomes the *default*, using everything current Minecraft offers:
    - **Taller builds** — actually use the -64..319 headroom. This subsumes the existing
      `DataContext.buildingMaximumY` cap (still pinned at the 256 terrain ceiling) — but it should be
      **per-style**, not a blanket raise: Classic stays short, Modern goes tall. So the height cap
      wants to move onto the settings/style, not be globally bumped.
    - **Modern blocks** — deepslate + its ore variants (already half-wired, see P4), tuff, calcite,
      copper/oxidation, modern wood sets, glazed terracotta, etc. in the material providers.
    - **Modern mobs** — the newer entities in the spawn bags (allays, foxes/goats where apt, wardens
      only where deliberate). The mob lists are already datapack-overridable (P7), so Modern can ship a
      richer default `mobs` group while Classic keeps the 1.8 roster.
    - ~~**Modern ice/snow** — packed ice / blue ice / powder snow to *ice the mountaintops* properly
      (the cover/surface providers currently use plain snow); Snowdunes-style worlds especially.~~
      **Done (2026-07).** `SurfaceProvider_Normal.generateModernIcecap` grades MODERN peaks by height
      above the snow line: snow blocks on the slopes, packed ice higher, glacier-blue ice at the tips,
      powder-snow pockets throughout — all full cubes. Fixes the loose-snow-on-ice bug (a snow *layer*
      on ice is illegal and cascades on touch); layers now only ever sit on snow blocks. Added
      `BLUE_ICE`/`POWDER_SNOW` to the `gen_material.py` EXTRAS. Snowdunes still uses its own provider.
    - **New tree types** — cherry, mangrove, azalea, spruce/large variants via the tree provider
      (`TreeStyle` already exists but only `NORMAL` is wired; this is where `SPOOKY`/`CRYSTAL` and new
      ones land per style).
    - **Allow *some* vanilla structures** — instead of suppressing every structure set (see the
      "harvest vanilla structure points" idea below), let Modern permit a curated few (ancient cities
      deep down, trial chambers, the odd shipwreck/ruined portal) to blend with CityWorld's own.
  **Why this shape:** most of the piecemeal "what's left" polish (building-height cap, deepslate ores,
  new trees, modern cover) is really *facets of the Modern style*, so doing them under one style banner
  is cleaner than one-off global changes — and it keeps a pixel-faithful `CLASSIC` for people who want
  the original. Mechanically it rides the P8 style machinery already in place (a `WorldStyle` value +
  `validateSettingsAgainstWorldStyle` + provider `loadProvider` switches + a `world_preset`), plus the
  P7 datapack settings for the knobs. **Decisions to make with the owner:** does `MODERN` become the
  literal codec default (changes new-world behaviour) or just the top preset; how far to push vanilla
  structures; and whether "Modern" is one style or a family (Modern + Modern-Sparse, …).

- ~~**Let players write their own villager names, street names and mob lists.**~~ **Done (2026-07,
  P7).** It was re-attaching a reader, not new design — exactly as predicted: the nine `OdonymProvider`
  name lists and the ten `AbstractEntityList` mob bags now come from the `naming`/`mobs` groups of the
  `cityworld:world_settings` datapack, each defaulting to empty = "keep the compiled list" (upstream's
  `getNames` fallback). Mob-name validation (unknown → log-and-skip) came along via
  `EntityType.of(String)`. The datapack mechanism the note guessed at is exactly what shipped.

- **Harvest vanilla structure placement points as city anchors.** Right now the generator
  *suppresses* all vanilla structure sets (villages, mineshafts, trial chambers, …) so CityWorld
  owns the chunk. Distant-future idea: instead of only discarding them, read where vanilla *would*
  have placed structures and use those points as anchors to seed CityWorld content — e.g. drop a
  landmark building, a plaza, an underground vault, or a themed district at a would-be village /
  trial-chamber location. The placement machinery already computes good spots; we'd be repurposing
  them as hints rather than throwing them away.

  **Considerably more approachable since 2026-08-27:** `createState` now builds a real, correctly
  seeded `ChunkGeneratorStructureState` instead of an empty one, so the placement maths being read is
  live rather than zeroed.

  **Owner's steer (2026-08-28): fill those anchors from *schematics*, not new lot classes.** A
  `village/` folder, an `outpost/` folder and so on; a spot rolls against the matching folder, and
  **falls back to generating normally if the folder is empty or the roll comes up short**. That gives
  server owners a drop-in way to theme the anchors — the schematics pipeline already supports a
  drop-in folder — without a code change per structure type. *"One to think on."*

  **⚠ The open question is footprint.** CityWorld plans in whole chunks and a lot has to know its own
  shape before it builds; a schematic's dimensions are only known once it is read. So this needs a
  decision about who adapts to whom: index the folder up front and pick a schematic that fits the lot,
  reserve a lot group big enough for the biggest schematic in the folder, or let a schematic claim
  neighbouring chunks the way the hospital campus does. Worth settling *before* writing any of it —
  it is the difference between a small feature and a replanning change.

- **Teach interiors what furniture *is*, via datapack (owner, 2026-08-28).** Today `Support/Furniture`
  knows a fixed vocabulary of blocks. The idea: name the *roles* instead — `chair`, `table`,
  `bookshelf`, `lighting`, `wall_decor`, `tabletop`, `bed`, `furniture` — so blocks can be added to a
  role and pulled out of it from a pack, exactly as the build palettes work now.

  **This is timely.** 26.3 reportedly adds **cushions** (a seat), **straw beds** (a bed) and **concrete
  and wool steps** (more chairs) — three new blocks that would slot into three existing roles with no
  code at all. Note the same 26.3 change is *also* the palette hazard already logged in queued item #4:
  wool and concrete stairs are a gift to the furniture vocabulary and a menace to the wall palettes,
  which assume full cubes. One drop, two opposite consequences — check both on day one.

  **⚠ Checked against 26.3-snapshot-10 (2026-08-28) — both motivating examples have a catch.**
  Cushions are **entities** (sittable, `BlockAttachedEntity`), so no block tag or data map can place
  one; `straw_bed` is **not** in `#minecraft:beds`. Conclusion: the roles must be our own
  `cityworld:furniture/*` tags rather than aliases of vanilla's, because vanilla tags describe what a
  block is made of, not what it is for. Details in "26.3 reconnaissance" above.

  **⚠ Tags alone are not enough, and this is the crux.** A tag says *what a block is*, not *which way it
  faces*, and furniture is meaningless without orientation — a chair faces a table, a wall decoration
  faces into the room. That is what the earlier "needs real feature work" note in queued item #5 was
  getting at. **The mechanism that does solve it is NeoForge *data maps*** — `DataMapType`, attachable
  to registry entries from a datapack (already visible in `HolderLookup.RegistryLookup.getData`). A
  data map can carry per-block facts a tag cannot: which property holds the facing, whether the block
  seats an entity, how tall it sits, whether it wants a wall behind it. **So the owner's instinct that
  this should be datapack-driven is achievable — it is just data maps rather than tags.** Worth a spike
  on one role (`chair`) before committing to the whole vocabulary.

## Structure integration — SOLVED by emulating the beard (2026-09-22)

**Status: ON by default** (`-Dcityworld.structurepad=false` disables it). Measured 745 of 745 columns
seated exactly on their piece's own declared support level, 0 buried; with it off, 70.4% and 32.4%
buried, hanging by up to 17 blocks. `CityWorldChunkGenerator.PAD_ENABLED` carries the full table.

**What it was.** Villages declare `terrain_adaptation: beard_thin` and
`project_start_to_heightmap: WORLD_SURFACE_WG`: vanilla projects the start to the heightmap once, then
bends terrain to every piece via `Beardifier` during noise generation. CityWorld lays its own terrain
and never runs `Beardifier`, so only the first half ever happened — hence houses in mid-air. A desert
pyramid was fine all along because a `ScatteredFeaturePiece` re-levels ITSELF
(`updateHeightPositionToLowestGroundHeight`); it is excluded, exactly as `forStructuresInChunk` does.

**The field that made it work:** `PoolElementStructurePiece.getGroundLevelDelta()`. The reference level
is `box.minY() + groundLevelDelta`, per piece. Two attempts aimed at `box.minY()` and could not have
worked for any constant, because the delta varies per piece. It was never a constant to tune; it was a
field to read.

**⚠ Every figure in the section below predates `fd9ab12b`** and is skewed: `is_solid` substring-matched
its thin-block list, so `grass_block` and `snow_block` — the two commonest ground blocks in a snowy
taiga — counted as NOT SOLID. The narrative of how the measurements went wrong is kept because the
traps are real; the numbers in it are not to be quoted.

### ⚠ The taper is a LENGTH, and one chunk is the pipeline's ceiling (2026-09-23)

**An earlier version of this section said a wider taper "removes the gradient". That was the wrong
mechanism and is withdrawn.** The blend is

    nearest = dist / taper;  ease = nearest*nearest*(3 - 2*nearest);  // smoothstep
    target  = blended + (natural - blended) * ease;

so `taper` is the **length of the transition**. A bigger taper does not flatten the curve, it
*stretches* it: at taper 124 a column a whole chunk out still has `ease = 0.026`, i.e. it sits at 97%
of the structure's level. That is a plateau, not a slope — the flat white dome the owner photographed
under Cataclysm's frosted_prison (`clearance: 8` -> taper 124). The taper was never inverted; 124 was
simply far too long.

**One chunk is the hard ceiling, and it is the chunk pipeline's, not a taste decision.** The pad runs
inside `fillFromNoise`. `WorldGenRegion.getChunk` serves a neighbour only at the status its step
declared for that chessboard distance, and `ChunkPyramid` gives NOISE:

    .addRequirement(ChunkStatus.STRUCTURE_STARTS, 8)
    .addRequirement(ChunkStatus.BIOMES, 1)

`StructureManager.startsForStructure` asks for `STRUCTURE_REFERENCES`. At distance 0-1 the available
status is BIOMES, which is *after* structure references, so the read succeeds. At distance 2-8 it is
only STRUCTURE_STARTS, which is *before*, so the read throws `ReportedException: Exception generating
new chunk`. Reaching two chunks means padding at a later status, and padding after terrain is drawn
from the plan is the exact bug this feature exists to fix.

**Measured, and it is a textbook silent failure.** A first cut used a radius of 2. Every padded chunk
threw, `padPlanForStructures`'s own catch swallowed it, and the probe logged 59 `PLANPAD ... FAILED`
lines while producing terrain that looked like a working build. Grep any probe log for `FAILED`
before believing a shape.

**What one chunk buys, which is the actual fix.** Before this, a chunk OUTSIDE a structure's bounding
box got no pad at all — that is what put a sheer drop at the box edge (owner: *"others still a bit
showing sheer drops - i think we need to use at least one more chunk"*). Now the ring around the box
is padded too, with a 16-block taper, so the ease reaches 1.0 before it runs out of chunks to work in.
A longer taper with the same one-chunk reach would be strictly worse: the ease would still be
mid-curve at the ring's outer edge and would leave a step there instead of at the box edge.

`clearance` no longer touches the taper at all. It still does its other job: `StructureReservations`
keeps the city that many chunks away.

### The worldgen stall: measured, then the instrument removed from the jar

**What it was.** Chunks stopped arriving for up to a minute near a Cataclysm structure. Diagnosed from
the code twice and fixed twice, and **both fixes were wrong**: first the reservation scan (memoised
2026-09-22, and "measured in game" written into the javadoc on the strength of the symptom seeming to
go away), then the carve's cubic loop — an A/B against a control measured that as noise
(`ancient_city`, 96 pieces, 120 chunks: 125 ms/chunk before, 117/142/158 after).

**What it actually is**, from the owner's own machine with Cataclysm installed:

    plan.build   98652 ms    207 calls   mean 476.58 ms   worst 71557 ms
    plan         71029 ms   4000 calls   mean  17.76 ms   worst 61923 ms
    draw         36478 ms   4000 calls   mean   9.12 ms   worst    171 ms
    plan.nature   8260 ms    208 calls   mean  39.71 ms   worst     88 ms
    reserve       2125 ms 492863 calls   mean   0.00 ms   worst     36 ms
    carve          184 ms   4000 calls   mean   0.05 ms   worst      6 ms
    pad             87 ms   4000 calls   mean   0.02 ms   worst      2 ms

**One `context.populateMap` took 71.5 seconds** and took the server thread with it ("Can't keep up!
Running 77951ms or 1559 ticks behind"). It is an OUTLIER — the mean is 477 ms — not uniform slowness.
Reservation is 2% and the carve 0.2%, so both earlier diagnoses are dead. Placement tries are already
bounded (`maxPlaceTries` 16 plus two exhaustive 10×10 scans), so which line inside `populateMap` runs
away is **still unknown**. A watchdog that dumped the stack of any phase still running after 5 s was
built and proved on a positive; it never got a run with a real stall before being removed.

**⚠ The instrument is NOT in the shipped jar, deliberately.** `Support/Timings` was off unless
`-Dcityworld.timing=true` and only ever logged — but CurseForge rejected 5.7.0 and 5.8.0 over
flag-gated code, because a reviewer greps the shipped bytecode, not the flag guarding it. Owner,
2026-09-23: *"gate out that diagnostic, we got but by one before - and although its just timeing - no
need to trigger people or bots looking for 'hidden' code."* To bring it back for a debugging session,
restore it from git history — it is one new file plus six call sites in `CityWorldChunkGenerator`,
`CityWorldGenerator`, `StructureReservations` and `ShapeProvider` — and strip it again before shipping.

**Two things it proved that are worth keeping.** A detector polling every 2 s cannot see a phase that
starts and ends inside one gap: its first run produced zero dumps with nothing broken, and only a
tunable poll interval at 25 ms proved it worked at all. And the self-test's 42-minute runtime, which
had been suspected as a pad regression, turned out to be the local test packs — with `run/mods`
emptied it is 16m47s, and CI's `run/mods` is empty anyway because `run/` is git-ignored.

### The stall, found and fixed (2026-09-23 evening)

**It was never an outlier.** The owner's own logs answered the first question before any code was
read: run 5 had `plan took 79059 ms at chunk 9,169` and run 7 `plan.build took 71557 ms at chunk
0,160` — the **same platmap** (origin 0,160), on the same seed (`839526485548327865`, reused across
his saves), stalling to within 10% both times. Also in run 7: `plan took 61923 ms at chunk 24,190`
on a worker — a *different* platmap, which was waiting, not planning (see the second fix). A stall
that reproduces on one platmap is deterministic, and deterministic means it can be probed.

**Reproducing it without Cataclysm's code.** The stall needs Cataclysm's reservations, and its jar
(like every code mod in the owner's instance) carries SRG-named mixins that cannot apply in a
named-mappings dev runtime (`@Shadow method m_258073_ ... was not located`). Two things stood in:
a datapack-only jar carrying Cataclysm's eleven `structure_set` JSONs and `*_avoid` tags verbatim,
with each structure stubbed to a `minecraft:jigsaw` over a one-element empty pool (a pool with NO
elements throws `Bound must be positive` in `getRandomTemplate` — cost one run); and a named
transcription of `cataclysm:cataclysm_random_spread` (vanilla random_spread plus a
`super_exclusion_zone` over a *tag* of sets), registered under the `cataclysm` namespace from a
debug class in the 1.20.1 worktree. Both were deleted after the run; the recipe is here in case it
is needed again. `RESERVE: 11 of 13 possible sets kept` with the same clearances as the owner's log
confirmed the reservations matched. Control run (no Cataclysm): platmap 0,160 plans in **908 ms**.
With the stand-in: **37,669 ms**, and the watchdog dumped the same stack every 3 s for 37 s:

    UrbanContext.fillOutBuilding -> addToBigBuilding -> GovernmentBuildingLot.newLike
      -> PlatLot.<init> -> ShapeProvider.getCachedYs -> TraditionalCachedYs.<init>
      -> ShapeProvider_Normal.findPerciseY -> OctaveGenerator.noise

**The bug.** `fillOutBuilding` is upstream's flood fill for a multi-chunk building: if the lot is
empty, add a copy of the building there and recurse to `x+1` and `z+1`. `setLot` refuses a chunk
that `isStructureReserved` — and returns false, and leaves the chunk **empty**. The flood ignored
the result. So a reserved chunk stayed a valid target, and every monotone path through the reserved
region re-entered the same chunks, each visit paying for `newLike` — a full `PlatLot` construction,
which is 256 columns of octave noise. The number of monotone lattice paths across a k-chunk block
is binomial in k; the acropolis's clearance of 12 reserves a 25-chunk square, so a platmap it covers
gets tens of thousands of visits. Reservation itself (2%) and the carve (0.2%) were never the cost;
they were the *trigger* that made a refused lot exist. That is why both code diagnoses were wrong:
neither started from "which chunk".

**The fix** (`UrbanContext`): `addToBigBuilding` checks the reservation before building the lot
and returns `setLot`'s result; `fillOutBuilding` stops where a lot cannot be placed. A/B on the
same seed, platmap, and reservations: **37,669 ms → 1,040 ms**. The plan changes only in platmaps
where a lot was refused — which were exactly the ones taking a minute — because the RNG is
consumed once per visit and the visits are gone. Upstream's other oddity in that method (it rolls
`oddsOfFloodFill` rather than the decaying `theOdds` it was passed) is left alone: changing it would
alter every world.

**The second fix** (`CityWorldGenerator.getPlatMap`): planning used to run inside
`ConcurrentHashMap.computeIfAbsent`, i.e. under the map's bin lock. That is what turned one slow
platmap into a stalled server: a resize has to lock every bin, so a 71 s mapping function stalls
every other writer — the worker planning 20,190 waited 62 s, and the server thread behind it.
Planning now happens outside the map, behind a per-key `CompletableFuture` that later askers join.
Reasoned rather than measured, but it removes a documented contract violation (`computeIfAbsent`'s
mapping function "must be short and simple") at no behavioural cost.

**The instrument is stripped again** — `grep -r Timings src` reads 0 — per the rule above. Restoring
it is still a checkout of the five files from `4671737d^`.

### ⚠ Structures larger than vanilla's own bound cannot be fully bearded

`Beardifier.forStructuresInChunk` asks only for the CURRENT chunk's starts, and vanilla bounds a
jigsaw structure at `MaxDistance(128)` — 8 chunks from centre. `StructureManager.startsForStructure`
reads references from a chunk at `STRUCTURE_REFERENCES` (radius 1 at NOISE) and then resolves each
start from its ORIGIN chunk at `STRUCTURE_STARTS` (radius 8). For a vanilla-sized structure the origin
is therefore always in range.

Cataclysm's `frosted_prison` is 174 blocks across, about 11 chunks, and we opted it into bearding via
`structure_fit`. Chunks at the far end sit more than 8 from its start chunk, so they **cannot resolve
their own structure** and get no beard at all — the owner's "perfect 3 sides, not so good the 3rd",
and the repeated `Requested chunk : -212 664 / Region bounds : -217 647 | -201 663` errors in his log,
where `-212,664` is that prison's start chunk. The one-chunk gather makes the boundary slightly worse:
a chunk inside the box at distance 8 resolves, the ring chunk one further out asks at 9 and fails.

**Accepted as-is** (owner, 2026-09-23). The fix, when it is worth doing, is not to read further —
the region will not serve it — but to sidestep it: `StructureReservations` already computes WHERE a
structure will be, deterministically from the seed, with no chunk loading at all and at any distance.
Levelling the reserved area toward the structure's projected start height would blend the whole
footprint including the far edge, at the cost of one level for the whole structure rather than
per-piece. Replicating jigsaw assembly to recover real piece boxes is the alternative and is not worth
it across six Minecraft versions.

### The acropolis gets NEITHER — owner's call, 2026-09-23

The three-way choice above (beard / carve / neither) was settled for Cataclysm's acropolis by trying
two of the three in game, in order:

1. **Beard** (`"beard": true`) built a 40-block column of badlands strata up into a floating structure.
2. **Nothing** left its bounding box punching a rectangular void through a hillside.
3. **Carve** (`#cityworld:carve_cavern`) fixed that, then produced three faults of its own, each
   found by the owner and each fixed: the seabed dug out from under it (two-pass, standing structures
   carve only above ground), the water column deleted in an ocean (start above `max(ground, sea)`),
   and a 10-block halo chewing into a hillside (no halo for a standing structure).
4. After all three fixes it **still** cut a flat rectangular face into a hill, and this one has no fix:
   the carve clears the piece BOUNDING BOXES, and a jigsaw box is a rectangle far larger than the
   build inside it. Wherever that rectangle meets a hillside above the waterline, the hill goes.

So it is **neither** — removed from `carve_cavern`, no `beard` flag, `terrain_adaptation: none` of its
own. Terrain now simply stays where it is and the structure's lower parts sit embedded in it. Owner:
*"in this case the bottom will look find embedded - so for acropolipse -carve nothing"*.

**The general rule this leaves.** A carve is right for something ENTOMBED, where the box is underground
anyway and clearing it opens a cavern nobody sees from outside. For anything standing in the open,
clearing a rectangle reads as a chunk error — the same phrase already recorded in `carveForStructures`
for the same reason. `clearance: 12` stays, so the city still keeps its distance.

The two-pass split and the halo/waterline rules stay in `carveForStructures`: they are correct for any
other tagged structure that turns out to stand rather than be buried.

### ⚠ The pad must never dig below the waterline

CityWorld floods every column it plans below sea level, so a pad that lowers ground onto a buried
piece's floor does not open a hollow — it fills with water. Measured on the owner's save, 2026-09-23:
a `cataclysm:cursed_pyramid` start in chunk 22,178 left a trench 8 blocks wide with its floor at y49
and 14 blocks of standing water in it, hard against the pyramid, with `smooth_sandstone_stairs`
terracing at y71 on one side and flat desert at y64 on the other. The owner spotted it from the ground
and called the rule before the measurement did: *"anything below sea level is water - means that we
dont need to dig any pits or mess with anything below the land level."*

`target` is now clamped so the pad never lowers a column below `seaLevel + 1`. Cutting into a dune
above the waterline is still allowed; drowning it is not.

### ⚠ A floating structure wants a CLEAR, not a FILL

Cataclysm's acropolis floats. Bearding it built a 40-block column of badlands strata up into it;
removing the beard left its bounding box punching a rectangular void through nearby hillsides. Neither
is right, and the mechanism for the right answer already existed: `#cityworld:carve_cavern`
(`carveForStructures`) clears the box plus a halo — `structureCarveHalo` 10 out, `structureCarveHaloUp`
6 up — and **never** digs below a piece, so nothing is left hanging. Acropolis joined the tag beside
`minecraft:bastion_remnant`. Owner's diagnosis, which was the whole fix: *"it needs a clear but not a
fill"*.

So the three-way choice for any structure is: **beard** (fill up to the piece floor, for things that
sit on the ground), **carve** (clear, for things that hang above it), or **neither** (for things that
level themselves, like `ScatteredFeaturePiece`).

### ⚠ The default clearance must never reach the taper

`beardRadiusFor(DEFAULT_CLEARANCE = 5)` is 76. Feeding an **undeclared** structure that default made
every village gather pieces with `isCloseToChunk(pos, 76)` instead of 12 — a 6x radius, ~40x the area,
beards per chunk from 11-16 up to 32-40, and the column loop runs once per beard per column. It timed
the self-test out at 1800s and is the best candidate for the minute-long in-game stall. Only a
structure that DECLARES a clearance may ever get a wider radius; an undeclared one gets `BEARD_RADIUS`
exactly.

### Superseded: the pad, and the ways a measurement lied

**Status: the pad is written, measured, and GATED OFF** (`-Dcityworld.structurepad=true` to enable).
Reservation is separate and stays on: terrain is kept clear around structures either way. The full
numbers live in `CityWorldChunkGenerator.PAD_ENABLED`'s javadoc; this is the narrative.

**The goal** (owner's, verbatim): *"use a combo of making cityworld avoid planning into structure
areas — so that whats left is just terrain. And then that's 'safe' to carve up and smooth and padd as
much as needed to look good and let stuctures place."*

**Where it landed.** Pad OFF vs ON, same seed and box, buried builds excluded: terrain measurably
improves (enclosed natural air 37.0% -> 30.2%, lid-like crust 3.2% -> 1.6%) but floating pieces do
not (4+ tail 48 -> 45, flat) and the worst house gets WORSE (x1266 `spruce_log`, 8 blocks -> 11,
spreading to x1268..1272). Terrain better, houses no better, worst one worse — so it is off.

**The real fault is placement, not shaping.** `getBaseHeight` hands vanilla ONE Y for a whole village
start; CityWorld terrain varies roughly +/-10 across that footprint, so edge pieces hang however well
the ground is shaped. With the pad OFF, x1266,-751 is a `spruce_log` at y87 **with snow on top of it**,
six blocks of open air, then real ground at y80 — decoration painted a surface onto a log in the sky.
An earlier note here recommended levelling to the start's reference plane; that is **withdrawn**, because
the offset data (median 2, p10 0, p90 2) says the plane is already about right for the bulk.

### The four false measurements, in order, because each cost a cycle

1. **Enclosed-air scans counted house interiors and caves.** A room is also "solid above, air, solid
   below". `region_voids.py` read ~50% of columns in the village footprint whether the pad rewrote
   blocks or the plan, because the confound dominated the signal. The quoted 28.5% and 50.8% were never
   measurements of the fault. Fix: `--natural` (ceiling and floor both natural ground) plus
   `region_crust.py`, which separates a cave (metres of stone above) from a floating lid (1-3 blocks).
2. **No control existed.** Padded terrain turned out to be equal or BETTER than untouched terrain on
   four 441-column boxes — the ~50% was baseline. Three earlier attempts at a control all landed on flat
   ground and produced nothing usable. **A cavity count without a control box is uninterpretable.**
3. **The void scan is blind to the opposite fault.** It hunts ENCLOSED air; a house floating over open
   ground has air all the way down, so four clean-ish scans said nothing was wrong while the owner
   opened the same `.schem` in Schemy and saw floating houses in one look. Hence
   `scripts/region_floating.py` — **run the two together, never one instead of the other.**
4. **The floating scan counted mines as structures.** Lowest build block within 20 of the surface caught
   CityWorld's own mine and sewer works under intact ground; excluding buried builds cut the denominator
   from 3872 columns to 1000. An 18-block "regression" blamed on the second pad attempt was x1240,-760:
   a `copper_grate`/`copper_chain` mine cap under 15 blocks of stone. Every floating figure quoted before
   that fix (57.1% / 54.2% / 48.1%) is void.

**And a benign population that ate two hypotheses.** With the pad OFF, 1889 of 3860 build columns
already sit at an offset of exactly 2 — a structural bimodal at 0 and 2, two kinds of
lowest-build-block. Two explanations were built on that uniform 2 and both were falsified. **Only the
4+ tail is the fault.**

**Tooling gotchas earned here.** `cmd | tail -15 && echo OK` reads *tail's* exit status, so three
branches reported `COMPILE OK` while Gradle said `BUILD FAILED`; use `set -o pipefail` and print the
status. And a patch script whose anchor does not match exits without editing, after which the next
`BUILD SUCCESSFUL` is about the **unchanged** file — make the edit assert, and check both.

**If resuming:** the pad code and its notes are intact behind the flag. The open problem is vanilla's
single-Y-per-start placement, not the ground under it. Measure with `region_floating.py` +
`region_voids.py --natural` + `region_crust.py` together, always against a pad-OFF control on the same
seed and box.
