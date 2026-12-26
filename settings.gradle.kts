pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Pulsios"
include(":pulsios")
include(":pulsios-noop")
include(":pulsios-ktor")
include(":pulsios-ktor-noop")
if (System.getenv("JITPACK") != "true") {
    include(":pulsios-viewer")
}
