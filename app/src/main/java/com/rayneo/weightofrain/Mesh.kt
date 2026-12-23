package com.rayneo.weightofrain

import java.nio.ByteBuffer
import java.nio.ByteOrder

class Group(val axis: V, val origin: V, val rate: Float, val first: Int, val count: Int) { fun matrix(t: Float) = if (rate == 0f) null else M4.spin(axis, origin, rate * t) }
class Inst(val key: String, val part: Int, val group: Int, val a: V, val b: V) { val centre = (a + b) * .5f; val size = (b - a).len }

/** A forged ship. Every triangle in it belongs to a named working part. */
class Model(val name: String, src: ByteBuffer) {
    val buf: ByteBuffer = src.order(ByteOrder.LITTLE_ENDIAN)
    val verts = buf.getInt(4); val inds = buf.getInt(8); val vAt = 28; val iAt = vAt + verts * 32
    val groups: List<Group>; val insts: List<Inst>; val keys: List<String>
    val lo: V; val hi: V
    init {
        require(buf.getInt(0) == 0x4E494152) { "$name is not a forged model" }
        val ng = buf.getInt(12); val ni = buf.getInt(16); val kl = buf.getInt(20); var p = iAt + inds * 4
        fun f(): Float { val x = buf.getFloat(p); p += 4; return x }
        fun n(): Int { val x = buf.getInt(p); p += 4; return x }
        fun v() = V(f(), f(), f())
        groups = List(ng) { Group(v(), v(), f(), n(), n()) }
        val raw = List(ni) { val a = n(); val g = n(); Triple(a, g, v() to v()) }
        val b = ByteArray(kl); for (k in 0 until kl) b[k] = buf.get(p + k)
        keys = String(b).split('\n'); insts = raw.map { Inst(keys[it.first], it.first, it.second, it.third.first, it.third.second) }
        lo = V(insts.minOf { it.a.x }, insts.minOf { it.a.y }, insts.minOf { it.a.z }); hi = V(insts.maxOf { it.b.x }, insts.maxOf { it.b.y }, insts.maxOf { it.b.z })
    }
    val centre get() = (lo + hi) * .5f
    val radius get() = (hi - lo).len * .5f
}

/** Which skin of the ship a system sits in. The forge writes the same numbers into every vertex. */
val LAYER = mapOf("armour" to 0, "thermal" to 0, "structure" to 1, "crew" to 2, "life" to 2, "sensors" to 1, "comms" to 1, "attitude" to 1, "fuel" to 3, "power" to 4, "thrust" to 4, "cargo" to 3, "control" to 4, "road" to 1, "repair" to 1, "memory" to 3, "stowaway" to 0)

/** Everything drawn as light: 60 Hz vector lines on the HUD, lines in the world, and text that only redraws when it changes. */
class Ink {
    data class Text(val x: Float, val y: Float, val s: String, val size: Float, val col: Int, val align: Int, val wrap: Float, val style: Int)
    data class Plate(val x: Float, val y: Float, val w: Float, val h: Float, val a: Float)
    val hud = FloatArray(7 * 9000); var nh = 0; private set
    val world = FloatArray(7 * 9000); var nw = 0; private set
    val texts = ArrayList<Text>(); val plates = ArrayList<Plate>()
    fun clear() { nh = 0; nw = 0; texts.clear(); plates.clear() }
    private fun put(b: FloatArray, n: Int, x: Float, y: Float, z: Float, c: Int, a: Float) { val o = n * 7; b[o] = x; b[o + 1] = y; b[o + 2] = z; b[o + 3] = (c shr 16 and 255) / 255f * a; b[o + 4] = (c shr 8 and 255) / 255f * a; b[o + 5] = (c and 255) / 255f * a; b[o + 6] = a }
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, c: Int = CYAN, a: Float = 1f) { if (nh + 2 > 9000 || a <= 0f) return; put(hud, nh++, x0, y0, 0f, c, a); put(hud, nh++, x1, y1, 0f, c, a) }
    fun arc(x: Float, y: Float, r: Float, from: Float = 0f, to: Float = 6.2832f, c: Int = CYAN, a: Float = 1f, n: Int = 40) { var px = x + r * kotlin.math.sin(from); var py = y - r * kotlin.math.cos(from); for (k in 1..n) { val q = from + (to - from) * k / n; val nx = x + r * kotlin.math.sin(q); val ny = y - r * kotlin.math.cos(q); line(px, py, nx, ny, c, a); px = nx; py = ny } }
    fun box(x: Float, y: Float, w: Float, h: Float, c: Int = CYAN, a: Float = 1f) { line(x, y, x + w, y, c, a); line(x + w, y, x + w, y + h, c, a); line(x + w, y + h, x, y + h, c, a); line(x, y + h, x, y, c, a) }
    fun bar(x: Float, y: Float, w: Float, h: Float, c: Int = CYAN, a: Float = 1f) { var k = 0f; while (k < h) { line(x, y + k, x + w, y + k, c, a); k += 1.5f } }
    fun corners(x: Float, y: Float, w: Float, h: Float, l: Float, c: Int = CYAN, a: Float = 1f) { for (sx in 0..1) for (sy in 0..1) { val cx = x + w * sx; val cy = y + h * sy; line(cx, cy, cx + l * (1 - 2 * sx), cy, c, a); line(cx, cy, cx, cy + l * (1 - 2 * sy), c, a) } }
    fun line3(a: V, b: V, c: Int = CYAN, k: Float = 1f) { if (nw + 2 > 9000 || k <= 0f) return; put(world, nw++, a.x, a.y, a.z, c, k); put(world, nw++, b.x, b.y, b.z, c, k) }
    fun ring3(o: V, u: V, v: V, r: Float, c: Int = CYAN, k: Float = 1f, n: Int = 48) { var p = o + u * r; for (i in 1..n) { val a = i * 6.2832f / n; val q = o + u * (r * kotlin.math.cos(a)) + v * (r * kotlin.math.sin(a)); line3(p, q, c, k); p = q } }
    fun text(x: Float, y: Float, s: String, size: Float = 18f, col: Int = WHITE, align: Int = 0, wrap: Float = 0f, style: Int = 0) { texts += Text(x, y, s, size, col, align, wrap, style) }
    fun plate(x: Float, y: Float, w: Float, h: Float, a: Float = .8f) { plates += Plate(x, y, w, h, a) }
    companion object { const val CYAN = 0x4DE2FF; const val GREEN = 0x44FF66; const val PURPLE = 0xA58CFF; const val AMBER = 0xFFB454; const val RED = 0xFF5A48; const val WHITE = 0xE8F4F8; const val DIM = 0x7C98A4 }
}
