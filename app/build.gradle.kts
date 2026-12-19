plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.hasan.translator"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hasan.translator"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    // ترجمة ثنائية الاتجاه بدون إنترنت (AR <-> EN)
    implementation("com.google.mlkit:translate:17.0.3")

    // محرك OCR عربي + إنجليزي بدون إنترنت
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.7.0")
}
