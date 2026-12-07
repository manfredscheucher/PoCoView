package org.bytefred.pocoview.core

/** A literature reference; [url] may be null. */
data class Reference(val text: String, val url: String?)

/**
 * A family of point sets with a generator: the user enters n, the family produces
 * [size] (n) points, e.g. n rounded up to a valid size.
 */
interface PointSetFamily {
    val id: String
    val name: String
    /** One short line: what the sets are; null where the name says it all ("Convex position"). */
    val description: String?
    /** Background for experts, behind the info element with the [references] (null: none). */
    val details: String? get() = null
    val references: List<Reference>

    /** Largest n whose coordinates stay within [COORD_LIMIT]. */
    val maxN: Int

    /** Number of points [generate] produces for the requested [n]. */
    fun size(n: Int): Int

    /** @throws IllegalArgumentException if n < 1 or [size] (n) > [maxN]. */
    fun generate(n: Int): List<Pt>
}

/** How often a family generated a set: a test checks that choosing a family in Examples computes nothing. */
internal var familyGenerations = 0
    private set

/** Counts a [PointSetFamily.generate] call ([familyGenerations]). */
private fun <T> counted(points: T): T = points.also { familyGenerations++ }

/** The most basic first. */
val FAMILIES: List<PointSetFamily> = listOf(ConvexFamily, HortonFamily, SquaredHortonFamily)

/**
 * Horton sets: H(1) = {(0,0)}; H(2m) = {(2x, y)} ∪ {(2x+1, y + d_m)} for (x, y) in H(m), with d_m
 * the smallest power of 2 such that the odd part lies above every line through two even points and
 * the even part below every line through two odd points (checked exactly). No empty convex 7-gon.
 */
object HortonFamily : PointSetFamily {
    override val id = "horton"
    override val name = "Horton set"
    override val description: String? = "No empty convex 7-gon (7-hole). n is rounded up to a power of 2."
    override val references = listOf(
        Reference("J. D. Horton, Sets with no empty convex 7-gons, Canad. Math. Bull. 26 (1983) 482-484", null),
        Reference("I. Bárány, Z. Füredi, Empty simplices in Euclidean space, Canad. Math. Bull. 30 (1987) 436-445", null),
        Reference(
            "O. Devillers, F. Hurtado, G. Károlyi, C. Seara, Chromatic variants of the Erdős-Szekeres theorem on points in convex position, Comput. Geom. 26(3) (2003) 193-208",
            null,
        ),
    )

    /**
     * Largest power of 2 whose Horton set fits into [COORD_LIMIT] (H(512) does not, FamiliesTest checks
     * both). A constant: choosing the family in Examples must not compute the sets.
     */
    override val maxN: Int = 256

    /** H(1), H(2), H(4), ..., built on demand by [generate] only. */
    private val levels = arrayListOf(listOf(Pt(0, 0)))

    override fun size(n: Int): Int {
        require(n >= 1) { "n must be at least 1" }
        var s = 1
        while (s < n) s *= 2
        return s
    }

    override fun generate(n: Int): List<Pt> {
        val s = size(n)
        require(s <= maxN) { "Horton sets are available up to n = $maxN (coordinates within ±$COORD_LIMIT); $s requested" }
        while (levels.last().size < s) levels.add(double(levels.last()) ?: error("H(${2 * levels.last().size}) does not fit"))
        return counted(levels.first { it.size == s })
    }

    /** H(2m) from H(m), or null if the coordinates would exceed [COORD_LIMIT]. */
    internal fun double(h: List<Pt>): List<Pt>? {
        val even = h.map { Pt(2 * it.x, it.y) }
        val maxY = h.maxOf { it.y }
        var d = 1L
        while (maxY + d <= COORD_LIMIT) {
            val odd = h.map { Pt(2 * it.x + 1, it.y + d) }
            if (allSides(even, odd, 1) && allSides(odd, even, -1)) {
                // x order: 0, 1, 2, ...
                return List(2 * h.size) { if (it % 2 == 0) even[it / 2] else odd[it / 2] }
            }
            d *= 2
        }
        return null
    }

    /** Every point of [q] lies on side [sign] (+1 above, -1 below) of every line through two points of [line]. */
    private fun allSides(line: List<Pt>, q: List<Pt>, sign: Int): Boolean {
        // the points of each part are sorted by x, so a = line[i], b = line[j], i < j, goes left to right
        for (i in line.indices) for (j in i + 1 until line.size) for (c in q)
            if (orient(line[i], line[j], c) != sign) return false
        return true
    }
}

/**
 * Squared Horton set Λ* of Bárány and Valtr (2004, Section 2), built on Valtr's squared Horton set (1992):
 * with m = √n − 1 ≥ 1, L = ⌊log₂ m⌋, ε = 1/(10m), and random Horton sets H = {h_k = (k, ε Σ_{l=1}^{L} ±(m+1)^{-l})},
 * k = 0..m, and H' (same, with ε'), Λ* = H + T(H'), T(x, y) = (y, x). The sign at (m+1)^{-l} is + iff h_k lies
 * in the upper one of H_{i,2^l}, H_{i+2^{l-1},2^l}; which one is upper is chosen at random for every l, i.
 * The paper only needs ε' sufficiently small and gives 1/(20m(m+1)^{1+log₂ m}) as an example; here the
 * exponent is rounded up to ⌈log₂ m⌉ (smaller, and rational). Coordinates are scaled to integers by 1/ε' (m+1)^L.
 */
