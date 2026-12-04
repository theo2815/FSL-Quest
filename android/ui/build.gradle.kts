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

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    // Only the window of a Sheet: the bottom sheet under 600 dp (features cannot see it).
    implementation(libs.compose.material3)
    testImplementation(libs.junit)
}
