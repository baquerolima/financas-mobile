plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// A assinatura do APK release vem de variáveis de ambiente.
// No GitHub Actions elas são preenchidas a partir dos secrets do repositório;
// na sua máquina você pode exportá-las no terminal antes de rodar o build.
val keystorePath: String? = System.getenv("KEYSTORE_PATH")
val temAssinatura = !keystorePath.isNullOrBlank()

android {
    namespace = "com.baquerolima.financas"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.baquerolima.financas"
        minSdk = 29
        targetSdk = 37
        // Cada execução do CI gera um número maior, para que o Android aceite
        // instalar o APK novo por cima do antigo sem desinstalar (e sem perder dados).
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0-local"}"
    }

    signingConfigs {
        if (temAssinatura) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (temAssinatura) {
                signingConfig = signingConfigs.getByName("release")
            }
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

ksp {
    // Room grava o esquema do banco em JSON; isso permite revisar e testar migrações.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // Lista rolável no widget de orçamento, igual em todas as versões do Android.
    implementation(libs.androidx.core.remoteviews)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Backup diário em segundo plano, mesmo com o app fechado.
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    // org.json real nos testes (no Android ele já vem no sistema), para testar o formato do backup.
    testImplementation(libs.org.json)
}
