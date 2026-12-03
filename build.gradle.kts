plugins {
    // AGP 9 からは Kotlin のサポートが組み込みになったので、Kotlin プラグインは各モジュールで適用しない
    id("com.android.application") version "9.5.3" apply false
    // Filament が使う Kotlin 標準ライブラリ(2.4)に合わせて、組み込み Kotlin のバージョンを上げる
    id("org.jetbrains.kotlin.android") version "2.4.0" apply false
}
