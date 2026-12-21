#!/usr/bin/env python3
"""Genera todos los archivos de marca de RaccoonTail a partir de logo-paths.json.

Uso (desde la carpeta docs/brand/):
    python3 -m venv .venv && .venv/bin/pip install cairosvg pillow
    .venv/bin/python tools/build_brand.py

Para una paleta nueva, agrega un tema a THEMES y vuelve a correr el script.
"""
import json
import pathlib
import io
import re

import cairosvg
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = json.loads((ROOT / "tools" / "logo-paths.json").read_text())
BBOX = DATA["viewBox_bbox"]  # cuerpo (libro y cola); centra iconos y portadas
FULL = DATA["viewBox_full"]  # cuerpo y marcas de curiosidad; recorte de los logos sueltos
LAYERS = DATA["layers"]
CX = (BBOX[0] + BBOX[2]) / 2
CY = (BBOX[1] + BBOX[3]) / 2
W = BBOX[2] - BBOX[0]
H = BBOX[3] - BBOX[1]
FW = FULL[2] - FULL[0]
FH = FULL[3] - FULL[1]
FCX = (FULL[0] + FULL[2]) / 2
FCY = (FULL[1] + FULL[3]) / 2

# Orden de pintado: de atrás hacia adelante.
ORDER = ["sil", "pb", "cover", "spine", "td", "marks"]
# Roles: sil = crema (contorno, páginas, anillos de la cola), pb = páginas traseras,
# cover = tapas, spine = lomo, td = cola oscura, marks = rayitas de curiosidad.
THEMES = {
    # Tema principal de la primera versión (opción C, azul tinta).
    "tinta": {
        "bg": "#E6ECF4", "sil": "#F7F2EA", "pb": "#E3D3BE",
        "cover": "#3E5C8E", "spine": "#2C4470", "td": "#2B2F3E", "marks": "#3E5C8E",
        "t1": "#2B2F3E", "t2": "#3E5C8E",
    },
    "tinta-dark": {
        "bg": "#141A26", "sil": "#F7F2EA", "pb": "#E3D3BE",
        "cover": "#6F93D1", "spine": "#4D6FAE", "td": "#6B7597", "marks": "#6F93D1",
        "t1": "#F7F2EA", "t2": "#6F93D1",
    },
    # Variante de tema: violeta (opción D).
    "violeta": {
        "bg": "#ECE8F5", "sil": "#F8F3EE", "pb": "#E5D5C9",
        "cover": "#6C52A3", "spine": "#50397F", "td": "#2E2840", "marks": "#6C52A3",
        "t1": "#2E2840", "t2": "#6C52A3",
    },
    "violeta-dark": {
        "bg": "#1A1626", "sil": "#F8F3EE", "pb": "#E5D5C9",
        "cover": "#9A82D6", "spine": "#7A60B8", "td": "#756D9A", "marks": "#9A82D6",
        "t1": "#F8F3EE", "t2": "#9A82D6",
    },
    # Variante de tema: sakura (la primera paleta).
    "sakura": {
        "bg": "#FDE3E9", "sil": "#FDF0E9", "pb": "#F6CDBD",
        "cover": "#CD5F80", "spine": "#B7466A", "td": "#4D3343", "marks": "#CD5F80",
        "t1": "#4D3343", "t2": "#CD5F80",
    },
    "sakura-dark": {
        "bg": "#1E1620", "sil": "#FDF0E9", "pb": "#F6CDBD",
        "cover": "#D9688C", "spine": "#B04D72", "td": "#76607F", "marks": "#D9688C",
        "t1": "#FDF0E9", "t2": "#D9688C",
    },
    # Monocromos: sin la capa crema, que queda como hueco transparente.
    "mono-ink": {
        "bg": "#F7F2EA", "sil": None, "pb": "#2B2F3E",
        "cover": "#2B2F3E", "spine": "#2B2F3E", "td": "#2B2F3E", "marks": "#2B2F3E",
        "t1": "#2B2F3E", "t2": "#2B2F3E",
    },
    "mono-white": {
        "bg": "#141A26", "sil": None, "pb": "#FFFFFF",
        "cover": "#FFFFFF", "spine": "#FFFFFF", "td": "#FFFFFF", "marks": "#FFFFFF",
        "t1": "#FFFFFF", "t2": "#FFFFFF",
    },
}
COLOR_THEMES = [k for k in THEMES if not k.startswith("mono")]
MAIN = "tinta"
MAIN_DARK = "tinta-dark"


