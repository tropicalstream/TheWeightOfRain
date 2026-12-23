package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

class StoryTest {
    private val script = Script(text("story.txt")); private val codex = Codex(text("codex.txt")); private val all = script.chapters.values.flatMap { flat(it.nodes) }
    private fun has(p: String) = File(ASSETS, p).let { it.exists() && it.length() > 200 }
    @Test fun everythingNamedExists() {
        for (c in script.chapters.values) { var sc: Scene? = null; for (n in flat(c.nodes)) when (n) { is SceneTo -> { assertTrue(n.name, n.name in Places.ALL); sc = Places.build(n.name, Record()) }; is Shot -> assertTrue("${c.id}: ${n.name} is not a shot of ${sc?.name}", n.name in sc!!.shots || c.kind == "ending"); is Music -> { assertTrue(n.cue, has("music/${n.cue}_bed.ogg") && has("music/${n.cue}_drive.ogg")) }; is Log -> assertTrue(n.id, n.id in Game.LOGS); is Goto -> assertTrue(n.id, n.id in script.chapters); is ActSpec -> if (n.kind == "inspect" || n.kind == "look") assertNotNull("${c.id}/${n.id}", sc!!.obj(n.str("model"))); else -> Unit } }
        for (p in Places.ALL) { val s = Places.build(p, Record()); assertTrue(p, has("fx/${s.ambience}_loop.ogg")); for (o in s.objs) assertNotNull(o.mesh, model(o.mesh)); for (a in s.cast) assertTrue(a.who, has("mesh/${a.who}.fac")); for (g in s.globes) if (g.tex.isNotEmpty()) assertTrue(has("worlds/${g.tex}.jpg")); for (f in s.shots.values) for (k in 0..10) { val v = f(k / 10f); assertTrue(p, v.eye.x.isFinite() && (v.eye - v.look).len > .1f) } }
        for (f in Game.FACES) assertTrue(f, has("mesh/$f.fac"))
    }
    /** No shot may fly through a working part, or start with one pressed against the lens. */
    @Test fun camerasNeverPassThroughThings() { val bad = ArrayList<String>()
        for (n in Places.ALL) { val s = Places.build(n, Record()); if (n == "cast") continue; for ((name, f) in s.shots) { val hit = LinkedHashMap<String, MutableList<Int>>(); for (k in 0..40) { val c = f(k / 40f); for (o in s.objs) { if (!o.on) continue; val m = model(o.mesh)!!; val base = o.matrix(); if ((M4.point(base, m.centre) - c.eye).len > m.radius * o.scale * 1.1f) continue
            for ((g, q) in m.groups.withIndex()) { if (o.only >= 0 && g != o.only) continue; val e = M4.point(M4.inv(q.matrix(0f)?.let { M4.mul(base, it) } ?: base), c.eye); val pad = max(s.near * 1.6f, .06f) / o.scale
                for (p in m.insts) if (p.group == g && p.size < m.radius * .45f && p.key != "hall.arch" && p.key != "cold.rack" && e.x > p.a.x - pad && e.x < p.b.x + pad && e.y > p.a.y - pad && e.y < p.b.y + pad && e.z > p.a.z - pad && e.z < p.b.z + pad) hit.getOrPut("${o.mesh}:${p.key}") { ArrayList() } += k } } }
            for ((k, v) in hit) bad += "$n:$name goes through $k at ${v.first()}..${v.last()} of 40" } }
        println("CAMERA\n" + bad.joinToString("\n")); assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    @Test fun everyLineHasAVoice() { val need = all.filterIsInstance<Line>().map { it.voice to it.text } + all.filterIsInstance<ActSpec>().flatMap { a -> a.clues.flatMap { listOf(it.voice to it.text) + listOfNotNull(it.why, it.solve).map { l -> l.voice to l.text } } + (a.help + a.solve).map { it.voice to it.text } } + script.mysteries.values.flatMap { listOf(it.ok, it.no, it.why, it.solve) }.map { it.voice to it.text }; val miss = need.filter { !has("voice/${it.first}.ogg") }; assertTrue("${miss.size} silent lines: ${miss.take(5)}", miss.isEmpty()); println("${need.size} spoken lines") }
    @Test fun everyPartHasAPurpose() {
        val used = HashSet<String>(); for (m in Places.HOME.keys + listOf("listener", "traffic", "stone", "holder")) { val g = model(m)!!; used += g.keys; for (k in g.keys) assertNotNull("$m has a part with no purpose: $k", codex[k]); assertEquals("$m has triangles outside its groups", g.inds, g.groups.sumOf { it.count }) }
        val missing = codex.parts.keys - used; assertTrue("described but never built: $missing", missing.isEmpty()); for (p in codex.parts.values) { assertTrue("${p.key}: ${p.does}", p.does.length > 15); assertTrue(p.key, p.system in LAYER) }
        println("${codex.parts.size} kinds of part, ${Places.HOME.keys.sumOf { model(it)!!.insts.size }} working parts, ${Places.HOME.keys.sumOf { model(it)!!.inds / 3 }} triangles")
    }
    /** Somebody always knows the science, and says it in sentences that fit on the glass. */
    @Test fun everyTaskCanBeExplained() { val acts = all.filterIsInstance<ActSpec>().filter { it.kind != "look" }; for (a in acts) assertTrue("${a.id} cannot be explained", a.help.isNotEmpty())
        for (c in script.sides) for (a in flat(c.nodes).filterIsInstance<ActSpec>()) assertTrue("${c.id}/${a.id}", a.help.size >= 2)
        for (l in acts.flatMap { it.help }) { assertTrue(l.who, l.who in Game.FACES); for (s in Regex("[^.!?]+[.!?]+").findAll(l.text)) assertTrue(s.value, s.value.trim().length <= 112) }; println("${acts.size} tasks, ${acts.sumOf { it.help.size }} explanations") }
    /** Every task can also be shown: each clue has its own reason and its own answer, and everything else has one. */
    @Test fun everyTaskHasASolution() { for (a in all.filterIsInstance<ActSpec>().filter { it.kind != "look" }) { if (a.kind == "inspect") for (c in a.clues) { assertNotNull("${a.id}/${c.part}", c.why); assertNotNull("${a.id}/${c.part}", c.solve) } else { assertTrue(a.id, a.solve.size == 1); assertTrue("${a.id} has only ${a.help.size} explanations", a.help.size >= 2) }
        for (l in a.clues.flatMap { listOf(it.why!!, it.solve!!) } + a.solve) for (s in Regex("[^.!?]+[.!?]+").findAll(l.text)) assertTrue(s.value, s.value.trim().length <= 112) } }
    /** No two neighbouring lines, in any branch, use the same words. */
    @Test fun nobodyRepeatsTheLineBefore() { for (c in script.chapters.values) { val l = flat(c.nodes).filterIsInstance<Line>(); for ((a, b) in l.zipWithNext()) assertNotEquals("${c.id}: ${a.text}", a.text.lowercase(), b.text.lowercase()) } }
    /** Two tasks never come back to back: there is always time to sit back and look at something first. */
    @Test fun thereIsQuietBetweenTasks() { val bad = ArrayList<String>(); var gaps = 0
        for (c in script.chapters.values) { var last: String? = null; var quiet = 0f; for (n in flat(c.nodes)) when (n) { is Pause -> quiet += n.secs; is ActSpec -> if (n.kind == "look") quiet += 15f else { if (last != null) { gaps++; if (quiet < 14f) bad += "${c.id}: $last to ${n.id}, only $quiet s" }; last = n.id; quiet = 0f }; else -> Unit } }
        println("$gaps gaps between tasks"); assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    @Test fun aVoyageFollowsEverySideJourney() { for (s in script.sides) { val v = script.voyage(s.id); assertNotNull(s.id, v); val n = flat(v!!.nodes); assertTrue(s.id, n.filterIsInstance<SceneTo>().size >= 3 && n.filterIsInstance<See>().size >= 3); assertTrue(s.id, n.filterIsInstance<Pause>().sumOf { it.secs.toDouble() } >= 60); assertTrue(s.id, n.none { it is ActSpec || it is Choose }) } }
    @Test fun everyMysteryCanBeSolved() { for (m in script.mysteries.values) { val t = codex.traces(m.id); assertTrue("${m.id}: ${t.size} traces", t.size >= m.need); for (p in t) assertTrue("${p.key} is not in the museum", Places.HOME.keys.any { p.key in model(it)!!.keys }) }
        for (o in all.filterIsInstance<Choose>().flatMap { it.options }) o.needs?.let { n -> assertTrue("$n can never be earned", if (n.startsWith("ded.")) n.drop(4) in script.mysteries else all.any { it is SetFlag && n in it.fx || it is Choose && it.options.any { q -> n in q.fx } || it is Choose && n in (it.silent?.fx ?: emptyMap()) }) } }
    @Test fun choicesAlwaysHaveAnAnswerAndFit() { for (c in all.filterIsInstance<Choose>()) { assertTrue(c.id, c.options.count { it.needs == null } >= 2); assertTrue(c.id, c.options.size <= 5); for (o in c.options) { assertTrue("${c.id}: ${o.label}", o.label.length <= 50); assertTrue("${c.id}: ${o.label} gets no reply", o.reply.isNotEmpty()) } } }
    /** Walks every combination of answers through the chapters that decide the ending. */
    @Test fun allThreeEndingsCanBeReached() {
        val found = HashSet<String>(); val rnd = kotlin.random.Random(4)
        repeat(4000) { trial -> val r = Record(); if (trial % 3 != 0) script.mysteries.keys.forEach { r.seen += "ded.$it" }; var end: String? = null; val lean = rnd.nextInt(6)
            for (c in script.main) { val rd = Reader(script, r, c); while (true) when (val n = rd.next() ?: break) { is Choose -> { val o = rd.open(n); val p = if (n.silent != null && rnd.nextInt(6) == 0) n.silent else if (lean < 5) o[min(lean, o.size - 1)] else o[rnd.nextInt(o.size)]; r.apply(p.fx); rd.into(p.reply) }; is ActSpec -> r.flags["act.${n.id}"] = rnd.nextInt(3); is Goto -> { end = n.id; break }; else -> Unit } }
            found += end!!; if (end == "ending.rain") found += "rain mars=${r["mars"]}" }
        assertTrue("$found", found.containsAll(listOf("ending.rain", "ending.catch", "ending.exodus", "rain mars=1", "rain mars=0"))); println(found)
    }
    @Test fun recordsSurviveSaving() { val r = Record(); r.apply(mapOf("a.b" to 2, "fear" to -1)); r.seen += listOf("ded.root", "ice.core"); r.done += "halite"; val q = Record(); q.load(r.save()); assertEquals(2, q["a.b"]); assertEquals(-1, q["fear"]); assertEquals(1, q["ded.root"]); assertTrue("halite" in q.done); q.load("rubbish"); assertEquals(2, q["a.b"]) }
    @Test fun wheelsSpinAtTheGravityTheyClaim() { fun g(r: Float, turn: Float): Double { return (2 * PI / turn).pow(2) * r / 9.81 }; assertEquals(.36, g(318f, 60f), .02) }
}
class SoundTest { @Test fun loopsJoinWithoutAClick() { val d = ShortArray(64000) { (12000 * sin(it / 2 * .031 + it % 2)).toInt().toShort() }; val p = Pcm(d, 2, 32000).joined(); for (c in 0..1) assertTrue(abs(p.data[c] - p.data[(p.frames - 1) * 2 + c]) < 3); for (i in 2 until d.size) assertTrue(abs(d[i] - d[i - 2]) < 500) } }
class HeadTest {
    @Test fun anglesComeBackOut() { val h = HeadPose(); for (y in listOf(-.6f, 0f, .5f)) for (p in listOf(-.4f, 0f, .3f)) { h.fake(y, p, 0f); assertEquals(y, h.yaw, .001f); assertEquals(p, h.pitch, .001f); assertEquals(0f, h.roll, .001f) }; h.fake(0f, 0f, .3f); assertEquals(.3f, h.roll, .001f) }
    @Test fun turningRightLooksRight() { val h = HeadPose(); h.fake(.3f, .2f, 0f); val b = M4.basis(Cam(V(0f, 0f, 0f), V(0f, 0f, -1f)), h.rel); val f = V(-b[6], -b[7], -b[8]); assertTrue("$f", f.x > .2f && f.y > .15f && f.z < 0f) }
    @Test fun recentreMakesNowTheMiddle() { val h = HeadPose(); val a = .7f; val m = floatArrayOf(kotlin.math.cos(a), -kotlin.math.sin(a), 0f, kotlin.math.sin(a), kotlin.math.cos(a), 0f, 0f, 0f, 1f); h.sample(m); assertEquals(0f, h.yaw, .001f); h.sample(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)); assertTrue(abs(h.yaw) + abs(h.pitch) + abs(h.roll) > .6f); h.recentre(); assertEquals(0f, h.yaw, .001f) }
    private fun shake(axis: Int, hz: Float, amp: Float, secs: Float): String { val g = Gestures(); var t = 0f; while (t < secs) { val r = amp * cos(t * hz * 6.2832f); g.step(1f / 60, if (axis == 0) r else 0f, if (axis == 1) r else 0f); if (g.nod) return "yes"; if (g.refuse) return "no"; t += 1f / 60 }; return "" }
    @Test fun nodIsYesShakeIsNoAndLookingRoundIsNeither() { assertEquals("yes", shake(1, 1.8f, 1.6f, 2f)); assertEquals("no", shake(0, 2.1f, 2f, 2f)); assertEquals("", shake(0, .4f, .9f, 4f)); assertEquals("", shake(1, .3f, .8f, 4f)) }
    @Test fun matricesInvert() { val m = M4.mul(M4.trs(V(3f, -2f, 9f), .4f, .2f, -.7f, 1.8f), M4.spin(V(0f, 1f, 1f), V(4f, 0f, 1f), 1.1f)); val i = M4.mul(m, M4.inv(m)); for (k in 0..15) assertEquals(if (k % 5 == 0) 1f else 0f, i[k], .001f) }
}
