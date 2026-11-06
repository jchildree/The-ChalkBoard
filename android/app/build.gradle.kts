plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// The API a release build talks to, passed per build so no deployment's URL
// lives in the repo: ./gradlew assembleRelease -Pchalkboard.apiBaseUrl=https://api.example.com/
// (or set CHALKBOARD_API_BASE_URL). Checked by verifyReleaseApiBaseUrl below.
val releaseApiBaseUrl: String = providers.gradleProperty("chalkboard.apiBaseUrl")
    .orElse(providers.environmentVariable("CHALKBOARD_API_BASE_URL"))
    .getOrElse("")

android {
    namespace = "com.chalkboard.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.chalkboard.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // 10.0.2.2 is the emulator's alias for the host running the API.
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Fail a release build up front rather than ship an app that reaches nothing.
// preReleaseBuild runs before every release variant task (assemble, bundle, install).
val verifyReleaseApiBaseUrl by tasks.registering {
    val url = releaseApiBaseUrl
    doLast {
        check(url.startsWith("https://") && url.endsWith("/")) {
            "Release builds need an https API URL ending in '/': " +
                "pass -Pchalkboard.apiBaseUrl=https://your-api-host/ or set CHALKBOARD_API_BASE_URL (got '$url')"
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(verifyReleaseApiBaseUrl)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit.kotlinx.serialization.converter)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.health.connect.client)
    implementation(libs.play.services.location)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
