# Loot tables

Every container CityWorld places, from a house's chest to a furniture mod's cupboard or a schematic's barrels, is
filled from a loot table in CityWorld's own namespace, `cityworld:chests/...`. This page explains how to change
what they hold, and lists every table.

> **Why other loot mods don't reach CityWorld's chests.** Most loot mods add their items to *vanilla's* tables
> (`minecraft:chests/abandoned_mineshaft`, `minecraft:chests/end_city_treasure`, ...). CityWorld's containers use
> their own tables, so those additions never show up there. To get a mod's items into CityWorld's chests, add them
> to CityWorld's tables with one of the methods below. Vanilla structures that generate in a CityWorld world
> (strongholds, trial chambers, ancient cities, and any you turn back on) keep vanilla's tables, so loot mods do
> reach those. **The LootLinker add-on** (CityWorld 7.2.0+) links vanilla's tables into the city's, mod additions
> and all: see [Vanilla loot and loot mods](#vanilla-loot-and-loot-mods-lootlinker).

> **On the "junk".** The everyday tables are deliberately ordinary. Most places in a city are homes, offices and
> shops, and a drawer in an office holds paper, candles, a clock or some bread. Since 6.10.0, Modern and
> Apocalypse worlds have their own everyday tables (see below), and about one container in thirteen also holds
> something worth having: an emerald, a diamond, an enchanted book. How often is the world setting
> `treasures.oddsOfFinds` ("Finds in drawers" in Customize). Classic worlds keep the original CityWorld's.
> The good stuff is in the places you go looking for it: the Apocalypse vault (better the deeper you go, best on
> the bottom floor), bunkers, mines, the hospital and the radio tower hut. Shops and mall stores hold their trade's
> stock (a butcher has meat, a bookshop has books). If your pack wants richer cities, the `_extra` hooks below are
> the easy way to add to all of it.

## Three ways to change the loot

All three are ordinary datapack or modpack techniques. Put a datapack in the world's `datapacks` folder, or ship it
in a mod; KubeJS-style tools work too. Loot tables load with the datapack, so `/reload` picks up a change for
containers that have not been opened yet. Containers already opened keep what they rolled.

### 1. Add items with an `_extra` hook (recommended)

Nearly every table ends by rolling an **empty** table named after it plus `_extra`: `chests/building` rolls
`chests/building_extra`, `chests/vault_floor3` rolls `chests/vault_floor3_extra`, and so on. CityWorld ships those
empty. Replace one in your datapack and your items join that table's rolls, without copying or replacing
CityWorld's own contents. A CityWorld update that changes its tables won't clash with yours.

`data/cityworld/loot_table/chests/building_extra.json` (on **1.20.1** the folder is `loot_tables`, plural):

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        { "type": "minecraft:item", "name": "minecraft:diamond", "weight": 1 },
        { "type": "minecraft:item", "name": "minecraft:emerald", "weight": 3 },
        { "type": "minecraft:item", "name": "mymod:canned_beans", "weight": 10 }
      ]
    }
  ]
}
```

The `_extra` table is rolled as **one entry** among the parent table's (weight 15 in `building`), so each roll has
a chance of landing on your hook; within it, your own pools and weights apply. **Expect it in only some chests:**
measured on 1.20.1, `building` reaches its hook in about one chest in five (380 of 2,000 rolls), so a few empty-
looking chests do not mean the datapack failed. To check that it loaded, roll the hook itself:
`/loot give @s loot cityworld:chests/building_extra`. More `rolls` in your `_extra` table give more items in the chests
that reach it, not more chests. To put your items in every chest, replace the parent table (method 2) or use a loot
modifier (method 3).

The example above works on every Minecraft version CityWorld supports. If you set counts or other functions, write them the way your Minecraft version
expects. 26.3 changed the loot format, so compare with a vanilla table from the same version.

### 2. Replace a whole table

Put a file at the same path as CityWorld's (for example `data/cityworld/loot_table/chests/hospital.json`) and
yours is used instead. For `building`, `nightstand` and `food`, a Modern world reads `chests/modern/<name>` and a
ruined Apocalypse world `chests/apocalypse/<name>`, so replace the one your world uses (the `_extra` hooks are
shared, so method 1 needs no such care). That gives full control, but you take over the whole table, including keeping its
`_extra` reference if you want packs layered on top of yours to keep working.

### 3. A loot modifier, or your pack's loot tool

Loot modifiers can target CityWorld's tables by id like any other table. With NeoForge's global loot modifiers,
use the `neoforge:loot_table_id` condition (`forge:loot_table_id` on 1.20.1 Forge) with an id such as
`cityworld:chests/radio_tower`. LootJS and similar tools take the same ids. This is how a mod adds a guaranteed
quest item to one kind of chest without touching anyone else's.

If you use a loot mod that has a config list of tables to modify, add the `cityworld:chests/...` ids from the
list below to it.

### Vanilla loot and loot mods: LootLinker

A loot mod usually adds its items to vanilla's tables with a **loot modifier**, and a modifier runs only when a table
is rolled as itself: a `minecraft:loot_table` entry in a CityWorld table (or NeoForge's `neoforge:add_table`) rolls
the vanilla table *raw*, so it brings vanilla's items and none of the mods'. CityWorld 7.2.0 adds a loot modifier of
its own, `cityworld:linked_table`, that rolls a table as itself into a CityWorld container's loot:

```json
{ "type": "cityworld:linked_table", "conditions": [],
  "targets": [ "cityworld:chests/mine" ],
  "table": "minecraft:chests/abandoned_mineshaft",
  "chance": 0.4,
  "max_stacks": 3 }
