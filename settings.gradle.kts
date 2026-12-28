// The first repository after Google's is its copy of Maven Central. Maven Central itself refuses many
// requests from shared CI machines.
pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "task-calendar"

include(":core", ":server")

// -PskipAndroid builds the server without an Android SDK, for the container image.
if (providers.gradleProperty("skipAndroid").orNull == null) {
    include(":android")
    include(":checks:recursion")
}

// -Pfaults adds the planted faults of the analyzers, which must not compile cleanly.
if (providers.gradleProperty("faults").orNull != null) {
    include(":checks:fault-runner")
}
