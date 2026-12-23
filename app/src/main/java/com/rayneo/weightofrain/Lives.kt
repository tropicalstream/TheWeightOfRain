package com.rayneo.weightofrain

import kotlin.math.*

/** Each people moves in its own way, and the way says what they believe. Everything here runs on the scene's own clock,
 *  so it goes on through a conversation or a task, and stops when the game is paused. */
private const val TAU = 6.2831853f
internal fun rise(a: Float, b: Float, t: Float) = ease((t - a) / (b - a))
private fun wrap(x: Float) = ((x % 1f) + 1f) % 1f
private fun toward(v: V) = atan2(-v.x, -v.z)
private fun climb(v: V) = asin((v.y / max(v.len, 1e-4f)).coerceIn(-1f, 1f))

/** The Choir. They have no word for one. The young lie against whoever is hurt until she is well. Then they play, and now and then one
 *  comes out to see who the small loud visitor is, and goes back to tell the others. */
class Pod(private val s: Scene, private val her: Obj, private val well: () -> Boolean, private val guest: () -> V) {
    private val home = her.pos; private val yaw0 = her.yaw; private var healed = if (well()) -99f else Float.MAX_VALUE
    /** Where each of the young is, in her own space. */
    val young = Array(5) { V(0f, 0f, 0f) }
    private fun back(z: Float, t: Float): Float { val q = z / 550f; val k = ((q + .35f) / 1.35f).coerceIn(0f, 1f); val tail = k * k * (3 - 2 * k); return sin(t * .42f - q * 2.2f) * (7f + 46f * tail * tail) }
    /** Close against the place that has gone dark. */
    private fun near(k: Int, t: Float): V { val a = floatArrayOf(1.0f, 1.62f, 2.2f, -1.15f, -2.0f)[k]; val d = 82f + 7f * sin(t * .55f + k * 1.3f); val z = 137f + floatArrayOf(-34f, 30f, -8f, 24f, -30f)[k] + 7f * sin(t * .31f + k); return V(36f + cos(a) * d, 28f + sin(a) * d + back(z, t), z) }
    private fun play(k: Int, t: Float): V { val a = t * (.26f + .03f * k) + k * 1.256f; val z = -60f + 95f * k
        val p = if (k < 2) { val b = t * .55f + k * 3.1416f; V(-60f + 62f * cos(b), -185f + 34f * sin(b * 1.0f), 120f + 74f * sin(b)) } else V((if (k % 2 == 0) -1 else 1) * (120f + 46f * sin(a)), -150f + 40f * cos(a * 1.3f), z + 60f * sin(a * .7f)); return p + V(0f, back(z, t) * .6f, 0f) }
    /** Once in a while one of them goes to look at the guest, turning over on the way. */
    private fun out(k: Int, t: Float): Float { val c = t / 17f; val i = floor(c).toInt(); if (Math.floorMod(i * 2 + 1, 5) != k) return 0f; val u = (c - i); return sin(3.1416f * u).let { it * it } }
    private fun at(k: Int, t: Float, h: Float, g: V): V { val p = lerp(near(k, t), play(k, t), h); val o = out(k, t) * h; val side = V(sin(t * .8f + k) * 40f, 46f * cos(t * .6f + k), 0f); return lerp(p, g + side, o * .66f) }
    fun step(t: Float) {
        if (healed > t && well()) healed = t; val h = rise(healed, healed + 9f, t); her.pos = home + V(0f, 11f * sin(t * .21f), 0f); her.roll = .045f * sin(t * .17f); her.yaw = yaw0 + .02f * sin(t * .11f)
        val g = M4.point(M4.inv(her.matrix()), guest())
        for (k in 0..4) { val p = at(k, t, h, g); val v = at(k, t + .2f, h, g) - p + V(0f, 0f, -4.2f); young[k] = p; val pivot = V(-190f + k * 80f, -130f - 20f * (k % 2), 150f + k * 60f); val o = out(k, t) * h; val c = wrap(t / 17f)
            her.limbs[k + 1] = M4.mul(M4.trs(p, toward(v), climb(v) * .8f, .30f * sin(t * .7f + k) + if (o > 0f) TAU * rise(.12f, .42f, c) else 0f, 1.5f), M4.trs(pivot * -1f, 0f, 0f, 0f, 1f)) }
    }
}
/** The song goes from one to the other and is answered. */
internal fun chord(k: Ink, a: Obj, b: Obj, u: V, v: V, t: Float) { for (n in 0..7) { val w = wrap(t * .055f + n * .125f); val go = n % 2 == 0; val p = if (go) lerp(a.pos, b.pos, w) else lerp(b.pos, a.pos, w); k.ring3(p, u, v, 60f + 210f * sin(w * 3.1416f), if (go) 0x6FD8FF else 0xFFA070, .34f * sin(w * 3.1416f), 40) } }

