import java.util.Properties

plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.plugin.compose")
}

// Play upload key: <repo>/.keystore/release-signing.properties (git-ignored). Without it a release build is left unsigned.
val signingFile = rootProject.file(".keystore/release-signing.properties")
val signing = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use(::load) }

android {
  namespace = "com.jeiel85.ppodeuk"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.jeiel85.ppodeuk"
    minSdk = 26
    targetSdk = 36
    versionCode = 3
    versionName = "0.2.1"
  }
  signingConfigs {
    if (signingFile.exists()) create("upload") {
      storeFile = signingFile.resolveSibling(signing.getProperty("keystorePath"))
      storePassword = signing.getProperty("storePassword")
      keyAlias = signing.getProperty("keyAlias")
      keyPassword = signing.getProperty("keyPassword")
    }
  }
  buildTypes {
    debug { applicationIdSuffix = ".debug" }
    release {
      signingConfig = signingConfigs.findByName("upload")
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures { compose = true }
}

dependencies {
  implementation(platform("androidx.compose:compose-bom:2024.12.01"))
  implementation("androidx.core:core-ktx:1.15.0")
  implementation("androidx.activity:activity-compose:1.10.1")
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  // Only the debug build draws previews (tools/preview.sh renders them without a device).
  debugImplementation("androidx.compose.ui:ui-tooling-preview")
  debugImplementation("androidx.compose.ui:ui-tooling")
  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
  // Ads (Google's mobile ads SDK) and the one purchase that takes them away (Play billing): see shop/.
  implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
  implementation("com.android.billingclient:billing-ktx:9.2.1")
  testImplementation("junit:junit:4.13.2")
  testImplementation("org.json:json:20240303")
}

// An unsigned bundle cannot be uploaded, so stop early instead of handing one over.
tasks.matching { it.name == "bundleRelease" }.configureEach {
  val hasKey = signingFile.exists()
  doFirst { if (!hasKey) throw GradleException("bundleRelease needs .keystore/release-signing.properties") }
}
