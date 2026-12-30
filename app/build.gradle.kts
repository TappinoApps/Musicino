import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ch.musicino.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "ch.musicino.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    // A debug key kept in the repository, so that APKs built on any machine or in CI
    // carry the same signature and can be installed over each other.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }

        // The upload key for Google Play. It is never committed: its location and passwords
        // come from keystore.properties in the project root (see keystore.properties.example)
        // or from the MUSICINO_UPLOAD_* environment variables (for CI).
        val keystoreProps = Properties().apply {
            val f = rootProject.file("keystore.properties")
            if (f.exists()) f.inputStream().use { load(it) }
        }
        fun setting(key: String, env: String): String? =
            keystoreProps.getProperty(key) ?: System.getenv(env)
        val uploadStore = setting("storeFile", "MUSICINO_UPLOAD_STORE_FILE")
        if (uploadStore != null) {
            create("upload") {
                storeFile = rootProject.file(uploadStore)
                storePassword = setting("storePassword", "MUSICINO_UPLOAD_STORE_PASSWORD")
                keyAlias = setting("keyAlias", "MUSICINO_UPLOAD_KEY_ALIAS")
                keyPassword = setting("keyPassword", "MUSICINO_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// The tests run on the plain JVM; "-Pwav=folder" lets them write a scale of every instrument there.
android.testOptions.unitTests.all {
    it.maxHeapSize = "1g"
    it.systemProperty("musicino.wav", (project.findProperty("wav") ?: "").toString())
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
