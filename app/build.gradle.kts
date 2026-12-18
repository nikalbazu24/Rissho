plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Número de la compilación en GitHub Actions: es el número de la versión (1.0.N).
val numero = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
// Repositorio desde donde se buscan actualizaciones (GitHub Actions lo entrega solo; así un cambio de nombre no rompe nada).
val repositorio = System.getenv("GITHUB_REPOSITORY")?.trim().orEmpty().ifEmpty { "nikalbazu24/Rissho" }
// Receptor de reportes de fallas de Nicolás (Apps Script en su Drive, el mismo de Origami).
val reportesUrl = "https://script.google.com/macros/s/AKfycbwGhiuCtOLOTclmEU8f3hukrAMOtHAFw4Y2MJnOdu5bKXPfEGegImctiuI-qpPhCCE/exec"

android {
    namespace = "cl.nikalbazu.rissho"
    compileSdk = 35

    defaultConfig {
        applicationId = "cl.nikalbazu.rissho"
        minSdk = 29
        targetSdk = 35
        versionCode = numero
        versionName = "1.0.$numero"
        buildConfigField("String", "REPO", "\"$repositorio\"")
        buildConfigField("String", "REPORTES_URL", "\"$reportesUrl\"")
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    signingConfigs {
        // Firma propia y fija: cada versión se instala encima de la anterior sin perder nada.
        create("rissho") {
            storeFile = rootProject.file("firma/rissho.jks")
            storePassword = "rissho-publica"
            keyAlias = "rissho"
            keyPassword = "rissho-publica"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("rissho")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("rissho")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }

    // Fotos automáticas de las pantallas (Robolectric + Roborazzi), para revisar el diseño sin tener la consola.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                it.systemProperty("robolectric.dependency.repo.id", "google-mirror")
                it.maxHeapSize = "3g"
                it.testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                it.testLogging.events("passed", "failed")
            }
        }
    }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.profileinstaller:profileinstaller:1.3.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.26.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
