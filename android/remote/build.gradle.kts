plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ph.fslquest.remote"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 29
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data"))
}
