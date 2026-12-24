pluginManagement {
    repositories {
        // На CI репозиторий Maven Central периодически отдаёт 429 Too Many Requests.
        // Зеркало Google подключается только в CI и ставится перед mavenCentral.
        if (System.getenv("CI") == "true") {
            maven("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
        // Плагин компилятора Compose обязателен для Kotlin 2.0+
            id("org.jetbrains.kotlin.plugin.compose") version "2.1.0" apply false
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (System.getenv("CI") == "true") {
            maven("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "GigaAssist"
include(":app")
