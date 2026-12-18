import java.util.Properties
import groovy.json.JsonSlurper

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(keystorePropertiesFile.inputStream())
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}
val mapKitJsToken = providers.gradleProperty("mapKitJsToken").orNull
    ?: localProperties.getProperty("mapkit.js.token", "")

val appsFlyerDevKey = localProperties.getProperty("appsflyer.dev.key", System.getenv("CORUS_APPSFLYER_DEV_KEY") ?: "")
require(appsFlyerDevKey.all { it.isLetterOrDigit() || it in "_-" }) { "Invalid AppsFlyer developer key format" }

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties()
if (versionPropsFile.exists()) {
    versionProps.load(versionPropsFile.inputStream())
}

val resolvedVersionCode = providers.gradleProperty("versionCode").orNull?.toInt()
    ?: (versionProps["VERSION_CODE"] as? String)?.toInt()
    ?: 1
val resolvedVersionName = providers.gradleProperty("versionName").orNull
    ?: (versionProps["VERSION_NAME"] as? String)
    ?: "1.5.2"

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val appleMusicSdk = listOf(
    file("libs/apple-musickit/MediaPlayback-release-1.1.4.aar"),
    file("libs/apple-musickit/MusicKitAuth-release-1.1.5.aar"),
)
val hasAppleMusicSdk = appleMusicSdk.all { it.isFile }
require(hasAppleMusicSdk || (appleMusicSdk.none { it.exists() } &&
    providers.gradleProperty("requireAppleMusicSdk").orNull != "true")) {
    "Install both Apple MusicKit libraries as described in app/libs/apple-musickit/README.md."
}

android {
    sourceSets.getByName("main").java.srcDir(
        if (hasAppleMusicSdk) "src/appleMusic/java" else "src/withoutAppleMusic/java",
    )
    sourceSets.maybeCreate("staging").java.srcDir("src/debug/java")
    // Rive and MusicKit both ship the Android NDK's shared C++ runtime.
    if (hasAppleMusicSdk) packaging.jniLibs.pickFirsts.add("**/libc++_shared.so")
    namespace = "fm.corus.android"
    compileSdk = 36

    signingConfigs {
        create("staging") {
            storeFile = file("${System.getProperty("user.home")}/.corus-keys/corus-android-staging.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            storeFile = file(keystoreProperties["storeFile"] as String)
            storePassword = keystoreProperties["storePassword"] as String
            keyAlias = keystoreProperties["keyAlias"] as String
            keyPassword = keystoreProperties["keyPassword"] as String
        }
    }

    defaultConfig {
        applicationId = "fm.corus.android"
        manifestPlaceholders["corusAppLabel"] = "@string/app_name"
        manifestPlaceholders["corusUrlScheme"] = "corus"
        buildConfigField("boolean", "CORUS_STAGING", "false")
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"6c95dc15990f43b0a3ed93f71f7d9689\"")
        buildConfigField("String", "SPOTIFY_REDIRECT_URI", "\"corus://spotify-auth\"")
        buildConfigField("String", "CORUS_URL_SCHEME", "\"corus\"")
        manifestPlaceholders["appleMusicSdkEnabled"] = hasAppleMusicSdk
        minSdk = 26
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName
        buildConfigField("String", "APPSFLYER_DEV_KEY", "\"${appsFlyerDevKey}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField(
                "String",
                "APP_CHECK_DEBUG_TOKEN",
                "\"${localProperties.getProperty("appcheck.debug.token", "")}\""
            )
            buildConfigField(
                "String",
                "FIREBASE_EMULATOR_HOST",
                "\"${localProperties.getProperty("firebase.emulator.host", "")}\""
            )
            // MapKit JS tokens are public browser tokens, but they are short
            // lived. Keep the local QA token out of source control; releases
            // take their current token from Firebase Remote Config instead.
            buildConfigField(
                "String",
                "MAPKIT_JS_TOKEN",
                "\"$mapKitJsToken\""
            )
        }
        create("staging") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
            signingConfig = signingConfigs.getByName("staging")
            manifestPlaceholders["corusAppLabel"] = "Corus Staging"
            manifestPlaceholders["corusUrlScheme"] = "corus-staging"
            buildConfigField("boolean", "CORUS_STAGING", "true")
            buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"237e99bc39e14255aae3eb460c748fa9\"")
            buildConfigField("String", "SPOTIFY_REDIRECT_URI", "\"corus-staging://spotify-auth\"")
            buildConfigField("String", "CORUS_URL_SCHEME", "\"corus-staging\"")
            buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"\"")
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"\"")
            buildConfigField("String", "MAPKIT_JS_TOKEN", "\"\"")
            buildConfigField("String", "APPSFLYER_DEV_KEY", "\"\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"\"")
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"\"")
            buildConfigField("String", "MAPKIT_JS_TOKEN", "\"\"")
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

