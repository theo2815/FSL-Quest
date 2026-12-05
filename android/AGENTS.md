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
| `adb shell am start -n ph.fslquest.app/.MainActivity --es lesson lesson-alphabet-1` | Opens Lesson 1 (temporary, until S2-22). |
| `python -X utf8 tools/gen_android.py` (in the code folder) | Rewrites `ui/.../theme/Tokens.kt`, `ui/src/main/res/drawable/ic_*.xml` and `data/.../TextKeys.kt` from `shared/`. Run it after any change in `shared/` and commit what it rewrites; never edit those files by hand. `--check` fails when one is stale. |
| `python -X utf8 tools/verify.py android` (in the code folder) | Every Android check; ends `RESULT PASS` or `RESULT FAIL`. |
| `python -X utf8 tools/selftest/android.py` (in the code folder) | Proves each wall below stops a planted mistake, on a temporary copy; the repo is never changed. |

- **The walls** (UB-09), run by `verify.py android` after the build:
  - Gradle: a module sees only the modules it lists, and a library declared `implementation` does not leak. Material 3 goes into `:ui` only, so a feature that calls a Material `Button`, `AlertDialog`, `TextField` or `DropdownMenu` does not compile (`Unresolved reference 'material3'`).
  - `tools/android_walls.py android`: network code only in `:remote`; no Android import in `:core`; a feature never names another feature (`features.<other>`); in `features/` no Material, no `clickable`, `toggleable`, `selectable`, `BasicTextField`, `Dialog`, `Popup` (use the `:ui` piece), no sound class; no `api(...)`; Material 3 only in `ui/build.gradle.kts`; every library and plugin from the version list (`libs.*`), never typed as a string; the merged debug and release manifests ask only for `ACCESS_NETWORK_STATE` (S2, D5e; the camera and internet permissions wait for S3 and S4; the app's own signature permission that androidx.core adds is let through) and set `allowBackup="false"`.
  - `tools/rawtext.py android/app/src`: in `features/`, no words in a string (use `text.t(TextKeys...)`; `*Samples.kt` and annotation strings are left out) and no colour value (`Color(...)`, `Color.Red`, `0xAARRGGBB`, `"#hex"`; use `Tokens.*`).
  - `tools/deps.py android/gradle/libs.versions.toml tools/deps-allowed.json`: every library (`group:name`) and plugin id in the version list is in the `android` list. A library or plugin from the plan's § Tools is added there when a task first needs it.

- **The gallery** (UB-10), debug build only: a second launcher, "FSL QUEST Gallery" (`app/src/debug/kotlin/gallery/`). It lists every `:ui` piece and every screen sample, with EN, FIL, CEB and a character switch; a sample's events open the state its `leads` names, and back returns. Open it with `adb shell am start -n ph.fslquest.app/.gallery.GalleryActivity` after `./gradlew installDebug`.
  - **A `:ui` piece** adds `ui/src/debug/kotlin/gallery/<Piece>Gallery.kt` (every state) and one line to `pieces` in `app/src/debug/kotlin/gallery/Entries.kt`: `piece("Button") { text -> ButtonGallery(...) }` (the app hands it the words, since `:ui` cannot see `:data`).
  - **The frames** (UB-18): `AppFrame` takes bottom tabs, a rail or a rail and a side panel from its own width divided by the font scale (under 600, from 600, from 1024 dp), and the pieces inside it (`TopBar`, `FocusScreen`, `CardScreen`, `SubNav`, `BuilderLayout`, `Sheet`) answer to that. The frame scrolls its content; `bar = { ActionRow(sticky = true) { ... } }` stays under it; `BuilderLayout` scrolls itself and sits in `AppFrame(scrolls = false)`. A gallery entry puts a frame in `Shot` (`ui/src/debug/kotlin/gallery/GalleryParts.kt`), a box of a phone's height. An open `Sheet` draws in its own window, which the checks cannot see; with `LocalSheetInPlace provides true` it draws in place (the Sheet entry does this; a screen sample that shows a sheet open does the same).
  - **A screen** adds `app/src/debug/kotlin/features/<feature>/<Name>Samples.kt`: `val homeScreenSamples = Samples("FSLQ-SAMPLE", listOf(Sample(mockup = "scr-09a", leads = mapOf("onStart" to "scr-11a")) { text, on -> HomeScreen(state, text, onStart = on("onStart")) }))`, and one line to `sampleFiles` in `Entries.kt`. Write `mockup = "..."` by name: `tools/states.py` reads it. `GalleryListTest` fails when a file is not listed.
  - **Marks** are test tags with the website's names, set inside the `:ui` pieces: `instruction`, `status` or `status=<value>` (`status=miss`), `camera-step`, `skip`, `mascot`, `icon` (set by `Icon`); the gallery sets `entry` and `screen=SCR-nn`. `Mascot` draws nothing when `LocalCharacterShown` (theme) is false; the gallery's character switch sets it.
- **The gallery checks** (`app/src/test/kotlin/gallery/`, run by `./gradlew test` with Robolectric, no emulator): on every entry in en, fil and ceb, under reduced motion: accessibility (the Accessibility Test Framework through `roborazzi-accessibility-check`; Compose's own runner skips under Robolectric), overflow (320, 360, 600, 1024, 1920 dp and 320 dp at text scale 2: past the side, sideways scroll, words cut off), targets (48 by 48 dp at 360 dp), status (an `icon` and words), skip (a visible, tappable "Skip for now" in the entry's language), no-character (an `instruction` in view with the character off), motion (the picture is the same a moment later). `GallerySelfTest` proves each one on every run: all pass on the Good fixture and each fails on the Bad one. `verify.py android` reads the JUnit reports and prints one line per check.
  - **The flows** (UB-65, `FlowsTest.kt`, the website's `web/tests/flows.spec.ts`): each flow of the vault's flows notes is tapped through in the gallery by the English words on its buttons (a control's text or its spoken name), and three tap counts hold: 5 to the first sign card, 3 to join a class, 4 to a first class code. While a sheet is open, only its controls count. `verify.py android` prints it as `flows`.
  - `REVIEW=UB-nn ./gradlew :app:testDebugUnitTest` (PowerShell: `$env:REVIEW="UB-nn"; ./gradlew ...`) saves the pictures into `review/UB-nn/android/` of the code folder: 360 and 1024 dp in English, 360 dp in the others, and a grey one; a piece is cut to its height. Gradle reruns the tests when `REVIEW` changes.
  - The tests run on Robolectric's own Android 37 and download it once (237 MB) into the temp folder (`robolectric-m2`): Robolectric 4.18.1 cannot save it under a user folder with a space.
- **The release file** holds no sample and no gallery: `python -X utf8 tools/no_samples.py android/app/build/outputs/apk/release/app-release-unsigned.apk`; `python -X utf8 tools/states.py android [SCR-nn ...|--all]` counts the drawn states with a sample. Both run in `verify.py android`; `tools/selftest/gallery.py` proves them.

- **Theme** (`ui/.../theme/Theme.kt`): wrap content in `FslTheme { }`. It gives `LocalType` (body and display text styles, the packed fonts) and `LocalMotion` (motion times; `reduced` is true when the phone's animations are off). Colours, sizes and times are `Tokens.*` (the CSS name in camelCase).
- **Words** (`data/.../Text.kt`): `text.t(TextKeys.s01_title)`, slots as `text.t(key, Slots.name to "Ana")` (`Slots` is generated beside `TextKeys`, so a feature types no slot name; UB-33); `text.inLang(Lang.FIL)` for another language. A key or a slot that does not exist does not compile.
- **Icons:** `Icon(R.drawable.ic_tree_palm)` from `:ui`, tinted with the text colour unless a colour token is given.
- **Shared files in the app:** the build copies `shared/fonts/` (with their licences) and `shared/text/` into the app's assets (`fonts/`, `text/`); nothing is copied by hand.

- **App ID:** `ph.fslquest.app` (owner, 2026-12-01). Each module's `namespace` is `ph.fslquest.<module>`; a source folder still starts at the feature, without the app ID.
- **Platform:** built against Android 37.1 (`compileSdk { version = release(37) { minorApiLevel = 1 } }`), oldest Android 10 (`minSdk 29`, NFR-34).
- **Modules** (code-structure § 3, all `implementation(project(...))`): `core` is a Kotlin/JVM module with no Android; `data` uses `core`; `remote` uses `core` and `data`; `signcheck` uses `core`; `ui` uses none of ours; `app` uses all five. A module that uses one it may not see does not compile.
- **Kotlin** is AGP's built-in Kotlin: no `org.jetbrains.kotlin.android` plugin. The Compose compiler plugin is on `:app`.
