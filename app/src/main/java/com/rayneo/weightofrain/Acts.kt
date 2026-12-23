package com.rayneo.weightofrain

import com.rayneo.weightofrain.Ink.Companion.AMBER
import com.rayneo.weightofrain.Ink.Companion.CYAN
import com.rayneo.weightofrain.Ink.Companion.DIM
import com.rayneo.weightofrain.Ink.Companion.GREEN
import com.rayneo.weightofrain.Ink.Companion.PURPLE
import com.rayneo.weightofrain.Ink.Companion.RED
import com.rayneo.weightofrain.Ink.Companion.WHITE
import kotlin.math.*
import kotlin.random.Random

interface Sfx {
    fun fx(name: String, gain: Float = .6f, az: Float = 0f, pitch: Float = 1f) {}
    fun tone(f1: Float, g1: Float, f2: Float = 440f, g2: Float = 0f) {}
    fun noise(g: Float) {}
    fun thrust(g: Float, pitch: Float = 1f) {}
}

/** What an interaction can see and touch. No Android here, so tests play every one of these to the end. */
class Stage(var scene: Scene, val rec: Record, val codex: Codex, val sfx: Sfx, val model: (String) -> Model?) {
    var cam = Cam(V(0f, 0f, 1f), V(0f, 0f, 0f)); var head = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f); var trueLens = false
    var say: (Clue) -> Unit = {}; var learned: (Part) -> Unit = {}; var talking = false
    /** True while somebody is explaining the task along the top of the glass. */
    var telling = false
    val tanY get() = tan(rad(if (trueLens) 18.4f else cam.fov) * .5f); val tanX get() = tanY * 4f / 3f
    fun aim(): V { val b = M4.basis(cam, head); return V(-b[6], -b[7], -b[8]) }
    /** HUD position of a world point, plus depth. Depth is negative behind the viewer. */
    fun project(p: V): FloatArray { val b = M4.basis(cam, head); val d = p - cam.eye; val x = b[0] * d.x + b[1] * d.y + b[2] * d.z; val y = b[3] * d.x + b[4] * d.y + b[5] * d.z; val z = -(b[6] * d.x + b[7] * d.y + b[8] * d.z); val q = max(abs(z), .001f); return floatArrayOf(320f + x / q / tanX * 320f, 240f - y / q / tanY * 240f, z) }
}

abstract class Act(val spec: ActSpec, val s: Stage) {
    var t = 0f; var done = false; protected set
    var result = 0; protected set
    open val tension get() = .45f
    /** True while a double tap means "carry on" and not "pause". */
    open val leaves get() = false
    /** How far along this is, from 0 to 1, and how many attempts have failed. Together they show when someone is stuck. */
    open val progress get() = 0f
    open val slips get() = 0
    protected open val patience get() = 18f
    private var best = 0f; private var still = 0f; private var since = 0f; private var hush = 99f; private var slipped = 0; protected val told = HashSet<Int>(); private var asked = false
    /** Everything that can be said about this step, in order. Nothing in it is said twice unless the player asks for it all again. */
    protected open val science: List<Line> get() = spec.help
    protected open fun nextHelp(): Int? = science.indices.firstOrNull { it !in told }
    /** Failed attempts at the step in hand. */
    protected open val fails get() = slips
    /** How plainly the arrows point, from 0 to 5: one step for each failed attempt, and one for each long wait without headway. */
    val nudge get() = if (showing) 5f else if (!arrows) 0f else min(5f, 1f + fails - failsThen + floor(shownFor / 25f))
    /** Nothing points at the answer until the player asks, and they may ask only once they have had a fair try at this step. */
    var arrows = false; private set
    private var failsThen = 0; private var shownFor = 0f; private var tried = 0f; private var stepWas = 0
    /** Which puzzle within the task is in hand. Each new one begins without arrows. */
    protected open val part get() = 0
    val ready get() = tried > 20f || fails >= 2
    fun trying(dt: Float) { if (part != stepWas) { stepWas = part; arrows = false; tried = 0f }; tried += dt; if (arrows) shownFor += dt }
    fun point() { arrows = true; failsThen = fails; shownFor = 0f }
    /** The next thing the crew should explain: after each failed attempt, or once the player has made no headway for a while. */
    fun stuck(dt: Float): Line? {
        if (progress > best + .04f) { best = progress; still = 0f; since = 0f } else { since += dt; if (!s.talking) still += dt }
        if (!s.talking) hush += dt; if (done || showing || s.talking || t < 1f) return null
        val failed = slips > slipped && hush > 5f; if (still < patience && !failed && !asked) return null
        slipped = slips; asked = false; val n = nextHelp() ?: return null; told += n; still = 0f; hush = 0f; return science[n]
    }
    /** Asked for by the player: the next thing they have not heard yet, and from the beginning only when they have heard it all. */
    fun explain() { if (s.talking || showing) return; asked = true; if (nextHelp() == null) told.clear() }
    // ---- being shown how: the crew say the answer while the ship carries it out
    /** True while the crew are solving this for the player. */
    var showing = false; private set
    private var hand: Pilot? = null; protected fun handHead() = hand?.i?.basis?.copyOf()
    val answers: List<Line> get() = spec.clues.mapNotNull { it.solve } + spec.solve
    fun reveal() { showing = true; told.clear(); hand = Pilot().also { it.gentle = this !is Inspect } }
    fun keepTrying() { showing = false; hand = null }
    /** One frame in the crew's hands. The player's own head keeps moving the view. */
    open fun demonstrate(dt: Float) { val h = hand ?: return; if (done) return; val mine = s.head; h.play(this, s, dt); s.head = h.i.basis; step(dt, h.i); s.head = mine }
    /** An arrow that begins as a hint. Each failed attempt makes it brighter, then larger, then more of them. [a] is clockwise from up. */
    protected fun arrow(k: Ink, x: Float, y: Float, a: Float, say: String = "") {
        val n = nudge; if (n < 1f) return; val dx = sin(a); val dy = -cos(a); val size = 7f + 2.6f * n; val many = 1 + (n * .5f).toInt(); val thick = 1 + (n * .8f).toInt(); val beat = t * (1.2f + .25f * n)
        for (q in 0 until many) { val run = ((beat - q * .3f) % 1f + 1f) % 1f; val o = q * size * .85f + 3f * n * .5f * sin(beat * 3f); val b = (.22f + .13f * n) * (if (many > 1) .55f + .45f * run else .75f + .25f * sin(t * 5f)); for (w in 0 until thick) { val m = o - w * 1.5f; val tx = x + dx * m; val ty = y + dy * m; for (sd in -1..1 step 2) k.line(tx, ty, tx - dx * size * .7f + dy * size * .75f * sd, ty - dy * size * .7f - dx * size * .75f * sd, AMBER, b) } }
        if (say.isNotEmpty() && n >= 2f) { val lx = (x + dx * -30f).coerceIn(80f, 560f); k.text(lx, y + (if (abs(dy) > .7f) 6f else 30f), say, 17f, AMBER, 1) }
    }
    /** Brackets that close in on the answer as the attempts add up. */
    protected fun mark(k: Ink, x: Float, y: Float, r: Float = 24f) { val n = nudge; if (n < 1f) return; val w = r + (5f - n) * 6f; val b = (.18f + .15f * n) * (.75f + .25f * sin(t * 5f)); for (q in 0..(n * .5f).toInt()) k.corners(x - w - q * 1.5f, y - w - q * 1.5f, 2 * w + q * 3f, 2 * w + q * 3f, 6f + n, AMBER, b); if (n >= 2f) arrow(k, x, y - w - 16f, PI.toFloat()) }
    abstract fun step(dt: Float, i: Intent)
    abstract fun draw(k: Ink)
    protected fun finish(r: Int) { if (done) return; done = true; result = r; s.sfx.tone(440f, 0f); s.sfx.noise(0f); s.sfx.thrust(0f); s.sfx.fx(if (r > 0) "yes" else "back", .55f) }
    protected fun hint(k: Ink, text: String) = if (s.telling) Unit else k.text(320f, 34f, text, 17f, DIM, 1)
    protected fun gauge(k: Ink, x: Float, y: Float, w: Float, v: Float, c: Int) { k.box(x, y, w, 7f, c, .45f); k.bar(x + 2, y + 2, (w - 4) * v.coerceIn(0f, 1f), 4f, c, .95f) }
    companion object {
        fun of(spec: ActSpec, s: Stage): Act = when (spec.kind) {
            "inspect", "look" -> Inspect(spec, s); "route" -> Route(spec, s); "helm" -> Helm(spec, s); "tune" -> Tune(spec, s); "steady" -> Steady(spec, s)
            "dock" -> Dock(spec, s); "chorus" -> Chorus(spec, s); "plot" -> Plot(spec, s); "defend" -> Defend(spec, s); "watch" -> Watch(spec, s); else -> error("No such act: ${spec.kind}")
        }
    }
}

