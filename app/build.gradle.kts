import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Необязательный демо-ключ CoinGecko. Можно положить в local.properties строкой
// COINGECKO_API_KEY=CG-xxxxxxxx  или передать через переменную окружения.
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val coingeckoApiKey: String = (localProps.getProperty("COINGECKO_API_KEY")
    ?: providers.environmentVariable("COINGECKO_API_KEY").orNull
    ?: "")
    .trim()
    .replace("\"", "\\\"")

android {
    namespace = "com.example.cryptotracker"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.cryptotracker"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "COINGECKO_API_KEY", "\"$coingeckoApiKey\"")
        buildConfigField("String", "COINGECKO_BASE_URL", "\"https://api.coingecko.com/\"")
        // Публичное рыночное API Binance — резервный источник, если CoinGecko ограничил запросы
        buildConfigField("String", "BINANCE_BASE_URL", "\"https://data-api.binance.vision/\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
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
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    // Сеть: Retrofit + OkHttp + kotlinx.serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Загрузка иконок монет и график
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.mpandroidchart)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
