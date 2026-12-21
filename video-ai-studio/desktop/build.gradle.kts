import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// Versión de escritorio (Windows 10/11) de Video AI Studio.
// Comparte SIN copiar la lógica pura de la app de Android (línea de tiempo, proyectos, subtítulos, cliente de IA):
// se compilan los mismos archivos fuente de ../core, ../projects y ../ai-engine.
plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}


sourceSets["main"].kotlin.srcDirs(
    "../core/src/main/kotlin",
    "../projects/src/main/kotlin",
    "../ai-engine/src/main/kotlin",
)
sourceSets["test"].kotlin.srcDirs("../core/src/test/kotlin")

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.json:json:20240303")           // en Android viene incluido; en escritorio se agrega
    testImplementation(kotlin("test-junit"))
    testImplementation("junit:junit:4.13.2")
}

tasks.test { useJUnit() }

compose.desktop {
    application {
        mainClass = "app.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "VideoAIStudio"
            packageVersion = "1.0.0"
            description = "Video AI Studio para Windows"
            vendor = "XOLVETA"
            windows { menuGroup = "Video AI Studio"; perUserInstall = true; dirChooser = true; shortcut = true }
        }
    }
}
