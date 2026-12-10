pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "whoosh"

include(":app")
include(":core:audio")
include(":core:game-api")
include(":core:render")
include(":core:tracking")
include(":core:ui")
include(":games:beat")
include(":games:bop")
include(":games:dance")
include(":games:freeze")
include(":games:fruit")
include(":games:run")
