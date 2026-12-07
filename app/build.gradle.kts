import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val amapKey: String = localProps.getProperty("AMAP_KEY", "").trim()

android {
    namespace = "com.duang777.phantomloc"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.duang777.phantomloc"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        manifestPlaceholders["amapKey"] = amapKey
        buildConfigField("String", "AMAP_KEY", "\"$amapKey\"")

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // 高德 Key 绑定签名 SHA1，所以 debug 和 release 必须用同一个 keystore。
    // keystore 不进仓库；本机没有这个文件时（比如别人克隆后），两个构建都退回 Android 自带的 debug 签名。
    val keystore = rootProject.file("keystore/phantomloc.jks")
    val phantomSigning = if (keystore.exists()) {
        signingConfigs.create("phantomloc") {
            storeFile = keystore
            storePassword = "phantomloc"
            keyAlias = "phantomloc"
            keyPassword = "phantomloc"
        }
    } else {
        signingConfigs.getByName("debug")
    }

    buildTypes {
        debug {
            signingConfig = phantomSigning
        }
        release {
            signingConfig = phantomSigning
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    // 高德组合包（地图 + 定位 + 搜索）。不要再单独加 3dmap / search，会重复类。
    implementation(libs.amap.map.location.search)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
