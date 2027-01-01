#!/usr/bin/env python3
"""Macht im Emulator die Bilder für Google Play aus dem Release-Build: storebilder.py <release.apk> <handy|tablet>.

Ergebnis in fotos/. Alle Bilder sind 1920 x 1080, nur Menü und Lieder auf dem Handy 1080 x 1920. Von bewegten
Bildern entstehen mehrere (a, b, c …), zum Aussuchen des schönsten.
"""
import json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape

P = "ch.musicino.app"
DATA = f"/data/data/{P}/shared_prefs"
APK, KIND = sys.argv[1:]
PHONE = KIND == "handy"
DP = (420 if PHONE else 300) / 160
W, H = 1920, 1080  # the pages with a piano are always sideways
KEYS = ["piano", "musicbox", "xylophone", "guitar", "violin", "flute", "trumpet", "accordion", "organ", "space", "cat", "drums"]


def adb(*args, timeout=90):
    r = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout)
    return (r.stdout + r.stderr).strip()


def sh(cmd, **kw):
    return adb("shell", cmd, **kw)


def state(**more):
    """Some progress, in the form that Store.kt saves, so that the stars and the album are not empty."""
    songs = {"duck": 3, "lamb": 3, "bee": 2, "cuckoo": 3, "hans": 2, "star": 3, "bell": 1}
    s = {"stickers": [{"k": k, "h": i * 30.0} for i, k in enumerate(KEYS)] + [{"k": k, "h": i * 60.0} for i, k in enumerate(KEYS[:6])],
         "stars": {**{f"song_{k}": v for k, v in songs.items()}, "quiz_find": 3, "quiz_echo": 2},
         "age": "kids", "instrument": "piano", "visual": "fireworks", "speed": 1.0,
         "set": {"voice": False, "theme": more.pop("theme", "light")}, **more}
    xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"state\">" + escape(json.dumps(s), {'"': "&quot;"}) + "</string></map>"
    open("state.xml", "w").write(xml)
    sh(f"am force-stop {P}")
    adb("push", "state.xml", "/data/local/tmp/state.xml")
    sh(f"mkdir -p {DATA}; cp /data/local/tmp/state.xml {DATA}/musicino.xml; chown -R $(stat -c %u:%g /data/data/{P}) {DATA}; restorecon -R {DATA}")


def page(activity, extras="", secs=6):
    print(sh(f"am start -W -S -n {P}/.{activity} {extras}").splitlines()[-3:], flush=True)
    time.sleep(secs)


def shoot(name):
    with open(f"fotos/{KIND}-{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
    print(name, flush=True)


def key(i, whites):
    """The middle of a white key, near its lower end."""
    pad = 8 * DP
    return f"{pad + (W - 2 * pad) * (i + 0.5) / whites:.0f} {H * 0.8:.0f}"


def slide(name, first, last, whites):
    """Glides over the keys and takes pictures while the finger is still down."""
    ms = 2600
    run = subprocess.Popen(["adb", "shell", f"input swipe {key(first, whites)} {key(last, whites)} {ms}"])
    time.sleep(1.2)
    for c in "abcd":
        shoot(name + c)
    run.wait(60)


def nodes():
    for _ in range(4):
        sh("rm -f /data/local/tmp/ui.xml; uiautomator dump /data/local/tmp/ui.xml")
        xml = sh("cat /data/local/tmp/ui.xml")
        if xml.startswith("<?xml"):
            return [(n.get("text"), list(map(int, re.findall(r"-?\d+", n.get("bounds"))))) for n in ET.fromstring(xml).iter("node")]
        time.sleep(1)
    return []


def scroll_to(text, top):
    """Scrolls the menu until the heading [text] is [top] pixels below the upper edge."""
    height = 1920 if PHONE else 1080
    x = 540 if PHONE else 960
    way, seen, last = 1, False, None
    for _ in range(20):
        found = nodes()
        if not found:
            continue
        y = next((b[1] for t, b in found if t == text), None)
        if y is None:
            # Jumped over the heading, or at the end of the list: search the other way.
            if seen or found == last:
                way = -way
            step = way * height // 2
        else:
            step = max(-height // 2, min(y - top, height // 2))
            way = 1 if step > 0 else -1
        seen, last = y is not None, found
        if y is not None and abs(step) < 12:
            return
        begin = height * 3 // 4 if step > 0 else height // 4
        # Held at the end, so that the list doesn't go on rolling. The first pixels only start the scrolling.
        slop = int(8 * DP) if step > 0 else -int(8 * DP)
        end = begin - step - slop
        sh(f"input motionevent DOWN {x} {begin}; input motionevent MOVE {x} {(begin + end) // 2}; input motionevent MOVE {x} {end}; "
           f"sleep 0.4; input motionevent MOVE {x} {end}; input motionevent UP {x} {end}")
        time.sleep(1)
    sys.exit(f"{text} nicht gefunden")


def tidy():
    """The status bar for pictures: 9:30, full battery, no notifications."""
    sh("settings put global sysui_demo_allowed 1")
    for c in ("enter", "clock -e hhmm 0930", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4", "notifications -e visible false"):
        sh(f"am broadcast -a com.android.systemui.demo -e command {c}")


os.makedirs("fotos", exist_ok=True)
adb("root")
time.sleep(3)
adb("wait-for-device")
print(adb("install", "-r", APK, timeout=240))
sh("settings put system accelerometer_rotation 0; settings put secure immersive_mode_confirmations confirmed")
for w in ("window_animation_scale", "transition_animation_scale"):
    sh(f"settings put global {w} 0")
# The tablet is just under 600 dp high: from there on, Android shows a taskbar with the logos of other apps.
sh("wm size 1080x1920; wm density 420" if PHONE else "wm size 1920x1080; wm density 300")
time.sleep(10)
tidy()
adb("logcat", "-c")

whites = 10 if PHONE else 15
age = "kids" if PHONE else "pro"

state(age=age)
page("PlayActivity", secs=8)
slide("1-feuerwerk-", 1, whites - 2, whites)

state(age="kids")
page("SongActivity", "--es song duck --ei way 1")
for i in (0, 1, 2, 3, 4):  # C D E F G, the second G is next
    sh(f"input tap {key(i, 10)}")
    time.sleep(1.3)
for c in "abc":
    shoot("2-lied-" + c)

state(age=age, visual="dance", instrument="xylophone")
page("PlayActivity", secs=8)
slide("3-tanz-", 1, whites - 2, whites)

state(age="kids")
page("QuizActivity", "--es quiz read", secs=8)
shoot("4-noten")

page("MainActivity")
shoot("5-menue")
scroll_to("Lieder lernen", int(40 * DP))
shoot("6-lieder")

page("PlayActivity")
sh(f"input tap {W / 2 - 70 * DP:.0f} {32 * DP:.0f}")
time.sleep(3)
shoot("7-instrumente")

state(age="kids", theme="dark")
page("SongActivity", "--es song bell --ei way 0", secs=5)
for c in "abcd":
    shoot("8-nacht-" + c)
    time.sleep(0.7)

log = adb("logcat", "-d", "-s", "AndroidRuntime:E")
print(log)
sys.exit("FATAL" in log and "Abgestürzt")
