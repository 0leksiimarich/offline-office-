package com.example.engine.sheets

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.util.Xml
import com.example.data.model.CellAlign
import com.example.data.model.CellNumberFormat
import com.example.data.model.SheetCell
import com.example.data.model.SheetChartType
import com.example.data.model.SheetTab
import com.example.data.model.SheetsDocument
import com.example.engine.common.XmlHelpers
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipOutputStream

object OoxmlSheetsEngine {

    fun exportCsv(doc: SheetsDocument, outputStream: OutputStream) {
        val sheet = doc.sheets.getOrNull(doc.activeSheetIndex) ?: doc.sheets.firstOrNull()
        if (sheet == null) {
            outputStream.flush()
            return
        }
        val engine = FormulaEngine(doc.sheets, doc.sheets.indexOf(sheet).coerceAtLeast(0))
        val sheetIdx = doc.sheets.indexOf(sheet).coerceAtLeast(0)

        var maxRow = 0
        var maxCol = 0
        for (key in sheet.cells.keys) {
            val coords = CellCoords.parseCellRef(key) ?: continue
            if (coords.first > maxCol) maxCol = coords.first
            if (coords.second > maxRow) maxRow = coords.second
        }

        val sb = StringBuilder()
        for (r in 0..maxRow) {
            val rowVals = mutableListOf<String>()
            for (c in 0..maxCol) {
                val key = CellCoords.cellKey(c, r)
                val display = engine.evaluateCellDisplay(sheetIdx, key)
                rowVals.add(escapeCsvField(display))
            }
            sb.appendLine(rowVals.joinToString(","))
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    private fun escapeCsvField(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun importCsv(title: String, inputStream: InputStream): SheetsDocument {
        val text = inputStream.bufferedReader(Charsets.UTF_8).readText()
        val rows = parseCsvRows(text)
        val cells = mutableMapOf<String, SheetCell>()
        var maxCols = 12
        rows.forEachIndexed { r, row ->
            if (row.size > maxCols) maxCols = row.size
            row.forEachIndexed { c, value ->
                if (value.isNotEmpty()) {
                    cells[CellCoords.cellKey(c, r)] = SheetCell(rawValue = value)
                }
            }
        }
        val tab = SheetTab(
            id = UUID.randomUUID().toString(),
            name = "Аркуш 1",
            rowCount = maxOf(40, rows.size + 10),
            colCount = maxOf(12, maxCols + 2),
            cells = cells
        )
        return SheetsDocument(title = title, activeSheetIndex = 0, sheets = listOf(tab))
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            field.append('"'); i += 2
                        } else {
                            inQuotes = false; i++
                        }
                    } else {
                        field.append(c); i++
                    }
                }
                c == '"' -> { inQuotes = true; i++ }
                c == ',' -> { currentRow.add(field.toString()); field.clear(); i++ }
                c == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(field.toString()); field.clear()
                    rows.add(currentRow); currentRow = mutableListOf(); i++
                }
                c == '\n' -> {
                    currentRow.add(field.toString()); field.clear()
                    rows.add(currentRow); currentRow = mutableListOf(); i++
                }
                else -> { field.append(c); i++ }
            }
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }

    fun exportXlsx(doc: SheetsDocument, outputStream: OutputStream) {
        val sheets = doc.sheets.ifEmpty {
            listOf(SheetTab(id = UUID.randomUUID().toString(), name = "Аркуш 1"))
        }
        val engine = FormulaEngine(sheets, 0)
        val sharedStrings = mutableListOf<String>()
        val sharedStringIndex = mutableMapOf<String, Int>()

        fun internString(s: String): Int {
            return sharedStringIndex.getOrPut(s) {
                val idx = sharedStrings.size
                sharedStrings.add(s)
                idx
            }
        }

        // Pre-populate shared strings
        for (sheet in sheets) {
            for (cell in sheet.cells.values) {
                val raw = cell.rawValue
                if (!raw.startsWith("=") && raw.isNotEmpty() && raw.replace(",", ".").toDoubleOrNull() == null) {
                    internString(raw)
                }
            }
        }

        ZipOutputStream(outputStream).use { zos ->
            // 1. [Content_Types].xml
            val contentTypes = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                append("""<Default Extension="xml" ContentType="application/xml"/>""")
                append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
                append("""<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""")
                sheets.forEachIndexed { idx, _ ->
                    append("""<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
                }
                append("</Types>")
            }
            XmlHelpers.writeZipEntry(zos, "[Content_Types].xml", contentTypes)

            // 2. _rels/.rels
            val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            XmlHelpers.writeZipEntry(zos, "_rels/.rels", rootRels)

            // 3. xl/_rels/workbook.xml.rels
            val wbRels = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                sheets.forEachIndexed { idx, _ ->
                    append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
                }
                append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
                append("""<Relationship Id="rIdSharedStrings" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>""")
                append("</Relationships>")
            }
            XmlHelpers.writeZipEntry(zos, "xl/_rels/workbook.xml.rels", wbRels)

            // 4. xl/workbook.xml
            val workbookXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
                append("<sheets>")
                sheets.forEachIndexed { idx, tab ->
                    append("""<sheet name="${XmlHelpers.escapeXml(tab.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
                }
                append("</sheets></workbook>")
            }
            XmlHelpers.writeZipEntry(zos, "xl/workbook.xml", workbookXml)

            // 5. xl/styles.xml (xf 0: normal, 1: bold, 2: italic, 3: bold+italic)
            val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="4">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
    <font><i/><sz val="11"/><name val="Calibri"/></font>
    <font><b/><i/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
            XmlHelpers.writeZipEntry(zos, "xl/styles.xml", stylesXml)

            // 6. xl/sharedStrings.xml
            val sstXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">""")
                for (s in sharedStrings) {
                    append("<si><t xml:space=\"preserve\">${XmlHelpers.escapeXml(s)}</t></si>")
                }
                append("</sst>")
            }
            XmlHelpers.writeZipEntry(zos, "xl/sharedStrings.xml", sstXml)

            // 7. Worksheets
            sheets.forEachIndexed { sIdx, tab ->
                val rowsGrouped = sortedMapOf<Int, MutableList<Pair<Int, Pair<String, SheetCell>>>>()
                for ((key, cell) in tab.cells) {
                    if (cell.rawValue.isEmpty()) continue
                    val coords = CellCoords.parseCellRef(key) ?: continue
                    rowsGrouped.getOrPut(coords.second) { mutableListOf() }
                        .add(coords.first to (key to cell))
                }

                val sheetXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                    append("<sheetData>")
                    for ((rowIdx, items) in rowsGrouped) {
                        val rowNum = rowIdx + 1
                        append("""<row r="$rowNum">""")
                        items.sortBy { it.first }
                        for ((_, pair) in items) {
                            val (key, cell) = pair
                            val styleIdx = when {
                                cell.bold && cell.italic -> 3
                                cell.bold -> 1
                                cell.italic -> 2
                                else -> 0
                            }
                            val raw = cell.rawValue
                            if (raw.startsWith("=")) {
                                val formulaBody = raw.substring(1).trim()
                                val evalVal = engine.evaluateCell(sIdx, key, emptySet())
                                when (evalVal) {
                                    is FormulaValue.NumberVal -> {
                                        append("""<c r="$key" s="$styleIdx"><f>${XmlHelpers.escapeXml(formulaBody)}</f><v>${evalVal.value}</v></c>""")
                                    }
                                    is FormulaValue.TextVal -> {
                                        append("""<c r="$key" t="str" s="$styleIdx"><f>${XmlHelpers.escapeXml(formulaBody)}</f><v>${XmlHelpers.escapeXml(evalVal.value)}</v></c>""")
                                    }
                                    else -> {
                                        append("""<c r="$key" s="$styleIdx"><f>${XmlHelpers.escapeXml(formulaBody)}</f></c>""")
                                    }
                                }
                            } else {
                                val num = raw.replace(",", ".").toDoubleOrNull()
                                if (num != null) {
                                    append("""<c r="$key" s="$styleIdx"><v>${FormulaValue.formatNumberPlain(num)}</v></c>""")
                                } else {
                                    val idx = internString(raw)
                                    append("""<c r="$key" t="s" s="$styleIdx"><v>$idx</v></c>""")
                                }
                            }
                        }
                        append("</row>")
                    }
                    append("</sheetData></worksheet>")
                }
                XmlHelpers.writeZipEntry(zos, "xl/worksheets/sheet${sIdx + 1}.xml", sheetXml)
            }
        }
    }

    fun importXlsx(title: String, inputStream: InputStream): SheetsDocument {
        val entries = XmlHelpers.readZipEntries(inputStream)

        // Parse sharedStrings
        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { bytes ->
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
            var event = parser.eventType
            var inSi = false
            val current = StringBuilder()
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "si") {
                            inSi = true; current.clear()
                        } else if (inSi && parser.name == "t") {
                            current.append(parser.nextText())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "si") {
                            sharedStrings.add(current.toString())
                            inSi = false
                        }
                    }
                }
                event = parser.next()
            }
        }

        // Parse rels to map rId -> worksheet path
        val rels = mutableMapOf<String, String>()
        entries["xl/_rels/workbook.xml.rels"]?.let { bytes ->
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.endsWith("Relationship")) {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        val normalized = target.removePrefix("/")
                        rels[id] = if (normalized.startsWith("xl/")) normalized else "xl/$normalized"
                    }
                }
                event = parser.next()
            }
        }

        // Parse sheet names from workbook.xml
        val sheetInfos = mutableListOf<Pair<String, String>>() // name to entryPath
        entries["xl/workbook.xml"]?.let { bytes ->
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
                    val name = parser.getAttributeValue(null, "name") ?: "Аркуш"
                    val rId = parser.getAttributeValue(null, "r:id")
                    val path = rId?.let { rels[it] } ?: "xl/worksheets/sheet${sheetInfos.size + 1}.xml"
                    sheetInfos.add(name to path)
                }
                event = parser.next()
            }
        }

        if (sheetInfos.isEmpty()) {
            entries.keys.filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
                .sorted()
                .forEachIndexed { i, path -> sheetInfos.add("Аркуш ${i + 1}" to path) }
        }

        val tabs = mutableListOf<SheetTab>()
        for ((name, path) in sheetInfos) {
            val bytes = entries[path] ?: continue
            val cells = mutableMapOf<String, SheetCell>()
            var maxRow = 40
            var maxCol = 12
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
            var event = parser.eventType
            var currentRef: String? = null
            var currentType: String? = null
            var currentStyle: Int = 0
            var formulaText: String? = null
            var valueText: String? = null
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "c" -> {
                                currentRef = parser.getAttributeValue(null, "r")
                                currentType = parser.getAttributeValue(null, "t")
                                currentStyle = parser.getAttributeValue(null, "s")?.toIntOrNull() ?: 0
                                formulaText = null
                                valueText = null
                            }
                            "f" -> if (currentRef != null) {
                                formulaText = parser.nextText()
                            }
                            "v" -> if (currentRef != null) {
                                valueText = parser.nextText()
                            }
                            "t" -> if (currentRef != null && currentType == "inlineStr") {
                                valueText = parser.nextText()
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "c" && currentRef != null) {
                            val ref = currentRef!!
                            val raw = when {
                                !formulaText.isNullOrBlank() -> "=$formulaText"
                                currentType == "s" -> {
                                    val idx = valueText?.toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                }
                                else -> {
                                    val v = valueText ?: ""
                                    val asNum = v.toDoubleOrNull()
                                    if (asNum != null) FormulaValue.formatNumberPlain(asNum) else v
                                }
                            }
                            if (raw.isNotEmpty()) {
                                CellCoords.parseCellRef(ref)?.let { (c, r) ->
                                    if (c + 2 > maxCol) maxCol = c + 2
                                    if (r + 5 > maxRow) maxRow = r + 5
                                    cells[ref] = SheetCell(
                                        rawValue = raw,
                                        bold = currentStyle == 1 || currentStyle == 3,
                                        italic = currentStyle == 2 || currentStyle == 3
                                    )
                                }
                            }
                            currentRef = null
                        }
                    }
                }
                event = parser.next()
            }
            tabs.add(
                SheetTab(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    rowCount = maxRow,
                    colCount = maxCol,
                    cells = cells
                )
            )
        }

        if (tabs.isEmpty()) {
            tabs.add(SheetTab(id = UUID.randomUUID().toString(), name = "Аркуш 1"))
        }
        return SheetsDocument(title = title, activeSheetIndex = 0, sheets = tabs)
    }

    fun exportPdf(doc: SheetsDocument, outputStream: OutputStream) {
        val pdf = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val margin = 36f
        val sheets = doc.sheets.ifEmpty { return }
        val engine = FormulaEngine(sheets, doc.activeSheetIndex)

        var pageNum = 1
        sheets.forEachIndexed { sIdx, sheet ->
            var maxCol = 5
            var maxRow = 10
            for (key in sheet.cells.keys) {
                val coords = CellCoords.parseCellRef(key) ?: continue
                if (coords.first > maxCol) maxCol = coords.first
                if (coords.second > maxRow) maxRow = coords.second
            }
            maxCol = maxCol.coerceAtMost(11)
            maxRow = maxRow.coerceAtMost(sheet.rowCount - 1)

            val colsCount = maxCol + 1
            val rowNumWidth = 34f
            val colWidth = (pageWidth - margin * 2 - rowNumWidth) / colsCount
            val rowHeight = 24f

            var startRow = 0
            while (startRow <= maxRow) {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1B385A")
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                }
                canvas.drawText("${doc.title} — ${sheet.name}", margin, margin + 12f, titlePaint)

                var y = margin + 28f
                val headerBg = Paint().apply { color = Color.parseColor("#EEF2F8"); style = Paint.Style.FILL }
                val borderPaint = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 1f }
                val headerText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#334155")
                    textSize = 10f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }

                // Draw column headers
                canvas.drawRect(margin, y, margin + rowNumWidth, y + rowHeight, headerBg)
                canvas.drawRect(margin, y, margin + rowNumWidth, y + rowHeight, borderPaint)
                for (c in 0 until colsCount) {
                    val left = margin + rowNumWidth + c * colWidth
                    canvas.drawRect(left, y, left + colWidth, y + rowHeight, headerBg)
                    canvas.drawRect(left, y, left + colWidth, y + rowHeight, borderPaint)
                    canvas.drawText(CellCoords.colIndexToName(c), left + colWidth / 2f, y + 16f, headerText)
                }
                y += rowHeight

                while (startRow <= maxRow && y + rowHeight <= pageHeight - margin - 18f) {
                    canvas.drawRect(margin, y, margin + rowNumWidth, y + rowHeight, headerBg)
                    canvas.drawRect(margin, y, margin + rowNumWidth, y + rowHeight, borderPaint)
                    canvas.drawText("${startRow + 1}", margin + rowNumWidth / 2f, y + 16f, headerText)

                    for (c in 0 until colsCount) {
                        val key = CellCoords.cellKey(c, startRow)
                        val cell = sheet.cells[key]
                        val left = margin + rowNumWidth + c * colWidth
                        val rect = RectF(left, y, left + colWidth, y + rowHeight)
                        if (cell?.bgColorHex != null) {
                            val bgPaint = Paint().apply {
                                color = XmlHelpers.parseColorSafe(cell.bgColorHex, Color.WHITE)
                                style = Paint.Style.FILL
                            }
                            canvas.drawRect(rect, bgPaint)
                        }
                        canvas.drawRect(rect, borderPaint)
                        val display = engine.evaluateCellDisplay(sIdx, key)
                        if (display.isNotEmpty()) {
                            val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = XmlHelpers.parseColorSafe(cell?.textColorHex, Color.parseColor("#121826"))
                                textSize = 10f
                                typeface = when {
                                    cell?.bold == true && cell.italic -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                                    cell?.bold == true -> Typeface.DEFAULT_BOLD
                                    cell?.italic == true -> Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                                    else -> Typeface.DEFAULT
                                }
                            }
                            canvas.drawText(display.take(18), left + 4f, y + 16f, cellPaint)
                        }
                    }
                    y += rowHeight
                    startRow++
                }
                pdf.finishPage(page)
            }

            // Render charts if any
            if (sheet.charts.isNotEmpty()) {
                val chartPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create())
                val cCanvas = chartPage.canvas
                cCanvas.drawColor(Color.WHITE)
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1B385A")
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                }
                cCanvas.drawText("Діаграми — ${sheet.name}", margin, margin + 16f, titlePaint)
                val chart = sheet.charts.first()
                val labels = CellCoords.expandRange(chart.labelRange).map { engine.evaluateCellDisplay(sIdx, it) }
                val values = CellCoords.expandRange(chart.valueRange).map { engine.evaluateCellNumeric(sIdx, it) ?: 0.0 }
                drawChartToPdfCanvas(cCanvas, chart.title, chart.type, labels, values, RectF(margin, margin + 40f, pageWidth - margin, pageHeight - margin))
                pdf.finishPage(chartPage)
            }
        }
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun drawChartToPdfCanvas(
        canvas: Canvas,
        title: String,
        type: SheetChartType,
        labels: List<String>,
        values: List<Double>,
        bounds: RectF
    ) {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#121826")
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText(title, bounds.left, bounds.top + 16f, titlePaint)
        val palette = listOf(
            Color.parseColor("#2563EB"),
            Color.parseColor("#059669"),
            Color.parseColor("#EA580C"),
            Color.parseColor("#7C3AED"),
            Color.parseColor("#DB2777"),
            Color.parseColor("#0891B2")
        )
        val count = minOf(labels.size, values.size).coerceAtLeast(1)
        val maxVal = (values.take(count).maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val chartArea = RectF(bounds.left + 40f, bounds.top + 40f, bounds.right - 20f, bounds.bottom - 50f)

        val axisPaint = Paint().apply { color = Color.parseColor("#94A3B8"); strokeWidth = 1.5f }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }

        when (type) {
            SheetChartType.BAR -> {
                canvas.drawLine(chartArea.left, chartArea.bottom, chartArea.right, chartArea.bottom, axisPaint)
                canvas.drawLine(chartArea.left, chartArea.top, chartArea.left, chartArea.bottom, axisPaint)
                val slotW = chartArea.width() / count
                val barW = slotW * 0.55f
                for (i in 0 until count) {
                    val v = values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                    val h = ((v / maxVal) * chartArea.height()).toFloat()
                    val left = chartArea.left + i * slotW + (slotW - barW) / 2f
                    val paint = Paint().apply { color = palette[i % palette.size]; style = Paint.Style.FILL }
                    canvas.drawRect(left, chartArea.bottom - h, left + barW, chartArea.bottom, paint)
                    canvas.drawText(labels.getOrElse(i) { "${i + 1}" }.take(10), left + barW / 2f, chartArea.bottom + 16f, labelPaint)
                }
            }
            SheetChartType.LINE -> {
                canvas.drawLine(chartArea.left, chartArea.bottom, chartArea.right, chartArea.bottom, axisPaint)
                canvas.drawLine(chartArea.left, chartArea.top, chartArea.left, chartArea.bottom, axisPaint)
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette[0]; strokeWidth = 3f; style = Paint.Style.STROKE
                }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[0]; style = Paint.Style.FILL }
                val step = if (count > 1) chartArea.width() / (count - 1) else chartArea.width()
                var prevX = 0f; var prevY = 0f
                for (i in 0 until count) {
                    val v = values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                    val x = chartArea.left + i * step
                    val y = chartArea.bottom - ((v / maxVal) * chartArea.height()).toFloat()
                    if (i > 0) canvas.drawLine(prevX, prevY, x, y, linePaint)
                    canvas.drawCircle(x, y, 5f, dotPaint)
                    canvas.drawText(labels.getOrElse(i) { "${i + 1}" }.take(10), x, chartArea.bottom + 16f, labelPaint)
                    prevX = x; prevY = y
                }
            }
            SheetChartType.PIE -> {
                val sum = values.take(count).sumOf { it.coerceAtLeast(0.0) }.coerceAtLeast(1.0)
                val radius = minOf(chartArea.width(), chartArea.height()) * 0.38f
                val cx = chartArea.centerX() - 80f
                val cy = chartArea.centerY()
                val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
                var startAngle = -90f
                for (i in 0 until count) {
                    val v = values.getOrElse(i) { 0.0 }.coerceAtLeast(0.0)
                    val sweep = ((v / sum) * 360.0).toFloat()
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[i % palette.size]; style = Paint.Style.FILL }
                    canvas.drawArc(oval, startAngle, sweep, true, paint)
                    startAngle += sweep
                    val ly = chartArea.top + 20f + i * 20f
                    canvas.drawRect(cx + radius + 30f, ly - 10f, cx + radius + 42f, ly + 2f, paint)
                    labelPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText("${labels.getOrElse(i) { "" }} ($v)", cx + radius + 50f, ly, labelPaint)
                }
            }
        }
    }
}
