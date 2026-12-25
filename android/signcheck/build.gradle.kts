import com.android.build.api.variant.HostTestBuilder

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ph.fslquest.signcheck"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 29
    }
}

// AGP runs unit tests for debug only; release runs them too, to prove the stand-in (src/debug) is not in it.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = true }
}

// The tests read these shared files. Without this Gradle calls the tests up to date, or takes their old pass from its cache,
// after a change in one of them (SC-SMARTER-2c).
tasks.withType<Test>().configureEach {
    inputs.files(rootDir.resolve("../shared/rules"), rootDir.resolve("../shared/models/checker.json"))
        .withPropertyName("sharedCases").withPathSensitivity(PathSensitivity.RELATIVE)
}

// MediaPipe's usage-log sender stays out of the app (NFR-20, F-276): tools/deps.py fails when it resolves.
configurations.all { exclude(group = "com.google.android.datatransport") }

dependencies {
    implementation(project(":core"))
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.mediapipe.tasks.vision)
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
