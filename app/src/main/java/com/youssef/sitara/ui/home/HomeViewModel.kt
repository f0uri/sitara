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
    /** True only while a pull-to-refresh is in flight, so the indicator is never left spinning. */
    val refreshing: Boolean = false,
    val rows: HomeRows = HomeRows(),
    val error: Boolean = false,
    val updateVersion: String? = null,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var started = false
    private var busy = false
    private var rotationJob: kotlinx.coroutines.Job? = null
    private var rotationPage = 1

    /**
     * Every entry to the screen fetches again: opening the app, coming back from the background,
     * and returning from the player. The list already on screen stays there until the new one
     * arrives, so nothing blanks and no spinner covers content he can already see.
     */
    fun onEnter() {
        if (!started) {
            started = true
            load(first = true)
            checkUpdateSilently()
        } else {
            load(first = false)
        }
    }

    /** A pull on the list: the same fetch, with the pull indicator on. */
    fun refresh() {
        if (busy) return
        _state.value = _state.value.copy(refreshing = true)
        load(first = false)
    }

    /**
     * The rows change on their own while the screen is open: every minute the next page of the
     * same queries replaces them, quietly, and only while he is on the home screen with the app
     * in front. Nothing scrolls and nothing blanks; the swap happens when the new list arrives.
     */
    fun startRotation() {
        if (rotationJob?.isActive == true) return
        rotationJob = viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(ROTATE_MS)
                if (!busy) {
                    rotationPage = rotationPage % 3 + 1
                    load(first = false, page = rotationPage)
                }
            }
        }
    }

    fun stopRotation() {
        rotationJob?.cancel()
        rotationJob = null
    }

    fun load(first: Boolean = false, page: Int = 1) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            val had = _state.value.rows != HomeRows()
            if (!had) _state.value = _state.value.copy(loading = true, error = false)
            val rows = runCatching {
                container.repository.home(BrowseQuery.ORIENTATION_ALL, page)
            }.getOrNull()
            _state.value = _state.value.copy(
                loading = false,
                // A failed refresh keeps what is on screen; only a first load can show nothing.
                rows = rows ?: _state.value.rows,
                error = rows == null && !had,
                refreshing = false,
            )
            busy = false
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

        /** How often the home rows change while the screen is open. */
        private const val ROTATE_MS = 60_000L
    }
}
