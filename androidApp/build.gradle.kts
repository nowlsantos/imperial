import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

val localPropsFile = rootProject.layout.projectDirectory.file("local.properties")
val localPropsTextProvider = providers.fileContents(localPropsFile).asText
val localProperties: Properties by lazy {
    Properties().apply {
        localPropsTextProvider.orNull?.let { text ->
            load(text.reader())
        }
    }
}

fun localConfigProperty(name: String): String? =
    localProperties.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }
        ?: providers.gradleProperty(name).orNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: providers.environmentVariable(name).orNull?.trim()?.takeIf { it.isNotEmpty() }

fun escapeBuildConfigString(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

fun sha256Hex(value: String): String {
    if (value.isEmpty()) return ""
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

val distPasscodeHash = sha256Hex(localConfigProperty("DIST_PASSCODE").orEmpty())
val distExpirationDate = localConfigProperty("DIST_EXPIRATION_DATE").orEmpty()
val distExpirationEpochMs = distExpirationDate.takeIf { it.isNotEmpty() }?.let { dateStr ->
    LocalDate.parse(dateStr)
        .atTime(23, 59, 59)
        .toInstant(ZoneOffset.UTC)
        .toEpochMilli()
} ?: 0L

android {
    namespace = "com.nowlsantos.imperial"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.nowlsantos.imperial"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = localConfigProperty("APP_VERSION_CODE")?.toIntOrNull()
            ?: libs.versions.app.versionCode.get().toInt()
        versionName = localConfigProperty("APP_VERSION_NAME")
            ?: libs.versions.app.versionName.get()
    }

    val releaseStoreFilePath = localConfigProperty("RELEASE_STORE_FILE")
    val releaseStorePassword = localConfigProperty("RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = localConfigProperty("RELEASE_KEY_ALIAS")
    val releaseKeyPassword = localConfigProperty("RELEASE_KEY_PASSWORD")
    val releaseSigningConfig = if (
        releaseStoreFilePath != null &&
        releaseStorePassword != null &&
        releaseKeyAlias != null &&
        releaseKeyPassword != null
    ) {
        signingConfigs.create("release") {
            storeFile = rootProject.file(releaseStoreFilePath)
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    } else {
        null
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        getByName("debug") {
            buildConfigField("String", "DIST_PASSCODE_HASH", "\"\"")
            buildConfigField("long", "DIST_EXPIRATION_EPOCH_MS", "0L")
            buildConfigField("String", "DIST_EXPIRATION_LABEL", "\"\"")
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("String", "DIST_PASSCODE_HASH", "\"$distPasscodeHash\"")
            buildConfigField("long", "DIST_EXPIRATION_EPOCH_MS", "${distExpirationEpochMs}L")
            buildConfigField("String", "DIST_EXPIRATION_LABEL", "\"${escapeBuildConfigString(distExpirationDate)}\"")
            if (releaseSigningConfig != null) {
                signingConfig = releaseSigningConfig
            } else {
                logger.lifecycle("androidApp:release signingConfig not set; configure RELEASE_STORE_FILE/PASSWORD/ALIAS in local.properties for signed distribution.")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.koin.android)
    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}
