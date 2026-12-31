#!/usr/bin/env python3
"""Bathrooms, kitchens and storage floors of planned flats, read back from a probe's world: what each room got, and
what is wrong with it. No dependencies: reads regions through region_dump.py.

usage: room_map.py <world dir> [options]        the dir holds region/ and the run's latest.log
       room_map.py --planted                    every fault count on a made-up room that has exactly one of it

The rooms come from the probe's own record (`TRACE flatFloor`, `flatRoom`, `flatDoor` lines the generator logs
under -Dcityworld.probe: FinishedBuildingLot.traceFlats; `houseRoom` lines, StructureOnGroundProvider), the blocks
from the saved regions. So it measures what was BUILT in the rooms that were PLANNED. Houses are counted apart from
flats: --houses gives the same tables for them (a house's doors are read from its blocks).

options:
  --pack <datapack dir>   blocks a test pack put in #cityworld:furniture/<pool> count as that pool's piece
                          (a lever standing in for a towel rack); several allowed
  --bath N --both N       the floor (cells) from which a bathroom has a bath, and a bath and a shower (12, 20)
  --show ROLE[:n]         print n rooms of that role as text (BATHROOM, KITCHEN, STORE ...; KITCHEN is any room with a
                          cooker in it; FAULTY is any room with a fault; with --homes, a room of a home without a
                          cooker). --small / --large pick the smallest / largest first.
  --at x,y,z              print the room that holds this block
  --houses                the rooms of houses in place of the flats' (also with --show, --at)
  --floors                list every planned floor (kind, inset, what stands on it) instead of the summary by kind

The map: three layers side by side (feet, head, the cell under the ceiling), north up.
  # wall   = glass   D door   . floor   ~ carpet or mat   + a doorway of the plan
  T toilet (t its cistern)   b basin   B bath   S shower (s its head or tap)   c bathroom cabinet   r towel rack
  C lower unit   k kitchen sink   O cooker   H hood   F fridge / freezer   W washer   Y dryer   U wall unit
  / spice or knife rack   _ shelf   * worktop clutter   x crate / barrel / box   ? anything else

FAULTS (each must be 0; --planted proves each counts 1 on a planted fault and 0 on a clean room):
  DOORWAY   something stands in the cell on either side of a planned doorway, or in the doorway
  CUT       floor of the room that cannot be walked to from the largest walkable part of its building's floor
  NOWALL    a hung piece (cabinet, towel rack, hood, wall unit, rack, tap) with no wall in the cell behind it
  FLOATING  a wall unit, hood or rack with no lower unit, sink, cooker or appliance in the cell(s) under it; a hood
            that is not over a cooker
  CUTTALL   half of a two-tall piece (half=lower with no half=upper above it, or the other way round)
  CABINET   a bathroom cabinet that is not in the cell above a basin
  CLUTTER   worktop clutter on a sink or a cooker, or on nothing
  NOACCESS  a piece to be used (toilet, basin, bath, shower, sink, cooker, fridge, washer, dryer) with no walkable
            cell of the main part in front of it
"""
import collections, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from region_dump import block_at_fn

AIR = {'air', 'cave_air', 'void_air', 'None'}
DIRS = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}
WAYS = ((1, 0), (-1, 0), (0, 1), (0, -1))


def plain(name):
    return str(name).split('[')[0].replace('minecraft:', '')


def props(name):
    name = str(name)
    if '[' not in name:
        return {}
    return dict(kv.split('=', 1) for kv in name[name.index('[') + 1:-1].split(',') if '=' in kv)


def is_door(name):
    n = plain(name)
    return n.endswith('_door') and 'trapdoor' not in n


def passable(name):
    """What a player walks through (floor_plan.py's list, and the thin hung pieces of a bathroom)."""
    n = plain(name)
    return (n in AIR or is_door(name) or n == 'light' or n in ('tripwire_hook', 'ladder', 'red_mushroom', 'brown_mushroom',
                                                                        'short_grass', 'fern', 'cobweb')
            or 'towel_rack' in n
            or n.endswith(('carpet', 'pressure_plate', '_button', 'lever', 'torch', '_sign', '_banner')))


LOWER = ('counter', 'sink', 'stove', 'fridge', 'freezer', 'washer', 'dryer', 'cauldron')
USED = ('toilet', 'basin', 'bath', 'shower', 'sink', 'stove', 'fridge', 'washer', 'dryer', 'cauldron')
HUNG = ('cabinet', 'towel_rack', 'hood', 'wall_unit', 'spice_rack', 'knife_rack', 'tap')
CLUTTER = ('toaster', 'kettle', 'blender', 'jar', 'cutting_board', 'microwave')
CHARS = {'toilet': 'T', 'cistern': 't', 'basin': 'b', 'bath': 'B', 'shower': 'S', 'tap': 's', 'showerhead': 's',
         'cabinet': 'c', 'towel_rack': 'r', 'counter': 'C', 'sink': 'k', 'stove': 'O', 'hood': 'H', 'fridge': 'F',
         'freezer': 'F', 'washer': 'W', 'dryer': 'Y', 'wall_unit': 'U', 'spice_rack': '/', 'knife_rack': '/',
         'shelf': '_', 'cauldron': 'b', 'crate': 'x', 'seat': 'T', 'boiler': 'x'}
for _c in CLUTTER:
    CHARS[_c] = '*'

