package com.rayneo.weightofrain

import java.security.MessageDigest

/** The script, parsed. Pure Kotlin so that tests can walk every branch on the desktop. */
sealed interface Node
data class Line(val who: String, val how: String, val text: String) : Node { val voice = voiceKey(who, how, text) }
data class SceneTo(val name: String) : Node
data class Music(val cue: String) : Node
data class Shot(val name: String, val secs: Float) : Node
data class Pause(val secs: Float) : Node
data class Log(val id: String) : Node
/** Something worth looking at, named in the corner while nobody asks anything of you. */
data class See(val title: String, val note: String) : Node
/** Headlines along the bottom of the glass. An empty list takes them away. */
data class Crawl(val items: List<String>) : Node
/** A film shown in place of part of the story. [cues] are what the game does while it runs, by the film's own clock.
 *  [old] is the same part of the story played by the game itself, for when the film cannot be shown. */
data class Reel(val name: String, val secs: Float, val cues: List<Cue>, val old: List<Node>) : Node
data class Cue(val at: Float, val node: Node)
/** Lettering that belongs to the broadcast. Empty takes it away. */
data class Tag(val left: String, val right: String) : Node
data class SetFlag(val fx: Map<String, Int>) : Node
data class ActSpec(val kind: String, val id: String, val args: Map<String, String>, val clues: List<Clue>, val help: List<Line> = emptyList(), val solve: List<Line> = emptyList()) : Node {
    fun num(k: String, d: Float) = args[k]?.toFloat() ?: d
    fun str(k: String, d: String = "") = args[k] ?: d
}
/** [why] is the science that leads to the part. [solve] is the answer, for someone who would rather be shown. */
data class Clue(val part: String, val who: String, val text: String, val why: Line? = null, val solve: Line? = null) { val voice = voiceKey(who, "", text) }
data class Option(val label: String, val needs: String?, val fx: Map<String, Int>, val reply: List<Node>)
data class Choose(val id: String, val options: List<Option>, val silent: Option?, val secs: Float) : Node
data class Branch(val flag: String, val min: Int, val yes: List<Node>, val no: List<Node>) : Node
data class Goto(val id: String) : Node
data object CaseCheck : Node
data object Credits : Node
data class Chapter(val id: String, val kind: String, val title: String, val place: String, val note: String, val nodes: List<Node>)
data class Mystery(val id: String, val question: String, val need: Int, val answers: List<String>, val right: Int, val ok: Line, val no: Line, val why: Line, val solve: Line)
data class Part(val key: String, val name: String, val system: String, val does: String, val thread: String?, val trace: String?, val section: String)

fun voiceKey(who: String, how: String, text: String): String =
    MessageDigest.getInstance("MD5").digest("$who|$how|$text".toByteArray()).joinToString("") { "%02x".format(it) }.take(12)

class Script(text: String) {
    val chapters = LinkedHashMap<String, Chapter>()
    val mysteries = LinkedHashMap<String, Mystery>()
    val main get() = chapters.values.filter { it.kind == "chapter" }
    /** One quiet voyage follows each side journey, and carries its name. */
    fun voyage(side: String) = chapters["voyage.$side"]
    val sides get() = chapters.values.filter { it.kind == "side" }
    private val src = text.lines().map { it.trim() }.filter { it.isNotEmpty() && it[0] != '#' }.toMutableList()
    private var i = 0

