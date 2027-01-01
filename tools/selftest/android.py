"""Self-test of the Android walls (UB-09). Usage: python -X utf8 tools/selftest/android.py [--no-gradle]

Each wall must stop its planted mistake and let the allowed code through. Every plant is made in a temporary copy
of android/ (sources, build files, the version list, and a merged manifest written here); the repo is never changed.
- tools/android_walls.py: the parts' imports, network code, the clock and random numbers in :core, Material 3, raw interaction pieces, sound, build files,
  the merged manifest's permissions and components, share intents and FileProvider, file writes and recorders in :data and :signcheck.
- tools/rawtext.py on .kt files: typed words and colour values in features/.
- tools/deps.py on gradle/libs.versions.toml: only allowed libraries and plugins.
- tools/verify.py's release-file step (S2-17): every release APK of any build kind is read by tools/no_samples.py.
- The normal build refuses stand-in content (S2-17, FR-21): `gradlew :app:checkNormalContent` must fail with the word
  draft, in the real android/ (it only runs tools/content.py; --no-gradle leaves it out).
The Gradle wall (a feature that calls Material 3 does not compile) is proven by hand; see the commands in android/AGENTS.md.
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import re, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools'))
sys.dont_write_bytecode = True  # no tools/__pycache__ left in the repo
import verify  # noqa: E402
ANDROID = ROOT / 'android'
MAIN = 'app/src/main/kotlin/features/home/Home.kt'
PKG = 'package ph.fslquest.app.features.home\n\n'

# The merged manifest without the camera (CAMERA_OK below is today's): ACCESS_NETWORK_STATE (D5e), no backup, and what
# androidx.core adds: a signature permission the app declares for itself and a receiver that callers need DUMP to reach.
MANIFEST = '''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="ph.fslquest.app">
    <permission android:name="ph.fslquest.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" android:protectionLevel="signature" />
    <uses-permission android:name="ph.fslquest.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <application android:allowBackup="false">
        <receiver android:name="androidx.profileinstaller.ProfileInstallReceiver" android:permission="android.permission.DUMP" />
    </application>
</manifest>
'''
# S2-17: one folder per variant the build keeps (devDebug and devRelease are the ones verify.py builds).
MANIFESTS = ['app/build/intermediates/merged_manifests/%s/process%sManifest/AndroidManifest.xml' % (v, v[0].upper() + v[1:])
             for v in ('devDebug', 'devRelease', 'studyDebug', 'normalRelease')]
# S3-08 (F-276): :signcheck's own merged manifests, checked per module so the rule survives S4 adding INTERNET to :app.
SIGNCHECK_MANIFESTS = ['signcheck/build/intermediates/merged_manifest/%s/process%sManifest/AndroidManifest.xml'
                       % (v, v[0].upper() + v[1:]) for v in ('debug', 'release')]
SIGNCHECK_MANIFEST = '''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="ph.fslquest.signcheck" />
'''
SIGNCHECK_INTERNET = '''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="ph.fslquest.signcheck">
    <uses-permission android:name="android.permission.INTERNET" />
</manifest>
'''
NETWORK = '<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />'
CAMERA = MANIFEST.replace(NETWORK, NETWORK + '\n    <uses-permission android:name="android.permission.CAMERA" />')
FEATURES = '\n    <uses-feature android:name="android.hardware.camera" android:required="false" />\n    <uses-feature android:name="android.hardware.camera.front" android:required="false" />'
# What the app's merged manifest holds since S3-27a: the camera permission and both features not required.
CAMERA_OK = CAMERA.replace('\n    <application', FEATURES + '\n    <application', 1)
CAMERA_REQUIRED = CAMERA_OK.replace('<uses-feature android:name="android.hardware.camera" android:required="false" />',
                                    '<uses-feature android:name="android.hardware.camera" android:required="true" />')
FRONT_REQUIRED = CAMERA_OK.replace('<uses-feature android:name="android.hardware.camera.front" android:required="false" />',
                                   '<uses-feature android:name="android.hardware.camera.front" android:required="true" />')
# No required attribute means required.
CAMERA_UNSET = CAMERA_OK.replace('<uses-feature android:name="android.hardware.camera" android:required="false" />',
                                 '<uses-feature android:name="android.hardware.camera" />')
AUDIO = MANIFEST.replace(NETWORK, NETWORK + '\n    <uses-permission android:name="android.permission.RECORD_AUDIO" />')
INTERNET = MANIFEST.replace(NETWORK, NETWORK + '\n    <uses-permission android:name="android.permission.INTERNET" />')
LOOKALIKE = MANIFEST.replace('ACCESS_NETWORK_STATE', 'ACCESS_WIFI_STATE')
BACKUP_ON = MANIFEST.replace('android:allowBackup="false"', 'android:allowBackup="true"')
BACKUP_UNSET = MANIFEST.replace(' android:allowBackup="false"', '')
ONLY_NETWORK = re.sub(r'    <(uses-)?permission android:name="ph\.fslquest[^\n]*\n', '', MANIFEST)
OWN_NOT_SIGNATURE = MANIFEST.replace(' android:protectionLevel="signature"', '')


def in_app(lines):
    """The clean merged manifest with lines added inside <application>."""
    return MANIFEST.replace('    </application>', '        %s\n    </application>' % lines)


def on_app(attribute):
    return MANIFEST.replace('<application ', '<application %s ' % attribute)


GALLERY = in_app('<activity android:name="ph.fslquest.app.gallery.GalleryActivity" android:exported="true" />')
ACCURACY = in_app('<activity android:name="ph.fslquest.app.features.accuracytest.AccuracyTestActivity" android:exported="true" />')
QUERIES = MANIFEST.replace('    <application', '    <queries><package android:name="com.example.other" /></queries>\n    <application')


DEV_NETWORK = on_app('android:networkSecurityConfig="@xml/network_security_config"')


def dev_network(find, to):
    path = 'app/src/dev/res/xml/network_security_config.xml'
    return lambda a: (a / path).write_text((a / path).read_text('utf-8').replace(find, to, 1), 'utf-8')


def gradle_edit(path, find, add):
    return lambda a: (a / path).write_text((a / path).read_text('utf-8').replace(find, find + add, 1), 'utf-8')


def put(path, content):
    def f(a):
        (a / path).parent.mkdir(parents=True, exist_ok=True)
        (a / path).write_text(content, 'utf-8')
    return f


def sender_bundle(a):
    toml = a / 'gradle/libs.versions.toml'
    toml.write_text(toml.read_text('utf-8').replace('[plugins]\n', '[bundles]\nnet = ["junit", "ktor-client-okhttp"]\n\n[plugins]\n', 1), 'utf-8')
    gradle_edit('data/build.gradle.kts', 'dependencies {\n', '    implementation(libs.bundles.net)\n')(a)


# (what is planted, how, the FAIL line android_walls.py must print; None: it must pass)
WALLS = [
    ('a feature names another feature', put(MAIN, PKG + 'import ph.fslquest.app.features.session.Learn\n'),
     r'^FAIL app/src/main/kotlin/features/home/Home\.kt:3 .*feature session'),
    ('a feature names another feature without an import', put(MAIN, PKG + 'val x = ph.fslquest.app.features.teach.Builder\n'),
     r'^FAIL app/src/main/kotlin/features/home/Home\.kt:3 .*feature teach'),
    ('a debug sample names another feature', put('app/src/debug/kotlin/features/home/HomeSamples.kt',
                                                 PKG + 'import ph.fslquest.app.features.session.LearnState\n'),
     r'^FAIL app/src/debug/kotlin/features/home/HomeSamples\.kt:3 .*feature session'),
    ('core imports Android', put('core/src/main/kotlin/Rules.kt', 'package ph.fslquest.core\n\nimport android.util.Log\n'),
     r'^FAIL core/src/main/kotlin/Rules\.kt:3 .*Android'),
    ('core imports androidx', put('core/src/main/kotlin/Rules.kt', 'package ph.fslquest.core\n\nimport androidx.annotation.Keep\n'),
     r'^FAIL core/src/main/kotlin/Rules\.kt:3 .*Android'),
    *[('core %s' % what, put('core/src/main/kotlin/Rules.kt', 'package ph.fslquest.core\n\n%s\n' % line),
       r'^FAIL core/src/main/kotlin/Rules\.kt:3 .*never reads the clock or makes a random number')
      for what, line in (('reads the clock', 'val t = System.currentTimeMillis()'),
                         ('reads the time by its full name', 'val t = java.time.Instant.now()'),
                         ('imports a random maker', 'import kotlin.random.Random'),
                         ('makes a random UUID', 'val u = java.util.UUID.randomUUID()'))],
    ('main code names the stand-in checker', put('app/src/main/kotlin/Stand.kt', 'package ph.fslquest.app\n\nval c = ph.fslquest.signcheck.ScriptedChecker(emptyList())\n'),
     r'^FAIL app/src/main/kotlin/Stand\.kt:3 .*stand-in'),
    ('main java folder names the stand-in checker', put('signcheck/src/main/java/Stand.java', 'package ph.fslquest.signcheck;\n\nclass Stand { ScriptedChecker c; }\n'),
     r'^FAIL signcheck/src/main/java/Stand\.java:3 .*stand-in'),
    ('signcheck imports java.net', put('signcheck/src/main/kotlin/Judge.kt', 'package ph.fslquest.signcheck\n\nimport java.net.URL\n'),
     r'^FAIL signcheck/src/main/kotlin/Judge\.kt:3 .*network'),
    ('data uses OkHttp', put('data/src/main/kotlin/Sync.kt', 'package ph.fslquest.data\n\nimport okhttp3.OkHttpClient\n'),
     r'^FAIL data/src/main/kotlin/Sync\.kt:3 .*network'),
    ('a feature opens a socket by its full name', put(MAIN, PKG + 'fun f() = java.net.Socket()\n'),
     r'^FAIL app/src/main/kotlin/features/home/Home\.kt:3 .*network'),
    ('ui uses Ktor', put('ui/src/main/kotlin/Net.kt', 'package ph.fslquest.ui\n\nimport io.ktor.client.HttpClient\n'),
     r'^FAIL ui/src/main/kotlin/Net\.kt:3 .*network'),
    ('a module declares a library api', gradle_edit('data/build.gradle.kts', 'dependencies {\n', '    api(libs.kotlinx.serialization.json)\n'),
     r'^FAIL data/build\.gradle\.kts:\d+ .*api'),
    ('Material 3 outside :ui', gradle_edit('app/build.gradle.kts', 'dependencies {\n', '    implementation(libs.compose.material3)\n'),
     r'^FAIL app/build\.gradle\.kts:\d+ .*Material'),
    ('a library not from the version list', gradle_edit('remote/build.gradle.kts', 'dependencies {\n',
                                                        '    implementation("com.squareup.okhttp3:okhttp:5.0.0")\n'),
     r'^FAIL remote/build\.gradle\.kts:\d+ .*version list'),
    # S4-07 (F-305): a library that can send is for :remote alone, in every way a build file can name it.
    ('a sender library in :data', gradle_edit('data/build.gradle.kts', 'dependencies {\n', '    implementation(libs.ktor.client.okhttp)\n'),
     r'^FAIL data/build\.gradle\.kts:\d+ .*io\.ktor:ktor-client-okhttp.*only for :remote'),
    ('a sender library named over two lines', gradle_edit('data/build.gradle.kts', 'dependencies {\n', '    implementation(libs\n        .ktor.client .okhttp)\n'),
     r'^FAIL data/build\.gradle\.kts:\d+ .*io\.ktor:ktor-client-okhttp.*only for :remote'),
    ('a build script of another name', put('data/more.gradle.kts', 'dependencies {}\n'), r'^FAIL data/more\.gradle\.kts: .*build script'),
    ('a Groovy build script', put('data/build.gradle', "dependencies { implementation 'io.ktor:ktor-client-okhttp:3.6.0' }\n"),
     r'^FAIL data/build\.gradle: .*build script'),
    ('a build file that runs another script', gradle_edit('data/build.gradle.kts', 'dependencies {\n', '    apply(from = "../more.txt")\n'),
     r'^FAIL data/build\.gradle\.kts:\d+ .*another script'),
    ('a sender library looked up by its alias', gradle_edit('data/build.gradle.kts', 'dependencies {\n',
                                                          '    implementation(versionCatalogs.named("libs").findLibrary("supabase-auth").get())\n'),
     r'^FAIL data/build\.gradle\.kts:\d+ .*io\.github\.jan-tennert\.supabase:auth-kt.*only for :remote'),
    ('a sender library typed by its group', gradle_edit('app/build.gradle.kts', 'dependencies {\n',
                                                      '    implementation(group = "com.google.android.gms", name = "play-services-auth")\n'),
     r'^FAIL app/build\.gradle\.kts:\d+ .*com\.google\.android\.gms.*only for :remote'),
    ('a sender library for every module, in the root build file',
     gradle_edit('build.gradle.kts', 'alias(libs.plugins.ksp) apply false\n}\n',
                 'subprojects { dependencies { add("implementation", "androidx.credentials:credentials:1.5.0") } }\n'),
     r'^FAIL build\.gradle\.kts:\d+ .*androidx\.credentials.*only for :remote'),
    ('a sender library in a bundle', sender_bundle, r'^FAIL data/build\.gradle\.kts:\d+ .*io\.ktor:ktor-client-okhttp.*only for :remote'),
    ('allowed: a sender library in :remote', gradle_edit('remote/build.gradle.kts', 'dependencies {\n', '    implementation(libs.ktor.client.okhttp)\n'), None),
    ('allowed: a sender group left out of a module', gradle_edit('signcheck/build.gradle.kts', 'dependencies {\n',
                                                               '    configurations.all { exclude(group = "com.google.android.gms") }\n'), None),
    ('a plugin not from the version list', gradle_edit('core/build.gradle.kts', 'plugins {\n', '    id("com.google.gms.google-services")\n'),
     r'^FAIL core/build\.gradle\.kts:\d+ .*version list'),
    ('a feature imports Material 3', put(MAIN, PKG + 'import androidx.compose.material3.Button\n'),
     r'^FAIL app/src/main/kotlin/features/home/Home\.kt:3 .*Material'),
    *[('a feature uses %s' % w, put(MAIN, PKG + 'import androidx.compose.foundation.*\n\nval m = %s\n' % w),
       r'^FAIL app/src/main/kotlin/features/home/Home\.kt:5 .*%s' % w)
      for w in ('clickable', 'toggleable', 'selectable', 'BasicTextField', 'Dialog', 'Popup')],
    ('a feature plays a sound', put(MAIN, PKG + 'import android.media.MediaPlayer\n'),
     r'^FAIL app/src/main/kotlin/features/home/Home\.kt:3 .*sound'),
    ('a feature uses SoundPool by name', put(MAIN, PKG + 'val p: SoundPool? = null\n'),
     r'^FAIL app/src/main/kotlin/features/home/Home\.kt:3 .*sound'),
    ('allowed: the devRelease manifest asks for the camera', put(MANIFESTS[1], CAMERA_OK), None),
    ('allowed: the normalRelease manifest asks for the camera and says it is not required', put(MANIFESTS[3], CAMERA_OK), None),
    ('a merged manifest asks for the microphone', put(MANIFESTS[0], AUDIO),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*android\.permission\.RECORD_AUDIO'),
    ('the camera feature is required', put(MANIFESTS[1], CAMERA_REQUIRED),
     r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*android\.hardware\.camera .*required'),
    ('the front camera feature is required', put(MANIFESTS[0], FRONT_REQUIRED),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*android\.hardware\.camera\.front .*required'),
    ('the camera feature has no required attribute', put(MANIFESTS[3], CAMERA_UNSET),
     r'^FAIL .*normalRelease.*android\.hardware\.camera .*required'),
    ('the camera permission with no camera feature line (the store then takes it as required)', put(MANIFESTS[2], CAMERA),
     r'^FAIL .*studyDebug.*android\.hardware\.camera .*required'),
    ('allowed: the camera and the front camera are not required', lambda a: [put(m, CAMERA_OK)(a) for m in MANIFESTS], None),
    ('an own permission that is not signature-level', put(MANIFESTS[0], OWN_NOT_SIGNATURE),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'),
    ('a second permission beside the allowed one', put(MANIFESTS[0], INTERNET),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*android\.permission\.INTERNET'),
    ('a lookalike of the allowed permission', put(MANIFESTS[1], LOOKALIKE),
     r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*android\.permission\.ACCESS_WIFI_STATE'),
    ('backup turned on', put(MANIFESTS[1], BACKUP_ON), r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*allowBackup'),
    ('backup not set', put(MANIFESTS[0], BACKUP_UNSET), r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*allowBackup'),
    ('no merged manifest folder ends in Debug (not built)', lambda a: [(a / m).unlink() for m in MANIFESTS if 'Debug' in m],
     r'^FAIL no merged manifest for a Debug build'),
    ('no merged manifest folder ends in Release', lambda a: [(a / m).unlink() for m in MANIFESTS if 'Release' in m],
     r'^FAIL no merged manifest'),
    ('the signcheck debug manifest asks for the internet', put(SIGNCHECK_MANIFESTS[0], SIGNCHECK_INTERNET),
     r'^FAIL signcheck/build/.*processDebugManifest/AndroidManifest\.xml asks for the permission android\.permission\.INTERNET'),
    ('the signcheck release manifest asks for the internet', put(SIGNCHECK_MANIFESTS[1], SIGNCHECK_INTERNET),
     r'^FAIL signcheck/build/.*processReleaseManifest/AndroidManifest\.xml asks for the permission android\.permission\.INTERNET'),
    ('no merged manifest for signcheck', lambda a: [(a / m).unlink() for m in SIGNCHECK_MANIFESTS],
     r'^FAIL no merged manifest for :signcheck'),
    ('no release merged manifest for signcheck', lambda a: (a / SIGNCHECK_MANIFESTS[1]).unlink(),
     r'^FAIL no merged release manifest for :signcheck'),
    ('a Kotlin file under app/src/main/kotlin/features/accuracytest/',
     put('app/src/main/kotlin/features/accuracytest/Run.kt', 'package ph.fslquest.app.features.accuracytest\n'),
     r'^FAIL app/src/main/kotlin/features/accuracytest/.*study'),
    # S3-28c (F-287): the components of the merged manifest, cleartext traffic and <queries>.
    ('an exported service nobody listed', put(MANIFESTS[0], in_app('<service android:name="com.example.SneakyService" android:exported="true" />')),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*SneakyService'),
    ('a receiver nobody listed', put(MANIFESTS[1], in_app('<receiver android:name="com.example.HiddenReceiver" />')),
     r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*HiddenReceiver'),
    ('an exported activity nobody listed', put(MANIFESTS[3], in_app('<activity android:name="com.example.ExtraActivity" android:exported="true" />')),
     r'^FAIL app/build/.*/normalRelease/.*AndroidManifest\.xml .*ExtraActivity'),
    ('the gallery in the normal release manifest', put(MANIFESTS[3], GALLERY),
     r'^FAIL app/build/.*/normalRelease/.*AndroidManifest\.xml .*GalleryActivity'),
    ('the gallery in the dev release manifest', put(MANIFESTS[1], GALLERY),
     r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*GalleryActivity'),
    ('a listed service turned exported',
     put(MANIFESTS[2], in_app('<service android:name="androidx.camera.core.impl.MetadataHolderService" android:exported="true" />')),
     r'^FAIL app/build/.*/studyDebug/.*AndroidManifest\.xml .*MetadataHolderService.*exported'),
    ('a start-up initializer nobody listed', put(MANIFESTS[1], in_app(
        '<provider android:name="androidx.startup.InitializationProvider" android:exported="false">'
        '<meta-data android:name="com.example.SneakyInitializer" android:value="androidx.startup" /></provider>')),
     r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*SneakyInitializer'),
    ('a FileProvider in the manifest', put(MANIFESTS[0], in_app(
        '<provider android:name="androidx.core.content.FileProvider" android:authorities="ph.fslquest.app.files" android:exported="false" />')),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*FileProvider'),
    ('cleartext traffic turned on', put(MANIFESTS[0], on_app('android:usesCleartextTraffic="true"')),
     r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*usesCleartextTraffic'),
    ('a network security config', put(MANIFESTS[1], on_app('android:networkSecurityConfig="@xml/network"')),
     r'^FAIL app/build/.*/devRelease/.*AndroidManifest\.xml .*networkSecurityConfig'),
    # S4-28 (F-344): a dev build alone may reach the laptop over plain http, and only the laptop.
    ('normalRelease manifest sets networkSecurityConfig', put(MANIFESTS[3], DEV_NETWORK),
     r'^FAIL app/build/.*/normalRelease/.*AndroidManifest\.xml .*networkSecurityConfig'),
    ('the dev network config allows every address', dev_network('cleartextTrafficPermitted="false"', 'cleartextTrafficPermitted="true"'),
     r'^FAIL app/src/dev/res/xml/network_security_config\.xml .*base-config'),
    ('the dev network config allows another address', dev_network('10.0.2.2</domain>', 'example.com</domain>'),
     r'^FAIL app/src/dev/res/xml/network_security_config\.xml .*example\.com'),
    ('a second network config that would replace the dev one', put('app/src/devRelease/res/xml/network_security_config.xml', '<network-security-config />'),
     r'^FAIL app/src/devRelease/res/xml/network_security_config\.xml .*app/src/dev/'),
    ('allowed: devDebug manifest sets networkSecurityConfig', put(MANIFESTS[0], DEV_NETWORK), None),
    # S4-28 (F-345): the test-only login is compiled into a dev build alone.
    ('TestLogin placed under app/src/main', put('app/src/main/kotlin/TestLogin.kt',
                                                'package ph.fslquest.app\n\nobject TestLogin { @JvmField val MARK: String = "FSLQ-TESTLOGIN" }\n'),
     r'^FAIL app/src/main/kotlin/TestLogin\.kt:3 .*app/src/dev/'),
    ('allowed: a test names TestLogin', put('app/src/test/kotlin/LoginTest.kt', 'package ph.fslquest.app\n\nval mark = TestLogin.MARK\n'), None),
    ('a <queries> block', put(MANIFESTS[0], QUERIES), r'^FAIL app/build/.*/devDebug/.*AndroidManifest\.xml .*queries'),
    # S3-28c (F-283, F-282): nothing hands a file to another app; :data and :signcheck write no file and record nothing.
    ('the app uses FileProvider', put('app/src/main/kotlin/Share.kt', 'package ph.fslquest.app\n\nimport androidx.core.content.FileProvider\n'),
     r'^FAIL app/src/main/kotlin/Share\.kt:\d+ .*FileProvider'),
    ('the app opens a share sheet', put('app/src/main/kotlin/Share.kt', 'package ph.fslquest.app\n\nval i = android.content.Intent(Intent.ACTION_SEND)\n'),
     r'^FAIL app/src/main/kotlin/Share\.kt:\d+ .*ACTION_SEND'),
    ('the app opens a share sheet by the action\'s text',
     put('app/src/main/kotlin/Share.kt', 'package ph.fslquest.app\n\nval i = android.content.Intent("android.intent.action.SEND")\n'),
     r'^FAIL app/src/main/kotlin/Share\.kt:3 .*android\.intent\.action\.SEND'),
    *[('the app shares with %s' % what, put('app/src/main/kotlin/Share.kt', 'package ph.fslquest.app\n\n%s\n' % line),
       r'^FAIL app/src/main/kotlin/Share\.kt:3 .*share intent')
      for what, line in (('ShareCompat', 'fun share(c: Context) = ShareCompat.IntentBuilder(c).startChooser()'),
                         ('ACTION_SENDTO', 'val i = Intent(Intent.ACTION_SENDTO)'),
                         ('a name inside a string template', 'val s = "to ${if (a) Intent.ACTION_SEND else "x"}"'))],
    ('signcheck opens a socket inside a string template',
     put('signcheck/src/main/kotlin/Net.kt', 'package ph.fslquest.signcheck\n\nval s = "${java.net.URL(u).readText()}"\n'),
     r'^FAIL signcheck/src/main/kotlin/Net\.kt:3 .*network code'),
    ('signcheck names MediaRecorder', put('signcheck/src/main/kotlin/Rec.kt', 'package ph.fslquest.signcheck\n\nval r: android.media.MediaRecorder? = null\n'),
     r'^FAIL signcheck/src/main/kotlin/Rec\.kt:\d+ .*MediaRecorder'),
    ('signcheck writes a file', put('signcheck/src/main/kotlin/Save.kt', 'package ph.fslquest.signcheck\n\nval o = java.io.FileOutputStream("points")\n'),
     r'^FAIL signcheck/src/main/kotlin/Save\.kt:\d+ .*FileOutputStream'),
    ('data writes a file', put('data/src/main/kotlin/Save.kt', 'package ph.fslquest.data\n\nfun save(f: java.io.File) = f.writeText("points")\n'),
     r'^FAIL data/src/main/kotlin/Save\.kt:\d+ .*writeText'),
    *[('signcheck saves with %s' % what, put('signcheck/src/main/kotlin/Save.kt', 'package ph.fslquest.signcheck\n\n%s\n' % line),
       r'^FAIL signcheck/src/main/kotlin/Save\.kt:3 .*file-write')
      for what, line in (('an imported Files', 'fun save(p: Path, b: ByteArray) = Files.write(p, b)'),
                         ('File.outputStream', 'fun save(f: File) = f.outputStream()'),
                         ('File.copyTo', 'fun save(a: File, b: File) = a.copyTo(b)'),
                         ('ParcelFileDescriptor', 'val p = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_WRITE_ONLY)'),
                         ('a write inside a string template', 'val s = "saved ${f.writeText(points)}"'),
                         ('the camera\'s video library', 'import androidx.camera.video.Recorder'),
                         ('RandomAccessFile', 'val f = RandomAccessFile("points", "rw")'),
                         ('the camera\'s ImageCapture', 'import androidx.camera.core.ImageCapture'))],
    # Java comments do not nest: read as Kotlin, this one would hide the line after it.
    ('a Java file in signcheck names java.net', put('signcheck/src/main/java/com/google/android/datatransport/Bad.java',
                                                    'package com.google.android.datatransport;\n\n/* a /* b */\nclass Bad { java.net.URL u; }\n'),
     r'^FAIL signcheck/src/main/java/com/google/android/datatransport/Bad\.java:4 .*network code'),
    # Allowed, so these must pass: the walls must not block the parts' normal work.
    # S3-30 (FR-129): test mode's second launcher is in the study build only.
    ('the test-mode activity in a normalRelease manifest', put(MANIFESTS[3], ACCURACY),
     r'^FAIL app/build/.*/normalRelease/.*AccuracyTestActivity'),
    ('the test-mode activity in a devDebug manifest', put(MANIFESTS[0], ACCURACY),
     r'^FAIL app/build/.*/devDebug/.*AccuracyTestActivity'),
    ('allowed: the test-mode activity in a studyDebug manifest', put(MANIFESTS[2], ACCURACY), None),
    ('allowed: the gallery in the dev debug manifest', put(MANIFESTS[0], GALLERY), None),
    ('allowed: the study build\'s store in :app writes its counts file',
     put('app/src/study/kotlin/features/accuracytest/Store.kt',
         'package ph.fslquest.app.features.accuracytest\n\nfun save(f: java.io.File, counts: String) = f.writeText(counts)\n'), None),
    ('allowed: a string or a comment inside a string template is not code',
     put('signcheck/src/main/kotlin/Say.kt',
         'package ph.fslquest.signcheck\n\nval s = "a ${b("java.net.URL writeText") /* FileOutputStream */} c java.net.URL"\n'), None),
    ('allowed: signcheck writes to memory',
     put('signcheck/src/main/kotlin/Mem.kt',
         'package ph.fslquest.signcheck\n\nval outputStream = java.io.ByteArrayOutputStream()\nval n = outputStream.size()\n'), None),
    ('allowed: a Java stub whose comments and strings name what is refused',
     put('signcheck/src/main/java/com/google/android/datatransport/Stub.java',
         'package com.google.android.datatransport;\n\n// java.net, FileOutputStream\n/* MediaRecorder */\n'
         'class Stub { String s = "java.net ${"; char q = \'"\'; }\n'), None),
    ('allowed: remote uses java.net', put('remote/src/main/kotlin/Client.kt', 'package ph.fslquest.remote\n\nimport java.net.URL\n'), None),
    ('allowed: the app names every feature', put('app/src/main/kotlin/Nav.kt',
                                                 'package ph.fslquest.app\n\nimport ph.fslquest.app.features.home.Home\n'
                                                 'import ph.fslquest.app.features.session.Learn\n'), None),
    ('allowed: a feature uses its own folder, data and ui; words in comments and strings are not code',
     put(MAIN, PKG + 'import ph.fslquest.app.features.home.parts.Card\nimport ph.fslquest.data.TextKeys\n'
                     'import ph.fslquest.ui.Icon\n\n// a Dialog would be clickable, see features.session\n'
                     '/* MediaPlayer java.net */\nval clickableCount = 1\n'), None),
    ('allowed: ui may use Material 3 and Dialog', lambda a: (
        gradle_edit('ui/build.gradle.kts', 'dependencies {\n', '    implementation(libs.compose.material3)\n')(a),
        put('ui/src/main/kotlin/Sheet.kt', 'package ph.fslquest.ui\n\nimport androidx.compose.material3.ModalBottomSheet\n'
                                           'import androidx.compose.ui.window.Dialog\n')(a)), None),
    ('allowed: core takes a Clock; the clock in a comment is not code',
     put('core/src/main/kotlin/Rules.kt', 'package ph.fslquest.core\n\n// never System.currentTimeMillis: the clock is handed in\n'
                                          'fun stamp(clock: Clock) = clock.now()\n'), None),
    ('allowed: a manifest that asks only for ACCESS_NETWORK_STATE', lambda a: [put(m, ONLY_NETWORK)(a) for m in MANIFESTS], None),
    ('allowed: the accuracy-test screens under app/src/study/',
     put('app/src/study/kotlin/features/accuracytest/Run.kt', 'package ph.fslquest.app.features.accuracytest\n'), None),
    ('allowed: the app reads the clock', put('app/src/main/kotlin/Now.kt',
                                             'package ph.fslquest.app\n\nfun now() = java.time.Instant.now().toString()\n'), None),
]

KT = 'kotlin/features/home/Home.kt'
# (what is planted, file under app/src/, content, the FAIL line rawtext.py must print; None: it must pass)
RAW = [
    ('words in a feature', 'main/' + KT, PKG + 'val s = "Welcome back"\n', r'^FAIL main/kotlin/features/home/Home\.kt:3 words typed.*Welcome back'),
    ('words around a template', 'main/' + KT, PKG + 'fun f(name: String) = "Hi $name"\n', r'^FAIL main/.*Home\.kt:3 words typed.*Hi'),
    ('words in a raw string', 'main/' + KT, PKG + 'val s = """\n    Tap to start\n"""\n', r'^FAIL main/.*Home\.kt:3 words typed.*Tap to start'),
    ('a colour value', 'main/' + KT, PKG + 'val c = Color(0xFFC0392B)\n', r'^FAIL main/.*Home\.kt:3 colour value.*Color\('),
    ('a named colour', 'main/' + KT, PKG + 'val c = Color.Red\n', r'^FAIL main/.*Home\.kt:3 colour value.*Color\.Red'),
    ('a hex colour in a debug sample', 'debug/kotlin/features/home/HomeSamples.kt', PKG + 'val c = "#c0392b"\n',
     r'^FAIL debug/.*HomeSamples\.kt:3 colour value.*#c0392b'),
    ('allowed: sample values in a sample file', 'debug/kotlin/features/home/HomeSamples.kt', PKG + 'val name = "Ana"\n', None),
    ('allowed: templates, keys, tokens, annotations, comments', 'main/' + KT,
     PKG + '// See issue #123: "Welcome back"\n/* Color.Red */\n@Suppress("unused")\n'
           'fun f(n: Int, s: Sample) = "$n ${s.count} ${"\\u00a0"}·" + text.t(TextKeys.s01_title) + Tokens.cBg\n'
           "val c = Color.Unspecified\nval ch = 'x'\n", None),
]


def run(tool, *args):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(ROOT / 'tools' / tool), *map(str, args)],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def passed(code, out):
    return code == 0 and re.search(r'^RESULT PASS$', out, re.M) and not re.search(r'^FAIL', out, re.M)


def failed(code, out, expect):
    return code != 0 and re.search(r'^RESULT FAIL$', out, re.M) and re.search(expect, out, re.M)


def check(results, what, code, out, expect):
    ok = passed(code, out) if expect is None else failed(code, out, expect)
    results.append((ok, '%s: %s' % (what, 'passes' if expect is None else 'prints /%s/' % expect)))
    if not ok:
        print(out)


def base(tmp):
    """A copy of android/ without its build output, plus a clean merged manifest for each build type."""
    a = tmp / 'base'
    shutil.copytree(ANDROID, a, ignore=shutil.ignore_patterns('build', '.gradle', '.kotlin', 'local.properties'))
    for m in MANIFESTS:
        put(m, MANIFEST)(a)
    for m in SIGNCHECK_MANIFESTS:
        put(m, SIGNCHECK_MANIFEST)(a)
    return a


def wall_plants(tmp, good):
    results = []
    code, out = run('android_walls.py', good)
    check(results, 'the copy of android/ with a clean manifest', code, out, None)
    for i, (what, plant, expect) in enumerate(WALLS):
        a = tmp / ('walls%d' % i)
        shutil.copytree(good, a)
        plant(a)
        code, out = run('android_walls.py', a)
        check(results, ('planted ' if expect else '') + what, code, out, expect)
    return results


def raw_plants(tmp):
    results = []
    for i, (what, path, content, expect) in enumerate(RAW):
        src = tmp / ('raw%d' % i) / 'src'
        put(path, content)(src)
        code, out = run('rawtext.py', src)
        check(results, ('planted ' if expect else '') + what, code, out, expect)
    code, out = run('rawtext.py', ANDROID / 'app/src')
    check(results, 'the real android/app/src passes rawtext.py', code, out, None)
    return results


def deps_plants(tmp):
    allowed = ROOT / 'tools/deps-allowed.json'
    toml = (ANDROID / 'gradle/libs.versions.toml').read_text('utf-8')
    results = []
    for what, add, name in [
        ('a library nobody allowed', ('[libraries]\n', 'okhttp = { module = "com.squareup.okhttp3:okhttp", version = "5.0.0" }\n'),
         'com.squareup.okhttp3:okhttp'),
        ('a library by group and name', ('[libraries]\n', 'work = { group = "androidx.work", name = "work-runtime", version = "2.10.0" }\n'),
         'androidx.work:work-runtime'),
        ('a plugin nobody allowed', ('[plugins]\n', 'gms = { id = "com.google.gms.google-services", version = "4.4.0" }\n'),
         'com.google.gms.google-services'),
    ]:
        f = tmp / ('libs-%d.versions.toml' % len(results))
        f.write_text(toml.replace(add[0], add[0] + add[1], 1), 'utf-8')
        code, out = run('deps.py', f, allowed)
        check(results, 'planted ' + what, code, out, r'^FAIL %s .*not in' % re.escape(name))
    code, out = run('deps.py', ANDROID / 'gradle/libs.versions.toml', allowed)
    check(results, 'the real libs.versions.toml passes deps.py', code, out, None)
    return results


VERIFICATION_XML = '''<?xml version="1.0" encoding="UTF-8"?>
<verification-metadata xmlns="https://schema.gradle.org/dependency-verification">
   <configuration>
      <verify-metadata>{verify}</verify-metadata>
      <verify-signatures>false</verify-signatures>{extra_cfg}
   </configuration>
   <components>
      {comp}
   </components>
</verification-metadata>
'''


def lister_plants(tmp):
    """S3-08 (F-248): deps.py reads verification-metadata.xml beside libs.versions.toml and stops banned data senders."""
    allowed = ROOT / 'tools/deps-allowed.json'
    toml = (ANDROID / 'gradle/libs.versions.toml').read_text('utf-8')
    results = []
    for i, (what, xml, expect) in enumerate([
        ('datatransport transport-api in verification-metadata.xml',
         VERIFICATION_XML.format(verify='true', extra_cfg='',
                                 comp='<component group="com.google.android.datatransport" name="transport-api" version="3.0.0"/>'),
         r'^FAIL com\.google\.android\.datatransport:transport-api .*data sender'),
        ('datatransport transport-runtime in verification-metadata.xml',
         VERIFICATION_XML.format(verify='true', extra_cfg='',
                                 comp='<component group="com.google.android.datatransport" name="transport-runtime" version="3.1.0"/>'),
         r'^FAIL com\.google\.android\.datatransport:transport-runtime .*data sender'),
        ('firebase-encoders in verification-metadata.xml',
         VERIFICATION_XML.format(verify='true', extra_cfg='',
                                 comp='<component group="com.google.firebase" name="firebase-encoders" version="17.0.0"/>'),
         r'^FAIL com\.google\.firebase:firebase-encoders .*data sender'),
        ('firebase-encoders-proto in verification-metadata.xml',
         VERIFICATION_XML.format(verify='true', extra_cfg='',
                                 comp='<component group="com.google.firebase" name="firebase-encoders-proto" version="16.0.0"/>'),
         r'^FAIL com\.google\.firebase:firebase-encoders-proto .*data sender'),
        ('firebase-encoders-json in verification-metadata.xml',
         VERIFICATION_XML.format(verify='true', extra_cfg='',
                                 comp='<component group="com.google.firebase" name="firebase-encoders-json" version="18.0.0"/>'),
         r'^FAIL com\.google\.firebase:firebase-encoders-json .*data sender'),
        ('trusted-artifacts trust bypass in verification-metadata.xml',
         VERIFICATION_XML.format(verify='true',
                                 extra_cfg='\n      <trusted-artifacts><trust group="com.google.android.datatransport"/></trusted-artifacts>',
                                 comp='<component group="org.example" name="ok" version="1.0.0"/>'),
         r'^FAIL verification-metadata\.xml must not declare <trusted-artifacts>'),
        ('verify-metadata disabled in verification-metadata.xml',
         VERIFICATION_XML.format(verify='false', extra_cfg='',
                                 comp='<component group="org.example" name="ok" version="1.0.0"/>'),
         r'^FAIL verification-metadata\.xml must set <verify-metadata>true</verify-metadata>'),
        ('allowed: lookalike group com.google.android.datatransporter:other',
         VERIFICATION_XML.format(verify='true', extra_cfg='',
                                 comp='<component group="com.google.android.datatransporter" name="other" version="1.0.0"/>'),
         None),
    ]):
        d = tmp / ('lister%d' % i)
        d.mkdir()
        (d / 'libs.versions.toml').write_text(toml, 'utf-8')
        (d / 'verification-metadata.xml').write_text(xml, 'utf-8')
        code, out = run('deps.py', d / 'libs.versions.toml', allowed)
        check(results, ('planted ' if expect else '') + what, code, out, expect)
    code, out = run('deps.py', ANDROID / 'gradle/libs.versions.toml', allowed)
    ok = passed(code, out) and bool(re.search(r'^PASS \d+ libraries, all allowed; [1-9]\d* resolved, none a sender$', out, re.M))
    results.append((ok, 'allowed: the real android/gradle/ pair passes deps.py with resolved count'))
    if not ok:
        print(out)
    return results


def apk(path, data, name='classes.dex'):
    def f(a):
        (a / path).parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(a / path, 'w', zipfile.ZIP_DEFLATED) as z:
            z.writestr(name, data)
    return f


DRAFT = ('{"id":"sign-a","draft":true}', 'assets/content/signs/sign-a.json')


DEV_APK = 'app/build/outputs/apk/dev/release/app-dev-release-unsigned.apk'
NORMAL_APK = 'app/build/outputs/apk/normal/release/app-normal-release-unsigned.apk'


def apk_plants(tmp):
    """verify.py's release-file step reads every release APK it finds, of any build kind, and fails when it finds none."""
    results = []
    for i, (what, plants, expect) in enumerate([
        ('a release file of any kind that holds FSLQ-SAMPLE', [apk(DEV_APK, b'dex Home'), apk(NORMAL_APK, b'dex FSLQ-SAMPLE')],
         r'^FAIL .*classes\.dex holds FSLQ-SAMPLE'),
        ('no release file at all', [], r'^FAIL no release APK'),
        ('a draft sign file in a normal release file', [apk(DEV_APK, b'dex Home'), apk(NORMAL_APK, *DRAFT)], r'^FAIL .*sign-a.*draft'),
        ('allowed: a draft sign file in a dev release file', [apk(DEV_APK, *DRAFT)], None),
        ('allowed: clean release files of two kinds', [apk(DEV_APK, b'dex Home'), apk(NORMAL_APK, b'dex Home')], None)]):
        a = tmp / ('apk%d' % i)
        a.mkdir()
        for plant in plants:
            plant(a)
        ok, lines = verify.android_samples(a)
        check(results, ('planted ' if expect else '') + what, 0 if ok else 1,
              '\n'.join(lines + ['RESULT ' + ('PASS' if ok else 'FAIL')]), expect)
    return results


