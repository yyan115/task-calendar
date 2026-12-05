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

rootProject.name = "task-calendar"

include(":core", ":server")

// -PskipAndroid builds the server without an Android SDK, for the container image.
if (providers.gradleProperty("skipAndroid").orNull == null) {
    include(":android")
}
