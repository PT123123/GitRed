package com.ted.gitred.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 一条只存在本机的评论。没有后端，所以不假装别人也能看到。 */
data class Comment(
    val repo: String,
    val author: String,
    val text: String,
    val time: String
)

object CommentStore {

    private var prefs: Prefs? = null
    private val _comments = MutableStateFlow<Map<String, List<Comment>>>(emptyMap())
    val comments: StateFlow<Map<String, List<Comment>>> = _comments.asStateFlow()

    fun install(p: Prefs) {
        prefs = p
        _comments.value = p.comments()
    }

    fun of(fullName: String): List<Comment> = _comments.value[fullName].orEmpty()

    fun add(fullName: String, text: String) {
        val p = prefs ?: return
        if (text.isBlank()) return
        p.addComment(fullName, text)
        _comments.value = p.comments()
    }

    /** 社区页用：把所有仓库的本机讨论按时间倒序合流。 */
    fun recent(limit: Int = 20): List<Comment> =
        _comments.value.values.flatten().reversed().take(limit)
}