def normal_refused():
    """The real case: today's content is all draft stand-ins, so the normal build's content gate must stop."""
    # shortcut: needs a draft sign in the real shared/content; when the reviewed sign list lands, plant one in a copy instead.
    wrapper = ANDROID / ('gradlew.bat' if sys.platform == 'win32' else 'gradlew')
    p = subprocess.run([str(wrapper), '--console=plain', ':app:checkNormalContent'], cwd=ANDROID,
                       capture_output=True, text=True, encoding='utf-8', errors='replace')
    out = (p.stdout or '') + (p.stderr or '')
    ok = p.returncode != 0 and 'draft' in out
    if not ok:
        print(out[-3000:])
    return [(ok, 'the normal build refuses stand-in content: gradlew :app:checkNormalContent fails with "draft"')]


def verification_plant(tmp):
    """S3-08 (F-284): Gradle stops the build when a component's sha256 in gradle/verification-metadata.xml is tampered."""
    label = 'planted bad sha256 for kotlinx-serialization-json: Gradle refuses the build (Dependency verification failed)'
    a = tmp / 'verify'
    shutil.copytree(ANDROID, a, ignore=shutil.ignore_patterns('build', '.gradle', '.kotlin'))
    meta = a / 'gradle/verification-metadata.xml'
    if not meta.is_file():
        return [(False, label + ' (gradle/verification-metadata.xml missing)')]
    raw = meta.read_text('utf-8')
    tampered, count = re.subn(
        r'(<component\b[^>]*\bname="kotlinx-serialization-json"[^>]*>(?:(?!</component>).)*?<sha256\b[^>]*\bvalue=")[0-9a-fA-F]{64}(")',
        r'\g<1>' + ('0' * 64) + r'\2',
        raw,
        flags=re.S,
    )
    if count < 1:
        return [(False, label + ' (no sha256 found for kotlinx-serialization-json)')]
    meta.write_text(tampered, 'utf-8')
    wrapper = a / ('gradlew.bat' if sys.platform == 'win32' else 'gradlew')
    p = subprocess.run([str(wrapper), '--console=plain', ':core:compileKotlin'], cwd=a,
                       capture_output=True, text=True, encoding='utf-8', errors='replace')
    out = (p.stdout or '') + (p.stderr or '')
    ok = p.returncode != 0 and 'Dependency verification failed' in out
    if not ok:
        print(out[-3000:])
    return [(ok, label)]


def main():
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        tmp = Path(tmp)
        results = wall_plants(tmp, base(tmp)) + raw_plants(tmp) + deps_plants(tmp) + lister_plants(tmp) + apk_plants(tmp)
        if '--no-gradle' not in sys.argv:
            results += normal_refused() + verification_plant(tmp)
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
