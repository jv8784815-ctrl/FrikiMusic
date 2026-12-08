import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.frikimusic"

    compileSdk = 37

    defaultConfig {
        applicationId = "com.frikimusic"

        minSdk = 26
        targetSdk = 37

        versionCode = 6
        versionName = "3.1.4"

        val spotifyClientId = providers.gradleProperty("FRIKIMUSIC_SPOTIFY_CLIENT_ID").orElse("").get()
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"$spotifyClientId\"")

        // Compartir playlists por enlace (ver compartir-playlists.sql y la carpeta web-compartir).
        val supabaseUrl = providers.gradleProperty("FRIKI_SUPABASE_URL").orElse("").get().trim().trimEnd('/')
        val supabaseAnonKey = providers.gradleProperty("FRIKI_SUPABASE_ANON_KEY").orElse("").get().trim()
        val shareHost = providers.gradleProperty("FRIKI_SHARE_HOST").orElse("").get().trim()
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
        buildConfigField("String", "SHARE_HOST", "\"$shareHost\"")
        // Sin dominio configurado se usa uno inexistente para que el manifiesto sea valido.
        manifestPlaceholders["shareHost"] = shareHost.ifEmpty { "compartir.invalid" }
    }

    signingConfigs {
        create("release") {
            val storePath = providers.gradleProperty("FRIKI_STORE_FILE").orNull
            if (storePath != null) {
                storeFile = file(storePath)
                storePassword = providers.gradleProperty("FRIKI_STORE_PASS").get()
                keyAlias = providers.gradleProperty("FRIKI_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("FRIKI_KEY_PASS").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")

            proguardFiles(
                getDefaultProguardFile(
                    "proguard-android-optimize.txt"
                ),
                "proguard-rules.pro"
            )
        }

        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        jvmToolchain(17)
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// ── Motor de audio de alta calidad (Rust) ──────────────────────────────────────────────────────
// Compila ../frikiaudio con cargo-ndk y mete libfrikiaudio.so en el APK. Si no hay Rust instalado la app
// se compila igual: simplemente "Alta calidad" aparece como no disponible y se usa el reproductor estándar.
// Propiedades opcionales (gradle.properties o -P):
//   FRIKI_RUST_ABIS=arm64-v8a,armeabi-v7a   ABIs a compilar (por defecto esas dos)
//   FRIKI_RUST_REQUIRED=true                 falla la compilación si no se puede construir el motor
//   FRIKI_SKIP_RUST=true                     no intenta compilar el motor
val rustCrateDir = rootProject.layout.projectDirectory.dir("frikiaudio").asFile
val rustJniOut = layout.buildDirectory.dir("rustJniLibs").get().asFile
val rustAbis = (providers.gradleProperty("FRIKI_RUST_ABIS").orNull ?: "arm64-v8a,armeabi-v7a")
    .split(",").map { it.trim() }.filter { it.isNotEmpty() }
val rustRequired = providers.gradleProperty("FRIKI_RUST_REQUIRED").orNull == "true"
val rustSkip = providers.gradleProperty("FRIKI_SKIP_RUST").orNull == "true"

val buildRustAudio = tasks.register("buildRustAudio") {
    group = "build"
    description = "Compila el motor de audio de alta calidad (Rust) con cargo-ndk"
    inputs.files(fileTree(rustCrateDir.resolve("src")), rustCrateDir.resolve("Cargo.toml"))
    inputs.property("abis", rustAbis)
    outputs.dir(rustJniOut)
    onlyIf { !rustSkip && rustCrateDir.resolve("Cargo.toml").exists() }
    doLast {
        fun fail(message: String) {
            if (rustRequired) throw GradleException(message) else logger.warn("⚠ $message")
        }
        val localProps = rootProject.file("local.properties")
        val sdkDir = (if (localProps.exists()) {
            Properties().apply { localProps.inputStream().use { load(it) } }.getProperty("sdk.dir")
        } else null) ?: System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")

        val command = mutableListOf("cargo", "ndk")
        rustAbis.forEach { command += listOf("-t", it) }
        command += listOf("-o", rustJniOut.absolutePath, "build", "--release")

        val builder = ProcessBuilder(command).directory(rustCrateDir).inheritIO()
        if (sdkDir != null) builder.environment().putIfAbsent("ANDROID_HOME", sdkDir)
        try {
            val exit = builder.start().waitFor()
            if (exit != 0) {
                fail("El motor de alta calidad (Rust) no se pudo compilar (código $exit). " +
                    "La app se genera sin él; revisa frikiaudio/README.md.")
            }
        } catch (e: java.io.IOException) {
            fail("No se encontró cargo-ndk (${e.message}). La app se genera sin el motor de alta calidad; " +
                "instala Rust y cargo-ndk como indica frikiaudio/README.md.")
        }

        // El motor enlaza libc++_shared.so: tiene que viajar en el APK junto a libfrikiaudio.so.
        val ndkRoot: File? = System.getenv("ANDROID_NDK_HOME")?.let { File(it) }?.takeIf { it.isDirectory }
            ?: sdkDir?.let { File(it, "ndk") }?.listFiles { f -> f.isDirectory }
                ?.maxWithOrNull(compareBy { it.name.substringBefore('.').toIntOrNull() ?: 0 })
        val triples = mapOf(
            "arm64-v8a" to "aarch64-linux-android",
            "armeabi-v7a" to "arm-linux-androideabi",
            "x86_64" to "x86_64-linux-android",
            "x86" to "i686-linux-android",
        )
        for (abi in rustAbis) {
            val outDir = File(rustJniOut, abi)
            if (!File(outDir, "libfrikiaudio.so").exists() || File(outDir, "libc++_shared.so").exists()) continue
            val triple = triples[abi] ?: continue
            val source = File(ndkRoot ?: continue, "toolchains/llvm/prebuilt").listFiles()
                ?.map { File(it, "sysroot/usr/lib/$triple/libc++_shared.so") }
                ?.firstOrNull { it.exists() }
            if (source != null) {
                source.copyTo(File(outDir, "libc++_shared.so"), overwrite = true)
            } else {
                fail("No se encontró libc++_shared.so del NDK para $abi; el motor de alta calidad no cargará.")
            }
        }
    }
}

android {
    sourceSets {
        getByName("main") {
            jniLibs.srcDir(rustJniOut)
        }
    }
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(buildRustAudio) }

dependencies {

    implementation(libs.androidx.core.ktx)

    implementation(libs.androidx.lifecycle.runtime)

    implementation(libs.androidx.lifecycle.viewmodel)

     
    implementation(libs.androidx.lifecycle.compose)

     
     
    implementation(libs.androidx.profileinstaller)

     
    implementation(libs.androidx.core.splashscreen)

    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.ui)

    implementation(libs.androidx.ui.graphics)

    implementation(libs.androidx.ui.tooling.preview)

    implementation(libs.androidx.material3)

    implementation(
        "androidx.compose.material:material-icons-extended"
    )

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.datasource.okhttp)

    implementation(libs.androidx.media3.session)

    implementation(libs.androidx.media3.ui)

    implementation("androidx.glance:glance-appwidget:1.1.1")

    implementation("androidx.glance:glance-material3:1.1.1")

    implementation(libs.retrofit)

    implementation(libs.retrofit.converter.gson)

    implementation(libs.retrofit.converter.scalars)

    implementation(libs.okhttp)

    implementation(libs.okhttp.logging)

    implementation(libs.hilt.android)

    implementation(libs.hilt.navigation.compose)

    ksp(libs.hilt.compiler)

    implementation(libs.coil.compose)

    implementation(libs.coil.network)

    implementation(
        "androidx.palette:palette-ktx:1.0.0"
    )

    implementation(libs.kotlinx.coroutines)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.client.encoding)

    implementation(libs.newpipe.extractor)

     
    implementation(project(":ytengine"))

    implementation(libs.jsoup)


    implementation("io.github.kyant0:backdrop:2.0.0")

     
    implementation("com.github.skydoves:cloudy:0.4.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}

configurations.all {
    resolutionStrategy {
        force(
            "org.jetbrains.kotlin:kotlin-stdlib:2.1.20"
        )

        force(
            "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.1.20"
        )

        force(
            "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.1.20"
        )

        force(
            "org.jetbrains.kotlin:kotlin-reflect:2.1.20"
        )
    }
}
