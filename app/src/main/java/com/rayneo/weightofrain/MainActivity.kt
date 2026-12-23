package com.rayneo.weightofrain

import android.app.Activity
import android.app.Application
import android.content.Intent as Launch
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.util.Log
import android.view.*
import com.ffalcon.mercury.android.sdk.MercurySDK
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class RainApp : Application() { override fun onCreate() { super.onCreate(); MercurySDK.init(this) } }

/** The glasses are one 1280 x 480 screen: left eye, then right eye. */
class MainActivity : Activity(), GLSurfaceView.Renderer {
    private lateinit var view: GLSurfaceView; private lateinit var audio: Audio; private lateinit var head: Head; private val temple = Temple(); private lateinit var paint: Painter; private lateinit var game: Game; private var film: Film? = null; private lateinit var projector: Projector
    private val intentNow = Intent(); private var last = 0L; private var frames = 0; private var since = 0L; private var worst = 0L; private var busy = 0L; @Volatile private var order: Launch? = null

    private inner class Desk : Deck {
        override fun fx(name: String, gain: Float, az: Float, pitch: Float) = audio.fx(name, gain, az, pitch)
        override fun tone(f1: Float, g1: Float, f2: Float, g2: Float) { audio.f1 = f1; audio.g1 = g1; audio.f2 = f2; audio.g2 = g2 }
        override fun noise(g: Float) = audio.loop(audio.static, "static", g)
        override fun thrust(g: Float, pitch: Float) { audio.engine.pitch = pitch; audio.loop(audio.engine, "thrust", g) }
        override fun music(cue: String) = audio.music(cue)
        override fun ambience(name: String) = audio.ambience(name)
        override fun ready(key: String) { audio.load("voice/$key.ogg") }
        override fun say(key: String, az: Float) = audio.say(key, az)
        override fun hush() = audio.hush()
        override fun reel(name: String) = paint.canShow() && projector.open(name)
        override fun roll(t: Float) = projector.roll(t)
        override fun unthread() = projector.close()
        override fun hold(on: Boolean) { audio.held = on }
        override val speaking get() = audio.speaking
        override val mouth get() = audio.mouth
        override val hiss get() = audio.hiss
        override fun mood(tension: Float, headYaw: Float, music: Float) { audio.tension += (tension - audio.tension) * .02f; audio.headYaw = headYaw; audio.musicLevel = music }
    }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        audio = Audio(this); head = Head(this); paint = Painter(assets); projector = Projector(assets); val prefs = getSharedPreferences("rain", MODE_PRIVATE)
        game = Game(paint::read, paint::model, Desk(), object : Store { override fun get(k: String) = prefs.getString(k, null); override fun put(k: String, v: String) = prefs.edit().putString(k, v).apply() })
        game.prepare = paint::prepare; game.centre = { head.pose.recentre() }; game.quit = { runOnUiThread { moveTaskToBack(true) } }; game.settings = { temple.invert = it.invert }; temple.invert = game.invert; order = intent
        view = GLSurfaceView(this).apply { setEGLContextClientVersion(3); setEGLConfigChooser(8, 8, 8, if (BuildConfig.DEBUG && intent.hasExtra("film")) 8 else 0, 0, 0); preserveEGLContextOnPause = true; setRenderer(this@MainActivity); isSoundEffectsEnabled = false }; setContentView(view)
    }
    override fun onNewIntent(i: Launch) { super.onNewIntent(i); order = i }
    override fun onResume() { super.onResume(); if (film == null) audio.start(); head.start(); last = 0L; view.onResume() }
    override fun onPause() { view.onPause(); head.stop(); audio.stop(); super.onPause() }
    override fun onWindowFocusChanged(f: Boolean) { super.onWindowFocusChanged(f); if (f) @Suppress("DEPRECATION") { window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION } }
    override fun dispatchTouchEvent(e: MotionEvent) = temple.touch(e)
    override fun dispatchGenericMotionEvent(e: MotionEvent) = if (e.actionMasked in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)) temple.touch(e) else super.dispatchGenericMotionEvent(e)
    override fun dispatchKeyEvent(e: KeyEvent) = temple.key(e) || super.dispatchKeyEvent(e)

    override fun onSurfaceCreated(gl: GL10?, c: EGLConfig?) { try { projector.lost(); paint.create(); paint.prepare(game.scene) } catch (e: Exception) { Log.e("Rain", "Renderer could not start", e); throw e } }
    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) = paint.size(w, h)
    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime(); val dt = if (last == 0L) .016f else ((now - last) / 1e9f).coerceIn(.001f, .05f); worst = maxOf(worst, if (last == 0L) 0 else now - last); last = now; order?.let { order = null; if (BuildConfig.DEBUG) orders(it) }; film?.let { it.step(); return }
        temple.drain(intentNow); head.drain(intentNow, dt); game.frame(dt, intentNow); if (game.out.reel) paint.reel(game.out, projector.tex, projector.matrix, dt) else paint.draw(game.out, dt); busy += System.nanoTime() - now; frames++
        if (now - since > 2_500_000_000L) { if (since > 0) Log.i("Rain", "%s %.1f fps, worst %.0f ms, cpu %.1f ms, %d k triangles".format(if (game.out.reel) "film" else game.scene.name, frames / ((now - since) / 1e9), worst / 1e6, busy / 1e6 / frames, paint.drawn / 1000)); since = now; frames = 0; worst = 0; busy = 0 }
    }
    /** Debug builds can be sent straight to any scene: --es scene hole --es shot horizon --ef at 0.5, or --es chapter umbra --es act core, or --es head 0.1,0,0 */
    private fun orders(i: Launch) {
        i.getStringExtra("knobs")?.let { paint.knobs = it }
        i.getStringExtra("head")?.let { h -> head.fake = if (h == "off") null else h.split(',').map { it.toFloat() }.toFloatArray() }
        if (i.hasExtra("learn")) game.rec.seen += Codex(assets.open("codex.txt").bufferedReader().readText()).parts.keys
        i.getStringExtra("film")?.let { only -> val dir = java.io.File(getExternalFilesDir(null), "film"); film = Film(dir, audio, paint, java.io.File(filesDir, "shots.txt").readText(), only.split(',').filter { it.isNotEmpty() && it != "all" }.toSet(), { paint.prepare(it.scene) }) { d -> Game(paint::read, paint::model, d, object : Store { val m = HashMap<String, String>(); override fun get(k: String) = m[k]; override fun put(k: String, v: String) { m[k] = v } }).also { it.prepare = paint::prepare } }; return }
        i.getStringExtra("scene")?.let { game.show(it, i.getStringExtra("shot"), i.getFloatExtra("at", 1f)) }
        i.getStringExtra("chapter")?.let { game.jump(it, i.getStringExtra("act")) }
    }
}
