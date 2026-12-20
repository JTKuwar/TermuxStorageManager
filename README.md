# Storage Cleaner for Termux

An unofficial, offline-first Android companion app for understanding and safely reclaiming storage used by [Termux](https://f-droid.org/packages/com.termux/).

Storage Cleaner for Termux scans the Termux home and prefix, identifies cleanup candidates, deletes only user-confirmed paths, lists installed Termux packages, and allows removal of non-essential packages or clearing of the APT download cache. Cleanup operations are recorded in a local history.

> **Unofficial project.** This application is not affiliated with, endorsed by, or maintained by the Termux project.

## Download

Prebuilt signed APKs are available on the [Releases](https://github.com/JTKuwar/TermuxStorageManager/releases) page. Open the latest release, download the `.apk` file, and install it on your device. After installing, follow [Installation](#installation) to set up Termux and the helper.

If you prefer to build it yourself, see [Build from source](#build-from-source).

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
- The Termux helper is bundled in the app and installed with one command.
- Standard Termux tools (`bash`, `coreutils`, `findutils`, `dpkg`, `apt`); `jq` is installed automatically if missing.
- Optional: Termux:Tasker for the manual request-processing fallback.
- No root access is required.

## Installation

The Termux helper is bundled inside the app, so you do **not** need `git` or a separate download. Install the APK from the [Releases](https://github.com/JTKuwar/TermuxStorageManager/releases) page, or build it from source using the [Build from source](#build-from-source) instructions.

### 1. Prepare Termux

Install [Termux](https://f-droid.org/packages/com.termux/) from F-Droid, open it once, and run:

```bash
termux-setup-storage
```

This grants Termux access to shared storage, which the app and helper use to exchange requests and pairing data.

### 2. Install and pair from the app

1. Open **Storage Cleaner for Termux** and go to **Settings**.
2. Tap **Select shared folder** and choose `Android/media` (recommended) or the existing `com.termuxmanager` folder.
3. Tap **Install helper automatically**. The app copies the bundled helper into that folder, prepares the pairing file, and shows one command.
4. Open Termux, paste the command shown by the app (it is also copied to your clipboard), and press Enter:

```bash
bash ~/storage/shared/Android/media/com.termuxmanager/helper/install.sh --setup --enable-run-command
```

5. Return to the app and tap **Test**. If prompted, grant the `RUN_COMMAND` permission.

The installer offers to install `jq` with `pkg` if it is missing. If the app cannot start Termux automatically, paste the command from step 4 manually. If requests are not processed automatically later, run this in Termux:

```bash
bash ~/.termux-manager/termux_manager.sh process
```

### Manual helper installation (alternative)

If you prefer to install the helper from a checkout instead:

```bash
pkg install git jq
git clone https://github.com/JTKuwar/TermuxStorageManager
cd TermuxStorageManager/termux-helper
bash install.sh
```

Then in the app: select the shared folder, tap **Pair helper**, and run the setup command shown by the app. The helper is installed to `~/.termux-manager/`.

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
git clone https://github.com/JTKuwar/TermuxStorageManager
cd TermuxStorageManager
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

Without a `keystore.properties` file the release build is unsigned. Maintainers sign official releases with their own keystore; never commit signing keys or `keystore.properties`.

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

Copyright (C) 2026 Storage Cleaner for Termux contributors.
