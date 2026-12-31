import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val signingPropsFile = rootProject.file("signing.properties")
val signingProps = Properties()
if (signingPropsFile.exists()) {
    signingProps.load(signingPropsFile.inputStream())
}

android {
    ndkVersion = "28.2.13676358"
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    namespace = "com.aman.auramusic"
    compileSdk = 36

    defaultConfig {
        externalNativeBuild { cmake { abiFilters += "arm64-v8a" } }
        applicationId = "com.aman.auramusic"
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 36
        versionCode = 23
        versionName = "1.3.0"
        // Use the deployed AuraMusic Party backend by default; allow local/CI overrides with -PpartyApiBaseUrl=...
        val partyApiBaseUrl = providers.gradleProperty("partyApiBaseUrl").orNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "https://auramusic-party-server.onrender.com"
        buildConfigField("String", "PARTY_API_BASE_URL", "\"$partyApiBaseUrl\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"322673701353-sqa00vap5dpb5r46ovdth2tq5j9i4417.apps.googleusercontent.com\"")
        val spotifyId = providers.gradleProperty("spotifyClientId").orNull?.trim()?.takeIf { it.isNotEmpty() }
            ?: "729b9eedc1be4579be5b0da073194463"
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"" + spotifyId + "\"")
        manifestPlaceholders["appName"] = "Aura Music"
    }

    flavorDimensions += listOf("brand")
    productFlavors {
        create("aura") {
            dimension = "brand"
            applicationId = "com.aman.auramusic"
            manifestPlaceholders["appName"] = "Aura Music"
        }
        create("heytap") {
            dimension = "brand"
            applicationId = "com.heytap.music"
            manifestPlaceholders["appName"] = "Aura Music"
        }
        create("qqmusic") {
            dimension = "brand"
            applicationId = "com.tencent.qqmusic"
            manifestPlaceholders["appName"] = "QQ Music"
        }
        create("kugou") {
            dimension = "brand"
            applicationId = "com.kugou.android"
            manifestPlaceholders["appName"] = "Kugou Music"
        }
    }

    signingConfigs {
        create("release") {
            storeFile = signingProps["STORE_FILE"]?.let { file(it) }
            storePassword = signingProps["STORE_PASSWORD"] as String?
            keyAlias = signingProps["KEY_ALIAS"] as String?
            keyPassword = signingProps["KEY_PASSWORD"] as String?
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val storeFileValue = (signingProps["STORE_FILE"] as String?)?.trim()?.takeIf { it.isNotEmpty() }
            val hasReleaseSigning = signingPropsFile.exists() &&
                storeFileValue != null &&
                file(storeFileValue).isFile &&
                !(signingProps["STORE_PASSWORD"] as String?).isNullOrBlank() &&
                !(signingProps["KEY_ALIAS"] as String?).isNullOrBlank() &&
                !(signingProps["KEY_PASSWORD"] as String?).isNullOrBlank()
            val requireReleaseSigning =
                providers.gradleProperty("requireReleaseSigning").orNull?.equals("true", ignoreCase = true) == true ||
                    System.getenv("CI")?.equals("true", ignoreCase = true) == true
            if (!hasReleaseSigning && requireReleaseSigning) {
                throw GradleException("Release signing is required but signing.properties is missing or incomplete.")
            }
            if (!hasReleaseSigning) {
                logger.warn("Aura Music release build is falling back to debug signing because signing.properties is missing.")
            }
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a") //"x86", "x86_64" ,"armeabi-v7a"
            isUniversalApk = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

val extendedIconSources by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

val selectMaterialIcons by tasks.registering(Sync::class) {
    val archives = project.objects.fileCollection().from(extendedIconSources)
    from(zipTree(archives.elements.map { it.single().asFile }))
    into(layout.buildDirectory.dir("generated/materialIcons"))
    includeEmptyDirs = false
    fun icons(style: String, names: String) {
        names.trim().split(Regex("\\s+")).forEach { name ->
            include("commonMain/androidx/compose/material/icons/$style/$name.kt")
        }
    }
    icons("automirrored/rounded", "ArrowForwardIos CompareArrows OpenInNew PlaylistAdd PlaylistPlay QueueMusic Sort ViewList VolumeDown VolumeUp")
    icons("filled", "Pause SkipNext SkipPrevious")
    icons("outlined", "Explore GridView LibraryMusic")
    icons("rounded", """
        AddCircleOutline Album AllInclusive ArrowDownward ArrowUpward AutoAwesome BarChart Bedtime
        BluetoothAudio Bolt BookmarkAdd BookmarkAdded BrightnessAuto Cancel ChevronRight Code ContentCopy
        DarkMode DeleteOutline DeleteSweep DirectionsCar Download DownloadDone DragHandle DragIndicator
        Earbuds Equalizer ErrorOutline Explore FastForward FastRewind FilterCenterFocus Folder FolderOpen
        FormatQuote Gavel GraphicEq GridView Groups Headphones HighQuality History Image IosShare
        LibraryAdd LibraryAddCheck LibraryMusic LightMode Link Lyrics Mic MoreHoriz MusicNote NewReleases
        OpenInNew Palette Pause PhoneAndroid PhotoLibrary PlayCircle Public PushPin QrCode2 QrCodeScanner
        Radio Remove Repeat RepeatOne RestartAlt Shuffle SkipNext SkipPrevious Smartphone Speaker
        SpeakerGroup StarBorder Storage SwapHoriz SwapVert Sync Timer Translate Tune Tv VolumeUp Watch
        Wifi
    """)
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir(selectMaterialIcons)
}

dependencies {
    implementation("androidx.compose.material:material-icons-core")
    extendedIconSources("androidx.compose.material:material-icons-extended-android:1.7.8:sources@jar")
    implementation("androidx.graphics:graphics-path:1.0.1")
    implementation("org.videolan.android:libvlc-all:4.0.0-eap29") {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.palette)
    implementation("androidx.media3:media3-exoplayer:1.7.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.7.1")
    implementation("androidx.media3:media3-common:1.7.1")
    implementation("androidx.media3:media3-datasource:1.7.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.7.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.nanohttpd:nanohttpd-websocket:2.3.1")
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:13.0.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Navigation & Storage
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.browser:browser:1.8.0")
    implementation(files("libs/spotify-app-remote-release-0.8.0.aar"))

    // Credential Manager, Google ID & Firebase Auth
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")

    // Coil & ViewModel
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Room & WorkManager
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)

    // Network
    implementation(libs.okhttp.logging)

    androidTestImplementation("androidx.test:runner:1.5.2")
    androidTestImplementation(libs.junit)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20231013")
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
