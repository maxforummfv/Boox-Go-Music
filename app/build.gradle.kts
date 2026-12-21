plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Khóa riêng chỉ lấy từ môi trường build; không commit khóa hoặc mật khẩu.
val storePath = providers.environmentVariable("BOOX_KEYSTORE_PATH").orNull
val storePass = providers.environmentVariable("BOOX_KEYSTORE_PASSWORD").orNull
val alias = providers.environmentVariable("BOOX_KEY_ALIAS").orNull
val keyPass = providers.environmentVariable("BOOX_KEY_PASSWORD").orNull
val signingReady = listOf(storePath, storePass, alias, keyPass).all { !it.isNullOrBlank() }

android {
    namespace = "com.duongbui.booxgomusic"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.duongbui.booxgomusic"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.1.1-alpha"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (signingReady) {
            create("booxRelease") {
                storeFile = file(requireNotNull(storePath))
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
            }
        }
    }
    buildTypes {
        debug { isMinifyEnabled = false }
        release {
            isMinifyEnabled = false
            if (signingReady) signingConfig = signingConfigs.getByName("booxRelease")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    val media3 = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-datasource:$media3")
    testImplementation("junit:junit:4.13.2")
}
