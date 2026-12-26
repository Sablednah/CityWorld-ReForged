#!/usr/bin/env python3
"""
Reads every sign's text out of a saved world: what a language world really wrote.

    scripts/sign_scan.py <region dir>            every different line, most common first
    scripts/sign_scan.py <region dir> --latin    only lines with Latin letters: in a Chinese world, what is still English
    scripts/sign_scan.py <region dir> --signs    each sign whole, with its position

For a language file's upkeep: make a world in the language (naming.language, or a client in that language), walk or
probe some of it (-Dcityworld.probe=0,0 with -Dcityworld.probe.radius=5 on a dev server), STOP the server so the
region files are flushed, and scan. A line that is still English is either a name (fine) or a fixed word the language
file lacks: its key is sign.<the line in lower case, other characters as _>, see scripts/gen_world_lang.py.
The region dir is <world>/region on 1.20.1 to 1.21.11 and <world>/dimensions/minecraft/overworld/region from 26.1.
"""
import io
import os
import re
import struct
import sys
import zlib
from collections import Counter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from region_dump import read_nbt  # noqa: E402


def text_of(message):
    """A sign line as saved: a plain string, or a component ({"text": ...}, or its JSON on older versions)."""
    if isinstance(message, dict):
        return str(message.get("text", "")) + "".join(text_of(e) for e in message.get("extra", []))
    s = str(message)
    if s.startswith("{") or s.startswith('"'):
        try:
            import json
            return text_of(json.loads(s))
        except ValueError:
            return s
    return s


def signs(folder):
    for name in sorted(os.listdir(folder)):
        data = open(os.path.join(folder, name), "rb").read()
        if len(data) < 8192:
            continue
        for i in range(1024):
            off = struct.unpack(">I", data[i * 4:i * 4 + 4])[0]
            if not off:
                continue
            at = (off >> 8) * 4096
            n = struct.unpack(">I", data[at:at + 4])[0]
            raw = data[at + 5:at + 4 + n]
            try:
                nbt = read_nbt(io.BytesIO(zlib.decompress(raw) if data[at + 4] == 2 else raw))
            except Exception:
                continue
            root = nbt[1] if isinstance(nbt, tuple) else nbt
            for be in root.get("block_entities", []):
                if "sign" in str(be.get("id", "")):
                    lines = [text_of(m) for m in be.get("front_text", {}).get("messages", [])]
                    yield be["x"], be["y"], be["z"], str(be.get("id")), lines


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(2)
    found = list(signs(sys.argv[1]))
    print("%d signs" % len(found))
    if "--signs" in sys.argv:
        for x, y, z, kind, lines in found:
            print("%6d %4d %6d  %-28s %s" % (x, y, z, kind, " / ".join(l for l in lines if l)))
        return
    count = Counter(line for *_, lines in found for line in lines if line.strip())
    latin = "--latin" in sys.argv
    shown = 0
    for line, n in count.most_common():
        if latin and not re.search(r"[A-Za-z]{2}", line):
            continue
        print("%5d  %s" % (n, line))
        shown += 1
    print("%d different lines%s" % (shown, " with Latin letters" if latin else ""))


if __name__ == "__main__":
    main()
