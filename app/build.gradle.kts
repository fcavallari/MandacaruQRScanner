plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/**
 * A setting for the Mandacaru check, from a Gradle property (-P or gradle.properties) or else an
 * environment variable. Blank counts as unset, because CI passes an unset repository variable as "".
 */
fun mandacaruSetting(property: String, variable: String): String =
    providers.gradleProperty(property).orNull?.takeUnless { it.isBlank() }
        ?: providers.environmentVariable(variable).orNull?.takeUnless { it.isBlank() }
        ?: ""

/** A Java string literal for a BuildConfig field. */
fun javaString(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.mandacaru.qrscanner"
    // Compose 1.13 requires compiling against API 37.1.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.mandacaru.qrscanner"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "0.4.0"

        // The Mandacaru check. Without the web client ID it stays off: no button, no account screen.
        // The values change per Google Cloud project, so they never live in the repository.
        buildConfigField(
            "String",
            "MANDACARU_GATE_URL",
            javaString(
                mandacaruSetting("mandacaruGateUrl", "MANDACARU_GATE_URL")
                    .ifEmpty { "https://mandacaru.wafflemakers.xyz" },
            ),
        )
        val localOnly = providers.gradleProperty("mandacaruLocalOnly").orNull == "true"
        val privacyPolicyUrl = providers.gradleProperty("mandacaruPrivacyPolicyUrl").orNull.orEmpty()
        buildConfigField("String", "PLAY_PRIVACY_POLICY_URL", javaString(if (localOnly) privacyPolicyUrl else ""))
        buildConfigField(
            "String",
            "MANDACARU_WEB_CLIENT_ID",
            javaString(if (localOnly) "" else mandacaruSetting("mandacaruWebClientId", "MANDACARU_WEB_CLIENT_ID")),
        )
        // Kept as text so an unset value builds; the app reads it as a number or as absent.
        buildConfigField(
            "String",
            "MANDACARU_CLOUD_PROJECT_NUMBER",
            javaString(mandacaruSetting("mandacaruCloudProjectNumber", "MANDACARU_CLOUD_PROJECT_NUMBER")),
        )
    }

    // The release key never lives in the repository. CI writes it to a file from a secret
    // and passes its path and password through these variables. Without them,
    // assembleRelease still builds, but the APK comes out unsigned.
    val releaseKeystore = System.getenv("RELEASE_KEYSTORE")
    signingConfigs {
        create("release") {
            if (releaseKeystore != null) {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                // PKCS12 keystores, keytool's default, use one password for the store and the key.
                keyPassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            if (releaseKeystore != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.play.services.code.scanner)
    implementation(libs.play.services.base)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.integrity)
    // :core keeps coroutines to itself, and the coordinator's API speaks in them.
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
}
