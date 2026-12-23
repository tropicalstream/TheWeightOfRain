package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.max

/** Every interaction in the script, played with a head, one finger and a tap. No vertical slides, no long press. */
class ActsTest {
    private val script = Script(text("story.txt")); private val codex = Codex(text("codex.txt"))
    private data class Case(val where: String, val scene: String, val shot: String?, val spec: ActSpec)
    private fun cases(): List<Case> = script.chapters.values.flatMap { c -> var sc = "bridge"; var sh: String? = null; flat(c.nodes).mapNotNull { n -> when (n) { is SceneTo -> { sc = n.name; sh = null; null }; is Shot -> { sh = n.name; null }; is ActSpec -> Case(c.id, sc, sh, n); else -> null } } }
    private fun stage(k: Case): Stage { val r = Record(); if (k.spec.id == "catch") listOf("keep", "choir", "way", "league").forEach { r.flags["ally.$it"] = 1 }; val s = Places.build(k.scene, r); val st = Stage(s, r, codex, object : Sfx {}, ::model); st.cam = (s.shots[k.shot] ?: s.shots.values.first())(1f); return st }
    private fun run(k: Case, limit: Float, play: (Bot, Act, Stage, Float) -> Unit): Pair<Act, Float> { val st = stage(k); val a = Act.of(k.spec, st); val b = Bot(); var t = 0f; val ink = Ink(); val dt = 1f / 60
        while (!a.done && t < limit) { play(b, a, st, dt); st.head = b.i.basis; st.scene.time += dt; for (o in st.scene.objs) o.yaw += o.turn * dt; a.step(dt, b.i); if ((t * 60).toInt() % 30 == 0) { ink.clear(); a.draw(ink); for (q in ink.texts) assertTrue("${k.spec.id}: '${q.s}' is ${q.size} px", q.size >= 16f); assertTrue("${k.spec.id} camera", st.cam.eye.x.isFinite() && st.cam.look.x.isFinite()) }; t += dt }
        return a to t }
    private fun skilled(vararg kinds: String) { val bad = ArrayList<String>(); for (k in cases().filter { it.spec.kind in kinds }) { val (a, t) = run(k, 400f) { b, x, s, dt -> b.play(x, s, dt) }; val extra = when (a) { is Helm -> "strikes ${a.hits} gates ${a.passed}/${a.gates.size}"; is Dock -> "tries ${a.tries}"; is Defend -> "saved ${a.saved}/${a.count}"; is Inspect -> "clue ${a.clue} wants ${a.target?.part} sees ${a.cur?.key} peel ${a.peel}"; else -> "" }; println("%-10s %-8s %-10s result %d in %.0f s  %s".format(k.where, k.spec.kind, k.spec.id, a.result, t, extra)); if (!a.done || a.result < (if (a is Inspect) 1 else 2)) bad += "${k.where}/${k.spec.id} done=${a.done} result=${a.result} $extra" }; assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    /** Whatever you are asked to examine must really be in front of you, however you arrived. */
    @Test fun theThingYouInspectIsThere() { for (k in cases().filter { it.spec.kind == "inspect" }) for (sh in listOf(k.shot, null)) { val st = stage(k.copy(shot = sh)); val a = Act.of(k.spec, st) as Inspect; val i = Intent(); repeat(240) { a.step(1f / 60, i) }; assertTrue("${k.spec.id} is hidden", a.obj.on); val d = M4.point(a.obj.matrix(), a.m.centre) - st.cam.eye; val f = (st.cam.look - st.cam.eye).unit(); assertTrue("${k.spec.id} is out of view", a.room || (d.x * f.x + d.y * f.y + d.z * f.z) / d.len > .97f && d.len < a.m.radius * a.obj.scale * 5f) } }
    @Test fun looking() = skilled("inspect", "look")
    @Test fun flying() = skilled("helm", "dock", "plot")
    @Test fun handling() = skilled("route", "tune", "steady", "chorus", "defend")
    /** Counts what the crew explain, giving each line eight seconds to be spoken. */
    private var slips = 0
    private fun told(k: Case, limit: Float, play: (Bot, Act, Stage, Float) -> Unit): List<Float> { val st = stage(k); val a = Act.of(k.spec, st); val b = Bot(); var t = 0f; var voice = 0f; val at = ArrayList<Float>(); val dt = 1f / 60
        while (!a.done && t < limit) { play(b, a, st, dt); st.head = b.i.basis; st.scene.time += dt; a.step(dt, b.i); slips = a.slips; voice -= dt; st.talking = voice > 0f; a.stuck(dt)?.let { at += t; voice = 8f }; t += dt }; return at }
    @Test fun helpComesToThoseWhoNeedIt() { val bad = ArrayList<String>()
        for (k in cases().filter { it.spec.kind != "look" }) { val lost = told(k, 150f) { b, _, _, dt -> b.idle(dt) }; val able = told(k, 150f) { b, x, s, dt -> b.play(x, s, dt) }; println("%-9s %-8s %-10s lost: %s  able: %s".format(k.where, k.spec.kind, k.spec.id, lost.map { it.toInt() }, able.map { it.toInt() }))
            if (lost.isEmpty() || lost[0] > 40f) bad += "${k.spec.id}: nobody helps ($lost)"; if (able.size > max(1, slips)) bad += "${k.spec.id}: a good player is lectured ($able) after $slips slips" }
        assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    /** Each request brings the next thing you have not heard, and everything comes round again only once you have heard it all. */
    @Test fun askingAgainGoesOnFromWhereYouWere() { val k = cases().first { it.spec.id == "twins" }; val st = stage(k); val a = Act.of(k.spec, st); val i = Intent(); val heard = ArrayList<Line>(); repeat(70) { a.step(1f / 60, i); a.stuck(1f / 60) }; repeat(k.spec.help.size + 1) { a.explain(); repeat(20) { a.step(1f / 60, i); a.stuck(1f / 60)?.let { heard += it } } }; assertEquals(k.spec.help + k.spec.help[0], heard) }
    /** Arrows start faint and grow with every failed attempt, and each failure brings science nobody has heard yet. */
    @Test fun failingMakesTheArrowsPlainer() { val k = cases().first { it.spec.id == "ignition" }; val st = stage(k); val a = Act.of(k.spec, st); val i = Intent(); val seen = ArrayList<Float>(); val told = ArrayList<Line>(); val glow = ArrayList<Float>(); fun wait(n: Int) { repeat(n) { a.trying(1f / 60); a.step(1f / 60, i); a.stuck(1f / 60)?.let { told += it } } }; wait(70)
        for (n in 0..3) { val ink = Ink(); a.draw(ink); var g = 0f; for (q in 0 until ink.nh) if (ink.hud[q * 7 + 3] > 1.8f * ink.hud[q * 7 + 5] && ink.hud[q * 7 + 3] > ink.hud[q * 7 + 4]) g += ink.hud[q * 7 + 6]; glow += g; seen += a.nudge; i.stepX = -1; repeat(3) { a.step(1f / 60, i) }; i.stepX = 1; repeat(if (n < 2) 5 else 1) { a.step(1f / 60, i) }; i.stepX = 0; wait(330); if (n == 1) { assertTrue(a.ready); assertEquals("arrows before anyone asked", 0f, a.nudge, 0f); a.point() } }
        assertEquals(listOf(0f, 0f), seen.take(2)); assertEquals(listOf(0f, 0f), glow.take(2)); assertEquals(1f, seen[2], 0f); assertTrue("$seen", seen[3] > seen[2] && glow[3] > glow[2]); assertTrue("$told", told.size >= 3 && told.toSet().size == told.size); println("arrows $seen, amber light $glow, told ${told.size}") }
    /** Wherever the ship inspection ended, both clues in the mine can be found from where you then stand. */
    @Test fun bothCluesInTheMineCanBeFound() { val k = cases().first { it.spec.id == "minewalk" }; for (from in 0..5) { val st = stage(k); st.cam = Cam(V(kotlin.math.sin(from * 1f) * 90f, 8f, kotlin.math.cos(from * 1f) * 90f), V(0f, 14f, 0f), 34f); val a = Act.of(k.spec, st) as Inspect; val b = Bot(); b.see += listOf("mine.desk", "mine.crate"); var t = 0f; val dt = 1f / 60; while (b.see.isNotEmpty() && t < 200f) { b.play(a, st, dt); st.head = b.i.basis; a.step(dt, b.i); t += dt }
        println("from $from: ${t.toInt()} s"); assertTrue("${b.see}", "mine.desk" in st.rec.seen && "mine.crate" in st.rec.seen) } }
    @Test fun nobodyGetsStuck() { for (k in cases().filter { it.spec.kind != "inspect" }) { val (a, t) = run(k, 700f) { b, _, _, dt -> b.idle(dt) }; assertTrue("${k.where}/${k.spec.id} never ends for someone who does nothing", a.done); println("idle ${k.spec.id} ${a.result} after %.0f s".format(t)) } }
}
