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
- Kotlin outside app/src/dev/ and app/src/test/: never names the test-only login (TestLogin, or its mark FSLQ-TESTLOGIN
  even in a string or a comment), so only a dev build compiles it (S4-28, F-345).
- Kotlin and Java, every module and source set: no FileProvider and no share intent, so nothing hands a file to another
  app (F-283). In :data and :signcheck also no file-write or recorder API (F-282); the study build's counts file is
  written in :app.
- Build files: no module declares a library `api`; Material 3 only in :ui; every library and plugin comes from the
  version list (libs.*), which tools/deps.py checks. Only :remote names a library that can send (SENDERS of
  tools/deps.py), by its alias, in a bundle or by its group; no build script of another name or kind, and none that
  applies another script, because nothing here would read it (S4-07, F-305).
- The merged manifest of every variant built (each folder under merged_manifests/, S2-17) asks only for the permissions
  of ALLOWED (ACCESS_NETWORK_STATE and CAMERA) and keeps every android.hardware.camera* feature required="false" (the
  camera permission with no camera feature line counts as required); INTERNET waits for S4. Also let through:
  a signature permission the app declares for itself (androidx.core adds DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION):
  only an app signed with our key can hold it, so it asks the user and the system for nothing. Its <application> has
  android:allowBackup="false", so no copy of the saved rows leaves the phone (F-082). Run after a build: at least one
  folder ends in Debug and one in Release.
  It holds only the components of ALLOWED_COMPONENTS (the gallery and the test activity only in a dev or study debug
  build), only those of ALLOWED_EXPORTED are open to other apps, and it has no FileProvider, no cleartext traffic, no
  networkSecurityConfig and no <queries> (F-287). A dev build alone may set DEV_NETWORK_CONFIG (S4-28, F-344), whose one
  file, under app/src/dev/, allows plain http only to 10.0.2.2, the laptop seen from the emulator.
