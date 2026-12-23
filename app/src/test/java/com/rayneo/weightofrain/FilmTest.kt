package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Rehearses the film's shot list with the real length of every voice, so nothing is missed on the glasses. */
class FilmTest {
    /** Seconds in an Ogg file, read from its last page and its own sample rate. */
    private fun secs(f: File): Float { val b = f.readBytes(); var i = b.size - 27; while (!(b[i] == 79.toByte() && b[i + 1] == 103.toByte() && b[i + 2] == 103.toByte() && b[i + 3] == 83.toByte())) i--; var g = 0L; for (k in 7 downTo 0) g = g shl 8 or (b[i + 6 + k].toLong() and 255); val rate = (0..3).sumOf { (b[40 + it].toInt() and 255) shl (8 * it) }; return g / rate.toFloat() }
    @Test fun everyTakeHappens() {
        lateinit var d: Director; lateinit var game: Game; val log = StringBuilder(); var n = 0; val logs = File("build/takes").apply { deleteRecursively(); mkdirs() }; val deck = object : Deck { override fun say(key: String, az: Float): Float { if (d.rolling == null) return .02f; val x = secs(File(ASSETS, "voice/$key.ogg")); log.append("$n say $x ${game.line?.who} ${game.line?.text}\n"); return x } }
        var ready = false; val shelf = Shelf(); val gate = object : Deck { override fun say(key: String, az: Float) = if (ready) deck.say(key, az) else .02f }
        game = Game(::text, ::model, gate, shelf); d = Director(File("../film/shots.txt").readText(), game); ready = true; var total = 0f; val out = StringBuilder()
        d.action = { log.clear(); n = 0 }; d.cut = { t, s -> log.append("$n end\n"); File(logs, "${t.name}.txt").writeText(log.toString()); total += s; out.append("%-10s %5.1f of %4.0f%s\n".format(t.name, s, t.max, if (s >= t.max - .05f && t.end !in setOf("never")) "   FULL" else "")) }
        var count = 0; var last = ""; val ev = StringBuilder(); while (d.step(1f / 30)) { val q = "${d.rolling?.name} ch=${game.chapter?.id} act=${game.act?.spec?.id} choose=${game.choice?.id} case=${game.caseNow()?.id} menu=${game.menu?.title} line=${game.line?.text?.take(24)}"; if (q != last) { last = q; ev.append("$count $q\n") }; n++; if (++count > 2_000_000) fail("never wraps: $out") }
        File("build/events.txt").writeText(ev.toString() + game.rec.seen.filter { game.codex.parts[it]?.thread != null }); File("build/rehearsal.txt").writeText("$out\ntotal $total s, missed ${d.missed}\n"); assertTrue("missed ${d.missed}\n$out", d.missed.isEmpty())
    }
}
