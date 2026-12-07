package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.EXAMPLES
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The cross-app UI conventions of 2026-12-06 (doc/GUI_SPEC.md): reference components and glyphs. */
@OptIn(ExperimentalTestApi::class)
class CrossAppConsistencyUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    @Test
    fun disabledEditEntriesSayWhy() = runComposeUiTest {
        val s = state()
        s.openMenu = "Edit"
        setContent { App(s, DialogKind.NONE) }
        onNodeWithText("Undo (nothing to undo)").assertIsNotEnabled()
        onNodeWithText("Redo (nothing to redo)").assertIsNotEnabled()
        onNodeWithText("Delete selected point (none selected)").assertIsNotEnabled()
        s.select(0)
        s.deleteSelected()
        s.select(0)
        waitForIdle()
        onNodeWithText("Undo").assertIsEnabled()
        onNodeWithText("Delete selected point").assertIsEnabled()
    }

    @Test
    fun viewMenuCheckMarksAreDrawn() = runComposeUiTest {
        val s = state()
        s.openMenu = "View"
        setContent { App(s, DialogKind.NONE) }
        // no "✓" glyph (missing in the web font): a drawn tick per checked toggle
        assertEquals(0, onAllNodesWithText("✓", substring = true).fetchSemanticsNodes().size)
        val checked = listOf(s.showLines, s.exitEdgesOnly, s.showLabels).count { it } + s.openWidgets.size + 1
        assertEquals(checked, onAllNodesWithContentDescription("Checked", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun widgetCloseIsADrawnCross() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.NONE) }
        assertEquals(0, onAllNodesWithText("x").fetchSemanticsNodes().size)
        onNodeWithTag("widget-close-PROPERTIES").performClick()
        waitForIdle()
        assertFalse(Widget.PROPERTIES in s.openWidgets)
    }

    @Test
    fun infoIconHasA32DpTarget() = runComposeUiTest {
        var open = false
        setContent { InfoIcon(open, { open = !open }, "i") }
        val b = onNodeWithTag("i").getUnclippedBoundsInRoot()
        assertEquals(INFO_TARGET, b.right - b.left)
        assertEquals(INFO_TARGET, b.bottom - b.top)
        onNodeWithTag("i").performClick()
        assertTrue(open)
    }

    @Test
    fun aLongNoticeIsNeverCut() = runComposeUiTest {
        val long = List(40) { "word" }.joinToString(" ")
        var width by mutableStateOf(700.dp)
        setContent { Box(Modifier.width(width)) { NoticeBar(Notice(long, {}), onClose = {}, onDontShowAgain = {}) } }
        // wide: no line limit (it used to be 2 lines and an ellipsis)
        val wide = onNodeWithTag("notice-text").getUnclippedBoundsInRoot()
        assertTrue(wide.bottom - wide.top > 60.dp, "${wide.bottom - wide.top}")
        // narrow (phone): the buttons go below the text
        width = 400.dp
        waitForIdle()
        val text = onNodeWithTag("notice-text").getUnclippedBoundsInRoot()
        assertTrue(onNodeWithTag("notice-close").getUnclippedBoundsInRoot().top >= text.bottom)
    }

    @Test
    fun examplesStartWithTheFamiliesAndDoNotRepeatN() = runComposeUiTest {
        setContent { App(state(), DialogKind.EXAMPLES) }
        val families = onNodeWithText("Families").getUnclippedBoundsInRoot()
        assertTrue(families.top < onNodeWithText("Database").getUnclippedBoundsInRoot().top)
        onNodeWithText("Families").performClick()
        waitForIdle()
        val convex = onNodeWithText("Convex position").getUnclippedBoundsInRoot()
        assertTrue(convex.top < onNodeWithText("Database").getUnclippedBoundsInRoot().top)
        // the "n = ..." tag says the size: the descriptions do not repeat it
        for (e in EXAMPLES.examples) assertFalse("${e.points.size} points" in e.description || "(${e.points.size})" in e.description, e.name)
    }

    @Test
    fun noFaviconRequest() {
        val html = File("src/jsMain/resources/index.html").readText()
        assertTrue("""<link rel="icon" href="data:,">""" in html)
    }
}
