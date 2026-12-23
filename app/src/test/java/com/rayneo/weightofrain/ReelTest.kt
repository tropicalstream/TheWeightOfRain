package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The film at the start, without a projector: who speaks when, and every way out of it. */
class ReelTest {
    private val script = Script(text("story.txt")); private val reels = script.chapters.values.flatMap { c -> find(c.nodes).map { c to it } }
    private fun find(n: List<Node>): List<Reel> = n.flatMap { when (it) { is Reel -> listOf(it); is Branch -> find(it.yes) + find(it.no); else -> emptyList() } }
    private val reel = reels.first { it.first.id == "wish" }.second

    /** A projector that shows a picture after [slow] seconds of asking and breaks at [snap]. */
    private inner class Booth(val has: Boolean = true, val slow: Int = 5, val snap: Float = 1e9f) : Deck {
        var asked = 0; var at = 0f; var open = false; var opened = 0; var held = false; var cue = ""; val said = ArrayList<Pair<Float, String>>()
        override fun reel(name: String) = has.also { if (it) { open = true; opened++; asked = 0 } }
        override fun roll(t: Float): Int { check(open); at = t; return if (t >= snap) -1 else if (++asked > slow) 1 else 0 }
        override fun unthread() { open = false }
        override fun hold(on: Boolean) { held = on }
        override fun music(cue: String) { this.cue = cue }
        override fun say(key: String, az: Float): Float { said += at to key; return .5f }
    }
    private class Show(val d: Booth, val shelf: Shelf = Shelf()) { val g = Game(::text, ::model, d, shelf); var t = 0f
        init { g.begin("wish") }
        fun run(secs: Float, first: Intent.() -> Unit = {}) { var n = 0; while (n < secs * 30) { g.frame(1f / 30, Intent().also { if (n == 0) it.first() }); n++; t += 1f / 30 } }
        fun until(limit: Float, ok: (Game) -> Boolean) { val end = t + limit; while (!ok(g)) { assertTrue("still waiting after $limit s at ${g.line?.text}", t < end); run(1f / 30) } } }
    private fun keys(n: List<Node>) = n.filterIsInstance<Line>().map { it.voice }
    private val spoken get() = keys(reel.cues.map { it.node })

    @Test fun theFilmSaysWhatTheOldSceneSaid() { assertEquals(keys(flat(reel.old)), spoken) }
    @Test fun nobodyIsCutOff() {
        for ((_, r) in reels) { val l = r.cues.filter { it.node is Line }; assertEquals(r.cues.map { it.at }.sorted(), r.cues.map { it.at }); for ((a, b) in l.zipWithNext()) { val s = secs((a.node as Line).voice); assertTrue("${a.node.text} lasts $s", b.at - a.at > s * .9f) }
            assertTrue(l.last().at + secs((l.last().node as Line).voice) * .95f < r.secs) } }
    @Test fun theFilmIsThereAndLongEnough() { for ((_, r) in reels) { val f = File(ASSETS, "film/${r.name}.mp4"); assertTrue("$f", f.exists()); val s = film(f); assertTrue("$s s of film for ${r.secs}", s >= r.secs - .05f && s < r.secs + 1f) } }

