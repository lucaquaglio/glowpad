plugins {
    alias(libs.plugins.glowpad.android.application.compose)
    alias(libs.plugins.glowpad.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

// A release is built from a tag: v1.2.3 gives -PreleaseVersion=1.2.3 and version code 10203. Play takes each code once.
val releaseVersion = providers.gradleProperty("releaseVersion").orElse("0.1.0").get()
// No leading zeros: v1.02.3 and v1.2.3 would get the same code.
require(Regex("""(0|[1-9]\d?)(\.(0|[1-9]\d?)){2}""").matches(releaseVersion)) {
    "releaseVersion must look like 1.2.3, with numbers up to 99: $releaseVersion"
}
val releaseCode = releaseVersion.split('.').fold(0) { code, part -> code * 100 + part.toInt() }
require(releaseCode > 0) { "releaseVersion must be above 0.0.0, because Android needs a positive version code" }

// The upload key stays out of the repository. Unless all of this is set, the release build isn't signed.
val uploadKey = listOf("KEYSTORE_FILE", "KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")
    .mapNotNull { name -> providers.environmentVariable("UPLOAD_$name").orNull?.takeIf { it.isNotEmpty() } }
    .takeIf { it.size == 4 }

android {
    namespace = "com.lucaquaglio.glowpad"

    defaultConfig {
        applicationId = "com.lucaquaglio.glowpad"
        versionCode = releaseCode
        versionName = releaseVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        uploadKey?.let { (keystore, keystorePassword, alias, password) ->
            create("upload") {
                storeFile = file(keystore)
                storePassword = keystorePassword
                keyAlias = alias
                keyPassword = password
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
    // Not in the version for Google Play, whose rules don't clearly allow installing an APK on the TV.
    debugImplementation(projects.feature.install)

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
