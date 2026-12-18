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
