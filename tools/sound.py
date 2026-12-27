"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: a rough mitt on a wet back, squeaking glaze, crusts that crack, a bucket of water, and an old radio that plays a trot through the steam (accordion, bass, brushes, a vibrato organ) are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def smack(hard=1.0, deep=1.0):
    """Something flat dropped on wood: the crack, the air under it, the wood."""
    s = .24; return mix((0, high(noise(.02), 2600) * decay(.02, 190, .0002), 1.1 * hard), (0, band(noise(.07), 700, 3600) * decay(.07, 60, .0004), .9), (.001, boom(210 * deep, 84 * deep, s, 24), .9), (.004, bar(330 * deep, .12, 34), .35))
def wood(f=900, s=.12, k=38, hollow=.5): x = t(s); return mix((0, np.sin(2 * np.pi * f * x) * np.exp(-k * x) + hollow * np.sin(2 * np.pi * f * 1.47 * x) * np.exp(-k * 1.6 * x) + .3 * np.sin(2 * np.pi * f * 2.9 * x) * np.exp(-k * 3 * x), 1), (0, band(noise(.012), 1500, 7000) * decay(.012, 260, .0002), .6))
def coin(f=1.0, s=.34): x = t(s); return (np.sin(2 * np.pi * 2480 * f * x) * np.exp(-13 * x) + .6 * np.sin(2 * np.pi * 3710 * f * x) * np.exp(-17 * x) + .4 * np.sin(2 * np.pi * 5920 * f * x) * np.exp(-26 * x)) * np.minimum(1, x / .0006)
def whoosh(s, lo, hi): x = np.linspace(0, 1, int(R * s)); return (band(noise(s), lo, hi)) * np.sin(np.pi * x) ** 1.6
def voice(freq, s, form, breath=.08):
    """A throat: a buzzing tone through formants that move. `freq`, `form`: values over the length."""
    n = int(R * s); at = np.linspace(0, 1, n); f = np.interp(at, np.linspace(0, 1, len(freq)), freq); p = 2 * np.pi * np.cumsum(f) / R; y = sum(np.sin(h * p) / h ** .75 for h in range(1, 16)); y += noise(s)[:n] * breath * 4; out = np.zeros(n)
    for w, up in ((1, 1), (.6, 2.1)):
        for i, u in enumerate(form): out += band(y, u * up * .82, u * up * 1.2) * np.clip(1 - abs(at * (len(form) - 1) - i), 0, 1) * w
    return out * np.minimum(1, at / .08) * np.minimum(1, (1 - at) / .25)
def glide(f0, f1, s, shape=1.0): x = np.linspace(0, 1, int(R * s)); f = f0 * (f1 / f0) ** (x ** shape); return np.sin(2 * np.pi * np.cumsum(f) / R)
def swell(s, up=.1, down=.3): x = np.linspace(0, 1, int(R * s)); return np.minimum(1, x / up) * np.minimum(1, (1 - x) / down)
def clap(g=1.0): return mix(*[(d, band(noise(.05), 900, 5200) * decay(.05, 80, .0004), a * g) for d, a in ((0, .5), (.011, .6), (.021, 1.0))])
def whistle(n, s): x = t(s); v = .16 * np.minimum(1, np.maximum(0, x - .12) / .2) * np.sin(2 * np.pi * 5.6 * x); f = hz(n) * 2 ** ((v - .5 * np.exp(-x * 40)) / 12); p = 2 * np.pi * np.cumsum(f) / R; return (np.sin(p) + .06 * np.sin(2 * p) + band(noise(s), 1500, 6000) * .05) * np.minimum(1, x / .03) * np.minimum(1, (s - x) / .06).clip(0, 1)

