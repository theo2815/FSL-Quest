"""The Android walls (UB-09). Usage: python -X utf8 tools/android_walls.py android

Holds the lines of code-structure.md § 3 that Gradle's module list does not hold by itself:
- Kotlin, every module and source set: a network library only in :remote (so never in :signcheck); :core has no
  Android or androidx import.
- Kotlin in core/src/main/kotlin/: never reads the clock or makes a random number (the clock, java.time's now, an
  import or full name of kotlin.random, java.util.Random, SecureRandom or UUID, Math.random); both are handed in.
- Kotlin in app/src/*/kotlin/features/<feature>/: never names another feature (it opens one through the app's
  navigation); no Material 3 (it lives in :ui); no clickable, toggleable, selectable, BasicTextField, Dialog or Popup
  (the ui pieces own them); no sound class. The accuracy-test screens (features/accuracytest/) only under
  app/src/study/, so they exist only in a study build (S2-17, FR-129).
- Kotlin outside signcheck/src/debug/, signcheck/src/testDebug/, app/src/test/ and app/src/debug/: never names the
  stand-in checker (ScriptedChecker, or its mark FSLQ-STANDIN even in a string or a comment), a made-up camera result
  (S3-21a, FR-40).
- Build files: no module declares a library `api`; Material 3 only in :ui; every library and plugin comes from the
  version list (libs.*), which tools/deps.py checks.
- The merged manifest of every variant built (each folder under merged_manifests/, S2-17) asks only for the permissions
  of ALLOWED (ACCESS_NETWORK_STATE and CAMERA) and keeps every android.hardware.camera* feature required="false" (the
  camera permission with no camera feature line counts as required); INTERNET waits for S4. Also let through:
  a signature permission the app declares for itself (androidx.core adds DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION):
  only an app signed with our key can hold it, so it asks the user and the system for nothing. Its <application> has
  android:allowBackup="false", so no copy of the saved rows leaves the phone (F-082). Run after a build: at least one
  folder ends in Debug and one in Release.
- The merged manifest of :signcheck (merged_manifest/*/process*Manifest/AndroidManifest.xml, S3-08) never asks for
  android.permission.INTERNET (only :remote may, and only from S4; F-276).
Typed words and colour values in features are tools/rawtext.py; the libraries themselves are tools/deps.py.
Prints a FAIL line per find, then RESULT PASS or RESULT FAIL.
"""
import re, sys
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True  # no tools/__pycache__ left in the repo
from rawtext import kotlin_split  # noqa: E402

NETWORK = re.compile(r'(?<![\w.])(java\.net|javax\.net|okhttp3|okio|retrofit2|io\.ktor|io\.github\.jan\.supabase|io\.supabase'
                     r'|android\.net\.http|org\.apache\.http|com\.android\.volley|org\.chromium\.net|com\.google\.firebase'
                     r'|java\.nio\.channels\.SocketChannel)\b')
ANDROID = re.compile(r'(?<![\w.])(android|androidx)\.[\w.]*\w')
CLOCK = re.compile(r'\b(System\.currentTimeMillis|System\.nanoTime|(Instant|LocalDate|LocalDateTime|LocalTime|ZonedDateTime'
                   r'|OffsetDateTime)\.now|Clock\.System|Math\.random)\b'
                   r'|(?<![\w.])(kotlin\.random|java\.util\.Random|java\.security\.SecureRandom|java\.util\.UUID)\b')
FEATURE = re.compile(r'\bfeatures\.(\w+)')
MATERIAL = re.compile(r'\bandroidx\.compose\.material3?\b')
RAW_UI = re.compile(r'\b(clickable|combinedClickable|toggleable|triStateToggleable|selectable|BasicTextField'
                    r'|BasicSecureTextField|Dialog|Popup)\b')
SOUND = re.compile(r'\b(MediaPlayer|SoundPool|AudioTrack|ToneGenerator|Ringtone|RingtoneManager|ExoPlayer|playSoundEffect)\b'
                   r'|(?<![\w.])(android\.media|androidx\.media3?)\.[\w.]*\w')
