# Yuushya Townscape, read whole (YUUSHYA-PLAN.md section 8.2)

Every block of Yuushya Townscape 2.3.0 is a row in **`scripts/yuushya_inventory.json`**, written from the jar by
`python3 scripts/yuushya_inventory.py --jar <yuushya jar>`; `--find <regex>`, `--low` and `--group <tab>` print
rows. This page is what those rows mean for CityWorld: the families, how they go together, and where each is used.
What CityWorld draws from it is the table in `scripts/gen_yuushya_tags.py` (which checks every id and property
against the jar). Facts marked **rig** were seen on the 1.21.1 screenshot rig
(`CityWorld-Cyberpunk` branch `mc1.21.1`, `devtools/shotmod-1.21.1/`); the rest are read from the jar.

## How the mod is built

- **5,773 blocks**: 1,332 listed one by one in `data/yuushya/register/*.json` and 4,441 made from **templates**
  (`template.json`: a shape made in every material a class names, the block being `<template>_<material>`). The
  sixteen building-material templates (`column`, `half_side_slab`, `half_slab`, `horizontal_column`,
  `horizontal_pole`, `horizontal_post`, `horizontal_stick`, `pole`, `post`, `ridge`, `side_slab`, `slab`,
  `snow_layer`, `stairs`, `stick`, `warning_slab`) are made in 145 materials each; `audio`, `audio_large` and
  `phone` in 106; furniture shapes (`couch`, `office_chair`, `board`, `bicycle`, `bookshelf`, `average_table` ...)
  in 27 to 66.
- **Creative tabs** (`item_group`): extra_shapes 2,839, furniture 1,095, fabric 320, electrical_appliance 255 (212
  of them wall speakers), signs 170, living_being 138, extra_blocks 133, lighting 133, traffic 130, catering 112,
  wood 81, infrastructure 74, window 72, stone 59, store 59.
- **Classes** say how a block behaves: `DecoBlock` 312 and `FixedBlock` 173 (facing only), `IntactBlock` 191,
  `RoofBlock` 57 and `ChairBlock` 22 (kit `line`: `pos` left/middle/right/none worked out from the same block on
  either side across its facing), `WindowsBlock` 30 (kit `pole_line`: `pos` along and `ypos` up, so a grid of one
  window block is one big pane), `FlowBlock` 21, `CableBlock`/`CablePostBlock` (wires).
- **Conventions, measured:** `facing` names a piece's BACK (furniture map `facingOffset: 180` everywhere, rig:
  seats face their table, wall pieces back on to the wall). `form` is a look (`vary`), and a click cycles it
  (`usage.cycle_forms`). `pos`, `shape`, `xpos`, `ypos`, `zpos` are joins: CityWorld sets the stand-alone value and
  lets the block work its join out (`reconnect`). `usage.sit_pos` (343 blocks) marks a seat.
- **Collision** is per state in `data/yuushya/collision/` (1,401 blocks): that, not the model, is what stands on a
  piece. 296 listed blocks top out under a full block (`--low`).
- **Its own structures** (`data/yuushya/structure/*.nbt`, for its Structure Creator item): a composite building, a
  tavern, a villa, two Mori shops, a dining truck, a kitchen, a grand piano, an octagon pavilion, 38 trees. Not used:
  its assets are CC BY-NC-SA 4.0 (the code is MIT), which a GPL jar cannot carry; a pack could load them as
  schematics itself.

## Companions (pieces that go with another)

| Piece | Goes with | How | Used |
|---|---|---|---|
| `water_dispenser` (20 px) | `large_water_bottle` **form 0** | the cell above, upside down in the socket (rig: form 1 is the bottle standing cap up) | furniture map `top`, 8 in 10 |
| `bed_frame_N` (model 2 by 3 cells) | `inner_bed_N` (21 covers) | the cell to the frame's right (facing north: west), rig | layout part with `block` |
| `car_<c>_part_a` (three-cell) | `car_<c>_part_b` | THREE cells behind (facing north: south; each half's model is three cells round its block, so one behind overlapped the wheels: owner's look 2026-12-06), each three cells high; the car is 3 wide, 6 long | `fittings/block_car`, a layout part with `block`, parked in car park bays |
| `toilet` (24 px) | `toilet_water_tank` | the cell behind (rig; above it floats) | layout part `back: -1`; 7.4's `placeOnWall` stands it a cell off the wall (probe: 12 toilets, 12 cisterns against the wall) |
| `water_stain_bottom` | `water_stain_top` | the cell above | layout part `up: 1`, in `decor/grim_wall` |
| `utility_pole` | `deployed_utility_service_drop`, `wire` | a pole of `utility_pole` blocks; the deployed drop in the cell beside it is the crossarm (its arms reach half a cell into the pole, the wire crosses its own cell); wires between the arms, each with its `distance` from the nearer arm (rig) | `fittings/utility_pole` + `utility_pole/.../arm|wire`, down lower-built districts' streets |
| `traffic_lights_1`, `_2` | `pole_blue_metal` | the head hangs in the cell beside its post, reaching 5 px into it, back to the post (rig) | `fittings/traffic_light`, at built-up junctions |
| `medieval_street_light` | `medieval_street_light_post` | the head on its post | 7.4 `street_lamp/` |
| `gas_stove` (hob, low) | `hood` | a hood two cells up | no |
| `checkout_computer` | a counter | stood on it | `shop/till` |
| goods shelves | themselves | two high is a rack (`stack`) | `shop/*/wares` |

