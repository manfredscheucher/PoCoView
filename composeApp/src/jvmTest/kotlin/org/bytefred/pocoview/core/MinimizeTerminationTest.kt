package org.bytefred.pocoview.core

import kotlinx.coroutines.runBlocking
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Regression: on a convex 4-gon even + halve reaches the unit square, where moving to even and
 * halving gives the same bits again; the loop never ended (pyotlib2 too, fixed there in 3af7833).
 */
class MinimizeTerminationTest {
    @Test
    fun evenHalveEndsOnTheConvexQuadrilateral() {
        val start = listOf(Pt(0, 0), Pt(100_000, 0), Pt(0, 100_000), Pt(60_000, 70_000))
        for (seed in 1..10) {
            // the loop does not suspend: a daemon thread, so a hang fails the test instead of blocking it
            val result = CompletableFuture<List<Pt>>()
            thread(isDaemon = true) {
                runCatching { runBlocking { minimizeCoords(start, rnd = Random(seed)) } }
                    .fold(result::complete, result::completeExceptionally)
            }
            val r = result.get(5, TimeUnit.SECONDS)
            assertEquals(orderTypeSignature(start), orderTypeSignature(r), "seed $seed")
            assertTrue(bitsOf(r) <= 1, "seed $seed, bits ${bitsOf(r)}: $r")
        }
    }
}
