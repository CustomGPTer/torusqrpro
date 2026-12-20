// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
import java.security.KeyStore
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "uk.jj.torusqrpro"
    compileSdk = 35
    defaultConfig {
        applicationId = "uk.jj.torusqrpro"
        minSdk = 30
        targetSdk = 35
        versionCode = 7
        versionName = "1.0.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        create("release") {
            val keyFile = rootProject.file("torusqrpro-release.jks")
            if (keyFile.exists()) {
                storeFile = keyFile
                storePassword = providers.environmentVariable("TORUS_STORE_PASSWORD").orNull
                keyAlias = "torusqrpro"
                keyPassword = providers.environmentVariable("TORUS_KEY_PASSWORD").orNull
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (rootProject.file("torusqrpro-release.jks").exists()) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE.md", "META-INF/LICENSE-notice.md", "META-INF/NOTICE.md") }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.compose.ui:ui:1.7.6")
    implementation("androidx.compose.ui:ui-tooling-preview:1.7.6")
    implementation("androidx.compose.foundation:foundation:1.7.6")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-core:1.7.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.camera:camera-core:1.4.1")
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("io.github.zxing-cpp:android:2.3.0")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.7.6")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.7.6")
}

val verifyReleaseCredentials by tasks.registering {
    doLast {
        // Without the private key this builds an unsigned APK, for checking a release against the source.
        if (!rootProject.file("torusqrpro-release.jks").isFile) return@doLast
        require(!providers.environmentVariable("TORUS_STORE_PASSWORD").orNull.isNullOrBlank() && !providers.environmentVariable("TORUS_KEY_PASSWORD").orNull.isNullOrBlank()) { "Original release key passwords required" }
        val key=KeyStore.getInstance(rootProject.file("torusqrpro-release.jks"),providers.environmentVariable("TORUS_STORE_PASSWORD").get().toCharArray())
        val cert=key.getCertificate("torusqrpro") ?: error("Original signing alias missing")
        val digest=MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(""){"%02x".format(it.toInt() and 255)}
        require(digest=="2f23da7f5dafde5c04fc7e442f04824a3f2f8ce919b6e6cb7aa57f529fb46f56") { "Signing certificate differs from the original release" }
        require(android.defaultConfig.applicationId=="uk.jj.torusqrpro" && (android.defaultConfig.versionCode?:0)>=4){"Package/version guard failed"}
        val manifest=rootProject.file("app/src/main/AndroidManifest.xml").readText()
        require(Regex("<intent-filter>\\s*<action android:name=\"uk.jj.torusapps.TORUS_APP\"\\s*/>\\s*</intent-filter>").containsMatchIn(manifest)&&!manifest.contains("android.permission.INTERNET")){"Privacy or Torus registration guard failed"}
    }
}
tasks.matching { it.name == "packageRelease" || it.name == "assembleRelease" }.configureEach { dependsOn(verifyReleaseCredentials) }

tasks.register("releaseLibraries") {
    description = "Print resolved release runtime modules for licence review."
    doLast {
        configurations.getByName("releaseRuntimeClasspath").resolvedConfiguration.resolvedArtifacts
            .map { it.moduleVersion.id.toString() }.distinct().sorted().forEach { println("LIBRARY $it") }
    }
}
