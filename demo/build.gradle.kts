plugins {
    id("com.android.application")
}

android {
    namespace = "top.yzc26623.hyperpane.demo"
    compileSdk = 36
    defaultConfig {
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }
}

dependencies {
    implementation(project(":hyperpane"))
}
