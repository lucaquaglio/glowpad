#!/usr/bin/env python3
"""Draws the Google Play pictures from the app's icon and its screenshot tests, with Chrome.

    python3 docs/store/render.py <path of Chrome>
"""
import pathlib
import subprocess
import sys
import tempfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
FONT = (ROOT / "core/designsystem/src/main/res/font/hanken_grotesk.ttf").as_uri()
# The launcher icon's foreground, cropped to what a launcher shows.
ICON = """<svg viewBox="18 18 72 72" width="{size}" height="{size}">
<g fill="none" stroke-width="13">
<path stroke="#FF7A3D" d="M35.48,68.47A23.5,23.5 0 0 1 35.48,39.53"/>
<path stroke="#9B5CFF" d="M39.53,35.48A23.5,23.5 0 0 1 68.47,35.48"/>
<path stroke="#2EC5D3" d="M72.52,39.53A23.5,23.5 0 0 1 72.52,68.47"/>
<path stroke="#4A4558" d="M68.47,72.52A23.5,23.5 0 0 1 39.53,72.52"/></g>
<circle fill="#F2EFF7" cx="54" cy="54" r="9"/></svg>"""
SHOTS = [
    ("remote", "remote_connected", "Your TV remote, on your phone", "Il telecomando, sul tuo telefono"),
    ("ambilight", "ambilight_follow_video", "Ambilight, just as you like it", "Ambilight come piace a te"),
    ("sources", "sources_hdmi_active", "Switch inputs in one tap", "Cambia ingresso con un tocco"),
    ("pairing", "pairing_found", "Finds your TV on your Wi-Fi", "Trova la TV sul tuo Wi-Fi"),
]


def page(body, css=""):
    return f"""<!doctype html><meta charset="utf-8"><style>@font-face{{font-family:HG;src:url('{FONT}');font-weight:100 900}}
*{{margin:0;box-sizing:border-box}}html,body{{width:100%;height:100%;overflow:hidden}}
body{{background:#17151F;color:#F2EFF7;font-family:HG;display:flex;align-items:center;justify-content:center}}{css}</style>{body}"""


def draw(browser, html, target, width, height):
    target.parent.mkdir(parents=True, exist_ok=True)
    target.unlink(missing_ok=True)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        source = pathlib.Path(tmp, "page.html")
        source.write_text(html, encoding="utf-8")
        subprocess.run(
            [browser, "--headless=new", "--disable-gpu", "--no-first-run", "--hide-scrollbars", "--force-device-scale-factor=1",
             f"--user-data-dir={tmp}/profile", "--allow-file-access-from-files", f"--window-size={width},{height}",
             f"--screenshot={target}", source.as_uri()],
            check=True, capture_output=True, timeout=120)
    if not target.exists():
        sys.exit(f"The browser did not draw {target}")


def main(browser):
    draw(browser, page(ICON.format(size=512)), HERE / "icon.png", 512, 512)
    glow = ("body{gap:56px;background:radial-gradient(circle at 12% 50%,#7a3f2b,transparent 42%),"
            "radial-gradient(circle at 88% 50%,#1c5f68,transparent 42%),"
            "radial-gradient(circle at 50% 0,#4b3379,transparent 50%),#17151F}"
            "h1{font-size:112px;line-height:1.05;font-weight:700}")
    draw(browser, page(ICON.format(size=300) + "<h1>Glowpad</h1>", glow), HERE / "feature.png", 1024, 500)
    css = ("body{flex-direction:column;gap:56px;background:radial-gradient(circle at 50% 0,#3a2b5c,#17151F 55%)}"
           "h1{font-size:76px;text-align:center;padding:0 80px;font-weight:700;line-height:1.1}"
           "img{max-width:1200px;max-height:2080px;border-radius:64px;border:3px solid #34303F}")
    for number, (feature, name, english, italian) in enumerate(SHOTS, 1):
        for locale, suffix, title in (("en-US", "", english), ("it-IT", "_it", italian)):
            image = ROOT / f"feature/{feature}/src/test/screenshots/{name}{suffix}.png"
            draw(browser, page(f'<h1>{title}</h1><img src="{image.as_uri()}">', css),
                 HERE / locale / f"{number}-{feature}.png", 1440, 2560)


main(sys.argv[1])
