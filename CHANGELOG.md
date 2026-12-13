# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Public-release documentation: README, licence, contribution guide, security policy,
  code of conduct, and expanded ignore rules.
- SPDX `GPL-3.0-only` licence notices in application, test, build, resource, and helper
  source files.
- F-Droid fastlane metadata: title, short and full descriptions, and version changelog.
- One-tap helper installation: the Termux helper scripts are bundled inside the APK and
  Settings can copy them to the shared folder and prepare pairing without `git`.
- `install.sh` gained `--setup` and automatically offers to install `jq` when missing.

### Changed

- Replaced example-specific protected-path defaults with generic Termux safety paths
  (`.ssh`, `.gnupg`, `.config`, `.git`, `.termux`, `.android`, `.termux-manager`,
  `android-sdk`, and `storage`).
- Removed the machine-specific AAPT2 override from the tracked Gradle configuration.
- Excluded the internal release-audit report from publication.

## [0.2.0] - 2026-12-13

### Added

- Package manager: installed-package inventory, search, protected-package indicators,
  package removal, and APT cache cleanup.
- Dashboard, scanner, cleanup, package, and history screens.
- Termux helper protocol commands for scanning, cleanup preview/execution, package
  listing, package removal, and cache cleanup.
- Protected-path defaults and helper-side revalidation before deletion.
- Local cleanup and package-operation history.
- Monitoring notifications and scheduled background checks.
- Settings screen for helper pairing, SAF folder selection, permissions, and
  protected paths.

### Fixed

- Prevented a crash when a scan callback returned after the Dashboard fragment was
  detached.
- Allowed read-only package listing to proceed while a long scan holds the helper lock.
- Added stale-lock recovery for the Termux helper.

## [0.1.0] - 2026-12-12

### Added

- Initial internal development snapshot.
- Basic Termux scan and cleanup preview/execution flow.
- Initial helper setup and pairing protocol.

[Unreleased]: https://github.com/<your-username>/TermuxStorageManager/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/<your-username>/TermuxStorageManager/releases/tag/v0.2.0
[0.1.0]: https://github.com/<your-username>/TermuxStorageManager/releases/tag/v0.1.0
