"""Doomsday Decoration (`doomsday_decoration`): Forge 1.20.1 and NeoForge 1.21.1, the same 1,144 ids (issue #13).

Measured from its models (unrotated variant `facing=north`): a chair's, a sofa's and a toilet's back, a locker's,
a basin's and a notice's wall are on the SOUTH side, and a car's bonnet tapers to the NORTH: `facing` is the way a
piece fronts, offset 0.

Most of its pieces are ONE block whose model fills more than its cell (a fridge two cells high, a cabinet two wide
and two high, a bed two long): each names the cells it fills (`room`), so it stands only where they are free.

Its cars are a front block and a rear block, each a model three cells round its own block (x and z -16..32 px):
the rear stands THREE cells behind the front. A car is three wide and six long. ⚠ The two halves do not face the
same way: a front's `facing` is its NOSE and a rear's is its TAIL (measured: every rear's boot is on the north
side at `facing=north`, and so is every front's bonnet), so the rear is turned 180 (`turn`). Stood both one way,
the boot is inside the cabin (the screenshot rig's first car pictures, 2026-12-10).

A pickup's bed and a station wagon's back are REAR halves too, not cars: a pickup is a jeep's front with
`<colour>pickuptruck` behind it, an estate a sedan's front with `<colour>stationwagon` (or `greentravelcar`,
`greywagon`). A block has one layout, and the fronts already have their own rears, so these are written from
the REAR: the piece is the rear block and the front is its part, three cells behind and turned. Such a car
stands tail first (reversed into its bay).

The mod gives each half the solid cells it needs by itself, a little after it is placed
(`VehicleDecoBlock.randomTick` -> `addCollisionHelpers`), and takes a `room` cell for one.

Three kinds of thing here:
  * furniture and props for any world (chairs, lockers, fridges, televisions, office clutter);
  * the grim pools, which only an Apocalypse world draws (blood, remains, shards, notices);
  * street things by spawn file: wrecks, sandbags, drums and bodies for Apocalypse (`styles`), and a few for any
    city (a hydrant, a phone box, a motorbike).

⚠ Thirty-five blocks stand ONE CELL ABOVE the floor they are on: the mod's own item places them a cell up
(`RaisedBlockItem`), and their models begin at y -16. They are the ambulance's box and doors (`ambulance_2`, `_3`),
every hummer block, the `airdrop`, the four vending machines and the portable toilet (`wc`). Here such a block
holds the cell under it (`room` with up -1), a spawn file stands it with `"lift": 1` and a room file in a cell one up.

A hummer is THREE blocks of its nine: the front (`_1`), a cabin (`_2` plain, `_4` with a gun hatch, `_6`, `_8`)
three cells behind it and a back (`_3`, `_5`, `_7` closed, `_9` a pickup's bed) five behind, none of them turned.

Not used: its ~390 building blocks (bricks, tiles, stairs, walls, doors: they are a builder's, not furniture);
the gun mounts for a vehicle's roof; `atm` in the cash machine pool (two cells high on the floor: CityWorld's cash
machines stand on a pedestal; a ruin has it on its pavements); the desks and cabinets drawn across a neighbour's
cell AND out of their front (`desk`, `cabinet_2`, `cabinet_3`); the warehouse racking two cells wide and high
(`shelf`: the crate pool is drawn a cell at a time); the escalators; its joke blocks.
"""
from furniture_table import Mod, Pick, Part, picks, each

UP = [(0, 1, 0)]                                   # two cells high
BESIDE = [(-1, 0, 0)]                              # two wide: the cell on its left as you look at it
BESIDE_UP = [(-1, 0, 0), (0, 1, 0), (-1, 1, 0)]    # two wide and two high
BEHIND = [(0, 0, 1)]                               # two long: the cell behind
SIDES = [(-1, 0, 0), (1, 0, 0)]                    # three wide
# a car's cells on the ground beside and behind its two blocks; the row in front of its nose is left free (a car
# park's bay ends at a verge, which the car's bumper overhangs)
HALF = [(-1, 0, 0), (1, 0, 0), (-1, 0, 1), (0, 0, 1), (1, 0, 1)]
CAR = HALF + [(-1, 0, 2), (0, 0, 2), (1, 0, 2), (-1, 0, 3), (1, 0, 3), (-1, 0, 4), (0, 0, 4), (1, 0, 4)]


def car(front, rear):
    return Pick(front, wide=True, room=CAR, parts=[Part(rear, back=3, turn=180)])


# an ambulance is three blocks: the cab, the box three cells behind it and the doors two behind that, the last
# two turned as every rear is (seen on the rig: the chevron doors look out of the back only when turned, and the
# box's side door is then on the kerb side). The box and the doors are raised blocks (see above): a cell up, their
# stripes meet the cab's and their wheels reach the road; on the road's own level the box was sunk to its axles.
AMBULANCE = Pick("ambulance_1", wide=True, room=CAR + [(0, 0, 3), (-1, 0, 5), (0, 0, 5), (1, 0, 5)],
                 parts=[Part("ambulance_2", up=1, back=3, turn=180), Part("ambulance_3", up=1, back=5, turn=180)])

# the ground a raised block three cells round stands over, a row at a time from under its nose
def ground(rows):
    return [(r, -1, b) for b in rows for r in (-1, 0, 1)]


def hummer(colour, cabin, back):
    return Pick(f"{colour}_hummer_1", wide=True, room=ground(range(0, 7)),
                parts=[Part(f"{colour}_hummer_{cabin}", back=3), Part(f"{colour}_hummer_{back}", back=5)])


HUMMERS = [hummer("green", 2, 3), hummer("khaki", 4, 5), hummer("white", 6, 7)]
LONG = [(0, 0, -1), (0, 0, 1)]                      # three long: the cell before it and the cell behind
RAISED = [(0, -1, 0)]                              # a raised block of one cell: the floor cell under it


def tail_first(rear, front):
    """a pickup or an estate: written from its rear half, the front three cells behind it"""
    return Pick(rear, wide=True, room=CAR, parts=[Part(front, back=3, turn=180)])


JEEPS = ["black", "blue", "brown", "green", "grey", "red", "white"]
VANS = ["black", "blue", "green", "grey", "red", "white", "yellow"]
# ⚠ In Doomsday Decoration 1.2.2 (both lines) ten rear halves are drawn in the clean white saloon's texture
# whatever their name says: their models take `custom/white_car2`, whose faces use texture `#1`, and set only
# `#0`. They are `rear{blue_,black,gray,green,khaki}sedan` and `discard{black,blue,grey,red,white}car_2`
# ("back of car says red but it's white", owner, 2026-12-10; measured by resolving every model's face textures).
# So the only saloons here are the red and the white, and the only wrecked ones the green and the khaki.
SEDANS = ["red", "white"]
PICKUPS = ["black", "blue", "brown", "green", "grey", "red", "white"]
WAGONS = ["black", "blue", "khaki", "red", "white"]

RUNNING = ([car(f"{c}_jeep_1", f"{c}_jeep_2") for c in JEEPS]
           + [car(f"{c}van_1", f"{c}van_2") for c in VANS]
           + [car(f"front{c}sedan", f"rear{c}sedan") for c in SEDANS]
           + [car("policecar_1", "policecar_2"), car("policecar_3", "policecar_4"), car("taxi_1", "taxi_2")]
           + [tail_first(f"{c}pickuptruck", f"{c}_jeep_1") for c in PICKUPS]
           + [tail_first(f"{c}stationwagon", "front_blue_sedan" if c == "blue" else f"front{c}sedan") for c in WAGONS]
           + [tail_first("greentravelcar", "frontgreensedan"), tail_first("greywagon", "frontgraysedan")])

WRECKS = ([car(f"discard{c}car_1", f"discard{c}car_2") for c in ("green", "khaki")]
          + [car(f"discard{c}jeep_1", f"discard{c}jeep_2") for c in ("black", "blue", "brown", "green", "grey", "red")]
          + [car(f"discard{c}van_1", f"discard{c}van_2") for c in ("black", "green", "grey", "white", "yellow")]
          + [car("discard_white_jeep_1", "discard_white_jeep_2"), car("discard_bluevan_1", "discard_bluevan_2"),
             car("discard_redvan_1", "discard_redvan_2"), car("discardpolicecar_1", "discardpolicecar_2"),
             car("discardpolicecar_3", "discardpolicecar_4")]
          + [tail_first(f"discard{c}pickuptruck", "discard_white_jeep_1" if c == "white" else f"discard{c}jeep_1")
             for c in PICKUPS]
          + [tail_first(f"discard{c}stationwagon", f"discard{c}car_1")
             for c in ("black", "blue", "green", "grey", "khaki", "red", "white")])

