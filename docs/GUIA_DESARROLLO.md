# Guía de desarrollo

**Español** · [English](DEVELOPMENT_GUIDE.en.md)

Todo lo necesario para pasar de un clon vacío a la app corriendo en el teléfono, y para empezar a modificar el código.

## 1. Qué trae el proyecto y qué no

| Incluido en el repo | Lo pones tú |
|---|---|
| Código de la app (`app/src/Camara9670.java`) y su descriptor (`app/Camara9670.rapc`) | El instalador **BlackBerry_JDE_6.0.0.exe**: es de RIM y no se puede redistribuir |
| Parche del SDK (`tools/patch_sdk.py`) | Un **BlackBerry Style 9670** con OS 6 y cable USB |
| Dockerfiles: compilador con Java 6 y wine (`docker/jde`) e instalador USB (`docker/barry`) | Docker y Python 3 en Linux |
| Scripts: extraer el SDK, compilar e instalar (`scripts/`) | |

No hace falta instalar Java 6, wine ni Barry en tu sistema: todo corre dentro de Docker.

## 2. Requisitos

| Requisito | Para qué | Comprobar |
|---|---|---|
| Linux x86_64 | Docker y wine de 32 bits | `uname -m` → `x86_64` |
| Docker | Contenedores de compilación e instalación | `docker run --rm hello-world` |
| Python 3 | Extraer el SDK y parchar `net_rim_api.jar` | `python3 --version` |
| `lsusb` (paquete `usbutils`) | Encontrar el teléfono por USB | `lsusb -d 0fca:` |
| BlackBerry JDE 6.0.0 | `rapc.jar`, `preverify.exe`, `net_rim_api.jar` | Archivo `BlackBerry_JDE_6.0.0.exe` (~263 MB, ver abajo) |
| BlackBerry Style 9670, OS 6 | Probar la app | — |

### Conseguir el instalador del JDE

