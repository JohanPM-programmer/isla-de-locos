plugins { id("com.android.application") }

val codigo = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
val ks = file("release.jks")

android {
    namespace = "pe.johanpm.cabana"
    compileSdk = 35
    defaultConfig {
        applicationId = "pe.johanpm.cabana"
        minSdk = 26
        targetSdk = 34
        versionCode = codigo
        versionName = "1.0.$codigo"
    }
    signingConfigs {
        create("cabana") {
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("KS_PASS")
                keyAlias = "cabana"
                keyPassword = System.getenv("KS_PASS")
            }
        }
    }
    // Dos apps: la oficial y la de prueba. Se instalan juntas y cada una guarda su propia partida.
    flavorDimensions += "canal"
    productFlavors {
        create("oficial") { dimension = "canal" }
        create("prueba") { dimension = "canal"; applicationIdSuffix = ".prueba" }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (ks.exists()) "cabana" else "debug")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies { implementation("androidx.core:core:1.13.1") }