/** Look at a part and it tells you what it is for. Slide to walk round, tilt your head to peel the hull. */
class Inspect(spec: ActSpec, s: Stage) : Act(spec, s) {
    val obj = (s.scene.obj(spec.str("model")) ?: error("${spec.str("model")} is not in ${s.scene.name}")).also { s.scene.shots[it.mesh]?.invoke(1f) } // a ship may only take its place in its own shot
    val m = s.model(obj.mesh) ?: error("No model ${obj.mesh}")
    val free = spec.kind == "look"; val room = s.scene.room || obj.mesh == "mine"
    var peel = 0f; var clue = 0; private set
    var card: Part? = null; private set
    var cur: Inst? = null; private set
    private var want: Inst? = null; private var wantT = 0f
    /** The mine is always seen from the same gallery, with the watch desk to one side and the crates to the other. */
    private val came = s.cam; private val start = if (obj.mesh == "mine") Cam(V(29f, -53.2f, 0f), V(14f, -54.6f, -22f), 44f, focus = 20f) else s.cam; private val slice = s.scene.cut; private val fov = if (room) start.fov else 34f
    private val c0 = M4.point(obj.matrix(), m.centre); private val r0 = m.radius * obj.scale * if (obj.mesh == "yard" || obj.mesh == "wayport") .72f else 1f
    private val from = start.eye - c0
    var az = if (room) atan2(-(start.look - start.eye).x, -(start.look - start.eye).z) else atan2(from.x, from.z); private set
    private var azV = 0f; private var el = if (room) 0f else asin((from.y / max(from.len, .01f)).coerceIn(-1f, 1f)).coerceIn(-.4f, .5f)
    private val far = r0 / tan(rad(fov) * .5f) * if (s.scene.name == "mine") .64f else 1.02f; private var dist = far; private var zoom = 0f
    private var idle = 0f; private var since = 0f; private var layerSeen = 0
    private val total = m.keys.count { it in s.codex.parts }
    val target get() = spec.clues.getOrNull(clue)
    override val leaves get() = target == null
    override val tension get() = .15f
    override val progress get() = if (spec.clues.isEmpty()) 0f else clue.toFloat() / spec.clues.size
    override val patience get() = 22f
    private var wrong = 0; private var wrongHere = 0
    override val slips get() = wrong
    override val fails get() = wrongHere
    override val part get() = clue
    /** First what leads to this one part, then how to look for anything. */
    override val science = spec.clues.mapNotNull { it.why } + spec.help
    override fun nextHelp(): Int? { if (target == null || card != null) return null; val n = spec.clues.size; if (science.size < n) return null; val own = spec.help.size == n; return listOfNotNull(clue, if (own) n + clue else null).firstOrNull { it !in told } ?: if (own) null else (n until science.size).firstOrNull { it !in told } }
    init { ask() }
    private var asking = -1f // the next hint waits until you have read the card in front of you
    private fun ask() { since = 0f; asking = -1f; target?.let { if (!showing) { card = null; s.say(it) } } }
    private val hidden get() = floor(peel + .35f).toInt()

    /** The best working part under the gaze, judged by nearness, smallness and depth of skin. */
    fun pick(): Inst? {
        val base = obj.matrix(); val eye = s.cam.eye; val aim = s.aim(); val ref = max(m.radius, 1f); var best: Inst? = null; var score = 1e9f
        val o = Array(m.groups.size) { V(0f, 0f, 0f) }; val d = Array(m.groups.size) { V(0f, 0f, 0f) }
        for ((g, q) in m.groups.withIndex()) { val inv = M4.inv(obj.limb(g, q, s.scene.time)?.let { M4.mul(base, it) } ?: base); o[g] = M4.point(inv, eye); d[g] = M4.dir(inv, aim).unit() }
        val cone = s.tanY * .035f
        for (p in m.insts) {
            if (obj.only >= 0 && p.group != obj.only) continue
            val part = s.codex[p.key] ?: continue; val layer = LAYER[part.system] ?: 1; if (layer < hidden) continue
            val wanted = p.key == target?.part; val oo = o[p.group]; val dd = d[p.group]
            val pad = (p.centre - oo).len * cone * if (wanted) 2.2f else if (part.system == "stowaway") 2f else 1f
            var n = 0f; var f = 1e9f
            fun slab(o: Float, d: Float, a: Float, b: Float) { if (abs(d) < 1e-7f) { if (o < a || o > b) f = -1f } else { val x = (a - o) / d; val y = (b - o) / d; n = max(n, min(x, y)); f = min(f, max(x, y)) } }
            slab(oo.x, dd.x, p.a.x - pad, p.b.x + pad); slab(oo.y, dd.y, p.a.y - pad, p.b.y + pad); slab(oo.z, dd.z, p.a.z - pad, p.b.z + pad)
            if (f < n) continue
            val sc = n / ref * 1.5f + ln(p.size / ref + .01f) * .36f + max(0, layer - hidden) * .22f - (if (wanted) .8f else 0f) - (if (p === cur) .12f else 0f) - (if (part.system == "stowaway") .5f else 0f)
            if (sc < score) { score = sc; best = p }
        }
        return best
    }
    private var pickT = 0f
    override fun step(dt: Float, i: Intent) {
        t += dt; since += dt; idle += dt
        if (i.slide != 0f || i.tap || i.shake > .5f || s.talking) idle = 0f
        azV += -i.slide * if (room) 2.6f else 3.4f; az += azV * min(1f, dt * 6f); azV *= exp(-dt * 6f)
        val tilt = if (abs(i.roll) > .19f) (abs(i.roll) - .19f).coerceAtMost(.25f) * sign(i.roll) else 0f
        peel = (peel + tilt * dt * 5f + i.lift * 1.6f).coerceIn(0f, 4f); obj.peel = approach(obj.peel, peel, 7f, dt)
        if (hidden != layerSeen) { layerSeen = hidden; s.sfx.fx("latch", .4f, 0f, .8f + .1f * hidden) }
        pickT -= dt; if (pickT <= 0f) { pickT = .045f; val p = pick(); if (p === want) wantT += .045f else { want = p; wantT = 0f } }
        if (want !== cur && wantT > if (card != null) .8f else .09f) { cur = want; if (card != null) card = null else s.sfx.fx("tick", .22f, 0f, 1.1f) } // a card stays with its part until you look away
        val c = cur; obj.hiA = c?.a; obj.hiB = c?.b; obj.hi = approach(obj.hi, if (c != null) 1f else 0f, 8f, dt)
        zoom = approach(zoom, if (card != null && c != null && !room) .42f else 0f, 2.2f, dt); dist = approach(dist, far * (1f - zoom), 3f, dt)
        val blend = ease(t / 2.2f); obj.still = true // it holds as quiet as it can while you look
        val named = if (showing) nearest(told1) else null; lookAt = lerp(lookAt, if (named != null) lerp(c0, named, .85f) else c0, 1f - exp(-dt * 1.5f))
        val goal = if (room) Cam(start.eye, start.eye - V(sin(az), 0f, cos(az)) * 10f + V(0f, (start.look - start.eye).unit().y * 10f, 0f), fov, focus = start.focus)
        else Cam(c0 + V(sin(az) * cos(el), sin(el), cos(az) * cos(el)) * dist, lookAt, fov)
        s.cam = if (blend >= 1f) goal else if (obj.mesh != "mine") mix(start, goal, blend) else { val e = came.eye; val a = atan2(e.z, e.x) * (1f - blend); val q = lerp(hypot(e.x, e.z), start.eye.x, blend); mix(came, goal, blend).copy(eye = V(cos(a) * q, lerp(e.y, start.eye.y, blend), sin(a) * q)) } // round the ship, not through it
        if (obj.mesh == "mine") s.scene.cut = slice * (1f - blend)
        if (!room && s.scene.name == "mine") s.scene.cut = max(0f, (s.cam.eye - c0).len - 35f) // slice the near wall of the shaft away
        if (asking >= 0f) { asking += dt; if (card == null || asking > 6f) ask() }
        if (i.tap) { val p = c?.let { s.codex[it.key] }
            if (p == null || (card === p && card != null)) { card = null; s.sfx.fx("back", .3f) } else read(p) }
        if (showing) return; if (i.back && leaves) finish(1)
        if (leaves && idle > 26f) finish(1)
        if (done) { obj.hi = 0f; obj.peel = 0f; obj.scan = 0f }
    }
    private fun read(p: Part) {
        if (target != null && p.key != target?.part) { wrong++; wrongHere++ }; card = p; val fresh = s.rec.seen.add(p.key); if (fresh) s.learned(p)
        if (p.key == target?.part) { clue++; wrongHere = 0; s.sfx.fx("yes", .5f); asking = 0f } else s.sfx.fx(if (p.trace != null && fresh) "trace" else if (p.system == "stowaway" && fresh) "lock" else "scan", .45f)
    }
    private var lookAt = c0
    private fun nearest(key: String?): V? = key?.let { q -> m.insts.filter { it.key == q }.map { where(it) }.minByOrNull { (it - s.cam.eye).len } }
    private fun where(p: Inst): V { val base = obj.matrix(); return M4.point(obj.limb(p.group, m.groups[p.group], s.scene.time)?.let { M4.mul(base, it) } ?: base, p.centre) }
    /** Finds the part for the player, one clue behind another, never ahead of the voice. [heard] is how many answers have begun. */
    var heard = 0; private val rest1 = Intent()
    /** What the voice is talking about now. Eyes and markers stay on it until the next answer begins. */
    private val told1 get() = spec.clues.getOrNull(heard - 1)?.part ?: target?.part
    override fun demonstrate(dt: Float) { if (clue < heard) super.demonstrate(dt) else { rest1.roll = 0f; val mine = s.head; s.head = lastHead; step(dt, rest1); s.head = mine }; if (clue < heard) lastHead = handHead() ?: lastHead }
    private var lastHead = s.head
    override fun draw(k: Ink) {
        val c = cur; val p = c?.let { s.codex[it.key] }; val hot = if (p?.system == "stowaway") PURPLE else CYAN
        if (showing) nearest(told1)?.let { point(k, it) }
        else if (p != null) { k.arc(320f, 240f, 13f, c = hot, a = .9f, n = 24); k.line(329f, 230f, 356f, 203f, hot, .7f); k.line(356f, 203f, 372f, 203f, hot, .7f)
            if (card == null) { k.text(378f, 209f, p.name, 20f, if (p.key in s.rec.seen) WHITE else CYAN, 0, 210f); k.text(378f, 229f, p.system.uppercase() + if (p.key in s.rec.seen) "" else "  \u00B7  new", 16f, DIM) }
        } else { k.line(312f, 240f, 328f, 240f, DIM, .8f); k.line(320f, 232f, 320f, 248f, DIM, .8f) }
        card?.let { q -> k.plate(54f, 326f, 532f, 122f, .72f); k.text(66f, 350f, q.name, 22f, WHITE, 0, 0f, 1); k.text(574f, 350f, q.system.uppercase(), 16f, CYAN, 2)
            k.text(66f, 374f, q.does, 18f, WHITE, 0, 508f); if (q.trace != null) k.text(66f, 440f, "TRACE  " + q.trace, 16f, PURPLE, 0, 508f, 2) }
        // the five skins
        val names = arrayOf("skin", "frame", "living", "stores", "heart"); for (n in 0..4) { val y = 150f + n * 26f; val on = n == hidden; k.line(38f, y, if (on) 56f else 48f, y, if (on) CYAN else DIM, if (on) 1f else .5f) }
        val py = 150f + peel * 26f; k.line(34f, py - 5, 34f, py + 5, CYAN, 1f); k.text(62f, 156f + hidden * 26f, names[hidden], 16f, CYAN)
        val g = target
        if (g != null) { hint(k, "slide  walk round    tilt head  peel hull    tap  read"); if (card == null && !s.talking && asking < 0f) k.text(320f, 392f, g.text, 19f, AMBER, 1, 500f)
            if (!showing && card == null) guide(k, g) }
        else hint(k, if (free && t < 9f) "look, slide and tap: everything here has a purpose" else "${m.keys.count { it in s.rec.seen }} of $total parts read    double tap  carry on")
    }
    /** Brackets round it if it is in view, or an arrow toward it if it is not. */
    private fun point(k: Ink, at: V) { val q = s.project(at); if (q[2] > 0 && q[0] in 60f..580f && q[1] in 70f..380f) mark(k, q[0], q[1]) else { val a = atan2(if (q[2] > 0) q[0] - 320 else 320 - q[0], if (q[2] > 0) 240 - q[1] else q[1] - 240); arrow(k, 320 + sin(a) * 175, 240 - cos(a) * 130, a) } }
    private fun guide(k: Ink, g: Clue) {
        if (nudge < 1f) return; val layer = LAYER[s.codex[g.part]?.system] ?: 0; val at = m.insts.filter { it.key == g.part }.map { where(it) }.minByOrNull { (it - s.cam.eye).len } ?: return
        point(k, at)
        if (layer > hidden && nudge >= 2f && !s.telling) k.text(320f, 58f, "tilt your head to the right to peel deeper", 17f, AMBER, 1)
    }
}

