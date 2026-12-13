#!/usr/bin/env python3
"""sheet.py <screenshots dir> <out.jpg> [name prefix]: every picture small on one sheet, named, to choose from."""
import sys, os
from PIL import Image, ImageDraw
src, out = sys.argv[1], sys.argv[2]
prefix = sys.argv[3] if len(sys.argv) > 3 else ''
names = sorted(f for f in os.listdir(src) if f.endswith('.png') and f.startswith(prefix))
w, h, cols = 480, 270, 6
rows = (len(names) + cols - 1) // cols
sheet = Image.new('RGB', (cols * w, rows * (h + 18)), (20, 20, 20))
d = ImageDraw.Draw(sheet)
for i, name in enumerate(names):
    im = Image.open(os.path.join(src, name)).convert('RGB').resize((w, h))
    x, y = (i % cols) * w, (i // cols) * (h + 18)
    sheet.paste(im, (x, y + 18))
    d.text((x + 4, y + 3), name[:-4], fill=(255, 255, 255))
sheet.save(out, quality=88)
print(len(names), 'pictures ->', out, sheet.size)