def logo_group(theme):
    out = []
    for layer in ORDER:
        color = theme[layer]
        if color is None:
            continue
        paths = "".join(f'<path d="{d}"/>' for d in LAYERS[layer])
        if layer == "marks":
            paths = f'<g transform="{DATA["marks_transform"]}">{paths}</g>'
        out.append(f'<g fill="{color}">{paths}</g>')
    return "".join(out)


def svg(theme, vb_w, vb_h, bg=False, rx=0, px_w=None, px_h=None, desc="Logo de RaccoonTail", cx=None, cy=None):
    x = (CX if cx is None else cx) - vb_w / 2
    y = (CY if cy is None else cy) - vb_h / 2
    size = f' width="{px_w}" height="{px_h}"' if px_w else ""
    rect = ""
    if bg:
        rect = (
            f'<rect x="{x:.0f}" y="{y:.0f}" width="{vb_w:.0f}" height="{vb_h:.0f}" '
            f'rx="{rx:.0f}" fill="{theme["bg"]}"/>'
        )
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x:.0f} {y:.0f} {vb_w:.0f} {vb_h:.0f}"{size} '
        f'role="img"><title>{desc}</title>{rect}{logo_group(theme)}</svg>'
    )


def square(theme, side_ratio, **kw):
    """Cuadrado donde el logo ocupa side_ratio del ancho."""
    s = W / side_ratio
    return svg(theme, s, s, **kw)


def write(path, text):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text)


def png(svg_text, path, w, h):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    cairosvg.svg2png(bytestring=svg_text.encode(), write_to=str(p), output_width=w, output_height=h)



# ---------------------------------------------------------------------------
# Nombre en DynaPuff (convertido a trazados: el SVG no depende de la fuente)
# ---------------------------------------------------------------------------
FONT_PATH = ROOT / "tools" / "fonts" / "DynaPuff-VF.ttf"
WORD1, WORD2 = "Raccoon", "Tail"
_TEXT_CACHE = {}


def _text_geometry():
    """Devuelve ([d1, d2], (minx, miny, maxx, maxy)) en unidades de la fuente, con y hacia abajo."""
    if _TEXT_CACHE:
        return _TEXT_CACHE["v"]
    import uharfbuzz as hb
    from fontTools.pens.boundsPen import BoundsPen
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.ttLib import TTFont
    from fontTools.varLib import instancer

    font = instancer.instantiateVariableFont(TTFont(str(FONT_PATH)), {"wght": 700, "wdth": 100})
    buf_io = io.BytesIO()
    font.save(buf_io)
    hbfont = hb.Font(hb.Face(hb.Blob(buf_io.getvalue())))
    buf = hb.Buffer()
    buf.add_str(WORD1 + WORD2)
    buf.guess_segment_properties()
    hb.shape(hbfont, buf, {"kern": True, "liga": False})
    order = font.getGlyphOrder()
    gs = font.getGlyphSet()
    pens = [SVGPathPen(gs), SVGPathPen(gs)]
    bounds = BoundsPen(gs)
    x = 0
    for info, pos in zip(buf.glyph_infos, buf.glyph_positions):
        name = order[info.codepoint]
        part = 0 if info.cluster < len(WORD1) else 1
        m = (1, 0, 0, -1, x + pos.x_offset, -pos.y_offset)
        gs[name].draw(TransformPen(pens[part], m))
        gs[name].draw(TransformPen(bounds, m))
        x += pos.x_advance
    _TEXT_CACHE["v"] = ([p.getCommands() for p in pens], bounds.bounds)
    return _TEXT_CACHE["v"]


def lockup(theme, layout):
    """Símbolo y nombre juntos. Devuelve (fragmento SVG, (x0, y0, x1, y1))."""
    (d1, d2), (minx, miny, maxx, maxy) = _text_geometry()
    tw, th = maxx - minx, maxy - miny
    if layout == "stacked":
        s = FW * 0.98 / tw
        tx = CX - (minx + maxx) / 2 * s
        ty = FULL[3] + 0.10 * FH - miny * s
        bbox = (min(FULL[0], tx + minx * s), FULL[1], max(FULL[2], tx + maxx * s), ty + maxy * s)
    else:  # horizontal
        s = 0.34 * FH / th
        tx = FULL[2] + 0.07 * FW - minx * s
        cy = CY + 0.10 * FH
        ty = cy - (miny + maxy) / 2 * s
        bbox = (FULL[0], FULL[1], tx + maxx * s, FULL[3])
    c1, c2 = theme["t1"], theme["t2"]
    text = (
        f'<g transform="translate({tx:.1f} {ty:.1f}) scale({s:.5f})">'
        f'<path fill="{c1}" d="{d1}"/><path fill="{c2}" d="{d2}"/></g>'
    )
    return logo_group(theme) + text, bbox


