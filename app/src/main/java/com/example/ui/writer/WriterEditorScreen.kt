package com.example.ui.writer

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.OfficeFont
import com.example.data.model.TextAlignMode
import com.example.data.model.WriterBlock
import com.example.data.model.WriterBlockType
import com.example.data.storage.ExportFormat
import com.example.engine.common.XmlHelpers
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MerriweatherFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.WriterBlue

private val WriterPaletteColors = listOf(
    "#111827", "#185ABD", "#107C41", "#DC2626",
    "#D97706", "#7C3AED", "#4B5563", "#0891B2"
)

fun OfficeFont.toComposeFontFamily(): FontFamily = when (this) {
    OfficeFont.INTER -> InterFontFamily
    OfficeFont.MERRIWEATHER -> MerriweatherFontFamily
    OfficeFont.JETBRAINS_MONO -> JetBrainsMonoFontFamily
    OfficeFont.PLAYFAIR -> PlayfairDisplayFontFamily
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriterEditorScreen(
    viewModel: WriterViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showFontMenu by remember { mutableStateOf(false) }
    var showStyleMenu by remember { mutableStateOf(false) }
    var showAlignMenu by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }

    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingExportFormat
        pendingExportFormat = null
        if (uri != null && fmt != null) {
            viewModel.exportToUri(fmt, uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.insertImageFromUri(uri)
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.saveBlockingOnExit() }
    }

    BackHandler {
        viewModel.saveBlockingOnExit()
        onNavigateBack()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            val ready = uiState as? WriterUiState.Ready
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.saveBlockingOnExit()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("writer_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Column(
                        modifier = Modifier.clickable(enabled = ready != null) {
                            showRenameDialog = true
                        }
                    ) {
                        Text(
                            text = ready?.document?.title ?: "Writer",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ready != null) {
                            Text(
                                text = ready.saveStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (ready != null) {
                        IconButton(
                            onClick = { viewModel.undo() },
                            enabled = ready.canUndo,
                            modifier = Modifier.testTag("writer_undo")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Скасувати")
                        }
                        IconButton(
                            onClick = { viewModel.redo() },
                            enabled = ready.canRedo,
                            modifier = Modifier.testTag("writer_redo")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Повторити")
                        }
                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                modifier = Modifier.testTag("writer_export_menu")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = "Експорт")
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false }
                            ) {
                                listOf(ExportFormat.DOCX, ExportFormat.TXT, ExportFormat.PDF).forEach { fmt ->
                                    DropdownMenuItem(
                                        text = { Text("Експортувати як ${fmt.labelUk}") },
                                        onClick = {
                                            showExportMenu = false
                                            pendingExportFormat = fmt
                                            exportLauncher.launch("${ready.document.title}.${fmt.extension}")
                                        }
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Додатково")
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Зберегти зараз") },
                                    leadingIcon = { Icon(Icons.Filled.Save, null) },
                                    onClick = { showMoreMenu = false; viewModel.saveNow() }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (ready.document.showPageNumbers) "Приховати номери сторінок"
                                            else "Показувати номери сторінок"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Numbers, null) },
                                    onClick = { showMoreMenu = false; viewModel.togglePageNumbers() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Перейменувати") },
                                    onClick = { showMoreMenu = false; showRenameDialog = true }
                                )
                                ready.activeBlockId?.let { activeId ->
                                    if (ready.document.blocks.size > 1) {
                                        DropdownMenuItem(
                                            text = { Text("Видалити поточний абзац", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                showMoreMenu = false
                                                viewModel.deleteBlock(activeId)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val state = uiState) {
            WriterUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is WriterUiState.Error -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is WriterUiState.Ready -> {
                LaunchedEffect(state.pendingFocusBlockId) {
                    val target = state.pendingFocusBlockId ?: return@LaunchedEffect
                    focusRequesters[target]?.requestFocus()
                    viewModel.clearPendingFocus()
                }

                val activeBlock = state.document.blocks.find { it.id == state.activeBlockId }
                    ?: state.document.blocks.firstOrNull()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Classic Single-Row Formatting Ribbon
                    ClassicWriterToolbar(
                        activeBlock = activeBlock,
                        styleMenuExpanded = showStyleMenu,
                        fontMenuExpanded = showFontMenu,
                        alignMenuExpanded = showAlignMenu,
                        onOpenStyleMenu = { showStyleMenu = true },
                        onDismissStyleMenu = { showStyleMenu = false },
                        onSelectBlockType = {
                            viewModel.setBlockType(it)
                            showStyleMenu = false
                        },
                        onToggleBold = { viewModel.toggleBold() },
                        onToggleItalic = { viewModel.toggleItalic() },
                        onToggleUnderline = { viewModel.toggleUnderline() },
                        onDecreaseFont = { viewModel.adjustFontSize(-2f) },
                        onIncreaseFont = { viewModel.adjustFontSize(2f) },
                        onOpenFontMenu = { showFontMenu = true },
                        onDismissFontMenu = { showFontMenu = false },
                        onSelectFont = {
                            viewModel.setFont(it)
                            showFontMenu = false
                        },
                        onOpenColorPicker = { showColorDialog = true },
                        onOpenAlignMenu = { showAlignMenu = true },
                        onDismissAlignMenu = { showAlignMenu = false },
                        onSelectAlign = {
                            viewModel.setAlignment(it)
                            showAlignMenu = false
                        },
                        onToggleBulletList = {
                            val next = if (activeBlock?.type == WriterBlockType.BULLET_LIST) WriterBlockType.PARAGRAPH else WriterBlockType.BULLET_LIST
                            viewModel.setBlockType(next)
                        },
                        onToggleNumberedList = {
                            val next = if (activeBlock?.type == WriterBlockType.NUMBERED_LIST) WriterBlockType.PARAGRAPH else WriterBlockType.NUMBERED_LIST
                            viewModel.setBlockType(next)
                        },
                        onInsertTable = { showTableDialog = true },
                        onInsertImage = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Classic Document Page Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Surface(
                            modifier = Modifier
                                .widthIn(max = 780.dp)
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(4.dp),
                            color = Color.White,
                            contentColor = Color(0xFF111827),
                            border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                            shadowElevation = 1.dp
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                val blocks = state.document.blocks
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            viewModel.focusOrAddBottomParagraph()
                                        },
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    itemsIndexed(blocks, key = { _, b -> b.id }) { idx, block ->
                                        val isActive = block.id == state.activeBlockId
                                        val requester = focusRequesters.getOrPut(block.id) { FocusRequester() }
                                        val numberInList = if (block.type == WriterBlockType.NUMBERED_LIST) {
                                            var count = 1
                                            var back = idx - 1
                                            while (back >= 0 && blocks[back].type == WriterBlockType.NUMBERED_LIST) {
                                                count++
                                                back--
                                            }
                                            count
                                        } else 0

                                        WriterBlockEditor(
                                            block = block,
                                            isActive = isActive,
                                            isFirstBlock = idx == 0,
                                            numberedIndex = numberInList,
                                            focusRequester = requester,
                                            onFocus = { viewModel.setActiveBlock(block.id) },
                                            onTextChange = { viewModel.updateBlockText(block.id, it) },
                                            onTableCellChange = { r, c, v -> viewModel.updateTableCell(block.id, r, c, v) },
                                            onAddTableRow = { viewModel.addTableRow(block.id) },
                                            onAddTableCol = { viewModel.addTableColumn(block.id) },
                                            onRemoveTableRow = { viewModel.removeTableRow(block.id) },
                                            onImageCaptionChange = { viewModel.updateImageCaption(block.id, it) },
                                            onDeleteBlock = { viewModel.deleteBlock(block.id) },
                                            onMergeWithPrevious = { viewModel.mergeEmptyBlockWithPrevious(block.id) }
                                        )
                                    }
                                }

                                if (state.document.showPageNumbers) {
                                    val totalChars = state.document.blocks.sumOf { it.text.length + 40 }
                                    val estimatedPages = (totalChars / 1800).coerceAtLeast(1)
                                    HorizontalDivider(color = Color(0xFFE5E7EB))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFFFAFAFA))
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Слів: ${
                                                state.document.blocks.sumOf { b ->
                                                    b.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                                                }
                                            }",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF6B7280)
                                        )
                                        Text(
                                            text = "Стор. 1 з $estimatedPages",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF6B7280)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showRenameDialog) {
                    var titleInput by remember(state.document.title) { mutableStateOf(state.document.title) }
                    AlertDialog(
                        onDismissRequest = { showRenameDialog = false },
                        title = { Text("Назва документа") },
                        text = {
                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.renameTitle(titleInput)
                                showRenameDialog = false
                            }) { Text("Зберегти") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRenameDialog = false }) { Text("Скасувати") }
                        }
                    )
                }

                if (showTableDialog) {
                    var rowsCount by remember { mutableStateOf(3) }
                    var colsCount by remember { mutableStateOf(3) }
                    AlertDialog(
                        onDismissRequest = { showTableDialog = false },
                        title = { Text("Вставити таблицю") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Рядків: $rowsCount")
                                    Row {
                                        TextButton(onClick = { if (rowsCount > 1) rowsCount-- }) { Text("-") }
                                        TextButton(onClick = { if (rowsCount < 10) rowsCount++ }) { Text("+") }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Стовпців: $colsCount")
                                    Row {
                                        TextButton(onClick = { if (colsCount > 1) colsCount-- }) { Text("-") }
                                        TextButton(onClick = { if (colsCount < 6) colsCount++ }) { Text("+") }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.insertTable(rowsCount, colsCount)
                                showTableDialog = false
                            }) { Text("Вставити") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showTableDialog = false }) { Text("Скасувати") }
                        }
                    )
                }

                if (showColorDialog) {
                    AlertDialog(
                        onDismissRequest = { showColorDialog = false },
                        title = { Text("Колір тексту") },
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                WriterPaletteColors.forEach { hex ->
                                    val c = Color(XmlHelpers.parseColorSafe(hex))
                                    val selected = activeBlock?.textColorHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) WriterBlue else Color.LightGray,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                viewModel.setTextColor(hex)
                                                showColorDialog = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showColorDialog = false }) { Text("Закрити") }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicWriterToolbar(
    activeBlock: WriterBlock?,
    styleMenuExpanded: Boolean,
    fontMenuExpanded: Boolean,
    alignMenuExpanded: Boolean,
    onOpenStyleMenu: () -> Unit,
    onDismissStyleMenu: () -> Unit,
    onSelectBlockType: (WriterBlockType) -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onOpenFontMenu: () -> Unit,
    onDismissFontMenu: () -> Unit,
    onSelectFont: (OfficeFont) -> Unit,
    onOpenColorPicker: () -> Unit,
    onOpenAlignMenu: () -> Unit,
    onDismissAlignMenu: () -> Unit,
    onSelectAlign: (TextAlignMode) -> Unit,
    onToggleBulletList: () -> Unit,
    onToggleNumberedList: () -> Unit,
    onInsertTable: () -> Unit,
    onInsertImage: () -> Unit
) {
    val styleLabel = when (activeBlock?.type) {
        WriterBlockType.HEADING_1 -> "Заголовок 1"
        WriterBlockType.HEADING_2 -> "Заголовок 2"
        WriterBlockType.HEADING_3 -> "Заголовок 3"
        else -> "Звичайний"
    }

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ToolbarIconToggle(
                selected = activeBlock?.bold == true,
                onClick = onToggleBold,
                icon = Icons.Filled.FormatBold,
                contentDescription = "Жирний",
                tag = "writer_bold"
            )
            ToolbarIconToggle(
                selected = activeBlock?.italic == true,
                onClick = onToggleItalic,
                icon = Icons.Filled.FormatItalic,
                contentDescription = "Курсив",
                tag = "writer_italic"
            )
            ToolbarIconToggle(
                selected = activeBlock?.underline == true,
                onClick = onToggleUnderline,
                icon = Icons.Filled.FormatUnderlined,
                contentDescription = "Підкреслений",
                tag = "writer_underline"
            )

            // Classic Text Color A with underline bar
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenColorPicker() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "A",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(3.dp)
                        .background(Color(XmlHelpers.parseColorSafe(activeBlock?.textColorHex ?: "#111827")))
                )
            }

            VerticalDivider(modifier = Modifier.height(22.dp).padding(horizontal = 4.dp))

            // Style Dropdown
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenStyleMenu() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(styleLabel, style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.Filled.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = styleMenuExpanded, onDismissRequest = onDismissStyleMenu) {
                    listOf(
                        WriterBlockType.PARAGRAPH to "Звичайний текст",
                        WriterBlockType.HEADING_1 to "Заголовок 1",
                        WriterBlockType.HEADING_2 to "Заголовок 2",
                        WriterBlockType.HEADING_3 to "Заголовок 3"
                    ).forEach { (type, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { onSelectBlockType(type) })
                    }
                }
            }

            // Font Dropdown
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenFontMenu() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeBlock?.font?.displayName ?: "Inter", style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.Filled.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = fontMenuExpanded, onDismissRequest = onDismissFontMenu) {
                    OfficeFont.entries.forEach { font ->
                        DropdownMenuItem(text = { Text(font.displayName) }, onClick = { onSelectFont(font) })
                    }
                }
            }

            // Size - / +
            Text(
                "A-",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onDecreaseFont() }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )
            Text(
                "${activeBlock?.fontSizeSp?.toInt() ?: 16}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            Text(
                "A+",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onIncreaseFont() }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )

            VerticalDivider(modifier = Modifier.height(22.dp).padding(horizontal = 4.dp))

            // Alignment Dropdown
            Box {
                val alignIcon = when (activeBlock?.align) {
                    TextAlignMode.CENTER -> Icons.Filled.FormatAlignCenter
                    TextAlignMode.END -> Icons.AutoMirrored.Filled.FormatAlignRight
                    TextAlignMode.JUSTIFY -> Icons.Filled.FormatAlignJustify
                    else -> Icons.AutoMirrored.Filled.FormatAlignLeft
                }
                IconButton(onClick = onOpenAlignMenu, modifier = Modifier.size(36.dp)) {
                    Icon(alignIcon, "Вирівнювання", modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = alignMenuExpanded, onDismissRequest = onDismissAlignMenu) {
                    listOf(
                        TextAlignMode.START to "Ліворуч",
                        TextAlignMode.CENTER to "По центру",
                        TextAlignMode.END to "Праворуч",
                        TextAlignMode.JUSTIFY to "За шириною"
                    ).forEach { (mode, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { onSelectAlign(mode) })
                    }
                }
            }

            ToolbarIconToggle(
                selected = activeBlock?.type == WriterBlockType.BULLET_LIST,
                onClick = onToggleBulletList,
                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                contentDescription = "Маркований список",
                tag = "writer_bullet_list"
            )
            ToolbarIconToggle(
                selected = activeBlock?.type == WriterBlockType.NUMBERED_LIST,
                onClick = onToggleNumberedList,
                icon = Icons.Filled.FormatListNumbered,
                contentDescription = "Нумерований список",
                tag = "writer_numbered_list"
            )

            VerticalDivider(modifier = Modifier.height(22.dp).padding(horizontal = 4.dp))

            IconButton(onClick = onInsertTable, modifier = Modifier.size(36.dp).testTag("writer_insert_table")) {
                Icon(Icons.Filled.TableChart, contentDescription = "Вставити таблицю", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onInsertImage, modifier = Modifier.size(36.dp).testTag("writer_insert_image")) {
                Icon(Icons.Filled.Image, contentDescription = "Вставити зображення", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ToolbarIconToggle(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tag: String
) {
    Surface(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .testTag(tag),
        color = if (selected) WriterBlue.copy(alpha = 0.14f) else Color.Transparent,
        shape = RoundedCornerShape(6.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) WriterBlue else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WriterBlockEditor(
    block: WriterBlock,
    isActive: Boolean,
    isFirstBlock: Boolean,
    numberedIndex: Int,
    focusRequester: FocusRequester,
    onFocus: () -> Unit,
    onTextChange: (String) -> Unit,
    onTableCellChange: (Int, Int, String) -> Unit,
    onAddTableRow: () -> Unit,
    onAddTableCol: () -> Unit,
    onRemoveTableRow: () -> Unit,
    onImageCaptionChange: (String) -> Unit,
    onDeleteBlock: () -> Unit,
    onMergeWithPrevious: () -> Unit
) {
    when (block.type) {
        WriterBlockType.TABLE -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) WriterBlue else Color(0xFFD1D5DB),
                        shape = RoundedCornerShape(4.dp)
                    )
                    .padding(6.dp)
            ) {
                if (isActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onAddTableRow) { Text("+ Рядок", fontSize = 11.sp) }
                        TextButton(onClick = onAddTableCol) { Text("+ Стовп.", fontSize = 11.sp) }
                        TextButton(onClick = onRemoveTableRow) { Text("- Рядок", fontSize = 11.sp) }
                        IconButton(onClick = onDeleteBlock, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.DeleteOutline, "Видалити таблицю", tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                block.tableRows.forEachIndexed { rIdx, row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        row.forEachIndexed { cIdx, cellVal ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (rIdx == 0) Color(0xFFF3F4F6) else Color.White)
                                    .border(0.5.dp, Color(0xFFD1D5DB))
                                    .padding(6.dp)
                            ) {
                                BasicTextField(
                                    value = cellVal,
                                    onValueChange = { onTableCellChange(rIdx, cIdx, it) },
                                    textStyle = TextStyle(
                                        color = Color(0xFF111827),
                                        fontSize = 13.sp,
                                        fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (it.isFocused) onFocus() }
                                )
                            }
                        }
                    }
                }
            }
        }

        WriterBlockType.IMAGE -> {
            val bitmap = remember(block.imagePath) {
                block.imagePath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = block.imageCaption.ifBlank { "Зображення документа" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .background(Color(0xFFF3F4F6)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Зображення недоступне", color = Color(0xFF6B7280))
                        }
                    }
                    IconButton(
                        onClick = onDeleteBlock,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .size(28.dp)
                    ) {
                        Icon(Icons.Filled.Close, "Видалити зображення", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                BasicTextField(
                    value = block.imageCaption,
                    onValueChange = onImageCaptionChange,
                    textStyle = TextStyle(
                        color = Color(0xFF4B5563),
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center
                    ),
                    decorationBox = { inner ->
                        if (block.imageCaption.isEmpty()) {
                            Text(
                                "Підпис до зображення...",
                                color = Color(0xFF9CA3AF),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (it.isFocused) onFocus() }
                )
            }
        }

        else -> {
            val textColor = Color(XmlHelpers.parseColorSafe(block.textColorHex, android.graphics.Color.parseColor("#111827")))
            val textAlign = when (block.align) {
                TextAlignMode.START -> TextAlign.Start
                TextAlignMode.CENTER -> TextAlign.Center
                TextAlignMode.END -> TextAlign.End
                TextAlignMode.JUSTIFY -> TextAlign.Justify
            }
            val textStyle = TextStyle(
                color = textColor,
                fontSize = block.fontSizeSp.sp,
                fontFamily = block.font.toComposeFontFamily(),
                fontWeight = if (block.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (block.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (block.underline) TextDecoration.Underline else TextDecoration.None,
                textAlign = textAlign,
                lineHeight = (block.fontSizeSp * 1.4f).sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (block.type == WriterBlockType.BULLET_LIST) {
                    Text(
                        text = "•",
                        style = textStyle,
                        modifier = Modifier.padding(start = 8.dp, end = 10.dp)
                    )
                } else if (block.type == WriterBlockType.NUMBERED_LIST) {
                    Text(
                        text = "$numberedIndex.",
                        style = textStyle,
                        modifier = Modifier.padding(start = 6.dp, end = 8.dp)
                    )
                }

                BasicTextField(
                    value = block.text,
                    onValueChange = onTextChange,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(WriterBlue),
                    decorationBox = { inner ->
                        if (block.text.isEmpty() && isFirstBlock) {
                            Text(
                                text = "Почніть вводити текст...",
                                style = textStyle.copy(color = Color(0xFF9CA3AF))
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { if (it.isFocused) onFocus() }
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.Backspace &&
                                block.text.isEmpty() && !isFirstBlock
                            ) {
                                onMergeWithPrevious()
                                true
                            } else false
                        }
                )
            }
        }
    }
}
