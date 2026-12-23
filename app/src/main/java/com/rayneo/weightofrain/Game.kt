package com.rayneo.weightofrain

import com.rayneo.weightofrain.Ink.Companion.AMBER
import com.rayneo.weightofrain.Ink.Companion.CYAN
import com.rayneo.weightofrain.Ink.Companion.DIM
import com.rayneo.weightofrain.Ink.Companion.GREEN
import com.rayneo.weightofrain.Ink.Companion.PURPLE
import com.rayneo.weightofrain.Ink.Companion.RED
import com.rayneo.weightofrain.Ink.Companion.WHITE
import kotlin.math.*

/** The sound desk, as the story sees it. */
interface Deck : Sfx {
    fun music(cue: String) {}
    fun ambience(name: String) {}
    fun ready(key: String) {}
    /** Seconds of speech once it has started, null while it is still being decoded. */
    fun say(key: String, az: Float): Float? = 0f
    fun hush() {}
    /** Threads a film. False if it cannot be shown, and then the game plays the scene itself. */
    fun reel(name: String): Boolean = false
    /** Moves the film on to [t] seconds. 1 while there is a picture, 0 while the first is on its way, -1 if it has broken. */
    fun roll(t: Float): Int = -1
    fun unthread() {}
    /** Stops the voice where it is, to go on from the same word. */
    fun hold(on: Boolean) {}
    val speaking: Boolean get() = false
    val mouth: Float get() = 0f
    val hiss: Float get() = 0f
    fun mood(tension: Float, headYaw: Float, music: Float) {}
}
interface Store { fun get(k: String): String?; fun put(k: String, v: String) }

class Menu(val title: String, val items: List<Item>, val note: String = "", val back: (() -> Unit)? = null, val hold: Boolean = false) { class Item(val label: String, val sub: String = "", val on: Boolean = true, val go: () -> Unit); var at = 0 }

/** Runs the whole show on one thread: script, camera, cast, interactions and menus. */
class Game(read: (String) -> String, private val model: (String) -> Model?, private val deck: Deck, private val store: Store) {
    val script = Script(read("story.txt")); val codex = Codex(read("codex.txt")); val rec = Record(); val out = Shotlist()
    var prepare: (Scene) -> Unit = {}; var centre: () -> Unit = {}; var quit: () -> Unit = {}; var settings: (Game) -> Unit = { }
    var invert = false; var bright = false; var fixed = false; var trueLens = false; var words = true; var level = 1f; var depth = 1f
    var scene = Places.build("title", rec); private set
    private val stage = Stage(scene, rec, codex, deck, model); private var reader: Reader? = null; var chapter: Chapter? = null; private set
    var act: Act? = null; private set
    var choice: Choose? = null; private set
    var line: Line? = null; private set
    var menu: Menu? = null; private set
    private var pick = 0; private var choiceT = 0f; private var lineLeft = 0f; private var lineWait = 0f; private var started = false; private var hold = 0f; private var card = 0f; private var credits = -1f; private var museum = false
    private var next: Scene? = null; private var fade = 0f; private var fadeWant = 1f; private var shot: ((Float) -> Cam)? = null; private var shotT = 0f; private var shotLen = 10f; private var from: Cam? = null; private var fromT = 0f; private var t = 0f
    private var case: Mystery? = null; private var caseAt = 0; private var toast = ""; private var toastT = 0f; private val toasts = ArrayDeque<String>(); private val journal = ArrayList<Int>(); private var base = ""; private var course = ""
    private val order = script.chapters.values.associate { it.id to flat(it.nodes) }; private val faces = HashMap<String, FaceDraw>(); private val life = HashMap<String, FloatArray>(); private var lastEye = scene.shots.values.first()(0f).eye; private var glance = 0f; private var zoomIn = 0f; private var quiet = 0f; private var asking = false; private var sight: See? = null; private var sightT = 0f; private var lineAll = 1f
    /** A side journey opened from the title is an outing. It must not take the place of the journey being played. */
    private val outing get() = course.isEmpty() && chapter?.kind.let { it == "side" || it == "voyage" }

    init { rec.load(store.get("record")); store.get("opts")?.split(',')?.let { o -> if (o.size >= 6) { invert = o[0] == "1"; bright = o[1] == "1"; fixed = o[2] == "1"; trueLens = o[3] == "1"; words = o[4] == "1"; level = o[5].toFloatOrNull() ?: 1f } }; stage.say = { c -> speak(Line(c.who, "", c.text), true) }; stage.learned = ::learned; shot = scene.shots.values.first(); shotLen = 60f; title() }

    // ---- saving
    private fun save() { if (trial) return; store.put("record", rec.save()); if (outing) return; chapter?.let { if (!museum) { store.put("chapter", it.id); store.put("journal", journal.joinToString(",")); store.put("base", base) } }; store.put("course", course) }
    private fun flags() = rec.flags.entries.joinToString(",") { "${it.key}=${it.value}" }
    private fun restore(s: String?) { rec.flags.clear(); s?.split(',')?.filter { '=' in it }?.forEach { rec.flags[it.substringBefore('=')] = it.substringAfter('=').toInt() } }
    fun saveOptions() { store.put("opts", listOf(invert, bright, fixed, trueLens, words).joinToString(",") { if (it) "1" else "0" } + ",$level"); settings(this) }
    private fun flat(n: List<Node>): List<Line> = n.flatMap { when (it) { is Line -> listOf(it); is Branch -> flat(it.yes) + flat(it.no); is Reel -> flat(it.old); is Choose -> it.options.flatMap { o -> flat(o.reply) } + (it.silent?.let { o -> flat(o.reply) } ?: emptyList()); else -> emptyList() } }

