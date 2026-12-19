plugins {
    alias(libs.plugins.telecomando.android.library.compose)
    alias(libs.plugins.telecomando.hilt)
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.android)
}
