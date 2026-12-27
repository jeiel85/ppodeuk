#!/bin/bash
# Makes the pictures of the store page in store/: tools/store.sh
# The wide picture and the screens are drawn by the game's own code (the previews StoreCover, Store1, … in app/src/debug/…/ui/Previews.kt); the icon is cut from art/icon-1024.png.
set -e
cd "$(dirname "$0")/.."
raw="$(mktemp -d)"
bash tools/preview.sh "$raw" "StoreCover Store1 Store2 Store3 Store4 Store5"
python - "$(cygpath -w "$raw" 2>/dev/null || echo "$raw")" <<'END'
import sys
from pathlib import Path
import numpy as np
from PIL import Image
raw = Path(sys.argv[1]); to = Path("store"); (to / "screenshots/ko").mkdir(parents=True, exist_ok=True)
drawn = {f.name.split("_")[0]: f for f in raw.rglob("*.png")}
def keep(name, size, path):
    im = Image.open(drawn[name]).convert("RGB"); assert im.size == size, (name, im.size); im.save(to / path, optimize=True); print(path, im.size)
keep("StoreCover", (1024, 500), "feature-ko.png")
for n in range(1, 6): keep(f"Store{n}", (1080, 1920), f"screenshots/ko/{n}.png")
# The icon: the drawing, its pale bubbles too, with less of the plain ground around it than the launcher's needs (the store only rounds the corners).
im = Image.open("art/icon-1024.png").convert("RGB"); a = np.asarray(im).astype(int); ground = np.median(a[:12].reshape(-1, 3), axis=0)
ys, xs = np.nonzero(np.sqrt(((a - ground) ** 2).sum(axis=2)) > 30); mid = ((xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2); half = min(max(np.ptp(xs), np.ptp(ys)) / 2 / .76, *mid, im.width - mid[0], im.height - mid[1])
im.crop([round(v) for v in (mid[0] - half, mid[1] - half, mid[0] + half, mid[1] + half)]).resize((512, 512), Image.LANCZOS).save(to / "icon-512.png", optimize=True); print("icon-512.png")
END
