plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.android)
}

android {
  namespace = "com.pocketnode.server"
  compileSdk = 35

  defaultConfig {
    applicationId = "com.pocketnode.server"
    minSdk = 26
    targetSdk = 28
    versionCode = 2
    versionName = "2.1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  lint {
    disable += "ExpiredTargetSdkVersion"
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  kotlinOptions {
    jvmTarget = "17"
  }

  packaging {
    jniLibs {
      useLegacyPackaging = true
    }
    resources {
      excludes += setOf(
        "META-INF/INDEX.LIST",
        "META-INF/io.netty.versions.properties",
        "META-INF/*.kotlin_module"
      )
    }
  }
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.ktor.server.core)
  implementation(libs.ktor.server.cio)
  implementation(libs.ktor.server.websockets)
  implementation(libs.slf4j.nop)
}
