package com.youssef.sitara.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.repository.HomeRows
import com.youssef.sitara.data.repository.BrowseQuery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val rows: HomeRows = HomeRows(),
    val error: Boolean = false,
    val updateVersion: String? = null,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var started = false

    fun start() {
        if (started) return
        started = true
        load()
        checkUpdateSilently()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = false)
            val rows = runCatching {
                container.repository.home(BrowseQuery.ORIENTATION_ALL)
            }.getOrNull()
            _state.value = _state.value.copy(
                loading = false,
                rows = rows ?: HomeRows(),
                error = rows == null,
            )
        }
    }

    /**
     * One quiet check per six hours. No notification and no sound: if a newer build exists the
     * home screen shows a row for it, and that is the whole of the update prompt.
     */
    private fun checkUpdateSilently() {
        val settings = container.settings
        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheck < SIX_HOURS) return
        settings.lastUpdateCheck = now
        viewModelScope.launch {
            val release = runCatching { container.updater.latest() }.getOrNull() ?: return@launch
            if (com.youssef.sitara.util.Version.isNewer(release.version, versionName())) {
                _state.value = _state.value.copy(updateVersion = release.version)
            }
        }
    }

    private fun versionName(): String = com.youssef.sitara.BuildConfig.VERSION_NAME

    companion object {
        private const val SIX_HOURS = 6L * 60L * 60L * 1000L
    }
}
