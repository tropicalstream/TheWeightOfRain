package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sign

/** The whole game, start to finish, through the same loop the glasses run. */
class PlayTest {
    private fun game(s: Store, d: Deck = Quiet()) = Game(::text, ::model, d, s)
    /** [want] picks an answer from the open options. Returns when the credits have rolled. */
    private fun play(g: Game, limit: Float = 9000f, stop: (Game) -> Boolean = { false }, log: MutableList<String> = ArrayList(), want: (Choose) -> String): String {
        val b = Bot(); var t = 0f; var ended = ""; var ch = ""; var lastSolve = 0; val dt = 1f / 30; var held = 0
        while (t < limit) {
            t += dt; val a = g.act; val m = g.menu; val c = g.choice; if (g.chapter?.id != null && g.chapter!!.id != ch) { ch = g.chapter!!.id; log += ch }; if (g.chapter?.kind == "ending") ended = g.chapter!!.id
            if (ended.isNotEmpty() && g.chapter == null) return ended; if (stop(g)) return "stopped"
            if (m != null) { b.idle(dt); val goal = m.items.indexOfFirst { it.label == "BEGIN" || it.label == "CONTINUE" }.let { if (it >= 0) it else m.items.indexOfFirst { q -> q.label == "Stay on course" }.coerceAtLeast(0) }; if (held++ % 6 == 0) { if (m.at != goal) b.i.stepX = (goal - m.at).sign else b.i.tap = true } }
            else if (a != null) b.play(a, stageOf(g), dt)
            else if (c != null) { b.idle(dt); val w = want(c); val n = g.optionsNow().indexOfFirst { it.label.startsWith(w) }.coerceAtLeast(0); if (held++ % 5 == 0) { if (g.pickNow() != n) b.i.stepX = (n - g.pickNow()).sign else b.i.nod = true } }
            else if (g.caseNow() != null) { b.idle(dt); if (held++ % 5 == 0) { val r = g.caseNow()!!.right; if (g.caseAtNow() != r) b.i.stepX = (r - g.caseAtNow()).sign else { b.i.tap = true; lastSolve++ } } } else b.idle(dt)
            g.frame(dt, b.i); assertTrue(g.out.cam.eye.x.isFinite() && g.out.fade.isFinite()); for (q in g.out.ink.texts) { assertTrue("'${q.s}' ${q.size}", q.size >= 16f); assertTrue("'${q.s}' at ${q.x},${q.y}", q.x in 0f..640f && q.y in 16f..470f) }
        }
        fail("still going after $limit s: chapter ${g.chapter?.id} scene ${g.scene.name} act ${g.act?.spec?.id} choice ${g.choice?.id} line ${g.line?.text} log $log"); return ""
    }
    private fun stageOf(g: Game) = g.stageNow()
    @Test fun aKindAmbassadorBringsRainToMars() { val log = ArrayList<String>(); val best = mapOf("theory" to "We do not", "varga" to "You must", "keeper" to "You kept", "listener" to "What do", "choir" to "Among", "harbor" to "A small", "chart" to "I am who", "copy" to "You carried", "one" to "One maker", "who" to "Someone here", "sorrow" to "You did", "where" to "Mars"); assertEquals("ending.rain", play(game(Shelf()), log = log) { best[it.id] ?: "" }); println(log) }
    @Test fun aHarshAmbassadorStillReachesAnEnd() { val w = mapOf("theory" to "It is a weapon", "varga" to "You had", "keeper" to "Your list", "listener" to "We can break", "choir" to "Can you", "harbor" to "Eleven", "chart" to "Then nobody", "copy" to "You are not", "one" to "Leave", "who" to "We are more", "sorrow" to "Then you"); val e = play(game(Shelf())) { w[it.id] ?: "" }; assertTrue(e, e == "ending.exodus" || e == "ending.catch"); println(e) }
    @Test fun leavingAndComingBackKeepsYourPlace() {
        val s = Shelf(); play(game(s), stop = { it.chapter?.id == "tally" && it.choice?.id == "keeper" }) { "" }; val before = game(s); assertNull(before.chapter); play(before, 60f, stop = { it.chapter != null && it.scene.name == "proxima" && it.line != null }) { "" }
        assertEquals("tally", before.chapter!!.id); assertTrue(before.rec.flags.toString(), before.rec["act.flare"] > 0 && before.rec["act.preflight"] > 0)
    }
    @Test fun everySideJourneyEnds() { val ids = Script(text("story.txt")).sides.map { it.id }; for (id in ids) { val g = game(Shelf()); g.begin(id); play(g, 900f, stop = { it.chapter == null && it.menu != null }) { "" }; assertTrue(id, id in g.rec.done) } }
    @Test fun tappingTheLeftTempleBringsHelp() { val g = game(Shelf()); play(g, stop = { it.act?.spec?.id == "ignition" && it.line == null }) { "" }; val i = Intent(); repeat(30) { g.frame(.03f, i) }; assertNull(g.line); i.ask = true; g.frame(.03f, i); i.ask = false; var heard = g.line; repeat(60) { g.frame(.03f, i); heard = heard ?: g.line }; assertEquals(g.act!!.spec.help[0], heard)
        i.ask = true; g.frame(.03f, i); i.ask = false; repeat(3) { g.frame(.03f, i) }; g.home(); assertFalse(g.stageNow().telling); g.begin("yard"); var n = 0; while (g.line == null && n++ < 900) g.frame(.03f, i); assertNotNull(g.line); assertFalse("a conversation is shown as help", g.stageNow().telling) }
    @Test fun aTestJumpNeverTouchesTheSave() { val s = Shelf(); play(game(s), stop = { it.chapter?.id == "yard" && it.act != null }) { "" }; val was = HashMap(s.m); val g = game(s); g.jump("halite", "ignition"); val b = Bot(); repeat(3000) { g.act?.let { a -> b.play(a, g.stageNow(), .03f) } ?: b.idle(.03f); g.frame(.03f, b.i) }; assertEquals(was, s.m) }
    /** A triple tap opens the menu anywhere, and everything in it does what it says. */
    @Test fun aTripleTapOpensTheMenu() { val s = Shelf(); val g = game(s); var left = 0; g.quit = { left++ }; val i = Intent(); fun three() { i.centre = true; g.frame(.03f, i); i.centre = false }; fun press(l: String) { val m = g.menu!!; m.at = m.items.indexOfFirst { it.label == l }; assertTrue("$l is not in ${m.items.map { it.label }}", m.at >= 0); i.tap = true; g.frame(.03f, i); i.tap = false }
        play(g, stop = { it.chapter?.id == "umbra" && it.act?.spec?.id == "heartbeat" }) { "" }; val was = HashMap(g.rec.flags); three(); assertEquals("PAUSED", g.menu!!.title); val names = g.menu!!.items.map { it.label }; assertTrue("$names", names.containsAll(listOf("Carry on", "Replay this task", "Replay this chapter", "Save", "Settings", "Quit the game"))); three(); assertNull(g.menu)
        val first = g.act; repeat(200) { i.slide = .02f; g.frame(.03f, i) }; i.slide = 0f; three(); press("Replay this task"); var n = 0; while ((g.act == null || g.act === first) && n++ < 300) g.frame(.03f, i); assertEquals("heartbeat", g.act!!.spec.id); assertNotSame(first, g.act); assertTrue(g.act!!.t < 1f); assertEquals(was, HashMap(g.rec.flags))
        three(); press("Settings"); assertEquals("SETTINGS", g.menu!!.title); press("Subtitles"); assertEquals("SETTINGS", g.menu!!.title); i.back = true; g.frame(.03f, i); i.back = false; assertEquals("PAUSED", g.menu!!.title); press("Save"); assertNull(g.menu); assertEquals("umbra", s.get("chapter"))
        three(); press("Replay this chapter"); press("Replay"); assertEquals("umbra", g.chapter!!.id); assertNull(g.act); assertFalse("act.debris" in g.rec.flags); assertTrue("act.ignition" in g.rec.flags)
        play(g, stop = { it.choice != null }) { "" }; three(); assertEquals("PAUSED", g.menu!!.title); assertFalse(g.menu!!.items.any { it.label == "Replay this task" }); press("Quit the game"); assertEquals(1, left); assertNull(g.chapter); assertEquals("umbra", s.get("chapter")) }
    @Test fun anOutingKeepsTheJourneyYouLeft() { val s = Shelf(); val g = game(s); play(g, stop = { it.chapter?.id == "yard" && it.act != null }) { "" }; val was = listOf("chapter", "journal", "base", "course").map { s.get(it) }
        g.home(); val i = Intent(); fun press(l: String) { val m = g.menu!!; m.at = m.items.indexOfFirst { it.label == l }; i.tap = true; g.frame(.03f, i); i.tap = false }; press("SIDE JOURNEYS"); press(g.script.sides.first { it.id == "barge" }.title); val seen = LinkedHashSet<String>(); play(g, 900f, stop = { it.chapter?.let { c -> seen += c.id }; it.chapter == null && it.menu != null }) { "" }
        assertEquals(setOf("barge", "voyage.barge"), seen); assertEquals(was, listOf("chapter", "journal", "base", "course").map { s.get(it) }) }
    @Test fun theMuseumOpensWhatYouHaveSeen() { val s = Shelf(); val r = Record(); model("yard")!!.keys.forEach { r.seen += it }; s.put("record", r.save()); val g = game(s); val i = Intent(); fun press(l: String) { val m = g.menu!!; m.at = m.items.indexOfFirst { it.label == l }; i.tap = true; g.frame(.03f, i); i.tap = false }; press("THE MUSEUM"); press("Ceres Yard"); repeat(200) { g.frame(.03f, i) }; assertEquals("yard", g.scene.name); assertTrue(g.act is Inspect); i.back = true; g.frame(.03f, i); i.back = false; assertNotNull(g.menu) }
}
