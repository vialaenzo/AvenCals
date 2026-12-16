# Releasing AvenCals

Merging a pull request into `main` is the release. There is no manual tagging, packaging or upload step.

## How a release happens

1. Work happens on a branch, one pull request per change.
2. [`ci.yml`](../.github/workflows/ci.yml) runs on the pull request: Android unit tests, a debug APK (downloadable as the `AvenCals-debug-apk` artifact), the PWA tests and typecheck, and the repository checks.
3. Merging into `main` starts [`release.yml`](../.github/workflows/release.yml), which:
   - picks the next version: `<base>.N`, where `<base>` comes from `android/app/build.gradle.kts` (`6.3.1`) and `N` is one above the highest existing tag `v<base>.N`. The versionCode is `base × 100 + N` (`124NN`);
   - builds the signed release APK (ARM only: arm64-v8a and armeabi-v7a);
   - publishes the GitHub release `v<version>` with `AvenCals-<version>-universal.apk` and `SHA256SUMS`.
4. The app's update check (Settings → About) and Obtainium both read `releases/latest`.

Releases queue up instead of racing: two merges in a row give two consecutive versions.

## Signing key

The release key was generated once and lives outside the repository. The workflow reads it from four repository secrets: `AVENCALS_KEYSTORE_B64` (the keystore, base64), `AVENCALS_STORE_PASSWORD`, `AVENCALS_KEY_ALIAS` and `AVENCALS_KEY_PASSWORD`.

Back the keystore up offline. Every release must be signed with the same key: Android refuses to update an app signed with another key, so losing it means uninstalling and reinstalling (export the diary first).

For a local release build, copy `android/keystore.properties.template` to `android/keystore.properties` and fill it in. Never commit either file.

## Following a new Chompass version

After merging a new upstream Chompass version, update the base literals in `android/app/build.gradle.kts` (`avencalsVersionName` / `avencalsVersionCode`, e.g. `6.3.2.1` / `12501`). The next release then starts again at `.1` on the new base. `N` cannot go past 99 on one base.

## Web app (PWA)

`web/app/` is static: deploying means copying it to the web server. Before copying a change to the app shell:

- bump `CACHE_NAME` in `web/app/sw.js`, so installed copies fetch the new files;
- when the version changes, bump `APP_VERSION` in `web/app/src/lib/version.js` and its copy in `web/app/sw.js` (a test fails if they differ).

Copy without deleting files on the server (no `rsync --delete`), and keep the PWA and the Android app on the same sync format: an older client refuses a sync file written by a newer one.

## Offline food packs

The offline barcode packs are not part of app releases. They are published as the GitHub pre-release `offline-index-<date>`, and the app picks the newest such tag. `scripts/build_usda_gtin_index.py` and `scripts/build_off_country_index.py` print the `gh release create` command for a new pack.

## Screenshots

[`screenshots/`](screenshots/) still holds Chompass captures. `scripts/capture_device_screenshots.sh` (captures from a real device) and `scripts/export_release_screenshots.sh` come from Chompass: they still target the old debug package and drive the Coach tab, which AvenCals removed. Update them before the next capture.

## Calculation changes

Before shipping a formula, constant or guardrail change:

1. Update the implementation, and [`NutritionConstants.kt`](../android/app/src/main/java/app/chompass/models/NutritionConstants.kt) when it applies.
2. Update [`CALCULATION_METHODS.md`](CALCULATION_METHODS.md) (formula register and policy table).
3. Update the in-app strings (`settings_calc_*` in `strings.xml`) if the change is visible.
4. Add or adjust the unit tests under `android/app/src/test/`, and the PWA mirror under `web/app/src/lib/chompass-core/` with the shared fixtures in `testdata/parity/`.
5. Describe the user impact in the pull request.

## APK size

The universal release APK is about 30 MB (31.5 MB for 6.3.1.35). The largest part is the on-device LLM runtime (`litertlm-android`). The Gemma model itself (2.4 GB or more) is never bundled: it is downloaded at runtime.
