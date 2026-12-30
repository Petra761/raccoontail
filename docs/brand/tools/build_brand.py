#!/usr/bin/env python3
"""Genera todos los archivos de marca de RaccoonTail a partir de logo_geometry.py.

Uso (desde la carpeta docs/brand/):
    python3 -m venv .venv && .venv/bin/pip install cairosvg pillow fonttools uharfbuzz skia-pathops
    .venv/bin/python tools/build_brand.py

Para una paleta nueva, agrega un tema a THEMES y vuelve a correr el script.
"""
import json
import pathlib
import io

import cairosvg
from PIL import Image

from logo_animation import POSES, STYLE, TOP, animate
from logo_geometry import MONO_PIECES, OUTLINE, PIECES

ROOT = pathlib.Path(__file__).resolve().parent.parent
BBOX = [582, 733, 3184, 3036]  # cuerpo (libro y cola)
FULL = [582, 733, 3414, 3036]  # cuerpo y rayitas de curiosidad; recorte de los logos sueltos
# Círculo más chico que encierra el cuerpo: centra los iconos, que Android y la web pueden recortar.
ICON_CX, ICON_CY, ICON_R = 1900, 1850, 1404
CX = (BBOX[0] + BBOX[2]) / 2
CY = (BBOX[1] + BBOX[3]) / 2
FW = FULL[2] - FULL[0]
FH = FULL[3] - FULL[1]
FCX = (FULL[0] + FULL[2]) / 2
FCY = (FULL[1] + FULL[3]) / 2

