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

rootProject.name = "Pulse-MultiPlatform"
include(":pulse-core")
include(":pulse-capture")
include(":pulse-remote")
include(":pulse-ui")
include(":pulse")
include(":pulse-noop")
include(":pulse-ktor")
include(":pulse-ktor-noop")
