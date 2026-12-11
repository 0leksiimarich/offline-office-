package com.example.ui.writer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.OfficeFont
import com.example.data.model.TextAlignMode
import com.example.data.model.WriterBlock
import com.example.data.model.WriterBlockType
import com.example.data.model.WriterDocument
import com.example.data.settings.SettingsRepository
import com.example.data.storage.ExportFormat
import com.example.data.storage.OfficeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface WriterUiState {
    data object Loading : WriterUiState
    data class Ready(
        val document: WriterDocument,
        val activeBlockId: String?,
        val pendingFocusBlockId: String?,
        val canUndo: Boolean,
        val canRedo: Boolean,
        val saveStatus: String
    ) : WriterUiState
    data class Error(val message: String) : WriterUiState
}

class WriterViewModel(
    private val docId: String,
    private val repository: OfficeRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<WriterUiState>(WriterUiState.Loading)
    val uiState: StateFlow<WriterUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<WriterDocument>()
    private val redoStack = ArrayDeque<WriterDocument>()
    private var currentDoc: WriterDocument? = null
    private var activeBlockId: String? = null
    private var pendingFocusBlockId: String? = null
    private var autoSaveJob: Job? = null
    private var autoSaveEnabled = true
    private var autoSaveDelayMs = 3000L

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            autoSaveEnabled = settings.autoSaveEnabled
            autoSaveDelayMs = settings.autoSaveIntervalSec * 1000L

            val loaded = repository.loadWriterDocument(docId)
            if (loaded == null) {
                _uiState.value = WriterUiState.Error("Не вдалося завантажити документ")
            } else {
                val safeBlocks = loaded.blocks.ifEmpty {
                    listOf(WriterBlock(id = UUID.randomUUID().toString()))
                }
                val doc = loaded.copy(blocks = safeBlocks)
                currentDoc = doc
                activeBlockId = doc.blocks.firstOrNull()?.id
                emitReady("Збережено локально")
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun emitReady(saveStatus: String) {
        val doc = currentDoc ?: return
        _uiState.value = WriterUiState.Ready(
            document = doc,
            activeBlockId = activeBlockId,
            pendingFocusBlockId = pendingFocusBlockId,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            saveStatus = saveStatus
        )
    }

    fun clearPendingFocus() {
        pendingFocusBlockId = null
        val cur = _uiState.value as? WriterUiState.Ready ?: return
        if (cur.pendingFocusBlockId != null) {
            _uiState.value = cur.copy(pendingFocusBlockId = null)
        }
    }

    fun focusOrAddBottomParagraph() {
        val doc = currentDoc ?: return
        val last = doc.blocks.lastOrNull()
        if (last != null && last.type != WriterBlockType.TABLE && last.type != WriterBlockType.IMAGE) {
            activeBlockId = last.id
            pendingFocusBlockId = last.id
            emitReady((_uiState.value as? WriterUiState.Ready)?.saveStatus ?: "Збережено локально")
        } else {
            val newId = UUID.randomUUID().toString()
            val refFont = doc.blocks.lastOrNull { it.type != WriterBlockType.TABLE && it.type != WriterBlockType.IMAGE }?.font
                ?: OfficeFont.INTER
            activeBlockId = newId
            pendingFocusBlockId = newId
            pushMutation { d ->
                d.copy(blocks = d.blocks + WriterBlock(id = newId, font = refFont))
            }
        }
    }

    private fun pushMutation(recordUndo: Boolean = true, transform: (WriterDocument) -> WriterDocument) {
        val old = currentDoc ?: return
        val updated = transform(old)
        if (updated == old) return
        if (recordUndo) {
            if (undoStack.size >= 40) undoStack.removeFirst()
            undoStack.addLast(old)
            redoStack.clear()
        }
        currentDoc = updated
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
        scheduleAutoSave()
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
            repository.saveWriterDocument(docId, doc)
            emitReady("Збережено локально")
        }
    }

    fun saveBlockingOnExit() {
        val doc = currentDoc ?: return
        autoSaveJob?.cancel()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            repository.saveWriterDocument(docId, doc)
        }
    }

    fun setActiveBlock(blockId: String) {
        activeBlockId = blockId
        val cur = _uiState.value as? WriterUiState.Ready ?: return
        _uiState.value = cur.copy(activeBlockId = blockId)
    }

    fun renameTitle(newTitle: String) {
        val clean = newTitle.trim().ifEmpty { return }
        pushMutation { it.copy(title = clean) }
    }

    fun togglePageNumbers() {
        pushMutation { it.copy(showPageNumbers = !it.showPageNumbers) }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        currentDoc?.let { redoStack.addLast(it) }
        currentDoc = prev
        if (activeBlockId !in prev.blocks.map { it.id }) {
            activeBlockId = prev.blocks.firstOrNull()?.id
        }
        emitReady("Скасовано")
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        currentDoc?.let { undoStack.addLast(it) }
        currentDoc = next
        if (activeBlockId !in next.blocks.map { it.id }) {
            activeBlockId = next.blocks.firstOrNull()?.id
        }
        emitReady("Повторено")
        scheduleAutoSave()
    }

    fun updateBlockText(blockId: String, text: String) {
        activeBlockId = blockId
        val nlIdx = text.indexOf('\n')
        if (nlIdx >= 0) {
            val before = text.substring(0, nlIdx)
            val after = text.substring(nlIdx + 1).replace("\n", " ")
            val curBlock = currentDoc?.blocks?.find { it.id == blockId }
            val nextType = when {
                curBlock == null -> WriterBlockType.PARAGRAPH
                (curBlock.type == WriterBlockType.BULLET_LIST || curBlock.type == WriterBlockType.NUMBERED_LIST) && before.isNotBlank() ->
                    curBlock.type
                else -> WriterBlockType.PARAGRAPH
            }
            val newId = UUID.randomUUID().toString()
            activeBlockId = newId
            pendingFocusBlockId = newId
            pushMutation { doc ->
                val blocks = doc.blocks.toMutableList()
                val idx = blocks.indexOfFirst { it.id == blockId }
                if (idx >= 0) {
                    val existing = blocks[idx]
                    blocks[idx] = existing.copy(text = before)
                    val newBlock = WriterBlock(
                        id = newId,
                        type = nextType,
                        text = after,
                        font = existing.font,
                        fontSizeSp = if (nextType == WriterBlockType.PARAGRAPH) 16f else existing.fontSizeSp,
                        textColorHex = existing.textColorHex,
                        align = existing.align
                    )
                    blocks.add(idx + 1, newBlock)
                }
                doc.copy(blocks = blocks)
            }
            return
        }
        pushMutation { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == blockId) it.copy(text = text) else it })
        }
    }

    private fun mutateActiveBlock(transform: (WriterBlock) -> WriterBlock) {
        val targetId = activeBlockId ?: currentDoc?.blocks?.firstOrNull()?.id ?: return
        pushMutation { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == targetId) transform(it) else it })
        }
    }

    fun toggleBold() = mutateActiveBlock { it.copy(bold = !it.bold) }
    fun toggleItalic() = mutateActiveBlock { it.copy(italic = !it.italic) }
    fun toggleUnderline() = mutateActiveBlock { it.copy(underline = !it.underline) }

    fun adjustFontSize(delta: Float) = mutateActiveBlock {
        it.copy(fontSizeSp = (it.fontSizeSp + delta).coerceIn(10f, 42f))
    }

    fun setFont(font: OfficeFont) = mutateActiveBlock { it.copy(font = font) }
    fun setTextColor(hex: String) = mutateActiveBlock { it.copy(textColorHex = hex) }
    fun setAlignment(align: TextAlignMode) = mutateActiveBlock { it.copy(align = align) }

    fun setBlockType(type: WriterBlockType) = mutateActiveBlock { block ->
        if (block.type == WriterBlockType.TABLE || block.type == WriterBlockType.IMAGE) return@mutateActiveBlock block
        val (newSize, newBold) = when (type) {
            WriterBlockType.HEADING_1 -> 24f to true
            WriterBlockType.HEADING_2 -> 20f to true
            WriterBlockType.HEADING_3 -> 18f to true
            else -> 16f to false
        }
        block.copy(type = type, fontSizeSp = newSize, bold = newBold)
    }

    fun addParagraphAfterActive(type: WriterBlockType = WriterBlockType.PARAGRAPH) {
        val newId = UUID.randomUUID().toString()
        pushMutation { doc ->
            val blocks = doc.blocks.toMutableList()
            val idx = blocks.indexOfFirst { it.id == activeBlockId }.let {
                if (it >= 0) it + 1 else blocks.size
            }
            val ref = blocks.getOrNull((idx - 1).coerceAtLeast(0))
            val font = ref?.font ?: OfficeFont.INTER
            val newBlock = WriterBlock(
                id = newId,
                type = type,
                font = font,
                fontSizeSp = when (type) {
                    WriterBlockType.HEADING_1 -> 24f
                    WriterBlockType.HEADING_2 -> 20f
                    WriterBlockType.HEADING_3 -> 18f
                    else -> 16f
                },
                bold = type in listOf(WriterBlockType.HEADING_1, WriterBlockType.HEADING_2, WriterBlockType.HEADING_3)
            )
            blocks.add(idx, newBlock)
            doc.copy(blocks = blocks)
        }
        activeBlockId = newId
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
    }

    fun insertTable(rows: Int = 3, cols: Int = 3) {
        val tableId = UUID.randomUUID().toString()
        val initialRows = List(rows) { r ->
            List(cols) { c -> if (r == 0) "Колонка ${c + 1}" else "" }
        }
        pushMutation { doc ->
            val blocks = doc.blocks.toMutableList()
            val idx = blocks.indexOfFirst { it.id == activeBlockId }.let {
                if (it >= 0) it + 1 else blocks.size
            }
            blocks.add(
                idx,
                WriterBlock(
                    id = tableId,
                    type = WriterBlockType.TABLE,
                    tableRows = initialRows
                )
            )
            blocks.add(idx + 1, WriterBlock(id = UUID.randomUUID().toString()))
            doc.copy(blocks = blocks)
        }
        activeBlockId = tableId
    }

    fun updateTableCell(blockId: String, row: Int, col: Int, value: String) {
        pushMutation { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block.id != blockId) block
                    else {
                        val updatedRows = block.tableRows.mapIndexed { rIdx, rList ->
                            if (rIdx != row) rList
                            else rList.mapIndexed { cIdx, old -> if (cIdx == col) value else old }
                        }
                        block.copy(tableRows = updatedRows)
                    }
                }
            )
        }
    }

    fun addTableRow(blockId: String) {
        pushMutation { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block.id != blockId) block
                    else {
                        val cols = block.tableRows.firstOrNull()?.size ?: 3
                        block.copy(tableRows = block.tableRows + listOf(List(cols) { "" }))
                    }
                }
            )
        }
    }

    fun addTableColumn(blockId: String) {
        pushMutation { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block.id != blockId) block
                    else {
                        block.copy(tableRows = block.tableRows.mapIndexed { idx, row ->
                            row + if (idx == 0) "Колонка ${row.size + 1}" else ""
                        })
                    }
                }
            )
        }
    }

    fun removeTableRow(blockId: String) {
        pushMutation { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block.id != blockId || block.tableRows.size <= 1) block
                    else block.copy(tableRows = block.tableRows.dropLast(1))
                }
            )
        }
    }

    fun insertImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.importMediaImage(uri)
            if (savedPath == null) {
                _toastMessage.value = "Не вдалося додати зображення"
                return@launch
            }
            val imgId = UUID.randomUUID().toString()
            pushMutation { doc ->
                val blocks = doc.blocks.toMutableList()
                val idx = blocks.indexOfFirst { it.id == activeBlockId }.let {
                    if (it >= 0) it + 1 else blocks.size
                }
                blocks.add(
                    idx,
                    WriterBlock(
                        id = imgId,
                        type = WriterBlockType.IMAGE,
                        imagePath = savedPath
                    )
                )
                blocks.add(idx + 1, WriterBlock(id = UUID.randomUUID().toString()))
                doc.copy(blocks = blocks)
            }
            activeBlockId = imgId
        }
    }

    fun updateImageCaption(blockId: String, caption: String) {
        pushMutation { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == blockId) it.copy(imageCaption = caption) else it })
        }
    }

    fun mergeEmptyBlockWithPrevious(blockId: String) {
        val doc = currentDoc ?: return
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx <= 0) return
        val prev = doc.blocks[idx - 1]
        if (prev.type == WriterBlockType.TABLE || prev.type == WriterBlockType.IMAGE) return
        activeBlockId = prev.id
        pendingFocusBlockId = prev.id
        pushMutation { d -> d.copy(blocks = d.blocks.filterNot { it.id == blockId }) }
    }

    fun deleteBlock(blockId: String) {
        pushMutation { doc ->
            if (doc.blocks.size <= 1) {
                doc.copy(blocks = listOf(WriterBlock(id = UUID.randomUUID().toString())))
            } else {
                doc.copy(blocks = doc.blocks.filterNot { it.id == blockId })
            }
        }
        val remaining = currentDoc?.blocks ?: return
        if (activeBlockId == blockId) {
            activeBlockId = remaining.firstOrNull()?.id
        }
    }

    fun exportToUri(format: ExportFormat, destUri: Uri) {
        viewModelScope.launch {
            currentDoc?.let { repository.saveWriterDocument(docId, it) }
            val ok = repository.exportDocumentToUri(docId, format, destUri)
            _toastMessage.value = if (ok) {
                "Документ експортовано у ${format.extension.uppercase()}"
            } else {
                "Помилка експорту документа"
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
            return WriterViewModel(docId, repository, settingsRepository) as T
        }
    }
}
