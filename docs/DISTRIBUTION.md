# Distribution builds

AvenCals ships **one Gradle build**, published as a signed APK on [GitHub releases](https://github.com/vialaenzo/AvenCals/releases). It is not on F-Droid or Google Play. How a release is made: [`RELEASE.md`](RELEASE.md).

| Package | Build | Use |
|---------|-------|-----|
| `app.avencals` | release (signed by the release workflow) | The app you install; installs next to Chompass (`app.chompass`) |
| `app.avencals.debug` | debug | Development builds and the CI `AvenCals-debug-apk` artifact; installs next to the release |

## Build commands

| Goal | Gradle task | Output |
|------|-------------|--------|
| Debug | `:app:assembleDebug` | `android/app/build/outputs/apk/debug/` (universal and per-ABI) |
| Release | `:app:assembleRelease` | `android/app/build/outputs/apk/release/app-universal-release.apk` |

Inside devenv: `build-debug` and `build-release`.

The release APK is ARM only (arm64-v8a and armeabi-v7a); x86 and x86_64 stay in the debug build for emulators. A release build needs `android/keystore.properties` (see [`RELEASE.md`](RELEASE.md)); the CI writes it from the repository secrets.

## Updates

The app checks `https://api.github.com/repos/vialaenzo/AvenCals/releases/latest` (Settings → About, and the update notification) and opens the release page when a newer version exists. Obtainium tracks the same releases.

## Google Play flavor (disabled)

Chompass removed its former **`play` product flavor** (Play Core in-app review, in-app update, Play Store update checks). The single build keeps no-op stubs in `src/main/`: in-app review does nothing, and the update check reads the GitHub releases instead.

## Dependencies note

The build omits the proprietary **Google Play Core** libraries. Barcode scanning uses FOSS **zxing-cpp** (Apache-2.0).

The on-device LLM runtime (`litertlm-android`) is bundled; the Gemma model itself is an opt-in runtime download. See [`ON_DEVICE_LLM.md`](ON_DEVICE_LLM.md).
