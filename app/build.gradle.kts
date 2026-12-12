import com.android.build.api.artifact.SingleArtifact
import java.util.Properties

// Signing mirrors LIFT Android's: the keystore path and passwords live in a
// git-ignored keystore.properties at the repo root, never in the build script.
// When that file is absent — a fresh clone, or a build server with its own key —
// release builds are simply left unsigned rather than failing.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val hasSigningConfig = keystorePropertiesFile.exists()
val keystoreProperties = Properties().apply {
    if (hasSigningConfig) load(keystorePropertiesFile.inputStream())
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.dugcanlift.coach"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.dugcanlift.coach"
        minSdk = 26
        targetSdk = 37
        versionCode = 18
        versionName = "1.16"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasSigningConfig) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // A debug build installs as its own application id, so it can sit on the
        // same phone as a release build without replacing it. It also means the
        // debug signing key can be named in the site's assetlinks.json against
        // `com.dugcanlift.coach.debug` without ever being able to claim links on
        // behalf of the real app — which is why the release entry there names
        // only the release key.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            resValue("string", "app_name", "Coach (debug)")
        }
        release {
            resValue("string", "app_name", "Coach")
            // R8 shrinks and renames the release's code (Doug, 2026-12-03): it takes about 9 MB
            // off each APK. Nothing here reads JSON by reflection (org.json
            // by hand throughout), and Tesseract binds its native methods by name, which R8's
            // default rules keep. Debug builds are not shrunk, so CI's tests never see R8.
            optimization {
                enable = true
            }
            if (hasSigningConfig) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    // One APK per CPU type next to the universal one, a smaller download: MapLibre's
    // native library alone is ~10 MB per CPU type.
    // The universal APK is still the one the website links to. Every CPU type ships, so x86
    // Chromebooks keep working (Doug, 2026-12-03, as on LIFT). No ndk abiFilters anywhere: beside
    // these splits AGP still builds the x86 APKs, but strips x86 from the universal one, which is
    // the APK the website links to (checked on AGP 9.5, 2026-12-03). PhotoImportTest pins it.
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }
    // The dependency list AGP embeds in an APK is encrypted with a Google key, so
    // F-Droid can't read it and rejects it. Play still gets it in
    // the App Bundle.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // Robolectric needs the merged manifest to launch ComponentActivity for Compose UI tests.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    // Coach's own language (Settings > Apps > Coach > Language, or Connect's Language row):
    // the list is the languages in res/, with res/resources.properties naming the unqualified
    // table's (English).
    androidResources {
        generateLocaleConfig = true
    }
    // A word with no Spanish fails the build rather than showing English on a Spanish screen.
    lint {
        error += "MissingTranslation"
    }
    buildFeatures {
        compose = true
        // The debug and release build types each set their own app_name, so the
        // launcher shows which one you are looking at.
        resValues = true
    }
}

// PermissionsPinTest pins the release APK's permissions to the privacy page -- none, apart from
// androidx's own receiver guard. It reads the release variant's MERGED manifest, this app's plus
// every library's, which is what an installed APK declares: a dependency that quietly brings in
// INTERNET or ACCESS_NETWORK_STATE appears there and nowhere in src/main. The file is an input of
// every unit test task, so testDebugUnitTest runs processReleaseManifest first and reruns when a
// dependency bump changes the merged result.
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val merged = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
        tasks.withType<Test>().configureEach {
            inputs.file(merged).withPropertyName("releaseMergedManifest").withPathSensitivity(PathSensitivity.NONE)
            jvmArgumentProviders.add(CommandLineArgumentProvider {
                listOf("-DreleaseMergedManifest=${merged.get().asFile.absolutePath}")
            })
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.window)
    // Per-module JitPack coordinates, pinned exactly (never the repo-level one: from 1.11.0 that is
    // an aggregate that pulls liftmap and MapLibre into anything that names it).
    // TEMPORARY, not to be merged: ac81af26b1 is a commit on the kit's kit-words-es branch (the
    // words seam), not a release. Re-pin all three to the released tag before merge.
    implementation("com.github.dougray.dugcanlift-kit-android:liftcore:ac81af26b1")
    implementation("com.github.dougray.dugcanlift-kit-android:liftmap:ac81af26b1")
    // Import from a photo: Tesseract on the device (Tesseract4Android and the eng "fast" data, both
    // inside this module). No permission, no request; every CPU type ships it (see splits).
    implementation("com.github.dougray.dugcanlift-kit-android:liftocr:ac81af26b1")
    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
