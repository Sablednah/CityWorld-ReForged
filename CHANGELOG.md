# Changelog

All notable changes to the modern port of CityWorld — NeoForge, and MinecraftForge on 1.20.1.

Settings and terrain changes only affect **newly generated chunks** — existing chunks never
regenerate, so a fresh world (or unexplored land) is needed to see worldgen fixes.

## 8.3.0 (2027-01-01)

### Added
- **DragN's Valiant Vehicles** (Minecraft 1.20.1, issue #18): its cars, SUVs, pickups, classics, sports cars and motorcycles
  are parked in the car parks and at the kerb, and its horse and livestock trailers, with a pickup now and then, stand on
  the farms. Nothing to set up; see "DragN's Valiant Vehicles" in PALETTES.md for the files. Only in newly made land. Not
  in Apocalypse worlds, whose cars are wrecks.
- **For pack makers: `"at": "clearing:3x7"`** in a spawn file finds a clear, level patch of ground that wide and that
  long, and stands the thing in the middle of it heading along it.

### Fixed
- A spawn file that names a `vehicle` places none in a world with **Parked vehicles** off (`roads.vehicles.enabled: false`).

## 8.2.1 (2027-01-01)

### Fixed
- **With C2ME, a square hole in a city where bees should be** (issue #20). Making a bee reads the live world's random
  numbers, which C2ME refuses to a generating thread: the chunk of a flower forest biodome or of a zoo's bee pen was lost,
  with its neighbours, and the world could not be saved in full afterwards. Bees are now put in the way the cars are,
  and so is any other animal that is refused like that (a zoo takes another mod's animals). A chunk that was lost is
  made again when it is next loaded. On Minecraft 1.20.1 and 1.21.1, in 8.2.0 and older; the bee of newer versions does not
  do it.

## 8.2.0 (2026-12-31)

### Added
- **Houses have gardens.** A house beside a road now mostly has a garden round it: a plain wooden fence, a hedge
  of leaves that never decay, or a picket fence when a pack has one (`#cityworld:fittings/garden_fence`, empty as
  shipped; its gate is the block named as the fence with `_gate`). There is a gate on the road side nearest a front
  door, a path from that door to the gate, and beside the gate a mailbox when a pack has one
  (`#cityworld:fittings/house_mailbox`: Decocraft's two are in it, and in a world with gardens Decocraft's
  mailboxes no longer stand at random along the pavements). Neighbours share one fence, never two. Where a door
  opens straight onto the edge of the lot the fence stops for it.
- **Back yards.** The lots in the middle of a block of houses, which were wild ground, are now mostly the back yard
  of one of the houses they touch: fenced as that house is, open to it, and laid out as a lawn with a flower
  border, as beds between paths, or with a patio and a table, sometimes with a tree and a garden piece
  (`#cityworld:fittings/garden_decor`, `garden_flower`, `garden_path`, `hedge`). Sometimes a yard is halved
  between two houses, a fence across its middle. Streets are five chunks apart, so the two houses are round the
  corner from each other, not back to back. Settings `cities.lots.gardens` (`fenced`, the shares `picket`, `fence`
  and `hedge`, `backYards`, `shared`, `mailboxes`, `trees`, or `enabled: false`). Worlds made with 8.2 or later.
- **Sand gardens and stepping stones.** One back yard's part in five is a sand garden: raked sand inside a rim of
  lawn, the rake's lines running the long way and ringing a rock, stepping stones in from the house's side
  (`cities.lots.gardens.sandGardens`). It is laid from the zen garden's palette parts (`park/zen_ground`,
  `park/zen_rock`, `park/zen_step`), so a pack's raked sand and stones that fill those for parks are in gardens too.
  And where a pack's stepping stone is a thin piece, three gardens in ten have their way to the front door laid in
  stones on the grass in place of a paved path (`cities.lots.gardens.steppingStones`).
- **Strip lights, for a pack that has them.** Two new pools, empty as shipped: `#cityworld:light/strip` and
  `#cityworld:light/strip_broken` (one that flickers). With a strip light in the pool, the lines of end rods along a
  subway's tunnels and stations are strips mounted on the wall, one in twenty-five the broken one (in a ruined
  subway two in five are gone and two in five broken); and in worlds made with 8.2 most floors of offices, shops,
  works and government buildings are lit by pairs of strips on the ceiling in place of hanging lights
  (`treasures.interiors.lights.strips`, `.flickering`, `.subwayFlickering`). A block with `face` and a horizontal
  `facing`, as a lever has, is mounted on the wall or ceiling it is beside.
- **Floors of flats are planned.** In an apartment block, each floor above the lobby now has a hall from the
  stairs, flats with one front door each onto that hall, and rooms that open only into their own flat: a living
  room behind the front door, bedrooms and a bathroom at the ends, a kitchen or dining room between. Each room is
  furnished as what it is (a pack's `house/kitchen`, `house/bedroom` ... room files are used here too). Players
  had found "residential rooms that just led into each other". In worlds made with 8.2 or later; settings
  `treasures.interiors.flats` (`planned`, `flatSize`, `roomSize`). What is left too narrow to
  live in beside a stairwell is a store room off the hall. In such a world no block of flats has an atrium.
- **Studio floors.** Where a floor is too small for flats off a hall (a block one chunk across, the narrow upper
  storeys of a stepped tower) it is one studio: a small lobby at the head of the stairs with the front door in
  its side, the bathroom walled off beside it where there is room, and the rest one open room with a place to
  sleep, to cook, to eat and to sit. The chunks of one building on a narrow storey are open to each other, one
  loft. For this an apartment block's stairs are the kind that turns back on a landing, entered and left at the
  same end. Setting `treasures.interiors.flats.studios`. A lone chunk set in by three blocks or more has only a
  ring two blocks wide round its stairs: that is storage, below.
- **Fitted kitchens and bathrooms, and storage floors.** A kitchen is a run of units with a sink, a cooker and a
  fridge, wall units, shelves and a hood over it, round a corner in a big room and on both sides of a narrow one.
  Nearly every flat has one, a studio a shorter run. A flat of one or two rooms has a small bathroom of its own beside
  the front door or along one side, from twenty blocks of floor (`flats.bathroomFrom`). A small bathroom has a shower, a middling one a bath, a large
  one both, with a cabinet over the basin and a towel rack. Houses have them too. A storey of an apartment block too
  small to live on is storage: crates and racks, a caretaker's corner, a boiler on the top floor. Twelve new pools for
  furniture packs, empty as shipped (`shower`, `basin`, `towel_rack`, `bathroom_cabinet`, `oven_hood`, `wall_unit`,
  `spice_rack`, `knife_rack`, `dryer`, `kettle`, `blender`, `jar`). Settings `treasures.interiors.kitchens`,
  `.bathrooms` and `.flats.storage`. Worlds made with 8.2 or later.
- **Offices and shops are planned.** An office floor is now cubicles or free desks with private offices along the
  walls, meeting rooms with a long table, a copier and a tea corner; there are more private offices the higher you go,
  and the top of a tall building is an executive floor with a boardroom. A shop has a checkout with its tills near the
  door and rows of goods behind it, laid out by trade: rails and a fitting corner in a clothes shop, a chiller along the
  wall of a food shop, bookcases, pegs of tools. Signs, shopkeepers and stock are as they were. Ten new furniture pools,
  empty as shipped, let a pack supply the pieces (PALETTES.md). Room files are offered a planned floor's meeting rooms
  and private offices, and no longer its open floor. In worlds made with 8.2 or later; settings
  `treasures.interiors.offices` and `treasures.interiors.shops`.
- **A corner shop is a shop downstairs and a home upstairs.** The house's ground floor is planned as a store's is: a
  checkout by the street door, rows and walls of goods by trade, a shop window to the road, most of its dividing walls
  gone and a wide way through any that stay. Upstairs is a home: a living room round the stairs, a kitchen, a bedroom
  and a bathroom, with a home's things in its cupboards, and the family lives there. Before, the shop's racks stood
  among the house's sofas and beds. In worlds made with 8.2 or later; settings `treasures.interiors.shops.cornerShops`
  and `.cornerOpen`.
- **Goods stand two high in the shops under the arches** and wherever else a trade's racks are stood, where the rack
  fills its block. In worlds made with 8.2 or later.
- **An office floor has a washroom.** A row of cubicles for everyone, each with its own door, and basins with a mirror
  over them, in the same place on every floor where it fits. Office floors also have filing cabinets, one high or two,
  telephones on the desks and in the middle of a meeting table (where a pack has them), and a coffee machine where a
  pack has one in place of the brewing stand. Partitions run through the row of desks, so none stands alone among the
  chairs; candles no longer stand on office desks; a cabinet behind a desk opens to the chair. Seven new pools, empty
  as shipped (`filing_cabinet`, `desk_phone`, `conference_phone`, `coffee_machine`, `stall_panel`, `stall_door`,
  `hand_dryer`) and `decor/not_at_work`. Settings `treasures.interiors.offices.stalls`, `.filingCabinets`,
  `.stackedCabinets`, `.phones`.
- **What a cupboard holds goes by what it is.** In homes and offices, fridges and kitchen units hold food, bathroom
  cabinets and washing machines things of their own (loot tables `bathroom` and `laundry`). In worlds made with 8.2 or
  later. In every world, a pack's oven or anything else that cooks or brews is left empty: it was given paper and string.
- **A street door is kept clear.** Bins, fans, pipes and whatever else a spawn file or a pack stands about the streets
  no longer goes in the cell before a door. A file whose spot is a door's (`at` starting `door`) still does. In worlds
  made with 8.2 or later.
- **Buildings have names.** Apartments, offices, shops, works and public buildings carry their name on the wall above
  the street, in styles from carved stone to neon, some with a plaque by the door. They come in three sizes: large only
  as plain letters on a long wall, normal on most towers and offices, and small, the commonest, on flats and wherever a
  front is short; no sign takes more than its share of its front. Many of the boards have stepped, rounded corners. A shop's hanging sign says the same name.
  In a ruined world letters are missing or hang loose, boards are broken, the colours have faded and nothing is lit.
  Worlds made with 8.2 or later; settings `cities.lots.signs` (a switch on the Customize screen, "Names on buildings"),
  and the styles and the names are data (PALETTES.md).
- **The big signs can be taken down, put up and written by hand.** Hit the wall and the sign drops; break the wall and
  it drops too. Three signs and an ink sac make a blank one: use it on a wall and write the name in the game's own sign
  screen. Dyes colour the letters or the board, a glow ink sac lights it, and sneaking with an empty hand changes its
  size. A vanilla client does all of it. Setting `cities.lots.signs.byHand`.
- **Subway stations have signs.** SUBWAY and the station's name in big letters over the way in on the street, on a
  board in the colour of its line, and the station's name along both walls of its platforms. A station is named after
  the street it is under. They are building signs like the others (`cities.lots.signs`, kinds `subway` and `platform`).
- **Railway stations have their names in big letters.** "Ashford Station" on a board over the station's door (a pitched
  roof has a gable for it there, a halt has it along the back of its shelter), and the place's name on every platform,
  lettered on both sides: on boards on posts at its ends, or under its canopy where stairs take the ends, with where the
  line goes to under the name where that is known. One colour for a whole station. The small signs stay at a platform's
  end without a board. Worlds made with 8.2 or later (`cities.lots.signs`, kinds `railway` and `railway_platform`).
- **For furniture mods and packs:** a piece of several cells (`layout`) with `reconnect` joins its neighbours too, each of
  its cells; and a shop's tall rack from `#cityworld:furniture/clothes_rail` may stand before a window, as no other does.
- **Name plates on desks.** A small plate stands on the reception desks of offices and apartment lobbies ("Reception"),
  on most desks of a bosses' floor ("CEO", "The Boss") and on some in other private offices: a name, a job, a joke. Four
  styles, texts in every shipped language, the shares in `cities.lots.signs.desks`. A building sign used on **top** of a
  block makes one by hand: write what you like on it, colour it with a dye, hit it to take it.
- **The building sign is in the creative inventory**, in Functional Blocks beside the signs, for a player whose game has
  CityWorld (a search for "building sign" finds it too). It is the paper that three signs and an ink sac make.
- **Bathrooms have frosted windows.** The glass in the walls of a flat's or a house's bathroom and of an office's washroom
  is exchanged for a pack's (`#cityworld:fittings/frosted_glass` and `frosted_glass_pane`, empty as shipped), else for
  white stained glass. In worlds made with this version; off with `treasures.interiors.bathrooms.frosted`.
- **An apartment block of one storey has flats on it**, not a lobby and nothing else: each is entered from the street or
  from a short hall. One a single chunk across with stairs in its middle is one open home behind its own street doors, a
  small bathroom in a corner. On any floor of flats, a strip too narrow for a room is part of the hall now, its windows
  showing, where it was built solid behind them. An office of one storey is offices.
- **An apartment block's ground floor is a lobby.** One open floor with the stairs standing in it and a clear way
  from each street door to the stairs. It is fitted out as a lobby: a mat inside each street door, one reception
  desk a block facing a door (a chair behind it, a screen or a plant on it, a bin), letter boxes along a wall near
  a door, and places to sit and wait (sofas facing each other over a low table, a rug, plants, a lamp). No
  television and no dining table: nobody lives there. Setting `treasures.interiors.flats.lobbies`.
- **`#cityworld:furniture/mailbox`** for a furniture pack: the letter boxes of a lobby, stood in a bank against a
  wall (two high where the wall goes on up, one under a window). Empty as shipped: chiseled bookshelves stand in.
  And three places for a [room file](https://github.com/Sablednah/CityWorld-ReForged/wiki/Palettes): `lobby/reception`,
  `lobby/mail`, `lobby/lounge` (or `lobby` for any of them).
- **Glazed terracotta is laid so its picture joins.** A floor of it was the same quarter over and over, every tile
  facing north; the tiles are now turned in fours so the pattern runs on across the room and the building. Walls and
  ceilings of it are turned too, where a pack's palette has them. Five colours (pink, gray, light gray, cyan, blue) join one
  turn on from the others: `#cityworld:build/glazed_turned` names them, and takes a mod's tiles. Schematics keep
  their builder's tiles. Worlds made with 8.2 or later.
- **American speed limits on American signs.** In a world that drives on the right, City Kit's speed signs show
  American limits: 25 in neighbourhoods, 35 in town, 65 where a highway begins. The settings `roads.speedLimitUrban`,
  `roads.speedLimitRural` and `cities.highways.speedLimit` are now `0` as shipped, which means the usual limit for the
  signs a world has (50, 30 and 70 on every other sign, as before); a number you set is the number shown.
- **Road kits: corner kerbs, a stop-line block, signs by driving side.** A road mod's kerb that has a stair's
  `shape` is laid with inner and outer corners. No kerb stone is laid over a sewer's manhole lid (it could not be
  opened), the kerbs are laid after the street's arms are paved (over water there was nothing under the kerb
  stones at a chunk's ends yet, so a street by the shore had gaps in its kerb), and a bend's rounded pavement
  corner has its kerb along the curve. A
  level crossing's stop line is painted in the road kit's `<surface>_stop_line` block where it has one. A world
  that drives on the right is shown a kit's `<name>_us` signs where it has them; one that drives on the left
  stands the kit's `give_way` at a T's stem. Corner kerbs, the kerbs' order and give way: worlds made with 8.2.
- **`#cityworld:fittings/stairwell`**: a building's stairwell from its own pool, where a pack fills it; empty, as
  shipped, `fittings/stairs` serves houses and stairwells as before.
- **`#cityworld:fittings/rail_stop_marker` and `rail_terminus_marker`**: the block under a station's stop rail and
  under a terminus's. A pack whose trains stop by the block under the rail names its own here, and its stops are
  then marked (the Metro stops and Mainline stops settings still decide) without Improvement Minecarts. Empty, as
  before: lapis and gold, and only with Improvement Minecarts.
- **A sofa that turns a corner is sometimes an L.** A pooled sofa that joins as stairs do (City Kit's, Cyberpunk's)
  is half the time laid with one more down the side wall, and the corner piece between them. Worlds made with 8.2.
- **The subway can have a track of its own.** Four new pools, `#cityworld:fittings/subway_rail`,
  `subway_rail_booster`, `subway_rail_buffer_stop` and `subway_rail_stop`, are read by the subway before the plain
  rail pools and never by the railways above ground: a pack can lay one track on its lines and another in its
  tunnels. Empty (as shipped), nothing changes.
- **A railway can have trains of its own, and so can a look.** New entity type tags `#cityworld:railway/locomotive`
  and `railway/carriage` are what a railway above ground parks, where a pack fills them; left empty, a railway
  parks what the subway does, as before. Each train tag also has a copy for a look
  (`#cityworld:look/<look>/subway/locomotive` and so on), used in that look's worlds in place of the tag itself, so
  a pack's trains stand in its own worlds only. (Building Palettes, *Parked trains*.)
- **Which shapes a tower may take is a setting**: `cities.lots.towerShapes`, all four as shipped. Leave out
  `small_to_big` and `undulate_out` and no tower is wider at its top than at its foot.
- **Two packs that dress a city no longer double up**: a spawn file may name a `group` (`"dressing/cable"`). In a
  world with a look, where a file of the group names that look, the group's other files stand aside.
- **The bed under the rails is a pool**: `#cityworld:rail/bed` (empty as shipped: gravel), for a pack whose track
  does not lie on ballast.
- **Trains wait at stations along a mainline too**, not only where a line ends (with a mod that has trains to stand on
  rails): `roads.kinds.railways.throughTrains`, 1 in 2 for each track, and **Mainline parked trains** in Customize sets
  both. Worlds made with 8.2 or later.
- **Buildings to let are empty, with somebody's move going on.** A floor of one is open from wall to wall, and half of
  them have nothing on them. The rest have a few heaps: boxes and crates, desks or cabinets pushed together against a
  wall with a dust sheet over them, now and then the decorators' scaffold on its sheets. Until now they had the chairs,
  lamps and plants of any floor scattered about. New pool `#cityworld:furniture/moving_box`; settings
  `treasures.interiors.vacant`. Worlds made with 8.2 or later.
- **How hard an Apocalypse is hit can be set.** The Apocalypse world type overruled the `decay` settings; in a world made
  with 8.2 or later its own file's `buildingIntensity`, `roadIntensity`, `oddsOfPristineRoad` and `oddsOfDecayFire` count.
  Left alone it is as it was, overgrown and mostly standing. A value left at the general default (`1.0`, `0.0`, `0.20`)
  still means "as the Apocalypse has it", so a settings file made from an older example changes nothing. The settings
  example now shows an Apocalypse's real numbers. (Examples, 26.)
- **Public buildings are planned.** A city hall has counters to queue at, sofas and tables to wait on, offices and a
  council chamber; a courthouse has courtrooms with a bench, a dock and rows of seats; a school has classrooms facing a
  blackboard and a dining hall; a library has rows of shelves with a walk between them, a desk by the door and tables to
  read at. They were a grid of small cells before. In worlds made with 8.2 or later; settings
  `treasures.interiors.civic`.
- **Police and fire stations too.** A police station's floors have cells with a bed and a toilet behind bars, an interview
  room, offices and a washroom; a fire station has a dormitory with lockers, a mess and offices. In worlds made with 8.2
  or later.
- **A warehouse has racks.** Rows of racking with goods on every level and a walk between them, a loading bay inside the
  street doors with pallets in it, and an office. It was boxes and chests dotted about a grid. In worlds made with 8.2 or
  later; settings `treasures.interiors.warehouses`.
- **An abandoned railway looks abandoned.** In an Apocalypse, or wherever roads or buildings decay, a track has lengths of
  rail missing and earth, grass and moss on its bed; viaducts have lost pieces of their edge, stations some of their roof
  and glass, crossings a post or two. Each goes up and down with `roadIntensity` or `buildingIntensity`. In worlds made
  with 8.2 or later; settings `decay.railways`.
- **Trains in a ruined place stand still.** They wait at their stations as before, and go when somebody drives them.
  `decay.railways.trains` has them run by themselves, as they do in a living city.
- **Customize has a Decay amount.** On *More options*, beside the decay switches: None (greyed) while nothing decays,
  else from 25% to 200% of full damage, an Apocalypse starting at its own 50% / 40%. One row for buildings and roads; a
  settings file can still set them apart.
- **For building kinds from a datapack:** floors named `cityworld:flats`, `offices`, `cubicles`, `shop`, `library`,
  `civic_offices`, `courtrooms`, `classrooms`, `bunks` and `cells` are planned as CityWorld's own buildings are, and two
  names are new: `cityworld:lobby` for a ground floor and `cityworld:grand_flats` for large, expensive homes. A kind
  keeps the old rooms with `"planned": false` in its `interior`. Storeys of a height that a straight flight does not fit
  have stairs that wind round their well.
- **A fit-out for the worlds of one look** (for packs): a schematic fit-out file's `looks` keeps its block swaps, item
  frames and `wrap` to worlds of those looks, where they go over what other files put in the same cells.
- **An abandoned highway looks abandoned.** With cities apart on vanilla land, a highway in an Apocalypse, or wherever roads
  decay, has broken surface, potholes and faded lines, grass and moss coming up through it, pieces gone from its bridges
  and barriers, dark stretches in its tunnels and signs down. With overgrowth on the woods have come back, over
  an abandoned railway too: trees of the kinds that grow there stand on its edges, down its middle and now and then in a
  lane, and those beside it keep the branches a living road has cut back. In worlds made with 8.2 or later; settings
  `decay.highways`.
- **Cables hang broken in a ruined city**, where a pack strings any: about two in five have parted and hang from each end.
  Setting `decay.cables`. (The pack draws the break: `cityworld_broken` in PALETTES.md.)
- **Silos, tanks and monuments are ruined with the rest.** A silo, a storage tank or a gasometer had holes knocked in
  its foot only, and a government monument, a statue on a hill and a glass biodome had none at all, so in a badly
  ruined city they stood as new. They are now hit all the way up, as hard as `decay.buildingIntensity` says, and what
  no longer stands on anything comes down and lies about in part. A silo or a storage tank is filled after it has been
  ruined, up to its lowest break: one that is holed near the bottom is empty; and a factory's vat with a hole in it has run
  out down to the hole. New setting `decay.freestanding`, the
  share of a building's holes they get (`0.5`; the same number as a building would leave nothing of them; `0` leaves
  them whole). Worlds made with 8.2 or later.
- **Tall shops are run by somebody.** A building of shops has ten storeys at most. Its first three floors sell, and over them
  are the offices the store is run from and its storage. A store of four chunks or more has a loading bay at the back. In
  worlds made with 8.2 or later; settings `treasures.interiors.shops.maxFloors`, `salesFloors`, `upperStorage`, `loadingBay`.
- **A vehicle file can say how often its vehicle is parked** beside the others of its kind: `weight`, `1` when left out.
- **Chillers and freezers**, where a pack has them: rows of them in a greengrocer's, a fishmonger's and a butcher's, in place
  of blocks of ice, and a row of drinks at a newsagent's. Setting `shops.chilled`.
- **Factories are planned.** A factory has offices and a control room, halls of belts and machines, vats, chimneys, and a
  store with racks. Its yard's tanks and silos have strips of glass to see what is in them, and hold a pack's coloured
  chemicals where there are any. In worlds made with 8.2 or later; settings `treasures.interiors.factories`.
- **A pack's cars stand on the decks of a multi-storey car park** (`#cityworld:fittings/block_car`), and its wrecks on
  those of a ruined one (`block_car_wreck`), as they already did in the open car parks. In worlds made with 8.2 or later.
- **A spawn file's own state is kept on a piece of several cells** (`"mymod:wreck[askew=true]"`): only its facing was before.
  In worlds made with 8.2 or later.
- **Police cells open from outside.** An iron cell door has a lever on the free side of its bars (`civic.cellLevers`), and a
  pack's own cell bars stand in line with the door's leaf.
- **A schematic that is an empty shell can be furnished.** A sidecar's new `Interior:` line says what its floors are
  (`Interior: lounges, offices`). The pagoda is a temple inside now, the tower has offices and the hotel's rooms are
  furnished round their beds. Floors of half slabs, as the tower's are, are made whole, so nothing stands in the air.
  In worlds made with 8.2 or later; setting `treasures.interiors.schematics`.
