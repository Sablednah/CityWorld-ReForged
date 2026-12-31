#!/usr/bin/env python3
"""Offices and shops as generated, floor by floor: a text map, counts, and fault counts that must be zero.

For judging a planned office or shop floor (8.2: Support/OfficePlan, Support/ShopPlan) without a game: each floor of
each office building and each shop's ground floor is read from the saved blocks, WALKED at feet level (as
scripts/floor_plan.py walks a floor: doors are walked through, furniture is not, nobody climbs), drawn, and counted.

usage: office_shop_map.py <world dir> [--kind office|shop|corner|civic|library|station|depot|factory] [--box cx0 cz0 cx1 cz1] [--maps N] [--only cx,cz[,floor][;...]]
                          [--planted] [--list] [--rim] [--y0 66] [--step 4]
  <world dir> holds region/ and the probe's latest.log (its PLANvWORLD lines say which chunk is which lot).
  --maps N     print the first N floors' maps (default 0: totals only); --only prints that building's floors.
  --planted    prove the fault counts: plant one fault of each kind in a copy of a clean floor and count again.

`civic` is a GovernmentBuildingLot (city hall, courthouse, school) and `library` a LibraryBuildingLot: judged as an office
floor is, 8.2's Support/CivicPlan. `station` is a building kind from data, `depot` a WarehouseBuildingLot, `factory` a
FactoryBuildingLot (its walled halls: a fenced yard has no roof): every level of the first that is a floor, whatever its
storeys' height, and the one hall of the others.

What is counted, per floor (a building's connected chunks of one lot class):
  cells        walkable indoor floor;  parts: the pieces it falls into
  rooms        pieces of floor when every door is shut (an open floor is one room)
  desks/seats  office desks and the chairs at them;  meeting: tables of four or more cells in a row
  private      rooms shut by a door that hold a desk;  partitions, coolers, copiers, whiteboards: by block
  tills/rows   a shop's tills, and its runs of three or more shelf cells in a line
Faults (each must be 0):
  unreachable      walkable floor that cannot be walked to from the stairs (or, on the ground, a street door)
  seat_cut_off     a seat with no reachable floor beside it
  door_blocked     a door with furniture in the cell before or behind it
  room_no_door     a shut room with a desk in it and no door
  partition_alone  a partition that joins neither another nor a wall: a bare post
  toilet_cut_off   a toilet or a basin nobody can stand at
  shelf_cut_off    a shelf with no reachable floor beside it (a row that blocks its own way back)
  no_checkout      a shop with no till
  checkout_far     a shop whose till is further from its entrance than half its shelves are (it is not met first);
                   the entrance is the street door that suits it best (a shop at a corner has two, and one counter),
                   else where it is walked into from the shop beside it
  shelf_to_wall    a shelf that fronts a wall or another piece, not floor (only shelves whose block has a facing)
A shop is ONE CHUNK of a store building (each has its own trade, keeper and sign), its ground floor; the floors over
it are walked and counted, but owe no till.
What vanilla stands in for a pool's piece is known too: a slab in the top half of its block is a desk (a shelf in a
shop), two stained panes one on the other with no outdoors beside them a partition, white quartz under grey carpet a
photocopier, a vanilla shelf over anything (or on a wall) a shelf of goods. One hung on a wall at head height, a ladder standing in for a whiteboard and a pack's
own whiteboard are a few pixels deep: the floor before them is walked.

A corner shop (--kind corner) is a house: its ground floor is judged as a shop's is, `at_home` (a fault) counts what
belongs to a home on it (a bed, a sofa, a cooker, a bath, a toilet ...); on the floor above, `no_bed`, `no_kitchen`,
`no_bathroom` and `no_seat` are faults, and `shop_goods` counts racks and tills up there.

The stand-ins of the test pack (packs/standins: glazed terracotta, one colour a role) are known by name, so a
world made with that pack and no furniture mod is counted exactly; a pack's own blocks are known by words in
their names (desk, chair, partition, shelf, rail, chiller, checkout, till ...). Read a map before believing a number.
"""
import os, re, sys, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from region_dump import block_at_fn

AIR = {'air', 'cave_air', 'void_air'}
WAYS = ((1, 0), (-1, 0), (0, 1), (0, -1))
FACE = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}

# the test pack's stand-ins: block -> role
STANDIN = {
    'mud_brick_wall': 'partition', 'brown_glazed_terracotta': 'meeting_table', 'white_glazed_terracotta': 'whiteboard', 'ladder': 'whiteboard',
    'light_blue_glazed_terracotta': 'water_cooler', 'gray_glazed_terracotta': 'photocopier',
    'cyan_glazed_terracotta': 'checkout', 'yellow_glazed_terracotta': 'goods_shelf',
    'orange_glazed_terracotta': 'peg_shelf', 'magenta_glazed_terracotta': 'clothes_rail',
    'lime_glazed_terracotta': 'chiller',
}
# a pack's own blocks, by a word in the name (first match wins)
WORDS = (('toilet', 'toilet'), ('stall_panel', 'stall'), ('basin', 'basin'), ('filing', 'filing'), ('partition', 'partition'), ('cubicle', 'partition'), ('meeting_table', 'meeting_table'),
         ('whiteboard', 'whiteboard'), ('water_cooler', 'water_cooler'), ('photocopier', 'photocopier'),
         ('copier', 'photocopier'), ('checkout', 'checkout'), ('cash_register', 'till'), ('till', 'till'),
         ('goods_shelf', 'goods_shelf'), ('peg_shelf', 'peg_shelf'), ('pegboard', 'peg_shelf'),
         ('clothes_rail', 'clothes_rail'), ('clothing_rack', 'clothes_rail'), ('chiller', 'chiller'),
         ('fridge', 'chiller'), ('freezer', 'chiller'), ('desk', 'desk'), ('chair', 'seat'), ('stool', 'seat'),
         ('sofa', 'sofa'), ('couch', 'sofa'), ('counter', 'counter'), ('cabinet', 'cabinet'), ('drawer', 'cabinet'),
         ('bookshelf', 'shelf'), ('shelf', 'shelf'), ('barrel', 'stock'), ('chest', 'stock'), ('crate', 'stock'),
         ('table', 'table'))
JOB = {'lectern', 'composter', 'smoker', 'brewing_stand', 'cartography_table', 'fletching_table', 'stonecutter',
       'blast_furnace', 'smithing_table', 'grindstone', 'cauldron', 'loom'}
