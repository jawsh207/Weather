#!/usr/bin/env python3
"""
Draws the app's weather icons: a colour and a one-colour ("mono") vector drawable for every sky
kind, written to app/src/main/res/drawable/weather_*.xml. The style follows the app icon: a
yellow sun or moon, white clouds shaded grey underneath, and blue rain and snow.

Each icon is built from simple parts (sun, crescent moon, cloud, rain streaks, snowflakes and so
on) on a 48 x 48 grid and drawn at 24dp. Clouds are worked out as a single outline of circle arcs,
so they can carry a thin outline that keeps a white cloud visible on a light card, and so the mono
icons can cut a gap around a cloud where it covers the sun or moon.

Run from the repo root:  python3 scripts/weather-icons.py [--preview DIR]
With --preview it also writes each icon as an SVG to DIR, to look at before building.
"""

import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/res/drawable"
SIZE = 48

# Colours, chosen to read on both the light and dark cards.
SUN = "#FFC53D"
STAR = "#FFDD80"
CLOUD = ("#FFFFFF", "#D9E2EF", "#9DAEC6")       # top, bottom, outline
BACK_CLOUD = ("#E3E9F3", "#B6C3D6", "#8C9DB8")
STORM_CLOUD = ("#A9B3D4", "#6E7AA6", "#525E8A")
RAIN = "#3D9BF0"
ICE = "#A6DCFF"
SNOW = "#4FB0F0"
FOG = "#99A7BC"
WIND = "#6FA3DD"
MONO = "#FFFFFF"


# ---- Geometry ---------------------------------------------------------------------------------

def f(v):
    """A number as short path text: at most two decimals, no trailing zeros."""
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def point(cx, cy, r, a):
    """The point at angle [a] (radians, y pointing down) on the circle at cx, cy with radius r."""
    return cx + r * math.cos(a), cy + r * math.sin(a)


def arc_to(cx, cy, r, a0, a1, clockwise):
    """Path text for an arc from angle a0 to a1 on a circle, turning clockwise on screen or not."""
    turn = (a1 - a0) % (2 * math.pi) if clockwise else (a0 - a1) % (2 * math.pi)
    x, y = point(cx, cy, r, a1)
    return f"A{f(r)},{f(r)} 0 {1 if turn > math.pi else 0},{1 if clockwise else 0} {f(x)},{f(y)}"


def circle(cx, cy, r, clockwise=True):
    """A full circle as path text. An anticlockwise circle inside a clockwise shape is a hole."""
    s = 1 if clockwise else 0
    return (f"M{f(cx - r)},{f(cy)}A{f(r)},{f(r)} 0 1,{s} {f(cx + r)},{f(cy)}"
            f"A{f(r)},{f(r)} 0 1,{s} {f(cx - r)},{f(cy)}Z")


def meet(c1, c2):
    """The upper of the two points where circles c1 and c2 (cx, cy, r) cross."""
    (x1, y1, r1), (x2, y2, r2) = c1, c2
    d = math.hypot(x2 - x1, y2 - y1)
    a = (r1 * r1 - r2 * r2 + d * d) / (2 * d)
    h = math.sqrt(max(r1 * r1 - a * a, 0))
    mx, my = x1 + a * (x2 - x1) / d, y1 + a * (y2 - y1) / d
    p = (mx + h * (y2 - y1) / d, my - h * (x2 - x1) / d)
    q = (mx - h * (y2 - y1) / d, my + h * (x2 - x1) / d)
    return p if p[1] < q[1] else q


class Cloud:
    """
    A cloud: circles from left to right sitting on a flat bottom. The outline runs along the
    bottom, then anticlockwise over the circles, so it can also be cut out of a clip as a hole.
    """

    def __init__(self, circles, bottom):
        self.circles = circles
        self.bottom = bottom

    def moved(self, scale=1.0, dx=0.0, dy=0.0):
        """The same cloud scaled about the grid's top left, then shifted."""
        return Cloud([(x * scale + dx, y * scale + dy, r * scale) for x, y, r in self.circles],
                     self.bottom * scale + dy)

    def grown(self, by):
        """The cloud made [by] larger all round, to cut a gap around it."""
        return Cloud([(x, y, r + by) for x, y, r in self.circles], self.bottom + by)

    def path(self):
        """The outline as path text."""
        cs = self.circles
        first, last = cs[0], cs[-1]
        # Where each end circle reaches the bottom line (a circle can sit above it).
        def foot(c, side):
            x, y, r = c
            dy = self.bottom - y
            dx = math.sqrt(max(r * r - dy * dy, 0))
            return (x + side * dx, self.bottom), math.atan2(dy, side * dx)
        (lx, ly), la = foot(first, -1)
        (rx, ry), ra = foot(last, 1)
        parts = [f"M{f(lx)},{f(ly)}", f"L{f(rx)},{f(ry)}"]
        angle = ra
        for i in range(len(cs) - 1, 0, -1):
            x, y, r = cs[i]
            px, py = meet(cs[i - 1], cs[i])
            end = math.atan2(py - y, px - x)
            parts.append(arc_to(x, y, r, angle, end, clockwise=False))
            px0, py0 = cs[i - 1][0], cs[i - 1][1]
            angle = math.atan2(py - py0, px - px0)
        x, y, r = first
        parts.append(arc_to(x, y, r, angle, la, clockwise=False))
        return "".join(parts) + "Z"


