# Make a city of your own: the Cyberpunk mod, step by step

CityWorld 7.4 lets a mod or a datapack restyle a whole city with no Java at all: what its buildings are made of,
what is furnished inside them, what hangs on their walls and over their streets, which districts it has, what new
buildings it puts up, and what flies over it. This page walks through one real example from start to finish:
**[CityWorld: Cyberpunk](https://github.com/Sablednah/CityWorld-Cyberpunk)**, a neon city of the owner's own.

Its rule was simple: **the mod's blocks are its own, but everything about how they are used goes through
CityWorld's public data hooks.** Whenever the mod needed something CityWorld could not yet do, the hook was added to
CityWorld for everyone, and the mod then used it like any other pack would. So every file named below is one you
can write too. Paths are the mod's, under `src/main/resources/data/`; a datapack has the same folders under
`data/`. The formats are on [Building Palettes](Building-Palettes), [Building Kinds](Building-Kinds),
[Custom Schematics](Custom-Schematics) and [Configuring CityWorld](Configuring-CityWorld), and short one-thing
recipes are on [Examples](Examples).

The mod has Java for its own blocks, entities and renderers (hover cars, rats, billboards), and for nothing else.

---

## 1. A world type, and a look

A **look** is a name your world type carries. Everything else on this page can be keyed to it, so none of it
touches CityWorld's own world types: a player can have a Modern world and a Cyberpunk one side by side.

**The world preset** — `cityworld_cyberpunk/worldgen/world_preset/cyberpunk.json` — is a copy of CityWorld's
Modern preset whose overworld names the mod's own settings entry, and the preset is added to
`minecraft/tags/worldgen/world_preset/normal.json` so it shows on the World Type button:

```json
"minecraft:overworld": {
  "type": "minecraft:overworld",
  "generator": {
    "type": "cityworld:city",
    "made_with": 74,
    "settings": "cityworld_cyberpunk:cyberpunk",
    "style": "modern",
    "biome_source": { "type": "cityworld:climate" }
  }
}
```

`made_with: 74` turns on what only worlds made with 7.4 get (building kinds, boulevards, airships over the streets).

**The settings entry** — `cityworld_cyberpunk/cityworld/world_settings/cyberpunk.json` — is where the look is named,
in `world.look`, beside any other setting from [Configuring CityWorld](Configuring-CityWorld):

```json
"world": { "maxBuildingFloors": 60, "wildDecoration": "VANILLA", "look": "cyberpunk" }
```

**A Customize button** for your world type: CityWorld puts its settings screen only on its own types unless your
mod asks for it, in its `neoforge.mods.toml` (`mods.toml` on 1.20.1):

```toml
[modproperties.cityworld_cyberpunk]
cityworld_customize = "cityworld_cyberpunk:cyberpunk"
```

## 2. What the city is made of: palettes by look and by district

Every part of a building or a street (48 parts: `building/wall`, `building/window`, `building/trim`,
`street/surface`, `farm/soil`…) can be given a palette for your look, and for one district of it. Block tags in the
`cityworld` namespace:

- `cityworld/tags/block/palette/look/cyberpunk/building/wall.json` — the look's walls everywhere.
- `cityworld/tags/block/palette/look/cyberpunk/district/midrise/building/wall.json` — midrise walls, read first:

```json
{ "replace": false, "values": [
  "cityworld_cyberpunk:dark_concrete", "cityworld_cyberpunk:grimy_concrete",
  "cityworld_cyberpunk:gunmetal_plating", "cityworld_cyberpunk:dark_metal_panel",
  "minecraft:deepslate_bricks", "minecraft:gray_concrete", "minecraft:cyan_terracotta" ] }
```

Each building picks once from the list, so a street is a mix. The full list of parts, and what each one paints, is
in [Building Palettes](Building-Palettes#per-part-palettes-from-614).

## 3. What is in the city: every pool, for the look

Everything CityWorld draws from a pool (furniture by role, wall decor, lamps, fences, the road surface) can be
replaced for your look by a tag of the same path under `look/<look>/`, and for one district under
`look/<look>/district/<district>/`:

- `cityworld/tags/block/look/cyberpunk/furniture/chair.json`, `desk.json`, `sofa.json`… — the mod's furniture.
- `cityworld/tags/block/look/cyberpunk/district/midrise/furniture/` — a cheaper set for midrise flats.
- `cityworld/tags/block/look/cyberpunk/fittings/road.json` — the road is the mod's asphalt:

```json
{ "replace": false, "values": [ "cityworld_cyberpunk:asphalt" ] }
```

A road surface finds its own centre line, crossing and kerb pieces by name (`asphalt_half_broken_line`,
`asphalt_kerb`…), so one entry restyles every street. Paintings work the same way:
`cityworld/tags/painting_variant/look/cyberpunk/paintings.json`.

## 4. Swap what you cannot pool: look swaps

Some blocks are drawn as themselves, not from a pool (a park's oak fence, say). A **look swap** turns them into
yours, only in your look's worlds — `cityworld_cyberpunk/cityworld/look_swap/no_wood.json`:

```json
{
  "look": "cyberpunk",
  "swaps":  { "minecraft:oak_fence": [ { "block": "cityworld_cyberpunk:steel_post", "weight": 3 },
                                       { "block": "cityworld_cyberpunk:rusty_post", "weight": 1 } ] },
  "joined": { "minecraft:oak_fence": "cityworld_cyberpunk:chainlink_fence" }
}
```

`swaps` is for a lone post; `joined` for a fence that runs on into its neighbours, so a park's railing stays a
railing. A swap is for posts: anything that must close (a zoo pen, a paddock) has its own pool
(`fittings/zoo_fence`, `fittings/farm_fence`).

## 5. Which districts the city has

`cities.districtMix` in the settings entry says what each of CityWorld's districts becomes, by weight. The
Cyberpunk city is dealt for a sprawl: farmland and parks become mostly industry and midrise, and a share of every
city becomes the `shopping` district:

```json
"districtMix": {
  "park": { "park": 2, "midrise": 5 },
  "farm": { "farm": 1, "industrial": 3, "lowrise": 3, "highrise": 2 },
  "highrise": { "highrise": 11, "midrise": 18, "lowrise": 13, "industrial": 7,
                "municipal": 2, "neighborhood": 2, "shopping": 6, "farm": 1 }
}
```

Beside it: `cities.districtRuin` (a district's chance a building is a ruin), `cities.marketStreets` (streets paved
over as markets), `cities.boulevards`, and the `cities.lots` group (greenhouses, zen gardens, vertical farms,
markets in roundabouts, airships over the street, which districts carry overhead lines).

## 6. Dressing the walls and the streets: spawn files

A **spawn file** (`cityworld:spawn`) puts a block, a row or stack of them, or a structure template, at a kind of
spot: against a building's front (`facade`), in an `alley`, on the `sidewalk`, on a `market` street, on a `roof`,
in the `gap` between two buildings, or across a street from wall to wall (`overstreet`). The mod has 241 of them.
Three, from `cityworld_cyberpunk/cityworld/spawn/`:

**A neon sign** high on a midrise or highrise front, any of its designs, never hung on a craft in the air:

```json
{ "block": "cityworld_cyberpunk:cyan_neon_sign[design=*]", "styles": ["cyberpunk"],
  "districts": ["midrise", "highrise"], "at": "facade:8", "odds": 0.24,
  "count": 1, "count_max": 0, "row": 4, "grounded": true }
```

**A fire escape** up a building's front, stacked from three templates (the bottom has the drop ladder):

```json
{ "structure": "cityworld_cyberpunk:fire_escape/middle",
  "structure_bottom": "cityworld_cyberpunk:fire_escape/bottom",
  "structure_top": "cityworld_cyberpunk:fire_escape/top",
  "every": 4, "stack": 16, "styles": ["cyberpunk"],
  "districts": ["midrise", "lowrise", "neighborhood", "industrial"],
  "at": "facade:2", "odds": 0.3, "count": 1, "count_max": 3, "lots": ["RoadLot"] }
```

**Cables across the street**, strung from a bracket on one wall to the wall opposite:

```json
{ "block": "cityworld_cyberpunk:cable_bracket[size=*]", "styles": ["cyberpunk"],
  "districts": ["construction"], "at": "overstreet:9-18", "odds": 0.264,
  "count": 1, "count_max": 1, "lots": ["RoadLot"], "run": "span", "fan": 4, "spread": 3 }
```

A look's name goes in `styles`, so these files do nothing in any other world. Every key is in
[Building Palettes](Building-Palettes#putting-anything-in-the-city-spawns-from-70). **Measure before you ship:** a
hook that makes a placement succeed more often is a density change, and the mod's cable files were tuned by
counting the wires in a generated area, district by district.

## 7. New buildings: building kinds

A **building kind** (`cityworld:building`) is a building from one file: where it goes, how many floors, what its
walls are, its roof, its rooms and its loot. The mod's megabuilding stands on three or four chunks in midrise
districts — `cityworld_cyberpunk/cityworld/building/megabuilding.json` (start of it):

```json
{
  "title": "Megabuilding",
  "districts": ["midrise"],
  "looks": ["cyberpunk"],
  "placement": { "kind": "site", "odds": 0.3, "count": 1, "width": [3, 4] },
  "floors": { "above": [30, 46], "height": 4, "ground_height": 7 },
  ...
}
```

The mod also has a corporate spire, executive apartments, a market square (`"type": "cityworld:square"`) and the
corporate pyramid (`"type": "cityworld:pyramid"`, furnished tier by tier). Every field is in
[Building Kinds](Building-Kinds), along with CityWorld's own fire and police stations and places of worship, which
are files of the same kind.

## 8. Shops, things that fly, things as your block

**A kind of shop** (`cityworld:shop_kind`) gives some of a trade's shops another name, stock and wares —
`shop_kind/noodle_bar.json`:

```json
{ "trade": "butcher", "name": "Noodle Bar", "share": 0.7,
  "loot": "cityworld_cyberpunk:chests/shop_noodle_bar",
  "wares": ["cityworld_cyberpunk:folding_table"], "looks": ["cyberpunk"] }
```

**What flies** (`cityworld:airborne`) puts your structure template in place of the hot-air balloon or the flying
saucer — `airborne/aerostat.json`, tethered to a station on the ground:

```json
{ "stands_for": "balloon", "structure": "cityworld_cyberpunk:sky/aerostat", "height": [26, 44],
  "base": "cityworld_cyberpunk:sky/aerostat_station", "tether": "cityworld_cyberpunk:crane_cable",
  "title": "Aerostat", "looks": ["cyberpunk"] }
```

The airship's flanks take screens from the pool `fittings/airship_screen`.

**A wrap** (`cityworld:wrap`) stands a tree, a boulevard's trees or a piece of plaza art as one block of yours —
here a hologram of the tree, on a neon base — `wrap/holo_tree.json`:

```json
{ "target": "tree", "block": "cityworld_cyberpunk:hologram", "odds": 0.3,
  "under": "cityworld_cyberpunk:cyan_neon", "looks": ["cyberpunk"] }
```

A schematic fit-out can wrap a whole schematic the same way: the mod's holographic statues are CityWorld's player
statues, wrapped (`schematic_fitout/hologram_*.json`), and `leave_out` keeps a schematic out of your look's
worlds (`schematic_fitout/no_open_fields.json` leaves out every `crops_*` field). From 8.2 a fit-out's
`looks` keeps its own block swaps to your look's worlds: the mod's charging posts stand at the gas stations there
(`schematic_fitout/charging_*.json`), and pumps in every other world.

## 9. Your own schematics, and your own vehicles

**Schematics in a jar or datapack** go in `cityworld_cyberpunk/cityworld/schematics/<family>/`, with the family in
lower case (`park`, `roundabout`, `highrise`) and the usual `.yml` sidecar beside each one. See
[Custom Schematics](Custom-Schematics).

**A vehicle of your own** (`cityworld:vehicle`) parks your entity in car parks and at the kerb —
`vehicle/hover_car.json`:

```json
{ "vehicle": "cityworld_cyberpunk:hover_car", "kind": "car",
  "paints": ["red", "white", "black", "blue", "yellow"],
  "data": "{Paint:\"{paint}\",PersistenceRequired:1b}" }
```

How many are parked is in the settings' `roads.vehicles`.

## 10. Reading the city from your own code

The mod's villagers drive hover cars along the real streets. They read CityWorld's plan through the public
`CityWorldAPI` (`lotAtIfPlanned`, `lotAtAsync`, `drivesOnLeft`…), by reflection, so the mod compiles against
nothing but the loader. An API call never generates a chunk on the server thread: `lotAtIfPlanned` answers only
what is already planned, and `lotAtAsync` plans in the background.

## 11. Real places: settlement maps, add-on settings (7.5)

A mod that knows where a world's towns really are can hand CityWorld a map of them, and vanilla-land cities follow
it. This is how the **CityWorld: Terrarium Compatibility** add-on puts London where London is on Terrarium
Expanded's Earth. Three hooks in `me.daddychurchill.CityWorld.api`, all registered from your mod's constructor:

- **`CitySettlements.register(Source)`**: given the world (`Land`: its land's biome source, seed, your settings and the
  CityWorld version that made it), answer a `SettlementMap` or null. The map says how settled each column is
  (`Settlement.NONE` to `CITY`); each spacing cell's biggest town becomes its city, sized to it and its suburbs, and
  its districts are dealt by what the map says is there. In a world made with 7.7 or later (`Land.madeWith()` 77)
  a town is not cut to its cell: it is built up to `cities.settledLargest` districts across (16 unless set) and
  reaches into the cells beside it, and a smaller town in its way is built smaller or left out. `placeName` names a city after the real place and
  `districtName` each district of a big one; return null for either to keep CityWorld's own names. A map is read
  from any planning thread and must answer the same every time: bundle your data, never fetch it on demand. A world
  made before 7.5 (`Land.isNew()` false) keeps its cities unless its settings ask otherwise.
- **`CustomizeRows.register(Group)`**: rows of buttons under your own heading on the Customize screen. Each row writes
  one key of your settings, kept in the world under `"addons": { "<your mod id>": { ... } }` and handed back to you
  in `Land.addon(modId)`.
- **`LandPresets.register(modId, Adjuster)`**: on vanilla land that borrows another mod's world preset ("Terrain
  from"), change that preset's overworld before CityWorld builds on it, from your settings. The Terrarium add-on sets
  the Earth's zoom and spawn point this way.

`CityWorldAPI.placeName` and `cityName` read the names back: the district's, and its city's.

## Checking your work

- **F3** names the district, the lot and, for a shop, its kind.
- `/cityfind lot <kind>` finds your building kinds.
- Start a fresh world after changing data: only new chunks change.
- The mod's source has the scripts that write all its data from tables (`scripts/gen_data.py`), which is easier to
  keep consistent than 241 files by hand.
