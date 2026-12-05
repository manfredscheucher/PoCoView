package org.bytefred.pocoview.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Projective classes, encodings and "Move to infinity" (ports of pyotlib2 projective_class.py,
 * small_lambda.py and point_rotation.py). Reference values from pyotlib2:
 * scripts/probe/projective_reference.py.
 */
class ProjectiveClassTest {
    private fun pts(vararg c: Int) = c.toList().chunked(2).map { Pt(it[0].toLong(), it[1].toLong()) }

    private fun matrix(rows: String): LambdaMatrix {
        val r = rows.split(",").map { row -> row.trim().split(" ").map { it.toInt() } }
        return LambdaMatrix(r.size, r.flatten().toIntArray())
    }

    private val seven = pts(0, 0, 13, 2, 21, 11, 15, 20, 4, 17, 8, 9, 12, 7)
    private val triangleTwoInside = pts(0, 0, 20, 0, 8, 18, 7, 5, 11, 8)
    private val horton8 = pts(0, 0, 1, 1, 2, 10, 3, 11, 4, 3, 5, 4, 6, 13, 7, 14)

    /** pyotlib2 `unify --projective` over the bundled order type files: 1, 1, 1, 4, 11 classes. */
    @Test
    fun classesOfTheBundledOrderTypesMatchPyotlib2() = runTest {
        val expected = mapOf(
            3 to listOf(0), 4 to listOf(0), 5 to listOf(0), 6 to listOf(0, 1, 2, 7),
            7 to listOf(0, 1, 2, 3, 5, 6, 7, 8, 11, 15, 31),
        )
        for (f in loadExamples().orderTypes) {
            val ots = f.sets.map { LambdaMatrix.of(it) }
            val reps = projectiveClassRepresenters(ots)
            val lexMins = ots.map { it.lexMin().matrix }
            assertEquals(expected[f.n], reps.map { lexMins.indexOf(it) }, "n = ${f.n}")
        }
    }

    /** The representatives bundled in index.json are the ones computed here, and Load labels them canonically. */
    @Test
    fun bundledProjectiveClassesAreCorrect() = runTest {
        for (f in loadExamples().projectiveClasses) {
            val ots = f.sets.map { LambdaMatrix.of(it) }
            val reps = projectiveClassRepresenters(ots)
            val lexMins = ots.map { it.lexMin().matrix }
            assertEquals(reps.map { lexMins.indexOf(it) + 1 }, f.representatives, "n = ${f.n}")
            assertEquals(reps, f.classSets().map { LambdaMatrix.of(it) })
            for (p in f.classSets()) assertEquals(1, Encoding.entries.map { encode(p, it) }.distinct().size)
        }
    }

    @Test
    fun representersOfSixPointsMatchPyotlib2() = runTest {
        val six = loadExamples().orderTypes.first { it.n == 6 }
        val reps = projectiveClassRepresenters(six.sets.map { LambdaMatrix.of(it) })
        assertEquals(
            listOf(
                "0 0 1 2 3 4,4 0 0 1 2 3,3 4 0 0 1 2,2 3 4 0 0 1,1 2 3 4 0 0,0 1 2 3 4 0",
                "0 0 1 2 3 4,4 0 0 1 2 3,3 4 0 0 1 2,2 3 4 0 1 0,1 2 3 3 0 1,0 1 2 4 3 0",
                "0 0 1 2 3 4,4 0 0 1 2 3,3 4 0 0 2 1,2 3 4 0 1 0,1 2 2 3 0 2,0 1 3 4 2 0",
                "0 0 1 2 3 4,4 0 0 2 1 3,3 4 0 2 0 1,2 2 2 0 2 2,1 3 4 2 0 0,0 1 3 2 4 0",
            ).map(::matrix),
            reps,
        )
    }

    @Test
    fun encodingsMatchPyotlib2() = runTest {
        val cases = listOf(
            Triple(seven, listOf("++++++++++-----++++++++--++++++++++", "----------------------+--+++++-+---", "------------------------+----++++++"), 8),
            Triple(triangleTwoInside, listOf("+++--+++-+", "-------+++", "----------"), 3),
            Triple(
                horton8,
                listOf(
                    "++--++---------+++++----------+++++-----++++++++++++++--",
                    "------------------------------------++-------+-----+--++",
                    "----------------------------------------+----++----+--++",
                ),
                17,
            ),
        )
        for ((p, want, size) in cases) {
            assertEquals(want, Encoding.entries.map { encode(p, it) })
            assertEquals(size, ProjectiveClass.of(LambdaMatrix.of(p)).size)
        }
    }

    @Test
    fun chirotopeFromTheMatrixIsTheChirotopeOfThePoints() {
        val rnd = Random(3)
        repeat(30) {
            val p = randomPointSet(3 + rnd.nextInt(12), 1000, rnd)
            assertEquals(chirotopeOf(p), LambdaMatrix.of(p).chirotope())
        }
    }

    /** Two different order types of one class have the same projective class encoding. */
    @Test
    fun differentOrderTypesOfOneClassShareTheEncoding() = runTest {
        val moved = moveToInfinity(seven, 0)!!
        assertNotEquals(encode(seven, Encoding.ORDER_TYPE), encode(moved, Encoding.ORDER_TYPE))
        assertEquals(encode(seven, Encoding.PROJECTIVE_CLASS), encode(moved, Encoding.PROJECTIVE_CLASS))
    }

    @Test
    fun moveToInfinityFlipsExactlyTheTriplesOfThePoint() = runTest {
        val rnd = Random(7)
        for (trial in 0 until 40) {
            val p = randomPointSet(3 + rnd.nextInt(14), 1L shl (7 + rnd.nextInt(20)), rnd)
            val l = LambdaMatrix.of(p)
            val pc = ProjectiveClass.of(l).representer
            for (k in p.indices) {
                val r = moveToInfinity(p, k)
                if (k !in convexHull(p)) { assertNull(r, "interior point $k"); continue }
                r!!
                assertTrue(isGeneralPosition(r) && r.all { it.inRange() })
                assertEquals(l.flipPoint(k), LambdaMatrix.of(r), "trial $trial, point $k")
                assertEquals(pc, ProjectiveClass.of(LambdaMatrix.of(r)).representer)
                // the point is still a hull vertex: moving it again flips back to the original order type
                assertEquals(l, LambdaMatrix.of(moveToInfinity(r, k)!!))
            }
        }
    }

    /** Three points: the others' hull is a segment; the triangle turns the other way. */
    @Test
    fun moveToInfinityOfATriangle() {
        val t = pts(0, 0, 10, 0, 3, 7)
        for (k in 0..2) assertEquals(-orient(t[0], t[1], t[2]), moveToInfinity(t, k)!!.let { orient(it[0], it[1], it[2]) })
    }

    /** The compact chirotope reconstruction also for larger sets. */
    @Test
    fun chirotopeOfALargerSet() {
        val p = randomPointSet(60, 1L shl 20, Random(11))
        assertEquals(chirotopeOf(p), LambdaMatrix.of(p).chirotope())
    }

    @Test
    fun moveToInfinityKeepsColorsAndRefusesDegenerateSets() {
        val colored = seven.mapIndexed { i, q -> q.copy(color = if (i % 2 == 0) "red" else null) }
        assertEquals(colored.map { it.color }, moveToInfinity(colored, 0)!!.map { it.color })
        assertNull(moveToInfinity(pts(0, 0, 1, 1, 2, 2, 5, 0), 3))
        assertNull(moveToInfinity(pts(0, 0, 1, 0), 0))
    }
}
