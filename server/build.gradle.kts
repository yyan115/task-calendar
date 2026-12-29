plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
    id("taskcalendar.checks")
    alias(libs.plugins.kover)
}

application {
    mainClass.set("app.taskcalendar.server.MainKt")
    applicationName = "server"
}

dependencies {
    implementation(project(":core"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.body.limit)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.json)
    implementation(libs.sqlite.jdbc)
    runtimeOnly(libs.logback)

    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlin.test)
    // Runs the contract tests that the core module shares, which are written for JUnit 4.
    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.junit4)
    // The tests of the security log read what was written.
    testImplementation(libs.logback)
    testRuntimeOnly(libs.junit.vintage)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.test {
    useJUnitPlatform()
    // A test starts the server without a password, which must not be there.
    environment.remove("APP_PASSWORD")
    testLogging { events("passed", "failed", "skipped") }
}
