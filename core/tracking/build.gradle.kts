plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.whoosh.tracking"
}

dependencies {
  api(project(":core:game-api"))

  testImplementation(libs.junit)
}