- **A schematic fit-out can add a block** at a cell the schematic leaves empty, not only exchange one.
- **Create's and Minecraft Transit Railway's track on Minecraft 1.20.1** ([#19](https://github.com/Sablednah/CityWorld-ReForged/issues/19)),
  Forge and Fabric: the railways and the subway are laid in the installed mod's own track, with stations and trains to
  drive or that keep a timetable, as on 1.21.1. The same settings and the same rows in Customize. Worlds made with 8.2 or
  later: a world made before has lines begun in rails, and keeps them.

### Changed
- **Mainline railways are on by default.** A world made with 8.2 or later has railways unless **Mainline railways** is
  turned off in Customize: on CityWorld's own land and, with "Cities apart", between the cities. A world made before
  keeps none unless it asked for them, as its new chunks would meet a line that stops at the ones already made.
  `roads.kinds.railways.enabled` and `cities.railways.enabled` say `true` or `false` as before; left out, the version a
  world was made with answers. A pack that wants none has to say `false`.

### Fixed
- **A world of cities apart starts sooner with railways on.** Working out where the lines run looked at far more places
  for a city than it had to: such a world took nearly twice as long to start as one without railways.
- **A silo's filling standing out through its roof.** Silos side by side share their height, but each kept the filling
  rolled for a height of its own: one in a lower battery could be filled to over its top, with hay, sand, gravel or a
  pack's chemicals in the air round the cone. New land is right, in any world.
- **Railways on Terrarium's Earth no longer hang in the air** ([#17](https://github.com/Sablednah/CityWorld-ReForged/issues/17)).
  Terrarium Expanded clears everything above the real ground after CityWorld has drawn a line, and took its embankments
  and viaducts with it: the track, vanilla rails or Create's, was left floating over a strip of fallen gravel. The
  line is drawn again afterwards, as the highways are. Land already made stays as it is; new land is right, in any world.
- **A wall missing beside an office door.** Where a room's corner fell on a column or against the stairs, the piece of
  wall between that corner and the door was sometimes left out. In worlds made with this version.
- **No more cubes of glow lichen in the air.** Lichen that a room hangs on its wall, and that in a park's cave dome, was
  placed with no side to hold on to, and the game draws such a block as a cube: about one a chunk of a city. It lies on
  the wall, or the floor, it belongs to now. In every world, from here on; one that stands already goes when a block
  beside it changes.
- **One public building is one institution.** A building of several chunks named "Law Court" could be a courthouse in one of
  them and a city hall in the rest. In worlds made with this version.
- **JourneyMap forgets the last world's city plan.** Going from one world to another without closing the game left the first
  world's streets and districts drawn over the second's map.
- **No cash machine stands in the middle of an office.** One set against a public building's wall could land inside a room
  of the new plans. In worlds made with this version.
- **A building half to let is no longer half a library.** Where an empty building's floors ran on into a library's, the sign
  outside said "To Let". The two are one library now, with the library's name. In worlds made with this version.
- **A railway passes under a road bridge instead of cutting a piece out of it.** Where a line crossed a street that is a
  raised bridge over water it was drawn as a level crossing, whose headroom took the roadway away. The line runs on
  beneath the deck now. Where it would meet the bridge's slope, or runs on a viaduct itself, the street is a low deck
  over the water and is crossed as any street is. In worlds made with this version.
- **Nothing hangs on the sides of a road bridge.** A pack's wall fittings (air conditioners, ducts, vents) took its edge
  over the water for a building's wall. In worlds made with this version.
- **Three in four fenced factory yards have a metal fence.** It was one in two, and industrial districts were full of
  wooden fences. In worlds made with this version; `cities.lots.metalFences` sets the share.
- **A hipped roof over an L-shaped house is no longer a sawtooth where its wings meet.** Each course kept a block more in
  that corner than the one below it should allow; the two slopes meet in one clean valley now. In worlds made with this
  version (roofs of the Classic style are as they were).
- **No hole under the gable where a low roof runs into a tall one.** The loft was hollowed out right through the taller
  wing's end wall, just behind the end of the lower roof's ridge. In worlds made with this version.
- **A road kit's kerb runs round a roundabout too**, both edges of the ring and its corners. It stopped at the last
  street before one. For kerb blocks that have corner pieces, in worlds made with this version.
- **JourneyMap: CityWorld's line in the minimap's info slots shows as soon as a world is joined.** It stayed away until
  JourneyMap's settings had been opened and closed: JourneyMap gives a slot its place when it lays the minimap out, and
  passes over one whose text is empty, as ours was until the server's first answer. The line no longer blinks from one
  chunk to the next either.
- **Thinner pillars in subway halls.** In a new world a hall's pillars are a plinth and a column of stone brick wall
  (`#cityworld:fittings/subway_pillar`), so a train wider than a minecart passes between them.
- **A pack's own track runs through its stops.** Where a pack names a stop marker (`#cityworld:fittings/rail_stop_marker`),
  the rail over it is the line's own track; it was always a vanilla rail, a break in a pack's guideway at every station.
- **The same seed builds the same building.** Where a building stands over several chunks, windows of the random kind,
  and a ruined world's broken panes, were thrown from one set of dice the chunks shared, so they came out in the order
  the chunks happened to be drawn in: two worlds of one seed could have other windows, and other things behind them. In
  a new world each is chosen by its place, and so is each block of rubble round a blasted building, which was thrown
  the same way. (An older world draws as it did.)
- **Every room of a house can be walked to.** A bed, a wardrobe and a table, each with room before it, could between
  them shut off the way to the next room, or box in a corner. In a new world nothing is stood in a house, a flat or an
  office where it would do that.
- **A bathroom has a light.** A room's lamp hung over its middle or nowhere, and in a bathroom or a washroom the middle
  often has a basin, a shower or a cubicle in it; a house's bathroom had none at all. In a new world the lamp hangs as
  near the middle as it can.
- **Sofas of two colours meet in the corner.** A seat that joins its neighbours asked only the seats of its own
  block to join it back, so where a pack's red sofa met its black one in a corner, the one set first stayed a
  straight end. Seats of the same kind are now asked whatever their colour.
- **A level crossing's sign stood in a hole in the pavement.** On a street with a pavement the sign replaced the
  pavement block. It now stands on the pavement, on a whole stone where the pavement is a slab.
- **A station on a viaduct could be left without the base under its platforms.** The same seed built it in one
  game and left the platforms hanging in another, by the order the chunks happened to be made in: a chunk drawn
  after its neighbour took the neighbour's share of the platform for the ground. In every world.
- **"Failed to create block entity" in the log** where a railway, a station or a level crossing was drawn over a
  block with contents that a pack had stood there (a bin behind a building). The block went and its contents
  stayed behind; they go with it now. Nothing in the world changes, the log line is gone.
- **Apartment floors always have walls and rooms.** About a third of the apartment blocks were furnished as flats
  on open floors of columns: beds, kitchens and sofas of several households in one hall. The rule that gives flats
  their walls never ran (it was read before the building knew it was apartments). In worlds made with 8.2 or
  later; an older world's blocks go on as they began. New worlds are stamped `made_with` 82.
- **Transit Railway's platform edges on CityWorld's own land** (1.21.1). At a station between towns the edge of the platform
  was sometimes laid over with plain stone again, by chance of which chunk was made last. New land is right.
- **The settings for Create's and Transit Railway's track are translated** (1.21.1): those rows were English in every language.

## 8.1.0 (2026-12-27)

CityWorld in other languages: Simplified Chinese, Spanish, French, German and Brazilian Portuguese, and for fun
the game's three joke languages, Pirate Speak, Shakespearean English and LOLCAT. On all twelve lines.

### Added

- **The screens and the chat follow your game's language.** The three Customize screens, their tooltips and what the
  commands answer are translated; a text with no translation shows in English, never as a key.
- **A world is written in a language.** Street signs, station boards, shop fronts and the names of streets,
  districts, towns, people, shops, malls, mines and hospitals are part of the world, the same for everyone in it, so
  they follow the WORLD's language and not each reader's. A new single-player world takes the game language of the
  player who makes it, where CityWorld has that language; the row **Signs and names** on the Customize screen
  chooses another, or English; a server sets `naming.language` in its world settings. Each language has names of its
  own (a Chinese world's streets are 中山东路 and 和平大街, its people 王伟 and 李娜) and lays its signs out its own way.
- **A language is two plain files**, and a datapack can add one or correct one word of one CityWorld has:
  [TRANSLATING.md](TRANSLATING.md) says how, how to try it in your own game, and where to send it.
- The setting `naming.language`.
- **Pirate Speak, Shakespearean English and LOLCAT**, the game's own joke languages: set your game to one and a new
  world is a pirate port, an Elizabethan town or a city of cats, signs and names and all.
- The Structures screen names vanilla's structure sets in your language.

### Changed

- Nothing for a world made before 8.1: it stays English, and so does every chunk already made. The same seed builds
  the same world in every language; only what is written differs.

### Fixed

- **Fabric, 1.21.1 and 1.21.11, with Terrarium Expanded:** a new Earth world started you at 0, 0 in the Gulf of
  Guinea. It now starts at Terrarium's own spawn point, as on NeoForge.

### Known

- **Every translation was written by a machine and none has been read by a native speaker yet.** Corrections are
  very welcome: [open a translation issue](https://github.com/Sablednah/CityWorld-ReForged/issues/new?template=translation.yml).
- Still English everywhere: the map tooltips (JourneyMap and the F3 line), signs inside hand-built schematics, and
  the add-ons' own rows and texts (Terrarium, Compass, Zoo, Cyberpunk): those are to come. On 1.21.1 the Create and
  Transit Railway track and train rows of the Customize screen are English too.

## 8.0.0 (2026-12-24)

The railways, and the road work built on the way as 7.8, 7.9 and 7.10 (never released on their own: their notes
follow this section). On every line: 1.20.1 (Forge and Fabric), 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3 (NeoForge and
Fabric). Create and Minecraft Transit Railway track and trains are on 1.21.1 only (NeoForge).

### Added

- **Cities apart: a highway that meets a bigger road on its way into a city joins it.** Two roads into one city
  from much the same way each ran to a gate of its own: side by side for half a kilometre at different heights,
  and one across the other where their gates lay the other way round. Now the roads of a city are taken widest
  first: a narrower road that comes within 24 blocks of a bigger one on its way in turns in and ends at its kerb,
  a junction at the bigger road's height, and the bigger road carries it the rest of the way; its station still
  stands by the city. On the owner's world the two roads that crossed at grade now meet at a junction (crossings
  1 to 0). Setting `cities.highways.merge` (true), in worlds made with 7.10 or later.
- **A shorter Customize screen.** It opens on the options most worlds change, under five headings (World, Cities,
  Land, Transport, Feel); **More options...** shows every option as before, and the screen remembers which you
  last used until the game is closed. Nothing is lost by the short view: every option keeps its value.
- **One row a rail system in Customize: Mainline railways and Metro.** Each is Off or the track it is laid in:
  Vanilla track, and, where a track mod is installed, Automatic and that mod's track (only the mods that are
  installed are offered). Mainline railways is the one switch for both lands: the railways beside the highways
  between cities apart and the railways between towns on CityWorld's own land were two rows, and a world on one
  land with the other land's row on had no railway. Metro is the subway (the row was "Subways").
- **Cities apart: railways (a first version, off unless you turn it on).** A railway beside each highway that is
  built, from a station outside one city to a station outside the next: vanilla rails on a gravel bed, a powered
  rail on every climb and every 24 rails of level track, cuttings and embankments, stone viaducts over water and
  valleys, lined tunnels through the hills, a buffer stop and a name board at each end and a footpath from the
  station to the nearest street. The line climbs no more than 1 in 40. It crosses a highway on the level, on a viaduct or under a road bridge, as the
  ground suits (see below).
  Malls and vanilla's villages keep off the line as they do off the highways. Setting `cities.railways`
  {`enabled` (false), `poweredEvery` (24), `levelCrossings` (true), `doubleTrack` (3)}, Customize "Railways".
  Worlds made with 7.8 or later only. There are no trains: a minecart and a push. A main line, with a city three
  districts across or more at either end (most lines), has two tracks, one each way, and a platform on each side at
  its stations; a lesser line, between two small towns, has one. A station stands past its city's last chunk with its platform on the city's side, and
  nothing of a line is on a city's ground. The footpath goes to the nearest street, paved square or park, or to a highway's kerb where it comes to one first,
  and is a dirt path (cobblestone on rock, sandstone on sand, a plank walk over water where there is no dry way
  round). It is graded: never more than a block up or down from one step to the next, from the platform's level
  to the street's, cut into a bank or raised on a little fill (or on piles) where the ground steps more than that.
  At a narrow street it goes on across the verge to the roadway. A cutting is kept dry: a pond it cuts into is walled off. With Slash Rails installed the line's bends and
  diagonals, which are staircases of short rails in vanilla, are smoothed as the subway's bends are
  (`subways.smoothBends`; not while Choo Choo is installed, as for the subway).
- **Railway stations are built by kind.** A station was a platform, a slab roof and a sign. It is now one of seven
  built-in kinds, chosen by the size of its city and the biome it stands in:
  - **Halt** (a city up to two districts across): a timber platform, an open-fronted shelter with a bench, lanterns
    on posts, a gravel yard; on a line of two tracks, boards laid across the rails between the platforms.
  - **Town station** (three districts): a brick station building with a tiled pitched roof, a waiting room and a
    ticket office, doors to the platform and to a paved forecourt with lamps and benches, a clock over the door, a
    flat canopy on posts along the platform, and an open footbridge between the platforms of a double line.
  - **City terminus** (four districts or more): a glazed train shed over the tracks and both platforms, a long stone
    building, a platform across the end of the line behind the buffers, a deep forecourt.
  - **Desert station** and **desert halt** (sandstone, flat roofs), **badlands station** and **badlands halt**
    (terracotta walls, red sandstone, a covered footbridge): the same by size, where the station stands in such a
    biome (the land's own biome at the station, not its city's).
- The station's **footpath** now leaves by the building's door and across the forecourt, level, goes two blocks on
  before it may turn, and is graded from the forecourt's edge to the street. Where the street lies straight past the
  buffers the path still leaves by the platform's end.
- Where the land will not take a building (a city chunk, a highway or water behind the platform, or ground more than
  8 blocks over the floor or 6 under it) the forecourt is cut down first, then the building and forecourt are left
  out and the kind's platforms, canopy and footbridge are built alone; a station in a tunnel or across a level
  crossing stays the plain platform. The ground round a building is cut or banked at one in one, and trees that
  stood on a station are felled.
- Rooms are furnished from the furniture pools (`furniture/sofa`, `furniture/chair`, `furniture/desk`,
  `furniture/cabinet`, `furniture/bookshelf`: a furniture mod's pieces where one is installed, stairs for benches, a
  cartography table for the ticket desk, bookshelves and a barrel otherwise), and a pack's room files may furnish
  them instead (a room file `for` `railway/waiting_room`, `railway/ticket_office`, or `railway` for either). Forecourt lamps come from
  `light/street_lamp` where a mod fills it.
- **Station kinds are datapack files** (`data/<namespace>/cityworld/station/<name>.json`): a pack can add kinds,
  change a built-in one (a file of the same name) or take one out (the same name with `"weight": 0`). See PALETTES.md,
  "Station kinds".
- New setting **`cities.railways.stations`** (true): false builds every station as the plain platform, roof and sign.
- A mall or a village is no longer planned where a station's building or forecourt could stand (the keep-clear
  register asks the stations too).
- Probe `survey:rails` prints the kind dealt to each station; `survey:rails:stations` lays every station out without
  generating a chunk and prints each one's kind, what was built and why not, a `/tp`, and a tally;
  `survey:rails:chunks` prints how each station of the generated chunks was laid out, and
  `survey:rails:chunks:stations` every block of it (for a readback against the saved world).
- Self-test `stations.check`: the kinds load, every kind is laid out on one track and on two on every heading with
  nothing in a train's way and a door to its forecourt, the same blocks twice, and every station of the railway
  check's lines is dealt a kind.
- **Railways cross roads three ways, chosen by the ground.** A line that meets a highway now takes whichever
  crossing moves it least from the level it would run at anyway: a **level crossing** where road and line are
  about one height (single roads only), a **viaduct over the road** where the line is already high or the road is a
  dual carriageway or a motorway, and a **road bridge over the line** where the line is low or can drop under: the
  line runs through a short covered way and the road is carried over it with a parapet along each kerb. Before,
  a line climbed over or crossed on the level and a wide road was never crossed at all.
- **Viaduct piers keep off the carriageways.** A viaduct over a road stands on a pier outside each kerb and, over a
  dual carriageway, one in the median; there is full headroom over every lane.
- **Level crossings have barriers.** At each of the four corners, where the road's kerb meets the edge of the track,
  stands a raised red and white barrier with a lamp on top; each approach has a warning sign on the near side (the
  left: these roads drive on the left) and a stop line across the road, three blocks short of the rails. Nothing
  stands on the road or the track. `cities.railways.crossings.gates` turns the barriers, signs and lines off (a
  plain lamp post stays at each corner).
- **Lines cross more roads.** A crossing used to cost a route so much that a line all but never made one, and a
  line whose every route met a wide road was not built. A crossing now costs what `cities.railways.crossings.detour`
  says (200), a line may have a station on either side of its highway, and a road counts as wide only where it
  is wide at the crossing.
- **Two railways never lie a few blocks apart by accident.** Lines are planned in a fixed order (main lines first,
  then the longer), and each keeps `cities.railways.crossings.apart` (24) blocks from the lines before it, or crosses
  them: over on a viaduct, or under in a covered way, with `clearance` (8) blocks from one bed to the other. Vanilla
  rails cannot cross on the level, so lines never do. A double line crosses a double line the same way.
- A line that passes under a road or another line may dip up to five blocks below the sea's level, but only where
  the whole dip lies under dry land standing two blocks or more above the water.
- New settings `cities.railways.crossings` {`roadBridges`, `overEachOther`, `clearance`, `apart`, `detour`, `gates`}.
- `survey:rails` prints the crossings by kind and every pair of lines within 8 blocks of each other.
- **Railways in Create's train track (Minecraft 1.21.1 only for now).** With Create installed, the railways between cities are laid in Create's own
  track instead of rails, so a Create train can be driven, or sent by a schedule, from one city's station to the
  next. The line is the same line (the same route, cuttings, banks, viaducts and bores); on it are straights of
  Create track along the compass and at 45 degrees, a curve for each bend and a gentle ramp for each climb (a rail's
  one-block steps become slopes a train rides smoothly). Each platform has a Create station block named after its
  city ("Westcrest Station"), three blocks in from the buffer: build a train there, or send one to it by name. A main
  line's two tracks are two separate lines, each with a station at either end. Level crossings are Create track
  across the road's own deck. Powered rails and the redstone under them are left out.
- The track is part of Create's network from the moment any chunk of a line is first seen: a train can be sent to a
  station nobody has visited yet. (A station's name is only known to Create once its platform has been visited, so
  for a schedule to a far city, go there once, or drive there by hand the first time.)
- New setting `cities.railways.track` and Customize row "Railway track": Automatic (the default: Create's track
  where Create is installed, otherwise rails), Rails (vanilla rails always), or Create track. The setting is in the
  1.21.1 build only so far.
- A line keeps the track it was begun in. Adding Create to a world that already has a railway changes nothing that
  has been made: lines already begun carry on in rails to their far end, and only lines not yet begun are laid in
  Create's track. Nothing is converted. (The world remembers in `data/cityworld_tracks.json`.)
- For add-on makers: `integration/TrackKit` is the hook a train mod's own track goes through (`TrackKits.register`).
- **Railways as Minecraft Transit Railway's rails (Minecraft 1.21.1 only for now).** With Minecraft Transit Railway (MTR) installed, the railways
  between cities can be laid as MTR's own rails instead of minecart rails. The line is the same line (the same
  route, cuttings, banks, viaducts and bores); on it are MTR rails: one platform rail the length of each platform, a
  rail every 32 blocks at most along the straights, one curved rail for each bend, and a gentle ramp where the bed
  climbs a block. Each station is an MTR station named after its city and the side of the city it stands on
  ("Westcrest South"), with a platform for each track ("1", and "2" on a main line), and the edge of each platform
  is MTR's own platform block, so a train's doors open there. Open MTR's dashboard and the stations, platforms and
  rails are there already.
- It lays the track and tells MTR where the stations and platforms are; the trains are in the bullet on trains below.
- The whole line is given to MTR the first time any chunk of it is seen, so a route can be set up to a city nobody
  has visited yet. MTR does that work on its own thread; the server's part is a few hundredths of a second a line,
  once.
- `cities.railways.track` (Customize row "Mainline railways") takes `"mtr"` as well: Automatic lays MTR's rails where
  MTR is installed and Create is not (with both installed, Automatic lays Create's track; choose "Transit Railway"
  to have MTR's). "Rails" keeps minecart rails whatever is installed.
- New settings `cities.railways.mtr.lineSpeed` (120) and `cities.railways.mtr.bendSpeed` (80): the speed limits, in
  kilometres an hour, that the rails of a straight and of a bend are given.
- MTR has builds for Minecraft 1.20.1 and 1.21.1 only (Forge/NeoForge and Fabric), so this is for those lines;
  **built and tried on 1.21.1 NeoForge with MTR 4.1.0-beta.2 only.**
- **The railways between towns on CityWorld's own land are laid in Create's track or MTR's rails too**
  (Minecraft 1.21.1 only for now). The same setting, `cities.railways.track`, chooses for both kinds of railway.
  Each track of each stretch between two stations is its own line in the mod, with a Create station block (or an MTR
  platform) at each station it stops at, named after the town district ("Ashford Station"). A ramp up to a viaduct
  is a smooth slope of Create track (or an MTR rail that climbs), and level crossings are the mod's track in the
  street's surface. On a mod's track there are no powered rails and no redstone blocks, and a buffer at a line's end
  is an iron block. Where two stretches meet at a station a train runs through, they are joined in the mod's
  network (one Create track graph, or one run of MTR rails), so a train can run the whole line. The Customize row
  "Railway track" is no longer greyed out on CityWorld's own land. A world remembers which track each stretch was
  begun in (`data/cityworld_tracks.json`), so adding or removing a mod later never leaves a stretch half one and
  half the other.
- **Trains on a railway laid in a train mod's track (Minecraft 1.21.1 only for now).** A line laid in Minecraft Transit Railway's or Create's track
  now comes with its trains. Each track of a line is a line of its own, used both ways, so it has one train:
  - on a main line (two tracks) the first track keeps a train **for a player to drive** and the second runs one **to
    a timetable**, to and fro between its stations by itself; a single-track line keeps one to drive
    (`cities.railways.trains.service`: `both`, `timetable`, `drive` or `none`).
  - **Minecraft Transit Railway:** CityWorld lays a siding on the line's own track, a level stretch of
    `cities.railways.trains.siding` (40) blocks a little past one station's platform, and hands MTR, as a player's
    dashboard would, a depot round it, a route each way through the track's platforms and the siding's train (by
    default a two-car Class 802 from MTR's own list, 38 blocks: `cities.railways.mtr.cars`). MTR sets out the train's
    way itself ("refresh"); a timetable track has `cities.railways.mtr.trainsPerHour` (8) departures an MTR hour, the
    driver's track none (its train waits in the siding for a driver). Both on the lines between cities ("Cities
    apart") and on the railways of CityWorld's own land.
  - **Create:** once a track's first station is loaded (a player near it), CityWorld stands a train on its platform
    (carriages of train casing on two bogeys, seats, a controls block at each end so it can be driven either way;
    `cities.railways.create.carriages` 2) and has Create's own station put it together, as a player's would be. A
    timetable train has a lit blaze burner behind each controls block as its conductor and is given a schedule: each
    station of its track in turn and back, waiting `cities.railways.create.dwell` (20) seconds at each. A driver's
    train has a seat behind each controls block and stands at the platform with no schedule. If Create will not put a
    train together, nothing is left on the platform and the log says why.
  - On CityWorld's own land a track's segments join end to end into one Create graph, buffer to buffer, so a run has
    one train a track (one parked on every segment's platform would be run into), built at the first of the run's
    stations whose ground loads: wherever a player first comes near, not only at the run's first station (a world made
    with an earlier 8.0 build gets its runs' trains when next played). A track whose
    stations all have one name (most segments there have one station) gets a train to drive, named by its station.
    MTR's trains keep a depot and siding to every segment (they run by MTR's own simulation, route by route).
  - Each line is given its trains once in a world's life (`data/cityworld_tracks.json`: `trains`, `built`), and only a
    line handed to its mod with them: a line an earlier build handed over keeps its track as it was and has no trains.
    A Create train is built only once a player is near its station; one not built when the game stops is asked for
    again when it starts. Create learns of a station only when its block has once been loaded near a player, so a
    timetable train sets off once its other stations have been visited (until then Create shows it as finding no
    way); a driven train can go anywhere its track goes. The metro's lines have trains too (below). With no train mod,
    or vanilla track, nothing changes.
- **The metro in a train mod's track (Minecraft 1.21.1 only for now).** With Minecraft Transit Railway or Create
  installed, the subway under CityWorld's cities can be laid in that mod's track instead of minecart rails: the
  tunnels, the station halls and the interchange loops between the two levels. The network is the same network
  (the same stations, tunnels, bends and loops); only the track changes. In MTR's track each station is one MTR
  station, both levels of an interchange included, named after its station, with MTR's platform block along every
  platform edge and a platform rail along each platform (numbered 1 and 2 on the west-east level, 3 and 4 on the
  north-south level); in Create's track each hall has a Create station block on each track, named "<station>
  Station". **Automatic** picks MTR first for the metro (its London Underground trains are 2 wide and pass each
  other in the tunnels) and Create first for the mainline. The whole network keeps the track it was begun in.
- Where the metro is in a mod's track the tunnels are made for its trains: no pillars down the middle of a hall,
  no station batteries, no hanging rods over the tracks (the hangers are up in the arch), no Improvement Minecarts
  stops and no parked Choo Choo train; Slash Rails leaves it alone.
- **A metro in a train mod's track has room for the trains** (the owner, riding a Create train through a station:
  "the yellow line blocks are in the train ... the clipping on the cornering is too obvious"). Only where the subway
  is laid in Create's or Minecraft Transit Railway's track (`subways.track`); a subway in rails is drawn as before.
  - The tracks are five apart (5 and 10 across a chunk, were 6 and 9), the bed eight wide and the yellow platform
    edges at 3 and 12: a train three wide on each track has two blocks between it and the other, and its side is
    flush with the edge's face (a tube car 2.72 wide is 0.14 from it). The tunnels are eight wide to a car's roof
    and six in the crown; the rods along them are up in the crown over each track.
  - The platforms are three wide, so the stairs down from the ticket hall take flights of six whose first turn is at
    the hall's ceiling (only the first flight stands on the platform, on the two cells beside the edge), and the
    interchange is a spiral stair round a pillar in each corner where the two halls' platforms lie over each other.
  - A line from one row of the city to the next no longer jogs round two quarter circles in one chunk: it leaves
    its row in a long curve of an eighth of a turn, runs on the diagonal and curves back, radius
    `subways.bendRadius` (32 by default) along its middle, anywhere between its two halls where every chunk it
    passes under is clear (never a road crossing's, a bunker's or under low ground), nearest the plan's own jog,
    with half a car of straight (10 blocks, 4 where nothing else fits) between a platform's end and a curve. Where
    there is no room for one of radius 12 or more (stations two or three chunks apart, or a road crossing in the
    way) the line keeps the tight bends in one chunk, as before. The tunnel follows the curve and is
    wider round it (a car twenty long swings its ends out).
  - **An interchange's loop is fit for a train.** The loop that joins an interchange's two levels runs round the eight
    chunks beside the station's corner in two wide curves (15.5 and 10.5 blocks), falling the 8 blocks between the
    levels as it goes, in a tunnel of its own: the floor follows the track down (stepped under the track's smooth
    climb, so at most a block shows under it in places), the walls stand clear of a car's swing on the curves, lit and
    lined as the rest. Where those chunks are not free (a roundabout's pit, a bunker, a vault, ground too low, the edge
    of the city), the halls end in buffers instead of a loop a train cannot take. `subways.loops`: `wide` (the
    default), `tight` (the old loop of quarter circles round the station's corner), `none` (buffers at every
    interchange). A subway in rails is not changed.
