plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}
android {
    namespace = "com.primeraapp.vaistudio.video"
    compileSdk = 35
    defaultConfig { minSdk = 29 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    api(project(":core"))
    implementation(libs.androidx.core.ktx)
    api(libs.media3.common)
    api(libs.media3.transformer)
    implementation(libs.media3.effect)
    testImplementation(libs.junit)
}
