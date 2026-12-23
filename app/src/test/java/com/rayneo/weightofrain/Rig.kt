package com.rayneo.weightofrain

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import kotlin.math.*

val ASSETS = File("src/main/assets")
fun text(p: String) = File(ASSETS, p).readText()
val models = HashMap<String, Model?>()
fun model(n: String): Model? = models.getOrPut(n) { File(ASSETS, "mesh/$n.msh").takeIf { it.exists() }?.let { f -> RandomAccessFile(f, "r").use { Model(n, it.channel.map(FileChannel.MapMode.READ_ONLY, 0, f.length())) } } }
fun flat(n: List<Node>): List<Node> = n.flatMap { listOf(it) + when (it) { is Branch -> flat(it.yes) + flat(it.no); is Reel -> flat(it.old); is Choose -> it.options.flatMap { o -> flat(o.reply) } + (it.silent?.let { o -> flat(o.reply) } ?: emptyList()); else -> emptyList() } }

class Quiet : Deck { val played = HashSet<String>(); override fun say(key: String, az: Float): Float { played += key; return .02f }; override fun fx(name: String, gain: Float, az: Float, pitch: Float) { played += "fx/$name" } }
class Shelf : Store { val m = HashMap<String, String>(); override fun get(k: String) = m[k]; override fun put(k: String, v: String) { m[k] = v } }

typealias Bot = Pilot