/** The Wayport. Forty peoples who agree about nothing except whose turn it is. Boats go from quarter to quarter and give way to one another,
 *  every voice runs in to the dark room and out again, and someone is always bringing flowers to the door. */
class Harbourage(private val s: Scene) {
    private val boats = List(11) { k -> Obj("traffic", only = if (k % 4 == 3) 4 else 5, scale = if (k % 4 == 3) .42f else 1.05f, det = .9f).also { s.objs += it } }; private val flowers = Obj("traffic", only = 5, scale = .5f, det = .9f).also { s.objs += it }
    private fun stop(n: Int): V { val a = n * 2.39996f; return if (n % 2 == 0) V(206f, 24f + 10f * (n % 3), a) else V(150f, if (n % 4 == 1) 86f else -92f, a) } // radius, height, angle
    private fun way(k: Int, t: Float): V { val c = t / 11f + k * .377f; val i = floor(c).toInt() + k * 5; val u = rise(.18f, .92f, c - floor(c)); val a = stop(i); val b = stop(i + 1); var d = (b.z - a.z) % TAU; if (d > 3.1416f) d -= TAU; val q = a.z + d * u; val r = lerp(a.x, b.x, u) + 62f * sin(3.1416f * u) + 5f * (k % 3); return V(cos(q) * r, lerp(a.y, b.y, u) + 7f * (k % 4), sin(q) * r) }
    init { step(0f) }
    fun step(t: Float) {
        val p = boats.indices.map { way(it, t) }; for ((k, o) in boats.withIndex()) { val v = way(k, t + .3f) - p[k]; var lift = 0f; for (j in 0 until k) { val d = (p[j] - p[k]).len; if (d < 46f) lift += 46f - d }; o.pos = p[k] + V(0f, lift * .6f, 0f); if (v.len > .05f) { o.yaw = toward(v); o.pitch = climb(v) }; o.roll = .12f * sin(t * .8f + k); o.glow = 1f + .7f * max(0f, sin(t * 1.7f + k * 2f)) }
        val c = t % 26f; val go = rise(1f, 9f, c) - rise(16f, 25f, c); flowers.pos = lerp(V(70f, 10f, -250f), V(4f, -17f, -134f), go); flowers.yaw = if (c < 15f) 2.6f + .54f * go else 2.6f + .54f * go + 2.4f * (1f - go); flowers.pitch = -.18f * go
    }
    fun light(k: Ink, t: Float) { val c = intArrayOf(0xFFB870, 0x7FD8FF, 0xFF7FA0, 0x8CFFB0, 0xC79BFF); val m = V(0f, -8f, -60f)
        for (n in 0..25) { val w = wrap(t * .16f + n * .231f); val a = n * 2.39996f + .3f; val rim = if (n < 11) boats[n].pos else V(cos(a) * 238f, 14f, sin(a) * 238f); val go = n % 2 == 0; val u = if (go) w else 1f - w; val u2 = (u + .05f).coerceAtMost(1f); val h = V(0f, 58f, 0f)
        fun arc(q: Float) = lerp(rim, m, q) + h * (4f * q * (1f - q))
        k.line3(arc(u), arc(u2), c[n % 5], .95f * sin(w * 3.1416f)) } }
}

