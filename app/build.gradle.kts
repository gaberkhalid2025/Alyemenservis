import java.util.Properties
import java.io.FileInputStream
plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.hilt.android)
  alias(libs.plugins.firebase.crashlytics)
  id("com.google.gms.google-services")
  id("kotlin-parcelize")
}

android {
  namespace = "com.example"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.alyemenservices"
    minSdk = 24
    targetSdk = 36
    versionCode = 5
    versionName = "1.2.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    ndk {
        abiFilters.addAll(listOf("arm64-v8a", "armeabi-v7a"))
    }
    val agoraProps = Properties()
    val agoraPropsFile = rootProject.file("local.properties")
    if (agoraPropsFile.exists()) {
        FileInputStream(agoraPropsFile).use { agoraProps.load(it) }
    }
    fun escapeBuildConfig(raw: String): String =
        raw.replace("\\", "\\\\").replace("\"", "\\\"")
    val sigHash = escapeBuildConfig(agoraProps.getProperty("SIGNATURE_HASH") ?: System.getenv("SIGNATURE_HASH") ?: "")
    buildConfigField("String", "SIGNATURE_HASH", "\"$sigHash\"")
    buildConfigField("boolean", "IS_PAYMENT_ENABLED", "false")
    val agoraId = escapeBuildConfig(agoraProps.getProperty("AGORA_APP_ID") ?: System.getenv("AGORA_APP_ID") ?: "")
    buildConfigField("String", "AGORA_APP_ID", "\"$agoraId\"")
    val cdnProductsUrl = escapeBuildConfig(agoraProps.getProperty("CDN_PRODUCTS_URL") ?: System.getenv("CDN_PRODUCTS_URL") ?: "")
    buildConfigField("String", "CDN_PRODUCTS_URL", "\"$cdnProductsUrl\"")
    val imageWorkerUrl = escapeBuildConfig(
        (
            agoraProps.getProperty("IMAGE_WORKER_URL")
                ?: System.getenv("IMAGE_WORKER_URL")
                ?: "https://image-upload.maa736462.workers.dev"
            )
            .ifBlank { "https://image-upload.maa736462.workers.dev" }
    )
    buildConfigField("String", "IMAGE_WORKER_URL", "\"$imageWorkerUrl\"")
    buildConfigField("String", "APPWRITE_PROJECT_ID", "\"6b292e86002d9ddb0954\"")
    buildConfigField("String", "APPWRITE_ENDPOINT", "\"https://fra.cloud.appwrite.io/v1\"")
    val appwriteFunctionUrl = escapeBuildConfig(
        (
            agoraProps.getProperty("APPWRITE_FUNCTION_URL")
                ?: System.getenv("APPWRITE_FUNCTION_URL")
                ?: "https://alyemen-backend.fra.appwrite.run"
            )
            .trim()
            .trimEnd('/')
            .ifBlank { "https://alyemen-backend.fra.appwrite.run" }
    )
    buildConfigField("String", "APPWRITE_FUNCTION_URL", "\"$appwriteFunctionUrl\"")
  }

  signingConfigs {
    val localProperties = Properties()
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        FileInputStream(localPropertiesFile).use { localProperties.load(it) }
    }

    create("releaseConfig") {
      val ksPath = System.getenv("KEYSTORE_PATH") ?: localProperties.getProperty("KEYSTORE_PATH") ?: "${rootDir}/my-release-key.jks"
      val customKeystore = file(ksPath)
      val releaseKeystore = file("${rootDir}/release.keystore")
      val debugKeystore = file("${rootDir}/debug.keystore")
      
      val storePass: String? = System.getenv("RELEASE_KEYSTORE_PASSWORD") ?: System.getenv("STORE_PASSWORD") ?: localProperties.getProperty("RELEASE_KEYSTORE_PASSWORD")
      val keyAl: String? = System.getenv("RELEASE_KEY_ALIAS") ?: System.getenv("KEY_ALIAS") ?: localProperties.getProperty("RELEASE_KEY_ALIAS")
      val keyPass: String? = System.getenv("RELEASE_KEY_PASSWORD") ?: System.getenv("KEY_PASSWORD") ?: localProperties.getProperty("RELEASE_KEY_PASSWORD")

      if (customKeystore.exists() || releaseKeystore.exists()) {
        if (storePass == null || keyAl == null || keyPass == null) {
            throw GradleException("Release keystore passwords are not configured in local.properties or environment variables!")
        }
        storeFile = if (customKeystore.exists()) customKeystore else releaseKeystore
        storePassword = storePass
        keyAlias = keyAl
        keyPassword = keyPass
      } else if (debugKeystore.exists()) {
        storeFile = debugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
    create("debugConfig") {
      val debugKeystore = file("${rootDir}/debug.keystore")
      if (debugKeystore.exists()) {
        storeFile = debugKeystore
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
      }
    }
  }

  lint {
    checkReleaseBuilds = true
    abortOnError = false
  }

  buildTypes {
    release {
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("releaseConfig")
    }
    debug {
      isMinifyEnabled = false
      ndk {
        abiFilters.add("x86_64")
      }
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
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.jvmArgs(
          "-XX:+EnableDynamicAgentLoading",
          "-Djdk.attach.allowAttachSelf=true"
        )
      }
    }
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}



// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation("androidx.fragment:fragment-ktx:1.8.6")
  implementation(libs.androidx.security.crypto)
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation("androidx.core:core-splashscreen:1.0.1")
  implementation(libs.hilt.android)
  ksp(libs.hilt.compiler)
  implementation(libs.androidx.hilt.navigation.compose)
  implementation(libs.androidx.work.runtime.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  ksp(libs.androidx.room.compiler)
  implementation(libs.coil.compose)
  // Unused Retrofit converter commented out to keep APK lean
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.auth)
  implementation(libs.firebase.appcheck)
  implementation(libs.firebase.appcheck.playintegrity)
  debugImplementation(libs.firebase.appcheck.debug)
  implementation(libs.firebase.firestore)
  implementation("com.google.firebase:firebase-database")
  implementation(libs.firebase.storage)
  implementation(libs.firebase.messaging)
  implementation("com.google.firebase:firebase-functions")
  implementation(libs.firebase.crashlytics)
  implementation("com.google.firebase:firebase-analytics")
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.play.services)
  // Unused OkHttp logging interceptor commented out to keep APK lean
  // implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.location)
  // Unused Retrofit dependency commented out to keep APK lean
  // implementation(libs.retrofit)
  
  // 🗺️ Valhalla Offline Navigation Engine
  implementation("io.github.rallista:valhalla-mobile:0.6.4")
  implementation("io.github.rallista:valhalla-models:0.6.0")
  implementation("io.github.rallista:valhalla-models-config:0.5.2")
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.mockk)
  testImplementation(libs.turbine)
  testImplementation(libs.robolectric)
  // Unused screenshot-testing dependencies commented out to keep build fast
  // testImplementation(libs.roborazzi)
  // testImplementation(libs.roborazzi.compose)
  // testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