def jingle(s=.16, k=26): x = t(s); return sum(a * np.sin(2 * np.pi * f * x + f) for f, a in ((4120, 1), (5230, .8), (6480, .7), (7710, .5), (9150, .4))) * np.exp(-k * x) * np.minimum(1, x / .001) * (.8 + .2 * np.sin(2 * np.pi * 31 * x))
def crowd(s, count, lo=180, hi=420, form=(700, 1200, 900)): """Many people calling out at once."""; return mix(*[(rng.random() * .07, voice([f * .9, f * 1.25, f * 1.05], s - .08, [v * rng.uniform(.88, 1.12) for v in form], .07), rng.uniform(.5, 1)) for f in rng.uniform(lo, hi, count)])

def tone(n, s, kind="box", soft=1.0):
    """accordion ("box"): two reeds a little apart, bellows; clarinet ("clar"): odd partials, breath."""
    x = t(s); f = hz(n); env = np.minimum(1, x / (.035 if kind == "box" else .03)) * np.minimum(1, (s - x) / .05).clip(0, 1)
    if kind == "box": y = sum(np.sin(2 * np.pi * f * d * h * x + h) / h ** 1.05 for d in (.9972, 1.0031) for h in range(1, 12)); y = low(y, 3400) * (1 + .05 * np.sin(2 * np.pi * 5.6 * x)); return y * env * .5 * soft
    v = .22 * np.minimum(1, np.maximum(0, x - .18) / .25) * np.sin(2 * np.pi * 5.1 * x); p = 2 * np.pi * np.cumsum(f * 2 ** (v / 12)) / R; return (sum(a * np.sin(h * p) for h, a in ((1, 1), (2, .06), (3, .42), (5, .2), (7, .09), (9, .04))) + band(noise(s), 1500, 5000) * .03) * env * soft
def bass(n, s=.5): return low(pluck(hz(n), s, .22, .994), 900) * np.exp(-3.2 * t(s)) + boom(hz(n) * 1.5, hz(n), s, 7) * .55
def brush(s=.16, k=17, g=1.0): return band(noise(s), 2200, 9500) * decay(s, k, .012) * g
def ring(freqs, s, k): x = t(s); return sum(a * np.sin(2 * np.pi * f * x + a * 3) * np.exp(-d * k * x) for f, a, d in freqs) * np.minimum(1, x / .0005)
def stone(f=1.0):
    """Two polished stones on a wooden board: a hard bright click, the board answers."""
    return mix((0, ring(((2350 * f, 1, 1), (3610 * f, .7, 1.2), (5480 * f, .5, 1.7), (7900 * f, .25, 2.4)), .10, 62), .8), (0, high(noise(.006), 3000), .5), (.001, wood(620 * f, .12, 44, .6), .55))
def crunch(s=.22, g=1.0, lo=700, hi=5200): return mix((0, grains(s, 90, lo, hi, 9), .8 * g), (0, band(noise(s), 500, 3200) * decay(s, 17, .003), .8 * g), (0, low(noise(s), 420) * decay(s, 22, .002), .7 * g))
def bell(f, s=1.0, hard=.6): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-3.6 * x) + hard * .45 * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-8 * x) + hard * .3 * np.sin(2 * np.pi * f * 5.4 * x) * np.exp(-19 * x)) * np.minimum(1, x / .001) * np.minimum(1, (s - x) / .02).clip(0, 1)
def drop(f=900, s=.12): x = t(s); return np.sin(2 * np.pi * np.cumsum(f * (1 + 1.6 * np.minimum(1, x / .05) ** 2)) / R) * np.exp(-34 * x) * np.minimum(1, x / .002)
def squeak(f0, f1, s, rough=.35):
    """A wet finger on glaze: a note that catches and slips."""
    x = np.linspace(0, 1, int(R * s)); f = f0 * (f1 / f0) ** (x ** .8) * (1 + .012 * np.sin(2 * np.pi * 43 * x * s)); p = 2 * np.pi * np.cumsum(f) / R; y = np.sin(p + .8 * np.sin(p)) + .35 * np.sin(2.01 * p) + .16 * np.sin(3.02 * p); return (y * (1 - rough + rough * np.sign(np.sin(2 * np.pi * 61 * x * s))) + band(rng.standard_normal(len(x)), 2500, 8000) * .06) * np.minimum(1, x / .06) * np.minimum(1, (1 - x) / .18)
