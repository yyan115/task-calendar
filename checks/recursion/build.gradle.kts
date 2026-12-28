import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.detekt)
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
        extraWarnings.set(true)
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
}

detekt {
    config.setFrom(rootProject.layout.projectDirectory.file("checks/detekt.yml"))
    buildUponDefaultConfig = true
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
