# Security Policy

## Supported versions

Security fixes are applied to the latest released version.

| Version | Supported |
|---|---|
| 1.2.8 | ✅ Yes |
| < 1.2.8 | ❌ No — please upgrade |

Only the most recent release receives patches. If you are running an older
build, update before reporting an issue that may already be fixed.

---

## Reporting a vulnerability

**Please do not report security vulnerabilities through a public GitHub issue.**

Instead, use one of the private channels below.

### Preferred: GitHub Security Advisories

Report privately at:

**https://github.com/M-JAHANARA/Jahan-Music/security/advisories/new**

This opens a draft advisory that only you and the maintainer can see, and it
lets GitHub issue a CVE if one is needed.

### Alternative: contact the maintainer directly

If the advisory form is unavailable, reach out to
[@M-JAHANARA](https://github.com/M-JAHANARA) and ask for a private channel
before sending details.

---

## What to include

The more of this you can provide, the faster it can be fixed:

- **Description** of the vulnerability and its impact
- **Affected version** (Settings → نسخه فعلی, e.g. `1.2.8`)
- **Device and Android version**
- **Steps to reproduce**, including a proof of concept if you have one
- **Known mitigations** or suggested fixes, if any
- **Your preferred credit name**, or say if you would rather not be credited

---

## What is in scope

Jahan Music is a local, offline music player. In scope:

- 🔒 Unauthorized access to or disclosure of files on the device
- 🔒 Path traversal or arbitrary file read/write through the app's file handling
- 🔒 Weak or missing permission checks on exported components
  (`MusicService`, the home-screen widget, `MainActivity`)
- 🔒 Intent redirection or unsafe `PendingIntent` usage
- 🔒 Injection into the app's database or preference storage
- 🔒 Code-execution or sandbox-escape vulnerabilities in the APK itself

## What is out of scope

- 🔒 Vulnerabilities that require root, physical access, or a compromised OS
- 🔒 Issues in third-party dependencies that are already disclosed upstream
      (report them upstream; we will bump the version)
- 🔒 Denial of service through resource exhaustion
- 🔒 Social engineering, phishing, or physical attacks
- 🔒 Findings from automated scanners with no demonstrated impact
- 🔒 The visual effects in `effects/` — these are pure rendering code with no
      network, file or permission access

---

## Response expectations

| Stage | Target |
|---|---|
| Acknowledge receipt | Within **7 days** |
| Initial triage and severity | Within **14 days** |
| Fix or mitigation plan | Case by case, communicated to you |
| Public disclosure | After a fix is released, coordinated with you |

These are best-effort targets from a single maintainer, not a contractual SLA.

### Safe harbour

Good-faith security research conducted under this policy will not result in
legal action from the maintainer. Please:

- avoid accessing, modifying or deleting data that is not your own;
- do not degrade or interrupt the service for other users;
- give a reasonable amount of time for a fix before public disclosure;
- and stop if you encounter personal data.

---

## Preferred disclosure

Once a fix ships, we will credit researchers in the release notes and in
[`ATTRIBUTION.md`](ATTRIBUTION.md) unless you ask to remain anonymous.

Thank you for helping keep Jahan Music and its users safe.
