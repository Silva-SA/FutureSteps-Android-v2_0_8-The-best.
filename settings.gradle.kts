// ملف إعدادات المشروع: يحدد من أين تُنزَّل المكتبات وأي وحدات يتكوّن منها التطبيق.
//
// نستخدم فقط المستودعين الرسميين (Google و Maven Central).
// أُزيلت المستودعات الوسيطة من أطراف ثالثة لأن وسيطاً يُستعمل أولاً قد يمرّر
// مكتبات معدَّلة إلى تطبيقك دون أن تعلم (خطر أمني في "سلسلة التوريد").
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "FutureSteps"
include(":app")
