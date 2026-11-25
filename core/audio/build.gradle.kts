plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.whoosh.audio"
}

dependencies {
  testImplementation(libs.junit)
}
