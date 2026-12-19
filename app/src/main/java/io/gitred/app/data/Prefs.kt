package io.gitred.app.data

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

    /** GitHub API / 图片镜像前缀，空串表示直连。 */
    var mirrorPrefix: String
        get() = sp.getString("mirror", "").orEmpty()
        set(value) {
            sp.edit().putString("mirror", value.trim()).apply()
        }

    /** 详情页是否自动把正文翻成中文（默认关，避免耗掉免费额度）。 */
    var autoTranslate: Boolean
        get() = sp.getBoolean("auto_translate", false)
        set(value) {
            sp.edit().putBoolean("auto_translate", value).apply()
        }

    // ---------- 翻译缓存 ----------

    fun translationOf(key: String): String {
        val o = runCatching { JSONObject(sp.getString("translations", "{}").orEmpty()) }
            .getOrDefault(JSONObject())
        return o.optString(key)
    }

    fun setTranslation(key: String, value: String) {
        val o = runCatching { JSONObject(sp.getString("translations", "{}").orEmpty()) }
            .getOrDefault(JSONObject())
        o.put(key, value)
        if (o.length() > 150) {
            val first = o.keys().next()
            o.remove(first)
        }
        sp.edit().putString("translations", o.toString()).apply()
    }

    fun clearTranslations() {
        sp.edit().remove("translations").apply()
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

    // ---------- 本机评论：不联网、不上传 ----------

    fun comments(): Map<String, List<Comment>> {
        val o = runCatching { JSONObject(sp.getString("comments", "{}").orEmpty()) }
            .getOrDefault(JSONObject())
        val out = LinkedHashMap<String, List<Comment>>()
        o.keys().forEach { key ->
            val arr = o.optJSONArray(key) ?: return@forEach
            val list = ArrayList<Comment>()
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                list.add(
                    Comment(
                        repo = key,
                        author = c.optString("author"),
                        text = c.optString("text"),
                        time = c.optString("time")
                    )
                )
            }
            out[key] = list
        }
        return out
    }

    fun addComment(fullName: String, text: String): Comment {
        val comment = Comment(
            repo = fullName,
            author = "我",
            text = text.trim(),
            time = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date())
        )
        val all = comments().toMutableMap()
        val next = (all[fullName].orEmpty() + comment).take(100)
        all[fullName] = next
        val o = JSONObject()
        all.forEach { (key, list) ->
            val arr = JSONArray()
            list.forEach { c ->
                arr.put(JSONObject().put("author", c.author).put("text", c.text).put("time", c.time))
            }
            o.put(key, arr)
        }
        sp.edit().putString("comments", o.toString()).apply()
        return comment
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

    // ---------- 瀑布流游标：记住每个频道翻到第几页 ----------

    private fun cursorsObject(): JSONObject =
        runCatching { JSONObject(sp.getString("cursors", "{}").orEmpty()) }.getOrDefault(JSONObject())

    fun cursor(key: String): Int = cursorsObject().optInt(key, 0)

    fun setCursor(key: String, page: Int) {
        val o = cursorsObject()
        o.put(key, page)
        sp.edit().putString("cursors", o.toString()).apply()
    }

    fun clearCursors() {
        sp.edit().remove("cursors").apply()
    }
}
