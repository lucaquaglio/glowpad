import com.android.build.api.dsl.ApplicationExtension
import com.lucaquaglio.telecomando.buildlogic.AppConfig
import com.lucaquaglio.telecomando.buildlogic.configureStaticAnalysis
import com.lucaquaglio.telecomando.buildlogic.configureKotlinAndroid
import com.lucaquaglio.telecomando.buildlogic.libs
import com.lucaquaglio.telecomando.buildlogic.pluginId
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
