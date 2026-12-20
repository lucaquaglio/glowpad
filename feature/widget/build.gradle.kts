plugins {
    alias(libs.plugins.glowpad.android.library.compose)
    alias(libs.plugins.glowpad.hilt)
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.android)
}
