# Project log

[Español](BITACORA.md) · **English**

How `Camara9670` came about. Each "probe" was a disposable app that measured **one thing** on the physical phone and wrote it to the *event log* (`bjavaloader eventlog`). The probes are not included in this repository; only what they established remains here.

## 1. Building the Linux toolchain

- `rapc.jar` runs on Java but invokes `preverify.exe`. The solution was an **Ubuntu 14.04 + OpenJDK 6 + wine 1.6** container and a wrapper that converts Unix paths to `Z:\…` (`docker/jde`).
- Installation used **Barry** (`bjavaloader`) in another container with access only to the phone's USB device node (`docker/barry`).
- The first test was a "Hello" app built and installed without a signature.

## 2. Probes

| Probe | What it measured | Finding |
|---|---|---|
| Probe (1) | Flip and key events; a photo 4 s after closing | The `FLIP` sensor and side keys reach the app with the flip closed |
| Probes 2, 3 | Photos with the flip closed: camera already open, camera reopened, `SnapshotControl` | `SnapshotControl` requires a signature; Probe 3 repeated the test using only public APIs |
| Probe 4 | Burst after closing, another encoding, video recording | With the flip closed, only the first photo succeeds |
| Probes 5 – 5h | Open the UI on the secondary display and put the viewfinder there | `setForSecondaryDisplay(true)` draws the app on the outside. The SDK does not declare it, so it had to be patched (`tools/patch_sdk.py`). The viewfinder does not appear outside |
| Probes 6, 6b | Capture with media action 850 and reopen the camera after closing | The right side button reaches the app as `PLAYPAUSE_TOGGLE` (850) |
| Probe 7 | Keep the camera open across closing and show the photo outside | The captured photo can be drawn as a `Bitmap` on the external screen |
| **Probe 8** | Button with the flip closed; retries if null; rearm when the flip opens | **First version that worked end to end**: opening the flip and rearming the camera allows another photo |
| Probes 9, 9j, 9v | Live viewfinder via `net.rim.device.internal.camera.Camera.getViewfinderFrame` (custom stub) | The phone rejects it: **`no sig from 0x33`**, an internal signature RIM never gave to third parties |
| Probe 10 | Does `Display.screenshot` include the viewfinder? | Requires the **RRT** signature |
| Probe 11 | Does `RecordControl` deliver bytes while recording? | No data before `commit()` |
| Probe 12 | Video mode: is the viewfinder visible outside? Do bytes arrive with the flip closed? | The viewfinder is not drawn outside; 0 bytes (seems to need a microSD card) |

## 3. Why there is no live viewfinder

- The viewfinder is a **hardware layer** that the chip draws over the **main** display. The external display is a separate canvas that receives only software drawn bitmaps.
- The two ways to obtain those bitmaps (`getViewfinderFrame` and `screenshot`) require RIM signatures. The check is made by the kernel's **Code Module Manager**, which is itself signed and verified by the bootloader.
- RIM's signing service is closed, and the `0x33` signature was never available to outside developers.
- Internal external display classes (`net.rim.device.apps.internal.externaldisplay.*`) are not public either.

Conclusion: **the app shows the captured photo**, the most that was achieved using public APIs.

## 4. From Probe 8 to `Camara9670`

1. Clean UI on the external display: black background, text status, and the last photo centered.
2. The photo is **rotated 90° and scaled** to fill the external screen (240×320).
3. **Accelerometer**: rotation follows how the phone is held. Volume ↑/↓ corrects it, and the app remembers the setting for each orientation.
4. **Capture**: the app uses `getSnapshot(null)`. Explicitly requesting 640×480 caused several captures with the flip closed to return `null`, despite the camera being started. The default was restored, and two consecutive photos were verified, opening the flip to rearm between them.
5. **Capture feedback**: vibration, a buzzer click, and an LED flash, each only if its `isSupported()` check passes.
6. A repaint every 500 ms, because the system clock also draws on the external screen.