API = re.compile(r'\bapi\s*\(')
MATERIAL_DEP = re.compile(r'material3')
TYPED_DEP = re.compile(r'\b\w*([iI]mplementation|[aA]pi|[cC]ompileOnly|[rR]untimeOnly|kapt|ksp)\s*\(\s*"')
STANDIN = re.compile(r'\bScriptedChecker\b|FSLQ-STANDIN')
TYPED_PLUGIN = re.compile(r'\b(id|kotlin)\s*\(\s*"')
NS = '{http://schemas.android.com/apk/res/android}'


def at(src, i):
    return src.count('\n', 0, i) + 1


def kotlin(android, f):
    rel = f.relative_to(android).as_posix()
    module = rel.split('/')[0]
    src = f.read_text('utf-8')
    code, _ = kotlin_split(src)
    finds = []
    if module != 'remote':
        finds += [(m.start(), 'network code (%s) is only for :remote' % m.group(1)) for m in NETWORK.finditer(code)]
    if module == 'core':
        finds += [(m.start(), ':core is plain Kotlin: no Android import (%s)' % m.group(0)) for m in ANDROID.finditer(code)]
        if rel.startswith('core/src/main/'):
            finds += [(m.start(), ':core never reads the clock or makes a random number (%s): both are handed in' % m.group(0))
                      for m in CLOCK.finditer(code)]
    feature = re.match(r'app/src/[^/]+/kotlin/features/(\w+)/', rel)
    if feature:
        own = feature.group(1)
        finds += [(m.start(), 'names feature %s: a feature opens another only through the app\'s navigation' % m.group(1))
                  for m in FEATURE.finditer(code) if m.group(1) != own]
        finds += [(m.start(), 'Material is only for :ui; use the ui piece') for m in MATERIAL.finditer(code)]
        finds += [(m.start(), '%s belongs to the ui pieces; use the one in :ui' % m.group(1)) for m in RAW_UI.finditer(code)]
        finds += [(m.start(), 'sound (%s): the app never plays or needs a sound' % m.group(0)) for m in SOUND.finditer(code)]
        if own == 'accuracytest' and not rel.startswith('app/src/study/'):
            finds.append((0, 'the accuracy-test screens belong under app/src/study/: only a study build holds them'))
    if not rel.startswith(('signcheck/src/debug/', 'signcheck/src/testDebug/', 'app/src/test/', 'app/src/debug/')):
        finds += [(m.start(), 'the stand-in checker is only for signcheck/src/debug, tests and debug samples (%s)' % m.group(0))
                  for m in STANDIN.finditer(src)]
    return ['FAIL %s:%d %s' % (rel, at(src, i), what) for i, what in sorted(finds)]


def build_file(android, f):
    rel = f.relative_to(android).as_posix()
    src = re.sub(r'(^|\s)//[^\n]*', lambda m: m.group(1), f.read_text('utf-8'))
    src = re.sub(r'/\*.*?\*/', lambda m: '\n' * m.group(0).count('\n'), src, flags=re.S)
    finds = [(m.start(), 'declares api: libraries and modules are implementation (code-structure § 3)') for m in API.finditer(src)]
    if rel != 'ui/build.gradle.kts':
        finds += [(m.start(), 'Material 3 is only for :ui') for m in MATERIAL_DEP.finditer(src)]
    finds += [(m.start(), 'a library typed in a build file: take it from the version list (libs.*)') for m in TYPED_DEP.finditer(src)]
    finds += [(m.start(), 'a plugin typed in a build file: take it from the version list (alias(libs.plugins.*))')
              for m in TYPED_PLUGIN.finditer(src)]
    return ['FAIL %s:%d %s' % (rel, at(src, i), what) for i, what in sorted(finds)]


