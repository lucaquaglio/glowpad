plugins {
    alias(libs.plugins.telecomando.android.feature)
    alias(libs.plugins.roborazzi)
}

dependencies {
    implementation(projects.core.data)

    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
