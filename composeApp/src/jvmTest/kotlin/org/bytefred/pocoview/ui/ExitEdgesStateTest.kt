package org.bytefred.pocoview.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.bytefred.pocoview.core.Orientations
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.exitEdgeWitnesses
import org.bytefred.pocoview.core.orderTypeSignature
import org.bytefred.pocoview.core.randomPointSet
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** [AppState.exitEdges] always end up as the exit edges of the current points. */
class ExitEdgesStateTest {
    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun expected(p: List<Pt>) = exitEdgeWitnesses(Orientations(p)).keys.toList()

    private suspend fun AppState.awaitExitEdges() = withTimeout(10_000) {
        while (exitEdges != expected(points)) delay(20)
    }

    @Test
    fun aDragAcrossALineAndBackBeforeTheyAreComputed() = runBlocking {
        // more than 60 points: computed only after a short rest
        val s = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))
        s.loadPoints("t", randomPointSet(80, 1_000_000, Random(5)))
        s.changeExitEdgesOnly(true)
        s.awaitExitEdges()
        val start = s.points
        s.beginDrag(0)
        // far out (another order type) and back at once
        s.dragTo(0, Pt(5_000_000, 5_000_000))
        assertNotEquals(orderTypeSignature(start), orderTypeSignature(s.points))
        s.dragTo(0, start[0])
        assertEquals(start, s.points)
        delay(1000)
        assertEquals(expected(s.points), s.exitEdges)
    }

    @Test
    fun deleteAndUndoAtOnce() = runBlocking {
        val s = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))
        s.loadPoints("t", randomPointSet(80, 1_000_000, Random(6)))
        s.changeExitEdgesOnly(true)
        s.awaitExitEdges()
        s.deletePoint(3)
        s.undo()
        delay(1000)
        assertEquals(expected(s.points), s.exitEdges)
    }
}
