![CityWorld — reforged for NeoForge](https://media.forgecdn.net/attachments/description/1648913/description_c782ad1e-4ae0-4f12-a2b3-11b8862c5669.png)

# CityWorld — reforged for NeoForge, Forge and Fabric

**Drop into an endless, hand-crafted-feeling city** — procedurally generated, seed-deterministic, and
packed with detail: named streets, furnished buildings, roundabouts, factories, farms, mines, sewers,
and wild nature in between. This is a full **NeoForge port** (and, on Minecraft 1.20.1, a **Forge**
build), and from 7.7.1 a **Fabric** one on all six versions, of the classic Bukkit/Spigot plugin
[CityWorld](https://www.spigotmc.org/resources/cityworld.2250/), rebuilt from the ground up for modern
Minecraft — same generator brain, same GPL-3 license, now a world type you can pick from the create-world
screen.

Battle-tested across **455 worlds and 7.6 million generated chunks** — over **1,900 km²** of procedurally
generated city, more ground than all of Greater London and two and a half New Yorks.

![The highrise core at golden hour](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-highrise-district-in-golden-hour.jpg)

## Want more than vanilla blocks? Get City Kit

[![CityWorld: City Kit. Recommended for cities that go beyond vanilla blocks: stocked shops, furnished homes, working offices, trains to ride](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/branding/city-kit-banner.jpg)](https://www.curseforge.com/minecraft/mc-mods/cityworld-citykit)

CityWorld builds its cities from vanilla blocks, so a server can run it and anyone can join with no mods of their own.
If you're happy to add a mod to the game as well, we recommend **[CityWorld: City Kit](https://www.curseforge.com/minecraft/mc-mods/cityworld-citykit)**, our own set of blocks made for these cities.
CityWorld builds with them by itself:

- **Streets:** asphalt with road markings, kerbs, street lights, road signs, fire escapes, and potholes in the industrial districts.
- **Homes:** fitted kitchens and bathrooms, sofas, staircases with banisters, picket fences and mailboxes.
- **Shops and work:** stocked shelves, chillers, desks and computers, photocopiers, warehouse racking.
- **Getting about:** cars to drive, and metro and mainline trains that run by themselves and open their doors at stations.

City Kit needs CityWorld 8.2 or later, and has to be installed on the server and by every player. It is for every
Minecraft version and loader CityWorld is. Everything in it can be crafted. Start a new world to get all of it.
**→ [Get City Kit on CurseForge](https://www.curseforge.com/minecraft/mc-mods/cityworld-citykit)**

## Three ways in

**1. In the world you already have: `/cityworld`.** It takes you to a CityWorld city at the same X/Z, a dimension of
its own that is there whatever generates your main world, and `/cityworld leave` brings you back. It needs operator,
or the `cityworld.teleport` permission, so a server can hand it out.

**2. A new world.** On the create-world screen's **World** tab, set **World Type** to **CityWorld** (the Modern
city) or any of the other twelve styles below. **Customize** sets the rest: CityWorld's own land or vanilla's with
cities apart, the Nether and End, which structures generate, and every setting on its pages.

**3. A server.** Set the world type in `server.properties` before the world is first created:
`level-type=cityworld\:city` for Modern, or `cityworld\:apocalypse`, `cityworld\:classic` and so on for the other
styles. Its settings come from a datapack; shape a world in single player with Customize, and `/cityexport` writes it
out for the server.

## Latest Changes and New Features

**New in 8.3.0: more cars.** On Minecraft 1.20.1, with **DragN's Valiant Vehicles** installed, its cars, pickups and
motorcycles are parked around the city and its horse and livestock trailers stand on the farms.

**In 8.2.0: buildings with real rooms.** An apartment block has a hall on each floor, front doors, and homes
behind them with fitted kitchens and bathrooms. Offices have cubicles, private offices, meeting rooms and washrooms;
shops have tills and rows of goods laid out by trade; and city halls, courts, schools, libraries, police and fire
stations, warehouses and factories are planned the same way. **Houses have gardens**, with fences, hedges, gates and
back yards. **Buildings have names** on their walls, from carved stone to neon, and three signs and an ink sac make one
to write, dye and hang yourself. **An Apocalypse is a harder place:** railways and highways have fallen into ruin with
the woods grown back over them, silos and tanks are broken all the way up, and **Decay amount** in Customize sets how
bad it gets. **Railways are on from the start** now, with a switch in Customize. Nearly all of this is in worlds made with 8.2: an older world carries on as it was. And our own set of
blocks for these cities, **City Kit**, is out: see the top of this page.

**In 8.1.0: CityWorld in your language.** The Customize screens and the commands now speak **简体中文, Español,
Français, Deutsch and Português**, and a world is written in a language of its own: street signs, station boards,
shop fronts, and the names of its streets, towns, people and shops. A new world takes your game's language by
itself. The translations are a machine's and want a native speaker's eye: see **In your language** below for where
to send a correction or a new language. And because the game has them: **Pirate Speak, Shakespearean English and
LOLCAT** worlds.

**In 8.0.0: railways, and roads that fit the place.** Cities can now be joined by **railways**: two tracks
between big cities and one to a small town, on embankments, through cuttings and tunnels and over stone viaducts,
across roads on the level behind barriers or over and under them on bridges, with a station at each end in one of
seven kinds (halts, town stations, a city terminus, desert and badlands ones) that a datapack can add to. On
CityWorld's own land a network runs between the towns, raised on a brick viaduct through the built-up districts
with shops, offices and workshops in its arches, and its stations sometimes join the subway. **Roads** now suit
their district and biome: farm tracks and lanes with grass verges, desert and badlands roads, main roads through
every few streets, dual carriageways and motorways with a median, and highways between the towns over the hills
and across the sea, with car parks paved like the road they open onto; a datapack can add road kinds of its own.
On 1.20.1 (from 8.2) and on 1.21.1 NeoForge, **Create** or **Minecraft Transit Railway** lays the railways and the subway in its own track, with
trains to ride or drive; **Improvement Minecarts** gives the stations stops and **Choo Choo** a parked train.
Customize opens on a short page of the main settings (More options shows the rest), and new chunks generate in
about 40% less time. Railways are on in a world made with 8.2 or later, and off in one made with 8.0 or 8.1 unless you
turned on **Mainline railways** in Customize. Worlds made before 8.0 keep their roads as they were.

**New in 7.7.1: CityWorld on Fabric, Terralith on 1.20.1, and a statue of Technoblade.** CityWorld now runs on
**Fabric** as well, on all six Minecraft versions (1.20.1, 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3): the same
generator, the same cities from the same seed, Customize, F3, JourneyMap, commands and permissions. Download the
file marked **(Fabric)** and install **Fabric API** beside it. On 1.20.1, **Terralith** no longer turns a CityWorld
world into a plain Terralith one, and its biomes now reach CityWorld's land, as they already did from 1.21 on; a
biome pack's biomes are no longer sometimes dropped in single player. And a **statue of Technoblade** now stands
among CityWorld's own, in his memory.

**New in 7.7.0: zones, whole real-world cities, and fewer endermen in the Nether.** A world can now be dealt
into **zones**: areas that stand as built, lie **abandoned** (overgrown, nobody home) or lie in **ruin** (an
Apocalypse's decay, its wrecks and its cellar spawners), whole districts at a time, or one city each on vanilla land.
Set **Zones** and **Zone size** in Customize. A datapack can add zones of its own that give each area its own look,
so every palette, room and building made for a look can be used by place: earth, fire and water cities, or elf,
dwarf and orc lands. **Vaults** and **Cellar spawners** can now be switched on in any world. With the **Terrarium**
add-on, a real city is no longer cut to its spacing (London is 16 districts across, set by **Biggest real city**),
and the Earth's rivers run through its cities under bridges. And endermen no longer pile up in the ruined Nether:
its farms grow nether wart rather than mushrooms, and warped forest is as rare as in vanilla's Nether.

**New in 7.6.0: thirteen furniture mods, and an Apocalypse that looks like one.** Install **Another Furniture**,
**Handcrafted**, **Unusual Furniture**, **Urban Decor**, **Whimsy Deco**, **Cluttered**, **Create: Interiors**,
**Dusty Decorations**, **[Let's Do] Furniture**, **CobbleFurnies**, **Decocraft** or **Valhelsia Furniture** and its
chairs, sofas, kitchens, bathrooms, lamps and clutter are in the rooms, its tills and goods in the shops, and its
mailboxes, vending machines and air conditioners on the streets, walls and roofs (each on the Minecraft versions the
mod has a build for: most are 1.20.1 and 1.21.1). **Doomsday Decoration** does the same and, in an Apocalypse
world, much more: wrecked cars and road blocks across the streets, boarded windows, remains where they fell with
trails of blood, a research laboratory after the outbreak, and its beds and instruments in the hospitals. A ruin's
drawers now hold **notes from before**, a dozen written books. New chunks also generate faster in a busy pack, and
a city on vanilla land no longer has its billboards and kiosks a block in the air.

## What you get

Pick **CityWorld** as your world type and you land in a living city:

- **Roads and infrastructure** — named streets with real street signs (and the name on `/cityinfo`,
  F3 and the map), sidewalks, lane lines, roundabouts (with statues), bridges, tunnels through mountains, the
  odd road that simply goes missing, and a hidden lift shaft now and then in a 4-way crossing below. Every
  town and district has a name of its own, on its signs and in F3.
- **Buildings, furnished** — houses (split-level and modern ones too) through highrises with atria and
  helipads, all fully furnished inside: kitchens, living rooms, bedrooms, libraries with chiseled bookshelves,
  offices, shops with the right job-site block for their trade (cartography tables, fletching benches, looms,
  smokers…) and a hanging sign out front. Street shops stock their trade — fourteen trades, and neighbouring
  shops differ.
- **Districts** — municipal civic centres with monuments in their squares, museums with fossil skeletons and
  exhibits, industrial factories and warehouses (with bunkers underneath, batteries of **silos** and the odd
  **gasometer**), farms with animals and crops, parks with gazebos, ponds, benches, **zoos and glass biodomes**,
  and **car parks**: surface lots and multi-storey decks with ramps, pillars and lit roofs, open to the road.
- **A subway** — a station in every district, stairs down to the platforms, and twin-track tunnels
  between stations near and far, on two levels with interchanges; a minecart runs the line.
- **Shopping malls** — rare, sprawling, at the edge of town: an atrium with balconies, escalators and
  lifts, dozens of named shops with their own goods and loot, and car parks out to the road.
- **Rivers, seas and oceans** — rivers rise in the hills and run to the sea over waterfalls, with hidden finds
  behind them; the waterside follows the district (quays, slips, harbours, beaches, lighthouses, rustic jetties)
  and roads bridge the water; and now and then the land runs down a shelf into a thirty-block-deep **ocean** with
  vanilla's ocean biomes and everything that lives in them, monuments, ruins, shipwrecks, buried treasure, the sea
  structures of mods (Cataclysm's Sunken City, Alex's Caves' abyssal chasm on 1.20.1), and oil rigs far out. (Deep
  oceans, like the highways below, come to worlds made with 7.0 or later; older worlds keep the land they had.)
- **Underground** — mine networks with copper-age fittings, ore veins that get richer with depth,
  cave-spider nests, hanging lanterns, and vertical lift shafts; wet sewers; bunkers and basements with
  loot and mob spawners; and rare **large caverns**.
- **Nature and caves** — mountains, seas with beaches, and (in MODERN/APOCALYPSE) wandering, branching
  cave tunnels like vanilla's, and basalt-lined lava pools instead of a flat lava sea. Underground you
  will find real **cave biomes** in patches — lush (moss, glow-berry vines, dripleaf, pools with
  axolotls/frogs/tropical fish, surface azaleas), dripstone, deep dark, and sulfur caves on Minecraft
  26.2 and later — each decorated the way vanilla decorates it. Warm mountains carry savanna, forest and jungle up
  to stony peaks, the way vanilla lays them out, so there is no snow over the jungle.
- **Vanilla structures where they belong** — **strongholds** (so eyes of ender work and the End is
  reachable), **trial chambers**, **ancient cities** in the deep dark, and from 7.3, in a new world, every
  other structure the install has, vanilla's or a mod's, in the wild between the cities: villages, mansions,
  temples, outposts. Mineshafts are off by default — CityWorld digs its own mines — and the **Structures** page of
  the Customize screen switches any set on or off (a datapack tag or the world settings do the same for servers). Whatever is switched on, the city plans round its real footprint and the ground is
  shaped to meet it.
- **Inhabitants** — named villagers employed at their shop's actual trade, vanilla's herds in the wild by biome
  (and in the cities, if you let them), fish in the sea, hostiles lurking in mines, sewers and the dark.
- **Loot that fits the world** — every container has a table: a Modern drawer holds paper and a clock, a ruin's
  scrap and spoiled food, and one container in thirteen holds something worth having.
- **Set-pieces** — castles, radio towers with a hut you can walk into, oil platforms, flying saucers, hot-air
  balloons, two-chunk airships with a crewed control car, campgrounds — scattered rare landmarks, findable
  with `/cityfind`.
- **Custom schematics** — a bundled catalog of classic buildings, plus drop your own
  (`.schematic`/`.schem`/`.litematic`/`.nbt`) into a config folder and turn them loose in the city. A sidecar
  file can say where a build's drive meets the road, and the city sites it so that drive opens onto a street.

![Towers on the waterfront at sunset](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-waterfront-towers-at-sunset.jpg)

## Cities in a vanilla world

Prefer vanilla terrain? Pick **Land — Vanilla, cities apart** in Customize and the world is vanilla's — its
biomes, its structures, your biome mod's terrain — with a CityWorld city every so often, each on its own level,
rivers running through with quays and bridges. A city too big for its spacing is built as big as fits. And the
cities are joined: each gets a **highway** to the nearest city east and south, leaving from the end of one of its
own streets, climbing in half-block steps a car can drive, winding round hills, cut through ridges in lit tunnels
and over rivers on bridges, with villages kept off it.

![A road bridge into the city](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/bridge.jpg)

## The map knows what the city is — with JourneyMap

Install **JourneyMap** and the map gains what only CityWorld can tell it. A map mod draws what you have
*seen*; CityWorld decided where every road and district goes before anyone arrived — so the map shows
**the plan**, over ground nobody has explored:

- **Districts tinted by what they are** — highrise, municipal, industrial, park, farm — with the
  street grid over them, and the roads running out through the countryside. It stays drawn behind you
  as you travel.
- **Point at any chunk and it tells you what is planned there** — the place and district, the kind of lot, the
  schematic's name, the shop, and what is inside the building: *"Midtown · Highrise · office building · Office
  cubicles"*, *"Farm · Potato field"*. Places nobody has visited included.
- **Streets are labelled on the map** once you zoom in, cities you have never visited included, and pointing
  at a road names it.
- **Rare landmarks become waypoints as they generate**, and `/cityfind`, `/cityfind lot` and
  `/cwlocate` drop a marker on whatever they find — in two separate groups, so the world's own
  discoveries and your searches can be shown or hidden apart.
- **Controls where you would expect them**: a *City plan* switch in JourneyMap's options, a button on
  its fullscreen map, and `/citymap` for servers. `/citymap keep <n>` sets how much of the plan your
  client holds, because that cost is yours, not the server's.

It is a soft dependency in the proper sense: no JourneyMap, no difference — CityWorld does not touch
a single one of its classes unless it is installed.

**Find anything.** CityWorld can answer "where is the nearest hospital, mall or Winchester?" from its plan, and the
**[CityWorld Urban Compass](https://www.curseforge.com/minecraft/mc-mods/cityworld-urban-compass)** is built on
that: a rare find and a craftable item that points at any district, place, shop or building.

## Beyond the overworld — the ruined Nether and the End

A CityWorld world type comes with its own Nether and End (switch either back to Vanilla under Customize →
Realms):

- **The ruined-city Nether** is the overworld's own city — same seed, same streets, same buildings — burnt
  and collapsed, in Nether biomes (and Biomes O' Plenty's, when installed), on netherrack and blackstone with
  lava seas (and a lava sea wherever the overworld has a deep ocean). **Portals link 1:1**, so the ruin you
  arrive in stands where its overworld building does. Full height, no bedrock roof; fortresses and bastions
  still generate, each bastion in its own cavern with a ruined shaft down to it from the street.
- **The End is vanilla's throughout** — the central island, the dragon fight, the void ring, the outer
  islands with their chorus forests and end cities — with CityWorld's cities on the flat tops of the outer
  islands: clumps of city and clumps of wild End, streets lit by end rods, buildings blended with purpur and
  end stone brick, never ruined (the dragon kept everyone out). Biome mods' End biomes generate in the wild
  stretches. Nothing digs through the islands; basements go only as deep as the rock allows.
- **`/cityworld`** visits the city before the fall — the overworld's own plan, pristine, with its own lights,
  overgrowth and spawns rather than the ruin's. The Nether and End can be given their own settings the same way.
- Modpacks can lock any of it: `lockedWorldPreset`, `ruinedNether` and `cityworldEnd` in
  `config/cityworld-startup.toml`, and `lockCustomize = true` removes the Customize button for the locked
  preset so every new world gets the preset's settings exactly as the pack ships them.

## The ruined city — Apocalypse

The **Apocalypse** style is the Modern city gone to ruin: buildings decaying, roads cracked, nature reclaiming
(three times the overgrowth), the lights out and a rare hidden **Fallout-style vault** behind a blast door off a
road tunnel, four to eight levels deep, darker and more overrun floor by floor, with the best loot at the bottom
and an armoury on the way. The vault keeps its own power. Survivors' bridges join the upper floors of neighbouring
towers (with Macaw's Bridges, rope ones too), and a hidden zombie spawner or two waits in the dark.
**Destroyed** is the same with heavier war-zone damage and fires.

![An Apocalypse street](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/apocalypse-street.jpg)

## Furnished and fitted out — and furniture mods make it more so

**Our pick is [City Kit](https://www.curseforge.com/minecraft/mc-mods/cityworld-citykit)**, made for CityWorld and described at the top of this page. The mods below
add to a city as well.

Every building has an interior. Offices and apartment towers, schools and courthouses inside the
government buildings, museum exhibits, factory control rooms, stocked shops and warehouses — lit,
labelled (check F3), and furnished down to the basements. Vacant buildings hang FOR SALE / TO LET signs
and stay dark. Without any mods, rooms keep a classic vanilla look; each mod below upgrades its own part
of the city, and nothing changes for the ones you don't have.

**Furniture.** Install **Macaw's Furniture**, **MrCrayfish's Refurbished Furniture** or **Fantasy's
Furniture** (any of its sets — Nordic, Necrolord, Dunmer, Bone — plus the Decorations add-on) and the rooms
fill with them: real kitchens with fridges and stoves, two-block baths, sofas, desks with computers,
ceiling fans, two-tall chairs and double beds, stocked shelves, tables cluttered with books, bottles and
tankards — over a thousand modded pieces, every one facing the right way. A Fantasy's Furniture set
released *after* this version is recognised at startup and furnished on the spot, and APOCALYPSE draws on
a grim set of skulls, cobwebs and bone piles.

From 7.6 thirteen more do the same, most of them for Minecraft 1.20.1 and 1.21.1: **Another Furniture**,
**Handcrafted**, **Unusual Furniture**, **CobbleFurnies**, **Urban Decor**, **Whimsy Deco**, **Cluttered**,
**Decocraft**, **Create: Interiors**, **Valhelsia Furniture**, **Dusty Decorations**, **[Let's Do] Furniture** and
**Doomsday Decoration**, whose wrecked cars, sandbags, blood and remains turn up only in an Apocalypse world.
Install one or several: the rooms mix them.

**Doors, windows, roofs, fences, stairs and lights.** Install any of **Macaw's Doors, Windows, Fences and
Walls, Roofs, Stairs, Trapdoors or Lights** (and its Biomes O' Plenty add-on, which joins by itself with
every BoP wood) and the city is built with them:

- **Doors** chosen by what a building is for — cottage and modern doors on homes, glass shop fronts, metal
  doors and **garage doors** three to seven high on industry — with interior doors to match.
- **Windows and roofs** — framed windows joined into runs, trapdoor hatches, and **pitched roofs** matched
  to the wall wood, with eaves, ridges, valleys and gable ends.
- **Stairs** — compact and terrace treads with railings, landings and balcony rails, in houses and office
  stairwells alike.
- **Fences** — picket, hedge, ornamental metal and stone walls round gardens and parks, farm fences with a
  gate round paddocks, industrial mesh and panelled metal round building sites and factory yards.
- **Lights** — lamp posts on the streets, garden lights at park gates, tiki torches at campgrounds, and
  wall lanterns, sconces, chandeliers and ceiling lights indoors.

![A kitchen from a furniture mod](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/kitchen-with-stove.jpg)

**Roads, paths and bridges.** With **Macaw's Roads and Streets** every city street is asphalt with a dashed centre
line, zebra crossings at junctions, kerbs, manholes and road signs: STOP at a T, DEAD END, speed limits in pairs
where town (50) meets country (30), the town's name where a road leaves for the wild, and MOTORWAY, TUNNEL and STEEP
on the highways. The signs stand on the side traffic drives on, and a setting picks the UK or the US. **Macaw's
Paths and Pavings** paves the parks (one paving per district) and the country tracks. **Macaw's Bridges** strings a
rare rope bridge across a mountain valley, about one per range, and in a ruined city the survivors' bridges between
the towers. **Ultimate Car Mod**'s asphalt joins the road pool too, with its text signs; with both mods installed,
Ultimate Car Mod's road wins and Macaw's picture signs stand wherever Macaw's has one.

![Lane lines and lamp posts down a boulevard at dusk](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-lamp-lit-boulevard-at-dusk.jpg)

**Cars.** With **Immersive Vehicles** (and its Official Content Pack), **Ultimate Car Mod** or, on 1.20.1, **DragN's Valiant Vehicles**, drivable vehicles
stand in the car parks and at the kerbs with the brake on, a charged battery and fuel in the tank — few, because
every one costs the client frames — and the gas stations' pump islands get the mod's pumps. Road signs go on IV's
poles when a sign pack is installed, with the town's name on its boards and gantries naming the city ahead on the
highways. The vehicles are data, so a pack can add its own.

**Kitchens and farms.** With **Farmer's Delight** (1.20.1 and 1.21.1) the kitchens are built from its cabinets,
stove, pots and cutting boards, feasts stand on the dining tables, the farms grow its crops with flooded rice
paddies, rich soil, compost, crates and bales, and the shops hang canvas signs. With **Modernlife** (1.20.1),
ATMs stand in city halls, shops and malls.

Mod authors: adding your own furniture takes two data files in your jar — see `PALETTES.md` in the repo.

![Lit towers over the park by night](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-lit-towers-over-the-park-by-night.jpg)

## World styles

Thirteen selectable styles, each its own world type (`cityworld:<style>`; Modern is `cityworld:city`) or a click away on the
**Customize** screen:

| Style | What it is |
|---|---|
| **Modern** | The default — full modern Minecraft: tall builds, modern blocks/ores/trees/ice, winding caves, lush cave patches, shop trades, employed villagers. |
| **Classic** | The faithful 1.8-era CityWorld look — the original style this port is based on. |
| **Apocalypse** | A Modern city gone to ruin — buildings slowly decaying, nature reclaiming, a rare hidden Fallout-style vault complex behind a blast door. |
| **Destroyed** | Heavier war-zone damage, with fires. |
| **Metro** | Wall-to-wall city, no gaps. |
| **Nature** | All wild, no cities. |
| **Sparse** | Cities, but far apart. |
| **Flooded** | A drowned world. |
| **Sand Dunes** | Buried in shifting desert. |
| **Snow Dunes** | Buried in snowdrifts. |
| **Floating** | Low terrain with houses and whole cities hovering in the air. |
| **Maze** | A labyrinth of roads. |
| **Astral** | Alien mushroom terrain. |

## Configure everything

CityWorld has well over a hundred tunable settings — which features generate, spawn/treasure odds, terrain
toggles, city radius, decay intensity, oceans and highways, car parks and vehicles, even the villager-name,
place-name and mob lists. Because settings are per-world, they ship as a **datapack**, not a global config: edit
them by hand, or use the in-game **Customize** screen and export what you like with `/cityexport` (it writes the
entry your world type actually reads, with every setting in it, and a current example pack sits in
`config/cityworld/settings-example/`). Customize can also save its settings as named presets (in
`config/cityworld/presets/`) to reuse in your next world, its **Structures** page switches every vanilla and
modded structure set on or off with All on / All off, and a style change loads exactly what picking that world
type would.

**→ Full settings reference, example datapacks, and guides (villages and other vanilla structures,
a gentler apocalypse, sparse cities, custom villager names, taller skyscrapers, and more): [sablecraft.co.uk/cityworld-reforged](https://sablecraft.co.uk/cityworld-reforged/)**
and the wiki's [beginner's guide to datapacks](https://github.com/Sablednah/CityWorld-ReForged/wiki/Beginners-Guide-to-Datapacks).

![The industrial district by night](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-industrial-chimneys-by-night.jpg)

### Your other mods' blocks build cities too

CityWorld's building palettes are **block tags**, not a fixed list. A mod that tags its blocks the
normal way — planks in `#minecraft:planks`, stone in `#c:stones` — starts appearing in cities the
moment you install it, with no patch and no compatibility pack. The odds stay put as the palette
widens, so a heavily modded world gets *more variety*, not more wooden houses. For mods that don't tag
their blocks, or to put a mod's blocks somewhere they wouldn't naturally go, a small datapack extends
any palette directly, sets the blocks for one part of a building (28 parts: house roofs, office walls, the road
surface, its lines and the pavement…, each settable for one world style only), or swaps a block everywhere for
one or a weighted mix of others (half plain concrete, a third smooth, a fifth tiles).

### Make it yours: everything is data

Beyond blocks, a datapack can **fit out** any schematic building (swap blocks and hang item frames without
replacing it), say which **animals** live in the zoos and what each pen's habitat is, add **vehicles** and **sign
packs**, and **put anything in the city** — any entity, parked vehicle or block with its data — by lot, district,
place, style, land and dimension, indoors or out, with odds and counts (`cityworld:spawn`). Mods can ask CityWorld
what is planned anywhere, cheaply and without blocking the server.

### Plainer cities, and no free iron: the Neutral Palette add-on

For survival packs, or anyone who wants quieter cities: the **CityWorld: Neutral Palette** add-on jar
builds with natural woods, stones, deepslate and terracotta only. No iron, gold, diamond, emerald, lapis
or copper blocks in buildings; coloured wool becomes planks, concrete becomes terracotta, stained glass
becomes clear. It works on every world style, Apocalypse included. Drop it in `mods` beside CityWorld
(5.19.0 or later). It is a plain datapack inside, so a pack author can change any swap.
**→ [Get it on CurseForge](https://www.curseforge.com/minecraft/mc-mods/cityworld-neutral-palette)** · [or from GitHub](https://github.com/Sablednah/CityWorld-ReForged/releases/tag/neutral-palette-1.0.0)
The **[All Vanilla Structures](https://www.curseforge.com/minecraft/mc-mods/cityworld-all-vanilla-structures)**
sample datapack switches every vanilla structure on, for servers. (From 7.3 a new world places them all without
it, mineshafts apart; the add-on still does it for older worlds, for the styles that are a terrain of their own,
and for mineshafts.)

### Cities that match their biome: the Biome Palettes add-on

Out of the box a city is built from the same materials wherever it stands. The **CityWorld: Biome Palettes** add-on
jar gives the buildings ten looks by biome: desert (sandstone), badlands (terracotta and red sandstone), savanna
(mud brick and acacia), tropical (jungle wood, bamboo and moss), swamp (mangrove and mud), boreal (spruce and
stone), frozen (spruce, calcite and packed ice), coastal, mountain and blossom. It covers vanilla's biomes and
those of biome mods (Biomes O' Plenty, Terralith, Regions Unexplored, Dreamwoods and others). One building is
always one look, and streets stay as they are. Drop it in `mods` beside CityWorld (7.3.0 or later); one jar works on
every Minecraft version, and every palette is a tag a pack can change.
**→ [Get it on CurseForge](https://www.curseforge.com/projects/1826195)** · [or from GitHub](https://github.com/Sablednah/CityWorld-ReForged/releases/tag/biome-palettes-1.0.0)

### Vanilla's loot, and your loot mods', in the city: the LootLinker add-on

CityWorld's chests use their own loot tables, so the items loot mods add to vanilla's chests (dungeons, mineshafts,
village houses) never reached a city. The **CityWorld: LootLinker** add-on jar links them in: the vault gets dungeon,
mineshaft, stronghold and ancient-city loot as it gets deeper, armouries and bunkers a pillager outpost's and a
smith's, mines a mineshaft's, sewers a dungeon's and a sunken ruin's, warehouses a shipwreck's, each shop its village
trade's chest, and now and then a home a village house's. Your loot mods' additions come with them: Railcraft's tools
in the mine chests, Farmer's Delight's food in the vault. Drop it in `mods` beside CityWorld (7.2.0 or later); one jar
works on every Minecraft version. Every link is a small JSON file a pack can change or remove.
**→ [Get it on CurseForge](https://www.curseforge.com/minecraft/mc-mods/cityworld-lootlinker)** · [or from GitHub](https://github.com/Sablednah/CityWorld-ReForged/releases/tag/lootlinker-1.0.0)

### The real world's cities: the Terrarium add-on

**Terrarium Expanded** builds the real Earth in Minecraft, and CityWorld can build its cities on it (pick it as
**Terrain from** in Customize). The **CityWorld: Terrarium Compatibility** add-on puts those cities where the real
ones are: each comes from the Global Human Settlement Layer (bundled, nothing downloaded), centred on the town's
dense core, as big as the town and its suburbs, with towers in the middle, shops and offices round them, houses in
the suburbs and farms beyond. Each city takes its **real name**, and each district of a big city the name of a real
place inside it (GeoNames, bundled). Its rows in Customize: **Real towns** (cities and towns, down to villages, big
cities only, or off), and Terrarium's own **Zoom** and **Spawn** (one of thirteen big cities), which a CityWorld world
could not set before. Needs CityWorld 7.5.0 or later; for 1.21.1 and 1.21.11, like Terrarium Expanded.
**→ [Get it on CurseForge](https://www.curseforge.com/projects/1862339)**

### And your biome mod's biomes

Install **Biomes O' Plenty** — or anything else built on **TerraBlender** (Oh The Biomes We've Gone, Nyctophobia,
VanillaBackport…) — and its biomes generate in your CityWorld world, on every version. Not a handful of them: with
BoP installed, **all 59 of its overworld biomes** appear, over about a third of the ground, with CityWorld still
naming the rest. Its cave biomes go underground where they belong, and biomes whose look is their *ground* — gravel
beaches, volcanic plains, salt wastes — get their real blocks rather than a grass stand-in.

Datapack biome mods that rewrite the vanilla world preset — **Terralith**, **Dreamwoods** with Grand Terrain — reach
CityWorld's land the same way and give vanilla land their terrain too (`world.packPreset`). **Regions Unexplored**
and the other Lithostitched mods reach vanilla land. Mod biomes arrive in proper patches (`world.moddedBiomeGrain`),
and a mod's structures keep to the wild, so a pond or ruin never cuts a city in two: on in a new world from 7.3
("Structures: only in the wild" in Customize), or set by set with a datapack's `#cityworld:wilderness_only` tag.

On by default, because installing a biome mod is itself the request. `world.moddedBiomeShare` sets how
much ground a mod may own, `world.useModdedBiomes` turns it off entirely, and both cost nothing when
you have no such mod.

### Farms grow your mods' crops

Crops and flowers come from tags too, so **Farmer's Delight** cabbages, onions and tomatoes or a biome
mod's wildflowers grow in CityWorld's fields — and its rice gets flooded paddies of its own. Two-block crops work — Biomes O' Plenty's barley stands full height — and
a plant that can't survive where it was sown is quietly swapped for one that can, so a field is never
left bare.

## In your language

From 8.1 CityWorld speaks **简体中文, Español, Français, Deutsch and Português** as well as English (and, for fun,
the game's Pirate Speak, Shakespearean English and LOLCAT).

- **The screens and the chat follow your game's language**: the Customize screens, their tooltips and what the
  commands answer.
- **A world is written in a language of its own**: its street signs, station boards and shop fronts, and the names
  of its streets, districts, towns, people and shops. A Chinese world's streets are 中山东路 and 和平大街, a German
  one's Lindenstraße and Am Markt, with names that belong there. A new world takes the language your game is in
  when you make it, the **Signs and names** row on the Customize screen chooses another, and a server sets
  `naming.language`. It is part of the world, so everyone who plays there reads the same signs.

**These translations were written by a machine, and no native speaker has read them through yet.** Expect stiff
phrasing and the odd wrong word. If you speak one of these languages, corrections are very welcome, and so are new
languages: a language is two plain text files, you can try yours in your own game without building anything, and
one wrong word is worth reporting.

- **Send a correction or a new language:** [open a translation issue](https://github.com/Sablednah/CityWorld-ReForged/issues/new?template=translation.yml)
  (write in your own language if that is easier).
- **How it works, and how to try your file in game:** [Translating CityWorld](https://github.com/Sablednah/CityWorld-ReForged/wiki/Translating).
- **Questions, or to say which language you are working on:** `#translations` on [Discord](https://discord.gg/hfgjYSgE7m).

## Commands

`/cityinfo` tells you what's under your feet, street and place name included; `/cityfind`/`/cityfind lot`/
`/cityfind street`/`/cityfind river`/`/cwlocate` track down a specific building, landmark, street, river or
biome; `/cityschem` pastes catalog buildings by hand; `/cityexport` bottles a world's settings to hand to a
server; `/citymap` controls the JourneyMap plan overlay.

Every command is a **permission node** (`cityworld.info`, `.teleport`, `.find`, `.schematic`,
`.export`), so LuckPerms — or any permissions manager on NeoForge or Fabric — can hand out finding and
world-jumping without handing out schematic pasting. With no permissions manager installed nothing
changes: the defaults are the operator levels the commands always used.

**→ Every command with usage examples: [sablecraft.co.uk/cityworld-reforged](https://sablecraft.co.uk/cityworld-reforged/)**

![The skyline at dusk across the bay](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-skyline-at-dusk-across-the-bay.jpg)

## Requirements

CityWorld runs on **six Minecraft versions**, across three loaders. Download the file for yours — the
Minecraft version (and, for Fabric, the word `fabric`) is in the filename, so there is no guessing which is which.

| Minecraft | Loader | Java | File |
|---|---|---|---|
| 1.20.1 | **Forge** 47+ | 17 | `cityworld-<version>+mc1.20.1.jar` |
| 1.21.1 | NeoForge 21.1.251+ | 21 | `cityworld-<version>+mc1.21.1.jar` |
| 1.21.11 | NeoForge 21.11.42+ | 21 | `cityworld-<version>+mc1.21.11.jar` |
| 26.1.2 | NeoForge 26.1.2.95+ | 25 | `cityworld-<version>+mc26.1.2.jar` |
| 26.2 | NeoForge 26.2.0.59+ | 25 | `cityworld-<version>+mc26.2.jar` |
| 26.3 | NeoForge 26.3.0.20+ (beta) | 25 | `cityworld-<version>+mc26.3.jar` |
| 1.20.1 | **Fabric** Loader 0.16+ and **Fabric API** | 17 | `cityworld-<version>+mc1.20.1-fabric.jar` |
| 1.21.1 | **Fabric** Loader 0.16+ and **Fabric API** | 21 | `cityworld-<version>+mc1.21.1-fabric.jar` |
| 1.21.11 | **Fabric** Loader 0.16+ and **Fabric API** | 21 | `cityworld-<version>+mc1.21.11-fabric.jar` |
| 26.1.2 | **Fabric** Loader 0.16+ and **Fabric API** | 25 | `cityworld-<version>+mc26.1.2-fabric.jar` |
| 26.2 | **Fabric** Loader 0.16+ and **Fabric API** | 25 | `cityworld-<version>+mc26.2-fabric.jar` |
| 26.3 | **Fabric** Loader 0.16+ and **Fabric API** | 25 | `cityworld-<version>+mc26.3-fabric.jar` |

**On Fabric** everything CityWorld itself does is there, with its permissions through the Fabric permissions API
(LuckPerms works). The four datapack add-ons below work on Fabric from their 1.1.0 files; the **Terrarium** add-on
does not (Terrarium is not on Fabric).

**A given seed builds the same city on all six, and the same city every time.** The layout — terrain, roads,
districts, which building stands where — is identical across versions, and each part of a chunk's decoration rolls
on its own numbers from the seed, so a seed you share is the city your friends get; only the materials shift
slightly between versions, because newer Minecraft versions bring new blocks into the building palettes. Every
version is verified automatically before release, generating a real world and checking the cities, signs and
biomes come out right.

**On a server** CityWorld keeps off the main thread: asking what is planned somewhere never plans a neighbourhood,
mods get non-blocking ways to ask, every background planner shares one small pool, and a mod that still plans on
the server thread is named in the log once. **C2ME** makes CityWorld's land generate about two and a half times
faster in our test.

## Works with

Mods CityWorld has been checked against. Everything here is optional: CityWorld needs none of them, and
with none installed nothing changes.

**Built-in support** — install the mod and CityWorld uses it:

| Mod | What CityWorld does with it |
|---|---|
| **JourneyMap** | Draws the city plan over unexplored ground, names streets, places and landmarks. |
| **Cobblemon** (1.21.1; 1.20.1 in part) | Pokémon Centers, typed gyms with leaders to battle, Poké Marts; its spawner told where the city is (urban species on the streets, district species by district); villages and its structures in the wild; apricorn trees and berries on the farms. |
| **Macaw's Furniture**, **MrCrayfish's Refurbished Furniture**, **Fantasy's Furniture** (all sets, Decorations) | Furnishes every interior with their pieces. |
| **Another Furniture**, **Handcrafted**, **Unusual Furniture**, **Urban Decor**, **Whimsy Deco**, **Cluttered**, **Create: Interiors**, **Dusty Decorations**, **[Let's Do] Furniture** (1.20.1, 1.21.1); **CobbleFurnies** (1.21.1, 26.3); **Decocraft** (1.20.1, 1.21.1, 1.21.11); **Valhelsia Furniture** (1.20.1, 1.21.1, 26.1 to 26.3) | Rooms, kitchens, bathrooms and shops furnished from them; their mailboxes, bus stops, vending machines, air conditioners and dishes on the streets, walls and roofs. |
| **Doomsday Decoration** (1.20.1, 1.21.1) | Its furniture in any world and its cars in the car parks; in Apocalypse its wrecked cars, sandbags, barriers, blood, remains and notices. |
| **Macaw's Doors, Windows, Fences and Walls, Roofs, Stairs, Trapdoors, Lights** (and the BoP add-on) | Builds the city's doors, windows, roofs, fences, stairs and lighting from them. |
| **Macaw's Roads and Streets, Paths and Pavings, Bridges** | Street and highway surfaces, markings and road signs; park and farm paths; rope bridges in the wild and between ruined towers. |
| **Immersive Vehicles** (+ Official Content / Signs packs) | Drivable cars in the car parks and at the kerbs, fuel pumps at the gas stations, road signs on its poles. |
| **Ultimate Car Mod** | Its asphalt roads and text signs, its cars parked in the city, its gas stations with free bio diesel, canola on the farms, its fluids in the industrial tanks. Pairs well with Macaw's Roads and Streets. |
| **DragN's Valiant Vehicles** | Its cars, pickups and motorcycles parked in the city, its horse and livestock trailers on the farms (Minecraft 1.20.1). |
| **Biomes O' Plenty** / **TerraBlender** | Its biomes generate in the overworld, the ruined Nether and the End, with their own ground blocks. |
| **Terralith**, **Dreamwoods**, **Regions Unexplored** and other datapack / Lithostitched biome mods | Their biomes and terrain reach CityWorld's land and vanilla land. |
| **Terrarium Expanded** (1.21.1, 1.21.11) | Cities and highways on its real Earth: pick it as **Terrain from** in Customize. Highways bridge its raised lakes and rivers at their real level. With the **CityWorld: Terrarium Compatibility** add-on, the cities are the real world's, with their real names. |
| **Alex's Caves** (1.20.1) | Five of its cave biomes join the underground, in its own rock, with its cave structures; the abyssal chasm opens under the deep oceans. |
| **Pam's HarvestCraft 2** (Crops, Trees) | Its crops grow in the fields and its fruit trees in the orchards, by climate. |
| **Farmer's Delight** (1.20.1, 1.21.1) | Kitchens built from its cabinets, stove, pots and cutting boards; feasts on dining tables; rice paddies; rich soil, compost, crates and bales on the farms; canvas shop signs. |
| **Yuushya Townscape** (1.20.1, 1.21.1, 26.1) | Rooms furnished from its chairs, tables, couches, bookcases, kitchen units, fridges, screens, lamps and wall art; shops stocked with its goods shelves by trade; park benches; about half of all walls built of its bricks, tiles, marble, cobbles, metal sheet and framed woods. Its resource pack is worth adding: it redraws the game's woods to match |
| **Modernlife** (1.20.1) | ATMs in city halls, shops and malls, and a paved square at spawn for its bank. |
| **L_Ender's Cataclysm**, **Battle Towers**, **Dungeon Crawl** | Their structures are placed, the city keeps clear, and the ground is shaped to fit them; their sea structures in the deep oceans. |
| **C2ME** | Faster generation; the End works with it. |
| **Slash Rails** | Subway bends smoothed as they generate, so carts sweep round the curves (not while Choo Choo is installed: its locomotives cannot drive on smoothed track). |
| **Railcraft Reborn** (1.20.1, 1.21.1, 26.1) | Its track in the tunnels, and an electric line: electric track, station batteries the city keeps charged, electric locomotives at the platforms. |
| **Choo Choo** | Its trains parked at some stations, locomotive and carriages coupled. |
| **Improvement Minecarts** | A stop at every platform, lapis and gold under the rail and the station's name on a sign; it manages carts on Railcraft's track too. |

**Made to work together:**

| Mod | What was done |
|---|---|
| **Minecraft Comes Alive** | CityWorld's villagers become MCA people, keeping their names (no config change needed). |
| **Lootr** | Containers with a loot table keep their contents (hospital medicine chests kept their potions). |
| **Forgified Fabric API** + a mod adding End biomes | The End no longer freezes. |
| **CityWorld Urban Compass** | The companion mod: points at any district, place, shop or building. |

**Works by design, not tested one by one:** any mod's **structures** are placed in a new world's wild land (the
Structures page switches each set); any **TerraBlender** biome mod's biomes join the world; and any mod that tags its blocks, crops and
flowers the standard way has them built with and planted. If something you use misbehaves in a CityWorld
world, say so in the comments.

![Straight down a street between the towers](https://raw.githubusercontent.com/Sablednah/CityWorld-ReForged/master/screengrabs/cityworld-street-canyon-from-above-by-night.jpg)

## Credits and licence

CityWorld is licensed under **GPL-3.0-only**.

- Original **CityWorld** Bukkit plugin by **DaddyChurchill** — the original author knows about this port
  and has approved it.
- This NeoForge port — and the 1.20.1 Forge build — by **Sablednah**, continuing under GPL-3 as a
  derivative work.
- Terrain noise vendored from Bukkit (GPL-3), in turn derived from Stefan Gustavson's public-domain
  simplex work.

Full docs, screenshots and guides: **[sablecraft.co.uk/cityworld-reforged](https://sablecraft.co.uk/cityworld-reforged/)**
Source, issue tracker and full port history: see the GitHub repository.
