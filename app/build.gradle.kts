plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.priyanshu.sevya"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.priyanshu.sevya"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    buildTypes {
        // Shrink only: drops the thousands of unused Compose icons so the APK installs quickly on a slow emulator.
        getByName("debug") {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android.txt"), "proguard-rules.pro")
        }
    }

    // A fixed signing key lets a new APK install over the old one and keep its data.
    // CI passes the key through environment variables; without them the default debug key is used.
    val keystorePath = System.getenv("SEVYA_KEYSTORE_PATH")
    if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
        signingConfigs {
            create("sevya") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SEVYA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SEVYA_KEY_ALIAS")
                keyPassword = System.getenv("SEVYA_KEY_PASSWORD")
            }
        }
        buildTypes {
            getByName("debug") { signingConfig = signingConfigs.getByName("sevya") }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
