#!/usr/bin/env python3
"""Macht das Symbol (512 x 512) und die Vorstellungsgrafik (1024 x 500) für Google Play.

Aufruf im Projektordner: CHROME=/pfad/zu/chrome python3 tools/storegrafik.py   (braucht Chrome oder Chromium und Pillow)
Das Symbol kommt aus dem Symbol der App, die Grafik zeigt zwei Tablet-Bilder aus docs/store.
"""
import os, pathlib, re, subprocess, tempfile
from PIL import Image

ROOT = pathlib.Path.cwd()
MINT, MARK, INK = "#7CDDBB", "#FF3B6B", "#121212"


def launcher():
    """The penguin of the app icon as SVG, in its own 120 x 120 box."""
    xml = (ROOT / "app/src/main/res/drawable/ic_launcher_foreground.xml").read_text()
    out = ""
    for p in re.findall(r"<path (.*?)/>", xml, re.S):
        a = dict(re.findall(r'android:(\w+)="([^"]*)"', p))
        out += (f'<path d="{a["pathData"]}" fill="{a["fillColor"]}" stroke="{a.get("strokeColor", "none")}" '
                f'stroke-width="{a.get("strokeWidth", 0)}" stroke-linejoin="round" stroke-linecap="round"/>')
    return out


def render(html, w, h, target):
    with tempfile.TemporaryDirectory() as t:
        page, shot = pathlib.Path(t, "p.html"), pathlib.Path(t, "p.png")
        page.write_text(f"<!DOCTYPE html><meta charset=utf-8><style>*{{margin:0}}body{{width:{w}px;height:{h}px;overflow:hidden}}</style>{html}")
        subprocess.run([os.environ.get("CHROME", "chromium"), "--headless", "--no-sandbox", "--allow-file-access-from-files", "--hide-scrollbars",
                        "--force-device-scale-factor=2", f"--window-size={w},{h}", "--virtual-time-budget=4000", f"--screenshot={shot}", page.as_uri()],
                       check=True, capture_output=True, timeout=60)
        # Drawn at twice the size, for smooth edges; Google Play wants no transparency.
        Image.open(shot).convert("RGB").resize((w, h), Image.LANCZOS).save(ROOT / target)


def icon():
    # The middle 72 of 108 units, which is what phones show of the app icon.
    render(f'<svg width="512" height="512" viewBox="18 18 72 72"><rect width="108" height="108" fill="{MINT}"/>'
           f'<g transform="translate(22.8 20.8) scale(.52)">{launcher()}</g></svg>', 512, 512, "docs/store/icon-512.png")


def feature():
    url = lambda p: (ROOT / p).as_uri()
    render(f"""<style>
@font-face{{font-family:B;src:url({url("app/src/main/assets/fonts/Bangers-Regular.ttf")})}}
@font-face{{font-family:T;src:url({url("app/src/main/assets/fonts/Baloo2-Variable.ttf")});font-weight:400 800}}
body{{position:relative;background:{MINT} radial-gradient(circle,#69c9a7 2.1px,transparent 2.6px) 0 0/20px 20px}}
body>*{{position:absolute}}
.card{{width:470px;border:5px solid {INK};border-radius:22px;box-shadow:9px 9px 0 {INK}}}
.say{{left:262px;top:262px;width:190px;padding:14px 8px 12px;text-align:center;font:700 28px/1.1 T;color:{INK};background:#fff;border:4px solid {INK};border-radius:26px;box-shadow:7px 7px 0 {INK}}}
.say:before,.say:after{{content:"";position:absolute;border:solid transparent;border-width:13px 24px 13px 0;border-right-color:{INK};left:-26px;top:38px}}
.say:after{{border-width:8px 17px 8px 0;border-right-color:#fff;left:-17px;top:43px}}
</style>
<img class="card" style="left:520px;top:26px;transform:rotate(4deg)" src="{url("docs/store/tablet-1-feuerwerk.png")}">
<img class="card" style="left:496px;top:204px;transform:rotate(-4deg)" src="{url("docs/store/tablet-3-tanz.png")}">
<svg style="left:0;top:0;overflow:visible;filter:drop-shadow(8px 8px 0 {INK})" width="520" height="190"><text x="44" y="146" font-family="B" font-size="132"
 letter-spacing="2" fill="{MARK}" stroke="{INK}" stroke-width="14" stroke-linejoin="round" paint-order="stroke">Musicino</text></svg>
<svg style="left:14px;top:206px" width="250" height="282" viewBox="8 4 106 116">{launcher()}</svg>
<div class="say">Komm, wir machen Musik!</div>""", 1024, 500, "docs/store/feature-graphic.png")


icon()
feature()