SHELFISH = {'goods_shelf', 'peg_shelf', 'clothes_rail', 'chiller', 'shelf'}
SYMBOL = {'toilet': 'u', 'stall': '|', 'basin': 'a', 'filing': 'f', 'partition': 'P', 'meeting_table': 'T', 'whiteboard': 'W', 'water_cooler': 'w', 'photocopier': 'x',
          'checkout': 'K', 'till': '$', 'goods_shelf': 'S', 'peg_shelf': 'g', 'clothes_rail': 'R', 'chiller': 'F',
          'desk': 'd', 'seat': 'c', 'sofa': 's', 'counter': 'k', 'cabinet': 'b', 'shelf': 'S', 'stock': 'B',
          'table': 't', 'job': 'J', 'plant': 'p', 'lamp': 'l', 'flight': '^', 'other': 'o'}


def quick(at):
    """The same reader, each column's sections unpacked once (a floor asks for the same cells a hundred times)."""
    cache = {}

    def read(x, y, z):
        key = (x >> 4, y >> 4, z >> 4)
        cells = cache.get(key)
        if cells is None:
            bx, by, bz = key[0] * 16, key[1] * 16, key[2] * 16
            cells = cache[key] = [at(bx + i, by + j, bz + k) for j in range(16) for k in range(16) for i in range(16)]
        return cells[((y & 15) * 16 + (z & 15)) * 16 + (x & 15)]
    return read


PLAIN = {}


def plain(name):
    short = PLAIN.get(name)
    if short is None:
        short = PLAIN[name] = name.split('[')[0].replace('minecraft:', '')
    return short


def prop(name, key):
    m = re.search(r'[\[,]' + key + r'=([a-z_0-9]+)', name)
    return m.group(1) if m else None


def is_door(name):
    n = plain(name)
    return n.endswith('_door') and 'trapdoor' not in n


def passable(name):
    n = plain(name)
    return (n in AIR or is_door(name) or n in ('light', 'snow', 'ladder') or 'hand_dryer' in n     # (a layer of snow; a ladder flat on a wall; walked past)
            or n in ('vine', 'glow_lichen', 'leaf_litter', 'short_grass', 'fern') # (what has grown in: it stops nobody)
            or n.endswith(('carpet', 'pressure_plate', '_button', 'lever', 'torch', '_sign', '_banner')))


def is_board(name):
    n = plain(name)
    # (a trapdoor stood open is a school's blackboard, three pixels deep)
    return 'whiteboard' in n or STANDIN.get(n) == 'whiteboard' or n.endswith('_trapdoor') and prop(name, 'open') == 'true'


def is_stairs(name):
    return plain(name).endswith('_stairs') or plain(name).endswith('_stair')


def role_of(f, h):
    """What stands in a cell, from its block at the feet and at the head; None for a wall or nothing."""
    n, hn = plain(f), plain(h)
    if n in STANDIN:
        return STANDIN[n]
    if (hn.endswith('_shelf') or hn.endswith('_slab') and prop(h, 'type') == 'top' and not n.endswith('_slab')) \
            and n not in AIR and 'glass' not in n:
        return 'stock' if n == 'barrel' else 'shelf'
    if n == 'smooth_quartz' and hn == 'gray_carpet':
        return 'photocopier'
    if n.endswith('_slab') and prop(f, 'type') == 'top':
        return 'top'       # a desk, or in a shop a shelf: the caller knows which
    if n in AIR:
        # something hung at head height over bare floor (a whiteboard on a wall, a sign)
        if is_board(h):
            return 'whiteboard'
        if hn in STANDIN:
            return STANDIN[hn]
        return None
    if n in JOB:
        return 'job'
    if n.endswith(('_fence', '_wall', 'iron_bars')) and hn.endswith(('pressure_plate', 'carpet')):
        return 'desk'      # CityWorld's own table: a post and a plate
    if hn == 'quartz_stairs' and not is_stairs(f):
        return 'till'      # the stair that stands for a till on a counter (Floor.till tells it from a step)
    if n.startswith('potted_') or n == 'flower_pot' or 'plant' in n:
        return 'plant'
    for word, role in WORDS:
        if word in n:
            return role
    if n.endswith('_fence') and (hn.endswith('lantern') or hn.endswith('_fence')):
        return 'lamp'
    if is_stairs(f):
        return 'seat'      # a stair is a chair (a flight's stairs are told apart by the caller)
    return None


