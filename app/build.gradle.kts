import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    // alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.pacjonek.btbridge"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    lint {
        disable += "SetTextI18n"
    }

    defaultConfig {
        applicationId = "com.pacjonek.btbridge"
        targetSdk = 33
        minSdk = 28
        versionCode = 1
        versionName = "1.0"

        val sendCmdAction = "com.pacjonek.btbridge.SEND_CMD"
        val cmdReceivedAction = "com.pacjonek.btbridge.CMD_RECEIVED"
        manifestPlaceholders["sendCmdAction"] = sendCmdAction
        manifestPlaceholders["cmdReceivedAction"] = cmdReceivedAction
        buildConfigField("String", "ACTION_SEND_CMD", "\"$sendCmdAction\"")
        buildConfigField("String", "ACTION_CMD_RECEIVED", "\"$cmdReceivedAction\"")

        // testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        buildConfig = true
        compose = /*true*/false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

base {
    archivesName = "BtBridge"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.appcompat)
    // implementation(platform(libs.androidx.compose.bom))
    // implementation(libs.androidx.activity.compose)
    // implementation(libs.androidx.compose.material3)
    // implementation(libs.androidx.compose.ui)
    // implementation(libs.androidx.compose.ui.graphics)
    // implementation(libs.androidx.compose.ui.tooling.preview)
    // androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // debugImplementation(libs.androidx.compose.ui.test.manifest)
    // debugImplementation(libs.androidx.compose.ui.tooling)
    // androidTestImplementation(libs.androidx.espresso.core)
    // androidTestImplementation(libs.androidx.junit)
    // testImplementation(libs.junit)

}
