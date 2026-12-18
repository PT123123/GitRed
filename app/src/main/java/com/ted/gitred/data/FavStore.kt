package com.ted.gitred.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 收藏（本地「点赞」）在所有页面之间共享。 */
object FavStore {

    private var prefs: Prefs? = null
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    fun install(p: Prefs) {
        prefs = p
        _favorites.value = p.favorites
    }

    fun isFavorite(fullName: String): Boolean = _favorites.value.contains(fullName)

    fun toggle(fullName: String): Boolean {
        val p = prefs ?: return false
        val added = p.toggleFavorite(fullName)
        _favorites.value = p.favorites
        return added
    }
}

/** 关注的作者：决定「关注」频道的内容。 */
object FollowStore {

    private var prefs: Prefs? = null
    private val _following = MutableStateFlow<Set<String>>(emptySet())
    val following: StateFlow<Set<String>> = _following.asStateFlow()

    fun install(p: Prefs) {
        prefs = p
        _following.value = p.following
    }

    fun isFollowing(login: String): Boolean =
        _following.value.any { it.equals(login, ignoreCase = true) }

    fun toggle(login: String): Boolean {
        val p = prefs ?: return false
        val added = p.toggleFollow(login)
        _following.value = p.following
        return added
    }
}

/** 本机笔记：收藏之外，还能给每个仓库写两句自己的备忘。 */
object NoteStore {

    private var prefs: Prefs? = null
    private val _notes = MutableStateFlow<Map<String, String>>(emptyMap())
    val notes: StateFlow<Map<String, String>> = _notes.asStateFlow()

    fun install(p: Prefs) {
        prefs = p
        _notes.value = p.notes()
    }

    fun of(fullName: String): String = _notes.value[fullName].orEmpty()

    fun set(fullName: String, text: String) {
        prefs?.setNote(fullName, text)
        _notes.value = prefs?.notes() ?: emptyMap()
    }
}

/** 兴趣画像：只记录「你看过哪些话题」，不上传、不联网。 */
object TopicStore {

    private var prefs: Prefs? = null
    private val _topics = MutableStateFlow<Map<String, Int>>(emptyMap())
    val topics: StateFlow<Map<String, Int>> = _topics.asStateFlow()

    fun install(p: Prefs) {
        prefs = p
        _topics.value = p.topicCounts()
    }

    fun bump(list: List<String>) {
        val p = prefs ?: return
        p.bumpTopics(list)
        _topics.value = p.topicCounts()
    }

    fun clear() {
        prefs?.clearTopics()
        _topics.value = emptyMap()
    }

    fun top(n: Int = 8): List<Pair<String, Int>> =
        _topics.value.entries.sortedByDescending { it.value }.take(n).map { it.key to it.value }
}
