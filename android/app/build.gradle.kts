import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Deterministic SemVer -> Android versionName & collision-free pre-release versionCode.
 * Format: MAJOR.MINOR.PATCH[-alpha.N|-beta.N|-rc.N]
 *   baseCode = MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100 + stageCode
 *   stageCode: alpha.N -> 10+N, beta.N -> 20+N, rc.N -> 30+N, stable -> 99
 *   ABI offset: universal = baseCode * 10, arm64-v8a = baseCode * 10 + 1
 */
fun resolveNytheVersionName(): String {
    val prop = providers.gradleProperty("nytheVersion").orNull?.trim().orEmpty()
    if (prop.isNotEmpty()) return prop.removePrefix("v")
    val cargoToml = rootProject.file("../rust/Cargo.toml")
    if (cargoToml.exists()) {
        val match = Regex("""(?m)^version\s*=\s*"([^"]+)"""").find(cargoToml.readText())
        if (match != null) return match.groupValues[1]
    }
    return "0.1.0"
}

fun computeBaseVersionCode(versionName: String): Int {
    val match = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta|rc)\.(\d+))?$""")
        .matchEntire(versionName)
        ?: return 10099
    val major = match.groupValues[1].toInt()
    val minor = match.groupValues[2].toInt()
    val patch = match.groupValues[3].toInt()
    val stage = match.groupValues[4]
    val stageNum = match.groupValues[5].toIntOrNull() ?: 0
    val stageCode = when (stage) {
        "alpha" -> 10 + stageNum
        "beta" -> 20 + stageNum
        "rc" -> 30 + stageNum
        else -> 99
    }
    return major * 1_000_000 + minor * 10_000 + patch * 100 + stageCode
}

val resolvedVersionName = resolveNytheVersionName()
val resolvedBaseCode = computeBaseVersionCode(resolvedVersionName)

android {
    namespace = "dev.nythe.app"
    buildToolsVersion = "37.0.0"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "dev.nythe.app"
        minSdk = 26
        targetSdk = 36
        versionCode = resolvedBaseCode * 10
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            buildConfigField("Boolean", "SELF_UPDATER_ENABLED", "true")
            buildConfigField(
                "String",
                "UPDATE_MANIFEST_URL",
                "\"https://github.com/nytharrea/Nythe/releases/latest/download/update.json\"",
            )
        }
        create("fdroid") {
            dimension = "distribution"
            buildConfigField("Boolean", "SELF_UPDATER_ENABLED", "false")
            buildConfigField("String", "UPDATE_MANIFEST_URL", "\"\"")
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a")
            isUniversalApk = true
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
            // Unsigned here: release.yml runs zipalign -P 16 -> apksigner (v2+v3 EC secp521r1)
            signingConfig = null
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    androidResources {
        localeFilters += "en"
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/*.version",
                "/META-INF/com/android/build/gradle/**",
                "kotlin-tooling-metadata.json",
                "DebugProbesKt.bin",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_stability.conf"))
    includeSourceInformation.set(false)
}

androidComponents {
    onVariants { variant ->
        val overrideCode = providers.gradleProperty("nytheVersionCode").orNull?.trim()?.toIntOrNull()
        variant.outputs.forEach { output ->
            val abiFilter = output.filters
                .find { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }
                ?.identifier
            val abiOffset = if (abiFilter == "arm64-v8a") 1 else 0
            output.versionCode.set(overrideCode ?: (resolvedBaseCode * 10 + abiOffset))
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        allWarningsAsErrors.set(true)
    }
}

tasks.withType<org.gradle.api.tasks.bundling.AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.graphics.shapes)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
