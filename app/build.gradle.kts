plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "tech.softera.drivecore"
    compileSdk = 35
    defaultConfig {
        applicationId = "tech.softera.drivecore"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("Boolean", "PRIVILEGED", "false")
    }
    val ciKeystore = System.getenv("DRIVECORE_KEYSTORE")
    signingConfigs {
        if (ciKeystore != null) {
            create("ci") {
                storeFile = file(ciKeystore)
                storePassword = System.getenv("DRIVECORE_STORE_PASSWORD")
                keyAlias = System.getenv("DRIVECORE_KEY_ALIAS") ?: "drivecore"
                keyPassword = System.getenv("DRIVECORE_KEY_PASSWORD")
            }
        }
    }
    flavorDimensions += "distribution"
    productFlavors {
        create("standard") { dimension = "distribution"; isDefault = true }
        create("privileged") {
            dimension = "distribution"
            buildConfigField("Boolean", "PRIVILEGED", "true")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (ciKeystore != null) {
                signingConfig = signingConfigs.getByName("ci")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":domain"))
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:car"))
    implementation(project(":core:telemetry-native"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":data:telemetry"))
    implementation(project(":data:session"))
    implementation(project(":data:alerts"))
    implementation(project(":feature:dashboard"))
    implementation(project(":feature:vehicle"))
    implementation(project(":feature:alerts"))
    implementation(project(":feature:bus"))
    implementation(project(":feature:simulator"))
    implementation(project(":feature:sessions"))
    implementation(project(":feature:settings"))
    implementation(project(":service:telemetry"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.window.size)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.serialization.json)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    implementation(libs.work.runtime)
    implementation(libs.profileinstaller)
    implementation(libs.androidx.splashscreen)
    ksp(libs.hilt.compiler)
}
