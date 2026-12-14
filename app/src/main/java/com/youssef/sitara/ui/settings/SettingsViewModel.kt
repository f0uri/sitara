package com.youssef.sitara.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.BuildConfig
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.util.InstallResult
import com.youssef.sitara.util.Updater
import com.youssef.sitara.util.Version
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data class Available(val version: String, val url: String) : UpdateUi
    data class Downloading(val percent: Int) : UpdateUi
    data class Message(val textRes: Int) : UpdateUi
}

data class SettingsUiState(
    val theme: String = "system",
    val language: String = "ar",
    val discreet: Boolean = true,
    val neutralLabel: Boolean = false,
    val openInBrowser: Boolean = false,
    val previewEnabled: Boolean = true,
    val previewOnWifiOnly: Boolean = true,
    val version: String = BuildConfig.VERSION_NAME,
    val update: UpdateUi = UpdateUi.Idle,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(
        SettingsUiState(
            theme = container.settings.theme,
            language = container.settings.language,
            discreet = container.settings.discreetMode,
            neutralLabel = container.settings.neutralLabel,
            openInBrowser = container.settings.openInBrowser,
            previewEnabled = container.settings.previewEnabled,
            previewOnWifiOnly = container.settings.previewOnWifiOnly,
        )
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun setPreviewEnabled(value: Boolean) {
        container.settings.previewEnabled = value
        _state.value = _state.value.copy(previewEnabled = value)
    }

    fun setPreviewOnWifiOnly(value: Boolean) {
        container.settings.previewOnWifiOnly = value
        _state.value = _state.value.copy(previewOnWifiOnly = value)
    }

    fun setTheme(value: String) {
        container.settings.theme = value
        _state.value = _state.value.copy(theme = value)
    }

    fun setLanguage(value: String) {
        container.settings.language = value
        _state.value = _state.value.copy(language = value)
    }

    fun setDiscreet(value: Boolean) {
        container.settings.discreetMode = value
        _state.value = _state.value.copy(discreet = value)
    }

    fun setNeutralLabel(value: Boolean) {
        container.settings.neutralLabel = value
        _state.value = _state.value.copy(neutralLabel = value)
    }

    fun setOpenInBrowser(value: Boolean) {
        container.settings.openInBrowser = value
        _state.value = _state.value.copy(openInBrowser = value)
    }

    fun checkUpdate() {
        viewModelScope.launch {
            _state.value = _state.value.copy(update = UpdateUi.Checking)
            val release = runCatching { container.updater.latest() }.getOrNull()
            _state.value = _state.value.copy(
                update = when {
                    release == null -> UpdateUi.Message(R.string.update_error_check)
                    Version.isNewer(release.version, BuildConfig.VERSION_NAME) ->
                        UpdateUi.Available(release.version, release.apkUrl)
                    else -> UpdateUi.Message(R.string.update_none)
                }
            )
        }
    }

    fun installUpdate(url: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(update = UpdateUi.Downloading(0))
            val apk = runCatching {
                container.updater.download(url) { percent ->
                    _state.value = _state.value.copy(update = UpdateUi.Downloading(percent))
                }
            }.getOrNull()
            if (apk == null) {
                _state.value = _state.value.copy(update = UpdateUi.Message(R.string.update_error_download))
                return@launch
            }
            val result = container.updater.install(apk)
            _state.value = _state.value.copy(
                update = when (result) {
                    InstallResult.LAUNCHED -> UpdateUi.Idle
                    InstallResult.NEEDS_PERMISSION -> UpdateUi.Message(R.string.update_error_permission)
                    InstallResult.BAD_SIGNATURE -> UpdateUi.Message(R.string.update_error_signature)
                    InstallResult.FAILED -> UpdateUi.Message(R.string.update_error_install)
                }
            )
        }
    }
}
