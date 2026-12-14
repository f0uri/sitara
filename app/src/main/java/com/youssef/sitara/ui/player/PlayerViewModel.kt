package com.youssef.sitara.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Which step of the playback chain failed, so the screen can say so. */
enum class PlayStep { EMBED, SHELL, PLAYER }

sealed interface PlayerUiState {
    data object Loading : PlayerUiState
    data class Ready(val url: String, val signed: Boolean) : PlayerUiState
    data class Failed(val step: PlayStep, val detail: String) : PlayerUiState
}

class PlayerViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow<PlayerUiState>(PlayerUiState.Loading)
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var videoId = 0L

    fun load(id: Long) {
        videoId = id
        viewModelScope.launch {
            _state.value = PlayerUiState.Loading
            val target = runCatching { container.repository.playTarget(id) }.getOrNull()
            _state.value = if (target == null) {
                PlayerUiState.Failed(PlayStep.EMBED, "get-embed")
            } else {
                PlayerUiState.Ready(target.url, target.signed)
            }
        }
    }

    fun retry() {
        if (videoId != 0L) load(videoId)
    }

    fun reportFailure(step: PlayStep, detail: String) {
        _state.value = PlayerUiState.Failed(step, detail)
    }

    /** Remembered, because a device that cannot show the picture should not ask every time. */
    fun preferBrowser() {
        container.settings.openInBrowser = true
    }

    fun preferInApp() {
        container.settings.openInBrowser = false
    }
}
