import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.detekt)
    alias(libs.plugins.kotlin.jvm)
}

detekt {
    config.setFrom(rootProject.layout.projectDirectory.file("checks/detekt.yml"))
    buildUponDefaultConfig = true
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        extraWarnings.set(true)
        freeCompilerArgs.add("-Xreturn-value-checker=full")
        // Names each warning, so that a planted fault is matched to the warning it must raise.
        freeCompilerArgs.add("-Xrender-internal-diagnostic-names")
    }
}

sourceSets {
    main {
        kotlin.setSrcDirs(listOf("../faults/detekt"))
    }
    create("recursion") {
        kotlin.setSrcDirs(listOf("../faults/recursion"))
    }
    create("compiler") {
        kotlin.setSrcDirs(listOf("../faults/compiler", "../faults/kotlin"))
    }
}

// The faults for detekt must compile. The faults for the compiler must not.
tasks.named<KotlinCompile>("compileCompilerKotlin") {
    compilerOptions.allWarningsAsErrors.set(true)
}
