package com.ted.gitred.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("gitred", Context.MODE_PRIVATE)

    var token: String
        get() = sp.getString("token", "").orEmpty()
        set(value) {
            sp.edit().putString("token", value.trim()).apply()
        }

    var darkTheme: Boolean
        get() = sp.getBoolean("dark", true)
        set(value) {
            sp.edit().putBoolean("dark", value).apply()
        }

    var languageFilter: String
        get() = sp.getString("language", "").orEmpty()
        set(value) {
            sp.edit().putString("language", value).apply()
        }

    // ---------- 收藏 ----------

    val favorites: Set<String>
        get() = sp.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()

    fun isFavorite(fullName: String): Boolean = favorites.contains(fullName)

    /** 返回操作后是否已收藏。 */
    fun toggleFavorite(fullName: String): Boolean {
        val next = favorites.toMutableSet()
        val added = if (next.contains(fullName)) {
            next.remove(fullName)
            false
        } else {
            next.add(fullName)
            true
        }
        sp.edit().putStringSet("favorites", next).apply()
        return added
    }

    fun removeFavorite(fullName: String) {
        val next = favorites.toMutableSet()
        next.remove(fullName)
        sp.edit().putStringSet("favorites", next).apply()
    }

    // ---------- 关注作者 ----------

    val following: Set<String>
        get() = sp.getStringSet("following", emptySet())?.toSet() ?: emptySet()

    fun isFollowing(login: String): Boolean = following.any { it.equals(login, ignoreCase = true) }

    fun toggleFollow(login: String): Boolean {
        if (login.isBlank()) return false
        val next = following.toMutableSet()
        val existed = next.firstOrNull { it.equals(login, ignoreCase = true) }
        val added = if (existed != null) {
            next.remove(existed)
            false
        } else {
            next.add(login)
            true
        }
        sp.edit().putStringSet("following", next).apply()
        return added
    }

    // ---------- 本机笔记 ----------

    private fun notesObject(): JSONObject =
        runCatching { JSONObject(sp.getString("notes", "{}").orEmpty()) }.getOrDefault(JSONObject())

    fun noteOf(fullName: String): String {
        val o = notesObject()
        return if (o.has(fullName)) o.optString(fullName) else ""
    }

    fun setNote(fullName: String, text: String) {
        val o = notesObject()
        if (text.isBlank()) o.remove(fullName) else o.put(fullName, text.trim())
        sp.edit().putString("notes", o.toString()).apply()
    }

    fun notes(): Map<String, String> {
        val o = notesObject()
        val out = LinkedHashMap<String, String>()
        o.keys().forEach { k -> out[k] = o.optString(k) }
        return out
    }

    // ---------- 兴趣画像：看过的话题计数 ----------

    fun topicCounts(): Map<String, Int> {
        val raw = sp.getString("topics", "{}").orEmpty()
        val o = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        val out = LinkedHashMap<String, Int>()
        o.keys().forEach { k -> out[k] = o.optInt(k) }
        return out
    }

    fun bumpTopics(list: List<String>) {
        if (list.isEmpty()) return
        val o = runCatching { JSONObject(sp.getString("topics", "{}").orEmpty()) }
            .getOrDefault(JSONObject())
        list.take(4).forEach { raw ->
            val key = raw.lowercase()
            if (key.isNotBlank()) o.put(key, o.optInt(key) + 1)
        }
        sp.edit().putString("topics", o.toString()).apply()
    }

    fun clearTopics() {
        sp.edit().remove("topics").apply()
    }

    // ---------- 搜索历史 ----------

    fun history(): List<String> {
        val raw = sp.getString("history", "[]").orEmpty()
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) out.add(arr.optString(i))
        return out
    }

    fun pushHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val next = (listOf(q) + history().filterNot { it.equals(q, ignoreCase = true) }).take(10)
        sp.edit().putString("history", JSONArray(next).toString()).apply()
    }

    fun clearHistory() {
        sp.edit().remove("history").apply()
    }
}
