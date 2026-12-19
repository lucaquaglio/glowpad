plugins {
    alias(libs.plugins.telecomando.android.library)
    alias(libs.plugins.telecomando.hilt)
}

dependencies {
    api(projects.core.model)
    api(projects.core.network)
    implementation(libs.kotlinx.coroutines.android)
}
