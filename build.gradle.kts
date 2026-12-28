plugins {
    `jvm-ecosystem`
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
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
val detekt = toolClasspath("detekt")

dependencies {
    ktlint(libs.ktlint.cli)
    detekt(libs.detekt.cli)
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

tasks.register<JavaExec>("detekt") {
    group = "verification"
    classpath = detekt
    mainClass.set("dev.detekt.cli.Main")
    listOf("core/src", "server/src", "android/src", "checks/recursion/src").forEach {
        args("--input", it)
    }
    args("--config", "checks/detekt.yml", "--build-upon-default-config")
}

ktlintTask("ktlintCheck")
ktlintTask("ktlintFormat", "--format")
