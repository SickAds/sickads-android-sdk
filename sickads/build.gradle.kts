plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.parcelize")
    id("com.vanniktech.maven.publish")
    signing
}

signing {
    val keyRing = findProperty("signing.secretKeyRingFile")?.toString()?.trim().orEmpty().isNotEmpty()
    val inMemory = findProperty("signingInMemoryKey")?.toString()?.trim().orEmpty().isNotEmpty()
    if (!keyRing && !inMemory) {
        useGpgCmd()
    }
}

val mavenGroup = findProperty("sickAds.mavenGroup")?.toString() ?: "io.github.sickads"
val mavenArtifact = findProperty("sickAds.mavenArtifact")?.toString() ?: "sickads-android"
val sdkVersion = findProperty("sickAds.sdkVersion")?.toString() ?: "0.1.0"

android {
    namespace = "com.sickads.ads"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.startup:startup-runtime:1.2.0")
}

mavenPublishing {
    coordinates(mavenGroup, mavenArtifact, sdkVersion)
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()
    pom {
        name.set("SickAds Android SDK")
        description.set("SickAds Android SDK — WebView mediation UI with frequency-cap and track API.")
        inceptionYear.set("2026")
        url.set("https://github.com/SickAds/sickads-android-sdk")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("SickAds")
                name.set("SickAds")
                url.set("https://github.com/SickAds/")
            }
        }
        scm {
            url.set("https://github.com/SickAds/sickads-android-sdk")
            connection.set("scm:git:git://github.com/SickAds/sickads-android-sdk.git")
            developerConnection.set("scm:git:ssh://git@github.com/SickAds/sickads-android-sdk.git")
        }
    }
}
