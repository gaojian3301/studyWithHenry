plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.test.app.democode"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    // 指定 NDK 版本（要和本机 SDK 目录下已安装的版本一致，否则 Gradle 会去下载）。
    // 不写时 AGP 使用默认/最新版本，不同机器结果可能不一致。
    ndkVersion = "27.1.12297006"

    defaultConfig {
        applicationId = "com.test.app.democode"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 只编这几个 ABI 可以显著缩短构建时间；
        // 全部删掉则默认编 armeabi-v7a / arm64-v8a / x86 / x86_64 四种。
        // 真机一般是 arm64-v8a，模拟器一般是 x86_64。
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        // 传给 CMake 的编译参数
        externalNativeBuild {
            cmake {
                // 打开 C++ 异常与 RTTI（用到 try/catch、dynamic_cast 时必须）
                arguments += "-DCMAKE_CXX_FLAGS=-fexceptions -frtti"
                cppFlags += "-std=c++17"
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        aidl = true
        compose = true
    }

    // ---------------------------------------------------------------------
    // 原生代码构建配置：告诉 AGP 源码在 src/main/cpp，用 CMake 编译。
    // path 指向 CMakeLists.txt（相对 module 目录）。
    // 构建产物 libndkdemo.so 会被自动打包进 APK 的 lib/<abi>/ 下。
    // ---------------------------------------------------------------------
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.material)
    //implementation(libs.play.services.measurement.api)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}