class Floor:
    """One floor of one building: its cells as lists [i][j], i east, j south, from (x0, z0)."""

    def __init__(self, at, chunks, y, kind, n=0, house=False):
        self.kind, self.y, self.chunks, self.n = kind, y, sorted(chunks), n
        cx0 = min(c[0] for c in chunks); cx1 = max(c[0] for c in chunks)
        cz0 = min(c[1] for c in chunks); cz1 = max(c[1] for c in chunks)
        self.x0, self.z0 = cx0 * 16 - 1, cz0 * 16 - 1
        self.w, self.d = (cx1 - cx0 + 1) * 16 + 2, (cz1 - cz0 + 1) * 16 + 2
        rng_i, rng_j = range(self.w), range(self.d)
        g = lambda dy: [[at(self.x0 + i, y + dy, self.z0 + j) for j in rng_j] for i in rng_i]
        self.feet, self.head, self.under = g(0), g(1), g(-1)
        self.mine = [[((self.x0 + i) >> 4, (self.z0 + j) >> 4) in chunks for j in rng_j] for i in rng_i]
        # (two storeys and more: over the flight that comes up to a top floor there is nothing until the roof)
        def cover(n):
            return n not in AIR and not n.endswith('_leaves') and 'vine' not in n
        roof = self.roof = [[any(cover(plain(at(self.x0 + i, y + k, self.z0 + j))) for k in range(2, 14))
                             for j in rng_j] for i in rng_i]
        # indoors: what the open air, let in from beside the building, does not run into at feet height (a wall, a
        # door, a window or furniture stops it). An atrium is indoors with no ceiling for forty storeys; a ledge
        # outside a tower's walls is not, whatever hangs over it. Where a hole lets the air in to most of the floor
        # (a ruin, an open arch) the roof decides instead.
        open_ = [[passable(self.feet[i][j]) and passable(self.head[i][j]) and not is_door(self.feet[i][j])
                  for j in rng_j] for i in rng_i]
        air = [[False] * self.d for _ in rng_i]
        stack = [(i, j) for i in rng_i for j in rng_j if not self.mine[i][j] and open_[i][j]]
        for i, j in stack:
            air[i][j] = True
        while stack:
            i, j = stack.pop()
            for da, db in WAYS:
                a, b = i + da, j + db
                if 0 <= a < self.w and 0 <= b < self.d and open_[a][b] and not air[a][b]:
                    air[a][b] = True
                    stack.append((a, b))
        def shut(i, j):     # under a roof, with something standing on each of the four ways before the roof ends
            if not roof[i][j]:
                return False
            for da, db in WAYS:
                a, b = i + da, j + db
                while True:
                    if not (0 <= a < self.w and 0 <= b < self.d) or not roof[a][b]:
                        return False
                    if not open_[a][b]:
                        break
                    a, b = a + da, b + db
            return True
        walled = [(i, j) for i in rng_i for j in rng_j if open_[i][j] and self.mine[i][j] and shut(i, j)]
        # (a house: its yard may be fenced in, so that the air of the street does not run into it: by the roof)
        self.leaks = house or sum(1 for i, j in walled if air[i][j]) > len(walled) * 0.3
        within = {p for p in walled} if self.leaks else None
        def indoors(i, j):
            return (i, j) in within or roof[i][j] and not open_[i][j] if self.leaks else not air[i][j]
        self.roofed = [[indoors(i, j) for j in rng_j] for i in rng_i]
        # a flight's columns: a stair block anywhere in the storey above the feet, or the head of the flight below
        # (the quartz stair that stands for a till on a counter is no step: no other goes on from it)
        def step(i, j, k):
            return plain(at(self.x0 + i, y + k, self.z0 + j)) == 'quartz_stairs'
        self.till = [[step(i, j, 1) and plain(self.feet[i][j]) not in AIR and not is_stairs(self.feet[i][j]) and not any(
                      step(i + a, j + b, k) for a, b in WAYS for k in (0, 2)) for j in rng_j] for i in rng_i]
        self.flight = [[not self.till[i][j] and any(is_stairs(at(self.x0 + i, y + k, self.z0 + j)) for k in (1, 2, 3))
                        or is_stairs(self.under[i][j]) for j in rng_j] for i in rng_i]

    def inside(self, i, j):
        return 0 <= i < self.w and 0 <= j < self.d