val verifyStagingConfiguration = tasks.register("verifyStagingConfiguration") {
    val config = file("src/staging/google-services.json")
    inputs.file(config)
    doLast {
        val parsed = JsonSlurper().parse(config) as Map<*, *>
        check((parsed["project_info"] as Map<*, *>)["project_id"] == "cymbal-remake-staging") {
            "Staging refuses a non-staging Firebase project"
        }
        check((parsed["client"] as List<*>).any { raw ->
            val info = (raw as Map<*, *>)["client_info"] as Map<*, *>
            (info["android_client_info"] as Map<*, *>)["package_name"] == "fm.corus.android.staging"
        }) { "Staging requires its separate package identity" }
    }
}
tasks.matching { it.name == "preStagingBuild" }.configureEach { dependsOn(verifyStagingConfiguration) }

dependencies {
    implementation("androidx.core:core-splashscreen:1.2.0")
    if (hasAppleMusicSdk) {
        implementation(files(appleMusicSdk))
        implementation("androidx.media:media:1.7.0")
    }
    implementation("com.appsflyer:af-android-sdk:7.0.4")
    implementation("com.android.installreferrer:installreferrer:2.2")
    // Classic View runtime; avoids upgrading the app's Compose BOM for gifts.
    implementation("app.rive:rive-android:10.5.3") {
        // We embed RiveAnimationView, not Rive's experimental Compose wrapper.
        exclude(group = "androidx.lifecycle")
    }
    // Compose BOM
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material.icons)
    implementation(libs.haze)
    debugImplementation(libs.compose.ui.tooling)

    // AndroidX
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation(libs.datastore.preferences)
    implementation(libs.appcompat)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Firebase BOM
    val firebaseBom = platform(libs.firebase.bom)
    implementation(firebaseBom)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.config)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    add("stagingImplementation", libs.firebase.appcheck.debug)

    // reCAPTCHA Enterprise SDK — required for Firebase phone-auth app verification
    // when reCAPTCHA SMS defense (phoneEnforcementState AUDIT/ENFORCE) is enabled.
    implementation(libs.recaptcha)

    // Google Auth
    implementation(libs.play.services.auth)
    implementation("com.google.android.play:age-signals:0.0.6")
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)

    // Image Loading
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.coil.gif)

    // Media
    implementation("io.livekit:livekit-android:2.30.0")
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)

    // Networking (TMDB)
    implementation(libs.ktor.client.android)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)

    // Serialization
    implementation(libs.kotlinx.serialization.json)

    // TIDAL user OAuth (client-side playlist creation on the user's own account)
    implementation(libs.tidal.auth)

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation(libs.ktor.client.mock)
    testImplementation("org.robolectric:robolectric:4.16.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
    // Compose UI tests run as Robolectric local unit tests (see CorusBottomBarLayoutTest).
    testImplementation(platform(libs.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Utilities
    implementation(libs.accompanist.permissions)
    implementation(libs.exifinterface)
    implementation(libs.shimmer)
    implementation(libs.play.review)

    // Spotify App Remote (full-playback experiment)
    implementation(files("libs/spotify-app-remote-release-0.8.0.aar"))
    implementation("com.spotify.android:auth:1.2.5")
    implementation("androidx.browser:browser:1.8.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Subscriptions
    implementation(libs.revenuecat)
    implementation(libs.revenuecat.ui)

    // CameraX (in-app selfie camera, since Samsung One UI ignores front-camera intent extras)
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
}

// A release without attribution configuration must not silently ship a disabled SDK.
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst { check(appsFlyerDevKey.isNotBlank()) { "Set CORUS_APPSFLYER_DEV_KEY or appsflyer.dev.key before building a release" } }
}
