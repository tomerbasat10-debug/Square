/**
 * Macrobenchmark baseline for Square: cold start, scrolling a long playlist
 * and opening the player, measured on a real phone against the `dev` build
 * (release-shaped and profileable; see the app's build types).
 *
 * Run with a signed-in phone attached:
 *   ./gradlew :benchmark:connectedDevAndroidTest
 * Results land in benchmark/build/outputs/connected_android_test_additional_output/.
 * See docs/testing.md.
 */
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "dev.lelonio.square.benchmark"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        // Matches the app's `dev` build: release without the shrinker, and
        // profileable from the shell (src/dev/AndroidManifest.xml).
        create("dev") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

// Only the `dev` variant measures anything; debug is not representative and
// release needs the real signing key.
androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "dev" }
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
