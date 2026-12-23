package com.rayneo.weightofrain

import kotlin.math.*

enum class Sky { SPACE, HOLE, NEBULA, RAIL, LAND, NONE }

class Obj(val mesh: String, var pos: V = V(0f, 0f, 0f), var yaw: Float = 0f, var pitch: Float = 0f, var roll: Float = 0f, var scale: Float = 1f, var det: Float = 1f, var only: Int = -1) {
    var peel = 0f; var glow = 1f; var plume = 0f; var fade = 1f; var on = true; var scan = 0f; var spinRate = 1f
    var hiA: V? = null; var hiB: V? = null; var hi = 0f
    var drift = V(0f, 0f, 0f); var turn = 0f
    /** How lively the arms are, the place in its own space that one hand is working on, how far it has reached, and which arm. */
    var flex = when (mesh) { "keeper" -> .8f; "choir", "orchard", "listener", "traffic", "wayport" -> 1f; else -> 0f }; var hand = V(0f, 0f, 0f); var reach = 0f; var arm = 0f
    /** Its own place in the rhythm; how quietly it is holding; and any part that is moved by itself. */
    var beat = pos.x * .013f + pos.z * .007f + scale * 3f; var calm = 1f; var still = false; val limbs = HashMap<Int, FloatArray>()
    fun limb(k: Int, g: Group, t: Float) = limbs[k] ?: g.matrix(t * spinRate)
    /** Which way of moving in bend.glsl belongs to group [k] of this model. */
    fun gait(k: Int) = when (mesh) { "keeper" -> 1f; "choir" -> if (k == 0) 2f else 3f; "orchard" -> 4f; "listener" -> 5f; "traffic" -> if (k == 4) 6f else if (k == 3) 7f else 0f; "wayport" -> if (k == 1) 8f else 0f; else -> 0f }
    /** The gate: how many lamps are lit (0 to 1), how high and how wide the fold stands open, and the thread (0 not here, 1 whole, 2 drawn in). */
    var wake = 1f; var fold = 0f; var slit = 0f; var thread = 1f
    fun matrix() = M4.trs(pos, yaw, pitch, roll, scale)
}
class Actor(val who: String, var pos: V, var yaw: Float, val home: Float = yaw, val seated: Boolean = false, val scale: Float = 1f) { var tilt = 0f }
/** kind: 0 mapped, 1 Harbor, 2 rock, 3 gas, 20 star */
class Globe(val kind: Float, var pos: V, val r: Float, val tex: String = "", val tint: V = V(1f, 1f, 1f), val atm: V = V(0f, 0f, 0f), val cloud: Float = 0f, val night: Float = 0f, val ring: Float = 0f, val axis: V = V(.2f, 1f, .1f), val lit: Float = 1f, val spin: Float = .002f, val dry: Float = 0f)

class Scene(val name: String) {
    var sky = Sky.SPACE; var kind = 0f; var stars = 1f; var milky = .10f; var image = ""; var imageDir = V(0f, .2f, -1f); var imageSize = .6f; var imageOn = 0f
    var colA = V(.2f, .5f, .7f); var colB = V(1f, .4f, .2f)
    val globes = ArrayList<Globe>(); val objs = ArrayList<Obj>(); val cast = ArrayList<Actor>()
    var sun = V(.6f, .45f, .65f); var key = V(2.6f, 2.4f, 2.1f); var rim = V(.25f, .45f, .8f); var amb = V(.05f, .06f, .08f); var fog = 0f; var fogC = V(0f, 0f, 0f)
    val lamps = Array(4) { FloatArray(7) }; var lampCount = 0
    var hero = 0; var heroR = 90f; var shadows = true; var exposure = 1f; var warm = V(1f, 1f, 1f); var ambience = "ship"; var rain = 0f; var dust = 0f; var dustMove = V(0f, 0f, 0f); var dustC = V(.6f, .75f, 1f); var wet = 0f
    val shots = LinkedHashMap<String, (Float) -> Cam>(); var room = false; var near = .5f; var far = 6000f
    var go = 0f; var bend = V(0f, 0f, 0f); var calm = 1f; var eyeScale = 1f; var budget = .05f; var cut = 0f; var chair = false
    var time = 0f
    fun lamp(p: V, r: Float, c: V) { val l = lamps[lampCount++]; l[0] = p.x; l[1] = p.y; l[2] = p.z; l[3] = r; l[4] = c.x; l[5] = c.y; l[6] = c.z }
    fun obj(mesh: String) = objs.firstOrNull { it.mesh == mesh }
    fun shot(n: String, f: (Float) -> Cam) { shots[n] = f }
    // ---- things that live: what the machines and the creatures here do for one another, once a shot is looking at them
    class Sign(val at: V, val text: String, val size: Float, val col: Int)
    /** The shot being shown, and how long it has been up. */
    var view = ""; private set
    var viewT = 0f; private set
    val guests = ArrayList<Pair<String, Obj>>(); val signs = ArrayList<Sign>(); private val lives = ArrayList<Pair<String, (Float) -> Unit>>(); private val glimmers = ArrayList<Pair<String, (Ink, Float) -> Unit>>()
    /** Someone who is only here for one shot. */
    fun guest(v: String, o: Obj): Obj { o.on = false; objs += o; guests += v to o; return o }
    /** Runs every frame while shot [v] is up, given the seconds since it began. */
    fun live(v: String, f: (Float) -> Unit) { lives += v to f }
    /** Draws in light: hoses, cables, beams and calls. */
    fun glimmer(v: String, f: (Ink, Float) -> Unit) { glimmers += v to f }
    private class Cue(val v: String, val at: Float, val name: String, val gain: Float, val pitch: Float); private val cues = ArrayList<Cue>()
    /** Who hears the place. Set when somebody arrives. */
    var ear: (String, Float, Float) -> Unit = { _, _, _ -> }
    fun sound(v: String, at: Float, name: String, gain: Float = .6f, pitch: Float = 1f) { cues += Cue(v, at, name, gain, pitch) }
    fun look(v: String, t: Float = 0f) { view = v; viewT = t; for ((w, o) in guests) o.on = w == v; step(0f) }
    fun step(dt: Float) { for (o in objs) { o.calm = (o.calm + dt * if (o.still) -.4f else .4f).coerceIn(.22f, 1f); o.still = false }; val was = viewT; viewT += dt; for (c in cues) if (c.v == view && was < c.at && viewT >= c.at) ear(c.name, c.gain, c.pitch); for ((v, f) in lives) if (v == view) f(viewT) }
    fun light(k: Ink) { for ((v, f) in glimmers) if (v == view) f(k, viewT) }
}
private fun swell(a: Float, b: Float, t: Float) = ease((t - a) / (b - a))
/** Places things by where they appear in a shot: metres ahead, to the right and up, seen from its middle. */
private class Stand(c: Cam) { val eye = c.eye; val f = (c.look - c.eye).unit(); val r = (f cross V(0f, 1f, 0f)).unit(); val u = r cross f
    fun at(d: Float, x: Float, y: Float) = eye + f * d + r * x + u * y
    /** Ships are built nose first along -z. */
    fun heading(v: V) = atan2(-v.x, -v.z) }
/** A line that sags between two ships, with light travelling along it from a to b. */
private fun hose(k: Ink, a: V, b: V, c: Int, t: Float, sag: Float, glow: Float = 1f) { var p = a; for (n in 1..28) { val u = n / 28f; val q = lerp(a, b, u) - V(0f, sag * 4f * u * (1f - u), 0f); val run = near(((u * 2f - t * .45f) % 1f + 1f) % 1f - .5f, .14f); k.line3(p, q, c, (.30f + .70f * run) * glow); p = q } }

private val O = V(0f, 0f, 0f)

/** The road opens. The gate holds its breath, its lamps come up horn by horn, the thread strikes home from both ends of the sky,
 *  and the dark in the middle tears, first upward and then wide, until the road can be seen inside. Then the ship goes in. */
private fun road(s: Scene) {
    s.lamp(V(0f, 0f, 60f), 120f, V(0f, 0f, 0f)); val spill = s.lamps[s.lampCount - 1]; fun shine(g: Float) { spill[4] = .55f * g; spill[5] = .95f * g; spill[6] = 1.5f * g }
    val gate = s.obj("gate")!!; val ship = s.obj("opus")!!; val home = ship.pos; val TEAR = 8f
    s.live("rings") { t -> gate.fade = .02f + .98f * swell(.5f, 6.5f, t); gate.wake = swell(3f, 12f, t) }
    s.live("ringfall") { s.shadows = true; gate.fade = 1f; gate.wake = 1f }
    s.shot("opening") { t -> val v = s.viewT; val j = if (v > TEAR) exp(-(v - TEAR) * 1.1f) * 3.2f else 0f; val a = ease(t * 1.15f)
        Cam(V(lerp(165f, 52f, a) + j * sin(v * 29f), lerp(70f, 34f, a) + j * sin(v * 37f + 1f), lerp(600f, 455f, a)), V(0f, lerp(4f, 0f, a), 0f), 42f) }
    s.live("opening") { t ->
        gate.fade = 1f; gate.wake = if (t < 2.4f) 1f - swell(.3f, 2.2f, t) else swell(2.4f, 7.6f, t)
        gate.thread = if (t < 2.4f) 1f + swell(.8f, 2.2f, t) else if (t < TEAR + .8f) swell(5.4f, 7.8f, t) else 1f + swell(TEAR + .8f, TEAR + 2.4f, t)
        val w = t - TEAR; val settle = if (w > 1f) .09f * exp(-(w - 1f) * .7f) * sin((w - 1f) * 2.6f) else 0f; val breath = if (w > 0f) .010f * sin(t * 1.1f) else 0f
        gate.fold = if (w <= 0f) 0f else swell(0f, .55f, w) * (1f + breath) + settle * .4f; gate.slit = if (w <= 0f) 0f else .030f * swell(0f, .3f, w) + .97f * swell(.7f, 3.6f, w) * (1f + breath) + settle
        val gone = 25.5f; gate.plume = if (w <= 0f) 0f else 1.0f * exp(-w * .75f) * swell(0f, .25f, w) + 1.1f * (if (t > gone - .5f) near(t - gone - .1f, .55f) else 0f)
        s.shadows = w <= .1f // its own light fills every shadow from here on, and the time is better spent on the road
        shine(gate.slit * .8f + gate.plume * 2.2f)
        // she lines up on the middle of it, and then lets it take her
        val a = swell(12.5f, 21f, t); val b = ((t - 19.5f) / 6f).coerceIn(0f, 1f); val z = lerp(home.z, 170f, a) - 262f * b * b * b
        ship.pos = V(home.x * (1f - a), home.y * (1f - a), z); ship.yaw = -.1f * (1f - a); ship.roll = .10f * sin(a * 3.1416f); ship.plume = .1f + .9f * swell(18f, 21f, t); ship.on = t < gone }
    s.glimmer("opening") { k, t -> val w = t - TEAR
        val far = swell(5f, 7.8f, t) * (1f - swell(TEAR + .6f, TEAR + 2.4f, t)); if (far > 0f) for (q in intArrayOf(-1, 1)) for (n in 0..11) { val z0 = 900f + 460f * n; val z1 = z0 + 460f; val tip = 6400f - 5500f * swell(4.6f, 6.8f, t); if (z1 > tip) k.line3(V(0f, 0f, q * z0), V(0f, 0f, q * z1), 0xBFE6FF, far) }
        if (w > 0f) {
            // the blow runs out through the ring ice, and through the plane of the gate
            for (n in 0..2) { val u = w - n * .45f; if (u > 0f) { val r = 118f + 260f * u; val a = 1.2f * exp(-u * .75f); for (m in 0..3) k.ring3(V(0f, 0f, 0f), V(1f, 0f, 0f), V(0f, 0f, 1f), r - m * (2f + 3f * u), if (n == 1) Ink.AMBER else 0xBFE6FF, a * (1f - .22f * m), 80); if (n < 2) k.ring3(V(0f, 0f, 0f), V(1f, 0f, 0f), V(0f, 1f, 0f), r, 0xBFE6FF, a * .5f, 96) } }
            // near and far are neighbours now, so the loose ice goes to look
            val on = swell(1.5f, 5f, w); for (n in 0..89) { val f = (n * .6180f) % 1f; val u = ((w * (.10f + .06f * f) + n * .377f) % 1f); val r = 400f * (1f - u) * (1f - u) + 16f; val a = n * 2.39996f + 2.2f * u; val z = 230f * (1f - u) * (1f - u) * (.3f + f); val du = .018f + .05f * u; val v = (u + du).coerceAtMost(1f); val r2 = 400f * (1f - v) * (1f - v) + 16f; val b = a + 2.2f * du; val z2 = 230f * (1f - v) * (1f - v) * (.3f + f)
                k.line3(V(r * cos(a), r * sin(a), z), V(r2 * cos(b), r2 * sin(b), z2), if (n % 4 == 0) Ink.AMBER else 0xCFEAF6, on * .85f * u) } } }
    s.sound("rings", .8f, "push", .55f, .4f); for (n in 0..3) s.sound("rings", 4f + n * 1.9f, "latch", .16f, .55f + .05f * n)
    s.sound("opening", .05f, "rend", 0f); s.sound("opening", .5f, "push", .5f, .5f); for (n in 0..11) s.sound("opening", 2.8f + n * .40f, "latch", .16f + .018f * n, .60f + .035f * n); s.sound("opening", TEAR - 4.8f, "rend", .95f); s.sound("opening", TEAR, "boom", .8f, .6f); s.sound("opening", TEAR + .9f, "boom", .55f, .42f); s.sound("opening", 20f, "push", .5f, .7f); s.sound("opening", 25.3f, "jump", .8f)
}