# The standard cloud, about 34 wide, centred on the grid.
BASE_CLOUD = Cloud([(14, 27, 7), (24.5, 21.5, 10), (35, 28, 6)], 34)


def crescent(cx, cy, r, clockwise=True):
    """A crescent moon: a circle with a bite out of its upper right, as one outline."""
    bx, by, br = cx + r * 0.55, cy - r * 0.45, r * 0.85
    # The two crossing points of the moon and the bite.
    d = math.hypot(bx - cx, by - cy)
    a = (r * r - br * br + d * d) / (2 * d)
    h = math.sqrt(r * r - a * a)
    mx, my = cx + a * (bx - cx) / d, cy + a * (by - cy) / d
    p = (mx + h * (by - cy) / d, my - h * (bx - cx) / d)
    q = (mx - h * (by - cy) / d, my + h * (bx - cx) / d)
    pa, qa = math.atan2(p[1] - cy, p[0] - cx), math.atan2(q[1] - cy, q[0] - cx)
    # The moon's arc away from the bite, then the bite's arc inside the moon.
    away = math.atan2(cy - by, cx - bx)
    def contains(a0, a1, cw, target):
        span = (a1 - a0) % (2 * math.pi) if cw else (a0 - a1) % (2 * math.pi)
        off = (target - a0) % (2 * math.pi) if cw else (a0 - target) % (2 * math.pi)
        return off < span
    outer_cw = contains(pa, qa, True, away)
    pba, qba = math.atan2(q[1] - by, q[0] - bx), math.atan2(p[1] - by, p[0] - bx)
    toward = math.atan2(cy - by, cx - bx)
    inner_cw = contains(pba, qba, True, toward)
    d = (f"M{f(p[0])},{f(p[1])}" + arc_to(cx, cy, r, pa, qa, outer_cw)
         + arc_to(bx, by, br, pba, qba, inner_cw) + "Z")
    return d


def sparkle(x, y, s):
    """A four-pointed star."""
    return (f"M{f(x)},{f(y - s)}Q{f(x)},{f(y)} {f(x + s)},{f(y)}Q{f(x)},{f(y)} {f(x)},{f(y + s)}"
            f"Q{f(x)},{f(y)} {f(x - s)},{f(y)}Q{f(x)},{f(y)} {f(x)},{f(y - s)}Z")


def line(x1, y1, x2, y2):
    """A straight line as path text."""
    return f"M{f(x1)},{f(y1)}L{f(x2)},{f(y2)}"


def rect_path(x1, y1, x2, y2, clockwise=True):
    """A rectangle; anticlockwise to cut it out as a hole."""
    if clockwise:
        return f"M{f(x1)},{f(y1)}H{f(x2)}V{f(y2)}H{f(x1)}Z"
    return f"M{f(x1)},{f(y1)}V{f(y2)}H{f(x2)}V{f(y1)}Z"


# ---- Parts --------------------------------------------------------------------------------------
# Each part is a list of layers. A layer is a dict: "d" path text, then "fill" (a colour or a
# (top, bottom, y0, y1) gradient), or "stroke" with "width"; "holes" are anticlockwise paths cut
# out of it in the mono icon only, where shapes would otherwise run together.

def sun(cx, cy, r, rays=True, behind=None):
    """A sun with eight rays; [behind] is a cloud in front of it, for the mono gap."""
    holes = [behind.grown(2.2).path()] if behind else []
    layers = [{"d": circle(cx, cy, r), "fill": SUN, "holes": holes}]
    if rays:
        d = "".join(line(*point(cx, cy, r + 3.2, a), *point(cx, cy, r + 6.6, a))
                    for a in (i * math.pi / 4 for i in range(8)))
        layers.append({"d": d, "stroke": SUN, "width": 2.6, "holes": holes})
    return layers