    // ---- menus
    private fun item(l: String, sub: String = "", on: Boolean = true, go: () -> Unit) = Menu.Item(l, sub, on, go)
    private fun title() {
        unthread(); museum = false; crawl = emptyList(); chapter = null; reader = null; act = null; choice = null; line = null; stage.telling = false; deck.hush(); if (scene.name != "title") go("title") else fadeWant = 1f; deck.music("theme"); deck.ambience("ship"); val at = store.get("chapter")?.let { script.chapters[it] }; val n = rec.seen.count { it in codex.parts }
        menu = Menu("", listOfNotNull(at?.let { item("CONTINUE", it.title) { resume() } }, item(if (at == null) "BEGIN" else "NEW JOURNEY", if (at == null) "thirteen chapters" else "keeps what you know") { if (at == null) fresh() else sure() }, item("CHAPTERS") { chapters() }, item("SIDE JOURNEYS", "${script.sides.count { it.id in rec.done }} of ${script.sides.size}") { sides() }, item("THE CASEBOOK", "${script.mysteries.keys.count { rec["ded.$it"] > 0 }} of ${script.mysteries.size} solved") { casebook() }, item("THE MUSEUM", "$n of ${codex.parts.size} parts") { fleet() }, item("SETTINGS") { options { title() } }), back = { quit() })
    }
    private fun sure() { menu = Menu("START AGAIN?", listOf(item("Keep my place") { title() }, item("Start a new journey", "choices are cleared, the museum is kept") { fresh() }), back = { title() }) }
    private fun fresh() { trial = false; rec.restart(); course = ""; begin(script.main.first().id) }
    private fun chapters() { menu = Menu("CHAPTERS", script.main.mapIndexed { n, c -> val ok = n <= 1 || script.main[n - 1].id in rec.done || c.id in rec.done; item(if (ok) c.title else "\u2014", c.place, ok) { if (n > 0) restore(store.get("base.${c.id}") ?: flags()); begin(c.id) } }, back = { title() }) }
    private fun sides() { menu = Menu("SIDE JOURNEYS", script.sides.map { c -> item(c.title, c.place) { course = ""; begin(c.id) } }, back = { title() }) }
    private fun fleet() { menu = Menu("THE MUSEUM", Places.HOME.keys.map { m -> val keys = codex.parts.values.filter { it.section == m }; val n = keys.count { it.key in rec.seen }; val open = n > 0 || m == "skiff" && "harbor" in rec.done; item(if (open) NAMES[m] ?: m else "\u2014", "$n of ${keys.size} parts", open) { exhibit(m) } }, back = { title() }) }
    private fun casebook() { menu = Menu("THE CASEBOOK", script.mysteries.values.map { m -> val n = codex.traces(m.id).count { it.key in rec.seen }; val ok = rec["ded.${m.id}"] > 0; item(if (ok || n > 0) m.question else "\u2014", if (ok) m.answers[m.right] else "$n traces found, ${m.need} needed", ok || n >= m.need) { if (!ok) { menu = null; case = m; caseAt = 0 } } }, back = { title() }) }
    private var settingsBack: () -> Unit = { title() }
    private fun options(leave: () -> Unit = settingsBack) {
        settingsBack = leave
        fun yes(b: Boolean): String { return if (b) "on" else "off" }
        val a = menu?.takeIf { it.title == "SETTINGS" }?.at ?: 0
        menu = Menu("SETTINGS", listOf(item("Subtitles", yes(words)) { words = !words; saveOptions(); options() }, item("Brighter picture", yes(bright)) { bright = !bright; saveOptions(); options() }, item("Swap slide direction", yes(invert)) { invert = !invert; saveOptions(); options() }, item("True-scale lens", if (trueLens) "on: a narrow, life-size window" else "off: a wider, cinematic view") { trueLens = !trueLens; saveOptions(); options() }, item("Hold the view still", if (fixed) "on: head movement is off outside tasks" else "off") { fixed = !fixed; saveOptions(); options() }, item("Music", "%.0f%%".format(level * 100)) { level = if (level > .9f) .35f else if (level > .5f) 1f else .7f; saveOptions(); options() }), back = { leave() }, hold = chapter != null).also { it.at = a }
    }
    /** Everything a player might want in the middle of a journey. A triple tap opens it anywhere. */
    private fun pause() {
        deck.quiet(); val a = act; val c = chapter; val puzzle = a != null && !museum && a.answers.isNotEmpty(); val l = ArrayList<Menu.Item>(); l += item("Carry on") { menu = null }
        if (puzzle && !a!!.showing) { l += item("Replay this task", "from its beginning") { again() }
            l += if (!a.arrows) item("Point the way", if (a.ready) "arrows toward the answer" else "try it yourself for a little longer first", a.ready) { menu = null; a.point() } else item("Show me, then go on", "the answer, and why it works") { menu = null; solve(a) }
            if (a.spec.help.isNotEmpty()) l += item("Explain this task", "the science, and how to use it") { menu = null; a.explain() } }
        if (a?.showing == true) l += item("Let me try", "take the controls back") { menu = null; retake() }
        if (c != null && !museum) { l += item("Replay this " + when (c.kind) { "side" -> "side journey"; "voyage" -> "voyage"; else -> "chapter" }, (if (c.kind == "ending") script.chapters[course]?.title else c.title) ?: c.title) { replay() }
            l += item("Save", if (outing) "keeps what you have learned" else "you return to just after your last task or choice") { save(); menu = null; note("SAVED") } }
        l += item("Set the view straight") { centre(); menu = null }; l += item("Settings", "subtitles, brightness, music and more") { options { pause() } }
        l += item("Leave for the title", if (museum) "" else "your place is saved") { save(); title() }; l += item("Quit the game", if (museum) "" else "your place is saved") { save(); title(); quit() }
        menu = Menu("PAUSED", l, back = { menu = null }, hold = true)
    }
    private fun replay() { val c = chapter ?: return; menu = Menu("REPLAY FROM THE START?", listOf(item("Keep going") { menu = null }, item("Replay", "choices made since it began are cleared") { restore(base); begin(if (c.kind == "ending") course else c.id) }), back = { pause() }, hold = true) }
    /** The same task from the beginning, in a scene that has been put back as it was. */
    private fun again() { val a = act ?: return; menu = null; deck.quiet(); deck.hush(); line = null; asking = false; stage.telling = false; answers.clear(); act = null; entry = scene.view; rewound = true; go(scene.name); pending = a.spec }
    private var rewound = false; private var caseT = 0f; private var caseArrow = false
    private fun Deck.quiet() { tone(440f, 0f); noise(0f); thrust(0f) }