POOLS = {'shower': 'shower', 'basin': 'basin', 'towel_rack': 'towel_rack', 'bathroom_cabinet': 'cabinet',
         'oven_hood': 'hood', 'wall_unit': 'wall_unit', 'spice_rack': 'spice_rack', 'knife_rack': 'knife_rack',
         'dryer': 'dryer', 'washer': 'washer', 'kettle': 'kettle', 'blender': 'blender', 'jar': 'jar',
         'toaster': 'toaster', 'microwave': 'microwave', 'cutting_board': 'cutting_board', 'counter': 'counter',
         'sink': 'sink', 'stove': 'stove', 'fridge': 'fridge', 'freezer': 'freezer', 'toilet': 'toilet',
         'bath': 'bath', 'crate': 'crate', 'shelf': 'shelf'}
STANDINS = {}  # block id (no minecraft:) -> kind, from --pack


def read_pack(path):
    base = os.path.join(path, 'data', 'cityworld', 'tags', 'block', 'furniture')
    if not os.path.isdir(base):
        return
    for f in sorted(os.listdir(base)):
        pool = f[:-5]
        if pool not in POOLS or not f.endswith('.json'):
            continue
        for v in json.load(open(os.path.join(base, f))).get('values', []):
            block = v['id'] if isinstance(v, dict) else v
            STANDINS[block.replace('minecraft:', '')] = POOLS[pool]


def kind_of(name):
    """What a block is in a bathroom, a kitchen or a store, or None. Names first (a pack's), then CityWorld's own
    vanilla stand-ins (Support/FitBathroom.java, FitKitchen.java, FitStore.java)."""
    n, p = plain(name), props(name)
    if n in AIR:
        return None
    if n in STANDINS:
        return STANDINS[n]
    n = n.split(':')[-1]
    for key, kind in (('bathroom_cabinet', 'cabinet'), ('mirror_cabinet', 'cabinet'), ('towel', 'towel_rack'),
                      ('shower', 'shower'), ('bathtub', 'bath'), ('toilet', 'toilet'), ('basin', 'basin'),
                      ('sink', 'sink'), ('hood', 'hood'), ('wall_unit', 'wall_unit'), ('wall_cabinet', 'wall_unit'),
                      ('spice_rack', 'spice_rack'), ('knife_rack', 'knife_rack'), ('fridge', 'fridge'),
                      ('refrigerator', 'fridge'), ('freezer', 'freezer'), ('washing_machine', 'washer'),
                      ('washer', 'washer'), ('dryer', 'dryer'), ('stove', 'stove'), ('oven', 'stove'),
                      ('cooker', 'stove'), ('kitchen_unit', 'counter'), ('kitchen_counter', 'counter'), ('counter', 'counter'),
                      ('kitchen_cabinet', 'counter'), ('kitchen_drawer', 'counter'), ('toaster', 'toaster'),
                      ('kettle', 'kettle'), ('blender', 'blender'), ('cutting_board', 'cutting_board'),
                      ('microwave', 'microwave'), ('crate', 'crate')):
        if key in n:
            return kind
    if re.search(r'(^|_)bath($|_)', n):
        return 'bath'
    if re.search(r'(^|_)jars?($|_)', n):
        return 'jar'
    if n.endswith('shelf') and 'bookshelf' not in n:
        return 'shelf'
    # CityWorld's vanilla stand-ins
    if n in ('smoker', 'furnace'):
        return 'stove'
    if n == 'blast_furnace':
        return 'boiler'
    if n in ('cauldron', 'water_cauldron'):
        return 'cauldron'     # (resolve says which: a bath is two side by side full of water)
    if n == 'quartz_stairs' and p.get('half') == 'top':
        return 'toilet'
    if n == 'birch_trapdoor':
        return 'wall_unit' if p.get('open') == 'true' else 'seat'
    if n == 'iron_trapdoor':
        return 'cabinet' if p.get('open') == 'true' else 'showerhead'
    if n == 'heavy_weighted_pressure_plate':
        return 'shower'
    if n == 'tripwire_hook':
        return 'tap'
    if n == 'white_wall_banner':
        return 'towel_rack'
    if n == 'polished_andesite_stairs' and p.get('half') == 'top':
        return 'hood'
    if n == 'barrel':
        return 'counter'
    if n == 'decorated_pot':
        return 'jar'
    if n in ('chest', 'note_block'):
        return 'crate'
    return None


def kind_at(at, x, y, z):
    """As kind_of, where the place decides: a decorated pot is a kitchen's jar on a unit, an ornament elsewhere."""
    k = kind_of(at(x, y, z))
    if k is None and plain(at(x, y, z)) == 'white_concrete':   # the stand-in fridge: two high, with its handle
        for yy in (y, y + 1):
            if plain(at(x, yy, z)) == plain(at(x, yy - 1, z)) == 'white_concrete' and any(
                    plain(at(x + dx, yy, z + dz)) == 'stone_button' for dx, dz in WAYS):
                return 'fridge'
    if k == 'jar' and plain(at(x, y, z)) == 'decorated_pot' and kind_of(at(x, y - 1, z)) not in LOWER:
        return None
    return k


def is_wall(name):
    n = plain(name)
    if n in AIR or passable(name) or kind_of(name) is not None:
        return False
    # ('pane' as a whole word: a pack's walls are 'dark_metal_panel')
    return not (n.endswith('pane') or any(k in n for k in ('glass', 'stairs', 'slab', 'fence', 'trapdoor', 'bars', 'leaves', 'chest')))


