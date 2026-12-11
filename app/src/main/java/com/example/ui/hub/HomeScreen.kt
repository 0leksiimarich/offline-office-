package com.example.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.OfficeDocumentEntity
import com.example.data.model.DocumentType
import com.example.data.storage.ExportFormat
import com.example.ui.theme.SheetsGreen
import com.example.ui.theme.SlidesAmber
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WriterBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    recentDocs: List<OfficeDocumentEntity>,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onCreateWithType: (DocumentType) -> Unit,
    onOpenExternalFile: () -> Unit,
    onOpenDocument: (OfficeDocumentEntity) -> Unit,
    onRenameDocument: (String, String) -> Unit,
    onDuplicateDocument: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onExportDocument: (OfficeDocumentEntity, ExportFormat) -> Unit,
    onViewAllFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "Offline Office",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            actions = {
                IconButton(
                    onClick = onOpenExternalFile,
                    modifier = Modifier.testTag("home_open_file_top")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = "Відкрити файл"
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("home_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (themeMode == ThemeMode.DARK) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = "Перемкнути тему"
                    )
                }
            }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Three classic Office editor cards
            item {
                Text(
                    text = "Створити",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClassicEditorTile(
                        title = "Writer",
                        subtitle = "Документ",
                        formatHint = "DOCX • PDF",
                        accent = WriterBlue,
                        icon = Icons.Filled.Description,
                        onClick = { onCreateWithType(DocumentType.WRITER) },
                        modifier = Modifier.weight(1f).testTag("module_card_writer")
                    )
                    ClassicEditorTile(
                        title = "Sheets",
                        subtitle = "Таблиця",
                        formatHint = "XLSX • CSV",
                        accent = SheetsGreen,
                        icon = Icons.Filled.TableChart,
                        onClick = { onCreateWithType(DocumentType.SHEETS) },
                        modifier = Modifier.weight(1f).testTag("module_card_sheets")
                    )
                    ClassicEditorTile(
                        title = "Slides",
                        subtitle = "Презентація",
                        formatHint = "PPTX • PDF",
                        accent = SlidesAmber,
                        icon = Icons.Filled.Slideshow,
                        onClick = { onCreateWithType(DocumentType.SLIDES) },
                        modifier = Modifier.weight(1f).testTag("module_card_slides")
                    )
                }
            }

            // Standard Create & Open action bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onCreateWithType(DocumentType.WRITER) },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("home_create_new_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Новий файл")
                    }
                    OutlinedButton(
                        onClick = onOpenExternalFile,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("home_open_file_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Відкрити файл")
                    }
                }
            }

            // Recent Documents
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Нещодавні документи",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (recentDocs.isNotEmpty()) {
                        TextButton(onClick = onViewAllFiles) {
                            Text("Усі файли")
                        }
                    }
                }
            }

            if (recentDocs.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Немає нещодавніх документів",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Оберіть Writer, Sheets або Slides вище, щоб створити новий файл, або відкрийте наявний із пам'яті пристрою.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(recentDocs, key = { it.id }) { doc ->
                    DocumentListCard(
                        doc = doc,
                        onOpen = { onOpenDocument(doc) },
                        onRename = { newTitle -> onRenameDocument(doc.id, newTitle) },
                        onDuplicate = { onDuplicateDocument(doc.id) },
                        onTogglePin = { onTogglePin(doc.id) },
                        onDelete = { onDeleteDocument(doc.id) },
                        onRequestExport = { fmt -> onExportDocument(doc, fmt) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicEditorTile(
    title: String,
    subtitle: String,
    formatHint: String,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatHint,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}