/** The Keepers at work. In every pair one flies in, reaches up with a tending arm, sets a new plate over the damage and welds it.
 *  Then it turns over and holds still, and the one it mended does the same for it. None of them can reach itself. */
class Tending(private val s: Scene) {
    private val at = listOf(V(0f, 0f, 0f), V(-15f, 7f, -21f), V(7f, 10f, -46f), V(-37f, -11f, -60f)); private val off = floatArrayOf(1.2f, 7.4f, 12.9f, 17.1f)
    private val still = at.mapIndexed { n, p -> Obj("keeper", p, yaw = .4f + n * 1.3f, det = .5f).also { s.objs += it } }
    private val fly = at.map { p -> Obj("keeper", p, det = .5f).also { s.objs += it } }; private val hop = List(2) { Obj("keeper", det = .5f).also { s.objs += it } }
    private val plates = List(at.size * 2) { Obj("plate", det = .5f).also { o -> o.on = false; s.objs += o } }
    /** Where a weld is burning now, how brightly, and how much of the damage is still open. */
    class Weld { var at = V(0f, 0f, 0f); var out = V(0f, 0f, 1f); var burn = 0f; var hurt = 0f; var spot = V(0f, 0f, 0f); var u = V(1f, 0f, 0f); var v = V(0f, 1f, 0f) }
    val welds = List(at.size * 2) { Weld() }
    val pairs get() = still.zip(fly)
    private val arc: FloatArray; private var lit = false; init { s.lamp(V(0f, 0f, 0f), 4.5f, V(0f, 0f, 0f)); arc = s.lamps[s.lampCount - 1] }
    private fun arm(k: Int) = 1.0472f * k + .3f
    private fun nearest(x: V): Float { val a = atan2(x.z, x.x); return (0..5).map { arm(it) }.minByOrNull { 1f - cos(it - a) }!! }
    /** Where the fingers of one arm are when it is doing nothing. */
    private fun tip(a: Float) = V(cos(a) * 7.1f, -1.05f, sin(a) * 7.1f)
    /** Lays the hand at the end of arm [a] on the place [w], as far as [r]. */
    private fun touch(who: Obj, a: Float, w: V, r: Float) { who.arm = a; who.hand = M4.point(M4.inv(who.matrix()), w); who.reach = r }
    /** One repair, [t] seconds in: the plate comes in on the hand, goes down over the damage, and is welded round its edge. Then the hand lets go. */
    private fun mend(n: Int, doer: Obj, arm: Float, hurt: Obj, wound: V, face: V, t: Float) {
        val w = welds[n]; val m = hurt.matrix(); val p = M4.point(m, wound); val d = M4.dir(m, face).unit(); val u = (d cross V(0f, 1f, .01f)).unit(); val v = u cross d; w.out = d; w.u = u; w.v = v; w.spot = p
        val rest = M4.point(doer.matrix(), tip(arm)); val set = swell(-1.6f, 1.6f, t); val a = (t - 2f) * 1.85f; val seam = p + u * (.64f * cos(a)) + v * (.9f * sin(a)) + d * .16f
        val pl = plates[n]; pl.on = true; pl.pos = lerp(rest, p + d * .10f, set) + d * (1.3f * sin(3.1416f * set)); pl.yaw = atan2(d.x, d.z); pl.pitch = -asin(d.y.coerceIn(-1f, 1f)); pl.scale = swell(-3.4f, -2.2f, t); pl.glow = 1.6f - 1.45f * swell(4.6f, 6.4f, t)
        w.hurt = swell(-3.2f, -2.2f, t) * (1f - swell(.6f, 1.6f, t)); w.burn = swell(1.9f, 2.1f, t) * (1f - swell(5.3f, 5.5f, t)); w.at = seam
        val work = lerp(pl.pos + d * .15f, seam, swell(1.6f, 2f, t)); touch(doer, arm, lerp(work, rest, swell(5.5f, 7f, t)), 1f); hurt.glow = .22f + .14f * sin(t * 9f) * (1f - set) + 1.1f * swell(5f, 6.4f, t)
    }
    fun step(time: Float, away: Float) {
        for (n in at.indices) {
            val a = still[n]; val b = fly[n]; val c = ((time + off[n]) % 21f); val bob = V(0f, .35f * sin(time * .5f + n * 2f), 0f); a.pos = if (n == 0) at[0] else at[n] + bob; a.reach = 0f; b.reach = 0f; a.glow = 1f; b.glow = 1f
            // the damage lies in the gap between two arms, and the helper hangs below it, turned so an arm points up
            val gap = arm(if (n == 0) 0 else n) + .5236f; val out = V(cos(gap), 0f, sin(gap)); val wa = V(out.x * 2.62f, -.95f, out.z * 2.62f); val m = a.matrix(); val under = M4.point(m, V(out.x * 4.4f, -7.7f, out.z * 4.4f))
            // then it lies over on its side in front of the other's hand, and shows its own damage
            val reach = arm(if (n == 0) 5 else n + 2); val side = M4.dir(m, V(cos(reach), 0f, sin(reach))); val by = a.pos + side * 9.2f + V(0f, -.6f, 0f); val lie = atan2(-side.z, side.x)
            val rest = a.pos + side * 17f + V(0f, -9f, -5f)
            val g1 = swell(0f, 3.4f, c); val g2 = swell(9.4f, 12.2f, c); val g3 = swell(18.4f, 21f, c)
            b.pos = lerp(lerp(lerp(rest, under, g1), by, g2), rest, g3); b.roll = lerp(lerp(lerp(.2f, 1.5708f, g1), -1.5708f, g2), .2f, g3); b.yaw = lerp(lerp(.6f + n, lie, g1), lie, g2) + (.6f + n - lie) * g3; b.pitch = .25f * sin(g2 * 3.1416f)
            for (q in 0..1) { welds[n * 2 + q].burn = 0f; welds[n * 2 + q].hurt = 0f; plates[n * 2 + q].on = false }
            if (n == 0 && away > 0f) { b.pos = lerp(b.pos, rest + side * 9f, away); continue }
            if (c < 10.4f) mend(n * 2, b, nearest(M4.point(M4.inv(M4.trs(under, lie, 0f, 1.5708f, 1f)), M4.point(m, wa))), a, wa, V(out.x, -.35f, out.z), c - 3.4f) else if (c < 19.4f) mend(n * 2 + 1, a, reach, b, V(1.55f, -2.15f, .5f), V(.35f, -1f, .1f), c - 12.4f)
            if (n == 0) { val w = welds[if (c < 10.4f) 0 else 1]; val g = w.burn * (1.1f + .5f * sin(time * 61f) * sin(time * 23f)); val q = w.at + w.out * 1.6f; arc[0] = q.x; arc[1] = q.y; arc[2] = q.z; arc[4] = 1.5f * g; arc[5] = 1.25f * g; arc[6] = 1.0f * g; if (w.burn > .5f && !lit) s.ear("latch", .24f, 1.5f); lit = w.burn > .5f }
        }
        // two more carry plates from pair to pair
        for ((k, h) in hop.withIndex()) { val c = time / 13f + k * .5f + .2f; val i = floor(c).toInt(); val u = c - i
            fun stop(q: Int): V { return at[1 + (q + k) % 3] + V(3.2f, 9.6f, 2f) }
            h.pos = lerp(stop(i), stop(i + 1), swell(.45f, 1f, u)) + V(0f, 4f * sin(3.1416f * swell(.45f, 1f, u)), 0f); h.roll = -1.5708f + .5f * sin(3.1416f * swell(.45f, 1f, u)); h.yaw = 1.1f * k + .8f * swell(.45f, 1f, u) + i * .8f; val who = still[1 + (i + k) % 3]; val w = M4.point(who.matrix(), V(1.2f + .4f * sin(time * 2f), 2.5f, .3f)); touch(h, nearest(M4.point(M4.inv(h.matrix()), w)), w, swell(0f, .08f, u) * (1f - swell(.36f, .45f, u))) }
    }
    fun light(k: Ink, time: Float) {
        for ((n, w) in welds.withIndex()) {
            // the damage: a split in the shell with the heat showing through
            if (w.hurt > .02f) for (e in 0..1) { var q = w.spot + w.u * (-.62f + .25f * e) + w.v * (-.85f + .1f * e) + w.out * .12f; for (i in 1..6) { val z = w.spot + w.u * (-.62f + .25f * e + .17f * i + if (i % 2 == 0) .22f else -.20f) + w.v * (-.85f + .28f * i) + w.out * .12f; k.line3(q, z, 0xFF4A1E, w.hurt * (1.7f + .6f * sin(time * 11f + i))); q = z } }
            if (w.burn > 0f) for (i in 0..5) { val e = i * .5236f + time * 3f; val d = w.u * cos(e) + w.v * sin(e); val z = (.16f + .12f * sin(time * 47f + i * 2f)) * w.burn; k.line3(w.at - d * z, w.at + d * z, 0xFFFFFF, 3f) }
            if (w.burn > 0f) for (i in 0..21) { val s1 = floor(time * 14f + i * .37f)
                fun r(x: Float): Float { return (sin((s1 + i * 7.1f + n * 3.3f) * x) * 43758.5f) % 1f }
                val f = ((time * 14f + i * .37f) % 1f); val d = w.out * (.9f + .5f * r(1.7f)) + w.u * (1.4f * r(12.9f)) + w.v * (1.4f * r(78.2f)); val a = w.at + d * (.15f + 1.7f * f); k.line3(a, a + d * .30f, if (i % 3 == 0) 0xFFFFFF else 0xFFC066, 3.2f * (1f - f)) }
        }
        // and behind these, all the rest of them, in twos
        for (i in 0..69) { val a = (i * .61803f) % 1f; val b = (i * .75488f) % 1f; val c = (i * .56984f) % 1f; val z = -150f - 620f * c; val o = V(-z * (-.95f + 1.4f * a) + 6f * sin(time * .11f + i), -z * (-.36f + .72f * b) + 4f * sin(time * .17f + i * 2f), z); val e = time * (.25f + .2f * a) + i; val d = V(cos(e) * 2.6f, sin(e) * 1.4f, sin(e) * 2.6f); val g = .30f + .25f * a; k.line3(o + d, o + d + V(1.1f, .5f, 0f), 0xFFB070, g); k.line3(o - d, o - d + V(1.1f, -.4f, 0f), 0xC9B8A8, g); val w = sin(time * 1.3f + i * 2.1f); if (w > .55f) k.line3(o + d, o - d, 0xFFD9A0, (w - .55f) * 1.6f) }
    }
}
private fun orbit(c: V, r: Float, a0: Float, a1: Float, h0: Float, h1: Float, fov: Float = 32f, r1: Float = r): (Float) -> Cam = { t -> val a = lerp(a0, a1, t); val q = lerp(r, r1, t); Cam(c + V(sin(a) * q, lerp(h0, h1, t), cos(a) * q), c, fov) }
private fun dolly(a: V, b: V, l0: V, l1: V, f0: Float = 32f, f1: Float = f0): (Float) -> Cam = { t -> Cam(lerp(a, b, t), lerp(l0, l1, t), lerp(f0, f1, t)) }
private val BLUE = V(.22f, .48f, 1f); private val EARTH = { p: V, r: Float -> Globe(0f, p, r, "earth", atm = BLUE, cloud = .8f, night = 1f, lit = .6f, axis = V(.35f, 1f, .1f), dry = .75f) }
val SEATS = mapOf("VAEL" to V(-1.75f, 0f, -2.35f), "SAYER" to V(1.75f, 0f, -2.35f), "ZURI" to V(-2.65f, 0f, -.35f), "MUIR" to V(2.65f, 0f, -.35f), "DOC" to V(.95f, 0f, -3.05f))

