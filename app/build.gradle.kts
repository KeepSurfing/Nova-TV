import java.util.Properties

plugins {
    id("com.android.application")
}

// The acceleration lab's native code builds with this NDK. Without it the app still builds and runs: the lab then
// says that its native library is missing, and nothing else of NOVA uses native code.
val novaNdk = "28.2.13676358"
val sdkDir = rootProject.file("local.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use { load(it) } }.getProperty("sdk.dir") }
    ?: System.getenv("ANDROID_HOME")
val hasNdk = sdkDir != null && file("$sdkDir/ndk/$novaNdk/source.properties").exists()
// The commit named in a benchmark record.
val novaCommit = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "unknown" } }

// A lab build that also carries TensorFlow Lite, to try a real model in the acceleration lab: -Pnova.tflite=true.
// The model itself is never packaged. A normal NOVA has no runtime in it.
val novaTflite = providers.gradleProperty("nova.tflite").orNull == "true"

// No dependencies on purpose: framework Views only, to keep RAM and APK size minimal.
android {
    namespace = "dev.plume"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.novatv.launcher"
        minSdk = 26
        targetSdk = 36
        versionCode = 32
        versionName = "0.13.1"
        testInstrumentationRunner = "dev.plume.NovaHomeTest"
        // What's new: only this version's section of CHANGELOG.md ships, one entry per line, ** marks kept for bold.
        // A ### heading ships as a line that starts with #. A fix release (1.7.1) ships its x.y section after its own,
        // so people who update from 1.6 still see what 1.7 brought.
        val changelog = rootProject.file("CHANGELOG.md").readText().replace("\r", "")
        val section = { v: String -> changelog.substringAfter("\n## $v\n", "").substringBefore("\n## ") }
        val minor = versionName!!.split('.').take(2).joinToString(".")
        val notes = (section(versionName!!) + if (minor != versionName) "\n" + section(minor) else "")
            .lines().filter { it.startsWith("- ") || it.startsWith("### ") }
            .map { if (it.startsWith("### ")) "#" + it.removePrefix("### ") else it.removePrefix("- ") }
        require(notes.isNotEmpty()) { "CHANGELOG.md has no entries under \"## $versionName\"" }
        resValue("string", "whats_new", notes.joinToString("\\n") { it.replace("'", "\\'").replace("\"", "\\\"") })
        buildConfigField("String", "GIT_COMMIT", "\"${novaCommit.getOrElse("unknown")}\"")
        if (hasNdk) ndk {
            // Every ABI by default; -Pnova.abi=armeabi-v7a builds for the TCL alone.
            abiFilters += providers.gradleProperty("nova.abi").orNull?.split(',')
                ?: listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
    }

    sourceSets["main"].kotlin.directories += if (novaTflite) "src/tflite/java" else "src/notflite/java"

    if (hasNdk) {
        ndkVersion = novaNdk
        externalNativeBuild { ndkBuild { path = file("src/main/jni/Android.mk") } }
    }

    buildFeatures {
        resValues = true
        // The version NOVA shows and announces to providers is the one of the build.
        buildConfig = true
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    // CI fails on new lint errors only; the ones already here are listed in lint-baseline.xml
    // (./gradlew updateLintBaseline rewrites it). Translations have their own check, so lag there isn't an error.
    lint {
        baseline = file("lint-baseline.xml")
        disable += setOf("MissingTranslation", "ExtraTranslation")
    }

    // Release key lives outside the repo; keystore.properties (git-ignored) points at it. Without that file
    // release builds remain unsigned until a production key is configured.
    val keys = rootProject.file("keystore.properties").takeIf { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
    signingConfigs {
        if (keys != null) create("release") {
            storeFile = file(keys.getProperty("storeFile"))
            storePassword = keys.getProperty("storePassword")
            keyAlias = keys.getProperty("keyAlias")
            keyPassword = keys.getProperty("keyPassword")
        }
    }

    // Kotlin's own metadata files (reflection and tooling data) aren't used at run time.
    packaging {
        resources {
            excludes += setOf("kotlin/**", "**/*.kotlin_builtins", "META-INF/*.kotlin_module", "META-INF/*.version", "DebugProbesKt.bin")
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        release {
            vcsInfo.include = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (novaTflite) proguardFiles("proguard-tflite.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

dependencies {
    // Apache-2.0, the lab build only: see docs/third-party/TENSORFLOW_LITE_LAB.md.
    if (novaTflite) implementation("org.tensorflow:tensorflow-lite:2.16.1")
    testImplementation("junit:junit:4.13.2")
    testDebugImplementation("org.robolectric:robolectric:4.16.1")
}
