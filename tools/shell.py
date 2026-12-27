"""What is around a game, tried by touch on a 1080x2400 phone emulator: the studio's mark, the title and its pages, the pause, a game left and gone on with, the record and wiping it,
the shop, the ads (Google's test ads) and the release build. Used by tools/play.py, which says what is this game's own (see Game).

The debug build says to the log which screen is up ("screen logo -", "screen title -", "screen title settings", "screen play -"), what the ads do ("ads ready", "ads banner loaded", "ads between shown", ...),
what the shop knows ("shop closed NoPlay"), and that a stopped game goes on after its counting ("go").
It is opened without ads with --ez ads false, and with a full-screen ad due after the very first game with --ez eager true. Whether a test ad comes is up to the emulator's network, so both answers are taken.
"""
import queue, re, subprocess, threading, time
from dataclasses import dataclass, field
from pathlib import Path
from typing import Callable

@dataclass
class Game:
    tag: str                       # the last part of its package, and its tag in the log
    name: str                      # as the title says it to a screen reader
    out: Path
    debug: str
    release: str
    how: list                      # words that are on the how-to-play page
    rules: str                     # words the rules in the pause panel begin with
    begin: Callable                # makes something happen in a game just started, so that it can be gone on with
    finish: Callable               # plays on until the game is over (its end panel is then up)
    first: str = "게임 시작"
    resume: str = "이어 하기"
    new: str = "새로 하기"
    pages: tuple = ("놀이 방법", "설정", "만든 이들")
    more: tuple = ()               # further parts of the title that have words of their own
    close: str = "돌아가기"        # what closes a page
    again: str = "다시 하기"       # on the end panel
    go_on: str = "계속하기"
    counts: bool = True            # whether a stopped game counts before it goes on
    own: str = ""                  # more to open the debug build with (the position a new game begins with, say)
    renews: bool = True            # whether a new game can be had while there is one to go on with. Without it what was played is progress: the title offers `first` until something was done and `resume` from then on, an end leads on to the next piece, and only wiping the record begins anew
    playing: Callable = lambda xml: True   # whether this screen, as it is told to a screen reader, is a game being played
    released: Callable = None      # tries the release build once a game was started there

G = None; log = None; PKG = ""; W, HIGH = 1080, 2400
CLOSED = ("이 기기에서는 Play 결제를 쓸 수 없어요.", "아직 판매를 시작하지 않았어요.", "Play 스토어에 닿지 못했어요.")

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (G.out / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""
def flag(name): m = re.search(rf'name="{name}" value="(true|false)"', save()); return None if m is None else m[1] == "true"
def screen(tries=4):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait. A screen that could not be read is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m and tries: x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1); return screen(tries - 1)
    if "<node" not in xml and tries: time.sleep(.4); return screen(tries - 1)
    return xml
