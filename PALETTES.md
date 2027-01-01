# Building palettes

CityWorld decides what a wall, floor or roof is made of by drawing from a **palette** — a weighted
list of blocks. Most of those palettes are now defined by **block tags**, which means you can change
what your cities are built from with a datapack, without touching the mod.

This is also how a *"CityWorld × some other mod"* compatibility pack works.

## The short version

Most of the time you don't need to do anything.

CityWorld's palettes are built on top of the ordinary vanilla and common tags — so a mod that tags its
blocks the way mods are supposed to **already shows up in CityWorld cities the moment you install it**:
its planks (`#minecraft:planks`), wool and terracotta, and on NeoForge its concrete and glazed terracotta
(`#c:concretes`, `#c:glazed_terracottas`). No pack required. **Stone never joins by itself** — there is no
stone palette built on `#c:stones` — so a mod's bricks go into a palette by hand (see below).

> New to datapacks? Start with the [Beginner's guide to datapacks](Beginners-Guide-to-Datapacks): where a
> pack goes, the folder names per Minecraft version, and a first pack that proves yours is being read.
>
> **On 1.20.1 every `tags/block/` path on this page is `tags/blocks/`** (and `tags/item/` is `tags/items/`).

To choose the blocks for one **part** of a building — office walls, house roofs, the road surface — use a
[per-part palette](#per-part-palettes-from-614) (from 6.14).

A compatibility pack is for the other cases:

- the mod doesn't tag its blocks, so nothing knows they're planks
- the mod tags them correctly but you only want *some* of them in your cities
- you want a mod's blocks in a palette they don't naturally belong to — a castle-brick highrise,
  say — which no amount of correct tagging will do for you

## The palettes

Each of these is a block tag CityWorld reads when the world starts. Add to one and the blocks you add
start appearing in that palette, in chunks generated after the next restart.

| Tag | Used for | Ships as |
|---|---|---|
| `cityworld:build/planks` | house and building walls, floors, ceilings, roofs; shacks and sheds. From 7.6 this pool and the other whole-block pools (`build/wool`, `concrete`, `concrete_powder`, `terracotta`, `glazed_terracotta`, `modern_stones`, `end_stones`, `plaza`, and their `look/` and `district/` copies) leave out any block that is not a whole opaque cube (its shape is not a full block, or its mod says it hides nothing behind it), named once in the log: a mod's spool of thread in `#minecraft:wool` is not a wall | `#minecraft:planks` |
| `cityworld:build/wool` | building walls, house floors | `#minecraft:wool` |
| `cityworld:build/terracotta` | house walls, water towers, bunkers, factory and bunker tanks | `#minecraft:terracotta` |
| `cityworld:build/glazed_terracotta` | house floors | `#c:glazed_terracottas` |
| `cityworld:build/glazed_turned` | not a pool: which glazed tiles start their four-tile picture a quarter turn on from the others (8.2). CityWorld turns glazed terracotta in fours so the pattern joins; name a mod's glazed tile here if its pattern comes out broken | pink, gray, light gray, cyan and blue |
| `cityworld:build/concrete` | house walls, factories, bunkers, oil platforms, water towers | `#c:concretes` |
| `cityworld:build/concrete_powder` | factory and bunker tanks | `#minecraft:concrete_powder` |
| `cityworld:build/stained_glass` | factory and bunker tanks | the sixteen dyed glasses |
| `cityworld:build/chemicals` | what industrial tanks and silos hold when fluids are enabled | concrete powders, water, lava, slime — plus 18 Mekanism fluids (brine, acids, lithium, uranium hexafluoride…) verified against Mekanism-1.21.1-10.7.19.85 and marked optional; add your own mod's fluid blocks the same way |
| `cityworld:build/chemical_fluids` | from 8.2: a pack's coloured liquids, for what is to be a liquid: a factory's vats, a yard's tanks and silos | **empty**: `build/chemicals` as before |
| `cityworld:build/modern_stones` | the decorative stone palette used by the MODERN and APOCALYPSE styles | 32 curated blocks (8 of them Minecraft 26.2+) |
| `cityworld:build/end_stones` | blended into every building, house, government and factory pool **in the CityWorld End only** — about one pick in three | purpur block and pillar, end stone bricks, obsidian, amethyst |

### Per-part palettes (from 6.14)

The palettes above are by **kind of block** — planks, wool, concrete — and each one feeds many parts of many
buildings. A **per-part palette** says which blocks one *part* is made of, and only that part: office walls,
house roofs, the road surface. They all **ship empty**, and an empty one changes nothing. Fill one and that part
is drawn from your blocks alone; every other choice in the building — its shape, floors, windows, furniture —
stays exactly as the seed would have made it.

| Tag | The part |
|---|---|
| `cityworld:palette/building/wall` | office blocks, shops, libraries, museums and warehouses: the outside walls (inner walls follow them) |
| `cityworld:palette/building/foundation` | their foundations and basements |
| `cityworld:palette/building/floor` | the floor and ceiling slabs between their storeys |
| `cityworld:palette/building/roof` | their roofs |
| `cityworld:palette/building/column` | their corner columns and trim |
| `cityworld:palette/building/window` | their windows (a pane or pane-like block is drawn thin, a full block fills the opening) |
| `cityworld:palette/building/trim` | from 7.4: a course round the outside at every floor line — a band of trim, or a strip of light. Nothing is drawn there unless a pack fills it. One pick per building. |
| `cityworld:palette/building/post` | from 7.4: the thin posts at a building's stepped corners and its roof aerial (spruce fence and cobblestone wall otherwise). One pick per building. |
| `cityworld:palette/government/wall`, `…/foundation`, `…/floor`, `…/roof`, `…/column` | city halls and other civic buildings (windows follow `building/window`) |
| `cityworld:palette/house/wall`, `…/floor`, `…/ceiling`, `…/roof`, `…/window` | houses, the modern houses among them (`house/window` reaches shacks too) |
| `cityworld:palette/shack/wall`, `…/floor`, `…/roof` | rural shacks and cabins |
| `cityworld:palette/shed/wall`, `…/roof` | garden and farm sheds |
| `cityworld:palette/factory/wall`, `…/office`, `…/support`, `…/smokestack` | a factory hall's inner walls, its office block, its supports and its chimney |
| `cityworld:palette/street/surface` | paved roads — **one pick for the whole world**, so every road matches. Filling it also sets aside a road mod's asphalt and markings (Macaw's Roads); to keep those, point `#cityworld:fittings/road` instead |
| `cityworld:palette/street/lines` | the lines painted on them (one pick per world) |
| `cityworld:palette/street/sidewalk` | pavements (one pick per world); placed as given, and the default is a **slab**, so a full block raises the pavement half a step |
| `cityworld:palette/quay/crane_mast`, `quay/crane_arm` | from 7.4: a loading quay's derrick, its mast (spruce log) and its arm over the water (spruce planks) |
| `cityworld:palette/street/bridge` | from 7.4: a bridge's deck and ramps (one pick per world; birch slabs when empty). A **slab**: the ramps climb in half steps, single and double by turns. A block that is not a slab is ignored. Its pavements are the world's `street/sidewalk` when that is a slab. **Its centre line and kerbs are found from the deck's id by name**, as a road kit's are from its surface: `<deck>_half_broken_line` (or `_half_line`), a slab with half a line on the side its `facing` names (with a slab `type`, it is laid double on a ramp's whole step; without, the road kit's own half line goes there), and `<deck>_kerb`, a slab with the kerb's lip on the side its `facing` names (on a whole step the road kit's `sidewalk_step` stands in the cell above). A piece nobody supplies is not drawn. |
| `cityworld:palette/street/bridge_rail` | from 7.4: the rail along each edge of a bridge (one pick per world; spruce fence when empty): a fence, bars or a wall |
| `cityworld:palette/farm/greenhouse_frame` | from 7.4: the posts, sills, eaves and gutters of a greenhouse over a crop field (`cities.lots.greenhouses`; white concrete when empty), one pick a field |
| `cityworld:palette/farm/greenhouse_glass` | its walls and roof (glass when empty) |
| `cityworld:palette/farm/greenhouse_light` | the lamp under each ridge (sea lantern when empty) |
| `cityworld:palette/farm/greenhouse_door` | from 7.4: a **door** block, hung as a pair in each doorway (an open doorway when empty). A greenhouse's walls stand one cell in from the lot's edge. It has a doorway toward each road, and in every wall where a `street/sidewalk` palette paves the strip outside; on a pavement of slabs the doorway stands a block up on a sill, with a slab step inside |
| `cityworld:palette/farm/barn_frame`, `farm/barn_wall`, `farm/barn_roof` | from 7.4: a hay barn's posts, walls and roof (`cities.lots.barns`; stripped spruce logs, spruce planks, dark oak planks when empty), one pick a barn. Its lamps are `farm/greenhouse_light` (shroomlight when empty) and its doors `farm/greenhouse_door`; it has a doorway in every wall. `farm/barn_wall` and `farm/barn_roof` are also the walls and roof of the small barn every farm district has (acacia and birch planks when empty) |
| `cityworld:palette/farm/barn_crate` | what a barn's stores are kept in, one bay in six (barrels when empty). A container is filled from `cityworld:chests/farmworks_output` |
| `cityworld:palette/farm/soil` | from 7.4: the bed every field of crops is laid in, in place of farmland, one pick a field: a mod's own soil or a hydroponic tray. A paddock, an orchard, a haystack and a fallow field keep their own ground. The block must let crops stand on it (NeoForge's `canSustainPlant`), or the first block update uproots them |
| `cityworld:palette/park/zen_ground` | from 7.4: a zen garden's raked ground (`cities.lots.zenGardens`; sand when empty). A block with an `axis` (here or in `zen_rake`) is turned the way the rake ran: along the garden, and round each rock |
| `cityworld:palette/park/zen_rake` | the rake's lines in it, flush with the ground (smooth sandstone when empty) |
| `cityworld:palette/park/zen_rock` | its rocks and its pond's rim (mossy cobblestone when empty) |
| `cityworld:palette/park/zen_step` | from 7.4: its stepping stones (smooth stone when empty). A full block is set in the ground; a thin piece (anything whose shape is not a whole block) is laid on the sand. From 8.2 a back yard's sand garden reads `zen_ground`, `zen_rock` and `zen_step` too, and a thin `zen_step` is some gardens' path to the front door (`cities.lots.gardens.steppingStones`) |
| `cityworld:palette/street/pedestrian` | from 7.4: the paving of a pedestrian market street (`cities.marketStreets`), laid over the whole roadway at the pavement's level; the pavement's own block when empty. A slab is laid whole (`type=double`) in the two rows along each kerb, where the stalls and their customers stand, a step up from the walk down the middle |

Stairs, slabs and doors that CityWorld derives from a building's wall follow a replaced wall where the block has
them. Walls and floors that would fall (sand, gravel, concrete powder) are still drawn as smooth stone, as before.

**One style only.** Put the same path under the style's name and it applies only to that style:
`cityworld:palette/apocalypse/building/wall` is read for Apocalypse worlds, and wins over
`cityworld:palette/building/wall` there. The style names are the ones in the Customize screen, lowercase:
`modern`, `apocalypse`, `classic`, `destroyed`, `astral`, `maze`, `floating`, `flooded`, `sanddunes`, `snowdunes`,
`nature`, `metro`, `sparse`.

An example — Apocalypse office blocks in mossy and cracked bricks, Chipped's where installed, and asphalt-dark
roads in every style:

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
{ "values": ["minecraft:blackstone"] }
```

How it picks: once per building chunk for buildings (a building's chunks then agree, as they always have), once
per house, shack or shed, once per world for streets — each pick on dice seeded from the world seed, the part and
the place, so the same seed builds the same city. A tag has no weights; to make one block more common than
another in a part, add a weighted [substitute](#block-substitutes) on top.

**Not covered yet:** malls, hospitals, the subway, the vault, bunkers, mines and the smaller industrial lots
(warehouses, silos, gasometers) keep their own fixed looks. Block substitutes reach all of those.

### Palettes by biome (from 7.3)

A per-part palette can also belong to a **biome theme**, so a city in the desert is built of sandstone and one in
the taiga of spruce and stone. Two things make a theme:

1. **A theme file** that names the biomes it covers, in the registry `cityworld/palette_theme`:
   `data/<namespace>/cityworld/palette_theme/<theme>.json`. The file's name is the theme's name.
2. **Per-part palettes under that name**: `cityworld:palette/biome/<theme>/<part>`, the same parts as above
   (`palette/biome/desert/building/wall`, `palette/biome/desert/house/roof`…).

`data/mypack/cityworld/palette_theme/desert.json`
```json
{
  "biomes": ["minecraft:desert", "#c:is_desert", "desert", "dune", "!cold_desert"]
}
```

`data/cityworld/tags/block/palette/biome/desert/building/wall.json`
```json
{ "values": ["minecraft:sandstone", "minecraft:cut_sandstone", "minecraft:smooth_sandstone"] }
```

**The biome list** takes four kinds of entry, mixed freely:

| Entry | Covers |
|---|---|
| `minecraft:desert` | that biome |
| `#c:is_desert` | every biome in that biome tag |
| `desert` | a **word**: every biome, from any mod, with it in its name (`minecraft:desert`, `biomesoplenty:lush_desert`, `terralith:desert_canyon`) |
| `terralith:*`, `*:snowy_*` | a pattern over the whole id; `*` stands for anything |
| `!cold_desert` | **not** these (any of the forms above after the `!`), whatever else names them |

Words are what make one theme reach biome mods nobody listed: `desert` and `dune` cover most deserts there are.
A word matches anywhere in the name, so prefer a pattern for a short one (`*:ice_*` rather than `ice`, which is
also in `rice_paddy`).

**When two themes name the same biome**, a theme that lists its **exact id** has it. Otherwise (tags, words and
patterns count the same) the theme with the higher `"priority"` — a number in the theme file, default 0 — then the
first file by id. So a broad word never takes a biome another theme lists by id, and of two broad themes the
priority says which is the more particular (`frozen` over `mountain` for an icy peak).

Other fields: `"theme": "desert"` gives the theme's name when the file is called something else — which is how a
second pack **adds biomes to a theme it does not own**, without replacing that theme's file:

`data/otherpack/cityworld/palette_theme/my_extra_deserts.json`
```json
{ "theme": "desert", "biomes": ["mymod:scorched_flats"] }
```

**How a building reads it.** A part is looked up in this order, and the first palette that has any block in it is
used: the building's biome theme (`palette/biome/<theme>/<part>`), then the style's (`palette/<style>/<part>`),
then the general one (`palette/<part>`), then CityWorld's own choice. A theme may fill only some parts; the rest
fall through. **One building, one theme:** the theme is that of the chunk the building was begun in, and all its
chunks follow it, so a building on a biome's edge is never half of each. Streets do not change with the biome
(they are one pick for the whole world).

**Which biome.** On CityWorld's own land, the biome under the building. On **vanilla land**, the biome at the
centre of the building's city, as a vanilla village takes its type from the biome at its centre: one city, one
look. The ruined Nether twin follows the overworld it copies; the End has no themes.

CityWorld ships **no themes**: without a pack nothing here is read and no building changes. The
[Biome Palettes add-on](https://www.curseforge.com/projects/1826195) is ten
of them (desert, badlands, savanna, tropical, swamp, boreal, frozen, coastal, mountain, blossom) covering
vanilla's biomes and those of the biome mods by word and tag; it is also the example to copy. To see which
theme every installed biome gets, start the game with `-Dcityworld.diagnostics=true` and read the
`CityWorld palette themes:` lines in the log. In game, F3 shows the theme of the chunk you stand in.

A [schematic](Custom-Schematics) can be limited to biomes in the same words: `Biome: desert, badlands` in its
`.yml`.

### A look for one world type, and palettes by district (from 7.4)

Two more places a part's palette can come from, for a mod or pack that adds **a world type with its own look**
(the worked example is the CityWorld: Cyberpunk mod).

**A look.** A world's settings entry names its look, and its buildings read that look's tags before any other:

```json
"world": { "look": "cyberpunk" }
```

`data/cityworld/tags/block/palette/look/cyberpunk/building/wall.json`:

```json
{ "replace": false, "values": ["mymod:dark_metal_panel", "minecraft:deepslate_bricks", "minecraft:gray_concrete"] }
```

Only worlds whose settings name the look read it, so a Modern world on the same install is untouched. Ship a
world preset whose overworld is CityWorld's generator with your settings entry (copy
`data/cityworld/worldgen/world_preset/city.json`, change `"settings"`, list it in
`data/minecraft/tags/worldgen/world_preset/normal.json`) and the look arrives as a world type of its own. The name is
lower-case letters, digits, `_`, `-` and `.`. The same name keeps a [spawn](#putting-anything-in-the-city-spawns-from-70)
file to that world type: list it under the file's `styles`.

**The Customize button for it.** CityWorld's Customize screen is attached to its own world types. A mod's world
type gets it by saying so in its `neoforge.mods.toml` (a declaration, not code, so a data-only mod can too):

```toml
[modproperties.mymod]
cityworld_customize = "mymod:my_world_type"
```

A list of names does for several. The screen opens on the settings the world type names, and the Style row is
held: a change of style would load that style's settings in place of yours. (A datapack dropped in a world's
folder has no `mods.toml` and so cannot ask; its world type is made as it is written.)

**Every other pool, for the look.** A world that names a look also reads that look's copy of any block pool
before the shared one: `data/cityworld/tags/block/look/<look>/<the pool's path>.json`. So
`look/cyberpunk/fittings/fence` is that world's fences, `look/cyberpunk/light/street_lamp` its street lamps,
`look/cyberpunk/furniture/chair` its chairs, and so on for every pool on this page (`fittings/*`, `light/*`,
`furniture/*`, `decor/*`, `farm/*`, `build/*`). An empty or missing copy falls back to the shared pool, so a
look only names what it changes.

**And for a district.** While a chunk is being drawn, a pool is read first from the copy for the district the chunk
stands in: `data/cityworld/tags/block/look/<look>/district/<district>/<the pool's path>.json` in a world that names
the look, then `data/cityworld/tags/block/district/<district>/<the pool's path>.json` in any world, then the look's
copy, then the shared pool. So `look/cyberpunk/district/highrise/furniture/desk` is the desks of that world's
towers and `look/cyberpunk/district/lowrise/furniture/desk` those of its sprawl. The district names are the
palettes' (below). A copy may name the pool it stands in for (`"#cityworld:decor/floor"`) to add to it rather
than replace it. A pool a lot picks while it is being planned (its fence, its door) has no district yet and reads
the look's copy.

