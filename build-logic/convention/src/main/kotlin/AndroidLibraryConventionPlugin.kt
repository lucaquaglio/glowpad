import com.android.build.api.dsl.LibraryExtension
import com.lucaquaglio.telecomando.buildlogic.configureStaticAnalysis
import com.lucaquaglio.telecomando.buildlogic.configureKotlinAndroid
import com.lucaquaglio.telecomando.buildlogic.lib
import com.lucaquaglio.telecomando.buildlogic.libs
import com.lucaquaglio.telecomando.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("android-library"))
        configureStaticAnalysis()
        extensions.configure<LibraryExtension> {
            configureKotlinAndroid(this)
            testOptions.targetSdk = com.lucaquaglio.telecomando.buildlogic.AppConfig.TARGET_SDK
            lint.targetSdk = com.lucaquaglio.telecomando.buildlogic.AppConfig.TARGET_SDK
            defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            // Module namespace derived from the Gradle path, e.g. :core:network -> ...core.network
            namespace = com.lucaquaglio.telecomando.buildlogic.AppConfig.NAMESPACE +
                path.replace(':', '.').replace('-', '_')
        }
        dependencies {
            add("testImplementation", libs.lib("junit4"))
            add("testImplementation", libs.lib("kotlinx-coroutines-test"))
            add("testImplementation", libs.lib("turbine"))
            add("testImplementation", libs.lib("mockk"))
        }
    }
}
