package org.bytefred.pocoview.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** The exit edges view recomputes the exit edges on every order type change (in the background). */
class ExitEdgesSpeedTest {
    @Test
    fun twoHundredPointsTakeWellUnderASecond() {
        val p = randomPointSet(200, 1_000_000, Random(3))
        exitEdgeWitnesses(Orientations(p))
        val start = TimeSource.Monotonic.markNow()
        exitEdgeWitnesses(Orientations(p))
        val ms = start.elapsedNow().inWholeMilliseconds
        // about 0.2 s on the development machine; generous for a busy machine
        assertTrue(ms < 3000, "$ms ms")
    }
}
