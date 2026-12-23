plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.rayneo.weightofrain"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.rayneo.weightofrain"
        minSdk = 29; targetSdk = 35; versionCode = 4; versionName = "1.3"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += listOf("ogg", "msh", "fac", "jpg", "mp4") }
    testOptions { unitTests.isReturnDefaultValues = true; unitTests.all { it.maxParallelForks = 4; it.maxHeapSize = "1g" } }
}
base { archivesName.set("TheWeightOfRain") }
dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(files("libs/MercuryAndroidSDK-v0.2.2-20250717110238_48b655b3.aar"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
