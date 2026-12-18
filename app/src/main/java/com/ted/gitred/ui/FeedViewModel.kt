package com.ted.gitred.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ted.gitred.Graph
import com.ted.gitred.data.ApiException
import com.ted.gitred.data.FavStore
import com.ted.gitred.data.FollowStore
import com.ted.gitred.data.Repo
import com.ted.gitred.data.TopicStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.ln
import kotlin.math.min

data class FeedState(
    val tab: Int = FeedViewModel.HOME_TAB,
    val items: List<Repo> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val page: Int = 0,
    val end: Boolean = false,
    val language: String = ""
)

class FeedViewModel(app: Application) : AndroidViewModel(app) {

    private val api = Graph.api
    private val prefs = Graph.prefs
    private val _state = MutableStateFlow(FeedState(language = prefs.languageFilter))
    val state: StateFlow<FeedState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            FavStore.favorites.drop(1).collect {
                if (_state.value.tab == SAVED_TAB) loadFavorites()
            }
        }
        viewModelScope.launch {
            FollowStore.following.collect {
                if (_state.value.tab == FOLLOW_TAB) loadFollowing()
            }
        }
        selectTab(HOME_TAB)
    }

    fun selectTab(index: Int) {
        if (_state.value.tab == index && _state.value.items.isNotEmpty()) return
        _state.value = _state.value.copy(
            tab = index,
            items = emptyList(),
            loading = true,
            error = null,
            page = 0,
            end = false
        )
        when (index) {
            SAVED_TAB -> loadFavorites()
            FOLLOW_TAB -> loadFollowing()
            else -> loadPage(1, index)
        }
    }

    fun setLanguage(language: String) {
        if (_state.value.language == language) return
        prefs.languageFilter = language
        _state.value = _state.value.copy(language = language, items = emptyList(), loading = true, page = 0, end = false, error = null)
        val tab = _state.value.tab
        when (tab) {
            SAVED_TAB -> loadFavorites()
            FOLLOW_TAB -> loadFollowing()
            else -> loadPage(1, tab)
        }
    }

    fun refresh() {
        val tab = _state.value.tab
        _state.value = _state.value.copy(loading = true, error = null, end = false)
        when (tab) {
            SAVED_TAB -> loadFavorites()
            FOLLOW_TAB -> loadFollowing()
            else -> loadPage(1, tab)
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.end) return
        if (s.tab == SAVED_TAB || s.tab == FOLLOW_TAB) return
        _state.value = s.copy(loadingMore = true)
        loadPage(s.page + 1, s.tab, append = true)
    }

    private fun loadPage(page: Int, tab: Int, append: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            val language = _state.value.language
            val query = buildQuery(tab, language)
            val result = runCatching {
                withContext(Dispatchers.IO) { api.searchRepos(query, page) }
            }
            if (_state.value.tab != tab) return@launch
            result.onSuccess { raw ->
                val ranked = if (tab == HOME_TAB) rank(raw) else raw
                val base = if (append) _state.value.items else emptyList()
                val merged = (base + ranked).distinctBy { it.id }
                _state.value = _state.value.copy(
                    items = merged,
                    loading = false,
                    loadingMore = false,
                    error = null,
                    page = page,
                    end = raw.isEmpty()
                )
            }.onFailure { e ->
                _state.value = _state.value.copy(
                    loading = false,
                    loadingMore = false,
                    error = friendly(e)
                )
            }
        }
    }

    /** 「关注」频道：把关注作者最近 push 的仓库搅在一起，按更新时间排。 */
    private fun loadFollowing() {
        job?.cancel()
        val names = FollowStore.following.value.toList()
        if (names.isEmpty()) {
            _state.value = _state.value.copy(items = emptyList(), loading = false, end = true, error = null)
            return
        }
        job = viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                names.take(12)
                    .flatMap { login -> runCatching { api.userRepos(login, 6) }.getOrDefault(emptyList()) }
                    .filter { !it.archived }
                    .sortedByDescending { it.updatedAt }
                    .distinctBy { it.id }
                    .take(60)
            }
            if (_state.value.tab != FOLLOW_TAB) return@launch
            _state.value = _state.value.copy(
                items = list,
                loading = false,
                end = true,
                error = if (list.isEmpty()) "关注的作者暂时没有公开仓库" else null
            )
        }
    }

    private fun loadFavorites() {
        job?.cancel()
        val names = FavStore.favorites.value.toList()
        if (names.isEmpty()) {
            _state.value = _state.value.copy(items = emptyList(), loading = false, end = true, error = null)
            return
        }
        job = viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                names.take(60).mapNotNull { name -> runCatching { api.getRepo(name) }.getOrNull() }
            }
            if (_state.value.tab != SAVED_TAB) return@launch
            _state.value = _state.value.copy(items = list, loading = false, end = true, error = null)
        }
    }

    /**
     * 轻量「猜你喜欢」：基础热度（log 星数）+ 本机兴趣画像里命中的话题数。
     * 只重排已拉到的一页，不改变数据来源，也不联网分析。
     */
    private fun rank(list: List<Repo>): List<Repo> {
        val topics = TopicStore.topics.value
        if (topics.isEmpty()) return list
        return list.sortedByDescending { repo ->
            val hits = repo.topics.sumOf { topics[it.lowercase()] ?: 0 } +
                (topics[repo.language.lowercase()] ?: 0)
            ln(repo.stars.toDouble() + 1.0) + 0.5 * min(hits, 8)
        }
    }

    private fun buildQuery(tab: Int, language: String): String {
        val base = when (tab) {
            TREND_TAB -> "created:>2026-07-01 stars:>200"
            NEW_TAB -> "created:>2026-11-10 stars:>5"
            else -> "stars:>3000 pushed:>2026-10-01"
        }
        return if (language.isBlank()) base else "$base language:${language.lowercase()}"
    }

    private fun friendly(e: Throwable): String = when (e) {
        is ApiException -> when (e.code) {
            401 -> "Token 失效了，去「我的」重新填一个"
            403, 429 -> "GitHub 限流了（每小时 60 次），去「我的」填个 Token 就不卡了"
            else -> "GitHub 说：${e.message}"
        }
        is IOException -> "网络不太稳，再刷一下试试"
        else -> e.message ?: "出了点小状况"
    }

    companion object {
        const val FOLLOW_TAB = 0
        const val HOME_TAB = 1
        const val TREND_TAB = 2
        const val NEW_TAB = 3
        const val SAVED_TAB = 4

        val TABS = listOf("关注", "推荐", "趋势", "新星", "收藏")
        val LANGUAGES = listOf("", "Kotlin", "Python", "TypeScript", "JavaScript", "Go", "Rust", "C++")
    }
}
