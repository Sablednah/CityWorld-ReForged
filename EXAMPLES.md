# Examples: changing CityWorld from a datapack or a mod

Somewhere to start. Each example is complete — the file, where it goes, and how to see that it worked — and each
does one thing. Pick the one nearest what you want and change the ids. For what a datapack is and where it goes,
read the [Beginner's guide to datapacks](Beginners-Guide-to-Datapacks) first; for every setting, tag and registry,
[Configuring CityWorld](Configuring-CityWorld) and [Building Palettes](Building-Palettes).

**Three things every example relies on:**

1. **Only new chunks change, and only after the world restarts.** Quit to the title and reopen (or restart the
   server); `/reload` is not enough for palettes, settings and schematics. The cleanest test is a fresh world with
   the pack already in `datapacks/`.
2. **Folder names differ by Minecraft version.** Below, `tags/block/`, `tags/item/`, `loot_table/` and
   `structure/` are the 1.21+ names; on **1.20.1** they are `tags/blocks/`, `tags/items/`, `loot_tables/` and
   `structures/`. A pack for both carries both. Data maps and `cityworld/…` registries use the same path
   everywhere.
3. **Other mods' blocks go in as optional.** `{ "id": "mod:block", "required": false }` in a tag, or a
   `neoforge:mod_loaded` condition in a data map or registry file. One required id that does not exist throws the
   **whole tag** away.

A block's exact id is under *Targeted Block* with F3 open. A mod jar ships the same files under its own
`data/` folder and needs no dependency on CityWorld: the files do nothing without it.

---

## 1. Add a block to the buildings

Make a mod's planks one of the woods CityWorld builds with. The pools are block tags; adding to one adds a choice.

`data/cityworld/tags/block/build/planks.json`

```json
{
  "replace": false,
  "values": [
    { "id": "biomesoplenty:redwood_planks", "required": false },
    { "id": "biomesoplenty:mahogany_planks", "required": false }
  ]
}
```

Every `build/*` pool is listed under [The palettes](Building-Palettes#the-palettes): `wool`, `terracotta`,
`concrete`, `modern_stones`, `chemicals` (what the tanks hold)… A tag can also name another tag:
`{ "id": "#biomesoplenty:planks", "required": false }` takes everything the mod tags, now and later.

**Expect it to be rare.** A pool has a fixed share of the city, so the blocks you add split that share. To make a
block *common*, use a substitute (example 3) or a per-part palette (example 4).

**Check:** new chunks, F3 on a house wall.

## 2. Take a block out (a blacklist)

Keep everything else and drop one block, without `"replace": true`:

`data/cityworld/tags/block/build/modern_stones.json`

```json
{
  "values": [],
  "remove": [
    "minecraft:sulfur",
    "minecraft:sulfur_bricks",
    "minecraft:polished_sulfur",
    "minecraft:chiseled_sulfur"
  ]
}
```

`values` must be present even when empty. `remove` works on every line, Forge 1.20.1 included; removing a block that
is not there is ignored. The same works on any CityWorld tag: a furniture role, a fittings pool, a biome pool.

To stop CityWorld using a **vanilla block entirely** (no iron blocks anywhere), swap it instead — example 3; the
[Neutral Palette](https://www.curseforge.com/minecraft/mc-mods/cityworld-neutral-palette) add-on is a
complete pack of exactly that.

## 3. Replace a block everywhere — or make a mix of it

A **substitute** swaps a block wherever CityWorld places it: generated buildings, roads, decoration and schematics.

`data/cityworld/data_maps/block/substitute.json` (same path on every version)

```json
{
  "replace": false,
  "values": {
    "minecraft:iron_block": "minecraft:smooth_stone",
    "minecraft:stone_bricks": [
      { "block": "minecraft:stone_bricks", "weight": 60 },
      { "block": "minecraft:mossy_stone_bricks", "weight": 25 },
      { "block": "minecraft:cracked_stone_bricks", "weight": 15 }
    ],
    "minecraft:netherrack": { "with": "minecraft:granite", "realms": ["overworld"] }
  }
}
```

- A plain id swaps one for one; a weighted list places a mix, fixed by position so the same seed builds the same
  mix; `realms` limits an entry to `overworld`, `nether` or `end`.
- A block from another mod needs a condition so the file still loads without it:

  ```json
  "examplemod:thing": {
    "neoforge:conditions": [ { "type": "neoforge:mod_loaded", "modid": "examplemod" } ],
    "value": { "with": "examplemod:other" }
  }
  ```

- Stairs and slabs keep their facing and shape when swapped for stairs and slabs.

**Check:** `/reload` reaches this one, so the next new chunk shows it; F3 on a block that should have been swapped.

## 4. Set what one part of a building is made of

A **per-part palette** says what one part is made from, and only that part: office walls, house roofs, the road.
They ship empty; filling one draws that part from your blocks alone.

Apocalypse office walls in weathered brick, every style's roads in blackstone:

`data/cityworld/tags/block/palette/apocalypse/building/wall.json`

```json
{
  "values": [
    "minecraft:mossy_stone_bricks",
    "minecraft:cracked_stone_bricks",
    { "id": "chipped:etched_stone_bricks", "required": false }
  ]
}
```

`data/cityworld/tags/block/palette/street/surface.json`

```json
{ "values": [ "minecraft:blackstone" ] }
```

The 48 parts (`building/wall`, `house/roof`, `shack/floor`, `factory/smokestack`, `street/sidewalk`…) are listed
under [Per-part palettes](Building-Palettes#per-part-palettes-from-614). A tag has no weights: for "mostly A, some
B" add a weighted substitute (example 3) on top. The same parts can be given for one biome (example 13), one world
type's look (example 17) or one district (example 18).

## 5. Add a building of your own

Build it, save it with WorldEdit (`//copy`, `//schem save mybank`), and drop the file in the family folder for the
district it belongs in. This is a file in the instance's config, not a datapack:

```
config/cityworld/schematics/
└── Lowrise/
    ├── mybank.schem
    └── mybank.schem.yml
```

`mybank.schem.yml`

```yaml
Title: "First National"
OddsOfAppearance: 0.15
GroundLevelY: 1
Decayable: true
Driveway: south 4-9
```

- The **folder** decides the district (`Highrise`, `Midrise`, `Lowrise`, `Municipal`, `Industrial`,
  `Neighborhood`, `Park`, `Farm`, `Nature`…) and the biggest footprint it may have (4×4 chunks for most, 9×9 for
  `Municipal` and `Nature`). A copy in two folders appears in both.
- `GroundLevelY` is how many bottom layers sit **below** ground. In a city family the ground is the pavement, one
  above the road, so a forecourt that should meet the road flush wants `1`.
- `Driveway: south 4-9` says its own ground meets its south edge at blocks 4–9: CityWorld turns and sites the
  build so that edge faces a road, drops the kerb there and paves out to the road.
- `OddsOfAppearance` is per district square (10×10 chunks). Keep it modest; `0.3` is common, `0.01` a landmark.

Every key is on [Custom Schematics](Custom-Schematics#the-sidecar-odds-depth-and-a-title). **Check:** the log lists
every schematic it indexed at startup (`SchematicLibrary: indexed …`); `/cityschem mybank` pastes it by hand;
`/cityfind "First National"` finds a placed one.

### Or ship it in a datapack or a mod (from 7.4)

The config folder is one player's install. To ship a building in a datapack or a mod's jar, put the same two files
under `data/`, with the family folder **in lower case** (Minecraft refuses a capital in a datapack path):

```
data/mypack/cityworld/schematics/
└── lowrise/
    ├── mybank.schem
    └── mybank.schem.yml
```

The sidecar is the schematic's whole file name plus `.yml`, and takes every key above. One more is for a mod with a
world type of its own (example 16): `Look: brutalist` keeps the building to worlds of that look, and out of every
other world. **Check:** the log's `SchematicLibrary: +1 schematics from datapacks` at world start.

### Or describe it instead of building it (from 7.4)

A building CityWorld should **draw** (a kind of tower, a station, a block of flats) is one JSON file, a
[building kind](Building-Kinds). This makes one midrise building in five a glass apartment tower of twelve to
twenty floors:

```json
// data/mypack/cityworld/building/glass_flats.json
{
  "title": "Glass apartments",
  "districts": ["midrise"],
  "placement": { "kind": "infill", "odds": 0.2, "floods": true },
  "floors": { "above": [12, 20] },
  "walls": { "flat": true, "across": ["glass"], "up": ["band"] },
  "palette": { "wall": ["minecraft:white_concrete"], "window": ["minecraft:light_blue_stained_glass"] },
  "interior": { "ground": ["cityworld:lounges"], "floors": ["cityworld:flats"] }
}
```

Kinds are planned in worlds made with 7.4 or later. The fire station and police station CityWorld ships are kinds
too: the same page shows how to change or remove them.

## 6. Change what is inside a building you did not make

A **fit-out** swaps blocks and hangs item frames inside any schematic, yours or CityWorld's, without a new file.
Put a mod's slot machine in the Winchester and a shotgun over the bar:

`data/mypack/cityworld/schematic_fitout/winchester.json`

```json
{
  "schematic": "winchester",
  "blocks": [
    { "pos": [5, 11, 10], "block": "phoenix:phoenix[facing=east]", "requires_mod": "phoenix" },
    { "pos": [5, 12, 10], "block": "minecraft:air",                 "requires_mod": "phoenix" }
  ],
  "frames": [
    { "pos": [2, 14, 6], "facing": "east", "item": "gbg:shotgun", "requires_mod": "gbg" }
  ]
}
```

Positions are the schematic's own (x, y up from its bottom layer, z) and are turned with the building. A block's
NBT goes in `/setblock` braces; an item's data in `/give` syntax for the version. [Schematic
fit-outs](Building-Palettes#schematic-fit-outs) has the rest, including a mod block whose facing lives in its data.

**Check:** the log's `CityWorld fit-outs: N file(s) for M schematic(s)` at startup, then `/cityschem winchester`.

## 7. Spawn something in a lot, a district or a schematic

The `cityworld:spawn` registry puts an entity, a parked vehicle or a block with its data wherever you say.
CityWorld ships none. Four files, one thing each:

**Guards inside civic and office buildings** — `data/mypack/cityworld/spawn/guards.json`

```json
{
  "requires_mod": "guardvillagers",
  "entity": "guardvillagers:guard{PersistenceRequired:1b}",
  "lots": ["structure"],
  "districts": ["municipal", "highrise"],
  "at": "indoors",
  "odds": 0.25,
  "count": 1,
  "count_max": 2
}
```

**A car on every condo's forecourt** — `data/mypack/cityworld/spawn/condo_car.json`

```json
{
  "vehicle": "car",
  "schematics": ["Condo"],
  "at": "driveway",
  "odds": 1.0
}
```

**A vending machine in the shops** — `data/mypack/cityworld/spawn/vending.json`

```json
{
  "requires_mod": "vending",
  "block": "vending:vending_machine[facing=north]",
  "lots": ["StoreBuildingLot", "CornerShopLot", "MallLot"],
  "at": "indoors",
  "odds": 0.3
}
```

**Zombie spawners in a ruined city** — `data/mypack/cityworld/spawn/zombie_spawners.json`

```json
{
  "block": "minecraft:spawner{SpawnData:{entity:{id:\"minecraft:zombie\"}}}",
  "lots": ["structure"],
  "styles": ["apocalypse"],
  "at": "indoors",
  "odds": 0.1
}
```

The zombies CityWorld puts in the streets are placed once, and vanilla removes them once no player is near; a
spawner keeps making them. What an Apocalypse world does already, and how to have more people on its streets:
[More zombies in an Apocalypse city](Configuring-CityWorld#recipes).

- `lots` are lot class names exactly as F3 shows them, or the kinds `structure`, `road`, `roundabout`, `nature`;
  `districts` are the building families; `schematics` are file names without the extension; `places` are the
  town or district names from `naming`; `styles`, `environments` and `land` narrow further.
- `at` is `outdoors` (ground, roof or road), `indoors` (a floor with something over it), `anywhere`, or `driveway`.
  From 7.4 it can also be a place on the outside of the city: a wall, an alley, a pavement, a roof (example 19).
- `odds` is **per matching chunk** — a district has a hundred — so start low.
- Entities are written into the chunk as saved data, not spawned: give a mob its gear in the data, and mods that
  react to spawns do not see it.

Every field: [Spawns](Building-Palettes#putting-anything-in-the-city-spawns-from-70). **Check:** the log names every
file read and every one skipped and why (`CityWorld spawns:`).

**A Pokémon on the city's streets (Cobblemon)** — `data/mypack/spawn_pool_world/city_meowth.json`

Cobblemon spawns are Cobblemon's own files, not CityWorld's registry — but with CityWorld every spawn position in a
city carries markers (`cityworld:city`, `cityworld:street`, `cityworld:sewer`, `cityworld:district/industrial`,
`cityworld:lot/hospital`…), so a condition can ask for one:

```json
{
  "enabled": true,
  "neededInstalledMods": ["cobblemon"],
  "spawns": [
    {
      "id": "mypack-meowth-street",
      "pokemon": "meowth",
      "presets": ["natural"],
      "type": "pokemon",
      "context": "grounded",
      "bucket": "common",
      "level": "5-20",
      "weight": 10,
      "condition": { "markers": ["cityworld:street"] }
    }
  ]
}
```

CityWorld's own two pool files (`cityworld_city.json`: Cobblemon's urban species on `cityworld:city`;
`cityworld_districts.json`: Grimer in industry, Zubat in the sewers…) are overridden by a file of the same path, so
an empty `spawns` list turns either off. The markers: [Cobblemon](Building-Palettes#cobblemon-what-the-city-tells-its-spawner-from-71).
**Check:** stand in a street and `/checkspawns common` (Cobblemon's command) should list your species.

## 8. Add an item to the loot

Every table ends by rolling an empty `_extra` table named after it. Replace the hook and your items join that
table's rolls without touching CityWorld's own list:

`data/cityworld/loot_table/chests/building_extra.json` (1.20.1: `loot_tables/`)

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        { "type": "minecraft:item", "name": "minecraft:emerald", "weight": 3 },
        { "type": "minecraft:item", "name": "mymod:canned_beans", "weight": 10 }
      ]
    }
  ]
}
```

- The hook is one entry among the parent's, so it lands in **some** chests (about one in five for `building`). For
  every chest, replace the parent table instead, or use a loot modifier.
- The hooks: `building_extra`, `nightstand_extra`, `food_extra`, `shop_<trade>_extra`, `mall_<shop>_extra`,
  `hospital_extra`, `vault_floor3_extra`… every table is on [Loot Tables](Loot-Tables).
- **26.3 has a different loot format** (typed rolls); copy a vanilla table from that version as the shape.

**Your own building's chests:** either `Loot: mypack:chests/mybank` in its sidecar, or a table at
`data/cityworld/loot_table/chests/schematic/mybank.json` (the file name in lower case).

**A mod block that must stay empty** (a machine, not a chest) goes in `data/cityworld/tags/block/loot/never.json`;
one that holds a single food item (a cutting board) in `loot/food.json`.

**Check:** `/loot give @s loot cityworld:chests/building_extra` rolls the hook itself, so you can see your items
without finding a chest.

## 9. Add an animal to the zoos

Two files: the animal, and the pen it lives in.

`data/mypack/cityworld/zoo/animal/giraffe.json`

```json
{
  "entity": "examplezoo:giraffe",
  "name": "Giraffes",
  "weight": 2,
  "count": { "min": 2, "max": 4 },
  "size": "tall",
  "habitat": "mypack:savanna",
  "requires_mod": "examplezoo"
}
```

`data/mypack/cityworld/zoo/habitat/savanna.json`

```json
{
  "ground": "minecraft:coarse_dirt",
  "scatter": [ { "block": "minecraft:grass_block", "chance": 0.3 } ],
  "water": "pool",
  "plants": [ { "block": "minecraft:short_grass", "count": 6 } ],
  "trees": [ { "log": "minecraft:acacia_log", "leaves": "minecraft:acacia_leaves", "count": 1 } ],
  "fence": "minecraft:dark_oak_fence",
  "gate": "minecraft:dark_oak_fence_gate"
}
```

To take one of CityWorld's own out, ship `data/cityworld/cityworld/zoo/animal/panda.json` with `"weight": 0`. The
fields are under [Zoos](Building-Palettes#zoos). **Check:** `/cityfind lot zoo tp`.

## 10. Structures: turn villages on, keep a mod's dungeons out of town

**Villages (and any vanilla or mod structure):** `data/cityworld/tags/worldgen/structure_set/allowed.json`

```json
{
  "replace": false,
  "values": [
    "minecraft:villages",
    { "id": "dungeons_arise:small_blimp", "required": false }
  ]
}
```

The Structures page of Customize does the same by clicking. CityWorld reserves the structure's real footprint and
shapes the ground to meet it. (A world made with 7.3 or later in a city-on-ordinary-ground style places every
installed set but mineshafts without this file, all kept to the wild; the tag still decides for older worlds and
the other styles, and a set it holds is placed in any world.)

**Keep a set out of the city, in the wild only:** `data/cityworld/tags/worldgen/structure_set/wilderness_only.json`

```json
{ "replace": false, "values": [ { "id": "arboria:lake_common", "required": false } ] }
```

**Place a set only when another mod is installed:** `data/cityworld/data_maps/worldgen/structure_set/placed_sets.json`.
A tag entry cannot carry a condition; a data map entry can. This is how CityWorld itself places vanilla's villages
(with their Pokémon Centers) and Cobblemon's own structures when Cobblemon is present, in the wild only:

```json
{
  "values": {
    "minecraft:villages": {
      "neoforge:conditions": [{ "type": "neoforge:mod_loaded", "modid": "cobblemon" }],
      "value": { "allow": true, "wild": true }
    }
  }
}
```

`allow` defaults to true (`false` takes a tagged set away while the mod is present); `wild` keeps the set out of the
city's platmaps, like `wilderness_only`. The Structures page shows the result as the set's default tick.

**Tell CityWorld how the ground should meet your structure:** `data/cityworld/data_maps/worldgen/structure/structure_fit.json`

```json
{
  "values": {
    "mymod:watchtower": { "clearance": 6, "beard": true }
  }
}
```

`beard` builds the ground up to the structure's floor, `shave` cuts it down to its box, `clearance` keeps that
many blocks of flat ground round it, and `reserve` keeps the city off the chunks an underground structure's
entrance comes up through.

**Check:** `/cwlocate structure minecraft:village` in a new world.

## 11. Change a setting for a world type

Settings live in `data/cityworld/cityworld/world_settings/<entry>.json`, one entry per world type: `modern` for the
Modern city, `apocalypse` for Apocalypse, `default` for the rest. **Your file replaces the shipped entry**, so copy
the shipped one from `config/cityworld/settings-example/` and change what you need. Rarer car parks and no
oceans, in `modern.json`:

```json
{
  "...": "everything else as shipped",
  "roads": { "carParks": { "enabled": true, "oddsOfSurface": 0.005, "oddsOfMultiStorey": 0.005 } },
  "cities": { "oceans": { "enabled": false } }
}
```

Every setting and its default: [Configuring CityWorld](Configuring-CityWorld). A world made with Customize keeps its
settings inside the world, so a settings pack added later does not change it.

## 12. Make your mod's furniture appear (mod authors)

Two files in your jar, no dependency: a tag saying what your blocks are, and a data map saying which way they face.

`data/cityworld/tags/block/furniture/chair.json`

```json
{ "replace": false, "values": [ "yourmod:oak_dining_chair", "yourmod:birch_dining_chair" ] }
```

`data/cityworld/data_maps/block/furniture.json` (not on 1.20.1, where it would replace CityWorld's map: ship the tag only)

```json
{
  "values": {
    "yourmod:oak_dining_chair": { "facingOffset": 180 }
  }
}
```

The facing rule, multi-block layouts (sofas, double beds) and the vocabulary route for a whole family of sets are
under [Furniture](Building-Palettes#furniture). **Check:** the log's furniture pool counts at startup, then any
dining room.

## 13. A different city in each biome

A **biome theme** gives the buildings in some biomes their own per-part palettes (example 4). Two files make one:
the theme, naming its biomes, and a palette under the theme's name. A swamp town of mangrove and mud brick:

`data/mypack/cityworld/palette_theme/swamp.json`

```json
{
  "biomes": ["minecraft:swamp", "minecraft:mangrove_swamp", "#c:is_swamp", "swamp", "bayou", "marsh"]
}
```

`data/cityworld/tags/block/palette/biome/swamp/building/wall.json`

```json
{ "values": ["minecraft:mangrove_planks", "minecraft:mud_bricks", "minecraft:mossy_stone_bricks"] }
```

A biome list takes full ids, `#` biome tags, plain **words** (any biome of any mod with the word in its name, so
`bayou` reaches a biome mod's bayous) and `!` to leave some out. The parts a theme does not fill keep the style's
palette or CityWorld's own. One building is always one theme, and streets do not change. The whole of it, and what
happens when two themes want the same biome: [Palettes by biome](Building-Palettes#palettes-by-biome-from-73).
The Biome Palettes add-on is ten ready-made themes to copy from.

**A building for one biome.** A [schematic of your own](#5-add-a-building-of-your-own) takes the same list in its
`.yml`, and then appears only there:

```yaml
# adobe_house.nbt.yml
Biome: desert, badlands
```

## 14. Vehicles, sign packs, biomes

Pointers, because each has its own worked example:

- **A parked vehicle** from an Immersive Vehicles pack or Ultimate Car Mod: one file in `cityworld/vehicle/`, or
  let `scripts/gen_iv_vehicles.py` write it from the pack's jar —
  [Parked vehicles](Building-Palettes#parked-vehicles-immersive-vehicles). From 7.4 the vehicle may simply be an
  entity of your own mod (`"vehicle": "mymod:hover_car"`): [Any mod's own
  vehicles](Building-Palettes#any-mods-own-vehicles-from-74).
- **Road signs** on IV poles from another sign pack: one file in `cityworld/pole_signs/` —
  [Road signs](Building-Palettes#road-signs-on-immersive-vehicles-poles-from-70).
- **Force a biome** CityWorld's climate never picks, **give a biome its ground**, or point CityWorld at a biome
  datapack's world preset — [Biome Mods](Biome-Mods#datapack-recipes).
- **A whole look** — plainer cities, no free iron — is the Neutral Palette add-on, a pack of substitutes you can
  copy and change.

## 15. A room laid out by a file

A `cityworld:room` file lays out one room of a building's floor, or of a house, and is offered beside CityWorld's
own rooms. A reading corner for flats and reading rooms, in plain blocks:

`data/mypack/cityworld/room/reading_corner.json`

```json
{
  "for": ["flat", "library/reading"],
  "weight": 2,
  "size": [3, 3],
  "pieces": [
    { "block": "minecraft:bookshelf", "at": "wall", "count": 3 },
    { "block": "minecraft:bookshelf", "at": "wall", "y": 1, "count": 3 },
    { "block": "minecraft:lectern", "cell": [1, 0, 1], "facing": "out" },
    { "block": "minecraft:lantern", "at": "wall", "y": 2, "chance": 0.5, "required": false }
  ],
  "keep_clear": [[1, 2]]
}
```

- A room is seen from inside, **facing its wall**. A `cell` is `[along, up, out]`: along the wall from the left, up
  from the floor, and out from the wall (0 is against it). A building's rooms are three by three; a house's are its
  own rooms, and the file is tried against each of their walls.
- `at` places a piece by a keyword instead of a cell: `wall` (the row against it), `front` (the far row), `corner`,
  `side`, `middle` or `any`. `y` lifts it, so the second row of shelves stands on the first. `count` places that many,
  each in its own cell.
- `facing` is the way the piece looks: `out` (the default), `wall`, `left` or `right`. A block keeps the meaning of
  its own `facing` property, so a vanilla stair used as a seat with its back to the wall is `"facing": "wall"`.
- `pool` in place of `block` takes one block from a tag: `"pool": "cityworld:furniture/sofa"` seats the room on
  whatever furniture mod is installed.
- `required` (the default) means the room is not drawn if that piece has nowhere to stand; CityWorld's own room goes
  there instead. A `block` whose id does not exist drops the whole file, so a mod's block needs `"requires":
  ["mymod"]` (a list of mod ids).
- `weight` is its share: each of CityWorld's own rooms of the kind weighs 1 (a floor of flats has seven), a house
  room's own furnishing 3. `"builtin": "replace"` leaves CityWorld's rooms out wherever the file is offered.
- `for` names: `flat`, `office`, `office/private`, `office/lounge`, `library/reading`, `store/books`, `warehouse`,
  `school`, `station/cells`, `house/kitchen`, `house/bedroom`, and the rest on
  [Rooms as data](Building-Palettes#rooms-as-data-rooms-from-74). `any` is every one of them.

**From a template.** Build the room's contents, save them with a structure block, and name the file. A tea corner
three wide and two deep:

`data/mypack/cityworld/room/tea_corner.json`

```json
{ "for": ["flat", "office/lounge"], "size": [3, 2], "template": "mypack:rooms/tea_corner" }
```

The template is `data/mypack/structure/rooms/tea_corner.nbt` (1.20.1: `structures/`). Build it with its front to
the north: its back row (the highest z) is the one that stands against the wall. It must fit the room (three by
three at most in a building) and be lower than the ceiling. It is placed as built, with no swaps or palettes, and a
file may give `pieces` as well, placed after it.

**A floor of your own building kind.** A building kind (example 5) can name an interior made only of room files.
Give it a name with your namespace:

`data/mypack/cityworld/building/labs.json`

```json
{
  "title": "Research labs",
  "districts": ["industrial"],
  "placement": { "kind": "infill", "odds": 0.1 },
  "floors": { "above": [3, 5] },
  "interior": { "floors": ["mypack:lab"] }
}
```

`data/mypack/cityworld/room/lab_bench.json`

```json
{
  "for": ["mypack:lab"],
  "size": [3, 3],
  "pieces": [
    { "block": "minecraft:brewing_stand", "at": "wall", "count": 2 },
    { "block": "minecraft:cauldron", "at": "corner" },
    { "block": "minecraft:crafting_table", "at": "front", "required": false }
  ]
}
```

Only files `for` `mypack:lab` (or `any`) are drawn on those floors, and CityWorld's own rooms never compete there. A
room no file fits is left bare, and a floor name no file answers is logged once.

**Check:** the log's `CityWorld rooms: N file(s)` when a world loads. A file missing from the count was dropped (a
`block` that does not exist, or a mod in `requires` that is not installed). `treasures.interiors.roomFiles: false`
in a world's settings turns every room file off; the kind's floors are then bare.

## 16. A world type of your own, with a Customize button

A world type is a world preset, a settings entry for it and a name. These files make "CityWorld: Brutalist" in the
World Type button:

`data/mypack/worldgen/world_preset/brutalist.json`: a copy of CityWorld's own
[`city.json`](https://github.com/Sablednah/CityWorld-ReForged/blob/master/src/main/resources/data/cityworld/worldgen/world_preset/city.json)
with one line changed in the overworld:

```json
"settings": "mypack:brutalist",
```

Leave `"made_with"` as it is in the copy. It is the CityWorld version the world was made with, and features from
7.4 (building kinds, overhead lines, traffic lights, boulevards) are only planned in worlds stamped 74 or later.

`data/minecraft/tags/worldgen/world_preset/normal.json` puts it in the list:

```json
{ "replace": false, "values": ["mypack:brutalist"] }
```

`data/mypack/cityworld/world_settings/brutalist.json` is its settings: copy `modern.json` from
`config/cityworld/settings-example/` (a setting left out takes CityWorld's built-in default, not Modern's), and
give the world a look in its `world` group (example 17):

```json
"world": { "...": "as in modern.json", "look": "brutalist" }
```

`assets/mypack/lang/en_us.json` names it:

```json
{ "generator.mypack.brutalist": "CityWorld: Brutalist" }
```

**The Customize button** comes with CityWorld's own world types only, unless a mod asks for it. Ask in your mod's
`neoforge.mods.toml` (`META-INF/mods.toml` on Forge 1.20.1); it is a declaration, so a mod with no code can too:

```toml
[modproperties.mypack]
cityworld_customize = "mypack:brutalist"
```

The screen opens on your settings, and its Style row is held, because a change of style would load that style's
settings in place of yours. A datapack can carry the three `data/` files (chosen on the Create World screen's Data
Packs page), but not the name, which is a resource, nor a `mods.toml`: its world type shows its raw key and has no
Customize button.

**Check:** your name in the World Type list, and the log's `CityWorld: Customize is offered for the world type
mypack:brutalist` when the game starts. The [CityWorld: Cyberpunk](https://github.com/Sablednah/CityWorld-Cyberpunk)
mod is a whole world type built this way, on nothing but the surfaces in examples 15 to 23: its own blocks, and
everything about where they go in data files. [Make a city of your own](Make-a-City-of-Your-Own) walks through it file
by file.

## 17. A look for your world type

A world whose settings name a look (`"look": "brutalist"`, example 16) reads that look's palettes, pools and block
swaps before anyone else's. Worlds that do not name it are untouched, so a Modern world on the same install stays
Modern. The name is lower-case letters, digits, `_`, `-` and `.`.

**Its buildings.** Any part from example 4, under `palette/look/<look>/`:

`data/cityworld/tags/block/palette/look/brutalist/building/wall.json`

```json
{ "values": ["minecraft:gray_concrete", "minecraft:light_gray_concrete", "minecraft:polished_andesite"] }
```

`data/cityworld/tags/block/palette/look/brutalist/building/window.json`

```json
{ "values": ["minecraft:gray_stained_glass"] }
```

**Any other pool.** A copy of a pool under `look/<look>/` replaces it in that world: fences, doors, lamps, furniture,
decor. Every park fence in concrete country made of nether brick:

`data/cityworld/tags/block/look/brutalist/fittings/fence.json`

```json
{ "values": ["minecraft:nether_brick_fence"] }
```

An empty or missing copy falls back to the shared pool, so a look names only what it changes.

**Every block of one kind, swapped.** CityWorld stands many small things from blocks it names itself (a sign's post,
a railing, a pit prop). A `look_swap` file swaps them in that look's worlds only:

`data/mypack/cityworld/look_swap/no_wood.json`

```json
{
  "look": "brutalist",
  "swaps": {
    "minecraft:oak_fence": "minecraft:andesite_wall",
    "minecraft:spruce_fence": [ { "block": "minecraft:andesite_wall", "weight": 3 }, { "block": "minecraft:cobblestone_wall" } ]
  },
  "joined": {
    "minecraft:oak_fence": "minecraft:iron_bars",
    "minecraft:spruce_fence": "minecraft:iron_bars"
  }
}
```

`swaps` is for a block standing alone, `joined` for one that is part of a run (a railing, a pen, a fence in a
schematic with another beside it). Without `joined`, a swap to a block that does not join the same way breaks every
railing into posts. Properties both blocks share carry over, so a fence swapped for iron bars stays joined up. Every
block id must exist, or the file is not read: a mod's blocks go in a mod's own file.

The same name keeps other files to this world type: `"looks": ["brutalist"]` in a room, wrap, shop kind or flying
thing, `"styles": ["brutalist"]` in a spawn file, `Look: brutalist` in a schematic's sidecar.

**Check:** the log's `CityWorld look swaps: N block(s) for look(s) [brutalist]`, then a new world of your type.
Full rules: [A look for one world type](Building-Palettes#a-look-for-one-world-type-and-palettes-by-district-from-74).

## 18. Districts: their own blocks, and a different mix

A city is dealt districts: `highrise`, `midrise`, `lowrise`, `municipal`, `industrial`, `construction`,
`neighborhood`, `farm`, `park`, `outland`, `nature`, and `shopping` (only where a mix deals it). F3 shows the one you
stand in.

**A palette for one district, in every world.** Glass towers downtown:

`data/cityworld/tags/block/palette/district/highrise/building/window.json`

```json
{ "values": ["minecraft:light_blue_stained_glass", "minecraft:cyan_stained_glass"] }
```

Inside a look, `palette/look/<look>/district/<district>/<part>` does the same for that world type only. The order a
part is read in, first filled tag wins: the look's district, the look, the biome theme, the district, the style, the
general palette.

**Any pool for one district.** `district/<district>/<pool>`, read while a chunk of that district is drawn. To add to a
pool rather than replace it, name the pool itself among the values. Cacti and bamboo among the lowrise flats' pot
plants:

`data/cityworld/tags/block/district/lowrise/decor/floor.json`

```json
{ "values": ["#cityworld:decor/floor", "minecraft:potted_cactus", "minecraft:potted_bamboo"] }
```

A pool a lot picks while it is still being planned (its fence, its door) has no district yet and reads the look's
copy or the shared pool.

**A different mix of districts.** `cities.districtMix` in a settings entry re-deals them. CityWorld's own rule (how
wild the ground is, or on vanilla land how far from the middle) still decides where each district falls; the mix
says what it becomes. Two farms in three become lowrise, and one tower district in four a shopping district:

```json
"cities": {
  "...": "as in modern.json",
  "districtMix": {
    "farm": { "lowrise": 2, "farm": 1 },
    "highrise": { "highrise": 3, "shopping": 1 }
  },
  "districtGrain": 2
}
```

Weights are whole numbers; a district names itself to keep a share, and one the mix does not name is left alone.
`districtGrain` (1 to 8) deals the mix to squares of that many districts a side, so the shops come in clumps.
**Check:** F3's district on a new world.

## 19. Dress the outside of buildings: walls, alleys, pavements, roofs

A spawn file (example 7) from 7.4 can place on the outside of the city: `facade` (against a building's outside wall),
`alley` (at ground level against a building's wall in its own lot), `sidewalk` (on a road's pavement, facing the
road), `roof`, `market`, `gap` and `overstreet`. A block with a horizontal `facing` is turned away from its wall, so
one file serves all four sides.

**Banners above the shopfronts** — `data/mypack/cityworld/spawn/shop_banners.json`

```json
{
  "block": "minecraft:red_wall_banner",
  "districts": ["lowrise", "midrise"],
  "at": "facade",
  "odds": 0.3,
  "count": 1,
  "count_max": 3,
  "grounded": true
}
```

`facade` alone is 3 to 6 blocks above the street, above the doors and clear of heads. `grounded` keeps the banner off
anything that is not standing on the ground (an airship's flank is a wall too).

**Vent panels all the way up a tower** — `data/mypack/cityworld/spawn/tower_vents.json`

```json
{
  "block": "minecraft:iron_trapdoor[open=true]",
  "districts": ["highrise"],
  "at": "facade:8-250",
  "per": 24,
  "odds": 0.5,
  "count": 1,
  "count_max": 2,
  "row": 2,
  "stack": 2,
  "whole": true
}
```

`facade:8-250` is the band, in blocks above the street; it ends where the wall does. `per: 24` gives the `odds` and
`count` to each 24 blocks of the band, so the top of a tower is dressed like its bottom. `row` and `stack` make each
one two wide and two high, and `whole` places all four or none. An open trapdoor turned away from the wall lies flat
against it.

**Barrels in the alleys** — `data/mypack/cityworld/spawn/alley_barrels.json`

```json
{
  "block": "minecraft:barrel[facing=up]{LootTable:\"cityworld:chests/building\"}",
  "districts": ["lowrise", "industrial"],
  "at": "alley",
  "odds": 0.4,
  "row": 2
}
```

A barrel's `facing` is not horizontal, so it is not turned; its data rolls a loot table when it is opened.

More in one line each:

- Pots on the pavement: `{ "block": "minecraft:potted_azalea_bush", "at": "sidewalk", "odds": 0.2 }`.
- Aerials on tall roofs only: `{ "block": "minecraft:lightning_rod", "at": "roof:20", "odds": 0.5, "count": 1, "count_max": 3 }`
  (`roof` alone is anything 8 or more above the street).
- A girder across a street between two walls: `{ "block": "minecraft:polished_blackstone_wall", "at": "overstreet:9-14", "row": 24, "run": "across", "odds": 0.1 }`.
- A fire escape up a wall from three templates of your own:
  `{ "structure": "mypack:fire_escape/middle", "structure_bottom": "mypack:fire_escape/bottom", "structure_top": "mypack:fire_escape/top", "every": 4, "stack": 16, "at": "alley", "odds": 0.3 }`.
  Each piece is saved as if against a wall on its south side; it climbs until the wall ends.

`market`, `gap`, cables strung between walls (`run: span`), `view`, `windows`, `pad` and the rest:
[Spawns](Building-Palettes#putting-anything-in-the-city-spawns-from-70). **Check:** `CityWorld spawns:` in the log,
then a new district.

## 20. A kind of shop

A shop kind is one of CityWorld's fifteen trades under another name, with its own counter, wares and stock. One
greengrocer in three becomes a florist:

`data/mypack/cityworld/shop_kind/florist.json`

```json
{
  "trade": "greengrocer",
  "name": "Florist",
  "mat": "minecraft:pink_carpet",
  "wares": ["minecraft:potted_red_tulip", "minecraft:potted_azure_bluet", "minecraft:potted_oxeye_daisy"],
  "loot": "mypack:chests/shop_florist",
  "share": 0.33
}
```

`data/mypack/loot_table/chests/shop_florist.json` (1.20.1: `loot_tables/`; 26.3's format differs, see example 8)

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": { "type": "minecraft:uniform", "min": 3, "max": 6 },
      "entries": [
        { "type": "minecraft:item", "name": "minecraft:poppy" },
        { "type": "minecraft:item", "name": "minecraft:dandelion" },
        { "type": "minecraft:item", "name": "minecraft:lilac" },
        { "type": "minecraft:item", "name": "minecraft:peony" }
      ]
    }
  ]
}
```

- `trade` is one of `newsagent`, `greengrocer`, `fishmonger`, `butcher`, `apothecary`, `bookshop`, `cartographer`,
  `fletcher`, `builders_merchant`, `armourer`, `toolsmith`, `weaponsmith`, `cobbler`, `draper` (and `pokemart` with
  Cobblemon). The shop stays that trade to the API and `/cityfind`.
- `counter` (an id or `#tag`), `mat`, `wares` (ids or `#tags`, stood beside the counter), `loot` and `profession`
  each default to the trade's own; `share` is how many of the trade's shops become this kind.
- `looks`, `styles`, `districts` and `requires_mod` narrow it.

**Check:** the log's `CityWorld shop kinds: 1 for 1 trade(s)`; a florist's signs say "Florist", and F3 and
`/cityinfo` name the kind. Every field: [Kinds of shop](Building-Palettes#kinds-of-shop-from-74).

## 21. What flies over the wild

CityWorld's hot-air balloons and flying saucers can be a build of yours. Build it (24 by 24 at most), save it with a
structure block as `data/mypack/structure/zeppelin.nbt` (1.20.1: `structures/`), and name it:

`data/mypack/cityworld/airborne/zeppelin.json`

```json
{
  "stands_for": "balloon",
  "structure": "mypack:zeppelin",
  "height": [28, 44],
  "tether": "minecraft:chain",
  "title": "Zeppelin",
  "weight": 1
}
```

- `stands_for` is `balloon` or `saucer`. Once a file fits a world, every balloon (or saucer) there is one of the
  files, picked by `weight` from the seed and where it flies: CityWorld's own takes no share. To leave other worlds
  theirs, keep the file to a look (`"looks": ["brutalist"]`) or a style.
- `height` is how far its lowest layer hangs above the ground: a number or `[min, max]`.
- `tether` runs a block up the middle to its underside (build something at the middle of its lowest layer for it to
  meet), from `base` if you name one: a template stood on the ground under it, a mooring mast.
- It is set over the middle of its chunk and turned one of four ways.

They fly only where airborne structures are on (`features.includeAirborneStructures`, off in Apocalypse). **Check:**
the log's `CityWorld airborne: 1 file(s)`, then `/cityfind lot balloon` in a new world. A template that cannot be
found, or one over 24 blocks across, is logged, and CityWorld's own balloon flies in its place.

## 22. Things as a block of yours (wraps)

A wrap file stands something CityWorld draws as one block of yours: every block of a park tree, a boulevard's trees,
or a plaza's sculpture. A glass tree on a lamp, in one park tree in five:

`data/mypack/cityworld/wrap/glass_trees.json`

```json
{
  "target": "tree",
  "block": "minecraft:white_stained_glass",
  "odds": 0.2,
  "under": "minecraft:sea_lantern",
  "districts": ["park"]
}
```

- `target` is `tree` (a tree CityWorld plants, one roll a tree), `street_tree` (a boulevard's trees, one roll a
  street, so they match) or `art` (a plaza's or a roundabout's sculpture, and what stands on a monument's base).
- `block` is a block id, placed as it is (no properties). If it has a block entity, that is told the block it stands
  in for under `cityworld_wrapped`, so a mod's hologram block can draw the tree it replaces.
- `under` replaces what the tree stood on (trees only). `looks`, `styles` and `districts` narrow it.
- Files are read in id order; the first that fits and whose roll comes up wins.

**Check:** the log's `CityWorld wraps: 1 file(s)`, then the parks of a new world. Every field: [Things as a block of
yours](Building-Palettes#things-as-a-block-of-yours-wraps-from-74).

## 23. Overhead lines and traffic lights (mod authors)

A mod with a utility pole and a wire, or a traffic signal, has them stood in the streets by tags. Everything below is
in the `cityworld` namespace and marked optional.

**Poles and wires.** The pole, then its arm and wire in tags named after the pole:

`data/cityworld/tags/block/fittings/utility_pole.json`

```json
{ "replace": false, "values": [ { "id": "mymod:wooden_pole", "required": false } ] }
```

`data/cityworld/tags/block/utility_pole/mymod/wooden_pole/arm.json`

```json
{ "replace": false, "values": [ { "id": "mymod:crossarm", "required": false } ] }
```

`data/cityworld/tags/block/utility_pole/mymod/wooden_pole/wire.json`

```json
{ "replace": false, "values": [ { "id": "mymod:power_line", "required": false } ] }
```

One pole kind is picked for a world. It stands on the kerb of a street with its arm beside its top, over the road,
`facing` the pole. The wire is strung through the arms down the street, through junctions and round bends. Each cell
of wire is set with `facing` toward the nearer arm, an integer property `distance` (how many cells from that arm, at
most 15) and a boolean `isend` (true at the middle of the span), as a mod that works out its own sag needs; a property
your block does not have is left alone. With no arm the pole stands alone; with no wire there is no line.

**Traffic lights.** The head, then its post in a tag named after the head:

`data/cityworld/tags/block/fittings/traffic_light.json`

```json
{ "replace": false, "values": [ { "id": "mymod:signal_head", "required": false } ] }
```

`data/cityworld/tags/block/traffic_light/mymod/signal_head/post.json`

```json
{ "replace": false, "values": [ "minecraft:polished_blackstone_wall" ] }
```

A post three blocks high stands on each of a junction's two corners without a street lamp, and a head at its top
toward each street, its back to the post. A mod whose `facing` is the head's back says so with a `facingOffset` in
the furniture data map (example 12). Give every head a post: without one the heads hang in the air at the post's
height.

**How many.** In a world's settings, `cities.lots`: `utilityPoles` (0.7, the share of streets with lines) and
`utilityPoleDistricts` (neighbourhoods, farms, lowrise, industry, construction and outland), `trafficLights` (0.6,
the share of junctions) and `trafficLightDistricts` (the built-up districts). Both are planned only in worlds made with
7.4 or later.

**Check:** a new world with your mod, on a neighbourhood street (lines) and a downtown junction (lights).
[Fittings](Building-Palettes#fittings) lists every pool.

## 24. Themed cities: zones with looks of their own (7.7)

Three kinds of city in one world, each with its own walls, and nothing but data. A zone names a look; a look is
read exactly as in example 17, but only inside the zone.

`data/elements/cityworld/zone/fire.json`, and `water.json`, `earth.json` beside it with their own looks:

```json
{ "look": "fire", "weight": 1 }
```

Then each look's palettes, as many parts as you like (example 4 lists them), under `palette/look/<look>/`:

`data/cityworld/tags/block/palette/look/fire/building/wall.json`

```json
{ "values": ["minecraft:red_nether_bricks", "minecraft:polished_blackstone_bricks", "minecraft:red_terracotta"] }
```

`data/cityworld/tags/block/palette/look/water/building/wall.json`

```json
{ "values": ["minecraft:prismarine_bricks", "minecraft:dark_prismarine", "minecraft:light_blue_terracotta"] }
```

Because the zones have a `weight`, every new CityWorld world with the pack installed is dealt into them: on
vanilla land (Customize, **Land: vanilla**) each city is one zone, whole; on CityWorld's own land they are
patches of districts, as far across as **Zone size** says. To pick the mix yourself, or leave a zone out, name
them in a world's settings instead (`"zones": {"mix": {"elements:fire": 2, "elements:water": 1}, "size": 8}`).

Give a zone a state as well and it is a ruin of its own kind: `{ "look": "fire", "state": "ruined" }` is a burnt-out
fire city, with the decay, overgrowth and loot of an Apocalypse. Everything else a look reaches works here too:
its furniture pools (`look/fire/furniture/...`), rooms, spawn files, shop kinds and building kinds that list
`"looks": ["fire"]`.

**Check:** F3 shows `zone elements:fire  look fire` as you walk into one.

## 25. Roads of your own: cobbled lanes, a red-brick high street (8.0)

A road kind is one file: where it goes, and what it is made of. Any part you leave out stays the world's own.

Cobbled side streets among the houses, `data/oldtown/cityworld/road/cobbled_lane.json`:

```json
{
  "where": { "tiers": ["side"], "districts": ["neighborhood", "lowrise"] },
  "surface": { "minecraft:cobblestone": 5, "minecraft:mossy_cobblestone": 1, "minecraft:andesite": 2 },
  "sidewalk": "minecraft:stone_brick_slab",
  "markings": false,
  "signals": false,
  "width": 6,
  "verge": { "minecraft:grass_block": 5, "minecraft:moss_block": 1 }
}
```

`width` and `verge` are from 8.0: the lane is six blocks wide instead of ten, with two of grass and moss each side
between its kerb and the pavement. Leave both out for a road of the full width.

A brick high street on every main road in town, `data/oldtown/cityworld/road/high_street.json`:

```json
{
  "where": { "tiers": ["main"], "districts": ["lowrise", "midrise", "shopping", "municipal"] },
  "surface": "minecraft:bricks",
  "lines": "minecraft:smooth_quartz",
  "sidewalk": "minecraft:polished_andesite"
}
```

A kind that asks for more wins, so these two (a tier and districts) beat CityWorld's own `lane`, which asks the
same of a neighbourhood: to be sure, give yours a look or a style as well, or replace CityWorld's file with one of
the same id (`data/cityworld/cityworld/road/lane.json`). Roads for a zone are the same file with
`"looks": ["fire"]` or `"states": ["ruined"]` under `where`: a ruined zone's streets can be cracked stone while
the standing city next door keeps its asphalt.

A boulevard through the smart end of town (8.0): a road wider than the street, in two halves with a planted
strip and a hedge down the middle, `data/oldtown/cityworld/road/boulevard.json`:

```json
{
  "where": { "tiers": ["main"], "districts": ["highrise", "midrise"], "looks": ["oldtown"] },
  "surface": "minecraft:polished_deepslate",
  "sidewalk": "minecraft:polished_andesite",
  "flush": true,
  "width": 14,
  "median": { "width": 2, "block": "minecraft:grass_block", "rail": "minecraft:azalea_leaves", "lamps": true }
}
```

`width` 12 or 14 takes a block or two from each pavement, and `median` makes it a dual carriageway with a lamp in
the middle of every chunk. It is drawn so where the road runs straight; at a junction it is the street of ten
blocks again. CityWorld's own `highway` kind is this, in grass, for one country main road in three
(`"tiers": ["highway"]`; setting `roads.kinds.highwayEvery`).

**Check:** F3 shows `road kind oldtown:cobbled_lane (side)` as you stand on one.

## 26. A harder-hit Apocalypse: turning the damage up (or down)

The Apocalypse is a city left to the weeds (*I Am Legend*, not *Mad Max*): most of its houses lose a corner of the roof or
nothing at all. That is on purpose, and it is a default: the `decay` settings turn it up or down. In a world made with
8.2 or later they count in the **Apocalypse** world type itself; for 7.7 to 8.1 see the end of this example.

`decay.buildingIntensity` is the one to change. The same 20 houses, by how much of them was gone:

| `buildingIntensity` | Gone, on average | What a street looks like |
|---|---|---|
| `0.5` (an Apocalypse) | 5% | 12 houses of the 20 hardly touched |
| `0.8` | 12% | hardly different from the pavement, but 14 of the 20 have a hole somewhere |
| `1.1` | 29% | every house is hit, and 7 of the 20 have lost more than a third |
| `1.3` | 58% | shells and rubble: more than half of the houses are more than half gone |

**One player: a preset for the Customize screen.** Save this as
`config/cityworld/presets/hard_hit_apocalypse.json` in your game folder:

```json
{
  "name": "Hard-hit Apocalypse",
  "style": "APOCALYPSE",
  "ruinedNether": true,
  "cityWorldEnd": true,
  "settings": {
    "decay": { "buildingIntensity": 1.1, "roadIntensity": 0.6, "oddsOfDecayFire": 0.0, "oddsOfPristineRoad": 0.3 },
    "overgrowth": { "enabled": true, "intensity": 3.0, "capVines": false },
    "terrain": { "includeWorkingLights": false, "windingCaves": true, "largeCaverns": true },
    "features": { "includeSchematics": true, "includeAirborneStructures": false },
    "world": { "maxBuildingFloors": 40, "wildDecoration": "VANILLA" },
    "cities": { "rivers": true },
    "roads": { "skybridges": true },
    "shops": { "enabled": true },
    "spawns": { "spawnBaddies": 0.33 },
    "mobs": {
      "sewers": ["minecraft:zombie", "minecraft:zombie", "minecraft:zombie", "minecraft:drowned", "minecraft:husk"],
      "mine": ["minecraft:zombie", "minecraft:zombie", "minecraft:husk", "minecraft:cave_spider"],
      "bunker": ["minecraft:zombie", "minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"],
      "append": false
    }
  }
}
```

Then *Create New World*, world type **CityWorld: Apocalypse**, **Customize**, **Presets**, and pick *Hard-hit Apocalypse*. From
8.2 the damage has a row there too, **Decay amount** under *More options*, for trying another amount without the file.

**A server or a modpack: a datapack.** Everything after `"settings":` above, from its opening brace to its closing one, is
the file `data/cityworld/cityworld/world_settings/apocalypse.json`. The world type is `cityworld:apocalypse`, and the pack has to be
there before the world is made.

- **`buildingIntensity`**: how many holes a building has, and how big. In an Apocalypse a setting left at its general default
  is taken as "not set" and gives you the Apocalypse's number back, so write `1.01` for `1.0` here (and in
  `roadIntensity`), and `0.01` for `0.0` in `oddsOfPristineRoad`.
- **`roadIntensity`** (an Apocalypse has `0.4`) and **`oddsOfPristineRoad`** (`0.3`: three stretches in ten are whole)
  are the same for the streets.
- **`oddsOfDecayFire`**: how much of the rubble burns. `0.0` is an Apocalypse; `0.07` leaves the odd burning wreck.
- **`terrain.oddsOfPristineBuilding`**: the share of buildings spared altogether. `0.15` beside a high
  `buildingIntensity` is a city hit hard in places, with whole buildings standing between.
- **`decay.railways`**: what has become of the railways: `gaps` in the track, `holes` in the viaducts and stations, `growth`
  on the track's bed. They follow the two intensities above, and trains there stand still unless `trains` is `true`.
- **`decay.highways`**: the same for the highways between towns: `wear` of the surface, `holes` in the bridges, `growth` on
  the road. **`trees`** here and in `decay.railways` is how many trees have come up on them, in a world with overgrowth on: `0`
  for none, `2` for twice as many.
- **`decay.cables`**: the share of a pack's overhead cables that have parted and hang from their brackets.
- **`decay.freestanding`**: how hard silos, tanks, biodomes and monuments are hit beside a building as tall. It is `0.5`
  because they are thin: `0` leaves them standing whole over the ruins, `1` leaves little of them.
- **`overgrowth.intensity`**: the greenery, `3.0` in an Apocalypse. Less of it shows more of the damage.
- **Only some of the world ruined:** add `"zones": { "mix": { "standing": 1, "abandoned": 1, "ruined": 2 } }`
  ([zones](Configuring-CityWorld#zones--the-world-dealt-into-areas-that-are-each-drawn-their-own-way-77)).

For a war zone, with rubble burning on dried-out land, there is the **Destroyed** world type (it holds its damage at
`1.1`).

**On 7.7 to 8.1** the Apocalypse world type holds its damage at `0.5` whatever a settings file says. There, make a
**CityWorld** (Modern) world in which every district is a ruined zone, which gets what an Apocalypse has: in the preset,
`"style": "MODERN"` and, in its settings, `"zones": { "mix": { "ruined": 1 } }`. As a datapack that is `modern.json`, for
the world type `cityworld:city`.

**Check:** a world already made keeps the chunks it has, and one made before 8.2 keeps an Apocalypse's own damage, so try
a number in a new world.

## 27. Rooms in an empty shell: a schematic CityWorld furnishes (8.2)

A schematic that is all outside (a tower somebody drew for the skyline, a pagoda) can have its inside furnished by CityWorld.
Say what each storey is in the file beside it, `my_tower.schem.yml`:

```yaml
GroundLevelY: 1
Interior: lounges, offices
```

The names go up from the ground, and the last one is every storey above it: this tower has a lounge at the bottom and offices
all the way up. `empty` leaves a storey as it was built, so `Interior: empty, hotel_rooms` keeps a lobby you made yourself.

CityWorld looks for the floors in the build: it furnishes where there is a floor to stand on, headroom over it and walls round
it, puts stairs to a storey that has none, keeps the way from the doors and the stairs clear, and puts nothing where you have
put a block.

**Which names there are:** those a building kind's floors take (`offices`, `cubicles`, `flats`, `library`, `civic_offices`,
`courtrooms`, `classrooms`, `storage` and the rest), with `temple`, `hotel_rooms` and `empty`; the table is in
[Custom Schematics](Custom-Schematics#the-sidecar-odds-depth-and-a-title).

**Check:** `/cityschem` pastes the build as it is in the file, without the rooms: they are furnished as a city is generated. Look at
one in a new world, with `OddsOfAppearance` turned up while you try it.

## Checking that a pack is being read

- **The log** at world start: `CityWorld spawns:`, `CityWorld fit-outs:`, `SchematicLibrary: indexed` and the
  furniture pool counts; from 7.4 also `CityWorld buildings:`, `CityWorld rooms:`, `CityWorld look swaps:`,
  `CityWorld shop kinds:`, `CityWorld airborne:`, `CityWorld wraps:` and `SchematicLibrary: +N schematics from
  datapacks`. A file that did not parse is named there once.
- **`/loot give @s loot cityworld:chests/<table>`** rolls a loot table on the spot.
- **`/cwlocate structure <id>`** says whether a structure set is in the world at all.
- **`/cityschem <name>`** pastes a schematic, fit-out included, where you stand.
- **F3** shows the lot class, district and place under you, and a block's id under *Targeted Block*.
- **`-Dcityworld.diagnostics=true`** on the JVM lists every pool and says which are empty.
- **A tag that vanished** is almost always one required id that does not exist: mark other mods' blocks
  `"required": false`.
