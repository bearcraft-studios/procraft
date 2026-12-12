import java.util.Properties
import procraft.build.AppVersion

plugins {
    alias(libs.plugins.android.application)
    id("procraft.pocket.build")
    alias(libs.plugins.kotlin.compose)
}

// ProCraft Pocket, the phone app: a thin app hosting the phone interface (../ui) on the core
// (../core). Its own app ID, version (../version.properties) and releases.
// Pocket's version: ../version.properties, or -Ppocket.version / -Ppocket.versionCode
val pocketVersions = Properties().apply { file("../version.properties").reader().use { load(it) } }
fun pocketProperty(name: String): String? = providers.gradleProperty(name).orNull ?: pocketVersions.getProperty(name)
val rustAbis: List<String> =
    providers.gradleProperty("procraft.abis").getOrElse("arm64-v8a,x86_64").split(',').map { it.trim() }.filter { it.isNotEmpty() }
val appVersion: String = requireNotNull(pocketProperty("pocket.version"))
val appVersionCode: Int = AppVersion.code(appVersion, "pocket.version", pocketProperty("pocket.versionCode"), "pocket.versionCode", rustAbis)

// The release key, the tablet app's, when the build is given one (the release workflow passes it
// from the repository's secrets). Without one a release build is signed with the debug key: it
// installs, but it can't update a published release; or, with -Pprocraft.unsigned=true, not signed
// at all.
val releaseKeystore: String? = providers.environmentVariable("PROCRAFT_KEYSTORE").orNull
val unsignedRelease: Boolean = providers.gradleProperty("procraft.unsigned").orNull == "true"

android {
    namespace = "io.github.artcraftandroid.procraftpocket.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.artcraftandroid.procraftpocket"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
        ndk { abiFilters.addAll(rustAbis) }
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("PROCRAFT_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("PROCRAFT_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("PROCRAFT_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (unsignedRelease) null else signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            vcsInfo { include = false }
        }
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

tasks.configureEach {
    if (name.contains("ArtProfile")) enabled = false
}

dependencies {
    implementation(project(":pocket-ui"))
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
}
