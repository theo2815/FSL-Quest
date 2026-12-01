plugins {
    alias(libs.plugins.android.library)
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