def tap(p, rest=.7): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(rest)
def nodes(xml):
    """Everything on the screen that has words to it, as (its words, its box)."""
    out = []
    for n in re.findall(r"<node [^>]*>", xml):
        words = re.search(r'content-desc="([^"]+)"', n) or re.search(r'text="([^"]+)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if words and b: out.append((re.sub(r"&#10;|&amp;", " ", words[1]), tuple(int(v) for v in b.groups())))
    return out
def find(words, xml=None, starts=False):
    """The middle of what has these words, or None."""
    b = next((b for w, b in nodes(xml or screen()) if (w.startswith(words) if starts else w == words)), None)
    return b and ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
def named(words, xml=None, starts=False): return find(words, xml, starts) is not None
def shown(words, xml=None): return any(words in w for w, b in nodes(xml or screen()))
def wait(f, seconds=4):
    """What f gives, asked again for a few seconds while it gives nothing: the save and the screen reader's tree both lag a little behind a touch."""
    end = time.time() + seconds; v = f()
    while not v and time.time() < end: time.sleep(.5); v = f()
    return v
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds."""
    if callable(ok): ok = wait(ok, seconds)
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (G.out / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", nodes(xml)[:30], "| on its side:", lying(), "| the log's last words:", log.all[-25:] if log else None, flush=True); raise SystemExit(what)

class Log:
    """What the debug build says, in the order it said it."""
    def __init__(self):
        subprocess.run(["adb", "logcat", "-c"], check=False, timeout=60); self.all = []; self.q = queue.Queue()
        self.p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", f"{G.tag}:D"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL); threading.Thread(target=self.read, daemon=True).start()
    def read(self):
        for line in self.p.stdout: self.q.put(line.decode("utf-8", "replace").strip())
    def note(self):
        """Takes in what was said, and gives a mark: how much was said so far."""
        while not self.q.empty():
            l = self.q.get()
            if l and not l.startswith("-----"): self.all.append(l)
        return len(self.all)
    def heard(self, words, seconds, mark=0):
        """The first thing said since the mark that begins with one of these words (parted by |), or None when nothing did in time."""
        end = time.time() + seconds
        while True:
            self.note(); got = next((l for l in self.all[mark:] if any(l.startswith(w) for w in words.split("|"))), None)
            if got or time.time() > end: return got
            time.sleep(.2)

def lying():
    """Whether the emulator lies on its side now, or None when it does not say."""
    m = re.search(r"mCurrentRotation=(?:ROTATION_)?(\d+)", sh("dumpsys window displays")); return None if m is None else int(m[1]) in (1, 90)
def turn(way):
    """Turns the emulator (1: on its side, 0: upright). Now and then it takes no notice: then it is asked again, and that is said."""
    for k in range(6):
        sh(f"settings put system accelerometer_rotation 0; settings put system user_rotation {way}; wm user-rotation lock {way} 2>/dev/null || true"); end = time.time() + 8
        while time.time() < end:
            now = lying(); time.sleep(1)
            if now is (way == 1): return
        print("the emulator was asked again to turn", flush=True)
def settle(limit=90):
    """For a minute or so after the emulator says it is up it is still busy starting its own apps, and a touch can then come seconds late.
    The game is started once the processors are mostly idle; after `limit` seconds it is started anyway. How idle they were is said either way."""
    def idle():
        try: a = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]; time.sleep(2); b = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]
        except (ValueError, subprocess.CalledProcessError): return None
        d = [y - x for x, y in zip(a, b)]; return d[3] / max(1, sum(d))
    began = time.time(); share = idle()
    while share is not None and share < .6 and time.time() - began < limit: time.sleep(3); share = idle()
    print("how busy the emulator is could not be read" if share is None else f"the emulator was {share:.0%} idle after {time.time() - began:.0f} s", flush=True)

def title(xml=None):
    """The title's parts and where they are, once all of them are there: its name, the start (or going on, and a new game if this game has one), and the rest of the menu."""
    out = {w: b for w, b in nodes(xml or screen()) if w in (G.name, G.first, G.resume, G.new, *G.pages, *G.more)}
    going = G.resume in out and G.new in out if G.renews else G.resume in out
    return out if all(w in out for w in (G.name, *G.pages, *G.more)) and (G.first in out) != going else None
def opened(what, extras="--ez ads false"):
    """Opens the game as a player does, and waits for the title."""
    sh("input keyevent 3"); sh(f"am force-stop {PKG}"); log.note(); sh(f"am start -n {PKG}/com.jeiel85.{G.tag}.ui.MainActivity {extras} {G.own}")
    check(lambda: title() is not None, f"{what}: the title comes up", 60); time.sleep(1); return title()
def goto(words, then, what, seconds=10):
    """Touches what has these words, and waits for the game to say that the screen it leads to is up. (A touch the emulator loses is made once more, and that is said.)"""
    p = wait(lambda: find(words), 8); check(p is not None, f"{what}: {words} is there to be touched"); mark = log.note(); tap(p)
    if log.heard(then, seconds / 2, mark) is None: print("a second tap for:", what, flush=True); p = find(words); p and tap(p)
    check(log.heard(then, seconds, mark) is not None, what)
def back(then, what): mark = log.note(); sh("input keyevent 4"); check(log.heard(then, 8, mark) is not None, what)
def front(): return PKG + "/" in sh("dumpsys activity activities | grep topResumed || true")
def inside(t, wide, high):
    """Whether every part is on the screen, and none lies on another."""
    b = list(t.values()); return all(0 <= x0 < x1 <= wide and 0 <= y0 < y1 <= high for x0, y0, x1, y1 in b) and not any(p[0] < q[2] - 2 and q[0] < p[2] - 2 and p[1] < q[3] - 2 and q[1] < p[3] - 2 for k, p in enumerate(b) for q in b[k + 1:])
def paused(xml=None): x = xml or screen(); return all(named(w, x) for w in (G.go_on, "놀이 방법", "소리", "처음 화면으로"))
def goes_on(words, what):
    """Touches what has these words: a stopped game goes on, after its counting if it has one."""
    p = wait(lambda: find(words), 8); check(p is not None, f"{what}: {words} is there"); mark = log.note(); tap(p, 0)
    check(log.heard("go" if G.counts else "resumed", 12, mark) is not None, f"{what}: it goes on")
def begun(what):
    """Waits for a game to be up, and gives where the button that stops it is. (Read off one and the same screen: some games do not wait for the reader.)"""
    x = [""]
    def up(): x[0] = screen(); return G.playing(x[0]) and named("잠깐 멈춤", x[0])
    check(up, what, 15); return find("잠깐 멈춤", x[0])

def the_shell():
    # Opened as a player opens it: the studio's mark, the title, and the pages of its menu.
    sh("input keyevent 3"); sh(f"am force-stop {PKG}"); subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True); mark = log.note()
    sh(f"am start -n {PKG}/com.jeiel85.{G.tag}.ui.MainActivity --ez ads false {G.own}"); check(log.heard("screen logo", 40, mark) is not None, "opened, the studio's mark is shown"); shot("0-logo")
    check(log.heard("screen title -", 20, mark) is not None, "the title follows by itself"); check(lambda: title() is not None, "it has the game's name and its menu", 40); time.sleep(1.5); t = title(); shot("0-title")
    check(G.first in t and inside(t, W, HIGH), f"a first title: {G.first}, all of it on the screen, and nothing on anything else ({t})")
    goto("놀이 방법", "screen title how", "how to play"); check(lambda: all(shown(w) for w in G.how) and named(G.close), "what there is to know is there"); shot("0-how"); check(not named(G.first), "under an open page the title is not there to be read or touched"); back("screen title -", "back closes the page")
    # The settings: what is set is written down; the ads cannot be bought off here (the emulator has no Play to buy from), and that is what is said: nothing is ever shown as bought that was not.
    goto("설정", "screen title settings", "the settings"); check(lambda: shown("소리") and shown("진동"), "sound, shakes"); shot("0-settings")
    for name, key, then in (("진동", "feel", False), ("소리", "sound", False), ("소리", "sound", True), ("진동", "feel", True)):
        tap(find(name)); check(lambda: flag(key) is then, f"{name} is turned {'on' if then else 'off'}, and written down")
    check(shown("아직 기록이 없어요"), "nothing was played yet"); shut = log.heard("shop closed|shop open|shop owned|shop waiting", 40); check(shut is not None and shut.startswith("shop closed"), f"the shop has asked Play and cannot sell here: {shut}")
    check(lambda: any(shown(w) for w in CLOSED), "the settings say why it cannot be bought"); x = screen()
    check(not shown("광고를 지웠어요", x) and not shown("에 사기", x) and flag("noads") is None, "nothing is shown as bought, and there is no price to buy at")
    tap(find("구매 복원")); time.sleep(2); x = screen(); check(any(shown(w, x) for w in CLOSED) and not shown("광고를 지웠어요", x) and flag("noads") is not True, "asking Play again changes nothing: still not bought")
    # The way to the privacy policy is at the page's foot: it opens the policy on the web, or writes out its address where nothing can open it.
    if not named("개인정보처리방침"): sh(f"input swipe {W // 2} {int(HIGH * .7)} {W // 2} {int(HIGH * .35)} 400"); time.sleep(1)
    check(lambda: named("개인정보처리방침"), "the way to the privacy policy is there"); tap(find("개인정보처리방침")); check(lambda: not front() or shown(f"{G.tag}/privacy.html"), "it goes to the policy")
    if not front(): sh("input keyevent 4")
    check(lambda: front() and named("개인정보처리방침"), "and the settings are still there after it", 15); goto(G.close, "screen title -", f"{G.close} closes the page")
    goto("만든 이들", "screen title credits", "the credits"); check(lambda: shown("EL Studio") and shown("이미지 생성 AI"), "who made it, and how"); shot("0-credits"); back("screen title -", "back closes it")

    # A game: begun, stopped, left, gone on with, left for a new one, and played to its end.
    goto(G.first, "screen play", G.first); stop = begun("a game is up"); G.begin(); sh("input keyevent 4"); check(lambda: paused(), "back stops the game, with what can be done then"); shot("0-pause")
    tap(find("놀이 방법")); check(lambda: named(G.rules, starts=True) and not named(G.go_on), "the rules"); shot("0-rules"); sh("input keyevent 4"); check(lambda: paused(), "back closes them, and the game is still stopped")
    was = flag("sound"); tap(find("소리")); check(lambda: flag("sound") is (was is False), "the sound can be turned off here too"); tap(find("소리")); check(lambda: flag("sound") is (was is not False), "and on again")
    # (Only once the panel is off the screen: the game says that it goes on a moment before the panel is gone, and until then a touch is the panel's.)
    goes_on(G.go_on, G.go_on); G.counts or check(lambda: not paused(), "the panel is gone"); tap(stop); check(lambda: paused(), "stopped by its button")
    goto("처음 화면으로", "screen title -", "처음 화면으로"); check(lambda: G.resume in (title() or {}), "the title offers to go on with the game"); time.sleep(1); t = title(); shot("0-going"); check(inside(t, W, HIGH), f"with a game to go on with too, all of the title is on the screen, and nothing on anything else ({t})")
    p = find(G.resume); mark = log.note(); tap(p, 0); check(log.heard("screen play", 8, mark) is not None and log.heard("go" if G.counts else "screen play", 12, mark) is not None, f"{G.resume}: the game goes on")
    sh("input keyevent 4"); check(lambda: paused(), "stopped once more"); goto("처음 화면으로", "screen title -", "to the title again"); then = G.new if G.renews else G.resume; check(lambda: then in (title() or {}), "with a new game to be had" if G.renews else "still with the game to go on with"); time.sleep(.8)
    goto(then, "screen play", then); begun("a new game is up" if G.renews else "the game is up again"); G.finish(); check(lambda: named(G.again) and named("처음 화면으로"), "the end panel", 15); shot("0-end")
    goto("처음 화면으로", "screen title -", "from the end to the title"); check(lambda: (G.first if G.renews else G.resume) in (title() or {}), "a game that is over cannot be gone on with" if G.renews else "what comes next can be gone on with"); time.sleep(1); shot("0-title-2")

    # Forgetting the record is asked about first.
    goto("설정", "screen title settings", "the settings"); check(lambda: not shown("아직 기록이 없어요"), "the record is there"); kept = save(); tap(find("기록 지우기")); check(lambda: named("기록을 지울까요?"), "wiping it is asked about first"); shot("0-wipe"); tap(find("닫기")); time.sleep(.8); check(save() == kept and not shown("아직 기록이 없어요"), "닫기 keeps it")
    tap(find("기록 지우기")); check(lambda: named("기록을 지울까요?"), "asked again"); tap(find("지우기")); check(lambda: shown("아직 기록이 없어요") and save() != kept, "지우기 wipes it"); back("screen title -", "to the title")
    if not G.renews: check(lambda: G.first in (title() or {}), "and everything begins anew")
    sh("input keyevent 4"); check(lambda: not front(), "back on the title leaves the game")

    # The title in other shapes of screen. (Turned on its side, the game first comes up upright: what counts is how it lies once it is still.)
    def shape(what, wide, high):
        opened(what)
        # (Now and then the emulator stands up again by itself. That is said, and it is turned once more: this is about how the title lies there.)
        if lying() is not (wide > high): print(f"note {what}: the emulator had turned back", flush=True); turn(int(wide > high)); time.sleep(3)
        check(lambda: (lambda t: t is not None and inside(t, wide, high))(title()), f"{what}: the title's name and its menu are all on the screen, and none of it lies on another part", 25); time.sleep(1); shot("title-" + what.replace(" ", "-"))
        goto("놀이 방법", "screen title how", f"{what}: how to play"); shot("how-" + what.replace(" ", "-")); back("screen title -", f"{what}: and back")
    sh("wm size 720x1280; wm density 320"); time.sleep(2); shape("a small phone", 720, 1280)
    sh("wm size reset; wm density reset"); time.sleep(3); opened("before it is turned"); turn(1); time.sleep(12); shape("on its side", HIGH, W)
    turn(0); time.sleep(3); sh("settings put system font_scale 1.3"); time.sleep(9); shape("large letters", W, HIGH)
    sh("settings put system font_scale 1.0"); time.sleep(1)

