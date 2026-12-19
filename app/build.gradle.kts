import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

fun readDotEnvValue(key: String): String {
  val envFile = rootProject.file(".env")
  val fromFile = if (envFile.isFile) {
    envFile.readLines()
      .firstOrNull { it.trimStart().startsWith("$key=") }
      ?.substringAfter('=')
      ?.trim()
      ?.trim('"', '\'')
      .orEmpty()
  } else {
    ""
  }
  return fromFile.ifBlank { System.getenv(key)?.trim().orEmpty() }
}

fun asBuildConfigString(value: String): String =
  "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val rawCloudName = readDotEnvValue("VITE_CLOUDINARY_CLOUD_NAME")
  .ifBlank { readDotEnvValue("CLOUDINARY_CLOUD_NAME") }
  .ifBlank { readDotEnvValue("CLOUDINARY_CLOUD") }
val cloudinaryCloudName = if (
  rawCloudName.isBlank() ||
  rawCloudName.contains("your_") ||
  rawCloudName.equals("elfayomy", ignoreCase = true)
) "pqmibwen" else rawCloudName
val rawPreset = readDotEnvValue("VITE_CLOUDINARY_UPLOAD_PRESET")
  .ifBlank { readDotEnvValue("CLOUDINARY_UPLOAD_PRESET") }
val cloudinaryUploadPreset = if (rawPreset.isBlank() || rawPreset.contains("your_")) "elfayomy" else rawPreset
val agoraAppId = readDotEnvValue("AGORA_APP_ID").ifBlank { readDotEnvValue("VITE_AGORA_APP_ID") }
val rawAgoraToken = readDotEnvValue("AGORA_TEMP_TOKEN").ifBlank { readDotEnvValue("VITE_AGORA_TEMP_TOKEN") }
val agoraTempToken = if (rawAgoraToken.isBlank() || rawAgoraToken.contains("your_")) {
    "007eJxTYCgx+N/FYOWn9MhduHhPVdgENW6OY2uuZ/7YVGTAUb5A/YMCQ2JSkoGRmZGJsUlaqomFgYVlqkGSmYmpuYG5uZmhsamp+zXV7IZARoad0jUsTAyMYAji8zCkpObm6yZnJOblpeYwMDDBZVgYDA0MDAGHpSEe"
} else {
    rawAgoraToken
}

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.elfayomy.shuttle"
    // Apache POI's Android bytecode requires MethodHandle support from Android 8.0 (API 26).
    minSdk = 26
    targetSdk = 36
    versionCode = 2
    versionName = "1.1"

    buildConfigField("String", "CLOUDINARY_CLOUD_NAME", asBuildConfigString(cloudinaryCloudName))
    buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", asBuildConfigString(cloudinaryUploadPreset))
    buildConfigField("String", "AGORA_APP_ID", asBuildConfigString(agoraAppId))
    buildConfigField("String", "AGORA_TEMP_TOKEN", asBuildConfigString(agoraTempToken))

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    val resolvedMapsApiKey = readDotEnvValue("MAPS_API_KEY").takeIf {
      it.isNotBlank() && it != "MY_MAPS_API_KEY" && !it.startsWith("your_")
    }
    val resolvedMaps3dApiKey = readDotEnvValue("MAPS3D_API_KEY").takeIf {
      it.isNotBlank() && it != "MY_MAPS3D_API_KEY" && !it.startsWith("your_")
    } ?: resolvedMapsApiKey
    manifestPlaceholders["MAPS_API_KEY"] = resolvedMapsApiKey ?: "MY_MAPS_API_KEY"
    manifestPlaceholders["MAPS3D_API_KEY"] = resolvedMaps3dApiKey ?: "MY_MAPS3D_API_KEY"
    ndk {
      abiFilters += listOf("arm64-v8a", "x86_64")
    }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("VITE_FIREBASE_DATABASE_ID")
  ignoreList.add("VITE_CLOUDINARY_CLOUD_NAME")
  ignoreList.add("VITE_CLOUDINARY_UPLOAD_PRESET")
  ignoreList.add("AGORA_APP_ID")
  ignoreList.add("AGORA_TEMP_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.functions)
  // implementation(libs.firebase.storage)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  implementation(libs.play.services.location)
  implementation(libs.maps.compose)
  implementation(libs.play.services.maps)
  implementation(libs.play.services.maps3d)
  // implementation(libs.maplibre.android)
  implementation(libs.androidx.biometric)
  // implementation(libs.retrofit)
  
  // Phase 2: New dependencies
  implementation(libs.okhttp)
  implementation(libs.logging.interceptor)
  implementation(libs.kotlinx.coroutines.play.services)
  // implementation(libs.kotlinx.serialization.json)
  implementation(libs.itext7.core)
  implementation(libs.poi)
  implementation(libs.poi.ooxml)
  implementation(libs.agora.voice.sdk)
  
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
