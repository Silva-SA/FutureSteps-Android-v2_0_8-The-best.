package com.silvaai.futuresteps.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Lucide-style icon set extracted from the original Future Steps design (ISC license - lucide.dev)
private fun vec(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

private fun ImageVector.Builder.p(d: String, stroke: Boolean = true, fill: Color? = null) {
    val nodes = PathParser().parsePathString(d).toNodes()
    if (stroke) {
        addPath(
            pathData = nodes,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    } else {
        addPath(pathData = nodes, fill = SolidColor(fill ?: Color.Black))
    }
}

    private val IcArrowLeft: ImageVector by lazy {
        vec("arrow-left") {
            p("m12 19-7-7 7-7")
            p("M19 12H5")
        }
    }
    private val IcArrowRight: ImageVector by lazy {
        vec("arrow-right") {
            p("M5 12h14")
            p("m12 5 7 7-7 7")
        }
    }
    private val IcArrowUp: ImageVector by lazy {
        vec("arrow-up") {
            p("m5 12 7-7 7 7")
            p("M12 19V5")
        }
    }
    private val IcBadgeCheck: ImageVector by lazy {
        vec("badge-check") {
            p("M3.85 8.62a4 4 0 0 1 4.78-4.77 4 4 0 0 1 6.74 0 4 4 0 0 1 4.78 4.78 4 4 0 0 1 0 6.74 4 4 0 0 1-4.77 4.78 4 4 0 0 1-6.75 0 4 4 0 0 1-4.78-4.77 4 4 0 0 1 0-6.76Z")
            p("m16 9-5.5 5.5L8 12")
        }
    }
    private val IcBell: ImageVector by lazy {
        vec("bell") {
            p("M10.268 21a2 2 0 0 0 3.464 0")
            p("M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326")
        }
    }
    private val IcBellOff: ImageVector by lazy {
        vec("bell-off") {
            p("M10.268 21a2 2 0 0 0 3.464 0")
            p("M17 17H4a1 1 0 0 1-.74-1.673C4.59 13.956 6 12.499 6 8a6 6 0 0 1 .258-1.742")
            p("m2 2 20 20")
            p("M8.668 3.01A6 6 0 0 1 18 8c0 2.687.77 4.653 1.707 6.05")
        }
    }
    private val IcBrain: ImageVector by lazy {
        vec("brain") {
            p("M12 18V5")
            p("M15 13a4.17 4.17 0 0 1-3-4 4.17 4.17 0 0 1-3 4")
            p("M17.598 6.5A3 3 0 1 0 12 5a3 3 0 1 0-5.598 1.5")
            p("M17.997 5.125a4 4 0 0 1 2.526 5.77")
            p("M18 18a4 4 0 0 0 2-7.464")
            p("M19.967 17.483A4 4 0 1 1 12 18a4 4 0 1 1-7.967-.517")
            p("M6 18a4 4 0 0 1-2-7.464")
            p("M6.003 5.125a4 4 0 0 0-2.526 5.77")
        }
    }
    private val IcBrainCircuit: ImageVector by lazy {
        vec("brain-circuit") {
            p("M12 5a3 3 0 1 0-5.997.125 4 4 0 0 0-2.526 5.77 4 4 0 0 0 .556 6.588A4 4 0 1 0 12 18Z")
            p("M9 13a4.5 4.5 0 0 0 3-4")
            p("M6.003 5.125A3 3 0 0 0 6.401 6.5")
            p("M3.477 10.896a4 4 0 0 1 .585-.396")
            p("M6 18a4 4 0 0 1-1.967-.516")
            p("M12 13h4")
            p("M12 18h6a2 2 0 0 1 2 2v1")
            p("M12 8h8")
            p("M16 8V5a2 2 0 0 1 2-2")
            p("M 16.5,13.0 A 0.5,0.5 0 1,0 15.5,13.0 A 0.5,0.5 0 1,0 16.5,13.0 Z")
            p("M 18.5,3.0 A 0.5,0.5 0 1,0 17.5,3.0 A 0.5,0.5 0 1,0 18.5,3.0 Z")
            p("M 20.5,21.0 A 0.5,0.5 0 1,0 19.5,21.0 A 0.5,0.5 0 1,0 20.5,21.0 Z")
            p("M 20.5,8.0 A 0.5,0.5 0 1,0 19.5,8.0 A 0.5,0.5 0 1,0 20.5,8.0 Z")
        }
    }
    private val IcCalendarClock: ImageVector by lazy {
        vec("calendar-clock") {
            p("M16 14v2.2l1.6 1")
            p("M16 2v3")
            p("M21 7.338V5a2 2 0 00-2-2H5a2 2 0 00-2 2v14a2 2 0 002 2h2.338")
            p("M3 9h5.859")
            p("M8 2v3")
            p("M 22.0,16.0 A 6.0,6.0 0 1,0 10.0,16.0 A 6.0,6.0 0 1,0 22.0,16.0 Z")
        }
    }
    private val IcCalendarRange: ImageVector by lazy {
        vec("calendar-range") {
            p("M 5.0,3.0 H 19.0 A 2.0,2.0 0 0 1 21.0,5.0 V 19.0 A 2.0,2.0 0 0 1 19.0,21.0 H 5.0 A 2.0,2.0 0 0 1 3.0,19.0 V 5.0 A 2.0,2.0 0 0 1 5.0,3.0 Z")
            p("M16 2v3")
            p("M3 9h18")
            p("M8 2v3")
            p("M17 13h-6")
            p("M13 17H7")
            p("M7 13h.01")
            p("M17 17h.01")
        }
    }
    private val IcChartBar: ImageVector by lazy {
        vec("chart-bar") {
            p("M3 3v16a2 2 0 0 0 2 2h16")
            p("M7 16h8")
            p("M7 11h12")
            p("M7 6h3")
        }
    }
    private val IcChartColumn: ImageVector by lazy {
        vec("chart-column") {
            p("M3 3v16a2 2 0 0 0 2 2h16")
            p("M18 17V9")
            p("M13 17V5")
            p("M8 17v-3")
        }
    }
    private val IcChartScatter: ImageVector by lazy {
        vec("chart-scatter") {
            p("M 8.0,7.5 A 0.5,0.5 0 1,0 7.0,7.5 A 0.5,0.5 0 1,0 8.0,7.5 Z", stroke = false)
            p("M 19.0,5.5 A 0.5,0.5 0 1,0 18.0,5.5 A 0.5,0.5 0 1,0 19.0,5.5 Z", stroke = false)
            p("M 12.0,11.5 A 0.5,0.5 0 1,0 11.0,11.5 A 0.5,0.5 0 1,0 12.0,11.5 Z", stroke = false)
            p("M 8.0,16.5 A 0.5,0.5 0 1,0 7.0,16.5 A 0.5,0.5 0 1,0 8.0,16.5 Z", stroke = false)
            p("M 18.0,14.5 A 0.5,0.5 0 1,0 17.0,14.5 A 0.5,0.5 0 1,0 18.0,14.5 Z", stroke = false)
            p("M3 3v16a2 2 0 0 0 2 2h16")
        }
    }
    private val IcCheck: ImageVector by lazy {
        vec("check") {
            p("M20 6 9 17l-5-5")
        }
    }
    private val IcChevronDown: ImageVector by lazy {
        vec("chevron-down") {
            p("m6 9 6 6 6-6")
        }
    }
    private val IcChevronUp: ImageVector by lazy {
        vec("chevron-up") {
            p("m18 15-6-6-6 6")
        }
    }
    private val IcCircle: ImageVector by lazy {
        vec("circle") {
            p("M 22.0,12.0 A 10.0,10.0 0 1,0 2.0,12.0 A 10.0,10.0 0 1,0 22.0,12.0 Z")
        }
    }
    private val IcClock3: ImageVector by lazy {
        vec("clock-3") {
            p("M 22.0,12.0 A 10.0,10.0 0 1,0 2.0,12.0 A 10.0,10.0 0 1,0 22.0,12.0 Z")
            p("M12 6v6h4")
        }
    }
    private val IcDisc3: ImageVector by lazy {
        vec("disc-3") {
            p("M 22.0,12.0 A 10.0,10.0 0 1,0 2.0,12.0 A 10.0,10.0 0 1,0 22.0,12.0 Z")
            p("M6 12c0-1.7.7-3.2 1.8-4.2")
            p("M 14.0,12.0 A 2.0,2.0 0 1,0 10.0,12.0 A 2.0,2.0 0 1,0 14.0,12.0 Z")
            p("M18 12c0 1.7-.7 3.2-1.8 4.2")
        }
    }
    private val IcDroplets: ImageVector by lazy {
        vec("droplets") {
            p("M7 16.3c2.2 0 4-1.83 4-4.05 0-1.16-.57-2.26-1.71-3.19S7.29 6.75 7 5.3c-.29 1.45-1.14 2.84-2.29 3.76S3 11.1 3 12.25c0 2.22 1.8 4.05 4 4.05z")
            p("M12.56 6.6A10.97 10.97 0 0 0 14 3.02c.5 2.5 2 4.9 4 6.5s3 3.5 3 5.5a6.98 6.98 0 0 1-11.91 4.97")
        }
    }
    private val IcFileDown: ImageVector by lazy {
        vec("file-down") {
            p("M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z")
            p("M14 2v4a2 2 0 0 0 2 2h4")
            p("M12 18v-6")
            p("m9 15 3 3 3-3")
        }
    }
    private val IcFlame: ImageVector by lazy {
        vec("flame") {
            p("M12 3q1 4 4 6.5t3 5.5a1 1 0 0 1-14 0 5 5 0 0 1 1-3 1 1 0 0 0 5 0c0-2-1.5-3-1.5-5q0-2 2.5-4")
        }
    }
    private val IcFolderOpen: ImageVector by lazy {
        vec("folder-open") {
            p("m6 14 1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2")
        }
    }
    private val IcGauge: ImageVector by lazy {
        vec("gauge") {
            p("m12 14 4-4")
            p("M3.34 19a10 10 0 1 1 17.32 0")
        }
    }
    private val IcHardDrive: ImageVector by lazy {
        vec("hard-drive") {
            p("M10 16h.01")
            p("M2.212 11.577a2 2 0 0 0-.212.896V18a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-5.527a2 2 0 0 0-.212-.896L18.55 5.11A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z")
            p("M21.946 12.013H2.054")
            p("M6 16h.01")
        }
    }
    private val IcHourglass: ImageVector by lazy {
        vec("hourglass") {
            p("M5 22h14")
            p("M5 2h14")
            p("M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22")
            p("M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2")
        }
    }
    private val IcHouse: ImageVector by lazy {
        vec("house") {
            p("M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8")
            p("M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
        }
    }
    private val IcInfo: ImageVector by lazy {
        vec("info") {
            p("M 22.0,12.0 A 10.0,10.0 0 1,0 2.0,12.0 A 10.0,10.0 0 1,0 22.0,12.0 Z")
            p("M12 16v-4")
            p("M12 8h.01")
        }
    }
    private val IcLanguages: ImageVector by lazy {
        vec("languages") {
            p("m5 8 6 6")
            p("m4 14 6-6 2-3")
            p("M2 5h12")
            p("M7 2h1")
            p("m22 22-5-10-5 10")
            p("M14 18h6")
        }
    }
    private val IcLayers: ImageVector by lazy {
        vec("layers") {
            p("M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z")
            p("M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12")
            p("M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17")
        }
    }
    private val IcLayoutGrid: ImageVector by lazy {
        vec("layout-grid") {
            p("M 4.0,3.0 H 9.0 A 1.0,1.0 0 0 1 10.0,4.0 V 9.0 A 1.0,1.0 0 0 1 9.0,10.0 H 4.0 A 1.0,1.0 0 0 1 3.0,9.0 V 4.0 A 1.0,1.0 0 0 1 4.0,3.0 Z")
            p("M 15.0,3.0 H 20.0 A 1.0,1.0 0 0 1 21.0,4.0 V 9.0 A 1.0,1.0 0 0 1 20.0,10.0 H 15.0 A 1.0,1.0 0 0 1 14.0,9.0 V 4.0 A 1.0,1.0 0 0 1 15.0,3.0 Z")
            p("M 15.0,14.0 H 20.0 A 1.0,1.0 0 0 1 21.0,15.0 V 20.0 A 1.0,1.0 0 0 1 20.0,21.0 H 15.0 A 1.0,1.0 0 0 1 14.0,20.0 V 15.0 A 1.0,1.0 0 0 1 15.0,14.0 Z")
            p("M 4.0,14.0 H 9.0 A 1.0,1.0 0 0 1 10.0,15.0 V 20.0 A 1.0,1.0 0 0 1 9.0,21.0 H 4.0 A 1.0,1.0 0 0 1 3.0,20.0 V 15.0 A 1.0,1.0 0 0 1 4.0,14.0 Z")
        }
    }
    private val IcLink2: ImageVector by lazy {
        vec("link-2") {
            p("M9 17H7A5 5 0 0 1 7 7h2")
            p("M15 7h2a5 5 0 1 1 0 10h-2")
            p("M 8,12 L 16,12")
        }
    }
    private val IcListChecks: ImageVector by lazy {
        vec("list-checks") {
            p("M13 5h8")
            p("M13 12h8")
            p("M13 19h8")
            p("m3 17 2 2 4-4")
            p("m3 7 2 2 4-4")
        }
    }
    private val IcListTodo: ImageVector by lazy {
        vec("list-todo") {
            p("M13 5h8")
            p("M13 12h8")
            p("M13 19h8")
            p("m3 17 2 2 4-4")
            p("M 4.0,4.0 H 8.0 A 1.0,1.0 0 0 1 9.0,5.0 V 9.0 A 1.0,1.0 0 0 1 8.0,10.0 H 4.0 A 1.0,1.0 0 0 1 3.0,9.0 V 5.0 A 1.0,1.0 0 0 1 4.0,4.0 Z")
        }
    }
    private val IcMilestone: ImageVector by lazy {
        vec("milestone") {
            p("M12 13v8")
            p("M12 3v3")
            p("M18.172 6a2 2 0 0 1 1.414.586l2.06 2.06a1.207 1.207 0 0 1 0 1.708l-2.06 2.06a2 2 0 0 1-1.414.586H4a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z")
        }
    }
    private val IcMonitorCheck: ImageVector by lazy {
        vec("monitor-check") {
            p("m9 10 2 2 4-4")
            p("M 4.0,3.0 H 20.0 A 2.0,2.0 0 0 1 22.0,5.0 V 15.0 A 2.0,2.0 0 0 1 20.0,17.0 H 4.0 A 2.0,2.0 0 0 1 2.0,15.0 V 5.0 A 2.0,2.0 0 0 1 4.0,3.0 Z")
            p("M12 17v4")
            p("M8 21h8")
        }
    }
    private val IcMoon: ImageVector by lazy {
        vec("moon") {
            p("M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401")
        }
    }
    private val IcPalette: ImageVector by lazy {
        vec("palette") {
            p("M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z")
            p("M 14.0,6.5 A 0.5,0.5 0 1,0 13.0,6.5 A 0.5,0.5 0 1,0 14.0,6.5 Z", stroke = false)
            p("M 18.0,10.5 A 0.5,0.5 0 1,0 17.0,10.5 A 0.5,0.5 0 1,0 18.0,10.5 Z", stroke = false)
            p("M 7.0,12.5 A 0.5,0.5 0 1,0 6.0,12.5 A 0.5,0.5 0 1,0 7.0,12.5 Z", stroke = false)
            p("M 9.0,7.5 A 0.5,0.5 0 1,0 8.0,7.5 A 0.5,0.5 0 1,0 9.0,7.5 Z", stroke = false)
        }
    }
    private val IcStarFill: ImageVector by lazy {
        vec("star-fill") {
            p("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z", stroke = false)
        }
    }
    private val IcActivity: ImageVector by lazy {
        vec("activity") {
            p("M22 12h-2.48a2 2 0 0 0-1.93 1.46l-2.35 8.36a.25.25 0 0 1-.48 0L9.24 2.18a.25.25 0 0 0-.48 0l-2.35 8.36A2 2 0 0 1 4.49 12H2")
        }
    }
    private val IcPaperclip: ImageVector by lazy {
        vec("paperclip") {
            p("m21.44 11.05-9.19 9.19a6 6 0 0 1-8.49-8.49l8.57-8.57A4 4 0 1 1 18 8.84l-8.59 8.57a2 2 0 0 1-2.83-2.83l8.49-8.48")
        }
    }
    private val IcImage: ImageVector by lazy {
        vec("image") {
            p("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z")
            p("M 11.0,9.0 A 2.0,2.0 0 1,0 7.0,9.0 A 2.0,2.0 0 1,0 11.0,9.0 Z")
            p("m21 15-3.09-3.09a2 2 0 0 0-2.82 0L6 21")
        }
    }
    private val IcPause: ImageVector by lazy {
        vec("pause") {
            p("M 15.0,3.0 H 18.0 A 1.0,1.0 0 0 1 19.0,4.0 V 20.0 A 1.0,1.0 0 0 1 18.0,21.0 H 15.0 A 1.0,1.0 0 0 1 14.0,20.0 V 4.0 A 1.0,1.0 0 0 1 15.0,3.0 Z")
            p("M 6.0,3.0 H 9.0 A 1.0,1.0 0 0 1 10.0,4.0 V 20.0 A 1.0,1.0 0 0 1 9.0,21.0 H 6.0 A 1.0,1.0 0 0 1 5.0,20.0 V 4.0 A 1.0,1.0 0 0 1 6.0,3.0 Z")
        }
    }
    private val IcPencil: ImageVector by lazy {
        vec("pencil") {
            p("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z")
            p("m15 5 4 4")
        }
    }
    private val IcPlay: ImageVector by lazy {
        vec("play") {
            p("M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z")
        }
    }
    private val IcPlus: ImageVector by lazy {
        vec("plus") {
            p("M5 12h14")
            p("M12 5v14")
        }
    }
    private val IcQuote: ImageVector by lazy {
        vec("quote") {
            p("M16 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z")
            p("M5 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z")
        }
    }
    private val IcRotateCcw: ImageVector by lazy {
        vec("rotate-ccw") {
            p("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8")
            p("M3 3v5h5")
        }
    }
    private val IcRotateCw: ImageVector by lazy {
        vec("rotate-cw") {
            p("M21 12a9 9 0 1 1-9-9 9.75 9.75 0 0 1 6.74 2.74L21 8")
            p("M21 3v5h-5")
        }
    }
    private val IcEye: ImageVector by lazy {
        vec("eye") {
            p("M2.062 12.348a1 1 0 0 1 0-.699 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .699 10.75 10.75 0 0 1-19.876 0")
            p("M 15.0,12.0 A 3.0,3.0 0 1,0 9.0,12.0 A 3.0,3.0 0 1,0 15.0,12.0 Z")
        }
    }
    private val IcEyeOff: ImageVector by lazy {
        vec("eye-off") {
            p("M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49")
            p("M14.084 14.158a3 3 0 0 1-4.242-4.242")
            p("M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143")
            p("m2 2 20 20")
        }
    }
    private val IcZoomIn: ImageVector by lazy {
        vec("zoom-in") {
            p("M 19.0,11.0 A 8.0,8.0 0 1,0 3.0,11.0 A 8.0,8.0 0 1,0 19.0,11.0 Z")
            p("m21 21-4.35-4.35")
            p("M11 8v6")
            p("M8 11h6")
        }
    }
    private val IcZoomOut: ImageVector by lazy {
        vec("zoom-out") {
            p("M 19.0,11.0 A 8.0,8.0 0 1,0 3.0,11.0 A 8.0,8.0 0 1,0 19.0,11.0 Z")
            p("m21 21-4.35-4.35")
            p("M8 11h6")
        }
    }
    private val IcRoute: ImageVector by lazy {
        vec("route") {
            p("M 9.0,19.0 A 3.0,3.0 0 1,0 3.0,19.0 A 3.0,3.0 0 1,0 9.0,19.0 Z")
            p("M9 19h8.5a3.5 3.5 0 0 0 0-7h-11a3.5 3.5 0 0 1 0-7H15")
            p("M 21.0,5.0 A 3.0,3.0 0 1,0 15.0,5.0 A 3.0,3.0 0 1,0 21.0,5.0 Z")
        }
    }
    private val IcSettings: ImageVector by lazy {
        vec("settings") {
            p("M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915")
            p("M 15.0,12.0 A 3.0,3.0 0 1,0 9.0,12.0 A 3.0,3.0 0 1,0 15.0,12.0 Z")
        }
    }
    private val IcShieldCheck: ImageVector by lazy {
        vec("shield-check") {
            p("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
            p("m9 12 2 2 4-4")
        }
    }
    private val IcSparkle: ImageVector by lazy {
        vec("sparkle") {
            p("M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z")
        }
    }
    private val IcSparkles: ImageVector by lazy {
        vec("sparkles") {
            p("M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z")
            p("M20 2v4")
            p("M22 4h-4")
            p("M 6.0,20.0 A 2.0,2.0 0 1,0 2.0,20.0 A 2.0,2.0 0 1,0 6.0,20.0 Z")
        }
    }
    private val IcStar: ImageVector by lazy {
        vec("star") {
            p("M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z")
        }
    }
    private val IcSun: ImageVector by lazy {
        vec("sun") {
            p("M 16.0,12.0 A 4.0,4.0 0 1,0 8.0,12.0 A 4.0,4.0 0 1,0 16.0,12.0 Z")
            p("M12 2v2")
            p("M12 20v2")
            p("m4.93 4.93 1.41 1.41")
            p("m17.66 17.66 1.41 1.41")
            p("M2 12h2")
            p("M20 12h2")
            p("m6.34 17.66-1.41 1.41")
            p("m19.07 4.93-1.41 1.41")
        }
    }
    private val IcSunrise: ImageVector by lazy {
        vec("sunrise") {
            p("M12 2v8")
            p("m4.93 10.93 1.41 1.41")
            p("M2 18h2")
            p("M20 18h2")
            p("m19.07 10.93-1.41 1.41")
            p("M22 22H2")
            p("m8 6 4-4 4 4")
            p("M16 18a4 4 0 0 0-8 0")
        }
    }
    private val IcSunset: ImageVector by lazy {
        vec("sunset") {
            p("M12 10V2")
            p("m4.93 10.93 1.41 1.41")
            p("M2 18h2")
            p("M20 18h2")
            p("m19.07 10.93-1.41 1.41")
            p("M22 22H2")
            p("m16 6-4 4-4-4")
            p("M16 18a4 4 0 0 0-8 0")
        }
    }
    private val IcTarget: ImageVector by lazy {
        vec("target") {
            p("M 22.0,12.0 A 10.0,10.0 0 1,0 2.0,12.0 A 10.0,10.0 0 1,0 22.0,12.0 Z")
            p("M 18.0,12.0 A 6.0,6.0 0 1,0 6.0,12.0 A 6.0,6.0 0 1,0 18.0,12.0 Z")
            p("M 14.0,12.0 A 2.0,2.0 0 1,0 10.0,12.0 A 2.0,2.0 0 1,0 14.0,12.0 Z")
        }
    }
    private val IcTimer: ImageVector by lazy {
        vec("timer") {
            p("M 10,2 L 14,2")
            p("M 12,14 L 15,11")
            p("M 20.0,14.0 A 8.0,8.0 0 1,0 4.0,14.0 A 8.0,8.0 0 1,0 20.0,14.0 Z")
        }
    }
    private val IcTrash: ImageVector by lazy {
        vec("trash") {
            p("M10 11v6")
            p("M14 11v6")
            p("M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6")
            p("M3 6h18")
            p("M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
        }
    }
    private val IcTrendingUp: ImageVector by lazy {
        vec("trending-up") {
            p("M16 7h6v6")
            p("m22 7-8.5 8.5-5-5L2 17")
        }
    }
    private val IcTrophy: ImageVector by lazy {
        vec("trophy") {
            p("M10 14.66V17a1 1 0 0 1-1 1 2 2 0 0 0-2 2v2")
            p("M14 14.66V17a1 1 0 0 0 1 1 2 2 0 0 1 2 2v2")
            p("M17.916 10H19.5A2.5 2.5 0 0 0 22 7.5V5a1 1 0 0 0-1-1h-3")
            p("M4 22h16")
            p("M6 9a6 6 0 0 0 12 0V3a1 1 0 0 0-1-1H7a1 1 0 0 0-1 1z")
            p("M6.084 10H4.5A2.5 2.5 0 0 1 2 7.5V5a1 1 0 0 1 1-1h3")
        }
    }
    private val IcType: ImageVector by lazy {
        vec("type") {
            p("M12 4v16")
            p("M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2")
            p("M9 20h6")
        }
    }
    private val IcUnlink2: ImageVector by lazy {
        vec("unlink-2") {
            p("M15 7h2a5 5 0 0 1 0 10h-2m-6 0H7A5 5 0 0 1 7 7h2")
        }
    }
    private val IcX: ImageVector by lazy {
        vec("x") {
            p("M18 6 6 18")
            p("m6 6 12 12")
        }
    }
    // v2.0 — whiteboard: a presentation board on a stand
    private val IcWhiteboard: ImageVector by lazy {
        vec("whiteboard") {
            p("M3 4h18")
            p("M5 4v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V4")
            p("M12 16v4")
            p("M9 20h6")
            p("M8 8h8")
        }
    }
    // v2.0 — photo/image insert of the whiteboard tools
    private val IcImagePlus: ImageVector by lazy {
        vec("image-plus") {
            p("M16 5h6")
            p("M19 2v6")
            p("M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5")
            p("m21 15-5-5L5 21")
            p("M 9.5,9.5 A 1.5,1.5 0 1,0 6.5,9.5 A 1.5,1.5 0 1,0 9.5,9.5 Z")
        }
    }
    private val IcZap: ImageVector by lazy {
        vec("zap") {
            p("M15.914 4a1.5 1.5 0 00-2.474-1.561l-9 9A1.5 1.5 0 005.5 14h4.002a.5.5 0 01.471.666L8.086 20a1.5 1.5 0 002.475 1.56l9-9A1.5 1.5 0 0018.5 10h-3.997a.5.5 0 01-.472-.667z")
        }
    }

private val iconMap: Map<String, ImageVector> = mapOf("arrow-left" to IcArrowLeft, "arrow-right" to IcArrowRight, "arrow-up" to IcArrowUp, "badge-check" to IcBadgeCheck, "bell" to IcBell, "bell-off" to IcBellOff, "brain" to IcBrain, "brain-circuit" to IcBrainCircuit, "calendar-clock" to IcCalendarClock, "calendar-range" to IcCalendarRange, "chart-bar" to IcChartBar, "chart-column" to IcChartColumn, "chart-scatter" to IcChartScatter, "check" to IcCheck, "chevron-down" to IcChevronDown, "chevron-up" to IcChevronUp, "circle" to IcCircle, "clock-3" to IcClock3, "disc-3" to IcDisc3, "droplets" to IcDroplets, "eye" to IcEye, "eye-off" to IcEyeOff, "file-down" to IcFileDown, "flame" to IcFlame, "folder-open" to IcFolderOpen, "gauge" to IcGauge, "hard-drive" to IcHardDrive, "hourglass" to IcHourglass, "house" to IcHouse, "image" to IcImage, "image-plus" to IcImagePlus, "info" to IcInfo, "languages" to IcLanguages, "layers" to IcLayers, "layout-grid" to IcLayoutGrid, "link-2" to IcLink2, "list-checks" to IcListChecks, "list-todo" to IcListTodo, "milestone" to IcMilestone, "monitor-check" to IcMonitorCheck, "moon" to IcMoon, "palette" to IcPalette, "paperclip" to IcPaperclip, "activity" to IcActivity, "star-fill" to IcStarFill, "pause" to IcPause, "pencil" to IcPencil, "play" to IcPlay, "plus" to IcPlus, "quote" to IcQuote, "rotate-ccw" to IcRotateCcw, "rotate-cw" to IcRotateCw, "route" to IcRoute, "settings" to IcSettings, "shield-check" to IcShieldCheck, "sparkle" to IcSparkle, "sparkles" to IcSparkles, "star" to IcStar, "sun" to IcSun, "sunrise" to IcSunrise, "sunset" to IcSunset, "target" to IcTarget, "timer" to IcTimer, "trash" to IcTrash, "trending-up" to IcTrendingUp, "trophy" to IcTrophy, "type" to IcType, "unlink-2" to IcUnlink2, "whiteboard" to IcWhiteboard, "x" to IcX, "zap" to IcZap, "zoom-in" to IcZoomIn, "zoom-out" to IcZoomOut)

public fun fsIcon(name: String): ImageVector? = iconMap[name]