# The mod's remains are ten poses in three looks each (`remains_2`, `_22`, `_222`), and a pose says where it
# belongs. Measured from the models (`scripts/model_bounds.py`), a piece that faces north:
#   lying     2 (three cells by three), 3 (two by three), 5 and 9 (one by three): a road, a pavement, a floor
#   slumped   1 (its own blood on the wall behind it), 4, 6, 8, 10 and the two seated ones: their backs are at the
#             back of the cell, so they want a wall there ("some of the remains are posed as if they are slumped
#             against the wall - one even had a blood stain for the wall - so mid road it's floating blood",
#             owner, 2026-12-11)
#   hanging   7: nothing below a third of a block up, and two cells high: under a ceiling ("remains 7/77/777
#             are hanging - they're a ceiling decoration")
# A lying one holds the cells its model lies over, so on a slab pavement all of them are made whole under it and
# nothing else is stood through its legs.
def _looks(n):
    return [f"remains_{str(n) * k}" for k in (1, 2, 3)]


def _lying(weight=None):
    shapes = {2: [(r, 0, b) for r in (-1, 0, 1) for b in (-1, 0, 1) if (r, b) != (0, 0)],
              3: [(-1, 0, -1), (0, 0, -1), (-1, 0, 0), (-1, 0, 1), (0, 0, 1)],
              5: [(0, 0, -1), (0, 0, 1)],
              9: [(0, 0, -1), (0, 0, 1)]}
    return [Pick(b, wide=True, room=room, weight=weight) for n, room in shapes.items() for b in _looks(n)]


SLUMPED = ([Pick(b, wide=True) for n in (1, 4) for b in _looks(n)]
           + [Pick(b, wide=True, room=UP) for n in (6, 8) for b in _looks(n)]
           + [Pick("remains_10", wide=True, room=[(0, 1, 0), (0, 0, -1)]),
              Pick("remains_1010", wide=True, room=[(0, 1, 0), (0, 0, -1), (0, 1, -1)]),
              Pick("remains_101010", wide=True, room=UP)])
HANGING = [Pick(b, wide=True, room=UP) for b in _looks(7)]
RUIN = ["apocalypse"]
TOWN = ["lowrise", "midrise", "highrise", "shopping", "municipal", "industrial", "construction"]
COUNTRY = ["neighborhood", "farm", "park", "nature", "outland"]
BUILT = ["lowrise", "midrise", "highrise", "shopping", "municipal", "neighborhood"]


# a wreck needs three cells by six of whole roadway in one chunk (whole blocks under all of it: not a slab
# pavement, not a pothole), and clears the moss and litter where it stands. Measured on seed 8675309, a 17 by 17
# chunk Apocalypse probe: 28 wrecks at these odds, every one on the roadway. (Before it cleared the moss a ruin's
# road had no free place for one at all, and the few there were stood on the pavements.)
def wreck(block, odds):
    return {"block": f"doomsday_decoration:{block}[facing=*]", "at": "outdoors", "lots": ["road"], "styles": RUIN,
            "odds": odds, "count": 1}


# The partition desks are three blocks that never join: a back panel alone, one with a side panel on its right as
# you look at it (`_3`: x 0 to 2 when it faces north) and one with it on its left (`_2`). Each stood alone along a
# row, `_2` after `_2` was a run of desks with one side each and an open end ("not joining?", owner, 2026-12-10).
# So: the plain one alone (a row of it is one long bench), a pair closed at both ends, and a bench of three closed
# at both ends. A block has one layout, so each of the three anchors one of them; all are two cells high.
CUBICLES = [Pick("officepartitiondesk", room=UP),
            Pick("officepartitiondesk_2", room=[(0, 1, 0), (1, 1, 0)], parts=[Part("officepartitiondesk_3", right=1)]),
            Pick("officepartitiondesk_3", room=[(0, 1, 0), (-1, 1, 0), (-2, 1, 0)],
                 parts=[Part("officepartitiondesk", right=-1), Part("officepartitiondesk_2", right=-2)])]


def road(block, odds):
    """anywhere on a ruin's roads"""
    return {"block": block, "at": "outdoors", "lots": ["road"], "styles": RUIN, "odds": odds}


def across(block, band, row, odds):
    """a row of them across a ruin's street: from `band` cells in from the chunk's edge (the roadway is 3 to 12)"""
    return {"block": f"doomsday_decoration:{block}", "at": f"roadway:{band}", "styles": RUIN, "odds": odds, "row": row}


def on(pool, u, v=0, chance=1.0):
    """a thing on top of the bench in that cell (it stands only where the bench does)"""
    return {"pool": f"cityworld:{pool}", "cell": [u, 1, v], "facing": "out", "chance": chance, "required": False}


def bench(u, required=False):
    return {"pool": "cityworld:decor/lab_bench", "cell": [u, 0, 0], "facing": "out", "required": required}


def stood(block, at, **more):
    return dict({"block": f"doomsday_decoration:{block}", "at": at, "facing": "out", "required": False}, **more)


def strewn(pool, chance, count=1):
    return {"pool": f"cityworld:{pool}", "at": "any", "chance": chance, "count": count, "required": False}


# A laboratory: three benches along the wall with glassware and instruments on them, a suit, an incubator. In an
# Apocalypse world the same room after the outbreak: somebody on the floor, blood, a drip stand. ("a lot of lab
# equipment - what would make a great themed lab room is vaults - or even as an office-type research lab. a great
# piece to couple with remains, blood for an outbreak", owner, 2026-12-10.) A vault's rooms are five by five
# against the corridor's wall (`vault/lab`, `vault/armoury`, `vault/office`, `vault/quarters`).
# `chance`: a file's weight cannot be less than one of CityWorld's own rooms, and at weight 1 each these rooms were
# most of every office building (905 pieces of lab glass in a 17 by 17 chunk probe). A lab is a find, not a district.
LAB = [bench(1, required=True), bench(0), bench(2), on("decor/lab_machine", 1), on("decor/lab_glass", 0, chance=0.9),
       on("decor/lab_glass", 2, chance=0.9)]
# `blood_5` is a length of a trail of blood and `blood_6` the smear it ends in ("these blood patches are meant to be a
# trail. would look good to/from body - or leading to a door - blood 5 is the trail blood 6 the end of it", owner,
# 2026-12-11: each lay about alone as a patch). Read from the models: the strip runs the way the block faces, and
# the smear's wide end is at the side it faces, its point away: so a trail's blocks face back the way it came, which
# is how a `trail` turns them.
def trail(odds=1.0, least=2, most=4):
    return {"block": "doomsday_decoration:blood_5", "end": "doomsday_decoration:blood_6", "min": least, "max": most,
            "odds": odds}


def slumped(chance):
    """somebody against the room's wall, and half the time the trail they left getting there"""
    return {"pool": "cityworld:decor/remains_sat", "at": "wall", "facing": "out", "chance": chance, "required": False,
            "backed": True, "trail": trail(0.5)}


def hung(chance):
    """somebody hanging from the ceiling (`"at": "ceiling"`)"""
    return {"pool": "cityworld:decor/remains_hung", "at": "ceiling", "chance": chance, "required": False}


def suit(u, chance):
    """a protective suit on its hook: its bar is at the back of the cell, so it hangs on the wall ("hazmat suits
    have a bar on the back where they attach to wall - meant to be hanging on walls", owner, 2026-12-11). Written
    before the bench of the same cell, which then stands only where the suit does not."""
    return {"block": "doomsday_decoration:chemicalprotectiveclothing", "cell": [u, 0, 0], "facing": "out",
            "chance": chance, "required": False, "backed": True}


def bed(u, required=False):
    """a hospital bed with its head to the wall: the block is its foot, a cell out from the wall and looking away
    from it, and the pillow is in the cell behind ("hospital beds are wrong way round", owner, 2026-12-11: they
    lay feet to the wall)"""
    return {"block": "doomsday_decoration:medical_bed", "cell": [u, 0, 1], "facing": "out", "required": required,
            "backed": True}


OUTBREAK = [slumped(0.6), dict(strewn("decor/remains", 0.5), trail=trail(0.4)), strewn("decor/grim_floor", 0.8, 2),
            hung(0.15),
            stood("hangingbottlerod", "wall", chance=0.4)]
