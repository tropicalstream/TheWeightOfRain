package com.rayneo.weightofrain

import kotlin.math.*

data class V(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = V(x * k, y * k, z * k)
    infix fun dot(o: V) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val len get() = sqrt(this dot this)
    fun unit() = this * (1f / max(len, 1e-6f))
}
fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
fun lerp(a: V, b: V, t: Float) = a + (b - a) * t
fun ease(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * x * (x * (x * 6 - 15) + 10) }
fun near(a: Float, w: Float) = exp(-(a / w) * (a / w))
fun rad(d: Float) = d * PI.toFloat() / 180f
fun approach(a: Float, b: Float, rate: Float, dt: Float) = a + (b - a) * (1f - exp(-rate * dt))

data class Cam(val eye: V, val look: V, val fov: Float = 32f, val roll: Float = 0f, val focus: Float = (look - eye).len, val up: V = V(0f, 1f, 0f))
fun mix(a: Cam, b: Cam, t: Float) = Cam(lerp(a.eye, b.eye, t), lerp(a.look, b.look, t), lerp(a.fov, b.fov, t), lerp(a.roll, b.roll, t), exp(lerp(ln(max(a.focus, .01f)), ln(max(b.focus, .01f)), t)), lerp(a.up, b.up, t))

/** Column-major 4x4 helpers. */
object M4 {
    fun id() = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
    fun mul(a: FloatArray, b: FloatArray, o: FloatArray = FloatArray(16)): FloatArray { for (c in 0..3) for (r in 0..3) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]; return o }
    /** Yaw, then pitch, then roll, matching the forge's own order. */
    fun trs(p: V, yaw: Float, pitch: Float, roll: Float, s: Float): FloatArray {
        val cy = cos(yaw); val sy = sin(yaw); val cx = cos(pitch); val sx = sin(pitch); val cz = cos(roll); val sz = sin(roll)
        return floatArrayOf((cy * cz + sy * sx * sz) * s, cx * sz * s, (-sy * cz + cy * sx * sz) * s, 0f, (-cy * sz + sy * sx * cz) * s, cx * cz * s, (sy * sz + cy * sx * cz) * s, 0f, sy * cx * s, -sx * s, cy * cx * s, 0f, p.x, p.y, p.z, 1f)
    }
    fun spin(axis: V, o: V, a: Float): FloatArray {
        val n = axis.unit(); val c = cos(a); val s = sin(a); val k = 1 - c
        val m = floatArrayOf(c + n.x * n.x * k, n.y * n.x * k + n.z * s, n.z * n.x * k - n.y * s, 0f, n.x * n.y * k - n.z * s, c + n.y * n.y * k, n.z * n.y * k + n.x * s, 0f, n.x * n.z * k + n.y * s, n.y * n.z * k - n.x * s, c + n.z * n.z * k, 0f, 0f, 0f, 0f, 1f)
        m[12] = o.x - (m[0] * o.x + m[4] * o.y + m[8] * o.z); m[13] = o.y - (m[1] * o.x + m[5] * o.y + m[9] * o.z); m[14] = o.z - (m[2] * o.x + m[6] * o.y + m[10] * o.z); return m
    }
    fun point(m: FloatArray, p: V) = V(m[0] * p.x + m[4] * p.y + m[8] * p.z + m[12], m[1] * p.x + m[5] * p.y + m[9] * p.z + m[13], m[2] * p.x + m[6] * p.y + m[10] * p.z + m[14])
    /** Inverse of any affine matrix. */
    fun inv(m: FloatArray): FloatArray {
        val a = m[0]; val b = m[4]; val c = m[8]; val d = m[1]; val e = m[5]; val f = m[9]; val g = m[2]; val h = m[6]; val i = m[10]
        val k = 1f / (a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)); val o = FloatArray(16)
        o[0] = (e * i - f * h) * k; o[4] = (c * h - b * i) * k; o[8] = (b * f - c * e) * k; o[1] = (f * g - d * i) * k; o[5] = (a * i - c * g) * k; o[9] = (c * d - a * f) * k
        o[2] = (d * h - e * g) * k; o[6] = (b * g - a * h) * k; o[10] = (a * e - b * d) * k; o[15] = 1f
        for (r in 0..2) o[12 + r] = -(o[r] * m[12] + o[4 + r] * m[13] + o[8 + r] * m[14]); return o
    }
    fun dir(m: FloatArray, p: V) = V(m[0] * p.x + m[4] * p.y + m[8] * p.z, m[1] * p.x + m[5] * p.y + m[9] * p.z, m[2] * p.x + m[6] * p.y + m[10] * p.z)
    /** View basis for a camera with the head turned inside it: columns are right, up and back. */
    fun basis(c: Cam, head: FloatArray): FloatArray {
        val b = (c.eye - c.look).unit(); var r = (c.up cross b); if (r.len < .02f) r = V(1f, 0f, 0f); r = r.unit(); var u = b cross r
        if (c.roll != 0f) { val k = cos(c.roll); val s = sin(c.roll); val r2 = r * k - u * s; u = u * k + r * s; r = r2 }
        val o = FloatArray(9); val f = arrayOf(r, u, b)
        for (i in 0..2) { val v = r * head[i * 3] + u * head[i * 3 + 1] + f[2] * head[i * 3 + 2]; o[i * 3] = v.x; o[i * 3 + 1] = v.y; o[i * 3 + 2] = v.z }
        return o
    }
    fun view(b: FloatArray, e: V) = floatArrayOf(b[0], b[3], b[6], 0f, b[1], b[4], b[7], 0f, b[2], b[5], b[8], 0f,
        -(b[0] * e.x + b[1] * e.y + b[2] * e.z), -(b[3] * e.x + b[4] * e.y + b[5] * e.z), -(b[6] * e.x + b[7] * e.y + b[8] * e.z), 1f)
    fun proj(tx: Float, ty: Float, n: Float, f: Float, shift: Float) = floatArrayOf(1 / tx, 0f, 0f, 0f, 0f, 1 / ty, 0f, 0f, -shift, 0f, -(f + n) / (f - n), -1f, 0f, 0f, -2 * f * n / (f - n), 0f)
    fun ortho(r: Float, n: Float, f: Float) = floatArrayOf(1 / r, 0f, 0f, 0f, 0f, 1 / r, 0f, 0f, 0f, 0f, -2 / (f - n), 0f, 0f, 0f, -(f + n) / (f - n), 1f)
}