/** The Opus takes a portrait of home on the way out: radar down, and the echoes coming back from what lies under the ground. */
internal fun survey(k: Ink, ship: Obj, earth: Globe, t: Float) { val on = rise(9f, 13f, t); if (on <= 0f) return; val up = (ship.pos - earth.pos).unit(); val e = (up cross V(0f, 0f, 1f)).unit(); val n = e cross up
    for (q in 0..6) { val a = -.36f + .12f * q + .10f * sin(t * .5f); val b = .10f * sin(t * .31f + q * .9f) - .10f; val g = earth.pos + (up + e * a + n * b).unit() * (earth.r * 1.002f); val w = wrap(t * .55f + q * .143f); val p = lerp(ship.pos, g, w); val p2 = lerp(ship.pos, g, (w + .07f).coerceAtMost(1f)); k.line3(p, p2, 0x9FE8FF, on); k.line3(ship.pos, g, 0x4DE2FF, .10f * on)
        val o = (g - earth.pos).unit(); val u = (o cross V(0f, 0f, 1f)).unit(); for (r in 0..1) { val z = wrap(t * .55f + q * .143f + r * .5f); k.ring3(g, u, o cross u, 3f + 26f * z, if (q % 3 == 0) Ink.AMBER else 0x9FE8FF, on * .8f * (1f - z), 26) } } }

/** The Listener. Every voice comes down its own thread, and the ears turn to each. Nothing is ever sent back but understanding. */
internal fun voices(k: Ink, t: Float) { val c = intArrayOf(0xFFD9A0, 0x9FD8FF, 0xFF8FA8, 0x8CFFC0, 0xCDA8FF); for (n in 0..33) { val a = n * 2.39996f; val y = .12f + .80f * wrap(n * .377f); val q = sqrt(1f - y * y); val d = V(cos(a) * q, y, sin(a) * q); val e = V(0f, .10f, -2.8f) + (d + V(0f, .3f, 0f)).unit() * .50f; val mid = d * 3.6f + V(0f, -.7f, -1.2f)
        fun at(u: Float) = if (u < .5f) lerp(d * 6.6f, mid, u * 2f) else lerp(mid, e, u * 2f - 1f)
        val w = wrap(t * (.20f + .05f * (n % 4)) + n * .619f); k.line3(at(w), at((w + .07f).coerceAtMost(1f)), c[n % 5], 1.1f * (.25f + .75f * w)) } }

/** The Chart. It counts, and it draws every road you might take before you have taken one. */
class Almanac(private val s: Scene) {
    private val chart = s.obj("chart")!!; private val ship = s.obj("opus")!!; private val from = ship.pos; private val fwd = V(-sin(ship.yaw), 0f, -cos(ship.yaw)); private val side = V(fwd.z, 0f, -fwd.x)
    fun count(t: Float) { val n = floor(t); chart.limbs[2] = M4.spin(V(0f, 1f, 0f), V(0f, 128f, 0f), (n + ease((t - n) * 4f)) * TAU / 48f) }
    private fun road(k: Int, u: Float): V { val q = u * u; return from + fwd * (112f * u) + side * ((k - 3) * 34f * q) + V(0f, (18f * sin(k * 2.1f)) * q, 0f) }
    fun sail(t: Float) { val u = .36f * rise(6f, 15f, t); ship.pos = road(4, u); val v = road(4, u + .02f) - ship.pos; ship.yaw = toward(v) }
    fun light(k: Ink, t: Float, asked: Boolean) {
        // the lamp goes round, and has never once been let go out
        val a = t * .55f; for (h in 0..1) for (n in -2..2) { val b = a + h * 3.1416f + n * .012f; val d = V(cos(b), -.05f + .008f * n, sin(b)); val at = V(0f, 168f, 0f); k.line3(at + d * 9f, at + d * 160f, 0xFFE2B0, .55f); k.line3(at + d * 160f, at + d * 420f, 0xFFE2B0, .20f) }
        if (!asked) return; val sure = rise(3.5f, 6f, t)
        for (r in 0..6) { val on = if (r == 4) .9f else .62f * (1f - sure); if (on < .02f) continue; val grown = rise(.4f + .22f * r, 2.6f + .22f * r, t); for (n in 0..23) { val u = n / 24f; if (u > grown) break; if ((n + floor(t * 5f).toInt()) % 3 != 0) k.line3(road(r, u), road(r, u + .04f), if (r == 4) 0x9FE8FF else 0x7F8CFF, on) }
            val g = road(r, .36f * grown); for (q in 0..1) k.ring3(g, side, V(0f, 1f, 0f), 8f + 3f * q, 0x9FC2FF, on * .7f, 20) }
    }
}