def backing(at, x, y, z):
    """A wall a piece can hang on, by its place: the stand-in fridge is concrete, and none."""
    return is_wall(at(x, y, z)) and kind_at(at, x, y, z) is None


Room = collections.namedtuple('Room', 'x1 y z1 x2 z2 role unit room zone')
Door = collections.namedtuple('Door', 'x y z alongZ front into')
Floor = collections.namedtuple('Floor', 'x y z floor height inset kind')


def read_log(path, houses=False):
    rooms, doors, floors = [], [], []
    if houses:
        seen = set()
        with open(path, errors='replace') as f:
            for line in f:
                i = line.find('TRACE houseRoom')
                if i < 0:
                    continue
                w = line[i:].split()
                r = Room(int(w[2]), int(w[3]), int(w[4]), int(w[5]), int(w[6]), {'BED': 'BEDROOM'}.get(w[7][5:], w[7][5:]),
                         0, 0, False)
                if r in seen:
                    continue
                seen.add(r)
                rooms.append(r)
                fl = Floor(r.x1 >> 4 << 4, r.y, r.z1 >> 4 << 4, 0, 3, '0,0', 'house')
                if fl not in floors:
                    floors.append(fl)
        return rooms, doors, floors
    with open(path, errors='replace') as f:
        for line in f:
            i = line.find('TRACE flat')
            if i < 0:
                continue
            w = line[i:].split()
            kv = dict(t.split('=', 1) for t in w if '=' in t)
            if w[1] == 'flatRoom':
                rooms.append(Room(int(w[2]), int(w[3]), int(w[4]), int(w[5]), int(w[6]), kv['role'], int(kv['unit']),
                                  int(kv['room']), kv['zone'] == 'true'))
            elif w[1] == 'flatDoor':
                doors.append(Door(int(w[2]), int(w[3]), int(w[4]), kv['alongZ'] == 'true', kv['front'] == 'true', kv['into']))
            elif w[1] == 'flatFloor':
                floors.append(Floor(int(w[2]), int(w[3]), int(w[4]), int(kv['floor']), int(kv['height']), kv['inset'], kv['kind']))
    return rooms, doors, floors


class Walk:
    """The floor of one building (the chunks of one y that touch), walked as floor_plan.py walks it."""

    def __init__(self, at, floors):
        self.at = at
        self.main = {}   # (x, y, z) -> True where walkable and in the largest part of its building's floor
        self.walkable = set()
        by_y = collections.defaultdict(set)
        for f in floors:
            by_y[f.y].add((f.x >> 4, f.z >> 4))
        for y, chunks in by_y.items():
            seen = set()
            for c in sorted(chunks):
                if c in seen:
                    continue
                group, stack = [], [c]
                seen.add(c)
                while stack:
                    a = stack.pop()
                    group.append(a)
                    for dx, dz in WAYS:
                        b = (a[0] + dx, a[1] + dz)
                        if b in chunks and b not in seen:
                            seen.add(b)
                            stack.append(b)
                self.walk_group(y, group)

    def can(self, x, y, z):
        at = self.at
        if not (passable(at(x, y, z)) and passable(at(x, y + 1, z))) or plain(at(x, y - 1, z)) in AIR:
            return False
        return any(plain(at(x, y + k, z)) not in AIR for k in range(2, 8))   # indoors

    def walk_group(self, y, group):
        cells = set()
        for cx, cz in group:
            for x in range(cx * 16, cx * 16 + 16):
                for z in range(cz * 16, cz * 16 + 16):
                    if self.can(x, y, z):
                        cells.add((x, z))
        parts, left = [], set(cells)
        while left:
            start = left.pop()
            part, stack = {start}, [start]
            while stack:
                a = stack.pop()
                for dx, dz in WAYS:
                    b = (a[0] + dx, a[1] + dz)
                    if b in left:
                        left.discard(b)
                        part.add(b)
                        stack.append(b)
            parts.append(part)
        # the main part is a chunk's own: the largest part that has floor in that chunk (two buildings side by
        # side at one level are one group here, and each has its own main part)
        part_of, best = {}, {}
        for i, part in enumerate(parts):
            for cell in part:
                part_of[cell] = i
                c = (cell[0] >> 4, cell[1] >> 4)
                if c not in best or len(parts[best[c]]) < len(part):
                    best[c] = i
        for x, z in cells:
            self.walkable.add((x, y, z))
            self.main[(x, y, z)] = part_of[(x, z)] == best[(x >> 4, z >> 4)]

    def ok(self, x, y, z):
        return self.main.get((x, y, z), False)


class RoomWalk(Walk):
    """Each room walked by itself (a house's: its rooms join by landings and stairs a flat floor does not show)."""

    def __init__(self, at, rooms):
        self.at, self.main, self.walkable = at, {}, set()
        for r in rooms:
            left = {(x, z) for x in range(r.x1, r.x2 + 1) for z in range(r.z1, r.z2 + 1) if self.can(x, r.y, z)}
            parts = []
            while left:
                stack = [left.pop()]
                part = set(stack)
                while stack:
                    a = stack.pop()
                    for dx, dz in WAYS:
                        b = (a[0] + dx, a[1] + dz)
                        if b in left:
                            left.discard(b)
                            part.add(b)
                            stack.append(b)
                parts.append(part)
            best = max(parts, key=len, default=set())
            for part in parts:
                for x, z in part:
                    self.walkable.add((x, r.y, z))
                    self.main[(x, r.y, z)] = part is best


