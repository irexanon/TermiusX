package com.termiusx.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.termiusx.data.preferences.UserPreferences
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.terminal.ExtraKeyboardBar
import com.termiusx.ui.terminal.ExtraKeyboardGroup
import com.termiusx.ui.terminal.ModifierKeyState
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes

@Composable
internal fun SettingsSubScreenTopBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("btn_settings_back")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Settings",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun CustomizeKeyboardScreen(
    prefs: UserPreferences,
    viewModel: TermiVaultViewModel,
    onBack: () -> Unit
) {
    val activeScheme = remember(prefs.defaultThemeId) { TerminalThemes.byId(prefs.defaultThemeId) }
    val activeFont = remember(prefs.terminalFontId) { TerminalFontOption.fromId(prefs.terminalFontId) }
    val enabledGroups = remember(prefs.keyboardGroupsOrder) {
        ExtraKeyboardGroup.parseEnabled(prefs.keyboardGroupsOrder)
    }
    var customSymbolsDraft by remember(prefs.customExtraKeys) { mutableStateOf(prefs.customExtraKeys) }

    fun saveGroups(updated: List<ExtraKeyboardGroup>) {
        if (updated.isEmpty()) return
        viewModel.setKeyboardGroupsOrder(ExtraKeyboardGroup.serialize(updated))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SettingsSubScreenTopBar(title = "Edit Shortcut Bar", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Live toolbar preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                ExtraKeyboardBar(
                    colorScheme = activeScheme,
                    fontFamily = activeFont.fontFamily,
                    ctrlState = ModifierKeyState.OFF,
                    altState = ModifierKeyState.OFF,
                    hapticEnabled = false,
                    customExtraKeys = customSymbolsDraft,
                    keyboardGroupsOrder = prefs.keyboardGroupsOrder,
                    onToggleCtrl = {},
                    onLockCtrl = {},
                    onToggleAlt = {},
                    onLockAlt = {},
                    onSendSequence = {},
                    onSendArrow = {}
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Key groups",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )

                val orderedAll = enabledGroups + ExtraKeyboardGroup.entries.filter { it !in enabledGroups }

                orderedAll.forEach { group ->
                    val enabledIdx = enabledGroups.indexOf(group)
                    val isEnabled = enabledIdx >= 0

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = group.previewKeys,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isEnabled) {
                                IconButton(
                                    onClick = {
                                        if (enabledIdx > 0) {
                                            val list = enabledGroups.toMutableList()
                                            val item = list.removeAt(enabledIdx)
                                            list.add(enabledIdx - 1, item)
                                            saveGroups(list)
                                        }
                                    },
                                    enabled = enabledIdx > 0
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowUp,
                                        contentDescription = "Move ${group.title} up",
                                        tint = if (enabledIdx > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (enabledIdx < enabledGroups.lastIndex) {
                                            val list = enabledGroups.toMutableList()
                                            val item = list.removeAt(enabledIdx)
                                            list.add(enabledIdx + 1, item)
                                            saveGroups(list)
                                        }
                                    },
                                    enabled = enabledIdx < enabledGroups.lastIndex
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Move ${group.title} down",
                                        tint = if (enabledIdx < enabledGroups.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    )
                                }
                            }

                            Switch(
                                checked = isEnabled,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        saveGroups(enabledGroups + group)
                                    } else if (enabledGroups.size > 1) {
                                        saveGroups(enabledGroups.filterNot { it == group })
                                    }
                                },
                                colors = settingsSwitchColors()
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Custom symbols",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customSymbolsDraft,
                            onValueChange = { customSymbolsDraft = it },
                            placeholder = { Text("|, ~, /, -, _, :, &&, >, {}") },
                            label = { Text("Comma or space separated symbols") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    customSymbolsDraft = ""
                                    viewModel.setCustomExtraKeys("")
                                    viewModel.setKeyboardGroupsOrder(
                                        ExtraKeyboardGroup.serialize(ExtraKeyboardGroup.defaultOrder)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset default")
                            }
                            Button(
                                onClick = {
                                    viewModel.setCustomExtraKeys(customSymbolsDraft.trim())
                                    viewModel.postMessage("Keyboard layout saved")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Save symbols")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun settingsSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedBorderColor = MaterialTheme.colorScheme.primary,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline
)