/** One bus, too little power. Look at a system, slide units to it, and keep all of them fed at once. */
class Route(spec: ActSpec, s: Stage) : Act(spec, s) {
    class Sys(val name: String, var need: Int) { var give = 0; var heat = 0f; var level = 0f }
    val sys = spec.str("need").split(',').map { Sys(it.substringBefore(':'), it.substringAfter(':').toInt()) }
    val power = spec.num("power", 10f).toInt(); private val limit = spec.num("time", 60f)
    var sel = 0; private set
    var hold = 0f; private set
    private var wrong = 0; override val slips get() = wrong
    private var surged = spec.num("surge", 0f) < .5f; private var alarm = 0f; private var assist = 0f; private var flash = 0f
    val left get() = power - sys.sumOf { it.give }
    fun fed(q: Sys) = q.give >= q.need && q.give <= q.need + 1
    override val progress get() = .6f * sys.count(::fed) / sys.size + .1f * hold
    override val tension get() = if (surged && spec.num("surge", 0f) > 0) .9f else .5f
    override fun step(dt: Float, i: Intent) {
        t += dt; flash -= dt; alarm -= dt
        val w = ((i.yaw / .105f) + (sys.size - 1) / 2f).roundToInt().coerceIn(0, sys.size - 1); if (w != sel) { sel = w; s.sfx.fx("tick", .3f, (w - 1.5f) * .3f) }
        if (i.stepX > 0 && (left == 0 || sys[sel].give >= sys[sel].need) || i.stepX < 0 && sys[sel].give in 1..sys[sel].need) wrong++
        if (i.stepX > 0) { if (left > 0) { sys[sel].give++; s.sfx.fx("latch", .4f, i.yaw, .8f + sys[sel].give * .06f) } else { flash = .5f; s.sfx.fx("no", .4f) } }
        if (i.stepX < 0 && sys[sel].give > 0) { sys[sel].give--; s.sfx.fx("latch", .3f, i.yaw, .7f + sys[sel].give * .06f) }
        for (q in sys) { q.level = approach(q.level, q.give.toFloat(), 5f, dt); q.heat = (q.heat + dt * if (q.give > q.need + 1) .28f else -.4f).coerceIn(0f, 1f); if (q.heat >= 1f) { q.give = q.need; q.heat = 0f; s.sfx.fx("alarm", .4f) } }
        if (sys.all(::fed)) hold += dt else hold = max(0f, hold - dt * 1.5f)
        if (!surged && hold > 2f) { surged = true; hold = 0f; alarm = 3f; sys[0].need += 2; sys[1].need = max(0, sys[1].need - 1); s.sfx.fx("alarm", .6f) }
        if (t > limit * 1.4f) { assist += dt; if (assist > 1.6f) { assist = 0f; val over = sys.firstOrNull { it.give > it.need }; val low = sys.firstOrNull { it.give < it.need }; if (over != null) over.give-- else if (low != null && left > 0) low.give++; s.sfx.fx("latch", .3f) } }
        s.sfx.tone(55f + 55f * hold / 4f, .05f, 82.4f, .03f * sys.count(::fed) / sys.size)
        if (hold > 4f) finish(if (t < limit) 2 else 1)
    }
    override fun draw(k: Ink) {
        hint(k, "look  choose a system    slide  move power"); val x0 = 320f - (sys.size - 1) * 55f; val unit = 17f; val base = 330f
        for ((n, q) in sys.withIndex()) { val x = x0 + n * 110f; val on = n == sel; val ok = fed(q); val c = if (q.heat > .1f) RED else if (ok) GREEN else if (q.give < q.need) AMBER else CYAN
            k.box(x - 21, base - power * unit * .92f, 42f, power * unit * .92f, if (on) CYAN else DIM, if (on) .9f else .3f)
            for (u in 0 until power) { val fill = (q.level - u).coerceIn(0f, 1f); if (fill > .02f) k.bar(x - 16, base - (u + 1) * unit * .92f + 3, 32f * fill, unit * .92f - 6, c, .85f) }
            val y = base - q.need * unit * .92f; k.line(x - 30, y, x - 21, y, WHITE, .95f); k.line(x + 21, y, x + 30, y, WHITE, .95f)
            k.text(x, 354f, q.name, 18f, if (on) WHITE else DIM, 1); if (on) k.text(320f, 384f, USE[q.name] ?: "", 18f, WHITE, 1, 500f)
        }
        val over = sys.indices.filter { sys[it].give > sys[it].need }.maxByOrNull { sys[it].give - sys[it].need }; val low = sys.indices.firstOrNull { sys[it].give < sys[it].need }; (if (low != null && left > 0) low else over ?: low)?.let { n -> val add = sys[n].give < sys[n].need; val x = x0 + n * 110f; arrow(k, x, base - power * unit * .92f - 14f, PI.toFloat()); if (n == sel || nudge >= 3f) arrow(k, x + 38f, base - sys[n].need * unit * .92f + (if (add) 12f else -12f), if (add) 0f else PI.toFloat()); if (nudge >= 2f && !s.telling) k.text(320f, 110f, if (add) "${sys[n].name} needs ${sys[n].need - sys[n].give} more: slide forward" else "${sys[n].name} has ${sys[n].give - sys[n].need} to spare: slide back", 17f, AMBER, 1) }
        if (!s.telling) k.text(320f, 72f, if (alarm > 0) "THE LOAD HAS CHANGED" else "$left in reserve", 20f, if (alarm > 0 || flash > 0) RED else CYAN, 1, 0f, 1); if (!s.telling) gauge(k, 220f, 84f, 200f, hold / 4f, GREEN)
    }
    companion object { val USE = mapOf("magnets" to "holds a hundred million degrees off the walls", "pumps" to "carries that heat out to the radiators", "life" to "air, water and six heartbeats", "radio" to "the only way home for a voice", "shield" to "bends charged fire around the hull") }
}

