package com.rayneo.weightofrain

import android.media.*
import android.opengl.*
import android.util.Log
import java.io.*
import java.nio.*

/** Records what the game draws, one exact thirtieth of a second at a time. Debug builds only.
 *  The picture goes to the glasses' own video encoder; voices and sounds are kept as separate tracks. */
class Film(private val dir: File, private val audio: Audio, private val paint: Painter, private val list: String, only: Set<String>, private val prepare: (Game) -> Unit, makeGame: (Deck) -> Game) {
    /** Sound only runs while the camera does. Between takes speech takes no time at all. */
    private inner class Boom : Deck {
        var place = ""
        val on get() = ::director.isInitialized && director.rolling != null
        override fun fx(name: String, gain: Float, az: Float, pitch: Float) { if (on) { audio.fx(name, gain, az, pitch); note("fx $name") } }
        override fun tone(f1: Float, g1: Float, f2: Float, g2: Float) { if (on) { audio.f1 = f1; audio.g1 = g1; audio.f2 = f2; audio.g2 = g2 } }
        override fun noise(g: Float) { if (on) audio.loop(audio.static, "static", g) }
        override fun thrust(g: Float, pitch: Float) { if (on) { audio.engine.pitch = pitch; audio.loop(audio.engine, "thrust", g) } }
        override fun music(cue: String) = note("music $cue")
        override fun ambience(name: String) { place = name; if (on) audio.ambience(name) }
        override fun ready(key: String) { if (on) audio.load("voice/$key.ogg") }
        override fun say(key: String, az: Float): Float? { if (!on) return .02f; val d = audio.say(key, az); note("say $d ${game.line?.who} ${game.line?.text}"); return d }
        override fun hush() { if (on) audio.hush() }
        override val speaking get() = on && audio.speaking
        override val mouth get() = if (on) audio.mouth else 0f
        override val hiss get() = if (on) audio.hiss else 0f
        override fun mood(tension: Float, headYaw: Float, music: Float) { audio.headYaw = headYaw }
    }
    private val boom = Boom(); val game: Game = makeGame(boom); private lateinit var director: Director
    private var display = EGL14.EGL_NO_DISPLAY; private var context = EGL14.EGL_NO_CONTEXT; private var window = EGL14.EGL_NO_SURFACE; private lateinit var config: EGLConfig
    private var codec: MediaCodec? = null; private var mux: MediaMuxer? = null; private var track = -1; private var into = EGL14.EGL_NO_SURFACE; private var n = 0; private var log: PrintWriter? = null
    private val voice = FloatArray(1600 * 2); private val fx = FloatArray(1600 * 2); private var wavs = emptyList<BufferedOutputStream>(); private val bytes = ByteBuffer.allocate(1600 * 4).order(ByteOrder.LITTLE_ENDIAN); private var began = 0L
    var done = false; private set
    init { dir.mkdirs(); director = Director(list, game, only); director.action = ::action; director.cut = { t, s -> cut(t, s) }; audio.film = true; audio.stop() }
    fun note(s: String) { log?.println("$n $s") }
    private fun rig() {
        display = EGL14.eglGetCurrentDisplay(); context = EGL14.eglGetCurrentContext(); window = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW); val id = IntArray(1); EGL14.eglQueryContext(display, context, EGL14.EGL_CONFIG_ID, id, 0); val c = arrayOfNulls<EGLConfig>(1); val k = IntArray(1)
        EGL14.eglChooseConfig(display, intArrayOf(EGL14.EGL_CONFIG_ID, id[0], EGL14.EGL_NONE), 0, c, 0, 1, k, 0); config = c[0]!!; paint.camera(W, H); paint.gain = 1.9f; EGL14.eglSwapInterval(display, 0)
    }
    private fun action(t: Take) {
        began = System.nanoTime(); audio.silence(); audio.ambience(boom.place); n = 0; log = PrintWriter(File(dir, "${t.name}.txt")); note("scene ${game.scene.name}")
        val f = MediaFormat.createVideoFormat("video/hevc", W, H).apply { setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface); setInteger(MediaFormat.KEY_BIT_RATE, 90_000_000); setInteger(MediaFormat.KEY_FRAME_RATE, 30); setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1); setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709); setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED); setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO) }
        codec = MediaCodec.createEncoderByType("video/hevc").apply { configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); into = EGL14.eglCreateWindowSurface(display, config, createInputSurface(), intArrayOf(EGL14.EGL_NONE), 0); start() }
        mux = MediaMuxer(File(dir, "${t.name}.part").path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4); track = -1
        wavs = listOf("voice", "fx").map { BufferedOutputStream(FileOutputStream(File(dir, "${t.name}.$it.pcm")), 1 shl 16) }
        prepare(game); repeat(6) { paint.draw(game.out, .6f) } // let the iris settle before the first picture
    }
    private fun cut(t: Take, secs: Float) {
        codec!!.signalEndOfInputStream(); drain(true); codec!!.stop(); codec!!.release(); codec = null; mux!!.stop(); mux!!.release(); EGL14.eglMakeCurrent(display, window, window, context); EGL14.eglDestroySurface(display, into); wavs.forEach { it.close() }; note("end"); log?.close(); log = null
        File(dir, "${t.name}.part").renameTo(File(dir, "${t.name}.mp4")); Log.i("Rain", "TAKE ${t.name} %.1f s, %.0f ms a frame, ${director.left} left".format(secs, (System.nanoTime() - began) / 1e6 / maxOf(n, 1)))
    }
    private fun drain(end: Boolean) {
        val c = codec!!; val i = MediaCodec.BufferInfo()
        while (true) { val o = c.dequeueOutputBuffer(i, if (end) 20_000 else 0); if (o == MediaCodec.INFO_TRY_AGAIN_LATER) { if (!end) return } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux!!.addTrack(c.outputFormat); mux!!.start() } else if (o >= 0) {
            if (i.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && i.size > 0) mux!!.writeSampleData(track, c.getOutputBuffer(o)!!, i); c.releaseOutputBuffer(o, false); if (i.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return } }
    }
    private fun wav(o: OutputStream, f: FloatArray) { bytes.clear(); for (x in f) bytes.putShort((x * 26000f).toInt().coerceIn(-32768, 32767).toShort()); o.write(bytes.array(), 0, f.size * 2) }
    private var shown = ""
    /** Called once for every refresh of the glasses. */
    fun step() {
        if (display == EGL14.EGL_NO_DISPLAY) rig(); if (done) return; val until = System.nanoTime() + 60_000_000L
        do {
            if (!director.step(1f / 30)) { done = true; Log.i("Rain", "FILM WRAPPED, missed ${director.missed}"); return }
            if (director.rolling == null || codec == null) continue
            val now = "${game.scene.name} ${game.act?.spec?.id} ${game.choice?.id}"; if (now != shown) { shown = now; note("at $now") }
            if (director.clean) game.out.ink.clear()
            EGL14.eglMakeCurrent(display, into, into, context); paint.draw(game.out, 1f / 30); EGLExt.eglPresentationTimeANDROID(display, into, n * 1_000_000_000L / 30); EGL14.eglSwapBuffers(display, into); drain(false); EGL14.eglMakeCurrent(display, window, window, context)
            audio.reel(1600, voice, fx); wav(wavs[0], voice); wav(wavs[1], fx); n++; return
        } while (System.nanoTime() < until)
    }
    companion object { const val W = 3440; const val H = 1440 }
}
