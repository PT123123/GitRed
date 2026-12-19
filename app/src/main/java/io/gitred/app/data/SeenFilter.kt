package io.gitred.app.data

import android.content.Context
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * 持久化布隆过滤器：记住「刷到过的仓库」，让瀑布流不再重复。
 *
 * 为什么是布隆而不是布谷鸟：这里只做「见过 / 没见过」判定，从不删除单条，
 * 512 KB 位图 + 3 次哈希在 2 万条规模下误判率约 3e-6（即一万次里可能误伤 0 条），
 * 换成布谷鸟要多一套搬移逻辑和一个更大的指纹表，收益不抵风险。
 *
 * 落盘格式：`GRBF0001` + 4 字节条数 + 512 KB 位图，先写 .tmp 再 rename，
 * 断电最多丢最近一批，不会写出半张图。
 */
class SeenFilter private constructor(private val file: File) {

    private val bits = BITS
    private val data = ByteArray(bits / 8)
    private val count = AtomicInteger(0)

    @Volatile
    private var dirty = false

    fun contains(id: String): Boolean {
        if (id.isBlank()) return false
        val h1 = hash(id, 0L)
        val h2 = hash(id, SEED2) or 1L
        synchronized(this) {
            for (i in 0 until K) {
                val pos = index(h1, h2, i)
                if (data[pos ushr 3].toInt() and (1 shl (pos and 7)) == 0) return false
            }
        }
        return true
    }

    /** 返回 true 表示这条是新的（之前没见过）。 */
    fun add(id: String): Boolean {
        if (id.isBlank()) return false
        val h1 = hash(id, 0L)
        val h2 = hash(id, SEED2) or 1L
        synchronized(this) {
            var fresh = false
            for (i in 0 until K) {
                val pos = index(h1, h2, i)
                val mask = 1 shl (pos and 7)
                if (data[pos ushr 3].toInt() and mask == 0) {
                    data[pos ushr 3] = (data[pos ushr 3].toInt() or mask).toByte()
                    fresh = true
                }
            }
            if (fresh) {
                count.incrementAndGet()
                dirty = true
            }
            return fresh
        }
    }

    /** 批量收下，返回真正新增的条数；一批只落盘一次。 */
    fun addAll(ids: Collection<String>): Int {
        var added = 0
        ids.forEach { if (add(it)) added++ }
        if (added > 0) save()
        return added
    }

    fun size(): Int = count.get()

    fun clear() {
        synchronized(this) {
            data.fill(0)
            count.set(0)
            dirty = false
            runCatching { file.delete() }
        }
    }

    private fun index(h1: Long, h2: Long, i: Int): Int {
        val mixed = h1 + i.toLong() * h2
        return ((mixed and Long.MAX_VALUE) % bits).toInt()
    }

    /** FNV-1a 64 位，再走一遍 avalanche，保证跨进程、跨版本稳定。 */
    private fun hash(s: String, seed: Long): Long {
        var h = -0x340d631b7bdddcdbL xor seed
        val bytes = s.toByteArray(Charsets.UTF_8)
        for (b in bytes) {
            h = h xor (b.toLong() and 0xffL)
            h *= 0x100000001b3L
        }
        h = h xor (h ushr 33)
        h *= -0xae502812aa7333L
        h = h xor (h ushr 29)
        h *= -0x3b314601e57a13adL
        h = h xor (h ushr 32)
        return h
    }

    private fun load() {
        if (!file.exists() || file.length() < HEADER + data.size) return
        runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(HEADER)
                var read = 0
                while (read < HEADER) {
                    val n = input.read(header, read, HEADER - read)
                    if (n <= 0) return@use
                    read += n
                }
                val magic = String(header, 0, 8, Charsets.US_ASCII)
                if (magic != "GRBF0001") return@use
                val saved = ((header[8].toInt() and 0xff) shl 24) or
                    ((header[9].toInt() and 0xff) shl 16) or
                    ((header[10].toInt() and 0xff) shl 8) or
                    (header[11].toInt() and 0xff)
                var filled = 0
                while (filled < data.size) {
                    val n = input.read(data, filled, data.size - filled)
                    if (n <= 0) break
                    filled += n
                }
                if (filled == data.size) count.set(saved)
            }
        }
    }

    fun save() {
        synchronized(this) {
            if (!dirty) return
            val tmp = File(file.parentFile, file.name + ".tmp")
            runCatching {
                tmp.outputStream().use { out ->
                    val header = ByteArray(HEADER)
                    "GRBF0001".toByteArray(Charsets.US_ASCII).copyInto(header, 0)
                    val c = count.get()
                    header[8] = (c ushr 24).toByte()
                    header[9] = (c ushr 16).toByte()
                    header[10] = (c ushr 8).toByte()
                    header[11] = c.toByte()
                    out.write(header)
                    out.write(data)
                    out.flush()
                }
                if (file.exists()) file.delete()
                tmp.renameTo(file)
                dirty = false
            }.onFailure {
                runCatching { tmp.delete() }
            }
        }
    }

    companion object {
        private const val BITS = 1 shl 22 // 4 Mbit = 512 KB
        private const val K = 3
        private const val HEADER = 12
        private const val SEED2 = -0x61C8864680B583EBL // 0x9E3779B97F4A7C15 的补码写法

        @Volatile
        private var instance: SeenFilter? = null

        fun install(context: Context): SeenFilter {
            instance?.let { return it }
            synchronized(this) {
                instance?.let { return it }
                val f = SeenFilter(File(context.filesDir, "seen.bloom"))
                f.load()
                instance = f
                return f
            }
        }

        fun get(): SeenFilter = instance ?: error("SeenFilter 还没 install")
    }
}