def moon(cx, cy, r, behind=None):
    """A crescent moon; [behind] is a cloud in front of it, for the mono gap."""
    holes = [behind.grown(2.2).path()] if behind else []
    return [{"d": crescent(cx, cy, r), "fill": SUN, "holes": holes}]


def stars(*spots):
    """Small sparkles at (x, y, size) spots."""
    return [{"d": "".join(sparkle(*s) for s in spots), "fill": STAR}]


def cloud(c, colours=CLOUD, holes=()):
    """A cloud: its outline drawn first, then the shaded fill over the inside half of it."""
    top, bottom, edge = colours
    ys = [y - r for _, y, r in c.circles]
    d = c.path()
    return [
        {"d": d, "stroke": edge, "width": 1.6, "colour_only": True},
        {"d": d, "fill": (top, bottom, min(ys), c.bottom), "holes": list(holes)},
    ]


def streaks(*segments, colour=RAIN, width=2.6):
    """Rain streaks, each (x, y, length), slanting down to the left."""
    d = "".join(line(x, y, x - length * 0.42, y + length) for x, y, length in segments)
    return [{"d": d, "stroke": colour, "width": width}]


def flakes(*spots):
    """Six-armed snowflakes at (x, y, radius) spots."""
    d = ""
    for x, y, r in spots:
        for a in (math.pi / 2, math.pi / 6, -math.pi / 6):
            d += line(*point(x, y, r, a), *point(x, y, r, a + math.pi))
    return [{"d": d, "stroke": SNOW, "width": 1.8}]


def pellets(*spots, r=1.9):
    """Ice pellets or hailstones at (x, y) spots."""
    d = "".join(circle(x, y, r) for x, y in spots)
    return [{"d": d, "stroke": RAIN, "width": 1.3, "colour_only": True}, {"d": d, "fill": ICE}]


def bolt(x, y, s=1.0):
    """
    A lightning bolt with its top at x, y, and the hole to cut for it in the mono storm cloud:
    the same bolt half again as big, traced anticlockwise.
    """
    pts = [(0, 0), (-5.5, 9), (-1.5, 9), (-4.5, 16.5), (5, 5.5), (0.8, 5.5), (3.5, 0)]
    def trace(points, grow):
        cx = sum(px for px, _ in points) / len(points)
        cy = sum(py for _, py in points) / len(points)
        placed = [(x + (cx + (px - cx) * grow) * s, y + (cy + (py - cy) * grow) * s) for px, py in points]
        return placed
    def text(points):
        return "M" + "L".join(f"{f(px)},{f(py)}" for px, py in points) + "Z"
    def area(points):
        return sum(x1 * y2 - x2 * y1 for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]))
    hole = trace(pts, 1.5)
    if area(hole) > 0:  # positive is clockwise on screen; a hole must turn the other way
        hole = hole[::-1]
    return [{"d": text(trace(pts, 1.0)), "fill": SUN}], text(hole)


def bars(*rows, colour=FOG):
    """Horizontal lines, each (x1, x2, y)."""
    return [{"d": "".join(line(x1, y, x2, y) for x1, x2, y in rows), "stroke": colour, "width": 2.6}]


def gusts():
    """Three wind lines, the top two ending in a curl."""
    d = ("M6,30H30A4.2,4.2 0 1 0 25.8,25.8"
         "M9,36H37A4.2,4.2 0 1 1 32.8,40.2"
         "M6,42H22")
    return [{"d": d, "stroke": WIND, "width": 2.6}]


def icicles(y):
    """A sheet of ice at height [y] with icicles under it, for freezing rain."""
    d = rect_path(10, y, 38, y + 2.4)
    for x in (15, 23, 31):
        d += f"M{f(x - 2)},{f(y + 2.4)}L{f(x)},{f(y + 7)}L{f(x + 2)},{f(y + 2.4)}Z"
    return [{"d": d, "stroke": RAIN, "width": 1.2, "colour_only": True}, {"d": d, "fill": ICE}]


# ---- Icons --------------------------------------------------------------------------------------

