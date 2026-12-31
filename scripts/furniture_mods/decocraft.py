"""Decocraft (`decocraft`): Forge 1.20.1 (3.0.4, 3,987 blocks) and NeoForge 1.21.1 (3.0.11, 3,529). Every block
here has the same id in both (they differ in the lit "flipbook" blocks, which are not used).

Its models are not Minecraft's: each block's model file names a Blockbench file (`models/bbmodel/*.bbmodel`) read
by the mod's own loader, so `furniture_table`'s checker cannot measure them (every reach reads `-`). They were
measured from the Blockbench files instead, by the loader's own rule (`BlockbenchBakery.bakeVertex`: a cube's
x, y, z is the cell's x/16 + 0.5, y/16, z/16 + 0.5, less a `root_node` locator; no axis is flipped, and the
blockstate's `y` turns it), and `wide`/`room` below are from those figures.

Measured (unrotated variant `facing=north`, the only property any block has): a chair's, an armchair's and a
couch's back, a toilet's cistern, a cabinet's, a locker's and a filing cabinet's back panel, a mirror's, a
sconce's and a calendar's wall, a monitor's and a laptop's screen (keys to the north), a kitchen sink's tap are
on the SOUTH side; a drawer's handle, a stove's dials and door, a fridge's, a washer's and a microwave's door, a
television's screen, a till's keys and a mailbox's door are on the NORTH: `facing` is the way a piece fronts
(the mod sets it to face the player who places it), offset 0 in every family measured. No exception was found.

A lit lamp or an open door is a block of its own (`*_on`, `*_open`): the `_on` lamps are used, nothing open.

Many pieces are ONE block drawn over more than its cell; each names the cells it fills (`room`):
  * two high: the small fridge, the floor lamp, the filing cabinet, the open wardrobe (`closet_4`), the coat
    stand, the standing mirror, the wall mirrors (drawn from 5 or 8 px up to 24), the clothes racks, the
    mailbox on its post (26 px), the vending machine (36 px: its top 4 px are in a third cell, not held);
  * three high: the cupboard (`closet_6`) and the bus stop sign;
  * two wide: the wardrobe `closet_2`, which runs a cell to the WEST of its block when it faces north (`right`).

A piece of several BLOCKS is laid out by hand (`parts`; `right` is west when the piece faces north):
  * a couch is `couch_left` (arm on the west), `couch_middle`, `couch_right` (arm on the east): the sitter's left
    and right. Written from the right end: middle at right 1, left end at right 2. Only a caller with three
    cells takes one (a room file); a lounge's run is cut from `couch_middle` or armchairs, one cell each.
    (The rattan couch names its ends the other way round, the viewer's: `rattan_couch_left` has its arm on the
    EAST. Not used; said here for whoever adds it.)
  * a desk two wide is `modular_desk_right` (legs on the east) with `modular_desk_left` at right 1, or the
    drawer unit `modular_desk_drawers` with `modular_desk_left` at right 1; the drawers front the sitter;
  * a kitchen sink is `sink_cabinet` (11 px high) with `kitchen_sink` in the cell above, whose worktop is drawn
    5 px down into the cabinet's cell (flush with a `bottom_cabinet` beside it); a bathroom's is
    `bathroom_counter` with a basin stood on it.

Not used, and why:
  * beds (382): one block, and its own cell is the HEAD with the foot drawn a cell to the front; the bedroom
    stands a bed by its foot cell with the head behind it, so one would stand a cell off its wall. The double
    bed is also 40 px long over three cells, and the day bed 48;
  * bathtubs: one block two cells wide ACROSS its facing; the bath pool is for pieces two cells deep;
  * the large fridge (two wide, 41 px high), the large televisions (three cells wide), `monitor_2` and
    `monitor_3` (two and three), pianos, pool and casino tables, the china cabinet, the diner booth and long
    tables, the kotatsu, the picnic table, the treadmill, the food carts, the dumpster: too big for their pools;
  * `closet_7` (two wide, three high) and the small wall television would fit, and are left out to keep the
    wardrobe and wall pools short;
  * the grandfather clock: three cells high, and the floor pool takes two;
  * lockers, school desks and chairs, gym and casino pieces, instruments, playground pieces: no pool for them;
  * top cabinets, towel bars, shower systems: nothing hangs a wall cupboard or fits a shower yet;
  * the bird cage: it hangs by a chain from a ceiling two cells above its block, and the pet pool stands its
    pieces on the floor;
  * the flags, `*_dpop_*` figures, posters, neon signs, cereal bowls and everything seasonal: novelties;
  * the stop sign (belongs at a junction, and a spawn file cannot say so).

`ceiling_fan_*`, `cuckoo_clock` and `vending_machine_soda` are the mod's "animated" kind: drawn by
their block entity, not by a baked model. They are here because nothing else fills their place; look at them
first if anything in a generated room is invisible.
"""
from furniture_table import Mod, Pick, Part, picks, each

