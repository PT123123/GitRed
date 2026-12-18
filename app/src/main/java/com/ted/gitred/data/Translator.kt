package com.ted.gitred.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 免 Key 的正文翻译：MyMemory 公共接口。
 * 单次 q 上限 500 字节，这里按 400 字节切段；结果由调用方缓存到本机 Prefs。
 * 失败就抛异常，UI 保留原文，不假装翻译成功。
 */
object Translator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun cacheKey(text: String): String = "t1_${text.length}_${Integer.toHexString(text.hashCode())}"

    fun isMostlyChinese(text: String): Boolean {
        if (text.isBlank()) return true
        val cjk = text.count { it.code in 0x4E00..0x9FFF }
        return cjk.toDouble() / text.length > 0.15
    }

    fun translate(text: String): String {
        val source = text.trim()
        if (source.isBlank() || isMostlyChinese(source)) return source
        val result = StringBuilder()
        for (chunk in chunks(source)) {
            val url = "https://api.mymemory.translated.net/get?q=" +
                URLEncoder.encode(chunk, "UTF-8") + "&langpair=en%7Czh-CN"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "GitRed-Android/1.2")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException("翻译服务 HTTP ${resp.code}")
                val json = runCatching { JSONObject(body) }.getOrElse { throw IOException("翻译服务返回异常") }
                if (json.optInt("responseStatus") != 200) {
                    throw IOException(json.optString("responseDetails").ifBlank { "翻译服务限流了" })
                }
                val translated = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
                if (translated.isBlank()) throw IOException("翻译结果为空")
                result.append(translated).append('\n')
            }
        }
        return result.toString().trim()
    }

    /** 按句子边界切，超长句再按空格硬切，保证每段不超过 400 字节。 */
    private fun chunks(text: String, maxBytes: Int = 400): List<String> {
        val sentences = text.split(Regex("(?<=[.!?。！？\\n])\\s+")).filter { it.isNotBlank() }
        val out = ArrayList<String>()
        var current = ""
        for (sentence in sentences) {
            var piece = sentence.trim()
            while (piece.toByteArray().size > maxBytes) {
                var cut = maxBytes / 2
                while (cut < piece.length && piece[cut] != ' ' && piece[cut] != '\n') cut++
                if (cut >= piece.length) cut = maxBytes / 2
                val head = piece.substring(0, cut).trim()
                if (head.isNotBlank()) out.add(head)
                piece = piece.substring(cut).trim()
            }
            if (piece.isBlank()) continue
            val candidate = if (current.isBlank()) piece else "$current $piece"
            if (candidate.toByteArray().size > maxBytes && current.isNotBlank()) {
                out.add(current)
                current = piece
            } else {
                current = candidate
            }
        }
        if (current.isNotBlank()) out.add(current)
        return out.ifEmpty { listOf(text.take(200)) }
    }
}
