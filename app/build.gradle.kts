plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.silvaai.futuresteps"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.silvaai.futuresteps"
        minSdk = 23            // أقل نسخة أندرويد مدعومة: 6.0 (مارشميلو) — لم تتغير
        targetSdk = 36   // تشترط Google Play استهداف API 36 للتطبيقات الجديدة والتحديثات (منذ 31 أغسطس 2026). لا يؤثر على الأجهزة القديمة
        versionCode = 19
        versionName = "2.0.8"
        // الإبقاء على لغتَي العربية والإنجليزية فقط من موارد المكتبات (حجم أصغر)
        resourceConfigurations += listOf("ar", "en")
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // التوقيع: يُؤخذ مفتاح التوقيع من خارج المشروع (من Codemagic أو من ملف gradle.properties
            // الخاص بك — راجع الدالة releaseSigningOrNull في آخر هذا الملف).
            // لا يوجد رجوع لمفتاح debug عمداً: إن لم يوجد المفتاح يبقى الملف "غير موقّع"
            // بدلاً من توقيعه بمفتاح تجريبي معروف للجميع.
            signingConfig = releaseSigningOrNull()
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        // تفعيل ميزات تجريبية في مكتبات الواجهة (تحذيرات فقط إن لم تتوفر)
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.ui.text.ExperimentalTextApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }

    // فحص Lint ليس جزءاً من بناء التطبيق، فلا نسمح له بإفشال البناء
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    // التطبيق يبدّل اللغة من داخله، لذلك لا نسمح لـ Google Play بحذف اللغات من الحزمة
    bundle {
        language {
            enableSplit = false
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.documentfile:documentfile:1.0.1")   // للتعامل مع مجلد المرفقات الذي يختاره المستخدم

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    // ---- مكتبات الاختبار فقط: تعمل على الكمبيوتر ولا تدخل في ملف التطبيق النهائي ----
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core:1.6.1")
    // اختبارات الواجهة (تجربة اللوحات والسبورة آلياً)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
    // نشاط خاص بالاختبارات (نسخة debug فقط)
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// الاختبارات تحتاج موارد التطبيق وذاكرة أكبر قليلاً
android.testOptions.unitTests.isIncludeAndroidResources = true
tasks.withType<Test>().configureEach {
    maxHeapSize = "1024m"
}

// ---------------------------------------------------------------------------
// توقيع نسخة الإصدار (Release) — بدون أي أسرار داخل المشروع.
//
// ما هو التوقيع؟ هو "بصمة" المطوّر على التطبيق. بدونها لا يقبل Google Play ولا أندرويد
// تحديث التطبيق. المفتاح وكلمات مروره يجب ألا يُرفعا أبداً إلى GitHub.
//
// تُقرأ بيانات المفتاح من مصدرين (الأول المتوفر يُستخدم):
//
//   1) Codemagic: عند رفع المفتاح في موقع Codemagic (قسم Code signing identities)
//      يمرّر Codemagic المتغيرات CM_KEYSTORE_PATH و CM_KEYSTORE_PASSWORD
//      و CM_KEY_ALIAS و CM_KEY_PASSWORD تلقائياً.
//   2) بناء على جهازك: ضع هذه الأسطر الأربعة في الملف
//      ~/.gradle/gradle.properties (في مجلد المستخدم، وليس داخل مجلد المشروع):
//          FS_STORE_FILE=C:/المسار/الكامل/futuresteps-release.keystore
//          FS_STORE_PASSWORD=...
//          FS_KEY_ALIAS=...
//          FS_KEY_PASSWORD=...
//      أو استخدم القائمة في Android Studio: Build ← Generate Signed Bundle / APK.
//
// إن لم يوجد أي مصدر يبقى ملف الإصدار غير موقّع.
// ---------------------------------------------------------------------------
fun releaseSigningOrNull(): com.android.build.gradle.internal.dsl.SigningConfig? {
    fun prop(name: String): String? = project.findProperty(name)?.toString()
    val file = System.getenv("CM_KEYSTORE_PATH") ?: prop("FS_STORE_FILE")
    val storePass = System.getenv("CM_KEYSTORE_PASSWORD") ?: prop("FS_STORE_PASSWORD")
    val alias = System.getenv("CM_KEY_ALIAS") ?: prop("FS_KEY_ALIAS")
    val keyPass = System.getenv("CM_KEY_PASSWORD") ?: prop("FS_KEY_PASSWORD")
    if (file == null || storePass == null || alias == null || keyPass == null) return null
    val ks = File(file)
    if (!ks.isFile) return null
    return android.signingConfigs.create("releaseExternal") {
        storeFile = ks
        storePassword = storePass
        keyAlias = alias
        keyPassword = keyPass
    }
}
