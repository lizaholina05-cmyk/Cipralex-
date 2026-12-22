# Cipracon

Cipracon is an independently maintained **Android-only fork** of [Octocon](https://github.com/OctoconDev/app). It retains the original MIT licence and copyright notice in [LICENSE.txt](LICENSE.txt).

This repository contains the Android application and the shared Kotlin/Compose code required to build it. Desktop, iOS, WebAssembly, and website projects are not maintained here.

## Project structure

- `androidApp/` — Android application, widgets, Firebase integration, and app resources.
- `shared/` — application UI, navigation, business logic, API models, and Android platform implementations.
- `baselineprofile/` — Android Macrobenchmark and baseline-profile configuration.
- `color_picker/`, `krop/`, `kotlix/`, `multiplatform-markdown-renderer/`, and `multiplatform-markdown-renderer-m3/` — Android-compatible modules used by the app.

## Build

Open the repository root in a recent Android Studio version with the Android SDK and JDK 17 installed.

Build a debug APK:

```bash
./gradlew :androidApp:assembleDebug
```

Build a release APK:

```bash
./gradlew :androidApp:assembleRelease
```

Run unit tests:

```bash
./gradlew :shared:testDebugUnitTest :androidApp:testDebugUnitTest
```

The GitHub Actions workflow builds the Android APK and runs JVM unit tests on pushes and pull requests.

## Licences and attribution

Cipracon is based on Octocon and preserves its original MIT licence and copyright notice. Third-party dependencies and bundled fonts have their own terms; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and the files in [LICENSES](LICENSES).

The MIT licence does not grant rights to third-party trademarks, logos, or artwork.
