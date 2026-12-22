plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.mainstore.developer"
    compileSdk = 35
    defaultConfig { applicationId = "com.mainstore.developer"; minSdk = 26; targetSdk = 35; versionCode = 9; versionName = "0.9" }
    signingConfigs {
        getByName("debug") {
            System.getenv("KEYSTORE_PATH")?.let {
                storeFile = file(it); storePassword = System.getenv("KEYSTORE_PASS")
                keyAlias = "mainstore"; keyPassword = System.getenv("KEYSTORE_PASS")
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "../store/proguard-rules.pro")
        }
    }
    lint { checkReleaseBuilds = false }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("dev.chrisbanes.haze:haze:1.3.1")
}

// Same design and sign-in code as the store app; only its launcher screen is left out.
android.sourceSets["main"].java.srcDir("../store/src/main/java")
android.sourceSets["main"].res.srcDir("../store/src/main/res")
android.sourceSets["main"].assets.srcDir("../store/src/main/assets")
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach { exclude("**/MainActivity.kt") }
