"""Cluttered (`cluttered`): Forge 1.20.1 and NeoForge 1.21.1, both 3.0.3, the same 1,012 ids, blockstates and
models (compared file by file), and the same part tables in both jars' classes. Needs nothing else.

Its models all front NORTH; what `facing` means is decided by which variant is left unrotated, and the mod has
two families:
  * its one-cell pieces (chairs, stools, end tables, counters, the stove, toasters, the safe, loose things)
    leave `facing=north` unrotated: a chair's back, a sink's taps, the stove's pipe and a wall clock's wall are
    on the SOUTH side, a counter's doors and an end table's drawer on the north. `facing` is the way a piece
    fronts, offset 0: the table's usual.
  * its many-cell pieces (`part`: armchairs, sofas, tables, desks, beds, fridges, cabinets, standing lamps),
    its televisions, its lanterns and the cardboard box leave `facing=south` unrotated, and there an
    armchair's and a fridge's back and a bulletin board's wall are on the south side too, a television's
    screen on the north: `facing` is the piece's BACK, offset 180 (the mod sets it to the way the player
    looks as he places it).

`part` is numbered by the block's own table (`MULTIBLOCK_SHAPE[up][across][along]`, read from each class with
javap; across is to the right of a player looking along `facing`, along is further that way), so in the frame
a layout is written in (stand where `facing` points and look back) part 2 of a two-wide piece is at right -1,
a bed's head at back -1, and a two-high piece's part 2 is above. Each layout was drawn from its part models
and reads as one piece: the armchair's arms are on the outside, the desk's drawers under its gallery.

A room's plain pick takes pieces one cell across, so the two-cell seats and tables here (the armchairs, love
seat and sofas in `furniture/sofa`, the two-cell and four-cell tables) wait for a placer that asks for the
width; the desks, wardrobes, bookcases, the dresser, the bed and the fridges are picked today.

Not used: the building blocks (wallpapers, tiles, bricks, pillars, doors, windows, fences, the woods and their
plain cube bookshelves, planter boxes, the cube jam jars); the kitchen sets' `cabinet`s, which are wall
cupboards for over a worktop (ten pixels deep, handles at the bottom edge: no pool hangs anything there) and
their corner pieces (a run here is straight); the two-cell sinks; the darkwood beds (two by three: a bedroom
asks for two by two at most), the mushroom beds, tables and wardrobes, the apple, ghost and fish chairs and
the pink and purple kitchens (novelties); `fwish_bookcase` (two by three); pride flags, garlands, plushies but
the teddy bear, the hanging plant pots (two cells high from the ceiling), the `moon` and `stars` pendants
(flat crosses), bicycles and the wedding arch (out of doors).
"""
from furniture_table import Mod, Pick, picks, each

BACK = 180  # the `part` pieces, the televisions and the lanterns: `facing` is the back
KITCHENS = ["white", "brown", "light_green", "yellow"]


def wide(block):
    """Two cells side by side."""
    return Pick(block, offset=BACK, first={"part": "1"}, cells=[(-1, 0, 0, {"part": "2"})])


def tall(block):
    """Two cells, one over the other."""
    return Pick(block, offset=BACK, first={"part": "1"}, cells=[(0, 1, 0, {"part": "2"})])


def square(block):
    """Two wide and two high (a desk, a cupboard, a bookcase)."""
    return Pick(block, offset=BACK, first={"part": "1"},
                cells=[(-1, 0, 0, {"part": "2"}), (0, 1, 0, {"part": "3"}), (-1, 1, 0, {"part": "4"})])


def high(block):
    """Two wide and three high (a wardrobe)."""
    return Pick(block, offset=BACK, first={"part": "1"},
                cells=[(-1, 0, 0, {"part": "2"}), (0, 1, 0, {"part": "3"}), (-1, 1, 0, {"part": "4"}),
                       (0, 2, 0, {"part": "5"}), (-1, 2, 0, {"part": "6"})])


def hung(block):
    """A lantern that is told where it is by `place_state`: under a ceiling here."""
    return Pick(block, offset=BACK, place_state="ceiling")


