plugins {
    alias(libs.plugins.telecomando.android.feature)
    alias(libs.plugins.roborazzi)
}

dependencies {
    implementation(projects.core.data)

    testImplementation(projects.core.testing)
    testImplementation(libs.roborazzi)
}
