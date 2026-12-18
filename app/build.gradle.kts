plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.yusufai.mimic"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.yusufai.mimic"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
