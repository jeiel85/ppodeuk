"""Turns the drawn pictures in art/new/ into the game's pictures in assets/gfx/.

python tools/art.py [--sheet preview.jpg] [--stand-in]
Figures are drawn on flat magenta: that is taken away, with its tint in the soft edges. The guests are set into a frame of 4 by 5 (8 by 10 units in the game), and gfx/guest.txt says which of its 48 by 60 cells each of them covers: there the dirt lies. A sheet holds six things in 3 columns and 2 rows; each is cut to itself.
--stand-in: plain shapes take the place of drawings that do not exist yet, to try the game out (never for a release: bundleRelease stops at the mark it leaves, assets/gfx/stand-in.txt).
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter, label
ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art/new"; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); made = []; missing = []

def clear(name):
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32); ground = np.median(rgb[:6].reshape(-1, 3), axis=0)
    # How magenta a place is: red and blue both well over green.
    pink = np.clip((np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / max(1.0, min(ground[0], ground[2]) - ground[1]), 0, 1); a = 1 - np.clip((pink - .3) / .5, 0, 1)
    out = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .08), 0, 255)
    edge = binary_dilation(a < .98, iterations=2); spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]) * edge; out[..., 0] -= spill * .8; out[..., 2] -= spill
    a[a < .05] = 0; return np.dstack([out, a * 255]).astype(np.uint8)
def save(im, name): im.save(OUT / f"{name}.png", optimize=True); made.append((name, im.size, (OUT / f"{name}.png").stat().st_size // 1024))
def cells(sheet):
    px = clear(sheet); h, w = px.shape[:2]; solid = px[..., 3] > 40; marks, n = label(solid); sizes = np.bincount(marks.ravel()); ys, xs = np.indices(solid.shape); cut = []
    middle = {k: (xs[marks == k].mean(), ys[marks == k].mean()) for k in range(1, n + 1) if sizes[k] > 60}
    for k in range(6):
        mine = [m for m, (x, y) in middle.items() if int(x * 3 / w) == k % 3 and int(y * 2 / h) == k // 3]; keep = np.isin(marks, mine); q = px.copy(); q[~keep] = 0; yy, xx = np.where(keep)
        cut.append(Image.fromarray(q, "RGBA").crop((int(xx.min()) - 1, int(yy.min()) - 1, int(xx.max()) + 2, int(yy.max()) + 2)))
    return cut
def smaller(c, size): f = size / max(c.size); return c.resize((max(1, round(c.width * f)), max(1, round(c.height * f))), Image.LANCZOS)
def six(sheet, names, size):
    """The six things of a sheet, each to its longest side."""
    for c, name in zip(cells(sheet), names): save(smaller(water(c) if name in ("splash", "suds") else c, size), name)
def water(c):
    """Clear things show the ground through themselves, not only at their edges: there red and blue go no further than green."""
    px = np.asarray(c).astype(np.float32).copy(); g = px[..., 1]; px[..., 0] = np.minimum(px[..., 0], g + 4); px[..., 2] = np.minimum(px[..., 2], g + 14); return Image.fromarray(px.astype(np.uint8), "RGBA")
def alone(c):
    """Without the bits of a neighbour that reach over the middle."""
    marks, n = label(c[..., 3] > 0); sizes = np.bincount(marks.ravel()); sizes[0] = 0; xs = np.indices(marks.shape)[1]
    for m in range(1, n + 1):
        if sizes[m] < sizes.max() * .02 and (at := xs[marks == m]).size and (at.min() < c.shape[1] * .04 or at.max() > c.shape[1] * .96): c[marks == m] = 0
    return c
def several(sheet, names, size):
    """One thing, or two side by side."""
    q = clear(sheet); w = q.shape[1] // len(names)
    for k, name in enumerate(names): c = alone(q[:, k * w:(k + 1) * w].copy()); yy, xx = np.where(c[..., 3] > 40); save(smaller(Image.fromarray(c[yy.min():yy.max() + 1, xx.min():xx.max() + 1], "RGBA"), size), name)

WHITE, MINT, COBALT, BRICK, YOLK, GREEN, CLAY, BLACK = (246, 245, 238), (169, 214, 203), (31, 78, 140), (200, 69, 47), (242, 181, 58), (46, 122, 104), (150, 104, 66), (40, 38, 42)
GUESTS = ["pig", "dog", "cat", "tortoise", "raccoon", "hippo", "goblin", "octopus", "tiger", "stone", "whale", "dragon"]
def fire(im):
    """Gives a painted shape the look of glaze: domed, lit from the upper left."""
    from scipy.ndimage import distance_transform_edt
    px = np.asarray(im).astype(float); a = px[..., 3] / 255; d = distance_transform_edt(a > .5); r = max(8.0, d.max() * .62); u = np.clip(d / r, 0, 1); lum = gaussian_filter(px[..., :3].mean(2), 3) * .02; high = gaussian_filter(r * np.sqrt(1 - (1 - u) ** 2), 4) + lum; gy, gx = np.gradient(high * .8); n = np.sqrt(gx * gx + gy * gy + 1); l = np.array([-.5, -.6, .62]); diff = (-gx * l[0] - gy * l[1] + l[2]) / n; h = np.array([l[0], l[1], l[2] + 1]); h /= np.linalg.norm(h); spec = np.clip((-gx * h[0] - gy * h[1] + h[2]) / n, 0, 1)
    rgb = px[..., :3] * (.52 + .55 * np.clip(diff, 0, 1))[..., None] + (np.clip(spec - .965, 0, 1) / .035)[..., None] ** 2 * 190; return Image.fromarray(np.dstack([rgb.clip(0, 255), px[..., 3]]).astype(np.uint8), "RGBA")
def frame(im):
    """Into the 4 by 5 frame: as large as it goes, standing on its foot."""
    k = min(752 / im.width, 944 / im.height); im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS); f = Image.new("RGBA", (768, 960), (0, 0, 0, 0)); f.paste(im, ((768 - im.width) // 2, 952 - im.height), im); return f
def cover(im): a = np.asarray(im.resize((48, 60), Image.BOX))[..., 3]; return ["".join("1" if v > 120 else "0" for v in row) for row in a]
def stand(name, w, h, kind, col, word=""):
    """A stand-in: the shape in plain glaze."""
    W, H = w * 2, h * 2; im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    def oval(x0, y0, x1, y1, c, **k): d.ellipse((x0 * W, y0 * H, x1 * W, y1 * H), fill=c, **k)
    def poly(c, *p): d.polygon([(x * W, y * H) for x, y in p], fill=c)
    dark = tuple(int(v * .5) for v in col)
    if kind == "guest":
        k = GUESTS.index(word.split("+")[0]); happy = "+" in word; belly = tuple(min(255, int(v * .55 + 118)) for v in col)
        if k in (2, 4, 8, 11): [poly(col, (.5 + s * .10, .14), (.5 + s * .34, .0), (.5 + s * .36, .24)) for s in (-1, 1)]
        elif k in (0, 5): [oval(.5 + s * .26 - .09, .03, .5 + s * .26 + .09, .17, col) for s in (-1, 1)]
        elif k == 1: [oval(.5 + s * .33 - .11, .10, .5 + s * .33 + .11, .46, dark) for s in (-1, 1)]
        elif k == 6: poly(WHITE, (.44, .10), (.5, .0), (.56, .10))
        elif k == 9: d.rectangle((.24 * W, .02 * H, .76 * W, .12 * H), fill=col); d.rectangle((.16 * W, .11 * H, .84 * W, .16 * H), fill=dark)
        if k == 3: oval(.02, .30, .98, .96, dark)
        oval(.06, .36, .94, .99, col); oval(.20, .48, .80, .97, belly); oval(.16, .05, .84, .50, col); [oval(.5 + s * .30 - .13, .88, .5 + s * .30 + .13, 1.0, col) for s in (-1, 1)]
        if k == 4: oval(.24, .20, .76, .33, BLACK)
        if k == 8: [d.line(((.5 + s * a) * W, b * H, (.5 + s * (a + .12)) * W, (b + .03) * H), fill=BLACK, width=26) for s in (-1, 1) for a, b in ((.16, .11), (.24, .40), (.30, .52), (.28, .64), (.24, .76))]
        if k == 7: [oval(.12 + .13 * n, .78, .24 + .13 * n, .99, dark) for n in range(6)]
        if k in (3, 10, 11): [d.line((.24 * W, (.56 + .08 * n) * H, .76 * W, (.56 + .08 * n) * H), fill=dark, width=10) for n in range(5)]
        for s in (-1, 1):
            x = .5 + s * .15
            if happy: d.arc(((x - .05) * W, .22 * H, (x + .05) * W, .30 * H), 180, 360, fill=BLACK, width=18)
            else: d.line(((x - .05) * W, .26 * H, (x + .05) * W, .26 * H), fill=BLACK, width=16)
        if k in (0, 5): oval(.36, .29, .64, .42, belly); [oval(.5 + s * .06 - .02, .33, .5 + s * .06 + .02, .37, dark) for s in (-1, 1)]
        else: oval(.46, .30, .54, .34, BLACK)
        if happy: d.chord((.38 * W, .33 * H, .62 * W, .46 * H), 0, 180, fill=(120, 30, 30)); d.rounded_rectangle((.22 * W, .0, .78 * W, .09 * H), 40, fill=WHITE); [oval(.5 + s * .29 - .08, -.01, .5 + s * .29 + .08, .10, WHITE) for s in (-1, 1)]; d.line((.82 * W, .5 * H, .93 * W, .26 * H), fill=col, width=int(.10 * W)); d.rounded_rectangle((.88 * W, .12 * H, .98 * W, .28 * H), 20, fill=YOLK)
        else: d.arc((.42 * W, .37 * H, .58 * W, .44 * H), 190, 350, fill=BLACK, width=14)
    elif kind == "mitt": d.rounded_rectangle((.14 * W, .08 * H, .86 * W, .94 * H), 90, fill=col); [d.line((.16 * W, y * H, .84 * W, y * H), fill=dark, width=8) for y in np.linspace(.18, .86, 12)]
    elif kind == "piece": poly(col, (.08, .30), (.34, .06), (.70, .12), (.94, .44), (.80, .84), (.44, .94), (.14, .74))
    elif kind == "rolls": [d.line((x * W, y * H, (x + .34) * W, (y + b) * H), fill=col, width=int(.13 * W)) for x, y, b in ((.12, .24, .1), (.44, .5, -.12), (.2, .74, .06))]
    elif kind == "flea": oval(.22, .30, .84, .74, col); oval(.10, .36, .36, .62, col); [d.line((x * W, .66 * H, (x - .12) * W, .94 * H), fill=col, width=16) for x in (.4, .56, .72)]
    elif kind == "suds": [oval(x - r, y - r, x + r, y + r, (255, 255, 255)) for x, y, r in ((.3, .62, .2), (.52, .5, .24), (.74, .62, .19), (.42, .76, .16), (.62, .78, .17))]
    elif kind == "splash": poly((206, 234, 238, 210), (.02, .96), (.10, .30), (.22, .62), (.34, .08), (.48, .56), (.60, .02), (.70, .58), (.86, .22), (.98, .96))
    elif kind == "duck": oval(.12, .42, .86, .94, col); oval(.44, .10, .84, .54, col); poly(BRICK, (.80, .30), (1.0, .36), (.80, .42)); oval(.62, .24, .68, .31, BLACK)
    else: oval(.08, .08, .92, .92, col); oval(.30, .30, .70, .70, dark)
    im = im.resize((w, h), Image.LANCZOS); im = im if kind in ("splash", "suds") else fire(im); im = frame(im) if kind == "guest" else im; save(im, name); return im
def have(n): e = (ART / f"{n}.png").exists(); (None if e else missing.append(n)); return e

covers = {}
for k, g in enumerate(GUESTS):
    if have(g):
        q = clear(g); half = q.shape[1] // 2
        for n, side in enumerate(("guest", "happy")): c = q[:, n * half:(n + 1) * half]; yy, xx = np.where(c[..., 3] > 40); im = frame(Image.fromarray(c[yy.min():yy.max() + 1, xx.min():xx.max() + 1], "RGBA")); save(im, f"{side}{k}"); covers.setdefault(k, cover(im))
# A sheet: its name, what is on it, how long the longest side of each is to be.
SHEETS = [("tools1", [f"trick{k}" for k in range(6)], 260), ("tools2", [f"trick{k}" for k in range(6, 12)], 260), ("things", ["gear0", "gear1", "gear2", "gear3", "gear4", "coin"], 260), ("towels", [f"towel{k}" for k in range(6)], 330), ("bits", ["crust0", "crust1", "rolls", "flea", "suds", "splash"], 420)]
for sheet, names, size in SHEETS:
    if have(sheet): six(sheet, names, size)
if have("key-a"): save(Image.open(ART / "key-a.png").convert("RGB"), "title")
for k in range(4):
    if have(f"scene{k}"): save(Image.open(ART / f"scene{k}.png").convert("RGB").resize((853, 1280), Image.LANCZOS), f"scene{k}")
mark = OUT / "stand-in.txt"; mark.unlink(missing_ok=True)
if missing: print("not drawn yet:", ", ".join(missing))
if missing and "--stand-in" in sys.argv:
    wall = Image.open(OUT / "wall.png").convert("RGB")
    def scene(name, tint, glow, k):
        w, h = 576, 864; t = wall.resize((288, 288), Image.LANCZOS); q = Image.new("RGB", (w, h)); [q.paste(t, (x, y)) for x in (0, 288) for y in (0, 288, 576)]; p = np.asarray(q).astype(float) / 255 * np.array(tint); y, x = np.mgrid[0:h, 0:w].astype(float); p = p * .72 + p.mean(axis=(0, 1)) * .28; g = np.exp(-(((x / w - .3) / .5) ** 2 + ((y / h - .22) / .4) ** 2))[..., None]; p = p * (.80 + .16 * (1 - y / h))[..., None] + np.array(glow) * g * .28
        f = np.clip((y / h - .76) / .008, 0, 1)[..., None]; p = p * (1 - f) + (np.array(tint) * .46 + 34 * np.sin(y / 9)[..., None] * .2) * f; Image.fromarray(p.clip(0, 255).astype(np.uint8), "RGB").save(OUT / f"{name}.png")
    for k, (tint, glow) in enumerate((((255, 255, 250), (255, 250, 226)), ((120, 150, 176), (255, 210, 150)), ((255, 140, 96), (255, 200, 110)), ((96, 170, 220), (170, 240, 250)))):
        if f"scene{k}" in missing: scene(f"scene{k}", tint, glow, k)
    if "key-a" in missing: scene("title", (255, 255, 250), (255, 250, 226), 0)
    COL = (WHITE, (214, 206, 190), WHITE, (120, 176, 140), (170, 120, 84), (120, 150, 170), (90, 160, 90), BRICK, YOLK, (108, 110, 114), COBALT, GREEN)
    for k, g in enumerate(GUESTS):
        if g in missing: covers[k] = cover(stand(f"guest{k}", 380, 470, "guest", COL[k], g)); stand(f"happy{k}", 380, 470, "guest", COL[k], g + "+")
    def shape(n):
        k = int(n[-1]) if n[-1].isdigit() else 0
        if n[:5] == "towel": return (270, 330, "mitt", ((86, 180, 70), (222, 200, 140), (130, 134, 140), (236, 120, 96), WHITE, (226, 176, 60))[k])
        if n[:5] == "crust": return (200, 200, "piece", CLAY if k == 0 else (110, 100, 60))
        return dict(rolls=(200, 200, "rolls", (128, 112, 98)), flea=(160, 150, "flea", BLACK), suds=(260, 230, "suds", WHITE), splash=(420, 300, "splash", WHITE), trick9=(230, 220, "duck", YOLK), coin=(200, 200, "coin", YOLK), trick0=(200, 240, "mitt", (86, 180, 70))).get(n) or (230, 230, "icon", (MINT, COBALT, BRICK, YOLK, GREEN)[sum(map(ord, n)) % 5])
    for sheet, names, size in SHEETS:
        if sheet in missing:
            for n in names: stand(n, *shape(n))
    mark.write_text("Some pictures are stand-ins: " + ", ".join(missing) + "\n", newline="\n")
if len(covers) == len(GUESTS): (OUT / "guest.txt").write_text("\n".join(l for k in range(len(GUESTS)) for l in covers[k]) + "\n", newline="\n")
if missing and "--stand-in" not in sys.argv: mark.write_text("Not drawn yet: " + ", ".join(missing) + "\n", newline="\n"); print("NOT DRAWN YET: " + ", ".join(missing))
print("\n".join(f"{n} {s} {k} KB" for n, s, k in made if "--stand-in" not in sys.argv))
if "--sheet" in sys.argv:
    W = 1600; board = Image.new("RGB", (W, 2400), (120, 120, 110)); x = y = row = 0
    for n in dict.fromkeys(m[0] for m in made):
        im = Image.open(OUT / f"{n}.png").convert("RGBA"); im.thumbnail((190, 190))
        if x + im.width > W: x = 0; y += row; row = 0
        board.paste(im, (x, y), im); x += im.width + 8; row = max(row, im.height + 8)
    board.crop((0, 0, W, y + row)).save(sys.argv[sys.argv.index("--sheet") + 1], quality=88)