# NFR-20 (S2-35): a guest run opens no socket because this one permission and the NETWORK wall above leave the app no
# way to the network; a JVM test that catches sockets would itself need java.net, which the wall refuses outside :remote.
# shortcut: the Android proof is the manifest and the walls, no run on a device; add a capture when a phone or emulator test exists
# The app asks for exactly these permissions, each with its reason. S4 adds one line for INTERNET (design § 9); never add one here without the owner.
ALLOWED = {'android.permission.ACCESS_NETWORK_STATE': 'FR-125, D5e: reads whether the phone is online',
           'android.permission.CAMERA': 'FR-42, S3: the camera check of Sign Check; the video stays on the device'}


def manifests(android):
    files = sorted((android / 'app/build/intermediates/merged_manifests').glob('*/*/AndroidManifest.xml'))
    fails = ['FAIL no merged manifest for a %s build: build one first (gradlew :app:assembleDev%s)' % (end, end)
             for end in ('Debug', 'Release') if not any(f.parent.parent.name.lower().endswith(end.lower()) for f in files)]
    for f in files:
        rel = f.relative_to(android).as_posix()
        root = ET.parse(f).getroot()
        own = {p.get(NS + 'name') for p in root.iter('permission')
               if 'signature' in (p.get(NS + 'protectionLevel') or '')
               and (p.get(NS + 'name') or '').startswith(root.get('package', '?') + '.')}
        asked = [p.get(NS + 'name') for tag in ('uses-permission', 'uses-permission-sdk-23', 'uses-permission-sdk-m')
                 for p in root.iter(tag)]
        fails += ['FAIL %s asks for the permission %s: the app asks only for %s' % (rel, name, ', '.join(sorted(ALLOWED)))
                  for name in asked if name not in own | set(ALLOWED)]
        features = [(feat.get(NS + 'name') or '', feat.get(NS + 'required')) for feat in root.iter('uses-feature')]
        # The camera permission alone makes the store take the camera as required (F-246).
        if 'android.permission.CAMERA' in asked and 'android.hardware.camera' not in dict(features):
            features.append(('android.hardware.camera', None))
        fails += ['FAIL %s asks for the feature %s as required: a phone with no camera must still install (F-246)' % (rel, name)
                  for name, required in features if name.startswith('android.hardware.camera') and required != 'false']
        app = root.find('application')
        if app is None or app.get(NS + 'allowBackup') != 'false':
            fails.append('FAIL %s <application> must set android:allowBackup="false" (F-082)' % rel)
    return fails, len(files)


def signcheck_manifests(android):
    files = sorted((android / 'signcheck/build/intermediates/merged_manifest').glob('*/process*Manifest/AndroidManifest.xml'))
    if not files:
        return ['FAIL no merged manifest for :signcheck: build one first (gradlew :app:assembleDevDebug)']
    fails = ['FAIL no merged %s manifest for :signcheck: build one first (gradlew :app:assembleDev%s)' % (end.lower(), end)
             for end in ('Debug', 'Release') if not any(f.parent.parent.name.lower() == end.lower() for f in files)]
    for f in files:
        rel = f.relative_to(android).as_posix()
        root = ET.parse(f).getroot()
        for tag in ('uses-permission', 'uses-permission-sdk-23', 'uses-permission-sdk-m'):
            for p in root.iter(tag):
                if p.get(NS + 'name') == 'android.permission.INTERNET':
                    fails.append('FAIL %s asks for the permission android.permission.INTERNET: only :remote may, and only from S4 (F-276)'
                                 % rel)
    return fails


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    android = Path(sys.argv[1]).resolve()
    # Gradle compiles src/*/java/ too, so a file there must not slip past the walls (S3-21a).
    kts = sorted(f for d in ('kotlin', 'java') for ext in ('kt', 'java') for f in android.glob('*/src/*/%s/**/*.%s' % (d, ext)))
    builds = sorted(android.glob('*/build.gradle.kts')) + [android / 'build.gradle.kts', android / 'settings.gradle.kts']
    fails = [line for f in kts for line in kotlin(android, f)]
    fails += [line for f in builds for line in build_file(android, f)]
    more, found = manifests(android)
    fails += more + signcheck_manifests(android)
    print('\n'.join(fails) if fails else 'PASS %d Kotlin files, %d build files and %d merged manifests hold the walls'
          % (len(kts), len(builds), found))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
