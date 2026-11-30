plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "app.moneytap.sync"
    compileSdk = 36
    defaultConfig { minSdk = 30 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core"))
    api(libs.play.services.wearable)
    api(libs.kotlinx.coroutines.play.services)
}
