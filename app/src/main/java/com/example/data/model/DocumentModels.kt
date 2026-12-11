package com.example.data.model

enum class DocumentType(val labelUk: String, val defaultExt: String) {
    WRITER("Документ", "docx"),
    SHEETS("Таблиця", "xlsx"),
    SLIDES("Презентація", "pptx")
}

// ==================== WRITER MODELS ====================

enum class WriterBlockType {
    PARAGRAPH,
    HEADING_1,
    HEADING_2,
    HEADING_3,
    BULLET_LIST,
    NUMBERED_LIST,
    TABLE,
    IMAGE
}

enum class TextAlignMode(val labelUk: String) {
    START("Ліворуч"),
    CENTER("По центру"),
    END("Праворуч"),
    JUSTIFY("За шириною")
}

enum class OfficeFont(val displayName: String, val ooxmlName: String) {
    INTER("Inter", "Calibri"),
    MERRIWEATHER("Merriweather", "Georgia"),
    JETBRAINS_MONO("JetBrains Mono", "Consolas"),
    PLAYFAIR("Playfair Display", "Times New Roman")
}

data class WriterBlock(
    val id: String,
    val type: WriterBlockType = WriterBlockType.PARAGRAPH,
    val text: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fontSizeSp: Float = 16f,
    val font: OfficeFont = OfficeFont.INTER,
    val textColorHex: String = "#121826",
    val align: TextAlignMode = TextAlignMode.START,
    val tableRows: List<List<String>> = emptyList(),
    val imagePath: String? = null,
    val imageCaption: String = ""
)

data class WriterDocument(
    val title: String = "Новий документ",
    val showPageNumbers: Boolean = true,
    val blocks: List<WriterBlock> = emptyList()
)

// ==================== SHEETS MODELS ====================

enum class CellAlign {
    START, CENTER, END
}

enum class CellNumberFormat(val labelUk: String) {
    GENERAL("Звичайний"),
    NUMBER_2("Число (0.00)"),
    CURRENCY_UAH("Валюта (₴)"),
    PERCENT("Відсотки (%)")
}

data class SheetCell(
    val rawValue: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val textColorHex: String? = null,
    val bgColorHex: String? = null,
    val align: CellAlign = CellAlign.START,
    val numberFormat: CellNumberFormat = CellNumberFormat.GENERAL
)

enum class SheetChartType(val labelUk: String) {
    BAR("Стовпчаста"),
    LINE("Лінійна"),
    PIE("Кругова")
}

data class SheetChart(
    val id: String,
    val title: String = "Діаграма",
    val type: SheetChartType = SheetChartType.BAR,
    val labelRange: String = "A1:A5",
    val valueRange: String = "B1:B5"
)

data class SheetTab(
    val id: String,
    val name: String = "Аркуш 1",
    val rowCount: Int = 40,
    val colCount: Int = 12,
    val cells: Map<String, SheetCell> = emptyMap(),
    val charts: List<SheetChart> = emptyList()
)

data class SheetsDocument(
    val title: String = "Нова таблиця",
    val activeSheetIndex: Int = 0,
    val sheets: List<SheetTab> = emptyList()
)

// ==================== SLIDES MODELS ====================

enum class SlideLayout(val labelUk: String) {
    TITLE("Титульний слайд"),
    TITLE_AND_BODY("Заголовок і текст"),
    TWO_COLUMNS("Дві колонки"),
    BLANK("Порожній слайд")
}

enum class SlideTransition(val labelUk: String) {
    NONE("Без переходу"),
    FADE("Плавне згасання"),
    SLIDE("Зсув"),
    ZOOM("Масштаб")
}

enum class SlideShapeType(val labelUk: String) {
    RECTANGLE("Прямокутник"),
    ROUNDED_RECT("Округлений"),
    OVAL("Коло / Овал"),
    TRIANGLE("Трикутник"),
    ARROW_RIGHT("Стрілка")
}

enum class SlideElementKind {
    TEXT,
    SHAPE,
    IMAGE
}

data class SlideElement(
    val id: String,
    val kind: SlideElementKind,
    val xPercent: Float = 0.1f,
    val yPercent: Float = 0.15f,
    val widthPercent: Float = 0.8f,
    val heightPercent: Float = 0.25f,
    // Text properties
    val text: String = "",
    val fontSizeSp: Float = 20f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val textColorHex: String = "#121826",
    val align: TextAlignMode = TextAlignMode.START,
    // Shape / box fill & stroke
    val shapeType: SlideShapeType = SlideShapeType.ROUNDED_RECT,
    val fillColorHex: String = "#2563EB",
    val strokeColorHex: String = "#1E40AF",
    // Image path in internal media dir
    val imagePath: String? = null
)

data class SlidePage(
    val id: String,
    val layout: SlideLayout = SlideLayout.TITLE_AND_BODY,
    val backgroundColorHex: String = "#FFFFFF",
    val transition: SlideTransition = SlideTransition.FADE,
    val elements: List<SlideElement> = emptyList()
)

data class SlidesDocument(
    val title: String = "Нова презентація",
    val slides: List<SlidePage> = emptyList()
)
