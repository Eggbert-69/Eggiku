#!/usr/bin/env python3
"""
Eggiku app icons: one source of truth for the launcher icons and their launch animations.

Writes, for every icon below:
  app/src/main/res/drawable/eggiku_icon_<file>_fg.xml   adaptive icon foreground (vector)
  app/src/main/res/drawable/eggiku_icon_<file>_bg.xml   adaptive icon background (solid colour)
  app/src/main/res/mipmap/eggiku_icon_<file>.xml        the adaptive icon itself
and app/src/main/java/eu/kanade/tachiyomi/ui/main/EggikuIconArt.kt, the same art as Compose
layers, which the launch animation draws and moves by each layer's role.

Run from the repo root:  python3 scripts/eggiku_icons/gen_icons.py
Coordinates are in the 108x108 adaptive icon viewport; the visible circle is centred on 54,54, r=36.
"""
import os

from matplotlib.path import Path  # only for the Old Arcade pixel egg

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, "app/src/main/res")
KT = os.path.join(ROOT, "app/src/main/java/eu/kanade/tachiyomi/ui/main/EggikuIconArt.kt")

# ---------------------------------------------------------------- shapes
E = "M54,25C67,25 76,44 76,58C76,72 66.5,82 54,82C41.5,82 32,72 32,58C32,44 41,25 54,25Z"
B = ("M52.6,53.5C48.5,50.6 43.5,50 39.5,51.2L39.5,66.8C43.5,65.6 48.5,66.2 52.6,69.2Z"
     "M55.4,53.5C59.5,50.6 64.5,50 68.5,51.2L68.5,66.8C64.5,65.6 59.5,66.2 55.4,69.2Z")
EB = E + B
EGG_BOX = (32, 25, 76, 82)  # bounding box, for gradients


def circle(cx, cy, r):
    return f"M{cx - r},{cy}A{r},{r} 0 1,0 {cx + r},{cy}A{r},{r} 0 1,0 {cx - r},{cy}Z"


def ellipse(cx, cy, rx, ry):
    return f"M{cx - rx},{cy}A{rx},{ry} 0 1,0 {cx + rx},{cy}A{rx},{ry} 0 1,0 {cx - rx},{cy}Z"


def poly(points):
    pts = points.split()
    return "M" + pts[0] + "".join("L" + p for p in pts[1:]) + "Z"


def egg_grad(x1, y1, x2, y2, stops):
    l, t, r, b = EGG_BOX
    return ((l + x1 * (r - l), t + y1 * (b - t)), (l + x2 * (r - l), t + y2 * (b - t)), stops)


def L(role, d, fill=None, fa=1.0, grad=None, stroke=None, sw=1.0, sa=1.0, cap="butt", eo=False, clip=None, tf=()):
    return dict(role=role, d=d, fill=fill, fa=fa, grad=grad, stroke=stroke, sw=sw, sa=sa, cap=cap, eo=eo, clip=clip, tf=list(tf))


ZIG = "32,44 39,40 43,45 48,39 53,45 58,39 63,45 68,40 76,44"
ZIG_HI = "32,38 38,35 42,39.5 47,34 52,39.5 57,34 62,39.5 67,35 76,38"
BELOW_ZIG = poly("18,90 18,44 " + ZIG + " 90,44 90,90")
ABOVE_ZIG = poly("18,18 90,18 90,44 " + " ".join(reversed(ZIG.split())) + " 18,44")
BELOW_ZIG_HI = poly("18,90 18,40 " + ZIG_HI + " 90,40 90,90")
FULL = "M18,18H90V90H18Z"


def wave(y):
    return (f"M18,{y}C24,{y - 2} 28,{y + 2} 34,{y}C40,{y - 2} 44,{y + 2} 50,{y}C56,{y - 2} 60,{y + 2} 66,{y}"
            f"C72,{y - 2} 76,{y + 2} 82,{y}C86,{y - 1} 88,{y} 90,{y}V90H18Z")