/** Look where you want to go. The ship has mass, so begin to turn before you need to. */
class Helm(spec: ActSpec, s: Stage) : Act(spec, s) {
    class Gate(val z: Float, val x: Float, val y: Float, val r: Float) { var state = 0 }
    class Rock(val z: Float, var x: Float, var y: Float, val r: Float, val vx: Float, val vy: Float, val spin: Float) { var hit = false; var obj: Obj? = null }
    val field = spec.str("field"); val dur = spec.num("dur", 50f); private val rnd = Random(spec.id.hashCode())
    private val ship = s.scene.objs.first { if (field == "atmos") it.mesh == "skiff" else it.mesh == "opus" }
    private val p0 = ship.pos; private val yaw0 = ship.yaw; private val pitch0 = ship.pitch; private val plume0 = ship.plume
    private val fwd = V(-sin(yaw0), 0f, -cos(yaw0)); private val right = V(cos(yaw0), 0f, -sin(yaw0)); private val up = V(0f, 1f, 0f)
    val reach = when (field) { "shaft" -> 13f; "atmos" -> 60f; "rail" -> 34f; else -> 62f }; val pace = when (field) { "shaft" -> 38f; "atmos" -> 46f; "rail" -> 60f; else -> 24f }; val length = pace * dur
    val gates = ArrayList<Gate>(); val rocks = ArrayList<Rock>()
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var dist = 0f; var throttle = 1f; var hits = 0; var passed = 0; private var jolt = 0f; private var heat = 0f; private var safe = 0f
    private val others = s.scene.objs.filter { it !== ship }.associateWith { it.pos }; private val from = s.cam; private var bx = 0f; private var by = 0f
    override val progress get() = dist / length
    override val slips get() = hits + gates.count { it.state == 2 }
    override val tension get() = .55f + .4f * min(1f, jolt) + .1f * throttle
    init {
        val n = (dur / if (field == "debris") 12f else 4.6f).toInt(); var gx = 0f; var gy = 0f
        for (k in 1..n) { val lim = reach * .72f; gx = (gx + (rnd.nextFloat() * 2 - 1) * reach * .9f).coerceIn(-lim, lim); gy = (gy + (rnd.nextFloat() * 2 - 1) * reach * .6f).coerceIn(-lim * .7f, lim * .7f); gates += Gate(length * k / (n + .6f), gx, gy, when (field) { "shaft" -> 5.5f; "atmos" -> 15f; "rail" -> 11f; else -> 24f }) }
        if (field == "debris") for (k in 0 until 40) { val z = pace * 6 + (length - pace * 9) * k / 40f; rocks += Rock(z, (rnd.nextFloat() * 2 - 1) * reach, (rnd.nextFloat() * 2 - 1) * reach * .8f, 4f + rnd.nextFloat() * 8f, rnd.nextFloat() * 3 - 1.5f, rnd.nextFloat() * 2 - 1f, rnd.nextFloat() * .8f) }
        for (r in rocks) r.obj = Obj("stone", V(0f, 9e5f, 0f), yaw = r.z, scale = r.r, only = 1, det = .4f).apply { turn = r.spin }.also { s.scene.objs += it }
    }
    private fun at(z: Float, px: Float, py: Float) = here + fwd * (z - dist) + right * px + up * py
    private var here = p0
    private val size get() = if (field == "atmos") 5f else 13f
    override fun step(dt: Float, i: Intent) {
        t += dt; jolt = max(0f, jolt - dt * 1.4f); safe -= dt
        throttle = (throttle + i.slide * .9f).coerceIn(.55f, 1.6f); dist += pace * throttle * dt
        val a = reach * 2.1f; val hx = (i.yaw / .26f).coerceIn(-1f, 1f); val hy = ((i.pitch + .0f) / .20f).coerceIn(-1f, 1f)
        vx += (a * hx - vx * 1.35f) * dt; vy += (a * hy - vy * 1.35f) * dt; x += vx * dt; y += vy * dt
        if (abs(x) > reach) { x = reach * sign(x); if (abs(vx) > reach * .5f && field == "shaft") strike(); vx *= -.35f }; if (abs(y) > reach * .85f) { y = reach * .85f * sign(y); if (abs(vy) > reach * .5f && field == "shaft") strike(); vy *= -.35f }
        here = if (field == "atmos") p0 + V(0f, lerp(300f, 9f, ease(dist / length)), -dist) else p0
        for (g in gates) if (g.state == 0 && dist > g.z) { val ok = hypot(x - g.x, y - g.y) < g.r + size * .2f; g.state = if (ok) 1 else 2; if (ok) { passed++; s.sfx.fx("latch", .5f, 0f, .9f + .03f * passed) } else s.sfx.fx("back", .35f) }
        val mercy = if (hits >= 4) .45f else .8f
        for (r in rocks) { r.x += r.vx * dt; r.y += r.vy * dt; val dz = r.z - dist; r.obj?.let { it.on = dz > -160f && dz < 1100f; it.pos = at(r.z, r.x, r.y) }
            if (!r.hit && abs(dz) < 22f && hypot(r.x - x, r.y - y) < r.r + size * mercy) { r.hit = true; strike() } }
        if (field == "atmos") { heat = (heat + dt * (throttle * throttle * .30f - .36f)).coerceIn(0f, 1f); if (heat >= 1f) { strike(); heat = .5f } }
        val vis = here + right * x + up * y
        ship.pos = vis; ship.roll = approach(ship.roll, -vx / reach * .42f, 4f, dt); ship.yaw = yaw0 - vx / reach * .10f; ship.pitch = pitch0 + vy / reach * .12f + if (field == "atmos") -.08f else 0f; ship.plume = approach(ship.plume, throttle * .8f, 3f, dt)
        when (field) {
            "shaft" -> for ((o, p) in others) { var z = p.z + dist % 229f; if (z > 229f) z -= 458f; o.pos = V(p.x, p.y, z) }
            "debris" -> for ((o, p) in others) o.pos = p + fwd * (length * .55f * (1f - dist / length))
            "rail" -> { val z = dist * .02f; bx = sin(z * .31f) * .9f; by = cos(z * .23f) * .6f; s.scene.go = dist * .055f; s.scene.bend = V(bx, by, 0f); s.scene.calm = .8f + .2f * throttle + jolt * .5f }
        }
        val back = when (field) { "shaft" -> 118f; "atmos" -> 34f; "rail" -> 128f; else -> 175f }; val lift = when (field) { "shaft" -> 17f; "atmos" -> 7f; "rail" -> 24f; else -> 34f }; val sh = jolt * jolt * 1.6f
        val eye = here + right * (x * .72f + sin(t * 41f) * sh) + up * (y * .72f + lift + cos(t * 37f) * sh) - fwd * (back + 14f * (throttle - 1f)); val goal = Cam(eye, here + right * (x * .8f) + up * (y * .8f + lift * .2f) + fwd * 60f, 42f, vx / reach * .05f, back)
        val b = ease(t / 2.5f); s.cam = if (b < 1f && field == "debris") mix(from, goal, b) else goal
        s.sfx.thrust(.18f + .22f * throttle, .7f + .4f * throttle)
        if (dist >= length) { ship.roll = 0f; ship.yaw = yaw0; ship.pitch = pitch0; ship.pos = p0; ship.plume = plume0; rocks.forEach { it.obj?.on = false }; if (field != "atmos") for ((o, p) in others) o.pos = p; finish(if (hits <= 2 && passed >= gates.size * .6f) 2 else 1) }
    }
    private fun strike() { if (safe > 0f) return; safe = 1.1f; hits++; jolt = 1f; s.sfx.fx("hit", .8f, x / reach * .6f) }
    override fun draw(k: Ink) {
        hint(k, if (field == "atmos") "look  steer    slide  throttle    slow is cool" else "look  steer    slide  throttle")
        var lit = 0; for (g in gates) { val dz = g.z - dist; if (dz < -10f || dz > 900f) continue; val c = if (g.state == 1) GREEN else if (lit == 0) CYAN else DIM; if (g.state == 0) lit++; val a = (1f - dz / 900f) * if (lit <= 1) 1f else .5f; k.ring3(at(g.z, g.x, g.y), right, up, g.r * if (field == "debris") 1.2f else 1f, c, a, 36); if (lit == 1) k.ring3(at(g.z, g.x, g.y), right, up, g.r * .93f, c, a * .6f, 6) }
        gauge(k, 230f, 440f, 180f, dist / length, CYAN); val th = (throttle - .55f) / 1.05f; k.box(590f, 170f, 8f, 140f, DIM, .5f); k.bar(592f, 310f - 138f * th, 4f, 138f * th, CYAN, .9f)
        if (field == "atmos") { k.box(42f, 170f, 8f, 140f, DIM, .5f); k.bar(44f, 310f - 138f * heat, 4f, 138f * heat, if (heat > .7f) RED else AMBER, .9f); k.text(60f, 316f, "heat", 16f, if (heat > .7f) RED else DIM) }
        k.text(582f, 332f, "thrust", 16f, DIM, 2); k.text(320f, 428f, "$passed / ${gates.size}" + if (hits > 0) "   strikes $hits" else "", 16f, if (hits > 2) AMBER else DIM, 1)
        val nx = 320f + (i0(x) * 40f); k.line(nx - 8, 240f, nx + 8, 240f, WHITE, .35f)
        gates.firstOrNull { it.state == 0 }?.let { g -> val dx = g.x - x - vx * .5f; val dy = g.y - y - vy * .5f; if (hypot(dx, dy) > g.r * .5f) { val a = atan2(dx, dy); arrow(k, 320f + sin(a) * 92f, 240f - cos(a) * 92f, a) } }
    }
    private fun i0(v: Float) = v / reach
}

