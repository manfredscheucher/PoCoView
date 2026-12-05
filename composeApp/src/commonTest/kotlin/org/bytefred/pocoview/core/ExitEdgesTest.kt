package org.bytefred.pocoview.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * The exit edges of the exit edges view: pyotlib2 reference values, and the definition of the paper
 * "Minimal representations of order types by geometric graphs" (https://arxiv.org/abs/1908.05124).
 */
class ExitEdgesTest {
    private fun pts(vararg c: Int) = c.toList().chunked(2).map { Pt(it[0].toLong(), it[1].toLong()) }

    private fun ours(p: List<Pt>): Map<Pair<Int, Int>, List<Int>> =
        exitEdgeWitnesses(Orientations(p)).mapValues { it.value.sorted() }

    /** Reference values computed with pyotlib2 `filter_exit_edges` (scripts/probe/exit_edges_reference.py). */
    @Test
    fun matchPyotlib2() {
        assertEquals(
            mapOf((0 to 2) to listOf(1), (0 to 3) to listOf(4), (1 to 3) to listOf(2), (1 to 4) to listOf(0), (2 to 4) to listOf(3)),
            ours(pts(0, 0, 4, 0, 6, 3, 2, 6, -2, 3)),
        )
        assertEquals(
            mapOf((0 to 2) to listOf(1, 4), (0 to 3) to listOf(4), (1 to 3) to listOf(2, 4)),
            ours(pts(0, 0, 10, 0, 10, 10, 0, 10, 3, 4)),
        )
        assertEquals(
            mapOf((0 to 1) to listOf(3), (0 to 4) to listOf(3), (1 to 2) to listOf(4), (2 to 3) to listOf(4)),
            ours(pts(0, 0, 20, 0, 8, 18, 7, 5, 11, 8)),
        )
        assertEquals(
            mapOf(
                (0 to 2) to listOf(1, 6), (0 to 3) to listOf(4, 5), (1 to 3) to listOf(2, 6), (1 to 4) to listOf(5, 6),
                (2 to 4) to listOf(3), (2 to 5) to listOf(6),
            ),
            ours(pts(0, 0, 13, 2, 21, 11, 15, 20, 4, 17, 8, 9, 12, 7)),
        )
        assertEquals(
            mapOf(
                (0 to 3) to listOf(2), (0 to 5) to listOf(1, 4), (0 to 7) to listOf(1, 6), (2 to 4) to listOf(1),
                (2 to 7) to listOf(3, 6), (3 to 5) to listOf(6), (4 to 7) to listOf(5),
            ),
            ours(pts(0, 0, 1, 1, 2, 10, 3, 11, 4, 3, 5, 4, 6, 13, 7, 14)),
        )
    }

    /**
     * Definition 2 of the paper: ab is an exit edge with witness c iff no point p makes the line ap
     * separate b from c or the line bp separate a from c.
     */
    private fun byDefinition(p: List<Pt>): Map<Pair<Int, Int>, List<Int>> {
        fun separates(a: Int, q: Int, x: Int, y: Int) = orient(p[a], p[q], p[x]) * orient(p[a], p[q], p[y]) < 0
        val res = LinkedHashMap<Pair<Int, Int>, List<Int>>()
        for (a in p.indices) for (b in a + 1 until p.size) {
            val ws = p.indices.filter { c ->
                c != a && c != b && p.indices.none { q -> q != a && q != b && q != c && (separates(a, q, b, c) || separates(b, q, a, c)) }
            }
            if (ws.isNotEmpty()) res[a to b] = ws
        }
        return res
    }

    @Test
    fun matchTheDefinitionOfThePaperOnRandomSets() {
        val rnd = Random(7)
        repeat(30) { t ->
            val p = randomPointSet(4 + t % 12, 1000, rnd)
            assertEquals(byDefinition(p), ours(p), "set $t: $p")
        }
    }

    @Test
    fun largeSetsStayFast() {
        // the exit edges view recomputes them on every order type change (in the background)
        val p = randomPointSet(200, 1_000_000, Random(3))
        exitEdgeWitnesses(Orientations(p))
        val start = TimeSource.Monotonic.markNow()
        val e = exitEdgeWitnesses(Orientations(p))
        val ms = start.elapsedNow().inWholeMilliseconds
        println("exit edges of 200 points: ${e.size} edges in $ms ms")
        assertTrue(ms < 3000, "$ms ms")
    }
}