SNOW = ("M18,18H90V46C74,46 73.5,48.5 72,48.5C70.5,48.5 70,45.5 67.5,45.5C65.5,45.5 65.5,49.5 63,49.5C60.5,49.5 61,45.5 58.5,45.5"
        "C56.5,45.5 56.5,48 54.5,48C52.5,48 52.5,45 50,45C47.5,45 48,49.5 45.5,49.5C43,49.5 43.5,46 41,46C39,46 38.5,48 37,48"
        "C35.5,48 35,46 18,46Z")


def pixel_egg():
    egg = Path([(54, 25), (67, 25), (76, 44), (76, 58), (76, 72), (66.5, 82), (54, 82), (41.5, 82), (32, 72), (32, 58),
                (32, 44), (41, 25), (54, 25)], [1, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4])
    pl = Path([(52.6, 53.5), (48.5, 50.6), (43.5, 50), (39.5, 51.2), (39.5, 66.8), (43.5, 65.6), (48.5, 66.2), (52.6, 69.2),
               (52.6, 53.5)], [1, 4, 4, 4, 2, 4, 4, 4, 2])
    pr = Path([(55.4, 53.5), (59.5, 50.6), (64.5, 50), (68.5, 51.2), (68.5, 66.8), (64.5, 65.6), (59.5, 66.2), (55.4, 69.2),
               (55.4, 53.5)], [1, 4, 4, 4, 2, 4, 4, 4, 2])
    s, d, y = 2.0, "", 25.0
    while y < 84:
        x = 29.0
        while x < 78:
            c = (x + s / 2, y + s / 2)
            if egg.contains_point(c) and not pl.contains_point(c) and not pr.contains_point(c):
                d += f"M{x:g},{y:g}h{s:g}v{s:g}h-{s:g}z"
            x += s
        y += s
    return d


PIXELS = pixel_egg()

