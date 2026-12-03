#!/usr/bin/env bash
# Prepara las imagenes del README en docs/assets/.
#   scripts/media.sh gif  <video> <nombre.gif> [inicio_seg] [duracion_seg] [ancho_px]
#   scripts/media.sh foto <imagen> <nombre.jpg> [ancho_max_px]
# gif:  ffmpeg con paleta optimizada + gifsicle (dentro de Docker), 12 fps, sin audio.
# foto: endereza segun EXIF, reduce y guarda SIN metadatos (quita GPS, modelo, fecha).
set -euo pipefail
uso() { sed -n 2,6p "$0" >&2; exit 1; }
[ $# -ge 3 ] || uso
MODO=$1; ENT=$(realpath "$2"); cd "$(dirname "$0")/.."
mkdir -p docs/assets; SAL=docs/assets/$(basename "$3")

case "$MODO" in
gif)
  INI=${4:-0}; DUR=${5:-12}; ANCHO=${6:-420}
  docker image inspect media-9670 >/dev/null 2>&1 || docker build -t media-9670 docker/media
  docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges --user "$(id -u):$(id -g)" \
    -v "$(dirname "$ENT"):/in:ro" -v "$PWD/docs/assets:/out" media-9670 sh -c "
      ffmpeg -v error -y -ss $INI -t $DUR -i \"/in/$(basename "$ENT")\" -an \
        -vf 'fps=12,scale=$ANCHO:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=128:stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle' \
        /tmp/g.gif &&
      gifsicle -O3 --lossy=40 /tmp/g.gif -o \"/out/$(basename "$SAL")\""
  ;;
foto)
  ANCHO=${4:-900}
  python3 -I - "$ENT" "$SAL" "$ANCHO" <<'E'
import sys
from PIL import Image, ImageOps
src, dst, w = sys.argv[1], sys.argv[2], int(sys.argv[3])
im = ImageOps.exif_transpose(Image.open(src)).convert('RGB')
im.thumbnail((w, w * 4), Image.LANCZOS)
im.save(dst, 'JPEG', quality=82, optimize=True, progressive=True)   # sin exif=: no se copian metadatos
E
  ;;
*) uso ;;
esac
printf '%s  %s KB\n' "$SAL" "$(( $(stat -c %s "$SAL") / 1024 ))"
