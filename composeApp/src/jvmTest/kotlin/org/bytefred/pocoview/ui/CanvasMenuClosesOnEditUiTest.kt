package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.Pt
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The canvas context menu closes when the points change while it is open (undo, redo, an edit, an
 * operation): its point index or world position could otherwise hit a different point or cell.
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
