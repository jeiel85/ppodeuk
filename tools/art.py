"""Turns the picture of the title, art/title.png, into the parts the title is put together of.

python tools/art.py [--preview sheet.png]
The picture is a tiled wall with a steamed mirror over a bathtub full of foam. Screens have many shapes, so it is taken apart: `title_wall` is two by two tiles that go on in every direction,
`title_mirror` the mirror with its frame and the drops that hang from it, `title_tub` the tub from its rim down, with both its ends (ENDS in ui/Title.kt says how much of it they are). Around the mirror and the tub the wall is see-through.
Where the glass lies in `title_mirror` is written down in ui/Mirror.kt (GLASS), how large a tile is in ui/Title.kt (TILES).
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent; RES = ROOT / "app/src/main/res/drawable-nodpi"
im = Image.open(ROOT / "art/title.png").convert("RGB"); assert im.size == (1024, 1536), im.size
a = np.asarray(im).astype(np.float32)
def keep(name, picture, quality):
    out = RES / f"title_{name}.webp"; picture.save(out, "WEBP", quality=quality, method=6); print(f"{name}: {picture.size}, {out.stat().st_size // 1024} KB")

# The wall: two by two tiles, from the middle of one joint to the middle of the next but one, made a round 256 across. Its sides are blended into each other, so that no edge shows where it goes on.
x0, y0, wide, high, soft = 185, 824, 260, 258, 10
wall = a[y0:y0 + high, x0:x0 + wide].copy()
for k in range(soft):
    s = (k + .5) / soft / 2 + .5  # (half and half at the seam itself, all its own `soft` points further in)
    wall[:, k] = a[y0:y0 + high, x0 + k] * s + a[y0:y0 + high, x0 + wide + k] * (1 - s)
own = wall.copy()
for k in range(soft): s = (k + .5) / soft / 2 + .5; wall[k] = own[k] * s + a[y0 + high + k, x0:x0 + wide] * (1 - s)
wall = Image.fromarray(wall.clip(0, 255).astype(np.uint8)).resize((256, 256), Image.LANCZOS); keep("wall", wall, 90)

# The mirror: the frame is a rounded box; what the drops add under it is found by its colour. (Drawn four times as large and made small again: a clean edge.)
box = (60, 112, 964, 676); edge = Image.new("L", (904 * 4, 564 * 4), 0); d = ImageDraw.Draw(edge)
d.rounded_rectangle([(66.5 - 60) * 4, (120 - 112) * 4, (957 - 60) * 4, (657.5 - 112) * 4], 92 * 4, fill=255)
for x, foot in ((229, 671), (511, 667), (802, 670)): d.ellipse([(x - 11 - 60) * 4, (foot - 30 - 112) * 4, (x + 11 - 60) * 4, (foot - 112) * 4], fill=255)
mirror = im.crop(box).convert("RGBA"); mirror.putalpha(edge.resize((904, 564), Image.LANCZOS)); keep("mirror", mirror, 90)

# The tub: from the first point of each column that is not the wall's green, down to the foot.
top = 1290; part = a[top:]; green = part[..., 1] - np.maximum(part[..., 0], part[..., 2])  # (the wall is greener than it is anything else; the duck and the cloth are not)
at = np.argmax(green < 12, axis=0); x = np.arange(1024); here, over = green[at, x], green[np.maximum(at - 1, 0), x]
first = at - np.clip((12 - here) / np.maximum(over - here, 1), 0, 1) + 1.2  # (between two points where the colour turns, and a little further in, where nothing of the wall is mixed in any more)
first = np.array([np.median(first[max(0, k - 2):k + 3]) for k in x])
alpha = np.clip(np.arange(part.shape[0])[:, None] + .5 - first[None, :], 0, 1)
tub = np.dstack([part, alpha * 255])
# The picture ends just before the tub does. For a screen that is wider than the tub both ends are rounded off: the outline runs on in the same slope and turns down, and what is under it goes on as it was at the picture's edge, a little darker the further round.
END = 44
def end(column, rim, slope):
    out = np.zeros((tub.shape[0], END, 4), np.float32); rows = np.arange(tub.shape[0])
    for d in range(1, END + 1):
        under = slope * d + 58 * (1 - np.sqrt(max(0, 1 - (d / (END + .5)) ** 2))); src = np.clip(rows - under, 0, len(rows) - 1); low = src.astype(int); high = np.minimum(low + 1, len(rows) - 1); f = (src - low)[:, None]
        out[:, d - 1, :3] = (column[low] * (1 - f) + column[high] * f) * (1 - .15 * (d / END) ** 2); out[:, d - 1, 3] = np.clip(rows + .5 - rim - under, 0, 1) * 255 * (.5 if d == END else 1)
    return out
def edge(x, step): return part[:, x], first[x], (first[x] - first[x + step * 24]) / 24  # (its colours, where its rim is, and how steeply the rim falls there)
tub = np.hstack([end(*edge(1, 1))[:, ::-1], tub, end(*edge(1022, -1))]); tub = Image.fromarray(tub.clip(0, 255).astype(np.uint8), "RGBA"); keep("tub", tub, 88)
print("the rim begins at", int(first.min()), "in the middle and", int(first[2]), "at the sides; its foot is", part[-1, 512].astype(int).tolist())

if "--preview" in sys.argv:
    # The parts put together again on a wider wall, to see the cut edges.
    sheet = Image.new("RGB", (1280, 1024))
    for y in range(0, 1024, 256):
        for x in range(0, 1280, 256): sheet.paste(wall, (x, y))
    sheet.paste(mirror, (100, 60), mirror); sheet.paste(tub, (128, 1024 - tub.height), tub); sheet.save(sys.argv[sys.argv.index("--preview") + 1])
