"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder>
What a touch did is read back from the app's own save, cell by cell, so a touch that only looks right does not pass.
"""
import base64, re, subprocess, sys, time
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
PKG = "com.jeiel85.ppodeuk.debug"; SIDE = 48
OUT.mkdir(parents=True, exist_ok=True)
# The things and how many cells each has, from the same list the game is built from.
THINGS = [(name, bin(int(mask, 16)).count("1")) for name, mask in re.findall(r'Picture\("([^"]+)", 0x[0-9A-Fa-f]+, "([0-9a-f]+)"\)', Path("app/src/main/java/com/jeiel85/ppodeuk/core/Things.kt").read_text("utf-8"))]
assert len(THINGS) == 20 and all(cells > 200 for _, cells in THINGS), THINGS

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true")
def screen(tries=3):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait, and the screen is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m or not tries: return xml
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1)
    return screen(tries - 1)
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(.7)
def check(ok, what, seconds=6):
    """ok may be a function: it is then asked again for a few seconds. The game writes its save a moment after the screen shows the change,
    and on a slow emulator that moment can outlast the pause after a tap."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.5); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        # What the screen reader's tree held at that moment, for whoever reads the log.
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", re.findall(r'(?:text|content-desc)="([^"]+)"', xml)[:40], "| saved:", state(), flush=True)
        raise SystemExit(what)
def wait(f, seconds=4):
    """What f gives, asked again for a few seconds while it gives nothing: the save and the screen reader's tree both lag a little behind a touch."""
    end = time.time() + seconds; v = f()
    while not v and time.time() < end: time.sleep(.5); v = f()
    return v
adb("install", "-r", DEBUG)
sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
def settle(limit=90):
    """For a minute or so after the emulator says it is up it is still busy starting its own apps, and a touch or a save can then come seconds late.
    The game is started once the processors are mostly idle; after `limit` seconds it is started anyway. How idle they were is said either way."""
    def idle():
        try: a = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]; time.sleep(2); b = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]
        except (ValueError, subprocess.CalledProcessError): return None
        d = [y - x for x, y in zip(a, b)]; return d[3] / max(1, sum(d))
    began = time.time(); share = idle()
    while share is not None and share < .6 and time.time() - began < limit: time.sleep(3); share = idle()
    print("how busy the emulator is could not be read" if share is None else f"the emulator was {share:.0%} idle after {time.time() - began:.0f} s", flush=True)
