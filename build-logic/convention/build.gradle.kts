plugins {
    `kotlin-dsl`
    alias(libs.plugins.detekt)
}

detekt {
    config.setFrom(file("../../checks/detekt.yml"))
    buildUponDefaultConfig = true
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    compileOnly(libs.android.gradle.api)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.kotlin.power.assert.plugin)
    compileOnly(libs.detekt.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("checks") {
            id = "taskcalendar.checks"
            implementationClass = "app.taskcalendar.buildlogic.ChecksPlugin"
        }
    }
}
