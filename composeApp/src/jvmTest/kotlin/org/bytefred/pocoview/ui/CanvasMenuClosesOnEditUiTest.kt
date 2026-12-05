package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.bytefred.pocoview.core.Pt
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * The canvas context menu closes on an edit while it is open (undo, redo, add, delete): its point
 * index could otherwise hit a different point. The steps of a running operation keep the point
 * numbers and the menu. Escape closes it.
 */
@OptIn(ExperimentalTestApi::class)
class CanvasMenuClosesOnEditUiTest {
    private val quad = listOf(Pt(0, 0), Pt(100, 0), Pt(0, 100), Pt(60, 70))

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply { loadPoints("t", quad) }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.show(s: AppState, view: ViewTransform) {
        setContent { PointCanvas(s, view, Modifier.size(400.dp)) }
        waitForIdle()
    }

    private fun ComposeUiTest.rightClickAt(view: ViewTransform, p: Pt) {
        onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(p)) }
        waitForIdle()
    }

    @Test
    fun undoWhileAPointMenuIsOpenClosesIt() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        // delete point 0, then open the menu of point 2 (the old point 3)
        rightClickAt(view, s.points[0])
        onNodeWithText("Delete").performClick()
        waitForIdle()
        rightClickAt(view, s.points[2])
        onNodeWithText("Point 2").assertExists()
        // undo brings point 0 back: index 2 is now another point
        runOnIdle { s.undo() }
        waitForIdle()
        onNodeWithText("Point 2").assertDoesNotExist()
        onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(quad, s.points)
    }

    @Test
    fun redoAndEditsWhileAPointMenuIsOpenCloseIt() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        runOnIdle { s.deletePoint(3); s.undo() }
        rightClickAt(view, s.points[1])
        onNodeWithText("Point 1").assertExists()
        runOnIdle { s.redo() }
        waitForIdle()
        onNodeWithText("Point 1").assertDoesNotExist()

        rightClickAt(view, s.points[1])
        onNodeWithText("Point 1").assertExists()
        runOnIdle { s.deletePoint(0) }
        waitForIdle()
        onNodeWithText("Point 1").assertDoesNotExist()
        onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(listOf(quad[1], quad[2]), s.points)
    }

    @Test
    fun anEditWhileTheAddPointMenuIsOpenClosesIt() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        rightClickAt(view, Pt(30, 10))
        onNodeWithText("Add point here").assertExists()
        runOnIdle { s.deletePoint(3) }
        waitForIdle()
        onNodeWithText("Add point here").assertDoesNotExist()
        assertEquals(quad.take(3), s.points)
    }

    /** A random set on a big grid: the minimizer shrinks it at once. */
    private fun bigState() = state().apply { randomSet(10, 1_000_000) }

    /** Runs the minimizer and waits until it has moved the points (keeping their number). */
    private fun ComposeUiTest.minimizeWithMenuOpen(s: AppState) {
        val before = s.points
        runOnIdle { s.minimize() }
        runBlocking { withTimeout(10_000) { s.awaitIdle() } }
        waitForIdle()
        assertNotEquals(before, s.points)
        assertEquals(before.size, s.points.size)
    }

    @Test
    fun anOptimizerStepKeepsThePointMenu() = runComposeUiTest {
        val s = bigState()
        val view = ViewTransform()
        show(s, view)
        rightClickAt(view, s.points[1])
        onNodeWithText("Point 1").assertExists()
        // the optimizer moves the points but keeps their numbers: the menu stays and works on point 1
        minimizeWithMenuOpen(s)
        onNodeWithText("Point 1").assertExists()
        val moved = s.points
        onNodeWithText("Delete").performClick()
        waitForIdle()
        assertEquals(moved.filterIndexed { j, _ -> j != 1 }, s.points)
    }

    @Test
    fun anOptimizerStepKeepsTheAddPointMenuAndItAddsAtTheMenuPositionAfterwards() = runComposeUiTest {
        val s = bigState()
        val view = ViewTransform()
        show(s, view)
        // empty space: the center of a triangle of points, away from every point
        val scr = s.points.map { view.toScreen(it) }
        val at = scr.indices.flatMap { i -> (i + 1 until scr.size).map { j -> (scr[0] + scr[i] + scr[j]) / 3f } }
            .first { c -> scr.all { (it - c).getDistance() > 20f } }
        onNodeWithTag("canvas").performMouseInput { rightClick(at) }
        waitForIdle()
        onNodeWithText("Add point here").assertExists()
        minimizeWithMenuOpen(s)
        val before = s.points
        // the cell under the menu is taken from the moved points
        val x = view.worldX(at)
        val y = view.worldY(at)
        onNodeWithText("Add point here").performClick()
        waitForIdle()
        assertAddedInClickedCell(before, s.points, x, y)
    }

    @Test
    fun escapeClosesThePointMenuAndTheAddPointMenu() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        rightClickAt(view, s.points[1])
        onNodeWithTag("canvas-menu").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Point 1").assertDoesNotExist()
        rightClickAt(view, Pt(30, 10))
        onNodeWithTag("canvas-menu").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Add point here").assertDoesNotExist()
        assertEquals(quad, s.points)
    }

    @Test
    fun selectingDoesNotCloseIt() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        rightClickAt(view, s.points[1])
        runOnIdle { s.select(2) }
        waitForIdle()
        // the points are the same: the menu stays and still works on point 1
        onNodeWithText("Delete").performClick()
        waitForIdle()
        assertEquals(listOf(quad[0], quad[2], quad[3]), s.points)
    }
}
