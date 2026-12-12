pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "video-ai-studio"
include(":app", ":core", ":design-system", ":media-import", ":audio-engine", ":video-engine", ":projects", ":ai-engine")
// Fases siguientes: :video-engine :timeline-editor :audio-engine :ai-engine
// :subtitles :templates :export-engine :projects :authentication :monetization