# ---------------------------------------------------------------- icons
# enum name in EggikuAppIcons.Icon, file stem, background colour, layers (back to front)
ICONS = [
    ("Classic", None, "#111111", [L("egg", EB, "#FFFFFF", eo=True)]),
    ("Cracked", "cracked", "#111111", [
        L("yolk", ellipse(54, 43, 17, 5.5), "#F2B33D"),
        L("yolk", ellipse(50, 41.5, 5, 1.6), "#FFE7A3"),
        L("egg", EB, "#FFFFFF", eo=True, clip=BELOW_ZIG),
        L("top", EB, "#FFFFFF", eo=True, clip=ABOVE_ZIG, tf=[("t", 0, -2.5), ("r", -11, 33, 44)]),
    ]),
    ("Alien", "alien", "#111111", [
        L("ant", "M47.5,28C46.5,25 44.5,23 42.5,22M60.5,28C61.5,25 63.5,23 65.5,22", stroke="#7CFF6B", sw=2.6, cap="round"),
        L("glow", circle(42, 21.6, 4) + circle(66, 21.6, 4), "#7CFF6B", fa=0.25),
        L("ant", circle(42, 21.6, 2.4) + circle(66, 21.6, 2.4), "#C9FFC2"),
        L("egg", EB, "#7CFF6B", eo=True),
        L("spots", circle(45, 38, 3) + circle(62.5, 34, 2.2) + circle(68.5, 45, 1.7) + circle(41, 73, 2) + circle(64, 75, 1.5), "#56D946"),
    ]),
    ("Golden", "golden", "#111111", [
        L("egg", EB, grad=egg_grad(0.2, 0, 0.8, 1, [(0, "#FFE9A6"), (0.45, "#F2B33D"), (1, "#A86A14")]), eo=True),
        L("shine", ellipse(44.5, 37, 3.4, 7.5), "#FFFFFF", fa=0.45, tf=[("r", 25, 44.5, 37)]),
        L("star", "M64,33Q64.6,36.4 68,37Q64.6,37.6 64,41Q63.4,37.6 60,37Q63.4,36.4 64,33Z", "#FFFFFF"),
    ]),
    ("Frosty", "frosty", "#0E1A2C", [
        L("egg", EB, "#BFDDF7", eo=True),
        L("snow", E, "#FFFFFF", clip=SNOW),
    ]),
    ("Firework", "firework", "#111111", [
        L("rays", "M54,37V22", stroke="#F2B33D", sw=2, cap="round"),
        L("rays", "M49,38L40,26", stroke="#FF6FAE", sw=2, cap="round"),
        L("rays", "M59,38L68,26", stroke="#7CD8FF", sw=2, cap="round"),
        L("rays", "M46,40.5L35,35", stroke="#F2B33D", sw=2, cap="round"),
        L("rays", "M62,40.5L73,35", stroke="#FF6FAE", sw=2, cap="round"),
        L("dots", circle(54, 21, 1.6), "#FFE7A3"),
        L("dots", circle(39.4, 25.2, 1.4), "#FFC2DD"),
        L("dots", circle(68.6, 25.2, 1.4), "#C8EEFF"),
        L("egg", EB, "#FFFFFF", eo=True, clip=BELOW_ZIG),
    ]),
    ("Spring", "spring", "#13241B", [
        L("stem", "M54,42V27", stroke="#7BC96F", sw=2.2, cap="round"),
        L("leaves", "M54,31C48.5,25 41.5,25.5 39.5,29.5C43.5,34.5 50,35 54,31Z", "#7BC96F"),
        L("leaves", "M54,28C59,21.5 66.5,21.5 69,25.5C65.5,30.5 58.5,31.5 54,28Z", "#9BE08E"),
        L("leaves", "M54,31L44,29.5M54,28L64.5,24.5", stroke="#4E9A47", sw=0.8),
        L("egg", EB, "#FFFFFF", eo=True, clip=BELOW_ZIG_HI),
    ]),
    ("Summer", "summer", "#1A1030", [
        L("egg", EB, grad=egg_grad(0, 0, 0, 1, [(0, "#FFE45C"), (0.5, "#FF9A3C"), (1, "#FF4F7B")]), eo=True),
        L("stripes", "M30,71.5H78V73.5H30Z M30,75.5H78V78H30Z M30,80H78V83H30Z", "#1A1030"),
        L("shine", ellipse(45, 36, 3, 6.5), "#FFFFFF", fa=0.35, tf=[("r", 25, 45, 36)]),
    ]),
    ("Autumn", "autumn", "#20150D", [
        L("leaf", "M54,80C54,84 52.5,86.5 50,88", stroke="#7A4A22", sw=2, cap="round"),
        L("leaf", EB, grad=egg_grad(0.3, 0, 0.7, 1, [(0, "#F6B13B"), (0.55, "#E8701F"), (1, "#B83A22")]), eo=True),
        L("leaf", "M54,28V49M54,71V81M54,34L46,29.5M54,34L62,29.5M54,41L42.5,35.5M54,41L65.5,35.5M54,47L39.5,42.5"
                  "M54,47L68.5,42.5M54,74L44,70.5M54,74L64,70.5M54,79L47,76.5M54,79L61,76.5",
          stroke="#8E3418", sa=0.55, sw=1, cap="round"),
    ]),
    ("Pumpkin", "pumpkin", "#111111", [
        L("lobes", ellipse(42.5, 59, 13.5, 21) + ellipse(65.5, 59, 13.5, 21), "#E46F17"),
        L("egg", EB, "#FF8A2B", eo=True),
        L("glow", B, "#FFD45A"),
        L("stem", "M52.6,27L53,20.5C54.4,19.8 56.2,20.2 57,21L55.6,27Z", "#6D8B3A"),
        L("stem", "M56.8,22.5C60,19.5 63.5,21.5 62,24C60.8,25.8 58.6,24.6 59.6,23", stroke="#6D8B3A", sw=1.1, cap="round"),
    ]),
    ("Ufo", "ufo", "#070912", [
        L("beam", "M47,31L61,31L80,88L28,88Z", "#7CFF6B", fa=0.16),
        L("egg", EB, "#FFFFFF", eo=True, tf=[("r", 10, 54, 62), ("t", 54, 62), ("s", 0.72, 0, 0), ("t", -54, -56)]),
        L("ufo", "M45.5,27A8.5,7.5 0 0 1 62.5,27Z", "#BFF5C0", fa=0.85),
        L("ufo", ellipse(54, 28, 21, 5), "#A9B4C2"),
        L("ufo", ellipse(54, 29.4, 14, 2), "#7C8796"),
        L("lights", circle(40, 28.4, 1.3) + circle(54, 31, 1.3) + circle(68, 28.4, 1.3), "#7CFF6B"),
    ]),
    ("ThemeOldArcade", "theme_oldarcade", "#07060D", [
        L("pixels", PIXELS, "#3FE6F0", clip=FULL, tf=[("t", 1.2, 0)]),
        L("pixels", PIXELS, "#FF4FD8", clip=FULL),
    ]),
    ("ThemeRainyWindow", "theme_rainywindow", "#0F141A", [
        L("streaks", "M30,26v14M36,50v18M75,30v12M79,56v16M70,74v10", stroke="#9DB2C7", sa=0.45, sw=1.1, cap="round"),
        L("egg", EB, "#F0B35A", eo=True),
        L("drops", "M45,33c0,0 -2.2,3 -2.2,4.4a2.2,2.2 0 0 0 4.4,0c0,-1.4 -2.2,-4.4 -2.2,-4.4z"
                   "M64,38c0,0 -1.8,2.5 -1.8,3.6a1.8,1.8 0 0 0 3.6,0c0,-1.1 -1.8,-3.6 -1.8,-3.6z"
                   "M58,72c0,0 -1.6,2.2 -1.6,3.2a1.6,1.6 0 0 0 3.2,0c0,-1 -1.6,-3.2 -1.6,-3.2z", "#FFE0A8"),
        L("drops", "M45,39.6v5M64,43.2v3.6", stroke="#C98A35", sw=0.9, cap="round"),
    ]),
    ("ThemeParchmentQuill", "theme_parchmentquill", "#2A2116", [
        L("quill", "M36,85C48,64 58,46 69,31C72,26.5 76,23 80,21.5C79,30 72,42 62,54C52,66 44,76 36,85Z", "#B8463C"),
        L("quill", "M36,85C50,64 63,42 79,22.5", stroke="#7E2C25", sw=0.9),
        L("egg", EB, "#E9D2A6", eo=True),
        L("quill", "M36.5,84L33.8,88.8L38.6,85.6Z", "#D9B98A"),
    ]),
    ("ThemeEggCarton", "theme_eggcarton", "#C9A57A", [
        L("egg", EB, "#FFF6E6", eo=True),
        L("carton", "M24,75C26,72.5 31.5,72.5 33.5,75C40,79.5 68,79.5 74.5,75C76.5,72.5 82,72.5 84,75L84,90L24,90Z", "#A9845A"),
        L("carton", "M24,75C26,72.5 31.5,72.5 33.5,75C40,79.5 68,79.5 74.5,75C76.5,72.5 82,72.5 84,75", stroke="#D8B98C", sw=1.3),
        L("carton", "M42,84C48,85.5 60,85.5 66,84", stroke="#8E6C45", sw=1, cap="round"),
    ]),
    ("ThemeCherryCola", "theme_cherrycola", "#3A0A10", [
        L("egg", EB, "#F4E3D3", fa=0.9, eo=True),
        L("liquid", EB, "#F2D3A6", eo=True, clip=wave(41)),
        L("liquid", EB, "#6B2E14", eo=True, clip=wave(45)),
        L("bubbles", circle(45, 74, 1.2) + circle(41, 58, 0.8) + circle(66.5, 73, 1) + circle(70, 56, 0.8) + circle(54, 78, 0.9), "#E8B77A"),
        L("cherry", "M58,40C58,33 61,28.5 66,27", stroke="#3E7A2E", sw=1.5, cap="round"),
        L("cherry", circle(55.5, 42, 5.6), "#D8283C"),
        L("cherry", ellipse(53.6, 40, 1.4, 2), "#FFFFFF", fa=0.5),
        L("shine", ellipse(46, 33, 2, 5), "#FFFFFF", fa=0.6, tf=[("r", 25, 46, 33)]),
    ]),
]