def pieces(at, room, levels=3):
    """kind -> list of groups of cells (x, y, z), a group being cells of one kind that touch on one level."""
    cells = collections.defaultdict(set)
    for dy in range(levels):
        for x in range(room.x1, room.x2 + 1):
            for z in range(room.z1, room.z2 + 1):
                k = kind_at(at, x, room.y + dy, z)
                if k:
                    cells[k].add((x, room.y + dy, z))
    out = {}
    for k, cs in cells.items():
        groups, left = [], set(cs)
        while left:
            start = left.pop()
            g, stack = [start], [start]
            while stack:
                a = stack.pop()
                for dx, dz in WAYS:
                    b = (a[0] + dx, a[1], a[2] + dz)
                    if b in left:
                        left.discard(b)
                        g.append(b)
                        stack.append(b)
            groups.append(sorted(g))
        out[k] = groups
    return out


def resolve(at, room, pcs):
    """CityWorld's cauldron is a bath when two stand side by side, else a basin in a bathroom and a sink elsewhere."""
    out = {k: list(v) for k, v in pcs.items() if k != 'cauldron'}
    for g in pcs.get('cauldron', []):
        if g[0][1] != room.y:
            continue
        full = [c for c in g if plain(at(*c)) == 'water_cauldron']
        if len(full) >= 2 and room.role == 'BATHROOM':
            out.setdefault('bath', []).append(full)
            g = [c for c in g if c not in full]   # (the empty one beside it is the basin)
        for c in g:
            out.setdefault('basin' if room.role == 'BATHROOM' else 'sink', []).append([c])
    return out


def room_faults(at, walk, room, doors, pcs):
    """The faults of one room: name -> list of (x, y, z)."""
    f = collections.defaultdict(list)
    y = room.y
    reached = set()   # the cells of a bath one of whose cells can be stood beside: the other end needs no way to it
    for g in pcs.get('bath', []):
        if any(walk.ok(x + dx, y, z + dz) for x, yy, z in g for dx, dz in WAYS):
            reached.update((x, z) for x, yy, z in g)
    house = any(d.into == 'house' for d in doors[:1])
    for d in doors:
        if d.y != y:
            continue
        sides = ((d.x - 1, d.z), (d.x + 1, d.z)) if d.alongZ else ((d.x, d.z - 1), (d.x, d.z + 1))
        if not any(room.x1 <= sx <= room.x2 and room.z1 <= sz <= room.z2 for sx, sz in sides):
            continue
        if house:   # what stands on the far side of a house's door is another room's matter, or the garden's
            sides = tuple(s for s in sides if room.x1 <= s[0] <= room.x2 and room.z1 <= s[1] <= room.z2)
        for cx, cz in sides + ((d.x, d.z),):
            if not (passable(at(cx, y, cz)) and passable(at(cx, y + 1, cz))):
                f['DOORWAY'].append((cx, y, cz))
    for x in range(room.x1, room.x2 + 1):
        for z in range(room.z1, room.z2 + 1):
            if (x, y, z) in walk.walkable and not walk.ok(x, y, z):
                f['CUT'].append((x, y, z))
            for dy in range(3):
                name = at(x, y + dy, z)
                k, p = kind_at(at, x, y + dy, z), props(name)
                if k is None:
                    continue
                below = kind_of(at(x, y + dy - 1, z)) if dy else None
                if k in HUNG or k == 'shelf' and 'facing' in p and dy > 0:
                    # (a stair's facing says nothing of where it hangs: CityWorld's vanilla hood is one)
                    back = None if plain(name).endswith('_stairs') else DIRS.get(p.get('facing'))
                    if back is not None:
                        if not backing(at, x - back[0], y + dy, z - back[1]):
                            f['NOWALL'].append((x, y + dy, z))
                    elif not any(backing(at, x + dx, y + dy, z + dz) for dx, dz in WAYS):
                        f['NOWALL'].append((x, y + dy, z))
                if k in ('wall_unit', 'hood', 'spice_rack', 'knife_rack'):
                    under = [kind_of(at(x, yy, z)) for yy in range(y, y + dy)]
                    if dy == 0 or not any(u in LOWER for u in under):
                        f['FLOATING'].append((x, y + dy, z))
                    elif k == 'hood' and 'stove' not in under:
                        f['FLOATING'].append((x, y + dy, z))
                if p.get('half') == 'lower' and not is_door(name):
                    up = at(x, y + dy + 1, z)
                    if plain(up) != plain(name) or props(up).get('half') != 'upper':
                        f['CUTTALL'].append((x, y + dy, z))
                if p.get('half') == 'upper' and not is_door(name):
                    down = at(x, y + dy - 1, z)
                    if plain(down) != plain(name) or props(down).get('half') != 'lower':
                        f['CUTTALL'].append((x, y + dy, z))
                if k == 'cabinet' and (dy != 1 or below not in ('basin', 'sink', 'cauldron')):
                    f['CABINET'].append((x, y + dy, z))
                if k in CLUTTER and (dy == 0 or below in ('sink', 'cauldron', 'stove', None)
                                     or plain(at(x, y + dy - 1, z)) in AIR):
                    f['CLUTTER'].append((x, y + dy, z))
                if dy == 0 and k in USED and (x, z) not in reached:
                    if k == 'shower' and passable(name):
                        reach = walk.ok(x, y, z)            # a tray one walks onto
                    elif k == 'toilet' and kind_of(at(x, y + 1, z)) != 'seat' and plain(name) == 'quartz_stairs':
                        continue                            # CityWorld's cistern, behind the bowl
                    else:
                        front = DIRS.get(p.get('facing'))
                        if plain(name) == 'quartz_stairs' and front:
                            front = (-front[0], -front[1])  # the bowl's stair faces the wall
                        # a piece of several cells, or one with no facing: any side of this cell will do
                        several = 'part' in p or 'type' in p or 'multi_block_index' in p
                        tries = [front] if front and not several else WAYS
                        reach = any(walk.ok(x + dx, y, z + dz) for dx, dz in tries)
                    if not reach:
                        f['NOACCESS'].append((x, y, z))
    return f


