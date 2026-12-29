import app.taskcalendar.buildlogic.toolClasspath

plugins {
    `jvm-ecosystem`
    id("taskcalendar.checks") apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.power.assert) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.detekt) apply false
}

val ktlint = toolClasspath("ktlint")

dependencies {
    ktlint(libs.ktlint.cli)
}

fun ktlintTask(
    name: String,
    vararg arguments: String,
) = tasks.register<JavaExec>(name) {
    group = "verification"
    description = "Runs ktlint."
    classpath = ktlint
    mainClass.set("io.github.ktlint.core.Main")
    args(*arguments)
}

val sources = arrayOf("**/*.kt", "**/*.kts", "!**/build/**", "!checks/faults/**")
ktlintTask("ktlintCheck", *sources)
ktlintTask("ktlintFormat", "--format", *sources)
// The planted faults are checked on their own. The task fails when ktlint finds them.
ktlintTask(
    "ktlintFaults",
    "--reporter=json,output=build/faults/ktlint.json",
    "checks/faults/ktlint/*.kt",
)
