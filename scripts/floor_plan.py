#!/usr/bin/env python3
"""Draw one floor of a saved world as a floor plan, and walk it.

For judging an interior's LAYOUT from a headless run: which rooms there are, where the doors are, and whether a
player could walk to every part of the floor. No dependencies: reads regions through region_dump.py.

usage: floor_plan.py <region dir> x0 x1 y z0 z1 out.png [scale]
  y is the level a player's feet are at (the block above the floor).

Only floor with something over it within six blocks is counted: a ledge outside the walls is not a room.
The picture: walls dark, glass pale blue, doors brown, floor cream, furniture a colour of its own, and floor that
cannot be walked to from the largest walkable part of the floor RED. Doors are walked through; nothing else is.
The line it prints: walkable cells, how many separate parts they fall into, the cells outside the largest part,
and the doors.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from region_dump import block_at_fn
from region_render import write_png, colour

AIR = {'air', 'cave_air', 'void_air'}


def plain(name):
    return name.split('[')[0].replace('minecraft:', '')


def is_door(name):
    n = plain(name)
    return n.endswith('_door') and 'trapdoor' not in n


def passable(name):
    n = plain(name)
    # what a player walks through: no collision. A list, not the game's own answer: add to it when a picture
    # shows red behind something that does not block (a flush button did, 2026-12-27).
    return (n in AIR or is_door(name) or n == 'light'
            or n.endswith(('carpet', 'pressure_plate', '_button', 'lever', 'torch', '_sign', '_banner')))


def main():
    region = sys.argv[1]
    x0, x1, y, z0, z1 = map(int, sys.argv[2:7])
    out = sys.argv[7]
    scale = int(sys.argv[8]) if len(sys.argv) > 8 else 10
    at = block_at_fn(region)
    w, d = x1 - x0 + 1, z1 - z0 + 1
    feet = [[at(x0 + i, y, z0 + j) for j in range(d)] for i in range(w)]
    head = [[at(x0 + i, y + 1, z0 + j) for j in range(d)] for i in range(w)]
    under = [[at(x0 + i, y - 1, z0 + j) for j in range(d)] for i in range(w)]
    # indoors only: a ledge outside the walls (a tapered tower's) is floor a player can stand on, but no room
    roofed = [[any(plain(at(x0 + i, y + k, z0 + j)) not in AIR for k in range(2, 8)) for j in range(d)] for i in range(w)]
    walk = [[passable(feet[i][j]) and passable(head[i][j]) and plain(under[i][j]) not in AIR and roofed[i][j]
             for j in range(d)] for i in range(w)]
    # the parts the walkable floor falls into
    part = [[-1] * d for _ in range(w)]
    sizes = []
    for i in range(w):
        for j in range(d):
            if not walk[i][j] or part[i][j] >= 0:
                continue
            n, stack = 0, [(i, j)]
            part[i][j] = len(sizes)
            while stack:
                a, b = stack.pop()
                n += 1
                for da, db in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    c, e = a + da, b + db
                    if 0 <= c < w and 0 <= e < d and walk[c][e] and part[c][e] < 0:
                        part[c][e] = len(sizes)
                        stack.append((c, e))
            sizes.append(n)
    main_part = sizes.index(max(sizes)) if sizes else -1
    doors = sum(1 for i in range(w) for j in range(d) if is_door(feet[i][j]))
    rows = []
    for j in range(d):
        row = []
        for i in range(w):
            f, h = feet[i][j], head[i][j]
            if plain(under[i][j]) in AIR and plain(f) in AIR:
                px = (16, 18, 40)                      # no floor here: outside, or a stairwell's opening
            elif is_door(f):
                px = (150, 90, 40)
            elif walk[i][j]:
                px = (235, 230, 215) if part[i][j] == main_part else (225, 70, 60)
            elif 'glass' in plain(f) or 'glass' in plain(h):
                px = (170, 215, 235)
            elif plain(f) not in AIR and plain(h) not in AIR and not passable(h):
                px = (45, 45, 50)                      # a wall: solid at the feet and at the head
            else:
                px = colour(f if plain(f) not in AIR else h)  # furniture
            row.append(px)
        rows.append(row)
    big = []
    for row in rows:
        line = []
        for px in row:
            line += [px] * (scale - 1) + [tuple(max(0, c - 28) for c in px)]
        big += [line] * (scale - 1) + [[tuple(max(0, c - 28) for c in px) for px in line]]
    write_png(out, big)
    cells = sum(sizes)
    print(f'wrote {out}: {cells} walkable cells in {len(sizes)} parts, {cells - max(sizes) if sizes else 0} '
          f'outside the largest, {doors} doors')


if __name__ == '__main__':
    main()
