# android/: the Kotlin app

Local rules only. The root `AGENTS.md` is the rulebook. Not a Gradle project yet: that is Phase A1, which adds the commands here.

- Six Gradle modules: `app` (the features inside), `core` (plain Kotlin, no Android), `data`, `remote`, `signcheck`, `ui`.
- Libraries are declared `implementation`, not `api`. Parts are wired by hand; no Hilt.
- Source folders leave out the common package start, so `features/home` sits straight under `src/main/kotlin/`.
- The parts, what each may use, and the features are in the vault `_project/architecture/code-structure.md` § 3. A feature never uses another feature; it opens one through the app's navigation, handing over IDs only.
- **Reuse the `ui` module, never rebuild it.** Before making a button, dialog, dropdown, field, toast, loading, empty or error state or any other visual piece, use the one in `:ui`. If `:ui` lacks it, add it there with its gallery entry; never put a copy inside a feature. Rule: code-structure.md § 3.
- `core` is plain code: no screen, storage, network or camera. It never reads the clock or makes a random number; both are handed in.
- `signcheck` has no network code and never names another sign (FR-41, FR-42). Only `remote` talks to Supabase, and a guest never reaches it (NFR-20).

## Commands
Run in `android/` unless said otherwise. JDK 17 or newer (the laptop has Temurin 21). The SDK is found through `ANDROID_HOME` (`C:\AndroidSDK`); `local.properties` is never committed. The versions live in `gradle/libs.versions.toml`.

| Command | What it does |
|---|---|
| `./gradlew :app:assembleDebug` | Builds the debug app into `app/build/outputs/apk/debug/`. The first run downloads Gradle through the wrapper. |
| `./gradlew test` | Unit tests of every module (JUnit 4). |
| `./gradlew installDebug` | Installs the debug app on the running emulator or phone. |
| `adb shell am start -n ph.fslquest.app/.MainActivity` | Opens the app. |

- **App ID:** `ph.fslquest.app` (owner, 2026-12-01). Each module's `namespace` is `ph.fslquest.<module>`; a source folder still starts at the feature, without the app ID.
- **Platform:** built against Android 37.1 (`compileSdk { version = release(37) { minorApiLevel = 1 } }`), oldest Android 10 (`minSdk 29`, NFR-34).
- **Modules** (code-structure § 3, all `implementation(project(...))`): `core` is a Kotlin/JVM module with no Android; `data` uses `core`; `remote` uses `core` and `data`; `signcheck` uses `core`; `ui` uses none of ours; `app` uses all five. A module that uses one it may not see does not compile.
- **Kotlin** is AGP's built-in Kotlin: no `org.jetbrains.kotlin.android` plugin. The Compose compiler plugin is on `:app`.
