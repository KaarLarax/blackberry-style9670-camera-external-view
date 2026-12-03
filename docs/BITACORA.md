# Bitácora del proyecto

**Español** · [English](PROJECT_LOG.en.md)

Cómo se llegó a `Camara9670`. Cada «sonda» fue una app desechable que medía **una sola cosa** en el teléfono real y la escribía en el *eventlog* (`bjavaloader eventlog`). Las sondas no se incluyen en el repositorio: aquí queda solo lo que demostraron.

## 1. Montar la cadena de herramientas en Linux

- `rapc.jar` corre en Java, pero llama a `preverify.exe`. Se resolvió con un contenedor **Ubuntu 14.04 + OpenJDK 6 + wine 1.6** y un *wrapper* que convierte rutas Unix a `Z:\…` (`docker/jde`).
- Para instalar se usó **Barry** (`bjavaloader`) en otro contenedor con acceso solo al nodo USB del teléfono (`docker/barry`).
- Primera prueba: una app «Hola» compilada e instalada sin firma.

## 2. Sondas

| Sonda | Qué midió | Hallazgo |
|---|---|---|
| Sonda (1) | Eventos de la tapa y de las teclas; foto 4 s después de cerrar | El sensor `FLIP` y las teclas laterales llegan a la app con la tapa cerrada |
| Sonda 2, 3 | Fotos con la tapa cerrada: cámara ya abierta, cámara reabierta, `SnapshotControl` | `SnapshotControl` pide firma; la Sonda 3 repite la prueba solo con APIs públicas |
| Sonda 4 | Ráfaga desde el cierre, otra codificación, grabación de video | Con la tapa cerrada, solo la primera foto sale bien |
| Sonda 5 – 5h | Abrir la interfaz en la pantalla secundaria y poner ahí el visor | `setForSecondaryDisplay(true)` dibuja la app afuera. El SDK no lo declara, así que hubo que parcharlo (`tools/patch_sdk.py`). El visor no aparece afuera |
| Sonda 6, 6b | Disparo con la acción multimedia 850 y reapertura de la cámara al cerrar | El botón lateral derecho llega como `PLAYPAUSE_TOGGLE` (850) |
| Sonda 7 | Cámara abierta antes de cerrar y nunca reabierta; mostrar la foto afuera | La foto tomada se puede pintar como `Bitmap` en la pantalla externa |
| **Sonda 8** | Botón con la tapa cerrada; si sale nula, reintentos; rearme al abrir la tapa | **Primera versión que funciona de punta a punta**: abrir la tapa y rearmar la cámara permite otra foto |
| Sonda 9, 9j, 9v | Visor en vivo con `net.rim.device.internal.camera.Camera.getViewfinderFrame` (stub propio) | El teléfono la rechaza: **`no sig from 0x33`**, una firma interna que RIM nunca dio a terceros |
| Sonda 10 | ¿`Display.screenshot` incluye el visor? | Pide la firma **RRT** |
| Sonda 11 | ¿`RecordControl` entrega bytes mientras graba? | Sin datos antes de `commit()` |
| Sonda 12 | Modo video: ¿se ve el visor afuera? ¿llegan bytes con la tapa cerrada? | El visor no se dibuja afuera; 0 bytes (parece necesitar microSD) |

## 3. Por qué no hay visor en vivo

- El visor es una **capa de hardware** que el chip pinta sobre la pantalla **principal**. La pantalla externa es otro lienzo y solo recibe bitmaps que dibuja el software.
- Las dos formas de obtener esos bitmaps (`getViewfinderFrame` y `screenshot`) exigen firmas de RIM. La revisión la hace el **Code Module Manager** del núcleo, que a su vez está firmado y lo verifica el *bootloader*.
- El servicio de firmas de RIM está cerrado, y la firma `0x33` nunca se dio a desarrolladores externos.
- Las clases internas de la pantalla externa (`net.rim.device.apps.internal.externaldisplay.*`) tampoco son públicas.

Conclusión: **la app muestra la foto tomada**, que es lo máximo alcanzable con APIs públicas.

## 4. De la Sonda 8 a `Camara9670`

1. Interfaz limpia en la pantalla externa: fondo negro, estado en texto y la última foto centrada.
2. La foto se **gira 90° y se escala** para llenar la pantalla externa (240×320).
3. **Acelerómetro**: el giro depende de cómo se sostiene el teléfono. Volumen ↑/↓ lo corrige y la app recuerda el ajuste para cada posición.
4. **Captura**: se usa `getSnapshot(null)`. Pedir explícitamente 640×480 hizo que varias capturas con la tapa cerrada devolvieran `null`, aunque la cámara estuviera iniciada. Se volvió al valor predeterminado y se verificaron dos fotos consecutivas, abriendo la tapa para rearmar entre ellas.
5. **Aviso al disparar**: vibración, clic del zumbador y destello del LED, cada uno solo si `isSupported()` lo confirma.
6. Repintado cada 500 ms, porque el reloj del sistema también dibuja en la pantalla externa.
