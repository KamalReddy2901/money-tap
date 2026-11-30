plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// Shared look for the phone and watch apps: fonts, colours and dot-matrix drawing.
// Fonts are OFL-licensed (see licenses/), bundled so nothing is fetched at runtime.
android {
    namespace = "app.moneytap.brand"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
}
