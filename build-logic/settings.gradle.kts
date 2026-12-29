dependencyResolutionManagement {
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
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"

include(":convention")
