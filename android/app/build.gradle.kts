import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ph.fslquest.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "ph.fslquest.app"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }
}

/** Copies shared/fonts/ (with their licences) and shared/text/ into the app's assets at build time; nothing is copied by hand (code-structure § 2). */
abstract class CopySharedAssets : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val fonts: DirectoryProperty
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val text: DirectoryProperty
    @get:OutputDirectory abstract val out: DirectoryProperty
    @get:Inject abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.sync {
            into(out)
            from(fonts) { include("*.ttf", "*.txt"); into("fonts") }
            from(text) { include("*.json"); into("text") }
        }
    }
}

val copySharedAssets = tasks.register<CopySharedAssets>("copySharedAssets") {
    val shared = rootProject.layout.projectDirectory.dir("../shared")
    fonts.set(shared.dir("fonts"))
    text.set(shared.dir("text"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copySharedAssets, CopySharedAssets::out)
    }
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
}