/** The ones who tend. They have no hands and no hurry. Light runs down to the root, and all of it leans a little toward you. */
internal fun lean(s: Scene, tree: Obj, to: V, much: Float) { tree.hand = M4.dir(M4.inv(tree.matrix()), (to - tree.pos).unit()).unit(); tree.reach = much }
internal fun sap(k: Ink, tree: Obj, t: Float) { for (n in 0..59) { val a = n * 2.39996f; val y = -1f + 2f * wrap(n * .6180f); val q = sqrt(1f - y * y); val d = V(cos(a) * q, y * .8f, sin(a) * q); val w = wrap(t * .045f + n * .377f); val r = 350f * (1f - w) + 30f; val b = V(cos(w * 5f + n) * 14f, sin(w * 4f + n) * 14f, 0f); val r2 = r - 11f; k.line3(tree.pos + d * r + b, tree.pos + d * r2 + b, if (n % 5 == 0) 0x8CFFB0 else 0xFFC878, .85f * sin(w * 3.1416f)) } }

/** Ashe and Oru. Each promises to destroy the other by dusk, bows, and leaves a parcel at the lock. */
class PoliteWar(private val s: Scene) {
    private val two = s.objs.filter { it.mesh == "traffic" && it.only == 2 }; private val boat = listOf(s.objs.first { it.mesh == "traffic" && it.only == 5 }, Obj("traffic", only = 5, scale = .22f).also { s.objs += it }); val parcel = Obj("plate", scale = 1.5f, det = .5f).also { s.objs += it }
    private val lock = V(2f, -1f, 6f); private val door = listOf(V(-11.5f, 4f, 8f), V(15.5f, -6f, 4f)); private var bowed = FloatArray(2); init { boat.forEach { it.drift = V(0f, 0f, 0f) }; step(0f) }
    /** Who is giving today, and how far through the day it is. */
    fun step(t: Float) {
        val day = floor(t / 26f).toInt(); val c = t - day * 26f; val g = Math.floorMod(day, 2); val near = lock + (door[g] - lock).unit() * 2.6f; val far = lock + (door[1 - g] - lock).unit() * 2.6f
        val out = rise(2f, 7f, c) - rise(9f, 13.5f, c); val get = rise(13f, 17.5f, c) - rise(19.5f, 24.5f, c)
        for ((n, o) in boat.withIndex()) { val u = if (n == g) out else get; val end = if (n == g) near else far; o.pos = lerp(door[n], end, u) + V(0f, 1.4f * sin(u * 3.1416f), 0f); o.yaw = toward(lock - door[n]); o.glow = .8f + u }
        parcel.on = c in 1f..25f; val held = if (c < 8f) boat[g].pos + (lock - door[g]).unit() * 1.7f else lock; parcel.pos = if (c < 18.5f) held else boat[1 - g].pos + (lock - door[1 - g]).unit() * 1.7f; parcel.yaw = t * .3f; parcel.glow = 1.3f; parcel.scale = 1.1f * rise(1f, 2f, c) * (1f - rise(24f, 25f, c))
        // the declaration of war, with a bow, and the reply, with a bow
        for ((n, o) in two.withIndex()) { val at = if (n == g) .5f else 9.5f; val b = rise(at, at + 1.6f, c) - rise(at + 2.6f, at + 4.6f, c); bowed[n] = b; o.pitch = -.16f * b * if (n == 0) 1f else -1f; o.glow = 1f + .9f * b * (.7f + .3f * sin(t * 9f)) }
    }
    fun light(k: Ink, t: Float) { for ((n, o) in two.withIndex()) if (bowed[n] > .02f) for (q in 0..2) { val w = wrap(t * .5f + q * .33f); val to = two[1 - n].pos - o.pos; val d = to.unit(); val u = (d cross V(0f, 1f, 0f)).unit(); k.ring3(o.pos + to * (.2f + .5f * w), u, u cross d, 3f + 7f * w, Ink.RED, .8f * bowed[n] * (1f - w), 30) } }
}

