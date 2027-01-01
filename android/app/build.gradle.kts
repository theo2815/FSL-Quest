import com.android.build.api.variant.HostTestBuilder
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The build number the server reads (NFR-54): CI's run number, 1 on a laptop.
val buildNo = providers.environmentVariable("GITHUB_RUN_NUMBER").orElse("1").get().toIntOrNull()?.coerceAtLeast(1) ?: 1

// The Supabase address and public key of each kind of build: the variables they come from, and the address when unset.
// Never the same variables for two kinds, so a normal build cannot take a test address (F-346). 10.0.2.2 is the laptop,
// seen from the emulator.
val supabase = mapOf(
    "dev" to Triple("FSLQ_SUPABASE_URL", "FSLQ_SUPABASE_KEY", "http://10.0.2.2:54321"),
    "study" to Triple("FSLQ_TEST_SUPABASE_URL", "FSLQ_TEST_SUPABASE_KEY", ""),
    "normal" to Triple("FSLQ_NORMAL_SUPABASE_URL", "FSLQ_NORMAL_SUPABASE_KEY", ""),
)
fun env(name: String) = providers.environmentVariable(name).getOrElse("").trim()

android {
    namespace = "ph.fslquest.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "ph.fslquest.app"
        minSdk = 29
        targetSdk = 37
        versionCode = buildNo
        versionName = "0.1.0"
        buildConfigField("int", "BUILD_NO", "$buildNo")
        // The phones and the x86_64 emulator; x86 has no test device (F-230).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    // The hand tracker maps its model straight from the APK, so it is stored, not compressed (F-229).
    androidResources { noCompress += listOf("task", "tflite") }
    // S2-17 (FR-21): three kinds of build. dev: stand-in content and the preview line; study: also the accuracy-test
    // screens (app/src/study/); normal: the pilot, refused while any sign is draft (checkNormalContent below).
    buildFeatures { buildConfig = true }
    flavorDimensions += "kind"
    productFlavors {
        for (kind in listOf("dev", "study", "normal")) create(kind) {
            dimension = "kind"
            buildConfigField("String", "KIND", "\"$kind\"")
            val (url, key, unset) = supabase.getValue(kind)
            buildConfigField("String", "SUPABASE_URL", "\"${env(url).ifEmpty { unset }}\"")
            buildConfigField("String", "SUPABASE_KEY", "\"${env(key)}\"")
        }
    }
    // The gallery checks (src/test/kotlin/gallery/) run the screens on the laptop with Robolectric: they need the
    // app's resources and assets (the fonts, the text). REVIEW=<task> makes them save pictures into review/<task>/android/.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.environment("REVIEW", providers.environmentVariable("REVIEW").getOrElse(""))
                test.inputs.property("review", providers.environmentVariable("REVIEW").getOrElse(""))
                test.maxHeapSize = "2g"
                // Two test processes side by side on a machine of 8 cores or more, the gallery cases split between them
                // (GalleryChecksTest): on the laptop a cold run went from 5 min 30 s to 3 min 44 s. On CI's 4 cores two
                // were not faster (PR #167: 702 s cold, against 569 to 652 s with one), so CI keeps one (owner, 2026-12-08).
                test.maxParallelForks = if (Runtime.getRuntime().availableProcessors() >= 8) 2 else 1
                // shortcut: Robolectric 4.18.1 writes the Android jar it downloads to a path where a space became %20, so
                // it fails under a user folder with a space (~/.m2); the temp folder has none on this laptop (THEOCE~1).
                // Drop this line when a Robolectric release fixes it.
                test.systemProperty("maven.repo.local", File(System.getProperty("java.io.tmpdir"), "robolectric-m2").path)
            }
        }
    }
}

/**
 * Copies shared/fonts/ (with their licences), shared/text/, the content, the numbers file, media and models into the
 * app's assets at build time; nothing is copied by hand (code-structure § 2). This task is the only gate on what the APK
 * holds: never a rule example, a schema, index.json or a recording (SR-17). Media and models follow the website's
 * web/vite-plugins/shared-files.ts: a link, a `.hc` file or a `recordings` folder stops the build.
 */
