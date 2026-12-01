// The decoder is built from source for every ABI (src/main/cpp/CMakeLists.txt). CMake downloads
// OpenCV's sources and checks their SHA-256: the archives are kept in Gradle's cache, unpacked in
// build/, and never in the repository.
plugins {
    id("com.android.library")
}

val allAbis = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
// -Pabi=arm64-v8a builds OpenCV for that ABI alone, for a quick local build.
val onlyAbi: String? = providers.gradleProperty("abi").orNull?.also {
    require(it in allAbis) { "-Pabi must be one of $allAbis, not $it" }
}

android {
    namespace = "io.github.bropines.wechatqr"
    compileSdk = 36
    ndkVersion = "28.2.13676358"
    // Plain Java: no Kotlin runtime for the apps that use this.
    enableKotlin = false

    defaultConfig {
        minSdk = 21
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
        ndk { abiFilters += onlyAbi?.let { listOf(it) } ?: allAbis }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DQR_DOWNLOADS=${gradle.gradleUserHomeDir}/caches/wechat-qr-opencv",
                    "-DQR_SOURCES=${layout.buildDirectory.get().asFile}/opencv-src",
                    "-DANDROID_STL=c++_static",
                )
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    // Only draws the codes the tests read.
    androidTestImplementation("com.google.zxing:core:3.5.4")
}
