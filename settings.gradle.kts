pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
  repositories {
    maven {
      url = uri("https://maven.mapbox.com")
      content {
        includeGroupByRegex("com\\.mapbox.*")
      }
    }
    maven { url = uri("https://download.agora.io/maven/") }
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
    maven {
      url = uri("https://maven.mapbox.com")
      content {
        includeGroupByRegex("com\\.mapbox.*")
      }
    }
    maven { url = uri("https://download.agora.io/maven/") }
  }
}

rootProject.name = "Fayoumi Transport"

include(":app")
