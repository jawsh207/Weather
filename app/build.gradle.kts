import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// version.txt: line 1 is the version code, line 2 the version name.
val versionLines = rootProject.file("version.txt").readLines().map { it.trim() }

// Air quality comes through the weather relay (github.com/jawsh207/weather-relay), which holds the
// AirNow key, so no key is built into the app. A build can point at another relay with
// airquality.relay in local.properties or the AIR_QUALITY_RELAY environment variable; an empty
// value turns air quality off.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val airQualityRelay: String = localProps.getProperty("airquality.relay")
    ?: System.getenv("AIR_QUALITY_RELAY")
    ?: "https://weather-relay.jawsh-aed.workers.dev"

android {
    namespace = "app.forecast.weather"
    // Material 3 Expressive (1.5) needs compileSdk 37 and AGP 9.1+.
    compileSdk = 37

    defaultConfig {
        applicationId = "app.forecast.weather"
        minSdk = 36
        targetSdk = 36
        versionCode = versionLines[0].toInt()
        versionName = versionLines[1]
        buildConfigField("String", "AIR_QUALITY_RELAY", "\"$airQualityRelay\"")
    }

    // Unit tests run on the computer, not a phone. Android calls the tested code happens to make
    // return empty defaults instead of failing.
    testOptions { unitTests.isReturnDefaultValues = true }

    // The release key comes from the environment (set in the release workflow from repository
    // secrets). Without it the release build is left unsigned, so local builds still work.
    signingConfigs {
        // Dev builds are signed with a throwaway key kept in the repo, so each dev build installs
        // over the last one. It isn't secret and signs nothing official.
        create("dev") {
            storeFile = file("dev.keystore")
            storePassword = "weather-dev"
            keyAlias = "dev"
            keyPassword = "weather-dev"
        }
        create("release") {
            System.getenv("WEATHER_KEYSTORE_PATH")?.let { path ->
                storeFile = file(path)
                storePassword = System.getenv("WEATHER_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("WEATHER_KEY_ALIAS")
                keyPassword = System.getenv("WEATHER_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // A separate app ID lets a dev build sit beside the official app instead of clashing with it.
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            signingConfig = signingConfigs.getByName("dev")
        }
        release {
            signingConfig = if (System.getenv("WEATHER_KEYSTORE_PATH") != null) signingConfigs.getByName("release") else null
            // R8 shrinks and obfuscates the release build. The rules in proguard-rules.pro keep
            // the classes that Glance and WorkManager look up by name.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

// A failing unit test prints what was expected and what came out, so CI can show it.
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.SHORT
    }
}
