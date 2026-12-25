plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.labkowski.launcher"
    compileSdk = 35
    defaultConfig { applicationId = "com.labkowski.launcher"; minSdk = 33; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false }
}
dependencies { implementation("androidx.leanback:leanback:1.0.0"); implementation("com.google.zxing:core:3.5.3"); implementation("io.coil-kt:coil:2.7.0"); implementation("com.squareup.okhttp3:okhttp:4.12.0"); implementation("androidx.media3:media3-exoplayer:1.4.1"); implementation("androidx.media3:media3-datasource:1.4.1"); implementation("androidx.media3:media3-database:1.4.1") }