FAULTS = ('DOORWAY', 'CUT', 'NOWALL', 'FLOATING', 'CUTTALL', 'CABINET', 'CLUTTER', 'NOACCESS')


def draw(at, room, doors, margin=1):
    doorways = {(d.x, d.z) for d in doors if d.y == room.y}
    rows = []
    for z in range(room.z1 - margin, room.z2 + margin + 1):
        row = []
        for dy in range(3):
            line = ''
            for x in range(room.x1 - margin, room.x2 + margin + 1):
                name = at(x, room.y + dy, z)
                n, k = plain(name), kind_at(at, x, room.y + dy, z)
                inside = room.x1 <= x <= room.x2 and room.z1 <= z <= room.z2
                if k == 'toilet' and plain(name) == 'quartz_stairs' and kind_of(at(x, room.y + 1, z)) != 'seat':
                    k = 'cistern'
                if is_door(name):
                    c = 'D'
                elif n in AIR:
                    c = '+' if (x, z) in doorways and dy < 2 else '.' if inside else ' '
                elif k:
                    c = CHARS.get(k, '?')
                elif 'glass' in n:
                    c = '='
                elif n.endswith('carpet'):
                    c = '~'
                elif is_wall(name):
                    c = '#'
                else:
                    c = '?'
                line += c
            row.append(line)
        rows.append('%6d  %s' % (z, '   '.join(row)))
    return '\n'.join(rows)


def describe(room, pcs):
    w, d = room.x2 - room.x1 + 1, room.z2 - room.z1 + 1
    got = ', '.join('%s%s' % (k, '' if len(g) == 1 and len(g[0]) == 1 else ' x%d' % sum(len(c) for c in g))
                    for k, g in sorted(pcs.items()) if k not in ('seat', 'tap', 'showerhead'))
    return '%s %dx%d at %d,%d,%d: %s' % (room.role, w, d, room.x1, room.y, room.z1, got or 'nothing')


def kitchen_shape(pcs):
    """The lower run of a kitchen: its cells, and whether it is a line, an L or two runs (a galley)."""
    cells = set()
    for k in ('counter', 'sink', 'stove', 'fridge', 'washer', 'dryer'):
        for g in pcs.get(k, []):
            cells.update((x, z) for x, yy, z in g)
    if not cells:
        return 0, 'none'
    runs, left = [], set(cells)
    while left:
        start = left.pop()
        g, stack = {start}, [start]
        while stack:
            a = stack.pop()
            for dx, dz in WAYS:
                b = (a[0] + dx, a[1] + dz)
                if b in left:
                    left.discard(b)
                    g.add(b)
                    stack.append(b)
        runs.append(g)
    big = max(runs, key=len)
    straight = len({x for x, z in big}) == 1 or len({z for x, z in big}) == 1
    shape = 'line' if straight else 'L'
    if len([r for r in runs if len(r) >= 2]) >= 2:
        shape = 'galley' if straight else 'L+'
    return len(cells), shape


def measure(at, rooms, doors, floors, bath_from=12, both_from=20, quiet=False):
    walk = RoomWalk(at, rooms) if floors and floors[0].kind == 'house' else Walk(at, floors)
    totals = collections.Counter()
    by_role = collections.defaultdict(list)
    for room in rooms:
        pcs = resolve(at, room, pieces(at, room))
        faults = room_faults(at, walk, room, doors, pcs)
        for k, v in faults.items():
            totals[k] += len(v)
        by_role[room.role].append((room, pcs, faults))
    return walk, totals, by_role


