package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.Orientations
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.exitEdgeWitnesses
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Display "Exit edges only": the canvas shows the exit edges instead of the line arrangement, no adding there. */
@OptIn(ExperimentalTestApi::class)
class ExitEdgesViewUiTest {
    private val seven = listOf(Pt(0, 0), Pt(130, 20), Pt(210, 110), Pt(150, 200), Pt(40, 170), Pt(80, 90), Pt(120, 70))

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply { loadPoints("t", seven) }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.show(s: AppState, view: ViewTransform) {
        setContent { Box(Modifier.size(1000.dp, 700.dp)) { App(s, DialogKind.NONE, initialView = view) } }
        waitUntil(timeoutMillis = 10_000) { view.fittedRequest == s.fitRequest }
    }

    private fun expected(p: List<Pt>) = exitEdgeWitnesses(Orientations(p)).keys.toList()

    private fun ComposeUiTest.awaitExitEdges(s: AppState) {
        waitUntil(timeoutMillis = 10_000) { s.exitEdges == expected(s.points) }
    }

    /** Turns the view on in the View menu. */
    private fun ComposeUiTest.turnOn(s: AppState) {
        onNodeWithTag("menu-View").performClick()
        onNodeWithText(EXIT_EDGES_LABEL, substring = true).performClick()
        waitForIdle()
        assertTrue(s.exitEdgesOnly)
        awaitExitEdges(s)
    }

    /** Empty space: the center of a triangle of points, away from every point. */
    private fun empty(s: AppState, view: ViewTransform): Offset {
        val scr = s.points.map { view.toScreen(it) }
        return scr.indices.flatMap { i -> (i + 1 until scr.size).map { j -> (scr[0] + scr[i] + scr[j]) / 3f } }
            .first { c -> scr.all { (it - c).getDistance() > 30f } }
    }

    @Test
    fun theToggleShowsTheExitEdgesAndIsRemembered() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        assertTrue(s.exitEdges.isEmpty(), "nothing computed while off")
        turnOn(s)
        assertTrue(s.exitEdgesView)
        // the export draws them, too: one segment per exit edge in the lines group
        val svg = exportSvg(s)
        val linesGroup = svg.substringAfter("stroke-width=").substringBefore("</g>")
        assertEquals(s.exitEdges.size, Regex("<line ").findAll(linesGroup).count())
        // remembered like the other display settings, and reset by Reset to defaults
        s.saveDisplayPrefs()
        assertTrue(AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).exitEdgesOnly)
        runOnIdle { s.resetDisplay() }
        assertFalse(s.exitEdgesOnly)
        assertTrue(s.exitEdges.isEmpty())
        assertFalse(AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).exitEdgesOnly)
    }

    @Test
    fun theDisplayWidgetHasTheSwitchWithItsInfo() = runComposeUiTest {
        val s = state()
        runOnIdle { if (Widget.DISPLAY !in s.openWidgets) s.toggleWidget(Widget.DISPLAY) }
        val view = ViewTransform()
        show(s, view)
        onNodeWithTag("exitEdgesInfo").performClick()
        waitForIdle()
        onNodeWithText(EXIT_EDGES_INFO).assertExists()
    }

    @Test
    fun theExitEdgesFollowADragAcrossALineAndUndo() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        turnOn(s)
        val before = s.exitEdges
        // point 6 dragged far out: another order type
        val from = view.toScreen(s.points[6])
        onNodeWithTag("canvas").performTouchInput {
            down(from); moveBy(Offset(0f, 300f)); moveBy(Offset(-250f, 60f)); up()
        }
        waitForIdle()
        awaitExitEdges(s)
        assertNotEquals(before, s.exitEdges)
        runOnIdle { s.undo() }
        awaitExitEdges(s)
        assertEquals(before, s.exitEdges)
        // a deleted point: the edges of the smaller set
        runOnIdle { s.deletePoint(0) }
        awaitExitEdges(s)
        assertEquals(6, s.points.size)
    }

    @Test
    fun addPointHereExplainsOnceAndIsThenDisabled() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        turnOn(s)
        val before = s.points
        val at = empty(s, view)
        // first time: a dialog, no point
        onNodeWithTag("canvas").performMouseInput { rightClick(at) }
        waitForIdle()
        onNodeWithText("Add point here").performClick()
        waitForIdle()
        onNodeWithText("No adding in the exit edges view").assertExists()
        onNodeWithText("OK").performClick()
        waitForIdle()
        onNodeWithText("No adding in the exit edges view").assertDoesNotExist()
        assertEquals(before, s.points)
        assertFalse(s.exitAddNoticeOff)
        // again, now "Don't show again"
        onNodeWithTag("canvas").performMouseInput { rightClick(at) }
        waitForIdle()
        onNodeWithText("Add point here").performClick()
        waitForIdle()
        onNode(isToggleable() and hasAnySibling(hasText("Don't show again"))).performClick()
        onNodeWithText("OK").performClick()
        waitForIdle()
        assertTrue(s.exitAddNoticeOff)
        assertEquals("off", loadPref(EXIT_ADD_NOTICE_PREF))
        assertEquals(before, s.points)
        // from now on the entry is disabled: no dialog, no point
        onNodeWithTag("canvas").performMouseInput { rightClick(at) }
        waitForIdle()
        onNodeWithText("Add point here (not in the exit edges view)").assertIsNotEnabled().performClick()
        waitForIdle()
        onNodeWithText("No adding in the exit edges view").assertDoesNotExist()
        assertEquals(before, s.points)
        // remembered
        assertTrue(AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).exitAddNoticeOff)
    }

    @Test
    fun thePointMenuStaysAndAddingWorksWithTheViewOff() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        turnOn(s)
        onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(s.points[2])) }
        waitForIdle()
        onNodeWithText("Point 2").assertExists()
        onNodeWithText("Delete").performClick()
        waitForIdle()
        assertEquals(6, s.points.size)
        // with the view off, Add point here adds again
        runOnIdle { s.changeExitEdgesOnly(false) }
        val before = s.points
        val at = empty(s, view)
        onNodeWithTag("canvas").performMouseInput { rightClick(at) }
        waitForIdle()
        onNodeWithText("Add point here").performClick()
        waitForIdle()
        assertEquals(before.size + 1, s.points.size)
    }
}