object SquaredHortonFamily : PointSetFamily {
    override val id = "squared-horton"
    override val name = "Squared Horton set"
    override val description: String? = "Few k-holes, no 7-hole. n is rounded up to a square (at least 4)."
    override val details =
        "A square grid perturbed by two random Horton sets. k-holes for k = 3 to 6: about 1.62n², 1.94n², " +
            "1.02n², 0.2n² for large n. The random choices use a fixed seed, so the same n always gives the same set."
    override val references = listOf(
        Reference("I. Bárány, P. Valtr, Planar point sets with a small number of empty convex polygons, Studia Sci. Math. Hungar. 41 (2004) 243-266", null),
        Reference("P. Valtr, Convex independent sets and 7-holes in restricted planar point sets, Discrete Comput. Geom. 7 (1992) 135-152", null),
    )

    override val maxN: Int = run {
        var m = 1
        while (fits(m + 1)) m++
        (m + 1) * (m + 1)
    }

    override fun size(n: Int): Int {
        require(n >= 1) { "n must be at least 1" }
        var s = 2
        while (s * s < n) s++
        return s * s
    }

    /** Points ordered by grid column k (x), then row l (y): index k * (m + 1) + l. */
    override fun generate(n: Int): List<Pt> {
        val s = size(n)
        require(s <= maxN) { "Squared Horton sets are available up to n = $maxN (coordinates within ±$COORD_LIMIT); $s requested" }
        var m = 1
        while ((m + 1) * (m + 1) < s) m++
        val coins = Coins(SEED + m)
        val hy = hortonOffsets(m, coins)
        val hx = hortonOffsets(m, coins)
        val unit = scale(m)
        val yFactor = 2 * pow(m + 1L, 1 + ceilLog2(m)) // ε / ε'
        return counted(List((m + 1) * (m + 1)) {
            val k = it / (m + 1)
            val l = it % (m + 1)
            Pt(unit * k + hx[l], unit * l + yFactor * hy[k])
        })
    }

    private const val SEED = 2004L

    /** SplitMix64, own code so the sets do not change with the Kotlin version (kotlin.random may change its algorithm). */
    private class Coins(private var state: Long) {
        fun next(): Boolean {
            state += -0x61c8864680b583ebL
            var z = state
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return (z xor (z ushr 31)) < 0
        }
    }

    /** ⌊log₂ m⌋ */
    private fun floorLog2(m: Int) = 31 - m.countLeadingZeroBits()

    /** ⌈log₂ m⌉ */
    private fun ceilLog2(m: Int) = if (m == 1) 0 else 32 - (m - 1).countLeadingZeroBits()

    private fun pow(b: Long, e: Int): Long {
        var r = 1L
        repeat(e) { r *= b }
        return r
    }

    /**
     * The grid unit, 1/ε' (m+1)^L with ε' = 1/(20m(m+1)^{1+⌈log₂ m⌉}), L = ⌊log₂ m⌋, the same on both axes (so the
     * set stays a square grid): ε' (m+1)^{-l} becomes (m+1)^{L-l}, and ε (m+1)^{-l} becomes ε/ε' (m+1)^{L-l}.
     */
    private fun scale(m: Int): Long = 20L * m * pow(m + 1L, 1 + ceilLog2(m) + floorLog2(m))

    /** The largest coordinate is m * scale + ε/ε' Σ (m+1)^{L-l} < (m + 1) * scale. */
    private fun fits(m: Int): Boolean = (m + 1).toLong() * scale(m) <= COORD_LIMIT

    /** Σ_{l=1}^{L} ±(m+1)^{L-l} of a random Horton set h_0..h_m (second coordinates over ε (m+1)^{-L}). */
    private fun hortonOffsets(m: Int, coins: Coins): LongArray {
        val levels = floorLog2(m)
        val res = LongArray(m + 1)
        for (l in 1..levels) {
            val half = 1 shl (l - 1)
            // upperIsSecond[i]: H_{i+2^{l-1},2^l} lies far above H_{i,2^l}
            val upperIsSecond = BooleanArray(half) { coins.next() }
            val unit = pow(m + 1L, levels - l)
            for (k in 0..m) {
                val inSecond = (k shr (l - 1)) and 1 == 1
                res[k] += if (inSecond == upperIsSecond[k % half]) unit else -unit
            }
        }
        return res
    }
}

/** Points in convex position on the moment curve (x, x^2), x = 0..n-1. */
object ConvexFamily : PointSetFamily {
    override val id = "convex"
    override val name = "Convex position"
    override val description: String? = null
    override val details = "On the parabola (x, x²), x = 0..n-1."
    override val references = listOf(
        Reference("P. Erdős, G. Szekeres, A combinatorial problem in geometry, Compositio Math. 2 (1935) 463-470", null),
    )

    /** Largest n with (n-1)^2 <= [COORD_LIMIT]. */
    override val maxN: Int = run {
        var x = 0L
        while ((x + 1) * (x + 1) <= COORD_LIMIT) x++
        (x + 1).toInt()
    }

    override fun size(n: Int): Int {
        require(n >= 1) { "n must be at least 1" }
        return n
    }

    override fun generate(n: Int): List<Pt> {
        require(size(n) <= maxN) { "Convex position (moment curve) is available up to n = $maxN (coordinates within ±$COORD_LIMIT); $n requested" }
        return counted(List(n) { Pt(it.toLong(), it.toLong() * it) })
    }
}
