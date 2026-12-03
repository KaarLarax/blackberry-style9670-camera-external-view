# BlackBerry Style 9670 — Camera with the Flip Closed

<p align="center"><img src="docs/assets/logo.jpg" alt="Illustrated BlackBerry Style 9670 logo" width="240"></p>

[Español](README.md) · **English**

An app for the **BlackBerry Style 9670** (a flip phone running BlackBerry OS 6) that **takes photos with the flip closed and displays them on the external screen**. The phone does not offer this feature out of the box.

<p align="center"><img src="docs/assets/camera-demo.gif" alt="Camera demonstration on the BlackBerry Style 9670" width="270"></p>

> A self taught reverse engineering project: using 2010 hardware through public APIs alone, without RIM signing keys, which are no longer available.

## Goal

The 9670 has a 5 MP camera on the outside and a small external screen. With the flip closed, that screen normally shows only the clock, music artwork, and calls. The goal was to use the camera **without opening the flip**, like a pocket camera:

1. Take a photo with a side button while the flip is closed.
2. See the photo on the external screen.
3. Avoid APIs requiring RIM signatures: the signing service closed years ago, and the phone **rejects** a `.cod` that uses them.

## What works

| Feature | Status |
|---|---|
| App UI on the **external screen** (`setForSecondaryDisplay`) | ✅ Works |
| **Photo with the flip closed** via the right side button (media *play/pause* action) or convenience keys | ✅ Works |
| Photo **saved** to `/store/home/user/pictures/foto9670_<ms>.jpg` | ✅ Works |
| Photo **rotated and scaled** on the external screen | ✅ Works |
| **Automatic rearming**: opening and closing the flip prepares the camera for another photo | ✅ Works |
| Rotation based on **phone orientation** (accelerometer), adjustable with **volume ↑/↓** | 🧪 Implemented, under test |
| Capture at the camera's default resolution | ✅ Works with the flip closed |
| **Capture feedback**: vibration, buzzer click, and LED flash | 🧪 Implemented, under test |
| **Live viewfinder** on the external screen | ❌ Requires a signature (see below) |

The app builds **without a `.csl`**, so it does not request a signature, and installs over USB from Linux.

## What was changed

The app uses public APIs. The only workaround is in the **SDK**, not the phone:

- **`UiApplication.setForSecondaryDisplay(boolean)`** exists on the phone, but the public JDE 6.0 `net_rim_api.jar` **does not declare it**. [`tools/patch_sdk.py`](tools/patch_sdk.py) copies the jar and adds only the method **declaration** to the `.class` file (constant pool + `protected native`). On the phone, it links to the existing implementation without requiring a signature.
- **Building on Linux**: `rapc` needs Java 6 and the Windows `preverify.exe`. [`docker/jde`](docker/jde) provides OpenJDK 6 and wine; [`preverify.sh`](docker/jde/preverify.sh) translates Unix paths to `Z:\…` for wine.
- **Installing on Linux**: [`docker/barry`](docker/barry) uses [Barry's](http://www.netdirect.ca/software/packages/barry/) `bjavaloader` to load the `.cod`, remove an older version, and retrieve the *event log*.

Findings from the physical phone explain the design:

- With the flip closed, `VideoControl.getSnapshot` yields **one valid photo per closure**; subsequent calls return `null`. The app therefore **reopens the camera whenever the flip opens** (`onSensorUpdate`, `FLIP` sensor).
- The side button reaches the app as `MediaActionHandler.MEDIA_ACTION_PLAYPAUSE_TOGGLE` (850), and the volume buttons as 851/852, even with the flip closed.
- The **camera viewfinder is a hardware layer** drawn over the main display; it does not reach the external screen. Alternatives (`Camera.getViewfinderFrame`, `Display.screenshot`) require RIM signatures (`0x33` and RRT) checked by the phone's kernel. The app therefore shows the **captured photo**, not a live viewfinder.

The experiments and their results are recorded in the [project log](docs/PROJECT_LOG.en.md).

## Repository layout

```
.
├── app/
│   ├── Camara9670.rapc          # Module descriptor (MIDlet, CLDC 1.1 / MIDP 2.0)
│   └── src/Camara9670.java      # The complete app
├── tools/patch_sdk.py           # Adds setForSecondaryDisplay to net_rim_api.jar
├── docker/
│   ├── jde/                     # Java 6 + wine for rapc and preverify.exe
│   └── barry/                   # bjavaloader for USB installation
├── scripts/
│   ├── setup_sdk.sh             # Extracts rapc, preverify, and net_rim_api from the JDE installer
│   ├── build.sh                 # Patched SDK -> rapc -> build/Camara9670.cod
│   └── install.sh               # Removes the old version and installs; "eventlog" retrieves logs
├── docs/
│   ├── DEVELOPMENT_GUIDE.en.md  # Requirements, setup, wine, editing, troubleshooting
│   └── PROJECT_LOG.en.md        # Experiments, findings, and limits
├── CONTRIBUTING.en.md
└── LICENSE
```

## Use

> For complete setup, wine details, editing instructions, and troubleshooting, see the [development guide](docs/DEVELOPMENT_GUIDE.en.md).

### Requirements

- Linux with **Docker** and **Python 3**.
- A **BlackBerry Style 9670** running OS 6, connected over USB.
- The **BlackBerry_JDE_6.0.0.exe** installer. The RIM SDK is **not included** because of its license; a verified copy is available on [Internet Archive](https://archive.org/download/java-for-blackberryos/BlackBerry%20JDE/BlackBerry_JDE_6.0.0.exe) (hashes in the [guide](docs/DEVELOPMENT_GUIDE.en.md#getting-the-jde-installer)).

### Prepare the SDK and build

```bash
scripts/setup_sdk.sh /path/to/BlackBerry_JDE_6.0.0.exe   # -> jde-sdk/
export JDE_SDK=$PWD/jde-sdk
scripts/build.sh                                           # -> build/Camara9670.cod
```

### Install

```bash
scripts/install.sh          # Reboots the phone if the app is open
scripts/install.sh eventlog # Shows the log lines containing "C9670"
```

### Take a photo

1. Open the app **with the flip open** and wait for *"Cierra la tapa y pulsa el boton"* (close the flip and press the button).
2. Close the flip and press the **right side button**. The photo appears on the external screen.
3. For another photo, **open and close the flip**, then press the button again.
4. **Volume ↑/↓** rotates the photo by 90° if needed. **Escape** exits the app.

## Contributing

See [CONTRIBUTING.en.md](CONTRIBUTING.en.md). Tests on other 9670 phones or OS 6 versions, and any **signature free** route to a live viewfinder, are especially welcome.

## License

[MIT](LICENSE). BlackBerry, BlackBerry JDE, and the `net.rim.*` APIs belong to their respective owners. This repository does not distribute RIM software.