    // ---- moving through the story
    fun begin(id: String) { val c = script.chapters.getValue(id); base = flags(); if (c.kind == "chapter") { course = id; if (!trial) store.put("base.$id", base) }; journal.clear(); open(c); save() }
    private fun open(c: Chapter) { unthread(); case = null; choice = null; act = null; line = null; museum = false; menu = null; chapter = c; reader = Reader(script, rec, c); crawl = emptyList(); act = null; choice = null; line = null; hold = 0f; credits = -1f; card = if (c.kind == "ending" || c.kind == "voyage") 0f else 6.5f; sight = null; fade = 0f; fadeWant = 0f; from = null; order[c.id]?.firstOrNull()?.let { deck.ready(it.voice) } }
    private fun resume() {
        val c = script.chapters[store.get("chapter") ?: ""] ?: return fresh(); trial = false; course = store.get("course") ?: ""; base = store.get("base") ?: ""; restore(base); val j = store.get("journal")?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList(); open(c); journal.clear(); if (j.isEmpty()) return
        var place = ""; var cue = ""; val r = reader!!; card = 0f
        while (journal.size < j.size) when (val n = r.next() ?: break) { is Shot -> entry = n.name; is SceneTo -> { place = n.name; entry = null }; is Music -> cue = n.cue; is Reel -> r.into(n.old); is ActSpec -> { val v = j[journal.size]; rec.flags["act.${n.id}"] = v; journal += v }
            is Choose -> { val v = j[journal.size]; journal += v; val o = if (v < 0) n.silent else n.options.getOrNull(v); if (o != null) { rec.apply(o.fx); r.into(o.reply) } }; is Goto -> break; else -> Unit }
        if (cue.isNotEmpty()) deck.music(cue); if (place.isNotEmpty()) go(place) else fadeWant = 1f
    }
    /** Jump straight to a scene or an act. For testing on the glasses. */
    fun jump(id: String, kind: String?) { trial = true; begin(id); card = 0f; val r = reader!!; var place = "bridge"; entry = null; while (kind != null) when (val n = r.next() ?: break) { is Shot -> entry = n.name; is SceneTo -> { place = n.name; entry = null; if (kind == "@$place") { go(place); break } }; is Reel -> r.into(n.old); is ActSpec -> if (n.id == kind) { go(place); pending = n; break } else Unit; is Choose -> if (n.id == kind) { go(place); choose(n); break } else Unit; else -> Unit } }
    /** A jump made for testing. It must never touch the player's own place. */
    private var trial = false
    private var entry: String? = null // the shot a resumed journey was in
    private var pending: ActSpec? = null
    private var crawl = emptyList<String>(); private var crawlT = 0f
    /** The answer, line by line, while the crew carry it out. */
    private val answers = ArrayDeque<Line>(); private var shown = 0f; private val tried = HashSet<Int>(); private val refused = HashSet<String>()
    fun show(place: String, shotName: String?, at: Float) { unthread(); act = null; line = null; choice = null; reader = null; pending = null; from = null; menu = Menu("", emptyList()); go(place, true); next = null; val shotOf = shotName?.takeIf { it in scene.shots } ?: scene.shots.keys.last(); val f = scene.shots.getValue(shotOf); scene.look(shotOf, at * 30f); shot = f; shotT = at * 1000f; shotLen = 1000f; fade = 1f; fadeWant = 1f }
    private fun go(place: String, now: Boolean = false) { val s = Places.build(place, rec); if (now) enter(s) else { next = s; fadeWant = 0f } }
    private fun enter(s: Scene) { scene = s; s.ear = { n, g, p -> deck.fx(n, g, 0f, p) }; stage.scene = s; next = null; prepare(s); centre(); val first = entry?.takeIf { it in s.shots } ?: s.shots.keys.first(); val f = s.shots.getValue(first); entry = null; s.look(first); shot = f; shotT = if (s.room || rewound) 1e4f else 0f; rewound = false; shotLen = 12f; from = null; deck.ambience(s.ambience); deck.quiet(); fadeWant = 1f; faces.clear(); lastEye = f(0f).eye }
    private fun exhibit(m: String) { museum = true; menu = null; course = ""; chapter = null; reader = null; go(Places.HOME.getValue(m)); deck.music("awe"); pending = ActSpec("look", "museum", mapOf("model" to m), emptyList()) }

    private fun settle(a: Act, r: Int) { if (!a.done) deck.quiet(); act = null; deck.hush(); line = null; asking = false; stage.telling = false; from = stage.cam; fromT = 0f; if (scene.name == "mine" || a is Helm || a is Defend || a is Dock) { val c = stage.cam; shot = { _ -> c } }
        scene.objs.forEach { it.hi = 0f; it.peel = 0f }; if (museum) { title(); fleet(); return }; rec.flags["act.${a.spec.id}"] = r; journal += r; hold = .7f; save() }
    /** Nobody leaves a puzzle without being told how it is done. The crew say the answer and carry it out; then the story goes on. */
    private fun solve(a: Act) {
        if (a.showing) return; val all = a.answers; if (all.isEmpty()) { settle(a, 1); return }; deck.hush(); line = null; asking = false; a.reveal(); shown = 0f
        answers.clear(); if (a is Inspect) { a.heard = a.clue; answers += a.spec.clues.drop(a.clue).mapNotNull { it.solve } } else answers += all; deck.fx("trace", .4f)
    }
    /** A double tap in the middle of a task. First you are on your own, then there are arrows, then there is the answer. */
    private fun help(a: Act) { when { a.showing -> retake(); a.arrows -> solve(a); a.ready -> { a.point(); deck.fx("trace", .4f) }; toasts.isEmpty() && toastT <= 0f -> note("HAVE A TRY FIRST   arrows will come in a little while") } }
    private fun retake() { deck.hush(); line = null; asking = false; stage.telling = false; answers.clear(); act?.keepTrying() }
    private fun showing(a: Act, dt: Float, i: Intent) {
        if (i.tap && shown > .6f) { settle(a, 1); return }; shown += dt; a.demonstrate(dt); if (line != null) return
        if (answers.isNotEmpty()) { if (a is Inspect) { if (a.clue < a.heard && shown < 14f) return; a.heard++ }; shown = if (a is Inspect) .7f else shown; speak(answers.removeFirst(), true); return }
        if (a is Inspect && a.clue < a.heard && shown < 14f) return; settle(a, 1)
    }
    private fun speak(l: Line, aside: Boolean = false) { line = l; started = false; lineWait = 0f; asking = aside; stage.telling = aside && act != null && (act !is Inspect || act?.showing == true); deck.ready(l.voice) }
    private fun choose(n: Choose) { choice = n; choiceT = 0f; pick = 0; n.options.forEach { o -> flat(o.reply).firstOrNull()?.let { deck.ready(it.voice) } } }
    private fun answer(c: Choose, o: Option, index: Int) { choice = null; journal += index; rec.apply(o.fx); reader?.into(o.reply); deck.fx("yes", .35f); save() }
    private fun advance() {
        val r = reader ?: return
        when (val n = r.next()) {
            null -> finished(); is Line -> { speak(n); order[chapter!!.id]?.let { l -> val k = l.indexOfFirst { it === n }; for (q in 1..2) l.getOrNull(k + q)?.let { deck.ready(it.voice) } } }
            is SceneTo -> go(n.name); is Music, is Crawl, is Tag -> set(n); is Pause -> hold = n.secs; is Log -> note(LOGS.getValue(n.id)); is See -> { sight = n; sightT = 0f }
            is Shot -> set(n)
            is ActSpec -> { hold = 0f; sight = null; act = Act.of(n, stage) }; is Reel -> thread(n); is Choose -> choose(n); is Goto -> { chapter?.let { rec.done += it.id }; open(script.chapters.getValue("ending." + n.id.removePrefix("ending."))) }
            is CaseCheck -> nextCase()?.let { case = it; caseAt = 0; deck.fx("trace", .6f) }; is Credits -> { credits = 0f; rec.done += "ending"; rec.done += chapter!!.id }; else -> Unit
        }
    }
    /** What the script can change without anyone saying or doing anything. */
    private fun set(n: Node) { when (n) {
        is Music -> deck.music(n.cue); is Crawl -> { crawl = n.items; crawlT = 0f }; is Tag -> tag = n
        is Shot -> { val f = scene.shots[n.name] ?: return; scene.cut = 0f; from = if (shotT > 0f && fade > .5f && !scene.room) stage.cam else null; fromT = 0f; scene.look(n.name); shot = f; shotT = 0f; shotLen = n.secs; hold = 1.6f }
        else -> error("Not for a reel: $n") } }

