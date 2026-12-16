import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Release settings come from environment variables (CI) or android/local.properties
// (local builds); neither is committed. See android/RELEASE.md.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun releaseSetting(name: String): String? =
    System.getenv(name)?.takeIf { it.isNotBlank() } ?: localProps.getProperty(name)?.takeIf { it.isNotBlank() }

val releaseKeystore = releaseSetting("CHALKBOARD_KEYSTORE_FILE")

// Committed so each version's schema can be diffed when writing the next migration.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "org.greensidegaming.chalkboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.greensidegaming.chalkboard"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseSetting("CHALKBOARD_VERSION_CODE")?.toInt() ?: 1
        versionName = releaseSetting("CHALKBOARD_VERSION_NAME") ?: "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Real AdMob ids (public; they ship in the app). Debug builds keep the real app id, so the consent
        // messages load, but override the ad units with Google's test units, which only serve test ads.
        manifestPlaceholders["admobAppId"] = "ca-app-pub-2661884248650068~9254330918"
        buildConfigField("String", "AD_APP_OPEN", "\"ca-app-pub-2661884248650068/4149555920\"")
        buildConfigField("String", "AD_INTERSTITIAL", "\"ca-app-pub-2661884248650068/8467862854\"")
        buildConfigField("String", "AD_NATIVE", "\"ca-app-pub-2661884248650068/1416028489\"")
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = releaseSetting("CHALKBOARD_KEYSTORE_PASSWORD")
                keyAlias = releaseSetting("CHALKBOARD_KEY_ALIAS")
                keyPassword = releaseSetting("CHALKBOARD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // 10.0.2.2 only works in the emulator; phones need CHALKBOARD_DEBUG_API_URL.
            val debugApiUrl = releaseSetting("CHALKBOARD_DEBUG_API_URL") ?: "http://10.0.2.2:8080/"
            buildConfigField("String", "API_BASE_URL", "\"$debugApiUrl\"")
            buildConfigField("String", "AD_APP_OPEN", "\"ca-app-pub-3940256099942544/9257395921\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "AD_NATIVE", "\"ca-app-pub-3940256099942544/2247696110\"")
        }
        release {
            val apiUrl = releaseSetting("CHALKBOARD_API_URL")
            val wantsRelease = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
            check(!wantsRelease || apiUrl?.startsWith("https://") == true) {
                "Release builds need CHALKBOARD_API_URL set to an https:// URL (env var or local.properties)."
            }
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl ?: ""}\"")
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.print)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.play.billing)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.androidx.fragment)
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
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
