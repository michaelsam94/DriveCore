plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "tech.softera.drivecore.rro.sampleoem"
    compileSdk = 35
    defaultConfig {
        applicationId = "tech.softera.drivecore.rro.sampleoem"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
}