/** Find a signal with your head, then hold the note with your finger. */
class Tune(spec: ActSpec, s: Stage) : Act(spec, s) {
    val kind = spec.str("kind"); private val limit = spec.num("dur", 80f); private val first = spec.num("target", .5f); private val second = spec.num("hidden", .5f)
    var stage = 0; private set
    val goal get() = if (kind == "spectrum" && stage == 1) second else first
    val bearing get() = if (kind == "radio") (second - .5f) * .84f else 0f
    var f = if (first > .5f) .16f else .84f; private set
    var lock = 0f; private set
    var clear = 0f; private set
    private var next = 0f; private var phase = 0f; private val trail = FloatArray(120); private var head = 0f; private var yaw = 0f
    private var wrong = 0; private var had = false; override val slips get() = wrong
    override val progress get() = if (kind == "spectrum") (stage + lock / 3f) / 2f else lock / 3f
    override val tension get() = .25f + .4f * clear
    override fun step(dt: Float, i: Intent) {
        t += dt; yaw = i.yaw; val fine = if (abs(f - goal) < .06f) .28f else if (abs(f - goal) < .16f) .5f else .85f; f = (f + i.slide * fine).coerceIn(0f, 1f)
        val df = near(f - goal, if (kind == "beat") .055f else .05f); head = if (kind == "radio") near(i.yaw - bearing, .11f) else 1f; clear = approach(clear, df * head, 5f, dt)
        lock = (lock + dt * if (clear > .62f) 1f else -.7f).coerceIn(0f, 3f)
        if (abs(f - goal) < .05f) had = true else if (had && abs(f - goal) > .11f) { had = false; wrong++ } // it was there, and it went by
        when (kind) {
            "radio" -> { s.sfx.noise(.16f * (1f - .85f * clear)); s.sfx.tone(180f + 700f * f, .035f * (1f - clear) * head); next -= dt; if (next <= 0f) { next = 1.1f; if (head * near(f - goal, .2f) > .1f) s.sfx.fx("pulse", .15f + .5f * clear, bearing - i.yaw, 1f) } }
            "beat" -> { val b = 196f; s.sfx.tone(b, .09f, b + (f - goal) * 46f, .09f) }
            else -> { s.sfx.tone(260f + 420f * f, .05f, 260f + 420f * goal, .05f * clear); s.sfx.noise(.03f) }
        }
        phase += dt * (f - goal) * 40f; for (n in 0 until trail.size - 1) trail[n] = trail[n + 1]; trail[trail.size - 1] = clear
        if (t > limit * 1.5f) f = approach(f, goal, .8f, dt); val need = if (kind == "radio" && t > limit * 1.5f) 1f else 0f; if (need > 0f && head < .5f) lock = min(3f, lock + dt * 1.6f)
        if (lock >= 3f) { if (kind == "spectrum" && stage == 0) { stage = 1; lock = 0f; clear = 0f; had = false; f = if (second > .5f) .2f else .8f; s.sfx.fx("lock", .6f) } else { s.sfx.fx("lock", .7f); finish(if (t < limit) 2 else 1) } }
    }
    override fun draw(k: Ink) {
        val c = if (clear > .62f) GREEN else CYAN; val help = nudge >= 2f && clear < .5f; val way = if (f > goal) -1.5708f else 1.5708f; fun slide(x: Float, y: Float) { if (abs(f - goal) > .02f) arrow(k, x + (if (f > goal) -26f else 26f), y, way) }
        when (kind) {
            "radio" -> {
                hint(k, "turn your head  find it    slide  tune it"); val a = yaw - bearing
                for (n in 0 until 200) { val x0 = 120f + n * 2f; fun y(q: Int): Float { val u = q / 200f; val sig = sin(u * 60f + t * 9f) * exp(-((u * 3f + t * .9f) % 1f) * 5f); val no = sin(q * 12.9f + t * 71f) * sin(q * 4.1f - t * 53f); return 350f - 34f * (sig * clear + no * (1f - clear) * .55f) }; k.line(x0, y(n), x0 + 2f, y(n + 1), c, .9f) }
                k.box(120f, 398f, 400f, 9f, DIM, .5f); val x = 120f + 400f * f; k.line(x, 392f, x, 413f, c, 1f); k.arc(320f, 150f, 52f, -1.9f, 1.9f, DIM, .5f); val q = (yaw / .42f).coerceIn(-1f, 1f) * 1.9f; k.line(320f + 40f * sin(q), 150f - 40f * cos(q), 320f + 60f * sin(q), 150f - 60f * cos(q), c, 1f)
                k.arc(320f, 150f, 30f * head + 2f, c = c, a = .3f + .7f * head, n = 30); k.text(320f, 224f, if (head > .6f) "bearing good" else if (help) (if (a > 0) "\u2039  turn left" else "turn right  \u203A") else "listening", 17f, if (head > .6f) GREEN else DIM, 1)
                if (head < .6f) arrow(k, if (a > 0) 236f else 404f, 150f, if (a > 0) -1.5708f else 1.5708f) else slide(x, 402f)
                k.text(320f, 432f, if (head > .6f && help) (if (f > goal) "\u2039  slide back" else "slide forward  \u203A") else "1.42 GHz + ${(f * 90).toInt()} kHz", 17f, if (help) AMBER else DIM, 1)
            }
            "beat" -> {
                hint(k, "slide until the beating slows and stops"); val d = abs(f - goal)
                for (n in 0 until 220) { fun y(q: Int): Float { val u = q / 220f * 40f; return 240f + 60f * (sin(u) + sin(u * (1f + (f - goal) * .55f) + phase)) * .5f }; k.line(100f + n * 2f, y(n), 102f + n * 2f, y(n + 1), c, .9f) }
                slide(320f, 426f); k.arc(320f, 240f, 104f, c = DIM, a = .35f); k.arc(320f, 240f, 104f, 0f, 6.283f * lock / 3f, GREEN, 1f); k.text(320f, 384f, if (d < .004f) "still" else "beating %.1f times a second".format(d * 46f), 20f, c, 1); if (help) k.text(320f, 408f, if (f > goal) "\u2039  slide back" else "slide forward  \u203A", 17f, AMBER, 1)
            }
            else -> {
                hint(k, "slide the pattern until every line falls in a gap"); val lines = if (stage == 0) floatArrayOf(.10f, .17f, .43f, .69f, .74f) else floatArrayOf(.08f, .30f, .36f, .58f, .86f); val off = (f - goal) * .9f
                for (n in 0 until 240) { fun y(q: Int): Float { val u = q / 240f; var v = .78f - .25f * u + .03f * sin(u * 70f + 2f) + .015f * sin(u * 190f + t * 3f); for (l in lines) v -= .34f * near(u - l, .011f); return 330f - 190f * v }; k.line(80f + n * 2f, y(n), 82f + n * 2f, y(n + 1), if (n < 80) 0x7FB6FF else if (n < 160) 0x8CFFB0 else 0xFF9A7A, .9f) }
                for (l in lines) { val u = l + off; if (u in 0f..1f) { val x = 80f + 480f * u; k.line(x, 146f, x, 340f, c, .85f) } }
                slide(320f, 440f); k.text(320f, 374f, if (stage == 0) "OXYGEN" else "METHANE", 22f, c, 1, 0f, 1); k.text(320f, 398f, if (stage == 0) "a gas that never lasts unless something keeps making it" else "made on Earth by swamps, cattle and termites", 17f, DIM, 1); if (help) k.text(320f, 422f, if (f > goal) "\u2039  slide back" else "slide forward  \u203A", 17f, AMBER, 1)
            }
        }
        if (kind != "beat" && !s.telling) gauge(k, 240f, 76f, 160f, lock / 3f, GREEN)
    }
}

/** A surgeon's test: hold the light where it is needed and do not shake. */
class Steady(spec: ActSpec, s: Stage) : Act(spec, s) {
    val dur = spec.num("dur", 16f); var held = 0f; private set
    var ox = 0f; var oy = 0f; private set
    private var good = 0f; private var beat = 0f; private var cut = 0; private var seed = spec.id.hashCode() % 100 * .1f
    private var wrong = 0; private var had = false; override val slips get() = wrong
    override val progress get() = held / dur
    override val patience get() = 11f
    override val tension get() = .3f + .3f * held / dur
    override fun step(dt: Float, i: Intent) {
        t += dt; val a = .075f * min(1f, t / 4f); val tx = a * sin(t * .43f + seed) + .02f * sin(t * 1.1f); val ty = a * .7f * sin(t * .31f + seed * 2f); ox = tx - i.yaw; oy = ty - i.pitch
        val e = hypot(ox, oy); val on = near(e, .052f) * (1f - ((i.shake - .22f) / .7f).coerceIn(0f, .85f)); good = approach(good, on, 6f, dt)
        held = (held + dt * (if (good > .45f) good * 1.15f else -.35f)).coerceIn(0f, dur); if (t > dur * 3f) held += dt * .7f
        if (good > .6f) had = true else if (had && good < .2f) { had = false; wrong++ }
        beat -= dt; if (beat <= 0f) { beat = lerp(.72f, 1.15f, held / dur); s.sfx.fx("heart", .35f + .15f * good) }
        val c = (held / dur * 5).toInt(); if (c > cut) { cut = c; s.sfx.fx("scan", .35f, 0f, .9f + .08f * c) }
        s.sfx.tone(330f + 110f * held / dur, .03f * good); if (held >= dur) finish(if (t < dur * 2f) 2 else 1)
    }
    override fun draw(k: Ink) {
        hint(k, "keep your head on the light, and breathe"); val sc = 320f / s.tanX; val x = 320f + tan(ox) * sc; val y = 240f - tan(oy) * sc; val c = if (good > .45f) GREEN else AMBER
        k.arc(x, y, 34f, c = c, a = .8f); k.arc(x, y, 42f, 0f, 6.283f * held / dur, GREEN, 1f); for (n in 0..7) { val a = n * .785f + t * .3f; k.line(x + 22 * cos(a), y + 22 * sin(a), x + (28 + 5 * sin(t * 6 + n)) * cos(a), y + (28 + 5 * sin(t * 6 + n)) * sin(a), c, .6f) }
        k.arc(320f, 240f, 5f, c = WHITE, a = 1f, n = 12); k.line(320f, 240f, x, y, c, .35f)
        if (hypot(ox, oy) > .045f) { val a = atan2(ox, oy); arrow(k, 320f + sin(a) * 30f, 240f - cos(a) * 30f, a) }
        k.text(320f, 330f, if (good > .45f) "steady" else if (hypot(ox, oy) > .07f) "follow the light" else "be still", 20f, c, 1)
        fun e(q: Int): Float { val u = (q / 100f * 3f - t * .9f) - floor(q / 100f * 3f - t * .9f); return 400f - 26f * (near(u - .5f, .02f) - .3f * near(u - .55f, .02f) + .18f * near(u - .75f, .05f)) }; for (n in 0 until 100) k.line(220f + n * 2f, e(n), 222f + n * 2f, e(n + 1), GREEN, .8f)
    }
}

