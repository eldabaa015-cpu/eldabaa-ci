plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
}

android {
    namespace = "eg.eldabaa.tube"
    compileSdk = 35
    defaultConfig {
        // قرار عمرو 28 ديسمبر: يتركب فوق F45 بنفس الحزمة والمفتاح (التوقيع عند صاحب المفتاح بس).
        // اسم الحزمة ورقم النسخة ممكن يتغيروا وقت البناء (-PappId= و -Pvc=) عشان يطابقوا النسخة المتركبة عند عمرو
        applicationId = (project.findProperty("appId") as String?) ?: "com.eldabaa.amrtube.f41"
        minSdk = 29
        targetSdk = 35
        versionCode = (project.findProperty("vc") as String?)?.toInt() ?: 143
        versionName = "2.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("ar")
        // موبايل عمرو arm64، والتليفون الافتراضي x86_64
        // كل أنواع الموبايلات: 64 و32 بت (موبايلات كتير لسه 32 بت)، والمحاكي x86
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86") }
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // Web client ID بتاع مشروع جوجل (رقم عام بيتحط في أي APK، مش سر). لو مش موجود، زرار الحساب بيقول كده بالعربي.
        val webClientId = (project.findProperty("youtubeWebClientId") as String?) ?: System.getenv("YOUTUBE_WEB_CLIENT_ID") ?: ""
        buildConfigField("String", "YOUTUBE_WEB_CLIENT_ID", "\"$webClientId\"")
        buildConfigField("boolean", "SELF_TEST", "false")
    }
    // مفتاح التجربة بيوقّع v1 + v2 + v3 (زي النسخ اللي اتركبت على موبايل عمرو قبل كده)
    signingConfigs.getByName("debug") { enableV1Signing = true; enableV2Signing = true; enableV3Signing = true }
    buildTypes {
        debug {
            // نسخة التجربة تتركب جنب نسخة عمرو، ما تلمسهاش
            // حزمة مستقلة تمامًا (.t2test) عشان ما تتصادمش مع أي نسخة تجربة قديمة من خطوط تانية على موبايل عمرو
            applicationIdSuffix = ".t2test"
            // اسم وأيقونة مختلفين خالص: «تيوب تجربة» بأيقونة برتقالي مربعة
            manifestPlaceholders["appLabel"] = "تيوب تجربة"
            buildConfigField("boolean", "SELF_TEST", "true")
            versionNameSuffix = "-dev"
        }
        // نسخة التجربة اللي بتروح لموبايل عمرو: نفس نوع النسخة الحقيقية (release، مش debuggable، مضغوطة)،
        // بحزمة واسم وأيقونة مختلفين، وموقّعة بمفتاح التجربة. فيها زرار «جرّب 10 فيديوهات».
        create("staging") {
            initWith(getByName("release"))
            applicationIdSuffix = ".t2test"
            versionNameSuffix = "-test"
            manifestPlaceholders["appLabel"] = "تيوب تجربة"
            buildConfigField("boolean", "SELF_TEST", "true")
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            ndk { abiFilters.clear(); abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
            matchingFallbacks += listOf("release")
        }
        release {
            // موبايل عمرو arm64 بس: النسخة الحقيقية أخف
            ndk { abiFilters.clear(); abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += listOf("META-INF/*.md", "META-INF/LICENSE*", "META-INF/NOTICE*") }
    lint { abortOnError = false }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation(project(":core"))
    // ربط حساب يوتيوب: Credential Manager للهوية + AuthorizationClient للتصريح (youtube.readonly)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.3")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // شيل الموسيقى جوه التليفون (موديل Spleeter في assets/spleeter، بيتنزل وقت البناء ويتأكد ببصمته)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")  // 1.32: كل المكتبات متظبطة على صفحات 16KB (أندرويد 17 بيرفض غير كده)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.github.TeamNewPipe:NewPipeExtractor:${providers.gradleProperty("newpipe").getOrElse("v0.24.4")}")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
