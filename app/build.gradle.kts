plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.mortada.translatorpro"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.mortada.translatorpro"; minSdk = 24; targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "2.4.$versionCode"
    }
    signingConfigs { getByName("debug") { storeFile = rootProject.file("debug.keystore") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.mlki
t:text-recognition:16.0.1")
implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}

