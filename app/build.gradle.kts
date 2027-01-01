import java.security.MessageDigest

// Local, opt-in verification only. The artifact is never committed.
val enableLibXrayArtifact = providers.gradleProperty("m3vpn.enableLibXrayArtifact")
    .map { it.toBooleanStrict() }.orElse(false)
val enablePattngXrayArtifact = providers.gradleProperty("m3vpn.enablePattngXrayArtifact")
    .map { it.toBooleanStrict() }.orElse(false)
val libXrayAar = layout.projectDirectory.file("libs/libxray.aar")
val pattngXrayAar = layout.projectDirectory.file("libs/pattng-libv2ray.aar")
val pattngXraySha256 = "3d944eea7476a6fbeeae9b4343703d6f682f2759b46f011f41ec0d15bf3d1aed"
require(!(enableLibXrayArtifact.get() && enablePattngXrayArtifact.get())) {
    "Enable only one Xray engine AAR at a time; the bindings contain overlapping Java classes"
}
if (enablePattngXrayArtifact.get()) {
    val artifact = pattngXrayAar.asFile
    require(artifact.isFile) {
        "Missing app/libs/pattng-libv2ray.aar; download the API26 ARM artifact from the PattNG engine PoC workflow"
    }
    val digest = MessageDigest.getInstance("SHA-256")
    artifact.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    require(digest.digest().joinToString("") { "%02x".format(it) } == pattngXraySha256) {
        "PattNG libv2ray AAR checksum mismatch; refusing to package"
    }
}
val libXraySha256 = "b398aafbd8949a1596fee9dd48fbea205e4d832b56e83a3eeea5c099a9b82470"
if (enableLibXrayArtifact.get()) {
    val artifact = libXrayAar.asFile
    require(artifact.isFile) { "Missing app/libs/libxray.aar; see docs/13-implementation-roadmap.md" }
    val digest = MessageDigest.getInstance("SHA-256")
    artifact.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    require(digest.digest().joinToString("") { "%02x".format(it) } == libXraySha256) {
        "libXray AAR checksum mismatch; refusing to package"
    }
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}
android {
    namespace = "com.m3vpn.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.m3vpn.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        // Ship only Android ARM ABIs; libXray's x86 variants are unnecessary on phones.
        ndk { abiFilters += setOf("arm64-v8a", "armeabi-v7a") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "LIBXRAY_ARTIFACT_ENABLED", enableLibXrayArtifact.get().toString())
        buildConfigField("boolean", "PATTNG_ENGINE_ENABLED", enablePattngXrayArtifact.get().toString())
    }
    buildTypes {
        getByName("debug") {
            if (enablePattngXrayArtifact.get()) {
                // Keep the experimental engine installable beside the stable M3vpn app.
                applicationIdSuffix = ".pattng"
                versionNameSuffix = "-pattng"
                resValue("string", "app_name", "M3vpn New Engine")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions { unitTests.isIncludeAndroidResources = true }
}
kotlin { jvmToolchain(17) }
dependencies {
    if (enableLibXrayArtifact.get()) debugImplementation(files(libXrayAar))
    if (enablePattngXrayArtifact.get()) debugImplementation(files(pattngXrayAar))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
