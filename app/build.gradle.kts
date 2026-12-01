import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Optionele KNMI-key voor ontwikkeling, uit local.properties (staat niet in git).
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val knmiDevKey: String = localProps.getProperty("knmi.apiKey", "")

// Vaste codes per processortype; niet wijzigen na de eerste release.
val abiCodes = mapOf("armeabi-v7a" to 1, "x86" to 2, "arm64-v8a" to 3, "x86_64" to 4)

// Bouw alleen voor één processortype met -PtargetAbi=arm64-v8a (gebruikt door F-Droid).
val targetAbi: String? = providers.gradleProperty("targetAbi").orNull?.also {
    require(it in abiCodes) { "Onbekende targetAbi '$it', kies uit ${abiCodes.keys}" }
}

// Release-signing alleen als keystore.properties bestaat (staat niet in git).
// Velden: storeFile, storePassword, keyAlias, keyPassword. F-Droid tekent zelf en heeft dit niet nodig.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "io.github.wouter075.zwerk"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.wouter075.zwerk"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (!keystoreProps.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "KNMI_DEV_KEY", "\"$knmiDevKey\"")
        }
        release {
            // Release-builds bevatten nooit een key.
            buildConfigField("String", "KNMI_DEV_KEY", "\"\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // F-Droid: geen dependency-metadata-blob in de APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/**", "**/*.so", "**/*.dylib", "**/*.dll")
        }
    }

    // Eén APK per processortype (MapLibre bevat native code), plus een universele APK.
    // Met -PtargetAbi alleen de APK voor dat type.
    splits {
        abi {
            isEnable = true
            reset()
            if (targetAbi != null) include(targetAbi) else include(*abiCodes.keys.toTypedArray())
            isUniversalApk = targetAbi == null
        }
    }
}

// versionCode per APK: versionCode * 10 + ABI-code (universeel = 0).
// Zo krijgt een toestel altijd de APK die bij zijn processor past, ook na een universele installatie.
// Dit schema is ook wat F-Droid gebruikt via VercodeOperation.
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val abi = output.filters
                .find { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }
                ?.identifier
            val base = output.versionCode.orNull ?: 1
            output.versionCode.set(base * 10 + (abiCodes[abi] ?: 0))
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.maplibre)
    implementation(libs.jhdf)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.androidx.work.runtime)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