    // ---- the film
    private var reel: Reel? = null; private var reelT = 0f; private var reelAt = 0; private var reelOn = false; private var reelSaid: Line? = null; private var tag: Tag? = null
    private fun thread(n: Reel) { if (!deck.reel(n.name)) { reader?.into(n.old); return }; reel = n; reelT = 0f; reelAt = 0; reelOn = false; reelSaid = null; n.cues.mapNotNull { it.node as? Line }.take(3).forEach { deck.ready(it.voice) } }
    private fun unthread() { tag = null; if (reel == null) return; reel = null; reelOn = false; deck.hold(false); deck.unthread() }
    /** Leaves the film for the story after it, with the music and everything else as the film would have left them. */
    private fun leaveReel(r: Reel) { deck.hush(); line = null; for (c in r.cues.drop(reelAt)) if (c.node !is Line) set(c.node); unthread(); fade = 0f; fadeWant = 1f; hold = .4f }
    /** The film broke. The game takes the scene over from the last thing anybody said, so nothing is heard twice. */
    private fun mend(r: Reel) { val k = reelSaid?.let { s -> r.old.indexOfFirst { it == s } } ?: -1; val shotNow = r.old.take(k + 1).lastOrNull { it is Shot }; deck.hush(); line = null; unthread(); reader?.into(listOfNotNull(shotNow) + r.old.drop(k + 1)) }
    private fun project(r: Reel, dt: Float, i: Intent) {
        if (i.back) { deck.fx("back", .35f); leaveReel(r); return }
        val s = deck.roll(reelT); if (s < 0) { mend(r); return }; if (s == 0 && !reelOn) return; reelOn = true; reelT += dt
        if (line != null) { if (!started) { lineWait += dt; val d = deck.say(line!!.voice, 0f); if (d != null || lineWait > 4f) { started = true; lineLeft = (if (d == null || d <= 0f) 1f + line!!.text.length * .062f else d) + .3f; lineAll = lineLeft } } else { lineLeft -= dt; if (lineLeft <= 0f) line = null } }
        while (reelAt < r.cues.size && r.cues[reelAt].at <= reelT) { val n = r.cues[reelAt++].node; if (n is Line) { speak(n); reelSaid = n; r.cues.drop(reelAt).mapNotNull { it.node as? Line }.take(2).forEach { deck.ready(it.voice) } } else set(n) }
        if (reelT >= r.secs) leaveReel(r)
    }
    private fun nextCase() = script.mysteries.values.firstOrNull { m -> rec["ded.${m.id}"] == 0 && codex.traces(m.id).count { it.key in rec.seen } >= m.need && rec["asked.${m.id}"] < codex.traces(m.id).count { it.key in rec.seen } }
    private fun finished() {
        val c = chapter ?: return title(); rec.done += c.id; if (c.kind == "ending") { if (trial) { chapter = null; return title() }; store.put("chapter", script.main.first().id); store.put("journal", ""); rec.flags.clear(); base = ""; store.put("base", ""); store.put("record", rec.save()); chapter = null; return title() }
        if (c.kind == "side") script.voyage(c.id)?.let { return begin(it.id) }
        if (course.isEmpty()) { save(); chapter = null; return title() }; val i = script.main.indexOfFirst { it.id == course }; val nx = script.main.getOrNull(i + 1) ?: return title(); val open = DETOURS[course]?.map { script.chapters.getValue(it) }?.filter { it.id !in rec.done } ?: emptyList(); reader = null; fadeWant = 0f
        if (open.isEmpty()) begin(nx.id) else { val keep = course; menu = Menu("A SIGNAL OFF THE ROAD", listOf(item("Stay on course", nx.title) { begin(nx.id) }) + open.map { q -> item(q.title, q.place) { begin(q.id); course = keep } }, "Someone nearby could use an ambassador.", hold = true).also { it.at = 1 } }
    }
    private fun note(s: String) { toasts += s }
    private fun learned(p: Part) {
        if (p.system == "stowaway") note("STOWAWAY  ${rec.seen.count { it.startsWith("stow.") }} of ${codex.parts.keys.count { it.startsWith("stow.") }}")
        p.thread?.let { id -> val m = script.mysteries.getValue(id); val n = codex.traces(id).count { it.key in rec.seen }; if (rec["ded.$id"] == 0) note(if (n == m.need) "ENOUGH TO ASK  " + m.question else "TRACE  $n of ${m.need}   " + m.question) }; save()
    }