# ---------------------------------------------------------------- Android vector XML
def argb(hex_rgb, a=1.0):
    return "#%02X%s" % (round(a * 255), hex_rgb[1:].upper())


def path_xml(l, ind):
    a = [f'android:pathData="{l["d"]}"']
    if l["eo"]:
        a.append('android:fillType="evenOdd"')
    if l["fill"]:
        a.append(f'android:fillColor="{argb(l["fill"], l["fa"])}"')
    if l["stroke"]:
        a += [f'android:strokeColor="{argb(l["stroke"], l["sa"])}"', f'android:strokeWidth="{l["sw"]:g}"',
              f'android:strokeLineCap="{l["cap"]}"', 'android:strokeLineJoin="round"']
    attrs = ("\n" + ind + "    ").join(a)
    if not l["grad"]:
        return f"{ind}<path\n{ind}    {attrs} />\n"
    (sx, sy), (ex, ey), stops = l["grad"]
    items = "".join(f'{ind}            <item android:offset="{o:g}" android:color="{argb(c)}" />\n' for o, c in stops)
    return (f"{ind}<path\n{ind}    {attrs}>\n{ind}    <aapt:attr name=\"android:fillColor\">\n"
            f'{ind}        <gradient android:type="linear" android:startX="{sx:g}" android:startY="{sy:g}" '
            f'android:endX="{ex:g}" android:endY="{ey:g}">\n{items}{ind}        </gradient>\n'
            f"{ind}    </aapt:attr>\n{ind}</path>\n")


