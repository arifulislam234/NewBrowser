plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.newbrowser.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.newbrowser.app"
        minSdk = 23
        targetSdk = 32
        versionCode = 4
        versionName = "0.4.0"
    }
}
