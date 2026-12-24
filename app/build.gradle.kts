import org.gradle.api.GradleException

plugins {
    id("com.android.application") version "8.9.0"
    id("org.jetbrains.kotlin.android") version "2.1.0"
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ru.gigaassist"
    compileSdk = 34

    defaultConfig {
        applicationId = "ru.gigaassist"
        minSdk = 24
        targetSdk = 34
        versionCode = 10
        versionName = "1.1.10"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            // Подпись ТОЛЬКО из переменных окружения процесса сборки. Ключ и пароли не хранятся
            // в репозитории/gradle.properties (в git только *.jks/*.keystore/*.env в .gitignore).
            // Ключ живёт ВНЕ репо: D:\Projects\Keys\gigaassist-release.jks.
            // Поля пустые, пока env не задан — configure-фаза не падает (assembleDebug работает).
            val ksPath = System.getenv("RELEASE_KEYSTORE_PATH") ?: ""
            val ksPass = System.getenv("RELEASE_KEYSTORE_PASSWORD") ?: ""
            val ka = System.getenv("RELEASE_KEY_ALIAS") ?: ""
            val kp = System.getenv("RELEASE_KEY_PASSWORD") ?: ""
            if (ksPath.isNotBlank()) storeFile = file(ksPath)
            if (ksPass.isNotBlank()) storePassword = ksPass
            if (ka.isNotBlank()) keyAlias = ka
            if (kp.isNotBlank()) keyPassword = kp
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Core AndroidX
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.2")

    // Jetpack Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.runtime:runtime-livedata")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.8.3")

    // Theme
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.appcompat:appcompat:1.7.0")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.11.0")
    implementation("com.squareup.moshi:moshi-kotlin:1.15.1")

    // Data
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Release-подпись ТОЛЬКО из env процесса сборки. Без env assembleRelease падает (лениво,
// после AGP-evaluation, когда задача уже существует; assembleDebug не затрагивается).
afterEvaluate {
    tasks.named("assembleRelease") {
        doFirst {
            val missing = listOf(
                "RELEASE_KEYSTORE_PATH" to System.getenv("RELEASE_KEYSTORE_PATH"),
                "RELEASE_KEYSTORE_PASSWORD" to System.getenv("RELEASE_KEYSTORE_PASSWORD"),
                "RELEASE_KEY_ALIAS" to System.getenv("RELEASE_KEY_ALIAS"),
                "RELEASE_KEY_PASSWORD" to System.getenv("RELEASE_KEY_PASSWORD")
            ).filter { it.second.isNullOrBlank() }.map { it.first }
            if (missing.isNotEmpty()) {
                throw GradleException(
                    "Release signing keys not set in environment: ${missing.joinToString(", ")}. " +
                        "Set them in the build process (keystore must live OUTSIDE the repo, e.g. D:\\Projects\\Keys). " +
                        "Values are never written to gradle.properties or git."
                )
            }
        }
    }
}