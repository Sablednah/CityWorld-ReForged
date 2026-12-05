# Yuushya Townscape in CityWorld: survey and plan (1.21.1 first)

*Survey and plan, 2026-12-04, on the owner's ask ("is this easy to support? ... looks like a good fit for cities";
then "yes plan yuushya support on 1.21.1"). Nothing is built. Every fact below about the mod was read from its 2.3.0
jars (Modrinth `yuushya-townscape`: NeoForge 1.21.1, NeoForge 26.1, Forge 1.20.1), not from its wiki, and nothing
of it has been run in game yet. The jars are in the session scratchpad `yt/` (download again from Modrinth if it
has been cleared).*

## 0. The mod, in facts

| | |
|---|---|
| Mod id | `yuushya` |
| Builds (2.3.0, 2026-04-24) | Forge 1.16.5–**1.20.1**; NeoForge **1.21/1.21.1** and **26.1–26.1.2**; Fabric to 1.21.1 (26.3 Fabric only, an rc). **No build for 1.21.2–1.21.11, 26.2 or NeoForge 26.3.** The 1.21 jar declares `minecraft [1.21,)`, so it may load on 1.21.11: untested |
| Needs | Architectury (`[13.0.2,)` on 1.21.1, `[9.2.14,)` on 1.20.1; none declared on 26.1). Its guide also asks for a connected-textures mod and its resource pack; the jar carries three optional built-in packs. Whether the look is right without them is a Stage 0 question |
| Blocks | 5,773 block ids, **the same 5,773 on all three versions read** (so one set of tag files serves every line). About 1,400 are named by hand; the rest are 73 shape templates (`pole`, `couch`, `bench`, `park_bench`, `office_chair`, `shelf`, `stairs`, `slab`, `fence`, `handrail_*`, `hanging_light`, `ring_light`…) times a material |
| Block entities | **None.** Every block is a plain block state. The only entity is the seat a chair makes |
| Worldgen, structures, loot | None (45 building templates are placed by hand with an item) |
| Its own tags | `yuushya:groups/<group>` (17), `yuushya:templates/<template>` (73), `chairs`, `plants`, `windows`, `interact_able` |
| Licence | Code MIT; art CC BY-NC-SA 4.0. CityWorld names its blocks in tag files and copies nothing of it |

**Its block states.** 3,687 blocks have `facing` only and 167 no property: those can be placed as they are. The
rest carry one of these, and each is a thing the plan has to handle on purpose:

