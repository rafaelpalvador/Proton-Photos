plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "dev.rafaelpalvador.protonphotosclone"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "dev.rafaelpalvador.protonphotosclone"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "0.4.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "jsWasmMain/**"
            excludes += "wasmJsMain/**"
            excludes += "nativeCommonMain/**"
            excludes += "commonMain/**"
            excludes += "iosMain/**"
            excludes += "macosMain/**"
            excludes += "linuxMain/**"
            excludes += "mingwMain/**"
            excludes += "jsMain/**"
            excludes += "nativeMain/**"
            pickFirsts += "**/default/linkdata/**"
            pickFirsts += "**/default/manifest"
            excludes += "META-INF/kotlin-project-structure-metadata.json"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Carregamento de imagens e miniaturas de vídeo
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // Banco local (Room / SQLite)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Reprodução de vídeo
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")


    // AppCompat: tema das telas de login do Proton Core
    implementation("androidx.appcompat:appcompat:1.7.0")

    // Hilt (DI exigida pelos modulos dagger do Proton Core)
    implementation("com.google.dagger:hilt-android:2.52")
    ksp("com.google.dagger:hilt-compiler:2.52")
    implementation("androidx.hilt:hilt-work:1.2.0")
    ksp("androidx.hilt:hilt-compiler:1.2.0")

    // Proton Core oficial (Maven Central), versao compativel com Kotlin 2.0
    val protonCore = "34.0.0"
    implementation("me.proton.core:auth:$protonCore")
    implementation("me.proton.core:auth-presentation:$protonCore")
    implementation("me.proton.core:account:$protonCore")
    implementation("me.proton.core:account-manager:$protonCore")
    implementation("me.proton.core:account-manager-presentation:$protonCore")
    implementation("me.proton.core:account-manager-presentation-compose:$protonCore")
    implementation("me.proton.core:crypto:$protonCore")
    implementation("me.proton.core:crypto-android:$protonCore")
    // Biblioteca nativa OpenPGP usada pelo crypto-android (não vem transitiva).
    implementation("me.proton.crypto:android-golib:2.8.2")
    implementation("me.proton.core:key:$protonCore")
    implementation("me.proton.core:key-domain:$protonCore")
    implementation("me.proton.core:network:$protonCore")
    implementation("me.proton.core:network-data:$protonCore")
    implementation("me.proton.core:user:$protonCore")
    implementation("me.proton.core:user-domain:$protonCore")
    implementation("me.proton.core:user-data:$protonCore")
    implementation("me.proton.core:human-verification:$protonCore")
    implementation("me.proton.core:human-verification-presentation:$protonCore")
    implementation("me.proton.core:plan:$protonCore")
    implementation("me.proton.core:presentation:$protonCore")
    implementation("me.proton.core:presentation-compose:$protonCore")
    implementation("me.proton.core:feature-flag:$protonCore")
    implementation("me.proton.core:account-data:$protonCore")
    implementation("me.proton.core:auth-data:$protonCore")
    implementation("me.proton.core:key-data:$protonCore")
    implementation("me.proton.core:challenge-data:$protonCore")
    implementation("me.proton.core:notification-data:$protonCore")
    implementation("me.proton.core:payment-presentation:$protonCore")
    implementation("me.proton.core:util-android-datetime:$protonCore")
    implementation("me.proton.core:util-kotlin:$protonCore")
    implementation("me.proton.core:data-room:$protonCore")
    implementation("me.proton.core:user-settings-data:$protonCore")
    implementation("me.proton.core:observability-data:$protonCore")
    implementation("me.proton.core:telemetry-data:$protonCore")
    implementation("me.proton.core:event-manager-data:$protonCore")
    implementation("me.proton.core:account-recovery-data:$protonCore")
    implementation("me.proton.core:push-data:$protonCore")
    // Bindings Hilt do Proton Core
    implementation("me.proton.core:network-dagger:$protonCore")
    implementation("me.proton.core:auth-dagger:$protonCore")
    implementation("me.proton.core:account-manager-dagger:$protonCore")
    implementation("me.proton.core:feature-flag-dagger:$protonCore")
    implementation("me.proton.core:human-verification-dagger:$protonCore")
    implementation("me.proton.core:key-dagger:$protonCore")
    implementation("me.proton.core:plan-dagger:$protonCore")
    implementation("me.proton.core:observability-dagger:$protonCore")
    implementation("me.proton.core:telemetry-dagger:$protonCore")
    implementation("me.proton.core:event-manager-dagger:$protonCore")
    implementation("me.proton.core:account-recovery-dagger:$protonCore")
    implementation("me.proton.core:pass-validator-dagger:$protonCore")
    implementation("me.proton.core:notification-dagger:$protonCore")
    implementation("me.proton.core:util-android-dagger:$protonCore")
    implementation("me.proton.core:account-dagger:$protonCore")
    implementation("me.proton.core:crypto-dagger:$protonCore")
    implementation("me.proton.core:device-migration-dagger:$protonCore")
    implementation("me.proton.core:crypto-validator-dagger:$protonCore")
    implementation("me.proton.core:user-dagger:$protonCore")
    implementation("me.proton.core:auth-fido-dagger:$protonCore")

    // Rede Drive/Fotos
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Backup em segundo plano
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    testImplementation("junit:junit:4.13.2")
}

// Compila Java no mesmo processo (evita daemon de compilação separado).
tasks.withType<JavaCompile>().configureEach {
    options.isFork = false
}
