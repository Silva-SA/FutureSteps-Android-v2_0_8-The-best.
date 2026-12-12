package com.silvaai.futuresteps.data

import com.silvaai.futuresteps.ui.paint.PaintSpec

/**
 * v2.0.7: a FRESH INSTALL starts EMPTY. The Tasks and Plans screens show
 * their "add the first one" empty state right away (with a one-line usage
 * hint) — exactly like every app from the stores; no factory demo tasks or
 * plans are pre-loaded any more. The built-in quotes of the home island
 * stay (they are content, not user data). Everything the user creates is
 * stored forever; users updating over an older version keep their data —
 * this seed only ever runs when there is no saved state at all.
 */
fun seedState(): AppState {
    return AppState(
        settings = Settings(lang = "ar", theme = "dark", font = "chrome"),
        tasks = emptyList(),
        quotes = listOf(
            Quote(
                "seedq1",
                "العقبات لا تستطيع إيقافك، والمشكلات لا تستطيع هزيمتك — الشيء الوحيد الذي يضمن النصر هو المثابرة.",
                PaintSpec("gradient", listOf("#155E75", "#0F766E"), 120, "none", 0.92f)
            ),
            Quote(
                "seedq2",
                "من يزيح جبلاً يبدأ بحمل الحجارة الصغيرة. — كونفوشيوس",
                PaintSpec("gradient", listOf("#312E81", "#2563EB", "#38BDF8"), 135, "none", 0.92f)
            ),
            Quote(
                "seedq3",
                "لا تحسب المسافة إلى القمة، احسب الخطوة التالية فقط.",
                PaintSpec("gradient", listOf("#7C2D12", "#EA580C", "#F59E0B"), 90, "none", 0.90f)
            )
        ),
        quotePaint = PaintSpec("gradient", listOf("#155E75", "#0F766E"), 120, "none", 0.92f),
        plans = emptyList()
    )
}