| Property | Blocks | What it is | What CityWorld must do |
|---|---|---|---|
| `form` (2 to 8 values) | 547 | a variant picked by the player (a sign's picture, a TV's screen, a lamp's arm) | `vary: ["form"]` in the furniture map picks one by position |
| `pos` left/middle/right/none | 536 | which piece of a run it is (benches, couches, windows, showcases), worked out from its neighbours when one changes | worldgen writes no neighbour updates: set it, or leave `none` (the stand-alone model) |
| `pos` bottom/middle/top/none | 95 | a piece that spans cells **upward** or along (fridges, vending machines, block cars, the motorcycle): the model is on one cell, the others are blank | a `layout` in the furniture map with `props` on each cell |
| `xpos`/`zpos`, `front`/`back`, `shape`, `face`, `ypos` | ~400 | table tops that join, fences, couch corners, ceiling/wall/floor lights, window frames | per family: see the stages |

Decorative classes have no collision (plants, windows, small clutter). Lights, poles and cars do.

## 1. What fits where

| Yuushya | Examples | CityWorld surface | Stage |
|---|---|---|---|
| Seats and tables | `classroom_chair`, `gaming_chair`, `monobloc`, `office_chair_*`, `bar_stool_*`, `couch_*`, `cushion_armchair_*`, `stone_table`, `marble_table`, `average_table_*`, `classroom_desk` | `furniture/chair`, `table`, `sofa`, `desk` | 1 |
| Storage and bathrooms | `bookshelf_*`, `shelf_*`, `display_cabinet`, `glass_showcase`, `toilet`, `sink`, `mirror` | `furniture/bookshelf`, `shelf`, `cabinet`, `toilet`, `sink`; `decor/wall` | 1 |
| Appliances | `refrigerator`, `freezer`, `microwaver`, `gas_stove`, `washing_machine`, `tv`, `old_tv`, `mounted_tv`, `monitor*`, `laptop`, `pc_case`, `ceiling_fan`, `printer` | `furniture/fridge`, `freezer`, `microwave`, `stove`, `tv`, `computer`, `ceiling_fan`; `decor/desk` | 1 (two-cell ones: 2) |
| Tabletop and kitchen clutter | `coffee_machine`, `blender`, `kettle`, `mug`, `plate`, `books`, `globe`, `telephone_0`, `desk_lamp_*`, `pizza`, `sushi_set`, `hot_pot` | `decor/surface`, `decor/desk`, `decor/feast`, `decor/stove_top`, `furniture/lamp` | 1 |
| Floor and wall decoration | `porcelain_vase`, `easel`, `guitar`, `water_dispenser`, `painting_0`…`11`, `calendar`, `blackboard`, potted ferns | `decor/floor`, `decor/wall` | 1 |
| Ceiling lights | `modern_lamp_ceiling`, `round_ceiling_lamp`, `hanging_light_*`, `fluorescent_lamp`, `strip_light` | `decor/hanging_light` (`face=ceiling` set by `props`) | 1 |
| Building materials | `red_bricks`, `black_bricks`, `pale_bricks_*`, `*_worn_concrete`, `reinforced_concrete`, `smooth_stonetile`, `marble*`, `*_framed_planks` | `build/modern_stones` and friends, or the per-part palettes | 1 (a taste call: decision 2) |
| Road surface | `asphalt`, `road_marking_0`…`7`, `road_marking_arrow_*`, `pedestrian_crossing_forward_line`, `tactile_paving` | `fittings/road` + the road kit | 2 (the kit finds pieces by NAME: `<surface>_broken_line`, `_crosswalk`, `_manhole`; Yuushya's names differ) |
| Street lights | `road_light`, `street_light`, `medieval_street_light*`, on `pole_*` / `utility_pole` | `light/street_lamp` | 2 (a pooled lamp is one block stacked the post's height; Yuushya's is a pole with a head whose model overhangs) |
| Street furniture | `fire_hydrant`, `recycle_bin_0`…`5`, `street_phone`, `mailbox`, `newspaper_box`, `cone`, `crash_barrel`, `bicycle_stop`, `vending_machine_*`, `park_bench_*` | `cityworld:spawn` files (`at: outdoors`) today; kerb-side places need 7.4's `sidewalk` | 2, better in 3 |
| Road signs and signals | `traffic_sign_0`…`18`, `direction_sign_*`, `traffic_lights_0`…`4` | RoadLot's signs (today: Macaw's by name, or Immersive Vehicles' poles through `cityworld:pole_signs`) | 2 |
| Block-built vehicles | `car_<colour>_part_a`/`_b`, `truck_*`, `electric_motorcycle`, bicycles | car parks and kerbs (`roads.vehicles`), as CityWorld's own block cars are | 2 |
| Shops | `goods_shelf_*` (19 kinds: milk, wine, books, snack…), `checkout_computer`, `digital_payment`, `shopping_cart`, `hanging_goods*`, `magazine_shelf`, `menu`, `clothes_showcase` | shop interiors by trade, mall units | 2 |
| Garages and gas stations | `scroll_door_0/1`, `gas_pump`, `traffic_sign_gas_pump` | `fittings/garage_door`; the gas stations' pump hook | 2 |
| Windows and roofs | `<colour>_windows_*` (30, with `pos` and `ypos`), `roof_*`, `roof_ridge_*`, `venetian_blinds_*` | `fittings/window`, `fittings/roof` | 2 (both join by neighbour) |
| On the walls outside | `air_conditioning_condenser` (and `rusty_`, `meshed_`), `ventilator`, `satellite_dish`, `cctv_camera`, `pipe_*`, `soot_pipe_*`, `burglar_mesh`, `sign_0`…, `small_poster_*`, `mini_banner_*`, `lengthened_rain_shed_*` | spawn files at `facade` | 3 (the hook is in 7.4, 1.21.11 only today) |
| Over the street | `utility_pole`, `utility_pole_cross`, `wire`, `voltage_transformer`, `*_utility_service_drop` | spawn files at `overstreet` / `sidewalk` | 3 |
| Plants | `plants` tag (26), `big_*_leaves`, `mounted_fern_pot_*` | `farm/flowers`, park beds, `decor/floor` | 1 (survival rules to check) |

## 2. The stages

### Stage 0: a test bed, and four measurements (no shipped change)

1. `mc1.21.1/run/mods`: Yuushya 2.3.0 and Architectury 13.x for NeoForge 1.21.1 (both git-ignored). Self-test with
   them loaded and nothing else changed: it must PASS (a mod that adds 5,773 blocks to `mineable/*` should move
   nothing, and this proves it).
2. **Does it look right without the resource pack and the connected-textures mod?** One client look (the owner's
   `1.21.1` instance, or the Vivo machine): a showroom of twenty blocks. This decides what the docs tell players
   to install.
3. **Which way does `facing` point, per family?** The furniture mods disagree with each other and with
   themselves, and a wrong offset seats everyone with their back to the table. Measured by script from each
   model's geometry (the variant with no `y` turn, where the backrest or the screen sits), then checked on the
   showroom. One number per family goes into the furniture map.
4. **Does a run join by itself?** Place three `bench_*` in a row through CityWorld's `reconnect` and read their
   `pos` back from a probe. If the mod's own `updateShape` gives left/middle/right, runs cost nothing; if not,
   CityWorld sets `pos` from a short table.
5. ~~Try the 1.21.1 jar in the 1.21.11 dev bed.~~ Answered without running it: it cannot load there (section 6).

### Stage 1: pools only. No CityWorld code; works with the released 7.3.1

Generated files, all with `"required": false` entries so a world without the mod is untouched:

- `data/cityworld/tags/block/furniture/*.json`, `decor/*.json`, `farm/flowers.json`, `build/*.json`: the rows marked
  1 above.
- `data/cityworld/data_maps/block/furniture.json`: `facingOffset` per family (Stage 0.3), `vary: ["form"]` for
  the blocks with pictures or screens, `props` where the default state is not the stand-alone one
  (`face=ceiling` for a ceiling light, `pos=none`).

Written by a new `scripts/gen_yuushya_tags.py` from ONE table (role, the hand-picked block ids or a template name
with the materials wanted, offset, props). It takes the Yuushya jar's path only to **check** that every id it is
about to write exists, and it never scans an instance (the trap `gen_furniture_tags.py` has: a full run drops
pools). Its output is committed, as the Macaw's tags are.

**Curated, not wholesale.** A pool's entries weigh the same, so 129 `couch_*` would bury every other sofa in the
game. Each role takes a handful: the materials that read as a city (concretes, woods, wools), not all of them.
Target: with Yuushya installed about one piece of furniture in three is Yuushya's (decision 2), measured by
probe.

Done when: diagnostics name no empty pool; a probe of a lowrise, a highrise and a house district tallies
Yuushya blocks in every role it was given; nobody faces a wall (the showroom, then the owner's look);
self-test PASS with the mod, and PASS with plans unchanged without it.

### Stage 2: the pieces that need a little code

Each is small, and each is a hook any pack could use, in the manner of the cyberpunk work. In the order I would
build them:

0. **Hanging lights read the furniture map.** `SupportBlocks.setHangingLantern` places a light with the game's
   `hanging` property and nothing else, so a block that is told floor, wall or ceiling by `face` (Yuushya's 92
   hanging and ring lights) came out `face=floor` (probe, 2026-12-04). One line: apply the block's `props` there.
1. **Tall and long pieces through `layout`.** Fridges, vending machines, washing machines: `pos` bottom/top cells
   with `props`. No code if the furniture map's `layout` already carries per-cell `props` for a non-index
   property (it does for beds); a test, then entries.
2. **Shops that sell things.** `goods_shelf_<kind>` by shop trade (a grocer's milk and jam, a bookshop's books and
   magazines, a kitchenware shop's pans), `checkout_computer` on the counter, a `shopping_cart` by the door. A
   pool per trade (`cityworld:shop/<trade>/shelf`, empty as shipped) read where a shop's shelving is drawn (the
   store rooms draw the shelves; `ShopFitter` stands the counter and the job block: find the seam first). This
   is the part players will notice most.
3. **A road kit by table.** `RoadKit` finds a surface's pieces by name. Add a data file a pack can ship,
   `cityworld/road_kit/<surface>.json`, naming the pieces outright (line, dashed line, crossing, arrows,
   manhole, kerb), so `yuushya:asphalt` gets `road_marking_*`, `pedestrian_crossing_forward_line` and
   `road_marking_arrow_*`. The existing by-name rule stays as the fallback.
4. **Street lamps as a post and a head.** `light/street_lamp` stacks one block. A second pool pair,
   `light/street_lamp_post` + `light/street_lamp_head` (the head turned to the road), drawn by the same code that
   stands the fence-and-lantern post.
5. **Street furniture on the pavement.** Spawn files for hydrants, bins, phone boxes, mailboxes, cones at
   roadworks, bicycle stands. With 7.3.1 only `at: outdoors` exists (anywhere on open ground); the kerb-side
   places are 7.4's. So this item is worth doing after Stage 3's port, or together with it.
6. **Block cars.** `car_<colour>_part_a/_b` and the motorcycle as entries in what `ParkingLot` and the kerb
   draw, beside CityWorld's own block-built cars. They are multi-cell `pos` pieces: read how the two parts sit
   before promising this one.
7. **Road signs and traffic lights**, `scroll_door` garage doors, `gas_pump` at the gas stations, windows and
   roofs. Each is a pool that exists already and a joining rule to measure; windows (`pos` and `ypos` both)
   are the fiddliest and go last.

### Stage 3: what waits for 7.4 on 1.21.1

The hooks that make a city wear this mod on the OUTSIDE were built for the cyberpunk mod on `hooks-7.4`, which is
1.21.11 only so far: spawn kinds `facade`, `sidewalk`, `alley`, `roof`, `overstreet`, `row`/`stack`/`run`,
`structure`, palettes by district, a look. With them, and no further code:

- air-conditioner condensers, ventilators, satellite dishes, CCTV cameras and pipe runs up the backs of
  buildings; posters, banners and shop signs on the fronts; rain sheds over doors;
- utility poles down a street with wires strung across it (`overstreet`);
- kerb-side furniture where it belongs.

So Stage 3 is "port 7.4's spawn hooks to 1.21.1", which the 7.4 release needs anyway, plus a folder of spawn
files. If Yuushya support is wanted before 7.4 ships, Stages 1 and 2 stand on their own.

### Stage 1 as built (2026-12-04)

`scripts/gen_yuushya_tags.py` (master) writes 166 blocks into 24 pools and 132 furniture-map entries from one
table; committed on `hooks-7.4` (with PALETTES, CHANGELOG 7.4.0 and the Works-with row) and, for testing, on
`mc1.21.1`. Measured on 1.21.1 with Yuushya 2.3.0 and Architectury 13.0.12 in `run/mods` (seed 8675309, 21 by 21
chunks):

- the server starts and generates; no `FAILED`; the only errors are the mod's own (recipes for Create, which is
  not installed);
- every pool placed its blocks (chairs 200 to 250 of each kind, six couches ~400 each, `classroom_desk` 3,155 as
  the only desk in a bed with no other furniture mod, screens, lamps, wall art, clutter);
- **`facing` is the back, and offset 180 is right:** 1,413 of 1,447 seats with one table beside them face it;
  503 of 503 wall pieces have their back to the wall behind;
- building materials: 43,292 `dark_oak_framed_planks` and two other kinds against 128,241 vanilla planks; its
  bricks, tiles and marble in the same order as the vanilla stones counted. A building takes one material, so an
  area this size is a noisy sample; the lists are 17 of 50 stones, 6 of 22 concretes, 5 of 16 planks.

- self-test PASS with the mod loaded (234 checks) and PASS without it, and **the plan is the same either way**
  (MODERN `f29cd995`, APOCALYPSE `fa29df71`, CLASSIC `5be00684` in both runs; they are 1.21.1's own, that bed has
  Cobblemon);
- the owner's `1.21.1` instance already had Yuushya **2.2.3** and Architectury: the table checks clean against
  that jar too (the same 5,773 ids), and the test jar is there (`DEPLOYED-00e7d2e3`).

**Not done:** nothing has been seen on a client (there is no screenshot rig for 1.21.1; the owner's `1.21.1`
instance needs Yuushya and Architectury added), so Stage 0's "does it look right without its resource pack" is
open. Whether a run of benches joins by itself was not tried (no benches are in a pool yet). With only Yuushya
installed every pooled chair is Yuushya's: the "third" is a matter of what else is installed.

### Stage 2 as built (night of 2026-12-04/05)

On `hooks-7.4` (`aa1c7531`, `dc672559`, `8ba06b67`, `e72d9975`) and `mc1.21.1` (`7a138941`, `7345ee3e`,
`104b19af`, on top of the 7.4 port `34975d50`); 302 entries in 48 pools and 22 spawn files. Each hook is in
PALETTES and CHANGELOG 7.4.0 and serves any mod:

| Hook | What it is for |
|---|---|
| `setFurniture` joins a `reconnect` piece as it is placed | bookcases, benches, couches, cabinets: the owner's "not joining till i placed another" |
| `setHangingLantern` reads the map's `props` and `vary` | lights told floor, wall or ceiling by a property of their own |
| `cityworld:shop/<trade>/wares`, `shop/wares`, `shop/till` | goods racks by trade along a shop's walls, a till on its counter |
| a spawned block is turned by its `facingOffset`, and one with a `layout` is stood whole | wall and pavement pieces of a mod whose `facing` is the back; three-cell pieces from a spawn file |
| `cityworld:road_kit/<ns>/<path>/<piece>` | a road surface whose mod does not name its line and crossing blocks after it |
| `cityworld:street_lamp/<ns>/<path>/post` | a street lamp that is a head on a post of another block |

What the showrooms on the 1.21.1 rig settled: `bookshelf_*` is the bookcase and `decoration_bookshelf_*` a wall
shelf; a **three-cell piece** (fridge, vending machine, floor air conditioner, scooter, each half of a car) placed
as one block is invisible, and placed as bottom, middle, top is whole; `road_marking_0`'s stripe is on the side
clockwise of its facing; goods shelves are low and read as racks two high.

Measured on 1.21.1 (probes of 21 by 21 and 11 by 11 chunks, FAILED 0) and seen on the rig: couches and park
benches joined; 765 hanging and ring lights all `face=ceiling`; an apothecary with racks and a till; hydrants,
bins, vending machines and a scooter on pavements; condensers, cameras, posters, dishes on buildings; a street
of its asphalt with a centre line, a crossing and lanterns on posts (15,787 asphalt, 1,248 line blocks, 565
crossing bars, 110 lanterns). A facade spot took a cliff for a wall (a condenser on a hillside): the wall, roof
and alley files are kept to building and road lots.

**Still to build:** block cars (two three-cell halves end to end), utility poles and wires, traffic signs and
lights, windows, roofs, beds (a frame and a mattress, each one block with a model two cells by three), a fridge
in more kitchens (the kitchen wants a wall seven long). **Not yet seen or counted:** bookcases side by side,
mailboxes, poster stands, bicycle stands, cones and barriers (none fell in the probed area).

## 3. Where it ships

**Recommended: inside CityWorld's own jar**, as optional tag entries and data-map entries, exactly as Macaw's,
Farmer's Delight and Cobblemon are. Nothing to install, nothing to keep in step, and the block ids are the same
on 1.20.1, 1.21.1 and 26.1, so the files reach the other two lines by cherry-pick (1.20.1: `tags/blocks/`; its
furniture map is CityWorld's own file, so the "a pack's data map replaces ours on 1.20.1" trap does not bite).

The alternative is a fourth add-on jar with its own CurseForge page ("CityWorld: Yuushya"). It could ship
without a CityWorld release and a player could leave it out, but Stage 2 needs CityWorld code either way, and
three of the four existing add-ons exist because they CHANGE a default, which this does not.

## 4. Traps to keep in view

- **Pool dilution** (above): curate, then measure the share.
- **`facing` conventions**: measure per family, never assume one offset for the mod.
- **Run pieces at a chunk's edge**: a bench whose neighbour is in the next chunk gets its `pos` from whichever
  chunk draws second. CityWorld's furniture never crosses a chunk, so interiors are safe; street pieces are
  placed one to a cell.
- **No collision on decorative blocks**: a "railing" or a "window" a player can walk through. Never use those
  where CityWorld's own would have kept someone from a drop (balcony rails, roof edges).
- **The look depends on client-side packs** (Stage 0.2). If it does, say so in CURSEFORGE.md's Works-with row.
- **Same seed, same city** holds as it does for every supported mod: with Yuushya installed the pools differ, so
  the furniture differs; the plan (streets, lots, buildings) must not. The self-test's plan hashes are the gate.
- **The repository lags the releases** (last push 2024-09): read the jar, not GitHub.
- **Licence**: tag files name ids. No model, texture or template of theirs goes into CityWorld's jar or its
  wiki; screenshots of a city wearing it are the mod as its author publishes it.

## 5. Decisions for the owner

**Answered 2026-12-04:** "yes in the pack - and ratio as described. i think anyone installing the pack wants to use
the pack - so use it for building materials - we can put this all in the next cityworld release along with the
hooks for cyberpunk mod". So: (1) inside CityWorld's jar; (2) a blend, about a third; (3) building materials
too, and not timidly; (4) all of it in 7.4. Since 7.4's hooks are 1.21.11 only and Yuushya has no 1.21.11 build,
Stage 2 and 3 are tested on 1.21.1 once 7.4 is ported there; Stage 1 is data and is tested on 1.21.1 now.

1. **In CityWorld's jar, or an add-on?** Recommended: in the jar.
2. **How much of the city should it take?** Recommended: blend, about a third of furniture and street dressing
   where both it and vanilla (or Macaw's) have a piece; all of it only where CityWorld has nothing (goods shelves,
   condensers, utility poles).
3. **Building materials too?** Its bricks and worn concretes in the building palettes change how every building
   looks, not just what is inside. Recommended: a small set in `build/modern_stones` at Stage 1, and judge by eye.
4. **Order against 7.4.** Stage 1 can go out in any release from now. Stage 2 adds hooks, so it belongs with 7.4
   (which is already the hooks release) or a 7.5. Stage 3 is free once 7.4 is on 1.21.1.
5. **Which lines.** 1.21.1 first as asked; 1.20.1 and 26.1 by cherry-pick once it is signed off; 1.21.11 only if
   Stage 0.5 says the jar loads there.

## 6. The cyberpunk mod (owner, 2026-12-04)

"i think some of its blocks will work well in the cyberpunk for a cal-asian/pacific rim look." They would: its
`oriental_lantern`, street food (`tanghulu`, `hanging_peking_roast_duck`, `oden_cooker`, `hot_pot`, `sushi_set`,
`electric_steamer`), `menu` boards and `hanging_goods`, vending machines, condensers, utility poles and wires,
rain sheds, posters and mini banners are that street. **But not on 1.21.11:** there is no build for it, and the
1.21.1 jar cannot run there (63 of its classes use `ResourceLocation`, which 1.21.11 renamed `Identifier`; the
26.1 jar uses the new name). So Stage 0.5 above is answered: no. The two can meet on 1.21.1 or 26.1, once the
cyberpunk mod and 7.4's hooks are on that line; then it is a folder of optional files in the mod (spawn files
with `requires_mod: yuushya`, optional entries in the look's pools) and no code.

## 7. Size

Stage 0 and Stage 1 together are one session's work plus the owner's look (the table is the long part: a few
hundred hand-picked ids). Stage 2 is seven separate pieces, each about the size of the ATM or shop-sign pools;
shops and the road kit are the two worth having first. Stage 3 is the 7.4 port to 1.21.1 plus an evening of
spawn files.
