import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "com.whoosh.play"

  defaultConfig {
    applicationId = "com.whoosh.play"
    targetSdk = libs.versions.targetSdk.get().toInt()
    versionCode = 1
    versionName = "1.0.0"
    ndk { abiFilters += "arm64-v8a" }
  }

  // Only the release workflow has the key (ADR 0017); without it a release build stays unsigned.
  System.getenv("WHOOSH_KEYSTORE")?.let { keystore ->
    signingConfigs.create("release") {
      storeFile = file(keystore)
      storePassword = System.getenv("WHOOSH_KEYSTORE_PASSWORD")
      keyAlias = System.getenv("WHOOSH_KEY_ALIAS")
      keyPassword = System.getenv("WHOOSH_KEY_PASSWORD")
    }
    buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
  }

  buildFeatures { compose = true }

  // The family's recordings stay out of git; docs/voice-script.md says how to make them.
  sourceSets.getByName("main").assets.srcDir(rootProject.file("local-assets/voice-pack"))

  androidResources { noCompress += listOf("task", "opus") }

  lint { checkDependencies = true }
}

dependencies {
  implementation(project(":core:render"))
  implementation(project(":core:tracking"))
  implementation(project(":core:ui"))
  implementation(project(":games:beat"))
  implementation(project(":games:bop"))
  implementation(project(":games:dance"))
  implementation(project(":games:freeze"))
  implementation(project(":games:fruit"))
  implementation(project(":games:run"))

  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.core)

  testImplementation(libs.junit)
}

/** Fails the build when a library sneaks a permission past the promise of "camera only". */
abstract class CheckPermissions : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val mergedManifest: RegularFileProperty

  @get:Input abstract val allowed: SetProperty<String>

  @TaskAction
  fun check() {
    val doc =
      DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(mergedManifest.get().asFile)
    val nodes = doc.getElementsByTagName("uses-permission")
    val asked =
      (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("android:name").nodeValue }
    val extra = asked - allowed.get()
    if (extra.isNotEmpty()) throw GradleException("Permissions beyond the camera: $extra")
  }
}

androidComponents {
  onVariants { variant ->
    val name = variant.name.replaceFirstChar { it.uppercase() }
    val check =
      tasks.register<CheckPermissions>("check${name}Permissions") {
        mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
        // The second entry is AndroidX's own signature permission; it grants nothing to anyone else.
        allowed.set(
          variant.applicationId.map {
            setOf("android.permission.CAMERA", "$it.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
          }
        )
      }
    tasks.matching { it.name == "assemble$name" }.configureEach { dependsOn(check) }
  }
}

// RepositoryTest reads files outside this module; without this Gradle would skip it when they change.
tasks.withType<Test>().configureEach {
  inputs
    .files(
      fileTree(rootDir) {
        include("THIRD_PARTY_NOTICES.md", "**/src/main/assets/**", "**/src/main/res/**")
        exclude("**/build/**")
      }
    )
    .withPathSensitivity(PathSensitivity.RELATIVE)
    .withPropertyName("repositoryFiles")
}