def pour(s, hard=1.0): x = np.linspace(0, 1, int(R * s)); y = low(noise(s), 700) * 1.2 + band(noise(s), 700, 6000) * .8 * hard; y *= np.minimum(1, x / .03) * (1 - x) ** 1.5; out = mix((0, y, 1), *[(rng.random() ** 1.5 * s * .85, drop(rng.uniform(500, 1500), .1), rng.uniform(.1, .4)) for _ in range(int(40 * s))]); return out
def echo(x, wet=.4): """The tiled room."""; return room(x, 1.1, wet, 5200)
def closed(x, n): """So that it can go round and round: its end runs into its beginning."""; y = x[:-n].copy(); y[:n] = y[:n] * np.linspace(0, 1, n) + x[-n:] * np.linspace(1, 0, n); return y

S = {}
def rubbing():
    s = 1.2; x = t(s); y = band(noise(s), 900, 5200) * .8 + band(noise(s), 300, 900) * .6; return closed(y * (.75 + .25 * np.sin(2 * np.pi * 10 * x)) + grains(s, 60, 1500, 6000, 9) * .3, int(R * .2))
S["rub"] = lambda: (rubbing(), .55, True)
S["suds"] = lambda: (closed(band(noise(1.2), 2600, 9500) * .5 + mix(*[(rng.random() * 1.1, drop(rng.uniform(1200, 3200), .03), .25) for _ in range(90)], (0, np.zeros(int(R * 1.2)), 0))[:int(R * 1.2)], int(R * .2)), .4, True)
S["squeak0"] = lambda: (echo(squeak(980, 1420, .13), .16), .42)
S["squeak1"] = lambda: (echo(squeak(1180, 1640, .11), .16), .42)
S["squeak2"] = lambda: (echo(squeak(1420, 1010, .14), .16), .42)
S["crack"] = lambda: (mix((0, high(noise(.02), 2200) * decay(.02, 240, .0002), 1), (.004, crunch(.16, 1, 700, 4200), .8), (0, wood(560, .08, 50), .5)), .6)
S["fall"] = lambda: (echo(mix((0, high(noise(.02), 1800) * decay(.02, 200, .0002), .9), (0, boom(230, 90, .16, 20), .9), (.01, crunch(.24, 1, 400, 3600), .9), *[(.05 + rng.random() * .14, stone(rng.uniform(.8, 1.4)), .28) for _ in range(5)]), .14), .75)
S["splash"] = lambda: (echo(mix((0, whoosh(.25, 200, 1600), .7), (.13, pour(.95), 1.1), (.13, boom(150, 55, .3, 12), .8)), .26), .85)
S["perfect"] = lambda: (echo(mix((0, squeak(900, 1900, .20, .25), .7), (.20, bell(hz(84), 1.0, .5), .5), (.26, bell(hz(88), 1.0, .5), .45), (.32, bell(hz(91), 1.1, .5), .45), (.40, bell(hz(96), 1.2, .4), .40)), .35), .72)
S["good"] = lambda: (echo(mix((0, squeak(1000, 1500, .14, .3), .5), (.12, bell(hz(81), .8, .5), .45), (.2, bell(hz(84), .8, .5), .4)), .3), .6)
S["fair"] = lambda: (echo(mix((0, bell(hz(76), .5, .5), .45), (.05, wood(520, .09, 46), .4)), .3), .5)
S["bad"] = lambda: (echo(mix((0, voice([210, 180, 130], .4, [520, 440, 330], .12), .8), (.05, wood(240, .14, 26, .9), .7)), .25), .6)
S["flea"] = lambda: (mix((0, glide(1400, 2600, .06) * swell(.06, .1, .4), .6), (.03, smack(.5, 1.6), .6)), .5)
S["giggle"] = lambda: (echo(mix(*[(k * .095, voice([430 + 30 * (k % 2), 560, 400], .085, [900, 1700, 1100], .12), .8) for k in range(6)]), .25), .6)
S["coin"] = lambda: (mix((0, coin(1.0, .26), .7), (.045, coin(1.26, .26), .6)), .5)
S["seat"] = lambda: (echo(mix((0, stone(.6), .5), (0, boom(170, 80, .14, 22), .7), (.03, pour(.3, .5), .3)), .22), .5)
S["quack"] = lambda: (mix((0, voice([620, 520], .09, [1100, 900], .3), .9), (.1, voice([600, 480], .1, [1100, 850], .3), .7)), .4)
S["great"] = lambda: (echo(mix((0, whoosh(.5, 300, 5000), .7), *[(k * .07, tone(n, .3 if k < 4 else .8, "box"), .3) for k, n in enumerate((67, 71, 74, 79, 83))], (.28, boom(120, 50, .5, 8), .9), (.28, crowd(.6, 8), .5)), .3), .85)
S["full"] = lambda: (echo(mix(*[(k * .06, bell(hz(n), .6, .5), .4) for k, n in enumerate((79, 83, 86, 91))]), .3), .55)
S["chilly"] = lambda: (echo(mix((0, whistle(81, .5), .3), (.05, band(noise(.6), 1500, 5000) * swell(.6, .3, .5), .3), *[(.1 + k * .05, wood(1500, .03, 120), .3) for k in range(6)]), .3), .5)
S["won"] = lambda: (echo(mix(*[(a, tone(n, d, "box"), .30) for a, n, d in ((0, 67, .13), (.15, 67, .13), (.30, 71, .13), (.45, 74, .28), (.75, 71, .13), (.90, 79, .8))], (0, bass(43, .4), .8), (.45, bass(50, .4), .8), (.9, bass(43, .8), .8), (.9, crowd(.7, 9), .4), *[(.9 + k * .08, bell(hz(n), .8, .4), .2) for k, n in enumerate((91, 95, 98))]), .3), .8)
S["lost"] = lambda: (echo(mix((0, pour(1.4, .4), .7), *[(.3 + a, tone(n, d, "clar"), .4) for a, n, d in ((0, 67, .25), (.3, 64, .25), (.6, 62, .25), (.9, 57, .9))], (1.6, wood(400, .1, 40), .3)), .35), .75)
S["over"] = lambda: (echo(mix(*[(a, bell(hz(n), 1.0, .5), .4) for a, n in ((0, 74), (.18, 79), (.36, 83), (.54, 86))], (.54, bass(43, .9), .7)), .35), .7)
S["learn"] = lambda: (echo(mix((0, wood(480, .1, 40), .5), (.03, bell(hz(83), .7, .5), .45), (.12, bell(hz(90), .9, .5), .4)), .3), .62)
S["wrong"] = lambda: (mix((0, wood(240, .14, 26, .9), .9), (.1, wood(200, .16, 24, .9), .8)), .55)
S["button"] = lambda: (mix((0, stone(1.5), .5), (0, low(noise(.05), 1100) * decay(.05, 70, .001), .6)), .45)
S["pop"] = lambda: (mix((0, glide(280, 980, .09, .7) * swell(.09, .08, .4), .9), (.05, drop(1200, .06), .3)), .5)
S["whoosh"] = lambda: (whoosh(.4, 260, 2400), .7)

