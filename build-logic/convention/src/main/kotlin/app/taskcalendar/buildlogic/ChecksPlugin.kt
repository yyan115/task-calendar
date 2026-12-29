package app.taskcalendar.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.TestExtension
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.HasConfigurableKotlinCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import org.jetbrains.kotlin.powerassert.gradle.PowerAssertGradleExtension

/** The compiler and analysis settings that every module shares. */
class ChecksPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        analysis(target)
        target.pluginManager.withPlugin("com.android.application") {
            explainedAssertions(target)
            warnings(target)
            android(target, ApplicationExtension::class.java)
        }
        target.pluginManager.withPlugin("com.android.test") {
            explainedAssertions(target)
            warnings(target)
            android(target, TestExtension::class.java)
        }
        target.pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
            explainedAssertions(target)
            warnings(target)
            javaVersion(target)
        }
    }

    private fun analysis(project: Project) {
        project.pluginManager.apply("dev.detekt")
        project.extensions.configure(DetektExtension::class.java) {
            config.setFrom(
                project.rootProject.layout.projectDirectory
                    .file("checks/detekt.yml"),
            )
            buildUponDefaultConfig.set(true)
        }
    }

    /** A failed assertion shows the values of its expression. */
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    private fun explainedAssertions(project: Project) {
        project.pluginManager.apply("org.jetbrains.kotlin.plugin.power-assert")
        project.extensions.configure(PowerAssertGradleExtension::class.java) {
            functions
                .set(listOf("kotlin.assert", "kotlin.test.assertTrue", "kotlin.test.assertFalse"))
        }
    }

    /** Every warning of the compiler is on and fails the build. */
    private fun warnings(project: Project) {
        val extension = project.extensions.getByName("kotlin")
        val kotlin = extension as HasConfigurableKotlinCompilerOptions<*>
        kotlin.compilerOptions.allWarningsAsErrors.set(true)
        kotlin.compilerOptions.extraWarnings.set(true)
        kotlin.compilerOptions.freeCompilerArgs.add("-Xreturn-value-checker=full")
    }

    /** The Java version, and every check of Android lint on, where a warning fails the build. */
    private fun <T : CommonExtension> android(
        project: Project,
        type: Class<T>,
    ) {
        project.extensions.configure(type) {
            compileOptions.sourceCompatibility = JavaVersion.VERSION_17
            compileOptions.targetCompatibility = JavaVersion.VERSION_17
            lint.checkAllWarnings = true
            lint.warningsAsErrors = true
            lint.abortOnError = true
            lint.checkDependencies = true
            lint.checkTestSources = true
        }
    }

    private fun javaVersion(project: Project) {
        project.extensions.configure(JavaPluginExtension::class.java) {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        project.tasks.withType(KotlinJvmCompile::class.java).configureEach {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}
