plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}
android {
    namespace = "com.primeraapp.vaistudio.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.primeraapp.vaistudio"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
    // Firma de lanzamiento: se activa solo si defines KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS y KEY_PASSWORD
    // (la llave NUNCA va en el repositorio). Sin ellas, assembleRelease genera un APK sin firmar.
    val ks = System.getenv("KEYSTORE_PATH")
    if (ks != null) signingConfigs.create("release") {
        storeFile = file(ks); storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = System.getenv("KEY_ALIAS"); keyPassword = System.getenv("KEY_PASSWORD")
    }
    // Llave del equipo para APK de depuración. El archivo NO va en el repositorio (ver docs/GUIA_EQUIPO.md):
    // si no existe, se usa la llave de depuración normal de cada máquina.
    val teamKey = file("equipo.keystore")
    if (teamKey.exists()) signingConfigs.create("equipo") {
        storeFile = teamKey; storePassword = System.getenv("EQUIPO_KS_PASSWORD") ?: "android"; keyAlias = "equipo"; keyPassword = System.getenv("EQUIPO_KS_PASSWORD") ?: "android"
    }
    buildTypes {
        if (teamKey.exists()) debug { signingConfig = signingConfigs.getByName("equipo") }
        release {
            isMinifyEnabled = true; isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (ks != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    testImplementation(libs.junit)
    implementation(project(":core"))
    implementation(project(":design-system"))
    implementation(project(":media-import"))
    implementation(project(":audio-engine"))
    implementation(project(":video-engine"))
    implementation(project(":projects"))
    implementation(project(":ai-engine"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
}
