plugins {
    alias(libs.plugins.glowpad.android.library)
    alias(libs.plugins.glowpad.hilt)
}

dependencies {
    implementation(projects.core.data)
    implementation(libs.kotlinx.coroutines.android)
}
