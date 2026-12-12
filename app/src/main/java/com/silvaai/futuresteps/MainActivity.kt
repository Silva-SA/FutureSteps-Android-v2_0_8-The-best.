package com.silvaai.futuresteps

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.silvaai.futuresteps.state.Action
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.components.FsDock
import com.silvaai.futuresteps.ui.components.QuoteIsland
import com.silvaai.futuresteps.ui.components.LogoSize
import com.silvaai.futuresteps.ui.components.SilvaLogo
import com.silvaai.futuresteps.ui.components.fsAppBackground
import com.silvaai.futuresteps.ui.screens.FocusScreen
import com.silvaai.futuresteps.ui.screens.HomeScreen
import com.silvaai.futuresteps.ui.screens.OnboardingScreen
import com.silvaai.futuresteps.ui.screens.SettingsScreen
import com.silvaai.futuresteps.ui.screens.StatsScreen
import com.silvaai.futuresteps.ui.screens.TasksScreen
import com.silvaai.futuresteps.ui.screens.TracksScreen
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.themeById

class MainActivity : ComponentActivity() {
    private lateinit var store: AppStore

    // the system-bar look is re-styled by the whiteboard while it is open:
    // the page is WHITE, so the status/nav icons must go dark for the clock
    // and notifications to stay readable (v2.0.2)
    private var lastDark = true
    private var wbPrevDark = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(dark = true)
        store = AppStore(com.silvaai.futuresteps.data.Repository(this))
        setContent {
            FsApp(store, onSystemBars = { dark -> applySystemBars(dark) })
        }
    }

    /**
     * Transparent status + navigation bars drawn over the app background (so they take the app's colour),
     * with light icons on dark themes and dark icons on light themes (clock / battery / notifications).
     * Android 6 supports dark status-bar icons; on 6-7 the navigation bar keeps a soft dark scrim.
     */
    private fun applySystemBars(dark: Boolean) {
        lastDark = dark
        val transparent = android.graphics.Color.TRANSPARENT
        val softDark = 0x801B1B1B.toInt()
        if (dark) {
            val style = SystemBarStyle.dark(transparent)
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        } else {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(transparent, softDark),
                navigationBarStyle = SystemBarStyle.light(transparent, softDark)
            )
        }
    }

    /**
     * v2.0.4: while the whiteboard page covers the screen the status bar keeps
     * the APP's theme look (the board's bars are themed by the appearance
     * engine now, so a dark theme keeps light clock icons) — then the theme
     * look is restored exactly as it was when the board closes.
     */
    fun setWhiteboardBars(active: Boolean, dark: Boolean) {
        runOnUiThread {
            if (active) {
                wbPrevDark = lastDark
                applySystemBars(dark = dark)
            } else {
                applySystemBars(dark = wbPrevDark)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        store.foreground = true
    }

    override fun onResume() {
        super.onResume()
        // v2.0: keep the screen awake ONLY while a focus phase is actually running
        // (like every clock/alarm app); otherwise the system screen timeout owns it
        if (store.state.value.focus.running) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onStop() {
        super.onStop()
        // stop all background ticking, drop the keep-screen-on flag (the system
        // screen timeout takes over again) and persist once when leaving the screen
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store.foreground = false
        store.flush()
    }

    /** v2.0: toggles the keep-screen-on window flag while a focus phase runs. */
    fun setKeepScreenOn(keep: Boolean) {
        runOnUiThread {
            if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun FsApp(store: AppStore, onSystemBars: (Boolean) -> Unit = {}) {
    val state by store.state
    val env = remember(state.settings.theme, state.settings.font, state.settings.lang) {
        FsEnv(
            lang = state.settings.lang,
            theme = themeById(state.settings.theme),
            engine = state.settings.font
        )
    }
    val translations = remember(env.lang) { store.translations() }
    LaunchedEffect(env.theme.isDark) { onSystemBars(env.theme.isDark) }
    var islandOpen by remember { mutableStateOf(false) }
    val rtl = env.lang == "ar"

    // v2.0: the keep-screen-on flag follows the RUNNING focus phase only — a paused
    // or finished timer lets the device sleep exactly when the system timeout says so
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(state.focus.running) {
        (ctx as? MainActivity)?.setKeepScreenOn(state.focus.running)
    }

    CompositionLocalProvider(
        LocalFsEnv provides env,
        LocalT provides translations,
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .fsAppBackground(env.theme)
        ) {
            if (state.showOnboarding) {
                OnboardingScreen(
                    store = store,
                    env = env,
                    onLangPicked = { picked ->
                        store.dispatch(Action.Settings { copy(lang = picked) })
                    }
                )
            } else {
                Column(Modifier.fillMaxSize().displayCutoutPadding()) {
                    // sticky header (bg gradient fading into transparent)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 6.dp, bottom = 8.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(env.theme.bg1, env.theme.bg1.copy(alpha = 0f))
                                )
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        SilvaLogo(LogoSize.Sm)
                    }

                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        // one scroll state per screen (key resets it when switching tabs);
                        // Tasks & Tracks own their scroll instead, so their floating
                        // quick section (add / sort) stays pinned while the list scrolls
                        key(state.screen) {
                            val screenScrollsItself = state.screen == "tasks" || state.screen == "tracks"
                            Column(
                                Modifier
                                    .widthIn(max = 680.dp)   // phones: full width · tablets: centred column
                                    .fillMaxSize()
                                    .then(
                                        if (screenScrollsItself) Modifier
                                        else Modifier.verticalScroll(rememberScrollState())
                                    )
                                    .padding(horizontal = 16.dp)
                                    .padding(top = if (state.screen == "home" || state.screen == "tasks") 52.dp else 8.dp)
                                    .padding(bottom = 16.dp)
                            ) {
                                when (state.screen) {
                                    "home" -> HomeScreen(
                                        state, env,
                                        onEqView = { v ->
                                            store.dispatch(Action.Settings { copy(eqView = v) })
                                        },
                                        onAction = { store.dispatch(it) }
                                    )
                                    "tasks" -> TasksScreen(state, store, env)
                                    "stats" -> StatsScreen(state, env)
                                    "focus" -> FocusScreen(state, store, env)
                                    "tracks" -> TracksScreen(state, store, env)
                                    "settings" -> SettingsScreen(
                                        state, store, env,
                                        onShowOnboarding = { store.dispatch(Action.ShowOnboarding) }
                                    )
                                }
                            }
                        }
                    }

                    // bottom dock
                    FsDock(
                        current = state.screen,
                        onSelect = { store.dispatch(Action.Screen(it)) },
                        t = { key -> translations[key] ?: key }
                    )
                }

                // wisdom island — only over home & tasks (like the original)
                if (state.screen == "home" || state.screen == "tasks") {
                    // tap anywhere outside the expanded island to fold it back
                    if (islandOpen) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { islandOpen = false }
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .displayCutoutPadding()
                            .statusBarsPadding()
                            .padding(top = 62.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        QuoteIsland(
                            quotes = state.quotes,
                            expanded = islandOpen,
                            onExpandedChange = { islandOpen = it },
                            autoRotate = store.foreground,
                            fallbackPaint = state.quotePaint,
                            onUpdate = { store.dispatch(Action.UpdateQuote(it)) },
                            onDelete = { store.dispatch(Action.DeleteQuote(it)) },
                            onAdd = { text, paint ->
                                store.dispatch(
                                    Action.AddQuote(
                                        com.silvaai.futuresteps.data.Quote(AppStore.newId(), text, paint)
                                    )
                                )
                                store.dispatch(Action.QuotePaint(paint))
                            },
                            onPaintChange = { store.dispatch(Action.QuotePaint(it)) }
                        )
                    }
                }
            }

            // v2.0.4 whiteboard: rendered as the LAST child of the root Box, so
            // it overlays the dock and every screen inside the app's own window
            // (no Dialog). The board's bars follow the APPEARANCE ENGINE, so
            // the system status bar is styled by the SAME theme while it is
            // open — a dark theme keeps light clock icons, a light one dark.
            val wbOpen = com.silvaai.futuresteps.ui.whiteboard.WhiteboardHost.isOpen
            LaunchedEffect(wbOpen, env.theme.isDark) {
                (ctx as? MainActivity)?.setWhiteboardBars(wbOpen, env.theme.isDark)
            }
            if (wbOpen) {
                com.silvaai.futuresteps.ui.whiteboard.WhiteboardScreen(
                    storagePath = state.settings.storagePath,
                    onAction = { store.dispatch(it) }
                )
            }
        }
    }
}