    init {
        while (i < src.size) {
            val (kind, rest) = src[i++].split(' ', limit = 2)
            val f = rest.split('|').map { it.trim() }
            when (kind) {
                "chapter", "side", "ending", "voyage" -> {
                    val id = if (kind == "ending" || kind == "voyage") "$kind.${f[0]}" else f[0]
                    val body = block("end"); i++
                    chapters[id] = Chapter(id, kind, f[1], f.getOrElse(2) { "" }, f.getOrElse(3) { "" }, body)
                }
                "thread" -> {
                    val ans = ArrayList<String>(); var ok: Line? = null; var no: Line? = null; var why: Line? = null; var solve: Line? = null; var right = 0
                    while (i < src.size && (src[i].startsWith("ans ") || src[i].startsWith("ok ") || src[i].startsWith("no ") || src[i].startsWith("why ") || src[i].startsWith("solve "))) {
                        val l = src[i++]
                        when {
                            l.startsWith("ans ") -> { if (l.endsWith("*")) right = ans.size; ans += l.drop(4).removeSuffix("*").trim() }
                            l.startsWith("ok ") -> ok = line(l.drop(3))
                            l.startsWith("why ") -> why = line(l.drop(4))
                            l.startsWith("solve ") -> solve = line(l.drop(6))
                            else -> no = line(l.drop(3))
                        }
                    }
                    mysteries[f[0]] = Mystery(f[0], f[1], f[2].toInt(), ans, right, ok!!, no!!, why!!, solve!!)
                }
                else -> error("Unknown section: $kind $rest")
            }
        }
    }

    private fun effects(s: String): Map<String, Int> = s.split(' ').filter { it.isNotBlank() }.associate {
        val m = Regex("([a-z.]+)(\\+=|-=|\\+|-|=)(\\d+)").matchEntire(it) ?: error("Bad effect $it")
        m.groupValues[1] to (if (m.groupValues[2][0] == '-') -1 else 1) * m.groupValues[3].toInt()
    }
    private fun line(l: String): Line {
        val m = SPOKEN.matchEntire(l) ?: error("Not a line: $l")
        return Line(m.groupValues[1], m.groupValues[2], m.groupValues[3])
    }
    private fun args(s: String) = s.split(' ').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }

    /** Reads nodes up to, but not including, one of [stops]. */
    private fun block(vararg stops: String): List<Node> = read(Int.MAX_VALUE, stops)
    private fun one() = read(1, emptyArray()).single()
    private fun read(most: Int, stops: Array<out String>): List<Node> {
        val out = ArrayList<Node>()
        while (i < src.size && out.size < most) {
            val l = src[i]; val w = l.substringBefore(' '); val rest = l.substringAfter(' ', "")
            if (w in stops) return out
            i++
            out += when (w) {
                "scene" -> SceneTo(rest); "music" -> Music(rest); "wait" -> Pause(rest.toFloat()); "log" -> Log(rest); "see" -> See(rest.substringBefore('|').trim(), rest.substringAfter('|', "").trim())
                "shot" -> Shot(rest.substringBefore(' '), rest.substringAfter(' ').toFloat())
                "set" -> SetFlag(effects(rest)); "goto" -> Goto(rest); "case" -> CaseCheck; "credits" -> Credits; "crawl" -> Crawl(rest.split('|').map { it.trim() }.filter { it.isNotEmpty() })
                "act" -> {
                    val p = rest.split(' '); val clues = ArrayList<Clue>()
                    while (src[i].startsWith("clue ")) { val c = src[i++].drop(5).split('|').map { it.trim() }; val why = if (src[i].startsWith("why ")) line(src[i++].drop(4)) else null; val solve = if (src[i].startsWith("solve ")) line(src[i++].drop(6)) else null; clues += Clue(c[0], c[1], c[2], why, solve) }
                    val help = ArrayList<Line>(); while (src[i].startsWith("help ")) help += line(src[i++].drop(5))
                    val solve = ArrayList<Line>(); while (src[i].startsWith("solve ")) solve += line(src[i++].drop(6))
                    ActSpec(p[0], p[1], args(rest), clues, help, solve)
                }
                "tag" -> Tag(rest.substringBefore('|').trim(), rest.substringAfter('|', "").trim())
                "reel" -> {
                    val cues = ArrayList<Cue>(); while (src[i].startsWith("at ")) { val f = src[i].split(' ', limit = 3); src[i] = f[2]; val end = i + 1; cues += Cue(f[1].toFloat(), one()); check(i == end) { "One thing at a time in a reel: ${f[2]}" } }
                    check(src[i++] == "old") { "A reel needs the old scene to fall back on" }; val old = block("cut"); i++; Reel(rest.substringBefore(' '), rest.substringAfter(' ').toFloat(), cues, old)
                }
                "if" -> {
                    val (f, n) = rest.split(">="); val yes = block("else", "fi"); var no = emptyList<Node>()
                    if (src[i] == "else") { i++; no = block("fi") }
                    i++; Branch(f, n.toInt(), yes, no)
                }
                "choose" -> {
                    val opts = ArrayList<Option>(); var silent: Option? = null; val a = args(rest)
                    while (src[i] != "end") {
                        val o = src[i++]; val fx = effects(o.substringAfter("=>", "")); val head = o.substringBefore("=>").trim()
                        val reply = block("opt", "silent", "end")
                        if (head == "silent") silent = Option("Say nothing", null, fx, reply)
                        else {
                            val need = Regex("\\[needs ([a-z.]+)]").find(head)
                            opts += Option(head.removePrefix("opt ").replace(need?.value ?: "\u0000", "").trim(), need?.groupValues?.get(1), fx, reply)
                        }
                    }
                    i++; Choose(rest.substringBefore(' '), opts, silent, a["seconds"]?.toFloat() ?: 40f)
                }
                else -> line(l)
            }
        }
        return out
    }
    companion object { val SPOKEN = Regex("([A-Z]+)(?:\\{(\\w+)\\})?: (.+)") }
}