def radio(slow):
    """An old radio in the steam. At work: a trot in A minor, two beats, the accordion leading and answering itself. In the changing room: the same tune, slow, on a vibrato organ, with drops falling into the tub."""
    global rng; rng = np.random.default_rng(4 if slow else 9); beat = 60 / (76 if slow else 138); per = 4; bars = 16; total = int(R * beat * per * bars); out = np.zeros(total + R * 4)
    def at(bar_, b, x, g): i = max(0, int(((bar_ * per + b) * beat + rng.normal(0, .003)) * R)); out[i:i + len(x)] += x[:len(out) - i] * g * rng.uniform(.93, 1.06)
    Am = (45, 40, (60, 64, 69)); Dm = (38, 45, (62, 65, 69)); E = (40, 47, (59, 64, 68)); F = (41, 48, (60, 65, 69)); G = (43, 38, (59, 62, 67)); C = (36, 43, (60, 64, 67)); chords = [Am, Am, Dm, E, Am, F, E, Am, C, G, Am, E, Dm, Am, E, Am]
    T = [[(0, 69, 1.4), (1.5, 72, .5), (2, 76, 1.8)], [(0, 74, .5), (.5, 76, .5), (1, 74, .5), (1.5, 72, .5), (2, 69, 1.8)], [(0, 74, 1.4), (1.5, 77, .5), (2, 81, 1.4), (3.5, 77, .5)], [(0, 76, 1), (1, 80, 1), (2, 83, 1.8)], [(0, 81, 1.4), (1.5, 79, .5), (2, 76, 1.4), (3.5, 74, .5)], [(0, 72, .5), (.5, 74, .5), (1, 76, 1), (2, 77, 1.8)], [(0, 76, .5), (.5, 74, .5), (1, 72, .5), (1.5, 71, .5), (2, 68, 1), (3, 71, 1)], [(0, 69, 2.6)],
         [(0, 79, 1.4), (1.5, 76, .5), (2, 72, 1), (3, 76, 1)], [(0, 74, 1.4), (1.5, 71, .5), (2, 67, 1.8)], [(0, 69, .5), (.5, 72, .5), (1, 76, .5), (1.5, 81, .5), (2, 84, 1.8)], [(0, 83, 1), (1, 80, .5), (1.5, 76, .5), (2, 80, 1.8)], [(0, 81, 1), (1, 77, .5), (1.5, 74, .5), (2, 77, 1.8)], [(0, 76, 1), (1, 72, .5), (1.5, 69, .5), (2, 72, 1.8)], [(0, 71, .5), (.5, 72, .5), (1, 74, .5), (1.5, 76, .5), (2, 77, .5), (2.5, 76, .5), (3, 74, .5), (3.5, 71, .5)], [(0, 69, 2.6)]]
    for b in range(bars):
        one, five, ch = chords[b]
        if slow:
            at(b, 0, bass(one, 1.4), .34); at(b, 2, bass(five, 1.2), .24); [at(b, q, mix(*[(0, tone(n, .30, "box"), .30) for n in ch]), .055) for q in (1, 3)]
            for q, n, d in T[b]: at(b, q, tone(n, beat * d * .96, "clar") * (1 + .16 * np.sin(2 * np.pi * 5.8 * t(beat * d * .96))), .105)
            for _ in range(3): at(b, rng.random() * 4, drop(rng.uniform(600, 1500), .12), .05)
        else:
            [at(b, q, bass(n, .36), .60) for q, n in ((0, one), (2, five))]; [at(b, q, mix(*[(0, tone(n, .13, "box"), .33) for n in ch]), .21) for q in (1, 3)]; [at(b, q, brush(.09, 36), .24) for q in (1, 3)]; [at(b, k * .5, brush(.04, 70), .08) for k in range(8)]; at(b, 0, boom(120, 54, .15, 20), .36); at(b, 2, boom(120, 54, .15, 20), .30)
            lead = b // 8
            for q, n, d in T[b]: at(b, q, tone(n, beat * d * .9, "box"), .15 if lead == 0 else .06); at(b, q, tone(n, beat * d * .9, "clar"), .05 if lead == 0 else .15); (lead == 1) and at(b, q, bell(hz(n + 12), .3, .4), .05)
            if b % 4 == 3: [at(b, 3 + k * .25, wood(700 + 150 * k, .05, 60), .12) for k in range(4)]
            if b % 8 == 7: [at(b, q, clap(), .20) for q in (2.5, 3, 3.5)]
    # (Through a small loudspeaker, and then through the room.)
    out = band(out, 110 if slow else 90, 5600) + low(out, 180) * .5; ir = low(noise(1.0) * np.exp(-5.5 * t(1.0)), 4200); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * (.42 if slow else .16); loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
S["room"] = lambda: (radio(True), .6, True, 3)
S["play"] = lambda: (radio(False), .6, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