BlackBerry ya no lo ofrece. Internet Archive conserva una copia **idéntica** a la que se usó en este proyecto, en la colección [*Java for BlackBerry OS*](https://archive.org/details/java-for-blackberryos):

```bash
curl -L -o BlackBerry_JDE_6.0.0.exe \
  "https://archive.org/download/java-for-blackberryos/BlackBerry%20JDE/BlackBerry_JDE_6.0.0.exe"
sha256sum BlackBerry_JDE_6.0.0.exe
```

Comprueba que coincida antes de usarlo (263 180 888 bytes):

| Algoritmo | Valor |
|---|---|
| SHA-256 | `923aae80e2a12627f5cb9f6383798897051eae69789af3bd4b6d6a97895f7d73` |
| SHA-1 | `46a07d4da6e994aa007f1a5fff14ce29495a1e77` |

El software es de RIM/BlackBerry Ltd. y sigue sujeto a su licencia; este repositorio solo enlaza a la copia archivada y no la redistribuye.

## 3. Montarlo paso a paso

```bash
git clone https://github.com/KaarLarax/blackberry-style9670-camera-external-view.git
cd blackberry-style9670-camera-external-view

# 1. Extraer el SDK del instalador (construye la imagen jde-9670 la primera vez)
scripts/setup_sdk.sh BlackBerry_JDE_6.0.0.exe                  # -> jde-sdk/
export JDE_SDK=$PWD/jde-sdk

# 2. Compilar
scripts/build.sh                                               # -> build/Camara9670.cod

# 3. Conectar el teléfono por USB e instalar (construye la imagen barry-9670 la primera vez)
scripts/install.sh

# 4. Ver el registro de la app
scripts/install.sh eventlog
```

`jde-sdk/` y `build/` están en `.gitignore`: nunca se suben.

### Qué hace cada script

- **`setup_sdk.sh`**: el `.exe` es un instalador MSI que trae un `.cab` incrustado. El script busca la firma `MSCF`, recorta el `.cab` a su tamaño exacto (`build/jde.cab`) y saca con `cabextract` solo `rapc.jar`, `preverify.exe` y `net_rim_api.jar`. Con `TODO=1` extrae el SDK completo (~550 MB, con javadoc HTML y ejemplos `.java`, útiles como referencia).
- **`build.sh`**:
  1. Genera `build/sdk-mod/net_rim_api.jar` con `tools/patch_sdk.py`, que agrega la declaración de `setForSecondaryDisplay`.
  2. Copia `app/` a `build/app/` y ejecuta `rapc` dentro del contenedor `jde-9670`.
  3. Si `rapc` deja un `.csl`, la app usa una API firmada; el script falla y muestra qué firma pide.
- **`install.sh`**: borra la versión anterior (con `-f` si la app está abierta; el teléfono se reinicia), espera a que el teléfono vuelva y carga el `.cod`. Con `eventlog`, filtra las líneas `C9670` del registro.

## 4. Cómo funciona lo de wine

`rapc.jar` es Java, pero para preverificar las clases llama a `preverify.exe`, un binario de Windows de 32 bits. El contenedor `docker/jde` lo resuelve así:

- **Ubuntu 14.04 (trusty)**: la última versión con paquetes de **OpenJDK 6** y **wine 1.6**. `rapc` de 2010 no funciona bien con Java moderno.
- `dpkg --add-architecture i386` + `wine1.6-i386`, para ejecutar el `.exe` de 32 bits.
- `/usr/local/bin/preverify` es [`docker/jde/preverify.sh`](../docker/jde/preverify.sh). `rapc` cree que llama a un `preverify` nativo; el script:
  1. Crea un `WINEPREFIX` desechable en `/tmp/home/wine` (32 bits, sin mensajes de depuración).
  2. Convierte cada argumento con rutas Unix (`/w/src:/m/api.jar`) a rutas de wine (`Z:\w\src;Z:\m\api.jar`).
  3. Ejecuta `wine /sdk/preverify.exe` con los argumentos traducidos y deja una copia de la llamada en `/tmp/preverify.log`.

Los avisos como `X server`, `no driver` o `wine: created the configuration directory` son normales: no hay pantalla y no hace falta.

### Abrir una terminal dentro del contenedor

Para depurar a mano:

```bash
docker run --rm -it --network none --user "$(id -u):$(id -g)" \
  -v "$JDE_SDK:/sdk:ro" -v "$PWD/build/sdk-mod:/m:ro" -v "$PWD/build/app:/w" jde-9670 bash

# dentro:
cd /w
java -jar /sdk/rapc.jar import=/m/net_rim_api.jar codename=Camara9670 Camara9670.rapc src/Camara9670.java
cat /tmp/preverify.log      # cómo se llamó a preverify.exe
```

## 5. Empezar a editar el código

### Dónde está cada cosa en `Camara9670.java`

| Parte | Métodos |
|---|---|
| Arranque: pantalla externa, sensor de tapa, acelerómetro, hilo de repintado | constructor `Camara9670()` |
| Abrir y cerrar la cámara | `abrir()`, `cerrar()` |
| Capturar con la resolución predeterminada | `disparar()` → `getSnapshot(null)` |
| Tomar, guardar y avisar | `disparar()`, `escribir()`, `avisarFoto()` |
| Girar y escalar la foto | `posicion()`, `mostrar()`, `dibujar()`, `corregir()` |
| Rearmar al abrir la tapa | `onSensorUpdate()` |
| Botones (lateral 850, volumen 851/852) | `mediaAction()`, `P.keyDown()` |
| Interfaz | clase interna `P` (`FullScreen`) |
| Registro | `log()` → *eventlog* con el prefijo `C9670` |

### Reglas del lenguaje (CLDC 1.1 / Java ME)

El teléfono corre una JVM de Java ME, cercana a **Java 1.3**. Sin esto, `rapc` falla con errores poco claros:

- **No hay** genéricos, *autoboxing*, `for (x : lista)`, `enum`, anotaciones ni `String.format`.
- **No hay** `String.split`, `ArrayList` ni `HashMap`: usa `java.util.Vector` y `Hashtable` si necesitas esas estructuras.
- Las clases anónimas sí funcionan; la app las usa para hilos (`new Thread() { … }`) y para `invokeLater`.
- **Nunca bloquees el hilo de la UI**: la cámara, los archivos y el procesamiento de imágenes van en un `Thread` aparte. Para tocar la interfaz desde otro hilo, usa `invokeLater` o `invokeAndWait`.

### Regla de oro: nada de APIs firmadas

Antes de usar una clase nueva, búscala en el javadoc del SDK (`TODO=1 scripts/setup_sdk.sh …`, archivo `<Clase>.html`). Si menciona *signed*, *RIM Runtime API* o *controlled API*, el teléfono rechazará la app. `build.sh` lo detecta al compilar: si genera un `.csl`, quita esa API.

`net.rim.device.internal.*` y `net.rim.device.apps.internal.*` **siempre** piden firma.

### Autocompletado en el IDE

En IntelliJ IDEA, VS Code u otro IDE, agrega `build/sdk-mod/net_rim_api.jar` como **única** biblioteca (debe ser la parchada, para que reconozca `setForSecondaryDisplay`). Desactiva el JDK del proyecto o pon el nivel de lenguaje más bajo disponible: el IDE sirve para navegar y autocompletar, pero quien manda es `rapc`.

### Ciclo de trabajo

```bash
# editar app/src/Camara9670.java
scripts/build.sh && scripts/install.sh
# probar en el teléfono, con el USB conectado
scripts/install.sh eventlog
```

Para depurar, agrega `log("lo que quieras " + valor);` y míralo con `eventlog`. En el teléfono también puedes ver el registro: en la pantalla de inicio, mantén **Alt** y escribe **L G L G**.

### Cambiar el nombre o crear otra app

El nombre del módulo aparece en tres lugares que deben coincidir: `codename=` en `scripts/build.sh`, `MIDlet-1`/`MIDlet-Name`/`MIDlet-Jar-URL` en el `.rapc`, y la clase pública del `.java`. Cambia también el `GUID` del `EventLogger` para que el registro no se mezcle.

## 6. Problemas comunes

| Síntoma | Causa y solución |
|---|---|
| `docker build` de `jde-9670` o `barry-9670` falla en `apt-get` | Ubuntu 14.04 pudo pasar a `old-releases`. Agrega antes del `apt-get update` del Dockerfile: `RUN sed -i 's#http://archive.ubuntu.com#http://old-releases.ubuntu.com#' /etc/apt/sources.list` |
| `Define JDE_SDK=…` | Falta `export JDE_SDK=$PWD/jde-sdk` |
| `cannot find symbol setForSecondaryDisplay` | `rapc` usó el jar sin parchar. Borra `build/sdk-mod/` y vuelve a compilar |
| `AVISO: rapc pide firma` | Usaste una API firmada. El mensaje dice cuál (por ejemplo `RRT`, `0x33`) |
| `No se detecta un BlackBerry por USB` | Revisa el cable y `lsusb -d 0fca:`. Con el teléfono bloqueado o con contraseña, desbloquéalo |
| `install.sh` reinicia el teléfono | Es normal si la app estaba abierta: hay que forzar el borrado |
| La app abre pero no toma fotos | Revisa en el teléfono **Opciones → Seguridad → Permisos de aplicaciones** que la app pueda usar la cámara y los archivos |
| Foto nula con la tapa cerrada | Es el límite del hardware: una foto por cierre. Abre y cierra la tapa |
