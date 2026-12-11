package com.example.ui.hub

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.OfficeDocumentEntity
import com.example.data.model.DocumentType
import com.example.data.storage.ExportFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    files: List<OfficeDocumentEntity>,
    selectedFilter: DocumentType?,
    sortOrder: FileSortOrder,
    onSelectFilter: (DocumentType?) -> Unit,
    onChangeSortOrder: (FileSortOrder) -> Unit,
    onCreateNew: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenDocument: (OfficeDocumentEntity) -> Unit,
    onRenameDocument: (String, String) -> Unit,
    onDuplicateDocument: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onExportDocument: (OfficeDocumentEntity, ExportFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = "Мої файли",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    TextButton(
                        onClick = onOpenExternal,
                        modifier = Modifier.testTag("files_import_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Імпорт")
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }) {
                            Icon(Icons.Filled.Sort, contentDescription = "Сортування")
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            FileSortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.labelUk) },
                                    onClick = {
                                        onChangeSortOrder(order)
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { onSelectFilter(null) },
                    label = { Text("Усі") }
                )
                DocumentType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedFilter == type,
                        onClick = { onSelectFilter(if (selectedFilter == type) null else type) },
                        label = { Text(type.name) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (files.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Файлів не знайдено", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Натисніть «+», щоб створити документ, або «Імпорт», щоб відкрити файл із пристрою.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(files, key = { it.id }) { doc ->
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

        FloatingActionButton(
            onClick = onCreateNew,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("files_fab_create")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Створити файл")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    query: String,
    typeFilter: DocumentType?,
    results: List<OfficeDocumentEntity>,
    onQueryChange: (String) -> Unit,
    onTypeFilterChange: (DocumentType?) -> Unit,
    onOpenDocument: (OfficeDocumentEntity) -> Unit,
    onRenameDocument: (String, String) -> Unit,
    onDuplicateDocument: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onExportDocument: (OfficeDocumentEntity, ExportFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "Пошук",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Пошук за назвою або вмістом...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Очистити")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_input")
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = typeFilter == null,
                onClick = { onTypeFilterChange(null) },
                label = { Text("Усі типи") }
            )
            DocumentType.entries.forEach { type ->
                FilterChip(
                    selected = typeFilter == type,
                    onClick = { onTypeFilterChange(if (typeFilter == type) null else type) },
                    label = { Text(type.labelUk) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (results.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Нічого не знайдено", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Спробуйте інший запит або змініть фільтр.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(results, key = { it.id }) { doc ->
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
}
