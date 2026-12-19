package com.lucaquaglio.telecomando.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

object AppConfig {
    const val NAMESPACE = "com.lucaquaglio.telecomando"
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2
    const val TARGET_SDK = 37
    const val MIN_SDK = 26
}

/** Shared Android + Kotlin setup for application and library modules. */
internal fun Project.configureKotlinAndroid(commonExtension: CommonExtension) {
    commonExtension.apply {
        compileSdk = AppConfig.COMPILE_SDK
        compileSdkMinor = AppConfig.COMPILE_SDK_MINOR
        defaultConfig.minSdk = AppConfig.MIN_SDK
        compileOptions.sourceCompatibility = JavaVersion.VERSION_17
        compileOptions.targetCompatibility = JavaVersion.VERSION_17
        testOptions.unitTests.isIncludeAndroidResources = true
        testOptions.unitTests.isReturnDefaultValues = true
        lint.abortOnError = true
        lint.checkDependencies = false
    }
    tasks.withType<Test>().configureEach {
        // Robolectric fetches its Android runtime jars from Maven Central, not its default GCP mirror.
        systemProperty("robolectric.dependency.repo.url", "https://repo1.maven.org/maven2")
        systemProperty("robolectric.dependency.repo.id", "central")
        // Modules get their first tests in later work items.
        failOnNoDiscoveredTests.set(false)
        // On CI, log each finished test: the timestamped job log then shows which tests are slow.
        if (providers.environmentVariable("CI").isPresent) {
            testLogging.events("passed", "skipped", "failed")
            testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
    configureKotlin()
}

internal fun Project.configureKotlinJvm() {
    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    configureKotlin()
}

private fun Project.configureKotlin() {
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(providers.gradleProperty("warningsAsErrors").map(String::toBoolean).orElse(false))
        }
    }
}
