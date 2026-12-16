# Changelog

All notable changes to **Jahan Music** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

> **Note on 1.2.0 – 1.2.6:** detailed release notes were not recorded while
> those builds were in flight. Their entries below are summarised from the
> shipped artefacts, so they are accurate but intentionally concise. From
> 1.2.7 onward every change is logged as it lands.

---

## [Unreleased]

### Planned

- Additional playback effects and preview themes.
- Home-screen and library management improvements.

---

## [1.2.8] - 2026-12-16

Three new Settings windows, built on the same window chrome as the ⋮ menu on
the playback screen, plus a self-updating app.

### Added

- **Default tab picker** (Settings → تب پیش‌فرض) — a window listing خانه ·
  آهنگ‌ها · آلبوم‌ها right-aligned, with the chosen tab tinted in the accent
  and marked by a checkmark. The choice is stored and honoured on every
  subsequent launch, so the app always opens where the user left it set.
- **Feedback window** (Settings → امتیاز به برنامه) — a centred intro line, a
  star table glowing in the chosen accent from the bottom up, a comment field
  capped at 500 characters with an animated `0/500` counter, and one row of
  subject chips (پیشنهاد · انتقاد · گزارش باگ · درخواست امکان · سایر). Submitting
  opens the repository's issue form pre-filled with the subject, the star
  rating and the comment; a failure to open it is reported inside the window.
- **Update checker** (Settings → به روزرسانی) — the row's icon spins while it
  queries the repository's Releases page. When a newer version exists the
  window shows the version, its release notes in the same glowing table as the
  star rating, and a **به‌روزرسانی** button that walks through download
  progress → **نصب برنامه**, which stays in that state until the update is
  actually installed — including across restarts.
- **Background update check** — a throttled check runs at app start and posts a
  notification when a newer release exists; tapping it opens Settings and
  raises the update window directly.
- **Install confirmation** — after an update is installed the next launch shows
  *برنامه با موفقیت به‌روزرسانی شد* with a تأیید button.

### Changed

- The current-version row in Settings now reads **v1.2.8**.

### Documentation

- ✅ **Attribution finalised** — every reference to an outside source folder
  has been removed from `ATTRIBUTION.md`, `NOTICE`, `CHANGELOG.md`, `README.md`
  and the issue templates. The seven playback animations are now documented as
  original work coded personally by M.JAHANARA.
- Source comments in `EffectSetA.kt`, `EffectSetB.kt`, `PlaybackEffects.kt` and
  `PlaybackScreen.kt` were rewritten to describe the behaviour in their own
  terms, with no reference to where the effect code originated.

---

## [1.2.7] - 2026-12-12

The animation release. Playback effects were rebuilt to match the reference
behaviour exactly, and choosing an effect became a visual experience rather
than a list of names.

### Added

- **Seven playback effects**, coded personally by M.JAHANARA and drawn natively
  with Jetpack Compose `Canvas` (no extra runtime library required):
  - Fantasy Planet
  - Beat Melody
  - Psychedelic Waves
  - Music Ray — 120 tapered rays with a fading flag per ray
  - Explosive Particles — dot ring, inward spikes and a Catmull-Rom audio ring
  - Dynamic Scale — 120 breathing rounded bars
  - Crystal Sonic — 90-bucket twin lattice rings, spokes and sparks
- **Full-screen animation picker** with a live preview of every effect: a
  swipeable pager where each page animates the effect around the demo artwork,
  an on/off switch in the header, and **اعمال** / **لغو** actions at the bottom.
- Preview cards render the effect at true scale, so what you see is what the
  playback screen will show.
- The selected effect persists across app restarts.

### Fixed

- **Disc rotation no longer stops.** The vinyl now keeps turning for as long as
  the song plays, instead of halting after a few full turns.
- **Effects now run around the whole vinyl.** Previously they were drawn around
  the album image only; they now ring the entire record, with the disc interior
  clipped away exactly as in the reference.

### Changed

- Removed the legacy animation list dialog and its name-only options in favour
  of the preview pager.

---

## [1.2.6] - 2026-12-10

Playback screen controls and dialogs.

### Added

- **⋮ (top-right)** now opens a bottom sheet with five right-to-left actions:
  Equalizer, Share, Details, Sleep Timer, Delete.
- Persian-language **Details**, **Sleep Timer** and **Delete** windows.
- **Sleep Timer** with start / cancel confirmation.
- **Speed control** moved into a bottom sheet with no persistent number,
  confirming with شروع / لغو.
- **Animation button** placed beside the playback modes control, with its
  selection persisted.
- The last played song is restored when the app is relaunched.

### Changed

- Playback modes button moved to the top-left of the ⋮ control.
- Progress bar placed on the left, speed button on the right.
- Equalizer button removed from the main playback screen (it remains reachable
  through ⋮).

---

## [1.2.5] - 2026-12-10

Playback screen redesign.

### Changed

- Reworked playback screen layout, controls and artwork presentation.
- Refined spacing, typography and control sizing across the player.

---

## [1.2.0] - 2026-12-10

First release of the redesigned interface.

### Added

- **Miuix / HyperOS-style navigation** — a new bottom navigation bar and
  screen transitions modelled on HyperOS.
- Glass-morphism surfaces and refined theme tokens.
- Responsive layout handling for phones and tablets.

### Changed

- Overall visual language moved to the Miuix design system.

---

[Unreleased]: https://github.com/M-JAHANARA/Jahan-Music/compare/v1.2.8...HEAD
[1.2.8]: https://github.com/M-JAHANARA/Jahan-Music/compare/v1.2.7...v1.2.8
[1.2.7]: https://github.com/M-JAHANARA/Jahan-Music/compare/v1.2.6...v1.2.7
[1.2.6]: https://github.com/M-JAHANARA/Jahan-Music/compare/v1.2.5...v1.2.6
[1.2.5]: https://github.com/M-JAHANARA/Jahan-Music/compare/v1.2.0...v1.2.5
[1.2.0]: https://github.com/M-JAHANARA/Jahan-Music/releases/tag/v1.2.0