def fit(fragment, bbox, theme, aspect=None, fill=0.92, bg=False, desc="Logo de RaccoonTail"):
    """Encuadra un fragmento: sin aspecto fijo, recorta con margen; con aspecto, lo centra con relleno."""
    bw, bh = bbox[2] - bbox[0], bbox[3] - bbox[1]
    cx, cy = (bbox[0] + bbox[2]) / 2, (bbox[1] + bbox[3]) / 2
    if aspect is None:
        vw, vh = bw / fill, bh / fill
    else:
        vh = max(bh / fill, bw / fill / aspect)
        vw = vh * aspect
    x, y = cx - vw / 2, cy - vh / 2
    rect = f'<rect x="{x:.0f}" y="{y:.0f}" width="{vw:.0f}" height="{vh:.0f}" fill="{theme["bg"]}"/>' if bg else ""
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{x:.0f} {y:.0f} {vw:.0f} {vh:.0f}" role="img">'
        f'<title>{desc}</title>{rect}{fragment}</svg>'
    ), vw / vh


ANDROID_RES = ROOT.parent.parent / "apps/android/app/src/main/res/drawable"


def android_vector(theme, comment):
    """Capa de icono adaptable de Android (108 dp) con el logo completo dentro de la zona segura.

    Android recorta el icono con la forma del celular y solo garantiza visibles los 66 dp del
    centro; el logo, con sus rayitas, ocupa el 58 % del ancho para quedar dentro.
    """
    side = FW / 0.58
    x0, y0 = FCX - side / 2, FCY - side / 2
    groups = []
    for layer in ORDER:
        color = theme[layer]
        if color is None:
            continue
        paths = "".join(
            f'\n      <path android:fillColor="{color}" android:pathData="{d}" />' for d in LAYERS[layer]
        )
        if layer == "marks":
            tx, ty, s = re.match(r"translate\((\S+) (\S+)\) scale\((\S+)\)", DATA["marks_transform"]).groups()
            paths = (
                f'\n      <group android:translateX="{tx}" android:translateY="{ty}" '
                f'android:scaleX="{s}" android:scaleY="{s}">{paths}\n      </group>'
            )
        groups.append(paths)
    return (
        f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment} Generado por docs/brand/tools/build_brand.py. -->\n'
        f'<!-- Los trazados son largos, pero el sistema dibuja el icono una sola vez y lo guarda. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '  xmlns:tools="http://schemas.android.com/tools"\n'
        '  android:width="108dp"\n  android:height="108dp"\n'
        '  tools:ignore="VectorPath"\n'
        f'  android:viewportWidth="{side:.0f}"\n  android:viewportHeight="{side:.0f}">\n'
        f'  <group android:translateX="{-x0:.0f}" android:translateY="{-y0:.0f}">'
        + "".join(groups)
        + "\n  </group>\n</vector>\n"
    )


def android_icons():
    """Capas del icono adaptable de la app de Android (tema principal y monocroma)."""
    ANDROID_RES.mkdir(parents=True, exist_ok=True)
    (ANDROID_RES / "ic_launcher_foreground.xml").write_text(
        android_vector(THEMES[MAIN], f"Logo del icono de la app, tema {MAIN}.")
    )
    (ANDROID_RES / "ic_launcher_monochrome.xml").write_text(
        android_vector(THEMES["mono-white"], "Logo monocromo para los iconos temáticos de Android.")
    )


def clean():
    import shutil
    for d in ("logo", "app", "web", "repo", "colors"):
        shutil.rmtree(ROOT / d, ignore_errors=True)


