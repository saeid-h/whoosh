plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.whoosh.tracking"
  defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

dependencies {
  api(project(":core:game-api"))
  api(project(":core:render"))
  implementation(libs.mediapipe.vision)

  testImplementation(libs.junit)
  androidTestImplementation(libs.androidx.test.junit)
  androidTestImplementation(libs.androidx.test.runner)
}
