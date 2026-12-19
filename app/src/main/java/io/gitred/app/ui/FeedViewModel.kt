package io.gitred.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.gitred.app.Graph
import io.gitred.app.data.ApiException
import io.gitred.app.data.FavStore
import io.gitred.app.data.FollowStore
import io.gitred.app.data.Repo
import io.gitred.app.data.SeenFilter
import io.gitred.app.data.TopicStore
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
    private val seen = SeenFilter.get()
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
            else -> loadPage(nextPage(index, _state.value.language), index)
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
            else -> loadPage(nextPage(tab, language), tab)
        }
    }

    /** 「换一批」：游标往后翻一页，而不是把第一页重新拿一遍。 */
    fun refresh() {
        val tab = _state.value.tab
        _state.value = _state.value.copy(loading = true, error = null, end = false)
        when (tab) {
            SAVED_TAB -> loadFavorites()
            FOLLOW_TAB -> loadFollowing()
            else -> loadPage(nextPage(tab, _state.value.language), tab)
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.end) return
        if (s.tab == SAVED_TAB || s.tab == FOLLOW_TAB) return
        _state.value = s.copy(loadingMore = true)
        loadPage(wrapPage(s.page + 1), s.tab, append = true)
    }

    private fun loadPage(page: Int, tab: Int, append: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            var p = page
            var tries = 0
            while (true) {
                val language = _state.value.language
                val query = buildQuery(tab, language)
                val result = runCatching {
                    withContext(Dispatchers.IO) { api.searchRepos(query, p, PER_PAGE) }
                }
                if (_state.value.tab != tab) return@launch
                val raw = result.getOrElse { e ->
                    _state.value = _state.value.copy(
                        loading = false,
                        loadingMore = false,
                        error = friendly(e)
                    )
                    return@launch
                }
                // 只看没刷到过的：布隆过滤器先把「已读」挡掉，命中的不再进瀑布流
                val unseen = raw.filterNot { seen.contains(it.id.toString()) }
                if (unseen.isNotEmpty()) {
                    withContext(Dispatchers.IO) { seen.addAll(unseen.map { it.id.toString() }) }
                }
                prefs.setCursor(cursorKey(tab, language), p)
                val ranked = if (tab == HOME_TAB) rank(unseen) else unseen
                val base = if (append) _state.value.items else emptyList()
                val merged = (base + ranked).distinctBy { it.id }
                // 整页都刷过：自动往后翻，最多补 4 页，避免停在空白
                if (!append && merged.isEmpty() && raw.isNotEmpty() && tries < 4) {
                    tries++
                    p = wrapPage(p + 1)
                    continue
                }
                _state.value = _state.value.copy(
                    items = merged,
                    loading = false,
                    loadingMore = false,
                    error = null,
                    page = p,
                    end = raw.isEmpty()
                )
                return@launch
            }
        }
    }

    private fun cursorKey(tab: Int, language: String) = "$tab|${language.lowercase()}"

    private fun nextPage(tab: Int, language: String): Int =
        wrapPage(prefs.cursor(cursorKey(tab, language)) + 1)

    /** GitHub 搜索最多给 1000 条，per_page=30 就是 33 页，翻到底绕回第 1 页。 */
    private fun wrapPage(page: Int): Int = if (page < 1 || page > MAX_PAGE) 1 else page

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

        private const val PER_PAGE = 30
        private const val MAX_PAGE = 33

        val TABS = listOf("关注", "推荐", "趋势", "新星", "收藏")
        val LANGUAGES = listOf("", "Kotlin", "Python", "TypeScript", "JavaScript", "Go", "Rust", "C++")
    }
}
