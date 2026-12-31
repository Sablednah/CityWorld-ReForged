# Building kinds — buildings from a data file (from 7.4)

A **building kind** is one JSON file that describes a kind of building: where it goes, how often, how many floors,
what its walls, windows and roof are like, what it is made of, what is inside, and what loot it holds. CityWorld
builds it with the same code that builds every office block and shop, so a kind fits the street grid, joins its
neighbours, takes the world's palettes where it does not name its own, and falls into ruin in an Apocalypse world
like anything else.

CityWorld ships two: a **fire station** and a **police station**. They are ordinary files in the jar, so you can
read them, change them, or switch them off, and write your own beside them.

- A kind is for a building CityWorld **draws**. A building you **built yourself** is a
  [schematic](Custom-Schematics).
- Kinds are planned in a world **made with 7.4 or later**. A kind changes how a district is filled in, and an
  older world's half-built districts were planned without them, so an older world stays as it was made. (The
  world's age is the `"made_with"` number in its generator: see
  [Configuring CityWorld](Configuring-CityWorld). `74` or more plans kinds.)
- Existing chunks never change. Make a new world, or walk to land nobody has visited.

## Where the file goes

```
data/<your namespace>/cityworld/building/<name>.json
```

in a datapack or a mod's jar. The same path on every Minecraft version. The kind's id is
`<your namespace>:<name>`; CityWorld's own are `cityworld:fire_station` and `cityworld:police_station`.

The log says what was read when a world loads:

```
CityWorld buildings: 2 kinds [cityworld:fire_station, cityworld:police_station]
```

and warns, by name, about anything in a file it does not know (a furnisher, a roof style, a block). A name it does
not know is skipped; the rest of the file still works.

## The smallest kind

```json
{
  "title": "Apartment block",
  "districts": ["midrise"],
  "placement": { "kind": "infill", "odds": 0.2, "floods": true },
  "floors": { "above": [6, 10] },
  "interior": { "floors": ["cityworld:flats"] }
}
```

One midrise building in five is now an apartment block of six to ten floors. Everything the file does not say
(walls, windows, roof, materials) is rolled as the district rolls it for any building.

## Every field

