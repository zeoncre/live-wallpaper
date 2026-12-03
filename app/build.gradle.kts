plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 3D描画エンジン Filament のバージョン（glTF/GLB の読み込みとアニメーション再生に使う）
val filamentVersion = "1.81.0"

android {
    namespace = "com.zeoncre.livewallpaper"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zeoncre.livewallpaper"
        minSdk = 28
        targetSdk = 36
        // GitHub Actions のビルド番号をバージョンにする（新しいAPKほど数字が大きくなる）
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"

        // Pixel 8a 用の64bit版だけを入れてAPKを小さくする
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    signingConfigs {
        // 自分専用アプリなので、署名鍵はリポジトリに置いて毎回同じ鍵で署名する。
        // （同じ鍵で署名しておくと、新しいAPKを上書きインストールできる）
        create("personal") {
            storeFile = file("wallpaper.keystore")
            storePassword = "livewallpaper"
            keyAlias = "wallpaper"
            keyPassword = "livewallpaper"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("personal")
        }
        debug {
            signingConfig = signingConfigs.getByName("personal")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        // GLB を圧縮せずに入れる（読み込みが速くなる）
        noCompress += listOf("glb")
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("com.google.android.filament:filament-android:$filamentVersion")
    implementation("com.google.android.filament:gltfio-android:$filamentVersion")
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
