plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.grocks.ads.example"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.grocks.ads.example"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
}

val sickAdsSdkVersion = findProperty("sickAds.sdkVersion")?.toString() ?: "0.1.0"
val sickAdsMavenGroup = findProperty("sickAds.mavenGroup")?.toString() ?: "io.github.sickads"
val sickAdsMavenArtifact = findProperty("sickAds.mavenArtifact")?.toString() ?: "sickads-android"
val useLocalSdk = rootProject.projectDir
    .resolve("sickads/src/main/java/com/sickads/ads/SickAds.kt")
    .exists()

dependencies {
    if (useLocalSdk) {
        implementation(project(":sickads"))
    } else {
        implementation("$sickAdsMavenGroup:$sickAdsMavenArtifact:$sickAdsSdkVersion")
    }
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
}