# The mod's petrol pump ("Gas Station") on the pump islands of CityWorld's three gas stations, where Immersive
# Vehicles' and Ultimate Car Mod's pumps go ("can we put the gas station blocks in gas stations schematics like the
# vehicle mod ones do", owner, 2026-12-11): the same cells as theirs, fronts away from the island, and the cells
# round them cleared as theirs are. The model is two cells high: the cell over it is held as the furniture map's
# layout holds it. Fit-outs apply in id order, and these sort before `iv_*` and `ucm_*`: with one of those mods
# installed too, its working pump stands there.
def pumps(schematic, cells, clear):
    blocks = []
    for (x, y, z), facing in cells:
        blocks.append({"pos": [x, y, z], "block": "doomsday_decoration:gasstation[facing=%s]" % facing})
        blocks.append({"pos": [x, y + 1, z], "block": "minecraft:light[level=0]"})
    return {"schematic": schematic, "blocks": blocks + [{"pos": list(c), "block": "minecraft:air"} for c in clear]}


FITOUTS = {
    "gas_stop": pumps("gas_stop",
                      [((x, 1, z), "west" if x == 7 else "east") for z in (6, 7, 11, 12, 19, 20, 24, 25) for x in (7, 8)],
                      [(x, y, z) for z in (6, 7, 11, 12, 19, 20, 24, 25) for x in (6, 9) for y in (1, 2, 3)]
                      + [(x, 3, z) for z in (6, 7, 11, 12, 19, 20, 24, 25) for x in (7, 8)]),
    "polar_gas": pumps("polar_gas", [((1, 1, 3), "east"), ((1, 1, 12), "east"), ((7, 1, 3), "west"), ((7, 1, 12), "east")],
                       [(x, 2, z) for x in (1, 7) for z in (2, 4, 11, 13)]),
    "g45station": pumps("G45station", [((6, 1, 7), "west"), ((7, 1, 7), "east"), ((6, 1, 8), "west"), ((7, 1, 8), "east")],
                        [(5, 1, 7), (8, 1, 7), (5, 1, 8), (8, 1, 8)]),
}
OFFICES = ["office", "office/private", "civic/office", "school", "business", "bunker"]
ROOMS = {
    "research_lab": {"for": OFFICES, "weight": 1, "chance": 0.25, "size": [3, 2], "pieces": [suit(2, 0.5)] + LAB + [
        {"pool": "cityworld:furniture/chair", "cell": [1, 0, 1], "facing": "wall", "chance": 0.6, "required": False}]},
    "outbreak_lab": {"for": OFFICES + ["flat"], "weight": 1, "chance": 0.5, "size": [3, 2], "styles": RUIN,
                     "pieces": [suit(2, 0.7)] + LAB + OUTBREAK},
    # a room nobody left: somebody against the wall, what they dropped, and now and then somebody on a rope
    "last_room": {"for": OFFICES + ["flat", "civic", "cafe"], "weight": 1, "chance": 0.3, "size": [3, 2],
                  "styles": RUIN, "pieces": [
        dict(slumped(1.0), required=True), slumped(0.3), strewn("decor/grim_floor", 0.9, 3),
        strewn("decor/remains", 0.4), hung(0.3),
        {"pool": "cityworld:furniture/chair", "at": "front", "facing": "left", "chance": 0.5, "required": False}]},
    "quarantine": {"for": ["flat", "civic", "school", "office/private", "bunker"], "weight": 1, "chance": 0.4,
                   "size": [3, 2], "styles": RUIN, "pieces": [
        bed(0, required=True), bed(2), stood("hangingbottlerod", "wall"),
        stood("chemicalprotectiveclothing", "wall", chance=0.6, backed=True),
        stood("stretcher", "any", chance=0.4), stood("bodybag", "any", chance=0.5),
        strewn("decor/sick_bay", 0.6), strewn("decor/grim_floor", 0.8, 2)]},
    "server_room": {"for": ["office", "office/private", "civic/office", "business", "bunker"], "weight": 1,
                    "chance": 0.2, "size": [3, 2], "pieces": [
        {"block": "doomsday_decoration:theserver", "cell": [0, 0, 0], "facing": "out", "required": True},
        {"block": "doomsday_decoration:theserver", "cell": [1, 0, 0], "facing": "out", "required": False},
        {"block": "doomsday_decoration:theserver", "cell": [2, 0, 0], "facing": "out", "chance": 0.6, "required": False},
        stood("host", "side", chance=0.7), stood("fan", "any", chance=0.4)]},
    "break_room": {"for": ["office/lounge", "office", "cafe", "civic/office"], "weight": 1, "chance": 0.3,
                   "size": [3, 2], "pieces": [
        # (a vending machine is a raised block: it stands in the cell above the floor's. And it is wider than
        # its cell, so it holds the cells either side: the middle of the wall)
        {"pool": "cityworld:decor/vending_machine", "cell": [1, 1, 0], "facing": "out", "required": True},
        {"pool": "cityworld:decor/lab_bench", "cell": [2, 0, 1], "facing": "left", "required": False},
        {"pool": "cityworld:decor/break_room", "cell": [2, 1, 1], "facing": "left", "required": False},
        stood("waterdispenser", "side"),
        {"pool": "cityworld:furniture/table", "at": "front", "required": False},
        {"pool": "cityworld:furniture/chair", "at": "front", "facing": "left", "required": False}]},
    "arcade": {"for": ["cafe", "office/lounge"], "weight": 1, "chance": 0.4, "size": [3, 2], "pieces": [
        {"pool": "cityworld:decor/arcade", "cell": [0, 0, 0], "facing": "out", "required": True},
        {"pool": "cityworld:decor/arcade", "cell": [1, 0, 0], "facing": "out", "required": False},
        {"pool": "cityworld:decor/arcade", "cell": [2, 0, 0], "facing": "out", "chance": 0.7, "required": False}]},
    # ---- a vault's rooms (a vault is an Apocalypse world's, so its laboratory is the outbreak's)
    "vault_lab": {"for": ["vault/lab"], "weight": 6, "size": [5, 3], "pieces": LAB + [
        stood("insulationcabinet", "wall"), stood("chemicalprotectiveclothing", "wall", count=2, backed=True),
        stood("theserver", "side", chance=0.5), stood("safe", "corner", chance=0.4)] + OUTBREAK},
    "vault_armoury": {"for": ["vault/armoury"], "weight": 3, "size": [5, 3], "pieces": [
        {"pool": "cityworld:decor/weapon_rack", "at": "wall", "facing": "out", "count": 2, "required": True,
         "backed": True},
        {"block": "doomsday_decoration:weaponbox", "at": "side", "count": 2, "required": False},
        {"block": "doomsday_decoration:acrate", "at": "any", "count": 2, "required": False},
        strewn("decor/military", 0.9, 3), stood("mortar", "any", chance=0.3)]},
    "vault_servers": {"for": ["vault/office"], "weight": 2, "size": [5, 3], "pieces": [
        {"block": "doomsday_decoration:theserver", "at": "wall", "facing": "out", "count": 3, "required": True},
        bench(1), on("furniture/computer", 1),
        {"pool": "cityworld:furniture/chair", "cell": [1, 0, 1], "facing": "wall", "required": False},
        stood("host", "side", count=2), stood("safe", "corner", chance=0.5), strewn("decor/remains", 0.3)]},
    "vault_sick_bay": {"for": ["vault/quarters"], "weight": 1, "size": [5, 3], "pieces": [
        bed(0, required=True), bed(2), bed(4), stood("hangingbottlerod", "wall", count=2),
        stood("chemicalprotectiveclothing", "wall", backed=True),
        stood("stretcher", "any", chance=0.6), stood("bodybag", "any", chance=0.6),
        strewn("decor/sick_bay", 0.8, 2), slumped(0.4), strewn("decor/remains", 0.4),
        strewn("decor/grim_floor", 0.7, 2)]},
}

