plugins {
    `jvm-ecosystem`
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.detekt) apply false
}

/** A classpath for a tool that runs on the build's Java. */
fun toolClasspath(name: String): Configuration =
    configurations.create(name) {
        isCanBeConsumed = false
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
            attribute(
                TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                objects.named(TargetJvmEnvironment.STANDARD_JVM),
            )
        }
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
