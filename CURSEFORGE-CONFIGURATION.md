# Configuring CityWorld

CityWorld has around 100 tunable settings — which features generate, spawn/treasure odds, terrain
toggles, city radius, decay intensity, even the villager-name and mob lists. Settings are **per-world**
(not a global instance config), delivered as a **datapack**, so different worlds — and different
dimensions on the same server — can each have their own city.

## Three ways to set them

**1. Just play — the defaults are tuned already.** Pick a world type (`cityworld:city`, or one of the
style presets like `cityworld:apocalypse`) and go. Nothing below is required.

**2. The Customize screen (single-player, easiest).** On the create-world screen, choose **CityWorld**
as the world type and press **Customize**; the style (Modern, Apocalypse, Classic …) is picked inside it.
The everyday settings are there with a widget, grouped the same way as below; the rarer ones (radius,
naming, mob lists, caves, decay detail, landmark announcements, the biome-mod fine print) are datapack-only.
Settings your style forces (Apocalypse always decays, for example) grey out with a tooltip saying why.
**Presets** saves everything Customize holds (style, Nether and End, every setting, which structures
generate) under a name, in `config/cityworld/presets/<name>.json`, and loads it for the next world. The
structures page has **All on** / **All off**.

⚠ **A world made with Customize keeps its settings inside the world** (in `level.dat`). That is what lets
it need no datapack — and it means a settings datapack added later never changes that world.