MOD = Mod(
    "cluttered", "Cluttered", offset=0,
    alone={"occupied": "false", "open": "false"},
    table={
        "furniture/chair": picks(["cottage_chair", "cottage_chair_cushioned", "imperial_chair", "pastel_chair",
                                  "darkwood_stool", "button_stool", "rover_stool", "pastel_stool"]),
        # two cells each: an armchair is one seat across both, `darkwood_chair` the same in wood
        "furniture/sofa": [wide(b) for b in each("armchair_{}", ["white", "gray", "brown", "red", "blue"])
                           + ["cottage_armchair", "darkwood_chair_quilted", "darkwood_sofa_quilted",
                              "darkwood_sofa_geometric", "lovely_love_seat_basic"]],
        "furniture/table": picks(["endtable_wood", "endtable_charcoal", "cottage_side_table", "darkwood_endtable",
                                  "rose_end_table", "lunar_observatory_pedestal_table"])
                           + [wide(b) for b in ("table", "table_with_white_tablecloth", "imperial_table",
                                                "lunar_observatory_table", "pastel_table")]
                           + [Pick("darkwood_table", offset=BACK, first={"part": "1"},
                                   cells=[(-1, 0, 0, {"part": "2"}), (0, 0, -1, {"part": "3"}),
                                          (-1, 0, -1, {"part": "4"})])],
        # two wide, a low gallery of drawers on top: the `cluttered` ones have papers and a lamp on them
        "furniture/desk": [square(b) for b in ("desk_brown", "desk_green", "desk_brown_cluttered",
                                               "desk_green_cluttered")],
        # foot and head as the game's bed: the head one cell along `facing`
        "furniture/bed": [Pick("pastel_bed", offset=BACK, first={"part": "1"}, cells=[(0, 0, -1, {"part": "2"})])],
        "furniture/counter": picks(each("kitchen_set_{}_counter", KITCHENS)),
        "furniture/sink": picks(each("kitchen_set_{}_counter_sink", KITCHENS)),
        "furniture/cabinet": picks(["pastel_cabinet"]) + [tall("china_cabinet")],
        "furniture/drawer": picks(["nightstand_green", "sweetheart_counter_drawers", "black_cat_counter_drawers"])
                            + [wide("mermaid_dresser")],
        "furniture/wardrobe": [high("pastel_wardrobe")]
                              + [square(b) for b in ("havana_cabinet", "dorado_cabinet", "murex_cabinet")],
        "furniture/bookshelf": [tall("small_bookcase"), tall("cottage_bookcase"), square("bamboo_bookshelf"),
                                square("darkwood_cabinet")],
        "furniture/shelf": picks(["small_shelf", "small_shelf_pink"]),
        # lower and upper half; `open` is its door
        "furniture/fridge": [tall(b) for b in each("retro_fridge_{}", ["white", "black", "red", "turquoise",
                                                                      "yellow"])],
        "furniture/stove": picks(["tarrytown_stove"], lit="false"),
        "furniture/toaster": picks(each("retro_toaster_{}", ["white", "black", "red", "turquoise"])),
        # `channel` is the picture on its screen
        "furniture/tv": picks(["blue_mushroom_tv", "red_mushroom_tv"], offset=BACK, vary=["channel"]),
        "furniture/lamp": picks(["flower_desk_lamp", "honeycomb_lamp", "blue_mushroom_lamp", "red_mushroom_lamp"]),
        "furniture/floor_lamp": [tall("cottage_standing_lamp"), tall("antique_standing_lamp")],
        "decor/hanging_light": picks(each("osson_pendant_{}", ["white", "black", "brown", "sage_green", "red"]))
                               + [hung("sea_gem_lantern"), hung("hoppin_park_lantern"), hung("pastel_light")]
                               + picks(["caged_bulb"], facing="down"),
        "decor/surface": picks(["assorted_glass_jars", "wine_bottles", "salt_pepper_shakers", "flower_tea_kettle",
                                "cat_mugs_cluttered", "croissant", "cinnamon_bun", "mini_cactus_set",
                                "glass_vase_of_flowers", "traditional_radio", "record_player_brown"])
                         + picks(["jam_jars"], stacked="false"),
        "decor/desk": picks(["stack_of_books", "row_of_small_books", "book_open", "paper_pile", "envelope_stack",
                             "office_supplies_a", "office_supplies_b", "yellow_notepad", "sketchbook_single",
                             "filing_box", "lunar_observatory_globe", "rover_mug"]),
        "decor/floor": picks(["small_bush", "plant_ladder", "seaweed_planter", "cat_plant_pot_black",
                              "cat_plant_pot_orange", "steampunk_globe", "newspaper_pile_tall", "teddy_bear"])
                       + picks(["cardboard_box_open"], offset=BACK, vary=["open_state"]),
        # the flat ones lie on a floor or a ceiling as well: `face` says which
        "decor/wall": picks(["darkwood_clock", "hanging_shelves_pottery", "hanging_shelves_plants",
                             "row_of_small_books_shelved", "mini_hanging_terrariums", "colosseo_wall_lantern"])
                      + picks(["polaroids_a", "polaroids_b", "antique_map"], face="wall")
                      + [wide("bulletin_board"), wide("bulletin_board_cluttered")],
        "decor/feast": picks(["berry_cake"], bites="0")
                       + picks(["pancake_stack", "croissant", "chocolate_croissant", "blueberry_muffin",
                                "sliced_bread", "ham_sandwich"]),
        "decor/stove_top": picks(["flower_tea_kettle"]),
        # the mannequin stood in offices from the floor pool, and the spools and the bolts of fabric were walls
        # (they are in #minecraft:wool): a draper's, and nowhere else (owner, 2026-12-10)
        "shop/draper/wares": [tall("sewing_mannequin")]
                             + picks(each("spool_of_thread_{}", ["green", "pink", "purple", "yellow"]))
                             + picks(["fabric_bolts"]),
        "shop/bookshop/wares": [tall("small_bookcase")],
        # the gumball machines (drawn whole by the lower cell: the upper one's model is empty) were in shop/wares,
        # which every trade without wares of its own takes: five of them in a weaponsmith's (owner, 2026-12-10).
        # One where sweets are sold, and in malls (the spawns below).
        "shop/newsagent/wares": picks(["newspaper_pile_tall"]) + [tall("gumball_machine_blue")],
        "shop/greengrocer/wares": picks(["basket_of_produce"]) + [tall("gumball_machine_red")],
    },
    spawns={
        # a mall has a few on its floors (odds are by the chunk of the mall)
        "mall_gumballs_red": {"block": "cluttered:gumball_machine_red", "lots": ["MallLot"], "at": "indoors",
                              "odds": 0.08},
        "mall_gumballs_blue": {"block": "cluttered:gumball_machine_blue", "lots": ["MallLot"], "at": "indoors",
                               "odds": 0.08},
    })
