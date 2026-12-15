package com.youssef.sitara.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.api.Term
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.BrowseQuery
import com.youssef.sitara.data.search.SearchHit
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
    /** Filled only while a search is running: the catalogue plus every site, merged. */
    val hits: List<SearchHit> = emptyList(),
    /** True when at least one source came back thin for this term. */
    val thinSources: Boolean = false,
) {
    val searching: Boolean get() = query.search.isNotBlank()
}

/**
 * One screen, one query. Every filter change replaces the query and reloads page one; scrolling
 * to the end asks for the next page of the same query and appends it.
 */
class BrowseViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(BrowseUiState())
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null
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

    /**
     * Typing waits: a search now asks the catalogue and each site, so a 350ms pause is the
     * difference between four requests per word and four per keystroke.
     */
    fun setSearch(text: String) {
        if (text == _state.value.query.search) return
        _state.value = _state.value.copy(query = _state.value.query.withSearch(text))
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            reload()
        }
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
            if (query.search.isNotBlank()) {
                val results = runCatching { container.search.search(query.search, page = 1) }
                    .getOrDefault(com.youssef.sitara.data.search.SearchResults())
                _state.value = _state.value.copy(
                    loading = false,
                    error = results.hits.isEmpty(),
                    hits = results.hits,
                    thinSources = results.thin,
                    endReached = !results.hasMore,
                    videos = emptyList(),
                )
                return@launch
            }
            val page = runCatching { container.repository.page(query, refresh = true) }.getOrNull()
            _state.value = if (page == null) {
                _state.value.copy(loading = false, error = true)
            } else {
                _state.value.copy(
                    loading = false,
                    videos = page.results,
                    total = page.count,
                    endReached = page.next == null || page.results.isEmpty(),
                    hits = emptyList(),
                    thinSources = false,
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
            if (next.search.isNotBlank()) {
                // A page with nothing new is not an answer: walk on, up to five pages.
                var query = next
                var results = com.youssef.sitara.data.search.SearchResults()
                var attempts = 0
                while (attempts < 5) {
                    results = runCatching { container.search.search(query.search, page = query.page) }
                        .getOrDefault(com.youssef.sitara.data.search.SearchResults())
                    val before = _state.value.hits.map { it.title }.toSet()
                    if (results.hits.any { it.title !in before } || !results.hasMore) break
                    query = query.nextPage()
                    attempts += 1
                }
                _state.value = _state.value.copy(
                    loadingMore = false,
                    query = query,
                    hits = _state.value.hits + results.hits.filterNot { hit ->
                        _state.value.hits.any { it.title == hit.title }
                    },
                    endReached = !results.hasMore,
                )
                return@launch
            }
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
