package org.bytefred.pocoview.core

/**
 * The lambda matrix of an order type (pyotlib2 `SmallLambda`, core/small_lambda.py): entry (i, j)
 * is the number of points strictly left of the directed line i -> j, stored row-major in [l].
 * Ordered row-major entry by entry, as pyotlib2 compares them (its byte comparison is the same as
 * long as every entry is below 256, i.e. n <= 257).
 */
class LambdaMatrix(val n: Int, val l: IntArray) : Comparable<LambdaMatrix> {
    operator fun get(i: Int, j: Int): Int = l[i * n + j]

    override fun compareTo(other: LambdaMatrix): Int {
        for (t in l.indices) if (l[t] != other.l[t]) return if (l[t] < other.l[t]) -1 else 1
        return 0
    }

    override fun equals(other: Any?) = other is LambdaMatrix && n == other.n && l.contentEquals(other.l)

    override fun hashCode() = l.contentHashCode()

    override fun toString() = (0 until n).joinToString("\n") { i -> (0 until n).joinToString(" ") { j -> "${this[i, j]}" } }

    /** The convex hull points: rows with an off-diagonal 0 (pyotlib2 `get_extremal_points`), ascending. */
    val extremalPoints: List<Int> by lazy {
        (0 until n).filter { i -> (0 until n).any { j -> j != i && this[i, j] == 0 } }
    }

    /** pyotlib2 `is_extremal_point`. */
    fun isExtremal(i: Int): Boolean = (0 until n).any { j -> j != i && (this[i, j] == 0 || this[i, j] == n - 2) }

    /**
     * [p0] first, the others sorted by angle around it (pyotlib2 `get_natural_labeling`); null if two
     * points have the same rank (p0 is not a valid start), where pyotlib2 leaves a None.
     */
    fun naturalLabeling(p0: Int): IntArray? {
        val lab = IntArray(n) { -1 }
        lab[0] = p0
        for (p in 0 until n) if (p != p0) lab[1 + this[p0, p]] = p
        return if (lab.any { it < 0 }) null else lab
    }

    /** Entry (i, j) is the old entry (lab[i], lab[j]) (pyotlib2 `relabeled`). */
    fun relabeled(lab: IntArray) = LambdaMatrix(n, IntArray(n * n) { t -> this[lab[t / n], lab[t % n]] })

    /** The mirror image: the transpose (pyotlib2 `mirrored`). */
    fun mirrored() = LambdaMatrix(n, IntArray(n * n) { t -> this[t % n, t / n] })

    /** pyotlib2 `_compare_labelings`: the two relabelings (each mirrored or not), compared entry by entry. */
    private fun compareLabelings(m1: Boolean, lab1: IntArray, m2: Boolean, lab2: IntArray): Int {
        for (i in 0 until n) for (j in 0 until n) {
            val a = if (m1) this[lab1[j], lab1[i]] else this[lab1[i], lab1[j]]
            val b = if (m2) this[lab2[j], lab2[i]] else this[lab2[i], lab2[j]]
            if (a < b) return -1
            if (a > b) return 1
        }
        return 0
    }

    /** The lex-min representative, the labeling and whether it is mirrored (pyotlib2 `get_lex_min`). */
    class LexMin(val matrix: LambdaMatrix, val labeling: IntArray, val mirrored: Boolean)

    /**
     * The lexicographically minimal relabeling over the natural labelings (each extremal point first,
     * the others by angle) and their mirror images (pyotlib2 `get_lex_min`): the order type's canonical form.
     */
    fun lexMin(): LexMin {
        var best: IntArray? = null
        var bestMir = false
        for (p0 in extremalPoints) {
            val lab = naturalLabeling(p0) ?: continue
            val rlab = IntArray(n) { i -> lab[(n - i) % n] }
            if (best == null || compareLabelings(false, lab, bestMir, best) < 0) { best = lab; bestMir = false }
            if (compareLabelings(true, rlab, bestMir, best) < 0) { best = rlab; bestMir = true }
        }
        checkNotNull(best) { "no valid natural labeling: degenerate order type?" }
        val r = relabeled(best)
        return LexMin(if (bestMir) r.mirrored() else r, best, bestMir)
    }

