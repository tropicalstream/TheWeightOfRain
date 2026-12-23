package com.rayneo.weightofrain

import android.content.Context
import android.content.res.AssetManager
import android.media.*
import android.os.Process
import android.util.Log
import java.util.concurrent.*
import kotlin.math.*

class Pcm(val data: ShortArray, val channels: Int, val rate: Int) { val frames = data.size / channels; val secs = frames.toFloat() / rate
    /** Leans the last 30 ms toward the first sample, so a loop joins without a click. */
    fun joined(): Pcm { val k = min(frames - 1, rate * 3 / 100); if (k < 2) return this; for (c in 0 until channels) { val gap = data[c] - data[(frames - 1) * channels + c]; for (i in 1..k) { val q = (frames - 1 - k + i) * channels + c; val e = i.toFloat() / k; data[q] = (data[q] + gap * e * e).toInt().coerceIn(-32768, 32767).toShort() } }; return this }
}

/** A small spatial mixer. One thread, one output, no allocation while it plays. Head pose moves the
 *  pan and the inter-ear delay, so a crew member's voice stays at their station when you turn. */
class Audio(context: Context) {
    private val assets: AssetManager = context.assets
    private val manager = context.getSystemService(AudioManager::class.java)
    private val pool = Executors.newFixedThreadPool(2) { r -> Thread(r, "decode").apply { priority = 3 } }
    private val cache = object : LinkedHashMap<String, Future<Pcm?>>(32, .75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Future<Pcm?>>) = size > 44 }

    inner class Strip(val loop: Boolean) {
        @Volatile var pcm: Pcm? = null; @Volatile var pos = 0.0; @Volatile var target = 0f; @Volatile var az = 0f; @Volatile var spatial = false; @Volatile var pitch = 1f
        var gain = 0f; private val delay = FloatArray(64); private var w = 0; private var sh = 0f
        @Volatile var rate = 2.5f
        fun mix(out: FloatArray, n: Int, duck: Float) {
            val p = pcm ?: return
            val step = p.rate.toDouble() / RATE * pitch; val s = sin(az); val st = p.channels == 2; val d = p.data
            val l = if (spatial) .72f - .42f * s else .7f; val r = if (spatial) .72f + .42f * s else .7f
            val itd = if (spatial) (abs(s) * 30).toInt() else 0; val shade = if (spatial) .28f * abs(s) else 0f
            val k = 1f - exp(-rate / RATE)
            for (i in 0 until n) {
                gain += (target * duck - gain) * k
                var f = pos.toInt(); if (f >= p.frames - 1) { if (loop) { pos -= (p.frames - 1).toDouble(); f = pos.toInt().coerceIn(0, p.frames - 2) } else { pcm = null; return } }
                val a = (pos - f).toFloat(); pos += step
                if (st) {
                    out[i * 2] += (d[f * 2] * (1 - a) + d[f * 2 + 2] * a) * gain * 3.05e-5f; out[i * 2 + 1] += (d[f * 2 + 1] * (1 - a) + d[f * 2 + 3] * a) * gain * 3.05e-5f
                } else {
                    val x = (d[f] * (1 - a) + d[f + 1] * a) * gain * 3.05e-5f; delay[w and 63] = x; val y = delay[(w - itd) and 63]; w++
                    sh += (y - sh) * (1f - shade * 2.2f); val far = if (itd > 0) sh else x
                    if (s >= 0) { out[i * 2] += far * l; out[i * 2 + 1] += x * r } else { out[i * 2] += x * l; out[i * 2 + 1] += far * r }
                }
            }
        }
        fun stop() { target = 0f; pcm = null; gain = 0f }
    }
    private val bed = arrayOf(Strip(true), Strip(true)); private val drive = arrayOf(Strip(true), Strip(true)); private var side = 0; private var cue = ""
    private val ambient = arrayOf(Strip(true), Strip(true)); private var aside = 0; private var place = ""
    val engine = Strip(true); val static = Strip(true)
    private val voice = Strip(false).apply { spatial = true; rate = 300f }
    private val shots = Array(8) { Strip(false).apply { rate = 4000f; spatial = true } }; private var nextShot = 0
    // two pure oscillators for tuning and singing
    @Volatile var f1 = 440f; @Volatile var g1 = 0f; @Volatile var f2 = 440f; @Volatile var g2 = 0f; private var p1 = 0.0; private var p2 = 0.0; private var a1 = 0f; private var a2 = 0f; private var q1 = 440f; private var q2 = 440f
    @Volatile var headYaw = 0f; @Volatile var tension = 0f; @Volatile var musicLevel = 1f; @Volatile private var level = 0f; @Volatile private var bright = 0f
    @Volatile private var run = false; private var thread: Thread? = null; private var voiceAz = 0f
    val mouth get() = level; val hiss get() = bright
    val speaking get() = voice.pcm != null
    val voiceLeft: Float get() = voice.pcm?.let { (it.frames - voice.pos).toFloat() / it.rate } ?: 0f
    val silent get() = manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(ATTR).setOnAudioFocusChangeListener { lost = it < 0 && it != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK }.build()
    @Volatile var lost = false; private set

    init { for (f in listOf("tick", "yes", "no", "back", "lock", "scan", "trace")) load("fx/$f.ogg") }
    fun load(path: String): Future<Pcm?> = synchronized(cache) { cache.getOrPut(path) { pool.submit(Callable { decode(path).let { if (path.endsWith("_loop.ogg")) it?.joined() else it } }) } }
    private fun decode(path: String): Pcm? = try {
        assets.openFd(path).use { fd ->
            val x = MediaExtractor(); x.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length); x.selectTrack(0); val f = x.getTrackFormat(0)
            val ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT); val rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!); c.configure(f, null, null, 0); c.start()
            var out = ShortArray(((f.getLong(MediaFormat.KEY_DURATION) / 1e6 + .3) * rate * ch).toInt() + 4096); var n = 0; val info = MediaCodec.BufferInfo(); var fed = false
            while (true) {
                if (!fed) { val b = c.dequeueInputBuffer(4000); if (b >= 0) { val s = x.readSampleData(c.getInputBuffer(b)!!, 0); if (s < 0) { c.queueInputBuffer(b, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { c.queueInputBuffer(b, 0, s, x.sampleTime, 0); x.advance() } } }
                val o = c.dequeueOutputBuffer(info, 4000)
                if (o >= 0) { val sb = c.getOutputBuffer(o)!!.asShortBuffer(); val k = info.size / 2; if (n + k > out.size) out = out.copyOf(max(out.size * 3 / 2, n + k)); sb.get(out, n, k); n += k; c.releaseOutputBuffer(o, false); if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break }
            }
            c.stop(); c.release(); x.release(); Pcm(out.copyOf(n), ch, rate)
        }
    } catch (e: Exception) { Log.w("Rain", "No audio for $path: $e"); null }

    fun music(name: String) {
        if (name == cue) return; cue = name; val old = side; side = 1 - side; val s = side; bed[old].target = 0f; drive[old].target = 0f; bed[old].rate = .7f; drive[old].rate = .7f
        pool.execute { val b = decode("music/${name}_bed.ogg")?.joined(); val d = decode("music/${name}_drive.ogg")?.joined(); if (cue == name) { bed[s].stop(); drive[s].stop(); bed[s].pos = 0.0; drive[s].pos = 0.0; bed[s].rate = .9f; drive[s].rate = 1.1f; bed[s].pcm = b; drive[s].pcm = d } }
    }
    fun ambience(name: String) { if (name == place) return; place = name; ambient[aside].target = 0f; aside = 1 - aside; val s = ambient[aside]; s.stop(); if (name.isEmpty()) return; if (film) { s.pcm = load("fx/${name}_loop.ogg").get(); s.pos = 0.0; s.target = .34f; return }; pool.execute { val p = load("fx/${name}_loop.ogg").get(); if (place == name) { s.pos = 0.0; s.pcm = p; s.target = .34f } } }
    fun loop(s: Strip, name: String, gain: Float) { if (s.pcm == null && gain > 0f) { val f = load("fx/${name}_loop.ogg"); if (film || f.isDone) s.pcm = f.get() }; s.target = gain }
    fun fx(name: String, gain: Float = .6f, az: Float = 0f, pitch: Float = 1f) { val f = load("fx/$name.ogg"); val s = shots[nextShot]; nextShot = (nextShot + 1) % shots.size; val go = { p: Pcm? -> s.stop(); s.pos = 0.0; s.az = az; s.pitch = pitch; s.target = gain; s.gain = gain; s.pcm = p }; if (film || f.isDone) go(f.get()) else pool.execute { go(f.get()) } }
    /** True once the line is decoded and has started. A missing file never blocks the story. */
    fun say(key: String, az: Float): Float? { val f = load("voice/$key.ogg"); if (!film && !f.isDone) return null; val p = f.get() ?: return 0f; voice.stop(); voiceAz = az; voice.pos = 0.0; voice.target = 1f; voice.gain = 1f; voice.pcm = p; return p.secs }
    fun hush() = voice.stop()
    /** While held, the voice waits at the word it had reached. */
    @Volatile var held = false
    fun quietTools() { g1 = 0f; g2 = 0f; static.target = 0f; engine.target = 0f }

    fun start() {
        if (run) return; run = true; lost = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_FAILED
        thread = Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO); play() }, "mixer").apply { start() }
    }
    fun stop() { run = false; thread?.join(600); thread = null; manager.abandonAudioFocusRequest(focus) }
    private var duck = 1f; private var lpv = 0f
    /** Mixes one block. The voice, the score and the sounds may share a buffer or, for the film, keep one each. */
    private fun block(v: FloatArray, m: FloatArray, x: FloatArray, n: Int) {
        val talking = voice.pcm != null && !held; duck += ((if (talking) .50f else 1f) - duck) * .05f; val ml = musicLevel * .85f
        bed[side].target = .62f * ml; drive[side].target = .60f * tension * ml
        voice.az = voiceAz - headYaw; if (!held) voice.mix(v, n, 1f); var e = 0f; var h = 0f
        for (i in 0 until n) { val q = (v[i * 2] + v[i * 2 + 1]) * .5f; e += q * q; lpv += (q - lpv) * .22f; h += (q - lpv) * (q - lpv) }
        level += (min(1f, sqrt(e / n) * 5.5f) - level) * .45f; bright += (min(1f, h / (e + 1e-5f)) - bright) * .3f
        for (s in bed) s.mix(m, n, duck); for (s in drive) s.mix(m, n, duck); for (s in ambient) s.mix(x, n, .6f + .4f * duck); engine.mix(x, n, duck); static.mix(x, n, 1f); for (s in shots) s.mix(x, n, 1f)
        for (i in 0 until n) {
            a1 += (g1 - a1) * .002f; a2 += (g2 - a2) * .002f; q1 += (f1 - q1) * .004f; q2 += (f2 - q2) * .004f
            if (a1 > 1e-4f || a2 > 1e-4f) { p1 += q1 / RATE; p2 += q2 / RATE; val q = tone(p1) * a1 + tone(p2) * a2; x[i * 2] += q; x[i * 2 + 1] += q }
        }
    }
    /** For the film: sound is made a picture at a time, in step with it, so nothing can drift. */
    @Volatile var film = false; private val part = Array(3) { FloatArray(1024) }
    fun reel(frames: Int, voiceOut: FloatArray, fxOut: FloatArray) { var at = 0; while (at < frames) { val n = min(400, frames - at); part.forEach { it.fill(0f) }; block(part[0], part[1], part[2], n); System.arraycopy(part[0], 0, voiceOut, at * 2, n * 2); System.arraycopy(part[2], 0, fxOut, at * 2, n * 2); at += n } }
    fun silence() { hush(); quietTools(); a1 = 0f; a2 = 0f; engine.stop(); static.stop(); ambient.forEach { it.stop() }; shots.forEach { it.stop() }; place = ""; duck = 1f }
    private fun play() {
        val n = 512; val buf = FloatArray(n * 2)
        val t = AudioTrack.Builder().setAudioAttributes(ATTR).setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes(n * 8 * 6).build()
        t.play()
        while (run) { buf.fill(0f); block(buf, buf, buf, n); for (i in 0 until n * 2) buf[i] = soft(buf[i]); t.write(buf, 0, n * 2, AudioTrack.WRITE_BLOCKING) }
        t.pause(); t.flush(); t.release()
    }
    private fun tone(p: Double): Float { val x = (p % 1.0 * 2 * PI).toFloat(); return sin(x) + .35f * sin(2 * x) + .15f * sin(3 * x) }
    private fun soft(x: Float) = if (abs(x) < .6f) x else sign(x) * (.6f + .4f * tanh((abs(x) - .6f) / .4f))
    companion object { const val RATE = 48000; val ATTR: AudioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build() }
}
