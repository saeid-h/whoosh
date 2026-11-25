plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.whoosh.ui"
}

dependencies {
  api(project(":core:audio"))
  api(project(":core:game-api"))
  api(project(":core:render"))

  testImplementation(libs.junit)
}
