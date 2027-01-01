<p align="center">
  <img src="branding/cityworld-banner.png" alt="CityWorld ReForged" width="600">
</p>

A **NeoForge** port — and, on Minecraft 1.20.1, a **Forge** build — of the classic
[CityWorld](https://www.spigotmc.org/resources/cityworld.2250/)
Bukkit plugin — a procedural world generator that fills the world with **cities, roads, buildings,
mines, sewers, farms and wild nature**, all seed-deterministic.

**[Download on CurseForge](https://www.curseforge.com/minecraft/mc-mods/cityworld-reforged)** ·
**[Documentation](https://sablecraft.co.uk/cityworld-reforged/)** ·
**[Wiki](https://github.com/Sablednah/CityWorld-ReForged/wiki)** ·
**[Report a bug](https://github.com/Sablednah/CityWorld-ReForged/issues)**

| | |
|---|---|
| **Minecraft** | 1.20.1, 1.21.1, 1.21.11, 26.1.2, 26.2, 26.3 |
| **Loader** | **Forge 47+** (1.20.1) · NeoForge 21.1.251+ / 21.11.42+ / 26.1.2.95+ / 26.2.0.59+ / 26.3.0.20+ |
| **Java** | 17 (1.20.1) · 21 (1.21.x) · 25 (26.x) |
| **Licence** | GPL-3.0-only |
| **Status** | ✅ Playable — full cities generate, inhabited and furnished, across 13 world styles |

Jars are named for the Minecraft version they target — `cityworld-7.1.0+mc26.2.jar` — and a given
seed generates the same city on every supported version.

Drop the jar in your `mods/` folder and pick **CityWorld** as the world type (or one of its styles),
and you get endless procedurally-generated cities: named streets, furnished buildings, roundabouts
with statues, civic districts, factories and warehouses, farms with animals, parks, and mountainous
wild between them — with mines and sewers below, loot in the chests, and villagers (with names) in
the streets. Rivers run to the sea and now and then to a deep ocean; a subway runs under the city and
malls and car parks stand at its edge; with a vehicle mod, real cars wait at the kerbs. **A Nether and an End
of its own:** a ruined 1:1 twin of your city in the Nether, and cities on the flat tops of vanilla's End islands.
**Or cities in a vanilla world**, joined by highways.

Battle-tested across 455 worlds and 7.6 million generated chunks — over 1,900 km² of procedurally
generated city, more ground than all of Greater London and two and a half New Yorks.

![Skyline](screengrabs/skyline.jpg)

## Screenshots

### Cityscape

![Street level](screengrabs/street-level.jpg)
*Named streets, sidewalks, and crosswalks.*

![Suburbs](screengrabs/suburbs.jpg)
*A quiet suburb road winding through the trees.*

![Bridge](screengrabs/bridge.jpg)
*A road bridge into the city — that crane means there's more still going up.*

![Tunnel](screengrabs/tunnel.jpg)
*Road tunnels carve straight through the mountains.*

![Furnished interior](screengrabs/inside.jpg)
*Furnished interiors, right down to the dining table.*

![Schematic building at night](screengrabs/schematics.jpg)
*One of the bundled catalog schematics, lit up after dark.*

### Dusk and night

![Highrise district in golden hour](screengrabs/cityworld-highrise-district-in-golden-hour.jpg)
*The highrise core at golden hour.*

![Lamp-lit boulevard](screengrabs/cityworld-lamp-lit-boulevard-at-dusk.jpg)
*Lane lines and lamp posts down a boulevard at dusk.*

![Shopping mall and car park](screengrabs/cityworld-shopping-mall-and-car-park-by-night.jpg)
*A mall and its car park, lit for the night, the water tower behind.*

![City lights across the lake](screengrabs/cityworld-city-lights-across-the-lake.jpg)
*The city from a lamp-lit bridge across the lake.*

![Street canyon](screengrabs/cityworld-street-canyon-from-above-by-night.jpg)
*Straight down a street between the towers.*

### Nature and underground

![Mountain through downtown](screengrabs/biomes.jpg)
*CityWorld's own terrain pushes right through downtown — a peak between the towers.*

![Castle on a snowy peak](screengrabs/peak.jpg)
*A castle keep crowns a snow-capped peak, radio towers and skyline below.*

![Lush cave pocket](screengrabs/lush-cave.jpg)
*A lush cave pocket underground — moss, glow-berry vines, spore blossoms, and an axolotl pool.*

![Basalt-lined lava pool](screengrabs/lava-pool.jpg)
*Basalt-lined lava pools instead of a flat lava sea.*

![Mine tunnel](screengrabs/mine-tunnel.jpg)
*Copper-age mine tunnels — rails, lanterns, and (if you're unlucky) a cave-spider nest.*

### Districts and set-pieces

![Zoo enclosure](screengrabs/zoo.jpg)
*A themed zoo enclosure in a park district — polar bears included.*

![Biodome](screengrabs/biodome.jpg)
*A glass biodome, one of the park district's catch-all attractions.*

![Oil platform at night](screengrabs/oil-platform.jpg)
*An oil platform at night, out past a flooded shoreline.*

### Apocalypse style

![Apocalypse district from above](screengrabs/apocalypse.jpg)
*APOCALYPSE from above — nature reclaiming a ruined park district.*

![Decayed high-rise](screengrabs/apocalypse-highrise.jpg)
*Decay up close — collapsed floors and vines climbing a ruined high-rise.*

![Ruined street](screengrabs/apocalypse-street.jpg)
*A ruined street, cracked crosswalk, buildings gone to moss.*

![Ruined skyline in daylight](screengrabs/apocalypse-ruins.jpg)
*The same ruin, in daylight.*

![Ruined plaza](screengrabs/apocalypse-plaza.jpg)
*A ruined plaza — a roundabout statue still standing in the distance.*

![Winchester Tavern](screengrabs/wait-for-it-to-blow-over.jpg)
*The Winchester Tavern — one of the classic catalog schematics, waiting for all of this to blow over.*

![Vault corridor](screengrabs/vault.jpg)
*APOCALYPSE hides something extra: a rare Fallout-style vault behind a blast door.*

## What generates

- **Terrain** faithful to the original — mountains, seas with beaches, caves — using CityWorld's own
  vendored noise, extended down to the modern `-64..319` world with deepslate strata. MODERN/APOCALYPSE
  add wandering, branching "noodle" cave tunnels (a toggle, off by default elsewhere), rare lush-biome
  cave patches (moss, glow-berry vines, dripleaf, pools with axolotls/frogs/tropical fish, surface
  azaleas), and basalt-lined lava pools instead of a flat lava sea.
- **Cities** — roads (with real street-name signs), sidewalks, roundabouts, bridges and tunnels;
  buildings from houses to highrises, furnished inside; municipal, industrial and farm districts.
- **Underground** — mine networks (with vertical lift shafts), wet sewers, bunkers, basements and
  cisterns, with loot chests and mob spawners. APOCALYPSE hides a rare Fallout-style vault complex —
  multiple furnished levels behind a blast door — off the road tunnels through big mountains, darker and
  better-looted the deeper you go.
- **Rivers, seas and oceans** — rivers rise in the hills and run to the sea over waterfalls, with finds
  behind them; quays, slips, harbours, beaches and lighthouses by district; and (7.0) rare deep oceans thirty
  blocks deep with vanilla's ocean biomes, monuments, shipwrecks and oil rigs.
- **Roads** — named streets, lane lines, crossings, signs on the driving side (Macaw's Roads and Streets),
  surface and multi-storey **car parks** (7.0), and with Immersive Vehicles, Ultimate Car Mod or DragN's Valiant Vehicles real cars at the
  kerbs and in the bays and pumps at the gas stations. Every town and district has a name.
- **Cities in a vanilla world** — pick *Land — Vanilla, cities apart* and the terrain is vanilla's with a CityWorld
  city every so often, joined (7.0) by highways that climb in half-block steps, tunnel through ridges and bridge
  rivers.
- **Cobblemon** (7.1; 1.21.1, and 1.20.1 in part: villagers for the nurse and gym leader, no district spawns) — Pokémon Centers on the streets, typed gyms with a leader to battle, Poké Marts;
  the city tells Cobblemon's spawner where it is, so urban species walk the streets and each district has its own;
  villages and Cobblemon's structures in the wild, apricorn trees in the orchards.
- **Subway** (MODERN/APOCALYPSE) — a station in every urban district and twin-track tunnels between
  stations near and far, on two levels with interchanges and powered track; a minecart runs the network.
  Bends are real curves (7.2), smoothed with Slash Rails; Railcraft Reborn makes it an electric line with charged
  station batteries and locomotives, Choo Choo parks trains, Improvement Minecarts gets its stops.
- **Palettes by biome** (7.3) — a datapack theme gives the buildings in a biome their own materials, and a
  schematic's `Biome:` line keeps it to the biomes it suits. The **Biome Palettes** add-on
  ([download](https://www.curseforge.com/projects/1826195)) is ten ready themes: sandstone desert cities, spruce
  taiga towns, mud-brick savanna.
- **Every structure, in the wild** (7.3) — a new world places every vanilla and mod structure set but mineshafts,
  all between the cities; Customize's **Terrain from** builds cities on Amplified, Large Biomes or a terrain mod's
  world (Terrarium Expanded's Earth).
- **Building kinds** (7.4) — fire stations, police stations, churches, synagogues, mosques and temples in new
  worlds, each one data file (`cityworld:building`); a pack adds its own the same way. Rooms are data too
  (`cityworld:room`), and a world type can have a **look** of its own: block swaps, palettes and pools by district,
  dressing for walls, alleys, pavements and roofs, what flies. The **CityWorld: Cyberpunk** mod is built on these.
- **Yuushya Townscape** (7.4; 1.20.1, 1.21.1, 26.1) — its furniture in every room, shops with tills and goods, block
  cars, roof kits, power lines down the suburbs' streets and traffic lights at the busy junctions.
- **People and places** (7.4) — residents on the streets and in the towers (Customize: People on streets, People
  indoors), boulevards, greenhouses, zen gardens, airships over the streets, statues from players' skins.
- **LootLinker** (7.2, add-on, [download](https://www.curseforge.com/minecraft/mc-mods/cityworld-lootlinker)) — vanilla's chest loot, and every loot mod's additions to it,
  in the city's chests.
- **Shopping malls** (MODERN/APOCALYPSE) — rare, sprawling, at the edge of town: an atrium in wings,
  escalators and lifts, dozens of named shops each with its own loot table, car parks out to the road.
- **Inhabitants** — villagers (named, employed at their shop's trade), vanilla's herds in the wild by biome,
  animals in the fields, fish in the seas, hostiles in the dark.
- **Loot** — every container has a table that fits the world: a Modern drawer holds paper and a clock, a ruin's
  scrap; one in thirteen holds something worth having. Every table ends in an `_extra` hook a pack can fill.
- **Set-pieces** — oil platforms, castles, radio towers, flying saucers, hot-air balloons, campgrounds,
  zoos and biodomes.
- **Furniture mods** — install Macaw's Furniture, MrCrayfish's Refurbished Furniture or any Fantasy's
  Furniture set and the interiors are built from them: kitchens, baths, double beds, wardrobes,
  stocked shelves, cluttered tables — every piece facing the right way, multi-block pieces placed
  whole. A Fantasy's set released after this version is recognised at startup. Without them, rooms
  keep a classic vanilla look; mod authors can join in with two data files (`PALETTES.md`).
- **Schematics** — a bundled catalog of classic buildings, plus any you drop in yourself.
- **Other realms** — a ruined-city Nether (the overworld's city at 1:1, burnt, in Nether biomes, with
  fortresses and bastions) and a CityWorld End (vanilla's islands and dragon, CityWorld's cities on the flat
  of the outer islands, pristine, with End blocks blended into the palette; biome mods' End biomes in the
  wild). Both default on; Customize → Realms switches either back to vanilla, and
  `config/cityworld-startup.toml` can lock them for a modpack.
- **Decay** — two ruined presets with independently tunable intensity, fire density and how much survives
  intact: **apocalypse** (buildings slowly decaying, nature reclaiming, no fires) and **destroyed**
  (heavier war-zone damage, fires on).

## World styles

Thirteen styles ship, each selectable as its own world type (`cityworld:<style>`) or via the
**Customize** button on the create-world screen:

`city`/**modern** (the default, full modern MC) · `classic` (the faithful 1.8-era look) · `apocalypse`
(modern gone to ruin) · `destroyed` (heavier war-zone damage) · `metro` (all city) · `nature` (all wild)
· `sparse` (cities far apart) · `flooded` · `sanddunes` · `snowdunes` · `floating` (houses/cities
hovering over low terrain) · `maze` · `astral` (alien).

## Configuring a world

CityWorld has well over a hundred settings (which features generate, spawn/treasure odds, terrain toggles,
city radius, oceans, highways, car parks, vehicles, and even the villager-name, place-name and mob lists).
Because they are **per-world**, they are delivered as a **datapack**:

- Every run writes a copy-and-edit example to **`config/cityworld/settings-example/`**: the three shipped
  entries (`modern.json`, `apocalypse.json`, `default.json`) with every setting spelled out, and a `README.txt`.
  Your file **replaces** the entry your world type reads, so copy the whole shipped file and change what you need.
- Copy the folder into `<world>/datapacks/` and start the world. Different worlds — and different dimensions —
  can differ.
- In single-player, the **Customize** screen edits everything visually (with named presets, a Structures page
  with every installed structure set, and a style switch), and **`/cityexport <name>`** bottles a world you like
  into a datapack you can drop on a server.

Every setting is on the wiki's [Configuring CityWorld](https://github.com/Sablednah/CityWorld-ReForged/wiki/Configuring-CityWorld)
page, and [Examples](https://github.com/Sablednah/CityWorld-ReForged/wiki/Examples) has one-thing-each recipes
for packs and mods.

Settings apply to **newly generated chunks** — existing chunks never regenerate, so start a fresh
world to see terrain-shaping changes.

## Biome mods

CityWorld replaces the biome source outright, so biome mods used to be invisible to it. It now reads
whatever any **TerraBlender**-based mod registered — Biomes O' Plenty and most of the modern biome
mods — and folds those biomes into its own map, on every version. Measured with BoP installed: **all 59 of its
overworld biomes appear, over about a third of the ground**, while CityWorld still names the rest. Datapack biome
mods (Terralith, Dreamwoods' Grand Terrain) and Lithostitched mods (Regions Unexplored) reach the land too; see
[`BIOMES.md`](BIOMES.md).

On by default (installing a biome mod is itself the request); `world.useModdedBiomes` turns it off and
`world.moddedBiomeShare` sets how much contested ground the mod may own. Costs nothing when no such
mod is present. Oceans, shores and peaks stay CityWorld's, since those follow the terrain exactly.

Block palettes, farm crops and farm flowers are **block tags**, so a mod's blocks, crops and flowers
appear in buildings and fields without any patch — see [`PALETTES.md`](PALETTES.md).

## Custom schematics

Drop your own building schematics into `config/cityworld/schematics/<Family>/` (legacy `.schematic`,
WorldEdit `.schem`, Litematica `.litematic`, or vanilla `.nbt`). Turn on `includeSchematics` and the
generator salts them into cities. Filenames may contain spaces. A `.yml` sidecar sets the odds, how deep it
sits, a title, and where its drive meets the road (`Driveway:`), so the city sites it facing a street. A
datapack can fit out any schematic (swap blocks, hang item frames) without replacing it. See
[`SCHEMATICS.md`](SCHEMATICS.md).

Every container in a pasted schematic gets a loot table. A datapack that ships
`data/cityworld/loot_table/chests/schematic/<name>.json` (the file's name, lowercased, spaces as
underscores: `Fire Station.schematic` → `fire_station.json`) owns that building's chests; a table that
also wants the generic building loot references `cityworld:chests/building` from a pool of its own. A
`Loot: <table id>` line in the `.yml` sidecar points the building at any table instead. With neither,
chests draw from `cityworld:chests/building`. The bundled Winchester ships an example.

## Commands

| Command | Who | What |
|---|---|---|
| `/cityinfo` | anyone | Reports the plan under you (context, lot, nature %); names the schematic underfoot. |
| `/cityworld` / `/cityworld leave` | op | Teleport into/out of the `cityworld:city` dimension. |
| `/cityschem <name>` / `/cityschem list` | op | Paste / list catalog schematics (tab-completes). |
| `/cityfind <name>` | op | Find the nearest matching schematic building (tab-completes). |
| `/cityfind street <name>` / `/cityfind river` | op | Find a street by name, or the nearest river. |
| `/citymap` | op | The JourneyMap city-plan overlay on a server. |
| `/cityfind lot <kind>` / `/cityfind lots` | op | Find the nearest lot of a kind, or list the kinds. Add `tp` to teleport. |
| `/cwlocate <biome>` | op | Find the nearest matching biome. Add `tp` to teleport. |
| `/cityexport [name]` | op | Export this world's settings as a datapack. |

`/cityinfo` is open to everyone and the rest default to operator level 2 — but each is a
**permission node**, so LuckPerms (or any NeoForge permissions manager) can hand out finding and
world-jumping without handing out schematic pasting. See [`NODES.md`](NODES.md).

## Building from source

Standard [ModDevGradle](https://github.com/neoforged/ModDevGradle) setup. The JDK depends on the line
you are building: **17** for 1.20.1, **21** for the 1.21.x lines, **25** for 26.x. Each Minecraft
version lives on its own branch (`mc1.20.1`, `mc1.21.1`, `mc26.1`, `mc26.2`, `mc26.3`; `master` is
1.21.11), and the 1.20.1 branch builds on MinecraftForge through ModDevGradle's `legacyforge` addon:

```bash
./gradlew build          # -> build/libs/cityworld-<version>.jar
./gradlew runClient      # dev client
./gradlew runServer      # dev dedicated server
./deploy.sh              # build + copy the jar into a NeoForge test instance
```

See **`CHANGELOG.md`** for what changed in each release, and **`PORTING.md`** for the full port
history, architecture notes, and the plan going forward.

## Licence and credits

CityWorld is licensed under the **GNU General Public License v3** — see [`LICENSE`](LICENSE).

- Original **CityWorld** Bukkit plugin by **DaddyChurchill**
  ([echurchill/CityWorld](https://github.com/echurchill/CityWorld)), released under GPL-3. The
  original author knows about this port and has approved it.
- This **NeoForge port** (and the 1.20.1 **Forge** build) by **Sablednah**, continuing under GPL-3 as
  a derivative work.
- CityWorld's terrain noise is vendored from Bukkit (GPL-3), which in turn derives it from Stefan
  Gustavson's public-domain simplex work — attribution preserved in `compat/noise`.

Because this is a derivative of GPL-3 code, the port and any redistribution must remain GPL-3.