def layer_xml(l):
    opens, closes, ind = "", "", "    "
    for op in l["tf"]:
        if op[0] == "t":
            opens += f'{ind}<group android:translateX="{op[1]:g}" android:translateY="{op[2]:g}">\n'
        elif op[0] == "r":
            opens += f'{ind}<group android:rotation="{op[1]:g}" android:pivotX="{op[2]:g}" android:pivotY="{op[3]:g}">\n'
        else:
            opens += (f'{ind}<group android:scaleX="{op[1]:g}" android:scaleY="{op[1]:g}" '
                      f'android:pivotX="{op[2]:g}" android:pivotY="{op[3]:g}">\n')
        closes = f"{ind}</group>\n" + closes
        ind += "    "
    if l["clip"]:
        opens += f"{ind}<group>\n{ind}    <clip-path android:pathData=\"{l['clip']}\" />\n"
        closes = f"{ind}</group>\n" + closes
        ind += "    "
    return opens + path_xml(l, ind) + closes


def write(path, text):
    with open(path, "w") as f:
        f.write(text)


HEADER = "<!-- KMK --> <!-- Generated by scripts/eggiku_icons/gen_icons.py, edit that instead -->\n"

for name, stem, bg, layers in ICONS:
    if stem is None:
        continue
    body = "".join(layer_xml(l) for l in layers)
    write(os.path.join(RES, f"drawable/eggiku_icon_{stem}_fg.xml"),
          '<?xml version="1.0" encoding="utf-8"?>\n' + HEADER +
          '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
          '    xmlns:aapt="http://schemas.android.com/aapt"\n'
          '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
          + body + "</vector>\n")
    write(os.path.join(RES, f"drawable/eggiku_icon_{stem}_bg.xml"),
          '<?xml version="1.0" encoding="utf-8"?>\n' + HEADER +
          '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
          '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
          f'    <path android:pathData="M0,0h108v108h-108z" android:fillColor="{argb(bg)}" />\n</vector>\n')
    write(os.path.join(RES, f"mipmap/eggiku_icon_{stem}.xml"),
          '<?xml version="1.0" encoding="utf-8"?>\n' + HEADER +
          '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
          f'    <background android:drawable="@drawable/eggiku_icon_{stem}_bg"/>\n'
          f'    <foreground android:drawable="@drawable/eggiku_icon_{stem}_fg"/>\n'
          '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n</adaptive-icon>\n')


# ---------------------------------------------------------------- Kotlin art
def kcolor(h):
    return f"0xFF{h[1:].upper()}"


