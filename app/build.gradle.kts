plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    // Screenshots of composables from tests on the computer: ./gradlew :app:recordRoborazziDebug
    alias(libs.plugins.roborazzi)
}

// The version people see (1.2.0) and the build number Android uses to tell which copy is newer.
// The release workflow sets both from the tag: ./gradlew assembleRelease -PversionName=1.2.0 -PversionCode=7
val appVersionName = providers.gradleProperty("versionName").getOrElse("0.1.0")
val appVersionCode = providers.gradleProperty("versionCode").getOrElse("1").toInt()

// The key every release is signed with. A phone only installs an update over the app when both
// were signed with the same key, so this key must never change or leak. It lives outside the repo:
// the release workflow passes it in from the repo's GitHub secrets (see README, "Make a release").
val releaseKeystore = providers.environmentVariable("REZO_KEYSTORE").orNull

android {
    namespace = "com.radioactive11.rezo"
    // Build against Android 17.1's APIs, the oldest Compose 1.13 accepts. This only decides which
    // new Android features the code can use; minSdk decides which phones can install it.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.radioactive11.rezo"
        // Android 8.0. Clerk (sign-in) needs Android 7.0 or newer.
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("REZO_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("REZO_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("REZO_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            // Strip unused code and resources, so the download is smaller.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without the release key (a copy you build yourself), use this computer's debug key so
            // it still installs on your own phone. It can't update a copy installed from Releases.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // Tests run on the computer with Robolectric standing in for Android. They need the app's
            // resources (strings, icons, the Geist font) to draw screens.
            isIncludeAndroidResources = true
            all {
                // Draw with Android's real graphics code, so screenshots look like the phone's.
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.maxHeapSize = "2g"
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // Android Studio's live previews of screens. Left out of release builds.
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.session)

    implementation(libs.clerk.android.api)
    implementation(libs.clerk.android.ui)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