- The merged manifest of :signcheck (merged_manifest/*/process*Manifest/AndroidManifest.xml, S3-08) never asks for
  android.permission.INTERNET (only :remote may, and only from S4; F-276).
Typed words and colour values in features are tools/rawtext.py; the libraries themselves are tools/deps.py.
Prints a FAIL line per find, then RESULT PASS or RESULT FAIL.
"""
import re, sys, tomllib
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True  # no tools/__pycache__ left in the repo
from deps import SENDERS, banned_match, lib_name  # noqa: E402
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
TEST_LOGIN = re.compile(r'[tT]estLogin|FSLQ-TESTLOGIN')
SHARE_OR_PROVIDER = re.compile(r'\b(FileProvider|ShareCompat|ACTION_SEND(?:_MULTIPLE|TO)?|createChooser)\b'
                               r'|android\.intent\.action\.SEND(?:_MULTIPLE|TO)?')
FILE_WRITE_OR_RECORDER = re.compile(r'\b(MediaRecorder|MediaMuxer|MediaCodec|MediaStore|VideoCapture|ImageCapture|FileOutputStream'
                                    r'|androidx\.camera\.video|ParcelFileDescriptor'
                                    r'|FileWriter|RandomAccessFile|FileChannel|openFileOutput|openOutputStream'
                                    r'|writeBytes|writeText|appendText|appendBytes|PrintWriter'
                                    r'|BufferedWriter|AtomicFile'
                                    r'|Files\.(?:write\w*|newOutputStream|newBufferedWriter|newByteChannel|copy|move))\b'
                                    r'|\b(?:outputStream|bufferedWriter|printWriter|writer|copyTo|copyRecursively)\s*\(')
JAVA_TEXT = re.compile(r'//[^\n]*|/\*.*?\*/|"""(?:\\.|[^\\])*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'', re.S)
OTHER_SCRIPT = re.compile(r'\bapply\s*[({]\s*from\b')
TYPED_PLUGIN = re.compile(r'\b(id|kotlin)\s*\(\s*"')
NS = '{http://schemas.android.com/apk/res/android}'


def at(src, i):
    return src.count('\n', 0, i) + 1


def java_split(src):
    """kotlin_split for Java, whose comments do not nest and whose strings hold no ${...}."""
    return (JAVA_TEXT.sub(lambda m: re.sub(r'[^\n]', ' ', m.group(0)), src),
            [(m.start(), m.group(0)) for m in JAVA_TEXT.finditer(src) if m.group(0)[0] == '"'])


def kotlin(android, f):
    rel = f.relative_to(android).as_posix()
    module = rel.split('/')[0]
    src = f.read_text('utf-8')
    code, strings = (java_split if f.suffix == '.java' else kotlin_split)(src)
    # An intent action or a class can be named in a string too.
    finds = [(start + m.start(), 'FileProvider or share intent (%s) is forbidden (F-283)' % m.group(0))
             for start, text in [(0, code), *strings] for m in SHARE_OR_PROVIDER.finditer(text)]
    if module in ('data', 'signcheck'):
        finds += [(m.start(), 'file-write or recorder API (%s) is forbidden in :%s (F-282)' % (m.group(0), module))
                  for m in FILE_WRITE_OR_RECORDER.finditer(code)]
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
    if not rel.startswith(('app/src/dev/', 'app/src/test/')):
        finds += [(m.start(), 'the test-only login (%s) belongs under app/src/dev/: only a dev build holds it (F-345)' % m.group(0))
                  for m in TEST_LOGIN.finditer(src)]
    return ['FAIL %s:%d %s' % (rel, at(src, i), what) for i, what in sorted(finds)]


def sender_names(android):
    """(regex, name) for each way a build file can name a library of SENDERS: libs.a.b, "a-b", a bundle, its typed group."""
    cat = tomllib.loads((android / 'gradle/libs.versions.toml').read_text('utf-8'))
    named = {alias: lib_name(lib) for alias, lib in cat.get('libraries', {}).items() if banned_match(lib_name(lib), SENDERS)}
    for bundle, aliases in cat.get('bundles', {}).items():
        named.update({bundle: named[a] for a in aliases if a in named})
    return ([(re.compile(r'(?:\blibs\s*\.\s*(?:bundles\s*\.\s*)?|")%s\b' % r'\s*[-_.]\s*'.join(re.split('[-_.]', a))), name)
             for a, name in named.items()]
            + [(re.compile(r'(?<!exclude\(group = )"%s(?=[.:"])' % re.escape(group)), group) for group in SENDERS])


def build_file(android, f, senders):
    rel = f.relative_to(android).as_posix()
    src = re.sub(r'(^|\s)//[^\n]*', lambda m: m.group(1), f.read_text('utf-8'))
    src = re.sub(r'/\*.*?\*/', lambda m: '\n' * m.group(0).count('\n'), src, flags=re.S)
    finds = [(m.start(), 'declares api: libraries and modules are implementation (code-structure § 3)') for m in API.finditer(src)]
    if rel != 'ui/build.gradle.kts':
        finds += [(m.start(), 'Material 3 is only for :ui') for m in MATERIAL_DEP.finditer(src)]
    finds += [(m.start(), 'a library typed in a build file: take it from the version list (libs.*)') for m in TYPED_DEP.finditer(src)]
    finds += [(m.start(), 'a plugin typed in a build file: take it from the version list (alias(libs.plugins.*))')
              for m in TYPED_PLUGIN.finditer(src)]
    finds += [(m.start(), 'runs another script, which no wall reads') for m in OTHER_SCRIPT.finditer(src)]
    if rel != 'remote/build.gradle.kts':
        finds += [(m.start(), '%s can send data: it is only for :remote (F-305)' % name) for find, name in senders for m in find.finditer(src)]
    return ['FAIL %s:%d %s' % (rel, at(src, i), what) for i, what in sorted(finds)]


# NFR-20 (S2-35): a guest run opens no socket because this one permission and the NETWORK wall above leave the app no
# way to the network; a JVM test that catches sockets would itself need java.net, which the wall refuses outside :remote.
# shortcut: the Android proof is the manifest and the walls, no run on a device; add a capture when a phone or emulator test exists
# The app asks for exactly these permissions, each with its reason. S4 adds one line for INTERNET (design § 9); never add one here without the owner.
ALLOWED = {'android.permission.ACCESS_NETWORK_STATE': 'FR-125, D5e: reads whether the phone is online',
           'android.permission.CAMERA': 'FR-42, S3: the camera check of Sign Check; the video stays on the device'}

# F-287: every component a merged manifest may hold, by kind of build, so one that a library brings along is seen.
BASE_COMPONENTS = {'ph.fslquest.app.MainActivity', 'androidx.startup.InitializationProvider',
                   'androidx.room.MultiInstanceInvalidationService', 'androidx.profileinstaller.ProfileInstallReceiver',
                   'androidx.camera.core.impl.MetadataHolderService'}
TEST_MODE = 'ph.fslquest.app.features.accuracytest.AccuracyTestActivity'  # S3-30, FR-129: only a study build may hold it
ALLOWED_COMPONENTS = {'dev': BASE_COMPONENTS,
                      'study': BASE_COMPONENTS | {TEST_MODE},
                      'normal': BASE_COMPONENTS}
DEBUG_ONLY_COMPONENTS = {'ph.fslquest.app.gallery.GalleryActivity', 'androidx.activity.ComponentActivity'}  # dev and study only
ALLOWED_EXPORTED = {'ph.fslquest.app.MainActivity', 'androidx.profileinstaller.ProfileInstallReceiver', TEST_MODE}
DEV_NETWORK_CONFIG = 'network_security_config'
DEV_HOST = '10.0.2.2'
# androidx.startup runs each of these when the app starts, so one that a library brings along is seen too.
ALLOWED_INITIALIZERS = {'androidx.emoji2.text.EmojiCompatInitializer', 'androidx.lifecycle.ProcessLifecycleInitializer',
                        'androidx.profileinstaller.ProfileInstallerInitializer'}


def components(rel, variant, root, app):
    kind = re.match(r'[a-z]*', variant).group(0)
    debug_only = DEBUG_ONLY_COMPONENTS if variant.endswith('Debug') and kind != 'normal' else set()
    fails = []
    for c in app:
        if c.tag not in ('activity', 'activity-alias', 'service', 'receiver', 'provider'):
            continue
        name = c.get(NS + 'name') or ''
        if name.startswith('.'):
            name = root.get('package', '') + name
        if 'FileProvider' in name:
            fails.append('FAIL %s holds a FileProvider (%s): no file leaves the app (F-283)' % (rel, name))
        elif name not in ALLOWED_COMPONENTS.get(kind, set()) | debug_only:
            fails.append('FAIL %s holds the %s %s, which is not listed for %s (F-287)' % (rel, c.tag, name, variant))
        if c.get(NS + 'exported', 'false') != 'false' and name not in ALLOWED_EXPORTED | debug_only:
            fails.append('FAIL %s lets other apps open the %s %s: it must not be exported (F-287)' % (rel, c.tag, name))
        fails += ['FAIL %s runs %s when the app starts, which is not listed (F-287)' % (rel, m.get(NS + 'name'))
                  for m in c.iter('meta-data') if m.get(NS + 'value') == 'androidx.startup'
                  and m.get(NS + 'name') not in ALLOWED_INITIALIZERS]
    if app.get(NS + 'usesCleartextTraffic', 'false') != 'false':
        fails.append('FAIL %s <application> must not set android:usesCleartextTraffic (F-287)' % rel)
    if app.get(NS + 'networkSecurityConfig') not in (None, *(['@xml/' + DEV_NETWORK_CONFIG] if kind == 'dev' else [])):
        fails.append('FAIL %s <application> must not set android:networkSecurityConfig: only a dev build may, to @xml/%s (F-287, F-344)'
                     % (rel, DEV_NETWORK_CONFIG))
    if root.find('queries') is not None:
        fails.append('FAIL %s has <queries>: the app looks for no other app (F-287)' % rel)
    return fails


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
        if app is not None:
            fails += components(rel, f.parent.parent.name, root, app)
    return fails, len(files)


def network_configs(android):
    fails = []
    for f in sorted(android.glob('*/src/*/res/xml*/%s.xml' % DEV_NETWORK_CONFIG)):
        rel = f.relative_to(android).as_posix()
        if not rel.startswith('app/src/dev/'):
            fails.append('FAIL %s belongs under app/src/dev/ alone (F-344)' % rel)
            continue
        root = ET.parse(f).getroot()
        base = root.find('base-config')
        if base is None or base.get('cleartextTrafficPermitted') != 'false':
            fails.append('FAIL %s <base-config> must set cleartextTrafficPermitted="false" (F-344)' % rel)
        fails += ['FAIL %s names %s: plain http is only for %s (F-344)' % (rel, d.text, DEV_HOST)
                  for d in root.iter('domain') if (d.text or '').strip() != DEV_HOST]
    return fails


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
    fails += ['FAIL %s: another build script, which no wall reads: only build.gradle.kts and settings.gradle.kts' % f.relative_to(android).as_posix()
              for g in ('*', '*/*', '*/src/**/*') for f in sorted(android.glob(g + '.gradle*'))
              if f.is_file() and f not in builds]
    senders = sender_names(android)
    fails += [line for f in builds for line in build_file(android, f, senders)]
    more, found = manifests(android)
    fails += more + network_configs(android) + signcheck_manifests(android)
    print('\n'.join(fails) if fails else 'PASS %d Kotlin files, %d build files and %d merged manifests hold the walls'
          % (len(kts), len(builds), found))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
