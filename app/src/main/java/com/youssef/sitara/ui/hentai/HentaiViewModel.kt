package com.youssef.sitara.ui.hentai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.data.tube.TubeSite
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One site's hentai listing. */
data class HentaiSection(val site: TubeSite, val items: List<TubeItem>)

data class HentaiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val failed: Boolean = false,
    val sections: List<HentaiSection> = emptyList(),
)

/**
 * The hentai tab: the same three sites' own hentai listings, read the same way the player reads
 * a page. Nothing is stored; a pull or a re-entry reads them again.
 */
class HentaiViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HentaiState())
    val state: StateFlow<HentaiState> = _state.asStateFlow()

    private var loaded = false

    fun load(refresh: Boolean = false) {
        if (loaded && !refresh) return
        if (refresh && loaded) _state.value = _state.value.copy(refreshing = true)
        viewModelScope.launch {
            val had = _state.value.sections.isNotEmpty()
            _state.value = _state.value.copy(
                loading = !had,
                refreshing = had,
                failed = false,
            )
            val sections = coroutineScope {
                TubeSite.entries.map { site ->
                    async { HentaiSection(site, runCatching { container.tube.listing(site) }.getOrDefault(emptyList())) }
                }.map { it.await() }
            }.filter { it.items.isNotEmpty() }
            loaded = true
            _state.value = HentaiState(
                loading = false,
                refreshing = false,
                failed = sections.isEmpty(),
                sections = if (sections.isEmpty()) _state.value.sections else sections,
            )
        }
    }
}