def kfl(x):
    s = f"{float(x):g}"
    if "." not in s and "e" not in s:
        s += ".0"
    return s + "f"


def kt_layer(l):
    parts = [f'role = "{l["role"]}"', f'd = "{l["d"]}"']
    if l["fill"]:
        parts.append(f"fill = {kcolor(l['fill'])}")
    if l["fa"] != 1:
        parts.append(f"fillAlpha = {kfl(l['fa'])}")
    if l["grad"]:
        (sx, sy), (ex, ey), stops = l["grad"]
        st = ", ".join(f"{kfl(o)} to {kcolor(c)}" for o, c in stops)
        parts.append(f"gradient = ArtGradient({kfl(sx)}, {kfl(sy)}, {kfl(ex)}, {kfl(ey)}, listOf({st}))")
    if l["stroke"]:
        parts.append(f"stroke = {kcolor(l['stroke'])}")
        parts.append(f"strokeWidth = {kfl(l['sw'])}")
        if l["sa"] != 1:
            parts.append(f"strokeAlpha = {kfl(l['sa'])}")
        if l["cap"] == "round":
            parts.append("roundCap = true")
    if l["eo"]:
        parts.append("evenOdd = true")
    if l["clip"]:
        parts.append(f'clip = "{l["clip"]}"')
    if l["tf"]:
        ops = []
        for op in l["tf"]:
            if op[0] == "t":
                ops.append(f"ArtOp.Move({kfl(op[1])}, {kfl(op[2])})")
            elif op[0] == "r":
                ops.append(f"ArtOp.Turn({kfl(op[1])}, {kfl(op[2])}, {kfl(op[3])})")
            else:
                ops.append(f"ArtOp.Size({kfl(op[1])}, {kfl(op[2])}, {kfl(op[3])})")
        parts.append("ops = listOf(" + ", ".join(ops) + ")")
    ind = " " * 16
    return ind + "ArtLayer(\n" + "".join(f"{ind}    {p},\n" for p in parts) + ind + "),\n"


kt = """package eu.kanade.tachiyomi.ui.main

// KMK -->
// Generated by scripts/eggiku_icons/gen_icons.py from the same art as the launcher icons. Edit that instead.

/** One icon's art for the launch animation: the background colour and its layers, back to front */
class IconArt(val background: Long, val layers: List<ArtLayer>)

class ArtGradient(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val stops: List<Pair<Float, Long>>,
)

/** A fixed step of a layer's own placement, applied in order (outermost first) */
sealed interface ArtOp {
    data class Move(val x: Float, val y: Float) : ArtOp
    data class Turn(val degrees: Float, val pivotX: Float, val pivotY: Float) : ArtOp
    data class Size(val scale: Float, val pivotX: Float, val pivotY: Float) : ArtOp
}

/** A path in the 108x108 icon viewport. [role] says how the launch animation moves it. */
class ArtLayer(
    val role: String,
    val d: String,
    val fill: Long? = null,
    val fillAlpha: Float = 1f,
    val gradient: ArtGradient? = null,
    val stroke: Long? = null,
    val strokeWidth: Float = 1f,
    val strokeAlpha: Float = 1f,
    val roundCap: Boolean = false,
    val evenOdd: Boolean = false,
    val clip: String? = null,
    val ops: List<ArtOp> = emptyList(),
)

object EggikuIconArt {
    fun of(icon: EggikuAppIcons.Icon): IconArt = when (icon) {
"""
for name, stem, bg, layers in ICONS:
    kt += f"        EggikuAppIcons.Icon.{name} -> {name[0].lower() + name[1:]}\n"
kt += "        else -> classic\n    }\n"
for name, stem, bg, layers in ICONS:
    kt += (f"\n    private val {name[0].lower() + name[1:]} by lazy {{\n        IconArt(\n            {kcolor(bg)},\n            listOf(\n"
           + "".join(kt_layer(l) for l in layers)
           + "            ),\n        )\n    }\n")
kt += "}\n// KMK <--\n"
write(KT, kt)
print("icons:", len([i for i in ICONS if i[1]]), "kotlin:", KT)
