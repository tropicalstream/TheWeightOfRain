package com.rayneo.weightofrain

import kotlin.math.*

/** A player with a neck, one finger and nothing else: head pose, horizontal slides and taps. */
class Pilot {
    /** On camera the player moves like a person: the neck has weight, and a finger takes its time. */
    var gentle = false; private var vy = 0f; private var vp = 0f; private var vr = 0f; private var gest = 0f; private var gestKind = 0; private var dwell = 0f; private var fuss = 0f
    /** Parts to visit in a free look, in order. */
    val see = ArrayDeque<String>(); private var seeT = 0f; private var readT = 0f
    fun fresh() { fuss = 0f; dwell = 0f; gest = 0f; gestKind = 0; rest = 0f; readT = 0f }
    private val pose = HeadPose(); var yaw = 0f; var pitch = 0f; var roll = 0f; val i = Intent(); private var t = 0f; private var rest = 0f; private var ax = 0f; private var turn = 1f; private var stuck = 0f; private var seenClue = -1; private var peelUp = 1f
    private fun head(y: Float, p: Float, r: Float, dt: Float, w: Float = 7f) {
        val y0 = yaw; val p0 = pitch; val ty = y.coerceIn(-.7f, .7f); val tp = p.coerceIn(-.5f, .5f)
        if (!gentle) { val k = min(1f, dt * 7f); yaw += (ty - yaw) * k; pitch += (tp - pitch) * k; roll += (r - roll) * k; vy = 0f; vp = 0f; vr = 0f }
        else {
            vy = (vy + (w * w * (ty - yaw) - 2f * w * vy) * dt).coerceIn(-.7f, .7f); vp = (vp + (w * w * (tp - pitch) - 2f * w * vp) * dt).coerceIn(-.6f, .6f); vr = (vr + (9f * (r - roll) - 6f * vr) * dt).coerceIn(-.5f, .5f); yaw += vy * dt; pitch += vp * dt; roll += vr * dt
        }
        var oy = 0f; var op = 0f; if (gentle) { oy = .0035f * sin(t * .83f) + .002f * sin(t * 1.9f); op = .003f * sin(t * .67f + 1f) }
        if (gest > 0f) { gest -= dt; val a = sin((.8f - gest) * 6.2832f / .4f) * sin((gest / .8f).coerceIn(0f, 1f) * PI.toFloat()) * .07f; if (gestKind == 1) op += a else oy += a }
        pose.fake(yaw + oy, pitch + op, roll); i.basis = pose.rel; i.yaw = pose.yaw; i.pitch = pose.pitch; i.roll = pose.roll; i.shake += (hypot(yaw - y0, pitch - p0) / dt - i.shake) * min(1f, dt * 7f)
    }
    /** Walks a list to entry [to], looks at it, then agrees with a nod or a tap. True on the frame it is chosen. */
    fun pick(at: Int, to: Int, dt: Float, nod: Boolean): Boolean {
        idle(dt); if (!gentle) { if (rest > 0f) return false; rest = .12f; if (at != to) { i.stepX = (to - at).sign; return false }; if (nod) i.nod = true else i.tap = true; return true }
        fuss += dt; if (fuss < 1.3f || rest > 0f) return false
        if (at != to) { i.stepX = (to - at).sign; rest = .55f; dwell = 0f; return false }
        dwell += dt; if (dwell < 1.3f) return false
        if (nod && gestKind != 1) { gestKind = 1; gest = .8f; return false }; if (nod && gest > .12f) return false
        gestKind = 0; fuss = 0f; dwell = 0f; if (nod) i.nod = true else i.tap = true; return true
    }
    /** Lets a silence stand, then shakes the head. */
    fun silence(dt: Float, secs: Float): Boolean { idle(dt); fuss += dt; if (gentle && fuss < secs) return false; if (gentle && gestKind != 2) { gestKind = 2; gest = .8f; return false }; if (gentle && gest > .12f) return false; gestKind = 0; fuss = 0f; i.refuse = true; return true }
    fun begin(dt: Float) { t += dt; rest -= dt; i.slide = 0f; i.lift = 0f; i.stepX = 0; i.stepY = 0; i.tap = false; i.back = false; i.nod = false; i.refuse = false; i.ask = false; i.centre = false }
    fun idle(dt: Float) { begin(dt); head(0f, 0f, 0f, dt, 2.4f) }
    private fun step(d: Int) { if (rest <= 0f && d != 0) { i.stepX = d.sign; i.slide = .16f * d.sign; rest = if (gentle) .42f else .12f } }
    private fun slide(x: Float) { i.slide = x.coerceIn(-.03f, .03f) }
    fun tap(gap: Float = .5f) { if (rest <= 0f) { i.tap = true; rest = gap } }
    /** Where to turn the head to put a world point on the reticle. */
    private fun toward(s: Stage, p: V): FloatArray { val b = M4.basis(s.cam, HeadPose().rel); val d = p - s.cam.eye; val x = b[0] * d.x + b[1] * d.y + b[2] * d.z; val y = b[3] * d.x + b[4] * d.y + b[5] * d.z; val z = b[6] * d.x + b[7] * d.y + b[8] * d.z; return floatArrayOf(atan2(x, -z), atan2(y, hypot(x, z)), -z) }
    fun play(a: Act, s: Stage, dt: Float) {
        begin(dt)
        when (a) {
            is Inspect -> { val g = a.target?.part
                if (g == null) { val n = see.firstOrNull(); if (n == null) { head(0f, 0f, 0f, dt, 2.4f); if (rest <= 0f && !gentle) i.back = true; return }
                    seeT += dt; if (a.card?.key == n) { dwell += dt; seek(a, s, n, dt); if (dwell > (if (gentle) 5.2f else .1f)) { see.removeFirst(); seeT = 0f; dwell = 0f; rest = .4f }; return }
                    dwell = 0f; if (seeT > (if (gentle) 30f else 150f)) { see.removeFirst(); seeT = 0f; return }; seek(a, s, n, dt); return }
                if (a.clue != seenClue) { seenClue = a.clue; stuck = 0f }; if (gentle && s.talking) { idle(dt); return }; if (gentle && a.card != null) { val q = a.card!!.key; readT += dt; if (readT < 5f) seek(a, s, q, dt) else seek(a, s, g, dt); return }; readT = 0f; seek(a, s, g, dt) }
            is Route -> { val over = a.sys.indexOfFirst { it.give > it.need }; val low = a.sys.indexOfFirst { it.give < it.need }; val w = if (over >= 0) over else low; if (w < 0) { head(0f, 0f, 0f, dt); return }; head((w - (a.sys.size - 1) / 2f) * .105f, 0f, 0f, dt); if (a.sel == w && abs(yaw - (w - (a.sys.size - 1) / 2f) * .105f) < .03f) step(if (over >= 0) -1 else 1) }
            is Helm -> { val g = a.gates.firstOrNull { it.state == 0 }; var tx = g?.x ?: 0f; var ty = g?.y ?: 0f
                a.rocks.filter { !it.hit && it.z > a.dist && it.z - a.dist < 130f }.minByOrNull { it.z }?.let { r -> val tt = (r.z - a.dist) / (a.pace * a.throttle); val px = r.x + r.vx * tt; val py = r.y + r.vy * tt; val fx = a.x + a.vx * .5f; val fy = a.y + a.vy * .5f; if (hypot(px - fx, py - fy) < r.r + 21f) { tx = px + (if (fx > px) 1f else -1f) * (r.r + 32f); if (abs(tx) > a.reach) tx = px - (tx - px); ty = fy } }
                head(((tx - a.x) / a.reach * 1.3f - a.vx / a.reach * .8f) * .26f, ((ty - a.y) / a.reach * 1.3f - a.vy / a.reach * .8f) * .20f, 0f, dt) }
            is Tune -> { head(a.bearing, 0f, 0f, dt); slide((a.goal - a.f) * .25f) }
            is Watch -> { val h = toward(s, a.star); head(h[0], h[1], 0f, dt) }
            is Steady -> head(yaw + a.ox, pitch + a.oy, 0f, dt)
            is Dock -> { val slow = min(1f, 1f); head((-a.x * .22f - a.vx * .30f) * .22f * slow, (-a.y * .22f - a.vy * .30f) * .18f, a.wantRoll, dt); val v = if (a.z > 25f) 2.6f else if (hypot(a.x, a.y) < 1.1f || a.z > 6f) .8f else 0f; slide((v - a.vz) * .02f) }
            is Chorus -> head(0f, (a.goal - 2f) * .062f, 0f, dt)
            is Plot -> { if (a.flying) return; var bb = 0f; var ba = 0f; var ok = false; if (plan == null || planFor !== a) { planFor = a; if (a.showing) { bb = a.answer.first; ba = a.answer.second; ok = true }; for (n in 0..20) for (m in -14..14) if (!ok) { val p = a.fly(n / 20f, m * .05f); if (p.hit > 0 && a.fly(n / 20f + .02f, m * .05f).hit > 0 && a.fly(n / 20f - .02f, m * .05f).hit > 0) { bb = n / 20f; ba = m * .05f; ok = true } }; check(ok) { "no course exists" }; plan = bb to ba }
                val (b, g) = plan!!; head(g / 1.5f, 0f, 0f, dt); slide((b - a.burn) * .3f); if (abs(a.burn - b) < .01f && abs(a.angle - g) < .012f && a.path.hit > 0) tap(1f) }
            is Defend -> { val m = a.masses.filter { it.state == 1 }.maxByOrNull { it.age - it.turned * 3f }; if (m == null) { head(0f, 0f, 0f, dt); return }; val h = toward(s, m.pos); head(h[0], h[1], 0f, dt); if (hypot(h[0] - yaw, h[1] - pitch) < .03f) tap(.5f) }
        }
    }
    private fun seek(a: Inspect, s: Stage, key: String, dt: Float) {
        stuck += dt; if (a.cur?.key == key && a.card?.key != key && rest <= 0f) { dwell += dt; if (!gentle || dwell > .7f) { dwell = 0f; tap(.6f) } }
        val base = a.obj.matrix(); var best = 1e9f; var h = floatArrayOf(0f, 0f, 1f)
        for (p in a.m.insts) if (p.key == key) { val w = M4.point(a.obj.limb(p.group, a.m.groups[p.group], s.scene.time)?.let { M4.mul(base, it) } ?: base, p.centre); val q = toward(s, w); val c = (if (a.target == null && seeT > 8f && (p.a.x * 7f + p.a.y * 13f + p.a.z * 29f).let { abs(it) * 10f }.toInt() % 5 != (seeT / 8f).toInt() % 5) 3f else 0f) + hypot(q[0], q[1] * 1.6f) + (if (q[2] < 0) 9f else 0f) + (w - s.cam.eye).len / a.m.radius * .05f; if (c < best) { best = c; h = q } }
        val layer = LAYER[s.codex[key]?.system] ?: 0; val r = if (layer > a.peel + .3f) .34f else if (layer < a.peel - .3f) -.34f else 0f; head(h[0], h[1], r, dt, 3.6f)
        if (abs(h[0]) > .5f || stuck % 10f > 7f) slide(if (a.room) (if (h[0] > 0) .02f else -.02f) else .02f * turn)
    }
    private var plan: Pair<Float, Float>? = null; private var planFor: Act? = null
}
