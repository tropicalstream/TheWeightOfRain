package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

/** What the machines are said to do, they are seen to do. */
class WorkTest {
    @Test fun theRoadOpensInFrontOfYou() {
        val s = Places.build("saturn", Record()); val heard = ArrayList<String>(); s.ear = { n, _, _ -> heard += n; assertTrue(n, File(ASSETS, "fx/$n.ogg").exists()) }
        val gate = s.obj("gate")!!; val ship = s.obj("opus")!!; s.look("rings"); assertTrue("the gate is dark when we arrive", gate.fade < .1f && gate.wake == 0f); repeat(300) { s.step(.05f) }; assertEquals(1f, gate.fade, .01f); assertEquals(1f, gate.wake, .01f); assertEquals("shut until it is sung to", 0f, gate.fold, 0f)
        s.look("ringfall"); s.step(.05f); assertEquals(0f, gate.fold, 0f); s.look("opening"); var t = 0f; var dark = 1f; var was = ship.pos; var through = false
        while (t < 30f) { s.step(.05f); t += .05f; dark = min(dark, gate.wake); if (t < 7.9f) assertEquals("open too soon at $t", 0f, gate.fold, 0f); if (t > 13f) assertTrue("shut at $t", gate.fold > .9f && gate.slit > .9f)
            assertTrue("the ship jumps at $t", (ship.pos - was).len < 9f); if (was.z > 0f && ship.pos.z <= 0f) { through = true; assertTrue("she misses the opening", hypot(ship.pos.x, ship.pos.y) < 40f) }; was = ship.pos; for (f in s.shots.getValue("opening")(t / 28f).eye.let { listOf(it.x, it.y, it.z) }) assertTrue(f.isFinite()) }
        assertTrue("its lamps never went out", dark < .05f); assertTrue("she never went in", through && !ship.on); assertTrue(heard.toString(), "rend" in heard && "boom" in heard && heard.count { it == "latch" } >= 12)
    }
    @Test fun theKeepersMendOneAnotherByHand() {
        val s = Places.build("proxima", Record()); val all = s.objs.filter { it.mesh == "keeper" && it.scale == 1f }; val plates = s.objs.filter { it.mesh == "plate" }; assertEquals(10, all.size); s.look("swarm"); val dt = .05f; val from = all.map { it.pos }; val far = FloatArray(all.size); var was = from; val helped = HashSet<Int>(); val helpers = HashSet<Int>(); var burning = 0
        for (n in 0 until 1300) { s.time += dt; s.step(dt); for ((k, o) in all.withIndex()) { val v = (o.pos - was[k]).len / dt; assertTrue("keeper $k jumps, $v m/s at ${s.time}", v < 30f || n == 0); far[k] = max(far[k], (o.pos - from[k]).len) }; was = all.map { it.pos }
            for (p in plates.filter { it.on && it.scale > .9f }) { val near = all.minByOrNull { o -> (M4.point(o.matrix(), o.hand) - p.pos).len + if (o.reach > .5f) 0f else 999f }!!; val gap = (M4.point(near.matrix(), near.hand) - p.pos).len
                if (p.glow > 1.5f) { assertTrue("a plate with nobody holding it, $gap m at ${s.time}", gap < 1.4f); val other = all.filter { it !== near }.minByOrNull { (it.pos - p.pos).len }!!; if ((other.pos - p.pos).len < 3.4f) { burning++; helpers += all.indexOf(near); helped += all.indexOf(other); assertTrue("they collide, ${(other.pos - near.pos).len} m", (other.pos - near.pos).len > 5.4f) } } } }
        assertTrue("$burning", burning > 100); assertTrue("everyone who is mended also mends: $helped, $helpers", (helped intersect helpers).size >= 8); assertTrue("some never move: ${far.toList()}", far.count { it > 8f } >= 6)
    }
}
