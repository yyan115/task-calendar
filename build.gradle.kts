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
    vararg options: String,
) = tasks.register<JavaExec>(name) {
    group = "verification"
    classpath = ktlint
    mainClass.set("io.github.ktlint.core.Main")
    args(*options, "**/*.kt", "**/*.kts", "!**/build/**")
}

ktlintTask("ktlintCheck")
ktlintTask("ktlintFormat", "--format")
