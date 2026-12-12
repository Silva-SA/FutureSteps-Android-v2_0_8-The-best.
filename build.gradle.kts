// ملف البناء الرئيسي: يحدد إصدارات أدوات البناء (أندرويد + كوتلن) المستخدمة في كل المشروع.
// تطبيق خطوات مستقبلية (Silva.AI) — مكتوب بلغة Kotlin وواجهة Jetpack Compose
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
