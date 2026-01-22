plugins {
    id("com.android.application")
    id("kotlin-android")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    // This is the namespace required for modern Android builds (AGP 8.0+)
    namespace = "com.example.hour_alert"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        // Required for flutter_local_notifications to use Java 8+ features
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_11.toString()
    }

    defaultConfig {
        applicationId = "com.example.hour_alert"
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
        
        // MultiDex is often required when using many plugins + desugaring
        multiDexEnabled = true
    }

    buildTypes {
        release {
            // Signing with debug keys for now (replace for production)
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

flutter {
    source = "../.."
}

dependencies {
    // Updated to 2.1.4 as required by the notification plugin
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    
    // Optional: Add window manager if you experience layout-related crashes on modern Android
    implementation("androidx.window:window:1.0.0")
    implementation("androidx.window:window-java:1.0.0")
}