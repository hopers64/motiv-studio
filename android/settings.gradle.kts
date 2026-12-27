pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Tesseract4Android (Apache-2.0) is published on JitPack; used only for the OCR wrapper.
        maven(url = "https://jitpack.io")
    }
}

rootProject.name = "Motiv"
include(":app")
