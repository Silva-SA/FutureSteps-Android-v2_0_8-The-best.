package com.silvaai.futuresteps.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Immutable

/**
 * The five adaptive appearance engines of Future Steps, ported 1:1 from the
 * original CSS variable sets (--bg1/--bg2/--bg3/--text/--textDim/--surface/...).
 */
@Immutable
data class BlurbSpot(
    val cx: Float, val cy: Float, val radiusF: Float, val color: Color, val endFrac: Float
)

/** The blue-capsule gradient, re-tinted by theme exactly like the original CSS overrides. */
@Immutable
data class CapsuleStyle(
    val top: Color, val mid: Color, val bottom: Color, val glow: Color, val text: Color
)

val CapsuleBlue = CapsuleStyle(c("#60A5FA"), c("#2563EB"), c("#1D4ED8"), Color(0x8C2563EB), Color.White)
val CapsuleRose = CapsuleStyle(c("#FF5E9B"), c("#FF2D78"), c("#D91A64"), Color(0x80FF2D78), Color.White)
val CapsuleAmber = CapsuleStyle(c("#FBBF24"), c("#F59E0B"), c("#D97706"), Color(0x80F59E0B), c("#1C1917"))

@Immutable
data class FsColors(
    val id: String,
    val title: String,
    val bg1: Color,
    val bg2: Color,
    val bg3: Color,
    val text: Color,
    val textDim: Color,
    val tc: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val dock: Color,
    val dockBorder: Color,
    val accent: Color,
    val accentHi: Color,
    val capsule: CapsuleStyle,
    val fsMetal: Color,
    val presents: Color,
    val isDark: Boolean,
    /** sheen stops for the "Specular Chrome" title engine */
    val chromeStops: List<Pair<Float, Color>>,
    /** stops for the "Bronze & Rose-Gold" title engine */
    val bronzeStops: List<Pair<Float, Color>>,
    /** metal frame border gradient (158deg) */
    val frameStops: List<Pair<Float, Color>>,
    /** ambient radial spots layered over the page background */
    val blurb: List<BlurbSpot>,
    /** chip gradient + border */
    val chipBgTop: Color,
    val chipBgBottom: Color,
    val chipBorder: Color,
    /** input field */
    val inputTop: Color,
    val inputBottom: Color,
    val inputBorder: Color
)

