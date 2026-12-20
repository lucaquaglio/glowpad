plugins {
    alias(libs.plugins.glowpad.android.feature)
    alias(libs.plugins.roborazzi)
}

dependencies {
    implementation(projects.core.data)

    testImplementation(projects.core.testing)
    testImplementation(libs.roborazzi)
}
