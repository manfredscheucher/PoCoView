package org.bytefred.pocoview.core

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FamiliesTest {
    @Test
    fun hortonSizeRoundsUpToPowerOfTwo() {
        assertEquals(1, HortonFamily.size(1))
        assertEquals(2, HortonFamily.size(2))
        assertEquals(4, HortonFamily.size(3))
        assertEquals(32, HortonFamily.size(17))
        assertEquals(64, HortonFamily.size(64))
        for (n in listOf(1, 3, 5, 16, 33)) assertEquals(HortonFamily.size(n), HortonFamily.generate(n).size)
        assertFailsWith<IllegalArgumentException> { HortonFamily.size(0) }
    }

    @Test
    fun hortonMaxSize() {
        assertEquals(HORTON_MAX, HortonFamily.maxN)
        val h = HortonFamily.generate(HORTON_MAX)
        assertTrue(h.all { it.inRange() })
        assertEquals(h.size, h.toSet().size)
        assertFailsWith<IllegalArgumentException> { HortonFamily.generate(HORTON_MAX + 1) }
        // the constant maxN is the largest that fits
        assertEquals(null, HortonFamily.double(h))
    }

    @Test
    fun hortonSetsHaveNo7Holes() = runTest {
        for (n in listOf(8, 16, 32, 64)) {
            val h = HortonFamily.generate(n)
            assertTrue(isGeneralPosition(h), "n=$n general position")
            if (n >= 32) assertEquals(0L, PolygonProperty(7, emptyOnly = true).evaluate(h, null, false, Ticker()).count, "n=$n")
        }
        // H(64) is the largest one checked here; the larger ones are at least in general position
        assertTrue(isGeneralPosition(HortonFamily.generate(HORTON_MAX)))
    }

    @Test
    fun squaredHortonSizeRoundsUpToSquare() {
        assertEquals(4, SquaredHortonFamily.size(1))
        assertEquals(4, SquaredHortonFamily.size(4))
        assertEquals(9, SquaredHortonFamily.size(5))
        assertEquals(16, SquaredHortonFamily.size(16))
        assertEquals(25, SquaredHortonFamily.size(17))
        assertEquals(SQUARED_HORTON_MAX, SquaredHortonFamily.maxN)
        for (n in listOf(1, 5, 16, 30, SQUARED_HORTON_MAX)) {
            val p = SquaredHortonFamily.generate(n)
            assertEquals(SquaredHortonFamily.size(n), p.size)
            assertTrue(p.all { it.inRange() })
            assertEquals(p, SquaredHortonFamily.generate(n), "fixed seed")
        }
        assertFailsWith<IllegalArgumentException> { SquaredHortonFamily.generate(SQUARED_HORTON_MAX + 1) }
        assertFailsWith<IllegalArgumentException> { SquaredHortonFamily.size(0) }
    }

    /**
     * Bárány-Valtr, Observation 2: non-collinear grid triples keep their orientation, triples on a non-vertical
     * grid line take it from H, on a vertical line from T(H'); and H, H' are Horton sets (their definition).
     */
    @Test
    fun squaredHortonFollowsObservation2() {
        for (side in 2..8) {
            val p = SquaredHortonFamily.generate(side * side)
            assertTrue(isGeneralPosition(p), "side=$side general position")
            // p[k * side + l] corresponds to grid point (k, l); h_k ~ (k, y(k, 0)), T(h'_l) ~ (x(0, l), l), axes scaled
            val h = List(side) { Pt(it.toLong(), p[it * side].y) }
            val th = List(side) { Pt(p[it].x, it.toLong()) }
            assertTrue(isHorton(h), "side=$side H")
            assertTrue(isHorton(th.map { Pt(it.y, it.x) }), "side=$side H'")
            val grid = List(side * side) { Pt((it / side).toLong(), (it % side).toLong()) }
            for (a in grid.indices) for (b in a + 1 until grid.size) for (c in b + 1 until grid.size) {
                val o = orient(grid[a], grid[b], grid[c])
                val expected = when {
                    o != 0 -> o
                    grid[a].x == grid[b].x -> orient(th[a % side], th[b % side], th[c % side])
                    else -> orient(h[a / side], h[b / side], h[c / side])
                }
                assertEquals(expected, orient(p[a], p[b], p[c]), "side=$side triple $a $b $c")
            }
        }
    }

    /**
     * No 7-hole; the hole counts satisfy the two f-vector relations the paper uses (Edelman-Reiner, Ahrens et al.).
     * The paper's counts are asymptotic only, so the 3- to 6-hole counts are pinned as regression values.
     */
    @Test
    fun squaredHortonHoles() = runTest {
        val expected = mapOf(
            16 to listOf(240L, 195L, 68L, 8L, 0L),
            36 to listOf(1592L, 1562L, 669L, 104L, 0L),
            SQUARED_HORTON_MAX to listOf(5560L, 5815L, 2648L, 440L, 0L),
        )
        for ((n, holes) in expected) {
            val p = SquaredHortonFamily.generate(n)
            val f = (3..7).map { PolygonProperty(it, emptyOnly = true).evaluate(p, null, false, Ticker()).count }
            assertEquals(holes, f, "n=$n 3- to 7-holes")
            val f1 = n.toLong()
            val f2 = f1 * (f1 - 1) / 2
            assertEquals(1L, f1 - f2 + f[0] - f[1] + f[2] - f[3], "n=$n Euler")
            val interior = n - convexHull(p).size
            assertEquals(interior.toLong(), f1 - 2 * f2 + 3 * f[0] - 4 * f[1] + 5 * f[2] - 6 * f[3], "n=$n Ahrens et al.")
        }
    }

    /** Horton as defined by Bárány-Valtr: for j = 2, 4, 8, ... and i < j/2, H_{i,j} lies far below or far above H_{i+j/2,j}. */
    private fun isHorton(h: List<Pt>): Boolean {
        fun farBelow(low: List<Pt>, high: List<Pt>) =
            low.indices.all { a -> (a + 1 until low.size).all { b -> high.all { orient(low[a], low[b], it) > 0 } } } &&
                high.indices.all { a -> (a + 1 until high.size).all { b -> low.all { orient(high[a], high[b], it) < 0 } } }
        var j = 2
        while (j / 2 < h.size) {
            for (i in 0 until j / 2) {
                val first = h.filterIndexed { k, _ -> k % j == i }
                val second = h.filterIndexed { k, _ -> k % j == i + j / 2 }
                if (!farBelow(first, second) && !farBelow(second, first)) return false
            }
            j *= 2
        }
        return true
    }

    @Test
    fun convexPositionOnMomentCurve() = runTest {
        assertEquals(listOf(Pt(0, 0), Pt(1, 1), Pt(2, 4), Pt(3, 9)), ConvexFamily.generate(4))
        assertEquals(10, ConvexFamily.size(10))
        assertEquals(10, convexHull(ConvexFamily.generate(10)).size)
        val max = ConvexFamily.maxN
        assertTrue((max - 1).toLong() * (max - 1) <= COORD_LIMIT && max.toLong() * max > COORD_LIMIT)
        assertTrue(ConvexFamily.generate(max).all { it.inRange() })
        assertFailsWith<IllegalArgumentException> { ConvexFamily.generate(max + 1) }
        assertFailsWith<IllegalArgumentException> { ConvexFamily.generate(0) }
    }

    @Test
    fun familiesHaveReferences() {
        assertEquals(listOf("convex", "horton", "squared-horton"), FAMILIES.map { it.id })
        assertTrue(FAMILIES.all { it.references.isNotEmpty() && it.name.isNotBlank() && it.description?.isNotBlank() != false })
    }

    private companion object {
        const val HORTON_MAX = 256
        const val SQUARED_HORTON_MAX = 64
    }
}
