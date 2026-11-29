plugins {
    id("com.android.application")
}

android {
    namespace = "app.blueprint.notes"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.blueprint.notes"
        minSdk = 26
        targetSdk = 34
        // Each GitHub build gets a higher number so Android accepts it as an update.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        versionCode = 100 + run
        versionName = "1.0.$run"
    }

    // A permanent key (from the DAYFLOW_KEYSTORE GitHub secret) lets new builds
    // install over the old app. Without it, builds fall back to a random debug key.
    val keyFile = System.getenv("DAYFLOW_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (keyFile != null) {
            create("stable") {
                storeFile = keyFile
                storeType = "PKCS12"
                storePassword = System.getenv("DAYFLOW_KEY_PASSWORD") ?: "dayflow-key"
                keyAlias = "dayflow"
                keyPassword = System.getenv("DAYFLOW_KEY_PASSWORD") ?: "dayflow-key"
            }
        }
    }

    buildTypes {
        debug {
            if (keyFile != null) signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