class Codex(text: String) {
    val parts = LinkedHashMap<String, Part>()
    init {
        var sec = ""
        for (l in text.lines()) when {
            l.startsWith("[") -> sec = l.trim('[', ']', ' ')
            l.isBlank() || l.startsWith("#") -> Unit
            else -> { val f = l.split('|').map { it.trim() }; val t = f.getOrNull(4)
                parts[f[0]] = Part(f[0], f[1], f[2], f[3], t?.substringBefore(": "), t?.substringAfter(": "), sec) }
        }
    }
    operator fun get(k: String) = parts[k]
    fun traces(thread: String) = parts.values.filter { it.thread == thread }
}

/** Everything the player has done. Serialises to one string. */
class Record {
    val flags = HashMap<String, Int>(); val seen = LinkedHashSet<String>(); val done = LinkedHashSet<String>()
    /** Deductions live with what the player has seen, so knowledge survives a new journey. */
    operator fun get(k: String) = if (k.startsWith("ded.")) (if (k in seen) 1 else 0) else flags[k] ?: 0
    fun apply(fx: Map<String, Int>) = fx.forEach { (k, v) -> flags[k] = this[k] + v }
    fun save() = "v1\n" + flags.entries.joinToString(",") { "${it.key}=${it.value}" } + "\n" + seen.joinToString(",") + "\n" + done.joinToString(",")
    fun load(s: String?) {
        val l = s?.split('\n') ?: return; if (l.size < 4 || l[0] != "v1") return
        flags.clear(); seen.clear(); done.clear()
        l[1].split(',').filter { '=' in it }.forEach { flags[it.substringBefore('=')] = it.substringAfter('=').toInt() }
        seen += l[2].split(',').filter { it.isNotEmpty() }; done += l[3].split(',').filter { it.isNotEmpty() }
    }
    /** A new journey keeps the codex, because the player still knows what they know. */
    fun restart() { flags.clear(); done.clear() }
}

/** Walks a chapter one node at a time. */
class Reader(private val script: Script, private val record: Record, val chapter: Chapter) {
    private val stack = ArrayDeque<Iterator<Node>>().apply { add(chapter.nodes.iterator()) }
    fun into(n: List<Node>) { stack.addLast(n.iterator()) }
    fun next(): Node? {
        while (stack.isNotEmpty()) {
            if (!stack.last().hasNext()) { stack.removeLast(); continue }
            when (val n = stack.last().next()) {
                is Branch -> into(if (record[n.flag] >= n.min) n.yes else n.no)
                is SetFlag -> record.apply(n.fx)
                else -> return n
            }
        }
        return null
    }
    /** Some answers only exist once the player has earned them. */
    fun open(c: Choose) = c.options.filter { it.needs == null || record[it.needs] > 0 }
}
