# Development guide

[Español](GUIA_DESARROLLO.md) · **English**

Everything needed to go from an empty clone to an app running on the phone, and to start changing the code.

## 1. What the project includes

| Included in the repository | You provide |
|---|---|
| App source (`app/src/Camara9670.java`) and descriptor (`app/Camara9670.rapc`) | The **BlackBerry_JDE_6.0.0.exe** installer: it belongs to RIM and cannot be redistributed here |
| SDK patch (`tools/patch_sdk.py`) | A **BlackBerry Style 9670** running OS 6 and a USB cable |
| Dockerfiles: Java 6 and wine build environment (`docker/jde`), USB installer (`docker/barry`) | Docker and Python 3 on Linux |
| Scripts to extract the SDK, build, and install (`scripts/`) | |

You do not need to install Java 6, wine, or Barry on the host: they run in Docker.

## 2. Requirements

| Requirement | Purpose | Check |
|---|---|---|
| Linux x86_64 | Docker and 32 bit wine | `uname -m` → `x86_64` |
| Docker | Build and installation containers | `docker run --rm hello-world` |
| Python 3 | Extract the SDK and patch `net_rim_api.jar` | `python3 --version` |
| `lsusb` (`usbutils` package) | Locate the phone over USB | `lsusb -d 0fca:` |
| BlackBerry JDE 6.0.0 | `rapc.jar`, `preverify.exe`, `net_rim_api.jar` | `BlackBerry_JDE_6.0.0.exe` (~263 MB; see below) |
| BlackBerry Style 9670, OS 6 | Test the app | — |

### Getting the JDE installer