# Orden de pintado, de atrás hacia adelante. Cada grupo lleva su nombre como id en el SVG,
# y el segundo valor es el color del tema que usa cada pieza:
# sil = crema (páginas delanteras y anillos), pb = páginas traseras, cover = tapas, spine = lomo,
# td = cola oscura, outline = borde de la cola (None = sin borde), marks = rayitas de curiosidad.
GROUPS = [
    ("pages-back", [("page-back-left", "pb"), ("page-back-right", "pb")]),
    ("tail", [("tail-outline", "outline"), ("tail-rings", "sil"), ("tail-stripes", "td")]),
    ("pages-front", [("page-front-left", "sil"), ("page-front-right", "sil")]),
    ("cover", [("cover-left", "cover"), ("cover-right", "cover")]),
    ("spine-group", [("spine", "spine")]),
    ("marks", [("mark-top", "marks"), ("mark-bottom", "marks")]),
]
THEMES = {
    # Tema principal de la primera versión (opción C, azul tinta).
    "tinta": {
        "bg": "#E6ECF4", "sil": "#F7F2EA", "pb": "#E3D3BE",
        "cover": "#3E5C8E", "spine": "#2C4470", "td": "#2B2F3E", "marks": "#3E5C8E",
        "t1": "#2B2F3E", "t2": "#3E5C8E",
    },
    "tinta-dark": {
        "bg": "#141A26", "sil": "#F7F2EA", "pb": "#E3D3BE",
        "cover": "#5B8DEB", "spine": "#3A66C2", "td": "#2B3350", "marks": "#5B8DEB",
        "t1": "#F7F2EA", "t2": "#5B8DEB", "outline": "#F7F2EA",
    },
    # Variante de tema: violeta (opción D).
    "violeta": {
        "bg": "#ECE8F5", "sil": "#F8F3EE", "pb": "#E5D5C9",
        "cover": "#6C52A3", "spine": "#50397F", "td": "#2E2840", "marks": "#6C52A3",
        "t1": "#2E2840", "t2": "#6C52A3",
    },
    "violeta-dark": {
        "bg": "#1A1626", "sil": "#F8F3EE", "pb": "#E5D5C9",
        "cover": "#9B7BF0", "spine": "#7450CC", "td": "#352B52", "marks": "#9B7BF0",
        "t1": "#F8F3EE", "t2": "#9B7BF0", "outline": "#F8F3EE",
    },
    # Variante de tema: sakura (la primera paleta).
    "sakura": {
        "bg": "#FDE3E9", "sil": "#FDF0E9", "pb": "#F6CDBD",
        "cover": "#CD5F80", "spine": "#B7466A", "td": "#4D3343", "marks": "#CD5F80",
        "t1": "#4D3343", "t2": "#CD5F80",
    },
    "sakura-dark": {
        "bg": "#1E1620", "sil": "#FDF0E9", "pb": "#F6CDBD",
        "cover": "#F0668F", "spine": "#C23F6B", "td": "#46304A", "marks": "#F0668F",
        "t1": "#FDF0E9", "t2": "#F0668F", "outline": "#FDF0E9",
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

# Colores propios del icono en los temas claros: fondo y tapas más vivos, para que se
# distinga en la pantalla del celular. Los iconos oscuros usan los colores de su tema.
ICONS = {
    "tinta": {"bg": "#8DB8F5", "cover": "#3565B8", "spine": "#24488C", "td": "#232738"},
    "violeta": {"bg": "#C3AFF7", "cover": "#6440B8", "spine": "#482A8C", "td": "#2A2340"},
    "sakura": {"bg": "#F9AFC3", "cover": "#C23A66", "spine": "#96264B", "td": "#43293A"},
}


def icon_theme(name):
    return {**THEMES[name], **ICONS.get(name, {})}


def pieces_of(theme):
    """Las piezas que usa el tema: los de una tinta (sin crema) llevan las suyas, ya recortadas."""
    return MONO_PIECES if theme["sil"] is None else PIECES


def logo_group(theme, marks=True, animated=False):
    pieces = pieces_of(theme)
    out = [STYLE] if animated else []
    for group, parts in GROUPS:
        if group == "marks" and not marks:
            continue
        paths = "".join(
            f'<path id="{piece}" fill="{theme[role]}" d="{pieces[piece]}"/>'
            for piece, role in parts
            if theme.get(role) and piece in pieces
        )
        if paths:
            out.append(f'<g id="{group}">{animate(group, theme, paths) if animated else paths}</g>')
    return "".join(out)


def svg(theme, vb_w, vb_h, bg=False, rx=0, px_w=None, px_h=None, desc="Logo de RaccoonTail", cx=None, cy=None, marks=True, animated=False):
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
        f'role="img"><title>{desc}</title>{rect}{logo_group(theme, marks, animated)}</svg>'
    )


def icon(theme, circle, **kw):
    """Icono cuadrado, sin rayitas; el logo cabe en un círculo que mide `circle` del lado."""
    side = 2 * ICON_R / circle
    return svg(theme, side, side, bg=True, cx=ICON_CX, cy=ICON_CY, marks=False, **kw)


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


def lockup(theme, layout, animated=False):
    """Símbolo y nombre juntos. Devuelve (fragmento SVG, (x0, y0, x1, y1))."""
    (d1, d2), _ = _text_geometry()
    bbox, (tx, ty, s) = lockup_layout(layout)
    c1, c2 = theme["t1"], theme["t2"]
    text = (
        f'<g transform="translate({tx:.1f} {ty:.1f}) scale({s:.5f})">'
        f'<path fill="{c1}" d="{d1}"/><path fill="{c2}" d="{d2}"/></g>'
    )
    return logo_group(theme, animated=animated) + text, bbox


def lockup_layout(layout):
    """Dónde va el nombre. Devuelve ((x0, y0, x1, y1) de todo, (x, y, escala) del nombre)."""
    _, (minx, miny, maxx, maxy) = _text_geometry()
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
    return bbox, (tx, ty, s)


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
# El logo animado lo usan varios módulos de la app: está en el de diseño.
ANDROID_DESIGN_RES = ROOT.parent.parent / "apps/android/design/src/main/res"


def android_vector(theme, comment):
    """Capa de icono adaptable de Android (108 dp) con el logo dentro de la zona segura.

    Android recorta el icono con la forma del celular y solo garantiza visible un círculo de
    66 dp en el centro: el logo, sin sus rayitas, lo ocupa justo.
    """
    side = 2 * ICON_R * 108 / 66
    x0, y0 = ICON_CX - side / 2, ICON_CY - side / 2
    pieces = pieces_of(theme)
    paths = "".join(
        f'\n    <path android:fillColor="{theme[role]}" android:pathData="{pieces[piece]}" />'
        for group, parts in GROUPS
        if group != "marks"
        for piece, role in parts
        if theme.get(role) and piece in pieces
    )
    return (
        f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment} Generado por docs/brand/tools/build_brand.py. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '  xmlns:tools="http://schemas.android.com/tools"\n'
        '  android:width="108dp"\n  android:height="108dp"\n'
        '  tools:ignore="VectorPath"\n'
        f'  android:viewportWidth="{side:.0f}"\n  android:viewportHeight="{side:.0f}">\n'
        f'  <group android:translateX="{-x0:.0f}" android:translateY="{-y0:.0f}">'
        + paths
        + "\n  </group>\n</vector>\n"
    )


def android_icons():
    """Capas del icono adaptable de la app de Android (tema principal y monocroma)."""
    ANDROID_RES.mkdir(parents=True, exist_ok=True)
    (ANDROID_RES / "ic_launcher_foreground.xml").write_text(
        android_vector(icon_theme(MAIN), f"Logo del icono de la app, tema {MAIN}.")
    )
    (ANDROID_RES / "ic_launcher_monochrome.xml").write_text(
        android_vector(THEMES["mono-white"], "Logo monocromo para los iconos temáticos de Android.")
    )


