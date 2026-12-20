# Contributing to Storage Cleaner for Termux

Thank you for helping improve Storage Cleaner for Termux. This project is a security-sensitive Android and Termux utility, so changes should preserve its offline-first design, explicit confirmation flow, and least-privilege behavior.

## Before you start

- Open an issue to discuss significant features or behavioral changes before implementing them.
- Do not report security vulnerabilities in public issues. Follow [SECURITY.md](SECURITY.md).
- By contributing, you agree that your contribution is licensed under GPL-3.0-only.

## Development setup

### Android app

Requirements:

- JDK 17
- Android SDK Platform 35
- Android SDK Build Tools 35.0.0

Build and test:

```bash
./gradlew testDebugUnitTest assembleDebug
```

### Termux helper

Install the helper locally:

```bash
bash termux-helper/install.sh
```

Run the helper tests:

```bash
bash termux-helper/tests/test_helper.sh
```

The tests require Bash, `jq`, `dpkg`, `apt`, `coreutils`, and `findutils` in the Termux environment.

## Coding guidelines

### App

- Use Java 17 and the existing AndroidX/Material stack unless a change is discussed first.
- Do not add Google Play Services, Firebase, advertising, analytics, or telemetry.
- Keep the app offline-first. Any new network permission or network dependency requires explicit justification and maintainer approval.
- Access Termux data through the helper protocol; do not add arbitrary shell execution or user-supplied command text.
- Validate paths, package names, and request envelopes on both the app and helper sides.
- Keep cleanup destructive only after preview and explicit confirmation.
- Preserve backwards compatibility with the `tsm/1` protocol where practical. Protocol changes must be documented and versioned.
- Add or update unit tests for parsing, validation, and safety logic.
- Do not commit build outputs, APKs, signing keys, credentials, `.env` files, or machine-specific configuration.

### Helper

- Keep scripts compatible with Bash and Termux’s standard toolset.
- Quote variables and paths; avoid `eval` and dynamic command construction from untrusted input.
- Use the fixed command allowlist.
- Revalidate protected paths and package names immediately before destructive operations.
- Keep private state files mode `0600` and directories mode `0700` where applicable.
- Update `termux-helper/tests/test_helper.sh` when command behavior changes.

## Pull request guidelines

- Keep each pull request focused on one problem.
- Explain the problem, the approach, and any security implications.
- Include the commands you ran to test the change.
- Include screenshots only when the UI changed; do not add screenshots containing personal data.
- Ensure the app builds and all available tests pass.
- Do not force-push to shared branches.
- Do not include generated files or unrelated formatting churn.

## Commit style

Use clear, concise commit messages in the imperative mood. Example:

```text
Add package cache cleanup confirmation
```

## Review process

Maintainers review contributions for correctness, safety, privacy, and F-Droid compatibility. Review may request additional tests or documentation. Repeated unsafe or disrespectful behavior is handled under [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## License

By submitting a contribution, you agree that it is licensed under the GNU General Public License v3.0 only, the same licence as this project.
