package com.silvaai.futuresteps.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.silvaai.futuresteps.i18n.Strings

/** Translation map for the active language, provided at the app root. */
val LocalT = staticCompositionLocalOf<Map<String, String>> { Strings.forLang("en") }

/** Shorthand: t("addTask") → localized string (falls back to the key itself if missing). */
@Composable
fun t(key: String): String = LocalT.current[key] ?: key
