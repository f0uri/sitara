package com.youssef.sitara.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.api.Term
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.BrowseQuery
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BrowseUiState(
    val query: BrowseQuery = BrowseQuery(orientation = BrowseQuery.ORIENTATION_ALL),
    val videos: List<Video> = emptyList(),
    val categories: List<Term> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: Boolean = false,
    val endReached: Boolean = false,
    val total: Int = 0,
)

/**
 * One screen, one query. Every filter change replaces the query and reloads page one; scrolling
 * to the end asks for the next page of the same query and appends it.
 */
class BrowseViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(BrowseUiState())
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var started = false

    fun start(initialCategory: String?) {
        if (started) return
        started = true
        if (!initialCategory.isNullOrBlank()) {
            _state.value = _state.value.copy(
                query = _state.value.query.withCategories(listOf(initialCategory))
            )
        }
        reload()
        loadCategories()
    }

    /**
     * Applies a category picked elsewhere (the home strip). Kept separate from [start] so the
     * same Browse entry can be reused and still honour the chip that was tapped.
     */
    fun applyCategory(slug: String?) {
        if (slug.isNullOrBlank()) return
        if (_state.value.query.categories == listOf(slug)) return
        _state.value = _state.value.copy(query = _state.value.query.withCategories(listOf(slug)))
        reload()
    }

    fun setSearch(text: String) {
        if (text == _state.value.query.search) return
        _state.value = _state.value.copy(query = _state.value.query.withSearch(text))
        reload()
    }

    fun setOrientation(orientation: String) {
        if (orientation == _state.value.query.orientation) return
        _state.value = _state.value.copy(query = _state.value.query.withOrientation(orientation))
        reload()
    }

    fun setSort(sort: String) {
        if (sort == _state.value.query.sort) return
        _state.value = _state.value.copy(query = _state.value.query.withSort(sort))
        reload()
    }

    fun setCategories(slugs: List<String>) {
        _state.value = _state.value.copy(query = _state.value.query.withCategories(slugs))
        reload()
    }

    fun clearFilters() {
        _state.value = _state.value.copy(query = _state.value.query.cleared())
        reload()
    }

    fun retry() = reload()

    private fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                loading = true,
                error = false,
                endReached = false,
                videos = emptyList(),
            )
            val query = _state.value.query.copy(page = 1)
            val page = runCatching { container.repository.page(query, refresh = true) }.getOrNull()
            _state.value = if (page == null) {
                _state.value.copy(loading = false, error = true)
            } else {
                _state.value.copy(
                    loading = false,
                    videos = page.results,
                    total = page.count,
                    endReached = page.next == null || page.results.isEmpty(),
                )
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || current.endReached) return
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(loadingMore = true)
            val next = _state.value.query.nextPage()
            val page = runCatching { container.repository.page(next) }.getOrNull()
            _state.value = if (page == null) {
                _state.value.copy(loadingMore = false, endReached = true)
            } else {
                _state.value.copy(
                    loadingMore = false,
                    query = next,
                    videos = _state.value.videos + page.results,
                    endReached = page.next == null || page.results.isEmpty(),
                )
            }
        }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            val terms = runCatching { container.repository.terms("categories") }.getOrDefault(emptyList())
            if (terms.isNotEmpty()) {
                _state.value = _state.value.copy(categories = terms)
            }
        }
    }
}