def analyse(fl):
    """Walk the floor; returns (counts, faults, symbol rows)."""
    w, d = fl.w, fl.d
    fl.where = []       # the faults that have a cell: (kind, x, z)
    role = [[None] * d for _ in range(w)]
    walk = [[False] * d for _ in range(w)]
    wall = [[False] * d for _ in range(w)]
    glass = [[False] * d for _ in range(w)]
    for i in range(w):
        for j in range(d):
            f, h, u = fl.feet[i][j], fl.head[i][j], fl.under[i][j]
            pf, ph = passable(f), passable(h) or plain(f) in AIR and (plain(h).endswith('_shelf')
                    or is_board(h))  # hung flat on a wall: walked past
            # (a vanilla shelf on a wall at head height is five pixels deep: there is room to walk by)
            r = role_of(f, h)
            if r == 'seat' and is_stairs(f) and fl.flight[i][j]:
                r = 'flight'
            if plain(f) == 'quartz_stairs' and plain(h) == 'birch_trapdoor':
                r = 'toilet'
            if r is None and is_stairs(f):
                r = 'flight'
            # a first step of a flight: a stair at the feet with the next step above a cell beside it
            if r == 'seat' and is_stairs(f) and any(fl.inside(i + a, j + b) and fl.flight[i + a][j + b] for a, b in WAYS):
                r = 'flight'
            if r == 'till' and plain(h) == 'quartz_stairs' and not fl.till[i][j]:
                r = 'flight'
            if r == 'top':
                r = 'desk' if fl.kind == 'office' else 'shelf'
            glass[i][j] = 'glass' in plain(f) or 'glass' in plain(h)
            if r is None and plain(f).endswith('_stained_glass_pane') and plain(h) == plain(f) and fl.mine[i][j] and not any(
                    fl.inside(i + a, j + b) and passable(fl.feet[i + a][j + b]) and not (
                        fl.roofed[i + a][j + b] and fl.mine[i + a][j + b]) for a, b in WAYS):
                r = 'partition'     # no outdoors beside it: no window
                glass[i][j] = False
            role[i][j] = r
            if r is None and not pf and not ph:
                wall[i][j] = True
            elif r is None and not pf:
                role[i][j] = 'other'
            walk[i][j] = (pf and ph and plain(u) not in AIR and (fl.roofed[i][j] or is_door(f)) and fl.mine[i][j]
                          and role[i][j] in (None, 'whiteboard') and not is_stairs(u) or
                          pf and ph and is_stairs(u) and fl.mine[i][j])
            if role[i][j] == 'whiteboard' and pf and 'glazed' in plain(h):
                walk[i][j] = False   # a stand-in a whole block thick, at head height: nobody walks under it
            # (a ladder is three pixels deep, the City Kit's whiteboard two: walked past)
    # parts of the walkable floor; a part is served when the head of a flight is in it, or a street door opens on it
    part = [[-1] * d for _ in range(w)]
    sizes, served = [], []
    def flood(i0, j0, pid, shut_doors, grid):
        n, stack = 0, [(i0, j0)]
        grid[i0][j0] = pid
        cells = []
        while stack:
            a, b = stack.pop()
            n += 1
            cells.append((a, b))
            for da, db in WAYS:
                c, e = a + da, b + db
                if fl.inside(c, e) and walk[c][e] and grid[c][e] < 0 and not (shut_doors and is_door(fl.feet[c][e])):
                    grid[c][e] = pid
                    stack.append((c, e))
        return cells
    doors = [(i, j) for i in range(w) for j in range(d) if is_door(fl.feet[i][j]) and fl.mine[i][j]]
    def street_door(i, j):
        # a door with the open air (or another lot) on one side of it
        for da, db in WAYS:
            c, e = i + da, j + db
            if fl.inside(c, e) and passable(fl.feet[c][e]) and passable(fl.head[c][e]) and not (fl.roofed[c][e] and fl.mine[c][e]):
                return True
        return False
    street = [p for p in doors if street_door(*p)]
    for i in range(w):
        for j in range(d):
            if walk[i][j] and part[i][j] < 0:
                cells = flood(i, j, len(sizes), False, part)
                sizes.append(len(cells))
                ok = any(is_stairs(fl.under[a][b]) for a, b in cells) or any(p in street for p in cells)
                # a flight going up from here serves it too (the ground floor of a building with no street door)
                ok = ok or any(role[a + da][b + db] == 'flight' for a, b in cells for da, db in WAYS if fl.inside(a + da, b + db))
                served.append(ok)
    # a cell or three with neither a roof nor a way in is a gap between a tree and the wall outside, no floor
    for pid, size in enumerate(sizes):
        cells = [(i, j) for i in range(w) for j in range(d) if part[i][j] == pid] if not served[pid] and size <= 4 else []
        green = any('leaves' in n or 'vine' in n for a, b in cells for da, db in WAYS if fl.inside(a + da, b + db)
                    for n in (fl.feet[a + da][b + db], fl.head[a + da][b + db]))
        if cells and (green or not any(fl.roof[a][b] for a, b in cells)):
            for a, b in cells:
                walk[a][b] = False
            sizes[pid], served[pid] = 0, True
    reach = [[walk[i][j] and served[part[i][j]] for j in range(d)] for i in range(w)]
    counts = collections.Counter()
    faults = collections.Counter()
    counts['cells'] = sum(sizes)
    counts['parts'] = len(sizes)
    faults['unreachable'] = sum(s for s, ok in zip(sizes, served) if not ok)
    fl.where += [('unreachable', fl.x0 + i, fl.z0 + j) for i in range(w) for j in range(d) if walk[i][j] and not served[part[i][j]]]
    for r in ('desk', 'seat', 'partition', 'water_cooler', 'photocopier', 'whiteboard', 'till', 'checkout', 'job',
              'stock', 'sofa', 'toilet', 'basin', 'filing'):
        counts[r + 's'] = sum(1 for i in range(w) for j in range(d) if role[i][j] == r and fl.mine[i][j])
    # what stands on the desks and tables, by its name
    for word in ('desk_phone', 'conference_phone', 'candle', 'coffee_machine', 'brewing_stand', 'filing_cabinet'):
        counts['on:' + word] = sum(1 for i in range(w) for j in range(d) if word in plain(fl.head[i][j]) and fl.mine[i][j])
    # rooms: the floor's pieces with every door shut
    room = [[-1] * d for _ in range(w)]
    rooms = []
    for i in range(w):
        for j in range(d):
            if walk[i][j] and room[i][j] < 0 and not is_door(fl.feet[i][j]):
                rooms.append(flood(i, j, len(rooms), True, room))
    counts['rooms'] = sum(1 for c in rooms if len(c) >= 4)
    for rid, cells in enumerate(rooms):
        has_desk = any(role[a + da][b + db] == 'desk' for a, b in cells for da, db in WAYS if fl.inside(a + da, b + db))
        door_on = any(is_door(fl.feet[a + da][b + db]) for a, b in cells for da, db in WAYS if fl.inside(a + da, b + db))
        at_table = {(a + da, b + db) for a, b in cells for da, db in WAYS if fl.inside(a + da, b + db)
                    and role[a + da][b + db] == 'seat'}
        has_desk = has_desk or any(role[a + da][b + db] in ('meeting_table', 'table') for a, b in cells for da, db in WAYS
                                   if fl.inside(a + da, b + db))
        if has_desk and 4 <= len(cells) <= 60:
            if door_on:
                # a shut room with four chairs or more is a meeting room, else somebody's office
                counts['meeting' if len(at_table) >= 4 else 'private'] += 1
            elif len(rooms) > 1 and not any(reach[a][b] for a, b in cells):
                faults['room_no_door'] += 1
    # runs: tables (meeting) and shelves (rows)
    def runs(test, least):
        seen, n = set(), 0
        for i in range(w):
            for j in range(d):
                if not test(i, j) or (i, j) in seen:
                    continue
                for da, db in ((1, 0), (0, 1)):
                    if fl.inside(i - da, j - db) and test(i - da, j - db):
                        continue
                    k = 0
                    while fl.inside(i + da * k, j + db * k) and test(i + da * k, j + db * k):
                        k += 1
                    if k >= least:
                        n += 1
                        for q in range(k):
                            seen.add((i + da * q, j + db * q))
        return n
    counts['rows'] = runs(lambda i, j: role[i][j] in SHELFISH and fl.mine[i][j], 3)
    counts['shelf_cells'] = sum(1 for i in range(w) for j in range(d) if role[i][j] in SHELFISH and fl.mine[i][j])
    # seats nobody can get to
    for i in range(w):
        for j in range(d):
            if role[i][j] in ('seat', 'sofa') and fl.mine[i][j]:
                if not any(fl.inside(i + a, j + b) and reach[i + a][j + b] for a, b in WAYS):
                    faults['seat_cut_off'] += 1
                    fl.where.append(('seat_cut_off', fl.x0 + i, fl.z0 + j))
            if role[i][j] == 'partition' and not any(fl.inside(i + a, j + b) and (role[i + a][j + b] == 'partition'
                    or wall[i + a][j + b] or glass[i + a][j + b]) for a, b in WAYS):
                faults['partition_alone'] += 1
                fl.where.append(('partition_alone', fl.x0 + i, fl.z0 + j))
            if role[i][j] in ('toilet', 'basin') and fl.mine[i][j] and fl.kind == 'office' and not any(
                    fl.inside(i + a, j + b) and reach[i + a][j + b] for a, b in WAYS):
                faults['toilet_cut_off'] += 1
                fl.where.append(('toilet_cut_off', fl.x0 + i, fl.z0 + j))
            if role[i][j] in SHELFISH and fl.mine[i][j]:
                def got_to(p, q, over=fl.kind == 'office'):
                    # (the books behind somebody's desk are got at from their chair)
                    return any(fl.inside(p + a, q + b) and (reach[p + a][q + b] or over and role[p + a][q + b] == 'seat'
                                                            and got_to(p + a, q + b, False)) for a, b in WAYS)
                if not got_to(i, j):
                    faults['shelf_cut_off'] += 1
                    fl.where.append(('shelf_cut_off', fl.x0 + i, fl.z0 + j))
                face = prop(fl.feet[i][j], 'facing') or prop(fl.head[i][j], 'facing')
                if face in FACE:
                    a, b = FACE[face]
                    if not (fl.inside(i + a, j + b) and walk[i + a][j + b]):
                        faults['shelf_to_wall'] += 1
                        fl.where.append(('shelf_to_wall', fl.x0 + i, fl.z0 + j))
    for i, j in doors:
        face = prop(fl.feet[i][j], 'facing')
        a, b = FACE.get(face, (0, 0))
        for s in (1, -1):
            c, e = i + a * s, j + b * s
            if fl.inside(c, e) and not walk[c][e] and not wall[c][e] and role[c][e] not in (None, 'flight', 'toilet') \
                    and passable(fl.feet[c][e]) is False:
                faults['door_blocked'] += 1
                fl.where.append(('door_blocked', fl.x0 + i, fl.z0 + j))
    # shops: one a chunk
    if fl.kind == 'shop' and fl.n == 0:
        for (cx, cz) in fl.chunks:
            i0, j0 = cx * 16 - fl.x0, cz * 16 - fl.z0
            cells = [(i, j) for i in range(i0, i0 + 16) for j in range(j0, j0 + 16)]
            tills = [(i, j) for i, j in cells if role[i][j] in ('till', 'checkout')]
            shelves = [(i, j) for i, j in cells if role[i][j] in SHELFISH]
            counts['shops'] += 1
            own = [p for p in street if p in cells or any((p[0] + a, p[1] + b) in cells for a, b in WAYS)]
            own = [p for p in street if i0 <= p[0] < i0 + 16 and j0 <= p[1] < j0 + 16]
            counts_none = not own
            if not own:
                counts['shops_no_street_door'] += 1
                # walked into from the shop beside it: floor that goes on over the chunk's edge
                own = [(a, b) for a, b in cells if walk[a][b] and any((a + da, b + db) not in cells and
                       fl.inside(a + da, b + db) and walk[a + da][b + db] for da, db in WAYS)]
            if not tills and sum(1 for a, b in cells if role[a][b] == 'rack' or fl.feet[a][b] and any(
                    k in plain(fl.feet[a][b]) for k in ('iron_bars', 'rack_', 'pallet'))) >= 6:
                counts['loading_bays'] += 1     # a big store's back: racks and pallets, and nobody pays there
                continue
            if not tills:
                faults['no_checkout'] += 1
                continue
            if not own or not shelves:
                continue
            # the walk from a street door: is a till met before most of the shelving? A shop with two has its counter
            # by one of them, so the kindest door is asked; one with none is asked from its ways in together
            best = None
            for start in ([p] for p in own) if not counts_none else [own]:
                dist = {p: 0 for p in start}
                queue = collections.deque(start)
                while queue:
                    a, b = queue.popleft()
                    for da, db in WAYS:
                        c, e = a + da, b + db
                        if fl.inside(c, e) and (c, e) not in dist and walk[c][e]:
                            dist[(c, e)] = dist[(a, b)] + 1
                            queue.append((c, e))
                def near(cellsof):
                    out = []
                    for a, b in cellsof:
                        ds = [dist[(a + da, b + db)] for da, db in WAYS if (a + da, b + db) in dist]
                        if ds:
                            out.append(min(ds))
                    return sorted(out)
                t, s = near(tills), near(shelves)
                if t and (best is None or t[0] - (s[len(s) // 2] if s else 99) < best[1]):
                    best = (t[0], t[0] - (s[len(s) // 2] if s else 99))
            if best is None or best[1] > 0:
                faults['checkout_far'] += 1
                fl.where.append(('checkout_far', cx, cz))
            else:
                counts['till_steps'] += best[0]
                counts['till_shops'] += 1
    # the picture
    rows = []
    for j in range(d):
        line = []
        for i in range(w):
            f = fl.feet[i][j]
            if not fl.mine[i][j] and not is_door(f):
                ch = ' '
            elif is_door(f):
                ch = 'D'
            elif walk[i][j]:
                ch = ('~' if plain(f).endswith('carpet') else '.') if reach[i][j] else '!'
            elif glass[i][j]:
                ch = '='
            elif wall[i][j]:
                ch = '#'
            elif role[i][j]:
                ch = SYMBOL.get(role[i][j], 'o')
                if role[i][j] in ('counter', 'checkout', 'other', 'desk') and role_of('air', fl.head[i][j]) is None \
                        and plain(fl.head[i][j]) == 'quartz_stairs':
                    ch = '$'
            elif plain(fl.under[i][j]) in AIR:
                ch = ' '
            else:
                ch = ','       # floor with no roof over it, or not walked: out of doors
            line.append(ch)
        rows.append(''.join(line))
    return counts, faults, rows


def lots_from_log(log):
    """{(cx, cz): lot class name (as the probe prints it, nine letters)} from the PLANvWORLD lines."""
    xs, rows = [], {}
    with open(log, errors='replace') as fh:
        for line in fh:
            m = re.search(r'PROBE sweep: generating chunk (-?\d+), (-?\d+)', line)
            if m:
                xs.append(int(m.group(1)))
            m = re.search(r'PLANvWORLD z(-?\d+) (.*)', line)
            if m:
                rows[int(m.group(1))] = [t.split(':')[0] for t in re.findall(r'[A-Za-z]+:\s*\d+', m.group(2))]
    lots = {}
    if xs:
        for cz, names in rows.items():
            for k, name in enumerate(names):
                lots[(min(xs) + k, cz)] = name
    return lots


def buildings(lots, prefix):
    todo = {c for c, n in lots.items() if n.startswith(prefix)}
    out = []
    while todo:
        first = todo.pop()
        group, stack = {first}, [first]
        while stack:
            cx, cz = stack.pop()
            for a, b in WAYS:
                n = (cx + a, cz + b)
                if n in todo:
                    todo.discard(n)
                    group.add(n)
                    stack.append(n)
        out.append(group)
    return sorted(out, key=lambda g: sorted(g)[0])


def has_floor(at, cx, cz, y, tall=6):
    """Whether this chunk has a floor at feet level y: floor under most of a few cells in its middle, air on it."""
    good = free = 0
    for a in range(1, 16, 2):
        for b in range(1, 16, 2):
            x, z = cx * 16 + a, cz * 16 + b
            if plain(at(x, y - 1, z)) not in AIR and any(plain(at(x, y + k, z)) not in AIR for k in range(3, tall)):
                good += 1
                free += plain(at(x, y, z)) in AIR
    return good >= 14 and free >= 3


def floors_of(at, group, y0, step, kind, tall=6):
    """Each floor of a plan group, split into the buildings that are joined on it: [(floor, feet y, chunks)]."""
    out = []
    # (a data building's storeys are its own height each: every level that is a floor, two or more above the last)
    ys = [y0 + n * step for n in range(60)]
    if tall > 6:    # one tall hall: its racks' tops are no floors
        ys = [y0]
    elif not step:
        ys = []
        for y in range(y0, y0 + 90):
            if (not ys or y > ys[-1] + 2) and any(has_floor(at, c[0], c[1], y) for c in group):
                ys.append(y)
    for n, y in enumerate(ys):
        here = {c for c in group if has_floor(at, c[0], c[1], y, tall)}
        if not here:
            if n > 0:
                break
            continue
        # two chunks are one building where floor can be walked across the edge between them
        fl = Floor(at, here, y, kind, n)
        ok = [[passable(fl.feet[i][j]) and passable(fl.head[i][j]) and plain(fl.under[i][j]) not in AIR
               and fl.roofed[i][j] and fl.mine[i][j] for j in range(fl.d)] for i in range(fl.w)]
        link = collections.defaultdict(set)
        for i in range(fl.w - 1):
            for j in range(fl.d - 1):
                if not ok[i][j]:
                    continue
                c = ((fl.x0 + i) >> 4, (fl.z0 + j) >> 4)
                for a, b in ((1, 0), (0, 1)):
                    if ok[i + a][j + b]:
                        m = ((fl.x0 + i + a) >> 4, (fl.z0 + j + b) >> 4)
                        if m != c:
                            link[c].add(m)
                            link[m].add(c)
        todo = set(here)
        while todo:
            first = todo.pop()
            part, stack = {first}, [first]
            while stack:
                c = stack.pop()
                for m in link[c]:
                    if m in todo:
                        todo.discard(m)
                        part.add(m)
                        stack.append(m)
            out.append((n, y, part))
    return out


def lived_in(at, chunks, y):
    """Whether a floor is somebody's home: a bed on it."""
    for cx, cz in chunks:
        for x in range(cx * 16, cx * 16 + 16):
            for z in range(cz * 16, cz * 16 + 16):
                if plain(at(x, y, z)).endswith('_bed'):
                    return True
    return False


# ---- planted faults: each must raise its count on a floor that had none -------------------------------------

def plant(fl, fault, counts_before):
    """Plants one fault in the floor's cells; returns a note of what was done, or None where it has no place for it."""
    w, d = fl.w, fl.d
    c, f, rows = analyse(fl)
    def ch(i, j):
        return rows[j][i]
    if fault == 'unreachable':      # wall a corner of floor in
        for i in range(2, w - 2):
            for j in range(2, d - 2):
                if all(ch(i + a, j + b) == '.' for a in (-1, 0, 1) for b in (-1, 0, 1)):
                    for a in (-1, 0, 1):
                        for b in (-1, 0, 1):
                            if (a, b) != (0, 0):
                                fl.feet[i + a][j + b] = fl.head[i + a][j + b] = 'stone'
                    return 'a ring of stone round the floor cell %d,%d' % (fl.x0 + i, fl.z0 + j)
    if fault == 'seat_cut_off':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) == 'c':
                    for a, b in WAYS:
                        if ch(i + a, j + b) in '.~':
                            fl.feet[i + a][j + b] = fl.head[i + a][j + b] = 'stone'
                    return 'the floor round the seat at %d,%d filled' % (fl.x0 + i, fl.z0 + j)
    if fault == 'door_blocked':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) == 'D':
                    a, b = FACE.get(prop(fl.feet[i][j], 'facing'), (0, 0))
                    if ch(i + a, j + b) in '.~':
                        fl.feet[i + a][j + b] = 'barrel'
                        return 'a barrel before the door at %d,%d' % (fl.x0 + i, fl.z0 + j)
    if fault == 'room_no_door':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) == 'D' and fl.mine[i][j]:
                    # a door of a private office: wall it up
                    keep = (fl.feet[i][j], fl.head[i][j])
                    fl.feet[i][j] = fl.head[i][j] = 'stone'
                    c2, f2, _ = analyse(fl)
                    if f2['room_no_door'] > f['room_no_door']:
                        return 'the door at %d,%d walled up' % (fl.x0 + i, fl.z0 + j)
                    fl.feet[i][j], fl.head[i][j] = keep
    if fault == 'partition_alone':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) == '.' and all(ch(i + a, j + b) in '.~cd' for a, b in WAYS):
                    fl.feet[i][j] = 'mud_brick_wall'
                    return 'a partition by itself at %d,%d' % (fl.x0 + i, fl.z0 + j)
    if fault == 'toilet_cut_off':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) == 'u':
                    for a, b in WAYS:
                        if ch(i + a, j + b) in '.~D':
                            fl.feet[i + a][j + b] = fl.head[i + a][j + b] = 'stone'
                    return 'the cubicle of the toilet at %d,%d filled' % (fl.x0 + i, fl.z0 + j)
    if fault == 'shelf_cut_off':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) in 'SgRF' and not any(ch(i + a, j + b) == 'c' for a, b in WAYS):
                    for a, b in WAYS:
                        if ch(i + a, j + b) in '.~':
                            fl.feet[i + a][j + b] = fl.head[i + a][j + b] = 'stone'
                    return 'the floor round the shelf at %d,%d filled' % (fl.x0 + i, fl.z0 + j)
    if fault in ('no_checkout', 'checkout_far') and fl.n:
        return None
    if fault == 'no_checkout':
        n = 0
        cx, cz = fl.chunks[0]
        for i in range(cx * 16 - fl.x0, cx * 16 - fl.x0 + 16):
            for j in range(cz * 16 - fl.z0, cz * 16 - fl.z0 + 16):
                if role_of(fl.feet[i][j], fl.head[i][j]) in ('till', 'checkout'):
                    fl.feet[i][j] = 'air' if role_of(fl.feet[i][j], 'air') in ('till', 'checkout') else fl.feet[i][j]
                    fl.head[i][j] = 'air'
                    n += 1
        return ('%d till cells of the shop in chunk %d,%d taken out' % (n, cx, cz)) if n else None
    if fault == 'checkout_far':
        # every till of one shop moved to the far end of its floor from its street door
        for (cx, cz) in fl.chunks:
            i0, j0 = cx * 16 - fl.x0, cz * 16 - fl.z0
            cells = [(i, j) for i in range(i0, i0 + 16) for j in range(j0, j0 + 16)]
            tills = [(i, j) for i, j in cells if role_of(fl.feet[i][j], fl.head[i][j]) in ('till', 'checkout')]
            doors = [(i, j) for i, j in cells if ch(i, j) == 'D']
            free = [(i, j) for i, j in cells if ch(i, j) == '.']
            if not tills or not doors or not free:
                continue
            # as far as the shop goes, walked
            dist, queue = {p: 0 for p in doors}, collections.deque(doors)
            while queue:
                a, b = queue.popleft()
                for da, db in WAYS:
                    q = (a + da, b + db)
                    if q in cells and q not in dist and ch(*q) in '.~D':
                        dist[q] = dist[(a, b)] + 1
                        queue.append(q)
            far = max(free, key=lambda p: dist.get(p, -1))
            for i, j in tills:
                if role_of(fl.feet[i][j], 'air') in ('till', 'checkout'):
                    fl.feet[i][j] = 'air'
                fl.head[i][j] = 'air'
            fl.feet[far[0]][far[1]] = 'cyan_glazed_terracotta'
            return 'the tills of the shop in chunk %d,%d moved to its far end' % (cx, cz)
    if fault == 'shelf_to_wall':
        for i in range(1, w - 1):
            for j in range(1, d - 1):
                if ch(i, j) == '.':
                    for name, (a, b) in FACE.items():
                        if ch(i + a, j + b) == '#':
                            fl.feet[i][j] = 'yellow_glazed_terracotta[facing=%s]' % name
                            return 'a shelf fronting the wall at %d,%d' % (fl.x0 + i, fl.z0 + j)
    return None