def summary(by_role, totals, bath_from, both_from):
    print('rooms by role: ' + '  '.join('%s %d' % (k, len(v)) for k, v in sorted(by_role.items())))
    baths = by_role.get('BATHROOM', [])
    if baths:
        print('\nBATHROOMS %d' % len(baths))
        print('  %-22s %5s %7s %6s %7s %5s %5s %8s %6s %7s' % ('floor (cells)', 'rooms', 'toilet', 'basin', 'shower',
                                                           'bath', 'both', 'cabinet', 'towel', 'washer'))
        classes = (('small  (< %d)' % bath_from, lambda c: c < bath_from),
                   ('middle (%d to %d)' % (bath_from, both_from - 1), lambda c: bath_from <= c < both_from),
                   ('large  (%d and up)' % both_from, lambda c: c >= both_from))
        for label, test in classes:
            rows = [(r, p) for r, p, f in baths if test((r.x2 - r.x1 + 1) * (r.z2 - r.z1 + 1))]
            n = len(rows)

            def has(*kinds):
                return sum(1 for r, p in rows if all(k in p for k in kinds))
            print('  %-22s %5d %7d %6d %7d %5d %5d %8d %6d %7d' % (
                label, n, has('toilet'), has('basin') + sum(1 for r, p in rows if 'sink' in p and 'basin' not in p),
                has('shower'), has('bath'), has('shower', 'bath'), has('cabinet'), has('towel_rack'), has('washer')))
        sizes = collections.Counter('%dx%d' % tuple(sorted((r.x2 - r.x1 + 1, r.z2 - r.z1 + 1))) for r, p, f in baths)
        print('  sizes: ' + ' '.join('%s:%d' % kv for kv in sorted(sizes.items())))
    kitchens = [(r, p, f) for role, v in by_role.items() if role != 'BATHROOM' for r, p, f in v if 'stove' in p]
    homes = [(r, p, f) for role, v in by_role.items() for r, p, f in v if role in ('STUDIO', 'LIVING', 'KITCHEN')]
    flats = collections.defaultdict(set)
    for role, v in by_role.items():
        if role in ('RECEPTION', 'MAIL', 'LOUNGE', 'STORE', 'PLANT', 'CARETAKER'):
            continue
        for r, p, f in v:
            flats[(r.x1 >> 4, r.y, r.z1 >> 4, r.unit)].update(p.keys())
    print('\nHOMES %d (a flat; with --houses, a storey of a house): with a cooker %d, a kitchen sink %d, a fridge %d, a toilet %d, a washer %d'
          % (len(flats), sum('stove' in v for v in flats.values()), sum('sink' in v for v in flats.values()),
             sum('fridge' in v for v in flats.values()), sum('toilet' in v for v in flats.values()),
             sum('washer' in v for v in flats.values())))
    if kitchens:
        n = len(kitchens)
        print('KITCHENS %d (a room or a studio\'s part with a cooker in it; of %d living rooms, studios and kitchens)' % (n, len(homes)))
        shapes, lens = collections.Counter(), collections.Counter()
        for r, p, f in kitchens:
            length, shape = kitchen_shape(p)
            shapes[shape] += 1
            lens[length] += 1
        print('  lower run, cells: ' + ' '.join('%d:%d' % kv for kv in sorted(lens.items())) + '   shape: '
              + ' '.join('%s:%d' % kv for kv in sorted(shapes.items())))

        def per(kind):
            return sum(1 for r, p, f in kitchens if kind in p)

        def cells(*kinds):
            return sum(len(g) for r, p, f in kitchens for k in kinds for c in p.get(k, []) for g in [c])
        print('  with: sink %d  fridge %d  hood %d  washer %d  dryer %d  wall units %d  racks %d  shelves %d  clutter %d'
              % (per('sink'), per('fridge'), per('hood'), per('washer'), per('dryer'), per('wall_unit'),
                 sum(1 for r, p, f in kitchens if 'spice_rack' in p or 'knife_rack' in p), per('shelf'),
                 sum(1 for r, p, f in kitchens if any(c in p for c in CLUTTER))))
        print('  cells in all: lower units %d  wall units %d  racks %d  shelves %d  clutter %d (%s)'
              % (cells('counter'), cells('wall_unit'), cells('spice_rack', 'knife_rack'), cells('shelf'), cells(*CLUTTER),
                 ' '.join('%s %d' % (c, cells(c)) for c in CLUTTER if cells(c))))
    print('\nFAULTS  ' + '  '.join('%s %d' % (k, totals.get(k, 0)) for k in FAULTS))
    for role, v in sorted(by_role.items()):
        bad = collections.Counter()
        for r, p, f in v:
            for k, c in f.items():
                bad[k] += len(c)
        if bad:
            print('  %-10s %s' % (role, '  '.join('%s %d' % kv for kv in sorted(bad.items()))))


def stores(at, by_role, floors):
    """The store rooms off a hall, and the storage floors: how full, of what."""
    whole = {(f.x, f.y, f.z) for f in floors if f.kind == 'storage'}
    for label, test in (('STORE ROOMS', False), ('STORAGE FLOORS', True)):
        rows = [r for r, p, f in by_role.get('STORE', []) if ((r.x1 >> 4 << 4, r.y, r.z1 >> 4 << 4) in whole) == test]
        if not rows:
            continue
        tally, taken, free, empty, boilers, desks = collections.Counter(), 0, 0, 0, 0, 0
        for r in rows:
            here = collections.Counter()
            for x in range(r.x1, r.x2 + 1):
                for z in range(r.z1, r.z2 + 1):
                    for dy in range(3):
                        n = plain(at(x, r.y + dy, z))
                        k = 'shelf' if n.endswith('_shelf') else 'crate' if 'crate' in n else n
                        if k in ('barrel', 'chest', 'note_block', 'shelf', 'crate', 'blast_furnace', 'crafting_table',
                                 'smithing_table') or 'desk' in n:
                            here['desk' if 'desk' in n else k] += 1
                            taken += dy == 0
                    free += passable(at(x, r.y, z)) and passable(at(x, r.y + 1, z)) and plain(at(x, r.y - 1, z)) not in AIR
            boilers += here['blast_furnace'] > 0
            desks += here['crafting_table'] + here['smithing_table'] + here['desk'] > 0
            empty += not sum(here.values())
            tally.update(here)
        print('%s %d: with nothing in them %d; cells filled %d, left to walk %d; with a boiler %d, a caretaker\'s corner %d\n  %s'
              % (label, len(rows), empty, taken, free, boilers, desks,
                 ', '.join('%s %d' % kv for kv in tally.most_common())))


