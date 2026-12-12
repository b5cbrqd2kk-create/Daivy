// Модуль app — Android-приложение Daivy (Kotlin + Jetpack Compose, MVVM)
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ru.brodsky.daivy"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ru.brodsky.daivy"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Адрес сервера: localhost:8080 эмулятора пробрасывается на компьютер через «adb reverse»
        buildConfigField("String", "BASE_URL", "\"http://localhost:8080/\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.ui.tooling)
}

// Перед каждой сборкой пробрасываем порт 8080 эмулятора на компьютер (adb reverse),
// чтобы приложение видело сервер по адресу localhost:8080.
val adbReverse by tasks.registering(Exec::class) {
    val adb = androidComponents.sdkComponents.sdkDirectory.get().asFile.resolve("platform-tools/adb")
    commandLine(adb.absolutePath, "reverse", "tcp:8080", "tcp:8080")
    isIgnoreExitValue = true
}
tasks.named("preBuild") { dependsOn(adbReverse) }