**3. A datapack (servers, modpacks, or settings Customize doesn't show).** World settings are datapack
files at `data/cityworld/cityworld/world_settings/<entry>.json`. Each world type reads one entry, and your
file must have **that entry's name**:

| World type | Reads entry | Your file |
|---|---|---|
| CityWorld (the Modern city), and the `/cityworld` dimension | `cityworld:modern` | `modern.json` |
| CityWorld: Apocalypse | `cityworld:apocalypse` | `apocalypse.json` |
| Every other CityWorld world type (Classic, Metro, Sparse, Nature, Destroyed, Flooded …) | `cityworld:default` | `default.json` |

**Your file replaces the shipped entry — it does not merge with it.** Any field you leave out takes the
built-in default from the reference below, *not* the style's: a `modern.json` holding only one setting
loses Modern's taller buildings, schematics, shops and rivers. So start from the shipped file and change
what you need. The shipped entries are in the mod jar (a jar is a zip) at the same path, and on
[GitHub](https://github.com/Sablednah/CityWorld-ReForged/tree/master/src/main/resources/data/cityworld/cityworld/world_settings).

CityWorld also writes an example pack to `config/cityworld/settings-example/`: the three shipped entries
(`modern.json`, `apocalypse.json`, `default.json`) with every setting spelled out, and a `README.txt`. Copy
the folder into your world, keep the file for your world type, and edit it. From 6.13.1 the folder is
rewritten whenever CityWorld updates, so copy it rather than editing it in place. (6.13.0 and earlier wrote it
once, with only `default.json` and a `settings-reference.txt` that had fallen out of date — delete an old
folder to get the new one.)

Put the pack in the world's `datapacks/` folder **before the world is first created**, or restart the
world after adding it. New to datapacks? See the [Beginner's guide to datapacks](Beginners-Guide-to-Datapacks).

> **Tip:** to move a world you like from single-player to a server, shape it with Customize, then run
> `/cityexport <name>`: it writes every setting into the entry the world type reads and tells you which
> `level-type` to give the server. See [Commands](Commands#cityexport-name) — including what to do with a
> pack exported before 6.13.1.

### When changes apply

Settings are read when the world **starts** — restart the server, or quit to the title screen and reopen
the world. `/reload` does not apply them. And only **new chunks** change: existing chunks never
regenerate. Spawn odds, names, treasure odds and decay bite as you explore into fresh land;
terrain-shaping settings (seas, mountains, caves, radius, rivers, oceans) want a brand-new world to be seen
properly.

### Your style forces some values

A few styles hold settings fixed whatever a datapack says. **Apocalypse** always decays roads and
buildings, never decays nature, raises surface hostiles to 1 in 3 and puts spawners in mines, sewers and
bunkers. **Destroyed** decays at `1.1` with fire odds `0.07`. **Sparse** sets the city radii
and the city grid itself. Customize greys these out; in a datapack they are simply overridden.

**How hard an Apocalypse is hit is yours to set** in a world made with 8.2 or later: the [`decay`](#decay--fine-control-of-demolition-pairs-with-the-includedecayed-toggles-above)
group in `apocalypse.json`. Left alone it is what it always was (building intensity `0.5`, road `0.4`, a pristine road
in three, no burning debris), and so is a value left at the default the table gives: write `1.01` for `1.0`, and `0.01`
for no pristine roads. A world made before 8.2 keeps the style's own numbers whatever its pack says. What each number
looks like: [example 26](Examples#26-a-harder-hit-apocalypse-turning-the-damage-up-or-down).

### Naming several profiles

To keep several profiles, give your file a new name (e.g. `ruined.json`) and point a dimension's generator
at it with `"settings": "cityworld:ruined"`.

---

## Recipes

A few common asks. Each shows only the part to change: put these keys into your copy of the world type's
settings file (see the table above), leaving the rest of it as shipped.

**No deep oceans (or rarer ones).** A world made before 7.0 needs nothing: it never has them. For a new world,
switch **Oceans** off in Customize, or in a settings datapack:

```json
{
  "cities": { "oceans": { "enabled": false } }
}
```

`"rarity": 0.62` instead keeps them but makes them about a third as common. Decide before you explore: changed
under a world already played, an ocean stops dead at the chunks already made.

**A world that is ruined in places, abandoned in others and still lived in elsewhere** (7.7). In Customize set
**Zones** to *Mixed* (or one of the other mixes) and pick a **Zone size**; or in a settings datapack, for either
the CityWorld or the Apocalypse world type:

```json
{
  "zones": {
    "mix": { "standing": 1, "abandoned": 1, "ruined": 2 },
    "size": 4
  }
}
```

Half the areas are ruined here, a quarter abandoned and a quarter standing, each about 640 blocks across. Leave a
kind out to have none of it: `{"abandoned": 1, "ruined": 1}` is an apocalypse where some towns simply emptied. On
vanilla land (cities apart) each city is one zone, whole. A datapack can add kinds of its own, each with its own
look: see [`zones`](#zones--the-world-dealt-into-areas-that-are-each-drawn-their-own-way-77) below.

**A gentler apocalypse — ruined buildings and roads, but no fire, on a normal green world:**

```json
{
  "terrain": {
    "includeDecayedRoads": true,
    "includeDecayedBuildings": true,
    "includeDecayedNature": false
  },
  "decay": {
    "buildingIntensity": 0.5,
    "roadIntensity": 0.4,
    "oddsOfDecayFire": 0.0,
    "oddsOfPristineRoad": 0.3
  }
}
```

**Cities far apart, tiled on a grid (SPARSE-style), in a normal-style world** — the grid needs the radii
too, or every chunk is still in range of a city:

```json
{
  "radius": {
    "minInbetweenChunkDistanceOfCities": 100,
    "cityChunkRadius": 50,
    "roadChunkRadius": 150,
    "constructChunkRadius": 150
  }
}
```

**Your own villager names, sprinkled in among the built-in hundreds:**

```json
{
  "naming": {
    "append": true,
    "villagerGivenNames": ["Sablednah", "Darren"]
  }
}
```

**A tougher, more hostile sewer system:**

```json
{
  "mobs": {
    "sewers": ["minecraft:zombie", "minecraft:zombie", "minecraft:drowned", "minecraft:cave_spider"]
  }
}
```

**More zombies in an Apocalypse city.** What a ruined world already does: every street resident CityWorld puts down is
a hostile from the `baddies` list, never a villager. Each chunk of a ruined building hides one or two zombie spawners in its
cellar, about half of them sealed under the floor until the dead dig up. Mines, sewers and bunkers have spawners, and
the street lights are off by default, so vanilla's own night spawning works in the streets.

Two things keep the streets quieter than that sounds. **A resident is placed once**, when its chunk is made, and is
not kept: vanilla removes a hostile mob that is more than 128 blocks from every player, so the ones in a city you
walk to from far off are mostly gone before you arrive. And **a spawner wakes only with a player within 16 blocks**,
so the cellar spawners keep their dead in the cellars. A spawner is the only thing that keeps making them.

More residents on the streets, in your `apocalypse.json`:

```json
{
  "spawns": {
    "spawnBeings": 1.0,
    "residents": { "streets": 1 }
  },
  "mobs": {
    "baddies": ["minecraft:zombie", "minecraft:zombie", "minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"]
  }
}
```

`spawnBaddies` does nothing here: in a ruin every resident is a baddie already. `residents.floors` does nothing either,
because a ruined building has no one placed on its floors.

More spawners in the buildings, as one more thing the ruins are dressed with: a
[spawn file](Building-Palettes#putting-anything-in-the-city-spawns-from-70), in any datapack, at
`data/mypack/cityworld/spawn/zombie_spawners.json`:

```json
{
  "block": "minecraft:spawner{SpawnData:{entity:{id:\"minecraft:zombie\"}}}",
  "lots": ["structure"],
  "styles": ["apocalypse"],
  "at": "indoors",
  "odds": 0.1
}
```

That is a zombie spawner standing on a floor in one building chunk in ten (`odds` is per chunk, and a district has a
hundred, so start low). `count` and `count_max` put that many in the chunk, each at its own random spot on any floor
from the basements to the top, so `"count": 1, "count_max": 3` spreads one to three up a tower, and a spawner is
never far off as you climb. Swap the mob id for any other (`minecraft:husk`, or a mod's), and narrow it with `districts`
(`["highrise", "midrise"]`) or `lots` (`["HospitalLot"]`). A spawn file needs no settings file and works beside the
CityWorld spawners. It touches only chunks made after it is installed.

**Skyscraper city — taller buildings than the MODERN default:**

```json
{
  "world": {
    "maxBuildingFloors": 60
  }
}
```

**Turn off caves' winding tunnels (back to the classic noise-blob caves) on a MODERN world:**

```json
{
  "terrain": {
    "windingCaves": false
  }
}
```

---

**Villages — and any other vanilla structure:**

**From 7.3, a new world has them already.** A world made with 7.3 or later in the Modern, Apocalypse, Classic,
Destroyed or Sparse style places every structure set the install has, vanilla's and mods', except mineshafts
(CityWorld digs its own mines, and vanilla's cut through sewers, subways and basements), and keeps all of them to
the wild: villages, mansions, temples and a mod's dungeons stand in the land between cities, and no structure
leaves a gap in a city. Worlds made before 7.3 are not changed, and the other styles (the ones that are a terrain
of their own: Floating, Flooded, the dunes, Astral, Maze, Nature, Metro) keep the short list below. Either can be
turned on or off per world: see [`structures`](#structures--which-vanilla-and-mod-structures-this-world-places).

Otherwise CityWorld builds its own cities and places only the vanilla and mod structures that are switched on.

**The easy way (5.17.0+): the Structures page.** On the create-world screen pick a CityWorld world type,
press **Customize**, then **Vanilla & mod structures**. Every structure set the install has is listed,
grouped by mod, with an on/off each — the ones this world will place by default start on. Switch
**Villages** on or off and create the world. Hover a button to see the structures in the set and which realm
they belong to. **Structures: only in the wild**, the row under it, lets them into the cities again when off.

**For a server or a pack (5.17.0+): the `structures` settings group** — two lists in the world settings
(see [`structures`](#structures--which-vanilla-and-mod-structures-this-world-places) below):

```json
{ "structures": { "allow": ["minecraft:villages"] } }
```

**The datapack way (any version)** still works, and is what sets the *default* for every world. Two
files, in the world's own datapack folder:

```
<world>/datapacks/cityworld-villages/
├── pack.mcmeta
└── data/cityworld/tags/worldgen/structure_set/allowed.json
```

`allowed.json` — one set covers all five village variants (plains, desert, savanna, snowy, taiga):

```json
{
  "replace": false,
  "values": [ "minecraft:villages" ]
}
```

`pack.mcmeta` — the simplest one that works on every Minecraft version CityWorld supports:

```json
{
  "pack": {
    "description": "Villages in CityWorld",
    "pack_format": 15,
    "supported_formats": [15, 999],
    "min_format": 15,
    "max_format": 999
  }
}
```

Then create the world with it in place (or restart the world). `/reload` is not enough: the list is read
once, when the world starts.

**`"replace": false` is the one thing not to get wrong.** With `true` your file *replaces* CityWorld's
list instead of adding to it, which drops `minecraft:strongholds` — and no stronghold means no End
portal and nothing for an eye of ender to find.

The other sets you can name the same way: `minecraft:pillager_outposts`, `minecraft:woodland_mansions`,
`minecraft:mineshafts`, `minecraft:ocean_monuments`, `minecraft:desert_pyramids`,
`minecraft:swamp_huts`, `minecraft:igloos`, `minecraft:jungle_temples`, `minecraft:shipwrecks`,
`minecraft:ocean_ruins`, `minecraft:buried_treasures`, `minecraft:ruined_portals`,
`minecraft:trail_ruins`, `minecraft:nether_fossils`.

**Archaeology (suspicious sand and gravel) comes only through vanilla's structures**: CityWorld never places those
blocks itself. On CityWorld's own land the default sets have none, so allow `minecraft:desert_pyramids`,
`minecraft:trail_ruins` and `minecraft:ocean_ruins` to get them; a world with deep oceans (7.0) already has the
ocean ruins, a vanilla-land world has every set, and a desert well (a vanilla feature, placed when **Wild plants**
lets vanilla decorate the wild) carries its own.

**What to expect.** An allowed structure is not simply dropped on top of the city. CityWorld reserves
ground around it so streets and buildings plan *around* it, and bends the terrain under each piece so
it sits in the land — measured on a fixed seed at 745 of 745 columns resting exactly on the block their
piece asks for, none buried, with the ground easing back to natural terrain a chunk past the structure's
footprint.

**Telling whether it worked:** `/cwlocate structure minecraft:village_plains` (add `tp` to teleport
there). In a CityWorld world that command only finds what is switched on for that world, so "not found"
means the choice has not taken — which distinguishes a settings or datapack problem from an unlucky seed.
(When the `structures` settings name anything, the server log also says what it read: `CityWorld: structure
settings (overworld) allow [...] deny [...] -> N structure sets placed`.) See
[`caves`](#caves--the-underground-cave-biomes-and-structure-caverns) below for the three
look-alike outcomes and the two silent failures, and remember **nothing retro-fits into chunks that
already exist** — test in a new world or in land you have never visited.

## For modpacks: locking the create-world screen

`config/cityworld-startup.toml` (per instance, read on the client's create-world screen; a server uses `level-type`
in `server.properties` instead):

| Key | Default | What it does |
|---|---|---|
| `lockedWorldPreset` | `""` | Locks every new single-player world to a world type, e.g. `"cityworld:apocalypse"`. The World Type button greys out and Customize keeps the preset's style. Empty = no lock. |
| `ruinedNether` | `""` | `"cityworld"` (the ruined-city Nether) or `"vanilla"` locks the Nether choice. Empty = the player chooses. |
| `cityworldEnd` | `""` | `"cityworld"` (cities on the End's outer islands) or `"vanilla"` locks the End choice. Empty = the player chooses. |
| `lockCustomize` | `false` | With `lockedWorldPreset` set: removes the Customize button, so every new world gets the preset's own `world_settings` entry unchanged. That makes a pack's replacement of that entry authoritative. |

## Full settings reference

### `features` — what the planner is allowed to build

| Setting | Default | What it does |
|---|---|---|
| `includeRoads` | `true` | Road network. Off = no streets (and no sewers). |
| `includeRoundabouts` | `true` | Roundabouts at some intersections. |
| `includeSewers` | `true` | Sewers beneath the roads. |
| `includeCisterns` | `true` | Water cisterns under some buildings. |
| `includeBasements` | `true` | Building basements. |
| `includeMines` | `true` | Abandoned mine networks underground. |
| `includeBunkers` | `true` | Buried bunkers under midlands/highlands and factories. |
| `includeBuildings` | `true` | Buildings at all. Off = roads/nature only. |
| `includeHouses` | `true` | Houses in neighborhoods (a subset of buildings). |
| `includeFarms` | `true` | Farm districts. |
| `includeMunicipalities` | `true` | Civic district (town halls, libraries, museums, ...). |
| `includeIndustrialSectors` | `true` | Factories, warehouses, storage yards. |
| `includeAirborneStructures` | `true` | Balloons/blimps over the fields. Off in the Apocalypse preset. |
| `includeBuildingInteriors` | `true` | Furnish building interiors. Off = empty shells (faster). |
| `includeSchematics` | `false` | Drop the bundled classic building schematics into cities. On in the Modern and Apocalypse presets. |
| `includeNamedRoads` | `true` | Street-name signs. |

### `terrain` — the land, its fluids, and decay

| Setting | Default | What it does |
|---|---|---|
| `includeCaves` | `true` | Carve caves. |
| `windingCaves` | `false`* | Winding "noodle" cave tunnels that wander and branch (vanilla-like) instead of the classic noise blobs. *On by default for MODERN/APOCALYPSE; a free toggle for any style. Needs `includeCaves`. Never style-locked. |
| `largeCaverns` | `false`* | Huge open caverns deep underground (y −52 to 26), with ledges and shelves. *On in the MODERN and APOCALYPSE world presets. |
| `includeLavaFields` | `true` | Underground lava fields (basalt-lined pools in MODERN/APOCALYPSE). |
| `includeSeas` | `true` | Oceans/lakes. Off = a dry, land-only world. |
| `includeMountains` | `true` | Mountainous terrain. Off = flatter. |
| `includeOres` | `true` | Ore deposits in the strata. |
| `includeBones` | `true` | Fossils/bone deposits. |
| `includeFires` | `true` | Lit campfires/fire pits, and burning demolition debris. |
| `includeAbovegroundFluids` | `true` | Surface water/lava placement. |
| `includeUndergroundFluids` | `true` | Underground water/lava placement. |
| `includeWorkingLights` | `true` | Lit lamps/lights in builds. Off = a darker world. |
| `includeDecayedRoads` | `false` | Break roads up with rubble. |
| `includeDecayedBuildings` | `false` | Chew ruin-holes into buildings — the "apocalypse" switch. |
| `includeDecayedNature` | `false` | Drain the seas + desert the world (whole-world ruin mood). Leave `false` for ruins on a normal wet, green world. |
| `oddsOfPristineBuilding` | `0.0001` | When decay is on, the chance a building/schematic is spared and stays intact. A schematic's `.yml` can override this per-building with `PristineChance: <0..1>` (`Decayable: false` = never decays). |

### `overgrowth` — nature reclaiming the built world (runs after decay)

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `false` | Drape buildings/roads in moss, vines, leaf litter, azalea and small reclaim trees, plus dripstone in mines and basements. Works with or without decay. |
| `intensity` | `1.0` | Density multiplier: 1.0 = default, 2–3 = heavy (more/denser vines and plants). |
| `capVines` | `false` | Finish each outer wall-vine string with a glow lichen tip, so live vine growth can't lengthen it over time. |
| `moss` | `1.0` | From 7.6: how much of the moss carpet overgrowth would lay is laid, 0 to 1 (0 = none, 0.25 = a quarter). The other plants, the vines and the trees are not touched. On Minecraft 1.20.1 and 1.21.1, which have no leaf litter, moss carpet stands in for it, so a ruined road there is far mossier than on the newer versions: this is the setting to turn down. Customize → Overgrowth → Moss. |

### `decay` — fine control of demolition (pairs with the `includeDecayed*` toggles above)

From 8.2, Customize → More options → **Decay amount** sets the first two together. It says None and is greyed while
nothing in the world decays.

| Setting | Default | What it does |
|---|---|---|
| `buildingIntensity` | `1.0` | How ruined a decayed **building** is — scales both the number and size of collapse holes. Below 1 = light weathering, above 1 = heavy rubble (much above ~1.3 shreds buildings past recognition). An Apocalypse has `0.5` unless you set it (from 8.2; before that it was fixed), its ruined Nether twice that. DESTROYED forces `1.1`. |
| `roadIntensity` | `1.0` | The same, for decayed **roads**. An Apocalypse has `0.4` unless you set it (from 8.2). DESTROYED forces `1.1`. |
| `oddsOfDecayFire` | `0.20` | Fraction of collapse rubble that catches fire. Only bites when `includeFires` is on. An Apocalypse has no burning debris unless you set this (from 8.2). DESTROYED forces `0.07` — even 0.2+ reads as a carpet of flame. |
| `oddsOfPristineRoad` | `0.0` | Chance a road chunk is spared and stays intact, so a ruined grid keeps walkable stretches. An Apocalypse has `0.3` unless you set it (from 8.2). |
| `railways.gaps` | `0.6` | **Ruined railways** (8.2, in worlds made with it), wherever roads or buildings decay: the share of a track's lengths of eight rails with a piece missing (0 to 4). Goes up and down with `roadIntensity`, so an Apocalypse has less than this. |
| `railways.holes` | `0.5` | How much of what is built has gone: pieces of a viaduct's edge, a station's roof and glass, parapets, fences, a crossing's posts (0 to 4; `0`: all of it stands). Goes with `buildingIntensity`. |
| `railways.growth` | `0.4` | The share of the track's bed that has turned to earth, grass and moss, where `overgrowth` is on (0 to 1). Above `0` the trees beside the line are left over it as well. |
| `railways.trains` | `false` | Whether a train standing in a ruined place runs by itself, as one in a living city does. Off, it stands where it was left until somebody drives it. |
| `railways.trees` | `1.0` | How thickly trees have come up on the line's bed, where `overgrowth` is on (0 to 4; `0`: none). |
| `highways.wear` | `0.5` | **Ruined highways** (8.2, in worlds made with it), with cities apart on vanilla land and wherever roads decay: the share of the surface that is broken up, and how far the lines have faded (0 to 4). Goes up and down with `roadIntensity`. A highway on CityWorld's own land is a street, and decays as one. |
| `highways.holes` | `0.6` | How much of what is built has gone: a bridge's sides, railings, the barrier down the middle, a tunnel's lining and lamps, signs (0 to 4; `0`: all of it stands). |
| `highways.growth` | `0.25` | The share of the surface that has come up in earth, grass and moss, where `overgrowth` is on (0 to 1). Above `0` the branches of the trees beside the road are left over it as well; `0` has them cut back, as over a road in use, and no trees on it. |
| `highways.trees` | `1.0` | How thickly trees have come up at the road's edges, down its middle and now and then in a lane, where `overgrowth` is on (0 to 4; `0`: none). `1` is about seven to each 16 blocks of a wide road through a wood, and few on open land. They are the kinds that grow there by themselves, a biome mod's too. |
| `cables` | `0.4` | The share of a pack's strung cables that hang broken where roads or buildings decay (8.2, in worlds made with it). Only for packs that draw it (CityWorld: City Kit, CityWorld: Cyberpunk). |
| `freestanding` | `0.5` | How hard what stands by itself is hit (8.2, in worlds made with it): silos, storage tanks, gasometers, biodomes, monuments and statues, as a share of the holes a building of that height gets (0 to 4). They are thin, so `1` leaves little of them; `0` leaves them whole. Goes with `buildingIntensity`. |
| `vaults` | by style | From 7.7. The great vaults under the wild hills, which only an Apocalypse had. `true` puts them in any world that has bunkers, `false` takes them out of an Apocalypse (it has plain bunkers there instead). Left out: in an Apocalypse, and in a Modern world with ruined [zones](#zones--the-world-dealt-into-areas-that-are-each-drawn-their-own-way-77). Customize: **Vaults**. |
| `hiddenSpawners` | by style | From 7.7. The zombie spawners hidden in buildings' cellars, some sealed under the floor, which only an Apocalypse had. `true` or `false` says so for the whole world. Left out: in an Apocalypse, and in the ruined areas of `zones`. Customize: **Cellar spawners**. |

### `caves` — the underground: cave biomes and structure caverns

Two things here are **datapack tags, not settings**, because they are lists of ids rather than numbers:

| Tag | What it decides |
|---|---|
| `#cityworld:off_by_default` (structure sets) | From 7.3: the sets a new world leaves out although it places every other one (see `structures.placeAll`). Ships as vanilla's mineshafts. Add a set to keep it out of new worlds until someone ticks it; `"replace": true` with an empty list lets mineshafts back in. A set in `#cityworld:allowed` is placed whatever this tag says. |
| `#cityworld:allowed` (structure sets) | Which vanilla and mod structures generate **in a world made before 7.3, and in the styles that are a terrain of their own** (a new Modern, Apocalypse, Classic, Destroyed or Sparse world places every set: `structures.placeAll`). Ships as strongholds, trial chambers, ancient cities, Nether fortresses and bastions, and End cities, plus optional entries for Cataclysm, Dungeon Crawl, Battle Towers and Alex's Caves (used only when those mods are installed). Add another mod's structure set here and it will generate; **an absent or empty tag means none**, so a stripped datapack falls back to CityWorld-only worldgen rather than letting villages loose. A set that should generate only when another mod is installed goes in the `cityworld:placed_sets` data map instead (see `structures` below): CityWorld ships vanilla's villages there for Cobblemon. |
| `#cityworld:cave_pool` (biomes) | Which cave biomes the underground draws from. Ships as deep dark, lush, dripstone, and sulfur caves (Minecraft 26.2+, marked optional so it is simply absent on older versions), plus optional Biomes O' Plenty and Alex's Caves cave biomes. Add a modded cave biome here and it will appear. |

> **Adding another mod's structures — and telling whether it worked.**
>
> Put `data/cityworld/tags/worldgen/structure_set/allowed.json` either in a world datapack
> (`<world>/datapacks/<name>/`, that world only) or in a data-only mod jar in `mods/` (every world).
> Keep `"replace": false`, and write each entry as `{ "id": "themod:their_set", "required": false }` —
> **one unknown *required* entry discards the entire tag**, which silently removes strongholds and with
> them the End portal. List the mod's *structure **sets*** (`worldgen/structure_set/`), not its structures.
>
> Three different things look alike here, and confusing them costs an afternoon:
>
> | What you see | What it actually proves |
> |---|---|
> | `/locate structure <id>` offers the name in **autocomplete** | Only that the **mod** is installed — that list comes from the structure registry, which the mod fills on its own. It looks identical whether or not your tag took. |
> | The pack appears in the **Mods list** (or `/datapack list`) | Your **file loaded**. Still not that the tag merged. |
> | `/locate structure <id>` **returns a position** | Placement works — the tag took. This is the only one that answers the question. |
>
> Two silent failures worth knowing. A structure whose biomes CityWorld's biome source cannot produce is
> **dropped even when allowed** (the game discards any structure set it cannot host), so check the mod's
> `tags/worldgen/biome/has_structure/` against what CityWorld actually generates. And nothing retro-fits
> into existing chunks — **test in a new world**, or at least in terrain that has never been generated.

The `caves` settings group is the numbers those tags cannot express:

| Setting | Default | What it does |
|---|---|---|
| `structureCarveHalo` | `10` | How far, horizontally, terrain is cleared past the pieces of a structure that expects a cavern around it — an ancient city, in practice. Too small and the city reads as a row of boxes instead of one hall; larger gives a roomier, emptier space. |
| `structureCarveHaloUp` | `6` | The same, upward — headroom, not a chimney. Nothing is ever carved *below* a structure, because the game piles material there to hold it up. |
| `surfaceMargin` | `8` | How far below the ground a cave patch begins, so a patch can't bleed into surface grass and foliage colour on a hillside. |
| `patches` | `[]` | Per-biome patch shaping. **Empty means the shipped defaults**; listing any entry replaces the lot. |

Each `patches` entry takes `biome` (required), plus `cell`, `percent`, `minY` and `maxY`. `cell` is the
patch grid size in blocks (bigger = bigger, further-apart patches), `percent` roughly what share of
cells are that type, and `minY`/`maxY` the depth band it applies in.

**Order matters.** The first entry whose cell matches owns the whole column — one cave type per column,
never stacked — so list the rarest and deepest first. A biome must still be in `#cityworld:cave_pool` to
appear at all; `patches` only shapes it. That is also how you give a **modded** cave biome proper
geometry instead of the generic fallback it gets from the tag alone.

The shipped defaults, if you want to start from them:

```json
"caves": {
  "patches": [
    { "biome": "minecraft:deep_dark",       "cell": 176, "percent": 4, "minY": -64, "maxY": -24 },
    { "biome": "minecraft:sulfur_caves",    "cell": 112, "percent": 5, "minY": -64, "maxY":  -8 },
    { "biome": "minecraft:lush_caves",      "cell":  80, "percent": 5, "minY": -40, "maxY":  40 },
    { "biome": "minecraft:dripstone_caves", "cell":  96, "percent": 6, "minY": -60, "maxY":  20 }
  ]
}
```

> **Careful with `deep_dark`'s `maxY`.** It stops at `-24` because that is where ancient cities
> generate. Raise it and you advertise the biome above the depth anything can use it — and you start
> eating the clearance that keeps ancient cities from opening into your sewers and cisterns.

Cave biomes bring their own mobs. The deep dark carries none at all, plus wardens.

### `shops` — themed retail with villager job blocks (MODERN dressing)

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `false` | Villager job-site blocks so a store/farm reads as its trade (cartography table = map seller, fletching table = fletcher, smoker = butcher, ...), a composter at farm edges, and a rare fish-pond farm. The shop classification itself is always computed for `/cityinfo`; this only governs block placement. |
| `malls` | `true` | Shopping malls (MODERN and APOCALYPSE): rare, at the edge of town, two or three storeys round a glass-roofed atrium, built in wings — a bar, L, T, U, Z or cross, up to eight chunks each way — with dozens of named shops, each with its own loot table (`chests/mall_<kind>`, each ending in an `_extra` hook), and car parks out to the road. Announced as the landmark kind `mall`. Independent of `enabled`. |
| `oddsOfAtmInCivic` | `0.333` (1 in 3) | **ATMs: civic**: the chance each ground-floor chunk of a city hall or courthouse has a cash machine against an inside wall, from `#cityworld:fittings/atm`. Only when a mod supplies one ([Modernlife](https://www.curseforge.com/minecraft/mc-mods/modernlife)'s ATM is listed); none otherwise. |
| `oddsOfAtmInShops` | `0.125` (1 in 8) | **ATMs: shops**: the same, per ground-floor chunk of a shop. |
| `oddsOfAtmInMalls` | `0.2` (1 in 5) | **ATMs: malls**: the same, per chunk of a shopping mall's ground floor. |
| `oddsOfPokecenter` | `0.018` (1 in 55) | **Pokémon Centers** (*with Cobblemon*): per road-fronting building chunk of a lowrise, midrise or highrise district, a one-chunk Pokémon Center — the healing machine behind the counter, a nurse, PCs, beds upstairs, a pasture out the back, a Poké Ball on the roof, chests on `cityworld:chests/pokecenter`. Only rolled while `#cityworld:fittings/healing_machine` has a block in it (Cobblemon's `healing_machine`; a pack can point it at another mod's), so a world without Cobblemon plans exactly as before. `/cityfind lot pokecenter`. |
| `oddsOfGym` | `0.048` (1 in 21) | **Pokémon gyms** (*with Cobblemon*): per building chunk of a municipal district, a two-storey gym typed by position (fire, water, grass, electric, rock, ice, psychic, fighting — the arena in the type's colour with its gem block at the heart), bleachers, a challengeable gym leader with a typed party (a Cobblemon NPC of class `cityworld:gym_leader_<type>`), prize chests on `cityworld:chests/gym`. Same guard as the Centers. `/cityfind lot gym`. |
| `gymLeaderLevel` | `25` | **Gym leader level** (*with Cobblemon*): the gym leaders' level — their party of three to five is rolled from the gym's typed pool at that level when you challenge them. |
| `bankPlazaRadius` | `2` | **Bank plaza (Modernlife)**, *1.20.1 only, the one version Modernlife ships for*: with Modernlife installed, a new world's spawn sits on a paved town square this many chunks out (2 = 80 blocks: paving, street lamps, benches, planters) so the bank Modernlife builds beside a new player lands on the square instead of on top of a shop. 2 is the smallest at which Modernlife's own flat-land check passes where the player lands. The city's roads run up to its kerb. `0` for none. Decided when the world is created. |

### `structures` — which vanilla and mod structures this world places

Two lists of structure-**set** ids laid over a base, and two switches. The base is every installed set except
those in `#cityworld:off_by_default` (mineshafts) when `placeAll` is on, and the tag `#cityworld:allowed` when it
is off (strongholds, trial chambers, ancient cities, the Nether's fortresses and bastions, end cities, and several
mods' sets). This is what the Structures page of the Customize screen writes.

| Setting | Default | What it does |
|---|---|---|
| `allow` | `[]` | Structure sets to place as well: `["minecraft:villages", "minecraft:woodland_mansions"]`. |
| `deny` | `[]` | Structure sets to stop placing: `["minecraft:trial_chambers"]`. |
| `placeAll` | by the world's age* | Place every installed structure set, vanilla's and mods', except those in `#cityworld:off_by_default` (mineshafts). `false` places only the sets in `#cityworld:allowed`. `allow` and `deny` are laid over whichever it is. Always on in a vanilla-land world, mineshafts included: its wild is a normal world. |
| `wildernessOnly` | by the world's age* | Keep every placed set to the wild: a structure never starts in a platmap the city plans to build (a district of any kind, farms and outland included) — so a pond or ruin structure cannot cut a city in two. Strongholds are never affected: the eyes of ender point at their ring whether or not one stands. Set by set instead, a datapack tags `#cityworld:wilderness_only` (structure sets; Arboria's lakes ship in it). |

\* **Left out of the settings, both follow the world's age**: on for a world made with 7.3 or later in the
Modern, Apocalypse, Classic, Destroyed or Sparse style, off for an older world and for the other styles. An older
world reads the same settings entry from the jar and has cities already planned around its structures, so it is
left as it was made; write `true` or `false` and that is obeyed in any world. A world's age is the `"made_with"`
number in its generator, which the world presets and Customize write (`73` from 7.3; `7` for 7.0 to 7.2). **A pack
that ships its own world preset or dimension file** carries the number it was written with: change it to `73` to
give new worlds these defaults, or leave it and set the two switches outright. From 7.4 the number is `74`, and a
world with `74` or more also plans [building kinds](Building-Kinds) (the fire and police stations, and a pack's
own); a world with less never does, so its half-built districts stay as they were planned. From 7.5 it is `75`: highways
meet water at its own height (a terrain mod's lakes, rivers and sea level) and may go under long crossings in glass
tubes (`cities.highways.underwater`); a world with less keeps its bridges as they were. `/cityexport` writes both answers as
the world it is run in resolves them.

Ids are sets (`data/<namespace>/worldgen/structure_set/`), not single structures. An id whose mod is not installed
is ignored.

**With Cobblemon installed**, vanilla's villages (Cobblemon's Pokémon Centers are village houses) and Cobblemon's own
ten structure sets (habitats, ruins, Gimmighoul towers, fishing boats, shipwreck coves) are placed as well, and kept
to the wild. That comes from the data map `data/cityworld/data_maps/worldgen/structure_set/placed_sets.json`, whose
entries carry a `neoforge:conditions` `mod_loaded` guard — the thing a tag entry cannot say. A pack can add its own
entries: `"minecraft:woodland_mansions": { "neoforge:conditions": [{ "type": "neoforge:mod_loaded", "modid": "mymod" }],
"value": { "allow": true, "wild": true } }` (`allow` defaults true, `false` takes a tagged set away; `wild` defaults
false). The Structures page shows the result as the set's default tick, and `allow`/`deny` above still win. A structure still only appears where its biomes exist. The Nether and the End follow the overworld's
lists. Cities keep clear of whatever is placed.

### `subways` — a metro under the city (MODERN and APOCALYPSE; forced off elsewhere)

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | **Metro** in Customize (On / Off). A station in every urban district — a ticket hall beside a road, switchback stairs down to twin-track platforms 24 blocks under the street — and tunnels to the first station along its row or column up to six districts away, so lines cross the countryside between city clusters. East-west lines run on the upper level, north-south lines eight blocks lower, so lines never junction; a station on both is an interchange with stairs between its halls, and one with a single line each way joins them in a sloped loop instead of two dead ends. Lit, ringed in brick, powered rails so a cart runs the line. Stations announce as the landmark kind `subway` (off by default). |
| `spawners` | `true` | In a ruined (APOCALYPSE) world, sewer-mob spawners in niches in the tunnel walls. |
| `stops` | `true` | **Metro stops** in Customize (Mod support). With Improvement Minecarts installed (mod or datapack), each platform track gets a stop: a lapis block under the rail mid-platform (gold at the end of a line, where a train reverses) and a sign with the station's name beside it, which the mod announces. Without the mod nothing is drawn. From 8.2 a pack can name its own marker blocks (`#cityworld:fittings/rail_stop_marker`, `rail_terminus_marker`), and the stops are then marked without Improvement Minecarts. |
| `oddsOfTrain` | `0.5` (1 in 2) | **Metro parked trains** in Customize (Mod support). With a train mod that supplies one (Choo Choo; the entity tag `#cityworld:subway/locomotive`), the chance a station has a train standing at one platform, coupled and facing out. Without one, nothing is rolled. |
| `smoothBends` | `true` | **Smooth bends** in Customize. With Slash Rails installed, every subway bend is smoothed the first time it is generated, as its Track Smoother would do it: carts ride round the curve instead of zig-zagging. The mod keeps the smoothing in the world's save; breaking or reshaping a rail undoes that run, and the Track Smoother redoes it. Without Slash Rails nothing happens, and **nothing happens while Choo Choo is installed** either: a Choo Choo locomotive cannot drive on smoothed track, so the bends stay as staircases (the log says so once). A railway between cities (`cities.railways`) has its bends and diagonals smoothed the same way. |
| `trainCarriages` | `2` | How many carriages a parked train has behind its locomotive (0 to 8; fewer when the platform runs out). |
| `electric` | `true` | **Electric line** in Customize. With Railcraft Reborn installed, a subway that is not a ruin is laid all in its **electric track** (booster, buffer stop and locking track too, where the mod has an electric one), and each station hall has two **nickel-zinc batteries** at the foot of its middle pillars, one against each track, so the batteries, both tracks and the tunnels on to the next stations form one charge network. An **electric locomotive** may be waiting at a station (shut down: open it and set it running), under the same `oddsOfTrain`; with Choo Choo installed too, a coin decides which kind a station gets. Apocalypse ruins stay unpowered, on abandoned track. Without Railcraft nothing changes. |
| `stationCharge` | `20` | How much charge the city puts into each station battery every tick while the station is loaded (0 to 100000; 0 = none: the batteries start empty and stay as players leave them). A running electric locomotive draws about 10 a tick, so the default keeps a line with a train on it charged and fills an empty battery (150,000) in about six minutes. The batteries are ordinary Railcraft batteries: a player's own generators can charge them as well. |
| `track` | `"auto"` | **Metro track** in Customize (Mod support, shown when a train mod's track is installed). **Minecraft 1.21.1 (NeoForge) in worlds made with road styles (8.0 and later), and 1.20.1 (Forge and Fabric) in worlds made with 8.2 or later.** What the subway's lines are laid in. `"auto"`: the track of an installed train mod that CityWorld can lay, Minecraft Transit Railway first (its London Underground trains suit the tunnels), then Create, otherwise minecart rails. `"vanilla"`: minecart rails with powered rails, whatever is installed. `"mtr"`: Minecraft Transit Railway's rails, one MTR station a station (both levels of an interchange are one station), its platform block along each platform edge. `"create"`: Create's track, a Create station block on each track of each hall. A mod's track asked for while the mod is not installed is minecart rails. The network keeps the track it was begun in, so adding or taking away a mod later never leaves it half one and half the other. |
| `bendRadius` | `32` | **Minecraft 1.21.1 (NeoForge), and 1.20.1 (Forge and Fabric) in worlds made with 8.2 or later.** Where the subway is in a train mod's track: the radius, in blocks along the line's middle, of the long curves a line takes from one row (or column) of the city to the next (12 to 40). A line without room for one of 12 keeps a tight bend in one chunk. Changes only lines in chunks not yet made. |
| `loops` | `"wide"` | **Metro loops** in Customize (shown when a train mod's track is installed). **Minecraft 1.21.1 (NeoForge), and 1.20.1 (Forge and Fabric) in worlds made with 8.2 or later.** Where the subway is in a train mod's track: the loop joining an interchange's two levels. `wide`: two wide curves round the eight chunks beside the station, where they are free (else the halls end in buffers); `tight`: the old loop of quarter circles round the station's corner; `none`: buffers at every interchange. |
| `trains.service` | `"both"` | **Metro trains** in Customize (On / Off, as Mainline trains). **Minecraft 1.21.1 (NeoForge), and 1.20.1 (Forge and Fabric) in worlds made with 8.2 or later.** The metro's trains in a train mod's track: `both` (a train to drive on the first track, one to a timetable on the second), `timetable`, `drive`, `none`. |
| `trains.mtrCars` | `["london_underground_1995_cab_3"]` | Minecraft Transit Railway: the cars of a metro train, by MTR's vehicle id. |
| `trains.carriages` | `2` | Create: carriages of a metro train (1 to 3; fewer where the platform is short). |
| `trains.siding` | `26` | Minecraft Transit Railway: the length in blocks of each metro track's siding, where its train is kept (0 = no MTR trains on the metro). The cars must fit it. |

### `roads` — road signs, bridges and parked vehicles (Macaw's Roads and Streets, Macaw's Bridges, Immersive Vehicles; nothing without them)

Every pool here is empty unless the road and bridge mods fill it (`#cityworld:fittings/road`, `#cityworld:fittings/skybridge`, `#cityworld:fittings/rope_bridge`), so without them these settings change nothing.

| Setting | Default | What it does |
|---|---|---|
| `driveOnLeft` | `false` | **Drive on** in Customize. The side of the road traffic keeps to: `false` the right (the US, most of the world), `true` the left (the UK). Every road sign stands on the driver's side of the traffic it is for and faces it. |
| `speedLimitUrban` | `0` | A town's speed limit, on the mod's signs (10 to 120 in tens; another number rounds to the nearest). `0` is the usual one: 50, or 35 where City Kit's American signs stand (a world that drives on the right, made with 8.2 or later; those signs go up in fives, 10 to 75). |
| `speedLimitRural` | `0` | The limit in a district that is mostly nature: neighbourhoods, farms, the outskirts. `0` is 30, or 25 on City Kit's American signs. Where a road crosses from one limit to another the signs come in a pair, back to back across the road: the new limit for the traffic going in, the old one for the traffic coming out. Where a road leaves a town for the wild, the town's name board and its "leaving" face, then a chunk in, the limit and its end. |
| `oddsOfSpeedRepeat` | `0.125` (1 in 8) | The chance a straight stretch in the slower zone repeats its limit, as a pair. |
| `skybridges` | `false` (Apocalypse `true`) | **Skybridges** in Customize. A deck between an upper floor of two neighbouring towers of different buildings, with a doorway cut into each wall: survivors' ways about a ruined city, so Apocalypse has them by default and a working city does not. As often a one-wide rope bridge as a two-wide solid deck, each from its own pool (`#cityworld:fittings/skybridge`, `#cityworld:fittings/rope_bridge`). Each half runs from its chunk edge until it meets the building. |
| `oddsOfSkybridge` | `0.333` (1 in 3) | The chance each qualifying pair of towers gets a deck. |
| `skybridgeMinFloors` | `6` | Both towers must have at least this many floors; the deck lands on the highest floor they share, never the second floor or lower. |
| `oddsOfStreetRope` | `0.333` (1 in 3) | With skybridges on, the chance a district gets one rope bridge across a street, between two towers that face each other over a road. Never more than one per district. |
| `wildBridges` | `true` | **Wild rope bridges** in Customize. A one-wide rope bridge from a ridge crest in the wild across a valley to where the far side's ground comes back up to the deck, so it always lands on the hill and needs no support. A find, not a fixture: see `wildBridgeRegion`. |
| `wildBridgeDepth` | `8` | How far the valley floor must lie below the crest for a rope bridge to be worth building. |
| `wildBridgeSpan` | `48` | The longest bridge, in blocks; a valley wider than this gets none. The shortest is a chunk. |
| `wildBridgeRegion` | `32` | The size of a bridge region, in chunks square. A region has at most one wild rope bridge, wholly inside it: its seed orders its chunk rows and columns, and the bridge is the first span along the first of them that has one. |
| `oddsOfWildBridge` | `0.5` | The chance a region has its bridge (1 in 2). At the defaults a mountain range shows one, maybe two. |
| `vehicles` | see below | Immersive Vehicles' and Ultimate Car Mod's parked vehicles (7.0), and DragN's Valiant Vehicles' (8.3). **Parked vehicles** in Customize. |
| `carParks` | see below | Car parks as buildings of their own (7.0). **Car parks** in Customize. |

`vehicles` is a group of its own. Every parked vehicle costs the client frames (a car park with a bay in two filled
ran at 1 fps), so by default they are few: about one in two mall car-park chunks holds one, and one district in two
has one at a kerb.

```json
"roads": { "vehicles": { "enabled": true, "carParkVehicles": 1, "oddsOfParkedVehicle": 0.5, "streetVehicles": 1, "oddsOfStreetVehicle": 0.5, "fuel": 1000, "fuelMin": 0 } }
```

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | With Immersive Vehicles and a vehicle pack, park real vehicles: in mall car parks (the bays hold block cars otherwise; a ruin keeps its block wrecks) and at the kerbs of straight streets. The vehicles are data: see PALETTES.md, "Parked vehicles". Nothing is placed without the mod. |
| `carParkVehicles` | `1` | The most real vehicles a mall car-park chunk holds (it has eight bays). The other bays stay empty. |
| `oddsOfParkedVehicle` | `0.5` | The chance each of those is there. |
| `streetVehicles` | `1` | The most vehicles a district (a 10×10-chunk platmap) parks at its kerbs, each on a different straight street, mid-chunk, in the kerb lane, nose along the traffic on its side (`driveOnLeft`). Never in a ruin, a tunnel or on a bridge. |
| `oddsOfStreetVehicle` | `0.5` | The chance a district has its street vehicles at all. |
| `fuel` | `1000` | The most fuel a parked vehicle has in its tank, in millibuckets: lava for Immersive Vehicles (its stock fuel), bio diesel for Ultimate Car Mod. Each vehicle gets a random amount between `fuelMin` and this. `0` parks them all dry (the gas stations' pumps are full). |
| `fuelMin` | `0` | The least fuel a parked vehicle has. |

`kinds` is a group of its own (8.0): **roads by district**, and the street grid's main roads. What each kind of
road is made of comes from data files (`data/<namespace>/cityworld/road/`, see *Kinds of road* in Building
Palettes); these settings say whether a world lays them and how its grid is dealt.

```json
"roads": { "kinds": { "enabled": true, "mainSpacing": 3, "mainJitter": 1, "missingStreets": 1.0, "narrowRoads": true, "highwayEvery": 3 } }
```

| Setting | Default | What it does |
|---|---|---|
| `enabled` | by the world's age | **Road styles** in Customize. Roads by district: dirt tracks through farmland and the wild, lanes among the houses, concrete in industry, and whatever road kinds a datapack adds. From 8.0 car parks and drives are paved as the road they open onto. Left out: on in a world made with 8.0 or later, off in an older one (whose new chunks keep its one road). `false`: every street the same, as before 8.0. `true` in an older world switches it on for chunks not yet made, and with it 8.0's streets over water. |
| `mainSpacing` | `3` | A main road every this many lines of the street grid (a line is five chunks from the next), on both axes. `1`: every street is a main road. 1 to 16. |
| `mainJitter` | `1` | How far the seed may move each main road from an even spacing, in lines, so they are not ruler-regular. `0`: evenly spaced. |
| `missingStreets` | `1.0` | **Missing streets** in Customize. How often a quiet district (houses, low and mid rise, shops, construction) leaves one of its inner streets out, as a share of CityWorld's own odds: `0` never, `1` as it has always been, up to `4`. With road kinds on, a main road is never left out. This one applies to worlds of any age. |
| `narrowRoads` | `true` | **Narrow roads** in Customize (from 8.0). A road kind may be narrower than the ten blocks every street was (its `width`), with a verge each side: CityWorld's own lanes, farm and country tracks and park drives are 6 wide, the main roads through farmland and the wild 8. `false`: every road is the full width, whatever its kind says. |
| `highwayEvery` | `3` | **Highways** in Customize (from 8.0). One main road in every this many is a highway: a dual carriageway with a median where it crosses farmland and the wild, a main road in town, at junctions, in tunnels and on bridges. `0` for none. A road kind for the `highway` tier says what it is made of. Needs `narrowRoads`. |
| `railways.enabled` | by the world's age | **Mainline railways** in Customize (On / Off; from 8.0; the same row as `cities.railways.enabled`: it turns both). Left out: on in a world made with 8.2 or later, off in an older one, whose new chunks would meet a line that stops at the ones already made. Railways between the towns of CityWorld's own land: lines along the grid from station to station, with level crossings over the streets, viaducts over water and tunnels through hills. Needs road styles by district (a world made with 8.0 or later). The "Cities apart" land has its own railways, `cities.railways`. The track they are laid in (rails, Create's track or MTR's rails) is `cities.railways.track`, the same setting as the railways between cities (Minecraft 1.21.1 on NeoForge, and 1.20.1 in worlds made with 8.2 or later). |
| `railways.every` | `4` | About one row of districts in this many has a west-east line, and one column in this many a north-south line (1 to 16). A district is 160 blocks across. Never two lines in neighbouring rows from 3 up. |
| `railways.northSouth` | `true` | Whether there are north-south lines as well as west-east ones. Off: no line ever crosses another. |
| `railways.stationEvery` | `4` | Along a line the districts are taken this many at a time (2 to 16), and the most built-up town district of each group gets the station. Lower: more stations, closer together. |
| `railways.longestRun` | `24` | The furthest apart, in districts, two stations may be and still be joined (2 to 96). 24 is 3,840 blocks. |
| `railways.longestViaduct` | `640` | The widest stretch of open water, in blocks, a line will cross on one viaduct (0 to 4096). A line that would need a longer one is not built. 0: no line crosses water more than a chunk wide. |
| `railways.doubleTrack` | `5` | A line has two tracks where the town at either end counts this many town districts among the nine round its station (1 to 9); 0: every line is a single track. |
| `railways.poweredEvery` | `24` | A powered rail on a redstone block every this many rails (8 to 96). There is always one either side of a street, since none is laid in the street itself. |
| `railways.gates` | `true` | Barrier posts, lamps and warning signs at a level crossing. `false`: the rails cross the road with only the stop lines. |
| `railways.arches.enabled` | `true` | The line runs on a viaduct through built-up districts. `false`: on the ground everywhere, with a level crossing at every street. |
| `railways.arches.rise` | `8` | How high the track is over the streets, in blocks (7 or 8). Eight leaves five blocks of air over a road under the girders. |
| `railways.arches.gap` | `1` | The line stays up across this many districts that are not built-up when a built-up one follows, instead of coming down and going straight back up. |
| `railways.arches.share` | `0.5` | The share of towns a line passes through where it is up on the viaduct (0 to 1). The others keep it on the ground, with a level crossing at every street. One answer for each run of built-up districts along a line; the densest are likelier to be raised, thin neighbourhoods likelier to be on the ground. `1`: a viaduct through every town. `0`: none. |
| `railways.arches.units` | `{"shop": 4, "office": 2, "workshop": 2, "lockup": 1, "open": 1}` | What stands in the arches, by weight. Leave a kind out (or give it 0) to have none of it; `{"open": 1}` leaves every arch empty. |
| `railways.arches.shuttered` | `0.2` | The share of shops, offices and workshops that are shut behind a roller shutter (0 to 1). A lock-up always is. |
| `railways.arches.lampEvery` | `2` | A lamp hangs on every this-many-th pier along the footway. |
| `railways.panelEvery` | `6` | Through an industrial district the metal fence along the line has a panel from `#cityworld:rail/industrial_panel` at about one block in this many, where a pack has put anything in that tag. `0`: no panels. |
| `railways.arches.industrialUnits` | `{"workshop": 5, "lockup": 4, "open": 1}` | What stands in the arches of an industrial district, by weight, the same kinds as `arches.units`. There a workshop is a machine shop and a lock-up is storage. |
| `railways.arches.rampChunks` | `2` | How many chunks a ramp between the ground and the viaduct takes: `2` is a block up in every four, `1` a block in every two. |
| `railways.joinSubway` | `0.5` | The share of the stations in a district with a subway that have the subway station built beside them, a door from one to the other (0 to 1). `0`: never; every such station has a board giving the way instead. |
| `railways.oneBuilding` | `0.5` | Of the stations that have the subway built beside them (`joinSubway`), the share that are one building with it (0 to 1): the subway's hall in the station kind's materials, wall to wall with the station's building and a doorway between where it has one. `0`: every joined pair is two buildings with a door from the square. |
| `railways.throughTrains` | `0.5` | From 8.2, in worlds made with it: the chance a train stands at a station the line runs on through, on each of its tracks, at the middle of the platform (the first track's facing up the line, the second's down it). `0`: never. Where a track ends the chance is `cities.railways.oddsOfTrain`. **Mainline parked trains** in Customize sets both. Needs a mod that has trains to stand on rails; one that is never driven off stands in the way of a minecart coming through. |
| `highways.enabled` | `true` | **Highways between towns** in Customize (from 8.0). On CityWorld's own land, a highway's line goes on across the gap between two towns that the streets do not join: a tunnel through the hills, a bridge over the water, a dual carriageway across open ground. Needs road styles by district (a world made with 8.0 or later). `false`: a highway stops at the edge of each town, as before. |
| `highways.mainRoads` | `false` | `true`: every main road's line crosses the gaps too, not only the highways'. Many more roads across the wild. |
| `highways.longestGap` | `1280` | The longest gap, in blocks from the town's last junction to the next town's first, a highway will cross (160 to 4096). A district is 160 blocks across. |
| `highways.longestBridge` | `640` | The widest stretch of open water, in blocks, a highway will cross on one bridge (0 to 768). A gap that would need a longer one is left as it is. 0: no highway across water more than a chunk wide. |
| `highways.townReach` | `3` | A gap is joined only where a town lies within this many districts of each end, along the level ground beyond it (1 to 8). |
| `highways.giveWay` | `false` | `true`: where a structure (a ruined portal, a shipwreck, a village) would stand on a highway between towns, the highway is not built and the structure is. `false`: the highway is built and the structure is left out; one wholly underground (a stronghold, trial chambers) stays. |

The `railways.*` rows are a group inside `roads.kinds` (a railway on CityWorld's own land; the "Cities apart" land has its own, `cities.railways` below). Example, in a world settings file:

```json
{
  "roads": {
    "kinds": {
      "railways": { "enabled": true, "every": 3, "stationEvery": 4 }
    }
  }
}
```

`carParks` is a group of its own: car parks in place of a building, in the modern family's highrise, midrise and
lowrise districts (the mall keeps its own whatever these say).

```json
"roads": { "carParks": { "enabled": true, "oddsOfSurface": 0.0147, "oddsOfMultiStorey": 0.0147, "minLevels": 2, "maxLevels": 4 } }
```

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Car parks of their own: a surface car park (the mall's lot: bays, lamp posts, verges, open to every road it fronts) or a multi-storey one (decks joined by slab ramps in two lanes, an aisle wide enough to turn in and a row of bays sized for a real vehicle, railed open sides, a ladder up the stairwell). Each grows into its neighbours like a building, and holds parked vehicles by the `vehicles` rules. **Car parks** in Customize. |
| `oddsOfSurface` | `0.0147` | The chance each building pick is a surface car park instead (one in sixty-eight). |
| `oddsOfMultiStorey` | `0.0147` | The chance each building pick is a multi-storey car park instead (rolled first, one in sixty-eight). |
| `minLevels`, `maxLevels` | `2`, `4` | How many decks a multi-storey car park has, picked per car park. Each deck is four blocks (five in a world made before 7.4, which keeps the older layout). |

### `cities` — cities in a vanilla world, highways, rivers and oceans

| Setting | Default | What it does |
|---|---|---|
| `vanillaTerrain` | `false` | **Land: vanilla** in Customize. The land is vanilla's throughout (its biomes, mountains, rivers and structures), and CityWorld builds cities on it like villages: one per `spacing`-block cell, each on its own level, with quays and natural banks where a river runs through. Modern-family and Classic styles; a style that is its own terrain (floating, flooded, dunes, astral, maze, nature, metro) ignores it. |
| `spacing` | `2048` | Blocks between cities in a vanilla world (one city per cell this wide). `1024`–`16384`. The whole city and its blend ring into the land must fit in its cell, so the spacing caps the size: `1024` fits 4 districts across, `1536` 6, `2048` 9, and a city *d* across needs about 179 × *d* + 284 blocks. **With a settlement map** (real-world cities, the Terrarium add-on) in a world made with 7.7 or later, the spacing does not cap the size: a town is as big as the map has it, up to `settledLargest` across, and reaches into the cells beside it, so a close spacing gives many towns without cutting the big cities down. |
| `districts` | `3` | How many districts across a vanilla-world city is. `1`–`8`. In a world made with 7.0 or later a size too big for the spacing is built as the biggest that fits (Customize's **City size** shows "(N fit)" in gold); before 7.0 that city was not built at all. |
| `districtsVariance` | `1` | How much each city's size varies from `districts`, plus or minus. `0`–`3`. |
| `settledLargest` | `16` | From 7.7. **Biggest real city** in Customize. With a settlement map (real-world towns: the Terrarium add-on), in a world made with 7.7 or later: the most districts (160 blocks each) across a city is built. A city is as big as the map has it up to this. `1`–`64`; London at Terrarium's zoom 12 is about 16 across. |
| `riverWalls` | `8` | From 8.0, in a world made with 8.0 or later. Where a city stands this many blocks or more above its river (the bank or the water at the edge of a built lot), the drop is a stone-brick retaining wall with buttresses and a coping, from the river's bed up to just over the street, and not a face of bare rock. A mooring or a loading quay keeps its open side. `0` for no walls; `1`–`64`. |
| `riverQuays` | `2` | From 8.0, in a world made with 8.0 or later. Where a built lot stands this many blocks or more above the water or the bank beside it, and less than `riverWalls`, its edge is a plain stone-brick quay from the river's bed to the city's ground: no coping, no buttress. A promenade or a mooring has its own quay wall and is left alone. `0` for none; `1`–`64`. |
| `levelRange` | `40` | How far above CityWorld's street level (y 64) a vanilla-world city may stand, to sit on the land around it. `0`–`120`. |
| `maxWater` | `0.35` | The share of a candidate site that may be under the sea. A city fills that part in to its own level, so a coastal city takes a bite out of the ocean; `0` keeps cities off the water (the site is judged on a grid of points, so an inlet narrower than the grid can still be filled). **Sea under a city** in Customize (from 7.3.1). |
| `districtMix` | `{}` | From 7.4. Re-deals districts, for a world type that wants a different city: `{ "farm": { "industrial": 2, "lowrise": 1 } }` turns every farm district into industry two times in three and lowrise the third. CityWorld's own rule (how wild the ground is; on vanilla land, how far from the city's middle) still decides where each district falls, and a district the mix does not name is left alone. Names: `highrise`, `midrise`, `lowrise`, `municipal`, `industrial`, `construction`, `neighborhood`, `farm`, `park`, `outland`, `nature`, `shopping`; weights are whole numbers; a district may name itself to keep a share. On both lands. `-Dcityworld.probe=survey:schematics:12` prints the districts a settings entry gives over 576 platmaps. Datapack only. **`shopping`** (7.4) is a district nothing deals by itself: a mid-rise quarter where three buildings in four are stores. Name it here (`{ "midrise": { "midrise": 5, "shopping": 1 } }`) and palettes, spawn files and schematics can make it a place of its own. |
| `districtGrain` | `1` | From 7.4. How big the clumps of a `districtMix` are: the re-deal is shared by a square of this many districts a side (a district is 160 blocks), so with `3` a quarter of towers or a quarter of sprawl is about 480 blocks across. `1` deals each district on its own. `1`–`8`. Datapack only. |
| `districtRuin` | none | From 7.4. In a world whose buildings stand (Decayed buildings off), the chance a building of a district is a ruin anyway: `{"lowrise": 0.05, "construction": 0.08}` loses one lowrise building in twenty. Rolled once per building. Datapack only. |
| `marketStreets` | `0` | From 7.4. The share of city streets (junction to junction) that are pedestrian markets: the roadway paved over at the sidewalk's level, so no traffic, with the stalls of any `market` spawn file in a row along each kerb. A market file whose `odds` is no more than this dresses only those streets. `0`–`1`. Datapack only. |
| `boulevards` | `0.1` | From 7.4, in worlds made with it. The share of city streets (junction to junction) that are boulevards: a row of small trees down each pavement, two to a chunk on each side, each in a square of soil. A tree is left out where a lamp post, a sign or a dropped kerb has its place. A market street is never one. `0` for none. `0`–`1`. Datapack only. |
| `lots.greenhouses` | `0.1` | From 7.4, in worlds made with it. The share of crop fields that stand under glass: a greenhouse over the whole field, glass walls between posts where the field ends (one cell in from the lot's edge, the strip outside paved as the pavement is), a doorway toward each road, a roof of glass spans running with the crop rows, a lamp under each ridge. Never a paddock, a haystack, an orchard or a fallow field. Its frame, glass and lamps are the `farm/greenhouse_*` palette parts. `0` for none. Written `"lots": { "greenhouses": 0.1 }` inside `cities`. Datapack only. |
| `lots.zenGardens` | `0.06` | From 7.4, in worlds made with it. The share of park chunks that are zen gardens: raked sand with rocks, moss and bamboo, a blossom tree, a pond and a stone lantern, in place of the usual paths and trees (never a maze or a water tower; chunks two by two share the roll, so a garden may be four chunks). Ground, rake lines and rocks are the `park/zen_*` palette parts. `0` for none. Datapack only. |
| `lots.verticalFarms` | `0.25` | From 7.4. Of the fields under glass whose crop stays low (grain, roots, gourds, mushrooms, a paddy): the share that are vertical farms, the same bed three to five times (to `lots.verticalFarmTiers`) one above another on decks five blocks apart, a lamp let into each deck every fourth cell, inside one tall glasshouse. `0` for none. Datapack only. |
| `lots.verticalFarmTiers` | `5` | From 7.4. The most beds a vertical farm has, 3 to 12 (it has three at least). Datapack only. |
| `lots.barns` | `0` | From 7.4, in worlds made with it. The share of fields of stacked hay that are a barn in place of the open stacks: posts, plank walls and a pitched roof nine to thirteen high, the hay stacked in bays to within two of the rafters, one bay in six barrels of what the farms grow (`cityworld:chests/farmworks_output`), a doorway toward each road. Its blocks are the `farm/barn_*` palette parts. Off as shipped. Datapack only. |
| `lots.fallowFields` | `true` | From 7.4. Whether a farm district leaves some fields fallow. `false`: such a field grows wheat, carrots, potatoes or beetroot instead (for a world where every field stands under glass). |
| `lots.roofKits` | `0.333` | From 7.4. Of the pitched house roofs, the share laid from a roof kit (`#cityworld:fittings/roof_kit`: a mod's slope with corner and ridge pieces of its own, such as Yuushya Townscape's), when one is installed; the rest keep stair-shaped roof blocks. 0 to 1. |
| `lots.utilityPoles` | `0.7` | From 7.4. The share of streets in the lower-built districts (neighbourhoods, farms, lowrise, industry, construction, outland) that carry overhead lines on poles, when a mod's pole is installed (`#cityworld:fittings/utility_pole`, such as Yuushya Townscape's). Worlds made with 7.4 or later only. 0 to 1. |
| `lots.trafficLights` | `0.6` | From 7.4. The share of junctions in the built-up districts (highrise, midrise, lowrise, industry, municipal, construction, shopping) that have traffic lights, when a mod's signal is installed (`#cityworld:fittings/traffic_light`, such as Yuushya Townscape's): a post on each of the two corners without a street lamp, a head toward each street. Worlds made with 7.4 or later only. 0 to 1. |
| `lots.utilityPoleDistricts` | `["neighborhood", "farm", "lowrise", "industrial", "construction", "outland"]` | From 7.4. The districts whose streets may carry overhead lines (`lots.utilityPoles`), by the names `cities.districtMix` uses. Add `midrise` or `highrise` for a city that never buried its cables. |
| `lots.towerShapes` | `["big_to_small", "small_to_big", "undulate_in", "undulate_out"]` | From 8.2. The ways an ordinary tall building may step as it rises: narrower toward the top, wider toward the top, pinched in at the middle, bulging at the middle. A tower that rolls a shape you leave out takes the first one listed here that you kept (in the order `big_to_small`, `undulate_in`, `small_to_big`, `undulate_out`), and an empty list makes every tower straight. `["big_to_small", "undulate_in"]`: no tower wider at its top than at its foot. A [building kind](Building-Kinds)'s own `walls.taper` is not affected. |
| `lots.metalFences` | `0.75` | From 8.2 (worlds made with 8.2 or later). Of the factory yards with a fence round them: the share whose fence is metal (`#cityworld:fittings/site_fence`, iron bars without a pack); the rest are wooden (`fittings/farm_fence`). `1.0`: no wooden ones. |
| `lots.signs.enabled` | `true` | **Names on buildings** (8.2, in worlds made with it): apartments, offices, shops, works and public buildings carry their name in big letters on the wall above the street. They are vanilla text displays: a vanilla client sees them, and `/kill @e` removes them. |
| `lots.signs.share` | `0.9` | The share of buildings with a name on them. |
| `lots.signs.shares` | `{"vacant":0.6,"arcade":0.8,"subway":1.0,"platform":1.0,"railway":1.0}` | That share for one kind of building, over the one above. `subway` is the sign over a subway station's way in, `platform` the boards along its platforms; `railway` is all of a railway station's, over its door and on its platforms (a station without them has the small signs instead). |
| `lots.signs.desks.reception` / `executive` / `office` | `1.0` / `0.9` / `0.5` | **Name plates on desks** (8.2): the share of reception desks, of the desks on a bosses' floor and of those in other private offices that have one. Desks in the open floor have none. |
| `lots.signs.desks.boss` | `0.15` | Of the plates in those other private offices: the share that are a boss's as well ("CEO", "The Boss"). |
| `lots.signs.sizes` | see below | How big the names are: three sizes, dealt to a building by its own number. `small` `0.75`, `normal` `1.0`, `large` `1.5`: a capital letter in blocks (0.1 to 8). `kinds`: the shares of the three, `{"small": …, "normal": …, "large": …}`, for a kind of building (`apartments`, `tower`, `offices`, `shop`, `arcade`, `factory`, `warehouse`, `library`, …), for a group (`homes`, `business`, `trade`, `works`, `civic`) or for `any` other; as shipped `any` 2/6/2, `homes` 6/3/1, `civic` and `tower` 1/4/5, `offices` 1/5/4 (your own map replaces the whole of it). A sign that does not fit is made a size smaller. |
| `lots.signs.sizes.widest` / `covers` | `0.65` / `0.65` | The most of its front a sign may take: its length as a share of the front, and its area in square blocks for each block of front. Lower both for quieter streets. |
| `lots.signs.sizes.longest` / `tallest` / `least` | `24` / `1.8` / `0.45` | The longest and the tallest a whole sign may be, its board with it, and the smallest a capital letter is made to fit, all in blocks. |
| `lots.signs.sizes.boldest` | `"small"` | The largest size that may be bold: `none`, `small`, `normal` or `large`. |
| `lots.signs.rounded` | `0.65` | The share of the boards with stepped, rounded corners, where the board's style leaves it open. |
| `lots.signs.taglines` | `0.4` | The share with a small second line ("Est. 1982"). |
| `lots.signs.lit` | `0.35` | The share that shine at night, where the sign's style leaves it open. |
| `lots.signs.perBuilding` | `2` | The most sides of a building with its name (1 to 4). |
| `lots.signs.viewRange` | `2.0` | How far off the letters are drawn (1 is about 64 blocks). |
| `lots.signs.ruin` | see right | The names in a ruined world, none of them lit: `share` `0.6` of the signs are left; `letters` `0.2`, the chance of each letter to be gone (its gap stays); `hanging` `0.5`, the signs with a letter slipped or hanging by a corner; `askew` `0.3`, those hanging by one end; `boards` `0.7`, the boards with a corner or an end gone; `faded` `0.45`, how far the colours have gone. |
| `lots.signs.byHand` | `true` | Whether players take these signs down, put them up and change them (below). `false`: they are only scenery, and only a command removes them. |
| `lots.signs.plaques` | `0.5` | The share with a small plate by the door, where the style has one. |
| `lots.signs.towerStoreys` | `9` | The floors from which an office building counts as a tower, with a tower's names. |
| `lots.gardens.enabled` | `true` | From 8.2 (worlds made with 8.2 or later). **Gardens**: a house beside a road has a fence or a hedge round its lot, a gate on the road, a path to its front door, and the lots behind the houses are back yards. `false`: houses stand on open ground as before. |
| `lots.gardens.fenced` | `0.85` | Of the houses beside a road: the share with a fence or hedge round the lot. The rest keep the path (and the mailbox). |
| `lots.gardens.picket` / `fence` / `hedge` | `1.0` each | The shares of the three kinds of garden: a picket fence (`#cityworld:fittings/garden_fence`, a pack's; with none installed its share goes to the plain fence), a plain wooden fence (the fences of `#cityworld:fittings/fence`), a hedge (`#cityworld:fittings/hedge`). `0` rules a kind out. |
| `lots.gardens.backYards` | `0.6` | Of the lots that touch a house and no road (the middle of a block): the share that are a back yard. The rest stay wild ground. |
| `lots.gardens.shared` | `0.3` | Of the back yards that touch two houses or more: the share halved between two of them, a fence across the middle. |
| `lots.gardens.mailboxes` | `0.7` | Of the houses beside a road: the share with a mailbox beside the gate, when a pack has one (`#cityworld:fittings/house_mailbox`). |
| `lots.gardens.trees` | `0.5` | Of the parts of a back yard: the share with a tree. |
| `lots.gardens.sandGardens` | `0.2` | Of the parts of a back yard: the share laid as a sand garden (raked sand, a rock, stepping stones), from the zen garden's palette parts `park/zen_ground`, `zen_rock` and `zen_step`: the game's sand, mossy cobblestone and smooth stone until a pack fills them. |
| `lots.gardens.steppingStones` | `0.3` | The share of gardens whose way from the gate to the front door is stepping stones laid on the grass, not a paved path. Only where a pack's stepping stone (palette part `park/zen_step`) is a thin piece. |
| `lots.trafficLightDistricts` | `["highrise", "midrise", "lowrise", "industrial", "municipal", "construction", "shopping"]` | From 7.4. The districts whose junctions may have traffic lights (`lots.trafficLights`). |
| `lots.streetAirships` | `0` (Modern: `0.04`) | From 7.4, in worlds made with it. The share of the city's districts with an airship flying along one of their streets, between the buildings: over two road chunks end to end on a level stretch with no junction, its keel 46 to 85 blocks above the street. It is the wild's airship (and wears a pack's dress for one: the `fittings/airship_screen` and `light/airship` pools), but needs no wild land, so a built-up world has them. Never in a ruin; off with airborne structures off. The Modern entry asks for one district in twenty-five; every other entry for none. Datapack only. |
| `lots.marketRoundabouts` | `0` | From 7.4. The share of roundabouts whose middle is a market: a paved island (the `street/pedestrian` palette's paving, else the pavement's) with no fountain or statue, for a pack's [spawn files](Building-Palettes#putting-anything-in-the-city-spawns-from-70) with `"at": "market"` to stand their stalls round, facing in. Off as shipped (CityWorld has no stalls of its own); never in a world of ruined roads. Datapack only. |
| `minNear` | `0.75` | The share of a candidate site that must already lie within sixteen blocks of the city's level. Datapack only. |
| `rivers` | `false`* | Rivers on CityWorld's own land: springs in the hills, waterfalls, rivers widening to the sea, bridges where roads cross, and the waterside by district (quays, slips, harbours, beaches, lighthouses). *On in the world presets; off in a world saved before rivers existed, so an old world never grows a river that stops at the chunks it already has. |
| `highways` | see below | Roads between the cities of a vanilla world (7.0). **Highways** in Customize. |
| `oceans` | see below | Deep oceans on CityWorld's own land (7.0). **Oceans** and **Ocean share** in Customize. |

**Building signs by hand** (8.2, `lots.signs.byHand`). No mod is needed on the player's side.
- **Make one:** three signs of any wood in a row, and an ink sac under the middle one. In the creative inventory it is in Functional Blocks, beside the signs, when your own game has CityWorld. It looks like an oak sign in the inventory; on Minecraft 1.20.1 and 1.21.1 it looks like a sheet of paper, named "Building sign".
- **Put it up:** use it on a wall, and write the name in the game's own sign screen. A line that ends in ` +` goes on in the next one; a last line in brackets is a small line under the name.
- **Take it down:** hit the wall it hangs on. The sign drops, with its text, colours and size, and the block stays. A sign whose wall is broken, blown up or pushed away drops too.
- **On a desk:** use the sign on the **top** of a block and it stands there as a small name plate, its face to you. An empty hand writes it, a dye colours it, a hit takes it.
- **Change it:** an empty hand writes it again; a dye colours the letters; sneaking with a dye puts a board of that colour behind them (the same dye again takes it off); a glow ink sac lights it, an ink sac puts it out; sneaking with an empty hand steps it through small, normal and large.

`highways` is a group of its own:

```json
"cities": { "highways": { "enabled": true, "width": 9, "grade": 0.1, "fillMax": 8, "clearance": 5, "tunnel": 12, "speedLimit": 0, "reach": 3, "surface": "minecraft:cobbled_deepslate", "underwater": 0.5 } }
```

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true`* | **Vanilla land only.** A road from each city to the nearest city east and the nearest south (see `reach`). It leaves each city along one of the city's own streets (the city paves that street out to its edge for it), at the city's level, then winds round hills and along valleys rather than over them, and climbs no steeper than `grade`. Where the ground is higher it is cut through, where lower it is banked up, over water and deep drops it is a bridge (railings, piers), and under a ridge a tunnel (lit). Its surface is the city's street: a road mod's asphalt (Macaw's Roads) where the city has it. *On for a world made with 7.0 or later; **a world made before 7.0 never has them**, so explored land never meets a road cut off at its edge. A city with no city within `reach` that way gets no road that way. |
| `width` | `9` | The road's width in blocks, plus a kerb each side. `3`–`15`. |
| `grade` | `0.1` | The steepest climb: blocks up per block along (`0.1` is one in ten). The steps are half slabs where the surface has a slab. `0.02`–`0.5`. |
| `fillMax` | `8` | The deepest a road is banked up on the ground; deeper than this it is a bridge. `0`–`32`. |
| `clearance` | `5` | How high a bridge deck stands above the water it crosses. From 7.5, in worlds made with it, that is the water that is there — a lake or river above sea level too, Terrarium Expanded's Earth included — and the deck climbs to it at `grade` from either bank; before, it was the sea's level, so a highway over high water ran into it. `1`–`32`. |
| `underwater` | `0.5` | From 7.5, in worlds made with it. The share of long, deep crossings (water at least 96 blocks across and mostly 10 or more deep) that go **under** the water in a glass tube instead of over it on a bridge: a lit tunnel under the land tunnel's arch that follows the sea bed down and up at the highway's `grade`, glass where the water is, masonry where it runs into the bed or the bank, the bed built up under it where it runs above it, and an open cut where it comes up on a dry shore. Rivers and narrow water are always bridged. `0` bridges everything; `1` tunnels every crossing that qualifies. `0`–`1`. |
| `smoothing` | `6` | From 8.0, in worlds made with it. How far (blocks) the deck may leave the ground to run straight. The road is the tightest line that stays that near the ground: it holds one slope across a rolling plain and bends only where the ground makes it, where before it rose and fell with every hill (a rolling average). Bigger is straighter with deeper cuts and higher banks; where the ground is steeper than `grade` the road runs halfway between, part cut and part bank. `0` is the rolling average. `0`–`16`. |
| `dual` | `3` | From 8.0, in worlds made with it. A highway between two cities that are both at least this many districts across is a **dual carriageway**: two roads of two lanes with a median and a barrier between them, 15 blocks wide. It narrows to `width` where it meets each city's street. `0` for none, and no motorways either: every highway is `width` wide, as before 7.10. |
| `motorway` | `4` | As `dual`, for a **motorway**: three lanes each way, 21 blocks wide. `0` for none. |
| `prune` | `true` | From 8.0, in worlds made with it. Where three cities are each linked to the other two, the longest of the three roads is not built: the other two already join its ends, and the third was the long way round drawn straight. No city loses its way to another. `false` builds every road. |
| `merge` | `true` | From 8.0, in worlds made with 8.0 or later. A highway that comes within 24 blocks of a wider road going to the same city turns in and ends at a junction with it, and the wider road carries it into the city; `false`: every road runs to a gate of its own. |
| `tunnel` | `12` | How far the ground must stand above the road for a tunnel; less is a cut with sloped sides. `8`–`128`. |
| `speedLimit` | `0` | The limit signed where a city's street becomes the highway (with a road mod's signs: Macaw's Roads, City Kit), beside the town's board. `10`–`120`, in tens. `0` is 70, or 65 on City Kit's American signs. |
| `reach` | `3` | How many cells (each `spacing` blocks) a highway may run past empty ones to the next city. A city takes the next cell's city when there is one, otherwise the nearest that way up to this many cells off whose straight line passes no other city. `1` joins next-door cities only. `1`–`6`. **Highway reach** in Customize (from 7.3), beside Highways; picking Terrarium Expanded's Earth as the terrain sets it to 1. |
| `surface` | `minecraft:cobbled_deepslate` | The deck's block where no road mod gives the street one: a block that has a slab, so the half-block climbs match it (`minecraft:polished_deepslate`, `minecraft:smooth_stone`, `minecraft:deepslate_tiles` all do). The city's street keeps its own surface, so the deck changes where the highway begins. With Macaw's Roads the deck is its asphalt whatever this says; a pack's `street/surface` palette also wins. From 8.0, in a world that lays road kinds, a road kind for the `highway` tier that names a `surface` (every block of it with a slab) wins over this where it fits the land the road crosses (see *Kinds of road* in Building Palettes); CityWorld's own kinds name none. A name that is not a block falls back to the street's surface. |

`railways` is a group of its own (from 8.0, a first version; vanilla land, in worlds made with 8.0 or later, and
only where highways are on):

```json
"cities": { "railways": { "enabled": true, "poweredEvery": 24, "levelCrossings": true, "doubleTrack": 3 } }
```

| Setting | Default | What it does |
|---|---|---|
| `enabled` | by the world's age | **Mainline railways** in Customize (On / Off; the same row turns `roads.kinds.railways.enabled`). Left out: on in a world made with 8.2 or later, off in an older one. A railway beside each highway that is built, from a station outside one city to a station outside the next: vanilla rails on gravel, powered rails, cuttings, embankments, viaducts and tunnels, a buffer stop and a name board at each end. No trains. Planning a line reads the land along it, so a world with railways on takes longer to start and to reach a new city. |
| `poweredEvery` | `24` | The most rails from one powered rail to the next on level track (there is one on every climb too). `8`–`96`. |
| `levelCrossings` | `true` | Whether a line may cross a single-carriageway highway on the level where the two are about one height. Off, it goes over or under every road. A dual carriageway or a motorway is never crossed on the level. |
| `doubleTrack` | `3` | A main line has two tracks, one each way, four blocks apart, and a platform on each side at its stations: a line with a city this many districts across or more at either end, which is most lines. A lesser line, between two small towns, has one track. `0` for single track everywhere, `1` for two tracks everywhere. |
| `stations` | `true` | Stations are built by kind: a halt, a town station, a city terminus, desert and badlands ones, and any a datapack adds (`data/<namespace>/cityworld/station/`, see "Station kinds" in the palettes page). `false`: every station is the plain platform with a slab roof and a sign. Not in the Customize screen. |
| `crossings.roadBridges` | `true` | Whether a railway may pass under a highway that is on the ground, the road carried over the line on a bridge. Off, a line goes over such a road on a viaduct or crosses it on the level. |
| `crossings.overEachOther` | `true` | Whether a railway may cross another railway, over it on a viaduct or under it in a covered way. Off, a line whose every route would cross another line is not built. |
| `crossings.clearance` | `8` | Blocks from a line's bed up to a road deck or another line's bed over it, and from a road's deck up to the bed of a line over it (8 to 12). |
| `crossings.apart` | `24` | The least distance in blocks between the tracks of two lines that do not cross (16 to 96). |
| `crossings.detour` | `200` | How much awkward ground a line will take to be spared one crossing. Low, lines cross roads freely; high (1500 was the old behaviour), they keep to their own side of every road. 0 to 5000. |
| `crossings.gates` | `true` | Whether a level crossing has its barriers, warning signs and stop lines. Off, only a lamp at each corner. |
| `stops` | `true` | **Mainline stops** in Customize (Mod support). With Improvement Minecarts installed (mod or datapack), each platform track of the railways (both lands') gets its stop: a gold block under a vanilla rail three in from the buffers where a track ends at the station (a train waits there, then goes back), a lapis block mid-platform where it runs on through, and a sign beside that rail, on the side away from its platform, whose first line is the station's name (the mod announces it). As `subways.stops` is for the metro. Only on vanilla track. From 8.2 a pack can name its own marker blocks (`#cityworld:fittings/rail_stop_marker`, `rail_terminus_marker`), and the stops are then marked without Improvement Minecarts. |
| `oddsOfTrain` | `0.5` (1 in 2) | **Mainline parked trains** in Customize (Mod support). With a train mod that has trains to stand on rails (Choo Choo; the entity tag `#cityworld:subway/locomotive`), the chance a station has a train waiting on a track that ends there, facing out, its carriages (`subways.trainCarriages`) behind it toward the buffers. For the stations a line runs on through: `roads.kinds.railways.throughTrains`, which the Customize row sets too. Only on vanilla track. |
| `track` | `"auto"` | **Mainline track** in Customize (Mod support, shown when a train mod's track is installed). **Minecraft 1.21.1 (NeoForge), and 1.20.1 (Forge and Fabric) in worlds made with 8.2 or later.** What the railways are laid in: the railways between cities apart, and the railways between towns on CityWorld's own land (`roads.kinds.railways`). `"auto"`: the track of an installed train mod that CityWorld can lay (Create first, then Minecraft Transit Railway), otherwise vanilla rails. `"vanilla"`: rails with powered rails, whatever is installed. `"create"`: Create's track (rails if Create is not installed). `"mtr"`: Minecraft Transit Railway's rails, with its stations and platforms (rails if it is not installed). A line keeps the track it was begun in, so changing mods later never leaves a line half one and half the other. |
| `mtr.lineSpeed` | `120` | On a line laid as Minecraft Transit Railway's rails: the speed limit of its straights, in km/h (20 to 300). |
| `mtr.bendSpeed` | `80` | The same for the rail of a 45-degree bend (20 to 300). A platform's rail is MTR's own platform rail, 80. |
| `trains.service` | `both` | **Mainline trains** in Customize (On: `both`, or the service the setting holds; Off: `none`; shown when a train mod's track is installed). The trains of a line in a train mod's track. `both`: the first track keeps a train for a player to drive, a main line's second track runs one to a timetable; `timetable`: every track runs one to a timetable; `drive`: every track keeps one to drive; `none`: no trains, the track only. Vanilla rails have none. |
| `trains.siding` | `40` | Minecraft Transit Railway: the length in blocks of the siding each track's train is kept in, on the line's own track a little past one station's platform (16 to 120). The train must fit it. |
| `mtr.cars` | `["class_802_gwr_mini_cab_1", "class_802_gwr_mini_cab_2"]` | Minecraft Transit Railway: the siding's train, car by car, by MTR's own names (the dashboard's list of trains; a cab facing forwards first, one facing back last). A name MTR does not know is left out, with a warning in the log. |
| `mtr.trainsPerHour` | `8` | Minecraft Transit Railway: departures an MTR hour (50 seconds) on a timetable track. With one train to a track, a departure while the train is still out is missed, so anything over one keeps it running (1 to 60). |
| `mtr.driveSpeed` | `120` | Minecraft Transit Railway: the fastest a player may drive a train, km/h (20 to 300). |
| `mtr.takeOver` | `10` | Minecraft Transit Railway: seconds after its driver leaves it before a driven train carries on by itself (1 to 600). |
| `create.carriages` | `2` | Create: carriages of a line's train, each seven blocks on two bogeys, two blocks apart (1 to 4). The platform needs room for them past the station's mark. |
| `create.dwell` | `20` | Create: seconds a timetable train waits at each station (1 to 600). |

> **Driving a train: Minecraft Transit Railway.**
>
> 1. Get a **Creative Driver Key** (`/give @s mtr:creative_driver_key`). It drives any train and lets you board one with
>    its doors shut. (The Basic and Advanced keys from a Driver Key Dispenser are bound to one depot; the creative key
>    is the simple one.)
> 2. Find the driver's train: walk out of a station along the track of **platform 1** (MTR's platform name), away
>    from the buffers. The train stands on the line within about a hundred blocks of the
>    platform's end, in its siding. Its siding is named "<A> to <B> (driver)" on MTR's dashboard.
> 3. Hold the key and walk into the train.
> 4. **Up arrow** = more power (press again for more; up to full), **Down arrow** = brake (press again to brake harder;
>    held down to stop), **Left arrow** = open or shut the doors. The train leaves its siding as soon as it has power,
>    runs to the first platform, and from there anywhere along its track, at most `mtr.driveSpeed` km/h. It stops at
>    platforms by itself if you leave the brake to it.
> 5. Get off and it carries on by itself `mtr.takeOver` seconds later: on along its route and back into its siding.
>
> The other track's train (on a main line) runs by itself; ride it from a platform when its doors open.
>
> **Driving a train: Create.**
>
> 1. Go to a station of the line: once its chunks are loaded the train is built on the platform of each track
>    (at the station Create calls "<Town> Station"). Between cities ("Cities apart") that is the line's first station;
>    on CityWorld's own land the first station of a run of track from its buffers (the log says where:
>    "Create's train of the railway ... built", and `survey:rails` / `survey:country` print "Create train: ... the
>    station at x, y, z" while one waits).
> 2. The train with **red seats** is the one to drive (named "<A> to <B> (to drive)", or "<Town> (to drive)"); the one
>    with **blue seats** and a blaze burner at each end runs to a timetable by itself (ride it: sit on a seat while it
>    waits at a platform).
> 3. On the driver's train, sit on the red seat right behind a **controls** block (either end), right-click the controls
>    to take control ("Now controlling"), then the movement keys: **W** to go, **S** to slow and stop, **A**/**D** to
>    steer at a junction; the mouse wheel sets the top speed; hold **Space** near a station to draw up at it (Create's
>    own guide, "Controlling Trains"). Right-click the controls again, or sneak, to let go.
> 4. Create's own station tools work on both: a schedule can be put on the driver's train, or taken off the other.

> **With Create.** Stations have a Create station block on each platform, named "<city> Station". To run a train of your own (with `trains.service` `none`, or beside CityWorld's):
> stand on the platform, put the station into assembly mode, build the train on the track beside the platform
> (the marked track block is three in from the buffer, and the train is built away from the buffer), and give it
> controls facing both ways: the line is a shuttle between two buffers, with no loop to turn on. On a main line
> each of the two tracks is its own line with its own pair of stations. `subways.smoothBends` and
> `cities.railways.poweredEvery` have nothing to do on a line laid in Create's track.

> **With Minecraft Transit Railway, a train of your own** (with `trains.service` `none`, or beside CityWorld's). The rails, the stations and the platforms are in MTR's dashboard from the
> moment the first chunk of a line is seen. To run a train you do what any MTR line needs:
> 1. Lay a siding for the train to live in: two rail nodes joined with MTR's siding rail connector, long enough
>    for the train, and joined to the line by at least one ordinary MTR rail (take away the iron block at a line's
>    end and carry on from its last node: an ordinary rail first, then the siding. A siding joined straight on to
>    the platform's own end is refused by MTR: "path not found").
> 2. In the dashboard make a depot whose area covers the siding, choose the train in the siding, and set the
>    siding to ONE train: a track is used both ways, so two trains on it would meet head on.
> 3. Make a route and add the two platforms of the track (platform 1 at one city, platform 1 at the other; a main
>    line's second track has platform 2 at each), and give the route to the depot.
> 4. In the depot, refresh the path and set how often trains leave.
> A platform is 39 blocks long: one long carriage or a few short ones.
> Each track of a main line is a line of its own: the two do not join, and a train on one shuttles between that
> track's two platforms, turning back in each. Trains run on MTR's own data, not on loaded chunks, so a train can
> be sent to a city nobody has visited.
> The stations' names, the platforms' numbers and everything else can be changed in the dashboard afterwards:
> CityWorld gives a line to MTR once and does not put back what you change.
> `cities.railways.poweredEvery` and `subways.smoothBends` have nothing to do on a line laid as MTR's rails.
> A line that was begun in minecart rails before MTR was added stays in minecart rails to its far end.

> **The metro in Minecraft Transit Railway's track.** Every station is in MTR's dashboard as soon as a line into
> it is seen (a line is given to MTR once, the first time one of its chunks is made). To run a tube train, as on
> any MTR line: a siding joined to the line by an ordinary rail (at a terminus, take away the iron block at the
> end of the hall and carry on into the rock from the last node), a depot over the siding with ONE train (each
> track is used both ways by a shuttle), a route of two platforms on the same track (platform 1 at one station
> and platform 1 at the next, or 3 and 3 on the north-south level), then refresh the depot's path. The platforms
> are one to three chunks long: a London Underground car is 19 to 21 blocks, so a long train overhangs a short
> platform. The bends are tight (about 9 and 6 blocks round): a long car's body cuts the corner of the tunnel
> there.
> **With Create.** Each hall has a Create station block on each track, a third of the way along the hall for
> one line into it and two thirds for the other; build a train beside it as on a main line.
> The metro's lines meet only at an interchange's loop; MTR's path finder and Create's navigation follow a train
> from line to line through the halls they share on one level.

`oceans` is a group of its own:

```json
"cities": { "oceans": { "enabled": true, "size": 6000, "rarity": 0.5, "depth": 30, "shelf": 0.1 } }
```

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true`* | Now and then the land runs down into a wide, deep ocean, with vanilla's ocean biomes (deep, cold, frozen, lukewarm, warm), and the structures that live there: ocean monuments, ocean ruins, shipwrecks and buried treasure, and any mod's that ask for ocean biomes (Cataclysm's Sunken City and Acropolis, Battle Towers' ocean tower). Cities keep off it. In the ruined Nether twin it is a lava sea. *On for a world made with 7.0 or later (the world's generator carries `"made_with": 7`); **a world made before 7.0 never has them**, whatever this says, so explored land never meets an ocean cut off at its edge. Modern, Apocalypse, Classic and Sparse, with seas on; Destroyed (decayed nature) and the styles that are their own terrain ignore it, and vanilla land has vanilla's oceans. |
| `size` | `6000` | How broad the ocean pattern is, in blocks: larger means fewer, bigger oceans. `1024`–`32768`. |
| `rarity` | `0.5` | How much of the land stays land: higher is rarer. **Ocean share** in Customize: `0.62` about 2%, `0.56` about 4%, `0.5` about 6%, `0.44` about 9%, `0.38` about 13% (measured over 80 km on three seeds; it varies by seed). At the default an ocean is about 1–5 km across. `0`–`0.95`. |
| `depth` | `30` | How far below sea level the ocean floor lies (vanilla's deep oceans are about this deep). `8`–`56`. |
| `shelf` | `0.1` | How wide the slope from the shore to the deep is, as a share of the pattern: larger is a gentler, wider shelf. `0.01`–`0.5`. |
| `rigs` | `0.0625` | The share of the deep-water sites inside these oceans that get an oil rig (a site comes up in about one platmap in two). `1` puts a rig on every one; `0` none. The old, patchy deep sea outside them keeps every rig. `0`–`1`. |
| `seas` | `1.0` | From 7.4. How much of the ordinary seas and lakes of CityWorld's own land is kept: `1` is all of it. Lower raises the sea bed, so the shallows fill in to flat, buildable land and only the deeper water stays: narrower seas and more city, with water left for bridges to cross. Measured on one seed over 8 km, the ordinary seas cover about 15% of the land at `1`, 9% at `0.9`, 5% at `0.8`, 2% at `0.7` and under 1% from `0.6` down (`-Dcityworld.probe=survey:seas` prints the run for your seed). Nothing to do with the deep oceans above, which keep their own share. A new world's setting: changed under a world already played, the coast steps at the chunks already made. |

> Every city in a vanilla world is worked out from the seed and these numbers, so **change them only before
> the world is made**: changed under an existing world, cities move or change level under chunks already built.

### `spawns` — who turns up, and how often (odds `0.0`–`1.0`)

| Setting | Default | What it does |
|---|---|---|
| `spawnBeings` | `0.5` | **Beings** in Customize: the chance that each resident who is tried for turns up (a villager; a hostile mob on a Baddies roll). How many are tried for is `residents`, below. Before 7.4 a street's residents were almost never placed whatever this said (the roll asked for a spot that was solid and empty at once), so even `1.0` left a city empty. |
| `residents.streets` | `0.25` | From 7.4, **People on streets** in Customize: tries on each city road chunk, each then rolling `spawnBeings`. `0.25` is one try on a chunk in four; `2` is two on every chunk; up to 16. Customize steps: None 0, Few 0.25, Some 0.5, Many 1, Busy 2, Crowded 4. **Busy and Crowded are heavy:** every villager thinks all the time, and a few hundred in view can be more than the game keeps up with (Customize writes those rungs in a warning colour). |
| `residents.floors` | `0.0156` (1/64) | From 7.4, **People indoors** in Customize: tries on each floor of each chunk of an occupied building (offices, flats, shops, libraries, civic buildings, works, building kinds), each at a clear cell inside the walls and each rolling `spawnBeings`. Before 7.4 a tower had nobody in it. Customize steps: None 0, Few 1/64, Some 1/16, Many 1/4, Busy 1/2, Crowded 1 (one on every floor of every chunk: villagers cost the game time, and a district of towers is a great many floors). |
| `residents.places` | `0.5` | From 7.4: the chance that a workplace's one standing spot is tried at all (a factory floor, a storage yard, a subway hall, a mall unit). Datapack only. |
| `spawnBaddies` | `0.0476` | Hostile mobs at the surface. Raise for a rougher world. |
| `spawnAnimals` | `0.667` | Farm/wild animals. |
| `spawnVagrants` | `0.2` | **Wanderers** in Customize: strays out of town, on wild land and dirt roads. Hostile on a Baddies roll, or always in a ruined world. (The key keeps its old name.) |
| `nameVillagers` | `true` | Give villagers generated names (see `naming`). |
| `showVillagersNames` | `true` | Show those names as floating nametags. |
| `wildAnimals` | `true` | **Wild animals**: vanilla's herds for each biome as the wild land is made (sheep on the plains, wolves in the woods, any animals a biome mod adds), the way a vanilla world gets them. Overworld only. |
| `cityAnimals` | `false` | **Animals in cities**: the same herds in a city's open ground, never on a roof. Vanilla's animals need grass, so in practice they come to parks and gardens. |

### `treasures` — chests and spawners

| Setting | Default | What it does |
|---|---|---|
| `treasuresInMines` / `spawnersInMines` | `true` | Loot chests / mob spawners in mines. |
| `treasuresInBunkers` / `spawnersInBunkers` | `true` | Loot chests / mob spawners in bunkers. |
| `treasuresInSewers` / `spawnersInSewers` | `true` | Loot chests / mob spawners in sewers. |
| `treasuresInBuildings` | `true` | Loot chests in buildings. |
| `oddsOfTreasureInMines/Bunkers/Sewers/Buildings` | `0.5` | Chance a given spot gets a chest. |
| `oddsOfAlcoveInMines` | `0.5` | Chance a mine tunnel opens into a side alcove. |
| `oddsOfFinds` | `0.077` (1 in 13) | **Finds in drawers**: the chance an everyday container (a building's closet or furniture, a nightstand, a kitchen store) in a Modern or Apocalypse world also holds something worth having: an emerald, a diamond, an enchanted book. `0` for none, `1` for every one. See [Loot Tables](Loot-Tables). |
| `interiors.clutter` | `1` | **Clutter** (7.4): the share of the places the second furnishing pass would dress (a room on bare floor, a seat with its side table, a lamp, a plant) that it does dress. `1` as ever, `0` none: the rooms of the building's own plan, the stairs and the doors are untouched. Decided by place, so lowering it takes things away and moves nothing. |
| `interiors.pets` | `0.125` (1 in 8) | **Pets** (7.4): the chance a home (a house, a floor of flats) has a pet from `#cityworld:decor/pet`, which is empty unless a mod fills it (Yuushya Townscape's cats and fish tanks). |
| `interiors.roomFiles` | `true` | **Room files** (7.4): whether rooms laid out by `cityworld:room` files are offered beside CityWorld's own. See [Rooms as data](Building-Palettes#rooms-as-data-rooms-from-74). |
| `interiors.flats.planned` | `true` | **Planned flats** (8.2, in worlds made with it): each floor of an apartment block above its lobby is planned: a hall from the stairs, flats with one front door each, rooms that open only into their own flat. No block of flats has an atrium then. `false`: such a floor is laid on the grid of rooms every other building has. |
| `interiors.flats.flatSize` | `90` | The floor area, in blocks, above which a flat is cut into two flats (30 to 250). Smaller: more, smaller flats. |
| `interiors.flats.roomSize` | `26` | About the floor one room of a flat has (9 to 80): a flat has its floor over this many rooms, five at most, and a flat of one room is a studio. |
| `interiors.flats.studios` | `true` | **Studio floors**: a floor too small for flats off a hall (a block one chunk across, a stepped tower's narrow upper storeys, a block of one storey with stairs in its middle) is one open studio with a lobby at the stairs and a bathroom, and the block's stairs turn back on a landing so that they are entered and left at one end. `false`: such floors keep the grid of rooms. |
| `interiors.flats.lobbies` | `true` | **Lobby floor**: an apartment block's ground floor is one open lobby (a block of one storey has flats there instead), the stairs standing in it, with a clear way from each street door to the stairs: a mat inside each door, one reception desk a block, letter boxes on a wall near a door (`#cityworld:furniture/mailbox`, see [Palettes](Palettes)), and sofas to wait on. `false`: it keeps the grid of lounges. |
| `interiors.flats.bathroomFrom` | `20` | The floor, in blocks, from which a flat has a bathroom (0 to 256): a flat of three rooms or more has one of its rooms for it, a smaller one a small bathroom set in it, with a toilet and a shower at least. Raise it to 256 and only flats of three rooms or more have one. |
| `interiors.flats.storage.floors` | `1` | **Storage floors** (8.2, in worlds made with it): the share of an apartment block's storeys too small to live on that are storage. The rest keep what they had. |
| `interiors.flats.storage.studioSize` | `30` | A storey standing alone whose one room would have less floor than this, in blocks, counts as too small (0 to 256). |
| `interiors.flats.storage.fill` | `0.8` | How much of the wall is filled with boxes and racks, there and in the store rooms off a hall. |
| `interiors.flats.storage.loot` | `0.2` | The share of those boxes and shelves that hold the storage shed's loot. |
| `interiors.flats.storage.caretaker` | `1` | The chance that a building's lowest storage floor has a caretaker's corner. |
| `interiors.flats.storage.boiler` | `1` | The chance that its top floor, when that is storage, has the boiler. |
| `interiors.bathrooms.fitted` | `true` | **Bathrooms by size** (8.2, in worlds made with it), in flats and houses. `false`: as before 8.2. |
| `interiors.bathrooms.bath` | `12` | The floor, in blocks, from which a bathroom has a bath in place of a shower. |
| `interiors.bathrooms.both` | `20` | The floor from which it has both. |
| `interiors.bathrooms.cabinet` | `0.85` | The chance of a cabinet on the wall over the basin. |
| `interiors.bathrooms.towelRack` | `0.85` | The chance of a towel rack. |
| `interiors.bathrooms.frosted` | `true` | The windows of a bathroom, and of an office's washroom, are of frosted glass: a pack's (`#cityworld:fittings/frosted_glass`, `frosted_glass_pane`), else white stained glass. |
| `interiors.bathrooms.laundry` | `0.5` | The chance of a washing machine in a flat's bathroom that has a bath, where the kitchen is too small for one and a pack has one. |
| `interiors.kitchens.fitted` | `true` | **Fitted kitchens** (8.2, in worlds made with it), in flats and houses. `false`: as before 8.2. |
| `interiors.kitchens.hood` | `0.6` | The chance of a hood over the cooker. |
| `interiors.kitchens.wallUnits` | `0.6` | The share of the run with a wall unit over it. |
| `interiors.kitchens.shelves` | `0.5` | The share of the rest with a shelf. |
| `interiors.kitchens.racks` | `0.25` | The chance, for each block of worktop, of a spice or knife rack behind it. |
| `interiors.kitchens.clutter` | `0.35` | The chance, for each bare block of worktop, of a small appliance or a jar. Never on the sink or the cooker. |
| `interiors.kitchens.laundry` | `20` | The floor from which a kitchen has a washing machine and a dryer. |
| `interiors.kitchens.corner` | `24` | The floor from which the run turns onto a second wall. |
| `interiors.kitchens.shared` | `5` | The longest run in a room that is lived in too (2 to 14). |
| `interiors.vacant.bare` | `true` | **Buildings to let** (8.2, in worlds made with it): their floors are open and all but bare, with the heaps of somebody's move here and there. `false`: columns, walls and the odds and ends of any floor, as before 8.2. |
| `interiors.vacant.busy` | `0.5` | The share of floors with anything on them, for each chunk of the building (half as many again on the ground floor). |
| `interiors.vacant.heaps` | `3` | The most heaps of boxes or furniture on one floor of a chunk (0 to 8). |
| `interiors.vacant.decorators` | `0.2` | The chance that one of them is the decorators': a scaffold on dust sheets by a wall. |
| `interiors.vacant.loot` | `0.1` | The share of the boxes that hold the storage shed's loot; the other containers hold what the building's do. |
| `interiors.offices.planned` | `true` | **Planned offices** (8.2, in worlds made with it): each floor of an office building is planned: cubicles or free desks, private offices along the walls, meeting rooms, an executive floor at the top. `false`: the grid of rooms every other building has. |
| `interiors.offices.cubicles` | `0.5` | The share of floors with partitions between the desks; the rest have free desks. A building of cubicles has them on every floor, except at `0`. |
| `interiors.offices.privateShare` | `0.15` | The share of a floor in private offices at the bottom of a building. |
| `interiors.offices.topPrivateShare` | `0.4` | The same at the top; it rises evenly between the two. |
| `interiors.offices.executiveFrom` | `5` | How many floors a building needs before its top one is the executive floor (`0`: never). |
| `interiors.offices.meetingRooms` | `0.6` | About how many meeting rooms each chunk of a floor has (0 to 3). |
| `interiors.offices.teaCorners` | `0.35` | The share of a floor's chunks with a tea corner. |
| `interiors.offices.aisle` | `1` | The floor left behind a row of chairs, in blocks (1 to 3). |
| `interiors.offices.lobbies` | `true` | The ground floor is a lobby where it has a street door. |
| `interiors.offices.cabinetLoot` | `0.12` | Where no pack has a cabinet: the share of cabinets that are barrels with something in them; the rest are bookshelves. |
| `interiors.offices.stalls` | `3` | The most toilet cubicles in a floor's washroom (0 to 5; `0`: no washroom). Each floor of an office building has one, for everyone, as big as the floor has room for. |
| `interiors.offices.filingCabinets` | `1.0` | About how many runs of filing cabinets each chunk of a floor has, two or three side by side against a wall (0 to 5). |
| `interiors.offices.stackedCabinets` | `0.5` | The share of those that stand two high, where a pack has filing cabinets. |
| `interiors.offices.phones` | `0.5` | The share of desk tops beside a worker's own with a telephone, where a pack has one; above `0`, a meeting table has a conference phone too. |
| `interiors.civic.planned` | `true` | **Planned public buildings** (8.2, in worlds made with it): city halls, courthouses, schools and libraries, and the floors of police and fire stations. `false`: the grid of small rooms they had before. |
| `interiors.civic.largeRooms` | `2` | The most classrooms or courtrooms each chunk of a floor has (0 to 4). |
| `interiors.civic.stackAisle` | `2` | The walk between two rows of a library's shelves, in blocks (1 to 4). |
| `interiors.civic.reading` | `0.4` | The share of a library's floor with tables to read at; the rest is shelves. |
| `interiors.civic.stalls` | `3` | The most toilet cubicles in a floor's washroom (0 to 5; `0`: no washroom). |
| `interiors.civic.cellLevers` | `true` | A lever outside each police cell that has an iron door. `false`: none, and the door opens only to redstone of your own. |
| `interiors.warehouses.planned` | `true` | **Planned warehouses** (8.2, in worlds made with it): rows of racks, a loading bay inside the street doors, an office. `false`: the boxes and chests of before. |
| `interiors.warehouses.aisle` | `2` | The walk between two rows of racks, in blocks (1 to 4). |
| `interiors.warehouses.rackHeight` | `5` | The most blocks a rack is high (1 to 12); a floor's own height limits it. |
| `interiors.warehouses.filled` | `0.75` | The share of the places on the racks with goods on them. |
| `interiors.warehouses.containers` | `14` | The most chests and barrels with something in them in each chunk of a floor (0 to 256). The other goods are only to look at. |
| `interiors.factories.planned` | `true` | **Planned factories** (8.2, in worlds made with it): offices and a control room at one end, a store at the other, halls between them. `false`: the piles and shapes of before. |
| `interiors.factories.lines` | `0.45` | The share of the halls with belts and machines (0 to 1). |
| `interiors.factories.vats` | `0.25` | The share with vats, tanks and pits. |
| `interiors.factories.smokestacks` | `0.15` | The share with chimneys. What these three leave are stores. |
| `interiors.factories.chemicals` | `0.6` | How often a vat, a yard's tank or a silo holds one of a pack's coloured chemicals (`#cityworld:build/chemical_fluids`), where there are any. |
| `interiors.factories.sightGlass` | `true` | Strips of glass in the walls of tanks and silos, to see what is in them. |
| `interiors.shops.planned` | `true` | **Planned shops** (8.2, in worlds made with it): a checkout near the door, then rows of goods by trade, with a stock room in bigger shops. `false`: the scatter of racks and registers. |
| `interiors.shops.partyWalls` | `true` | A wall with a two-block opening between one shop and the next. `false`: one open floor of several trades. |
| `interiors.shops.tillEvery` | `90` | One till for this much floor, three at most (20 to 1000). |
| `interiors.shops.aisle` | `2` | The walk between two rows, in blocks (1 to 3). |
| `interiors.shops.stockRoomFrom` | `110` | The floor a shop has before it keeps a stock room (`0`: never). |
| `interiors.shops.stock` | `2` | Barrels of the trade's stock in a shop. |
| `interiors.shops.upperStock` | `0.25` | About how many barrels each chunk of an upper floor has. |
| `interiors.shops.stocked` | `0.5` | How full the vanilla shelves are, in items to be seen. |
| `interiors.shops.cornerShops` | `true` | A house that is a corner shop is all shop on its ground floor, planned as a store's is, with the home upstairs. `false`: a house with a shop's racks in it. Needs `planned`. |
| `interiors.shops.cornerOpen` | `0.6` | The share of corner shops with every dividing wall taken out; the others are two rooms with wide openings between them. |
| `interiors.shops.maxFloors` | `10` | The most storeys a building of shops has (`0`: as many as its district allows). |
| `interiors.shops.salesFloors` | `3` | How many of its floors sell, from the ground up. Over them are the offices the store is run from, and its storage. |
| `interiors.shops.upperStorage` | `0.35` | The share of those upper floors that are storage. |
| `interiors.shops.loadingBay` | `true` | A store of four chunks or more has a loading bay and storage in the corner furthest from its front, in place of one more shop. |
| `interiors.shops.chilled` | `0.4` | The share of a greengrocer's rows that are chillers and freezers, where a pack has them (`0`: no shop has any). A butcher's and a fishmonger's are chilled all through. |
| `interiors.schematics` | `true` | Furnish the schematic buildings whose sidecar has an `Interior:` line (8.2, in worlds made with it). `false`: they stay empty shells. |
| `interiors.lights.strips` | `0.8` | **Strip lights** (8.2, in worlds made with it; only where a pack has a strip light in `#cityworld:light/strip`): the share of the floors of offices, shops, works and government buildings lit by pairs of strips on the ceiling in place of hanging lights. |
| `interiors.lights.flickering` | `0.06` | Of those strips, the share that are the broken one (`#cityworld:light/strip_broken`); at least half in a world whose buildings decay. |
| `interiors.lights.subwayFlickering` | `0.04` | The same for the strips along a subway's walls, which stand where the end rods did (any world). In a ruined subway two in five are gone and two in five broken, whatever this says. |

These control CityWorld's dedicated loot chests (closets, storerooms and kitchenettes in buildings, and the
treasure chests underground). What any container holds, and how a modpack adds its own items, is on
**[Loot Tables](Loot-Tables)**.

### `world` — trees, ground cover, floating subsurface, ruralness

| Setting | Default | What it does |
|---|---|---|
| `treeStyle` | `"NORMAL"` | Tree family: `NORMAL`, `SPOOKY`, `CRYSTAL`. |
| `spawnTrees` | `0.5` | How densely trees grow. |
| `subSurfaceStyle` | `"LAND"` | What fills space under a FLOATING world's land: `NONE`, `LAND`, `CLOUD`, `LAVA`. Only the FLOATING style reads this. |
| `ruralnessLevel` | `0.0` | Skews the world more rural (more nature, fewer cities) — up toward `1.0`. A negative figure skews it urban: it is added to each district's share of wild ground before the district is chosen, so `-0.2` on the self-test seed gave three and a half times the highrise districts and half the wild ones (farms grow too: see `cities.districtMix`). |
| `maxBuildingFloors` | `20` | Tallest a building may rise, in floors (4 blocks each) above street level. 20 = the classic 1.8 look; the Modern and Apocalypse presets ship `40`. Sensible range 8–60. Also on the Customize screen. |
| `broadcastSpecialPlaces` | `false` | Announce landmarks in chat as they generate ("Vault 42 generated near 1520, -340"), to the players in the world it happened in. Off by default — chunks generate wherever anyone explores. The same events always go to the debug log regardless. Schematics join in only if their `.yml` also sets `BroadcastLocation: true`. |
| `announcedLandmarks` | the rares | Which landmark kinds may chat-announce (with the toggle above on). Default `["airship","saucer","vault","zoo","biodome","hospital","schematic","mall"]`; a server can add `castle`, `oilplatform`, `radiotower`, `bunker`, `museum`, `mineentrance`, `campground`, `shack`, `balloon`, `fishpond`, `vaultroad`, `hospitaldept`, `subway` — or trim the list down. **With JourneyMap installed this list also decides which landmarks get a map waypoint**, and that happens whether or not chat announces are on. |

#### Modded biomes

| Setting | Default | What it does |
|---|---|---|
| `wildDecoration` | `BOTH` (`VANILLA` in the Modern and Apocalypse presets) | **Wild plants** in Customize: who decorates **wild (nature) land** in MODERN/APOCALYPSE. `BOTH` runs CityWorld's cover *and* vanilla's biome features — the default, and the densest. `CITYWORLD` skips vanilla's, leaving CityWorld's own cover alone. `VANILLA` skips CityWorld's entirely, so vanilla — **and any biome mod you have installed** — is the sole decorator; note that also drops CityWorld's cactus and its MODERN blue-ice peaks, which get vanilla's snow instead. City, road and structure land is always CityWorld's alone, whatever this is set to. |
| `climateWarmth` | `0.25` | Leans the temperature field warm. `0.0` is the raw field; higher values shift the average up without narrowing the range (0 stays 0, 1 stays 1), so you keep frozen peaks and deserts but see more warm ground between them. The default lifts the mean by about 14%, which is there because worlds read persistently cold. |
| `useModdedBiomes` | `true` | Let installed biome mods (Biomes O' Plenty and anything else built on **TerraBlender**) contribute biomes to the world. On by default, because installing a biome mod is itself the request — set it `false` to keep CityWorld's own biome selection. Does nothing at all if you have no such mod. Oceans, shores and peaks always stay CityWorld's, since those follow the terrain exactly. |
| `moddedBiomeShare` | `0.35` | How much contested ground a biome mod may own outright. A modded biome is normally picked only where it beats every vanilla biome in the climate lookup, and many mod biomes overlap CityWorld's climate on every axis yet never quite win — measured with Biomes O' Plenty, 25 of them. On this share of the map the lookup runs with vanilla's biomes removed, so those compete only with each other. The share is regional, not scattered, so a mod gets areas you can walk across. `0.0` means "only where they outright win"; `1.0` hands every contested column to the mod. Needs `useModdedBiomes`. |
| `packPreset` | `"minecraft:normal"` | The world preset CityWorld reads the pack's overworld from. **Vanilla land** (`cities.vanillaTerrain`) takes its terrain noise and biome source from it; **CityWorld's land** offers the foreign biomes it declares through `moddedBiomeShare`, exactly as TerraBlender's. Datapack biome mods — Terralith, Dreamwoods' Grand Terrain — rewrite `minecraft:normal` and write their biomes inline in it, nowhere else, so with this they just work; a pack that gives vanilla another preset names it here. Blank reads no preset (vanilla's registry entries, as before 6.11). **Terrain from** in Customize (from 7.3), under Land: it lists every installed world type with ordinary terrain (Default, Amplified, Large Biomes, a mod's own), and picking one that cannot feed CityWorld's own land switches Land to vanilla. |
| `moddedBiomeGrain` | `64` | The cell, in blocks, a mod's biome is decided for: the climate is read at the cell's centre (nudged by a low-frequency warp, so edges are not a grid) and the answer stands for the whole cell. Per column, a mod biome's narrow climate box wins for a few blocks at its edges — haunted forests a few blocks across, inside the city. `1` is every column for itself (the pre-6.11 look); larger values make bigger patches. |
| `look` | `""` | From 7.4. The world's own look, by name: its buildings read the block tags under `cityworld:palette/look/<name>/` before the biome theme's, the style's and the general palettes, and a spawn file that lists the name under `styles` applies to this world type only. So a mod's or pack's world type has a look of its own without changing Modern. See [Building Palettes](Building-Palettes#a-look-for-one-world-type-and-palettes-by-district-from-74). Datapack only. |
| `schematics` | `"all"` | From 7.4, while `includeSchematics` is on. `all`: CityWorld's bundled schematics and yours, among its generated buildings. `own`: yours only (the `config/cityworld/schematics` folder and any datapack's); the bundled ones are left out. `only`: yours and nothing else in the city: CityWorld builds none of its own buildings anywhere, and each district is filled from its family folder until no lot is left that a build fits. **Schematics** in Customize (Off / All / Mine only / Mine, nothing else). See [Custom Schematics](Custom-Schematics). |
| `biomeScale` | `1.5` | How large biome regions are, as a multiplier — it divides the frequency of the temperature, humidity, erosion and weirdness fields together, and widens the continentalness smoothing to match. `1.0` is the older, tighter default; `3.0` gives continent-sized regions. Scaling all the axes together changes how *big* regions are rather than which biome you get. |

### `radius` — where cities may appear (distances in chunks; 16 blocks each)

Leave these at their defaults for "cities everywhere" — the SPARSE style uses them to confine cities to
a region.

| Setting | Default | What it does |
|---|---|---|
| `centerPointOfChunkRadiusX/Z` | `0` | Centre the radius here. |
| `constructChunkRadius` | `1875000` (no limit) | Max distance for quarries/gravel constructs. |
| `roadChunkRadius` | `1875000` | Max distance for the road network. |
| `cityChunkRadius` | `1875000` | Max distance for cities/buildings/farms. |
| `buildOutsideRadius` | `false` | `true` = build the ring **outside** the radius instead of the disc inside it. |
| `minInbetweenChunkDistanceOfCities` | `0` | `>0` tiles cities on a grid this many chunks apart (SPARSE uses 100). |

### `naming` — your own villager, street and place names

Each list is empty by default (= keep the built-in hundreds). List your own to **replace** a list, or
add `"append": true` to **add** to it instead:

```json
{
  "naming": {
    "villagerGivenNames": ["Ada", "Bob", "Cleo"],
    "villagerSurnames": ["Vance", "Okafor"]
  }
}
```

| List | What it's for |
|---|---|
| `villagerGivenNames` / `villagerSurnames` | Villager names. |
| `streetTerms` | The direction and centre words, **by position**: the first entry is ignored, then North, Main, South, West, Central, East. Give all seven to change them; `append` has no effect on this list. |
| `streetPrefixes` | Optional street prefixes (`Old`, `New`, `Fort`, ...). |
| `streetStarts` / `streetEnds` | Invented street name syllables (`Elm` + `wood`, `Oak` + `ville`, ...). |
| `streetSuffixes` | Road types (`Street`, `Avenue`, `Boulevard`, ...). |
| `fossilPrefixes` / `fossilSuffixes` | Museum fossil names (`Tyranno` + `saurus`, ...). |
| `placeNames` | Whole place names (`Midtown`, `Soho`, `The Heights`, ...). Every city in a vanilla world has a name, and CityWorld's own land (one great city) is named district by district. These lists replace the built-in ones whatever `append` says. |
| `placeStarts` / `placeEnds` | Invented place names (`Ash` + `ford`, `River` + `side`). A district is as often a whole name as an invented one, a city of its own mostly invented. |
| `placeFormat` | `"{name}"` by default. `{name}` is a name from the lists, `{n}` a number from 1 to 99: `"City {n}"`, `"District {n}"`, `"New {name}"`. |
| `districtSize` | `4`: how many platmaps (of ten chunks) square a named district of CityWorld's own land is, so 640 blocks. |
| `language` | `""` by default. The language the world itself is **written in** (from 8.1): its street, place, people's and shop names and the words on its signs. `"zh_cn"`, `"es_es"`, `"fr_fr"`, `"de_de"`, `"pt_br"`, or any language a datapack adds (`data/<namespace>/cityworld/language/<language>.json`); `"en_us"` is English. Left empty, a new single-player world takes the game language of the player who makes it, where CityWorld has that language, and a server's world is English: a server that wants another sets it here. It is the row **Signs and names** on the Customize screen. The lists above still apply on top of a language's own. Chunks already made keep what was written on them. The screens and the chat are separate: they follow each player's own game language. See [Translating](https://github.com/Sablednah/CityWorld-ReForged/blob/master/TRANSLATING.md). |
| `professionNames` | Occupational surnames for employed shop/farm workers, as `"profession:Surname"` (e.g. `"fisherman:Angler"`). A worker becomes "*given name* *surname for its trade*". Profession ids: `farmer`, `fisherman`, `fletcher`, `cartographer`, `mason`, `armorer`, `weaponsmith`, `toolsmith`, `butcher`, `leatherworker`, `cleric`, `shepherd`, `librarian`. |

### `mobs` — your own creature lists (weighted by repetition)

Each list is empty by default (= keep the built-in bag). List entity ids to **replace** a bag, or add
`"append": true` to **add** to it. Repetition is weight — listing `minecraft:chicken` six times and
`minecraft:wolf` once means "mostly chickens". Unknown ids are logged and skipped, not guessed.

| List | What it's for |
|---|---|
| `goodies` | Friendly beings in populated spots: villagers. (Until 7.4 one in ten was a witch; she is a baddie now.) |
| `baddies` | Surface hostiles. |
| `animals` | Farm/wild animals. |
| `seaAnimals` | Fish and sea life. |
| `vagrants` | The Wanderers: strays out of town (see `spawnVagrants`). |
| `sewers` / `mine` / `bunker` | What lurks in each. |
| `waterPit` / `lavaPit` | What's dropped in water pits/cisterns, and lava pits. |

### `zones` — the world dealt into areas that are each drawn their own way (7.7)

| Setting | Default | What it does |
|---|---|---|
| `mix` | none | Which kinds of zone the world is dealt into, and in what shares: `{"standing": 1, "abandoned": 1, "ruined": 2}` (weights: half the areas are ruined here). CityWorld's own three are **standing** (as built, nothing overgrown, people at home), **abandoned** (as built but overgrown, nobody home; the animals stay) and **ruined** (decayed and overgrown, with what an Apocalypse brings: wrecked car parks, malls and subway, junk loot, no parked cars, cellar spawners). A datapack adds kinds of its own, named by their full id (`"yourpack:elves": 1`): see below. Left out: every installed zone that asks for a share (none, unless such a pack is installed). `{}`: no zones, whatever is installed. With no zones the world is what `includeDecayedBuildings`, `includeDecayedRoads` and `overgrowth` make it; inside a zone that has a state, those three are answered by the zone. Customize: **Zones**. |
| `size` | `4` | How far across an area is, in districts, 1 to 32 (a district is 160 blocks, so 4 is about 640 blocks). An area is whole districts: no building is half in one. Customize: **Zone size**. |
| `by` | `"auto"` | What a zone follows. `"area"`: patches of districts, whatever stands on them. `"city"`: on vanilla land (`cities.vanillaTerrain`) each city is one zone, whole, and the wild between cities is none. `"auto"`: by city on vanilla land, by area on CityWorld's own. Customize: **Zones follow**. |

For the CityWorld (Modern) and Apocalypse world types. In a Modern world a ruined area decays as an Apocalypse does
(`buildingIntensity` 0.5, `roadIntensity` 0.4, `oddsOfPristineRoad` 0.3, no burning rubble) unless you have set
those yourself. F3 names the zone you stand in.

**Zones of your own.** A kind of zone is one small file in a datapack,
`data/<namespace>/cityworld/zone/<name>.json`:

```json
{ "look": "fire_nation", "state": "standing", "weight": 1 }
```

`look` is the same name a world type's `world.look` carries: inside the zone every palette, block pool, building
kind, room, spawn, shop and wrap file made for that look is used, and outside it none of them is (PALETTES.md,
"Zones: a look by place"). `state` is `standing`, `abandoned` or `ruined`; leave it out and the place is as the
world's own settings make it. `weight` is the zone's share in any world whose settings name no `mix`, so a pack
that ships zones with weights themes new worlds as soon as it is installed; leave it out (0) and only a world
that names the zone in its `mix` has it. So four files with four looks make each city of a cities-apart world an
earth, fire, water or air city, and three make a continent of elf, dwarf and orc lands.

### `addons` — settings for add-on mods (7.5)

A world's settings carry a block for each add-on that asks for one, under the add-on's mod id:

```json
"addons": { "cityworld_terrarium": { "cities": "towns", "zoom": "10", "spawn": "london" } }
```

CityWorld keeps these for the add-on and does nothing else with them. An add-on can put its own rows on the
Customize screen (under its own heading), which write here; its page lists its keys. Today that is
**CityWorld: Terrarium**, for Terrarium Expanded's Earth:

| Key | Values | |
|---|---|---|
| `cities` | `towns` (default), `villages`, `cities`, `off` | which real-world places become cities |
| `zoom` | `8` to `12`, or `preset` | Terrarium's zoom: 611 m a block at the equator at 8, half that at each step up. Missing: the preset's own (8); the Customize screen starts a new world at 10 |
| `spawn` | `preset`, `london`, `new_york`, `tokyo`, `paris`, `berlin`, `moscow`, `cairo`, `cape_town`, `sydney`, `rio`, `san_francisco`, `mumbai`, `singapore` | where a new world's players arrive. Missing or `preset`: Terrarium's own point, by Lake Victoria |

Like the `cities` group, these decide where cities and land go, so **set them before the world is made**: a
world's zoom changed afterwards puts new land at a different scale beside the old.

---

*This page is the reference for every setting; the example pack in `config/cityworld/settings-example/`
holds the values, and its README points here.*
