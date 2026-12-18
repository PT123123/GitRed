package com.ted.gitred.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ted.gitred.Graph
import com.ted.gitred.data.ApiException
import com.ted.gitred.data.FavStore
import com.ted.gitred.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class FeedState(
    val tab: Int = 0,
    val items: List<Repo> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val page: Int = 0,
    val end: Boolean = false
)

class FeedViewModel(app: Application) : AndroidViewModel(app) {

    private val api = Graph.api
    private val _state = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            FavStore.favorites.drop(1).collect {
                if (_state.value.tab == TABS.lastIndex) loadFavorites()
            }
        }
        selectTab(0)
    }

    fun selectTab(index: Int) {
        if (_state.value.tab == index && _state.value.items.isNotEmpty()) return
        _state.value = FeedState(tab = index, loading = true)
        if (index == TABS.lastIndex) loadFavorites() else loadPage(1, index)
    }

    fun refresh() {
        val tab = _state.value.tab
        _state.value = _state.value.copy(loading = true, error = null, end = false)
        if (tab == TABS.lastIndex) loadFavorites() else loadPage(1, tab)
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.end || s.tab == TABS.lastIndex) return
        _state.value = s.copy(loadingMore = true)
        loadPage(s.page + 1, s.tab, append = true)
    }

    private fun loadPage(page: Int, tab: Int, append: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { api.searchRepos(QUERIES[tab], page) }
            }
            if (_state.value.tab != tab) return@launch
            result.onSuccess { list ->
                val base = if (append) _state.value.items else emptyList()
                val merged = (base + list).distinctBy { it.id }
                _state.value = _state.value.copy(
                    items = merged,
                    loading = false,
                    loadingMore = false,
                    error = null,
                    page = page,
                    end = list.isEmpty()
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
            if (_state.value.tab != TABS.lastIndex) return@launch
            _state.value = _state.value.copy(items = list, loading = false, end = true, error = null)
        }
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
        val TABS = listOf("推荐", "趋势", "新星", "收藏")
        val QUERIES = listOf(
            "stars:>8000 pushed:>2026-09-01",
            "created:>2026-07-01 stars:>200",
            "created:>2026-11-10 stars:>5"
        )
    }
}
