#!/usr/bin/env bash
# Extrae del instalador BlackBerry_JDE_6.0.0.exe los archivos que necesita scripts/build.sh.
# El .exe es un instalador MSI con un .cab incrustado; el .cab trae los archivos del SDK "planos".
# Uso: scripts/setup_sdk.sh BlackBerry_JDE_6.0.0.exe [carpeta_destino]   (por defecto: jde-sdk/)
#      TODO=1 scripts/setup_sdk.sh ...   -> extrae el SDK completo (~550 MB, incluye javadoc y ejemplos)
set -euo pipefail
EXE=$(realpath "${1:?Uso: scripts/setup_sdk.sh BlackBerry_JDE_6.0.0.exe [destino]}")
if [ -n "${2:-}" ]; then mkdir -p "$2"; DEST=$(realpath "$2"); fi
cd "$(dirname "$0")/.."
DEST=${DEST:-$PWD/jde-sdk}
mkdir -p "$DEST" build

# 1. Recortar el .cab: empieza en la primera firma "MSCF".
python3 -I - "$EXE" build/jde.cab <<'E'
import struct, sys
src, dst = sys.argv[1], sys.argv[2]
d = open(src, 'rb').read()
i = d.find(b'MSCF\0\0\0\0')
if i < 0: sys.exit('No se encontro un .cab dentro de ' + src)
n = struct.unpack_from('<I', d, i + 8)[0]          # cbCabinet: tamanio total del .cab
open(dst, 'wb').write(d[i:i + n])
print('cab de', n, 'bytes en el offset', i)
E

# 2. Extraer con cabextract (viene en la imagen jde-9670). cabextract acepta un solo -F por llamada.
docker image inspect jde-9670 >/dev/null 2>&1 || docker build -t jde-9670 docker/jde
cab() { docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges --user "$(id -u):$(id -g)" \
  -v "$PWD/build:/b:ro" -v "$DEST:/o" jde-9670 cabextract -q -d /o "$@" /b/jde.cab; }
if [ "${TODO:-0}" = 1 ]; then cab
else for f in rapc.jar preverify.exe net_rim_api.jar; do cab -F "$f"; done; fi

for f in rapc.jar preverify.exe net_rim_api.jar; do
  [ -f "$DEST/$f" ] || { echo "No se extrajo $f" >&2; exit 1; }
done
echo "SDK listo en $DEST"
echo "Ahora: export JDE_SDK=$DEST && scripts/build.sh"