/** Passenger Nine. Two boats leave the liner from either side and do exactly the same thing. Neither is the reflection. */
class Twice(private val s: Scene, private val ship: Obj) {
    val both = List(2) { Obj("traffic", only = 5, scale = .5f, det = .8f).also { s.objs += it } }; init { step(0f) }
    private fun at(t: Float, side: Int): V { val r = 23f + 9f * sin(t * .37f); val meet = rise(.55f, .95f, sin(t * .16f)); return V(side * lerp(r, 6.5f, meet), lerp(3f + 7f * sin(t * .29f), 19f, meet), -6f + 30f * sin(t * .23f)) }
    fun step(t: Float) { for ((n, o) in both.withIndex()) { val q = if (n == 0) -1 else 1; val p = at(t, q); val v = at(t + .2f, q) - p; val meet = rise(.55f, .95f, sin(t * .16f)); val local = lerp(v.unit(), V(-q.toFloat(), 0f, 0f), meet); val m = ship.matrix(); o.pos = M4.point(m, p); val d = M4.dir(m, local); o.yaw = toward(d); o.pitch = climb(d); o.roll = q * .3f * sin(t * .37f) * (1f - meet); o.glow = 1f + .8f * meet * max(0f, sin(t * 3f)) } }
}

/** The house that keeps. It waters what still grows, polishes a lamp for nobody, and goes to the end of the path to see if they are coming. */
class Nurse(private val s: Scene, private val house: Obj) {
    val it = Obj("nurse", det = .3f).also { o -> s.objs += o }; private val lamp: FloatArray; private var pour = 0f; private var shine = 0f; init { s.lamp(V(0f, 0f, 0f), 1.8f, V(0f, 0f, 0f)); lamp = s.lamps[s.lampCount - 1]; step(0f) }
    private val round get() = arrayOf(V(3.4f, 3.9f, -10.0f), V(1.7f, 3.9f, -10.0f), V(-2.4f, 4.7f, -10.1f), V(-4.6f, 2.0f, -11.0f), V(-6.5f, 1.4f, -17.5f))
    fun step(t: Float) {
        val c = wrap(t / 34f) * 5f; val i = c.toInt().coerceIn(0, 4); val u = rise(.58f, 1f, c - i); val a = round[i]; val b = round[(i + 1) % 5]; val p = lerp(a, b, u) + V(0f, .14f * sin(t * 1.4f), -1.2f * sin(3.1416f * u) * if (i == 4) 1f else 0f); val busy = 1f - u; val m = house.matrix(); it.pos = M4.point(m, p)
        // it faces its work, and at the end of the path it faces the dark
        val f = if (i == 4) lerp(V(0f, 0f, -1f), (b - a).unit(), rise(0f, .3f, u)) else if (i == 3) lerp(V(0f, 0f, 1f), (b - a).unit(), rise(0f, .3f, u)) else V(.25f * sin(t * .5f), 0f, 1f); it.yaw = toward(M4.dir(m, f)) + if (i == 4) .7f * sin(t * .55f) * busy else 0f
        pour = if (i < 2) busy else 0f; shine = if (i == 2) busy else 0f; val lift = -1.1f * shine - .55f * pour; for (n in 0..1) { val q = if (n == 0) -1 else 1; it.limbs[n + 1] = M4.spin(V(1f, 0f, 0f), V(q * .62f, .15f, 0f), lift + (if (shine > 0f) .28f * sin(t * 5f + n * 3.1f) * shine else .10f * sin(t * 1.1f + n))) }
        val l = M4.point(it.matrix(), V(0f, .2f, -1.3f)); lamp[0] = l.x; lamp[1] = l.y; lamp[2] = l.z; lamp[4] = 1.3f; lamp[5] = .85f; lamp[6] = .45f
    }
    fun light(k: Ink, t: Float) { val m = it.matrix(); if (pour > .1f) for (n in 0..9) { val w = wrap(t * .9f + n * .1f); val x = -.5f + .11f * n; val p = M4.point(m, V(x, -.1f - 1.5f * w * w, -1.25f - .25f * w)); k.line3(p, p - V(0f, .14f, 0f), 0x9FD8FF, .8f * pour * (1f - w)) }; if (shine > .1f) { val p = M4.point(house.matrix(), V(-2.4f, 5.2f, -8.1f)); for (q in 0..5) { val a = q * TAU / 6 + t * .4f; k.line3(p + V(cos(a), sin(a), 0f) * .55f, p + V(cos(a), sin(a), 0f) * (.75f + .25f * shine), 0xFFC878, .8f * shine) } } }
}