def floor_report(at, walk, floors, rooms):
    """Every planned floor: its kind and inset, what stands on it, how it walks."""
    kinds = collections.Counter((f.kind, f.inset) for f in floors)
    print('floors by kind and inset: ' + '  '.join('%s %s: %d' % (k[0], k[1], v) for k, v in sorted(kinds.items())))
    for kind in sorted({f.kind for f in floors}):
        these = [f for f in floors if f.kind == kind]
        tally, walkable, cut = collections.Counter(), 0, 0
        for f in these:
            for x in range(f.x, f.x + 16):
                for z in range(f.z, f.z + 16):
                    if (x, f.y, z) in walk.walkable:
                        walkable += 1
                        cut += not walk.ok(x, f.y, z)
                    for dy in range(3):
                        n = plain(at(x, f.y + dy, z))
                        if n not in AIR:
                            tally[n] += 1
        print('%-8s %3d chunk-floors: walkable %d, outside the largest part %d' % (kind, len(these), walkable, cut))
        print('         ' + ', '.join('%s %d' % kv for kv in tally.most_common(22)))


def planted():
    """A made-up bathroom and kitchen with one of each fault, and a clean pair: each count must be 1, then 0."""
    def box(blocks, x1, x2, z1, z2, y=70):
        for x in range(x1 - 1, x2 + 2):
            for z in range(z1 - 1, z2 + 2):
                blocks[(x, y - 1, z)] = 'stone'
                blocks[(x, y + 3, z)] = 'stone'
                if not (x1 <= x <= x2 and z1 <= z <= z2):
                    for dy in range(3):
                        blocks[(x, y + dy, z)] = 'stone'

    def run(blocks, rooms, doors):
        at = lambda x, y, z: blocks.get((x, y, z), 'air')
        floors = [Floor(0, 70, 0, 1, 3, '1,1', 'flats')]
        walk, totals, by_role = measure(at, rooms, doors, floors)
        return totals, at

    y = 70
    clean = {}
    box(clean, 2, 5, 2, 5)          # a bathroom 4x4, its door in the south wall at 3,6
    box(clean, 8, 13, 2, 5)         # a kitchen 6x4, a doorway in its south wall at 9,6, and a hall south of both
    box(clean, 2, 13, 7, 8)
    for x in range(2, 14):
        clean[(x, y, 6)] = clean.get((x, y, 6), 'stone')
    clean[(3, y, 6)] = 'oak_door[facing=north,half=lower]'
    clean[(3, y + 1, 6)] = 'oak_door[facing=north,half=upper]'
    for dy in range(2):
        clean[(9, y + dy, 6)] = 'air'
    clean[(2, y, 2)] = 'cityworld_citykit:shower[facing=south,half=lower]'
    clean[(2, y + 1, 2)] = 'cityworld_citykit:shower[facing=south,half=upper]'
    clean[(4, y, 2)] = 'water_cauldron[level=3]'
    clean[(4, y + 1, 2)] = 'iron_trapdoor[facing=south,half=bottom,open=true]'
    clean[(5, y, 2)] = 'cityworld_citykit:toilet[facing=south]'
    clean[(5, y + 1, 4)] = 'white_wall_banner[facing=west]'
    clean[(8, y, 2)] = 'white_concrete'
    clean[(8, y + 1, 2)] = 'white_concrete'
    for x in range(9, 13):
        clean[(x, y, 2)] = 'barrel[facing=south]'
    clean[(10, y, 2)] = 'water_cauldron[level=3]'
    clean[(12, y, 2)] = 'smoker[facing=south]'
    clean[(12, y + 2, 2)] = 'polished_andesite_stairs[facing=north,half=top]'
    clean[(9, y + 2, 2)] = 'birch_trapdoor[facing=south,half=top,open=true]'
    clean[(11, y + 1, 2)] = 'cityworld_citykit:toaster[facing=south]'
    rooms = [Room(2, y, 2, 5, 5, 'BATHROOM', 0, 0, False), Room(8, y, 2, 13, 5, 'KITCHEN', 0, 1, False)]
    doors = [Door(3, y, 6, False, False, 'BATHROOM'), Door(9, y, 6, False, False, 'KITCHEN')]
    totals, at = run(clean, rooms, doors)
    ok = not any(totals.values())
    print('clean rooms:   ' + '  '.join('%s %d' % (k, totals.get(k, 0)) for k in FAULTS))
    print(draw(at, rooms[0], doors))
    print(draw(at, rooms[1], doors))
    plants = {
        'DOORWAY': {(3, y, 5): 'barrel[facing=north]'},                         # a barrel inside the bathroom door
        'CUT': {(x, y, 4): 'oak_planks' for x in range(11, 14)} | {(11, y, 5): 'oak_planks'},  # two cells walled off
        'NOWALL': {(4, y + 1, 4): 'white_wall_banner[facing=south]'},           # a towel in the middle of the room
        'FLOATING': {(11, y + 2, 4): 'birch_trapdoor[facing=south,half=top,open=true]',  # a wall unit over nothing
                     (11, y + 2, 5): 'oak_planks', (11, y + 1, 5): 'oak_planks'},
        'CUTTALL': {(2, y + 1, 2): 'air'},                                      # the shower's upper half gone
        'CABINET': {(4, y, 2): 'air'},                                          # the basin under the cabinet gone
        'CLUTTER': {(10, y + 1, 2): 'cityworld_citykit:kettle[facing=south]'},  # a kettle in the sink
        'NOACCESS': {(5, y, 3): 'oak_planks', (5, y + 1, 3): 'oak_planks'},     # the toilet boxed in
    }
    for name in FAULTS:
        blocks = dict(clean)
        blocks.update(plants[name])
        if name == 'FLOATING':   # (the planks behind give the unit a wall, so only FLOATING is planted)
            blocks[(11, y + 2, 3)] = 'oak_planks'
            blocks[(11, y + 2, 4)] = 'birch_trapdoor[facing=south,half=top,open=true]'
        if name == 'CABINET':
            blocks[(4, y, 2)] = 'air'
        totals, at = run(blocks, rooms, doors)
        others = {k: v for k, v in totals.items() if v and k != name}
        good = totals.get(name, 0) >= 1
        ok &= good
        print('planted %-9s counted %d %s%s' % (name, totals.get(name, 0), 'ok' if good else 'MISSED',
                                                 '   (and ' + ' '.join('%s %d' % kv for kv in sorted(others.items())) + ')' if others else ''))
    blocks = dict(clean)      # and a bath built in on every side (its other rule: any of its cells will do)
    blocks.update({(2, y, 4): 'water_cauldron[level=3]', (2, y, 5): 'water_cauldron[level=3]'})
    totals, at = run(blocks, rooms, doors)
    free = totals.get('NOACCESS', 0) == 0
    blocks.update({(3, y + dy, 4): 'oak_planks' for dy in range(2)})
    totals, at = run(blocks, rooms, doors)
    one = totals.get('NOACCESS', 0) == 0
    blocks.update({(3, y + dy, 5): 'oak_planks' for dy in range(2)})
    blocks.update({(2, y + dy, 3): 'oak_planks' for dy in range(2)})
    totals, at = run(blocks, rooms, doors)
    ok &= free and one and totals.get('NOACCESS', 0) >= 2
    print('planted a bath: open %s, one end shut %s, built in: counted %d' % ('0 ok' if free else 'WRONG', '0 ok' if one else 'WRONG',
                                                                           totals.get('NOACCESS', 0)))
    print('PLANTED: ' + ('every fault caught, the clean rooms clean' if ok else 'FAILED'))
    return 0 if ok else 1


