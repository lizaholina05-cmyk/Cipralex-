import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
  kotlin("multiplatform")
  kotlin("plugin.serialization")
  id("com.android.library")
  id("org.jetbrains.compose")
  id("org.jetbrains.kotlin.plugin.compose")
  id("com.mikepenz.aboutlibraries.plugin")
}

aboutLibraries {
  duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
}

compose {
  resources {
    packageOfResClass = "octoconapp.shared.generated.resources"
    generateResClass = always
  }
}

kotlin {
  val essentyVersion = "2.5.0"
  val decomposeVersion = "3.4.0"
  val ktorVersion = "3.4.0"

  androidTarget()

  @OptIn(ExperimentalKotlinGradlePluginApi::class)
  compilerOptions {
    freeCompilerArgs.add("-Xexpect-actual-classes")
  }

  sourceSets {
    val commonMain by getting {
      val kamelVersion = "1.0.9"

      dependencies {
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
        implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")

        implementation("org.jetbrains.compose.runtime:runtime:1.11.0-alpha03")
        implementation("org.jetbrains.compose.foundation:foundation:1.11.0-alpha03")
        implementation("org.jetbrains.compose.material3:material3:1.11.0-alpha03")
        implementation("org.jetbrains.compose.components:components-resources:1.11.0-alpha03")
        implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
        implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")

        api("com.arkivanov.essenty:lifecycle:$essentyVersion")
        implementation("com.arkivanov.essenty:lifecycle-coroutines:$essentyVersion")
        api("com.arkivanov.essenty:state-keeper:$essentyVersion")
        implementation("com.arkivanov.essenty:instance-keeper:$essentyVersion")
        implementation("com.arkivanov.essenty:back-handler:$essentyVersion")

        api("com.arkivanov.decompose:decompose:$decomposeVersion")
        implementation("com.arkivanov.decompose:extensions-compose-experimental:$decomposeVersion")

        implementation(project(":color_picker"))
        implementation(project(":krop"))

        implementation("io.ktor:ktor-client-core:$ktorVersion")
        implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
        implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
        implementation("io.ktor:ktor-client-logging:$ktorVersion")

        implementation("media.kamel:kamel-image:$kamelVersion")
        implementation("media.kamel:kamel-decoder-image-bitmap:$kamelVersion")
        implementation("io.github.vinceglb:filekit-dialogs-compose:0.10.0")
        implementation("com.materialkolor:material-kolor:2.1.1")
        implementation("dev.chrisbanes.haze:haze:1.7.2")

        implementation(project.dependencies.platform("org.kotlincrypto.hash:bom:0.6.1"))
        implementation("org.kotlincrypto.hash:sha2")

        implementation(project(":multiplatform-markdown-renderer"))
        implementation(project(":multiplatform-markdown-renderer-m3"))
        implementation("sh.calvin.reorderable:reorderable:3.0.0")

        implementation("com.mikepenz:aboutlibraries-core:13.2.1")
        implementation("com.mikepenz:aboutlibraries-compose-m3:13.2.1")
        implementation(project(":kotlix"))
      }
    }

    val androidMain by getting {
      dependencies {
        api("androidx.activity:activity-compose:1.12.4")
        api("androidx.appcompat:appcompat:1.7.1")
        api("androidx.core:core-ktx:1.17.0")
        implementation("androidx.core:core-splashscreen:1.2.0")
        api("androidx.security:security-crypto:1.1.0")
        api("androidx.security:security-crypto-ktx:1.1.0")

        implementation("io.ktor:ktor-client-okhttp:$ktorVersion")
        implementation("com.github.skydoves:cloudy:0.5.0")
        implementation("dev.icerock.moko:permissions:0.20.1")
        implementation("dev.icerock.moko:permissions-notifications:0.20.1")
        implementation("dev.icerock.moko:permissions-compose:0.20.1")
      }
    }

    val androidUnitTest by getting {
      dependencies {
        implementation(kotlin("test"))
      }
    }

    all {
      languageSettings.optIn("org.jetbrains.compose.resources.ExperimentalResourceApi")
      languageSettings.optIn("kotlinx.serialization.ExperimentalSerializationApi")
      languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
      languageSettings.optIn("androidx.compose.foundation.layout.ExperimentalLayoutApi")
      languageSettings.optIn("androidx.compose.material3.ExperimentalMaterial3Api")
      languageSettings.optIn("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }
  }
}

android {
  compileSdk = (findProperty("android.compileSdk") as String).toInt()
  namespace = "app.octocon.common"

  sourceSets["main"].manifest.srcFile("src/androidMain/AndroidManifest.xml")
  sourceSets["main"].res.srcDirs("src/androidMain/res", "src/commonMain/res")
  sourceSets["main"].resources.srcDirs("src/commonMain/resources")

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

  buildFeatures {
    buildConfig = true
  }
}

dependencies {
  implementation("androidx.core:core-ktx:1.17.0")
}
