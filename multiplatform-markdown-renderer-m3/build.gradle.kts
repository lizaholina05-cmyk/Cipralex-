plugins {
  kotlin("multiplatform")
  id("com.android.library")
  id("org.jetbrains.compose")
  id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
  androidTarget()

  sourceSets {
    val commonMain by getting {
      dependencies {
        api(project(":multiplatform-markdown-renderer"))
        api("org.jetbrains:markdown:0.7.3")
        compileOnly("org.jetbrains.compose.runtime:runtime:1.11.0-alpha03")
        compileOnly("org.jetbrains.compose.material3:material3:1.11.0-alpha03")
      }
    }
  }
}

android {
  namespace = "com.mikepenz.markdown.m3"
  compileSdk = (findProperty("android.compileSdk") as String).toInt()
  defaultConfig {
    minSdk = (findProperty("android.minSdk") as String).toInt()
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  kotlin {
    jvmToolchain(17)
  }
}
