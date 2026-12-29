plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
    id("taskcalendar.checks")
}

android {
    namespace = "app.taskcalendar.benchmark"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 31
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":android"
    flavorDimensions += "server"
    productFlavors {
        create("standalone") { dimension = "server" }
        create("sync") { dimension = "server" }
    }
}

// The profile is generated and the app is measured on the device or emulator that is connected.
baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.benchmark.macro.junit4)
    implementation(libs.test.junit)
    implementation(libs.test.runner)
    implementation(libs.test.uiautomator)
}
