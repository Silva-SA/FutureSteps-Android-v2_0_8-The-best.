package com.silvaai.futuresteps

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.silvaai.futuresteps.data.Repository
import com.silvaai.futuresteps.data.Task
import com.silvaai.futuresteps.i18n.Strings
import com.silvaai.futuresteps.state.AppStore
import com.silvaai.futuresteps.state.LocalT
import com.silvaai.futuresteps.ui.components.QuoteEditorModal
import com.silvaai.futuresteps.ui.paint.PaintSpec
import com.silvaai.futuresteps.ui.screens.TaskEditorModal
import com.silvaai.futuresteps.ui.screens.TracksScreen
import com.silvaai.futuresteps.ui.theme.FsEnv
import com.silvaai.futuresteps.ui.theme.LocalFsEnv
import com.silvaai.futuresteps.ui.theme.ThemeLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/**
 * v2.0.8 — the three editors that carry the colour palette (task card,
 * achievement-path plan, judgment-island quote):
 *
 *  · Save / Cancel are PINNED to the card's bottom edge and sit inside the
 *    screen — the buttons never leave the reachable area.
 *  · They and the X at the top are the only way out: Back and a tap on the
 *    dimmed area outside the card leave the editor open.
 *  · The X is part of the form at the card's top (not pinned), exactly as
 *    before, and keeps closing the editor.
 *  · Save still saves: the task / plan / quote lands in the store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditorFooterV208Test {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val t by lazy { Strings.forLang("ar") }
    private fun env() = FsEnv(lang = "ar", theme = ThemeLight)
    private fun store() = AppStore(Repository(ApplicationProvider.getApplicationContext<Context>()))

    private val save get() = rule.onNodeWithText(t.getValue("save"))
    private val cancel get() = rule.onNodeWithText(t.getValue("cancel"))

    /** Back pressed on the dialog window itself (what the system's back gesture does) */
    private fun backOnDialog() {
        val dialog = ShadowDialog.getLatestDialog()
        rule.runOnUiThread { (dialog as ComponentDialog).onBackPressed() }
        rule.waitForIdle()
    }

    /** a tap on the dimmed area ABOVE the card — inside the dialog's own window */
    private fun tapOutside() {
        rule.onAllNodes(isRoot())[1].performTouchInput { click(Offset(center.x, 3f)) }
        rule.waitForIdle()
    }

    private fun assertOnlyOneWindow() =
        assertEquals(1, rule.onAllNodes(isRoot()).fetchSemanticsNodes().size)

    private fun assertPinned(closeTag: String) {
        save.assertIsDisplayed()
        cancel.assertIsDisplayed()
        val pinned = save.fetchSemanticsNode().boundsInRoot
        assertTrue("the bar sits inside the screen ($pinned)", pinned.bottom < 891f && pinned.top > 0f)
        rule.onNodeWithTag(closeTag).assertIsDisplayed()

        // neither Back nor a tap outside closes the editor
        backOnDialog()
        save.assertIsDisplayed()
        tapOutside()
        save.assertIsDisplayed()
    }

    private fun closed() {
        save.assertDoesNotExist()
        assertOnlyOneWindow()
    }

    // ------------------------------------------------------------------
    // 1. the task card editor
    // ------------------------------------------------------------------

    private fun openTasks(): Pair<AppStore, androidx.compose.runtime.MutableState<Boolean>> {
        val store = store()
        val open = mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides Strings.forLang("ar"),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalFsEnv provides env()
            ) {
                Box(Modifier.fillMaxSize())
                if (open.value) TaskEditorModal(
                    base = Task(id = "t1", title = ""),
                    isNew = true,
                    store = store,
                    env = env(),
                    onDismiss = { open.value = false }
                )
            }
        }
        rule.waitForIdle()
        return store to open
    }

    @Test
    fun `task editor - Save and Cancel stay pinned, only they or the X close it, Save still saves`() {
        val (store, open) = openTasks()
        assertPinned("taskEditorClose")

        cancel.performClick()
        rule.waitForIdle()
        closed()

        rule.runOnUiThread { open.value = true }
        rule.waitForIdle()
        rule.onNodeWithTag("taskEditorClose").performClick()
        rule.waitForIdle()
        closed()

        rule.runOnUiThread { open.value = true }
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("مهمة جديدة")
        save.performClick()
        rule.waitUntil(5_000) { store.state.value.tasks.any { it.title == "مهمة جديدة" } }
        closed()
    }

    // ------------------------------------------------------------------
    // 2. the achievement-path plan editor
    // ------------------------------------------------------------------

    private fun openPlans(): AppStore {
        val store = store()
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides Strings.forLang("ar"),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalFsEnv provides env()
            ) {
                TracksScreen(state = store.state.value, store = store, env = env())
            }
        }
        rule.waitForIdle()
        rule.onAllNodesWithText(t.getValue("addPlan")).onFirst().performClick()
        rule.waitForIdle()
        return store
    }

    @Test
    fun `plan editor - Save and Cancel stay pinned, only they or the X close it, Save still saves`() {
        val store = openPlans()
        assertPinned("planEditorClose")

        cancel.performClick()
        rule.waitForIdle()
        closed()

        rule.onAllNodesWithText(t.getValue("addPlan")).onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("planEditorClose").performClick()
        rule.waitForIdle()
        closed()

        rule.onAllNodesWithText(t.getValue("addPlan")).onFirst().performClick()
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("مسار جديد")
        save.performClick()
        rule.waitUntil(5_000) { store.state.value.plans.any { it.name == "مسار جديد" } }
        closed()
    }

    // ------------------------------------------------------------------
    // 3. the judgment-island quote editor (a short screen: the bar must fit)
    // ------------------------------------------------------------------

    @Test
    @Config(qualifiers = "w411dp-h640dp-mdpi")
    fun `quote editor - Save and Cancel stay pinned, only they or the X close it, Save still saves`() {
        val open = mutableStateOf(true)
        val saved = ArrayList<String>()
        rule.setContent {
            CompositionLocalProvider(
                LocalT provides Strings.forLang("ar"),
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalFsEnv provides env()
            ) {
                Box(Modifier.fillMaxSize())
                if (open.value) QuoteEditorModal(
                    initial = null,
                    initialPaint = PaintSpec(),
                    onSave = { text, _ -> saved += text; open.value = false },
                    onPaintChangeOnly = {},
                    onDismiss = { open.value = false }
                )
            }
        }
        rule.waitForIdle()

        save.assertIsDisplayed()
        cancel.assertIsDisplayed()
        val pinned = save.fetchSemanticsNode().boundsInRoot
        assertTrue("the bar sits inside the short screen ($pinned)", pinned.bottom < 640f)
        rule.onNodeWithTag("quoteEditorClose").assertIsDisplayed()

        backOnDialog()
        save.assertIsDisplayed()
        tapOutside()
        save.assertIsDisplayed()

        cancel.performClick()
        rule.waitForIdle()
        closed()

        rule.runOnUiThread { open.value = true }
        rule.waitForIdle()
        rule.onNodeWithTag("quoteEditorClose").performClick()
        rule.waitForIdle()
        closed()

        rule.runOnUiThread { open.value = true }
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("حكمة جديدة")
        save.performClick()
        rule.waitForIdle()
        closed()
        assertEquals(listOf("حكمة جديدة"), saved)
    }
}