fun c(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

// ---- Specular chrome title gradients -------------------------------------
private val chromeDark = listOf(
    0.00f to c("#8E97A6"), 0.18f to c("#E7ECF3"), 0.32f to Color.White,
    0.48f to c("#AEB7C5"), 0.62f to c("#F4F7FB"), 0.80f to c("#8E97A6"), 1.00f to c("#E2E8F0")
)
private val chromeLight = listOf(
    0.00f to c("#0F172A"), 0.20f to c("#334155"), 0.36f to c("#8D99AC"),
    0.50f to c("#1E293B"), 0.64f to c("#5B6474"), 0.82f to c("#0B1220"), 1.00f to c("#3B4657")
)

// ---- Bronze title gradients ----------------------------------------------
private val bronzeDark = listOf(
    0.00f to c("#C98A5B"), 0.30f to c("#F7E3C2"), 0.55f to c("#E8A87C"),
    0.78f to c("#D98CA0"), 1.00f to c("#C98A5B")
)
private val bronzeLight = listOf(
    0.00f to c("#7C4A2D"), 0.22f to c("#D89A6A"), 0.48f to c("#F7E3C2"),
    0.68f to c("#C97F6B"), 0.84f to c("#B76E79"), 1.00f to c("#7C4A2D")
)

// ---- Metal frame gradients (158deg) --------------------------------------
private val frameDark = listOf(
    0.00f to Color(0x9EFFFFFF), 0.20f to Color(0x4DAAAAB6),
    0.52f to Color(0x611E1E24), 0.72f to Color(0x85101014), 1.00f to Color(0x6BEBEBF5)
)
private val frameRose = listOf(
    0.00f to Color(0x59FF2D78), 0.20f to Color(0x33AA828C),
    0.52f to Color(0x661E181A), 0.72f to Color(0x80100C0E), 1.00f to Color(0x47FF2D78)
)
private val frameEarthy = listOf(
    0.00f to Color(0x4DF59E0B), 0.20f to Color(0x33AA8C5A),
    0.52f to Color(0x661E1A14), 0.72f to Color(0x80100E0A), 1.00f to Color(0x40F59E0B)
)
private val frameIndigo = listOf(
    0.00f to Color(0x4022D3EE), 0.20f to Color(0x2E648CB4),
    0.52f to Color(0x660A0E1E), 0.72f to Color(0x8C060814), 1.00f to Color(0x3338BDF8)
)
private val frameLight = listOf(
    0.00f to Color.White, 0.20f to Color(0x99D2D7E1),
    0.60f to Color(0x66C8CDD7), 1.00f to Color(0xE6FFFFFF)
)

val ThemeDark = FsColors(
    id = "dark", title = "thDark",
    bg1 = c("#1A1817"), bg2 = c("#25221F"), bg3 = c("#131211"),
    text = c("#EFECE7"), textDim = c("#A29B92"), tc = Color.White,
    surface = c("#26231F"), surface2 = c("#2E2A25"),
    line = Color(0x14FFFFFF), dock = Color(0xA81A1816), dockBorder = Color(0x1FFFFFFF),
    accent = c("#3B82F6"), accentHi = c("#60A5FA"), capsule = CapsuleBlue, fsMetal = c("#DBD6CE"),
    presents = c("#C09A6A"), isDark = true,
    chromeStops = chromeDark, bronzeStops = bronzeDark, frameStops = frameDark,
    blurb = listOf(
        BlurbSpot(0.15f, 0f, 0.50f, Color(0x0DFFFFFF), 0.60f),
        BlurbSpot(0.85f, 0f, 0.42f, Color(0x1F60646E), 0.60f)
    ),
    chipBgTop = Color(0x29FFFFFF), chipBgBottom = Color(0x2E000000), chipBorder = Color(0x2EFFFFFF),
    inputTop = Color(0x52000000), inputBottom = Color(0x0DFFFFFF), inputBorder = Color(0x24FFFFFF)
)

val ThemeLight = FsColors(
    id = "light", title = "thLight",
    bg1 = c("#F7F8FA"), bg2 = Color.White, bg3 = c("#F0F2F5"),
    text = c("#1C1C1E"), textDim = c("#8E8E93"), tc = Color.Black,
    surface = Color.White, surface2 = c("#F2F2F7"),
    line = Color(0x0D000000), dock = Color(0xE6FFFFFF), dockBorder = Color(0x0F000000),
    accent = c("#007AFF"), accentHi = c("#58A6FF"), capsule = CapsuleBlue, fsMetal = c("#3A3A3C"),
    presents = c("#8B7355"), isDark = false,
    chromeStops = chromeLight, bronzeStops = bronzeLight, frameStops = frameLight,
    blurb = listOf(
        BlurbSpot(0.10f, 0f, 0.50f, Color(0x0A007AFF), 0.50f)
    ),
    chipBgTop = Color(0x0F000000), chipBgBottom = Color(0x06000000), chipBorder = Color(0x14000000),
    inputTop = Color(0x14000000), inputBottom = Color(0x80FFFFFF), inputBorder = Color(0x1F000000)
)

val ThemeIndigo = FsColors(
    id = "indigo", title = "thIndigo",
    bg1 = c("#040810"), bg2 = c("#0A1628"), bg3 = c("#040810"),
    text = c("#E6F0FF"), textDim = c("#7BA3D4"), tc = Color.White,
    surface = c("#0D1C35"), surface2 = c("#132744"),
    line = Color(0x1A64B4FF), dock = Color(0xE0040810), dockBorder = Color(0x2622D3EE),
    accent = c("#22D3EE"), accentHi = c("#67E8F9"), capsule = CapsuleBlue, fsMetal = c("#93BDE8"),
    presents = c("#38BDF8"), isDark = true,
    chromeStops = chromeDark, bronzeStops = bronzeDark, frameStops = frameIndigo,
    blurb = listOf(
        BlurbSpot(0.20f, 0f, 0.50f, Color(0x332563EB), 0.50f),
        BlurbSpot(0.80f, 0.10f, 0.42f, Color(0x1A22D3EE), 0.50f)
    ),
    chipBgTop = Color(0x29FFFFFF), chipBgBottom = Color(0x2E000000), chipBorder = Color(0x2EFFFFFF),
    inputTop = Color(0x52000000), inputBottom = Color(0x0DFFFFFF), inputBorder = Color(0x24FFFFFF)
)

val ThemeRose = FsColors(
    id = "rose", title = "thRose",
    bg1 = c("#0D0B0C"), bg2 = c("#1A1416"), bg3 = c("#0D0B0C"),
    text = c("#FFF0F3"), textDim = c("#A38E92"), tc = Color.White,
    surface = c("#251B1E"), surface2 = c("#302427"),
    line = Color(0x14FFFFFF), dock = Color(0xD90D0B0C), dockBorder = Color(0x33FF2D78),
    accent = c("#FF2D78"), accentHi = c("#FF5E9B"), capsule = CapsuleRose, fsMetal = c("#D1B8BC"),
    presents = c("#FF5E9B"), isDark = true,
    chromeStops = chromeDark, bronzeStops = bronzeDark, frameStops = frameRose,
    blurb = listOf(
        BlurbSpot(0.20f, 0f, 0.50f, Color(0x26FF2D78), 0.50f)
    ),
    chipBgTop = Color(0x29FFFFFF), chipBgBottom = Color(0x2E000000), chipBorder = Color(0x2EFFFFFF),
    inputTop = Color(0x52000000), inputBottom = Color(0x0DFFFFFF), inputBorder = Color(0x24FFFFFF)
)

val ThemeEarthy = FsColors(
    id = "earthy", title = "thEarthy",
    bg1 = c("#0E0D0C"), bg2 = c("#1C1916"), bg3 = c("#0E0D0C"),
    text = c("#FFF9F2"), textDim = c("#9C8E82"), tc = Color.White,
    surface = c("#28231F"), surface2 = c("#332D28"),
    line = Color(0x14FFFFFF), dock = Color(0xD90E0D0C), dockBorder = Color(0x33F59E0B),
    accent = c("#F59E0B"), accentHi = c("#FBBF24"), capsule = CapsuleAmber, fsMetal = c("#D4C4B5"),
    presents = c("#D4A05A"), isDark = true,
    chromeStops = chromeDark, bronzeStops = bronzeDark, frameStops = frameEarthy,
    blurb = listOf(
        BlurbSpot(0.20f, 0f, 0.50f, Color(0x26F59E0B), 0.50f)
    ),
    chipBgTop = Color(0x29FFFFFF), chipBgBottom = Color(0x2E000000), chipBorder = Color(0x2EFFFFFF),
    inputTop = Color(0x52000000), inputBottom = Color(0x0DFFFFFF), inputBorder = Color(0x24FFFFFF)
)

val AllThemes = listOf(ThemeDark, ThemeLight, ThemeIndigo, ThemeRose, ThemeEarthy)

fun themeById(id: String): FsColors = AllThemes.firstOrNull { it.id == id } ?: ThemeDark
