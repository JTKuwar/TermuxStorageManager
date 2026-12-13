# Security Policy

## Supported versions

| Version | Supported |
|---|---|
| 0.2.x | Yes |
| < 0.2.0 | No |

This project is pre-1.0. Security fixes may be released as patch versions.

## Reporting a vulnerability

Please report security vulnerabilities **privately**. Do not open a public issue,
discussion, or pull request that discloses an unpatched vulnerability.

Use **GitHub Security Advisories** / the repository’s **Report a vulnerability**
button if it is available. If private reporting is not enabled, contact a
maintainer privately through the repository hosting platform. Do not send
reports to public issue trackers.

Include:

- Affected app and helper versions.
- Android and Termux versions.
- Steps to reproduce.
- Impact and attack prerequisites.
- A proof of concept if it is safe to share.
- Any suggested fix or mitigation.

Do not include real pairing tokens, SSH keys, signing keys, personal file
contents, or other secrets. Use redacted examples.

## Scope

In scope:

- The Android application in this repository.
- The Termux helper scripts in `termux-helper/`.
- Pairing-token handling and request validation.
- Path validation, protected-path enforcement, and cleanup safety.
- Command allowlist and package-name validation.
- Accidental data exposure or privilege escalation caused by this project.

Out of scope:

- Vulnerabilities in Termux itself or in third-party Termux packages.
- Devices that have been rooted or modified in ways that bypass Android security.
- Social engineering and physical access attacks.
- Issues that require the attacker to already control the Termux user account.
- General feature requests or non-security bugs.

## Security model

- The app does not request root, broad storage access, or network access.
- Termux data is accessed only through the user-selected SAF folder and the
  installed helper.
- The helper has a fixed command allowlist and rejects stale or unauthenticated
  requests.
- Requests are authenticated with a per-install pairing token.
- The helper revalidates protected paths and package names before destructive
  operations.
- Cleanup requires an explicit preview and confirmation in the app.
- Essential packages and helper-critical packages cannot be removed.

The helper runs with the privileges of the Termux user and can invoke package
management commands. Treat access to the Termux account as security-sensitive.

## Disclosure

Maintainers will review reports as availability permits, investigate in private,
and coordinate a fix and disclosure with the reporter. Please allow time for a
fix before public disclosure.
