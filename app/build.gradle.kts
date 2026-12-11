plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "io.github.shovelcheco2.lume"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.shovelcheco2.lume"
        minSdk = 34
        targetSdk = 36
        versionCode = providers.gradleProperty("LUME_VERSION_CODE").orNull?.toInt() ?: 36
        versionName = providers.gradleProperty("LUME_VERSION_NAME").orNull ?: "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["lumeMediaPathPrefixes"] = ""
    }

    // Release key lives outside the repo (~/.gradle/gradle.properties); without it the debug key is used.
    val lumeStore = providers.gradleProperty("LUME_STORE_FILE").orNull
    signingConfigs {
        if (lumeStore != null) {
            create("lume") {
                storeFile = file(lumeStore)
                storePassword = providers.gradleProperty("LUME_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("LUME_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("LUME_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        // Indexes only Pictures/LumeDemo and Movies/LumeDemo so README screenshots never include personal media.
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
            matchingFallbacks += "debug"
            manifestPlaceholders["lumeMediaPathPrefixes"] = "Pictures/LumeDemo/,Movies/LumeDemo/"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("lume") ?: signingConfigs.getByName("debug")
            // Every device the release is installed on is arm64; the map's native library alone is 13 MB per ABI.
            ndk { abiFilters += "arm64-v8a" }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:media"))
    implementation(project(":core:player"))
    implementation(project(":feature:library"))
    implementation(project(":feature:viewer"))
    implementation(project(":feature:show"))
    implementation(project(":feature:collections"))
    implementation(project(":feature:memories"))
    implementation(project(":feature:search"))
    implementation(project(":feature:editor"))
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.exifinterface)
    implementation(libs.coil.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":benchmark"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    ksp(libs.hilt.compiler)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit4)
}
