package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CellAlign
import com.example.data.model.CellNumberFormat
import com.example.data.model.SheetChart
import com.example.data.model.SheetChartType
import com.example.data.storage.ExportFormat
import com.example.engine.common.XmlHelpers
import com.example.engine.sheets.CellCoords
import com.example.engine.sheets.FormulaEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SheetsGreen

private val SheetFillPalette = listOf(
    null to "Без заливки",
    "#FEF3C7" to "Жовтий",
    "#DBEAFE" to "Блакитний",
    "#D1FAE5" to "Зелений",
    "#FCE7F3" to "Рожевий",
    "#F1F5F9" to "Сірий"
)

private val ChartPalette = listOf(
    Color(0xFF2563EB),
    Color(0xFF059669),
    Color(0xFFEA580C),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFF0891B2)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SheetsEditorScreen(
    viewModel: SheetsViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val formulaFocusRequester = remember { FocusRequester() }

    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showFormulaMenu by remember { mutableStateOf(false) }
    var showFormatMenu by remember { mutableStateOf(false) }
    var showFillDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showChartsSheet by remember { mutableStateOf(false) }
    var showAddChartDialog by remember { mutableStateOf(false) }
    var showRenameDocDialog by remember { mutableStateOf(false) }
    var showRenameTabDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingExportFormat
        pendingExportFormat = null
        if (uri != null && fmt != null) {
            viewModel.exportToUri(fmt, uri)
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
            val ready = uiState as? SheetsUiState.Ready
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.saveBlockingOnExit()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("sheets_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Column(
                        modifier = Modifier.clickable(enabled = ready != null) {
                            showRenameDocDialog = true
                        }
                    ) {
                        Text(
                            text = ready?.document?.title ?: "Sheets",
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
                            onClick = { showChartsSheet = true },
                            modifier = Modifier.testTag("sheets_charts_button")
                        ) {
                            Icon(Icons.Filled.BarChart, contentDescription = "Діаграми")
                        }
                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                modifier = Modifier.testTag("sheets_export_menu")
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = "Експорт")
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false }
                            ) {
                                listOf(ExportFormat.XLSX, ExportFormat.CSV, ExportFormat.PDF).forEach { fmt ->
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
                                Icon(Icons.Filled.MoreVert, contentDescription = "Ще")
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
                                    text = { Text("Додати 10 рядків") },
                                    onClick = { showMoreMenu = false; viewModel.addMoreRows(10) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Додати 4 стовпці") },
                                    onClick = { showMoreMenu = false; viewModel.addMoreCols(4) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Перейменувати аркуш") },
                                    onClick = { showMoreMenu = false; showRenameTabDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Видалити аркуш") },
                                    onClick = { showMoreMenu = false; viewModel.deleteActiveSheet() }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val state = uiState) {
            SheetsUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is SheetsUiState.Error -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is SheetsUiState.Ready -> {
                val activeSheet = state.document.sheets.getOrElse(state.document.activeSheetIndex) {
                    state.document.sheets.first()
                }
                val selectedCell = activeSheet.cells[state.selectedCellKey]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Classic Formula Bar
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = state.selectedCellKey,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SheetsGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showFormulaMenu = true },
                                    modifier = Modifier.size(34.dp).testTag("sheets_fx_button")
                                ) {
                                    Icon(Icons.Filled.Functions, "Формули", tint = SheetsGreen)
                                }
                                DropdownMenu(
                                    expanded = showFormulaMenu,
                                    onDismissRequest = { showFormulaMenu = false }
                                ) {
                                    listOf(
                                        "SUM(A1:A5)" to "SUM — Сума діапазону",
                                        "AVERAGE(A1:A5)" to "AVERAGE — Середнє",
                                        "MIN(A1:A5)" to "MIN — Мінімум",
                                        "MAX(A1:A5)" to "MAX — Максимум",
                                        "COUNT(A1:A5)" to "COUNT — Кількість чисел",
                                        "IF(A1>10,\"Так\",\"Ні\")" to "IF — Умова",
                                        "ROUND(A1,2)" to "ROUND — Округлення",
                                        "PRODUCT(A1:A5)" to "PRODUCT — Добуток",
                                        "CONCATENATE(A1,\" \",B1)" to "CONCATENATE — Об'єднання"
                                    ).forEach { (tpl, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                showFormulaMenu = false
                                                viewModel.appendFormulaTemplate(tpl)
                                                formulaFocusRequester.requestFocus()
                                            }
                                        )
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                BasicTextField(
                                    value = state.formulaInput,
                                    onValueChange = { viewModel.updateFormulaInput(it) },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 14.sp
                                    ),
                                    cursorBrush = SolidColor(SheetsGreen),
                                    decorationBox = { inner ->
                                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                                            if (state.formulaInput.isEmpty()) {
                                                Text(
                                                    "Введіть текст, число або формулу (=SUM(...))",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(formulaFocusRequester)
                                        .testTag("sheets_formula_input")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Classic Formatting & Data Toolbar
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.toggleBold() },
                                modifier = Modifier.size(34.dp).testTag("sheets_bold")
                            ) {
                                Icon(
                                    Icons.Filled.FormatBold,
                                    "Жирний",
                                    tint = if (selectedCell?.bold == true) SheetsGreen else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleItalic() },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Filled.FormatItalic,
                                    "Курсив",
                                    tint = if (selectedCell?.italic == true) SheetsGreen else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(onClick = { showFillDialog = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Filled.FormatColorFill, "Заливка", modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { viewModel.setCellAlign(CellAlign.START) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, "Ліворуч", modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { viewModel.setCellAlign(CellAlign.CENTER) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Filled.FormatAlignCenter, "По центру", modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { viewModel.setCellAlign(CellAlign.END) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.FormatAlignRight, "Праворуч", modifier = Modifier.size(19.dp))
                            }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { showFormatMenu = true }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(selectedCell?.numberFormat?.labelUk ?: "Формат", style = MaterialTheme.typography.labelSmall)
                                    Icon(Icons.Filled.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = showFormatMenu, onDismissRequest = { showFormatMenu = false }) {
                                    CellNumberFormat.entries.forEach { fmt ->
                                        DropdownMenuItem(
                                            text = { Text(fmt.labelUk) },
                                            onClick = {
                                                showFormatMenu = false
                                                viewModel.setNumberFormat(fmt)
                                            }
                                        )
                                    }
                                }
                            }

                            VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 3.dp))

                            IconButton(onClick = { viewModel.copySelectedCell() }, modifier = Modifier.size(34.dp).testTag("sheets_copy")) {
                                Icon(Icons.Filled.ContentCopy, "Копіювати", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { viewModel.pasteToSelectedCell() },
                                enabled = state.clipboardCell != null,
                                modifier = Modifier.size(34.dp).testTag("sheets_paste")
                            ) {
                                Icon(Icons.Filled.ContentPaste, "Вставити", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.clearSelectedCell() }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Filled.Clear, "Очистити", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.sortBySelectedColumn(true) }, modifier = Modifier.size(34.dp).testTag("sheets_sort_asc")) {
                                Icon(Icons.Filled.ArrowUpward, "Сортувати А-Я", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { viewModel.sortBySelectedColumn(false) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Filled.ArrowDownward, "Сортувати Я-А", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { showFilterDialog = true }, modifier = Modifier.size(34.dp).testTag("sheets_filter")) {
                                Icon(
                                    Icons.Filled.FilterList,
                                    "Фільтр",
                                    tint = if (state.filter != null) SheetsGreen else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Active filter banner
                    state.filter?.let { filter ->
                        InputChip(
                            selected = true,
                            onClick = { viewModel.clearFilter() },
                            label = {
                                Text("Фільтр: ${CellCoords.colIndexToName(filter.columnIndex)} містить «${filter.query}» (скинути)")
                            },
                            trailingIcon = { Icon(Icons.Filled.Clear, null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Classic Spreadsheet Grid
                    val hScroll = rememberScrollState()
                    val cellWidth = 96.dp
                    val rowHeaderWidth = 42.dp
                    val rowHeight = 36.dp

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color.White)
                    ) {
                        // Sticky Column Headers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF3F4F6))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(rowHeaderWidth)
                                    .height(28.dp)
                                    .border(0.5.dp, Color(0xFFD1D5DB)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("", fontSize = 11.sp)
                            }
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                for (c in 0 until activeSheet.colCount) {
                                    val colName = CellCoords.colIndexToName(c)
                                    val isColSelected = CellCoords.parseCellRef(state.selectedCellKey)?.first == c
                                    Box(
                                        modifier = Modifier
                                            .width(cellWidth)
                                            .height(28.dp)
                                            .background(if (isColSelected) SheetsGreen.copy(alpha = 0.14f) else Color(0xFFF3F4F6))
                                            .border(0.5.dp, Color(0xFFD1D5DB)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = colName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isColSelected) SheetsGreen else Color(0xFF374151)
                                        )
                                    }
                                }
                            }
                        }

                        // Rows
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            items(state.visibleRowIndices, key = { it }) { r ->
                                val isRowSelected = CellCoords.parseCellRef(state.selectedCellKey)?.second == r
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .width(rowHeaderWidth)
                                            .height(rowHeight)
                                            .background(if (isRowSelected) SheetsGreen.copy(alpha = 0.14f) else Color(0xFFF9FAFB))
                                            .border(0.5.dp, Color(0xFFD1D5DB)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${r + 1}",
                                            fontSize = 12.sp,
                                            color = if (isRowSelected) SheetsGreen else Color(0xFF4B5563)
                                        )
                                    }

                                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                        for (c in 0 until activeSheet.colCount) {
                                            val key = CellCoords.cellKey(c, r)
                                            val cell = activeSheet.cells[key]
                                            val display = state.evaluatedDisplay[key].orEmpty()
                                            val isSelected = key == state.selectedCellKey
                                            val bgColor = cell?.bgColorHex?.let {
                                                Color(XmlHelpers.parseColorSafe(it, android.graphics.Color.WHITE))
                                            } ?: Color.White

                                            Box(
                                                modifier = Modifier
                                                    .width(cellWidth)
                                                    .height(rowHeight)
                                                    .background(bgColor)
                                                    .border(
                                                        width = if (isSelected) 2.dp else 0.5.dp,
                                                        color = if (isSelected) SheetsGreen else Color(0xFFE5E7EB)
                                                    )
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (isSelected) {
                                                                formulaFocusRequester.requestFocus()
                                                            } else {
                                                                viewModel.selectCell(key)
                                                            }
                                                        },
                                                        onDoubleClick = {
                                                            viewModel.selectCell(key)
                                                            formulaFocusRequester.requestFocus()
                                                        }
                                                    )
                                                    .padding(horizontal = 6.dp)
                                                    .testTag("cell_$key"),
                                                contentAlignment = when (cell?.align ?: CellAlign.START) {
                                                    CellAlign.START -> Alignment.CenterStart
                                                    CellAlign.CENTER -> Alignment.Center
                                                    CellAlign.END -> Alignment.CenterEnd
                                                }
                                            ) {
                                                Text(
                                                    text = display,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (cell?.bold == true) FontWeight.Bold else FontWeight.Normal,
                                                    fontStyle = if (cell?.italic == true) FontStyle.Italic else FontStyle.Normal,
                                                    color = if (display.startsWith("#")) Color(0xFFDC2626) else Color(0xFF111827),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Classic Bottom Worksheet Tabs Bar
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.document.sheets.forEachIndexed { idx, tab ->
                                val selected = idx == state.document.activeSheetIndex
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    shape = RoundedCornerShape(4.dp),
                                    border = if (selected) BorderStroke(1.dp, SheetsGreen) else null,
                                    modifier = Modifier
                                        .clickable { viewModel.selectSheet(idx) }
                                        .testTag("sheet_tab_$idx")
                                ) {
                                    Text(
                                        text = tab.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) SheetsGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.addSheet() },
                                modifier = Modifier.size(32.dp).testTag("sheets_add_tab")
                            ) {
                                Icon(Icons.Filled.Add, "Новий аркуш", tint = SheetsGreen, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Dialogs & Sheets
                if (showFillDialog) {
                    AlertDialog(
                        onDismissRequest = { showFillDialog = false },
                        title = { Text("Заливка клітинки ${state.selectedCellKey}") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SheetFillPalette.forEach { (hex, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                viewModel.setCellBgColor(hex)
                                                showFillDialog = false
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (hex != null) Color(XmlHelpers.parseColorSafe(hex))
                                                    else Color.White
                                                )
                                                .border(1.dp, Color.Gray, CircleShape)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(label)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showFillDialog = false }) { Text("Закрити") }
                        }
                    )
                }

                if (showFilterDialog) {
                    var filterQuery by remember { mutableStateOf(state.filter?.query ?: "") }
                    val colName = CellCoords.colIndexToName(CellCoords.parseCellRef(state.selectedCellKey)?.first ?: 0)
                    AlertDialog(
                        onDismissRequest = { showFilterDialog = false },
                        title = { Text("Фільтр за стовпцем $colName") },
                        text = {
                            OutlinedTextField(
                                value = filterQuery,
                                onValueChange = { filterQuery = it },
                                label = { Text("Містить текст або число") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.applyFilterOnSelectedColumn(filterQuery)
                                showFilterDialog = false
                            }) { Text("Застосувати") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                viewModel.clearFilter()
                                showFilterDialog = false
                            }) { Text("Скинути") }
                        }
                    )
                }

                if (showRenameDocDialog) {
                    var titleInput by remember(state.document.title) { mutableStateOf(state.document.title) }
                    AlertDialog(
                        onDismissRequest = { showRenameDocDialog = false },
                        title = { Text("Назва таблиці") },
                        text = {
                            OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, singleLine = true)
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.renameTitle(titleInput)
                                showRenameDocDialog = false
                            }) { Text("Зберегти") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRenameDocDialog = false }) { Text("Скасувати") }
                        }
                    )
                }

                if (showRenameTabDialog) {
                    var tabInput by remember(activeSheet.name) { mutableStateOf(activeSheet.name) }
                    AlertDialog(
                        onDismissRequest = { showRenameTabDialog = false },
                        title = { Text("Назва аркуша") },
                        text = {
                            OutlinedTextField(value = tabInput, onValueChange = { tabInput = it }, singleLine = true)
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.renameActiveSheet(tabInput)
                                showRenameTabDialog = false
                            }) { Text("Зберегти") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRenameTabDialog = false }) { Text("Скасувати") }
                        }
                    )
                }

                if (showChartsSheet) {
                    val engine = remember(state.document) {
                        FormulaEngine(state.document.sheets, state.document.activeSheetIndex)
                    }
                    ModalBottomSheet(onDismissRequest = { showChartsSheet = false }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Діаграми аркуша", style = MaterialTheme.typography.titleLarge)
                                Button(onClick = { showAddChartDialog = true }) {
                                    Icon(Icons.Filled.Add, null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Створити")
                                }
                            }

                            if (activeSheet.charts.isEmpty()) {
                                Text(
                                    "Натисніть «Створити», щоб побудувати стовпчасту, лінійну або кругову діаграму за діапазонами клітинок (наприклад A1:A5 та B1:B5).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            } else {
                                activeSheet.charts.forEach { chart ->
                                    ChartPreviewCard(
                                        chart = chart,
                                        sheetIndex = state.document.activeSheetIndex,
                                        engine = engine,
                                        onDelete = { viewModel.deleteChart(chart.id) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }

                if (showAddChartDialog) {
                    var cTitle by remember { mutableStateOf("Діаграма 1") }
                    var cType by remember { mutableStateOf(SheetChartType.BAR) }
                    var cLabels by remember { mutableStateOf("A1:A5") }
                    var cValues by remember { mutableStateOf("B1:B5") }

                    AlertDialog(
                        onDismissRequest = { showAddChartDialog = false },
                        title = { Text("Нова діаграма") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = cTitle,
                                    onValueChange = { cTitle = it },
                                    label = { Text("Назва діаграми") },
                                    singleLine = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SheetChartType.entries.forEach { t ->
                                        FilterChip(
                                            selected = cType == t,
                                            onClick = { cType = t },
                                            label = { Text(t.labelUk, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = cLabels,
                                    onValueChange = { cLabels = it },
                                    label = { Text("Діапазон підписів (напр. A1:A5)") },
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = cValues,
                                    onValueChange = { cValues = it },
                                    label = { Text("Діапазон значень (напр. B1:B5)") },
                                    singleLine = true
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.addChart(cTitle, cType, cLabels, cValues)
                                showAddChartDialog = false
                            }) { Text("Додати") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAddChartDialog = false }) { Text("Скасувати") }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartPreviewCard(
    chart: SheetChart,
    sheetIndex: Int,
    engine: FormulaEngine,
    onDelete: () -> Unit
) {
    val labels = remember(chart, engine) {
        CellCoords.expandRange(chart.labelRange).map { engine.evaluateCellDisplay(sheetIndex, it).ifBlank { it } }
    }
    val values = remember(chart, engine) {
        CellCoords.expandRange(chart.valueRange).map { engine.evaluateCellNumeric(sheetIndex, it) ?: 0.0 }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(chart.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${chart.type.labelUk} • ${chart.labelRange} / ${chart.valueRange}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, "Видалити діаграму", tint = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(10.dp))

            val count = minOf(labels.size, values.size).coerceAtLeast(1)
            val maxVal = (values.take(count).maxOrNull() ?: 1.0).coerceAtLeast(1.0)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                when (chart.type) {
                    SheetChartType.BAR -> {
                        val slotW = size.width / count
                        val barW = slotW * 0.56f
                        for (i in 0 until count) {
                            val v = values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                            val h = ((v / maxVal) * (size.height - 12f)).toFloat()
                            val x = i * slotW + (slotW - barW) / 2f
                            drawRect(
                                color = ChartPalette[i % ChartPalette.size],
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h)
                            )
                        }
                    }
                    SheetChartType.LINE -> {
                        val step = if (count > 1) size.width / (count - 1) else size.width
                        val path = Path()
                        for (i in 0 until count) {
                            val v = values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                            val x = i * step
                            val y = size.height - ((v / maxVal) * (size.height - 20f)).toFloat() - 10f
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(color = ChartPalette[0], radius = 6f, center = Offset(x, y))
                        }
                        drawPath(path, color = ChartPalette[0], style = Stroke(width = 4f))
                    }
                    SheetChartType.PIE -> {
                        val sum = values.take(count).sumOf { it.coerceAtLeast(0.0) }.coerceAtLeast(1.0)
                        val diameter = minOf(size.width, size.height) * 0.85f
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        var startAngle = -90f
                        for (i in 0 until count) {
                            val v = values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                            val sweep = ((v / sum) * 360.0).toFloat()
                            drawArc(
                                color = ChartPalette[i % ChartPalette.size],
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = topLeft,
                                size = Size(diameter, diameter)
                            )
                            startAngle += sweep
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (i in 0 until count) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(ChartPalette[i % ChartPalette.size])
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${labels.getOrElse(i) { "" }}: ${values.getOrElse(i) { 0.0 }}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
