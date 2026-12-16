# AvenCals

<div align="center">

<img src="docs/brand/banner.svg" alt="AvenCals — private calorie tracking" width="600" />

**Private calorie tracking for Android and the browser**

A personal fork of [Chompass](https://codeberg.org/fitguy/Chompass) by fitguy, itself based on [Fud AI](https://github.com/apoorvdarshan/fud-ai). Bring your own AI key, or run Gemma 4 on the phone. No ads, no analytics, no account. Free software under GPL-3.0-or-later.

[![Latest release](https://img.shields.io/github/v/release/vialaenzo/AvenCals?style=flat-square&label=release&color=127059)](https://github.com/vialaenzo/AvenCals/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)
[![Privacy](https://img.shields.io/badge/Tracking-None-blue?style=flat-square)](docs/PRIVACY.md)

</div>

Log food with a photo, voice, barcode, nutrition label or typed note. The Android app and the web app (PWA) share the same diary format and can sync through a WebDAV file that you host.

## What AvenCals changes

AvenCals follows Chompass 6.3.1 and adds or changes:

- **Name and package**: application id `app.avencals`, so it installs next to Chompass. Updates come from this repository's GitHub releases.
- **No AI Coach**: the chat tab is gone on Android and in the PWA. Food logging AI (photo, voice, text), "What if?" and AI goal suggestions stay. Custom AI instructions live in **Settings → AI**.
- **Weekly review (« Bilan »)**: a fourth tab on Android and in the PWA. Each Monday it sums up the past week: weight and body composition, food against your goal, steps, workouts, sleep and resting heart rate, with the history of past weeks.
- **Workouts as active burn**: watch workouts read through Health Connect (with pace and heart rate), and strength sessions imported from a self-hosted OpenGym server.
- **Nutrition labels**: read a label with on-device OCR (Tesseract) or with your AI provider.
- **Reminders and habits**: meal reminders, a Monday progress photo, a visible logging streak.
- **French first**: the Android app and the PWA are fully translated into French.
- **Redesigned interface** on Android, a typed quantity field for meals and favorites, and frequent automatic WebDAV sync.

The full list of changes is in the [pull requests](https://github.com/vialaenzo/AvenCals/pulls?q=is%3Apr+is%3Amerged).

## Install

### Android

Download `AvenCals-<version>-universal.apk` from the [latest release](https://github.com/vialaenzo/AvenCals/releases/latest), or add `https://github.com/vialaenzo/AvenCals` to [Obtainium](https://github.com/ImranR98/Obtainium) to get updates automatically. The app also checks for new releases in **Settings → About**.

AvenCals is not on F-Droid or Google Play.

### Web app (PWA)

`web/app/` is a static site with no build step. Serve it over HTTPS from any web server, open it in a modern browser and install it from **Settings → Install app**. Chromium-based browsers (Chrome, Edge, Brave) have the smoothest install prompt, camera barcode and voice input. See [`web/README.md`](web/README.md).

## Features

On both the Android app and the PWA unless noted.

### Logging

- **Food logging**: photo (up to 10), voice, barcode, nutrition label, text, manual entry, meal components, recipes, saved meals, draft recovery. Android also accepts a share into the app.
- **Barcode**: [Open Food Facts](https://world.openfoodfacts.org/) lookup; recent scans stay cached on the device, and optional offline barcode packs (USDA GTIN, Open Food Facts Germany) download in Settings. FOSS [zxing-cpp](https://github.com/zxing-cpp/zxing-cpp) on Android; browser scanner in the PWA.
- **Food search** (Android): live Open Food Facts search plus offline USDA and Swiss Food Composition indexes.

### AI

- **Your own cloud key**: Gemini, OpenAI, Claude, Grok, Mistral, OpenRouter, Ollama and other OpenAI-compatible providers. A free [Google AI Studio](https://aistudio.google.com/apikey) key is enough for casual use. You review every estimate before it is saved. You can turn all AI features off; barcode, search and manual logging stay on.
- **On-device AI** (Android): optional Gemma 4, see below.

### Progress and trackers

- **Progress**: weight, body fat, measurements, forecast, adaptive goals. Keto and other diet modes.
- **Optional trackers**: water, nicotine, caffeine, fasting timer and daily notes.

### Languages

- 18 languages on Android and in the PWA.

### Data, export and sync

- **Export and sync**: diary export (JSON / Markdown / CSV), weight and body-metrics import and export, meal share links, a backup file in a folder you pick (Android), and optional **WebDAV** sync to your own server. There is no AvenCals server.

### Android only

- **Live calorie budget**: the home ring can grow the daily goal with the day's burn (Health Connect, a manual entry, or an estimate from your history).
- **Health Connect**: weight and body composition, steps, workouts, sleep, heart rate, hydration, energy burn; meals and body metrics are written back.
- **Widgets and notifications.**

## On-device AI

On Android, open **Settings → AI & Speech** and choose **On-Device (Private)**. Food logging AI then runs on the phone: no API key, and nothing is sent to a cloud provider for text or photo analysis.

- **Models**: [Gemma 4 Edge](https://developers.google.com/edge/litert-lm/android) (E2B ~2.4 GB or E4B ~3.4 GB), downloaded once from Hugging Face.
- **Requirements**: arm64, 6 GB of RAM or more (the option is hidden on unsupported devices).
- **Accuracy**: on-device models are much smaller than cloud models and often misread portions, brands and photos. Cloud AI is the better default.
- **Fallback**: enable **Fallback Provider** so a cloud model retries when on-device inference fails.

## Health Connect

Android. No vendor SDK and no extra account: any app that writes to Health Connect can feed AvenCals.

| Companion | What it brings |
| --------- | -------------- |
| Zepp, Samsung Health, Fitbit, Withings… | Weight and body composition, steps, workouts, sleep, heart rate, energy burn, through each app's Health Connect sync |
| [Gadgetbridge](https://gadgetbridge.org/) | Steps, workouts and weight from wearables (FOSS) |
| [openScale](https://f-droid.org/en/packages/com.health.openscale/) | Weight and body composition from Bluetooth scales (FOSS) |

Optional **background sync** (Settings → Health & Data, off by default) reads Health Connect every few hours while the app is closed.

Some de-Googled Android builds show Health Connect in Settings but apps cannot use it. Use file export/import or WebDAV in that case.

## How accurate is the AI?

Accuracy depends on the model you pick. Chompass benchmarks it against labeled datasets:

| Entry | Best result | Within ±20% |
| ----- | ----------- | ----------- |
| Typed entry with a stated portion | **5.7% WMAPE** | 90% |
| Photo (best paid model tested) | **32.3% WMAPE** | 50% |

Full numbers: [`docs/ACCURACY.md`](docs/ACCURACY.md).

## Moving from Chompass or Fud AI

AvenCals installs next to Chompass, so you can try it without losing anything.

- **From Chompass**: export the food diary and body metrics, then import them in AvenCals. Do not point both apps at the same WebDAV file: AvenCals writes its own name into it and Chompass would refuse it.
- **From Fud AI**: export the food diary as JSON in Fud AI, then open **Settings → Import Food Diary JSON**.
- **Weight files**: **Settings → Import Weight & Body Data** accepts AvenCals and Chompass JSON/CSV, [openScale](https://f-droid.org/en/packages/com.health.openscale/) CSV and common weight CSVs.

## Privacy

No ads, analytics or tracking SDKs. Food logs and body metrics stay on the device unless you export them, sync them through Health Connect, or use WebDAV. Cloud AI requests go only to the provider you configure. API keys are encrypted at rest and never pass through an AvenCals server. **On-Device (Private)** keeps food analysis on the phone.

Full policy: [`docs/PRIVACY.md`](docs/PRIVACY.md).

## Documentation

- [`docs/README.md`](docs/README.md): docs index
- [`docs/CALCULATION_METHODS.md`](docs/CALCULATION_METHODS.md): BMR, TDEE, goals, water
- [`docs/ACCURACY.md`](docs/ACCURACY.md): what the AI numbers mean
- [`docs/AI_POLICY.md`](docs/AI_POLICY.md): how AI is used, in development and in the app
- [`docs/RELEASE.md`](docs/RELEASE.md): how a release is built
- [`CONTRIBUTING.md`](CONTRIBUTING.md): building from source

## Development

`main` only moves by merging pull requests. Every change gets its own branch and a pull request; [`ci.yml`](.github/workflows/ci.yml) runs the Android unit tests, a debug APK build and the PWA tests on it. **Merging into `main` is the release**: [`release.yml`](.github/workflows/release.yml) picks the next version (`6.3.1.N`), builds the signed universal APK and publishes it as a GitHub release. Details in [`docs/RELEASE.md`](docs/RELEASE.md).

## Support

AvenCals exists because fitguy wrote Chompass. If you want to say thanks, you can [buy fitguy a yogurt](https://ko-fi.com/fitguy) on Ko-fi.

## Attribution and license

AvenCals is a modified version of Chompass, which is based on Fud AI.

- Copyright (c) 2026 Apoorv Darshan: upstream Fud AI portions, previously MIT
- Copyright (c) 2026 fitguy: Chompass, GPL-3.0-or-later
- Copyright (c) 2026 vialaenzo: AvenCals modifications and additions, [GPL-3.0-or-later](LICENSE)

See [NOTICE](docs/NOTICE.md) and [ASSET_CREDITS.md](docs/ASSET_CREDITS.md).
