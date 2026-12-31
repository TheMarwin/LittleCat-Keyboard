plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.marwin.littlecatkeyboard"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.marwin.littlecatkeyboard"
        minSdk = 26
        targetSdk = 34
        versionName = providers.gradleProperty("VERSION_NAME").get()
        versionCode = providers.gradleProperty("VERSION_CODE").get().toInt()
    }
    // Release signing comes from the environment; without it the release APK is left unsigned.
    val store = System.getenv("RELEASE_KEYSTORE")
    if (store != null) signingConfigs.create("release") {
        storeFile = file(store)
        storePassword = System.getenv("RELEASE_STORE_PASSWORD")
        keyAlias = System.getenv("RELEASE_KEY_ALIAS")
        keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (store != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { testImplementation("junit:junit:4.13.2") }
