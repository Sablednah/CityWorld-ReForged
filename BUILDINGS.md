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
| `type` | `cityworld:tower` | What is drawn: a building (`cityworld:tower`, everything on this page), or an open square (`cityworld:square`, [below](#a-square-instead-of-a-building)). |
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
| `extras` | Things stood on the roof, all of them, built of the kind's `wall` and `roof` blocks (stairs and slabs are found from the block's name): `cityworld:hose_tower` (a fire station's drying tower), `cityworld:gable` (a pitched roof, its ridge running back from the road), `cityworld:steeple` (a bell tower over the door), `cityworld:dome`, `cityworld:minaret` (a slim tower with a gallery at a front corner), `cityworld:tiered_roof` (wide eaves turned up at the corners, a smaller storey set back on them). Use a flat or edged roof under one. |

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

The furnishers:

| Name | What it puts on a floor |
|---|---|
| `cityworld:offices` | Offices: desks, meeting tables, a lounge. |
| `cityworld:cubicles` | Cubicle rows. |
| `cityworld:lounges` | Sofas, tables, a kitchenette: a lobby, a break floor. |
| `cityworld:flats` | Apartments: beds, kitchens, living rooms. |
| `cityworld:civic_offices` | A town hall's desks and counters. |
| `cityworld:courtrooms` | Courtrooms and a law library. |
| `cityworld:classrooms` | Classrooms. |
| `cityworld:library` | Bookshelves and reading tables. |
| `cityworld:shop` | Shop counters and shelves. |
| `cityworld:cafe` | Café tables. |
| `cityworld:workshop` | Workbenches. |
| `cityworld:storage` | Crates, shelves and stacks. |
| `cityworld:kitchens`, `cityworld:bedrooms`, `cityworld:living_rooms`, `cityworld:dining_rooms` | A house's rooms. |
| `cityworld:bunks` | A watch's quarters: bunks, lockers, a kitchenette, a table. |
| `cityworld:cells` | Holding cells behind bars, a desk, lockers. |
| `cityworld:empty` | Nothing. |

Furniture mods fill these as they fill every building ([Building Palettes](Building-Palettes#furniture)).

### Halls

A **hall** is a ground floor with a plan of its own, drawn facing the road the building was sited on:

```json
"interior": { "hall": { "type": "cityworld:engine_bay", "options": { "accent": "minecraft:red_concrete" } } }
```

| Hall | What it is | Options |
|---|---|---|
| `cityworld:engine_bay` | Two engine bays a chunk, open to the street under a band of colour, the kerb dropped in front of them; an engine in each; lockers, a water butt and an anvil along the back; an alarm bell. | `accent`: the band's and the engines' block. `vehicle`: the kind of [parked vehicle](Building-Palettes#parked-vehicles-immersive-vehicles) to stand in the bays (default `fire_engine`); CityWorld ships two: Immersive Vehicles' official pack's fire truck, and Ultimate Car Mod's transporter in red. While no installed vehicle mod has one of that kind, each bay gets an engine built of blocks. |
| `cityworld:police_front` | Double doors under the name between two blue lamps, a waiting room, a counter with the way through at its left end, two cells behind bars (one lever opens both; walled on their far side too where the station is two chunks wide), an evidence chest and a rack of weapons; desks in the rest, from the `ground` furnishers. | `accent`: the doorway's block. |

| `cityworld:worship` | A place of worship's one room, behind double doors under its name. `style` picks it: `church` (pews either side of an aisle, a dais with an altar, candles and a lectern, a tall window over it), `synagogue` (benches round a reading platform, an ark of books between pillars on the far wall, a lamp over it), `mosque` (a floor of prayer rugs, a tiled niche in the far wall with a stepped pulpit beside it, barrels for shoes by the door) or `temple` (cushions in rows, a bell by the door, a tiered altar with candles under an image). | `style`. `accent`: the doorway and the focal wall. `carpet`: the aisle. `seat`: a stairs block. `dais`: the platform's block. `niche` (mosque), `image` (temple), `altar` (church): that one block. |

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
bell), `synagogue` (sandstone, flat-roofed), `mosque` (white under a dome, a minaret at one corner) and `temple`
(red walls under tiered eaves). About one district in ten of the municipal, lowrise, midrise and shopping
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

For a building with a shape of its own, build it and ship it as a [schematic](Custom-Schematics).
