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
rootProject.name = "octane"
include(":app")
include(":contract")
include(":modules:download")
include(":modules:player")
include(":modules:render")
include(":modules:subtitles")
include(":modules:metadata")
include(":modules:library")
include(":modules:app")
include(":modules:ai")
