package com.example.engine.writer

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Xml
import com.example.data.model.OfficeFont
import com.example.data.model.TextAlignMode
import com.example.data.model.WriterBlock
import com.example.data.model.WriterBlockType
import com.example.data.model.WriterDocument
import com.example.engine.common.XmlHelpers
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipOutputStream

object OoxmlWriterEngine {

    fun exportTxt(doc: WriterDocument, outputStream: OutputStream) {
        val sb = StringBuilder()
        var numCounter = 1
        for (block in doc.blocks) {
            when (block.type) {
                WriterBlockType.PARAGRAPH -> {
                    numCounter = 1
                    sb.appendLine(block.text)
                }
                WriterBlockType.HEADING_1 -> {
                    numCounter = 1
                    sb.appendLine("# ${block.text}")
                }
                WriterBlockType.HEADING_2 -> {
                    numCounter = 1
                    sb.appendLine("## ${block.text}")
                }
                WriterBlockType.HEADING_3 -> {
                    numCounter = 1
                    sb.appendLine("### ${block.text}")
                }
                WriterBlockType.BULLET_LIST -> {
                    numCounter = 1
                    sb.appendLine("• ${block.text}")
                }
                WriterBlockType.NUMBERED_LIST -> {
                    sb.appendLine("${numCounter++}. ${block.text}")
                }
                WriterBlockType.TABLE -> {
                    numCounter = 1
                    for (row in block.tableRows) {
                        sb.appendLine(row.joinToString(" | "))
                    }
                }
                WriterBlockType.IMAGE -> {
                    numCounter = 1
                    if (block.imageCaption.isNotBlank()) {
                        sb.appendLine("[Зображення: ${block.imageCaption}]")
                    }
                }
            }
            sb.appendLine()
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun importTxt(title: String, inputStream: InputStream): WriterDocument {
        val content = inputStream.bufferedReader(Charsets.UTF_8).readText()
        val lines = content.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<WriterBlock>()
        for (line in lines) {
            val trimmed = line.trimEnd()
            if (trimmed.isEmpty() && blocks.lastOrNull()?.text?.isEmpty() == true) continue
            val block = when {
                trimmed.startsWith("### ") -> WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.HEADING_3,
                    text = trimmed.removePrefix("### "),
                    bold = true,
                    fontSizeSp = 18f
                )
                trimmed.startsWith("## ") -> WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.HEADING_2,
                    text = trimmed.removePrefix("## "),
                    bold = true,
                    fontSizeSp = 21f
                )
                trimmed.startsWith("# ") -> WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.HEADING_1,
                    text = trimmed.removePrefix("# "),
                    bold = true,
                    fontSizeSp = 26f
                )
                trimmed.startsWith("• ") || trimmed.startsWith("- ") -> WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.BULLET_LIST,
                    text = trimmed.drop(2)
                )
                else -> WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.PARAGRAPH,
                    text = trimmed
                )
            }
            blocks.add(block)
        }
        if (blocks.isEmpty()) {
            blocks.add(WriterBlock(id = UUID.randomUUID().toString()))
        }
        return WriterDocument(title = title, blocks = blocks)
    }

    fun exportDocx(doc: WriterDocument, outputStream: OutputStream) {
        data class EmbeddedImage(val rId: String, val fileName: String, val bytes: ByteArray, val widthEmu: Long, val heightEmu: Long)

        val images = mutableListOf<EmbeddedImage>()
        val blockToImage = mutableMapOf<String, EmbeddedImage>()
        var imgIndex = 1
        for (block in doc.blocks) {
            if (block.type == WriterBlockType.IMAGE && !block.imagePath.isNullOrBlank()) {
                val file = File(block.imagePath)
                if (file.exists()) {
                    val bytes = file.readBytes()
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    val wPx = opts.outWidth.coerceAtLeast(300)
                    val hPx = opts.outHeight.coerceAtLeast(200)
                    val maxWidthEmu = 5486400L // ~6 inches
                    val aspect = hPx.toDouble() / wPx.toDouble()
                    val targetW = maxWidthEmu
                    val targetH = (targetW * aspect).toLong().coerceAtLeast(914400L)
                    val ext = if (file.extension.lowercase() == "png") "png" else "jpeg"
                    val img = EmbeddedImage(
                        rId = "rIdImg$imgIndex",
                        fileName = "image$imgIndex.$ext",
                        bytes = bytes,
                        widthEmu = targetW,
                        heightEmu = targetH
                    )
                    images.add(img)
                    blockToImage[block.id] = img
                    imgIndex++
                }
            }
        }

        ZipOutputStream(outputStream).use { zos ->
            // 1. [Content_Types].xml
            val hasPng = images.any { it.fileName.endsWith(".png") }
            val hasJpeg = images.any { it.fileName.endsWith(".jpeg") }
            val contentTypes = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                append("""<Default Extension="xml" ContentType="application/xml"/>""")
                if (hasPng) append("""<Default Extension="png" ContentType="image/png"/>""")
                if (hasJpeg) append("""<Default Extension="jpeg" ContentType="image/jpeg"/>""")
                append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
                append("""<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
                append("""<Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>""")
                if (doc.showPageNumbers) {
                    append("""<Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""")
                }
                append("</Types>")
            }
            XmlHelpers.writeZipEntry(zos, "[Content_Types].xml", contentTypes)

            // 2. _rels/.rels
            val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            XmlHelpers.writeZipEntry(zos, "_rels/.rels", rootRels)

            // 3. word/_rels/document.xml.rels
            val docRels = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
                append("""<Relationship Id="rIdNumbering" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>""")
                if (doc.showPageNumbers) {
                    append("""<Relationship Id="rIdFooter1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
                }
                for (img in images) {
                    append("""<Relationship Id="${img.rId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/${img.fileName}"/>""")
                }
                append("</Relationships>")
            }
            XmlHelpers.writeZipEntry(zos, "word/_rels/document.xml.rels", docRels)

            // 4. word/styles.xml
            val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:rPr><w:sz w:val="24"/><w:szCs w:val="24"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:spacing w:before="240" w:after="120"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="44"/><w:szCs w:val="44"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:spacing w:before="200" w:after="80"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="36"/><w:szCs w:val="36"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading3">
    <w:name w:val="heading 3"/>
    <w:basedOn w:val="Normal"/>
    <w:pPr><w:spacing w:before="160" w:after="60"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="30"/><w:szCs w:val="30"/></w:rPr>
  </w:style>
</w:styles>"""
            XmlHelpers.writeZipEntry(zos, "word/styles.xml", stylesXml)

            // 5. word/numbering.xml (numId=1 bullet, numId=2 decimal)
            val numberingXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:abstractNum w:abstractNumId="0">
    <w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="bullet"/><w:lvlText w:val="•"/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl>
  </w:abstractNum>
  <w:abstractNum w:abstractNumId="1">
    <w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl>
  </w:abstractNum>
  <w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num>
  <w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num>
</w:numbering>"""
            XmlHelpers.writeZipEntry(zos, "word/numbering.xml", numberingXml)

            // 6. word/footer1.xml
            if (doc.showPageNumbers) {
                val footerXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:p>
    <w:pPr><w:jc w:val="center"/></w:pPr>
    <w:r><w:fldChar w:fldCharType="begin"/></w:r>
    <w:r><w:instrText xml:space="preserve"> PAGE </w:instrText></w:r>
    <w:r><w:fldChar w:fldCharType="separate"/></w:r>
    <w:r><w:t>1</w:t></w:r>
    <w:r><w:fldChar w:fldCharType="end"/></w:r>
  </w:p>
</w:ftr>"""
                XmlHelpers.writeZipEntry(zos, "word/footer1.xml", footerXml)
            }

            // 7. Media files
            for (img in images) {
                XmlHelpers.writeZipEntryBytes(zos, "word/media/${img.fileName}", img.bytes)
            }

            // 8. word/document.xml
            var docPrId = 1
            val documentXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """)
                append("""xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """)
                append("""xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """)
                append("""xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """)
                append("""xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
                append("<w:body>")

                for (block in doc.blocks) {
                    when (block.type) {
                        WriterBlockType.TABLE -> {
                            append("<w:tbl>")
                            append("<w:tblPr><w:tblW w:w=\"9000\" w:type=\"dxa\"/>")
                            append("<w:tblBorders>")
                            for (side in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
                                append("<w:$side w:val=\"single\" w:sz=\"6\" w:space=\"0\" w:color=\"CBD5E1\"/>")
                            }
                            append("</w:tblBorders></w:tblPr>")
                            for (row in block.tableRows) {
                                append("<w:tr>")
                                for (cellText in row) {
                                    append("<w:tc><w:p><w:r><w:t xml:space=\"preserve\">${XmlHelpers.escapeXml(cellText)}</w:t></w:r></w:p></w:tc>")
                                }
                                append("</w:tr>")
                            }
                            append("</w:tbl>")
                        }
                        WriterBlockType.IMAGE -> {
                            val img = blockToImage[block.id]
                            if (img != null) {
                                val id = docPrId++
                                append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr><w:r><w:drawing>")
                                append("<wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\">")
                                append("<wp:extent cx=\"${img.widthEmu}\" cy=\"${img.heightEmu}\"/>")
                                append("<wp:docPr id=\"$id\" name=\"Image $id\"/>")
                                append("<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
                                append("<pic:pic><pic:nvPicPr><pic:cNvPr id=\"$id\" name=\"${img.fileName}\"/><pic:cNvPicPr/></pic:nvPicPr>")
                                append("<pic:blipFill><a:blip r:embed=\"${img.rId}\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
                                append("<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"${img.widthEmu}\" cy=\"${img.heightEmu}\"/></a:xfrm>")
                                append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>")
                                append("</a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>")
                            }
                            if (block.imageCaption.isNotBlank()) {
                                append("<w:p><w:pPr><w:jc w:val=\"center\"/></w:pPr><w:r><w:rPr><w:i/><w:sz w:val=\"20\"/><w:color w:val=\"64748B\"/></w:rPr>")
                                append("<w:t xml:space=\"preserve\">${XmlHelpers.escapeXml(block.imageCaption)}</w:t></w:r></w:p>")
                            }
                        }
                        else -> {
                            append("<w:p><w:pPr>")
                            when (block.type) {
                                WriterBlockType.HEADING_1 -> append("<w:pStyle w:val=\"Heading1\"/>")
                                WriterBlockType.HEADING_2 -> append("<w:pStyle w:val=\"Heading2\"/>")
                                WriterBlockType.HEADING_3 -> append("<w:pStyle w:val=\"Heading3\"/>")
                                WriterBlockType.BULLET_LIST -> append("<w:numPr><w:ilvl w:val=\"0\"/><w:numId w:val=\"1\"/></w:numPr>")
                                WriterBlockType.NUMBERED_LIST -> append("<w:numPr><w:ilvl w:val=\"0\"/><w:numId w:val=\"2\"/></w:numPr>")
                                else -> {}
                            }
                            val jc = when (block.align) {
                                TextAlignMode.START -> "left"
                                TextAlignMode.CENTER -> "center"
                                TextAlignMode.END -> "right"
                                TextAlignMode.JUSTIFY -> "both"
                            }
                            append("<w:jc w:val=\"$jc\"/>")
                            append("</w:pPr>")
                            append("<w:r><w:rPr>")
                            val fontName = block.font.ooxmlName
                            append("<w:rFonts w:ascii=\"$fontName\" w:hAnsi=\"$fontName\" w:cs=\"$fontName\"/>")
                            if (block.bold) append("<w:b/>")
                            if (block.italic) append("<w:i/>")
                            if (block.underline) append("<w:u w:val=\"single\"/>")
                            val halfPts = (block.fontSizeSp * 2).toInt().coerceIn(16, 144)
                            append("<w:sz w:val=\"$halfPts\"/><w:szCs w:val=\"$halfPts\"/>")
                            val colorHex = XmlHelpers.normalizeHex(block.textColorHex, "121826")
                            append("<w:color w:val=\"$colorHex\"/>")
                            append("</w:rPr>")
                            append("<w:t xml:space=\"preserve\">${XmlHelpers.escapeXml(block.text)}</w:t>")
                            append("</w:r></w:p>")
                        }
                    }
                }

                append("<w:sectPr>")
                if (doc.showPageNumbers) {
                    append("<w:footerReference w:type=\"default\" r:id=\"rIdFooter1\"/>")
                }
                append("<w:pgSz w:w=\"11906\" w:h=\"16838\"/>")
                append("<w:pgMar w:top=\"1440\" w:right=\"1440\" w:bottom=\"1440\" w:left=\"1440\"/>")
                append("</w:sectPr>")
                append("</w:body></w:document>")
            }
            XmlHelpers.writeZipEntry(zos, "word/document.xml", documentXml)
        }
    }

    fun importDocx(title: String, inputStream: InputStream, mediaDir: File): WriterDocument {
        val entries = XmlHelpers.readZipEntries(inputStream)
        val relsMap = mutableMapOf<String, String>()
        entries["word/_rels/document.xml.rels"]?.let { relBytes ->
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(relBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.endsWith("Relationship")) {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        relsMap[id] = if (target.startsWith("word/")) target else "word/$target"
                    }
                }
                event = parser.next()
            }
        }

        val docBytes = entries["word/document.xml"]
            ?: return WriterDocument(title = title, blocks = listOf(WriterBlock(id = UUID.randomUUID().toString())))

        val blocks = mutableListOf<WriterBlock>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(docBytes), "UTF-8")

        var inParagraph = false
        var inTable = false
        var inRow = false
        var inCell = false
        var currentTable = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        var currentCellText = StringBuilder()

        var pStyle = ""
        var numId = ""
        var align = TextAlignMode.START
        var pText = StringBuilder()
        var pBold = false
        var pItalic = false
        var pUnderline = false
        var pFontSize = 16f
        var pFont = OfficeFont.INTER
        var pColor = "#121826"
        var embeddedRId: String? = null

        var inRunPr = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name ?: ""
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (tag) {
                        "w:tbl" -> {
                            inTable = true
                            currentTable = mutableListOf()
                        }
                        "w:tr" -> if (inTable) {
                            inRow = true
                            currentRow = mutableListOf()
                        }
                        "w:tc" -> if (inRow) {
                            inCell = true
                            currentCellText = StringBuilder()
                        }
                        "w:p" -> if (!inTable) {
                            inParagraph = true
                            pStyle = ""
                            numId = ""
                            align = TextAlignMode.START
                            pText = StringBuilder()
                            pBold = false
                            pItalic = false
                            pUnderline = false
                            pFontSize = 16f
                            pFont = OfficeFont.INTER
                            pColor = "#121826"
                            embeddedRId = null
                        }
                        "w:rPr" -> inRunPr = true
                        "w:pStyle" -> if (inParagraph) {
                            pStyle = parser.getAttributeValue(null, "w:val") ?: ""
                        }
                        "w:numId" -> if (inParagraph) {
                            numId = parser.getAttributeValue(null, "w:val") ?: ""
                        }
                        "w:jc" -> if (inParagraph) {
                            align = when (parser.getAttributeValue(null, "w:val")) {
                                "center" -> TextAlignMode.CENTER
                                "right" -> TextAlignMode.END
                                "both", "distribute" -> TextAlignMode.JUSTIFY
                                else -> TextAlignMode.START
                            }
                        }
                        "w:b" -> if (inParagraph && inRunPr) {
                            val v = parser.getAttributeValue(null, "w:val")
                            if (v != "0" && v != "false") pBold = true
                        }
                        "w:i" -> if (inParagraph && inRunPr) {
                            val v = parser.getAttributeValue(null, "w:val")
                            if (v != "0" && v != "false") pItalic = true
                        }
                        "w:u" -> if (inParagraph && inRunPr) {
                            val v = parser.getAttributeValue(null, "w:val")
                            if (v != "none") pUnderline = true
                        }
                        "w:sz" -> if (inParagraph && inRunPr) {
                            parser.getAttributeValue(null, "w:val")?.toFloatOrNull()?.let {
                                pFontSize = (it / 2f).coerceIn(10f, 48f)
                            }
                        }
                        "w:color" -> if (inParagraph && inRunPr) {
                            val c = parser.getAttributeValue(null, "w:val")
                            if (!c.isNullOrBlank() && c != "auto" && c.length == 6) {
                                pColor = "#$c"
                            }
                        }
                        "w:rFonts" -> if (inParagraph && inRunPr) {
                            val f = parser.getAttributeValue(null, "w:ascii") ?: ""
                            pFont = when {
                                f.contains("Georgia", true) || f.contains("Merriweather", true) -> OfficeFont.MERRIWEATHER
                                f.contains("Consolas", true) || f.contains("Mono", true) || f.contains("Courier", true) -> OfficeFont.JETBRAINS_MONO
                                f.contains("Times", true) || f.contains("Playfair", true) -> OfficeFont.PLAYFAIR
                                else -> OfficeFont.INTER
                            }
                        }
                        "a:blip" -> if (inParagraph) {
                            embeddedRId = parser.getAttributeValue(null, "r:embed")
                        }
                        "w:t" -> {
                            val txt = parser.nextText()
                            if (inCell) {
                                if (currentCellText.isNotEmpty()) currentCellText.append(" ")
                                currentCellText.append(txt)
                            } else if (inParagraph) {
                                pText.append(txt)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tag) {
                        "w:rPr" -> inRunPr = false
                        "w:tc" -> if (inCell) {
                            currentRow.add(currentCellText.toString().trim())
                            inCell = false
                        }
                        "w:tr" -> if (inRow) {
                            if (currentRow.isNotEmpty()) currentTable.add(currentRow.toList())
                            inRow = false
                        }
                        "w:tbl" -> if (inTable) {
                            if (currentTable.isNotEmpty()) {
                                blocks.add(
                                    WriterBlock(
                                        id = UUID.randomUUID().toString(),
                                        type = WriterBlockType.TABLE,
                                        tableRows = currentTable.toList()
                                    )
                                )
                            }
                            inTable = false
                        }
                        "w:p" -> if (inParagraph) {
                            if (embeddedRId != null) {
                                val targetPath = relsMap[embeddedRId]
                                val imgBytes = targetPath?.let { entries[it] }
                                if (imgBytes != null) {
                                    mediaDir.mkdirs()
                                    val outFile = File(mediaDir, "docx_${UUID.randomUUID()}.png")
                                    outFile.writeBytes(imgBytes)
                                    blocks.add(
                                        WriterBlock(
                                            id = UUID.randomUUID().toString(),
                                            type = WriterBlockType.IMAGE,
                                            imagePath = outFile.absolutePath
                                        )
                                    )
                                }
                            } else {
                                val blockType = when {
                                    pStyle.equals("Heading1", true) || pStyle.equals("Title", true) -> WriterBlockType.HEADING_1
                                    pStyle.equals("Heading2", true) -> WriterBlockType.HEADING_2
                                    pStyle.equals("Heading3", true) -> WriterBlockType.HEADING_3
                                    numId == "1" -> WriterBlockType.BULLET_LIST
                                    numId.isNotBlank() && numId != "0" -> WriterBlockType.NUMBERED_LIST
                                    else -> WriterBlockType.PARAGRAPH
                                }
                                val finalSize = when (blockType) {
                                    WriterBlockType.HEADING_1 -> if (pFontSize == 16f) 24f else pFontSize
                                    WriterBlockType.HEADING_2 -> if (pFontSize == 16f) 20f else pFontSize
                                    WriterBlockType.HEADING_3 -> if (pFontSize == 16f) 18f else pFontSize
                                    else -> pFontSize
                                }
                                blocks.add(
                                    WriterBlock(
                                        id = UUID.randomUUID().toString(),
                                        type = blockType,
                                        text = pText.toString(),
                                        bold = pBold || blockType in listOf(
                                            WriterBlockType.HEADING_1,
                                            WriterBlockType.HEADING_2,
                                            WriterBlockType.HEADING_3
                                        ),
                                        italic = pItalic,
                                        underline = pUnderline,
                                        fontSizeSp = finalSize,
                                        font = pFont,
                                        textColorHex = pColor,
                                        align = align
                                    )
                                )
                            }
                            inParagraph = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        if (blocks.isEmpty()) {
            blocks.add(WriterBlock(id = UUID.randomUUID().toString()))
        }
        val showFooter = entries.containsKey("word/footer1.xml")
        return WriterDocument(title = title, showPageNumbers = showFooter, blocks = blocks)
    }

    fun exportPdf(doc: WriterDocument, outputStream: OutputStream) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 48f
        val contentWidth = (pageWidth - margin * 2).toInt()
        val bottomLimit = pageHeight - 60f

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        var y = margin

        fun nextPage() {
            if (doc.showPageNumbers) {
                drawPageNumber(canvas, pageWidth, pageHeight, pageNumber)
            }
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            y = margin
        }

        var listNumber = 1
        for (block in doc.blocks) {
            when (block.type) {
                WriterBlockType.TABLE -> {
                    listNumber = 1
                    val rows = block.tableRows
                    if (rows.isNotEmpty()) {
                        val colCount = rows.maxOf { it.size }.coerceAtLeast(1)
                        val colWidth = contentWidth.toFloat() / colCount
                        val rowHeight = 28f
                        val borderPaint = Paint().apply {
                            color = Color.parseColor("#CBD5E1")
                            style = Paint.Style.STROKE
                            strokeWidth = 1f
                        }
                        val headerBg = Paint().apply {
                            color = Color.parseColor("#F1F5F9")
                            style = Paint.Style.FILL
                        }
                        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.parseColor("#121826")
                            textSize = 11f
                        }
                        for ((rIdx, row) in rows.withIndex()) {
                            if (y + rowHeight > bottomLimit) nextPage()
                            for (c in 0 until colCount) {
                                val left = margin + c * colWidth
                                val rect = RectF(left, y, left + colWidth, y + rowHeight)
                                if (rIdx == 0) canvas.drawRect(rect, headerBg)
                                canvas.drawRect(rect, borderPaint)
                                val cellVal = row.getOrNull(c) ?: ""
                                cellTextPaint.isFakeBoldText = (rIdx == 0)
                                canvas.drawText(
                                    cellVal.take(28),
                                    left + 6f,
                                    y + 18f,
                                    cellTextPaint
                                )
                            }
                            y += rowHeight
                        }
                        y += 12f
                    }
                }
                WriterBlockType.IMAGE -> {
                    listNumber = 1
                    val bmp = block.imagePath?.let { BitmapFactory.decodeFile(it) }
                    if (bmp != null) {
                        val maxW = contentWidth.toFloat()
                        val scale = minOf(maxW / bmp.width.toFloat(), 260f / bmp.height.toFloat(), 1f)
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        if (y + drawH + 24f > bottomLimit) nextPage()
                        val left = margin + (maxW - drawW) / 2f
                        canvas.drawBitmap(bmp, null, RectF(left, y, left + drawW, y + drawH), null)
                        y += drawH + 8f
                        if (block.imageCaption.isNotBlank()) {
                            val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.parseColor("#64748B")
                                textSize = 11f
                                textAlign = Paint.Align.CENTER
                            }
                            canvas.drawText(block.imageCaption, pageWidth / 2f, y + 10f, capPaint)
                            y += 18f
                        }
                        y += 8f
                    }
                }
                else -> {
                    val prefix = when (block.type) {
                        WriterBlockType.BULLET_LIST -> { listNumber = 1; "•  " }
                        WriterBlockType.NUMBERED_LIST -> "${listNumber++}.  "
                        else -> { listNumber = 1; "" }
                    }
                    val displayText = (prefix + block.text).ifEmpty { " " }
                    val styleFlags = when {
                        block.bold && block.italic -> Typeface.BOLD_ITALIC
                        block.bold -> Typeface.BOLD
                        block.italic -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    }
                    val baseFamily = when (block.font) {
                        OfficeFont.MERRIWEATHER, OfficeFont.PLAYFAIR -> Typeface.SERIF
                        OfficeFont.JETBRAINS_MONO -> Typeface.MONOSPACE
                        OfficeFont.INTER -> Typeface.SANS_SERIF
                    }
                    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = block.fontSizeSp * 0.85f
                        color = XmlHelpers.parseColorSafe(block.textColorHex, Color.parseColor("#121826"))
                        typeface = Typeface.create(baseFamily, styleFlags)
                        isUnderlineText = block.underline
                    }
                    val layoutAlign = when (block.align) {
                        TextAlignMode.CENTER -> Layout.Alignment.ALIGN_CENTER
                        TextAlignMode.END -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }
                    val layout = StaticLayout.Builder
                        .obtain(displayText, 0, displayText.length, textPaint, contentWidth)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(2f, 1.15f)
                        .build()

                    if (y + layout.height > bottomLimit) {
                        nextPage()
                    }
                    canvas.save()
                    canvas.translate(margin, y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += layout.height + when (block.type) {
                        WriterBlockType.HEADING_1 -> 12f
                        WriterBlockType.HEADING_2 -> 10f
                        else -> 8f
                    }
                }
            }
        }

        if (doc.showPageNumbers) {
            drawPageNumber(canvas, pageWidth, pageHeight, pageNumber)
        }
        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun drawPageNumber(canvas: Canvas, pageWidth: Int, pageHeight: Int, pageNumber: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Сторінка $pageNumber", pageWidth / 2f, pageHeight - 28f, paint)
    }
}
