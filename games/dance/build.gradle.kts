plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.whoosh.dance"
}

dependencies {
  implementation(project(":core:audio"))
  implementation(project(":core:game-api"))
  implementation(project(":core:render"))
  implementation(project(":core:ui"))

  testImplementation(libs.junit)
}
