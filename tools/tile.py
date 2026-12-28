"""Fires everything that is not a figure: glazed tiles behind words and buttons (nearly white, coloured in the game, with their highlights apart so that those stay white), the tiled wall, the name of the game, and the grain that the dirt, the crust and the suds are made of (see assets/shader/body.frag).

python tools/tile.py [plates|logo|wall|grit|foam]   (foam needs what tools/art.py makes)
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import distance_transform_edt, gaussian_filter, map_coordinates
from scipy.spatial import cKDTree
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(31)

def noise(h, w, s): a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); return a / a.std()
def save(rgb, a, name, more=""): rgb = np.repeat(rgb[..., None], 3, 2) if rgb.ndim == 2 else rgb; Image.fromarray(np.dstack([rgb.clip(0, 255), np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True); print(name, (OUT / f"{name}.png").stat().st_size // 1024, "KB")
def shape(w, h, r, pad=9, wobble=1.2):
    k = 2; im = Image.new("L", (w * k, h * k), 0); ImageDraw.Draw(im).rounded_rectangle((pad * k, pad * k, (w - pad) * k - 1, (h - pad) * k - 1), r * k, fill=255); a = np.asarray(im.resize((w, h), Image.LANCZOS)) / 255; y, x = np.mgrid[0:h, 0:w].astype(float); a = map_coordinates(a, [y + noise(h, w, 34) * wobble, x + noise(h, w, 34) * wobble], order=1); return a, distance_transform_edt(a > .5)
def light(height, k=1.0):
    """The big window at the upper left, as a glazed surface shows it: soft shade, and a sharp highlight."""
    gy, gx = np.gradient(height * k); n = np.sqrt(gx * gx + gy * gy + 1); nx, ny, nz = -gx / n, -gy / n, 1 / n; l = np.array([-.52, -.62, .59]); l /= np.linalg.norm(l); d = nx * l[0] + ny * l[1] + nz * l[2]; hx, hy, hz = l[0], l[1], l[2] + 1; m = np.sqrt(hx * hx + hy * hy + hz * hz); s = (nx * hx + ny * hy + nz * hz) / m; return d, np.clip(s, 0, 1)
def dome(d, r): u = np.clip(d / r, 0, 1); return r * np.sqrt(1 - (1 - u) ** 2)

def glazed(name, w, h, r, thick, line=0):
    """A tile: thick glaze that runs thin at the rim (a little biscuit shows), pinholes, crackle; `line`: a cobalt brush line painted inside the rim."""
    a, d = shape(w, h, r); high = dome(d, thick) * .75 + gaussian_filter(rng.standard_normal((h, w)), 9) * 3.2; diff, spec = light(high, .9); tone = 206 + 52 * diff + noise(h, w, 46) * 3; rim = np.exp(-(d / 2.6) ** 2); rgb = np.repeat(tone[..., None], 3, 2); pool = np.exp(-((d - thick * .9) / (thick * .45)) ** 2)[..., None]; rgb -= pool * np.array([13, 8, 4.]); rgb = rgb * (1 - rim[..., None] * .55) + np.array([196, 152, 112.]) * rim[..., None] * .55
    for _ in range(int(w * h / 9000)): py, px = rng.integers(12, h - 12), rng.integers(12, w - 12); rgb[py:py + 2, px:px + 2] *= .78
    if line: q = np.exp(-((d - line - noise(h, w, 18) * .7) / 1.7) ** 2) * (.72 + .28 * np.clip(noise(h, w, 12) * .5 + .6, 0, 1)); rgb = rgb * (1 - q[..., None]) + np.array([31, 78, 140.]) * q[..., None]
    save(rgb, np.clip(a * 1.5 - .25, 0, 1), name); g = np.clip(spec - .955, 0, 1) / .045; g = g ** 2.2 * np.clip(d / 3, 0, 1); y = np.mgrid[0:h, 0:w][0] / h; sheet = np.clip(1 - y / .46, 0, 1) ** .7 * np.clip((d - 7) / 5, 0, 1) * .17; save(np.full((h, w), 255.), np.maximum(g * .95, sheet) * (a > .5), name + "_g")
def plates():
    glazed("bar", 720, 176, 34, 24); glazed("chip", 360, 176, 60, 24); glazed("tape", 900, 176, 26, 22); glazed("slab", 720, 900, 40, 26, 30); glazed("note", 900, 270, 34, 24, 26); glazed("lump", 300, 300, 140, 40)

def wall():
    """Small square tiles, each fired a little differently, laid not quite straight. Repeats."""
    n = 8; s = 96; size = n * s; rgb = np.zeros((size, size, 3)); y, x = np.mgrid[0:s, 0:s].astype(float); e = np.minimum(np.minimum(x, y), np.minimum(s - 1 - x, s - 1 - y))
    for j in range(n):
        for i in range(n): d = np.clip(e - 3.2, 0, None); wave = gaussian_filter(rng.standard_normal((s, s)), 14) * 26; diff, spec = light(dome(d, 9) * .8 + wave + (x * rng.normal(0, .016) + y * rng.normal(0, .016)), 1); col = np.array([169, 214, 203.]) * rng.uniform(.93, 1.04) + rng.normal(0, 3, 3); c = col * (.62 + .42 * diff)[..., None] + (np.clip(spec - .965, 0, 1) / .035)[..., None] ** 2.4 * 150; g = np.clip((3.6 - e) * .8, 0, 1)[..., None]; rgb[j * s:(j + 1) * s, i * s:(i + 1) * s] = c * (1 - g) + np.array([136, 150, 144.]) * g
    Image.fromarray(rgb.clip(0, 255).astype(np.uint8), "RGB").resize((512, 512), Image.LANCZOS).save(OUT / "wall.png", optimize=True); print("wall", (OUT / "wall.png").stat().st_size // 1024, "KB")

def foam():
    """Lather without end: patches out of the middle of the drawn suds (assets/gfx/suds.png), laid over one another until nothing repeats. The heap's own light and shade is taken out first."""
    n = 512; px = np.asarray(Image.open(OUT / "suds.png").convert("RGBA")).astype(float); a = px[..., 3] > 250
    from scipy.ndimage import binary_erosion
    r = 34; mid = binary_erosion(a, iterations=r + 2); mid[:int(px.shape[0] * .36)] = False; ys, xs = np.nonzero(mid); flat = px[..., :3] - np.stack([gaussian_filter(px[..., k] * a, 14) / np.maximum(gaussian_filter(a.astype(float), 14), .01) for k in range(3)], -1)
    out = np.zeros((n, n, 3)); yy, xx = np.mgrid[-r:r + 1, -r:r + 1]; d = np.hypot(xx, yy); w0 = np.clip((r - d) / 9, 0, 1)[..., None]
    for _ in range(1500):
        k = rng.integers(len(ys)); q = flat[ys[k] - r:ys[k] + r + 1, xs[k] - r:xs[k] + r + 1]; q = q[:, ::-1] if rng.random() < .5 else q; cy, cx = rng.integers(0, n, 2); iy, ix = (yy + cy) % n, (xx + cx) % n; out[iy, ix] = out[iy, ix] * (1 - w0) + q * w0
    out = np.array([236, 243, 246]) + out * 1.25; Image.fromarray(out.clip(0, 255).astype(np.uint8), "RGB").save(OUT / "foam.png", optimize=True); print("foam", (OUT / "foam.png").stat().st_size // 1024, "KB")

def grit():
    """What the shader takes its unevenness from; repeats. Red: a fine grain; green: bubbles, high in their middles; blue: slow blots; alpha: how near a crack is."""
    n = 512
    def grain(s): return (np.argsort(np.argsort(noise(n, n, s).ravel())).reshape(n, n) / (n * n))
    red = grain(3.2) * .6 + grain(1.2) * .4; red = np.argsort(np.argsort(red.ravel())).reshape(n, n) / (n * n); blue = grain(20); bub = np.zeros((n, n)); y, x = np.mgrid[0:n, 0:n].astype(float)
    for r, count in ((26, 70), (17, 170), (10, 520), (6, 1500)):
        for _ in range(count):
            cx, cy = rng.random(2) * n; q = r * rng.uniform(.7, 1.15); x0, y0 = int(cx - q) - 1, int(cy - q) - 1; m = int(2 * q) + 4; yy, xx = np.mgrid[y0:y0 + m, x0:x0 + m]; dd = np.hypot(xx - cx, yy - cy) / q; v = np.where(dd < 1, .30 + .70 * np.sqrt(np.clip(1 - dd * dd, 0, 1)) * (q / 26) ** .35, 0); ix, iy = xx % n, yy % n; bub[iy, ix] = np.maximum(bub[iy, ix], v)
    pts = rng.random((150, 2)) * n; tiled = np.concatenate([pts + np.array([a, b]) * n for a in (-1, 0, 1) for b in (-1, 0, 1)]); q = np.stack([y + noise(n, n, 7) * 5, x + noise(n, n, 7) * 5], -1).reshape(-1, 2); d, _ = cKDTree(tiled).query(q, k=2); crack = np.clip(1 - (d[:, 1] - d[:, 0]).reshape(n, n) / 7, 0, 1)
    Image.fromarray(np.dstack([red * 255, np.clip(bub, 0, 1) * 255, blue * 255, 20 + crack * 235]).clip(0, 255).astype(np.uint8), "RGBA").save(OUT / "grit.png", optimize=True); print("grit", (OUT / "grit.png").stat().st_size // 1024, "KB")

def logo():
    """The name in porcelain: what has been washed gleams, the rest is still under dried mud."""
    w, h = 1500, 960; im = Image.new("L", (w, h), 0)
    for ch, cx, cy, turn, size in (("때", 330, 250, 4, 420), ("빼", 745, 242, -3, 420), ("고", 1130, 255, 3, 420), ("광", 330, 650, -3, 420), ("내", 735, 656, 3, 420), ("고", 1130, 648, -4, 420)):
        font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), size); q = Image.new("L", (900, 900), 0); b = font.getbbox(ch); ImageDraw.Draw(q).text(((900 - b[0] - b[2]) / 2, (900 - b[1] - b[3]) / 2), ch, 255, font); q = q.rotate(turn, Image.BICUBIC); im.paste(255, (cx - 450, cy - 450), q)
    soft = gaussian_filter(np.asarray(im).astype(float) / 255, 3.5); inside = soft > .46; d = distance_transform_edt(inside); rim = gaussian_filter((gaussian_filter(inside.astype(float), 9) > .10).astype(float), 1.4); y, x = np.mgrid[0:h, 0:w].astype(float); high = gaussian_filter(dome(d, 24), 2.2) + gaussian_filter(rng.standard_normal((h, w)), 11) * 3; diff, spec = light(high, 1.05)
    glaze = np.array([255, 255, 248.]) * (.74 + .32 * diff)[..., None]; blue = np.exp(-((d - 10 - noise(h, w, 16) * 1.0) / 2.6) ** 2)[..., None]; glaze = glaze * (1 - blue * .9) + np.array([31, 78, 140.]) * (.75 + .3 * diff)[..., None] * blue * .9; glaze += (np.clip(spec - .93, 0, 1) / .07)[..., None] ** 2 * 120 + (np.clip(1 - np.abs(((x + y * .45) % 520) - 200) / 46, 0, 1) * np.clip((d - 20) / 6, 0, 1))[..., None] * 26
    # The border runs between the two rows, askew: the upper one is still dirty, the lower one shines.
    edge = y - (405 - (x - 750) * .06 + 22 * np.sin(x / 75) + noise(h, w, 9) * 7); mud = np.clip(-edge / 7, 0, 1); lump = gaussian_filter(rng.standard_normal((h, w)), 7) * 30 + gaussian_filter(rng.standard_normal((h, w)), 2.2) * 5; md, _ = light(high * .5 + lump * 1.5 + mud * 14, 1.0); dirt = np.array([134, 92, 56.]) * (.42 + .75 * md)[..., None] * (1 + noise(h, w, 28) * .06)[..., None]; dry = np.clip(noise(h, w, 34) * .5 - .1, 0, 1)[..., None]; dirt = dirt * (1 - dry * .4) + np.array([182, 142, 98.]) * (.5 + .6 * md)[..., None] * dry * .4
    rgb = glaze * (1 - mud[..., None]) + dirt * mud[..., None]; band = np.exp(-((edge - 34) / 30) ** 2) * inside; suds = np.zeros((h, w))
    for _ in range(420):
        cx = rng.uniform(60, w - 60); cy = 405 - (cx - 750) * .06 + 22 * np.sin(cx / 75) + 16 + rng.normal(0, 15); q = rng.uniform(6, 19); x0, y0 = int(cx - q), int(cy - q); m = int(2 * q) + 2
        if x0 < 0 or y0 < 0 or x0 + m >= w or y0 + m >= h or rim[int(cy), int(cx)] < .5: continue
        yy, xx = np.mgrid[y0:y0 + m, x0:x0 + m]; dd = np.hypot(xx - cx, yy - cy) / q; z = np.sqrt(np.clip(1 - dd * dd, 0, 1)); shade = 214 + 40 * np.clip(-(xx - cx) / q * .5 - (yy - cy) / q * .6 + z * .5, -1, 1); a = np.clip((1 - dd) * q * .6, 0, 1)[..., None]; rgb[y0:y0 + m, x0:x0 + m] = rgb[y0:y0 + m, x0:x0 + m] * (1 - a) + np.dstack([shade, shade + 3, shade + 5]) * a; suds[y0:y0 + m, x0:x0 + m] = np.maximum(suds[y0:y0 + m, x0:x0 + m], a[..., 0])
    cover = np.maximum(np.clip(d - .5, 0, 1), suds); out = np.zeros((h, w, 3)) + np.array([20, 52, 74.]); out = out * (1 - cover[..., None]) + rgb * cover[..., None]; al = np.maximum(rim, suds); im = Image.fromarray(np.dstack([out.clip(0, 255), al.clip(0, 1) * 255]).astype(np.uint8), "RGBA"); im = im.crop(im.getbbox()); im.thumbnail((1150, 760), Image.LANCZOS); im.save(OUT / "logo.png", optimize=True); print("logo", im.size, (OUT / "logo.png").stat().st_size // 1024, "KB")

if __name__ == "__main__":
    only = sys.argv[1:]
    for f in (plates, wall, grit, logo, foam):
        if not only or f.__name__ in only: f()
