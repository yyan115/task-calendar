rootProject.name = "x"
dependencyResolutionManagement {
    repositories {
        google {
            content { includeGroupByRegex("androidx.*") }
        }
        mavenCentral()
    }
}
