plugins {
    alias(libs.plugins.telecomando.android.library)
    alias(libs.plugins.telecomando.hilt)
}

dependencies {
    implementation(projects.core.data)
    implementation(libs.kotlinx.coroutines.android)
}