    // ---- one frame
    fun frame(dt: Float, i: Intent) {
        t += dt; val k = out.ink; k.clear(); fade = approach(fade, fadeWant, if (fadeWant > fade) 2.2f else 5f, dt); if (fadeWant == 0f && fade < .03f) { fade = 0f; next?.let { enter(it) } } else if (fadeWant == 1f && fade > .985f) fade = 1f
        val busy = menu; scene.time += if (busy?.hold == true) 0f else dt; if (busy?.hold != true) for (o in scene.objs) { o.pos = o.pos + o.drift * dt; o.yaw += o.turn * dt }; if (busy?.hold != true) scene.step(dt)
        if (i.centre) { if (busy == null && credits < 0f && next == null) { pause(); return frame(0f, Intent().also { it.basis = i.basis }) } else if (busy?.title == "PAUSED") { menu = null; return frame(0f, Intent().also { it.basis = i.basis }) } else if (busy != null) centre() }
        when { busy != null -> run(busy, i, k); case != null -> casework(case!!, dt, i, k); else -> play(dt, i, k) }
        camera(dt, i); if (act != null && busy == null && case == null) { val a = act!!; if (a.showing) { showing(a, dt, i); if (act != null) { stage.telling = line != null; a.draw(k); k.text(320f, 470f, "tap  go on     double tap  let me try", 16f, DIM, 1) } } else { a.trying(dt); a.step(dt, i); if (a.done) settle(a, a.result) else { if (!museum && a.answers.isNotEmpty() && !a.leaves) k.text(320f, 470f, (if (a.arrows) "double tap  show me the answer     " else if (a.ready) "double tap  point the way     " else "") + "triple tap  menu", 16f, DIM, 1); if (i.ask && act!!.spec.help.isNotEmpty()) { act!!.explain(); deck.fx("tick", .35f) }; if (line == null) act?.stuck(dt)?.let { speak(it, true) }; stage.telling = line != null && act !is Inspect; act?.draw(k) } } }
        deck.hold(reel != null && busy != null); if (reel == null && act == null && (busy == null || busy.items.isEmpty()) && case == null) { scene.light(k); signs(k) }; if (busy == null && card <= 0f) news(k, dt); if (reel != null && busy == null) broadcast(k)
        cast(dt); say(k); if (toastT <= 0f && toasts.isNotEmpty() && busy == null) { toast = toasts.removeFirst(); toastT = 4.2f; deck.fx("trace", .4f) }; toastT -= dt; if (toastT > 0f && busy == null && (case == null || line != null)) k.text(320f, 104f, toast, 17f, PURPLE, 1, 480f)
        if (busy == null && act == null && choice == null && case == null) label(k, dt); if (card > 0f && busy == null) title(k, dt, i); if (credits >= 0f && busy == null) roll(k, dt)
        out.scene = scene; out.cam = stage.cam; out.head = stage.head; stage.trueLens = trueLens; out.tanX = stage.tanX; out.tanY = stage.tanY; out.fade = if (reel != null && !reelOn) 0f else fade; out.reel = reel != null; out.bright = if (bright) 1f else 0f; out.depth = depth; val v = (stage.cam.eye - lastEye) * (1f / max(dt, .005f)); lastEye = stage.cam.eye; out.move = if (v.len > 400f) V(0f, 0f, 0f) else v
        deck.mood(act?.tension ?: if (choice != null) .3f else .12f, i.yaw, level * if (busy?.hold == true) .5f else 1f)
    }
    private fun play(dt: Float, i: Intent, k: Ink) {
        reel?.let { project(it, dt, i); return }
        if (i.back && act?.leaves != true && credits < 0f) { val a = act; if (a != null && !museum && a.answers.isNotEmpty() && card <= 0f && next == null) help(a) else pause(); return }
        if (card > 0f || next != null) { if (card > 0f && reader != null && next == null && scene.name != firstScene()) advance(); return }
        if (fade < .6f && fadeWant == 1f) return
        val l = line; if (l != null) {
            if (!started) { lineWait += dt; val d = deck.say(l.voice, az(l.who)); if (d != null || lineWait > 4f) { started = true; lineLeft = (if (d == null || d <= 0f) 1f + l.text.length * .062f else d) + if (l.how == "slow") .65f else .38f; lineAll = lineLeft } }
            else { lineLeft -= dt; if (lineLeft <= 0f || (i.tap && act == null)) { if (i.tap && act == null) deck.hush(); line = null; asking = false } }; stage.talking = line != null; if (line != null || act != null || case != null) return }
        stage.talking = false; if (act != null) return
        pending?.let { pending = null; act = Act.of(it, stage); return }
        choice?.let { c -> ask(c, dt, i, k); return }; if (credits >= 0f) return; hold -= dt; if (i.tap && hold > .5f && sight != null) hold = .2f; if (hold <= 0f) advance()
    }
    private fun firstScene() = (chapter?.nodes?.firstOrNull { it is SceneTo } as? SceneTo)?.name
    private fun ask(c: Choose, dt: Float, i: Intent, k: Ink) {
        val o = reader?.open(c) ?: c.options; choiceT += dt; if (i.stepX != 0 || i.stepY != 0) { pick = (pick + (if (i.stepX != 0) i.stepX else -i.stepY)).coerceIn(0, o.size - 1); deck.fx("tick", .35f) }
        val y0 = 436f - (o.size - 1) * 30f; k.plate(64f, y0 - 30f, 512f, o.size * 30f + 12f, .62f)
        for ((n, q) in o.withIndex()) { val y = y0 + n * 30f; val on = n == pick; val col = if (q.needs != null) PURPLE else WHITE; k.text(96f, y, q.label, if (on) 21f else 19f, if (on) col else DIM, 0, 0f, if (on) 1 else 0); if (on) { k.line(76f, y - 12f, 84f, y - 6f, if (q.needs != null) PURPLE else CYAN); k.line(84f, y - 6f, 76f, y, if (q.needs != null) PURPLE else CYAN) } }
        k.text(320f, 34f, if (c.silent != null) "slide  choose    tap or nod  speak    shake  say nothing" else "slide  choose    tap or nod  speak", 17f, DIM, 1)
        if (c.silent != null) { k.arc(596f, 420f, 11f, 0f, 6.283f * (1f - choiceT / c.secs).coerceIn(0f, 1f), CYAN, .8f, 24); if (choiceT > c.secs || (i.refuse && choiceT > 1f)) { answer(c, c.silent, -1); note("YOU SAID NOTHING"); return } }
        if (choiceT > .5f && (i.tap || i.nod)) answer(c, o[pick], c.options.indexOf(o[pick]))
    }
    private fun casework(m: Mystery, dt: Float, i: Intent, k: Ink) {
        if (line != null) { play(dt, i.also { it.back = false }, k); return }; if (rec["ded.${m.id}"] > 0) { leaveCase(); return }
        caseT += dt; val tr = codex.traces(m.id).filter { it.key in rec.seen }; k.plate(44f, 40f, 552f, 400f, .82f); k.text(320f, 74f, "THE CASEBOOK", 16f, PURPLE, 1, 0f, 3); k.text(320f, 106f, m.question, 26f, WHITE, 1, 0f, 3)
        for ((n, p) in tr.takeLast(5).withIndex()) { val y = 140f + n * 36f; k.arc(72f, y - 6f, 3.5f, c = PURPLE, n = 10); k.text(84f, y, p.trace!!, 16f, DIM, 0, 492f) }
        k.text(320f, 432f + 29f, if (reader == null) "tap  choose     double tap  back" else "tap  choose     " + (if (caseArrow) "double tap  tell me, and go on     " else if (caseT > 15f || tried.isNotEmpty()) "double tap  point the way     " else "") + "triple tap  menu", 16f, DIM, 1); val n = m.answers.size; if (i.stepX != 0 || i.stepY != 0) { caseAt = (caseAt + if (i.stepX != 0) i.stepX else -i.stepY).coerceIn(0, n); deck.fx("tick", .35f) }
        for (q in 0..n) { val on = q == caseAt; val y = 336f + q * 29f; val dead = q in tried; k.text(96f, y, if (q < n) m.answers[q] else "I need to see more", if (on) 20f else 18f, if (on && !dead) CYAN else DIM, 0, 0f, if (on) 1 else 0); if (on) k.line(76f, y - 6f, 88f, y - 6f, CYAN); if (dead) k.line(94f, y - 6f, 96f + m.answers[q].length * 8.6f, y - 6f, DIM, .8f)
            if (q == m.right && caseArrow) for (w in 0..tried.size) { val x = 544f - w * 7f + 3f * sin(t * 4f); val b = .25f + .3f * tried.size; k.line(x, y - 6f, x + 10f, y - 13f, AMBER, b); k.line(x, y - 6f, x + 10f, y + 1f, AMBER, b) } }
        if (i.tap) { rec.flags["asked.${m.id}"] = codex.traces(m.id).count { it.key in rec.seen }; when (caseAt) { n -> leaveCase(); m.right -> { rec.seen += "ded.${m.id}"; deck.fx("lock", .7f); note("SOLVED  this can now be said aloud"); speak(m.ok); save() }; in tried -> deck.fx("no", .3f); else -> { deck.fx("no", .5f); tried += caseAt; speak(if (refused.add(m.id)) m.no else m.why) } } }
        if (i.back) { if (reader == null) leaveCase() else if (!caseArrow) { if (caseT > 15f || tried.isNotEmpty()) { caseArrow = true; deck.fx("trace", .4f) } else if (toasts.isEmpty() && toastT <= 0f) note("HAVE A TRY FIRST   an arrow will come in a little while") } else { caseAt = m.right; rec.seen += "ded.${m.id}"; deck.fx("lock", .7f); note("SOLVED  this can now be said aloud"); speak(m.solve); save() } }
    }
    private fun leaveCase() { case = null; tried.clear(); caseT = 0f; caseArrow = false; if (reader == null) { title(); casebook() } else nextCase()?.let { case = it; caseAt = 0 } }
    private fun run(m: Menu, i: Intent, k: Ink) {
        if (m.items.isEmpty()) return; if (i.stepX != 0 || i.stepY != 0) { val d = if (i.stepX != 0) i.stepX else -i.stepY; val a = (m.at + d).coerceIn(0, m.items.size - 1); if (a != m.at) { m.at = a; deck.fx("tick", .3f) } }
        val home = m.title.isEmpty(); if (home) { k.text(56f, 92f, "THE WEIGHT", 44f, WHITE, 0, 0f, 3); k.text(56f, 138f, "OF RAIN", 44f, WHITE, 0, 0f, 3); k.line(58f, 156f, 300f, 156f, CYAN, .7f); k.text(56f, 446f, "slide  choose     tap  open     double tap  leave", 16f, DIM) }
        else { if (m.hold || m.title != "") k.plate(40f, 40f, 560f, 404f, if (m.hold) .74f else .6f); k.text(66f, 80f, m.title, 26f, WHITE, 0, 0f, 3); if (m.note.isNotEmpty()) k.text(66f, 106f, m.note, 17f, DIM) }
        val top = if (home) 196f else 128f; val step = if (home) 34f else 50f; val fit = if (home) 7 else 6; val first = (m.at - fit / 2).coerceIn(0, max(0, m.items.size - fit))
        for (n in first until min(m.items.size, first + fit)) { val q = m.items[n]; val y = top + (n - first) * step; val on = n == m.at; val c = if (!q.on) DIM else if (on) CYAN else WHITE
            if (on) { k.line(if (home) 40f else 50f, y - 7f, if (home) 50f else 60f, y - 7f, CYAN) }; k.text(if (home) 58f else 68f, y, q.label, if (on) 22f else 20f, c, 0, 0f, if (on) 1 else 0); if (home) { if (on && q.sub.isNotEmpty()) k.text(60f, 432f, q.sub, 17f, WHITE) } else if (q.sub.isNotEmpty()) k.text(68f, y + 20f, q.sub, 16f, DIM) }
        if (m.items.size > fit) { val h = 300f * fit / m.items.size; k.line(588f, 120f + (300f - h) * first / (m.items.size - fit), 588f, 120f + (300f - h) * first / (m.items.size - fit) + h, CYAN, .5f) }
        if (i.tap) { val q = m.items[m.at]; if (q.on) { deck.fx("yes", .35f); q.go() } else deck.fx("no", .35f) } else if (i.back) { deck.fx("back", .35f); m.back?.invoke() }
    }
    private fun title(k: Ink, dt: Float, i: Intent) {
        card -= dt; val c = chapter ?: return; val a = min(1f, min(card / .6f, (6.5f - card) / .5f)); if (i.tap && card < 5.8f) card = min(card, .4f); if (card <= 0f && next == null) fadeWant = 1f
        if (a > .15f) { k.plate(84f, 146f, 472f, 204f, .62f); val n = script.main.indexOf(c); k.text(320f, 176f, if (c.kind == "side") "OFF THE ROAD" else "CHAPTER ${n + 1}", 17f, CYAN, 1, 0f, 3); k.text(320f, 218f, c.title, if (c.title.length > 18) 30f else 36f, WHITE, 1, 0f, 3); k.text(320f, 250f, c.place, 18f, DIM, 1); k.text(320f, 316f, c.note, 17f, DIM, 1, 440f, 2) }; k.line(320f - 120f * a, 270f, 320f + 120f * a, 270f, CYAN, .6f * a)
    }
    private fun roll(k: Ink, dt: Float) { credits += dt; val y = 470f - credits * 30f; for ((n, s) in CREDITS.withIndex()) { val q = y + n * 34f; if (q in 40f..450f) k.text(320f, floor(q), s.removePrefix("#"), if (s.startsWith("#")) 24f else 18f, if (s.startsWith("#")) WHITE else DIM, 1, 0f, if (s.startsWith("#")) 3 else 0) }; if (y + CREDITS.size * 34f < 0f) { credits = -1f } }
    private fun camera(dt: Float, i: Intent) {
        shotT += dt; val live = act != null && !(act is Steady || act is Tune || act is Route || act is Chorus || act is Plot); val still = fixed && act == null; if (!still) { stage.head = i.basis } else stage.head = LEVEL
        if (live) return; val f = shot ?: return; val u = shotT / shotLen; var c = f(if (u < 1f) ease(u) * .97f else 1f - .03f * exp(-(u - 1f)))
        if (scene.chair) { val w = line?.who; val s = SEATS[w]; glance = approach(glance, if (s != null) atan2(s.x, -s.z + c.eye.z) * .93f else 0f, 1.7f, dt); val d = (c.look - c.eye); val cg = cos(glance); val sg = sin(glance); zoomIn = approach(zoomIn, if (s != null) 1f else 0f, 1.3f, dt); c = c.copy(fov = lerp(c.fov, 27f, zoomIn), look = c.eye + V(d.x * cg - d.z * sg, d.y, d.x * sg + d.z * cg)) }
        from?.let { fromT += dt / 2.4f; if (fromT < 1f) c = mix(it, c, ease(fromT)) else from = null }; stage.cam = c
    }
    private fun az(who: String) = if (scene.chair) SEATS[who]?.let { atan2(it.x, -it.z) } ?: 0f else when (who) { "VAEL" -> -.5f; "MUIR" -> .55f; "ZURI" -> -.8f; "DOC" -> .3f; "SAYER" -> .7f; else -> 0f }

