plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
}

android {
    namespace = "ph.fslquest.data"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 29
    }
    testOptions {
        unitTests.all { test ->
            // shortcut: Robolectric 4.18.1 writes the Android jar it downloads to a path where a space became %20, so
            // it fails under a user folder with a space (~/.m2); the temp folder has none on this laptop (THEOCE~1).
            // Drop this line when a Robolectric release fixes it.
            test.systemProperty("maven.repo.local", File(System.getProperty("java.io.tmpdir"), "robolectric-m2").path)
        }
    }
}

// Room writes the database's shape to schemas/, which is committed, so a later version can be checked against it.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.room.runtime)
    implementation(libs.datastore.preferences)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