/** The Tidelands. No one owns a thing, they only hold it for the next: a row of lamps, and each is always being handed on. */
class Handing(private val s: Scene) {
    val row = List(10) { n -> Obj("holder", at(n), det = .2f, yaw = .3f * sin(n * 1.9f)).also { s.objs += it } }
    private fun at(n: Int) = V(-8.2f + 1.9f * n, -.62f + .10f * sin(n * 1.7f), -15f - 2.2f * sin(n * .7f))
    private fun turn(t: Float): Pair<Float, Float> { val c = t / 4.6f; val i = floor(c); return i to rise(.42f, .95f, c - i) }
    /** The hands of [n], held together in front. */
    private fun hands(n: Int, t: Float) = M4.point(row[n].matrix(), V(.16f * sin(3.1416f * turn(t).second), .06f, .56f))
    fun step(t: Float) { val u = turn(t).second; val g = sin(3.1416f * u); for ((n, o) in row.withIndex()) { o.pos = at(n) + V(0f, .012f * sin(t * .9f + n), 0f); o.yaw = .12f * sin(n * 1.9f) + .10f * sin(t * .3f + n); o.pitch = .10f * g // a small bow, each time
        for (q in 0..1) { val side = if (q == 0) -1 else 1; o.limbs[q + 1] = M4.spin(V(0f, 1f, 0f), V(side * .22f, .40f, 0f), side * 1.05f * g) } } }
    fun light(k: Ink, t: Float) { val u = turn(t).second; for (n in -1..9) { val a = if (n < 0) hands(0, t) - V(1.4f, 0f, 0f) else hands(n, t); val b = if (n == 9) hands(9, t) + V(1.4f, 0f, 0f) else hands(n + 1, t); val p = lerp(a, b, u) + V(0f, .05f, .06f * sin(3.1416f * u)); val on = (if (n < 0) u else 1f) * if (n == 9) 1f - u else 1f; val f = 1f + .12f * sin(t * 9f + n * 2f)
        for (r in 1..3) k.ring3(p, V(1f, 0f, 0f), V(0f, 1f, 0f), .035f * r, if (r == 1) 0xFFF0C8 else 0xFFB050, on * f * 1.7f / r, 12); k.line3(p + V(0f, .11f, 0f), p + V(0f, .20f, 0f), 0xFFB050, on * .6f); k.line3(p - V(.05f, .55f, 0f), p - V(-.05f, .75f, 0f), 0xFFB050, on * .12f) } }
}

