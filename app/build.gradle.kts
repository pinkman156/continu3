plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "app.continu3"
    minSdk = 33
    targetSdk = 37
    versionCode = 20
    versionName = "2.0"

  }

  // personal.keystore isn't in the repo, because the repo is public. Without it, builds can't update
  // the app on the phone, so they fall back to this computer's own debug key.
  val personalKey = file("personal.keystore")
  signingConfigs {
    if (personalKey.exists()) create("personal") {
      storeFile = personalKey
      storePassword = "android"
      keyAlias = "continue"
      keyPassword = "android"
    }
  }

  buildTypes {
    val key = signingConfigs.findByName("personal") ?: signingConfigs.getByName("debug")
    debug { signingConfig = key }
    release {
      isMinifyEnabled = false
      signingConfig = key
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
    unitTests.isIncludeAndroidResources = true
    // Lets a machine with a Maven mirror pass it on to Robolectric.
    unitTests.all { t -> System.getProperty("robolectric.dependency.repo.url")?.let { t.systemProperty("robolectric.dependency.repo.url", it) } }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)

  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}
