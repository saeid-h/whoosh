plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.whoosh.render"
}

dependencies {
  api(project(":core:game-api"))
  implementation(libs.androidx.graphics.core)

  testImplementation(libs.junit)
}