/** The quiet barge. Everybody goes the long way round. Then one of them does not. */
class LongWay(private val s: Scene, private val barge: Obj) {
    val by = List(6) { k -> Obj("traffic", only = 1 + k * 2 % 5, scale = .62f, det = .9f).also { s.objs += it } }; private val one = Obj("traffic", only = 5, scale = .8f, det = .8f).also { s.objs += it }; init { step(0f, 0f) }
    private fun at(k: Int, t: Float): V { val x = -430f + 860f * wrap(t * (.018f + .0015f * k) + k * .1667f); val f = exp(-(x / 125f).pow(2)); val q = if (k % 2 == 0) x else -x; return V(q, -34f + 15f * (k * 2 % 6) + 26f * f, -120f - 13f * (k % 3) - 118f * f) }
    fun step(t: Float, stay: Float) { for ((k, o) in by.withIndex()) { val p = at(k, t); val v = at(k, t + .2f) - p; o.pos = p; if (v.len < 40f) o.yaw = toward(v); o.glow = .9f; o.on = abs(p.x) < 418f }
        val far = V(-190f, 40f, -210f); val here = V(-13f, 13f, -17f); one.on = stay > 0f; one.pos = lerp(far, here, rise(0f, 1f, stay)) + V(0f, .5f * sin(t * .6f), 0f); one.yaw = toward(barge.pos - one.pos); one.glow = 1.3f; barge.glow = .22f + .50f * max(0f, sin(t * 1.1f)).pow(3) + .45f * rise(.85f, 1f, stay) }
}

/** The Second Dawn. Six people in coats, and a hull as long as a street. They work along the tear with a lamp each, and never all stop at once. */
internal fun coats(k: Ink, ship: Obj, t: Float) { val m = ship.matrix(); for (n in 0..5) { val c = t / 9f + n * .31f; val i = floor(c); val u = rise(0f, .3f, c - i)
        fun spot(q: Float): V { val a = .42f + .24f * (((q * 3 + n * 2) % 5 + 5) % 5); val z = -78f + 14f * (((q * 2 + n) % 7 + 7) % 7); return V(cos(a) * 66f, sin(a) * 66f, z) }
        val l = lerp(spot(i - 1), spot(i), u); val up = V(l.x, l.y, 0f).unit(); val p = M4.point(m, l); val d = M4.dir(m, up); val e = M4.dir(m, V(0f, 0f, 1f)); val g = e cross d; k.line3(p, p + d * 5.5f, 0xFFB060, 1.1f); k.ring3(p + d * 7f, e, g, 1.5f, 0xFFE0B0, 1.2f, 10); k.line3(p + d * 4f, p + e * 3.5f + d * 2f, 0xFFB060, 1f); k.line3(p + d * 7f, p + e * 9f, 0xFFE8C0, .35f)
        val work = (1f - u) * if (c - i > .3f) 1f else 0f; val on = c - i > .34f && c - i < .9f; if (on) for (q in 0..8) { val r = floor(t * 13f + q * .4f)
        fun h(x: Float): Float { return (sin((r + q * 5.3f + n * 9f) * x) * 43758.5f) % 1f }; val f = wrap(t * 13f + q * .4f); val b = p + e * 4f; val z = d * (3f + 3f * h(3.1f)) + e * (5f * h(7.7f)) + g * (5f * h(11.3f)); k.line3(b + z * f, b + z * (f + .25f), 0xCFEFFF, 2.2f * (1f - f) + work * 0f) } } }
