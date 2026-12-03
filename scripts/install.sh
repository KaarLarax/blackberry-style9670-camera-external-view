#!/usr/bin/env bash
# Instala build/Camara9670.cod en el telefono por USB con bjavaloader (Barry) dentro de Docker.
# Uso: scripts/install.sh          -> instala
#      scripts/install.sh eventlog -> descarga el registro y muestra solo las lineas de la app
set -euo pipefail
cd "$(dirname "$0")/.."
docker image inspect barry-9670 >/dev/null 2>&1 || docker build -t barry-9670 docker/barry

nodo() { lsusb -d 0fca: | sed -E 's/Bus ([0-9]+) Device ([0-9]+):.*/\/dev\/bus\/usb\/\1\/\2/' | head -1; }
B() { docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges --read-only --device "$(nodo)" "$@"; }
[ -n "$(nodo)" ] || { echo "No se detecta un BlackBerry por USB (vendor 0fca)" >&2; exit 1; }

if [ "${1:-}" = eventlog ]; then
  B barry-9670 timeout 120 bjavaloader eventlog | grep -a 'C9670'
  exit 0
fi

[ -f build/Camara9670.cod ] || { echo "Primero ejecuta scripts/build.sh" >&2; exit 1; }

# Borra la version anterior; si la app esta abierta hay que forzar y el telefono se reinicia.
B barry-9670 timeout 120 bjavaloader erase Camara9670 2>&1 | tail -1 || true
if B barry-9670 timeout 60 bjavaloader dir 2>/dev/null | grep -q Camara9670; then
  echo "La app esta en uso: forzando borrado (el telefono se reiniciara)"
  B barry-9670 timeout 120 bjavaloader -f erase Camara9670 2>&1 | tail -1
fi
for _ in $(seq 1 40); do
  sleep 6
  [ -n "$(nodo)" ] && B barry-9670 timeout 30 bjavaloader deviceinfo >/dev/null 2>&1 && break
done
B -v "$PWD/build:/w:ro" barry-9670 timeout 120 bjavaloader load /w/Camara9670.cod
echo "Instalada. Para ver el registro de la app: scripts/install.sh eventlog"