**Block swaps, for the look.** The [`cityworld:substitute`](#block-substitutes) data map swaps a block in every
world; a `look_swap` file swaps it only in worlds that name the look. It is the catch-all: CityWorld stands many
small things from a block it names itself (a sign's post, an aerial, a pit prop), and a look that wants no wood
says so once. `data/<namespace>/cityworld/look_swap/<any name>.json`:

```json
{ "look": "cyberpunk",
  "swaps": { "minecraft:spruce_fence": "mymod:steel_post",
             "minecraft:oak_fence": [ { "block": "mymod:steel_post", "weight": 3 }, { "block": "mymod:rusty_post" } ] } }
```

A value is a block id or a weighted list, as a substitute's `with`; properties both blocks share carry over, so a
fence swapped for another fence stays joined up. Several files may name one look. A look's swap wins over the
shared substitute for the same block.

A second map, **`joined`**, of the same form, is for a block that stands in a run: one CityWorld places joined to
a neighbour (a fence, bars or a pane with a side set), and a fence, gate, wall or pane of a schematic with another
beside it. A block with an entry there takes it when it is part of a run and its `swaps` entry only when it
stands alone:

```json
{ "look": "cyberpunk",
  "swaps":  { "minecraft:oak_fence": "mymod:steel_post" },
  "joined": { "minecraft:oak_fence": "mymod:chain_link_fence" } }
```

A lone fence post becomes a steel post and a railing a chain link fence. Without it, a swap to a block that joins
nothing breaks every railing and pen a schematic was built with.

**A district.** Any palette can also be given for one district, so the towers downtown and the houses at the edge
are built differently: `palette/district/<district>/<part>` for every world, or
`palette/look/<look>/district/<district>/<part>` inside a look. The districts are `highrise`, `midrise`, `lowrise`, `shopping` (dealt only by `cities.districtMix`),
`municipal`, `industrial`, `construction`, `neighborhood`, `farm`, `park`, `outland` and `nature`.

`data/cityworld/tags/block/palette/look/cyberpunk/district/highrise/building/window.json`:

```json
{ "replace": false, "values": ["mymod:corporate_glass", "mymod:smoked_glass"] }
```

**The order a part is read in**, first filled tag wins: the world's look for the district, the world's look, the
building's biome theme, the district, the style, the general palette. A world that names a look is a look of its
own, so it comes before a biome theme. Street parts (`street/*`) are one pick per world: they read the look, then
the style, then the general palette. As with every palette, an empty part changes nothing.

### Names on buildings: sign styles (from 8.2)

`data/<ns>/cityworld/sign_style/<name>.json` (registry `cityworld:sign_style`) says how a building's name is lettered:
`kinds` (a kind of building, or `homes`, `business`, `trade`, `works`, `civic`), `districts`, `looks`, `weight`,
`district_weights`, `form` (`letters`, `board`, `plaque`), `colors`, `backgrounds`, `bold`, `italic`, `upper`, `shadow`,
`lit` (`always`, `never`, `some`), `font` (`{id, advance}`), `spacing`, `size` (makes this style's letters larger or smaller than a sign's size says), `rounded` (`some`, `always`, `never`: whether its board has stepped corners; `some` leaves it to the world's setting) and `sizes` (a list of `small`, `normal`, `large`: the only sizes this style comes in; left out, all, though a board is never large). The names themselves are lists in the
world's language file ("A world is written in a language"); a look's own are `look/<look>/buildingNames.<kind>` there.
The settings are `cities.lots.signs`.

Two kinds are a subway station's: `subway` (over its way in) and `platform` (the boards on its platforms), and two a
railway station's: `railway` (over its door) and `railway_platform`; all four are the group `transit`. A railway station's
are always boards, one colour for a whole station: give both kinds the same `backgrounds`. What is over its door is the
list `buildingNames.railway` of a language file, with `{station}` for the place's name. A colour may be the word `line`:
the colour of a subway station's line. A style of the form `desk` is a **name plate
on a desk**: its `kinds` are `reception`, `executive` and `office` (or the group `desk`), its `backgrounds` the face, and
`body` the block the plate itself is made of (`"minecraft:gold_block"`). What the plates say are the lists
`deskPlates.<kind>` of a language file (beside the three kinds above, the offices of a public building have lists of their
own: `mayor`, `judge`, `teacher`, `school`, `court`, `city_hall`, `library`): `{given}` and `{surname}` are a person's name, and a line break sets a small second
line under the first.

### Zones: a look by place (from 7.7)

A look need not be a whole world's. A **zone** is a stretch of a world, whole districts of it (on vanilla land a
whole city), that is drawn in a look of its own. One small file declares it,
`data/<namespace>/cityworld/zone/<name>.json`:

```json
{ "look": "fire_nation", "weight": 1 }
```

Inside the zone **everything a look selects is read for that look**, exactly as if the world's settings named it:
its palettes (`palette/look/fire_nation/building/wall`, and by district under it), its copy of every block pool
(`look/fire_nation/furniture/chair`, `look/fire_nation/light/street_lamp`), its block swaps, and every building
kind, schematic, room, spawn, shop kind, wrap and flying craft that lists it under `looks`. Outside the zone none of
that is used, so the zones of two packs do not leak into each other, nor into a world's own look.

| Key | Default | What it does |
|---|---|---|
| `look` | the world's own | The look this zone is drawn in. Lower-case letters, digits, `_`, `-` and `.`. |
| `state` | as the world is | `standing` (as built, nothing overgrown), `abandoned` (as built, overgrown, nobody home) or `ruined` (decayed and overgrown, with what an Apocalypse brings). Left out, the world's own settings decide, as anywhere. |
| `weight` | `0` | The zone's share of any world whose settings name no mix of their own (`zones.mix`). 0: only a world that names it has it. |

A world's settings choose which zones it has, how big and what they follow (`zones`: `mix`, `size`, `by`; see
Configuring CityWorld). A pack that gives its zones weights needs no settings at all: installed, every new CityWorld
and Apocalypse world is dealt into them. CityWorld's own three zones, `cityworld:standing`, `cityworld:abandoned`
and `cityworld:ruined`, have a state and no look; a file of the same id replaces one.

**Themed cities.** On vanilla land (Land: vanilla, cities apart) a zone is a whole city, so three zone files and
three looks make every city an earth, fire or water city, each to its last house. On CityWorld's own land zones
are patches of districts `zones.size` across: big ones (`"size": 12`) make countries of elves, dwarves and orcs.

**Check:** F3 names the zone you stand in and its look. `-Dcityworld.probe=survey:zones` on a dev server prints
the map of them without generating a chunk.

### Kinds of road (from 8.0)

Until 8.0 a world had one road: one surface, one line and one pavement, on every street. A **road kind** says what
a road is made of *somewhere*: in a district, on a main road or a side street, in a world style, a look or a zone.
One file a kind, `data/<namespace>/cityworld/road/<name>.json`:

```json
{
  "where": { "tiers": ["side"], "districts": ["farm"], "styles": ["modern", "apocalypse"] },
  "surface": { "minecraft:coarse_dirt": 5, "minecraft:rooted_dirt": 2 },
  "sidewalk": "minecraft:grass_block",
  "bridge": "minecraft:spruce_slab",
  "bridge_rail": "minecraft:spruce_fence",
  "markings": false, "lamps": false, "signals": false
}
```

**Where** (every list is "any" when left out or empty):

| Key | What it matches |
|---|---|
| `tiers` | `main`, `side` or (from 8.0) `highway`. The street grid has a main road every few lines (`roads.kinds.mainSpacing`, 3 by default, moved about by the seed), the same on both axes; a junction is main if either of its streets is, and so is the street a highway leaves a city by. A street that runs through a tunnel or over water is a main road for its whole length in that platmap (and so is one that leaves the platmap with a hill or the sea within three chunks), so a track is not what leads to a bridge. Everything else is a side street. From 8.0 one main road in every `roads.kinds.highwayEvery` (3) is a `highway`: a kind that names `highway` is chosen for it before one that names `main`, and where none names it a highway is a main road. |
| `districts` | The district the road runs through, by the names palettes use: `highrise`, `midrise`, `lowrise`, `municipal`, `industrial`, `construction`, `neighborhood`, `shopping`, `park`, `farm`, `nature`, `outland`, `roundabout`, `astral`. |
| `styles` | The world's style (`modern`, `apocalypse`, `classic`, `flooded`, `metro`, `sparse`, `destroyed`, ...); inside a zone, the style the zone is drawn in. |
| `looks` | The look in force: the world's (`world.look`) or the zone's. |
| `states` | A zone's state: `standing`, `abandoned`, `ruined`. |
| `land` | `cityworld` (CityWorld's own land), `vanilla` (cities on vanilla land) or `any`. |
| `biomes` | From 8.0: the biome the road chunk stands in, named as a palette theme names biomes: exact ids, `#tags`, words found in the id, `!` to take one back out (`["#c:is_desert", "desert", "dune", "beach", "!snowy"]`). The way to make a track sandstone where the ground is sand. |

Of the kinds that fit a road, **the ones that ask for most win**: a kind that names a look beats one that names a
state, then a biome, then a style, then a district, then a tier. Among equals one is drawn by `weight` (1 unless set), the same
for a whole district, so a district's side streets match each other.

**What it is made of** (every part is optional; a part left out is the world's own, as it always was):

| Key | What it is |
|---|---|
| `surface` | The roadway. A block (`"minecraft:andesite"`), a tag (`"#yourpack:roads/cobbles"`: one block of it for the whole world) or a map of blocks to weights, laid cell by cell as a mix. Do not use gravel or sand: a road has sewers, bridges and tunnels under it. |
| `sidewalk` | The pavement beside it: a block or a tag. A slab makes slab pavements, and the bridge's too. |
| `lines` | The centre line and crossings, where no road mod draws them. |
| `bridge`, `bridge_rail` | The deck (a slab) and the rail of a bridge on this road. |
| `markings` | `false`: no centre line, crossings, manholes in the line, or a road mod's kerb lip. A track. |
| `lamps` | `false`: no street lamps (and no street-name signs, which hang on them). |
| `signals` | `false`: no traffic lights at its junctions. |
| `width` | From 8.0: the roadway in blocks, 4 to 10 (10 when left out: the road every world had; an odd number is the next even one). A narrower road lies in the middle of the street and leaves a verge each side, between the kerb and the pavement. |
| `verge` | From 8.0: what a narrow road's verge is made of: a block, a tag or a mix, as `surface`. Grass when left out. |
| `median` | From 8.0: a strip down the middle that makes the road a dual carriageway: `{ "width": 2, "block": "minecraft:grass_block", "rail": "minecraft:stone_brick_wall", "lamps": true }`. `width` 2 or 4 cells (an odd number is rounded up), `block` a block, a tag or a mix (grass when left out) laid level with the road, `rail` a block standing on it (none when left out), `lamps` a lamp post in the median in every chunk (true when left out). |
| `parking` | From 8.0: what a car park or a drive that opens onto this road is paved in: a block, a tag or a mix, as `surface`. Left out: the paved blocks of `surface` (those not in `#cityworld:road/unpaved`), by their weights; and where that leaves nothing (a dirt track), or the kind names no surface, the world's own paving, as every car park was before 8.0. |

With Macaw's Roads or Ultimate Car Mod installed, a kind whose surface is one of that mod's blocks is marked with
that block's own lines and crossings; any other surface is marked with `lines`. The mod's road signs stand along
every road either way.

**Narrow roads (from 8.0).** The street is always sixteen blocks from building line to building line: three of
pavement each side and ten between them. A kind with `"width": 6` uses the middle six of the ten as roadway and
lays two of verge each side, level with the roadway (so the only step is the pavement's own half block). A straight stretch keeps its own width from end to end. At a
junction, a bend or a dead end each road keeps its width up to the junction's middle, the middle is as wide as the
widest road into it, and the pavement steps out to a narrow road's kerb where its crossing is. A bridge, a tunnel,
a roundabout and a street on a deck over water keep the full ten: there a kind gives materials only. A drive into
a car park or a house plot crosses the verge. Cars are parked at the kerb only where the roadway is 8 or more; a
boulevard's trees stand in the verge; a spawn file's `sidewalk` spot is never on a verge, and its `roadway:a-b`
band is cut to the roadway there is (`roadway:3-3` is still the cell at the kerb).

**Wide roads and dual carriageways (from 8.0).** `width` may be 12 or 14: the roadway then takes a cell or two
from each pavement (14 leaves one cell a side, the shoulder, made of the kind's `sidewalk`). With a `median` the
road is two carriageways, each with a lane line down its middle where the kind has `markings`. Both are drawn only
where the road runs straight on the plain street: at a junction, a bend, a dead end, in a tunnel and on a bridge
the road is the street of ten, and the last cells of the wide road narrow to meet it (ten wide for two blocks,
twelve for three, the median beginning after that). A wide road has no kerb parking, boulevard trees, utility
poles or road signs, and its lamps are the median's.

**Car parks, drives and highways (from 8.0).** A car park is paved as the road it opens onto. Of the roads beside
it (beside any chunk of it: a car park of several chunks is one surface) the one that counts most is the one: a
highway, then a main road, then a side street, the wider roadway first, then the one furthest north, then west.
It takes that kind's `parking`, or else the paved part of its `surface`: the blocks of it that are not in
`#cityworld:road/unpaved` (out of the box `#minecraft:mineable/shovel`: dirt, a dirt path, coarse dirt, gravel,
sand, mud), keeping their weights and laid cell by cell as the road is. So a car park off an industrial road is its
concrete, one off a construction site's road is its concrete and packed mud without the coarse dirt, and one off a
farm track (all dirt path) is the world's paving. The bay lines stay white. A multi-storey car park is paved so on
the ground and on every deck. A building's drive out to the street is paved as the road it leads to (a building
with drives onto two roads paves each as its own road). To have a dirt track's car parks gravel, say so:

```json
{
  "where": { "tiers": ["side"], "districts": ["farm"] },
  "surface": "minecraft:dirt_path",
  "parking": "minecraft:gravel"
}
```

To take a block out of (or put one into) what counts as unpaved, a pack edits the tag
`data/cityworld/tags/block/road/unpaved.json` (with `"replace": false` and a `remove` list to take one out).

**On vanilla land, the highways between cities** take their deck from the road kind for the `highway` tier (or,
where none names `highway`, `main`) in the `outland` district, with `land` `vanilla` or `any`, by the land's own
biome under the road. Only `surface` and `lines` are used. The surface must be blocks that each have a slab of
their own (`minecraft:smooth_sandstone` has `smooth_sandstone_slab`; red concrete has none): the deck climbs in
half blocks on that slab, and a kind whose surface has a block with no slab leaves the deck as it was. A road mod's
surface (Macaw's Roads) or a pack's `street/surface` palette still decide the deck first, and a pack's
`street/lines` palette the dashes. The kind is asked once every 16 blocks along the road, and a stretch shorter than
48 blocks takes the kind of the road either side of it, so where a highway runs along the edge of a desert the deck
changes from one to the other once, square across the whole road, not in patches. CityWorld's own `highway`,
`desert_highway` and `badlands_highway` name no surface, so out of the box a deck is `cities.highways.surface`
(cobbled deepslate) everywhere, as before. A pack that wants sandstone highways in the desert:

```json
{
  "where": { "tiers": ["highway"], "districts": ["outland"], "land": "vanilla",
             "biomes": ["#c:is_desert", "desert", "!snowy"] },
  "surface": "minecraft:smooth_sandstone"
}
```

**Check:** `-Dcityworld.probe=survey:parking` on a dev server (with `-Dcityworld.probe.cells` and
`-Dcityworld.probe.at`) prints, without generating a chunk, every car park chunk with the road it goes by and what
it is paved in, every building's drive that is paved and what in, and each highway's deck as runs of one kind
along it with where each begins.

**A pavement level with the road (`flush`, from 8.0).** A town's pavement is a step above the roadway. A kind
whose `sidewalk` is ground rather than paving (grass, sand) can say `"flush": true`: its pavement then lies at the
road's own height, and the lamps, signs and poles along it stand one block lower with it. Like a width, it is
for the plain street only: a bridge, a tunnel, a roundabout and a deck over water keep their step, and in a
tunnel and on a deck a `flush` kind's ground pavement gives way to the world's own paving.

**A look's own streets come first.** A pack that fills `palette/look/<look>/street/surface` (or `lines`,
`sidewalk`, `bridge`, `bridge_rail`) has said what its world's roads are; a kind that does not name that look
leaves that part alone. To vary roads inside a look, write kinds with `"looks": ["<look>"]`.

**CityWorld's own kinds** (in `data/cityworld/cityworld/road/`, for the Modern, Apocalypse, Classic, Flooded,
Metro, Sparse and Destroyed styles): `farm_track` and `country_track` (dirt tracks 6 wide with grass verges on the side
streets of farmland and the wild: the first all dirt path, the second a mix of coarse and rooted dirt. Not the two
together: a dirt path is a little lower than a whole block, and the game shades every whole block beside one, so
a mix of them looks like a chequerboard. Nor plain dirt, which the verge's grass grows over), `farm_road` and `country_road` (the main roads there: paved, 8 wide, with grass
verges), `lane` (a housing district's side streets: 6 wide, grass verges, no markings), `industrial_road` and
`industrial_yard_road` (concrete), `construction_road` (half laid) and `park_drive`
(stone, 6 wide), and `highway` (the highway tier through farmland and the wild: 14 wide with a grass median and
shoulders; `desert_highway` and `badlands_highway` where the ground is sand). The tracks and the country roads have a grass edge level with the road (`flush`). In a desert or on
a beach `desert_track`, `desert_road` and `desert_lane` take their place (a sandstone track, sand edges and
verges), and in badlands `badlands_track`, `badlands_road` and `badlands_lane` (red sandstone, red sand). Highrise, midrise,
lowrise, municipal and shopping districts keep the world's own road. A file of the same id replaces one of these;
`{ "where": { "districts": ["nowhere"] } }` switches one off.

**Only worlds made with 8.0 or later lay road kinds** (an older world's unexplored chunks keep its one road, so
no street changes halfway along). A world's settings can say either way: `"roads": {"kinds": {"enabled": false}}`
(Customize: **Road styles: One road**).

**Check:** F3 shows `road kind cityworld:farm_track (side)` as you stand on one, or just the tier where the
world's own road is laid. `-Dcityworld.probe=survey:roads` on a dev server prints the map of them without
generating a chunk.

### Station kinds (from 8.0)

A railway station (vanilla land, `cities.railways.enabled`) is built from a **station kind**: a file in
`data/<namespace>/cityworld/station/<name>.json`. CityWorld ships seven in `data/cityworld/cityworld/station/`:
`halt`, `town_station`, `city_terminus`, `desert_station`, `desert_halt`, `badlands_station`, `badlands_halt`.

**Which kind a station gets.** Every kind whose `where` fits the station is a candidate; the ones that ask for the
most win (a look counts 32, biomes 8, styles 4, a size 2, tracks 1, ends 1), and among equals one is drawn by
`weight`, by the world's seed and the station's place, so it is the same every time.

| `where` field | Meaning | Left out |
|---|---|---|
| `min_districts`, `max_districts` | the city's width in districts (default cities are 2 to 4) | any size |
| `tracks` | `[1]`, `[2]` or both: the line's tracks | either |
| `ends` | `["terminus"]`, `["through"]`: whether the line ends at this station (today every station is a terminus) | either |
| `biomes` | as a road kind's: biome ids, `#tags`, words found in the id, `!word` to exclude; the land's own biome where the station stands (a city's own biome may differ) | any biome |
| `styles` | world styles (`modern`, `apocalypse`, ...) | any |
| `looks` | the world's or the zone's look | any |

`weight` (default 1): the share among equals. **`"weight": 0` takes a kind out**: to remove a built-in kind, ship a
file of the same name with only that in it; to change one, ship the whole file again under the same name.

**The parts.** Every part and every block may be left out; a block left out is CityWorld's own for that part. A block
is an id, or a `#tag` (one block of the tag for the kind; an empty tag falls back without a warning, which is how to
name a mod's block that may not be installed). Where the table says *mix* it may also be a map of ids to weights,
laid block by block.

| Part | Fields |
|---|---|
| `platform` | `surface` (mix), `edge` (the strip beside the track), `base` (what it stands on, down to the ground), `head` (true: a platform across the end of the line behind the buffers, joining the two side platforms) |
| `canopy` | `type`: `none`, `flat` (a roof on posts), `pitched` (a gabled one), `shed` (a glazed train shed over tracks and platforms); `length` (4 to 40, centred on the building), `roof`, `posts`, `post_every` (3 to 16), and for a shed `frame` and `glass` |
| `building` | `type`: `none`, `shelter` (an open-fronted hut with a bench), `house` (a station building: waiting room, ticket office, a door to the platform and one to the forecourt); `length` (5 to 36), `depth` (2 to 9), `height` (3 to 6); `walls` (mix), `base`, `trim` (corners), `floor` (mix), `ceiling`, `roof` (`pitched` or `flat`), `roof_block`, `roof_stairs`, `roof_slab`, `windows`, `door` (left out: an open doorway), `clock` (true), `rooms` (true: furnished) |
| `forecourt` | `depth` (0 to 8; 0: none), `surface` (mix), `edge`, `lamps`, `benches` |
| `footbridge` | between the two platforms of a double line. `type`: `none`, `crossing` (boards across the rails), `open`, `covered`; `deck`, `stairs`, `rail`, `roof` |
| `fittings` | `lamp`, `lamp_post`, `lamp_every` (0: no platform lamps), `bench`, `sign`, `buffer` |

A kind's platform is always the station's 40 blocks; a building longer than the platform is cut to it. Under a train
shed the building's roof is flat and there is no footbridge (walk round by the head platform).

**An example**: a small timber station for snowy places, `data/mypack/cityworld/station/snow_station.json`:

```json
{
  "where": { "max_districts": 3, "biomes": ["#minecraft:is_taiga", "snowy", "frozen"] },
  "weight": 1,
  "platform": { "surface": "minecraft:spruce_planks", "edge": "minecraft:stripped_spruce_wood", "base": "minecraft:cobblestone" },
  "canopy": { "type": "pitched", "length": 16, "roof": "minecraft:spruce_slab", "posts": "minecraft:spruce_fence", "post_every": 4 },
  "building": {
    "type": "house", "length": 11, "depth": 6, "height": 4,
    "walls": { "minecraft:spruce_planks": 4, "minecraft:stripped_spruce_wood": 1 },
    "base": "minecraft:cobblestone", "trim": "minecraft:spruce_log", "floor": "minecraft:spruce_planks",
    "roof": "pitched", "roof_block": "minecraft:dark_oak_planks", "roof_stairs": "minecraft:dark_oak_stairs",
    "roof_slab": "minecraft:dark_oak_slab", "windows": "minecraft:glass_pane", "door": "minecraft:spruce_door",
    "clock": false, "rooms": true
  },
  "forecourt": { "depth": 4, "surface": "minecraft:cobblestone", "edge": "minecraft:mossy_cobblestone", "lamps": true, "benches": true },
  "footbridge": { "type": "covered", "deck": "minecraft:spruce_planks", "stairs": "minecraft:spruce_stairs", "rail": "minecraft:spruce_fence", "roof": "minecraft:spruce_slab" },
  "fittings": { "lamp": "minecraft:lantern", "lamp_post": "minecraft:spruce_fence", "lamp_every": 8, "bench": "minecraft:spruce_stairs", "sign": "minecraft:spruce_sign", "buffer": "minecraft:spruce_log" }
}
```

Taking the built-in halt out, `data/mypack/cityworld/station/halt.json` in namespace `cityworld`
(`data/cityworld/cityworld/station/halt.json` in your pack):

```json
{ "weight": 0 }
```

**Rooms.** A station building's rooms are furnished by CityWorld from the furniture pools. A room file may take a
room instead: give it `"for": ["railway/waiting_room"]`, `["railway/ticket_office"]` or `["railway"]` (either).
CityWorld's own furnishing weighs 3 against the files offered.

All of the built-in kinds' blocks exist from Minecraft 1.20.1. A level crossing's stop lines are drawn in the world's `street/lines` palette.

### The railway viaduct and its arches (from 8.0)

On CityWorld's own land with `roads.kinds.railways` on, a line through a town runs on a brick viaduct with a unit in each arch.

Block tags (all in `data/cityworld/tags/block/rail/`; a pack adds to them or replaces them, and a look or a
district's palette may carry its own copy as for any `build/*` pool):

| Tag | What it is | As shipped |
|---|---|---|
| `#cityworld:rail/viaduct_brick` | The viaduct's brick. One block is chosen for each run of viaduct; its stairs, wall and slab are found by name (`<name>_stairs`, `_wall`, `_slab`; a block ending in `bricks` loses the `s`), and stone brick is used for any of the three it lacks. | bricks, mud bricks |
| `#cityworld:rail/viaduct_girder` | The plate girders of a span over a street or over another line. | gray concrete, polished deepslate |
| `#cityworld:rail/bed` | From 8.2: what the rails lie on, along a railway of CityWorld's own land and in the subway. The first block of the pool, for the whole world (a look's copy for that look's worlds). A whole block that stays where it is put. | empty: gravel |
| `#cityworld:rail/arch_footway` | The paving of the footway, of an open arch's floor and of a station's square. | smooth stone, polished andesite, stone bricks |
| `#cityworld:rail/arch_shutter` | A roller shutter. | blue and cyan terracotta, light gray and gray concrete |
| `#cityworld:rail/industrial_fence` | The line's edge through an industrial district: a fence two blocks high along a line on the ground (in place of the hedge), and the parapet of the viaduct. One kind is chosen for each district. A fence, a pane or a wall is joined along the line; any other block (a sheet of metal, a chain-link panel that is a whole block) stands as it is. | iron bars, and everything in `#cityworld:fittings/site_fence` (with Macaw's Fences: the panelled, mesh, expanded mesh, bastion and fortress metal fences) |
| `#cityworld:rail/industrial_panel` | A panel in that fence now and then (a graffiti block, a hoarding), on a line on the ground. How often: `roads.kinds.railways.panelEvery`. | empty: nothing until a pack fills it |
| `#cityworld:rail/arch_machine` | The machines of a machine shop in an arch of an industrial district: four along the back wall and two down one side, each turned to face the door where the block has a facing. | blast furnace, stonecutter, grindstone, anvil, smithing table, piston, dropper |

A unit's floor is from `#cityworld:build/planks`, its doors from `#cityworld:fittings/store_door` (shop, office)
and `#cityworld:fittings/industrial_door` (workshop, lock-up), a shop's board from `#cityworld:build/terracotta`.

Inside a unit, in this order:

1. **A room file** offered for `arch/shop`, `arch/office`, `arch/workshop` or `arch/lockup` (the `uses` of a
   file in `data/<namespace>/cityworld/room/`). The room is 6 by 6 and 3 high (the arch rises to 5 in the
   middle); the door is in the front wall. Our own furnishing weighs 3 against a file's `weight`.
   In an industrial district a machine shop asks for `arch/machine_shop` first and then `arch/workshop`, and a
   store for `arch/storage` first and then `arch/lockup`.
2. **A shop** is then fitted as every shop is: the trade's shop kind where a pack defines one (counter, wares,
   stock table, keeper), else the trade's job block; a till from `#cityworld:shop/till`; a barrel of stock from
   `cityworld:chests/shop_<trade>`; wares along the side walls from `#cityworld:shop/<trade>/wares` and
   `#cityworld:shop/wares` where a mod fills them, else shelves. An office is furnished as a study
   (`Furniture.study`: the desk, chair, shelf and lamp pools). A workshop has job-site benches and a barrel
   from `chests/woodworks` or `chests/stoneworks`; a lock-up barrels and a chest from `chests/storage_shed`.

A station on this railway uses the station kinds described under "Station kinds (from 8.0)" with no new field:
it is dealt as a three-district city's station, or a four-district city's where its district's subway
station is within three chunks of it. A kind's building and forecourt stand at the street and its platforms on
the viaduct; a kind needs nothing changed for that.

### Biome pools

These biome tags decide which biomes CityWorld places by a route other than its own climate lookup. They
ship with Biomes O' Plenty ids marked optional, so they cost nothing without it — and any biome mod can be
added the same way.

| Tag | What it does |
|---|---|
| `cityworld:cave_pool` | Biomes placed **underground**, as patches, with their own decoration. |
| `cityworld:surface_pool` | Biomes given a share of surface cells **outright**, for biomes the climate lookup would never choose. |
| `cityworld:shore_pool` | Beach variants that may **stand in for CityWorld's own beach** where the terrain says shore. |
| `cityworld:ocean_pool` | Ocean variants that may stand in for CityWorld's own ocean and deep ocean. Ships empty (BoP adds no overworld oceans). |
| `cityworld:nether_pool` | The biomes of the ruined-city Nether. Ships as `#minecraft:is_nether` and `#c:is_nether`, so a mod's Nether biomes join by themselves. |
| `cityworld:ground/<kind>` | Which biomes get which ground: `gravel`, `sand`, `red_sand`, `stone`, `podzol`, `coarse_dirt`, `terracotta`, `basalt`, `mud`. Checked before the built-in answers. For any other block, use the `ground` data map ([below](#biome-ground)). |

The surface and shore pools exist because some biomes cannot win a climate lookup at all: they overlap
CityWorld's climate on every axis and still never sit nearest, so no amount of widening or
`moddedBiomeShare` reaches them. Listing one hands it ground directly. Patches still respect the
temperature and humidity that biome declared for itself, so a bog will not appear in a desert.

### Furniture

CityWorld furnishes rooms from **role tags** — "something to sit on", "something to eat at" — so a
furniture mod appears in kitchens, dining rooms, lounges, bathrooms and studies without CityWorld
knowing anything about it.

| Tag | Used for |
|---|---|
| `cityworld:furniture/chair` | dining chairs, desk chairs, stools |
| `cityworld:furniture/table` | dining tables, coffee tables |
| `cityworld:furniture/sofa` | lounge seating runs |
| `cityworld:furniture/desk` | studies |
| `cityworld:furniture/counter` | kitchen counter runs |
| `cityworld:furniture/cabinet` `…/drawer` `…/wardrobe` | storage |
| `cityworld:furniture/sink` | kitchen sinks, bathroom basins |
| `cityworld:furniture/bath` `…/toilet` | bathrooms |
| `cityworld:furniture/bookshelf` `…/lamp` | studies and lounges |
| `cityworld:furniture/bed` | bedrooms — ships the sixteen vanilla beds, so modded singles and doubles join one pool |
| `cityworld:furniture/hospital_bed` | from 7.6: a hospital's ward beds, in place of the plain beds. Empty as shipped. A piece of two cells, the second **behind** the first (`"layout": [{}, {"back": 1}]`), with its pillow in the second: CityWorld stands the block at the foot and the head where the plain bed's is. Any other shape is passed over |
| `cityworld:furniture/shelf` | wall shelves at waist height — ships the vanilla `*_shelf` blocks, which are containers and get **stocked** with keepsakes (books, a clock, bottles…); a modded shelf gets something from the surface pool stood on it, and a top-half slab stands in when nothing resolves |
| `cityworld:furniture/floor_lamp` | freestanding (two-tall) floor lamps — the fence-and-lantern is the fallback |
| `cityworld:furniture/crate` `…/stove` `…/fridge` … | warehouses, workshops, kitchens (the appliance and interiors roles) |
| `cityworld:furniture/mailbox` | from 8.2: the letter boxes in the lobby of an apartment block, a bank of up to five against a wall near a street door, facing the room: two high where the wall goes on up, one under a window (a block two high is stood once). Empty as shipped: chiseled bookshelves stand in |
| `cityworld:furniture/washer` | a washing machine against a kitchen's free wall, one kitchen in two (7.4); from 8.2 under the worktop of a big kitchen, or in a flat's bathroom that has a bath — **empty**: Yuushya Townscape's |
| `cityworld:furniture/shower` | from 8.2: a shower, one block or two tall (the upper half by the piece's `layout`) — **empty**: a pressure plate, a tripwire hook and an iron trapdoor stand in |
| `cityworld:furniture/basin` | from 8.2: a bathroom's basin — **empty**: `furniture/sink`, then a cauldron |
| `cityworld:furniture/bathroom_cabinet` | from 8.2: hung on the wall in the block above the basin — **empty**: an open iron trapdoor |
| `cityworld:furniture/towel_rack` | from 8.2: hung on a free wall at head height, by the bath or shower where it can be — **empty**: a white banner |
| `cityworld:furniture/oven_hood` | from 8.2: on the wall, in the third block up over the cooker — **empty**: an upturned polished andesite stair |
| `cityworld:furniture/wall_unit` | from 8.2: a kitchen's upper units, in the third block up — **empty**: an open birch trapdoor |
| `cityworld:furniture/spice_rack` `…/knife_rack` | from 8.2: on the wall behind the worktop — **empty**: none |
| `cityworld:furniture/dryer` | from 8.2: beside the washing machine in a big kitchen, on top of it in a flat's bathroom — **empty**: none |
| `cityworld:furniture/kettle` `…/blender` | from 8.2: on a kitchen's worktop, one of each — **empty**: none |
| `cityworld:furniture/jar` | from 8.2: on a kitchen's worktop, any number — **empty**: a decorated pot or potted fern, when no small appliance is supplied either |
| `cityworld:furniture/partition` | from 8.2: the screens between an office's cubicles — **empty**: two stained glass panes high |
| `cityworld:furniture/meeting_table` | from 8.2: the table of a meeting room or boardroom, laid in a run — **empty**: the `table` pool, then slabs |
| `cityworld:furniture/whiteboard` | from 8.2: hung at head height on a meeting room's end wall, two side by side; only a thin piece is used — **empty**: none |
| `cityworld:furniture/moving_box` | from 8.2: a packing box in a building to let, on the floor or on a crate; its whole-number states (how many, which way) are thrown — **empty**: crates (`furniture/crate`), barrels and plain wooden cases |
| `cityworld:furniture/water_cooler` | from 8.2: on an office floor — **empty**: a cauldron |
| `cityworld:furniture/photocopier` | from 8.2: on an office floor — **empty**: quartz under a grey carpet |
| `cityworld:furniture/filing_cabinet` | from 8.2: an office's filing cabinets, two or three side by side against a wall and in private offices, one high or two — **empty**: the `cabinet` and `drawer` pools, then barrels and bookshelves |
| `cityworld:furniture/desk_phone` | from 8.2: on the desk top beside a worker's own, and on a reception desk — **empty**: none |
| `cityworld:furniture/conference_phone` | from 8.2: in the middle of a meeting table — **empty**: none |
| `cityworld:furniture/coffee_machine` | from 8.2: on the worktop of an office's tea corner and a lounge's kitchenette — **empty**: a brewing stand |
| `cityworld:furniture/stall_panel` | from 8.2: the wall between two cubicles of an office's washroom, two blocks tall (the upper half by the piece's `layout`), its `facing` the way out of the cubicle — **empty**: quartz or planks, two high |
| `cityworld:furniture/stall_door` | from 8.2: a cubicle's door; it must be a door block. The one whose name matches the panel's is picked (`blue_stall_panel`, `blue_stall_door`) — **empty**: the building's own door |
| `cityworld:furniture/hand_dryer` | from 8.2: hung on the wall at the end of a washroom — **empty**: none |
| `cityworld:furniture/checkout` | from 8.2: a shop's till, on its counter near the door — **empty**: a counter block with a till from `shop/till`, or a quartz stair |
| `cityworld:furniture/goods_shelf` | from 8.2: a shop's rows and walls, and three racks in five of its stock floors; one block high is stood two high — **empty**: crates with a vanilla shelf over them |
| `cityworld:furniture/peg_shelf` | from 8.2: the walls of tool, arms, building and fletching shops — **empty**: as `goods_shelf` |
| `cityworld:furniture/clothes_rail` | from 8.2: the rows of a clothes shop — **empty**: as `goods_shelf`. One two blocks high may stand before a window, as no other tall rack does |
| `cityworld:furniture/chiller` | from 8.2: along the longest wall of a greengrocer, fishmonger or butcher — **empty**: as `goods_shelf` |
| `cityworld:furniture/freezer_cabinet` | from 8.2: an upright freezer in a food shop's rows — **empty**: a chiller |
| `cityworld:furniture/freezer_chest` | from 8.2: a chest freezer a block high, in a row on the floor or under a window — **empty**: as `goods_shelf` |
| `cityworld:furniture/serve_over` | from 8.2: a butcher's or fishmonger's counter with its goods behind glass; a `goods` state of `meat`, `fish` or `dairy` is set to the trade — **empty**: a plain counter |
| `cityworld:furniture/pallet`, `cityworld:furniture/pallet_load` | from 8.2: an empty pallet, and one with a load a block high, on a warehouse's floor and racks — **empty**: a wooden trapdoor for the pallet; crates, barrels and materials |
| `cityworld:furniture/control_desk`, `cityworld:furniture/control_cabinet` | from 8.2: a factory's control room: the desk, and the switch cabinets two blocks high — **empty**: vanilla blocks |
| `cityworld:furniture/conveyor`, `cityworld:furniture/factory_machine` | from 8.2: a factory's belt (it runs the way it faces, its top a full block up) and the machine two blocks high beside it — **empty**: vanilla blocks |

A bathroom's toilet may be **two cells deep** (7.4): a toilet whose cistern is a block of its own (a `layout` cell
behind it, `back: -1`) stands a cell off the wall with the cistern against it. Any piece placed on a wall stands as
far out as its layout reaches behind its own block.

Doors, windows, fences, roofs and street lamps are not furniture; they have their own pools under
**Fittings**, below.

**Fantasy's Furniture is supported as a family, at runtime.** Every one of its sets (Nordic,
Necrolord, and any set its author adds later) registers the same 39 block names, so CityWorld
carries one vocabulary — `chair`, `wardrobe`, `bed_double`, `oven`, with their multi-block layouts —
in `cityworld/furniture_vocabulary/fantasyfurniture.json` inside the jar. At startup CityWorld scans
the block registry for any namespace holding that vocabulary and pools its pieces on the spot, so
**a set CityWorld was never built against still furnishes the city**, a jar carrying two sets is two
namespaces and needs nothing special, and a datapack entry always overrides a derived one. The same
JSON drives `scripts/gen_furniture_tags.py`, which additionally bakes tag files for the sets present
at build time and reports any block name the vocabulary does not know. A set that reshapes a piece
(its `multi_block_index` no longer matching the layout) is skipped with a log line, never placed as a
row of origins; the self-test reports `furniture.setsDetected` and `furniture.setNotes`. Sets do not link to each other in-game (a Nordic sofa will not join a
Necrolord one — the mod's connection logic requires the same block), which is fine: CityWorld picks
one piece per role per room, so a run is always one set. The sets' planks and wool join the building
palettes by themselves (they are tagged `#minecraft:planks` / `#minecraft:wool`); Necrolord's bricks
are only in `#c:stones`, so they are listed in `build/modern_stones` by hand. The Decorations add-on's
tabletop, floor and wall scatter is classified into the decoration pools, with stack heights and
colours randomised per placement.

#### Mod authors: supporting CityWorld from your side

**You do not need us to add your mod.** Ship these two files in your own jar and CityWorld picks your
furniture up the moment both mods are installed. (On **1.20.1** ship only the tag: there a data-map file
in your jar would replace CityWorld's whole `furniture` map — see [Data maps](#data-maps-swapping-blocks-unlit-lights-biome-ground).) Neither file does anything without CityWorld, so
there is no dependency and no harm in shipping them always.

**1. Say what your blocks are.** `data/cityworld/tags/block/furniture/chair.json` in *your* jar:

```json
{
  "replace": false,
  "values": [
    "yourmod:oak_dining_chair",
    "yourmod:birch_dining_chair"
  ]
}
```

`"replace": false` matters — it merges with everyone else's rather than replacing them. Your own block
ids always exist when your mod is loaded, so they need no `"required": false`.

#### 2. Say which way they face

⚠ **This is the part worth reading**, because getting it wrong seats everybody with their back to the
table, and the furniture mods disagree about it — Macaw's disagrees with *itself* between its chairs
and its sofas, Refurbished's facing is the back, Fantasy's is the front.

CityWorld tells a seat **which way its occupant should look**. Your block's `facing` may mean something
different, so declare the difference in `data/cityworld/data_maps/block/furniture.json`:

```json
{
  "replace": false,
  "values": {
    "yourmod:oak_dining_chair": { "facingOffset": 0 }
  }
}
```

`facingOffset` is **how far clockwise to turn the front direction to get the value you want in
`facing`**, in degrees — one of `0`, `90`, `180`, `270`.

- `0` — your `facing` already *is* the direction the piece fronts (the way a sitter looks, the way a
  cabinet's doors open).
- `180` — your `facing` points at the back (very common: backrests, cistern side, the wall side of a
  counter).
- `90` / `270` — your model was authored on a different axis to its blockstate.

To work it out without guessing: find the variant in your blockstate with **no `y` rotation**, look at
where the identifying geometry sits in that model — backrest, door and handle, taps, cistern — and the
front is the opposite side. The offset is the clockwise turn from that front direction to that
variant's `facing` value.

**Every oriented block wants an offset**, not just seats — counters, cabinets, sinks, toilets,
drawers, wardrobes and bookshelves are all placed fronting into the room. Measure per *family*, not
per mod: one of the big mods uses `0` for its classic chair and `180` for its modern chair. Tables
that auto-connect (fence-style booleans) and blocks with no `facing` at all need nothing.

**Two-block furniture** (bed-like — a bath): declare `"parts": 2` in the same entry. CityWorld then
places `type=bottom` at the anchor and `type=head` one cell along `facing`, both halves sharing the
facing value — the vanilla bed contract, with the `type` property found by name so your own
bottom/head enum works.

```json
"yourmod:oak_bath": { "facingOffset": 180, "parts": 2 }
```

**Multi-block furniture of any shape** — a two-tall chair, a 2×3 wardrobe, a 2×2 double bed — is
declared as a `layout`: one entry per cell, relative to the piece's origin and to its **own `facing`
value**. Stand where `facing` points and look back at the piece: `right` is on your right, `back` is
away from you, `up` is up. The list index is the value written into the piece's index property
(`multi_block_index` by default; name yours with `indexProperty`), and a cell can carry `props` of its
own — the way a bed's head differs from its foot. CityWorld places the whole piece or none of it:
every cell must be inside the chunk and empty, and a floor-standing piece never overhangs a hole.

```json
"yourmod:wardrobe": { "layout": [ {}, {"right": 1}, {"up": 1}, {"right": 1, "up": 1},
                                  {"up": 2}, {"right": 1, "up": 2} ] },
"yourmod:double_bed": { "facingOffset": 180, "layout": [
    {"props": {"part": "foot"}}, {"back": -1, "props": {"part": "head"}},
    {"back": -1, "right": -1, "props": {"part": "head"}}, {"right": -1, "props": {"part": "foot"}} ] }
```

Three more optional keys, all per block:

- `props` — property values to set on every placement, by name: a sofa whose *default* state is the
  armless middle piece wants `{"connection": "single"}`.
- `vary` — property names to randomise per placement (deterministically, by position): `["count"]`
  makes a stack of books sometimes one and sometimes three; `["count", "color"]` gives a row of potion
  bottles more than one colour.
- `reconnect: true` — the piece joins others like it. CityWorld has the block work its own shape out from
  its neighbours as it is placed (and the pieces of the same block on its four sides, above and below), in
  any role: a bookcase beside a bookcase, a bench beside a bench, a run of couch. A mod does this itself when
  a block beside one changes, and nothing changes beside a block during generation, so without it a row
  stands as so many separate pieces until a player places something next to it. From 7.4 for every role
  (before it only sofa runs and wall shelves). From 7.6 a piece with one like it beside it is also put on
  Minecraft's own list of blocks to shape again when their chunk is finished, which the game works through in
  the real world before a player is sent the chunk: some mods answer nothing while a chunk is still being made
  (Another Furniture's and CobbleFurnies' sofas stood as single seats side by side). Some pieces stand in a row
  as single pieces all the same (Valhelsia's desks and curtains, [Let's Do] Furniture's sofas and desks, Create:
  Interiors' seats, Another Furniture's curtains): Valhelsia's desk joins only as a player places one beside
  another (read from its code); the others were not looked into. Only say so when your connection logic gives the right
  answer for the `facing` CityWorld writes: the one mod whose couches are offset 270 reconnected into
  corner shapes.
- `top` (from 7.4) — a companion stood in the cell above the piece when that cell is free: a water cooler's
  bottle, a lamp on its table. `{"block": "yourmod:bottle", "props": {...}, "vary": [...], "chance": 0.8}`; it
  turns with the piece, and whether it is there is decided by the cell's position, never by the room's dice, so
  adding one changes nothing else.
- `spread` (from 7.4) — how many cells the piece's model reaches round its own block, every way: `1` for a rug drawn
  three by three from its middle cell. Such a piece is placed once, where all those cells are free, and never once a
  cell (nine rugs each drawn three by three over each other). Needed because a mod may clip its collision to its own
  cell (Yuushya does), so CityWorld cannot tell from the block. A spawn file's block with a `spread` hung on a wall (a picture
  drawn bigger than its block: Yuushya's graffiti) is placed only where the wall stands behind every cell the picture
  covers and those cells are clear in front.
- `weight` (from 7.6) — how often the piece is drawn beside the others of its pools, `1` unless you say (0 to 100;
  `0` leaves it out). A tag has no weights, so a suitcase in six colours is six entries and six times as likely as
  a piece in one: `"weight": 0.25` on each of the six makes the family count as one and a half. The weight belongs
  to the block, so it is the same in every pool the block is in. Give one only to furniture and decoration: an
  entry in this map marks a block as furniture, so never weight a building block of the `build/*` pools this way.

A layout cell may also be drawn in **another block** (from 7.4): `{"right": 1, "block": "yourmod:mattress"}`. It
turns with the piece and is placed with it or not at all, and takes no index (the piece's own cells are numbered
among themselves). Yuushya's beds are a frame with its mattress in the cell to its right, and its cars a front half
with the back half behind it, each three cells high.

Two more things a layout cell can say (from 7.6). **`"turn": 180`** on a cell of another block turns that block
from the piece, in degrees clockwise seen from above: Doomsday Decoration's back half of a car has its `facing` at
the tail and its front half at the nose, so the back half is three cells behind and turned about. And a cell of
**`minecraft:light` at level 0** (`{"up": 1, "block": "minecraft:light", "props": {"level": "0"}}`) holds a cell
that a one-block model is drawn into: a fridge that is one block and two cells high, a cabinet one block and two
wide. The piece then stands only where those cells are free, a placer that asks for something one cell wide is
not handed it, and nothing else is stood in them; the light block is invisible, gives no light at level 0, and a
player's block replaces it.

And one rule for every piece (from 7.4): a **low** piece, whose collision shape tops out under a full block (a
twelve-pixel parcel), is only ever the top of a stack: CityWorld's warehouse stacks, workshop crates and barn
stacks put it last, so nothing stood on it floats.

#### 3. Decoration pools (optional)

Loose decoration is drawn from three placement pools, and you can add to them the same way:

| Tag | Meaning |
|---|---|
| `cityworld:decor/floor` | stands on the ground (potted plants, big vases) |
| `cityworld:decor/surface` | belongs ON a table — CityWorld puts one underneath (table lamps, candles, crockery) |
| `cityworld:decor/wall` | wall-mounted at eye height (sconces, wall lights, paintings, mirrors — two-wide pieces declare a `layout` and run along the wall) |
| `cityworld:decor/hanging_light` | hung in the air cell below a ceiling (lanterns, chandeliers). The game's own `hanging` property is set where the block has it; from 7.4 the block's `props` and `vary` in the furniture map are set too, for a light that is told where it is by a property of its own (`"props": {"face": "ceiling"}`) |
| `cityworld:decor/rug` | the carpets a bedroom or hallway rug is cut from. A rug that is ONE block drawn over the cells round it (the furniture map's `spread`, 7.4) is laid once, where every cell it covers is floor |
| `cityworld:decor/curtain` | curtains at each end of a run of window, inside, at window height and the cell above where the glass goes on, back to the glass, up to six a floor, one floor in two (7.4) — **empty**: Yuushya's curtains |
| `cityworld:decor/pelmet` | from 7.6: the curtains of `decor/curtain` that are only a strip along the top (a pelmet, a valance), or a rail with its drapes whole in one block. One listed here too is hung in the top row of the window's glass alone, not in each row. Nothing is picked from this pool | **empty** — [Let's Do] Furniture's, Another Furniture's and Valhelsia Furniture's curtains |
| `cityworld:decor/pet` | a home's pet: one piece on open floor in one home in eight (a house's entrance room, a floor of flats; `treasures.interiors.pets`), chosen and placed by the seed and the place, no dice (7.4) — **empty**: Yuushya's four cats and its fish tanks |
| `cityworld:decor/exit_sign` | a sign hung inside over each door in a building's outer wall on the ground floor, back to the wall over the door; never in a ruin, nothing rolled (7.4) — **empty**: Yuushya's exit sign |
| `cityworld:decor/feast` | a dish on a dining table (one table in two), and pies on a mall bakery's counter — ships empty; Farmer's Delight's feasts and pies fill it |
| `cityworld:decor/stove_top` | a pot or pan stood on the kitchen cooker (two in three) — ships empty; Farmer's Delight's `cooking_pot` and `skillet` fill it |
| `cityworld:decor/desk` | what sits on an office desk that got no computer — paper stacks, books, a mug |
| `cityworld:decor/not_at_work` | from 8.2: what of `decor/desk` never stands on a desk at work; nothing is picked from it — candles, an empty flower pot |
| `cityworld:decor/grim_floor` `…/grim_surface` `…/grim_wall` | **APOCALYPSE only** — half of that style's floor, table and wall decoration draws from these instead: vanilla skulls and cobwebs seed them, Fantasy's Decorations adds bone piles, gravestones (floor only), spider webs (walls), soul gems and potion bottles. A pack can add to them the same way, and other styles never see them. |

The floor/surface split is why a table lamp never ends up standing on the carpet: if your lamp is a
table lamp, tag it `surface`, and if it is a freestanding floor lamp, tag it `floor`.

### Fittings

The joinery a build is finished with — doors, trapdoors, windows, fences and roofs — comes from
these pools. They exist for **Macaw's** (Doors, Trapdoors, Windows, Fences, Roofs, and its Biomes O'
Plenty add-on, which pours the BoP woods into the same family tags), but each is a plain block tag,
so any mod or datapack joins the same way. Where vanilla has the thing the pool ships seeded with it;
the pools vanilla cannot fill — sloped roof blocks, framed windows — ship **empty**, and every caller
falls back to what it always built (stepped or stair roofs, plain glass). An empty fittings pool is
therefore normal, not a fault.

| Tag | Used for | Ships as |
|---|---|---|
| `cityworld:fittings/door` | the street door of a house, an office, a shed | vanilla wooden doors + Macaw's cottage, classic, four-panel, beach, western, swamp, tropical, waffle, whispering, mystic, nether, barn, stable, modern, glass and bamboo families |
| `cityworld:fittings/interior_door` | doors between rooms | vanilla wooden doors + Macaw's four-panel, classic, paper, shoji, glass, modern, waffle |
| `cityworld:fittings/store_door` | shop fronts | vanilla wooden doors + Macaw's store door, sliding glass door, glass and modern families |
| `cityworld:fittings/industrial_door` | factories and warehouses | the iron door + Macaw's metal doors |
| `cityworld:fittings/trapdoor` | the attic hatch of a house | `#minecraft:wooden_trapdoors` (Macaw's trapdoors tag themselves into it) |
| `cityworld:fittings/window` | the window band of every house wall, and the pane half of an office wall | **empty** — Macaw's single, hinged and four-pane windows when installed; glass otherwise |
| `cityworld:fittings/fence` | the garden fence: house railings and park edges | the vanilla wooden fences by id + Macaw's picket fences, hedges, its ornamental metal fences (acorn, ornate, gothic, cathedral…) and its stone walls (pillar, railing, modern, grass-topped) |
| `cityworld:fittings/railing` | the balcony rails of the rare building whose windows are bars | iron bars + Macaw's metal fences |
| `cityworld:fittings/farm_fence` | paddocks, barn pens, a factory's wooden yard fence | the vanilla wooden fences by id + Macaw's horse and stockade fences |
| `cityworld:fittings/site_fence` | the tall fence round a construction site or a factory's metal yard — one per platmap; the panelled metal fence six picks in twenty where a mod has one, iron bars five, this pool five, barbed wire four | iron bars + Macaw's industrial metal fences (mesh, panelled, bastion…) |
| `cityworld:fittings/site_wire` | the barbed-wire quarter of the site fences | Macaw's wired fences |
| `cityworld:fittings/roof` | the pitched roofs of MODERN houses | **empty** — Macaw's `*_roof` blocks (generated by `scripts/gen_furniture_tags.py`); the roof material's vanilla stairs otherwise |
| `cityworld:fittings/roof_kit` | roof KITS (7.4): a slope that is not stair-shaped, with corner and ridge pieces of its own, for a share of the pitched house roofs (`cities.lots.roofKits`, a third). The slope is high on its `facing` side, as a stair is; its pieces are the first block of `#cityworld:roof_kit/<slope's namespace>/<its path>/outer` (facing north: high to the north-east, at the layer's south-west corner), `/inner` (facing north: the valley whose open diagonal is south-west) and `/ridge` (one cell, running across its facing). A piece the kit lacks leaves the roof's block there. The roof is reconnected after, so a slope with joins (verge boards at a run's ends) works them out. No roll while the pool is empty | **empty** — Yuushya's `roof_0..3` with their corners and ridges (optional) |
| `cityworld:fittings/block_car` | cars made of blocks (7.4), laid out by the furniture map and parked in car park bays in place of CityWorld's own two-by-four block car, nose to the bay's end (not in a ruin); with a vehicle mod's real cars in a car park, half the bays they leave empty take one. From 8.2 also on the decks of a multi-storey car park, in half the bays left empty | **empty** — Yuushya's five cars, a front and back half each; Doomsday Decoration's jeeps, vans, saloons, estates, pickups, police cars and taxi (optional) |
| `cityworld:fittings/block_car_wreck` | wrecked cars made of blocks (7.6): what a RUINED car park's bays take in place of CityWorld's own rusted block wreck, laid out and parked as a `block_car` is. From 8.2 the decks of a ruined multi-storey car park too | **empty** — Doomsday Decoration's discarded cars (optional) |
| `cityworld:fittings/cell_bars`, `cityworld:fittings/cell_door` | from 8.2: a police cell's front. Bars with a horizontal `facing` stand along that side of their block, in line with the door's leaf | **empty**: iron bars and an iron door |
| `cityworld:fittings/rack_upright`, `cityworld:fittings/rack_beam` | from 8.2: a warehouse's racking: a column of uprights every few cells, and the beam between two, whose top is a shelf | **empty**: iron bars and copper slabs |
| `cityworld:fittings/utility_pole` | overhead lines (7.4): a pole block stood eight high on the kerb of the west (north) pavement of a plain straight street in the lower-built districts (neighbourhood, farm, lowrise, industrial, construction, outland: `cities.lots.utilityPoleDistricts`), mid-chunk, on seven streets in ten (`cities.lots.utilityPoles`; one roll a street, from the seed). Beside its seventh block (an east-west street's eighth) over the road stands the first block of `#cityworld:utility_pole/<pole's namespace>/<its path>/arm`, facing the pole, and between the arms of neighbouring poles in the platmap runs `/wire`: each wire faces the nearer arm and is given an integer `distance` (0 beside an arm, rising to the middle) and a boolean `isend` (the middle), as Yuushya's wires work them out themselves. A junction or bend that two or more lines run into carries them on: a line that only crosses it is strung straight over, and where one turns (or north-south lines meet east-west ones) a pole stands on the north-west corner, in the street lamp's place, with an arm for each. A pole kit without an arm stands the pole alone. Only in worlds made with 7.4 or later. No roll while the pool is empty | **empty** — Yuushya's `utility_pole`, `deployed_utility_service_drop` and `wire` (optional) |
| `cityworld:fittings/traffic_light` | traffic lights (7.4): at a junction of three or four plain streets in a built-up district (highrise, midrise, lowrise, industrial, municipal, construction, shopping: `cities.lots.trafficLightDistricts`), on `cities.lots.trafficLights` of them (0.6; by the seed and the chunk), each of the two corners without a street lamp stands a post of `#cityworld:traffic_light/<head's namespace>/<its path>/post` three high, and beside its top a head toward each of two streets, lamps to the arriving traffic and back to the post (turned by the furniture map's `facingOffset`): with `roads.driveOnLeft` the corners serve the other pair, so every street into the junction has a near-side or far-side signal. One head kind a junction. A cell already taken is skipped. Not in a ruin. Only in worlds made with 7.4 or later. A head with no post tag is still hung at the post's height, in the air: give every head a post. No roll while the pool is empty | **empty** — Yuushya's `traffic_lights_1` and `_2` on `pole_blue_metal` (optional) |
| `cityworld:build/plaza` | a paved town square (a site another mod reserved as paved, e.g. the square at spawn for Modernlife's bank): two picks per square, the paving and its lines | smooth stone, polished andesite, polished diorite, stone bricks, light grey concrete, cut sandstone |
| `cityworld:fittings/atm` | a cash machine against an inside wall, screen to the room: the ground floor of city halls and courthouses, shops and malls, at the `shops.oddsOfAtmIn...` odds | **empty** — Modernlife's ATM (`modernlife:atm`, 1.20.1, optional); none otherwise, and a world without one draws nothing for it |
| `cityworld:fittings/healing_machine` | the machine behind a Pokémon Center's counter — and the switch: while this pool is empty no Pokémon Center, gym or Poké Mart is ever planned, so a world without Cobblemon rolls nothing new | **empty** — Cobblemon's `healing_machine` (optional) |
| `cityworld:fittings/pc` | the PC bank of a Pokémon Center and the Poké Mart's counter (two high, through its `furniture.json` layout) | **empty** — Cobblemon's `pc` (optional) |
| `cityworld:fittings/pasture` | the pasture block at the back of a Pokémon Center | **empty** — Cobblemon's `pasture` (optional) |
| `cityworld:fittings/sign` | every standing and wall sign CityWorld writes (street names, plaques, station boards, the zoo and the car park), one picked by position; a wall sign takes the pick's `wall_` form, found by name (`x_sign` → `x_wall_sign`) (7.4) | **empty** — the signs stay oak and birch |
| `cityworld:fittings/hanging_sign` | every hanging sign CityWorld writes (shops, a mine's mouth, the vault), the same way; a wall hanging sign takes the pick's `wall_` form (`x_hanging_sign` → `x_wall_hanging_sign`) (7.4) | **empty** — oak |
| `cityworld:fittings/shop_sign` | the hanging sign of half the shops, inside and (its `wall_` form, found by name) over the door | **empty** — Farmer's Delight's canvas signs, one per dye (optional) |
| `cityworld:road_kit/<namespace>/<path>/<piece>` | the pieces of a road surface whose mod does not name them after it (7.4). The road kit finds a surface's pieces by name (`<surface>_broken_line`, `_half_broken_line`, `_crosswalk`, `_manhole`, and `<namespace>:sidewalk_step`); where a name finds nothing it reads the first block of this tag, the surface's id in the path: `road_kit/yuushya/asphalt/half_line`, and likewise `broken_line`, `crosswalk`, `manhole`, `kerb`. A half line's stripe is put on the road's centre by its `facing`; a block whose stripe is not on the side its facing names says so with a `facingOffset` in the furniture map. From 8.2 also `stop_line` (or a block named `<surface>_stop_line`): the block a level crossing's stop line is painted in, a plain block with no facing, in place of the world's street lines where the world's road is that surface and no pack palette names the lines. Where the crossing lies on a road kind of another surface of the same mod, the line is that surface's own, found by its name (`worn_asphalt_stop_line` on `worn_asphalt` and on its `worn_asphalt_pothole`). **A kerb with corners (8.2, worlds made with it):** a kerb block that has vanilla's stair `shape` property is laid with it: `facing` is the pavement side, `straight` along it, `inner_left` / `inner_right` where there is pavement beside the stone as well (counter-clockwise / clockwise of the facing), and `outer_left` / `outer_right` on the free road cell diagonal to a pavement's corner, between the two kerbs that run from it. No kerb is laid over a manhole's lid | **empty** — Yuushya's `road_marking_0` (two make a centre line) and `road_marking_1` (a crossing's bars) for its `asphalt` (optional) |
| `cityworld:street_lamp/<namespace>/<path>/post` | the post of a street lamp that is a head on a post of another block (7.4): the lamp block's id in the path. With it the post is stood the height of the fence post and the lamp set on top; without it a pooled lamp is stacked the whole height, as Macaw's are | **empty** — Yuushya's `medieval_street_light_post` under its `medieval_street_light` (optional) |
| `cityworld:shop/<trade>/wares`, `cityworld:shop/wares` | what a shop sells, as blocks stood in it (7.4): one beside the counter, and up to four more with their backs to the walls of each of the shop's chunks, one cell in three, never by a door. `<trade>` is the trade's name in lower case (`newsagent`, `greengrocer`, `fishmonger`, `butcher`, `apothecary`, `bookshop`, `cartographer`, `fletcher`, `builders_merchant`, `armourer`, `toolsmith`, `weaponsmith`, `cobbler`, `draper`, `pokemart`); a trade with no pool of its own takes `shop/wares`. Placed as furniture: the map's `facingOffset`, and a `layout` of two cells one over the other makes a low shelf a rack. A [shop kind](BUILDINGS.md)'s own `wares` come first | **empty** — Yuushya Townscape's goods shelves by trade (optional) |
| `cityworld:shop/<trade>/wall` | what a trade hangs on its walls at head height (7.4): clothes on hooks in a draper's. Up to four a chunk, over bare floor and never by a door, which and where by position (the lot's dice untouched) | **empty** — Yuushya's `mounted_clothes_*` for the draper (optional) |
| `cityworld:shop/till` | what stands on a shop's counter where the counter's top is free: a till, a card reader | **empty** — Yuushya's `checkout_computer` and `digital_payment` (optional) |
| `cityworld:fittings/gate` | the gate in a paddock, a barn pen or a factory's wooden yard — one per platmap | the vanilla fence gates by id + Macaw's single-block highley and pyramid gates |
| `cityworld:fittings/garage_door` | the street bay of half the factories and warehouses (three wide, three to seven high) | **empty** — Macaw's garage doors when installed, Doomsday Decoration's roller shutters; the door and its frame otherwise. A door block with a `part` property is stood as Macaw's are (`part=middle` under `part=top`, its `facing` along the panel); from 7.6 one without is a flat panel a cell, fronting the way the doorway does |
| `cityworld:fittings/stairwell` | (8.2) a building's stairwell, for a pack whose house stairs are not what a tower wants (a metal flight in the stairwell, a wooden one with banisters in a house). Its landing is the tread's `_platform` sibling, as for `fittings/stairs` | **empty** — `fittings/stairs` serves both |
| `cityworld:fittings/garden_fence` | from 8.2: the picket fence of a house's garden (settings `cities.lots.gardens`). A fence block (it joins as fences do); its gate is the block named as it with `_gate` after it, in the same namespace (an oak gate without one) | **empty**: the picket fence's share of the gardens has a plain wooden fence |
| `cityworld:fittings/hedge` | from 8.2: a garden's hedge. Leaves, set so they never decay: two high between gardens, one along the road | oak, spruce, birch, dark oak, azalea and flowering azalea leaves |
| `cityworld:fittings/house_mailbox` | from 8.2: the mailbox beside a house's garden gate, in the line of the fence, its front to the street. One block, standing on the ground (on a block of the garden's wall where the pavement is a whole block high). In a world with gardens a spawn file that stands a block of this pool `at: sidewalk` rests | **empty**: no mailbox. Decocraft's black and white mailboxes when it is installed |
| `cityworld:fittings/garden_path` | from 8.2: a garden's path and patio, one block a garden; where the block has stairs of its name (`bricks`, `brick_stairs`) they are the step at the gate | stone bricks, cobblestone, bricks, mossy cobblestone, gravel, dirt path, smooth stone, andesite |
| `cityworld:fittings/garden_flower` | from 8.2: the flowers of a back yard's beds and borders, two kinds a yard | twelve small flowers |
| `cityworld:fittings/garden_decor` | from 8.2: what stands in a back yard, one block on the ground | potted plants, a composter, a water cauldron, a lantern, a hay bale, a pumpkin |
| `cityworld:fittings/stairs` | the staircase of a MODERN house, and every building's stairwell (unless `fittings/stairwell` holds anything) | **empty** — Macaw's compact and terrace stairs when installed (their matching railing, platform and balcony are found by name); the vanilla stair run otherwise |
| `cityworld:light/street_lamp` | the lamp posts along every street | **empty** — Macaw's street lamps when installed; the fence-and-glowstone post otherwise |
| `cityworld:light/warning` | from 7.4: a warning light: on the head of a construction crane and at the tip of a roof's tallest mast | **empty** — the crane's torch and the mast's end rod |
| `cityworld:light/strip` | from 8.2: a fluorescent strip light. Along a subway's tunnels and stations in place of the lines of end rods, mounted on the wall it runs beside (else under the ceiling); and, in worlds made with 8.2, on the ceilings of offices, shops, works and government buildings in place of hanging lights (`treasures.interiors.lights`). A block with `face` (floor, wall, ceiling) and a horizontal `facing`, as a lever has them, is set to the wall or ceiling; on a ceiling `facing` is the way the line runs | **empty** — end rods in the subway, hanging lights indoors |
| `cityworld:light/strip_broken` | from 8.2: a strip light that flickers: now and then one of a line, most of what is left in a ruined subway or a decayed building | **empty** — every strip is a good one |
| `cityworld:fittings/crane_hook` | from 7.4: what hangs from a crane, one pick for each crane: under a loading quay's derrick, and on a line let down from a construction crane's jib | **empty** — a lantern on the derrick, nothing on the construction crane |
| `cityworld:fittings/crane_line` | from 7.4: the line a crane's hook hangs by | **empty** — an iron chain (the derrick's fence post while the hook pool is empty too) |
| `cityworld:fittings/path` | the walkways of a park (the cross and ring paths, the maze approaches): one paving per platmap, like the fence, so connected park chunks share it. A thin one (Macaw's `*_paving` plates, half a pixel) is laid OVER the ground like a carpet, a full block (its flagstone, weave, bond, crystal floor) IS the ground: told apart by the block's collision shape, so mix them freely | **empty** — Macaw's Paths and Pavings' stone pavings (flagstone, running bond, crystal floor, windmill weave and the six `*_paving` patterns of each stone, 120 blocks) when installed; the grass path otherwise |
| `cityworld:fittings/park_bench` | from 7.4: a park's seats. A stairs-like block (it needs `facing`, `half` and `shape`, as any stairs block has) stood where a park stands wooden stairs for benches, turning the corners they turn; one of the pool for each park chunk | **empty** — the park's wooden stairs |
| `cityworld:fittings/airship_screen` | from 7.4: a screen down each flank of an airship: a block with a `facing`, laid as one rectangle fourteen long and four high facing out, one pick a ship | **empty** — a bare hull |
| `cityworld:light/airship` | from 7.4: a strip of light along each side of an airship's belly, one pick a ship; with either this or the screen filled the ship also carries `light/warning` on its nose and tail fin | **empty** — none |
| `cityworld:fittings/zoo_fence` | from 7.4: the fence round a zoo's pens, in place of each habitat's own (one of the pool for each pen): a fence, bars or a wall, anything that joins its neighbours. Its gate is the fence's own where one exists by name (`<fence>_gate`), else the habitat's. For a look whose [swaps](#a-look-for-one-world-type-and-palettes-by-district-from-74) turn wooden fences into something that does not join | **empty** — the habitat's fence |
| `cityworld:fittings/track` | a country track: the strip between fields, the farmyard's path to the well | **empty** — Macaw's Paths' gravel, dirt, podzol and sand path blocks when installed; the grass path otherwise |
| `cityworld:fittings/road` | the surface of every city street, **one pick per world**; from its id the mod's matching pieces are found by name — `<surface>_broken_line` (the dashed centre line), `<surface>_crosswalk` (the zebra on every junction arm), `<surface>_manhole` (one stretch in three), the namespace's `sidewalk_step` (kerbs along every pavement edge) and `roadsign_rod` + signs, each on the driver's side of its traffic (`roads.driveOnLeft`): `stop` at a T, `dead_end`, a pair of speed limits back to back where town (`roads.speedLimitUrban`, usually 50) meets country (`roads.speedLimitRural`, usually 30) with repeats in the slower zone (`roads.oddsOfSpeedRepeat`), and `city_1..5_sign` where a road leaves town; on a highway `tunnel`, `steep_ascent`, `steep_descent`, `motorway`, `motorway_end`. From 8.2: a world that drives on the right is shown the mod's `<name>_us` sign where it has one (`speedlimit_50_us`, `dead_end_us` ...); a mod with a `speedlimit_35_us` has its limits in fives, and a limit nobody has set is then 25, 35 or 65; and in a world made with 8.2 that drives on the left a T's stem stands `give_way` where the mod has one, in place of `stop`. A missing piece is simply not drawn | **empty** — Macaw's Roads and Streets' `asphalt` when installed; the style's own pavement, quartz lines and fence-post signs otherwise |
| `cityworld:fittings/skybridge` | with `roads.skybridges` on (the Apocalypse default): a two-wide deck between an upper floor of two neighbouring towers of different buildings (both at least `roads.skybridgeMinFloors` floors, a floor at the same height), one pair in `roads.oddsOfSkybridge`, a doorway cut where it meets each wall; half the pairs get a rope bridge instead | **empty** — Macaw's Bridges' iron, glass, stone brick, deepslate, blackstone and prismarine bridges when installed; nothing otherwise |
| `cityworld:fittings/rope_bridge` | a one-wide rope bridge: in the wild, from a ridge across a valley at least `roads.wildBridgeDepth` (8) deep to where the far side meets the deck, up to `roads.wildBridgeSpan` (48) long, at most one per `roads.wildBridgeRegion` (32-chunk) region, half the regions (`roads.oddsOfWildBridge`); and the rope skybridges, and the rare rope across a street (`roads.oddsOfStreetRope`, one per district at most) | **empty** — Macaw's Bridges' rope bridges, one per wood, when installed; nothing otherwise |
| `cityworld:light/tiki` | two-tall torches flanking a campground's fire | **empty** — Macaw's tiki torches when installed; nothing otherwise |
| `cityworld:light/garden` | a light on the inner post of each park entrance | **empty** — Macaw's garden lights when installed; nothing otherwise |

Three things the pools do that a plain tag would not:

- **Doors are pooled by use, not by look.** A building draws its street door from the pool for what it
  *is* — a shop takes a shop front, a factory a metal door — and every house, shed and office picks one
  door and one interior door per lot, so the rooms match.
- **Windows turn themselves.** A framed window is thin and centred, so it has a facing; CityWorld places
  it the way it would connect a pane — along the wall — and turns it across that run. A house's window
  band is then *reconnected* so the frames read each other and join into one run; an office wall,
  drawn at the generation stage where no neighbour logic exists, gets a grid of single frames.
- **Roofs are matched by name.** A MODERN house whose roof is `oak_planks` looks for `oak_planks_roof`
  in the pool, takes any pool entry if there is no namesake (a cobblestone house under a terracotta
  roof), and falls back to the vanilla stairs of the roof material — so pitched roofs exist without a
  roof mod, in stairs. The stepped layers become stairs facing the ridge, starting with an eave on the
  wall tops; corners and ridge caps (`*_top_roof`) are shaped by the roof block's own neighbour
  logic, exactly as if a player had built it; a gable's end walls, and the walls where one section's
  roof runs against another's, are built in the block the roof is made of (`redwood_roof` →
  redwood logs, `nether_bricks_roof` → nether bricks). CLASSIC keeps its stepped roof.

A park or a farm picks **one** fence for its whole platmap, so every side of a park agrees; a house
picks its own.

- **Stairs are a kit.** A tread from the stairs pool brings its family with it: `oak_compact_stairs`
  → `oak_railing`, `oak_platform`, `oak_balcony`, looked up by name in the same namespace. The house
  then builds what its owner built by hand: a platform at the corner landing, a perpendicular first
  step, three treads rising a block a cell with a railing in the cell beside each (its `toggle` set so
  the banister sits on the edge it shares with the tread), a platform at the top, and balcony rails
  along the upper floor's opening. One rail style (classic, harp, smooth) per house. Nothing goes
  under the treads — the mod's stairs are full risers.

A stacked metal fence gets its `bottom`/`top` parts from a sweep after the chunk is drawn
(`InitialBlocks.stackFenceParts`) — the one thing the mod's own neighbour logic would have set that
the generation stage cannot ask it for.

**Left out on purpose:** Macaw's two-tall *double gates* (the fence pools list the vanilla fences by
id rather than `#minecraft:wooden_fences`, where Macaw's puts its gates too); portcullises; Macaw's
loft, skyline and bulk stairs (a ramp, and shapes that spill into the next cell).

**Yuushya Townscape** (mod id `yuushya`; Forge 1.20.1, NeoForge 1.21.1 and 26.1, the lines it has builds for)
furnishes rooms, stocks shops, paves roads and builds walls from 7.4: 302 entries in 48 pools, hand-picked (it makes each shape
in up to 129 materials and a pool's entries weigh the same) and written from one table by
`scripts/gen_yuushya_tags.py`, which reads the mod's jar only to check the table against it.

- **Rooms:** seats (plain, classroom, office, gaming and monobloc chairs, bar stools, armchairs), tables, couches,
  the classroom desk, bookcases, wall shelves of books, display cabinets, its drawer and door fronted units as
  drawers, cabinets and kitchen counters, the gas cooker, fridges, a chest freezer, toilet and sink, desk lamps,
  the microwave, bins, monitors, laptops and terminals, an old television, crates.
- **Loose things:** mugs, plates, books, a globe, a telephone, food and pans; vases, easels, a guitar, a water
  dispenser, ladder shelves; twelve paintings, clocks, a calendar and a mirror; ceiling lamps, hanging lights
  and ring lights.
- **Shops:** goods shelves by trade, stood two high as racks (magazines and sweets at the newsagent, books at the
  bookshop, pans and plates at the ironmonger, jam and milk at the greengrocer, a chest freezer at the butcher,
  a clothes rail at the draper), and a till on the counter.
- **Parks:** its park benches.
- **Roads:** its asphalt joins `fittings/road` (one surface is picked for a world), with its edge-line block as
  the centre line and its line block as a crossing's bars; its lantern on its post joins `light/street_lamp`.
- **Streets and walls** (spawn files in `data/cityworld/cityworld/spawn/yuushya/`, each `requires_mod`): fire
  hydrants, bins, mailboxes, newspaper boxes, poster stands, bicycle stands, parked scooters and vending
  machines on the pavements; cones and barriers by construction sites; air-conditioner units up the walls (one
  for each sixteen blocks of wall, rusty ones in industry and in a ruin), ventilators on factories, cameras on
  civic and shopping walls, posters in alleys, satellite dishes on roofs.
- **Walls:** its bricks, tiles, marble, cobbles, worn concretes and metal sheet in `build/modern_stones` (54 of
  the 87 there), its framed planks and framed raw woods in `build/planks` (15 of 27), its striped cloth in
  `build/wool` (16 of 32). A pool keeps its share of a wall's choices however many blocks are in it, so that is
  about half of all walls (measured: 50% of the building fabric above the street in a 21 by 21 chunk probe),
  which is what the owner asked for after a first look at a fifth. Its own resource pack is worth installing
  beside it: it redraws the game's woods to match.

Five things measured from its jar and on a client, which a pack adding more of its blocks needs:
**its `facing` points at a piece's back** (`facingOffset: 180` for every block, seats and wall pieces alike);
a block with a `form` property takes `vary: ["form"]` (a painting's picture, a screen); its joining properties
(`pos`, `shape`, `xpos`, `zpos`) are worked out from neighbours only when a block is updated, so each is set to its
stand-alone value and the piece is given `reconnect: true`; its lights that are told floor, wall or ceiling by
`face` take `"props": {"face": "ceiling"}`; and its **three-cell pieces** (fridges, vending machines, the floor
air conditioner, its cars) are one block in three cells one over another, `pos` bottom, middle and top, of which
only the middle has a model: placed as one block they are invisible, so each is a `layout` of three cells with
`props`. Also used from it: its full-pitch roofs as a roof kit (a third of house roofs), its beds (a frame and a
mattress in the cell to its right: a layout cell of another block), its cars in car parks, its framed windows in
`fittings/window`, flat screens, its ceiling fan, a coffee machine where a toaster goes, and the water cooler with
its bottle on top (the map's `top`), utility poles and wires, traffic lights, a toilet with its cistern, rugs,
curtains, exit signs, washing machines, clothes in drapers', a cat and a fire extinguisher among the floor things,
and outside awnings over shopfronts, burglar mesh, graffiti and water stains (a ruin's walls). Not used: its traffic
signs (60 and 90 only, no stop sign). What every
block of it is, and why each is or is not used: `YUUSHYA-INVENTORY.md`.

**Thirteen furniture and decoration mods** (from 7.6) fill the same pools, each from a table of its own in
`scripts/furniture_mods/<mod>.py`, written into tags, furniture-map entries and spawn files by
`scripts/gen_mod_furniture.py`, which reads the mod's jar only to check the table against it (`--report` shows
each pool and every piece a jar lacks). A mod is in a line's jar only where the mod has a build for that
Minecraft, and each line's data is made from that line's jar, since a mod's ids and properties differ between
its versions.

| Mod (id) | Lines | What it gives |
|---|---|---|
| Another Furniture (`another_furniture`) | 1.20.1, 1.21.1 | chairs, stools, tables, sofas, drawers, shelves, benches, lamps, curtains: 93 entries in 10 pools |
| CobbleFurnies (`cobblefurnies`) | 1.21.1, 26.3 | chairs, tables, sofas, cabinets, kitchen units, sinks, stoves, fridges, freezers, toilets, a television, lamps, curtains, pot plants: 140 in 15 |
| Unusual Furniture (`unusual_furniture`) | 1.20.1, 1.21.1 | chairs, stools, sofas, coffee tables, drawers, shelves, lamps, clocks, bins, curtains, pots: 112 in 12 (its 1.20.1 build is an older mod of the same name: 100) |
| Handcrafted (`handcrafted`) | 1.20.1, 1.21.1 | chairs, couches, tables, desks, counters, cupboards, drawers, nightstands, shelves, ovens, trophies: 134 in 14 |
| Urban Decor (`urban_decor`) | 1.20.1, 1.21.1 | toilets, sinks, baths, fridges, freezers, ovens, microwaves, toasters, dishwashers, washers and dryers, cupboards, a till, floor lamps, clocks; air conditioners up the walls and dishes on the roofs: 37 in 18, 3 spawn files |
| Whimsy Deco (`whimsy_deco`) | 1.20.1, 1.21.1 | rattan stools, Moroccan sofas, a washing machine, a till, telephones, globes, a dartboard; gacha machines and cones on the pavements: 25 in 7, 2 spawn files |
| Doomsday Decoration (`doomsday_decoration`) | 1.20.1, 1.21.1 | see below: 458 in 64, 143 spawn files, 11 room files |
| Cluttered (`cluttered`) | 1.20.1, 1.21.1 | chairs, armchairs, sofas, tables, kitchen counters and sinks, stoves, fridges, dressers, wardrobes, cabinets, beds, clocks, televisions, toasters, lamps, shelves, posters, tills: 148 in 29 |
| Decocraft (`decocraft`) | 1.20.1, 1.21.1, 1.21.11 | chairs, armchairs, couches, desks, kitchen cabinets, sinks, stoves, fridges, washers, toilets, basins, bedside tables, filing cabinets, televisions, monitors, laptops, tills, mirrors, lamps, bins; mailboxes, bus stop signs and vending machines on the pavements: 187 in 33, 8 spawn files. Its 4.0 for 26.x is not made of blocks and is not supported |
| Create: Interiors (`interiors`) | 1.20.1, 1.21.1 | its sixteen chairs, which join into a sofa: 16 in 1 |
| Valhelsia Furniture (`valhelsia_furniture`) | 1.20.1, 1.21.1, 26.1, 26.2, 26.3 | chairs, upholstered chairs, stools, tables, desks and desk drawers, desk lamps, curtains: 82 in 5 |
| Dusty Decorations (`dustydecorations`) | 1.20.1, 1.21.1 | props: produce in a greengrocer's and a fishmonger's, books and papers, jars, pots, pans and knives, skulls and bones for a ruin, lanterns, a cowhide rug: 71 in 22 |
| [Let's Do] Furniture (`furniture`) | 1.20.1, 1.21.1 | chairs, benches, sofas, desks, dressers, cabinets, wardrobes, lamps, mirrors, clocks, a till, curtains, bins, and a flat's writing desk as a room file: 82 in 16 (74 on 1.20.1) |

Measured for each from its models and looked at on a client: in all thirteen a block's `facing` is the way the
piece fronts (`facingOffset: 0`), but for Cluttered's pieces of several blocks and Urban Decor's bath (a bed's
contract: `facing` runs from foot to head). Three things a pack maker meets in them:

- **Doomsday Decoration** is in three parts. Its furniture and office clutter go to any world. Its blood,
  remains, glass shards, old newspapers, bullet holes and missing-person notices are in the `decor/grim_*` pools,
  which only an Apocalypse world draws. And its street things are spawn files: a hydrant, a phone box, a
  motorbike, cones and shopping carts in any city; for Apocalypse (`"styles": ["apocalypse"]`) wrecked cars on
  the roads, sandbags, barriers, oil drums, pallets, rubbish bags, a body bag, a lost pushchair and wheelchair,
  gravestones in the parks; and on the outside of the buildings boards across ground-floor windows (`window`) and
  doors (`door`), most of them on houses and low buildings, hazard tape across a door in town, blood and cracks on
  the walls, and on the streets blood, remains, broken glass, fallen cones, road barrels, a road block, gas
  bottles, generators and floodlights; and on the roadway itself (`"at": "outdoors", "lots": ["road"]`) cones, a
  body bag, remains, blood, newspapers, rubbish, a shopping cart and runs of sandbags (a pile is drawn half a bag
  over each side, so `"row": 4` of them is one wall). A crowd barrier is three blocks (an end, a middle, the
  other end) and is stood whole by a layout; the mod's "Monitor" is a security camera and goes on the fronts of a
  town's buildings, four clear blocks above the pavement (`facade:6-8`), not on a desk. ⚠ In Doomsday Decoration 1.2.2 ten rear halves of cars are drawn
  as the clean white saloon whatever their colour (`rear…sedan` in blue, black, gray, green and khaki, and
  `discard…car_2` in black, blue, grey, red and white: their models set a texture their faces do not use), so
  CityWorld parks and wrecks only the saloons that are drawn right.
  **More of it for a ruin (7.6):** road blocks from kerb to kerb (`"at": "roadway:3-3"` with a `row`): walls of
  sandbags, lines of concrete barriers (the mod's "Traffic Cone 3"), trestles, coils of wire, a crowd barrier, a
  hesco, a machine gun looking down the street, a hummer, an airdrop nobody collected, a checkpoint's boom (its
  housing at `roadway:12-12`, the bar over the five cells to its right), a big generator. Its remains by their
  pose: the twelve that lie (`decor/remains`, most of all on the roads, each holding the cells its model lies
  over), the eighteen slumped or sat against something (`decor/remains_sat`: only at the foot of a wall,
  `"at": "wallfoot"`, and against a room's wall) and the three on a rope (`decor/remains_hung`: under a ceiling,
  by a room file's `"at": "ceiling"`). Its two trail-of-blood blocks are laid as trails (`trail`): from about half the remains, and out of a door now and then (`"at": "doorstep"`). Its petrol pumps stand on the pump islands of CityWorld's three gas stations (fit-outs `doomsday_decoration/gas_stop`, `polar_gas`, `g45station`; a vehicle mod's working pump takes their place when one is installed). What the authorities left: loudspeakers on poles and walls, light towers, generators, cameras. Its
  armed street lamps, a head on a pole of four with `"lift": 4` on a pavement, where a piece faces the road and
  the arm reaches over it: most dead (`streetlamp_3`), one in a while burning (`streetlamp_1`). The
  street as it was: road signs on their poles, food stands, vending machines, a portable toilet, cash machines,
  a petrol pump, mailboxes, park and picnic benches, awnings over the shops, air conditioners, fuse boxes, fallen
  doors and builder's rubble, motorcycles in six colours (`decor/motorcycle`), parasols on their poles
  (`decor/parasol`), pedestrian rails, fans on the roofs. Indoors, by room files (`cityworld/room/doomsday_decoration/`): a research
  laboratory (benches with glassware and instruments, a protective suit on the wall), the same after an outbreak
  in an Apocalypse world (somebody against the wall or on the floor, blood, a drip stand), a quarantine room (its
  beds head to the wall), a room nobody left, a server room, a break room with a vending machine and an arcade;
  and an Apocalypse vault's laboratory, armoury, server room and sick bay (`vault/lab` and the rest). And in
  CityWorld's hospitals, in any world: its hospital beds in the wards (`furniture/hospital_bed`), drip stands,
  wheelchairs, sample cabinets and protective suits along the walls (`decor/ward`), a laboratory bench with an
  instrument or glassware on it where a brewing stand stood (`decor/lab_bench`, `decor/lab_machine`,
  `decor/lab_glass`), first-aid kits and medicine on the desks (`decor/sick_bay`). In any world: shop shelves in `shop/wares`, a mannequin for the draper, roller
  shutters for a factory's street bay (`fittings/garage_door`), and its lit lantern on its pole among the street
  lamps (`light/street_lamp`; the mod has each lamp lit and dead, and `parkstreetlights_2`, `streetlamp_3` and `_4`,
  `floodlight_4` to `_6` and `spotlight_2` are the dead ones: a ruin's, not a street lamp pool's). ⚠ Thirty-five of its blocks are made to stand one cell ABOVE the floor (its own
  item places them a cell up: the ambulance's box and doors, every hummer block, the airdrop, the vending machines
  and the portable toilet): a spawn file stands one with `"lift": 1`, a room file in a cell one up, and its
  furniture-map layout holds the floor cell under it. Every one is a file of its own under `cityworld/spawn/doomsday_decoration/`:
  override one with other `odds`, or with `"odds": 0` to have none of it. Its cars are a front block and a back block three cells apart, the back one turned
  about (`turn`); a pickup's bed and an estate's back are back halves of their own, each written from the back
  with a jeep's or a saloon's front behind it, so those park tail first. Whole cars fill `fittings/block_car`,
  wrecks `fittings/block_car_wreck`. The mod gives each half its solid cells itself, a little after it is placed.
- **A piece that is one block drawn over several cells** (most of Doomsday's and Decocraft's bigger pieces) holds
  the others with level-0 light cells, above.
- **A block that forgets to say it is dry** starts waterlogged: a mod's default state that never names
  `waterlogged` takes the property's first value, true (Urban Decor's washing machine and floor lamp; a
  `/setblock` of either floods the floor). CityWorld stands every furniture piece dry, so nothing is needed.

Four of them need telling about: Whimsy Deco needs GeckoLib and does not say so (without it the game stops
while loading, and the crash names another mod); Dusty Decorations 2.3.2 for 1.21.1 does not start on a dedicated
server at all (its own fault: it reads a client setting there); CobbleFurnies 1.2.1 needs NeoForge 21.1.265 or
newer (26.3.0.64 on 26.3); and Valhelsia Furniture 1.1.0 on 26.2 and 26.3 can fail to load in a big pack ("has failed to
load correctly", a null in Valhelsia Core's `RegistryHelper`): it starts before its own library when many mods
load at once. That is the mod's, with or without CityWorld; alone with CityWorld it loads. NeoForge's own
`config/fml.toml` can tell it to wait: `dependencyOverrides = {valhelsia_furniture = ["+valhelsia_core"]}` (a
26.3 pack of thirty mods that stopped twice loaded with that line). A mod's planks and wool that it lists in Minecraft's own tags (Cluttered's four woods, Create: Interiors'
seat wood) join `build/planks` and the other wood pools like any wood mod's; take one out with a `remove` list
(below). What a mod lists there that is not such a block is taken out already: Cluttered has its spools of thread
and seal plushes in `#minecraft:wool` (CityWorld built walls of spools), and Create its sliding doors in
`#minecraft:wooden_doors`, so `build/wool` and the three door pools `remove` them. Some pieces are kept to the
shop that sells them: sewing things (Cluttered's mannequin and spools, [Let's Do] Furniture's sewing kit) are a
draper's wares and in no office, and Cluttered's gumball machines stand in newsagents, greengrocers and malls.

`decor/street` is a pool nothing draws from: it holds the pieces only a spawn file places, so that each has its
furniture-map entry (a phone box two cells high).

**Macaw's Lights** are furniture as far as CityWorld is concerned and go through the furniture pools
above: wall lanterns, wall lamps and wall candle holders into `decor/wall` (their `facing` is the way
the light looks, away from its wall — offset 0, measured), chandeliers, lanterns and ceiling lights
into `decor/hanging_light`, candle holders, paper lamps and the lava lamp onto tables, the standing
lamps into `furniture/floor_lamp` as a declared two-tall stack (`part=bottom` under `part=top`), and
the ceiling fan lights into `furniture/ceiling_fan`. Street lamps are the one exception, above: one
block id placed four high, and the mod reads the stack into a base, a shaft and a lit head.

### Farms

Farm fields draw from these too, so a mod's crops and flowers grow on CityWorld's farmland.

| Tag | Used for | Ships as |
|---|---|---|
| `cityworld:farm/crops` | tilled fields — one crop is drawn per field, so a field reads as *a field of something* | the four vanilla crops, plus Farmer's Delight and Biomes O' Plenty entries marked optional |
| `cityworld:farm/flowers` | flower fields and mixed meadows | `#minecraft:small_flowers` + `#cityworld:farm/tall_flowers`, minus BoP's `waterlily` |
| `cityworld:farm/tall_flowers` | the tall flower fields (sunflower, lilac and friends) | the five vanilla tall flowers, plus five BoP ones marked optional |
| `cityworld:farm/paddy` | crops that stand **in water** — a field of one is flooded: mud, standing water, the crop, every fourth row an open channel | empty; Farmer's Delight's `rice` (optional) |
| `cityworld:farm/soil` | the tilled soil of one field in three, instead of farmland | empty; Farmer's Delight's `rich_soil_farmland` (optional) |
| `cityworld:farm/compost` | heaped beside a farm's composter | empty; Farmer's Delight's `organic_compost` (optional) |
| `cityworld:farm/produce` | crates and sacks of harvest: beside the composter, in barn stalls, at the greengrocer, on a mall grocer's display | empty; Farmer's Delight's six produce crates and its rice bag (optional) |
| `cityworld:farm/bales` | what half the haystack fields and barn lofts are stacked with, instead of hay | empty; Farmer's Delight's `straw_bale` and `rice_bale` (optional) |

**The five mod-only farm pools are empty in a vanilla install, on purpose**, and every use checks for that
before it rolls any odds — so adding one of these mods changes farms, and not having one leaves every field
exactly as it was. A paddy crop is read off its block: it must be its own water (Farmer's Delight's rice is),
an integer `age` is set, and when a block named `<id>_panicles` exists it is stood on a ripe stem (with
`supporting` set beneath). Half the sugar-cane fields and one tilled field in five become paddies.

**Two-block plants work.** A crop or flower that places as a `half=lower`/`half=upper` pair — BoP's
barley, or any modded tall crop — is detected and both halves are placed. You do not need to declare
anything for that.

**A plant that cannot live there is skipped**, and the vanilla one grows instead. CityWorld asks the
block itself (`canSurvive`) before planting, which is why an End or Nether bloom inherited from
`#minecraft:small_flowers` does not leave a bald patch.

Palettes that are a **deliberate look** rather than "all of a family" are not tags and are not meant
to be extended: the muted greyscale of unfinished buildings, the pale civic palette of government
offices, and the ordered road and maze lists.

### Zoos

What lives in CityWorld's zoos is data too — two **datapack registries**, so a pack or a zoo mod can add animals
(any mod's mobs, or vanilla's) and their enclosures without touching CityWorld. A zoo pen picks its resident by
weight from every animal registered; CityWorld's own ten (pandas, camels, frogs, polar bears, foxes, goats,
parrots, bees, axolotls, turtles) are ordinary entries in `data/cityworld/cityworld/zoo/`.

**An animal** — `data/<namespace>/cityworld/zoo/animal/<name>.json`:

```json
{
  "entity": "examplezoo:giraffe",
  "name": "Giraffes",
  "weight": 2,
  "count": { "min": 2, "max": 4 },
  "baby_chance": 0.25,
  "size": "tall",
  "habitat": "examplezoo:savanna",
  "requires_mod": "examplezoo",
  "finalize": true
}
```

| Field | Default | Meaning |
|---|---|---|
| `entity` | — | the mob's id |
| `name` | — | the name on the pen's sign |
| `weight` | `1` | how often it is picked against the others; `0` removes it |
| `count` | `2`–`4` | how many in a pen |
| `baby_chance` | `0` | the chance each one is a baby |
| `size` | `small` | `small` fits any pen; `large` only a big multi-chunk one; `tall` any pen, with a four-high fence |
| `habitat` | — | the id of a habitat (below) |
| `requires_mod` | — | skip this animal unless that mod is installed |
| `finalize` | `true` | `false` skips the mob's spawn setup — for a modded mob that reads the world while it is set up, which is not safe while a world is generating |

An animal whose entity is not registered, whose `requires_mod` is missing or whose habitat does not exist is
skipped quietly, so a pack can carry entries for mods that may not be installed. To take one of CityWorld's own
out, ship the same file (`data/cityworld/cityworld/zoo/animal/panda.json`) with `"weight": 0`. Zoo animals never
despawn. In a decayed world (APOCALYPSE) the pens are broken open and empty: the animals are long gone.

**A habitat** — `data/<namespace>/cityworld/zoo/habitat/<name>.json`:

```json
{
  "ground": "minecraft:coarse_dirt",
  "scatter": [ { "block": "minecraft:grass_block", "chance": 0.3 } ],
  "water": "pool",
  "pool_blocks": [ { "block": "minecraft:lily_pad", "count": 2 } ],
  "plants": [ { "block": "minecraft:short_grass", "count": 6 },
              { "block": "minecraft:sugar_cane", "count": 1, "height": { "min": 1, "max": 3 } } ],
  "trees": [ { "log": "minecraft:acacia_log", "leaves": "minecraft:acacia_leaves", "count": 1 } ],
  "rocks": [ { "block": "minecraft:granite", "count": 1, "height": { "min": 1, "max": 2 } } ],
  "fence": "minecraft:dark_oak_fence",
  "gate": "minecraft:dark_oak_fence_gate"
}
```

`ground` covers the pen and `scatter` replaces it here and there; `water` is `none` or a `pool` in the middle,
with `pool_blocks` floating on it (`"surface": true` puts one *in* the water's top, like ice); `plants` stand on the
dry floor as a column `height` high; `trees` are short trees with an optional `hive` in the leaves; `rocks` are 3×3
crags to climb. Counts are per pen, or per chunk of a big pen. `fence` must be something that joins up like a
fence — a fence, iron bars, a glass pane. The sign, the gate's place and the pen's shape are CityWorld's.

### Schematic fit-outs

A pack can change what is inside a schematic building without shipping a new schematic: swap blocks and hang item
frames. Each file is `data/<ns>/cityworld/schematic_fitout/<name>.json` and names the `schematic` it fits out (from 7.4 a name ending in `*` is every schematic whose name starts so: `statue_*` is every statue built from a skin; a file that names a schematic exactly wins over one that matches it by its start) — the
file name without its extension, so `winchester` covers every family's copy. This is ZARP's Winchester, with
Phoenix's slot machine in place of the fruit machine and a loaded shotgun over the bar:

```json
{
  "schematic": "winchester",
  "blocks": [
    { "pos": [5, 11, 10], "block": "phoenix:phoenix[facing=east]", "requires_mod": "phoenix" },
    { "pos": [5, 12, 10], "block": "minecraft:air",                 "requires_mod": "phoenix" }
  ],
  "frames": [
    { "pos": [2, 14, 6], "facing": "east", "item": "gbg:shotgun[...]", "requires_mod": "gbg" }
  ]
}
```

Positions are in the schematic's own coordinates, the way it is stored (x, y up from its bottom layer, z), and so
are facings: CityWorld turns the building to fit its lot and turns the fit-out with it.

- **`blocks`** — `block` is a block state in `/setblock` syntax. It replaces whatever the schematic places at
  `pos`, before decay, so a ruined building's slot machine can be broken like the rest of it. A block two tall in
  its model but one block in the world (Phoenix's slot machine) takes one line for its cell and an air line for the
  cell above. From 8.2 a line at a cell the schematic leaves empty puts its block there; before that it did nothing
  (a schematic saved without air, `KeepAir: false`, places nothing at an air cell).
- **`frames`** — an item frame (`"glow": true` for a glow frame) in the cell at `pos`, hung on the wall behind it,
  `facing` into the room. `item` is in `/give` syntax for the Minecraft version, so item data such as a gun's
  ammunition is written the way `/give` takes it — components (`id[...]`) from 1.20.5 on, NBT (`id{...}`) on 1.20.1.
  Frames go up after decay, and only where the cell is still clear and the wall still stands.
- **A block's own data** goes in `/setblock`'s braces and is handed to its block entity as the building is placed:
  `mts:fuelpump{packID:"mtsofficialpack",systemName:"fuelpump",subName:"",anglesy:270.0d,tank:{...}}`. Where a mod
  keeps a block's facing in that data rather than in its state (Immersive Vehicles' decors keep a compass heading,
  `anglesy`: 0 south, 90 east, 180 north, 270 west), name it in **`heading`** (`"heading": "anglesy"`) and it turns
  and mirrors with the building like a facing does. CityWorld's own `iv_gas_stop` and `iv_g45station` put Immersive
  Vehicles' fuel pumps (full of lava, IV's stock fuel) on the gas stations' islands when its Official Content Pack
  is installed (IV's own pump without it: `iv_core_*`). A pump's `anglesy` is the way its front faces, away from
  its island. To find a cell in a schematic, read it with `scripts/region_dump.py`'s `read_nbt` (the old format
  keeps `Blocks` in y, z, x order: index `(y * Length + z) * Width + x`) or paste it in game with WorldEdit and
  count from its origin.
- **`requires_mod`** on the file or on any line skips it when that mod is not installed. A block or item that
  does not parse is skipped and named once in the log. Files apply in id order; for a cell two files both swap, the
  later file wins.
- **`leave_out`** (from 7.4) — the worlds this schematic is not built in: `"leave_out": ["cyberpunk"]`, style
  names and looks as a sidecar's `Look:` line takes them. With `"schematic": "crops_*"` it keeps every schematic
  whose name starts so out of that world. For a pack that wants one of CityWorld's bundled schematics, or
  another pack's, out of its own world; the file needs nothing else in it.
- **`looks`** (from 8.2) — the worlds the file's `blocks`, `frames` and `wrap` are for, by their look
  (`world.look`): `"looks": ["cyberpunk"]`. Without it they go into every world. In a world of that look they are laid
  over what the other files put in the same cells, whatever the ids: a neon city's gas stations have its charging
  posts, the rest keep their pumps.
- **`wrap`** (from 7.4) — the whole building stood as a block of yours: `"wrap": { "block": "yourmod:hologram",
  "odds": 0.5, "looks": ["cyberpunk"], "from_layer": 1 }`. Every block of the schematic from `from_layer` up
  (counted from its ground layer; 1 leaves the plinth's foot and the paving real) is placed as `block`, which must
  have a block entity, and that block entity is handed the block it stands in for under `cityworld_wrapped`, in
  the form a block state is saved in (`{Name:"minecraft:stone_bricks",Properties:{...}}`; `{id, properties}` on 26.3), already turned as the
  building is. What your block does with it is yours: draw it as a hologram, a ghost, a scaffold. `odds` is the
  share of placements wrapped (one roll for each, by where it stands, so every chunk of it agrees); `looks` keeps
  it to worlds that name one of those looks (`world.look`); a later file's `wrap` replaces an earlier one's.
  CityWorld does not know what the wrapper is: the file may be nothing but `schematic` and `wrap`.

### Kinds of shop (from 7.4)

CityWorld deals every shop one of its fifteen trades (newsagent, greengrocer, fishmonger, butcher, apothecary,
bookshop, cartographer, fletcher, builders_merchant, armourer, toolsmith, weaponsmith, cobbler, draper, and
pokemart with Cobblemon). A **shop kind** is a shop of one of those trades under another name, from a file at
`data/<ns>/cityworld/shop_kind/<name>.json`:

```json
{
  "trade": "apothecary",
  "name": "Street Doc",
  "counter": "minecraft:brewing_stand",
  "mat": "minecraft:red_carpet",
  "wares": ["yourmod:medical_locker"],
  "loot": "yourmod:chests/shop_street_doc",
  "profession": "minecraft:cleric",
  "share": 1.0,
  "looks": ["cyberpunk"]
}
```

| Field | Default | What it does |
|---|---|---|
| `trade` | — | The trade this is a kind of. The shop stays that trade to the API, the Compass and `/cityfind`. |
| `name` | — | What its signs say in place of the trade's name ("Patel & Sons / Street Doc"). |
| `counter` | the trade's job block | The block the shopkeeper stands at: an id, or `#a_tag` (one of it by where the shop stands). |
| `mat` | the trade's carpet | The mat in front of the counter. |
| `wares` | a pot or a barrel | Blocks to stand beside the counter (ids or `#tags`), faced as the counter is. |
| `loot` | `cityworld:chests/shop_<trade>` | The table the shop's stock rolls. |
| `profession` | the trade's | The villager profession behind the counter. |
| `share` | `1.0` | How many of that trade's shops become this kind. Several kinds of one trade lay their shares end to end in id order; what is left over stays the plain trade. One number from the world's seed and the shop's chunk, so a world's shops are the same every time. |
| `looks`, `styles`, `districts` | any | Keep the kind to worlds that name one of those looks (`world.look`), to those world styles, to those districts. |
| `requires_mod` | — | Leave the file out unless that mod is loaded. |

Ships empty: a world with no file draws no number and its shops are what they were.

### Parked vehicles (Immersive Vehicles)

With [Immersive Vehicles](https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator) and a vehicle
pack, the bays of a mall's car park hold real vehicles instead of block cars (a ruin keeps its wrecks). They come
from the registry `cityworld:vehicle`, one file per vehicle at `data/<ns>/cityworld/vehicle/<name>.json`. CityWorld
ships the Official Content Pack's and the Official Automobile Pack's road vehicles (written from their jars by
`scripts/gen_iv_vehicles.py`); a pack adds its own the same way:

```json
{
  "requires_mod": "oamp",
  "vehicle": "oamp:camaro",
  "kind": "car",
  "paints": ["_white", "_red", "_blue"],
  "centre": 1.562,
  "parts": [
    { "slot": 0, "part": "oamp:wheelvintage", "subs": ["_sinty", "_mint"] },
    { "slot": 4, "part": "oamp:enginecamarov8" },
    { "slot": 5, "part": "oamp:sportseat", "subs": ["_red", "_brown"] }
  ]
}
```

- **`vehicle`** is the pack's mod id and the vehicle's file name under `assets/<pack>/jsondefs/vehicles/` in the
  pack's jar (`oamp:camaro` is `assets/oamp/jsondefs/vehicles/camaro.json`).
- **`kind`** is what a lot asks for: `car` fills car parks. (`truck`, `quad` and `fire_engine` ship for lots to come.)
- **`paints`** are the vehicle's sub names, its file's `definitions[].subName`; one is picked per vehicle.
- **`centre`** is how far forward of the vehicle's origin its wheelbase's middle is, so it stands centred in a bay.
- **`parts`** by slot, the slot's index (from 0) in the vehicle file's `parts` list. A vehicle spawned from data gets
  only the parts it is given (a player's spawn adds the defaults), so name the wheels, seats and engine: a wheel
  whose height (its file's `ground.height`) is within the slot's `minValue`..`maxValue`, a seat for each `seat`
  slot, and each slot's `defaultPart`. `subs` are the part's own sub names (leave it out for a part with none). **A
  part or sub name that does not exist makes Immersive Vehicles throw the whole vehicle away** when it loads ("Did a
  pack change?" in the log), so check them against the pack.
- **`fuel_capacity`** holds `roads.vehicles.fuel` to the vehicle's tank (its `motorized.fuelCapacity`).
- **`weight`** (from 8.2) is how often it is parked beside the others of its `kind`: `1` when left out, `0.25` for one in
  four of a plain one's share. City Kit's van uses it.
- A parked car's doors are shut (a crafted one comes with them open).
- **The generator does all this for you:** `python3 -I scripts/gen_iv_vehicles.py --list <pack jar> <OCP jar>`
  lists a pack's vehicles; `--kind <pack>:<vehicle>=car` (once per vehicle) and `--out
  <your pack>/data/<ns>/cityworld/vehicle` write their files, wheels and seats picked by size from the pack itself
  and then from the Official Content Pack.
- A vehicle parks with the brake on, a charged battery and a random `roads.vehicles.fuelMin`–`fuel` millibuckets of
  lava in the tank (0–1000 by default; `fuel: 0` parks them dry — the gas stations' pumps are full). Every parked vehicle costs the client frames, so they are
  few by default: a car-park chunk holds up to `carParkVehicles` (1) in `oddsOfParkedVehicle`, and a district parks
  up to `streetVehicles` (1) at the kerb of a straight street in `oddsOfStreetVehicle` (settings group
  `roads.vehicles`, CURSEFORGE-CONFIGURATION.md).

### Ultimate Car Mod (from 7.0)

[Ultimate Car Mod](https://modrinth.com/mod/ultimate-car-mod) (mod id `car`) is the all-in-one: cars, asphalt and
slabs, road paint and signs, fuel. CityWorld uses all of it, without a vehicle pack:

- **Roads.** `car:asphalt` is in `#cityworld:fittings/road`, and **it wins the pick whenever it is in the pool**
  (with Macaw's Roads installed too, the streets are still Ultimate Car Mod's; a pack that wants Macaw's removes
  `car:asphalt` from the tag). The streets are asphalt with the mod's paint one block over the road:
  `car:line_middle` dashes down a straight street's centre, `car:arrow_zebras` bands across each crossing arm.
  Its road signs are **text** on `car:sign_post`s: `STOP`, `DEAD END`, `SPEED LIMIT 50`, `Welcome to <town>` and
  `Thanks for visiting`, `END OF SPEED LIMIT 50`, each on both faces of a `car:sign` — but **with Macaw's Roads
  installed as well, Macaw's picture signs stand wherever it has one** (STOP, DEAD END, the limits and their ends,
  on Macaw's rod), and the text signs carry only the town's name, coming and going. The mod has no manhole or kerb
  lip, so there are none; the highway's own signs (MOTORWAY, TUNNEL, STEEP ASCENT) still want Macaw's Roads or an
  Immersive Vehicles sign pack.
- **Cars.** Five vehicle files ship (`ucm_sport`, `ucm_suv`, `ucm_wood`, kind `car`; `ucm_fire_engine`, the transporter in red, kind `fire_engine`: a fire station's bays; `ucm_transporter`, kind
  `truck`) and park wherever Immersive Vehicles' cars do — car parks, kerbs, `cityworld:spawn` files — under the
  same `roads.vehicles` numbers. A car is its parts, so a file lists them by slot; `{paint}` in a part's id takes
  one of the file's `paints` (`car:{paint}_sport_body` with `red`, `blue`…; the wooden cars' paints are their
  woods), and a part's `subs` are appended to its id (`car:engine_` with `3_cylinder`, `6_cylinder`). It parks with
  a full battery (the mod reads a missing one as flat), not started, a number plate, and a random
  `roads.vehicles.fuelMin`–`fuel` millibuckets of bio diesel (0–1000 by default).

```json
{
  "requires_mod": "car",
  "vehicle": "car:car",
  "kind": "car",
  "paints": ["white", "red", "blue", "black"],
  "fuel_capacity": 1000,
  "parts": [
    { "slot": 0, "part": "car:{paint}_sport_body" },
    { "slot": 1, "part": "car:iron_license_plate_holder" },
    { "slot": 2, "part": "car:medium_tank" },
    { "slot": 3, "part": "car:engine_", "subs": ["3_cylinder", "6_cylinder"] },
    { "slot": 4, "part": "car:wheel" }, { "slot": 5, "part": "car:wheel" },
    { "slot": 6, "part": "car:wheel" }, { "slot": 7, "part": "car:wheel" }
  ]
}
```

- **Gas stations.** The three shipped gas stations' pump islands get `car:gas_station`s (with their tops), full of
  bio diesel and free, through fit-outs `ucm_gas_stop`, `ucm_polar_gas`, `ucm_g45station` in
  `cityworld:schematic_fitout` — the same positions as the Immersive Vehicles pumps; with both mods installed the
  UCM ones win there (fit-outs apply in id order).

### Any mod's own vehicles (from 7.4)

The same registry parks a vehicle that is simply an entity of your mod's: a file at
`data/<ns>/cityworld/vehicle/<name>.json` whose `vehicle` is the entity type's id.

```json
{
  "vehicle": "yourmod:hover_car",
  "kind": "car",
  "paints": ["red", "white", "black"],
  "data": "{Paint:\"{paint}\",PersistenceRequired:1b}"
}
```

CityWorld parks it wherever it parks that `kind` (`car` in car parks and at the kerb, `truck`, `fire_engine` in a
fire station's bays, or any kind a spawn file's `vehicle` names): the entity is written into the chunk at the
spot, turned to the spot's heading, with `data` (its NBT as `/summon` takes it; `{paint}` becomes one of `paints`)
laid over it. Nothing else in the file is read. With such a file present the car parks fill whether or not
Immersive Vehicles or Ultimate Car Mod is installed; with several mods' cars of one kind, each spot takes one of
them by the seed.

### DragN's Valiant Vehicles (from 8.3)

With [DragN's Valiant Vehicles](https://modrinth.com/mod/dragns-valiant-vehicles) (mod id `dragnvehicles`, Minecraft 1.20.1, Forge; it needs
GeckoLib) its car, SUV, pickup, classic, sports car and motorcycle stand in the car parks and at the kerb, in the
mod's own colours, and a farm's field sometimes has a pickup, a horse trailer or a livestock trailer standing on it,
ready to hitch up. They are ordinary vehicle and spawn files: `data/cityworld/cityworld/vehicle/dragnvehicles_*.json`
(the kinds are `car`, `farm_truck`, `horse_trailer` and `livestock_trailer`) and
`data/cityworld/cityworld/spawn/dragnvehicles/{farm_pickup,horse_trailer,livestock_trailer}.json`, whose `odds` is
the chance for a field. They are not placed in an Apocalypse world, whose cars are wrecks.

A vehicle of this mod is parked with an `owner` who is nobody: the mod has no answer when a vehicle with no owner at
all is hit. Anybody can drive it; broken by hand it leaves scrap, not the vehicle's item, as another player's does.

### Road signs on Immersive Vehicles' poles (from 7.0)

With Immersive Vehicles and its Official Signs pack (`osip`) or the Official Content Pack, a city's road signs stand
on IV poles, and those that carry text carry it: the **town's name** on its boards, the limit on a speed sign, and on
a highway an **overhead gantry** naming the city ahead. Each sign pack is one file in
`data/<your namespace>/cityworld/pole_signs/<name>.json`
(CityWorld ships `osip`, priority 20, and `official_content_pack`, 10); a sign no installed set has falls back to
Macaw's Roads if that is installed. The signs:

| CityWorld's sign | Where | osip | OCP |
|---|---|---|---|
| `stop` | the stem of a T | `sign_stop` | `sign_stop` |
| `dead_end` | a street's last chunk | `sign_informational` `_deadend` | `sign_deadend` |
| `town`, `town_end` | where a street leaves for the wild or a highway: the town's name, coming and going | `sign_town` `_entrance` / `_exit` | |
| `speed_limit`, `speed_limit_end` | where the limit changes (`roads.speedLimitUrban`/`Rural`) | `sign_allowed` `_speedlimit` / `_speedlimitend` | `sign_speedlimit` |
| `motorway`, `motorway_end` | a highway, leaving and coming into a city | `sign_informational` `_highway` / `_highwayend` | `sign_highway` / `sign_highwayend` |
| `tunnel`, `steep_ascent`, `steep_descent` | before a tunnel, a long climb or drop | `sign_informational` `_tunnel`, `sign_warn` `_ascent` / `_descent` | |
| `gantry` | over a highway's lanes, 24 samples out: the city it leads to | `signhighway` `_exitbblank` | |

A set for another sign pack:

```json
{
  "requires_mod": "mysigns",
  "pack": "mysigns",
  "core": "pole_core",
  "priority": 30,
  "signs": {
    "town": { "sign": "sign_welcome", "sub": "_blue", "text": "Town Name", "max": 20 },
    "stop": { "sign": "sign_stop" }
  }
}
```

`pack` is the sign pack's **mod id** — a sign pack Immersive Vehicles loads that is not also a mod (no
`mods.toml`) is not seen; `core` its pole core (`jsondefs/poles/<core>.json`); each sign names the pole
component (`sign`, a file in `jsondefs/poles/`), its `sub` (a `definitions[].subName`) and, for one with text, the
`text` field's `fieldName` and `maxLength` (`rendering.textObjects` in the same file). A higher `priority` wins; a set
with only some signs leaves the rest to the next; `town` and `town_end` (and the limit and its end) are separate
entries. **A component or sub name the pack does not have makes Immersive Vehicles remove the pole** on its first
tick ("Did a pack change?" in the log), so check each against the pack's jar. Town names come from `naming` (see
CURSEFORGE-CONFIGURATION.md).

### Putting anything in the city: spawns (from 7.0)

"How do I make X appear?" One file per thing in `data/<your namespace>/cityworld/spawn/<name>.json` puts a mob, a
mod's NPC, a parked vehicle or a block with its data (a vending machine, a workstation) in the lots, districts,
places and styles you choose. CityWorld ships none, so a world without your pack draws exactly what it drew.

```json
{
  "requires_mod": "guardvillagers",
  "entity": "guardvillagers:guard{PersistenceRequired:1b}",
  "lots": ["structure"],
  "districts": ["municipal", "highrise"],
  "styles": ["modern"],
  "at": "indoors",
  "odds": 0.25,
  "count": 1,
  "count_max": 2
}
```

| Field | Default | What it does |
|---|---|---|
| `entity` | | An entity in `/summon` form: its id, then its data (`"minecraft:villager{VillagerData:{profession:\"minecraft:librarian\"}}"`). |
| `vehicle` | | Or a parked vehicle of that [kind](#parked-vehicles-immersive-vehicles): `car`, `truck`, `quad`, `fire_engine`, or your own. |
| `block` | | Or a block in `/setblock` form, its data included (`"mymod:vending_machine[facing=north]{Stock:[...]}"`). From 7.6 a block tag in its place (`"#cityworld:decor/remains"`): any one of the tag's blocks, picked afresh for each one placed (a `row` is all of one block) by the furniture map's `weight`s, so thirty shapes of a thing are one file. Only `name=*` may follow a tag (`"#mypack:signs[facing=*]"`), and a file whose tag has nothing in it is left out. |
| `requires_mod` | | The file is ignored unless this mod is installed. An entity whose namespace is not installed is ignored too. |
| `lots` | any | Lot class names, exactly (a subclass does not match its parent): shops `StoreBuildingLot`, `CornerShopLot`, `MallLot`; offices and towers `OfficeBuildingLot`, `FinishedBuildingLot`; `HospitalLot`, `MuseumBuildingLot`, `PlazaLot`, `ParkingLot`, `SubwayStationLot`, `RoadLot`, `HouseLot`, `FarmLot`, `ParkLot`, ... — F3 shows the one you stand in. Or the lot kinds `structure` (any building), `road`, `roundabout`, `nature`. From 7.4 a building kind's id (`cityworld:fire_station`, a square's or a pyramid's) and `RoundaboutMarket`, a roundabout whose middle is a market (`cities.lots.marketRoundabouts`). |
| `schematics` | any | Schematic names (the file name without its extension: `Condo`, `chayats-bank`, your own). Only a schematic lot matches. |
| `districts` | any | The district's building family: `highrise`, `midrise`, `lowrise`, `shopping` (7.4, only where `cities.districtMix` deals one), `industrial`, `municipal`, `construction`, `neighborhood`, `farm`, `park`, `roundabout`, `nature`, `outland`, `astral`. |
| `styles` | any | World styles: `modern`, `apocalypse`, `classic`, `destroyed`, ... From 7.4 a world type's own `world.look` name counts as a style here: `"styles": ["cyberpunk"]` keeps a file to that world type. |
| `places` | any | Place names ([naming](CURSEFORGE-CONFIGURATION.md): a vanilla-land city's name, or a CityWorld district's; F3 shows it. `"District 12"` needs `naming.placeFormat` `"District {n}"`). |
| `environments` | any | `normal`, `nether`, `the_end`. |
| `land` | `any` | `cityworld` (CityWorld's own land) or `vanilla` (cities in a vanilla world). |
| `at` | `outdoors` | `outdoors`: on the top of the ground, a roof or a road. `indoors`: on a floor with anything over it within 16 blocks (rooms, basements, car park decks — and the ground under a tree). `anywhere`. Feet and head clear, a solid top underfoot, from 48 below the street to 160 above it (deep vault levels are out of reach). `driveway`: on a schematic's driveway (its `Driveway:` cells and the paving out to the road), facing the road — a car on the condo's forecourt. From 8.3 `clearing:WxL` (`clearing` is `clearing:3x7`): a patch W cells wide and L long at the height of the ground, level, under the open sky, whole blocks underfoot and nothing on it but growth, which is cleared; what is placed stands in its middle and heads along it, and no second file is given the same cells. For a vehicle or a trailer on a farm; odd numbers stand it exactly in the middle. |
| `at` (from 7.4) | | `facade`: an open-air cell against a building's outside wall, 3 to 6 blocks above the street (above the shopfronts and clear of heads); `facade:8-20` names the band yourself, in blocks above the street (`facade:8` alone is the one block 8 up), and a band may run past any roof (`facade:4-250`): it ends where the wall does. A wall up to three cells in under the floors above is still outside (a tower that thins as it drops), where the eight cells below the spot are clear; a building kind with `walls.dressed` false has none. `alley`: at ground level against a building's wall, in the building's own lot (the gap between two buildings). `wallfoot` (from 7.6): the ground cell at the foot of any wall, turned to face away from it: an `alley` cell, or a street's pavement under the buildings beside it (a slab pavement too): somebody slumped against a wall, a bin, a crate. `doorstep` (from 7.6): the ground cell outside a door, where that ground is a whole block, turned to face away from the door. `sidewalk`: on the pavement of a road, facing the roadway, so a row runs along the kerb (a bridge has none, nor a `market` or a wall). `roadway` (from 7.6): on the roadway of a street between two junctions, turned to look along the street, so a `row` runs across it from kerb to kerb: a road block, a line of cones, a speed bump. The roadway is ten cells wide, cells 3 to 12 across the chunk: `roadway:3-3` is the cell at one kerb (a row of ten from there shuts the street, a row of four leaves a way round), `roadway:7-8` the middle of the road. Not a junction, a bridge or a market street. `window` (from 7.6): a `facade` cell whose wall is glass with wall over it (a fence of bars or panes open to the sky is not a window), 1 to 3 blocks above the street unless you name the band (`window:1-8`): boards nailed across a window. `door` (from 7.6): the open-air cell outside a building's door, level with the door's upper half and facing away from it: a board or a tape across the way in (a block with a collision box there shuts the door until it is broken). `gap`: an `alley` cell with another building's wall facing it at most 4 cells across (`gap:n` for n), in this chunk or the next: the narrow slot between two buildings. `market`: on the roadway of a street that is a market — here `odds` is the share of streets (junction to junction) that are markets and `count` is per chunk of one; every `market` file agrees which streets those are, so stalls, crates and cooking fires from different files share them, the stalls line both sides facing the middle, and a lane is left to walk down. `roof`: open air at least 8 blocks above the street, on something that runs both ways (not the top of a beam, a crane's arm or a parapet); `roof:40` names the least height yourself (a tall building's roof alone). A block with a horizontal `facing` is turned to face away from the wall it is against, so one file serves all four sides. A wall is two full, solid blocks one on the other (not glass), the lower of them above the pavement: a kerb, a planter or a park's low wall is not one. Nor is a post: each of the two has something beside it on its own level (a crane's mast, a pole and a pylon stand alone). Nor is the inside of a shaft: a cell with something within four cells on all four sides (a chimney's flue, a light well) is not dressed. It may stand in the next chunk. `overstreet` (or `overstreet:8-14`, the band above the street, 7 to 12 if left out), for a road lot: a street with a building's wall on either side of it, each up to four cells back from the road's chunk; the spot is the cell in front of one wall, facing the other, and it is the road's chunk that draws what crosses, since only it sees both walls. With `"run": "across"` and a `row` of 24 a girder runs from wall to wall; with `"run": "span"` a wire does. A roundabout's market island gives `market` spots round its edge, facing in. |
| `odds` | `1.0` | The chance per chunk that matches. |
| (a block the [furniture map](#mod-authors-supporting-cityworld-from-your-side) knows) | | From 7.4: where a spot turns a block to its heading (away from its wall, toward the road), the block's `facingOffset` is applied as it is for furniture, so a mod whose `facing` is a piece's back is not hung face to the wall. And a block the map gives a `layout` of several cells (a vending machine that is one block in three cells) is stood whole through that layout, or not at all. |
| `count`, `count_max` | `1`, `0` | How many when it does: `count`, or `count` to `count_max`. |
| `trail` | | From 7.6, blocks only: a line over the ground from what the file has just stood, `{"block": "...", "end": "...", "min": 2, "max": 4, "odds": 1.0}`: `block` in each cell and `end` in the last (a trail of blood from somebody's remains and the smear it ends in). It runs straight out from the wall where the spot has one (`wallfoot`, `doorstep`), and otherwise the first of the four ways that has room; as far as the way is clear, and not at all when fewer than `min` cells are. It begins beside the piece's own block: a cell the piece only holds for its model (a `minecraft:light` cell of its layout) is laid too, and not counted. Each block is turned so its front looks back the way the trail came. It lies on whole blocks only (on a slab pavement it would float), and may run up to four cells past the chunk's edge. With `"whole": true` and a wall behind, the file places nothing unless its trail fits too. |
| `group` | | From 8.2: what kind of thing the file stands, by a name packs agree on (`dressing/cable`, `dressing/air_conditioner`, `dressing/wreck` for a wrecked car in a street, ...). It changes nothing by itself. In a world that has a look, where any file of the group lists that look under `styles`, the group's files that do not list it stand aside: a look's pack replaces a general pack's dressing of the same kind and nothing is hung twice, the way a look's copy of a pool replaces the plain pool. So a pack for every city and a pack for one look can both ship cables: give the files the same group. CityWorld: City Kit and CityWorld: Cyberpunk use `dressing/` and one of `air_conditioner`, `duct`, `vent`, `junction_box`, `cable`, `girder`, `pipe`, `fire_escape`, `aerial`, `warning_light`, `rubbish`, `vending`, `festoon`, `banner`, `graffiti`, `market`. |
| `row` | `1` | From 7.4, blocks only: stand up to this many side by side, the first at the spot and the rest along its wall, as far as the cells are free. Placed blocks then take their shape from each other, as a player's do (fences join, a block that connects to its own kind sees the rest). A block that pairs like a chest (vanilla's `type` single/left/right) is joined two by two, so `"row": 2` makes a double chest. Any two-high block (a door, a tall flower, anything with vanilla's `half` lower/upper) is always stood with its top half, and skipped where there is no room for it. |
| `stack` | `1` | From 7.4, blocks only: the row again above itself, up to this many rows, while each row is wholly free: `"row": 3, "stack": 2` is a sign board three wide and two high. On a `facade` each row needs the wall behind it, so a stack stops where the wall does. |
| `lift` | `0` | From 7.4: the block that many cells above its spot, where every cell between is clear: a cable across an alley six blocks up is `"at": "gap", "lift": 6`. A `structure` stood at a spot that is no wall's (a roof, a pavement) **hovers** with a lift: it is placed that far above the spot, wherever every cell of it is open air, and needs no floor under it (a patrol craft over a roof: `"at": "roof:8", "lift": 14`). |
| `run` | `along` | From 7.4: which way a `row` goes. `along` the wall; `across`, away from the wall over the gap or street in front of it, until it meets something (a cable or a girder from wall to wall). It may run up to four cells into the next chunk to reach a wall set back from the edge, so `"row": 20` crosses a street sixteen wide to a building three blocks back (`row` goes to 24). A row run across that meets nothing, or does not begin against something, is not placed. `span`: one block on this wall and one on the wall facing it (within `row` cells, 24 if unset; at least 2 between; the far one up to two blocks higher or lower, facing back, and never lower than the bottom of the file's `facade` band, or two below the first off a floor: a wire is not hung at head height), and the first one's block entity gets `cityworld_span`, an int array of the offset to the far cell (dx, dy, dz). The far wall may stand in the next chunk (across a street); then the far block is not placed, and the span still says where the far end is, so a renderer should draw its own fixing there. Nothing is placed between: a mod's block entity renderer draws the cable, garland or banner. |
| `run: drape` | | From 7.4: a span whose far end is on this same wall: three or more cells along it (up to `row`, 8 if unset) and up to `spread` up or down (at least one), with a clear line between. Everything else as `span`: a cable slung from bracket to bracket on one building, level, sloping or near vertical. |
| `fan` | `1` | From 7.4, with `run: span` or `drape`: up to this many spans from the one block, each to its own far end, the first at random and the rest nearest it (a bundle, not a spray). The block entity's `cityworld_spans` holds every far end, three ints (dx, dy, dz) each; `cityworld_span` still holds the first. |
| | | From 8.2, where roads or buildings decay in a world made with it, some of the wires have parted (`decay.cables`). The block entity's `cityworld_broken` then has one int for each wire of `cityworld_spans`: `0` whole, else 20 to 80, how far along from this block it broke, in hundredths. Its renderer draws the two loose ends; one that does not read it draws every wire whole, as before. |
| `spread` | `0` | From 7.4, with `run: span`: a far end may stand up to this many cells to either side of straight across, and up to two more than this up or down, so a wire crosses at an angle. With `drape`: how far up or down the far end may be. Every span needs a clear straight line to its far end. |
| (standing on a slab) | | From 7.4: a block stood on a bottom slab (a slab pavement, a slab roof) makes that slab whole under it, so it does not float half a block; a bottom slab's top counts as a floor for every outdoor and indoor spot. |
| `per` | `0` | From 7.4, with a `facade` band: the `odds` and the `count` are for each `per` blocks of the band's height, not for the chunk, so a tower's wall is dressed to its top as its first storeys are: `"at": "facade:4-250", "per": 24, "count": 1, "count_max": 2` is one or two for every 24 blocks of wall. Without it a count is spread over the whole band and thins as the band grows. |
| `whole` | `false` | From 7.4: all of the `row` and every row of the `stack`, or nothing. Without it a row or a stack is laid as far as it fits (three pipes where six were asked for); with it a screen of panels four by two is never a strip of three. |
| `windows` | `false` | From 7.4, for a `facade` file: a window counts as wall behind it. Without it a row or a stack stops at glass (a sign is not hung across a window); with it a screen covers a glass tower's windows. |
| (a piece of several cells on a slab pavement) | | From 7.6: a piece the furniture map lays out over several cells of ground (its own cells, another block's, or cells held for a model wider than its block) has the slab made whole under every cell of its foot, up to nine cells (three by three); a bigger foot (a car) stands on whole blocks only. So a model's real footprint is written once, in the furniture map, and no `pad` is needed for it. |
| `pad` | `0` | From 7.4: where what is placed stands on a slab pavement (whose slab is made whole under it), the slab is made whole this many cells round it too (up to 2), for a model wider than its block: a vending machine two cells wide on a one-cell step looks perched on it. From 7.6 that is all round, a square, not only either side (a body bag lies two and a half cells long). |
| (the tag `#cityworld:cover`) | | From 7.6: what a spawn file's block may stand in place of. A cell holding only one of these (moss carpet, leaf litter, grass, ferns, small flowers, mushrooms, a layer of snow, vines: what overgrowth and the weather strew) counts as free, and the cover is taken away where the block is stood. Add a mod's ground cover to it (`data/cityworld/tags/block/cover.json`), or take one out with `remove`. |
| `row` on a pavement | | From 7.6 a row stands along a slab pavement as its first block does (each cell's slab is made whole); before, a row there was one block long. |
| (before a street door) | | From 8.2, in worlds made with it: a block that is in the way of a walker, and any cell of a `structure`, is not put in the cell before a door, up to three blocks above the street. A file whose `at` starts with `door` still is. |
| `view` | `0` | From 7.4: that many cells of open air (up to 16) straight out in front of what is placed, or it is not placed. On a wall the front is away from the wall, read at the corners of a `row` and `stack`: a screen is not hung in a gap to face the next building. A `structure` stood at a spot with no heading of its own (a `roof`) is turned to the first side that has the view, from a random one, and left out if none has: a billboard does not face the roof's own stair box. Read from every cell of the template's front row. |
| `grounded` | `false` | From 7.4: only where the thing it is put on stands on the ground. A spot against a wall (`facade`, `alley`, `gap`) is left out when its wall hangs in the air, any other spot when what it stands on does: more than twelve cells of empty air under it, and under the four cells behind it. What flies is made of blocks too, and without this a sign is hung on an airship's flank or a billboard stood on a hovering craft's roof. |
| `structure` | — | From 7.4, in place of `block`/`entity`/`vehicle`: a structure template (`data/<ns>/structure/<path>.nbt`, as a jigsaw piece's) stacked up the spot's wall, a piece every `every` blocks for as long as it fits, up to `stack` pieces (so a fire escape climbs a building and stops at its roof). The template is drawn as if against a wall on its south side, its anchor the cell (0, 0, depth−1) — the bottom west corner of the back row — and it turns with the wall. The piece slides along the wall to where most of it stands. A piece fits where every cell it fills is open air (in this chunk, or up to four cells past its edge: most buildings stand a block in from their chunk's edge, so a piece two deep hangs over the pavement next door), two thirds of the filled cells of its back row have a block behind them (a window counts), and every block in the back row with a `facing` other than stairs (a ladder) has one. A piece with nothing in its back row hangs from the pieces above it. Its air and structure voids are not placed, so a piece taller than `every` runs up into the open cells of the next. **At a spot that is not a wall's** (`market`, `sidewalk`, `roof`, `outdoors`…) the template **stands on the ground** instead: one piece, its front (north) turned to the spot's heading (the street's middle in a market, the road from a pavement), every filled cell open air and every cell of its bottom layer on a floor; a slab under it is made whole. A kiosk, a parked truck, a stall with a corner in it. Blocks that join their neighbours join as the piece lands. |
| `structure_bottom`, `structure_top` | — | From 7.4: the first and last pieces of a `structure` stack (a ladder down to the ground, a last landing). Name both and the stack needs at least two pieces; the top one stands where the last middle piece would, or one level lower. |
| `every` | the template's height | From 7.4: how far apart the pieces of a `structure` stack are. |
| `persistent` | `true` | Entities never despawn (`PersistenceRequired`), unless `false` or their data says otherwise. |

- Things are written into the chunk as it generates, the way a saved chunk holds them: an entity is loaded from
  its data, not spawned, so a mob's random looks (a villager's biome, equipment) are only what its data says — give
  a guard its gear in the data (`HandItems`, `ArmorItems` on 1.20.1/1.21.1; `equipment` from 1.21.5) — and mods that
  act on a spawn (Minecraft Comes Alive converting villagers) do not see it.
- `odds` is per matching chunk: a district has a hundred, so `0.25` on `structure` lots is dozens. At `outdoors`,
  `indoors` and `anywhere` a block keeps the `facing` you write; only the 7.4 places that have a heading (a wall, a
  pavement, a market) turn it.
- One file for a block that comes in many forms (7.4): write a property as `*` and each one placed takes any of
  its values. `"block": "mymod:neon_sign[design=*]"` is every design of the sign. From 7.6 a piece the furniture
  map lays out over several cells (a car of two blocks) written `[facing=*]` is tried the other three ways when
  it does not fit the way it was turned, so a wreck turned across a street stands along it; and a block stands
  dry unless the file says `waterlogged=true` (a mod's default state may be waterlogged without meaning it).
  From 8.2 whatever else you write of such a piece (`"mymod:wreck[askew=true]"`, `[colour=*]`) is on all its cells;
  before, only its facing was kept.
- A lit sign over the shopfronts of the poorer districts, for one world type (7.4):
  `{ "block": "mymod:neon_sign", "styles": ["cyberpunk"], "districts": ["midrise", "lowrise"], "at": "facade", "odds": 0.5, "count": 1, "count_max": 3 }`
- Bins in the alleys: `{ "block": "mymod:dumpster", "districts": ["lowrise", "industrial"], "at": "alley", "odds": 0.6 }`;
  a stall on the pavement: `{ "block": "mymod:noodle_stall", "at": "sidewalk", "odds": 0.25 }`;
  aerials: `{ "block": "minecraft:lightning_rod", "at": "roof", "odds": 0.5, "count": 1, "count_max": 3 }`.
- A market on one street in five of the poorer districts (7.4): two files with the same `odds` share the streets —
  `{ "block": "mymod:market_stall", "districts": ["lowrise", "midrise"], "at": "market", "odds": 0.2, "count": 3, "count_max": 6 }`
  and `{ "block": "mymod:crate_stack", "districts": ["lowrise", "midrise"], "at": "market", "odds": 0.2, "count": 1, "count_max": 3 }`.
- A car outside a particular build: `{ "vehicle": "car", "schematics": ["Condo"], "at": "driveway" }` — one per
  condo, on its forecourt, nose to the road.
- Each file rolls on its own stream from the world seed, the chunk and the file's id: adding or removing a file
  never moves anything else, and the same seed puts the same things in the same places.
- The log names every file it read and every one it skipped and why (`CityWorld spawns:`).

### Cobblemon: what the city tells its spawner (from 7.1)

With Cobblemon installed, CityWorld joins its spawning (through Cobblemon's own `SpawningInfluenceDetector` API, not
a mixin): every spawn position on CityWorld's land carries **markers** naming where it is, and a position on a city's
surface counts as **civilization** (`#cobblemon:spawns/is_civilization`, which Cobblemon's 199 village-only species
check). Nothing changes for Cobblemon's own biome and block rules; the markers are extra conditions a spawn file can
ask for. The markers:

| Marker | Where |
|---|---|
| `cityworld:city` | the surface of a built chunk (a building, a street, a park, a car park…) |
| `cityworld:street` | a road or roundabout chunk's surface (with `cityworld:city`) |
| `cityworld:farm` | a farm chunk's surface |
| `cityworld:wild` | an unbuilt chunk's surface on CityWorld land |
| `cityworld:underground` | below the surface anywhere (the mines, caves, basements) |
| `cityworld:sewer` | underground beneath a road (with `cityworld:underground`) |
| `cityworld:subway` | underground in a chunk the subway runs through |
| `cityworld:district/<family>` | always: `highrise`, `midrise`, `lowrise`, `shopping` (7.4), `industrial`, `municipal`, `neighborhood`, `park`, `farm`, `construction`, `roundabout`, `nature`, `outland`, `astral` |
| `cityworld:lot/<kind>` | always: the lot's class without `Lot`, lower case (`road`, `storebuilding`, `hospital`, `vault`, `pokecenter`, `gym`…) |
| `cityworld:shop/<trade>` | a shop chunk: `butcher`, `bookshop`, `pokemart`… |

CityWorld ships two spawn pools in `data/cityworld/spawn_pool_world/`: `cityworld_city.json` is every one of
Cobblemon's **urban** entries copied onto the `cityworld:city` marker (Meowth, Growlithe, Trubbish, Pidove… with
Cobblemon's own weights and levels; generated from Cobblemon's data by `scripts/gen_cobblemon_city_spawns.py`), so a
street spawns what a village street would; `cityworld_districts.json` is CityWorld's own: Grimer and Koffing in the
industrial districts, Chansey and Audino round the hospitals, Zubat and Rattata in the sewers and subways, Gastly
and Rotom in the vault, Mareep and Wooloo on the farms, Pidove and Spearow on the highrise roofs (Murkrow and Noibat
at night). **Weights:** the city pool's commons total about 2,100 across 92 entries, so a district's own entries are
weighted to total about 1,500 in the common bucket, 350 uncommon and 150 rare — roughly four in ten of what spawns in a
district is that district's own (measured with `-Dcityworld.probe=survey:cobblemon`, Cobblemon's `/checkspawns` run
headless at a chunk of each zone). The park entries key on `cityworld:lot/park`, not the park district, so a park chunk inside any district has them. An entry of weight 30 on its own would be one in seventy. One thing CityWorld takes
away: Cobblemon reads a jungle pyramid, a desert pyramid and a stronghold from blocks alone (cobblestone, sandstone,
stone bricks near their tags), and a city's walls satisfy all three, so on a city's surface those entries (Hawlucha,
Sigilyph, Meditite, Bronzor…) weigh nothing; underground they are left alone. A pack adds its own the same way — any `spawn_pool_world` file in any namespace — with a `markers` list in the entry's condition:

```json
{ "enabled": true, "neededInstalledMods": ["cobblemon"],
  "spawns": [ { "id": "mypack-magnemite-industrial", "pokemon": "magnemite", "presets": ["natural"],
    "type": "pokemon", "context": "grounded", "bucket": "common", "level": "10-25", "weight": 8,
    "condition": { "markers": ["cityworld:district/industrial"] } } ] }
```

To take CityWorld's entries away, override the file with an empty `spawns` list. **1.20.1:** the Cobblemon for
1.20.1 (1.5.x) has neither markers nor the influence API, so this section does not apply there and the two pool
files are not in that jar.

### Train mods: the subway's track, stops and parked trains (from 7.2)

The subway lays its track from five block tags, one block per tag per world (the first by id), each shipping only
optional entries, so without a train mod it lays vanilla rail as it always did:

| Tag | Used for | Ships as |
|---|---|---|
| `cityworld:fittings/rail` | plain track in the tunnels and halls | **empty** — Railcraft Reborn's `reinforced_track` (optional); vanilla rail otherwise |
| `cityworld:fittings/rail_booster` | the powered lengths (every eighth rail, over a redstone block) | **empty** — Railcraft's `reinforced_booster_track`; vanilla powered rail otherwise |
| `cityworld:fittings/rail_ruined` | a ruined (Apocalypse) subway's track, before `fittings/rail` | **empty** — Railcraft's `abandoned_track` |
| `cityworld:fittings/rail_buffer_stop` | the end of a dead-end platform track, in place of the iron block | **empty** — Railcraft's `reinforced_buffer_stop_track`, turned to face the wall |
| `cityworld:fittings/rail_stop` | each platform track's stop, where a train waits (not drawn while Improvement Minecarts marks stops) | **empty** — Railcraft's `reinforced_delayed_locking_track` |
| `cityworld:fittings/subway_rail` | from 8.2: the **subway's own** plain track, read before `fittings/rail` by the subway only (the railways above ground never read it). For a pack whose tunnels are laid in another track than its lines: a monorail under a maglev line | **empty**: the subway lays `fittings/rail` |
| `cityworld:fittings/subway_pillar` | from 8.2, worlds made with it: the **column of a subway hall's pillars** above the platform, between the two tracks. Shipped as `minecraft:stone_brick_wall`: a full block there stands half a block from each track's middle, and a pack's train that is wider than its rail above the platform passed through it. The block at platform height stays a full stone brick (a plinth: the station's sign and a substation's battery stand against it). A block that joins (a wall, a pane, a fence) is joined to its twin across the hall. Emptied (`"replace": true`, no values), the pillars are full blocks as before. |
| `cityworld:fittings/frosted_glass` | from 8.2, worlds made with it: the full block of glass in the windows of a **bathroom or washroom**, put in place of the building's own glass (`interiors.bathrooms.frosted`) | **empty** — white stained glass |
| `cityworld:fittings/frosted_glass_pane` | the same for a window of panes: a pane that joins its neighbours as the game's does | **empty** — white stained glass pane |
| `cityworld:fittings/subway_rail_booster` | from 8.2: the subway's own powered lengths, before `fittings/rail_booster` | **empty** |
| `cityworld:fittings/subway_rail_buffer_stop` | from 8.2: the subway's own buffer stop, before `fittings/rail_buffer_stop` | **empty** |
| `cityworld:fittings/rail_stop_marker`, `cityworld:fittings/rail_terminus_marker` | from 8.2: the block under a station's stop rail and under a terminus's, for a train mod whose trains stop by it. The first block of each is used. A stop marker named here has every station's stops marked without Improvement Minecarts (`subways.stops` and `cities.railways.stops` still decide) | **empty**: lapis and gold, laid only with Improvement Minecarts |
| `cityworld:fittings/subway_rail_stop` | from 8.2: the subway's own platform stop, before `fittings/rail_stop` | **empty** |
| `cityworld:fittings/rail_electric` | an electric line's track (`subways.electric`; a line is electric only while this pool names a block) | **empty** — Railcraft's `electric_track` |
| `cityworld:fittings/rail_electric_booster` | an electric line's powered lengths (plain electric track where the pool is empty) | **empty** — Railcraft's `electric_booster_track` |
| `cityworld:fittings/rail_electric_buffer_stop` | an electric line's buffer stops (the plain buffer stop where the pool is empty) | **empty** — Railcraft's `electric_buffer_stop_track` |
| `cityworld:fittings/rail_electric_stop` | an electric line's platform stops (no stop where the pool is empty: 1.20.1's Railcraft has none) | **empty** — Railcraft's `electric_delayed_locking_track` |
| `cityworld:fittings/rail_battery` | the two batteries at the foot of each station hall's middle pillars on an electric line, which the city keeps charged (`subways.stationCharge`) | **empty** — Railcraft's `nickel_zinc_battery` |

A block in these pools should be a rail (`BaseRailBlock`): its shape is set through its own shape property, and a
`powered` property by name if it declares its own (the battery pool aside).

**The electric line.** With Railcraft Reborn installed (`rail_electric` names a block) and `subways.electric` on, a
line that is not a ruin is laid in nothing but the electric pools, because one plain rail splits Railcraft's charge
network and leaves everything past it dead. Each station hall gets two batteries from `rail_battery` at the foot of
its middle pillars, at rail height, each against one track (a battery under a rail does not connect: measured), so the
batteries, both tracks and the tunnels to the next stations are one network. While a station is loaded the city tops
its batteries up by `subways.stationCharge` a tick through the standard energy capability (on 1.20.1, Railcraft's own
charge API), so any battery block a pack puts in the pool is fed the same way. A station may have an electric
locomotive from the entity tag `subway/electric_locomotive` waiting, shut down, facing out (Railcraft's
`electric_locomotive`). Railcraft's electric track did not shock a mob standing in it in testing, full batteries or
not.

**Stops.** With Improvement Minecarts installed (as a mod, or as its datapack) and `subways.stops` on, each platform
track of a station gets a lapis block under a vanilla rail mid-platform (a gold block near the buffers when the
station is the end of its line), and a sign on the pillar beside it whose first line is the station's name, which
the mod announces as a train pulls in.

**Parked trains** come from two **entity type** tags, `data/cityworld/tags/entity_type/subway/locomotive.json` and
`subway/carriage.json`, which ship Choo Choo's `locomotive` and `passenger_cart` (optional). While the locomotive
tag names a type, a station rolls `subways.oddsOfTrain` for a locomotive standing on one of its tracks, facing out,
with up to `subways.trainCarriages` carriages behind it; with Choo Choo they are coupled into one train the first
time they load. Any entity type can go in these tags (a pack could park plain minecarts), but only Choo Choo's are
coupled. Every subway bend is also a curve of short rails (not one corner rail), and with Slash Rails installed each
bend is smoothed the first time it generates, as its Track Smoother would (`subways.smoothBends`) — **except when
Choo Choo is installed too**: Slash Rails drives every cart on smoothed track itself, and a Choo Choo locomotive does
not move there, so the bends are left as staircases, which every cart and train rides.

**A railway's own trains, and a look's (from 8.2).** A railway above ground parks what the subway does, from the two
tags above, unless a pack fills `data/cityworld/tags/entity_type/railway/locomotive.json` (and `railway/carriage.json`
for what it pulls): then the railways draw from those and the subway keeps its own. And each of the four tags has a
copy for a look, as a block pool has: `data/cityworld/tags/entity_type/look/<look>/subway/locomotive.json`,
`look/<look>/railway/carriage.json` and so on. A look's copy that names anything is used in that look's worlds in
place of the tag itself, so a pack's trains stand in its own worlds and nowhere else. A locomotive and its carriages
always come from the same pair of tags. Each vehicle is saved with `ForwardX` and `ForwardZ` (the way it faces along
the track), and each carriage with a scoreboard tag `cityworld.couple:<uuid of the vehicle ahead>`, 3.35 blocks
behind it: a train mod of your own can read both when the entity loads.

**All four together.** CityWorld adds its rail pools (the electric four too) to Improvement Minecarts' own `improvement_minecarts:rails`
tag, so that mod manages carts on whatever track the subway is laid in (Railcraft's, or a pack's), not only on
vanilla rail. Improvement Minecarts manages vanilla minecarts only: its stops do not hold a Choo Choo train, which its
driver stops.

## Data maps: swapping blocks, unlit lights, biome ground

Tags say *which* blocks belong to a pool. **Data maps** attach a value to a block or biome instead. Three
are for packs; the furniture one is described under [Furniture](#furniture).

> **On 1.20.1 only one pack's copy of each data-map file is read** — the one highest in the pack order —
> and `"replace"` and `remove` are ignored. A pack shipping `furniture.json`, `ground.json` or `unlit.json`
> there replaces CityWorld's whole map rather than adding to it. Keep all your swaps in one file. The
> NeoForge lines merge every pack's file as usual.

### Block substitutes

`data/cityworld/data_maps/block/substitute.json` (the same path on every version) swaps one block for
another **everywhere CityWorld places it** — its generated buildings, roads and decoration, and its
schematics. CityWorld ships it empty; the
[Neutral Palette](https://www.curseforge.com/minecraft/mc-mods/cityworld-neutral-palette)
add-on is a complete example.

```json
{
  "replace": false,
  "values": {
    "minecraft:iron_block": { "with": "minecraft:smooth_stone" },
    "minecraft:cut_copper_stairs": { "with": "minecraft:polished_granite_stairs" },
    "minecraft:netherrack": { "with": "minecraft:granite", "realms": ["overworld"] }
  }
}
```

- **`with`** — the block to place instead. Every state property the two blocks share is kept, so stairs
  swapped for stairs keep their facing, half and shape.
- **A mix** (from 6.14) — `with` may instead be a list of `{"block": …, "weight": …}`, and each block
  CityWorld places picks one of them, weighted. The pick is fixed by the block's position, so the same seed
  always builds the same mix. A weight defaults to 1; the list must not be empty. To keep some of the
  original, list the original block too:

  ```json
  "minecraft:yellow_concrete": { "with": [
    { "block": "minecraft:yellow_concrete", "weight": 50 },
    { "block": "chipped:smooth_yellow_concrete", "weight": 30 },
    { "block": "chipped:yellow_concrete_tiles", "weight": 20 }
  ] }
  ```

- **Shorthand** (from 6.14) — when an entry needs no `realms`, the value may be just the block id
  (`"minecraft:iron_block": "minecraft:smooth_stone"`) or just the weighted list. 6.13 and earlier accept
  only the `{ "with": … }` object; an entry they cannot read is skipped.
- **`realms`** (optional) — any of `overworld`, `nether`, `end`; absent means all three. The `cityworld:city`
  dimension counts as overworld. A misspelt realm silently matches nothing.
- Matching is by block, never by state, and it is one pass: A→B plus B→C does not turn A into C.
- It does **not** touch vanilla's own features and structures, or the overgrowth and lush-cave passes.
- It is read as each block is placed, so `/reload` reaches new chunks.
- A block from another mod should carry a condition, so the file still loads without it:
  `"examplemod:thing": { "neoforge:conditions": [{ "type": "neoforge:mod_loaded", "modid": "examplemod" }], "value": { "with": "examplemod:other" } }`.

### Unlit lights

`data/cityworld/data_maps/block/unlit.json` decides what a light becomes when the world's **Working lights**
setting is off (`features.includeWorkingLights: false` — the Apocalypse default). An entry may give `with`
(another block) and/or `properties` (`{"name": "value"}`); afterwards any `lit` property is set false.
CityWorld ships torches → redstone torches, lanterns → chains, glowstone, sea lanterns and froglights →
redstone lamps. The vault is exempt: it keeps its own power.

### Biome ground

CityWorld never runs biome surface rules. A biome's top block comes from the `cityworld:ground/<kind>` biome
tags (above), then from the data map `data/cityworld/data_maps/worldgen/biome/ground.json`:

```json
{ "values": { "biomesoplenty:volcanic_plains": { "surface": "biomesoplenty:black_sand", "subsurface": "biomesoplenty:black_sandstone" } } }
```

`subsurface` is optional. See [Biome Mods](Biome-Mods) for when you need it.

## Writing a compatibility pack

A pack is just tag files. To add a mod's wood to every wooden thing CityWorld builds, create:

`data/cityworld/tags/block/build/planks.json` (on 1.20.1: `tags/blocks/build/planks.json`)

```json
{
  "values": [
    { "id": "examplemod:ashwood_planks", "required": false },
    { "id": "examplemod:silverwood_planks", "required": false }
  ]
}
```

Three things to know:

- **Don't set `"replace": true`** unless you mean it. Leaving it out (the default) *adds* to the
  palette; setting it throws away everything CityWorld and vanilla put there.
- **Use `"required": false`.** If the player removes that mod, an entry marked required breaks the
  whole tag and the palette falls back to nothing. Marked optional, it's simply skipped. This is
  also what lets one pack work across several Minecraft versions.
- **You can reference whole tags**, not just blocks — `{ "id": "#examplemod:planks", "required":
  false }` picks up everything that mod tags, including blocks it adds later.

### Taking one block *out* of a palette

Don't like something CityWorld builds with? NeoForge tags support a `remove` list, so you can subtract
a single block without `"replace": true` and re-listing everything else. To keep the cinnabar but drop
the sulfur from the MODERN stone palette:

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

`values` still has to be present, even when empty. `remove` works on every CityWorld line (NeoForge, and
Forge on 1.20.1); removing a block that isn't there is ignored.

Drop the pack in the world's `datapacks/` folder, or in `config/openloader/data/` if you use OpenLoader.
The building palettes are read when the world starts: restart the world (or the server) and **new**
chunks use them — `/reload` is not enough for these, though the fittings, furniture and decoration pools
and the data maps do follow it. Chunks already generated never change, so a fresh world gives the
cleanest look.

## How weighting works, and why your blocks might feel rare

A palette isn't a flat list. Each tag occupies a fixed number of **slots**, and that number doesn't
change when the tag grows.

Classic house walls, for example, give planks 6 slots out of 53. That was six slots when there were six
wood types in the game and it's still six now that there are twelve — so wooden houses are exactly as
common as they always were, and *which* wood gets used is what widened. In the Modern and Apocalypse
styles, plain stone is swapped for `cityworld:build/modern_stones`, which takes 24 slots (76 in all) and
already holds about 30 blocks; the CityWorld End blends in `build/end_stones` on top.

The practical consequence: adding ten modded wood types to `cityworld:build/planks` does **not** make
wooden buildings ten times more likely. It splits the existing wooden share across more woods. That's
deliberate — it stops a heavily modded world from turning every city into a timber yard — but it does
mean that in a pack with lots of wood, any one specific plank becomes uncommon.

**If you want a block to be genuinely prominent, don't add it to a palette — substitute it** for a
block CityWorld already uses a lot ([Block substitutes](#block-substitutes)). Or replace a small palette
outright (`"replace": true`) with just the blocks you want, accepting that you lose the rest.

## Determinism

Palette contents are sorted by block id before anything picks from them, so the same seed always
builds the same city. Two consequences worth knowing:

- Installing or removing a mod that contributes to these tags **will change what a given seed
  generates**. The terrain stays put; the materials shift.
- Already-generated chunks never change. Palette edits show up in new land only.

## Things as a block of yours (wraps, from 7.4)

A schematic fit-out's `wrap` stands a whole schematic as a block of yours. A **wrap file** does the same for things
CityWorld draws itself: `data/<ns>/cityworld/wrap/<name>.json`.

```json
{ "target": "tree", "block": "yourmod:hologram", "odds": 0.3, "under": "yourmod:projector",
  "looks": ["yourlook"], "districts": ["park", "highrise"] }
```

| Field | What it does |
|---|---|
| `target` | `tree`: a tree CityWorld plants (a park's, a garden's), one roll a tree. `street_tree`: the trees of a boulevard (`cities.boulevards`), one roll a street, so a street's trees are all wrapped or none. `art`: the sculpture of a plaza or a roundabout, and what stands on a monument's base, one roll each. |
| `block` | Your block. Every block of the thing is placed as it; if it has a block entity, that is handed the block it stands in for under `cityworld_wrapped`, as `/setblock` writes a block state (`{Name:"minecraft:oak_log",Properties:{axis:"y"}}`; on 26.3 the game's own form there, `{id:"minecraft:oak_log",properties:{axis:"y"}}`). Read it with the game's `BlockState.CODEC`, and if your block entity is also saved in a structure template made on an older version, accept both forms (`Codec.withAlternative`). |
| `odds` | The share wrapped, `0`–`1` (default `1`). The roll comes from the seed and where the thing stands. |
| `under` | A block to put under the thing in place of what it stood on (a projector under a tree of light). Trees only. |
| `looks`, `styles`, `districts` | Where it applies: world looks (`world.look`), world styles, districts. Each empty list is "any". |

Files are read in id order and the first that fits and whose roll comes up is the one. CityWorld ships none, and
with none an untouched world draws exactly what it drew.

## What flies (airborne, from 7.4)

CityWorld's hot-air balloons and flying saucers can be something of yours: `data/<ns>/cityworld/airborne/<name>.json`.

```json
{ "stands_for": "balloon", "structure": "yourmod:aerostat", "height": [26, 44],
  "base": "yourmod:aerostat_station", "tether": "yourmod:cable", "title": "Aerostat", "looks": ["yourlook"] }
```

| Field | What it does |
|---|---|
| `stands_for` | `balloon` (the hot-air balloons over wild land) or `saucer`. |
| `structure` | A structure template (`data/<ns>/structure/<path>.nbt`) set over the middle of the lot's chunk, turned one of four ways. Twenty-four blocks square at most. |
| `height` | How far above the ground its lowest layer hangs: a number or `[min, max]` (default `[24, 40]`). |
| `base` | A template stood on the ground under it (a winch, a mooring mast). Optional. |
| `tether` | A block run up the middle from the base's top (or the ground) to the underside of the thing: build the thing with something at the middle of its lowest layer for it to meet. Optional. |
| `title` | What `/cityfind` and the map call it (default: CityWorld's own name for what it replaces). |
| `weight` | Its share among the files that fit (default `1`). |
| `looks`, `styles` | Where it applies: world looks (`world.look`), world styles. Each empty list is "any". |

Of the files that fit a world one is picked for each balloon or saucer, by weight, from the seed and where it
flies. CityWorld ships none, and with none an untouched world flies exactly what it flew.

An **airship** takes a pack's dress through three pools instead: `#cityworld:fittings/airship_screen` (a block with
a `facing`: a rectangle fourteen long and four high down each flank, on a flat mount of the ship's trim),
`#cityworld:light/airship` (a strip of light along each side of its belly) and, where either is filled,
`#cityworld:light/warning` on its nose and tail fin. One pick of each for a ship. `cities.lots.streetAirships`
flies airships along city streets as well as over wild land.

## Rooms as data (rooms, from 7.4)

A room of a building's floor, or of a house, laid out by a file: `data/<ns>/cityworld/room/<name>.json`. It is
offered beside CityWorld's own rooms, so a pack can bring its furniture mod's arrangements (a desk with its chair and
screen, a couch facing a television) instead of one piece from each pool.

```json
{ "for": ["flat", "office/lounge"], "weight": 2, "size": [3, 3], "requires": ["yourmod"],
  "pieces": [
    { "pool": "cityworld:furniture/drawer", "cell": [1, 0, 0], "facing": "out" },
    { "pool": "cityworld:furniture/tv", "cell": [1, 1, 0], "facing": "out" },
    { "pool": "cityworld:furniture/sofa", "at": "front", "facing": "wall", "count": 3 },
    { "block": "yourmod:coffee_table", "cell": [1, 0, 1], "chance": 0.5, "required": false } ],
  "keep_clear": [[0, 1]] }
```

A room is seen from inside, **facing its wall**: a cell is `[along, up, out]`, along the wall from the left and out
from it (0 against the wall). A building's rooms are three by three; a house's are its rooms, and a file is tried
against each of their walls in turn.

| Field | What it does |
|---|---|
| `for` | What rooms it may be (any one): `flat`, `office`, `office/open_plan`, `office/private`, `office/meeting` and `office/washroom` (from 8.2), `office/lounge`, `library`, `library/stacks`, `library/reading`, `library/lounge`, `store`, `store/books`, `store/tills`, `warehouse`, `warehouse/boxes`, `warehouse/chests`, `warehouse/stacks`, `factory`, `workshop`, `business`, `business/library`, `business/workshop`, `cafe`, `stockroom`, `civic`, `civic/office`, `school`, `courthouse`, `station`, `station/bunks`, `station/cells`, `bunker`; from 8.2 the rooms of a planned public building, `civic/classroom`, `civic/courtroom`, `civic/chamber` (a council's), `civic/dormitory`, `civic/cell`; from 7.6 an Apocalypse vault's `vault/quarters`, `vault/office`, `vault/lab`, `vault/armoury`, `vault/mess` (or `vault` for any of them: each is five by five against the corridor's wall, CityWorld's own furnishing of it weighs 3, and the room keeps its loot chest); a house's `house/kitchen`, `house/dining`, `house/living`, `house/bedroom`, `house/bathroom` (or `house`); from 8.2 the parts of an apartment block's lobby floor, `lobby/reception` (the part by a street door: one a block), `lobby/mail`, `lobby/lounge` (or `lobby` for any of them: a part is a rectangle of the open floor, the file stands against a real wall of it if it has one, and CityWorld's own furnishing of it weighs 1); or `any` (every room a file can be: a building's, a house's, and a building kind's own interior); or a name of your own with a namespace (`yourpack:lab`), which a [building kind](Building-Kinds) names for its floors: an interior made only of the files for it. |
| `weight` | Its share (default `1`): each of CityWorld's own rooms of that kind weighs 1 (a floor of flats has seven, an open-plan office floor ten), a house room's own furnishing weighs 3. |
| `chance` (from 7.6) | How often the file is drawn where it is the one picked (0 to 1, default `1`); the rest of the time the place gets CityWorld's own room. For a room that should be a find: a weight cannot be less than one of CityWorld's own rooms, and some kinds of floor have few of those. |
| `builtin` | `replace` to leave CityWorld's own rooms out wherever this file is offered (default `keep`). |
| `size` | The least room it needs, `[along, out]` (default `[1, 1]`). |
| `requires` | Mod ids (block namespaces) that must be installed, or the file is not read. |
| `looks`, `styles`, `districts` | Where it applies: world looks, world styles, districts. Each empty list is "any". |
| `template` | A structure template (`data/<ns>/structure/<path>.nbt`) built with its front facing north and its back row (its largest z) against the wall, as a spawn's is; it stands centred on the wall. Placed as it is: no swaps or palettes. |
| `pieces` | Blocks placed after the template, each `pool` (a block tag: one pick) or `block`, at a `cell` or `at` one of `wall` (the row against it), `front` (the far row), `corner`, `side`, `middle` or `any`, from a random start, or (from 7.6) `ceiling`: hung over any cell of the floor with its top cell under the ceiling, where every cell under it down to the floor is free (and stays so); `y` lifts a keyword's cell; `facing` is the way the piece looks, `out` (default), `wall`, `left` or `right`, turned by the furniture map like any furniture; `count` places so many, each in its own cell; `chance` (default 1); `required` (default true): if a required piece has nowhere to stand, the room is not drawn. `trail` (from 7.6): a spawn file's `trail`, over the room's floor from the piece: the way it looks, or the next way round that has room. `backed` (from 7.6, default false): the piece stands only with a wall behind it, the other way from the way it looks (a room's `wall` row is the side its furniture is set against, and on an open office floor there is not always a wall there): a suit on its hook, somebody slumped against the wall, a bed's head. A piece in more than one cell (a bed, a fridge) is placed whole or not at all. |
| `keep_clear` | Cells `[along, out]` the room keeps empty for itself (the way to a chair). |

Every cell a room fills must be open floor that nothing keeps clear: not a stairwell or the cell at the head of a
flight, not a door's way through (one already cut, or one an interior wall of that floor may still be given), not a
cell beside a door. A piece stands on the floor or on another piece. If the template or a required piece cannot
stand, CityWorld draws its own room there instead. A room drawn from a file is left alone by the furnishing that
comes after it, a cell round it included.

Which room a place gets comes from the seed and the place, never the lot's dice, so installing a room file changes
only the rooms it is chosen for. With no file offered for a room, nothing is rolled. CityWorld ships four, for
Yuushya Townscape (`cityworld:yuushya/study`, `tv_lounge`, `kitchenette`, `meeting`, read only with it installed).
`treasures.interiors.roomFiles` turns them all off for a world.

## Everything a datapack can touch — the reference

Every CityWorld surface a datapack or mod jar can change, in one place. Paths are for 1.21 and newer; on 1.20.1
the folders are `tags/blocks/`, `tags/items/` and `loot_tables/` (see the
[Beginner's guide](Beginners-Guide-to-Datapacks)). Data maps and registries use the same path on every version.

**Registries** — one JSON file per entry under `data/<namespace>/cityworld/<registry>/<name>.json`:

| Registry | What an entry is | Documented |
|---|---|---|
| `cityworld/world_settings` | a world type's settings (`modern`, `apocalypse`, `default`) | [Configuring CityWorld](Configuring-CityWorld) |
| `tags/painting_variant/paintings`, `tags/painting_variant/look/<look>/paintings` (namespace `cityworld`) | from 7.4: the paintings CityWorld hangs, in place of the game's, of any size: a picture is hung only where its whole rectangle is clear wall, and a bigger one is likelier than a small one where both fit (the look's tag first, then the general one, then every placeable painting) | this row |
| `cityworld/wrap` | a tree, a boulevard's trees or a piece of plaza art stood as a block of yours (from 7.4): a hologram of it | [Things as a block of yours](#things-as-a-block-of-yours-wraps-from-74) |
| `cityworld/room` | a room laid out by a file, from a structure template, pieces, or both (from 7.4), beside CityWorld's own rooms | [Rooms as data](#rooms-as-data-rooms-from-74) |
| `cityworld/airborne` | a structure template in place of CityWorld's hot-air balloon or flying saucer (from 7.4), on a tether from a base if you like | [What flies](#what-flies-airborne-from-74) |
| `cityworld/schematic_fitout` | block swaps and item frames inside a schematic building | [Schematic fit-outs](#schematic-fit-outs) |
| `cityworld/shop_kind` | a shop trade under another name: its sign, counter, wares, stock and keeper | [Kinds of shop](#kinds-of-shop-from-74) |
| `cityworld/zoo/animal`, `cityworld/zoo/habitat` | a zoo resident and its pen's look | [Zoos](#zoos) |
| `cityworld/vehicle` | a parked vehicle (Immersive Vehicles or Ultimate Car Mod; from 7.4 any mod's own entity) | [Parked vehicles](#parked-vehicles-immersive-vehicles), [Ultimate Car Mod](#ultimate-car-mod-from-70), [Any mod's own vehicles](#any-mods-own-vehicles-from-74) |
| `cityworld/pole_signs` | a road-sign pack on Immersive Vehicles' poles | [Road signs](#road-signs-on-immersive-vehicles-poles-from-70) |
| `cityworld/spawn` | anything placed by lot, district, place, style or schematic | [Spawns](#putting-anything-in-the-city-spawns-from-70) |
| `cityworld/zone` | a kind of zone (from 7.7): a stretch of the world, or a whole city on vanilla land, drawn in a look and a state of its own | [Zones: a look by place](#zones-a-look-by-place-from-77) |
| `cityworld/station` | a kind of railway station (from 8.0): which cities and biomes it is for, and what its platform, canopy, building, forecourt and footbridge are made of | [Station kinds](#station-kinds-from-80) |
| `cityworld/road` | a kind of road (from 8.0): what a road is made of by district, main road or side street, style, look and zone | [Kinds of road](#kinds-of-road-from-78) |
| `cityworld/look_swap` | block swaps for the worlds of one look (`world.look`): a look's own substitutes | [A look for one world type](#a-look-for-one-world-type-and-palettes-by-district-from-74) |
| `cityworld/building` | a kind of building (from 7.4): placement, floors, walls, roof, palette, rooms, loot. CityWorld ships `fire_station`, `police_station` and four places of worship (`church`, `synagogue`, `mosque`, `temple`) | [Building Kinds](Building-Kinds) |
| `cityworld/palette_theme` | a biome theme: the biomes whose buildings read `palette/biome/<theme>/<part>` | [Palettes by biome](#palettes-by-biome-from-73) |
| `spawn_pool_world/<name>.json` (Cobblemon's registry, any namespace) | Pokémon spawns keyed on CityWorld's `markers` (`cityworld:city`, `cityworld:sewer`, `cityworld:district/<family>`…) | [Cobblemon](#cobblemon-what-the-city-tells-its-spawner-from-71) |
| `cityworld/npcs/gym_leader_<type>.json`, `cityworld/dialogues/gym_leader.json` (Cobblemon's registries) | the eight gym leaders' NPC classes and their challenge dialogue; override to change names, parties or words | [Cobblemon](#cobblemon-what-the-city-tells-its-spawner-from-71) |

**Schematics** (from 7.4) — `data/<namespace>/cityworld/schematics/<family>/<name>.schem` (or `.nbt`,
`.litematic`, `.schematic`) with an optional `.yml` sidecar beside it: buildings shipped by a mod or datapack, the
family folder in lower case. See [Custom Schematics](Custom-Schematics).

**Data maps** — `data/cityworld/data_maps/<kind>/<name>.json` (always the `cityworld` namespace; a pack's file
merges with CityWorld's on NeoForge and **replaces** it on 1.20.1):

| Data map | What it does | Documented |
|---|---|---|
| `block/substitute.json` | swap a block, or a weighted mix, everywhere CityWorld places it | [Block substitutes](#block-substitutes) |
| `block/unlit.json` | what a light becomes with **Working lights** off | [Unlit lights](#unlit-lights) |
| `block/furniture.json` | which way a furniture block faces (`facingOffset`), its multi-block `layout` (from 7.6 a cell may be turned from the piece, `turn`, or be a held cell of level-0 light), the properties it is placed with (`props`, `vary`, `reconnect`), and from 7.4 its companion above (`top`) and how far its model reaches (`spread`) | [Mod authors](#mod-authors-supporting-cityworld-from-your-side) |
| `worldgen/biome/ground.json` | a biome's surface and subsurface block | [Biome ground](#biome-ground) |
| `worldgen/structure_set/placed_sets.json` | a structure set placed under a condition (each entry carries `neoforge:conditions`): `allow` (default true; false takes a tagged set away), `wild` (keep it out of the city). Ships vanilla's villages and Cobblemon's ten sets, guarded on Cobblemon | [Configuring CityWorld → structures](Configuring-CityWorld#structures--which-vanilla-and-mod-structures-this-world-places) |
| `worldgen/structure/structure_fit.json` | how the ground meets a vanilla or modded structure: `clearance` (blocks of flat ground kept round it), `beard` (ground built up to its floor), `shave` (ground cut down to its box), `reserve` (keep the city off the chunks its surfacing pieces touch — for an underground structure with an entrance that comes up through the ground) | [Configuring CityWorld → structures](Configuring-CityWorld#structures--which-vanilla-and-mod-structures-this-world-places) |

**Block tags** — `data/cityworld/tags/block/<family>/<name>.json`:

| Family | What the pool is for | Documented |
|---|---|---|
| `build/*` | the building palettes by kind of block (`planks`, `wool`, `concrete`, `modern_stones`…) | [The palettes](#the-palettes) |
| `palette/<part>`, `palette/<style>/<part>` | one part of a building, a street, a greenhouse or a zen garden (48 parts), optionally for one style | [Per-part palettes](#per-part-palettes-from-614) |
| `palette/look/<look>/<part>`, `palette/look/<look>/district/<district>/<part>`, `palette/district/<district>/<part>` | the same parts for a world that names the look (`world.look`), and for one district | [A look for one world type](#a-look-for-one-world-type-and-palettes-by-district-from-74) |
| `palette/biome/<theme>/<part>` | the same parts for buildings in one biome theme (read first) | [Palettes by biome](#palettes-by-biome-from-73) |
| `look/<look>/<pool>`, `look/<look>/district/<district>/<pool>`, `district/<district>/<pool>` | a copy of ANY pool on this page for a world that names the look, and for one district of it or of any world (read while a chunk there is drawn) | [A look for one world type](#a-look-for-one-world-type-and-palettes-by-district-from-74) |
| `furniture/<role>` | what furnishes a room by role: `chair`, `table`, `sofa`, `desk`, `counter`, `cabinet`, `drawer`, `wardrobe`, `sink`, `bath`, `toilet`, `bookshelf`, `lamp`, `floor_lamp`, `bed`, `shelf`, `crate`, and the kitchen and office appliances `stove`, `fridge`, `freezer`, `microwave`, `toaster`, `cutting_board`, `bin`, `computer`, `tv`, `workbench`, `ceiling_fan`, `washer` | [Furniture](#furniture) |
| `decor/*` | tabletop, floor and wall scatter (`surface`, `floor`, `wall`, `desk`, `rug`, `feast`, `stove_top`, `hanging_light`, `curtain`, `exit_sign`), a home's `pet`, and the APOCALYPSE-only `grim_floor`, `grim_surface`, `grim_wall`; a hospital's `ward` (along a ward's wall between the beds), `sick_bay` (on its desks), `lab_bench`, `lab_machine` and `lab_glass` (its lab stations), from 7.6 | [Decoration](#furniture) |
| `road_kit/<surface>/*`, `street_lamp/<lamp>/post` | a road surface's line, crossing, manhole and kerb pieces, and a lamp's post, named for a mod that does not name them by CityWorld's rule | [Fittings](#fittings) |
| `roof_kit/<slope>/outer|inner|ridge` | a roof kit's corner and ridge pieces, named by its slope (`fittings/roof_kit`) | [Fittings](#fittings) |
| `utility_pole/<pole>/arm|wire` | a utility pole's arm and wire, named by its pole (`fittings/utility_pole`) | [Fittings](#fittings) |
| `traffic_light/<head>/post` | a traffic light's post, named by its head (`fittings/traffic_light`) | [Fittings](#fittings) |
| `cover` | what a spawn file's block may stand in place of: moss carpet, leaf litter, grass, flowers, snow (7.6) | [Spawns](#putting-anything-in-the-city-spawns-from-70) |
| `shop/*` | a shop's wares by trade (`shop/<trade>/wares`, `shop/wares`), what hangs on its walls (`shop/<trade>/wall`) and what stands on its counter (`shop/till`); all empty as shipped | [Fittings](#fittings) |
| `fittings/*` | doors (`door`, `interior_door`, `store_door`, `industrial_door`, `garage_door`), `trapdoor`, `window`, `roof`, `stairs`, `railing`, fences (`fence`, `farm_fence`, `gate`, `site_fence`, `site_wire`), `sign`, `hanging_sign`, `shop_sign`, `crane_hook`, `crane_line`, `atm`, `healing_machine`, `pc`, `pasture` (Cobblemon) and `atm_base` (the block an ATM stands on), `zoo_fence` (a zoo pen's fence), `park_bench` (a park's seats), `airship_screen` (an airship's flanks), and the road kit `road`, `path`, `track`, `skybridge`, `rope_bridge`, `roof_kit`, `block_car`, `block_car_wreck` (7.6), `utility_pole`, `traffic_light`, and the subway's track `rail`, `rail_booster`, `rail_ruined`, `rail_buffer_stop`, `rail_stop`, the electric line's `rail_electric`, `rail_electric_booster`, `rail_electric_buffer_stop`, `rail_electric_stop` and its `rail_battery` (Railcraft) | [Fittings](#fittings) |
| `light/*` | `street_lamp`, `garden`, `tiki`, `warning`, `airship` (the strip along an airship's belly) | [Fittings](#fittings) |
| `farm/*` | `crops`, `flowers`, `tall_flowers`, `soil`, `paddy`, `produce`, `compost`, `bales` | [Farms](#farms) |
| `loot/never` | containers that are machines, not storage: they are never given loot (a furnace-like mod block that would otherwise be filled). From 8.2 whatever cooks as a furnace does or brews as a brewing stand does is left alone without being listed, and so are the `stove`, `microwave`, `toaster` and `coffee_machine` pools | [Loot Tables](Loot-Tables) |
| `loot/food` | containers that hold one thing being prepared (a cutting board, a skillet): they get a single food item from `#cityworld:kitchen/food` instead of the lot's loot | [Loot Tables](Loot-Tables) |

**Entity type tags** — `data/cityworld/tags/entity_type/<family>/<name>.json` (`tags/entity_types/` on 1.20.1):

| Tag | What it feeds | Documented |
|---|---|---|
| `subway/locomotive`, `subway/carriage`, `subway/electric_locomotive` | the trains parked at subway platforms (Choo Choo's; Railcraft's electric locomotive on an electric line) | [Train mods](#train-mods-the-subways-track-stops-and-parked-trains-from-72) |

**Item tags** — `data/cityworld/tags/item/<family>/<name>.json`:

| Tag | What it feeds |
|---|---|
| `kitchen/food` | the one item a `loot/food` block holds |
| `armoury/weapons`, `armoury/armour` | the vault armoury: weapons in item frames, armour on stands (the slot is read from the item) |
| `museum/artifacts`, `museum/relics`, `museum/armour` | museum exhibits, shown worn and in cases |

**Worldgen tags** — `data/cityworld/tags/worldgen/<kind>/<name>.json`:

| Tag | What it does | Documented |
|---|---|---|
| `biome/surface_pool`, `biome/shore_pool`, `biome/ocean_pool`, `biome/cave_pool`, `biome/nether_pool` | biomes placed outright on land, the beach course, the sea, underground, and in the ruined Nether | [Biome pools](#biome-pools) |
| `biome/ground/<kind>` | which biomes get which ground (`gravel`, `sand`, `stone`, `podzol`, `coarse_dirt`, `mud`, `basalt`, `terracotta`…) | [Biome ground](#biome-ground) |
| `configured_feature/orchard/{temperate,cold,dry,tropical}` | the fruit trees an orchard grows, by climate (Pam's trees, vanilla cherry) | [Farms](#farms) |
| `configured_feature/nether_trees` | the trees the ruined Nether's cover grows | — |
| `structure/carve_cavern` | structures given a cavern of their own in CityWorld's terrain (bastion remnants) | — |
| `structure_set/allowed` | which vanilla and mod structure sets generate | [Configuring CityWorld](Configuring-CityWorld#structures--which-vanilla-and-mod-structures-this-world-places) |
| `structure_set/off_by_default` | sets a world made with 7.3+ leaves out while it places every other (mineshafts) | [Configuring CityWorld](Configuring-CityWorld) (`structures`) |
| `structure_set/wilderness_only` | sets kept out of the city's platmaps | [Biome Mods](Biome-Mods#keep-a-mods-structures-out-of-the-city-set-by-set) |

**Loot tables** — `data/cityworld/loot_table/chests/<name>.json`: every table and its `_extra` hook are listed on
[Loot Tables](Loot-Tables); a schematic's own table is `chests/schematic/<name>`. The loot modifier
`cityworld:linked_table` (7.2.0) rolls another table, mod additions and all, into any of them: [Loot
Tables](Loot-Tables#vanilla-loot-and-loot-mods-lootlinker).

**Schematics** for one install are files, not data: `config/cityworld/schematics/<Family>/` with a `.yml` sidecar
(a mod or datapack ships them under `data/`, above) — [Custom Schematics](Custom-Schematics). Worked examples of
all of the above, start to finish: [Examples](Examples).

