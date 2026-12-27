plugins {
    id("com.android.application")
}

android {
    namespace = "com.thor.noirpanel"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.thor.noirpanel"
        minSdk = 30 // windows and gestures on a chosen display
        targetSdk = 34
        versionCode = 13
        versionName = "0.13-prueba"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
