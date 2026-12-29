// The first repository after Google's is its copy of Maven Central. Maven Central itself refuses many
// requests from shared CI machines.
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            content { excludeGroupByRegex("androidx\\..*") }
        }
        mavenCentral {
            content { excludeGroupByRegex("androidx\\..*") }
        }
        gradlePluginPortal {
            content { excludeGroupByRegex("androidx\\..*") }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            content { excludeGroupByRegex("androidx\\..*") }
        }
        mavenCentral {
            content { excludeGroupByRegex("androidx\\..*") }
        }
    }
}

rootProject.name = "task-calendar"

include(":core", ":server")

// A project keeps its own directory, so that no empty parent project is made for it.
fun includeCheck(name: String) {
    include(":$name")
    project(":$name").projectDir = file("checks/$name")
}

// -PskipAndroid builds the server without an Android SDK, for the container image.
if (providers.gradleProperty("skipAndroid").orNull == null) {
    include(":android")
    include(":benchmark")
    includeCheck("recursion")
}

// -Pfaults adds the planted faults of the analyzers, which must not compile cleanly.
if (providers.gradleProperty("faults").orNull != null) {
    includeCheck("fault-runner")
}
