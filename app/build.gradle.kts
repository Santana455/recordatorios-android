import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.devtools.ksp")             // procesador de anotaciones para Room
    id("com.google.gms.google-services")      // Actividad 4: lee app/google-services.json (Firebase)
}

// ---------- Firma de la versión release (SIN secretos en el repositorio) ----------
// Las credenciales se leen desde keystore.properties, que está en .gitignore.
// Ver keystore.properties.example. Si el archivo no existe, la release se firma
// desde Android Studio: Build > Generate Signed App Bundle or APK.
val propiedadesFirma = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val hayFirmaConfigurada = propiedadesFirma.getProperty("storeFile") != null

android {
    namespace = "com.example.recordatorios"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.juanneira.recordatorios"
        minSdk = 24
        targetSdk = 37
        // Versión candidata que se entrega a los testers
        versionCode = 4
        versionName = "4.0.0-rc1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // ---------- Ambientes separados de forma estable (Product Flavors) ----------
    flavorDimensions += "ambiente"
    productFlavors {
        create("dev") {
            dimension = "ambiente"
            applicationIdSuffix = ".dev"                 // cl.juanneira.recordatorios.dev
            versionNameSuffix = "-dev"
            manifestPlaceholders["appLabel"] = "Recordatorios Dev"
            buildConfigField("String", "AMBIENTE", "\"desarrollo\"")
            buildConfigField("String", "COLECCION_USUARIOS", "\"users_dev\"")
        }
        create("prod") {
            dimension = "ambiente"                       // cl.juanneira.recordatorios
            manifestPlaceholders["appLabel"] = "Recordatorios"
            buildConfigField("String", "AMBIENTE", "\"produccion\"")
            buildConfigField("String", "COLECCION_USUARIOS", "\"users\"")
        }
    }

    signingConfigs {
        if (hayFirmaConfigurada) {
            create("release") {
                storeFile = file(propiedadesFirma.getProperty("storeFile"))
                storePassword = propiedadesFirma.getProperty("storePassword")
                keyAlias = propiedadesFirma.getProperty("keyAlias")
                keyPassword = propiedadesFirma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
            if (hayFirmaConfigurada) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Actividad 2: navegación y ViewModel
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")

    // Actividad 3: DataStore (preferencias)
    implementation("androidx.datastore:datastore-preferences:1.1.7")

    // Actividad 3: Room (base de datos local)
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Actividad 4: Firebase (Authentication + Cloud Firestore)
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))   // 34.x: compatible con Kotlin 2.2 del proyecto (35.x exige Kotlin 2.4)
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
