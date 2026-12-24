import org.gradle.api.GradleException
import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
    id("com.google.devtools.ksp")
}

val keystoreProperties = Properties().apply {
    val file = rootProject.file("key.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasReleaseKey = keystoreProperties.getProperty("storeFile") != null
val allowDebugSignedRelease = (project.findProperty("allowDebugSignedRelease") as? String) == "true"
val isReleaseTask = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }

if (!hasReleaseKey && isReleaseTask && !allowDebugSignedRelease) {
    throw GradleException(
        "Release build requested but key.properties is missing. " +
            "A debug-signed release APK cannot be updated later (INSTALL_FAILED_UPDATE_INCOMPATIBLE). " +
            "Create logscoped-release.jks and key.properties (see RELEASE.md), or pass " +
            "-PallowDebugSignedRelease=true for CI and verification builds only."
    )
}

android {
    namespace = "andromedvn.logscoped"
    compileSdk = 36
    defaultConfig {
        applicationId = "andromedvn.logscoped"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName(if (hasReleaseKey) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Held to the AGP-8.13-compatible line; newer Compose requires AGP 9.
    //noinspection GradleDependency
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Held to the AGP-8.13-compatible AndroidX line.
    //noinspection GradleDependency
    implementation("androidx.activity:activity-compose:1.12.1")
        // Room 2.7.x is the verified AGP-8.13-compatible line.
    //noinspection GradleDependency
    implementation("androidx.room:room-runtime:2.7.2")
        // Room 2.7.x is the verified AGP-8.13-compatible line.
    //noinspection GradleDependency
    implementation("androidx.room:room-ktx:2.7.2")
        // Room 2.7.x is the verified AGP-8.13-compatible line.
    //noinspection GradleDependency
    ksp("androidx.room:room-compiler:2.7.2")
    // WorkManager 2.10.x is the verified AGP-8.13-compatible line.
    //noinspection GradleDependency
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    testImplementation(kotlin("test"))
    // JUnit 5 is the verified Kotlin-test integration for this slice.
    //noinspection NewerVersionAvailable
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging { events("passed", "skipped", "failed") }
}
