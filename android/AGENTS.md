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
| `adb shell am start -n ph.fslquest.app/.MainActivity` | Opens the app. Add `--es lang fil` or `--es lang ceb` for another text language (until Settings stores it, S2). |
| `python -X utf8 tools/gen_android.py` (in the code folder) | Rewrites `ui/.../theme/Tokens.kt`, `ui/src/main/res/drawable/ic_*.xml` and `data/.../TextKeys.kt` from `shared/`. Run it after any change in `shared/` and commit what it rewrites; never edit those files by hand. `--check` fails when one is stale. |
| `python -X utf8 tools/verify.py android` (in the code folder) | Every Android check; ends `RESULT PASS` or `RESULT FAIL`. |
| `python -X utf8 tools/selftest/android.py` (in the code folder) | Proves each wall below stops a planted mistake, on a temporary copy; the repo is never changed. |

- **The walls** (UB-09), run by `verify.py android` after the build:
  - Gradle: a module sees only the modules it lists, and a library declared `implementation` does not leak. Material 3 goes into `:ui` only, so a feature that calls a Material `Button`, `AlertDialog`, `TextField` or `DropdownMenu` does not compile (`Unresolved reference 'material3'`).
  - `tools/android_walls.py android`: network code only in `:remote`; no Android import in `:core`; a feature never names another feature (`features.<other>`); in `features/` no Material, no `clickable`, `toggleable`, `selectable`, `BasicTextField`, `Dialog`, `Popup` (use the `:ui` piece), no sound class; no `api(...)`; Material 3 only in `ui/build.gradle.kts`; every library and plugin from the version list (`libs.*`), never typed as a string; the merged debug and release manifests ask for no permission (the app's own signature permission that androidx.core adds is let through).
  - `tools/rawtext.py android/app/src`: in `features/`, no words in a string (use `text.t(TextKeys...)`; `*Samples.kt` and annotation strings are left out) and no colour value (`Color(...)`, `Color.Red`, `0xAARRGGBB`, `"#hex"`; use `Tokens.*`).
  - `tools/deps.py android/gradle/libs.versions.toml tools/deps-allowed.json`: every library (`group:name`) and plugin id in the version list is in the `android` list. A library or plugin from the plan's § Tools is added there when a task first needs it.

- **Theme** (`ui/.../theme/Theme.kt`): wrap content in `FslTheme { }`. It gives `LocalType` (body and display text styles, the packed fonts) and `LocalMotion` (motion times; `reduced` is true when the phone's animations are off). Colours, sizes and times are `Tokens.*` (the CSS name in camelCase).
- **Words** (`data/.../Text.kt`): `text.t(TextKeys.s01_title)`, slots as `text.t(key, "name" to "Ana")`; `text.inLang(Lang.FIL)` for another language. A key that does not exist does not compile.
- **Icons:** `Icon(R.drawable.ic_tree_palm)` from `:ui`, tinted with the text colour unless a colour token is given.
- **Shared files in the app:** the build copies `shared/fonts/` (with their licences) and `shared/text/` into the app's assets (`fonts/`, `text/`); nothing is copied by hand.

- **App ID:** `ph.fslquest.app` (owner, 2026-12-01). Each module's `namespace` is `ph.fslquest.<module>`; a source folder still starts at the feature, without the app ID.
- **Platform:** built against Android 37.1 (`compileSdk { version = release(37) { minorApiLevel = 1 } }`), oldest Android 10 (`minSdk 29`, NFR-34).
- **Modules** (code-structure § 3, all `implementation(project(...))`): `core` is a Kotlin/JVM module with no Android; `data` uses `core`; `remote` uses `core` and `data`; `signcheck` uses `core`; `ui` uses none of ours; `app` uses all five. A module that uses one it may not see does not compile.
- **Kotlin** is AGP's built-in Kotlin: no `org.jetbrains.kotlin.android` plugin. The Compose compiler plugin is on `:app`.
