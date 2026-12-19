import com.android.build.api.dsl.ApplicationExtension
import com.lucaquaglio.glowpad.buildlogic.AppConfig
import com.lucaquaglio.glowpad.buildlogic.configureStaticAnalysis
import com.lucaquaglio.glowpad.buildlogic.configureKotlinAndroid
import com.lucaquaglio.glowpad.buildlogic.libs
import com.lucaquaglio.glowpad.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("android-application"))
        configureStaticAnalysis()
        extensions.configure<ApplicationExtension> {
            configureKotlinAndroid(this)
            defaultConfig.targetSdk = AppConfig.TARGET_SDK
            testOptions.animationsDisabled = true
        }
    }
}
