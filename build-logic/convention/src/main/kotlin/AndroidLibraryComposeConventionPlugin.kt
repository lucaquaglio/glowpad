import com.android.build.api.dsl.LibraryExtension
import com.lucaquaglio.glowpad.buildlogic.configureAndroidCompose
import com.lucaquaglio.glowpad.buildlogic.libs
import com.lucaquaglio.glowpad.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

class AndroidLibraryComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("glowpad-android-library"))
        pluginManager.apply(libs.pluginId("kotlin-compose"))
        configureAndroidCompose(extensions.getByType<LibraryExtension>())
    }
}
