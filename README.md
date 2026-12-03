# BlackBerry Style 9670 — Cámara con la tapa cerrada

<p align="center"><img src="docs/assets/logo.jpg" alt="Logo ilustrado de BlackBerry Style 9670" width="240"></p>

**Español** · [English](README.en.md)

App para el **BlackBerry Style 9670** (teléfono de tapa, BlackBerry OS 6) que **toma fotos con la tapa cerrada y las muestra en la pantalla externa**. El teléfono no trae esta función de fábrica.

<p align="center"><img src="docs/assets/camera-demo.gif" alt="Demostración de la cámara en el BlackBerry Style 9670" width="270"></p>

> Proyecto autodidacta de ingeniería inversa: cómo llegar a hardware de 2010 con solo las APIs públicas, sin las firmas de RIM, que ya no se pueden obtener.

## Meta

El 9670 tiene una cámara de 5 MP por fuera y una pantalla externa pequeña, pero con la tapa cerrada la pantalla externa solo muestra el reloj, la carátula del reproductor y las llamadas. La meta fue usar la cámara **sin abrir la tapa**, como un espejo o una cámara de bolsillo:

1. Disparar con un botón lateral y la tapa cerrada.
2. Ver la foto en la pantalla externa.
3. No usar APIs que exijan firma de RIM: el servicio de firmas cerró hace años y un `.cod` que las use **el teléfono lo rechaza**.

## Qué se logró

| Función | Estado |
|---|---|
| Interfaz de la app en la **pantalla externa** (`setForSecondaryDisplay`) | ✅ Funciona |
| **Foto con la tapa cerrada** con el botón lateral derecho (acción multimedia *play/pause*) o las teclas de conveniencia | ✅ Funciona |
| La foto se **guarda** en `/store/home/user/pictures/foto9670_<ms>.jpg` | ✅ Funciona |
| La foto se **muestra girada y escalada** en la pantalla externa | ✅ Funciona |
| **Rearme automático**: al abrir y volver a cerrar la tapa, la cámara queda lista para otra foto | ✅ Funciona |
| Giro según la **posición del teléfono** (acelerómetro) y corrección con **volumen ↑/↓** | 🧪 Implementado, en pruebas |
| Captura a la resolución predeterminada de la cámara | ✅ Funciona con la tapa cerrada |
| **Aviso al disparar**: vibración, clic del zumbador y destello del LED | 🧪 Implementado, en pruebas |
| **Visor en vivo** en la pantalla externa | ❌ No es posible sin firma (ver abajo) |

Todo se compila **sin `.csl`**, es decir, sin pedir ninguna firma, y se instala por USB desde Linux.

## Qué se modificó

La app usa solo APIs públicas. El único truco está en el **SDK**, no en el teléfono:

