package com.example.ui.slides

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.SlideElement
import com.example.data.model.SlideElementKind
import com.example.data.model.SlideLayout
import com.example.data.model.SlidePage
import com.example.data.model.SlideShapeType
import com.example.data.model.SlideTransition
import com.example.data.model.SlidesDocument
import com.example.data.model.TextAlignMode
import com.example.data.settings.SettingsRepository
import com.example.data.storage.ExportFormat
import com.example.data.storage.OfficeRepository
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

sealed interface SlidesUiState {
    data object Loading : SlidesUiState
    data class Ready(
        val document: SlidesDocument,
        val activeSlideIndex: Int,
        val selectedElementId: String?,
        val saveStatus: String
    ) : SlidesUiState
    data class Error(val message: String) : SlidesUiState
}

class SlidesViewModel(
    private val docId: String,
    private val repository: OfficeRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<SlidesUiState>(SlidesUiState.Loading)
    val uiState: StateFlow<SlidesUiState> = _uiState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var currentDoc: SlidesDocument? = null
    private var activeSlideIndex: Int = 0
    private var selectedElementId: String? = null
    private var autoSaveJob: Job? = null
    private var autoSaveEnabled = true
    private var autoSaveDelayMs = 3000L

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            autoSaveEnabled = settings.autoSaveEnabled
            autoSaveDelayMs = settings.autoSaveIntervalSec * 1000L

            val loaded = repository.loadSlidesDocument(docId)
            if (loaded == null) {
                _uiState.value = SlidesUiState.Error("Не вдалося завантажити презентацію")
            } else {
                val safeSlides = loaded.slides.ifEmpty {
                    listOf(createSlideForLayout(SlideLayout.TITLE))
                }
                currentDoc = loaded.copy(slides = safeSlides)
                activeSlideIndex = 0
                emitReady("Збережено локально")
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun emitReady(saveStatus: String) {
        val doc = currentDoc ?: return
        activeSlideIndex = activeSlideIndex.coerceIn(0, doc.slides.lastIndex)
        _uiState.value = SlidesUiState.Ready(
            document = doc,
            activeSlideIndex = activeSlideIndex,
            selectedElementId = selectedElementId,
            saveStatus = saveStatus
        )
    }

    private fun mutateDoc(transform: (SlidesDocument) -> SlidesDocument) {
        val old = currentDoc ?: return
        val updated = transform(old)
        if (updated == old) return
        currentDoc = updated
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
        scheduleAutoSave()
    }

    private fun mutateActiveSlide(transform: (SlidePage) -> SlidePage) {
        mutateDoc { doc ->
            val idx = activeSlideIndex.coerceIn(0, doc.slides.lastIndex)
            doc.copy(
                slides = doc.slides.mapIndexed { i, slide -> if (i == idx) transform(slide) else slide }
            )
        }
    }

    private fun mutateSelectedElement(transform: (SlideElement) -> SlideElement) {
        val targetId = selectedElementId ?: return
        mutateActiveSlide { slide ->
            slide.copy(
                elements = slide.elements.map { if (it.id == targetId) transform(it) else it }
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
            repository.saveSlidesDocument(docId, doc)
            emitReady("Збережено локально")
        }
    }

    fun saveBlockingOnExit() {
        val doc = currentDoc ?: return
        autoSaveJob?.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            repository.saveSlidesDocument(docId, doc)
        }
    }

    fun renameTitle(newTitle: String) {
        val clean = newTitle.trim().ifEmpty { return }
        mutateDoc { it.copy(title = clean) }
    }

    fun selectSlide(index: Int) {
        val doc = currentDoc ?: return
        if (index !in doc.slides.indices) return
        activeSlideIndex = index
        selectedElementId = null
        emitReady("Збережено локально")
    }

    fun selectElement(elementId: String?) {
        selectedElementId = elementId
        val cur = _uiState.value as? SlidesUiState.Ready ?: return
        _uiState.value = cur.copy(selectedElementId = elementId)
    }

    fun addSlide(layout: SlideLayout) {
        val newSlide = createSlideForLayout(layout)
        mutateDoc { doc ->
            val insertIdx = (activeSlideIndex + 1).coerceIn(0, doc.slides.size)
            val list = doc.slides.toMutableList()
            list.add(insertIdx, newSlide)
            activeSlideIndex = insertIdx
            selectedElementId = null
            doc.copy(slides = list)
        }
    }

    fun duplicateActiveSlide() {
        val doc = currentDoc ?: return
        val currentSlide = doc.slides.getOrNull(activeSlideIndex) ?: return
        val copySlide = currentSlide.copy(
            id = UUID.randomUUID().toString(),
            elements = currentSlide.elements.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        mutateDoc { d ->
            val list = d.slides.toMutableList()
            val insertIdx = (activeSlideIndex + 1).coerceIn(0, list.size)
            list.add(insertIdx, copySlide)
            activeSlideIndex = insertIdx
            selectedElementId = null
            d.copy(slides = list)
        }
        _toastMessage.value = "Слайд продубльовано"
    }

    fun deleteActiveSlide() {
        val doc = currentDoc ?: return
        if (doc.slides.size <= 1) {
            _toastMessage.value = "Повинен залишатися хоча б один слайд"
            return
        }
        mutateDoc { d ->
            val list = d.slides.filterIndexed { idx, _ -> idx != activeSlideIndex }
            activeSlideIndex = (activeSlideIndex - 1).coerceAtLeast(0)
            selectedElementId = null
            d.copy(slides = list)
        }
    }

    fun applyLayoutToActiveSlide(layout: SlideLayout) {
        val template = createSlideForLayout(layout)
        mutateActiveSlide { slide ->
            slide.copy(
                layout = layout,
                elements = template.elements
            )
        }
        selectedElementId = null
    }

    fun setSlideBackground(hex: String) {
        mutateActiveSlide { it.copy(backgroundColorHex = hex) }
    }

    fun setSlideTransition(transition: SlideTransition) {
        mutateActiveSlide { it.copy(transition = transition) }
    }

    fun addTextElement() {
        val el = SlideElement(
            id = UUID.randomUUID().toString(),
            kind = SlideElementKind.TEXT,
            xPercent = 0.15f,
            yPercent = 0.35f,
            widthPercent = 0.70f,
            heightPercent = 0.22f,
            text = "Новий текстовий блок",
            fontSizeSp = 20f,
            textColorHex = "#121826"
        )
        mutateActiveSlide { it.copy(elements = it.elements + el) }
        selectedElementId = el.id
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
    }

    fun addShapeElement(shapeType: SlideShapeType) {
        val el = SlideElement(
            id = UUID.randomUUID().toString(),
            kind = SlideElementKind.SHAPE,
            xPercent = 0.30f,
            yPercent = 0.30f,
            widthPercent = 0.35f,
            heightPercent = 0.32f,
            shapeType = shapeType,
            fillColorHex = "#2563EB",
            strokeColorHex = "#1E40AF",
            text = "",
            textColorHex = "#FFFFFF"
        )
        mutateActiveSlide { it.copy(elements = it.elements + el) }
        selectedElementId = el.id
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
    }

    fun addImageElementFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.importMediaImage(uri)
            if (savedPath == null) {
                _toastMessage.value = "Не вдалося завантажити зображення"
                return@launch
            }
            val el = SlideElement(
                id = UUID.randomUUID().toString(),
                kind = SlideElementKind.IMAGE,
                xPercent = 0.22f,
                yPercent = 0.20f,
                widthPercent = 0.56f,
                heightPercent = 0.56f,
                imagePath = savedPath
            )
            mutateActiveSlide { it.copy(elements = it.elements + el) }
            selectedElementId = el.id
            emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
        }
    }

    fun moveElement(elementId: String, dxPercent: Float, dyPercent: Float) {
        mutateActiveSlide { slide ->
            slide.copy(
                elements = slide.elements.map { el ->
                    if (el.id != elementId) el
                    else el.copy(
                        xPercent = (el.xPercent + dxPercent).coerceIn(-el.widthPercent + 0.05f, 0.95f),
                        yPercent = (el.yPercent + dyPercent).coerceIn(-el.heightPercent + 0.05f, 0.95f)
                    )
                }
            )
        }
    }

    fun resizeElement(elementId: String, dwPercent: Float, dhPercent: Float) {
        mutateActiveSlide { slide ->
            slide.copy(
                elements = slide.elements.map { el ->
                    if (el.id != elementId) el
                    else el.copy(
                        widthPercent = (el.widthPercent + dwPercent).coerceIn(0.10f, 1f - el.xPercent),
                        heightPercent = (el.heightPercent + dhPercent).coerceIn(0.08f, 1f - el.yPercent)
                    )
                }
            )
        }
    }

    fun updateSelectedText(text: String) = mutateSelectedElement { it.copy(text = text) }
    fun toggleSelectedBold() = mutateSelectedElement { it.copy(bold = !it.bold) }
    fun toggleSelectedItalic() = mutateSelectedElement { it.copy(italic = !it.italic) }
    fun adjustSelectedFontSize(delta: Float) = mutateSelectedElement {
        it.copy(fontSizeSp = (it.fontSizeSp + delta).coerceIn(10f, 52f))
    }
    fun setSelectedAlign(align: TextAlignMode) = mutateSelectedElement { it.copy(align = align) }
    fun setSelectedTextColor(hex: String) = mutateSelectedElement { it.copy(textColorHex = hex) }
    fun setSelectedFillColor(hex: String) = mutateSelectedElement {
        it.copy(fillColorHex = hex, strokeColorHex = hex)
    }

    fun deleteSelectedElement() {
        val target = selectedElementId ?: return
        mutateActiveSlide { it.copy(elements = it.elements.filterNot { el -> el.id == target }) }
        selectedElementId = null
        emitReady(if (autoSaveEnabled) "Автозбереження..." else "Незбережені зміни")
    }

    fun exportToUri(format: ExportFormat, destUri: Uri) {
        viewModelScope.launch {
            currentDoc?.let { repository.saveSlidesDocument(docId, it) }
            val ok = repository.exportDocumentToUri(docId, format, destUri)
            _toastMessage.value = if (ok) {
                "Презентацію експортовано у ${format.extension.uppercase()}"
            } else {
                "Помилка експорту презентації"
            }
        }
    }

    private fun createSlideForLayout(layout: SlideLayout): SlidePage {
        val elements = when (layout) {
            SlideLayout.TITLE -> listOf(
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.08f, yPercent = 0.26f, widthPercent = 0.84f, heightPercent = 0.22f,
                    text = "Заголовок презентації", fontSizeSp = 28f, bold = true,
                    textColorHex = "#1B385A", align = TextAlignMode.CENTER
                ),
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.14f, yPercent = 0.54f, widthPercent = 0.72f, heightPercent = 0.16f,
                    text = "Підзаголовок або ім'я автора", fontSizeSp = 18f,
                    textColorHex = "#536079", align = TextAlignMode.CENTER
                )
            )
            SlideLayout.TITLE_AND_BODY -> listOf(
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.06f, yPercent = 0.08f, widthPercent = 0.88f, heightPercent = 0.16f,
                    text = "Заголовок слайда", fontSizeSp = 24f, bold = true,
                    textColorHex = "#1B385A", align = TextAlignMode.START
                ),
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.06f, yPercent = 0.28f, widthPercent = 0.88f, heightPercent = 0.62f,
                    text = "• Ключова думка 1\n• Ключова думка 2\n• Ключова думка 3",
                    fontSizeSp = 17f, textColorHex = "#121826", align = TextAlignMode.START
                )
            )
            SlideLayout.TWO_COLUMNS -> listOf(
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.06f, yPercent = 0.08f, widthPercent = 0.88f, heightPercent = 0.15f,
                    text = "Порівняння / Дві колонки", fontSizeSp = 24f, bold = true,
                    textColorHex = "#1B385A", align = TextAlignMode.START
                ),
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.06f, yPercent = 0.28f, widthPercent = 0.42f, heightPercent = 0.62f,
                    text = "Ліва колонка", fontSizeSp = 16f, textColorHex = "#121826"
                ),
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.52f, yPercent = 0.28f, widthPercent = 0.42f, heightPercent = 0.62f,
                    text = "Права колонка", fontSizeSp = 16f, textColorHex = "#121826"
                )
            )
            SlideLayout.BLANK -> emptyList()
        }
        return SlidePage(
            id = UUID.randomUUID().toString(),
            layout = layout,
            backgroundColorHex = "#FFFFFF",
            transition = SlideTransition.FADE,
            elements = elements
        )
    }

    class Factory(
        private val docId: String,
        private val repository: OfficeRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SlidesViewModel(docId, repository, settingsRepository) as T
        }
    }
}
