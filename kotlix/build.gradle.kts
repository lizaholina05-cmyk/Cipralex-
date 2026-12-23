import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
  kotlin("multiplatform")
  kotlin("plugin.serialization")
  id("com.android.library")
}

kotlin {
  androidTarget()

  @OptIn(ExperimentalKotlinGradlePluginApi::class)
  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
  }

  sourceSets {
    val ktorVersion = "3.4.0"

    val commonMain by getting {
      dependencies {
        compileOnly("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
        compileOnly("io.ktor:ktor-client-core:$ktorVersion")
        compileOnly("io.ktor:ktor-client-content-negotiation:$ktorVersion")
        compileOnly("io.ktor:ktor-client-logging:$ktorVersion")
        compileOnly("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
      }
    }

    val androidMain by getting {
      dependencies {
        compileOnly("io.ktor:ktor-client-okhttp:$ktorVersion")
      }
    }
  }
}

android {
  compileSdk = (findProperty("android.compileSdk") as String).toInt()
  namespace = "app.octocon.common"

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
