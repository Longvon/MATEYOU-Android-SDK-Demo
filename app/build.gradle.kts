plugins {
    alias(libs.plugins.android.application)
}

// 版本号唯一真相源在根目录 version.json；每次更新由 scripts/bump-version.cjs 递增。
val versionConfigText = rootProject.file("version.json").readText()
fun versionText(key: String): String? =
    Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").find(versionConfigText)?.groupValues?.get(1)
fun versionNumber(key: String): Int? =
    Regex("\"$key\"\\s*:\\s*(\\d+)").find(versionConfigText)?.groupValues?.get(1)?.toInt()

android {
    namespace = "com.longvon.android_sdk_demo"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.longvon.android_sdk_demo"
        minSdk = 29
        targetSdk = 36
        versionCode = versionNumber("versionCode") ?: 1
        versionName = versionText("versionName") ?: "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(files("libs/v19-ring-sdk-0.3.12.aar"))
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}