    // ---- the cast
    private fun mood(how: String) = when (how) { "warm" -> floatArrayOf(.45f, .15f, 0f); "soft" -> floatArrayOf(.18f, .35f, 0f); "urgent" -> floatArrayOf(-.1f, .1f, .8f); "dry" -> floatArrayOf(.15f, .55f, .1f); "weak" -> floatArrayOf(-.1f, .3f, .1f); "slow" -> floatArrayOf(.05f, .3f, .1f); else -> floatArrayOf(.06f, .1f, .1f) }
    private fun animate(f: FaceDraw, talk: Boolean, how: String, dt: Float) {
        val l = life.getOrPut(f.who) { FloatArray(6).also { it[0] = 1f + (f.who.hashCode() and 15) * .3f } }; l[0] -= dt; if (l[0] < -.13f) l[0] = 1.8f + ((t * 977f) % 1f) * 3.6f; l[1] += dt; val blink = if (l[0] < 0f) sin((l[0] / -.13f).coerceIn(0f, 1f) * PI.toFloat()) else 0f
        val m = mood(if (talk) how else ""); if (f.who in HOSTS && scene.name == "town") { m[0] = max(m[0], .85f); m[1] = max(m[1], .4f) } // on air, one always smiles
         val mo = if (talk) deck.mouth else 0f; val h = deck.hiss; fun to(k: Int, v: Float, r: Float) { f.w[k] = approach(f.w[k], v, r, dt) }; val beat = sin(l[1] * 7.3f + f.who.length)
        to(0, (mo * (1f - .45f * h)).coerceIn(0f, .95f), 22f); to(1, m[0] + mo * h * .35f, 6f); to(2, mo * (1f - h) * max(0f, beat) * .55f, 14f); f.w[3] = max(blink, if (how == "weak") .25f else 0f); to(4, m[1] + mo * .35f * max(0f, sin(l[1] * 1.7f)), 5f); to(5, m[2], 5f)
        val q = f.who.length * 1.3f; f.turn = V(.03f * sin(l[1] * .8f + q) + mo * .05f * sin(l[1] * 3.1f), .05f * sin(l[1] * .47f + q) + if (talk) .04f * sin(l[1] * 1.9f) else 0f, .03f * sin(l[1] * .61f + q)); val s = floor(l[1] * .9f + q); f.gaze = V(.05f * sin(s * 12.9f), .03f * sin(s * 7.1f), 1f).unit(); f.wet = scene.wet
    }
    private fun cast(dt: Float) {
        out.faces.clear(); val l = line?.takeIf { started }; val here = scene.cast.map { it.who }
        for (a in scene.cast) { val f = faces.getOrPut(a.who) { FaceDraw(a.who) }; val on = l?.who == a.who; val face = if (a.seated) a.home + PI.toFloat() else a.home; val want = if (!a.seated || on) face else face + (if (a.pos.x > 0) 1f else -1f) * .95f; a.yaw = approach(if (a.tilt == 0f) want.also { a.tilt = 1f } else a.yaw, want, 2.4f, dt); animate(f, on, l?.how ?: "", dt); f.holo = 0f; f.yaw = a.yaw; f.m = M4.trs(a.pos, a.yaw, 0f, 0f, a.scale); out.faces += f }
        val who = l?.who; if (who != null && who !in here && who in FACES && reel == null && (act == null || !asking) && act !is Inspect && choice == null && chapter?.kind != "voyage") { if (out.portrait?.who != who) { out.portrait = FaceDraw(who); out.portraitIn = 0f }; quiet = .5f } else quiet -= dt
        out.portrait?.let { animate(it, who == it.who, l?.how ?: "", dt); it.holo = if (l?.how == "radio") 1f else .35f; out.portraitIn = approach(out.portraitIn, if (quiet > 0f && menu == null) 1f else 0f, 8f, dt); if (out.portraitIn < .02f && quiet <= 0f) out.portrait = null }
    }
    private fun say(k: Ink) {
        val l = line ?: return; if (!started || menu != null || !words) return; if (stage.telling) { tell(l, k); return }; val p = out.portrait?.who == l.who; val x = if (p) 218f else 76f; val w = if (p) 372f else 488f; if (l.who !in FACES) { val m = deck.mouth; for (n in 0 until 60) { val a = n * .10472f; val r = 15f + 9f * m * abs(sin(n * 2.7f + t * 9f)); val b = a + .10472f; val r2 = 15f + 9f * m * abs(sin((n + 1) % 60 * 2.7f + t * 9f)); k.line(320f + r * sin(a), 338f - r * cos(a), 320f + r2 * sin(b), 338f - r2 * cos(b), VOICE[l.who] ?: CYAN, .9f) } }
        val rows = ceil(l.text.length * 9.7f / w).toInt(); val y = min(388f, 442f - (rows - 1) * 24f); val c = !p; k.text(if (c) 320f else x, y - 24f, WHO[l.who] ?: l.who, 16f, VOICE[l.who] ?: CYAN, if (c) 1 else 0, 0f, 1); k.text(if (c) 320f else x, y, l.text, 20f, if (asking) AMBER else WHITE, if (c) 1 else 0, w)
    }
    /** Help is shown a sentence at a time along the top, so the task underneath stays in view. */
    private fun tell(l: Line, k: Ink) {
        val parts = SENTENCE.findAll(l.text).map { it.value.trim() }.toList(); var at = (1f - lineLeft / max(lineAll, .1f)).coerceIn(0f, 1f) * l.text.length; val s = parts.firstOrNull { at -= it.length + 1; at < 0f } ?: parts.last()
        k.plate(44f, 14f, 552f, 74f, .8f); k.text(320f, 32f, WHO[l.who] ?: l.who, 16f, VOICE[l.who] ?: CYAN, 1, 0f, 1); k.text(320f, if (s.length > 56) 54f else 64f, s, 19f, WHITE, 1, 530f)
    }
    /** Words that belong to the place, such as a sign on a building. */
    private fun signs(k: Ink) { if (fade < .6f) return; for (g in scene.signs) { val q = stage.project(g.at); if (q[2] > 0f && q[0] in 70f..570f && q[1] in 24f..430f) k.text(floor(q[0]), floor(q[1]), g.text, g.size, g.col, 1, 0f, 1) } }
    private fun news(k: Ink, dt: Float) { if (crawl.isEmpty() || fade < .6f) return; crawlT += dt; val s = crawl[(crawlT / 6f).toInt() % crawl.size]; k.plate(20f, 451f, 600f, 25f, .85f); k.text(32f, 469f, "NEWS", 16f, RED, 0, 0f, 1); k.text(92f, 469f, s.take((crawlT % 6f * 60f).toInt() + 1), 16f, WHITE) }
    /** The channel's own lettering, and how to leave. */
    private fun broadcast(k: Ink) { if (!reelOn) return; tag?.let { t -> if (t.left.isNotEmpty()) k.text(52f, 92f, t.left, 17f, RED, 0, 0f, 1); if (t.right.isNotEmpty()) k.text(588f, 92f, t.right, 17f, WHITE, 2, 0f, 1) }; if (reelT < 7f) k.text(320f, 40f, "double tap  skip     triple tap  menu", 16f, DIM, 1) }
    /** What is in the window. It fades, and leaves you alone with it. */
    private fun label(k: Ink, dt: Float) {
        val s = sight ?: return; sightT += dt; if (fade < .5f || line != null) return
        if (sightT < 11f) { k.plate(38f, 38f, min(588f, max(s.title.length * 14.5f, s.note.length * 8.1f) + 34f), 60f, .6f); k.line(44f, 46f, 44f, 92f, CYAN, .7f); k.text(56f, 62f, s.title, 22f, WHITE, 0, 0f, 3); k.text(56f, 86f, s.note, 16f, WHITE) }
        if (sightT < 7f) k.text(320f, 452f, "sit back and look around     tap  move on", 16f, DIM, 1)
    }
    // read-only windows for the automated player
    fun sightNow() = sight
    fun stageNow() = stage
    fun optionsNow() = choice?.let { reader?.open(it) } ?: emptyList()
    fun pickNow() = pick
    fun caseNow() = if (line == null) case else null
    fun caseAtNow() = caseAt
    fun creditsNow() = credits
    // for the film camera: the title again, and any shot as one slow move with nobody talking
    fun home() = title()
    fun cine(place: String, name: String, a: Float, b: Float, secs: Float) { show(place, name, 0f); val f = scene.shots[name] ?: scene.shots.values.last(); shotT = 0f; shotLen = secs; shot = { _ -> f(lerp(a, b, (shotT / secs).coerceIn(0f, 1f))) } }
    companion object {
        private val SENTENCE = Regex("[^.!?]+[.!?]+")
        val LEVEL = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        private val HOSTS = setOf("DANA", "COLE")
        val FACES = setOf("VAEL", "SAYER", "DOC", "MUIR", "ZURI", "RUTH", "VARGA", "NINE", "ELDER", "PIA", "DANA", "COLE"); val DETOURS = mapOf("yard" to listOf("barge"), "tally" to listOf("house"), "wayport" to listOf("politewar", "nine", "unnamed"))
        val WHO = mapOf("VAEL" to "VAEL, science", "SAYER" to "SAYER, cosmology", "DOC" to "TOLLIVER, surgeon", "MUIR" to "MUIR, engineer", "ZURI" to "ZURI, communications", "RUTH" to "RUTH, Halite Station", "VARGA" to "COMMODORE VARGA", "KEEPER" to "THE KEEPERS", "LISTENER" to "THE LISTENER", "CHOIR" to "THE CHOIR", "CHART" to "THE CHART", "TENDER" to "THE ONES WHO TEND", "ASHE" to "THE ASHE", "ORU" to "THE ORU", "NURSE" to "THE HOUSE", "NINE" to "PASSENGER NINE", "ELDER" to "ELDER", "BARGE" to "THE BARGE", "PIA" to "PIA, on the next roof", "DANA" to "DANA, the evening news", "COLE" to "COLE, the evening news")
        val VOICE = mapOf("VAEL" to 0x7FD7C8, "SAYER" to 0xFFC27A, "DOC" to 0x8FC7FF, "MUIR" to 0xFF9E7A, "ZURI" to 0xF5D36B, "RUTH" to 0xC7D3DA, "VARGA" to 0xE7A0B4, "TENDER" to 0x8CFFB0, "CHOIR" to 0xD59CFF, "KEEPER" to 0xFFB454, "CHART" to 0x9FC2FF, "PIA" to 0xFFD27A, "DANA" to 0xFF8FB0, "COLE" to 0x9DB8FF)
        val NAMES = mapOf("opus" to "The Opus", "town" to "The rooftops", "mine" to "Halite Station", "bridge" to "The bridge", "umbra" to "Object One", "yard" to "Ceres Yard", "yardhall" to "Varga's office", "gate" to "The Saturn gate", "keeper" to "A Keeper", "wayport" to "The Wayport", "choir" to "The Choir", "chart" to "The Chart", "dawn" to "The Second Dawn", "coldhall" to "Berths of the Dawn", "orchard" to "The Orchard", "house" to "The house that keeps", "skiff" to "The skiff", "strata" to "Home, cut open")
        val LOGS = mapOf("redact" to "LOGGED  the survey record was erased", "ice" to "LOGGED  Object One is wrapped water", "varga" to "LOGGED  Varga erased the record", "rail" to "LOGGED  a thread with no end", "heard" to "LOGGED  they heard our relay", "tend" to "LOGGED  the stones belong to the ones who tend", "port" to "LOGGED  one door in the Wayport is always closed", "person" to "LOGGED  the tenders have never met a person", "garden" to "LOGGED  they water worlds before anyone is home", "free" to "LOGGED  the Chart was wrong once", "copy" to "LOGGED  there are two of Ines Varga", "rain" to "LOGGED  they heard rain on a window", "dry" to "LOGGED  home is drying at the edges")
        val CREDITS = listOf("#THE WEIGHT OF RAIN", "", "A sequel to AstraX3Tour", "", "#THE COMPANY OF THE OPUS", "Dr Soren Vael, science", "Caleb Sayer, cosmology", "Amos Tolliver, surgeon", "Alasdair Muir, engineer", "Zuri Adeyemi, communications", "and you, the ambassador", "", "#VOICES", "synthetic, made with Fish Audio", "", "#PIANO", "Salamander Grand by Alexander Holm", "CC BY 3.0", "", "#WORLDS", "Maps by Solar System Scope, CC BY 4.0", "Nebula images: NASA, ESA, STScI", "Roman images: NASA, STScI, Caltech/IPAC", "", "#FACES", "built on MakeHuman, CC0", "", "#WITH THANKS", "to Roddenberry for the bridge,", "to Dick, Asimov and Le Guin for the questions,", "and to whoever first left a window open", "to hear the rain.", "", "", "", "#There was someone in the garden.")
    }
}
