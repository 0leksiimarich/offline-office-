package com.example.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.OfficeFont
import com.example.data.settings.OfficeSettings
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    settings: OfficeSettings,
    totalDocumentsCount: Int,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAutoSaveEnabled: (Boolean) -> Unit,
    onSetAutoSaveInterval: (Int) -> Unit,
    onSetDefaultFont: (OfficeFont) -> Unit,
    onSetShowPageNumbers: (Boolean) -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Text("Налаштування", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Усі дані зберігаються виключно локально на вашому пристрої.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Theme card
        item {
            SettingsCard(
                title = "Зовнішній вигляд",
                icon = Icons.Filled.DarkMode
            ) {
                Text(
                    "Тема оформлення",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ThemeMode.SYSTEM to "Системна",
                        ThemeMode.LIGHT to "Світла",
                        ThemeMode.DARK to "Темна"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("theme_chip_${mode.name}")
                        )
                    }
                }
            }
        }

        // Auto-save card
        item {
            SettingsCard(
                title = "Автоматичне збереження",
                icon = Icons.Filled.Save
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Автозбереження документів", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Автоматично зберігати зміни під час редагування",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoSaveEnabled,
                        onCheckedChange = onSetAutoSaveEnabled
                    )
                }
                if (settings.autoSaveEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text("Інтервал автозбереження", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 5, 10).forEach { sec ->
                            FilterChip(
                                selected = settings.autoSaveIntervalSec == sec,
                                onClick = { onSetAutoSaveInterval(sec) },
                                label = { Text("${sec} с") }
                            )
                        }
                    }
                }
            }
        }

        // Writer defaults
        item {
            SettingsCard(
                title = "Параметри Writer",
                icon = Icons.Filled.TextFields
            ) {
                Text("Шрифт за замовчуванням", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OfficeFont.entries.chunked(2).forEach { rowFonts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowFonts.forEach { font ->
                                FilterChip(
                                    selected = settings.defaultFont == font,
                                    onClick = { onSetDefaultFont(font) },
                                    label = { Text(font.displayName) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.FormatListNumbered, null)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Нумерація сторінок", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Додавати номери сторінок у нові документи",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.showPageNumbersByDefault,
                        onCheckedChange = onSetShowPageNumbers
                    )
                }
            }
        }

        // Backup & Restore card
        item {
            SettingsCard(
                title = "Резервне копіювання та відновлення",
                icon = Icons.Filled.Backup
            ) {
                Text(
                    "Створіть повну автономну ZIP-копію всіх документів і зображень або відновіть їх із файлу резервної копії.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCreateBackup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_backup_export")
                    ) {
                        Icon(Icons.Filled.Backup, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Експорт копії")
                    }
                    OutlinedButton(
                        onClick = onRestoreBackup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_backup_restore")
                    ) {
                        Icon(Icons.Filled.Restore, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Відновити")
                    }
                }
            }
        }

        // About offline mode
        item {
            SettingsCard(
                title = "Про застосунок",
                icon = Icons.Filled.Info
            ) {
                Text("Offline Office • Версія 1.0", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Збережено документів у локальній базі: $totalDocumentsCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Підтримувані формати: DOCX, TXT, XLSX, CSV, PPTX, PDF. Без інтернету, без хмари, без реєстрації.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
