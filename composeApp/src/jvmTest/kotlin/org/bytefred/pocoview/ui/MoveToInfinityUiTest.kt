package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import org.bytefred.pocoview.core.LambdaMatrix
import org.bytefred.pocoview.core.Pt
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Move to infinity" in the point context menu: only for convex hull vertices, one undo step, the view refits. */
@OptIn(ExperimentalTestApi::class)
class MoveToInfinityUiTest {
    /** A triangle with point 3 inside. */
    private val set = listOf(Pt(0, 0), Pt(100, 0), Pt(0, 100), Pt(20, 30), Pt(70, 10))

    private fun state(p: List<Pt> = set) = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply { loadPoints("t", p) }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.menuOf(s: AppState, i: Int): ViewTransform {
        val view = ViewTransform()
        setContent { PointCanvas(s, view, Modifier.size(400.dp)) }
        waitForIdle()
        onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(s.points[i])) }
        waitForIdle()
        onNodeWithText("Point $i").assertExists()
        return view
    }

    @Test
    fun aHullVertexMovesThroughInfinityAndUndoBringsItBack() = runComposeUiTest {
        val s = state()
        val view = menuOf(s, 0)
        val fits = s.fitRequest
        onNodeWithText("Move to infinity").assertIsEnabled().performClick()
        waitForIdle()
        // the menu is closed, the triples with point 0 flipped, the view refits
        onNodeWithText("Point 0").assertDoesNotExist()
        assertEquals(LambdaMatrix.of(set).flipPoint(0), LambdaMatrix.of(s.points))
        assertTrue(s.fitRequest > fits)
        // undo and redo refit too: the other set can lie far outside the refitted view
        val moved = s.fitRequest
        runOnIdle { s.undo() }
        assertEquals(set, s.points)
        assertTrue(s.fitRequest > moved)
        waitForIdle()
        assertTrue(s.points.all { view.toScreen(it).x in 0f..400f * density.density }, "undo: points in view")
        val undone = s.fitRequest
        runOnIdle { s.redo() }
        assertEquals(LambdaMatrix.of(set).flipPoint(0), LambdaMatrix.of(s.points))
        assertTrue(s.fitRequest > undone)
        waitForIdle()
        assertTrue(s.points.all { view.toScreen(it).x in 0f..400f * density.density }, "redo: points in view")
    }

    @Test
    fun anInteriorPointShowsTheEntryDisabledWithTheReason() = runComposeUiTest {
        val s = state()
        menuOf(s, 3)
        onNodeWithText("Move to infinity (not on the convex hull)").assertIsNotEnabled().performClick()
        assertEquals(set, s.points)
    }

    @Test
    fun aSetNotInGeneralPositionShowsTheEntryDisabled() = runComposeUiTest {
        val s = state(set + Pt(50, 50))
        menuOf(s, 0)
        onNodeWithText("Move to infinity (not in general position)").assertIsNotEnabled()
    }
}