def main():
    t = THEMES
    clean()
    pad = 1.08
    # --- Logos sueltos, fondo transparente, recorte con margen ---
    for name in t:
        s = svg(t[name], FW * pad, FH * pad, cx=FCX, cy=FCY)
        write(f"logo/raccoontail-logo-{name}.svg", s)
        png(s, f"logo/png/raccoontail-logo-{name}-1024.png", 1024, round(1024 * FH / FW))
    write("logo/raccoontail-logo.svg", (ROOT / f"logo/raccoontail-logo-{MAIN}.svg").read_text())
    # --- Iconos de app, uno por tema de color ---
    for name in COLOR_THEMES:
        icon = square(t[name], 0.70, bg=True)
        write(f"app/{name}/app-icon-master.svg", icon)
        png(icon, f"app/{name}/app-icon-1024.png", 1024, 1024)
    # --- Web: solo el tema principal ---
    icon = square(t[MAIN], 0.70, bg=True)
    maskable = square(t[MAIN], 0.60, bg=True)
    write("web/maskable-icon.svg", maskable)
    png(maskable, "web/icon-maskable-512.png", 512, 512)
    png(icon, "web/icon-192.png", 192, 192)
    png(icon, "web/icon-512.png", 512, 512)
    png(icon, "web/apple-touch-icon.png", 180, 180)
    fav = square(t[MAIN], 0.88, bg=True, rx=(W / 0.88) * 0.22)
    write("web/favicon.svg", fav)
    for n in (16, 32, 48):
        png(fav, f"web/favicon-{n}.png", n, n)
    Image.open(ROOT / "web/favicon-48.png").convert("RGBA").save(
        ROOT / "web/favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)]
    )
    # --- Logos con nombre, fondo transparente ---
    for name in t:
        for layout, w in (("stacked", 1024), ("horizontal", 1600)):
            frag, bb = lockup(t[name], layout)
            s, ar = fit(frag, bb, t[name], fill=0.92)
            write(f"logo/with-text/raccoontail-{layout}-{name}.svg", s)
            png(s, f"logo/with-text/png/raccoontail-{layout}-{name}-{w}.png", w, round(w / ar))
    for layout in ("stacked", "horizontal"):
        write(f"logo/with-text/raccoontail-{layout}.svg", (ROOT / f"logo/with-text/raccoontail-{layout}-{MAIN}.svg").read_text())
    # --- Imagen para redes (tema principal, claro y oscuro) ---
    for name, tag in ((MAIN, "light"), (MAIN_DARK, "dark")):
        frag, bb = lockup(t[name], "stacked")
        s, _ = fit(frag, bb, t[name], aspect=1200 / 630, fill=0.74, bg=True)
        png(s, f"web/og-image-{tag}-1200x630.png", 1200, 630)
    # --- Portadas del repo, una por tema de color: logo apilado con nombre ---
    for name in COLOR_THEMES:
        frag, bb = lockup(t[name], "stacked")
        s, _ = fit(frag, bb, t[name], aspect=2, fill=0.74, bg=True)
        write(f"repo/hero-{name}.svg", s)
        png(s, f"repo/hero-{name}-1280x640.png", 1280, 640)
        frag, bb = lockup(t[name], "horizontal")
        s, _ = fit(frag, bb, t[name], aspect=4, fill=0.7, bg=True)
        write(f"repo/banner-{name}.svg", s)
        png(s, f"repo/banner-{name}-1280x320.png", 1280, 320)
    # --- Paleta ---
    names = {"bg": "background", "sil": "paper", "pb": "page-back", "cover": "cover",
             "spine": "spine", "td": "ink", "marks": "marks"}
    tokens = {n: {names[k]: v for k, v in t[n].items() if k in names and k != "marks"} for n in COLOR_THEMES}
    (ROOT / "colors").mkdir(exist_ok=True)
    (ROOT / "colors/palette.json").write_text(json.dumps({"main": MAIN, "themes": tokens}, indent=2) + "\n")
    css = ["/* Paleta de marca de RaccoonTail. Generada por tools/build_brand.py */",
           f"/* Por defecto: {MAIN}; con modo oscuro del sistema: {MAIN_DARK}. */", ":root {"]
    css += [f"  --rt-{k}: {v};" for k, v in tokens[MAIN].items()]
    css += ["}", "", "@media (prefers-color-scheme: dark) {", "  :root {"]
    css += [f"    --rt-{k}: {v};" for k, v in tokens[MAIN_DARK].items()]
    css += ["  }", "}", ""]
    for n in COLOR_THEMES:
        css += [f'[data-theme="{n}"] {{'] + [f"  --rt-{k}: {v};" for k, v in tokens[n].items()] + ["}", ""]
    (ROOT / "colors/palette.css").write_text("\n".join(css))
    # --- Icono adaptable de la app de Android ---
    android_icons()


if __name__ == "__main__":
    main()
