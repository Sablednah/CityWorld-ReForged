#!/usr/bin/env python3
"""cityscapes.py [--per N] [--only a,b] [--time T] [--far] <log> <shots.txt>: a screenshot script from a themes survey.

<log> holds the `THEME <theme> <origin chunk x> <origin chunk z> <district> <themed> <buildings> <around> <street y>`
lines of `-Dcityworld.probe=survey:themes` (best first for each theme). For the first N places of each theme (default
1) the script goes there, waits for the world to be made and drawn, and takes ten pictures named
<theme>_<n>_<view>:

  nw ne se sw   the skyline: from over the street crossing of the next platmap that way, 70 blocks above the
                street, looking back across the district
  nw_high ...   the same four from 130 up, looking down more: over the towers that stand in the way
  street        down the avenue from a crossing inside the district, 14 blocks up
  roofs         from over the district's middle crossing, 110 up, looking down across it

  far_n far_e far_s far_w   with --far (a city on vanilla land, which stands alone in its biome): the whole city
                from 420 blocks off its middle platmap, 100 above its streets

A platmap is 10 chunks (160 blocks) square and its streets are its chunks 2 and 7, so every camera stands over a
crossing and never inside a building.
"""
import re, sys

per, only, time, far = 1, None, 3000, False
args = sys.argv[1:]
while args and args[0].startswith('--'):
    flag = args.pop(0)
    if flag == '--per': per = int(args.pop(0))
    elif flag == '--only': only = set(args.pop(0).split(','))
    elif flag == '--time': time = int(args.pop(0))
    elif flag == '--far': far = True
log, out = args
places = {}
for line in open(log, errors='replace'):
    m = re.search(r'THEME (\S+) (-?\d+) (-?\d+) (\S+) (\d+) (\d+) (\d+) (-?\d+)', line)
    if m and m.group(1) != '-' and (only is None or m.group(1) in only):
        places.setdefault(m.group(1), []).append((int(m.group(2)), int(m.group(3)), m.group(4), int(m.group(8))))

lines = ['# written by cityscapes.py from ' + log, 'cmd gamemode spectator @p', 'cmd difficulty peaceful', 'cmd weather clear 999999',
         'cmd time set %d' % time]
count = 0
for theme in sorted(places):
    for n, (ox, oz, district, street) in enumerate(places[theme][:per], 1):
        x0, z0 = ox * 16, oz * 16
        cx, cz = x0 + 80, z0 + 80
        lines.append('# %s %d: %s district, platmap at chunk %d, %d' % (theme, n, district, ox, oz))
        # crossings: chunk 2 or 7 of a platmap, its middle block. The next platmap's chunk 7 is 3 chunks back.
        views = [('nw', x0 - 40, z0 - 40, -45), ('ne', x0 + 200, z0 - 40, 45), ('se', x0 + 200, z0 + 200, 135),
                 ('sw', x0 - 40, z0 + 200, -135)]
        first = True
        for name, x, z, yaw in views:
            for tag, up, pitch in (('', 70, 16), ('_high', 130, 28)):
                lines.append('goto %d %d %d %d %d %s' % (x, street + up, z, yaw, pitch, '80 9000' if first else '40 3000'))
                lines.append('cmd time set %d' % time)
                lines.append('wait 10')
                lines.append('shot %s_%d_%s%s' % (theme, n, name, tag))
                first = False
        lines += ['goto %d %d %d -90 2' % (x0 + 40, street + 14, z0 + 40), 'shot %s_%d_street' % (theme, n),
                  'goto %d %d %d -45 38' % (x0 + 40, street + 110, z0 + 40), 'shot %s_%d_roofs' % (theme, n)]
        if far:
            for name, x, z, yaw in (('far_n', cx, cz - 420, 0), ('far_e', cx + 420, cz, 90), ('far_s', cx, cz + 420, 180),
                                    ('far_w', cx - 420, cz, -90)):
                lines += ['goto %d %d %d %d 14' % (x, street + 100, z, yaw),
                          'cmd time set %d' % time, 'wait 10', 'shot %s_%d_%s' % (theme, n, name)]
        count += 1
lines.append('quit')
open(out, 'w').write('\n'.join(lines) + '\n')
print('%d places of %d themes -> %s' % (count, len(places), out))
