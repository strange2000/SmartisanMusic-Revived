plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// 签名密钥不入库：由 SMR_KEYSTORE 环境变量指向，缺省取仓库外的 ../key/。
// 这样换机器、重装系统后只要带上同一个 keystore，签名就不变，新版可直接覆盖安装。
val smrKeystore = System.getenv("SMR_KEYSTORE")
    ?.let { rootProject.file(it) }
    ?.takeIf { it.isFile }
    ?: rootProject.file("../key/smartisan-music-debug.keystore").takeIf { it.isFile }

android {
    namespace = "com.smartisan.music"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "app.smartisanmusic.revived"
        minSdk = 27
        targetSdk = 36
        versionCode = 12
        versionName = "0.3.6"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (smrKeystore != null) {
            create("smr") {
                storeFile = smrKeystore
                storePassword = System.getenv("SMR_STORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("SMR_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("SMR_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        debug {
            if (smrKeystore != null) {
                signingConfig = signingConfigs.getByName("smr")
            }
        }
        release {
            if (smrKeystore != null) {
                signingConfig = signingConfigs.getByName("smr")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set(
                output.versionName.map { versionName ->
                    "SmartisanMusic-Revived-$versionName.apk"
                }
            )
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.appcompat.resources)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    constraints {
        implementation(libs.androidx.dynamicanimation) {
            because("Align the transitive transition runtime with the title-bar reference test")
        }
    }
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.dynamicanimation)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
