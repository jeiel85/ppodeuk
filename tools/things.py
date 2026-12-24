"""Turns the pictures in art/things into what the game uses: a smaller picture each, and for each the colour of its ground
and the cells where the thing itself is (dirt lies only there).

usage: python tools/things.py [--preview <png>]

Writes app/src/main/res/drawable-nodpi/thing_NN.webp, core/Things.kt and ui/Art.kt. Run it again after adding a picture
(art/things/NN-word.png) and its name below.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SIDE, SHOWN = 48, 768
NAMES = {"teacup": "찻잔", "boot": "장화", "kettle": "주전자", "plant": "화분", "clock": "자명종", "wateringcan": "물뿌리개", "pan": "프라이팬",
         "sneaker": "운동화", "mirror": "손거울", "lamp": "스탠드", "radio": "라디오", "toycar": "장난감 자동차", "ukulele": "우쿨렐레", "helmet": "헬멧",
         "camera": "사진기", "piggybank": "돼지 저금통", "trophy": "우승컵", "bell": "종", "globe": "지구본", "teapot": "찻주전자"}

def ground(a):
    """The colour of the picture's edge: the middle value of a thin band all round."""
    b = np.concatenate([a[:12].reshape(-1, 3), a[-12:].reshape(-1, 3), a[:, :12].reshape(-1, 3), a[:, -12:].reshape(-1, 3)])
    return np.median(b, axis=0)

def inside(solid):
    """What the ground cannot reach from the edge is inside the thing, whatever its colour: a white cup on a pale wall is still a cup."""
    h, w = solid.shape; seen = np.zeros_like(solid); stack = [(y, x) for y in range(h) for x in (0, w - 1)] + [(y, x) for x in range(w) for y in (0, h - 1)]
    while stack:
        y, x = stack.pop()
        if 0 <= y < h and 0 <= x < w and not seen[y, x] and not solid[y, x]:
            seen[y, x] = True; stack += [(y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)]
    return ~seen

def thing(path):
    im = Image.open(path).convert("RGB").resize((1024, 1024), Image.LANCZOS); a = np.asarray(im).astype(float); g = ground(a)
    far = np.sqrt(((a - g) ** 2).sum(axis=2))
    # Edges first, then closed: a thin outline is enough to hold the ground out of a pale thing.
    rough = Image.fromarray(((far > 26) * 255).astype("uint8")).filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.MinFilter(9))
    small = np.asarray(rough.resize((256, 256), Image.BILINEAR)) > 127
    # A gap that shows the wall, the inside of a handle, is not the thing: what is enclosed counts only where it is not the wall's own colour.
    wall = np.asarray(Image.fromarray(((far > 10) * 255).astype("uint8")).filter(ImageFilter.MedianFilter(5)).resize((256, 256), Image.BILINEAR)) > 127
    # A pale thing's outline may have gaps: it is closed more boldly before asking what it holds.
    held = inside(np.asarray(rough.filter(ImageFilter.MaxFilter(31)).filter(ImageFilter.MinFilter(31)).resize((256, 256), Image.BILINEAR)) > 127)
    filled = Image.fromarray(((small | (held & wall)) * 255).astype("uint8")).resize((SIDE * 8, SIDE * 8), Image.BILINEAR)
    cover = np.asarray(filled).astype(float).reshape(SIDE, 8, SIDE, 8).mean(axis=(1, 3)) / 255
    mask = cover > .5
    bits = "".join("1" if v else "0" for v in mask.reshape(-1)); code = "".join("%x" % int(bits[i:i + 4], 2) for i in range(0, len(bits), 4))
    return im, tuple(int(round(v)) for v in g), mask, code

if __name__ == "__main__":
    files = sorted((ROOT / "art/things").glob("*.png")); res = ROOT / "app/src/main/res/drawable-nodpi"; res.mkdir(parents=True, exist_ok=True)
    rows, ids, shown = [], [], []
    for n, f in enumerate(files, 1):
        word = f.stem.split("-", 1)[1]; im, g, mask, code = thing(f)
        assert word in NAMES, f"no name for {f.name}"; assert int(f.stem[:2]) == n, f"{f.name} is not picture {n}"
        assert 350 <= mask.sum() <= 1900, f"{f.name}: the thing covers {mask.sum()} cells of {SIDE * SIDE}, which cannot be right"
        im.resize((SHOWN, SHOWN), Image.LANCZOS).save(res / f"thing_{n:02d}.webp", quality=88, method=6)
        rows.append(f'    Picture("{NAMES[word]}", 0x{g[0]:02X}{g[1]:02X}{g[2]:02X}, "{code}"),'); ids.append(f"R.drawable.thing_{n:02d}")
        tint = np.asarray(im.resize((SIDE * 6, SIDE * 6))).astype(float); m = np.kron(mask, np.ones((6, 6), dtype=bool)); tint[m] = tint[m] * .45 + np.array([120, 60, 160]) * .55
        shown.append(Image.fromarray(tint.astype("uint8"))); print(f"{f.name}: {NAMES[word]}, ground #{g[0]:02X}{g[1]:02X}{g[2]:02X}, {int(mask.sum())} cells")
    (ROOT / "app/src/main/java/com/jeiel85/ppodeuk/core/Things.kt").write_text(
        "package com.jeiel85.ppodeuk.core\n\n// Written by tools/things.py from the pictures in art/things. Do not edit by hand.\n\n"
        "/** A picture of a thing: its name, the colour of the wall behind it, and a bit for every cell of the picture, set where the thing is (rows from the top, four cells a letter). */\n"
        "class Picture(val name: String, val ground: Int, val mask: String)\n\nval PICTURES = listOf(\n" + "\n".join(rows) + "\n)\n", "utf-8", newline="\n")
    (ROOT / "app/src/main/java/com/jeiel85/ppodeuk/ui/Art.kt").write_text(
        "package com.jeiel85.ppodeuk.ui\n\nimport com.jeiel85.ppodeuk.R\n\n// Written by tools/things.py. Do not edit by hand.\n\n"
        "/** The pictures of the things, in the order of core/Things.kt. */\nval ART = intArrayOf(" + ", ".join(ids) + ")\n", "utf-8", newline="\n")
    if "--preview" in sys.argv:
        cols = 5; sheet = Image.new("RGB", (cols * SIDE * 6, -(-len(shown) // cols) * SIDE * 6), "white")
        for i, s in enumerate(shown): sheet.paste(s, (i % cols * SIDE * 6, i // cols * SIDE * 6))
        sheet.save(sys.argv[sys.argv.index("--preview") + 1])
