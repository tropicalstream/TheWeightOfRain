package com.rayneo.weightofrain

import android.content.res.AssetManager
import android.graphics.SurfaceTexture
import android.media.*
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.util.Log
import android.view.Surface
import java.util.concurrent.atomic.AtomicInteger

/** Shows one silent film from the assets, in step with the game's clock: when that stops, so does the picture.
 *  Everything but the decoding thread runs where the game is drawn. */
class Projector(private val assets: AssetManager) {
    private inner class Run(val film: String, val screen: SurfaceTexture) : Thread("projector") {
        @Volatile var alive = true; @Volatile var broken = false; @Volatile var ended = false; @Volatile var clock = 0f; @Volatile var reached = 0f
        val fresh = AtomicInteger(); val began = System.nanoTime(); var seen = false
        override fun run() {
            var c: MediaCodec? = null; val x = MediaExtractor(); val s = Surface(screen)
            try {
                assets.openFd("film/$film.mp4").use { x.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                val k = (0 until x.trackCount).first { x.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }; x.selectTrack(k); val f = x.getTrackFormat(k)
                c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!); c.configure(f, s, null, 0); c.start()
                val info = MediaCodec.BufferInfo(); var fed = false; var shown = false
                while (alive && !ended) {
                    if (!fed) { val b = c.dequeueInputBuffer(2000); if (b >= 0) { val n = x.readSampleData(c.getInputBuffer(b)!!, 0); if (n < 0) { c.queueInputBuffer(b, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { c.queueInputBuffer(b, 0, n, x.sampleTime, 0); x.advance() } } }
                    val o = c.dequeueOutputBuffer(info, 4000); if (o < 0) continue
                    val at = info.presentationTimeUs / 1e6f; while (alive && shown && at > clock + .008f) sleep(2)
                    val draw = info.size > 0 && (!shown || at > clock - .12f); c.releaseOutputBuffer(o, draw); if (draw) shown = true; reached = at
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) ended = true
                }
            } catch (e: Exception) { if (alive) { Log.w("Rain", "The film $film stopped: $e"); broken = true } }
            finally { try { c?.release() } catch (_: Exception) {}; x.release(); s.release() }
        }
    }
    private var run: Run? = null; var tex = 0; private set
    val matrix = FloatArray(16)
    /** False if there is no such film. */
    fun open(name: String): Boolean {
        close(); try { assets.openFd("film/$name.mp4").close() } catch (e: java.io.IOException) { Log.w("Rain", "No film $name"); return false }
        val t = IntArray(1); glGenTextures(1, t, 0); tex = t[0]; glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        for (q in listOf(GL_TEXTURE_MIN_FILTER to GL_LINEAR, GL_TEXTURE_MAG_FILTER to GL_LINEAR, GL_TEXTURE_WRAP_S to GL_CLAMP_TO_EDGE, GL_TEXTURE_WRAP_T to GL_CLAMP_TO_EDGE)) glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, q.first, q.second)
        val r = Run(name, SurfaceTexture(tex)); r.screen.setOnFrameAvailableListener { r.fresh.incrementAndGet() }; run = r; r.start(); return true
    }
    /** 1 while there is a picture, 0 while the first is on its way, -1 if it cannot go on. */
    fun roll(t: Float): Int {
        val r = run ?: return -1; r.clock = t
        if (r.fresh.getAndSet(0) > 0) { r.screen.updateTexImage(); r.screen.getTransformMatrix(matrix); r.seen = true }
        return if (r.broken || !r.seen && System.nanoTime() - r.began > 4_000_000_000L || r.seen && !r.ended && t - r.reached > 3f) -1 else if (r.seen) 1 else 0
    }
    fun close() { val r = run ?: return; run = null; r.alive = false; r.join(800); r.screen.release(); glDeleteTextures(1, intArrayOf(tex), 0); tex = 0 }
    /** The drawing surface was lost, and the texture with it. */
    fun lost() { val r = run ?: return; r.broken = true; r.alive = false; tex = 0 }
}
