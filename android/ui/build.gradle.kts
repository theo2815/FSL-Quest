import javax.inject.Inject

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ph.fslquest.ui"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 29
    }
}

/**
 * Copies Bao's catalog, his Android stills (shared/animations/bao/android/, drawn by tools/bao_raster.py) and the
 * travel sheets with their cycles into the assets under bao/ at build time, so he draws offline (CH-11C). The SVGs stay
 * out: Android draws the rasters.
 */
abstract class CopyBao : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val bao: DirectoryProperty
    @get:OutputDirectory abstract val out: DirectoryProperty
    @get:Inject abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.sync {
            into(out)
            from(bao) { exclude("**/*.svg"); into("bao") }
        }
    }
}

val copyBao = tasks.register<CopyBao>("copyBao") {
    bao.set(rootProject.layout.projectDirectory.dir("../shared/animations/bao"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyBao, CopyBao::out)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    // Only the window of a Sheet: the bottom sheet under 600 dp (features cannot see it).
    implementation(libs.compose.material3)
    testImplementation(libs.junit)
}
