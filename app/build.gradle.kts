import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Release signing material lives OUTSIDE the repository (default ~/.rowsaathi/keystore.properties).
val signingProps = Properties().apply {
    val f = file(System.getenv("ROWSAATHI_SIGNING") ?: "${System.getProperty("user.home")}/.rowsaathi/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "org.rowsaathi"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.rowsaathi"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingProps.getProperty("storeFile") != null) create("release") {
            storeFile = file(signingProps.getProperty("storeFile"))
            storePassword = signingProps.getProperty("storePassword")
            keyAlias = signingProps.getProperty("keyAlias")
            keyPassword = signingProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // Phones only: drop x86 ML Kit native libraries from the release APK.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        viewBinding = true
    }
    testOptions {
        // The language tests read the shipped strings files directly, so a change there must re-run them.
        unitTests.all { it.inputs.dir("src/main/res").withPropertyName("resForI18nTests").withPathSensitivity(PathSensitivity.RELATIVE) }
    }
    // Synthetic board fixtures are test-only: they live in androidTest assets and never ship in the APK.
    sourceSets["androidTest"].assets.directories.add("../fixtures/boards")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    // Bundled (not Play-Services download) Latin model: works on first launch with no network.
    implementation(libs.mlkit.text.recognition)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