FAULTS = ('unreachable', 'seat_cut_off', 'door_blocked', 'room_no_door', 'partition_alone', 'toilet_cut_off', 'shelf_cut_off',
          'no_checkout', 'checkout_far', 'shelf_to_wall')


HOME = {'bed': ('_bed',), 'kitchen': ('oven', 'kitchen'), 'bathroom': ('toilet', 'bath', 'shower', 'cauldron'),
        'seat': ('sofa', 'couch', 'armchair', 'chair', 'stool')}


def corner_shops(at, lots, rim, opt):
    """The houses that are shops downstairs: their ground floor as a shop's, and what the floor above is."""
    total, faults, up, n, homes = collections.Counter(), collections.Counter(), collections.Counter(), 0, 0
    for c in sorted(k for k, v in lots.items() if v.startswith('CornerSho')):
        if opt['only'] and not any(tuple(o[:2]) == c for o in opt['only']):
            continue
        # (the ground a house stands on is its lot's own height: the first floor with a roof over it)
        fl = Floor(at, {c}, 65, 'shop', 0, True)
        counts, f, rows = analyse(fl)
        names = collections.Counter(plain(b) for col in fl.feet for b in col)
        home = {k: sum(v for name, v in names.items() if any(name.endswith(w) if w == '_bed' else w in name for w in ws)
                       and 'cauldron' not in name) for k, ws in HOME.items()}
        f['at_home'] = home['bed'] + home['kitchen'] + home['bathroom'] + home['seat']
        n += 1
        total.update(counts); faults.update(f)
        print('corner %d,%d: %s | FAULTS %s' % (c[0], c[1], ' '.join('%s %d' % kv for kv in sorted(counts.items()) if kv[1]),
              ' '.join('%s %d' % kv for kv in sorted(f.items()) if kv[1]) or 'none'))
        above = Floor(at, {c}, 69, 'home', 1, True)
        counts.pop('whiteboards', None)
        roofed = sum(above.roofed[i][j] and above.mine[i][j] and plain(above.under[i][j]) not in AIR for i in range(above.w) for j in range(above.d))
        if opt['only'] or opt['maps']:
            print('  ground, north up, west edge x %d, north edge z %d' % (fl.x0, fl.z0)); print('\n'.join(rows))
            if fl.where: print('  at ' + ' '.join('%s:%d,%d' % v for v in fl.where))
        if roofed < 40:
            print('  one storey (%d cells above)' % roofed)
            continue
        homes += 1
        c2, f2, rows = analyse(above)
        names = collections.Counter(plain(b) for col in above.feet + above.head for b in col)
        f3 = collections.Counter({'up_unreachable': f2['unreachable'], 'up_door_blocked': f2['door_blocked'],
                                  'up_seat_cut_off': f2['seat_cut_off']})
        for k, ws in HOME.items():
            f3['no_' + k] = 0 if any(name.endswith(w) if w == '_bed' else w in name for name in names for w in ws) else 1
        f3['shop_goods'] = c2['tills'] + c2['checkouts'] + sum(v for name, v in names.items() if any(w in name for w in ('goods_shelf', 'peg_shelf', 'chiller', 'clothes_rail')))
        up.update(f3)
        print('  above: cells %d rooms %d | FAULTS %s' % (c2['cells'], c2['rooms'], ' '.join('%s %d' % kv for kv in sorted(f3.items()) if kv[1]) or 'none'))
        if opt['only'] or opt['maps']:
            print('\n'.join(rows))
            if above.where: print('  at ' + ' '.join('%s:%d,%d' % v for v in above.where))
    print('corner shops: %d (%d with a floor above) | %s' % (n, homes, ' '.join('%s %d' % kv for kv in sorted(total.items()))))
    print('corner FAULTS: ' + ' '.join('%s %d' % (k, faults[k]) for k in FAULTS + ('at_home',)) + ' | above: ' + ' '.join('%s %d' % kv for kv in sorted(up.items())))


