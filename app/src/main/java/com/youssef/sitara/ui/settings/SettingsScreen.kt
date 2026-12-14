package com.youssef.sitara.ui.settings

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.store.SettingsStore
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraButton
import com.youssef.sitara.ui.theme.SitaraCard
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.ui.theme.SitaraRow
import com.youssef.sitara.ui.theme.SitaraSwitch
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable
import com.youssef.sitara.util.Browser
import com.youssef.sitara.util.LauncherLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onThemeChange: (String) -> Unit,
    onGateReset: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    val colors = sitaraColors()
    val context = LocalContext.current
    val activity = context as? Activity

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = colors.ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .tapClickable { onBack() }
                    .padding(10.dp)
                    .size(24.dp)
            )
            Text(
                text = stringResource(R.string.settings_title),
                color = colors.ink,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = IosFonts,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        SectionLabel(stringResource(R.string.settings_appearance))
        SitaraCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SitaraChip(
                        text = stringResource(R.string.theme_system),
                        selected = state.theme == SettingsStore.THEME_SYSTEM,
                        onClick = {
                            viewModel.setTheme(SettingsStore.THEME_SYSTEM)
                            onThemeChange(SettingsStore.THEME_SYSTEM)
                        }
                    )
                    SitaraChip(
                        text = stringResource(R.string.theme_light),
                        selected = state.theme == SettingsStore.THEME_LIGHT,
                        onClick = {
                            viewModel.setTheme(SettingsStore.THEME_LIGHT)
                            onThemeChange(SettingsStore.THEME_LIGHT)
                        }
                    )
                    SitaraChip(
                        text = stringResource(R.string.theme_dark),
                        selected = state.theme == SettingsStore.THEME_DARK,
                        onClick = {
                            viewModel.setTheme(SettingsStore.THEME_DARK)
                            onThemeChange(SettingsStore.THEME_DARK)
                        }
                    )
                }
                Spacer(Modifier.height(14.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SitaraChip(
                        text = stringResource(R.string.language_arabic),
                        selected = state.language == "ar",
                        onClick = {
                            if (state.language != "ar") {
                                viewModel.setLanguage("ar")
                                activity?.recreate()
                            }
                        }
                    )
                    SitaraChip(
                        text = stringResource(R.string.language_english),
                        selected = state.language == "en",
                        onClick = {
                            if (state.language != "en") {
                                viewModel.setLanguage("en")
                                activity?.recreate()
                            }
                        }
                    )
                }
            }
        }

        SectionLabel(stringResource(R.string.settings_privacy))
        SitaraCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SitaraRow(
                    title = stringResource(R.string.settings_discreet),
                    subtitle = stringResource(R.string.settings_discreet_note),
                    isFirst = true,
                    trailingContent = {
                        SitaraSwitch(
                            checked = state.discreet,
                            onCheckedChange = {
                                viewModel.setDiscreet(it)
                                activity?.recreate()
                            }
                        )
                    }
                )
                SitaraRow(
                    title = stringResource(R.string.settings_neutral_label),
                    subtitle = stringResource(R.string.settings_neutral_label_note),
                    isFirst = false,
                    trailingContent = {
                        SitaraSwitch(
                            checked = state.neutralLabel,
                            onCheckedChange = {
                                viewModel.setNeutralLabel(it)
                                LauncherLabel.apply(context, it)
                            }
                        )
                    }
                )
            }
        }

        SectionLabel(stringResource(R.string.settings_player))
        SitaraCard(modifier = Modifier.fillMaxWidth()) {
            SitaraRow(
                title = stringResource(R.string.settings_open_in_browser),
                subtitle = stringResource(R.string.settings_open_in_browser_note),
                isFirst = true,
                trailingContent = {
                    SitaraSwitch(
                        checked = state.openInBrowser,
                        onCheckedChange = { viewModel.setOpenInBrowser(it) }
                    )
                }
            )
            SitaraRow(
                title = stringResource(R.string.settings_preview),
                subtitle = stringResource(R.string.settings_preview_note),
                trailingContent = {
                    SitaraSwitch(
                        checked = state.previewEnabled,
                        onCheckedChange = { viewModel.setPreviewEnabled(it) }
                    )
                }
            )
            SitaraRow(
                title = stringResource(R.string.settings_preview_wifi),
                subtitle = stringResource(R.string.settings_preview_wifi_note),
                trailingContent = {
                    SitaraSwitch(
                        checked = state.previewOnWifiOnly,
                        onCheckedChange = { viewModel.setPreviewOnWifiOnly(it) }
                    )
                }
            )
        }

        SectionLabel(stringResource(R.string.settings_updates))
        SitaraCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = stringResource(R.string.settings_version, state.version),
                    color = colors.mute,
                    fontSize = 13.sp,
                    fontFamily = IosFonts
                )
                Spacer(Modifier.height(10.dp))
                when (val update = state.update) {
                    is UpdateUi.Idle -> SitaraButton(
                        text = stringResource(R.string.update_check),
                        onClick = { viewModel.checkUpdate() },
                        expanded = false
                    )
                    is UpdateUi.Checking -> Text(
                        text = stringResource(R.string.update_checking),
                        color = colors.mute,
                        fontSize = 14.sp,
                        fontFamily = IosFonts
                    )
                    is UpdateUi.Available -> {
                        Text(
                            text = stringResource(R.string.update_available, update.version),
                            color = colors.acc,
                            fontSize = 14.sp,
                            fontFamily = IosFonts
                        )
                        Spacer(Modifier.height(8.dp))
                        SitaraButton(
                            text = stringResource(R.string.update_install),
                            onClick = { viewModel.installUpdate(update.url) },
                            expanded = false
                        )
                    }
                    is UpdateUi.Downloading -> Text(
                        text = stringResource(R.string.update_downloading, update.percent),
                        color = colors.mute,
                        fontSize = 14.sp,
                        fontFamily = IosFonts
                    )
                    is UpdateUi.Message -> Text(
                        text = stringResource(update.textRes),
                        color = colors.mute,
                        fontSize = 14.sp,
                        fontFamily = IosFonts
                    )
                }
            }
        }

        SectionLabel(stringResource(R.string.settings_about))
        SitaraCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SitaraRow(
                    title = stringResource(R.string.settings_gate_again),
                    isFirst = true,
                    onClick = { onGateReset() }
                )
            }
        }

    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = sitaraColors().mute,
        fontSize = 12.sp,
        fontFamily = IosFonts,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp)
    )
}