/** No friction, no brakes. Line up, match the roll, arrive slowly. */
class Dock(spec: ActSpec, s: Stage) : Act(spec, s) {
    private val dawn = spec.str("target") == "dawn"; private val obj = s.scene.obj(spec.str("target"))!!; private val dur = spec.num("dur", 90f); private val from = s.cam
    var x = 9f; var y = -6f; var vx = 0f; var vy = 0f; var z = if (dawn) 60f else 90f; var vz = 0f; var tries = 0; var roll = 0f; var bad = false; private set
    val wantRoll get() = .20f * sin(t * .10f + .9f); private val z0 = z; private var bump = 0f; private var puff = 0f; private var note = ""; private var noteT = 0f
    private val slack get() = 1f + tries * .5f + max(0f, t / dur - 1f) * 2.2f
    override val progress get() = 1f - z / z0
    override val slips get() = tries
    override val tension get() = .35f + .5f * (1f - z / z0)
    private val held = s.scene.objs.filter { it.mesh == "opus" }.also { l -> l.forEach { it.on = false } }; private val turn0 = obj.turn
    init { obj.turn = 0f }
    override fun step(dt: Float, i: Intent) {
        t += dt; bump = max(0f, bump - dt * 1.5f); noteT -= dt; puff = max(0f, puff - dt * 3f)
        val hx = (i.yaw / .22f).coerceIn(-1f, 1f); val hy = (i.pitch / .18f).coerceIn(-1f, 1f)
        vx += (hx * 5.5f - vx * .95f) * dt; vy += (hy * 5.5f - vy * .95f) * dt; x += vx * dt; y += vy * dt; x = x.coerceIn(-24f, 24f); y = y.coerceIn(-24f, 24f)
        roll = approach(roll, i.roll.coerceIn(-.6f, .6f), 3.5f, dt)
        if (i.slide != 0f) { vz = (vz + i.slide * 5f).coerceIn(-2f, 7f); if (puff <= 0f) { puff = 1f; s.sfx.fx("push", .35f) } }
        if (t > 8f && vz < .4f && z > 1f && t > dur) vz = approach(vz, .5f, .5f, dt)
        z -= vz * dt; z = min(z, z0 * 1.2f)
        bad = vz > 1.1f * slack
        if (z <= 0f) {
            val off = hypot(x, y); val r = abs(roll - wantRoll)
            if (off < 1.6f * slack && r < .10f * slack && !bad) { z = 0f; s.sfx.fx("latch", .9f, 0f, .6f); leave(); finish(if (tries == 0) 2 else 1) }
            else { tries++; bump = 1f; z = 14f; vz = if (dawn) .3f else .2f; vx *= -.3f; vy *= -.3f; s.sfx.fx("hit", .7f); noteT = 4f; note = if (bad) "too fast: slide back to slow down" else if (off >= 1.6f * slack) "off centre" else "match the roll: tilt your head" }
        }
        val m = obj.matrix(); val sh = bump * .5f * sin(t * 50f)
        val e: V; val l: V; val u: V
        if (!dawn) { e = V(x + sh, y, 486f + z); l = V(x, y, 440f); u = V(0f, 1f, 0f) } else { e = V(x + sh, -76f - z, -40f + y); l = V(x, -30f, -40f + y); u = V(0f, 0f, 1f) }
        val goal = Cam(M4.point(m, e), M4.point(m, l), 44f, 0f, max(z + 6f, 8f), M4.dir(m, u).unit()); val b = ease(t / 3f); s.cam = if (b < 1f) mix(from, goal, b) else goal
        s.sfx.thrust(.08f + .1f * (abs(hx) + abs(hy)), .6f)
    }
    private fun leave() { held.forEach { it.on = true }; obj.turn = turn0 }
    override fun draw(k: Ink) {
        hint(k, "look  drift    tilt head  roll    slide  closing speed"); val off = hypot(x, y); val okO = off < 1.6f * slack; val okR = abs(roll - wantRoll) < .10f * slack; val c = if (okO && okR && !bad) GREEN else CYAN
        // the ship's own cross stays on the glass; the collar's cross drifts and turns
        val q = 9f / (z * .25f + 6f) * 26f; val tx = (320f - x * q).coerceIn(90f, 550f); val ty = (240f + y * q).coerceIn(90f, 390f); val a = wantRoll - roll
        k.line(292f, 240f, 312f, 240f, WHITE, .9f); k.line(328f, 240f, 348f, 240f, WHITE, .9f); k.line(320f, 212f, 320f, 232f, WHITE, .9f); k.line(320f, 248f, 320f, 268f, WHITE, .9f)
        for (n in 0..3) { val r = a + n * 1.5708f; k.line(tx + 14 * sin(r), ty - 14 * cos(r), tx + 60 * sin(r), ty - 60 * cos(r), if (okR && okO) GREEN else AMBER, .95f) }; k.arc(tx, ty, 60f, c = if (okO) GREEN else AMBER, a = .7f); k.arc(320f, 240f, 118f, a - .06f, a + .06f, if (okR) GREEN else AMBER, 1f, 4); k.arc(320f, 240f, 118f, -.04f, .04f, WHITE, 1f, 4)
        if (!okO) { val w = atan2(tx - 320f, 240f - ty); arrow(k, 320f + sin(w) * 80f, 240f - cos(w) * 80f, w) }; if (!okR) { val sd = if (a > 0) 1f else -1f; arrow(k, 320f + sd * 46f, 118f, 1.5708f * sd, if (a > 0) "tilt right" else "tilt left") }; if (bad) arrow(k, 610f, 250f, 0f)
        k.text(560f, 200f, "%.0f m".format(z), 24f, WHITE, 2); k.text(560f, 224f, "%.1f m/s".format(vz), 20f, if (bad) RED else c, 2); k.text(560f, 246f, if (bad && z < 40) "too fast" else if (vz < .15f) "slide to close" else "", 16f, if (bad) RED else AMBER, 2)
        k.box(588f, 160f, 8f, 180f, DIM, .5f); k.bar(590f, 162f + 176f * (z / z0).coerceIn(0f, 1f), 4f, 176f * (1 - z / z0).coerceIn(0f, 1f), c, .9f); if (noteT > 0) k.text(320f, 420f, note, 19f, AMBER, 1)
    }
}

/** Raise your face for a high note and lower it for a low one, and sing with something eleven kilometres long. */
class Chorus(spec: ActSpec, s: Stage) : Act(spec, s) {
    val notes = spec.str("notes").split(',').map { it.toInt() }; private val dur = spec.num("dur", 75f); var at = 0; private set
    var round = 0; private set
    var voice = 0f; private set
    private var wrong = 0; private var had = false; override val slips get() = wrong
    private var held = 0f; private var lift = 0f; private val trail = FloatArray(90); private var match = 0f
    val goal get() = notes[at] + if (round == 1) 2 else 0
    private fun hz(n: Float): Float { val sc = floatArrayOf(0f, 2f, 4f, 7f, 9f, 12f, 14f, 16f, 19f, 21f); val i = n.coerceIn(0f, 8.99f); val a = i.toInt(); return 110f * 2f.pow(lerp(sc[a], sc[a + 1], i - a) / 12f) }
    override val progress get() = (round * notes.size + at) / (notes.size * 2f)
    override val patience get() = 13f
    override val tension get() = .2f + .6f * (round * notes.size + at) / (notes.size * 2f)
    override fun step(dt: Float, i: Intent) {
        t += dt; lift = (lift + i.slide * 5f + i.lift * 4f).coerceIn(-6f, 6f); val want = (i.pitch / .062f + 2f + lift).coerceIn(0f, 8f); voice = approach(voice, want, 7f, dt)
        match = approach(match, near(voice - goal, .75f), 8f, dt); held += dt * if (match > .5f) 1f else -.2f; held = max(0f, held); if (t > dur) held += dt * .8f
        if (match > .6f) had = true else if (had && match < .15f) { had = false; wrong++ }
        s.sfx.tone(hz(voice), .10f, hz(notes[at].toFloat()) * if (round == 1) 1f else .5f, .07f + .05f * match)
        for (n in 0 until trail.size - 1) trail[n] = trail[n + 1]; trail[trail.size - 1] = voice
        if (held > 1.25f) { held = 0f; had = false; match = 0f; at++; s.sfx.fx("tick", .2f); s.scene.objs.firstOrNull { it.mesh == "choir" }?.let { it.glow = 1.6f }; if (at >= notes.size) { at = 0; round++; if (round == 2) { at = notes.size - 1; round = 1; finish(if (t < dur) 2 else 1) } } }
        s.scene.objs.forEach { if (it.mesh == "choir") it.glow = approach(it.glow, 1f + .5f * match, 2f, dt) }
    }
    override fun draw(k: Ink) {
        hint(k, "lift your face  high    lower it  low"); fun y(n: Float) = 350f - n * 26f
        for (n in 0..8) k.line(110f, y(n.toFloat()), 530f, y(n.toFloat()), DIM, .16f)
        for ((n, v) in notes.withIndex()) { val x = 330f + (n - at) * 74f - held / 1.25f * 40f; if (x < 100 || x > 540) continue; val g = v + if (round == 1) 2 else 0; val c = if (n < at) DIM else if (n == at) (if (match > .5f) GREEN else CYAN) else WHITE; k.bar(x, y(g.toFloat()) - 6, 58f, 12f, c, if (n == at) 1f else .7f) }
        for (n in 0 until trail.size - 1) k.line(150f + n * 2f, y(trail[n]), 152f + n * 2f, y(trail[n + 1]), WHITE, .2f + .8f * n / trail.size); k.arc(330f, y(voice), 9f, c = if (match > .5f) GREEN else WHITE, a = 1f, n = 20)
        if (abs(voice - goal) > .6f) arrow(k, 296f, y(voice) + (if (goal > voice) -8f else 8f), if (goal > voice) 0f else PI.toFloat(), if (goal > voice) "higher" else "lower")
        k.text(320f, 400f, if (round == 0) "sing its song" else "now sing beside it", 19f, if (match > .5f) GREEN else WHITE, 1)
    }
}

