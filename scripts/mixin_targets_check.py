#!/usr/bin/env python3
"""mixin_targets_check.py <mixin dir> <Mojang-named Minecraft jar> <javap>: every @Mixin target method, @At INVOKE
target and @Shadow field named in a Fabric line's mixin sources exists in that line's Minecraft jar (by name; by
descriptor when one is given). Prints BAD <n>; 0 is a pass.

Why: a client mixin whose target is gone stops the GAME loading (defaultRequire 1), and no server run loads a client
class, so the self-test passes. It found all three 26.x Fabric lines crashing at start (2026-12-14: no
loadDefaultProfile on 26.x, Minecraft.setScreen moved to Gui on 26.2). Proved on that positive first.

The named jars (Loom's cache): 26.x ~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged-deobf/
<v>/minecraft-merged-deobf-<v>.jar; 1.20.1/1.21.x .../minecraft-merged/<v>-loom.mappings.<v_>.layered+hash.*/
minecraft-merged-<...>.jar. Use JDK 25's javap for every line."""
import re, subprocess, sys, os

mdir, jar, javap = sys.argv[1:4]
cache = {}

def members(cls):
    if cls not in cache:
        r = subprocess.run([javap, '-p', '-s', '-cp', jar, cls], capture_output=True, text=True)
        names = {}
        lines = r.stdout.splitlines()
        for i, l in enumerate(lines):
            m = re.search(r'([\w$<>]+)\(', l)
            if m and i + 1 < len(lines) and 'descriptor:' in lines[i + 1]:
                names.setdefault(m.group(1), []).append(lines[i + 1].split('descriptor:')[1].strip())
            m2 = re.search(r'\s([\w$]+);$', l)
            if m2 and '(' not in l and i + 1 < len(lines) and 'descriptor:' in lines[i + 1]:
                names.setdefault(m2.group(1), []).append(lines[i + 1].split('descriptor:')[1].strip())
        cache[cls] = (r.returncode == 0, names)
    return cache[cls]

bad = 0
for f in sorted(os.listdir(mdir)):
    if not f.endswith('.java'):
        continue
    src = open(os.path.join(mdir, f)).read()
    imports = dict((i.split('.')[-1], i) for i in re.findall(r'^import ([\w.]+);', src, re.M))
    tm = re.search(r'@Mixin\((?:value\s*=\s*)?\{?([\w.]+)\.class', src)
    if not tm:
        print(f'{f}: no @Mixin target found'); bad += 1; continue
    simple = tm.group(1)
    target = imports.get(simple.split('.')[0], simple)
    if '.' in simple and simple.split('.')[0] in imports:
        target = imports[simple.split('.')[0]] + '$' + '$'.join(simple.split('.')[1:])
    ok, names = members(target)
    if not ok:
        print(f'{f}: target class {target} NOT FOUND'); bad += 1; continue
    for grp in re.findall(r'method\s*=\s*(\{[^}]*\}|"[^"]*")', src):
        for meth in re.findall(r'"([^"]+)"', grp):
            name, _, desc = meth.partition('(')
            descs = names.get(name)
            if not descs:
                print(f'{f}: {target}.{name} MISSING'); bad += 1
            elif desc and ('(' + desc) not in descs:
                print(f'{f}: {target}.{name}({desc} descriptor MISSING; have {descs}'); bad += 1
            else:
                print(f'{f}: {target}.{meth} ok')
    for t in re.findall(r'target\s*=\s*"L([\w/$]+);([\w$<>]+)(\([^"]*)"', src):
        cls, name, desc = t
        ok2, n2 = members(cls.replace('/', '.'))
        if not ok2 or desc not in n2.get(name, []):
            print(f'{f}: @At target {cls}.{name}{desc} MISSING'); bad += 1
        else:
            print(f'{f}: @At {cls.split("/")[-1]}.{name} ok')
    for sh in re.findall(r'@Shadow[^;]*?\s(\w+)\s*;', src, re.S):
        if sh not in names:
            print(f'{f}: shadow field {target}.{sh} MISSING'); bad += 1
print('BAD', bad)
