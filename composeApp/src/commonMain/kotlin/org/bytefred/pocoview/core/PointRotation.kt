package org.bytefred.pocoview.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * "Move to infinity" (pyotlib2 `rotate_by_flip`, core/point_rotation.py, for the flip vector with a
 * single 1 at [k]): convex hull vertex [k] moves through the line at infinity and comes back from
 * the other side; the whole set is transformed by one projective map. Every triple containing k
 * changes its orientation, all others keep theirs, so the result is another order type of the same
 * projective class ([LambdaMatrix.flipPoint]).
 *
 * Steps (pyotlib2's, with four differences noted):
 * 1. The points are centered and scaled into the unit disk (a similarity with positive determinant;
 *    not in pyotlib2, it only makes the picture independent of the coordinate size).
 * 2. Homogeneous vectors w_i = G_i (x_i, y_i, 1) with G_k = -1 and G_i = +1 otherwise.
 * 3. A strict separator c with c . w_i > 0 for all i, i.e. an affine line with k strictly on one side
 *    and all other points on the other. pyotlib2 takes any feasible point of a linear program; here it
 *    is the line of maximal margin (the perpendicular bisector between k and the nearest point of
 *    the hull of the others), so no point ends up needlessly far out.
 * 4. The chart T with third row c/|c| and det T > 0 (c completed to a right-handed orthonormal basis
 *    exactly as in pyotlib2); point i becomes (T w_i)_1 / (T w_i)_3, (T w_i)_2 / (T w_i)_3.
 * 5. An affine map that makes the covariance of the points the identity (not in pyotlib2: positive
 *    determinant, so the orientations stay; the chart alone often gives a flat, squashed picture).
 * 6. Integer coordinates (not in pyotlib2, which returns floats): scaled to |c| <= 2^b and rounded,
 *    for b = 10, 11, ... up to the coordinate limit, until the rounded set has exactly the flipped
 *    orientations.
 *
 * Returns null if [k] is not a hull vertex, the set is not in general position or has fewer than
 * 3 points, or no integer realization within [COORD_LIMIT] was found.
 */
fun moveToInfinity(p: List<Pt>, k: Int): List<Pt>? {
    val n = p.size
    if (n < 3 || k !in p.indices || !isGeneralPosition(p) || k !in convexHull(p)) return null
    // 1. into the unit disk
    val cx = p.sumOf { it.x.toDouble() } / n
    val cy = p.sumOf { it.y.toDouble() } / n
    val s = p.maxOf { sqrt((it.x - cx) * (it.x - cx) + (it.y - cy) * (it.y - cy)) }
    val ux = DoubleArray(n) { (p[it].x - cx) / s }
    val uy = DoubleArray(n) { (p[it].y - cy) / s }
    // 3. the max-margin line: normal d from the nearest point q of the others' hull towards k
    val others = p.indices.filter { it != k }
    val (qx, qy) = nearestOnHull(ux, uy, convexHull(p, others), ux[k], uy[k])
    val dx = ux[k] - qx
    val dy = uy[k] - qy
    val t = (dx * (ux[k] + qx) + dy * (uy[k] + qy)) / 2
    // c . (x, y, 1) = t - d . (x, y): positive for the others, negative for k; c . w_i > 0 for all i
    val c = normalize(doubleArrayOf(-dx, -dy, t))
    // 4. the chart, as in pyotlib2
    val tmp = DoubleArray(3).also { it[(0 until 3).minBy { i -> abs(c[i]) }] = 1.0 }
    val e1 = normalize(cross(c, tmp))
    val e2 = cross(c, e1)
    val fx = DoubleArray(n)
    val fy = DoubleArray(n)
    for (i in 0 until n) {
        val g = if (i == k) -1.0 else 1.0
        val w = doubleArrayOf(g * ux[i], g * uy[i], g)
        val z = dot(c, w)
        fx[i] = dot(e1, w) / z
        fy[i] = dot(e2, w) / z
    }
    // 5. covariance to the identity: x -> C^(-1/2) (x - mean), C^(-1/2) symmetric positive definite
    whiten(fx, fy)
    // 6. integer coordinates with exactly the flipped orientations
    val target = Orientations(p)
    val extent = (0 until n).maxOf { max(abs(fx[it]), abs(fy[it])) }
    for (bits in 10..COORD_LIMIT.countTrailingZeroBits()) {
        val f = (1L shl bits) / extent
        val r = List(n) { Pt((fx[it] * f).roundToLong(), (fy[it] * f).roundToLong(), p[it].color) }
        if (r.all { it.inRange() } && hasFlippedOrientations(r, target, k)) return r
    }
    return null
}

/**
 * Maps the points (x, y) in place by C^(-1/2) (p - mean), C their covariance matrix: an affine map
 * with positive determinant, so every orientation stays. Skipped if C is (numerically) singular.
 */
private fun whiten(x: DoubleArray, y: DoubleArray) {
    val n = x.size
    val mx = x.average()
    val my = y.average()
    var a = 0.0
    var b = 0.0
    var c = 0.0
    for (i in 0 until n) {
        val dx = x[i] - mx
        val dy = y[i] - my
        a += dx * dx; b += dx * dy; c += dy * dy
    }
    a /= n; b /= n; c /= n
    // eigenvalues of [[a, b], [b, c]] and the unit eigenvector (ux, uy) of the larger one
    val mid = (a + c) / 2
    val r = sqrt(((a - c) / 2) * ((a - c) / 2) + b * b)
    val l1 = mid + r
    val l2 = mid - r
    if (!(l2 > 1e-12 * l1)) return
    val (ux, uy) = if (abs(b) > 1e-15 * (abs(a) + abs(c))) normalize2(l1 - c, b) else if (a >= c) 1.0 to 0.0 else 0.0 to 1.0
    // C^(-1/2) = l1^(-1/2) u u^T + l2^(-1/2) v v^T with v = (-uy, ux)
    val s1 = 1 / sqrt(l1)
    val s2 = 1 / sqrt(l2)
    for (i in 0 until n) {
        val dx = x[i] - mx
        val dy = y[i] - my
        val pu = dx * ux + dy * uy
        val pv = -dx * uy + dy * ux
        x[i] = s1 * pu * ux - s2 * pv * uy
        y[i] = s1 * pu * uy + s2 * pv * ux
    }
}

private fun normalize2(x: Double, y: Double): Pair<Double, Double> {
    val len = sqrt(x * x + y * y)
    return x / len to y / len
}

/** Every triple of [r] has the orientation of [target], negated for the triples containing [k]. */
private fun hasFlippedOrientations(r: List<Pt>, target: Orientations, k: Int): Boolean {
    for (a in r.indices) for (b in a + 1 until r.size) for (c in b + 1 until r.size) {
        val want = target[a, b, c] * (if (a == k || b == k || c == k) -1 else 1)
        if (orient(r[a], r[b], r[c]) != want) return false
    }
    return true
}

/** The point of the convex polygon [hull] (indices into [x], [y], counter-clockwise) nearest to (px, py), which lies outside. */
private fun nearestOnHull(x: DoubleArray, y: DoubleArray, hull: List<Int>, px: Double, py: Double): Pair<Double, Double> {
    var best = x[hull[0]] to y[hull[0]]
    var bestD = Double.MAX_VALUE
    for (i in hull.indices) {
        val a = hull[i]
        val b = hull[(i + 1) % hull.size]
        val ex = x[b] - x[a]
        val ey = y[b] - y[a]
        val len2 = ex * ex + ey * ey
        val t = if (len2 == 0.0) 0.0 else (((px - x[a]) * ex + (py - y[a]) * ey) / len2).coerceIn(0.0, 1.0)
        val qx = x[a] + t * ex
        val qy = y[a] + t * ey
        val d = (px - qx) * (px - qx) + (py - qy) * (py - qy)
        if (d < bestD) { bestD = d; best = qx to qy }
    }
    return best
}

private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

private fun cross(a: DoubleArray, b: DoubleArray) =
    doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

private fun normalize(a: DoubleArray): DoubleArray {
    val len = sqrt(dot(a, a))
    return DoubleArray(3) { a[it] / len }
}
