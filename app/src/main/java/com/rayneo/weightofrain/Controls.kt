package com.rayneo.weightofrain

import android.content.Context
import android.hardware.*
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*

/** One frame of intent, in radians and pad widths. Filled on the GL thread. */
class Intent {
    var yaw = 0f; var pitch = 0f; var roll = 0f      // head relative to centre: right, up and clockwise are positive
    var shake = 0f                                   // smoothed angular speed, rad/s: how steady the head is
    var slide = 0f; var lift = 0f                    // finger travel this frame. A full pad stroke is about 1
    var stepX = 0; var stepY = 0                     // notched travel, for lists
    var tap = false; var back = false; var centre = false; var nod = false; var refuse = false; var ask = false
    var basis = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
}

enum class Tap { ONE, TWO, THREE, ASK }

/** Right pad: slide, tap. Left pad: only a single tap, because the system owns its other gestures.
 *  One firm click can arrive as a touch and a key together, so taps from the two paths are merged. */
class Temple {
    val taps = ConcurrentLinkedQueue<Tap>()
    @Volatile var invert = false
    private var x0 = 0f; private var y0 = 0f; private var lx = 0f; private var ly = 0f; private var t0 = 0L; private var moved = false
    private var axis = 0
    private var dx = 0f; private var dy = 0f
    private var lastTap = 0L; private var lastSource = 0; private var streak = 0; private var leftAt = 0L; private var leftX = 0f
    private fun left(name: String?) = name?.contains("cyttsp6", true) == true

    fun touch(e: MotionEvent): Boolean {
        val now = e.eventTime
        if (left(e.device?.name)) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { leftAt = now; leftX = e.x }
                MotionEvent.ACTION_UP -> if (now - leftAt < 300 && abs(e.x - leftX) < 60) taps += Tap.ASK
            }
            return true
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; lx = x0; ly = y0; t0 = now; moved = false; axis = 0 }
            MotionEvent.ACTION_MOVE -> {
                if (!moved && max(abs(e.x - x0), abs(e.y - y0) * 1.6f) > 34f) { moved = true; axis = if (abs(e.x - x0) >= abs(e.y - y0) * 1.6f) 1 else 2; lx = e.x; ly = e.y }
                if (moved) synchronized(this) { if (axis == 1) dx += (e.x - lx) / 900f else dy -= (e.y - ly) / 380f }
                lx = e.x; ly = e.y
            }
            MotionEvent.ACTION_UP -> if (!moved && now - t0 < 420) tapped(1, now)
        }
        return true
    }
    fun key(e: KeyEvent): Boolean {
        if (left(e.device?.name)) return e.keyCode !in setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        val hit = e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0
        when (e.keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_NUMPAD_ENTER -> if (hit) tapped(2, e.eventTime)
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> if (hit && e.eventTime - lastTap > 500) taps += Tap.TWO
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (hit) push(.25f, 0f); KeyEvent.KEYCODE_DPAD_LEFT -> if (hit) push(-.25f, 0f)
            KeyEvent.KEYCODE_DPAD_UP -> if (hit) push(0f, .25f); KeyEvent.KEYCODE_DPAD_DOWN -> if (hit) push(0f, -.25f)
            in MEDIA -> Unit
            else -> return false
        }
        return true
    }
    fun push(x: Float, y: Float) = synchronized(this) { dx += x; dy += y }
    private fun tapped(source: Int, now: Long) {
        if (now - lastTap < (if (source != lastSource) 250 else 40)) return
        lastTap = now; lastSource = source; synchronized(this) { streak++ }
    }
    /** Called each frame. Holds a tap back just long enough to see whether another follows. */
    fun drain(i: Intent) {
        synchronized(this) {
            val s = if (invert) -1 else 1
            i.slide = dx * s; i.lift = dy; dx = 0f; dy = 0f
            if (streak > 0 && (streak >= 3 || SystemClock.uptimeMillis() - lastTap > 270)) { taps += when (streak) { 1 -> Tap.ONE; 2 -> Tap.TWO; else -> Tap.THREE }; streak = 0 }
        }
        i.tap = false; i.back = false; i.centre = false; i.ask = false
        when (taps.poll()) { Tap.ONE -> i.tap = true; Tap.TWO -> i.back = true; Tap.THREE -> i.centre = true; Tap.ASK -> i.ask = true; null -> Unit }
        ax += i.slide; ay += i.lift; i.stepX = 0; i.stepY = 0
        if (abs(ax) > .16f) { i.stepX = sign(ax).toInt(); ax = 0f }
        if (abs(ay) > .22f) { i.stepY = sign(ay).toInt(); ay = 0f }
        if (i.slide == 0f && i.lift == 0f) { ax *= .97f; ay *= .97f }
    }
    private var ax = 0f; private var ay = 0f
    companion object { val MEDIA = setOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE) }
}