    @Test fun everybodySpeaksOnTime() {
        val d = Booth(); val s = Show(d); s.until(20f) { d.open }; s.until(110f) { !d.open }; val lines = reel.cues.filter { it.node is Line }
        assertEquals(spoken, d.said.map { it.second }.take(lines.size)); for ((c, q) in lines.zip(d.said)) assertEquals(c.at, q.first, .11f); assertEquals("dread", d.cue); assertFalse(s.g.out.reel)
        s.until(40f) { it.act?.spec?.id == "blink" }; assertEquals(1, d.opened)
    }
    @Test fun aDoubleTapSkipsToThePlayersOwnPart() {
        val d = Booth(); val s = Show(d); s.until(20f) { d.open }; s.run(10f); assertTrue(s.g.out.reel); s.run(.1f) { back = true }; assertFalse(d.open); assertFalse(s.g.out.reel); assertNull(s.g.menu); assertEquals("dread", d.cue)
        s.until(20f) { it.act?.spec?.id == "blink" }; assertEquals(keys(flat(script.chapters.getValue("wish").nodes)).drop(spoken.size).first(), d.said.last { it.second !in spoken }.second)
    }
    @Test fun aSingleTapDoesNotDisturbIt() { val d = Booth(); val s = Show(d); s.until(20f) { d.open }; s.run(5f); val n = d.at; s.run(1f) { tap = true }; assertTrue(d.open); assertEquals(n + 1f, d.at, .1f) }
    @Test fun aTripleTapStopsEverythingUntilYouCarryOn() {
        val d = Booth(); val s = Show(d); s.until(20f) { d.open }; s.run(5f); val at = d.at; s.run(8f) { centre = true }; assertEquals("PAUSED", s.g.menu?.title); assertTrue(d.held); assertTrue(s.g.out.reel); assertEquals(at, d.at, .05f)
        s.run(2f) { tap = true }; assertNull(s.g.menu); assertFalse(d.held); assertTrue(d.open); assertEquals(at + 2f, d.at, .15f)
    }
    @Test fun leavingForTheTitlePutsTheFilmAway() { val d = Booth(); val s = Show(d); s.until(20f) { d.open }; s.run(5f); s.run(.2f) { centre = true }; s.g.menu!!.items.first { it.label.startsWith("Leave") }.go(); s.run(1f); assertFalse(d.open); assertFalse(d.held); assertFalse(s.g.out.reel) }
    @Test fun withoutAFilmTheOldScenePlays() { val d = Booth(has = false); val s = Show(d); s.until(200f) { it.act?.spec?.id == "blink" }; assertEquals(spoken, d.said.map { it.second }.take(spoken.size)); assertEquals(0, d.opened) }
    @Test fun aFilmThatNeverStartsIsReplaced() { val d = Booth(snap = 0f); val s = Show(d); s.until(200f) { it.act?.spec?.id == "blink" }; assertEquals(spoken, d.said.map { it.second }.take(spoken.size)) }
    @Test fun aFilmThatBreaksIsTakenOverWithoutRepeating() { val d = Booth(snap = 45f); val s = Show(d); s.until(200f) { it.act?.spec?.id == "blink" }; assertEquals(spoken, d.said.map { it.second }.take(spoken.size)); assertFalse(d.open); assertEquals("dread", d.cue) }
    @Test fun aJourneyTakenUpAfterTheFilmDoesNotShowItAgain() { val shelf = Shelf(); val d = Booth(); val s = Show(d, shelf); s.until(20f) { d.open }; s.run(.1f) { back = true }; s.until(20f) { it.act?.spec?.id == "blink" }; shelf.put("journal", "0"); shelf.put("chapter", "wish")
        val e = Booth(); val g = Game(::text, ::model, e, shelf); g.menu!!.items.first { it.label == "CONTINUE" }.go(); repeat(300) { g.frame(1f / 30, Intent()) }; assertEquals(0, e.opened); assertEquals("dread", e.cue) }

    /** Length of a recording, from the last page of the file. */
    private fun secs(key: String): Float { val b = File(ASSETS, "voice/$key.ogg").readBytes(); val q = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); val at = (b.size - 14 downTo 0).first { b[it] == 'O'.code.toByte() && b[it + 1] == 'g'.code.toByte() && b[it + 2] == 'g'.code.toByte() && b[it + 3] == 'S'.code.toByte() }; return q.getLong(at + 6).toFloat() / q.getInt(28 + 12) }
    /** Length of a film, from its movie header. */
    private fun film(f: File): Float { val b = f.readBytes(); val q = ByteBuffer.wrap(b); val at = (0 until b.size - 4).first { b[it] == 'm'.code.toByte() && b[it + 1] == 'v'.code.toByte() && b[it + 2] == 'h'.code.toByte() && b[it + 3] == 'd'.code.toByte() }; return q.getInt(at + 20).toFloat() / q.getInt(at + 16) }
}