def the_ads():
    # With the ads on (Google's test ads). Whether one comes is up to the emulator's network: both answers are taken, but one has to come, and the game has to go on either way.
    mark = log.note(); opened("with ads", extras=""); check(log.heard("ads ready", 90, mark) is not None, "the ads are started"); band = log.heard("ads banner loaded|ads banner none", 90, mark); check(band is not None, f"the band at the title's foot is answered: {band}"); time.sleep(2); shot("8-ads-title"); print("note", band, flush=True)
    check(lambda: (lambda t: t is not None and inside(t, W, HIGH))(title()), "the title's menu is all there with the band")
    # A game played to its end, with a full-screen ad due after it: it comes when a new game is asked for, and that is up when it is closed.
    mark = log.note(); opened("with an ad due", extras="--ez eager true"); goto(G.first, "screen play", G.first); full = log.heard("ads between loaded|ads between none", 90, mark); check(full is not None, f"the full-screen ad is answered: {full}"); print("note", full, flush=True)
    if not wait(lambda: named(G.again), 1): G.finish()
    check(lambda: named(G.again), "the game is over", 15); mark = log.note(); tap(find(G.again)); came = log.heard("ads between shown", 20 if full == "ads between loaded" else 6, mark); check(came is not None or full != "ads between loaded", f"{G.again}: the ad that was ready is shown first")
    if came:
        time.sleep(3); shot("8-ads-between"); check(log.heard("again", .1, mark) is None, "the new game has not begun under it")
        # (A test ad is closed with back; if it is one that cannot be, with its own button.)
        for k in range(8):
            if log.heard("ads between closed", 1, mark): break
            sh("input keyevent 4"); time.sleep(3)
            if log.heard("ads between closed", 1, mark): break
            p = next((((b[0] + b[2]) / 2, (b[1] + b[3]) / 2) for w, b in nodes(screen()) if "close" in w.lower() or w == "Got it"), None)
            if p: tap(p); time.sleep(1.3)
        check(log.heard("ads between closed", 5, mark) is not None, "the ad can be closed")
    check(log.heard("again", 15, mark) is not None, "and the new game comes"); check(lambda: front() and not named(G.again), "it is up, and the game is in front", 20)

