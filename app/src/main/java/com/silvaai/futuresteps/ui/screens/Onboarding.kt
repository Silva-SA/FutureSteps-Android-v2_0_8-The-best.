package com.silvaai.futuresteps.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.t
import com.silvaai.futuresteps.ui.FsIcon
import com.silvaai.futuresteps.ui.components.ChromeButton
import com.silvaai.futuresteps.ui.components.ChromeLabel
import com.silvaai.futuresteps.ui.components.ChromeVariant
import com.silvaai.futuresteps.ui.components.MetalFrame
import com.silvaai.futuresteps.ui.components.FsText
import com.silvaai.futuresteps.ui.components.LogoSize
import com.silvaai.futuresteps.ui.components.SilvaLogo
import com.silvaai.futuresteps.ui.components.animIn
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.baseFamily

private class Feat(val icon: String, val label: String)

/** The four welcome-screen feature chips (same copy as the original app). */
private fun featuresFor(lang: String): List<Feat> {
    val labels = when (lang) {
        "ar" -> listOf("مهام وقوائم تفقّدية", "تركيز عميق بومودورو", "مسارات متعددة السنوات", "100% دون إنترنت وخصوصية")
        "es" -> listOf("Tareas y sublistas", "Enfoque Pomodoro", "Rutas plurianuales", "100% sin conexión")
        "fr" -> listOf("Tâches & sous-listes", "Focus Pomodoro", "Trajectoires pluriannuelles", "100 % hors ligne")
        else -> listOf("Tasks & sub-checklists", "Pomodoro deep-focus", "Multi-year tracks", "100% offline & private")
    }
    val icons = listOf("list-checks", "brain", "target", "shield-check")
    return icons.indices.map { Feat(icons[it], labels[it]) }
}

data class LangOption(val code: String, val native: String, val dir: String, val flag: String)

val LangOptions = listOf(
    LangOption("en", "English", "ltr", "EN"),
    LangOption("ar", "العربية", "rtl", "AR"),
    LangOption("es", "Español", "ltr", "ES"),
    LangOption("fr", "Français", "ltr", "FR")
)

/** The onboarding/welcome screen (Mt component): logo, tagline, language + start. */
@Composable
fun OnboardingScreen(store: AppStore, env: FsEnv, onLangPicked: (String) -> Unit) {
    val current = env.lang
    var langOpen by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                // floating blur orbs (pointer-events-none in the original)
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x403B82F6), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.04f),
                        radius = size.width * 0.55f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0x26C09A6A), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.88f),
                        radius = size.width * 0.6f
                    )
                )
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 32.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SilvaLogo(LogoSize.Lg, modifier = Modifier.animIn())

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.animIn(150)
            ) {
                FsIcon("flame", size = 13.dp, tint = env.theme.textDim)
                Text(
                    t("appName").uppercase(),
                    style = TextStyle(
                        fontFamily = baseFamily(env),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp
                    ),
                    color = env.theme.textDim
                )
            }

            Spacer(Modifier.height(36.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 340.dp).animIn(100)
            ) {
                FsIcon("sparkles", size = 18.dp, tint = env.theme.accent)
                Spacer(Modifier.height(12.dp))
                FsText(
                    t("tagline"),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    lineHeight = 34.sp
                )
            }

            Spacer(Modifier.height(32.dp))

            // language accordion (metal-frame)
            MetalFrame(Modifier.fillMaxWidth().widthIn(max = 330.dp).animIn(200)) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { langOpen = !langOpen }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FsIcon("languages", size = 18.dp, tint = env.theme.textDim)
                        Text(
                            t("chooseLang"),
                            style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            color = env.theme.textDim,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            Modifier
                                .height(26.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.verticalGradient(listOf(env.theme.chipBgTop, env.theme.chipBgBottom))
                                )
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                LangOptions.firstOrNull { it.code == current }?.native ?: current,
                                style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp),
                                color = env.theme.text
                            )
                        }
                        FsIcon("chevron-down", size = 17.dp, tint = env.theme.textDim)
                    }
                    if (langOpen) {
                        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                            val rows = LangOptions.chunked(2)
                            rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                                    row.forEach { opt ->
                                        ChromeButton(
                                            onClick = { onLangPicked(opt.code); langOpen = false },
                                            variant = ChromeVariant.Small,
                                            capsule = opt.code == current,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            ChromeLabel(opt.native, variant = ChromeVariant.Small, capsule = opt.code == current)
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // feature chips (2 x 2)
            val feats = remember(current) { featuresFor(current) }
            Column(
                Modifier.fillMaxWidth().widthIn(max = 330.dp).animIn(280),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                feats.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { f ->
                            MetalFrame(Modifier.weight(1f), cornerRadius = 13.dp) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FsIcon(f.icon, size = 15.dp, tint = env.theme.accent)
                                    Text(
                                        f.label,
                                        style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
                                        color = env.theme.text
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(36.dp))

            // CTA: "Start Achieving" on the first launch after install/update, "Continue Achieving" afterwards
            val firstLaunch = store.state.value.settings.firstLaunch
            val rtl = env.lang == "ar"
            ChromeButton(
                onClick = { store.dispatch(Action.FinishOnboarding) },
                modifier = Modifier.animIn(380),
                variant = ChromeVariant.Hero
            ) {
                ChromeLabel(if (firstLaunch) t("startNow") else t("continueNow"), variant = ChromeVariant.Hero)
                FsIcon(if (rtl) "arrow-left" else "arrow-right", size = 20.dp)
            }

            Spacer(Modifier.height(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.animIn(300)
            ) {
                FsIcon("shield-check", size = 12.dp, tint = env.theme.textDim)
                Text(
                    t("crownNote"),
                    style = TextStyle(fontFamily = baseFamily(env), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = env.theme.textDim,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