def main():
    args = sys.argv[1:]
    world = args.pop(0)
    opt = {'kind': None, 'maps': 0, 'y0': 66, 'step': 4, 'box': None, 'only': None, 'planted': False, 'quiet': False, 'list': False, 'rim': False}
    while args:
        a = args.pop(0)
        if a == '--kind': opt['kind'] = args.pop(0)
        elif a == '--maps': opt['maps'] = int(args.pop(0))
        elif a == '--y0': opt['y0'] = int(args.pop(0))
        elif a == '--step': opt['step'] = int(args.pop(0))
        elif a == '--box': opt['box'] = [int(args.pop(0)) for _ in range(4)]
        elif a == '--only': opt['only'] = [[int(v) for v in one.split(',')] for one in args.pop(0).split(';')]
        elif a == '--planted': opt['planted'] = True
        elif a == '--quiet': opt['quiet'] = True
        elif a == '--list': opt['list'] = True
        elif a == '--rim': opt['rim'] = True      # judge a building the sweep's edge may have cut, too
        else: sys.exit('unknown option ' + a)
    at = quick(block_at_fn(os.path.join(world, 'region')))
    lots = lots_from_log(os.path.join(world, 'latest.log'))
    # a building that reaches the edge of the swept area may go on where nothing was generated: it is not judged
    rim = {c for c in lots if any((c[0] + a, c[1] + b) not in lots for a, b in WAYS)}
    if opt['box']:
        b = opt['box']
        lots = {c: n for c, n in lots.items() if b[0] <= c[0] <= b[2] and b[1] <= c[1] <= b[3]}
    shown = 0
    if opt['kind'] in (None, 'corner'):
        corner_shops(at, lots, rim, opt)
    for name, prefix, rise in (('office', 'OfficeBui', 0), ('shop', 'StoreBuil', 0), ('civic', 'Governmen', 2), ('library', 'LibraryBu', 0), ('station', 'DataBuild', 0), ('depot', 'Warehouse', 0), ('factory', 'FactoryBu', 0)):
        if opt['kind'] and opt['kind'] != name:
            continue
        # (a civic building's and a library's floors are judged as offices are; the first stands two blocks up)
        kind = 'shop' if name == 'shop' else 'office'
        total, faults, floors, planted = collections.Counter(), collections.Counter(), 0, {}
        tries = collections.Counter()
        homes = vacant = cut = 0
        named = dict(lots)
        if name == 'library':   # what was to let beside a library is library too (EmptyBuildingLot.isToLet)
            for group in buildings(lots, 'EmptyBuil'):
                if any(lots.get((x + a, z + b), '').startswith(prefix) for x, z in group for a, b in WAYS):
                    named.update({c: prefix for c in group})
        for group in buildings(named, prefix):
            if group & rim and not opt['rim']:
                cut += 1
                continue
            if opt['only'] and not any(tuple(o[:2]) in group for o in opt['only']):
                continue
            every = floors_of(at, group, opt['y0'] + rise, opt['step'] if name not in ('station', 'depot', 'factory') else 0, kind, 26 if name == 'factory' else 20 if name == 'depot' else 6)
            # a block of flats is not an office: the chunks with a bed on any floor above the ground
            flats = set()
            if name == 'office':
                for n, y, chunks in every:
                    if n >= 1 and lived_in(at, chunks, y):
                        flats |= chunks
            for n, y, chunks in every:
                if chunks & flats:
                    homes += 1
                    continue
                if opt['only'] and not any(tuple(o[:2]) in chunks and (len(o) < 3 or o[2] == n) for o in opt['only']):
                    continue
                fl = Floor(at, chunks, y, kind, n)
                if name == 'factory' and sum(map(sum, fl.roofed)) < 100 * len(chunks):
                    continue            # a fenced yard: what is under a roof there is under a load or a tank
                c, f, rows = analyse(fl)
                if kind == 'office' and name not in ('depot', 'factory') and not (c['desks'] or c['seats'] or c['stocks'] or c['sofas']) and not opt['only']:
                    vacant += 1     # an empty shell (a building to let): nothing to judge
                    continue
                floors += 1
                c['ground' if n == 0 else 'upper'] = 1
                total.update(c)
                faults.update(f)
                if opt['list']:
                    print('%s %d,%d floor %d: %d chunks | %s | FAULTS %s' % (name, sorted(chunks)[0][0], sorted(chunks)[0][1], n,
                          len(chunks), ' '.join('%s %d' % kv for kv in sorted(c.items()) if kv[1]),
                          ' '.join('%s %d' % kv for kv in sorted(f.items()) if kv[1]) or 'none'))
                if opt['only'] or shown < opt['maps']:
                    shown += 1
                    print('%s at chunks %s floor %d (feet y %d), north up, west edge x %d, north edge z %d' % (
                        name, ' '.join('%d,%d' % p for p in sorted(chunks)), n, y, fl.x0, fl.z0))
                    print('\n'.join(rows))
                    print('  ' + ' '.join('%s %d' % kv for kv in sorted(c.items()) if kv[1]))
                    print('  at ' + ' '.join('%s:%d,%d' % v for v in fl.where) if fl.where else '  at nowhere in particular')
                    print('  FAULTS ' + (' '.join('%s %d' % kv for kv in sorted(f.items()) if kv[1]) or 'none'))
                if opt['planted']:
                    for fault in FAULTS:
                        if fault in planted and planted[fault][0] or f[fault] or tries[fault] >= 12:
                            continue        # caught already, or not a clean floor, or tried on a dozen
                        trial = Floor(at, chunks, y, kind, n)
                        note = plant(trial, fault, c)
                        if note:
                            tries[fault] += 1
                            c2, f2, _ = analyse(trial)
                            planted[fault] = (f2[fault], note, sorted(chunks)[0], n)
        print('%s: %d floors (not counted: %d of flats, %d empty shells, %d buildings cut by the edge of the sweep) | %s' % (
            name, floors, homes, vacant, cut, ' '.join('%s %d' % kv for kv in sorted(total.items()))))
        if floors:
            per = lambda k: total[k] / floors
            print('%s: a floor: rooms %.1f private %.2f desks %.1f seats %.1f meeting %.2f cells %.0f' % (
                name, per('rooms'), per('private'), per('desks'), per('seats'), per('meeting'), per('cells')))
        print('%s FAULTS: %s' % (name, ' '.join('%s %d' % (k, faults[k]) for k in FAULTS)))
        if opt['planted']:
            for fault in FAULTS:
                if fault in planted:
                    n, note, where, floor = planted[fault]
                    print('  planted %-16s -> %d  (%s; building at %d,%d floor %d)%s' % (
                        fault, n, note, where[0], where[1], floor, '' if n > 0 else '   NOT CAUGHT'))
                else:
                    print('  planted %-16s -> no floor had a place for it' % fault)


if __name__ == '__main__':
    main()
