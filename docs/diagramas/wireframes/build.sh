#!/usr/bin/env bash
# Genera los wireframes PNG a partir de las fuentes HTML de fuente/.
# Uso, desde esta carpeta: ./build.sh (todas) o ./build.sh 07 (solo las que empiezan por 07).
# Necesita Chromium sin ventana: el de la variable CHROME, el que instala Playwright o el del sistema.
# El tamaño de cada imagen sale de la regla @page de su HTML.
set -euo pipefail

cd "$(dirname "$0")"

chrome="${CHROME:-}"
if [[ -z "$chrome" ]]; then
  chrome="$(ls -d "$HOME"/.cache/ms-playwright/chromium_headless_shell-*/chrome-headless-shell-*/chrome-headless-shell 2>/dev/null | tail -n 1 || true)"
fi
if [[ -z "$chrome" ]]; then
  chrome="$(command -v chromium || command -v chromium-browser || command -v google-chrome || true)"
fi
if [[ -z "$chrome" ]]; then
  echo "No se encontró Chromium. Define CHROME con la ruta del ejecutable." >&2
  exit 1
fi

for html in fuente/"${1:-}"*.html; do
  name="$(basename "$html" .html)"
  size="$(grep -oE 'size: [0-9]+px [0-9]+px' "$html" | head -n 1 | grep -oE '[0-9]+' | paste -sd, -)"
  if [[ -z "$size" ]]; then
    echo "Falta la regla @page con el tamaño en $html" >&2
    exit 1
  fi
  "$chrome" --headless --no-sandbox --disable-gpu --hide-scrollbars \
    --force-device-scale-factor=2 --window-size="$size" --virtual-time-budget=5000 \
    --screenshot="$PWD/$name.png" "file://$PWD/$html" 2>/dev/null
  echo "Generado $name.png ($size)"
done
