package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/** Every people moves, and moves the way it says it believes. */
class LivesTest {
    private val dt = .05f
    private fun run(s: Scene, view: String, secs: Float, each: (Float) -> Unit = {}) { s.look(view); var t = 0f; while (t < secs) { for (o in s.objs) { o.pos = o.pos + o.drift * dt; o.yaw += o.turn * dt }; s.time += dt; s.step(dt); each(t); t += dt } }
    private fun hurt() = Record(); private fun well() = Record().apply { flags["act.suture"] = 2 }

    /** No place where somebody lives may stand still, in any of its views. */
    @Test fun nobodyIsAStatue() {
        val places = mapOf("orion" to 1f, "wayport" to 1f, "listener" to 0f, "pulsar" to 1f, "hole" to 0f, "proxima" to 1f, "twins" to 1f, "house" to 1f, "liner" to 1f, "barge" to 1f, "tidelands" to 0f, "carina" to 0f, "v.pod" to 1f, "v.sails" to 1f, "v.dwarf" to 0f)
        for ((p, need) in places) { val s = Places.build(p, Record()); for (v in s.shots.keys) { s.look(v); s.step(dt); val a = s.objs.map { it.pos }; val la = s.objs.map { it.limbs.mapValues { q -> q.value.copyOf() } }; run(s, v, 12f); val ink = Ink(); s.light(ink)
            val far = (listOf(0f) + s.objs.indices.map { if (s.objs[it].on) (s.objs[it].pos - a.getOrElse(it) { s.objs[it].pos }).len else 0f }).maxOf { it }; val limb = s.objs.indices.any { n -> s.objs[n].limbs.any { (k, m) -> la.getOrNull(n)?.get(k)?.let { b -> (12..14).any { abs(m[it] - b[it]) > .01f } || (0..10).any { abs(m[it] - b[it]) > .02f } } ?: true } }; val bends = s.objs.any { it.on && it.flex > 0f && (0..6).any { k -> it.gait(k) > 0f } }
            assertTrue("$p:$v stands still (moved $far, ${ink.nw} lines)", if (need > 0f) far > .8f || limb else ink.nw > 0 || bends) } }
    }
    @Test fun theYoungStayWithTheHurtOneAndThenPlay() {
        val s = Places.build("orion", hurt()); val her = s.objs[0]; val scar = V(36f, 28f, 137f); fun young(k: Int): V { val p = V(-190f + (k - 1) * 80f, -130f - 20f * ((k - 1) % 2), 150f + (k - 1) * 60f); return M4.point(her.limbs[k]!!, p) }
        run(s, "along", 40f) { if (it > 1f) for (k in 1..5) assertTrue("a calf leaves her while she is hurt", (young(k) - scar).len < 170f) }
        val r = hurt(); val q = Places.build("orion", r); val h = q.objs[0]; var was = Array(6) { V(0f, 0f, 0f) }; var far = 0f; r.flags["act.suture"] = 0; run(q, "along", 5f); r.flags["act.suture"] = 2; val from = q.time
        run(q, "along", 90f) { t -> for (k in 1..5) { val p = V(-190f + (k - 1) * 80f, -130f - 20f * ((k - 1) % 2), 150f + (k - 1) * 60f); val w = M4.point(h.limbs[k]!!, p); if (t > .1f) assertTrue("calf $k jumps ${(w - was[k]).len} at $t", (w - was[k]).len < 22f); was[k] = w; if (t > 12f) far = max(far, (w - scar).len) } }; assertTrue("nobody plays, $far", far > 400f); assertTrue(q.time > from)
    }
    @Test fun theWarIsPolite() {
        val s = Places.build("twins", Record()); val parcel = s.objs.first { it.mesh == "plate" }; val boats = s.objs.filter { it.mesh == "traffic" && it.only == 5 }; val homes = s.objs.filter { it.mesh == "traffic" && it.only == 2 }; assertEquals(2, boats.size); val givers = HashSet<Int>(); var bows = 0
        run(s, "twins", 60f) { assertTrue("the boats meet, which they never do", (boats[0].pos - boats[1].pos).len > 2.2f); if (parcel.on && parcel.scale > 1f) { val near = boats.minOf { b -> (b.pos - parcel.pos).len }; if (near < 2f) givers += boats.indexOf(boats.minByOrNull { b -> (b.pos - parcel.pos).len }!!) }; if (homes.any { abs(it.pitch) > .14f }) bows++; assertFalse("both bow at once", homes.all { abs(it.pitch) > .02f }) }
        assertEquals("each gives and each receives", setOf(0, 1), givers); assertTrue(bows > 40)
    }
    @Test fun neitherNineIsTheOriginal() { val s = Places.build("liner", Record()); val m = s.objs[0].matrix(); val two = s.objs.filter { it.mesh == "traffic" && it.only == 5 }; assertEquals(2, two.size); val inv = M4.inv(m); run(s, "promenade", 60f) { val a = M4.point(inv, two[0].pos); val b = M4.point(inv, two[1].pos); assertEquals(-a.x, b.x, .01f); assertEquals(a.y, b.y, .01f); assertEquals(a.z, b.z, .01f); assertTrue("into the hull", hypot(a.x, a.y) > 12f || abs(a.x) > 12f) } }
    @Test fun everyoneGoesTheLongWayRoundTheBarge() { val s = Places.build("barge", Record()); val b = s.objs[0]; val by = s.objs.filter { it.mesh == "traffic" && it.scale == .62f }; assertEquals(6, by.size); run(s, "barge", 60f) { for (o in by) if (o.on) assertTrue("${(o.pos - b.pos).len} m", (o.pos - b.pos).len > 170f) }; run(s, "vigil", 24f); assertTrue("nobody comes", s.objs.any { it.on && it !== b && it.mesh == "traffic" && (it.pos - b.pos).len < 32f }) }
    @Test fun theHouseKeepsHerRounds() { val s = Places.build("house", Record()); val n = s.obj("nurse")!!; val inv = M4.inv(s.objs[0].matrix()); var was = n.pos; var path = false; var lamp = false; var box = false; run(s, "door", 70f) { val p = M4.point(inv, n.pos); assertTrue("through the wall at $p", p.z < -8.4f); assertTrue("she hurries", (n.pos - was).len < .5f || it < .1f); was = n.pos; if (p.z < -16.5f) path = true; if (p.y > 4.4f) lamp = true; if (p.x > 3f) box = true }; assertTrue(path && lamp && box) }
    @Test fun boatsGiveWayInThePort() { val s = Places.build("wayport", Record()); val boats = s.objs.filter { it.mesh == "traffic" && it.on && (it.scale == 1.05f || it.scale == .42f) }; var close = 0; var n = 0; run(s, "rise", 60f) { for (a in boats.indices) for (b in 0 until a) { n++; if ((boats[a].pos - boats[b].pos).len < 9f) close++ } }; assertTrue("$close of $n", close < n / 400) }
    /** The crew cut the Earth open before they leave it, and what they find there comes back at the end. */
    @Test fun homeRemembers() { val script = Script(text("story.txt")); val codex = Codex(text("codex.txt")); val a = flat(script.chapters.getValue("halite").nodes).filterIsInstance<ActSpec>().last(); assertEquals("survey", a.id); assertEquals(listOf("reef.step", "low.ice", "old.rain", "dry.well"), a.clues.map { it.part }); val m = model("strata")!!; for (c in a.clues) assertTrue(c.part, c.part in m.keys)
        assertTrue("no question at the end", flat(script.chapters.getValue("tend").nodes).any { it is Choose && it.id == "vow" }); for (k in listOf("old.rain", "dry.well")) assertNull("gives the rain away too soon", codex.parts.getValue(k).thread); val s = Places.build("earth", Record()); assertFalse(s.obj("strata")!!.on); s.shots.getValue("strata")(1f); assertTrue(s.obj("strata")!!.on); assertNull(Places.build("earthsafe", Record()).obj("strata")) }
}
