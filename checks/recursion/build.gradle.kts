plugins {
    alias(libs.plugins.kotlin.jvm)
    id("taskcalendar.checks")
    application
}

application {
    mainClass.set("app.taskcalendar.checks.RecursionKt")
}

dependencies {
    implementation(libs.asm)
    testImplementation(libs.junit4)
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