/** Orientation maths, kept free of Android so it can be tested. Matrices are row-major device-to-world. */
class HeadPose {
    private val anchor = FloatArray(9); private val now = FloatArray(9); private var ready = false
    val rel = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)      // column-major view-to-launch basis
    var yaw = 0f; private set
    var pitch = 0f; private set
    var roll = 0f; private set
    fun sample(m: FloatArray) { if (m.any { !it.isFinite() }) return; m.copyInto(now); if (!ready) recentre(); solve() }
    fun recentre() { now.copyInto(anchor); ready = true; solve() }
    fun fake(y: Float, p: Float, r: Float) {
        val cy = cos(y); val sy = sin(y); val cp = cos(p); val sp = sin(p); val cr = cos(r); val sr = sin(r)
        // right, up, back columns for a head turned right by y, up by p, tilted clockwise by r
        val f = floatArrayOf(sy * cp, sp, -cy * cp); val rt = floatArrayOf(cy, 0f, sy)
        val up = floatArrayOf(-sy * sp, cp, cy * sp)
        for (k in 0..2) { rel[k] = rt[k] * cr - up[k] * sr; rel[3 + k] = up[k] * cr + rt[k] * sr; rel[6 + k] = -f[k] }
        angles()
    }
    private fun solve() {
        if (!ready) return
        for (c in 0..2) for (r in 0..2) rel[c * 3 + r] = anchor[r] * now[c] + anchor[r + 3] * now[c + 3] + anchor[r + 6] * now[c + 6]
        angles()
    }
    private fun angles() {
        yaw = atan2(-rel[6], rel[8]); pitch = asin((-rel[7]).coerceIn(-1f, 1f)); roll = atan2(-rel[1], rel[4])
    }
}

/** Yes and no, read from the head. A nod is two quick pitch reversals and a shake is three yaw reversals. */
class Gestures {
    private var t = 0f; private val flips = Array(2) { ArrayDeque<Float>() }; private val dir = IntArray(2); private var quiet = 0f
    var nod = false; private set
    var refuse = false; private set
    fun step(dt: Float, yawRate: Float, pitchRate: Float) {
        t += dt; quiet -= dt; nod = false; refuse = false
        val r = floatArrayOf(yawRate, pitchRate)
        for (a in 0..1) {
            val d = if (r[a] > GATE) 1 else if (r[a] < -GATE) -1 else 0
            if (d != 0 && d != dir[a]) { dir[a] = d; flips[a].addLast(t) }
            while (flips[a].isNotEmpty() && t - flips[a].first() > .95f) flips[a].removeFirst()
            if (flips[a].isEmpty()) dir[a] = 0
        }
        if (quiet > 0f) return
        if (flips[1].size >= 3 && flips[0].size <= 1) { nod = true; clear() } else if (flips[0].size >= 4 && flips[1].size <= 1) { refuse = true; clear() }
    }
    private fun clear() { flips.forEach { it.clear() }; dir.fill(0); quiet = 1.1f }
    companion object { const val GATE = .55f }
}

class Head(context: Context) : SensorEventListener {
    private val sm = context.getSystemService(SensorManager::class.java)
    private val rot = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val latest = FloatArray(9); private val g = FloatArray(3); private var fresh = false
    val pose = HeadPose(); val gestures = Gestures()
    @Volatile var fake: FloatArray? = null
    @Volatile var fixed = false
    private var speed = 0f; private var py = 0f; private var pp = 0f
    fun start() { rot?.let { sm.registerListener(this, it, 8000) }; gyro?.let { sm.registerListener(this, it, 8000) } }
    fun stop() = sm.unregisterListener(this)
    override fun onSensorChanged(e: SensorEvent) = synchronized(this) {
        if (e.sensor.type == Sensor.TYPE_GYROSCOPE) { g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2] }
        else { SensorManager.getRotationMatrixFromVector(latest, e.values); fresh = true }
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
    fun drain(i: Intent, dt: Float) {
        val f = fake
        if (f != null) pose.fake(f[0], f[1], f[2]) else synchronized(this) { if (fresh) { pose.sample(latest); fresh = false } }
        val w = if (f != null) hypot(pose.yaw - py, pose.pitch - pp) / max(dt, .001f) else sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2])
        speed += (w - speed) * min(1f, dt * 7f)
        val yr = (pose.yaw - py) / max(dt, .004f); val pr = (pose.pitch - pp) / max(dt, .004f); py = pose.yaw; pp = pose.pitch
        gestures.step(dt, yr, pr)
        i.basis = pose.rel; i.yaw = pose.yaw; i.pitch = pose.pitch; i.roll = pose.roll; i.shake = speed; i.nod = gestures.nod; i.refuse = gestures.refuse
    }
}
