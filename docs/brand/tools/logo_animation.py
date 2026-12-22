"""Animación del logo: la cola va de un lado al otro y vuelve por el mismo camino.

Las posturas de la cola están en tail_poses.json: 13 dibujos, del logo quieto (el primero) a la
cola del otro lado (el último). Salen de ajustar las formas del logo a cada cuadro de
source/logo-animated-reference.gif. Entre postura y postura el movimiento sigue
una curva, para que la cola no cambie de velocidad de golpe.
El libro no se mueve y los colores los pone el tema.
"""
import hashlib
import json
import pathlib
import re

from logo_geometry import OUTLINE, PIECES, RING_BOTTOM, RING_TOP, TAIL

SECONDS = 3  # lo que dura una ida y vuelta
STEPS = 24  # cuadros de la referencia desde el logo quieto hasta el otro lado
TOP = 352  # punto más alto al que llega la cola (en el logo quieto es 733)

# Cada rayita sale disparada desde su punta interior: se apaga y vuelve a crecer desde ahí.
# Por cada una: su punta interior y sus momentos (cuadro, opacidad, tamaño, desplazamiento).
MARKS = {
    "mark-top": ((3052, 1375), [
        (0, 1, 1, (0, 0)), (7, 1, 1, (0, 0)), (10.5, 0, 1, (0, 0)), (10.6, 0, 0.3, (0, 0)),
        (11.5, 1, 0.4, (0, 0)), (17, 1, 1, (0, 0)), (19, 1, 1.05, (0, 0)), (22, 1, 1, (0, 0)), (24, 1, 1, (0, 0)),
    ]),
    "mark-bottom": ((3140, 1475), [
        (0, 1, 1, (0, 0)), (8, 1, 1, (0, 0)), (12, 0.8, 1, (75, -35)), (14.9, 0, 1, (80, -37)),
        (15, 0, 0.1, (0, 0)), (16, 1, 0.25, (0, 0)), (20, 1, 0.75, (0, 0)), (24, 1, 1, (0, 0)),
    ]),
}

STYLE = (
    "<style>.still{display:none}"
    "@media (prefers-reduced-motion:reduce){.motion{display:none}.still{display:inline}}</style>"
)


def _load_poses():
    data = json.loads((pathlib.Path(__file__).parent / "tail_poses.json").read_text())
    if data["drawn_for"] != hashlib.sha256((TAIL + RING_TOP + RING_BOTTOM).encode()).hexdigest():
        raise SystemExit("La cola de logo_geometry.py cambió: hay que rehacer las posturas de tail_poses.json.")
    return data["poses"]


POSES = _load_poses()


def _smooth(poses):
    """Las posturas con otra intercalada entre cada dos, sobre una curva que pasa por todas.

    El navegador une las posturas en línea recta: con pocas, se nota un tirón en cada una.
    Es la curva de Catmull-Rom, la misma que usa AnimatedLogo.kt en la app.
    """
    points = [[float(n) for n in re.findall(r"-?[\d.]+", pose)] for pose in poses]
    shape = re.sub(r"-?[\d.]+", "{}", poses[0])
    last = len(points) - 1
    out = []
    for i in range(last):
        # Antes de la primera y después de la última, la cola vuelve sobre sus pasos.
        before, start, end, after = points[abs(i - 1)], points[i], points[i + 1], points[last - abs(last - i - 2)]
        for t in (0, 0.5):
            out.append(shape.format(*(f"{_curve(*p, t):.0f}" for p in zip(before, start, end, after))))
    return out + [poses[-1]]


def _curve(before, start, end, after, t):
    """El valor en `t` (de 0 a 1) entre `start` y `end`, según hacia dónde iba y hacia dónde va."""
    speed_start, speed_end = (end - before) / 2, (after - start) / 2
    return (
        start
        + speed_start * t
        + (3 * (end - start) - 2 * speed_start - speed_end) * t**2
        + (2 * (start - end) + speed_start + speed_end) * t**3
    )


def _round_trip(values):
    """Ida y vuelta: 1 2 3 -> 1 2 3 2 1. Así el bucle no tiene corte."""
    return values + values[-2::-1]


def _tail_piece(piece, fill, stroke=""):
    values = ";".join(_round_trip(_smooth(POSES[piece])))
    return (
        f'<path fill="{fill}"{stroke} d="{POSES[piece][0]}">'
        f'<animate attributeName="d" dur="{SECONDS}s" repeatCount="indefinite" values="{values}"/></path>'
    )


def _tail(theme):
    outline = ""
    if theme.get("outline"):
        # La silueta con un trazo del doble del borde: la mitad de adentro queda tapada.
        stroke = f' stroke="{theme["outline"]}" stroke-width="{OUTLINE * 2}" stroke-linejoin="round"'
        outline = _tail_piece("tail", theme["outline"], stroke)
    return outline + _tail_piece("tail-rings", theme["sil"]) + _tail_piece("tail-stripes", theme["td"])


def _mark(piece, theme):
    (x, y), moments = MARKS[piece]
    times = [m[0] / (2 * STEPS) for m in moments]
    times = ";".join(f"{t:.4f}" for t in times + [1 - t for t in times[-2::-1]])

    def values(text):
        return ";".join(_round_trip([text(m) for m in moments]))

    common = f'dur="{SECONDS}s" repeatCount="indefinite" keyTimes="{times}"'
    move = values(lambda m: f"{x + m[3][0]} {y + m[3][1]}")
    return (
        f'<g transform="translate({x} {y})">'
        f'<animateTransform attributeName="transform" type="translate" {common} values="{move}"/>'
        f'<g><animateTransform attributeName="transform" type="scale" {common} values="{values(lambda m: str(m[2]))}"/>'
        f'<path fill="{theme["marks"]}" transform="translate({-x} {-y})" d="{PIECES[piece]}">'
        f'<animate attributeName="opacity" {common} values="{values(lambda m: str(m[1]))}"/></path></g></g>'
    )


def animate(piece_group, theme, still):
    """Un grupo del logo con su versión en movimiento y su versión quieta (`still`).

    El navegador muestra una sola: la quieta si la persona pidió reducir el movimiento.
    """
    if piece_group == "tail":
        moving = _tail(theme)
    elif piece_group == "marks":
        moving = "".join(_mark(piece, theme) for piece in MARKS)
    else:
        return still
    return f'<g class="motion">{moving}</g><g class="still">{still}</g>'
