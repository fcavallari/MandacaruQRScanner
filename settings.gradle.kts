import java.util.Properties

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
    }
}

rootProject.name = "MandacaruQRScanner"

include(":core")

// The Android app needs the Android SDK. Without it, only the pure-Kotlin core is built,
// so the safety rules can be tested on a machine that has just a JDK.
val localProperties = file("local.properties")
val sdkInLocalProperties = localProperties.exists() &&
    Properties().apply { localProperties.inputStream().use { load(it) } }.getProperty("sdk.dir") != null
if (sdkInLocalProperties || System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null) {
    include(":app")
}