def the_release():
    global PKG
    # The release build says nothing to the log: it opens on the title (with the ads on, as players have it), and a game is played.
    adb("uninstall", PKG); adb("install", "-r", G.release); PKG = f"com.jeiel85.{G.tag}"; mark = log.note()
    opened("the release build", extras=""); time.sleep(3); shot("9-release-title"); tap(find(G.first)); begun(f"{G.first} leads to a game"); G.released(); shot("9-release")
    check(log.note() == mark, "the release build writes nothing to the log")

def crashed():
    # Other apps on the emulator crash too, so keep every trace but judge only by this game's.
    crashes = adb("logcat", "-b", "crash", "-d"); (G.out / "crashes.txt").write_text(crashes, "utf-8")
    check(f"com.jeiel85.{G.tag}" not in crashes, "the game never crashed")

def ready(game):
    """Says which game it is, and gets the emulator ready."""
    global G, PKG, log
    G = game; PKG = f"com.jeiel85.{G.tag}.debug"; G.out.mkdir(parents=True, exist_ok=True)
    sh("settings put secure immersive_mode_confirmations confirmed")  # the system's note about full screens would lie over the ad
    sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
    sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)

def run(game):
    """All that is around the game, one after the other."""
    global log
    ready(game); adb("install", "-r", G.debug); log = Log(); settle(); the_shell(); the_ads(); the_release(); crashed()