UP = [(0, 1, 0)]                                  # two cells high
UP2 = [(0, 1, 0), (0, 2, 0)]                      # three cells high
BESIDE_UP = [(1, 0, 0), (0, 1, 0), (1, 1, 0)]     # two wide (to its right: west when it faces north), two high

BUILT = ["lowrise", "midrise", "highrise", "shopping", "municipal"]


def couch(colour):
    """Three seats, from the end with its arm on the east when the couch faces north."""
    return Pick(f"couch_right_{colour}", parts=[Part(f"couch_middle_{colour}", right=1),
                                                Part(f"couch_left_{colour}", right=2)])


def desk(first, wood):
    """A desk two cells wide: `first` (the plain end or the drawer unit) and the end with its legs on the west."""
    return Pick(f"modular_desk_{first}_{wood}", parts=[Part(f"modular_desk_left_{wood}", right=1)])


def sink(base, basin):
    return Pick(base, parts=[Part(basin, up=1)])


MOD = Mod(
    "decocraft", "Decocraft", offset=0,
    table={
        # ---- seats and tables
        "furniture/chair": picks(each("chair_1_{}", ["oak", "spruce", "white"])
                                 + each("chair_2_{}", ["birch", "cherry", "black"])
                                 + each("office_chair_{}", ["oak", "black", "white"])
                                 + ["bistro_chair", "stool_3_oak"]),
        "furniture/sofa": picks(each("couch_middle_{}", ["gray", "cream", "blue", "leather_brown"])
                                + each("armchair_{}", ["dark_gray", "green", "leather_black"]))
                          + [couch(c) for c in ("gray", "red", "leather_brown")],
        "furniture/table": picks(each("kitchen_table_{}", ["oak", "spruce", "white"])
                                 + each("wooden_table_{}", ["birch", "cherry", "ebony"])
                                 + each("restaurant_table_1_{}", ["white", "gray"])),
        "furniture/desk": picks(each("modular_desk_drawers_{}", ["oak", "spruce"]))
                          + [desk("right", w) for w in ("oak", "birch", "black")]
                          + [desk("drawers", w) for w in ("cherry", "ebony", "white")],
        # ---- storage
        "furniture/drawer": picks(each("bedside_table_{}", ["oak", "birch", "spruce", "white"])
                                  + each("closet_3_{}", ["oak", "cherry", "white"])),
        "furniture/wardrobe": [Pick(f"closet_4_{w}", room=UP) for w in ("oak", "spruce", "white")]
                              + [Pick(f"closet_2_{w}", room=BESIDE_UP) for w in ("oak", "birch", "white")]
                              + [Pick(f"closet_6_{w}", room=UP2) for w in ("oak", "ebony")],
        # a study's bookcase stands beside its desk: a filing cabinet does there
        "furniture/bookshelf": [Pick(f"filing_cabinet_{w}", room=UP) for w in ("oak", "black", "white")],
        # ---- kitchen: a run of `bottom_cabinet_2` (drawers), `bottom_cabinet_1` (doors) at its end
        "furniture/counter": picks(each("bottom_cabinet_2_{}", ["oak", "birch", "spruce", "white", "black"])),
        "furniture/cabinet": picks(each("bottom_cabinet_1_{}", ["oak", "birch", "spruce", "white", "black"])
                                   + each("wine_cabinet_1_{}", ["oak", "ebony"])),
        "furniture/sink": [sink("sink_cabinet_oak", "kitchen_sink_silver"),
                           sink("sink_cabinet_spruce", "kitchen_sink_brass"),
                           sink("sink_cabinet_white", "kitchen_sink_black"),
                           sink("bathroom_counter_oak", "round_sink_silver"),
                           sink("bathroom_counter_white", "square_sink_black")]
                          + picks(each("wall_sink_{}", ["white", "blue", "mint"])),
        "furniture/stove": picks(["stove"]),
        "furniture/fridge": [Pick(f"fridge_small_{c}", room=UP) for c in ("silver", "black", "cream", "red")],
        "furniture/microwave": picks(["microwave"]),
        "furniture/toaster": picks(each("toaster_{}", ["silver", "black", "cream", "red"])),
        # a dryer and a dishwasher stand where a washing machine does
        "furniture/washer": picks(["washer", "dryer", "dishwasher"]),
        "furniture/bin": picks(["pedal_trash_can", "waste_basket_black", "waste_basket_silver"]),
        # ---- bathroom
        "furniture/toilet": picks(each("toilet_{}", ["white", "blue", "mint"])),
        # ---- lights and screens
        "furniture/lamp": picks(each("table_lamp_{}_on", ["white", "black", "gray", "clay"])
                                + each("table_lamp_tall_{}_on", ["white", "black"])),
        "furniture/floor_lamp": [Pick(f"floor_lamp_{c}_on", room=UP) for c in ("silver", "black", "brass", "gold")],
        "furniture/ceiling_fan": picks(each("ceiling_fan_{}_on", ["oak", "white", "black"])),
        "furniture/tv": picks(["crt_tv", "tv_small", "tv_old"]),
        "furniture/computer": picks(["monitor_1_black", "monitor_1_white", "laptop_black", "laptop_silver"]),
        "decor/hanging_light": picks(each("pendant_lamp_{}_on", ["white", "black", "silver", "brass"])
                                     + ["hanging_lamp_2_black_on", "hanging_lamp_3_brass_on"]),
        # ---- decoration
        "decor/wall": picks(["calendar", "cork_board", "dartboard", "cuckoo_clock", "sconce_1_silver_on",
                             "sconce_1_black_on", "sconce_2_brass_on"])
                      + [Pick(b, room=UP) for b in ("round_mirror_silver", "rectangular_mirror_black",
                                                    "arch_mirror_gold")],
        "decor/desk": picks(["office_phone_black", "office_phone_beige", "rotary_phone_black", "notebook_red",
                             "notebook_blue", "book_stack_1", "book_stack_3", "laptop_closed_silver",
                             "typewriter_black", "printer_white", "globe"]),
        "decor/surface": picks(["fruit_bowl", "tea_set_white", "tea_set_mint", "book_stack_2", "book_stack_4",
                                "alarm_clock_white", "rotary_phone_red", "disposable_coffee", "globe_antique"]),
        "decor/feast": picks(["apple_pie", "blueberry_pie", "pumpkin_pie", "raspberry_pie", "spaghetti", "salad",
                              "cheese_board"]),
        "decor/floor": picks(["backpack_black", "backpack_red", "teddy_bear_brown", "laundry_basket_rattan",
                              "tall_book_stack_1", "tall_book_stack_messy_1", "pet_bed"])
                       + [Pick(b, room=UP) for b in ("coat_stand_oak", "coat_stand_black", "standing_mirror_oak",
                                                     "standing_mirror_white")],
        # ---- shops
        "shop/till": picks(["cash_register", "vintage_cash_register"]),
        "shop/draper/wares": [Pick(b, room=UP) for b in ("clothes_rack_1", "clothes_rack_2")],
        "shop/greengrocer/wares": picks(["barrel_apples_red", "barrel_apples_green", "barrel_apples_mix",
                                         "barrel_carrots", "barrel_potatoes"]),
        "shop/cobbler/wares": picks(["closet_1_oak", "closet_1_white"]),  # a rack of shoes
        # ---- stood by the spawn files below (a piece is laid out by this map whatever places it)
        # ---- a house's mailbox, at its garden gate (8.2, Support/Gardens: in a world with gardens the two
        # "mailbox_*" spawn files below rest, they scattered them along the pavements)
        "fittings/house_mailbox": [Pick("mailbox_black", room=UP), Pick("mailbox_white", room=UP)],
        "decor/street": [Pick("bus_stop_sign", room=UP2), Pick("vending_machine_soda", room=UP),
                         Pick("mailbox_black", room=UP), Pick("mailbox_white", room=UP)]
                        + picks(["trash_can", "rolling_bin_green", "rolling_bin_blue", "trash_bag"]),
    },
    spawns={
        # on the pavements and in the alleys (cityworld:spawn; odds are by the chunk that matches)
        "mailbox_black": {"block": "decocraft:mailbox_black", "at": "sidewalk", "odds": 0.1,
                          "districts": ["neighborhood"]},
        "mailbox_white": {"block": "decocraft:mailbox_white", "at": "sidewalk", "odds": 0.1,
                          "districts": ["neighborhood"]},
        "bus_stop": {"block": "decocraft:bus_stop_sign", "at": "sidewalk", "odds": 0.04, "districts": BUILT},
        "vending_machine": {"block": "decocraft:vending_machine_soda", "at": "sidewalk", "odds": 0.03,
                            "districts": ["shopping", "lowrise", "midrise"]},
        "trash_can": {"block": "decocraft:trash_can", "at": "sidewalk", "odds": 0.08, "districts": BUILT},
        "rolling_bin_green": {"block": "decocraft:rolling_bin_green", "at": "alley", "odds": 0.15,
                              "districts": ["lowrise", "midrise", "neighborhood"]},
        "rolling_bin_blue": {"block": "decocraft:rolling_bin_blue", "at": "alley", "odds": 0.15,
                             "districts": ["lowrise", "midrise", "neighborhood"]},
        "trash_bag": {"block": "decocraft:trash_bag", "at": "alley", "odds": 0.12, "count": 1, "count_max": 2,
                      "districts": ["lowrise", "midrise", "industrial"]},
    })
