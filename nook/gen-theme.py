#!/usr/bin/env python3
"""Generate nook launcher colors from the nook palettes (kde-rice/palettes/*.json).

Writes (all generated, committed, never hand-edited):
  app/src/nook/res/values/colors.xml        upstream color names -> default palette (Ramen)
  app/src/nook/res/values-night/colors.xml  same: nook is dark-only, and upstream's
                                            values-night would otherwise win in dark mode
  app/src/nook/assets/themes/nook-*.mtheme  mLauncher theme files, applied on first run
  themes/nook-*.mtheme                      same files, for import in any mLauncher

Usage: nook/gen-theme.py [path/to/kde-rice/palettes]   (default: ~/proj/kde-rice/palettes)
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PALETTES = Path(sys.argv[1] if len(sys.argv) > 1 else Path.home() / "proj/kde-rice/palettes")
DEFAULT = "ramen"

# Traffic-light roles aren't in every palette file. Ramen's green comes from the
# Ramen Sign design tokens; in Ramen orange = caution and red = stop (palette roles
# 'danger' and 'time'), Cocoa's mint is its success hue (palette note: "dev: success").
SEMANTIC = {
    "ramen": {"success": "#5be37d", "warning": "danger", "error": "time"},
    "cocoa": {"success": "dev", "warning": "time", "error": "danger"},
}


def load(name):
    p = json.loads((PALETTES / f"{name}.json").read_text())
    r = dict(p["roles"])
    for alias, target in p.get("aliases", {}).items():
        r[alias] = r[target]
    for role, v in SEMANTIC[name].items():
        r[role] = v if v.startswith("#") else r[v]
    return p, r


def argb(hex_rgb, alpha=1.0):
    return f"#{round(alpha * 255):02X}{hex_rgb.lstrip('#').upper()}"


def upstream_colors(r):
    """Every color name in upstream res/values/colors.xml, mapped to a palette role.
    nook is dark-only: 'black' is the ground, 'white' the ink, in light mode too."""
    c = {
        "colorPrimary": r["ink"], "colorPrimaryDark": r["muted"],
        "colorPrimaryBackground": r["bg200"], "transparent": "#00000000",
        "colorAccent": r["faint"], "colorSelected": r["focus"],
        "buttonTextPrimary": r["bg100"], "buttonBackgroundPrimary": r["success"],
        "buttonBackgroundError": r["error"],
        "white": r["ink"], "whiteInverse": r["bg000"],
        "black": r["bg000"], "blackInverse": r["ink"],
        "background_light": r["ink"], "background_dark": r["bg100"],
        "background_bubble": r["bg200"],
        "fab_background": r["bg100"], "fab_border": r["line"],
        "hover_effect": argb(r["ink"], 0.08),
        "button_selected": r["success"], "button_unselected": r["bg300"],
        "green": r["success"], "orange": r["warning"], "red": r["error"],
        "low": r["success"], "medium": r["warning"], "high": r["error"],
        "light_gray_very_light": r["ink"], "light_gray_light": r["muted"],
        "light_gray_medium": r["faint"], "light_gray_dark": r["dim"],
        "light_gray_very_dark": r["line"],
        "gray_very_light": r["muted"], "gray_light": r["faint"], "gray_medium": r["faint"],
        "gray_dark": r["dim"], "gray_very_dark": r["line"],
        "dark_gray_very_light": r["dim"], "dark_gray_light": r["line"],
        "dark_gray_medium": r["bg300"], "dark_gray_dark": r["bg200"],
        "dark_gray_very_dark": r["bg100"],
    }
    for pct, a in (("90", .9), ("80", .8), ("50", .5), ("25", .25), ("10", .1)):
        c[f"whiteTrans{pct}"] = c[f"blackInverseTrans{pct}"] = argb(r["ink"], a)
        c[f"blackTrans{pct}"] = c[f"whiteInverseTrans{pct}"] = argb(r["bg000"], a)
    # nook's own names, for nook code (wallpaper, block clock, category hues)
    for role in ("bg000", "bg100", "bg200", "bg300", "line", "ink", "muted", "faint",
                 "dim", "dots", "focus", "accent", "success", "warning", "error",
                 "media", "time", "files", "dev", "comms", "net", "system", "session"):
        c[f"nook_{role}"] = r[role]
    return c


def mtheme(r):
    return {
        "BACKGROUND_COLOR": argb(r["bg000"]),
        "APP_COLOR": argb(r["ink"]),
        "DATE_COLOR": argb(r["muted"]),
        "ALARM_CLOCK_COLOR": argb(r["time"]),
        "CLOCK_COLOR": argb(r["accent"]),
        "BATTERY_COLOR": argb(r["muted"]),
        "DAILY_WORD_COLOR": argb(r["faint"]),
        "NOTES_BACKGROUND_COLOR": argb(r["bg100"]),
        "BUBBLE_BACKGROUND_COLOR": argb(r["bg200"]),
        "BUBBLE_MESSAGE_COLOR": argb(r["ink"]),
        "BUBBLE_TIMEDATE_COLOR": argb(r["faint"]),
        "BUBBLE_CATEGORY_COLOR": argb(r["focus"]),
        "INPUT_MESSAGE_COLOR": argb(r["ink"]),
        "INPUT_MESSAGEHINT_COLOR": argb(r["faint"]),
    }


def write(path, text):
    path = ROOT / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)
    print("wrote", path.relative_to(ROOT))


def main():
    for name in SEMANTIC:
        p, r = load(name)
        body = json.dumps(mtheme(r), indent=2) + "\n"
        write(f"app/src/nook/assets/themes/nook-{name}.mtheme", body)
        write(f"themes/nook-{name}.mtheme", body)
        if name == DEFAULT:
            src = f"kde-rice/palettes/{name}.json ({p['title']})"
            rows = "\n".join(f'    <color name="{k}">{v}</color>'
                             for k, v in upstream_colors(r).items())
            xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
                   f"<!-- GENERATED by nook/gen-theme.py from {src}. Do not edit. -->\n"
                   f"<resources>\n{rows}\n</resources>\n")
            write("app/src/nook/res/values/colors.xml", xml)
            write("app/src/nook/res/values-night/colors.xml", xml)


if __name__ == "__main__":
    main()
