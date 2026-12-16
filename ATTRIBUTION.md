# Attribution

Jahan Music is an original project by **M.JAHANARA**, released under the
[MIT License](LICENSE.txt).

This file exists so that every third-party component, and every piece of work
this project builds on, is credited clearly and permanently. If you use Jahan
Music in your own work, please keep this credit alongside the repository name.

---

## 1. Using this project

If Jahan Music contributes to your code, a mention is appreciated:

> **Jahan Music** — https://github.com/M-JAHANARA/Jahan-Music
> Copyright (c) 2026 M.JAHANARA

MIT requires that the copyright and permission notices be retained; the rest
is goodwill.

---

## 2. Third-party dependencies

Declared in [`app/build.gradle.kts`](app/build.gradle.kts). Each library
remains the property of its author and is redistributed under its own licence.

| Library | Artifact | Version | Licence | Author |
|---|---|---|---|---|
| AndroidX Core / Lifecycle / Activity | `androidx.core`, `androidx.lifecycle`, `androidx.activity` | 1.12.0 / 2.6.2 / 1.8.1 | Apache-2.0 | [Google LLC](https://android.dev) |
| Jetpack Compose (BOM) | `androidx.compose:compose-bom` | 2026.09.00 | Apache-2.0 | [Google LLC](https://developer.android.com/compose) |
| Navigation Compose | `androidx.navigation:navigation-compose` | 2.7.5 | Apache-2.0 | Google LLC |
| DataStore Preferences | `androidx.datastore:datastore-preferences` | 1.1.1 | Apache-2.0 | Google LLC |
| Media3 / ExoPlayer | `androidx.media3:media3-*` | 1.4.1 | Apache-2.0 | [Google LLC](https://github.com/androidx/media) |
| Lottie Compose | `com.airbnb.android:lottie-compose` | 6.1.0 | Apache-2.0 | [Airbnb, Inc.](https://github.com/airbnb/lottie-android) |
| Coil | `io.coil-kt:coil-compose` | 2.5.0 | Apache-2.0 | [Coil Contributors](https://github.com/coil-kt/coil) |
| **Miuix** | `top.yukonga.miuix.kmp:miuix-ui-android` | 0.9.4 | Apache-2.0 | [YuKongA](https://github.com/YuKongA/miuix) |
| **AndroidLiquidGlass / Backdrop** | `io.github.kyant0:backdrop` | 2.0.1 | Apache-2.0 | [Kyant0](https://github.com/Kyant0/AndroidLiquidGlass) |
| **liquidglass** | `dev.shayxo.liquidglass:liquidglass` | 0.1.0 | Apache-2.0 | [shayann07](https://github.com/shayann07/liquidglass) |
| **compose-audio-controls** | `org.androidaudioplugin:compose-audio-controls` | 0.7.3 | **MIT** | [Atsushi Enomoto](https://github.com/atsushieno/compose-audio-controls) |
| Gradle Wrapper | `gradle-wrapper` | 9.6.0 | Apache-2.0 | [Gradle, Inc.](https://github.com/gradle/gradle) |

### What each one is used for

- **Miuix** — the HyperOS-style design system driving navigation and theming.
- **AndroidLiquidGlass / Backdrop** — real backdrop refraction for glass menus.
- **liquidglass** — refracting glass surfaces (shader on Android 13+, tinted
  fallback on Android 12).
- **compose-audio-controls** — `ImageStripKnob` for the Bass and Virtualizer
  knobs in the equalizer.
- **Media3 / ExoPlayer** — actual audio playback and MediaSession integration.
- **Lottie** — loading and empty-state animations.
- **Coil** — async image loading for album artwork.

The MIT licence of *compose-audio-controls* is compatible with this project's
MIT licence; no further conditions are imposed.

---

## 3. Playback animations

The seven playback effects in
[`app/src/main/java/com/jahanmusic/app/effects/`](app/src/main/java/com/jahanmusic/app/effects/):

| Effect key | Renderer |
|---|---|
| `crystal_sonic` | `EffectSetA.kt` |
| `dynamic_scale` | `EffectSetA.kt` |
| `explosive_particles` | `EffectSetA.kt` |
| `music_ray` | `EffectSetA.kt` |
| `psychedelic_waves` | `EffectSetB.kt` |
| `beat_melody` | `EffectSetB.kt` |
| `fantasy_planet` | `EffectSetB.kt` |

**were coded personally by M.JAHANARA**, the developer of Jahan Music.

They are original work written for this project from scratch, in Kotlin and
Jetpack Compose `Canvas`. They are not derived from, ported from, or based on
any third-party codebase, and no third-party code or assets are included in
their implementation.

---

## 4. Project assets

Unless stated otherwise, everything under
[`app/src/main/res/`](app/src/main/res/) — icons, backgrounds, launcher
artwork, notification and widget layouts — is original to this project. The
preview cards use this project's own `fx_icon_*` and `fx_blur_*` assets.

---

## 5. Design influences

- **Miuix / HyperOS** — the navigation and theming follow the visual language
  of Xiaomi's HyperOS and the open-source Miuix library. This is a design
  influence, not copied source: see the Miuix link above.
- **Liquid glass** — the glass surfaces follow the aesthetic popularised by
  Apple's Liquid Glass, implemented here with the open-source libraries listed
  in section 2.

---

## 6. Not affiliated with

Jahan Music is an independent project. It is not affiliated with, endorsed by,
or connected to Xiaomi, Apple, Google, Airbnb, Coil, or any other entity named
in this file.

---

**Project:** https://github.com/M-JAHANARA/Jahan-Music
**Maintainer:** M.JAHANARA — https://github.com/M-JAHANARA
