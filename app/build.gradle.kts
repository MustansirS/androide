plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The first line of the notes shown after an update is the version, for example "# 1.2.3".
val version = providers.fileContents(rootProject.layout.projectDirectory.file("core/src/main/resources/content/whats_new.md")).asText.get().lineSequence().first().removePrefix("# ").trim()

android {
    namespace = "com.frenchgate.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "com.frenchgate.app"
        minSdk = 29
        targetSdk = 37
        // 1.2.3 becomes 10203. Android only installs an update whose number is not lower.
        versionCode = version.split('.').fold(0) { code, part -> code * 100 + part.toInt() }
        versionName = version
        // The speech library is large, and these two cover all phones.
        ndk.abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        // GitHub's emulators are not phones, so their test build needs one more: -Px86
        if (providers.gradleProperty("x86").isPresent) ndk.abiFilters += "x86_64"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        // Signed with this Mac's own debug key, which is enough for an app that is never published.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures.compose = true
    packaging.jniLibs.useLegacyPackaging = true
    dependenciesInfo.includeInApk = false
}

dependencies {
    implementation(project(":core"))
    val compose = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(compose)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    // Understands speech without internet. Its French model is in src/main/assets.
    implementation("com.alphacephei:vosk-android:0.3.75")
    androidTestImplementation(compose)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.1")
}
