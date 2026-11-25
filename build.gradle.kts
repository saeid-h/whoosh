import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension

plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.android.lint) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.kotlin.jvm) apply false
}

// Every module shares these settings, so they are stated once here.
fun CommonExtension.whooshDefaults() {
  compileSdk = libs.versions.compileSdk.get().toInt()
  buildToolsVersion = libs.versions.buildTools.get()
  defaultConfig.minSdk = libs.versions.minSdk.get().toInt()
  compileOptions.sourceCompatibility = JavaVersion.VERSION_17
  compileOptions.targetCompatibility = JavaVersion.VERSION_17
}

subprojects {
  pluginManager.withPlugin("com.android.application") {
    extensions.configure<ApplicationExtension> { whooshDefaults() }
  }
  pluginManager.withPlugin("com.android.library") {
    extensions.configure<LibraryExtension> { whooshDefaults() }
  }
  pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
    // Lets the one command in AGENTS.md also run the tests of the plain Kotlin module.
    tasks.register("testDebugUnitTest") { dependsOn("test") }
  }
}