- **`UiApplication.setForSecondaryDisplay(boolean)`** existe en el sistema del teléfono, pero el `net_rim_api.jar` público del JDE 6.0 **no lo declara**, así que `rapc` no compila código que lo llame. [`tools/patch_sdk.py`](tools/patch_sdk.py) copia el jar y agrega solo la **declaración** del método al `.class` (constant pool + `protected native`). En el teléfono se enlaza con la implementación real y no pide firma.
- **Compilación en Linux**: `rapc` necesita Java 6 y `preverify.exe` (Windows). [`docker/jde`](docker/jde) arma un contenedor con OpenJDK 6 y wine, y [`preverify.sh`](docker/jde/preverify.sh) traduce las rutas Unix a `Z:\…` para wine.
- **Instalación en Linux**: [`docker/barry`](docker/barry) usa `bjavaloader` del proyecto [Barry](http://www.netdirect.ca/software/packages/barry/) para cargar el `.cod`, borrar la versión anterior y bajar el *eventlog*.

Lo que se descubrió en el teléfono y explica el diseño de la app:

- Con la tapa cerrada, `VideoControl.getSnapshot` da **una foto válida por cada cierre**; las siguientes salen nulas. Por eso la app **reabre la cámara cada vez que se abre la tapa** (`onSensorUpdate`, sensor `FLIP`).
- El botón lateral llega a la app como `MediaActionHandler.MEDIA_ACTION_PLAYPAUSE_TOGGLE` (850), y el volumen como 851/852, incluso con la tapa cerrada.
- El **visor de la cámara es una capa de hardware** que se dibuja sobre la pantalla principal y no llega a la externa. Las alternativas (`Camera.getViewfinderFrame`, `Display.screenshot`) exigen firmas de RIM (`0x33` y RRT) que el teléfono valida en el núcleo. Por eso la app muestra la **foto tomada**, no el visor en vivo.

El proceso completo, con cada sonda y lo que demostró, está en [`docs/BITACORA.md`](docs/BITACORA.md).

## Organización

```
.
├── app/
│   ├── Camara9670.rapc          # Descriptor del módulo (MIDlet, CLDC 1.1 / MIDP 2.0)
│   └── src/Camara9670.java      # La app completa
├── tools/patch_sdk.py           # Agrega setForSecondaryDisplay al net_rim_api.jar
├── docker/
│   ├── jde/                     # Java 6 + wine para rapc y preverify.exe
│   └── barry/                   # bjavaloader para instalar por USB
├── scripts/
│   ├── setup_sdk.sh             # Extrae rapc, preverify y net_rim_api del instalador del JDE
│   ├── build.sh                 # SDK parchado -> rapc -> build/Camara9670.cod
│   └── install.sh               # Borra la versión anterior e instala; "eventlog" baja el registro
├── docs/
│   ├── GUIA_DESARROLLO.md       # Requisitos, montaje, wine, edición del código, problemas comunes
│   └── BITACORA.md              # Experimentos, hallazgos y límites
├── CONTRIBUTING.md
└── LICENSE
```

## Uso

> La guía completa (requisitos, wine, cómo editar el código y problemas comunes) está en **[docs/GUIA_DESARROLLO.md](docs/GUIA_DESARROLLO.md)**.

### Requisitos

- Linux con **Docker** y **Python 3**.
- Un **BlackBerry Style 9670** con OS 6, conectado por USB.
- El instalador **BlackBerry_JDE_6.0.0.exe**. Por licencia, el SDK de RIM **no se incluye**; hay una copia verificada en [Internet Archive](https://archive.org/download/java-for-blackberryos/BlackBerry%20JDE/BlackBerry_JDE_6.0.0.exe) (hashes en la [guía](docs/GUIA_DESARROLLO.md#conseguir-el-instalador-del-jde)).

### Preparar el SDK y compilar

```bash
scripts/setup_sdk.sh /ruta/a/BlackBerry_JDE_6.0.0.exe   # -> jde-sdk/
export JDE_SDK=$PWD/jde-sdk
scripts/build.sh                                        # -> build/Camara9670.cod
```

### Instalar

```bash
scripts/install.sh          # si la app está abierta, el teléfono se reinicia
scripts/install.sh eventlog # muestra las líneas "C9670" del registro
```

### Usar la app

1. Ábrela **con la tapa abierta** y espera *"Cierra la tapa y pulsa el boton"*.
2. Cierra la tapa y pulsa el **botón lateral derecho**. La foto aparece en la pantalla externa.
3. Para otra foto, **abre y cierra la tapa** y vuelve a pulsar.
4. **Volumen ↑/↓** gira la foto 90° si no sale derecha. **Escape** sale de la app.

## Contribuir

Ver [CONTRIBUTING.md](CONTRIBUTING.md). Interesan sobre todo pruebas en otros 9670 o versiones de OS 6, y cualquier vía **sin firma** hacia el visor en vivo.

## Licencia

[MIT](LICENSE). BlackBerry, BlackBerry JDE y las APIs `net.rim.*` son de sus respectivos dueños. Este repositorio no distribuye nada de RIM.
