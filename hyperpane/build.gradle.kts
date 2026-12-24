plugins {
    id("com.android.library")
}

android {
    namespace = "top.yzc26623.hyperpane"
    compileSdk = 36
    // AGSL (RuntimeShader) starts at 33.
    defaultConfig { minSdk = 33 }
}
