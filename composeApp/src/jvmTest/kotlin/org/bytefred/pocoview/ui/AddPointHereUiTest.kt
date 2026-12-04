package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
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
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.orient
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The new point lies in the clicked cell: [after] is [before] (scaled by a power of 2) plus the
 * new point last, and the new point has the sign of the world position ([x], [y]) with every pair.
 */
fun assertAddedInClickedCell(before: List<Pt>, after: List<Pt>, x: Double, y: Double) {
    assertEquals(before.size + 1, after.size)
    val q = after.last()
    for (j in before.indices) for (k in j + 1 until before.size) {
        val a = before[j]
        val b = before[k]
        val d = (b.x - a.x).toDouble() * (y - a.y) - (b.y - a.y).toDouble() * (x - a.x)
        assertTrue(d != 0.0, "the click lies on the line through $j and $k")
        val want = if (d > 0) 1 else -1
        assertEquals(want, orient(after[j], after[k], q), "pair ($j, $k)")
    }
}

/** Tool modes are gone: a left click selects / drags / deselects, "Add point here" is in the context menu. */
@OptIn(ExperimentalTestApi::class)
class AddPointHereUiTest {
    private val quad = listOf(Pt(0, 0), Pt(100, 0), Pt(0, 100), Pt(60, 70))

    private fun state(p: List<Pt> = quad) = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply {
        loadPoints("t", p)
    }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.show(s: AppState, view: ViewTransform) {
        setContent { PointCanvas(s, view, Modifier.size(400.dp)) }
        waitForIdle()
    }

    /** Right-click at [at], "Add point here"; checks that the point lands in the clicked cell. */
    private fun ComposeUiTest.addHere(s: AppState, view: ViewTransform, at: Offset) {
        val before = s.points
        val x = view.worldX(at)
        val y = view.worldY(at)
        onNodeWithTag("canvas").performMouseInput { rightClick(at) }
        waitForIdle()
        // the menu has no point entries on empty space
        onNodeWithText("Delete").assertDoesNotExist()
        onNodeWithText("Add point here").performClick()
        waitForIdle()
        assertAddedInClickedCell(before, s.points, x, y)
        assertEquals(s.points.size - 1, s.selected)
    }

    private fun addsInTheClickedCell(refine: Boolean) = runComposeUiTest {
        val s = state()
        s.refineGrid = refine
        val view = ViewTransform()
        show(s, view)
        // several cells: outside the hull, inside the triangle, next to the inner point
        for (at in listOf(Offset(390f, 10f), Offset(60f, 330f), Offset(250f, 140f))) addHere(s, view, at)
        assertEquals(7, s.points.size)
    }

    @Test
    fun rightClickOnEmptySpaceAddsInTheClickedCell() = addsInTheClickedCell(refine = false)

    @Test
    fun rightClickOnEmptySpaceAddsInTheClickedCellWithRefineOn() = addsInTheClickedCell(refine = true)

    @Test
    fun aCellWithoutGridPointDoublesTheCoordinatesAndZoomsOut() = runComposeUiTest {
        // the open triangle has no lattice point inside: (0.6, 0.6) needs one doubling
        val triangle = listOf(Pt(0, 0), Pt(2, 0), Pt(0, 2))
        val s = state(triangle)
        assertTrue(!s.refineGrid)
        val view = ViewTransform()
        show(s, view)
        val scale = view.scale
        val at = Offset((view.ox + 0.6 * view.scale).toFloat(), (view.oy - 0.6 * view.scale).toFloat())
        addHere(s, view, at)
        assertEquals(listOf(Pt(0, 0), Pt(4, 0), Pt(0, 4), Pt(1, 1)), s.points)
        assertEquals(scale / 2, view.scale)
        // one undo step, back to the old coordinates
        s.undo()
        assertEquals(triangle, s.points)
    }

    @Test
    fun noRoomSaysSoAndChangesNothing() {
        val p = listOf(Pt(0, 0), Pt(2, 0), Pt(0, 2), Pt((1 shl 29) - 3, (1 shl 29) - 10))
        val s = state(p)
        assertEquals(0, s.addPointAt(0.6, 0.6))
        assertEquals(p, s.points)
        assertEquals(AppState.NO_ROOM, s.status?.text)
    }

    @Test
    fun undoRemovesTheAddedPoint() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        addHere(s, view, Offset(390f, 10f))
        s.undo()
        assertEquals(quad, s.points)
        s.redo()
        assertEquals(5, s.points.size)
    }

    @Test
    fun aLeftClickOnEmptySpaceNeverAddsAndDeselects() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        s.select(1)
        for (at in listOf(Offset(390f, 10f), Offset(60f, 330f), Offset(250f, 140f))) {
            onNodeWithTag("canvas").performMouseInput { click(at) }
            waitForIdle()
        }
        assertEquals(quad, s.points)
        assertNull(s.selected)
        onNodeWithText("Add point here").assertDoesNotExist()
    }

    @Test
    fun aDragStillMovesThePoint() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        val p3 = view.toScreen(s.points[3])
        onNodeWithTag("canvas").performTouchInput { down(p3); moveBy(Offset(-40f, 20f)); up() }
        waitForIdle()
        assertEquals(view.toWorld(p3 + Offset(-40f, 20f)), s.points[3])
        assertEquals(4, s.points.size)
    }

    @Test
    fun deleteViaThePointMenu() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(s.points[2])) }
        waitForIdle()
        onNodeWithText("Add point here").assertDoesNotExist()
        onNodeWithText("Delete").performClick()
        waitForIdle()
        assertEquals(quad.filterIndexed { j, _ -> j != 2 }, s.points)
    }

    @Test
    fun noToolModesAreLeftInTheSources() {
        val dirs = listOf("commonMain", "jvmMain", "jsMain").map { File("src/$it/kotlin") }
        for (d in dirs) assertTrue(d.isDirectory, d.absolutePath)
        val gone = Regex("""\bTool\.|enum class Tool\b|\.tool\b|ToolbarLabel\("Mode"\)|Tool\.entries""")
        val hits = dirs.flatMap { it.walk() }.filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().filter { gone.containsMatchIn(it) }.map { "${f.name}: $it" } }
        assertEquals(emptyList(), hits)
    }
}