/** Fall round something enormous. Choose the burn, see where physics takes you, then commit to it. */
class Plot(spec: ActSpec, s: Stage) : Act(spec, s) {
    val hole = spec.str("body") == "hole"; private val gm = if (hole) 1.6f else 1.1f; private val rs = if (hole) 1f else .28f; private val floorR = if (hole) 2.6f else 1.5f; private val dur = spec.num("dur", 120f)
    private val p0 = if (hole) V(-13f, 0f, 3.5f) else V(-12f, 0f, -4f); private val v0 = if (hole) V(.17f, 0f, .10f) else V(.14f, 0f, -.12f); var burn = .30f; var angle = 0f; private set
    private var gate: V? = null; val goal get() = gate!!; val goalR = if (hole) 1.5f else 1.35f; val answer = if (hole) .62f to .16f else .55f to -.14f
    var path = fly(burn, 0f); private set
    var flying = false; private set
    var tries = 0; private set
    private var ft = 0f; private var ship = p0; private var note = ""; private var noteT = 0f; private var stale = 0f; private var assist = false
    class Path(val x: FloatArray, val y: FloatArray, val n: Int, val hit: Int, val sunk: Boolean, val near: Float)
    override val slips get() = tries
    override val patience get() = 25f
    override fun nextHelp() = if (flying) null else super.nextHelp()
    override val tension get() = if (flying) .95f else .4f
    init { val g = fly(answer.first, answer.second, null); val k = (g.n * .74f).toInt(); gate = V(g.x[k], 0f, g.y[k]); path = fly(burn, angle) }
    fun fly(b: Float, a: Float, target: V? = gate): Path {
        val d = atan2(v0.z, v0.x) + a; val v = V(v0.x + cos(d) * b * .22f, 0f, v0.z + sin(d) * b * .22f); val n = 420; val h = .28f; val xs = FloatArray(n); val ys = FloatArray(n); var x = p0.x; var y = p0.z; var vx = v.x; var vy = v.z; var low = 1e9f; var hit = -1; var k = 0
        fun acc(px: Float, py: Float): Float { val r = sqrt(px * px + py * py); val q = max(r - rs, .15f); return -gm * .05f / (q * q * r) }
        while (k < n) {
            xs[k] = x; ys[k] = y; val r = hypot(x, y); low = min(low, r); if (r < floorR) return Path(xs, ys, k + 1, -1, true, low); if (target != null && hit < 0 && hypot(x - target.x, y - target.z) < goalR) hit = k; if (r > 20f) return Path(xs, ys, k + 1, hit, false, low)
            val a1 = acc(x, y); val k1x = vx; val k1y = vy; val l1x = a1 * x; val l1y = a1 * y; val x2 = x + h / 2 * k1x; val y2 = y + h / 2 * k1y; val a2 = acc(x2, y2); val k2x = vx + h / 2 * l1x; val k2y = vy + h / 2 * l1y; val l2x = a2 * x2; val l2y = a2 * y2
            val x3 = x + h / 2 * k2x; val y3 = y + h / 2 * k2y; val a3 = acc(x3, y3); val k3x = vx + h / 2 * l2x; val k3y = vy + h / 2 * l2y; val l3x = a3 * x3; val l3y = a3 * y3; val x4 = x + h * k3x; val y4 = y + h * k3y; val a4 = acc(x4, y4); val k4x = vx + h * l3x; val k4y = vy + h * l3y; val l4x = a4 * x4; val l4y = a4 * y4
            x += h / 6 * (k1x + 2 * k2x + 2 * k3x + k4x); y += h / 6 * (k1y + 2 * k2y + 2 * k3y + k4y); vx += h / 6 * (l1x + 2 * l2x + 2 * l3x + l4x); vy += h / 6 * (l1y + 2 * l2y + 2 * l3y + l4y); k++
        }
        return Path(xs, ys, n, hit, false, low)
    }
    override fun step(dt: Float, i: Intent) {
        t += dt; noteT -= dt
        if (!flying) {
            burn = (burn + i.slide * .34f).coerceIn(0f, 1f); angle = approach(angle, (i.yaw * 1.5f).coerceIn(-.7f, .7f), 5f, dt)
            if (!showing && (tries >= 4 || t > dur * 1.2f)) { assist = true; burn = approach(burn, answer.first, .5f, dt); angle = approach(angle, answer.second, 2f, dt) }
            stale += dt; if (stale > .06f) { stale = 0f; path = fly(burn, angle) }; s.sfx.tone(70f + 40f * burn, .05f, 70f + 40f * burn + if (path.hit > 0) 35f else 3f, .04f)
            if (i.tap || (assist && t > dur * 2f)) { path = fly(burn, angle); flying = true; ft = 0f; s.sfx.fx("push", .7f, 0f, .7f) }
        } else {
            ft += dt; val k = min(path.n - 1, (ft * 62f).toInt()); ship = V(path.x[k], 0f, path.y[k]); val r = hypot(ship.x, ship.z); s.sfx.thrust(.4f * exp(-ft), .8f); s.sfx.tone(60f + 380f / (r + 1f), .10f, 90f + 380f / (r + 1f), .05f)
            if (path.hit in 0..k) { s.sfx.fx("jump", .8f); finish(if (tries == 0) 2 else 1) }
            else if (k >= path.n - 1) { flying = false; tries++; ship = p0; noteT = 6f; note = if (path.sunk) "that path ends inside. more burn, or a wider angle" else "that path misses the gate"; s.sfx.fx("alarm", .5f) }
        }
        val o = s.scene.obj("opus"); if (o != null) o.plume = if (flying) 1.2f else .1f
    }
    private fun px(x: Float) = 320f + x * 15.5f
    private fun py(y: Float) = 236f + y * 12f
    override fun draw(k: Ink) {
        hint(k, if (flying) "hold on" else "look  aim    slide  burn    tap  commit"); val r = if (hole) 15.5f else 6f
        for (n in 1..5) { val q = n * 2.7f; val a = .22f - n * .03f; for (j in 0 until 60) { val u = j * .10472f; val w = u + .10472f; k.line(px(q * cos(u)), py(q * sin(u)), px(q * cos(w)), py(q * sin(w)), DIM, a) } }
        k.arc(320f, 236f, r, c = if (hole) AMBER else CYAN, a = 1f); for (j in 0 until 36 step 2) { val u = j * .17453f; val w = u + .17453f; k.line(px(floorR * cos(u)), py(floorR * sin(u)), px(floorR * cos(w)), py(floorR * sin(w)), RED, .7f) }
        if (!hole) { val a = t * 7f; k.line(320f, 236f, 320f + 90 * cos(a), 236f + 60 * sin(a), CYAN, .35f); k.line(320f, 236f, 320f - 90 * cos(a), 236f - 60 * sin(a), CYAN, .35f) }
        val c = if (path.hit > 0) GREEN else if (path.sunk) RED else CYAN; var j = 0; while (j < path.n - 3) { val f = (t * 40f).toInt() % 24; val bright = if ((j - f) % 24 == 0) 1f else .6f; k.line(px(path.x[j]), py(path.y[j]), px(path.x[j + 3]), py(path.y[j + 3]), c, bright); j += 3 }
        k.arc(px(goal.x), py(goal.z), goalR * 13.5f, c = if (path.hit > 0) GREEN else PURPLE, a = .7f + .3f * sin(t * 4f)); k.arc(px(goal.x), py(goal.z), 4f, c = PURPLE, a = 1f, n = 10)
        val sx = px(ship.x); val sy = py(ship.z); k.arc(sx, sy, 6f, c = WHITE, a = 1f, n = 12); val d = atan2(v0.z, v0.x) + angle; if (!flying) k.line(sx, sy, sx + cos(d) * (18f + 60f * burn), sy + sin(d) * (18f + 60f * burn), AMBER, 1f)
        if (!flying && nudge >= 1f) { val e = atan2(v0.z, v0.x) + answer.second; val l = 18f + 60f * answer.first; for (n in 0..5) k.line(sx + cos(e) * l * n / 6f, sy + sin(e) * l * n / 6f, sx + cos(e) * l * (n + .5f) / 6f, sy + sin(e) * l * (n + .5f) / 6f, GREEN, .12f + .16f * nudge); if (abs(burn - answer.first) > .05f || abs(angle - answer.second) > .05f) arrow(k, sx + cos(e) * (l + 16f), sy + sin(e) * (l + 16f), atan2(cos(e), -sin(e))); if (nudge >= 2f && !s.telling && noteT <= 0f) k.text(320f, 96f, listOfNotNull(if (burn < answer.first - .05f) "more burn" else if (burn > answer.first + .05f) "less burn" else null, if (angle < answer.second - .05f) "turn right" else if (angle > answer.second + .05f) "turn left" else null).joinToString(", ").ifEmpty { "tap to commit" }, 17f, AMBER, 1) }
        val low = hypot(ship.x, ship.z); val slow = if (hole) sqrt(max(.02f, 1f - 1f / low)) else 1f
        k.text(66f, 404f, "burn %.0f%%".format(burn * 100), 19f, AMBER); k.text(66f, 428f, if (hole) "closest %.1f horizons".format(path.near) else "closest %.0f km".format(path.near * 40), 17f, if (path.sunk) RED else DIM); k.text(574f, 404f, if (path.hit > 0) "gate made" else if (path.sunk) "no way back" else "gate missed", 19f, c, 2); if (hole) k.text(574f, 428f, "clock at %.0f%%".format(slow * 100), 17f, DIM, 2)
        if (s.telling) Unit else if (noteT > 0) k.text(320f, 72f, note, 18f, AMBER, 1) else if (assist && !flying) k.text(320f, 72f, "Vael has laid in a course. tap to fly it", 18f, AMBER, 1)
    }
}

