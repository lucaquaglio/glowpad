import com.lucaquaglio.telecomando.buildlogic.lib
import com.lucaquaglio.telecomando.buildlogic.libs
import com.lucaquaglio.telecomando.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("ksp"))
        dependencies {
            add("ksp", libs.lib("hilt-compiler"))
            // Dagger bundles a kotlin-metadata-jvm that cannot read Kotlin 2.5 metadata yet.
            add("ksp", libs.lib("kotlin-metadata-jvm"))
        }
        pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
            dependencies { add("implementation", libs.lib("hilt-core")) }
        }
        pluginManager.withPlugin("com.android.base") {
            pluginManager.apply(libs.pluginId("hilt"))
            dependencies { add("implementation", libs.lib("hilt-android")) }
        }
    }
}
