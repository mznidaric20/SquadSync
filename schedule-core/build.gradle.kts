plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "hr.foi.squadsync.schedule.core"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
