import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

val dotEnvText: String = providers
  .fileContents(rootProject.layout.projectDirectory.file(".env"))
  .asText
  .orNull
  .orEmpty()

val dotEnvMap: Map<String, String> = dotEnvText
  .lineSequence()
  .map { it.trim() }
  .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
  .associate { line ->
    val key = line.substringBefore('=').trim()
    val value = line.substringAfter('=').trim().trim('"', '\'')
    key to value
  }

fun isPlaceholderSecret(value: String): Boolean {
  val trimmed = value.trim()
  return trimmed.isBlank() ||
    trimmed.equals("MY_MAPS_API_KEY", ignoreCase = true) ||
    trimmed.equals("MY_MAPS3D_API_KEY", ignoreCase = true) ||
    trimmed.startsWith("your_", ignoreCase = true)
}

fun readRealSecretValue(vararg keys: String): String {
  for (key in keys) {
    val fromFile = dotEnvMap[key]?.trim().orEmpty()
    if (!isPlaceholderSecret(fromFile)) return fromFile
    val fromEnv = providers.environmentVariable(key).orNull?.trim().orEmpty()
    if (!isPlaceholderSecret(fromEnv)) return fromEnv
  }
  return ""
}

fun asBuildConfigString(value: String): String =
  "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val rawCloudName = readRealSecretValue(
  "VITE_CLOUDINARY_CLOUD_NAME",
  "CLOUDINARY_CLOUD_NAME",
  "CLOUDINARY_CLOUD"
)
val cloudinaryCloudName = if (
  rawCloudName.isBlank() ||
  rawCloudName.equals("elfayomy", ignoreCase = true)
) "pqmibwen" else rawCloudName
val rawPreset = readRealSecretValue(
  "VITE_CLOUDINARY_UPLOAD_PRESET",
  "CLOUDINARY_UPLOAD_PRESET",
  "CLOUDINARY_PRESET"
)
val cloudinaryUploadPreset = rawPreset.ifBlank { "elfayomy" }
val agoraAppId = readRealSecretValue("AGORA_APP_ID", "VITE_AGORA_APP_ID")
val rawAgoraToken = readRealSecretValue("AGORA_TEMP_TOKEN", "VITE_AGORA_TEMP_TOKEN", "AGORA_TOKEN")
val agoraTempToken = rawAgoraToken.ifBlank {
  "007eJxTYCgx+N/FYOWn9MhduHhPVdgENW6OY2uuZ/7YVGTAUb5A/YMCQ2JSkoGRmZGJsUlaqomFgYVlqkGSmYmpuYG5uZmhsamp+zXV7IZARoad0jUsTAyMYAji8zCkpObm6yZnJOblpeYwMDDBZVgYDA0MDAGHpSEe"
}
val rawMapsApiKey = readRealSecretValue("MAPS_API_KEY", "GOOGLE_MAPS_API_KEY", "VITE_MAPS_API_KEY", "MAP_API_KEY")
val rawMaps3dApiKey = readRealSecretValue(
  "MAPS3D_API_KEY",
  "MAPS_3D_API_KEY",
  "MAP_3D_API_KEY",
  "GOOGLE_MAPS_3D_API_KEY",
  "VITE_MAPS3D_API_KEY"
)
val resolvedMapsApiKey = rawMapsApiKey.ifBlank { rawMaps3dApiKey }
val resolvedMaps3dApiKey = rawMaps3dApiKey.ifBlank { rawMapsApiKey }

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
    buildConfigField("String", "MAPS_API_KEY", asBuildConfigString(resolvedMapsApiKey.ifBlank { "MY_MAPS_API_KEY" }))
    buildConfigField("String", "MAPS3D_API_KEY", asBuildConfigString(resolvedMaps3dApiKey.ifBlank { "MY_MAPS3D_API_KEY" }))

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    manifestPlaceholders["MAPS_API_KEY"] = resolvedMapsApiKey.ifBlank { "MY_MAPS_API_KEY" }
    manifestPlaceholders["MAPS3D_API_KEY"] = resolvedMaps3dApiKey.ifBlank { "MY_MAPS3D_API_KEY" }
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
  ignoreList.add("MAPS_API_KEY")
  ignoreList.add("MAPS3D_API_KEY")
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
  implementation(libs.firebase.messaging)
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