UP = BASE_CLOUD.moved(0.92, 2, -6)            # a cloud lifted to leave room for rain or snow
LOW = BASE_CLOUD.moved(0.86, 5.5, 8.5)        # a cloud lower right, in front of the sun or moon
MOST = BASE_CLOUD.moved(1.0, 1.5, 4)          # a big cloud covering most of the sun or moon
PEEK_UP = BASE_CLOUD.moved(0.86, 5.5, -2.5)   # a lifted cloud with the sun or moon behind it


def peek(night, behind, x=16, y=14, r=6.5):
    """The sun or moon peeking out at the top left."""
    return moon(x, y, r + 1.5, behind) if night else sun(x, y, r - 1.5, True, behind)


def icons():
    """Every icon: file name, then its layers from back to front."""
    storm_cloud = UP
    # The bolt is cut out of the storm cloud in the mono icon.
    bolt_layers, storm_hole = bolt(25, 26.5, 0.95)
    haze_rows = ((8, 40, 31), (12, 36, 37), (16, 32, 43))
    haze_sun = sun(24, 19, 7.5)
    for layer in haze_sun:  # the haze lines are cut out of the mono sun
        layer["holes"] = [rect_path(x1 - 3, y - 2.8, x2 + 3, y + 2.8, clockwise=False) for x1, x2, y in haze_rows]
    return {
        "weather_sunny": sun(24, 24, 8.5),
        "weather_clear_night": moon(22, 25, 13) + stars((37, 10, 3.2), (40, 20, 2)),
        "weather_partly_cloudy": sun(17, 17, 7, True, LOW) + cloud(LOW),
        "weather_partly_cloudy_night": moon(17, 17, 9.5, LOW) + stars((34, 9, 2.4)) + cloud(LOW),
        "weather_mostly_cloudy": peek(False, MOST, 14, 13) + cloud(MOST),
        "weather_mostly_cloudy_night": peek(True, MOST, 14, 13) + cloud(MOST),
        "weather_cloudy": cloud(BASE_CLOUD.moved(0.7, 15, -1), BACK_CLOUD,
                                [BASE_CLOUD.moved(0.95, -1, 6).grown(2.2).path()])
                          + cloud(BASE_CLOUD.moved(0.95, -1, 6)),
        "weather_windy": cloud(BASE_CLOUD.moved(0.72, 9, -6)) + gusts(),
        "weather_fog": cloud(BASE_CLOUD.moved(0.82, 4.5, -5)) + bars((9, 33, 31), (13, 39, 37), (9, 29, 43)),
        "weather_haze": haze_sun + bars(*haze_rows),
        "weather_drizzle": cloud(UP) + streaks((15, 35, 2.6), (23, 35, 2.6), (31, 35, 2.6),
                                               (19, 42, 2.6), (27, 42, 2.6)),
        "weather_rain": cloud(UP) + streaks((16, 34, 6), (24.5, 34, 6), (33, 34, 6),
                                            (20, 42.5, 3.5), (28.5, 42.5, 3.5)),
        "weather_showers": peek(False, PEEK_UP) + cloud(PEEK_UP) + streaks((20, 37, 6), (29, 37, 6), (24, 44.5, 1.6)),
        "weather_showers_night": peek(True, PEEK_UP) + cloud(PEEK_UP) + streaks((20, 37, 6), (29, 37, 6), (24, 44.5, 1.6)),
        "weather_storm": cloud(storm_cloud, STORM_CLOUD, [storm_hole]) + bolt_layers
                         + streaks((15, 35, 5), (35, 35, 5)),
        "weather_snow": cloud(UP) + flakes((14.5, 37, 3.3), (33.5, 37, 3.3), (24, 42.5, 3.3)),
        "weather_snow_showers": peek(False, PEEK_UP) + cloud(PEEK_UP) + flakes((20, 40, 3.6), (30, 40, 3.6)),
        "weather_snow_showers_night": peek(True, PEEK_UP) + cloud(PEEK_UP) + flakes((20, 40, 3.6), (30, 40, 3.6)),
        "weather_sleet": cloud(UP) + streaks((16, 34, 5.5), (32, 34, 5.5)) + pellets((24, 36.5), (19, 43.5), (29, 43.5)),
        "weather_freezing_rain": cloud(UP) + streaks((17, 32.5, 4.5), (25, 32.5, 4.5), (33, 32.5, 4.5)) + icicles(39.5),
        "weather_rain_and_snow": cloud(UP) + streaks((17, 34, 6), (33, 34, 6)) + flakes((24, 39, 3.6)),
        "weather_hail": cloud(UP) + pellets((16, 36), (24, 37.5), (32, 36), (20, 43.5), (28, 43.5), r=2.4),
    }


