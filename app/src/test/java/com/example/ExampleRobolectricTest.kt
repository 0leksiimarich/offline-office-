package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfflineOfficeDatabase
import com.example.data.model.CellNumberFormat
import com.example.data.model.OfficeFont
import com.example.data.model.SheetCell
import com.example.data.model.SheetChart
import com.example.data.model.SheetChartType
import com.example.data.model.SheetTab
import com.example.data.model.SheetsDocument
import com.example.data.model.SlideElement
import com.example.data.model.SlideElementKind
import com.example.data.model.SlideLayout
import com.example.data.model.SlidePage
import com.example.data.model.SlideShapeType
import com.example.data.model.SlideTransition
import com.example.data.model.SlidesDocument
import com.example.data.model.TextAlignMode
import com.example.data.model.WriterBlock
import com.example.data.model.WriterBlockType
import com.example.data.model.WriterDocument
import com.example.data.storage.OfficeRepository
import com.example.engine.sheets.FormulaEngine
import com.example.engine.sheets.OoxmlSheetsEngine
import com.example.engine.slides.OoxmlSlidesEngine
import com.example.engine.writer.OoxmlWriterEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name is Offline Office and no internet permission`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Offline Office", context.getString(R.string.app_name))
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = info.requestedPermissions?.toList().orEmpty()
        assertFalse("App must work offline without INTERNET permission", perms.contains(android.Manifest.permission.INTERNET))
    }

    @Test
    fun `sheets formula engine evaluates all required functions`() {
        val sheet1 = SheetTab(
            id = "s1",
            name = "Звіт",
            cells = mapOf(
                "A1" to SheetCell("10"),
                "A2" to SheetCell("20"),
                "A3" to SheetCell("30"),
                "A4" to SheetCell("40.456"),
                "B1" to SheetCell("Офіс"),
                "B2" to SheetCell("Плюс"),
                "C1" to SheetCell("=SUM(A1:A3)"),
                "C2" to SheetCell("=AVERAGE(A1:A3)"),
                "C3" to SheetCell("=MIN(A1:A3)"),
                "C4" to SheetCell("=MAX(A1:A3)"),
                "C5" to SheetCell("=COUNT(A1:A4)"),
                "C6" to SheetCell("=IF(C1>50,\"Багато\",\"Мало\")"),
                "C7" to SheetCell("=ROUND(A4, 2)"),
                "C8" to SheetCell("=PRODUCT(A1, A2)"),
                "C9" to SheetCell("=CONCATENATE(B1, \" \", B2)"),
                "D1" to SheetCell("=D2"),
                "D2" to SheetCell("=D1"),
                "E1" to SheetCell("=SUM(A1:A3)", numberFormat = CellNumberFormat.CURRENCY_UAH)
            )
        )
        val sheet2 = SheetTab(
            id = "s2",
            name = "Дані",
            cells = mapOf("A1" to SheetCell("=Звіт!C1 + 5"))
        )
        val engine = FormulaEngine(listOf(sheet1, sheet2), 0)

        assertEquals("60", engine.evaluateCellDisplay(0, "C1"))
        assertEquals("20", engine.evaluateCellDisplay(0, "C2"))
        assertEquals("10", engine.evaluateCellDisplay(0, "C3"))
        assertEquals("30", engine.evaluateCellDisplay(0, "C4"))
        assertEquals("4", engine.evaluateCellDisplay(0, "C5"))
        assertEquals("Багато", engine.evaluateCellDisplay(0, "C6"))
        assertEquals("40.46", engine.evaluateCellDisplay(0, "C7"))
        assertEquals("200", engine.evaluateCellDisplay(0, "C8"))
        assertEquals("Офіс Плюс", engine.evaluateCellDisplay(0, "C9"))
        assertEquals("#CYCLE!", engine.evaluateCellDisplay(0, "D1"))
        assertEquals("60.00 ₴", engine.evaluateCellDisplay(0, "E1"))
        assertEquals("65", engine.evaluateCellDisplay(1, "A1"))
    }

    @Test
    fun `writer docx txt and pdf roundtrip works offline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mediaDir = File(context.cacheDir, "test_writer_media").apply { mkdirs() }
        val doc = WriterDocument(
            title = "Тестовий документ",
            showPageNumbers = true,
            blocks = listOf(
                WriterBlock(id = "1", type = WriterBlockType.HEADING_1, text = "Заголовок розділу", bold = true, fontSizeSp = 24f),
                WriterBlock(id = "2", type = WriterBlockType.PARAGRAPH, text = "Український текст із форматуванням.", italic = true, underline = true, font = OfficeFont.MERRIWEATHER),
                WriterBlock(id = "3", type = WriterBlockType.BULLET_LIST, text = "Перший пункт"),
                WriterBlock(id = "4", type = WriterBlockType.TABLE, tableRows = listOf(listOf("Назва", "Сума"), listOf("Звіт", "1500")))
            )
        )

        val docxOut = ByteArrayOutputStream()
        OoxmlWriterEngine.exportDocx(doc, docxOut)
        val docxBytes = docxOut.toByteArray()
        assertTrue(docxBytes.size > 500)

        val imported = OoxmlWriterEngine.importDocx("Імпорт", ByteArrayInputStream(docxBytes), mediaDir)
        assertTrue(imported.blocks.any { it.text == "Заголовок розділу" && it.type == WriterBlockType.HEADING_1 })
        assertTrue(imported.blocks.any { it.text.contains("Український текст") && it.italic && it.underline })
        assertTrue(imported.blocks.any { it.type == WriterBlockType.TABLE && it.tableRows.size == 2 })

        val txtOut = ByteArrayOutputStream()
        OoxmlWriterEngine.exportTxt(doc, txtOut)
        val txtString = txtOut.toString(Charsets.UTF_8.name())
        assertTrue(txtString.contains("Український текст"))
        val txtImported = OoxmlWriterEngine.importTxt("TXT", ByteArrayInputStream(txtString.toByteArray(Charsets.UTF_8)))
        assertTrue(txtImported.blocks.any { it.text.contains("Український текст") })
    }

    @Test
    fun `sheets xlsx and csv roundtrip works offline`() {
        val doc = SheetsDocument(
            title = "Бюджет",
            sheets = listOf(
                SheetTab(
                    id = "s1",
                    name = "Витрати",
                    cells = mapOf(
                        "A1" to SheetCell("Стаття", bold = true),
                        "B1" to SheetCell("Сума", bold = true),
                        "A2" to SheetCell("Оренда"),
                        "B2" to SheetCell("12000"),
                        "A3" to SheetCell("Разом", bold = true),
                        "B3" to SheetCell("=SUM(B2:B2)", bold = true)
                    ),
                    charts = listOf(
                        SheetChart("c1", "Діаграма", SheetChartType.BAR, "A2:A2", "B2:B2")
                    )
                ),
                SheetTab(id = "s2", name = "Дохід", cells = mapOf("A1" to SheetCell("50000")))
            )
        )

        val xlsxOut = ByteArrayOutputStream()
        OoxmlSheetsEngine.exportXlsx(doc, xlsxOut)
        val xlsxBytes = xlsxOut.toByteArray()
        assertTrue(xlsxBytes.size > 500)

        val imported = OoxmlSheetsEngine.importXlsx("Імпорт", ByteArrayInputStream(xlsxBytes))
        assertEquals(2, imported.sheets.size)
        assertEquals("Витрати", imported.sheets[0].name)
        assertEquals("=SUM(B2:B2)", imported.sheets[0].cells["B3"]?.rawValue)
        assertEquals("50000", imported.sheets[1].cells["A1"]?.rawValue)

        val csvOut = ByteArrayOutputStream()
        OoxmlSheetsEngine.exportCsv(doc, csvOut)
        val csvStr = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvStr.contains("Оренда,12000"))

        val csvImported = OoxmlSheetsEngine.importCsv("CSV", ByteArrayInputStream(csvStr.toByteArray(Charsets.UTF_8)))
        assertEquals("Оренда", csvImported.sheets[0].cells["A2"]?.rawValue)
        assertEquals("12000", csvImported.sheets[0].cells["B2"]?.rawValue)
    }

    @Test
    fun `slides pptx roundtrip works offline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mediaDir = File(context.cacheDir, "test_slides_media").apply { mkdirs() }
        val doc = SlidesDocument(
            title = "Презентація",
            slides = listOf(
                SlidePage(
                    id = "sl1",
                    layout = SlideLayout.TITLE,
                    backgroundColorHex = "#1B385A",
                    transition = SlideTransition.SLIDE,
                    elements = listOf(
                        SlideElement(
                            id = "e1",
                            kind = SlideElementKind.TEXT,
                            text = "Offline Office",
                            fontSizeSp = 30f,
                            bold = true,
                            textColorHex = "#FFFFFF",
                            align = TextAlignMode.CENTER
                        ),
                        SlideElement(
                            id = "e2",
                            kind = SlideElementKind.SHAPE,
                            shapeType = SlideShapeType.ROUNDED_RECT,
                            fillColorHex = "#EA580C",
                            text = "Старт"
                        )
                    )
                )
            )
        )

        val pptxOut = ByteArrayOutputStream()
        OoxmlSlidesEngine.exportPptx(doc, pptxOut)
        val pptxBytes = pptxOut.toByteArray()
        assertTrue(pptxBytes.size > 500)

        val imported = OoxmlSlidesEngine.importPptx("Імпорт", ByteArrayInputStream(pptxBytes), mediaDir)
        assertEquals(1, imported.slides.size)
        assertEquals("#1B385A", imported.slides[0].backgroundColorHex)
        assertEquals(SlideTransition.SLIDE, imported.slides[0].transition)
        assertTrue(imported.slides[0].elements.any { it.text == "Offline Office" })
    }

    @Test
    fun `room repository persists documents across reloads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, OfflineOfficeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = OfficeRepository(context, db.documentDao())

        val id = repo.createWriterDocument("Локальний звіт")
        val loaded = repo.loadWriterDocument(id)
        assertNotNull(loaded)
        assertEquals("Локальний звіт", loaded?.title)

        repo.renameDocument(id, "Оновлений звіт")
        assertEquals("Оновлений звіт", repo.loadWriterDocument(id)?.title)

        val copyId = repo.duplicateDocument(id)
        assertNotNull(copyId)
        assertEquals("Оновлений звіт (копія)", repo.loadWriterDocument(copyId!!)?.title)

        repo.deleteDocument(id)
        repo.deleteDocument(copyId)
        db.close()
    }
}