abstract class CopySharedAssets : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val fonts: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val text: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val content: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val rules: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val media: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val models: DirectoryProperty
    /** The camera list packed in place of shared/content/camera-list.json; unset keeps the shared one. */
    @get:InputFile @get:Optional @get:PathSensitive(PathSensitivity.RELATIVE) abstract val cameraList: RegularFileProperty
    @get:OutputDirectory abstract val out: DirectoryProperty
    @get:Inject abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        for (dir in listOf(media, models).map { it.get().asFile } + listOfNotNull(cameraList.orNull?.asFile)) dir.walkTopDown().forEach { f ->
            val rel = if (dir.isFile) "android/${dir.name}" else "shared/${dir.name}/${f.relativeTo(dir).invariantSeparatorsPath}"
            // A link (a junction too) could carry any file from outside, recordings included.
            val a = Files.readAttributes(f.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            if (a.isSymbolicLink || a.isOther) throw GradleException("copySharedAssets: a link may never enter a build: $rel")
            val lower = rel.lowercase()
            if (f.isFile && (lower.endsWith(".hc") || "recordings" in lower.split('/')))
                throw GradleException("copySharedAssets: a recording may never enter a build: $rel")
        }
        fs.sync {
            into(out)
            from(fonts) { include("*.ttf", "*.txt"); into("fonts") }
            from(text) { include("*.json"); into("text") }
            from(content) {
                include("signs/*.json", "lessons/*.json", "topics/*.json", "cards/*.json")
                if (!cameraList.isPresent) include("camera-list.json")
                into("content")
            }
            if (cameraList.isPresent) from(cameraList) { into("content") }
            from(rules) { include("numbers.json"); into("rules") }
            // .gitkeep and READMEs are repo notes; list.json is the size list (S2-31b), not app content.
            from(media) { exclude("**/.gitkeep", "**/README*", "**/list.json"); into("media") }
            from(models) { exclude("**/.gitkeep", "**/README*", "**/list.json"); into("models") }
        }
    }
}

// S2-16's content check for a normal build: fails while any sign is draft or has no SR-17 record (FR-21, SR-17).
val checkNormalContent = tasks.register<Exec>("checkNormalContent") {
    workingDir = rootProject.layout.projectDirectory.dir("..").asFile
    commandLine("python", "-X", "utf8", "tools/content.py", "shared/content", "--build", "normal")
}

// The variants kept; studyRelease and normalDebug have no use (S2-17).
val keptVariants = setOf("devDebug", "devRelease", "studyDebug", "normalRelease")

androidComponents {
    beforeVariants { variant ->
        if (variant.name !in keptVariants) variant.enable = false
        // The unit tests (the gallery checks) run once, in devDebug. studyDebug runs only its own, src/testStudy/ (the filter
        // below); no other variant even compiles them.
        else if (variant.name !in setOf("devDebug", "studyDebug")) variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
    onVariants { variant ->
        // One copy per variant. The dev and study copies take the Android camera list, android/camera-list.json (S3-31a):
        // the letters with a checker entry, all draft. The normal copy keeps the shared list and alone waits on the content
        // check; cameraSigns(content, kind) also keeps only passed entries in a normal build (S2-11).
        val copy = tasks.register<CopySharedAssets>("copySharedAssets${variant.name.replaceFirstChar { it.uppercase() }}") {
            val shared = rootProject.layout.projectDirectory.dir("../shared")
            fonts.set(shared.dir("fonts"))
            text.set(shared.dir("text"))
            content.set(shared.dir("content"))
            rules.set(shared.dir("rules"))
            media.set(shared.dir("media"))
            models.set(shared.dir("models"))
            if (variant.flavorName in setOf("dev", "study")) cameraList.set(rootProject.layout.projectDirectory.file("camera-list.json"))
            if (variant.flavorName == "normal") dependsOn(checkNormalContent)
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copy, CopySharedAssets::out)
    }
}

// The tests read these shared files: without this Gradle takes their old pass after a change in one (as in :signcheck).
tasks.withType<Test>().configureEach {
    inputs.files(rootDir.resolve("../shared/rules"), rootDir.resolve("../shared/text"))
        .withPropertyName("sharedFiles").withPathSensitivity(PathSensitivity.RELATIVE)
    // Test mode's own tests (FR-129): every file of src/testStudy/ is in this package, or it does not run. None found is a fail.
    if (name == "testStudyDebugUnitTest") filter.includeTestsMatching("ph.fslquest.app.study.*")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data"))
    implementation(project(":remote"))
    implementation(project(":signcheck"))
    implementation(project(":ui"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    // The empty activity the Compose tests show a gallery entry in; debug only, like the gallery.
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.navigation.testing)
    // The plan's fallback: Compose's own ui-test-junit4-accessibility skips under Robolectric ("not supported by Robolectric").
    testImplementation(libs.roborazzi.accessibility.check)
}
