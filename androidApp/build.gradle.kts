plugins {
    alias(libs.plugins.android.application)
    // AGP 9 built-in Kotlin, enabled per module while gradle.properties keeps the global
    // opt-out required by ktlint / detekt. No kotlin-android plugin.
    alias(libs.plugins.android.built.`in`.kotlin)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

/** Number of commits on HEAD (1 when git is unavailable), used as the Android version code. */
val gitCommitCount: Provider<Int> =
    providers
        .exec {
            commandLine("git", "rev-list", "--count", "HEAD")
            isIgnoreExitValue = true
        }.standardOutput.asText
        .map { it.trim().toIntOrNull() ?: 1 }

android {
    namespace = "com.thevault.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.thevault.app"
        minSdk = 24
        targetSdk = 36
        // Every build gets a higher code: VERSION_CODE in CI releases, else the commit count.
        versionCode =
            providers
                .environmentVariable("VERSION_CODE")
                .map(String::toInt)
                .orElse(gitCommitCount)
                .get()
        versionName = providers.environmentVariable("VERSION_NAME").orElse("1.0.0").get()
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Upload key of the store, given by the environment (never committed). Without it the release
    // build stays unsigned.
    val keystore = providers.environmentVariable("ANDROID_KEYSTORE").orNull
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = rootProject.file(keystore)
            storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
            keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
            keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // Release code (R8, not debuggable) signed with the debug key: installable to feel and
        // measure real smoothness. Compose in a debug build is several times slower.
        create("profile") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isProfileable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(projects.composeApp)
    implementation(projects.shared)

    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
    implementation(libs.androidx.work.runtime)
    implementation(compose.runtime)
    implementation(compose.ui)

    debugImplementation(compose.uiTooling)
}