def main():
    args = sys.argv[1:]
    if '--planted' in args:
        sys.exit(planted())

    def opt(name, default=None, many=False):
        vals = [args[i + 1] for i, a in enumerate(args) if a == name and i + 1 < len(args)]
        return vals if many else (vals[-1] if vals else default)
    for pack in opt('--pack', many=True):
        read_pack(pack)
    world = args[0]
    bath_from, both_from = int(opt('--bath', 12)), int(opt('--both', 20))
    houses = '--houses' in args
    rooms, doors, floors = read_log(os.path.join(world, 'latest.log'), houses)
    at = block_at_fn(os.path.join(world, 'region'))
    if houses:   # its doors, from the blocks: a leaf in a wall of one of its rooms
        found = set()
        for r in rooms:
            for x in range(r.x1 - 1, r.x2 + 2):
                for z in range(r.z1 - 1, r.z2 + 2):
                    name = at(x, r.y, z)
                    if is_door(name) and props(name).get('half') == 'lower':
                        found.add(Door(x, r.y, z, props(name).get('facing') in ('east', 'west'), False, 'house'))
        doors = sorted(found)
    walk, totals, by_role = measure(at, rooms, doors, floors, bath_from, both_from)
    if '--floors' in args:
        floor_report(at, walk, floors, rooms)
        return
    show = opt('--show')
    spot = opt('--at')
    if spot:
        x, y, z = map(int, spot.split(','))
        for v in by_role.values():
            for r, p, f in v:
                if r.x1 <= x <= r.x2 and r.z1 <= z <= r.z2 and r.y == y:
                    print(describe(r, p))
                    print(draw(at, r, doors))
                    print('faults: ' + (' '.join('%s %s' % kv for kv in f.items()) or 'none'))
        return
    if show:
        role, _, n = show.partition(':')
        v = [(r, p, f) for rl, rows in by_role.items() for r, p, f in rows
             if rl == role or role == 'KITCHEN' and rl != 'BATHROOM' and 'stove' in p or role == 'FAULTY' and f]
        key = lambda t: (t[0].x2 - t[0].x1 + 1) * (t[0].z2 - t[0].z1 + 1)
        if '--small' in args:
            v.sort(key=key)
        if '--homes' in args:   # homes with no cooker: their rooms
            cooks = {(r.x1 >> 4, r.y, r.z1 >> 4, r.unit) for rows in by_role.values() for r, p, f in rows if 'stove' in p}
            v = [t for rows in by_role.values() for t in rows if (t[0].x1 >> 4, t[0].y, t[0].z1 >> 4, t[0].unit) not in cooks
                 and t[0].role in ('STUDIO', 'LIVING', 'KITCHEN')]
        if '--large' in args:
            v.sort(key=key, reverse=True)
        for r, p, f in v[:int(n or 3)]:
            print(describe(r, p))
            print(draw(at, r, doors))
            if f:
                print('faults: ' + ' '.join('%s %s' % kv for kv in f.items()))
            print()
        return
    print('%s: %d floors (%s), %d rooms and parts, %d doorways' % (
        world, len(floors), ' '.join('%s %d' % kv for kv in sorted(collections.Counter(f.kind for f in floors).items())),
        len(rooms), len(doors)))
    summary(by_role, totals, bath_from, both_from)
    stores(at, by_role, floors)


if __name__ == '__main__':
    main()
