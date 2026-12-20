pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "glowpad"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")
include(":benchmark")
include(":core:designsystem")
include(":core:model")
include(":core:network")
include(":core:testing")
include(":core:data")
include(":feature:pairing")
include(":feature:remote")
include(":feature:ambilight")
include(":feature:sources")
include(":feature:install")
include(":feature:tiles")
include(":feature:widget")