```

`targets` are the CityWorld tables it adds to (the list below), `table` the one it rolls, `chance` how often
(default 1), `max_stacks` how many of its stacks are kept at most, picked at random (default 2: a drawer is small).
Put the file in `data/<your pack>/loot_modifiers/` and list it in `data/neoforge/loot_modifiers/global_loot_modifiers.json`
(1.21.x) or `data/forge/loot_modifiers/global_loot_modifiers.json` (1.20.1); 26.x loads every file in the folder
without a list. `targets` keeps one file valid on every version (the table-id condition is named differently on each).

**On Fabric** (every version) the same files work: Fabric has no loot modifiers, so CityWorld reads them itself, from the
same folder and the same `data/neoforge/loot_modifiers/global_loot_modifiers.json` list (drop a link from the list
and it is gone on both loaders). A Fabric mod adds its loot straight into vanilla's tables as they load, so a link
carries it there too. One difference: a link with no `targets` reaches CityWorld's own tables only.

**LootLinker** is a ready-made set of these, a data-only add-on jar: the vault gets simple
dungeon, mineshaft, stronghold and ancient-city loot as it deepens; armouries and bunkers a pillager outpost's,
weaponsmith's and armourer's; mines a mineshaft's; sewers a dungeon's and an underwater ruin's; warehouses a
shipwreck's supplies; each shop and mall store with a village trade that trade's village chest; and homes, at 6% and
4%, a plains or taiga house's. Its README has the chances; every link is one file you can change.
[Get LootLinker on CurseForge](https://www.curseforge.com/minecraft/mc-mods/cityworld-lootlinker).

### Turning loot off

The world settings `treasuresInBuildings`, `treasuresInBunkers`, `treasuresInMines` and `treasuresInSewers`
(and their `oddsOfTreasureIn...` chances) control CityWorld's dedicated loot chests: closets, storerooms and
kitchenettes in buildings, and the treasure chests in bunkers, mines and sewers. See
[Configuring CityWorld](Configuring-CityWorld). They do not stop furniture and other containers getting a table.
To empty a kind of container completely, replace its table with an empty one (`"pools": []`).

### Schematic buildings

A pasted schematic's containers take the table named by its `.yml` sidecar's `Loot:` key if it has one; otherwise
`cityworld:chests/schematic/<name>` when such a table exists (the name lower-cased, spaces as underscores, anything
but letters, digits, `_`, `.` and `-` dropped); otherwise the default for where it stands. So a datapack can give one building its own loot without editing the schematic.

### Lootr

CityWorld's containers are standard loot-table containers, so Lootr (per-player loot) works with them.

## Every table

All ids are `cityworld:chests/<name>`. "Hook" is whether `<name>_extra` exists for you to fill.

### Buildings, homes and shops

`building`, `nightstand` and `food` come in three versions. A **Modern** world (and an Apocalypse world's pristine
`/cityworld` twin) rolls `chests/modern/<name>`: an office's paper, books and candles, a kitchen's bread and
fruit. A ruined **Apocalypse** world rolls `chests/apocalypse/<name>`: scrap, string, bone, arrows, spoiled food.
Every other style rolls the shared `chests/<name>`, the original CityWorld's. A share of the Modern and Apocalypse
containers, set by `treasures.oddsOfFinds` (default 1 in 13), roll `chests/<style>/<name>_find` instead: the same
table plus one find (an emerald, iron, a diamond, an enchanted book...). All of them end in the same `<name>_extra`
hook. The vault's mess-hall store is the Modern `food` table in every world: the vault kept its seals.

| Table | Where | Hook |
|---|---|---|
| `building` (+ `modern/building`, `apocalypse/building`) | The default for a building's containers: closets, storerooms, and furniture-mod storage in houses, offices and apartments | yes |
| `nightstand` (+ `modern/`, `apocalypse/`) | Bedside drawers, and the chests and barrels furnished rooms keep against a wall | yes |
| `food` (+ `modern/`, `apocalypse/`) | Kitchenettes, and the vault's food barrels; from 8.2 also a home's or an office's fridges, kitchen units and wall units | yes (shared) |
| `bathroom` | From 8.2: bathroom cabinets (towels, bottles, paper, now and then a potion) | yes |
| `laundry` | From 8.2: washing machines, dryers and the cupboard under a sink (wool, leather clothes, a bucket) | yes |
| `shop` | A shop's stock when the shop has no trade of its own | yes |
| `shop_apothecary` · `shop_armourer` · `shop_bookshop` · `shop_builders_merchant` · `shop_butcher` · `shop_cartographer` · `shop_cobbler` · `shop_draper` · `shop_fishmonger` · `shop_fletcher` · `shop_greengrocer` · `shop_newsagent` · `shop_toolsmith` · `shop_weaponsmith` | Street shops, by trade: their counters, shelves and storerooms | yes |
| `mall_art` · `mall_bakery` · `mall_books` · `mall_cafe` · `mall_department` · `mall_electronics` · `mall_fashion` · `mall_florist` · `mall_food` · `mall_furniture` · `mall_gifts` · `mall_grocer` · `mall_hardware` · `mall_jeweller` · `mall_music` · `mall_pets` · `mall_pharmacy` · `mall_sports` · `mall_toys` · `mall_pokemart` (*with Cobblemon*: a Poké Mart unit, drawn only while the mod supplies `#cityworld:fittings/pc`) | Shopping-mall stores, by kind | yes |
| `hospital` | The hospital campus: medicine and supplies | yes |
| `warehouse` | Industrial buildings and warehouses, and the yards of storage lots | yes |
| `storage_shed` | The lock-up units on storage lots | yes |
| `radio_tower` | The radio tower hut's chest (copper, redstone, spares) | yes |
| `fire_station` | Every container in a fire station (7.4): water buckets, an axe, ladders, a red helmet and jacket, fire-resistance potions, food | yes |
| `police_station` | Every container in a police station (7.4): a crossbow and arrows, a shield, iron and chainmail armour, a spyglass, paperwork, emeralds, cookies | yes |
| `worship` | Every container in a church, synagogue, mosque or temple (7.4): candles, books and paper, bread, honey, apples, wool, a lantern, gold nuggets and emeralds, now and then a bell or a music disc | yes |
| `pokecenter` | A Pokémon Center's chests: potions, status cures, Poké Balls, berries, candy (*Cobblemon*; the table is skipped at load without it) | yes |
| `gym` | A gym's prize chests: rare candy, Ultra Balls, Max Revives, emeralds (*Cobblemon*) | yes |
| `shop_pokemart` | The Poké Mart's stock: Poké Balls, potions, cures, candy (*Cobblemon*; written with the shop tables by `scripts/gen_cobblemon_loot.py`). **1.20.1:** these three tables hold vanilla stand-ins (Forge 1.20.1 cannot skip a table whose mod is absent), so add Cobblemon's items there through the hooks | yes |
| `schematic/winchester` | The Winchester schematic (an example of a per-schematic table) | — |

