plugins {
    alias(libs.plugins.android.application)
}

android {
    compileSdk = 37
    defaultConfig {
        minSdk = 31
        targetSdk = 37
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }
}
dependencies {
    implementation(libs.profileinstaller)
}
