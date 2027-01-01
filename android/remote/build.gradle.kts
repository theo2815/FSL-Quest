// No BuildConfig here: buildNo, supabaseUrl and supabaseKey differ per kind of build, which only :app has, so :app hands
// them in through AppContainer (F-346).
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
    testOptions {
        unitTests.all { test ->
            val supabaseUrl = providers.environmentVariable("FSLQ_SUPABASE_URL").orElse("")
            test.inputs.property("supabaseUrl", supabaseUrl)
            // Live Supabase tests depend on external stack/migrations, so only cache skipped (unset) runs.
            test.outputs.upToDateWhen { supabaseUrl.get().isBlank() }
            test.outputs.cacheIf { supabaseUrl.get().isBlank() }
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data"))
    testImplementation(platform(libs.supabase.bom))
    testImplementation(libs.supabase.auth)
    testImplementation(libs.supabase.postgrest)
    testImplementation(libs.ktor.client.okhttp)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.junit)
}
