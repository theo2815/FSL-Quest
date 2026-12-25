// Plain Kotlin, no Android (code-structure § 3).
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)
}

// The tests read these shared files: without this Gradle takes their old pass after a change in one (as in :signcheck).
tasks.withType<Test>().configureEach {
    inputs.files(rootDir.resolve("../shared/rules"))
        .withPropertyName("sharedFiles").withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
