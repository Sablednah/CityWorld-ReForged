# Rooms as data — a plan (not built)

From GitHub issue #11 ("data-driven room templates (longer-term)"), and the owner's note that it "pairs well with
per-mod layouts". Written 2026-12-06 after the stair/door keep-out was fixed in 7.4.0. Nothing here is built.

## What there is today

- **Grid rooms.** `FinishedBuildingLot.drawInteriorRoomsGrid` cuts a floor into rooms of three by three cells, and
  `drawInteriorRoom` hands each one to a `RoomProvider` (`Plugins/RoomProvider.java`: a list of `PlatRoom`s, one
  picked by the lot's dice). The rooms are about fifty Java classes in `Rooms/`, such as `DeskCubbyRoom`,
  `LibraryDoubleRoom`, `LoungeTVRoom`, `MeetingForSixRoom` and `StorageStacksRoom`. Each gets a box (x, y, z, width,
  height, depth) and the side its wall is on.
- **The second pass.** `sweepBareFloor` dresses whatever floor is left: 3 by 3 vignettes, a seat with a side table,
  then single cells and wall decoration (`Support/Furniture`).
- **Houses** furnish by room role in `Plugins/StructureOnGroundProvider` (bedroom, kitchen, bathroom and so on),
  through `Furniture`.
- **Already data:** what a room is furnished WITH. The furniture pools (`#cityworld:furniture/<role>`,
  `decor/*`, `shop/*`) and the furniture map (`facingOffset`, `layout`, `props`, `vary`, `reconnect`, `top`,
  `spread`) say which blocks and how each one stands. Fantasy's Furniture sets share one vocabulary
  (`cityworld/furniture_vocabulary/`), and Yuushya is one generated table (`scripts/gen_yuushya_tags.py`).
- **Already data, from 7.4:** building kinds (`BUILDINGS.md`) name their furnishers. A pyramid's tiers name
  `cityworld:lobby`, `desk_rows` and `boardroom`, laid out over a whole tier. Those names are code, not files.
- **The keep-out (7.4.0):** `BuildingLot.keepOut` marks the stairs (with the head of the flight from below) and
  every door's way through. `Furniture.keepingClear` hands it to the shared furnishers. A room class does not read
  it yet: what a room draws before its doors are cut is cleared from the doorway afterwards
  (`FinishedBuildingLot.clearForDoorway`).

## What "per-mod layouts" adds

A furniture mod's pieces look right only in that mod's own arrangement: a Yuushya kitchen is a counter run with its
gas stove, hood and refrigerator, and a Fantasy's bedroom is its bed, its nightstands and its wardrobe. Today
CityWorld's own arrangement takes one piece from each pool. A room file lets a mod (or a pack, or CityWorld itself)
say "this room, in these blocks, like this", only when that mod is installed.

## The plan

**A registry `cityworld:room`** (datapack JSON, `data/<ns>/cityworld/room/<name>.json`), bound at level load as
`cityworld:building` is:

```json
{
  "neoforge:conditions": [{ "type": "neoforge:mod_loaded", "modid": "yuushya" }],
  "for": ["office", "library", "house/kitchen"],
  "size": [3, 3],
  "weight": 2,
  "looks": [], "styles": [], "districts": [],
  "template": "yuushya_rooms:office_corner",
  "pieces": [
    { "pool": "cityworld:furniture/desk", "at": "wall", "facing": "into_room" },
    { "block": "yuushya:office_chair_black", "at": [1, 0, 1], "facing": "toward:desk" },
    { "pool": "cityworld:decor/rug", "at": "middle" }
  ],
  "keep_clear": [[1, 0, 0]]
}
```

- `for` names what the room can stand in: a grid room of a building's floor (`office`, `library`, `storage`,
  `lounge`, `meeting`, the families `Rooms/` already has), a house room by role (`house/kitchen`), or a building
  kind's named plan (`cityworld:lobby`). Each existing `PlatRoom` class becomes the built-in entry of its family, so
  a pack can add to a family, outweigh it, or `remove` it.
- `size` is the box in cells; a file is offered only to rooms it fits. It turns with the room's wall side.
- **Either** `template` (a structure `.nbt`, pasted turned to the wall, through the same paste processors as
  schematics: substitutes, palettes, fit-outs, the stand-ins) **or** `pieces` (a short list of "this pool or this
  block, there, facing so"), or both. `pieces` keeps a room in step with whatever furniture mod is installed. A
  template is what an exact arrangement in one mod's blocks needs.
- **The keep-out decides, not the dice.** Before placing, every solid cell of the template (or each piece) is
  checked against `keepOut` and against cells already taken. A room that does not fit is skipped and the next one is
  tried, ending with the procedural room. `keep_clear` adds cells the room keeps clear for itself (in front of a
  wardrobe's doors).
- Which room is chosen comes from the room's own position, in a dice stream of its own (`PlatLot.phaseDice`, the
  6.9 rule). Installing a room pack must not move anything else in the city.

## Order of work

1. **Doors before rooms.** Cut the interior doors from the walls before the grid rooms are drawn (the walls are
   drawn with the rooms today, in the style switch), so every room sees its doors in `keepOut`. `clearForDoorway`
   then becomes a safety net.
2. **The registry and `pieces`**, with the existing room classes as built-in entries. That is the first change a
   pack can use. Measure: the same seed with no room files must build the same city.
3. **`template`**, through the schematic paste path.
4. **Per-mod room sets.** Yuushya's rooms from its own structures are out: its assets are CC BY-NC-SA, which a GPL jar
   cannot carry (`YUUSHYA-INVENTORY.md`). They would be our own arrangements of its blocks, generated from the table
   as its pools are. The Fantasy's vocabulary can name a set's bedroom the same way.
5. **Settings** (the constants rule): `interiors.clutter` (the second pass's share, 1 = as now), and
   `interiors.roomFiles` on/off.

## Open questions for the owner

- Do room files apply to worlds made before they were installed? The plan says yes: it only changes rooms not yet
  generated, as any pool change does.
- `for` names: keep the Java families' names (`office`, `storage` ...) or start a fresh vocabulary.
- Whether the reporter of issue #11 (who offered a PR) is asked to help with step 2.
