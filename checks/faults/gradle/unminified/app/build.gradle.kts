plugins {
    alias(libs.plugins.android.application)
}

android {
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}
