plugins { id("org.jetbrains.kotlin.jvm") }

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
  api("com.badlogicgames.gdx:gdx:1.14.2")
  api("com.badlogicgames.gdx:gdx-freetype:1.14.2")
  testImplementation("junit:junit:4.13.2")
}

// ./gradlew :game:balance -Pruns=12 : bots play so many runs and print how many goals they have done after each (see core/Bots.kt).
tasks.register<JavaExec>("balance") {
  classpath = sourceSets["main"].runtimeClasspath
  mainClass.set("com.jeiel85.ppodeuk.core.BotsKt")
  args = listOf((project.findProperty("runs") ?: "12").toString())
}