## Low pieces (a crate set on one floats)

In CityWorld's pools: `package_0`, `package_1` (12 px), `uncovered_package` (11), `glass_showcase` (11),
`microwaver` (11), `checkout_computer` (15), `digital_payment`, `monitor*`, `laptop`, `porcelain_vase`,
`dumbbell`, `mop_bucket`. 7.4's rule (`SupportBlocks.isLowPiece`, by the collision shape of any mod's block): a low
piece goes on the floor or on the top of a stack, never under another (warehouse stacks, workshop crates, barn
stacks).

## Roofs

- **The full-pitch kit** (`block_extra_shape`, four colours: 0 dark, 1 blue, 2 orange, 3 pale): `roof_N` is a 45°
  plank across the cell, high on its `facing` side as a stair's is (rig), with `pos` adding verge boards at a run's
  ends; `roof_corner_N_outer` facing north is high to the north-east (its model has a post in its low quarter and a
  cap at its high one, so a hip shows a post at each corner: the mod's look), `roof_corner_N_inner` facing north is
  the valley whose open diagonal is south-west (rig); `roof_ridge_N` caps one cell, running across its facing.
  Used by 7.4's roof kits for a third of pitched house roofs.
- **Tiles** (`<blue|dark|gray|orange|pale>_tile_*`, lower y 0..10 and upper y 8..18, with corners, ridges and
  `_with_ridge`): half pitch, a block of rise over two cells. CityWorld's stepped roofs rise a block a cell, so
  these are not used.
- `dynasty_*` and `*_legacy` models are older roofs kept in its assets, with no blocks of their own.

## Electronics and appliances

`air_conditioner` (+`_sym`, wall), `air_conditioner_floor` (three-cell), `air_conditioning_condenser` (+ meshed,
rusty: wall kit outside, used by the wall spawn files), `beverage_drawer`, `boom_box`, `ceiling_fan`,
`classic_terminal`, `refrigerator` and `decorated_refrigerator` (three-cell), `electric_piano`, `fan`, `floor_fan`,
`freezer` (wide), `laptop`, `mini_printer`, `printer`, `monitor` (+ keyboard and mouse, + tablet), `pc_case`,
`tv`, `tv_online` (eight pictures), `mounted_tv(_online)`, `old_tv`, `telephone_0`, `vending_machine_<blue|gray|red>_<h|v>`
(three-cell), `vinyl_record_player`, `washing_machine` (+`_sym`); in catering `coffee_machine`, `blender`,
`electric_steamer`, `microwaver`, `gas_stove(_block)`, `hood`, `pressure_cooker`, `kettle`.
Used: TVs on the lounge's stand (`furniture/tv`), the ceiling fan, monitors and terminals (`furniture/computer`),
desk things (`decor/desk`), the microwave, a coffee machine/blender/steamer where a toaster goes, fridges in more
kitchens (7.4 relaxed the wall length), freezers by the butcher and fishmonger. From 7.4's batch: the washing machine
(`furniture/washer`, against a kitchen's free wall). Not used: wall TVs (two and a half cells wide: a wall piece hangs one cell), speakers.

## Beds

A bed is two blocks (rig): `bed_frame_N` (forms 0/1) draws the whole frame, two cells wide and three long, round
its own block; `inner_bed_N` draws the mattress over the same two by three from the cell to the frame's right.
`Furniture.placeBed` stands it at the foot cell a vanilla bed would use: the headboard reaches the cell by the wall
and the footboard one cell into the room.

## Windows

`<black|cyan|gray|oak|red|white>_windows_0..2` (+ corner, deviated, diagonal, door, sliding door, open): one
block per cell that joins along (`pos`) and up (`ypos`) into one framed pane (rig: four by three of
`white_windows_0` is one window). They have collision (a frame 1 px thick at the cell's back). Used: white, gray,
black and oak `_windows_0` in `fittings/window`, which the pane half of buildings draws from (turned across the
wall by `Material.withFaces`, as Macaw's framed windows are).

## Building materials

The sixteen shape templates in 145 materials (bricks, concretes, tiles, planks, metals, marbles, blindwalls), and
whole blocks in `block_extra_block` and the texture lists (`*_worn_concrete`, `*_framed_planks`, decorative wools,
modern stones). Used: `build/modern_stones`, `build/concrete`, `build/planks`, `build/wool`.

## Street

Utility poles (`utility_pole`, `utility_pole_cross`, `horizontal_utility_pole`, `wire` with a `distance`,
`mounted_`/`deployed_utility_service_drop`), `traffic_lights_0..4` (0 an overhead bar, 1 to 4 on a post),
`traffic_sign_*` (19 + named), `direction_sign_*`, `guidance_sign_*`, road markings and arrows, `ramp_*`, `cone`,
`crash_barrel`, `bicycle_stop`, bicycles, `electric_motorcycle`, block cars (`car_<colour>_part_a/b`), trucks
(`truck_head_*` three-cell, `truck_chassis_*`, wheels), `fire_hydrant`, `mailbox`, `newspaper_box`, `street_phone`,
recycle bins, `rain_shed_N`, `lengthened_rain_shed_N`, `tactile_paving`, CCTV. Used (7.4 batch): long rain sheds as awnings over shopfronts (three joined, at the top of the
shopfront), burglar mesh, graffiti. Used: hydrants, bins, mailboxes,
newspaper boxes, poster stands, bicycle stops, scooters and vending machines on pavements (spawn files; a vending machine's slab pavement is made whole a cell either side by
the spawn `pad`: its model is two cells wide), block cars in car parks,
asphalt and markings (road kit), the medieval street light, utility poles with their arms and wires, traffic
lights at junctions.

**Wires, read from `CableBlock`:** a wire's model is a flat line whose height in the cell is set by `distance` (13 px
at 0, beside a post, down to 3 px at 15: the sag), worked out from its neighbours along its axis; only a
`CablePostBlock` (`mounted_`/`deployed_utility_service_drop`) is a post, `utility_pole_cross` is not. `isend` marks
the middle of a span. **Traffic signs** (`traffic_sign_0..18`, the picture by blockstate, not by number: 16 is a
P): speed 60 and 90, minimum 30 and 50, no entry, no parking, no stopping, no overtaking, no U-turn, keep left and
right, warning, parking, pedestrian. Not used: CityWorld's road signs are stop, dead end, 30, 50 and the town
board, none of which it has.

## Lights by face

`setHangingLantern` reads the map's `props`, so ceiling lamps with a `face` are poolable; pooled now:
`modern_lamp_ceiling`, `round_ceiling_lamp`, `gothic_ceiling_lamp`, hanging and ring lights. `street_light` and
`road_light` (a head reaching 10 to 16 px past its cell) want a post; `strip_light`, `fluorescent_lamp`,
`work_light`, `tall_work_light` are unused.

## The cyberpunk look (1.21.1 and 26.1, where both mods exist)

Street food (`oden_cooker`, `full_oden_cooker`, `hot_pot`, `tanghulu_*`, `peking_roast_duck` hanging, `sushi_set`),
`oriental_lantern`, the FamilyMart hanging and ring lights, `hanging_goods*`, vending machines, rain sheds, CCTV,
condensers, burglar mesh, soot pipes, `spiral_razor_wire`: for optional spawn files in the cyberpunk mod.

## Indoors, the 7.4 batch

Rugs: `carpet_0`, `_3`, `_7`, `_10`, `_13` in `decor/rug`. Each is one block whose model covers three by three cells,
and its collision says so in `data/yuushya/collision/`, but the mod clips every collision box to its own cell
(`CollisionFileReader.restrictShape`). So the furniture map's `spread: 1` tells CityWorld, and a rug is laid once.
Curtains (`<colour>_curtain`, 1 to 2.5 px at the back) in `decor/curtain`, at the ends of window runs. The
`exit_sign` in `decor/exit_sign`, over the ground floor's outside doors. `mounted_clothes_*` in `shop/draper/wall`.
The `fire_extinguisher` among `decor/floor`. Its four cats (`tabby`, `black_cat`, `orange_cat`, `white_cat`) and its
two fish tanks (`fish_tank_a|b`, three cells high: bottom, middle, top) are `decor/pet` (7.4): one home in eight has
one, picked by place, so every colour turns up (owner, 2026-12-06: "i wanna see black cats as well"). Among
`decor/floor` the cats had given 256 in 441 chunks, far too many.
Probe of 1.21.1, seed 8675309, 21 by 21 chunks: 934 curtain blocks, 57 exit signs, 13 washing machines, 2 rugs.
