package com.example.ui.sheets

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.CellAlign
import com.example.data.model.CellNumberFormat
import com.example.data.model.SheetCell
import com.example.data.model.SheetChart
import com.example.data.model.SheetChartType
import com.example.data.model.SheetTab
import com.example.data.model.SheetsDocument
import com.example.data.settings.SettingsRepository
import com.example.data.storage.ExportFormat
import com.example.data.storage.OfficeRepository
import com.example.engine.sheets.CellCoords
import com.example.engine.sheets.FormulaEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

data class ActiveSheetFilter(
    val columnIndex: Int,
    val query: String
)

sealed interface SheetsUiState {
    data object Loading : SheetsUiState
    data class Ready(
        val document: SheetsDocument,
        val selectedCellKey: String,
        val formulaInput: String,
        val clipboardCell: SheetCell?,
        val filter: ActiveSheetFilter?,
        val evaluatedDisplay: Map<String, String>,
        val visibleRowIndices: List<Int>,
        val saveStatus: String
    ) : SheetsUiState
    data class Error(val message: String) : SheetsUiState
}

class SheetsViewModel(
    private val docId: String,
    private val repository: OfficeRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SheetsUiState>(SheetsUiState.Loading)
    val uiState: StateFlow<SheetsUiState> = _uiState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var currentDoc: SheetsDocument? = null
    private var selectedKey: String = "A1"
    private var clipboardCell: SheetCell? = null
    private var activeFilter: ActiveSheetFilter? = null
    private var autoSaveJob: Job? = null
    private var autoSaveEnabled = true
    private var autoSaveDelayMs = 3000L

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            autoSaveEnabled = settings.autoSaveEnabled
            autoSaveDelayMs = settings.autoSaveIntervalSec * 1000L

            val loaded = repository.loadSheetsDocument(docId)
            if (loaded == null) {
                _uiState.value = SheetsUiState.Error("Не вдалося завантажити таблицю")
            } else {
                val safeSheets = loaded.sheets.ifEmpty {
                    listOf(SheetTab(id = UUID.randomUUID().toString(), name = "Аркуш 1"))
                }
                currentDoc = loaded.copy(
                    sheets = safeSheets,
                    activeSheetIndex = loaded.activeSheetIndex.coerceIn(0, safeSheets.lastIndex)
                )
                emitReady("Збережено локально")
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun activeSheet(doc: SheetsDocument): SheetTab =
        doc.sheets.getOrElse(doc.activeSheetIndex) { doc.sheets.first() }

    private fun emitReady(saveStatus: String) {
        val doc = currentDoc ?: return
        val sIdx = doc.activeSheetIndex.coerceIn(0, doc.sheets.lastIndex)
        val sheet = doc.sheets[sIdx]
        val engine = FormulaEngine(doc.sheets, sIdx)

        val evaluated = mutableMapOf<String, String>()
        for (key in sheet.cells.keys) {
            evaluated[key] = engine.evaluateCellDisplay(sIdx, key)
        }

        val visibleRows = if (activeFilter == null) {
            (0 until sheet.rowCount).toList()
        } else {
            val f = activeFilter!!
            (0 until sheet.rowCount).filter { r ->
                val key = CellCoords.cellKey(f.columnIndex, r)
                val disp = evaluated[key].orEmpty()
                val raw = sheet.cells[key]?.rawValue.orEmpty()
                disp.contains(f.query, ignoreCase = true) || raw.contains(f.query, ignoreCase = true)
            }
        }

        val formulaInput = sheet.cells[selectedKey]?.rawValue ?: ""

        _uiState.value = SheetsUiState.Ready(
            document = doc,
            selectedCellKey = selectedKey,
            formulaInput = formulaInput,
            clipboardCell = clipboardCell,
            filter = activeFilter,
            evaluatedDisplay = evaluated,
            visibleRowIndices = visibleRows,
            saveStatus = saveStatus
        )
    }

    private fun mutateDoc(transform: (SheetsDocument) -> SheetsDocument) {
        val old = currentDoc ?: return
        val updated = transform(old)
        if (updated == old) return
        currentDoc = updated
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
        scheduleAutoSave()
    }

    private fun mutateActiveSheet(transform: (SheetTab) -> SheetTab) {
        mutateDoc { doc ->
            val idx = doc.activeSheetIndex.coerceIn(0, doc.sheets.lastIndex)
            doc.copy(
                sheets = doc.sheets.mapIndexed { i, tab -> if (i == idx) transform(tab) else tab }
            )
        }
    }

    private fun scheduleAutoSave() {
        if (!autoSaveEnabled) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(autoSaveDelayMs)
            saveNow()
        }
    }

    fun saveNow() {
        val doc = currentDoc ?: return
        autoSaveJob?.cancel()
        viewModelScope.launch {
            repository.saveSheetsDocument(docId, doc)
            emitReady("Збережено локально")
        }
    }

    fun saveBlockingOnExit() {
        val doc = currentDoc ?: return
        autoSaveJob?.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            repository.saveSheetsDocument(docId, doc)
        }
    }

    fun renameTitle(newTitle: String) {
        val clean = newTitle.trim().ifEmpty { return }
        mutateDoc { it.copy(title = clean) }
    }

    fun selectCell(key: String) {
        selectedKey = key
        val state = _uiState.value as? SheetsUiState.Ready ?: return
        val sheet = activeSheet(state.document)
        _uiState.value = state.copy(
            selectedCellKey = key,
            formulaInput = sheet.cells[key]?.rawValue ?: ""
        )
    }

    fun updateFormulaInput(value: String) {
        val state = _uiState.value as? SheetsUiState.Ready ?: return
        _uiState.value = state.copy(formulaInput = value)
        commitCellRaw(selectedKey, value)
    }

    fun commitCellRaw(key: String, rawValue: String) {
        mutateActiveSheet { sheet ->
            val updatedCells = sheet.cells.toMutableMap()
            val existing = updatedCells[key] ?: SheetCell()
            if (rawValue.isEmpty() && !existing.bold && !existing.italic && existing.bgColorHex == null && existing.textColorHex == null) {
                updatedCells.remove(key)
            } else {
                updatedCells[key] = existing.copy(rawValue = rawValue)
            }
            sheet.copy(cells = updatedCells)
        }
    }

    fun appendFormulaTemplate(template: String) {
        val state = _uiState.value as? SheetsUiState.Ready ?: return
        val next = if (state.formulaInput.startsWith("=")) {
            state.formulaInput + template
        } else {
            "=$template"
        }
        updateFormulaInput(next)
    }

    private fun mutateSelectedCell(transform: (SheetCell) -> SheetCell) {
        mutateActiveSheet { sheet ->
            val updated = sheet.cells.toMutableMap()
            val current = updated[selectedKey] ?: SheetCell()
            updated[selectedKey] = transform(current)
            sheet.copy(cells = updated)
        }
    }

    fun toggleBold() = mutateSelectedCell { it.copy(bold = !it.bold) }
    fun toggleItalic() = mutateSelectedCell { it.copy(italic = !it.italic) }
    fun setCellAlign(align: CellAlign) = mutateSelectedCell { it.copy(align = align) }
    fun setCellTextColor(hex: String?) = mutateSelectedCell { it.copy(textColorHex = hex) }
    fun setCellBgColor(hex: String?) = mutateSelectedCell { it.copy(bgColorHex = hex) }
    fun setNumberFormat(format: CellNumberFormat) = mutateSelectedCell { it.copy(numberFormat = format) }

    fun copySelectedCell() {
        val doc = currentDoc ?: return
        val sheet = activeSheet(doc)
        clipboardCell = sheet.cells[selectedKey] ?: SheetCell(rawValue = "")
        val state = _uiState.value as? SheetsUiState.Ready ?: return
        _uiState.value = state.copy(clipboardCell = clipboardCell)
        _toastMessage.value = "Клітинку $selectedKey скопійовано"
    }

    fun pasteToSelectedCell() {
        val clip = clipboardCell ?: return
        mutateActiveSheet { sheet ->
            val updated = sheet.cells.toMutableMap()
            updated[selectedKey] = clip
            sheet.copy(cells = updated)
        }
        _toastMessage.value = "Вставлено у $selectedKey"
    }

    fun clearSelectedCell() {
        mutateActiveSheet { sheet ->
            val updated = sheet.cells.toMutableMap()
            updated.remove(selectedKey)
            sheet.copy(cells = updated)
        }
    }

    fun selectSheet(index: Int) {
        val doc = currentDoc ?: return
        if (index !in doc.sheets.indices) return
        activeFilter = null
        currentDoc = doc.copy(activeSheetIndex = index)
        selectedKey = "A1"
        emitReady("Збережено локально")
    }

    fun addSheet() {
        mutateDoc { doc ->
            val newTab = SheetTab(
                id = UUID.randomUUID().toString(),
                name = "Аркуш ${doc.sheets.size + 1}"
            )
            doc.copy(
                sheets = doc.sheets + newTab,
                activeSheetIndex = doc.sheets.size
            )
        }
        activeFilter = null
        selectedKey = "A1"
    }

    fun renameActiveSheet(newName: String) {
        val clean = newName.trim().ifEmpty { return }
        mutateActiveSheet { it.copy(name = clean) }
    }

    fun deleteActiveSheet() {
        val doc = currentDoc ?: return
        if (doc.sheets.size <= 1) {
            _toastMessage.value = "Повинен залишатися хоча б один аркуш"
            return
        }
        activeFilter = null
        mutateDoc { d ->
            val idx = d.activeSheetIndex.coerceIn(0, d.sheets.lastIndex)
            val remaining = d.sheets.filterIndexed { i, _ -> i != idx }
            d.copy(sheets = remaining, activeSheetIndex = (idx - 1).coerceAtLeast(0))
        }
    }

    fun addMoreRows(count: Int = 10) {
        mutateActiveSheet { it.copy(rowCount = (it.rowCount + count).coerceAtMost(200)) }
    }

    fun addMoreCols(count: Int = 4) {
        mutateActiveSheet { it.copy(colCount = (it.colCount + count).coerceAtMost(30)) }
    }

    fun sortBySelectedColumn(ascending: Boolean) {
        val coords = CellCoords.parseCellRef(selectedKey) ?: (0 to 0)
        val sortCol = coords.first
        val doc = currentDoc ?: return
        val sIdx = doc.activeSheetIndex.coerceIn(0, doc.sheets.lastIndex)
        val sheet = doc.sheets[sIdx]
        val engine = FormulaEngine(doc.sheets, sIdx)

        // Find populated rows
        val populatedRows = (0 until sheet.rowCount).filter { r ->
            (0 until sheet.colCount).any { c ->
                sheet.cells[CellCoords.cellKey(c, r)]?.rawValue?.isNotBlank() == true
            }
        }
        if (populatedRows.size <= 1) return

        // Preserve first row if it looks like a header and row 0 is text while row 1 is numeric
        val row0SortVal = engine.evaluateCellNumeric(sIdx, CellCoords.cellKey(sortCol, populatedRows.first()))
        val row1SortVal = engine.evaluateCellNumeric(sIdx, CellCoords.cellKey(sortCol, populatedRows[1]))
        val hasHeaderRow = (populatedRows.first() == 0 && row0SortVal == null && row1SortVal != null)
        val rowsToSort = if (hasHeaderRow) populatedRows.drop(1) else populatedRows

        val sortedRowIndices = rowsToSort.sortedWith { rA, rB ->
            val kA = CellCoords.cellKey(sortCol, rA)
            val kB = CellCoords.cellKey(sortCol, rB)
            val nA = engine.evaluateCellNumeric(sIdx, kA)
            val nB = engine.evaluateCellNumeric(sIdx, kB)
            val cmp = when {
                nA != null && nB != null -> nA.compareTo(nB)
                else -> engine.evaluateCellDisplay(sIdx, kA).compareTo(engine.evaluateCellDisplay(sIdx, kB), ignoreCase = true)
            }
            if (ascending) cmp else -cmp
        }

        val targetPositions = if (hasHeaderRow) listOf(0) + rowsToSort else rowsToSort
        val sourceOrder = if (hasHeaderRow) listOf(0) + sortedRowIndices else sortedRowIndices

        val newCells = sheet.cells.toMutableMap()
        // Clear target rows first
        for (r in targetPositions) {
            for (c in 0 until sheet.colCount) {
                newCells.remove(CellCoords.cellKey(c, r))
            }
        }
        sourceOrder.forEachIndexed { idx, oldRow ->
            val destRow = targetPositions[idx]
            for (c in 0 until sheet.colCount) {
                val cell = sheet.cells[CellCoords.cellKey(c, oldRow)]
                if (cell != null) {
                    newCells[CellCoords.cellKey(c, destRow)] = cell
                }
            }
        }
        mutateActiveSheet { it.copy(cells = newCells) }
        _toastMessage.value = "Відсортовано за стовпцем ${CellCoords.colIndexToName(sortCol)}"
    }

    fun applyFilterOnSelectedColumn(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            clearFilter()
            return
        }
        val col = CellCoords.parseCellRef(selectedKey)?.first ?: 0
        activeFilter = ActiveSheetFilter(col, clean)
        emitReady("Фільтр активний")
    }

    fun clearFilter() {
        activeFilter = null
        emitReady("Збережено локально")
    }

    fun addChart(title: String, type: SheetChartType, labelRange: String, valueRange: String) {
        val chart = SheetChart(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Діаграма" },
            type = type,
            labelRange = labelRange.trim().uppercase(),
            valueRange = valueRange.trim().uppercase()
        )
        mutateActiveSheet { it.copy(charts = it.charts + chart) }
        _toastMessage.value = "Діаграму додано"
    }

    fun deleteChart(chartId: String) {
        mutateActiveSheet { it.copy(charts = it.charts.filterNot { c -> c.id == chartId }) }
    }

    fun exportToUri(format: ExportFormat, destUri: Uri) {
        viewModelScope.launch {
            currentDoc?.let { repository.saveSheetsDocument(docId, it) }
            val ok = repository.exportDocumentToUri(docId, format, destUri)
            _toastMessage.value = if (ok) {
                "Таблицю експортовано у ${format.extension.uppercase()}"
            } else {
                "Помилка експорту таблиці"
            }
        }
    }

    class Factory(
        private val docId: String,
        private val repository: OfficeRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SheetsViewModel(docId, repository, settingsRepository) as T
        }
    }
}
