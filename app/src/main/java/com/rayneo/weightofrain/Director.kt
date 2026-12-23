package com.rayneo.weightofrain

import kotlin.math.*

/** One piece of film: when the camera starts, when it stops, and what the player goes to look at. */
class Take(val name: String, val start: String, val end: String, val max: Float, val flags: Set<String>, val see: List<String>)

/** Plays the whole game with the [Pilot] and calls for the camera at the moments the shot list names.
 *  Between takes the game runs as fast as it can. No Android here, so the shot list is rehearsed in a test. */
class Director(list: String, private val game: Game, private val only: Set<String> = emptySet()) {
    private class Run(val how: String, val arg: String, val want: Map<String, String>, val takes: ArrayDeque<Take>)
    private val runs = ArrayDeque<Run>(); private var run: Run? = null; private val pilot = Pilot(); private val path = ArrayDeque<String>()
    var rolling: Take? = null; private set
    var rolled = 0f; private set
    var action: (Take) -> Unit = {}; var cut: (Take, Float) -> Unit = { _, _ -> }; var clean = false; private set
    val missed = ArrayList<String>(); private var t = 0f; private val said = HashSet<String>(); private var was: Line? = null; private val acts = HashSet<String>(); private val chosen = HashSet<String>(); private var lastChoice = ""; private var tail = -1f; private var shot = 0f; private var seen = 0
    init {
        for (l in list.lines().map { it.trim() }.filter { it.isNotEmpty() && it[0] != '#' }) { val f = l.split('|').map { it.trim() }; val w = f[0].split(Regex("\\s+"), 3)
            when (w[0]) {
                "run" -> runs += Run(w[1], w.getOrElse(2) { "" }, f.getOrElse(1) { "" }.split(';').filter { '=' in it }.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }, ArrayDeque())
                "take" -> { val fl = f.getOrElse(4) { "" }.split(' ').filter { it.isNotEmpty() }; if (only.isEmpty() || w[1] in only) runs.last().takes += Take(w[1], f[1], f[2], f[3].toFloat(), fl.filter { !it.startsWith("see=") }.toSet(), fl.firstOrNull { it.startsWith("see=") }?.drop(4)?.split(',') ?: emptyList()) }
                // cine name place shot | from | to | secs
                "cine" -> { val q = l.split('|')[0].trim().split(Regex("\\s+")); if (only.isEmpty() || q[1] in only) runs += Run("cine", "${q[2]} ${q[3]} ${f[1]} ${f[2]} ${f[3]}", emptyMap(), ArrayDeque(listOf(Take(q[1], "now", "never", f[3].toFloat(), f.getOrElse(4) { "" }.split(' ').toSet().let { if ("ink" in it) it else it + "clean" }, emptyList())))) }
            } }
        runs.removeAll { it.takes.isEmpty() }
    }
    val left get() = runs.sumOf { it.takes.size } + (run?.takes?.size ?: 0)
    private fun hit(q: String): Boolean = q.split(" or ").any { val k = it.substringBefore(':').trim(); val v = it.substringAfter(':', "").trim(); when (k) {
        "now" -> true; "line" -> game.line?.text?.startsWith(v) == true; "after" -> v in said && game.line?.text?.startsWith(v) != true
        "act" -> game.act?.let { a -> a.spec.id == v.substringBefore('+') && a.t >= (v.substringAfter('+', "0").toFloat()) } == true
        "done" -> v in acts && game.act?.spec?.id != v; "choose" -> game.choice?.id == v; "chose" -> v in chosen && game.choice?.id != v
        "scene" -> game.scene.name == v; "chapter" -> game.chapter?.id == v; "menu" -> game.menu?.title == v; "case" -> game.caseNow()?.id == v; "credits" -> game.creditsNow() >= v.ifEmpty { "0" }.toFloat(); else -> false } }
    private fun begin(r: Run) {
        run = r; t = 0f; said.clear(); acts.clear(); chosen.clear(); was = null; path.clear(); pilot.see.clear(); seen = 0
        when (r.how) { "main" -> Unit; "begin" -> game.begin(r.arg); "jump" -> game.jump(r.arg.substringBefore('/'), r.arg.substringAfter('/')); "menu" -> { game.home(); path += r.arg.split('>') }
            "cine" -> { val f = r.arg.split(' '); r.takes.first().flags.filter { it.startsWith("set=") }.forEach { game.rec.flags[it.drop(4)] = 1 }; game.cine(f[0], f[1], f[2].toFloat(), f[3].toFloat(), f[4].toFloat()) } }
    }
    /** Advances the game one frame. False when every take is in the can. */
    fun step(dt: Float): Boolean {
        val r = run ?: runs.removeFirstOrNull()?.also { begin(it) } ?: return false
        t += dt; pilot.gentle = rolling != null || r.takes.firstOrNull()?.start == "now"; drive(r, dt); clean = rolling?.flags?.contains("clean") == true; game.frame(dt, pilot.i)
        game.line?.let { if (it !== was) { said += PREFIX.map { n -> it.text.take(n) }; said += it.text } }; was = game.line; game.act?.let { acts += it.spec.id }; game.choice?.let { if (it.id != lastChoice) chosen += it.id; lastChoice = it.id }
        rolling?.let { now -> rolled += dt; if (tail < 0f && hit(now.end)) tail = .7f else if (tail >= 0f) { tail -= dt; if (tail <= 0f) rolled = now.max }; if (rolled >= now.max) { val secs = shot; rolling = null; pilot.see.clear(); cut(now, secs) } else shot += dt }
        if (rolling == null) { val n = r.takes.firstOrNull { hit(it.start) }; if (n != null) { while (r.takes.first() !== n) missed += r.takes.removeFirst().name; r.takes.removeFirst(); rolling = n; rolled = 0f; pilot.fresh(); shot = dt; tail = -1f; pilot.see.clear(); pilot.see += n.see; action(n) } }
        if (rolling == null && (r.takes.isEmpty() || t > 9000f || (game.chapter == null && game.menu != null && r.how in setOf("begin", "main") && t > 5f && ended))) { r.takes.forEach { missed += it.name }; run = null; ended = false }
        if (game.chapter?.kind == "ending" || game.chapter?.kind == "side") ended = ended || t > 5f
        return true
    }
    private var ended = false
    private fun drive(r: Run, dt: Float) {
        val a = game.act; val m = game.menu; val c = game.choice; val k = game.caseNow()
        if (m != null && m.items.isNotEmpty()) { val want = path.firstOrNull(); var to = m.items.indexOfFirst { if (want != null) it.label == want else it.label == "BEGIN" || it.label == "NEW JOURNEY" }; if (to < 0) to = m.items.indexOfFirst { it.label == "Stay on course" || it.label == "Start a new journey" }.coerceAtLeast(0)
            if (r.how == "menu" && want == null) { pilot.idle(dt); return }; if (want == "*") { if (pilot.pick(m.at, m.items.size - 1, dt, false)) { pilot.i.tap = false; path.removeFirst() }; return }
            if (pilot.pick(m.at, to, dt, false) && want != null) path.removeFirst() }
        else if (a != null) { if (rolling == null && a is Inspect && a.target == null && pilot.see.isEmpty() && acts.add("see." + a.spec.id)) pilot.see += a.m.keys.filter { game.codex.parts[it]?.thread != null && it !in game.rec.seen }; pilot.play(a, game.stageNow(), dt) }
        else if (c != null) { val w = r.want[c.id] ?: ""; if (w == "silent") pilot.silence(dt, 5f) else pilot.pick(game.pickNow(), game.optionsNow().indexOfFirst { it.label.startsWith(w) }.coerceAtLeast(0), dt, true) }
        else if (k != null) pilot.pick(game.caseAtNow(), k.right, dt, false)
        else pilot.idle(dt)
    }
    private companion object { val PREFIX = 4..90 }
}
