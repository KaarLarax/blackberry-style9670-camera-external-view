#!/usr/bin/env bash
# Compila app/ -> build/Camara9670.cod con rapc dentro de Docker (Java 6 + wine para preverify.exe).
# Requiere JDE_SDK apuntando a la carpeta extraida del BlackBerry JDE 6.0 (rapc.jar, preverify.exe, net_rim_api.jar).
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JDE_SDK:?Define JDE_SDK=/ruta/al/jde-sdk (ver README)}"
JDE_SDK=$(cd "$JDE_SDK" && pwd)
for f in rapc.jar preverify.exe net_rim_api.jar; do
  [ -f "$JDE_SDK/$f" ] || { echo "Falta $JDE_SDK/$f" >&2; exit 1; }
done

# 1. SDK parchado: declara UiApplication.setForSecondaryDisplay(boolean).
mkdir -p build/sdk-mod
[ -f build/sdk-mod/net_rim_api.jar ] || python3 -I tools/patch_sdk.py "$JDE_SDK/net_rim_api.jar" build/sdk-mod/net_rim_api.jar

# 2. Imagen con Java 6 y wine.
docker image inspect jde-9670 >/dev/null 2>&1 || docker build -t jde-9670 docker/jde

# 3. Compilar en una copia, para no ensuciar app/.
mkdir -p build/app/src
rm -f build/app/Camara9670.cod build/app/Camara9670.csl build/app/Camara9670.cso
cp app/Camara9670.rapc build/app/
cp app/src/Camara9670.java build/app/src/
docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges --user "$(id -u):$(id -g)" \
  -v "$JDE_SDK:/sdk:ro" -v "$PWD/build/sdk-mod:/m:ro" -v "$PWD/build/app:/w" jde-9670 \
  sh -c "cd /w && timeout 150 java -jar /sdk/rapc.jar import=/m/net_rim_api.jar codename=Camara9670 Camara9670.rapc src/Camara9670.java"

# 4. Si rapc genera .csl, el modulo usa APIs firmadas y el telefono lo rechazaria.
if [ -f build/app/Camara9670.csl ]; then
  echo "AVISO: rapc pide firma (Camara9670.csl). El telefono rechazara el modulo:" >&2
  cat build/app/Camara9670.csl >&2
  exit 1
fi
cp build/app/Camara9670.cod build/
echo "Listo: build/Camara9670.cod (no requiere firma)"
