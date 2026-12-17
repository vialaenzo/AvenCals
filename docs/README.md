# AvenCals docs index

Landing page for `docs/`. AvenCals changes are recorded in its merged pull
requests; [`CHANGELOG.md`](CHANGELOG.md) is the Chompass history up to 6.3.1,
which AvenCals is based on. Cross-app parity matrix: [`docs/PARITY.md`](PARITY.md); wire schemas in
[`contracts/`](../contracts/); golden fixtures in [`testdata/parity/`](../testdata/parity/).

## Doc status convention

Design docs carry a first-line `Status:`: one of
`shipped in <x.y.z> (date)` / `WIP` / `parked`, with a date. If a doc's
status is missing or stale, fix it (release checklist).

## Reference & contracts

| Doc | Contents |
|-----|----------|
| [`CALCULATION_METHODS.md`](CALCULATION_METHODS.md) | Formula register (BMR/TDEE/goals/water), scientific audit, **calculation-change checklist** (dual Kotlin + PWA) |
| [`PARITY.md`](PARITY.md) | Android ↔ PWA feature matrix + shared/Android-only/PWA-only scope |
| [`LOCALIZATION.md`](LOCALIZATION.md) | Shared 18-locale contract, PWA `lib/i18n/`, Android `values-*` |
| [`TRANSLATION_GUIDE.md`](TRANSLATION_GUIDE.md) | Translator-facing guide: parent languages (EN semantic, DE fit + voice), voice, compact-label budgets, collisions, validation |
| [`ACCURACY.md`](ACCURACY.md) | User-facing accuracy explainer (what the AI numbers mean) |
| [`PRIVACY.md`](PRIVACY.md) | Privacy stance: no ads/analytics, local-first, API-key handling |
| [`ASSET_CREDITS.md`](ASSET_CREDITS.md) / [`NOTICE.md`](NOTICE.md) | Asset provenance, licenses |

## Process

| Doc | Contents |
|-----|----------|
| [`DEVELOPMENT.md`](DEVELOPMENT.md) | devenv/Nix setup, SDK, first-time build, device testing (adb over Wi-Fi, Maestro) |
| [`AI_POLICY.md`](AI_POLICY.md) | AI use policy: maintainer-authored, human-reviewed commits; product AI is opt-in |
| [`RELEASE.md`](RELEASE.md) | How a merge becomes a GitHub release; signing key; PWA deploy |
| [`DISTRIBUTION.md`](DISTRIBUTION.md) | Single build on GitHub releases; packages; update check |
| [`screenshots/`](screenshots/) | Chompass feature screenshots (real-device captures, dark only); not yet recaptured for AvenCals |

## Design & current state (read the Status line first)

| Doc | Status |
|-----|--------|
| [`GROUNDED_ENTRY.md`](GROUNDED_ENTRY.md) | **WIP: not production**, UI off via feature flag |
| [`ON_DEVICE_LLM.md`](ON_DEVICE_LLM.md) | Gemma on-device: production Tiers A/B behind a default-off Settings toggle |
| [`brand/logo-system.html`](brand/logo-system.html) | **reference** for the peach/plum palette; its compass mark is the former Chompass logo, replaced by « C qui devient A » (see [`ASSET_CREDITS.md`](ASSET_CREDITS.md)) |

## Benchmarks

| Doc | Contents |
|-----|----------|
| [`FOOD_ACCURACY_BENCHMARK.md`](FOOD_ACCURACY_BENCHMARK.md) | Benchmark methodology + harness docs |
| [`benchmarks/food_accuracy/`](benchmarks/food_accuracy/README.md) | Harness code (uv-run), manifests, scorers |
| [`benchmarks/body_fat/`](benchmarks/body_fat/README.md) | **WIP**: BF% estimation research (formulas vs BYOK/local LLM; Track A first) |
