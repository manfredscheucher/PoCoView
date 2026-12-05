package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.Pt
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A canvas context menu open while the panels switch (landscape, portrait, scrolled columns; a window
 * resize across the switch): the menu closes cleanly (once "RootNodeOwner is already disposed").
 * Ported from ArrView's MenuLayoutSwitchUiTest.
 */
@OptIn(ExperimentalTestApi::class)
class MenuLayoutSwitchUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply {
        loadPoints("t", listOf(Pt(0, 0), Pt(100, 0), Pt(0, 100), Pt(60, 70)))
    }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    /** The app's width: narrow enough for portrait or wide enough for landscape (as a window resize). */
    private var width by mutableStateOf(1200.dp)

    private fun ComposeUiTest.start(s: AppState, view: ViewTransform) {
        setContent { Box(Modifier.width(width).fillMaxHeight()) { App(s, DialogKind.NONE, initialView = view) } }
        waitUntil(timeoutMillis = 10_000) { view.fittedRequest == s.fitRequest }
    }

    /**
     * For every width in [widths] (each one across a layout switch): opens a menu with [open], whose
     * entry [entry] shows, resizes, and checks that the menu is gone and a new one opens.
     */
    private fun ComposeUiTest.switchWithMenu(widths: List<Dp>, entry: String, switched: (Dp) -> Unit = {}, open: () -> Unit) {
        for (w in widths) {
            open()
            onNodeWithText(entry).assertExists()
            width = w
            waitForIdle()
            switched(w)
            onNodeWithText(entry).assertDoesNotExist()
            // the canvas works on: a new menu opens
            open()
            onNodeWithText(entry).assertExists()
            // closed by Escape, or by a click outside (the canvas corner, away from the menu)
            if (w == widths.first()) onNodeWithTag("canvas-menu").performKeyInput { pressKey(Key.Escape) }
            else onNodeWithTag("canvas").performMouseInput { click(topRight + Offset(-5f, 5f)) }
            waitForIdle()
            onNodeWithText(entry).assertDoesNotExist()
        }
    }

    @Test
    fun afterEscapeTheShortcutsWorkAgain() = runDesktopComposeUiTest(1200, 800) {
        val s = state()
        val view = ViewTransform()
        start(s, view)
        onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(s.points[1])) }
        waitForIdle()
        onNodeWithTag("canvas-menu").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Point 1").assertDoesNotExist()
        // the focus is back on the canvas: L toggles the line arrangement
        val lines = s.showLines
        onNodeWithTag("menu-bar").performKeyInput { pressKey(Key.L) }
        waitForIdle()
        assertEquals(!lines, s.showLines)
    }

    @Test
    fun aPointMenuClosesCleanlyWhenTheLayoutSwitches() = runDesktopComposeUiTest(1200, 800) {
        val s = state()
        val view = ViewTransform()
        start(s, view)
        switchWithMenu(listOf(600.dp, 1200.dp), "Point 1") {
            onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(s.points[1])) }
            waitForIdle()
        }
    }

    @Test
    fun anAddPointMenuClosesCleanlyWhenTheWidgetColumnsStartToScroll() = runDesktopComposeUiTest(1200, 800) {
        val s = state()
        val view = ViewTransform()
        s.layoutMode = LayoutMode.LANDSCAPE
        start(s, view)
        // two widgets (the default): below MIN_CANVAS + 2 MIN_COLUMN (840 dp) the columns scroll
        assertEquals(2, s.openWidgets.size)
        // (the columns really scroll at 800 dp: the canvas keeps its minimum width)
        val scrolled = { w: Dp -> assertEquals(w == 800.dp, view.size.width == 320, "scrolled columns at $w") }
        switchWithMenu(listOf(800.dp, 1200.dp), "Add point here", scrolled) {
            onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(Pt(30, 10))) }
            waitForIdle()
        }
    }
}
