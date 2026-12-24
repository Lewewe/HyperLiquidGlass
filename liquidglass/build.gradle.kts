plugins {
    id("com.android.library")
    id("maven-publish")
}

group = "com.github.Lewewe.HyperLiquidGlass"
version = "0.3.0"

android {
    namespace = "top.yzc26623.hyperliquidglass"
    compileSdk = 36
    // Refraction needs 33 (AGSL); below that the glass falls back, see GlassPainter.
    defaultConfig { minSdk = 24 }
    publishing { singleVariant("release") { withSourcesJar() } }
}

afterEvaluate {
    publishing { publications { create<MavenPublication>("release") { from(components["release"]) } } }
}