MOD = Mod(
    "doomsday_decoration", "Doomsday Decoration", offset=0,
    alone={"parts": "0"},
    table={
        # ---- rooms, any world
        "furniture/chair": picks(["chair", "office_chair", "classroomchairs", "plasticchair", "bench"])
                           + [Pick("foldingchair", room=UP)],
        "furniture/sofa": picks(["sofa"]) + [Pick("sofa_2", room=SIDES)],
        "furniture/table": picks(["table"]),
        "furniture/desk": picks(["classroomdesk"]) + CUBICLES,
        # (the office drawers are a block and a half high: they hold the cell over them, or what is stood on a
        # drawer stands in their top: "one of the office drawers is 1.5 block high model - so things on the 1.5
        # one clip", owner, 2026-12-11)
        "furniture/drawer": picks(["metaldrawer", "metaldrawer_2", "woodendrawer", "woodendrawer_2"])
                            + [Pick(b, room=UP) for b in ("officedrawers_1", "officedrawers_2")],
        "furniture/cabinet": picks(["metalcabinet", "metalcabinet_2", "woodencabinet", "woodencabinet_2"])
                             + [Pick("cabinet", room=BESIDE_UP)],
        "furniture/wardrobe": [Pick(b, room=UP) for b in ("lockers", "lockers_2")],
        "furniture/bed": [Pick("bed", room=BEHIND)],
        # a hospital's beds (CityWorld's hospitals lay these in their wards, and the room files a sick bay's):
        # two cells long, the second behind the first, and the pillow in the second
        "furniture/hospital_bed": [Pick("medical_bed", room=BEHIND)],
        "furniture/bath": [Pick("bathtub", room=BEHIND)],
        "furniture/toilet": picks(["closestool"]),
        "furniture/sink": picks(["washbasin"]),
        "furniture/fridge": [Pick(b, room=UP) for b in ("fridge", "fridge_2")],
        "furniture/freezer": [Pick("freezer", room=BESIDE)],
        "furniture/microwave": picks(["microwaveoven"]),
        "furniture/stove": picks(["electricoven"]),
        "furniture/washer": picks(["washingmachine"]),
        "furniture/tv": picks(["oldtv", "oldtv_2", "oldtv_3"]),
        # (`monitor` is a security camera on a wall bracket, `monitor_2` one under a ceiling: not screens. They
        # stood on desks as computers: owner's screenshot, 2026-12-10)
        "furniture/computer": picks(["crt", "crt_2", "crt_3"]),
        "furniture/lamp": picks(each("tablelamp{}", ["", "_2", "_3", "_4"])),
        "furniture/bin": picks(["trashcan", "trashcan_2", "indoorgarbagebin"]),
        "furniture/crate": picks(["woodencrate", "weaponbox", "plasticbox", "plasticbox_2", "carton", "carton_2",
                                  "acrate", "acrate_2", "acrate_3", "plasticbox_3", "plasticbox_4", "carton_3"]),
        "furniture/ceiling_fan": picks(["ceilingfan"], wide=True),
        "decor/hanging_light": picks(each("fluorescentlamp_{}", [1, 2, 3]) + each("roundlamps{}", ["", "_2", "_3"])),
        "decor/exit_sign": picks(["exit", "exit_2", "exit_3"]),
        "decor/curtain": picks(each("{}curtains", ["white", "grey", "blue", "green", "red", "yellow"])),
        # (`calendar_2` is a desk calendar: it hung on walls with `calendar`, which is a wall one. Owner, 2026-12-11)
        "decor/desk": picks(["phone", "folder_1", "folder_2", "book", "bookpile", "bookpile_2", "globe", "radio",
                             "microphone", "tablelamp", "projector", "trophy", "laboratoryreport", "calendar_2"]),
        "decor/surface": picks(["cup", "cup_2", "bottle", "bottle_2", "plate", "kettle", "teapot", "jar", "ziptopcan",
                                "firstaidkit", "coffee", "scale"]),
        # (a tag has no weights: six colours of suitcase were six entries of this pool's fourteen, and a ruin's
        # floors were strewn with luggage. A quarter each makes the six count as one and a half.)
        "decor/floor": picks(each("{}luggage", ["black", "blue", "green", "grey", "khaki", "red"]), weight=0.25)
                       + picks(["knapsack", "teddybear", "toolbox", "bucket", "pottedplant", "pottedplant_2", "printer",
                                "luggage", "fan", "host", "caution_wet_floor"])
                       + [Pick("waterdispenser", room=UP), Pick("fan_2", room=UP)],
        "decor/wall": picks(["calendar", "corkboard", "mirror", "blackboard", "blackboard_2",
                             "fire_extinguisher", "radiator", "watch"])
                      # (eight more blackboards and five children's drawings: a quarter each, or a wall is all boards)
                      + picks(each("blackboard_{}", [3, 4, 5, 6, 7, 8, 9, 10]), weight=0.25)
                      + picks(each("draw{}", ["", "_2", "_3", "_4", "_5"]), weight=0.3)
                      # (`firehydrant_2` is a fire hose cabinet on the wall, whatever its name)
                      + picks(["socket", "alightswitch", "firehydrant_2"], weight=0.3),
        "shop/till": picks(["cashregister"]),
        # a shop's stocked shelves, any trade; a mannequin for the draper; glassware for the apothecary
        "shop/wares": picks(each("goodsshelves{}", ["", "_2", "_3", "_4", "_5", "_6"])),
        "shop/draper/wares": [Pick("dummymodel", room=UP)],
        "shop/apothecary/wares": picks(["glassware", "testtuberack", "testtuberack_3"]),
        # a roller shutter for an industrial building's street bay (a flat panel a cell, mid-wall)
        "fittings/garage_door": picks(["shutter_1", "shutter_2"]),
        # a street lamp: the lantern head on the mod's pole (its arm lamps want a way to point, which a lamp post
        # is not given). ⚠ The mod's lamps come lit and unlit, and the name does not say which: read from its
        # registrations, `parkstreetlights`, `streetlamp_1`/`_2`, `floodlight`/`_2`/`_3`, `spotlight`,
        # `fluorescentlamp_1` and `roundlamps` give light; `parkstreetlights_2`, `streetlamp_3`/`_4`,
        # `floodlight_4`/`_5`/`_6` and `spotlight_2` are the same lamps dead. A street's lamps must light it, so
        # only the lit lantern is one; the dead one stands on a ruin's pavements by a spawn file.
        "light/street_lamp": picks(["parkstreetlights"]),
        "street_lamp/doomsday_decoration/parkstreetlights/post": picks(["pole"]),
        # ---- a laboratory, an armoury, a server room and a sick bay: drawn by the room files below
        "decor/lab_bench": picks(["metalcabinet", "metalcabinet_2", "metaldrawer", "metaldrawer_2"]),
        "decor/lab_glass": picks(["beaker", "flask", "glassware", "measuringbottle", "testtube", "petridish",
                                  "emptytesttuberack", "laboratoryreport"]
                                 + each("testtuberack{}", ["", "_2", "_3", "_4", "_5"])),
        "decor/lab_machine": picks(["microscope", "centrifuge", "spectrophotometer", "p_hmeter", "extractor",
                                    "constanttemperatureincubator"]),
        "decor/lab_floor": [Pick("insulationcabinet", room=BESIDE_UP), Pick("chemicalprotectiveclothing", room=UP),
                            Pick("hangingbottlerod", room=UP), Pick("theserver", room=UP), Pick("safe", room=UP),
                            Pick("stretcher", room=BEHIND)],
        "decor/sick_bay": picks(["medicalbox", "firstaidkit"]),
        # along a hospital ward's wall, between the beds (a suit hangs on the wall: its back is to it)
        "decor/ward": [Pick("hangingbottlerod", room=UP), Pick("chemicalprotectiveclothing", room=UP),
                       Pick("insulationcabinet", room=BESIDE_UP), Pick("wheelchair", wide=True)],
        "decor/weapon_rack": [Pick(b, room=BESIDE_UP) for b in each("weapon_rack{}", ["", "_2", "_3", "_4"])],
        "decor/military": picks(["mortarmissile", "ammunitionbox"]) + [Pick("accessorybox_2", wide=True)],
        "decor/arcade": [Pick(b, room=UP) for b in each("arcadegame{}", ["", "_2", "_3", "_4", "_5"])],
        # (a vending machine is a raised block a block and a half wide: it holds the cells either side of it,
        # at the floor and at its own height, and the one over it. "vending machines are more than 1 block in
        # size - need space near", owner, 2026-12-11)
        "decor/vending_machine": [Pick(b, wide=True, room=RAISED + [(-1, -1, 0), (1, -1, 0), (-1, 0, 0), (1, 0, 0),
                                                                    (0, 1, 0)])
                                  for b in each("vendingmachine{}", ["", "_2", "_3", "_4"])],
        "decor/break_room": [Pick("coffee_machine", wide=True)],
        # ---- an Apocalypse world's own
        # (blood_2 and blood_3 are splats on a wall: with the wall pieces)
        # (blood_5 and blood_6 are a trail and its end: laid by `trail`, never alone)
        "decor/grim_floor": picks(each("blood{}", ["", "_4"])
                                  + each("glassshards{}", ["", "_2", "_3"])
                                  + ["newspaper", "newspaper_2", "wastepaper_1", "wastepaper_2", "trashbag", "trashbag_2",
                                     "trashbag_3"], wide=True)
                            # ("the remains look cool and work well - if we can have those weighted to be more
                            # common", owner, 2026-12-10: the twelve that lie, one each, so that half of what
                            # lies on a ruin's floors is somebody)
                            + _lying(),
        # the remains that lie, alone, for the spawn files (`"block": "#cityworld:decor/remains"`: any one of them)
        "decor/remains": _lying(),
        # the ones slumped or sat against a wall, and the one stood with its gun: at a wall's foot
        "decor/remains_sat": SLUMPED,
        # and the ones on a rope: a room file's `"at": "ceiling"`
        "decor/remains_hung": HANGING,
        "decor/rubble": picks(["hollowbrick", "redbrick", "ironrod", "steelpipe"], wide=True),
        "decor/fallen_door": [Pick(b, wide=True, room=BEHIND)
                              for b in each("damageddoor_{}", [21, 31, 41, 51, 61, 71, 81, 91, 101, 111, 121])],
        "decor/awning": picks(each("shed_{}", [1, 2, 3, 4, 5, 6, 7]), wide=True),
        "decor/food_stand": [Pick("foodstand_1", wide=True, room=UP), Pick("foodstand_2"),
                             Pick("foodstand_3", room=BESIDE + [(0, 1, 0), (-1, 1, 0)]),
                             Pick("popcornpopper", wide=True, room=UP)],
        "decor/road_sign": [Pick(b, parts=[Part("roadsignpole", up=-1), Part("roadsignpole", up=-2)])
                            for b in ("stop", "speedlimit", "bus_stop_board")],
        "decor/grim_surface": picks(["drug", "bottle", "bottle_2", "ziptopcan", "ammunitionbox"]),
        "decor/grim_wall": picks(["bullethole", "crack", "missingpersonnotice", "blood_2", "blood_3"]),
        # ---- cars of blocks for a car park's bays: whole ones, and the wrecks a ruined one takes
        "fittings/block_car": RUNNING,
        "fittings/block_car_wreck": WRECKS,
        # ---- stood by the spawn files below (a piece is laid out by this map whatever places it)
        # the whole motorcycles, in six colours (`motorcycle_2` is the wreck)
        # (two and a half cells long: the cell before it and the cell behind are its own)
        "decor/motorcycle": [Pick(b, wide=True, room=LONG) for b in ["motorcycle"] + each("motorcycle_{}", [3, 4, 5, 6, 7])],
        # a cafe's parasol: the block is the canopy with a stub of its pole, so it stands on two of the thin poles
        "decor/parasol": [Pick(f"parasol_{n}", wide=True, parts=[Part("roadsignpole", up=-1), Part("roadsignpole", up=-2)])
                          for n in range(1, 8)],
        "decor/street": [AMBULANCE, Pick("publictelephone", room=UP), Pick("motorcycle_2", wide=True, room=LONG),
                         Pick("bodybag", wide=True, room=LONG), Pick("woodenpallets", wide=True), Pick("sandbag", wide=True)]
                        + picks(["fire_hydrant", "trafficcone", "oildrum", "shopping_cart", "stroller", "wheelchair",
                                 "gravestone", "trashcan_3", "warningpost"], wide=True)
                        + [Pick("trashcan_4", wide=True, room=BESIDE)]
                        # a crowd barrier is three blocks: an end whose foot is on its left as you look at it
                        # (`_1`: x 15 to 16 when it faces north), a middle with none (`_2`) and the other end
                        # (`_3`). One alone is half a barrier ("needs its partner", owner, 2026-12-10): `_1` is
                        # stood as a barrier of three, `_3` as one of two
                        + HUMMERS
                        + [Pick("airdrop", wide=True, room=ground([-1, 0, 1]) + [(r, 1, b) for b in (-1, 0, 1) for r in (-1, 0, 1)]),
                           # (a portable toilet is a raised block nearly two cells wide: three by three at the
                           # ground and at its own height. "wcs need bigger footprint on slabs", owner, 2026-12-11)
                           Pick("wc", wide=True, room=ground([-1, 0, 1]) + [(r, 0, b) for b in (-1, 0, 1)
                                                                             for r in (-1, 0, 1) if (r, b) != (0, 0)]
                                + UP),
                           Pick("hesco", room=[(-1, 0, 0), (0, 0, 1), (-1, 0, 1), (0, 1, 0), (-1, 1, 0), (0, 1, 1), (-1, 1, 1)]),
                           Pick("browning_m_2", wide=True, room=[(-1, 0, 0), (0, 0, 1), (-1, 0, 1), (0, 0, -1), (-1, 0, -1), (0, 1, 0)]),
                           Pick("mortar", wide=True, room=UP),
                           # a public-address horn on a pole of three, stood from its top
                           Pick("broadcast", wide=True, parts=[Part("pole", up=-1), Part("pole", up=-2), Part("pole", up=-3)]),
                           Pick("parkstreetlights_2", parts=[Part("pole", up=-1), Part("pole", up=-2), Part("pole", up=-3)]),
                           # the armed street lamps: a head whose arm reaches a cell out the way it faces, on a
                           # pole of four. A lamp post is given no way to point, a spawn file on a pavement is
                           # (it faces the road). `_1` burns, `_3` is the same lamp dead (`_2` and `_4` have two
                           # arms, for the middle of a road: not stood)
                           Pick("streetlamp_1", wide=True, parts=[Part("pole", up=-n) for n in (1, 2, 3, 4)]),
                           Pick("streetlamp_3", wide=True, parts=[Part("pole", up=-n) for n in (1, 2, 3, 4)]),
                           # a checkpoint's boom: the housing, and its bar over the five cells on the side the
                           # bar leaves it by (x 0 when it faces north: its right as you look at it)
                           Pick("barriergate", parts=[Part("barriergatepole", right=n) for n in (1, 2, 3, 4, 5)]),
                           Pick("floodlight_3", wide=True, room=[(0, 1, 0), (0, 0, 1), (0, 1, 1)]),
                           Pick("floodlight_6", wide=True, room=[(0, 1, 0), (0, 0, 1), (0, 1, 1)]),
                           Pick("trailergenerator", room=BEHIND),
                           Pick("fixedgenerator", wide=True, room=[(-1, 0, 0), (1, 0, 0), (-1, 0, 1), (0, 0, 1), (1, 0, 1),
                                                                   (-1, 1, 0), (0, 1, 0), (1, 1, 0), (-1, 1, 1), (0, 1, 1), (1, 1, 1)]),
                           Pick("forklifttruck", wide=True, room=[(0, 0, -1), (0, 0, 1), (0, 1, 0)]),
                           Pick("forklift", wide=True), Pick("cart", wide=True), Pick("cart_2", wide=True),
                           Pick("mower", wide=True, room=BEHIND), Pick("parkbenches", wide=True, room=SIDES),
                           Pick("picnic_bench", wide=True, room=[(r, 0, b) for b in (-1, 0, 1) for r in (-1, 0, 1) if (r, b) != (0, 0)]),
                           Pick("gasstation", room=UP), Pick("atm", room=UP), Pick("mailbox_2", wide=True, room=UP),
                           Pick("videorecorder", room=UP), Pick("airconditioning", wide=True),
                           Pick("airconditioning_2", wide=True)]
                        + picks(["trafficcone_2", "trafficcone_3", "wiremesh", "sandbag_2", "sandbag_3", "sandbag_4",
                                 "sandbag_5", "speaker", "broadcaster", "monitor_3", "monitor_4", "sign", "manholecover",
                                 "speedbump", "isolationcolumn", "floodlight_2", "floodlight_4", "floodlight_5",
                                 "grill", "centralairconditioning", "electricbox", "mailbox_1"], wide=True)
                        + [Pick("monitor"),
                           Pick("isolationbarrier_1", parts=[Part("isolationbarrier_2", right=1),
                                                             Part("isolationbarrier_3", right=2)]),
                           Pick("isolationbarrier_3", parts=[Part("isolationbarrier_1", right=-1)])],
    },
    spawns={
        # any city
        "hydrant": {"block": "doomsday_decoration:fire_hydrant", "at": "sidewalk", "odds": 0.05, "districts": BUILT},
        "phone_box": {"block": "doomsday_decoration:publictelephone", "at": "sidewalk", "odds": 0.03,
                      "districts": ["lowrise", "midrise", "shopping", "municipal"]},
        "motorcycle": {"block": "#cityworld:decor/motorcycle", "at": "sidewalk", "odds": 0.02, "districts": BUILT},
        "cone": {"block": "doomsday_decoration:trafficcone", "at": "sidewalk", "odds": 0.25, "count": 1, "count_max": 3,
                 "districts": ["construction"]},
        "shopping_cart": {"block": "doomsday_decoration:shopping_cart", "at": "sidewalk", "odds": 0.04,
                          "districts": ["shopping"]},
        # Apocalypse: the streets
        "wreck_car": wreck("discardgreencar_1", 0.3), "wreck_car_b": wreck("discardkhakicar_1", 0.3),
        "wreck_car_c": wreck("discardredjeep_1", 0.3), "wreck_jeep": wreck("discardgreenjeep_1", 0.2),
        "wreck_van": wreck("discardyellowvan_1", 0.2), "wreck_police": wreck("discardpolicecar_1", 0.1),
        "wreck_pickup": wreck("discardbluepickuptruck", 0.2), "wreck_wagon": wreck("discardkhakistationwagon", 0.2),
        # an ambulance left where it stopped, in the civic district (where the hospitals are)
        "abandoned_ambulance": dict(wreck("ambulance_1", 0.3), districts=["municipal"]),
        "wreck_motorcycle": {"block": "doomsday_decoration:motorcycle_2", "at": "sidewalk", "styles": RUIN, "odds": 0.04},
        "left_motorcycle": {"block": "#cityworld:decor/motorcycle", "at": "sidewalk", "styles": RUIN, "odds": 0.05},
        "left_motorcycle_road": road("#cityworld:decor/motorcycle", 0.04),
        # (a pile of sandbags is drawn a cell and a half wide, half a bag over each side, so piles side by side
        # make one wall with its courses staggered: "sandbags are made to join in runs", owner, 2026-12-10)
        "sandbags": {"block": "doomsday_decoration:sandbag", "at": "sidewalk", "styles": RUIN, "odds": 0.08, "row": 4,
                     "districts": ["municipal", "midrise", "highrise"]},
        "barrier": {"block": "doomsday_decoration:isolationbarrier_1", "at": "sidewalk", "styles": RUIN, "odds": 0.08,
                    "districts": ["municipal", "midrise", "highrise", "shopping"]},
        "barrier_b": {"block": "doomsday_decoration:isolationbarrier_3", "at": "sidewalk", "styles": RUIN, "odds": 0.05,
                      "districts": ["municipal", "midrise", "highrise", "shopping"]},
        "oildrum": {"block": "doomsday_decoration:oildrum", "at": "alley", "styles": RUIN, "odds": 0.12, "count": 1,
                    "count_max": 2},
        "pallets": {"block": "doomsday_decoration:woodenpallets", "at": "alley", "styles": RUIN, "odds": 0.08},
        "trashbags": {"block": "doomsday_decoration:trashbag", "at": "alley", "styles": RUIN, "odds": 0.25, "count": 1,
                      "count_max": 3},
        "trashbags_b": {"block": "doomsday_decoration:trashbag_2", "at": "sidewalk", "styles": RUIN, "odds": 0.12},
        "bodybag": {"block": "doomsday_decoration:bodybag", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                    "districts": ["municipal", "midrise", "highrise"]},
        "blood": {"block": "doomsday_decoration:blood", "at": "sidewalk", "styles": RUIN, "odds": 0.08},
        "blood_b": {"block": "doomsday_decoration:blood_3", "at": "alley", "styles": RUIN, "odds": 0.08},
        "shards": {"block": "doomsday_decoration:glassshards", "at": "sidewalk", "styles": RUIN, "odds": 0.12,
                   "districts": ["midrise", "highrise", "shopping"]},
        "newspaper": {"block": "doomsday_decoration:newspaper", "at": "sidewalk", "styles": RUIN, "odds": 0.12},
        "lost_cart": {"block": "doomsday_decoration:shopping_cart", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                      "odds": 0.05},
        "lost_stroller": {"block": "doomsday_decoration:stroller", "at": "sidewalk", "styles": RUIN, "odds": 0.03,
                          "districts": ["neighborhood", "lowrise"]},
        "lost_wheelchair": {"block": "doomsday_decoration:wheelchair", "at": "sidewalk", "styles": RUIN, "odds": 0.3,
                            "lots": ["HospitalLot"]},
        "gravestone": {"block": "doomsday_decoration:gravestone", "at": "outdoors", "lots": ["ParkLot"], "styles": RUIN,
                       "odds": 0.15, "count": 1, "count_max": 4},
        # (a town's buildings stand a step above the street, so one block up their wall is at the pavement's foot:
        # "missing person notice too low on non-rural buildings", owner, 2026-12-10. Two to three up in town.)
        "missing_notice": {"block": "doomsday_decoration:missingpersonnotice", "at": "facade:2-3", "styles": RUIN,
                           "odds": 0.08, "lots": ["structure", "road"], "grounded": True, "districts": TOWN},
        "missing_notice_b": {"block": "doomsday_decoration:missingpersonnotice", "at": "facade:1-2", "styles": RUIN,
                             "odds": 0.08, "lots": ["structure", "road"], "grounded": True, "districts": COUNTRY},
        "bullet_holes": {"block": "doomsday_decoration:bullethole", "at": "facade:1-3", "styles": RUIN, "odds": 0.06,
                         "lots": ["structure", "road"], "grounded": True},
        # a security camera on the fronts of a town's buildings (the mod's "Monitor": "a camera not a screen - can
        # you move it to outside wall decor", owner, 2026-12-10)
        # (out of reach, with four clear blocks under it: a band counts from the street and a town's pavement is one
        # up, so the cell standing on the pavement is 2 and the fifth cell up is 6. They hung at head height:
        # "the monitor cctv cameras should be at least 4 blocks high", owner, 2026-12-11)
        "cctv": {"block": "doomsday_decoration:monitor", "at": "facade:6-8", "odds": 0.15,
                 "districts": ["municipal", "shopping", "midrise", "highrise"], "lots": ["structure", "road"],
                 "grounded": True},
        # on the roadway of a ruin, not only its pavements (owner, 2026-12-10: "traffic cones can go in the road ...
        # even bodies and blood splats"). The roadway is whole blocks, so nothing there stands on a plinth
        "cones_road": {"block": "doomsday_decoration:trafficcone", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                       "odds": 0.15, "count": 1, "count_max": 3},
        "bodybag_road": {"block": "doomsday_decoration:bodybag", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                         "odds": 0.04},
        "blood_road": {"block": "doomsday_decoration:blood", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                       "odds": 0.1, "count": 1, "count_max": 2},
        "blood_road_b": {"block": "doomsday_decoration:blood_4", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                         "odds": 0.08},
        "newspaper_road": {"block": "doomsday_decoration:newspaper", "at": "outdoors", "lots": ["road"],
                           "styles": RUIN, "odds": 0.1},
        "trash_road": {"block": "doomsday_decoration:trashbag_2", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                       "odds": 0.06},
        "cart_road": {"block": "doomsday_decoration:shopping_cart", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                      "odds": 0.03},
        # more of the ruin, and more kinds of it (owner, 2026-12-10: "the remains and lots of dilapidated items - I
        # think we can dial up"): every entry above that is only for a ruin had its odds raised by half to double,
        # and these are the pieces' other shapes
        "blood_c": {"block": "doomsday_decoration:blood_4", "at": "sidewalk", "styles": RUIN, "odds": 0.06},
        # a trail of blood out of a door (`doorstep`: the ground outside one, where it is a whole block), all of
        # it or none (`whole`)
        # (an outside door on a whole block is rare: two trails in 289 chunks at odds 0.7, seed 8675309)
        "blood_door": {"block": "doomsday_decoration:blood_5", "at": "doorstep", "styles": RUIN, "odds": 0.4,
                       "whole": True, "trail": trail(1.0, 1, 4)},
        "shards_b": {"block": "doomsday_decoration:glassshards_2", "at": "sidewalk", "styles": RUIN, "odds": 0.08},
        "shards_c": {"block": "doomsday_decoration:glassshards_3", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                     "odds": 0.08},
        "newspaper_b": {"block": "doomsday_decoration:newspaper_2", "at": "sidewalk", "styles": RUIN, "odds": 0.06},
        "trashbags_c": {"block": "doomsday_decoration:trashbag_3", "at": "sidewalk", "styles": RUIN, "odds": 0.08},
        "gastank": {"block": "doomsday_decoration:gastank", "at": "alley", "styles": RUIN, "odds": 0.05},
        "road_barrels": {"block": "doomsday_decoration:anticollisionbucket", "at": "outdoors", "lots": ["road"],
                         "styles": RUIN, "odds": 0.05, "count": 1, "count_max": 2},
        "road_barrels_b": {"block": "doomsday_decoration:anticollisionbucket_2", "at": "outdoors", "lots": ["road"],
                           "styles": RUIN, "odds": 0.04, "count": 1, "count_max": 2},
        "handcart": {"block": "doomsday_decoration:dolly", "at": "alley", "styles": RUIN, "odds": 0.04},
        "medical_box": {"block": "doomsday_decoration:medicalbox", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                        "districts": ["municipal", "midrise", "highrise"]},
        "oil_tank": {"block": "doomsday_decoration:oiltank", "at": "alley", "styles": RUIN, "odds": 0.05},
        "generator": {"block": "doomsday_decoration:generator", "at": "alley", "styles": RUIN, "odds": 0.04},
        "floodlight": {"block": "doomsday_decoration:floodlight", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                       "districts": ["municipal", "midrise", "highrise"]},
        "sandbags_b": {"block": "doomsday_decoration:sandbag_2", "at": "sidewalk", "styles": RUIN, "odds": 0.06,
                       "row": 4, "districts": ["municipal", "midrise", "highrise", "shopping"]},
        # on the outside of a ruin (owner, 2026-12-10: "the wooden boards over doors and windows ... extra good on
        # the houses and smaller buildings", the blood): boards across ground-floor windows and doors, most of
        # all where people lived; blood and cracks on the walls; tape across a door in town
        "boards_window": {"block": "doomsday_decoration:board", "at": "window:1-3", "styles": RUIN, "odds": 0.5,
                          "count": 2, "count_max": 5, "districts": ["neighborhood", "lowrise"],
                          "lots": ["structure", "road"], "grounded": True},
        "boards_window_town": {"block": "doomsday_decoration:board", "at": "window:1-2", "styles": RUIN, "odds": 0.2,
                               "count": 1, "count_max": 3, "districts": ["midrise", "shopping", "municipal"],
                               "lots": ["structure", "road"], "grounded": True},
        "boards_door": {"block": "doomsday_decoration:board", "at": "door", "styles": RUIN, "odds": 0.25,
                        "districts": ["neighborhood", "lowrise"]},
        "tape_door": {"block": "doomsday_decoration:warningline", "at": "door", "styles": RUIN, "odds": 0.08,
                      "districts": ["midrise", "highrise", "shopping", "municipal"]},
        "blood_wall": {"block": "doomsday_decoration:blood_2", "at": "facade:1-2", "styles": RUIN, "odds": 0.06,
                       "lots": ["structure", "road"], "grounded": True},
        "cracks": {"block": "doomsday_decoration:crack", "at": "facade:1-8", "styles": RUIN, "odds": 0.12, "count": 1,
                   "count_max": 3, "lots": ["structure", "road"], "grounded": True},
        # ---- round three (owner, 2026-12-10: "runs of the sandbags, the isolation barrier, the 'cone' that's
        # actually a concrete barrier across roads would be thematic ... the remains ... more common, esp on roads
        # ... work out how to get as much doomsday into apocalypse as you can")
        # the dead: any of the twenty-eight shapes (`#tag`), most of all on the roads
        # (`facing=*`: lying any way round, and a pose of several cells is tried all four ways)
        "remains_road": dict(road("#cityworld:decor/remains[facing=*]", 0.4), count=1, count_max=2, trail=trail(0.5, 2, 5)),
        "remains_pavement": {"block": "#cityworld:decor/remains", "at": "sidewalk", "styles": RUIN, "odds": 0.2,
                             "trail": trail(0.4)},
        "remains_alley": {"block": "#cityworld:decor/remains", "at": "alley", "styles": RUIN, "odds": 0.15},
        "remains_park": {"block": "#cityworld:decor/remains[facing=*]", "at": "outdoors", "lots": ["ParkLot"],
                         "styles": RUIN, "odds": 0.3, "count": 1, "count_max": 3, "trail": trail(0.4)},
        # slumped against a wall: at the foot of one (`wallfoot`: a building's own yard, and the pavement under it)
        # (and half of them at the end of the trail that brought them there, straight out from the wall)
        "remains_sat": {"block": "#cityworld:decor/remains_sat", "at": "wallfoot", "styles": RUIN, "odds": 0.3,
                        "count": 1, "count_max": 2, "trail": trail(0.5)},
        # road blocks, kerb to kerb (`roadway`: the roadway of a street between junctions, turned to look along it,
        # so a row runs across it). `roadway:3-3` begins at one kerb; a row of ten is the whole road, one of four
        # or five leaves a way round. Sandbag piles and concrete barriers are drawn to meet their neighbours.
        "block_sandbags": across("sandbag", "3-3", 10, 0.025),
        "block_sandbags_half": across("sandbag", "3-3", 4, 0.03),
        "block_sandbags_half_b": across("sandbag", "8-9", 4, 0.03),
        "block_sandbags_low": across("sandbag_4", "4-7", 3, 0.02),
        "block_concrete": across("trafficcone_3", "3-3", 10, 0.03),
        "block_concrete_half": across("trafficcone_3", "3-4", 5, 0.03),
        "block_concrete_half_b": across("trafficcone_3", "8-8", 5, 0.03),
        "block_trestles": across("trafficcone_2", "4-9", 3, 0.04),
        "block_wire": across("wiremesh", "3-3", 10, 0.02),
        "block_wire_half": across("wiremesh", "5-8", 4, 0.02),
        "block_barrier": across("isolationbarrier_1", "6-12", 1, 0.05),
        "block_hesco": dict(across("hesco", "5-11", 1, 0.03), count=1, count_max=2),
        "speed_bump": across("speedbump", "3-3", 10, 0.03),
        # a checkpoint's leavings: a machine gun looking down the street, a hummer, a drop that nobody collected
        "machine_gun": across("browning_m_2", "5-10", 1, 0.02),
        "mortar": {"block": "doomsday_decoration:mortar", "at": "sidewalk", "styles": RUIN, "odds": 0.02,
                   "districts": ["municipal", "midrise", "highrise", "park"]},
        # (raised blocks: `lift` 1. On the roadway, looking along the street: at `outdoors` one stood at a pavement's
        # height with its wheels over the road, seed 8675309)
        "hummer": dict(across("green_hummer_1", "5-10", 1, 0.04), lift=1),
        "hummer_b": dict(across("khaki_hummer_1", "5-10", 1, 0.04), lift=1),
        "hummer_un": dict(across("white_hummer_1", "5-10", 1, 0.04), lift=1),
        "airdrop": dict(across("airdrop", "5-10", 1, 0.02), lift=1),
        "airdrop_park": {"block": "doomsday_decoration:airdrop", "at": "outdoors", "lots": ["ParkLot"], "styles": RUIN,
                         "odds": 0.08, "lift": 1},
        "airdrop_roof": {"block": "doomsday_decoration:airdrop", "at": "roof", "styles": RUIN, "odds": 0.01, "lift": 1},
        "manhole_cover": road("doomsday_decoration:manholecover", 0.05),
        "sandbags_low": {"block": "doomsday_decoration:sandbag_3", "at": "sidewalk", "styles": RUIN, "odds": 0.04},
        "sandbag_one": {"block": "doomsday_decoration:sandbag_5", "at": "sidewalk", "styles": RUIN, "odds": 0.04},
        "bollards": {"block": "doomsday_decoration:isolationcolumn", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                     "row": 3, "districts": ["municipal", "shopping", "midrise", "highrise"]},
        # what the authorities left: loudspeakers, work lights, generators, cameras
        "loudspeaker_pole": {"block": "doomsday_decoration:broadcast", "at": "sidewalk", "styles": RUIN, "odds": 0.05,
                             "lift": 3, "districts": TOWN},
        "loudspeaker_wall": {"block": "doomsday_decoration:broadcaster", "at": "facade:4-5", "styles": RUIN,
                             "odds": 0.1, "districts": TOWN, "lots": ["structure", "road"], "grounded": True},
        "loudspeaker_floor": {"block": "doomsday_decoration:speaker", "at": "sidewalk", "styles": RUIN, "odds": 0.03,
                              "districts": ["municipal", "shopping", "park"]},
        "dead_lamp": {"block": "doomsday_decoration:parkstreetlights_2", "at": "sidewalk", "styles": RUIN,
                      "odds": 0.06, "lift": 3},
        # the armed lamps over the road: most dead, one in a while still burning
        "dead_street_lamp": {"block": "doomsday_decoration:streetlamp_3", "at": "sidewalk", "styles": RUIN,
                             "odds": 0.08, "lift": 4},
        "street_lamp_lit": {"block": "doomsday_decoration:streetlamp_1", "at": "sidewalk", "styles": RUIN,
                            "odds": 0.02, "lift": 4},
        # a checkpoint: the boom's housing at the far kerb, its bar over half the roadway (a roadway spot looks
        # along the street, and a piece's right is then towards the near kerb)
        "checkpoint": {"block": "doomsday_decoration:barriergate", "at": "roadway:12-12", "styles": RUIN, "odds": 0.04},
        # a pedestrian rail along the pavement (the rail is at the front of its cell, the road's side)
        "guard_rail": {"block": "doomsday_decoration:guardrail", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                       "row": 4, "districts": TOWN, "pad": 1},
        "parasol": {"block": "#cityworld:decor/parasol", "at": "sidewalk", "styles": RUIN, "odds": 0.05, "lift": 2,
                    "districts": ["shopping", "lowrise", "park"]},
        "parasol_park": {"block": "#cityworld:decor/parasol", "at": "outdoors", "lots": ["ParkLot"], "styles": RUIN,
                         "odds": 0.15, "lift": 2},
        "light_tower": {"block": "doomsday_decoration:floodlight_3", "at": "sidewalk", "styles": RUIN, "odds": 0.03},
        "light_tower_b": road("doomsday_decoration:floodlight_6", 0.02),
        "work_light": {"block": "doomsday_decoration:floodlight_4", "at": "sidewalk", "styles": RUIN, "odds": 0.04},
        "wall_flood": {"block": "doomsday_decoration:floodlight_2", "at": "facade:3-5", "styles": RUIN, "odds": 0.08,
                       "districts": ["industrial", "municipal", "construction"], "lots": ["structure", "road"],
                       "grounded": True},
        "wall_flood_b": {"block": "doomsday_decoration:floodlight_5", "at": "facade:3-5", "styles": RUIN, "odds": 0.06,
                         "districts": ["industrial", "municipal", "midrise"], "lots": ["structure", "road"],
                         "grounded": True},
        "trailer_generator": {"block": "doomsday_decoration:trailergenerator", "at": "sidewalk", "styles": RUIN,
                              "odds": 0.03},
        # (three cells by two and two high. A foot of more than three cells stands on whole blocks only, the rule
        # that keeps a car off a pavement of slabs, so no alley and no pavement took one in two probes that asked
        # for it everywhere: it is parked in the road)
        "big_generator": {"block": "doomsday_decoration:fixedgenerator", "at": "roadway:4-9", "styles": RUIN, "odds": 0.03,
                          "districts": ["industrial", "municipal", "construction"]},
        "cctv_b": {"block": "doomsday_decoration:monitor_3", "at": "facade:6-8", "odds": 0.08,
                   "districts": ["municipal", "shopping", "midrise", "highrise", "industrial"],
                   "lots": ["structure", "road"], "grounded": True},
        "cctv_c": {"block": "doomsday_decoration:monitor_4", "at": "facade:6-8", "odds": 0.08,
                   "districts": ["municipal", "shopping", "midrise", "highrise", "industrial"],
                   "lots": ["structure", "road"], "grounded": True},
        "news_camera": {"block": "doomsday_decoration:videorecorder", "at": "sidewalk", "styles": RUIN, "odds": 0.02,
                        "districts": ["municipal", "midrise", "highrise"]},
        # the street as it was: signs on their poles, stands, machines, a portable toilet (a raised block: lift 1)
        "road_sign": {"block": "#cityworld:decor/road_sign", "at": "sidewalk", "styles": RUIN, "odds": 0.08, "lift": 2},
        "chalkboard": {"block": "doomsday_decoration:sign", "at": "sidewalk", "styles": RUIN, "odds": 0.06,
                       "districts": ["shopping", "lowrise"]},
        "food_stand": {"block": "#cityworld:decor/food_stand", "at": "sidewalk", "styles": RUIN, "odds": 0.08,
                       "districts": ["shopping", "park", "municipal", "midrise"]},
        "vending_machine": {"block": "#cityworld:decor/vending_machine", "at": "sidewalk", "styles": RUIN, "odds": 0.08,
                            "lift": 1, "districts": ["shopping", "midrise", "highrise", "municipal", "lowrise"]},
        "portable_toilet": {"block": "doomsday_decoration:wc", "at": "sidewalk", "styles": RUIN, "odds": 0.06,
                            "lift": 1, "districts": ["construction", "park", "municipal", "industrial"]},
        "cash_machine": {"block": "doomsday_decoration:atm", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                         "districts": ["shopping", "midrise", "highrise"]},
        "petrol_pump": {"block": "doomsday_decoration:gasstation", "at": "sidewalk", "styles": RUIN, "odds": 0.03,
                        "districts": ["industrial", "lowrise"]},
        "mailboxes": {"block": "doomsday_decoration:mailbox_2", "at": "alley", "styles": RUIN, "odds": 0.04,
                      "districts": ["lowrise", "midrise", "neighborhood"]},
        "mailbox": {"block": "doomsday_decoration:mailbox_1", "at": "facade:2-2", "styles": RUIN, "odds": 0.1,
                    "districts": ["neighborhood", "lowrise"], "lots": ["structure", "road"], "grounded": True},
        "park_bench": {"block": "doomsday_decoration:parkbenches", "at": "sidewalk", "styles": RUIN, "odds": 0.05,
                       "districts": ["park", "municipal", "shopping", "neighborhood"]},
        "picnic_bench": {"block": "doomsday_decoration:picnic_bench", "at": "outdoors", "lots": ["ParkLot"],
                         "styles": RUIN, "odds": 0.15},
        "grill": {"block": "doomsday_decoration:grill", "at": "outdoors", "lots": ["ParkLot"], "styles": RUIN,
                  "odds": 0.1},
        "mower": {"block": "doomsday_decoration:mower", "at": "sidewalk", "styles": RUIN, "odds": 0.03,
                  "districts": ["neighborhood", "park"]},
        # (bands are in blocks above the STREET, and a town's pavement is one up: `facade:3` is a walker's head.
        # An awning, a box that stands out from the wall: four up and more)
        "awnings": {"block": "#cityworld:decor/awning", "at": "facade:4-4", "styles": RUIN, "odds": 0.15, "row": 3,
                    "districts": ["shopping", "lowrise"], "lots": ["structure", "road"], "grounded": True},
        "exhaust_fan": {"block": "doomsday_decoration:exhaustfan", "at": "roof", "styles": RUIN, "odds": 0.06},
        "condenser": {"block": "doomsday_decoration:airconditioning", "at": "roof", "styles": RUIN, "odds": 0.12,
                      "count": 1, "count_max": 3},
        "condenser_b": {"block": "doomsday_decoration:airconditioning_2", "at": "facade:4-8", "styles": RUIN,
                        "odds": 0.1, "count": 1, "count_max": 3, "districts": ["lowrise", "midrise", "highrise"],
                        "lots": ["structure", "road"], "grounded": True},
        "vent": {"block": "doomsday_decoration:centralairconditioning", "at": "facade:2-4", "styles": RUIN, "odds": 0.06,
                 "districts": TOWN, "lots": ["structure", "road"], "grounded": True},
        "fuse_box": {"block": "doomsday_decoration:electricbox", "at": "facade:2-3", "styles": RUIN, "odds": 0.08,
                     "lots": ["structure", "road"], "grounded": True},
        # what fell down, and what was being built
        "fallen_door": {"block": "#cityworld:decor/fallen_door", "at": "sidewalk", "styles": RUIN, "odds": 0.06},
        "rubble": {"block": "#cityworld:decor/rubble", "at": "sidewalk", "styles": RUIN, "odds": 0.1, "count": 1,
                   "count_max": 2},
        "rubble_road": dict(road("#cityworld:decor/rubble", 0.08), count=1, count_max=2),
        "rubble_site": {"block": "#cityworld:decor/rubble", "at": "alley", "styles": RUIN, "odds": 0.3, "count": 1,
                        "count_max": 3, "districts": ["construction", "industrial"]},
        "pallet_jack": {"block": "doomsday_decoration:forklift", "at": "alley", "styles": RUIN, "odds": 0.04,
                        "districts": ["industrial", "shopping", "construction"]},
        "fork_lift": {"block": "doomsday_decoration:forklifttruck", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                      "districts": ["industrial", "construction"]},
        "barrow": {"block": "doomsday_decoration:cart", "at": "alley", "styles": RUIN, "odds": 0.03},
        "barrow_b": {"block": "doomsday_decoration:cart_2", "at": "sidewalk", "styles": RUIN, "odds": 0.03,
                     "districts": ["construction", "industrial", "shopping"]},
    },
    rooms=ROOMS,
    fitouts=FITOUTS)

# A piece whose model lies over the cells round its own (a body bag two and a half cells long) and which a spawn
# file may stand on a slab pavement has the slabs made whole all round it, not only under its own block ("the
# remains and body bags are doing the one-block plinth thing", owner, 2026-12-10).
for _spawn in MOD.spawns.values():
    if "lift" not in _spawn and _spawn["at"] in ("sidewalk", "alley") and any(
            piece in _spawn["block"] for piece in (
                "remains", "bodybag", "woodenpallets", "sandbag", "motorcycle", "shopping_cart", "stroller", "wheelchair",
                "trashbag", "newspaper", "blood", "glassshards", "rubble", "fallen_door", "food_stand", "parkbenches",
                "trailergenerator", "fixedgenerator", "floodlight_3", "forklift", "cart", "mower", "mortar")):
        _spawn.setdefault("pad", 1)
