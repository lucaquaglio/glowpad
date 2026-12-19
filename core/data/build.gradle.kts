plugins {
    alias(libs.plugins.telecomando.android.library)
    alias(libs.plugins.telecomando.hilt)
}

dependencies {
    api(projects.core.model)
    implementation(projects.core.network)
}
