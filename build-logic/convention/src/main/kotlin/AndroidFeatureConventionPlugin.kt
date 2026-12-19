import com.lucaquaglio.telecomando.buildlogic.lib
import com.lucaquaglio.telecomando.buildlogic.libs
import com.lucaquaglio.telecomando.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** A feature module: Compose UI + Hilt ViewModels + the shared design system and data layer. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("telecomando-android-library-compose"))
        pluginManager.apply(libs.pluginId("telecomando-hilt"))
        pluginManager.apply(libs.pluginId("kotlin-serialization"))
        dependencies {
            add("implementation", project(":core:designsystem"))
            add("implementation", project(":core:model"))
            add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
            add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
            add("implementation", libs.lib("androidx-hilt-lifecycle-viewmodel-compose"))
            add("implementation", libs.lib("androidx-navigation3-runtime"))
            add("implementation", libs.lib("androidx-activity-compose"))
            add("implementation", libs.lib("kotlinx-serialization-json"))
        }
    }
}
