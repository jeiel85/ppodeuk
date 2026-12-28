import java.util.Properties
import javax.inject.Inject

plugins { id("com.android.application") }

// Play upload key: <repo>/.keystore/release-signing.properties (git-ignored). Without it a release build is left unsigned.
val signingFile = rootProject.file(".keystore/release-signing.properties")
val signing = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use(::load) }

android {
  namespace = "com.jeiel85.ppodeuk"
  compileSdk = 36
  defaultConfig {
    applicationId = "com.jeiel85.ttaeppaego"
    minSdk = 26
    targetSdk = 36
    versionCode = 4
    versionName = "0.3.0"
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
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      ndk.debugSymbolLevel = "SYMBOL_TABLE"
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  // The pictures, sounds, letters and shaders are the same files that the window on a computer uses.
  sourceSets["main"].assets.srcDir(rootProject.file("assets"))
}

dependencies {
  implementation(project(":game"))
  implementation("com.badlogicgames.gdx:gdx-backend-android:1.14.2")
  // Ads (Google's mobile ads SDK) and the one purchase that takes them away (Play billing): see shop/.
  implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
  implementation("com.android.billingclient:billing:9.2.1")
  // (Both bring an old androidx.fragment along, which Play calls outdated.)
  constraints { implementation("androidx.fragment:fragment:1.9.2") }
}

/** libGDX keeps its native code in a jar for each kind of processor: taken out to where Android looks for it. */
abstract class Natives : DefaultTask() {
  @get:InputFiles abstract val jars: ConfigurableFileCollection
  @get:OutputDirectory abstract val out: DirectoryProperty
  @get:Inject abstract val archives: ArchiveOperations
  @get:Inject abstract val files: FileSystemOperations
  @TaskAction fun take() = files.sync {
    into(out)
    for (jar in jars) from(archives.zipTree(jar)) { include("*.so"); into(Regex("natives-(.+)\\.jar").find(jar.name)!!.groupValues[1]) }
  }.let { }
}
val natives: Configuration by configurations.creating
dependencies { for (abi in listOf("armeabi-v7a", "arm64-v8a", "x86_64")) for (part in listOf("gdx-platform", "gdx-freetype-platform")) natives("com.badlogicgames.gdx:$part:1.14.2:natives-$abi") }
val takeNatives = tasks.register<Natives>("takeNatives") { jars.from(natives) }
androidComponents { onVariants { it.sources.jniLibs?.addGeneratedSourceDirectory(takeNatives, Natives::out) } }

// An unsigned bundle cannot be uploaded, and one with stand-in pictures (tools/art.py --stand-in) must not be: stop early instead of handing one over.
tasks.matching { it.name == "bundleRelease" }.configureEach {
  val hasKey = signingFile.exists(); val standIn = rootProject.file("assets/gfx/stand-in.txt")
  doFirst { if (standIn.exists()) throw GradleException(standIn.readText()); if (!hasKey) throw GradleException("bundleRelease needs .keystore/release-signing.properties") }
}