# ---- Output -------------------------------------------------------------------------------------

def android(layers, mono):
    """One icon as an Android vector drawable."""
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           "<!-- Drawn by scripts/weather-icons.py; edit that and run it again rather than this file. -->",
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"']
    if not mono:
        out.append('    xmlns:aapt="http://schemas.android.com/aapt"')
    out += ['    android:width="24dp" android:height="24dp"',
            f'    android:viewportWidth="{SIZE}" android:viewportHeight="{SIZE}">']
    for layer in layers:
        if mono and layer.get("colour_only"):
            continue
        holes = layer.get("holes") if mono else None
        indent = "    "
        if holes:
            out.append("    <group>")
            out.append(f'        <clip-path android:pathData="{rect_path(0, 0, SIZE, SIZE)}{"".join(holes)}"/>')
            indent = "        "
        attrs = f'android:pathData="{layer["d"]}"'
        if "stroke" in layer:
            colour = MONO if mono else layer["stroke"]
            attrs += (f' android:strokeColor="{colour}" android:strokeWidth="{layer["width"]}"'
                      ' android:strokeLineCap="round" android:strokeLineJoin="round"')
            out.append(f"{indent}<path {attrs}/>")
        elif isinstance(layer["fill"], tuple) and not mono:
            top, bottom, y0, y1 = layer["fill"]
            out += [f"{indent}<path {attrs}>",
                    f'{indent}    <aapt:attr name="android:fillColor">',
                    f'{indent}        <gradient android:type="linear" android:startX="0" android:startY="{f(y0)}"'
                    f' android:endX="0" android:endY="{f(y1)}" android:startColor="{top}" android:endColor="{bottom}"/>',
                    f"{indent}    </aapt:attr>",
                    f"{indent}</path>"]
        else:
            colour = MONO if mono else layer["fill"]
            out.append(f'{indent}<path {attrs} android:fillColor="{colour}"/>')
        if holes:
            out.append("    </group>")
    out.append("</vector>")
    return "\n".join(out) + "\n"


def svg(layers, mono):
    """One icon as an SVG, for previews only."""
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {SIZE} {SIZE}" width="{SIZE * 4}" height="{SIZE * 4}">', "<defs>"]
    body = []
    for i, layer in enumerate(layers):
        if mono and layer.get("colour_only"):
            continue
        clip = ""
        if mono and layer.get("holes"):
            out.append(f'<clipPath id="c{i}"><path d="{rect_path(0, 0, SIZE, SIZE)}{"".join(layer["holes"])}"/></clipPath>')
            clip = f' clip-path="url(#c{i})"'
        if "stroke" in layer:
            colour = MONO if mono else layer["stroke"]
            body.append(f'<path d="{layer["d"]}" fill="none" stroke="{colour}" stroke-width="{layer["width"]}"'
                        f' stroke-linecap="round" stroke-linejoin="round"{clip}/>')
        elif isinstance(layer["fill"], tuple) and not mono:
            top, bottom, y0, y1 = layer["fill"]
            out.append(f'<linearGradient id="g{i}" gradientUnits="userSpaceOnUse" x1="0" y1="{f(y0)}" x2="0" y2="{f(y1)}">'
                       f'<stop offset="0" stop-color="{top}"/><stop offset="1" stop-color="{bottom}"/></linearGradient>')
            body.append(f'<path d="{layer["d"]}" fill="url(#g{i})"{clip}/>')
        else:
            colour = MONO if mono else layer["fill"]
            body.append(f'<path d="{layer["d"]}" fill="{colour}"{clip}/>')
    out.append("</defs>")
    return "\n".join(out + body + ["</svg>"]) + "\n"


def main():
    """Writes every icon, and the SVG previews when asked."""
    preview = Path(sys.argv[sys.argv.index("--preview") + 1]) if "--preview" in sys.argv else None
    if preview:
        preview.mkdir(parents=True, exist_ok=True)
    for name, layers in icons().items():
        (OUT / f"{name}.xml").write_text(android(layers, mono=False))
        (OUT / f"{name}_mono.xml").write_text(android(layers, mono=True))
        if preview:
            (preview / f"{name}.svg").write_text(svg(layers, mono=False))
            (preview / f"{name}_mono.svg").write_text(svg(layers, mono=True))
    print(f"Wrote {len(icons()) * 2} icons to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