/** Every place in the story. Units are metres unless a scene says otherwise. */
object Places {
    fun build(name: String, r: Record): Scene = Scene(name).apply {
        when (name) {
            "mine", "shaftrun" -> {
                sky = Sky.NONE; ambience = "mine"; key = V(1.5f, 1.05f, .65f); sun = V(.35f, .8f, .5f); rim = V(1f, .55f, .22f); amb = V(.075f, .058f, .05f); fogC = V(.035f, .019f, .010f); fog = .0050f; heroR = 78f; far = 900f; dust = .35f; dustC = V(1f, .7f, .4f)
                if (name == "mine") {
                    objs += Obj("opus", V(0f, 14f, 0f), pitch = PI.toFloat() / 2); objs += Obj("mine", scale = 1.35f, det = 2.2f)
                    lamp(V(17f, -26f, 17f), 30f, V(2.6f, 1.7f, 1f)); lamp(V(-17f, 34f, 16f), 30f, V(2.3f, 1.5f, .9f)); lamp(V(8f, 84f, 10f), 40f, V(.5f, .75f, 1.1f))
                    shot("shaft") { t -> val y = lerp(104f, 40f, t); Cam(V(sin(t * 1.2f) * 27f, y, cos(t * 1.2f) * 27f), V(-6f * t, y - 62f + 20f * t, 0f), 44f) }
                    shot("lift") { t -> val a = .26f + t * .53f; val y = lerp(34f, -34f, t); Cam(V(sin(a) * 33f, y, cos(a) * 33f), V(0f, y + 3f, 0f), 42f) }
                    shot("reveal") { t -> val a = 2.30f + t * .63f; val y = lerp(-44f, 66f, ease(t)); Cam(V(sin(a) * 32f, y, cos(a) * 32f), V(0f, y * .85f + 6f, 0f), 46f) }
                } else {
                    objs += Obj("opus").apply { plume = 0f }; for (k in 0..1) objs += Obj("mine", V(0f, 0f, -220f * k), pitch = -PI.toFloat() / 2, scale = 1.35f, det = 2.2f, only = 0)
                    lamp(V(20f, 26f, 30f), 40f, V(1.3f, .7f, .28f)); heroR = 70f; fog = .0032f
                    shot("run") { Cam(V(0f, 17f, 118f), V(0f, 2f, -60f), 42f) }
                }
            }
            "town" -> {
                room = true; near = .1f; far = 900f; hero = -1; shadows = false; ambience = "wind"; stars = 1.1f; milky = .02f; objs += Obj("town", det = 3f); key = V(.22f, .26f, .40f); sun = V(.35f, .8f, .45f); rim = V(.30f, .38f, .62f); amb = V(.030f, .034f, .050f); fog = .0016f; fogC = V(.020f, .018f, .026f); warm = V(1.02f, 1f, .98f)
                lamp(V(.2f, .55f, -1.0f), 1.5f, V(.85f, .60f, .38f)); lamp(V(-6f, 16f, -42f), 26f, V(.75f, .72f, .95f)); lamp(V(-6f, -34f, -28f), 26f, V(1.1f, .66f, .34f)); lamp(V(0f, 1.2f, -5f), 5f, V(.24f, .34f, .62f))
                cast += Actor("PIA", V(.95f, -.03f, -1.95f), -.16f); cast += Actor("DANA", V(-14f, 11f, -55.5f), .10f, scale = 25f); cast += Actor("COLE", V(2f, 11f, -55.5f), -.10f, scale = 25f)
                signs += Scene.Sign(V(-24f, 21.6f, -57f), "LIVE", 18f, Ink.RED); signs += Scene.Sign(V(1.5f, 21.6f, -57f), "19 SLEEPS TO GO", 18f, Ink.AMBER)
                shot("screen") { t -> Cam(V(-.5f + .2f * t, .25f, 2.2f - 1.5f * ease(t)), V(-6f, lerp(4f, 8f, t), -58f), lerp(44f, 34f, ease(t))) }
                shot("street") { t -> Cam(V(-1.8f + .9f * t, .55f, -2.75f), V(lerp(-12f, -5f, t), lerp(-46f, -30f, ease(t)), -46f), 48f) }
                shot("roof") { t -> Cam(V(.30f + .16f * t, .06f, -.62f - .22f * ease(t)), V(.98f, -.03f, -1.95f), 34f, focus = 1.3f) }
                shot("sky") { t -> Cam(V(-.3f, .3f, 1.0f), V(lerp(-6f, -2f, t), lerp(16f, 80f, ease(t)), -92f), 46f, focus = 40f) }
                shot("windows") { t -> Cam(V(2f - 2f * t, 5f + 15f * ease(t), 9f + 12f * ease(t)), V(0f, lerp(0f, -8f, t), -80f), 48f, focus = 40f) }
                fun flicker(t: Float) = .82f + .26f * sin(t * 2.3f) * sin(t * .91f + 1f) + .10f * sin(t * 7.7f)
                for (v in listOf("screen", "street", "roof", "sky", "windows")) live(v) { t -> objs[0].glow = if (v == "windows") flicker(t) else 1f }
            }
            "bridge" -> {
                room = true; chair = true; near = .05f; far = 3000f; ambience = "ship"; objs += Obj("bridge", det = .22f); hero = -1; shadows = false; key = V(.30f, .36f, .48f); sun = V(.1f, .5f, -1f); rim = V(.35f, .55f, .9f); amb = V(.045f, .052f, .068f)
                lamp(V(0f, 1.7f, -1.6f), 2.0f, V(.72f, .56f, .40f)); lamp(V(-2.9f, .25f, -1.9f), .9f, V(.20f, .50f, .85f)); lamp(V(2.9f, .25f, -1.6f), .9f, V(.95f, .55f, .20f)); lamp(V(.9f, .2f, -3.4f), .7f, V(.2f, .8f, .5f))
                for ((w, p) in SEATS) { val a = atan2(p.x, p.z); cast += Actor(w, V(p.x, -.06f, p.z), a, seated = true) }
                if (r["ch.umbra"] == 0 && r["ch.halite"] == 0) stars = 0f else { milky = .16f; globes += EARTH(V(-30f, -18f, -90f), 34f) }
                shot("seat") { t -> Cam(V(0f, .02f, 1.15f - .25f * t), V(0f, -.02f, -3f), 46f, focus = 3f) }
            }
            "earth", "earthsafe" -> {
                val safe = name == "earthsafe"; globes += EARTH(V(-130f, -560f, -520f), 560f); globes += Globe(0f, V(560f, 210f, -1500f), 42f, "moon"); objs += Obj("opus", yaw = if (safe) -2.4f else .5f, pitch = .06f).apply { plume = if (safe) 0f else .55f }
                sun = V(.75f, .50f, -.12f); key = V(3.0f, 2.8f, 2.5f); rim = V(.20f, .42f, .95f); amb = V(.030f, .055f, .11f); milky = .13f
                shot("earthrise") { t -> val a = 2.5f - 1.5f * ease(t); Cam(V(sin(a) * 120f, 10f + 34f * t, cos(a) * 120f), V(-10f + 10f * t, -14f + 8f * t, 0f), 38f) }
                if (!safe) { val cut = Obj("strata", V(0f, 330f, 0f), yaw = -.1f, det = .7f).apply { on = false; glow = 1f }; objs += cut; lamp(V(30f, 372f, 80f), 95f, V(.72f, .66f, .58f)); lamp(V(-70f, 350f, 70f), 70f, V(.30f, .42f, .55f))
                    shot("strata") { t -> cut.on = true; Cam(V(lerp(-88f, 34f, ease(t)), lerp(392f, 374f, t), lerp(196f, 158f, ease(t))), V(lerp(-6f, 2f, t), lerp(322f, 318f, t), 0f), 40f) }
                    glimmer("earthrise") { k, t -> survey(k, objs[0], globes[0], t) }; live("strata") { t -> cut.fade = .05f + .95f * ease(t / 3f); cut.scan = 1f - ease((t - 5f) / 5f) } }
                shot("over") { t -> val a = -.75f + .5f * t; Cam(V(sin(a) * 150f, 46f - 10f * t, cos(a) * 150f), V(-24f, -26f, -30f), 40f) }; shot("home") { t -> val a = -.3f + .5f * t; Cam(V(sin(a) * 130f, 30f, cos(a) * 130f), V(-20f, -30f + 10f * t, -30f), 40f) }
            }
            "umbra" -> {
                objs += Obj("umbra", det = 5f, scale = .62f).apply { turn = .010f }; objs += Obj("opus", V(-190f, 60f, 200f), yaw = -.75f).apply { plume = .12f }; globes += EARTH(V(1500f, 420f, -3600f), 52f); globes += Globe(0f, V(1950f, 520f, -4200f), 14f, "moon")
                sun = V(-.55f, .42f, .60f); key = V(3.5f, 3.2f, 2.8f); rim = V(.35f, .55f, .9f); amb = V(.020f, .026f, .036f); heroR = 190f; milky = .10f; dust = .5f; ambience = "cold"
                shot("approach") { t -> Cam(V(lerp(-300f, -330f, t), lerp(110f, 76f, t), lerp(560f, 330f, t)), V(lerp(-100f, -40f, t), 20f, lerp(60f, 0f, t)), 34f) }; shot("orbit", orbit(O, 400f, 2.5f, 2.9f, 90f, 30f)); val rim = floatArrayOf(147f, 143f, 153f, 141f, 132f, 136f, 147f, 151f, 159f, 154f, 154f, 169f, 183f, 192f, 171f, 109f, 64f, 86f, 132f, 123f, 121f, 89f, 94f, 95f, 101f, 144f, 148f, 150f, 154f, 140f, 160f, 168f, 179f, 177f, 187f, 193f, 177f, 163f, 177f, 180f, 181f, 169f, 158f, 144f, 142f, 143f, 145f, 136f); fun skin(a: Float): V { val l = (a - objs[0].yaw) / .1309f; val n = floor(l).toInt(); val q = lerp(rim[Math.floorMod(n, 48)], rim[Math.floorMod(n + 1, 48)], l - n) * .62f; return V(sin(a) * q * .989f, q * .149f + 1f, cos(a) * q * .989f) }
                glimmer("drift") { k, t -> for (n in 0..4) { val a = 3.42f + n * .115f; val c = skin(a); val heal = 1f - swell(n * 6f + 3f, n * 6f + 6.5f, t); if (heal > .02f) for (q in 0..5) { val u = c + V(sin(q * 2.1f + n) * 3f, -14f + q * 5.6f, cos(q * 1.7f + n) * 2f); k.line3(u, c + V(sin(q * 2.1f + 2.1f + n) * 3f, -8.4f + q * 5.6f, cos(q * 1.7f + 1.7f + n) * 2f), Ink.CYAN, .75f * heal) } }
                    val step = (t / 6f).coerceIn(0f, 4.6f); val w = floor(step) + ease((step - floor(step)) * 2.4f); val m = skin(3.42f - .115f + w * .115f + .115f * 0f) + V(0f, 9f * sin(t * 1.4f), 0f); val out = V(m.x, 0f, m.z).unit(); val side = V(out.z, 0f, -out.x); for (q in 0..3) k.ring3(m, side, V(0f, 1f, 0f), .7f + q * 1.1f, Ink.AMBER, 1f - q * .22f, 14); k.line3(m, m + side * (4f * sin(t * 5f)) + V(0f, 4f * cos(t * 4f), 0f), Ink.AMBER, .9f) }
                shot("homeward") { t -> Cam(V(lerp(-430f, -330f, t), lerp(150f, 118f, t), lerp(520f, 470f, t)), V(420f, 130f, -1000f), 38f) }; shot("drift", orbit(O, 390f, 3.5f, 3.95f, 50f, -20f)); shot("surface", orbit(V(10f, 0f, 0f), 330f, 2.3f, 2.62f, 90f, 60f, 32f, 270f))
            }
            "yard" -> {
                objs += Obj("yard", det = 7f, pitch = .10f, yaw = .35f); objs += Obj("opus", V(-280f, 40f, 860f), yaw = -.3f).apply { plume = .2f }; globes += Globe(0f, V(-1700f, -1250f, -3100f), 1500f, "ceres", tint = V(1.5f, 1.4f, 1.3f)); objs += Obj("traffic", V(260f, 110f, 700f), yaw = 1.2f, only = 1).apply { drift = V(-9f, 0f, -4f) }; objs += Obj("traffic", V(-240f, -80f, 520f), yaw = -1.9f, only = 5).apply { drift = V(12f, 2f, 3f) }
                sun = V(.7f, .5f, .55f); key = V(2.7f, 2.4f, 2.0f); rim = V(.3f, .4f, .65f); amb = V(.040f, .040f, .050f); heroR = 560f; far = 9000f; ambience = "machine"
                shot("ceres") { t -> Cam(V(lerp(470f, 330f, t), lerp(200f, 130f, t), lerp(1180f, 1080f, t)), V(-260f, -170f, -300f), 42f) }
                shot("arrive") { t -> Cam(V(lerp(-330f, -250f, t), lerp(78f, 60f, t), lerp(1180f, 760f, ease(t))), V(lerp(-120f, 0f, t), 0f, 180f), 38f) }
                val y = Stand(shots.getValue("ceres")(.5f)); val way = y.heading(y.r); val tug = guest("ceres", Obj("traffic", yaw = way, only = 5, scale = 1.1f, det = .8f)); val tow = guest("ceres", Obj("traffic", yaw = way + .06f, only = 1, scale = .95f, det = .8f).apply { glow = .05f })
                live("ceres") { t -> val x = -58f + t * 1.9f; tug.pos = y.at(172f, x + 50f, 14f + 1.2f * sin(t * .5f)); tow.pos = y.at(178f, x - 34f, 10f); tow.roll = .10f * sin(t * .21f) }
                glimmer("ceres") { k, t -> hose(k, tug.pos - y.r * 8f, tow.pos + y.r * 37f, Ink.AMBER, t, 1.5f) }
            }
            "yardhall" -> {
                room = true; near = .05f; far = 200f; sky = Sky.NONE; objs += Obj("yardhall", det = .5f); hero = -1; shadows = false; ambience = "hall"; key = V(.9f, .74f, .56f); sun = V(-.5f, .8f, .4f); rim = V(.5f, .75f, 1f); amb = V(.050f, .044f, .040f); fog = .018f; fogC = V(.045f, .034f, .026f)
                lamp(V(0f, 3f, -6f), 3.6f, V(.9f, .68f, .44f)); lamp(V(-1.6f, 1.2f, -1.2f), 1.5f, V(.9f, .60f, .36f)); lamp(V(2f, 1f, -10f), 3f, V(.35f, .6f, .9f)); cast += Actor("VARGA", V(.05f, -.02f, -1.75f), .08f)
                shot("varga") { t -> Cam(V(-.36f + .12f * t, .05f, .15f - .45f * t), V(.05f, -.07f, -1.75f), 26f) }
            }
            "saturn" -> {
                globes += Globe(0f, V(-820f, 210f, -2600f), 1000f, "saturn", lit = .55f, tint = V(1.25f, 1.12f, .92f), atm = V(.10f, .08f, .05f), ring = 1f, axis = V(.10f, 1f, .22f)); objs += Obj("gate", det = 5f); objs += Obj("opus", V(-60f, 40f, 380f), yaw = -.1f).apply { plume = .1f }
                sun = V(.62f, .36f, .38f); key = V(2.6f, 2.35f, 1.95f); rim = V(.35f, .6f, 1f); amb = V(.045f, .040f, .038f); heroR = 330f; far = 9000f; ambience = "cold"; dust = .8f; dustC = V(.9f, .85f, .75f)
                shot("ringfall") { t -> Cam(V(lerp(330f, 130f, t), lerp(150f, 70f, t), lerp(780f, 650f, t)), V(-420f, 60f, -1300f), 44f) }; road(this)
                shot("rings") { t -> Cam(V(lerp(-420f, -170f, t), lerp(210f, 72f, ease(t)), lerp(920f, 560f, t)), V(lerp(-300f, 0f, t), lerp(60f, 10f, t), 0f), 40f) }
            }
            "rail" -> { sky = Sky.RAIL; objs += Obj("opus").apply { plume = .7f }; sun = V(.2f, .7f, -.5f); key = V(.7f, 1.3f, 2.1f); rim = V(1.5f, .8f, .35f); amb = V(.05f, .09f, .14f); ambience = "rail"; go = 1f; shot("run") { Cam(V(0f, 24f, 128f), V(0f, 3f, -60f), 42f) } }
            "proxima" -> {
                globes += Globe(20f, V(-900f, 260f, -2800f), 560f, tint = V(1.5f, .42f, .12f), cloud = 1f, lit = 1.1f); globes += Globe(2f, V(1000f, -200f, -3300f), 130f, tint = V(.55f, .42f, .36f), cloud = .4f, night = .0f)
                val tend = Tending(this); objs += Obj("opus", V(-120f, 34f, -170f), yaw = 1.1f)
                sun = V(-.5f, .22f, -.55f); key = V(2.8f, 1.15f, .5f); rim = V(1.1f, .45f, .20f); amb = V(.120f, .098f, .118f); heroR = 14f; near = .3f; dust = .7f; dustC = V(1f, .55f, .3f); ambience = "machine"
                lamp(V(7f, 4f, 15f), 16f, V(.74f, .82f, .98f))
                shot("ember") { t -> Cam(V(lerp(24f, 12f, t), lerp(9f, 5f, t), lerp(44f, 34f, t)), V(-70f, 16f, -200f), 42f) }
                shot("swarm") { t -> Cam(V(lerp(38f, 14f, ease(t)), lerp(13f, 3f, t), lerp(56f, 32f, ease(t))), V(lerp(-10f, 1.5f, t), lerp(0f, -3.8f, t), lerp(-30f, 0f, t)), 38f) }
                live("swarm") { t -> tend.step(time, 0f) }; glimmer("swarm") { k, t -> tend.light(k, time) }
                val shade = Stand(shots.getValue("ember")(.6f)); val ship = guest("ember", Obj("opus", shade.at(150f, -18f, -10f), yaw = .9f, scale = .42f).apply { plume = 0f }); val star = (globes[0].pos - ship.pos).unit(); val sr = (star cross V(0f, 1f, 0f)).unit(); val su = sr cross star
                val guards = List(3) { guest("ember", Obj("keeper", yaw = it * 2.1f, det = .5f, scale = 1.5f).apply { turn = .04f }) }; fun post(n: Int, t: Float): V { val a = n * 2.0944f + .4f; val home = shade.at(110f, -60f + 62f * n, 34f - 30f * (n % 2)); return lerp(home, ship.pos + star * 40f + (sr * cos(a) + su * sin(a)) * 13f, swell(3f + n * 2f, 13f + n * 2f, t)) }
                live("ember") { t -> tend.step(time, swell(0f, 4f, t)); objs[objs.indexOfFirst { it.mesh == "opus" }].on = false; guards.forEachIndexed { n, g -> g.pos = post(n, t); g.glow = 1f + 1.2f * swell(12f, 18f, t) } }
                glimmer("ember") { k, t -> tend.light(k, time); val on = swell(13f, 19f, t); if (on > 0f) { val c = ship.pos + star * 40f; for (n in 0..2) { k.line3(guards[n].pos, guards[(n + 1) % 3].pos, Ink.AMBER, .7f * on); k.ring3(c, sr, su, 8f + 9f * n + .8f * sin(t * 1.3f + n), Ink.AMBER, on * (.55f - .13f * n)) }; for (n in 0..11) { val a = n * .5236f; val e = c + (sr * cos(a) + su * sin(a)) * 27f; val w = ((t * .35f + n * .37f) % 1f); k.line3(e + star * (60f * (1f - w)), e + star * (60f * (1f - w) - 9f), 0xFF7A3C, .7f * on * w); k.line3(e, e + (sr * cos(a) + su * sin(a)) * (26f * w) - star * (18f * w), 0xFF7A3C, .5f * on * (1f - w)) } } }
            }
            "wayport" -> {
                globes += Globe(20f, V(1100f, 340f, -3700f), 380f, tint = V(1.45f, .55f, .20f), lit = .9f); val c = arrayOf(V(.6f, .35f, .25f), V(.7f, .6f, .45f), V(.35f, .5f, .6f), V(.30f, .5f, .55f), V(.5f, .55f, .6f), V(.6f, .6f, .65f), V(.7f, .75f, .8f))
                for (k in 0..6) { val a = -2.5f + k * .27f; val d = 1500f + 260f * k; globes += Globe(2f, V(sin(a) * d - 300f, 300f - 40f * k, -cos(a * .35f) * d), 44f + 14f * (k * 3 % 4), tint = c[k], cloud = k * .37f, atm = if (k in 3..5) V(.12f, .2f, .3f) else O) }
                objs += Obj("wayport", det = 5f); objs += Obj("opus", V(-300f, 60f, 520f), yaw = -.5f).apply { plume = .15f }; for (k in 0..6) objs += Obj("traffic", V(-420f + 130f * k, -90f + 50f * (k * 3 % 5), 330f - 40f * (k % 3)), yaw = if (k % 2 == 0) 1.6f else -1.5f, only = 1 + k % 5, scale = .8f).apply { drift = V(if (k % 2 == 0) -13f else 14f, 0f, 1f) }
                sun = V(.45f, .25f, -.45f); key = V(1.5f, .85f, .50f); rim = V(1f, .52f, .26f); amb = V(.050f, .055f, .085f); heroR = 380f; far = 9000f; ambience = "port"; lamp(V(0f, 60f, 260f), 230f, V(.50f, .55f, .75f)); lamp(V(-220f, -160f, 160f), 190f, V(.9f, .45f, .35f)); shadows = false
                shot("quay") { t -> Cam(V(lerp(430f, 250f, t), lerp(150f, 80f, t), lerp(680f, 640f, t)), V(-60f, 0f, 0f), 42f) }
                shot("rise") { t -> Cam(V(lerp(-420f, -240f, t), lerp(-330f, 90f, ease(t)), lerp(560f, 640f, t)), V(0f, lerp(-170f, 10f, ease(t)), 0f), 42f) }
                val town = Harbourage(this); live("rise") { town.step(time) }; glimmer("rise") { k, _ -> town.light(k, time) }
                val q = Stand(shots.getValue("quay")(.6f)); val hd = q.heading(q.r); val leaf = guest("quay", Obj("traffic", q.at(150f, 12f, 17f), yaw = hd + .10f, only = 4, scale = 1.05f, det = .6f)); val liner = guest("quay", Obj("traffic", q.at(158f, 4f, -20f), yaw = hd - .06f, only = 2, scale = .95f, det = .8f))
                live("quay") { t -> town.step(time); leaf.glow = 1.1f + .8f * sin(t * .9f); liner.glow = .85f - .28f * sin(t * .9f); leaf.pos = q.at(150f, 12f, 17f + .8f * sin(t * .45f)) }
                glimmer("quay") { k, t -> town.light(k, time); hose(k, leaf.pos + q.r * 14f - q.u * 6f, liner.pos + q.r * 16f + q.u * 8f, Ink.GREEN, t, 3f); hose(k, liner.pos - q.r * 12f + q.u * 8f, leaf.pos - q.r * 16f - q.u * 6f, 0x7FA8FF, t, -3f) }
            }
            "listener" -> { budget = .032f; room = true; near = .05f; far = 60f; sky = Sky.NONE; objs += Obj("listener", det = .4f).apply { glow = .16f }; lamp(V(-.8f, .9f, -1.3f), .9f, V(.75f, .72f, .95f)); hero = -1; shadows = false; ambience = "cold"; key = V(.62f, .66f, .85f); sun = V(-.6f, .7f, .5f); rim = V(1f, .7f, .55f); amb = V(.018f, .018f, .026f); lamp(V(1.2f, 1.6f, -2f), 1f, V(.8f, .5f, .4f)); shot("listener") { t -> Cam(V(-.5f + .5f * t, .25f, 1.6f - 1.5f * ease(t)), V(0f, .22f, -2.8f), 30f) }; glimmer("listener") { k, _ -> voices(k, time) } }
            "orion" -> {
                sky = Sky.NEBULA; kind = 0f; image = "orion"; budget = .021f; colA = V(.95f, .30f, .26f); colB = V(.22f, .60f, .70f); objs += Obj("choir", det = 14f, yaw = 1.1f); objs += Obj("choir", V(-800f, 260f, -1300f), yaw = .7f, scale = .8f, det = 14f); objs += Obj("opus", V(-260f, 60f, 520f), yaw = -.7f, scale = .4f)
                sun = V(.3f, .6f, .5f); key = V(.9f, .85f, 1f); rim = V(1.1f, .5f, .5f); amb = V(.055f, .070f, .085f); heroR = 700f; far = 9000f; ambience = "cold"; shadows = false; dust = .6f; dustC = V(1f, .7f, .7f)
                objs[0].glow = 1f; shot("along") { t -> Cam(V(lerp(-760f, -420f, t), lerp(90f, 40f, t), lerp(1050f, 980f, t)), V(lerp(-250f, 60f, t), 0f, 0f), 40f) }; shot("veil") { t -> Cam(V(lerp(620f, 420f, t), lerp(330f, 260f, t), 1150f), V(-900f, 260f, -1300f), 46f) }; shot("clouds") { t -> Cam(V(lerp(-900f, -420f, t), lerp(-160f, 120f, t), lerp(1250f, 860f, ease(t))), V(lerp(-500f, 0f, ease(t)), lerp(160f, 10f, t), 0f), 40f) }
                val eye = shots.getValue("along")(.7f).eye; objs[0].beat = 0f; objs[1].beat = 2.4f; val pods = listOf(Pod(this, objs[0], { r["act.suture"] > 0 }) { eye }, Pod(this, objs[1], { true }) { objs.last().pos }); dustMove = V(sin(1.1f), 0f, cos(1.1f)) * 22f
                val v = Stand(shots.getValue("veil")(.6f)); for (q in listOf("clouds", "along")) { live(q) { pods.forEach { it.step(time) } }; glimmer(q) { k, t -> chord(k, objs[0], objs[1], v.r, v.u, t) } }; val me = guest("veil", Obj("opus", v.at(125f, 30f, 16f), yaw = v.heading(v.f * .8f - v.r), scale = .5f))
                live("veil") { t -> pods.forEach { it.step(time) }; objs[2].on = false; me.pos = Stand(shots.getValue("veil")(ease(t / 34f))).at(165f, -34f, 27f); val hush = 1f - swell(6f, 12f, t); me.plume = .9f * hush; me.glow = .12f + .88f * hush; val sing = 1.5f * swell(14f, 24f, t) * (.8f + .2f * sin(t * .8f)); objs[1].glow = .45f + sing; objs[0].glow = .30f + sing }
                glimmer("veil") { k, t -> val on = swell(14f, 22f, t); for (n in 0..4) { val w = ((t * .07f + n * .2f) % 1f); val o = lerp(objs[1].pos, me.pos, w * .9f); k.ring3(o, v.r, v.u, 330f * (1f - w) + 26f, Ink.PURPLE, on * .55f * sin(w * PI.toFloat())) } }
            }
            "harbor" -> { globes += Globe(1f, V(-260f, -420f, -980f), 620f, atm = V(.20f, .42f, .62f), axis = V(.3f, 1f, .2f), spin = .001f); globes += Globe(20f, V(2600f, 900f, -3000f), 130f, tint = V(1.5f, .85f, .42f), lit = 1f); objs += Obj("opus", yaw = .7f).apply { plume = .1f }; objs += Obj("dawn", V(330f, 130f, -620f), yaw = -.9f, det = 6f).apply { plume = .3f }
                sun = V(.72f, .34f, -.05f); key = V(2.9f, 2.15f, 1.35f); rim = V(.35f, .6f, .85f); amb = V(.045f, .065f, .085f); shot("limb") { t -> Cam(V(lerp(-120f, 50f, t), lerp(44f, 20f, t), lerp(190f, 165f, t)), V(-90f, -50f, -300f), 42f) }; shot("blue") { t -> val a = 1.9f - 1.35f * ease(t); Cam(V(sin(a) * 140f, 40f - 12f * t, cos(a) * 140f), V(-16f * t, -10f, 0f), 40f) } }
            "descent" -> { sky = Sky.LAND; kind = 0f; ambience = "wind"; objs += Obj("skiff", det = .5f); lamp(V(-4f, 8f, 17f), 19f, V(1.9f, 1.6f, 1.4f)); shadows = false; sun = V(.30f, .3f, -.8f); key = V(2.2f, 1.2f, .6f); rim = V(1.4f, .7f, .35f); amb = V(.30f, .25f, .24f); heroR = 12f; shot("run") { Cam(V(0f, 7f, 34f), V(0f, 1f, -20f), 42f) }; dust = .6f; dustC = V(1f, .7f, .5f) }
            "shore" -> { sky = Sky.LAND; kind = 0f; ambience = "surf"; room = true; hero = -1; shadows = false; key = V(1.5f, .8f, .4f); sun = V(.3f, .2f, -1f); amb = V(.08f, .06f, .07f); shot("shore") { t -> Cam(V(-4f + 5f * t, .0f, 6f - 5f * t), V(4f, .4f, -60f), 40f, focus = 8f) }; shot("home") { t -> Cam(V(6f - 5f * t, .2f + t, 8f), V(10f, 1.5f, -60f), 40f, focus = 8f) } }
            "pulsar" -> {
                sky = Sky.NEBULA; kind = 2f; colA = V(.75f, .26f, .20f); colB = V(.35f, .62f, 1.1f); globes += Globe(20f, V(0f, 70f, -640f), 26f, tint = V(.75f, 1.0f, 1.6f), lit = 2.0f); objs += Obj("chart", det = 2.4f); objs += Obj("opus", V(-130f, 10f, 130f), yaw = -.8f, scale = .7f)
                sun = V(.0f, .10f, -1f); key = V(1.7f, 2.2f, 3.4f); rim = V(.6f, .9f, 1.7f); amb = V(.055f, .045f, .050f); heroR = 215f; ambience = "pulsar"; lamp(V(70f, 90f, 150f), 150f, V(.95f, .62f, .34f)); shot("wind") { t -> Cam(V(lerp(400f, 300f, t), lerp(80f, 30f, t), lerp(380f, 330f, t)), V(-20f, 50f, -260f), 42f) }; shot("beam") { t -> val a = -.8f + .75f * ease(t); Cam(V(sin(a) * lerp(460f, 300f, t), lerp(-90f, 40f, t), cos(a) * lerp(460f, 300f, t)), V(0f, lerp(60f, 10f, t), 0f), 42f) }
                val book = Almanac(this); live("beam") { t -> book.count(time); book.sail(t) }; glimmer("beam") { k, t -> book.light(k, t, true) }
                val w = Stand(shots.getValue("wind")(.6f)); val lost = guest("wind", Obj("traffic", yaw = w.heading(w.r * -1f), only = 5, scale = .8f, det = .8f)); val lamp0 = V(0f, 134f, 0f)
                live("wind") { t -> book.count(time); lost.pos = w.at(190f, 74f - t * .9f, -34f + 1.5f * sin(t * .4f)); lost.glow = .5f + .9f * max(0f, sin(t * 1.05f - 1.2f)) }
                glimmer("wind") { k, t -> book.light(k, t, false); val b = max(0f, sin(t * 1.05f)); val d = lost.pos - lamp0; for (n in -2..2) { val e = lost.pos + w.u * (n * 2.6f); k.line3(lamp0, e, 0xFFD9A0, (.10f + .5f * b) * (1f - .3f * abs(n))) }; val ask = ((t * 1.05f - 1.2f) / 6.2832f % 1f + 1f) % 1f; k.ring3(lost.pos, w.r, w.u, 7f + 26f * ask, Ink.CYAN, .7f * (1f - ask)); k.ring3(lamp0 + d * .02f, w.r, w.u, 5f + 5f * b, 0xFFD9A0, .4f + .6f * b) }
            }
            "carina" -> { sky = Sky.NEBULA; kind = 1f; colA = V(1f, .34f, .20f); colB = V(.55f, .62f, .95f); objs += Obj("dawn", det = 6f, yaw = .8f, roll = .3f).apply { turn = .008f }; objs += Obj("opus", V(-190f, -30f, 330f), yaw = -.5f).apply { plume = .3f }; for (k in 0..13) objs += Obj("stone", V(sin(k * 2.1f) * 170f, 60f + cos(k * 1.7f) * 80f, 40f + sin(k * 3.3f) * 200f), scale = 5f + k % 4 * 3f, only = 2, yaw = k * 1f, det = .5f).apply { turn = .3f }
                sun = V(-.2f, .35f, -.7f); key = V(2.6f, 1.6f, 1.0f); rim = V(1.3f, .75f, .5f); amb = V(.055f, .042f, .055f); heroR = 380f; ambience = "machine"; lamp(V(-120f, 160f, 260f), 260f, V(.65f, .6f, .7f)); dust = 1f; dustC = V(1f, .6f, .4f); shot("beside") { t -> Cam(V(lerp(300f, 200f, t), lerp(120f, 60f, t), lerp(560f, 500f, t)), V(-30f, 0f, 0f), 42f) }; shot("lobes") { t -> Cam(V(lerp(-470f, -340f, t), lerp(-90f, -40f, t), lerp(660f, 600f, t)), V(-40f, 70f, -400f), 44f) }; shot("homunculus") { t -> Cam(V(lerp(-560f, -330f, t), lerp(190f, 90f, t), lerp(760f, 520f, ease(t))), V(lerp(-120f, 0f, t), 20f, 0f), 42f) }
                val c = Stand(shots.getValue("beside")(.6f)); val mine = guest("beside", Obj("opus", c.at(230f, -74f, -40f), yaw = c.heading(c.r * .7f + c.f * .5f), scale = .7f)); for (q in listOf("homunculus", "lobes")) glimmer(q) { k, _ -> coats(k, objs[0], time) }; live("beside") { t -> objs[1].on = false; val give = swell(4f, 16f, t); mine.glow = 1f - .72f * give; mine.plume = 0f; objs[0].glow = .22f + .95f * swell(7f, 20f, t) }
                glimmer("beside") { k, t -> coats(k, objs[0], time); val far1 = V(0f, 0f, 0f) + c.r * -16f + c.u * -8f; val from = mine.pos + c.r * 14f + c.u * 4f; val run = swell(1f, 5f, t); hose(k, from, lerp(from, far1, run), Ink.AMBER, t, 16f * run); if (run > .98f) for (n in 0..2) { val p = ((t * .3f + n * .33f) % 1f); k.ring3(far1, c.r, c.u, 4f + 26f * p, Ink.AMBER, .6f * (1f - p)) } } }
            "coldhall" -> { room = true; near = .05f; far = 120f; sky = Sky.NONE; objs += Obj("coldhall", det = .5f); hero = -1; shadows = false; ambience = "cold"; key = V(.52f, .70f, .95f); sun = V(.6f, .7f, .5f); rim = V(1f, .66f, .4f); amb = V(.024f, .032f, .044f); fog = .03f; fogC = V(.016f, .026f, .038f); lamp(V(1.4f, .3f, -3.2f), 1.5f, V(1f, .66f, .38f)); lamp(V(-1.3f, 1f, -6f), 2f, V(.3f, .6f, .9f)); cast += Actor("VARGA", V(.15f, -.18f, -1.7f), .12f); shot("varga") { t -> Cam(V(-.3f + .15f * t, .05f, .3f - .5f * t), V(.12f, -.15f, -1.7f), 25f) } }
            "hole" -> {
                sky = Sky.HOLE; image = "core"; budget = .04f; eyeScale = .035f; objs += Obj("orchard", V(0f, -6000f, 0f), det = 5f).apply { on = false }; objs += Obj("opus", V(40f, -14f, 300f), yaw = .35f, pitch = .05f).apply { plume = .15f }; sun = V(-.1f, .22f, -1f); key = V(2.8f, 1.6f, .72f); rim = V(1.9f, 1.05f, .5f); amb = V(.040f, .030f, .026f); heroR = 330f; hero = 1; ambience = "hole"; near = 1f; lamp(V(60f, 90f, 420f), 320f, V(.55f, .46f, .42f)); warm = V(1.02f, 1f, .97f)
                shot("horizon") { t -> Cam(V(lerp(-70f, 26f, t), lerp(66f, 26f, ease(t)), lerp(680f, 460f, ease(t))), V(0f, lerp(30f, 6f, t), 0f), 42f) }
                shot("orchard") { t -> objs[0].on = true; objs[0].pos = V(0f, 0f, 0f); objs[1].pos = V(-150f, 30f, 420f); hero = 0; Cam(V(lerp(-420f, -180f, t), lerp(-40f, 60f, t), lerp(980f, 690f, ease(t))), V(0f, lerp(60f, 0f, t), 0f), 42f) }
                val h = Stand(shots.getValue("orchard")(.6f)); val nest = List(8) { n -> guest("orchard", Obj("traffic", h.at(430f + 24f * (n % 3), -150f + 41f * n + 9f * sin(n * 2.3f), 62f - 34f * (n * 3 % 5)), yaw = n * 1.7f, pitch = .5f * sin(n * 1.3f), roll = n * .9f, only = 1 + n % 5, scale = .62f, det = .9f).apply { glow = .10f; turn = .006f }) }; val fell = guest("orchard", Obj("traffic", only = 1, scale = .9f, det = .8f).apply { glow = .12f })
                live("orchard") { t -> lean(this, objs[0], shots.getValue("orchard")(1f).eye, rise(4f, 26f, t)); val held = swell(9f, 17f, t); fell.pos = h.at(300f, lerp(104f - 3.4f * min(t, 17f), 44f, held), lerp(88f - 6.5f * min(t, 17f), 8f, held)); fell.yaw = 1f + .5f * min(t, 9f) * .3f; fell.roll = .3f * min(t, 9f) + 1.1f * ease((t - 9f) / 9f); fell.glow = .12f + .4f * held }
                glimmer("orchard") { k, t -> sap(k, objs[0], time); val root = objs[0].pos; for ((n, o) in nest.withIndex()) { val a = lerp(o.pos, root, .30f); hose(k, a, o.pos, 0x8CFFB0, t * .4f + n, -9f, .38f) }; val reach = swell(6f, 11f, t); for (n in -1..1) { val a = lerp(h.at(440f, 20f + 40f * n, -40f), root, .1f); hose(k, a, lerp(a, fell.pos + h.r * (9f * n), reach), 0x8CFFB0, t, 14f * n, .9f * reach) } }
            }
            "homefall" -> { globes += EARTH(V(0f, -620f, -1100f), 760f); globes += Globe(0f, V(-900f, 330f, -2300f), 60f, "moon"); objs += Obj("opus", V(-26f, -16f, 60f), yaw = .1f).apply { plume = .2f }; for (k in 0..11) objs += Obj("stone", V(-420f + 77f * k, 150f + 60f * (k * 5 % 4), -700f - 90f * (k * 3 % 5)), scale = 16f + 5f * (k % 3), only = 1, det = .35f).apply { turn = .05f }
                sun = V(.75f, .38f, .10f); key = V(3f, 2.8f, 2.4f); rim = V(.3f, .5f, 1f); amb = V(.035f, .055f, .10f); heroR = 90f; shot("arc") { t -> Cam(V(lerp(-150f, -40f, t), lerp(100f, 34f, t), lerp(330f, 230f, t)), V(lerp(40f, 0f, t), lerp(40f, 0f, t), -200f), 44f) } }
            "marsrain" -> { sky = Sky.LAND; kind = 2f; ambience = "rain"; rain = 1f; wet = 1f; room = true; hero = -1; shadows = false; key = V(.6f, .5f, .42f); sun = V(.25f, .7f, -.6f); amb = V(.09f, .075f, .07f); shot("rainwalk") { t -> Cam(V(-3f + 4f * t, .0f, 8f - 9f * t), V(3f, lerp(7f, 1.5f, ease(t)), -50f), 42f, focus = 7f) } }
            "twins" -> { budget = .034f; globes += Globe(2f, V(-500f, -620f, -1900f), 700f, tint = V(.35f, .48f, .55f), cloud = 1.1f, atm = V(.14f, .24f, .34f)); objs += Obj("traffic", V(-22f, 6f, 0f), yaw = .1f, only = 2, scale = 1.2f, det = .8f); objs += Obj("traffic", V(26f, -8f, -12f), yaw = 3.0f, only = 2, scale = 1.2f, det = .8f); objs += Obj("opus", V(-90f, 40f, 150f), yaw = -.6f, scale = .5f); objs += Obj("traffic", V(2f, 2f, 4f), yaw = 1.57f, only = 5, scale = .22f).apply { drift = V(.8f, 0f, 0f) }
                sun = V(.5f, .4f, .3f); key = V(2.1f, 1.25f, .75f); rim = V(.8f, .5f, .35f); amb = V(.05f, .055f, .075f); heroR = 70f; shot("twins", orbit(V(2f, 0f, 0f), 150f, -.6f, .15f, 30f, 14f, 36f, 105f)); val war = PoliteWar(this); live("twins") { war.step(time) }; glimmer("twins") { k, _ -> war.light(k, time) } }
            "house" -> { globes += Globe(20f, V(900f, 340f, -2400f), 260f, tint = V(1.4f, .42f, .13f), lit = .8f); globes += Globe(2f, V(-420f, -900f, -1500f), 860f, tint = V(.45f, .34f, .32f), cloud = .8f, atm = V(.12f, .05f, .04f)); objs += Obj("house", det = .8f, yaw = PI.toFloat() + .2f); sun = V(.6f, .4f, -.4f); key = V(1.7f, .75f, .4f); rim = V(1f, .45f, .22f); amb = V(.04f, .04f, .06f); heroR = 15f; near = .2f; ambience = "machine"; lamp(V(4f, 7f, 14f), 9f, V(.55f, .6f, .75f)); shot("door") { t -> Cam(V(lerp(-20f, -8f, t), lerp(9f, 6f, t), lerp(44f, 25f, ease(t))), V(0f, 4f, 0f), 38f) }; val nurse = Nurse(this, objs[0]); live("door") { nurse.step(time) }; glimmer("door") { k, _ -> nurse.light(k, time) } }
            "liner" -> { objs += Obj("traffic", only = 2, yaw = .9f, det = .8f); objs += Obj("wayport", V(500f, -80f, -1100f), scale = .9f, det = 5f); globes += Globe(20f, V(-1500f, 500f, -3300f), 210f, tint = V(1.45f, .55f, .20f)); sun = V(-.5f, .4f, .3f); key = V(2.0f, 1.2f, .75f); rim = V(.45f, .55f, .9f); amb = V(.05f, .055f, .08f); heroR = 52f; ambience = "hall"; shadows = false; shot("promenade", orbit(O, 105f, -.4f, .35f, 22f, 8f, 36f, 74f)); val nine = Twice(this, objs[0]); live("promenade") { nine.step(time) } }
            "tidelands" -> { sky = Sky.LAND; kind = 1f; ambience = "wind"; room = true; near = .05f; hero = -1; shadows = false; key = V(1.25f, .36f, .16f); sun = V(-.7f, .35f, .5f); rim = V(1.4f, .34f, .12f); amb = V(.055f, .045f, .075f); cast += Actor("ELDER", V(.32f, .0f, -1.75f), -.12f); shot("dusk") { t -> Cam(V(-.5f + .4f * t, .05f, 1.2f - 1.2f * ease(t)), V(.12f, .02f, -3f), 30f, focus = 2f) }; val row = Handing(this); live("dusk") { row.step(time) }; glimmer("dusk") { k, _ -> row.light(k, time) } }
            "barge" -> { globes += Globe(0f, V(-600f, -700f, -1700f), 800f, "ceres", tint = V(1.4f, 1.3f, 1.2f)); objs += Obj("traffic", only = 1, yaw = 1.0f, det = .8f).apply { glow = .25f; turn = .02f }; objs += Obj("opus", V(-90f, 30f, 90f), yaw = -.7f, scale = .6f); sun = V(.6f, .3f, -.3f); key = V(1.8f, 1.7f, 1.6f); rim = V(.4f, .5f, .7f); amb = V(.03f, .035f, .045f); heroR = 45f; ambience = "cold"; shot("vigil", orbit(O, 104f, .5f, .95f, 14f, 24f, 34f)); shot("barge", orbit(O, 110f, -1f, -.35f, 26f, 10f, 36f, 70f)); val way = LongWay(this, objs[0]); live("barge") { way.step(time, 0f) }; live("vigil") { t -> way.step(time, rise(5f, 19f, t)) } }
            "cast" -> { stars = 0f; milky = 0f; room = true; near = .05f; far = 40f; hero = -1; shadows = false; ambience = "hall"; key = V(.8f, .74f, .68f); rim = V(.3f, .5f, .8f); amb = V(.05f, .055f, .07f)
                for ((k, w) in listOf("VAEL", "SAYER", "DOC", "MUIR", "ZURI", "RUTH", "VARGA", "NINE", "ELDER", "PIA", "DANA", "COLE").withIndex()) { val x = k * 2f; cast += Actor(w, V(x, 0f, 0f), 0f); shot(w) { t -> Cam(V(x + .32f - .5f * t, .02f, 1.35f), V(x, -.10f, 0f), 27f) } } }
            "title" -> { objs += Obj("opus", yaw = .5f).apply { turn = .035f; plume = .12f }; globes += EARTH(V(270f, -330f, -900f), 420f); sun = V(-.6f, .42f, .25f); key = V(3f, 2.7f, 2.3f); rim = V(.2f, .45f, .95f); amb = V(.028f, .040f, .070f); milky = .16f; ambience = "ship"; shot("title") { t -> Cam(V(-16f, 24f, 178f - 20f * t), V(-34f, 4f, 0f), 34f) } }
            // ---- the voyages: places with nothing to do in them
            "v.jupiter" -> { globes += Globe(0f, V(-520f, 150f, -2100f), 900f, "jupiter", tint = V(1.25f, 1.15f, 1.0f), atm = V(.10f, .08f, .06f), axis = V(.05f, 1f, .06f), spin = .0015f); globes += Globe(2f, V(640f, 40f, -1700f), 62f, tint = V(.95f, .78f, .34f), cloud = .3f); globes += Globe(2f, V(900f, 260f, -2500f), 52f, tint = V(.95f, .90f, .82f), cloud = 1.7f)
                objs += Obj("opus", yaw = .95f).apply { plume = .22f }; objs += Obj("traffic", V(-150f, -34f, -120f), yaw = 1.5f, only = 1, det = .8f).apply { drift = V(-3f, 0f, 0f); plume = .3f }; sun = V(.72f, .32f, .50f); key = V(2.4f, 2.1f, 1.8f); rim = V(.75f, .55f, .38f); amb = V(.045f, .040f, .036f); ambience = "ship"; time = 42f // the great storm is on the near side
                shot("glide") { t -> Cam(V(lerp(-150f, 120f, t), lerp(46f, 20f, t), lerp(190f, 160f, t)), V(lerp(-60f, -20f, t), 14f, -60f), 42f) }
                val pip = guest("glide", Obj("traffic", only = 5, scale = .28f, det = .8f).apply { glow = 1.6f }); live("glide") { t -> val u = swell(13f, 33f, t); val a = objs[0].pos + V(-10f, -4f, 6f); val b = objs[1].pos + V(20f, 6f, 12f); pip.pos = lerp(a, b, u) + V(0f, 14f * sin(u * PI.toFloat()), 26f * sin(u * PI.toFloat())); pip.yaw = atan2(-(b - a).x, -(b - a).z) }
                glimmer("glide") { k, t -> val u = swell(13f, 33f, t); if (u > .01f && u < .99f) k.ring3(pip.pos, V(1f, 0f, 0f), V(0f, 1f, 0f), 3f + 2f * ((t * .8f) % 1f), Ink.AMBER, .8f * (1f - (t * .8f) % 1f), 18) } }
            "v.io" -> { globes += Globe(0f, V(2300f, 900f, -5600f), 2700f, "jupiter", tint = V(1.0f, .92f, .80f), axis = V(.05f, 1f, .06f), lit = .8f); globes += Globe(2f, V(-330f, -430f, -1050f), 560f, tint = V(1.05f, .84f, .34f), cloud = .3f, night = .8f, atm = V(.05f, .04f, .015f)); objs += Obj("opus", V(20f, 6f, 0f), yaw = 1.2f).apply { plume = .2f }
                sun = V(.85f, .30f, -.05f); key = V(2.6f, 2.3f, 1.9f); rim = V(.7f, .5f, .3f); amb = V(.045f, .036f, .028f); ambience = "cold"; time = 40f; shot("pass") { t -> Cam(V(lerp(150f, -70f, t), lerp(60f, 34f, t), lerp(170f, 185f, t)), V(lerp(0f, -30f, t), -10f, -40f), 44f) } }
            "v.pale" -> { globes += Globe(20f, V(0f, 60f, -4200f), 24f, tint = V(1.6f, 1.45f, 1.15f), lit = 1.6f); globes += Globe(20f, V(430f, 30f, -4200f), 9f, tint = V(.45f, .95f, 2.4f), lit = 2.6f); objs += Obj("opus", V(-70f, -26f, -40f), yaw = .3f).apply { plume = .08f }; sun = V(0f, .10f, -1f); key = V(1.5f, 1.4f, 1.2f); rim = V(.9f, .8f, .65f); amb = V(.020f, .024f, .034f); milky = .22f; dust = .5f; ambience = "cold"
                shot("back") { t -> Cam(V(lerp(-20f, 30f, t), lerp(16f, 8f, t), lerp(150f, 180f, t)), V(lerp(30f, 14f, t), 6f, -300f), 40f) } }
            "v.alpha" -> { globes += Globe(20f, V(-900f, 260f, -2900f), 300f, tint = V(1.5f, 1.28f, .90f), cloud = .5f); globes += Globe(20f, V(1050f, -160f, -3900f), 230f, tint = V(1.5f, .82f, .40f), cloud = .4f); objs += Obj("opus", yaw = -.9f).apply { plume = .15f }; sun = V(-.45f, .25f, -.65f); key = V(2.7f, 2.3f, 1.7f); rim = V(1.3f, .75f, .40f); amb = V(.045f, .040f, .040f); milky = .16f; ambience = "ship"
                shot("rise") { t -> Cam(V(lerp(110f, 20f, t), lerp(-46f, 40f, ease(t)), lerp(190f, 170f, t)), V(0f, lerp(20f, 6f, t), -80f), 44f) } }
            "v.sails" -> { globes += Globe(20f, V(-1300f, 520f, -4200f), 170f, tint = V(1.5f, 1.25f, .88f), cloud = .4f); for (k in 0..8) objs += Obj("traffic", V(-190f + 74f * (k * 4 % 9), -60f + 38f * (k * 5 % 6), -60f - 92f * k), yaw = -.35f + .05f * (k % 3), pitch = .10f * (k % 2), only = 3, scale = .85f + .1f * (k % 3), det = .8f).apply { drift = V(1.6f, .3f, .9f); turn = .004f }
                objs += Obj("opus", V(96f, -44f, 70f), yaw = -.5f, scale = .5f).apply { plume = .1f }; sun = V(-.4f, .4f, .35f); key = V(2.5f, 2.2f, 1.7f); rim = V(1.1f, .85f, .55f); amb = V(.050f, .050f, .060f); milky = .20f; heroR = 160f; ambience = "cold"; shot("fleet") { t -> Cam(V(lerp(-150f, 40f, t), lerp(60f, 24f, t), lerp(250f, 200f, t)), V(lerp(-30f, 10f, t), 24f, -200f), 44f) }
                val sails = objs.filter { it.mesh == "traffic" }; val was = sails.map { it.yaw }; val wee = guest("fleet", Obj("traffic", V(-24f, -4f, -84f), yaw = -.3f, only = 3, scale = .30f, det = .8f).apply { drift = V(1.6f, .3f, .9f) }); live("fleet") { t -> sails.forEachIndexed { n, o -> if (n % 3 != 1) { val w = (t - 9f - n * 1.1f); o.yaw = was[n] + 1.2f * swell(0f, 5f, w) * (1f - .8f * swell(20f, 27f, w)) } }; wee.glow = 1f + 1.6f * swell(12f, 20f, t) }
                glimmer("fleet") { k, t -> val on = swell(12f, 19f, t); val d = (globes[0].pos - wee.pos).unit(); for (n in 0..6) { val a = n * .8976f; val e = wee.pos + V(cos(a) * 9f, sin(a) * 9f, 0f); val u = (t * .22f + n * .31f) % 1f; k.line3(e + d * (260f * (1f - u)), e + d * (260f * (1f - u) - 34f), 0xFFD98A, .75f * on * u) } } }
            "v.rogue" -> { exposure = .5f; globes += Globe(2f, V(-240f, -200f, -1500f), 820f, tint = V(.055f, .068f, .10f), cloud = .7f, night = .62f, atm = V(.03f, .20f, .15f)); objs += Obj("opus", V(30f, 10f, 0f), yaw = .8f).apply { plume = .12f }; sun = V(.70f, .55f, .30f); key = V(.42f, .50f, .72f); rim = V(.15f, .60f, .45f); amb = V(.022f, .030f, .040f); milky = .34f; ambience = "cold"
                shot("dark") { t -> Cam(V(lerp(120f, -40f, t), lerp(30f, 54f, t), lerp(180f, 200f, t)), V(-10f, 0f, -80f), 44f) }
                val b = Stand(shots.getValue("dark")(.6f)); val lamp1 = guest("dark", Obj("traffic", b.at(120f, 44f, -10f), yaw = 1.2f, pitch = .2f, only = 6, scale = 1.1f, det = .8f).apply { turn = .10f }); live("dark") { t -> lamp1.glow = .25f + 1.1f * max(0f, sin(t * .9f)) }
                glimmer("dark") { k, t -> for (n in 0..2) { val u = ((t * .9f / 6.2832f + .5f - n * .16f) % 1f + 1f) % 1f; k.ring3(lamp1.pos, b.r, b.u, 6f + 60f * u, 0xFFD9A0, .55f * (1f - u) * (1f - u)) } } }
            "v.shore" -> { globes += Globe(2f, V(0f, -1520f, -1050f), 1500f, tint = V(.26f, .46f, .60f), cloud = 2.3f, atm = V(.34f, .20f, .12f)); globes += Globe(20f, V(-900f, 330f, -3900f), 330f, tint = V(1.45f, .55f, .20f), lit = .95f); globes += Globe(2f, V(1150f, 640f, -3300f), 90f, tint = V(.7f, .6f, .45f), cloud = .4f); globes += Globe(2f, V(640f, 820f, -4300f), 60f, tint = V(.6f, .35f, .25f), cloud = 1.1f)
                objs += Obj("traffic", V(-40f, 0f, -60f), yaw = 1.35f, only = 2, det = .8f).apply { drift = V(-1.4f, 0f, 0f) }; objs += Obj("opus", V(110f, 40f, -150f), yaw = 1.2f, scale = .7f).apply { plume = .15f }; sun = V(-.45f, .16f, -.55f); key = V(2.1f, .95f, .50f); rim = V(1.2f, .55f, .28f); amb = V(.050f, .052f, .075f); ambience = "port"; shot("skim") { t -> Cam(V(lerp(110f, -30f, t), lerp(34f, 22f, t), lerp(150f, 130f, t)), V(lerp(-20f, -30f, t), 6f, -120f), 44f) } }
            "v.pod" -> { globes += Globe(20f, V(1300f, 300f, -4000f), 210f, tint = V(1.45f, .55f, .20f), lit = .9f); val sizes = floatArrayOf(1.5f, .42f, .34f, .48f, .30f, 1.15f, .38f); val at = arrayOf(V(0f, 0f, 0f), V(42f, 20f, 26f), V(58f, -12f, 12f), V(-34f, -24f, 40f), V(-52f, 14f, 34f), V(-130f, 40f, -120f), V(-86f, 22f, -84f))
                for (k in 0..6) objs += Obj("traffic", at[k], yaw = 1.05f + .06f * (k % 3 - 1), pitch = .05f * (k % 2), only = 4, scale = sizes[k], det = .6f).apply { drift = V(-1.7f, .12f * (k % 3 - 1), -.9f); glow = 1.3f }; sun = V(.5f, .45f, .35f); key = V(1.6f, 1.15f, .85f); rim = V(.35f, .85f, .65f); amb = V(.045f, .070f, .070f); milky = .30f; heroR = 90f; dust = .7f; dustC = V(.6f, 1f, .8f); ambience = "cold"
                shot("swim") { t -> Cam(V(lerp(96f, 10f, t), lerp(34f, 16f, t), lerp(120f, 112f, t)), V(lerp(0f, -40f, t), 0f, -24f), 42f) }
                val pod = objs.filter { it.mesh == "traffic" }; live("swim") { t -> pod[0].glow = .8f + 1.2f * max(0f, sin(t * .7f)); val slow = .5f + .5f * sin(t * .22f); pod[0].drift = V(-1.7f, 0f, -.9f) * (1f - .55f * slow); for (n in 1..4) { pod[n].glow = .8f + 1.3f * max(0f, sin(t * .7f - .9f - n * .35f)); pod[n].drift = V(-1.7f, .5f * sin(t * .6f + n * 1.7f), -.9f) * (1f + .12f * slow); pod[n].roll = .35f * sin(t * .5f + n) } }
                glimmer("swim") { k, t -> for (n in 0..4) { val o = pod[n]; val u = (((t * .7f - (if (n == 0) 0f else .9f + n * .35f)) / 6.2832f) % 1f + 1f) % 1f; k.ring3(o.pos, V(.8f, 0f, .6f), V(0f, 1f, 0f), 14f * o.scale + 20f * o.scale * u, Ink.GREEN, .32f * (1f - u)) } } }
            "v.port" -> { globes += Globe(20f, V(1500f, 500f, -4300f), 300f, tint = V(1.45f, .55f, .20f), lit = .9f); objs += Obj("wayport", V(0f, -40f, -900f), scale = .8f, det = 7f); for (k in 0..11) { val out = k % 2 == 0; objs += Obj("traffic", V(-420f + 78f * k, -70f + 26f * (k * 5 % 7), -480f + 62f * (k * 3 % 8)), yaw = if (out) 1.25f else -1.75f, only = 1 + k % 5, scale = .55f, det = 1f).apply { drift = V(if (out) -7f else 7f, 0f, if (out) 2f else -2f) } }
                sun = V(.45f, .25f, -.45f); key = V(1.5f, .85f, .50f); rim = V(1f, .52f, .26f); amb = V(.055f, .058f, .085f); heroR = 380f; far = 9000f; shadows = false; ambience = "port"; lamp(V(0f, 40f, -620f), 260f, V(.50f, .55f, .75f)); shot("far") { t -> Cam(V(lerp(-200f, 60f, t), lerp(60f, 110f, t), lerp(300f, 240f, t)), V(0f, -20f, -700f), 40f) } }
            "v.fornax", "v.abell" -> { val near1 = name == "v.fornax"; image = if (near1) "fornax" else "abell"; imageOn = if (near1) 1.7f else 2.2f; imageSize = if (near1) .62f else .78f; imageDir = V(0f, .04f, -1f); milky = 0f; stars = .5f; objs += Obj("opus", if (near1) V(-58f, -40f, -20f) else V(64f, -34f, -60f), yaw = if (near1) .5f else -.7f, scale = .6f).apply { plume = .05f; turn = .004f }; sun = V(.3f, .5f, -.6f); key = V(.62f, .64f, .75f); rim = V(.55f, .58f, .72f); amb = V(.020f, .022f, .030f); ambience = "cold"
                shot(if (near1) "drift" else "deep") { t -> Cam(V(lerp(-14f, 14f, t), lerp(6f, 0f, t), lerp(170f, 150f, t)), V(lerp(-22f, 20f, t), lerp(2f, 10f, t), -200f), lerp(46f, 38f, t)) } }
            "v.dwarf" -> { globes += Globe(20f, V(-140f, 60f, -1500f), 46f, tint = V(1.0f, 1.25f, 1.7f), lit = 1.8f); for (k in 0..15) { val a = k * .41f; objs += Obj("stone", V(sin(a) * (330f + 26f * (k % 4)) - 90f, 30f + sin(a * 2f) * 16f, -900f + cos(a) * 420f), yaw = k * 1.3f, scale = 5f + 3f * (k % 4), only = 1 + k % 2, det = .5f).apply { turn = .08f } }
                objs += Obj("opus", V(40f, -14f, -10f), yaw = .7f, scale = .8f).apply { plume = .08f }; sun = V(-.1f, .10f, -1f); key = V(1.3f, 1.7f, 2.5f); rim = V(1.6f, 2.3f, 3.6f); amb = V(.075f, .095f, .14f); milky = .20f; ambience = "cold"; shot("ember") { t -> Cam(V(lerp(90f, -30f, t), lerp(24f, 44f, t), lerp(180f, 160f, t)), V(-10f, 10f, -200f), 42f) }
                val kin = List(9) { n -> guest("ember", Obj("traffic", only = 1 + n % 5, scale = .95f, det = .9f).apply { glow = 1.2f }) }; live("ember") { t -> kin.forEachIndexed { n, o -> val a = n * .698f + t * .006f; o.pos = V(-120f + sin(a) * 150f, 44f + 30f * sin(n * 2.2f), -620f + cos(a) * 110f); val d = globes[0].pos - o.pos; o.yaw = atan2(-d.x, -d.z); o.glow = .45f + 1.3f * max(0f, sin(t * .5f - n * .698f)).pow(3) } } }
            "v.convoy" -> { globes += Globe(0f, V(700f, -260f, -3000f), 1150f, "neptune", tint = V(1.0f, 1.25f, 1.15f), atm = V(.10f, .26f, .32f), axis = V(.2f, 1f, .1f)); for (k in 0..14) { val out = k % 2 == 0; objs += Obj("traffic", V(-300f + 128f * (k * 4 % 11) * .5f + 12f * k, -56f + 24f * (k * 5 % 6) + if (out) 8f else -8f, 10f - 46f * k), yaw = if (out) 1.45f else -1.65f, only = 1 + k * 3 % 5, scale = .75f, det = .8f).apply { drift = V(if (out) -9f - k % 3 else 8f + k % 4, 0f, 0f); plume = .4f } }
                sun = V(-.55f, .35f, .45f); key = V(2.1f, 1.35f, .90f); rim = V(.35f, .75f, .85f); amb = V(.050f, .060f, .075f); heroR = 160f; ambience = "port"; shot("lane") { t -> Cam(V(lerp(-60f, 40f, t), lerp(38f, 20f, t), lerp(190f, 170f, t)), V(lerp(20f, 0f, t), 0f, -160f), 46f) }
                val lane = objs.filter { it.mesh == "traffic" }; val speed = lane.map { it.drift }; val x = Stand(shots.getValue("lane")(.5f)); val a = x.at(118f, 66f, -36f); val z = x.at(215f, -70f, 46f); val kin = floatArrayOf(.95f, .34f, .28f).mapIndexed { n, q -> guest("lane", Obj("traffic", yaw = x.heading(z - a), pitch = .25f, only = 4, scale = q, det = .6f)) to V(13f, -7f, 4f) * n.toFloat() }
                live("lane") { t -> val go = 1f - swell(12f, 17f, t) + swell(46f, 52f, t); lane.forEachIndexed { n, o -> o.drift = speed[n] * go; o.glow = .45f + .55f * go }; kin.forEachIndexed { n, (o, off) -> val u = ((t - 15f - n * 1.5f) / 34f).coerceIn(-.1f, 1.2f); o.pos = lerp(a, z, u) + off + V(0f, 2f * sin(t * .8f + n), 0f); o.on = t > 13f; o.glow = 1.1f + .7f * sin(t * 1.1f - n * .8f); o.roll = .2f * sin(t * .6f + n) } } }
            "v.rings" -> { globes += Globe(0f, V(-520f, 40f, -2500f), 1000f, "uranus", tint = V(.75f, 1.05f, 1.30f), atm = V(.10f, .22f, .34f), ring = 1f, axis = V(.05f, 1f, .13f)); for (k in 0..17) objs += Obj("stone", V(-330f + 83f * (k * 5 % 9), -58f - 9f * (k % 4), -40f - 66f * (k * 7 % 11)), yaw = k * .9f, scale = 3f + 3.2f * (k * 3 % 4), only = 1, det = .5f).apply { turn = .05f; drift = V(1.1f, 0f, .2f) }; objs += Obj("opus", V(30f, 4f, -20f), yaw = 1.0f, scale = .8f).apply { plume = .1f }
                sun = V(.62f, .36f, .38f); key = V(2.4f, 2.25f, 2.0f); rim = V(.35f, .6f, .9f); amb = V(.040f, .045f, .055f); dust = 1f; dustC = V(.85f, .95f, 1f); ambience = "cold"; shot("plane") { t -> Cam(V(lerp(-110f, 90f, t), lerp(52f, 26f, t), lerp(180f, 165f, t)), V(lerp(-40f, 0f, t), 0f, -120f), 44f) } }
            "v.quiet" -> { milky = 6f; objs += Obj("opus", V(260f, -34f, 40f), yaw = .4f, scale = .7f).apply { turn = .006f }; sun = V(.2f, .5f, .6f); key = V(.55f, .60f, .75f); rim = V(.35f, .40f, .55f); amb = V(.020f, .024f, .034f); ambience = "cold"; shot("still") { t -> val a = -.5f + .5f * t; Cam(V(0f, 0f, 0f), V(cos(a) * 100f, 2f + 10f * t, sin(a) * 100f), 52f) } }
            else -> error("No such place: $name")
        }
        if (shots.isEmpty()) shot("still") { Cam(V(0f, 0f, 1f), O) }
    }
    val ALL = listOf("town", "mine", "shaftrun", "bridge", "earth", "earthsafe", "umbra", "yard", "yardhall", "saturn", "rail", "proxima", "wayport", "listener", "orion", "harbor", "descent", "shore", "pulsar", "carina", "coldhall", "hole", "homefall", "marsrain", "twins", "house", "liner", "tidelands", "barge", "title", "cast") + listOf("jupiter", "io", "pale", "alpha", "sails", "rogue", "shore", "pod", "port", "fornax", "abell", "dwarf", "convoy", "rings", "quiet").map { "v.$it" }
    /** Where each model lives, for the museum. */
    val HOME = linkedMapOf("town" to "town", "opus" to "earth", "mine" to "mine", "bridge" to "bridge", "umbra" to "umbra", "yard" to "yard", "yardhall" to "yardhall", "gate" to "saturn", "keeper" to "proxima", "wayport" to "wayport", "choir" to "orion", "chart" to "pulsar", "dawn" to "carina", "coldhall" to "coldhall", "orchard" to "hole", "house" to "house", "skiff" to "descent", "strata" to "earth")
}
