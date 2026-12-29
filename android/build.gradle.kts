import app.taskcalendar.buildlogic.toolClasspath

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    id("taskcalendar.checks")
    alias(libs.plugins.kover)
}

fun env(name: String): String? =
    providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }

// VERSION holds MAJOR.MINOR.PATCH. Each part stays below 1000, so later versions have larger codes.
val appVersion = rootProject.file("VERSION").readText().trim()
val appVersionCode =
    appVersion.split('.').map(String::toInt).let { (major, minor, patch) ->
        major * 1_000_000 + minor * 1_000 + patch
    }

android {
    namespace = "app.taskcalendar"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.taskcalendar"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The release key comes from the environment and is never stored in the repository.
    val keystore = env("SIGNING_KEYSTORE")
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = env("SIGNING_STORE_PASSWORD")
            keyAlias = env("SIGNING_KEY_ALIAS")
            keyPassword = env("SIGNING_KEY_PASSWORD")
        }
    }

    // Two versions of one app. Both have the same id and key, so either installs over the other.
    flavorDimensions += "server"
    productFlavors {
        create("standalone") {
            dimension = "server"
            isDefault = true
        }
        create("sync") {
            dimension = "server"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Tests of the screens run on the JVM as well as on devices. The unit tests are measured.
    sourceSets {
        named("test") { kotlin.directories += "src/sharedTest/java" }
        named("androidTest") { kotlin.directories += "src/sharedTest/java" }
        named("testSync") { kotlin.directories += "src/sharedTestSync/java" }
        named("androidTestSync") { kotlin.directories += "src/sharedTestSync/java" }
        named("testStandalone") { kotlin.directories += "src/sharedTestStandalone/java" }
        named("androidTestStandalone") { kotlin.directories += "src/sharedTestStandalone/java" }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// Room writes its generated code in Java, so that the Kotlin compiler judges only the project's code.
ksp {
    arg("room.generateKotlin", "false")
}

// Robolectric takes Android from Gradle, which verifies it, instead of fetching it on its own.
val robolectricAndroid = toolClasspath("robolectricAndroid")
val robolectricAndroidOldest = toolClasspath("robolectricAndroidOldest")
val robolectricAndroidNewest = toolClasspath("robolectricAndroidNewest")
val copyRobolectricAndroid =
    tasks.register<Sync>("copyRobolectricAndroid") {
        group = "verification"
        description = "Puts the Android of the unit tests where Robolectric reads it."
        from(robolectricAndroid)
        from(robolectricAndroidOldest)
        from(robolectricAndroidNewest)
        into(layout.buildDirectory.dir("robolectric"))
    }

tasks.withType<Test>().configureEach {
    inputs
        .files(copyRobolectricAndroid)
        .withPropertyName("robolectric")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    jvmArgs(
        "-Drobolectric.offline=true",
        // The tests run in the folder of the module, where the task above writes.
        "-Drobolectric.dependency.dir=build/robolectric",
        // Tests run beside the main thread, as they do on a device.
        "-Drobolectric.looperMode=INSTRUMENTATION_TEST",
    )
    testLogging { events("passed", "failed", "skipped") }
}

// One report for both versions of the app. Room writes the database classes.
kover {
    currentProject {
        createVariant("app") { add("syncDebug", "standaloneDebug") }
    }
    reports {
        filters {
            // Written by Room and by the Android build.
            excludes { classes("*_Impl", "*_Impl\$*", "app.taskcalendar.BuildConfig") }
        }
    }
}

baselineProfile {
    // One profile covers both versions of the app.
    mergeIntoMain = true
}

dependencies {
    implementation(project(":core"))
    baselineProfile(project(":benchmark"))
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.profileinstaller)
    implementation(libs.work.runtime)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)

    "syncImplementation"(libs.credentials)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.accessibility)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.rules)
    androidTestImplementation(libs.test.junit)
    androidTestImplementation(libs.test.uiautomator)
    androidTestImplementation(libs.kotlin.test)

    robolectricAndroid(libs.robolectric.android)
    robolectricAndroidOldest(libs.robolectric.android.oldest)
    robolectricAndroidNewest(libs.robolectric.android.newest)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.compose.ui.test.accessibility)
    testImplementation(libs.test.runner)
    testImplementation(libs.test.rules)
    testImplementation(libs.test.junit)
    testImplementation(libs.test.espresso)
    testImplementation(libs.test.uiautomator)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
    // The sync tests run against the server of the project.
    "testSyncImplementation"(project(":server"))
    "testSyncImplementation"(libs.ktor.server.cio)
}