def android_lockup(theme, comment):
    """Logo con nombre, en horizontal, para la barra superior de la app. 32 dp de alto."""
    (d1, d2), _ = _text_geometry()
    (x0, y0, x1, y1), (tx, ty, s) = lockup_layout("horizontal")
    pieces = pieces_of(theme)
    drawing = [(theme[role], pieces[piece]) for _, parts in GROUPS for piece, role in parts
               if theme.get(role) and piece in pieces]
    paths = "".join(f'\n    <path android:fillColor="{color}" android:pathData="{d}" />' for color, d in drawing)
    text = "".join(
        f'\n      <path android:fillColor="{theme[role]}" android:pathData="{d}" />'
        for role, d in (("t1", d1), ("t2", d2))
    )
    width, height = x1 - x0, y1 - y0
    return (
        f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment} Generado por docs/brand/tools/build_brand.py. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '  xmlns:tools="http://schemas.android.com/tools"\n'
        f'  android:width="{32 * width / height:.0f}dp"\n  android:height="32dp"\n'
        '  tools:ignore="VectorPath"\n'
        f'  android:viewportWidth="{width:.0f}"\n  android:viewportHeight="{height:.0f}">\n'
        f'  <group android:translateX="{-x0:.0f}" android:translateY="{-y0:.0f}">'
        + paths
        + f'\n    <group android:translateX="{tx:.1f}" android:translateY="{ty:.1f}"'
        f' android:scaleX="{s:.5f}" android:scaleY="{s:.5f}">'
        + text
        + "\n    </group>\n  </group>\n</vector>\n"
    )


def android_lockups():
    """Logo con nombre de la app, para el tema claro y el oscuro del celular."""
    for name, folder in ((MAIN, "drawable"), (MAIN_DARK, "drawable-night")):
        path = ANDROID_RES.parent / folder / "ic_logo_horizontal.xml"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(android_lockup(THEMES[name], f"Logo con nombre, tema {name}."))


def android_animated_logo():
    """Trazados del logo animado para la app: las posturas de la cola y las piezas quietas.

    Los colores, los tiempos y las rayitas están en AnimatedLogo.kt, que es quien lo dibuja.
    """
    still = [piece for group, parts in GROUPS if group != "tail" for piece, _ in parts]
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<!-- Trazados del logo animado. Generado por docs/brand/tools/build_brand.py. -->",
        "<resources>",
    ]
    for piece in still:
        name = "logo_" + piece.replace("-", "_")
        lines.append(f'  <string name="{name}" translatable="false">{PIECES[piece]}</string>')
    for piece, poses in POSES.items():
        name = "logo_" + piece.replace("-", "_") + "_poses"
        lines.append(f'  <string-array name="{name}" translatable="false">')
        lines += [f"    <item>{pose}</item>" for pose in poses]
        lines.append("  </string-array>")
    lines.append("</resources>")
    (ANDROID_DESIGN_RES / "values/logo_paths.xml").write_text("\n".join(lines) + "\n")


def clean():
    import shutil
    for d in ("logo", "app", "web", "repo", "colors", "animated"):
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
    # --- Logo animado, con espacio arriba para la cola en vertical ---
    for name in COLOR_THEMES:
        top = TOP - OUTLINE
        s = svg(t[name], FW * pad, (FULL[3] - top) + FH * (pad - 1), cx=FCX, cy=(top + FULL[3]) / 2,
                desc="Logo animado de RaccoonTail", animated=True)
        write(f"animated/raccoontail-logo-{name}.svg", s)
    # --- Iconos de app, uno por tema de color ---
    for name in COLOR_THEMES:
        app_icon = icon(icon_theme(name), 0.82)
        write(f"app/{name}/app-icon-master.svg", app_icon)
        png(app_icon, f"app/{name}/app-icon-1024.png", 1024, 1024)
    # --- Web: solo el tema principal ---
    web_icon = icon(icon_theme(MAIN), 0.82)
    maskable = icon(icon_theme(MAIN), 0.78)  # la web garantiza un círculo del 80 %
    write("web/maskable-icon.svg", maskable)
    png(maskable, "web/icon-maskable-512.png", 512, 512)
    png(web_icon, "web/icon-192.png", 192, 192)
    png(web_icon, "web/icon-512.png", 512, 512)
    png(web_icon, "web/apple-touch-icon.png", 180, 180)
    fav = icon(icon_theme(MAIN), 0.94, rx=(2 * ICON_R / 0.94) * 0.22)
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
        frag, bb = lockup(t[name], "stacked", animated=True)
        s, _ = fit(frag, bb, t[name], aspect=2, fill=0.74, bg=True, desc="Logo animado de RaccoonTail")
        write(f"repo/hero-{name}-animated.svg", s)
        frag, bb = lockup(t[name], "horizontal")
        s, _ = fit(frag, bb, t[name], aspect=4, fill=0.7, bg=True)
        write(f"repo/banner-{name}.svg", s)
        png(s, f"repo/banner-{name}-1280x320.png", 1280, 320)
    # --- Paleta ---
    names = {"bg": "background", "sil": "paper", "pb": "page-back", "cover": "cover",
             "spine": "spine", "td": "ink"}
    tokens = {n: {names[k]: v for k, v in t[n].items() if k in names} for n in COLOR_THEMES}
    for n in COLOR_THEMES:
        if t[n].get("outline"):
            tokens[n]["tail-outline"] = t[n]["outline"]
        tokens[n]["icon-background"] = icon_theme(n)["bg"]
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
    # --- Logo con nombre de la app de Android ---
    android_lockups()
    # --- Logo animado de la app de Android ---
    android_animated_logo()


if __name__ == "__main__":
    main()
