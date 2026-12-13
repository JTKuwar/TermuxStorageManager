# Termux Storage Manager

An unofficial, offline-first Android companion app for understanding and safely reclaiming storage used by [Termux](https://f-droid.org/packages/com.termux/).

Termux Storage Manager scans the Termux home and prefix, identifies cleanup candidates, deletes only user-confirmed paths, lists installed Termux packages, and allows removal of non-essential packages or clearing of the APT download cache. Cleanup operations are recorded in a local history.

> **Unofficial project.** This application is not affiliated with, endorsed by, or maintained by the Termux project.

## Features

- **Dashboard** — device storage usage, Termux home/prefix sizes, reclaimable space, protected-path count, and cleanup totals.
- **Scanner** — scan Termux storage and review cleanup candidates and the largest directories.
- **Cleanup** — preview and confirm deletions; protected paths are rejected again by the helper.
- **Package manager** — search installed Termux packages, remove non-essential packages, and clear the APT cache.
- **History** — local record of cleanup and package operations.
- **Safety controls** — protected paths, explicit confirmation, fixed helper commands, and pairing-token authentication.
- **Offline** — no `INTERNET` permission, no analytics, no advertising, and no telemetry.
- **No root** — all operations run as the Termux user.

## Requirements

- Android 8.0 (API 26) or newer.
- Termux installed from a trusted source such as F-Droid.
- The Termux helper from this repository.
- `jq` and standard Termux tools (`bash`, `coreutils`, `findutils`, `dpkg`, `apt`).
- Optional: Termux:Tasker for the manual request-processing fallback.
- No root access is required.

## Installation

Termux Storage Manager has not yet been published on F-Droid or GitHub Releases. Until a signed release is available, build the APK from source using the instructions below.

### 1. Install the Termux helper

Open Termux and run:

```bash
pkg install git jq
git clone <your-repository-url>
cd <repository-directory>/termux-helper
bash install.sh
```

The helper is installed to `~/.termux-manager/`. Run `termux-setup-storage` first if you have not already granted Termux access to shared storage.

### 2. Install the app

Build the debug APK as described in [Build from source](#build-from-source), then install it on your device.

### 3. Pair the app with the helper

1. Open **Termux Storage Manager** and go to **Settings**.
2. Tap **Select shared folder** and choose `Android/media` or the existing `com.termuxmanager` folder.
3. Tap **Pair helper**.
4. In Termux, run the setup command shown by the app or:

```bash
bash ~/.termux-manager/termux_manager.sh setup
bash ~/.termux-manager/termux_manager.sh enable-run-command
```

5. Return to the app, grant the `RUN_COMMAND` permission if prompted, and tap **Test** to verify the integration.
6. If the app cannot launch the helper automatically, run this in Termux:

```bash
bash ~/.termux-manager/termux_manager.sh process
```

## Usage

| Screen | Purpose |
|---|---|
| Dashboard | Overview of device and Termux storage, last scan, and cleanup history. |
| Scanner | Run a storage scan and inspect cleanup candidates. |
| Cleanup | Select, preview, and confirm safe cleanup operations. |
| Packages | Search installed packages, remove removable packages, clear APT cache. |
| History | Review successful and failed operations stored on the device. |
| Settings | Helper pairing, shared-folder selection, permissions, protected paths, and monitoring. |

## Build from source

### Prerequisites

- JDK 17
- Android SDK Platform 35
- Android SDK Build Tools 35.0.0
- Internet access for the first dependency download
- A configured `local.properties` with `sdk.dir` or an Android SDK environment variable

```bash
git clone <your-repository-url>
cd <repository-directory>
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Build a release APK:

```bash
./gradlew assembleRelease
```

The release build is unsigned. Sign it with your own keystore and never commit signing keys or `keystore.properties`.

Run the helper tests:

```bash
bash termux-helper/tests/test_helper.sh
```

> **Termux build note:** Termux cannot execute the x86_64 AAPT2 binary that Gradle normally downloads. For local Termux builds only, set `android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2` in `~/.gradle/gradle.properties` (outside this repository) or pass it with `-Pandroid.aapt2FromMavenOverride=...`. Do not commit this machine-specific setting.

## Safety model

- Termux data is accessed only through the paired helper and the user-selected Storage Access Framework folder.
- The helper accepts only an allowlisted set of commands.
- The app never sends arbitrary user text as a shell command.
- Requests are authenticated with a per-install pairing token.
- Cleanup requires a preview and explicit confirmation.
- Essential packages and helper-critical packages cannot be removed.
- Protected paths are enforced by the app and rechecked by the helper.
- The app does not request root, broad storage permissions, or network access.

## Limitations

- This is a companion app; most features require Termux and the helper to be installed and paired.
- Package removal uses `apt-get remove`. Removing a package can break packages that depend on it. Essential and helper-critical packages are blocked.
- The app does not install packages.
- The project is pre-1.0 and its protocol/API may change.
- The helper requires a working Termux environment and standard Termux tools.

## Technology

- Java 17
- AndroidX, Material Components, WorkManager, SQLite, Storage Access Framework
- Gradle 8.11.1 and Android Gradle Plugin 8.7.3
- Bash helper using `jq`, `dpkg`, `apt`, `find`, and `du`

## Contributing

Contributions are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before opening a pull request.

Security issues should be reported privately as described in [SECURITY.md](SECURITY.md), not in a public issue.

## License

Licensed under the **GNU General Public License v3.0 only** (`GPL-3.0-only`). See [LICENSE](LICENSE).

Copyright (C) 2026 Termux Storage Manager contributors.
