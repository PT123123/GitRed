package com.ted.gitred.data

import android.content.Context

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

    var viewMode: Int
        get() = sp.getInt("view_mode", 0)
        set(value) {
            sp.edit().putInt("view_mode", value).apply()
        }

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
}
