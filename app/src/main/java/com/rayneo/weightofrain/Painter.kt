package com.rayneo.weightofrain

import android.content.res.AssetManager
import android.graphics.*
import android.graphics.text.LineBreaker
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.text.*
import android.util.Log
import java.nio.*
import java.nio.channels.FileChannel
import kotlin.math.*
import kotlin.random.Random

/** One head to draw: a morph target face, where it looks and how it feels. */
class FaceDraw(val who: String) {
    var m = M4.id(); val w = FloatArray(6); var turn = V(0f, 0f, 0f); var gaze = V(0f, 0f, 1f); var holo = 0f; var wet = 0f; var yaw = 0f
}
/** Everything the painter needs for one frame. */
class Shotlist {
    var scene = Scene("none"); var cam = Cam(V(0f, 0f, 1f), V(0f, 0f, 0f)); var head = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f); var tanX = .3f; var tanY = .22f
    val faces = ArrayList<FaceDraw>(); var portrait: FaceDraw? = null; var portraitIn = 0f; val ink = Ink(); var fade = 1f; var bright = 0f; var depth = 1f; var move = V(0f, 0f, 0f); var reel = false
}

class Painter(private val assets: AssetManager) {
    private class Prog(val id: Int) { val u = HashMap<String, Int>(); fun at(n: String) = u.getOrPut(n) { glGetUniformLocation(id, n) } }
    private class Mesh(val vao: Int, val vbo: Int, val ibo: Int, val count: Int, val model: Model?)
    private class Target(val fbo: Int, val tex: Int, val w: Int, val h: Int)
    private lateinit var common: String; private val progs = HashMap<String, Prog>(); private lateinit var p: Prog
    private val meshes = HashMap<String, Mesh>(); private val images = HashMap<String, Int>(); val models = HashMap<String, Model?>()
    private var noise = 0; private var emptyVao = 0; private lateinit var ms: IntArray; private lateinit var full: Target; private lateinit var soft: Target; private lateinit var b1: Target; private lateinit var b1x: Target; private lateinit var b2: Target; private lateinit var b2x: Target; private lateinit var small: Target; private lateinit var meter: Target
    private var sunM = M4.id(); private var shadowed: Scene? = null; private var shadowFbo = 0; private var shadowTex = 0; private var hudTex = 0; private var dustVao = 0; private var dustLines = 0; private var plumeVao = 0; private var plumeN = 0; private var wireVao = 0; private var wireVbo = 0
    private var hud = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888); private var pen = Canvas(hud); private var texts: List<Ink.Text> = emptyList(); private var plates: List<Ink.Plate> = emptyList(); private var hudAt = 0f
    private val wireBuf = ByteBuffer.allocateDirect(9000 * 28).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var clock = 0f; private var wrapped = 0f; private val I = M4.id(); private var outW = 1280; private var outH = 480; var softScale = 2; private set
    var drawn = 0; private set
    /** One eye's picture. The glasses take two of 640 x 480; the film camera takes one, larger and wider. */
    private var ew = 640; private var eh = 480; private var eyes = 2; private val fw get() = ew * eyes; private val k480 get() = eh / 480f; private val pad get() = (ew - eh * 4 / 3) / 2; private var tx = .3f
    var gain = 1f; val film get() = eyes == 1
    var knobs = ""; var tick = 0; private var samples = 2

    fun read(path: String) = assets.open(path).bufferedReader().use { it.readText() }
    private fun shader(type: Int, src: String, name: String): Int { val s = glCreateShader(type); glShaderSource(s, (if (name.endsWith("!")) common.replaceFirst("\n", "\n#define PEEL\n") else if (src.startsWith("//EXTERNAL")) common.replaceFirst("\n", "\n#extension GL_OES_EGL_image_external_essl3 : require\n") else common) + src); glCompileShader(s); val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0); check(ok[0] != 0) { "$name: ${glGetShaderInfoLog(s)}" }; return s }
    private fun prog(v: String, f: String): Prog = progs.getOrPut("$v+$f") {
        val id = glCreateProgram(); glAttachShader(id, shader(GL_VERTEX_SHADER, (if (v == "model" || v == "shadow") read("gl/bend.glsl") else "") + read("gl/$v.vert"), v)); glAttachShader(id, shader(GL_FRAGMENT_SHADER, read("gl/${f.trimEnd('!')}.frag"), f)); glLinkProgram(id)
        val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0); check(ok[0] != 0) { "$v+$f: ${glGetProgramInfoLog(id)}" }; Prog(id)
    }
    private fun use(v: String, f: String) { p = prog(v, f); glUseProgram(p.id); f1("uTime", wrapped); glActiveTexture(GL_TEXTURE7); glBindTexture(GL_TEXTURE_3D, noise); glUniform1i(p.at("uNoise"), 7) }
    private fun f1(n: String, x: Float) = glUniform1f(p.at(n), x)
    private fun f2(n: String, x: Float, y: Float) = glUniform2f(p.at(n), x, y)
    private fun f3(n: String, v: V) = glUniform3f(p.at(n), v.x, v.y, v.z)
    private fun m4(n: String, m: FloatArray) = glUniformMatrix4fv(p.at(n), 1, false, m, 0)
    private fun tex(n: String, unit: Int, id: Int, kind: Int = GL_TEXTURE_2D) { glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(kind, id); glUniform1i(p.at(n), unit) }
    private fun gen(f: (Int, IntArray, Int) -> Unit) = IntArray(1).also { f(1, it, 0) }[0]
    private fun target(w: Int, h: Int, fmt: Int = GL_R11F_G11F_B10F): Target {
        val t = gen(::glGenTextures); glBindTexture(GL_TEXTURE_2D, t); glTexStorage2D(GL_TEXTURE_2D, 1, fmt, w, h); param(GL_LINEAR, GL_LINEAR); val f = gen(::glGenFramebuffers); glBindFramebuffer(GL_FRAMEBUFFER, f); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, t, 0)
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "framebuffer $w x $h" }; return Target(f, t, w, h)
    }
    private fun param(min: Int, mag: Int, wrap: Int = GL_CLAMP_TO_EDGE, kind: Int = GL_TEXTURE_2D) { glTexParameteri(kind, GL_TEXTURE_MIN_FILTER, min); glTexParameteri(kind, GL_TEXTURE_MAG_FILTER, mag); glTexParameteri(kind, GL_TEXTURE_WRAP_S, wrap); glTexParameteri(kind, GL_TEXTURE_WRAP_T, wrap) }

    fun create() {
        progs.clear(); meshes.clear(); images.clear(); common = read("gl/common.glsl"); emptyVao = gen(::glGenVertexArrays); makeNoise(); Log.i("Rain", "${glGetString(GL_RENDERER)} ${glGetString(GL_VERSION)}")
        // four samples a pixel for the hulls, resolved to one HDR image
        targets()
        shadowTex = gen(::glGenTextures); glBindTexture(GL_TEXTURE_2D, shadowTex); glTexStorage2D(GL_TEXTURE_2D, 1, GL_DEPTH_COMPONENT24, 1024, 1024); param(GL_LINEAR, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        shadowFbo = gen(::glGenFramebuffers); glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadowTex, 0); glDrawBuffers(1, intArrayOf(GL_NONE), 0)
        makeDust(); makePlume(); wireVao = gen(::glGenVertexArrays); wireVbo = gen(::glGenBuffers); glBindVertexArray(wireVao); glBindBuffer(GL_ARRAY_BUFFER, wireVbo); glBufferData(GL_ARRAY_BUFFER, 9000 * 28 * 2, null, GL_STREAM_DRAW); attr(0, 3, GL_FLOAT, false, 28, 0); attr(3, 4, GL_FLOAT, false, 28, 12); glBindVertexArray(0)
        for (q in listOf("model" to "model", "model" to "model!", "shadow" to "shadow", "face" to "face", "full" to "space", "full" to "world", "full" to "hole", "full" to "nebula", "full" to "rail", "full" to "land", "full" to "copy", "full" to "shade", "full" to "blur", "full" to "final", "full" to "average", "dust" to "dust", "wire" to "dust", "plume" to "plume", "fold" to "fold")) prog(q.first, q.second)
        clean("create")
    }
    private var made = emptyList<Target>()
    private fun targets() {
        ms = IntArray(3); glGenFramebuffers(1, ms, 0); glGenRenderbuffers(2, ms, 1); glBindFramebuffer(GL_FRAMEBUFFER, ms[0])
        glBindRenderbuffer(GL_RENDERBUFFER, ms[1]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_R11F_G11F_B10F, fw, eh); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, ms[1])
        glBindRenderbuffer(GL_RENDERBUFFER, ms[2]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_DEPTH_COMPONENT24, fw, eh); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, ms[2])
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "multisampled HDR target" }
        full = target(fw, eh); soft = target(fw / 2, eh / 2); b1 = target(fw / 4, eh / 4); b1x = target(fw / 4, eh / 4); b2 = target(fw / 8, eh / 8); b2x = target(fw / 8, eh / 8); small = target(64, 32); meter = target(1, 1, GL_RGBA16F); glClearColor(.05f, .05f, .05f, 1f); glClear(GL_COLOR_BUFFER_BIT)
        made = listOf(full, soft, b1, b1x, b2, b2x, small, meter)
        hud = Bitmap.createBitmap(eh * 4 / 3, eh, Bitmap.Config.ARGB_8888); pen = Canvas(hud); pen.scale(k480, k480); hudTex = gen(::glGenTextures); glBindTexture(GL_TEXTURE_2D, hudTex); glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA8, hud.width, hud.height); param(GL_LINEAR, GL_LINEAR); texts = emptyList(); plates = emptyList(); hudAt = -1f; hud.eraseColor(0); GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, hud)
    }
    /** Turns the glasses' two small pictures into one large one for the film camera. */
    fun camera(w: Int, h: Int) { for (t in made) { glDeleteFramebuffers(1, intArrayOf(t.fbo), 0); glDeleteTextures(1, intArrayOf(t.tex), 0) }; glDeleteFramebuffers(1, ms, 0); glDeleteRenderbuffers(2, ms, 1); glDeleteTextures(1, intArrayOf(hudTex), 0); ew = w; eh = h; eyes = 1; samples = 4; knobs = "4"; targets(); outW = w; outH = h; clean("camera") }
    fun size(w: Int, h: Int) { if (!film) { outW = w; outH = h } }
    private fun clean(at: String) { var e = glGetError(); while (e != GL_NO_ERROR) { Log.w("Rain", "GL error 0x${e.toString(16)} at $at"); e = glGetError() } }
    private fun attr(i: Int, n: Int, type: Int, norm: Boolean, stride: Int, off: Int) { glEnableVertexAttribArray(i); glVertexAttribPointer(i, n, type, norm, stride, off) }

    /** Seamless 3D noise: the one texture that weathers every hull and stirs every cloud. */
    private fun makeNoise() {
        val n = 64; val b = ByteBuffer.allocateDirect(n * n * n * 4); val r = Random(7); val done = Array(4) { wave(n, r) }; for (q in 0 until n * n * n) for (c in 0..3) b.put(done[c][q]); b.flip()
        noise = gen(::glGenTextures); glBindTexture(GL_TEXTURE_3D, noise); glTexImage3D(GL_TEXTURE_3D, 0, GL_RGBA8, n, n, n, 0, GL_RGBA, GL_UNSIGNED_BYTE, b); glGenerateMipmap(GL_TEXTURE_3D); param(GL_LINEAR_MIPMAP_NEAREST, GL_LINEAR, GL_REPEAT, GL_TEXTURE_3D); glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_R, GL_REPEAT)
    }
    private fun wave(n: Int, r: Random): ByteArray {
        val out = FloatArray(n * n * n)
        for ((cells, amp) in listOf(6 to 1f, 13 to .45f, 27 to .2f)) {
            val g = FloatArray(cells * cells * cells * 3) { r.nextFloat() * 2 - 1 }
            val i0 = IntArray(n); val fr = FloatArray(n); for (k in 0 until n) { val x = k * cells / n.toFloat(); i0[k] = x.toInt(); fr[k] = x - i0[k] }
            fun s(t: Float) = t * t * t * (t * (t * 6 - 15) + 10)
            var o = 0
            for (z in 0 until n) for (y in 0 until n) for (x in 0 until n) {
                val fx = fr[x]; val fy = fr[y]; val fz = fr[z]; val u = s(fx); val v = s(fy); val w = s(fz); var sum = 0f
                for (c in 0..7) { val dx = c and 1; val dy = c shr 1 and 1; val dz = c shr 2; val q = (((i0[z] + dz) % cells * cells + (i0[y] + dy) % cells) * cells + (i0[x] + dx) % cells) * 3; val d = g[q] * (fx - dx) + g[q + 1] * (fy - dy) + g[q + 2] * (fz - dz); sum += d * (if (dx == 0) 1 - u else u) * (if (dy == 0) 1 - v else v) * (if (dz == 0) 1 - w else w) }
                out[o++] += sum * amp
            }
        }
        var va = 0f; for (x in out) va += x * x; val k = .165f / sqrt(va / out.size); return ByteArray(out.size) { ((.5f + out[it] * k).coerceIn(0f, 1f) * 255f + .5f).toInt().toByte() }
    }
    private fun vbo(f: FloatArray): Int { val b = gen(::glGenBuffers); glBindBuffer(GL_ARRAY_BUFFER, b); val d = ByteBuffer.allocateDirect(f.size * 4).order(ByteOrder.nativeOrder()); d.asFloatBuffer().put(f); glBufferData(GL_ARRAY_BUFFER, f.size * 4, d, GL_STATIC_DRAW); return b }
    private fun makeDust() { val r = Random(3); val n = 1400; val f = FloatArray(n * 8); for (k in 0 until n) { for (c in 0..2) { f[k * 8 + c] = r.nextFloat(); f[k * 8 + 4 + c] = f[k * 8 + c] }; val w = r.nextFloat() * .498f; f[k * 8 + 3] = w; f[k * 8 + 7] = w + .5f }; dustLines = n * 2; dustVao = gen(::glGenVertexArrays); glBindVertexArray(dustVao); vbo(f); attr(0, 4, GL_FLOAT, false, 16, 0); glBindVertexArray(0) }
    private fun makePlume() { val f = ArrayList<Float>(); fun v(a: Int, z: Int, s: Float) { val q = a * 6.2832f / 20; val u = z / 14f; val r = (.55f + .9f * u) * s * (1f + .12f * sin(u * 30f) * exp(-u * 4f)); f += listOf(r * cos(q), r * sin(q), u, a / 20f) }
        for (s in listOf(1f, .62f, .3f)) for (z in 0 until 14) for (a in 0 until 20) { v(a, z, s); v(a + 1, z, s); v(a, z + 1, s); v(a + 1, z, s); v(a + 1, z + 1, s); v(a, z + 1, s) }; plumeN = f.size / 4; plumeVao = gen(::glGenVertexArrays); glBindVertexArray(plumeVao); vbo(f.toFloatArray()); attr(0, 4, GL_FLOAT, false, 16, 0); glBindVertexArray(0) }

    fun map(path: String): ByteBuffer = assets.openFd(path).use { fd -> fd.createInputStream().use { s -> s.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength) } }.order(ByteOrder.LITTLE_ENDIAN)
    fun model(name: String): Model? = models.getOrPut(name) { try { Model(name, map("mesh/$name.msh")) } catch (e: java.io.IOException) { Log.w("Rain", "No model $name"); null } }
    private fun mesh(name: String): Mesh? = meshes.getOrPut(name) {
        val m = model(name) ?: return null; val vao = gen(::glGenVertexArrays); glBindVertexArray(vao); val b = IntArray(2); glGenBuffers(2, b, 0); val s = m.buf.duplicate()
        glBindBuffer(GL_ARRAY_BUFFER, b[0]); s.position(m.vAt); glBufferData(GL_ARRAY_BUFFER, m.verts * 32, s, GL_STATIC_DRAW); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, b[1]); s.position(m.iAt); glBufferData(GL_ELEMENT_ARRAY_BUFFER, m.inds * 4, s, GL_STATIC_DRAW)
        attr(0, 3, GL_FLOAT, false, 32, 0); attr(1, 4, GL_BYTE, true, 32, 12); attr(2, 2, GL_FLOAT, false, 32, 16); attr(3, 4, GL_UNSIGNED_BYTE, true, 32, 24); glEnableVertexAttribArray(4); glVertexAttribIPointer(4, 4, GL_UNSIGNED_BYTE, 32, 28); glBindVertexArray(0); Mesh(vao, b[0], b[1], m.inds, m)
    }
    private fun face(name: String): Mesh? = meshes.getOrPut("@$name") {
        val s = try { map("mesh/$name.fac") } catch (e: java.io.IOException) { return null }; val nv = s.getInt(4); val ni = s.getInt(8); val vao = gen(::glGenVertexArrays); glBindVertexArray(vao); val b = IntArray(2); glGenBuffers(2, b, 0)
        glBindBuffer(GL_ARRAY_BUFFER, b[0]); s.position(36); glBufferData(GL_ARRAY_BUFFER, nv * 72, s, GL_STATIC_DRAW); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, b[1]); s.position(36 + nv * 72); glBufferData(GL_ELEMENT_ARRAY_BUFFER, ni * 4, s, GL_STATIC_DRAW)
        attr(0, 3, GL_FLOAT, false, 72, 0); attr(1, 4, GL_BYTE, true, 72, 12); attr(3, 4, GL_UNSIGNED_BYTE, true, 72, 16); glEnableVertexAttribArray(4); glVertexAttribIPointer(4, 4, GL_UNSIGNED_BYTE, 72, 20); for (k in 0..5) attr(5 + k, 4, GL_HALF_FLOAT, false, 72, 24 + k * 8); glBindVertexArray(0); Mesh(vao, b[0], b[1], ni, null)
    }
    private fun image(path: String): Int = images.getOrPut(path) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; assets.open(path).use { BitmapFactory.decodeStream(it, null, o) }; val q = BitmapFactory.Options().apply { inSampleSize = if (o.outWidth > 2100) 2 else 1 }
        val b = assets.open(path).use { BitmapFactory.decodeStream(it, null, q) } ?: return 0; val t = gen(::glGenTextures); glBindTexture(GL_TEXTURE_2D, t); GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); glGenerateMipmap(GL_TEXTURE_2D); param(GL_LINEAR_MIPMAP_LINEAR, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT); b.recycle(); t
    }
    /** Loads what a scene needs and lets go of what it does not. Runs while the glass is black. */
    fun prepare(s: Scene) {
        val began = System.nanoTime()
        val want = s.objs.map { it.mesh }.toMutableSet(); if (s.name == "homefall") want += listOf("keeper", "choir", "traffic", "dawn")
        for (k in meshes.keys.filter { it[0] != '@' && it !in want && it != "opus" }) meshes.remove(k)?.let { glDeleteBuffers(2, intArrayOf(it.vbo, it.ibo), 0); glDeleteVertexArrays(1, intArrayOf(it.vao), 0) }
        want.forEach { mesh(it) }; s.cast.forEach { face(it.who) }
        val pics = HashSet<String>(); if (s.milky > 0f || s.sky == Sky.HOLE) pics += "worlds/milky.jpg"; if (s.image.isNotEmpty()) pics += "roman/${s.image}.jpg"; for (g in s.globes) if (g.tex.isNotEmpty()) { pics += "worlds/${g.tex}.jpg"; if (g.cloud > 0 && g.kind == 0f) { pics += "worlds/earth_clouds.jpg"; pics += "worlds/earth_nightmap.jpg" } }
        for (k in images.keys.filter { it !in pics && it != "worlds/milky.jpg" }) images.remove(k)?.let { glDeleteTextures(1, intArrayOf(it), 0) }; pics.forEach { image(it) }; clean("prepare ${s.name}"); Log.i("Rain", "${s.name} ready in ${(System.nanoTime() - began) / 1000000} ms")
    }

    private fun full3() { glBindVertexArray(emptyVao); glDrawArrays(GL_TRIANGLES, 0, 3) }
    private fun skyUniforms(b: FloatArray, l: Shotlist, eye: V, shift: Float) { glUniformMatrix3fv(p.at("uCam"), 1, false, b, 0); f2("uTan", tx, l.tanY); f1("uShift", shift); f3("uEye", eye) }

    fun draw(l: Shotlist, dt: Float) {
        clock += dt; wrapped = clock % 4096f; val s = l.scene; val c = l.cam; drawn = 0; tx = if (film) l.tanY * ew / eh else l.tanX; val b = M4.basis(c, l.head); val right = V(b[0], b[1], b[2]); val sep = (c.focus * .014f).coerceIn(.012f, 40f) * l.depth
        glDisable(GL_BLEND); glEnable(GL_DEPTH_TEST); glDepthMask(true); glDepthFunc(GL_LEQUAL); glDisable(GL_CULL_FACE); glDisable(GL_SCISSOR_TEST)
        val hero = s.objs.getOrNull(s.hero); val shadow = s.shadows && hero != null && hero.on; var sm = I
        tick++; val fresh = shadowed !== s; if (shadow && tick % 2 == 1 && !fresh && !film) sm = sunM else if (shadow) { val at = hero!!.pos; val L = s.sun.unit(); val r = s.heroR; sm = M4.mul(M4.ortho(r, 1f, r * 4f), M4.view(M4.basis(Cam(at + L * (r * 2f), at), l.headless), at + L * (r * 2f)))
            glBindFramebuffer(GL_FRAMEBUFFER, shadowFbo); glViewport(0, 0, 1024, 1024); glClear(GL_DEPTH_BUFFER_BIT); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(1.6f, 3f); use("shadow", "shadow"); m4("uVP", sm); for (o in s.objs) if (o.on && (o === hero || (o.pos - at).len < r)) body(o, s, true); glDisable(GL_POLYGON_OFFSET_FILL); sunM = sm; shadowed = s }
        val sw = if ('4' in knobs) 4 else 2; if (sw != samples) { samples = sw; glBindRenderbuffer(GL_RENDERBUFFER, ms[1]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, sw, GL_R11F_G11F_B10F, fw, eh); glBindRenderbuffer(GL_RENDERBUFFER, ms[2]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, sw, GL_DEPTH_COMPONENT24, fw, eh) }
        // skies made of light are soft anyway, so they are traced at half size
        val softSky = when (s.sky) { Sky.HOLE -> "hole"; Sky.NEBULA -> "nebula"; Sky.RAIL -> "rail"; Sky.LAND -> "land"; else -> null }
        val mono = s.sky == Sky.HOLE || s.sky == Sky.NEBULA
        if (softSky != null) { glDisable(GL_DEPTH_TEST); glBindFramebuffer(GL_FRAMEBUFFER, soft.fbo)
            for (e in 0..(if (mono || film) 0 else 1)) { val hw = soft.w / eyes; glViewport(e * hw, 0, hw, soft.h); val g = if (mono || film) 0f else e * 2 - 1f; use("full", softSky); val eye = if (s.sky == Sky.HOLE) c.eye * s.eyeScale else if (s.sky == Sky.RAIL) c.eye * .02f + right * (g * .05f) else c.eye + right * (g * sep * .5f); skyUniforms(b, l, eye, g * SHIFT / tx)
                when (s.sky) { Sky.HOLE -> { tex("uTex", 0, image("worlds/milky.jpg")); f1("uGlowK", 1f) }; Sky.NEBULA -> { f1("uKind", s.kind); f3("uA", s.colA); f3("uB", s.colB); tex("uImg", 0, if (s.image.isEmpty()) image("worlds/milky.jpg") else image("roman/${s.image}.jpg")) }; Sky.RAIL -> { f2("uBend", s.bend.x, s.bend.y); f1("uGo", s.go); f1("uCalm", s.calm) }; else -> { f1("uKind", s.kind); f1("uWet", s.wet) } }; full3() }
            glEnable(GL_DEPTH_TEST) }
        glBindFramebuffer(GL_FRAMEBUFFER, ms[0]); glViewport(0, 0, fw, eh); glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        for (e in 0 until eyes) { val g = if (film) 0f else e * 2 - 1f; val eye = c.eye + right * (g * sep * .5f); val shift = g * SHIFT / tx; glViewport(e * ew, 0, ew, eh); glEnable(GL_SCISSOR_TEST); glScissor(e * ew, 0, ew, eh)
            glDisable(GL_DEPTH_TEST); glDepthMask(false)
            if (softSky != null) { use("full", "copy"); tex("uTex", 0, soft.tex); if (film) glUniform4f(p.at("uRect"), 0f, 0f, 1f, 1f) else glUniform4f(p.at("uRect"), if (mono) .001f - shift * .25f else e * .5f, 0f, if (mono) .498f else .5f, 1f); full3() }
            else if (s.sky == Sky.SPACE && s.stars > 0f) { use("full", "space"); skyUniforms(b, l, eye, shift); f1("uStars", s.stars); f1("uMilky", s.milky); f1("uImgOn", s.imageOn); f1("uImgSize", s.imageSize); f3("uImgDir", s.imageDir); tex("uTex", 0, image("worlds/milky.jpg")); tex("uImg", 1, if (s.imageOn > 0f) image("roman/${s.image}.jpg") else image("worlds/milky.jpg")); full3() }
            glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
            for (q in s.globes) { if (!clip(l, b, q, e)) continue; use("full", "world"); skyUniforms(b, l, eye, shift); f3("uPos", q.pos); f3("uSun", s.sun.unit()); f3("uAtm", q.atm); f3("uTint", q.tint); f3("uAxis", q.axis); f1("uR", q.r); f1("uSpinA", s.time * q.spin); f1("uKind", q.kind); f1("uCloud", q.cloud); f1("uNight", q.night); f1("uRing", q.ring); f1("uLit", q.lit); f1("uDry", q.dry); val t = if (q.tex.isEmpty()) image("worlds/milky.jpg") else image("worlds/${q.tex}.jpg"); tex("uTex", 0, t); tex("uTexC", 1, if (q.kind == 0f && q.cloud > 0) image("worlds/earth_clouds.jpg") else t); tex("uTexN", 2, if (q.kind == 0f && q.cloud > 0) image("worlds/earth_nightmap.jpg") else t); full3() }
            glScissor(e * ew, 0, ew, eh); glDisable(GL_BLEND); glEnable(GL_DEPTH_TEST); glDepthMask(true)
            val vp = M4.mul(M4.proj(tx, l.tanY, max(s.near, s.cut), s.far, shift), M4.view(b, eye))
            val show = s.objs.filter { it.on && seen(it, s, c, b, l) }.sortedBy { (it.pos - c.eye).len }
            for (cut in 0..1) { val some = show.filter { (it.peel > .01f || it.wake < 1f || it.fold > 0f || it.thread != 1f) == (cut == 1) }; if (some.isEmpty()) continue; use("model", if (cut == 1) "model!" else "model")
                m4("uVP", vp); m4("uShadowM", sm); f3("uEye", eye); f3("uKey", s.sun); f3("uKeyC", s.key); f3("uRimC", s.rim); f3("uAmb", s.amb); f1("uFog", s.fog); f3("uFogC", s.fogC); f1("uShadowOn", if (shadow) 1f else 0f); tex("uShadow", 6, shadowTex)
                for (k in 0..3) { val q = s.lamps[k]; glUniform4f(p.at(PL[k]), q[0], q[1], q[2], if (k < s.lampCount) q[3] else 0f); glUniform3f(p.at(PC[k]), q[4], q[5], q[6]) }
                // hulls are closed, so their far sides are skipped; rooms and passing traffic have single-sided panels
                for (o in some) { if (s.room || o.mesh == "traffic" || o.mesh == "skiff") glDisable(GL_CULL_FACE) else glEnable(GL_CULL_FACE); body(o, s, false) }; glDisable(GL_CULL_FACE) }
            if (l.faces.isNotEmpty()) { use("face", "face"); tex("uMeter", 0, meter.tex); f1("uLift", 0f); m4("uVP", vp); f3("uEye", eye); f3("uRimC", s.rim); f3("uAmb", s.amb * 1.6f); for (f in l.faces) { val at = V(f.m[12], f.m[13], f.m[14]); val lamp = near(s, at, f.yaw); f3("uKey", lamp.first); f3("uKeyC", lamp.second); head(f) } }
            glDepthMask(false); glEnable(GL_BLEND)
            for (o in s.objs) if (o.on && o.fold > .001f) { glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); use("fold", "fold"); m4("uVP", vp); m4("uModel", o.matrix()); f3("uEye", eye); f1("uFold", o.fold); f1("uSlit", o.slit); f1("uHeat", o.plume); glBindVertexArray(emptyVao); glDrawArrays(GL_TRIANGLES, 0, 6) }
            glBlendFunc(GL_ONE, GL_ONE)
            for (o in s.objs) if (o.on && o.plume > .02f && o.mesh == "gate") for (q in intArrayOf(1, -1)) { use("plume", "plume"); m4("uVP", vp); m4("uModel", M4.mul(o.matrix(), floatArrayOf(64f * q, 0f, 0f, 0f, 0f, 64f, 0f, 0f, 0f, 0f, 420f * q, 0f, 0f, 0f, 2f * q, 1f))); f1("uPow", o.plume); f3("uTintP", V(.30f, .62f, 1f)); glBindVertexArray(plumeVao); glDrawArrays(GL_TRIANGLES, 0, plumeN) }
            for (o in s.objs) if (o.on && o.plume > .02f && o.mesh == "opus") { use("plume", "plume"); m4("uVP", vp); m4("uModel", M4.mul(o.matrix(), floatArrayOf(4.2f, 0f, 0f, 0f, 0f, 4.2f, 0f, 0f, 0f, 0f, 30f + 60f * o.plume, 0f, 0f, 0f, 56f, 1f))); f1("uPow", o.plume); f3("uTintP", V(.25f, .55f, 1f)); glBindVertexArray(plumeVao); glDrawArrays(GL_TRIANGLES, 0, plumeN) }
            if (s.dust > 0f || s.rain > 0f) { use("dust", "dust"); m4("uVP", vp); f3("uEye", eye); glBindVertexArray(dustVao); glLineWidth(1.5f * k480)
                if (s.rain > 0f) { f3("uBox", V(16f, 11f, 16f)); f3("uMove", eye + V(1.2f, 9.5f, .4f) * s.time); f3("uStretch", V(.05f, .42f, .02f)); f3("uTintP", V(.26f, .27f, .31f)); f1("uFadeP", s.rain); f1("uSizeP", 3f) }
                else { val k = if (s.near < .2f) 3f else if (s.near < .4f) 40f else 260f; val v = l.move * .035f; f3("uBox", V(k, k, k)); f3("uMove", eye + s.dustMove * s.time); f3("uStretch", V(v.x + k * .0012f, v.y, v.z)); f3("uTintP", s.dustC * (.22f * s.dust)); f1("uFadeP", 1f); f1("uSizeP", k * 1.1f) }
                glDrawArrays(GL_LINES, 0, dustLines) }
            wires(l.ink.world, l.ink.nw, vp)
            portraitKey = s.budget * gain * s.exposure.pow(1.25f); l.portrait?.let { if (l.portraitIn > .02f) portrait(it, l, e) }
            glDisable(GL_DEPTH_TEST); val hs = -g * .0022f; wires(l.ink.hud, l.ink.nh, floatArrayOf(2f / 640 * (eh * 4f / 3f / ew), 0f, 0f, 0f, 0f, -2f / 480, 0f, 0f, 0f, 0f, -1f, 0f, -(eh * 4f / 3f / ew) + hs * 2, 1f, 0f, 1f)); glEnable(GL_DEPTH_TEST); glDepthMask(true); glDisable(GL_BLEND)
        }
        glDisable(GL_SCISSOR_TEST); glBindFramebuffer(GL_READ_FRAMEBUFFER, ms[0]); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, full.fbo); glBlitFramebuffer(0, 0, fw, eh, 0, 0, fw, eh, GL_COLOR_BUFFER_BIT, GL_NEAREST); glInvalidateFramebuffer(GL_READ_FRAMEBUFFER, 2, intArrayOf(GL_COLOR_ATTACHMENT0, GL_DEPTH_ATTACHMENT), 0)
        glDisable(GL_DEPTH_TEST); val bx = if (film) 2f * (4f / 3f) * eh / ew else 1f; blur(full.tex, b1x, 2.2f / 1280 * bx, 0f, .85f); blur(b1x.tex, b1, 0f, 1.1f / 120, 0f); blur(b1.tex, b2x, 2f / 160 * bx, 0f, 0f); blur(b2x.tex, b2, 0f, 2f / 60, 0f)
        // the iris: average light, followed slowly, keeps every scene inside the display's comfort budget
        glBindFramebuffer(GL_FRAMEBUFFER, small.fbo); glViewport(0, 0, 64, 32); use("full", "average"); tex("uTex", 0, b2.tex); tex("uImg", 1, full.tex); f1("uWide", 1f); full3(); glBindFramebuffer(GL_FRAMEBUFFER, meter.fbo); glViewport(0, 0, 1, 1); glEnable(GL_BLEND); glBlendColor(0f, 0f, 0f, 1f - exp(-dt * 2.2f)); glBlendFunc(GL_CONSTANT_ALPHA, GL_ONE_MINUS_CONSTANT_ALPHA); use("full", "average"); tex("uTex", 0, small.tex); tex("uImg", 1, small.tex); f1("uWide", 0f); full3(); glDisable(GL_BLEND)
        paper(l.ink); glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, outW, outH); use("full", "final"); tex("uTex", 0, full.tex); tex("uB1", 1, b1.tex); tex("uB2", 2, b2.tex); tex("uHud", 3, hudTex); tex("uMeter", 4, meter.tex); f1("uKeyV", s.budget * gain); f1("uWideK", ew / (eh * 4f / 3f)); f1("uMono", if (film) 1f else 0f); f1("uExp", s.exposure); f1("uFade", l.fade); f1("uBright", l.bright); f3("uWarm", s.warm); full3(); glEnable(GL_DEPTH_TEST); glDepthMask(true)
        if (clock < 3f || (clock % 10f) < dt) clean("draw ${s.name}")
    }
    /** Whether a film can be drawn at all. Compiles what it needs the first time. */
    fun canShow() = try { prog("full", "reel"); true } catch (e: IllegalStateException) { Log.w("Rain", "No films on this display: ${e.message}"); false }
    /** One picture of a film, the same for both eyes, with the lettering over it. */
    fun reel(l: Shotlist, video: Int, turn: FloatArray, dt: Float) {
        clock += dt; wrapped = clock % 4096f; drawn = 0; glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glDisable(GL_SCISSOR_TEST); glDepthMask(false)
        paper(l.ink); glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, outW, outH); use("full", "reel"); tex("uVid", 0, video, android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES); tex("uHud", 3, hudTex); m4("uST", turn); f1("uFade", l.fade); f1("uBright", l.bright); full3()
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); for (e in 0..1) { glViewport(e * outW / 2, 0, outW / 2, outH); wires(l.ink.hud, l.ink.nh, floatArrayOf(2f / 640, 0f, 0f, 0f, 0f, -2f / 480, 0f, 0f, 0f, 0f, -1f, 0f, -1f - (e * 2 - 1f) * .0044f, 1f, 0f, 1f)) }
        glDisable(GL_BLEND); glEnable(GL_DEPTH_TEST); glDepthMask(true); glActiveTexture(GL_TEXTURE0); glBindTexture(android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0); if ((clock % 10f) < dt) clean("reel")
    }
    private val PL = Array(4) { "uPL[$it]" }; private val PC = Array(4) { "uPC[$it]" }; private val W = Array(6) { "uW[$it]" }
    private val Shotlist.headless get() = ID3
    private fun blur(src: Int, to: Target, x: Float, y: Float, cut: Float) { glBindFramebuffer(GL_FRAMEBUFFER, to.fbo); glViewport(0, 0, to.w, to.h); use("full", "blur"); tex("uTex", 0, src); f2("uDir", x, y); f1("uCut", cut); f1("uMono", if (film) 1f else 0f); full3() }
    /** Faces indoors are lit by the nearest lamp, outdoors by the star. */
    private fun near(s: Scene, at: V, yaw: Float): Pair<V, V> { val cy = cos(yaw); val sy = sin(yaw); fun turn(v: V): V { return V(v.x * cy + v.z * sy, v.y, v.z * cy - v.x * sy) }
        val front = turn(V(-.62f, .5f, .72f)); if (s.lampCount == 0) return front to s.key; var best = s.key * .55f; var dir = s.sun; var top = .12f; for (k in 0 until s.lampCount) { val q = s.lamps[k]; val d = V(q[0], q[1], q[2]) - at; val a = q[3] * q[3] / ((d dot d) + q[3] * q[3] * .12f); val v = a * (q[4] + q[5] + q[6]); if (v > top) { top = v; val c = V(q[4], q[5], q[6]); val g = max(c.x, max(c.y, c.z)); best = lerp(c * (1f / g), V(1f, .97f, .93f), .55f) * .85f; dir = d } }; return turn(V(if ((dir dot turn(V(1f, 0f, 0f))) > 0f) .62f else -.62f, .5f, .72f)) to best }
    private fun seen(o: Obj, s: Scene, c: Cam, b: FloatArray, l: Shotlist): Boolean { val m = model(o.mesh) ?: return false; if (s.room) return true; val r = m.radius * o.scale * 1.05f; val d = M4.point(o.matrix(), m.centre) - c.eye; val z = -(b[6] * d.x + b[7] * d.y + b[8] * d.z); if (z < -r) return false; val x = abs(b[0] * d.x + b[1] * d.y + b[2] * d.z); val y = abs(b[3] * d.x + b[4] * d.y + b[5] * d.z); return x - r * 1.2f < max(z, 0f) * tx * 1.1f + r && y - r * 1.2f < max(z, 0f) * l.tanY * 1.1f + r }
    private fun body(o: Obj, s: Scene, shadow: Boolean) {
        val g = mesh(o.mesh) ?: return; val m = g.model!!; m4("uModel", o.matrix()); f1("uPeel", o.peel); f1("uFlex", o.flex * o.calm); f1("uBeat", s.time + o.beat); glUniform4f(p.at("uHand"), o.hand.x, o.hand.y, o.hand.z, o.reach); f1("uArm", o.arm); glBindVertexArray(g.vao)
        if (!shadow) { f1("uWake", o.wake); f1("uFold", o.fold); f1("uSlit", o.slit); f1("uThread", o.thread); f1("uDet", o.det); f1("uGlow", o.glow); f1("uFade", o.fade); f1("uScan", o.scan); f1("uHiOn", if (o.hiA != null) o.hi else 0f); o.hiA?.let { f3("uHiA", it) }; o.hiB?.let { f3("uHiB", it) } }
        for ((k, q) in m.groups.withIndex()) { if (q.count == 0 || (o.only >= 0 && k != o.only)) continue; m4("uSpin", o.limb(k, q, s.time) ?: I); f1("uGait", o.gait(k)); f3("uPivot", q.origin); glDrawElements(GL_TRIANGLES, q.count, GL_UNSIGNED_INT, q.first * 4); drawn += q.count / 3 }
    }
    private fun head(f: FaceDraw) { val g = face(f.who) ?: return; m4("uModel", f.m); for (k in 0..5) f1(W[k], f.w[k]); f3("uTurn", f.turn); f3("uGaze", f.gaze); f1("uHolo", f.holo); f1("uWet", f.wet); glBindVertexArray(g.vao); glDrawElements(GL_TRIANGLES, g.count, GL_UNSIGNED_INT, 0); drawn += g.count / 3 }
    private var portraitKey = 0f
    private fun portrait(f: FaceDraw, l: Shotlist, e: Int) {
        val g = if (film) 0f else e * 2 - 1f; val w = (156 * k480).toInt(); val h = (186 * k480).toInt(); val x = e * ew + pad + (50 * k480).toInt() - (g * 3).toInt(); val y = (40 * k480).toInt(); val k = ease(l.portraitIn); glEnable(GL_SCISSOR_TEST); val hh = max(2, (h * k).toInt()); glScissor(x, y + (h - hh) / 2, w, hh); glDepthMask(true); glClear(GL_DEPTH_BUFFER_BIT); glDepthMask(false); glViewport(x, y, w, h); glEnable(GL_BLEND); glBlendFunc(GL_ZERO, GL_ONE_MINUS_SRC_ALPHA); use("full", "shade"); full3(); glDepthMask(true); glDisable(GL_BLEND)
        val c = Cam(V(.05f, -.02f, .82f), V(0f, -.055f, 0f)); val b = M4.basis(c, ID3); val eye = c.eye + V(g * .011f, 0f, 0f); use("face", "face"); tex("uMeter", 0, meter.tex); f1("uLift", portraitKey); m4("uVP", M4.mul(M4.proj(.205f, .205f * h / w, .2f, 3f, 0f), M4.view(b, eye))); f3("uEye", eye); f3("uKey", V(-.55f, .45f, .75f)); f3("uKeyC", V(.85f, .78f, .70f)); f3("uRimC", V(.35f, .75f, 1.1f)); f3("uAmb", V(.05f, .065f, .085f)); head(f)
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); glDepthMask(false); glViewport(e * ew, 0, ew, eh); glScissor(e * ew, 0, ew, eh)
    }
    private fun clip(l: Shotlist, b: FloatArray, q: Globe, e: Int): Boolean {
        val d = q.pos - l.cam.eye; val dl = d.len; val r = q.r * if (q.ring > 0) 2.35f else if (q.kind >= 20f) 3.2f else 1.18f; if (dl < r * 1.02f) { glScissor(e * ew, 0, ew, eh); return true }
        val x = b[0] * d.x + b[1] * d.y + b[2] * d.z; val y = b[3] * d.x + b[4] * d.y + b[5] * d.z; val z = -(b[6] * d.x + b[7] * d.y + b[8] * d.z); val a = asin(r / dl)
        fun span(u: Float, t: Float): Pair<Float, Float> { val flat = hypot(u, z); if (flat <= r * 1.01f) return -9f to 9f; val c = atan2(u, z); val a = asin(r / flat); val lo = if (c - a < -1.4f) -9f else tan(min(1.4f, c - a)) / t; val hi = if (c + a > 1.4f) 9f else tan(max(-1.4f, c + a)) / t; return lo to hi }
        if (z < 0 && a < .2f) return false; val (x0, x1) = span(x, tx); val (y0, y1) = span(y, l.tanY); if (x1 < -1f || x0 > 1f || y1 < -1f || y0 > 1f) return false
        val ax = ((x0.coerceIn(-1f, 1f) * .5f + .5f) * ew).toInt() - 4; val bx = ((x1.coerceIn(-1f, 1f) * .5f + .5f) * ew).toInt() + 5; val ay = ((y0.coerceIn(-1f, 1f) * .5f + .5f) * eh).toInt() - 2; val by = ((y1.coerceIn(-1f, 1f) * .5f + .5f) * eh).toInt() + 3
        val sx = max(ax, 0); val sy = max(ay, 0); glScissor(e * ew + sx, sy, min(bx, ew) - sx, min(by, eh) - sy); return true
    }
    private fun wires(f: FloatArray, n: Int, vp: FloatArray) { if (n == 0) return; use("wire", "dust"); m4("uVP", vp); wireBuf.clear(); wireBuf.put(f, 0, n * 7); wireBuf.flip(); glBindVertexArray(wireVao); glBindBuffer(GL_ARRAY_BUFFER, wireVbo); glBufferData(GL_ARRAY_BUFFER, n * 28, wireBuf, GL_STREAM_DRAW); glLineWidth(2f * k480); glDrawArrays(GL_LINES, 0, n) }

    // ---- lettering
    private val faces = arrayOf(Typeface.create("sans-serif", Typeface.NORMAL), Typeface.create("sans-serif-medium", Typeface.NORMAL), Typeface.create("sans-serif", Typeface.ITALIC), Typeface.create("sans-serif-light", Typeface.NORMAL))
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG); private val bp = Paint()
    private fun paper(k: Ink) {
        if (!film && clock - hudAt < .075f && hudAt >= 0f) return; if (k.texts == texts && k.plates == plates) return; hudAt = clock; texts = ArrayList(k.texts); plates = ArrayList(k.plates); hud.eraseColor(0)
        for (q in plates) { bp.color = Color.argb((q.a * 255).toInt(), 2, 5, 8); pen.drawRoundRect(q.x, q.y, q.x + q.w, q.y + q.h, 10f, 10f, bp) }
        for (t in texts) { tp.typeface = faces[t.style]; tp.textSize = t.size; tp.letterSpacing = if (t.style == 3) .16f else .012f; tp.color = t.col or (0xFF shl 24); tp.setShadowLayer(6f, 0f, 0f, 0xF0000000.toInt())
            if (t.wrap > 0f) { val a = when (t.align) { 1 -> Layout.Alignment.ALIGN_CENTER; 2 -> Layout.Alignment.ALIGN_OPPOSITE; else -> Layout.Alignment.ALIGN_NORMAL }; val y = StaticLayout.Builder.obtain(t.s, 0, t.s.length, tp, t.wrap.toInt()).setAlignment(a).setLineSpacing(0f, 1.02f).setBreakStrategy(if (t.align == 1) LineBreaker.BREAK_STRATEGY_BALANCED else LineBreaker.BREAK_STRATEGY_SIMPLE).build()
                pen.save(); pen.translate(if (t.align == 1) t.x - t.wrap / 2 else if (t.align == 2) t.x - t.wrap else t.x, t.y - y.getLineBaseline(0)); y.draw(pen); pen.restore() }
            else { tp.textAlign = when (t.align) { 1 -> Paint.Align.CENTER; 2 -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }; pen.drawText(t.s, t.x, t.y, tp); tp.textAlign = Paint.Align.LEFT } }
        glActiveTexture(GL_TEXTURE3); glBindTexture(GL_TEXTURE_2D, hudTex); GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, hud)
    }
    companion object { const val SHIFT = .002f; val ID3 = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f) }
}