- **Trains on the metro.** Each metro line in Create's or MTR's track has its trains: on the first track one to drive,
  on the second one that runs to and fro to a timetable (`subways.trains.service`, as the main lines' `trains`).
  - Create: carriages stood on the line's first platform and put together by Create's own station once its ground is
    loaded, as many as `subways.trains.carriages` asks and the platform holds. At a station two lines run through,
    each line's train stands in its own half of the platform, so the two never meet (that half holds one carriage, so
    such a line's trains are one carriage long). Where a line's two stations share a name (a street long enough for
    both), Create's stops are told apart as "... West" / "... East" (or North / South), so the timetable train knows
    where it is going. A train driven into another line's track can meet that line's train, and Create's trains derail
    when they collide.
  - MTR: a siding for each track's train on the line's own track past its first station, with a depot and a route
    each way; the cars are London Underground 1995 tube stock by default (`subways.trains.mtrCars`).
  - An interchange's loop has no trains.
  - Customize: **Mainline trains** and **Metro trains** (On / Off, shown when a train mod's track is installed) turn
    each set of trains on or off; off, a line has its track and stations only.
  - Customize: **Mainline railways** and **Metro** are On / Off under Transport; what a mod brings to them is under Mod
    support, each rail system its own: **Mainline track** / **Metro track** (shown when a train mod's track is
    installed), **Mainline stops** / **Metro stops** (Improvement Minecarts), **Mainline parked trains** / **Metro parked
    trains** (Choo Choo), and where a train mod's track is installed **Mainline trains** / **Metro trains** and **Metro
    loops**.
  - **The mainline's stations work with the metro's train mods** (owner: "train stops and parked trains - can we make
    those work with this new lot"), on both lands, on vanilla track: with Improvement Minecarts each platform track
    has its stop (gold near the buffers where a track ends, lapis mid-platform where it runs on) and a sign naming the
    station; with Choo Choo a station may have a train waiting where a track ends, facing out
    (`cities.railways.stops`, `cities.railways.oddsOfTrain`).
  - Customize: **Metro loops** (Wide / Tight / None, shown when a train mod's track is installed) is
    `subways.loops`; a metro in vanilla track keeps its tight loop whatever it says.
- **Create's track on the railways between cities no longer has the bed's gravel beside it at the track's own
  height.** Where the track runs below the old rail's height (on a bend that climbs, and over the lower half of a
  ramp), the gravel between and beside the two tracks, and the ground of the shoulders, now give way to the track's
  level two blocks either side of each track: gravel becomes an andesite slab or air, and grass and earth on a
  shoulder are taken down a block. A viaduct's parapet, a cutting's sides and a bore's lining are left as they were.
- **Railways between towns on CityWorld's own land** (`roads.kinds.railways`, off by default; Customize: "Railways
  between towns"). Until now a railway needed the "Cities apart" land. On CityWorld's own land the towns stand on
  one great grid, and on a wide survey of it the streets join fewer than a quarter of neighbouring towns: hills and
  sea lie between the rest. With this on, railway lines run along the grid in a strip of their own, one in about
  every four rows of districts and one in every four columns:
  - a **station** in the most built-up town district of every few along a line, two chunks long beside one of the
    town's streets, with a platform, a roof, lamps and a sign with the district's name;
  - **level crossings** wherever a line on the ground crosses a street (in town it is on a viaduct, below): the rails lie in the
    street's own surface, the pavement is cut through, and a lamp stands on a post at each corner;
  - a **stone-brick viaduct** on piers over rivers, lakes and bays, a **cutting** through low rises and a **lined,
    lit tunnel** through the hills, so a line joins towns the streets do not;
  - where a north-south line meets a west-east one it climbs over it on a **brick bridge**;
  - **two tracks** between the bigger towns, one between the smaller;
  - vanilla rails, with a powered rail on a redstone block every 24 rails and either side of every street, so a
    minecart given a push at one station rolls to the end of the line. A rail mod's track is used where the
    subway's rail pools hold one.
  Every town on CityWorld's land is at the same height, so the track is level from end to end.
  A stretch between two stations is left out where it would need a viaduct longer than `longestViaduct`, or
  would run through the ramp of a street's bridge over water (on a wide survey 11 stretches of 153). Only for
  worlds made with 7.8 or later (road styles by district), on the ordinary land of the Modern, Classic,
  Apocalypse, Destroyed and Sparse styles in the overworld; a line appears only in chunks made after the setting
  is turned on. A cart does not stop at a station it passes: it rolls on to the end of the line.
- **Highways between towns on CityWorld's own land** (`roads.kinds.highways`, on by default; Customize: "Highways
  between towns", under More options). On CityWorld's own land the street grid joins two junctions only where both
  stand on level town ground, so a highway's line stopped at the edge of one town and began again at the next, with
  hills, farmland or sea between. Now, where a highway's line leaves one town and meets another within 1,280 blocks,
  the highway goes on across the gap: through the hills in a **tunnel**, over the water on a **bridge**, and as a
  dual carriageway across open ground, ending at the junction where the town's streets begin. On a wide survey
  (seed 8675309, 41 by 41 districts) 63 of 81 gaps on highway lines are joined this way, 34.8 km of road; of each
  town's two nearest neighbours, 25 pairs of 43 are joined by road, against 13 before. A gap is left as it was
  where the streets already cross it, where it is longer than `longestGap`, where there is no town at one end, where
  it would cross open water wider than `longestBridge`, or where a street's bridge, another highway's bridge or a
  railway crosses it over water (on the same survey 14 gaps, and 12 more with the railways between towns on). A
  structure (a ruined portal, a shipwreck, a village) that would stand on the highway is left out, as it is on a
  railway's strip; `giveWay` turns that round. Where a railway between towns meets a highway on land it crosses as
  it crosses any street: on its viaduct in a built-up town, on the level in the open, and through the tunnel with
  it in a hill. Only for worlds made with 7.8 or later (road styles by district), on the ordinary land of the
  Modern, Classic, Apocalypse, Destroyed and Sparse styles in the overworld.
- **Through about half the towns the railway runs on a brick viaduct.** Where a line passes through built-up
  districts it is either raised eight blocks on brick arches along its own strip, every street passing under
  it through a girder span (no level crossing, the road, kerbs and pavements whole underneath), or it stays on
  the ground and crosses each street on the level. Which a town gets is dealt by the seed, one answer for the
  whole run of built-up districts a line passes through, so a line does not go up and down inside one town;
  the densest districts are the likeliest to have the viaduct and thin neighbourhoods the likeliest to keep
  the line on the ground. The share is a setting (`roads.kinds.railways.arches.share`, 0.5; `1` is a viaduct
  through every town, `0` none). At the edge of a raised town the line comes down a ramp of powered rail over
  the first two chunks of the district (a block down in every four; no street, roundabout, station or other
  line is ever there), or stays up where the next thing is another raised district. Level crossings have
  barrier posts, lamps, warning signs and stop lines (`roads.kinds.railways.gates`). A station in a town on
  the ground is a ground station of its kind: platforms at street level, the building beside them.
- **Units in the arches.** Each bay under the viaduct in a town is a small unit, as under a city's railway
  arches: a shop (one of the trades every shop in the world is dealt from, with its counter, stock, keeper and
  name over the door), an office, a workshop open across its whole front under a rolled-up shutter (or, when it is shut, behind a shutter with
  a door in it), a lock-up behind a roller shutter, or an arch
  left open as a way through. A paved footway runs along the foot of the viaduct from street to street, lit by
  lamps on the piers. Which a bay is, how many are shuttered and how often a lamp hangs are settings; the brick,
  the girder, the paving and the shutter are block tags; the inside comes from the same pools and room files as
  every other shop and study, so a furniture or shop mod upgrades them too. In a ruined world or zone they decay
  and overgrow like any building.
- **Stations by kind.** A station on this railway is now one of the station kinds (the same files as on a
  "Cities apart" world: `data/<namespace>/cityworld/station/`). It takes the lot beside the platforms on the
  town's side for its building and a paved forecourt that opens on the street. In a town the platforms are up on
  the viaduct: the building stands at the street, its platform door on the covered way under the platform, and a
  stair goes up to each platform. Where the district has a subway, about half the railway stations are joined to it
  (`roads.kinds.railways.joinSubway`): the district's subway station is built beside the railway station, with a
  door from the station's square (or from the foot of the platform stairs) straight into the subway's ticket
  hall, and its stairs down to the platforms. About half of those joined stations are one building with the
  subway (`roads.kinds.railways.oneBuilding`): the subway's hall is built of the station kind's own walls, trim,
  windows and roof, and where the station has a building it stands wall to wall with the hall, a wide doorway
  from the booking hall straight into the subway's, with no street or pavement between. Only the colour over
  the hall's doors is still the subway line's. Where the station has no building of its own (a north-south
  line's, or a station with platforms only) the hall is the station's building. The others keep the subway where it was: a board on the station's
  square gives its name, the distance and the way, and where it is within three chunks the railway station is
  the great one (the kind a four-district city gets). Nothing about the subway changes in a world without the
  railway between towns. A station beside a roundabout, or on ground that is not flat, has its platforms
  and stairs but no building.
- In an industrial district the arches hold machine shops and storage instead of shops and offices
  (`roads.kinds.railways.arches.industrialUnits`). A machine shop's machines are a block tag
  (`#cityworld:rail/arch_machine`), so a mod's lathes, presses and engines come in through a pack.
- When two lines meet, one goes over the other on its own bridge whatever height each is at.
- **Fewer railway lines by default.** `roads.kinds.railways.every` is 4 (was 3): about one row of districts in
  four has a west-east line and one column in four a north-south line.
- **Canopies stand on posts on both sides.** A platform canopy that does not lean on a building has a row of
  posts along the platform's edge side and another along its back, at each end of every stretch and no more
  than the kind's `post_every` apart, moved off any stair, bench or doorway. A canopy up on a viaduct no longer
  counts the station building down at the street as holding it. On every railway, "Cities apart" too.
- Where a unit's front or back wall met the stepped underside of its arch there was a see-through gap at each
  shoulder: the wall is whole brick there. An open-fronted workshop has no door and no jamb; a unit with a door
  has a whole front.
- Everything that grows is cut back over the whole width of the line as high as the tallest tree, and leaves
  left with no trunk are taken with it. Trees on the hill over a tunnel, and anything above a roof, are left.
  A giant mushroom is a tree for this: a cap whose stem the line cut goes with it.
- A shopping mall and its car park never take a chunk the railway between towns runs through, and a boulevard
  has no trees in the chunk where a line crosses it.
- A tunnel is an arch, not a square: the crown stands six blocks over the track bed with a curve of upturned
  stairs down to each wall, the same family as the railway between cities on vanilla land, and the mouth is the
  same arch in a ring of stone brick.
- Through an industrial district the line is edged with a metal fence instead of a hedge, and nothing grows
  beside the track: the ground there is coarse dirt and gravel. On a viaduct the fence is its parapet. The fence
  is a block tag, so a mod's chain-link or sheet metal comes in through a pack, and a second tag gives an
  occasional panel (graffiti, where a pack has any). Hedges and flowers stay everywhere else.
- Where one line climbs over another, each ramp now uses the whole of its chunk: a block up in every three,
  with every rail of it powered, instead of a block in every two over half the chunk.
- Stations differ from town to town: a halt where the town is small, a town station in a middling one, a city
  terminus in a big one or where the subway is a short walk away (and the desert and badlands kinds in their
  biomes). A pack's own station kinds are dealt the same way, by `where.min_districts` / `max_districts`: the
  railway counts a district for every three of the nine districts round the station that are town, from 2 to 4.

- **Car parks, drives and highways follow the road kinds.** Since 7.8 a street is made of its road kind, but a car
  park, a building's drive out to the street and the highways between cities apart still used the world's one
  road. Now a surface car park and a multi-storey one (its ground and every deck) are paved as the road they open
  onto: the most important road beside any chunk of it (a highway before a main road before a side street, the
  wider first), so a car park of many chunks is one surface throughout. A drive is paved as the road it leads to.
  A kind made of dirt, gravel or sand (a farm track, a country track) does not make a car park of dirt: only the
  paved blocks of its surface are used (a construction site's road gives its concrete and leaves its mud out), and
  where none is left the car park is the world's paving as before; a kind may also name a `parking` surface of its
  own. CityWorld's own kinds name a paved surface only for industrial roads (concrete), park drives (stone),
  construction roads (concrete and packed mud) and the sandstone tracks, and the town districts where car parks
  stand keep the world's road, so out of the box a world looks as before (seed 8675309: 93 car park chunks within
  ten districts of spawn, all paved as before); a pack's road kinds now reach its car parks. On vanilla land a highway's deck takes the
  `surface` and `lines` of the road kind for the `highway` tier where it runs (the `outland` district, by the
  land's biome under the road), where that surface has a slab for the half-block climbs; a road mod's surface and
  a pack's `street/surface` palette still come first, and CityWorld's own highway kinds name no surface, so the
  deck is `cities.highways.surface` as before unless a pack says otherwise. In worlds made with 7.8 or later.

### Changed

- **Worlds generate much faster** (1,024 chunks loaded at once on CityWorld land with the railways on, timed twice
  each on a quiet machine: 44 and 46 s before, 28 and 24 s after on 1.21.11; 43 and 46 s before, 29 and 24 s after on
  1.21.1 with Create). Nothing generated changes; the same
  work is done once, or side by side, or not at all where it was never used:
  - a chunk's city is built on the world's worker pool, as vanilla builds its own terrain, instead of in line, where
    the chunk system could start nothing else meanwhile;
  - the subway's search for the next station each way, which out in the country plans six platmaps each way, looks
    in its four directions side by side;
  - a chunk's ground heights are worked out once, however many lots the planner makes for it;
  - a structure set kept to the wild draws its start before the planner is asked whether the land is wild (that
    judgement plans the whole platmap, and most candidates draw nothing), and a generated chunk asks it only if it
    has such a start: 842 such plans fell to 258 over a 301-chunk square, with the same 140 starts.

### Fixed

- **A parked Choo Choo train came apart, its coupling chain dropped by the engine** (the owner's, in subway
  stations; in 7.x as well). Two faults. The engine's heading was written where Choo Choo never reads it (it keeps
  it in the engine's own `ChooChooEngine` compound), so every parked engine took the rail's direction instead,
  which turned each one parked facing east or south round; one coupled before it turned held its chain by the far
  end and broke it at once. And the cars stood 3 blocks apart where Choo Choo's resting gap is about 3.3, so
  before they were coupled it shoved the carriages apart and they rolled off. Engines now face the way they are
  parked and the cars stand 3.35 apart (measured: no shove, nothing moves, the heading kept through a save).
  Trains already parked keep their old state.
- **A Create train on CityWorld's own land stopped dead, with sparks, at a station where two stretches of a line
  meet** (the owner's, at Oakmouth). The track blocks ran on through the station, but Create's graph of the track
  did not: each stretch was handed to Create with only the first blocks of the next one shown, and Create's builder,
  coming to the end of what it was shown, left a dead end there, so the two never joined. Once a stretch is in, a
  dead end found near where it meets the next one is now joined to it, as Create does when a player lays the missing
  block; in a world made with an earlier 8.0 build this happens the next time that stretch's ground loads. **The metro
  had the same fault** where two lines share a station hall (the owner's two trains at East Middlevania Bend, each
  stopped at its own end of a 16-block gap): a gap in the middle of a line is joined there too, and a world made with
  an earlier build has every metro line in Create's track looked over once, at the start of its next session.
- **A metro line handed to Create in one session whose train was not yet built was never asked again in the next**
  (its chunks were not drawn again, and the start-up check skipped the metro when no main line was planned): such
  lines are now set out again at start-up, whether or not the world has main lines.
- **A highway's undersea tube was roofed in patches where it came ashore.** Each column of a tube chose glass roof
  or open road by the water it held itself, so where a shore crossed the road at a slant half the road was roofed,
  and a tide pool under a beach's deck left a strip of glass standing over the open road. In a new world the plan
  now says, for the whole road across, where the roof is: wherever the water's top stands over the deck.
- **Tree remnants on a railway.** A tree cut off the line lost only the blocks within the line's headroom: its
  trunk's top and its leaves were left in the air over the track, and where a train mod's track runs below the
  line's height (its bed gives way there) a stump was left standing in the bed. The whole trunk goes now, the bed's
  own block too, and the leaves no trunk holds any more go with it.
- **A street crossing a tunnel in a hill met a wall.** Where two streets of CityWorld's own grid crossed inside a
  hill, the tunnel was drawn as one straight tube and the other street ran into its side. A tunnel junction is now
  a chamber, open to each street that meets it, with an arch at each mouth and a lit roof. Only in worlds made with
  7.8 or later (road styles by district).
- **Cities apart: no more "Tried to access a block entity before it was created" in the log.** A city on vanilla
  land is drawn at CityWorld's street level and lifted to its own. Where furniture of a kind that can hold a block
  entity has none (most of Decocraft's and Cluttered's), CityWorld removes the placeholder the game keeps for it,
  but it removed the one that many blocks under the piece and left the piece's own; the loot pass then asked for
  an entity that was never made. On a test area with Decocraft: 8,165 warnings before, 0 after. In 7.6.0 and later.
- **Cities apart: a city above the street level read its biome, its snow line and its joining furniture at the
  wrong height.** The same lift: a biome was looked up as many blocks under the spot as the city stands above
  CityWorld's street level (a cave biome under a hill town), the snow test went by that height too, and a sofa
  that joins its neighbours when the chunk is finished was marked at the cell under it, so it never joined.
- **A build's driveway no longer joins the side of a bridge.** A schematic with a `Driveway` (the gas stations, a
  church, a bank) could be turned to face a street that is a bridge, a bridge's ramp or a tunnel there; its forecourt
  was then paved up to the bridge and the bridge's kerb and parapet cut open for it. A road no longer drops its kerb
  for a drive or a car park where it is a bridge or in a tunnel (every world, in chunks made from now on). In worlds
  made with 7.8 or later such a build is only ever turned to face an ordinary street, and where a district has none
  for it the build is not placed there.

## 8.0.0, part 2: highways (built as 7.10.0)

### Added

- **Highways across the country.** One main road in every three is a highway. Through farmland and the wild it is
  a dual carriageway: two roads of two lanes with a grass median between them and a lamp in it, the whole street
  wide. In town, at a junction, in a tunnel and on a bridge it is the main road it always was, and the dual
  carriageway narrows to meet it. A road kind can ask for this of any road (`width` up to 14 and a `median`), and
  name the `highway` tier in `where.tiers`. Setting `roads.kinds.highwayEvery` (3; 0 for none), Customize
  "Dual carriageways". PALETTES.md "Kinds of road".
- **Cities apart: a highway leaves a city at the city's real edge.** A city's edge wanders, and on a row near
  its rim the gate was found short of the city: the highway then ran on through the city's last chunks, where the
  city's own street was drawn across it. The gate is now the last chunk of city ground on its row, and the street
  the highway leaves by is paved on past the city's centre line to the next line of streets, so it no longer
  stops a chunk short of them (a bridge that ended at the city's river). Worlds made with 7.8 or later.
- **A retaining wall where a city stands high over its river** (vanilla land, worlds made with 7.8 or later).
  A city's river is left as vanilla made it and the city beside it is flat at its own level; where the two met at
  the edge of a built lot the drop was a sheer face of bare rock, 36 blocks of it under one city. It is now a
  stone-brick wall from the river's bed to a coping just over the street, mossy at the waterline, with a buttress
  every five blocks. Setting `cities.riverWalls` (8): the least drop that is walled, `0` for none. A mooring or a
  loading quay keeps its open side. The wall runs on under the end of a street's bridge, and the bridge stands on
  piers of the same stone brick. Open ground beside a river, in the city or round it, comes down to the
  river's own banks as a slope: it stood over the river as a cliff a chunk square wherever it had been brought to
  the city's level.
- **A quay edge where a city stands a little over its river** (vanilla land, worlds made with 7.8 or later).
  Below the height that gets the retaining wall, a built lot beside the water showed a face of bare earth along
  the chunk's edge. It is now a plain stone-brick quay edge from the river's bed to the city's ground, with no
  coping. Setting `cities.riverQuays` (2): the least drop that is faced, `0` for none. A promenade or a mooring
  keeps the quay wall it already had.
- **A river bank left to nature is left to nature** (vanilla land, worlds made with 7.8 or later). Some
  riverside lots are "the natural bank", and such a lot was levelled like a built one with nothing drawn on it:
  a bare square of grass standing in the river. It is now shaped as the bank it is, down to the water, surfaced and
  planted by vanilla, with its plank jetty where there is water for one. Water standing on open ground beside a river
  shallows and ends on a slope too, where it met the ground filled in beyond it as a straight wall of earth.
- **Cities apart: bigger cities get bigger roads.** A highway between two cities of three districts or more is a
  dual carriageway (two lanes each way, a median with a barrier), and between two of four or more a motorway
  (three lanes each way). It leaves each city at the street's width and widens over the first hundred blocks.
  Bridges, tunnels and tubes are as wide as the road through them. Settings `cities.highways.dual` and
  `motorway`.

### Changed

- **Cities apart: highways run straighter.** A highway's deck was a rolling average of the ground under it, so it
  rose and fell with every hill. It is now the tightest line that stays within six blocks of the ground: one
  slope across rolling country, a bend only where the land makes one. Setting `cities.highways.smoothing` (6; 0
  for the rolling average). Worlds made before 7.10 keep their highways as they were.
- **Cities apart: no more triangles of highways.** Where three cities were each linked to the other two, the
  longest of the three roads is no longer built. Every city is still joined to every city it was joined to.
  Setting `cities.highways.prune`.
- **Cities apart: highways on straight runs.** A highway was set out along the straight line between its two
  cities, at whatever angle they happened to lie: a road a few degrees off east ran for a kilometre with its kerbs
  stepping a block sideways every twenty. It is now set out along the compass and at 45 degrees, with a bend
  between the runs; it still moves aside for a hill, in one curve between two straight stretches. A straight run
  is straight to the block: its kerbs do not step in and out. One-block jogs on their own fell from about 2 to
  0.5 a kilometre on the test seed.
- **Cities apart: no gaps in a city's streets at its edge.** A city's edge wanders, and it left notches one or two
  chunks wide in the city's ground; a street planned across one was drawn up to it and on from its far side with
  bare land between. Such a notch is city ground now, so the street is whole (and a house or two may stand
  there). And a street that reaches the city's real edge ends as a street does, with its pavement round the end:
  it was cut off at the chunk's edge as if it went on. Worlds made before 7.8 keep their cities as they were.

## 8.0.0, part 3: road widths and verges (built as 7.9.0)

### Added

- **Narrow roads with verges.** A road kind can say how wide its roadway is (`width`, 4 to 10 blocks; every road
  was 10) and what its `verge` is made of. A narrower road lies in the middle of the street with a verge each side,
  level with the road, between it and the pavement. CityWorld's own lanes, farm tracks, country tracks and park drives are 6 wide
  now, and the main roads through farmland and the wild 8, all with grass verges. At a junction each road keeps
  its width up to the junction and the pavement steps out to its kerb. Bridges, tunnels, roundabouts and streets
  on a deck over water keep the full width. Drives into car parks and house plots cross the verge; cars park at
  the kerb only where the road is at least 8 wide; a boulevard's trees stand in the verge. PALETTES.md "Kinds of
  road".
- **Grass edges level with the road.** A track's or a country road's grass edge was a whole block above the road,
  like a town's pavement. It lies at the road's height now, and the lamps and signs along it with it (a road
  kind's `flush`).
- **Sandstone tracks where the ground is sand.** A road kind can name the biomes it is for (`where.biomes`). In a
  desert or on a beach the tracks are sandstone with sand edges, and in badlands red sandstone with red sand,
  instead of dirt and cobble on sand.

### Changed

- Industrial main roads have the same white lines as every other road (7.8's were yellow, which reads as "no
  parking").
- A farm track is dirt path from edge to edge and a country track a mix of coarse and rooted dirt (7.8's mixed
  dirt path with whole blocks, and the game shades every whole block beside a path).

### Fixed

- **Trees in road tunnels.** A Modern world scatters trees on the hill over a tunnel, and where the hill was no
  higher than the tunnel (at its mouth) they were planted on the roadway inside. (Since the tunnel roofs got
  their trees.)
- **One chunk of main road in the middle of a track.** Where a track crossed the line of a main road that was not
  built there, that one chunk was drawn as the main road. It is a chunk of the track now.
- **Customize: a setting's tooltip went away once the setting was changed**, until the screen was opened again.
  The same on the Structures page. (In every release with a Customize screen.)

## 8.0.0, part 4: road kinds (built as 7.8.0)

### Added

- **Roads by district.** A new world's streets are no longer all one road. Farmland and the wild have dirt tracks
  with grass verges, and paved country roads where a main road crosses them; housing districts have quiet lanes
  without markings; industry has concrete roads; a construction district's
  streets are half laid; parks have a stone drive. The tall and busy districts keep the road the world always had.
  (Asked for on GitHub issue #16.)
- **Main roads and side streets.** The street grid has a main road every few streets, placed by the seed, the same
  north-south as east-west. A street that runs through a tunnel or over a bridge is a main road too. Main roads run through quiet districts unbroken (a district that leaves a street out
  never leaves out a main one) and keep their markings, lamps and paving where the side streets around them are
  tracks. The street a highway leaves a city by is a main road.
- **Road kinds are data**: `data/<namespace>/cityworld/road/<name>.json` says where a kind of road goes (district,
  main or side, world style, look, zone state, land) and what it is made of (surface as a block, a tag or a mix;
  pavement; lines; bridge deck and rail; markings, lamps and traffic lights on or off). CityWorld's own nine are
  files a pack can replace. PALETTES.md "Kinds of road", EXAMPLES.md 25.
- **Settings `roads.kinds`**: `enabled` (left out: on in a world made with 7.8, off in an older one), `mainSpacing`
  and `mainJitter` (how far apart the main roads are), `missingStreets` (how often a quiet district leaves an inner
  street out: 0 never, 1 as always). Customize: **Road styles**, **Missing streets**.
- **F3 names the road** you stand on: its kind and whether it is a main road or a side street.

### Changed

- **Streets over water** (worlds made with 7.8): a raised bridge is built only where a street runs straight across
  water to land on both sides. A street that runs out over water and stops is a low deck on piles with a rail, a
  pier; before, it was a raised bridge that ended in the air and a last chunk with no deck at all. A junction or a
  bend over water is the same low deck, where one street's bridge used to cut across the other.

Worlds made before 7.8 are unchanged in every one of these: their new chunks keep the one road, the same streets
and the same bridges.

## 7.7.1 (2026-12-15)

### Added

- **CityWorld on Fabric**, on all six Minecraft versions (1.20.1, 1.21.1, 1.21.11, 26.1.2, 26.2, 26.3): the jars
  named `+mc<version>-fabric`, needing Fabric Loader 0.16+ and Fabric API. The same generator and the same plans
  from the same seed (the self-test's plan hashes match each version's NeoForge/Forge build), Customize, the
  experimental-settings warning skipped, F3's CityWorld lines, JourneyMap's map and minimap, commands and permission
  nodes (through the Fabric permissions API, inside the jar), `cityworld:linked_table` for LootLinker, and the mods
  CityWorld supports where they have a Fabric build. Not on Fabric: the Terrarium add-on (no Terrarium there).
- **A Technoblade statue**, in his memory, beside Sablednah's and Ed Churchill's among CityWorld's own statues
  from skins (it stands on roundabouts and in parks as the others do).
- **Statues from skins have a bright red**: the red mushroom block joins their palette. Red wool was the brightest
  red, so a skin's bright reds were built as orange concrete.

### Fixed

- **26.3: statues from skins stood as empty plinths.** 26.3 reads a structure's blocks by a new name (`id`, where
  every earlier version reads `Name`), and a statue is made as the game runs and marked as made by this version, so
  it was never upgraded: every block of it read as air, and only the paving and the plinth stood. NeoForge and
  Fabric 26.3; statues on the other versions were never affected.
- **A new world could stop at "Preparing spawn area" with Lithostitched installed** (seen on 26.2 Fabric with C2ME).
  Lithostitched keeps a villager's type by biome in a list that two threads must not add to at once, and CityWorld
  makes its shop workers while several chunks are generating together: one chunk by spawn failed with
  `ConcurrentModificationException` in `VillagerType.byBiome` and the spawn area waited for it for ever. CityWorld
  now finishes its villagers one at a time.
- **Statues from skins: pure white was built as black.** Any pure-white pixel of a skin (`#FFFFFF`) became the
  statue's black wool core, because "a block inside the figure" was marked by the same number as opaque white.
  Seen on Technoblade's shirt; a server's own skins in `config/cityworld/statues/` had it too.
- **1.20.1: Terralith turned a CityWorld world into a vanilla one.** On 1.20.1 a datapack's own overworld
  (`data/minecraft/dimension/overworld.json`, which Terralith for 1.20 ships) replaces the world type's, so with
  Terralith installed a new CityWorld world was plain Terralith terrain, with no error. A CityWorld world now keeps
  its own dimensions; a normal world still takes the pack's. Forge and Fabric. (The 1.21 lines never had this.)
- **1.20.1: Terralith's biomes on CityWorld's land.** Terralith for 1.20 brings its biomes in that overworld file,
  not the world preset CityWorld read, so none of them reached a CityWorld world. CityWorld now reads that file for
  `minecraft:normal`: 81 Terralith biomes in the first 3,000 blocks of seed 8675309, as on 1.21.11 (where Terralith
  adds them through Lithostitched).
- **Single player: a pack's preset biomes were sometimes dropped.** When anything asked for a CityWorld world's
  biomes before the world had handed over its pack's preset, the world went without them (Dreamwoods, Grand
  Terrain, Terralith) and the log said "the pack's preset biomes arrived after the biome bridge was built; ignored".
  Seen in single player only. The biome list now reads the preset itself, or is rebuilt when it arrives late.
  The log now says how many of a pack's climate points reach CityWorld's land.

## 7.7.0 (2026-12-13)

### Added

- **Zones: ruin by place.** A world can be dealt into areas that are **standing** (as built, lived in),
  **abandoned** (as built but overgrown, with nobody home) and **ruined** (decayed, overgrown, and dressed as an
  Apocalypse: wrecked car parks, malls and subway, junk loot, no parked cars, zombie spawners in the cellars). Set
  **Zones** in Customize (Mixed, Mostly ruined, Mostly standing, Ruined and abandoned, Standing and abandoned) and
  a **Zone size**, or `zones.mix` in a settings datapack with your own weights. An area is whole districts, so no
  building is half ruined at a zone's edge; on vanilla land (cities apart) each city is one zone, whole. In the
  CityWorld and Apocalypse world types; off by default, and a world without it is unchanged. F3 names the zone you
  stand in. (Asked for on CurseForge: "a map layout that combines destroyed, normal, and uninhabited areas".)
- **Real-world cities are no longer cut to their spacing** (with a settlement map: CityWorld: Terrarium
  Compatibility). A town was built at most as big as fits its `spacing` cell, so the closest spacing, which makes a
  city of every market town, cut the great cities down to 4 districts across. Now a city is as big as the map says
  it is, up to the new setting `cities.settledLargest` (default 16; Customize: Biggest real city), and its ground
  runs on into the cells beside it; a town in its way is built smaller, or is left out where the city covers it.
  On the Earth at zoom 12 and spacing 1024, London is 16 districts across where it was 4, with the same number of
  towns round it. For **new worlds** (stamp `made_with` 77): a world made before keeps its cities where and as they
  are. Worlds without a settlement map are unchanged.
- **Nether farms no longer pile up endermen** (GitHub issue #15). An enderman holding a block never despawns and is
  left out of the mob count, and one beside a bed of mushrooms is nearly always holding one, so in a warped forest
  next to a Nether farm they built up without end. Nether farms now grow nether wart in place of mushroom beds and
  have no mushrooms in their Nether growth fields; endermen cannot pick wart up. And the wart now grows: the Nether's
  biome ground counted a farm's soul-sand beds as wild ground, laid the biome's own ground over them and cleared what
  grew there, so no Nether farm had a single wart plant before (in a 25x25 chunk sample: 0 wart and 92 mushrooms
  before, 127 wart and only the scattered wild mushrooms after). Farms already generated keep what they have.
- **The ruined Nether's biomes take vanilla's shares** in a world made with 7.7 or later: wastes about 31%, crimson
  forest 27%, soul sand valley 19%, basalt deltas 16% and warped forest 7% (measured on a fresh Nether, 147,456
  samples; vanilla's own Nether on the same seed: 32, 26, 18, 17 and 7). They had a fifth each, so warped forest,
  where only endermen spawn, was three times as common as in vanilla's Nether (issue #15). Older worlds keep their
  shares, so new chunks meet the old ones; a modded Nether biome's share is unchanged.
- **Terrarium's rivers run through its cities.** On Terrarium Expanded's Earth a river is not a river biome, so a
  city paved straight over it: in London the Thames was gone but for the Isle of Dogs. Its rivers now count as
  river ground, as vanilla's do: nothing but a bridge is built on them, the water is poured in to the mod's own
  level, and the streets cross on bridges. New worlds only (stamp 77).
- **Zones of your own, for datapacks: a look by place.** A zone is a small file
  (`data/<namespace>/cityworld/zone/<name>.json`) naming a `look` and, if it likes, a state. Inside it every
  palette, block pool, building kind, room, spawn, shop and wrap file made for that look is used, the same files
  a world type's look already reads. So a pack can make each city of a cities-apart world an earth, fire or water
  city, or deal a continent into elf, dwarf and orc lands, with nothing but tags and three or four zone files. A
  zone with a `weight` is dealt into new worlds as soon as its pack is installed; a world's `zones.mix` names its
  own.
- **Vaults and cellar spawners are settings.** What only an Apocalypse had can be switched on in any world, or off
  in an Apocalypse: `decay.vaults` (the vaults under the wild hills) and `decay.hiddenSpawners` (zombie spawners
  hidden in buildings' cellars), with **Vaults** and **Cellar spawners** rows in Customize. Left alone, each is as
  the style has it: in an Apocalypse, and where a world's zones are ruined.

## 7.6.0 (2026-12-12)

The furniture update: thirteen furniture and decoration mods players asked for, most of them only on Minecraft
1.20.1 and 1.21.1.

### Added

- **Thirteen furniture and decoration mods furnish the city**, each on the Minecraft versions it has a build for:
  **Another Furniture**, **Handcrafted**, **Unusual Furniture**, **Urban Decor**, **Whimsy Deco**, **Cluttered**,
  **Create: Interiors**, **Dusty Decorations**, **[Let's Do] Furniture** and **Doomsday Decoration** (1.20.1 and
  1.21.1), **CobbleFurnies** (1.21.1 and 26.3), **Decocraft** (1.20.1, 1.21.1 and 1.21.11) and **Valhelsia
  Furniture** (1.20.1, 1.21.1, 26.1, 26.2 and 26.3). Install any of them and its chairs, tables, sofas, kitchens,
  bathrooms, wardrobes, lamps, televisions, clocks and clutter are in the rooms, its tills and goods in the shops,
  and its street things (mailboxes, bus stops, vending machines, hydrants, air conditioners, satellite dishes) on
  the pavements, walls and roofs. Some 1,350 pieces on 1.21.1, every kind of them looked at on a client. They mix with each other
  and with the furniture mods already supported; nothing changes for a mod you do not have.
- **Doomsday Decoration for Apocalypse** (GitHub issue #13): besides its furniture in any world, an Apocalypse
  world gets its blood, remains, broken glass, old newspapers, bullet holes and missing-person notices indoors,
  and on the streets its **wrecked cars**, an abandoned ambulance in the civic district, sandbags, barriers, oil
  drums, rubbish bags, a body bag, lost pushchairs and wheelchairs, and gravestones in the parks. Its whole cars
  park in the car parks of any city, and its wrecks in a ruined one's. On the outside of a ruin: boards across
  ground-floor windows and doors (most on houses and low buildings), hazard tape across a door in town, blood and
  cracks on the walls, fallen cones, road barrels, a road block, gas bottles, generators and floodlights. A wreck
  stands on the roadway, on whole ground under all of it, and clears the moss and litter where it stands. The
  roadway of a ruin has its share too: cones, a body bag, remains, blood, newspapers, rubbish, a shopping cart and
  runs of sandbags. Sandbags stand in runs that join into one wall, a crowd barrier whole (both ends, or both ends
  and a middle), and the mod's security camera is on the fronts of a town's buildings in any world.
- **Much more of Doomsday Decoration in an Apocalypse world.** Road blocks from kerb to kerb: walls of sandbags,
  lines of concrete barriers, trestles, coils of wire, a crowd barrier, a hesco, a machine gun looking down the
  street, a hummer, an airdrop nobody collected. Its remains each where their pose belongs: the ones that lie on
  the roads, pavements and floors, the ones slumped or sat only against a wall (at the foot of a building, or a
  room's wall), the ones on a rope under a ceiling. A checkpoint's boom over half the road. Loudspeakers on poles and
  walls, light towers, generators, more cameras; its armed street lamps over the road, most of them dead;
  motorcycles in six colours left where they stood; road signs, parasols, pedestrian rails, food stands, vending machines, portable toilets, cash machines, mailboxes, benches, awnings
  over the shops, air conditioners, fallen doors and rubble. Indoors: a **research laboratory** among the offices
  (benches of glassware and instruments, a protective suit on the wall), the same room **after the outbreak**
  (somebody against the wall, blood, a drip stand), a quarantine room, a room nobody left, a server room, a break
  room with a vending machine and an arcade. A **vault's** rooms take them too: its laboratory, armoury (weapon racks), server room and sick bay. In
  any world its shelves are in the shops, a mannequin at the draper's, its roller shutters on factory bays and
  its lit lantern among the street lamps. The abandoned ambulance now stands level (its box was sunk to the axles).
- **Spawn files: `"at": "roadway"`**: the roadway of a street between two junctions, turned to look along it, so a
  `row` runs across the street. `roadway:3-3` begins at one kerb, `roadway:7-8` is the middle of the road.
- **Doomsday Decoration in the hospitals**, any world: its hospital beds in the wards (heads where the plain
  beds' are), drip stands, wheelchairs, sample cabinets and protective suits along the ward walls, a laboratory
  bench with an instrument or glassware on it where a brewing stand stood, first-aid kits and medicine on the
  desks. For pack makers these are pools any mod can fill: `cityworld:furniture/hospital_bed`, `decor/ward`,
  `decor/lab_bench`, `decor/lab_machine`, `decor/lab_glass`, `decor/sick_bay`. A hospital without them is as it was.
- **Notes from before, in an Apocalypse world**: a dozen written books (memos, lab logs, a canteen notice, the
  vault's revised rules) turn up now and then in a ruin's drawers and more often in the vault's offices and
  quarters. One table, `cityworld:chests/notes`: replace it to write your own, or empty it to have none.
- **Spawn files: `"at": "wallfoot"`**: the ground cell at the foot of any wall, facing away from it: a building's
  own yard or the pavement under it.
- **Spawn files and room pieces: `trail`**: a line of a block over the ground from what was just stood, ending in
  another (Doomsday Decoration's trail of blood from somebody's remains, or out of a door: the new spot
  `"at": "doorstep"`). Whole blocks only.
- **Doomsday Decoration's petrol pumps on the gas stations' pump islands**, where the vehicle mods' pumps go
  (theirs take the place when one is installed too).
- **Room files: `"at": "ceiling"`**: a piece hung under the ceiling, over floor that is then kept clear.
- **A wide piece's footprint is its own**: a piece whose furniture-map layout covers several cells of ground has
  a slab pavement made whole under all of it, up to three cells by three (a portable toilet, a motorcycle,
  somebody lying on the pavement), and nothing else is stood in those cells. Before, a foot of more than three
  cells could not stand on a slab pavement at all, and a wide model stood on a plinth of one block.
- **Spawn files: a block tag for `block`** (`"block": "#cityworld:decor/remains"`): any one of the tag's blocks,
  picked for each one placed by the furniture map's weights.
- **Room files for a vault**: `"for": ["vault/lab"]` (also `vault/quarters`, `vault/office`, `vault/armoury`,
  `vault/mess`, or `vault` for any) furnishes an Apocalypse vault's room from a file, beside CityWorld's own.
- **Room files: `chance`** (0 to 1): how often a file is drawn where it is the one picked, for a room that should
  be a find and not every third office.
- **How mossy a ruin is: `overgrowth.moss`** (Customize → Overgrowth → Moss), 0 to 1: the share of the moss carpet
  overgrowth would lay that is laid. Minecraft 1.20.1 and 1.21.1 have no leaf litter, so there moss carpet stands in
  for it and a ruined road is far mossier than on the newer versions; this turns it down without touching the
  plants, vines and trees. The default, 1, changes nothing.
- **Spawn files stand their blocks through ground cover**: a cell holding only moss carpet, leaf litter, grass,
  small flowers, mushrooms, snow or vines counts as free, and the cover is cleared where a block is stood. Before,
  an overgrown street had no room for anything. The list is the tag `#cityworld:cover`.
- **Furniture map: `weight`**. A tag has no weights, so a piece in six colours was six times as likely as a piece
  in one. `"weight": 0.25` on a block makes it count for a quarter in every pool it is in (0 leaves it out, up to
  100). Doomsday Decoration's six suitcases are weighted down this way, and its remains set to be half of what
  lies on a ruin's floors.
- **Spawn files: `"at": "window"` and `"at": "door"`**: a cell against a window's glass (1 to 3 blocks above the
  street, or `window:a-b`), and the cell outside a door level with its upper half. For boards, shutters, tape.
- **Wider couches in the lounge**: a couch that is one piece two or three cells wide (Cluttered's, Decocraft's) is
  now among those a lounge can take, where its wall has the room.
- For pack makers: a furniture layout cell can be **turned** from its piece (`"turn": 180`: a car whose back half
  faces the other way), a cell of level-0 `minecraft:light` holds a cell that a one-block model is drawn into, and
  the pool `cityworld:fittings/block_car_wreck` fills a ruined car park's bays. A spawn file's piece of several
  cells written `[facing=*]` is tried all four ways round before it is given up. See PALETTES.md.
- For pack makers: the pool **`cityworld:decor/pelmet`**. A curtain that is only a strip along the top, listed
  there as well as in `decor/curtain`, is hung in the top row of a window alone ([Let's Do] Furniture's, Valhelsia Furniture's and
  Another Furniture's are).

### Fixed

- **Cities on vanilla land ("cities apart"): structures no longer stand a block in the air, and things no longer
  float on slab pavements.** Where a city sits at a different height from CityWorld's own level, everything a
  spawn file places from a structure file (a billboard on its truss, a kiosk, a food truck, a fire escape) stood
  that many blocks over its spot, and the slab under a bin or a stall was not made whole. Both since 7.4, on every
  Minecraft version; a city at CityWorld's own level never showed it.

- **New chunks no longer wait on the server thread for their biome**: laying a biome's ground (and the snow test
  and overgrowth's leaves) asked the live world for the biome of each column, which from a generation thread means
  waiting for the server thread, up to several hundred times a chunk. In a busy game (a fresh spawn in a large
  pack) a chunk could take seconds. They now read the biome from the chunks being generated: the same answers
  (compared at 40,000 columns), and a 24x24 chunk load on 1.21.1 a fifth quicker on an idle server (35 s against
  45 s). An old fault (5.4 or before), on every Minecraft version.

- **A mod's block that is not a whole cube is no longer a wall**: a mod that lists such a block in a vanilla tag
  (Cluttered's spools of thread and bolts of cloth in `#minecraft:wool`) had it built into walls and floors. The
  whole-block pools (`build/planks`, `wool`, `concrete`, `concrete_powder`, `terracotta`, `glazed_terracotta`,
  `modern_stones`, `end_stones`, `plaza`) now leave out anything that is not a whole opaque cube, and say so once
  in the log.
- **A spawn file's piece of several cells stands on whole ground**: one laid out by the furniture map over
  several cells (a car, a bench) needs a whole block under each cell of its foot; a small one (up to three cells)
  may stand on a slab pavement, and every slab under it is made whole, not only the one under its own block.
- **A row of a spawn file's blocks runs along a slab pavement**: only the first block's slab was made whole, so
  the rest of the row had nothing to stand on and a row there was one block long. `pad` now makes the pavement
  whole all round a piece, not only either side of it.
- **`"at": "window"` wants wall over the glass**: a fence of iron bars or glass panes counted as a window, and a
  board hung in the air beside it.
- **A spawn file's block stands dry**: a mod block whose default state is waterlogged (one that never says it is
  not) was placed full of water and flooded the pavement. It is dry unless the file says `waterlogged=true`.
- **A mod's block that needs a finished world to join its neighbours no longer stops generation**: Another
  Furniture 3 on 1.20.1 does (its sofas and chairs), and a city with it installed stopped a server while it made
  its spawn.
- **Pieces that join only in a finished world do join**: a furniture-map piece with `reconnect` and one like it
  beside it is now also shaped again when its chunk is finished, before a player sees it (Minecraft's own list for
  that). Another Furniture's and CobbleFurnies' sofas stood as single seats side by side: of 90 pairs on a 1.20.1
  server none were joined, now all are (and all 171 pairs of the two on a 1.21.1 server). For every mod's
  `reconnect` pieces, not only the new ones.
- **No "Tried to load a block entity ... but failed" line for a mod block that has no block entity**: a mod whose
  every block is of a kind that could have one (Decocraft) logged that line once for each block CityWorld placed.

- **What stands on a wall shelf faces the room**: a piece from `decor/surface` on a shelf was turned any of the
  four ways, so a radio showed the room its back or its side three times in four.

### Notes

- Whimsy Deco needs **GeckoLib** and does not say so: without it the game stops while loading, and the crash
  report names another mod.
- Dusty Decorations 2.3.2 for 1.21.1 does not start on a dedicated server (it reads a client setting there). That
  is the mod's; in single player it is fine.
- CobbleFurnies 1.2.1 for 1.21.1 needs NeoForge 21.1.265 or newer, and on 26.3 NeoForge 26.3.0.64 or newer.
- Valhelsia Furniture 1.1.0 on 26.2 and 26.3 can fail to load in a big pack (it starts before Valhelsia Core is
  ready). That is the mod's, with or without CityWorld. `dependencyOverrides = {valhelsia_furniture =
  ["+valhelsia_core"]}` in NeoForge's `config/fml.toml` makes it wait.
- Some pieces still stand in a row as single pieces: Valhelsia's desks and curtains, [Let's Do] Furniture's sofas
  and desks, Create: Interiors' seats, Another Furniture's curtains (Valhelsia's desk joins only as a player
  places one beside another).
- Decocraft 4.0 (Minecraft 26.x) is no longer made of blocks and is not supported; 3.0 on 1.20.1, 1.21.1 and
  1.21.11 is.

## 7.5.1 (2026-12-09)

### Fixed

- **A world with a settlement map could hang at "Loading terrain"** (7.5.0): on Terrarium's Earth with the Terrarium
  add-on, a small city spacing and a long highway reach (1024 and 6), the first highways asked for some 800 cells at
  once, each cell asked its neighbours first, and every planning thread ended up waiting on a neighbour still queued
  behind it. A thread that needs a cell no one has started now judges it itself. A world that hung now loads its
  spawn in about a minute where it hung.

## 7.5.0 (2026-12-09)

### Fixed

- **Highways over high water** (GitHub issue #12): on Terrarium Expanded's Earth, where lakes and rivers lie above
  sea level, a highway sloped down into them, "like the Red Sea crossing". It now knows the water that is there —
  Terrarium's own lakes and rivers, read from Terrarium — and a bridge deck stands `clearance` above it, climbing to
  it at `grade` from either bank. Worlds made with this version (`made_with` 75); an older world's highways are kept.

### Added

- **Underwater highways**: a long, deep crossing (water 96 blocks across or more, mostly 10 deep or more) goes under
  the water in a lit glass tube at the share `cities.highways.underwater` (default one in two; rivers and narrow
  water are always bridged). The tube follows the sea bed down and up at the highway's grade, under the land
  tunnel's arch: glass where the water is, masonry into the bed or the bank, the bed built up under it where it runs above, an open cut where
  it comes up on a dry shore; tunnel signs at each end. The chunk probe's `survey:highways` lists the crossings.
- **Settlement maps** (`api.CitySettlements`): a mod can say where a world's real towns are, and vanilla-land cities
  follow it — each city spacing's biggest town (its dense core, weighed by how dense) becomes its city, centred on
  that core and sized to it and its suburbs, and its districts are dealt by what the map says is there (towers at a
  real city's centre, shops and offices in dense town, houses in suburbs, farms beyond). A town near a cell's edge
  may reach over it; where two would meet, the bigger keeps its ground. A world made before keeps its cities. A map
  may also name each city after the real place (`placeName`), and each district of a bigger city after a real
  place inside it (`districtName`: Watford, Sutton, in London): town boards, building signs, F3, `/cityinfo` and the
  map overlays take the district's name, highway signs the city's, and a spawn rule for a city matches its
  districts too.
- **The place on the map's info line.** JourneyMap's CityWorld info slot (the minimap's info line, and the hover line
  on the fullscreen map) starts with where you are: the district and its city where they differ ("Brent, London"),
  else the place's name; nothing in the wild between cities. `api.CityWorldAPI.cityName` gives the city's. The line
  now follows the player again after the fullscreen map closes (it kept the last chunk hovered), and a chunk whose
  question the server dropped (one at a time per player) is asked again, where it used to stay blank.
- **Add-on settings** (`addons` in a world's settings, `api.CustomizeRows`): an add-on keeps its own settings in the
  world and puts its own rows on the Customize screen under its own heading.
- **Adjusting the borrowed preset** (`api.LandPresets`): on vanilla land that takes its terrain from another mod's
  world preset ("Terrain from"), an add-on may change that preset's overworld before CityWorld builds on it, from its
  own settings — the Terrarium add-on sets the Earth's zoom and spawn point this way.
- **F3 names the city** you are in on vanilla land (its name, middle, districts, streets' level and how far its edge
  is), and on a settlement map what the real place under you is.
- **CityWorld: Terrarium** (a separate add-on, 1.0.0): cities where the real world's are on Terrarium Expanded's
  Earth, from the Global Human Settlement Layer (bundled; nothing downloaded). Its Customize rows: **Real towns**
  (cities and towns, the default; down to villages; big cities only; off), and Terrarium's own **Zoom** (8 to 12; a
  new world starts at 10, where a big city spreads over several districts) and **Spawn** (Terrarium's own point, or
  one of thirteen big cities), which a CityWorld world could not set before. Each city takes its **real name**
  (GeoNames, bundled): London is London, and its districts are Watford, Brent, Sutton.

## 7.4.0 (2026-12-07)

### Added

- **Rooms as data** (registry `cityworld:room`, from GitHub issue #11): a room of a building's floor or of a house laid
  out by a file, from a structure template, from pieces ("this pool or block, at this cell, facing so"), or both,
  offered by weight beside CityWorld's own rooms. A room names what it may be (`flat`, `office/private`,
  `house/kitchen`...), the least size it needs, mods it requires, looks, styles and districts. Every cell it fills
  must be open floor that no stair, doorway or door keeps clear; doorways an interior wall may still be given are
  known before the rooms are drawn. Chosen from the seed and the place, never the lot's dice: no file offered, no
  roll. Four ship for Yuushya Townscape (a study, a television lounge, a kitchenette, a meeting room). PALETTES
  "Rooms as data". A building kind may name a furnisher of its own (`"floors": ["yourpack:lab"]`): an interior made
  only of the room files `for` it (`Rooms/Populators/FileRooms`).
- **Settings `treasures.interiors`**: `clutter` (the share of the second furnishing pass, 1 = as ever), `pets` (1 in 8)
  and `roomFiles` (on); Customize **Clutter**, **Pets**, **Room files** under Treasures.
- **Pool `#cityworld:decor/pet`**: a home's pet on open floor in one home in eight, by the seed and the place. Filled
  for Yuushya with its four cats (tabby, black, orange, white) and its two fish tanks.
- **Yuushya Townscape, finished** (YUUSHYA-PLAN.md section 8; every block read from its jar into
  `YUUSHYA-INVENTORY.md` and `scripts/yuushya_inventory.json`). New hooks, each for any mod:
  - **Roof kits**: `#cityworld:fittings/roof_kit` (a slope that is not stair-shaped) with its corner and ridge pieces
    by tag, `#cityworld:roof_kit/<namespace>/<slope>/outer|inner|ridge`, for a share of pitched house roofs
    (`cities.lots.roofKits`, a third). Yuushya's four full-pitch roofs are one.
  - **A companion** in the furniture map, `top`: a block stood in the cell above a piece when it is free, there or
    not by position (the water cooler's bottle, owner's find).
  - **A layout cell of another block** (`"block"` in a layout part): a bed frame with its mattress beside it, a car's
    back half behind its front.
  - **Low pieces go on top**: a piece whose collision tops out under a block (a 12-pixel parcel) is only the top of
    a stack, in warehouses, workshops and barns ("packages stacked in a warehouse float", owner).
  - **Cars of blocks**: `#cityworld:fittings/block_car`, parked in car park bays in place of the two-by-four block car,
    and in the bays a real vehicle mod leaves empty (half of them).
  - **Overhead lines**: `#cityworld:fittings/utility_pole` stood on the kerb of a street in the lower-built districts
    (neighbourhoods, farms, lowrise, industry, construction, outland), an arm beside its top from
    `#cityworld:utility_pole/<namespace>/<pole>/arm` and a wire from `/wire` strung through the arms down the street,
    each wire laid with its sag (`distance`) worked out as the mod does (`cities.lots.utilityPoles`: seven streets in
    ten there). A line goes on through a junction or round a bend that two lines run into: straight over where it only
    crosses, on a corner pole where it turns; east-west lines hang a block above north-south ones. Yuushya's pole,
    service-drop arm and wire are one. Which districts have lines is `cities.lots.utilityPoleDistricts`, and which have
    traffic lights `cities.lots.trafficLightDistricts`.
  - **Traffic lights**: `#cityworld:fittings/traffic_light` at the built-up districts' junctions, a post from
    `#cityworld:traffic_light/<namespace>/<head>/post` on the two corners without a street lamp and a head toward each
    street, near side or far side, by `roads.driveOnLeft` (`cities.lots.trafficLights`, 0.6). Yuushya's two signals.
  - Yuushya's traffic signs are not used: its limits are 60 and 90 and it has no stop or dead-end sign.
  - **Spawn `pad`**: a slab pavement made whole beside a wide piece too (a vending machine looked perched on a one-cell
    step, owner).
  - Yuushya's beds, cars, framed windows (`fittings/window`), flat screens, ceiling fan and coffee machine are used,
    and the bottle stands on the water cooler.
  - **A toilet and its cistern**: a piece whose layout reaches behind its own block stands that far off the wall,
    and a bathroom picks a toilet two cells deep ("Did your toilets get plumbed in?", owner). Yuushya's toilet has its
    cistern built in, so it stands alone.
  - **Rugs drawn three by three**: the furniture map's `spread`, the cells a model reaches round its block; such a
    piece is laid once where all of them are floor.
  - **Pools `furniture/washer`** (a washing machine against a kitchen's free wall, one kitchen in two; Yuushya's is
    not in it, being a cell and a half wide and two high),
    **`decor/curtain`** (curtains at the ends of each run of window), **`decor/exit_sign`** (over the ground floor's
    outside doors) and **`shop/<trade>/wall`** (clothes on hooks in a draper's), all empty as shipped.
  - From Yuushya also: a cat and a fire extinguisher among the floor things, water stains on a ruin's walls, and spawn
    files for awnings over shopfronts (three long rain sheds joined, over the shop's doors), burglar mesh on
    ground-floor windows and graffiti in alleys and on a ruin's walls.
- **A shop counter's till** is a mod's till where `#cityworld:shop/till` has one (Yuushya's checkout computer and card
  reader), in place of the quartz stair that stood for it.
- **Out of doors is not a room**: a floor cell with no ceiling over it (a rounded corner's porch behind its columns, a
  strip past a wall that the floor above does not cover) takes no room, furniture or shop rack, and nor does a ledge the
  floor above juts out over (roofed, but a walk along the floor comes out from under the roof before it meets a wall:
  a shop's counter and racks stood outside its wall there).
- A spawn file's picture bigger than its block (the furniture map's `spread`) hangs only on a wall that stands behind
  all of it: Yuushya's graffiti, three cells wide, hung half in the air from a nook two wide.
- Glasshouse and barn double doors have both leaves (the second cell's post was drawn over one).
- A kitchen fits a fridge with one cell of worktop beside it (it wanted two, so a fridge needed a wall seven long), and
  a fridge three cells tall (it took two at most, so Yuushya's never stood).

- **Yuushya Townscape** (Forge 1.20.1, NeoForge 1.21.1 and 26.1: the versions it exists for). With it installed
  the city's rooms are furnished from its chairs, tables, couches, desks, bookcases, cabinets, kitchen units,
  cooker, fridges, screens, lamps, kitchenware and wall art; shops stock its goods shelves by trade with a till on
  the counter; parks seat on its benches; and about half of all walls are built of its bricks, tiles, marble,
  cobbles, worn concretes, metal sheet, framed woods and striped cloth; and the streets get its hydrants, bins,
  mailboxes, poster stands, parked scooters and vending machines, with its air-conditioner units up the walls
  and satellite dishes on the roofs; a world may take its asphalt for its roads, with its own centre line and
  crossings, and its lantern on a post for its street lamps. 302 hand-picked entries in 48 pools and 22 spawn
  files; nothing changes without the mod. Its cars, traffic signs, windows and roofs are to come.
- **For furniture mods and packs:** a piece marked `reconnect` in the furniture map now joins its neighbours as
  it is placed, in every role (bookcases, benches, counters: before, only sofa runs and wall shelves were
  joined, and a row of anything else stood as separate pieces until a player placed a block beside it); a
  hanging light takes the map's `props` and `vary` (for a light told where it is by a property of its own); and
  new pools, empty as shipped: **`cityworld:shop/<trade>/wares`** and `cityworld:shop/wares` (what a shop sells,
  stood by its counter and along its walls) and **`cityworld:shop/till`** (what stands on the counter) A block a
  spawn file places is turned by its furniture-map `facingOffset`, and one with a `layout` is stood whole. A road
  surface's pieces can be named by tag where the mod's names do not follow CityWorld's rule
  (`cityworld:road_kit/<namespace>/<path>/<piece>`), and a street lamp that is a head on a post of another block
  names its post (`cityworld:street_lamp/<namespace>/<path>/post`).
- **Fire stations and police stations.** New worlds get both, here and there in the built-up districts. A fire
  station has engine bays open to the street with the kerb dropped in front, an engine in each (Immersive
  Vehicles' fire truck or Ultimate Car Mod's red transporter where either mod is installed, else one built of
  blocks), lockers and an alarm bell, a watch's quarters
  upstairs and a hose tower on the roof. A police station has double doors between blue lamps, a waiting room
  and counter, two cells behind bars, an evidence chest and a weapon rack, offices above and holding cells on the
  top floor. Each carries its place's name on its front and its own loot (`chests/fire_station`,
  `chests/police_station`). `/cityfind lot fire_station` and `police_station` find them. Worlds made before 7.4
  are left as they were planned.
- **Statues from skins.** A player's skin dropped in `config/cityworld/statues/` as `<name>.png` becomes a statue
  of them in roundabouts and parks: a block for each pixel, in the nearest of ninety common blocks, 32 tall on a
  stone plinth, solid inside. Nothing is downloaded; the wiki's *Custom Schematics* page has the details. Two
  come with CityWorld: Sablednah (in place of his hand-built statue) and Ed Churchill, who wrote CityWorld. The
  hand-built player statues are filled in (they were hollow shells). A fit-out file may name a family of
  schematics by the start of their name (`"schematic": "statue_*"`).
- **Greenhouses and zen gardens.** In a world made with 7.4 a tenth of crop fields stand under glass, the whole
  field one house (`cities.lots.greenhouses`), and about one park chunk in sixteen is a zen garden: raked sand
  and rocks, moss and bamboo, a blossom tree, a pond, a stone lantern (`cities.lots.zenGardens`). Six palette
  parts (`farm/greenhouse_*`, `park/zen_*`) let a pack choose their blocks. A quarter of the glasshouses of
  low crops are vertical farms: the bed stacked three to five high on lit decks (`cities.lots.verticalFarms`;
  `verticalFarmTiers` raises the most to twelve). A glasshouse's walls stand a cell in from the lot's edge with
  the pavement run up to them, and it has a doorway only toward a road (`farm/greenhouse_door` hangs a pack's
  doors in it). Palette part `farm/soil` lays every tilled field in a pack's own bed in place of farmland: the
  whole bed, with no earth between the rows and no water channels. `park/zen_step` is a zen garden's stepping
  stones (a thin piece is laid on the sand), a raked block with an `axis` is turned the way the rake ran, and the
  garden's tree answers to a pack's `tree` wraps.
- **Hay barns** (`cities.lots.barns`, off as shipped): a field of stacked hay as a barn, the hay to its rafters
  among barrels of what the farms grow. Palette parts `farm/barn_frame`, `barn_wall`, `barn_roof`, `barn_crate`.
- **A city with people in it.** "Beings" barely worked: a street's residents were refused before their odds
  were looked at (the roll asked for a spot that was solid and then for the same spot to be empty; the original
  plugin reads the same), so "Always" put 48 villagers in 961 chunks of city. That is fixed, and how many are
  tried for is now yours to set: **People on streets** and **People indoors** in Customize
  (`spawns.residents.streets`, `floors`; `places` by datapack), from None to Crowded. Offices, flats, shops and
  works have people on their floors for the first time. The defaults give a little more than before (42 against
  33 on the same ground); everything turned up gives 1,170. New chunks only. Witches are no longer one resident
  in ten: they are baddies.
- **Customize, regrouped.** The same options in sections that say what they are: World (climate, biomes,
  trees), Terrain, Features (streets, buildings, out of town, under the street), Decay and light, Spawns,
  Treasures (each place's chests beside their odds, then the spawners), and a new **Mod support** section for
  everything that only does something with another mod installed (Cobblemon, cash machines, the train mods,
  vehicles, bridges, biome mods), each with a tooltip naming its mod.
- **Pyramids as building kinds.** `"type": "cityworld:pyramid"` in a building kind file is a stepped pyramid over
  a square of chunks, two to four a side: tiers from the kind's palette with terraces between, stairs up the
  middle, each tier furnished, lit and looted as a floor of any building, double doors on its road. A tier may
  be one open floor instead of rooms: `cityworld:lobby`, `cityworld:desk_rows`, `cityworld:boardroom`. See
  Building-Kinds.
- **A market in a roundabout's middle** (`cities.lots.marketRoundabouts`, off as shipped): the island paved flat
  with no statue, and `market` spots round its edge for a pack's stalls. Spawn files can name it
  (`"lots": ["RoundaboutMarket"]`).
- **Across a street from wall to wall.** Spawn spot kind `overstreet`: a street with a building either side, each
  up to four cells back from the road's chunk. The road's chunk draws the girder (`run: across`) or strings the
  wire (`run: span`), so it no longer matters that neither wall is flush with a chunk's edge. A span's bracket
  and a row's block entities may now stand just past the chunk that draws them.
- **What flies, from a pack** (registry `cityworld:airborne`): a structure template in place of CityWorld's hot-air
  balloon or flying saucer, with a base on the ground and a tether up to it if the file names them. An airship takes
  a screen down each flank and lights along its belly from pools (`fittings/airship_screen`, `light/airship`). A
  spawn file's `structure` with a `lift` hovers over its spot. CityWorld ships none of it: its own sky is as it was.
- **Airships over the city.** In a Modern world made with 7.4 about one district in twenty-five has an airship
  flying along one of its streets, between the buildings (`cities.lots.streetAirships`, `0` for none; other
  styles ship without). The wild's airship is sited over two wild chunks, and
  where a city is later laid a road or a quay takes one half and neither is drawn, so a built-up world had none.
- **A mod's world type can have the Customize button.** A world type built on CityWorld's generator had no
  Customize button unless it was one of CityWorld's own. A mod now asks for it in its `neoforge.mods.toml`:
  `[modproperties.<modid>]` with `cityworld_customize = "<modid>:<world preset>"`. The screen opens on that
  world type's own settings, with the style held.
- **A spawn file may keep to what stands on the ground** (`grounded`): its signs are not hung on an airship, a
  balloon or anything else a pack flies. Files without it are placed as before.
- **Farms, for a pack that builds them its own way.** `cities.lots.fallowFields` (off: no field is left
  fallow); a `farm/soil` palette is laid under crops only (a paddock keeps its grass, an orchard its earth); a
  glasshouse has a doorway in every wall where the strip outside is paved, raised on a sill on a pavement of
  slabs; a vertical farm has a ladder up through its racks; a barn has a doorway in every wall; and the small
  barn every farm district has is built of `farm/barn_wall` and `farm/barn_roof` where a pack names them.
- **A fit-out file can leave a schematic out of a world** (`leave_out`): a pack keeps a bundled schematic, or
  every schematic of a name, out of its own style or look.
- **A look's swaps tell a railing from a post.** A `look_swap` file's new `joined` map is used for a block that
  stands in a run (placed joined to a neighbour, or a schematic's fence with another beside it); `swaps` is then
  for the ones that stand alone.
- **A zoo's fence from a pack** (`#cityworld:fittings/zoo_fence`): the fence round every pen, with its own gate
  where the block has one by name. Empty as shipped (each habitat keeps its own fence).
- **Park benches from a pack** (`#cityworld:fittings/park_bench`): a stairs-like block in place of the wooden
  stairs a park uses for seats.
- **`NoLoot` in a schematic's sidecar**: containers that stay as built (`NoLoot: "*_shelf"`, or `all`). The
  bundled church's cross of shelves is no longer stocked.
- **`/cityfind` and `/cwlocate` answers are links.** The coordinates are green and clickable, as vanilla's
  `/locate` shows them: a click puts the command that goes there in the chat box.
- **Paintings by look, and of every size.** A pack's paintings replace the game's on CityWorld's walls:
  painting-variant tag `cityworld:paintings`, or `cityworld:look/<look>/paintings` for a world of one look.
  CityWorld hung only one-block paintings; it now hangs any size that fits the wall it has found (every cell of
  the picture clear, with wall behind it), so new chunks have the game's big pictures too.
- **A drive across a slab pavement lies flush.** Where a building's forecourt crosses a pavement of slabs (a
  fire station's bays, a schematic's path) and the road's surface has a slab of its own (`<surface>_slab`), the
  drive is laid in that slab, level with the pavement. It was full blocks, half a step proud.
- **A shop kind's name on the shop line.** F3, `/cityinfo` and the map's hover named a shop of a kind from data
  on the interior line and its base trade on the shop line; both name the kind now.
- **Cell bars meet their doors.** Iron bars beside a cell's door now run up to it (bars do not join a door of
  themselves, which left a slit beside every one).
- **Boulevards.** In a world made with 7.4, one city street in ten is lined with small trees, two to a chunk
  down each pavement (`cities.boulevards`, `0` for none).
- **Wraps** (`cityworld:wrap`): a datapack file stands a tree, a boulevard's trees or a piece of plaza art as a
  block of the pack's own, which is told the block it stands in for: a park with some of its trees as holograms.
- **Places of worship.** About one built-up district in ten has a church (a pitched roof and a steeple with a
  bell, pews and an altar), a synagogue (twin towers and a round window over its doors, a reading platform and
  an ark), a mosque (a dome and a minaret, prayer rugs and a niche) or a temple (tiered eaves under a glazed
  lantern, cushions, a bell and an altar): one of the four, never two in a district. The church is open to its
  rafters, the mosque to its dome and the temple to its lantern, with lamps on chains. Each is a data file like the stations, with its own loot (`chests/worship`); `/cityfind lot church`
  and the rest find them. The bundled **Lamb of God Church** schematic replaces the old taco church.
- **Building kinds: a building from one data file** (`cityworld:building`, the new wiki page *Building Kinds*).
  A datapack or mod describes a kind of building (which districts, how often, floors and their heights, walls,
  window rhythm, roof, a palette for any part, what furnishes each floor, loot, a name) and CityWorld builds it
  as it builds its own, sited beside a road or as a share of a district's ordinary buildings. The two stations
  are kinds: a pack changes them, switches them off, or adds its own. Spawn files target a kind by id.
- **`/cityfind lot` suggests more:** `hospital`, and every building kind.

- **A wall dressed to its top** (`per`): a spawn file's odds and count for each so many blocks of a `facade`
  band, and a band may run past any roof. The chunk's walls are read once for every file (they were read again
  for each band).
- **Palette part `street/bridge`:** a bridge's deck and ramps, a slab.
- **Girders and cables reach the far wall:** a row run `across` may go four cells into the next chunk to a
  wall set back from its edge (`row` up to 24), a `gap`'s far wall may stand in the next chunk, and a
  `structure` piece may overhang the next chunk by four cells (a fire escape over the pavement).
- **More wires from a span** (`fan`, `spread`, `run: drape`): several spans from one block to far ends close
  together, at an angle across a street, or slung along the same wall; `cityworld_spans` lists every far end.
- **Spawn files stand things on slabs:** a bottom slab counts as a floor, and is made whole under what stands on
  it; a slab market paving is laid whole along the kerbs, where the stalls stand.
- **Spawn files place structure templates** (`structure`, `structure_bottom`, `structure_top`, `every`): pieces
  stacked up a wall while it lasts — a fire escape from the alley to the roof, a piece per floor.
- **A look for one world type.** A world's settings can name its look (`world.look`), and its buildings then read
  `#cityworld:palette/look/<name>/<part>` before every other palette; a spawn file that lists the name under
  `styles` applies to that world type only. A mod or pack can ship a world type with its own look and leave Modern
  as it is.
- **Every pool, for a look.** A world that names a look reads `#cityworld:look/<look>/<pool path>` before the
  shared pool, for every block pool there is: fences, doors, street lamps, furniture, decoration, crops.
- **Block swaps for a look** (registry `cityworld:look_swap`): like the substitute data map, but only in worlds
  that name the look. The catch-all for a look that wants, say, no wood anywhere.
- **Facade and alley spots see a wall in the next chunk**, so a building flush with its chunk's edge is dressed
  on that side too.
- **Spawn files: `gap`, `lift` and `run`.** `at: gap` is the narrow slot between two buildings; `lift` raises a
  placement above its spot; `run: across` lays a row away from the wall until it meets something (a cable from wall
  to wall); `run: span` places a block on each of two facing walls and tells the first where the second is
  (`cityworld_span` in its block entity), for a mod to draw a slung cable between.
- **Street dressing keeps off monuments:** nothing is hung on a roundabout's statue or a road's booth, and a row of
  wall pieces needs a wall behind every one. A quay's derrick has palette parts `quay/crane_mast` and `quay/crane_arm`.
- Signs from a pool: `#cityworld:fittings/sign` replaces every standing and wall sign CityWorld writes (street
  names, plaques, station boards), `#cityworld:fittings/hanging_sign` every hanging sign (shops, mine mouths, the
  vault); one picked by position, the wall form found by name. Empty, so nothing changes until a pack fills them.
- **Pedestrian market streets: `cities.marketStreets`.** That share of streets is paved over at the sidewalk's level
  (palette part `street/pedestrian`, the sidewalk's paving otherwise) and a `market` file's stalls stand in a row
  along each kerb, facing the middle.
- **Ruins by district: `cities.districtRuin`.** In a world whose buildings stand, the chance a building of a
  district is a ruin anyway (`"lowrise": 0.05`).
- **A road's centre line in two halves.** A road mod surface with `<surface>_half_broken_line` (or `_half_line`)
  draws its centre line from two of them, stripes meeting in the middle.
- **Spawn files: `row`, `stack`, and two-high blocks.** `"row": n` stands blocks side by side along a wall and
  `"stack": n` repeats the row upward; placed blocks join up as a player's do; chest-like
  blocks pair up (a double chest, a double dumpster); a door or anything else with a lower and upper half is placed
  whole. A spawned block no longer lands on a cell another file has already filled.
- **Palettes by district.** Any part's palette can be given for one district (`palette/district/<district>/<part>`,
  or `palette/look/<look>/district/<district>/<part>` inside a set): dark glass downtown, rusted sheet at the edge.
- **A new palette part, `building/trim`:** a course round the outside of a building at every floor line. Nothing
  is drawn there unless a pack fills it; filled with a light it is a strip of neon up the tower.
- **A new palette part, `building/post`:** the thin posts at a building's stepped corners and its roof aerial,
  which were always spruce fence and cobblestone wall.
- **Districts re-dealt: `cities.districtMix`.** A world type can say what each district becomes
  (`"farm": {"industrial": 2, "lowrise": 1}`): no farms and more industry, without touching where CityWorld puts
  its districts. On both lands.
- **Dressing the street: four more places a spawn file can put things** (`at`): `facade` (against a building's
  outside wall above the shopfronts, or `facade:8-20` for a band of your own), `alley` (at the foot of a wall
  between buildings), `sidewalk` (on a road's pavement) and `roof`. A block with a horizontal facing is turned to
  face away from the wall it is against. Signs, air-conditioners, bins, stalls and aerials need nothing else.
- **Market streets:** a spawn file's `at: "market"` puts things on the roadway of a street that is a market.
  `odds` is the share of streets, and every market file agrees which streets those are, so one file's stalls and
  another's crates fill the same street, both sides, facing a lane down the middle.
- **Buildings in a mod or a datapack.** Schematics can now be shipped as datapack files
  (`data/<namespace>/cityworld/schematics/<family>/<name>.schem`, sidecar beside it), not only dropped in the
  config folder; and a sidecar's new `Look:` line keeps a building to named styles or to one world type.
- **A spawn file's block can leave a property open:** `"block": "mymod:neon_sign[design=*]"` places any of the
  sign's designs, picked afresh each time.

- **Bridges carry the street over.** A bridge's pavements are the world's sidewalk slabs, its rails a palette part
  of their own (`street/bridge_rail`), and its centre line and kerbs come from two pieces found from the deck
  slab's id by name (`<deck>_half_broken_line`, `<deck>_kerb`), as a road kit's are from its surface.
- **Cranes for a look.** Pools `fittings/crane_hook` (what hangs from a quay's derrick and a construction crane:
  one pick a crane), `fittings/crane_line` (the line it hangs by) and `light/warning` (the lamp on a construction
  crane's head and at the tip of a roof's tallest mast). All ship empty and draw what was drawn before.
- **A newer game's schematic in an older game.** A block the game does not have is swapped for the nearest it
  has instead of loading as air (rules in the jar's `cityworld/schematic_standins.json`), signs keep their words,
  and the log says once what was swapped and what was left out. A game that has every block is untouched.
- **The Lamb of God church** replaces `taco_church`: one chunk, turned to its road, in lowrise, municipal and
  suburban districts.
- **Any mod's own vehicles.** A `cityworld:vehicle` file whose `vehicle` is an entity type parks that entity
  (with its `data`, painted from `paints`) wherever CityWorld parks that kind: car parks, kerbs, engine bays.
- **A square from a building kind.** `"type": "cityworld:square"`: an open paved lot beside a road in place of a
  building, which every `market` spawn file dresses as it does a market street.
- **Kinds of shop.** `cityworld:shop_kind`: a file makes some or all of a trade's shops a kind of its own, with
  its name on the sign, its own counter block, wares, stock table and keeper, by look, style and district. A
  street doc is an apothecary; the API and the Compass still see the trade.
- **A schematic stood as your block.** A fit-out file's `wrap` pastes a schematic with every block replaced by
  a block of the pack's, whose block entity is told the block it stands in for (`cityworld_wrapped`): a statue
  as a hologram, by odds and by look.
- **Pools by district.** Any block pool has a copy for a district, read while a chunk there is drawn:
  `look/<look>/district/<district>/<pool>` in a world that names the look, `district/<district>/<pool>` in any
  world. Furniture, fittings, lights and decoration can differ between the towers and the sprawl.
- **Spawn files: things that stand.** A `structure` at a spot that is not a wall's (`market`, `sidewalk`,
  `roof`…) stands on the ground, turned to the spot's heading: a kiosk, a parked truck, a stall with a corner.
  `roof:40` is a roof at least that far above the street; a `sidewalk` spot faces its road. `whole` lays all of
  a row and stack or none of it. `windows` lets a wall file cover glass. `view` asks for open air in front: a
  screen is not hung facing a wall across a gap, and a board stood on a roof turns to a side with a view.

- **A shopping district.** `shopping`: a mid-rise quarter where three buildings in four are stores. CityWorld
  deals none itself; a world type's `cities.districtMix` turns a share of another district into one, and its
  palettes, spawn files and schematics (family `shopping`) dress it.
- **Less open sea.** `cities.oceans.seas` (1 by default: as ever) keeps less of the ordinary seas and lakes of
  CityWorld's own land: the shallows fill in to buildable ground and the deeper water stays.

- **A city of only your own buildings.** `world.schematics` (and the Schematics button on the Customize screen,
  now Off / All / Mine only / Mine, nothing else): `own` leaves CityWorld's bundled schematics out; `only` builds
  none of CityWorld's own buildings either, and fills every district from your schematics.

### Fixed

- **Furniture blocking stairs and doorways** (GitHub issue #11). The stairwell was claimed with the floor's height
  less one while the stairs were drawn with the full height, so for a stairwell measured from the west or north the
  claim sat a cell off and a bookcase could stand at the head of the stairs; and the top floor, which has no flight of
  its own, claimed nothing, so its rooms were drawn over the stairwell. Now the claim uses the drawn height and also
  covers the head of the flight coming up from below. Every door's way through (its cell and one each side, across
  its wall) is kept clear: the lot's doors as they are cut, any other door standing on the floor before the second
  furnishing pass, and the front door is cut before that pass instead of after it. A piece that blocks nobody (no
  collision, under two pixels high, or under two pixels thick against a side: a rug, a stain) may still go there.
  Measured over 25 by 25 chunks of Modern: furniture on a staircase or in its headroom 34 -> 0, floor lamps and plants
  in front of doors 64 -> 26, and to none once every standing door is kept clear: what a door still opens onto is a
  closet's own cupboard (a chest or shelves behind its door, as designed).
- **Overgrowth could not be turned off in an Apocalypse world** (GitHub issue #12: "the moss carpets and vines still
  generate"). The style forced it on after the settings were read; it is now the style's default (on, intensity 3).
  An Apocalypse world made before 7.4 keeps it on, so its overgrown ruins do not stop at the edge of new ground.
- **A bare stretch of road each side of some crossroads in a farm district.** A farm district turns a planned
  roundabout back into a crossroads, and left its four arms marked as part of a ring, which has no centre line
  (since 5.16) and no kerb (a road mod's, since 6.13). In worlds made with 7.4 they are plain streets again.

### Fixed (in 7.4's own additions, before release)

- A pyramid's stairs: the floor above is open over four steps, not three (the fourth was at head height).

- A boulevard's trees: persistent leaves (a tree of five leaves lost them), a trunk of three to five under a
  crown that grows with it, a species by the street, a block nearer the kerb and a block either way along.
- A road kit's kerb lip was left standing in the corner columns where a driveway or a schematic's drive dropped
  the kerb.
- Holding cells: bars across the front only (they did not join round a cell's sides); the police front's bars
  join.
- A fire engine stands a block taller.
- F3 and `/cityinfo` name a shop by its shop kind where one applies.

- A building that thins as it drops (its upper floors standing out over the lower) had its lower walls left bare
  by `facade` spawn files: a wall up to three cells in under the floors above is an outside wall, where nothing
  stands in the eight cells below. The band between two ledges of a wall that goes in and out is as it was. A
  multi-storey car park's top deck is no `roof`.
- With a road kit that has a kerb piece (Macaw's `sidewalk_step`, or a pack's own), no vehicle was ever parked at a
  kerb: the kerb's lip lay in the lane the parking check wants clear. The lip no longer counts.
- API: `CityWorldAPI.drivesOnLeft(level)` answers the side of the road the world's traffic keeps to (the
  `roads.driveOnLeft` setting, Customize's **Drive on**), so a mod that drives the streets or draws a vehicle with
  its steering wheel on one side can agree with the road signs and the parked cars.
- Customize: **People on streets** at Busy or Crowded, and **People indoors** at Many or more, are written in a
  warning colour, and their tip says why: that many villagers can be more than the game keeps up with.
- A surface car park's lamp posts stand on the painted lines between bays, no longer in the aisle. A real vehicle
  is wider than the two-block cars the car park was drawn for: one parked beside a post could not back out past
  it, and nothing wider than two blocks could drive the aisle. (New chunks only.)
- **Multi-storey car parks are laid out again for real vehicles** (worlds made with 7.4; an older world keeps the
  layout its car parks were begun with). The old decks were drawn for the two-by-four block car: bays four deep,
  an aisle two wide, and the only way from a ramp to the aisle through a bay. A real vehicle (Immersive Vehicles,
  Ultimate Car Mod, a mod's own) overhung its bay and could not pass along the aisle. Now each deck has, north to
  south, two ramp lanes three wide, an aisle five wide and one row of four bays five deep. The way up from one
  deck is the outer lane and from the next the inner, so a climb goes up one, across at the end and back up the
  other without crossing the aisle; each ramp leaves four or five flat cells at either end to turn in. Decks are
  four blocks apart (they were five). Every edge has a rail on the very edge of its cell, an iron trapdoor stood
  open, in place of the one-block parapet: the ramps' sides, the wells the ramps come up through, the open sides.
  The ways in at street level are the aisle's end (a road east or west), the foot of the outer ramp (north) and
  the first bay, kept empty (south). The ladder stands on a bay line. A deck holds four vehicles a chunk, not
  eight. Lights under each deck now show (they were covered by the floor laid after them).
- A spawn file's row run `across` a street exactly as wide as its `row` was never placed (the far wall was not
  looked at). A kerb, a planter or a park's low wall no longer counts as a wall for `facade` and `alley`; a
  `stack` on a wall stops where the wall does; a span's far end is never below its band; a bridge takes no
  `sidewalk`, `market` or `facade` spawn. A post (a crane's mast, a pole) no longer counts as a wall. Nor does a wall in the next chunk when that chunk is another district's:
  each district's files dress its own buildings. Nor does the inside of a chimney or
  light well. Spawn files
  dress walls and roofs to the world's own top (they stopped at y 254, and a roof spot at 160 above the street).

## 7.3.1 (2026-11-24)

### Added

- **Customize: "Sea under a city"** (vanilla land; `cities.maxWater`, which was datapack-only). A city may stand
  on a site with some sea under it and fills that part in, so a coastal city takes a bite out of the ocean; the
  dial sets how much, from none to half its ground (default 35%).

## 7.3.0 (2026-11-23)

### Added

- **Palettes by biome** (GitHub issue #9). A datapack can now give the buildings in some biomes their own look: a
  theme file in the new registry `cityworld/palette_theme` names the biomes, and per-part palettes under
  `#cityworld:palette/biome/<theme>/<part>` say what a building there is made of. A building reads its biome
  theme's palette first, then the style's, then the general one. One building is always one theme (a building on
  a biome's edge is never half of each), and streets do not change. On vanilla land a city takes the biome at its
  centre, as a village does. CityWorld ships no themes, so nothing changes without a pack. The biome list takes
  exact ids, biome tags, plain words (`desert` is every biome of any mod with that in its name), patterns and
  `!` exclusions; when two themes name a biome its exact id wins, then the theme's `priority`. F3 shows the theme of
  the chunk you stand in, and `-Dcityworld.diagnostics=true` logs the theme of every installed biome.
- **The Biome Palettes add-on** (`packs/biome-palettes`, its own jar): ten themes — desert, badlands, savanna,
  tropical, swamp, boreal, frozen, coastal, mountain, blossom — for vanilla's biomes and those of biome mods
  (Biomes O' Plenty, Terralith, Regions Unexplored, Dreamwoods and others, by word and tag).
- **Schematics for a biome.** `Biome:` in a schematic's `.yml` limits it to the biomes named, in the same words
  as a theme (`Biome: desert, badlands`); without the line it appears everywhere, as before.

- **Customize: "Terrain from".** A row under Land lists every installed world type with ordinary terrain
  (Default, Amplified, Large Biomes, and a mod's own such as Terrarium Expanded's Earth) and sets
  `world.packPreset` to the one picked; a world type that cannot feed CityWorld's own land switches Land to
  "Vanilla, cities apart". No settings file is needed to put cities on a terrain mod's world any more.
- **Customize: "Highway reach"** beside Highways (`cities.highways.reach`, 1 to 6 cells). Picking Terrarium's
  Earth sets it to 1.

### Changed

- **New worlds place every structure, in the wild.** A world made with 7.3 or later in the Modern, Apocalypse,
  Classic, Destroyed or Sparse style now places every installed structure set, vanilla's and mods', except
  mineshafts, and keeps them all to the wild: villages, mansions and temples between the cities, and no structure
  leaving a gap in a city. Both are settings (`structures.placeAll`, `structures.wildernessOnly`; the Structures
  page and "Structures: only in the wild" in Customize), and the sets left out are a tag
  (`#cityworld:off_by_default`). **Existing worlds are not changed**: a world keeps the behaviour it was made
  with (the world presets and Customize now stamp a new world `"made_with": 73`), because its cities are already
  planned around its structures. The styles that are a terrain of their own keep the short list in
  `#cityworld:allowed`. A pack that ships its own world preset keeps the stamp it was written with: see
  `structures` on the settings page. Strongholds are never moved.
- `/cityexport` writes `structures.wildernessOnly` and `structures.placeAll` as the world resolves them.
- **A re-created world is a new world.** "Re-Create" copies the old world's generator, stamp included, so the copy
  came out as old as the original: no deep oceans or highways from a world made before 7.0, none of 7.3's
  structure defaults from one made before 7.3. The create-world screen now stamps it as made today.

### Fixed

- **Vanilla land: a mall is no longer cut off at the city's edge.** A mall is planned as one block, and one that
  reached past the edge of a city on vanilla land was built only as far as it: half a building, open to the
  weather. A mall and its car park may now stand past the edge, the city's ground carried on under them and
  eased back into the land around, as far as that land lets it (about six chunks on flat ground, less on a slope,
  never over water or a river); a mall that cannot fit that way is not planned there at all.
- **Terrarium Expanded on vanilla land: a spawn on land, and a world that starts** (GitHub issue #9; 1.21.1 and
  1.21.11, with `world.packPreset: "terrarium_expanded:earth"`). Terrarium moves the spawn to block 0, 0 in a world
  type it does not know as its own, which on its Earth is open sea; CityWorld now puts it at the point Terrarium's
  preset names, from the world's creation and after each of Terrarium's moves. Creating the world no longer searches
  that sea for a spawn (eight minutes of map downloads on a first start, measured; three seconds now on 1.21.11).
  When finding the cities for highways takes over half a minute, the log says so once and names the settings that
  shorten it. The Biome Mods page has the measurements.
- **Terrarium Expanded: highways are no longer wrecked.** Terrarium puts its Earth back after the caves are carved,
  clearing whatever stands above its ground and refilling its lakes and rivers. Highways lost their half-step
  slabs (a pitted road), their bridges over the sea, and stood under water wherever a cut had lowered the ground;
  chunks at a city's edge could stand full of water on a hillside. The road is now drawn again after that stage
  and its cut drained, and a city's patch is left uncarved there. A road through a lake or river is a dry cut
  with a stone wall holding the water back, not yet a bridge.
- **Vanilla land: a roundabout on the street a highway leaves by keeps its centre.** The street was paved straight
  through it, leaving the ring round a plain crossroads (since 7.0).
- **Vanilla land: a lava or water lake no longer cuts a highway.** Vanilla's lake could dig into the road's edge
  after the road was drawn; the deck is laid again, and lava level with it beside the road becomes stone.
- **Vanilla land: parks, farms and street trees follow the real biome.** They took their climate from CityWorld's
  own climate map, which vanilla land does not follow: a park could lie under snow in a jungle. On vanilla land
  they now go by the biome their city stands in.
- **Vanilla land: the `/cityworld` dimension follows the same world preset as the overworld.** In a world made
  with Customize on a pack's preset it stood on vanilla's terrain instead.

## 7.2.1 — 2026-11-21

### Fixed

- **A server could hang generating chunks with SporeWithin installed** (GitHub issue #8, 1.21.1 under Chunky). A
  baby zombie CityWorld placed while generating could roll vanilla's chicken jockey, and vanilla finalises that
  chicken as a `JOCKEY` spawn: a second spawn event from inside CityWorld's, which a mod cannot tell from a live one.
  SporeWithin skips world-generation spawns by their reason but not that one, read the live level from the
  generation thread and waited forever for the chunk being generated. Zombies CityWorld places now never make a
  jockey (vanilla's own switch, the one it uses for a strider's rider); they still roll to be babies. Self-test
  `spawn.jockeys` (the old code made 5 jockeys in 4000 zombie villagers; now 0).

## 7.2.0 — 2026-11-18

### Added

- **Train mods in the subway** (GitHub issue #7). Every subway bend is now a **curve** of short rails through a
  rounded tunnel, not one corner rail, and with **Slash Rails** installed each bend is smoothed for you the first time
  it generates, exactly as its Track Smoother would (`subways.smoothBends`, **Smooth bends** in Customize; not while
  Choo Choo is installed, whose locomotives cannot drive on smoothed track). With **Improvement Minecarts** (mod or
  datapack) each platform track gets its **stop**, and it manages carts on whichever track the subway is laid in
  (CityWorld adds its rail pools to that mod's `rails` tag):
  lapis under the rail mid-platform, gold at the end of a line, and a sign with the station's name for the mod to
  announce (`subways.stops`, **Train stops** in Customize). **Railcraft Reborn**'s track is laid where it is installed:
  reinforced track, booster track on the powered lengths, abandoned track in a ruin, buffer stops at dead ends and a
  delayed locking track at each stop (five new pools, `#cityworld:fittings/rail*`). **Choo Choo**'s trains stand at
  some stations, a locomotive and its carriages coupled and facing out (`subways.oddsOfTrain` 1/2,
  `subways.trainCarriages` 2, **Parked trains** in Customize; entity tags `#cityworld:subway/locomotive` and
  `subway/carriage`). Without these mods a world draws exactly what it did, bends aside. Self-test `subway.bend`.
  TRAINS-PLAN.md has the survey and the measurements, including all four mods at once.
- **An electric subway with Railcraft Reborn.** Where Railcraft is installed, a line that is not a ruin is laid all
  in its **electric track**, and each station hall has two **batteries** at the foot of its middle pillars, one
  against each track. The batteries, both tracks and the tunnels to the next stations form one charge network, and
  **the city keeps it charged**: while a station is loaded its batteries are topped up (`subways.stationCharge`, 20 a
  tick each; a running electric locomotive draws about 10). Some stations have an **electric locomotive** waiting,
  shut down and facing out; open it and set it running (under `subways.oddsOfTrain`; with Choo Choo as well, a coin
  picks which kind). On by default (`subways.electric`, **Electric line** in Customize); Apocalypse ruins stay
  unpowered. Five new pools (`#cityworld:fittings/rail_electric`, `rail_electric_booster`,
  `rail_electric_buffer_stop`, `rail_electric_stop`, `rail_battery`) and an entity tag
  (`#cityworld:subway/electric_locomotive`). Self-test `subway.electric`.
- **`cityworld:linked_table`, a loot modifier that brings vanilla's loot (and every mod's additions to it) into
  CityWorld's containers.** It rolls another loot table into a CityWorld container's loot, *as itself*, so the loot
  modifiers mods use to add their items to vanilla's tables run on it. A `minecraft:loot_table` entry or NeoForge's
  `neoforge:add_table` roll the other table raw and never see those additions (and every loot mod in the owner's
  instances adds by loot modifier). Nothing uses it until a datapack does: the **LootLinker** add-on
  (`packs/lootlinker/`, its own release) is a set of these: the vault gets dungeon, mineshaft, stronghold and
  ancient-city loot as it deepens, armouries and bunkers an outpost's and a smith's, mines, sewers and warehouses
  their vanilla cousins, each shop its village trade, homes rarely a village house's. Self-test `loot.linked` (with
  Farmer's Delight: its dungeon additions come through the link, never through `add_table`) and `loot.lootlinker`.
  LOOT.md "Vanilla loot and loot mods: LootLinker". **LootLinker 1.0.0** is out beside this release, one jar for
  every Minecraft version: [get it on CurseForge](https://www.curseforge.com/minecraft/mc-mods/cityworld-lootlinker).

### Fixed

- **No more pauses of ten seconds or so while exploring with Slash Rails installed.** CityWorld smooths each new subway
  bend with Slash Rails, which checks the blocks around every rail of the run. A run that stopped at the edge of the
  loaded world read one block into the next chunk, so the game loaded it on the spot (in a new world it generated
  it), and that chunk's own bends did the same to the next: one bend pulled 48 chunks through the server thread.
  Bends are now smoothed only as far as the loaded world reaches, and wait until their own neighbours are in.
- **Mines no longer cut through the subway.** A mine level's stairs up to the next level were drawn even when the
  subway had taken that level's place, and they cleared a trench across the subway's floor and rails (the owner's
  world: oak stairs at both ends of a one-block cut through both tracks). Stairs now go only to a level that was dug.
- **Railcraft's track looks right on bends smoothed by Slash Rails.** Slash Rails draws a smoothed modded rail with
  the rail's particle texture, which for Railcraft's corner pieces is the curved texture, so the curve was drawn in
  twisted bits. CityWorld now ships Railcraft's six corner models with only their particle texture set to the
  straight one (nothing else changes, and nothing at all without Slash Rails).

- **Lush caves no longer carpet the subway.** In a lush cave region the cave pass laid moss and clay over the
  subway's rails (and could do the same to any man-made floor below the street: tunnels, vaults, mines) and hung
  vines from their ceilings, because it took any air above a solid block for a cave. It now decorates only rock and
  soil. A train parked in such a station stood on clay and could not move.

## 7.1.0 — 2026-11-14

### Added

- **Cobblemon: villages in the wild, and Cobblemon's own structures** (GitHub issue #6). With Cobblemon installed,
  vanilla's villages — which carry Cobblemon's Pokémon Centers and berry farms — and Cobblemon's ten structure sets
  (habitats, ruins, Gimmighoul towers, fishing boats, shipwreck coves) are placed on CityWorld land, kept to the wild.
  Without Cobblemon nothing changes. The mechanism is new and open to packs: the data map
  `data/cityworld/data_maps/worldgen/structure_set/placed_sets.json` places a structure set under a
  `neoforge:conditions` guard (`allow`, `wild`), which a `#cityworld:allowed` tag entry cannot carry. The Structures
  page shows the result as the set's default tick. Self-test `placedSets`.
- **Cobblemon: Pokémon Centers, gyms and Poké Marts in the city.** With Cobblemon installed (all of this on 1.21.1; on 1.20.1 the Centers, gyms and Poké Marts, with a villager
  standing in for the nurse and the gym leader and no district spawns; Cobblemon has a release for 1.21.1 and 1.20.1 only), a
  one-chunk Pokémon Center stands on the streets of the lowrise, midrise and highrise districts
  (`shops.oddsOfPokecenter`, 1 in 55 road-fronting building chunks — one building, never flooded into its neighbours): white walls, a red band, a Poké Ball on the roof,
  the healing machine behind the reception counter with a `cobblemon:nurse`, a bank of PCs, seating, beds upstairs, a
  pasture out the back, chests on `cityworld:chests/pokecenter`. Municipal districts get **gyms**
  (`shops.oddsOfGym`, 1 in 21): a two-storey hall typed by position — fire, water, grass, electric, rock, ice, psychic,
  fighting — the arena in the type's concrete with its gem block at the heart, bleachers, two prize chests
  (`cityworld:chests/gym`) and a **gym leader** waiting behind the arena: a Cobblemon NPC of class
  `cityworld:gym_leader_<type>` with a typed party of three to five at `shops.gymLeaderLevel` (25), who challenges you through the
  dialogue `cityworld:gym_leader` (both are data under `data/cityworld/npcs/` and `dialogues/`, yours to override).
  Street shops deal a new trade, the **Poké Mart** (a PC on the counter, stock on `cityworld:chests/shop_pokemart`),
  and the mall draws a Poké Mart unit among its shops (`cityworld:chests/mall_pokemart`). The gym leader wears
  Cobblemon's trainer model. CityWorld's district spawns are weighted to be about four in ten of a district's spawns,
  and Cobblemon's temple and stronghold reads (it finds them in cobblestone, sandstone and stone bricks — a city's
  walls) weigh nothing on a city's surface. Farm orchards really grow apricorn trees now: Cobblemon's tree feature
  refuses a chunk that is still generating unless the biome is in its own apricorn tags, and rolls its config
  chance even there, so the pooled apricorn orchards had been falling back to oak; CityWorld draws the tree itself
  (trunk, crown and up to eight apricorns, as the mod does). The Center's beds stand head to the wall on every
  facing.
  All three are planned only while `#cityworld:fittings/healing_machine` has a block in it (Cobblemon's; pools
  `fittings/{healing_machine,pc,pasture}`), so a world without Cobblemon never rolls for them and plans as before.
  `/cityfind lot pokecenter` and `/cityfind lot gym` find them (a bare `/cityfind <name>` searches schematic
  buildings only); the Urban Compass also finds a Poké Mart (`shop:pokemart`). Both buildings are announced landmarks.
- **Cobblemon: the city tells Cobblemon's spawner where it is.** Through Cobblemon's spawning-influence API, every
  spawn position on CityWorld land carries **markers** (`cityworld:city`, `cityworld:street`, `cityworld:farm`,
  `cityworld:wild`, `cityworld:underground`, `cityworld:sewer`, `cityworld:subway`, `cityworld:district/<family>`,
  `cityworld:lot/<kind>`, `cityworld:shop/<trade>`) and a city's surface counts as civilization for Cobblemon's
  village-only species. CityWorld ships two spawn pools: Cobblemon's own **urban** species (Meowth, Growlithe,
  Trubbish, Pidove…) on `cityworld:city`, with Cobblemon's weights — until now a CityWorld street read to Cobblemon
  as a jungle or desert temple, because of its building walls, and no urban species ever fired — and CityWorld's own
  district list (Grimer and Koffing in industry, Chansey round the hospitals, Zubat and Rattata in the sewers and
  subways, Gastly and Rotom in the vault, Mareep and Wooloo on the farms, Murkrow on the highrise roofs). A pack adds
  its own with a `markers` condition. Self-test `cobblemon.spawns`, `cobblemon.lots`.
- **Cobblemon: in the data.** Apricorn trees in the orchards (all four climates), Cobblemon's berries in the farm
  crops (the bushes come up fruiting), the PC and pasture as two-high furniture, Cobblemon's six Gimmighoul towers
  with flat ground kept round them (`structure_fit`). Every entry optional: nothing without the mod.

## 7.0.0 — 2026-11-12

### Added

- **Highways between the cities of a vanilla world.** Each city gets a road to the nearest city east and the nearest
  south (up to `reach` cells past empty ones, so a world of sparse cities still has its roads), leaving from the end of one of its own streets, across its open edge, at its own level. That street runs on into
  the highway instead of ending in a kerb, signed with the town's board and the highway's speed limit (with Macaw's
  Roads) where it would have said DEAD END. The city paves that street out to its edge whatever the district would
  have put there (a farm, a house, a stretch left out), so the highway always leaves by a street; the road leaves
  straight along it and only then turns, never across the city's own lots. It climbs in half-block
  steps (the surface's own slab, or cobbled deepslate), so vehicles that cannot climb a whole block (Immersive
  Vehicles and most others) can drive it. With Macaw's Roads it is signed: MOTORWAY as it leaves a city, TUNNEL
  before each portal, STEEP ASCENT and STEEP DESCENT at long climbs. It winds round hills and along valleys, never
  climbing steeper than one in ten. It is cut through higher ground with sloped sides and banked up over dips, and it
  crosses rivers and gorges on bridges with railings and piers and goes under ridges in lit tunnels. Its surface is
  the city's street (the grey of a city road, or Macaw's asphalt). Tunnels are arched like a city road's, with room
  for a truck down the middle. Villages and other surface structures are kept off the road, and what vanilla and
  biome mods grow on it (grass, bushes, springs running onto it, the trees over it) is cleared. Vanilla's ravines pass under a
  highway, not through it. Settings
  `cities.highways` (`enabled`, `width`, `grade`, `fillMax`, `clearance`, `tunnel`, `speedLimit`, `reach`,
  `surface`) and **Highways** in Customize. Without a road mod the deck is cobbled deepslate (`surface`), a block
  with a slab, so its climbs match it; the street's terracotta has no slab and the deepslate steps on it stood out.
  The kerb climbs in whole blocks (a bridge wall on a slab kerb floated half a block above it).
- **Vanilla land: a city too big for its spacing is built as big as fits**, where before it was not built at all (a
  world at the smallest spacing with the biggest sizes had a city in one cell in nine). Worlds made with 7.0 or
  later; Customize's **City size** says "(N fit)" when the size can't fit the spacing.
  From a player's request for Highways & Byways support (GitHub issue #3); CityWorld builds its own, because that
  mod's roads join vanilla structures rather than cities.
- **Immersive Vehicles in the city.** With Immersive Vehicles and its Official Content Pack, real, drivable
  vehicles stand in the city (the Official Content and Official Automobile packs' cars, any paint but police),
  parked with the brake on, a charged battery and an empty tank: a few in the mall car parks (up to one a chunk,
  one chunk in two) and one at a kerb in about every other district, nose along the traffic on its side — few,
  because every one costs the client frames (a car park with every other bay filled ran at 1 fps). The gas
  stations' pump islands have its fuel pumps, full of lava. The vehicles are data (`cityworld:vehicle`), so a
  pack can add its own; settings group `roads.vehicles` (`enabled`, `carParkVehicles`, `oddsOfParkedVehicle`,
  `streetVehicles`, `oddsOfStreetVehicle`, `fuel`). Schematic fit-outs can now carry a block's own data and turn a
  heading kept in it (`heading`) with the building.
- **Car parks of their own.** The modern family's highrise, midrise and lowrise districts now get the odd car park
  in place of a building: a surface car park (the mall's, with its bays, lamp posts and verges, open to every road
  it fronts) and a multi-storey car park of two to four decks — bays either side of an aisle on every deck, slab
  ramps a vehicle can drive between them, pillars, open sides behind a parapet with the entrances cut through at
  street level, a ladder up the stairwell, lamp posts on the roof. Both grow into their neighbours like any
  building, and both hold parked vehicles by the `roads.vehicles` rules (a ruin keeps block wrecks and decays).
  Settings group `roads.carParks` (`enabled`, `oddsOfSurface`, `oddsOfMultiStorey`, `minLevels`, `maxLevels`) and
  **Car parks** in Customize. The mall keeps its own. Both kinds roll at one building pick in sixty-eight (`roads.carParks.oddsOfSurface`/`oddsOfMultiStorey`; the
  owner found one in thirteen, then one in thirty-four, too common). (A preset that names no `carParks` group — every shipped one — took a separate
  group default that still said one in thirteen, so the first cut never reached a world; the self-test now checks every
  group's default against its fields'.)
- **Ultimate Car Mod.** With it installed, its asphalt joins the road pool (`#cityworld:fittings/road`): a world
  that picks it gets its roads in `car:asphalt` with the dashed centre line and zebra crossings as its paint, and
  its road signs as text on its posts (STOP, DEAD END, SPEED LIMIT 50, Welcome to <town> / Thanks for visiting,
  END OF SPEED LIMIT). Its cars park in the car parks and at the kerbs like Immersive Vehicles' do — sport cars,
  SUVs, wooden cars and transporters in every colour, as data in `cityworld:vehicle` (`ucm_*`), each with a full
  battery, a plate and a random tank of bio diesel. The gas stations' pump islands get its gas stations, full of
  bio diesel and free (`cityworld:schematic_fitout`, `ucm_*`); its canola joins the farms' crops and its five
  fluids the industrial tanks. Both mods installed: Ultimate Car Mod's road wins the pick, and Macaw's picture
  signs stand wherever Macaw's has one (STOP, DEAD END, the limits), the text signs carrying only the town's name
  (the owner's call); the vehicle pool mixes both mods' cars. The highway's own signs (MOTORWAY, TUNNEL, STEEP)
  still need Macaw's Roads or an IV sign pack.
- **Parked vehicles have fuel in the tank.** A random `roads.vehicles.fuelMin`–`fuel` millibuckets (0–1000 by
  default) of lava (Immersive Vehicles) or bio diesel (Ultimate Car Mod); `fuel: 0` parks them all dry as before.
- **Spawns at a schematic's door.** A spawn file can name `schematics` (`["Condo"]`) and stand things `at:
  driveway` — on the build's driveway cells and the paving out to the road, facing the road — so a pack can park a
  car outside every condo.
- **Schematics with a way in from the road.** A sidecar's `Driveway:` line (`Driveway: south 16-22`) says where a
  build's own ground — a forecourt, a car park, a drive — meets its edge. The build is turned and sited so a driveway meets one of the district's roads wherever the
  roads allow; the road there surfaces its sidewalk like the road — a slab ramp at the kerb for a drive floored at the
  pavement's height, the sidewalk cut to the road for one at road level — and CityWorld paves from the build's edge
  out to the road. The shipped condo, bank and three gas stations have theirs. (Owner: the gas stations and the bank's
  and condo's little car parks met a raised kerb.)
- **Road signs on Immersive Vehicles' poles, with names.** With the Official Signs pack (or the Official Content
  Pack's signs), stop, dead end, speed limit, motorway, tunnel and steep signs stand on IV poles; a town's boards
  carry its name, and highways get overhead gantries naming the city ahead. Sign packs are data
  (`cityworld:pole_signs`); Macaw's Roads fills in any sign a pack lacks.
- **Places have names.** Every city in a vanilla world, and every district of CityWorld's own land (4x4 platmaps),
  is named — `naming.placeNames`/`placeStarts`/`placeEnds`, and `naming.placeFormat` (`"District {n}"`, `"City {n}"`)
  for the styles that number their places. The name is on the town signs, F3, JourneyMap's district tooltips
  ("Midtown · Highrise district · ...") and `CityWorldAPI.placeName` for other mods.
- **Put anything in the city: spawns.** Datapack registry `cityworld:spawn` places any entity (`/summon` form), parked
  vehicle or block with its data, by lot, district, place, style, land and dimension, indoors or out, with odds and
  counts. CityWorld ships none.
- **Deep oceans on CityWorld's own land.** Now and then the land runs down a shelf into a wide ocean thirty
  blocks deep, with vanilla's ocean biomes (deep, cold, frozen, lukewarm, warm) and what lives in them: ocean
  monuments, ocean ruins, shipwrecks and buried treasure, and the sea structures of mods that ask for ocean biomes
  (Cataclysm's Sunken City, which had nowhere to go on CityWorld land before, and Battle Towers' ocean tower).
  With Alex's Caves (1.20.1), the abyssal chasm opens under the deep water: its ocean trench cuts down from the sea
  bed towards bedrock, with the abyssal ruins at the bottom. It joins `#cityworld:cave_pool`, and only ever claims a
  column under a 7.0 deep ocean (never under land, and never in an older world's seas).
  Alex's caves on CityWorld land also open as wide as they do in vanilla: each one is sized by how far its biome
  runs at a height that can be below the world's floor, where CityWorld answered no cave at all — the chasm came out
  as a ring of separate round holes, and the magnetic, primordial, toxic, forlorn and candy caves smaller than meant.
  About 6% of the land at the default, oceans 1–5 km across; cities keep off them. The ruined Nether twin has a lava
  sea in the same place. Oil rigs stand in them, far apart (`rigs`). Modern, Apocalypse, Classic and Sparse. Settings
  `cities.oceans` (`enabled`, `size`, `rarity`, `depth`, `shelf`, `rigs`), and **Oceans** / **Ocean share** in Customize. **A world made before 7.0 never has
  them**: the world presets and Customize now stamp a new world `"made_with": 7`, and a world without that stamp
  keeps the land it always had (highways too). The Structures page shows the ocean structures as on when oceans are, and switching one off
  there still wins.

### Changed

- The three gas stations (`gas_stop`, `G45station`; `polar_gas` already was) and the bank sit one block lower (their
  sidecars' `GroundLevelY`), their aprons level with the road; the owner's 1.20.1 look had them a block proud.
- The multi-storey car park's ramps start three cells off the wall instead of one (room to turn a car onto them),
  and the north entrance is cut before the ramp's foot.
- The diner schematic (`dinner`) is cropped from 17×17 to 16×16 — its outermost ring was a border of grass — so it
  fits one chunk instead of claiming four.
- A district's car park (surface or multi-storey) is only ever picked for a chunk that fronts a road; two of the
  owner's sat a chunk in from the street with no way to drive in. A multi-storey chunk joined to its neighbours cuts
  no entrance on a side with no road.
- The hotel's two lobby fountains spilled across the floor when placed (their falling water landed on the pool):
  each is now a still sunken pool round a lit quartz spire.
- The bank's car park opens straight onto the road beside what was a cyan patch (now the black of the rest): the
  edge slabs there are gone and its sidecar's `Driveway` is that opening alone, so the kerb drops flat instead of ramping.
- **Midwich (the school) actually appears.** Three things kept it out: it rolled after five likelier 2×2 builds
  that could take a chunk of the one road-free 4×4 site in a platmap (schematics now roll biggest first); the
  subway station claimed its chunk before any schematic (schematics now go first); and every planning pass drew its
  first number from an identically seeded stream, so the head of the schematic list came up on exactly the
  platmaps where Municipal's hospital campus had come up too and taken the centre (schematics roll on their own
  salted stream). It also lives in Midrise now, where three centre blocks in four are flat (Lowrise: one in five),
  at one in ten per district, and ships as the owner's fixed `.schem` (the old file's water fell down its tower).
  Measured on one seed over 40×40 platmaps: 3 → 5 schools at one in seventeen, so about 8 at one in ten.
- A car park's mouth is cleared to the road: the kerb drop walked only the straight three-cell sidewalk, so a
  bend's rounded corner (one cell further in) and the sidewalk's corner square stood in the opening as a stepped
  kerb with a one-block strip of road behind it. The sidewalk strip in the opening now goes whatever stands on it
  (a lamp post too), a bend's rounded corner with it, and an opening that reaches the sidewalk's end takes the
  corner square beside it.
- The hotel and the graveyard are the owner's reworked schematics (Sponge `.schem`): the hotel's lobby pools and the
  graveyard's water no longer flow out when placed.
- The multi-storey car park's stairwell (a wall column and ladder on the east edge) stood in the middle of the east
  entrance; it is at the south strip's end now.
- On 1.20.1 and 1.21.1 a Sponge version-2 `.schem` (WorldEdit's default) loaded as 0×0×0 — the reader asked for the
  version-3 `Schematic` wrapper and those lines' NBT API answers an empty compound for a missing key. Self-test
  `schematics.loaded` fails on any bundled schematic without a size.
- `-Dcityworld.probe=survey:schematics[:platmaps]`: a census of every schematic the plan places, by district and
  name, with how many platmaps each district planned and how many have a flat centre block.

### Fixed

- Road signs (the road mod's and Immersive Vehicles' poles) stand on a smooth stone base set into the pavement like
  the lamp posts, instead of the post replacing a slab or plant there.
- Vanilla land: the end-of-lot loot pass (every untouched container gets the lot's table) asked for each container
  at the cell above it by the city's lift, so it filled nothing there; it works in the lot's own frame now.
- JourneyMap: on vanilla land the city-plan overlay threw an error for every platmap outside a city (no plan to
  draw), hundreds of lines a session; those are skipped.
- Immersive Vehicles: pole signs lost their two lowest segments and gas stops their pumps wherever they stood on
  natural ground whose biome has a signature block (Biomes O' Plenty's old growth woodland, coarse dirt): the
  biome-ground pass swept "anything that does not block motion" as vegetation, and IV's blocks block none. It
  sweeps plants only now (replaceable blocks, flowers, saplings, crops, other plant blocks; never a block entity).
- Immersive Vehicles: driving a parked car away could freeze the game (the client's render thread loops for ever
  while the server drives the car on into the nearest building). IV up to 24.0.0 divides by zero when it blends a
  vehicle's orientation from a yaw of exactly 180 degrees, and a quarter of CityWorld's parked cars faced exactly
  that (car-park bays and kerbs face the cardinal directions). Parked vehicles now keep half a degree off 180.
  (Fixed upstream in IV after 24.0.0; worlds already generated keep their cars, so update IV when a newer build
  ships, or do not drive the ones facing exactly north/south in IV's terms.)
- WoodDye: the city no longer builds with WoodDye's legacy 2.0 fireproof planks, doors and trapdoors (WoodDye 3 marks
  fireproofing on the position instead and converts those blocks on chunk load, which it logged for every new
  chunk). The five pools that draw on vanilla's wood tags remove them.

### Removed

- The `IMC_eaglman13_home_entry` house schematic (the wrong size for its lot, and not the pack's style).
- The `Randallsentry` house schematic (an old, oversized house that looked out of place in a modern city).

## 6.14.0

### Added

- **Weighted block substitutes.** A `cityworld:substitute` entry's `with` may now be a list of
  `{"block": …, "weight": …}`, and each block CityWorld places takes one of them — so a pack can turn plain stone
  bricks into a blend of three Chipped variants rather than swap one block for one. The pick is fixed by the
  block's position: the same seed builds the same mix. From GitHub issue #5.
- **Substitute shorthand.** An entry with no `realms` may be written as just the block id
  (`"minecraft:iron_block": "minecraft:smooth_stone"`) or just the weighted list — the shapes people tried first.
  The `{ "with": … }` object still works and is still needed for `realms`.
- **Per-part palettes.** A block tag for each part of a building or street — `cityworld:palette/building/wall`,
  `…/building/roof`, `…/house/wall`, `…/house/roof`, `…/street/surface` and 23 more — so a pack can say which
  blocks office walls, house roofs or the roads are made of, and nothing else. All ship empty and an empty one
  changes nothing; a filled one picks on its own dice, so the rest of each building is exactly what the seed made.
  `cityworld:palette/<style>/<part>` applies to one style only (e.g. `palette/apocalypse/building/wall`) and wins
  there. From GitHub issue #5.

## 6.13.1

### Fixed

- **`/cityexport` wrote a pack a Modern or Apocalypse world never read.** It always wrote the `cityworld:default`
  settings entry, but the CityWorld (Modern) world type and the `/cityworld` dimension read `cityworld:modern`,
  and Apocalypse reads `cityworld:apocalypse`. It now writes the entry the world reads (a Customize-made world:
  the one its style's world type reads) and says which `level-type` the pack is for.
- **`/cityexport` lost settings.** The `caves`, `subways`, `structures`, `cities` and `roads` groups and seven
  `world` settings (the biome-mod ones and `wildDecoration`) were never written, so an exported world lost its
  rivers, structure choices, vanilla land and road settings. Every group is written now.
- **The settings example was written once and never updated**, with a hand-kept reference that had fallen out of
  date. `config/cityworld/settings-example/` is now rewritten when CityWorld updates and holds the three shipped
  entries — `modern.json`, `apocalypse.json`, `default.json` — in full, with a README pointing at the wiki.

## 6.13.0

### Added

- **Macaw's Paths and Pavings.** Park walkways take a paving from `#cityworld:fittings/path` (one per park: the
  flagstone, running bond, crystal floor, windmill weave and six paving patterns of each stone, 120 blocks), and
  country tracks — the strip between fields, the farmyard's path to the well — take `#cityworld:fittings/track`
  (its gravel, dirt, podzol and sand path blocks). Both pools are empty without the mod and the grass path is drawn
  as before.
- **Macaw's Roads and Streets.** One surface pick per world from `#cityworld:fittings/road` dresses every city
  street: asphalt with the mod's dashed centre line, a manhole on one stretch in three, zebra crossings on every
  junction arm, kerbs along each pavement edge, and signs on the mod's rods, each on the driver's side of the
  traffic it is for — STOP at a T, DEAD END, a pair of speed limits back to back where a road crosses from town
  (50) to country (30) and repeats in the slower zone, and the town's name board where a road leaves for the wild.
  The pieces are found from the surface's id by name, so a pack can point the tag at another road mod's surface
  and get whatever that mod names the same way.
- **Macaw's Bridges.** Skybridges in a ruined city: survivors' ways between the upper floors of two neighbouring
  towers of different buildings, a doorway cut into each wall — a two-wide solid deck (`#cityworld:fittings/
  skybridge`: iron, glass, stone brick, deepslate, blackstone, prismarine) or, as often, a one-wide rope bridge —
  and now and then a rope bridge across a street, never more than one per district. Apocalypse has them by
  default, a working city does not. Rope bridges in the wild, from a ridge crest across a valley at least eight
  deep to where the far side comes back up to the deck, up to 48 blocks long through as many chunks as it takes:
  at most one in a region 32 chunks square, half the regions (`#cityworld:fittings/rope_bridge`, one per wood).
- New settings group `roads`: `driveOnLeft` (UK/US, Customize "Drive on"), `speedLimitUrban` (50),
  `speedLimitRural` (30), `oddsOfSpeedRepeat` (1 in 8), `skybridges`, `oddsOfSkybridge` (1 in 3),
  `skybridgeMinFloors` (6), `oddsOfStreetRope` (1 in 3), `wildBridges`, `wildBridgeDepth` (8), `wildBridgeSpan`
  (48), `wildBridgeRegion` (32), `oddsOfWildBridge` (1 in 2); Customize toggles "Skybridges" and "Wild rope
  bridges". Nothing is drawn without the mods.
- `Material.withProperty(name, value)` sets a mod block's own state by name (a bridge's `connection`, a kerb's
  `shape`); pool pieces with such states are placed through `setBlockState`.

## 6.12.0

### Changed

- **`CityWorldAPI.lotAt` is cheap again.** Its `subway` flag now means "this lot is a subway station"; whether a
  line runs under the chunk is `subwayAt`'s answer, because a line depends on the stations up to six platmaps away
  and finding them planned every one of those platmaps — and forecast their structures, village jigsaws included —
  for a plain "what lot is here". A mod probing a 640-block radius stalled a server for 55 seconds (ZARP). Both
  calls are documented as safe off the server thread.

### Added

- **One planning pool.** `/cityfind`, the find API, the map overlay, hover lookups and `lotAtAsync` all plan on one
  bounded, lowest-priority daemon pool (`Support/Planners`) instead of five pools and a raw thread per command.
- **Hover lookups are bounded**: a map hover further than 96 chunks from the player is dropped, and one is in
  flight per player at a time.
- **The API says what it costs, and tells on a slow caller.** The find family is documented as blocking (call it
  off the server thread, except at world creation); `findVaultEntrances` and `nearestCity` take a budget; a plan made
  on the server thread through the API that takes over 100 ms is logged once per calling class, naming it.
- **Non-blocking plan queries** for mods that ask often on the server thread: `CityWorldAPI.lotAtIfPlanned`
  (the lot if its platmap is already planned, else empty — never plans, never waits), `lotAtAsync` (plans on a
  low-priority daemon thread and completes there), `subwayAtIfPlanned`, and underneath them
  `CityWorldGenerator.peekPlatMap` / `planPlatMapAsync`. A spawn rule that called `lotAt` four times per zombie was
  planning cold platmaps on the server thread after every restart (plans are not saved).

### Fixed

- **Memory and duplicate work in the plan caches.** The structure-reservation memo keeps a byte per chunk in
  100-byte blocks instead of a boxed entry per chunk (a wide `/cityfind` had grown it to ~1.4 M entries / 120 MB);
  vanilla land's river-chunk memo the same, and it is never wiped wholesale; the river terrain tiles evict far
  tiles instead of clearing (a clear made every thread rebuild at once, sometimes on the server thread via
  `getBaseHeight`); the structure forecast and the wilderness dry plan are built once per origin however many
  threads race (two used to assemble the same jigsaw); the subway memoises its station search and each chunk's
  piece per world (the first ask of a cold cross is unchanged at ~3 s on the dev seed, the next platmap's 0.75 s
  instead of another 3). The F3 readout and `/cityfind street` suggestions no longer plan on the render or server
  thread; a schematic that fails to load is parsed once, not on every findables list.
- **Loot fits the container it lands in.** A furniture mod's drawer or cabinet (6–9 slots) was filled from tables
  sized for a 27-slot chest with vanilla's fill, which logged "Tried to over-fill a container" for each one (151 in
  one ZARP session) and dropped the rest. The fill is now sized to the container — same roll, same scatter, same-item
  stacks merged first — and the overflow is counted (`overfilled` in the self-test's loot summary), not logged.
- **`getBaseHeight` answers from the shaper's height** instead of building a 384-block column to scan back down;
  the river-chunk cache evicts far chunks instead of clearing. Vanilla asks this on the server thread for `/locate`,
  explorer maps and dolphins. The self-test proves the answer still matches the column, both heightmap kinds.

## 6.11.0

### Fixed

- **Biome mods on CityWorld's land, on 1.21.1 and 1.20.1.** The TerraBlender bridge (Biomes O' Plenty, Nyctophobia,
  VanillaBackport, Regions Unexplored, Oh The Biomes We've Gone…) was silently off on those two lines from the day
  they shipped: it needed the frozen biome registry, and on 1.21.1/1.20.1 the biome source's codec hands a wrapper
  that is not one. The server's registry is the fallback. Measured on 1.21.1 with Nyctophobia + VanillaBackport:
  0 modded biome columns of 140,625 sampled → Nyctophobia 2.8%, and 1,229 pale oak logs where there were none.
  1.21.11 and 26.x were never affected.
- **TerraBlender's `deferred_placeholder` is never a biome to place.** A region's "vanilla's biome goes here" marker;
  it took 15.5% of the columns the moment the bridge worked on 1.21.1.
- **A backport's vanilla-named biome counts as a mod's.** "Modded" meant "not `minecraft:`", so VanillaBackport's
  `minecraft:pale_garden` could never stand on CityWorld land. A biome is now foreign when vanilla itself does not
  define it, whatever its namespace.

### Added

- **Datapack biome mods — Terralith, Dreamwoods' Grand Terrain — reach both lands.** They rewrite the
  `minecraft:normal` world preset and write their biomes inline in it, nowhere else, so CityWorld never saw them.
  `world.packPreset` (default `minecraft:normal`) names the preset CityWorld reads the pack's overworld from:
  **vanilla land** takes its terrain noise and biome source from it, and **CityWorld's land** offers the foreign
  biomes it declares through `moddedBiomeShare`, exactly as TerraBlender's. Measured with Dreamwoods + Grand
  Terrain on 1.21.1: 0 → 18.9% of vanilla-land columns and 0 → 39.8% of CityWorld-land columns, trees included.
- **A mod's biome comes in patches, not slivers.** It is decided per cell (`world.moddedBiomeGrain`, 64 blocks, at
  a warped centre so edges are not a grid) instead of per column, where a narrow climate box won for a few blocks
  at its edges. Measured over 4 km on 1.21.1: patches of two chunks or less fell from 38% to 4% (Dreamwoods) and
  36% to 4% (Nyctophobia), median patch 4 → 28 chunks, total coverage unchanged. `1` restores the old look.
- **A river freezes by the biome on its banks**, not by CityWorld's temperature number: a snowy Dreamwoods grove
  had an open river through it.
- **A quay on frozen water freezes.** The rustic and natural quay kinds left their own top-layer freeze to vanilla's
  decoration, which never runs on a structure lot: open squares of water beside a frozen ocean.
- **1.21.1 and 1.20.1: the Customize Style button no longer ping-pongs.** After one style change the reopened
  screen's button sat on the first entry whatever it showed — one click swallowed, then Apocalypse ↔ Classic
  forever. Those two lines' button builder wants its values before its initial value.
- **Lithostitched mods (Regions Unexplored) on vanilla land.** Lithostitched patches surface rules and wraps the biome
  source of every vanilla noise generator at server start and skipped CityWorld's; vanilla land's generator now goes
  through the same two passes. Measured with Regions Unexplored on 1.21.1: 0 → 14.5% of vanilla-land columns. Its
  biomes are density layouts, not climate points, so CityWorld's own land cannot offer them.
- **Structures only in the wild.** `structures.wildernessOnly` (Customize: "Structures: only in the wild") keeps
  every placed structure set out of any platmap the city plans to build (judged by a dry plan without structure
  reservations, so the planner and vanilla's placement agree and nothing reserves a hole for a structure that is
  then removed; strongholds are never touched); set by set, a datapack tags `#cityworld:wilderness_only` (structure sets). Arboria's
  lake sets ship in it: its ponds are structures, and each one cut a city in two.

## 6.10.0

### Added

- **Everyday loot that fits the world.** Modern and Apocalypse worlds have their own tables for a building's closets
  and storage, nightstands and kitchen stores: an office drawer holds paper, books, candles and a clock; a ruin's holds
  scrap, string, bone, arrows and spoiled food. Classic and the other styles keep the original CityWorld's tables.
  About one such container in thirteen also holds a find (an emerald, iron, a diamond, an enchanted book): the chance
  is the new setting `treasures.oddsOfFinds` ("Finds in drawers" in Customize), `0` for none. The vault's mess hall
  is stocked from before the fall, whatever the world. Every table still ends in its `_extra` hook, so a pack that
  fills `chests/building_extra` reaches every style. The wiki's new [Loot Tables](https://github.com/Sablednah/CityWorld-ReForged/wiki/Loot-Tables)
  page explains how, and lists every table.
- **Cash machines**, when a mod supplies one (Modernlife's ATM is listed in `#cityworld:fittings/atm`): on a pedestal
  against an inside wall of a city hall or courthouse, a shop, or a mall, screen to the room, at the odds
  `shops.oddsOfAtmInCivic` / `InShops` / `InMalls` (1 in 3, 1 in 8, 1 in 5). None without such a mod.
- **A town square another mod can build on.** `CityWorldAPI.reservePlaza` reserves a site whose core is a paved
  square (paving in a pattern, a kerb, street lamps, benches, planters) instead of bare ground, with a one-chunk
  ring the city's roads run through up to the kerb. On **1.20.1 only**, with Modernlife installed, a new world's
  spawn sits on such a square two chunks out (`shops.bankPlazaRadius`, 80 blocks), so the bank Modernlife builds
  beside a new player lands on the square instead of over a shop and its contents.

### Fixed

- `/cityexport` never wrote the malls on/off choice; it does now.

## 6.9.0

### Changed

- **The same seed builds the same city, every time.** Two worlds made from one seed could come out with different
  houses: another roof, another wall, other furniture, other overgrowth and mine dressing. A chunk decorated from one
  run of random numbers, and many steps roll only for a cell they find free (a lamp on a clear floor, a slab on solid
  ground); a neighbouring chunk's decoration, which lands before or after depending on timing, could fill one such
  cell, and every choice after it rolled differently. Each part of a chunk's decoration (a room's furniture, a roof, a
  mine level, each column of overgrowth and lush caves) now rolls on its own numbers from the seed, so a cell taken
  by a neighbour changes only that cell. Measured on two runs of the same seed and area: CityWorld blocks differing
  1,964 before, 97 after (single cells two things want at once, vanilla's own limit). Found by the LegendQuest: ZARP
  modpack. **New chunks of an existing world will differ in detail from what 6.8 would have built there** (house
  materials, furniture, overgrowth); street plans and city layout are unchanged.
- Custom schematics in `config/cityworld/schematics` are read in name order, so two machines take them in the same
  order.

## 6.8.2

### Fixed

- **The End generated nothing with C2ME.** C2ME compiles vanilla's terrain functions to speed them up; CityWorld's End
  reads vanilla's island heights through those functions and put a cache of its own into them, which C2ME's compiled
  code could not take (`ClassCastException ... IFastCacheLike`), so no End chunk got past its biomes. CityWorld now
  asks C2ME for the vanilla functions it keeps behind its compiled ones. Reproduced and confirmed fixed on 1.21.1 with
  C2ME 0.4.0-alpha.0.123; every line's self-test passes with its C2ME installed (26.3 was not affected). C2ME
  generated CityWorld's land about two and a half times faster in our test (a 30x30-chunk block on 26.2: 71-76 s
  without, 24-32 s with), with no change to what is built.
- **One furniture block could leave the rest of its chunk without loot.** Refurbished Furniture's cutting board
  throws when given food during generation; that stopped the loot pass for every container after it in the chunk.
  Each container is now filled on its own.

## 6.8.1

### Fixed

- **The city before the fall had the ruin's lights out.** A twin world (the `/cityworld` city) plans the same city as
  the world it mirrors, street for street, and took all of that world's settings with it, so an Apocalypse world's
  "working lights off" darkened the pristine city too. A twin that names a settings entry of its own now takes from it
  what describes the world's state rather than its layout: working lights, overgrowth and the spawners' mobs. The same
  goes for the Nether and the End: they follow the overworld unless their generator in the world preset names a
  `settings` entry of its own (e.g. an End with its lights on in an Apocalypse world).

## 6.8.0

### Added

- **Animals in the wild on CityWorld's land.** Vanilla gives every chunk its biome's herds as the land is made;
  CityWorld's own land never did, so its wild had almost no animals (and none from biome mods, like a deer mod's).
  Wild chunks now get vanilla's herds by biome, on by default (`spawns.wildAnimals`, "Wild animals" in Customize).
- **Animals in cities**, off by default (`spawns.cityAnimals`, "Animals in cities"): the same herds in a city's open
  ground, never on a roof. Vanilla's animals need grass, so in practice they come to parks and gardens.

Both follow the Animals odds (Never turns them off), the overworld only. Vanilla land keeps its own animals under the
same two switches.

### Fixed

- **The End froze with Forgified Fabric API** (and a mod adding End biomes through it), heading for the outer islands.
  Fabric's End-biome picker needs a seed it attaches to vanilla's samplers; CityWorld's End built its own sampler
  without one, so the first outer-island biome threw ("MultiNoiseSampler doesn't have a seed set"). The seed is now
  carried over. Reproduced and confirmed fixed on 1.21.1 with Forgified Fabric API 0.116.15+2.3.6.

## 6.7.0

### Added

- **Presets on the Customize screen.** A Presets button saves everything the screen holds (style, Nether and End,
  every setting, and the structure choices) under a name, and loads or deletes saved presets. Each one is a JSON file
  in `config/cityworld/presets/`, so a preset can be copied to another install, or into a pack. A modpack that locks
  the style keeps its style when a preset loads.
- **All on / All off on the Structures page,** for an install whose mods add dozens of structure sets.

### Changed

- **Apocalypse starts with airborne structures and working lights off** (a player's suggestion: a ruin has no power
  and nobody flying). Both are defaults only, not locked: switch either back on in Customize. The vault keeps its own
  power as before.

### Fixed

- **Changing the style in Customize now gives what that world type gives.** It used to reset to CityWorld's built-in
  defaults, so switching to Apocalypse there turned schematics off and dropped the 40-floor cap and the Apocalypse
  mobs that picking the Apocalypse world type has. It now loads the style's own world preset settings (or a pack's
  replacement for them), keeping your structure choices and land.
- **Trees on bridges no longer float half a block above the deck.** A small reclaim tree growing on a slab road
  (a bridge deck) now has its trunk in the slab's place, one log longer, instead of standing on top of it.
- **Nothing carries over into the next world opened in the same game.** Found by an audit after a pack hit this
  class of bug:
  - Bunker blocks were chosen once per game session, by whichever bunker was generated first, then used in every
    world opened afterwards, whatever its style. Each world now chooses its own, from its seed.
  - The subway's route memo was shared by every world opened; each world now has its own.
  - The map's city-plan setting (on/off, how much it keeps) now resets on logout, as intended, and when the server
    stops; JourneyMap sends it again in the next world.

## 6.6.0

### Added

- **Find-anything API, for a city compass.** `CityWorldAPI.findables(level)` lists what can be searched for in a
  world, each with an id and a title: the nearest city, kinds of place (hospital, mall, museum, subway station, radio
  tower, zoo, vault entrance, ...), shops by trade, districts, and every schematic building by its title.
  `CityWorldAPI.find(level, from, id, maxBlocks, limit, budgetMillis)` finds the nearest of one;
  `findLots(level, from, Predicate<LotInfo>, ...)` searches by anything a lot's `LotInfo` says; `nearestCity` gives
  the middle of the nearest city. All of it reads the plan, so nothing is generated. This is what the CityWorld
  Compass companion mod builds on.
- Searches by kind plan a whole ring of the city at once on a few threads, about three times faster for something
  rare and far away.

### Fixed

- **Deep vault floors had empty footlockers, desks and lockers.** Since vaults went four to eight levels deep in 6.2.0,
  containers below level 3 named a loot table that does not exist (Lootr says so in chat). Now the loot gets better
  evenly down the whole vault: its levels split into the entry tables and the three deeper tiers, so an eight-level
  vault runs entry, entry, 1, 1, 2, 2, 3, 3, and the bottom floor always has the best.
- On Minecraft 26.2 and 26.3, NeoForge no longer stops at a "Warning while loading mods" screen over CityWorld's old
  `logoFile` setting.

## 6.5.0

### Added

- **Schematic fit-outs.** A datapack can swap blocks in a schematic building and hang item frames in it, without
  shipping a new schematic: `cityworld:schematic_fitout`, one file per building, with block states in `/setblock`
  syntax and frame items in `/give` syntax, each line optionally needing a mod. The changes turn with the building
  and work in the ruined twin; frames go up only where decay left the wall standing. Format in PALETTES.md.

### Fixed

- The TerraBlender End-biome lookup no longer logs a stack trace when TerraBlender has no End API (1.20.1 only
  ever hit it; 6.4.1 fixed it there).

## 6.4.1

Minecraft 1.20.1 only; the other lines stay on 6.4.0.

### Fixed

- **No more TerraBlender noise in the log.** With TerraBlender installed (Biomes O' Plenty), every world load logged
  CityWorld failing to find TerraBlender's End biome registry, with a stack trace each time — 840 lines in one log.
  TerraBlender for 1.20.1 has no End biomes, so there is nothing to read and nothing was wrong; CityWorld now says
  nothing.

## 6.4.0

### Added

- **Zoos are data.** Which animals live in CityWorld's zoos, and the habitat each pen gets, now come from two
  datapack registries — `cityworld:zoo/animal` (the mob, its sign name, weight, how many, a baby chance, a pen size
  — `small`, `large` for the big multi-chunk pens, `tall` with a four-high fence — its habitat, an optional
  `requires_mod`) and `cityworld:zoo/habitat` (ground and scatter, a pool, plants, trees with a hive, rocks to
  climb, the fence and gate). A pack or a zoo mod adds any mob, vanilla or modded; an entry whose mod or mob is not
  installed is skipped quietly; `"weight": 0` takes one of CityWorld's out. CityWorld's ten residents ship as data,
  so default zoos hold the same animals (a given zoo may hold a different one than before). Formats in
  PALETTES.md.

### Changed

- Zoo pens keep their habitat's ground in cold and sandy biomes (a bamboo pen in an ice-spikes biome was snow), zoo
  animals no longer despawn, and in a decayed world the pens are broken open.

### Fixed

- **Creating a world could hang at "Preparing spawn area"** (since 6.0.0, now and then). A worker waiting for
  another's river plan picked up a neighbouring chunk meanwhile, and that chunk needed the plan the worker was
  itself building, so it waited on itself. Waiting threads now just wait.

## 6.3.0

### Added

- **Radio towers have a hut you can walk into.** The hut on the platform is now a hollow room — three high, windows
  in three walls, a door beside the ladder, a lantern overhead, the antennas standing on its roof — with the
  operator's chair at a table (from the furniture pools, so a furniture mod's own stand there; a stair and a
  fence-post table without one) and a chest of spares in the corner. The chest has its own loot table,
  `cityworld:chests/radio_tower` — copper ingots, redstone, repeaters, comparators, redstone torches, levers,
  observers and the like — with the usual `radio_tower_extra` hook, and it is the only container on that table:
  one per tower, even in a decayed world, so a pack can hang a guaranteed find on it.

### Fixed

- **Hospital medicine chests keep their medicine, and Lootr no longer spills it on the floor.** The chest carried a
  loot table and its Potions of Healing and "Bandage" paper at once. Minecraft saves no items for a chest whose
  table has not been rolled, so the medicine was lost at the first save; and Lootr, which swaps every chest with a
  table for its own, dropped the potions and paper around the chest. The chest is now filled when it generates,
  medicine and hospital loot together, with no table. Only new chunks.

## 6.2.0

### Changed

- **Vaults are four to eight levels deep** (rolled per vault; fewer where the world's floor is near, as in the ruined
  Nether), and **get worse faster**: two more wear points in ten worn per level, from none on the entry level to all
  of them from the sixth; spawners in no room on the entry level, then 15% more of the rooms per level, every room on
  the eighth. Floors below the third roll the third floor's loot.
- **Vault lights fade floor by floor.** The entry level is lit at full power; below it the sea lanterns and corridor
  lanterns give way to dim lit oxidized copper bulbs (a faint glow, gone before it reaches the floor, so spawners
  work under them), and then to dead ones (unpowered redstone lamps, smashed fittings, bare chains). The sixth level
  has no full-power light left and is mostly dark; on the eighth over nine lights in ten are out. A room with a
  spawner never keeps a full-power light, and a hydroponics bay keeps its crops only while its grow lights do.

### Fixed

- **"Working lights" off now puts out every light CityWorld draws.** It only ever reached the streetlights, road
  tunnel lights and crane tips (upstream's 1.14 behaviour); every interior lantern, pool light, mod light and
  schematic lamp went on burning. Now, in a world with it off, glowstone, sea lanterns and froglights become
  unpowered redstone lamps, lanterns become the chain they hung from, torches burnt-out redstone torches, end rods
  lightning rods and jack o'lanterns carved pumpkins; anything with a `lit` state (candles, campfires, copper bulbs,
  most of Macaw's Lights) is placed unlit. Natural light (lava, glow lichen, amethyst) and decay fires are untouched.
  FLOODED, SAND DUNES and SNOW DUNES ship with it off, so their new chunks are now dark.
  The APOCALYPSE vault keeps its lights either way: it has its own power, and still darkens floor by floor.
- A pack can say what any block becomes with a new block data map, `cityworld:unlit` (`with`, `properties`).

## 6.1.1

Minecraft 26.3 only; the other lines stay on 6.1.0.

### Changed

- **Built on NeoForge 26.3.0.58-beta** (the current build; 6.1.0 was built on .33). Nothing in CityWorld changed:
  the 6.1.0 jar loads on .58 too, since the 26.3 jar accepts any NeoForge from 26.3.0.20 on, but this one is
  compiled and self-tested against .58 itself.

## 6.1.0

### Changed

- **Warm mountains are no longer snow-capped.** The Modern biome matrix gave every warm highland the windswept
  hills and forest, which Minecraft snows above about y 120, so a jungle or savanna climbed straight into snowy
  spruce with no transition (a player's report). Following vanilla's own tables, the windswept hills and forest
  now belong to the cold and temperate climates only; a warm mountain carries windswept savanna, forest and
  sparse jungle up to stony peaks, a hot one eroded badlands, windswept savanna and jungle. Measured on the
  reported seed over 8 km square: snow-to-hot borders fell from 1,207 to 126, biome sizes unchanged. Only new
  chunks are affected; on an existing world the highlands of unexplored warm mountains change biome.

## 6.0.0

All six Minecraft lines. **Cities in a vanilla world, and rivers through them**: 5.19 brought vanilla land, cities
like villages in an ordinary Minecraft world; 6.0 gives CityWorld's own land rivers from the mountains to the sea,
and a waterside to both — quays, harbours, beaches, jetties, chosen by the district the water runs through.

### Compatibility

- **Vanilla-land worlds made on 5.19 lay out new chunks differently** (shoreline quays, crossroads by the river, malls
  away from it): where old land meets new there can be seams. Start those worlds fresh for the best result.
- **CityWorld-land worlds made before 6.0 are unchanged**: rivers are off for any world saved without them.

### Added

- **Rivers on CityWorld's own land** (Modern, Classic, Apocalypse, Destroyed and Sparse; Customize → Land →
  **Rivers**; on for new worlds of those presets, off for worlds made before). Springs on the high ground run down
  the mountains in gullies and five-block waterfalls, then across the plain and through its lakes to the sea,
  widening as they go and joining as they meet. Roads bridge them; buildings keep off them; the water is river
  biome. Where a river meets the sea its channel is dredged out across the sea floor.
- **Something behind the waterfalls**, now and then: a hollow behind each fall, and in one in four of those,
  crystals or ore that has no business being there. Very rarely, a chest of buried treasure and a note.
- **Quays and harbours.** Where a river runs through a city, most of its banks become stone quays at street level —
  a quay wall down to the riverbed along the water's real edge, a parapet, and promenades with lanterns, moorings
  with jetties on pilings, or loading quays with a timber derrick and cargo; the rest keep their natural bank.
  Where a city meets the sea, the same quays follow the shore as a harbour, with longer jetties and now and then a
  lighthouse — or the sand is left as a city beach, with a boardwalk, striped umbrellas and a lifeguard tower.
- **Streets cross city streams flat**, the water running on under the road; a road bridges a river only where it
  covers most of the chunk.
- **The waterside follows the district**, on CityWorld land and vanilla land alike: quays where the city is built up
  (mostly loading quays in industrial districts), the natural bank — now and then a rustic plank jetty — where it is
  housing, farms or outland, or where no city actually stands by the water. Where a river reaches the sea, the
  district there is a harbour (industrial). Quays never pave over the sea or a swamp, follow a smoothed shoreline
  (no rings of wall round specks of sand), and keep clear of malls.
- `/cityfind river [tp]`: the nearest river water.

### Fixed

- **Vanilla land:** roads stopped dead at a river where a crossroads fell on its bank; they bridge it now. Quays no
  longer stand a chunk or two from the water with a pool dredged in front of them: they face the water only where it
  actually reaches the bank.
- **Frozen rivers and seas** no longer thaw in chunk squares at every quay: quays take ice and snow as the land
  around them does.
- **Behind the waterfalls:** the hollow reaches back from the fall, roofed, floored and walled with mossy cobble
  (nothing to fall in), and open to its fall instead of walled off.
- **World creation with rivers is three times faster** than it first was (about 20 s on a test seed, 14 s without).


## 5.19.1

All six Minecraft lines.

### Fixed

- **Vanilla land with Biomes O' Plenty (TerraBlender) or Alex's Caves no longer fails to create the world.** Both mods
  hook vanilla's overworld biome source and set it up only for real dimensions, so the one vanilla land builds inside
  CityWorld's generator answered with no biome and every chunk failed. Vanilla land now sets it up the way each mod
  does, so their biomes — BoP's, and Alex's Caves' cave biomes — appear in vanilla-land worlds too, and a missing
  biome can no longer stop world creation.

## 5.19.0

All six Minecraft lines.

### Added

- **Cities in a vanilla world.** A new choice at the top of the Customize screen: **Land — Vanilla, cities
  apart**. The world is vanilla's — its terrain, caves, ores, biomes, villages and animals — with a CityWorld city
  every so often, like a village, each on its own level and with the ground around it eased into the hills.
  Works with the Modern, Apocalypse, Classic, Destroyed and Sparse styles. Four dials beside it: **city spacing**
  (one city per 1024 to 8192 blocks), **city size** (districts across), **size varies by**, and **street level
  range** (how far above the sea a city may stand; higher ground gets none). Options that vanilla's world decides
  instead are greyed out while it is on. For servers and packs it is the settings group `cities`.
  - **Rivers run through the city** as vanilla made them, banks and all, and stay navigable. Roads cross on
    CityWorld's bridges, built across the river with their piers on the bed. About half the city ground beside a
    river is a **quay** — a promenade, a mooring with a spruce boardwalk round a slip, or a loading quay with a
    derrick and cargo — and the rest is the natural bank, easing up to the street.
  - `/cityfind city [tp]` finds the nearest one; F3 shows the city, its level and how far its edge is.
- **Block substitutes**, for packs: a block data map, `cityworld:substitute`, swaps any block CityWorld places
  for another (keeping its shape and facing), in its own buildings and in schematics, optionally only in some of
  overworld, Nether and End. CityWorld ships it empty.
- **CityWorld: Neutral Palette**, a separate add-on jar on GitHub that uses it: cities built from natural woods,
  stones, deepslate and terracotta — no iron, gold, diamond, emerald, lapis or copper blocks to take, no bright
  wool, concrete or stained glass. For survival packs, and for plainer Apocalypse cities.

## 5.18.0

All six Minecraft lines.

### Added

- **Farmer's Delight support** (Minecraft 1.20.1 and 1.21.1, where the mod exists). Install it and:
  - **Kitchens** are built from its cabinets, with its stove, a cooking pot or skillet on the hob, and a cutting
    board on the worktop — with no other furniture mod needed.
  - **Dining tables** are laid: a roast chicken, a ham, a shepherd's pie, a stuffed pumpkin, rice rolls or a pie
    on one table in two. Mall bakeries put its pies on the counter.
  - **Rice paddies**: flooded fields of rice — mud, standing water, rows of rice with their panicles and open
    channels between — in place of half the sugar-cane fields and one tilled field in five.
  - **Farms**: one field in three is tilled in rich soil; a compost heap or a crate of produce stands by the
    farmer's composter; haystack fields and barn lofts are stacked with straw and rice bales as well as hay;
    barn stalls keep crates of vegetables.
  - **Shops and warehouses**: half the shops hang a painted canvas sign (the same colour inside and over the
    door); greengrocers and mall grocers show crates of produce; warehouse and storeroom stacks include its crates
    and rice bags; rugs may be canvas or tatami.
  - Cabbages, onions and tomatoes already grew in the fields. A dead entry for rice (an id the mod never had) is
    gone — rice has its paddies now.

  All of it is tag pools (`farm/paddy`, `farm/soil`, `farm/compost`, `farm/produce`, `farm/bales`, `decor/feast`,
  `decor/stove_top`, `fittings/shop_sign`, plus entries in the furniture pools), so a pack can add other mods'
  blocks the same way; see PALETTES.md. Without such a mod the pools are empty and nothing changes.

### Changed

- **Every shop in a building has its own trade.** A store building's trade was chosen once and shared by the whole
  building, while each part of it had its own counter, shopkeeper, name and sign — so once stores ran together a
  block could be six fletchers, and the next one all drapers. Each shop now takes its trade by position from a
  shuffle of the district's trades, so shops that touch differ. (Shops in existing chunks keep what they were
  built as; `/cityinfo` and the API report the new trade for land not yet generated.)
- **Street shops stock their trade.** A shop's chests and barrels now hold what it sells — armour and iron at the
  armourer, arrows and bows at the fletcher, meat at the butcher, wool and dyes at the draper, and so on for all
  fourteen trades — where the barrel by the counter used to roll one generic table and everything else in a store
  building rolled the ordinary building loot (paper and paintings). One table per trade,
  `cityworld:chests/shop_<trade>` (`shop_armourer`, `shop_fletcher`, …), each with the usual `_extra` hook for
  packs. Mall shops already had their own.
- **Cutting boards are not treasure chests.** Farmer's Delight's cutting board is a container, so it was filled
  from the building's loot table like a chest — a painting on the chopping board. A board (any mod's, if it holds
  items) now gets one piece of food, two times in three, from the item tag `#cityworld:kitchen/food`; stoves,
  cooking pots and skillets are left empty.
- **Kitchens with a counter-only furniture mod keep a sink**: a counter run with no sink block in any installed
  mod gets the cauldron the plain kitchen always had, and nothing is stood on the cooker or the fridge.

## 5.17.0

All six Minecraft lines. **If you are on 5.16.0, update:** it can hang while creating a world (first item under Fixed).

### Added

- **Choose your structures in game — no datapack.** The Customize screen has a new **Structures** page listing
  every structure set the install has, vanilla's and each mod's (grouped by mod), with an on/off each. The ones
  CityWorld places by default start on; switch on **Villages**, woodland mansions, pillager outposts or a mod's
  dungeons and the world places them, with the city keeping clear as it does for the rest. Hover a button for
  the structures in the set and which realm they belong to. Until now this needed a datapack that widened the
  tag `#cityworld:allowed`.
- **The same for servers and packs: `structures` in the world settings.** `"structures": {"allow":
  ["minecraft:villages"], "deny": ["minecraft:trial_chambers"]}` adds to and takes from the tag for that world. Ids
  are structure *sets*; one whose mod is not installed is ignored; the Nether and the End follow the overworld's
  lists; and the server log says what was read. The tag still works and is still the default.

Good to know: a structure only appears where its biomes do (Minecraft drops the rest itself), and the choice is
made when the world is created — it is part of the world's settings.

### Fixed

- **World creation could hang for ever at "Preparing spawn area" (5.16.0, every version).** A museum exhibit
  podium turned the item in its frame through a vanilla call that asks the live world about the blocks beside it;
  from a generation thread, for a chunk that is still generating, that waits on the server thread, which is waiting
  for the chunk. It only bit where a museum generated straight into a loaded area — the spawn area (largest on
  1.20.1, which is where it was found), a teleport or a login into new land — not while exploring on foot or by
  elytra, which is why it escaped testing. A world stuck this way loads normally with this version.
- **Minecraft Comes Alive turns CityWorld's villagers into its people.** MCA only converts villagers that spawned
  naturally or with a structure, and CityWorld's were marked as chunk generation, so they stayed vanilla. They now
  spawn as residents of a structure, the way a village's villagers do. (On 5.16.0 and earlier, add
  `"chunk_generation"` to `allowedSpawnReasons` in `config/mca.json` for the same result.)
- **1.20.1 (Forge): the modpack world-type lock now works.** `lockedWorldPreset`, the Nether and End locks and
  `lockCustomize` were read before Forge had loaded the file, so on 1.20.1 they silently did nothing — and the file
  Forge wrote was `cityworld-client.toml`, not the documented `config/cityworld-startup.toml`. The documented file
  is now read at startup, as on the NeoForge versions. A pack that set these on 1.20.1 should move them into
  `cityworld-startup.toml`.

## 5.16.0

All six Minecraft lines.

### Added

Most of these are ideas the original author, Ed Churchill, left himself as TODO comments in CityWorld's source
between 2011 and 2018 and never got to.

- **Districts are no longer one rigid grid.** Lowrise, midrise, construction and rural districts now leave out some
  of the roads between their own intersections (at most two per district), so their blocks come in different sizes
  and some buildings run a whole block long. Downtown, industrial, civic and park districts keep every road. The
  setting for this, `oddsOfMissingRoad`, had been in the code since 2012 but was never connected to anything.
- **Lane lines.** Straight city streets get a dashed centre line; junctions keep their crosswalks.
- **Ruined road tunnels.** Where roads decay, the tunnels they run through decay too: holes in the tiling and glass,
  crumbling stone, rubble along the kerbs, cobwebs in the roof, and some lights out.
- **Office buildings with an atrium**, now and then: a 2x2 (or bigger) block opened up in the middle from ground to
  roof, with glass railings on every floor, a pool (or a moss garden, over a basement) at the foot and a glass
  skylight.
- **Rooftop helipads** on some tall flat-roofed towers, one per building.
- **Split-level houses**: one wing raised half a floor, with a short flight of stairs between the wings on every
  floor.
- **Modern houses** in the modern styles: white and grey boxes with flat roofs, glass from floor to ceiling and
  glass railings round the roof terraces, often split-level.
- **Parks**: gazebos over the crossing of the paths, a pond inside some circle-path parks instead of the big tree,
  and benches beside the paths.
- **Monuments on the hills overlooking a city**: a torch bearer, an obelisk, a memorial arch, a globe or a great
  sword, in quartz, copper or diorite, on the highest ground beside a town.
- **The same monuments in town**: the government monument's pedestal carries one of the five in place of the old
  flat figure, and is six wide so it stands centred.
- **Museums worth visiting.** Each hall's fossil is now one of four skeletons drawn by hand (a tyrant lizard, a
  long-necked thunder lizard, a horned face and a mammoth) and neighbouring halls never show the same one; the same
  skeletons are what lies buried in the rock. Round the hall stand exhibits: an artifact in an item frame on a
  podium, an armour stand in old armour, or a shelf of relics. Everything on show is real loot, worn most of the
  way down — swords, axes, shields, bows, tridents, spears and maces where the version has them — and comes from
  three item tags a pack can add to: `#cityworld:museum/artifacts`, `#cityworld:museum/relics` and
  `#cityworld:museum/armour`.
- **Cocoa plantations**: rows of short jungle trees with cocoa pods on their trunks, in jungle farm country and
  now and then elsewhere.
- **Farmyard wells**: a stone well with a little roof, a path, a haystack and barrels.
- **Bunker towers you can climb**: the four-tower bunker's towers now have a door, window slits and a spiral stair
  inside, and now and then a bridge between two of them with a chest on it.
- **(26.3)** Overgrown ruins grow 26.3's red shrubs, and shelf mushrooms on their walls.

### Fixed

- **A reserved site slopes down to lower ground instead of standing on a sheer step.** A site only a block or two
  above the natural ground lost its first block right at the core edge, leaving a square platform with a dirt wall
  round it. Its edge now steps down part way along the blend ring, on wobbly contours.
- **Loot in furniture-mod storage is scattered like a chest's.** Storage that CityWorld fills through the loader's
  item handler (Fantasy's Furniture chests and lockboxes) had every item packed into its first slots; each stack now
  lands in a random empty slot.

## 5.15.3

All six Minecraft lines.

### Fixed

- **No more ERROR lines at startup for mods you don't have.** CityWorld's structure-fit data named Cataclysm,
  Battle Towers and Dungeon Crawl structures unconditionally, so a server without those mods logged eight "doesn't
  exist" errors every start. Each entry now applies only when its mod is loaded.
- **`CityWorldAPI.reserveSite` levels to the height you ask.** 5.15.1 and 5.15.2 put the site's top solid block
  at `y + 1`, not `y`. A site saved by those versions keeps its old height, so a world that already has its pad
  is unchanged.
- **Mall cafe chairs face their tables.** Where no furniture mod supplies a chair, the plain stair seats had their
  backs to the table; showroom stair seats were turned the same wrong way.

## 5.15.2

Minecraft 26.3 only; the other lines stay on 5.15.1.

### Fixed

- **Loads on NeoForge 26.3.0.20 and later** (26.3.0.33 is current). NeoForge renamed the event CityWorld registers
  its world-settings registry through, so the 26.3 jar could not load on any build from .20 on. The 26.3 jar now
  requires NeoForge 26.3.0.20 or newer, and tells you so on an older one instead of crashing.

## 5.15.1

### Added

- **API for modpacks that build at spawn** (asked for by the ZARP pack, to put its starting camp beside a vault).
  All plan-only, so they answer for land that has never generated, and safe on the server thread during world
  creation:
  - `CityWorldAPI.findLot` / `findLots(level, from, kind, maxBlocks, limit)` — the nearest lot(s) of a kind,
    matched like `/cityfind lot`.
  - `CityWorldAPI.findVaultEntrances(level, from, maxBlocks, limit)` and `vaultEntrance(level, chunk)` — the
    block outside a vault's surface hut door, where a path to it ends.
  - `CityWorldAPI.reserveSite(level, centreChunk, radiusChunks, y)` — keeps a square of chunks as open, level
    ground at `y` (no buildings, roads, trees or vanilla wild decoration), blending back to natural ground over a
    two-chunk ring. Saved with the world (`data/cityworld_sites.json`); never costs a vault.

## 5.15.0

### Added

- **Shopping malls.** Rare and big, at the edge of town: a two- or three-storey mall, three chunks or more on
  a side, inside a ring of roads, with car parks filling the rest of the block and every lot across the road —
  painted bays, lamp posts, parked cars. Inside, a glass-roofed atrium runs the length of the mall between two
  anchor department stores, ringed by walkways that become balconies upstairs; a fountain, planters with trees,
  benches, sculptures and food kiosks on the atrium floor; glass lifts at two corners and escalators between
  floors. Around it, shops of every size and kind — music, florist, fashion, hardware, grocer, bakery, cafe,
  books, toys, pets, jeweller, electronics, sports, pharmacy, furniture, gifts, art — each with its own name on
  the fascia, fittings to match, and its own loot table (`cityworld:chests/mall_<kind>`, each with an `_extra`
  hook). MODERN and APOCALYPSE; a new "Malls" toggle; announced as a landmark.
  Malls grow in wings, the way UK shopping centres do: a long main wing with arms joined to its flanks — a
  bar, an L, a T, a U, a Z or a cross, up to eight chunks each way — through passages cut across the main
  wing's shop rows on every floor. Car parks meet the road with a dropped kerb and the road's own surface.
- **Malls are lit on every floor and dressed on the walls.** Lanterns hang under every lower ceiling (they
  used to be buried in the floor above); each shop shows its goods in item frames and, on versions with
  shelves, on shelves of its stock; the art shop hangs paintings, and so do the passages between wings. In
  APOCALYPSE most of the lights are dead — dark malls, for the zombies. Pet-shop tanks have tropical fish in
  them, kept for good. The fashion shop sells this season's leather — dyed and trimmed, on the walls and in
  the chests — and the jeweller keeps the odd diamond.
- **API: street level and the subway.** `LotInfo` carries the street level and whether a subway runs under
  the chunk; `CityWorldAPI.streetLevel`, `isSubway` and `subwayAt` (station, which lines, and the heights of
  both levels) — so a pack can tell a sewer from a subway tunnel from a mine by depth.

- **The subway.** Every urban district now has a station: a one-storey ticket hall beside a road
  (white tile, a band in the line's colour, glass, a doorway onto each road it touches, the station
  named after its street), with two switchback stairs down to a pair of platforms twenty-four blocks
  under the street and twin tracks between them, the chunk either side of the station widened into
  platform too. Tunnels run from each station to the stations of the neighbouring districts —
  east-west lines on the upper level, north-south lines eight blocks lower, so lines never have to
  junction (vanilla has no crossing rail), and a station both lines call at is an interchange with a
  second hall below and stairs between them. Tunnels are ringed in brick, lit, and boosted with
  powered rails, so a minecart runs the line; where a station has no neighbour that way the track ends
  at buffer stops. Tunnels take the road tunnels' arched profile in white tile, a block taller, with a
  glowing rod run along each wall at head height; the ticket hall carries its name inside and out and
  the stairs climb in four-step flights (the first playtest's asks). Lines reach past the next district: a station
  links to the first station along its row or column up to six districts away, so tunnels cross the
  countryside between city clusters and the network closes into loops. A long line is only dug where
  the ground stays over its roof the whole way (never out under a valley, river or sea) and clear of
  bunkers and vaults. In APOCALYPSE the lamps are dark, the track has gaps, water stands in the bed and
  sewer mobs spawn from niches in the walls. MODERN and APOCALYPSE only (forced off, and greyed out in
  Customize, on every other style); a new `subways` settings group (`enabled`, `spawners`); the
  landmark kind `subway` for the announce list; mines keep out of the band. Suggested by a commenter.
  An interchange with a single line each way no longer ends in two buffer stops, one above the other:
  the upper line runs on past its platform, round the three chunks beside the station's corner and down
  the eight blocks between the levels on powered sloped rails, into the lower platform's far end — a
  train through the station rather than two terminuses. The interchange stair lets out onto the platform
  edge, so the platform stays walkable past it (the playtest's fix).
- **The vault worsens floor by floor** (the ZARP pack's heads-up). The entry level is as it was; each
  floor down has more lights dead (dark copper bulbs, then smashed sockets), corridor lanterns gone
  from their chains, more and worse wear — cobwebs, moss, crumbled floor, cracked walls, standing water
  — and zombie spawners in the rooms (one room in five, then two, then three; skeletons join at the
  bottom; gated on *spawners in bunkers*). Loot is tiered the other way: a container on floor *k* rolls
  its room's table plus `cityworld:chests/vault_floor<k>` — metal one down, gems two down, the real
  prizes at the bottom — and each of those ends in a `vault_floor<k>_extra` hook a pack can fill
  per floor. Pooled storage furniture on a deep floor rolls the floor's table too.

### Changed

- **"Vagrants" is now "Wanderers"** in Customize. The settings keys (`spawnVagrants`, the `vagrants` mob
  list) keep their names, so existing worlds and datapacks are unaffected.

## 5.14.0

Released for all six Minecraft versions. Three themes: the owner's next mods — Alex's Caves in the
cave pool, Pam's crops and fruit orchards, Battle Towers and Dungeon Crawl placed and reserved — plus
large caverns of CityWorld's own; loot everywhere, with a hook a pack can own on every table, per
schematic, and a vault armoury with an identity; and the two things a modpack needs to lock a world
down, `lockCustomize` and the `_extra` hooks.

### Added

- **Alex's Caves joins the cave pool** (1.20.1, where the mod exists). Five of its biomes — magnetic,
  primordial, toxic, forlorn hollows and candy cavity — now appear as CityWorld's underground patches,
  in bigger, rarer cells than the vanilla types, with the whole band painted in the biome's own rock
  (galena, limestone, radrock, guanostone, chocolate) the way the mod's surface rules do, and its cave
  shapes — the ferrocave, the dino bowl, the forlorn canyon, the cake cave — allowed through as the
  structures they are. Its abyssal chasm is deliberately left out: it is a sea-floor biome whose
  trench carves down from the sea bed, which under dry land would be a pit open to the sky.
- **Cave biomes keep more of their character.** The cave-decoration pass now reads every generation
  step but ores, not three. Alex's Caves puts its look everywhere (acid lakes, magnetic ruins, the
  caveman house — in the strongholds step); on the old three steps magnetic caves would have kept one
  feature. Still safe on a city chunk: only features no surface biome can place survive, and every
  survivor is biome-checked at its position.
- **Fruit orchards.** A farm's orchard used to be six hand-drawn vanilla trees. It now draws from a
  fruit-tree pool per climate (`#cityworld:orchard/temperate`, `cold`, `dry`, `tropical`, on the
  configured-feature registry), grown through the tree's own feature so a mod's fruit hangs where the
  mod put it. Pam's HarvestCraft 2 Trees ships forty-odd of them, split by climate (apples and walnuts
  in temperate country, olives and dates on a savanna farm, bananas and mangoes in the jungle), and
  vanilla's cherry is in the temperate pool on every version. Two orchards in three draw from the pool;
  the classic oak and birch orchards keep a third.
- **Pam's HarvestCraft 2 Crops in the fields.** Thirty of its field crops — corn, tomatoes, lettuce,
  onions, garlic, cucumbers, peppers, brassicas, strawberries, peas, beans, grains, roots, squash,
  cotton, flax, rice — join `#cityworld:farm/crops`, so a tilled field grows them at a random stage.
- **`lockCustomize` for modpacks.** With `lockedWorldPreset` set, `lockCustomize = true` in
  `config/cityworld-startup.toml` removes the Customize button for that preset, so a new world always
  gets the preset's `world_settings` datapack entry unchanged. A pack that replaces that entry (schematics,
  shops, landmark announcements, its own street and villager names) is then authoritative; nothing a
  player can click switches it off.
- **Every chest table has an `_extra` hook now.** The thirteen tables that had none — building, bunker,
  warehouse, storage shed, sewer, mine, food, and the three works' input and output tables — end with a
  reference to an empty `cityworld:chests/<name>_extra` at weight 15, the same shape the vault rooms,
  hospital, shop, pond and nightstand have had since 5.9.0. A pack replaces just that file to seed its
  own items (quest parts in the industrial warehouse, say) without touching CityWorld's contents.
- **Large caverns** (`largeCaverns`, on by default for MODERN and APOCALYPSE, a free toggle for any
  style). Rare, big rooms astride the deepslate line, roughly y -50 to +25, shelved and rough inside
  rather than a blob: terraces every six blocks with a vertical face, rough walls, a roof and a floor
  always closed over. Room for a cave biome to be something, whether vanilla's lush and dripstone or a
  mod's. Tune without a rebuild with `-Dcityworld.caverns.region` (rarity) and `-Dcityworld.caverns.room`
  (size).
- **Dungeon Crawl is reserved.** Its dungeon is declared underground, so the planner ignored it and its
  entrance tower came up through a highrise roof. A structure fit can now say `reserve: true`, and a
  buried structure that does reserves only the chunks its surfacing pieces touch, plus a one-chunk
  doorstep, not its whole underground box. Shipped for `dungeoncrawl:dungeon`.
- **Every container gets a loot table.** A new end-of-lot pass walks each chunk's block entities and
  gives every empty, untouched container the lot's default table: pooled storage furniture (Macaw's
  cabinets and drawers, Fantasy's chests and lockboxes), the chests inside a pasted schematic, a modded
  crate in a warehouse. Warehouses roll the warehouse table, farms the farmworks one, hospitals,
  shops and the vault their own, everything else the building table, and every table ends in an
  `_extra` hook. Vanilla containers take a deferred table the vanilla way; a mod inventory that exposes
  only an item handler is filled at generation. Machines are excluded by `#cityworld:loot/never`
  (furnaces, hoppers, brewing stands, jukeboxes, lecterns…), and a container that already holds
  anything is left alone.
- **Per-schematic loot.** A pasted schematic's chests draw from `cityworld:chests/schematic/<name>`
  when a datapack ships that table (file name lowercased, spaces as underscores), or from whatever
  table its sidecar's new `Loot:` line names, and from the generic building table otherwise. A
  per-schematic table that wants the generic loot as well references `cityworld:chests/building`
  from a pool. The bundled Winchester ships an example: bottles, honey, bread and a music disc on top
  of the building loot.
- **The vault armoury has an identity.** A weapon rack of item frames along one wall (items from the
  item tag `#cityworld:armoury/weapons`, so a gun mod adds guns), armour stands wearing one to three
  pieces of a set along another (`#cityworld:armoury/armour`), ammunition crates with a shelf over
  each along the third (rolling the new `cityworld:chests/vault_ammo`, with its `_extra` hook for a
  mod's ammunition), and the two armoury chests. It was a row of barrels.
- **Dungeon Crawl and Battle Towers are placed** when installed: their structure sets are in the
  shipped allow-list, the land tower is declared a beard so the ground rises to its floor, and the
  forecast reserves the towers' real footprints. Cataclysm's sets are in the shipped list too, so the
  separate `cataclysm-cityworld-compat` jar is no longer needed.

## 5.13.0

Released for all six Minecraft versions. One theme: CityWorld now knows exactly where every
structure will be before it plans, and shapes the land to it properly. Also the minute-long stall
next to a large modded structure is gone.

### Changed

- **CityWorld now knows exactly where a structure will be before it plans the city around it.** It
  makes the same placement call Minecraft will make later, ahead of any chunk, so the ground it keeps
  clear is the structure's real footprint plus one chunk, not a square guess. Measured on one
  2,809-chunk sweep: chunks reserved fell from 1,160 to 279, and the 804 chunks that used to be kept
  empty for a structure that never came are gone. The self-test now proves the forecast against what
  the chunk really stores on every version.
- **The ground under a large modded structure is shaped on every side.** The blend used to reach only
  as far as the chunk pipeline could read, which left the far side of a 174-block prison as a vertical
  wall. It now reads the forecast instead, at any distance. Beside a multi-storey wall the ground also
  aims at the building's base rather than the average of every storey, which had raised a 30-block
  mound.
- **The ground under a tall structure now rises as a hill, not a stepped pyramid.** The blend's run
  is sized from its rise (two and a half blocks of run per block of climb, and never less than
  sixteen) and its contours are wobbled by seeded noise, so a prison forty blocks above its plain
  gets a hundred-block slope instead of a terraced ramp.
- **The city keeps off the whole slope, not just the structure.** The ground reserved around a
  structure now reaches as far as its blend does, sized from its rise, so no house is planned where
  the hill will rise around it and no road runs into the hill's wall. A flat village still reserves
  one chunk past its footprint.
- **A structure that sinks itself below the surface no longer sits in a one-block trench** at a
  sea-level plain: the ground under it may now settle to sea level itself, which is a dry beach in
  CityWorld, rather than stopping one block above it.
- **A structure that cuts its own volume out of a hill can be declared `shave`** in
  `cityworld:structure_fit`: the plan is lowered to the storey the hill cuts into inside its box and
  feathered back to natural ground outside it, only ever lowering and never below the waterline. Set
  for Cataclysm's acropolis.

### Fixed

- **The minute-long stall next to a large modded structure is gone.** Planning a city block that a
  structure reservation cuts through (Cataclysm's acropolis keeps the city 12 chunks away) could take
  over a minute and freeze the server with it. A multi-chunk building's flood fill kept re-entering
  chunks the reservation had refused, planning a fresh lot each time — exponentially many times. It now
  stops at the reservation. On the seed it was reported from, that block plans in a second instead of
  38 to 72. Planning one block also no longer blocks other blocks from being planned at the same time.

## 5.12.0

Released for every supported Minecraft version — 1.20.1, 1.21.1, 1.21.11, 26.1, 26.2 and 26.3 — which
brings the five older lines up from 5.10.0/5.10.1.

A worldgen release, and all of it about the seam where a structure meets CityWorld's own terrain.
Structures from other mods — Cataclysm in particular — now sit in the land instead of on top of it.

### Fixed

- **Village houses no longer hang in the air, and the ground they sit on reaches a chunk further.**
  A structure that asks Minecraft to bend the terrain under it (`terrain_adaptation: beard_thin`, which
  is what villages, pillager outposts and many modded structures use) was only getting half of that
  contract: CityWorld lays its own terrain and never ran vanilla's beard. Measured on a fixed seed,
  745 of 745 columns now sit exactly on the block their piece declares as its floor, with none buried.
  The blend also now reaches one chunk past a structure's own footprint, which is what removed the
  sheer drops at its edge.
- **No more moats.** The ground under a structure could be cut below sea level, and CityWorld floods
  anything it plans under water — so a buried structure left a water-filled trench beside it. One was
  8 blocks wide with 14 blocks of standing water in it. Terrain is never lowered below the waterline
  now; cutting into a dune above it still works.
- **A tall building no longer sits on a mountain.** Where a structure has storeys stacked over the
  same footprint, the ground was aimed at the *top* storey's floor rather than the base, so a 97-piece
  tower built terrain up to its roof — a snow mound climbing 65 blocks with a vertical face. It aims
  at the base the building stands on.
- **Floating structures are left alone.** A structure that hangs above the ground was variously
  filled with a column of strata, dug out from underneath, drained of the water it stood in, or had a
  rectangular bite taken out of a neighbouring hillside. None of that happens: terrain stays where it
  is and the structure's lower parts sit embedded in it.
- **No more half-built schematics.** A CityWorld landmark whose footprint straddled the ground
  reserved for a structure placed the chunks outside the reservation and silently dropped the rest.
  A building is not a per-chunk decision — the whole site is now taken or skipped.
- **Buried structures still get their cavern**, and only they do. The 10-block clearance that keeps an
  ancient city reading as one hall rather than a row of boxes no longer applies to anything standing in
  the open, where it just ate the landscape.

### Notes

- Terrain fixes only affect **newly generated chunks**. A fresh world, or unexplored land, is needed
  to see any of this.
- Per-structure tuning lives in the `cityworld:structure_fit` data map, so a pack can declare how much
  room a modded structure needs and whether its ground should be shaped at all. The Cataclysm entries
  ship with the mod and are inert if Cataclysm is not installed.
- A structure much larger than vanilla's own 128-block bound (Cataclysm's frosted prison is ~174) can
  still be unblended along one far edge. Minecraft only lets a chunk see structures whose origin is
  within 8 chunks, and vanilla has the same limit; a different mechanism is needed and is planned.

## 5.11.0

Released for Minecraft 1.20.1 only — the other versions are unchanged and stay on 5.10.1 (26.3) and
5.10.0 (1.21.1, 1.21.11, 26.1, 26.2).

### Added

- **Minecraft 1.20.1, on MinecraftForge.** A sixth jar, `cityworld-<version>+mc1.20.1.jar`, for
  Forge 47 — the first CityWorld build that is not NeoForge. It was asked for on CurseForge, because
  1.20.1 is where a great many mods still live. Nothing is cut down for it: all thirteen world
  styles, the ruined Nether and the End cities, strongholds, mines, sewers, interiors, schematics
  and the Customize screen all work as they do everywhere else, and **the plan of a world is
  identical to the other five versions** — same seed, same city, checked by the self-test's plan
  hashes rather than by eye.
- **The furniture and map mods come too.** Macaw's doors, trapdoors, windows, fences, roofs, lights
  and stairs, Fantasy's Furniture, Biomes O' Plenty and JourneyMap are all supported on 1.20.1 on
  the same terms as on the newer versions.

## 5.10.1

Released for Minecraft 26.3 only — the other versions are unchanged and stay on 5.10.0.

### Added

- **Minecraft 26.3.** A fifth jar, `cityworld-<version>+mc26.3.jar`, for NeoForge 26.3 (beta). Same
  cities, same seeds — the plan of a world is identical to the other four versions. 26.3's new **dappled
  forest** joins the MODERN climate as the damper edge of plains country, and **poplar** wood turns up in
  buildings by itself through the plank and leaf tags.
- **Tents pitched from wool stairs on 26.3.** Campgrounds now pitch their tents the way 26.3's own
  abandoned camps do — a roof of wool stairs meeting at the ridge, open sides, fence posts under the eaves,
  straw beds inside — in the campground's own colour. On earlier Minecraft versions the tent is the stepped
  wool one it always was.

## 5.10.0

### Added

- **Macaw's doors, trapdoors, windows, fences, roofs and lights furnish the city.** Nine new block-tag
  pools under `cityworld:fittings/` and `cityworld:light/` (see PALETTES.md): every house, shed, office,
  shop and factory now draws its street door and its interior doors from a pool by what the building is
  for (shop fronts for shops, metal doors for industry, cottage-to-modern styles for homes), houses get
  framed windows (joined into runs) and a trapdoor hatch from the pools, office walls take framed windows
  where they took panes, railings, paddocks, park edges, barn pens and factory yards draw their fences,
  and streets are lit by Macaw's lamp posts. All of it comes from the mods' own family tags, so
  **Macaw's Biomes O' Plenty add-on** joins by itself with every BoP wood. Nothing changes in a world
  without the mods: each pool falls back to what CityWorld always built.
- **Macaw's staircases** where Macaw's Stairs is installed: MODERN houses get compact or terrace
  treads with a railing beside each, platforms at the landings and balcony rails along the opening
  above — the layout the mod's own players build — and every building's stairwell takes the treads
  and platforms. Without the mod the stairs are as they were.
- **MODERN houses have pitched roofs.** The stepped roof layers are now slopes — Macaw's roof blocks
  matched to the roof material by name (a willow-plank house under a willow-plank roof, with the ridge
  cap), any roof block from the pool otherwise, and the roof material's vanilla stairs when no roof mod
  is installed. The slope starts with an eave on the wall tops; corners and ridges are shaped by the
  roof block's own logic; gable ends are built in the roof's own wood. CLASSIC keeps its stepped roof.
- **The rest of Macaw's**: ornamental metal fences round gardens and parks (the panelled metal fence leads the
  construction-site mix), Macaw's gates on paddocks
  and barn pens, garage doors on half the factories and warehouses, tiki torches round campfires, and
  garden lights on park gates.
- **Macaw's Lights** in interiors: wall lanterns, wall lamps and candle sconces on the walls,
  chandeliers, lanterns and ceiling lights under the ceilings, candle holders and paper lamps on tables,
  its standing lamps as two-tall floor lamps, and its ceiling fan lights.
- **Silos.** A metal storage silo on a red steel frame — a hopper chute underneath, a stepped cone roof with
  a hatch, and a caged spiral stair tower beside it with a catwalk onto the roof — takes a building lot in
  industrial districts, often several side by side sharing a height and a paint. The old nether-brick and
  brick silo schematics are retired, and the slab silos with them (they were swamping industry); the G45 station stays.
- **A Minecraft 1.21.1 build** (`cityworld-5.10.0+mc1.21.1.jar`, NeoForge 21.1) joins 1.21.11, 26.1 and 26.2 —
  the same city on every version; blocks that version lacks stand in as their nearest older cousin.
- **Gasometers.** A rare large industrial lot, two or three chunks square: a telescoping gas holder in a
  lattice guide frame standing in a water trough, with a ladder up one column to the walkway on the top
  ring. The bell stands at a different height on every one — nearly empty to full, its lifts rising out of
  the trough as it fills.

### Fixed

- Factories had no way in: a walled factory drew no street door at all, and a fenced yard's gaps were left
  to a coin flip per side. Walled factories now open onto the street like every other building (metal doors
  where a mod supplies them), every fenced yard has at least one opening per street chunk, and wooden yards
  get a gate from the gate pool. A factory's yard also uses one fence, not one per chunk.
- A storage mod's filing cabinet, framing table and decoration table were being classified as
  furniture whenever those mods shared a folder with the furniture ones at tag-generation time; the
  furniture roles are now derived from the furniture mods only.

## 5.9.0

### Added

- **Modpacks can lock the world type.** Set `lockedWorldPreset = "cityworld:apocalypse"` (any preset id)
  in `config/cityworld-startup.toml` and every new single-player world is made with it: the create-world
  screen opens on it, the World Type button is greyed out, and Customize still works with the style held.
  Empty (the default) changes nothing. A dedicated server keeps using `level-type` in `server.properties`.
- **A CityWorld End: cities on vanilla's islands.** The End is vanilla's throughout — the central island, the
  obsidian pillars, the dragon fight, the void ring, and beyond it the outer islands exactly as vanilla grows
  them, with their chorus forests, biomes and **end cities**. CityWorld adds the city on top:
  - **Cities stand on the flat tops of the outer islands and nowhere else.** Island tops within four blocks of
    street level (y 59) are levelled to take the streets — but only under a building or road and across a short
    apron beside one, easing back into the island; an island nobody built on is exactly as vanilla made it.
    Short bridges hop between neighbouring islands, standing on obsidian footings where an island passes
    beneath and spanning open void without pylons.
  - **Settled by region.** A slow field splits the outer islands into city country and wild country — clumps of
    city, clumps of nature, about half of what an unthinned End would build — so there is room for the wild
    End, and for **biome mods' End biomes**: Biomes O' Plenty's end wilds, end flats, end reef and end
    corruption (anything a mod registers with TerraBlender for the End) generate with their own ground and
    plants. Districts follow the overworld's style and settings, graded by how much of each island is
    buildable — no farms or outland, there is no water out there — and CityWorld steps aside wherever an end
    city stands.
  - **Nothing digs through** — no mines, sewers, cisterns or caves, because an island is only a few dozen
    blocks thick — but buildings keep their basements wherever the island under them is thick enough,
    shallower or absent towards the rim and never showing from below.
  - **Never ruined**, even under an APOCALYPSE or DESTROYED overworld: the dragon kept everyone out. Built
    from the overworld's palette with the End's own blocks blended in (about one wall, roof or floor in three:
    purpur, end stone bricks, obsidian, amethyst — the new `#cityworld:build/end_stones` tag, yours to widen or
    empty with a datapack), and lit by end rods.
  - Customize has **Realms → End** (*Cities on the islands* / *Vanilla*), and modpacks can lock it with
    `cityworldEnd` in `config/cityworld-startup.toml`.
- **CityWorld's Nether and End are now the default.** Every CityWorld world type creates the ruined-city
  Nether and the CityWorld End unless you switch them back to Vanilla under Customize → Realms — and a
  dedicated server started with `level-type=cityworld:…` now gets them too, which it never could before.
  Existing worlds keep the realms they were created with.
- **A ruined-city Nether.** Customize has a new **Realms → Nether** choice. *Ruined city*
  replaces the Nether with the overworld's own city — same seed, same streets, same buildings — burnt and
  collapsed, in Nether biomes (crimson, warped, soul sand, basalt, wastes, and any mod's Nether biomes such as
  Biomes O' Plenty's, spread evenly by climate), on netherrack and blackstone with lava seas and Nether ores.
  **Portals link 1:1**, so the ruin you arrive in stands exactly where its overworld building does. It is full
  height with no bedrock roof, and Nether fortresses and bastions still generate, so blaze rods and the road to
  the End are intact. Modpacks can lock it with `ruinedNether = "cityworld"` in `config/cityworld-startup.toml`.
  Trees in its parks, yards and avenues grow as huge crimson and warped fungi and giant red and brown
  mushrooms — and Biomes O' Plenty's hellbark trees when it is installed (a datapack can add any mod's trees
  to `#cityworld:nether_trees`).
- **Bastions in the ruined-city Nether get a cavern and a way down.** A bastion always generates at y 33, which
  in a full-height ruined Nether is deep under the streets. It now sits in its own carved cavern, and a ruined
  blackstone shaft — a broken collar with a soul campfire at street level, a ladder down — leads onto its roof.
  A datapack can give any other buried structure the same treatment with `#cityworld:carve_cavern`.
- **No more "experimental settings" warning for CityWorld worlds.** Vanilla asked about every CityWorld world
  it created, because CityWorld adds a fourth dimension and vanilla only trusts the three it ships. CityWorld
  now answers it for you when its own dimensions are the only reason — anything else experimental (another
  mod's dimension, an experimental datapack) still asks.

### Changed

- **`/cityworld` now visits the city before the fall.** The `cityworld:city` dimension is the overworld's
  twin: it takes the overworld's own style and settings (including anything set in Customize), so it is the
  same city street for street — but with no decay, no overgrowth, no hidden zombie spawners and no grim
  interiors. On an Apocalypse world that is the city as it was. It used to be a ruined Modern city with its
  own settings, which did not match the overworld's plan. **Worlds that already have the dimension keep
  what they had.**

### Fixed

- **The Nether's caves and city ground were missing their biome's character.** Underneath a crimson or warped
  forest — and anywhere that wasn't wild, open countryside — CityWorld skipped the decoration step that carries
  a Nether biome's own touches: glowstone and magma, and with Biomes O' Plenty installed its orpiment buds and
  fumaroles, blackstone spines, rose quartz, flesh tendons and eyebulbs. Those now appear throughout, roughly
  twice as much of them as before (measured over a 49x49-chunk sweep: rose quartz buds 333 -> 759, orpiment
  7,436 -> 9,271, pus bubbles 2 -> 80, eyebulbs 2 -> 24).
- **Biomes O' Plenty's Withered Abyss and Visceral Heap generated on plain netherrack**, instead of blackstone
  and flesh. Its other Nether biomes were already right: their character comes from what grows on the ground
  rather than the ground itself.
- **The Nether's crimson forests, warped forests and soul sand valleys had no ground of their own.** They
  generated as bare netherrack — the right biome in every other way (fog, mobs, name), which is why they read
  as plain Nether Wastes. They now get their nylium and soul soil, basalt deltas get basalt, and the grass that
  parks and farms laid in the Nether becomes the biome's own ground.
- **The bastion shaft stopped short of the surface.** It climbed to the city's planned street height rather
  than the real ground above that spot, so it could end underground. It now follows the actual surface.
- **The ruined-city Nether could freeze the whole world.** Chunks stopped generating (a black void) and quitting
  hung on "Saving world". A decaying sidewalk kept looking for an uncovered spot to crumble and never gave up
  when the whole sidewalk was covered — sunk under the Nether's lava sea, or buried in rubble. It now gives up
  after a fair number of tries. A world that froze this way is fine to reopen: the stuck chunk was never saved.
- The CityWorld: Apocalypse world type showed its raw name (`generator.cityworld.apocalypse`) on the
  create-world screen.
- A dimension marked `"decayed": false` was still ruined when its style was Apocalypse or Destroyed — the
  style switched decay back on after the override.

## 5.8.1

### Fixed

- **Removed the two calls that could shut a server down.** CurseForge rejected 5.7.0 and 5.8.0 with
  "Please remove any function that shuts the Minecraft server down", and they were right to: the headless
  self-test harness and the chunk probe each called `server.halt(...)` when they finished. Both only ever
  ran behind a developer flag (`-Dcityworld.selftest=true`, `-Dcityworld.probe=`) that no player sets, and
  neither could fire in normal play — but the code shipped inside the jar, and a mod that *can* stop your
  server has no business being installed on it. There is now no `halt` or `System.exit` anywhere in the
  published jar. Both tools still work; the scripts that start them now stop them.
- No worldgen, content or behaviour changes: 5.8.1 is 5.8.0 with that code removed.

## 5.8.0

### Added

- **The airship is a real airship now, two chunks long.** It used to be drawn with the hot-air balloon's
  upright envelope, so the landmark announced as "Airship" looked exactly like a balloon. It is now a
  32-block rigid airship: a cigar-shaped envelope in one of eight two-colour liveries, four tail fins, a
  glazed control car slung underneath with a rounded bow and stern, seats, a helm and a railed observation
  deck, and an engine with a propeller either side. The car is built in a random wood, modded woods
  included, and with a furniture mod installed its seats are real chairs — one style for the passengers,
  another for the crew at the helm. Each one has a name, which the announcement carries ("Airship Endeavour"). Still
  MODERN and APOCALYPSE only, and just as rare. `/cityfind lot airship` finds one.
- **A few new names in the default pools.** Villagers can be called Sable, SableDnah, Cara, Cara Samara
  or Bil, and carry the surnames Douglas or Houiellebecq. Streets can be named Sable, SableDnah, Cara,
  Cara Samara, Ruth or Bil ("East Lower Cara Samara Gardens"). **Existing worlds keep their street
  names:** a street's name is worked out again in every chunk it crosses, so simply growing the list would
  have renamed nearly every street at the edge of explored ground. The new names are drawn from a
  separate roll instead, so only about one street in forty changes. A datapack that replaces the street
  names replaces these too.
- **Streets are named everywhere, not just on the signs.** Stand on a road and `/cityinfo` says which
  street it is ("street: North 5th Street", or both at a junction), F3 shows it too, and hovering a road
  on the JourneyMap map names it. With JourneyMap the city plan also **labels the streets on the map**,
  once you zoom in: each street is named once per city block it crosses, including in cities you have
  not been to yet. Names match the signs exactly; they come from the same plan.
- **`/cityfind street <name>` finds a street** by any part of its name, ignoring case
  (`/cityfind street cara samara`, `/cityfind street 5th`), and reports the nearest road on it;
  `/cityfind street tp <name>` takes you there. Tab completion offers the streets around you.
- **For mod authors: schematic buildings can be pasted turned, and read.** `Clipboard` gains a whole-building
  `paste(level, nwX, groundY, nwZ, rotation, mirror, random)` (the turned footprint's north-west corner
  lands on `nwX, nwZ`) and `saveTemplate()`, which returns the building as vanilla structure NBT — a copy,
  for things like a placement preview. Both are new since 5.7.1, so look them up and catch `LinkageError`
  if you also support older jars. (StoryTeller's structure placement uses them.)

### Fixed

- **The log no longer fills with "block tag #cityworld:furniture/… is empty or unbound".** On a world
  with no furniture mod installed, every piece of furniture in every chunk re-resolved its (legitimately
  empty) pool and warned about it — one client session logged 94,000 of those lines. Pools are now
  resolved once per tag and rebuilt only when tags reload (a datapack change is still honoured), and
  an empty furniture pool is mentioned once, at INFO, as "no mod supplies #…". Empty *build* and
  *farm* palettes still warn, once, because those are real faults. Also a small worldgen saving: the
  registry walk and sort behind each furniture pick happen once instead of per piece.

## 5.7.1

### Added

- **Every jar says which build it is, and so does the log.** The startup line now reads
  `CityWorld 5.7.1+mc1.21.11 (build a1b2c3d4 on master, 2026-09-11T…Z)`, and the same stamp is on the
  jar's manifest (`unzip -p <jar> META-INF/MANIFEST.MF | grep Build-`) for checking a jar without
  loading it. A version number answers "which release"; when a jar has been copied between instances
  or rebuilt mid-session, "which bytes" is a different question — and the log line is the one that
  says what actually *ran* when something is reported. A `-dirty` suffix means it was built from
  uncommitted changes. The F3 line carries it too, replacing the jar-timestamp stamp it used to show.

  Shared format with the other mods in this family, so a support question gets the same answer
  whichever one is being asked about.

### Fixed

- Nothing user-facing. This release exists so the build that ships alongside StoryTeller's can be
  identified exactly.

## 5.7.0

### Added

- **JourneyMap integration — the map now knows what CityWorld is building.** Install JourneyMap and
  the map gains five things:
  - **The city plan, drawn over ground nobody has explored.** Districts are tinted by what they are
    — highrise, municipal, industrial, park, farm — with the street grid over them, and the streets
    of the countryside included. JourneyMap can only map what a player has *seen*; CityWorld decided
    where those roads go before anyone arrived, so the map shows the shape of a city you are still
    walking towards. It stays drawn behind you as you travel.
  - **Hover any chunk and it tells you what is planned there** — district, lot kind, schematic name,
    shop, and what the building holds inside ("Highrise · office building · Office cubicles",
    "Farm · Potato field"). Again, including chunks nobody has visited.
  - **Rare landmarks become waypoints as they generate**, from the same curated
    `announcedLandmarks` list the chat announces use, and whether or not chat announces are on.
  - **`/cityfind`, `/cityfind lot` and `/cwlocate` drop a marker** on whatever they find, so you can
    walk to it without copying coordinates down. Landmarks and search results go into two separate
    waypoint groups so they can be shown or hidden apart.
  - **Controls where you would look for them**: a **City plan** switch in JourneyMap's own options
    screen, a toggle button on its fullscreen map, and `/citymap [on|off]` for servers.
    `/citymap keep <n>` (or the same setting in the options screen) sets how much of the plan your
    client holds — the cost of keeping it drawn is entirely client-side, so the number is yours to
    pick.

  It is a **soft dependency**: the JourneyMap API is compile-only, no JourneyMap class is touched
  unless JourneyMap is installed, and every callback is wrapped so a fault of CityWorld's can never
  take the map or the game down. Other map mods can hook the same seam
  (`me.daddychurchill.CityWorld.api.MapMarkers`) without the generator knowing about them.

### Changed

- **Landmark markers sit on the building, not its corner.** Landmarks announce from their
  footprint's north-west chunk, which put a pin in the car park of anything large; schematics
  (rotation-aware) and hospital departments now report from the middle of what they built.
- **Farms say what they are growing** — "Potato field", "Pasture", "Vineyard", "Oak orchard",
  "Paddock, livestock" — in `/cityinfo` and on the map. Three lot kinds that reported their code
  names now read plainly: *schematic*, *open ground* and *paved lot*.
- The **Cara Sutra** schematic is now **Cara Samara**, in its filename, title and announcement.

## 5.6.0

### Added

- **Fantasy's Furniture furnishes the city** — every set (Nordic, Necrolord, Dunmer, both Bone sets,
  and any set its author releases later) plus the Decorations add-on. The sets share one block
  vocabulary and CityWorld recognises it in the block registry at startup, so **a set released after
  this version is furnished on the spot**, two sets in one jar included, and a set that reshapes a
  piece (Dunmer's two-wide oven) is placed by the shape the block itself reports. Its pieces are
  **multi-block**: two-tall chairs, two-wide desks, dressers and benches, 2×2 bookcases, 2×3
  wardrobes and **2×2 double beds** place whole or not at all. Beds of every kind — vanilla, modded
  singles, doubles — come from one pool.
- **Tabletop and wall scatter with variety** — the Decorations add-on's books, bottles, food, candles,
  coins, tankards, platters, mirrors, banners and fairy lights join the decoration pools; stack
  heights, colours and fill levels vary per placement. Freestanding floor lamps, a rug pool, and
  Necrolord bricks in the modern stone palette.
- **Shelves.** A third of wall decoration is now a shelf at waist height: a vanilla `*_shelf`
  **stocked with keepsakes** (books, a clock, bottles — bones and skulls on APOCALYPSE), or a
  Fantasy's shelf or top-half slab with something stood on it.
- **Offices, shops and flats get the wall pass** (art, sconces, shelves) that only house rooms had.
  Two-tall pieces (large mirrors, banners) and two-wide paintings hang properly, with wall behind
  every cell.
- **Desk clutter.** Office desks without a computer get paper stacks, books or a mug from a new
  `decor/desk` pool.
- **Grim decoration on APOCALYPSE.** Skulls, cobwebs, bone piles, gravestones, spider webs, soul gems
  and potion bottles fill half of the ruined world's floor, table and wall decoration, from three
  new `decor/grim_*` pools; the other styles never see them.
- For mod authors: the furniture data map grew `layout`, `props`, `vary`, `indexProperty` and
  `reconnect` (see `PALETTES.md`); `parts: 2` still works. Picks are footprint-aware, so a wide
  piece is only chosen where a room has the space for it.

### Fixed

- Paintings and sconces no longer hang on windows, chandeliers or the inside of stairwells: a wall
  mount now needs a real wall behind it, and blocks are placed before the art.
- The bedroom nightstand could replace part of the bed in a narrow room; it now only goes where the
  floor is clear.
- Interior columns and hanging lights no longer cross a CENTER stairwell (the row of wall blocks
  across the stair head on every floor, and the chandelier over the stairs).

## 5.5.0

### Added

- **Furniture mods furnish the city.** Install Macaw's Furniture and/or MrCrayfish's Refurbished
  Furniture and CityWorld builds with them: kitchens with counter runs, sinks, stoves and a fridge
  with its freezer stacked on top; dining sets and lounge suites; two-block baths, toilets and
  basins spread around real bathrooms; wardrobes and bedside lamps; desks with computers. Nearly
  1,000 modded pieces across 16 role tags — and every piece is placed **facing the right way**, via
  a per-block data map that absorbs each mod's own facing conventions. No furniture mods? Every room
  keeps its classic vanilla look.
- **Every building has an interior now.** Offices, cubicle floors and meeting rooms; **apartment
  towers** (about one tower in seven — lobby at street level, flats above); **schools, courthouses
  and city halls** inside government buildings; museum exhibit floors; factory workshops and
  control rooms with console banks; warehouse racks of crates and barrels; shop floors with
  browsing aisles between the counters. Basements of occupied buildings hold storage; **vacant
  buildings hang FOR SALE / TO LET signs** by the door and stay dark and empty inside.
- **Interiors are lit.** Hanging lights below every furnished ceiling (a datapack-extendable pool),
  plus ceiling fans, wall art — paintings and item frames with clocks and keepsakes — and sconces.
  Dark interiors now *mean* derelict.
- **Industrial chemicals.** Tanks, vats and pits hold a `#cityworld:build/chemicals` palette —
  concrete powders, water, lava, slime — and **18 Mekanism fluids are pre-wired** (verified against
  the Mekanism jar) for whenever it reaches this Minecraft line. Water towers are actually full.
- **F3 tells you more.** The interior type ("Courthouse", "Apartments", "Vacant"…) shows in F3 and
  `/cityinfo`, plus a build stamp line so you always know which jar generated what.
- **A rebalanced city.** More shops, fewer libraries, fewer empty shells; hospitals and the vault
  get pool furniture at every desk.
- For mod authors: `PALETTES.md` documents how to tag your own furniture, lights, decor and fluids
  into CityWorld from your own jar — no dependency in either direction.

### Fixed

- Farm fields no longer come up empty or single-species; flower fields include every vanilla and
  Biomes O' Plenty flower that can actually survive there.
- Modded ocean and shore biomes place correctly (gravel beaches at the shoreline, not across open
  sea), and modded biomes get their proper ground blocks.

## 5.4.0

### Added

- **Biome mods work in CityWorld worlds.** Biomes O' Plenty and most other modern biome mods register
  their biomes through **TerraBlender**, which CityWorld's own biome source never saw — so a CityWorld
  world with BoP installed got its 450 blocks and none of its 69 biomes. It now reads what those mods
  registered and folds them into the world. Measured with BoP installed: 113 biomes offered, 86 of them
  actually appearing. **On by default** — installing a biome mod is the intent; turning them off is the
  deliberate act (`world.useModdedBiomes`, or the Customize screen when such a mod is present). Costs
  nothing when you have no biome mods.

- **Modded biomes get ground they can win.** Two separate problems were measured, and both are fixed.
  Continentalness was scaled against extremes CityWorld's terrain never reaches, so it only ever
  emitted `-0.78..0.54` where every other axis spans `-1..1`; it now measures its own ends and uses the
  full range. That alone was not enough — most unreachable biomes overlapped our ranges on *every* axis
  and still lost, because the climate lookup picks the nearest point and TerraBlender's regions field
  vanilla's biomes as competitors. So `world.moddedBiomeShare` (default `0.35`, on the Customize
  screen) reserves a share of the map where the lookup runs with vanilla's points removed. Measured
  with BoP: **34 → 52 distinct modded biomes, 12.4% → 36.1% of ground**, with CityWorld still naming
  about two thirds. `0.0` restores the previous behaviour exactly.

- **The last few biome-mod biomes get a route to the ground.** With Biomes O' Plenty installed, 54 of
  its 59 biomes already generated. Of the rest, `spider_nest` was fine (it is a cave-pool biome), and
  four never appeared for two different reasons. `bog`, `fungal_jungle` and `snowblossom_grove` lose
  the climate lookup everywhere — against vanilla, and against other modded biomes even at
  `moddedBiomeShare = 1.0` — so there is no gap to widen and no share that reaches them;
  **`#cityworld:surface_pool`** now hands a listed biome a share of cells outright. `gravel_beach` was
  never *asked* about: shores are decided from terrain, and the modded lookup is deliberately limited
  to land above the waterline, so **`#cityworld:shore_pool`** stands a variant in on ground already
  ruled a shore. Patches respect the temperature and humidity the biome declared for itself, so a bog
  will not turn up in a desert. Both tags are datapack-driven, so the next biome mod needs no code.

- **Biomes look like themselves.** CityWorld lays its own surface and never runs a biome's surface
  rules, so a biome whose identity *is* its ground generated as ordinary grass or sand — BoP's gravel
  beaches were sand, its volcanoes grass. Ground is now data-driven two ways: biome tags
  (`#cityworld:ground/gravel`, `/sand`, `/podzol`, `/coarse_dirt`, `/terracotta`, `/basalt`, `/mud`,
  `/stone`) for vanilla materials, and a **`cityworld:ground` data map** for anything else — which is
  what lets BoP's `lush_desert` get its own orange sand, `wasteland` its dried salt and
  `origin_valley` its own grass, rather than a vanilla stand-in. Mappings came from BoP's own surface
  rules, not guesswork. A pack can add or override any of it.

- **Three vanilla biomes were wrong too**, in every world, mods or not: `old_growth_pine_taiga` and
  `old_growth_spruce_taiga` now get their **podzol** floor, `mangrove_swamp` its **mud**, and `grove`
  its snow dusting — a grove is a snowy forest at ordinary height, so it fell between the biome list
  and the elevation-based snow cap and got neither.

- **Biomes O' Plenty's cave biomes join the cave pool** — glowing grotto, crystalline chasm and
  spider nest turn up underground alongside the vanilla four. Shipped inert, so it does nothing unless
  BoP is installed. (Fungal jungle was in this list and has been taken out: it is a *surface* biome —
  its features are placed on the heightmap — so underground it generated bare stone.)

- **Bigger biome regions by default.** `world.biomeScale` now defaults to `1.5` rather than `1.0` —
  regions you can walk across rather than change three times on the way to the shops. The Customize
  labels moved with it, so "Default" names the step the setting actually starts on.

- **Worlds are warmer, and ice caps mean something.** Across a dozen worlds the world read cold — snowy
  biomes *and* iced peaks everywhere, and little desert. Two causes: the temperature field sat neutral,
  and **the MODERN ice cap was purely a matter of height**, so every mountain iced over even standing in
  a desert. The ice line now rises with temperature, so caps belong to cold places rather than to all
  high places; and `world.climateWarmth` (default `0.25`, on the Customize screen too) leans the whole
  field warm — about 17% — without narrowing its range, so frozen peaks and deserts both still happen.

- **Farm fields are a tag, so mods can grow in them.** Crops come from `#cityworld:farm/crops` and
  flowers from `#cityworld:farm/flowers` (with `#cityworld:farm/tall_flowers` for the tall fields),
  each drawn per field so a field still reads as *a field of something*. Ships Farmer's Delight and
  Biomes O' Plenty entries marked optional, so they cost nothing until those mods are installed.
  **Two-block crops work**: BoP's barley is a `half=lower`/`half=upper` plant rather than an aged crop,
  so the planter checks for that and places both halves — which means any modded tall crop works, not
  just barley. Every vanilla flower is in the pool now, tall ones included.

- **Farms look like farms.** The crop mix was an even split, which put tilled fields — the thing a farm
  is *for* — at 11.5% of farm lots, behind trees, flowers, ground crops, pasture and grass, while
  fallow and ferns held ground that reads as empty from the air. The MODERN pools are now weighted:
  **tilled 27.3%, pasture 22.7%, ground crops 14.1%, trees 12.7%, flowers 10.2%, grass 8.4%, fallow
  4.7%** — measured over 3,074 farm lots, not eyeballed. Each climate keeps its character: potatoes
  and beets in the cold, cane and melons in the jungle, cactus in the desert.

- **Every bare container has themed loot**, with a modder seam. Hospital, nightstand, shop, pond and
  the three vault rooms each get their own table, and each has an empty `_extra` companion table that
  a datapack can fill without touching CityWorld's own — so a gun mod can drop ammo into nightstands
  and rifles into the vault armoury.

- **Permission nodes for every command.** CityWorld gated purely on operator level, so a permissions
  manager could not grant or deny any of it — and op is all-or-nothing: handing a moderator
  `/cityfind` also handed them `/cityschem`, which writes blocks, and `/cityexport`, which writes
  files. Five nodes now split them up: `cityworld.info` (default everyone), `cityworld.teleport`,
  `cityworld.find`, `cityworld.schematic` and `cityworld.export` (default operators). Works with
  LuckPerms, SableCraft Standards' `/rank`, or nothing at all — **with no permissions manager
  installed the behaviour is exactly as before**, since each node's default is the old op check. The
  console keeps working regardless. See [`NODES.md`](NODES.md).

- **You choose who decorates the wild.** On MODERN/APOCALYPSE, wild land was getting vanilla's biome
  features *and* CityWorld's cover, with no way to change it — which is why wild forests read lush.
  `world.wildDecoration` (and a "Wild plants" picker on the Customize screen) now takes `BOTH` (the
  default, unchanged), `CITYWORLD` for CityWorld's cover alone, or `VANILLA` to hand the wild over
  entirely — which is the interesting one if you have a biome mod installed, since it lets that mod's
  own plants and trees stand on their own.

- **26.2's cinnabar and sulfur build with the rest.** Both new stone families join the MODERN and
  APOCALYPSE decorative palette, so cities on Minecraft 26.2 grow deep-red cinnabar and yellow sulfur
  buildings alongside the blackstone and copper ones. They are warm colours in a palette that was
  short of them. Stone buildings do not become any *more* common — the palette just has more stones in
  it. On earlier Minecraft versions the entries are simply absent.

- **Palettes document how to take a block out**, not just how to add one. NeoForge tags support a
  `remove` list, so a datapack can drop a single block — the sulfur, say — without replacing the whole
  palette. See PALETTES.md.

### Fixed

- **`/cwlocate` finds every biome the world has.** It searched CityWorld's own biome matrix rather
  than the biome source, so biome-mod biomes, the surface/shore pools and cave biomes were invisible
  to it — vanilla's `/locate biome` could find them and CityWorld's could not. It now asks the same
  lookup the world generates from (and unlike vanilla's, it teleports).

- **Wild plants are vanilla's on MODERN and APOCALYPSE.** Running CityWorld's cover *and* vanilla's
  biome features doubled the planting and read as unnaturally lush. Vanilla's pass is also the half a
  biome mod extends, so on the modern styles it is the one worth keeping. Still switchable to `BOTH`
  or `CITYWORLD` per world.

- **The F3 readout fits on screen.** The level line was running past the edge; it is two lines now.

## 5.2.0

### Added

- **The End is reachable again — strongholds generate.** CityWorld suppressed every vanilla structure
  so it could own the chunk, and that quietly took strongholds with it: no stronghold means no End
  portal, so eyes of ender had nothing to find and a CityWorld world could not be finished by normal
  play. Strongholds are back, on vanilla's own ring placement, so `/locate` and eyes of ender agree
  with where they actually are.
- **Trial chambers and ancient cities generate too.** Which vanilla structures a world keeps is the
  block tag `#cityworld:allowed`, so a datapack can widen it — including to a structure from another
  mod — without touching the mod.
- **Real cave biomes underground: lush, dripstone and deep dark** — and **sulfur caves on Minecraft
  26.2**. They come in patches rather than filling the whole underground, so they stay a find. Each
  one decorates itself the way it does in a vanilla world: moss and glow berries, dripstone clusters,
  sculk, sulfur and cinnabar veins. Which biomes are in the pool is the tag `#cityworld:cave_pool`,
  so a modded cave biome can join it from a datapack.
- **Biome varies with depth, not just position.** The biome map is three-dimensional now, which is
  what lets cave biomes exist at all — and, as a side effect, what let ancient cities work, since
  vanilla only places them in deep dark.
- **The underground is tunable from a datapack** — a new `caves` settings group controls how big a
  cavern an ancient city gets, how far below the surface cave patches start, and the size, rarity and
  depth band of every cave type. Empty means the shipped defaults. See the configuration docs.

### Changed

- **Underground mob spawning differs where a cave biome landed.** Cave biomes carry their own spawn
  lists — thinner than open caves, and the deep dark carries none at all, plus wardens. That is the
  point of having real cave biomes rather than cave-shaped decoration, but it is a genuine gameplay
  change and not only a cosmetic one.
- **Vanilla structures can generate under a city.** A trial chamber may cut into a basement or a
  sewer. Ancient cities sit far below both (they top out around y −10, where cisterns bottom out at
  y 49), so those meet only the mine networks — which reads rather well, as though the miners downed
  tools when they broke through.

## 5.1.0

### Added

- **CityWorld runs on Minecraft 26.1 and 26.2** as well as 1.21.11. Minecraft moved to quarterly
  calendar releases, so the mod is now built and tested against several versions at once. Jars carry
  the version they are for — `cityworld-5.1.0+mc26.2.jar` — so there is no guessing which is which.
- **The mod has its icon and its own links in the mod list.** It previously showed no logo, and its
  home and issue links still pointed at the original author's pages — so bug reports would have gone
  to someone who cannot fix them. Issues now point at this fork's GitHub tracker.

### Fixed

- **26.2's block changes are absorbed without any visible difference.** 26.2 stopped declaring dyed
  blocks and copper as individual blocks — 145 of the blocks CityWorld builds with, including every
  colour of wool, terracotta, concrete, stained glass and beds, plus the whole copper family. Cities
  look exactly as they did; a given seed still produces the same city on every supported version.

## 5.0.3

### Added

- **Building palettes are block tags now, so new blocks join them on their own.** The palettes used
  to be runs of hand-written constants, which is why CityWorld was still building houses out of the
  six 1.14 wood types. Eight of them — planks, wool, terracotta, glazed terracotta, concrete,
  concrete powder, stained glass and the MODERN decorative stones — now resolve from
  `cityworld:build/*` block tags at world creation. Planks went from six woods to **twelve** the day
  this landed (pale oak, cherry, mangrove, bamboo, crimson and warped join the palette), and wool
  from ten colours to all sixteen.
- **Modded blocks arrive the same way.** A mod that tags its blocks conventionally — planks in
  `#minecraft:planks`, stone in `#c:stones` — starts showing up in cities as soon as it is installed,
  with no patch and no compatibility pack. For mods that don't tag their blocks, or for putting a
  mod's blocks somewhere they wouldn't naturally go, a datapack can extend any palette directly. See
  the new `PALETTES.md`.

### Changed

- **Palette odds are unchanged despite the wider contents.** Each tag occupies exactly the number of
  slots the constants it replaced did, so wooden houses are no more common than in 5.0.2 — only
  *which* wood varies. Without this a twelve-block planks tag would have doubled wood's share of
  every wall in the world, and a modpack with thirty wood types would have drowned the palette
  entirely.
- Palettes that are a curated look rather than "all of a family" are deliberately left as fixed
  lists: the muted greyscale of unfinished buildings, the pale civic palette of government offices,
  and the ordered road and maze lists.

> Because the palettes are wider, a seed generates slightly different **materials** than it did on
> 5.0.2. The terrain and city layout are unchanged, and existing chunks never regenerate.

## 5.0.2

### Changed (from a full review of the announce feature before release)

- **Announcements are per-world and curated.** Chat goes to the players in the world the landmark
  generated in (was: the whole server, with coordinates meaningless in other dimensions). And only
  the genuine rares announce by default — vaults, zoos, biodomes, hospitals, airships, saucers and
  flagged schematics; a new `world.announcedLandmarks` datapack list lets a server widen or narrow
  the set (castle, oil platform, radio tower, mine entrance, campground, fish pond and more are
  available keys). Previously every `reportLocation` call site would have hit chat: fish ponds,
  shacks, campgrounds, and every hospital department separately.
- **Vault road tunnels no longer announce.** Each road chunk through a vault was announcing its own
  hash as a different "Vault N" — several contradictory lines for one vault, none matching the number
  in the lobby. The entrance chunk's announcement is the only one now.
- **`/cityfind` understands titles.** It now matches and displays the `.yml` `Title`, so the name a
  player reads in chat ("The Statue of Liberty") is findable — previously only the raw file name
  ("liberty") matched, and results printed the file name.
- **Sidecar `.yml` values may be quoted anywhere.** Quoting was only honoured on `Title`, so ordinary
  YAML habits like `Decayable: "true"` silently parsed as *false*. Quoting (and inline `#` comments)
  now work on every key.
- **`.nbt` drop-ins no longer stamp recorded air.** A structure-block export records explicit air for
  its whole bounding box; placing one carved an air cuboid into the surrounding terrain, unlike every
  other format. Recorded air is now stripped unless the sidecar sets `KeepAir: true`, matching
  `.schematic`/`.schem`/`.litematic`.
- **Customize screen fixes.** Cycling the Style no longer silently resets the groups the screen has
  no widgets for (city radius, naming lists, mob bags) back to defaults — a datapack's custom values
  survive the cycle. The floors picker now always shows exactly the value that will save (an
  out-of-range datapack value used to display snapped but save raw), and its button no longer reads
  "…floors: 24 floors".

### Added

- **Landmark announcements.** A new `world.broadcastSpecialPlaces` setting (off by default) announces
  landmarks in chat as they generate — "Castle generated near 1520, -340" — to everyone on the
  server. Upstream had this and the port had never implemented it. The same events are always
  written to the debug log either way, so turning it off loses nothing but the chat.
- **Schematics can announce themselves.** The `.yml` sidecar's `BroadcastLocation` key was being
  parsed but never acted on; it now works, and fires once per building rather than once per chunk of
  its footprint. It needs the world's `broadcastSpecialPlaces` on as well.
- **`Title:` in schematic `.yml`.** Announcements previously could only use a schematic's filename,
  so `winchester.schematic` announced as "winchester". A title lets it read "The Winchester Tavern".
  Defaults to the filename, so a catalog already named nicely needs no change.
- **Seven bundled landmarks now announce themselves**, with proper names: the Statue of Liberty,
  Midwich, the Spiritwind Monument, the Dragon Statue, the Old Water Tower, the Hedge Maze and the
  Great Pagoda. Previously exactly one schematic was flagged to announce and it had no title, so it
  would have said "liberty". Only distinctive landmarks were picked — the common flavour buildings
  stay quiet.
- **The Statue of Liberty is copper now.** The build predates copper, so its skin was 13,563 light
  blue wool blocks. Converted to a vanilla `.nbt` structure with the wool remapped to weathered
  copper; every other block carries over unchanged.
- **Bundled schematics may now ship in any supported format.** The bundled index only accepted legacy
  `.schematic`, even though drop-in schematics could be `.schem`, `.litematic` or `.nbt` — which
  meant no bundled build could use a block newer than 1.12.
- **A Max building floors picker** in the single-player Customize screen (World section). The setting
  existed and worked from a datapack, but there was no UI control for it. Offers 8–60 floors; a
  hand-edited value in between displays as the nearest and is only overwritten if you turn the dial.

### Changed

- **The vault lobby got its Fallout glow-up.** The blast door is now a proper cog: a 10-block toothed
  steel gear — gray plate body, copper cross-spokes and hub, iron rim, eight gear teeth — with a
  hazard-striped doorway "rolled open" through the bottom, striped threshold, chain-and-grate winch
  machinery overhead, and VAULT-number wall signs flanking the opening. The old door was also centred
  half a block off the corridor (odd-width design against a 2-wide corridor); the gear is even-width
  and lines up exactly. The lobby itself gains an overseer's control console, a locker row (barrels
  and an anvil), and copper air vents let into the walls.

### Fixed

- **The vault's surface hut stood metres above the hillside.** Its floor height came from the cached
  base-terrain height plus a fudge, which overshoots on slopes — leaving a concrete stalk with a door
  in the air. It now scans the actual placed terrain at the door column and sits at real grade, with
  a deeper foundation skirt for the downhill side.
- **Lightning rods stood on moss carpet.** The rooftop-rod pass ran after overgrowth and stopped its
  downward scan at the first non-empty block — which, on a reclaimed roof, was the moss carpet or
  leaf litter lying on it, so the rod sat a notch above the roof looking like it floated. The pass
  now runs before overgrowth (the rod is part of the building, and the greenery creeps around it),
  and its scan requires a solid, load-bearing top face, so loose cover can't be mistaken for a roof
  either way.

## 5.0.1

### Fixed

- **Overgrowth debris was all identical.** Leaf litter and pink petals are segmented blocks whose
  default state is always one segment facing north, so every scrap of fallen-leaf debris was the same
  tile in the same orientation. Segment count and facing are now rolled per placement, so a littered
  floor reads as scattered rather than tiled.
- **Azaleas grew in thickets.** Two separate causes, both fixed:
  - The lush-cave surface tell ran per chunk with 6–10 attempts in each, but a lush region spans
    roughly 25 chunks — so a single patch could stack up hundreds of azaleas. Most lush chunks now
    get none, and the rest get one or two.
  - Azalea and flowering azalea together made up 10% of the overgrowth ground-cover pool. Their
    silhouette is loud and distinctive, so one in ten reclaimed surfaces wearing one read as a
    thicket (most visible on APOCALYPSE with overgrowth on).

### Changed

- **Overgrowth shrubs now match the local woodland.** The slot the azaleas held is filled with a
  persistent leaf block of the biome's own tree species — spruce in taiga and groves, birch in birch
  forest, jungle, acacia in savanna, dark oak, pale oak in the pale garden, mangrove, cherry in a
  cherry grove, oak everywhere else. Being `persistent`, they never decay away after placing.
  Azalea foliage is kept for flower forest and meadow, where a flowering shrub actually belongs.
- **More variety in the ground clutter.** Modern vegetation joins the pool: wildflowers, plain
  bushes, feral sweet-berry bushes (grown, not bare sprigs), dry grass, and — at about 1% — a
  firefly bush, for a rare glow in the ruins. Roads pick up wildflowers, dry grass and dead bushes
  alongside the existing light dusting.

### Housekeeping

- Version bumped to **5.0.1** and the `-beta` tag dropped.
- 21 screenshots added to the README.
- CurseForge description now links to
  [sablecraft.co.uk/cityworld-reforged](https://sablecraft.co.uk/cityworld-reforged/) for the
  configuration and command deep dives.

## 5.0.0

First public release of the NeoForge port — a full port of the original Bukkit/Spigot CityWorld
plugin to Minecraft 1.21.11 / NeoForge 21.11.42.

- Procedural cities: roads with street-name signs, sidewalks, roundabouts, bridges, tunnels,
  furnished buildings from houses to highrises, municipal/industrial/farm districts, parks with zoos
  and biodomes.
- Underground: mine networks with lift shafts, sewers, bunkers, basements, cisterns, loot and
  spawners; an APOCALYPSE-only Fallout-style vault.
- Nature: CityWorld's own vendored terrain noise extended to the `-64..319` world, winding cave
  tunnels, lush cave patches, basalt-lined lava pools, a CityWorld-aware biome source.
- Inhabitants: named villagers employed at their shop's trade, animals, sea life, hostiles.
- 13 world styles, ~100 per-world settings delivered as a datapack, an in-game Customize screen, and
  the `/cityinfo`, `/cityworld`, `/cityschem`, `/cityfind`, `/cityexport` and `/cwlocate` commands.
- Custom schematics in `.schematic`, `.schem`, `.litematic` and `.nbt`.
