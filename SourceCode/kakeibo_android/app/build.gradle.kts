plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.fumiyasac.minimumkakeibo"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fumiyasac.minimumkakeibo"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization.converter)
    implementation(libs.okhttp.logging)
    implementation(libs.mlkit.text.recognition.japanese)
    implementation(libs.kotlinx.coroutines.play.services)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockito.core)
}

android {
    testOptions {
        unitTests {
            // android.net.Uri 等の Android stub 型をテストから使えるように、
            // framework 呼び出しは例外ではなく default (null/false/0) を返させる。
            isReturnDefaultValues = true
        }
    }
}

// ledger-test-cases.json はリポジトリ直下（SourceCode/）に1つだけ置き、両OSのテストから参照する。
// JVM 単体テスト実行時にシステムプロパティで絶対パスを渡し、テストコードから読み込む。
tasks.withType<Test>().configureEach {
    systemProperty(
        "ledger.test.cases.path",
        rootProject.file("../ledger-test-cases.json").absolutePath
    )
}

// mock-columns.json を assets/ に取り込む：
// kakeibo_backend が立っていない実機でも BundledColumnsRepository が読み込めるように、
// SourceCode/mock-columns.json を assets/ 配下にコピーして APK に含める。
val mockAssetsDir = layout.buildDirectory.dir("generated/assets/mockColumns")

val copyMockColumns by tasks.registering(Copy::class) {
    from(rootProject.file("../mock-columns.json"))
    into(mockAssetsDir)
}

android {
    sourceSets.getByName("main").assets.srcDir(mockAssetsDir)
}

// mergeDebugAssets などが走る前に copy を終わらせる
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Assets") }
    .configureEach { dependsOn(copyMockColumns) }
tasks.matching { it.name.startsWith("generate") && it.name.endsWith("Assets") }
    .configureEach { dependsOn(copyMockColumns) }