def find(words, xml=None):
    """The middle of the thing on the screen that says exactly these words, or None."""
    m = re.search(rf'(?:text|content-desc)="{re.escape(words)}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml or screen())
    return ((int(m[1]) + int(m[3])) / 2, (int(m[2]) + int(m[4])) / 2) if m else None
def chosen(tool, xml=None):
    """Whether this tool is the one in hand, as a screen reader is told."""
    m = re.search(rf'content-desc="{tool}"[^>]*?checked="(true|false)"[^>]*?selected="(true|false)"', xml or screen())
    return bool(m) and "true" in m.groups()
def picture(xml=None):
    """The thing being cleaned as the screen tells it: its words ("찻잔, 12% 닦음") and where its picture is."""
    m = re.search(r'content-desc="([^",]+, \d+% 닦음)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml or screen())
    return {"says": m[1], "box": tuple(int(m[k]) for k in (2, 3, 4, 5))} if m else None
def state():
    """What the game last wrote down: which thing, and for each of its cells whether dust, stain or wet is left on it. Nothing of the cells before the first touch."""
    s = save(); t = re.search(r'name="thing" value="(\d+)"', s); m = re.search(r'name="log">([^<]+)<', s); number = int(t[1]) if t else 1
    if not m or m[1].count(";") != 2: return {"thing": number, "left": None}
    _, of, b = m[1].split(";"); raw = base64.b64decode(b); cells = [raw[i:i + 3] for i in range(0, len(raw), 3)]
    return {"thing": number, "of": int(of), "cells": len(cells), "left": sum(1 for c in cells if any(c)), "dust": sum(1 for c in cells if c[0]), "grime": sum(1 for c in cells if c[1]), "wet": sum(1 for c in cells if c[2])}
def percent(s): return 100 if s["left"] == 0 else min(99, (s["cells"] - s["left"]) * 100 // s["cells"])
def written(number, dusty=()):
    """A thing as the game would have written it down with everything clean but the cells in `dusty` (counted along the thing, from its top)."""
    raw = bytearray(THINGS[(number - 1) % len(THINGS)][1] * 3)
    for k in dusty: raw[k * 3] = 50
    return f"1;{number};{base64.b64encode(bytes(raw)).decode()}"
def start(thing=None, log=None, fresh=False):
    """Starts the game: as it was left, at a given thing (untouched, or as written in `log`), or `fresh` with nothing written down at all. Gives the screen as it came up."""
    sh(f"am force-stop {PKG}")
    if thing is not None or fresh:
        xml = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map>' + (f'<int name="thing" value="{thing}" />' if thing else "") + (f'<string name="log">{log}</string>' if log else "") + "</map>"
        subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/play.xml'"], input=xml.encode(), check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.ppodeuk.ui.MainActivity"); began = time.time(); xml = screen()
    while not picture(xml):
        if time.time() - began > 40: check(False, "the game came up")
        xml = screen()
    return xml
def strokes(lines, ms=800):
    """The finger drawn down the picture along these lines of cells (counted across it), one after the other, from a cell under its top to a cell over its bottom.
    The strokes go up and down, not across: the picture is as wide as the phone, and a stroke across that begins near the screen's side is the system's way back,
    which closes the game (an emulator took strokes begun 72 px from the side for it). Up and down they can go nearly from edge to edge of the picture,
    which no system gesture begins at: things reach to within a cell of its bottom, and a cloth that only comes near a cell takes very little off it.
    (A stroke is slow: the cloth takes a little off with every place the finger is told to be at, and a slow emulator tells of fewer places on a quick stroke.)"""
    p = wait(picture, 12)
    if not p: check(False, "the picture is on the screen for the cloth to be drawn over it")
    x0, y0, x1, y1 = p["box"]; side = x1 - x0
    y0 = max(y0, 150)  # on its side the picture reaches up to the status bar: a stroke begun there pulls the system's shade down
    sh("; ".join(f"input swipe {int(x0 + c / SIDE * side)} {y0 + 24} {int(x0 + c / SIDE * side)} {y1 - 24} {ms}" for c in lines)); time.sleep(1)
def wipe(until, times=3):
    """Lines three cells apart over the whole picture, then again between those lines, until what was written down is as asked. Gives how many times it took, or nothing."""
    for n in range(1, times + 1):
        strokes([(1.5 if n % 2 else 0) + 3 * k for k in range(1, 16)])
        if wait(lambda: (lambda s: s["left"] is not None and until(s))(state()), 5): return n
    return None

settle(); xml = start(fresh=True); shot("1-first"); p = picture(xml)
check(p["says"] == "찻잔, 0% 닦음" and 'text="찻잔"' in xml and 'text="0%"' in xml, f"the first thing is a dusty teacup: {p['says']}")
x0, y0, x1, y1 = p["box"]; check(abs((x1 - x0) - (y1 - y0)) <= 2 and x1 - x0 >= 900, f"its picture is a square as wide as the phone: {p['box']}")
check('text="문질러서 닦아요"' in xml and chosen("천", xml) and not find("분무기", xml), "it says how, the cloth is in hand, and there is no spray for a thing without stains")
strokes([24]); s = wait(lambda: (lambda s: s if s["left"] is not None else None)(state()), 8)
if not s: print("a second stroke: the first was lost while the game was still warming up", flush=True); strokes([24]); s = wait(lambda: (lambda s: s if s["left"] is not None else None)(state()), 8)
check(s and s["of"] == 1 and s["cells"] == THINGS[0][1], f"a stroke was written down for the cup, cell by cell: {s}")
check(0 < s["cells"] - s["left"] < s["cells"] and s["grime"] == 0 and s["wet"] == 0, "it cleaned a band of it and nothing else")
check(lambda: picture()["says"] == f"찻잔, {percent(s)}% 닦음", f"and the screen tells that much: {percent(s)}%"); shot("2-stroke")
check(picture(start())["says"] == f"찻잔, {percent(s)}% 닦음", "closed and opened again, the cup is as it was left")
n = wipe(lambda s: s["left"] == 0, 8); check(n, "lines of the cloth cleaned the whole cup"); print("times over the cup:", n)
xml = screen(); check(picture(xml)["says"] == "찻잔, 100% 닦음" and 'text="다 닦음"' in xml and find("다음", xml) and not find("천", xml), "a clean thing says so and offers only the next one"); time.sleep(1); shot("3-clean")
strokes([20]); check(state()["left"] == 0, "a stroke over a clean thing changes nothing")
tap(find("다음")); check(lambda: state()["thing"] == 2 and state()["left"] is None, "the next thing came, untouched", 8)
xml = screen(); check(picture(xml)["says"] == "장화, 0% 닦음" and 'text="문질러서 닦아요"' not in xml and chosen("천", xml), "it is a dusty boot, and how to clean is no longer said")

# The helping hand.
got = []
for _ in range(3):
    before = state()["left"] or THINGS[1][1]; tap(find("한 군데 닦아 주기")); s = wait(lambda: (lambda s: s if s["left"] is not None and s["left"] < before else None)(state()), 8)
    check(s, "the helping hand cleaned a place"); got.append(before - s["left"])
print("cells the helping hand cleaned:", got); check(picture()["says"] == f"장화, {percent(s)}% 닦음", "and the screen tells it")
# The last specks: a boot with four dusty cells left is told as almost clean, the place is ringed, and the hand finishes it.
xml = start(2, written(2, range(4))); check(picture(xml)["says"] == "장화, 99% 닦음", "four dusty cells left are not yet a hundred"); time.sleep(1); shot("4-last")
for _ in range(3):
    if state()["left"] == 0: break
    tap(find("한 군데 닦아 주기")); time.sleep(.5)
check(lambda: state()["left"] == 0 and find("다음"), "the helping hand finished the boot")
tap(find("다음")); check(lambda: state()["thing"] == 3, "the third thing came", 8)

# Stains: the cloth alone does not take them.
xml = screen(); check(picture(xml)["says"] == "주전자, 0% 닦음" and find("분무기", xml) and 'text="얼룩은 분무기로 적신 뒤에 닦아요"' in xml, "the kettle has stains: a spray is there, and it is said what for")
n = wipe(lambda s: s["dust"] == 0, 8); s = state(); check(n and s["grime"] > 0 and s["left"] == s["grime"], f"the cloth took the dust and left the stains: {s}"); shot("5-stains")
tap(find("분무기")); check(lambda: chosen("분무기") and not chosen("천"), "the spray is in hand")
strokes([3 + 6 * k for k in range(8)]); s = wait(lambda: (lambda s: s if s["wet"] else None)(state()), 8)
check(s and s["wet"] == s["cells"] == s["left"] and s["grime"] > 0, f"the spray wetted all of the kettle and took nothing off: {s}"); shot("6-wet")
# (Only now is the shelf looked at: coming back from it the screen is made anew, and would hide a hand that did not notice the change of tools.)
tap(find("닦은 물건 보기")); check(lambda: 'text="닦은 물건 2개"' in screen(), "the shelf holds the two cleaned things"); tap(find("뒤로")); check(lambda: chosen("분무기"), "and the spray is still in hand after a look at the shelf")
tap(find("천")); check(lambda: chosen("천"), "the cloth is taken"); tap(find("분무기")); check(lambda: chosen("분무기"), "and put down for the spray again")
tap(find("천")); check(lambda: chosen("천"), "the cloth is in hand again")
n = wipe(lambda s: s["left"] == 0, 10); check(n, "the cloth took the wet stains off and wiped the kettle dry"); print("times over the wet kettle:", n); time.sleep(1); shot("7-kettle")
tap(find("다음")); check(lambda: state()["thing"] == 4, "the fourth thing came", 8)

# The shelf, and the sound.
tap(find("닦은 물건 보기")); xml = screen()
check('text="닦은 물건 3개"' in xml and all(f'text="{t}"' in xml for t in ("찻잔", "장화", "주전자")) and 'text="화분"' not in xml, "the shelf holds the three cleaned things and not the one in hand"); shot("8-shelf")
sh("input keyevent 4"); check(lambda: picture() and picture()["says"] == "화분, 0% 닦음", "back leads to the thing in hand")
tap(find("닦은 물건 보기")); tap(find("뒤로")); check(lambda: picture() is not None, "and so does the arrow")
tap(find("소리 끄기")); check(lambda: find("소리 켜기") and 'name="sound" value="false"' in save(), "the sound can be turned off, and that is kept")
tap(find("소리 켜기")); check(lambda: find("소리 끄기") and 'name="sound" value="true"' in save(), "and on again")

# Other shapes of screen: on its side, a short window, a narrow one, and large letters. The picture stays a whole square, the tools stay in reach, a stroke still cleans.
def fits(what, width, height):
    xml = start(3); p = picture(xml); x0, y0, x1, y1 = p["box"]
    check(0 <= x0 < x1 <= width and 0 <= y0 < y1 <= height and abs((x1 - x0) - (y1 - y0)) <= 2 and x1 - x0 >= 300, f"{what}: the picture is a whole square on the screen: {p['box']}")
    check(all(find(w, xml) for w in ("천", "분무기", "한 군데 닦아 주기", "닦은 물건 보기")) and 'text="주전자"' in xml, f"{what}: the name and the tools are there")
    strokes([24]); check(lambda: (state()["left"] or 9999) < THINGS[2][1], f"{what}: a stroke cleans", 8); shot(f"size-{what}")
for size in ("2400x1080", "1080x1300", "720x1600"):
    sh(f"wm size {size}"); time.sleep(3); fits(size, *map(int, size.split("x")))
sh("wm size reset"); time.sleep(3)
sh("settings put system font_scale 1.3"); time.sleep(2); fits("large-letters", 1080, 2400); sh("settings put system font_scale 1.0"); time.sleep(2)

start(3)
print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 45 --pct-motion 45 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
sh("cmd statusbar collapse"); sh("input keyevent 4")  # the monkey sometimes leaves the shade of the system, or a dialog opened from it, over the game
# Other apps on the emulator crash too, so keep every trace but judge only by this game's.
crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
check(f"Process: {PKG}" not in crashes and f">>> {PKG} <<<" not in crashes, "the game never crashed"); print(adb("logcat", "-d", "-s", "Ppodeuk:W")[-300:])
s = state(); check(s["thing"] >= 3 and (s["left"] is None or 0 <= s["left"] <= s["cells"] == THINGS[(s["of"] - 1) % len(THINGS)][1]), f"and what it wrote down is still a thing: {s}")
sh("input keyevent 3"); time.sleep(1)  # home first: what the monkey left open is not in the way of the next start
adb("install", "-r", RELEASE); sh("am start -n com.jeiel85.ppodeuk/.ui.MainActivity")
check(lambda: "com.jeiel85.ppodeuk/" in sh("dumpsys activity activities | grep topResumed || true"), "the shrunk release build runs", 30); time.sleep(6); shot("9-release")
check(lambda: picture() is not None, "and shows a thing to clean", 20)