    /**
     * The order type after moving extremal point [k] through the line at infinity (pyotlib2
     * `flip_point`): every triple containing k changes its orientation.
     */
    fun flipPoint(k: Int): LambdaMatrix {
        require(isExtremal(k)) { "point $k is not extremal" }
        val r = IntArray(n * n)
        for (i in 0 until n) for (j in 0 until i) {
            val lij = this[i, j]
            if (i == k || j == k) {
                r[i * n + j] = (n - 2) - lij; r[j * n + i] = lij
            } else when (orientationFromMatrix(i, j, k)) {
                1 -> { r[i * n + j] = lij - 1; r[j * n + i] = (n - 1) - lij }
                -1 -> { r[i * n + j] = lij + 1; r[j * n + i] = (n - 3) - lij }
            }
        }
        return LambdaMatrix(n, r)
    }

    /** o(i, j, k) read from the matrix, k extremal (pyotlib2 `_orientation_from_matrix`). */
    private fun orientationFromMatrix(i: Int, j: Int, k: Int, m: IntArray = l): Int {
        if (k == i || i == j || j == k) return 0
        val lik = m[i * n + k]
        val ljk = m[j * n + k]
        if (lik < ljk) return 1
        if (lik > ljk) return -1
        throw IllegalStateException("ambiguous orientation for ($i, $j, $k)")
    }

    /**
     * The chirotope (pyotlib2 `to_big_lambda`, written as its blt text): one '+' or '-' per triple
     * a < b < c in lexicographic order. Reconstructed along the natural labeling of the first
     * extremal point, removing one point after the other.
     */
    fun chirotope(): String {
        val lab = naturalLabeling(extremalPoints[0]) ?: throw IllegalStateException("degenerate order type")
        // one sign per triple a < b < c (C(n,3) bytes, not n^3): pyotlib2 fills all six permutations
        val o = ByteArray(choose3(n))
        val tmp = l.copyOf()
        for (kIdx in 0 until n) {
            val pk = lab[kIdx]
            for (iIdx in kIdx + 1 until n) {
                val pi = lab[iIdx]
                for (jIdx in iIdx + 1 until n) {
                    val pj = lab[jIdx]
                    val v = orientationFromMatrix(pi, pj, pk, tmp)
                    if (v == 1) tmp[pi * n + pj]-- else if (v == -1) tmp[pj * n + pi]--
                    storeSorted(o, pi, pj, pk, v)
                }
            }
        }
        val sb = StringBuilder(o.size)
        for (a in 0 until n) for (b in a + 1 until n) for (c in b + 1 until n) sb.append(if (o[tripleIndex(a, b, c)] > 0) '+' else '-')
        return sb.toString()
    }

    companion object {
        /** The lambda matrix of a point set in general position. */
        fun of(p: List<Pt>) = LambdaMatrix(p.size, smallLambda(p).flatMap { it.asList() }.toIntArray())
    }
}

/**
 * The projective class of an order type (pyotlib2 `ProjectiveClass`, algorithms/projective_class.py):
 * all order types reached by moving extremal points through the line at infinity, found by a
 * breadth-first search over these flips, each order type kept as its lex-min form. A class has at
 * most C(n,2) + 1 members (the cells of the dual line arrangement).
 */
class ProjectiveClass private constructor(val members: List<LambdaMatrix>) {
    /** The lexicographically minimal order type of the class (pyotlib2 `representer`). */
    val representer: LambdaMatrix by lazy { members.min() }

    val size: Int get() = members.size