BlackBerry no longer offers it. Internet Archive has a copy **identical** to the one used for this project, in the [*Java for BlackBerry OS* collection](https://archive.org/details/java-for-blackberryos):

```bash
curl -L -o BlackBerry_JDE_6.0.0.exe \
  "https://archive.org/download/java-for-blackberryos/BlackBerry%20JDE/BlackBerry_JDE_6.0.0.exe"
sha256sum BlackBerry_JDE_6.0.0.exe
```

Check the hash before using it (263,180,888 bytes):

| Algorithm | Value |
|---|---|
| SHA-256 | `923aae80e2a12627f5cb9f6383798897051eae69789af3bd4b6d6a97895f7d73` |
| SHA-1 | `46a07d4da6e994aa007f1a5fff14ce29495a1e77` |

This software belongs to RIM/BlackBerry Ltd. and remains subject to its license. This repository links to the archived copy but does not redistribute it.

## 3. Step by step setup

```bash
git clone https://github.com/KaarLarax/blackberry-style9670-camera-external-view.git
cd blackberry-style9670-camera-external-view

# 1. Extract the SDK from the installer (builds the jde-9670 image on first use)
scripts/setup_sdk.sh BlackBerry_JDE_6.0.0.exe                  # -> jde-sdk/
export JDE_SDK=$PWD/jde-sdk

# 2. Build
scripts/build.sh                                               # -> build/Camara9670.cod

# 3. Connect the phone over USB and install (builds barry-9670 on first use)
scripts/install.sh

# 4. Read the app log
scripts/install.sh eventlog
```

`jde-sdk/` and `build/` are in `.gitignore` and are never committed.

### What each script does

- **`setup_sdk.sh`**: the `.exe` is an MSI installer with an embedded `.cab`. The script locates the `MSCF` signature, extracts the exact `.cab` length (`build/jde.cab`), and uses `cabextract` to obtain only `rapc.jar`, `preverify.exe`, and `net_rim_api.jar`. With `TODO=1`, it extracts the entire SDK (~550 MB, including HTML Javadoc and `.java` examples).
- **`build.sh`**:
  1. Creates `build/sdk-mod/net_rim_api.jar` using `tools/patch_sdk.py`, which adds the `setForSecondaryDisplay` declaration.
  2. Copies `app/` to `build/app/` and runs `rapc` inside the `jde-9670` container.
  3. If `rapc` produces a `.csl`, the app uses a signed API; the script stops and shows which signature is required.
- **`install.sh`**: removes the previous version (with `-f` if the app is open, causing a phone reboot), waits for the phone, and loads the `.cod`. With `eventlog`, it filters for `C9670` lines.

## 4. How wine is used

`rapc.jar` runs on Java, but calls `preverify.exe`, a 32 bit Windows binary, to preverify classes. The `docker/jde` container handles it as follows:

- **Ubuntu 14.04 (trusty)**: the last version with **OpenJDK 6** and **wine 1.6** packages. The 2010 `rapc` does not work well with modern Java.
- `dpkg --add-architecture i386` plus `wine1.6-i386` run the 32 bit executable.
- `/usr/local/bin/preverify` is [`docker/jde/preverify.sh`](../docker/jde/preverify.sh). `rapc` thinks it is calling a native `preverify`; the wrapper:
  1. Creates a disposable 32 bit `WINEPREFIX` at `/tmp/home/wine`, with debug messages disabled.
  2. Converts Unix path arguments (`/w/src:/m/api.jar`) to wine paths (`Z:\w\src;Z:\m\api.jar`).
  3. Calls `wine /sdk/preverify.exe` with the translated arguments and saves a copy of the invocation in `/tmp/preverify.log`.

Messages such as `X server`, `no driver`, or `wine: created the configuration directory` are normal: no display is needed.

### Open a shell in the container

For manual debugging:

```bash
docker run --rm -it --network none --user "$(id -u):$(id -g)" \
  -v "$JDE_SDK:/sdk:ro" -v "$PWD/build/sdk-mod:/m:ro" -v "$PWD/build/app:/w" jde-9670 bash

# Inside the container:
cd /w
java -jar /sdk/rapc.jar import=/m/net_rim_api.jar codename=Camara9670 Camara9670.rapc src/Camara9670.java
cat /tmp/preverify.log      # How preverify.exe was called
```

## 5. Editing the code

### Where to find things in `Camara9670.java`

| Part | Methods |
|---|---|
| Startup: external display, flip sensor, accelerometer, repaint thread | `Camara9670()` constructor |
| Open and close the camera | `abrir()`, `cerrar()` |
| Capture at the default resolution | `disparar()` → `getSnapshot(null)` |
| Capture, save, and notify | `disparar()`, `escribir()`, `avisarFoto()` |
| Rotate and scale the photo | `posicion()`, `mostrar()`, `dibujar()`, `corregir()` |
| Rearm when the flip opens | `onSensorUpdate()` |
| Buttons (side 850, volume 851/852) | `mediaAction()`, `P.keyDown()` |
| UI | Inner class `P` (`FullScreen`) |
| Logging | `log()` → *event log* with the `C9670` prefix |

### Language rules (CLDC 1.1 / Java ME)

The phone runs a Java ME VM roughly equivalent to **Java 1.3**. Violating these rules produces obscure `rapc` errors:

- **No** generics, autoboxing, `for (x : list)`, `enum`, annotations, or `String.format`.
- **No** `String.split`, `ArrayList`, or `HashMap`: use `java.util.Vector` and `Hashtable`.
- Anonymous classes work; the app uses them for threads (`new Thread() { … }`) and `invokeLater`.
- **Never block the UI thread**: camera access, files, and image processing run on another `Thread`. Use `invokeLater` or `invokeAndWait` to update the UI from another thread.

### Golden rule: no signed APIs

Before using a new class, look it up in the SDK Javadoc (`TODO=1 scripts/setup_sdk.sh …`, file `<Class>.html`). If it mentions *signed*, *RIM Runtime API*, or *controlled API*, the phone will reject the app. `build.sh` detects this at build time: if it generates a `.csl`, remove that API.

`net.rim.device.internal.*` and `net.rim.device.apps.internal.*` **always** require a signature.

### IDE code completion

In IntelliJ IDEA, VS Code, or another IDE, add `build/sdk-mod/net_rim_api.jar` as the **only** library. It must be the patched version so the IDE recognizes `setForSecondaryDisplay`. Disable the project JDK or use the lowest available language level: the IDE helps with navigation and completion, but `rapc` is authoritative.

### Development cycle

```bash
# Edit app/src/Camara9670.java
scripts/build.sh && scripts/install.sh
# Test on the phone while USB is connected
scripts/install.sh eventlog
```

To debug, add `log("your message " + value);` and inspect the event log. On the phone, you can also view it from the home screen by holding **Alt** and typing **L G L G**.

### Rename the module or create another app

The module name appears in three places that must agree: `codename=` in `scripts/build.sh`, `MIDlet-1`/`MIDlet-Name`/`MIDlet-Jar-URL` in the `.rapc`, and the public class in the `.java`. Also change the `EventLogger` `GUID` to keep logs separate.

## 6. Common problems

| Symptom | Cause and fix |
|---|---|
| `docker build` for `jde-9670` or `barry-9670` fails during `apt-get` | Ubuntu 14.04 may have moved to `old-releases`. Before `apt-get update` in the Dockerfile, add: `RUN sed -i 's#http://archive.ubuntu.com#http://old-releases.ubuntu.com#' /etc/apt/sources.list` |
| `Define JDE_SDK=…` | Run `export JDE_SDK=$PWD/jde-sdk` |
| `cannot find symbol setForSecondaryDisplay` | `rapc` used the unpatched jar. Delete `build/sdk-mod/` and rebuild |
| `AVISO: rapc pide firma` | A signed API was used. The message names the signature (for example `RRT` or `0x33`) |
| `No se detecta un BlackBerry por USB` | Check the cable and `lsusb -d 0fca:`. Unlock the phone if it is locked or password protected |
| `install.sh` reboots the phone | Expected when the app is open: removal must be forced |
| App opens but cannot take photos | On the phone, check **Options → Security → Application Permissions** and allow camera and file access |
| Null photo with the flip closed | Hardware limit: one photo per closure. Open and close the flip |
