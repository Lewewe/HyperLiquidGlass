plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("maven-publish")
}

group = "com.github.Lewewe.HyperPane"
version = "0.2.0"

android {
    namespace = "top.yzc26623.hyperpane.compose"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig { minSdk = 24 }
    buildFeatures { compose = true }
    publishing { singleVariant("release") { withSourcesJar() } }
}

dependencies {
    api(project(":hyperpane"))
    api(platform("androidx.compose:compose-bom:2026.08.00"))
    api("androidx.compose.ui:ui")
}

afterEvaluate {
    publishing { publications { create<MavenPublication>("release") { from(components["release"]) } } }
}
