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

Not used: its ~390 building blocks (bricks, tiles, stairs, walls, doors: they are a builder's, not furniture);
the hummer (nine blocks), the gun mounts and mortars; `atm` (two cells high on the floor:
CityWorld's cash machines stand on a pedestal); the desks and cabinets drawn across a neighbour's cell AND out of
their front (`desk`, `cabinet_2`, `cabinet_3`).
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
# box's side door is then on the kerb side)
AMBULANCE = Pick("ambulance_1", wide=True, room=CAR + [(-1, 0, 5), (1, 0, 5)],
                 parts=[Part("ambulance_2", back=3, turn=180), Part("ambulance_3", back=5, turn=180)])


def tail_first(rear, front):
    """a pickup or an estate: written from its rear half, the front three cells behind it"""
    return Pick(rear, wide=True, room=CAR, parts=[Part(front, back=3, turn=180)])


JEEPS = ["black", "blue", "brown", "green", "grey", "red", "white"]
VANS = ["black", "blue", "green", "grey", "red", "white", "yellow"]
SEDANS = ["black", "gray", "green", "khaki", "red", "white"]
PICKUPS = ["black", "blue", "brown", "green", "grey", "red", "white"]
WAGONS = ["black", "blue", "khaki", "red", "white"]

RUNNING = ([car(f"{c}_jeep_1", f"{c}_jeep_2") for c in JEEPS]
           + [car(f"{c}van_1", f"{c}van_2") for c in VANS]
           + [car(f"front{c}sedan", f"rear{c}sedan") for c in SEDANS]
           + [car("front_blue_sedan", "rear_blue_sedan"), car("policecar_1", "policecar_2"),
              car("policecar_3", "policecar_4"), car("taxi_1", "taxi_2")]
           + [tail_first(f"{c}pickuptruck", f"{c}_jeep_1") for c in PICKUPS]
           + [tail_first(f"{c}stationwagon", "front_blue_sedan" if c == "blue" else f"front{c}sedan") for c in WAGONS]
           + [tail_first("greentravelcar", "frontgreensedan"), tail_first("greywagon", "frontgraysedan")])

WRECKS = ([car(f"discard{c}car_1", f"discard{c}car_2") for c in ("black", "blue", "green", "grey", "khaki", "red", "white")]
          + [car(f"discard{c}jeep_1", f"discard{c}jeep_2") for c in ("black", "blue", "brown", "green", "grey", "red")]
          + [car(f"discard{c}van_1", f"discard{c}van_2") for c in ("black", "green", "grey", "white", "yellow")]
          + [car("discard_white_jeep_1", "discard_white_jeep_2"), car("discard_bluevan_1", "discard_bluevan_2"),
             car("discard_redvan_1", "discard_redvan_2"), car("discardpolicecar_1", "discardpolicecar_2"),
             car("discardpolicecar_3", "discardpolicecar_4")]
          + [tail_first(f"discard{c}pickuptruck", "discard_white_jeep_1" if c == "white" else f"discard{c}jeep_1")
             for c in PICKUPS]
          + [tail_first(f"discard{c}stationwagon", f"discard{c}car_1")
             for c in ("black", "blue", "green", "grey", "khaki", "red", "white")])

RUIN = ["apocalypse"]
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

MOD = Mod(
    "doomsday_decoration", "Doomsday Decoration", offset=0,
    alone={"parts": "0"},
    table={
        # ---- rooms, any world
        "furniture/chair": picks(["chair", "office_chair", "classroomchairs", "plasticchair"]),
        "furniture/sofa": picks(["sofa"]) + [Pick("sofa_2", room=SIDES)],
        "furniture/table": picks(["table"]),
        "furniture/desk": picks(["classroomdesk"]) + CUBICLES,
        "furniture/drawer": picks(["metaldrawer", "metaldrawer_2", "woodendrawer", "woodendrawer_2", "officedrawers_1",
                                   "officedrawers_2"]),
        "furniture/cabinet": picks(["metalcabinet", "metalcabinet_2", "woodencabinet", "woodencabinet_2"])
                             + [Pick("cabinet", room=BESIDE_UP)],
        "furniture/wardrobe": [Pick(b, room=UP) for b in ("lockers", "lockers_2")],
        "furniture/bed": [Pick(b, room=BEHIND) for b in ("bed", "medical_bed")],
        "furniture/bath": [Pick("bathtub", room=BEHIND)],
        "furniture/toilet": picks(["closestool"]),
        "furniture/sink": picks(["washbasin"]),
        "furniture/fridge": [Pick(b, room=UP) for b in ("fridge", "fridge_2")],
        "furniture/freezer": [Pick("freezer", room=BESIDE)],
        "furniture/microwave": picks(["microwaveoven"]),
        "furniture/stove": picks(["electricoven"]),
        "furniture/washer": picks(["washingmachine"]),
        "furniture/tv": picks(["oldtv", "oldtv_2", "oldtv_3"]),
        "furniture/computer": picks(["crt", "crt_2", "crt_3", "monitor", "monitor_2"]),
        "furniture/lamp": picks(each("tablelamp{}", ["", "_2", "_3", "_4"])),
        "furniture/bin": picks(["trashcan", "trashcan_2", "indoorgarbagebin"]),
        "furniture/crate": picks(["woodencrate", "weaponbox", "plasticbox", "plasticbox_2", "carton", "carton_2"]),
        "furniture/ceiling_fan": picks(["ceilingfan"], wide=True),
        "decor/hanging_light": picks(each("fluorescentlamp_{}", [1, 2, 3]) + each("roundlamps{}", ["", "_2", "_3"])),
        "decor/exit_sign": picks(["exit", "exit_2", "exit_3"]),
        "decor/curtain": picks(each("{}curtains", ["white", "grey", "blue", "green", "red", "yellow"])),
        "decor/desk": picks(["phone", "folder_1", "folder_2", "book", "bookpile", "bookpile_2", "globe", "radio",
                             "microphone", "tablelamp"]),
        "decor/surface": picks(["cup", "cup_2", "bottle", "bottle_2", "plate", "kettle", "teapot", "jar", "ziptopcan",
                                "firstaidkit", "coffee"]),
        "decor/floor": picks(each("{}luggage", ["black", "blue", "green", "grey", "khaki", "red"])
                             + ["knapsack", "teddybear", "toolbox", "bucket", "pottedplant", "pottedplant_2", "printer"])
                       + [Pick("waterdispenser", room=UP)],
        "decor/wall": picks(["calendar", "calendar_2", "corkboard", "mirror", "blackboard", "blackboard_2",
                             "fire_extinguisher", "radiator"]),
        "shop/till": picks(["cashregister"]),
        # ---- an Apocalypse world's own
        # (blood_2 and blood_3 are splats on a wall: with the wall pieces)
        "decor/grim_floor": picks(each("blood{}", ["", "_4", "_5", "_6"])
                                  + each("remains_{}", [1, 2, 3, 4, 5, 6, 7, 8, 9, 10])
                                  + each("glassshards{}", ["", "_2", "_3"])
                                  + ["newspaper", "newspaper_2", "wastepaper_1", "wastepaper_2", "trashbag", "trashbag_2",
                                     "trashbag_3"], wide=True),
        "decor/grim_surface": picks(["drug", "bottle", "bottle_2", "ziptopcan", "ammunitionbox"]),
        "decor/grim_wall": picks(["bullethole", "crack", "missingpersonnotice", "blood_2", "blood_3"]),
        # ---- cars of blocks for a car park's bays: whole ones, and the wrecks a ruined one takes
        "fittings/block_car": RUNNING,
        "fittings/block_car_wreck": WRECKS,
        # ---- stood by the spawn files below (a piece is laid out by this map whatever places it)
        "decor/street": [AMBULANCE, Pick("publictelephone", room=UP), Pick("motorcycle", wide=True), Pick("motorcycle_2", wide=True),
                         Pick("bodybag", wide=True), Pick("woodenpallets", wide=True), Pick("sandbag", wide=True)]
                        + picks(["fire_hydrant", "trafficcone", "oildrum", "shopping_cart", "stroller", "wheelchair",
                                 "gravestone", "trashcan_3", "trashcan_4", "warningpost", "isolationbarrier_1"], wide=True),
    },
    spawns={
        # any city
        "hydrant": {"block": "doomsday_decoration:fire_hydrant", "at": "sidewalk", "odds": 0.05, "districts": BUILT},
        "phone_box": {"block": "doomsday_decoration:publictelephone", "at": "sidewalk", "odds": 0.03,
                      "districts": ["lowrise", "midrise", "shopping", "municipal"]},
        "motorcycle": {"block": "doomsday_decoration:motorcycle", "at": "sidewalk", "odds": 0.02, "districts": BUILT},
        "cone": {"block": "doomsday_decoration:trafficcone", "at": "sidewalk", "odds": 0.25, "count": 1, "count_max": 3,
                 "districts": ["construction"]},
        "shopping_cart": {"block": "doomsday_decoration:shopping_cart", "at": "sidewalk", "odds": 0.04,
                          "districts": ["shopping"]},
        # Apocalypse: the streets
        "wreck_car": wreck("discardredcar_1", 0.3), "wreck_car_b": wreck("discardwhitecar_1", 0.3),
        "wreck_car_c": wreck("discardgreycar_1", 0.3), "wreck_jeep": wreck("discardgreenjeep_1", 0.2),
        "wreck_van": wreck("discardyellowvan_1", 0.2), "wreck_police": wreck("discardpolicecar_1", 0.1),
        "wreck_pickup": wreck("discardbluepickuptruck", 0.2), "wreck_wagon": wreck("discardkhakistationwagon", 0.2),
        # an ambulance left where it stopped, in the civic district (where the hospitals are)
        "abandoned_ambulance": dict(wreck("ambulance_1", 0.3), districts=["municipal"]),
        "wreck_motorcycle": {"block": "doomsday_decoration:motorcycle_2", "at": "sidewalk", "styles": RUIN, "odds": 0.04},
        "sandbags": {"block": "doomsday_decoration:sandbag", "at": "sidewalk", "styles": RUIN, "odds": 0.08, "row": 3,
                     "districts": ["municipal", "midrise", "highrise"]},
        "barrier": {"block": "doomsday_decoration:isolationbarrier_1", "at": "sidewalk", "styles": RUIN, "odds": 0.08,
                    "row": 3, "districts": ["municipal", "midrise", "highrise", "shopping"]},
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
        "remains": {"block": "doomsday_decoration:remains_1", "at": "alley", "styles": RUIN, "odds": 0.08},
        "remains_b": {"block": "doomsday_decoration:remains_5", "at": "sidewalk", "styles": RUIN, "odds": 0.05},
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
        "missing_notice": {"block": "doomsday_decoration:missingpersonnotice", "at": "facade:1-2", "styles": RUIN,
                           "odds": 0.08, "lots": ["structure", "road"], "grounded": True},
        "bullet_holes": {"block": "doomsday_decoration:bullethole", "at": "facade:1-3", "styles": RUIN, "odds": 0.06,
                         "lots": ["structure", "road"], "grounded": True},
        # more of the ruin, and more kinds of it (owner, 2026-12-10: "the remains and lots of dilapidated items - I
        # think we can dial up"): every entry above that is only for a ruin had its odds raised by half to double,
        # and these are the pieces' other shapes
        "blood_c": {"block": "doomsday_decoration:blood_4", "at": "sidewalk", "styles": RUIN, "odds": 0.06},
        "blood_d": {"block": "doomsday_decoration:blood_5", "at": "outdoors", "lots": ["road"], "styles": RUIN, "odds": 0.06},
        "blood_e": {"block": "doomsday_decoration:blood_6", "at": "alley", "styles": RUIN, "odds": 0.06},
        "remains_c": {"block": "doomsday_decoration:remains_3", "at": "sidewalk", "styles": RUIN, "odds": 0.04},
        "remains_d": {"block": "doomsday_decoration:remains_9", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                      "odds": 0.05},
        "remains_e": {"block": "doomsday_decoration:remains_4", "at": "alley", "styles": RUIN, "odds": 0.06},
        "remains_f": {"block": "doomsday_decoration:remains_8", "at": "alley", "styles": RUIN, "odds": 0.05},
        "shards_b": {"block": "doomsday_decoration:glassshards_2", "at": "sidewalk", "styles": RUIN, "odds": 0.08},
        "shards_c": {"block": "doomsday_decoration:glassshards_3", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                     "odds": 0.08},
        "newspaper_b": {"block": "doomsday_decoration:newspaper_2", "at": "sidewalk", "styles": RUIN, "odds": 0.06},
        "trashbags_c": {"block": "doomsday_decoration:trashbag_3", "at": "sidewalk", "styles": RUIN, "odds": 0.08},
        "gastank": {"block": "doomsday_decoration:gastank", "at": "alley", "styles": RUIN, "odds": 0.05},
        "cones_down": {"block": "doomsday_decoration:trafficcone_2", "at": "outdoors", "lots": ["road"], "styles": RUIN,
                       "odds": 0.08},
        "cones_down_b": {"block": "doomsday_decoration:trafficcone_3", "at": "sidewalk", "styles": RUIN, "odds": 0.06},
        "road_barrels": {"block": "doomsday_decoration:anticollisionbucket", "at": "outdoors", "lots": ["road"],
                         "styles": RUIN, "odds": 0.05, "count": 1, "count_max": 2},
        "handcart": {"block": "doomsday_decoration:dolly", "at": "alley", "styles": RUIN, "odds": 0.04},
        "medical_box": {"block": "doomsday_decoration:medicalbox", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                        "districts": ["municipal", "midrise", "highrise"]},
        "oil_tank": {"block": "doomsday_decoration:oiltank", "at": "alley", "styles": RUIN, "odds": 0.05},
        "generator": {"block": "doomsday_decoration:generator", "at": "alley", "styles": RUIN, "odds": 0.04},
        "floodlight": {"block": "doomsday_decoration:floodlight", "at": "sidewalk", "styles": RUIN, "odds": 0.04,
                       "districts": ["municipal", "midrise", "highrise"]},
        "sandbags_b": {"block": "doomsday_decoration:sandbag_2", "at": "sidewalk", "styles": RUIN, "odds": 0.06,
                       "row": 4, "districts": ["municipal", "midrise", "highrise", "shopping"]},
        "roadblock": {"block": "doomsday_decoration:isolationbarrier_3", "at": "outdoors", "lots": ["road"],
                      "styles": RUIN, "odds": 0.05, "row": 4},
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
    })