/** Nothing here is destroyed. Look to lean on a mass, tap to throw a push ahead of it. */
class Defend(spec: ActSpec, s: Stage) : Act(spec, s) {
    class Mass(val born: Float, val a: V, val b: V, val life: Float, val obj: Obj) { var turned = 0f; var age = -1f; var state = 0; var pos = a; var off = V(0f, 0f, 0f) }
    class Push(var p: V, val v: V) { var life = 2.4f }
    val count = spec.num("count", 14f).toInt(); val last = spec.num("final", 0f) > 0; private val dur = spec.num("dur", 75f); private val rnd = Random(56)
    val masses = ArrayList<Mass>(); val pushes = ArrayList<Push>(); var saved = 0; private set
    var lost = 0; private set
    var aimed: Mass? = null; private set
    private val base = s.cam; private var cool = 0f; private val allies = ArrayList<Pair<String, V>>()
    override val progress get() = saved.toFloat() / count
    override val slips get() = lost
    override val tension get() = .7f + .3f * lost / count
    init {
        val f = (base.look - base.eye).unit(); val r = (f cross V(0f, 1f, 0f)).unit(); val u = r cross f; s.scene.objs.filter { it.mesh == "stone" }.forEach { it.on = false }
        for (k in 0 until count) { val side = (rnd.nextFloat() * 2 - 1); val h = rnd.nextFloat(); val from = base.eye + f * 1150f + r * (side * 330f) + u * (110f + 170f * h); val to = base.eye + f * 300f + r * (side * 40f + (rnd.nextFloat() - .5f) * 170f) - u * (110f + 30f * h); val o = Obj("stone", V(0f, 9e5f, 0f), yaw = k * 1.7f, scale = (if (last) 19f else 11f) + rnd.nextFloat() * 8f, only = if (last) 1 else 2, det = .4f).apply { turn = .5f; on = false }; s.scene.objs += o
            masses += Mass(1.5f + k * (dur * .80f) / count, from, to, 17f, o) }
        if (last) { val w = s.rec
            if (w["ally.keep"] > 0) { allies += "Keepers" to base.eye + f * 190f + r * -95f + u * 10f; for (k in 0..5) s.scene.objs += Obj("keeper", base.eye + f * (175f + 12f * k) + r * (-95f + 13f * (k % 3)) + u * (4f + 9f * (k % 2)), yaw = k * 1f, det = .5f).apply { turn = .2f } }
            if (w["ally.choir"] > 0) { allies += "Choir" to base.eye + f * 1500f + r * -420f + u * 190f; s.scene.objs += Obj("choir", base.eye + f * 1700f + r * -520f + u * 260f, yaw = .9f, scale = .22f, det = 14f) }
            if (w["ally.way"] > 0) { allies += "Wayport" to base.eye + f * 330f + r * 120f + u * 55f; for (k in 0..3) s.scene.objs += Obj("traffic", base.eye + f * (330f + 60f * k) + r * (120f + 25f * k) + u * (55f - 28f * k), yaw = .8f, only = 1 + k, scale = .7f, det = .8f) }
            if (w["ally.league"] > 0) { allies += "Second Dawn" to base.eye + f * 620f + r * -210f + u * -20f; s.scene.objs += Obj("dawn", base.eye + f * 700f + r * -250f + u * -20f, yaw = .5f, scale = .55f, det = 6f) } }
    }
    override fun step(dt: Float, i: Intent) {
        t += dt; cool -= dt; s.cam = base; val aim = s.aim(); val e = base.eye; aimed = null; var best = .052f
        for (m in masses) { if (m.state == 0 && t > m.born) { m.state = 1; m.age = 0f; m.obj.on = true }; if (m.state == 0) continue
            m.age += dt; if (m.state == 2) m.off = m.off + (m.off.unit() * (26f * dt * m.age))
            m.pos = lerp(m.a, m.b, m.age / m.life) + m.off; m.obj.pos = m.pos; m.obj.glow = 1f + m.turned
            if (m.state == 1) { val d = (m.pos - e); val a = acos(((d dot aim) / d.len).coerceIn(-1f, 1f)); if (a < best) { best = a; aimed = m }
                if (m.age >= m.life) { m.state = 3; lost++; m.obj.on = false; s.sfx.fx("boom", .55f, 0f, .7f) } } else if (m.age > m.life * 1.6f) m.obj.on = false }
        aimed?.let { it.turned += dt * .40f }
        if (i.tap && cool <= 0f) { cool = .35f; pushes += Push(e + aim * 30f, aim * 620f); s.sfx.fx("push", .5f, 0f, 1.2f) }
        for (p in pushes) { val q = p.p; p.p = p.p + p.v * dt; p.life -= dt; for (m in masses) if (m.state == 1 && p.life > 0) { val w = p.p - q; val h = ((m.pos - q) dot w) / (w dot w); val c = q + w * h.coerceIn(0f, 1f); if ((m.pos - c).len < m.obj.scale + 24f) { m.turned += .62f; p.life = 0f; s.sfx.fx("ice", .4f, 0f, 1.1f) } } }; pushes.removeAll { it.life <= 0f }
        for (n in allies.indices) helped(n)?.let { it.turned += dt * .045f }
        for (m in masses) if (m.state == 1 && m.turned >= 1f) { m.state = 2; saved++; val d = (m.pos - e); m.off = (d - aim * (d dot aim) + V(.1f, .3f, 0f)).unit() * .5f; s.sfx.fx("ice", .6f, 0f, .7f) }
        s.sfx.thrust(if (aimed != null) .28f else 0f, 1.6f)
        if (masses.all { it.state >= 2 } || t > dur * 1.6f) { val r = saved.toFloat() / count; finish(if (r >= .75f) 2 else if (r >= .40f || !last) 1 else 0) }
    }
    private fun helped(n: Int): Mass? = masses.filter { it.state == 1 && it !== aimed }.sortedByDescending { it.age / it.life }.getOrNull(n)
    override fun draw(k: Ink) {
        hint(k, "look  lean on it    tap  push ahead of it"); val aim = s.aim(); val e = base.eye
        for (m in masses) if (m.state == 1 || m.state == 2 && m.age < m.life) { val q = s.project(m.pos); if (q[2] < 0) continue; val c = if (m.state == 2) GREEN else if (m === aimed) CYAN else if (m.age / m.life > .6f) RED else AMBER; val r = 15f + 9f * m.age / m.life; k.arc(q[0], q[1], r, c = c, a = .5f, n = 20); k.arc(q[0], q[1], r + 3, 0f, 6.283f * min(1f, m.turned), GREEN, .95f, 24)
            if (m.state == 1) { val d = (m.pos - e).len / 620f; val p = s.project(lerp(m.a, m.b, (m.age + d) / m.life)); k.line(q[0], q[1], p[0], p[1], c, .35f); k.line(p[0] - 5, p[1], p[0] + 5, p[1], c, .8f); k.line(p[0], p[1] - 5, p[0], p[1] + 5, c, .8f) } }
        aimed?.let { m -> val r = V(3f, -5f, 0f); k.line3(e + aim * 14f + r, m.pos, CYAN, .8f); k.line3(e + aim * 14f + V(-3f, -5f, 0f), m.pos, CYAN, .8f) }
        for ((n, a) in allies.withIndex()) helped(n)?.let { k.line3(a.second, it.pos, PURPLE, .45f + .3f * sin(t * 6f + n)) }
        for (p in pushes) { val u = p.v.unit(); val r = (u cross V(0f, 1f, 0f)).unit(); k.ring3(p.p, r, r cross u, 9f, WHITE, .9f, 18) }
        masses.filter { it.state == 1 }.maxByOrNull { it.age / it.life - it.turned * .3f }?.let { m -> val q = s.project(m.pos); val dx = if (q[2] > 0) q[0] - 320f else 320f - q[0]; val dy = if (q[2] > 0) 240f - q[1] else q[1] - 240f; val r = hypot(dx, dy); val a = atan2(dx, dy); if (r > 46f) arrow(k, 320f + sin(a) * 40f, 240f - cos(a) * 40f, a) else if (nudge >= 2f) mark(k, q[0], q[1], 22f) }
        k.arc(320f, 240f, 9f, c = WHITE, a = .9f, n = 16); k.line(320f, 224f, 320f, 231f, WHITE, .9f); k.line(320f, 249f, 320f, 256f, WHITE, .9f); k.line(304f, 240f, 311f, 240f, WHITE, .9f); k.line(329f, 240f, 336f, 240f, WHITE, .9f)
        k.text(66f, 428f, "$saved turned", 20f, GREEN); k.text(574f, 428f, "${count - saved - lost} falling", 20f, AMBER, 2); if (allies.isNotEmpty()) k.text(320f, 428f, allies.joinToString("  ") { it.first }, 16f, PURPLE, 1, 260f)
    }
}

/** Something dark is falling between here and the stars. It gives no light, so watch for what it hides. */
class Watch(spec: ActSpec, s: Stage) : Act(spec, s) {
    val count = spec.num("count", 3f).toInt(); private val dur = spec.num("dur", 75f); private val rnd = Random(41); private val from = s.cam; private val base = s.scene.shots[s.scene.view]?.invoke(1f) ?: s.cam // where the shot is heading
    private val f = (base.look - base.eye).unit(); private val r = (f cross V(0f, 1f, 0f)).unit(); private val u = r cross f
    private fun sky(a: Float, p: Float) = base.eye + (f * (cos(a) * cos(p)) + r * (sin(a) * cos(p)) + u * sin(p)) * 600f
    private val others = List(30) { sky(rnd.nextFloat() * 1.1f - .55f, rnd.nextFloat() * .7f - .33f) to .7f + rnd.nextFloat() * .9f }
    private var pass = 0; var path = lay(); private set
    var at = 0; private set
    var seen = 0; private set
    private var clock = -4f; private var held = 0f; private var missed = 0; private val marks = ArrayList<V>()
    /** The star that is next to go, or that has just gone. */
    val star get() = path[at]
    val out get() = clock > WAIT
    override val slips get() = missed
    override val progress get() = seen.toFloat() / count
    override val patience get() = 14f
    override val tension get() = .35f + .2f * seen
    private fun lay(): List<V> { val d = if (pass % 2 == 0) 1f else -1f; return List(9) { n -> sky(d * (-.36f + .088f * n), .20f - .047f * n + .05f * (pass % 3)) } }
    override fun step(dt: Float, i: Intent) {
        t += dt; clock += dt; val up = ease(t / 3f); s.cam = if (up < 1f) mix(from, base, up) else base; val aim = s.aim(); val d = (star - base.eye).unit(); val wide = .075f + .02f * missed + max(0f, t / dur - 1f) * .3f
        if (out) held = if (acos((aim dot d).coerceIn(-1f, 1f)) < wide) held + dt else 0f
        if (held > .3f) { marks += star; seen++; s.sfx.fx("lock", .5f, 0f, .8f + .15f * seen); if (seen >= count) { finish(if (t < dur) 2 else 1); return }; next() } else if (clock > WAIT + GONE) { missed++; s.sfx.fx("back", .25f); next() }
        if (t > dur * 2f) finish(1)
    }
    private fun next() { clock = 0f; held = 0f; at++; if (at >= path.size) { pass++; path = lay(); marks.clear(); at = 0; clock = -2f } }
    private fun dot(k: Ink, p: V, size: Float, a: Float) { val q = s.project(p); if (q[2] < 0 || q[0] !in 6f..634f || q[1] !in 6f..474f) return; val w = 1.2f * size; k.line(q[0] - w, q[1], q[0] + w, q[1], WHITE, a); k.line(q[0], q[1] - w, q[0], q[1] + w, WHITE, a); k.arc(q[0], q[1], w * .7f, c = WHITE, a = a * .8f, n = 6) }
    override fun draw(k: Ink) {
        hint(k, "look at a star as it goes out"); if (t < 2.4f) return; for ((n, o) in others.withIndex()) dot(k, o.first, o.second, .55f + .2f * sin(t * 2f + n * 1.7f)); for ((n, p) in path.withIndex()) dot(k, p, 2.1f, if (n == at && out) max(0f, 1f - (clock - WAIT) * 6f) else .85f + .15f * sin(t * 2.6f + n))
        for (m in marks) { val q = s.project(m); if (q[2] > 0) k.arc(q[0], q[1], 13f, c = GREEN, a = .9f, n = 20) }
        // two points make a line, and the line says where to look next
        if (marks.size >= 2 || showing || nudge >= 4f) { val a = s.project(marks.firstOrNull() ?: path[0]); val b = s.project(star); if (a[2] > 0 && b[2] > 0) for (n in 0 until 16) { val v = (n + (t * .8f) % 1f) / 16f; k.line(lerp(a[0], b[0], v), lerp(a[1], b[1], v), lerp(a[0], b[0], v + .03f), lerp(a[1], b[1], v + .03f), GREEN, .55f) } }
        val q = s.project(star); val r = hypot(q[0] - 320f, q[1] - 240f); if (r > 90f && !showing) { val a = atan2(q[0] - 320f, 240f - q[1]); arrow(k, 320f + sin(a) * 60f, 240f - cos(a) * 60f, a) } else mark(k, q[0], q[1], 16f)
        if (out && held > 0f) k.arc(q[0], q[1], 18f, 0f, 6.283f * held / .3f, GREEN, 1f, 20)
        if (!showing) { k.arc(320f, 240f, 22f, c = CYAN, a = .55f, n = 30); k.line(320f, 212f, 320f, 220f, CYAN, .6f); k.line(320f, 260f, 320f, 268f, CYAN, .6f) }
        k.text(320f, 432f, if (seen == 0) "none marked yet" else "$seen of $count marked", 18f, if (seen > 0) GREEN else DIM, 1)
    }
    companion object { const val WAIT = 2.8f; const val GONE = 2.4f }
}
