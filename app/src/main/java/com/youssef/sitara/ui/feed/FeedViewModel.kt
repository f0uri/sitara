package com.youssef.sitara.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.feed.FeedTab
import com.youssef.sitara.data.tube.TubeItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FeedUiState(
    val tab: FeedTab = FeedTab.ARABIC,
    val items: List<TubeItem> = emptyList(),
    val loading: Boolean = false,
    val exhausted: Boolean = false,
    val failed: Boolean = false,
)

/**
 * The endless feed. One page in flight at a time, the next one asked for when he is three cards
 * from the end, and a tab switch that keeps each tab's own place.
 */
class FeedViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    private val cache = mutableMapOf<FeedTab, List<TubeItem>>()
    private var busy = false

    fun start() {
        if (_state.value.items.isEmpty() && !busy) {
            loadMore()
        }
    }

    fun switchTab(tab: FeedTab) {
        if (tab == _state.value.tab) return
        val cached = cache[tab]
        _state.value = _state.value.copy(tab = tab, items = cached ?: emptyList(), exhausted = false)
        if (cached.isNullOrEmpty()) {
            loadMore()
        }
    }

    /**
     * Pull to refresh inside a session: the next page of the same source, appended, with the
     * cursor moving on. He never has to restart the app to see different videos.
     */
    fun advance() {
        if (busy) return
        loadMore()
    }

    /** The tab starts again from the source's first page: used by the retry, not by the pull. */
    fun refresh() {
        val tab = _state.value.tab
        container.feed.reset(tab)
        cache.remove(tab)
        _state.value = _state.value.copy(items = emptyList(), exhausted = false, failed = false)
        loadMore()
    }

    fun loadMore() {
        if (busy || _state.value.exhausted) return
        busy = true
        val tab = _state.value.tab
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, failed = false)
            val page = runCatching { container.feed.next(tab) }.getOrDefault(emptyList())
            if (_state.value.tab == tab) {
                val merged = _state.value.items + page.filterNot { item ->
                    _state.value.items.any { it.pageUrl == item.pageUrl }
                }
                cache[tab] = merged
                _state.value = _state.value.copy(
                    items = merged,
                    loading = false,
                    exhausted = page.isEmpty(),
                    failed = page.isEmpty() && merged.isEmpty(),
                )
            }
            busy = false
        }
    }
}
