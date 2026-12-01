plugins {
    alias(libs.plugins.android.library)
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

dependencies {
    implementation(project(":core"))
}
