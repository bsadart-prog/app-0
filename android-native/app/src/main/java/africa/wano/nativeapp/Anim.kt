package africa.wano.nativeapp

import kotlin.math.*

/** Replays the looping CSS animations the web page runs (see dom2spec.js): keyframes, easing, direction, delay. */
private fun bez(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
    var lo = 0f; var hi = 1f; var t = x
    repeat(18) { val cx = 3 * x1 * t * (1 - t) * (1 - t) + 3 * x2 * t * t * (1 - t) + t * t * t; if (cx < x) lo = t else hi = t; t = (lo + hi) / 2 }
    return 3 * y1 * t * (1 - t) * (1 - t) + 3 * y2 * t * t * (1 - t) + t * t * t
}

private val NUM = Regex("-?[\\d.]+")

internal fun easeFn(e: String, x: Float): Float = when {
    e == "linear" -> x
    e == "ease" -> bez(.25f, .1f, .25f, 1f, x)
    e == "ease-in" -> bez(.42f, 0f, 1f, 1f, x)
    e == "ease-out" -> bez(0f, 0f, .58f, 1f, x)
    e == "ease-in-out" -> bez(.42f, 0f, .58f, 1f, x)
    e.startsWith("cubic-bezier") -> { val p = NUM.findAll(e).map { it.value.toFloat() }.toList(); if (p.size >= 4) bez(p[0], p[1], p[2], p[3], x) else x }
    e.startsWith("steps") -> { val p = NUM.findAll(e).map { it.value.toFloat() }.toList(); val n = if (p.isNotEmpty()) p[0] else 1f; min(1f, if (e.contains("start")) ceil(x * n) / n else floor(x * n) / n) }
    else -> x
}

/** tx, ty, sx, sy, rotation(deg), opacity at this moment, or null when the animation is not running (before its delay, no fill). */
internal fun evalAnim(a: Anim, time: Float): FloatArray? {
    if (a.k.isEmpty() || a.d <= 0f) return null
    var t = time - a.de
    if (t < 0f) { if (a.fl == "backwards" || a.fl == "both") t = 0f else return null }
    val x = t / a.d; val it = floor(x); var fr = x - it
    val rev = when (a.di) { "reverse" -> true; "alternate" -> it.toInt() % 2 == 1; "alternate-reverse" -> it.toInt() % 2 == 0; else -> false }
    if (rev) fr = 1f - fr
    val neutral = floatArrayOf(0f, 0f, 1f, 1f, 0f, a.bo)
    val ks = ArrayList<Kf>(a.k)
    if (ks.first().o > 0f) ks.add(0, Kf(0f, ks.first().e, neutral))
    if (ks.last().o < 1f) ks.add(Kf(1f, "linear", neutral))
    var i = 0
    while (i < ks.size - 2 && fr >= ks[i + 1].o) i++
    val k0 = ks[i]; val k1 = ks[i + 1]
    val span = k1.o - k0.o
    val l = easeFn(k0.e, if (span <= 0f) 1f else ((fr - k0.o) / span).coerceIn(0f, 1f))
    return FloatArray(6) { q ->
        val v0 = if (q == 5 && k0.v[5].isNaN()) a.bo else k0.v[q]
        val v1 = if (q == 5 && k1.v[5].isNaN()) a.bo else k1.v[q]
        v0 + (v1 - v0) * l
    }
}

internal fun animAlpha(a: Anim, v: FloatArray): Float = if (a.hasO && a.bo > 0f && !v[5].isNaN()) (v[5] / a.bo).coerceIn(0f, 1f) else 1f

private fun mmul(A: FloatArray, B: FloatArray) = floatArrayOf(
    A[0] * B[0] + A[2] * B[1], A[1] * B[0] + A[3] * B[1], A[0] * B[2] + A[2] * B[3], A[1] * B[2] + A[3] * B[3],
    A[0] * B[4] + A[2] * B[5] + A[4], A[1] * B[4] + A[3] * B[5] + A[5]
)
private fun minv(m: FloatArray): FloatArray {
    val det = m[0] * m[3] - m[1] * m[2]; if (abs(det) < 1e-9f) return floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
    return floatArrayOf(m[3] / det, -m[1] / det, -m[2] / det, m[0] / det, (m[2] * m[5] - m[3] * m[4]) / det, (m[1] * m[4] - m[0] * m[5]) / det)
}

/** The shape's matrix inside the svg with its animations applied (P · K · P⁻¹ · rest, inner animation first) and the opacity factor. */
internal fun shapeAnim(sh: Shape, time: Float): Pair<FloatArray, Float> {
    var m = sh.m ?: floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f); var al = 1f
    for (an in sh.an.asReversed()) {
        val v = evalAnim(an, time) ?: continue
        val r = Math.toRadians(v[4].toDouble()); val cs = cos(r).toFloat(); val sn = sin(r).toFloat()
        val K = mmul(mmul(mmul(floatArrayOf(1f, 0f, 0f, 1f, v[0] + an.ox, v[1] + an.oy), floatArrayOf(cs, sn, -sn, cs, 0f, 0f)), floatArrayOf(v[2], 0f, 0f, v[3], 0f, 0f)), floatArrayOf(1f, 0f, 0f, 1f, -an.ox, -an.oy))
        val P = an.pm ?: floatArrayOf(1f, 0f, 0f, 1f, 0f, 0f)
        m = mmul(mmul(mmul(P, K), minv(P)), m); al *= animAlpha(an, v)
    }
    return m to al
}
