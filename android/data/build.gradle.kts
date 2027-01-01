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
    // MigrationTest reads the exported shapes of schemas/ as test assets; no build of the app holds them.
    sourceSets["test"].assets.srcDirs("$projectDir/schemas")
    testOptions {
        unitTests.isIncludeAndroidResources = true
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

// The tests read these shared files: without this Gradle takes their old pass after a change in one (as in :signcheck).
tasks.withType<Test>().configureEach {
    inputs.files(rootDir.resolve("../shared/content"), rootDir.resolve("../shared/rules"), rootDir.resolve("../shared/text"))
        .withPropertyName("sharedFiles").withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(project(":core"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.room.runtime)
    implementation(libs.datastore.preferences)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.room.testing)
}
