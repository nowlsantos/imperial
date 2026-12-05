import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

abstract class GenerateAppConfigTask : DefaultTask() {
    @get:Input
    abstract val geminiApiKey: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val packageDir = outputDir.get().asFile.resolve("com/nowlsantos/imperial")
        packageDir.mkdirs()
        val escapedKey = geminiApiKey.get()
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("$", "\\$")
        packageDir.resolve("AppConfig.kt").writeText(
            """
            package com.nowlsantos.imperial

            object AppConfig {
                val GEMINI_API_KEY: String = "$escapedKey"
            }
            """.trimIndent() + "\n"
        )
    }
}

val localPropsFile = rootProject.layout.projectDirectory.file("local.properties")
val geminiApiKeyProvider = providers.fileContents(localPropsFile).asText
    .map { text ->
        Properties().apply { load(text.reader()) }
            .getProperty("GEMINI_API_KEY", "")
            .trim()
    }
    .orElse(providers.gradleProperty("GEMINI_API_KEY"))
    .orElse(providers.environmentVariable("GEMINI_API_KEY"))
    .orElse("")

val generateAppConfig = tasks.register<GenerateAppConfigTask>("generateAppConfig") {
    geminiApiKey.set(geminiApiKeyProvider)
    outputDir.set(layout.buildDirectory.dir("generated/source/appConfig/commonMain/kotlin"))
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
        namespace = "com.nowlsantos.imperial.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.koin.android)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain {
            kotlin.srcDir(generateAppConfig.flatMap { it.outputDir })
            dependencies {
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
                implementation(libs.compose.material.icons.core)
                implementation(libs.compose.material.icons.extended)
                implementation(libs.compose.ui)
                implementation(libs.compose.components.resources)
                implementation(libs.compose.uiToolingPreview)
                implementation(libs.androidx.lifecycle.viewmodelCompose)
                implementation(libs.androidx.lifecycle.runtimeCompose)
                implementation(libs.koin.core)
                implementation(libs.koin.compose)
                implementation(libs.koin.compose.viewmodel)
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.websockets)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.kotlinx.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.mockk)
        }
    }
}

compose.resources {
    packageOfResClass = "com.nowlsantos.imperial.resources"
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}
