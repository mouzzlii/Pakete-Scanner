plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "at.trakuna.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "at.trakuna.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 41
        versionName = "3.0"
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".test"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    // Google's standard Code Scanner UI; camera access is delegated to Play services.
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Bundled ML Kit remains for analysis of user-selected label photos.
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
}