### Underground

| Table | Where | Hook |
|---|---|---|
| `sewer` | Sewer treasure chests | yes |
| `mine` | Mine treasure chests | yes |
| `bunker` | Bunkers under the hills | yes |

### The Apocalypse vault

The vault is four to eight levels deep (fewer where the world's floor is close), and its loot gets better floor by
floor. Each room kind has a table, and a deeper floor's table is that room's table **plus** a depth bonus,
`vault_floor1` to `vault_floor3`, spread over the levels (in a vault of four or more levels the bottom floor gets
`vault_floor3`).

| Table | Where | Hook |
|---|---|---|
| `vault_quarters` · `vault_office` · `vault_armoury` · `vault_ammo` | The vault's rooms at entry depth (ammo: the armoury's shelves and crates) | yes |
| `vault_floor1` · `vault_floor2` · `vault_floor3` | The depth bonus added on each deeper floor; fill these hooks to add to a whole floor at once | yes |
| `<room>_floor1` to `<room>_floor3` (e.g. `vault_quarters_floor2`) | A room on a deeper floor: the room's table plus that floor's bonus | — (use the room's or the floor's hook) |

### Notes from before (7.6)

`chests/notes` is a dozen written books, one a roll: memos, lab logs and notices from the people who were there
when it went wrong ("Day 40. Subject 12 has learned to open its own enclosure..."). A ruined **Apocalypse** world's
drawers roll it now and then (`apocalypse/building` at 2 in 129, `apocalypse/nightstand` at 3 in 85), and the
vault's offices and quarters more often (`vault_office` at 8 in 76, `vault_quarters` at 5 in 73). No other
world has them. To write your own, replace `data/cityworld/loot_table/chests/notes.json` with a pool of
`minecraft:written_book` entries; to have none, replace it with an empty table (`"pools": []`).

### The outlands and farms

| Table | Where | Hook |
|---|---|---|
| `farmworks` · `farmworks_output` | Farms: supplies, and the barns' produce | yes |
| `woodworks` · `woodworks_output` | Woodworks: supplies, and the cut timber | yes |
| `stoneworks` · `stoneworks_output` | Stoneworks and gravel works: supplies, and the cut stone | yes |
| `pond` | The fish pond's barrel | yes |

Every table's contents can be read in the mod jar (`data/cityworld/loot_table/chests/`) or on
[GitHub](https://github.com/Sablednah/CityWorld-ReForged/tree/master/src/main/resources/data/cityworld/loot_table/chests).
