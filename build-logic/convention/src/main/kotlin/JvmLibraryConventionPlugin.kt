import com.lucaquaglio.telecomando.buildlogic.configureStaticAnalysis
import com.lucaquaglio.telecomando.buildlogic.configureKotlinJvm
import com.lucaquaglio.telecomando.buildlogic.lib
import com.lucaquaglio.telecomando.buildlogic.libs
import com.lucaquaglio.telecomando.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("kotlin-jvm"))
        configureStaticAnalysis()
        configureKotlinJvm()
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            failOnNoDiscoveredTests.set(false)
        }
        dependencies {
            add("testImplementation", platform(libs.lib("junit5-bom")))
            add("testImplementation", libs.lib("junit5-jupiter"))
            add("testRuntimeOnly", libs.lib("junit5-platform-launcher"))
            add("testImplementation", libs.lib("kotlinx-coroutines-test"))
            add("testImplementation", libs.lib("turbine"))
        }
    }
}
