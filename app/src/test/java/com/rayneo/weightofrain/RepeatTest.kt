package com.rayneo.weightofrain

import org.junit.Assert.*
import org.junit.Test

/** Nobody says the same thing twice in a row, however the player fidgets. */
class RepeatTest {
    private class Ear : Deck { val heard = ArrayList<String>(); override fun say(key: String, az: Float): Float { heard += key; return 1.2f } }
    @Test fun brushingTheTempleNeverRepeatsALine() { val ear = Ear(); val g = Game(::text, ::model, ear, Shelf()); val said = HashMap<String, String>(); g.script.chapters.values.flatMap { flat(it.nodes) }.filterIsInstance<ActSpec>().forEach { a -> a.help.forEach { said[it.voice] = it.text } }
        val bad = ArrayList<String>(); for ((c, a) in listOf("halite" to "ignition", "umbra" to "heartbeat", "politewar" to "twins", "gate" to "gatekey")) { g.jump(c, a); ear.heard.clear(); val i = Intent(); for (n in 0 until 30 * 40) { i.ask = n % 45 == 20; g.frame(1f / 30, i) }
            val h = ear.heard.mapNotNull { said[it] }; h.zipWithNext().filter { it.first == it.second }.forEach { bad += "$a: twice in a row: ${it.first}" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty()) }
    /** Double tap in the middle of any task: the crew give the answer, all of it, then the story goes on. */
    @Test fun leavingAPuzzleExplainsItFirst() { val bad = ArrayList<String>(); var n = 0; val script = Script(text("story.txt"))
        for (c in script.chapters.values) for (a in flat(c.nodes).filterIsInstance<ActSpec>().filter { it.kind != "look" }.distinctBy { it.id }) { val ear = Ear(); val g = Game(::text, ::model, ear, Shelf()); g.jump(c.id, a.id); val i = Intent(); repeat(90) { g.frame(1f / 30, i) }; if (g.act?.spec?.id != a.id) { bad += "${a.id} never began"; continue }
            fun twice() { i.back = true; g.frame(1f / 30, i); i.back = false }; twice(); if (g.act!!.arrows || g.act!!.showing) bad += "${a.id} gave help before a fair try"; var w = 0; while (g.act?.ready == false && w++ < 900) g.frame(1f / 30, i); if (g.act?.spec?.id != a.id) { bad += "${a.id} ended first"; continue }; if (g.act!!.nudge > 0f) bad += "${a.id} points without being asked"; twice(); if (!g.act!!.arrows || g.act!!.showing) bad += "${a.id} did not bring arrows"; twice(); if (g.menu != null) bad += "${a.id} opened a menu"; var t = 0f; ear.heard.clear(); var strip = false; while (g.act?.spec?.id == a.id && t < 120f) { t += 1f / 30; g.frame(1f / 30, i); strip = strip || g.stageNow().telling; for (q in g.out.ink.texts) if (q.y !in 16f..470f || q.size < 16f || q.x !in 0f..640f) bad += "${a.id}: '${q.s}' at ${q.x},${q.y}" }
            val want = (a.clues.mapNotNull { it.solve } + a.solve).map { it.voice }; val got = ear.heard.filter { it in want }; if (got != want) bad += "${a.id}: heard ${got.size} of ${want.size}"; if (g.act?.spec?.id == a.id) bad += "${a.id} never went on"; if (!strip) bad += "${a.id} was silent"; if (g.rec["act.${a.id}"] < 1) bad += "${a.id} not passed"; n++; println("%-11s solved in %.0f s".format(a.id, t)) }
        println("$n tasks solved for the player"); assertTrue(bad.distinct().joinToString("\n"), bad.isEmpty()) }
    /** Two wrong answers in the casebook bring two different replies, and a double tap gives the reasoning. */
    @Test fun theCasebookNeverRepeatsItself() { val ear = Ear(); val g = Game(::text, ::model, ear, Shelf()); val m = g.script.mysteries.getValue("stones"); g.codex.traces("stones").forEach { g.rec.seen += it.key }; g.begin("umbra"); val i = Intent(); val pilot = Pilot(); var t = 0f
        while (g.caseNow() == null && t < 900f) { t += 1f / 30; val a = g.act; if (a != null) { pilot.play(a, g.stageNow(), 1f / 30); g.frame(1f / 30, pilot.i) } else { i.nod = g.choice != null; i.tap = g.line != null; g.frame(1f / 30, i) }; if (g.chapter?.id == "yard") break }
        if (g.caseNow() == null) { g.begin("choir"); while (g.caseNow() == null && t < 1800f) { t += 1f / 30; val a = g.act; if (a != null) { pilot.play(a, g.stageNow(), 1f / 30); g.frame(1f / 30, pilot.i) } else { i.nod = g.choice != null; i.tap = g.line != null; g.frame(1f / 30, i) } } }
        assertEquals("stones", g.caseNow()?.id); i.tap = false; i.nod = false; ear.heard.clear(); 
        fun go(n: Int) { while (g.caseAtNow() != n) { i.stepX = if (n > g.caseAtNow()) 1 else -1; g.frame(1f / 30, i); i.stepX = 0; g.frame(1f / 30, i) }; i.tap = true; g.frame(1f / 30, i); i.tap = false; repeat(120) { g.frame(1f / 30, i) } }
        i.back = true; g.frame(1f / 30, i); i.back = false; repeat(9) { g.frame(1f / 30, i) }; assertEquals("the casebook gave in at once", emptyList<String>(), ear.heard); go(0); go(0); go(2); assertEquals(listOf(m.no.voice, m.why.voice), ear.heard); assertEquals("the story ran on under the casebook", "stones", g.caseNow()?.id)
        repeat(2) { i.back = true; g.frame(1f / 30, i); i.back = false }; repeat(8) { g.frame(1f / 30, i) }; assertEquals(m.solve.voice, ear.heard.last()); repeat(120) { g.frame(1f / 30, i) }; assertEquals(1, g.rec["ded.stones"]) }
}
