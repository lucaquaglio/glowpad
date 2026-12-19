plugins {
    alias(libs.plugins.telecomando.android.application.compose)
    alias(libs.plugins.telecomando.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

// A release is built from a tag: v1.2.3 gives -PreleaseVersion=1.2.3 and version code 10203. Play takes each code once.
val releaseVersion = providers.gradleProperty("releaseVersion").orElse("0.1.0").get()
val versionParts = releaseVersion.split('.').map { it.toIntOrNull() }
require(versionParts.size == 3 && versionParts.all { it != null && it in 0..99 }) {
    "releaseVersion must look like 1.2.3, with numbers up to 99: $releaseVersion"
}
val releaseCode = versionParts.fold(0) { code, part -> code * 100 + (part ?: 0) }
require(releaseCode > 0) { "releaseVersion must be above 0.0.0, because Android needs a positive version code" }

// The upload key stays out of the repository. Without it the release build isn't signed.
val uploadKeystore = providers.environmentVariable("UPLOAD_KEYSTORE_FILE").orNull

android {
    namespace = "com.lucaquaglio.telecomando"

    defaultConfig {
        applicationId = "com.lucaquaglio.telecomando"
        versionCode = releaseCode
        versionName = releaseVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (uploadKeystore != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storePassword = providers.environmentVariable("UPLOAD_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("UPLOAD_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("UPLOAD_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    androidResources {
        generateLocaleConfig = true
    }

    buildFeatures {
        buildConfig = true
    }
}

baselineProfile {
    // The classes used at start-up go first in the app, so fewer pages are read from storage.
    dexLayoutOptimization = true
}

dependencies {
    baselineProfile(projects.benchmark)
    implementation(projects.core.designsystem)
    implementation(projects.core.model)
    implementation(projects.core.data)
    implementation(projects.feature.pairing)
    implementation(projects.feature.remote)
    implementation(projects.feature.ambilight)
    implementation(projects.feature.sources)
    implementation(projects.feature.tiles)
    implementation(projects.feature.widget)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit4)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
