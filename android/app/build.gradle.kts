plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "games.linn.translator"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "games.linn.translator"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Where scripts/make_manifest.py output + device-models/ are hosted; override with -PmodelsUrl=...
        buildConfigField("String", "MODELS_URL",
            "\"${findProperty("modelsUrl") ?: "https://huggingface.co/NilEneb/ukde-translator-models/resolve/main"}\"")
        // Phones are arm64; `-Pabis=arm64-v8a,x86_64` adds an emulator build for testing.
        ndk { abiFilters += (findProperty("abis") as String? ?: "arm64-v8a").split(",") }
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_shared", "-DCMAKE_BUILD_TYPE=Release")
                targets += "native"
            }
        }
    }

    // Release key lives outside the repo (~/.gradle/gradle.properties: UKDE_STORE_FILE, ..._PASSWORD, ...).
    val releaseStore = findProperty("UKDE_STORE_FILE") as String?
    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = findProperty("UKDE_STORE_PASSWORD") as String
                keyAlias = findProperty("UKDE_KEY_ALIAS") as String
                keyPassword = findProperty("UKDE_KEY_PASSWORD") as String
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { jniLibs { useLegacyPackaging = false } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    // sherpa-onnx (Piper TTS + Silero VAD); fetched by scripts/fetch_device_models.sh
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("com.github.csukuangfj.piper-phonemize:piper-phonemize:v1.6.1")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