| Field | Default | What it does |
|---|---|---|
| `type` | `cityworld:tower` | What is drawn: a building (`cityworld:tower`, everything on this page), an open square (`cityworld:square`, [below](#a-square-instead-of-a-building)), or a stepped pyramid over a square of chunks (`cityworld:pyramid`, [below](#a-pyramid)). |
| `title` | required | What the building is called: on F3, in `/cityinfo`, in `/cityfind`. |
| `districts` | required | The districts it may stand in: `highrise`, `midrise`, `lowrise`, `municipal`, `industrial`, `construction`, `park`, `shopping`. (Kinds are placed in the built-up districts; not yet among the houses of `neighborhood` or on farms.) |
| `styles` | every style | World styles it appears in, by name: `modern`, `apocalypse`, `classic`… |
| `looks` | every world | World looks it appears in (`world.look`): a world type's own kinds. |
| `requires_mod` | none | A mod id: the kind exists only while that mod is installed. |
| `placement` | a site, 1 district in 10 | Where and how often: see below. |
| `floors` | the district's | Storeys and their heights: see below. |
| `walls` | the district's | The walls and windows: see below. |
| `roof` | the district's | The roof: see below. |
| `palette` | the world's | The blocks of any of its parts: see below. |
| `interior` | offices | What is inside each floor: see below. |
| `loot` | the building table | A loot table id for every container in it. |
| `name` | the title | Its name on its sign and in finds; `{place}` is the name of the place it stands in: `"{place}` `Fire Station"`. |
| `ruins` | `true` | `false` keeps it standing in a ruined world. |

### `placement`

Two ways to place a kind.

**`"kind": "site"`** (the default): a few chunks claimed beside a road before the district's ordinary buildings
fill what is left. For a building there should be one of, here and there: a station, a town hall, a depot.

**`"kind": "infill"`**: a share of the district's ordinary building picks. For a building there should be many
of: a kind of tower, a kind of shop.

| Field | Default | What it does |
|---|---|---|
| `kind` | `site` | `site` or `infill`. |
| `odds` | `0.1` | A site: the chance that a district (a platmap, 160 blocks square) of one of its `districts` gets it. Infill: its share of that district's building picks (`0.2` = one building in five). `0` switches the kind off. |
| `count` | `1` | A site: how many, when the district gets it. A number or `[min, max]`. |
| `width` | `1` | A site: how many chunks wide it is along its road, `[min, max]`. It is always one chunk deep. |
| `beside_road` | `true` | It must front a road. A site faces that road; an infill pick that does not front one is left to the district. |
| `floods` | `false` | Infill: spread over neighbouring lots the way an ordinary building does, so it can be several chunks big. |
| `group` | none | A site: a name several kinds share. A district rolls once for the whole group (at the highest `odds` among its members) and stands one of them, picked by their `odds` as weights: CityWorld's four places of worship are `cityworld:worship`, so a district has a church or a mosque, never both. |

Each site kind rolls on dice of its own, so adding a kind never moves another kind's sites. Each district rolls
once for all its infill kinds together; while a district has no infill kind, it plans exactly as it did without
any.

### `floors`

| Field | Default | What it does |
|---|---|---|
| `above` | the district's | Storeys above the street: a number or `[min, max]`. Capped by the world's height. |
| `below` | the district's | Basement floors. A building with a hall has none. |
| `height` | `4` | The height of one storey, floor to floor, 4 to 8. |
| `ground_height` | as `height` | The ground floor's own height, 4 to 12: a tall lobby, an engine bay. |

### `walls`

| Field | What it does |
|---|---|
| `inset` | How far in from the lot's edge the walls stand, 1 to 3: a number or `[min, max]`. |
| `flat` | `true`: the floor slabs stop flush with the walls. Left out, a district may let them run past (the ribbed look). |
| `rounded` | `true` or `false`: rounded corners where the building's shape allows. |
| `corners` | One is picked: `filled`, `empty`, `wood_column`, `stone_column`, `filled_then_empty`, `wood_then_filled`, `stone_then_filled`. |
| `taper` | How a tall building steps as it rises, one is picked: `straight`, `big_to_small`, `small_to_big`, `undulate_in`, `undulate_out`. |
| `across` | The windows' rhythm along a wall, one is picked: `wg` (wall, glass), `wgg`, `wggg`, `wwg`, `wwgg`, `glass` (all glass), `random`. |
| `up` | The windows' rhythm up one storey, one is picked: `glass` (floor to ceiling), `sill` (a course of wall below), `band` (a course below and above), `solid` (no windows). |
| `pattern` | How a building's two wall rhythms take turns: `same`, `alt_floors`, `alt_indent`, `random`, `penthouse`. |
| `dressed` | `false`: the district's [spawn files](Building-Palettes#putting-anything-in-the-city-spawns-from-70) leave it alone, walls, roof and rooms (no signs, wall kit or roof clutter on a church). A file that names the kind in its `lots` still places there. |

A glass tower is `"across": ["glass"], "up": ["glass"], "flat": true`.

### `roof`

| Field | What it does |
|---|---|
| `styles` | One is picked: `flat`, `edged` (a parapet), `peak`, `peaks`, `duplos`, `box_tops`, `boxed`, `tent_northsouth`, `tent_westeast`, `inset_box`, `inset_boxes`, `raised_box`, `raised_boxes`, `outset_box`, `inset_ridgebox`, `inset_ridgeboxes`. |
| `features` | One is picked: `plain`, `antennas`, `conditioners`, `tile`, `skylight`, `skypeak`, `altpeak`, `altpeak2`, `skylight_ns`, `skylight_we`, `skylight_box`, `skylight_tiny`, `skylight_checkers`, `skylight_cross`, `helipad`. |
| `extras` | Things stood on the roof, all of them, built of the kind's `wall` and `roof` blocks (stairs and slabs are found from the block's name): `cityworld:hose_tower` (a fire station's drying tower), `cityworld:gable` (a pitched roof, its ridge running back from the road), `cityworld:steeple` (a bell tower over the door), `cityworld:dome`, `cityworld:minaret` (a slim tower with a gallery at a front corner), `cityworld:tiered_roof` (wide eaves turned up at the corners, a smaller storey set back on them, glazed: a lantern over the hall), `cityworld:turrets` (a solid tower with a small dome at each front corner), `cityworld:tablets` (two tablets of the `trim` block side by side on the parapet over the door). Use a flat or edged roof under one. Under a gable, a dome and a tiered roof the hall's ceiling is opened, so the roof is seen from inside and lamps hang from it on chains; a steeple and a minaret are solid below their tops. |

### `palette`

A list of blocks for any part; the building picks one from each list and keeps it for the whole building. A list
may hold block ids and whole tags (`"#minecraft:planks"`). A part you leave out takes the world's palettes as any
building does ([Building Palettes](Building-Palettes)), so a look pack's walls still reach a kind that does not
name its own.

| Part | What it is |
|---|---|
| `wall` | The outside walls. |
| `window` | The glass. |
| `floor` | The floor slabs between storeys. |
| `foundation` | The ground floor's slab and the plinth. |
| `roof` | The roof. |
| `column` | Columns inside and at the corners. |
| `trim` | A course round the building at every floor line: a station's coloured band. Nothing unless named. |
| `post` | The thin posts of stepped corners and roof aerials. |
| `door` | The street door. |

No plain stone, andesite, diorite, tuff or deepslate: Minecraft's ore pass replaces those. Polished and brick
forms are safe.

### `interior`

| Field | What it does |
|---|---|
| `ground` | The ground floor's furnishers: one is picked for the floor. |
| `floors` | Every floor that has no list of its own. |
| `top` | The top floor. |
| `basement` | The basements (crates and shelves if left out). |
| `layout` | `walls` (rooms with doors), `columns` (open floors), `empty`, `random`. |
| `hall` | A ground floor drawn whole, facing the road: see below. |
| `planned` | From 8.2, `true` unless you say otherwise: floors are laid out as whole plans, as CityWorld's own buildings are (marked *planned* below). `false`: small rooms side by side, as before 8.2. |

The furnishers:

| Name | What it puts on a floor |
|---|---|
| `cityworld:offices` | Offices: desks, meeting tables, a lounge. *Planned.* |
| `cityworld:cubicles` | Cubicle rows. *Planned.* |
| `cityworld:lobby` | From 8.2, for `ground`: an apartment block's lobby, with a reception desk, letter boxes and places to sit. *Planned.* |
| `cityworld:lounges` | Sofas, tables, a kitchenette: a lobby, a break floor. *Planned:* a lobby on the ground, a mess above it. |
| `cityworld:flats` | Apartments: beds, kitchens, living rooms. *Planned:* flats off a hall. |
| `cityworld:grand_flats` | From 8.2: large, expensive homes: one to each chunk of a floor, off a landing of its own. *Planned.* |
| `cityworld:civic_offices` | A town hall's desks and counters. *Planned.* |
| `cityworld:courtrooms` | Courtrooms and a law library. *Planned.* |
| `cityworld:classrooms` | Classrooms. *Planned.* |
| `cityworld:library` | Bookshelves and reading tables. *Planned.* |
| `cityworld:shop` | Shop counters and shelves. *Planned.* |
| `cityworld:cafe` | Café tables. |
| `cityworld:workshop` | Workbenches. |
| `cityworld:storage` | Crates, shelves and stacks. |
| `cityworld:kitchens`, `cityworld:bedrooms`, `cityworld:living_rooms`, `cityworld:dining_rooms` | A house's rooms. |
| `cityworld:bunks` | A watch's quarters: bunks, lockers, a kitchenette, a table. *Planned.* |
| `cityworld:cells` | Holding cells behind bars, a desk, lockers. *Planned.* |
| `cityworld:empty` | Nothing. |

Furniture mods fill these as they fill every building ([Building Palettes](Building-Palettes#furniture)).

**Your own kind of interior.** Any other name with a namespace (`"floors": ["yourpack:lab"]`) is an interior made
only of [room files](Building-Palettes#rooms-as-data-rooms-from-74): every `cityworld:room` file whose `for` names
`yourpack:lab` may be drawn in that floor's rooms, and CityWorld's own rooms never compete there. A room no file fits
is left bare for the floor's second pass to dress, and a name no room file answers to is logged once. CityWorld's
furnishers take room files too: a file `for` `office` is offered on a `cityworld:offices` floor beside its own rooms.

```json
"interior": { "ground": ["cityworld:lounges"], "floors": ["yourpack:lab"], "top": ["yourpack:lab", "cityworld:offices"] }
```

### Halls

A **hall** is a ground floor with a plan of its own, drawn facing the road the building was sited on:

```json
"interior": { "hall": { "type": "cityworld:engine_bay", "options": { "accent": "minecraft:red_concrete" } } }
```

| Hall | What it is | Options |
|---|---|---|
| `cityworld:engine_bay` | Two engine bays a chunk, open to the street under a band of colour, the kerb dropped in front of them; an engine in each; lockers, a water butt and an anvil along the back; an alarm bell. | `accent`: the band's and the engines' block. `vehicle`: the kind of [parked vehicle](Building-Palettes#parked-vehicles-immersive-vehicles) to stand in the bays (default `fire_engine`); CityWorld ships two: Immersive Vehicles' official pack's fire truck, and Ultimate Car Mod's transporter in red. While no installed vehicle mod has one of that kind, each bay gets an engine built of blocks. |
| `cityworld:police_front` | Double doors under the name between two blue lamps, a waiting room, a counter with the way through at its left end, two cells behind bars (one lever opens both; walled on their far side too where the station is two chunks wide), an evidence chest and a rack of weapons; desks in the rest, from the `ground` furnishers. | `accent`: the doorway's block. |

| `cityworld:worship` | A place of worship's one room, behind double doors under its name. `style` picks it: `church` (pews either side of an aisle, a dais with an altar, candles and a lectern, a tall window over it), `synagogue` (benches round a reading platform, an ark of books between pillars on the far wall, a lamp over it), `mosque` (a floor of prayer rugs, a tiled niche in the far wall with a stepped pulpit beside it, barrels for shoes by the door) or `temple` (cushions in rows, a bell by the door, a tiered altar with candles under an image). | `style`. `accent`: the doorway and the focal wall. `carpet`: the aisle. `seat`: a stairs block. `dais`: the platform's block. `niche` (mosque), `image` (temple), `altar` (church): that one block. `rose`: a glass block for a round window over the doors (none unless named; the front must be eight high). |

A building with a hall is a plain box one block in from its lot's edge, one chunk deep and `placement.width`
chunks wide, with its own stairs against the back wall at its left end. Its `ground_height` may be up to 9, or
up to 12 where it has no floor above (`"above": [1, 1]`). A hall
needs `"kind": "site"` placement with `beside_road` (the default), so it knows which way to face.

## A square instead of a building

`"type": "cityworld:square"` makes the kind an open square: a lot beside a road, paved at the pavement's level
from edge to edge, with nothing built on it. It reads `title`, `districts`, `styles`, `looks`, `requires_mod`,
`placement` (a `site`; `width` chunks along the road) and `palette.floor` (its paving; without one the world's
`street/pedestrian` palette, then the pavement's own). Everything else in the file is ignored.

What stands on a square is a spawn file's business. Its `market` spots are two rows of cells facing each other
across the square, running along its road, exactly as on a paved market street, and a square counts as a market
for every market file whatever the file's `odds`: the stalls, kiosks and trucks a pack already stands down its
market streets fill its squares. A file can also name the kind in `lots` (`"lots": ["yourmod:market_square"]`)
with `"at": "outdoors"` for things only a square has: a fountain, a stage, a statue.

```json
{
  "type": "cityworld:square",
  "title": "Market square",
  "districts": ["midrise", "lowrise", "shopping"],
  "placement": { "kind": "site", "odds": 0.35, "width": [1, 2] },
  "palette": { "floor": ["minecraft:polished_andesite"] }
}
```

## A pyramid

`"type": "cityworld:pyramid"` makes the kind a stepped pyramid: one building over a square of chunks, each storey a
tier standing in from the one below it, so its roofs are terraces. It is a `site`, like a square, and it stands
with one whole side on a road.

| Field | What it does here |
|---|---|
| `placement.width` | The side of its square in chunks, 2 to 4: a number or `[min, max]`. It is as deep as it is wide. Where the width rolled does not fit in the district a narrower one is tried, down to the least the kind allows: `"width": 3` is three chunks square or no pyramid. A district's blocks are four chunks square between its roads, so 4 fits rarely. |
| `placement.odds`, `count`, `beside_road` | As for any site. |
| `floors.height` | The height of each tier, 4 to 8. |
| `floors.above` | How many tiers, a number or `[min, max]`. Left out, as many as fit: the top tier keeps room for the stairs (eight tiers on three chunks at a height of 5 and a step of 2). |
| `walls.inset` | How far each tier steps in from the one below, 1 to 3 (2 if left out). The lowest stands three blocks in from the plot's edge, on paving. |
| `walls.dressed` | `false` keeps the district's spawn files off it. |
| `palette` | `wall` (the walls, and the piers every fourth cell), `window` (the glass between them), `floor` (every tier's floor), `foundation` (the ground floor), `roof` (the terraces and the top), `trim` (the edge of each terrace, and a slit two cells wide up the middle of every face: a light block makes the pyramid's lines glow), `post` (the mast on top), `door`, and `stairs` (a stairs block; left out, the wall block's own stairs by name, then stone brick). |
| `interior` | `ground`, `floors` and `top` as for a tower: each tier is an open floor of that furnisher's rooms. Three more names are a pyramid's alone, each a whole tier laid out as one floor, the same plan across every chunk of it: `cityworld:lobby` (sofas in pairs down the side walls with low tables, a reception counter either side of the way in from the doors), `cityworld:desk_rows` (rows of desks, a chair at each and a computer on most, an aisle every fifth desk, cabinets along one wall) and `cityworld:boardroom` (a long table either side of the stairs' head, chairs down both sides). Their pieces are from the furniture pools (`desk`, `chair`, `computer`, `sofa`, `table`, `cabinet`), one pick a tier. `hall`, `basement` and `layout` are not read. |
| `title`, `name`, `districts`, `styles`, `looks`, `requires_mod`, `loot`, `ruins` | As for a tower. |

Inside, stairs climb the middle in a walled passage two cells wide, one flight a tier, there and back; double doors
stand in the middle of the side on the road; lights hang over the aisles; every container takes the kind's `loot`.
`/cityfind lot <kind>` finds it and F3 names it, as for any kind.

```json
{
  "type": "cityworld:pyramid",
  "title": "Ziggurat",
  "name": "{place} Ziggurat",
  "districts": ["highrise"],
  "placement": { "kind": "site", "odds": 0.2, "width": 3 },
  "floors": { "height": 5 },
  "walls": { "inset": 2 },
  "palette": { "wall": ["minecraft:polished_deepslate"], "window": ["minecraft:tinted_glass"],
               "trim": ["minecraft:sea_lantern"], "stairs": ["minecraft:polished_deepslate_stairs"] },
  "interior": { "ground": ["cityworld:lounges"], "floors": ["cityworld:offices"], "top": ["cityworld:lounges"] }
}
```

## The fire station, whole

This is the file CityWorld ships (`data/cityworld/cityworld/building/fire_station.json`):

```json
{
  "title": "Fire station",
  "name": "{place} Fire Station",
  "districts": ["municipal", "midrise", "lowrise", "industrial", "shopping"],
  "styles": ["modern", "apocalypse"],
  "placement": { "kind": "site", "odds": 0.15, "width": [1, 2] },
  "floors": { "above": [2, 3], "ground_height": 6 },
  "walls": { "across": ["wwg", "wwgg"], "up": ["band"] },
  "roof": {
    "styles": ["flat", "edged"],
    "features": ["plain", "conditioners"],
    "extras": ["cityworld:hose_tower"]
  },
  "palette": {
    "wall": ["minecraft:bricks", "minecraft:bricks", "minecraft:red_nether_bricks", "minecraft:granite"],
    "trim": ["minecraft:red_concrete"],
    "roof": ["minecraft:smooth_stone", "minecraft:gray_concrete"],
    "floor": ["minecraft:smooth_stone", "minecraft:polished_andesite"],
    "foundation": ["minecraft:smooth_stone", "minecraft:polished_andesite"]
  },
  "interior": {
    "hall": {
      "type": "cityworld:engine_bay",
      "options": { "vehicle": "fire_engine", "accent": "minecraft:red_concrete" }
    },
    "floors": ["cityworld:bunks", "cityworld:lounges"],
    "top": ["cityworld:bunks"]
  },
  "loot": "cityworld:chests/fire_station"
}
```

## Places of worship

Four kinds share the group `cityworld:worship`: `church` (brick or stone under a pitched roof, a steeple with a
bell), `synagogue` (sandstone, a tower with a small dome at each front corner, a round window over the doors and
two tablets on the parapet above it), `mosque` (white under a dome, a minaret at one corner) and `temple`
(red walls under tiered eaves, the upper storey a glazed lantern over the hall). The church's hall is open to
its rafters and the mosque's to its dome. About one district in ten of the municipal, lowrise, midrise and shopping
districts has one of the four, each as likely as the next; each is one chunk, one tall room, kept plain
(`walls.dressed` false) and carries its place's name over its doors. Their containers roll
`cityworld:chests/worship`. `/cityfind lot church` (or `synagogue`, `mosque`, `temple`) finds one.

To leave one out, ship its file with `"placement": { "odds": 0 }`; to make one commoner than the others, raise its
`odds` (the group's chance is its highest member's). A fifth faith is a fifth file with the same `group`.

## Changing or removing CityWorld's stations

Ship a file with the same id and yours is the one read.

- **Fewer or more:** copy the file to `data/cityworld/cityworld/building/fire_station.json` in your datapack and
  change `placement.odds`.
- **None:** the same file with `"placement": { "odds": 0 }` (the rest of the file can stay as it is).
- **Your blocks:** change the `palette` lists.

A mod's jar that overrides one of CityWorld's files must load after CityWorld (an `ordering = "AFTER"` dependency
on `cityworld` in its `mods.toml`); a datapack in a world's `datapacks` folder always does.

## Loot, spawns and finding one

- **Loot.** Every container in the building rolls the kind's `loot` table, if that table exists
  ([Loot Tables](Loot-Tables)). The stations' tables are `cityworld:chests/fire_station` and
  `cityworld:chests/police_station`, each with its `_extra` hook.
- **Spawns.** A [spawn file](Building-Palettes#putting-anything-in-the-city-spawns-from-70) targets a kind by id:
  `"lots": ["cityworld:fire_station"]` puts your firefighters, or your blocks, in every fire station.
- **Finding one.** `/cityfind lot fire_station` (or `police_station`, or any kind's name; `tp` to go there).
  `CityWorldAPI.findables` lists every kind among the places (`place:fire_station`), so the CityWorld Compass
  offers them with no change.
- **Vehicles.** A fire engine from a vehicle mod is a
  [vehicle file](Building-Palettes#parked-vehicles-immersive-vehicles) of kind `fire_engine`.

## What a kind cannot do

- Draw a shape CityWorld has no code for. A kind picks among the walls, roofs, furnishers and halls that exist;
  a new hall or roof extra is Java, written once, and then any kind can name it.
- Stand outside a built-up district, or be more than one chunk deep when it has a hall.
- Change roads, terrain, or how ruin and overgrowth work.

For a building with a shape of its own, build it and ship it as a [schematic](Custom-Schematics). (Three shapes
have code: the tower, the square and the pyramid.)
