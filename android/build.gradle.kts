plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    id("taskcalendar.checks")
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

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// Room writes its generated code in Java, so that the Kotlin compiler judges only the project's code.
ksp {
    arg("room.generateKotlin", "false")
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
}