    companion object {
        /** The class of [start]; [ticker] lets a long search be canceled. */
        suspend fun of(start: LambdaMatrix, ticker: Ticker = Ticker()): ProjectiveClass {
            val first = start.lexMin().matrix
            val seen = LinkedHashSet<LambdaMatrix>()
            val queue = ArrayDeque<LambdaMatrix>()
            seen.add(first)
            queue.addLast(first)
            val n = start.n
            while (queue.isNotEmpty()) {
                val ot = queue.removeFirst()
                for (p in ot.extremalPoints) {
                    ticker.tick(n.toLong() * n * ot.extremalPoints.size)
                    val flipped = ot.flipPoint(p).lexMin().matrix
                    if (seen.add(flipped)) queue.addLast(flipped)
                }
            }
            return ProjectiveClass(seen.toList())
        }
    }
}

/**
 * [p] (general position, at least 3 points) relabeled, and mirrored (x and y swapped) if needed, so
 * that its lambda matrix is the lex-min one ([LambdaMatrix.lexMin]): point i is the old point
 * labeling[i]. Its three encodings are then the same string.
 */
fun canonicalLabeling(p: List<Pt>): List<Pt> {
    val m = LambdaMatrix.of(p).lexMin()
    return m.labeling.map { i -> if (m.mirrored) p[i].copy(x = p[i].y, y = p[i].x) else p[i] }
}

/**
 * The projective classes of a list of order types: one representer each, in order of first appearance
 * (pyotlib2 `unify_pc`). Used by the tests that check the classes bundled in index.json.
 */
suspend fun projectiveClassRepresenters(ots: List<LambdaMatrix>): List<LambdaMatrix> {
    val seen = LinkedHashSet<LambdaMatrix>()
    for (ot in ots) seen.add(ProjectiveClass.of(ot).representer)
    return seen.toList()
}

/** C(n, 3). */
private fun choose3(n: Int): Int = (n.toLong() * (n - 1) * (n - 2) / 6).toInt()

/** The index of the triple a < b < c among all triples: C(c, 3) + C(b, 2) + a (combinatorial number system). */
private fun tripleIndex(a: Int, b: Int, c: Int): Int = choose3(c) + b * (b - 1) / 2 + a

/** Stores o(i, j, k) = [v] as the sign of the sorted triple (an odd permutation negates it). */
private fun storeSorted(o: ByteArray, i: Int, j: Int, k: Int, v: Int) {
    var a = i; var b = j; var c = k; var s = v
    if (a > b) { val t = a; a = b; b = t; s = -s }
    if (b > c) { val t = b; b = c; c = t; s = -s }
    if (a > b) { val t = a; a = b; b = t; s = -s }
    o[tripleIndex(a, b, c)] = s.toByte()
}

/** The three encodings of a point set in general position, each a chirotope string (see [LambdaMatrix.chirotope]). */
enum class Encoding(val label: String) {
    /** The chirotope as labeled. */
    CHIROTOPE("Chirotope"),

    /** The order type: the chirotope of the lex-min relabeling. */
    ORDER_TYPE("Order type"),

    /** The projective class: the chirotope of the lex-min order type in the class. */
    PROJECTIVE_CLASS("Projective class"),
}

/** The chirotope of [p] as labeled ('+' counter-clockwise), the same string as [LambdaMatrix.chirotope]. */
fun chirotopeOf(p: List<Pt>): String = orderTypeSignature(p).substringAfter(':')

/** [encoding] of [p] (general position, at least 3 points). */
suspend fun encode(p: List<Pt>, encoding: Encoding, ticker: Ticker = Ticker()): String = when (encoding) {
    Encoding.CHIROTOPE -> chirotopeOf(p)
    Encoding.ORDER_TYPE -> LambdaMatrix.of(p).lexMin().matrix.chirotope()
    Encoding.PROJECTIVE_CLASS -> ProjectiveClass.of(LambdaMatrix.of(p), ticker).representer.chirotope()
}
